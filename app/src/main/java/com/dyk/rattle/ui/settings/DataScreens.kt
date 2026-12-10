package com.dyk.rattle.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.material.icons.rounded.DateRange
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.TableRows
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.dyk.rattle.core.Periods
import com.dyk.rattle.core.Vault
import com.dyk.rattle.data.Backup
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.reports.Reports
import com.dyk.rattle.ui.kit.ConfirmDialog
import com.dyk.rattle.ui.kit.Group
import com.dyk.rattle.ui.kit.PrimaryButton
import com.dyk.rattle.ui.kit.SecondaryButton
import com.dyk.rattle.ui.theme.Space
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

// ===================================================================== backup & restore

@Composable
fun BackupScreen(onBack: () -> Unit, snack: (String) -> Unit) {
    val ctx = LocalContext.current
    val s by Prefs.state.collectAsState()
    val scope = rememberCoroutineScope()
    var pw by remember { mutableStateOf("") }
    var pw2 by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf<String?>(null) }
    var restoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var restorePw by remember { mutableStateOf("") }
    var restoreErr by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<JSONObject?>(null) }
    val pwOk = pw.length >= 6 && pw == pw2

    val create = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        busy = "Encrypting your backup…"
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { Backup.export(ctx, uri, pw.toCharArray()) } }
            busy = null
            r.onSuccess { sum -> Prefs.edit { putLong("last_backup", System.currentTimeMillis()) }; pw = ""; pw2 = ""
                snack("Backup saved · ${sum.entries} entries, ${sum.receipts} receipts") }
             .onFailure { snack("Backup failed: ${it.message}") }
        }
    }
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) { restoreUri = uri; restorePw = ""; restoreErr = null } }

    SubPage("Backup & restore", onBack) {
        Hint("A backup holds every entry, wallet, category, budget, bill, split and receipt photo, locked with your password. Keep it in Google Drive or on your computer.")
        Group("Create a backup") {
            Column(Modifier.padding(Space.l)) {
                OutlinedTextField(pw, { pw = it.take(64) }, label = { Text("Backup password") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                    supportingText = { Text(if (pw.isNotEmpty() && pw.length < 6) "At least 6 characters" else "You'll need it to restore. Rattle can't recover it.") },
                    isError = pw.isNotEmpty() && pw.length < 6)
                OutlinedTextField(pw2, { pw2 = it.take(64) }, label = { Text("Type it again") }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                    isError = pw2.isNotEmpty() && pw2 != pw, supportingText = { if (pw2.isNotEmpty() && pw2 != pw) Text("Passwords don't match") })
                Spacer(Modifier.size(Space.s))
                PrimaryButton("Save backup file", { create.launch("Rattle_backup_${LocalDate.now(Periods.zone)}.rattle") }, Modifier.fillMaxWidth(), enabled = pwOk && busy == null)
                if (s.backupReminder > 0) Text("Last backup: ${Periods.dayLabel(s.backupReminder)} at ${Periods.time(s.backupReminder)}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Space.s))
            }
        }
        AutoBackupGroup(snack)
        Group("Restore") {
            Column(Modifier.padding(Space.l)) {
                Text("Replaces everything in Rattle with the backup.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.size(Space.s))
                SecondaryButton("Choose backup file", { open.launch(arrayOf("*/*")) }, Modifier.fillMaxWidth(), enabled = busy == null)
            }
        }
        busy?.let { Row(Modifier.padding(Space.page), verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Spacer(Modifier.width(Space.m)); Text(it) } }
    }

    if (restoreUri != null && pending == null) AlertDialog(
        onDismissRequest = { restoreUri = null },
        title = { Text("Backup password") },
        text = {
            OutlinedTextField(restorePw, { restorePw = it; restoreErr = null }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), isError = restoreErr != null,
                supportingText = { restoreErr?.let { Text(it) } }, shape = MaterialTheme.shapes.medium)
        },
        confirmButton = {
            TextButton(enabled = restorePw.isNotEmpty(), onClick = {
                val uri = restoreUri!!
                scope.launch {
                    val r = withContext(Dispatchers.IO) { runCatching { Backup.read(ctx, uri, restorePw.toCharArray()) } }
                    r.onSuccess { pending = it }.onFailure { restoreErr = if (it is Vault.WrongPassword) "Wrong password" else (it.message ?: "Couldn't read this file") }
                }
            }) { Text("Unlock") }
        },
        dismissButton = { TextButton(onClick = { restoreUri = null }) { Text("Cancel") } },
    )
    pending?.let { root ->
        val sum = Backup.summary(root)
        ConfirmDialog("Replace all data?",
            "This backup is from ${if (sum.created > 0) Periods.dayLabel(sum.created) else "an unknown date"} with ${sum.entries} entries and ${sum.receipts} receipts. Everything currently in Rattle will be replaced.",
            "Restore", onConfirm = {
                busy = "Restoring…"
                scope.launch {
                    val r = withContext(Dispatchers.IO) { runCatching { Backup.restore(ctx, root) } }
                    busy = null; restoreUri = null
                    snack(r.fold({ "Restored ${sum.entries} entries" }, { "Restore failed: ${it.message}" }))
                }
            }, onDismiss = { pending = null; restoreUri = null })
    }
}

// ===================================================================== export sheet (Insights)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportSheet(ym: YearMonth, onDismiss: () -> Unit, snack: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf<String?>(null) }
    fun run(label: String, mime: String, title: String, make: () -> File) {
        busy = label
        scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching(make) }
            busy = null
            r.onSuccess { Reports.share(ctx, it, mime, title); onDismiss() }.onFailure { snack("Couldn't create the file: ${it.message}") }
        }
    }
    val month = Periods.monthLabel(ym)
    var pickDates by remember { mutableStateOf(false) }
    if (pickDates) DateRangeReport(onDismiss = { pickDates = false }) { from, to, csv ->
        pickDates = false
        if (csv) run("rcsv", "text/csv", "Rattle $from to $to") {
            Reports.csv(ctx, Periods.millis(from)..<Periods.millis(to.plusDays(1)), "${from}_to_${to}")
        } else run("rpdf", "application/pdf", "Rattle report $from to $to") { Reports.rangePdf(ctx, from, to) }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.navigationBarsPadding().padding(bottom = Space.l)) {
            Text("Reports & export", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = Space.page, vertical = Space.s))
            ExportRow(Icons.Rounded.PictureAsPdf, "$month report (PDF)", "Totals, charts, categories and every entry", busy) {
                run("pdf", "application/pdf", "$month – Rattle report") { Reports.monthPdf(ctx, ym) }
            }
            ExportRow(Icons.Rounded.DateRange, "Choose dates (PDF or CSV)", "Any dates, 1 day to a year: graphs, categories and every entry", busy) {
                pickDates = true
            }
            ExportRow(Icons.Rounded.CalendarMonth, "${ym.year} year report (PDF)", "Month by month and category totals", busy) {
                run("year", "application/pdf", "${ym.year} – Rattle year report") { Reports.yearPdf(ctx, ym.year) }
            }
            ExportRow(Icons.Rounded.GridOn, "$month in Excel", "Summary and transactions sheets (.xlsx)", busy) {
                run("xlsx", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "$month – Rattle") { Reports.xlsx(ctx, Periods.month(ym), ym.toString()) }
            }
            ExportRow(Icons.Rounded.TableRows, "$month as CSV", "Opens in any spreadsheet app", busy) {
                run("csv", "text/csv", "$month – Rattle") { Reports.csv(ctx, Periods.month(ym), ym.toString()) }
            }
            ExportRow(Icons.Rounded.EditNote, "$month as a note (Markdown)", "For Obsidian, Notion or any notes app", busy) {
                run("md", "text/markdown", "$month – Rattle") { Reports.markdown(ctx, ym) }
            }
            ExportRow(Icons.Rounded.Description, "All data as CSV", "Every entry since you started", busy) {
                run("all", "text/csv", "Rattle – all entries") { Reports.csv(ctx, null, "All") }
            }
        }
    }
}

