package com.example.ui.screens.missions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.PillChip
import com.example.ui.theme.LocalExtendedColors
import kotlin.math.abs
import kotlin.math.sqrt

@Composable
fun WalkingMissionScreen(
    targetSteps: Int,
    onMissionCompleted: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalExtendedColors.current
    val safeTarget = targetSteps.coerceIn(5, 300)

    var hasPermission by remember {
        mutableStateOf(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACTIVITY_RECOGNITION) ==
                    PackageManager.PERMISSION_GRANTED
            } else true
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !hasPermission) {
            permLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
        }
    }

    var stepsTaken by remember { mutableIntStateOf(0) }
    var sensorLabel by remember { mutableStateOf("Initializing motion sensor...") }
    var completed by remember { mutableStateOf(false) }

    LaunchedEffect(stepsTaken) {
        if (stepsTaken >= safeTarget && !completed) {
            completed = true
            onMissionCompleted()
        }
    }

    DisposableEffect(hasPermission) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val stepDetector = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR)
        val stepCounter = sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        val accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        var initialCounterBaseline: Float? = null
        var lastAccelStepMs = 0L
        var filteredMag = 9.81f

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                when (event.sensor.type) {
                    Sensor.TYPE_STEP_DETECTOR -> {
                        stepsTaken += event.values.size.coerceAtLeast(1)
                    }
                    Sensor.TYPE_STEP_COUNTER -> {
                        val total = event.values.firstOrNull() ?: return
                        val baseline = initialCounterBaseline
                        if (baseline == null) {
                            initialCounterBaseline = total
                        } else {
                            val delta = (total - baseline).toInt().coerceAtLeast(0)
                            if (delta > stepsTaken) stepsTaken = delta
                        }
                    }
                    Sensor.TYPE_ACCELEROMETER -> {
                        val x = event.values[0]
                        val y = event.values[1]
                        val z = event.values[2]
                        val mag = sqrt(x * x + y * y + z * z)
                        filteredMag = filteredMag * 0.8f + mag * 0.2f
                        val delta = abs(mag - filteredMag)
                        val now = System.currentTimeMillis()
                        if (delta > 3.2f && now - lastAccelStepMs > 380L) {
                            lastAccelStepMs = now
                            stepsTaken++
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        if (hasPermission && stepDetector != null) {
            sensorLabel = "Hardware Step Detector Active"
            sensorManager.registerListener(listener, stepDetector, SensorManager.SENSOR_DELAY_FASTEST)
        } else if (hasPermission && stepCounter != null) {
            sensorLabel = "Hardware Step Counter Active"
            sensorManager.registerListener(listener, stepCounter, SensorManager.SENSOR_DELAY_UI)
        } else if (accel != null) {
            sensorLabel = "Accelerometer Cadence Sensor Active"
            sensorManager.registerListener(listener, accel, SensorManager.SENSOR_DELAY_GAME)
        } else {
            sensorLabel = "No hardware step or accelerometer sensor detected on this device"
        }

        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    val progress by animateFloatAsState(
        targetValue = (stepsTaken.toFloat() / safeTarget).coerceIn(0f, 1f),
        label = "walking_progress"
    )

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
                    label = "Walking Mission",
                    icon = Icons.AutoMirrored.Rounded.DirectionsWalk
                )
                PillChip(
                    label = if (hasPermission) "Sensor Ready" else "Permission Needed",
                    containerColor = if (hasPermission) ext.success.copy(alpha = 0.2f) else MaterialTheme.colorScheme.error.copy(alpha = 0.2f),
                    contentColor = if (hasPermission) ext.success else MaterialTheme.colorScheme.error
                )
            }

            Box(
                modifier = Modifier.size(240.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 18.dp.toPx()
                    drawArc(
                        color = ext.glassBorder,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.sweepGradient(listOf(ext.accentPrimary, ext.accentSecondary, ext.accentPrimary)),
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$stepsTaken",
                        style = MaterialTheme.typography.displayLarge,
                        modifier = Modifier.testTag("walking_step_count")
                    )
                    Text(
                        text = "of $safeTarget steps",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            GlassCard(modifier = Modifier.fillMaxWidth(), highlightBorder = true) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = sensorLabel,
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "Get out of bed and walk with your phone to complete the mission.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    if (!hasPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        Spacer(modifier = Modifier.height(6.dp))
                        GradientButton(
                            text = "Grant Activity Recognition",
                            onClick = { permLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ShakeMissionScreen(
    targetShakes: Int,
    onMissionCompleted: () -> Unit
) {
    val context = LocalContext.current
    val ext = LocalExtendedColors.current
    val safeTarget = targetShakes.coerceIn(5, 100)

    var shakeCount by remember { mutableIntStateOf(0) }
    var currentIntensity by remember { mutableFloatStateOf(0f) }
    var lastShakeMs by remember { mutableLongStateOf(0L) }
    var completed by remember { mutableStateOf(false) }

    LaunchedEffect(shakeCount) {
        if (shakeCount >= safeTarget && !completed) {
            completed = true
            onMissionCompleted()
        }
    }

    DisposableEffect(Unit) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                val linearMag = abs(sqrt(x * x + y * y + z * z) - SensorManager.GRAVITY_EARTH)
                currentIntensity = linearMag
                val now = System.currentTimeMillis()
                if (linearMag > 11.5f && now - lastShakeMs > 220L) {
                    lastShakeMs = now
                    shakeCount++
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        if (accelerometer != null) {
            sensorManager.registerListener(listener, accelerometer, SensorManager.SENSOR_DELAY_GAME)
        }

        onDispose {
            sensorManager.unregisterListener(listener)
        }
    }

    val progress by animateFloatAsState(
        targetValue = (shakeCount.toFloat() / safeTarget).coerceIn(0f, 1f),
        label = "shake_progress"
    )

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
                PillChip(label = "Shake Boost", icon = Icons.Rounded.Vibration)
                PillChip(label = "Force: ${String.format("%.1f", currentIntensity)} m/s²")
            }

            Box(
                modifier = Modifier.size(240.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 18.dp.toPx()
                    drawArc(
                        color = ext.glassBorder,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.sweepGradient(listOf(ext.accentSecondary, ext.accentPrimary, ext.accentSecondary)),
                        startAngle = -90f,
                        sweepAngle = 360f * progress,
                        useCenter = false,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "$shakeCount",
                        style = MaterialTheme.typography.displayLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag("shake_count_text")
                    )
                    Text(
                        text = "of $safeTarget shakes",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            GlassCard(modifier = Modifier.fillMaxWidth(), highlightBorder = true) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Vibration,
                        contentDescription = null,
                        tint = ext.accentSecondary,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = "Shake your device vigorously!",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Powered by real hardware accelerometer telemetry.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}
