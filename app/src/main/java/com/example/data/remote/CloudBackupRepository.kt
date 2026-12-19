package com.example.data.remote

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.example.data.local.AlarmEntity
import com.example.data.local.AlarmHistoryEntity
import com.example.data.local.UserSettings
import com.example.model.AppLanguage
import com.example.model.MissionDifficulty
import com.example.model.MissionType
import com.example.ui.theme.ThemeMode
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = FirebaseAuth.getInstance().currentUser
    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class AlarmBackupDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val localId: Long = 0L,
    val hour: Long = 7L,
    val minute: Long = 0L,
    val label: String = "Wake Up",
    val enabled: Boolean = true,
    val repeatDaysMask: Long = 0L,
    val specificDateMillis: Long? = null,
    val ringtoneUri: String? = null,
    val ringtoneTitle: String = "Cosmic Pulse (Built-in)",
    val vibrate: Boolean = true,
    val snoozeMinutes: Long = 5L,
    val maxSnoozeCount: Long = 3L,
    val missionType: String = MissionType.NONE.name,
    val missionDifficulty: String = MissionDifficulty.MEDIUM.name,
    val missionConfigJson: String = "{}",
    val volumePercent: Long = 90L,
    val gradualVolume: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AlarmHistoryBackupDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val alarmLabel: String = "",
    val scheduledTimeMillis: Long = 0L,
    val dismissedTimeMillis: Long = 0L,
    val missionType: String = MissionType.NONE.name,
    val snoozeCount: Long = 0L,
    val sleepDurationMinutes: Long = 420L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserPreferencesBackupDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val bedtimeHour: Long = 22L,
    val bedtimeMinute: Long = 30L,
    val wakeHour: Long = 6L,
    val wakeMinute: Long = 30L,
    val targetSleepMinutes: Long = 480L,
    val themeMode: String = ThemeMode.DARK.name,
    val languageCode: String = AppLanguage.EN.code,
    val defaultVolume: Long = 90L,
    val defaultVibrate: Boolean = true,
    val defaultMissionDifficulty: String = MissionDifficulty.MEDIUM.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class CloudRestoreResult(
    val alarms: List<AlarmEntity>,
    val history: List<AlarmHistoryEntity>,
    val preferences: UserPreferencesBackupDto?
)

