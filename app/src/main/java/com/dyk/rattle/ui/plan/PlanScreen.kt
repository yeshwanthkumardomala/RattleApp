package com.dyk.rattle.ui.plan

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dyk.rattle.core.Calc
import com.dyk.rattle.core.Money
import com.dyk.rattle.core.Periods
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.data.Reminder
import com.dyk.rattle.data.Repo
import com.dyk.rattle.reports.Reports
import com.dyk.rattle.ui.AppActions
import com.dyk.rattle.ui.kit.CategoryBadge
import com.dyk.rattle.ui.kit.ConfirmDialog
import com.dyk.rattle.ui.kit.EmptyState
import com.dyk.rattle.ui.kit.Panel
import com.dyk.rattle.ui.kit.Pill
import com.dyk.rattle.ui.kit.PrimaryButton
import com.dyk.rattle.ui.kit.SectionTitle
import com.dyk.rattle.ui.kit.categoryIcon
import com.dyk.rattle.ui.theme.LocalSemantic
import com.dyk.rattle.ui.theme.Space
import com.dyk.rattle.ui.theme.tabular
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

private data class PlanData(
    val goals: List<com.dyk.rattle.data.Goal>,
    val suggestions: List<com.dyk.rattle.core.RecurringGuess>,
    val reminders: List<Reminder>,
    val owed: List<Pair<String, Long>>,
    val trips: List<Pair<String, Long>>,
    val cats: Map<String, com.dyk.rattle.data.Category>,
)

