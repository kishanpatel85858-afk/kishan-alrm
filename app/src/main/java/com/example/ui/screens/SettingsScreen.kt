package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.alarm.PermissionHelper
import com.example.data.local.UserSettings
import com.example.data.remote.GoogleAuthHelper
import com.example.i18n.LocalAppStrings
import com.example.model.AppLanguage
import com.example.model.MissionDifficulty
import com.example.ui.components.GlassCard
import com.example.ui.components.GradientButton
import com.example.ui.components.PillChip
import com.example.ui.theme.LocalExtendedColors
import com.example.ui.theme.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

@Composable
fun SettingsScreen(
    settings: UserSettings,
    isCloudBusy: Boolean,
    cloudMessage: String?,
    onSetThemeMode: (ThemeMode) -> Unit,
    onSetLanguage: (AppLanguage) -> Unit,
    onSetDefaultVolume: (Int) -> Unit,
    onSetDefaultVibrate: (Boolean) -> Unit,
    onSetDefaultDifficulty: (MissionDifficulty) -> Unit,
    onSetAnalyticsConsent: (Boolean) -> Unit,
    onSetCloudAutoSync: (Boolean) -> Unit,
    onBackupToCloud: () -> Unit,
    onRestoreFromCloud: () -> Unit,
    onClearCloudMessage: () -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val scope = rememberCoroutineScope()
    val strings = LocalAppStrings.current
    val ext = LocalExtendedColors.current

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth -> currentUser = auth.currentUser }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    var authError by remember { mutableStateOf<String?>(null) }
    var isSigningIn by remember { mutableStateOf(false) }
    var permStatus by remember { mutableStateOf(PermissionHelper.checkStatus(context)) }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) {
        permStatus = PermissionHelper.checkStatus(context)
    }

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
                Text(strings.settingsTitle, style = MaterialTheme.typography.headlineLarge)
            }

            // Firebase Cloud Backup & Google Auth
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), highlightBorder = true) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = ext.accentSecondary)
                            Text(strings.cloudBackupTitle, style = MaterialTheme.typography.titleLarge)
                        }

                        if (currentUser == null) {
                            Text(
                                text = "Sign in optionally with Google to back up alarms, wake-up stats, and sleep schedules to Firebase.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            GradientButton(
                                text = if (isSigningIn) "Signing in..." else strings.signInWithGoogle,
                                enabled = !isSigningIn,
                                tag = "settings_google_signin_btn",
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    if (activity == null) return@GradientButton
                                    isSigningIn = true
                                    authError = null
                                    GoogleAuthHelper.launchInteractiveSignIn(
                                        activity = activity,
                                        scope = scope,
                                        onSuccess = { user ->
                                            isSigningIn = false
                                            currentUser = user
                                        },
                                        onCancelled = {
                                            isSigningIn = false
                                        },
                                        onError = { msg ->
                                            isSigningIn = false
                                            authError = msg
                                        }
                                    )
                                }
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = currentUser?.displayName ?: "Google Account",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = currentUser?.email ?: currentUser?.uid.orEmpty(),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        GoogleAuthHelper.signOut(context, scope) {
                                            currentUser = null
                                        }
                                    },
                                    modifier = Modifier.testTag("settings_signout_btn")
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(4.dp))
                                    Text("Sign Out")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                GradientButton(
                                    text = strings.backupNow,
                                    icon = Icons.Rounded.CloudUpload,
                                    enabled = !isCloudBusy,
                                    tag = "settings_backup_btn",
                                    modifier = Modifier.weight(1f),
                                    onClick = onBackupToCloud
                                )
                                OutlinedButton(
                                    onClick = onRestoreFromCloud,
                                    enabled = !isCloudBusy,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(54.dp)
                                        .testTag("settings_restore_btn")
                                ) {
                                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.size(6.dp))
                                    Text(strings.restoreBackup)
                                }
                            }
                            if (isCloudBusy) {
                                CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            }
                        }

                        if (authError != null) {
                            Text(authError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        }
                        if (cloudMessage != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = cloudMessage,
                                    color = ext.accentSecondary,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onClearCloudMessage) { Text("OK") }
                            }
                        }
                    }
                }
            }

            // Appearance & Language
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = ext.accentSecondary)
                            Text("Appearance", style = MaterialTheme.typography.titleLarge)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = { onSetThemeMode(mode) },
                                    label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Language, contentDescription = null, tint = ext.accentSecondary)
                            Text("Language", style = MaterialTheme.typography.titleLarge)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AppLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = settings.language == lang,
                                    onClick = { onSetLanguage(lang) },
                                    label = { Text(lang.displayName) }
                                )
                            }
                        }
                    }
                }
            }

            // Default Alarm Behavior
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, tint = ext.accentSecondary)
                            Text("Alarm Defaults", style = MaterialTheme.typography.titleLarge)
                        }
                        Column {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Default Volume", style = MaterialTheme.typography.bodyLarge)
                                Text("${settings.defaultVolume}%", style = MaterialTheme.typography.labelMedium)
                            }
                            Slider(
                                value = settings.defaultVolume.toFloat(),
                                onValueChange = { onSetDefaultVolume(it.toInt()) },
                                valueRange = 20f..100f
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Default Vibration", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = settings.defaultVibrate,
                                onCheckedChange = onSetDefaultVibrate
                            )
                        }
                        Text("Default Mission Difficulty", style = MaterialTheme.typography.bodyLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MissionDifficulty.entries.forEach { diff ->
                                FilterChip(
                                    selected = settings.defaultMissionDifficulty == diff,
                                    onClick = { onSetDefaultDifficulty(diff) },
                                    label = { Text(diff.label) }
                                )
                            }
                        }
                    }
                }
            }

            // System Permissions & Battery Optimization
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("System Permissions & Reliability", style = MaterialTheme.typography.titleLarge)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Notifications (Android 13+)", style = MaterialTheme.typography.bodyMedium)
                            if (permStatus.notificationsGranted) {
                                PillChip("Granted", containerColor = ext.success.copy(alpha = 0.2f), contentColor = ext.success)
                            } else {
                                TextButton(onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                }) { Text("Grant") }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Full-Screen Alarm (Android 14+)", style = MaterialTheme.typography.bodyMedium)
                            if (permStatus.fullScreenIntentAllowed) {
                                PillChip("Granted", containerColor = ext.success.copy(alpha = 0.2f), contentColor = ext.success)
                            } else {
                                TextButton(onClick = { PermissionHelper.openFullScreenIntentSettings(context) }) { Text("Enable") }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Exact Alarms", style = MaterialTheme.typography.bodyMedium)
                            if (permStatus.exactAlarmsAllowed) {
                                PillChip("Allowed", containerColor = ext.success.copy(alpha = 0.2f), contentColor = ext.success)
                            } else {
                                TextButton(onClick = { PermissionHelper.openExactAlarmSettings(context) }) { Text("Enable") }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Battery Optimization Unrestricted", style = MaterialTheme.typography.bodyMedium)
                            if (permStatus.batteryOptimizationIgnored) {
                                PillChip("Optimal", containerColor = ext.success.copy(alpha = 0.2f), contentColor = ext.success)
                            } else {
                                TextButton(onClick = { PermissionHelper.openBatteryOptimizationSettings(context) }) { Text("Configure") }
                            }
                        }
                    }
                }
            }

            // Privacy Settings
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.Security, contentDescription = null, tint = ext.accentSecondary)
                            Text("Privacy & Data", style = MaterialTheme.typography.titleLarge)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Local Sleep Analytics", style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = settings.analyticsConsent, onCheckedChange = onSetAnalyticsConsent)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Auto Cloud Sync when Signed In", style = MaterialTheme.typography.bodyLarge)
                            Switch(checked = settings.cloudAutoSync, onCheckedChange = onSetCloudAutoSync)
                        }
                        Text(
                            text = "Camera frames for Barcode, Photo, Push-up, Running, Sapata, and Squat missions are processed 100% on-device via ML Kit and never uploaded.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
