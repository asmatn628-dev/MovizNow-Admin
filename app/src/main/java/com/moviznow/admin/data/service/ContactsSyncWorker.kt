package com.moviznow.admin.data.service

import android.content.Context
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.android.gms.tasks.Tasks
import com.google.firebase.messaging.FirebaseMessaging
import com.moviznow.admin.data.firebase.MovizNowFirebase
import com.moviznow.admin.data.local.ContactsSnapshotManager
import com.moviznow.admin.data.local.LocalAdminCache
import com.moviznow.admin.data.local.LocalContactsManager
import com.moviznow.admin.data.remote.ApiClient
import com.moviznow.admin.data.repository.AdminRepository
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.TimeUnit

/**
 * Reliable WorkManager worker for bidirectional Google Account <-> R2 <-> WaFlow contacts sync.
 * Runs periodically (15 min) when Live Contacts Bridge is enabled and also executes immediate
 * network-constrained catch-up retries whenever an FCM wake-up or boot sync misses auth/network.
 */
class ContactsSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    companion object {
        private const val TAG = "ContactsSyncWorker"
        private const val UNIQUE_PERIODIC_WORK = "moviznow_contacts_bridge_periodic"
        private const val UNIQUE_CATCHUP_WORK = "moviznow_contacts_bridge_catchup"

        fun syncPeriodicSchedule(context: Context, enabled: Boolean) {
            val wm = runCatching { WorkManager.getInstance(context.applicationContext) }.getOrNull() ?: return
            if (!enabled) {
                wm.cancelUniqueWork(UNIQUE_PERIODIC_WORK)
                return
            }
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = PeriodicWorkRequestBuilder<ContactsSyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            wm.enqueueUniquePeriodicWork(
                UNIQUE_PERIODIC_WORK,
                ExistingPeriodicWorkPolicy.KEEP,
                req
            )
        }

        fun enqueueImmediateCatchUp(context: Context) {
            val wm = runCatching { WorkManager.getInstance(context.applicationContext) }.getOrNull() ?: return
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = OneTimeWorkRequestBuilder<ContactsSyncWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
                .build()
            wm.enqueueUniqueWork(
                UNIQUE_CATCHUP_WORK,
                ExistingWorkPolicy.REPLACE,
                req
            )
        }
    }

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        MovizNowFirebase.ensureInitialized(ctx)
        LocalAdminCache.init(ctx)

        if (!LocalAdminCache.isContactsBridgeEnabled()) {
            return Result.success()
        }
        if (!LocalContactsManager.hasContactsPermission(ctx)) {
            return Result.success()
        }

        val currentUser = MovizNowFirebase.auth.currentUser ?: return Result.retry()
        var idToken = runCatching {
            Tasks.await(currentUser.getIdToken(false), 8, TimeUnit.SECONDS).token
        }.getOrNull().orEmpty()
        if (idToken.isBlank()) {
            idToken = runCatching {
                Tasks.await(currentUser.getIdToken(true), 8, TimeUnit.SECONDS).token
            }.getOrNull().orEmpty()
        }
        if (idToken.isBlank()) {
            return Result.retry()
        }

        val preferredAccount = LocalAdminCache.loadSelectedContactsAccount()
        val accountEmail = LocalContactsManager.resolveEffectiveGoogleAccount(
            context = ctx,
            preferredAccount = preferredAccount
        )

        // Keep device registration alive (multi-device friendly)
        val fcmToken = runCatching {
            Tasks.await(FirebaseMessaging.getInstance().token, 6, TimeUnit.SECONDS)
        }.getOrNull().orEmpty()
        if (fcmToken.isNotBlank()) {
            runCatching {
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

        return AdminFirebaseMessagingService.contactsSyncMutex.withLock {
            // 1) Pull any newer contacts from main R2 snapshot (WaFlow / Firestore edits) -> phone
            val pullOk = AdminFirebaseMessagingService.syncUpdatedContactsFromMainR2(
                appContext = ctx,
                accountEmail = accountEmail,
                remoteHashHint = "",
                remoteFileHint = ""
            )

            // 2) Scan phone's Google Account contacts + cached Firestore users and push new/edited contacts -> R2
            runCatching {
                val deviceContacts = LocalContactsManager.fetchLocalGoogleContacts(ctx, accountEmail).getOrNull()
                if (!deviceContacts.isNullOrEmpty()) {
                    val cachedUsers = runCatching { AdminRepository().loadCachedUserProfiles() }
                        .getOrElse { emptyList() }
                    val existingSnapshot = LocalAdminCache.loadContactsSnapshotJson()?.let {
                        ContactsSnapshotManager.parseAnyContactsJson(it)
                    }
                    val savedUaMap = LocalAdminCache.loadContactsUpdatedAtMap(accountEmail)
                    val built = ContactsSnapshotManager.buildMergedSnapshot(
                        users = cachedUsers,
                        deviceContacts = deviceContacts,
                        existingSnapshot = existingSnapshot,
                        phoneAccountSavedUaMap = savedUaMap
                    )
                    val prevState = LocalAdminCache.loadContactsVersionState()
                    if (built.records.isNotEmpty() && (built.versionHash != prevState.r2VersionHash || built.versionHash != prevState.versionHash)) {
                        LocalAdminCache.saveContactsSnapshotJson(built.compactJson)
                        var updatedState = prevState.copy(
                            versionHash = built.versionHash,
                            count = built.records.size,
                            bytes = built.byteSize,
                            generatedAt = built.generatedAt
                        )
                        if (built.versionHash != prevState.r2VersionHash) {
                            val pushRes = ApiClient.pushContactsSnapshot(
                                idToken = idToken,
                                compactSnapshotJson = built.compactJson,
                                force = false
                            )
                            pushRes.getOrNull()?.let { pushJson ->
                                val fileKey = pushJson.optString("fileKey").trim()
                                val r2Hash = pushJson.optString("versionHash").trim().ifBlank { built.versionHash }
                                val r2Updated = pushJson.optString("generatedAt").trim().ifBlank { built.generatedAt }
                                val serverCompact = pushJson.optJSONObject("compact")
                                    ?.let { ContactsSnapshotManager.parseAnyContactsJson(it.toString()) }
                                if (serverCompact != null && r2Hash != built.versionHash) {
                                    LocalAdminCache.saveContactsSnapshotJson(serverCompact.compactJson)
                                    updatedState = updatedState.copy(
                                        versionHash = serverCompact.versionHash,
                                        count = serverCompact.records.size,
                                        bytes = serverCompact.byteSize,
                                        generatedAt = serverCompact.generatedAt,
                                        r2FileKey = fileKey.ifBlank { updatedState.r2FileKey },
                                        r2VersionHash = r2Hash,
                                        r2UpdatedAt = r2Updated
                                    )
                                } else {
                                    updatedState = updatedState.copy(
                                        r2FileKey = fileKey.ifBlank { updatedState.r2FileKey },
                                        r2VersionHash = r2Hash,
                                        r2UpdatedAt = r2Updated
                                    )
                                }
                            }
                        }
                        LocalAdminCache.saveContactsVersionState(updatedState)
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "Background merge/push skipped: ${err.message}")
            }

            if (pullOk) Result.success() else Result.retry()
        }
    }
}
