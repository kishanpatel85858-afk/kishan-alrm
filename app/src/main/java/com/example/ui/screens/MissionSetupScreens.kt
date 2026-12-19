package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AlarmOff
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.rememberAsyncImagePainter
import com.example.model.MissionDifficulty
import com.example.model.MissionType
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.PillChip
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.viewmodel.AlarmDraft
import java.io.File
import kotlin.math.roundToInt

@Composable
fun MissionSelectionScreen(
    selectedMission: MissionType,
    isProUnlocked: Boolean,
    onSelectMission: (MissionType) -> Unit,
    onOpenPremium: () -> Unit,
    onBack: () -> Unit
) {
    val ext = LocalExtendedColors.current

    CosmicBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("mission_select_back_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                        Column {
                            Text("Choose Mission", style = MaterialTheme.typography.headlineMedium)
                            Text(
                                text = "Select how you must prove you are awake",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                items(MissionType.entries) { mission ->
                    val locked = mission.isProOnly && !isProUnlocked
                    val isSelected = mission == selectedMission
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("mission_option_${mission.name}"),
                        highlightBorder = isSelected,
                        onClick = {
                            if (locked) onOpenPremium() else onSelectMission(mission)
                        }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = missionIcon(mission),
                                    contentDescription = null,
                                    tint = if (isSelected) ext.accentSecondary else ext.accentPrimary,
                                    modifier = Modifier.size(32.dp)
                                )
                                Column {
                                    Text(
                                        text = mission.title,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = mission.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (locked) {
                                PillChip(
                                    label = "PRO",
                                    icon = Icons.Rounded.Lock,
                                    containerColor = ext.accentPrimary.copy(alpha = 0.25f),
                                    contentColor = ext.accentSecondary
                                )
                            } else if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = ext.success
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MissionConfigScreen(
    draft: AlarmDraft,
    onUpdateDraft: ((AlarmDraft) -> AlarmDraft) -> Unit,
    onOpenBarcodeScannerSetup: () -> Unit,
    onOpenPhotoCaptureSetup: () -> Unit,
    onDone: () -> Unit
) {
    val ext = LocalExtendedColors.current
    val mission = draft.missionType
    val cfg = draft.missionConfig

    CosmicBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(20.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = onDone) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                        }
                        Column {
                            Text("Configure ${mission.title}", style = MaterialTheme.typography.headlineMedium)
                            Text(
                                text = mission.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (mission in setOf(MissionType.MATH, MissionType.TYPING, MissionType.MEMORY)) {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Mission Difficulty", style = MaterialTheme.typography.titleMedium)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    MissionDifficulty.entries.forEach { diff ->
                                        FilterChip(
                                            selected = draft.missionDifficulty == diff,
                                            onClick = { onUpdateDraft { it.copy(missionDifficulty = diff) } },
                                            label = { Text(diff.label) }
                                        )
                                    }
                                }
                            }
                        }
                    }

                    GlassCard(modifier = Modifier.fillMaxWidth(), highlightBorder = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            when (mission) {
                                MissionType.BARCODE -> {
                                    Text("Saved Target Barcode", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = if (cfg.barcodeValue.isNotBlank()) {
                                            "Code: ${cfg.barcodeValue} (${cfg.barcodeFormat})"
                                        } else {
                                            "No barcode registered yet. Scan an item in your bathroom or kitchen."
                                        },
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = if (cfg.barcodeValue.isNotBlank()) ext.success else ext.warning
                                    )
                                    GradientButton(
                                        text = if (cfg.barcodeValue.isBlank()) "Scan & Save Barcode" else "Re-scan Barcode",
                                        icon = Icons.Rounded.QrCodeScanner,
                                        tag = "setup_scan_barcode_btn",
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = onOpenBarcodeScannerSetup
                                    )
                                }
                                MissionType.PHOTO -> {
                                    Text("Saved Reference Photo", style = MaterialTheme.typography.titleMedium)
                                    if (cfg.photoPath.isNotBlank() && File(cfg.photoPath).exists()) {
                                        Image(
                                            painter = rememberAsyncImagePainter(File(cfg.photoPath)),
                                            contentDescription = "Saved reference photo",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(170.dp)
                                                .clip(RoundedCornerShape(16.dp))
                                        )
                                        if (cfg.photoLabels.isNotEmpty()) {
                                            Text(
                                                text = "Detected scene tags: ${cfg.photoLabels.joinToString(", ")}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = ext.accentSecondary
                                            )
                                        }
                                    } else {
                                        Text(
                                            text = "No reference photo captured yet.",
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = ext.warning
                                        )
                                    }
                                    GradientButton(
                                        text = if (cfg.photoPath.isBlank()) "Capture Reference Photo" else "Retake Reference Photo",
                                        icon = Icons.Rounded.CameraAlt,
                                        tag = "setup_capture_photo_btn",
                                        modifier = Modifier.fillMaxWidth(),
                                        onClick = onOpenPhotoCaptureSetup
                                    )
                                }
                                MissionType.MATH -> {
                                    TargetSlider(
                                        title = "Equations to Solve",
                                        value = cfg.mathQuestionCount,
                                        range = 1f..10f,
                                        unit = "problems",
                                        onChange = { count ->
                                            onUpdateDraft {
                                                it.copy(missionConfig = it.missionConfig.copy(mathQuestionCount = count))
                                            }
                                        }
                                    )
                                }
                                MissionType.TYPING -> {
                                    TargetSlider(
                                        title = "Sentences to Type",
                                        value = cfg.typingPhraseCount,
                                        range = 1f..4f,
                                        unit = "phrases",
                                        onChange = { count ->
                                            onUpdateDraft {
                                                it.copy(missionConfig = it.missionConfig.copy(typingPhraseCount = count))
                                            }
                                        }
                                    )
                                }
                                MissionType.MEMORY -> {
                                    Text(
                                        text = "Grid adjusts automatically with difficulty: Easy (6 pairs), Medium (8 pairs), Hard (10 pairs).",
                                        style = MaterialTheme.typography.bodyLarge
                                    )
                                }
                                MissionType.WALKING -> {
                                    TargetSlider(
                                        title = "Steps Required",
                                        value = cfg.walkingStepsTarget,
                                        range = 10f..120f,
                                        unit = "steps",
                                        onChange = { steps ->
                                            onUpdateDraft {
                                                it.copy(missionConfig = it.missionConfig.copy(walkingStepsTarget = steps))
                                            }
                                        }
                                    )
                                }
                                MissionType.PUSHUP -> {
                                    TargetSlider(
                                        title = "Push-ups Required (Camera Pose)",
                                        value = cfg.pushupTarget,
                                        range = 3f..40f,
                                        unit = "push-ups",
                                        onChange = { reps ->
                                            onUpdateDraft {
                                                it.copy(missionConfig = it.missionConfig.copy(pushupTarget = reps))
                                            }
                                        }
                                    )
                                }
                                MissionType.SAPATA -> {
                                    TargetSlider(
                                        title = "Sapata Reps Required (Camera Pose)",
                                        value = cfg.sapataTarget,
                                        range = 3f..25f,
                                        unit = "sapatas",
                                        onChange = { reps ->
                                            onUpdateDraft {
                                                it.copy(missionConfig = it.missionConfig.copy(sapataTarget = reps))
                                            }
                                        }
                                    )
                                }
                                MissionType.RUNNING -> {
                                    TargetSlider(
                                        title = "Running Strides Required (Camera Pose)",
                                        value = cfg.runningStrideTarget,
                                        range = 5f..100f,
                                        unit = "strides",
                                        onChange = { strides ->
                                            onUpdateDraft {
                                                it.copy(missionConfig = it.missionConfig.copy(runningStrideTarget = strides))
                                            }
                                        }
                                    )
                                }
                                MissionType.EXERCISE -> {
                                    TargetSlider(
                                        title = "Squats Required (Camera Pose)",
                                        value = cfg.exerciseSquatTarget,
                                        range = 3f..25f,
                                        unit = "squats",
                                        onChange = { squats ->
                                            onUpdateDraft {
                                                it.copy(missionConfig = it.missionConfig.copy(exerciseSquatTarget = squats))
                                            }
                                        }
                                    )
                                }
                                MissionType.SHAKE -> {
                                    TargetSlider(
                                        title = "Shake Repetitions",
                                        value = cfg.shakeCountTarget,
                                        range = 10f..60f,
                                        unit = "shakes",
                                        onChange = { shakes ->
                                            onUpdateDraft {
                                                it.copy(missionConfig = it.missionConfig.copy(shakeCountTarget = shakes))
                                            }
                                        }
                                    )
                                }
                                MissionType.NONE -> {
                                    Text("No extra configuration required for Classic Ring.")
                                }
                            }
                        }
                    }
                }

                GradientButton(
                    text = "Confirm Mission Setup",
                    icon = Icons.Rounded.Check,
                    tag = "confirm_mission_config_btn",
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onDone
                )
            }
        }
    }
}

