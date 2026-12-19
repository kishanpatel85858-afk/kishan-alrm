package com.example

import android.app.AlarmManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.AlarmScheduler
import com.example.data.local.AlarmDatabase
import com.example.data.local.AlarmEntity
import com.example.data.local.AlarmHistoryEntity
import com.example.i18n.LocalAppStrings
import com.example.i18n.stringsFor
import com.example.missions.PhotoMatcher
import com.example.model.AppLanguage
import com.example.model.MissionType
import com.example.ui.screens.AlarmEditorScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.theme.KishanAlarmTheme
import com.example.ui.viewmodel.AlarmDraft
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.performScrollTo

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `app metadata strings and firestore database id are configured`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("Kishan Alarm Pro", context.getString(R.string.app_name))
        assertTrue(context.getString(R.string.firestore_database_id).isNotBlank())
    }

    @Test
    fun `photo matcher passes matching pattern and rejects mismatched pattern`() {
        val refBitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        val diffBitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888)
        for (y in 0 until 32) {
            for (x in 0 until 32) {
                // Dark-to-bright left-to-right warm gradient
                val lum = (x * 8).coerceIn(0, 255)
                refBitmap.setPixel(x, y, Color.rgb(lum, (lum * 3) / 4, 15))
                // Bright-to-dark reversed cool gradient
                val rev = 255 - lum
                diffBitmap.setPixel(x, y, Color.rgb(10, rev / 3, rev))
            }
        }
        val sameBitmap = refBitmap.copy(Bitmap.Config.ARGB_8888, false)

        val sig = PhotoMatcher.computeSignature(refBitmap)
        val matchResult = PhotoMatcher.compareSignatures(
            referenceSig = sig,
            candidateBitmap = sameBitmap,
            referenceLabels = listOf("desk", "lamp"),
            candidateLabels = listOf("desk", "lamp")
        )
        assertTrue(matchResult.passed)
        assertTrue(matchResult.similarityPercent >= 90)

        val mismatchResult = PhotoMatcher.compareSignatures(
            referenceSig = sig,
            candidateBitmap = diffBitmap,
            referenceLabels = listOf("desk", "lamp"),
            candidateLabels = listOf("sky", "cloud")
        )
        assertFalse(mismatchResult.passed)

        refBitmap.recycle()
        sameBitmap.recycle()
        diffBitmap.recycle()
    }

    @Test
    fun `room database persists alarms and history and scheduler registers alarm`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AlarmDatabase::class.java)
            .allowMainThreadQueries()
            .build()

        val alarm = AlarmEntity(
            hour = 6,
            minute = 30,
            label = "Gym Squat Mission",
            enabled = true,
            repeatDaysMask = 31,
            missionType = MissionType.EXERCISE.name
        )
        val insertedId = db.alarmDao().insertAlarm(alarm).toInt()
        val stored = db.alarmDao().getAlarmById(insertedId)
        assertNotNull(stored)
        assertEquals("Gym Squat Mission", stored!!.label)

        db.historyDao().insertHistory(
            AlarmHistoryEntity(
                alarmId = insertedId,
                alarmLabel = stored.label,
                scheduledTimeMillis = 1_700_000_000_000L,
                dismissedTimeMillis = 1_700_000_060_000L,
                missionType = MissionType.EXERCISE.name,
                snoozeCount = 0,
                sleepDurationMinutes = 450
            )
        )
        assertEquals(1, db.historyDao().getHistoryOnce().size)

        val scheduler = AlarmScheduler(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarmManager = Shadows.shadowOf(alarmManager)
        scheduler.scheduleAlarm(stored)
        assertNotNull(shadowAlarmManager.nextScheduledAlarm)

        scheduler.cancelAlarm(stored.id)
        assertNull(shadowAlarmManager.nextScheduledAlarm)
        db.close()
    }

    @Test
    fun `home dashboard shows empty state and triggers add alarm action`() {
        var addClicked = false
        composeRule.setContent {
            KishanAlarmTheme {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalAppStrings provides stringsFor(AppLanguage.EN)
                ) {
                    HomeDashboardScreen(
                        alarms = emptyList(),
                        onAddAlarm = { addClicked = true },
                        onEditAlarm = {},
                        onToggleAlarm = { _, _ -> },
                        onDeleteAlarm = {},
                        onTestAlarm = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_alarm_list").performScrollToNode(hasText("No Alarms Yet"))
        composeRule.waitForIdle()
        composeRule.onNodeWithText("No Alarms Yet").assertIsDisplayed()
        composeRule.onNodeWithTag("add_alarm_fab").performClick()
        composeRule.waitForIdle()
        assertTrue(addClicked)
    }

    @Test
    fun `alarm editor updates label and triggers save`() {
        val draftState = mutableStateOf(
            AlarmDraft(hour = 7, minute = 15, label = "Initial", missionType = MissionType.PUSHUP)
        )
        var saved = false
        composeRule.setContent {
            KishanAlarmTheme {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalAppStrings provides stringsFor(AppLanguage.EN)
                ) {
                    AlarmEditorScreen(
                        isEditMode = false,
                        draft = draftState.value,
                        onUpdateDraft = { transform -> draftState.value = transform(draftState.value) },
                        onOpenMissionSelection = {},
                        onOpenMissionConfig = {},
                        onSave = { saved = true },
                        onDelete = {},
                        onBack = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("pm_toggle_btn").performClick()
        composeRule.waitForIdle()
        assertEquals(19, draftState.value.hour)

        composeRule.onNodeWithTag("alarm_editor_list").performScrollToNode(hasTestTag("quick_mission_RUNNING"))
        composeRule.onNodeWithTag("quick_mission_RUNNING").performClick()
        composeRule.waitForIdle()
        assertEquals(MissionType.RUNNING, draftState.value.missionType)

        composeRule.onNodeWithTag("alarm_editor_list").performScrollToNode(hasTestTag("alarm_label_input"))
        composeRule.onNodeWithTag("alarm_label_input").performScrollTo()
        composeRule.onNodeWithTag("alarm_label_input").performClick()
        composeRule.onNodeWithTag("alarm_label_input").performTextReplacement("Morning Coding")
        composeRule.onNodeWithTag("alarm_editor_list").performScrollToNode(hasTestTag("save_alarm_btn"))
        composeRule.onNodeWithTag("save_alarm_btn").performClick()
        composeRule.waitForIdle()
        assertEquals("Morning Coding", draftState.value.label)
        assertTrue(saved)
    }
}
