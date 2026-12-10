package com.dyk.rattle.core

import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/** Date ranges as [from, to) epoch millis in the phone's time zone. */
object Periods {
    var zone: ZoneId = ZoneId.systemDefault()

    fun day(date: LocalDate): LongRange = millis(date)..<millis(date.plusDays(1))
    fun today(): LongRange = day(LocalDate.now(zone))
    fun month(ym: YearMonth): LongRange = millis(ym.atDay(1))..<millis(ym.plusMonths(1).atDay(1))
    fun thisMonth(): LongRange = month(YearMonth.now(zone))

    fun millis(d: LocalDate): Long = d.atStartOfDay(zone).toInstant().toEpochMilli()
    fun date(ms: Long): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()
    fun yearMonth(ms: Long): YearMonth = YearMonth.from(date(ms))

    private val DAY = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH)
    private val DAY_YEAR = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Locale.ENGLISH)
    private val TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
    private val MONTH = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)

    /** "Today", "Yesterday", "Mon, 7 Dec", "Fri, 3 Jan 2025" */
    fun dayLabel(ms: Long, now: LocalDate = LocalDate.now(zone)): String {
        val d = date(ms)
        return when (ChronoUnit.DAYS.between(d, now)) {
            0L -> "Today"
            1L -> "Yesterday"
            else -> if (d.year == now.year) DAY.format(d) else DAY_YEAR.format(d)
        }
    }

    fun time(ms: Long): String = TIME.format(Instant.ofEpochMilli(ms).atZone(zone)).lowercase(Locale.ENGLISH)
    fun monthLabel(ym: YearMonth): String = MONTH.format(ym)
}