@Composable
private fun TargetSlider(
    title: String,
    value: Int,
    range: ClosedFloatingPointRange<Float>,
    unit: String,
    onChange: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                text = "$value $unit",
                style = MaterialTheme.typography.titleMedium,
                color = LocalExtendedColors.current.accentSecondary
            )
        }
        Slider(
            value = value.toFloat().coerceIn(range.start, range.endInclusive),
            onValueChange = { onChange(it.roundToInt()) },
            valueRange = range
        )
    }
}

fun missionIcon(mission: MissionType): ImageVector = when (mission) {
    MissionType.NONE -> Icons.Rounded.AlarmOff
    MissionType.BARCODE -> Icons.Rounded.QrCodeScanner
    MissionType.MATH -> Icons.Rounded.Calculate
    MissionType.TYPING -> Icons.Rounded.Keyboard
    MissionType.MEMORY -> Icons.Rounded.GridView
    MissionType.PHOTO -> Icons.Rounded.PhotoCamera
    MissionType.WALKING -> Icons.AutoMirrored.Rounded.DirectionsWalk
    MissionType.PUSHUP -> Icons.Rounded.FitnessCenter
    MissionType.SAPATA -> Icons.Rounded.AccessibilityNew
    MissionType.RUNNING -> Icons.AutoMirrored.Rounded.DirectionsRun
    MissionType.EXERCISE -> Icons.Rounded.FitnessCenter
    MissionType.SHAKE -> Icons.Rounded.Vibration
}
