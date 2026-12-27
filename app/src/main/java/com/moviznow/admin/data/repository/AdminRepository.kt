package com.moviznow.admin.data.repository

import android.app.Activity
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import com.google.firebase.firestore.FieldPath
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.Source
import com.google.firebase.messaging.FirebaseMessaging
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.firebase.MovizNowFirebase
import com.moviznow.admin.data.local.LocalAdminCache
import com.moviznow.admin.data.model.AndroidDeviceInfo
import com.moviznow.admin.data.model.AndroidFcmChannelPrefs
import com.moviznow.admin.data.model.AppCollection
import com.moviznow.admin.data.model.AppNotification
import com.moviznow.admin.data.model.AppSettings
import com.moviznow.admin.data.model.BankAccount
import com.moviznow.admin.data.model.CartItem
import com.moviznow.admin.data.model.ChunkMetaEntry
import com.moviznow.admin.data.model.ClickHistoryEntry
import com.moviznow.admin.data.model.ContentItem
import com.moviznow.admin.data.model.DomainSettings
import com.moviznow.admin.data.model.EmailChannelPrefs
import com.moviznow.admin.data.model.EmailSettings
import com.moviznow.admin.data.model.FcmChannelPrefs
import com.moviznow.admin.data.model.FcmRegistryInfo
import com.moviznow.admin.data.model.Genre
import com.moviznow.admin.data.model.IncomeRecord
import com.moviznow.admin.data.model.Language
import com.moviznow.admin.data.model.LinkDef
import com.moviznow.admin.data.model.MovieRequestRecord
import com.moviznow.admin.data.model.NotificationPreferences
import com.moviznow.admin.data.model.NotificationTemplate
import com.moviznow.admin.data.model.OrderRecord
import com.moviznow.admin.data.model.Quality
import com.moviznow.admin.data.model.ReportedLinkRecord
import com.moviznow.admin.data.model.ServiceAccountTarget
import com.moviznow.admin.data.model.ServiceAccountsConfig
import com.moviznow.admin.data.model.UserProfile
import com.moviznow.admin.data.model.UserReview
import com.moviznow.admin.data.model.WebDeviceInfo
import com.moviznow.admin.data.model.WhatsAppLookupResult
import com.moviznow.admin.data.remote.ApiClient
import com.moviznow.admin.data.util.CatalogSyncEngine
import com.moviznow.admin.data.util.CatalogSyncPayloadBuilder
import com.moviznow.admin.data.util.FirestoreVerifyKey
import com.moviznow.admin.data.util.LocalCatalogSnapshots
import com.moviznow.admin.data.util.LocalRemoteDiffItem
import com.moviznow.admin.data.util.LocalSyncCategory
import com.moviznow.admin.data.util.RemoteTargetDigestEntry
import com.moviznow.admin.data.util.SavedRemoteSyncRecord
import com.moviznow.admin.data.util.SyncTargetType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

class AdminRepository {

    private val auth get() = MovizNowFirebase.auth
    private val db get() = MovizNowFirebase.db
    private val allowedAdminRoles = setOf("owner", "admin", "manager", "user_manager", "content_manager")

    private data class RawFcmSlotEntry(
        val docId: String = "",
        val rawW: String = "",
        val wTok: String = "",
        val rawA: String = "",
        val aTok: String = "",
        val legacyWebTokens: MutableList<Pair<String, String>> = mutableListOf()
    )

