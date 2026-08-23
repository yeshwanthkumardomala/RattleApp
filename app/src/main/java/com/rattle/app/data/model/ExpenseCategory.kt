package com.rattle.app.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Fastfood
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

enum class ExpenseCategory(
    val displayName: String,
    val color: Color,
    val colorHex: String,
    val icon: ImageVector
) {
    FOOD("Food", Color(0xFFE76F51), "#E76F51", Icons.Default.Fastfood),
    TRANSPORT("Transport", Color(0xFF2A9D8F), "#2A9D8F", Icons.Default.DirectionsCar),
    SHOPPING("Shopping", Color(0xFFE9C46A), "#E9C46A", Icons.Default.ShoppingBag),
    BILLS("Bills", Color(0xFFF4A261), "#F4A261", Icons.Default.Receipt),
    HEALTH("Health", Color(0xFF457B9D), "#457B9D", Icons.Default.MedicalServices),
    FUN("Fun", Color(0xFF9C6644), "#9C6644", Icons.Default.SportsEsports),
    OTHER("Other", Color(0xFF6C757D), "#6C757D", Icons.Default.MoreHoriz);

    companion object {
        fun fromName(name: String): ExpenseCategory {
            return entries.firstOrNull { it.displayName.equals(name, ignoreCase = true) || it.name.equals(name, ignoreCase = true) } ?: OTHER
        }
    }
}
