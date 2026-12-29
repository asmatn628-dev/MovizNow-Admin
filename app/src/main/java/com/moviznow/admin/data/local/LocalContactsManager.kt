package com.moviznow.admin.data.local

import android.Manifest
import android.accounts.AccountManager
import android.content.ContentProviderOperation
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.moviznow.admin.data.model.GoogleContactPerson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads, writes, and groups contacts directly via Android's ContactsContract provider
 * targeting either a signed-in Google account on the device (ACCOUNT_TYPE = "com.google")
 * or the local Phone address book (ACCOUNT_TYPE = null / "", key = "__phone__").
 * Android's built-in Google Contacts sync adapter handles cloud backup for Google targets.
 */
object LocalContactsManager {
    const val GOOGLE_ACCOUNT_TYPE = "com.google"
    const val PHONE_LOCAL_ACCOUNT_KEY = "__phone__"
    const val PHONE_LOCAL_ACCOUNT_LABEL = "Phone (This Device)"
    const val GROUP_CREATED_BY_MOVIZNOW = "Created by MovizNow"
    const val GROUP_MODIFIED_BY_MOVIZNOW = "Modified by MovizNow"
    const val EVENT_LABEL_EXPIRY = "Expiry"

    fun isPhoneLocalTarget(account: String?): Boolean {
        val clean = account?.trim().orEmpty()
        return clean.equals(PHONE_LOCAL_ACCOUNT_KEY, ignoreCase = true) ||
            clean.equals("phone", ignoreCase = true)
    }

    fun formatTargetAccountLabel(account: String?): String {
        val clean = account?.trim().orEmpty()
        return when {
            clean.isBlank() -> PHONE_LOCAL_ACCOUNT_LABEL
            isPhoneLocalTarget(clean) -> PHONE_LOCAL_ACCOUNT_LABEL
            else -> clean
        }
    }

    private val MOVIZNOW_STRIPPABLE_NOTE_PREFIXES = listOf(
        "UID:",
        "Role:",
        "Status:",
        "Expiry:",
        "Source:",
        "Updated:"
    )

    private val MOVIZNOW_ALL_NOTE_PREFIXES = MOVIZNOW_STRIPPABLE_NOTE_PREFIXES + "City:"

    fun hasMovizNowGroupLabel(person: GoogleContactPerson?): Boolean {
        if (person == null) return false
        return person.groupTitles.any { title ->
            val clean = title.trim()
            clean.equals(GROUP_CREATED_BY_MOVIZNOW, ignoreCase = true) ||
                clean.equals(GROUP_MODIFIED_BY_MOVIZNOW, ignoreCase = true)
        }
    }

    private fun isMovizNowNoteToken(token: String): Boolean {
        val clean = token.trim()
        return MOVIZNOW_ALL_NOTE_PREFIXES.any { clean.startsWith(it, ignoreCase = true) }
    }

    private fun isMovizNowStrippableNoteToken(token: String): Boolean {
        val clean = token.trim()
        return MOVIZNOW_STRIPPABLE_NOTE_PREFIXES.any { clean.startsWith(it, ignoreCase = true) }
    }

    private val INLINE_UID_SPLIT_REGEX = Regex("""([^|\s])\s+(?=UID:\s)""", RegexOption.IGNORE_CASE)
    private val INLINE_AFTER_SOURCE_SPLIT_REGEX = Regex(
        """\b(Source:\s*(?:MovizNow|WaFlow|WaEduNex|EduNex))\s+(?=(?:UID|Role|Status|Expiry|City|Source|Updated):\s)""",
        RegexOption.IGNORE_CASE
    )
    private val INLINE_AFTER_UPDATED_SPLIT_REGEX = Regex(
        """\b(Updated:\s*\d{4}-\d{2}-\d{2}(?:T[0-9:.+\-Z]+)?)\s+(?=(?:UID|Role|Status|Expiry|City|Source|Updated):\s)""",
        RegexOption.IGNORE_CASE
    )
    private val NOTE_EXPIRY_REGEX = Regex(
        """(?:^|\||\s)Expiry:\s*(Lifetime|\d{4}-\d{2}-\d{2})""",
        RegexOption.IGNORE_CASE
    )

    private fun splitNoteSegments(note: String?): List<String> {
        if (note.isNullOrBlank()) return emptyList()
        val expanded = note
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(INLINE_AFTER_UPDATED_SPLIT_REGEX, "$1\n")
            .replace(INLINE_AFTER_SOURCE_SPLIT_REGEX, "$1\n")
            .replace(INLINE_UID_SPLIT_REGEX, "$1\n")
        return expanded.lineSequence()
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toList()
    }

    private fun isMovizNowMetadataLine(line: String): Boolean {
        val clean = line.trim()
        if (clean.isBlank()) return false
        val tokens = clean.split("|").map { it.trim() }.filter { it.isNotBlank() }
        val hasUid = tokens.any { it.startsWith("UID:", ignoreCase = true) }
        if (hasUid) return true
        val hasMovizNowSource = tokens.any {
            it.startsWith("Source:", ignoreCase = true) &&
                (it.contains("MovizNow", ignoreCase = true) ||
                    it.contains("WaFlow", ignoreCase = true) ||
                    it.contains("WaEduNex", ignoreCase = true) ||
                    it.contains("EduNex", ignoreCase = true))
        }
        if (hasMovizNowSource) return true
        val recognizedCount = tokens.count { isMovizNowNoteToken(it) }
        return recognizedCount >= 2 && tokens.any { isMovizNowStrippableNoteToken(it) }
    }

    fun hasMovizNowNoteMetadata(note: String?): Boolean {
        if (note.isNullOrBlank()) return false
        return splitNoteSegments(note).any { isMovizNowMetadataLine(it) }
    }

    fun hasDuplicateMovizNowNote(note: String?): Boolean {
        if (note.isNullOrBlank()) return false
        val segments = splitNoteSegments(note)
        val metaCount = segments.count { isMovizNowMetadataLine(it) }
        if (metaCount > 1) return true
        val personal = segments.filter { !isMovizNowMetadataLine(it) }
        return personal.size != personal.distinctBy { it.lowercase() }.size
    }

    fun extractExpiryFromNote(note: String?): String? {
        if (note.isNullOrBlank()) return null
        val segments = splitNoteSegments(note)
        val prioritized = segments.filter { isMovizNowMetadataLine(it) } + segments.filter { !isMovizNowMetadataLine(it) }
        for (seg in prioritized) {
            val match = NOTE_EXPIRY_REGEX.find(seg) ?: continue
            val value = match.groupValues[1].trim()
            if (value.equals("Lifetime", ignoreCase = true)) return "Lifetime"
            if (value.isNotBlank() && !value.equals("None", ignoreCase = true)) return value
        }
        return null
    }

    fun hasMovizNowCompany(company: String?): Boolean {
        return company?.trim()?.startsWith("MovizNow", ignoreCase = true) == true
    }

    fun hasPlaceholderEmail(person: GoogleContactPerson?): Boolean {
        if (person == null) return false
        return person.emailAddresses.any {
            it.trim().lowercase().endsWith("@moviznow.com")
        }
    }

    /**
     * Returns true when a contact carries any MovizNow-written metadata
     * (Status/Role Organization starting with "MovizNow", custom "Expiry" event,
     * structured MovizNow note with UID/Source/metadata tokens, or @moviznow.com email).
     */
    fun hasMovizNowMetadata(person: GoogleContactPerson?): Boolean {
        if (person == null) return false
        return hasMovizNowCompany(person.organizationCompany) ||
            !person.expiryEventDate.isNullOrBlank() ||
            hasMovizNowNoteMetadata(person.biography) ||
            hasPlaceholderEmail(person)
    }

    /**
     * Human-readable list of MovizNow fields that would be removed when cleaning
     * a contact (City and Name are always kept intact).
     */
    fun getMovizNowClearReasons(person: GoogleContactPerson?): List<String> {
        if (person == null) return emptyList()
        val reasons = mutableListOf<String>()
        if (hasMovizNowCompany(person.organizationCompany)) reasons.add("Clear role/status")
        if (!person.expiryEventDate.isNullOrBlank()) reasons.add("Remove separate expiry date")
        if (hasMovizNowNoteMetadata(person.biography)) reasons.add("Clear UID/meta note")
        if (hasPlaceholderEmail(person)) reasons.add("Remove placeholder email")
        if (hasMovizNowGroupLabel(person)) reasons.add("Remove MovizNow label")
        return reasons
    }

