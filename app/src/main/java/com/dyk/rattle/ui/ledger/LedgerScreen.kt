package com.dyk.rattle.ui.ledger

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.dyk.rattle.core.Money
import com.dyk.rattle.core.Periods
import com.dyk.rattle.data.Expense
import com.dyk.rattle.data.Kind
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.data.Repo
import com.dyk.rattle.ui.AppActions
import com.dyk.rattle.ui.kit.EmptyState
import com.dyk.rattle.ui.kit.Pill
import com.dyk.rattle.ui.kit.categoryIcon
import com.dyk.rattle.ui.kit.walletIcon
import com.dyk.rattle.ui.theme.LocalSemantic
import com.dyk.rattle.ui.theme.Space
import com.dyk.rattle.ui.theme.tabular
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth

@Composable
fun LedgerScreen(pad: PaddingValues, app: AppActions) {
    val settings by Prefs.state.collectAsState()
    var monthIndex by rememberSaveable { mutableStateOf(0) } // 0 = this month, -1 = last month...
    var query by rememberSaveable { mutableStateOf("") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var catFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var walletFilter by rememberSaveable { mutableStateOf<Long?>(null) }
    // Together: whose entries to show. ME = only yours (normal), ALL = everyone merged, or one person's name.
    var who by rememberSaveable { mutableStateOf(ME) }
    val ym = YearMonth.now(Periods.zone).plusMonths(monthIndex.toLong())

    val filter = Repo.Filter(range = if (query.isBlank()) Periods.month(ym) else null, text = query, category = catFilter, walletId = walletFilter, kind = null)
    val filterFlow = remember { MutableStateFlow(filter) }
    filterFlow.value = filter
    val data by remember {
        combine(Repo.changes, filterFlow) { _, f -> f }.map { f ->
            Triple(Repo.expenses(f), Repo.categoryMap(), Repo.wallets(true).associateBy { it.id })
        }.flowOn(Dispatchers.IO)
    }.collectAsState(initial = null)
    val together = settings.personName.isNotBlank()
    val people by remember { Repo.live { partnerPeople() } }.collectAsState(initial = emptyList())
    if (!together && who != ME) who = ME
    val theirs by remember {
        combine(Repo.changes, filterFlow) { _, f -> f }.map { f -> Repo.partnerIn(f.range, f.text) }.flowOn(Dispatchers.IO)
    }.collectAsState(initial = emptyList())
    val cats by remember { Repo.live { categories() } }.collectAsState(initial = emptyList())
    val wallets by remember { Repo.live { wallets() } }.collectAsState(initial = emptyList())
    val scope = rememberCoroutineScope()
    val cur = settings.currency

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        // ---- top bar: month switcher or search
        Box(Modifier.fillMaxWidth().padding(horizontal = Space.s, vertical = Space.s)) {
            if (searching) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true, placeholder = { Text("Search notes, categories, amounts") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null) },
                    trailingIcon = { IconButton(onClick = { query = ""; searching = false }, Modifier.semantics { contentDescription = "Close search" }) { Icon(Icons.Rounded.Close, null) } },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = Space.s), shape = MaterialTheme.shapes.medium,
                )
            } else Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { monthIndex-- }, Modifier.semantics { contentDescription = "Previous month" }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, null) }
                Text(Periods.monthLabel(ym), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                IconButton(onClick = { monthIndex++ }, enabled = monthIndex < 0, modifier = Modifier.semantics { contentDescription = "Next month" }) { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null) }
                IconButton(onClick = { searching = true }, Modifier.semantics { contentDescription = "Search" }) { Icon(Icons.Rounded.Search, null) }
            }
        }

        // ---- filters
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = Space.page), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            var catMenu by remember { mutableStateOf(false) }
            var walletMenu by remember { mutableStateOf(false) }
            Box {
                val c = cats.firstOrNull { it.key == catFilter }
                Pill(c?.label ?: "All categories", catFilter != null, { catMenu = true }, leading = c?.let { categoryIcon(it.icon) })
                DropdownMenu(catMenu, { catMenu = false }) {
                    DropdownMenuItem(text = { Text("All categories") }, onClick = { catFilter = null; catMenu = false })
                    cats.forEach { k -> DropdownMenuItem(text = { Text(k.label) }, leadingIcon = { Icon(categoryIcon(k.icon), null) }, onClick = { catFilter = k.key; catMenu = false }) }
                }
            }
            if (wallets.size > 1) Box {
                val w = wallets.firstOrNull { it.id == walletFilter }
                Pill(w?.name ?: "All wallets", walletFilter != null, { walletMenu = true }, leading = w?.let { walletIcon(it.type) })
                DropdownMenu(walletMenu, { walletMenu = false }) {
                    DropdownMenuItem(text = { Text("All wallets") }, onClick = { walletFilter = null; walletMenu = false })
                    wallets.forEach { k -> DropdownMenuItem(text = { Text(k.name) }, leadingIcon = { Icon(walletIcon(k.type), null) }, onClick = { walletFilter = k.id; walletMenu = false }) }
                }
            }
            if (together && people.isNotEmpty()) {
                var whoMenu by remember { mutableStateOf(false) }
                Box {
                    Pill(when (who) { ME -> "Me"; ALL -> "Everyone"; else -> who }, who != ME, { whoMenu = true })
                    DropdownMenu(whoMenu, { whoMenu = false }) {
                        DropdownMenuItem(text = { Text("Me (${settings.personName})") }, onClick = { who = ME; whoMenu = false })
                        people.forEach { p -> DropdownMenuItem(text = { Text(p) }, onClick = { who = p; whoMenu = false }) }
                        DropdownMenuItem(text = { Text("Everyone") }, onClick = { who = ALL; whoMenu = false })
                    }
                }
            }
            if (catFilter != null || walletFilter != null) Pill("Clear", false, { catFilter = null; walletFilter = null }, leading = Icons.Rounded.Close)
        }

        val list = if (who == ME || who == ALL) data?.first.orEmpty() else emptyList()
        val catLabel = catFilter?.let { k -> cats.firstOrNull { it.key == k }?.label }
        val other = when {
            who == ME || walletFilter != null -> emptyList()
            else -> theirs.filter { (who == ALL || it.person == who) && (catLabel == null || it.category.equals(catLabel, true)) }
        }
        val mineSpent = list.filter { it.kind == Kind.EXPENSE }.sumOf { it.amount }
        val otherSpent = other.filter { it.kind == Kind.EXPENSE }.sumOf { it.amount }
        val spent = mineSpent + otherSpent
        val income = list.filter { it.kind == Kind.INCOME }.sumOf { it.amount }
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.page, vertical = Space.m), verticalAlignment = Alignment.CenterVertically) {
            Text(if (query.isBlank()) "Spent" else "${list.size} results", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.size(Space.s))
            Text(Money.format(spent, cur), style = MaterialTheme.typography.titleMedium.tabular, modifier = Modifier.weight(1f))
            if (who == ALL && otherSpent > 0) Text("You ${Money.format(mineSpent, cur)} · Others ${Money.format(otherSpent, cur)}", style = MaterialTheme.typography.bodySmall.tabular,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            else if (income > 0) Text("Income " + Money.format(income, cur), style = MaterialTheme.typography.bodyMedium.tabular, color = LocalSemantic.current.income)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        when {
            data == null -> Unit
            list.isEmpty() && other.isEmpty() && (query.isNotBlank() || catFilter != null || walletFilter != null) ->
                EmptyState(Icons.Rounded.SearchOff, "Nothing matches", "Try another word or clear the filters.", action = "Clear filters",
                    onAction = { query = ""; catFilter = null; walletFilter = null })
            list.isEmpty() && other.isEmpty() -> EmptyState(Icons.AutoMirrored.Rounded.ReceiptLong, "No entries in ${Periods.monthLabel(ym)}", "Entries you add will show up here, newest first.")
            else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = pad.calculateBottomPadding() + 88.dp)) {
                // your entries and (Together) the others' merged by time; theirs are labelled and read-only
                val merged: List<Any> = (list + other).sortedByDescending { if (it is com.dyk.rattle.data.Expense) it.ts else (it as Repo.PartnerRow).ts }
                fun tsOf(x: Any) = if (x is com.dyk.rattle.data.Expense) x.ts else (x as Repo.PartnerRow).ts
                fun spendOf(x: Any) = if (x is com.dyk.rattle.data.Expense) (if (x.kind == Kind.EXPENSE) x.amount else 0) else (x as Repo.PartnerRow).let { if (it.kind == Kind.EXPENSE) it.amount else 0 }
                val groups = merged.groupBy { Periods.date(tsOf(it)) }
                groups.forEach { (day, rows) ->
                    item(key = "h$day") {
                        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background).padding(horizontal = Space.page, vertical = Space.s)) {
                            Text(Periods.dayLabel(tsOf(rows.first())), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                            Text(Money.format(rows.sumOf { spendOf(it) }, cur), style = MaterialTheme.typography.labelLarge.tabular,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    items(rows, key = { if (it is com.dyk.rattle.data.Expense) "${it.id}-${it.updatedAt}" else "p-" + (it as Repo.PartnerRow).uuid }) { x ->
                        if (x is com.dyk.rattle.data.Expense) {
                            SwipeRow(x, onDelete = { scope.launch { val d = withContext(Dispatchers.IO) { Repo.delete(x) }; app.deleted(d) } }) {
                                ExpenseRow(x, data!!.second, data!!.third, cur, onClick = { app.open(x) }, showDay = query.isNotBlank(),
                                    modifier = Modifier.background(MaterialTheme.colorScheme.background))
                            }
                        } else PartnerEntryRow(x as Repo.PartnerRow, cur)
                    }
                }
            }
        }
    }
}

