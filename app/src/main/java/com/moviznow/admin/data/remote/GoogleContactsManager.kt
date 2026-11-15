package com.moviznow.admin.data.remote

import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.firebase.MovizNowFirebase
import com.moviznow.admin.data.model.ContactComparisonItem
import com.moviznow.admin.data.model.ContactsComparisonReport
import com.moviznow.admin.data.model.GoogleContactPerson
import com.moviznow.admin.data.model.GoogleContactsConfig
import com.moviznow.admin.data.model.UserProfile
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

data class NormalizedPhoneResult(
    val normalized: String,
    val matchKey: String
)

data class SingleContactSyncResult(
    val success: Boolean,
    val created: Boolean = false,
    val updated: Boolean = false,
    val photoUpdated: Boolean = false,
    val contactName: String = "",
    val phoneUsed: String = "",
    val error: String? = null,
    val isTokenError: Boolean = false
)

data class BatchContactSyncResult(
    val total: Int = 0,
    val synced: Int = 0,
    val created: Int = 0,
    val updated: Int = 0,
    val unchanged: Int = 0,
    val photosUpdated: Int = 0,
    val failed: Int = 0,
    val errors: List<String> = emptyList()
)

object GoogleContactsManager {

    private val db get() = MovizNowFirebase.db
    private val groupResourceCache = mutableMapOf<String, String>()

    fun convertToAsciiDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                in '\u0660'..'\u0669' -> sb.append(('0'.code + (ch.code - 0x0660)).toChar())
                in '\u06F0'..'\u06F9' -> sb.append(('0'.code + (ch.code - 0x06F0)).toChar())
                in '\u0966'..'\u096F' -> sb.append(('0'.code + (ch.code - 0x0966)).toChar())
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun normalizePhone(phone: String?): NormalizedPhoneResult {
        if (phone.isNullOrBlank()) return NormalizedPhoneResult("", "")
        val ascii = convertToAsciiDigits(phone.trim())
        var cleaned = ascii.replace(Regex("[^\\d+]"), "")
        if (cleaned.startsWith("00")) {
            cleaned = "+" + cleaned.substring(2)
        }
        val digits = cleaned.filter { it.isDigit() }
        return when {
            digits.startsWith("92") && digits.length == 12 ->
                NormalizedPhoneResult("+$digits", digits.takeLast(10))
            digits.startsWith("03") && digits.length == 11 ->
                NormalizedPhoneResult("+92${digits.substring(1)}", digits.takeLast(10))
            digits.startsWith("3") && digits.length == 10 ->
                NormalizedPhoneResult("+92$digits", digits)
            cleaned.startsWith("+") ->
                NormalizedPhoneResult(cleaned, if (digits.length >= 10) digits.takeLast(10) else digits)
            else ->
                NormalizedPhoneResult(if (digits.length >= 10) "+$digits" else digits, if (digits.length >= 10) digits.takeLast(10) else digits)
        }
    }

    private val parenRegex = Regex("\\(([^)]+)\\)")
    private val digitsOnlyParenRegex = Regex("^[\\d\\s+\\-()]+$")
    private val suffixRegex = Regex("\\s+(\\+\\d+|\\d+|Paid|VIP)$", RegexOption.IGNORE_CASE)
    private val prefixRegex = Regex(
        "^(?:(?:Exd|EXD|exd)\\s+)?(?:AUPending|ABPending|AVPending|ATPending|ASCPending|ACMPending|AUMPending|AMPending|AAPending|(?:[A-Za-z]{2,4})?\\s*(?:\\d{2,4}[/.-]\\d{2}[/.-]\\d{2,4}|Pending))\\s*",
        RegexOption.IGNORE_CASE
    )

    fun extractCityFromContactName(contactName: String?): String? {
        if (contactName.isNullOrBlank()) return null
        var fallbackCity: String? = null
        for (match in parenRegex.findAll(contactName)) {
            val candidate = match.groupValues[1].trim()
            if (candidate.isEmpty() || digitsOnlyParenRegex.matches(candidate)) continue
            if (candidate.equals("city", ignoreCase = true)) {
                fallbackCity = "City"
            } else {
                return candidate
            }
        }
        return fallbackCity
    }

