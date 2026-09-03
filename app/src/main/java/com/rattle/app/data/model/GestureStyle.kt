package com.rattle.app.data.model

enum class GestureStyle(
    val displayName: String,
    val cyclesRequired: Int,
    val description: String
) {
    MOTO_CHOP("Moto Double Chop (Edge 50 Style)", 2, "Two swift karate-chop motions. Signature Moto Edge 50 gesture."),
    MOTO_TWIST("Moto Quick Twist (Wrist Turn)", 2, "Two rapid wrist twist turns. Motorola camera-style capture."),
    DOUBLE_FLICK("Double-Flick (Side-to-Side)", 2, "Two swift back-and-forth wrist flicks. Zero false triggers."),
    SIMPLE_SHAKE("Simple Quick Shake", 1, "One fast, crisp shake. Effortless single-handed capture on OnePlus 13."),
    TRIPLE_FLICK("Triple-Flick", 3, "Three wrist flicks. Maximum false-positive prevention.");

    companion object {
        fun fromName(name: String): GestureStyle {
            return entries.firstOrNull { it.name.equals(name, ignoreCase = true) }
                ?: when (name.uppercase()) {
                    "MOTO_CHOP", "CHOP", "MOTO_DOUBLE_CHOP", "MOTO" -> MOTO_CHOP
                    "MOTO_TWIST", "TWIST", "MOTO_WRIST_TWIST" -> MOTO_TWIST
                    "SINGLE_FLICK", "SIMPLE_SHAKE", "SHAKE" -> SIMPLE_SHAKE
                    "TRIPLE_FLICK" -> TRIPLE_FLICK
                    else -> MOTO_CHOP
                }
        }
    }
}
