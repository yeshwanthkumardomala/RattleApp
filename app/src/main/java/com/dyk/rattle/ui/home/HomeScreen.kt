package com.dyk.rattle.ui.home

import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dyk.rattle.core.Money
import com.dyk.rattle.core.Periods
import com.dyk.rattle.data.Detected
import com.dyk.rattle.data.DetectedStatus
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.data.Repo
import com.dyk.rattle.ui.AppActions
import com.dyk.rattle.ui.Sub
import com.dyk.rattle.ui.Tab
import com.dyk.rattle.ui.kit.EmptyState
import com.dyk.rattle.ui.kit.Meter
import com.dyk.rattle.ui.kit.Panel
import com.dyk.rattle.ui.kit.PrimaryButton
import com.dyk.rattle.ui.kit.SecondaryButton
import com.dyk.rattle.ui.kit.SectionTitle
import com.dyk.rattle.ui.ledger.ExpenseRow
import com.dyk.rattle.ui.theme.LocalSemantic
import com.dyk.rattle.ui.theme.Space
import com.dyk.rattle.ui.theme.tabular
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

private data class HomeData(
    val goal: com.dyk.rattle.data.Goal?,
    val totals: com.dyk.rattle.data.Totals,
    val recent: List<com.dyk.rattle.data.Expense>,
    val detected: List<Detected>,
    val cats: Map<String, com.dyk.rattle.data.Category>,
    val wallets: Map<Long, com.dyk.rattle.data.Wallet>,
)

