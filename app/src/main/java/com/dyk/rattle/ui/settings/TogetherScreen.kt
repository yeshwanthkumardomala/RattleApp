package com.dyk.rattle.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.dyk.rattle.core.Money
import com.dyk.rattle.core.Periods
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.data.Repo
import com.dyk.rattle.sync.Sheets
import com.dyk.rattle.ui.kit.Group
import com.dyk.rattle.ui.kit.PrimaryButton
import com.dyk.rattle.ui.kit.SecondaryButton
import com.dyk.rattle.ui.theme.Space
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.YearMonth

/**
 * Shared ledger for two (or a few) people on one Google Sheet. Everyone's phone writes to the same sheet, tagged with their name.
 * You see the others' spending here, as an extra: it never mixes into your own totals, budgets or reports.
 * Pairing key = the sheet owner's Rattle ID + web app URL.
 */
@Composable
fun TogetherScreen(onBack: () -> Unit, snack: (String) -> Unit) {
    val ctx = LocalContext.current
    val s by Prefs.state.collectAsState()
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(s.personName) }
    var joinId by remember { mutableStateOf("") }
    var joinUrl by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val month = remember { Periods.month(YearMonth.now(Periods.zone)) }
    val totals by remember { Repo.live { partnerTotals(month) } }.collectAsState(initial = emptyList())
    val mine by remember { Repo.live { sum(month) } }.collectAsState(initial = 0L)
    val recent by remember { Repo.live { partnerRecent(40) } }.collectAsState(initial = emptyList())
    val cur = s.currency
    val connected = s.sheetsOn && s.sheetsUrl.isNotBlank()
    val idOk = Regex("^RTL-[A-Z2-9]{4}-[A-Z2-9]{4}$").matches(joinId.trim().uppercase())
    val urlOk = joinUrl.trim().startsWith("https://script.google.com/") && joinUrl.contains("/exec")

    SubPage("Together", onBack) {
        Hint("Two people, one shared Google Sheet. Each phone adds its own entries under its own name, and you can see the other person's spending here. It never mixes into your own totals, budgets or reports.")

        Group("Your name") {
            Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it.take(20).replace("·", "") }, label = { Text("Name shown to the other person") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                    supportingText = { Text("Pick it once and keep it. Clear it and save to turn sharing off.") })
                PrimaryButton("Save name", {
                    Prefs.edit { putString("person_name", name.trim()) }
                    if (name.isBlank()) Repo.partnerClear()
                    Repo.changed(); Sheets.pullSoon()
                    snack(if (name.isBlank()) "Sharing is off" else "Saved. Others will see your entries as ${name.trim()}")
                }, Modifier.fillMaxWidth(), enabled = name.trim() != s.personName)
            }
        }

        if (s.personName.isNotBlank()) {
            if (connected && s.togetherOwner) Group("Invite your partner") {
                Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("They install Rattle, open Together, and enter this ID and link. Anyone who has both can see and edit the whole sheet, so send it only to them.",
                        style = MaterialTheme.typography.bodyMedium)
                    Text(Sheets.rattleId(), style = MaterialTheme.typography.titleMedium)
                    SecondaryButton("Send ID and link", {
                        ctx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(android.content.Intent.EXTRA_TEXT, "Join my Rattle ledger.\nRattle ID: ${Sheets.rattleId()}\nLink: ${s.sheetsUrl}"), "Invite").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                    }, Modifier.fillMaxWidth())
                }
            } else if (!connected) Group("Start or join") {
                Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Starting? Set up Google Sheets & PC first (Settings), then come back to invite your partner.", style = MaterialTheme.typography.bodyMedium)
                }
            }
            Group(if (connected && !s.togetherOwner) "Joined" else "Join your partner's ledger") {
                Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (connected && !s.togetherOwner) Text("You're connected to the shared sheet as ${s.personName}.", style = MaterialTheme.typography.bodyMedium)
                    else {
                        Text("Joining replaces this phone's sheet link with theirs. Your own entries stay on this phone and are added to the shared sheet under your name.", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        OutlinedTextField(joinId, { joinId = it.uppercase().take(13) }, label = { Text("Partner's Rattle ID (RTL-XXXX-XXXX)") }, singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii), modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, isError = joinId.isNotEmpty() && !idOk)
                        OutlinedTextField(joinUrl, { joinUrl = it.trim() }, label = { Text("Their link (ends in /exec)") }, singleLine = true,
                            modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, isError = joinUrl.isNotEmpty() && !urlOk)
                        PrimaryButton(if (busy) "Joining…" else "Join", {
                            busy = true
                            val old = Triple(s.rattleId, s.sheetsUrl, s.sheetsOn)
                            Prefs.edit { putString("rattle_id", joinId.trim().uppercase()); putString("sheets_url", joinUrl.trim()); putBoolean("sheets_on", true); putLong("sheets_last_pull", 0); putBoolean("together_owner", false) }
                            scope.launch {
                                val r = withContext(Dispatchers.IO) { Sheets.test(joinUrl.trim()) }
                                if (r.isFailure) {
                                    Prefs.edit { putString("rattle_id", old.first); putString("sheets_url", old.second); putBoolean("sheets_on", old.third); putBoolean("together_owner", true) }
                                    busy = false; snack(r.exceptionOrNull()?.message ?: "Couldn't join")
                                } else {
                                    val sr = withContext(Dispatchers.IO) { Sheets.sync() }
                                    busy = false
                                    snack(sr.fold({ "Joined · sent ${it.first}, received ${it.second}" }, { "Joined, but the first sync failed: ${it.message}" }))
                                }
                            }
                        }, Modifier.fillMaxWidth(), enabled = idOk && urlOk && !busy)
                    }
                }
            }

            Group("This month") {
                Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("You (${s.personName})", style = MaterialTheme.typography.bodyLarge); Text(Money.format(mine, cur), style = MaterialTheme.typography.bodyLarge)
                    }
                    if (totals.isEmpty()) Text("Nobody else's entries yet. They appear after the next sync.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    totals.forEach { (who, amt) ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(who, style = MaterialTheme.typography.bodyLarge); Text(Money.format(amt, cur), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    if (totals.isNotEmpty()) {
                        Spacer(Modifier.size(4.dp))
                        Text("Together: ${Money.format(mine + totals.sumOf { it.second }, cur)}", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }

            if (recent.isNotEmpty()) Group("Their recent entries") {
                Column {
                    recent.forEachIndexed { i, r ->
                        if (i > 0) Divider()
                        Row(Modifier.fillMaxWidth().padding(horizontal = Space.l, vertical = 10.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(listOf(r.category, r.note).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "Entry" }, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                                Text("${r.person} · ${Periods.dayLabel(r.ts)} ${Periods.time(r.ts)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Text(Money.format(r.amount, cur), style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
    }
}
