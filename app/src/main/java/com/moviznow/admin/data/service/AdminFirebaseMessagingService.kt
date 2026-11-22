package com.moviznow.admin.data.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.moviznow.admin.MainActivity
import com.moviznow.admin.R
import com.moviznow.admin.data.firebase.MovizNowFirebase
import com.moviznow.admin.data.repository.AdminRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicInteger

class AdminFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        private const val TAG = "AdminFCMService"
        const val CHANNEL_ID = "moviznow_notifications"
        const val EXTRA_NOTIFICATION_ID = "notification_id"
        private val notificationIdSeq = AtomicInteger(5000)

        fun ensureNotificationChannel(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val existing = manager.getNotificationChannel(CHANNEL_ID)
                if (existing == null) {
                    val channel = NotificationChannel(
                        CHANNEL_ID,
                        "MovizNow Admin Orders & Alerts",
                        NotificationManager.IMPORTANCE_HIGH
                    ).apply {
                        description = "Order approval requests and admin notifications"
                        enableLights(true)
                        enableVibration(true)
                    }
                    manager.createNotificationChannel(channel)
                }
            }
        }
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "Admin FCM token refreshed")
        serviceScope.launch {
            try {
                MovizNowFirebase.ensureInitialized(applicationContext)
                val currentUser = MovizNowFirebase.auth.currentUser ?: return@launch
                AdminRepository().saveAdminFcmToken(
                    uid = currentUser.uid,
                    email = currentUser.email,
                    token = token,
                    deviceLabel = "Android Admin"
                )
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync refreshed admin FCM token: ${e.message}")
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        ensureNotificationChannel(this)

        val dataMap = remoteMessage.data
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

        val notificationId = if (isOrderAlert && orderId.isNotBlank()) {
            (orderId.hashCode() and 0x00FFFFFF) + 1000
        } else {
            notificationIdSeq.incrementAndGet() and 0x7FFFFFFF
        }

        val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_fg)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setSound(defaultSoundUri)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)

        if (isOrderAlert && orderId.isNotBlank()) {
            val reviewIntent = buildOrderActionPendingIntent(
                action = "review",
                orderId = orderId,
                userId = userId,
                notificationId = notificationId,
                requestCode = notificationId * 10
            )
            val approveIntent = buildOrderActionPendingIntent(
                action = "approve",
                orderId = orderId,
                userId = userId,
                notificationId = notificationId,
                requestCode = notificationId * 10 + 1
            )
            val declineIntent = buildOrderActionPendingIntent(
                action = "decline",
                orderId = orderId,
                userId = userId,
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
            builder.setContentIntent(pendingIntent)
        }

        try {
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.notify(notificationId, builder.build())
        } catch (se: SecurityException) {
            Log.w(TAG, "Missing POST_NOTIFICATIONS permission; cannot display admin notification", se)
        }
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
}
