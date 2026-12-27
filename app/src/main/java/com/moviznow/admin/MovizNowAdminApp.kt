package com.moviznow.admin

import android.app.Application
import com.moviznow.admin.data.firebase.MovizNowFirebase
import com.moviznow.admin.data.local.LocalAdminCache
import com.moviznow.admin.data.service.AdminFirebaseMessagingService
import com.moviznow.admin.data.service.ContactsSyncWorker

class MovizNowAdminApp : Application() {
    override fun onCreate() {
        super.onCreate()
        MovizNowFirebase.ensureInitialized(this)
        LocalAdminCache.init(this)
        AdminFirebaseMessagingService.ensureNotificationChannel(this)
        ContactsSyncWorker.syncPeriodicSchedule(this, LocalAdminCache.isContactsBridgeEnabled())
    }
}