    fun formatNameWithCity(restOfName: String, targetCity: String): String {
        val trimmed = restOfName.trim()
        if (trimmed.isEmpty()) return "User ($targetCity)"

        data class CityMatch(val full: String, val range: IntRange)
        val cityMatches = parenRegex.findAll(trimmed).mapNotNull { m ->
            val cand = m.groupValues[1].trim()
            if (cand.isNotEmpty() && !digitsOnlyParenRegex.matches(cand)) {
                CityMatch(m.value, m.range)
            } else null
        }.toList()

        if (cityMatches.isNotEmpty()) {
            val sb = StringBuilder()
            var lastIdx = 0
            cityMatches.forEachIndexed { idx, cm ->
                if (cm.range.first >= lastIdx) {
                    sb.append(trimmed.substring(lastIdx, cm.range.first))
                    if (idx == 0) sb.append("($targetCity)")
                    lastIdx = cm.range.last + 1
                }
            }
            if (lastIdx < trimmed.length) {
                sb.append(trimmed.substring(lastIdx))
            }
            return sb.toString().replace(Regex("\\s{2,}"), " ").trim()
        }

        val suffixMatch = suffixRegex.find(trimmed)
        if (suffixMatch != null) {
            val before = trimmed.substring(0, suffixMatch.range.first).trim()
            val suffix = suffixMatch.value.trim()
            return "$before ($targetCity) $suffix"
        }

        return "$trimmed ($targetCity)"
    }

    fun formatContactName(user: UserProfile, existingContactName: String? = null): String {
        val roleLower = user.role.lowercase(Locale.US).replace(Regex("[-\\s]"), "_")
        val prefixCode = when (roleLower) {
            "vip" -> "AV"
            "basic" -> "AB"
            "trial" -> "AT"
            "selected_content" -> "ASC"
            "content_manager" -> "ACM"
            "user_manager" -> "AUM"
            "manager" -> "AM"
            "admin", "owner" -> "AA"
            else -> "AU"
        }
        val isPending = user.status == "pending" || (prefixCode == "AU" && user.status.isBlank())

        val newPrefix = if (isPending) {
            "${prefixCode}Pending"
        } else {
            val expired = user.status == "expired" ||
                (!user.expiryDate.isNullOrBlank() && user.expiryDate != "Lifetime" && ChunkCodec.isUserExpired(user.expiryDate))
            val statusPrefix = if (expired) "Exd " else ""

            var datePart = "26/12/31"
            val rawExp = user.expiryDate
            if (!rawExp.isNullOrBlank()) {
                if (rawExp == "Lifetime") {
                    datePart = "99/12/31"
                } else {
                    val dateOnly = rawExp.substringBefore("T").trim()
                    val parts = dateOnly.split("-")
                    if (parts.size == 3 && parts[0].length >= 2) {
                        val yy = parts[0].takeLast(2)
                        val mm = parts[1].padStart(2, '0')
                        val dd = parts[2].padStart(2, '0')
                        datePart = "$yy/$mm/$dd"
                    }
                }
            } else {
                val cal = Calendar.getInstance(TimeZone.getTimeZone("GMT+05:00")).apply {
                    add(Calendar.DAY_OF_YEAR, 30)
                }
                val yy = (cal.get(Calendar.YEAR) % 100).toString().padStart(2, '0')
                val mm = (cal.get(Calendar.MONTH) + 1).toString().padStart(2, '0')
                val dd = cal.get(Calendar.DAY_OF_MONTH).toString().padStart(2, '0')
                datePart = "$yy/$mm/$dd"
            }
            "$statusPrefix$prefixCode$datePart"
        }

        var validCity: String? = user.city?.trim()?.takeIf { it.isNotEmpty() && !it.equals("city", ignoreCase = true) }
        if (validCity == null) {
            validCity = extractCityFromContactName(existingContactName)
                ?.takeIf { !it.equals("city", ignoreCase = true) }
        }
        if (validCity == null) {
            validCity = extractCityFromContactName(user.displayName)
                ?.takeIf { !it.equals("city", ignoreCase = true) }
        }
        val targetCity = validCity ?: "City"

        var baseName = existingContactName?.trim()
            ?.replaceFirst(prefixRegex, "")
            ?.trim()
            .orEmpty()
        if (baseName.isEmpty()) {
            val fallback = user.displayName.trim().ifBlank {
                user.email.substringBefore("@").ifBlank {
                    user.phone?.trim()?.let { "User ($it)" } ?: "User"
                }
            }
            baseName = fallback.replaceFirst(prefixRegex, "").trim()
        }

        val formattedRest = formatNameWithCity(baseName, targetCity)
        return "$newPrefix $formattedRest"
    }

