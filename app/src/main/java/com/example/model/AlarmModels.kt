package com.example.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

enum class MissionType(
    val title: String,
    val subtitle: String,
    val isProOnly: Boolean,
    val requiresCamera: Boolean,
    val requiresActivityRecognition: Boolean
) {
    PUSHUP("Push-ups (Camera)", "ML Kit pose detection verifies real push-ups", false, true, false),
    SAPATA("Sapata (Camera)", "Camera tracks full Hindu burpee / sapata reps", false, true, false),
    RUNNING("Running (Camera)", "ML Kit camera tracks real running strides to stop alarm", false, true, false),
    EXERCISE("Squat Trainer (Camera)", "Camera pose detection verifies real squats", false, true, false),
    BARCODE("Barcode Scan", "Scan a saved QR or product barcode to stop", false, true, false),
    MATH("Math Challenge", "Solve randomized arithmetic equations", false, false, false),
    TYPING("Typing Focus", "Type a focus phrase with 100% accuracy", false, false, false),
    WALKING("Step Counter", "Walk real steps tracked by motion sensors", false, false, true),
    SHAKE("Shake Boost", "Shake your phone vigorously until charged", false, false, false),
    MEMORY("Memory Matrix", "Match hidden cosmic pairs on the grid", true, false, false),
    PHOTO("Photo Match", "Capture a photo matching your saved spot", true, true, false),
    NONE("Classic Ring", "Standard alarm dismissal without a mission", false, false, false);

    companion object {
        fun safeValueOf(raw: String): MissionType =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class MissionDifficulty(val label: String) {
    EASY("Easy"),
    MEDIUM("Medium"),
    HARD("Hard");

    companion object {
        fun safeValueOf(raw: String): MissionDifficulty =
            entries.firstOrNull { it.name == raw } ?: MEDIUM
    }
}

@Serializable
data class MissionConfig(
    val barcodeValue: String = "",
    val barcodeFormat: String = "",
    val mathQuestionCount: Int = 3,
    val typingPhraseCount: Int = 2,
    val memoryPairsCount: Int = 6,
    val photoPath: String = "",
    val photoSignature: String = "",
    val photoLabels: List<String> = emptyList(),
    val walkingStepsTarget: Int = 20,
    val exerciseSquatTarget: Int = 8,
    val pushupTarget: Int = 10,
    val sapataTarget: Int = 5,
    val runningStrideTarget: Int = 20,
    val shakeCountTarget: Int = 20
) {
    fun toJson(): String = missionJson.encodeToString(this)

    companion object {
        private val missionJson = Json {
            ignoreUnknownKeys = true
            encodeDefaults = true
        }

        fun fromJson(json: String): MissionConfig = try {
            if (json.isBlank()) MissionConfig() else missionJson.decodeFromString(json)
        } catch (_: Exception) {
            MissionConfig()
        }
    }
}

enum class SleepSoundType(val title: String, val subtitle: String, val isProOnly: Boolean) {
    RAIN("Midnight Rain", "Soft rainfall cadence", false),
    OCEAN("Deep Ocean", "Slow rolling coastal tide", false),
    WHITE_NOISE("Velvet Static", "Filtered pink-white noise", false),
    DEEP_SPACE("Cosmic Drone", "Warm low-frequency harmonic hum", true),
    FOREST("Night Forest", "Gentle breeze & nocturnal pulse", true)
}

enum class AppLanguage(val code: String, val displayName: String) {
    EN("en", "English"),
    HI("hi", "हिन्दी"),
    ES("es", "Español"),
    FR("fr", "Français");

    companion object {
        fun fromCode(code: String): AppLanguage =
            entries.firstOrNull { it.code == code } ?: EN
    }
}
