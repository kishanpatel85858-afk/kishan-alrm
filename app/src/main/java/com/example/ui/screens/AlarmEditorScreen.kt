package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.automirrored.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.alarm.AlarmScheduler
import com.example.i18n.LocalAppStrings
import com.example.model.MissionType
import com.example.ui.components.CosmicBackground
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.PillChip
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.viewmodel.AlarmDraft
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AlarmEditorScreen(
    isEditMode: Boolean,
    draft: AlarmDraft,
    onUpdateDraft: ((AlarmDraft) -> AlarmDraft) -> Unit,
    onOpenMissionSelection: () -> Unit,
    onOpenMissionConfig: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val ext = LocalExtendedColors.current

    var pickerRevision by remember { mutableIntStateOf(0) }
    val timeState = key(draft.id, isEditMode, pickerRevision) {
        rememberTimePickerState(
            initialHour = draft.hour,
            initialMinute = draft.minute,
            is24Hour = false
        )
    }

    LaunchedEffect(timeState.hour, timeState.minute) {
        if (timeState.hour != draft.hour || timeState.minute != draft.minute) {
            onUpdateDraft { it.copy(hour = timeState.hour, minute = timeState.minute) }
        }
    }

    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val ringtoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                result.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            }
            val title = if (uri != null) {
                try {
                    RingtoneManager.getRingtone(context, uri)?.getTitle(context) ?: "Custom Ringtone"
                } catch (_: Exception) {
                    "Custom Ringtone"
                }
            } else {
                "Cosmic Pulse (Built-in)"
            }
            onUpdateDraft {
                it.copy(
                    ringtoneUri = uri?.toString(),
                    ringtoneTitle = title
                )
            }
        }
    }

    if (showDatePicker) {
        val dateState = rememberDatePickerState(initialSelectedDateMillis = draft.specificDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateDraft { it.copy(specificDateMillis = dateState.selectedDateMillis, repeatDaysMask = 0) }
                    showDatePicker = false
                }) { Text("Set Date") }
            },
            dismissButton = {
                TextButton(onClick = {
                    onUpdateDraft { it.copy(specificDateMillis = null) }
                    showDatePicker = false
                }) { Text("Clear") }
            }
        ) {
            DatePicker(state = dateState)
        }
    }

    CosmicBackground {
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 680.dp)
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .testTag("alarm_editor_list"),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 36.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("editor_back_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back"
                                )
                            }
                            Text(
                                text = if (isEditMode) strings.editAlarm else strings.addAlarm,
                                style = MaterialTheme.typography.headlineMedium
                            )
                        }
                        if (isEditMode) {
                            IconButton(
                                onClick = onDelete,
                                modifier = Modifier.testTag("editor_delete_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = strings.deleteAlarm,
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                // Time Picker Card with AM/PM + Live Ring Countdown
                item {
                    val (displayTime12, displayPeriod) = AlarmScheduler.format12HourTime(draft.hour, draft.minute)
                    val nextRingPreview = remember(
                        draft.hour,
                        draft.minute,
                        draft.repeatDaysMask,
                        draft.specificDateMillis,
                        draft.enabled,
                        nowMillis / 1000L
                    ) {
                        AlarmScheduler.formatNextRingPreview(draft.toEntity(), nowMillis)
                    }

                    GlassCard(modifier = Modifier.fillMaxWidth(), highlightBorder = true) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = displayTime12,
                                        style = MaterialTheme.typography.displayMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = displayPeriod,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = ext.accentSecondary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(bottom = 6.dp)
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    val isAm = draft.hour < 12
                                    FilterChip(
                                        selected = isAm,
                                        onClick = {
                                            if (!isAm) {
                                                onUpdateDraft { it.copy(hour = (it.hour - 12).coerceIn(0, 11)) }
                                                pickerRevision++
                                            }
                                        },
                                        label = { Text("AM", fontWeight = FontWeight.Bold) },
                                        modifier = Modifier.testTag("am_toggle_btn")
                                    )
                                    FilterChip(
                                        selected = !isAm,
                                        onClick = {
                                            if (isAm) {
                                                onUpdateDraft { it.copy(hour = (it.hour + 12).coerceIn(12, 23)) }
                                                pickerRevision++
                                            }
                                        },
                                        label = { Text("PM", fontWeight = FontWeight.Bold) },
                                        modifier = Modifier.testTag("pm_toggle_btn")
                                    )
                                }
                            }

                            TimeInput(state = timeState)

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                listOf(1, 2, 5, 15).forEach { addMins ->
                                    FilterChip(
                                        selected = false,
                                        onClick = {
                                            val cal = Calendar.getInstance().apply {
                                                add(Calendar.MINUTE, addMins)
                                            }
                                            onUpdateDraft {
                                                it.copy(
                                                    hour = cal.get(Calendar.HOUR_OF_DAY),
                                                    minute = cal.get(Calendar.MINUTE),
                                                    repeatDaysMask = 0,
                                                    specificDateMillis = null
                                                )
                                            }
                                            pickerRevision++
                                        },
                                        label = { Text("Now +${addMins}m") }
                                    )
                                }
                            }

                            PillChip(
                                label = nextRingPreview,
                                icon = Icons.Rounded.Schedule,
                                containerColor = ext.accentPrimary.copy(alpha = 0.22f),
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Label & Schedule Card
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            OutlinedTextField(
                                value = draft.label,
                                onValueChange = { txt -> onUpdateDraft { it.copy(label = txt.take(60)) } },
                                label = { Text("Alarm Label") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("alarm_label_input")
                            )

                            Text(
                                text = "Repeat Days",
                                style = MaterialTheme.typography.labelLarge
                            )
                            val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                dayLetters.forEachIndexed { idx, letter ->
                                    val selected = (draft.repeatDaysMask and (1 shl idx)) != 0
                                    Surface(
                                        modifier = Modifier
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .testTag("repeat_day_$idx")
                                            .clickable {
                                                val nextMask = draft.repeatDaysMask xor (1 shl idx)
                                                onUpdateDraft {
                                                    it.copy(
                                                        repeatDaysMask = nextMask,
                                                        specificDateMillis = if (nextMask != 0) null else it.specificDateMillis
                                                    )
                                                }
                                            },
                                        shape = CircleShape,
                                        color = if (selected) ext.accentPrimary else Color.Transparent,
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) ext.accentPrimary else ext.glassBorder
                                        )
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = letter,
                                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = { showDatePicker = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.size(8.dp))
                                Text(
                                    text = draft.specificDateMillis?.let {
                                        "One-time Date: " + SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(it))
                                    } ?: "Optional: Pick Specific Date"
                                )
                            }
                        }
                    }
                }

                // Camera Workout Quick-Select + Dismissal Mission Card
                item {
                    val cameraWorkouts = listOf(
                        Triple(MissionType.PUSHUP, "Push-ups", Icons.Rounded.FitnessCenter),
                        Triple(MissionType.RUNNING, "Running", Icons.AutoMirrored.Rounded.DirectionsRun),
                        Triple(MissionType.SAPATA, "Sapata", Icons.Rounded.AccessibilityNew),
                        Triple(MissionType.EXERCISE, "Squats", Icons.Rounded.FitnessCenter)
                    )
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        highlightBorder = true
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Psychology,
                                        contentDescription = null,
                                        tint = ext.accentSecondary
                                    )
                                    Column {
                                        Text(
                                            text = "Camera Workout & Mission",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = draft.missionType.title,
                                            style = MaterialTheme.typography.titleLarge
                                        )
                                    }
                                }
                                TextButton(
                                    onClick = onOpenMissionSelection,
                                    modifier = Modifier.testTag("mission_selector_card")
                                ) {
                                    Text("All Missions")
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = "Choose any mission"
                                    )
                                }
                            }

                            // 2x2 Quick-Pick Grid for Camera Pose Missions
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                cameraWorkouts.chunked(2).forEach { pair ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        pair.forEach { (mType, shortLabel, icon) ->
                                            val selected = draft.missionType == mType
                                            Surface(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .testTag("quick_mission_${mType.name}")
                                                    .clickable {
                                                        onUpdateDraft { it.copy(missionType = mType) }
                                                    },
                                                shape = RoundedCornerShape(14.dp),
                                                color = if (selected) ext.accentPrimary.copy(alpha = 0.24f) else Color.Transparent,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (selected) ext.accentSecondary else ext.glassBorder
                                                )
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = icon,
                                                        contentDescription = shortLabel,
                                                        tint = if (selected) ext.accentSecondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Text(
                                                        text = shortLabel,
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Text(
                                text = draft.missionType.subtitle,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            // Inline Target Reps/Strides Slider for Camera Workouts
                            when (draft.missionType) {
                                MissionType.PUSHUP -> {
                                    InlineMissionTargetSlider(
                                        label = "Target Push-ups",
                                        value = draft.missionConfig.pushupTarget,
                                        unit = "push-ups",
                                        range = 3f..40f,
                                        onValueChange = { reps ->
                                            onUpdateDraft {
                                                it.copy(missionConfig = it.missionConfig.copy(pushupTarget = reps))
                                            }
                                        }
                                    )
                                }
                                MissionType.RUNNING -> {
                                    InlineMissionTargetSlider(
                                        label = "Target Running Strides",
                                        value = draft.missionConfig.runningStrideTarget,
                                        unit = "strides",
                                        range = 5f..100f,
                                        onValueChange = { strides ->
                                            onUpdateDraft {
                                                it.copy(missionConfig = it.missionConfig.copy(runningStrideTarget = strides))
                                            }
                                        }
                                    )
                                }
                                MissionType.SAPATA -> {
                                    InlineMissionTargetSlider(
                                        label = "Target Sapatas",
                                        value = draft.missionConfig.sapataTarget,
                                        unit = "sapatas",
                                        range = 3f..25f,
                                        onValueChange = { reps ->
                                            onUpdateDraft {
                                                it.copy(missionConfig = it.missionConfig.copy(sapataTarget = reps))
                                            }
                                        }
                                    )
                                }
                                MissionType.EXERCISE -> {
                                    InlineMissionTargetSlider(
                                        label = "Target Squats",
                                        value = draft.missionConfig.exerciseSquatTarget,
                                        unit = "squats",
                                        range = 3f..25f,
                                        onValueChange = { squats ->
                                            onUpdateDraft {
                                                it.copy(missionConfig = it.missionConfig.copy(exerciseSquatTarget = squats))
                                            }
                                        }
                                    )
                                }
                                MissionType.NONE -> Unit
                                else -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        PillChip(label = "Difficulty: ${draft.missionDifficulty.label}")
                                        TextButton(
                                            onClick = onOpenMissionConfig,
                                            modifier = Modifier.testTag("configure_mission_btn")
                                        ) {
                                            Text("Configure")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Sound, Volume, Vibration & Snooze
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                                            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select Alarm Ringtone")
                                            putExtra(
                                                RingtoneManager.EXTRA_RINGTONE_EXISTING_URI,
                                                draft.ringtoneUri?.let { Uri.parse(it) }
                                            )
                                        }
                                        ringtoneLauncher.launch(intent)
                                    }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        tint = ext.accentSecondary
                                    )
                                    Column {
                                        Text("Ringtone", style = MaterialTheme.typography.labelMedium)
                                        Text(
                                            text = draft.ringtoneTitle,
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                    }
                                }
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                            }

                            Column {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Alarm Volume", style = MaterialTheme.typography.labelLarge)
                                    Text("${draft.volumePercent}%", style = MaterialTheme.typography.labelMedium)
                                }
                                Slider(
                                    value = draft.volumePercent.toFloat(),
                                    onValueChange = { v -> onUpdateDraft { it.copy(volumePercent = v.toInt()) } },
                                    valueRange = 15f..100f
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Gradual Volume Fade-In", style = MaterialTheme.typography.bodyLarge)
                                Switch(
                                    checked = draft.gradualVolume,
                                    onCheckedChange = { c -> onUpdateDraft { it.copy(gradualVolume = c) } }
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Vibrate", style = MaterialTheme.typography.bodyLarge)
                                Switch(
                                    checked = draft.vibrate,
                                    onCheckedChange = { c -> onUpdateDraft { it.copy(vibrate = c) } }
                                )
                            }

                            Text("Snooze Duration", style = MaterialTheme.typography.labelLarge)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf(0 to "Off", 3 to "3m", 5 to "5m", 10 to "10m", 15 to "15m").forEach { (mins, label) ->
                                    FilterChip(
                                        selected = if (mins == 0) draft.maxSnoozeCount == 0 else draft.maxSnoozeCount > 0 && draft.snoozeMinutes == mins,
                                        onClick = {
                                            if (mins == 0) {
                                                onUpdateDraft { it.copy(maxSnoozeCount = 0) }
                                            } else {
                                                onUpdateDraft {
                                                    it.copy(
                                                        snoozeMinutes = mins,
                                                        maxSnoozeCount = if (it.maxSnoozeCount == 0) 3 else it.maxSnoozeCount
                                                    )
                                                }
                                            }
                                        },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (validationError != null) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = validationError!!,
                                    color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }

                item {
                    GradientButton(
                        text = strings.saveAlarm,
                        icon = Icons.Rounded.Check,
                        tag = "save_alarm_btn",
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            when {
                                draft.missionType == MissionType.BARCODE && draft.missionConfig.barcodeValue.isBlank() -> {
                                    validationError = "Please scan & save a target barcode in Configure Mission first."
                                }
                                draft.missionType == MissionType.PHOTO && draft.missionConfig.photoSignature.isBlank() -> {
                                    validationError = "Please capture a reference photo in Configure Mission first."
                                }
                                else -> {
                                    validationError = null
                                    onSave()
                                }
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun InlineMissionTargetSlider(
    label: String,
    value: Int,
    unit: String,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.labelLarge)
            Text(
                text = "$value $unit",
                style = MaterialTheme.typography.labelLarge,
                color = LocalExtendedColors.current.accentSecondary,
                fontWeight = FontWeight.Bold
            )
        }
        Slider(
            value = value.toFloat().coerceIn(range.start, range.endInclusive),
            onValueChange = { onValueChange(it.roundToInt()) },
            valueRange = range
        )
    }
}
