package com.example.sleep

import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.KishanAlarmApp
import com.example.MainActivity
import com.example.R
import com.example.model.SleepSoundType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

data class SleepSoundPlaybackState(
    val isPlaying: Boolean = false,
    val activeSound: SleepSoundType? = null,
    val remainingSeconds: Int = 0
)

object SleepSoundStateStore {
    private val _state = MutableStateFlow(SleepSoundPlaybackState())
    val state: StateFlow<SleepSoundPlaybackState> = _state.asStateFlow()

    fun update(state: SleepSoundPlaybackState) {
        _state.value = state
    }
}

class SleepSoundService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var audioJob: Job? = null
    private var timerJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> {
                val soundName = intent.getStringExtra(EXTRA_SOUND_TYPE) ?: SleepSoundType.RAIN.name
                val durationMinutes = intent.getIntExtra(EXTRA_DURATION_MINUTES, 30)
                val sound = SleepSoundType.entries.firstOrNull { it.name == soundName } ?: SleepSoundType.RAIN
                startPlayback(sound, durationMinutes)
            }
            ACTION_STOP -> {
                stopPlayback()
            }
        }
        return START_NOT_STICKY
    }

    private fun startPlayback(sound: SleepSoundType, durationMinutes: Int) {
        val openAppIntent = PendingIntent.getActivity(
            this,
            8001,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = PendingIntent.getService(
            this,
            8002,
            Intent(this, SleepSoundService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, KishanAlarmApp.SLEEP_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("Sleep Soundscape: ${sound.title}")
            .setContentText("Playing ambient audio • ${durationMinutes}m timer")
            .setContentIntent(openAppIntent)
            .addAction(0, "Stop", stopIntent)
            .setOngoing(true)
            .build()

        startForeground(NOTIFICATION_ID, notification)

        audioJob?.cancel()
        timerJob?.cancel()

        val totalSeconds = durationMinutes * 60
        SleepSoundStateStore.update(SleepSoundPlaybackState(true, sound, totalSeconds))

        audioJob = scope.launch {
            val sampleRate = 22050
            val bufferSize = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(4096)

            val track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(sampleRate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bufferSize)
                .setTransferMode(AudioTrack.MODE_STREAM)
                .build()

            track.play()
            val samples = ShortArray(bufferSize / 2)
            var lastSample = 0f
            var phase1 = 0.0
            var phase2 = 0.0
            var lfoPhase = 0.0

            try {
                while (isActive) {
                    for (i in samples.indices) {
                        val value: Float = when (sound) {
                            SleepSoundType.RAIN -> {
                                val white = Random.nextFloat() * 2f - 1f
                                lastSample = lastSample * 0.86f + white * 0.14f
                                val drop = if (Random.nextInt(900) == 0) 0.35f else 0f
                                (lastSample * 0.55f + drop)
                            }
                            SleepSoundType.OCEAN -> {
                                lfoPhase += 2.0 * PI * 0.14 / sampleRate
                                val waveEnv = ((sin(lfoPhase) + 1.0) * 0.5).toFloat()
                                val white = Random.nextFloat() * 2f - 1f
                                lastSample = lastSample * 0.92f + white * 0.08f
                                lastSample * (0.25f + 0.65f * waveEnv)
                            }
                            SleepSoundType.WHITE_NOISE -> {
                                val white = Random.nextFloat() * 2f - 1f
                                lastSample = lastSample * 0.72f + white * 0.28f
                                lastSample * 0.4f
                            }
                            SleepSoundType.DEEP_SPACE -> {
                                phase1 += 2.0 * PI * 96.0 / sampleRate
                                phase2 += 2.0 * PI * 144.0 / sampleRate
                                lfoPhase += 2.0 * PI * 0.08 / sampleRate
                                val mod = (0.7 + 0.3 * sin(lfoPhase)).toFloat()
                                ((sin(phase1) * 0.28 + sin(phase2) * 0.16) * mod).toFloat()
                            }
                            SleepSoundType.FOREST -> {
                                lfoPhase += 2.0 * PI * 0.22 / sampleRate
                                val breeze = ((sin(lfoPhase) + 1.2) * 0.35).toFloat()
                                val white = Random.nextFloat() * 2f - 1f
                                lastSample = lastSample * 0.94f + white * 0.06f
                                lastSample * breeze
                            }
                        }
                        samples[i] = (value.coerceIn(-0.9f, 0.9f) * Short.MAX_VALUE).toInt().toShort()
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

        timerJob = scope.launch {
            var remaining = totalSeconds
            while (isActive && remaining > 0) {
                delay(1000L)
                remaining--
                SleepSoundStateStore.update(SleepSoundPlaybackState(true, sound, remaining))
            }
            if (isActive) {
                stopPlayback()
            }
        }
    }

    private fun stopPlayback() {
        audioJob?.cancel()
        timerJob?.cancel()
        SleepSoundStateStore.update(SleepSoundPlaybackState())
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        audioJob?.cancel()
        timerJob?.cancel()
        SleepSoundStateStore.update(SleepSoundPlaybackState())
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val NOTIFICATION_ID = 8001
        const val ACTION_PLAY = "com.example.sleep.ACTION_PLAY"
        const val ACTION_STOP = "com.example.sleep.ACTION_STOP"
        const val EXTRA_SOUND_TYPE = "extra_sound_type"
        const val EXTRA_DURATION_MINUTES = "extra_duration_minutes"
    }
}
