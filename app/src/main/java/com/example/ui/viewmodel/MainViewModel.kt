package com.example.ui.viewmodel

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.alarm.AlarmReceiver
import com.example.alarm.AlarmService
import com.example.billing.BillingManager
import com.example.billing.BillingUiState
import com.example.data.local.AlarmEntity
import com.example.data.local.AlarmHistoryEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.UserSettings
import com.example.data.repository.AlarmRepository
import com.example.model.AppLanguage
import com.example.model.MissionConfig
import com.example.model.MissionDifficulty
import com.example.model.MissionType
import com.example.model.SleepSoundType
import com.example.sleep.SleepSoundPlaybackState
import com.example.sleep.SleepSoundService
import com.example.sleep.SleepSoundStateStore
import com.example.ui.theme.AccentTheme
import com.example.ui.theme.ThemeMode
import java.util.Calendar
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AlarmDraft(
    val id: Int = 0,
    val hour: Int = 7,
    val minute: Int = 0,
    val label: String = "Morning Focus",
    val enabled: Boolean = true,
    val repeatDaysMask: Int = 0, // Once by default so immediate alarms ring today
    val specificDateMillis: Long? = null,
    val ringtoneUri: String? = null,
    val ringtoneTitle: String = "Cosmic Pulse (Built-in)",
    val vibrate: Boolean = true,
    val snoozeMinutes: Int = 5,
    val maxSnoozeCount: Int = 3,
    val missionType: MissionType = MissionType.PUSHUP,
    val missionDifficulty: MissionDifficulty = MissionDifficulty.MEDIUM,
    val missionConfig: MissionConfig = MissionConfig(),
    val volumePercent: Int = 90,
    val gradualVolume: Boolean = true
) {
    fun toEntity(): AlarmEntity = AlarmEntity(
        id = id,
        hour = hour,
        minute = minute,
        label = label.ifBlank { "Wake Up" },
        enabled = enabled,
        repeatDaysMask = repeatDaysMask,
        specificDateMillis = specificDateMillis,
        ringtoneUri = ringtoneUri,
        ringtoneTitle = ringtoneTitle,
        vibrate = vibrate,
        snoozeMinutes = snoozeMinutes,
        maxSnoozeCount = maxSnoozeCount,
        missionType = missionType.name,
        missionDifficulty = missionDifficulty.name,
        missionConfigJson = missionConfig.toJson(),
        volumePercent = volumePercent,
        gradualVolume = gradualVolume
    )

    companion object {
        fun fromEntity(entity: AlarmEntity): AlarmDraft = AlarmDraft(
            id = entity.id,
            hour = entity.hour,
            minute = entity.minute,
            label = entity.label,
            enabled = entity.enabled,
            repeatDaysMask = entity.repeatDaysMask,
            specificDateMillis = entity.specificDateMillis,
            ringtoneUri = entity.ringtoneUri,
            ringtoneTitle = entity.ringtoneTitle,
            vibrate = entity.vibrate,
            snoozeMinutes = entity.snoozeMinutes,
            maxSnoozeCount = entity.maxSnoozeCount,
            missionType = entity.missionEnum(),
            missionDifficulty = entity.difficultyEnum(),
            missionConfig = entity.parsedConfig(),
            volumePercent = entity.volumePercent,
            gradualVolume = entity.gradualVolume
        )
    }
}