@Composable
fun PlanScreen(pad: PaddingValues, app: AppActions) {
    val cur = Prefs.state.collectAsState().value.currency
    val skip = Prefs.state.collectAsState().value.recurringSkip
    val data by remember(skip) { Repo.live { PlanData(goals(), recurringGuesses(skip), reminders(), owedByPerson(), trips(), categoryMap()) } }.collectAsState(initial = null)
    var goalEdit by remember { mutableStateOf<com.dyk.rattle.data.Goal?>(null) }
    var goalAdd by remember { mutableStateOf<com.dyk.rattle.data.Goal?>(null) }
    var editing by remember { mutableStateOf<Reminder?>(null) }
    var settle by remember { mutableStateOf<Pair<String, Long>?>(null) }
    val scope = rememberCoroutineScope()
    val ctx = LocalContext.current
    val sem = LocalSemantic.current
    val ym = YearMonth.now(Periods.zone).toString()
    val today = LocalDate.now(Periods.zone)

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).verticalScroll(rememberScrollState())
        .padding(bottom = pad.calculateBottomPadding() + Space.xl)) {
        Text("Plan", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(horizontal = Space.page, vertical = Space.l))
        val d = data ?: return@Column

        // ---------------- goals
        SectionTitle("Savings goals", Modifier.padding(horizontal = Space.page), action = "New goal", onAction = { goalEdit = com.dyk.rattle.data.Goal(name = "", target = 0) })
        if (d.goals.isEmpty()) Panel(Modifier.padding(horizontal = Space.page), onClick = { goalEdit = com.dyk.rattle.data.Goal(name = "", target = 0) }) {
            Text("Save for something", style = MaterialTheme.typography.titleMedium)
            Text("A trip, a phone, an emergency fund. Rattle shows how much to put aside each month.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else Panel(Modifier.padding(horizontal = Space.page), padding = PaddingValues(vertical = Space.xs)) {
            d.goals.forEachIndexed { i, g ->
                if (i > 0) HorizontalDivider(Modifier.padding(start = Space.l), color = MaterialTheme.colorScheme.outlineVariant)
                GoalRow(g, cur, onEdit = { goalEdit = g }, onAdd = { goalAdd = g })
            }
        }

        // ---------------- recurring suggestions
        if (d.suggestions.isNotEmpty()) {
            SectionTitle("Looks like a monthly payment", Modifier.padding(horizontal = Space.page))
            Panel(Modifier.padding(horizontal = Space.page), padding = PaddingValues(vertical = Space.xs)) {
                d.suggestions.take(4).forEachIndexed { i, g ->
                    if (i > 0) HorizontalDivider(Modifier.padding(start = Space.l), color = MaterialTheme.colorScheme.outlineVariant)
                    Column(Modifier.fillMaxWidth().padding(horizontal = Space.l, vertical = Space.m)) {
                        Text(g.name, style = MaterialTheme.typography.bodyLarge)
                        Text("${Money.format(g.amountPaise, cur)} around the ${ordinal(g.day)} · seen ${g.months} months in a row", style = MaterialTheme.typography.bodySmall.tabular,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.s), modifier = Modifier.padding(top = Space.s)) {
                            TextButton(onClick = { Prefs.edit { putString("recurring_skip", (skip + g.key).joinToString("|")) } }) { Text("Not a bill") }
                            TextButton(onClick = {
                                scope.launch { withContext(Dispatchers.IO) { Repo.saveReminder(Reminder(name = g.name, amount = g.amountPaise, category = g.category, day = g.day)) }
                                    app.snack("Reminder added for ${g.name}") }
                            }) { Text("Add reminder") }
                        }
                    }
                }
            }
        }

        // ---------------- bills
        SectionTitle("Bills & subscriptions", Modifier.padding(horizontal = Space.page), action = "Add", onAction = { editing = Reminder(name = "", amount = 0, day = today.dayOfMonth) })
        if (d.reminders.isEmpty()) Panel(Modifier.padding(horizontal = Space.page), onClick = { editing = Reminder(name = "", amount = 0, day = today.dayOfMonth) }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.EventRepeat, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(Space.m))
                Column(Modifier.weight(1f)) {
                    Text("Never miss a bill", style = MaterialTheme.typography.titleMedium)
                    Text("Add rent, phone, electricity or subscriptions. Rattle reminds you a day before and logs it with one tap.",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else Panel(Modifier.padding(horizontal = Space.page), padding = PaddingValues(vertical = Space.xs)) {
            d.reminders.forEachIndexed { i, r ->
                if (i > 0) HorizontalDivider(Modifier.padding(start = Space.l), color = MaterialTheme.colorScheme.outlineVariant)
                val paid = r.lastPaid == ym
                val due = YearMonth.from(today).atDay(r.day.coerceAtMost(YearMonth.from(today).lengthOfMonth()))
                val days = ChronoUnit.DAYS.between(today, due)
                val status = when {
                    !r.active -> "Paused"
                    paid -> "Paid this month"
                    days == 0L -> "Due today"
                    days == 1L -> "Due tomorrow"
                    days < 0 -> "Overdue by ${-days} ${if (days == -1L) "day" else "days"}"
                    else -> "Due on the ${ordinal(r.day)}"
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable { editing = r }.padding(horizontal = Space.l, vertical = Space.s), verticalAlignment = Alignment.CenterVertically) {
                    val c = d.cats[r.category]
                    CategoryBadge(c?.icon ?: "bills", c?.color ?: 0xFF5C6B9C, 36.dp)
                    Spacer(Modifier.width(Space.m))
                    Column(Modifier.weight(1f)) {
                        Text(r.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${Money.format(r.amount, cur)} · $status", style = MaterialTheme.typography.bodySmall.tabular,
                            color = when { paid -> sem.income; days < 0 && r.active -> sem.overspend; days <= 1 && r.active -> sem.warning; else -> MaterialTheme.colorScheme.onSurfaceVariant })
                    }
                    if (!paid && r.active) TextButton(onClick = {
                        scope.launch { val e = withContext(Dispatchers.IO) { Repo.payReminder(r) }; if (e != null) app.snack("Logged ${r.name} · ${Money.format(e.amount, cur)}") }
                    }) { Text("Paid") }
                }
            }
        }

        // ---------------- splits
        SectionTitle("Friends owe you", Modifier.padding(horizontal = Space.page))
        if (d.owed.isEmpty()) Text("When you split an expense (Split in the add form), what each friend owes shows up here.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = Space.page))
        else Panel(Modifier.padding(horizontal = Space.page), padding = PaddingValues(vertical = Space.xs)) {
            d.owed.forEachIndexed { i, (person, amount) ->
                if (i > 0) HorizontalDivider(Modifier.padding(start = Space.l), color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = Space.l, vertical = Space.s), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Group, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(Space.m))
                    Column(Modifier.weight(1f)) {
                        Text(person, style = MaterialTheme.typography.bodyLarge)
                        Text("owes you ${Money.format(amount, cur)}", style = MaterialTheme.typography.bodySmall.tabular, color = sem.income)
                    }
                    TextButton(onClick = { settle = person to amount }) { Text("Settle") }
                }
            }
        }

        // ---------------- trips
        SectionTitle("Trips & events", Modifier.padding(horizontal = Space.page))
        if (d.trips.isEmpty()) EmptyState(Icons.Rounded.Flight, "No trips yet", "Tag expenses with a trip (Trip in the add form) to see the total and share a trip report.")
        else Panel(Modifier.padding(horizontal = Space.page), padding = PaddingValues(vertical = Space.xs)) {
            d.trips.forEachIndexed { i, (trip, total) ->
                if (i > 0) HorizontalDivider(Modifier.padding(start = Space.l), color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable { app.go("trip:$trip") }.padding(horizontal = Space.l, vertical = Space.s),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Flight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(Space.m))
                    Text(trip, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(Money.format(total, cur), style = MaterialTheme.typography.bodyLarge.tabular)
                    Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.outline)
                }
            }
        }
    }

    editing?.let { r -> ReminderDialog(r, d = data?.cats ?: emptyMap(), onDismiss = { editing = null }) }
    goalEdit?.let { g -> GoalDialog(g, onDismiss = { goalEdit = null }) }
    goalAdd?.let { g -> AddToGoalDialog(g, cur, onDismiss = { goalAdd = null }, snack = app.snack) }
    settle?.let { (p, a) ->
        ConfirmDialog("Settle up with $p?", "Marks ${Money.format(a, cur)} as paid back. Your expenses stay as they are.", "Settle",
            onConfirm = { scope.launch { withContext(Dispatchers.IO) { Repo.settlePerson(p) }; app.snack("Settled with $p") } },
            onDismiss = { settle = null }, destructive = false)
    }
    @Suppress("UNUSED_VARIABLE") val unused = ctx
}

