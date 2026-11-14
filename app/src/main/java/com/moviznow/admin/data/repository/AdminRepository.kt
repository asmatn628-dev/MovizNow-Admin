package com.moviznow.admin.data.repository

import android.app.Activity
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.firebase.MovizNowFirebase
import com.moviznow.admin.data.model.AppCollection
import com.moviznow.admin.data.model.AppNotification
import com.moviznow.admin.data.model.AppSettings
import com.moviznow.admin.data.model.BankAccount
import com.moviznow.admin.data.model.CartItem
import com.moviznow.admin.data.model.ClickHistoryEntry
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.DEFAULT_ADMIN_TABS_ORDER
import com.moviznow.admin.data.model.EmailSettings
import com.moviznow.admin.data.model.Genre
import com.moviznow.admin.data.model.IncomeRecord
import com.moviznow.admin.data.model.Language
import com.moviznow.admin.data.model.LinkDef
import com.moviznow.admin.data.model.MovieRequestRecord
import com.moviznow.admin.data.model.NotificationTemplate
import com.moviznow.admin.data.model.OrderRecord
import com.moviznow.admin.data.model.Quality
import com.moviznow.admin.data.model.ReportedLinkRecord
import com.moviznow.admin.data.model.ServiceAccountsConfig
import com.moviznow.admin.data.model.SyncTargetAccount
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.data.model.WhatsAppLookupResult
import com.moviznow.admin.data.model.WhitelistedPhoneEntry
import com.moviznow.admin.data.remote.ApiClient
import kotlinx.coroutines.tasks.await
import java.util.Locale
import java.util.UUID

class AdminRepository {

    private val auth get() = MovizNowFirebase.auth
    private val db get() = MovizNowFirebase.db
    private val allowedAdminRoles = setOf("owner", "admin", "manager", "user_manager", "content_manager")

    fun getCurrentFirebaseUser() = auth.currentUser

