package com.example

import com.example.alarm.AlarmScheduler
import com.example.data.local.AlarmEntity
import com.example.missions.MathMissionGenerator
import com.example.missions.PushupRepetitionCounter
import com.example.missions.RunningPoseCounter
import com.example.missions.SapataRepetitionCounter
import com.example.missions.SquatRepetitionCounter
import com.example.missions.TypingMissionGenerator
import com.example.model.MissionConfig
import com.example.model.MissionDifficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import kotlin.random.Random

class ExampleUnitTest {

    @Test
    fun `alarm scheduler computes same day and next day trigger correctly`() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 23, 8, 0, 0) // Monday 08:00
            set(Calendar.MILLISECOND, 0)
        }

        val laterToday = AlarmEntity(id = 1, hour = 9, minute = 30, repeatDaysMask = 0)
        val triggerToday = AlarmScheduler.computeNextTriggerMillis(laterToday, now.timeInMillis)
        assertNotNull(triggerToday)
        val calToday = Calendar.getInstance().apply { timeInMillis = triggerToday!! }
        assertEquals(23, calToday.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, calToday.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, calToday.get(Calendar.MINUTE))

        val earlierToday = AlarmEntity(id = 2, hour = 6, minute = 45, repeatDaysMask = 0)
        val triggerTomorrow = AlarmScheduler.computeNextTriggerMillis(earlierToday, now.timeInMillis)
        assertNotNull(triggerTomorrow)
        val calTomorrow = Calendar.getInstance().apply { timeInMillis = triggerTomorrow!! }
        assertEquals(24, calTomorrow.get(Calendar.DAY_OF_MONTH))
        assertEquals(6, calTomorrow.get(Calendar.HOUR_OF_DAY))
        assertEquals(45, calTomorrow.get(Calendar.MINUTE))
    }

    @Test
    fun `alarm scheduler respects weekday bitmask`() {
        val mondayMorning = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 23, 9, 0, 0) // Monday 09:00
            set(Calendar.MILLISECOND, 0)
        }
        // Bit 2 = Wednesday (0=Mon, 1=Tue, 2=Wed)
        val wedOnly = AlarmEntity(id = 3, hour = 7, minute = 0, repeatDaysMask = 1 shl 2)
        val trigger = AlarmScheduler.computeNextTriggerMillis(wedOnly, mondayMorning.timeInMillis)
        assertNotNull(trigger)
        val cal = Calendar.getInstance().apply { timeInMillis = trigger!! }
        assertEquals(Calendar.WEDNESDAY, cal.get(Calendar.DAY_OF_WEEK))
        assertEquals(25, cal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun `alarm scheduler handles UTC specificDateMillis without shifting day in negative timezone`() {
        val originalTz = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("America/Los_Angeles"))
            val utcDate = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC")).apply {
                set(2026, Calendar.DECEMBER, 25, 0, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            val now = Calendar.getInstance().apply {
                set(2026, Calendar.DECEMBER, 20, 8, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            val alarm = AlarmEntity(
                id = 99,
                hour = 6,
                minute = 30,
                repeatDaysMask = 0,
                specificDateMillis = utcDate
            )
            val trigger = AlarmScheduler.computeNextTriggerMillis(alarm, now)
            assertNotNull(trigger)
            val cal = Calendar.getInstance().apply { timeInMillis = trigger!! }
            assertEquals(2026, cal.get(Calendar.YEAR))
            assertEquals(Calendar.DECEMBER, cal.get(Calendar.MONTH))
            assertEquals(25, cal.get(Calendar.DAY_OF_MONTH))
            assertEquals(6, cal.get(Calendar.HOUR_OF_DAY))
            assertEquals(30, cal.get(Calendar.MINUTE))
        } finally {
            java.util.TimeZone.setDefault(originalTz)
        }
    }

    @Test
    fun `formatRepeatSummary produces human readable labels`() {
        assertEquals("Once", AlarmScheduler.formatRepeatSummary(0))
        assertEquals("Weekdays", AlarmScheduler.formatRepeatSummary(31))
        assertEquals("Weekends", AlarmScheduler.formatRepeatSummary(96))
        assertEquals("Every day", AlarmScheduler.formatRepeatSummary(127))
        assertEquals("Mon, Wed", AlarmScheduler.formatRepeatSummary((1 shl 0) or (1 shl 2)))
    }

    @Test
    fun `math mission generator builds valid problems for all difficulties`() {
        val rng = Random(42)
        MissionDifficulty.entries.forEach { diff ->
            repeat(15) {
                val problem = MathMissionGenerator.generate(diff, rng)
                assertTrue(problem.prompt.endsWith("= ?"))
                assertTrue(problem.prompt.isNotBlank())
            }
        }
    }

    @Test
    fun `typing mission generator returns requested count`() {
        val phrases = TypingMissionGenerator.pickPhrases(MissionDifficulty.MEDIUM, 2)
        assertEquals(2, phrases.size)
        assertTrue(phrases.all { it.isNotBlank() })
    }

    @Test
    fun `mission config roundtrips json cleanly including workout targets`() {
        val original = MissionConfig(
            barcodeValue = "8901234567890",
            barcodeFormat = "EAN-13",
            mathQuestionCount = 5,
            walkingStepsTarget = 45,
            exerciseSquatTarget = 12,
            pushupTarget = 15,
            sapataTarget = 8,
            runningStrideTarget = 40,
            photoLabels = listOf("sink", "bathroom")
        )
        val decoded = MissionConfig.fromJson(original.toJson())
        assertEquals(original, decoded)
    }

    @Test
    fun `pushup counter counts full up-down-up reps and ignores missing pose`() {
        val counter = PushupRepetitionCounter()
        assertFalse(counter.processElbowAngle(null).bodyVisible)

        assertEquals(0, counter.processElbowAngle(170.0).completedReps)
        assertEquals(0, counter.processElbowAngle(92.0).completedReps) // down
        assertEquals(1, counter.processElbowAngle(160.0).completedReps) // back up => 1 rep
        assertEquals(1, counter.processElbowAngle(120.0).completedReps) // half-rep shouldn't count
        assertEquals(1, counter.processElbowAngle(165.0).completedReps)
        assertEquals(1, counter.processElbowAngle(98.0).completedReps) // down
        assertEquals(2, counter.processElbowAngle(152.0).completedReps) // 2 reps
    }

    @Test
    fun `sapata counter tracks standing to sprawl to standing cycle`() {
        val counter = SapataRepetitionCounter()
        // Standing baseline
        val s1 = counter.processMetrics(140f, 170.0, 170.0, wristsBelowShoulders = true, visible = true)
        assertEquals(0, s1.completedReps)
        // Sprawl down (torso compressed horizontally)
        val s2 = counter.processMetrics(25f, 150.0, 95.0, wristsBelowShoulders = true, visible = true)
        assertEquals(0, s2.completedReps)
        assertEquals("SPRAWL_DOWN", s2.phaseLabel)
        // Stand back up
        val s3 = counter.processMetrics(138f, 168.0, 170.0, wristsBelowShoulders = true, visible = true)
        assertEquals(1, s3.completedReps)
    }

    @Test
    fun `running pose counter counts alternating high-knee strides`() {
        val counter = RunningPoseCounter()
        // Standing still shouldn't count
        assertEquals(0, counter.processStrides(175.0, 175.0, 300f, 300f, 120f, 1000L, true).completedReps)
        // Left knee drive
        assertEquals(1, counter.processStrides(105.0, 170.0, 220f, 300f, 120f, 1250L, true).completedReps)
        // Same leg repeated shouldn't double count
        assertEquals(1, counter.processStrides(102.0, 170.0, 215f, 300f, 120f, 1500L, true).completedReps)
        // Right knee drive
        assertEquals(2, counter.processStrides(170.0, 104.0, 300f, 220f, 120f, 1750L, true).completedReps)
    }

    @Test
    fun `running pose counter also counts upper body running bounce and arm swing`() {
        val counter = RunningPoseCounter()
        assertEquals(0, counter.processUpperBodyRun(300f, 0f, 150f, 1000L).completedReps)
        assertEquals(0, counter.processUpperBodyRun(300f, 0f, 150f, 1200L).completedReps)
        assertEquals(1, counter.processUpperBodyRun(284f, -30f, 150f, 1450L).completedReps)
        assertEquals(2, counter.processUpperBodyRun(302f, 32f, 150f, 1700L).completedReps)
    }

    @Test
    fun `format12HourTime and formatNextRingPreview format AM and PM accurately`() {
        assertEquals("12:05" to "AM", AlarmScheduler.format12HourTime(0, 5))
        assertEquals("07:15" to "AM", AlarmScheduler.format12HourTime(7, 15))
        assertEquals("12:30" to "PM", AlarmScheduler.format12HourTime(12, 30))
        assertEquals("07:15" to "PM", AlarmScheduler.format12HourTime(19, 15))

        val now = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 28, 7, 15, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val soonAlarm = AlarmEntity(id = 10, hour = 7, minute = 17, repeatDaysMask = 0)
        val preview = AlarmScheduler.formatNextRingPreview(soonAlarm, now.timeInMillis)
        assertTrue(preview.contains("2m"))
        assertTrue(preview.contains("07:17 AM"))
    }

    @Test
    fun `squat counter counts full squat cycle`() {
        val counter = SquatRepetitionCounter()
        assertEquals(0, counter.processKneeAngle(170.0).completedSquats)
        assertEquals(0, counter.processKneeAngle(95.0).completedSquats)
        assertEquals(1, counter.processKneeAngle(165.0).completedSquats)
    }
}