private const val ME = "\u0000me"
private const val ALL = "\u0000all"

/** Someone else's entry (Together): labelled with their name, read-only. */
@Composable
private fun PartnerEntryRow(r: Repo.PartnerRow, cur: String) {
    Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)).padding(horizontal = Space.page, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).background(MaterialTheme.colorScheme.secondaryContainer, androidx.compose.foundation.shape.CircleShape), contentAlignment = Alignment.Center) {
            Text(r.person.take(1).uppercase(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Spacer(Modifier.size(Space.m))
        Column(Modifier.weight(1f)) {
            Text(r.note.ifBlank { r.category.ifBlank { "Entry" } }, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            Text(listOf(r.person, r.category.takeIf { r.note.isNotBlank() }.orEmpty(), Periods.time(r.ts)).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Text((if (r.kind == Kind.INCOME) "+" else "") + Money.format(r.amount, cur), style = MaterialTheme.typography.bodyLarge.tabular)
    }
}

/** Swipe left to delete (with Undo in a snackbar). */
@Composable
private fun SwipeRow(e: Expense, onDelete: () -> Unit, content: @Composable () -> Unit) {
    val state = rememberSwipeToDismissBoxState(confirmValueChange = { v ->
        if (v == SwipeToDismissBoxValue.EndToStart) { onDelete(); true } else false
    })
    SwipeToDismissBox(
        state = state,
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            val scale by animateFloatAsState(if (state.targetValue == SwipeToDismissBoxValue.EndToStart) 1.1f else 0.9f, label = "del")
            Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(horizontal = Space.page), contentAlignment = Alignment.CenterEnd) {
                Icon(Icons.Rounded.Delete, "Delete", tint = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.scale(scale))
            }
        },
    ) { content() }
}
