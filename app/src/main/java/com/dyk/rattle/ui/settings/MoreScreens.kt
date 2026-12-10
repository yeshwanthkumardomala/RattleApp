package com.dyk.rattle.ui.settings

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.dyk.rattle.BuildConfig
import com.dyk.rattle.capture.GestureService
import com.dyk.rattle.capture.Perms
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.system.Lock
import com.dyk.rattle.system.Updater
import com.dyk.rattle.ui.kit.Group
import com.dyk.rattle.ui.kit.PrimaryButton
import com.dyk.rattle.ui.kit.SecondaryButton
import com.dyk.rattle.ui.kit.SwitchRow
import com.dyk.rattle.ui.theme.LocalSemantic
import com.dyk.rattle.ui.theme.Space
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Settings › Security: app lock (fingerprint / face / screen lock). */
@Composable
fun SecurityGroup() {
    val ctx = LocalContext.current
    val s by Prefs.state.collectAsState()
    val available = remember { Lock.available(ctx) }
    Group("Security") {
        SwitchRow("App lock", s.lockOn && available, { on -> Prefs.edit { putBoolean("lock_on", on) }; if (on) Lock.unlockedAt = System.currentTimeMillis() },
            if (available) "Fingerprint, face or screen lock. Also hides Rattle in recent apps and blocks screenshots."
            else "Set a screen lock or fingerprint on your phone first", Icons.Rounded.Fingerprint, enabled = available)
        if (s.lockOn && available) {
            Divider()
            Column(Modifier.padding(Space.l)) {
                Text("Lock again after", style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.size(Space.s))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    listOf(0 to "Right away", 1 to "1 min", 5 to "5 min", 30 to "30 min").forEachIndexed { i, (m, label) ->
                        SegmentedButton(s.lockAfterMin == m, { Prefs.edit { putInt("lock_after", m) } }, SegmentedButtonDefaults.itemShape(i, 4), label = { Text(label, maxLines = 1) })
                    }
                }
            }
        }
    }
}

/** Settings › Appearance › Haptics. */
@Composable
fun HapticsRow() {
    val s by Prefs.state.collectAsState()
    Column(Modifier.padding(Space.l)) {
        Text("Vibration feedback", style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.size(Space.s))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            listOf("Off", "Subtle", "Strong").forEachIndexed { i, label ->
                SegmentedButton(s.haptics == i, { Prefs.edit { putInt("haptics", i) } }, SegmentedButtonDefaults.itemShape(i, 3), label = { Text(label) })
            }
        }
    }
}

/** Capture › wake word and floating button. */
@Composable
fun MoreCaptureGroups() {
    val ctx = LocalContext.current
    val s by Prefs.state.collectAsState()
    var tick by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose { } }
    val mic = remember(tick) { Perms.hasMic(ctx) }
    val overlay = remember(tick) { Perms.canOverlay(ctx) }
    val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        tick++
        if (ok) { Prefs.edit { putBoolean("wake_on", true) }; GestureService.sync(ctx) }
    }
    Group("Voice wake word") {
        SwitchRow("Say \"Hey Jarvis\" to add", s.wakeOn && mic, { on ->
            if (!on) { Prefs.edit { putBoolean("wake_on", false) }; GestureService.sync(ctx) }
            else if (mic) { Prefs.edit { putBoolean("wake_on", true) }; GestureService.sync(ctx) }
            else micPerm.launch(Manifest.permission.RECORD_AUDIO)
        }, "Works offline while the screen is on. Quick entry opens and listens for \"120 lunch\". Uses the microphone continuously, so it costs some battery.",
            Icons.Rounded.RecordVoiceOver)
    }
    Hint("The phrase is \"Hey Jarvis\" until a custom \"Hey Rattle\" model is trained. Audio never leaves the phone.")
    Group("Floating button") {
        SwitchRow("Show a floating + button", s.bubbleOn && overlay, { on ->
            Prefs.edit { putBoolean("bubble_on", on) }
            if (on && !overlay) Perms.open(ctx, Perms.overlayIntent(ctx)) else GestureService.sync(ctx)
        }, if (overlay) "A small button on the screen edge over every app. Tap to add, drag to move, long-press to hide."
           else "Needs \"Display over other apps\"", Icons.Rounded.AddCircleOutline)
    }
}