@Composable
private fun ExportRow(icon: ImageVector, title: String, sub: String, busy: String?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(enabled = busy == null, onClick = onClick).padding(horizontal = Space.page, vertical = Space.m),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(Space.l))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (busy != null) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
    }
}


/** Automatic encrypted backup + the 10 PM nightly check-in (summary notification, sheet sync, backup). */
@Composable
fun AutoBackupGroup(snack: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableStateOf(0) } // re-read stored state after changes
    val on = remember(tick) { com.dyk.rattle.work.AutoBackup.on(ctx) }
    val folder = remember(tick) { com.dyk.rattle.work.AutoBackup.folder(ctx) }
    val last = remember(tick) { com.dyk.rattle.work.AutoBackup.last(ctx) }
    val err = remember(tick) { com.dyk.rattle.work.AutoBackup.lastError(ctx) }
    var nightly by remember { mutableStateOf(com.dyk.rattle.work.Nightly.enabled(ctx)) }
    var exact by remember { mutableStateOf(com.dyk.rattle.work.Nightly.exactAllowed(ctx)) }
    var pw by remember { mutableStateOf("") }
    var pw2 by remember { mutableStateOf("") }
    var running by remember { mutableStateOf(false) }
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) { exact = com.dyk.rattle.work.Nightly.exactAllowed(ctx); com.dyk.rattle.work.Nightly.schedule(ctx); onPauseOrDispose { } }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) { runCatching { com.dyk.rattle.work.AutoBackup.setFolder(ctx, uri) }.onFailure { snack("Couldn't use that folder") }; tick++ }
    }
    val sp = ctx.getSharedPreferences("rattle3", android.content.Context.MODE_PRIVATE)
    val hasPw = remember(tick) { sp.getString("auto_backup_pw", "").orEmpty().isNotEmpty() }

    Group("Every night at 10 PM") {
        com.dyk.rattle.ui.kit.SwitchRow("10 PM check-in", nightly, {
            nightly = it; sp.edit().putBoolean("nightly_on", it).apply(); com.dyk.rattle.work.Nightly.schedule(ctx)
        }, "A notification with today's spending, then your Google Sheet is updated and an automatic backup is saved.")
        if (nightly && !exact) {
            Divider()
            Column(Modifier.padding(Space.l)) {
                Text("For 10:00 PM sharp, allow \"Alarms & reminders\" for Rattle. Without it Android may deliver it a few minutes late.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.size(Space.s))
                SecondaryButton("Allow exact time", {
                    runCatching { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, android.net.Uri.parse("package:" + ctx.packageName)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }, Modifier.fillMaxWidth())
            }
        }
    }

    Group("Automatic backup") {
        Column(Modifier.padding(Space.l)) {
            Text("Saves an encrypted backup every night into a folder you choose, keeping the last 7. The folder is outside Rattle, so the backups stay even if the app is removed.",
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.size(Space.m))
            Text("1. Folder: " + (folder?.let { android.net.Uri.decode(it.lastPathSegment ?: "").substringAfterLast(':').ifBlank { "chosen" } } ?: "not chosen"),
                style = MaterialTheme.typography.bodyLarge)
            SecondaryButton(if (folder == null) "Choose folder (e.g. Documents)" else "Change folder", { pick.launch(null) }, Modifier.fillMaxWidth())
            Spacer(Modifier.size(Space.m))
            Spacer(Modifier.size(Space.s))
            val sheetOk = com.dyk.rattle.data.Prefs.now.sheetsOn && com.dyk.rattle.data.Prefs.now.sheetsUrl.isNotBlank()
            var drive by remember(tick) { mutableStateOf(com.dyk.rattle.work.AutoBackup.drive(ctx)) }
            com.dyk.rattle.ui.kit.SwitchRow("Also save to Google Drive", drive && sheetOk, { on -> com.dyk.rattle.work.AutoBackup.setDrive(ctx, on); drive = on; tick++ },
                if (!sheetOk) "Connect your Google Sheet first (Settings › Google Sheets & PC). Backups go through your own sheet's script."
                else "Saved in your Drive folder \"Rattle Backups\" (last 14). Once: update the sheet script and run authorizeDrive in it.")
            Spacer(Modifier.size(Space.m))
            Text("2. Password: " + if (hasPw) "set" else "not set", style = MaterialTheme.typography.bodyLarge)
            OutlinedTextField(pw, { pw = it.take(64) }, label = { Text(if (hasPw) "New backup password (optional)" else "Backup password") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, isError = pw.isNotEmpty() && pw.length < 6,
                supportingText = { Text("At least 6 characters. You'll need it to restore. Rattle can't recover it.") })
            OutlinedTextField(pw2, { pw2 = it.take(64) }, label = { Text("Type it again") }, singleLine = true,
                visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, isError = pw2.isNotEmpty() && pw2 != pw)
            SecondaryButton("Save password", {
                com.dyk.rattle.work.AutoBackup.setPassword(ctx, pw); pw = ""; pw2 = ""; tick++; snack("Backup password saved on this phone")
            }, Modifier.fillMaxWidth(), enabled = pw.length >= 6 && pw == pw2)
            Spacer(Modifier.size(Space.m))
            PrimaryButton(if (running) "Saving…" else if (on) "Back up now" else "Turn on automatic backup", {
                com.dyk.rattle.work.AutoBackup.setOn(ctx, true); running = true
                scope.launch {
                    val r = withContext(Dispatchers.IO) { com.dyk.rattle.work.AutoBackup.run(ctx) }
                    running = false; tick++
                    snack(r.fold({ "Saved $it" }, { "Backup failed: ${it.message}" }))
                }
            }, Modifier.fillMaxWidth(), enabled = (folder != null || com.dyk.rattle.work.AutoBackup.drive(ctx)) && hasPw && !running)
            if (on) TextButton(onClick = { com.dyk.rattle.work.AutoBackup.setOn(ctx, false); tick++ }) { Text("Turn off automatic backup") }
            Text(when {
                err.isNotBlank() -> "Last attempt failed: $err"
                last > 0 -> "Last automatic backup: ${Periods.dayLabel(last)} at ${Periods.time(last)}"
                else -> "No automatic backup yet"
            }, style = MaterialTheme.typography.bodySmall, color = if (err.isNotBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Space.s))
        }
    }
}


/** Pick any dates (presets for the last 7 / 30 / 90 days), then get a PDF report or a CSV. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateRangeReport(onDismiss: () -> Unit, onPick: (java.time.LocalDate, java.time.LocalDate, Boolean) -> Unit) {
    val utc = java.time.ZoneOffset.UTC
    val today = java.time.LocalDate.now(Periods.zone)
    fun ms(d: java.time.LocalDate) = d.atStartOfDay(utc).toInstant().toEpochMilli()
    val state = androidx.compose.material3.rememberDateRangePickerState(
        initialSelectedStartDateMillis = ms(today.minusDays(29)), initialSelectedEndDateMillis = ms(today),
        selectableDates = object : androidx.compose.material3.SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis <= ms(today)
        })
    fun day(m: Long?) = m?.let { java.time.Instant.ofEpochMilli(it).atZone(utc).toLocalDate() }
    val from = day(state.selectedStartDateMillis)
    val to = day(state.selectedEndDateMillis) ?: from
    val days = if (from != null && to != null) to.toEpochDay() - from.toEpochDay() + 1 else 0
    val ok = from != null && days in 1..366
    androidx.compose.material3.DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Row {
                TextButton(enabled = ok, onClick = { onPick(from!!, to!!, true) }) { Text("CSV") }
                TextButton(enabled = ok, onClick = { onPick(from!!, to!!, false) }) { Text("PDF report") }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    ) {
        Row(Modifier.padding(horizontal = Space.l, vertical = Space.s), horizontalArrangement = Arrangement.spacedBy(Space.s)) {
            listOf(7L to "7 days", 30L to "30 days", 90L to "90 days").forEach { (n, label) ->
                androidx.compose.material3.FilterChip(selected = days == n && to == today, onClick = { state.setSelection(ms(today.minusDays(n - 1)), ms(today)) },
                    label = { Text(label) })
            }
        }
        Text(if (from == null) "Pick a start date" else if (days > 366) "Choose up to a year" else "$days ${if (days == 1L) "day" else "days"} selected",
            style = MaterialTheme.typography.bodySmall, color = if (days > 366) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = Space.l))
        androidx.compose.material3.DateRangePicker(state, Modifier.weight(1f), title = null, showModeToggle = true)
    }
}