    private val cachedRawRegistrySlots = java.util.concurrent.ConcurrentHashMap<String, RawFcmSlotEntry>()
    private val resolvedAndroidOnlyRegistrySigs = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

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
        LocalAdminCache.adminFcmSyncedSig = ""
        LocalAdminCache.adminFcmSyncedAt = 0L
        auth.signOut()
    }

    suspend fun cleanupAdminFcmOnSignOut(previousUid: String?) = withContext(Dispatchers.IO) {
        LocalAdminCache.adminFcmSyncedSig = ""
        LocalAdminCache.adminFcmSyncedAt = 0L
        val cleanUid = previousUid?.trim()?.takeIf { it.isNotBlank() }
        val token = runCatching { FirebaseMessaging.getInstance().token.await()?.trim() }.getOrNull()
        if (!token.isNullOrBlank()) {
            runCatching { ApiClient.unsubscribeNotificationToken(token = token, userId = cleanUid) }
        }
    }

    suspend fun buildLocalFallbackAdminProfile(
        uid: String,
        email: String,
        fallbackName: String
    ): UserProfile? = withContext(Dispatchers.IO) {
        LocalAdminCache.loadAdminProfile()?.takeIf { it.uid == uid }?.let { cached ->
            val normalized = ChunkCodec.normalizeUser(cached)
            val emailLower = normalized.email.lowercase(Locale.US)
            if (allowedAdminRoles.contains(normalized.role) || MovizNowFirebase.ADMIN_EMAILS.contains(emailLower)) {
                return@withContext normalized
            }
        }
        val cachedDoc = LocalAdminCache.loadUsersRawCache()[uid]
        if (cachedDoc != null) {
            val parsed = ChunkCodec.normalizeUser(parseUserMap(uid, cachedDoc, emptySet()))
            val emailLower = parsed.email.lowercase(Locale.US)
            if (allowedAdminRoles.contains(parsed.role) || MovizNowFirebase.ADMIN_EMAILS.contains(emailLower)) {
                LocalAdminCache.saveAdminProfile(parsed)
                return@withContext parsed
            }
        }
        val emailLower = email.lowercase(Locale.US)
        if (MovizNowFirebase.isOwnerEmail(emailLower) || MovizNowFirebase.ADMIN_EMAILS.contains(emailLower)) {
            val resolved = ChunkCodec.normalizeUser(
                UserProfile(
                    uid = uid,
                    email = email,
                    displayName = fallbackName.ifBlank { email.substringBefore("@") },
                    role = if (MovizNowFirebase.isOwnerEmail(emailLower)) "owner" else "admin",
                    status = "active",
                    expiryDate = "Lifetime"
                )
            )
            LocalAdminCache.saveAdminProfile(resolved)
            return@withContext resolved
        }
        null
    }

    suspend fun fetchOrBuildAdminProfile(
        uid: String,
        email: String,
        fallbackName: String
    ): UserProfile? = withContext(Dispatchers.IO) {
        val emailLower = email.lowercase(Locale.US)
        val snap = try {
            db.collection("users").document(uid).get().await()
        } catch (_: Exception) {
            null
        }
        val cachedDoc = if (snap?.data == null) LocalAdminCache.loadUsersRawCache()[uid] else null
        val docUser = (snap?.data ?: cachedDoc)?.let { parseUserMap(uid, it, emptySet()) }
        val resolved = docUser ?: LocalAdminCache.loadAdminProfile()?.takeIf { it.uid == uid } ?: UserProfile(
            uid = uid,
            email = email,
            displayName = fallbackName.ifBlank { email.substringBefore("@") },
            role = when {
                MovizNowFirebase.isOwnerEmail(emailLower) -> "owner"
                MovizNowFirebase.ADMIN_EMAILS.contains(emailLower) -> "admin"
                else -> "user"
            },
            status = "active",
            expiryDate = "Lifetime"
        )
        val normalized = ChunkCodec.normalizeUser(resolved)
        if (allowedAdminRoles.contains(normalized.role) || MovizNowFirebase.ADMIN_EMAILS.contains(emailLower)) {
            LocalAdminCache.saveAdminProfile(normalized)
            normalized
        } else {
            null
        }
    }

    suspend fun fetchWhitelistedPhones(
        forceNetwork: Boolean = false,
        cacheOnly: Boolean = false
    ): Set<String> {
        return fetchWhitelistedPhoneEntries(forceNetwork = forceNetwork, cacheOnly = cacheOnly).mapNotNull { entry ->
            ChunkCodec.standardizePhone(entry).takeIf { it.isNotBlank() }
        }.toSet()
    }

    suspend fun fetchWhitelistedPhoneEntries(
        forceNetwork: Boolean = false,
        cacheOnly: Boolean = false
    ): List<String> = withContext(Dispatchers.IO) {
        if (!forceNetwork && (cacheOnly || LocalAdminCache.hasWhitelistCache())) {
            return@withContext LocalAdminCache.loadWhitelistPhones()
        }
        val source = if (forceNetwork) Source.SERVER else Source.DEFAULT
        val snap = runCatching {
            db.collection("settings").document("whitelisted_phones").get(source).await()
        }.getOrElse {
            db.collection("settings").document("whitelisted_phones").get().await()
        }
        val data = snap.data ?: run {
            LocalAdminCache.saveWhitelistPhones(emptyList())
            return@withContext emptyList()
        }
        val rawNumbers = listOfNotNull(
            data["numbers"] as? List<*>,
            data["phones"] as? List<*>,
            data["whitelist"] as? List<*>
        ).flatten()
        val result = rawNumbers.mapNotNull { entry ->
            when (entry) {
                is Map<*, *> -> {
                    val num = (entry["number"] ?: entry["phone"])?.toString().orEmpty()
                    val uid = entry["uid"]?.toString()
                    if (num.isBlank()) null else if (!uid.isNullOrBlank()) "$num:$uid" else num
                }
                else -> entry?.toString()?.takeIf { it.isNotBlank() }
            }
        }.distinct()
        LocalAdminCache.saveWhitelistPhones(result)
        result
    }

    suspend fun saveWhitelistedPhoneEntries(entries: List<String>) {
        val clean = entries.distinct()
        db.collection("settings").document("whitelisted_phones").set(
            mapOf(
                "numbers" to clean,
                "updatedAt" to ChunkCodec.getNowUtcIso(),
                "phoneToUid" to FieldValue.delete(),
                "userMetadata" to FieldValue.delete(),
                "phones" to FieldValue.delete(),
                "whitelist" to FieldValue.delete()
            ),
            SetOptions.merge()
        ).await()
        LocalAdminCache.saveWhitelistPhones(clean)
    }

    data class DeltaUsersResult(
        val users: List<UserProfile>,
        val fromCache: Boolean,
        val updatedCount: Int,
        val deletedCount: Int,
        val updatedUsers: List<UserProfile> = emptyList()
    )

    @Suppress("UNCHECKED_CAST")
    suspend fun deltaRefreshUsers(
        manual: Boolean = false,
        forceFull: Boolean = false,
        cacheOnly: Boolean = false
    ): DeltaUsersResult = withContext(Dispatchers.IO) {
        val whitelistedPhones = try {
            fetchWhitelistedPhones(
                forceNetwork = !cacheOnly && forceFull,
                cacheOnly = cacheOnly
            )
        } catch (_: Exception) {
            LocalAdminCache.loadWhitelistPhones()
                .mapNotNull { ChunkCodec.standardizePhone(it).takeIf { p -> p.isNotBlank() } }
                .toSet()
        }
        var fcmRegisteredUids = fetchFcmRegisteredUids(
            forceNetwork = !cacheOnly && (manual || forceFull),
            cacheOnly = cacheOnly
        )
        var fcmWebRegisteredUids = LocalAdminCache.loadFcmWebRegisteredUids()
        var fcmAndroidRegisteredUids = LocalAdminCache.loadFcmAndroidRegisteredUids()
        val cachedRaw = LocalAdminCache.loadUsersRawCache()
        val previousRaw = cachedRaw.mapValues { it.value.toMap() }
        val now = System.currentTimeMillis()
        if (cacheOnly || (!manual && !forceFull && cachedRaw.isNotEmpty())) {
            if (!cacheOnly && fcmWebRegisteredUids.isNotEmpty()) {
                runCatching { resolveAndroidOnlyRegistryTokensIfNeeded(cachedRaw) }
                fcmRegisteredUids = LocalAdminCache.loadFcmRegisteredUids()
                fcmWebRegisteredUids = LocalAdminCache.loadFcmWebRegisteredUids()
                fcmAndroidRegisteredUids = LocalAdminCache.loadFcmAndroidRegisteredUids()
            }
            val cachedUsers = cachedRaw.map { (uid, data) ->
                parseUserMap(uid, data, whitelistedPhones, fcmRegisteredUids, fcmWebRegisteredUids, fcmAndroidRegisteredUids)
            }
                .sortedWith(
                    compareByDescending<UserProfile> { ChunkCodec.isUserOnline(it.lastActive) }
                        .thenByDescending {
                            maxOf(
                                ChunkCodec.parseVersionTime(it.lastActive),
                                ChunkCodec.parseVersionTime(it.updatedAt)
                            ).takeIf { ms -> ms > 0L } ?: ChunkCodec.parseVersionTime(it.createdAt)
                        }
                        .thenByDescending { ChunkCodec.parseVersionTime(it.createdAt) }
                )
            return@withContext DeltaUsersResult(
                users = cachedUsers,
                fromCache = true,
                updatedCount = 0,
                deletedCount = 0,
                updatedUsers = emptyList()
            )
        }

        val serverSource = if (manual || forceFull) Source.SERVER else Source.DEFAULT
        val lastSyncUtc = LocalAdminCache.lastUsersSyncUtc.trim()
        val maxAllowedCursorMs = now + 5 * 60 * 1000L
        val lastSyncMs = if (lastSyncUtc.isNotBlank()) ChunkCodec.parseVersionTime(lastSyncUtc) else 0L
        val hasValidCursor = lastSyncUtc.isNotBlank() && lastSyncUtc.endsWith("Z") && lastSyncMs in 1L..maxAllowedCursorMs
        val pendingUserUpdates = LocalAdminCache.loadPendingUserUpdates()
        val needFullFetch = forceFull || cachedRaw.isEmpty() || !hasValidCursor

        var updatedCount = 0
        var deletedCount = 0
        val changedUids = linkedSetOf<String>()
        var maxUpdatedUtc = if (hasValidCursor) lastSyncUtc else ""

        fun considerUpdatedAt(rawVal: Any?) {
            val ms = ChunkCodec.parseVersionTime(rawVal)
            if (ms in 1L..maxAllowedCursorMs) {
                val utcStr = ChunkCodec.toUtcIso(ms)
                if (maxUpdatedUtc.isBlank() || utcStr > maxUpdatedUtc) {
                    maxUpdatedUtc = utcStr
                }
            }
        }

        if (needFullFetch) {
            val snap = runCatching {
                db.collection("users").get(serverSource).await()
            }.getOrElse {
                db.collection("users").get().await()
            }
            val freshMap = mutableMapOf<String, Map<String, Any?>>()
            maxUpdatedUtc = ""
            for (doc in snap.documents) {
                val d = doc.data ?: continue
                if (d["status"]?.toString()?.equals("deleted", ignoreCase = true) == true) {
                    continue
                }
                freshMap[doc.id] = d
                considerUpdatedAt(d["updatedAt"])
                val prevDoc = previousRaw[doc.id]
                if (prevDoc == null || prevDoc != d) {
                    changedUids.add(doc.id)
                }
            }
            deletedCount = previousRaw.keys.count { !freshMap.containsKey(it) }
            cachedRaw.clear()
            cachedRaw.putAll(freshMap)
            updatedCount = if (previousRaw.isEmpty() || forceFull) freshMap.size else changedUids.size
            if (maxUpdatedUtc.isBlank()) {
                maxUpdatedUtc = ChunkCodec.toUtcIso(now)
            }
        } else {
            val qSnap = runCatching {
                db.collection("users").whereGreaterThan("updatedAt", lastSyncUtc).get(serverSource).await()
            }.getOrElse {
                db.collection("users").whereGreaterThan("updatedAt", lastSyncUtc).get().await()
            }
            for (doc in qSnap.documents) {
                val d = doc.data ?: continue
                considerUpdatedAt(d["updatedAt"])
                if (d["status"]?.toString()?.equals("deleted", ignoreCase = true) == true) {
                    if (cachedRaw.remove(doc.id) != null) {
                        deletedCount++
                    }
                } else {
                    val prevDoc = previousRaw[doc.id]
                    cachedRaw[doc.id] = d
                    if (prevDoc == null || prevDoc != d) {
                        changedUids.add(doc.id)
                        updatedCount++
                    }
                }
            }
            pendingUserUpdates.forEach { (uid, fields) ->
                if (fields["__DELETE_USER__"] == true && cachedRaw.remove(uid) != null) {
                    deletedCount++
                }
            }
        }

        LocalAdminCache.saveUsersRawCache(cachedRaw)
        if (!cacheOnly) {
            runCatching { resolveAndroidOnlyRegistryTokensIfNeeded(cachedRaw) }
            runCatching { syncAdminReviewsMetaFromCachedUsers(nowUtc = ChunkCodec.toUtcIso(now)) }
        }
        if (maxUpdatedUtc.isNotBlank()) {
            val parsedMs = ChunkCodec.parseVersionTime(maxUpdatedUtc)
            val safeCursor = if (parsedMs > 0L) ChunkCodec.toUtcIso(minOf(parsedMs, maxAllowedCursorMs)) else maxUpdatedUtc
            if (safeCursor != lastSyncUtc) {
                LocalAdminCache.lastUsersSyncUtc = safeCursor
            }
        }
        LocalAdminCache.lastUsersRefreshAt = now

        val refreshedRegisteredUids = LocalAdminCache.loadFcmRegisteredUids()
        val refreshedWebUids = LocalAdminCache.loadFcmWebRegisteredUids()
        val refreshedAndroidUids = LocalAdminCache.loadFcmAndroidRegisteredUids()
        val usersList = cachedRaw.map { (uid, data) ->
            parseUserMap(uid, data, whitelistedPhones, refreshedRegisteredUids, refreshedWebUids, refreshedAndroidUids)
        }
            .sortedWith(
                compareByDescending<UserProfile> { ChunkCodec.isUserOnline(it.lastActive) }
                    .thenByDescending {
                        maxOf(
                            ChunkCodec.parseVersionTime(it.lastActive),
                            ChunkCodec.parseVersionTime(it.updatedAt)
                        ).takeIf { ms -> ms > 0L } ?: ChunkCodec.parseVersionTime(it.createdAt)
                    }
                    .thenByDescending { ChunkCodec.parseVersionTime(it.createdAt) }
            )
        val changedUsersList = usersList.filter { it.uid in changedUids }
        DeltaUsersResult(
            users = usersList,
            fromCache = false,
            updatedCount = updatedCount,
            deletedCount = deletedCount,
            updatedUsers = changedUsersList
        )
    }

    private fun isAndroidOnlyRawUser(data: Map<String, Any?>): Boolean {
        val deviceMap = data["device"] as? Map<*, *>
        val hasAndroidDeviceMap = (deviceMap?.get("android") as? Map<*, *>)?.let { a ->
            listOf("androidVersion", "deviceName", "model", "ram", "rom").any { k ->
                val v = a[k]?.toString()?.trim().orEmpty()
                v.isNotBlank() && !v.equals("null", true) && !v.equals("Unknown", true)
            }
        } == true
        val hasWebDeviceMap = (deviceMap?.get("web") as? Map<*, *>)?.let { w ->
            listOf("osVersion", "deviceName", "model", "osName", "ram", "rom").any { k ->
                val v = w[k]?.toString()?.trim().orEmpty()
                v.isNotBlank() && !v.equals("null", true) && !v.equals("Unknown", true)
            }
        } == true
        val isAndroid = (data["android"] == true) || hasAndroidDeviceMap ||
            deviceMap?.get("os")?.toString()?.trim()?.equals("android", ignoreCase = true) == true
        val isWeb = (data["web"] == true) || hasWebDeviceMap
        return isAndroid && !isWeb
    }

    private suspend fun resolveAndroidOnlyRegistryTokensIfNeeded(
        usersRaw: Map<String, Map<String, Any?>>
    ) {
        val androidOnlyUsers = usersRaw.filterValues { isAndroidOnlyRawUser(it) }
        if (androidOnlyUsers.isEmpty()) return

        val cachedWebSet = LocalAdminCache.loadFcmWebRegisteredUids()
        val hasSuspectInCache = androidOnlyUsers.keys.any { uid ->
            cachedWebSet.contains(uid) ||
                cachedRawRegistrySlots[uid]?.let { it.wTok.isNotBlank() || it.legacyWebTokens.isNotEmpty() } == true
        }
        if (!hasSuspectInCache) return

        val missingSlot = androidOnlyUsers.keys.any { uid ->
            cachedWebSet.contains(uid) && !cachedRawRegistrySlots.containsKey(uid)
        }
        if (cachedRawRegistrySlots.isEmpty() || missingSlot) {
            fetchFcmRegisteredUids(forceNetwork = true, cacheOnly = false)
        }

        val nowUtc = ChunkCodec.getNowUtcIso()
        val nowPktDate = ChunkCodec.getNowPktIso().take(10)
        val fixesByDoc = mutableMapOf<String, MutableMap<String, Any>>()
        val resolvedList = mutableListOf<Triple<String, String, Pair<String, String>>>()

        for ((uid, userData) in androidOnlyUsers) {
            val slot = cachedRawRegistrySlots[uid] ?: continue
            val hasUidWeb = slot.wTok.isNotBlank() && slot.docId.isNotBlank()
            val hasLegacyWeb = slot.legacyWebTokens.isNotEmpty()
            if (!hasUidWeb && !hasLegacyWeb) continue

            val sig = "$uid|${slot.wTok}|${slot.aTok}|${slot.legacyWebTokens.joinToString(",") { it.second }}"
            if (resolvedAndroidOnlyRegistrySigs.contains(sig)) continue

            var resolvedRawA = slot.rawA
            var resolvedATok = slot.aTok
            var mutated = false

            if (hasUidWeb) {
                val docPatch = fixesByDoc.getOrPut(slot.docId) { mutableMapOf() }
                @Suppress("UNCHECKED_CAST")
                val uidPatch = (docPatch[uid] as? MutableMap<String, Any>) ?: mutableMapOf()
                uidPatch["w"] = FieldValue.delete()
                if (resolvedATok.isBlank() && slot.rawW.isNotBlank()) {
                    uidPatch["a"] = slot.rawW
                    resolvedRawA = slot.rawW
                    resolvedATok = slot.wTok
                }
                docPatch[uid] = uidPatch
                mutated = true
            }

            for ((legDocId, legTokKey) in slot.legacyWebTokens) {
                val legDocPatch = fixesByDoc.getOrPut(legDocId) { mutableMapOf() }
                legDocPatch[legTokKey] = FieldValue.delete()
                if (resolvedATok.isBlank() && legTokKey.isNotBlank()) {
                    val formattedA = "$nowPktDate, $legTokKey"
                    val targetDocId = slot.docId.ifBlank { legDocId }
                    val targetDocPatch = fixesByDoc.getOrPut(targetDocId) { mutableMapOf() }
                    @Suppress("UNCHECKED_CAST")
                    val uidPatch = (targetDocPatch[uid] as? MutableMap<String, Any>) ?: mutableMapOf()
                    uidPatch["a"] = formattedA
                    if (slot.docId.isBlank()) {
                        val userEmail = userData["email"]?.toString()?.trim()?.lowercase().orEmpty().ifBlank { "n" }
                        uidPatch["e"] = userEmail
                    }
                    targetDocPatch[uid] = uidPatch
                    resolvedRawA = formattedA
                    resolvedATok = legTokKey
                }
                mutated = true
            }

            if (mutated) {
                resolvedList.add(Triple(uid, sig, resolvedRawA to resolvedATok))
            }
        }

        if (fixesByDoc.isEmpty() || resolvedList.isEmpty()) return

        for ((docId, docPatch) in fixesByDoc) {
            runCatching {
                db.collection("fcm_tokens").document(docId).set(
                    mapOf("tokens" to docPatch, "updatedAt" to nowUtc),
                    SetOptions.merge()
                ).await()
            }
        }

        val webSet = LocalAdminCache.loadFcmWebRegisteredUids().toMutableSet()
        val androidSet = LocalAdminCache.loadFcmAndroidRegisteredUids().toMutableSet()
        for ((uid, sig, resolvedA) in resolvedList) {
            resolvedAndroidOnlyRegistrySigs.add(sig)
            webSet.remove(uid)
            androidSet.add(uid)
            val prev = cachedRawRegistrySlots[uid]
            if (prev != null) {
                cachedRawRegistrySlots[uid] = prev.copy(
                    rawW = "",
                    wTok = "",
                    rawA = resolvedA.first,
                    aTok = resolvedA.second,
                    legacyWebTokens = mutableListOf()
                )
            }
        }
        LocalAdminCache.saveFcmWebRegisteredUids(webSet)
        LocalAdminCache.saveFcmAndroidRegisteredUids(androidSet)
        LocalAdminCache.saveFcmRegisteredUids((webSet + androidSet).toSet())
    }

    suspend fun fetchFcmRegisteredUids(
        forceNetwork: Boolean = false,
        cacheOnly: Boolean = false
    ): Set<String> = withContext(Dispatchers.IO) {
        val cached = LocalAdminCache.loadFcmRegisteredUids()
        val cachedWeb = LocalAdminCache.loadFcmWebRegisteredUids()
        val cachedAndroid = LocalAdminCache.loadFcmAndroidRegisteredUids()
        val lastFetchAt = LocalAdminCache.lastFcmRegistryFetchAt
        val ageMs = System.currentTimeMillis() - lastFetchAt
        val hasPlatformSets = cachedWeb.isNotEmpty() || cachedAndroid.isNotEmpty() || cached.isEmpty()
        if (!forceNetwork && (cacheOnly || (lastFetchAt > 0L && hasPlatformSets && ageMs < 5L * 60L * 1000L))) {
            return@withContext cached
        }
        if (cacheOnly) return@withContext cached
        val uids = mutableSetOf<String>()
        val webUids = mutableSetOf<String>()
        val androidUids = mutableSetOf<String>()
        val nextRawSlots = mutableMapOf<String, RawFcmSlotEntry>()
        var fetchedAnyDoc = false
        try {
            var overflowIdx = 1
            while (overflowIdx <= 10) {
                val docId = if (overflowIdx == 1) "registry" else "registry_$overflowIdx"
                val snap = runCatching { db.collection("fcm_tokens").document(docId).get().await() }.getOrNull()
                    ?: break
                if (!snap.exists()) break
                fetchedAnyDoc = true
                val tokensMap = (snap.get("tokens") as? Map<*, *>) ?: emptyMap<Any, Any>()
                for ((k, v) in tokensMap) {
                    val mapKey = k?.toString().orEmpty()
                    val entry = v as? Map<*, *> ?: continue
                    val rawWStr = entry["w"]?.toString()?.trim().orEmpty()
                    val rawAStr = entry["a"]?.toString()?.trim().orEmpty()
                    val wTok = extractFcmTokenFromDatedSlot(entry["w"])
                    val aTok = extractFcmTokenFromDatedSlot(entry["a"])
                    val adTok = extractFcmTokenFromDatedSlot(entry["ad"])
                    val hasAnySlot = wTok.isNotBlank() || aTok.isNotBlank() || adTok.isNotBlank()
                    val isGuest = mapKey.startsWith("guest_") || mapKey == "guest" || mapKey == "anonymous"
                    val legacyEntryUid = entry["u"]?.toString()?.trim().orEmpty()
                        .takeIf { it.isNotBlank() && it != "guest" && it != "anonymous" }.orEmpty()

                    if (hasAnySlot) {
                        val resolvedUid = if (!isGuest && mapKey.isNotBlank()) mapKey else legacyEntryUid
                        if (resolvedUid.isNotBlank()) {
                            if (wTok.isNotBlank()) {
                                webUids.add(resolvedUid)
                                uids.add(resolvedUid)
                            }
                            if (aTok.isNotBlank()) {
                                androidUids.add(resolvedUid)
                                uids.add(resolvedUid)
                            }
                            if (!isGuest && mapKey == resolvedUid) {
                                val existing = nextRawSlots[resolvedUid]
                                nextRawSlots[resolvedUid] = RawFcmSlotEntry(
                                    docId = docId,
                                    rawW = rawWStr,
                                    wTok = wTok,
                                    rawA = rawAStr,
                                    aTok = aTok,
                                    legacyWebTokens = existing?.legacyWebTokens ?: mutableListOf()
                                )
                            }
                        }
                    } else if (
                        !isGuest &&
                        legacyEntryUid.isNotBlank() &&
                        legacyEntryUid != mapKey &&
                        (entry.containsKey("d") || entry.containsKey("p") || entry.containsKey("platform") || entry.containsKey("did") || mapKey.length > 32)
                    ) {
                        val p = (entry["p"] ?: entry["platform"])?.toString()?.trim()?.lowercase().orEmpty()
                        val did = entry["did"]?.toString()?.trim()?.lowercase().orEmpty()
                        val devInfo = entry["deviceInfo"]?.toString()?.trim()?.lowercase().orEmpty()
                        when {
                            p == "android_admin" || did == "android_admin" || devInfo == "android admin" -> Unit
                            p == "android_user" || p == "android" || p.contains("android") || did.startsWith("android") -> {
                                androidUids.add(legacyEntryUid)
                                uids.add(legacyEntryUid)
                            }
                            else -> {
                                webUids.add(legacyEntryUid)
                                uids.add(legacyEntryUid)
                                val existing = nextRawSlots.getOrPut(legacyEntryUid) { RawFcmSlotEntry() }
                                existing.legacyWebTokens.add(docId to mapKey)
                            }
                        }
                    }
                }
                val regCount = (snap.get("count") as? Number)?.toInt() ?: tokensMap.size
                val hasOverflow = (snap.getBoolean("hasOverflowChunks") == true) || regCount >= 1450
                if (!hasOverflow) break
                overflowIdx++
            }
            if (fetchedAnyDoc) {
                cachedRawRegistrySlots.clear()
                cachedRawRegistrySlots.putAll(nextRawSlots)
                LocalAdminCache.saveFcmRegisteredUids(uids)
                LocalAdminCache.saveFcmWebRegisteredUids(webUids)
                LocalAdminCache.saveFcmAndroidRegisteredUids(androidUids)
                return@withContext uids
            }
        } catch (_: Exception) {
        }
        cached
    }

    suspend fun fetchAllUsers(): List<UserProfile> {
        return deltaRefreshUsers(manual = true, forceFull = true).users
    }

    fun loadCachedUserProfiles(): List<UserProfile> = loadCachedUsers()

    private fun loadCachedUsers(): List<UserProfile> {
        val fcmUids = LocalAdminCache.loadFcmRegisteredUids()
        val fcmWebUids = LocalAdminCache.loadFcmWebRegisteredUids()
        val fcmAndroidUids = LocalAdminCache.loadFcmAndroidRegisteredUids()
        return LocalAdminCache.loadUsersRawCache().map { (uid, raw) ->
            parseUserMap(uid, raw, emptySet(), fcmUids, fcmWebUids, fcmAndroidUids)
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun parseUserMap(
        uid: String,
        data: Map<String, Any?>,
        whitelistedPhones: Set<String>,
        fcmRegisteredUids: Set<String> = emptySet(),
        fcmWebRegisteredUids: Set<String> = emptySet(),
        fcmAndroidRegisteredUids: Set<String> = emptySet()
    ): UserProfile {
        val rawPhone = (data["phone"] ?: data["phoneNumber"] ?: data["whatsapp"] ?: data["whatsappNumber"])?.toString()
        val stdPhone = ChunkCodec.standardizePhone(rawPhone)
        val deviceMap = data["device"] as? Map<*, *>
        val email = data["email"]?.toString().orEmpty()

        val ordersList = (data["orders"] as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            val rawAmt = m["amnt"] ?: m["amt"] ?: m["amount"]
            val orderStatus = (m["st"] ?: m["status"])?.toString()?.trim()?.lowercase() ?: "pending"
            val createdAt = (m["cr"] ?: m["cat"] ?: m["createdAt"])?.toString().orEmpty()
            val odRaw = m["od"]

            var resolvedType = m["type"]?.toString()?.ifBlank { "membership" } ?: "membership"
            var resolvedMonths = ((m["m"] ?: m["months"]) as? Number)?.toInt() ?: 1
            var resolvedPlanName = (m["plan"] ?: m["planName"])?.toString()
            var resolvedPlanRole = (m["role"] ?: m["planRole"])?.toString()
            var resolvedItems: List<CartItem> = (m["items"] as? List<*>)?.mapNotNull { itm ->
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

            when (odRaw) {
                is String -> {
                    val code = odRaw.trim()
                    if (code.isNotEmpty()) {
                        resolvedType = "membership"
                        val lower = code.lowercase(Locale.US)
                        val rolePrefix = when {
                            lower.startsWith("vip") -> "vip"
                            lower.startsWith("basic") -> "basic"
                            else -> null
                        }
                        if (rolePrefix != null) {
                            resolvedPlanRole = rolePrefix
                            val suffix = lower.removePrefix(rolePrefix)
                            if (suffix == "l" || suffix == "lifetime") {
                                resolvedMonths = 120
                                resolvedPlanName = "${if (rolePrefix == "vip") "VIP" else "Basic"} Lifetime"
                            } else {
                                val parsedM = suffix.toIntOrNull()
                                if (parsedM != null && parsedM > 0) {
                                    resolvedMonths = parsedM
                                    resolvedPlanName = "${if (rolePrefix == "vip") "VIP" else "Basic"} $parsedM Month${if (parsedM == 1) "" else "s"}"
                                } else if (resolvedPlanName.isNullOrBlank()) {
                                    resolvedPlanName = code
                                }
                            }
                        } else if (resolvedPlanName.isNullOrBlank()) {
                            resolvedPlanName = code
                        }
                    }
                }
                is List<*> -> {
                    resolvedType = "content"
                    resolvedItems = odRaw.mapNotNull { token ->
                        val s = token?.toString()?.trim().orEmpty()
                        if (s.isBlank()) null
                        else {
                            val parts = s.split(":", limit = 2)
                            CartItem(
                                contentId = parts[0],
                                title = "",
                                type = "movie",
                                seasonId = parts.getOrNull(1)?.takeIf { it.isNotBlank() },
                                price = 0.0
                            )
                        }
                    }
                }
            }

            val bnkidRaw = m["bnkid"]?.toString()?.trim()
            val (parsedBank, parsedTrx) = if (!bnkidRaw.isNullOrBlank()) {
                val colonIdx = bnkidRaw.indexOf(':')
                if (colonIdx >= 0) {
                    val b = bnkidRaw.substring(0, colonIdx).trim().ifBlank { null }
                    val t = bnkidRaw.substring(colonIdx + 1).trim().ifBlank { null }
                    b to t
                } else {
                    bnkidRaw.ifBlank { null } to null
                }
            } else {
                val b = (m["bank"] ?: m["senderBank"])?.toString()?.trim()?.ifBlank { null }
                val t = (m["trx"] ?: m["trxId"])?.toString()?.trim()?.ifBlank { null }
                b to t
            }

            val rawScreenshot = (m["ps"] ?: m["paymentScreenshotUrl"])?.toString()?.trim()?.takeIf { it.isNotBlank() }
            val scrnshtFlag = if (orderStatus == "pending" &&
                (m["scrnsht"]?.toString()?.equals("yes", ignoreCase = true) == true || rawScreenshot != null)
            ) "yes" else "no"

            OrderRecord(
                id = m["id"]?.toString().orEmpty(),
                userId = uid,
                userName = data["displayName"]?.toString().orEmpty(),
                userEmail = email,
                userRole = data["role"]?.toString() ?: "user",
                type = resolvedType,
                amount = (rawAmt as? Number)?.toDouble() ?: rawAmt?.toString()?.toDoubleOrNull() ?: 0.0,
                status = orderStatus,
                createdAt = createdAt,
                months = resolvedMonths,
                planName = resolvedPlanName,
                planRole = resolvedPlanRole,
                items = resolvedItems,
                trxId = parsedTrx,
                senderBank = parsedBank,
                scrnsht = scrnshtFlag,
                paymentScreenshotUrl = if (orderStatus == "pending") rawScreenshot else null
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

        val userDisplayName = data["displayName"]?.toString() ?: "User"
        val reportedList = (data["reported_links"] as? List<*>)?.mapNotNull { item ->
            ChunkCodec.parseReportedLinkEntry(
                raw = item,
                userId = uid,
                userName = userDisplayName,
                fallbackPlatform = "w"
            )
        } ?: emptyList()

        val clickList = (data["clickHistory"] as? List<*>)?.mapNotNull { item ->
            parseClickEntry(item, defaultPlatform = "android")
        } ?: emptyList()

        val webPrimaryRaw = (data["web_clickHistory"] as? List<*>)?.takeIf { it.isNotEmpty() }
            ?: (data["web_link_clicked"] as? List<*>)
            ?: emptyList<Any?>()
        val webClickList = webPrimaryRaw.mapNotNull { item ->
            parseClickEntry(item, defaultPlatform = "web")
        }

        val npCompact = data["np"] as? Map<*, *>
        val npLegacy = data["notificationPreferences"] as? Map<*, *>
        val npFcm = (npCompact?.get("f") ?: npLegacy?.get("fcm")) as? Map<*, *>
        val npEmail = (npCompact?.get("em") ?: npLegacy?.get("email")) as? Map<*, *>
        val npAcRaw = (npCompact?.get("ac") ?: npLegacy?.get("androidChannels")) as? Map<*, *>
        val npAc = npAcRaw?.entries?.mapNotNull { (k, v) ->
            val key = k?.toString()?.takeIf { it.isNotBlank() }
            if (key != null && v is Boolean) key to v else null
        }?.toMap() ?: emptyMap()

        val fcmEnabledFlag = (npFcm?.get("e") ?: npFcm?.get("enabled")) != false &&
            data["isFcmDisabled"] != true &&
            data["notification"]?.toString() != "no"
        val emailEnabledFlag = (npEmail?.get("e") ?: npEmail?.get("enabled")) != false &&
            data["emailNotificationsDisabled"] != true &&
            data["emailNotificationsEnabled"] != false &&
            data["isEmailUnsubscribed"] != true &&
            data["unsubscribed"] != true

        val androidFcmPrefs = AndroidFcmChannelPrefs.fromMap(npAcRaw)
        val notifPrefs = NotificationPreferences(
            fcm = FcmChannelPrefs(
                enabled = fcmEnabledFlag,
                newContent = (npFcm?.get("nc") ?: npFcm?.get("newContent")) != false,
                membership = (npFcm?.get("ma") ?: npFcm?.get("membershipAlerts") ?: npFcm?.get("membershipExpiry") ?: npFcm?.get("membership")) != false,
                orders = (npFcm?.get("o") ?: npFcm?.get("orders")) != false
            ),
            androidFcm = androidFcmPrefs,
            email = EmailChannelPrefs(
                enabled = emailEnabledFlag,
                loginAlerts = (npEmail?.get("la") ?: npEmail?.get("loginAlerts")) != false,
                newContent = (npEmail?.get("nc") ?: npEmail?.get("newContent")) != false,
                membership = (npEmail?.get("ma") ?: npEmail?.get("membershipAlerts") ?: npEmail?.get("membershipExpiry") ?: npEmail?.get("membership")) != false,
                orders = (npEmail?.get("o") ?: npEmail?.get("orders")) != false
            ),
            androidChannels = if (npAc.isNotEmpty()) npAc else androidFcmPrefs.toCompactMap()
        )

        val exNMap = data["exN"] as? Map<*, *>
        val expiryNoticeSentFlag = exNMap != null || data["expiryNoticeSent"] == true
        val expiryNoticeDateVal = (exNMap?.get("d") ?: data["expiryNoticeSentDate"])?.toString()
        val expiryNoticeForVal = (exNMap?.get("for") ?: data["lastExpiryNoticeFor"])?.toString()
        val expiryNoticeAtVal = (exNMap?.get("d") ?: data["lastExpiryNoticeSentAt"])?.toString()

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
            dob = data["dob"]?.toString()?.takeIf { it.isNotBlank() }
                ?: data["dateOfBirth"]?.toString()?.takeIf { it.isNotBlank() },
            gender = data["gender"]?.toString(),
            expiryDate = data["expiryDate"]?.toString(),
            previousStatus = data["previousStatus"]?.toString(),
            preferredLanguage = data["preferredLanguage"]?.toString(),
            assignedContent = (data["assignedContent"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList(),
            watchLater = (data["watchLater"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList(),
            favorites = (data["favorites"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList(),
            clickHistory = clickList,
            webClickHistory = webClickList,
            createdAt = ChunkCodec.normalizeTimestampString(data["createdAt"]).orEmpty(),
            updatedAt = ChunkCodec.normalizeTimestampString(data["updatedAt"]),
            lastActive = ChunkCodec.normalizeTimestampString(data["lastActive"]),
            sessionsCount = (data["sessionsCount"] as? Number)?.toInt() ?: 0,
            timeSpent = (data["timeSpent"] as? Number)?.toLong() ?: 0L,
            androidTimeSpent = (data["android_timeSpent"] as? Number)?.toLong()
                ?: (data["androidTimeSpent"] as? Number)?.toLong()
                ?: 0L,
            fcmToken = data["fcmToken"]?.toString(),
            notification = if (fcmEnabledFlag) "yes" else "no",
            emailNotificationsEnabled = emailEnabledFlag,
            emailNotificationsDisabled = !emailEnabledFlag,
            isEmailUnsubscribed = !emailEnabledFlag,
            isFcmDisabled = !fcmEnabledFlag,
            expiryNoticeSent = expiryNoticeSentFlag,
            expiryNoticeSentDate = expiryNoticeDateVal,
            lastExpiryNoticeFor = expiryNoticeForVal,
            lastExpiryNoticeSentAt = expiryNoticeAtVal,
            web = data["web"] == true,
            android = data["android"] == true,
            conshare = data["conshare"] == true,
            isUserManager = data["isUserManager"] == true,
            managedBy = data["managedBy"]?.toString(),
            deviceOs = deviceMap?.get("os")?.toString()?.takeIf { it.isNotBlank() },
            deviceModel = deviceMap?.get("model")?.toString()?.takeIf { it.isNotBlank() },
            deviceType = deviceMap?.get("type")?.toString()?.takeIf { it.isNotBlank() },
            webDevice = (deviceMap?.get("web") as? Map<*, *>)?.let { w ->
                val info = WebDeviceInfo(
                    osVersion = w["osVersion"]?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: "Unknown",
                    deviceName = w["deviceName"]?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: "Unknown",
                    model = w["model"]?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: "Unknown",
                    osName = w["osName"]?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: "Unknown",
                    osType = w["osType"]?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: "desktop",
                    ram = w["ram"]?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: "Unknown",
                    rom = w["rom"]?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: "Unknown"
                )
                val hasAny = info.osVersion != "Unknown" || info.deviceName != "Unknown" ||
                    info.model != "Unknown" || info.osName != "Unknown" ||
                    info.ram != "Unknown" || info.rom != "Unknown"
                if (hasAny) info else null
            },
            androidDevice = (deviceMap?.get("android") as? Map<*, *>)?.let { a ->
                val info = AndroidDeviceInfo(
                    androidVersion = a["androidVersion"]?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: "Unknown",
                    deviceName = a["deviceName"]?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: "Unknown",
                    model = a["model"]?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: "Unknown",
                    osName = a["osName"]?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: "Android",
                    ram = a["ram"]?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: "Unknown",
                    rom = a["rom"]?.toString()?.takeIf { it.isNotBlank() && it != "null" } ?: "Unknown"
                )
                val hasAny = info.androidVersion != "Unknown" || info.deviceName != "Unknown" ||
                    info.model != "Unknown" || info.ram != "Unknown" || info.rom != "Unknown"
                if (hasAny) info else null
            },
            orders = ordersList,
            playSub = ChunkCodec.normalizePlaySubMap(data["playSub"]),
            movieRequests = reqList,
            reportedLinks = reportedList,
            isWhitelisted = stdPhone.isNotBlank() && whitelistedPhones.contains(stdPhone),
            hasPassword = data["hasPassword"] == true,
            requirePasswordReset = data["requirePasswordReset"] == true,
            isGoogleUser = isGoogle,
            trialActivated = data["trialActivated"] == true,
            referralCode = data["referralCode"]?.toString(),
            referredBy = data["referredBy"]?.toString(),
            permissions = (data["permissions"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList(),
            notificationPreferences = notifPrefs,
            hasRegistryFcm = fcmWebRegisteredUids.contains(uid) || fcmAndroidRegisteredUids.contains(uid),
            hasWebRegistryFcm = fcmWebRegisteredUids.contains(uid),
            hasAndroidRegistryFcm = fcmAndroidRegisteredUids.contains(uid),
            rawFields = data
        )
        return ChunkCodec.normalizeUser(rawUser)
    }

    private fun parseClickEntry(raw: Any?, defaultPlatform: String = ""): ClickHistoryEntry? {
        if (raw == null) return null

        var id = "unknown"
        var label = ""
        var explicitTitle = ""
        var explicitClicks: Int? = null
        val links = linkedMapOf<String, Int>()
        var hasExplicitLinksField = false
        var lastClickedAt: String? = null
        var rawPlatform = ""

        when (raw) {
            is String -> {
                val compact = ChunkCodec.parseCompactClickString(raw)
                if (compact != null) {
                    id = compact.first
                    explicitClicks = compact.second
                    links.putAll(compact.third)
                    explicitTitle = id
                    hasExplicitLinksField = true
                } else {
                    label = raw.trim()
                }
            }
            is Map<*, *> -> {
                val compactStr = (raw["Id"] ?: raw["ID"])?.toString()?.trim().orEmpty()
                val compact = if (compactStr.isNotBlank()) ChunkCodec.parseCompactClickString(compactStr) else null
                if (compact != null) {
                    id = compact.first
                    explicitClicks = compact.second
                    links.putAll(compact.third)
                    explicitTitle = (raw["t"] ?: raw["title"])?.toString()?.trim().orEmpty().ifBlank { id }
                    hasExplicitLinksField = true
                } else {
                    id = raw["id"]?.toString()?.trim()?.ifBlank { "unknown" } ?: "unknown"
                    label = raw["label"]?.toString()?.trim().orEmpty()
                    explicitTitle = (raw["t"] ?: raw["title"])?.toString()?.trim().orEmpty()
                    val rawClicks = ((raw["c"] ?: raw["clicks"]) as? Number)?.toInt()
                    if (rawClicks != null && rawClicks > 0) {
                        explicitClicks = rawClicks
                    }
                    hasExplicitLinksField = raw.containsKey("l") || raw.containsKey("links")
                    val rawLinks = (raw["l"] ?: raw["links"]) as? Map<*, *>
                    rawLinks?.forEach { (k, v) ->
                        val name = k?.toString()?.trim().orEmpty()
                        val cnt = (v as? Number)?.toInt() ?: 0
                        if (name.isNotBlank() && cnt > 0) {
                            links[name] = cnt
                        }
                    }
                }
                lastClickedAt = (raw["ts"] ?: raw["lastClickedAt"])?.toString()?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                rawPlatform = raw["platform"]?.toString()?.trim()?.takeIf { it != "null" }.orEmpty()
            }
            else -> return null
        }

        var title = explicitTitle
        var clicks = explicitClicks ?: 0

        if (label.isNotBlank()) {
            val remainderParts: List<String> = if (
                explicitTitle.isNotBlank() &&
                label.startsWith("$explicitTitle - ", ignoreCase = true)
            ) {
                val remainder = label.substring(explicitTitle.length + 3).trim()
                if (remainder.isNotBlank()) remainder.split(" - ") else emptyList()
            } else {
                val parts = label.split(" - ")
                if (title.isBlank()) {
                    title = parts.firstOrNull()?.trim().orEmpty()
                }
                if (parts.size > 1) parts.drop(1) else emptyList()
            }

            val tail = remainderParts.lastOrNull()?.trim().orEmpty()
            val timeMatch = Regex("^(\\d+)\\s+times?$", RegexOption.IGNORE_CASE).find(tail)
            if (clicks == 0) {
                clicks = timeMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceAtLeast(1) ?: 1
            }

            if (!hasExplicitLinksField && links.isEmpty() && remainderParts.isNotEmpty()) {
                val linkSegments = if (timeMatch != null) remainderParts.dropLast(1) else remainderParts
                val joinedLinks = linkSegments.joinToString(" - ").trim()
                if (joinedLinks.isNotBlank() && !Regex("^\\d+\\s+times?$", RegexOption.IGNORE_CASE).matches(joinedLinks)) {
                    joinedLinks.split(",").forEach { rawName ->
                        val trimmed = rawName.trim()
                        if (trimmed.isBlank()) return@forEach
                        val countMatch = Regex("^(.*?)\\s*\\((\\d+)\\)$").find(trimmed)
                        if (countMatch != null) {
                            val name = countMatch.groupValues[1].trim()
                            val cnt = countMatch.groupValues[2].toIntOrNull()?.coerceAtLeast(1) ?: 1
                            if (name.isNotBlank()) {
                                links[name] = (links[name] ?: 0) + cnt
                            }
                        } else {
                            links[trimmed] = (links[trimmed] ?: 0) + 1
                        }
                    }
                }
            }
        }

        if (title.isBlank() && id != "unknown") {
            title = id
        }
        if (title.isBlank()) return null
        if (clicks <= 0) clicks = 1
        val resolvedPlatform = rawPlatform.lowercase(Locale.ROOT).ifBlank { defaultPlatform.lowercase(Locale.ROOT) }

        return ClickHistoryEntry(
            id = id,
            label = label.ifBlank { "$title - $clicks time${if (clicks != 1) "s" else ""}" },
            title = title,
            clicks = clicks,
            links = links,
            lastClickedAt = lastClickedAt,
            platform = resolvedPlatform
        )
    }

    private fun mergeUserIntoRawCache(
        uid: String,
        fields: Map<String, Any?>,
        deletions: Set<String> = emptySet(),
        replaceWhole: Boolean = false
    ) {
        val cached = LocalAdminCache.loadUsersRawCache()
        val entry = if (replaceWhole) mutableMapOf<String, Any?>() else (cached[uid]?.toMutableMap() ?: mutableMapOf())
        deletions.forEach { entry.remove(it) }
        fields.forEach { (k, v) ->
            if (v is FieldValue || v == "__DELETE_FIELD__") {
                entry.remove(k)
            } else {
                entry[k] = v
            }
        }
        cached[uid] = entry
        LocalAdminCache.saveUsersRawCache(cached)
    }

    private fun buildPhoneVariants(rawPhone: String): List<String> {
        val std = ChunkCodec.standardizePhone(rawPhone)
        val raw = rawPhone.trim()
        val variants = linkedSetOf<String>()
        if (std.isNotBlank()) variants.add(std)
        if (raw.isNotBlank()) variants.add(raw)
        val digits = (std.ifBlank { raw }).filter { it.isDigit() }
        if (digits.isNotBlank()) {
            variants.add(digits)
            variants.add("+$digits")
        }
        if (digits.startsWith("923") && digits.length == 12) {
            val local10 = digits.substring(2)
            variants.add("+92$local10")
            variants.add("92$local10")
            variants.add("0$local10")
            variants.add(local10)
            variants.add("0092$local10")
        } else if (digits.startsWith("03") && digits.length == 11) {
            val local10 = digits.substring(1)
            variants.add("+92$local10")
            variants.add("92$local10")
            variants.add("0$local10")
            variants.add(local10)
        } else if (digits.startsWith("3") && digits.length == 10) {
            variants.add("+92$digits")
            variants.add("92$digits")
            variants.add("0$digits")
            variants.add(digits)
        }
        return variants.filter { it.isNotBlank() }.take(10)
    }

    private suspend fun assertPhoneAvailableForUser(
        stdPhone: String,
        excludeUid: String?,
        ignoreConflictUids: Set<String> = emptySet()
    ) {
        if (stdPhone.isBlank()) return
        val cached = LocalAdminCache.loadUsersRawCache()
        val cacheConflict = cached.entries.firstOrNull { (otherUid, entry) ->
            if (otherUid == excludeUid || otherUid in ignoreConflictUids) return@firstOrNull false
            val st = entry["status"]?.toString()?.trim()?.lowercase(Locale.US)
            if (st == "deleted") return@firstOrNull false
            ChunkCodec.standardizePhone(entry["phone"]?.toString()) == stdPhone
        }
        if (cacheConflict != null) {
            throw IllegalStateException("WhatsApp number $stdPhone is already registered to another account.")
        }

        val idToken = runCatching { auth.currentUser?.getIdToken(false)?.await()?.token }.getOrNull()
        val body = JSONObject().apply {
            put("phone", stdPhone)
            if (excludeUid.isNullOrBlank()) {
                put("forNewUser", true)
            } else {
                put("excludeUid", excludeUid)
            }
            if (ignoreConflictUids.isNotEmpty()) {
                put("ignoreConflictUids", org.json.JSONArray(ignoreConflictUids.toList()))
            }
        }
        val headers = if (!idToken.isNullOrBlank()) mapOf("Authorization" to "Bearer $idToken") else emptyMap()
        val apiRes = ApiClient.postJson("/api/email/check-phone-exists", body, headers)
        if (apiRes.isSuccess) {
            val json = apiRes.getOrNull()
            if (json?.optBoolean("exists", false) == true) {
                val conflictUidsArr = json.optJSONArray("conflictUids")
                val hasRealConflict = if (conflictUidsArr != null && conflictUidsArr.length() > 0) {
                    (0 until conflictUidsArr.length()).any { idx ->
                        val cUid = conflictUidsArr.optString(idx, "").trim()
                        cUid.isNotBlank() && cUid != excludeUid && cUid !in ignoreConflictUids
                    }
                } else {
                    val conflictUid = json.optString("conflictUid", "").trim()
                    conflictUid.isBlank() || (conflictUid != excludeUid && conflictUid !in ignoreConflictUids)
                }
                if (hasRealConflict) {
                    throw IllegalStateException("WhatsApp number $stdPhone is already registered to another account.")
                }
            }
            return
        }
        val apiErrMsg = apiRes.exceptionOrNull()?.message.orEmpty()
        if (apiErrMsg.contains("quota", ignoreCase = true) || apiErrMsg.contains("resource-exhausted", ignoreCase = true)) {
            throw IllegalStateException(apiErrMsg.ifBlank { "Database error: quota limit exceeded. Try again after an hour." })
        }

        // Fallback to direct Firestore admin query when API is unavailable
        val variants = buildPhoneVariants(stdPhone)
        if (variants.isNotEmpty()) {
            val snap = db.collection("users").whereIn("phone", variants).limit(5).get().await()
            val conflictDoc = snap.documents.firstOrNull { doc ->
                doc.id != excludeUid &&
                    doc.id !in ignoreConflictUids &&
                    doc.getString("status")?.trim()?.lowercase(Locale.US) != "deleted"
            }
            if (conflictDoc != null) {
                throw IllegalStateException("WhatsApp number $stdPhone is already registered to another account.")
            }
        }
    }

    suspend fun createManualUser(
        email: String,
        displayName: String,
        phone: String?,
        city: String?,
        role: String,
        status: String,
        expiryDate: String?,
        conshare: Boolean = false
    ): UserProfile {
        val nowUtc = ChunkCodec.getNowUtcIso()
        val stdPhone = ChunkCodec.standardizePhone(phone)
        if (stdPhone.isNotBlank()) {
            assertPhoneAvailableForUser(stdPhone, excludeUid = null)
        }
        val cleanEmail = email.trim().ifBlank {
            val digits = stdPhone.filter { it.isDigit() }
            if (digits.isNotBlank()) "$digits@moviznow.com" else "user_${System.currentTimeMillis()}@moviznow.com"
        }
        val newUid = "u_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}"
        val normalizedExpiry = ChunkCodec.normalizeExpiryForSave(expiryDate)
        val payload = buildMap<String, Any> {
            put("uid", newUid)
            put("email", cleanEmail)
            put("displayName", displayName.trim().ifBlank { cleanEmail.substringBefore("@") })
            put("role", role)
            put("status", status)
            put("createdAt", nowUtc)
            put("updatedAt", nowUtc)
            put("conshare", conshare)
            if (stdPhone.isNotBlank()) put("phone", stdPhone)
            if (!city.isNullOrBlank()) put("city", city.trim())
            if (!normalizedExpiry.isNullOrBlank()) put("expiryDate", normalizedExpiry)
        }
        db.collection("users").document(newUid).set(payload).await()
        mergeUserIntoRawCache(newUid, payload, replaceWhole = true)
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
                expiryDate = normalizedExpiry,
                createdAt = nowUtc,
                updatedAt = nowUtc,
                conshare = conshare,
                isWhitelisted = stdPhone.isNotBlank(),
                rawFields = payload
            )
        )
    }

    suspend fun saveUserRawFields(
        uid: String,
        updates: Map<String, Any?>,
        deletions: Set<String> = emptySet(),
        ignoreConflictUids: Set<String> = emptySet()
    ) {
        val nowUtc = ChunkCodec.getNowUtcIso()
        val docRef = db.collection("users").document(uid)
        val writeMap = updates.toMutableMap()
        if (!deletions.contains("phone") && writeMap.containsKey("phone")) {
            val rawPhoneVal = writeMap["phone"]
            if (rawPhoneVal != null && rawPhoneVal !is FieldValue && rawPhoneVal != "__DELETE_FIELD__") {
                val rawPhoneStr = rawPhoneVal.toString().trim()
                if (rawPhoneStr.isBlank()) {
                    writeMap["phone"] = FieldValue.delete()
                } else {
                    val stdPhone = ChunkCodec.standardizePhone(rawPhoneStr).ifBlank { rawPhoneStr }
                    assertPhoneAvailableForUser(stdPhone, excludeUid = uid, ignoreConflictUids = ignoreConflictUids)
                    writeMap["phone"] = stdPhone
                }
            }
        }
        writeMap["updatedAt"] = nowUtc
        deletions.forEach { k -> writeMap[k] = FieldValue.delete() }
        docRef.set(writeMap, SetOptions.merge()).await()
        mergeUserIntoRawCache(uid, writeMap, deletions)
    }

    suspend fun claimPendingUser(
        pendingUid: String,
        email: String,
        displayName: String,
        phone: String?,
        city: String?,
        role: String,
        status: String,
        expiryDate: String?,
        conshare: Boolean
    ): UserProfile {
        val nowUtc = ChunkCodec.getNowUtcIso()
        val stdPhone = ChunkCodec.standardizePhone(phone)
        if (stdPhone.isNotBlank()) {
            assertPhoneAvailableForUser(stdPhone, excludeUid = pendingUid)
        }
        val normalizedExpiry = ChunkCodec.normalizeExpiryForSave(expiryDate)
        val updates = buildMap<String, Any?> {
            if (email.isNotBlank()) put("email", email.trim())
            if (displayName.isNotBlank()) put("displayName", displayName.trim())
            if (stdPhone.isNotBlank()) put("phone", stdPhone)
            if (!city.isNullOrBlank()) put("city", city.trim())
            put("role", role)
            put("status", status)
            put("expiryDate", normalizedExpiry)
            put("conshare", conshare)
            put("updatedAt", nowUtc)
        }
        db.collection("users").document(pendingUid).set(updates, SetOptions.merge()).await()
        if (stdPhone.isNotBlank()) {
            toggleWhitelistPhone(stdPhone, pendingUid, true)
        }
        val snap = db.collection("users").document(pendingUid).get().await()
        val snapData = snap.data ?: emptyMap()
        mergeUserIntoRawCache(pendingUid, snapData, replaceWhole = true)
        val wl = fetchWhitelistedPhones()
        return parseUserMap(pendingUid, snapData, wl)
    }

    suspend fun updateUserNotificationPreferences(uid: String, prefs: NotificationPreferences) {
        val nowUtc = ChunkCodec.getNowUtcIso()
        val acMap = prefs.androidFcm.toCompactMap()
        val npObj = mapOf<String, Any>(
            "f" to mapOf(
                "e" to prefs.fcm.enabled,
                "nc" to prefs.fcm.newContent,
                "ma" to prefs.fcm.membership,
                "o" to prefs.fcm.orders
            ),
            "ac" to acMap,
            "em" to mapOf(
                "e" to prefs.email.enabled,
                "la" to prefs.email.loginAlerts,
                "nc" to prefs.email.newContent,
                "ma" to prefs.email.membership,
                "o" to prefs.email.orders
            )
        )
        val payload = mapOf<String, Any>(
            "np" to npObj,
            "updatedAt" to nowUtc,
            "notificationPreferences" to FieldValue.delete(),
            "notification" to FieldValue.delete(),
            "isFcmDisabled" to FieldValue.delete(),
            "emailNotificationsEnabled" to FieldValue.delete(),
            "emailNotificationsDisabled" to FieldValue.delete(),
            "isEmailUnsubscribed" to FieldValue.delete(),
            "unsubscribed" to FieldValue.delete()
        )
        db.collection("users").document(uid).set(payload, SetOptions.merge()).await()
        mergeUserIntoRawCache(uid, payload)
    }

    private fun parseUserReviewsFromRawMap(uid: String, raw: Map<*, *>): List<UserReview> {
        if ((raw["status"] as? String)?.equals("deleted", ignoreCase = true) == true) {
            return emptyList()
        }
        val revMap = raw["reviews"] as? Map<*, *> ?: return emptyList()
        val invalidNames = setOf("", "no name", "null", "undefined", "anonymous", "unknown", "none", "n/a", "user", "guest", "movie fan")
        val validDisplayName = (raw["displayName"] as? String)?.trim()
            ?.takeIf { val l = it.lowercase(); !invalidNames.contains(l) && !l.startsWith("user (") }
        val phone = ((raw["phone"] as? String) ?: (raw["phoneNumber"] as? String) ?: (raw["whatsapp"] as? String)).orEmpty().trim()
            .takeIf { !invalidNames.contains(it.lowercase()) }.orEmpty()
        val email = (raw["email"] as? String).orEmpty().trim()
            .takeIf { !invalidNames.contains(it.lowercase()) }.orEmpty()
        if (validDisplayName == null && phone.isBlank() && email.isBlank()) {
            return emptyList()
        }
        val displayName = validDisplayName
            ?: phone.takeIf { it.isNotBlank() }
            ?: email.substringBefore('@').takeIf { it.isNotBlank() }
            ?: return emptyList()
        val city = (raw["city"] as? String).orEmpty().trim()

        val result = mutableListOf<UserReview>()
        revMap.forEach { (rawId, rawEntry) ->
            val id = rawId?.toString()?.trim().orEmpty()
            if (id.isBlank() || id.equals("ru", ignoreCase = true)) return@forEach
            val entry = rawEntry as? Map<*, *> ?: return@forEach
            val text = ((entry["t"] as? String) ?: (entry["text"] as? String)).orEmpty().trim()
            if (text.isBlank()) return@forEach
            val updatedAt = ((entry["u"] as? String) ?: (entry["date"] as? String)).orEmpty().trim()
            val rating = ((entry["r"] as? Number) ?: (entry["rating"] as? Number))?.toDouble() ?: 5.0
            result.add(
                UserReview(
                    id = id,
                    userId = uid,
                    userName = displayName,
                    userEmail = email,
                    city = city,
                    rating = rating,
                    comment = text,
                    createdAt = updatedAt
                )
            )
        }
        return result.sortedByDescending { ChunkCodec.parseVersionTime(it.createdAt) }
    }

    data class CanonicalUserReviewsMetaResult(
        val reviews: List<UserReview>,
        val count: Int,
        val latestUserReviewAt: String,
        val effectiveVersion: String,
        val sourceDigest: String
    )

    fun syncAdminReviewsMetaFromCachedUsers(
        targetLocalMeta: MutableMap<String, Any?>? = null,
        fallbackVersion: String = "",
        nowUtc: String = ChunkCodec.getNowUtcIso()
    ): CanonicalUserReviewsMetaResult {
        val cachedRaw = LocalAdminCache.loadUsersRawCache()
        val collected = mutableListOf<UserReview>()
        var latestUserReviewAt = ""
        var latestUserReviewMs = 0L

        fun considerTs(rawTs: Any?) {
            val ts = rawTs?.toString()?.trim().orEmpty()
            if (ts.isBlank()) return
            val ms = ChunkCodec.parseVersionTime(ts)
            if (ms > latestUserReviewMs) {
                latestUserReviewMs = ms
                latestUserReviewAt = ts
            } else if (latestUserReviewAt.isBlank() && ms > 0L) {
                latestUserReviewAt = ts
            }
        }

        cachedRaw.forEach { (uid, raw) ->
            val revMap = raw["reviews"] as? Map<*, *>
            considerTs(revMap?.get("ru"))
            considerTs(raw["ru"])
            if ((raw["status"] as? String)?.equals("deleted", ignoreCase = true) == true) return@forEach
            val parsed = parseUserReviewsFromRawMap(uid, raw)
            parsed.forEach { rev ->
                collected.add(rev)
                considerTs(rev.createdAt)
            }
        }

        val sortedAll = collected.sortedByDescending { ChunkCodec.parseVersionTime(it.createdAt) }
        val compactById = linkedMapOf<String, Map<String, Any>>()
        for (rev in sortedAll) {
            val compact = CatalogSyncEngine.toCompactPublishedReview(rev) ?: continue
            val rid = compact["id"]?.toString().orEmpty()
            if (rid.isNotBlank()) compactById[rid] = compact
        }
        val compactList = compactById.values.sortedWith(
            compareByDescending<Map<String, Any>> { CatalogSyncEngine.parsePureVersionTime(it["u"]) }
                .thenBy { it["id"]?.toString().orEmpty() }
        )
        val sourceDigest = CatalogSyncEngine.sha256Hex(CatalogSyncEngine.canonicalizeJson(compactList))
        val prevState = LocalAdminCache.loadUsersReviewsTrackState()
        val localMeta = targetLocalMeta ?: LocalAdminCache.loadChunkMetaVersions()
        val prevVersion = CatalogSyncEngine.extractVersionString(localMeta["userReviews"])
            .ifBlank { CatalogSyncEngine.extractVersionString(localMeta["reviews"]) }
            .ifBlank { prevState?.version.orEmpty() }
        val prevSourceDigest = prevState?.digest.orEmpty()
        val hasPrevState = prevSourceDigest.isNotBlank()
        val latestAdvanced = latestUserReviewAt.isNotBlank() &&
            (prevVersion.isBlank() || CatalogSyncEngine.parsePureVersionTime(latestUserReviewAt) > CatalogSyncEngine.parsePureVersionTime(prevVersion))
        val usersReviewsChanged = if (hasPrevState) {
            prevSourceDigest != sourceDigest || latestAdvanced
        } else {
            compactList.isNotEmpty() || latestUserReviewAt.isNotBlank()
        }

        var nextVersion = prevVersion
        if (usersReviewsChanged) {
            nextVersion = when {
                latestAdvanced -> latestUserReviewAt
                hasPrevState && prevSourceDigest != sourceDigest ->
                    CatalogSyncEngine.nextMonotonicUtcVersion(prevVersion, nowUtc)
                nextVersion.isBlank() && latestUserReviewAt.isNotBlank() -> latestUserReviewAt
                else -> nextVersion
            }
        } else if (nextVersion.isBlank() && latestUserReviewAt.isNotBlank()) {
            nextVersion = latestUserReviewAt
        }

        val resolvedMetaVersion = nextVersion.ifBlank { latestUserReviewAt }.ifBlank { fallbackVersion }
        if (resolvedMetaVersion.isNotBlank() &&
            (usersReviewsChanged ||
                (compactList.isNotEmpty() && CatalogSyncEngine.extractVersionString(localMeta["userReviews"]).isBlank()) ||
                targetLocalMeta != null)
        ) {
            val metaEntry = mapOf(
                "updatedAt" to resolvedMetaVersion,
                "count" to compactList.size
            )
            localMeta["reviews"] = metaEntry
            localMeta["userReviews"] = metaEntry
            if (targetLocalMeta == null) {
                LocalAdminCache.saveChunkMetaVersions(localMeta)
            }
        }

        LocalAdminCache.saveUsersReviewsTrackState(
            LocalAdminCache.UsersReviewsTrackState(
                digest = sourceDigest,
                version = resolvedMetaVersion,
                count = compactList.size
            )
        )

        return CanonicalUserReviewsMetaResult(
            reviews = sortedAll,
            count = compactList.size,
            latestUserReviewAt = latestUserReviewAt,
            effectiveVersion = resolvedMetaVersion,
            sourceDigest = sourceDigest
        )
    }

    fun getAllCachedUserReviews(): List<UserReview> {
        val cachedRaw = LocalAdminCache.loadUsersRawCache()
        val all = mutableListOf<UserReview>()
        cachedRaw.forEach { (uid, raw) ->
            if ((raw["status"] as? String)?.equals("deleted", ignoreCase = true) == true) return@forEach
            all.addAll(parseUserReviewsFromRawMap(uid, raw))
        }
        return all.sortedByDescending { ChunkCodec.parseVersionTime(it.createdAt) }
    }

    suspend fun fetchUserReviews(uid: String): List<UserReview> {
        val cachedUser = LocalAdminCache.loadUsersRawCache()[uid]
        if (cachedUser != null && cachedUser["reviews"] is Map<*, *>) {
            val fromCache = parseUserReviewsFromRawMap(uid, cachedUser)
            if (fromCache.isNotEmpty()) return fromCache
        }
        return try {
            val userDoc = db.collection("users").document(uid).get().await()
            val userData = userDoc.data
            if (userData != null && userData["reviews"] is Map<*, *>) {
                val fromUserDoc = parseUserReviewsFromRawMap(uid, userData)
                if (fromUserDoc.isNotEmpty()) {
                    mergeUserIntoRawCache(uid, mapOf("reviews" to userData["reviews"]))
                    runCatching { syncAdminReviewsMetaFromCachedUsers() }
                    return fromUserDoc
                }
            }
            emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    suspend fun saveUserReview(
        uid: String,
        text: String,
        rating: Int = 5,
        reviewId: String? = null
    ): Pair<String, String> {
        val cleanUid = uid.trim()
        val cleanText = text.trim()
        require(cleanUid.isNotBlank() && cleanText.isNotBlank()) {
            "User ID and review text are required"
        }
        val safeRating = rating.coerceIn(1, 5)
        val cachedUser = LocalAdminCache.loadUsersRawCache()[cleanUid]
        val existingReviewsRaw = (cachedUser?.get("reviews") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf<Any?, Any?>()
        val existingIds = existingReviewsRaw.keys.mapNotNull { it?.toString() }.toSet()
        val validUserReviewIdRegex = Regex("^(\\d{6}|[A-Z0-9]{6})$")
        val targetId = reviewId?.trim()?.takeIf { it.matches(validUserReviewIdRegex) }
            ?: generateAlphanumericReviewId(existingIds)
        val nowUtc = ChunkCodec.getNowUtcIso()
        val compactEntry = mapOf("u" to nowUtc, "t" to cleanText, "r" to safeRating)
        val firestorePayload = mapOf<String, Any>(
            "reviews" to mapOf(
                targetId to compactEntry,
                "ru" to nowUtc
            ),
            "updatedAt" to nowUtc
        )
        db.collection("users").document(cleanUid).set(firestorePayload, SetOptions.merge()).await()
        existingReviewsRaw[targetId] = compactEntry
        existingReviewsRaw["ru"] = nowUtc
        mergeUserIntoRawCache(
            cleanUid,
            mapOf(
                "reviews" to existingReviewsRaw,
                "updatedAt" to nowUtc
            )
        )
        syncAdminReviewsMetaFromCachedUsers(nowUtc = nowUtc)
        return targetId to nowUtc
    }

    suspend fun deleteUserReview(uid: String, reviewId: String) {
        val cleanUid = uid.trim()
        val cleanReviewId = reviewId.trim()
        if (cleanUid.isBlank() || cleanReviewId.isBlank()) return
        val nowUtc = ChunkCodec.getNowUtcIso()
        db.collection("users").document(cleanUid).update(
            mapOf(
                "reviews.$cleanReviewId" to FieldValue.delete(),
                "reviews.ru" to nowUtc,
                "updatedAt" to nowUtc
            )
        ).await()
        val cachedUser = LocalAdminCache.loadUsersRawCache()[cleanUid]
        val existingReviewsRaw = (cachedUser?.get("reviews") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf<Any?, Any?>()
        existingReviewsRaw.remove(cleanReviewId)
        existingReviewsRaw["ru"] = nowUtc
        mergeUserIntoRawCache(
            cleanUid,
            mapOf(
                "reviews" to existingReviewsRaw,
                "updatedAt" to nowUtc
            )
        )
        syncAdminReviewsMetaFromCachedUsers(nowUtc = nowUtc)
    }

    private fun generateAlphanumericReviewId(existingIds: Set<String>): String {
        val letters = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        val digits = "0123456789"
        val alphanum = letters + digits
        val used = existingIds.map { it.trim().uppercase() }.toSet()
        repeat(200) {
            val chars = mutableListOf(letters.random(), digits.random())
            repeat(4) { chars.add(alphanum.random()) }
            chars.shuffle()
            val candidate = chars.joinToString("")
            if (!used.contains(candidate)) return candidate
        }
        return "${letters.random()}${digits.random()}${(1000..9999).random()}"
    }

    private fun extractFcmTokenFromDatedSlot(raw: Any?): String {
        val s = raw?.toString()?.trim().orEmpty()
        if (s.isBlank() || s.equals("null", ignoreCase = true) || s.equals("undefined", ignoreCase = true)) return ""
        val commaIdx = s.indexOf(',')
        val tok = if (commaIdx > 0) s.substring(commaIdx + 1).trim() else s
        if (tok.isBlank() || tok.equals("null", ignoreCase = true) || tok.equals("undefined", ignoreCase = true)) return ""
        return tok
    }

    suspend fun checkFcmRegistryToken(uid: String): FcmRegistryInfo {
        val cachedUserRaw = LocalAdminCache.loadUsersRawCache()[uid]
        val isAndroidOnlyUser = cachedUserRaw != null && isAndroidOnlyRawUser(cachedUserRaw)
        // Primary: inspect UID-keyed entries in fcm_tokens/registry* chunks (with legacy token-keyed fallback)
        var overflowIdx = 1
        while (overflowIdx <= 10) {
            val docId = if (overflowIdx == 1) "registry" else "registry_$overflowIdx"
            val regSnap = runCatching { db.collection("fcm_tokens").document(docId).get().await() }.getOrNull()
                ?: break
            if (!regSnap.exists()) break

            val tokensMap = (regSnap.get("tokens") as? Map<*, *>) ?: emptyMap<Any, Any>()
            val directEntry = tokensMap[uid] as? Map<*, *>
            var adTok = extractFcmTokenFromDatedSlot(directEntry?.get("ad"))
            var aTok = extractFcmTokenFromDatedSlot(directEntry?.get("a"))
            var wTok = extractFcmTokenFromDatedSlot(directEntry?.get("w"))
            val rawW = directEntry?.get("w")?.toString()?.trim().orEmpty()
            val legacyWebKeys = mutableListOf<String>()

            for ((k, v) in tokensMap) {
                val tKey = k?.toString().orEmpty()
                val entry = v as? Map<*, *> ?: continue
                if (
                    !tKey.startsWith("guest_") &&
                    tKey != uid &&
                    entry["u"]?.toString()?.trim() == uid &&
                    (entry.containsKey("d") || entry.containsKey("p") || entry.containsKey("platform") || entry.containsKey("did") || tKey.length > 32)
                ) {
                    val p = (entry["p"] ?: entry["platform"])?.toString()?.trim()?.lowercase().orEmpty()
                    val did = entry["did"]?.toString()?.trim()?.lowercase().orEmpty()
                    val devInfo = entry["deviceInfo"]?.toString()?.trim()?.lowercase().orEmpty()
                    when {
                        p == "android_admin" || did == "android_admin" || devInfo == "android admin" -> if (adTok.isBlank()) adTok = tKey
                        p == "android_user" || p == "android" || p.contains("android") || did.startsWith("android") -> if (aTok.isBlank()) aTok = tKey
                        else -> {
                            legacyWebKeys.add(tKey)
                            if (wTok.isBlank()) wTok = tKey
                        }
                    }
                }
            }

            if (isAndroidOnlyUser && (wTok.isNotBlank() || legacyWebKeys.isNotEmpty())) {
                val docPatch = mutableMapOf<String, Any>()
                val uidPatch = mutableMapOf<String, Any>()
                val nowPktDate = ChunkCodec.getNowPktIso().take(10)
                if (directEntry != null && extractFcmTokenFromDatedSlot(directEntry["w"]).isNotBlank()) {
                    uidPatch["w"] = FieldValue.delete()
                    if (aTok.isBlank() && rawW.isNotBlank()) {
                        uidPatch["a"] = rawW
                        aTok = wTok
                    }
                }
                for (legKey in legacyWebKeys) {
                    docPatch[legKey] = FieldValue.delete()
                    if (aTok.isBlank() && legKey.isNotBlank()) {
                        uidPatch["a"] = "$nowPktDate, $legKey"
                        if (directEntry == null) {
                            uidPatch["e"] = cachedUserRaw?.get("email")?.toString()?.trim()?.lowercase().orEmpty().ifBlank { "n" }
                        }
                        aTok = legKey
                    }
                }
                if (uidPatch.isNotEmpty()) {
                    docPatch[uid] = uidPatch
                }
                if (docPatch.isNotEmpty()) {
                    runCatching {
                        db.collection("fcm_tokens").document(docId).set(
                            mapOf("tokens" to docPatch, "updatedAt" to ChunkCodec.getNowUtcIso()),
                            SetOptions.merge()
                        ).await()
                    }
                }
                wTok = ""
                val resolvedATok = aTok
                cachedRawRegistrySlots[uid]?.let { prev ->
                    cachedRawRegistrySlots[uid] = prev.copy(
                        rawW = "",
                        wTok = "",
                        rawA = prev.rawA.ifBlank { if (rawW.isNotBlank()) rawW else "$nowPktDate, $resolvedATok" },
                        aTok = resolvedATok,
                        legacyWebTokens = mutableListOf()
                    )
                }
                val webSet = LocalAdminCache.loadFcmWebRegisteredUids().toMutableSet()
                val androidSet = LocalAdminCache.loadFcmAndroidRegisteredUids().toMutableSet()
                webSet.remove(uid)
                if (resolvedATok.isNotBlank()) androidSet.add(uid)
                LocalAdminCache.saveFcmWebRegisteredUids(webSet)
                LocalAdminCache.saveFcmAndroidRegisteredUids(androidSet)
                LocalAdminCache.saveFcmRegisteredUids((webSet + androidSet).toSet())
            }

            val matchedToken = aTok.ifBlank { wTok }.ifBlank { adTok }
            if (matchedToken.isNotBlank()) {
                val preview = if (matchedToken.length > 24) "${matchedToken.take(12)}...${matchedToken.takeLast(8)}" else matchedToken
                val labels = buildList {
                    if (adTok.isNotBlank()) add("Android Admin")
                    if (aTok.isNotBlank()) add("Android")
                    if (wTok.isNotBlank()) add("Web")
                }
                return FcmRegistryInfo(
                    uid = uid,
                    tokenFound = wTok.isNotBlank() || aTok.isNotBlank(),
                    tokenPreview = preview,
                    updatedAt = regSnap.getString("updatedAt"),
                    deviceInfo = labels.joinToString(" + ").ifBlank { null },
                    webRegistered = wTok.isNotBlank(),
                    androidRegistered = aTok.isNotBlank(),
                    adminRegistered = adTok.isNotBlank()
                )
            }

            val regCount = (regSnap.get("count") as? Number)?.toInt() ?: tokensMap.size
            val hasOverflow = (regSnap.getBoolean("hasOverflowChunks") == true) || regCount >= 1450
            if (!hasOverflow) break
            overflowIdx++
        }

        // Legacy standalone fcm_tokens/{uid} fallback (prior to full deduplication)
        val snap = runCatching { db.collection("fcm_tokens").document(uid).get().await() }.getOrNull()
        if (snap != null && snap.exists()) {
            val data = snap.data ?: emptyMap()
            val adTok = data["androidAdminFcmToken"]?.toString()?.trim()?.takeIf { it.isNotBlank() && it != "null" }.orEmpty()
            var aTok = data["androidFcmToken"]?.toString()?.trim()?.takeIf { it.isNotBlank() && it != "null" && it != adTok }.orEmpty()
            var wTok = data["webFcmToken"]?.toString()?.trim()?.takeIf { it.isNotBlank() && it != "null" }.orEmpty()
            val primaryToken = (data["token"] ?: data["fcmToken"])?.toString()?.trim()?.takeIf { it.isNotBlank() && it != "null" }.orEmpty()
            if (primaryToken.isNotBlank() && primaryToken != adTok && primaryToken != aTok && primaryToken != wTok) {
                val p = data["platform"]?.toString()?.trim()?.lowercase().orEmpty()
                val devInfo = data["deviceInfo"]?.toString()?.trim()?.lowercase().orEmpty()
                when {
                    p == "android_admin" || devInfo == "android admin" -> Unit
                    p.contains("android") || devInfo.contains("android") -> aTok = primaryToken
                    else -> if (!isAndroidOnlyUser) wTok = primaryToken else aTok = primaryToken
                }
            }
            if (isAndroidOnlyUser && wTok.isNotBlank()) {
                if (aTok.isBlank()) aTok = wTok
                wTok = ""
            }
            val displayToken = aTok.ifBlank { wTok }.ifBlank { adTok }
            if (displayToken.isNotBlank()) {
                val preview = if (displayToken.length > 24) "${displayToken.take(12)}...${displayToken.takeLast(8)}" else displayToken
                val label = when {
                    aTok.isNotBlank() && wTok.isNotBlank() -> "Android + Web"
                    else -> data["deviceInfo"]?.toString()
                }
                return FcmRegistryInfo(
                    uid = uid,
                    tokenFound = wTok.isNotBlank() || aTok.isNotBlank(),
                    tokenPreview = preview,
                    updatedAt = data["updatedAt"]?.toString(),
                    deviceInfo = label,
                    webRegistered = wTok.isNotBlank(),
                    androidRegistered = aTok.isNotBlank(),
                    adminRegistered = adTok.isNotBlank()
                )
            }
        }
        return FcmRegistryInfo(uid = uid, tokenFound = false)
    }

    private fun canonicalizeRawValue(v: Any?): Any? = when (v) {
        null -> null
        is Byte, is Short, is Int, is Long -> (v as Number).toLong()
        is Float, is Double -> {
            val d = (v as Number).toDouble()
            if (d % 1.0 == 0.0) d.toLong() else d
        }
        is Map<*, *> -> v.entries
            .filter { it.key != null && it.value != null }
            .sortedBy { it.key.toString() }
            .associate { it.key.toString() to canonicalizeRawValue(it.value) }
        is List<*> -> v.map { canonicalizeRawValue(it) }
        else -> v
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun commitPendingUserUpdates(pending: Map<String, Map<String, Any?>>) {
        if (pending.isEmpty()) return
        val nowUtc = ChunkCodec.getNowUtcIso()
        val cachedRaw = LocalAdminCache.loadUsersRawCache()
        val deletedUids = mutableSetOf<String>()
        val committedWrites = mutableMapOf<String, Map<String, Any?>>()

        // Pre-fetch all docs needing live array merge concurrently instead of sequentially inside loop
        val uidsNeedingLiveFetch = pending.entries.mapNotNull { (uid, rawFields) ->
            if (rawFields["__DELETE_USER__"] == true) return@mapNotNull null
            val touchesArrays = rawFields["orders"] is List<*> ||
                rawFields["reported_links"] is List<*> ||
                rawFields["movieRequests"] is List<*>
            if (touchesArrays) uid else null
        }

        val liveDataByUid: Map<String, Map<String, Any?>> = if (uidsNeedingLiveFetch.isNotEmpty()) {
            coroutineScope {
                uidsNeedingLiveFetch.map { uid ->
                    async<Pair<String, Map<String, Any?>>?>(Dispatchers.IO) {
                        val snap = try {
                            db.collection("users").document(uid).get(Source.SERVER).await()
                        } catch (_: Exception) {
                            runCatching { db.collection("users").document(uid).get().await() }.getOrNull()
                        }
                        if (snap != null && snap.exists()) uid to (snap.data ?: emptyMap()) else null
                    }
                }.awaitAll().filterNotNull().toMap()
            }
        } else {
            emptyMap()
        }

        val claimedBatchPhones = mutableMapOf<String, String>()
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
                deletedUids.add(uid)
                opCount++
                continue
            }

            val writeMap = rawFields.toMutableMap()
            if (writeMap.containsKey("phone")) {
                val rawP = writeMap["phone"]
                if (rawP != null && rawP != "__DELETE_FIELD__" && rawP !is FieldValue) {
                    val s = rawP.toString().trim()
                    if (s.isBlank()) {
                        writeMap["phone"] = "__DELETE_FIELD__"
                    } else {
                        writeMap["phone"] = ChunkCodec.standardizePhone(s).ifBlank { s }
                    }
                }
            }
            val liveData = liveDataByUid[uid]
            val baseline = liveData ?: cachedRaw[uid]

            // Merge latest server user arrays before pushing array updates so concurrent user submissions aren't overwritten
            if (liveData != null) {
                if (writeMap["orders"] is List<*>) {
                    val localList = (writeMap["orders"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> } ?: emptyList()
                    val serverList = (liveData["orders"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> } ?: emptyList()
                    val localIds = localList.mapNotNull { it["id"]?.toString() }.toSet()
                    val merged = localList.toMutableList()
                    serverList.forEach { sItem ->
                        val sid = sItem["id"]?.toString()
                        if (sid != null && sid !in localIds) {
                            merged.add(sItem)
                        }
                    }
                    writeMap["orders"] = merged
                }
                if (writeMap["reported_links"] is List<*>) {
                    val localList = (writeMap["reported_links"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> } ?: emptyList()
                    val serverList = (liveData["reported_links"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> } ?: emptyList()
                    fun reportIdentity(m: Map<String, Any?>): String? {
                        val clid = (m["clid"] ?: m["CLID"])?.toString()?.trim()?.takeIf { it.isNotBlank() }
                        if (clid != null) return clid.lowercase(Locale.US)
                        return m["id"]?.toString()?.trim()?.takeIf { it.isNotBlank() }?.lowercase(Locale.US)
                    }
                    val localKeys = localList.mapNotNull(::reportIdentity).toSet()
                    val merged = localList.toMutableList()
                    serverList.forEach { sItem ->
                        val sid = reportIdentity(sItem)
                        if (sid != null && sid !in localKeys) {
                            merged.add(sItem)
                        }
                    }
                    writeMap["reported_links"] = merged
                }
                if (writeMap["movieRequests"] is List<*>) {
                    val localList = (writeMap["movieRequests"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> } ?: emptyList()
                    val serverList = (liveData["movieRequests"] as? List<*>)?.mapNotNull { it as? Map<String, Any?> } ?: emptyList()
                    val localKeys = localList.mapNotNull { m ->
                        val t = m["title"]?.toString()?.trim()?.lowercase(Locale.US) ?: return@mapNotNull null
                        val tp = m["type"]?.toString()?.trim()?.lowercase(Locale.US) ?: "movie"
                        "$t|$tp"
                    }.toSet()
                    val merged = localList.toMutableList()
                    serverList.forEach { sItem ->
                        val t = sItem["title"]?.toString()?.trim()?.lowercase(Locale.US)
                        val tp = sItem["type"]?.toString()?.trim()?.lowercase(Locale.US) ?: "movie"
                        if (t != null && "$t|$tp" !in localKeys) {
                            merged.add(sItem)
                        }
                    }
                    writeMap["movieRequests"] = merged
                }
            }

            // Strip unchanged fields relative to baseline so we skip no-op Firestore writes
            if (baseline != null) {
                val iter = writeMap.entries.iterator()
                while (iter.hasNext()) {
                    val (k, v) = iter.next()
                    if (k == "uid" || k == "updatedAt" || k == "lastActive") {
                        iter.remove()
                        continue
                    }
                    if (v == "__DELETE_FIELD__") {
                        if (!baseline.containsKey(k)) {
                            iter.remove()
                        }
                    } else if (baseline.containsKey(k) && canonicalizeRawValue(baseline[k]) == canonicalizeRawValue(v)) {
                        iter.remove()
                    }
                }
            }

            val hasMeaningfulChange = writeMap.keys.any { it != "uid" && it != "updatedAt" && it != "lastActive" }
            if (!hasMeaningfulChange && baseline != null) {
                continue
            }

            val nextPhone = writeMap["phone"]?.toString()?.takeIf { it.isNotBlank() && it != "__DELETE_FIELD__" }
            if (!nextPhone.isNullOrBlank()) {
                val batchConflictUid = claimedBatchPhones[nextPhone]
                if (batchConflictUid != null && batchConflictUid != uid) {
                    throw IllegalStateException("WhatsApp number $nextPhone is assigned to multiple staged users.")
                }
                assertPhoneAvailableForUser(
                    nextPhone,
                    excludeUid = uid,
                    ignoreConflictUids = deletedUids + pending.keys.filter { k -> pending[k]?.get("__DELETE_USER__") == true }
                )
                claimedBatchPhones[nextPhone] = uid
            }

            val cacheCopy = writeMap.toMap()
            committedWrites[uid] = (liveData ?: emptyMap()) + cacheCopy + mapOf("uid" to uid, "updatedAt" to nowUtc)

            writeMap["uid"] = uid
            writeMap["updatedAt"] = nowUtc
            for ((k, v) in cacheCopy) {
                if (v == "__DELETE_FIELD__") {
                    writeMap[k] = FieldValue.delete()
                }
            }

            batch.set(db.collection("users").document(uid), writeMap, SetOptions.merge())
            opCount++
        }

        if (opCount > 0) {
            batch.commit().await()
        }

        if (deletedUids.isNotEmpty() || committedWrites.isNotEmpty()) {
            var cacheChanged = false
            deletedUids.forEach {
                if (cachedRaw.remove(it) != null) cacheChanged = true
            }
            committedWrites.forEach { (uid, updates) ->
                val mergedEntry = (cachedRaw[uid]?.toMutableMap() ?: mutableMapOf())
                updates.forEach { (k, v) ->
                    if (v == "__DELETE_FIELD__" || v is FieldValue) {
                        mergedEntry.remove(k)
                    } else {
                        mergedEntry[k] = v
                    }
                }
                cachedRaw[uid] = mergedEntry
                cacheChanged = true
            }
            if (cacheChanged) {
                LocalAdminCache.saveUsersRawCache(cachedRaw)
            }
        }
    }

    fun findLocalUserUidByPhone(rawPhone: String): String? {
        val std = ChunkCodec.standardizePhone(rawPhone)
        if (std.isBlank()) return null
        val targetKey = ChunkCodec.phoneMatchKey(std)
        val cached = LocalAdminCache.loadUsersRawCache()
        var suffixUid: String? = null
        for ((uidKey, rawData) in cached) {
            val uid = (rawData["uid"]?.toString()?.takeIf { it.isNotBlank() } ?: uidKey).trim()
            if (uid.isBlank() || uid.startsWith("pending_")) continue
            val status = rawData["status"]?.toString()?.trim()?.lowercase().orEmpty()
            if (status == "deleted") continue
            val candPhone = rawData["phone"]?.toString().orEmpty()
            val candStd = ChunkCodec.standardizePhone(candPhone)
            if (candStd.isBlank()) continue
            if (candStd == std) return uid
            if (suffixUid == null && targetKey.length >= 10) {
                val candKey = ChunkCodec.phoneMatchKey(candStd)
                if (candKey.length >= 10 && candKey == targetKey) {
                    suffixUid = uid
                }
            }
        }
        return suffixUid
    }

    suspend fun toggleWhitelistPhone(phone: String, uid: String?, whitelist: Boolean): Boolean {
        val std = ChunkCodec.standardizePhone(phone)
        if (std.isBlank()) return false
        val targetKey = ChunkCodec.phoneMatchKey(std)
        val effectiveUid = uid?.trim()?.takeIf { it.isNotBlank() && !it.startsWith("pending_") }
            ?: if (whitelist) withContext(Dispatchers.IO) { findLocalUserUidByPhone(std) } else null

        val docRef = db.collection("settings").document("whitelisted_phones")
        val snap = runCatching {
            docRef.get(Source.SERVER).await()
        }.getOrElse {
            docRef.get().await()
        }
        val data = snap.data ?: emptyMap()
        val rawNumbers = listOfNotNull(
            data["numbers"] as? List<*>,
            data["phones"] as? List<*>,
            data["whitelist"] as? List<*>
        ).flatten()

        val result = mutableListOf<String>()
        var added = false

        for (rawEntry in rawNumbers) {
            val parsedPhone: String
            val parsedUid: String?
            when (rawEntry) {
                is Map<*, *> -> {
                    parsedPhone = ChunkCodec.standardizePhone((rawEntry["number"] ?: rawEntry["phone"])?.toString())
                    parsedUid = rawEntry["uid"]?.toString()?.trim()?.takeIf { it.isNotBlank() }
                }
                else -> {
                    val str = rawEntry?.toString()?.trim().orEmpty()
                    if (str.isBlank()) continue
                    val sepIdx = str.indexOfFirst { it == ':' || it == '|' }
                    parsedPhone = ChunkCodec.standardizePhone(if (sepIdx >= 0) str.substring(0, sepIdx) else str)
                    parsedUid = if (sepIdx >= 0) str.substring(sepIdx + 1).trim().takeIf { it.isNotBlank() } else null
                }
            }
            if (parsedPhone.isBlank()) continue
            val entryKey = ChunkCodec.phoneMatchKey(parsedPhone)
            val isPhoneMatch = parsedPhone == std || (targetKey.length >= 10 && entryKey.length >= 10 && entryKey == targetKey)
            val isSameUid = !effectiveUid.isNullOrBlank() && parsedUid == effectiveUid

            if (!whitelist) {
                if (!isPhoneMatch) {
                    result.add(if (!parsedUid.isNullOrBlank()) "$parsedPhone:$parsedUid" else parsedPhone)
                }
                continue
            }

            if (isSameUid) {
                if (!added) {
                    result.add("$std:$effectiveUid")
                    added = true
                }
                continue
            }

            if (isPhoneMatch) {
                val targetUid = effectiveUid ?: parsedUid?.takeIf { !it.startsWith("pending_") }
                if (!added) {
                    result.add(if (!targetUid.isNullOrBlank()) "$std:$targetUid" else std)
                    added = true
                }
            } else {
                result.add(if (!parsedUid.isNullOrBlank()) "$parsedPhone:$parsedUid" else parsedPhone)
            }
        }

        if (whitelist && !added) {
            result.add(if (!effectiveUid.isNullOrBlank()) "$std:$effectiveUid" else std)
        }

        val deduped = result.distinct()
        docRef.set(
            mapOf(
                "numbers" to deduped,
                "updatedAt" to ChunkCodec.getNowUtcIso(),
                "phoneToUid" to FieldValue.delete(),
                "userMetadata" to FieldValue.delete(),
                "phones" to FieldValue.delete(),
                "whitelist" to FieldValue.delete()
            ),
            SetOptions.merge()
        ).await()
        LocalAdminCache.saveWhitelistPhones(deduped)
        return whitelist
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
        val cached = LocalAdminCache.loadUsersRawCache()
        var removed = false
        uids.forEach { if (cached.remove(it) != null) removed = true }
        if (removed) LocalAdminCache.saveUsersRawCache(cached)
    }

    // ==================== CHUNK_META/VERSIONS INSPECTOR & CLEANUP ====================

    suspend fun fetchChunkMetaRaw(): Map<String, Any?> {
        val snap = db.collection("chunk_meta").document("versions").get().await()
        return snap.data ?: emptyMap()
    }

    suspend fun deleteChunkMetaKey(key: String) {
        db.collection("chunk_meta").document("versions").update(key, FieldValue.delete()).await()
    }

    suspend fun saveChunkMetaRawMap(map: Map<String, Any?>) {
        db.collection("chunk_meta").document("versions").set(map).await()
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun mergeLegacyUserDotFields(): String {
        val ref = db.collection("chunk_meta").document("versions")
        val snap = ref.get().await()
        val data = snap.data ?: emptyMap()
        val updates = mutableMapOf<String, Any>()
        var removedCount = 0
        for ((k, _) in data) {
            if (k == "users" || k == "users_version" || k.startsWith("users.")) {
                updates[k] = FieldValue.delete()
                removedCount++
            }
        }
        if (removedCount > 0) {
            ref.set(updates, SetOptions.merge()).await()
        }
        return if (removedCount > 0) "Removed $removedCount deprecated user version key(s)." else "No deprecated user version keys found."
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun cleanChunkMetaDoc(): String {
        val ref = db.collection("chunk_meta").document("versions")
        val snap = ref.get().await()
        val data = snap.data ?: emptyMap()
        val deleteUpdates = mutableMapOf<String, Any>()
        var cleanedCount = 0

        for ((k, _) in data) {
            when {
                k == "users" || k == "users_version" || k.startsWith("users.") ||
                    k.startsWith("content_chunk_") || k == "content_chunks" -> {
                    deleteUpdates[k] = FieldValue.delete()
                    cleanedCount++
                }
            }
        }
        if (deleteUpdates.isNotEmpty()) {
            ref.set(deleteUpdates, SetOptions.merge()).await()
        }
        return "Cleaned $cleanedCount legacy key(s) in chunk_meta/versions."
    }

    // ==================== ORDERS MANAGEMENT ====================

    @Suppress("UNCHECKED_CAST")
    private fun toMinimalOrderMap(raw: Map<String, Any?>): MutableMap<String, Any?> {
        val status = (raw["st"] ?: raw["status"])?.toString()?.trim()?.lowercase()?.ifBlank { "pending" } ?: "pending"
        val amntVal = (raw["amnt"] ?: raw["amt"] ?: raw["amount"]) as? Number
        val crVal = (raw["cr"] ?: raw["cat"] ?: raw["createdAt"])?.toString()?.trim()
            ?.takeIf { it.isNotBlank() } ?: ChunkCodec.getNowUtcIso()

        val odValue: Any = when (val existingOd = raw["od"]) {
            is String -> existingOd.trim()
            is List<*> -> existingOd.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }
            else -> {
                val type = raw["type"]?.toString()?.ifBlank { "membership" } ?: "membership"
                if (type == "content") {
                    (raw["items"] as? List<*>)?.mapNotNull { itm ->
                        val im = itm as? Map<*, *> ?: return@mapNotNull null
                        val cid = (im["contentId"] ?: im["id"])?.toString()?.trim().orEmpty()
                        if (cid.isBlank()) null
                        else {
                            val sid = im["seasonId"]?.toString()?.trim()
                            if (!sid.isNullOrBlank()) "$cid:$sid" else cid
                        }
                    } ?: emptyList<String>()
                } else {
                    val rolePrefix = if ((raw["role"] ?: raw["planRole"])?.toString()?.equals("basic", ignoreCase = true) == true) {
                        "basic"
                    } else {
                        "vip"
                    }
                    val mVal = ((raw["m"] ?: raw["months"]) as? Number)?.toInt() ?: 1
                    val planStr = (raw["plan"] ?: raw["planName"])?.toString()?.lowercase(Locale.US).orEmpty()
                    if (mVal >= 120 || planStr.contains("lifetime")) "${rolePrefix}L" else "$rolePrefix$mVal"
                }
            }
        }

        val bnkid = raw["bnkid"]?.toString()?.trim()?.takeIf { it.isNotBlank() } ?: run {
            val bank = (raw["bank"] ?: raw["senderBank"])?.toString()?.trim().orEmpty()
            val trx = (raw["trx"] ?: raw["trxId"])?.toString()?.trim().orEmpty()
            when {
                bank.isNotBlank() && trx.isNotBlank() -> "$bank: $trx"
                bank.isNotBlank() -> bank
                trx.isNotBlank() -> ": $trx"
                else -> null
            }
        }

        val hasPs = !((raw["ps"] ?: raw["paymentScreenshotUrl"])?.toString()?.isBlank() ?: true)
        val scrnsht = if (status == "pending" && (raw["scrnsht"]?.toString()?.equals("yes", ignoreCase = true) == true || hasPs)) {
            "yes"
        } else {
            "no"
        }

        val out = mutableMapOf<String, Any?>(
            "id" to raw["id"]?.toString().orEmpty(),
            "st" to status,
            "cr" to crVal,
            "od" to odValue,
            "amnt" to (amntVal ?: 0),
            "scrnsht" to scrnsht
        )
        if (!bnkid.isNullOrBlank()) {
            out["bnkid"] = bnkid
        }
        return out
    }

    private fun extractOrderDetails(raw: Map<String, Any?>): Triple<String, Pair<Int, String?>, List<String>> {
        return when (val odRaw = raw["od"]) {
            is String -> {
                val lower = odRaw.trim().lowercase(Locale.US)
                val rolePrefix = when {
                    lower.startsWith("vip") -> "vip"
                    lower.startsWith("basic") -> "basic"
                    else -> null
                }
                val suffix = rolePrefix?.let { lower.removePrefix(it) } ?: lower
                val months = if (suffix == "l" || suffix == "lifetime") 120 else suffix.toIntOrNull() ?: 1
                val label = when {
                    rolePrefix != null && months >= 120 -> "${if (rolePrefix == "vip") "VIP" else "Basic"} Lifetime"
                    rolePrefix != null -> "${if (rolePrefix == "vip") "VIP" else "Basic"} $months Month${if (months == 1) "" else "s"}"
                    else -> odRaw.trim()
                }
                Triple("membership", months to rolePrefix, listOf(label))
            }
            is List<*> -> {
                val tokens = odRaw.mapNotNull { it?.toString()?.trim()?.takeIf { s -> s.isNotBlank() } }
                Triple("content", 1 to null, tokens)
            }
            else -> {
                val t = raw["type"]?.toString()?.ifBlank { "membership" } ?: "membership"
                val m = ((raw["m"] ?: raw["months"]) as? Number)?.toInt() ?: 1
                val r = (raw["role"] ?: raw["planRole"])?.toString()?.takeIf { it == "vip" || it == "basic" }
                val tokens = (raw["items"] as? List<*>)?.mapNotNull { itm ->
                    val cm = itm as? Map<*, *> ?: return@mapNotNull null
                    val cid = (cm["contentId"] ?: cm["id"])?.toString()?.trim().orEmpty()
                    if (cid.isBlank()) null
                    else {
                        val sid = cm["seasonId"]?.toString()?.trim()
                        if (!sid.isNullOrBlank()) "$cid:$sid" else cid
                    }
                } ?: emptyList()
                val desc = (raw["plan"] ?: raw["planName"])?.toString()?.let { listOf(it) } ?: emptyList()
                Triple(t, m to r, if (t == "content") tokens else desc)
            }
        }
    }

    data class OrderStatusUpdateResult(
        val updatedRole: String? = null,
        val updatedStatus: String? = null,
        val updatedExpiryDate: String? = null,
        val updatedPhone: String? = null,
        val notificationWarning: String? = null
    )

    private fun extractOrderNotifyWarning(res: Result<org.json.JSONObject>): String? {
        if (res.isFailure) {
            return res.exceptionOrNull()?.message?.takeIf { it.isNotBlank() } ?: "Notification request failed"
        }
        val json = res.getOrNull() ?: return null
        val ok = json.optBoolean("success", true)
        val fcmErr = json.optString("fcmError").takeIf { it.isNotBlank() && it != "null" }
        val emailErr = json.optString("emailError").takeIf { it.isNotBlank() && it != "null" }
        val whatsappErr = json.optString("whatsappError").takeIf { it.isNotBlank() && it != "null" }
        val topErr = json.optString("error").takeIf { it.isNotBlank() && it != "null" }
        if (!ok && topErr != null) return topErr
        val parts = mutableListOf<String>()
        if (fcmErr != null) parts.add("FCM: $fcmErr")
        if (emailErr != null) parts.add("Email: $emailErr")
        if (whatsappErr != null) parts.add("WhatsApp: $whatsappErr")
        if (parts.isNotEmpty()) return parts.joinToString(" | ")
        if (!ok) return "Notification delivery failed"
        return null
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun updateOrderStatusOnUser(
        userId: String,
        orderId: String,
        newStatus: String,
        phoneOverride: String? = null,
        expiryOverride: String? = null
    ): OrderStatusUpdateResult {
        val userRef = db.collection("users").document(userId)
        val snap = userRef.get().await()
        val data = snap.data ?: throw Exception("User not found")
        val rawOrders = (data["orders"] as? List<*>)?.mapNotNull { (it as? Map<String, Any?>)?.toMutableMap() } ?: emptyList()

        var targetOrderRaw: Map<String, Any?>? = null
        var previousStatus: String? = null
        val updatedOrders = rawOrders.map { o ->
            if (o["id"]?.toString() == orderId) {
                previousStatus = (o["st"] ?: o["status"])?.toString()?.lowercase()
                o["st"] = newStatus
                o.remove("status")
                if (newStatus != "pending") {
                    o["scrnsht"] = "no"
                    o.remove("ps")
                    o.remove("paymentScreenshotUrl")
                }
                val minimal = toMinimalOrderMap(o)
                targetOrderRaw = o.toMap()
                minimal
            } else toMinimalOrderMap(o)
        }

        if (targetOrderRaw == null) {
            throw Exception("Order #$orderId not found on user")
        }

        val normalizedNewStatus = newStatus.trim().lowercase()
        val normalizedPrevStatus = previousStatus?.trim()?.lowercase()

        // NEVER approve or overwrite an order that was cancelled by the user
        if (normalizedPrevStatus == "cancelled") {
            val actionLabel = if (normalizedNewStatus == "approved") "approved" else "modified"
            throw IllegalStateException("Order #$orderId was cancelled by the user and cannot be $actionLabel.")
        }

        // Prevent approving an already-declined order or declining an already-approved order
        if (normalizedPrevStatus != null && normalizedPrevStatus != "pending" && normalizedPrevStatus != normalizedNewStatus) {
            throw IllegalStateException("Order #$orderId is already $normalizedPrevStatus and cannot be $normalizedNewStatus.")
        }

        // Prevent duplicate membership expiry extension if order is already in target status
        if (normalizedPrevStatus == normalizedNewStatus && phoneOverride.isNullOrBlank() && expiryOverride.isNullOrBlank()) {
            return OrderStatusUpdateResult(
                updatedRole = data["role"]?.toString(),
                updatedStatus = data["status"]?.toString(),
                updatedExpiryDate = data["expiryDate"]?.toString(),
                updatedPhone = data["phone"]?.toString()
            )
        }

        val updates = mutableMapOf<String, Any>(
            "orders" to updatedOrders,
            "updatedAt" to ChunkCodec.getNowUtcIso()
        )
        if (!phoneOverride.isNullOrBlank()) {
            val stdOverride = ChunkCodec.standardizePhone(phoneOverride).ifBlank { phoneOverride.trim() }
            if (stdOverride.isNotBlank()) {
                assertPhoneAvailableForUser(stdOverride, excludeUid = userId)
                updates["phone"] = stdOverride
            }
        }

        val (orderType, monthsAndRole, detailsList) = extractOrderDetails(targetOrderRaw!!)
        val months = monthsAndRole.first
        val odRole = monthsAndRole.second
        var computedExpiry: String? = null

        if (normalizedNewStatus == "approved") {
            if (orderType == "membership") {
                val fsExpiry = data["expiryDate"]?.toString()?.takeIf { it.isNotBlank() && it != "null" }
                val userPhoneKey = ChunkCodec.phoneMatchKey(phoneOverride ?: data["phone"]?.toString())
                val userEmailLower = data["email"]?.toString()?.trim()?.lowercase()
                val cachedBestExpiry = loadCachedUsers()
                    .filter { u ->
                        u.uid == userId ||
                            (userPhoneKey.length >= 10 && ChunkCodec.phoneMatchKey(u.phone) == userPhoneKey) ||
                            (!userEmailLower.isNullOrBlank() && !userEmailLower.endsWith("@moviznow.com") && u.email.trim().lowercase() == userEmailLower)
                    }
                    .mapNotNull { it.expiryDate?.takeIf { exp -> exp.isNotBlank() && exp != "null" && (exp == "Lifetime" || !ChunkCodec.isUserExpired(exp)) } }
                    .maxByOrNull { exp -> if (exp == "Lifetime") "9999-12-31" else ChunkCodec.getExpiryDateInputValue(exp) }

                val curExpiry = listOfNotNull(fsExpiry, cachedBestExpiry)
                    .filter { it == "Lifetime" || !ChunkCodec.isUserExpired(it) }
                    .maxByOrNull { exp -> if (exp == "Lifetime") "9999-12-31" else ChunkCodec.getExpiryDateInputValue(exp) }
                    ?: fsExpiry

                val extendedFromCur = if (curExpiry == "Lifetime") "Lifetime" else ChunkCodec.extendExpiryIso(curExpiry, months)
                val defaultFromToday = ChunkCodec.extendExpiryIso(null, months)
                val normalizedOverride = ChunkCodec.normalizeExpiryForSave(expiryOverride)
                computedExpiry = if (normalizedOverride != null && normalizedOverride != defaultFromToday) {
                    normalizedOverride
                } else {
                    extendedFromCur
                }
                val targetRole = odRole
                    ?: (targetOrderRaw!!["role"] ?: targetOrderRaw!!["planRole"])?.toString()
                        ?.takeIf { it == "vip" || it == "basic" }
                    ?: data["role"]?.toString()?.takeIf { it == "vip" || it == "basic" }
                    ?: "vip"

                updates["expiryDate"] = computedExpiry
                updates["status"] = "active"
                updates["role"] = targetRole
                updates["exN"] = FieldValue.delete()
                updates["expiryNoticeSent"] = FieldValue.delete()
                updates["expiryNoticeSentDate"] = FieldValue.delete()
                updates["lastExpiryNoticeFor"] = FieldValue.delete()
                updates["lastExpiryNoticeSentAt"] = FieldValue.delete()
            } else if (orderType == "content") {
                val existingAssigned = (data["assignedContent"] as? List<*>)?.mapNotNull { it?.toString() }?.toMutableSet() ?: mutableSetOf()
                existingAssigned.addAll(detailsList)
                updates["assignedContent"] = existingAssigned.toList()
                val curRole = data["role"]?.toString()?.trim()?.lowercase() ?: ""
                val curStatus = data["status"]?.toString()?.trim()?.lowercase() ?: ""
                if (curRole == "user" && curStatus == "pending") {
                    updates["role"] = "selected_content"
                    updates["status"] = "active"
                }
            }

            // Create corresponding Income entry (matching Web OrdersManagement.tsx)
            val amt = ((targetOrderRaw!!["amnt"] ?: targetOrderRaw!!["amt"] ?: targetOrderRaw!!["amount"]) as? Number)?.toDouble() ?: 0.0
            if (amt > 0.0) {
                runCatching {
                    val existingIncome = fetchIncomeRecords()
                    val recId = "inc_ord_$orderId"
                    if (existingIncome.none { it.id == recId }) {
                        val uName = data["displayName"]?.toString()?.ifBlank { data["email"]?.toString() } ?: "User"
                        val planDesc = if (orderType == "membership") {
                            detailsList.firstOrNull() ?: "Membership"
                        } else {
                            "Content (${detailsList.size})"
                        }
                        val newRec = IncomeRecord(
                            id = recId,
                            userId = userId,
                            userName = uName,
                            amount = amt,
                            description = "Order #$orderId ($planDesc)",
                            date = ChunkCodec.getNowUtcIso()
                        )
                        saveIncomeRecords(listOf(newRec) + existingIncome)
                    }
                }
            }
        }

        userRef.set(updates, SetOptions.merge()).await()
        mergeUserIntoRawCache(userId, data + updates)

        // Delete receipt image from private Cloudflare R2 storage after leaving pending
        if (normalizedNewStatus != "pending") {
            val idToken = runCatching { auth.currentUser?.getIdToken(false)?.await()?.token }.getOrNull()
            if (!idToken.isNullOrBlank()) {
                runCatching { ApiClient.deleteOrderScreenshot(orderId, idToken) }
            }
        }

        val finalPhone = updates["phone"]?.toString() ?: data["phone"]?.toString()
        if (normalizedNewStatus == "approved" && !finalPhone.isNullOrBlank()) {
            runCatching { toggleWhitelistPhone(finalPhone, userId, true) }
        }

        var notifyWarning: String? = null
        if (normalizedNewStatus == "approved" || normalizedNewStatus == "declined") {
            val emailExpiry = if (normalizedNewStatus == "approved" && orderType.equals("membership", ignoreCase = true)) {
                computedExpiry ?: data["expiryDate"]?.toString()
            } else {
                null
            }
            val resolvedEmail = data["email"]?.toString()?.trim()?.takeIf { it.isNotBlank() && !it.endsWith("@moviznow.com") }
            val resolvedName = data["displayName"]?.toString()?.trim()?.takeIf { it.isNotBlank() }
            val cachedSmtp = runCatching {
                LocalAdminCache.loadAppSettingsRaw()?.let { parseAppSettingsFromData(it).emailSettings }
            }.getOrNull()
            val notifyRes = ApiClient.notifyOrderApproved(
                userId = userId,
                orderId = orderId,
                orderType = orderType,
                newExpiryDate = emailExpiry,
                orderStatus = normalizedNewStatus,
                userEmail = resolvedEmail,
                userDisplayName = resolvedName,
                smtpSettings = cachedSmtp
            )
            notifyWarning = extractOrderNotifyWarning(notifyRes)
        }

        return OrderStatusUpdateResult(
            updatedRole = updates["role"]?.toString() ?: data["role"]?.toString(),
            updatedStatus = updates["status"]?.toString() ?: data["status"]?.toString(),
            updatedExpiryDate = computedExpiry ?: data["expiryDate"]?.toString(),
            updatedPhone = finalPhone,
            notificationWarning = notifyWarning
        )
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun updateOrderEditedOnUser(
        userId: String,
        orderId: String,
        amount: Double,
        trxId: String?,
        senderBank: String?,
        months: Int,
        status: String
    ): String? {
        val userRef = db.collection("users").document(userId)
        val snap = userRef.get().await()
        val data = snap.data ?: throw Exception("User not found")
        val rawOrders = (data["orders"] as? List<*>)?.mapNotNull { (it as? Map<String, Any?>)?.toMutableMap() } ?: emptyList()
        var prevOrderStatus: String? = null
        var editedOrderType = "membership"
        val updatedOrders = rawOrders.map { o ->
            if (o["id"]?.toString() == orderId) {
                val existingStatus = (o["st"] ?: o["status"])?.toString()?.trim()?.lowercase()
                prevOrderStatus = existingStatus
                val (parsedType, _, _) = extractOrderDetails(o)
                editedOrderType = parsedType
                if (existingStatus == "cancelled" && status.trim().equals("approved", ignoreCase = true)) {
                    throw IllegalStateException("Order #$orderId was cancelled by the user and cannot be approved.")
                }
                o["amnt"] = amount
                o.remove("amt")
                o.remove("amount")
                o["st"] = status
                o.remove("status")
                if (editedOrderType == "membership") {
                    val existingOd = o["od"]?.toString()?.lowercase(Locale.US).orEmpty()
                    val rolePrefix = when {
                        existingOd.startsWith("basic") -> "basic"
                        (o["role"] ?: o["planRole"])?.toString()?.equals("basic", ignoreCase = true) == true -> "basic"
                        else -> "vip"
                    }
                    o["od"] = if (months >= 120) "${rolePrefix}L" else "$rolePrefix$months"
                }
                val b = senderBank?.trim().orEmpty()
                val t = trxId?.trim().orEmpty()
                val combinedBnkid = when {
                    b.isNotBlank() && t.isNotBlank() -> "$b: $t"
                    b.isNotBlank() -> b
                    t.isNotBlank() -> ": $t"
                    else -> null
                }
                if (combinedBnkid != null) o["bnkid"] = combinedBnkid else o.remove("bnkid")
                o.remove("trx")
                o.remove("trxId")
                o.remove("bank")
                o.remove("senderBank")
                o.remove("acc")
                o.remove("accountTitle")
                o.remove("acc4")
                o.remove("accountNumberLast4")
                o.remove("dt")
                o.remove("pdt")
                o.remove("paymentDateTime")
                if (status != "pending") {
                    o["scrnsht"] = "no"
                    o.remove("ps")
                    o.remove("paymentScreenshotUrl")
                }
                toMinimalOrderMap(o)
            } else toMinimalOrderMap(o)
        }
        val orderEditNowUtc = ChunkCodec.getNowUtcIso()
        val editUpdates = mapOf("orders" to updatedOrders, "updatedAt" to orderEditNowUtc)
        userRef.set(
            editUpdates,
            SetOptions.merge()
        ).await()
        mergeUserIntoRawCache(userId, data + editUpdates)
        if (status != "pending") {
            val idToken = runCatching { auth.currentUser?.getIdToken(false)?.await()?.token }.getOrNull()
            if (!idToken.isNullOrBlank()) {
                runCatching { ApiClient.deleteOrderScreenshot(orderId, idToken) }
            }
        }
        val normNext = status.trim().lowercase()
        var notifyWarning: String? = null
        if ((normNext == "approved" || normNext == "declined") && normNext != prevOrderStatus) {
            val resolvedEmail = data["email"]?.toString()?.trim()?.takeIf { it.isNotBlank() && !it.endsWith("@moviznow.com") }
            val resolvedName = data["displayName"]?.toString()?.trim()?.takeIf { it.isNotBlank() }
            val cachedSmtp = runCatching {
                LocalAdminCache.loadAppSettingsRaw()?.let { parseAppSettingsFromData(it).emailSettings }
            }.getOrNull()
            val notifyRes = ApiClient.notifyOrderApproved(
                userId = userId,
                orderId = orderId,
                orderType = editedOrderType,
                newExpiryDate = if (normNext == "approved") data["expiryDate"]?.toString() else null,
                orderStatus = normNext,
                userEmail = resolvedEmail,
                userDisplayName = resolvedName,
                smtpSettings = cachedSmtp
            )
            notifyWarning = extractOrderNotifyWarning(notifyRes)
        }
        return notifyWarning
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun deleteOrderOnUser(userId: String, orderId: String, isPlayOrder: Boolean = false) {
        val userRef = db.collection("users").document(userId)
        val snap = userRef.get().await()
        val data = snap.data ?: throw Exception("User not found")
        val rawPlaySub = ChunkCodec.normalizePlaySubMap(data["playSub"])
        val playOrderId = ChunkCodec.getPlaySubOrderId(rawPlaySub)
        val playLoid = (rawPlaySub?.get("loid") ?: rawPlaySub?.get("latestOrderId"))?.toString()?.trim().orEmpty()
        val matchesPlaySub = isPlayOrder || (playOrderId != null && playOrderId == orderId)

        val rawOrders = (data["orders"] as? List<*>)?.mapNotNull { (it as? Map<String, Any?>)?.toMutableMap() } ?: emptyList()
        val removedOrder = rawOrders.firstOrNull { it["id"]?.toString() == orderId }
        val filtered = rawOrders.filterNot { o ->
            val oid = o["id"]?.toString()?.trim().orEmpty()
            oid == orderId || (matchesPlaySub && playLoid.isNotBlank() && (oid == "GP_$playLoid" || oid == playLoid))
        }.map { toMinimalOrderMap(it) }

        val orderDeleteNowUtc = ChunkCodec.getNowUtcIso()
        val deleteOrderUpdates = mutableMapOf<String, Any>(
            "updatedAt" to orderDeleteNowUtc
        )
        if (matchesPlaySub) {
            deleteOrderUpdates["playSub"] = FieldValue.delete()
            if (filtered.size != rawOrders.size) {
                deleteOrderUpdates["orders"] = filtered
            }
        } else {
            deleteOrderUpdates["orders"] = filtered
        }

        userRef.set(
            deleteOrderUpdates,
            SetOptions.merge()
        ).await()

        val cachedMerged = data.toMutableMap().apply {
            put("updatedAt", orderDeleteNowUtc)
            if (matchesPlaySub) {
                remove("playSub")
                if (filtered.size != rawOrders.size) put("orders", filtered)
            } else {
                put("orders", filtered)
            }
        }
        mergeUserIntoRawCache(userId, cachedMerged)
        if (!matchesPlaySub && removedOrder != null && (removedOrder["scrnsht"]?.toString() == "yes" || removedOrder["ps"] != null || removedOrder["paymentScreenshotUrl"] != null)) {
            val idToken = runCatching { auth.currentUser?.getIdToken(false)?.await()?.token }.getOrNull()
            if (!idToken.isNullOrBlank()) {
                runCatching { ApiClient.deleteOrderScreenshot(orderId, idToken) }
            }
        }
    }

    // ==================== CONTENT CHUNKS & DELTA REFRESH ENGINE ====================

    data class DeltaCatalogResult(
        val content: List<ContentItem>,
        val genres: List<Genre>,
        val languages: List<Language>,
        val qualities: List<Quality>,
        val collections: List<AppCollection>,
        val fromCache: Boolean,
        val fetchedChunks: Int
    )

    @Suppress("UNCHECKED_CAST")
    suspend fun deltaRefreshCatalog(
        manual: Boolean = false,
        forceFull: Boolean = false,
        cacheOnly: Boolean = false
    ): DeltaCatalogResult = withContext(Dispatchers.IO) {
        val cachedChunks = LocalAdminCache.loadCatalogChunks()
        val cachedGenres = LocalAdminCache.loadGenres()
        val cachedLangs = LocalAdminCache.loadLanguages()
        val cachedQuals = LocalAdminCache.loadQualities()
        val cachedCols = LocalAdminCache.loadCollections()
        val localMeta = LocalAdminCache.loadChunkMetaVersions()
        val now = System.currentTimeMillis()

        val hasLocalData = cachedChunks.isNotEmpty()
        if (cacheOnly || (!manual && !forceFull && hasLocalData)) {
            return@withContext DeltaCatalogResult(
                content = expandCachedChunks(cachedChunks),
                genres = cachedGenres,
                languages = cachedLangs,
                qualities = cachedQuals,
                collections = cachedCols,
                fromCache = true,
                fetchedChunks = 0
            )
        }

        val serverSource = if (manual || forceFull) Source.SERVER else Source.DEFAULT
        val serverMeta = runCatching {
            db.collection("chunk_meta").document("versions").get(serverSource).await().data
        }.getOrElse {
            runCatching { db.collection("chunk_meta").document("versions").get().await().data }.getOrNull()
        } ?: emptyMap()
        var fetchedCount = 0

        // 1. Check Metadata (genres, languages, qualities) in content_chunks/metadata + legacy fallback
        val srvMetaVer = ChunkCodec.parseVersionTime(serverMeta["metadata"])
        val locMetaVer = ChunkCodec.parseVersionTime(localMeta["metadata"])
        val needMeta = forceFull || (cachedGenres.isEmpty() && cachedLangs.isEmpty() && cachedQuals.isEmpty()) ||
            srvMetaVer == 0L || srvMetaVer > locMetaVer

        val finalGenres: List<Genre>
        val finalLangs: List<Language>
        val finalQuals: List<Quality>
        if (needMeta) {
            val metaTuple = fetchTaxonomyFromMetadataOrLegacy(forceNetwork = manual || forceFull)
            finalGenres = metaTuple.first
            finalLangs = metaTuple.second
            finalQuals = metaTuple.third
            LocalAdminCache.saveGenres(finalGenres)
            LocalAdminCache.saveLanguages(finalLangs)
            LocalAdminCache.saveQualities(finalQuals)
            fetchedCount++
        } else {
            finalGenres = cachedGenres
            finalLangs = cachedLangs
            finalQuals = cachedQuals
        }

        // 2. Check Collections (collection_chunks)
        val srvColVer = maxOf(
            ChunkCodec.parseVersionTime(serverMeta["collections"]),
            ChunkCodec.parseVersionTime(serverMeta["collections_version"])
        )
        val locColVer = maxOf(
            ChunkCodec.parseVersionTime(localMeta["collections"]),
            ChunkCodec.parseVersionTime(localMeta["collections_version"])
        )
        val needCols = forceFull || cachedCols.isEmpty() || srvColVer == 0L || srvColVer > locColVer
        val finalCols = if (needCols) {
            fetchedCount++
            fetchCollections(forceNetwork = manual || forceFull).also { LocalAdminCache.saveCollections(it) }
        } else {
            cachedCols
        }

        // 3. Check Content Chunks (canonical movie_chunk_* and series_chunk_*)
        val serverChunkKeys = serverMeta.keys.filter { it.startsWith("movie_chunk_") || it.startsWith("series_chunk_") }
        if (forceFull || cachedChunks.isEmpty() || serverChunkKeys.isEmpty()) {
            val snap = runCatching {
                db.collection("content_chunks").get(serverSource).await()
            }.getOrElse {
                db.collection("content_chunks").get().await()
            }
            cachedChunks.clear()
            for (doc in snap.documents) {
                if (doc.id == "metadata") continue
                if (!doc.id.startsWith("movie_chunk_") && !doc.id.startsWith("series_chunk_") && cachedChunks.isNotEmpty()) continue
                val itemsMap = doc.data?.get("items") as? Map<String, Any?> ?: continue
                val typedMap = mutableMapOf<String, Map<String, Any?>>()
                itemsMap.forEach { (itemId, rawVal) ->
                    val m = rawVal as? Map<String, Any?>
                    if (m != null) typedMap[itemId] = m
                }
                cachedChunks[doc.id] = typedMap
                fetchedCount++
            }
        } else {
            // Remove locally cached chunks removed from server
            val serverSet = serverChunkKeys.toSet()
            val removedKeys = cachedChunks.keys.filterNot { serverSet.contains(it) }
            removedKeys.forEach { cachedChunks.remove(it) }

            // Fetch ONLY dirty/missing chunks from server
            for (cid in serverChunkKeys) {
                val srvTime = ChunkCodec.parseVersionTime(serverMeta[cid])
                val locTime = ChunkCodec.parseVersionTime(localMeta[cid])
                if (!cachedChunks.containsKey(cid) || srvTime == 0L || srvTime > locTime) {
                    val docSnap = runCatching {
                        db.collection("content_chunks").document(cid).get(serverSource).await()
                    }.getOrElse {
                        db.collection("content_chunks").document(cid).get().await()
                    }
                    val itemsMap = docSnap.data?.get("items") as? Map<String, Any?> ?: emptyMap()
                    val typedMap = mutableMapOf<String, Map<String, Any?>>()
                    itemsMap.forEach { (itemId, rawVal) ->
                        val m = rawVal as? Map<String, Any?>
                        if (m != null) typedMap[itemId] = m
                    }
                    cachedChunks[cid] = typedMap
                    fetchedCount++
                }
            }
        }

        if (serverMeta.isNotEmpty()) {
            serverMeta.forEach { (k, v) ->
                if (k != "users" && !k.startsWith("users.")) {
                    localMeta[k] = v
                }
            }
            LocalAdminCache.saveChunkMetaVersions(localMeta)
        }
        LocalAdminCache.saveCatalogChunks(cachedChunks)
        LocalAdminCache.lastCatalogRefreshAt = now

        DeltaCatalogResult(
            content = expandCachedChunks(cachedChunks),
            genres = finalGenres,
            languages = finalLangs,
            qualities = finalQuals,
            collections = finalCols,
            fromCache = false,
            fetchedChunks = fetchedCount
        )
    }

    private fun expandCachedChunks(chunks: Map<String, Map<String, Map<String, Any?>>>): List<ContentItem> {
        val list = mutableListOf<ContentItem>()
        chunks.forEach { (chunkId, itemsMap) ->
            itemsMap.forEach { (itemId, itemMap) ->
                list.add(ChunkCodec.expandContent(itemId, itemMap, chunkId))
            }
        }
        return list.sortedWith(
            compareByDescending<ContentItem> { it.order }
                .thenByDescending { it.createdAt }
        )
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun fetchAllContent(): List<ContentItem> {
        return deltaRefreshCatalog(manual = true, forceFull = true).content
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun saveContentItem(item: ContentItem): ContentItem {
        val finalId = item.id.ifBlank {
            "${if (item.type == "series") "ser" else "mov"}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
        }
        val prefix = if (item.type == "series") "series_chunk_" else "movie_chunk_"
        val maxCap = if (item.type == "series") ChunkCodec.CONTENT_CHUNK_SERIES_SIZE else ChunkCodec.CONTENT_CHUNK_MOVIE_SIZE

        val chunksSnap = db.collection("content_chunks").get().await()
        var targetDocId: String? = null
        var currentCount = 0

        // Check if item already exists in a chunk document (including any legacy doc IDs)
        val explicitCandidate = item.chunkId?.removePrefix("content_chunk_")
        if (!explicitCandidate.isNullOrBlank()) {
            val exact = chunksSnap.documents.firstOrNull {
                it.id == explicitCandidate || it.id == "content_chunk_$explicitCandidate"
            }
            if (exact != null) {
                targetDocId = exact.id
                currentCount = (exact.get("items") as? Map<*, *>)?.size ?: 0
            }
        }
        if (targetDocId == null) {
            val foundDoc = chunksSnap.documents.firstOrNull { d ->
                (d.get("items") as? Map<*, *>)?.containsKey(finalId) == true
            }
            if (foundDoc != null) {
                targetDocId = foundDoc.id
                currentCount = (foundDoc.get("items") as? Map<*, *>)?.size ?: 0
            }
        }
        if (targetDocId == null) {
            val matching = chunksSnap.documents
                .filter { it.id.startsWith(prefix) }
                .sortedBy { it.id.removePrefix(prefix).toIntOrNull() ?: 9999 }
            val available = matching.lastOrNull { d ->
                ((d.get("items") as? Map<*, *>)?.size ?: 0) < maxCap
            }
            if (available != null) {
                targetDocId = available.id
                currentCount = ((available.get("items") as? Map<*, *>)?.size ?: 0) + 1
            } else {
                val nextIdx = (matching.maxOfOrNull { it.id.removePrefix(prefix).toIntOrNull() ?: -1 } ?: -1) + 1
                targetDocId = "$prefix$nextIdx"
                currentCount = 1
            }
        }

        val resolvedDocId = targetDocId!!
        val updatedItem = item.copy(
            id = finalId,
            chunkId = resolvedDocId.removePrefix("content_chunk_"),
            createdAt = item.createdAt.ifBlank { ChunkCodec.getNowUtcIso() },
            updatedAt = ChunkCodec.getNowUtcIso()
        )
        val minified = ChunkCodec.minifyContent(updatedItem)

        db.collection("content_chunks").document(resolvedDocId).set(
            mapOf("items" to mapOf(finalId to minified)),
            SetOptions.merge()
        ).await()

        db.collection("chunk_meta").document("versions").set(
            mapOf(
                resolvedDocId to mapOf("updatedAt" to ChunkCodec.getNowUtcIso(), "count" to currentCount)
            ),
            SetOptions.merge()
        ).await()

        return updatedItem
    }

    suspend fun saveContentItemsBatch(items: List<ContentItem>): List<ContentItem> {
        if (items.isEmpty()) return emptyList()
        val saved = mutableListOf<ContentItem>()
        for (item in items) {
            saved.add(saveContentItem(item))
        }
        return saved
    }

    suspend fun deleteContentItem(item: ContentItem) {
        val snap = db.collection("content_chunks").get().await()
        val matchingDoc = snap.documents.firstOrNull { d ->
            val map = d.get("items") as? Map<*, *>
            map?.containsKey(item.id) == true
        } ?: item.chunkId?.let { cid ->
            snap.documents.firstOrNull { it.id == cid || it.id == "content_chunk_$cid" }
        } ?: return

        val currentCount = ((matchingDoc.get("items") as? Map<*, *>)?.size ?: 1).coerceAtLeast(1) - 1
        db.collection("content_chunks").document(matchingDoc.id)
            .update("items.${item.id}", FieldValue.delete())
            .await()

        db.collection("chunk_meta").document("versions").set(
            mapOf(
                matchingDoc.id to mapOf("updatedAt" to ChunkCodec.getNowUtcIso(), "count" to currentCount)
            ),
            SetOptions.merge()
        ).await()
    }

    suspend fun updateLinkInContent(
        content: ContentItem,
        listType: String,
        seasonIndex: Int?,
        episodeIndex: Int?,
        linkIndex: Int,
        replacement: LinkDef? // null means delete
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

    // ==================== TAXONOMY (content_chunks/metadata + legacy fallback) & COLLECTIONS ====================

    @Suppress("UNCHECKED_CAST")
    suspend fun fetchTaxonomyFromMetadataOrLegacy(forceNetwork: Boolean = false): Triple<List<Genre>, List<Language>, List<Quality>> {
        val source = if (forceNetwork) Source.SERVER else Source.DEFAULT
        val metaDoc = runCatching { db.collection("content_chunks").document("metadata").get(source).await() }
            .getOrElse { runCatching { db.collection("content_chunks").document("metadata").get().await() }.getOrNull() }
        val metaData = metaDoc?.data
        var genresList = (metaData?.get("genres") as? List<*>)?.mapIndexedNotNull { idx, raw ->
            val m = raw as? Map<*, *> ?: return@mapIndexedNotNull null
            Genre(
                id = m["id"]?.toString().orEmpty(),
                name = m["name"]?.toString().orEmpty(),
                order = (m["order"] as? Number)?.toInt() ?: (idx + 1)
            )
        }?.sortedBy { it.order }.orEmpty()

        var langsList = (metaData?.get("languages") as? List<*>)?.mapIndexedNotNull { idx, raw ->
            val m = raw as? Map<*, *> ?: return@mapIndexedNotNull null
            Language(
                id = m["id"]?.toString().orEmpty(),
                name = m["name"]?.toString().orEmpty(),
                order = (m["order"] as? Number)?.toInt() ?: (idx + 1)
            )
        }?.sortedBy { it.order }.orEmpty()

        var qualsList = (metaData?.get("qualities") as? List<*>)?.mapIndexedNotNull { idx, raw ->
            val m = raw as? Map<*, *> ?: return@mapIndexedNotNull null
            Quality(
                id = m["id"]?.toString().orEmpty(),
                name = m["name"]?.toString().orEmpty(),
                color = m["color"]?.toString()?.takeIf { it.isNotBlank() && it != "null" },
                order = (m["order"] as? Number)?.toInt() ?: (idx + 1)
            )
        }?.sortedBy { it.order }.orEmpty()

        if (genresList.isEmpty()) genresList = fetchGenres(forceNetwork)
        if (langsList.isEmpty()) langsList = fetchLanguages(forceNetwork)
        if (qualsList.isEmpty()) qualsList = fetchQualities(forceNetwork)
        return Triple(genresList, langsList, qualsList)
    }

    suspend fun fetchGenres(forceNetwork: Boolean = false): List<Genre> {
        val source = if (forceNetwork) Source.SERVER else Source.DEFAULT
        val snap = runCatching { db.collection("genres").get(source).await() }
            .getOrElse { db.collection("genres").get().await() }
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

    suspend fun fetchLanguages(forceNetwork: Boolean = false): List<Language> {
        val source = if (forceNetwork) Source.SERVER else Source.DEFAULT
        val snap = runCatching { db.collection("languages").get(source).await() }
            .getOrElse { db.collection("languages").get().await() }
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

    suspend fun fetchQualities(forceNetwork: Boolean = false): List<Quality> {
        val source = if (forceNetwork) Source.SERVER else Source.DEFAULT
        val snap = runCatching { db.collection("qualities").get(source).await() }
            .getOrElse { db.collection("qualities").get().await() }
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
    suspend fun fetchCollections(forceNetwork: Boolean = false): List<AppCollection> {
        val source = if (forceNetwork) Source.SERVER else Source.DEFAULT
        val snap = runCatching { db.collection("collection_chunks").get(source).await() }
            .getOrElse { db.collection("collection_chunks").get().await() }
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
        val currentMeta = runCatching { fetchChunkMetaRaw() }.getOrDefault(emptyMap())
        val utcVer = ChunkCodec.getNewerUtcIso(currentMeta["collections"])
        val id = col.id.ifBlank { "col_${System.currentTimeMillis()}" }
        val payload = mapOf(
            "id" to id,
            "title" to col.title,
            "description" to (col.description ?: ""),
            "contentIds" to col.contentIds,
            "order" to col.order,
            "createdAt" to col.createdAt.ifBlank { utcVer },
            "updatedAt" to utcVer
        )
        val colDocRef = db.collection("collection_chunks").document("collection_chunk_0")
        val existingSnap = runCatching { colDocRef.get().await() }.getOrNull()
        val existingItems = (existingSnap?.data?.get("items") as? Map<*, *>)?.toMutableMap() ?: mutableMapOf()
        existingItems[id] = payload
        colDocRef.set(
            mapOf("items" to mapOf(id to payload), "updatedAt" to utcVer),
            SetOptions.merge()
        ).await()
        db.collection("chunk_meta").document("versions").set(
            mapOf(
                "collections" to mapOf(
                    "updatedAt" to utcVer,
                    "latestChunkId" to "collection_chunk_0",
                    "count" to existingItems.size
                ),
                "collections_version" to System.currentTimeMillis()
            ),
            SetOptions.merge()
        ).await()
    }

    suspend fun saveCollectionsOrder(reordered: List<AppCollection>) {
        val currentMeta = runCatching { fetchChunkMetaRaw() }.getOrDefault(emptyMap())
        val utcVer = ChunkCodec.getNewerUtcIso(currentMeta["collections"])
        val itemsMap = mutableMapOf<String, Any>()
        reordered.forEachIndexed { idx, col ->
            val orderVal = idx + 1
            itemsMap[col.id] = mapOf(
                "id" to col.id,
                "title" to col.title,
                "description" to (col.description ?: ""),
                "contentIds" to col.contentIds,
                "order" to orderVal,
                "createdAt" to col.createdAt.ifBlank { utcVer },
                "updatedAt" to utcVer
            )
        }
        db.collection("collection_chunks").document("collection_chunk_0").set(
            mapOf("items" to itemsMap, "updatedAt" to utcVer),
            SetOptions.merge()
        ).await()
        db.collection("chunk_meta").document("versions").set(
            mapOf(
                "collections" to mapOf(
                    "updatedAt" to utcVer,
                    "latestChunkId" to "collection_chunk_0",
                    "count" to itemsMap.size
                ),
                "collections_version" to System.currentTimeMillis()
            ),
            SetOptions.merge()
        ).await()
    }

    suspend fun deleteCollection(id: String) {
        val currentMeta = runCatching { fetchChunkMetaRaw() }.getOrDefault(emptyMap())
        val utcVer = ChunkCodec.getNewerUtcIso(currentMeta["collections"])
        val snap = db.collection("collection_chunks").get().await()
        var remainingCount = 0
        for (doc in snap.documents) {
            val items = doc.data?.get("items") as? Map<*, *> ?: continue
            if (items.containsKey(id)) {
                db.collection("collection_chunks").document(doc.id).update(
                    mapOf(
                        "items.$id" to FieldValue.delete(),
                        "updatedAt" to utcVer
                    )
                ).await()
                remainingCount += (items.size - 1).coerceAtLeast(0)
            } else {
                remainingCount += items.size
            }
        }
        db.collection("chunk_meta").document("versions").set(
            mapOf(
                "collections" to mapOf(
                    "updatedAt" to utcVer,
                    "latestChunkId" to "collection_chunk_0",
                    "count" to remainingCount
                ),
                "collections_version" to System.currentTimeMillis()
            ),
            SetOptions.merge()
        ).await()
    }

    /**
     * Web Admin parity batch commit (AdminContentContext.finalizeChanges):
     * - Rebalances all movies into movie_chunk_0..N (500 max) and series into series_chunk_0..N (200 max)
     * - Deletes obsolete chunk docs if chunk count shrank
     * - Writes content_chunks/metadata + syncs legacy genres/languages/qualities collections
     * - Writes collection_chunks/collection_chunk_0 + cleans legacy collection docs
     * - Updates chunk_meta/versions with strictly monotonic PKT timestamps & updates LocalAdminCache
     */
    suspend fun commitPendingContentAndTaxonomyBatch(
        allContent: List<ContentItem>,
        genres: List<Genre>,
        languages: List<Language>,
        qualities: List<Quality>,
        collections: List<AppCollection>,
        commitContent: Boolean,
        commitTaxonomy: Boolean,
        commitCollections: Boolean,
        deletedGenreIds: Set<String> = emptySet(),
        deletedLanguageIds: Set<String> = emptySet(),
        deletedQualityIds: Set<String> = emptySet()
    ): List<ContentItem> {
        val currentMeta = runCatching { fetchChunkMetaRaw() }.getOrDefault(emptyMap()).toMutableMap()
        val metaUpdates = mutableMapOf<String, Any>()
        var batch = db.batch()
        var opCount = 0

        suspend fun flushIfNeeded() {
            if (opCount >= 440) {
                batch.commit().await()
                batch = db.batch()
                opCount = 0
            }
        }

        val finalContentOut = mutableListOf<ContentItem>()
        val nextCachedChunks = LocalAdminCache.loadCatalogChunks()

        if (commitContent) {
            val sorted = allContent
                .sortedWith(
                    compareByDescending<ContentItem> { it.order }
                        .thenByDescending { it.createdAt }
                )
                .distinctBy { it.id }
            val (series, movies) = sorted.partition { CatalogSyncPayloadBuilder.isSeriesItem(it) }

            val newChunkDocs = linkedMapOf<String, MutableMap<String, Map<String, Any>>>()
            movies.chunked(ChunkCodec.CONTENT_CHUNK_MOVIE_SIZE).forEachIndexed { idx, slice ->
                val cid = "movie_chunk_$idx"
                val map = linkedMapOf<String, Map<String, Any>>()
                slice.forEach { item ->
                    val withChunk = item.copy(type = "movie", chunkId = cid)
                    finalContentOut.add(withChunk)
                    map[withChunk.id] = CatalogSyncPayloadBuilder.minifyPreservingUpdatedAt(withChunk)
                }
                newChunkDocs[cid] = map
            }
            series.chunked(ChunkCodec.CONTENT_CHUNK_SERIES_SIZE).forEachIndexed { idx, slice ->
                val cid = "series_chunk_$idx"
                val map = linkedMapOf<String, Map<String, Any>>()
                slice.forEach { item ->
                    val withChunk = item.copy(type = "series", chunkId = cid)
                    finalContentOut.add(withChunk)
                    map[withChunk.id] = CatalogSyncPayloadBuilder.minifyPreservingUpdatedAt(withChunk)
                }
                newChunkDocs[cid] = map
            }

            // Determine existing server chunk docs so unused tail chunks or legacy chunks containing moved items are cleaned
            val existingDocs = db.collection("content_chunks").get().await().documents
            val existingChunkIds = existingDocs.map { it.id }
                .filter { it.startsWith("movie_chunk_") || it.startsWith("series_chunk_") || it.startsWith("content_chunk_") }

            newChunkDocs.forEach { (cid, itemsMap) ->
                flushIfNeeded()
                val nextUtc = ChunkCodec.getNewerUtcIso(currentMeta[cid])
                val docRef = db.collection("content_chunks").document(cid)
                batch.set(docRef, mapOf("items" to itemsMap, "updatedAt" to nextUtc))
                opCount++

                metaUpdates[cid] = mapOf("updatedAt" to nextUtc, "count" to itemsMap.size)
                nextCachedChunks[cid] = itemsMap.toMutableMap()
            }

            existingChunkIds.forEach { oldCid ->
                if (!newChunkDocs.containsKey(oldCid)) {
                    flushIfNeeded()
                    batch.delete(db.collection("content_chunks").document(oldCid))
                    opCount++
                    metaUpdates[oldCid] = FieldValue.delete()
                    nextCachedChunks.remove(oldCid)
                }
            }
            val nextGlobal = ChunkCodec.getNewerUtcIso(currentMeta["lastGlobalUpdate"])
            metaUpdates["lastGlobalUpdate"] = nextGlobal
        } else {
            finalContentOut.addAll(allContent)
        }

        if (commitTaxonomy) {
            val sortedGenres = genres.sortedBy { it.order }
            val sortedLanguages = languages.sortedBy { it.order }
            val sortedQualities = qualities.sortedBy { it.order }
            val serializedGenres = sortedGenres.mapIndexed { idx, g ->
                mapOf("id" to g.id, "name" to g.name, "order" to (idx + 1))
            }
            val serializedLangs = sortedLanguages.mapIndexed { idx, l ->
                mapOf("id" to l.id, "name" to l.name, "order" to (idx + 1))
            }
            val serializedQuals = sortedQualities.mapIndexed { idx, q ->
                buildMap<String, Any> {
                    put("id", q.id)
                    put("name", q.name)
                    put("order", idx + 1)
                    if (!q.color.isNullOrBlank()) put("color", q.color)
                }
            }

            val nextMetaUtc = ChunkCodec.getNewerUtcIso(currentMeta["metadata"])
            flushIfNeeded()
            batch.set(
                db.collection("content_chunks").document("metadata"),
                mapOf(
                    "genres" to serializedGenres,
                    "languages" to serializedLangs,
                    "qualities" to serializedQuals,
                    "updatedAt" to nextMetaUtc
                ),
                SetOptions.merge()
            )
            opCount++

            // Keep top-level taxonomy collections in sync too
            sortedGenres.forEachIndexed { idx, g ->
                flushIfNeeded()
                batch.set(db.collection("genres").document(g.id), mapOf("id" to g.id, "name" to g.name, "order" to (idx + 1)))
                opCount++
            }
            deletedGenreIds.forEach { gid ->
                flushIfNeeded()
                batch.delete(db.collection("genres").document(gid))
                opCount++
            }
            sortedLanguages.forEachIndexed { idx, l ->
                flushIfNeeded()
                batch.set(db.collection("languages").document(l.id), mapOf("id" to l.id, "name" to l.name, "order" to (idx + 1)))
                opCount++
            }
            deletedLanguageIds.forEach { lid ->
                flushIfNeeded()
                batch.delete(db.collection("languages").document(lid))
                opCount++
            }
            sortedQualities.forEachIndexed { idx, q ->
                flushIfNeeded()
                val qMap = mutableMapOf<String, Any>("id" to q.id, "name" to q.name, "order" to (idx + 1))
                if (!q.color.isNullOrBlank()) qMap["color"] = q.color
                batch.set(db.collection("qualities").document(q.id), qMap)
                opCount++
            }
            deletedQualityIds.forEach { qid ->
                flushIfNeeded()
                batch.delete(db.collection("qualities").document(qid))
                opCount++
            }

            metaUpdates["metadata"] = mapOf("updatedAt" to nextMetaUtc)
            val nowMetaMs = System.currentTimeMillis()
            metaUpdates["genres_version"] = nowMetaMs
            metaUpdates["languages_version"] = nowMetaMs
            metaUpdates["qualities_version"] = nowMetaMs
        }

        if (commitCollections) {
            val sortedCollections = collections.sortedBy { it.order }
            val colItemsMap = linkedMapOf<String, Map<String, Any>>()
            sortedCollections.forEachIndexed { idx, col ->
                val nowCol = ChunkCodec.getNowUtcIso()
                colItemsMap[col.id] = mapOf(
                    "id" to col.id,
                    "title" to col.title,
                    "description" to (col.description ?: ""),
                    "contentIds" to col.contentIds,
                    "order" to (idx + 1),
                    "createdAt" to col.createdAt.ifBlank { nowCol },
                    "updatedAt" to col.updatedAt.ifBlank { nowCol }
                )
            }
            val existingColDocs = db.collection("collection_chunks").get().await().documents
            existingColDocs.forEach { doc ->
                if (doc.id != "collection_chunk_0") {
                    flushIfNeeded()
                    batch.delete(db.collection("collection_chunks").document(doc.id))
                    opCount++
                }
            }
            val nextColUtc = ChunkCodec.getNewerUtcIso(currentMeta["collections"])
            flushIfNeeded()
            batch.set(
                db.collection("collection_chunks").document("collection_chunk_0"),
                mapOf("items" to colItemsMap, "updatedAt" to nextColUtc)
            )
            opCount++

            metaUpdates["collections"] = mapOf(
                "updatedAt" to nextColUtc,
                "latestChunkId" to "collection_chunk_0",
                "count" to sortedCollections.size
            )
            metaUpdates["collections_version"] = System.currentTimeMillis()
        }

        if (opCount > 0) {
            batch.commit().await()
        }
        if (metaUpdates.isNotEmpty()) {
            db.collection("chunk_meta").document("versions").set(metaUpdates, SetOptions.merge()).await()
            metaUpdates.forEach { (k, v) ->
                if (v == FieldValue.delete()) currentMeta.remove(k) else currentMeta[k] = v
            }
            LocalAdminCache.saveChunkMetaVersions(currentMeta)
        }

        if (commitContent) {
            LocalAdminCache.saveCatalogChunks(nextCachedChunks)
            LocalAdminCache.lastCatalogRefreshAt = System.currentTimeMillis()
            val sigs = linkedMapOf<String, String>()
            nextCachedChunks.forEach { (cid, itemsMap) ->
                sigs[cid] = CatalogSyncEngine.computeChunkPayloadDigest(LocalSyncCategory.CONTENT, itemsMap)
            }
            LocalAdminCache.saveSyncedFirestoreChunkSignatures(sigs)
        }
        if (commitTaxonomy) {
            LocalAdminCache.saveGenres(genres.sortedBy { it.order }.mapIndexed { idx, g -> g.copy(order = idx + 1) })
            LocalAdminCache.saveLanguages(languages.sortedBy { it.order }.mapIndexed { idx, l -> l.copy(order = idx + 1) })
            LocalAdminCache.saveQualities(qualities.sortedBy { it.order }.mapIndexed { idx, q -> q.copy(order = idx + 1) })
        }
        if (commitCollections) {
            LocalAdminCache.saveCollections(collections.sortedBy { it.order }.mapIndexed { idx, c -> c.copy(order = idx + 1) })
        }

        return finalContentOut.sortedWith(
            compareByDescending<ContentItem> { it.order }
                .thenByDescending { it.createdAt }
        )
    }

    // ==================== FIRESTORE LOCAL <-> REMOTE INSPECT / PULL / SELECTIVE PUSH ====================

    data class FirestorePullBundleResult(
        val pulledContentChunks: Map<String, CatalogSyncEngine.PulledContentResult>,
        val pulledMetadata: CatalogSyncEngine.PulledMetadataResult?,
        val pulledCollections: CatalogSyncEngine.PulledCollectionsResult?,
        val pulledSettings: CatalogSyncEngine.PulledSettingsResult?,
        val pulledKeys: Set<String>,
        val pulledCount: Int
    )

    data class FirestoreSelectivePushResult(
        val pushedCount: Int,
        val deletedCount: Int,
        val updatedRemoteVersions: Map<String, Any?>,
        val stagedDigests: Map<String, SavedRemoteSyncRecord>,
        val stagedLocalVersions: Map<String, String>,
        val syncedContentSignatures: Map<String, String>
    )

    suspend fun fetchFirestoreChunkMetaServer(): Map<String, Any?> = withContext(Dispatchers.IO) {
        val snap = runCatching {
            db.collection("chunk_meta").document("versions").get(Source.SERVER).await()
        }.getOrElse {
            db.collection("chunk_meta").document("versions").get().await()
        }
        snap.data ?: emptyMap()
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun fetchFirestoreDigestsForKeys(
        keysToVerify: List<FirestoreVerifyKey>,
        remoteVersions: Map<String, Any?>
    ): Map<String, RemoteTargetDigestEntry> = withContext(Dispatchers.IO) {
        if (keysToVerify.isEmpty()) return@withContext emptyMap()
        val out = linkedMapOf<String, RemoteTargetDigestEntry>()

        for (entry in keysToVerify) {
            when (entry.category) {
                LocalSyncCategory.CONTENT -> {
                    val snap = runCatching {
                        db.collection("content_chunks").document(entry.key).get(Source.SERVER).await()
                    }.getOrElse {
                        runCatching { db.collection("content_chunks").document(entry.key).get().await() }.getOrNull()
                    }
                    if (snap != null && snap.exists()) {
                        val itemsMap = (snap.data?.get("items") as? Map<String, Any?>) ?: emptyMap()
                        val digest = CatalogSyncEngine.computeChunkPayloadDigest(LocalSyncCategory.CONTENT, itemsMap)
                        out[entry.key] = RemoteTargetDigestEntry(
                            digest = digest,
                            updatedAt = CatalogSyncEngine.extractVersionString(remoteVersions[entry.key]),
                            count = itemsMap.size
                        )
                    }
                }

                LocalSyncCategory.METADATA -> {
                    val snap = runCatching {
                        db.collection("content_chunks").document("metadata").get(Source.SERVER).await()
                    }.getOrElse {
                        runCatching { db.collection("content_chunks").document("metadata").get().await() }.getOrNull()
                    }
                    if (snap != null && snap.exists()) {
                        val data = snap.data ?: emptyMap()
                        val digest = CatalogSyncEngine.computeChunkPayloadDigest(LocalSyncCategory.METADATA, data)
                        out["metadata"] = RemoteTargetDigestEntry(
                            digest = digest,
                            updatedAt = CatalogSyncEngine.extractVersionString(remoteVersions["metadata"])
                        )
                    }
                }

                LocalSyncCategory.COLLECTIONS -> {
                    val chunkIds = CatalogSyncEngine.enumerateCollectionChunkIds(entry.remoteLatestChunkId)
                    val mergedItems = linkedMapOf<String, Any?>()
                    for (colChunkId in chunkIds) {
                        val snap = runCatching {
                            db.collection("collection_chunks").document(colChunkId).get(Source.SERVER).await()
                        }.getOrElse {
                            runCatching { db.collection("collection_chunks").document(colChunkId).get().await() }.getOrNull()
                        }
                        if (snap != null && snap.exists()) {
                            val items = snap.data?.get("items") as? Map<String, Any?>
                            if (items != null) mergedItems.putAll(items)
                        }
                    }
                    if (mergedItems.isNotEmpty() || remoteVersions.containsKey("collections")) {
                        val digest = CatalogSyncEngine.computeChunkPayloadDigest(LocalSyncCategory.COLLECTIONS, mergedItems)
                        out["collections"] = RemoteTargetDigestEntry(
                            digest = digest,
                            updatedAt = CatalogSyncEngine.extractVersionString(remoteVersions["collections"] ?: remoteVersions["Collections"]),
                            count = mergedItems.size,
                            latestChunkId = entry.remoteLatestChunkId ?: "collection_chunk_0"
                        )
                    }
                }

                LocalSyncCategory.SETTINGS -> {
                    val pubSnap = runCatching {
                        db.collection("settings").document("app_settings").get(Source.SERVER).await()
                    }.getOrElse {
                        runCatching { db.collection("settings").document("app_settings").get().await() }.getOrNull()
                    }
                    val admSnap = runCatching {
                        db.collection("settings").document("admin_settings").get(Source.SERVER).await()
                    }.getOrNull()
                    val merged = linkedMapOf<String, Any?>()
                    pubSnap?.data?.let { merged.putAll(it) }
                    admSnap?.data?.let { merged.putAll(it) }
                    if (merged.isNotEmpty()) {
                        val digest = CatalogSyncEngine.computeFullAppSettingsDigest(merged)
                        val upd = CatalogSyncEngine.extractVersionString(
                            remoteVersions["settings"] ?: merged["updatedAt"] ?: merged["adminUpdatedAt"]
                        )
                        out["settings"] = RemoteTargetDigestEntry(digest = digest, updatedAt = upd)
                    }
                }

                LocalSyncCategory.REVIEWS, LocalSyncCategory.PLAYSTORE -> Unit
            }
        }
        out
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun pullFirestoreDiffItems(
        itemsToPull: List<LocalRemoteDiffItem>,
        remoteVersions: Map<String, Any?>,
        existingRawSettings: Map<String, Any?>
    ): FirestorePullBundleResult = withContext(Dispatchers.IO) {
        val pulledContent = linkedMapOf<String, CatalogSyncEngine.PulledContentResult>()
        var pulledMeta: CatalogSyncEngine.PulledMetadataResult? = null
        var pulledCols: CatalogSyncEngine.PulledCollectionsResult? = null
        var pulledSettings: CatalogSyncEngine.PulledSettingsResult? = null
        val pulledKeys = linkedSetOf<String>()

        for (item in itemsToPull) {
            when (item.category) {
                LocalSyncCategory.CONTENT -> {
                    val snap = runCatching {
                        db.collection("content_chunks").document(item.key).get(Source.SERVER).await()
                    }.getOrElse {
                        db.collection("content_chunks").document(item.key).get().await()
                    }
                    val itemsMap = (snap.data?.get("items") as? Map<String, Any?>) ?: emptyMap()
                    val rawJson = JSONObject().apply {
                        put("items", ChunkCodec.mapToJson(itemsMap))
                        val ver = item.remoteVersion.ifBlank {
                            CatalogSyncEngine.extractVersionString(remoteVersions[item.key])
                        }
                        if (ver.isNotBlank()) put("updatedAt", ver)
                    }
                    val parsed = CatalogSyncEngine.parsePulledContentChunk(
                        rawObj = rawJson,
                        chunkId = item.key,
                        fallbackVersion = item.remoteVersion
                    )
                    pulledContent[item.key] = parsed
                    pulledKeys.add(item.key)
                }

                LocalSyncCategory.METADATA -> {
                    val metaDoc = runCatching {
                        db.collection("content_chunks").document("metadata").get(Source.SERVER).await()
                    }.getOrElse {
                        db.collection("content_chunks").document("metadata").get().await()
                    }
                    val data = metaDoc.data ?: emptyMap()
                    val rawJson = ChunkCodec.mapToJson(data)
                    val parsed = CatalogSyncEngine.parsePulledMetadataChunk(
                        rawObj = rawJson,
                        fallbackVersion = item.remoteVersion
                    )
                    pulledMeta = parsed
                    pulledKeys.add("metadata")
                }

                LocalSyncCategory.COLLECTIONS -> {
                    val chunkIds = CatalogSyncEngine.enumerateCollectionChunkIds(
                        item.remoteLatestChunkId ?: item.latestChunkId
                    )
                    val mergedItems = linkedMapOf<String, Any?>()
                    for (colChunkId in chunkIds) {
                        val snap = runCatching {
                            db.collection("collection_chunks").document(colChunkId).get(Source.SERVER).await()
                        }.getOrElse {
                            runCatching { db.collection("collection_chunks").document(colChunkId).get().await() }.getOrNull()
                        }
                        if (snap != null && snap.exists()) {
                            val items = snap.data?.get("items") as? Map<String, Any?>
                            if (items != null) mergedItems.putAll(items)
                        }
                    }
                    val rawJson = JSONObject().apply {
                        put("items", ChunkCodec.mapToJson(mergedItems))
                        if (item.remoteVersion.isNotBlank()) put("updatedAt", item.remoteVersion)
                    }
                    val parsed = CatalogSyncEngine.parsePulledCollectionsChunk(
                        rawObj = rawJson,
                        fallbackVersion = item.remoteVersion
                    )
                    pulledCols = parsed
                    pulledKeys.add("collections")
                }

                LocalSyncCategory.SETTINGS -> {
                    val pubSnap = runCatching {
                        db.collection("settings").document("app_settings").get(Source.SERVER).await()
                    }.getOrElse {
                        db.collection("settings").document("app_settings").get().await()
                    }
                    val admSnap = runCatching {
                        db.collection("settings").document("admin_settings").get(Source.SERVER).await()
                    }.getOrNull()
                    val merged = existingRawSettings.toMutableMap()
                    pubSnap.data?.let { merged.putAll(it) }
                    admSnap?.data?.let { merged.putAll(it) }
                    val updatedAt = CatalogSyncEngine.extractVersionString(
                        remoteVersions["settings"] ?: merged["updatedAt"] ?: merged["adminUpdatedAt"]
                    ).ifBlank { item.remoteVersion }
                    if (updatedAt.isNotBlank()) merged["updatedAt"] = updatedAt
                    val cleanPub = CatalogSyncEngine.sanitizePublicAppSettingsMap(merged, updatedAtOverride = updatedAt)
                    pulledSettings = CatalogSyncEngine.PulledSettingsResult(
                        rawMap = merged,
                        updatedAt = updatedAt,
                        publicDigest = CatalogSyncEngine.computeChunkPayloadDigest(LocalSyncCategory.SETTINGS, cleanPub),
                        fullDigest = CatalogSyncEngine.computeFullAppSettingsDigest(merged)
                    )
                    pulledKeys.add("settings")
                }

                LocalSyncCategory.REVIEWS, LocalSyncCategory.PLAYSTORE -> Unit
            }
        }

        FirestorePullBundleResult(
            pulledContentChunks = pulledContent,
            pulledMetadata = pulledMeta,
            pulledCollections = pulledCols,
            pulledSettings = pulledSettings,
            pulledKeys = pulledKeys,
            pulledCount = pulledKeys.size
        )
    }

    suspend fun pushFirestoreSelectiveDiffItems(
        snapshots: LocalCatalogSnapshots,
        itemsToSync: List<LocalRemoteDiffItem>,
        itemsToRemove: List<LocalRemoteDiffItem>,
        remoteVersions: Map<String, Any?>,
        includeSettings: Boolean
    ): FirestoreSelectivePushResult = withContext(Dispatchers.IO) {
        var batch = db.batch()
        var opCount = 0
        suspend fun flushIfNeeded() {
            if (opCount >= 400) {
                batch.commit().await()
                batch = db.batch()
                opCount = 0
            }
        }

        val metaUpdates = linkedMapOf<String, Any>()
        val nextRemoteVersions = remoteVersions.toMutableMap()
        val stagedDigests = linkedMapOf<String, SavedRemoteSyncRecord>()
        val stagedLocalVersions = linkedMapOf<String, String>()
        val syncedSigs = linkedMapOf<String, String>()
        var pushedCount = 0
        var deletedCount = 0

        fun resolveFirestoreUploadVer(localRaw: String, remoteRaw: String): String {
            val cleanLocal = localRaw.trim().takeIf { it != "Local cache ready" }.orEmpty()
            return if (cleanLocal.isNotBlank() && CatalogSyncEngine.isPureTimestampOutdated(cleanLocal, remoteRaw)) {
                cleanLocal
            } else {
                CatalogSyncEngine.nextMonotonicUtcVersion(remoteRaw, cleanLocal)
            }
        }

        for (item in itemsToSync) {
            val localVerRaw = item.localVersion.takeIf { it.isNotBlank() && it != "Local cache ready" }.orEmpty()
            val remoteVerRaw = item.remoteVersion
            when (item.category) {
                LocalSyncCategory.CONTENT -> {
                    val snap = snapshots.contentChunks[item.key] ?: continue
                    val effectiveVer = resolveFirestoreUploadVer(
                        localVerRaw.ifBlank { CatalogSyncEngine.extractVersionString(snapshots.localMetaVersions[snap.chunkId]) },
                        remoteVerRaw.ifBlank { CatalogSyncEngine.extractVersionString(remoteVersions[snap.chunkId]) }
                    )
                    flushIfNeeded()
                    batch.set(
                        db.collection("content_chunks").document(snap.chunkId),
                        mapOf(
                            "chunkId" to snap.chunkId,
                            "type" to snap.type,
                            "count" to snap.count,
                            "items" to snap.itemsMap,
                            "updatedAt" to effectiveVer
                        )
                    )
                    opCount++
                    val verEntry = mapOf("updatedAt" to effectiveVer, "count" to snap.count)
                    metaUpdates[snap.chunkId] = verEntry
                    nextRemoteVersions[snap.chunkId] = verEntry
                    stagedDigests[snap.chunkId] = SavedRemoteSyncRecord(digest = snap.digest, remoteVersion = effectiveVer)
                    stagedLocalVersions[snap.chunkId] = effectiveVer
                    syncedSigs[snap.chunkId] = snap.digest
                    pushedCount++
                }

                LocalSyncCategory.METADATA -> {
                    if (!snapshots.metadata.hasData) continue
                    val effectiveVer = resolveFirestoreUploadVer(
                        localVerRaw.ifBlank { CatalogSyncEngine.extractVersionString(snapshots.localMetaVersions["metadata"]) },
                        remoteVerRaw.ifBlank { CatalogSyncEngine.extractVersionString(remoteVersions["metadata"]) }
                    )
                    flushIfNeeded()
                    batch.set(
                        db.collection("content_chunks").document("metadata"),
                        mapOf(
                            "genres" to snapshots.metadata.genres,
                            "languages" to snapshots.metadata.languages,
                            "qualities" to snapshots.metadata.qualities,
                            "updatedAt" to effectiveVer
                        )
                    )
                    opCount++
                    val metaVerEntry = mapOf("updatedAt" to effectiveVer)
                    metaUpdates["metadata"] = metaVerEntry
                    metaUpdates["genres_version"] = System.currentTimeMillis()
                    metaUpdates["languages_version"] = System.currentTimeMillis()
                    metaUpdates["qualities_version"] = System.currentTimeMillis()
                    nextRemoteVersions["metadata"] = metaVerEntry
                    stagedDigests["metadata"] = SavedRemoteSyncRecord(
                        digest = snapshots.metadata.digest,
                        remoteVersion = effectiveVer
                    )
                    stagedLocalVersions["metadata"] = effectiveVer
                    pushedCount++
                }

                LocalSyncCategory.COLLECTIONS -> {
                    if (!snapshots.collections.hasData) continue
                    val effectiveVer = resolveFirestoreUploadVer(
                        localVerRaw.ifBlank { CatalogSyncEngine.extractVersionString(snapshots.localMetaVersions["collections"]) },
                        remoteVerRaw.ifBlank { CatalogSyncEngine.extractVersionString(remoteVersions["collections"]) }
                    )
                    val existingColDocs = db.collection("collection_chunks").get().await().documents
                    for (doc in existingColDocs) {
                        if (doc.id != "collection_chunk_0") {
                            flushIfNeeded()
                            batch.delete(db.collection("collection_chunks").document(doc.id))
                            opCount++
                        }
                    }
                    flushIfNeeded()
                    batch.set(
                        db.collection("collection_chunks").document("collection_chunk_0"),
                        mapOf("items" to snapshots.collections.itemsMap, "updatedAt" to effectiveVer)
                    )
                    opCount++
                    val verEntry = mapOf(
                        "updatedAt" to effectiveVer,
                        "latestChunkId" to "collection_chunk_0",
                        "count" to snapshots.collections.count
                    )
                    metaUpdates["collections"] = verEntry
                    metaUpdates["collections_version"] = System.currentTimeMillis()
                    nextRemoteVersions["collections"] = verEntry
                    stagedDigests["collections"] = SavedRemoteSyncRecord(
                        digest = snapshots.collections.digest,
                        remoteVersion = effectiveVer
                    )
                    stagedLocalVersions["collections"] = effectiveVer
                    pushedCount++
                }

                LocalSyncCategory.SETTINGS -> {
                    if (!includeSettings || !snapshots.settings.hasData) continue
                    val effectiveVer = resolveFirestoreUploadVer(
                        localVerRaw.ifBlank { snapshots.settings.version },
                        remoteVerRaw.ifBlank { CatalogSyncEngine.extractVersionString(remoteVersions["settings"]) }
                    )
                    val cleanPublic = CatalogSyncEngine.sanitizePublicAppSettingsMap(
                        snapshots.settings.publicSettings,
                        updatedAtOverride = effectiveVer
                    )
                    val adminOnly = CatalogSyncEngine.extractAdminOnlyAppSettingsMap(
                        snapshots.settings.adminSettings
                    )
                    adminOnly["adminUpdatedAt"] = effectiveVer

                    val publicDocMap = LinkedHashMap<String, Any>().apply {
                        cleanPublic.forEach { (k, v) -> if (v != null) put(k, v) }
                    }
                    flushIfNeeded()
                    batch.set(db.collection("settings").document("app_settings"), publicDocMap)
                    opCount++

                    if (adminOnly.isNotEmpty()) {
                        val adminDocMap = LinkedHashMap<String, Any>().apply {
                            adminOnly.forEach { (k, v) -> if (v != null) put(k, v) }
                        }
                        flushIfNeeded()
                        batch.set(db.collection("settings").document("admin_settings"), adminDocMap, SetOptions.merge())
                        opCount++
                    }

                    val setVerEntry = mapOf("updatedAt" to effectiveVer)
                    metaUpdates["settings"] = setVerEntry
                    nextRemoteVersions["settings"] = setVerEntry
                    stagedDigests["settings"] = SavedRemoteSyncRecord(
                        digest = snapshots.settings.fullDigest,
                        remoteVersion = effectiveVer
                    )
                    stagedLocalVersions["settings"] = effectiveVer
                    pushedCount++
                }

                LocalSyncCategory.REVIEWS, LocalSyncCategory.PLAYSTORE -> Unit
            }
        }

        for (rem in itemsToRemove) {
            if (rem.category == LocalSyncCategory.CONTENT) {
                flushIfNeeded()
                batch.delete(db.collection("content_chunks").document(rem.key))
                opCount++
                metaUpdates[rem.key] = FieldValue.delete()
                nextRemoteVersions.remove(rem.key)
                deletedCount++
            }
        }

        if (opCount > 0) {
            batch.commit().await()
        }
        if (metaUpdates.isNotEmpty()) {
            val nextGlobal = ChunkCodec.getNewerUtcIso(remoteVersions["lastGlobalUpdate"])
            metaUpdates["lastGlobalUpdate"] = nextGlobal
            db.collection("chunk_meta").document("versions").set(metaUpdates, SetOptions.merge()).await()
            nextRemoteVersions["lastGlobalUpdate"] = nextGlobal
        }

        FirestoreSelectivePushResult(
            pushedCount = pushedCount,
            deletedCount = deletedCount,
            updatedRemoteVersions = nextRemoteVersions,
            stagedDigests = stagedDigests,
            stagedLocalVersions = stagedLocalVersions,
            syncedContentSignatures = syncedSigs
        )
    }

    suspend fun registerAdminFcmToken(
        uid: String,
        email: String? = null,
        deviceLabel: String = "Android Admin",
        force: Boolean = false
    ): String {
        val token = FirebaseMessaging.getInstance().token.await()
        return saveAdminFcmToken(
            uid = uid,
            email = email,
            token = token,
            deviceLabel = deviceLabel,
            force = force
        )
    }

    suspend fun saveAdminFcmToken(
        uid: String,
        email: String? = null,
        token: String,
        deviceLabel: String = "Android Admin",
        force: Boolean = false
    ): String {
        val cleanToken = token.trim()
        if (cleanToken.isBlank()) return cleanToken

        val preResolvedEmail = (
            email?.trim()?.takeIf { it.isNotBlank() }
                ?: MovizNowFirebase.auth.currentUser?.email?.trim()?.takeIf { it.isNotBlank() }
                ?: LocalAdminCache.loadAdminProfile()?.email?.trim()?.takeIf { it.isNotBlank() }
                ?: ""
            ).lowercase()
        val syncSignature = "$uid|$cleanToken|$preResolvedEmail"
        val nowMs = System.currentTimeMillis()
        val fcmTtlMs = 7L * 24L * 60L * 60L * 1000L
        if (!force &&
            LocalAdminCache.adminFcmSyncedSig == syncSignature &&
            (nowMs - LocalAdminCache.adminFcmSyncedAt) < fcmTtlMs
        ) {
            return cleanToken
        }

        val nowUtc = ChunkCodec.getNowUtcIso()
        val nowPkt = ChunkCodec.getNowPktIso()
        val nowPktDate = nowPkt.take(10)

        val userDocRef = db.collection("users").document(uid)
        val existingUserSnap = runCatching { userDocRef.get().await() }.getOrNull()
        val resolvedEmail = preResolvedEmail.ifBlank {
            existingUserSnap?.getString("email")?.trim().orEmpty().lowercase()
        }
        val isOwner = MovizNowFirebase.isOwnerEmail(resolvedEmail)

        // 1. Read any legacy standalone fcm_tokens/{uid} doc only to rescue unmigrated slots before deleting it
        val directDocRef = db.collection("fcm_tokens").document(uid)
        val existingDirectSnap = runCatching { directDocRef.get().await() }.getOrNull()
        var rescuedW: String? = null
        var rescuedA: String? = null
        if (existingDirectSnap != null && existingDirectSnap.exists()) {
            val prevDirectPlatform = existingDirectSnap.getString("platform")?.lowercase().orEmpty()
            val prevDirectDevice = existingDirectSnap.getString("deviceInfo")?.lowercase().orEmpty()
            val directWeb = existingDirectSnap.getString("webFcmToken")?.trim().orEmpty()
            val directAnd = existingDirectSnap.getString("androidFcmToken")?.trim().orEmpty()
            val prevDirectToken = (existingDirectSnap.getString("token")
                ?: existingDirectSnap.getString("fcmToken")).orEmpty().trim()

            if (directWeb.isNotBlank()) {
                rescuedW = "$nowPktDate, $directWeb"
            } else if (prevDirectToken.isNotBlank() && prevDirectToken != cleanToken &&
                prevDirectPlatform != "android_admin" && prevDirectDevice != "android admin" &&
                prevDirectPlatform != "android_user" && prevDirectPlatform != "android"
            ) {
                rescuedW = "$nowPktDate, $prevDirectToken"
            }
            if (directAnd.isNotBlank() && directAnd != cleanToken && prevDirectPlatform != "android_admin") {
                rescuedA = "$nowPktDate, $directAnd"
            }
        }

        // 2. Update fcm_tokens/registry* chunks under UID-keyed map:
        //    tokens[uid] = { e, ad: "yyyy-MM-dd, <token>", w?, a? }
        //    Removes legacy fields (u, d, did, p, deviceInfo, platform) & legacy token-keyed entries.
        val datedAdToken = "$nowPktDate, $cleanToken"
        val maxEntriesPerChunk = 1500
        val overflowThreshold = 1450

        runCatching {
            val fcmCollection = db.collection("fcm_tokens")
            val registryDocs = mutableListOf<com.google.firebase.firestore.DocumentSnapshot>()
            val primaryRegSnap = fcmCollection.document("registry").get().await()
            if (primaryRegSnap.exists()) {
                registryDocs.add(primaryRegSnap)
                var regCheckSnap = primaryRegSnap
                var overflowIdx = 2
                while (overflowIdx <= 10) {
                    val regTokensSize = (regCheckSnap.get("tokens") as? Map<*, *>)?.size ?: 0
                    val regCount = (regCheckSnap.get("count") as? Number)?.toInt() ?: regTokensSize
                    val hasOverflow = (regCheckSnap.getBoolean("hasOverflowChunks") == true) || regCount >= overflowThreshold
                    if (!hasOverflow) break
                    val nextSnap = fcmCollection.document("registry_$overflowIdx").get().await()
                    if (!nextSnap.exists()) break
                    registryDocs.add(nextSnap)
                    regCheckSnap = nextSnap
                    overflowIdx++
                }
            }

            var targetRegistryRef = fcmCollection.document("registry")
            var targetHadUidKey = false
            var targetAlreadyUpToDate = false
            var anyDocMutated = false
            val updatedCounts = mutableMapOf<String, Int>()
            val pendingDeletesByDoc = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, MutableMap<String, Any>>>()
            val expectedEmail = resolvedEmail.ifBlank { "n" }

            for (regDoc in registryDocs) {
                val rawTokens = (regDoc.get("tokens") as? Map<*, *>) ?: emptyMap<Any, Any>()
                val docCount = (regDoc.get("count") as? Number)?.toInt() ?: rawTokens.size
                val deletes = mutableMapOf<String, Any>()
                var deletedCount = 0

                if (rawTokens.containsKey(uid)) {
                    targetRegistryRef = regDoc.reference
                    targetHadUidKey = true
                    val existingUidEntry = rawTokens[uid] as? Map<*, *>
                    existingUidEntry?.get("w")?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { rescuedW = it }
                    existingUidEntry?.get("a")?.toString()?.trim()?.takeIf { it.isNotBlank() }?.let { rescuedA = it }

                    val curEmail = existingUidEntry?.get("e")?.toString()?.trim()?.lowercase().orEmpty()
                    val curAdTok = extractFcmTokenFromDatedSlot(existingUidEntry?.get("ad"))
                    val hasLegacyMeta = existingUidEntry != null && (
                        existingUidEntry.containsKey("u") ||
                        existingUidEntry.containsKey("d") ||
                        existingUidEntry.containsKey("did") ||
                        existingUidEntry.containsKey("p") ||
                        existingUidEntry.containsKey("deviceInfo") ||
                        existingUidEntry.containsKey("platform")
                    )
                    targetAlreadyUpToDate = !hasLegacyMeta && curEmail == expectedEmail && curAdTok == cleanToken
                }

                for ((k, v) in rawTokens) {
                    val tKey = k?.toString().orEmpty()
                    if (tKey.isBlank() || tKey == uid) continue
                    val entry = v as? Map<*, *> ?: continue

                    val entryUid = entry["u"]?.toString()?.trim().orEmpty()
                    val entryEmail = entry["e"]?.toString()?.trim()?.lowercase().orEmpty()
                    val matchesThisAdmin = tKey == cleanToken || entryUid == uid || (isOwner && entryEmail == resolvedEmail)

                    if (matchesThisAdmin) {
                        val existingW = entry["w"]?.toString()?.trim().orEmpty()
                        val existingA = entry["a"]?.toString()?.trim().orEmpty()
                        val entryPlatform = entry["p"]?.toString()?.trim()?.lowercase().orEmpty()
                        val entryDid = entry["did"]?.toString()?.trim()?.lowercase().orEmpty()
                        val entryDate = entry["d"]?.toString()?.trim()
                            ?.takeIf { it.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$")) } ?: nowPktDate

                        if (existingW.isNotBlank() && rescuedW.isNullOrBlank()) rescuedW = existingW
                        if (existingA.isNotBlank() && rescuedA.isNullOrBlank()) rescuedA = existingA

                        if (entry.containsKey("u") && !tKey.startsWith("guest_") && tKey != cleanToken) {
                            if (entryPlatform == "android_user" || entryPlatform == "android" || entryDid.startsWith("android_user")) {
                                if (rescuedA.isNullOrBlank()) rescuedA = "$entryDate, $tKey"
                            } else if (entryPlatform != "android_admin" && entryDid != "android_admin") {
                                if (rescuedW.isNullOrBlank()) rescuedW = "$entryDate, $tKey"
                            }
                        }

                        deletes[tKey] = FieldValue.delete()
                        deletedCount++
                    }
                }

                val remaining = (docCount - deletedCount).coerceAtLeast(0)
                updatedCounts[regDoc.reference.id] = remaining
                if (deletes.isNotEmpty()) {
                    anyDocMutated = true
                    pendingDeletesByDoc.add(regDoc.reference to deletes)
                }
            }

            if (!(targetHadUidKey && targetAlreadyUpToDate && !anyDocMutated && pendingDeletesByDoc.isEmpty())) {
                if (!targetHadUidKey) {
                    val roomDoc = registryDocs.firstOrNull { (updatedCounts[it.id] ?: 0) < overflowThreshold }
                    if (roomDoc != null) {
                        targetRegistryRef = roomDoc.reference
                    } else if (registryDocs.isNotEmpty()) {
                        val nextIdx = registryDocs.size + 1
                        if (nextIdx <= 10) {
                            registryDocs.last().reference.set(
                                mapOf("hasOverflowChunks" to true),
                                SetOptions.merge()
                            ).await()
                            targetRegistryRef = fcmCollection.document("registry_$nextIdx")
                        } else {
                            targetRegistryRef = registryDocs.last().reference
                        }
                    }
                }

                val uidEntryMap = mutableMapOf<String, Any>(
                    "e" to expectedEmail,
                    "ad" to datedAdToken,
                    "u" to FieldValue.delete(),
                    "d" to FieldValue.delete(),
                    "did" to FieldValue.delete(),
                    "p" to FieldValue.delete(),
                    "deviceInfo" to FieldValue.delete(),
                    "platform" to FieldValue.delete()
                )
                if (!rescuedW.isNullOrBlank()) uidEntryMap["w"] = rescuedW!!
                if (!rescuedA.isNullOrBlank()) uidEntryMap["a"] = rescuedA!!

                val targetTokensPatch = mutableMapOf<String, Any>(uid to uidEntryMap)
                for ((ref, deletes) in pendingDeletesByDoc) {
                    if (ref.id == targetRegistryRef.id) {
                        targetTokensPatch.putAll(deletes)
                    } else {
                        ref.set(
                            mapOf(
                                "tokens" to deletes,
                                "count" to (updatedCounts[ref.id] ?: 0),
                                "updatedAt" to nowUtc
                            ),
                            SetOptions.merge()
                        ).await()
                    }
                }

                val countBefore = updatedCounts[targetRegistryRef.id] ?: 0
                val finalTargetCount = if (targetHadUidKey) maxOf(countBefore, 1) else (countBefore + 1)
                targetRegistryRef.set(
                    mapOf(
                        "tokens" to targetTokensPatch,
                        "count" to finalTargetCount,
                        "updatedAt" to nowUtc
                    ),
                    SetOptions.merge()
                ).await()
            }
        }

        // Deprecate standalone fcm_tokens/{uid} document (clean up if it existed)
        if (existingDirectSnap != null && existingDirectSnap.exists()) {
            runCatching { directDocRef.delete().await() }
        }

        // Update cached user FCM registered UIDs only if user Web/Android slots were rescued (exclude ad-only admin token)
        val hasRescuedW = !rescuedW.isNullOrBlank()
        val hasRescuedA = !rescuedA.isNullOrBlank()
        if (hasRescuedW || hasRescuedA) {
            val webSet = LocalAdminCache.loadFcmWebRegisteredUids().toMutableSet()
            val androidSet = LocalAdminCache.loadFcmAndroidRegisteredUids().toMutableSet()
            if (hasRescuedW) webSet.add(uid)
            if (hasRescuedA) androidSet.add(uid)
            LocalAdminCache.saveFcmWebRegisteredUids(webSet)
            LocalAdminCache.saveFcmAndroidRegisteredUids(androidSet)
            LocalAdminCache.saveFcmRegisteredUids((webSet + androidSet).toSet())
        }

        // 3. Keep notification status on users/{uid} in compact np WITHOUT storing any FCM tokens in user data,
        //    and clean up any legacy token/notif fields if still present on users/{uid}.
        val hasLegacyUserTokenFields = existingUserSnap != null && (
            existingUserSnap.contains("fcmToken") ||
            existingUserSnap.contains("webFcmToken") ||
            existingUserSnap.contains("androidFcmToken") ||
            existingUserSnap.contains("androidAdminFcmToken") ||
            existingUserSnap.contains("fcmTokenUpdatedAt") ||
            existingUserSnap.contains("androidAdminFcmTokenUpdatedAt") ||
            existingUserSnap.contains("notification") ||
            existingUserSnap.contains("isFcmDisabled") ||
            existingUserSnap.contains("notificationPreferences")
        )
        val existingNp = existingUserSnap?.get("np") as? Map<*, *>
        val existingF = existingNp?.get("f") as? Map<*, *>
        val existingFEnabled = existingF?.get("e") as? Boolean
        val needsNotifFlagUpdate = existingUserSnap == null ||
            existingNp == null ||
            existingF == null ||
            existingFEnabled == null

        if (hasLegacyUserTokenFields || needsNotifFlagUpdate) {
            val nextF = mutableMapOf<String, Any>(
                "e" to (existingFEnabled ?: true),
                "nc" to ((existingF?.get("nc") as? Boolean) ?: true),
                "ma" to ((existingF?.get("ma") as? Boolean) ?: true),
                "o" to ((existingF?.get("o") as? Boolean) ?: true)
            )
            val nextNp = mutableMapOf<String, Any>("f" to nextF)
            (existingNp?.get("em") as? Map<*, *>)?.let { em ->
                val cleanEm = em.entries.mapNotNull { (k, v) -> k?.toString()?.let { ks -> v?.let { ks to v } } }.toMap()
                if (cleanEm.isNotEmpty()) nextNp["em"] = cleanEm
            }
            (existingNp?.get("ac") as? Map<*, *>)?.let { ac ->
                val cleanAc = ac.entries.mapNotNull { (k, v) -> k?.toString()?.let { ks -> v?.let { ks to v } } }.toMap()
                if (cleanAc.isNotEmpty()) nextNp["ac"] = cleanAc
            }

            val userUpdates = mutableMapOf<String, Any>(
                "np" to nextNp,
                "updatedAt" to nowUtc,
                "notification" to FieldValue.delete(),
                "isFcmDisabled" to FieldValue.delete(),
                "notificationPreferences" to FieldValue.delete(),
                "fcmToken" to FieldValue.delete(),
                "webFcmToken" to FieldValue.delete(),
                "androidFcmToken" to FieldValue.delete(),
                "androidAdminFcmToken" to FieldValue.delete(),
                "fcmTokenUpdatedAt" to FieldValue.delete(),
                "androidAdminFcmTokenUpdatedAt" to FieldValue.delete()
            )
            userDocRef.set(userUpdates, SetOptions.merge()).await()
        }

        LocalAdminCache.adminFcmSyncedSig = "$uid|$cleanToken|$resolvedEmail"
        LocalAdminCache.adminFcmSyncedAt = System.currentTimeMillis()
        return cleanToken
    }

    // ==================== INCOME, NOTIFICATIONS & SETTINGS ====================

    @Suppress("UNCHECKED_CAST")
    suspend fun fetchIncomeRecords(
        forceNetwork: Boolean = false,
        cacheOnly: Boolean = false
    ): List<IncomeRecord> = withContext(Dispatchers.IO) {
        if (!forceNetwork && (cacheOnly || LocalAdminCache.hasIncomeCache())) {
            return@withContext LocalAdminCache.loadIncomeRecords()
        }
        val snap = db.collection("income").document("data").get().await()
        val raw = snap.get("records") as? List<*> ?: run {
            LocalAdminCache.saveIncomeRecords(emptyList())
            return@withContext emptyList()
        }
        val list = raw.mapNotNull { item ->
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
        LocalAdminCache.saveIncomeRecords(list)
        list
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
        LocalAdminCache.saveIncomeRecords(records.sortedByDescending { it.date })
    }

    suspend fun fetchNotificationHistory(
        forceNetwork: Boolean = false,
        cacheOnly: Boolean = false
    ): List<AppNotification> = withContext(Dispatchers.IO) {
        LocalAdminCache.loadNotificationHistory()
    }

    suspend fun saveNotificationLocally(
        notification: AppNotification,
        sendFcm: Boolean,
        sendEmail: Boolean
    ): AppNotification = withContext(Dispatchers.IO) {
        val id = notification.id.ifBlank { "ntf_${System.currentTimeMillis()}_${(1000..9999).random()}" }
        val createdAt = notification.createdAt.ifBlank { ChunkCodec.getNowUtcIso() }
        val cleanAudience = notification.targetAudience.trim().lowercase(Locale.US).ifBlank { "all" }
        val finalNotif = notification.copy(
            id = id,
            targetAudience = cleanAudience,
            createdAt = createdAt,
            sendFcm = sendFcm,
            sendEmail = sendEmail,
            isFcmDisabled = !sendFcm
        )
        LocalAdminCache.appendNotificationHistory(finalNotif)
        finalNotif
    }

    suspend fun deleteNotificationLocally(id: String) = withContext(Dispatchers.IO) {
        LocalAdminCache.deleteNotificationHistoryItem(id)
    }

    suspend fun fetchNotificationTemplates(
        forceNetwork: Boolean = false,
        cacheOnly: Boolean = false
    ): List<NotificationTemplate> = withContext(Dispatchers.IO) {
        if (!forceNetwork && (cacheOnly || LocalAdminCache.hasNotificationTemplatesCache())) {
            return@withContext LocalAdminCache.loadNotificationTemplates()
        }
        val snap = db.collection("notification_templates").get().await()
        val sorted = snap.documents.map { doc ->
            NotificationTemplate(
                id = doc.id,
                name = doc.getString("name").orEmpty(),
                title = doc.getString("title").orEmpty(),
                body = doc.getString("body").orEmpty(),
                buttonLabel = doc.getString("buttonLabel"),
                buttonUrl = doc.getString("buttonUrl"),
                createdAt = doc.getString("createdAt").orEmpty()
            )
        }.sortedByDescending { ChunkCodec.parseVersionTime(it.createdAt) }
        LocalAdminCache.saveNotificationTemplates(sorted)
        sorted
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

    suspend fun fetchDomainSettings(
        forceNetwork: Boolean = false,
        cacheOnly: Boolean = false
    ): DomainSettings = withContext(Dispatchers.IO) {
        if (!forceNetwork) {
            LocalAdminCache.loadDomainSettings()?.let { cached ->
                if (!ChunkCodec.isLegacyHubcloudDomain(cached.hubcloud)) {
                    ChunkCodec.setActiveHubcloudDomain(cached.hubcloud)
                    return@withContext cached
                }
            }
            if (cacheOnly) {
                val upgraded = DomainSettings()
                ChunkCodec.setActiveHubcloudDomain(upgraded.hubcloud)
                return@withContext upgraded
            }
        }
        val snap = db.collection("settings").document("scraper_domains").get().await()
        val data = snap.data ?: run {
            val resolved = runCatching { ApiClient.resolveLatestHubcloudDomain(false) }.getOrNull()
            val def = DomainSettings(hubcloud = resolved ?: ChunkCodec.DEFAULT_HUBCLOUD_DOMAIN)
            ChunkCodec.setActiveHubcloudDomain(def.hubcloud)
            LocalAdminCache.saveDomainSettings(def)
            return@withContext def
        }
        val storedHubcloud = data["hubcloud"]?.toString()?.trim()?.takeIf { it.isNotBlank() } ?: ""
        var effectiveHubcloud = if (storedHubcloud.isNotBlank() && !ChunkCodec.isLegacyHubcloudDomain(storedHubcloud)) {
            storedHubcloud
        } else {
            ChunkCodec.DEFAULT_HUBCLOUD_DOMAIN
        }

        if (storedHubcloud.isBlank() || ChunkCodec.isLegacyHubcloudDomain(storedHubcloud) || forceNetwork) {
            val resolved = runCatching { ApiClient.resolveLatestHubcloudDomain(forceNetwork) }.getOrNull()
            if (!resolved.isNullOrBlank()) {
                effectiveHubcloud = resolved
            }
        }

        ChunkCodec.setActiveHubcloudDomain(effectiveHubcloud)

        val domains = DomainSettings(
            hubcloud = effectiveHubcloud,
            moviesdrive = data["moviesdrive"]?.toString()?.ifBlank { null } ?: ChunkCodec.DEFAULT_MOVIESDRIVE_DOMAIN,
            skymovies = data["skymovies"]?.toString()?.ifBlank { null } ?: ChunkCodec.DEFAULT_SKYMOVIES_DOMAIN,
            filmygo = data["filmygo"]?.toString()?.ifBlank { null } ?: ChunkCodec.DEFAULT_FILMYGO_DOMAIN,
            hdhub4u = data["hdhub4u"]?.toString()?.ifBlank { null } ?: ChunkCodec.DEFAULT_HDHUB4U_DOMAIN,
            filmyfly = data["filmyfly"]?.toString()?.ifBlank { null } ?: ChunkCodec.DEFAULT_FILMYFLY_DOMAIN
        )
        if (storedHubcloud.isNotBlank() && !effectiveHubcloud.equals(storedHubcloud, ignoreCase = true)) {
            runCatching {
                db.collection("settings").document("scraper_domains").set(
                    mapOf("hubcloud" to effectiveHubcloud, "updatedAt" to ChunkCodec.getNowUtcIso()),
                    SetOptions.merge()
                ).await()
            }
        }
        LocalAdminCache.saveDomainSettings(domains)
        domains
    }

    suspend fun saveDomainSettings(domains: DomainSettings) {
        val cleanHubcloud = domains.hubcloud.trim().trimEnd('/')
        val clean = DomainSettings(
            hubcloud = cleanHubcloud,
            moviesdrive = domains.moviesdrive.trim().trimEnd('/'),
            skymovies = domains.skymovies.trim().trimEnd('/'),
            filmygo = domains.filmygo.trim().trimEnd('/'),
            hdhub4u = domains.hdhub4u.trim().trimEnd('/'),
            filmyfly = domains.filmyfly.trim().trimEnd('/')
        )
        ChunkCodec.setActiveHubcloudDomain(clean.hubcloud)
        db.collection("settings").document("scraper_domains").set(
            mapOf(
                "hubcloud" to clean.hubcloud,
                "moviesdrive" to clean.moviesdrive,
                "skymovies" to clean.skymovies,
                "filmygo" to clean.filmygo,
                "hdhub4u" to clean.hdhub4u,
                "filmyfly" to clean.filmyfly,
                "updatedAt" to ChunkCodec.getNowUtcIso()
            ),
            SetOptions.merge()
        ).await()
        LocalAdminCache.saveDomainSettings(clean)
    }

    @Suppress("UNCHECKED_CAST")
    fun parseAppSettingsFromData(data: Map<String, Any?>): AppSettings {
        val banks = (data["bankAccounts"] as? List<*>)?.mapIndexedNotNull { idx, item ->
            val m = item as? Map<*, *> ?: return@mapIndexedNotNull null
            val num = m["accountNumber"]?.toString()?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                ?: m["number"]?.toString()?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                ?: m["accountNo"]?.toString()?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                ?: ""
            val title = m["accountTitle"]?.toString()?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                ?: m["title"]?.toString()?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                ?: ""
            val col = m["color"]?.toString()?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                ?: m["labelColor"]?.toString()?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                ?: "#10B981"
            BankAccount(
                id = m["id"]?.toString()?.trim()?.takeIf { it.isNotBlank() && it != "null" } ?: "bank_$idx",
                name = m["name"]?.toString()?.trim().orEmpty(),
                accountNumber = num,
                accountTitle = title,
                color = col,
                labelColor = m["labelColor"]?.toString()?.trim()?.takeIf { it.isNotBlank() && it != "null" } ?: col,
                textColor = m["textColor"]?.toString()?.trim()?.takeIf { it.isNotBlank() && it != "null" },
                iconUrl = m["iconUrl"]?.toString()?.trim()?.takeIf { it.isNotBlank() && it != "null" }
                    ?: m["logo"]?.toString()?.trim()?.takeIf { it.isNotBlank() && it != "null" }
            )
        } ?: emptyList()

        val emailMap = data["emailSettings"] as? Map<*, *>
        val emailSettings = if (emailMap != null) {
            EmailSettings(
                resendApiKey = emailMap["resendApiKey"]?.toString().orEmpty(),
                resendWebhookSecret = emailMap["resendWebhookSecret"]?.toString().orEmpty(),
                emailProvider = emailMap["emailProvider"]?.toString() ?: "auto",
                smtpHost = emailMap["smtpHost"]?.toString().orEmpty(),
                smtpPort = (emailMap["smtpPort"] as? Number)?.toInt() ?: 465,
                smtpUser = emailMap["smtpUser"]?.toString().orEmpty(),
                smtpPass = emailMap["smtpPass"]?.toString().orEmpty(),
                smtpSecure = emailMap["smtpSecure"] != false,
                senderName = emailMap["senderName"]?.toString() ?: "MovizNow",
                senderEmail = emailMap["senderEmail"]?.toString().orEmpty(),
                enableWelcomeEmail = emailMap["enableWelcomeEmail"] != false,
                enableNewContentEmail = emailMap["enableNewContentEmail"] != false
            )
        } else EmailSettings()

        val saMap = data["serviceAccounts"] as? Map<*, *>
        val saTargets = (saMap?.get("targets") as? List<*>)?.mapNotNull { t ->
            val tm = t as? Map<*, *> ?: return@mapNotNull null
            ServiceAccountTarget(
                id = tm["id"]?.toString().orEmpty(),
                title = tm["title"]?.toString().orEmpty(),
                key = tm["key"]?.toString().orEmpty(),
                databaseId = tm["databaseId"]?.toString() ?: "moviznow-app"
            )
        } ?: emptyList()

        val defaultOrder = AppSettings().adminTabsOrder
        val loadedOrder = (data["adminTabsOrder"] as? List<*>)?.mapNotNull { it?.toString() }?.takeIf { it.isNotEmpty() }
            ?: defaultOrder

        return AppSettings(
            headerText = data["headerText"]?.toString() ?: "MovizNow",
            membershipFee = (data["membershipFee"] as? Number)?.toDouble() ?: 200.0,
            movieFee = (data["movieFee"] as? Number)?.toDouble() ?: 50.0,
            seasonFee = (data["seasonFee"] as? Number)?.toDouble() ?: 100.0,
            supportNumber = data["supportNumber"]?.toString() ?: "3416286423",
            accountTitle = data["accountTitle"]?.toString() ?: "Asmat Ullah",
            accountNumber = data["accountNumber"]?.toString() ?: "03416286423",
            defaultAppImage = data["defaultAppImage"]?.toString().orEmpty(),
            paymentDetails = data["paymentDetails"]?.toString().orEmpty(),
            itemsPerPage = (data["itemsPerPage"] as? Number)?.toInt() ?: 20,
            recentViewLimit = (data["recentViewLimit"] as? Number)?.toInt() ?: 20,
            recommendedLimit = (data["recommendedLimit"] as? Number)?.toInt() ?: 12,
            isTrialEnabled = data["isTrialEnabled"] != false,
            isPhoneLoginEnabled = data["isPhoneLoginEnabled"] != false,
            isAdminContactEnabled = data["isAdminContactEnabled"] != false,
            isPaymentEnabled = data["isPaymentEnabled"] != false,
            isMaintenanceModeEnabled = data["isMaintenanceModeEnabled"] == true,
            maintenanceMessage = data["maintenanceMessage"]?.toString() ?: "App is currently under maintenance. Please try again later.",
            maintenanceEndTime = data["maintenanceEndTime"]?.toString(),
            whatsappChannelLink = data["whatsappChannelLink"]?.toString().orEmpty(),
            whatsappClipsLink = data["whatsappClipsLink"]?.toString().orEmpty(),
            scrollingText = data["scrollingText"]?.toString().orEmpty(),
            apkDownloadUrl = data["apkDownloadUrl"]?.toString().orEmpty(),
            apkVersion = data["apkVersion"]?.toString().orEmpty(),
            bankAccounts = banks,
            hiddenAdminTabs = (data["hiddenAdminTabs"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList(),
            adminTabsOrder = loadedOrder,
            emailSettings = emailSettings,
            serviceAccounts = ServiceAccountsConfig(
                sourceKey = saMap?.get("sourceKey")?.toString().orEmpty(),
                targets = saTargets
            ),
            githubToken = data["githubToken"]?.toString().orEmpty(),
            githubRepo = data["githubRepo"]?.toString().orEmpty()
        )
    }

    suspend fun fetchAppSettings(
        forceNetwork: Boolean = false,
        cacheOnly: Boolean = false
    ): Pair<AppSettings, Map<String, Any?>> = withContext(Dispatchers.IO) {
        val cached = LocalAdminCache.loadAppSettingsRaw()
        if (!forceNetwork && cached != null) {
            return@withContext parseAppSettingsFromData(cached) to cached
        }
        if (cacheOnly) {
            return@withContext if (cached != null) parseAppSettingsFromData(cached) to cached else AppSettings() to emptyMap()
        }

        val adminSnap = runCatching {
            db.collection("settings").document("admin_settings").get().await()
        }.getOrNull()
        val appSnap = runCatching {
            db.collection("settings").document("app_settings").get().await()
        }.getOrNull()

        val appData = appSnap?.data ?: emptyMap()
        val adminRawData = adminSnap?.data
        val adminOnly = if (adminRawData != null && adminRawData.isNotEmpty()) {
            CatalogSyncEngine.extractAdminOnlyAppSettingsMap(adminRawData)
        } else {
            CatalogSyncEngine.extractAdminOnlyAppSettingsMap(appData)
        }

        val cachedPub = CatalogSyncEngine.sanitizePublicAppSettingsMap(cached)
        val remotePub = CatalogSyncEngine.sanitizePublicAppSettingsMap(appData)
        val cachedTs = CatalogSyncEngine.extractVersionString(cached?.get("updatedAt"))
        val remoteTs = CatalogSyncEngine.extractVersionString(appData["updatedAt"])

        val merged = linkedMapOf<String, Any?>()
        if (cachedPub.isNotEmpty() && (
                remotePub.isEmpty() ||
                    LocalAdminCache.pendingSettingsUpdates ||
                    CatalogSyncEngine.isPureTimestampOutdated(cachedTs, remoteTs)
                )
        ) {
            merged.putAll(cachedPub)
        } else if (remotePub.isNotEmpty()) {
            merged.putAll(remotePub)
        } else if (cachedPub.isNotEmpty()) {
            merged.putAll(cachedPub)
        }
        merged.putAll(adminOnly)

        if (merged.isEmpty()) {
            return@withContext if (cached != null) parseAppSettingsFromData(cached) to cached else AppSettings() to emptyMap()
        }
        LocalAdminCache.saveAppSettingsRaw(merged)
        parseAppSettingsFromData(merged) to merged
    }

    data class SaveSettingsResult(
        val rawMap: Map<String, Any?>,
        val publicMap: Map<String, Any?>,
        val updatedAt: String
    )

    suspend fun saveAppSettings(settings: AppSettings): SaveSettingsResult = withContext(Dispatchers.IO) {
        val cachedRaw = LocalAdminCache.loadAppSettingsRaw() ?: emptyMap()
        val localMeta = LocalAdminCache.loadChunkMetaVersions()
        val newSettingsVer = CatalogSyncEngine.nextMonotonicUtcVersion(
            localMeta["settings"],
            cachedRaw["updatedAt"]
        )
        val fullMap = CatalogSyncEngine.buildRawSettingsMapFromState(settings, cachedRaw)
        val adminOnly = CatalogSyncEngine.extractAdminOnlyAppSettingsMap(fullMap).apply {
            put("adminUpdatedAt", newSettingsVer)
        }
        val publicOnly = CatalogSyncEngine.sanitizePublicAppSettingsMap(
            fullMap,
            updatedAtOverride = newSettingsVer
        )

        db.collection("settings").document("admin_settings").set(adminOnly).await()

        val mergedRaw = linkedMapOf<String, Any?>().apply {
            putAll(publicOnly)
            putAll(adminOnly)
            put("updatedAt", newSettingsVer)
        }
        LocalAdminCache.saveAppSettingsRaw(mergedRaw)
        localMeta["settings"] = mapOf("updatedAt" to newSettingsVer)
        LocalAdminCache.saveChunkMetaVersions(localMeta)
        LocalAdminCache.pendingSettingsUpdates = true

        SaveSettingsResult(
            rawMap = mergedRaw,
            publicMap = publicOnly,
            updatedAt = newSettingsVer
        )
    }
}
