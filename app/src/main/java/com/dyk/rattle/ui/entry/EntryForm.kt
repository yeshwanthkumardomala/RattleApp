package com.dyk.rattle.ui.entry

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dyk.rattle.core.Calc
import com.dyk.rattle.core.Categories
import com.dyk.rattle.core.Money
import com.dyk.rattle.core.Periods
import com.dyk.rattle.core.QuickParse
import com.dyk.rattle.data.Expense
import com.dyk.rattle.data.Kind
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.data.Receipts
import com.dyk.rattle.data.Repo
import com.dyk.rattle.data.Source
import com.dyk.rattle.ui.kit.ConfirmDialog
import com.dyk.rattle.ui.kit.Pill
import com.dyk.rattle.ui.kit.PrimaryButton
import com.dyk.rattle.ui.kit.categoryIcon
import com.dyk.rattle.ui.kit.walletIcon
import com.dyk.rattle.ui.theme.Space
import com.dyk.rattle.ui.theme.tabular
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * The one add/edit form, used by the in-app sheet and by the Quick Entry popup (shake / tile / shortcut / share).
 * Amount accepts sums (50+20). The category follows the note until the user picks one.
 * Extras (date, trip, split, receipt) are folded behind small chips so the form stays short.
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun EntryForm(
    initial: Expense?,
    source: String,
    onDone: (saved: Expense?, deleted: Expense?) -> Unit,
    onClose: () -> Unit,
    headerExtra: (@Composable () -> Unit)? = null,
    prefillAmount: Long? = null,
    prefillNote: String? = null,
    prefillCategory: String? = null,
    prefillReceipt: Uri? = null,
    startVoice: Boolean = false,
    startScan: Boolean = false,
    /** One-row categories: used by the Quick entry popup to stay short above the keyboard. */
    compact: Boolean = false,
) {
    val ctx = LocalContext.current
    val settings by Prefs.state.collectAsState()
    val categories by remember { Repo.live { categories() } }.collectAsState(initial = emptyList())
    val wallets by remember { Repo.live { wallets() } }.collectAsState(initial = emptyList())
    val trips by remember { Repo.live { trips().map { it.first } } }.collectAsState(initial = emptyList())
    val people by remember { Repo.live { people() } }.collectAsState(initial = emptyList())
    val favourites by remember { Repo.live { favourites() } }.collectAsState(initial = emptyList())
    var removeFav by remember { mutableStateOf<com.dyk.rattle.data.Favourite?>(null) }
    val scope = rememberCoroutineScope()
    val editing = initial != null && initial.id > 0
    val cs = MaterialTheme.colorScheme

    var kind by remember { mutableStateOf(initial?.kind ?: Kind.EXPENSE) }
    var amountText by remember { mutableStateOf(initial?.let { Money.plain(it.amount) } ?: prefillAmount?.let { Money.plain(it) } ?: "") }
    var note by remember { mutableStateOf(initial?.note ?: prefillNote ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: prefillCategory ?: Categories.guess(prefillNote) ?: "OTHER") }
    var categoryPicked by remember { mutableStateOf(initial != null || prefillCategory != null) }
    var walletId by remember { mutableLongStateOf(initial?.walletId ?: settings.lastWallet) }
    var toWalletId by remember { mutableLongStateOf(initial?.toWalletId ?: 0L) }
    var ts by remember { mutableLongStateOf(initial?.ts ?: System.currentTimeMillis()) }
    var trip by remember { mutableStateOf(initial?.trip ?: "") }
    var receipt by remember { mutableStateOf(initial?.receipt) }
    val splitWith = remember { mutableStateListOf<String>() }
    var splitInput by remember { mutableStateOf("") }
    var open by remember { mutableStateOf<String?>(null) }   // which detail panel is open: trip | split | receipt
    var showError by remember { mutableStateOf(false) }
    var askDelete by remember { mutableStateOf(false) }
    var pickDate by remember { mutableStateOf(false) }
    var newCategory by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    var scanning by remember { mutableStateOf(false) }
    var scanMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(wallets) {
        if (wallets.isNotEmpty() && wallets.none { it.id == walletId }) walletId = wallets.firstOrNull { it.isDefault }?.id ?: wallets.first().id
        if (wallets.size > 1 && (toWalletId == 0L || toWalletId == walletId)) toWalletId = wallets.firstOrNull { it.id != walletId }?.id ?: 0L
    }
    LaunchedEffect(initial?.uuid) {
        if (editing && initial!!.uuid.isNotEmpty()) {
            val s = withContext(Dispatchers.IO) { Repo.splitsFor(initial.uuid).filter { !it.settled } }
            splitWith.clear(); splitWith.addAll(s.map { it.person })
        }
    }

    val amount = Calc.paise(amountText)
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    // ---- receipt: camera, gallery and on-device text scan
    fun useReceipt(uri: Uri, fill: Boolean) {
        scanning = true; scanMsg = null
        scope.launch {
            val stored = withContext(Dispatchers.IO) { Receipts.store(ctx, uri) }
            if (stored != null) { if (receipt != initial?.receipt) Receipts.delete(ctx, receipt); receipt = stored }
            if (fill) {
                val r = Receipts.scan(ctx, uri)
                r.onSuccess { (info, _) ->
                    if (info.totalPaise != null && amountText.isBlank()) amountText = Money.plain(info.totalPaise!!)
                    if (!info.merchant.isNullOrBlank() && note.isBlank()) note = info.merchant!!
                    if (!categoryPicked) info.category?.let { g -> if (categories.any { it.key == g }) category = g }
                    scanMsg = if (info.totalPaise != null) "Read total ${Money.format(info.totalPaise!!, settings.currency)} from the receipt" else "Couldn't find a total. Enter it above."
                }.onFailure { scanMsg = it.message }
            }
            scanning = false
        }
    }
    var cameraTarget by remember { mutableStateOf<Uri?>(null) }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok -> if (ok) cameraTarget?.let { useReceipt(it, true) } }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> uri?.let { useReceipt(it, true) } }
    LaunchedEffect(prefillReceipt) { prefillReceipt?.let { open = "receipt"; useReceipt(it, true) } }

    // ---- voice: "120 lunch at Saravana"
    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { res ->
        val said = res.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        QuickParse.parse(said)?.let { q ->
            amountText = Money.plain(q.amountPaise)
            if (q.note.isNotBlank()) note = q.note
            if (!categoryPicked) q.category?.let { g -> if (categories.any { it.key == g }) category = g }
        } ?: run { if (!said.isNullOrBlank()) { note = said; scanMsg = "Heard \"$said\" but no amount. Type it above." } }
    }
    fun listen() {
        try {
            voice.launch(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                .putExtra(RecognizerIntent.EXTRA_PROMPT, "Say the amount and what for, like \"120 lunch\""))
        } catch (_: Exception) { scanMsg = "Voice typing isn't available on this phone." }
    }
    LaunchedEffect(Unit) {
        when {
            startVoice -> listen()
            startScan -> { open = "receipt"; cameraTarget = Receipts.cameraUri(ctx); camera.launch(cameraTarget!!) }
            !editing && prefillReceipt == null -> { focus.requestFocus(); keyboard?.show() }
        }
    }

    val shares: List<Pair<String, Long>> = if (kind == Kind.EXPENSE && splitWith.isNotEmpty() && amount != null) {
        val each = amount / (splitWith.size + 1)
        splitWith.map { it to each }
    } else emptyList()

    fun save() {
        if (amount == null) { showError = true; focus.requestFocus(); return }
        if (kind == Kind.TRANSFER && (toWalletId == 0L || toWalletId == walletId)) { scanMsg = "Pick a different wallet to move the money to."; return }
        if (saving) return
        saving = true
        val e = Expense(
            id = initial?.id ?: 0, uuid = initial?.uuid ?: "", amount = amount,
            category = if (kind == Kind.TRANSFER) "TRANSFER" else category,
            walletId = walletId, note = note.trim(), ts = ts, source = initial?.source ?: source, kind = kind,
            createdAt = initial?.createdAt ?: 0, receipt = receipt, trip = trip.trim(), toWalletId = if (kind == Kind.TRANSFER) toWalletId else 0,
        )
        scope.launch {
            val saved = withContext(Dispatchers.IO) {
                val s = Repo.save(e)
                if (initial?.receipt != null && initial.receipt != receipt) Receipts.delete(ctx, initial.receipt)
                if (kind == Kind.EXPENSE) Repo.setSplits(s.uuid, shares, note.trim().ifBlank { "Shared expense" }, ts)
                else Repo.setSplits(s.uuid, emptyList(), "", ts)
                s
            }
            Prefs.edit { putLong("last_wallet", walletId) }
            onDone(saved, null)
        }
    }

    Column(Modifier.fillMaxWidth().imePadding()) {
        // ---------------- fixed header
        Column(Modifier.padding(horizontal = Space.page)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (if (editing) "Edit " else "Add ") + when (kind) { Kind.INCOME -> "income"; Kind.TRANSFER -> "transfer"; else -> "expense" },
                    style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onClose, modifier = Modifier.semantics { contentDescription = "Close" }) { Icon(Icons.Rounded.Close, null) }
            }
            headerExtra?.invoke()
        }

        // ---------------- scrolling fields
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(horizontal = Space.page).padding(top = Space.m, bottom = Space.s)) {
            // one-tap favourites (new entries only): tap saves, long-press removes
            if (!editing && favourites.isNotEmpty()) {
                Row(Modifier.horizontalScroll(rememberScrollState()).padding(bottom = Space.m), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    favourites.forEach { f ->
                        val c = categories.firstOrNull { it.key == f.category }
                        FavPill("${f.label} ${Money.format(f.amount, settings.currency)}", c?.icon ?: "other", c?.color ?: 0xFF7A7468,
                            onClick = {
                                if (!saving) { saving = true
                                    scope.launch {
                                        val s = withContext(Dispatchers.IO) { Repo.save(Expense(amount = f.amount, category = f.category, walletId = if (f.walletId > 0) f.walletId else walletId,
                                            note = f.label, ts = System.currentTimeMillis(), source = source)) }
                                        onDone(s, null)
                                    }
                                }
                            }, onLongClick = { removeFav = f })
                    }
                }
            }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(Kind.EXPENSE to "Expense", Kind.INCOME to "Income", Kind.TRANSFER to "Transfer").forEachIndexed { i, (k, label) ->
                    SegmentedButton(selected = kind == k, onClick = { kind = k }, shape = SegmentedButtonDefaults.itemShape(i, 3), label = { Text(label, maxLines = 1) })
                }
            }
            Spacer(Modifier.size(Space.l))

            // amount + voice + scan
            Row(
                Modifier.fillMaxWidth()
                    .border(if (showError && amount == null) 2.dp else 1.dp, if (showError && amount == null) cs.error else cs.outline, MaterialTheme.shapes.medium)
                    .padding(start = Space.l, end = Space.xs, top = Space.s, bottom = Space.s),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(settings.currency.trim(), style = MaterialTheme.typography.displaySmall, color = cs.onSurfaceVariant)
                Spacer(Modifier.width(Space.s))
                BasicTextField(
                    value = amountText,
                    onValueChange = { v -> amountText = v.filter { it.isDigit() || it in ".,+-*/x×" }.take(24); if (showError) showError = Calc.paise(amountText) == null },
                    textStyle = MaterialTheme.typography.displaySmall.tabular.copy(color = cs.onSurface),
                    cursorBrush = SolidColor(cs.primary),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
                    modifier = Modifier.weight(1f).focusRequester(focus).semantics { contentDescription = "Amount" },
                    decorationBox = { inner ->
                        if (amountText.isEmpty()) Text("0", style = MaterialTheme.typography.displaySmall.tabular, color = cs.outline)
                        inner()
                    },
                )
                IconButton(onClick = { listen() }, Modifier.semantics { contentDescription = "Say the amount" }) { Icon(Icons.Rounded.Mic, null, tint = cs.onSurfaceVariant) }
                IconButton(onClick = { cameraTarget = Receipts.cameraUri(ctx); camera.launch(cameraTarget!!) }, Modifier.semantics { contentDescription = "Scan a receipt" }) {
                    Icon(Icons.Rounded.DocumentScanner, null, tint = cs.onSurfaceVariant)
                }
            }
            val hint = when {
                showError && amount == null -> "Enter an amount above zero"
                scanning -> "Reading the receipt…"
                scanMsg != null -> scanMsg
                Calc.isExpression(amountText) && amount != null -> "= " + Money.format(amount, settings.currency)
                else -> null
            }
            AnimatedVisibility(hint != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                Row(Modifier.padding(top = Space.xs, start = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                    if (scanning) { CircularProgressIndicator(Modifier.size(14.dp), strokeWidth = 2.dp); Spacer(Modifier.width(Space.s)) }
                    Text(hint ?: "", style = MaterialTheme.typography.bodyMedium.tabular, color = if (showError && amount == null) cs.error else cs.primary)
                }
            }

            // category (not for transfers)
            if (kind != Kind.TRANSFER) {
                Text("Category", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = Space.l, bottom = Space.s))
                val chips: @Composable () -> Unit = {
                    val ordered = if (compact) categories.sortedByDescending { it.key == category } else categories
                    ordered.forEach { c -> Pill(c.label, category == c.key, { category = c.key; categoryPicked = true }, leading = categoryIcon(c.icon), tint = Color(c.color)) }
                    Pill("New", false, { newCategory = "" }, leading = Icons.Rounded.Add)
                }
                if (compact) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.s)) { chips() }
                else FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) { chips() }
                AnimatedVisibility(newCategory != null) {
                    Row(Modifier.padding(top = Space.s), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = newCategory ?: "", onValueChange = { newCategory = it.take(24) }, singleLine = true,
                            placeholder = { Text("Category name") }, modifier = Modifier.weight(1f),
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                            shape = MaterialTheme.shapes.medium,
                        )
                        TextButton(enabled = !newCategory.isNullOrBlank(), onClick = {
                            val name = newCategory!!.trim()
                            scope.launch {
                                val key = withContext(Dispatchers.IO) { Repo.addCategory(name, Categories.PALETTE[(name.hashCode() and 0x7fffffff) % Categories.PALETTE.size]) }
                                category = key; categoryPicked = true; newCategory = null
                            }
                        }) { Text("Add") }
                    }
                }
            }

            // wallets
            if (wallets.size > 1 || kind == Kind.TRANSFER) {
                Text(when (kind) { Kind.INCOME -> "Received in"; Kind.TRANSFER -> "From"; else -> "Paid from" },
                    style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = Space.l, bottom = Space.s))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                    wallets.forEach { w -> Pill(w.name, walletId == w.id, { walletId = w.id; if (toWalletId == w.id) toWalletId = wallets.firstOrNull { it.id != w.id }?.id ?: 0 }, leading = walletIcon(w.type)) }
                }
                if (kind == Kind.TRANSFER) {
                    Row(Modifier.padding(top = Space.l, bottom = Space.s), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, null, Modifier.size(16.dp), tint = cs.onSurfaceVariant)
                        Spacer(Modifier.width(Space.xs))
                        Text("To", style = MaterialTheme.typography.labelMedium, color = cs.onSurfaceVariant)
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        wallets.filter { it.id != walletId }.forEach { w -> Pill(w.name, toWalletId == w.id, { toWalletId = w.id }, leading = walletIcon(w.type)) }
                    }
                    Text("Transfers (like an ATM withdrawal) move money between your wallets and don't count as spending.",
                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = Space.s))
                }
            }

            // note
            OutlinedTextField(
                value = note,
                onValueChange = { v ->
                    note = v.take(120)
                    if (!categoryPicked) Categories.guess(v)?.let { g -> if (categories.any { it.key == g }) category = g }
                },
                label = { Text(if (kind == Kind.INCOME) "From / note" else "Note") },
                placeholder = { Text(if (kind == Kind.INCOME) "e.g. Salary" else "e.g. Swiggy dinner") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = Space.l),
                shape = MaterialTheme.shapes.medium,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { save() }),
                colors = OutlinedTextFieldDefaults.colors(unfocusedBorderColor = cs.outline),
            )

            // detail chips: date · trip · split · receipt
            Row(Modifier.padding(top = Space.m).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                Pill(Periods.dayLabel(ts) + ", " + Periods.time(ts), false, { pickDate = true }, leading = Icons.Rounded.CalendarToday)
                Pill(if (trip.isBlank()) "Trip" else trip, trip.isNotBlank() || open == "trip", { open = if (open == "trip") null else "trip" }, leading = Icons.Rounded.Flight)
                if (kind == Kind.EXPENSE) Pill(if (splitWith.isEmpty()) "Split" else "Split · ${splitWith.size + 1}", splitWith.isNotEmpty() || open == "split",
                    { open = if (open == "split") null else "split" }, leading = Icons.Rounded.Group)
                Pill(if (receipt == null) "Receipt" else "Receipt added", receipt != null || open == "receipt", { open = if (open == "receipt") null else "receipt" },
                    leading = Icons.Rounded.ReceiptLong)
                if (kind == Kind.EXPENSE && !editing) Pill("Save as favourite", false, {
                    val a = amount
                    if (a == null) { showError = true } else scope.launch {
                        val label = note.trim().ifBlank { categories.firstOrNull { it.key == category }?.label ?: "Expense" }.take(20)
                        withContext(Dispatchers.IO) { Repo.addFavourite(com.dyk.rattle.data.Favourite(label = label, amount = a, category = category, walletId = walletId)) }
                        scanMsg = "Added \"$label\" to favourites. Tap it next time to log in one go."
                    }
                }, leading = Icons.Rounded.StarOutline)
            }

            AnimatedVisibility(open == "trip") {
                Column(Modifier.padding(top = Space.m)) {
                    OutlinedTextField(trip, { trip = it.take(40) }, label = { Text("Trip or event") }, placeholder = { Text("e.g. Goa Dec 2026") }, singleLine = true,
                        modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done))
                    if (trips.isNotEmpty()) Row(Modifier.padding(top = Space.s).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        trips.take(8).forEach { t -> Pill(t, trip == t, { trip = if (trip == t) "" else t }) }
                    }
                }
            }
            AnimatedVisibility(open == "split" && kind == Kind.EXPENSE) {
                Column(Modifier.padding(top = Space.m)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(splitInput, { splitInput = it.take(30) }, label = { Text("Split with") }, placeholder = { Text("Friend's name") }, singleLine = true,
                            modifier = Modifier.weight(1f), shape = MaterialTheme.shapes.medium,
                            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { if (splitInput.isNotBlank() && splitWith.none { it.equals(splitInput.trim(), true) }) splitWith.add(splitInput.trim()); splitInput = "" }))
                        TextButton(enabled = splitInput.isNotBlank(), onClick = {
                            if (splitWith.none { it.equals(splitInput.trim(), true) }) splitWith.add(splitInput.trim()); splitInput = ""
                        }) { Text("Add") }
                    }
                    FlowRow(Modifier.padding(top = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.s), verticalArrangement = Arrangement.spacedBy(Space.s)) {
                        splitWith.forEach { p -> Pill("$p  ✕", true, { splitWith.remove(p) }) }
                        people.filter { p -> splitWith.none { it.equals(p, true) } }.take(6).forEach { p -> Pill(p, false, { splitWith.add(p) }, leading = Icons.Rounded.Add) }
                    }
                    if (shares.isNotEmpty()) Text(
                        "Split equally between you and ${splitWith.size} ${if (splitWith.size == 1) "person" else "people"}: each owes you ${Money.format(shares.first().second, settings.currency)}",
                        style = MaterialTheme.typography.bodySmall, color = cs.onSurfaceVariant, modifier = Modifier.padding(top = Space.s))
                }
            }
            AnimatedVisibility(open == "receipt") {
                Column(Modifier.padding(top = Space.m)) {
                    receipt?.let { name ->
                        val bmp = remember(name) { BitmapFactory.decodeFile(Receipts.file(ctx, name).path, BitmapFactory.Options().apply { inSampleSize = 4 }) }
                        if (bmp != null) Image(bmp.asImageBitmap(), "Receipt photo", Modifier.fillMaxWidth().heightIn(max = 220.dp).clip(MaterialTheme.shapes.medium)
                            .clickable { ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(Receipts.shareUri(ctx, name), "image/jpeg").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) },
                            contentScale = ContentScale.Crop)
                        Spacer(Modifier.size(Space.s))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s)) {
                        Pill("Camera", false, { cameraTarget = Receipts.cameraUri(ctx); camera.launch(cameraTarget!!) }, leading = Icons.Rounded.PhotoCamera)
                        Pill("Gallery", false, { gallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, leading = Icons.Rounded.PhotoLibrary)
                        if (receipt != null) Pill("Remove", false, { if (receipt != initial?.receipt) Receipts.delete(ctx, receipt); receipt = null }, leading = Icons.Rounded.DeleteOutline)
                    }
                }
            }
        }

        // ---------------- fixed action bar
        HorizontalDivider(color = cs.outlineVariant)
        Row(Modifier.padding(horizontal = Space.page, vertical = Space.m), verticalAlignment = Alignment.CenterVertically) {
            if (editing) {
                TextButton(onClick = { askDelete = true }, modifier = Modifier.heightIn(min = 52.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, null, tint = cs.error); Spacer(Modifier.width(Space.xs))
                    Text("Delete", color = cs.error, style = MaterialTheme.typography.titleSmall)
                }
                Spacer(Modifier.width(Space.m))
            }
            PrimaryButton(if (editing) "Save changes" else "Save", ::save, Modifier.weight(1f), enabled = !saving && !scanning)
        }
    }

    removeFav?.let { f ->
        ConfirmDialog("Remove favourite?", "\"${f.label}\" will no longer show as a one-tap button.", "Remove",
            onConfirm = { scope.launch(Dispatchers.IO) { Repo.deleteFavourite(f.id) } }, onDismiss = { removeFav = null })
    }

    if (askDelete && initial != null) {
        ConfirmDialog("Delete this entry?", "${Money.format(initial.amount, settings.currency)} · ${initial.note.ifBlank { "No note" }}. You can undo right after.", "Delete",
            onConfirm = { scope.launch { val d = withContext(Dispatchers.IO) { Repo.delete(initial) }; onDone(null, d) } },
            onDismiss = { askDelete = false })
    }

    if (pickDate) {
        val state = rememberDatePickerState(initialSelectedDateMillis = Periods.date(ts).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli(),
            selectableDates = object : androidx.compose.material3.SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= System.currentTimeMillis() + 86_400_000L
            })
        DatePickerDialog(
            onDismissRequest = { pickDate = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { sel ->
                        val day = Instant.ofEpochMilli(sel).atZone(ZoneOffset.UTC).toLocalDate()
                        val time = Instant.ofEpochMilli(ts).atZone(Periods.zone).toLocalTime()
                        val keep = if (day == java.time.LocalDate.now(Periods.zone)) LocalTime.now(Periods.zone) else time
                        ts = day.atTime(keep).atZone(Periods.zone).toInstant().toEpochMilli()
                    }
                    pickDate = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { pickDate = false }) { Text("Cancel") } },
        ) { DatePicker(state = state, showModeToggle = false) }
    }
}

/** Small "Today ₹450 · 3 entries" line shown in the Quick Entry popup. */
@Composable
fun TodayLine() {
    val t by remember { Repo.live { totals() to expenses(Repo.Filter(range = Periods.today())).size } }.collectAsState(initial = null)
    val currency = Prefs.state.collectAsState().value.currency
    t?.let { (totals, n) ->
        Text(
            "Today " + Money.format(totals.today, currency) + if (n > 0) " · $n ${if (n == 1) "entry" else "entries"}" else "",
            style = MaterialTheme.typography.bodyMedium.tabular, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Suppress("unused") private val unusedSource = Source.MANUAL

/** Favourite chip: tap = log it now, long-press = remove. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun FavPill(text: String, icon: String, color: Long, onClick: () -> Unit, onLongClick: () -> Unit) {
    val c = Color(color)
    Row(
        Modifier.heightIn(min = 44.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
            .background(c.copy(alpha = 0.12f))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick, onClickLabel = "Log $text", onLongClickLabel = "Remove")
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(categoryIcon(icon), null, Modifier.size(18.dp), tint = c)
        Spacer(Modifier.width(6.dp))
        Text(text, style = MaterialTheme.typography.labelLarge.tabular, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
    }
}
