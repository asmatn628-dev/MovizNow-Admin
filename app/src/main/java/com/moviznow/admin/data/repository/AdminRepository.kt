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
import com.moviznow.admin.data.model.EmailNotificationPrefs
import com.moviznow.admin.data.model.EmailSettingsConfig
import com.moviznow.admin.data.model.FcmNotificationPrefs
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
import com.moviznow.admin.data.model.WhatsAppLookupResult
import com.moviznow.admin.data.model.WhitelistEntry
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

    suspend fun fetchWhitelistedPhones(): Set<String> {
        val snap = db.collection("settings").document("whitelisted_phones").get().await()
        val data = snap.data ?: return emptySet()
        val rawNumbers = listOfNotNull(
            data["numbers"] as? List<*>,
            data["phones"] as? List<*>,
            data["whitelist"] as? List<*>
        ).flatten()
        val fromLists = rawNumbers.mapNotNull { entry ->
            val str = when (entry) {
                is Map<*, *> -> (entry["number"] ?: entry["phone"])?.toString()
                else -> entry?.toString()
            }
            ChunkCodec.standardizePhone(str).takeIf { it.isNotBlank() }
        }
        val fromMap = (data["phoneToUid"] as? Map<*, *>)?.keys?.mapNotNull { k ->
            ChunkCodec.standardizePhone(k?.toString()).takeIf { it.isNotBlank() }
        } ?: emptyList()
        return (fromLists + fromMap).toSet()
    }

    suspend fun fetchWhitelistEntries(users: List<UserProfile>): List<WhitelistEntry> {
        val snap = db.collection("settings").document("whitelisted_phones").get().await()
        val data = snap.data ?: return emptyList()
        val rawNumbers = listOfNotNull(
            data["numbers"] as? List<*>,
            data["phones"] as? List<*>,
            data["whitelist"] as? List<*>
        ).flatten()
        val phoneToUid = (data["phoneToUid"] as? Map<*, *>) ?: emptyMap<Any?, Any?>()
        val seen = linkedMapOf<String, WhitelistEntry>()

        for (entry in rawNumbers) {
            val rawStr = when (entry) {
                is Map<*, *> -> {
                    val num = (entry["number"] ?: entry["phone"])?.toString().orEmpty()
                    val uid = entry["uid"]?.toString().orEmpty()
                    if (uid.isNotBlank()) "$num:$uid" else num
                }
                else -> entry?.toString().orEmpty()
            }.trim()
            if (rawStr.isBlank()) continue
            val parts = rawStr.split(":")
            val phonePart = ChunkCodec.standardizePhone(parts.firstOrNull())
            if (phonePart.isBlank()) continue
            val mapUid = (phoneToUid[phonePart] ?: phoneToUid[phonePart.filter { it.isDigit() }])?.toString().orEmpty()
            val uidPart = parts.getOrNull(1)?.trim().orEmpty().ifBlank { mapUid }
            val matchedUser = users.find {
                (uidPart.isNotBlank() && !uidPart.startsWith("pending_") && it.uid == uidPart) ||
                    ChunkCodec.standardizePhone(it.phone) == phonePart
            }
            seen[phonePart] = WhitelistEntry(
                rawEntry = rawStr,
                phone = phonePart,
                uid = matchedUser?.uid ?: uidPart,
                isPendingUid = uidPart.startsWith("pending_") || (matchedUser == null && uidPart.isBlank()),
                displayName = matchedUser?.displayName?.takeIf { it.isNotBlank() },
                email = matchedUser?.email?.takeIf { it.isNotBlank() && !it.endsWith("@moviznow.com") },
                status = matchedUser?.status
            )
        }
        return seen.values.toList()
    }

    suspend fun fetchFcmRegistry(): Pair<Set<String>, Set<String>> {
        val uids = mutableSetOf<String>()
        val emails = mutableSetOf<String>()
        val snap = db.collection("fcm_tokens").get().await()
        for (doc in snap.documents) {
            if (!doc.id.startsWith("registry")) continue
            val tokensMap = doc.data?.get("tokens") as? Map<*, *> ?: continue
            for ((_, rawVal) in tokensMap) {
                val entry = rawVal as? Map<*, *> ?: continue
                entry["u"]?.toString()?.takeIf { it.isNotBlank() }?.let { uids.add(it) }
                entry["e"]?.toString()?.trim()?.lowercase(Locale.US)?.takeIf { it.isNotBlank() }?.let { emails.add(it) }
            }
        }
        return uids to emails
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun fetchUserReviews(): List<UserReview> {
        val snap = db.collection("review_chunks").document("main").get().await()
        if (!snap.exists()) return emptyList()
        val items = snap.data?.get("items") as? Map<String, Any?> ?: return emptyList()
        return items.values.mapNotNull { raw ->
            val m = raw as? Map<*, *> ?: return@mapNotNull null
            UserReview(
                id = m["id"]?.toString().orEmpty(),
                userId = (m["userId"] ?: m["uid"])?.toString().orEmpty(),
                userName = m["userName"]?.toString().orEmpty(),
                userEmail = m["userEmail"]?.toString().orEmpty(),
                rating = (m["rating"] as? Number)?.toInt() ?: 5,
                comment = m["comment"]?.toString().orEmpty(),
                date = m["date"]?.toString().orEmpty()
            )
        }.sortedByDescending { it.date }
    }

    suspend fun fetchChunkMetaDoc(): Map<String, Any?> {
        val snap = db.collection("chunk_meta").document("versions").get().await()
        return snap.data?.toMap() ?: emptyMap()
    }

    suspend fun saveChunkMetaDoc(updatedFields: Map<String, Any?>, deletedKeys: Set<String>) {
        val payload = updatedFields.toMutableMap()
        deletedKeys.forEach { k -> payload[k] = FieldValue.delete() }
        if (payload.isEmpty()) return
        db.collection("chunk_meta").document("versions").set(payload, SetOptions.merge()).await()
    }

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

            val rawVb = (m["vb"] ?: m["verifiedBy"])?.toString()
            val resolvedVb = if (rawVb == "ai") "AI Auto-Approval" else rawVb
            val rawScreenshot = m["paymentScreenshotUrl"]?.toString()?.takeIf { !it.startsWith("data:") }
            val aicVal = (m["aic"] ?: m["aiConfidence"])?.toString()

            OrderRecord(
                id = m["id"]?.toString().orEmpty(),
                userId = m["userId"]?.toString()?.ifBlank { uid } ?: uid,
                userName = m["userName"]?.toString()?.ifBlank { null }
                    ?: data["displayName"]?.toString()?.ifBlank { null }
                    ?: email.substringBefore("@").ifBlank { "User" },
                userEmail = m["userEmail"]?.toString()?.ifBlank { email } ?: email,
                userRole = m["userRole"]?.toString()?.ifBlank { null } ?: data["role"]?.toString() ?: "user",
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
                paymentScreenshotUrl = rawScreenshot,
                senderBank = (m["bank"] ?: m["senderBank"])?.toString(),
                paymentMethodId = m["paymentMethodId"]?.toString(),
                paymentMethodName = m["paymentMethodName"]?.toString(),
                verifiedBy = resolvedVb,
                verifiedAt = m["verifiedAt"]?.toString(),
                matchedEmailId = m["matchedEmailId"]?.toString(),
                matchedEmailSubject = m["matchedEmailSubject"]?.toString(),
                matchedEmailSnippet = m["matchedEmailSnippet"]?.toString(),
                matchedEmailDate = m["matchedEmailDate"]?.toString(),
                aiVerificationAttempted = m["aiVerificationAttempted"] == true || !aicVal.isNullOrBlank(),
                aiVerificationReason = m["aiVerificationReason"]?.toString(),
                aiConfidence = aicVal,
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

        val rawNotifPrefs = data["notificationPreferences"] as? Map<*, *>
        val rawFcm = rawNotifPrefs?.get("fcm") as? Map<*, *>
        val rawEmail = rawNotifPrefs?.get("email") as? Map<*, *>
        val notifPrefs = NotificationPreferences(
            fcm = FcmNotificationPrefs(
                enabled = (rawFcm?.get("enabled") as? Boolean) ?: (data["notification"]?.toString() != "no" && data["isFcmDisabled"] != true),
                newContent = (rawFcm?.get("newContent") as? Boolean) ?: true,
                membershipAlerts = (rawFcm?.get("membershipAlerts") as? Boolean)
                    ?: (rawFcm?.get("membershipExpiry") as? Boolean) ?: true,
                orders = (rawFcm?.get("orders") as? Boolean) ?: true
            ),
            email = EmailNotificationPrefs(
                enabled = (rawEmail?.get("enabled") as? Boolean)
                    ?: (data["emailNotificationsEnabled"] != false && data["emailNotificationsDisabled"] != true && data["unsubscribed"] != true),
                loginAlerts = (rawEmail?.get("loginAlerts") as? Boolean) ?: true,
                newContent = (rawEmail?.get("newContent") as? Boolean) ?: true,
                membershipAlerts = (rawEmail?.get("membershipAlerts") as? Boolean)
                    ?: (rawEmail?.get("membershipExpiry") as? Boolean) ?: true,
                orders = (rawEmail?.get("orders") as? Boolean) ?: true
            )
        )

        val isGoogle = email.isNotBlank() && !email.endsWith("@moviznow.com")
        val rawUser = UserProfile(
            uid = data["uid"]?.toString()?.ifBlank { uid } ?: uid,
            email = email,
            displayName = data["displayName"]?.toString().orEmpty(),
            photoURL = data["photoURL"]?.toString(),
            role = data["role"]?.toString() ?: "user",
            status = data["status"]?.toString() ?: "pending",
            previousStatus = data["previousStatus"]?.toString(),
            phone = rawPhone,
            city = data["city"]?.toString(),
            gender = data["gender"]?.toString(),
            dob = data["dob"]?.toString(),
            preferredLanguage = data["preferredLanguage"]?.toString(),
            referredBy = data["referredBy"]?.toString(),
            expiryDate = data["expiryDate"]?.toString(),
            assignedContent = (data["assignedContent"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList(),
            permissions = (data["permissions"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList(),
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
            notificationPreferences = notifPrefs,
            web = data["web"] == true,
            android = data["android"] == true,
            conshare = data["conshare"] == true,
            isUserManager = data["isUserManager"] == true,
            managedBy = data["managedBy"]?.toString(),
            deviceOs = deviceMap?.get("os")?.toString(),
            deviceModel = deviceMap?.get("model")?.toString(),
            deviceType = deviceMap?.get("type")?.toString(),
            orders = ordersList,
            movieRequests = reqList,
            reportedLinks = reportedList,
            isWhitelisted = stdPhone.isNotBlank() && whitelistedPhones.contains(stdPhone),
            hasPassword = data["hasPassword"] == true,
            requirePasswordReset = data["requirePasswordReset"] == true,
            isGoogleUser = isGoogle,
            rawFields = data.toMap()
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
        expiryDate: String?,
        managedBy: String? = null
    ): UserProfile {
        val nowIso = ChunkCodec.getNowUtcIso()
        val stdPhone = ChunkCodec.standardizePhone(phone)
        val cleanEmail = email.trim().ifBlank {
            val digits = stdPhone.filter { it.isDigit() }
            if (digits.isNotBlank()) "$digits@moviznow.com" else "user_${System.currentTimeMillis()}@moviznow.com"
        }
        val newUid = "pending_${System.currentTimeMillis()}"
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
            put("sessionsCount", 0)
            put("timeSpent", 0L)
            if (stdPhone.isNotBlank()) put("phone", stdPhone)
            if (!city.isNullOrBlank()) put("city", city.trim())
            if (!expiryDate.isNullOrBlank()) put("expiryDate", ChunkCodec.toPktEndOfDayIso(expiryDate))
            if (!managedBy.isNullOrBlank()) put("managedBy", managedBy)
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
                expiryDate = payload["expiryDate"]?.toString(),
                managedBy = managedBy,
                createdAt = nowIso,
                updatedAt = nowIso,
                lastActive = nowIso,
                isWhitelisted = stdPhone.isNotBlank(),
                isGoogleUser = !cleanEmail.endsWith("@moviznow.com"),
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
            writeMap.remove("__DELETE_FIELD__")
            writeMap["uid"] = uid
            writeMap["updatedAt"] = nowIso
            if (!writeMap.containsKey("lastActive")) {
                writeMap["lastActive"] = nowIso
            }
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

    suspend fun toggleWhitelistPhone(phone: String, uid: String?, whitelist: Boolean): Boolean {
        val std = ChunkCodec.standardizePhone(phone)
        if (std.isBlank()) return false
        val docRef = db.collection("settings").document("whitelisted_phones")
        val snap = docRef.get().await()
        val existing = (snap.get("numbers") as? List<*>)?.mapNotNull { it?.toString() }?.toMutableList() ?: mutableListOf()

        val filtered = existing.filterNot { entry ->
            val entryPhone = ChunkCodec.standardizePhone(entry)
            entryPhone == std
        }.toMutableList()

        if (whitelist) {
            val resolvedUid = uid?.takeIf { it.isNotBlank() } ?: "pending_${System.currentTimeMillis()}"
            filtered.add("$std:$resolvedUid")
        }

        docRef.set(
            mapOf("numbers" to filtered, "updatedAt" to ChunkCodec.getNowUtcIso()),
            SetOptions.merge()
        ).await()
        return whitelist
    }

    suspend fun removeWhitelistEntry(phoneOrRaw: String) {
        val std = ChunkCodec.standardizePhone(phoneOrRaw)
        val digits = phoneOrRaw.filter { it.isDigit() }
        val docRef = db.collection("settings").document("whitelisted_phones")
        val snap = docRef.get().await()
        if (!snap.exists()) return
        val existing = (snap.get("numbers") as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList()
        val filtered = existing.filterNot { entry ->
            val eStd = ChunkCodec.standardizePhone(entry)
            entry == phoneOrRaw || (std.isNotBlank() && eStd == std)
        }
        val updates = mutableMapOf<String, Any>(
            "numbers" to filtered,
            "updatedAt" to ChunkCodec.getNowUtcIso()
        )
        if (std.isNotBlank()) updates["phoneToUid.$std"] = FieldValue.delete()
        if (digits.isNotBlank()) updates["phoneToUid.$digits"] = FieldValue.delete()
        docRef.set(updates, SetOptions.merge()).await()
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun reassignContentAddedBy(fromUid: String, toUid: String): Int {
        if (fromUid.isBlank() || toUid.isBlank() || fromUid == toUid) return 0
        val snap = db.collection("content_chunks").get().await()
        var updatedCount = 0
        for (doc in snap.documents) {
            val items = doc.data?.get("items") as? Map<String, Any?> ?: continue
            val patch = mutableMapOf<String, Any>()
            for ((cid, raw) in items) {
                val itemMap = (raw as? Map<String, Any?>)?.toMutableMap() ?: continue
                val addedBy = (itemMap["uid"] ?: itemMap["addedBy"])?.toString()
                if (addedBy == fromUid) {
                    itemMap["uid"] = toUid
                    itemMap["addedBy"] = toUid
                    patch["items.$cid"] = itemMap
                    updatedCount++
                }
            }
            if (patch.isNotEmpty()) {
                db.collection("content_chunks").document(doc.id).update(patch).await()
            }
        }
        return updatedCount
    }

    suspend fun deleteUsersImmediate(uids: List<String>, adminUid: String, phonesToRemove: List<String> = emptyList()) {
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
        phonesToRemove.forEach { p ->
            runCatching { removeWhitelistEntry(p) }
        }
        val metaMap = uids.associateWith { -1 }
        db.collection("chunk_meta").document("versions").set(
            mapOf("users" to metaMap, "users_version" to System.currentTimeMillis()),
            SetOptions.merge()
        ).await()
    }

    private fun toMinimalOrderMap(o: Map<String, Any?>): Map<String, Any> {
        val rawAmt = o["amt"] ?: o["amount"]
        val amtVal = (rawAmt as? Number)?.toDouble() ?: rawAmt?.toString()?.toDoubleOrNull() ?: 0.0
        val out = mutableMapOf<String, Any>(
            "id" to (o["id"]?.toString().orEmpty()),
            "amt" to amtVal,
            "type" to (if (o["type"]?.toString() == "content") "content" else "membership"),
            "status" to ((o["status"] ?: o["st"])?.toString() ?: "pending"),
            "cat" to ((o["cat"] ?: o["createdAt"])?.toString()?.ifBlank { ChunkCodec.getNowUtcIso() } ?: ChunkCodec.getNowUtcIso())
        )
        ((o["m"] ?: o["months"]) as? Number)?.toInt()?.let { out["m"] = it }
        (o["trx"] ?: o["trxId"])?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { out["trx"] = it }
        (o["dt"] ?: o["pdt"] ?: o["paymentDateTime"])?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { out["dt"] = it }
        (o["plan"] ?: o["planName"])?.toString()?.takeIf { it.isNotBlank() }?.let { out["plan"] = it }
        (o["role"] ?: o["planRole"])?.toString()?.takeIf { it.isNotBlank() }?.let { out["role"] = it }
        val itemsList = o["items"] as? List<*>
        if (!itemsList.isNullOrEmpty()) {
            out["items"] = itemsList.mapNotNull { itm ->
                val cm = itm as? Map<*, *> ?: return@mapNotNull null
                buildMap<String, Any> {
                    (cm["id"] ?: cm["contentId"])?.toString()?.let { put("id", it) }
                    cm["contentId"]?.toString()?.let { put("contentId", it) }
                    cm["title"]?.toString()?.let { put("title", it) }
                    cm["type"]?.toString()?.let { put("type", it) }
                    put("price", (cm["price"] as? Number)?.toDouble() ?: 0.0)
                    cm["seasonId"]?.toString()?.let { put("seasonId", it) }
                    (cm["seasonNumber"] as? Number)?.toInt()?.let { put("seasonNumber", it) }
                }
            }
        }
        (o["acc"] ?: o["accountTitle"])?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { out["acc"] = it }
        (o["acc4"] ?: o["accountNumberLast4"])?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { out["acc4"] = it.takeLast(4) }
        (o["bank"] ?: o["senderBank"])?.toString()?.trim()?.takeIf { it.isNotEmpty() }?.let { out["bank"] = it }
        val vbVal = (o["vb"] ?: o["verifiedBy"])?.toString()?.takeIf { it.isNotBlank() }
        if (vbVal != null) {
            out["vb"] = if (vbVal == "AI Auto-Approval" || vbVal == "AI Gemini Auto-Approval" || vbVal == "ai") "ai" else vbVal
        }
        (o["aic"] ?: o["aiConfidence"])?.toString()?.takeIf { it.isNotBlank() }?.let { out["aic"] = it }
        return out
    }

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
                targetOrder = o.toMap()
                toMinimalOrderMap(o)
            } else {
                toMinimalOrderMap(o)
            }
        }

        val nowIso = ChunkCodec.getNowUtcIso()
        val updates = mutableMapOf<String, Any>(
            "orders" to updatedOrders,
            "updatedAt" to nowIso,
            "lastActive" to nowIso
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
                updates["trialActivated"] = true
                updates["expiryNoticeSent"] = false
                updates["expiryNoticeSentDate"] = FieldValue.delete()
                updates["lastExpiryNoticeFor"] = FieldValue.delete()
                updates["lastExpiryNoticeSentAt"] = FieldValue.delete()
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
                val curRole = data["role"]?.toString().orEmpty()
                if (curRole in listOf("user", "trial", "basic", "selected_content", "")) {
                    updates["role"] = "vip"
                }
            }
        }

        userRef.set(updates, SetOptions.merge()).await()
        db.collection("chunk_meta").document("versions").set(
            mapOf("users" to mapOf(userId to nowIso), "users_version" to System.currentTimeMillis()),
            SetOptions.merge()
        ).await()

        val finalPhone = updates["phone"]?.toString() ?: data["phone"]?.toString()
        if (newStatus == "approved" && !finalPhone.isNullOrBlank()) {
            runCatching { toggleWhitelistPhone(finalPhone, userId, true) }
        }

        if (newStatus == "approved" && targetOrder != null) {
            val orderType = targetOrder!!["type"]?.toString() ?: "membership"
            val rawAmt = targetOrder!!["amt"] ?: targetOrder!!["amount"]
            val orderAmt = (rawAmt as? Number)?.toDouble() ?: rawAmt?.toString()?.toDoubleOrNull() ?: 0.0
            val customerName = targetOrder!!["userName"]?.toString()?.takeIf { it.isNotBlank() }
                ?: data["displayName"]?.toString()?.takeIf { it.isNotBlank() }
                ?: "Unknown User"

            // Record in Income Management (single document: income/data) matching OrdersManagement.tsx
            runCatching {
                val incomeDocRef = db.collection("income").document("data")
                val incomeRecord = mapOf(
                    "id" to "inc_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(5)}",
                    "orderId" to orderId,
                    "userId" to userId,
                    "amount" to orderAmt,
                    "description" to "${if (orderType == "membership") "Membership Renewal" else "Content Purchase"} ($orderId)",
                    "date" to nowIso,
                    "userName" to customerName
                )
                try {
                    incomeDocRef.update(
                        mapOf(
                            "records" to FieldValue.arrayUnion(incomeRecord),
                            "updatedAt" to nowIso
                        )
                    ).await()
                } catch (_: Exception) {
                    incomeDocRef.set(
                        mapOf("records" to listOf(incomeRecord), "updatedAt" to nowIso),
                        SetOptions.merge()
                    ).await()
                }
            }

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
                if (!trxId.isNullOrBlank()) o["trx"] = trxId.trim() else { o.remove("trx"); o.remove("trxId") }
                if (!senderBank.isNullOrBlank()) o["bank"] = senderBank.trim() else { o.remove("bank"); o.remove("senderBank") }
                if (!accountTitle.isNullOrBlank()) o["acc"] = accountTitle.trim() else { o.remove("acc"); o.remove("accountTitle") }
                if (!accountNumberLast4.isNullOrBlank()) o["acc4"] = accountNumberLast4.trim().takeLast(4) else { o.remove("acc4"); o.remove("accountNumberLast4") }
                if (!paymentDateTime.isNullOrBlank()) o["dt"] = paymentDateTime.trim() else { o.remove("dt"); o.remove("pdt"); o.remove("paymentDateTime") }
                toMinimalOrderMap(o)
            } else {
                toMinimalOrderMap(o)
            }
        }
        val nowIso = ChunkCodec.getNowUtcIso()
        userRef.set(
            mapOf("orders" to updatedOrders, "updatedAt" to nowIso),
            SetOptions.merge()
        ).await()
        db.collection("chunk_meta").document("versions").set(
            mapOf("users" to mapOf(userId to nowIso), "users_version" to System.currentTimeMillis()),
            SetOptions.merge()
        ).await()
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun deleteOrderOnUser(userId: String, orderId: String) {
        val userRef = db.collection("users").document(userId)
        val snap = userRef.get().await()
        val data = snap.data ?: throw Exception("User not found")
        val rawOrders = (data["orders"] as? List<*>)?.mapNotNull { (it as? Map<String, Any?>)?.toMutableMap() } ?: emptyList()
        val filtered = rawOrders
            .filterNot { it["id"]?.toString() == orderId }
            .map { toMinimalOrderMap(it) }
        val nowIso = ChunkCodec.getNowUtcIso()
        userRef.set(
            mapOf("orders" to filtered, "updatedAt" to nowIso),
            SetOptions.merge()
        ).await()
        db.collection("chunk_meta").document("versions").set(
            mapOf("users" to mapOf(userId to nowIso), "users_version" to System.currentTimeMillis()),
            SetOptions.merge()
        ).await()
    }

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

        db.collection("chunk_meta").document("versions").set(
            mapOf("content_chunks" to mapOf(targetChunk to System.currentTimeMillis()), "content_version" to System.currentTimeMillis()),
            SetOptions.merge()
        ).await()

        return updatedItem
    }

    suspend fun deleteContentItem(item: ContentItem) {
        val chunkDocId = if (!item.chunkId.isNullOrBlank()) {
            if (item.chunkId.startsWith("content_chunk_")) item.chunkId else "content_chunk_${item.chunkId}"
        } else return

        db.collection("content_chunks").document(chunkDocId)
            .update("items.${item.id}", FieldValue.delete())
            .await()

        db.collection("chunk_meta").document("versions").set(
            mapOf("content_chunks" to mapOf(chunkDocId to System.currentTimeMillis()), "content_version" to System.currentTimeMillis()),
            SetOptions.merge()
        ).await()
    }

    suspend fun batchSaveContentItems(items: List<ContentItem>): List<ContentItem> {
        if (items.isEmpty()) return emptyList()
        val nowIso = ChunkCodec.getNowUtcIso()
        val existingChunksSnap = if (items.any { it.chunkId.isNullOrBlank() }) {
            db.collection("content_chunks").get().await()
        } else null

        val chunkCounts = mutableMapOf<String, Int>()
        existingChunksSnap?.documents?.forEach { d ->
            chunkCounts[d.id] = (d.get("items") as? Map<*, *>)?.size ?: 0
        }

        val updatedList = mutableListOf<ContentItem>()
        val perChunkItems = mutableMapOf<String, MutableMap<String, Any>>()

        items.forEach { rawItem ->
            val finalId = rawItem.id.ifBlank {
                "${if (rawItem.type == "series") "ser" else "mov"}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}"
            }
            val chunkDocId = if (!rawItem.chunkId.isNullOrBlank()) {
                if (rawItem.chunkId.startsWith("content_chunk_")) rawItem.chunkId else "content_chunk_${rawItem.chunkId}"
            } else {
                val prefix = if (rawItem.type == "series") "content_chunk_series_" else "content_chunk_movie_"
                val max = if (rawItem.type == "series") 200 else 500
                val candidate = chunkCounts.keys
                    .filter { it.startsWith(prefix) }
                    .sorted()
                    .firstOrNull { (chunkCounts[it] ?: 0) < max }
                    ?: "${prefix}${chunkCounts.keys.count { it.startsWith(prefix) }}"
                chunkCounts[candidate] = (chunkCounts[candidate] ?: 0) + 1
                candidate
            }

            val prepared = rawItem.copy(
                id = finalId,
                chunkId = chunkDocId.removePrefix("content_chunk_"),
                createdAt = rawItem.createdAt.ifBlank { nowIso },
                updatedAt = nowIso
            )
            updatedList.add(prepared)
            perChunkItems.getOrPut(chunkDocId) { mutableMapOf() }[finalId] = ChunkCodec.minifyContent(prepared)
        }

        val versionMap = mutableMapOf<String, Any>()
        val nowMs = System.currentTimeMillis()
        perChunkItems.forEach { (chunkDocId, mapForChunk) ->
            db.collection("content_chunks").document(chunkDocId).set(
                mapOf("items" to mapForChunk),
                SetOptions.merge()
            ).await()
            versionMap[chunkDocId] = nowMs
        }
        db.collection("chunk_meta").document("versions").set(
            mapOf("content_chunks" to versionMap, "content_version" to nowMs),
            SetOptions.merge()
        ).await()
        return updatedList
    }

    suspend fun deleteMultipleContents(items: List<ContentItem>) {
        if (items.isEmpty()) return
        val byChunk = mutableMapOf<String, MutableList<String>>()
        items.forEach { item ->
            val rawChunk = item.chunkId ?: return@forEach
            val docId = if (rawChunk.startsWith("content_chunk_")) rawChunk else "content_chunk_$rawChunk"
            byChunk.getOrPut(docId) { mutableListOf() }.add(item.id)
        }
        if (byChunk.isEmpty()) return
        val versionMap = mutableMapOf<String, Any>()
        val nowMs = System.currentTimeMillis()
        byChunk.forEach { (chunkDocId, ids) ->
            val patch = ids.associate { "items.$it" to FieldValue.delete() }
            db.collection("content_chunks").document(chunkDocId).update(patch).await()
            versionMap[chunkDocId] = nowMs
        }
        db.collection("chunk_meta").document("versions").set(
            mapOf("content_chunks" to versionMap, "content_version" to nowMs),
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
            listType == "zip" && seasonIndex == null -> {
                val next = if (replacement == null) content.fullSeasonZip.filterIndexed { i, _ -> i != linkIndex }
                else content.fullSeasonZip.mapIndexed { i, l -> if (i == linkIndex) replacement else l }
                content.copy(fullSeasonZip = next)
            }
            listType == "mkv" && seasonIndex == null -> {
                val next = if (replacement == null) content.fullSeasonMkv.filterIndexed { i, _ -> i != linkIndex }
                else content.fullSeasonMkv.mapIndexed { i, l -> if (i == linkIndex) replacement else l }
                content.copy(fullSeasonMkv = next)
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

    suspend fun addLinkToContent(
        content: ContentItem,
        listType: String,
        seasonIndex: Int?,
        episodeIndex: Int?,
        newLink: LinkDef
    ): ContentItem {
        val linkWithId = if (newLink.id.isBlank()) {
            newLink.copy(id = "lnk_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(4)}")
        } else newLink
        val updatedContent = when {
            content.type == "movie" || listType == "movie" -> {
                content.copy(movieLinks = content.movieLinks + linkWithId)
            }
            listType == "zip" && seasonIndex == null -> {
                content.copy(fullSeasonZip = content.fullSeasonZip + linkWithId)
            }
            listType == "mkv" && seasonIndex == null -> {
                content.copy(fullSeasonMkv = content.fullSeasonMkv + linkWithId)
            }
            seasonIndex != null && seasonIndex in content.seasons.indices -> {
                val targetSeason = content.seasons[seasonIndex]
                val nextSeason = when (listType) {
                    "zip" -> targetSeason.copy(zipLinks = targetSeason.zipLinks + linkWithId)
                    "mkv" -> targetSeason.copy(mkvLinks = targetSeason.mkvLinks + linkWithId)
                    "episode" -> {
                        if (episodeIndex != null && episodeIndex in targetSeason.episodes.indices) {
                            val ep = targetSeason.episodes[episodeIndex]
                            val nextEps = targetSeason.episodes.mapIndexed { i, e ->
                                if (i == episodeIndex) e.copy(links = e.links + linkWithId) else e
                            }
                            targetSeason.copy(episodes = nextEps)
                        } else targetSeason
                    }
                    else -> targetSeason
                }
                content.copy(seasons = content.seasons.mapIndexed { i, s -> if (i == seasonIndex) nextSeason else s })
            }
            else -> content
        }
        return saveContentItem(updatedContent)
    }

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

    suspend fun saveGenresOrder(reordered: List<Genre>) {
        val batch = db.batch()
        reordered.forEach { g ->
            batch.set(db.collection("genres").document(g.id), mapOf("id" to g.id, "name" to g.name, "order" to g.order))
        }
        batch.commit().await()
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

    suspend fun saveLanguagesOrder(reordered: List<Language>) {
        val batch = db.batch()
        reordered.forEach { l ->
            batch.set(db.collection("languages").document(l.id), mapOf("id" to l.id, "name" to l.name, "order" to l.order))
        }
        batch.commit().await()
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

    suspend fun saveQualitiesOrder(reordered: List<Quality>) {
        val batch = db.batch()
        reordered.forEach { q ->
            val data = mutableMapOf<String, Any>("id" to q.id, "name" to q.name, "order" to q.order)
            if (!q.color.isNullOrBlank()) data["color"] = q.color
            batch.set(db.collection("qualities").document(q.id), data)
        }
        batch.commit().await()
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

    suspend fun deleteNotificationHistoryItem(id: String) {
        val snap = db.collection("notification_chunks").get().await()
        for (doc in snap.documents) {
            val items = doc.data?.get("items") as? Map<*, *> ?: continue
            if (items.containsKey(id)) {
                db.collection("notification_chunks").document(doc.id).update("items.$id", FieldValue.delete()).await()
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

    @Suppress("UNCHECKED_CAST")
    suspend fun fetchAppSettings(): Pair<AppSettings, Map<String, Any?>> {
        val snap = db.collection("settings").document("app_settings").get().await()
        val data = snap.data ?: emptyMap()
        val banks = (data["bankAccounts"] as? List<*>)?.mapNotNull { item ->
            val m = item as? Map<*, *> ?: return@mapNotNull null
            BankAccount(
                id = m["id"]?.toString().orEmpty(),
                name = m["name"]?.toString().orEmpty(),
                accountNumber = m["accountNumber"]?.toString().orEmpty(),
                accountTitle = m["accountTitle"]?.toString().orEmpty(),
                color = m["color"]?.toString()?.ifBlank { "#10B981" } ?: "#10B981",
                labelColor = m["labelColor"]?.toString().orEmpty(),
                textColor = m["textColor"]?.toString()?.ifBlank { "#FFFFFF" } ?: "#FFFFFF",
                iconUrl = m["iconUrl"]?.toString().orEmpty(),
                allowAutoApproval = m["allowAutoApproval"] != false
            )
        } ?: emptyList()

        val emailMap = data["emailSettings"] as? Map<*, *>
        val emailConfig = if (emailMap != null) {
            EmailSettingsConfig(
                resendApiKey = emailMap["resendApiKey"]?.toString().orEmpty(),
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
        } else EmailSettingsConfig()

        val saMap = data["serviceAccounts"] as? Map<*, *>
        val targets = (saMap?.get("targets") as? List<*>)?.mapIndexedNotNull { idx, item ->
            val m = item as? Map<*, *> ?: return@mapIndexedNotNull null
            val rawTitle = m["title"]?.toString()?.takeIf { it.isNotBlank() }
                ?: m["name"]?.toString()?.takeIf { it.isNotBlank() }
                ?: "Target ${idx + 1}"
            ServiceAccountTarget(
                id = m["id"]?.toString()?.ifBlank { "tgt_$idx" } ?: "tgt_$idx",
                title = rawTitle,
                databaseId = m["databaseId"]?.toString()?.ifBlank { "(default)" } ?: "(default)",
                key = m["key"]?.toString().orEmpty()
            )
        } ?: emptyList()
        val saConfig = ServiceAccountsConfig(
            sourceKey = saMap?.get("sourceKey")?.toString().orEmpty(),
            targets = targets
        )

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
            maintenanceEndTime = data["maintenanceEndTime"]?.toString()?.takeIf { it.isNotBlank() && it != "null" },
            whatsappChannelLink = data["whatsappChannelLink"]?.toString().orEmpty(),
            whatsappClipsLink = data["whatsappClipsLink"]?.toString().orEmpty(),
            bankAccounts = banks,
            adminTabsOrder = (data["adminTabsOrder"] as? List<*>)?.mapNotNull { it?.toString() }
                ?.takeIf { it.isNotEmpty() }
                ?: AppSettings().adminTabsOrder,
            hiddenAdminTabs = (data["hiddenAdminTabs"] as? List<*>)?.mapNotNull { it?.toString() } ?: emptyList(),
            emailSettings = emailConfig,
            serviceAccounts = saConfig
        )
        return settings to data
    }

    suspend fun saveAppSettings(settings: AppSettings) {
        val nowIso = ChunkCodec.getNowUtcIso()
        val serializedBanks = settings.bankAccounts.map { b ->
            buildMap<String, Any> {
                put("id", b.id.ifBlank { "bank_${System.currentTimeMillis()}" })
                put("name", b.name.trim())
                put("accountNumber", b.accountNumber.trim())
                put("accountTitle", b.accountTitle.trim())
                put("color", b.color.ifBlank { "#10B981" })
                if (b.labelColor.isNotBlank()) put("labelColor", b.labelColor.trim())
                put("textColor", b.textColor.ifBlank { "#FFFFFF" })
                if (b.iconUrl.isNotBlank()) put("iconUrl", b.iconUrl.trim())
                put("allowAutoApproval", b.allowAutoApproval)
            }
        }
        val serializedEmail = mapOf(
            "resendApiKey" to settings.emailSettings.resendApiKey.trim(),
            "smtpHost" to settings.emailSettings.smtpHost.trim(),
            "smtpPort" to settings.emailSettings.smtpPort,
            "smtpUser" to settings.emailSettings.smtpUser.trim(),
            "smtpPass" to settings.emailSettings.smtpPass,
            "smtpSecure" to settings.emailSettings.smtpSecure,
            "senderName" to settings.emailSettings.senderName.trim(),
            "senderEmail" to settings.emailSettings.senderEmail.trim(),
            "enableWelcomeEmail" to settings.emailSettings.enableWelcomeEmail,
            "enableNewContentEmail" to settings.emailSettings.enableNewContentEmail
        )
        val serializedTargets = settings.serviceAccounts.targets.map { t ->
            mapOf(
                "id" to t.id.ifBlank { "tgt_${System.currentTimeMillis()}" },
                "title" to t.title.trim(),
                "name" to t.title.trim(),
                "databaseId" to t.databaseId.trim().ifBlank { "(default)" },
                "key" to t.key.trim()
            )
        }
        val serializedSa = mapOf(
            "sourceKey" to settings.serviceAccounts.sourceKey.trim(),
            "targets" to serializedTargets
        )
        val updates = buildMap<String, Any> {
            put("headerText", settings.headerText)
            put("membershipFee", settings.membershipFee)
            put("movieFee", settings.movieFee)
            put("seasonFee", settings.seasonFee)
            put("supportNumber", settings.supportNumber)
            put("accountTitle", settings.accountTitle)
            put("accountNumber", settings.accountNumber)
            put("defaultAppImage", settings.defaultAppImage)
            put("paymentDetails", settings.paymentDetails)
            put("scrollingText", settings.scrollingText)
            put("itemsPerPage", settings.itemsPerPage)
            put("recentViewLimit", settings.recentViewLimit)
            put("recommendedLimit", settings.recommendedLimit)
            put("isTrialEnabled", settings.isTrialEnabled)
            put("isPhoneLoginEnabled", settings.isPhoneLoginEnabled)
            put("isAdminContactEnabled", settings.isAdminContactEnabled)
            put("isPaymentEnabled", settings.isPaymentEnabled)
            put("isMaintenanceModeEnabled", settings.isMaintenanceModeEnabled)
            put("maintenanceMessage", settings.maintenanceMessage)
            put("maintenanceEndTime", settings.maintenanceEndTime.orEmpty())
            put("whatsappChannelLink", settings.whatsappChannelLink)
            put("whatsappClipsLink", settings.whatsappClipsLink)
            put("bankAccounts", serializedBanks)
            put("adminTabsOrder", settings.adminTabsOrder)
            put("hiddenAdminTabs", settings.hiddenAdminTabs)
            put("emailSettings", serializedEmail)
            put("serviceAccounts", serializedSa)
            put("updatedAt", nowIso)
        }
        db.collection("settings").document("app_settings").set(updates, SetOptions.merge()).await()
        db.collection("chunk_meta").document("versions").set(
            mapOf("settings" to mapOf("updatedAt" to nowIso)),
            SetOptions.merge()
        ).await()
    }
}