/** About › updates. */
@Composable
fun UpdatesGroup() {
    val ctx = LocalContext.current
    val s by Prefs.state.collectAsState()
    val info by Updater.available.collectAsState()
    var checking by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf<String?>(null) }
    var progress by remember { mutableFloatStateOf(-1f) }
    val scope = rememberCoroutineScope()
    // opening this screen always asks for the newest version, so an older offer is never left showing
    androidx.compose.runtime.LaunchedEffect(Unit) { withContext(Dispatchers.IO) { Updater.check(force = true) } }
    Group("Updates") {
        Column(Modifier.padding(Space.l)) {
            Text("Installed: ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodyLarge)
            val i = info
            if (i != null) {
                Text("Version ${i.name} is available", style = MaterialTheme.typography.bodyMedium, color = LocalSemantic.current.income)
                if (i.notes.isNotBlank()) Text(i.notes, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Space.xs))
                Spacer(Modifier.size(Space.m))
                if (progress >= 0f) LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                else PrimaryButton("Download and install", {
                    if (!Updater.canInstall(ctx)) { msg = "Allow Rattle to install updates, then tap again."; Perms.open(ctx, Updater.allowInstallIntent(ctx)); return@PrimaryButton }
                    progress = 0f
                    scope.launch {
                        // ask once more right before downloading: always install the newest release, never one in between
                        val newest = withContext(Dispatchers.IO) { Updater.check(force = true).getOrNull() } ?: i
                        val r = withContext(Dispatchers.IO) { runCatching { Updater.download(ctx, newest) { p -> progress = p } } }
                        progress = -1f
                        r.onSuccess { Updater.install(ctx, it) }.onFailure { msg = it.message ?: "Download failed. Check your connection." }
                    }
                }, Modifier.fillMaxWidth())
            } else {
                Spacer(Modifier.size(Space.s))
                SecondaryButton(if (checking) "Checking…" else "Check for updates", {
                    checking = true; msg = null
                    scope.launch {
                        val r = withContext(Dispatchers.IO) { Updater.check(force = true) }
                        checking = false
                        msg = r.fold({ if (it == null) "You're on the latest version." else null }, { "Couldn't check. Are you online?" })
                    }
                }, Modifier.fillMaxWidth(), enabled = !checking)
            }
            msg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = Space.s)) }
        }
        Divider()
        SwitchRow("Check automatically", s.autoUpdate, { Prefs.edit { putBoolean("auto_update", it) } }, "Shows a note on Home when a new version is out. Nothing installs without you.")
    }
}

// ===================================================================== help & phone setup

@Composable
fun HelpScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val brand = Build.MANUFACTURER.lowercase()
    val guides = listOf(
        Triple("Xiaomi / Redmi / POCO", listOf("xiaomi", "redmi", "poco"), listOf(
            "Settings › Apps › Rattle › Autostart: on",
            "Battery saver: No restrictions",
            "Open recent apps, long-press Rattle, tap the lock icon")),
        Triple("vivo / iQOO", listOf("vivo", "iqoo"), listOf(
            "Settings › Battery › Background power consumption › Rattle: Allow",
            "Settings › Apps › Autostart › Rattle: on",
            "Lock Rattle in recent apps (swipe down on its card)")),
        Triple("OPPO / realme / OnePlus", listOf("oppo", "realme", "oneplus"), listOf(
            "Settings › Apps › Rattle › Battery: Allow background activity",
            "Auto launch: on",
            "Lock Rattle in recent apps")),
        Triple("Samsung", listOf("samsung"), listOf(
            "Settings › Battery › Background usage limits › Never sleeping apps › add Rattle",
            "Settings › Apps › Rattle › Battery: Unrestricted")),
        Triple("Motorola", listOf("motorola"), listOf(
            "Settings › Apps › Rattle › App battery usage: Unrestricted",
            "Keep the gesture on Double flick and turn on \"Ignore Moto chop gesture\", or switch off Moto Actions › Quick flashlight")),
        Triple("Google Pixel and others", listOf("google"), listOf(
            "Settings › Apps › Rattle › App battery usage: Unrestricted")),
    ).sortedByDescending { (_, ids, _) -> ids.any { brand.contains(it) } }

    SubPage("Help & phone setup", onBack) {
        com.dyk.rattle.ui.kit.SecondaryButton("Replay the intro tour", { Prefs.edit { putBoolean("tour_done", false) } },
            Modifier.padding(horizontal = Space.page).fillMaxWidth())
        Hint("Some phones stop background apps to save battery, which can stop shake, reminders and SMS detection. Do this once on your phone:")
        guides.forEachIndexed { idx, (name, ids, steps) ->
            val mine = ids.any { brand.contains(it) }
            Group(if (mine) "$name (this phone)" else name) {
                Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    steps.forEachIndexed { i, st -> Text("${i + 1}.  $st", style = MaterialTheme.typography.bodyMedium) }
                    if (mine) {
                        Spacer(Modifier.size(Space.s))
                        SecondaryButton("Open Rattle's app settings", {
                            Perms.open(ctx, Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)))
                        }, Modifier.fillMaxWidth())
                    }
                }
            }
            if (idx == 0) Spacer(Modifier.size(Space.s))
        }
        Group("Ways to add an expense") {
            Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(
                    "Add expense button on Home or Ledger",
                    "Flick the phone twice (Settings › Capture)",
                    "Quick Settings tile: swipe down twice, edit, add \"Add expense\"",
                    "Home-screen widget: long-press your home screen › Widgets › Rattle",
                    "Long-press the Rattle icon: Add expense, Voice add, Scan receipt",
                    "Share a payment SMS or a bill photo to Rattle",
                    "Reply \"120 lunch\" on Rattle's notification",
                    "Bank SMS and payment-app alerts appear in Detected payments",
                ).forEach { Text("•  $it", style = MaterialTheme.typography.bodyMedium) }
            }
        }
    }
}

