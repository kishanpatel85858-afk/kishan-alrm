package com.example.data.repository

import com.example.alarm.AlarmScheduler
import com.example.data.local.AlarmDao
import com.example.data.local.AlarmEntity
import com.example.data.local.AlarmHistoryDao
import com.example.data.local.AlarmHistoryEntity
import com.example.data.local.SettingsDataStore
import com.example.data.remote.CloudBackupRepository
import com.example.model.AppLanguage
import com.example.model.MissionDifficulty
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first

class AlarmRepository(
    private val alarmDao: AlarmDao,
    private val historyDao: AlarmHistoryDao,
    private val scheduler: AlarmScheduler,
    private val settingsDataStore: SettingsDataStore,
    private val cloudBackupRepository: CloudBackupRepository
) {
    val alarmsFlow: Flow<List<AlarmEntity>> = alarmDao.observeAllAlarms()
    val historyFlow: Flow<List<AlarmHistoryEntity>> = historyDao.observeHistory()

    suspend fun getAlarm(id: Int): AlarmEntity? = alarmDao.getAlarmById(id)

    suspend fun saveAlarm(alarm: AlarmEntity): Int {
        val updated = alarm.copy(updatedAtMillis = System.currentTimeMillis())
        val savedId = if (updated.id == 0) {
            alarmDao.insertAlarm(updated).toInt()
        } else {
            alarmDao.updateAlarm(updated)
            updated.id
        }
        val persisted = alarmDao.getAlarmById(savedId) ?: updated.copy(id = savedId)
        if (persisted.enabled) {
            scheduler.scheduleAlarm(persisted)
        } else {
            scheduler.cancelAlarm(persisted.id)
        }
        return savedId
    }

    suspend fun toggleAlarm(alarm: AlarmEntity, enabled: Boolean) {
        alarmDao.setAlarmEnabled(alarm.id, enabled)
        val updated = alarm.copy(enabled = enabled)
        if (enabled) {
            scheduler.scheduleAlarm(updated)
        } else {
            scheduler.cancelAlarm(updated.id)
        }
    }

    suspend fun deleteAlarm(alarm: AlarmEntity) {
        scheduler.cancelAlarm(alarm.id)
        alarmDao.deleteAlarm(alarm)
        cloudBackupRepository.deleteAlarmBackup(alarm.id)
    }

    suspend fun rescheduleAllEnabled() {
        alarmDao.getEnabledAlarms().forEach { scheduler.scheduleAlarm(it) }
    }

    suspend fun clearHistory() {
        historyDao.clearHistory()
    }

    suspend fun backupToCloud(): Result<Int> {
        val alarms = alarmDao.getAllAlarmsOnce()
        val history = historyDao.getHistoryOnce()
        val settings = settingsDataStore.settingsFlow.first()
        return cloudBackupRepository.backupAll(alarms, history, settings)
    }

    suspend fun restoreFromCloud(): Result<Int> {
        val result = cloudBackupRepository.restoreAll()
        return result.map { restored ->
            restored.alarms.forEach { alarm ->
                val id = alarmDao.insertAlarm(alarm).toInt()
                val saved = alarm.copy(id = id)
                if (saved.enabled) scheduler.scheduleAlarm(saved)
            }
            restored.history.forEach { entry ->
                historyDao.insertHistory(entry)
            }
            restored.preferences?.let { prefs ->
                settingsDataStore.setSleepSchedule(
                    prefs.bedtimeHour.toInt(),
                    prefs.bedtimeMinute.toInt(),
                    prefs.wakeHour.toInt(),
                    prefs.wakeMinute.toInt(),
                    prefs.targetSleepMinutes.toInt()
                )
                ThemeMode.entries.firstOrNull { it.name == prefs.themeMode }?.let {
                    settingsDataStore.setThemeMode(it)
                }
                settingsDataStore.setLanguage(AppLanguage.fromCode(prefs.languageCode))
                settingsDataStore.setDefaultVolume(prefs.defaultVolume.toInt())
                settingsDataStore.setDefaultVibrate(prefs.defaultVibrate)
                settingsDataStore.setDefaultMissionDifficulty(
                    MissionDifficulty.safeValueOf(prefs.defaultMissionDifficulty)
                )
            }
            restored.alarms.size
        }
    }
}
