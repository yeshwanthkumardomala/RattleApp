package com.rattle.app.data.model

enum class ShakeSensitivity(
    val displayName: String,
    val thresholdG: Float, // Linear dynamic G-force above resting baseline
    val description: String
) {
    LOW("Low (Firm Snap)", 2.4f, "Requires a strong, deliberate wrist snap. Zero casual triggers."),
    MEDIUM("Medium (Recommended)", 1.8f, "Crisp, intentional back-and-forth flick."),
    HIGH("High (Light Flick)", 1.3f, "Lighter wrist flick required.");

    companion object {
        fun fromName(name: String): ShakeSensitivity {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MEDIUM
        }
    }
}
