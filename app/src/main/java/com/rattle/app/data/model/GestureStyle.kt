package com.rattle.app.data.model

enum class GestureStyle(
    val displayName: String,
    val cyclesRequired: Int,
    val description: String
) {
    DOUBLE_FLICK("Double-Flick (Recommended)", 2, "Two swift back-and-forth wrist flicks. Zero false triggers."),
    TRIPLE_FLICK("Triple-Flick", 3, "Three wrist flicks. Maximum false-positive prevention."),
    SINGLE_FLICK("Single-Flick", 1, "One wrist flick. Ultra-fast, but may trigger during sports.");

    companion object {
        fun fromName(name: String): GestureStyle {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: DOUBLE_FLICK
        }
    }
}
