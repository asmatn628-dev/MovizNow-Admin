package com.moviznow.admin.data.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.firebase.messaging.FirebaseMessaging
import com.moviznow.admin.data.firebase.MovizNowFirebase
import com.moviznow.admin.data.local.LocalAdminCache
import com.moviznow.admin.data.local.LocalContactsManager
import com.moviznow.admin.data.remote.ApiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.TimeUnit

/**
 * Keeps the WaFlow live contacts bridge alive across device reboots and app updates
 * even before the user opens MovizNow Admin again.
 */
class ContactsSyncBootReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "ContactsSyncBootRcv"
        private const val WAKE_LOCK_TIMEOUT_MS = 25_000L
        private const val SYNC_TIMEOUT_MS = 18_000L
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }
        val appCtx = context.applicationContext
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            val pm = appCtx.getSystemService(Context.POWER_SERVICE) as? PowerManager
            val wakeLock = runCatching {
                pm?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MovizNowAdmin:ContactsBootSync")?.apply {
                    setReferenceCounted(false)
                    acquire(WAKE_LOCK_TIMEOUT_MS)
                }
            }.getOrNull()

            try {
                withTimeoutOrNull(SYNC_TIMEOUT_MS) {
                    MovizNowFirebase.ensureInitialized(appCtx)
                    LocalAdminCache.init(appCtx)
                    if (!LocalAdminCache.isContactsBridgeEnabled()) return@withTimeoutOrNull
                    if (!LocalContactsManager.hasContactsPermission(appCtx)) return@withTimeoutOrNull

                    val user = MovizNowFirebase.auth.currentUser
                    val idToken = user?.let {
                        runCatching { Tasks.await(it.getIdToken(false), 5, TimeUnit.SECONDS).token }
                            .getOrNull()
                            .orEmpty()
                    }.orEmpty()

                    val preferredAccount = LocalAdminCache.loadSelectedContactsAccount()
                    val accountEmail = LocalContactsManager.resolveEffectiveGoogleAccount(
                        context = appCtx,
                        preferredAccount = preferredAccount
                    )

                    ContactsSyncWorker.syncPeriodicSchedule(appCtx, true)

                    if (idToken.isNotBlank()) {
                        val fcmToken = runCatching {
                            Tasks.await(FirebaseMessaging.getInstance().token, 5, TimeUnit.SECONDS)
                        }.getOrNull().orEmpty()
                        if (fcmToken.isNotBlank()) {
                            ApiClient.registerContactsBridge(
                                idToken = idToken,
                                fcmToken = fcmToken,
                                enabled = true,
                                accountEmail = accountEmail,
                                deviceId = LocalAdminCache.getOrCreateContactsBridgeDeviceId(),
                                replaceOthers = false
                            )
                        }
                    }

                    val pullOk = AdminFirebaseMessagingService.syncUpdatedContactsFromMainR2(
                        appContext = appCtx,
                        accountEmail = accountEmail,
                        remoteHashHint = "",
                        remoteFileHint = ""
                    )
                    if (!pullOk) {
                        ContactsSyncWorker.enqueueImmediateCatchUp(appCtx)
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Boot/update contacts sync failed: ${e.message}")
                ContactsSyncWorker.enqueueImmediateCatchUp(appCtx)
            } finally {
                runCatching {
                    if (wakeLock?.isHeld == true) wakeLock.release()
                }
                pendingResult.finish()
            }
        }
    }
}
