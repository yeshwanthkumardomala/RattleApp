package com.rattle.app.data.model

enum class ShakeSensitivity(
    val displayName: String,
    val thresholdG: Float, // Multiplier of Earth gravity
    val description: String
) {
    LOW("Low", 2.2f, "Firm shake required (prevents accidental triggers)"),
    MEDIUM("Medium", 1.6f, "Balanced shake (recommended)"),
    HIGH("High", 1.2f, "Gentle flick triggers add expense");

    companion object {
        fun fromName(name: String): ShakeSensitivity {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MEDIUM
        }
    }
}