private fun ordinal(n: Int) = n.toString() + when { n in 11..13 -> "th"; n % 10 == 1 -> "st"; n % 10 == 2 -> "nd"; n % 10 == 3 -> "rd"; else -> "th" }

@Composable
private fun ReminderDialog(r: Reminder, d: Map<String, com.dyk.rattle.data.Category>, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(r.name) }
    var amount by remember { mutableStateOf(if (r.amount > 0) Money.plain(r.amount) else "") }
    var day by remember { mutableStateOf(r.day.toString()) }
    var category by remember { mutableStateOf(r.category) }
    var active by remember { mutableStateOf(r.active) }
    var confirmDelete by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val amt = Calc.paise(amount)
    val dayN = day.toIntOrNull()?.takeIf { it in 1..31 }
    val ok = name.isNotBlank() && amt != null && dayN != null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (r.id > 0) "Edit bill" else "New bill or subscription") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                OutlinedTextField(name, { name = it.take(30) }, label = { Text("Name") }, placeholder = { Text("e.g. Electricity") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(10) }, label = { Text("Amount") },
                        singleLine = true, isError = amount.isNotBlank() && amt == null, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next))
                    OutlinedTextField(day, { day = it.filter(Char::isDigit).take(2) }, label = { Text("Day (1–31)") }, singleLine = true,
                        isError = day.isNotBlank() && dayN == null, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done))
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    d.values.filter { !it.hidden }.forEach { c -> Pill(c.label, category == c.key, { category = c.key }, leading = categoryIcon(c.icon), tint = Color(c.color)) }
                }
                if (r.id > 0) Row(verticalAlignment = Alignment.CenterVertically) {
                    Pill(if (active) "Active" else "Paused", active, { active = !active })
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { confirmDelete = true }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = ok, onClick = {
                scope.launch {
                    withContext(Dispatchers.IO) { Repo.saveReminder(r.copy(name = name, amount = amt!!, day = dayN!!, category = category, active = active)) }
                    onDismiss()
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
    if (confirmDelete) ConfirmDialog("Delete ${r.name}?", "Past payments stay in your ledger.", "Delete",
        onConfirm = { scope.launch { withContext(Dispatchers.IO) { Repo.deleteReminder(r.id) }; onDismiss() } }, onDismiss = { confirmDelete = false })
}

/** One trip: total, entries and a shareable PDF. */
@Composable
fun TripScreen(trip: String, onBack: () -> Unit, app: AppActions) {
    val cur = Prefs.state.collectAsState().value.currency
    val data by remember(trip) {
        Repo.live { Triple(expenses(Repo.Filter(trip = trip, kind = null)), categoryMap(), wallets(true).associateBy { it.id }) }
    }.collectAsState(initial = null)
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    com.dyk.rattle.ui.settings.SubPage(trip, onBack, bottomBar = {
        PrimaryButton(if (busy) "Making PDF…" else "Share trip report (PDF)", {
            busy = true
            scope.launch {
                val f = withContext(Dispatchers.IO) { runCatching { Reports.tripPdf(ctx, trip) } }
                busy = false
                f.onSuccess { Reports.share(ctx, it, "application/pdf", "$trip – Rattle trip report") }.onFailure { app.snack("Couldn't make the PDF") }
            }
        }, Modifier.fillMaxWidth(), enabled = !busy)
    }) {
        val d = data ?: return@SubPage
        val spent = d.first.filter { it.kind == com.dyk.rattle.data.Kind.EXPENSE }.sumOf { it.amount }
        Column(Modifier.padding(horizontal = Space.page)) {
            Text("Total spent", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(Money.format(spent, cur), style = MaterialTheme.typography.displaySmall.tabular)
            Text("${d.first.size} entries", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.size(Space.l))
        d.first.forEach { e ->
            com.dyk.rattle.ui.ledger.ExpenseRow(e, d.second, d.third, cur, onClick = { app.open(e) }, showDay = true)
            HorizontalDivider(Modifier.padding(start = Space.page + 52.dp), color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Suppress("unused") private val keepIcon = Icons.Rounded.Add

@Composable
private fun GoalRow(g: com.dyk.rattle.data.Goal, cur: String, onEdit: () -> Unit, onAdd: () -> Unit) {
    val today = LocalDate.now(Periods.zone)
    val dl = if (g.deadline > 0) LocalDate.ofEpochDay(g.deadline) else null
    val per = com.dyk.rattle.core.Goals.perMonth(g.target, g.saved, today, dl)
    val frac = if (g.target > 0) g.saved.toFloat() / g.target else 0f
    Column(Modifier.fillMaxWidth().clickable(onClick = onEdit).padding(horizontal = Space.l, vertical = Space.m)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(g.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${(frac * 100).toInt().coerceAtMost(100)}%", style = MaterialTheme.typography.titleSmall.tabular)
        }
        Spacer(Modifier.size(6.dp))
        com.dyk.rattle.ui.kit.Meter(frac, warnAt = 2f, color = LocalSemantic.current.income)
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${Money.format(g.saved, cur)} of ${Money.format(g.target, cur)}" + when {
                    g.saved >= g.target -> " · reached"
                    per != null && dl != null -> " · ${Money.format(per, cur)}/month until ${dl.month.name.take(3).lowercase().replaceFirstChar { it.uppercase() }} ${dl.year}"
                    else -> ""
                },
                style = MaterialTheme.typography.bodySmall.tabular, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f),
            )
            if (g.saved < g.target) TextButton(onClick = onAdd) { Text("Add money") }
        }
    }
}

@Composable
private fun GoalDialog(g: com.dyk.rattle.data.Goal, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(g.name) }
    var target by remember { mutableStateOf(if (g.target > 0) Money.plain(g.target) else "") }
    var saved by remember { mutableStateOf(if (g.saved > 0) Money.plain(g.saved) else "") }
    var deadline by remember { mutableStateOf(if (g.deadline > 0) LocalDate.ofEpochDay(g.deadline).toString() else "") }
    var confirmDelete by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val t = Calc.paise(target)
    val sv = if (saved.isBlank()) 0L else Calc.paise(saved)
    val dl = if (deadline.isBlank()) 0L else runCatching { LocalDate.parse(deadline.trim()).toEpochDay() }.getOrNull()
    val ok = name.isNotBlank() && t != null && sv != null && dl != null
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (g.id > 0) "Edit goal" else "New savings goal") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Space.s)) {
                OutlinedTextField(name, { name = it.take(30) }, label = { Text("Goal") }, placeholder = { Text("e.g. Goa trip") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next))
                Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    OutlinedTextField(target, { target = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(12) }, label = { Text("Target") }, singleLine = true,
                        isError = target.isNotBlank() && t == null, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next))
                    OutlinedTextField(saved, { saved = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(12) }, label = { Text("Saved so far") }, singleLine = true,
                        isError = saved.isNotBlank() && sv == null, modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next))
                }
                OutlinedTextField(deadline, { deadline = it.take(10) }, label = { Text("By (YYYY-MM-DD, optional)") }, singleLine = true,
                    isError = deadline.isNotBlank() && dl == null, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                    supportingText = { if (deadline.isNotBlank() && dl == null) Text("Use a date like 2027-03-01") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done))
                if (g.id > 0) TextButton(onClick = { confirmDelete = true }) { Text("Delete goal", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = ok, onClick = {
                scope.launch { withContext(Dispatchers.IO) { Repo.saveGoal(g.copy(name = name, target = t!!, saved = sv!!, deadline = dl!!)) }; onDismiss() }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
    if (confirmDelete) ConfirmDialog("Delete ${g.name}?", "Removes the goal from your phone and PC. Your expenses don't change.", "Delete",
        onConfirm = { scope.launch { withContext(Dispatchers.IO) { Repo.deleteGoal(g) }; onDismiss() } }, onDismiss = { confirmDelete = false })
}

@Composable
private fun AddToGoalDialog(g: com.dyk.rattle.data.Goal, cur: String, onDismiss: () -> Unit, snack: (String) -> Unit) {
    var amount by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val a = Calc.paise(amount)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to ${g.name}") },
        text = {
            OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(12) }, label = { Text("Amount") }, prefix = { Text(cur) },
                singleLine = true, isError = amount.isNotBlank() && a == null, shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done))
        },
        confirmButton = {
            TextButton(enabled = a != null, onClick = {
                scope.launch {
                    withContext(Dispatchers.IO) { Repo.saveGoal(g.copy(saved = g.saved + a!!)) }
                    snack(if (g.saved + a!! >= g.target) "Goal reached: ${g.name}" else "Added ${Money.format(a, cur)} to ${g.name}")
                    onDismiss()
                }
            }) { Text("Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
