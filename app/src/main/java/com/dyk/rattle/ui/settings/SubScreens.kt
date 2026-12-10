package com.dyk.rattle.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dyk.rattle.BuildConfig
import com.dyk.rattle.core.Calc
import com.dyk.rattle.core.Categories
import com.dyk.rattle.core.Money
import com.dyk.rattle.core.Periods
import com.dyk.rattle.data.Category
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.data.Repo
import com.dyk.rattle.data.Wallet
import com.dyk.rattle.data.WalletType
import com.dyk.rattle.ui.kit.CategoryBadge
import com.dyk.rattle.ui.kit.ConfirmDialog
import com.dyk.rattle.ui.kit.Group
import com.dyk.rattle.ui.kit.PrimaryButton
import com.dyk.rattle.ui.kit.SecondaryButton
import com.dyk.rattle.ui.kit.SwitchRow
import com.dyk.rattle.ui.kit.walletIcon
import com.dyk.rattle.ui.theme.Space
import com.dyk.rattle.ui.theme.tabular
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Page with a back arrow and title, used by every Settings sub-screen. */
@Composable
fun SubPage(title: String, onBack: () -> Unit, bottomBar: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).windowInsetsPadding(WindowInsets.statusBars)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = Space.xs, vertical = Space.xs), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack, Modifier.semantics { contentDescription = "Back" }) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, null) }
            Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.semantics { heading() })
        }
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(bottom = Space.xl), content = content)
        if (bottomBar != null) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Box(Modifier.fillMaxWidth().padding(horizontal = Space.l, vertical = Space.m)) { bottomBar() }
        }
        Spacer(Modifier.windowInsetsPadding(WindowInsets.navigationBars).imePadding())
    }
}

@Composable
internal fun Hint(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(horizontal = Space.page + 4.dp, vertical = Space.s))

// ===================================================================== wallets

