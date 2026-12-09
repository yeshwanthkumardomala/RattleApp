package com.dyk.rattle.ui.insights

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dyk.rattle.core.Money
import com.dyk.rattle.core.Periods
import com.dyk.rattle.data.Repo
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.ui.AppActions
import com.dyk.rattle.ui.Sub
import com.dyk.rattle.ui.kit.CategoryBadge
import com.dyk.rattle.ui.kit.EmptyState
import com.dyk.rattle.ui.kit.KeyValue
import com.dyk.rattle.ui.kit.Meter
import com.dyk.rattle.ui.kit.Panel
import com.dyk.rattle.ui.kit.SectionTitle
import com.dyk.rattle.ui.theme.LocalSemantic
import com.dyk.rattle.ui.theme.Space
import com.dyk.rattle.ui.theme.tabular
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.YearMonth

private data class MonthData(
    val ym: YearMonth,
    val total: Long,
    val previous: Long,
    val byCat: List<Pair<String, Long>>,
    val daily: Map<Long, Long>,
    val budgets: Map<String, Long>,
    val cats: Map<String, com.dyk.rattle.data.Category>,
    val prevByCat: Map<String, Long>,
    val trend: List<Triple<YearMonth, Long, Long>>,
)

@Composable
fun InsightsScreen(pad: PaddingValues, app: AppActions) {
    val cur = Prefs.state.collectAsState().value.currency
    var monthIndex by rememberSaveable { mutableStateOf(0) }
    var exporting by remember { mutableStateOf(false) }
    val ym = YearMonth.now(Periods.zone).plusMonths(monthIndex.toLong())
    val ymFlow = remember { MutableStateFlow(ym) }
    ymFlow.value = ym
    val data by remember {
        combine(Repo.changes, ymFlow) { _, m -> m }.map { m ->
            val r = Periods.month(m)
            MonthData(m, Repo.sum(r), Repo.sum(Periods.month(m.minusMonths(1))), Repo.byCategory(r), Repo.daily(r), Repo.budgets(), Repo.categoryMap(),
                Repo.byCategory(Periods.month(m.minusMonths(1))).toMap(), Repo.months(6))
        }.flowOn(Dispatchers.IO)
    }.collectAsState(initial = null)
    val sem = LocalSemantic.current

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).verticalScroll(rememberScrollState())
        .padding(bottom = pad.calculateBottomPadding() + Space.xl)) {
        Row(Modifier.padding(horizontal = Space.s, vertical = Space.s), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { monthIndex-- }, Modifier.semantics { contentDescription = "Previous month" }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null) }
            Text(Periods.monthLabel(ym), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            IconButton(onClick = { monthIndex++ }, enabled = monthIndex < 0, modifier = Modifier.semantics { contentDescription = "Next month" }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null) }
            IconButton(onClick = { exporting = true }, modifier = Modifier.semantics { contentDescription = "Reports and export" }) { Icon(Icons.Rounded.IosShare, null) }
        }
        if (exporting) com.dyk.rattle.ui.settings.ExportSheet(ym, onDismiss = { exporting = false }, snack = app.snack)
        val d = data ?: return@Column
        Column(Modifier.padding(horizontal = Space.page)) {
            Text("Total spent", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(Money.format(d.total, cur), style = MaterialTheme.typography.displaySmall.tabular)
            if (d.previous > 0) {
                val diff = d.total - d.previous
                Text(
                    (if (diff > 0) "${Money.format(diff, cur)} more" else "${Money.format(-diff, cur)} less") + " than ${Periods.monthLabel(d.ym.minusMonths(1)).substringBefore(' ')}",
                    style = MaterialTheme.typography.bodyMedium.tabular, color = if (diff > 0) sem.overspend else sem.income,
                )
            }
        }
        if (d.total == 0L) {
            EmptyState(Icons.Rounded.Insights, "Nothing to show yet", "Charts appear once ${Periods.monthLabel(ym)} has expenses.")
            return@Column
        }

        // ---- daily chart
        SectionTitle("Day by day", Modifier.padding(horizontal = Space.page))
        Panel(Modifier.padding(horizontal = Space.page)) {
            DailyBars(d.ym, d.daily, MaterialTheme.colorScheme.primary, sem.track)
            Spacer(Modifier.size(Space.s))
            val today = LocalDate.now(Periods.zone)
            val days = if (d.ym == YearMonth.from(today)) today.dayOfMonth else d.ym.lengthOfMonth()
            KeyValue("Average per day", Money.format(d.total / days.coerceAtLeast(1), cur))
            val top = d.daily.maxByOrNull { it.value }
            if (top != null) KeyValue("Highest day", "${LocalDate.ofEpochDay(top.key).dayOfMonth} ${d.ym.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }} · ${Money.format(top.value, cur)}")
        }

        // ---- 6-month trend
        SectionTitle("Last 6 months", Modifier.padding(horizontal = Space.page))
        Panel(Modifier.padding(horizontal = Space.page)) {
            val max = (d.trend.maxOfOrNull { maxOf(it.second, it.third) } ?: 1L).coerceAtLeast(1L)
            val bar = MaterialTheme.colorScheme.primary
            val inc = sem.income
            Row(Modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
                d.trend.forEachIndexed { i, (ym2, spent, income) ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(Money.compact(spent, cur), style = MaterialTheme.typography.labelSmall.tabular, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        Spacer(Modifier.size(2.dp))
                        Canvas(Modifier.fillMaxWidth().height(96.dp).semantics { contentDescription = "${Periods.monthLabel(ym2)}: spent ${Money.format(spent, cur)}" }) {
                            val h = if (spent == 0L) 2f else (spent.toFloat() / max * size.height).coerceAtLeast(3f)
                            drawRoundRect(bar.copy(alpha = if (i == d.trend.lastIndex) 1f else 0.55f), Offset(0f, size.height - h), Size(size.width, h), CornerRadius(8f, 8f))
                            if (income > 0) { val y = size.height - income.toFloat() / max * size.height; drawRect(inc, Offset(0f, y - 1.5f), Size(size.width, 3f)) }
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                d.trend.forEach { (ym2, _, _) -> Text(ym2.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f), textAlign = TextAlign.Center) }
            }
            if (d.trend.any { it.third > 0 }) Text("Green line = income", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Space.s))
        }

        // ---- categories
        SectionTitle("By category", Modifier.padding(horizontal = Space.page), action = "Budgets", onAction = { app.go(Sub.BUDGETS) })
        Panel(Modifier.padding(horizontal = Space.page), padding = PaddingValues(vertical = Space.s)) {
            d.byCat.forEach { (key, amount) ->
                val c = d.cats[key]
                val budget = d.budgets[key]
                Row(Modifier.fillMaxWidth().padding(horizontal = Space.l, vertical = Space.m), verticalAlignment = Alignment.CenterVertically) {
                    CategoryBadge(c?.icon ?: "custom", c?.color ?: 0xFF7A7468, 36.dp)
                    Spacer(Modifier.width(Space.m))
                    Column(Modifier.weight(1f)) {
                        Row {
                            Text(c?.label ?: key, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            Text(Money.format(amount, cur), style = MaterialTheme.typography.bodyLarge.tabular)
                        }
                        Spacer(Modifier.size(6.dp))
                        if (budget != null && budget > 0) {
                            Meter(amount.toFloat() / budget, height = 6.dp)
                            Text(
                                if (amount <= budget) "${Money.format(budget - amount, cur)} left of ${Money.format(budget, cur)}" else "${Money.format(amount - budget, cur)} over ${Money.format(budget, cur)}",
                                style = MaterialTheme.typography.bodySmall.tabular, color = if (amount > budget) sem.overspend else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp),
                            )
                        } else {
                            Meter(amount.toFloat() / d.total, color = Color(c?.color ?: 0xFF7A7468), height = 6.dp)
                            Text("${(amount * 100 / d.total)}% of spending", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp))
                        }
                        val prev = d.prevByCat[key] ?: 0L
                        if (prev > 0) {
                            val diff = amount - prev
                            Text((if (diff >= 0) "+" else "−") + Money.format(kotlin.math.abs(diff), cur) + " vs last month",
                                style = MaterialTheme.typography.bodySmall.tabular, color = if (diff > 0) sem.overspend else sem.income)
                        }
                    }
                }
            }
        }
    }
}

