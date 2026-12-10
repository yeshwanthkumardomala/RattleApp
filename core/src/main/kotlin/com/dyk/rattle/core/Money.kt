package com.dyk.rattle.core

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Money is stored as whole paise (Long) everywhere, so totals never drift (0.1 + 0.2 problems).
 */
object Money {
    fun fromRupees(r: Double): Long = (r * 100.0).roundToLong()

    /** 123456789 -> "12,34,567.89" (Indian grouping). Drops ".00" when [trimZero]. */
    fun format(paise: Long, symbol: String = "₹", trimZero: Boolean = true, signed: Boolean = false): String {
        val neg = paise < 0
        val p = abs(paise)
        val rupees = p / 100
        val frac = (p % 100).toInt()
        val grouped = group(rupees)
        val body = if (trimZero && frac == 0) grouped else grouped + "." + frac.toString().padStart(2, '0')
        val sign = when {
            neg -> "−"
            signed && paise > 0 -> "+"
            else -> ""
        }
        return sign + symbol + body
    }

    /** Short form for charts and tight spaces: ₹950, ₹12.4K, ₹3.2L, ₹1.1Cr */
    fun compact(paise: Long, symbol: String = "₹"): String {
        val r = abs(paise) / 100.0
        val sign = if (paise < 0) "−" else ""
        val s = when {
            r >= 1_00_00_000 -> trim(r / 1_00_00_000) + "Cr"
            r >= 1_00_000 -> trim(r / 1_00_000) + "L"
            r >= 1_000 -> trim(r / 1_000) + "K"
            else -> r.roundToLong().toString()
        }
        return sign + symbol + s
    }

    private fun trim(v: Double): String {
        val t = (v * 10).roundToLong() / 10.0
        return if (t == t.toLong().toDouble()) t.toLong().toString() else t.toString()
    }

    internal fun group(n: Long): String {
        val s = n.toString()
        if (s.length <= 3) return s
        val last3 = s.takeLast(3)
        var rest = s.dropLast(3)
        val parts = ArrayList<String>()
        while (rest.length > 2) { parts.add(0, rest.takeLast(2)); rest = rest.dropLast(2) }
        if (rest.isNotEmpty()) parts.add(0, rest)
        return parts.joinToString(",") + "," + last3
    }

    /** Plain number for editing fields: 12050 -> "120.5", 10000 -> "100" */
    fun plain(paise: Long): String {
        val r = paise / 100
        val f = (abs(paise) % 100).toInt()
        return when {
            f == 0 -> r.toString()
            f % 10 == 0 -> "$r.${f / 10}"
            else -> "$r.${f.toString().padStart(2, '0')}"
        }
    }
}
