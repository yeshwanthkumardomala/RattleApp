package com.dyk.rattle.core

/**
 * Built-in categories. Users can add their own (stored in the database with the same fields).
 * [icon] is a stable name the app maps to an icon; [color] is ARGB.
 */
data class CategoryDef(val key: String, val label: String, val color: Long, val icon: String, val builtIn: Boolean = true)

object Categories {
    val BUILT_IN = listOf(
        CategoryDef("FOOD", "Food", 0xFFC8553D, "food"),
        CategoryDef("GROCERIES", "Groceries", 0xFF6A994E, "groceries"),
        CategoryDef("TRANSPORT", "Transport", 0xFF2A7F8F, "transport"),
        CategoryDef("SHOPPING", "Shopping", 0xFFB07D2B, "shopping"),
        CategoryDef("BILLS", "Bills", 0xFF5C6B9C, "bills"),
        CategoryDef("HEALTH", "Health", 0xFF3D8A6E, "health"),
        CategoryDef("FUN", "Fun", 0xFF8E5A9B, "fun"),
        CategoryDef("OTHER", "Other", 0xFF7A7468, "other"),
    )

    /** Colours offered for custom categories (muted, print-friendly, readable in light and dark). */
    val PALETTE = listOf(0xFF9C6644, 0xFF4F7CAC, 0xFFB5651D, 0xFF5E8C61, 0xFFA23B72, 0xFF6D6875, 0xFF2E86AB, 0xFF8D6A9F)

    fun builtIn(key: String?): CategoryDef? = BUILT_IN.firstOrNull { it.key.equals(key, ignoreCase = true) }

    private val RULES: List<Pair<String, Regex>> = listOf(
        "GROCERIES" to Regex("(bigbasket|blinkit|zepto|instamart|bbnow|dmart|grocer|kirana|vegetable|veggies|fruits|milk|supermarket|more retail|reliance fresh|jiomart)"),
        "FOOD" to Regex("(swiggy|zomato|food|lunch|dinner|breakfast|snack|cafe|coffee|\\btea\\b|chai|restaurant|hotel|biryani|pizza|burger|dominos|kfc|mcdonald|starbucks|subway|bakery|sweets|juice)"),
        "TRANSPORT" to Regex("(uber|\\bola\\b|rapido|petrol|fuel|diesel|\\bcng\\b|metro|\\bbus\\b|train|irctc|\\bcab\\b|\\bauto\\b|parking|toll|fastag|flight|indigo|air india|hpcl|bpcl|iocl)"),
        "BILLS" to Regex("(bill|electric|recharge|\\bjio\\b|airtel|\\bvi\\b|bsnl|rent|\\bemi\\b|loan|broadband|wifi|\\bgas\\b|water|insurance|netflix|prime|hotstar|spotify|youtube premium|subscription|dth|tata play)"),
        "HEALTH" to Regex("(pharma|medic|hospital|doctor|clinic|apollo|1mg|netmeds|pharmeasy|\\blab\\b|diagnostic|dentist|gym|cult\\.?fit|medplus)"),
        "SHOPPING" to Regex("(amazon|flipkart|myntra|ajio|meesho|nykaa|\\bshop|\\bmall\\b|store|cloth|shoes|decathlon|croma|electronics|lenskart)"),
        "FUN" to Regex("(movie|\\bpvr\\b|inox|bookmyshow|game|party|\\bbar\\b|\\bpub\\b|concert|outing|steam|playstation)"),
    )

    /** Guess a built-in category from free text ("Swiggy dinner" -> FOOD). Null when nothing matches. */
    fun guess(text: String?): String? {
        val t = text?.lowercase()?.trim().orEmpty()
        if (t.isEmpty()) return null
        return RULES.firstOrNull { it.second.containsMatchIn(t) }?.first
    }
}
