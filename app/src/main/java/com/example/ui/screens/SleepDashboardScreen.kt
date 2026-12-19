package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.alarm.AlarmScheduler
import com.example.data.local.AlarmHistoryEntity
import com.example.data.local.UserSettings
import com.example.i18n.LocalAppStrings
import com.example.model.MissionType
import com.example.model.SleepSoundType
import com.example.sleep.SleepSoundPlaybackState
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.PillChip
import com.example.ui.theme.LocalExtendedColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SleepDashboardScreen(
    settings: UserSettings,
    history: List<AlarmHistoryEntity>,
    soundState: SleepSoundPlaybackState,
    onUpdateSchedule: (bedH: Int, bedM: Int, wakeH: Int, wakeM: Int) -> Unit,
    onPlaySound: (SleepSoundType, Int) -> Unit,
    onStopSound: () -> Unit,
    onClearHistory: () -> Unit,
    onOpenPremium: () -> Unit
) {
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val ext = LocalExtendedColors.current

    var selectedDuration by remember { mutableIntStateOf(30) }
    var editingBedtime by remember { mutableStateOf(false) }
    var editingWake by remember { mutableStateOf(false) }

    if (editingBedtime || editingWake) {
        val initialH = if (editingBedtime) settings.bedtimeHour else settings.wakeHour
        val initialM = if (editingBedtime) settings.bedtimeMinute else settings.wakeMinute
        val timeState = rememberTimePickerState(initialHour = initialH, initialMinute = initialM, is24Hour = false)
        AlertDialog(
            onDismissRequest = {
                editingBedtime = false
                editingWake = false
            },
            title = { Text(if (editingBedtime) "Set Target Bedtime" else "Set Target Wake Time") },
            text = { TimeInput(state = timeState) },
            confirmButton = {
                TextButton(onClick = {
                    if (editingBedtime) {
                        onUpdateSchedule(timeState.hour, timeState.minute, settings.wakeHour, settings.wakeMinute)
                    } else {
                        onUpdateSchedule(settings.bedtimeHour, settings.bedtimeMinute, timeState.hour, timeState.minute)
                    }
                    editingBedtime = false
                    editingWake = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = {
                    editingBedtime = false
                    editingWake = false
                }) { Text("Cancel") }
            }
        )
    }

    val totalCompleted = history.size
    val avgSleepMin = if (history.isNotEmpty()) history.map { it.sleepDurationMinutes }.average().toInt() else settings.targetSleepMinutes
    val zeroSnoozeRate = if (history.isNotEmpty()) {
        (history.count { it.snoozeCount == 0 } * 100) / history.size
    } else 100

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
                .align(Alignment.TopCenter),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.sleepDashboard,
                        style = MaterialTheme.typography.headlineLarge
                    )
                    Image(
                        painter = painterResource(id = R.drawable.img_sleep_sanctuary),
                        contentDescription = "Sleep sanctuary night aurora",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(24.dp))
                    )
                }
            }

            // Sleep Schedule Card
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), highlightBorder = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PillChip(label = "Sleep Schedule", icon = Icons.Rounded.Bedtime)
                            Text(
                                text = "Goal: ${settings.targetSleepMinutes / 60}h ${settings.targetSleepMinutes % 60}m",
                                style = MaterialTheme.typography.labelMedium,
                                color = ext.accentSecondary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = { editingBedtime = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("edit_bedtime_btn")
                            ) {
                                Icon(Icons.Rounded.NightsStay, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                val (bedTime, bedPeriod) = AlarmScheduler.format12HourTime(settings.bedtimeHour, settings.bedtimeMinute)
                                Text(text = "Bed $bedTime $bedPeriod")
                            }
                            OutlinedButton(
                                onClick = { editingWake = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("edit_wake_btn")
                            ) {
                                Icon(Icons.Rounded.WbSunny, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                val (wakeTime, wakePeriod) = AlarmScheduler.format12HourTime(settings.wakeHour, settings.wakeMinute)
                                Text(text = "Wake $wakeTime $wakePeriod")
                            }
                        }
                    }
                }
            }

            // Sleep Sounds Card
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PillChip(label = "Ambient Sleep Sounds", icon = Icons.Rounded.GraphicEq)
                            if (soundState.isPlaying) {
                                val mins = soundState.remainingSeconds / 60
                                val secs = soundState.remainingSeconds % 60
                                Text(
                                    text = String.format(Locale.getDefault(), "%02d:%02d", mins, secs),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ext.success
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(15, 30, 60).forEach { mins ->
                                FilterChip(
                                    selected = selectedDuration == mins,
                                    onClick = { selectedDuration = mins },
                                    label = { Text("${mins}m") }
                                )
                            }
                        }

                        SleepSoundType.entries.forEach { sound ->
                            val locked = sound.isProOnly && !settings.isProUnlocked
                            val isPlayingThis = soundState.isPlaying && soundState.activeSound == sound
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sound.title, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = sound.subtitle,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (locked) {
                                    TextButton(onClick = onOpenPremium) {
                                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.size(4.dp))
                                        Text("Pro")
                                    }
                                } else {
                                    IconButton(
                                        onClick = {
                                            if (isPlayingThis) onStopSound() else onPlaySound(sound, selectedDuration)
                                        },
                                        modifier = Modifier.testTag("sleep_sound_toggle_${sound.name}")
                                    ) {
                                        Icon(
                                            imageVector = if (isPlayingThis) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                            contentDescription = if (isPlayingThis) "Stop sound" else "Play ${sound.title}",
                                            tint = if (isPlayingThis) MaterialTheme.colorScheme.error else ext.accentSecondary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Weekly Report & Wake-up Stats
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), highlightBorder = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text("Weekly Wake-Up Report", style = MaterialTheme.typography.titleLarge)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            StatBlock("Avg Sleep", "${avgSleepMin / 60}h ${avgSleepMin % 60}m")
                            StatBlock("No-Snooze", "$zeroSnoozeRate%")
                            StatBlock("Missions", "$totalCompleted")
                        }

                        WeeklySleepBarChart(history = history)

                        if (!settings.isProUnlocked) {
                            GradientButton(
                                text = "Unlock Pro Deep Sleep Insights",
                                onClick = onOpenPremium,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            Text(
                                text = "Pro Insight: Your zero-snooze rate is $zeroSnoozeRate% across $totalCompleted logged alarms.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = ext.accentSecondary
                            )
                        }
                    }
                }
            }

            // Alarm History Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = ext.accentSecondary)
                        Text("Alarm History", style = MaterialTheme.typography.titleLarge)
                    }
                    if (history.isNotEmpty()) {
                        TextButton(onClick = onClearHistory) { Text("Clear") }
                    }
                }
            }

            if (history.isEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "No wake-up records yet. Completed alarm missions appear here automatically.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(history.take(15), key = { it.id }) { entry ->
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.alarmLabel, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = SimpleDateFormat("EEE, MMM d • hh:mm a", Locale.getDefault())
                                        .format(Date(entry.dismissedTimeMillis)),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                PillChip(label = MissionType.safeValueOf(entry.missionType).title)
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Snoozes: ${entry.snoozeCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
private fun StatBlock(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = LocalExtendedColors.current.accentSecondary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun WeeklySleepBarChart(history: List<AlarmHistoryEntity>) {
    val ext = LocalExtendedColors.current
    val dayNames = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    val dayMinutes = remember(history) {
        val buckets = IntArray(7)
        val counts = IntArray(7)
        val cal = Calendar.getInstance()
        history.forEach { entry ->
            cal.timeInMillis = entry.dismissedTimeMillis
            val idx = when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> 0
                Calendar.TUESDAY -> 1
                Calendar.WEDNESDAY -> 2
                Calendar.THURSDAY -> 3
                Calendar.FRIDAY -> 4
                Calendar.SATURDAY -> 5
                else -> 6
            }
            buckets[idx] += entry.sleepDurationMinutes
            counts[idx]++
        }
        List(7) { i -> if (counts[i] > 0) buckets[i] / counts[i] else 0 }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(110.dp)
        ) {
            val barWidth = size.width / 11f
            val spacing = (size.width - barWidth * 7) / 6f
            val maxMin = 600f
            dayMinutes.forEachIndexed { idx, mins ->
                val x = idx * (barWidth + spacing)
                val ratio = (mins / maxMin).coerceIn(0.08f, 1f)
                val barHeight = size.height * ratio
                drawRoundRect(
                    color = ext.glassBorder.copy(alpha = 0.25f),
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = CornerRadius(12f, 12f)
                )
                if (mins > 0) {
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(ext.accentSecondary, ext.accentPrimary)),
                        topLeft = Offset(x, size.height - barHeight),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(12f, 12f)
                    )
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            dayNames.forEach { d ->
                Text(
                    text = d,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
