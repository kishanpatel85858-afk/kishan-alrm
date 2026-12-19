package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import com.example.alarm.AlarmScheduler
import com.example.billing.BillingManager
import com.example.data.local.AlarmDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.remote.CloudBackupRepository
import com.example.data.repository.AlarmRepository
import com.google.firebase.FirebaseApp

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: AlarmDatabase by lazy { AlarmDatabase.getInstance(appContext) }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(appContext) }
    val alarmScheduler: AlarmScheduler by lazy { AlarmScheduler(appContext) }
    val cloudBackupRepository: CloudBackupRepository by lazy { CloudBackupRepository(appContext) }
    val billingManager: BillingManager by lazy { BillingManager(appContext, settingsDataStore) }
    val alarmRepository: AlarmRepository by lazy {
        AlarmRepository(
            alarmDao = database.alarmDao(),
            historyDao = database.historyDao(),
            scheduler = alarmScheduler,
            settingsDataStore = settingsDataStore,
            cloudBackupRepository = cloudBackupRepository
        )
    }
}

class KishanAlarmApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        if (FirebaseApp.getApps(this).isEmpty()) {
            FirebaseApp.initializeApp(this)
        }
        container = AppContainer(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            // Remove legacy v1 channel if present so audio & full-screen flags apply cleanly
            nm.deleteNotificationChannel("kishan_alarm_strict_channel")

            val alarmChannel = NotificationChannel(
                ALARM_CHANNEL_ID,
                getString(R.string.alarm_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.alarm_channel_description)
                enableVibration(true)
                lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
                setBypassDnd(true)
                // Audio is played continuously on USAGE_ALARM by AlarmService itself
                setSound(null, null)
            }

            val sleepChannel = NotificationChannel(
                SLEEP_CHANNEL_ID,
                getString(R.string.sleep_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.sleep_channel_description)
                setSound(null, null)
            }

            nm.createNotificationChannel(alarmChannel)
            nm.createNotificationChannel(sleepChannel)
        }
    }

    companion object {
        const val ALARM_CHANNEL_ID = "kishan_alarm_strict_channel_v2"
        const val SLEEP_CHANNEL_ID = "kishan_sleep_sound_channel"
    }
}