@Composable
fun WalletsScreen(onBack: () -> Unit) {
    val wallets by remember { Repo.live { wallets() } }.collectAsState(initial = emptyList())
    val balances by remember { Repo.live { balances() } }.collectAsState(initial = emptyMap())
    val cur = Prefs.state.collectAsState().value.currency
    var editing by remember { mutableStateOf<Wallet?>(null) }
    SubPage("Wallets", onBack) {
        Hint("Where money is paid from. Balances = opening balance + income − spending ± transfers. The default wallet is picked first in Quick entry.")
        Group {
            wallets.forEachIndexed { i, w ->
                if (i > 0) Divider()
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable { editing = w }.padding(horizontal = Space.l, vertical = Space.m),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(walletIcon(w.type), null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.width(Space.l))
                    Column(Modifier.weight(1f)) {
                        Text(w.name, style = MaterialTheme.typography.bodyLarge)
                        Text(WalletType.label(w.type) + if (w.isDefault) " · Default" else "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val b = balances[w.id] ?: 0L
                    Text(Money.format(b, cur), style = MaterialTheme.typography.bodyLarge.tabular,
                        color = if (b < 0) com.dyk.rattle.ui.theme.LocalSemantic.current.overspend else MaterialTheme.colorScheme.onSurface)
                }
            }
        }
        Spacer(Modifier.size(Space.l))
        SecondaryButton("Add wallet", { editing = Wallet(name = "", type = WalletType.BANK) }, Modifier.padding(horizontal = Space.l).fillMaxWidth(), icon = Icons.Rounded.Add)
    }
    editing?.let { w -> WalletDialog(w, canRemove = w.id > 0 && !w.isDefault, onDismiss = { editing = null }) }
}

@Composable
private fun WalletDialog(w: Wallet, canRemove: Boolean, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(w.name) }
    var type by remember { mutableStateOf(w.type) }
    var isDefault by remember { mutableStateOf(w.isDefault) }
    var opening by remember { mutableStateOf(if (w.opening != 0L) Money.plain(w.opening) else "") }
    var confirmRemove by remember { mutableStateOf(false) }
    val openingPaise = if (opening.isBlank()) 0L else Calc.paise(opening)
    val scope = rememberCoroutineScope()
    val error = name.isNotEmpty() && name.isBlank()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (w.id > 0) "Edit wallet" else "New wallet") },
        text = {
            Column {
                OutlinedTextField(name, { name = it.take(30) }, label = { Text("Name") }, singleLine = true, isError = error, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words), shape = MaterialTheme.shapes.medium)
                Spacer(Modifier.size(Space.m))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    WalletType.ALL.forEachIndexed { i, t ->
                        SegmentedButton(type == t, { type = t }, SegmentedButtonDefaults.itemShape(i, WalletType.ALL.size), label = { Text(WalletType.label(t).substringBefore(' '), maxLines = 1) })
                    }
                }
                Spacer(Modifier.size(Space.m))
                OutlinedTextField(opening, { opening = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(12) }, label = { Text("Balance when added (optional)") },
                    singleLine = true, isError = opening.isNotBlank() && openingPaise == null, modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal))
                if (!w.isDefault) SwitchRow("Use as default", isDefault, { isDefault = it })
                if (canRemove) TextButton(onClick = { confirmRemove = true }) { Text("Remove wallet", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank() && openingPaise != null, onClick = {
                scope.launch { withContext(Dispatchers.IO) { Repo.saveWallet(w.copy(name = name, type = type, isDefault = isDefault || w.isDefault, opening = openingPaise ?: 0)) }; onDismiss() }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
    if (confirmRemove) ConfirmDialog("Remove ${w.name}?", "If it has entries it's hidden instead, so your history stays correct.", "Remove",
        onConfirm = { scope.launch { withContext(Dispatchers.IO) { Repo.removeWallet(w) }; onDismiss() } }, onDismiss = { confirmRemove = false })
}

// ===================================================================== categories

@Composable
fun CategoriesScreen(onBack: () -> Unit) {
    val cats by remember { Repo.live { categories(includeHidden = true) } }.collectAsState(initial = emptyList())
    var editing by remember { mutableStateOf<Category?>(null) }
    var adding by remember { mutableStateOf(false) }
    SubPage("Categories", onBack) {
        Hint("Hidden categories stay on past entries but aren't offered when adding.")
        Group {
            cats.forEachIndexed { i, c ->
                if (i > 0) Divider()
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).clickable { editing = c }.padding(horizontal = Space.l, vertical = Space.s),
                    verticalAlignment = Alignment.CenterVertically) {
                    CategoryBadge(c.icon, c.color, 36.dp)
                    Spacer(Modifier.width(Space.l))
                    Column(Modifier.weight(1f)) {
                        Text(c.label, style = MaterialTheme.typography.bodyLarge, color = if (c.hidden) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                        if (c.hidden || !c.builtIn) Text(listOfNotNull(if (!c.builtIn) "Custom" else null, if (c.hidden) "Hidden" else null).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Spacer(Modifier.size(Space.l))
        SecondaryButton("Add category", { adding = true }, Modifier.padding(horizontal = Space.l).fillMaxWidth(), icon = Icons.Rounded.Add)
    }
    editing?.let { c -> CategoryDialog(c, onDismiss = { editing = null }) }
    if (adding) CategoryDialog(null, onDismiss = { adding = false })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryDialog(c: Category?, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(c?.label ?: "") }
    var color by remember { mutableStateOf(c?.color ?: Categories.PALETTE.first()) }
    var hidden by remember { mutableStateOf(c?.hidden ?: false) }
    var confirmRemove by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val colors = (listOfNotNull(c?.color) + Categories.BUILT_IN.map { it.color } + Categories.PALETTE).distinct()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (c == null) "New category" else "Edit category") },
        text = {
            Column {
                OutlinedTextField(name, { name = it.take(24) }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words), shape = MaterialTheme.shapes.medium)
                Spacer(Modifier.size(Space.m))
                Text("Colour", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.size(Space.s))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                    colors.forEach { k ->
                        Box(Modifier.size(40.dp).clip(CircleShape).background(Color(k))
                            .border(if (k == color) 3.dp else 0.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                            .clickable { color = k }.semantics { contentDescription = "Colour" + if (k == color) ", selected" else "" },
                            contentAlignment = Alignment.Center) { if (k == color) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(18.dp)) }
                    }
                }
                if (c != null) SwitchRow("Hide from Quick entry", hidden, { hidden = it })
                if (c != null && !c.builtIn) TextButton(onClick = { confirmRemove = true }) { Text("Remove category", color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = {
                scope.launch {
                    withContext(Dispatchers.IO) { if (c == null) Repo.addCategory(name, color) else Repo.updateCategory(c.copy(label = name, color = color, hidden = hidden)) }
                    onDismiss()
                }
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
    if (confirmRemove && c != null) ConfirmDialog("Remove ${c.label}?", "If entries use it, it's hidden instead so they keep their category.", "Remove",
        onConfirm = { scope.launch { withContext(Dispatchers.IO) { Repo.removeCategory(c) }; onDismiss() } }, onDismiss = { confirmRemove = false })
}

// ===================================================================== budgets

@Composable
fun BudgetsScreen(onBack: () -> Unit) {
    val cur = Prefs.state.collectAsState().value.currency
    val cats by remember { Repo.live { categories() } }.collectAsState(initial = emptyList())
    val saved by remember { Repo.live { budgets() } }.collectAsState(initial = null)
    val spent by remember { Repo.live { byCategory(Periods.thisMonth()).toMap() to sum(Periods.thisMonth()) } }.collectAsState(initial = emptyMap<String, Long>() to 0L)
    val edits = remember { mutableStateMapOf<String, String>() }
    val scope = rememberCoroutineScope()
    var loaded by remember { mutableStateOf(false) }
    var savedNote by remember { mutableStateOf(false) }
    LaunchedEffect(saved) {
        if (saved != null && !loaded) { saved!!.forEach { (k, v) -> edits[k] = Money.plain(v) }; loaded = true }
    }
    fun invalid(k: String) = edits[k].orEmpty().isNotBlank() && Calc.paise(edits[k]) == null

    val anyInvalid = edits.keys.any { invalid(it) }
    SubPage("Budgets", onBack, bottomBar = {
        PrimaryButton(if (savedNote) "Saved" else if (anyInvalid) "Fix the highlighted amounts" else "Save budgets", {
            scope.launch {
                withContext(Dispatchers.IO) { (cats.map { it.key } + "").forEach { k -> Repo.setBudget(k, Calc.paise(edits[k])) } }
                savedNote = true
            }
        }, Modifier.fillMaxWidth(), enabled = !anyInvalid, icon = if (savedNote) Icons.Rounded.Check else null)
    }) {
        Hint("Monthly limits. Leave a field empty for no limit. Home and Insights show what's left.")
        Group("Overall") {
            BudgetField("Every month", "", edits, spent.second, cur, invalid(""))
        }
        Group("Per category") {
            cats.forEachIndexed { i, c ->
                if (i > 0) Divider()
                BudgetField(c.label, c.key, edits, spent.first[c.key] ?: 0, cur, invalid(c.key), c)
            }
        }
    }
    LaunchedEffect(edits.toMap()) { savedNote = false }
}

@Composable
private fun BudgetField(label: String, key: String, edits: MutableMap<String, String>, spent: Long, cur: String, error: Boolean, c: Category? = null) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Space.l, vertical = Space.s), verticalAlignment = Alignment.CenterVertically) {
        if (c != null) { CategoryBadge(c.icon, c.color, 32.dp); Spacer(Modifier.width(Space.m)) }
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            Text("Spent ${Money.format(spent, cur)} this month", style = MaterialTheme.typography.bodySmall.tabular, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        OutlinedTextField(
            value = edits[key].orEmpty(), onValueChange = { v -> edits[key] = v.filter { it.isDigit() || it == '.' || it == ',' }.take(10) },
            placeholder = { Text("No limit") }, prefix = { Text(cur) }, singleLine = true, isError = error,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
            modifier = Modifier.width(140.dp), shape = MaterialTheme.shapes.medium, textStyle = MaterialTheme.typography.bodyLarge.tabular,
        )
    }
}

// ===================================================================== about

@Composable
fun AboutScreen(onBack: () -> Unit) {
    SubPage("About", onBack) {
        Column(Modifier.padding(horizontal = Space.page)) {
            Text("Rattle", style = MaterialTheme.typography.headlineMedium)
            Text("Version ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.size(Space.l))
            Text("Developed by Yeshwanth Kumar Domala (DYK). © 2026. All rights reserved.", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.size(Space.xl))
            Text("Privacy", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(Space.s))
            listOf(
                "Your ledger is stored only on this phone.",
                "Bank SMS and payment-app alerts are read only if you turn them on, and only to find payments. Other messages are ignored and never stored.",
                "Your entries leave the phone only if you connect your own Google Sheet.",
                "Update checks contact GitHub and send no personal data.",
                "No ads, no tracking, no account.",
            ).forEach { Text("•  $it", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(vertical = 3.dp)) }
            Spacer(Modifier.size(Space.s))
            val uri = androidx.compose.ui.platform.LocalUriHandler.current
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(Space.s)) {
                listOf("Privacy policy" to "https://yeshwanthkumardomala.github.io/RattleApp/privacy.html",
                    "Terms of use" to "https://yeshwanthkumardomala.github.io/RattleApp/terms.html",
                    "License" to "https://github.com/yeshwanthkumardomala/RattleApp/blob/main/LICENSE").forEach { (label, url) ->
                    androidx.compose.material3.TextButton(onClick = { runCatching { uri.openUri(url) } }) { Text(label) }
                }
            }
            Spacer(Modifier.size(Space.l))
            Text("Typeface: IBM Plex Sans (SIL Open Font License). Wake word: openWakeWord models (CC BY-NC-SA 4.0) on LiteRT.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        UpdatesGroup()
    }
}

@Suppress("unused")
@Composable
private fun SectionDivider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
