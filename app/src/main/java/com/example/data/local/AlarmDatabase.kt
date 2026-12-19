package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import com.example.model.MissionConfig
import com.example.model.MissionDifficulty
import com.example.model.MissionType
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "alarms")
data class AlarmEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val hour: Int,
    val minute: Int,
    val label: String = "Wake Up",
    val enabled: Boolean = true,
    val repeatDaysMask: Int = 0,
    val specificDateMillis: Long? = null,
    val ringtoneUri: String? = null,
    val ringtoneTitle: String = "Cosmic Pulse (Built-in)",
    val vibrate: Boolean = true,
    val snoozeMinutes: Int = 5,
    val maxSnoozeCount: Int = 3,
    val missionType: String = MissionType.NONE.name,
    val missionDifficulty: String = MissionDifficulty.MEDIUM.name,
    val missionConfigJson: String = MissionConfig().toJson(),
    val volumePercent: Int = 90,
    val gradualVolume: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    fun missionEnum(): MissionType = MissionType.safeValueOf(missionType)
    fun difficultyEnum(): MissionDifficulty = MissionDifficulty.safeValueOf(missionDifficulty)
    fun parsedConfig(): MissionConfig = MissionConfig.fromJson(missionConfigJson)
}

@Entity(tableName = "alarm_history")
data class AlarmHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val alarmId: Int,
    val alarmLabel: String,
    val scheduledTimeMillis: Long,
    val dismissedTimeMillis: Long,
    val missionType: String,
    val snoozeCount: Int,
    val sleepDurationMinutes: Int
)

@Dao
interface AlarmDao {
    @Query("SELECT * FROM alarms ORDER BY hour ASC, minute ASC")
    fun observeAllAlarms(): Flow<List<AlarmEntity>>

    @Query("SELECT * FROM alarms WHERE enabled = 1")
    suspend fun getEnabledAlarms(): List<AlarmEntity>

    @Query("SELECT * FROM alarms")
    suspend fun getAllAlarmsOnce(): List<AlarmEntity>

    @Query("SELECT * FROM alarms WHERE id = :id LIMIT 1")
    suspend fun getAlarmById(id: Int): AlarmEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlarm(alarm: AlarmEntity): Long

    @Update
    suspend fun updateAlarm(alarm: AlarmEntity)

    @Delete
    suspend fun deleteAlarm(alarm: AlarmEntity)

    @Query("DELETE FROM alarms WHERE id = :id")
    suspend fun deleteAlarmById(id: Int)

    @Query("UPDATE alarms SET enabled = :enabled, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun setAlarmEnabled(id: Int, enabled: Boolean, updatedAt: Long = System.currentTimeMillis())
}

@Dao
interface AlarmHistoryDao {
    @Query("SELECT * FROM alarm_history ORDER BY dismissedTimeMillis DESC LIMIT 60")
    fun observeHistory(): Flow<List<AlarmHistoryEntity>>

    @Query("SELECT * FROM alarm_history ORDER BY dismissedTimeMillis DESC LIMIT 60")
    suspend fun getHistoryOnce(): List<AlarmHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(entry: AlarmHistoryEntity): Long

    @Query("DELETE FROM alarm_history")
    suspend fun clearHistory()
}

@Database(
    entities = [AlarmEntity::class, AlarmHistoryEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AlarmDatabase : RoomDatabase() {
    abstract fun alarmDao(): AlarmDao
    abstract fun historyDao(): AlarmHistoryDao

    companion object {
        @Volatile
        private var INSTANCE: AlarmDatabase? = null

        fun getInstance(context: Context): AlarmDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AlarmDatabase::class.java,
                    "kishan_alarm_pro.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