/** One bar per day of the month; today and future days are drawn lighter. */
@Composable
private fun DailyBars(ym: YearMonth, daily: Map<Long, Long>, bar: Color, track: Color) {
    val first = ym.atDay(1).toEpochDay()
    val n = ym.lengthOfMonth()
    val max = (daily.values.maxOrNull() ?: 1L).coerceAtLeast(1L)
    val today = LocalDate.now(Periods.zone).toEpochDay()
    Canvas(Modifier.fillMaxWidth().height(120.dp).semantics { contentDescription = "Daily spending chart for ${Periods.monthLabel(ym)}" }) {
        val gap = 3.dp.toPx()
        val w = (size.width - gap * (n - 1)) / n
        for (i in 0 until n) {
            val day = first + i
            val v = daily[day] ?: 0L
            val h = if (v == 0L) 2.dp.toPx() else (v.toFloat() / max * (size.height - 4.dp.toPx())).coerceAtLeast(3.dp.toPx())
            drawRoundRect(
                color = if (day > today) track else if (v == 0L) track else bar,
                topLeft = Offset(i * (w + gap), size.height - h),
                size = Size(w, h),
                cornerRadius = CornerRadius(w / 3, w / 3),
            )
        }
    }
    // day numbers centred under their bars
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 4.dp).height(16.dp)) {
        val gap = 3.dp
        val bar = (maxWidth - gap * (n - 1)) / n
        listOf(1, 8, 15, 22, n).forEach { day ->
            val centre = (bar + gap) * (day - 1) + bar / 2
            Text("$day", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center, modifier = Modifier.width(24.dp).offset(x = (centre - 12.dp).coerceIn(0.dp, maxWidth - 24.dp)))
        }
    }
}
