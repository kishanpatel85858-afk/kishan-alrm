package com.example.missions

import com.example.model.MissionDifficulty
import kotlin.random.Random

data class MathProblem(
    val prompt: String,
    val answer: Int
)

object MathMissionGenerator {
    fun generate(difficulty: MissionDifficulty, random: Random = Random.Default): MathProblem {
        return when (difficulty) {
            MissionDifficulty.EASY -> {
                val a = random.nextInt(12, 65)
                val b = random.nextInt(11, 55)
                if (random.nextBoolean()) {
                    MathProblem("$a + $b = ?", a + b)
                } else {
                    val max = maxOf(a, b)
                    val min = minOf(a, b)
                    MathProblem("$max - $min = ?", max - min)
                }
            }
            MissionDifficulty.MEDIUM -> {
                val a = random.nextInt(6, 18)
                val b = random.nextInt(4, 15)
                val c = random.nextInt(10, 50)
                if (random.nextBoolean()) {
                    MathProblem("($a × $b) + $c = ?", a * b + c)
                } else {
                    MathProblem("($a × $b) - $c = ?", a * b - c)
                }
            }
            MissionDifficulty.HARD -> {
                val a = random.nextInt(12, 26)
                val b = random.nextInt(7, 16)
                val c = random.nextInt(4, 12)
                val d = random.nextInt(3, 9)
                MathProblem("($a × $b) + ($c × $d) = ?", (a * b) + (c * d))
            }
        }
    }
}

object TypingMissionGenerator {
    private val easyPhrases = listOf(
        "I am awake and focused",
        "Today starts with clear energy",
        "Rise early and move forward",
        "Discipline builds strong mornings",
        "No snooze only forward motion"
    )

    private val mediumPhrases = listOf(
        "Every morning is a fresh launchpad for deliberate action",
        "Small consistent habits compound into remarkable daily progress",
        "Stand up drink water and step toward your goals right now",
        "Focus beats motivation when the alarm rings before sunrise"
    )

    private val hardPhrases = listOf(
        "Execution starts the second your feet touch the floor: 100% commitment, zero excuses!",
        "Precision, clarity, and momentum transform early mornings into unstoppable creative sprints.",
        "Control your first twenty minutes after waking, and you command the rhythm of the entire day."
    )

    fun pickPhrases(difficulty: MissionDifficulty, count: Int): List<String> {
        val pool = when (difficulty) {
            MissionDifficulty.EASY -> easyPhrases
            MissionDifficulty.MEDIUM -> mediumPhrases
            MissionDifficulty.HARD -> hardPhrases
        }
        return pool.shuffled().take(count.coerceIn(1, pool.size))
    }
}
