package com.example.alarm

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.app.NotificationCompat
import com.example.KishanAlarmApp
import com.example.R
import com.example.data.local.AlarmDatabase
import com.example.data.local.AlarmEntity
import com.example.data.local.AlarmHistoryEntity
import com.example.data.local.SettingsDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

data class ActiveAlarmSession(
    val isRinging: Boolean = false,
    val isStarting: Boolean = false,
    val startingAlarmId: Int = -1,
    val alarm: AlarmEntity? = null,
    val snoozeCount: Int = 0,
    val scheduledTimeMillis: Long = 0L,
    val isPreview: Boolean = false
)

object AlarmSessionStore {
    private val _session = MutableStateFlow(ActiveAlarmSession())
    val session: StateFlow<ActiveAlarmSession> = _session.asStateFlow()

    fun update(session: ActiveAlarmSession) {
        _session.value = session
    }

    fun clear() {
        _session.value = ActiveAlarmSession()
    }
}

class AlarmService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaPlayer: MediaPlayer? = null
    private var fallbackToneJob: Job? = null
    private var volumeRampJob: Job? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var screenWakeLock: PowerManager.WakeLock? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            if (!AlarmSessionStore.session.value.isRinging && !AlarmSessionStore.session.value.isStarting) {
                stopSelf(startId)
            }
            return START_NOT_STICKY
        }
        when (intent.action) {
            ACTION_START_ALARM, ACTION_PREVIEW_ALARM -> {
                val alarmId = intent.getIntExtra(AlarmReceiver.EXTRA_ALARM_ID, -1)
                val snoozeCount = intent.getIntExtra(AlarmReceiver.EXTRA_SNOOZE_COUNT, 0)
                val scheduledMillis = intent.getLongExtra(
                    AlarmReceiver.EXTRA_SCHEDULED_MILLIS,
                    System.currentTimeMillis()
                )
                val isPreview = intent.action == ACTION_PREVIEW_ALARM
                startAlarmFlow(alarmId, snoozeCount, scheduledMillis, isPreview)
            }
            ACTION_SNOOZE_ALARM -> {
                handleSnooze()
            }
            ACTION_COMPLETE_MISSION -> {
                handleCompleteMission()
            }
        }
        return START_REDELIVER_INTENT
    }

    private fun startAlarmFlow(
        alarmId: Int,
        snoozeCount: Int,
        scheduledMillis: Long,
        isPreview: Boolean
    ) {
        // Mark session starting synchronously BEFORE startForeground so FullScreenIntent never sees a false dismissal
        AlarmSessionStore.update(
            ActiveAlarmSession(
                isRinging = true,
                isStarting = true,
                startingAlarmId = alarmId,
                alarm = AlarmSessionStore.session.value.alarm?.takeIf { it.id == alarmId },
                snoozeCount = snoozeCount,
                scheduledTimeMillis = scheduledMillis,
                isPreview = isPreview
            )
        )

        acquireWakeLock()

        // Post foreground notification immediately to satisfy Android 12+ 5s limit
        val placeholderNotification = buildAlarmNotification(
            title = getString(R.string.app_name),
            body = "Alarm ringing — complete your mission to dismiss",
            alarmId = alarmId,
            snoozeCount = snoozeCount,
            scheduledMillis = scheduledMillis,
            isPreview = isPreview
        )
        startForeground(NOTIFICATION_ID, placeholderNotification)

        serviceScope.launch(Dispatchers.IO) {
            val db = AlarmDatabase.getInstance(applicationContext)
            val alarm = if (alarmId > 0) db.alarmDao().getAlarmById(alarmId) else null
            if (alarm == null) {
                stopAlarmAndSelf()
                return@launch
            }

            AlarmSessionStore.update(
                ActiveAlarmSession(
                    isRinging = true,
                    isStarting = false,
                    startingAlarmId = alarm.id,
                    alarm = alarm,
                    snoozeCount = snoozeCount,
                    scheduledTimeMillis = scheduledMillis,
                    isPreview = isPreview
                )
            )

            val (timeStr, periodStr) = AlarmScheduler.format12HourTime(alarm.hour, alarm.minute)
            val updatedNotification = buildAlarmNotification(
                title = alarm.label.ifBlank { "Alarm" },
                body = "$timeStr $periodStr • Mission: ${alarm.missionEnum().title}",
                alarmId = alarm.id,
                snoozeCount = snoozeCount,
                scheduledMillis = scheduledMillis,
                isPreview = isPreview
            )
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            nm.notify(NOTIFICATION_ID, updatedNotification)

            launch(Dispatchers.Main) {
                startAudio(alarm)
                if (alarm.vibrate) startVibration()
                launchFullScreenActivity(alarm.id, snoozeCount, scheduledMillis, isPreview)
            }
        }
    }

    private fun buildAlarmNotification(
        title: String,
        body: String,
        alarmId: Int,
        snoozeCount: Int,
        scheduledMillis: Long,
        isPreview: Boolean
    ): Notification {
        val fullScreenIntent = Intent(this, AlarmRingingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_NO_USER_ACTION or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmReceiver.EXTRA_SNOOZE_COUNT, snoozeCount)
            putExtra(AlarmReceiver.EXTRA_SCHEDULED_MILLIS, scheduledMillis)
            putExtra(EXTRA_IS_PREVIEW, isPreview)
        }
        val fullScreenPendingIntent = PendingIntent.getActivity(
            this,
            alarmId + 200_000,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, KishanAlarmApp.ALARM_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setContentIntent(fullScreenPendingIntent)
            .setFullScreenIntent(fullScreenPendingIntent, true)
            .build()
    }

    private fun launchFullScreenActivity(
        alarmId: Int,
        snoozeCount: Int,
        scheduledMillis: Long,
        isPreview: Boolean
    ) {
        val activityIntent = Intent(this, AlarmRingingActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId)
            putExtra(AlarmReceiver.EXTRA_SNOOZE_COUNT, snoozeCount)
            putExtra(AlarmReceiver.EXTRA_SCHEDULED_MILLIS, scheduledMillis)
            putExtra(EXTRA_IS_PREVIEW, isPreview)
        }
        try {
            startActivity(activityIntent)
        } catch (_: Exception) {
            // Full-screen notification intent covers background restrictions
        }
    }

    private fun startAudio(alarm: AlarmEntity) {
        stopAudio()
        requestAlarmAudioFocus()
        val uri: Uri? = alarm.ringtoneUri?.let { Uri.parse(it) }
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)

        val targetGain = (alarm.volumePercent.coerceIn(10, 100) / 100f)

        if (uri != null) {
            try {
                mediaPlayer = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    setDataSource(applicationContext, uri)
                    isLooping = true
                    prepare()
                    val startGain = if (alarm.gradualVolume) 0.25f else targetGain
                    setVolume(startGain, startGain)
                    start()
                }

                if (alarm.gradualVolume) {
                    volumeRampJob = serviceScope.launch {
                        val steps = 10
                        for (i in 1..steps) {
                            delay(1500L)
                            val fraction = 0.25f + (targetGain - 0.25f) * (i.toFloat() / steps)
                            mediaPlayer?.setVolume(fraction, fraction)
                        }
                    }
                }
                return
            } catch (_: Exception) {
                mediaPlayer?.release()
                mediaPlayer = null
            }
        }

        // Built-in AudioTrack siren fallback if device/emulator has no default system alarm URI
        startFallbackAlarmTone(targetGain)
    }

    private fun startFallbackAlarmTone(gain: Float) {
        fallbackToneJob?.cancel()
        fallbackToneJob = serviceScope.launch(Dispatchers.Default) {
            val sampleRate = 22050
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = try {
                AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ALARM)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sampleRate)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBuf)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()
            } catch (_: Exception) {
                null
            } ?: return@launch

            val samples = ShortArray(minBuf / 2)
            var phase = 0.0
            var sampleCounter = 0L
            try {
                track.play()
                while (isActive) {
                    for (i in samples.indices) {
                        val cyclePos = (sampleCounter % sampleRate).toDouble() / sampleRate
                        val activeBeep = cyclePos < 0.22 || (cyclePos in 0.30..0.52)
                        val freq = if (cyclePos < 0.26) 880.0 else 1046.5
                        phase += 2.0 * PI * freq / sampleRate
                        val raw = if (activeBeep) sin(phase) * 0.72 * gain else 0.0
                        samples[i] = (raw.coerceIn(-0.95, 0.95) * Short.MAX_VALUE).toInt().toShort()
                        sampleCounter++
                    }
                    track.write(samples, 0, samples.size)
                }
            } finally {
                try {
                    track.stop()
                    track.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun requestAlarmAudioFocus() {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                .build()
            audioFocusRequest = req
            am.requestAudioFocus(req)
        } else {
            @Suppress("DEPRECATION")
            am.requestAudioFocus(null, AudioManager.STREAM_ALARM, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        }
    }

    private fun startVibration() {
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

        val pattern = longArrayOf(0, 600, 400, 800, 400)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect = VibrationEffect.createWaveform(pattern, 0)
            vibrator?.vibrate(effect)
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(pattern, 0)
        }
    }

    private fun handleSnooze() {
        val current = AlarmSessionStore.session.value
        val alarm = current.alarm ?: run {
            stopAlarmAndSelf()
            return
        }
        if (current.snoozeCount >= alarm.maxSnoozeCount || alarm.snoozeMinutes <= 0) {
            return
        }
        AlarmScheduler(applicationContext).scheduleSnooze(
            alarmId = alarm.id,
            snoozeMinutes = alarm.snoozeMinutes,
            nextSnoozeCount = current.snoozeCount + 1,
            originalScheduledMillis = current.scheduledTimeMillis
        )
        stopAlarmAndSelf()
    }

    private fun handleCompleteMission() {
        val current = AlarmSessionStore.session.value
        val alarm = current.alarm
        if (alarm != null && !current.isPreview) {
            serviceScope.launch(Dispatchers.IO) {
                val db = AlarmDatabase.getInstance(applicationContext)
                val settings = SettingsDataStore(applicationContext).settingsFlow.first()
                val now = System.currentTimeMillis()
                val estSleepMinutes = estimateSleepMinutes(
                    settings.bedtimeHour,
                    settings.bedtimeMinute,
                    alarm.hour,
                    alarm.minute
                )
                db.historyDao().insertHistory(
                    AlarmHistoryEntity(
                        alarmId = alarm.id,
                        alarmLabel = alarm.label,
                        scheduledTimeMillis = current.scheduledTimeMillis,
                        dismissedTimeMillis = now,
                        missionType = alarm.missionType,
                        snoozeCount = current.snoozeCount,
                        sleepDurationMinutes = estSleepMinutes
                    )
                )
                if (alarm.repeatDaysMask == 0) {
                    db.alarmDao().setAlarmEnabled(alarm.id, false)
                }
                stopAlarmAndSelf()
            }
        } else {
            stopAlarmAndSelf()
        }
    }

    private fun estimateSleepMinutes(bedH: Int, bedM: Int, wakeH: Int, wakeM: Int): Int {
        val bedTotal = bedH * 60 + bedM
        val wakeTotal = wakeH * 60 + wakeM
        val diff = if (wakeTotal >= bedTotal) wakeTotal - bedTotal else (1440 - bedTotal) + wakeTotal
        return diff.coerceIn(60, 960)
    }

    private fun stopAudio() {
        volumeRampJob?.cancel()
        volumeRampJob = null
        fallbackToneJob?.cancel()
        fallbackToneJob = null
        mediaPlayer?.let {
            try {
                if (it.isPlaying) it.stop()
                it.release()
            } catch (_: Exception) {
            }
        }
        mediaPlayer = null
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            audioFocusRequest?.let { am.abandonAudioFocusRequest(it) }
            audioFocusRequest = null
        } else {
            @Suppress("DEPRECATION")
            am.abandonAudioFocus(null)
        }
    }

    private fun stopAlarmAndSelf() {
        stopAudio()
        vibrator?.cancel()
        vibrator = null
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
        screenWakeLock?.let { if (it.isHeld) it.release() }
        screenWakeLock = null
        AlarmSessionStore.clear()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    @Suppress("DEPRECATION")
    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (wakeLock == null) {
            wakeLock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "KishanAlarmPro::AlarmServiceWakeLock"
            ).apply { acquire(30 * 60_000L) }
        }
        if (screenWakeLock == null || screenWakeLock?.isHeld == false) {
            screenWakeLock = pm.newWakeLock(
                PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                    PowerManager.ACQUIRE_CAUSES_WAKEUP or
                    PowerManager.ON_AFTER_RELEASE,
                "KishanAlarmPro::AlarmScreenWakeLock"
            ).apply { acquire(20_000L) }
        }
    }

    override fun onDestroy() {
        stopAudio()
        vibrator?.cancel()
        wakeLock?.let { if (it.isHeld) it.release() }
        screenWakeLock?.let { if (it.isHeld) it.release() }
        AlarmSessionStore.clear()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_ID = 7001
        const val ACTION_START_ALARM = "com.example.alarm.ACTION_START_ALARM"
        const val ACTION_PREVIEW_ALARM = "com.example.alarm.ACTION_PREVIEW_ALARM"
        const val ACTION_SNOOZE_ALARM = "com.example.alarm.ACTION_SNOOZE_ALARM"
        const val ACTION_COMPLETE_MISSION = "com.example.alarm.ACTION_COMPLETE_MISSION"
        const val EXTRA_IS_PREVIEW = "extra_is_preview"
    }
}
