package com.dyk.rattle.reports

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.dyk.rattle.R
import com.dyk.rattle.core.Money
import com.dyk.rattle.core.Periods
import com.dyk.rattle.core.Sheet
import com.dyk.rattle.core.Tables
import com.dyk.rattle.data.Category
import com.dyk.rattle.data.Expense
import com.dyk.rattle.data.Kind
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.data.Repo
import java.io.File
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.Year
import java.time.YearMonth
import java.util.Date
import java.util.Locale

/** PDF / Excel / CSV reports, written to the cache and shared with the system share sheet. */
object Reports {
    private fun out(c: Context, name: String) = File(File(c.cacheDir, "exports").apply { mkdirs() }, name)
    private val STAMP = SimpleDateFormat("d MMM yyyy, h:mm a", Locale.ENGLISH)
    private val ROW_DATE = SimpleDateFormat("dd MMM", Locale.ENGLISH)
    private val FULL_DATE = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)

    fun share(c: Context, f: File, mime: String, title: String) {
        val uri = FileProvider.getUriForFile(c, c.packageName + ".files", f)
        val send = Intent(Intent.ACTION_SEND).setType(mime).putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_SUBJECT, title)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        c.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    // ------------------------------------------------------------------ spreadsheets

    private fun rows(list: List<Expense>, cats: Map<String, Category>, wallets: Map<Long, String>): List<List<Any?>> =
        listOf(listOf("Date", "Type", "Amount", "Category", "Wallet", "To wallet", "Note", "Trip", "Source", "ID")) + list.map { e ->
            listOf(FULL_DATE.format(Date(e.ts)), e.kind.lowercase().replaceFirstChar { it.uppercase() }, e.amount / 100.0,
                if (e.kind == Kind.TRANSFER) "" else Repo.categoryLabel(e.category, cats), wallets[e.walletId] ?: "",
                if (e.kind == Kind.TRANSFER) wallets[e.toWalletId] ?: "" else "", e.note, e.trip, e.source.lowercase(), e.uuid)
        }

    fun csv(c: Context, range: LongRange?, name: String): File {
        val list = if (range == null) Repo.allExpenses() else Repo.expenses(Repo.Filter(range = range, kind = null)).reversed()
        val f = out(c, "Rattle_$name.csv")
        f.outputStream().use { Tables.csv(it, rows(list, Repo.categoryMap(), Repo.wallets(true).associate { it.id to it.name })) }
        return f
    }

    fun xlsx(c: Context, range: LongRange, name: String): File {
        val list = Repo.expenses(Repo.Filter(range = range, kind = null)).reversed()
        val cats = Repo.categoryMap()
        val wallets = Repo.wallets(true).associate { it.id to it.name }
        val spent = list.filter { it.kind == Kind.EXPENSE }
        val total = spent.sumOf { it.amount }
        val income = list.filter { it.kind == Kind.INCOME }.sumOf { it.amount }
        val summary = mutableListOf<List<Any?>>(listOf("Category", "Spent", "Share %"))
        spent.groupBy { it.category }.mapValues { it.value.sumOf { e -> e.amount } }.entries.sortedByDescending { it.value }.forEach { (k, v) ->
            summary += listOf(Repo.categoryLabel(k, cats), v / 100.0, if (total > 0) Math.round(v * 1000.0 / total) / 10.0 else 0.0)
        }
        summary += listOf("Total spent", total / 100.0, 100.0)
        if (income > 0) { summary += listOf("Income", income / 100.0, ""); summary += listOf("Net saved", (income - total) / 100.0, "") }
        val f = out(c, "Rattle_$name.xlsx")
        f.outputStream().use {
            Tables.xlsx(it, listOf(
                Sheet("Summary", summary, listOf(26, 16, 10)),
                Sheet("Transactions", rows(list, cats, wallets), listOf(18, 10, 12, 16, 14, 14, 34, 16, 12, 38)),
            ))
        }
        return f
    }

    // ------------------------------------------------------------------ PDF

    /** Minimal page-flow helper over PdfDocument (A4, 40 pt margins). */
    private class Pdf(val c: Context, val title: String) {
        val doc = PdfDocument()
        val W = 595f; val H = 842f; val M = 40f
        var page: PdfDocument.Page? = null
        lateinit var cv: Canvas
        var y = 0f
        var n = 0
        private val base = ResourcesCompat.getFont(c, R.font.plex_sans) ?: Typeface.DEFAULT
        private fun face(w: Int) = if (Build.VERSION.SDK_INT >= 28) Typeface.create(base, w, false) else if (w >= 600) Typeface.create(base, Typeface.BOLD) else base
        fun paint(size: Float, weight: Int = 400, color: Int = INK) = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = size; typeface = face(weight); this.color = color }

        fun newPage() {
            finishPage()
            n++
            page = doc.startPage(PdfDocument.PageInfo.Builder(W.toInt(), H.toInt(), n).create())
            cv = page!!.canvas
            cv.drawText("Rattle", M, 28f, paint(9f, 600, PINE))
            cv.drawText(title, W - M - paint(9f).measureText(title), 28f, paint(9f, 400, MUTED))
            y = M + 10f
        }
        fun finishPage() {
            page?.let { p ->
                val footer = "Page $n  ·  Generated ${STAMP.format(Date())}"
                cv.drawText(footer, M, H - 20f, paint(8f, 400, MUTED))
                doc.finishPage(p)
            }
            page = null
        }
        fun need(h: Float) { if (page == null || y + h > H - 48f) newPage() }
        fun text(s: String, size: Float, weight: Int = 400, color: Int = INK, x: Float = M, gap: Float = 4f) {
            need(size + gap); y += size; cv.drawText(s, x, y, paint(size, weight, color)); y += gap
        }
        fun right(s: String, xRight: Float, size: Float, weight: Int = 400, color: Int = INK) {
            val p = paint(size, weight, color); cv.drawText(s, xRight - p.measureText(s), y, p)
        }
        fun rule(color: Int = LINE) { need(6f); y += 3f; cv.drawLine(M, y, W - M, y, Paint().apply { this.color = color; strokeWidth = 0.6f }); y += 3f }
        fun gap(h: Float) { y += h }
        fun clip(s: String, size: Float, maxW: Float): String {
            val p = paint(size); if (p.measureText(s) <= maxW) return s
            var t = s; while (t.isNotEmpty() && p.measureText("$t…") > maxW) t = t.dropLast(1); return "$t…"
        }
        fun save(f: File): File { finishPage(); f.outputStream().use { doc.writeTo(it) }; doc.close(); return f }
    }

    private const val INK = 0xFF191C1B.toInt()
    private const val MUTED = 0xFF5B605C.toInt()
    private const val LINE = 0xFFDDD8CE.toInt()
    private const val PINE = 0xFF10483B.toInt()
    private const val TRACK = 0xFFEDEAE3.toInt()
    private const val RED = 0xFFB3261E.toInt()
    private const val GREEN = 0xFF237A57.toInt()

    private fun Pdf.statBoxes(stats: List<Pair<String, String>>) {
        need(62f)
        val w = (W - 2 * M - 10f * (stats.size - 1)) / stats.size
        stats.forEachIndexed { i, (label, value) ->
            val x = M + i * (w + 10f)
            cv.drawRoundRect(RectF(x, y, x + w, y + 54f), 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF5F3EE.toInt() })
            cv.drawText(label, x + 10f, y + 18f, paint(8.5f, 500, MUTED))
            cv.drawText(clip(value, 15f, w - 20f), x + 10f, y + 40f, paint(15f, 600, INK))
        }
        y += 64f
    }

    private fun Pdf.categoryTable(byCat: List<Pair<String, Long>>, total: Long, budgets: Map<String, Long>, cats: Map<String, Category>, cur: String) {
        text("Spending by category", 12f, 600, gap = 8f)
        byCat.forEach { (k, v) ->
            need(30f)
            val c = cats[k]
            y += 11f
            cv.drawCircle(M + 4f, y - 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (c?.color ?: 0xFF7A7468).toInt() })
            cv.drawText(clip(c?.label ?: k, 10f, 150f), M + 14f, y, paint(10f))
            val pct = if (total > 0) v * 100.0 / total else 0.0
            val budget = budgets[k]
            right(Money.format(v, cur), W - M, 10f, 600)
            cv.drawText(String.format(Locale.ENGLISH, "%.0f%%", pct), M + 380f, y, paint(9f, 400, MUTED))
            if (budget != null && budget > 0) cv.drawText((if (v > budget) "over " else "of ") + Money.format(budget, cur), M + 300f - 70f, y, paint(8.5f, 400, if (v > budget) RED else MUTED))
            y += 5f
            val barW = W - 2 * M - 14f
            cv.drawRoundRect(RectF(M + 14f, y, M + 14f + barW, y + 4f), 2f, 2f, Paint().apply { color = TRACK })
            cv.drawRoundRect(RectF(M + 14f, y, M + 14f + (barW * (pct / 100.0)).toFloat().coerceAtLeast(2f), y + 4f), 2f, 2f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = (c?.color ?: 0xFF7A7468).toInt() })
            y += 10f
        }
        gap(10f)
    }

    private fun Pdf.bars(values: List<Long>, labels: List<String>, heading: String, cur: String) {
        text(heading, 12f, 600, gap = 8f)
        need(120f)
        val h = 90f
        val max = (values.maxOrNull() ?: 1L).coerceAtLeast(1L)
        val n = values.size
        val gapX = if (n > 20) 2f else 6f
        val bw = (W - 2 * M - gapX * (n - 1)) / n
        values.forEachIndexed { i, v ->
            val bh = if (v == 0L) 1.5f else (v.toFloat() / max * h).coerceAtLeast(2f)
            val x = M + i * (bw + gapX)
            cv.drawRoundRect(RectF(x, y + h - bh, x + bw, y + h), 2f, 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (v == 0L) TRACK else PINE })
            if (labels[i].isNotEmpty()) { val p = paint(7.5f, 400, MUTED); cv.drawText(labels[i], x + bw / 2 - p.measureText(labels[i]) / 2, y + h + 11f, p) }
        }
        cv.drawText("max " + Money.format(max, cur), W - M - paint(7.5f).measureText("max " + Money.format(max, cur)), y - 2f, paint(7.5f, 400, MUTED))
        y += h + 22f
    }

    private fun Pdf.transactions(list: List<Expense>, cats: Map<String, Category>, wallets: Map<Long, String>, cur: String, heading: String) {
        if (list.isEmpty()) return
        need(60f)
        text(heading, 12f, 600, gap = 8f)
        fun header() {
            need(18f); y += 9f
            val p = paint(8f, 600, MUTED)
            cv.drawText("DATE", M, y, p); cv.drawText("NOTE", M + 50f, y, p); cv.drawText("CATEGORY", M + 270f, y, p); cv.drawText("WALLET", M + 370f, y, p)
            right("AMOUNT", W - M, 8f, 600, MUTED); y += 4f; rule()
        }
        header()
        list.forEach { e ->
            if (y + 16f > H - 48f) { newPage(); header() }
            y += 10f
            val transfer = e.kind == Kind.TRANSFER
            cv.drawText(ROW_DATE.format(Date(e.ts)), M, y, paint(9f, 400, MUTED))
            cv.drawText(clip(e.note.ifBlank { if (transfer) "Transfer" else Repo.categoryLabel(e.category, cats) } + if (e.trip.isNotBlank()) "  · ${e.trip}" else "", 9f, 210f), M + 50f, y, paint(9f))
            cv.drawText(clip(if (transfer) "Transfer" else Repo.categoryLabel(e.category, cats), 9f, 92f), M + 270f, y, paint(9f, 400, MUTED))
            cv.drawText(clip(if (transfer) "${wallets[e.walletId] ?: ""} → ${wallets[e.toWalletId] ?: ""}" else wallets[e.walletId] ?: "", 9f, 70f), M + 370f, y, paint(9f, 400, MUTED))
            right(Money.format(e.amount, cur, signed = e.kind == Kind.INCOME), W - M, 9f, 600, when (e.kind) { Kind.INCOME -> GREEN; Kind.TRANSFER -> MUTED; else -> INK })
            y += 5f
            cv.drawLine(M, y, W - M, y, Paint().apply { color = 0xFFEFECE5.toInt(); strokeWidth = 0.4f })
        }
        gap(12f)
    }

    fun monthPdf(c: Context, ym: YearMonth): File {
        val cur = Prefs.now.currency
        val range = Periods.month(ym)
        val list = Repo.expenses(Repo.Filter(range = range, kind = null)).reversed()
        val cats = Repo.categoryMap(); val wallets = Repo.wallets(true).associate { it.id to it.name }
        val spent = list.filter { it.kind == Kind.EXPENSE }.sumOf { it.amount }
        val income = list.filter { it.kind == Kind.INCOME }.sumOf { it.amount }
        val budgets = Repo.budgets()
        val prev = Repo.sum(Periods.month(ym.minusMonths(1)))
        val pdf = Pdf(c, "${Periods.monthLabel(ym)} report")
        pdf.newPage()
        pdf.text(Periods.monthLabel(ym), 24f, 600, gap = 2f)
        pdf.text("Monthly spending report", 11f, 400, MUTED, gap = 16f)
        val stats = mutableListOf("Spent" to Money.format(spent, cur), "Entries" to list.count { it.kind == Kind.EXPENSE }.toString())
        if (income > 0) { stats += "Income" to Money.format(income, cur); stats += "Saved" to Money.format(income - spent, cur) }
        budgets[""]?.let { b -> stats += (if (spent <= b) "Budget left" else "Over budget") to Money.format(kotlin.math.abs(b - spent), cur) }
        pdf.statBoxes(stats.take(4))
        if (prev > 0) pdf.text((if (spent > prev) "${Money.format(spent - prev, cur)} more" else "${Money.format(prev - spent, cur)} less") + " than ${Periods.monthLabel(ym.minusMonths(1))}",
            9.5f, 400, if (spent > prev) RED else GREEN, gap = 14f)
        if (spent > 0) {
            val first = ym.atDay(1).toEpochDay()
            val daily = Repo.daily(range)
            pdf.bars((0 until ym.lengthOfMonth()).map { daily[first + it] ?: 0L },
                (1..ym.lengthOfMonth()).map { if (it == 1 || it % 5 == 0) "$it" else "" }, "Day by day", cur)
            pdf.categoryTable(Repo.byCategory(range), spent, budgets, cats, cur)
        } else pdf.text("No spending recorded this month.", 10f, 400, MUTED, gap = 12f)
        val owed = Repo.owedByPerson()
        if (owed.isNotEmpty()) {
            pdf.text("Friends owe you", 12f, 600, gap = 8f)
            owed.forEach { (p, a) -> pdf.need(16f); pdf.y += 11f; pdf.cv.drawText(p, pdf.M, pdf.y, pdf.paint(10f)); pdf.right(Money.format(a, cur), pdf.W - pdf.M, 10f, 600); pdf.y += 3f }
            pdf.gap(12f)
        }
        pdf.transactions(list.reversed(), cats, wallets, cur, "All entries")
        return pdf.save(out(c, "Rattle_${ym}.pdf"))
    }

    /**
     * Report for any dates (1 day up to a year): totals, a day-by-day graph, a category graph, the biggest spends
     * and every entry. [from] and [to] are inclusive.
     */
    fun rangePdf(c: Context, from: LocalDate, to: LocalDate): File {
        val cur = Prefs.now.currency
        val range = Periods.millis(from)..<Periods.millis(to.plusDays(1))
        val days = (to.toEpochDay() - from.toEpochDay() + 1).toInt()
        val list = Repo.expenses(Repo.Filter(range = range, kind = null))
        val cats = Repo.categoryMap(); val wallets = Repo.wallets(true).associate { it.id to it.name }
        val spends = list.filter { it.kind == Kind.EXPENSE }
        val spent = spends.sumOf { it.amount }
        val income = list.filter { it.kind == Kind.INCOME }.sumOf { it.amount }
        val fmt = java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
        val title = if (days == 1) from.format(fmt) else "${from.format(fmt)} – ${to.format(fmt)}"
        val pdf = Pdf(c, "Rattle report $title")
        pdf.newPage()
        pdf.text(title, 22f, 600, gap = 2f)
        pdf.text("Spending report · $days ${if (days == 1) "day" else "days"}", 11f, 400, MUTED, gap = 16f)
        val daily = Repo.daily(range)
        val first = from.toEpochDay()
        val perDay = (0 until days).map { daily[first + it] ?: 0L }
        val top = perDay.withIndex().maxByOrNull { it.value }
        val stats = mutableListOf("Spent" to Money.format(spent, cur), "Entries" to spends.size.toString(), "Per day" to Money.format(if (days > 0) spent / days else 0, cur))
        if (income > 0) stats += "Income" to Money.format(income, cur)
        else if (top != null && top.value > 0) stats += "Highest day" to from.plusDays(top.index.toLong()).format(java.time.format.DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))
        pdf.statBoxes(stats.take(4))
        if (spent > 0) {
            val step = when { days <= 10 -> 1; days <= 31 -> 5; days <= 92 -> 10; else -> 30 }
            pdf.bars(perDay, perDay.indices.map { i -> val d = from.plusDays(i.toLong()); if (i == 0 || i % step == 0) "${d.dayOfMonth}/${d.monthValue}" else "" }, "Day by day", cur)
            pdf.categoryTable(Repo.byCategory(range), spent, emptyMap(), cats, cur)
            val biggest = spends.sortedByDescending { it.amount }.take(5)
            pdf.text("Biggest spends", 12f, 600, gap = 8f)
            biggest.forEach { e ->
                pdf.need(16f); pdf.y += 11f
                pdf.cv.drawText(pdf.clip(ROW_DATE.format(Date(e.ts)) + "   " + e.note.ifBlank { Repo.categoryLabel(e.category, cats) }, 10f, 380f), pdf.M, pdf.y, pdf.paint(10f))
                pdf.right(Money.format(e.amount, cur), pdf.W - pdf.M, 10f, 600); pdf.y += 3f
            }
            pdf.gap(14f)
        } else pdf.text("No spending recorded in these dates.", 10f, 400, MUTED, gap = 12f)
        pdf.transactions(list, cats, wallets, cur, "All entries")
        return pdf.save(out(c, "Rattle_${from}_to_${to}.pdf"))
    }

    fun yearPdf(c: Context, year: Int): File {
        val cur = Prefs.now.currency
        val range = Periods.millis(LocalDate.of(year, 1, 1))..<Periods.millis(LocalDate.of(year + 1, 1, 1))
        val cats = Repo.categoryMap()
        val months = (1..12).map { m -> Repo.sum(Periods.month(YearMonth.of(year, m))) }
        val incomes = (1..12).map { m -> Repo.sum(Periods.month(YearMonth.of(year, m)), Kind.INCOME) }
        val total = months.sum(); val income = incomes.sum()
        val active = months.count { it > 0 }.coerceAtLeast(1)
        val pdf = Pdf(c, "$year year report")
        pdf.newPage()
        pdf.text("$year", 24f, 600, gap = 2f)
        pdf.text("Year in review", 11f, 400, MUTED, gap = 16f)
        val stats = mutableListOf("Spent" to Money.format(total, cur), "Avg / active month" to Money.format(total / active, cur))
        if (income > 0) { stats += "Income" to Money.format(income, cur); stats += "Saved" to Money.format(income - total, cur) }
        pdf.statBoxes(stats)
        pdf.bars(months, listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"), "Month by month", cur)
        pdf.text("Months", 12f, 600, gap = 8f)
        (1..12).forEach { m ->
            if (months[m - 1] == 0L && incomes[m - 1] == 0L) return@forEach
            pdf.need(16f); pdf.y += 11f
            pdf.cv.drawText(Periods.monthLabel(YearMonth.of(year, m)), pdf.M, pdf.y, pdf.paint(10f))
            if (incomes[m - 1] > 0) pdf.cv.drawText("income " + Money.format(incomes[m - 1], cur), pdf.M + 260f, pdf.y, pdf.paint(9f, 400, GREEN))
            pdf.right(Money.format(months[m - 1], cur), pdf.W - pdf.M, 10f, 600); pdf.y += 3f
        }
        pdf.gap(14f)
        if (total > 0) pdf.categoryTable(Repo.byCategory(range), total, emptyMap(), cats, cur)
        return pdf.save(out(c, "Rattle_$year.pdf"))
    }

    fun tripPdf(c: Context, trip: String): File {
        val cur = Prefs.now.currency
        val list = Repo.expenses(Repo.Filter(trip = trip, kind = null)).reversed()
        val cats = Repo.categoryMap(); val wallets = Repo.wallets(true).associate { it.id to it.name }
        val spent = list.filter { it.kind == Kind.EXPENSE }
        val total = spent.sumOf { it.amount }
        val owedOnTrip = spent.flatMap { Repo.splitsFor(it.uuid) }.groupBy { it.person.lowercase() }.map { (_, s) -> s.first().person to s.sumOf { it.amount } }
        val pdf = Pdf(c, "Trip: $trip")
        pdf.newPage()
        pdf.text(trip, 24f, 600, gap = 2f)
        val days = if (list.isEmpty()) "" else "${Periods.dayLabel(list.first().ts)} – ${Periods.dayLabel(list.last().ts)}"
        pdf.text("Trip report  ·  $days", 11f, 400, MUTED, gap = 16f)
        val yourShare = total - owedOnTrip.sumOf { it.second }
        pdf.statBoxes(listOf("Total spent" to Money.format(total, cur), "Your share" to Money.format(yourShare, cur), "Entries" to spent.size.toString()))
        if (total > 0) pdf.categoryTable(spent.groupBy { it.category }.map { it.key to it.value.sumOf { e -> e.amount } }.sortedByDescending { it.second }, total, emptyMap(), cats, cur)
        if (owedOnTrip.isNotEmpty()) {
            pdf.text("Shares", 12f, 600, gap = 8f)
            owedOnTrip.forEach { (p, a) -> pdf.need(16f); pdf.y += 11f; pdf.cv.drawText("$p owes you", pdf.M, pdf.y, pdf.paint(10f)); pdf.right(Money.format(a, cur), pdf.W - pdf.M, 10f, 600); pdf.y += 3f }
            pdf.gap(12f)
        }
        pdf.transactions(list, cats, wallets, cur, "Entries")
        return pdf.save(out(c, "Rattle_Trip_${trip.replace(Regex("[^A-Za-z0-9]+"), "_")}.pdf"))
    }

    fun thisYear() = Year.now(Periods.zone).value

    /** One month as a Markdown note (for Obsidian / Notion / any notes app): summary, categories and a day-by-day log. */
    fun markdown(c: Context, ym: YearMonth): File {
        val cur = Prefs.now.currency
        val range = Periods.month(ym)
        val list = Repo.expenses(Repo.Filter(range = range, kind = null)).reversed()
        val cats = Repo.categoryMap(); val wallets = Repo.wallets(true).associate { it.id to it.name }
        val spent = list.filter { it.kind == Kind.EXPENSE }.sumOf { it.amount }
        val income = list.filter { it.kind == Kind.INCOME }.sumOf { it.amount }
        val md = StringBuilder()
        md.append("---\ntags: [rattle, expenses]\nmonth: $ym\nspent: ${spent / 100.0}\nincome: ${income / 100.0}\n---\n\n")
        md.append("# ${Periods.monthLabel(ym)}\n\n")
        md.append("**Spent:** ${Money.format(spent, cur)}")
        if (income > 0) md.append("  ·  **Income:** ${Money.format(income, cur)}  ·  **Saved:** ${Money.format(income - spent, cur)}")
        md.append("\n\n## By category\n\n| Category | Amount | Share |\n|---|---:|---:|\n")
        Repo.byCategory(range).forEach { (k, v) -> md.append("| ${Repo.categoryLabel(k, cats)} | ${Money.format(v, cur)} | ${if (spent > 0) v * 100 / spent else 0}% |\n") }
        md.append("\n## Entries\n")
        list.groupBy { Periods.date(it.ts) }.forEach { (day, rows) ->
            md.append("\n### ${Periods.dayLabel(rows.first().ts)} (${day})\n\n")
            rows.forEach { e ->
                val what = e.note.ifBlank { if (e.kind == Kind.TRANSFER) "Transfer" else Repo.categoryLabel(e.category, cats) }
                val tag = if (e.kind == Kind.TRANSFER) "${wallets[e.walletId]} → ${wallets[e.toWalletId]}" else "#${Repo.categoryLabel(e.category, cats).lowercase().replace(' ', '-')} · ${wallets[e.walletId] ?: ""}"
                md.append("- ${Periods.time(e.ts)} — ${Money.format(e.amount, cur, signed = e.kind == Kind.INCOME)} ${Tables.safe(what)} ($tag)${if (e.trip.isNotBlank()) " · trip: ${e.trip}" else ""}\n")
            }
        }
        val f = out(c, "Rattle ${ym}.md")
        f.writeText(md.toString())
        return f
    }
}