class CloudBackupRepository(
    private val dbProvider: () -> FirebaseFirestore,
    private val authProvider: () -> FirebaseAuth = { Firebase.auth }
) {
    private val db: FirebaseFirestore by lazy { dbProvider() }
    private val auth: FirebaseAuth by lazy { authProvider() }

    constructor(context: Context) : this(
        dbProvider = {
            val appCtx = context.applicationContext
            if (FirebaseApp.getApps(appCtx).isEmpty()) {
                FirebaseApp.initializeApp(appCtx)
            }
            FirebaseFirestore.getInstance(
                appCtx.getString(R.string.firestore_database_id)
            )
        }
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing cloud backup.")
    }

    suspend fun backupAll(
        alarms: List<AlarmEntity>,
        history: List<AlarmHistoryEntity>,
        settings: UserSettings
    ): Result<Int> {
        var currentPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/alarms"
        return try {
            val uid = requireUserId()
            var backedUpCount = 0

            val alarmsCol = db.collection("users").document(uid).collection("alarms")
            for (alarm in alarms) {
                val docId = "alarm_${alarm.id}"
                val docRef = alarmsCol.document(docId)
                currentPath = docRef.path
                val existingSnap = docRef.get().await()
                val baseMap = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "localId" to alarm.id.toLong(),
                    "hour" to alarm.hour.coerceIn(0, 23).toLong(),
                    "minute" to alarm.minute.coerceIn(0, 59).toLong(),
                    "label" to alarm.label.take(100),
                    "enabled" to alarm.enabled,
                    "repeatDaysMask" to alarm.repeatDaysMask.coerceIn(0, 127).toLong(),
                    "specificDateMillis" to alarm.specificDateMillis,
                    "ringtoneUri" to alarm.ringtoneUri?.take(500),
                    "ringtoneTitle" to alarm.ringtoneTitle.take(100),
                    "vibrate" to alarm.vibrate,
                    "snoozeMinutes" to alarm.snoozeMinutes.coerceIn(1, 60).toLong(),
                    "maxSnoozeCount" to alarm.maxSnoozeCount.coerceIn(0, 10).toLong(),
                    "missionType" to MissionType.safeValueOf(alarm.missionType).name,
                    "missionDifficulty" to MissionDifficulty.safeValueOf(alarm.missionDifficulty).name,
                    "missionConfigJson" to alarm.missionConfigJson.take(4000),
                    "volumePercent" to alarm.volumePercent.coerceIn(0, 100).toLong(),
                    "gradualVolume" to alarm.gradualVolume,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }

                if (existingSnap.exists()) {
                    val updateMap = baseMap.toMutableMap().apply { remove("userId") }
                    docRef.update(updateMap).await()
                } else {
                    val createMap = baseMap.toMutableMap().apply {
                        put("createdAt", FieldValue.serverTimestamp())
                    }
                    docRef.set(createMap).await()
                }
                backedUpCount++
            }

            val historyCol = db.collection("users").document(uid).collection("history")
            for (entry in history.take(30)) {
                val docId = "hist_${entry.id}_${entry.dismissedTimeMillis}"
                val docRef = historyCol.document(docId)
                currentPath = docRef.path
                val snap = docRef.get().await()
                if (!snap.exists()) {
                    val payload = mapOf(
                        "userId" to uid,
                        "alarmLabel" to entry.alarmLabel.take(100),
                        "scheduledTimeMillis" to entry.scheduledTimeMillis.coerceAtLeast(0L),
                        "dismissedTimeMillis" to entry.dismissedTimeMillis.coerceAtLeast(0L),
                        "missionType" to MissionType.safeValueOf(entry.missionType).name,
                        "snoozeCount" to entry.snoozeCount.coerceIn(0, 100).toLong(),
                        "sleepDurationMinutes" to entry.sleepDurationMinutes.coerceIn(0, 1440).toLong(),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                    docRef.set(payload).await()
                }
            }

            val prefRef = db.collection("users").document(uid).collection("preferences").document("main")
            currentPath = prefRef.path
            val prefSnap = prefRef.get().await()
            val prefMap = mutableMapOf<String, Any>(
                "userId" to uid,
                "bedtimeHour" to settings.bedtimeHour.coerceIn(0, 23).toLong(),
                "bedtimeMinute" to settings.bedtimeMinute.coerceIn(0, 59).toLong(),
                "wakeHour" to settings.wakeHour.coerceIn(0, 23).toLong(),
                "wakeMinute" to settings.wakeMinute.coerceIn(0, 59).toLong(),
                "targetSleepMinutes" to settings.targetSleepMinutes.coerceIn(60, 960).toLong(),
                "themeMode" to settings.themeMode.name,
                "languageCode" to settings.language.code,
                "defaultVolume" to settings.defaultVolume.coerceIn(0, 100).toLong(),
                "defaultVibrate" to settings.defaultVibrate,
                "defaultMissionDifficulty" to settings.defaultMissionDifficulty.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (prefSnap.exists()) {
                prefMap.remove("userId")
                prefRef.update(prefMap).await()
            } else {
                prefMap["createdAt"] = FieldValue.serverTimestamp()
                prefRef.set(prefMap).await()
            }

            Result.success(backedUpCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, currentPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAlarmBackup(localAlarmId: Int): Result<Unit> {
        val uid = auth.currentUser?.uid?.takeIf { it.isNotBlank() } ?: return Result.success(Unit)
        val path = "users/$uid/alarms/alarm_$localAlarmId"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun restoreAll(): Result<CloudRestoreResult> {
        var currentPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()

            val alarmsPath = "users/$uid/alarms"
            currentPath = alarmsPath
            val alarmsSnap = db.collection("users").document(uid).collection("alarms").get().await()
            val restoredAlarms = alarmsSnap.toObjects(
                AlarmBackupDto::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).map { dto ->
                AlarmEntity(
                    id = dto.localId.toInt().coerceAtLeast(0),
                    hour = dto.hour.toInt().coerceIn(0, 23),
                    minute = dto.minute.toInt().coerceIn(0, 59),
                    label = dto.label,
                    enabled = dto.enabled,
                    repeatDaysMask = dto.repeatDaysMask.toInt().coerceIn(0, 127),
                    specificDateMillis = dto.specificDateMillis,
                    ringtoneUri = dto.ringtoneUri,
                    ringtoneTitle = dto.ringtoneTitle,
                    vibrate = dto.vibrate,
                    snoozeMinutes = dto.snoozeMinutes.toInt().coerceIn(1, 60),
                    maxSnoozeCount = dto.maxSnoozeCount.toInt().coerceIn(0, 10),
                    missionType = MissionType.safeValueOf(dto.missionType).name,
                    missionDifficulty = MissionDifficulty.safeValueOf(dto.missionDifficulty).name,
                    missionConfigJson = dto.missionConfigJson,
                    volumePercent = dto.volumePercent.toInt().coerceIn(0, 100),
                    gradualVolume = dto.gradualVolume
                )
            }

            currentPath = "users/$uid/history"
            val historySnap = db.collection("users").document(uid).collection("history").get().await()
            val restoredHistory = historySnap.toObjects(
                AlarmHistoryBackupDto::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ).map { dto ->
                AlarmHistoryEntity(
                    alarmId = 0,
                    alarmLabel = dto.alarmLabel,
                    scheduledTimeMillis = dto.scheduledTimeMillis,
                    dismissedTimeMillis = dto.dismissedTimeMillis,
                    missionType = MissionType.safeValueOf(dto.missionType).name,
                    snoozeCount = dto.snoozeCount.toInt(),
                    sleepDurationMinutes = dto.sleepDurationMinutes.toInt()
                )
            }

            currentPath = "users/$uid/preferences/main"
            val prefSnap = db.collection("users").document(uid).collection("preferences")
                .document("main").get().await()
            val prefs = if (prefSnap.exists()) {
                prefSnap.toObject(
                    UserPreferencesBackupDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else {
                null
            }

            Result.success(CloudRestoreResult(restoredAlarms, restoredHistory, prefs))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, currentPath)
            Result.failure(e)
        }
    }
}
