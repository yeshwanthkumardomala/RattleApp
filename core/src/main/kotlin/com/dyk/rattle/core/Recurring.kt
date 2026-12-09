package com.dyk.rattle.core

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

/** A payment seen month after month (rent, Netflix, EMI) that isn't a bill reminder yet. */
data class RecurringGuess(val key: String, val name: String, val amountPaise: Long, val day: Int, val category: String, val months: Int)

data class PastPayment(val note: String, val amountPaise: Long, val date: LocalDate, val category: String)

/**
 * Finds recurring payments: the same payee (by note) in at least 3 different recent months,
 * with similar amounts (within 15 % of the median) on a similar day of the month (within ±5 days).
 */
object Recurring {
    fun key(note: String) = note.lowercase().replace(Regex("[^a-z]+"), " ").trim().split(" ").filter { it.length > 1 }.take(3).joinToString(" ")

    fun find(payments: List<PastPayment>, today: LocalDate, skip: Set<String> = emptySet()): List<RecurringGuess> {
        val from = YearMonth.from(today).minusMonths(5)
        return payments.filter { YearMonth.from(it.date) >= from && it.note.isNotBlank() }
            .groupBy { key(it.note) }
            .filterKeys { it.isNotBlank() && it !in skip }
            .mapNotNull { (k, list) ->
                val byMonth = list.groupBy { YearMonth.from(it.date) }.mapValues { it.value.maxBy { p -> p.amountPaise } }
                if (byMonth.size < 3) return@mapNotNull null
                val pays = byMonth.values.toList()
                val amounts = pays.map { it.amountPaise }.sorted()
                val median = amounts[amounts.size / 2]
                if (pays.any { abs(it.amountPaise - median) > median * 15 / 100 }) return@mapNotNull null
                val days = pays.map { it.date.dayOfMonth }.sorted()
                val day = days[days.size / 2]
                if (pays.any { abs(it.date.dayOfMonth - day) > 5 }) return@mapNotNull null
                // must still be active: seen last month or this month
                val last = byMonth.keys.max()
                if (last < YearMonth.from(today).minusMonths(1)) return@mapNotNull null
                val name = pays.maxBy { it.date }.note.trim().replaceFirstChar { it.uppercase() }
                RecurringGuess(k, name, median, day, pays.groupingBy { it.category }.eachCount().maxBy { it.value }.key, byMonth.size)
            }
            .sortedByDescending { it.amountPaise }
    }
}

/** Savings goal maths. */
object Goals {
    /** Paise needed per month to reach [target] by [deadline] (at least one month). */
    fun perMonth(target: Long, saved: Long, today: LocalDate, deadline: LocalDate?): Long? {
        if (deadline == null) return null
        val left = (target - saved).coerceAtLeast(0)
        if (left == 0L) return 0
        val months = (java.time.temporal.ChronoUnit.MONTHS.between(YearMonth.from(today), YearMonth.from(deadline)) + 1).coerceAtLeast(1)
        return (left + months - 1) / months
    }
}