    suspend fun signInWithEmail(email: String, password: String): Result<UserProfile> {
        return try {
            val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
            val fbUser = result.user ?: return Result.failure(Exception("Authentication failed"))
            val profile = fetchOrBuildAdminProfile(fbUser.uid, fbUser.email.orEmpty(), fbUser.displayName.orEmpty())
                ?: return Result.failure(Exception("Access Denied: Your account does not have admin privileges."))
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signInWithGoogleIdToken(idToken: String): Result<UserProfile> {
        return try {
            val cred = GoogleAuthProvider.getCredential(idToken, null)
            val result = auth.signInWithCredential(cred).await()
            val fbUser = result.user ?: return Result.failure(Exception("Google authentication failed"))
            val profile = fetchOrBuildAdminProfile(fbUser.uid, fbUser.email.orEmpty(), fbUser.displayName.orEmpty())
                ?: run {
                    auth.signOut()
                    return Result.failure(Exception("Access Denied: ${fbUser.email ?: "This account"} does not have admin privileges."))
                }
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signInWithGoogleOAuth(activity: Activity): Result<UserProfile> {
        return try {
            val provider = OAuthProvider.newBuilder("google.com")
                .addCustomParameter("prompt", "select_account")
                .build()
            val pending = auth.pendingAuthResult
            val result = if (pending != null) {
                pending.await()
            } else {
                auth.startActivityForSignInWithProvider(activity, provider).await()
            }
            val fbUser = result.user ?: return Result.failure(Exception("Google OAuth sign in failed"))
            val profile = fetchOrBuildAdminProfile(fbUser.uid, fbUser.email.orEmpty(), fbUser.displayName.orEmpty())
                ?: run {
                    auth.signOut()
                    return Result.failure(Exception("Access Denied: ${fbUser.email ?: "This account"} does not have admin privileges."))
                }
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun lookupWhatsAppAccount(rawPhone: String): Result<WhatsAppLookupResult> {
        return try {
            val stdPhone = ChunkCodec.standardizePhone(rawPhone)
            if (stdPhone.isBlank() || stdPhone.filter { it.isDigit() }.length < 10) {
                return Result.failure(Exception("Enter a valid WhatsApp number (e.g. 03001234567)."))
            }

            var isWhitelisted = MovizNowFirebase.ADMIN_PHONES.contains(stdPhone)
            var matchedUid: String? = null

            val wlSnap = try {
                db.collection("settings").document("whitelisted_phones").get().await()
            } catch (_: Exception) {
                null
            }
            val wlData = wlSnap?.data
            if (wlData != null) {
                val lists = listOfNotNull(
                    wlData["numbers"] as? List<*>,
                    wlData["phones"] as? List<*>,
                    wlData["whitelist"] as? List<*>
                ).flatten()
                for (entry in lists) {
                    when (entry) {
                        is String -> {
                            val parts = entry.split(":")
                            val p = ChunkCodec.standardizePhone(parts.firstOrNull())
                            if (p == stdPhone) {
                                isWhitelisted = true
                                matchedUid = parts.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
                                break
                            }
                        }
                        is Map<*, *> -> {
                            val p = ChunkCodec.standardizePhone((entry["number"] ?: entry["phone"])?.toString())
                            if (p == stdPhone) {
                                isWhitelisted = true
                                matchedUid = entry["uid"]?.toString()?.takeIf { it.isNotBlank() }
                                break
                            }
                        }
                    }
                }
                if (matchedUid == null) {
                    val phoneToUid = wlData["phoneToUid"] as? Map<*, *>
                    phoneToUid?.forEach { (k, v) ->
                        if (ChunkCodec.standardizePhone(k?.toString()) == stdPhone) {
                            isWhitelisted = true
                            matchedUid = v?.toString()?.takeIf { it.isNotBlank() }
                        }
                    }
                }
            }

            var userData: Map<String, Any?>? = null
            if (!matchedUid.isNullOrBlank()) {
                val doc = db.collection("users").document(matchedUid!!).get().await()
                if (doc.exists()) {
                    userData = doc.data
                }
            }
            if (userData == null) {
                val phoneVariants = listOf(stdPhone, rawPhone.trim(), stdPhone.removePrefix("+"), "0${stdPhone.removePrefix("+92")}").distinct()
                for (variant in phoneVariants) {
                    if (variant.isBlank()) continue
                    val qSnap = try {
                        db.collection("users").whereEqualTo("phone", variant).limit(5).get().await()
                    } catch (_: Exception) {
                        null
                    }
                    val adminDoc = qSnap?.documents?.firstOrNull { d ->
                        val r = d.getString("role")?.lowercase(Locale.US).orEmpty()
                        allowedAdminRoles.contains(r)
                    } ?: qSnap?.documents?.firstOrNull()
                    if (adminDoc != null) {
                        matchedUid = adminDoc.id
                        userData = adminDoc.data
                        break
                    }
                }
            }

            val email = userData?.get("email")?.toString().orEmpty()
            val displayName = userData?.get("displayName")?.toString().orEmpty()
            val role = userData?.get("role")?.toString() ?: "user"
            val status = userData?.get("status")?.toString() ?: "pending"
            val hasPassword = userData?.get("hasPassword") == true
            val isGoogleUser = email.isNotBlank() && !email.endsWith("@moviznow.com")

            if (!isWhitelisted && !allowedAdminRoles.contains(role)) {
                return Result.failure(Exception("This WhatsApp number is not whitelisted for admin login."))
            }
            if (matchedUid.isNullOrBlank() || userData == null) {
                return Result.failure(Exception("No admin profile found linked to $stdPhone."))
            }
            val emailLower = email.lowercase(Locale.US)
            if (!allowedAdminRoles.contains(role) && !MovizNowFirebase.ADMIN_EMAILS.contains(emailLower)) {
                return Result.failure(Exception("Access Denied: Linked account is not an admin/manager."))
            }

            Result.success(
                WhatsAppLookupResult(
                    isWhitelisted = isWhitelisted,
                    standardizedPhone = stdPhone,
                    uid = matchedUid,
                    email = email,
                    displayName = displayName.ifBlank { stdPhone },
                    hasPassword = hasPassword || isGoogleUser,
                    isGoogleUser = isGoogleUser,
                    role = role,
                    status = status
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signInWithWhatsAppPassword(
        phone: String,
        accountEmail: String?,
        password: String
    ): Result<UserProfile> {
        return try {
            val stdPhone = ChunkCodec.standardizePhone(phone)
            val stdDigits = stdPhone.filter { it.isDigit() }
            val rawDigits = phone.filter { it.isDigit() }
            val candidates = linkedSetOf<String>()
            if (!accountEmail.isNullOrBlank() && accountEmail.contains("@")) {
                candidates.add(accountEmail.trim().lowercase(Locale.US))
            }
            if (stdDigits.isNotBlank()) candidates.add("$stdDigits@moviznow.com")
            if (rawDigits.isNotBlank()) candidates.add("$rawDigits@moviznow.com")
            if (stdDigits.startsWith("92") && stdDigits.length == 12) {
                candidates.add("0${stdDigits.substring(2)}@moviznow.com")
            }

            var lastError: Exception? = null
            for (cand in candidates) {
                try {
                    val res = auth.signInWithEmailAndPassword(cand, password).await()
                    val fbUser = res.user ?: continue
                    val profile = fetchOrBuildAdminProfile(fbUser.uid, fbUser.email.orEmpty(), fbUser.displayName.orEmpty())
                        ?: run {
                            auth.signOut()
                            return Result.failure(Exception("Access Denied: Your account does not have admin privileges."))
                        }
                    return Result.success(profile)
                } catch (e: Exception) {
                    lastError = e
                }
            }
            Result.failure(lastError ?: Exception("Incorrect password for WhatsApp login."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun signInWithCustomToken(token: String): Result<UserProfile> {
        return try {
            val result = auth.signInWithCustomToken(token).await()
            val fbUser = result.user ?: return Result.failure(Exception("Custom token login failed"))
            val profile = fetchOrBuildAdminProfile(fbUser.uid, fbUser.email.orEmpty(), fbUser.displayName.orEmpty())
                ?: run {
                    auth.signOut()
                    return Result.failure(Exception("Access Denied: Account does not have admin privileges."))
                }
            Result.success(profile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        return try {
            auth.sendPasswordResetEmail(email.trim()).await()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun signOut() {
        auth.signOut()
    }

    suspend fun fetchOrBuildAdminProfile(uid: String, email: String, fallbackName: String): UserProfile? {
        val emailLower = email.lowercase(Locale.US)
        val snap = try {
            db.collection("users").document(uid).get().await()
        } catch (_: Exception) {
            null
        }
        val docUser = snap?.data?.let { parseUserMap(uid, it, emptySet()) }
        val resolved = docUser ?: UserProfile(
            uid = uid,
            email = email,
            displayName = fallbackName.ifBlank { email.substringBefore("@") },
            role = when {
                emailLower == MovizNowFirebase.OWNER_EMAIL -> "owner"
                MovizNowFirebase.ADMIN_EMAILS.contains(emailLower) -> "admin"
                else -> "user"
            },
            status = "active",
            expiryDate = "Lifetime"
        )
        val normalized = ChunkCodec.normalizeUser(resolved)
        return if (allowedAdminRoles.contains(normalized.role) || MovizNowFirebase.ADMIN_EMAILS.contains(emailLower)) {
            normalized
        } else {
            null
        }
    }

    // ==================== WHITELISTED PHONES & CHUNK META ====================

    suspend fun fetchWhitelistedPhones(): Set<String> {
        val entries = fetchWhitelistedPhoneEntries()
        return entries.map { it.standardizedPhone }.toSet()
    }

    suspend fun fetchWhitelistedPhoneEntries(): List<WhitelistedPhoneEntry> {
        val snap = db.collection("settings").document("whitelisted_phones").get().await()
        val data = snap.data ?: return emptyList()
        val rawNumbers = listOfNotNull(
            data["numbers"] as? List<*>,
            data["phones"] as? List<*>,
            data["whitelist"] as? List<*>
        ).flatten()
        val seen = mutableSetOf<String>()
        val result = mutableListOf<WhitelistedPhoneEntry>()
        rawNumbers.forEach { entry ->
            when (entry) {
                is String -> {
                    val parts = entry.split(":")
                    val std = ChunkCodec.standardizePhone(parts.firstOrNull())
                    val uid = parts.getOrNull(1)?.trim()?.takeIf { it.isNotBlank() }
                    if (std.isNotBlank() && seen.add(std)) {
                        result.add(WhitelistedPhoneEntry(entry, std, uid))
                    }
                }
                is Map<*, *> -> {
                    val p = (entry["number"] ?: entry["phone"])?.toString().orEmpty()
                    val std = ChunkCodec.standardizePhone(p)
                    val uid = entry["uid"]?.toString()?.takeIf { it.isNotBlank() }
                    val rawStr = if (!uid.isNullOrBlank()) "$std:$uid" else std
                    if (std.isNotBlank() && seen.add(std)) {
                        result.add(WhitelistedPhoneEntry(rawStr, std, uid))
                    }
                }
            }
        }
        return result
    }

    suspend fun toggleWhitelistPhone(phone: String, uid: String?, whitelist: Boolean): Boolean {
        val std = ChunkCodec.standardizePhone(phone)
        if (std.isBlank()) return false
        val docRef = db.collection("settings").document("whitelisted_phones")
        val snap = docRef.get().await()
        val existing = (snap.get("numbers") as? List<*>)?.mapNotNull { it?.toString() }?.toMutableList() ?: mutableListOf()

        val filtered = existing.filterNot { entry ->
            ChunkCodec.standardizePhone(entry) == std
        }.toMutableList()

        if (whitelist) {
            val formatted = if (!uid.isNullOrBlank()) "$std:$uid" else std
            filtered.add(formatted)
        }

        docRef.set(
            mapOf("numbers" to filtered, "updatedAt" to ChunkCodec.getNowUtcIso()),
            SetOptions.merge()
        ).await()
        return whitelist
    }

    suspend fun fetchChunkMetaVersions(): Map<String, Any?> {
        val snap = db.collection("chunk_meta").document("versions").get().await()
        return snap.data ?: emptyMap()
    }

    suspend fun saveChunkMetaVersions(nextData: Map<String, Any?>, deletedKeys: Set<String>) {
        val writeMap = mutableMapOf<String, Any>()
        nextData.forEach { (k, v) ->
            if (!deletedKeys.contains(k) && v != null) {
                writeMap[k] = v
            }
        }
        deletedKeys.forEach { k ->
            writeMap[k] = FieldValue.delete()
        }
        if (writeMap.isNotEmpty()) {
            db.collection("chunk_meta").document("versions").set(writeMap, SetOptions.merge()).await()
        }
    }

    // ==================== USERS ====================

    suspend fun fetchAllUsers(): List<UserProfile> {
        val whitelistedPhones = try { fetchWhitelistedPhones() } catch (_: Exception) { emptySet() }
        val snap = db.collection("users").get().await()
        return snap.documents.mapNotNull { doc ->
            val data = doc.data ?: return@mapNotNull null
            parseUserMap(doc.id, data, whitelistedPhones)
        }.sortedByDescending { it.lastActive ?: it.createdAt }
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseUserMap(uid: String, data: Map<String, Any?>, whitelistedPhones: Set<String>): UserProfile {
        val rawPhone = (data["phone"] ?: data["phoneNumber"] ?: data["whatsapp"] ?: data["whatsappNumber"])?.toString()
        val stdPhone = ChunkCodec.standardizePhone(rawPhone)
        val deviceMap = data["device"] as? Map<*, *>
        val email = data["email"]?.toString().orEmpty()

        val ordersList = (data["orders"] as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            val rawAmt = m["amt"] ?: m["amount"]
            val rawItems = (m["items"] as? List<*>)?.mapNotNull { itm ->
                val cm = itm as? Map<*, *> ?: return@mapNotNull null
                CartItem(
                    contentId = (cm["contentId"] ?: cm["id"])?.toString().orEmpty(),
                    title = cm["title"]?.toString().orEmpty(),
                    type = cm["type"]?.toString() ?: "movie",
                    seasonId = cm["seasonId"]?.toString(),
                    seasonNumber = (cm["seasonNumber"] as? Number)?.toInt(),
                    price = (cm["price"] as? Number)?.toDouble() ?: 0.0
                )
            } ?: emptyList()

            OrderRecord(
                id = m["id"]?.toString().orEmpty(),
                userId = uid,
                userName = data["displayName"]?.toString().orEmpty(),
                userEmail = email,
                userRole = data["role"]?.toString() ?: "user",
                type = m["type"]?.toString() ?: "membership",
                amount = (rawAmt as? Number)?.toDouble() ?: rawAmt?.toString()?.toDoubleOrNull() ?: 0.0,
                status = (m["status"] ?: m["st"])?.toString() ?: "pending",
                createdAt = (m["cat"] ?: m["createdAt"])?.toString().orEmpty(),
                months = ((m["m"] ?: m["months"]) as? Number)?.toInt() ?: 1,
                planName = (m["plan"] ?: m["planName"])?.toString(),
                planRole = (m["role"] ?: m["planRole"])?.toString(),
                items = rawItems,
                trxId = (m["trx"] ?: m["trxId"])?.toString(),
                accountTitle = (m["acc"] ?: m["accountTitle"])?.toString(),
                accountNumberLast4 = (m["acc4"] ?: m["accountNumberLast4"])?.toString(),
                paymentDateTime = (m["dt"] ?: m["pdt"] ?: m["paymentDateTime"])?.toString(),
                paymentScreenshotUrl = m["paymentScreenshotUrl"]?.toString(),
                senderBank = (m["bank"] ?: m["senderBank"])?.toString(),
                paymentMethodId = m["paymentMethodId"]?.toString(),
                paymentMethodName = m["paymentMethodName"]?.toString(),
                verifiedBy = (m["vb"] ?: m["verifiedBy"])?.toString(),
                verifiedAt = m["verifiedAt"]?.toString(),
                aiVerificationReason = m["aiVerificationReason"]?.toString(),
                aiConfidence = (m["aic"] ?: m["aiConfidence"])?.toString(),
                allowAutoApproval = m["allowAutoApproval"] != false
            )
        } ?: emptyList()

        val reqList = (data["movieRequests"] as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            val title = m["title"]?.toString().orEmpty()
            val type = m["type"]?.toString() ?: "movie"
            MovieRequestRecord(
                id = "${title.lowercase(Locale.US).trim()}-$type",
                title = title,
                type = type,
                year = m["year"]?.toString(),
                status = m["status"]?.toString() ?: "pending",
                createdAt = m["createdAt"]?.toString().orEmpty(),
                userId = uid,
                userName = data["displayName"]?.toString() ?: "User",
                userEmail = email,
                requestedBy = listOf(uid),
                requestCount = 1,
                linkedContentId = m["linkedContentId"]?.toString(),
                adminComment = m["adminComment"]?.toString()
            )
        } ?: emptyList()

        val reportedList = (data["reported_links"] as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            ReportedLinkRecord(
                id = m["id"]?.toString() ?: UUID.randomUUID().toString(),
                userId = uid,
                userName = data["displayName"]?.toString() ?: "User",
                contentId = m["contentId"]?.toString().orEmpty(),
                contentTitle = m["contentTitle"]?.toString().orEmpty(),
                contentType = m["contentType"]?.toString() ?: "movie",
                linkId = m["linkId"]?.toString().orEmpty(),
                linkName = m["linkName"]?.toString().orEmpty(),
                linkUrl = m["linkUrl"]?.toString().orEmpty(),
                reason = m["reason"]?.toString(),
                status = m["status"]?.toString() ?: "pending",
                createdAt = m["createdAt"]?.toString().orEmpty()
            )
        } ?: emptyList()

        val clickList = (data["clickHistory"] as? List<*>)?.mapNotNull { item ->
            when (item) {
                is String -> parseClickEntry("unknown", item)
                is Map<*, *> -> parseClickEntry(item["id"]?.toString() ?: "unknown", item["label"]?.toString().orEmpty())
                else -> null
            }
        } ?: emptyList()

        val isGoogle = email.isNotBlank() && !email.endsWith("@moviznow.com")
        val rawUser = UserProfile(
            uid = data["uid"]?.toString()?.ifBlank { uid } ?: uid,
            email = email,
            displayName = data["displayName"]?.toString().orEmpty(),
            photoURL = data["photoURL"]?.toString(),
            role = data["role"]?.toString() ?: "user",
            status = data["status"]?.toString() ?: "pending",
            phone = rawPhone,
            city = data["city"]?.toString(),
            expiryDate = data["expiryDate"]?.toString(),
            assignedContent = (data["assignedContent"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList(),
            watchLater = (data["watchLater"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList(),
            favorites = (data["favorites"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList(),
            clickHistory = clickList,
            createdAt = data["createdAt"]?.toString().orEmpty(),
            updatedAt = data["updatedAt"]?.toString(),
            lastActive = data["lastActive"]?.toString(),
            sessionsCount = (data["sessionsCount"] as? Number)?.toInt() ?: 0,
            timeSpent = (data["timeSpent"] as? Number)?.toLong() ?: 0L,
            fcmToken = data["fcmToken"]?.toString(),
            notification = data["notification"]?.toString(),
            emailNotificationsEnabled = data["emailNotificationsEnabled"] != false && data["emailNotificationsDisabled"] != true,
            isFcmDisabled = data["isFcmDisabled"] == true,
            web = data["web"] == true,
            android = data["android"] == true,
            conshare = data["conshare"] == true,
            isUserManager = data["isUserManager"] == true,
            managedBy = data["managedBy"]?.toString(),
            deviceOs = deviceMap?.get("os")?.toString(),
            deviceModel = deviceMap?.get("model")?.toString(),
            orders = ordersList,
            movieRequests = reqList,
            reportedLinks = reportedList,
            isWhitelisted = stdPhone.isNotBlank() && whitelistedPhones.contains(stdPhone),
            hasPassword = data["hasPassword"] == true,
            requirePasswordReset = data["requirePasswordReset"] == true,
            isGoogleUser = isGoogle,
            rawFields = data
        )
        return ChunkCodec.normalizeUser(rawUser)
    }

    private fun parseClickEntry(id: String, label: String): ClickHistoryEntry? {
        if (label.isBlank()) return null
        val title = label.substringBefore(" - ").ifBlank { "Unknown" }
        val match = Regex("(\\d+)\\s*time").find(label)
        val count = match?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 1
        return ClickHistoryEntry(id = id, label = label, title = title, clicks = count)
    }

    suspend fun createManualUser(
        email: String,
        displayName: String,
        phone: String?,
        city: String?,
        role: String,
        status: String,
        expiryDate: String?
    ): UserProfile {
        val nowIso = ChunkCodec.getNowUtcIso()
        val stdPhone = ChunkCodec.standardizePhone(phone)
        val cleanEmail = email.trim().ifBlank {
            val digits = stdPhone.filter { it.isDigit() }
            if (digits.isNotBlank()) "$digits@moviznow.com" else "user_${System.currentTimeMillis()}@moviznow.com"
        }
        val newUid = "u_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val payload = buildMap<String, Any> {
            put("uid", newUid)
            put("email", cleanEmail)
            put("displayName", displayName.trim().ifBlank { cleanEmail.substringBefore("@") })
            put("role", role)
            put("status", status)
            put("createdAt", nowIso)
            put("updatedAt", nowIso)
            put("lastActive", nowIso)
            put("conshare", false)
            if (stdPhone.isNotBlank()) put("phone", stdPhone)
            if (!city.isNullOrBlank()) put("city", city.trim())
            if (!expiryDate.isNullOrBlank()) put("expiryDate", expiryDate.trim())
        }
        db.collection("users").document(newUid).set(payload).await()
        db.collection("chunk_meta").document("versions").set(
            mapOf("users" to mapOf(newUid to nowIso), "users_version" to System.currentTimeMillis()),
            SetOptions.merge()
        ).await()
        if (stdPhone.isNotBlank()) {
            toggleWhitelistPhone(stdPhone, newUid, true)
        }
        return ChunkCodec.normalizeUser(
            UserProfile(
                uid = newUid,
                email = cleanEmail,
                displayName = payload["displayName"].toString(),
                role = role,
                status = status,
                phone = stdPhone.ifBlank { null },
                city = city?.trim()?.ifBlank { null },
                expiryDate = expiryDate?.trim()?.ifBlank { null },
                createdAt = nowIso,
                updatedAt = nowIso,
                lastActive = nowIso,
                isWhitelisted = stdPhone.isNotBlank(),
                rawFields = payload
            )
        )
    }

    suspend fun commitPendingUserUpdates(pending: Map<String, Map<String, Any?>>) {
        if (pending.isEmpty()) return
        val nowIso = ChunkCodec.getNowUtcIso()
        val metaUsersUpdate = mutableMapOf<String, Any>()
        var batch = db.batch()
        var opCount = 0

        for ((uid, rawFields) in pending) {
            if (opCount >= 450) {
                batch.commit().await()
                batch = db.batch()
                opCount = 0
            }
            if (rawFields["__DELETE_USER__"] == true) {
                batch.delete(db.collection("users").document(uid))
                metaUsersUpdate[uid] = -1
                opCount++
                continue
            }
            val writeMap = rawFields.toMutableMap()
            writeMap["uid"] = uid
            writeMap["updatedAt"] = nowIso
            writeMap["lastActive"] = writeMap["lastActive"] ?: nowIso
            for ((k, v) in rawFields) {
                if (v == "__DELETE_FIELD__") {
                    writeMap[k] = FieldValue.delete()
                }
            }
            batch.set(db.collection("users").document(uid), writeMap, SetOptions.merge())
            metaUsersUpdate[uid] = nowIso
            opCount++
        }

        batch.set(
            db.collection("chunk_meta").document("versions"),
            mapOf("users" to metaUsersUpdate, "users_version" to System.currentTimeMillis()),
            SetOptions.merge()
        )
        batch.commit().await()
    }

    suspend fun deleteUsersImmediate(uids: List<String>, adminUid: String) {
        if (uids.isEmpty()) return
        val res = ApiClient.deleteUsersFromServer(uids, adminUid)
        if (res.isFailure) {
            var batch = db.batch()
            var count = 0
            uids.forEach { uid ->
                batch.delete(db.collection("users").document(uid))
                count++
                if (count >= 450) {
                    batch.commit().await()
                    batch = db.batch()
                    count = 0
                }
            }
            if (count > 0) batch.commit().await()
        }
        val metaMap = uids.associateWith { -1 }
        db.collection("chunk_meta").document("versions").set(
            mapOf("users" to metaMap, "users_version" to System.currentTimeMillis()),
            SetOptions.merge()
        ).await()
    }

    // ==================== ORDERS ====================

    @Suppress("UNCHECKED_CAST")
    suspend fun updateOrderStatusOnUser(
        userId: String,
        orderId: String,
        newStatus: String,
        verifiedBy: String = "Admin",
        phoneOverride: String? = null,
        expiryOverride: String? = null
    ) {
        val userRef = db.collection("users").document(userId)
        val snap = userRef.get().await()
        val data = snap.data ?: throw Exception("User not found")
        val rawOrders = (data["orders"] as? List<*>)?.mapNotNull { (it as? Map<String, Any?>)?.toMutableMap() } ?: emptyList()

        var targetOrder: Map<String, Any?>? = null
        val updatedOrders = rawOrders.map { o ->
            if (o["id"]?.toString() == orderId) {
                o["status"] = newStatus
                o["st"] = newStatus
                if (newStatus == "approved") {
                    o["vb"] = verifiedBy
                    o["verifiedBy"] = verifiedBy
                    o["verifiedAt"] = ChunkCodec.getNowUtcIso()
                }
                targetOrder = o
                o
            } else o
        }

        val updates = mutableMapOf<String, Any>(
            "orders" to updatedOrders,
            "updatedAt" to ChunkCodec.getNowUtcIso()
        )
        if (!phoneOverride.isNullOrBlank()) {
            updates["phone"] = ChunkCodec.standardizePhone(phoneOverride)
        }

        var computedExpiry: String? = null
        if (newStatus == "approved" && targetOrder != null) {
            val orderType = targetOrder!!["type"]?.toString() ?: "membership"
            if (orderType == "membership") {
                val months = ((targetOrder!!["m"] ?: targetOrder!!["months"]) as? Number)?.toInt() ?: 1
                val curExpiry = data["expiryDate"]?.toString()
                computedExpiry = expiryOverride?.takeIf { it.isNotBlank() } ?: ChunkCodec.extendExpiryIso(curExpiry, months)
                val targetRole = (targetOrder!!["role"] ?: targetOrder!!["planRole"])?.toString()
                    ?.takeIf { it == "vip" || it == "basic" }
                    ?: data["role"]?.toString()?.takeIf { it == "vip" || it == "basic" }
                    ?: "vip"

                updates["expiryDate"] = computedExpiry
                updates["status"] = "active"
                updates["role"] = targetRole
                updates["expiryNoticeSent"] = false
            } else if (orderType == "content") {
                val existingAssigned = (data["assignedContent"] as? List<*>)?.mapNotNull { it?.toString() }?.toMutableSet() ?: mutableSetOf()
                val items = targetOrder!!["items"] as? List<*> ?: emptyList<Any>()
                items.forEach { itm ->
                    val cm = itm as? Map<*, *>
                    val cid = (cm?.get("contentId") ?: cm?.get("id"))?.toString()
                    if (!cid.isNullOrBlank()) {
                        val seasonId = cm?.get("seasonId")?.toString()
                        existingAssigned.add(if (!seasonId.isNullOrBlank()) "$cid:$seasonId" else cid)
                    }
                }
                updates["assignedContent"] = existingAssigned.toList()
            }
        }

        userRef.set(updates, SetOptions.merge()).await()
        db.collection("chunk_meta").document("versions").set(
            mapOf("users" to mapOf(userId to ChunkCodec.getNowUtcIso()), "users_version" to System.currentTimeMillis()),
            SetOptions.merge()
        ).await()

        val finalPhone = updates["phone"]?.toString() ?: data["phone"]?.toString()
        if (newStatus == "approved" && !finalPhone.isNullOrBlank()) {
            runCatching { toggleWhitelistPhone(finalPhone, userId, true) }
        }

        // Auto-record income if approved with amount > 0
        if (newStatus == "approved" && targetOrder != null) {
            val rawAmt = targetOrder!!["amt"] ?: targetOrder!!["amount"]
            val amt = (rawAmt as? Number)?.toDouble() ?: rawAmt?.toString()?.toDoubleOrNull() ?: 0.0
            if (amt > 0.0) {
                runCatching {
                    val existing = fetchIncomeRecords()
                    val orderMarker = "Order #${orderId.takeLast(6)}"
                    if (existing.none { it.description.contains(orderMarker) }) {
                        val orderType = targetOrder!!["type"]?.toString() ?: "membership"
                        val uName = data["displayName"]?.toString()?.ifBlank { data["email"]?.toString() } ?: "User"
                        val desc = if (orderType == "membership") {
                            val m = ((targetOrder!!["m"] ?: targetOrder!!["months"]) as? Number)?.toInt() ?: 1
                            "Membership ($m mo) - $orderMarker"
                        } else {
                            "Selected Content - $orderMarker"
                        }
                        val rec = IncomeRecord(
                            id = "inc_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}",
                            userId = userId,
                            userName = uName,
                            amount = amt,
                            description = desc,
                            date = ChunkCodec.getNowUtcIso()
                        )
                        saveIncomeRecords(listOf(rec) + existing)
                    }
                }
            }
            val orderType = targetOrder?.get("type")?.toString() ?: "membership"
            ApiClient.notifyOrderApproved(userId, orderId, orderType, computedExpiry ?: data["expiryDate"]?.toString())
        }
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun updateOrderEditedOnUser(
        userId: String,
        orderId: String,
        amount: Double,
        trxId: String?,
        senderBank: String?,
        accountTitle: String?,
        accountNumberLast4: String?,
        paymentDateTime: String?,
        months: Int,
        status: String
    ) {
        val userRef = db.collection("users").document(userId)
        val snap = userRef.get().await()
        val data = snap.data ?: throw Exception("User not found")
        val rawOrders = (data["orders"] as? List<*>)?.mapNotNull { (it as? Map<String, Any?>)?.toMutableMap() } ?: emptyList()
        val updatedOrders = rawOrders.map { o ->
            if (o["id"]?.toString() == orderId) {
                o["amt"] = amount
                o["amount"] = amount
                o["m"] = months
                o["months"] = months
                o["status"] = status
                o["st"] = status
                if (!trxId.isNullOrBlank()) o["trx"] = trxId.trim() else o.remove("trx")
                if (!senderBank.isNullOrBlank()) o["bank"] = senderBank.trim() else o.remove("bank")
                if (!accountTitle.isNullOrBlank()) o["acc"] = accountTitle.trim() else o.remove("acc")
                if (!accountNumberLast4.isNullOrBlank()) o["acc4"] = accountNumberLast4.trim().takeLast(4) else o.remove("acc4")
                if (!paymentDateTime.isNullOrBlank()) o["dt"] = paymentDateTime.trim() else o.remove("dt")
                o
            } else o
        }
        userRef.set(
            mapOf("orders" to updatedOrders, "updatedAt" to ChunkCodec.getNowUtcIso()),
            SetOptions.merge()
        ).await()
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun deleteOrderOnUser(userId: String, orderId: String) {
        val userRef = db.collection("users").document(userId)
        val snap = userRef.get().await()
        val data = snap.data ?: throw Exception("User not found")
        val rawOrders = (data["orders"] as? List<*>)?.mapNotNull { (it as? Map<String, Any?>)?.toMutableMap() } ?: emptyList()
        val filtered = rawOrders.filterNot { it["id"]?.toString() == orderId }
        userRef.set(
            mapOf("orders" to filtered, "updatedAt" to ChunkCodec.getNowUtcIso()),
            SetOptions.merge()
        ).await()
    }

    // ==================== CONTENT CHUNKS ====================

    @Suppress("UNCHECKED_CAST")
    suspend fun fetchAllContent(): List<ContentItem> {
        val snap = db.collection("content_chunks").get().await()
        val list = mutableListOf<ContentItem>()
        for (doc in snap.documents) {
            val itemsMap = doc.data?.get("items") as? Map<String, Any?> ?: continue
            for ((itemId, rawVal) in itemsMap) {
                val itemMap = rawVal as? Map<String, Any?> ?: continue
                list.add(ChunkCodec.expandContent(itemId, itemMap, doc.id))
            }
        }
        return list.sortedWith(
            compareByDescending<ContentItem> { it.order }
                .thenByDescending { it.createdAt }
        )
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun saveContentItem(item: ContentItem): ContentItem {
        val finalId = item.id.ifBlank {
            "${if (item.type == "series") "ser" else "mov"}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
        }
        val targetChunk = if (!item.chunkId.isNullOrBlank()) {
            if (item.chunkId.startsWith("content_chunk_")) item.chunkId else "content_chunk_${item.chunkId}"
        } else {
            val chunks = db.collection("content_chunks").get().await()
            val prefix = if (item.type == "series") "content_chunk_series_" else "content_chunk_movie_"
            val matching = chunks.documents.filter { it.id.startsWith(prefix) }.sortedBy { it.id }
            matching.lastOrNull { doc ->
                val count = (doc.get("items") as? Map<*, *>)?.size ?: 0
                val max = if (item.type == "series") 200 else 500
                count < max
            }?.id ?: "${prefix}${matching.size}"
        }

        val updatedItem = item.copy(
            id = finalId,
            chunkId = targetChunk.removePrefix("content_chunk_"),
            createdAt = item.createdAt.ifBlank { ChunkCodec.getNowUtcIso() },
            updatedAt = ChunkCodec.getNowUtcIso()
        )
        val minified = ChunkCodec.minifyContent(updatedItem)

        db.collection("content_chunks").document(targetChunk).set(
            mapOf("items" to mapOf(finalId to minified)),
            SetOptions.merge()
        ).await()

        val ver = System.currentTimeMillis()
        db.collection("chunk_meta").document("versions").set(
            mapOf("content_chunks" to mapOf(targetChunk to ver), "content_version" to ver),
            SetOptions.merge()
        ).await()

        return updatedItem
    }

    suspend fun batchSaveContents(items: List<ContentItem>): List<ContentItem> {
        if (items.isEmpty()) return emptyList()
        val nowIso = ChunkCodec.getNowUtcIso()
        val byChunk = mutableMapOf<String, MutableMap<String, Any>>()
        val updatedItems = mutableListOf<ContentItem>()

        items.forEach { item ->
            val chunkDocId = if (!item.chunkId.isNullOrBlank()) {
                if (item.chunkId.startsWith("content_chunk_")) item.chunkId else "content_chunk_${item.chunkId}"
            } else {
                if (item.type == "series") "content_chunk_series_0" else "content_chunk_movie_0"
            }
            val updated = item.copy(chunkId = chunkDocId.removePrefix("content_chunk_"), updatedAt = nowIso)
            updatedItems.add(updated)
            val map = byChunk.getOrPut(chunkDocId) { mutableMapOf() }
            map[updated.id] = ChunkCodec.minifyContent(updated)
        }

        val batch = db.batch()
        val ver = System.currentTimeMillis()
        val chunkVersions = mutableMapOf<String, Long>()
        byChunk.forEach { (chunkId, entries) ->
            batch.set(db.collection("content_chunks").document(chunkId), mapOf("items" to entries), SetOptions.merge())
            chunkVersions[chunkId] = ver
        }
        batch.set(
            db.collection("chunk_meta").document("versions"),
            mapOf("content_chunks" to chunkVersions, "content_version" to ver),
            SetOptions.merge()
        )
        batch.commit().await()
        return updatedItems
    }

    suspend fun deleteContentItem(item: ContentItem) {
        deleteContentsBatch(listOf(item))
    }

    suspend fun deleteContentsBatch(items: List<ContentItem>) {
        if (items.isEmpty()) return
        val touchedChunks = mutableMapOf<String, Long>()
        val ver = System.currentTimeMillis()
        var batch = db.batch()
        var opCount = 0

        items.forEach { item ->
            val chunkDocId = item.chunkId?.let {
                if (it.startsWith("content_chunk_")) it else "content_chunk_$it"
            } ?: return@forEach
            if (opCount >= 400) {
                batch.commit().await()
                batch = db.batch()
                opCount = 0
            }
            batch.update(db.collection("content_chunks").document(chunkDocId), "items.${item.id}", FieldValue.delete())
            touchedChunks[chunkDocId] = ver
            opCount++
        }

        if (touchedChunks.isNotEmpty()) {
            batch.set(
                db.collection("chunk_meta").document("versions"),
                mapOf("content_chunks" to touchedChunks, "content_version" to ver),
                SetOptions.merge()
            )
            batch.commit().await()
        }
    }

    suspend fun updateLinkInContent(
        content: ContentItem,
        listType: String,
        seasonIndex: Int?,
        episodeIndex: Int?,
        linkIndex: Int,
        replacement: LinkDef?
    ): ContentItem {
        val updatedContent = when {
            content.type == "movie" && listType == "movie" -> {
                val updatedLinks = if (replacement == null) {
                    content.movieLinks.filterIndexed { i, _ -> i != linkIndex }
                } else {
                    content.movieLinks.mapIndexed { i, l -> if (i == linkIndex) replacement else l }
                }
                content.copy(movieLinks = updatedLinks)
            }
            seasonIndex != null && seasonIndex in content.seasons.indices -> {
                val targetSeason = content.seasons[seasonIndex]
                val nextSeason = when (listType) {
                    "zip" -> {
                        val next = if (replacement == null) targetSeason.zipLinks.filterIndexed { i, _ -> i != linkIndex }
                        else targetSeason.zipLinks.mapIndexed { i, l -> if (i == linkIndex) replacement else l }
                        targetSeason.copy(zipLinks = next)
                    }
                    "mkv" -> {
                        val next = if (replacement == null) targetSeason.mkvLinks.filterIndexed { i, _ -> i != linkIndex }
                        else targetSeason.mkvLinks.mapIndexed { i, l -> if (i == linkIndex) replacement else l }
                        targetSeason.copy(mkvLinks = next)
                    }
                    "episode" -> {
                        if (episodeIndex != null && episodeIndex in targetSeason.episodes.indices) {
                            val ep = targetSeason.episodes[episodeIndex]
                            val nextEpLinks = if (replacement == null) ep.links.filterIndexed { i, _ -> i != linkIndex }
                            else ep.links.mapIndexed { i, l -> if (i == linkIndex) replacement else l }
                            val nextEps = targetSeason.episodes.mapIndexed { i, e -> if (i == episodeIndex) e.copy(links = nextEpLinks) else e }
                            targetSeason.copy(episodes = nextEps)
                        } else targetSeason
                    }
                    else -> targetSeason
                }
                val nextSeasons = content.seasons.mapIndexed { i, s -> if (i == seasonIndex) nextSeason else s }
                content.copy(seasons = nextSeasons)
            }
            else -> content
        }
        return saveContentItem(updatedContent)
    }

    // ==================== TAXONOMY & COLLECTIONS ====================

    suspend fun fetchGenres(): List<Genre> {
        val snap = db.collection("genres").get().await()
        return snap.documents.map { doc ->
            Genre(
                id = doc.id,
                name = doc.getString("name").orEmpty(),
                order = (doc.get("order") as? Number)?.toInt() ?: 999
            )
        }.sortedBy { it.order }
    }

    suspend fun saveGenre(id: String?, name: String, order: Int) {
        val docId = id?.ifBlank { null } ?: "gen_${System.currentTimeMillis()}"
        db.collection("genres").document(docId).set(mapOf("id" to docId, "name" to name, "order" to order)).await()
    }

    suspend fun deleteGenre(id: String) {
        db.collection("genres").document(id).delete().await()
    }

    suspend fun fetchLanguages(): List<Language> {
        val snap = db.collection("languages").get().await()
        return snap.documents.map { doc ->
            Language(
                id = doc.id,
                name = doc.getString("name").orEmpty(),
                order = (doc.get("order") as? Number)?.toInt() ?: 999
            )
        }.sortedBy { it.order }
    }

    suspend fun saveLanguage(id: String?, name: String, order: Int) {
        val docId = id?.ifBlank { null } ?: "lang_${System.currentTimeMillis()}"
        db.collection("languages").document(docId).set(mapOf("id" to docId, "name" to name, "order" to order)).await()
    }

    suspend fun deleteLanguage(id: String) {
        db.collection("languages").document(id).delete().await()
    }

    suspend fun fetchQualities(): List<Quality> {
        val snap = db.collection("qualities").get().await()
        return snap.documents.map { doc ->
            Quality(
                id = doc.id,
                name = doc.getString("name").orEmpty(),
                color = doc.getString("color"),
                order = (doc.get("order") as? Number)?.toInt() ?: 999
            )
        }.sortedBy { it.order }
    }

    suspend fun saveQuality(id: String?, name: String, color: String?, order: Int) {
        val docId = id?.ifBlank { null } ?: "qual_${System.currentTimeMillis()}"
        val data = mutableMapOf<String, Any>("id" to docId, "name" to name, "order" to order)
        if (!color.isNullOrBlank()) data["color"] = color
        db.collection("qualities").document(docId).set(data).await()
    }

    suspend fun deleteQuality(id: String) {
        db.collection("qualities").document(id).delete().await()
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun fetchCollections(): List<AppCollection> {
        val snap = db.collection("collection_chunks").get().await()
        val list = mutableListOf<AppCollection>()
        for (doc in snap.documents) {
            val items = doc.data?.get("items") as? Map<String, Any?> ?: continue
            for ((cid, raw) in items) {
                val m = raw as? Map<String, Any?> ?: continue
                list.add(
                    AppCollection(
                        id = m["id"]?.toString()?.ifBlank { cid } ?: cid,
                        title = m["title"]?.toString().orEmpty(),
                        description = m["description"]?.toString(),
                        contentIds = (m["contentIds"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList(),
                        order = (m["order"] as? Number)?.toInt() ?: 0,
                        createdAt = m["createdAt"]?.toString().orEmpty(),
                        updatedAt = m["updatedAt"]?.toString().orEmpty()
                    )
                )
            }
        }
        return list.sortedBy { it.order }
    }

    suspend fun saveCollection(col: AppCollection) {
        val id = col.id.ifBlank { "col_${System.currentTimeMillis()}" }
        val payload = mapOf(
            "id" to id,
            "title" to col.title,
            "description" to (col.description ?: ""),
            "contentIds" to col.contentIds,
            "order" to col.order,
            "createdAt" to col.createdAt.ifBlank { ChunkCodec.getNowUtcIso() },
            "updatedAt" to ChunkCodec.getNowUtcIso()
        )
        db.collection("collection_chunks").document("collections_0").set(
            mapOf("items" to mapOf(id to payload), "updatedAt" to ChunkCodec.getNowUtcIso()),
            SetOptions.merge()
        ).await()
        db.collection("chunk_meta").document("versions").set(
            mapOf("collections_version" to System.currentTimeMillis()),
            SetOptions.merge()
        ).await()
    }

    suspend fun saveCollectionsOrder(reordered: List<AppCollection>) {
        val itemsMap = mutableMapOf<String, Any>()
        reordered.forEachIndexed { idx, col ->
            val orderVal = idx + 1
            itemsMap[col.id] = mapOf(
                "id" to col.id,
                "title" to col.title,
                "description" to (col.description ?: ""),
                "contentIds" to col.contentIds,
                "order" to orderVal,
                "createdAt" to col.createdAt.ifBlank { ChunkCodec.getNowUtcIso() },
                "updatedAt" to ChunkCodec.getNowUtcIso()
            )
        }
        db.collection("collection_chunks").document("collections_0").set(
            mapOf("items" to itemsMap, "updatedAt" to ChunkCodec.getNowUtcIso()),
            SetOptions.merge()
        ).await()
        db.collection("chunk_meta").document("versions").set(
            mapOf("collections_version" to System.currentTimeMillis()),
            SetOptions.merge()
        ).await()
    }

    suspend fun deleteCollection(id: String) {
        val snap = db.collection("collection_chunks").get().await()
        for (doc in snap.documents) {
            val items = doc.data?.get("items") as? Map<*, *> ?: continue
            if (items.containsKey(id)) {
                db.collection("collection_chunks").document(doc.id).update("items.$id", FieldValue.delete()).await()
            }
        }
        db.collection("chunk_meta").document("versions").set(
            mapOf("collections_version" to System.currentTimeMillis()),
            SetOptions.merge()
        ).await()
    }

    // ==================== INCOME ====================

    @Suppress("UNCHECKED_CAST")
    suspend fun fetchIncomeRecords(): List<IncomeRecord> {
        val snap = db.collection("income").document("data").get().await()
        val raw = snap.get("records") as? List<*> ?: return emptyList()
        return raw.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            IncomeRecord(
                id = m["id"]?.toString().orEmpty(),
                userId = m["userId"]?.toString(),
                userName = m["userName"]?.toString() ?: "Anonymous",
                amount = (m["amount"] as? Number)?.toDouble() ?: 0.0,
                description = m["description"]?.toString().orEmpty(),
                date = m["date"]?.toString().orEmpty()
            )
        }.sortedByDescending { it.date }
    }

    suspend fun saveIncomeRecords(records: List<IncomeRecord>) {
        val serialized = records.map { r ->
            buildMap<String, Any> {
                put("id", r.id)
                put("amount", r.amount)
                put("description", r.description)
                put("date", r.date)
                put("userName", r.userName)
                r.userId?.let { put("userId", it) }
            }
        }
        db.collection("income").document("data").set(
            mapOf("records" to serialized, "updatedAt" to ChunkCodec.getNowUtcIso())
        ).await()
    }

    // ==================== NOTIFICATIONS ====================

    @Suppress("UNCHECKED_CAST")
    suspend fun fetchNotificationHistory(): List<AppNotification> {
        val snap = db.collection("notification_chunks").get().await()
        val list = mutableListOf<AppNotification>()
        for (doc in snap.documents) {
            val items = doc.data?.get("items") as? Map<String, Any?> ?: continue
            for ((nid, raw) in items) {
                val m = raw as? Map<String, Any?> ?: continue
                list.add(
                    AppNotification(
                        id = m["id"]?.toString()?.ifBlank { nid } ?: nid,
                        title = m["title"]?.toString().orEmpty(),
                        body = m["body"]?.toString().orEmpty(),
                        contentId = m["contentId"]?.toString(),
                        posterUrl = m["posterUrl"]?.toString(),
                        type = m["type"]?.toString() ?: "custom",
                        targetAudience = m["targetAudience"]?.toString() ?: "all",
                        targetUserIds = (m["targetUserIds"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList(),
                        targetUserNames = (m["targetUserNames"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList(),
                        buttonLabel = m["buttonLabel"]?.toString(),
                        buttonUrl = m["buttonUrl"]?.toString(),
                        createdAt = m["createdAt"]?.toString().orEmpty(),
                        createdBy = m["createdBy"]?.toString().orEmpty()
                    )
                )
            }
        }
        return list.sortedByDescending { it.createdAt }
    }

    suspend fun deleteNotificationFromHistory(notificationId: String) {
        val snap = db.collection("notification_chunks").get().await()
        for (doc in snap.documents) {
            val items = doc.data?.get("items") as? Map<*, *> ?: continue
            if (items.containsKey(notificationId)) {
                db.collection("notification_chunks").document(doc.id)
                    .update("items.$notificationId", FieldValue.delete())
                    .await()
            }
        }
        db.collection("chunk_meta").document("versions").set(
            mapOf("notifications_version" to System.currentTimeMillis()),
            SetOptions.merge()
        ).await()
    }

    suspend fun fetchNotificationTemplates(): List<NotificationTemplate> {
        val snap = db.collection("notification_templates").get().await()
        return snap.documents.map { doc ->
            NotificationTemplate(
                id = doc.id,
                name = doc.getString("name").orEmpty(),
                title = doc.getString("title").orEmpty(),
                body = doc.getString("body").orEmpty(),
                buttonLabel = doc.getString("buttonLabel"),
                buttonUrl = doc.getString("buttonUrl"),
                createdAt = doc.getString("createdAt").orEmpty()
            )
        }.sortedByDescending { it.createdAt }
    }

    suspend fun saveNotificationTemplate(tpl: NotificationTemplate) {
        val id = tpl.id.ifBlank { "tpl_${System.currentTimeMillis()}" }
        val payload = buildMap<String, Any> {
            put("id", id)
            put("name", tpl.name)
            put("title", tpl.title)
            put("body", tpl.body)
            tpl.buttonLabel?.let { put("buttonLabel", it) }
            tpl.buttonUrl?.let { put("buttonUrl", it) }
            put("createdAt", tpl.createdAt.ifBlank { ChunkCodec.getNowUtcIso() })
        }
        db.collection("notification_templates").document(id).set(payload).await()
    }

    suspend fun deleteNotificationTemplate(id: String) {
        db.collection("notification_templates").document(id).delete().await()
    }

    // ==================== APP SETTINGS ====================

    @Suppress("UNCHECKED_CAST")
    suspend fun fetchAppSettings(): Pair<AppSettings, Map<String, Any?>> {
        val snap = db.collection("settings").document("app_settings").get().await()
        val data = snap.data ?: emptyMap()
        val banks = (data["bankAccounts"] as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            val col = m["color"]?.toString() ?: "#10B981"
            BankAccount(
                id = m["id"]?.toString().orEmpty(),
                name = m["name"]?.toString().orEmpty(),
                accountNumber = m["accountNumber"]?.toString().orEmpty(),
                accountTitle = m["accountTitle"]?.toString().orEmpty(),
                color = col,
                labelColor = m["labelColor"]?.toString()?.ifBlank { col } ?: col,
                textColor = m["textColor"]?.toString()?.ifBlank { "#FFFFFF" } ?: "#FFFFFF",
                iconUrl = m["iconUrl"]?.toString().orEmpty(),
                allowAutoApproval = m["allowAutoApproval"] != false
            )
        } ?: emptyList()

        val emailMap = data["emailSettings"] as? Map<*, *> ?: emptyMap<String, Any?>()
        val emailSettings = EmailSettings(
            resendApiKey = emailMap["resendApiKey"]?.toString().orEmpty(),
            emailProvider = emailMap["emailProvider"]?.toString()?.ifBlank { "auto" } ?: "auto",
            smtpHost = emailMap["smtpHost"]?.toString()?.ifBlank { "smtp.gmail.com" } ?: "smtp.gmail.com",
            smtpPort = (emailMap["smtpPort"] as? Number)?.toInt() ?: 587,
            smtpUser = emailMap["smtpUser"]?.toString().orEmpty(),
            smtpPass = emailMap["smtpPass"]?.toString().orEmpty(),
            smtpSecure = emailMap["smtpSecure"] == true,
            senderName = emailMap["senderName"]?.toString()?.ifBlank { "MovizNow" } ?: "MovizNow",
            senderEmail = emailMap["senderEmail"]?.toString().orEmpty(),
            enableWelcomeEmail = emailMap["enableWelcomeEmail"] != false,
            enableNewContentEmail = emailMap["enableNewContentEmail"] != false
        )

        val saMap = data["serviceAccounts"] as? Map<*, *> ?: emptyMap<String, Any?>()
        val targets = (saMap["targets"] as? List<*>)?.mapNotNull { item ->
            val t = item as? Map<*, *> ?: return@mapNotNull null
            SyncTargetAccount(
                id = t["id"]?.toString().orEmpty(),
                title = t["title"]?.toString().orEmpty(),
                databaseId = t["databaseId"]?.toString()?.ifBlank { "(default)" } ?: "(default)",
                key = t["key"]?.toString().orEmpty()
            )
        } ?: emptyList()
        val serviceAccounts = ServiceAccountsConfig(
            sourceKey = saMap["sourceKey"]?.toString().orEmpty(),
            targets = targets
        )

        val rawOrder = (data["adminTabsOrder"] as? List<*>)?.mapNotNull { it?.toString() }?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_ADMIN_TABS_ORDER
        val mergedOrder = (rawOrder + DEFAULT_ADMIN_TABS_ORDER.filterNot { rawOrder.contains(it) })

        val settings = AppSettings(
            headerText = data["headerText"]?.toString() ?: "MovizNow",
            membershipFee = (data["membershipFee"] as? Number)?.toDouble() ?: 200.0,
            movieFee = (data["movieFee"] as? Number)?.toDouble() ?: 50.0,
            seasonFee = (data["seasonFee"] as? Number)?.toDouble() ?: 100.0,
            supportNumber = data["supportNumber"]?.toString() ?: "3416286423",
            accountTitle = data["accountTitle"]?.toString() ?: "Asmat Ullah",
            accountNumber = data["accountNumber"]?.toString() ?: "03416286423",
            defaultAppImage = data["defaultAppImage"]?.toString().orEmpty(),
            paymentDetails = data["paymentDetails"]?.toString().orEmpty(),
            scrollingText = data["scrollingText"]?.toString().orEmpty(),
            itemsPerPage = (data["itemsPerPage"] as? Number)?.toInt() ?: 20,
            recentViewLimit = (data["recentViewLimit"] as? Number)?.toInt() ?: 10,
            recommendedLimit = (data["recommendedLimit"] as? Number)?.toInt() ?: 10,
            isTrialEnabled = data["isTrialEnabled"] != false,
            isPhoneLoginEnabled = data["isPhoneLoginEnabled"] != false,
            isAdminContactEnabled = data["isAdminContactEnabled"] != false,
            isPaymentEnabled = data["isPaymentEnabled"] != false,
            isMaintenanceModeEnabled = data["isMaintenanceModeEnabled"] == true,
            maintenanceMessage = data["maintenanceMessage"]?.toString() ?: "App is currently under maintenance. Please try again later.",
            maintenanceEndTime = data["maintenanceEndTime"]?.toString().orEmpty(),
            whatsappChannelLink = data["whatsappChannelLink"]?.toString().orEmpty(),
            whatsappClipsLink = data["whatsappClipsLink"]?.toString().orEmpty(),
            apkDownloadUrl = data["apkDownloadUrl"]?.toString().orEmpty(),
            apkVersion = data["apkVersion"]?.toString().orEmpty(),
            bankAccounts = banks,
            hiddenAdminTabs = (data["hiddenAdminTabs"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList(),
            adminTabsOrder = mergedOrder,
            emailSettings = emailSettings,
            serviceAccounts = serviceAccounts
        )
        return settings to data
    }

    suspend fun saveAppSettings(settings: AppSettings) {
        val nowIso = ChunkCodec.getNowUtcIso()
        val serializedBanks = settings.bankAccounts.map { b ->
            mapOf(
                "id" to b.id.ifBlank { "bank_${System.currentTimeMillis()}" },
                "name" to b.name.trim(),
                "accountNumber" to b.accountNumber.trim(),
                "accountTitle" to b.accountTitle.trim(),
                "color" to b.color,
                "labelColor" to b.labelColor.ifBlank { b.color },
                "textColor" to b.textColor.ifBlank { "#FFFFFF" },
                "iconUrl" to b.iconUrl.trim(),
                "allowAutoApproval" to b.allowAutoApproval
            )
        }
        val serializedEmail = mapOf(
            "resendApiKey" to settings.emailSettings.resendApiKey.trim(),
            "emailProvider" to settings.emailSettings.emailProvider,
            "smtpHost" to settings.emailSettings.smtpHost.trim(),
            "smtpPort" to settings.emailSettings.smtpPort,
            "smtpUser" to settings.emailSettings.smtpUser.trim(),
            "smtpPass" to settings.emailSettings.smtpPass.trim(),
            "smtpSecure" to settings.emailSettings.smtpSecure,
            "senderName" to settings.emailSettings.senderName.trim(),
            "senderEmail" to settings.emailSettings.senderEmail.trim(),
            "enableWelcomeEmail" to settings.emailSettings.enableWelcomeEmail,
            "enableNewContentEmail" to settings.emailSettings.enableNewContentEmail
        )
        val serializedServiceAccounts = mapOf(
            "sourceKey" to settings.serviceAccounts.sourceKey.trim(),
            "targets" to settings.serviceAccounts.targets.map { t ->
                mapOf(
                    "id" to t.id.ifBlank { "tgt_${System.currentTimeMillis()}" },
                    "title" to t.title.trim(),
                    "databaseId" to t.databaseId.trim().ifBlank { "(default)" },
                    "key" to t.key.trim()
                )
            }
        )
        val updates = mapOf(
            "headerText" to settings.headerText,
            "membershipFee" to settings.membershipFee,
            "movieFee" to settings.movieFee,
            "seasonFee" to settings.seasonFee,
            "supportNumber" to settings.supportNumber,
            "accountTitle" to settings.accountTitle,
            "accountNumber" to settings.accountNumber,
            "defaultAppImage" to settings.defaultAppImage,
            "paymentDetails" to settings.paymentDetails,
            "scrollingText" to settings.scrollingText,
            "itemsPerPage" to settings.itemsPerPage,
            "recentViewLimit" to settings.recentViewLimit,
            "recommendedLimit" to settings.recommendedLimit,
            "isTrialEnabled" to settings.isTrialEnabled,
            "isPhoneLoginEnabled" to settings.isPhoneLoginEnabled,
            "isAdminContactEnabled" to settings.isAdminContactEnabled,
            "isPaymentEnabled" to settings.isPaymentEnabled,
            "isMaintenanceModeEnabled" to settings.isMaintenanceModeEnabled,
            "maintenanceMessage" to settings.maintenanceMessage,
            "maintenanceEndTime" to settings.maintenanceEndTime,
            "whatsappChannelLink" to settings.whatsappChannelLink,
            "whatsappClipsLink" to settings.whatsappClipsLink,
            "apkDownloadUrl" to settings.apkDownloadUrl,
            "apkVersion" to settings.apkVersion,
            "bankAccounts" to serializedBanks,
            "hiddenAdminTabs" to settings.hiddenAdminTabs,
            "adminTabsOrder" to settings.adminTabsOrder,
            "emailSettings" to serializedEmail,
            "serviceAccounts" to serializedServiceAccounts,
            "updatedAt" to nowIso
        )

        val batch = db.batch()
        batch.set(db.collection("settings").document("app_settings"), updates, SetOptions.merge())
        batch.set(
            db.collection("chunk_meta").document("versions"),
            mapOf("settings" to mapOf("updatedAt" to nowIso)),
            SetOptions.merge()
        )
        batch.commit().await()
    }
}