    fun extractContactPrefix(contactName: String): String {
        if (contactName.isBlank()) return ""
        return prefixRegex.find(contactName.trim())?.value?.trim().orEmpty()
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun fetchGoogleContactsConfig(): GoogleContactsConfig {
        val snap = db.collection("settings").document("google_contacts").get().await()
        if (!snap.exists()) return GoogleContactsConfig()
        val data = snap.data ?: return GoogleContactsConfig()
        val pendingMap = data["pendingContacts"] as? Map<String, Any?> ?: emptyMap()
        val expiryVal = (data["expiry"] as? Number)?.toLong()
            ?: data["expiry"]?.toString()?.toLongOrNull()
            ?: 0L
        val token = data["accessToken"]?.toString()?.takeIf { it.isNotBlank() }
        val email = data["email"]?.toString()?.takeIf { it.isNotBlank() }
        val hasRefresh = !data["refreshToken"]?.toString().isNullOrBlank()
        val isAuth = data["isAuthorized"] != false && (token != null || hasRefresh || email != null)
        return GoogleContactsConfig(
            connected = isAuth,
            email = email,
            accessToken = token,
            expiryMillis = expiryVal,
            hasRefreshToken = hasRefresh,
            updatedAt = data["updatedAt"]?.toString(),
            pendingSyncUids = pendingMap.keys.toList()
        )
    }

    suspend fun getValidAccessToken(): Result<String> {
        val cfg = fetchGoogleContactsConfig()
        val bufferMs = 2 * 60 * 1000L
        val now = System.currentTimeMillis()
        if (!cfg.accessToken.isNullOrBlank() && cfg.expiryMillis > now + bufferMs) {
            return Result.success(cfg.accessToken)
        }
        if (cfg.hasRefreshToken) {
            val refreshed = ApiClient.refreshContactsToken()
            refreshed.onSuccess { json ->
                val fresh = json.optString("accessToken").trim()
                if (fresh.isNotBlank()) return Result.success(fresh)
            }.onFailure { err ->
                if (!cfg.accessToken.isNullOrBlank()) {
                    return Result.success(cfg.accessToken)
                }
                return Result.failure(err)
            }
        }
        return if (!cfg.accessToken.isNullOrBlank()) {
            Result.success(cfg.accessToken)
        } else {
            Result.failure(Exception("Google Contacts is not authorized or refresh token is missing. Authorize on Web Admin once."))
        }
    }

    suspend fun addToPendingContactsSync(user: UserProfile, reason: String = "Sync pending / token refresh needed") {
        if (user.uid.isBlank()) return
        runCatching {
            val item = mapOf(
                "uid" to user.uid,
                "queuedAt" to ChunkCodec.getNowUtcIso(),
                "reason" to reason,
                "attempts" to 0,
                "user" to mapOf(
                    "uid" to user.uid,
                    "displayName" to user.displayName,
                    "email" to user.email,
                    "phone" to user.phone,
                    "city" to user.city,
                    "role" to user.role,
                    "status" to user.status,
                    "expiryDate" to user.expiryDate
                )
            )
            db.collection("settings").document("google_contacts").set(
                mapOf(
                    "pendingContacts" to mapOf(user.uid to item),
                    "updatedAt" to ChunkCodec.getNowUtcIso()
                ),
                SetOptions.merge()
            ).await()
        }
    }

    suspend fun removeFromPendingContactsSync(uid: String) {
        if (uid.isBlank()) return
        runCatching {
            db.collection("settings").document("google_contacts")
                .update(
                    mapOf(
                        "pendingContacts.$uid" to FieldValue.delete(),
                        "updatedAt" to ChunkCodec.getNowUtcIso()
                    )
                ).await()
        }
    }

    private fun parsePersonJson(obj: JSONObject): GoogleContactPerson {
        val namesArr = obj.optJSONArray("names")
        var displayName = ""
        var givenName = ""
        var familyName = ""
        if (namesArr != null && namesArr.length() > 0) {
            val p = namesArr.optJSONObject(0)
            if (p != null) {
                givenName = p.optString("givenName")
                familyName = p.optString("familyName")
                val combined = listOf(givenName, familyName).filter { it.isNotBlank() }.joinToString(" ").trim()
                displayName = p.optString("displayName").ifBlank { combined }.ifBlank { givenName }
            }
        }
        val phones = mutableListOf<String>()
        val phonesArr = obj.optJSONArray("phoneNumbers")
        if (phonesArr != null) {
            for (i in 0 until phonesArr.length()) {
                val pObj = phonesArr.optJSONObject(i) ?: continue
                val v = pObj.optString("value").ifBlank { pObj.optString("canonicalForm") }
                if (v.isNotBlank()) phones.add(v)
            }
        }
        val emails = mutableListOf<String>()
        val emailsArr = obj.optJSONArray("emailAddresses")
        if (emailsArr != null) {
            for (i in 0 until emailsArr.length()) {
                val eObj = emailsArr.optJSONObject(i) ?: continue
                val v = eObj.optString("value")
                if (v.isNotBlank()) emails.add(v)
            }
        }
        var dobString: String? = null
        val bArr = obj.optJSONArray("birthdays")
        if (bArr != null && bArr.length() > 0) {
            val b = bArr.optJSONObject(0)
            val dateObj = b?.optJSONObject("date")
            if (dateObj != null) {
                val y = dateObj.optInt("year", 0)
                val m = dateObj.optInt("month", 0)
                val d = dateObj.optInt("day", 0)
                if (y > 0 && m > 0 && d > 0) {
                    dobString = String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
                }
            } else {
                val text = b?.optString("text").orEmpty().trim()
                if (Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(text)) dobString = text
            }
        }
        val memberships = mutableListOf<String>()
        val mArr = obj.optJSONArray("memberships")
        if (mArr != null) {
            for (i in 0 until mArr.length()) {
                val g = mArr.optJSONObject(i)
                    ?.optJSONObject("contactGroupMembership")
                    ?.optString("contactGroupResourceName")
                if (!g.isNullOrBlank()) memberships.add(g)
            }
        }
        return GoogleContactPerson(
            resourceName = obj.optString("resourceName"),
            etag = obj.optString("etag").ifBlank { "*" },
            displayName = displayName,
            givenName = givenName,
            familyName = familyName,
            phones = phones,
            emails = emails,
            dobString = dobString,
            membershipGroupResourceNames = memberships
        )
    }

    suspend fun fetchAllGoogleContacts(accessToken: String): Result<List<GoogleContactPerson>> {
        val all = mutableListOf<GoogleContactPerson>()
        var pageToken: String? = null
        do {
            var url = "https://people.googleapis.com/v1/people/me/connections?personFields=names,phoneNumbers,emailAddresses,birthdays,memberships&pageSize=1000"
            if (!pageToken.isNullOrBlank()) {
                url += "&pageToken=${URLEncoder.encode(pageToken, "UTF-8")}"
            }
            val res = ApiClient.requestJsonWithBearer("GET", url, accessToken)
            val json = res.getOrElse { return Result.failure(it) }
            val arr = json.optJSONArray("connections")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { all.add(parsePersonJson(it)) }
                }
            }
            pageToken = json.optString("nextPageToken").takeIf { it.isNotBlank() && it != "null" }
        } while (pageToken != null)
        return Result.success(all)
    }

    fun isPhoneMatch(userPhone: String?, person: GoogleContactPerson): Boolean {
        if (userPhone.isNullOrBlank() || person.phones.isEmpty()) return false
        val targetNorm = normalizePhone(userPhone)
        val targetDigits = convertToAsciiDigits(userPhone).filter { it.isDigit() }
        if (targetDigits.isEmpty()) return false
        val targetLast10 = if (targetDigits.length >= 10) targetDigits.takeLast(10) else ""
        val targetLast9 = if (targetDigits.length >= 9) targetDigits.takeLast(9) else ""

        for (p in person.phones) {
            val cNorm = normalizePhone(p)
            val cDigits = convertToAsciiDigits(p).filter { it.isDigit() }
            if (cDigits.isEmpty()) continue
            if (targetNorm.normalized.isNotEmpty() && cNorm.normalized == targetNorm.normalized) return true
            if (targetNorm.matchKey.isNotEmpty() && cNorm.matchKey == targetNorm.matchKey) return true
            if (targetLast10.isNotEmpty() && cDigits.length >= 10 && cDigits.takeLast(10) == targetLast10) return true
            if (targetLast9.isNotEmpty() && cDigits.length >= 9 && cDigits.takeLast(9) == targetLast9) return true
        }
        return false
    }

    fun isEmailMatch(userEmail: String?, person: GoogleContactPerson): Boolean {
        if (userEmail.isNullOrBlank() || person.emails.isEmpty()) return false
        val target = userEmail.trim().lowercase(Locale.US)
        if (!target.contains("@") || target.endsWith("@moviznow.com")) return false
        return person.emails.any { it.trim().lowercase(Locale.US) == target }
    }

    fun findMatchingContact(user: UserProfile, connections: List<GoogleContactPerson>): GoogleContactPerson? {
        if (!user.phone.isNullOrBlank()) {
            connections.firstOrNull { isPhoneMatch(user.phone, it) }?.let { return it }
        }
        if (user.email.contains("@") && !user.email.endsWith("@moviznow.com")) {
            connections.firstOrNull { isEmailMatch(user.email, it) }?.let { return it }
        }
        return null
    }

    suspend fun getOrCreateContactGroup(groupName: String, accessToken: String): String? {
        groupResourceCache[groupName]?.let { return it }
        val listRes = ApiClient.requestJsonWithBearer(
            "GET",
            "https://people.googleapis.com/v1/contactGroups?pageSize=1000",
            accessToken
        )
        listRes.onSuccess { json ->
            val arr = json.optJSONArray("contactGroups")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val g = arr.optJSONObject(i) ?: continue
                    val name = g.optString("name")
                    val fName = g.optString("formattedName")
                    val rName = g.optString("resourceName")
                    if ((name == groupName || fName == groupName) && rName.isNotBlank()) {
                        groupResourceCache[groupName] = rName
                        return rName
                    }
                }
            }
        }
        val createBody = JSONObject().put("contactGroup", JSONObject().put("name", groupName))
        val createRes = ApiClient.requestJsonWithBearer(
            "POST",
            "https://people.googleapis.com/v1/contactGroups",
            accessToken,
            createBody
        )
        createRes.onSuccess { json ->
            val rName = json.optString("resourceName")
            if (rName.isNotBlank()) {
                groupResourceCache[groupName] = rName
                return rName
            }
        }
        return null
    }

    private fun buildGoogleBirthdayArray(dob: String?): JSONArray? {
        if (dob.isNullOrBlank()) return null
        val clean = dob.substringBefore("T").trim()
        val parts = clean.split("-")
        if (parts.size != 3) return null
        val y = parts[0].toIntOrNull() ?: return null
        val m = parts[1].toIntOrNull()?.takeIf { it in 1..12 } ?: return null
        val d = parts[2].toIntOrNull()?.takeIf { it in 1..31 } ?: return null
        return JSONArray().put(
            JSONObject().put(
                "date",
                JSONObject().put("year", y).put("month", m).put("day", d)
            )
        )
    }

    private fun buildMembershipsArray(
        existingGroupIds: List<String>,
        extraGroupId: String?
    ): JSONArray {
        val set = linkedSetOf("contactGroups/myContacts")
        set.addAll(existingGroupIds.filter { it.isNotBlank() })
        if (!extraGroupId.isNullOrBlank()) set.add(extraGroupId)
        return JSONArray().apply {
            set.forEach { gid ->
                put(
                    JSONObject().put(
                        "contactGroupMembership",
                        JSONObject().put("contactGroupResourceName", gid)
                    )
                )
            }
        }
    }

    suspend fun compareUsersWithGoogleContacts(
        users: List<UserProfile>,
        accessToken: String
    ): Result<ContactsComparisonReport> {
        val connections = fetchAllGoogleContacts(accessToken).getOrElse { return Result.failure(it) }
        val mismatches = mutableListOf<ContactComparisonItem>()
        val missing = mutableListOf<ContactComparisonItem>()
        val synced = mutableListOf<ContactComparisonItem>()

        for (user in users) {
            if (user.phone.isNullOrBlank() && user.email.isBlank()) continue
            val normalized = normalizePhone(user.phone).normalized
            val match = findMatchingContact(user, connections)
            if (match == null) {
                val expected = formatContactName(user)
                missing.add(
                    ContactComparisonItem(
                        user = user,
                        status = "missing",
                        currentGoogleName = "(Not saved in Google Contacts)",
                        expectedTargetName = expected,
                        changeReason = "New contact: Not yet saved in Google Contacts",
                        oldPrefix = "",
                        newPrefix = extractContactPrefix(expected),
                        phone = user.phone.orEmpty(),
                        normalizedPhone = normalized
                    )
                )
                continue
            }

            val currentName = match.displayName
            val expected = formatContactName(user, currentName)
            val oldPrefix = extractContactPrefix(currentName)
            val newPrefix = extractContactPrefix(expected)

            if (currentName.trim() != expected.trim()) {
                val oldClean = oldPrefix.uppercase(Locale.US)
                val newClean = newPrefix.uppercase(Locale.US)
                val reason = if (oldClean != newClean) {
                    val oldTier = oldClean.replace("EXD", "").trim().take(2)
                    val newTier = newClean.replace("EXD", "").trim().take(2)
                    when {
                        oldClean.contains("PENDING") && !newClean.contains("PENDING") -> "Activated: $oldPrefix -> $newPrefix"
                        !oldClean.contains("PENDING") && newClean.contains("PENDING") -> "Pending status: $oldPrefix -> $newPrefix"
                        oldTier.isNotEmpty() && newTier.isNotEmpty() && oldTier != newTier ->
                            "Role prefix replacement: $oldTier -> $newTier (${user.role.uppercase(Locale.US)})"
                        !oldClean.startsWith("EXD") && newClean.startsWith("EXD") ->
                            "Status expired: Needs \"Exd\" prefix (${user.status})"
                        oldClean.startsWith("EXD") && !newClean.startsWith("EXD") ->
                            "Status active: Remove \"Exd\" prefix (${user.status})"
                        else -> "Prefix updated: $oldPrefix -> $newPrefix"
                    }
                } else {
                    val oldCity = extractCityFromContactName(currentName)
                    val newCity = extractCityFromContactName(expected)
                    if (oldCity != newCity) "City updated: (${oldCity ?: "None"}) -> (${newCity ?: "City"})"
                    else "Name format updated"
                }
                mismatches.add(
                    ContactComparisonItem(
                        user = user,
                        status = "mismatch",
                        googlePerson = match,
                        currentGoogleName = currentName,
                        expectedTargetName = expected,
                        changeReason = reason,
                        oldPrefix = oldPrefix,
                        newPrefix = newPrefix,
                        phone = user.phone.orEmpty(),
                        normalizedPhone = normalized
                    )
                )
            } else {
                synced.add(
                    ContactComparisonItem(
                        user = user,
                        status = "synced",
                        googlePerson = match,
                        currentGoogleName = currentName,
                        expectedTargetName = expected,
                        changeReason = "Synced & correctly formatted",
                        oldPrefix = oldPrefix,
                        newPrefix = newPrefix,
                        phone = user.phone.orEmpty(),
                        normalizedPhone = normalized
                    )
                )
            }
        }

        return Result.success(
            ContactsComparisonReport(
                totalChecked = missing.size + mismatches.size + synced.size,
                mismatches = mismatches,
                missing = missing,
                synced = synced
            )
        )
    }

    suspend fun syncSingleUserContact(
        user: UserProfile,
        accessToken: String,
        cachedConnections: List<GoogleContactPerson>? = null
    ): SingleContactSyncResult {
        if (user.phone.isNullOrBlank() && user.email.isBlank()) {
            return SingleContactSyncResult(false, error = "User has no phone or email address")
        }
        val normalized = normalizePhone(user.phone).normalized
        if (normalized.isBlank() && (user.email.isBlank() || user.email.endsWith("@moviznow.com"))) {
            return SingleContactSyncResult(false, phoneUsed = user.phone.orEmpty(), error = "Invalid phone format and no valid email")
        }

        val connections = cachedConnections ?: fetchAllGoogleContacts(accessToken).getOrElse { err ->
            val msg = err.message.orEmpty()
            return SingleContactSyncResult(
                success = false,
                error = msg,
                isTokenError = msg.contains("401") || msg.contains("UNAUTHENTICATED", ignoreCase = true)
            )
        }

        val nameForAvatar = user.effectiveName
        val photoUrl = user.photoURL?.trim()?.takeIf { it.isNotBlank() }
            ?: "https://ui-avatars.com/api/?name=${URLEncoder.encode(nameForAvatar, "UTF-8")}&background=random&size=500"

        val existing = findMatchingContact(user, connections)
        if (existing != null) {
            val formattedName = formatContactName(user, existing.displayName)
            val modifiedGroupId = getOrCreateContactGroup("Modified by MovizNow", accessToken)
            val memberships = buildMembershipsArray(existing.membershipGroupResourceNames, modifiedGroupId)
            val phones = if (existing.phones.isNotEmpty()) existing.phones else listOfNotNull(normalized.takeIf { it.isNotBlank() })
            val emails = if (user.email.isNotBlank() && !user.email.endsWith("@moviznow.com")) {
                listOf(user.email.trim())
            } else {
                existing.emails
            }
            val birthdays = buildGoogleBirthdayArray(user.dob)

            val body = JSONObject().apply {
                put("resourceName", existing.resourceName)
                put("etag", existing.etag.ifBlank { "*" })
                put("names", JSONArray().put(JSONObject().put("givenName", formattedName).put("familyName", "").put("middleName", "")))
                put("phoneNumbers", JSONArray().apply { phones.forEach { put(JSONObject().put("value", it)) } })
                put("emailAddresses", JSONArray().apply { emails.forEach { put(JSONObject().put("value", it)) } })
                if (birthdays != null) put("birthdays", birthdays)
                put("memberships", memberships)
            }
            val url = "https://people.googleapis.com/v1/${existing.resourceName}:updateContact?updatePersonFields=names,phoneNumbers,emailAddresses,birthdays,memberships"
            var res = ApiClient.requestJsonWithBearer("PATCH", url, accessToken, body)
            if (res.isFailure) {
                val fallbackUrl = "https://people.googleapis.com/v1/${existing.resourceName}:updateContact?updatePersonFields=names,phoneNumbers,emailAddresses"
                body.remove("memberships")
                body.put("etag", "*")
                res = ApiClient.requestJsonWithBearer("PATCH", fallbackUrl, accessToken, body)
            }
            if (res.isFailure) {
                val errMsg = res.exceptionOrNull()?.message.orEmpty()
                return SingleContactSyncResult(
                    success = false,
                    contactName = formattedName,
                    phoneUsed = normalized,
                    error = errMsg,
                    isTokenError = errMsg.contains("401") || errMsg.contains("UNAUTHENTICATED", ignoreCase = true)
                )
            }

            // Backfill missing email/dob/city on Firestore if Google Contact had them
            if (user.uid.isNotBlank()) {
                val backfill = mutableMapOf<String, Any>()
                val extractedEmail = existing.emails.firstOrNull { it.isNotBlank() }
                if ((user.email.isBlank() || user.email.endsWith("@moviznow.com")) && !extractedEmail.isNullOrBlank()) {
                    backfill["email"] = extractedEmail
                }
                if (user.dob.isNullOrBlank() && !existing.dobString.isNullOrBlank()) {
                    backfill["dob"] = existing.dobString
                }
                val extractedCity = extractCityFromContactName(existing.displayName)
                if (user.city.isNullOrBlank() && !extractedCity.isNullOrBlank() && !extractedCity.equals("City", ignoreCase = true)) {
                    backfill["city"] = extractedCity
                }
                if (backfill.isNotEmpty()) {
                    runCatching { db.collection("users").document(user.uid).update(backfill).await() }
                }
            }

            val photoOk = runCatching {
                ApiClient.updateGoogleContactPhoto(existing.resourceName, photoUrl, accessToken).isSuccess
            }.getOrDefault(false)
            removeFromPendingContactsSync(user.uid)

            return SingleContactSyncResult(
                success = true,
                updated = true,
                photoUpdated = photoOk,
                contactName = formattedName,
                phoneUsed = normalized
            )
        } else {
            val formattedName = formatContactName(user)
            val createdGroupId = getOrCreateContactGroup("Created by MovizNow", accessToken)
            val memberships = buildMembershipsArray(emptyList(), createdGroupId)
            val body = JSONObject().apply {
                put("names", JSONArray().put(JSONObject().put("givenName", formattedName).put("familyName", "").put("middleName", "")))
                if (normalized.isNotBlank()) {
                    put("phoneNumbers", JSONArray().put(JSONObject().put("value", normalized)))
                }
                if (user.email.isNotBlank() && !user.email.endsWith("@moviznow.com")) {
                    put("emailAddresses", JSONArray().put(JSONObject().put("value", user.email.trim())))
                }
                buildGoogleBirthdayArray(user.dob)?.let { put("birthdays", it) }
                put("memberships", memberships)
            }
            var res = ApiClient.requestJsonWithBearer("POST", "https://people.googleapis.com/v1/people:createContact", accessToken, body)
            if (res.isFailure) {
                body.remove("memberships")
                res = ApiClient.requestJsonWithBearer("POST", "https://people.googleapis.com/v1/people:createContact", accessToken, body)
            }
            if (res.isFailure) {
                val errMsg = res.exceptionOrNull()?.message.orEmpty()
                return SingleContactSyncResult(
                    success = false,
                    contactName = formattedName,
                    phoneUsed = normalized,
                    error = errMsg,
                    isTokenError = errMsg.contains("401") || errMsg.contains("UNAUTHENTICATED", ignoreCase = true)
                )
            }
            val createdResource = res.getOrNull()?.optString("resourceName").orEmpty()
            val photoOk = if (createdResource.isNotBlank()) {
                runCatching { ApiClient.updateGoogleContactPhoto(createdResource, photoUrl, accessToken).isSuccess }.getOrDefault(false)
            } else false
            removeFromPendingContactsSync(user.uid)

            return SingleContactSyncResult(
                success = true,
                created = true,
                photoUpdated = photoOk,
                contactName = formattedName,
                phoneUsed = normalized
            )
        }
    }

    suspend fun batchSyncUsersContacts(
        users: List<UserProfile>,
        accessToken: String,
        onProgress: (Int, Int) -> Unit = { _, _ -> }
    ): BatchContactSyncResult {
        if (users.isEmpty()) return BatchContactSyncResult()
        val connections = fetchAllGoogleContacts(accessToken).getOrElse { err ->
            return BatchContactSyncResult(total = users.size, failed = users.size, errors = listOf(err.message ?: "Failed loading Google Contacts"))
        }

        val createdGroupId = getOrCreateContactGroup("Created by MovizNow", accessToken)
        val modifiedGroupId = getOrCreateContactGroup("Modified by MovizNow", accessToken)

        data class CreateOp(val user: UserProfile, val personJson: JSONObject)
        data class UpdateOp(val user: UserProfile, val resourceName: String, val personJson: JSONObject)

        val toCreate = mutableListOf<CreateOp>()
        val toUpdate = mutableListOf<UpdateOp>()
        val errors = mutableListOf<String>()
        var createdCount = 0
        var updatedCount = 0
        var failedCount = 0

        for (user in users) {
            if (user.phone.isNullOrBlank() && user.email.isBlank()) {
                failedCount++
                errors.add("${user.effectiveName}: Missing phone and email")
                continue
            }
            val normalized = normalizePhone(user.phone).normalized
            val existing = findMatchingContact(user, connections)
            if (existing != null) {
                val formattedName = formatContactName(user, existing.displayName)
                val phones = if (normalized.isNotBlank()) listOf(normalized) else existing.phones
                val emails = if (user.email.isNotBlank() && !user.email.endsWith("@moviznow.com")) {
                    listOf(user.email.trim())
                } else existing.emails
                val person = JSONObject().apply {
                    put("etag", existing.etag.ifBlank { "*" })
                    put("names", JSONArray().put(JSONObject().put("givenName", formattedName).put("familyName", "").put("middleName", "")))
                    put("phoneNumbers", JSONArray().apply { phones.forEach { put(JSONObject().put("value", it)) } })
                    put("emailAddresses", JSONArray().apply { emails.forEach { put(JSONObject().put("value", it)) } })
                    buildGoogleBirthdayArray(user.dob)?.let { put("birthdays", it) }
                    put("memberships", buildMembershipsArray(existing.membershipGroupResourceNames, modifiedGroupId))
                }
                toUpdate.add(UpdateOp(user, existing.resourceName, person))
            } else {
                val formattedName = formatContactName(user)
                val person = JSONObject().apply {
                    put("names", JSONArray().put(JSONObject().put("givenName", formattedName).put("familyName", "").put("middleName", "")))
                    if (normalized.isNotBlank()) put("phoneNumbers", JSONArray().put(JSONObject().put("value", normalized)))
                    if (user.email.isNotBlank() && !user.email.endsWith("@moviznow.com")) {
                        put("emailAddresses", JSONArray().put(JSONObject().put("value", user.email.trim())))
                    }
                    buildGoogleBirthdayArray(user.dob)?.let { put("birthdays", it) }
                    put("memberships", buildMembershipsArray(emptyList(), createdGroupId))
                }
                toCreate.add(CreateOp(user, person))
            }
        }

        val totalOps = (toCreate.size + toUpdate.size).coerceAtLeast(1)
        var doneOps = 0
        val chunkSize = 50

        for (chunk in toCreate.chunked(chunkSize)) {
            val body = JSONObject().apply {
                put("contacts", JSONArray().apply { chunk.forEach { put(JSONObject().put("contactPerson", it.personJson)) } })
                put("readMask", "names,phoneNumbers,emailAddresses,birthdays,memberships")
            }
            val res = ApiClient.requestJsonWithBearer("POST", "https://people.googleapis.com/v1/people:batchCreateContacts", accessToken, body)
            if (res.isSuccess) {
                val arr = res.getOrNull()?.optJSONArray("createdPeople")
                createdCount += arr?.length() ?: chunk.size
                chunk.forEach { removeFromPendingContactsSync(it.user.uid) }
            } else {
                for (op in chunk) {
                    val single = syncSingleUserContact(op.user, accessToken, connections)
                    if (single.success) createdCount++ else {
                        failedCount++
                        errors.add("${op.user.effectiveName}: ${single.error}")
                    }
                }
            }
            doneOps += chunk.size
            onProgress(doneOps, totalOps)
        }

        for (chunk in toUpdate.chunked(chunkSize)) {
            val mapObj = JSONObject()
            chunk.forEach { mapObj.put(it.resourceName, it.personJson) }
            val body = JSONObject().apply {
                put("contacts", mapObj)
                put("updateMask", "names,phoneNumbers,emailAddresses,birthdays,memberships")
                put("readMask", "names,phoneNumbers,emailAddresses,birthdays,memberships")
            }
            val res = ApiClient.requestJsonWithBearer("POST", "https://people.googleapis.com/v1/people:batchUpdateContacts", accessToken, body)
            if (res.isSuccess) {
                val updMap = res.getOrNull()?.optJSONObject("updateResult")
                updatedCount += updMap?.length() ?: chunk.size
                chunk.forEach { removeFromPendingContactsSync(it.user.uid) }
            } else {
                for (op in chunk) {
                    val single = syncSingleUserContact(op.user, accessToken, connections)
                    if (single.success) updatedCount++ else {
                        failedCount++
                        errors.add("${op.user.effectiveName}: ${single.error}")
                    }
                }
            }
            doneOps += chunk.size
            onProgress(doneOps, totalOps)
        }

        return BatchContactSyncResult(
            total = users.size,
            synced = createdCount + updatedCount,
            created = createdCount,
            updated = updatedCount,
            failed = failedCount,
            errors = errors
        )
    }
}
