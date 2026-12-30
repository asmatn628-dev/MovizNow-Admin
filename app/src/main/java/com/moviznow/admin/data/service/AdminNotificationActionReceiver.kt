package com.moviznow.admin.data.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.core.app.NotificationCompat
import com.moviznow.admin.BuildConfig
import com.moviznow.admin.MainActivity
import com.moviznow.admin.R
import com.moviznow.admin.data.firebase.MovizNowFirebase
import com.moviznow.admin.data.repository.AdminRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class AdminNotificationActionReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "AdminNotifActionRcv"
        const val ACTION_ORDER_QUICK_ACTION = "com.moviznow.admin.ACTION_ORDER_QUICK_ACTION"
        const val ACTION_DISMISS_NOTIFICATION = "com.moviznow.admin.ACTION_DISMISS_NOTIFICATION"

        const val EXTRA_ORDER_ID = "extra_order_id"
        const val EXTRA_USER_ID = "extra_user_id"
        const val EXTRA_ACTION = "extra_action"
        const val EXTRA_ACTION_TOKEN = "extra_action_token"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_ORDER_TITLE = "extra_order_title"

        private val httpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(12, TimeUnit.SECONDS)
                .build()
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        val appCtx = context.applicationContext
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        val manager = appCtx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (intent.action == ACTION_DISMISS_NOTIFICATION) {
            if (notificationId > 0) {
                manager.cancel(notificationId)
            }
            return
        }

        if (intent.action != ACTION_ORDER_QUICK_ACTION) return

        val orderId = intent.getStringExtra(EXTRA_ORDER_ID).orEmpty().trim()
        val userId = intent.getStringExtra(EXTRA_USER_ID).orEmpty().trim()
        val action = intent.getStringExtra(EXTRA_ACTION).orEmpty().trim().lowercase()
        val actionToken = intent.getStringExtra(EXTRA_ACTION_TOKEN).orEmpty().trim()
        val orderTitle = intent.getStringExtra(EXTRA_ORDER_TITLE).orEmpty().trim()

        if (orderId.isBlank() || (action != "approve" && action != "decline")) {
            return
        }

        val resolvedNotifId = if (notificationId > 0) {
            notificationId
        } else {
            (orderId.hashCode() and 0x00FFFFFF) + 1000
        }

        AdminFirebaseMessagingService.ensureNotificationChannel(appCtx)

        val processingLabel = if (action == "approve") "Approving order..." else "Declining order..."
        try {
            val progressBuilder = NotificationCompat.Builder(appCtx, AdminFirebaseMessagingService.CHANNEL_ADMIN_ORDERS)
                .setSmallIcon(R.drawable.ic_notification_logo)
                .setColor(0xFFF59E0B.toInt())
                .setContentTitle(orderTitle.ifBlank { "Order #$orderId" })
                .setContentText(processingLabel)
                .setOngoing(true)
                .setAutoCancel(false)
                .setOnlyAlertOnce(true)
                .setPriority(NotificationCompat.PRIORITY_LOW)
            manager.notify(resolvedNotifId, progressBuilder.build())
        } catch (_: SecurityException) {
        }

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                MovizNowFirebase.ensureInitialized(appCtx)
                com.moviznow.admin.data.local.LocalAdminCache.init(appCtx)
                val idToken = runCatching {
                    MovizNowFirebase.auth.currentUser?.getIdToken(false)?.await()?.token
                }.getOrNull()

                var succeeded = false
                var alreadyProcessed = false
                var errorMessage: String? = null
                var apiHttpCode: Int? = null

                // 1. Primary path: Signed quick-action endpoint (works with HMAC token or Admin Bearer ID token)
                if (actionToken.isNotBlank() || !idToken.isNullOrBlank()) {
                    try {
                        val endpoint = "${com.moviznow.admin.data.remote.ApiClient.getBaseUrl()}/api/orders/quick-action"
                        val payloadJson = JSONObject().apply {
                            put("orderId", orderId)
                            put("action", action)
                            if (userId.isNotBlank()) put("userId", userId)
                            if (actionToken.isNotBlank()) put("token", actionToken)
                        }
                        val reqBuilder = Request.Builder()
                            .url(endpoint)
                            .post(payloadJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                        if (!idToken.isNullOrBlank()) {
                            reqBuilder.header("Authorization", "Bearer $idToken")
                        }
                        httpClient.newCall(reqBuilder.build()).execute().use { resp ->
                            apiHttpCode = resp.code
                            val rawBody = resp.body?.string().orEmpty()
                            val json = runCatching { JSONObject(rawBody) }.getOrNull()
                            val isSuccessFlag = if (json != null && json.has("success")) {
                                json.optBoolean("success", false)
                            } else {
                                json?.optBoolean("ok", true) == true
                            }
                            if (resp.isSuccessful && isSuccessFlag) {
                                succeeded = true
                                alreadyProcessed = json?.optBoolean("alreadyProcessed", false) == true
                            } else {
                                errorMessage = json?.optString("error")?.takeIf { it.isNotBlank() }
                                    ?: "Request failed (${resp.code})"
                            }
                        }
                    } catch (e: Exception) {
                        errorMessage = e.message ?: "Network error"
                        Log.w(TAG, "Quick-action API failed for order #$orderId: ${e.message}")
                    }
                }

                // 2. Fallback path: Direct Firestore Admin SDK repository call only if API unreachable or 5xx
                val allowFirestoreFallback = apiHttpCode == null || apiHttpCode!! >= 500
                if (!succeeded && allowFirestoreFallback && MovizNowFirebase.auth.currentUser != null && userId.isNotBlank()) {
                    try {
                        val targetStatus = if (action == "approve") "approved" else "declined"
                        AdminRepository().updateOrderStatusOnUser(
                            userId = userId,
                            orderId = orderId,
                            newStatus = targetStatus
                        )
                        succeeded = true
                        errorMessage = null
                    } catch (e: Exception) {
                        Log.w(TAG, "Firestore fallback failed for order #$orderId: ${e.message}")
                        if (errorMessage.isNullOrBlank()) {
                            errorMessage = e.message ?: "Unable to update order"
                        }
                    }
                }

                val reviewPendingIntent = buildReviewPendingIntent(appCtx, orderId, userId, resolvedNotifId)
                val dismissPendingIntent = buildDismissPendingIntent(appCtx, resolvedNotifId)

                val finalTitle = when {
                    succeeded && action == "approve" ->
                        if (alreadyProcessed) "Order #$orderId Already Approved" else "✅ Order #$orderId Approved"
                    succeeded && action == "decline" ->
                        if (alreadyProcessed) "Order #$orderId Already Declined" else "❌ Order #$orderId Declined"
                    else -> "Order #$orderId Action Failed"
                }

                val finalBody = when {
                    succeeded && action == "approve" -> "Membership/content activated & customer notified."
                    succeeded && action == "decline" -> "Order declined & customer notified."
                    else -> (errorMessage ?: "Please review in Admin app.")
                }

                val resultBuilder = NotificationCompat.Builder(appCtx, AdminFirebaseMessagingService.CHANNEL_ADMIN_ORDERS)
                    .setSmallIcon(R.drawable.ic_notification_logo)
                    .setColor(0xFFF59E0B.toInt())
                    .setContentTitle(finalTitle)
                    .setContentText(finalBody)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(finalBody))
                    .setOngoing(false)
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(true)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setContentIntent(reviewPendingIntent)
                    .addAction(0, "Review", reviewPendingIntent)
                    .addAction(0, "Dismiss", dismissPendingIntent)

                try {
                    manager.notify(resolvedNotifId, resultBuilder.build())
                } catch (_: SecurityException) {
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun buildReviewPendingIntent(
        context: Context,
        orderId: String,
        userId: String,
        notificationId: Int
    ): PendingIntent {
        val uriBuilder = Uri.Builder()
            .scheme("moviznowadmin")
            .authority("orders")
            .appendQueryParameter("action", "review")
            .appendQueryParameter("orderId", orderId)
        if (userId.isNotBlank()) uriBuilder.appendQueryParameter("userId", userId)

        val intent = Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = uriBuilder.build()
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra("type", "new_order")
            putExtra("orderId", orderId)
            if (userId.isNotBlank()) putExtra("userId", userId)
            putExtra("action", "review")
            putExtra(AdminFirebaseMessagingService.EXTRA_NOTIFICATION_ID, notificationId)
        }
        return PendingIntent.getActivity(
            context,
            notificationId * 10 + 4,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildDismissPendingIntent(context: Context, notificationId: Int): PendingIntent {
        val intent = Intent(context, AdminNotificationActionReceiver::class.java).apply {
            action = ACTION_DISMISS_NOTIFICATION
            putExtra(EXTRA_NOTIFICATION_ID, notificationId)
        }
        return PendingIntent.getBroadcast(
            context,
            notificationId * 10 + 5,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
