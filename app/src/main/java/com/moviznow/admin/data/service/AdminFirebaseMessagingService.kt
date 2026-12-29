package com.moviznow.admin.data.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.moviznow.admin.MainActivity
import com.moviznow.admin.R
import com.google.android.gms.tasks.Tasks
import com.moviznow.admin.data.firebase.ChunkCodec
import com.moviznow.admin.data.firebase.MovizNowFirebase
import com.moviznow.admin.data.local.ContactsSnapshotManager
import com.moviznow.admin.data.local.LocalAdminCache
import com.moviznow.admin.data.local.LocalContactsManager
import com.moviznow.admin.data.model.AppNotification
import com.moviznow.admin.data.remote.ApiClient
import com.moviznow.admin.data.repository.AdminRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

class AdminFirebaseMessagingService : FirebaseMessagingService() {

    companion object {
        private const val TAG = "AdminFCMService"
        const val CHANNEL_ID = "moviznow_notifications"
        const val CHANNEL_ADMIN_ORDERS = "moviznow_admin_orders"
        const val EXTRA_NOTIFICATION_ID = "notification_id"
        private val notificationIdSeq = AtomicInteger(5000)
        private val imageClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build()
        }

        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val channels = listOf(
                    NotificationChannel(
                        CHANNEL_ADMIN_ORDERS,
                        "New Orders & Approvals",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Incoming customer orders and instant approve/decline updates"
                        enableLights(true)
                        enableVibration(true)
                    },
                    NotificationChannel(
                        CHANNEL_ID,
                        "Admin Alerts & Reports",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Reported links, movie requests, and general admin alerts"
                        enableLights(true)
                        enableVibration(true)
                    }
                )
                channels.forEach { manager.createNotificationChannel(it) }
            }
        }

        internal fun advanceBridgeDeltaTimestamp(candidateIso: String?) {
            val candidate = candidateIso?.trim().orEmpty()
            if (candidate.isBlank()) return
            val current = LocalAdminCache.loadLastContactsBridgeDeltaAt()
            val candidateMs = ChunkCodec.parseIsoTimestampMillis(candidate)
            val currentMs = ChunkCodec.parseIsoTimestampMillis(current)
            if (candidateMs > currentMs) {
                LocalAdminCache.saveLastContactsBridgeDeltaAt(candidate)
            }
        }
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "Admin FCM token refreshed")
        withPartialWakeLock("MovizNowAdmin:FcmTokenSync", 15_000L) {
            runBlocking(Dispatchers.IO) {
                withTimeoutOrNull(12_000L) {
                    try {
                        MovizNowFirebase.ensureInitialized(applicationContext)
                        LocalAdminCache.init(applicationContext)
                        val currentUser = MovizNowFirebase.auth.currentUser ?: return@withTimeoutOrNull
                        AdminRepository().saveAdminFcmToken(
                            uid = currentUser.uid,
                            email = currentUser.email,
                            token = token,
                            deviceLabel = "Android Admin"
                        )
                        if (LocalAdminCache.isContactsBridgeEnabled()) {
                            val idToken = runCatching {
                                Tasks.await(currentUser.getIdToken(false), 5, TimeUnit.SECONDS).token
                            }.getOrNull().orEmpty()
                            if (idToken.isNotBlank()) {
                                ApiClient.registerContactsBridge(
                                    idToken = idToken,
                                    fcmToken = token,
                                    enabled = true,
                                    accountEmail = LocalAdminCache.loadSelectedContactsAccount(),
                                    deviceId = LocalAdminCache.getOrCreateContactsBridgeDeviceId()
                                )
                            }
                        }
                    } catch (e: Exception) {
                        Log.w(TAG, "Failed to sync refreshed admin FCM token: ${e.message}")
                    }
                }
            }
        }
    }

    private inline fun withPartialWakeLock(tag: String, timeoutMs: Long, block: () -> Unit) {
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager
        val wakeLock = runCatching {
            pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, tag)?.apply {
                setReferenceCounted(false)
                acquire(timeoutMs)
            }
        }.getOrNull()
        try {
            block()
        } finally {
            runCatching {
                if (wakeLock?.isHeld == true) wakeLock.release()
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val dataMap = remoteMessage.data

        // Silent data-only push for the live WaFlow -> MovizNow -> Phone contacts bridge
        if (dataMap["type"].orEmpty().trim() == "contact_upsert") {
            handleSilentContactUpsert(dataMap)
            return
        }

        ensureNotificationChannel(this)
        val title = dataMap["title"]?.takeIf { it.isNotBlank() }
            ?: remoteMessage.notification?.title?.takeIf { it.isNotBlank() }
            ?: "MovizNow Admin Alert"
        val body = dataMap["body"]?.takeIf { it.isNotBlank() }
            ?: remoteMessage.notification?.body?.takeIf { it.isNotBlank() }
            ?: "Tap to open MovizNow Admin"

        val type = dataMap["type"].orEmpty().trim()
        val orderId = dataMap["orderId"].orEmpty().trim()
        val userId = dataMap["userId"].orEmpty().trim()
        val isOrderAlert = type == "new_order" || orderId.isNotBlank()

        val resolvedPosterUrl = listOf(
            dataMap["posterUrl"],
            dataMap["imageUrl"],
            dataMap["image"],
            dataMap["poster"],
            remoteMessage.notification?.imageUrl?.toString()
        ).firstOrNull { !it.isNullOrBlank() }?.trim()

        runCatching {
            LocalAdminCache.init(applicationContext)
            val resolvedId = dataMap["id"]?.takeIf { it.isNotBlank() }
                ?: dataMap["notifId"]?.takeIf { it.isNotBlank() }
                ?: remoteMessage.messageId?.takeIf { it.isNotBlank() }
                ?: "fcm_${System.currentTimeMillis()}_${(1000..9999).random()}"
            val parsedTargetUids = buildList {
                dataMap["targetUserIds"]
                    ?.split(",")
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() }
                    ?.forEach { add(it) }
                dataMap["targetUserId"]?.trim()?.takeIf { it.isNotBlank() }?.let { add(it) }
                if (userId.isNotBlank()) add(userId)
            }.distinct()
            val targetAudience = dataMap["targetAudience"]?.takeIf { it.isNotBlank() }
                ?: if (parsedTargetUids.isNotEmpty()) "specific" else "all"
            LocalAdminCache.appendNotificationHistory(
                AppNotification(
                    id = resolvedId,
                    title = title,
                    body = body,
                    contentId = dataMap["contentId"]?.takeIf { it.isNotBlank() },
                    posterUrl = resolvedPosterUrl,
                    type = type.ifBlank { "custom" },
                    targetAudience = targetAudience,
                    targetUserIds = parsedTargetUids,
                    buttonLabel = dataMap["buttonLabel"]?.takeIf { it.isNotBlank() },
                    buttonUrl = (dataMap["buttonUrl"] ?: dataMap["url"])?.takeIf { it.isNotBlank() },
                    sendFcm = true,
                    sendEmail = false,
                    isFcmDisabled = false,
                    createdAt = dataMap["createdAt"]?.takeIf { it.isNotBlank() } ?: ChunkCodec.getNowUtcIso(),
                    createdBy = "FCM"
                )
            )
        }.onFailure { err ->
            Log.w(TAG, "Failed saving incoming FCM notification locally: ${err.message}")
        }

        val notificationId = if (isOrderAlert && orderId.isNotBlank()) {
            (orderId.hashCode() and 0x00FFFFFF) + 1000
        } else {
            notificationIdSeq.incrementAndGet() and 0x7FFFFFFF
        }

        val posterBitmap = if (!resolvedPosterUrl.isNullOrBlank()) {
            fetchPosterBitmapSafely(resolvedPosterUrl)
        } else {
            null
        }

        val targetChannel = if (isOrderAlert) CHANNEL_ADMIN_ORDERS else CHANNEL_ID
        val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val builder = NotificationCompat.Builder(this, targetChannel)
            .setSmallIcon(R.drawable.ic_notification_logo)
            .setColor(0xFFF59E0B.toInt())
            .setContentTitle(title)
            .setContentText(body)
            .setAutoCancel(true)
            .setSound(defaultSoundUri)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (posterBitmap != null) {
            builder.setLargeIcon(posterBitmap)
                .setStyle(
                    NotificationCompat.BigPictureStyle()
                        .bigPicture(posterBitmap)
                        .bigLargeIcon(null as Bitmap?)
                        .setBigContentTitle(title)
                        .setSummaryText(body)
                )
        } else {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(body))
        }

        if (isOrderAlert && orderId.isNotBlank()) {
            val reviewIntent = buildOrderActionPendingIntent(
                action = "review",
                orderId = orderId,
                userId = userId,
                notificationId = notificationId,
                requestCode = notificationId * 10
            )
            val approveIntent = buildOrderQuickActionBroadcastIntent(
                action = "approve",
                orderId = orderId,
                userId = userId,
                actionToken = dataMap["approveToken"].orEmpty(),
                orderTitle = title,
                notificationId = notificationId,
                requestCode = notificationId * 10 + 1
            )
            val declineIntent = buildOrderQuickActionBroadcastIntent(
                action = "decline",
                orderId = orderId,
                userId = userId,
                actionToken = dataMap["declineToken"].orEmpty(),
                orderTitle = title,
                notificationId = notificationId,
                requestCode = notificationId * 10 + 2
            )
            val reviewBtnIntent = buildOrderActionPendingIntent(
                action = "review",
                orderId = orderId,
                userId = userId,
                notificationId = notificationId,
                requestCode = notificationId * 10 + 3
            )

            builder
                .setContentIntent(reviewIntent)
                .addAction(0, "Approve", approveIntent)
                .addAction(0, "Decline", declineIntent)
                .addAction(0, "Review", reviewBtnIntent)
        } else {
            val launchIntent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                dataMap.forEach { (k, v) ->
                    if (v.isNotBlank()) putExtra(k, v)
                }
                putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            }
            val pendingIntent = PendingIntent.getActivity(
                this,
                notificationId,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val openLabel = dataMap["buttonLabel"]?.takeIf { it.isNotBlank() } ?: "Open"
            val dismissIntent = buildDismissBroadcastIntent(
                notificationId = notificationId,
                requestCode = notificationId * 10 + 6
            )
            builder
                .setContentIntent(pendingIntent)
                .addAction(0, openLabel, pendingIntent)
                .addAction(0, "Dismiss", dismissIntent)
        }

        try {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.notify(notificationId, builder.build())
        } catch (se: SecurityException) {
            Log.w(TAG, "Missing POST_NOTIFICATIONS permission; cannot display admin notification", se)
        }
    }

    private fun buildOrderQuickActionBroadcastIntent(
        action: String,
        orderId: String,
        userId: String,
        actionToken: String,
        orderTitle: String,
        notificationId: Int,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(this, AdminNotificationActionReceiver::class.java).apply {
            this.action = AdminNotificationActionReceiver.ACTION_ORDER_QUICK_ACTION
            putExtra(AdminNotificationActionReceiver.EXTRA_ORDER_ID, orderId)
            if (userId.isNotBlank()) putExtra(AdminNotificationActionReceiver.EXTRA_USER_ID, userId)
            putExtra(AdminNotificationActionReceiver.EXTRA_ACTION, action)
            if (actionToken.isNotBlank()) putExtra(AdminNotificationActionReceiver.EXTRA_ACTION_TOKEN, actionToken)
            if (orderTitle.isNotBlank()) putExtra(AdminNotificationActionReceiver.EXTRA_ORDER_TITLE, orderTitle)
            putExtra(AdminNotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        return PendingIntent.getBroadcast(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildDismissBroadcastIntent(
        notificationId: Int,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(this, AdminNotificationActionReceiver::class.java).apply {
            action = AdminNotificationActionReceiver.ACTION_DISMISS_NOTIFICATION
            putExtra(AdminNotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        return PendingIntent.getBroadcast(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildOrderActionPendingIntent(
        action: String,
        orderId: String,
        userId: String,
        notificationId: Int,
        requestCode: Int
    ): PendingIntent {
        val uriBuilder = Uri.Builder()
            .scheme("moviznowadmin")
            .authority("orders")
            .appendQueryParameter("action", action)
            .appendQueryParameter("orderId", orderId)
        if (userId.isNotBlank()) {
            uriBuilder.appendQueryParameter("userId", userId)
        }

        val intent = Intent(this, MainActivity::class.java).apply {
            this.action = Intent.ACTION_VIEW
            data = uriBuilder.build()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra("type", "new_order")
            putExtra("orderId", orderId)
            if (userId.isNotBlank()) putExtra("userId", userId)
            putExtra("action", action)
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }

        return PendingIntent.getActivity(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun fetchPosterBitmapSafely(url: String): Bitmap? {
        return try {
            if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
                return null
            }
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "MovizNow-Admin-Android/1.0")
                .build()

            imageClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val bytes = response.body?.bytes() ?: return null
                if (bytes.isEmpty()) return null

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)

                var sampleSize = 1
                val maxDim = 900
                while ((bounds.outWidth / sampleSize) > maxDim || (bounds.outHeight / sampleSize) > maxDim) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load admin notification poster bitmap: ${e.message}")
            null
        }
    }

    private fun handleSilentContactUpsert(dataMap: Map<String, String>) {
        // Execute synchronously inside onMessageReceived while holding a partial WakeLock so
        // Android/FCM cannot kill the cold-started process before ContactsContract is updated.
        withPartialWakeLock("MovizNowAdmin:ContactsSync", 24_000L) {
            runBlocking(Dispatchers.IO) {
                withTimeoutOrNull(18_000L) {
                    try {
                        MovizNowFirebase.ensureInitialized(applicationContext)
                        LocalAdminCache.init(applicationContext)
                        if (!LocalAdminCache.isContactsBridgeEnabled()) {
                            Log.d(TAG, "Ignoring contact_upsert FCM: bridge disabled on this device")
                            return@withTimeoutOrNull
                        }
                        if (!LocalContactsManager.hasContactsPermission(applicationContext)) {
                            Log.w(TAG, "Ignoring contact_upsert FCM: contacts permission missing")
                            return@withTimeoutOrNull
                        }
                        val preferredAccount = LocalAdminCache.loadSelectedContactsAccount()
                        val accountEmail = LocalContactsManager.resolveEffectiveGoogleAccount(
                            context = applicationContext,
                            preferredAccount = preferredAccount
                        )

                        val existingAccountUaMap = LocalAdminCache.loadContactsUpdatedAtMap(accountEmail)

                        // Save the updated contact from the FCM payload immediately using indexed O(1) lookup
                        val rawPhone = dataMap["phone"].orEmpty().trim()
                        val stdPhone = ChunkCodec.standardizePhone(rawPhone)
                        if (stdPhone.isNotBlank()) {
                            val uidRaw = dataMap["uid"].orEmpty().trim().ifBlank { null }
                            val incomingStatus = dataMap["status"].orEmpty().trim()
                            if (!LocalContactsManager.isMovizNowProfileUid(uidRaw)) {
                                Log.d(TAG, "Ignoring contact_upsert FCM without linked MovizNow profile UID: $stdPhone")
                                return@withTimeoutOrNull
                            }
                            if (incomingStatus.equals("deleted", ignoreCase = true)) {
                                Log.d(TAG, "Ignoring contact_upsert FCM for deleted MovizNow profile: $stdPhone")
                                return@withTimeoutOrNull
                            }
                            val updatedAtRaw = dataMap["updatedAt"].orEmpty().trim().ifBlank { null }
                            val incomingMs = ChunkCodec.parseIsoTimestampMillis(updatedAtRaw)
                            val digits = stdPhone.filter { it.isDigit() }
                            val localMs = maxOf(
                                if (uidRaw != null) ChunkCodec.parseIsoTimestampMillis(existingAccountUaMap[uidRaw]) else 0L,
                                if (digits.length >= 7) ChunkCodec.parseIsoTimestampMillis(existingAccountUaMap["p:$digits"]) else 0L
                            )
                            val isFresh = !(localMs > 0L && incomingMs > 0L && incomingMs <= localMs)
                            if (isFresh) {
                                val matched = LocalContactsManager.findLocalGoogleContactByPhone(
                                    context = applicationContext,
                                    targetAccountEmail = accountEmail,
                                    rawPhone = stdPhone
                                ).getOrNull()

                                val rawExistingName = matched?.displayName?.trim().orEmpty()
                                val existingName = rawExistingName.takeIf { it.isNotBlank() }?.let { current ->
                                    if (ChunkCodec.hasLegacyMovizNowContactName(current)) {
                                        ChunkCodec.cleanLegacyMovizNowContactName(current).ifBlank { null }
                                    } else {
                                        current
                                    }
                                }
                                val rawName = dataMap["name"].orEmpty().trim()
                                val rawDigitsOnly = rawName.filter { it.isDigit() }
                                val incomingIsRealName = rawName.isNotBlank() &&
                                    !(rawDigitsOnly.length >= 7 && rawName.all { it.isDigit() || it == '+' || it == '-' || it == ' ' })
                                val cleanedName = existingName ?: (if (incomingIsRealName) {
                                    ChunkCodec.stripOldContactPrefixesAndCity(rawName)
                                } else {
                                    ""
                                }.ifBlank {
                                    ChunkCodec.stripOldContactPrefixesAndCity(rawName)
                                }.ifBlank {
                                    stdPhone
                                })
                                val cleanEmail = ChunkCodec.cleanContactEmail(dataMap["email"])
                                val cleanCity = ChunkCodec.cleanContactCity(dataMap["city"])
                                val roleRaw = dataMap["role"].orEmpty().trim().ifBlank { null }
                                val statusRaw = dataMap["status"].orEmpty().trim().ifBlank { null }
                                val expiryRaw = dataMap["expiryDate"].orEmpty().trim().ifBlank { null }
                                val sourceRaw = dataMap["source"].orEmpty().trim().ifBlank { "WaFlow" }

                                val companyStatus = if (statusRaw != null || expiryRaw != null || roleRaw != null) {
                                    ChunkCodec.formatContactCompanyStatus(statusRaw, expiryRaw, roleRaw)
                                } else {
                                    matched?.organizationCompany?.takeIf { LocalContactsManager.hasMovizNowCompany(it) }
                                }
                                val note = ChunkCodec.buildStructuredContactNote(
                                    uid = uidRaw,
                                    role = roleRaw,
                                    status = statusRaw,
                                    expiryDate = expiryRaw,
                                    city = cleanCity,
                                    source = sourceRaw,
                                    updatedAt = updatedAtRaw
                                )

                                val groupTitle = if (matched == null) {
                                    LocalContactsManager.GROUP_CREATED_BY_MOVIZNOW
                                } else {
                                    LocalContactsManager.GROUP_MODIFIED_BY_MOVIZNOW
                                }
                                val groupId = LocalContactsManager.getOrCreateLocalContactGroup(
                                    context = applicationContext,
                                    groupTitle = groupTitle,
                                    accountEmail = accountEmail
                                )

                                val res = LocalContactsManager.upsertLocalGoogleContact(
                                    context = applicationContext,
                                    accountEmail = accountEmail,
                                    existing = matched,
                                    formattedName = cleanedName,
                                    phone = stdPhone,
                                    email = cleanEmail,
                                    note = note,
                                    groupId = groupId,
                                    city = cleanCity,
                                    roleTitle = null,
                                    companyStatus = companyStatus,
                                    expiryEventDate = null
                                )
                                if (res.isSuccess) {
                                    val effectiveUpdatedAt = updatedAtRaw ?: ChunkCodec.getNowUtcIso()
                                    LocalAdminCache.upsertContactUpdatedAt(accountEmail, uidRaw, stdPhone, effectiveUpdatedAt)
                                    advanceBridgeDeltaTimestamp(effectiveUpdatedAt)
                                    LocalAdminCache.notifyContactsBridgeUpdated(effectiveUpdatedAt)
                                    Log.d(TAG, "Saved contact instantly from FCM payload: $stdPhone")
                                } else {
                                    Log.w(TAG, "Instant FCM contact upsert failed for $stdPhone: ${res.exceptionOrNull()?.message}")
                                }
                            } else {
                                Log.d(TAG, "Skipping stale FCM contact_upsert payload for $stdPhone")
                            }
                        }

                    } catch (e: Exception) {
                        Log.w(TAG, "handleSilentContactUpsert error: ${e.message}")
                    }
                }
            }
        }
    }
}