@Composable
fun HomeScreen(pad: PaddingValues, app: AppActions) {
    val settings by Prefs.state.collectAsState()
    val update by com.dyk.rattle.system.Updater.available.collectAsState()
    val data by remember {
        Repo.live { HomeData(goals().firstOrNull { it.saved < it.target }, totals(), recent(6), detected(), categoryMap(), wallets(true).associateBy { it.id }) }
    }.collectAsState(initial = null)
    val scope = rememberCoroutineScope()
    val cur = settings.currency
    val sem = LocalSemantic.current

    LazyColumn(
        Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(bottom = pad.calculateBottomPadding() + 88.dp),
    ) {
        // ---- headline
        item {
            Column(Modifier.padding(horizontal = Space.page).padding(top = Space.xl)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(Periods.monthLabel(YearMonth.now(Periods.zone)), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f))
                    IconButton(onClick = { app.go(com.dyk.rattle.ui.Sub.CALC) }) {
                        androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Rounded.Calculate, contentDescription = "Calculator",
                            tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Text("Spent this month", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val t = data?.totals
                Text(Money.format(t?.month ?: 0, cur), style = MaterialTheme.typography.displayMedium.tabular,
                    modifier = Modifier.semantics { heading() })
                Spacer(Modifier.size(Space.s))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.xl)) {
                    Stat("Today", Money.format(t?.today ?: 0, cur))
                    if ((t?.monthIncome ?: 0) > 0) Stat("Income", Money.format(t!!.monthIncome, cur), sem.income)
                }
            }
        }

        // ---- budget
        item {
            val t = data?.totals
            Column(Modifier.padding(horizontal = Space.page).padding(top = Space.l).animateContentSize()) {
                if (t != null && t.budget > 0) {
                    val left = t.budget - t.month
                    val today = LocalDate.now(Periods.zone)
                    val daysLeft = YearMonth.from(today).lengthOfMonth() - today.dayOfMonth + 1
                    Panel(onClick = { app.go(Sub.BUDGETS) }) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(if (left >= 0) "${Money.format(left, cur)} left" else "${Money.format(-left, cur)} over budget",
                                style = MaterialTheme.typography.titleMedium.tabular,
                                color = if (left >= 0) MaterialTheme.colorScheme.onSurface else sem.overspend, modifier = Modifier.weight(1f))
                            Text("of ${Money.format(t.budget, cur)}", style = MaterialTheme.typography.bodySmall.tabular, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.size(Space.s))
                        Meter(t.month.toFloat() / t.budget)
                        Spacer(Modifier.size(Space.s))
                        Text(
                            if (left > 0) "About ${Money.format(left / daysLeft / 100 * 100, cur)} a day for the next $daysLeft ${if (daysLeft == 1) "day" else "days"}"
                            else "Budget used up for this month",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else if (t != null) {
                    TextButton(onClick = { app.go(Sub.BUDGETS) }, contentPadding = PaddingValues(0.dp)) { Text("Set a monthly budget") }
                }
            }
        }

        // ---- nearest savings goal
        data?.goal?.let { g ->
            item {
                Panel(Modifier.padding(horizontal = Space.page).padding(top = Space.m), onClick = { app.tab(Tab.PLAN) }) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(g.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Text("${Money.format(g.saved, cur)} of ${Money.format(g.target, cur)}", style = MaterialTheme.typography.bodySmall.tabular, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.size(Space.s))
                    Meter(if (g.target > 0) g.saved.toFloat() / g.target else 0f, warnAt = 2f, color = sem.income)
                }
            }
        }

        // ---- update available
        update?.let { u ->
            item {
                Panel(Modifier.padding(horizontal = Space.page).padding(top = Space.l), onClick = { app.go(Sub.ABOUT) }) {
                    Text("Rattle ${u.name} is available", style = MaterialTheme.typography.titleMedium)
                    Text("Tap to see what's new and install.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // ---- first-run: shake setup
        if (!settings.shakeOn && !settings.setupCardHidden) item {
            Panel(Modifier.padding(horizontal = Space.page).padding(top = Space.l)) {
                Row(verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.Vibration, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(top = 2.dp))
                    Spacer(Modifier.width(Space.m))
                    Column(Modifier.weight(1f)) {
                        Text("Log without opening Rattle", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.size(Space.xs))
                        Text("Flick your phone twice and Quick entry opens over any app.", style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { Prefs.edit { putBoolean("setup_hidden", true) } }, Modifier.semantics { contentDescription = "Hide" }) {
                        Icon(Icons.Rounded.Close, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                Spacer(Modifier.size(Space.m))
                PrimaryButton("Set up", { app.go(Sub.CAPTURE) }, Modifier.fillMaxWidth())
            }
        }

        // ---- detected payments
        val detected = data?.detected.orEmpty()
        if (detected.isNotEmpty()) {
            item { SectionTitle("Detected payments", Modifier.padding(horizontal = Space.page), action = if (detected.size > 1) "Add all" else null, onAction = {
                scope.launch { withContext(Dispatchers.IO) { detected.forEach { Repo.acceptDetected(it) } }; app.snack("Added ${detected.size} payments") }
            }) }
            items(detected.take(5), key = { "d" + it.id }) { d ->
                DetectedRow(d, cur,
                    onAdd = { scope.launch { val e = withContext(Dispatchers.IO) { Repo.acceptDetected(d) }; app.snack("Added " + Money.format(e.amount, cur)) } },
                    onDismiss = { scope.launch(Dispatchers.IO) { Repo.setDetectedStatus(d.id, DetectedStatus.DISMISSED) } })
            }
            if (detected.size > 5) item {
                Text("+ ${detected.size - 5} more", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = Space.page, vertical = Space.s))
            }
        }

        // ---- recent
        val recent = data?.recent.orEmpty()
        item { SectionTitle("Recent", Modifier.padding(horizontal = Space.page), action = if (recent.isNotEmpty()) "See all" else null, onAction = { app.tab(Tab.LEDGER) }) }
        if (data != null && recent.isEmpty()) item {
            EmptyState(Icons.AutoMirrored.Rounded.ReceiptLong, "No expenses yet", "Tap Add expense, or flick your phone twice once shake is set up.")
        }
        items(recent, key = { it.id }) { e ->
            ExpenseRow(e, data!!.cats, data!!.wallets, cur, onClick = { app.open(e) }, showDay = true)
            HorizontalDivider(Modifier.padding(start = Space.page + 52.dp), color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun Stat(label: String, value: String, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium.tabular, color = color)
    }
}

@Composable
private fun DetectedRow(d: Detected, cur: String, onAdd: () -> Unit, onDismiss: () -> Unit) {
    Panel(Modifier.padding(horizontal = Space.page, vertical = Space.xs), padding = PaddingValues(Space.m)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(d.merchant, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(listOfNotNull(d.bank, d.last4?.let { "•• $it" }, Periods.dayLabel(d.ts) + ", " + Periods.time(d.ts)).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(Money.format(d.amount, cur, signed = d.isCredit), style = MaterialTheme.typography.titleMedium.tabular,
                color = if (d.isCredit) LocalSemantic.current.income else MaterialTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.size(Space.s))
        Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            SecondaryButton("Dismiss", onDismiss, Modifier.weight(1f).heightIn(min = 44.dp))
            PrimaryButton(when { d.isAtm -> "Move to Cash"; d.isCredit -> "Add income"; else -> "Add" }, onAdd, Modifier.weight(1f).heightIn(min = 44.dp))
        }
    }
}