    /**
     * Preserves any personal/custom lines in an existing contact note (deduplicated)
     * while purging ALL old MovizNow metadata blocks (including inline-concatenated duplicates)
     * and writing ONLY [movizNowNote] once.
     */
    fun mergeNoteWithMovizNowMetadata(existingNote: String?, movizNowNote: String): String {
        val cleanIncoming = movizNowNote.trim()
        val incomingHasCity = Regex("""(?:^|\||\s)City:\s*\S""", RegexOption.IGNORE_CASE).containsMatchIn(cleanIncoming)
        val seenPersonal = linkedSetOf<String>()
        val personalLines = mutableListOf<String>()
        splitNoteSegments(existingNote).forEach { seg ->
            if (isMovizNowMetadataLine(seg)) return@forEach
            if (incomingHasCity && seg.startsWith("City:", ignoreCase = true) && !seg.contains("|")) return@forEach
            if (seenPersonal.add(seg.lowercase())) {
                personalLines.add(seg)
            }
        }
        return buildList {
            addAll(personalLines)
            if (cleanIncoming.isNotBlank()) add(cleanIncoming)
        }.joinToString("\n")
    }

    /**
     * Extracts ONLY the MovizNow metadata line from a contact note for diff comparison,
     * ignoring any personal note text the user saved on the contact.
     */
    fun extractMovizNowMetadataLine(existingNote: String?): String {
        return splitNoteSegments(existingNote)
            .firstOrNull { isMovizNowMetadataLine(it) }
            .orEmpty()
    }

    /**
     * Strips ONLY MovizNow metadata tokens (UID, Role, Status, Expiry, Source, Updated)
     * from a contact note (handling multiple/inline duplicates) while preserving personal
     * text and keeping `City:` tokens intact (deduplicated).
     * Returns null when nothing remains after stripping.
     */
    fun stripMovizNowMetadataFromNote(existingNote: String?, keepCityToken: Boolean = true): String? {
        if (existingNote.isNullOrBlank()) return null
        val seen = linkedSetOf<String>()
        val keptLines = mutableListOf<String>()
        splitNoteSegments(existingNote).forEach { line ->
            if (!isMovizNowMetadataLine(line)) {
                if (seen.add(line.lowercase())) keptLines.add(line)
                return@forEach
            }
            val remainingTokens = line.split("|")
                .map { it.trim() }
                .filter { token ->
                    if (token.isBlank()) return@filter false
                    if (token.startsWith("City:", ignoreCase = true)) return@filter keepCityToken
                    !isMovizNowStrippableNoteToken(token)
                }
            if (remainingTokens.isNotEmpty()) {
                val joined = remainingTokens.joinToString(" | ")
                if (seen.add(joined.lowercase())) keptLines.add(joined)
            }
        }
        val merged = keptLines.joinToString("\n").trim()
        return merged.ifBlank { null }
    }

    fun isMovizNowProfileUid(uid: String?): Boolean {
        val clean = uid?.trim().orEmpty()
        if (clean.isBlank()) return false
        return !clean.startsWith("waflow_", ignoreCase = true) &&
            !clean.startsWith("cleanup_", ignoreCase = true)
    }

    fun isMovizNowProfileLinked(user: com.moviznow.admin.data.model.UserProfile?): Boolean {
        if (user == null) return false
        if (user.status.equals("deleted", ignoreCase = true)) return false
        if (user.phone.isNullOrBlank()) return false
        return isMovizNowProfileUid(user.uid)
    }

    fun isMovizNowManagedContact(person: GoogleContactPerson?): Boolean {
        if (person == null) return false
        if (hasMovizNowGroupLabel(person)) return true
        // Fallback ONLY for local Phone (OEM) contacts that may strip GroupMembership rows.
        if (!person.isPhoneLocalAccount) return false
        return hasMovizNowCompany(person.organizationCompany) &&
            hasMovizNowNoteMetadata(person.biography)
    }

    /**
     * When duplicate raw contacts share a phone number, prefer the contact already
     * labeled or carrying MovizNow metadata so updates target the right record.
     */
    fun pickBestMatchingContact(
        candidates: List<GoogleContactPerson>,
        rawPhone: String?
    ): GoogleContactPerson? {
        val matches = candidates.filter {
            com.moviznow.admin.data.firebase.ChunkCodec.isPhoneMatchInContact(rawPhone, it)
        }
        if (matches.isEmpty()) return null
        return matches.firstOrNull { isMovizNowManagedContact(it) }
            ?: matches.firstOrNull { hasMovizNowMetadata(it) }
            ?: matches.first()
    }

    /**
     * Builds a normalized phone lookup set matching [ChunkCodec.isPhoneMatchInContact] semantics
     * (full match key + last-9-digits suffix) so unlinked cleanup agrees with contact linking.
     */
    fun buildLinkedPhoneKeys(phones: Iterable<String?>): Set<String> {
        val keys = hashSetOf<String>()
        phones.forEach { raw ->
            val key = com.moviznow.admin.data.firebase.ChunkCodec.phoneMatchKey(raw)
            if (key.isNotBlank()) {
                keys.add(key)
                if (key.length >= 9) keys.add(key.takeLast(9))
            }
        }
        return keys
    }

    /**
     * Returns true if any phone number on [person] matches [linkedPhoneKeys].
     */
    fun isContactLinkedToPhoneKeys(person: GoogleContactPerson, linkedPhoneKeys: Set<String>): Boolean {
        if (linkedPhoneKeys.isEmpty()) return false
        return person.phoneNumbers.any { p ->
            val key = com.moviznow.admin.data.firebase.ChunkCodec.phoneMatchKey(p)
            key.isNotBlank() && (
                key in linkedPhoneKeys ||
                    (key.length >= 9 && key.takeLast(9) in linkedPhoneKeys)
                )
        }
    }