class MainViewModel(
    private val repository: AlarmRepository,
    private val settingsDataStore: SettingsDataStore,
    private val billingManager: BillingManager
) : ViewModel() {

    val alarms: StateFlow<List<AlarmEntity>> = repository.alarmsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val history: StateFlow<List<AlarmHistoryEntity>> = repository.historyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val settings: StateFlow<UserSettings> = settingsDataStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserSettings())

    val billingState: StateFlow<BillingUiState> = billingManager.state
    val sleepSoundState: StateFlow<SleepSoundPlaybackState> = SleepSoundStateStore.state

    private val _alarmDraft = MutableStateFlow(AlarmDraft())
    val alarmDraft: StateFlow<AlarmDraft> = _alarmDraft.asStateFlow()

    private val _cloudMessage = MutableStateFlow<String?>(null)
    val cloudMessage: StateFlow<String?> = _cloudMessage.asStateFlow()

    private val _isCloudBusy = MutableStateFlow(false)
    val isCloudBusy: StateFlow<Boolean> = _isCloudBusy.asStateFlow()

    init {
        billingManager.connectAndQuery()
    }

    fun startNewAlarmDraft() {
        viewModelScope.launch {
            val s = settingsDataStore.settingsFlow.first()
            val soon = Calendar.getInstance().apply {
                add(Calendar.MINUTE, 2)
            }
            _alarmDraft.value = AlarmDraft(
                hour = soon.get(Calendar.HOUR_OF_DAY),
                minute = soon.get(Calendar.MINUTE),
                repeatDaysMask = 0,
                vibrate = s.defaultVibrate,
                volumePercent = s.defaultVolume,
                missionDifficulty = s.defaultMissionDifficulty
            )
        }
    }

    fun loadAlarmDraft(alarmId: Int) {
        viewModelScope.launch {
            val entity = repository.getAlarm(alarmId)
            if (entity != null) {
                _alarmDraft.value = AlarmDraft.fromEntity(entity)
            }
        }
    }

    fun updateDraft(transform: (AlarmDraft) -> AlarmDraft) {
        _alarmDraft.value = transform(_alarmDraft.value)
    }

    fun saveDraft(onSaved: () -> Unit) {
        viewModelScope.launch {
            val draft = _alarmDraft.value
            repository.saveAlarm(draft.toEntity())
            onSaved()
        }
    }

    fun toggleAlarm(alarm: AlarmEntity, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleAlarm(alarm, enabled)
        }
    }

    fun deleteAlarm(alarm: AlarmEntity, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteAlarm(alarm)
            onDeleted()
        }
    }

    fun deleteDraftAlarm(onDeleted: () -> Unit) {
        val id = _alarmDraft.value.id
        if (id == 0) {
            onDeleted()
            return
        }
        viewModelScope.launch {
            val entity = repository.getAlarm(id)
            if (entity != null) {
                repository.deleteAlarm(entity)
            }
            onDeleted()
        }
    }

    fun triggerMissionPreview(context: Context, alarm: AlarmEntity) {
        val intent = Intent(context, AlarmService::class.java).apply {
            action = AlarmService.ACTION_PREVIEW_ALARM
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarm.id)
            putExtra(AlarmReceiver.EXTRA_SNOOZE_COUNT, 0)
            putExtra(AlarmReceiver.EXTRA_SCHEDULED_MILLIS, System.currentTimeMillis())
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun completeOnboarding() {
        viewModelScope.launch {
            settingsDataStore.setOnboardingCompleted(true)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsDataStore.setThemeMode(mode) }
    }

    fun setAccentTheme(theme: AccentTheme) {
        viewModelScope.launch { settingsDataStore.setAccentTheme(theme) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { settingsDataStore.setLanguage(language) }
    }

    fun setDefaultVolume(volume: Int) {
        viewModelScope.launch { settingsDataStore.setDefaultVolume(volume) }
    }

    fun setDefaultVibrate(vibrate: Boolean) {
        viewModelScope.launch { settingsDataStore.setDefaultVibrate(vibrate) }
    }

    fun setDefaultDifficulty(difficulty: MissionDifficulty) {
        viewModelScope.launch { settingsDataStore.setDefaultMissionDifficulty(difficulty) }
    }

    fun updateSleepSchedule(bedH: Int, bedM: Int, wakeH: Int, wakeM: Int) {
        val bedTotal = bedH * 60 + bedM
        val wakeTotal = wakeH * 60 + wakeM
        val target = if (wakeTotal >= bedTotal) wakeTotal - bedTotal else (1440 - bedTotal) + wakeTotal
        viewModelScope.launch {
            settingsDataStore.setSleepSchedule(bedH, bedM, wakeH, wakeM, target.coerceIn(60, 960))
        }
    }

    fun playSleepSound(context: Context, sound: SleepSoundType, durationMinutes: Int) {
        val intent = Intent(context, SleepSoundService::class.java).apply {
            action = SleepSoundService.ACTION_PLAY
            putExtra(SleepSoundService.EXTRA_SOUND_TYPE, sound.name)
            putExtra(SleepSoundService.EXTRA_DURATION_MINUTES, durationMinutes)
        }
        ContextCompat.startForegroundService(context, intent)
    }

    fun stopSleepSound(context: Context) {
        val intent = Intent(context, SleepSoundService::class.java).apply {
            action = SleepSoundService.ACTION_STOP
        }
        context.startService(intent)
    }

    fun setProDevMode(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setProDevMode(enabled) }
    }

    fun launchBilling(activity: Activity, productId: String) {
        billingManager.launchSubscriptionFlow(activity, productId)
    }

    fun restorePurchases() {
        billingManager.restorePurchases()
    }

    fun setAnalyticsConsent(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setAnalyticsConsent(enabled) }
    }

    fun setCloudAutoSync(enabled: Boolean) {
        viewModelScope.launch { settingsDataStore.setCloudAutoSync(enabled) }
    }

    fun clearAlarmHistory() {
        viewModelScope.launch { repository.clearHistory() }
    }

    fun backupToCloud() {
        viewModelScope.launch {
            _isCloudBusy.value = true
            val result = repository.backupToCloud()
            _isCloudBusy.value = false
            _cloudMessage.value = result.fold(
                onSuccess = { count -> "Backed up $count alarms & sleep stats to Firebase." },
                onFailure = { err -> "Backup failed: ${err.localizedMessage ?: "Check sign-in"}" }
            )
        }
    }

    fun restoreFromCloud() {
        viewModelScope.launch {
            _isCloudBusy.value = true
            val result = repository.restoreFromCloud()
            _isCloudBusy.value = false
            _cloudMessage.value = result.fold(
                onSuccess = { count -> "Restored $count alarms & preferences from cloud." },
                onFailure = { err -> "Restore failed: ${err.localizedMessage ?: "Check sign-in"}" }
            )
        }
    }

    fun clearCloudMessage() {
        _cloudMessage.value = null
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return MainViewModel(
                        repository = container.alarmRepository,
                        settingsDataStore = container.settingsDataStore,
                        billingManager = container.billingManager
                    ) as T
                }
            }
    }
}
