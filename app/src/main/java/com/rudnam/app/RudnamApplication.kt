package com.rudnam.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import com.rudnam.app.core.data.SecurePrefs
import com.rudnam.app.core.data.rudnamDataStore
import com.rudnam.app.core.update.AppUpdateRepository
import com.rudnam.app.feature.wakeping.data.WakePingRepository
import com.rudnam.app.feature.wakeping.email.GmailSmtpSender
import com.rudnam.app.feature.wakeping.health.HealthConnectSleepReader
import com.rudnam.app.feature.wakeping.service.WakeDetectionService
import com.rudnam.app.feature.wakeping.service.WakePingProcessor

/**
 * Lightweight manual DI container holding app-wide singletons.
 * New feature modules can add their own repositories/services here.
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val securePrefs = SecurePrefs(appContext)

    val wakePingRepository = WakePingRepository(
        dataStore = appContext.rudnamDataStore,
        securePrefs = securePrefs
    )

    val appUpdateRepository = AppUpdateRepository(
        context = appContext,
        dataStore = appContext.rudnamDataStore
    )

    val healthConnectSleepReader = HealthConnectSleepReader(appContext)
    val gmailSmtpSender = GmailSmtpSender()

    val wakePingProcessor = WakePingProcessor(
        repository = wakePingRepository,
        sleepReader = healthConnectSleepReader,
        smtpSender = gmailSmtpSender
    )
}

class RudnamApplication : Application() {

    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = AppContainer(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val wakeChannel = NotificationChannel(
            WakeDetectionService.CHANNEL_ID,
            getString(R.string.wake_service_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.wake_service_channel_description)
            setShowBadge(false)
        }
        manager.createNotificationChannel(wakeChannel)
    }
}