    private fun loadGroupTitleMap(context: Context): Map<Long, String> {
        val map = hashMapOf<Long, String>()
        runCatching {
            context.contentResolver.query(
                ContactsContract.Groups.CONTENT_URI,
                arrayOf(ContactsContract.Groups._ID, ContactsContract.Groups.TITLE),
                "${ContactsContract.Groups.DELETED}=0",
                null,
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.Groups._ID)
                val titleIdx = cursor.getColumnIndexOrThrow(ContactsContract.Groups.TITLE)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val title = cursor.getString(titleIdx)?.trim().orEmpty()
                    if (title.isNotBlank()) map[id] = title
                }
            }
        }
        return map
    }

    val KNOWN_ADMIN_ACCOUNTS = listOf(
        "wmoviznow@gmail.com",
        "asmatn628@gmail.com",
        "asmatullah9327@gmail.com"
    )

    fun hasContactsPermission(context: Context): Boolean {
        val readGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        val writeGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
        return readGranted && writeGranted
    }

    private fun querySignedInDeviceGoogleAccounts(context: Context): List<String> {
        val accounts = linkedSetOf<String>()
        runCatching {
            val am = AccountManager.get(context)
            am.getAccountsByType(GOOGLE_ACCOUNT_TYPE).forEach { acc ->
                val name = acc.name?.trim().orEmpty()
                if (name.isNotBlank() && name.contains("@")) {
                    accounts.add(name)
                }
            }
        }
        if (hasContactsPermission(context)) {
            runCatching {
                context.contentResolver.query(
                    ContactsContract.RawContacts.CONTENT_URI,
                    arrayOf(ContactsContract.RawContacts.ACCOUNT_NAME),
                    "${ContactsContract.RawContacts.DELETED}=0 AND ${ContactsContract.RawContacts.ACCOUNT_TYPE}=?",
                    arrayOf(GOOGLE_ACCOUNT_TYPE),
                    null
                )?.use { cursor ->
                    val idx = cursor.getColumnIndex(ContactsContract.RawContacts.ACCOUNT_NAME)
                    while (cursor.moveToNext()) {
                        val name = if (idx >= 0) cursor.getString(idx)?.trim().orEmpty() else ""
                        if (name.isNotBlank() && name.contains("@")) accounts.add(name)
                    }
                }
            }
        }
        return accounts.toList()
    }

    suspend fun discoverGoogleAccounts(context: Context, savedAccount: String? = null): List<String> =
        withContext(Dispatchers.IO) {
            val deviceAccounts = querySignedInDeviceGoogleAccounts(context)
            val discovered = linkedSetOf<String>()
            deviceAccounts.forEach { discovered.add(it) }
            discovered.add(PHONE_LOCAL_ACCOUNT_KEY)
            if (!savedAccount.isNullOrBlank()) {
                val cleanSaved = if (isPhoneLocalTarget(savedAccount)) PHONE_LOCAL_ACCOUNT_KEY else savedAccount.trim()
                discovered.add(cleanSaved)
            }
            KNOWN_ADMIN_ACCOUNTS.forEach { discovered.add(it) }
            discovered.toList()
        }

    suspend fun resolveEffectiveGoogleAccount(context: Context, preferredAccount: String?): String =
        withContext(Dispatchers.IO) {
            val preferred = preferredAccount?.trim()?.takeIf { it.isNotBlank() }
            if (isPhoneLocalTarget(preferred)) {
                return@withContext PHONE_LOCAL_ACCOUNT_KEY
            }
            val deviceAccounts = querySignedInDeviceGoogleAccounts(context)
            if (deviceAccounts.isNotEmpty()) {
                if (preferred != null) {
                    val exactMatch = deviceAccounts.firstOrNull { it.equals(preferred, ignoreCase = true) }
                    if (exactMatch != null) return@withContext exactMatch
                }
                val knownSignedIn = KNOWN_ADMIN_ACCOUNTS.firstNotNullOfOrNull { known ->
                    deviceAccounts.firstOrNull { it.equals(known, ignoreCase = true) }
                }
                return@withContext knownSignedIn ?: deviceAccounts.first()
            }
            preferred ?: PHONE_LOCAL_ACCOUNT_KEY
        }

    suspend fun fetchLocalGoogleContacts(
        context: Context,
        targetAccountEmail: String?
    ): Result<List<GoogleContactPerson>> = withContext(Dispatchers.IO) {
        try {
            if (!hasContactsPermission(context)) {
                return@withContext Result.failure(SecurityException("Contacts permission is required."))
            }

            val selectionBuilder = StringBuilder("${ContactsContract.RawContacts.DELETED}=0")
            val args = mutableListOf<String>()
            if (isPhoneLocalTarget(targetAccountEmail)) {
                selectionBuilder.append(
                    " AND (${ContactsContract.RawContacts.ACCOUNT_TYPE} IS NULL OR ${ContactsContract.RawContacts.ACCOUNT_TYPE}='')"
                )
            } else {
                val cleanEmail = targetAccountEmail?.trim()?.takeIf { it.isNotBlank() }
                selectionBuilder.append(" AND ${ContactsContract.RawContacts.ACCOUNT_TYPE}=?")
                args.add(GOOGLE_ACCOUNT_TYPE)
                if (cleanEmail != null) {
                    selectionBuilder.append(" AND LOWER(${ContactsContract.RawContacts.ACCOUNT_NAME})=LOWER(?)")
                    args.add(cleanEmail)
                }
            }

            data class RawHeader(val rawId: Long, val displayNameFallback: String)
            val rawOrder = mutableListOf<Long>()
            val rawNames = hashMapOf<Long, String>()

            context.contentResolver.query(
                ContactsContract.RawContacts.CONTENT_URI,
                arrayOf(
                    ContactsContract.RawContacts._ID,
                    ContactsContract.RawContacts.DISPLAY_NAME_PRIMARY
                ),
                selectionBuilder.toString(),
                args.toTypedArray(),
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.RawContacts._ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.RawContacts.DISPLAY_NAME_PRIMARY)
                while (cursor.moveToNext()) {
                    val rawId = cursor.getLong(idIdx)
                    val disp = if (nameIdx >= 0) cursor.getString(nameIdx).orEmpty() else ""
                    rawOrder.add(rawId)
                    rawNames[rawId] = disp
                }
            }

            if (rawOrder.isEmpty()) {
                return@withContext Result.success(emptyList())
            }

            val phonesMap = hashMapOf<Long, MutableList<String>>()
            val emailsMap = hashMapOf<Long, MutableList<String>>()
            val notesMap = hashMapOf<Long, MutableList<String>>()
            val noteRowCountMap = hashMapOf<Long, Int>()
            val structuredNamesMap = hashMapOf<Long, String>()
            val citiesMap = hashMapOf<Long, String>()
            val orgCompanyMap = hashMapOf<Long, String>()
            val orgTitleMap = hashMapOf<Long, String>()
            val expiryEventMap = hashMapOf<Long, String>()
            val groupsMap = hashMapOf<Long, MutableList<String>>()
            val groupTitleById = loadGroupTitleMap(context)

            val mimeTypes = arrayOf(
                ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE,
                ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE,
                ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE,
                ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE,
                ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE,
                ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE,
                ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE,
                ContactsContract.CommonDataKinds.GroupMembership.CONTENT_ITEM_TYPE
            )

            // Batch fetch Data rows in chunks of 400 rawIds to keep SQLite bind vars safe
            rawOrder.chunked(400).forEach { chunk ->
                val inClause = chunk.joinToString(",") { "?" }
                val mimePlaceholders = mimeTypes.joinToString(",") { "?" }
                val dataSel = "${ContactsContract.Data.RAW_CONTACT_ID} IN ($inClause) AND " +
                    "${ContactsContract.Data.MIMETYPE} IN ($mimePlaceholders)"
                val dataArgs = chunk.map { it.toString() } + mimeTypes

                context.contentResolver.query(
                    ContactsContract.Data.CONTENT_URI,
                    arrayOf(
                        ContactsContract.Data.RAW_CONTACT_ID,
                        ContactsContract.Data.MIMETYPE,
                        ContactsContract.Data.DATA1,
                        ContactsContract.Data.DATA3,
                        ContactsContract.Data.DATA4,
                        ContactsContract.Data.DATA7
                    ),
                    dataSel,
                    dataArgs.toTypedArray(),
                    null
                )?.use { cursor ->
                    val rawIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data.RAW_CONTACT_ID)
                    val mimeIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data.MIMETYPE)
                    val data1Idx = cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA1)
                    val data3Idx = cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA3)
                    val data4Idx = cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA4)
                    val data7Idx = cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA7)
                    while (cursor.moveToNext()) {
                        val rawId = cursor.getLong(rawIdx)
                        val mime = cursor.getString(mimeIdx) ?: continue
                        val val1 = cursor.getString(data1Idx)?.trim().orEmpty()
                        val val3 = cursor.getString(data3Idx)?.trim().orEmpty()
                        val val4 = cursor.getString(data4Idx)?.trim().orEmpty()
                        val val7 = cursor.getString(data7Idx)?.trim().orEmpty()

                        when (mime) {
                            ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE -> {
                                if (val1.isNotBlank()) phonesMap.getOrPut(rawId) { mutableListOf() }.add(val1)
                            }
                            ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE -> {
                                if (val1.isNotBlank()) structuredNamesMap.putIfAbsent(rawId, val1)
                            }
                            ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE -> {
                                if (val1.isNotBlank()) emailsMap.getOrPut(rawId) { mutableListOf() }.add(val1)
                            }
                            ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE -> {
                                noteRowCountMap[rawId] = (noteRowCountMap[rawId] ?: 0) + 1
                                if (val1.isNotBlank()) notesMap.getOrPut(rawId) { mutableListOf() }.add(val1)
                            }
                            ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE -> {
                                if (val7.isNotBlank()) citiesMap.putIfAbsent(rawId, val7)
                            }
                            ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE -> {
                                val existingComp = orgCompanyMap[rawId].orEmpty()
                                val incomingIsMovizNow = hasMovizNowCompany(val1)
                                val existingIsMovizNow = hasMovizNowCompany(existingComp)
                                if (incomingIsMovizNow || (!existingIsMovizNow && orgCompanyMap[rawId] == null && orgTitleMap[rawId] == null)) {
                                    if (val1.isNotBlank()) orgCompanyMap[rawId] = val1
                                    if (val4.isNotBlank()) orgTitleMap[rawId] = val4
                                }
                            }
                            ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE -> {
                                if (val1.isNotBlank() && val3.equals(EVENT_LABEL_EXPIRY, ignoreCase = true)) {
                                    expiryEventMap[rawId] = val1
                                }
                            }
                            ContactsContract.CommonDataKinds.GroupMembership.CONTENT_ITEM_TYPE -> {
                                val gId = val1.toLongOrNull()
                                val title = gId?.let { groupTitleById[it] }
                                if (!title.isNullOrBlank()) {
                                    groupsMap.getOrPut(rawId) { mutableListOf() }.add(title)
                                }
                            }
                        }
                    }
                }
            }

            val isPhoneTarget = isPhoneLocalTarget(targetAccountEmail)
            val result = rawOrder.map { rawId ->
                GoogleContactPerson(
                    resourceName = "raw:$rawId",
                    etag = "",
                    displayName = structuredNamesMap[rawId]?.ifBlank { rawNames[rawId].orEmpty() }
                        ?: rawNames[rawId].orEmpty(),
                    phoneNumbers = phonesMap[rawId].orEmpty().distinct(),
                    emailAddresses = emailsMap[rawId].orEmpty().distinct(),
                    biography = notesMap[rawId]?.joinToString("\n")?.ifBlank { null },
                    birthday = null,
                    photoUrl = null,
                    city = citiesMap[rawId],
                    organizationCompany = orgCompanyMap[rawId],
                    organizationTitle = orgTitleMap[rawId],
                    expiryEventDate = expiryEventMap[rawId],
                    groupTitles = groupsMap[rawId].orEmpty().distinct(),
                    isPhoneLocalAccount = isPhoneTarget,
                    noteRowCount = noteRowCountMap[rawId] ?: 0
                )
            }
            Result.success(result)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Fast O(1) lookup for a single Google contact matching [rawPhone] without scanning
     * the entire device address book.
     */
    suspend fun findLocalGoogleContactByPhone(
        context: Context,
        targetAccountEmail: String?,
        rawPhone: String?
    ): Result<GoogleContactPerson?> = withContext(Dispatchers.IO) {
        try {
            if (!hasContactsPermission(context)) {
                return@withContext Result.failure(SecurityException("Contacts permission is required."))
            }
            val cleanPhone = rawPhone?.trim().orEmpty()
            val digits = cleanPhone.filter { it.isDigit() }
            if (digits.length < 7) {
                return@withContext Result.success(null)
            }

            val cleanEmail = targetAccountEmail?.trim()?.takeIf { it.isNotBlank() }
            val matchedRawIds = linkedSetOf<Long>()
            val rawNames = hashMapOf<Long, String>()

            // 1. Direct indexed PhoneLookup by phone number -> contactIds -> RawContacts in target Google account
            val contactIds = linkedSetOf<Long>()
            runCatching {
                val lookupUri = android.net.Uri.withAppendedPath(
                    ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                    android.net.Uri.encode(cleanPhone)
                )
                context.contentResolver.query(
                    lookupUri,
                    arrayOf(ContactsContract.PhoneLookup.CONTACT_ID),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    val cidIdx = cursor.getColumnIndex(ContactsContract.PhoneLookup.CONTACT_ID)
                    while (cursor.moveToNext()) {
                        if (cidIdx >= 0) {
                            val cid = cursor.getLong(cidIdx)
                            if (cid > 0L) contactIds.add(cid)
                        }
                    }
                }
            }

            val isPhoneTarget = isPhoneLocalTarget(cleanEmail)

            if (contactIds.isNotEmpty()) {
                contactIds.chunked(200).forEach { chunk ->
                    val inClause = chunk.joinToString(",") { "?" }
                    val sel = StringBuilder(
                        "${ContactsContract.RawContacts.CONTACT_ID} IN ($inClause) AND ${ContactsContract.RawContacts.DELETED}=0"
                    )
                    val args = chunk.map { it.toString() }.toMutableList()
                    if (isPhoneTarget) {
                        sel.append(" AND (${ContactsContract.RawContacts.ACCOUNT_TYPE} IS NULL OR ${ContactsContract.RawContacts.ACCOUNT_TYPE}='')")
                    } else {
                        sel.append(" AND ${ContactsContract.RawContacts.ACCOUNT_TYPE}=?")
                        args.add(GOOGLE_ACCOUNT_TYPE)
                        if (cleanEmail != null) {
                            sel.append(" AND LOWER(${ContactsContract.RawContacts.ACCOUNT_NAME})=LOWER(?)")
                            args.add(cleanEmail)
                        }
                    }
                    context.contentResolver.query(
                        ContactsContract.RawContacts.CONTENT_URI,
                        arrayOf(
                            ContactsContract.RawContacts._ID,
                            ContactsContract.RawContacts.DISPLAY_NAME_PRIMARY
                        ),
                        sel.toString(),
                        args.toTypedArray(),
                        null
                    )?.use { cursor ->
                        val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.RawContacts._ID)
                        val nameIdx = cursor.getColumnIndex(ContactsContract.RawContacts.DISPLAY_NAME_PRIMARY)
                        while (cursor.moveToNext()) {
                            val rawId = cursor.getLong(idIdx)
                            matchedRawIds.add(rawId)
                            if (nameIdx >= 0) {
                                rawNames[rawId] = cursor.getString(nameIdx).orEmpty()
                            }
                        }
                    }
                }
            }

            // 2. Fallback: indexed CommonDataKinds.Phone suffix search, then verify RawContacts account & non-deleted safely
            if (matchedRawIds.isEmpty()) {
                val tail7 = digits.takeLast(minOf(digits.length, 7))
                val tail4 = digits.takeLast(minOf(digits.length, 4))
                val candidateRawIds = linkedSetOf<Long>()
                runCatching {
                    val phoneSel = "${ContactsContract.CommonDataKinds.Phone.NORMALIZED_NUMBER} LIKE ? OR " +
                        "${ContactsContract.CommonDataKinds.Phone.NUMBER} LIKE ?"
                    val phoneArgs = arrayOf("%$tail7", "%$tail4")
                    context.contentResolver.query(
                        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                        arrayOf(ContactsContract.Data.RAW_CONTACT_ID),
                        phoneSel,
                        phoneArgs,
                        null
                    )?.use { cursor ->
                        val rawIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data.RAW_CONTACT_ID)
                        while (cursor.moveToNext()) {
                            val rId = cursor.getLong(rawIdx)
                            if (rId > 0L) candidateRawIds.add(rId)
                        }
                    }
                }

                if (candidateRawIds.isNotEmpty()) {
                    candidateRawIds.chunked(200).forEach { chunk ->
                        val inClause = chunk.joinToString(",") { "?" }
                        val sel = StringBuilder(
                            "${ContactsContract.RawContacts._ID} IN ($inClause) AND ${ContactsContract.RawContacts.DELETED}=0"
                        )
                        val args = chunk.map { it.toString() }.toMutableList()
                        if (isPhoneTarget) {
                            sel.append(" AND (${ContactsContract.RawContacts.ACCOUNT_TYPE} IS NULL OR ${ContactsContract.RawContacts.ACCOUNT_TYPE}='')")
                        } else {
                            sel.append(" AND ${ContactsContract.RawContacts.ACCOUNT_TYPE}=?")
                            args.add(GOOGLE_ACCOUNT_TYPE)
                            if (cleanEmail != null) {
                                sel.append(" AND LOWER(${ContactsContract.RawContacts.ACCOUNT_NAME})=LOWER(?)")
                                args.add(cleanEmail)
                            }
                        }
                        context.contentResolver.query(
                            ContactsContract.RawContacts.CONTENT_URI,
                            arrayOf(
                                ContactsContract.RawContacts._ID,
                                ContactsContract.RawContacts.DISPLAY_NAME_PRIMARY
                            ),
                            sel.toString(),
                            args.toTypedArray(),
                            null
                        )?.use { cursor ->
                            val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.RawContacts._ID)
                            val nameIdx = cursor.getColumnIndex(ContactsContract.RawContacts.DISPLAY_NAME_PRIMARY)
                            while (cursor.moveToNext()) {
                                val rawId = cursor.getLong(idIdx)
                                matchedRawIds.add(rawId)
                                if (nameIdx >= 0) {
                                    rawNames.putIfAbsent(rawId, cursor.getString(nameIdx).orEmpty())
                                }
                            }
                        }
                    }
                }
            }

            if (matchedRawIds.isEmpty()) {
                return@withContext Result.success(null)
            }

            val candidates = loadGoogleContactsByRawIds(context, matchedRawIds.toList(), rawNames, isPhoneTarget)
            val matched = pickBestMatchingContact(candidates, cleanPhone)
            Result.success(matched)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun loadGoogleContactsByRawIds(
        context: Context,
        rawIds: List<Long>,
        rawNames: Map<Long, String>,
        isPhoneLocalAccount: Boolean = false
    ): List<GoogleContactPerson> {
        if (rawIds.isEmpty()) return emptyList()
        val phonesMap = hashMapOf<Long, MutableList<String>>()
        val emailsMap = hashMapOf<Long, MutableList<String>>()
        val notesMap = hashMapOf<Long, MutableList<String>>()
        val noteRowCountMap = hashMapOf<Long, Int>()
        val structuredNamesMap = hashMapOf<Long, String>()
        val citiesMap = hashMapOf<Long, String>()
        val orgCompanyMap = hashMapOf<Long, String>()
        val orgTitleMap = hashMapOf<Long, String>()
        val expiryEventMap = hashMapOf<Long, String>()
        val groupsMap = hashMapOf<Long, MutableList<String>>()
        val groupTitleById = loadGroupTitleMap(context)

        val mimeTypes = arrayOf(
            ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE,
            ContactsContract.CommonDataKinds.GroupMembership.CONTENT_ITEM_TYPE
        )

        rawIds.chunked(400).forEach { chunk ->
            val inClause = chunk.joinToString(",") { "?" }
            val mimePlaceholders = mimeTypes.joinToString(",") { "?" }
            val dataSel = "${ContactsContract.Data.RAW_CONTACT_ID} IN ($inClause) AND " +
                "${ContactsContract.Data.MIMETYPE} IN ($mimePlaceholders)"
            val dataArgs = chunk.map { it.toString() } + mimeTypes

            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(
                    ContactsContract.Data.RAW_CONTACT_ID,
                    ContactsContract.Data.MIMETYPE,
                    ContactsContract.Data.DATA1,
                    ContactsContract.Data.DATA3,
                    ContactsContract.Data.DATA4,
                    ContactsContract.Data.DATA7
                ),
                dataSel,
                dataArgs.toTypedArray(),
                null
            )?.use { cursor ->
                val rawIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data.RAW_CONTACT_ID)
                val mimeIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data.MIMETYPE)
                val data1Idx = cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA1)
                val data3Idx = cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA3)
                val data4Idx = cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA4)
                val data7Idx = cursor.getColumnIndexOrThrow(ContactsContract.Data.DATA7)
                while (cursor.moveToNext()) {
                    val rawId = cursor.getLong(rawIdx)
                    val mime = cursor.getString(mimeIdx) ?: continue
                    val val1 = cursor.getString(data1Idx)?.trim().orEmpty()
                    val val3 = cursor.getString(data3Idx)?.trim().orEmpty()
                    val val4 = cursor.getString(data4Idx)?.trim().orEmpty()
                    val val7 = cursor.getString(data7Idx)?.trim().orEmpty()

                    when (mime) {
                        ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE -> {
                            if (val1.isNotBlank()) phonesMap.getOrPut(rawId) { mutableListOf() }.add(val1)
                        }
                        ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE -> {
                            if (val1.isNotBlank()) structuredNamesMap.putIfAbsent(rawId, val1)
                        }
                        ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE -> {
                            if (val1.isNotBlank()) emailsMap.getOrPut(rawId) { mutableListOf() }.add(val1)
                        }
                        ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE -> {
                            noteRowCountMap[rawId] = (noteRowCountMap[rawId] ?: 0) + 1
                            if (val1.isNotBlank()) notesMap.getOrPut(rawId) { mutableListOf() }.add(val1)
                        }
                        ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE -> {
                            if (val7.isNotBlank()) citiesMap.putIfAbsent(rawId, val7)
                        }
                        ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE -> {
                            val existingComp = orgCompanyMap[rawId].orEmpty()
                            val incomingIsMovizNow = hasMovizNowCompany(val1)
                            val existingIsMovizNow = hasMovizNowCompany(existingComp)
                            if (incomingIsMovizNow || (!existingIsMovizNow && orgCompanyMap[rawId] == null && orgTitleMap[rawId] == null)) {
                                if (val1.isNotBlank()) orgCompanyMap[rawId] = val1
                                if (val4.isNotBlank()) orgTitleMap[rawId] = val4
                            }
                        }
                        ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE -> {
                            if (val1.isNotBlank() && val3.equals(EVENT_LABEL_EXPIRY, ignoreCase = true)) {
                                expiryEventMap[rawId] = val1
                            }
                        }
                        ContactsContract.CommonDataKinds.GroupMembership.CONTENT_ITEM_TYPE -> {
                            val gId = val1.toLongOrNull()
                            val title = gId?.let { groupTitleById[it] }
                            if (!title.isNullOrBlank()) {
                                groupsMap.getOrPut(rawId) { mutableListOf() }.add(title)
                            }
                        }
                    }
                }
            }
        }

        return rawIds.map { rawId ->
            GoogleContactPerson(
                resourceName = "raw:$rawId",
                etag = "",
                displayName = structuredNamesMap[rawId]?.ifBlank { rawNames[rawId].orEmpty() }
                    ?: rawNames[rawId].orEmpty(),
                phoneNumbers = phonesMap[rawId].orEmpty().distinct(),
                emailAddresses = emailsMap[rawId].orEmpty().distinct(),
                biography = notesMap[rawId]?.joinToString("\n")?.ifBlank { null },
                birthday = null,
                photoUrl = null,
                city = citiesMap[rawId],
                organizationCompany = orgCompanyMap[rawId],
                organizationTitle = orgTitleMap[rawId],
                expiryEventDate = expiryEventMap[rawId],
                groupTitles = groupsMap[rawId].orEmpty().distinct(),
                isPhoneLocalAccount = isPhoneLocalAccount,
                noteRowCount = noteRowCountMap[rawId] ?: 0
            )
        }
    }

    suspend fun getOrCreateLocalContactGroup(
        context: Context,
        groupTitle: String,
        accountEmail: String
    ): Long? = withContext(Dispatchers.IO) {
        if (!hasContactsPermission(context) || accountEmail.isBlank()) return@withContext null
        try {
            if (isPhoneLocalTarget(accountEmail)) {
                context.contentResolver.query(
                    ContactsContract.Groups.CONTENT_URI,
                    arrayOf(ContactsContract.Groups._ID),
                    "${ContactsContract.Groups.DELETED}=0 AND (${ContactsContract.Groups.ACCOUNT_TYPE} IS NULL OR ${ContactsContract.Groups.ACCOUNT_TYPE}='') AND ${ContactsContract.Groups.TITLE}=?",
                    arrayOf(groupTitle),
                    null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        return@withContext cursor.getLong(cursor.getColumnIndexOrThrow(ContactsContract.Groups._ID))
                    }
                }
                val cv = ContentValues().apply {
                    put(ContactsContract.Groups.TITLE, groupTitle)
                    put(ContactsContract.Groups.GROUP_VISIBLE, 1)
                }
                val insertedUri = context.contentResolver.insert(ContactsContract.Groups.CONTENT_URI, cv)
                return@withContext insertedUri?.let { ContentUris.parseId(it) }
            }

            context.contentResolver.query(
                ContactsContract.Groups.CONTENT_URI,
                arrayOf(ContactsContract.Groups._ID),
                "${ContactsContract.Groups.DELETED}=0 AND ${ContactsContract.Groups.ACCOUNT_TYPE}=? AND " +
                    "LOWER(${ContactsContract.Groups.ACCOUNT_NAME})=LOWER(?) AND ${ContactsContract.Groups.TITLE}=?",
                arrayOf(GOOGLE_ACCOUNT_TYPE, accountEmail.trim(), groupTitle),
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    return@withContext cursor.getLong(cursor.getColumnIndexOrThrow(ContactsContract.Groups._ID))
                }
            }

            val cv = ContentValues().apply {
                put(ContactsContract.Groups.TITLE, groupTitle)
                put(ContactsContract.Groups.GROUP_VISIBLE, 1)
                put(ContactsContract.Groups.ACCOUNT_TYPE, GOOGLE_ACCOUNT_TYPE)
                put(ContactsContract.Groups.ACCOUNT_NAME, accountEmail.trim())
            }
            val insertedUri = context.contentResolver.insert(ContactsContract.Groups.CONTENT_URI, cv)
            insertedUri?.let { ContentUris.parseId(it) }
        } catch (_: Exception) {
            null
        }
    }

    suspend fun upsertLocalGoogleContact(
        context: Context,
        accountEmail: String,
        existing: GoogleContactPerson?,
        formattedName: String,
        phone: String,
        email: String?,
        note: String,
        groupId: Long?,
        city: String? = null,
        roleTitle: String? = null,
        companyStatus: String? = null,
        expiryEventDate: String? = null
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            if (!hasContactsPermission(context)) {
                return@withContext Result.failure(SecurityException("Contacts permission is required."))
            }

            val isPhoneTarget = isPhoneLocalTarget(accountEmail)
            val cleanAccount = accountEmail.trim()
            val cleanEmail = com.moviznow.admin.data.firebase.ChunkCodec.cleanContactEmail(email)
            val cleanCity = com.moviznow.admin.data.firebase.ChunkCodec.cleanContactCity(city)
            val cleanRoleTitle = roleTitle?.trim()?.takeIf { it.isNotBlank() }
            val cleanCompany = companyStatus?.trim()?.takeIf { it.isNotBlank() }
            val rawId = existing?.resourceName?.removePrefix("raw:")?.toLongOrNull()

            if (rawId == null || rawId <= 0L) {
                // Insert new RawContact bound either to Phone (null/null) or selected Google Account (com.google)
                val ops = arrayListOf<ContentProviderOperation>()
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.RawContacts.CONTENT_URI)
                        .withValue(ContactsContract.RawContacts.ACCOUNT_TYPE, if (isPhoneTarget) null else GOOGLE_ACCOUNT_TYPE)
                        .withValue(ContactsContract.RawContacts.ACCOUNT_NAME, if (isPhoneTarget) null else cleanAccount)
                        .build()
                )
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
                        .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, formattedName)
                        .withValue(ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME, formattedName)
                        .build()
                )
                ops.add(
                    ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
                        .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, phone)
                        .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE)
                        .build()
                )
                if (cleanEmail != null) {
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                            .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE)
                            .withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, cleanEmail)
                            .withValue(ContactsContract.CommonDataKinds.Email.TYPE, ContactsContract.CommonDataKinds.Email.TYPE_OTHER)
                            .build()
                    )
                }
                if (cleanCity != null) {
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                            .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE)
                            .withValue(ContactsContract.CommonDataKinds.StructuredPostal.CITY, cleanCity)
                            .withValue(ContactsContract.CommonDataKinds.StructuredPostal.TYPE, ContactsContract.CommonDataKinds.StructuredPostal.TYPE_HOME)
                            .build()
                    )
                }
                if (cleanCompany != null || cleanRoleTitle != null) {
                    val orgOp = ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                        .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                        .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE)
                        .withValue(ContactsContract.CommonDataKinds.Organization.TYPE, ContactsContract.CommonDataKinds.Organization.TYPE_WORK)
                    if (cleanCompany != null) orgOp.withValue(ContactsContract.CommonDataKinds.Organization.COMPANY, cleanCompany)
                    if (cleanRoleTitle != null) orgOp.withValue(ContactsContract.CommonDataKinds.Organization.TITLE, cleanRoleTitle)
                    ops.add(orgOp.build())
                }
                // Expiry date is stored inside the Note and Company summary only (no separate Event row).
                val cleanNote = mergeNoteWithMovizNowMetadata(null, note)
                if (cleanNote.isNotBlank()) {
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                            .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE)
                            .withValue(ContactsContract.CommonDataKinds.Note.NOTE, cleanNote)
                            .build()
                    )
                }
                if (groupId != null) {
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                            .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.GroupMembership.CONTENT_ITEM_TYPE)
                            .withValue(ContactsContract.CommonDataKinds.GroupMembership.GROUP_ROW_ID, groupId)
                            .build()
                    )
                }
                context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            } else {
                // Update ONLY metadata (plus legacy MovizNow name cleanup) on existing linked contacts:
                // - Clean legacy MovizNow prefixes/placeholders; otherwise keep existing non-blank names.
                // - Preserve personal notes, personal employers/jobs, personal emails, and real birthdays/events.
                // - Add "Modified by MovizNow" label while keeping existing labels intact.
                val ops = arrayListOf<ContentProviderOperation>()

                val existingNameId = findDataRowId(context, rawId, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
                val existingDisplay = existing?.displayName.orEmpty().trim()
                val shouldWriteCleanName = formattedName.isNotBlank() && (
                    existingDisplay.isBlank() ||
                        (com.moviznow.admin.data.firebase.ChunkCodec.hasLegacyMovizNowContactName(existingDisplay) &&
                            existingDisplay != formattedName.trim())
                    )
                if (shouldWriteCleanName) {
                    if (existingNameId != null) {
                        ops.add(
                            ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                                .withSelection("${ContactsContract.Data._ID}=?", arrayOf(existingNameId.toString()))
                                .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, formattedName)
                                .withValue(ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME, formattedName)
                                .withValue(ContactsContract.CommonDataKinds.StructuredName.MIDDLE_NAME, null as String?)
                                .withValue(ContactsContract.CommonDataKinds.StructuredName.FAMILY_NAME, null as String?)
                                .withValue(ContactsContract.CommonDataKinds.StructuredName.PREFIX, null as String?)
                                .withValue(ContactsContract.CommonDataKinds.StructuredName.SUFFIX, null as String?)
                                .build()
                        )
                    } else {
                        ops.add(
                            ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                                .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                                .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
                                .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, formattedName)
                                .withValue(ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME, formattedName)
                                .build()
                        )
                    }
                }

                val existingPhoneId = findDataRowId(context, rawId, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
                if (existingPhoneId == null && phone.isNotBlank()) {
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                            .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
                            .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, phone)
                            .withValue(ContactsContract.CommonDataKinds.Phone.TYPE, ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE)
                            .build()
                    )
                }

                if (cleanCity != null) {
                    val existingPostalId = findDataRowId(context, rawId, ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE)
                    if (existingPostalId != null) {
                        ops.add(
                            ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                                .withSelection("${ContactsContract.Data._ID}=?", arrayOf(existingPostalId.toString()))
                                .withValue(ContactsContract.CommonDataKinds.StructuredPostal.CITY, cleanCity)
                                .build()
                        )
                    } else {
                        ops.add(
                            ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                                .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                                .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE)
                                .withValue(ContactsContract.CommonDataKinds.StructuredPostal.CITY, cleanCity)
                                .withValue(ContactsContract.CommonDataKinds.StructuredPostal.TYPE, ContactsContract.CommonDataKinds.StructuredPostal.TYPE_HOME)
                                .build()
                        )
                    }
                } else {
                    // Clean up only literal placeholder "(city)" / "city" rows; leave real cities intact.
                    findPlaceholderCityRowIds(context, rawId).forEach { rowId ->
                        ops.add(
                            ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                                .withSelection("${ContactsContract.Data._ID}=?", arrayOf(rowId.toString()))
                                .build()
                        )
                    }
                }

                if (cleanCompany != null || cleanRoleTitle != null) {
                    // Target ONLY MovizNow's Organization rows so personal employers/titles are preserved.
                    val movizOrgIds = findMovizNowOrganizationRowIds(context, rawId)
                    if (movizOrgIds.isNotEmpty()) {
                        val upd = ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                            .withSelection("${ContactsContract.Data._ID}=?", arrayOf(movizOrgIds.first().toString()))
                        if (cleanCompany != null) upd.withValue(ContactsContract.CommonDataKinds.Organization.COMPANY, cleanCompany)
                        upd.withValue(ContactsContract.CommonDataKinds.Organization.TITLE, cleanRoleTitle)
                        ops.add(upd.build())
                        movizOrgIds.drop(1).forEach { dupOrgId ->
                            ops.add(
                                ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                                    .withSelection("${ContactsContract.Data._ID}=?", arrayOf(dupOrgId.toString()))
                                    .build()
                            )
                        }
                    } else {
                        val ins = ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                            .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE)
                            .withValue(ContactsContract.CommonDataKinds.Organization.TYPE, ContactsContract.CommonDataKinds.Organization.TYPE_WORK)
                        if (cleanCompany != null) ins.withValue(ContactsContract.CommonDataKinds.Organization.COMPANY, cleanCompany)
                        if (cleanRoleTitle != null) ins.withValue(ContactsContract.CommonDataKinds.Organization.TITLE, cleanRoleTitle)
                        ops.add(ins.build())
                    }
                }

                // Always remove any separate custom "Expiry" Event rows; expiry lives in Note & Company only.
                findExpiryEventRowIds(context, rawId).forEach { rowId ->
                    ops.add(
                        ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                            .withSelection("${ContactsContract.Data._ID}=?", arrayOf(rowId.toString()))
                            .build()
                    )
                }

                // Consolidate ALL Note rows into a single merged Note row and delete any duplicate rows.
                val noteRows = findAllNoteRows(context, rawId)
                if (note.isNotBlank()) {
                    val combinedExisting = noteRows.map { it.second }.filter { it.isNotBlank() }
                        .joinToString("\n")
                        .ifBlank { existing?.biography.orEmpty() }
                    val mergedNote = mergeNoteWithMovizNowMetadata(combinedExisting, note)
                    if (noteRows.isNotEmpty()) {
                        val primaryRow = noteRows.first()
                        if (mergedNote != primaryRow.second.trim()) {
                            ops.add(
                                ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                                    .withSelection("${ContactsContract.Data._ID}=?", arrayOf(primaryRow.first.toString()))
                                    .withValue(ContactsContract.CommonDataKinds.Note.NOTE, mergedNote)
                                    .build()
                            )
                        }
                        noteRows.drop(1).forEach { dupRow ->
                            ops.add(
                                ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                                    .withSelection("${ContactsContract.Data._ID}=?", arrayOf(dupRow.first.toString()))
                                    .build()
                            )
                        }
                    } else {
                        ops.add(
                            ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                                .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                                .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE)
                                .withValue(ContactsContract.CommonDataKinds.Note.NOTE, mergedNote)
                                .build()
                        )
                    }
                }

                if (cleanEmail != null) {
                    val hasMatchingEmail = existing?.emailAddresses?.any { it.equals(cleanEmail, ignoreCase = true) } == true
                    if (!hasMatchingEmail) {
                        // Insert alongside any personal email instead of overwriting existing personal emails.
                        ops.add(
                            ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                                .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                                .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE)
                                .withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, cleanEmail)
                                .withValue(ContactsContract.CommonDataKinds.Email.TYPE, ContactsContract.CommonDataKinds.Email.TYPE_OTHER)
                                .build()
                        )
                    }
                }
                // Always clean up synthetic @moviznow.com placeholder emails; leave real emails intact.
                findPlaceholderEmailRowIds(context, rawId).forEach { rowId ->
                    ops.add(
                        ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                            .withSelection("${ContactsContract.Data._ID}=?", arrayOf(rowId.toString()))
                            .build()
                    )
                }

                // Always preserve existing labels (e.g. "Created by MovizNow") and add the requested label if missing.
                if (groupId != null && !isInGroup(context, rawId, groupId)) {
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                            .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.GroupMembership.CONTENT_ITEM_TYPE)
                            .withValue(ContactsContract.CommonDataKinds.GroupMembership.GROUP_ROW_ID, groupId)
                            .build()
                    )
                }

                if (ops.isNotEmpty()) {
                    context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Removes ONLY MovizNow-written metadata (Role/Status Organization row, custom "Expiry" event,
     * UID/Role/Status/Expiry/Source/Updated tokens from Note, placeholder @moviznow.com emails, and
     * Created/Modified by MovizNow group labels) ONLY from a contact linked to a MovizNow profile
     * (matching [linkedPhoneKeys]). Unlinked/personal contacts are never modified.
     *
     * Always preserves: contact Name, Phone numbers, City (StructuredPostal and City: note token),
     * personal emails, personal employers/jobs, personal notes, birthdays/events, and other labels.
     */
    suspend fun clearMovizNowMetadataFromContact(
        context: Context,
        accountEmail: String,
        existing: GoogleContactPerson?,
        linkedPhoneKeys: Set<String> = emptySet()
    ): Result<Boolean> = withContext(Dispatchers.IO) {
        try {
            if (!hasContactsPermission(context)) {
                return@withContext Result.failure(SecurityException("Contacts permission is required."))
            }
            if (existing == null) return@withContext Result.success(false)
            if (linkedPhoneKeys.isEmpty() || !isContactLinkedToPhoneKeys(existing, linkedPhoneKeys)) {
                return@withContext Result.success(false)
            }
            if (!hasMovizNowMetadata(existing) && !hasMovizNowGroupLabel(existing)) {
                return@withContext Result.success(false)
            }
            val rawId = existing.resourceName.removePrefix("raw:").toLongOrNull()
                ?: return@withContext Result.success(false)
            if (rawId <= 0L) return@withContext Result.success(false)

            val ops = arrayListOf<ContentProviderOperation>()

            // 1. Remove ONLY MovizNow-owned Organization rows (Status + Role)
            findMovizNowOrganizationRowIds(context, rawId).forEach { rowId ->
                ops.add(
                    ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                        .withSelection("${ContactsContract.Data._ID}=?", arrayOf(rowId.toString()))
                        .build()
                )
            }

            // 2. Remove ONLY custom "Expiry" event row (birthdays/anniversaries untouched)
            findExpiryEventRowIds(context, rawId).forEach { rowId ->
                ops.add(
                    ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                        .withSelection("${ContactsContract.Data._ID}=?", arrayOf(rowId.toString()))
                        .build()
                )
            }

            // 3. Strip ONLY UID/Role/Status/Expiry/Source/Updated across ALL Note rows (merge & delete duplicates)
            val noteRows = findAllNoteRows(context, rawId)
            if (noteRows.isNotEmpty()) {
                val rawNote = noteRows.map { it.second }.filter { it.isNotBlank() }
                    .joinToString("\n")
                    .ifBlank { existing.biography.orEmpty() }
                if (hasMovizNowNoteMetadata(rawNote) || noteRows.size > 1) {
                    val primaryRow = noteRows.first()
                    val cleanedNote = stripMovizNowMetadataFromNote(rawNote, keepCityToken = true)
                    if (cleanedNote == null) {
                        ops.add(
                            ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                                .withSelection("${ContactsContract.Data._ID}=?", arrayOf(primaryRow.first.toString()))
                                .build()
                        )
                    } else if (cleanedNote != primaryRow.second.trim()) {
                        ops.add(
                            ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                                .withSelection("${ContactsContract.Data._ID}=?", arrayOf(primaryRow.first.toString()))
                                .withValue(ContactsContract.CommonDataKinds.Note.NOTE, cleanedNote)
                                .build()
                        )
                    }
                    noteRows.drop(1).forEach { dupRow ->
                        ops.add(
                            ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                                .withSelection("${ContactsContract.Data._ID}=?", arrayOf(dupRow.first.toString()))
                                .build()
                        )
                    }
                }
            }

            // 4. Remove ONLY synthetic @moviznow.com placeholder emails (real emails untouched)
            findPlaceholderEmailRowIds(context, rawId).forEach { rowId ->
                ops.add(
                    ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                        .withSelection("${ContactsContract.Data._ID}=?", arrayOf(rowId.toString()))
                        .build()
                )
            }

            // 5. Remove ONLY MovizNow group memberships (all personal labels preserved)
            val groupTitleById = loadGroupTitleMap(context)
            findMovizNowGroupMembershipRowIds(context, rawId, groupTitleById).forEach { rowId ->
                ops.add(
                    ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                        .withSelection("${ContactsContract.Data._ID}=?", arrayOf(rowId.toString()))
                        .build()
                )
            }

            if (ops.isEmpty()) return@withContext Result.success(false)
            context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            Result.success(true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun findDataRowId(context: Context, rawContactId: Long, mimeType: String): Long? {
        context.contentResolver.query(
            ContactsContract.Data.CONTENT_URI,
            arrayOf(ContactsContract.Data._ID),
            "${ContactsContract.Data.RAW_CONTACT_ID}=? AND ${ContactsContract.Data.MIMETYPE}=?",
            arrayOf(rawContactId.toString(), mimeType),
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                return cursor.getLong(cursor.getColumnIndexOrThrow(ContactsContract.Data._ID))
            }
        }
        return null
    }

    private fun isInGroup(context: Context, rawContactId: Long, groupId: Long): Boolean {
        context.contentResolver.query(
            ContactsContract.Data.CONTENT_URI,
            arrayOf(ContactsContract.Data._ID),
            "${ContactsContract.Data.RAW_CONTACT_ID}=? AND ${ContactsContract.Data.MIMETYPE}=? AND " +
                "${ContactsContract.CommonDataKinds.GroupMembership.GROUP_ROW_ID}=?",
            arrayOf(
                rawContactId.toString(),
                ContactsContract.CommonDataKinds.GroupMembership.CONTENT_ITEM_TYPE,
                groupId.toString()
            ),
            null
        )?.use { cursor ->
            return cursor.moveToFirst()
        }
        return false
    }

    private fun findAllNoteRows(context: Context, rawContactId: Long): List<Pair<Long, String>> {
        val rows = mutableListOf<Pair<Long, String>>()
        runCatching {
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.Data._ID, ContactsContract.CommonDataKinds.Note.NOTE),
                "${ContactsContract.Data.RAW_CONTACT_ID}=? AND ${ContactsContract.Data.MIMETYPE}=?",
                arrayOf(rawContactId.toString(), ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE),
                "${ContactsContract.Data._ID} ASC"
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data._ID)
                val noteIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Note.NOTE)
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idIdx)
                    val text = if (noteIdx >= 0) cursor.getString(noteIdx).orEmpty() else ""
                    rows.add(id to text)
                }
            }
        }
        return rows
    }

    private fun findMovizNowOrganizationRowIds(context: Context, rawContactId: Long): List<Long> {
        val ids = mutableListOf<Long>()
        runCatching {
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(
                    ContactsContract.Data._ID,
                    ContactsContract.CommonDataKinds.Organization.COMPANY
                ),
                "${ContactsContract.Data.RAW_CONTACT_ID}=? AND ${ContactsContract.Data.MIMETYPE}=?",
                arrayOf(rawContactId.toString(), ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE),
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data._ID)
                val compIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Organization.COMPANY)
                while (cursor.moveToNext()) {
                    val company = if (compIdx >= 0) cursor.getString(compIdx)?.trim().orEmpty() else ""
                    if (hasMovizNowCompany(company)) {
                        ids.add(cursor.getLong(idIdx))
                    }
                }
            }
        }
        return ids
    }

    private fun findMovizNowGroupMembershipRowIds(
        context: Context,
        rawContactId: Long,
        groupTitleById: Map<Long, String>
    ): List<Long> {
        val ids = mutableListOf<Long>()
        runCatching {
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(
                    ContactsContract.Data._ID,
                    ContactsContract.CommonDataKinds.GroupMembership.GROUP_ROW_ID
                ),
                "${ContactsContract.Data.RAW_CONTACT_ID}=? AND ${ContactsContract.Data.MIMETYPE}=?",
                arrayOf(rawContactId.toString(), ContactsContract.CommonDataKinds.GroupMembership.CONTENT_ITEM_TYPE),
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data._ID)
                val gidIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.GroupMembership.GROUP_ROW_ID)
                while (cursor.moveToNext()) {
                    val gId = if (gidIdx >= 0) cursor.getLong(gidIdx) else continue
                    val title = groupTitleById[gId]?.trim().orEmpty()
                    if (
                        title.equals(GROUP_CREATED_BY_MOVIZNOW, ignoreCase = true) ||
                        title.equals(GROUP_MODIFIED_BY_MOVIZNOW, ignoreCase = true)
                    ) {
                        ids.add(cursor.getLong(idIdx))
                    }
                }
            }
        }
        return ids
    }

    private fun findExpiryEventRowIds(context: Context, rawContactId: Long): List<Long> {
        val ids = mutableListOf<Long>()
        runCatching {
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.Data._ID, ContactsContract.Data.DATA3),
                "${ContactsContract.Data.RAW_CONTACT_ID}=? AND ${ContactsContract.Data.MIMETYPE}=?",
                arrayOf(rawContactId.toString(), ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE),
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data._ID)
                val labelIdx = cursor.getColumnIndex(ContactsContract.Data.DATA3)
                while (cursor.moveToNext()) {
                    val label = if (labelIdx >= 0) cursor.getString(labelIdx)?.trim().orEmpty() else ""
                    if (label.equals(EVENT_LABEL_EXPIRY, ignoreCase = true)) {
                        ids.add(cursor.getLong(idIdx))
                    }
                }
            }
        }
        return ids
    }

    /**
     * Purges ALL separate custom "Expiry" Event rows from ALL contacts on the device.
     * Leaves birthdays, anniversaries, other events, and all personal fields untouched.
     */
    suspend fun purgeAllExpiryEventRows(context: Context): Result<Int> = withContext(Dispatchers.IO) {
        try {
            if (!hasContactsPermission(context)) {
                return@withContext Result.failure(SecurityException("Contacts permission is required."))
            }
            val idsToDelete = mutableListOf<Long>()
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(
                    ContactsContract.Data._ID,
                    ContactsContract.Data.DATA2,
                    ContactsContract.Data.DATA3
                ),
                "${ContactsContract.Data.MIMETYPE}=?",
                arrayOf(ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE),
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data._ID)
                val typeIdx = cursor.getColumnIndex(ContactsContract.Data.DATA2)
                val labelIdx = cursor.getColumnIndex(ContactsContract.Data.DATA3)
                while (cursor.moveToNext()) {
                    val eventType = if (typeIdx >= 0) cursor.getInt(typeIdx) else -1
                    val label = if (labelIdx >= 0) cursor.getString(labelIdx)?.trim().orEmpty() else ""
                    if (eventType == ContactsContract.CommonDataKinds.Event.TYPE_CUSTOM &&
                        label.equals(EVENT_LABEL_EXPIRY, ignoreCase = true)
                    ) {
                        idsToDelete.add(cursor.getLong(idIdx))
                    }
                }
            }
            if (idsToDelete.isEmpty()) return@withContext Result.success(0)
            idsToDelete.chunked(400).forEach { chunk ->
                val ops = ArrayList<ContentProviderOperation>(chunk.size)
                chunk.forEach { rowId ->
                    ops.add(
                        ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                            .withSelection("${ContactsContract.Data._ID}=?", arrayOf(rowId.toString()))
                            .build()
                    )
                }
                context.contentResolver.applyBatch(ContactsContract.AUTHORITY, ops)
            }
            Result.success(idsToDelete.size)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun findPlaceholderCityRowIds(context: Context, rawContactId: Long): List<Long> {
        val ids = mutableListOf<Long>()
        runCatching {
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(
                    ContactsContract.Data._ID,
                    ContactsContract.Data.DATA4,
                    ContactsContract.Data.DATA7
                ),
                "${ContactsContract.Data.RAW_CONTACT_ID}=? AND ${ContactsContract.Data.MIMETYPE}=?",
                arrayOf(rawContactId.toString(), ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE),
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data._ID)
                val streetIdx = cursor.getColumnIndex(ContactsContract.Data.DATA4)
                val cityIdx = cursor.getColumnIndex(ContactsContract.Data.DATA7)
                while (cursor.moveToNext()) {
                    val street = if (streetIdx >= 0) cursor.getString(streetIdx)?.trim().orEmpty() else ""
                    val city = if (cityIdx >= 0) cursor.getString(cityIdx)?.trim().orEmpty() else ""
                    val unwrapped = city.removePrefix("(").removeSuffix(")").trim()
                    if (street.isBlank() && unwrapped.equals("city", ignoreCase = true)) {
                        ids.add(cursor.getLong(idIdx))
                    }
                }
            }
        }
        return ids
    }

    private fun findPlaceholderEmailRowIds(context: Context, rawContactId: Long): List<Long> {
        val ids = mutableListOf<Long>()
        runCatching {
            context.contentResolver.query(
                ContactsContract.Data.CONTENT_URI,
                arrayOf(ContactsContract.Data._ID, ContactsContract.Data.DATA1),
                "${ContactsContract.Data.RAW_CONTACT_ID}=? AND ${ContactsContract.Data.MIMETYPE}=?",
                arrayOf(rawContactId.toString(), ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE),
                null
            )?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(ContactsContract.Data._ID)
                val addrIdx = cursor.getColumnIndex(ContactsContract.Data.DATA1)
                while (cursor.moveToNext()) {
                    val addr = if (addrIdx >= 0) cursor.getString(addrIdx)?.trim()?.lowercase().orEmpty() else ""
                    if (addr.endsWith("@moviznow.com")) {
                        ids.add(cursor.getLong(idIdx))
                    }
                }
            }
        }
        return ids
    }
}
