package com.example.alarm

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.KishanAlarmApp
import com.example.data.local.AlarmDatabase
import com.example.data.local.AlarmEntity
import com.example.data.local.UserSettings
import com.example.missions.CameraWorkoutType
import com.example.model.MissionType
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.PillChip
import com.example.ui.components.PulsingOrb
import com.example.ui.screens.missions.BarcodeScannerScreen
import com.example.ui.screens.missions.ExerciseMissionScreen
import com.example.ui.screens.missions.MathChallengeScreen
import com.example.ui.screens.missions.MemoryChallengeScreen
import com.example.ui.screens.missions.PhotoVerificationScreen
import com.example.ui.screens.missions.ShakeMissionScreen
import com.example.ui.screens.missions.TypingChallengeScreen
import com.example.ui.screens.missions.WalkingMissionScreen
import com.example.ui.theme.KishanAlarmTheme
import com.example.ui.theme.LocalExtendedColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class AlarmRingingActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        configureLockScreenFlags()
        super.onCreate(savedInstanceState)

        val app = application as KishanAlarmApp

        setContent {
            val settings by app.container.settingsDataStore.settingsFlow
                .collectAsStateWithLifecycle(initialValue = UserSettings())
            val session by AlarmSessionStore.session.collectAsStateWithLifecycle()
            val intentAlarmId = intent?.getIntExtra(AlarmReceiver.EXTRA_ALARM_ID, -1) ?: -1
            val intentSnoozeCount = intent?.getIntExtra(AlarmReceiver.EXTRA_SNOOZE_COUNT, 0) ?: 0
            val intentIsPreview = intent?.getBooleanExtra(AlarmService.EXTRA_IS_PREVIEW, false) ?: false

            var fallbackAlarm by remember(intentAlarmId) { mutableStateOf<AlarmEntity?>(null) }
            var fallbackLoaded by remember(intentAlarmId) { mutableStateOf(false) }

            LaunchedEffect(intentAlarmId, session.alarm) {
                if (session.alarm == null && intentAlarmId > 0 && fallbackAlarm == null) {
                    fallbackAlarm = withContext(Dispatchers.IO) {
                        AlarmDatabase.getInstance(applicationContext).alarmDao().getAlarmById(intentAlarmId)
                    }
                    fallbackLoaded = true
                } else {
                    fallbackLoaded = true
                }
            }

            KishanAlarmTheme(
                themeMode = settings.themeMode,
                accentTheme = settings.accentTheme
            ) {
                // Prevent accidental hardware Back button dismissal
                BackHandler(enabled = true) {}

                val activeAlarm = session.alarm ?: if (session.isRinging || session.isStarting) fallbackAlarm else null
                if (!session.isRinging && !session.isStarting) {
                    LaunchedEffect(session.isRinging, session.isStarting) {
                        delay(800L)
                        val latest = AlarmSessionStore.session.value
                        if (!latest.isRinging && !latest.isStarting) {
                            finish()
                        }
                    }
                    CosmicBackground {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "Alarm Dismissed",
                                style = MaterialTheme.typography.headlineMedium
                            )
                        }
                    }
                } else if (activeAlarm == null) {
                    LaunchedEffect(fallbackLoaded, session.isStarting, session.isRinging) {
                        if (fallbackLoaded && !session.isStarting && session.alarm == null) {
                            delay(2500L)
                            val latest = AlarmSessionStore.session.value
                            if (!latest.isRinging || (latest.alarm == null && !latest.isStarting)) {
                                finish()
                            }
                        }
                    }
                    CosmicBackground {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            PulsingOrb(size = 120.dp) {
                                Icon(
                                    imageVector = Icons.Rounded.Alarm,
                                    contentDescription = "Waking alarm",
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(48.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Alarm Ringing...",
                                style = MaterialTheme.typography.headlineMedium
                            )
                        }
                    }
                } else {
                    var inMission by remember(activeAlarm.id) { mutableStateOf(false) }

                    if (!inMission) {
                        FullScreenAlarmScreen(
                            alarm = activeAlarm,
                            snoozeCount = if (session.alarm != null) session.snoozeCount else intentSnoozeCount,
                            isPreview = if (session.alarm != null) session.isPreview else intentIsPreview,
                            onStartMission = {
                                if (activeAlarm.missionEnum() == MissionType.NONE) {
                                    sendServiceAction(AlarmService.ACTION_COMPLETE_MISSION)
                                } else {
                                    inMission = true
                                }
                            },
                            onSnooze = {
                                sendServiceAction(AlarmService.ACTION_SNOOZE_ALARM)
                            }
                        )
                    } else {
                        ActiveMissionHost(
                            alarm = activeAlarm,
                            onCompleted = {
                                sendServiceAction(AlarmService.ACTION_COMPLETE_MISSION)
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureLockScreenFlags()
    }

    private fun sendServiceAction(action: String) {
        val intent = Intent(this, AlarmService::class.java).apply {
            this.action = action
        }
        startService(intent)
        if (action == AlarmService.ACTION_COMPLETE_MISSION || action == AlarmService.ACTION_SNOOZE_ALARM) {
            finish()
        }
    }

    private fun configureLockScreenFlags() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}

@Composable
fun FullScreenAlarmScreen(
    alarm: AlarmEntity,
    snoozeCount: Int,
    isPreview: Boolean,
    onStartMission: () -> Unit,
    onSnooze: () -> Unit
) {
    val ext = LocalExtendedColors.current
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val timeFormatted = remember(nowMillis) {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date(nowMillis))
    }
    val dateFormatted = remember(nowMillis) {
        SimpleDateFormat("EEEE, MMM d", Locale.getDefault()).format(Date(nowMillis))
    }

    val mission = alarm.missionEnum()
    val snoozesLeft = (alarm.maxSnoozeCount - snoozeCount).coerceAtLeast(0)

    CosmicBackground {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PillChip(
                    label = if (isPreview) "Mission Preview" else "Strict Alarm Active",
                    icon = Icons.Rounded.Alarm
                )
                PillChip(
                    label = mission.title,
                    containerColor = ext.accentSecondary.copy(alpha = 0.2f),
                    contentColor = ext.accentSecondary
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                PulsingOrb(size = 160.dp) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = "Ringing alarm",
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(64.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = timeFormatted,
                    style = MaterialTheme.typography.displayLarge,
                    modifier = Modifier.testTag("full_screen_alarm_time")
                )
                Text(
                    text = dateFormatted,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(14.dp))
                GlassCard {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        Text(
                            text = alarm.label.ifBlank { "Wake Up" },
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (mission == MissionType.NONE) {
                                "Tap below to stop alarm"
                            } else {
                                "Complete ${mission.title} to stop ringing"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GradientButton(
                    text = if (mission == MissionType.NONE) "Dismiss Alarm" else "Start Mission to Dismiss",
                    icon = Icons.Rounded.PlayArrow,
                    tag = "start_mission_dismiss_btn",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onStartMission
                )

                if (snoozesLeft > 0 && alarm.snoozeMinutes > 0 && !isPreview) {
                    OutlinedButton(
                        onClick = onSnooze,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("snooze_alarm_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Snooze,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.size(8.dp))
                        Text("Snooze ${alarm.snoozeMinutes}m ($snoozesLeft left)")
                    }
                }
            }
        }
    }
}

@Composable
private fun ActiveMissionHost(
    alarm: AlarmEntity,
    onCompleted: () -> Unit
) {
    val mission = alarm.missionEnum()
    val difficulty = alarm.difficultyEnum()
    val config = alarm.parsedConfig()

    when (mission) {
        MissionType.NONE -> {
            LaunchedEffect(Unit) { onCompleted() }
        }
        MissionType.BARCODE -> {
            BarcodeScannerScreen(
                isSetupMode = false,
                expectedBarcodeValue = config.barcodeValue,
                onBarcodeCaptured = { _, _ -> },
                onMissionCompleted = onCompleted
            )
        }
        MissionType.MATH -> {
            MathChallengeScreen(
                difficulty = difficulty,
                questionCount = config.mathQuestionCount,
                onMissionCompleted = onCompleted
            )
        }
        MissionType.TYPING -> {
            TypingChallengeScreen(
                difficulty = difficulty,
                phraseCount = config.typingPhraseCount,
                onMissionCompleted = onCompleted
            )
        }
        MissionType.MEMORY -> {
            MemoryChallengeScreen(
                difficulty = difficulty,
                pairsCount = config.memoryPairsCount,
                onMissionCompleted = onCompleted
            )
        }
        MissionType.PHOTO -> {
            PhotoVerificationScreen(
                isSetupMode = false,
                referencePhotoPath = config.photoPath,
                referenceSignature = config.photoSignature,
                referenceLabels = config.photoLabels,
                onReferenceCaptured = { _, _, _ -> },
                onMissionCompleted = onCompleted
            )
        }
        MissionType.WALKING -> {
            WalkingMissionScreen(
                targetSteps = config.walkingStepsTarget,
                onMissionCompleted = onCompleted
            )
        }
        MissionType.PUSHUP -> {
            ExerciseMissionScreen(
                workoutType = CameraWorkoutType.PUSHUP,
                targetReps = config.pushupTarget,
                onMissionCompleted = onCompleted
            )
        }
        MissionType.SAPATA -> {
            ExerciseMissionScreen(
                workoutType = CameraWorkoutType.SAPATA,
                targetReps = config.sapataTarget,
                onMissionCompleted = onCompleted
            )
        }
        MissionType.RUNNING -> {
            ExerciseMissionScreen(
                workoutType = CameraWorkoutType.RUNNING,
                targetReps = config.runningStrideTarget,
                onMissionCompleted = onCompleted
            )
        }
        MissionType.EXERCISE -> {
            ExerciseMissionScreen(
                workoutType = CameraWorkoutType.SQUAT,
                targetReps = config.exerciseSquatTarget,
                onMissionCompleted = onCompleted
            )
        }
        MissionType.SHAKE -> {
            ShakeMissionScreen(
                targetShakes = config.shakeCountTarget,
                onMissionCompleted = onCompleted
            )
        }
    }
}
