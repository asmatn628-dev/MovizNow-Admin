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

    fun isMovizNowManagedContact(person: GoogleContactPerson?): Boolean {
        if (person == null) return false
        val hasGroupLabel = person.groupTitles.any { title ->
            val clean = title.trim()
            clean.equals(GROUP_CREATED_BY_MOVIZNOW, ignoreCase = true) ||
                clean.equals(GROUP_MODIFIED_BY_MOVIZNOW, ignoreCase = true)
        }
        if (hasGroupLabel) return true
        // Fallback for local Phone (OEM) contacts that may strip GroupMembership rows
        val hasOrgPrefix = person.organizationCompany?.trim()?.startsWith("MovizNow", ignoreCase = true) == true
        val hasSourceMarker = person.biography?.contains("Source:", ignoreCase = true) == true
        return hasOrgPrefix && hasSourceMarker
    }

    /**
     * When duplicate raw contacts share a phone number, always prefer the contact
     * already labeled "Created by MovizNow" or "Modified by MovizNow" over an unlabeled
     * personal contact so MovizNow updates target the right record.
     */
    fun pickBestMatchingContact(
        candidates: List<GoogleContactPerson>,
        rawPhone: String?
    ): GoogleContactPerson? {
        val matches = candidates.filter {
            com.moviznow.admin.data.firebase.ChunkCodec.isPhoneMatchInContact(rawPhone, it)
        }
        if (matches.isEmpty()) return null
        return matches.firstOrNull { isMovizNowManagedContact(it) } ?: matches.first()
    }

    private fun loadGroupTitleMap(context: Context): Map<Long, String> {
        val map = hashMapOf<Long, String>()
        runCatching {
            context.contentResolver.query(
                ContactsContract.Groups.CONTENT_URI,
                arrayOf(ContactsContract.Groups._ID, ContactsContract.Groups.TITLE),
                "${ContactsContract.Groups.DELETED}=0 AND (${ContactsContract.Groups.ACCOUNT_TYPE}=? OR ${ContactsContract.Groups.ACCOUNT_TYPE} IS NULL OR ${ContactsContract.Groups.ACCOUNT_TYPE}='')",
                arrayOf(GOOGLE_ACCOUNT_TYPE),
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
            val notesMap = hashMapOf<Long, String>()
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
                                if (val1.isNotBlank()) notesMap.putIfAbsent(rawId, val1)
                            }
                            ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE -> {
                                if (val7.isNotBlank()) citiesMap.putIfAbsent(rawId, val7)
                            }
                            ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE -> {
                                if (val1.isNotBlank()) orgCompanyMap.putIfAbsent(rawId, val1)
                                if (val4.isNotBlank()) orgTitleMap.putIfAbsent(rawId, val4)
                            }
                            ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE -> {
                                if (val1.isNotBlank() && (val3.equals(EVENT_LABEL_EXPIRY, ignoreCase = true) || expiryEventMap[rawId] == null)) {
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

            val result = rawOrder.map { rawId ->
                GoogleContactPerson(
                    resourceName = "raw:$rawId",
                    etag = "",
                    displayName = structuredNamesMap[rawId]?.ifBlank { rawNames[rawId].orEmpty() }
                        ?: rawNames[rawId].orEmpty(),
                    phoneNumbers = phonesMap[rawId].orEmpty().distinct(),
                    emailAddresses = emailsMap[rawId].orEmpty().distinct(),
                    biography = notesMap[rawId],
                    birthday = null,
                    photoUrl = null,
                    city = citiesMap[rawId],
                    organizationCompany = orgCompanyMap[rawId],
                    organizationTitle = orgTitleMap[rawId],
                    expiryEventDate = expiryEventMap[rawId],
                    groupTitles = groupsMap[rawId].orEmpty().distinct()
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

            val candidates = loadGoogleContactsByRawIds(context, matchedRawIds.toList(), rawNames)
            val matched = pickBestMatchingContact(candidates, cleanPhone)
            Result.success(matched)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun loadGoogleContactsByRawIds(
        context: Context,
        rawIds: List<Long>,
        rawNames: Map<Long, String>
    ): List<GoogleContactPerson> {
        if (rawIds.isEmpty()) return emptyList()
        val phonesMap = hashMapOf<Long, MutableList<String>>()
        val emailsMap = hashMapOf<Long, MutableList<String>>()
        val notesMap = hashMapOf<Long, String>()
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
                            if (val1.isNotBlank()) notesMap.putIfAbsent(rawId, val1)
                        }
                        ContactsContract.CommonDataKinds.StructuredPostal.CONTENT_ITEM_TYPE -> {
                            if (val7.isNotBlank()) citiesMap.putIfAbsent(rawId, val7)
                        }
                        ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE -> {
                            if (val1.isNotBlank()) orgCompanyMap.putIfAbsent(rawId, val1)
                            if (val4.isNotBlank()) orgTitleMap.putIfAbsent(rawId, val4)
                        }
                        ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE -> {
                            if (val1.isNotBlank() && (val3.equals(EVENT_LABEL_EXPIRY, ignoreCase = true) || expiryEventMap[rawId] == null)) {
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
                biography = notesMap[rawId],
                birthday = null,
                photoUrl = null,
                city = citiesMap[rawId],
                organizationCompany = orgCompanyMap[rawId],
                organizationTitle = orgTitleMap[rawId],
                expiryEventDate = expiryEventMap[rawId],
                groupTitles = groupsMap[rawId].orEmpty().distinct()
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
            val cleanExpiryEvent = expiryEventDate?.trim()?.takeIf {
                Regex("""^\d{4}-\d{2}-\d{2}$""").matches(it)
            }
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
                if (cleanExpiryEvent != null) {
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                            .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE)
                            .withValue(ContactsContract.CommonDataKinds.Event.START_DATE, cleanExpiryEvent)
                            .withValue(ContactsContract.CommonDataKinds.Event.TYPE, ContactsContract.CommonDataKinds.Event.TYPE_CUSTOM)
                            .withValue(ContactsContract.CommonDataKinds.Event.LABEL, EVENT_LABEL_EXPIRY)
                            .build()
                    )
                }
                if (note.isNotBlank()) {
                    ops.add(
                        ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                            .withValueBackReference(ContactsContract.Data.RAW_CONTACT_ID, 0)
                            .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE)
                            .withValue(ContactsContract.CommonDataKinds.Note.NOTE, note)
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
                // Update existing RawContact cleanly
                val ops = arrayListOf<ContentProviderOperation>()

                val existingNameId = findDataRowId(context, rawId, ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE)
                if (existingNameId != null) {
                    ops.add(
                        ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                            .withSelection("${ContactsContract.Data._ID}=?", arrayOf(existingNameId.toString()))
                            .withValue(ContactsContract.CommonDataKinds.StructuredName.DISPLAY_NAME, formattedName)
                            .withValue(ContactsContract.CommonDataKinds.StructuredName.GIVEN_NAME, formattedName)
                            .withValue(ContactsContract.CommonDataKinds.StructuredName.MIDDLE_NAME, null)
                            .withValue(ContactsContract.CommonDataKinds.StructuredName.FAMILY_NAME, null)
                            .withValue(ContactsContract.CommonDataKinds.StructuredName.PREFIX, null)
                            .withValue(ContactsContract.CommonDataKinds.StructuredName.SUFFIX, null)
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

                val existingPhoneId = findDataRowId(context, rawId, ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE)
                if (existingPhoneId != null && existing?.phoneNumbers?.none { it == phone } == true) {
                    ops.add(
                        ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                            .withSelection("${ContactsContract.Data._ID}=?", arrayOf(existingPhoneId.toString()))
                            .withValue(ContactsContract.CommonDataKinds.Phone.NUMBER, phone)
                            .build()
                    )
                } else if (existingPhoneId == null) {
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
                    // Clean up only literal placeholder "(city)" / "city" rows; leave real addresses intact.
                    findPlaceholderCityRowIds(context, rawId).forEach { rowId ->
                        ops.add(
                            ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                                .withSelection("${ContactsContract.Data._ID}=?", arrayOf(rowId.toString()))
                                .build()
                        )
                    }
                }

                if (cleanCompany != null || cleanRoleTitle != null) {
                    val existingOrgId = findDataRowId(context, rawId, ContactsContract.CommonDataKinds.Organization.CONTENT_ITEM_TYPE)
                    if (existingOrgId != null) {
                        val upd = ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                            .withSelection("${ContactsContract.Data._ID}=?", arrayOf(existingOrgId.toString()))
                        if (cleanCompany != null) upd.withValue(ContactsContract.CommonDataKinds.Organization.COMPANY, cleanCompany)
                        if (cleanRoleTitle != null) upd.withValue(ContactsContract.CommonDataKinds.Organization.TITLE, cleanRoleTitle)
                        ops.add(upd.build())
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

                if (cleanExpiryEvent != null) {
                    val existingExpiryEventId = findExpiryEventRowId(context, rawId)
                    if (existingExpiryEventId != null) {
                        ops.add(
                            ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                                .withSelection("${ContactsContract.Data._ID}=?", arrayOf(existingExpiryEventId.toString()))
                                .withValue(ContactsContract.CommonDataKinds.Event.START_DATE, cleanExpiryEvent)
                                .withValue(ContactsContract.CommonDataKinds.Event.TYPE, ContactsContract.CommonDataKinds.Event.TYPE_CUSTOM)
                                .withValue(ContactsContract.CommonDataKinds.Event.LABEL, EVENT_LABEL_EXPIRY)
                                .build()
                        )
                    } else {
                        ops.add(
                            ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                                .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                                .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Event.CONTENT_ITEM_TYPE)
                                .withValue(ContactsContract.CommonDataKinds.Event.START_DATE, cleanExpiryEvent)
                                .withValue(ContactsContract.CommonDataKinds.Event.TYPE, ContactsContract.CommonDataKinds.Event.TYPE_CUSTOM)
                                .withValue(ContactsContract.CommonDataKinds.Event.LABEL, EVENT_LABEL_EXPIRY)
                                .build()
                        )
                    }
                } else {
                    // Remove only our custom "Expiry" event when user becomes Lifetime / has no expiry.
                    findExpiryEventRowId(context, rawId)?.let { rowId ->
                        ops.add(
                            ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                                .withSelection("${ContactsContract.Data._ID}=?", arrayOf(rowId.toString()))
                                .build()
                        )
                    }
                }

                val existingNoteId = findDataRowId(context, rawId, ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE)
                if (note.isNotBlank()) {
                    if (existingNoteId != null) {
                        ops.add(
                            ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                                .withSelection("${ContactsContract.Data._ID}=?", arrayOf(existingNoteId.toString()))
                                .withValue(ContactsContract.CommonDataKinds.Note.NOTE, note)
                                .build()
                        )
                    } else {
                        ops.add(
                            ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                                .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                                .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Note.CONTENT_ITEM_TYPE)
                                .withValue(ContactsContract.CommonDataKinds.Note.NOTE, note)
                                .build()
                        )
                    }
                }

                if (cleanEmail != null) {
                    val existingEmailId = findDataRowId(context, rawId, ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE)
                    if (existingEmailId != null && existing?.emailAddresses?.none { it.equals(cleanEmail, ignoreCase = true) } == true) {
                        ops.add(
                            ContentProviderOperation.newUpdate(ContactsContract.Data.CONTENT_URI)
                                .withSelection("${ContactsContract.Data._ID}=?", arrayOf(existingEmailId.toString()))
                                .withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, cleanEmail)
                                .build()
                        )
                    } else if (existingEmailId == null) {
                        ops.add(
                            ContentProviderOperation.newInsert(ContactsContract.Data.CONTENT_URI)
                                .withValue(ContactsContract.Data.RAW_CONTACT_ID, rawId)
                                .withValue(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE)
                                .withValue(ContactsContract.CommonDataKinds.Email.ADDRESS, cleanEmail)
                                .withValue(ContactsContract.CommonDataKinds.Email.TYPE, ContactsContract.CommonDataKinds.Email.TYPE_OTHER)
                                .build()
                        )
                    }
                } else {
                    // Clean up only synthetic @moviznow.com placeholder emails; leave real emails intact.
                    findPlaceholderEmailRowIds(context, rawId).forEach { rowId ->
                        ops.add(
                            ContentProviderOperation.newDelete(ContactsContract.Data.CONTENT_URI)
                                .withSelection("${ContactsContract.Data._ID}=?", arrayOf(rowId.toString()))
                                .build()
                        )
                    }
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

    private fun findExpiryEventRowId(context: Context, rawContactId: Long): Long? {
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
                        return cursor.getLong(idIdx)
                    }
                }
            }
        }
        return null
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
