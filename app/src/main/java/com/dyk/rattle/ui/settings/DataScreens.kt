package com.dyk.rattle.ui.settings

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
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.navigationBarsPadding().padding(bottom = Space.l)) {
            Text("Reports & export", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = Space.page, vertical = Space.s))
            ExportRow(Icons.Rounded.PictureAsPdf, "$month report (PDF)", "Totals, charts, categories and every entry", busy) {
                run("pdf", "application/pdf", "$month – Rattle report") { Reports.monthPdf(ctx, ym) }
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
