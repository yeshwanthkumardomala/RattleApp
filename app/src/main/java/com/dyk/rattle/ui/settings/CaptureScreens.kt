package com.dyk.rattle.ui.settings

import android.Manifest
import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon as AndroidIcon
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.dyk.rattle.R
import com.dyk.rattle.capture.GestureService
import com.dyk.rattle.capture.Perms
import com.dyk.rattle.capture.QuickTile
import com.dyk.rattle.core.Periods
import com.dyk.rattle.core.ShakeDetector
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.data.Repo
import com.dyk.rattle.sync.Sheets
import com.dyk.rattle.ui.kit.Group
import com.dyk.rattle.ui.kit.Meter
import com.dyk.rattle.ui.kit.Panel
import com.dyk.rattle.ui.kit.PrimaryButton
import com.dyk.rattle.ui.kit.SecondaryButton
import com.dyk.rattle.ui.kit.SwitchRow
import com.dyk.rattle.ui.theme.LocalSemantic
import com.dyk.rattle.ui.theme.Space
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A requirement row: green tick when done, otherwise a button that opens the right system screen. */
@Composable
private fun Requirement(title: String, why: String, ok: Boolean, action: String, onFix: () -> Unit) {
    val sem = LocalSemantic.current
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = Space.l, vertical = Space.m), verticalAlignment = Alignment.CenterVertically) {
        Icon(if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline, null, tint = if (ok) sem.income else sem.warning)
        Spacer(Modifier.width(Space.l))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(if (ok) "Done" else why, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (!ok) TextButton(onClick = onFix) { Text(action) }
    }
}

@Composable
fun CaptureScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val s by Prefs.state.collectAsState()
    var tick by remember { mutableIntStateOf(0) }       // re-check permissions when returning from system screens
    LifecycleResumeEffect(Unit) { tick++; onPauseOrDispose { } }
    val overlay = remember(tick) { Perms.canOverlay(ctx) }
    val battery = remember(tick) { Perms.batteryFree(ctx) }
    val notify = remember(tick) { Perms.canNotify(ctx) }
    val sms = remember(tick) { Perms.hasSms(ctx) }
    val listener = remember(tick) { Perms.listenerOn(ctx) }
    val gyro = remember { Perms.hasGyro(ctx) }
    var smsDenied by remember { mutableStateOf(false) }
    var restrictedHelp by remember { mutableStateOf(false) }
    if (restrictedHelp) RestrictedHelp(onOpenSetting = { restrictedHelp = false; Perms.open(ctx, Perms.overlayIntent(ctx)) }, onDismiss = { restrictedHelp = false })

    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { tick++ }
    val smsPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        tick++
        if (granted) Prefs.edit { putBoolean("sms_on", true) } else smsDenied = true
    }

    fun setShake(on: Boolean) {
        Prefs.edit { putBoolean("shake_on", on) }
        if (on && Build.VERSION.SDK_INT >= 33 && !Perms.canNotify(ctx)) notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
        GestureService.sync(ctx)
    }
    fun restartService() = GestureService.sync(ctx).also { ctx.startForegroundServiceSafe() }

    SubPage("Capture", onBack) {
        // ------------------------------------------------ shake
        Group("Shake to add") {
            SwitchRow("Shake to add", s.shakeOn, ::setShake, "Flick your phone twice to open Quick entry over any app")
            AnimatedVisibility(s.shakeOn) {
                Column {
                    Divider()
                    Requirement("Open over other apps", "Needed to pop Quick entry up straight away instead of a notification", overlay, "Allow") { restrictedHelp = true }
                    Divider()
                    Requirement("Battery: no restrictions", "Stops the phone from pausing the shake listener", battery, "Allow") { Perms.open(ctx, Perms.batteryIntent(ctx)) }
                    if (Build.VERSION.SDK_INT >= 33) {
                        Divider()
                        Requirement("Notifications", "Android shows a small notice while shake is listening", notify, "Allow") {
                            notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }
            }
        }

        AnimatedVisibility(s.shakeOn) {
            Column {
                Group("Gesture") {
                    Column(Modifier.padding(Space.l)) {
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            val styles = listOf(ShakeDetector.STYLE_DOUBLE_FLICK to "Double flick", ShakeDetector.STYLE_CHOP to "Chop", ShakeDetector.STYLE_TWIST to "Twist")
                            styles.forEachIndexed { i, (k, label) ->
                                SegmentedButton(s.shakeStyle == k, { Prefs.edit { putInt("shake_style", k) }; restartService() },
                                    SegmentedButtonDefaults.itemShape(i, styles.size), enabled = k != ShakeDetector.STYLE_TWIST || gyro, label = { Text(label, maxLines = 1) })
                            }
                        }
                        Spacer(Modifier.size(Space.s))
                        Text(
                            when (s.shakeStyle) {
                                ShakeDetector.STYLE_CHOP -> "Two quick sideways chops."
                                ShakeDetector.STYLE_TWIST -> "Twist your wrist twice."
                                else -> "Two quick flicks of the wrist, like shaking a thermometer. Works on every phone."
                            } + if (!gyro) " Twist needs a gyroscope, which this phone doesn't have." else "",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.size(Space.l))
                        Text("Sensitivity", style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.size(Space.s))
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            listOf("Low", "Medium", "High").forEachIndexed { i, label ->
                                SegmentedButton(s.shakeSensitivity == i, { Prefs.edit { putInt("shake_sens", i) }; restartService() },
                                    SegmentedButtonDefaults.itemShape(i, 3), label = { Text(label) })
                            }
                        }
                    }
                    Divider()
                    SwitchRow("Moto chop opens Rattle", s.motoTorch, { Prefs.edit { putBoolean("moto_torch", it) }; restartService() },
                        if (Prefs.isMoto()) "Recommended on this Motorola: when Moto's \"chop twice\" turns the torch on, Rattle turns it off and opens Quick entry"
                        else "Only for Motorola phones with the Quick flashlight gesture")
                    Divider()
                    SwitchRow("Volume up + down, twice", s.volumeOn, { on ->
                        Prefs.edit { putBoolean("volume_on", on) }
                        if (on && !Perms.volumeServiceOn(ctx)) ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                    }, if (Perms.volumeServiceOn(ctx)) "Press both volume keys together, twice. Works over any app and on the lock screen."
                        else "One step: in Accessibility, open Installed apps (or Downloaded apps) > Rattle volume shortcut > turn it on. Android may first ask you to allow restricted settings in App info.")
                    Divider()
                    SwitchRow("Vibrate when it opens", s.shakeVibrate, { Prefs.edit { putBoolean("shake_vibrate", it) } })
                    Divider()
                    SwitchRow("Also when the screen is off", s.screenOff, { Prefs.edit { putBoolean("screen_off", it) }; restartService() },
                        "Flick (or say the wake word) with the phone locked: the screen wakes straight into Quick entry. Uses more battery.")
                }
                ShakeTester(s.shakeStyle, s.shakeSensitivity, s.avoidMotoChop)
                if (Build.VERSION.SDK_INT >= 33) {
                    Spacer(Modifier.size(Space.s))
                    SecondaryButton("Add \"Add expense\" to Quick Settings", { addTile(ctx) }, Modifier.padding(horizontal = Space.l).fillMaxWidth())
                }
            }
        }

        MoreCaptureGroups()

        // ------------------------------------------------ SMS
        Group("Bank SMS") {
            SwitchRow("Read bank SMS", s.smsOn && sms, { on ->
                if (!on) Prefs.edit { putBoolean("sms_on", false) }
                else if (sms) Prefs.edit { putBoolean("sms_on", true) }
                else smsPerm.launch(Manifest.permission.RECEIVE_SMS)
            }, "Debits and credits from your bank show up in Detected payments for one-tap adding. OTPs and offers are ignored.")
            if (smsDenied && !sms) {
                Divider()
                Requirement("SMS permission", "Android blocked it. Allow SMS for Rattle in app settings.", false, "Open") {
                    Perms.open(ctx, Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)))
                }
            }
        }

        // ------------------------------------------------ notifications
        Group("Payment app alerts") {
            SwitchRow("Read payment app alerts", s.notifOn && listener, { on ->
                Prefs.edit { putBoolean("notif_on", on) }
                if (on && !listener) Perms.open(ctx, Perms.listenerIntent(ctx))
            }, "Only GPay, PhonePe, Paytm, BHIM and bank apps. Same payment from SMS and an app is added once.")
            if (s.notifOn && !listener) {
                Divider()
                Requirement("Notification access", "Turn on Rattle in the list that opens", false, "Allow") { Perms.open(ctx, Perms.listenerIntent(ctx)) }
            }
        }
        Hint("Everything stays on this phone. Messages that aren't payments are never stored.")
    }
}

private fun Context.startForegroundServiceSafe() { /* sync() already (re)starts it with the new settings */ }

private fun addTile(ctx: Context) {
    if (Build.VERSION.SDK_INT < 33) return
    val sbm = ctx.getSystemService(StatusBarManager::class.java)
    sbm.requestAddTileService(ComponentName(ctx, QuickTile::class.java), ctx.getString(R.string.tile_label),
        AndroidIcon.createWithResource(ctx, R.drawable.ic_tile), ctx.mainExecutor) { }
}

/** Live test: shows the motion strength and confirms when the gesture is recognised (doesn't open Quick entry). */
@Composable
private fun ShakeTester(style: Int, sensitivity: Int, avoidMotoChop: Boolean) {
    val ctx = LocalContext.current
    var strength by remember { mutableFloatStateOf(0f) }
    var hits by remember { mutableIntStateOf(0) }
    var lastHit by remember { mutableStateOf(0L) }
    val det = remember(style, sensitivity, avoidMotoChop) {
        ShakeDetector().apply { this.style = style; threshold = ShakeDetector.SENS[sensitivity.coerceIn(0, 2)]; this.avoidMotoChop = avoidMotoChop; cooldownMs = 1200 }
    }
    // only while this screen is actually visible (pauses when the app goes to the background)
    LifecycleResumeEffect(det) {
        GestureService.testing = true
        val sm = ctx.getSystemService(SensorManager::class.java)
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val t = SystemClock.elapsedRealtime()
                val fired = if (e.sensor.type == Sensor.TYPE_GYROSCOPE) det.onGyro(e.values[0], e.values[1], e.values[2], t)
                else det.onAccel(e.values[0], e.values[1], e.values[2], t)
                strength = 0.85f * strength + 0.15f * (det.lastStrength / det.threshold)
                if (fired) { hits++; lastHit = System.currentTimeMillis(); GestureService.vibrate(ctx) }
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { sm.registerListener(l, it, SensorManager.SENSOR_DELAY_GAME) }
        if (style == ShakeDetector.STYLE_TWIST) sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE)?.let { sm.registerListener(l, it, SensorManager.SENSOR_DELAY_GAME) }
        onPauseOrDispose { sm.unregisterListener(l); GestureService.testing = false }
    }
    var showOk by remember { mutableStateOf(false) }
    LaunchedEffect(lastHit) { if (lastHit > 0) { showOk = true; delay(1500); showOk = false } }
    Panel(Modifier.padding(horizontal = Space.l).padding(top = Space.l)) {
        Text("Try it here", style = MaterialTheme.typography.titleMedium)
        Text("Flick twice. While this screen is open, Quick entry won't open.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.size(Space.m))
        Meter(strength, warnAt = 2f, color = if (showOk) LocalSemantic.current.income else MaterialTheme.colorScheme.primary)
        Spacer(Modifier.size(Space.s))
        Text(if (showOk) "Recognised. This would open Quick entry." else if (hits > 0) "Recognised $hits ${if (hits == 1) "time" else "times"}" else "Waiting for a double flick…",
            style = MaterialTheme.typography.bodyMedium, color = if (showOk) LocalSemantic.current.income else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

// ===================================================================== Google Sheets + PC app

@Composable
fun SheetsScreen(onBack: () -> Unit, snack: (String) -> Unit) {
    val ctx = LocalContext.current
    val s by Prefs.state.collectAsState()
    var url by remember { mutableStateOf(s.sheetsUrl) }
    var testing by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    var syncing by remember { mutableStateOf(false) }
    val pending by remember { Repo.live { unsyncedCount() } }.collectAsState(initial = 0)
    val scope = rememberCoroutineScope()
    val id = remember { Sheets.rattleId() }
    val valid = url.trim().startsWith("https://script.google.com/") && url.contains("/exec")
    val urlError = url.isNotBlank() && !valid
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val connected = s.sheetsOn && s.sheetsUrl.isNotBlank()

    SubPage("Google Sheets & PC", onBack) {
        Hint("Keep your ledger in your own Google Sheet and use Rattle on your PC. Changes go both ways. One Rattle ID links your phone, the sheet and the PC.")
        Group("Your Rattle ID") {
            Column(Modifier.padding(Space.l)) {
                Text(id, style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum", letterSpacing = androidx.compose.ui.unit.TextUnit(2f, androidx.compose.ui.unit.TextUnitType.Sp)))
                Text("You'll type this on your PC. Keep it private, like a password.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.size(Space.s))
                SecondaryButton("Copy ID", { clipboard.setText(androidx.compose.ui.text.AnnotatedString(id)); snack("Rattle ID copied") }, Modifier.fillMaxWidth())
            }
        }
        if (!connected) Group("Set up (once, about 5 minutes)") {
            Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("1.  Send the setup script to your PC (email or WhatsApp Web). Your Rattle ID is already inside it.", style = MaterialTheme.typography.bodyMedium)
                SecondaryButton("Send setup script to PC", {
                    val f = java.io.File(java.io.File(ctx.cacheDir, "exports").apply { mkdirs() }, "Rattle_sheet_script.txt")
                    f.writeText(Sheets.script(ctx))
                    com.dyk.rattle.reports.Reports.share(ctx, f, "text/plain", "Rattle – Google Sheets script")
                }, Modifier.fillMaxWidth())
                Text("2.  On the PC open sheets.new → Extensions → Apps Script. Delete what's there, paste the script, Save.", style = MaterialTheme.typography.bodyMedium)
                Text("3.  Deploy → New deployment → Web app. Execute as: Me. Who has access: Anyone. Deploy and copy the Web app URL.", style = MaterialTheme.typography.bodyMedium)
                Text("4.  Paste that URL below and tap Connect.", style = MaterialTheme.typography.bodyMedium)
            }
        }
        Group(if (connected) "Connection" else "Connect") {
            Column(Modifier.padding(Space.l)) {
                OutlinedTextField(
                    value = url, onValueChange = { url = it.trim(); result = null }, label = { Text("Web app URL") },
                    placeholder = { Text("https://script.google.com/macros/s/…/exec") }, singleLine = true, isError = urlError,
                    supportingText = { if (urlError) Text("Paste the Web app URL. It starts with https://script.google.com/ and ends with /exec") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done),
                    modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium,
                )
                Spacer(Modifier.size(Space.s))
                PrimaryButton(if (testing) "Connecting…" else if (connected) "Check connection" else "Connect", {
                    testing = true; result = null
                    scope.launch {
                        val r = withContext(Dispatchers.IO) { Sheets.test(url.trim()) }
                        testing = false
                        result = r.fold({ true to "Connected to your sheet" }, { false to (it.message ?: "Couldn't connect") })
                        if (r.isSuccess) {
                            Prefs.edit { putString("sheets_url", url.trim()); putBoolean("sheets_on", true); putLong("sheets_last_pull", 0) }
                            syncing = true
                            val sr = withContext(Dispatchers.IO) { Sheets.sync() }
                            syncing = false
                            sr.onSuccess { (a, b) -> snack("Synced · sent $a, received $b") }
                        }
                    }
                }, Modifier.fillMaxWidth(), enabled = valid && !testing)
                result?.let { (ok, msg) ->
                    Text(msg, style = MaterialTheme.typography.bodyMedium, color = if (ok) LocalSemantic.current.income else MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = Space.s))
                }
            }
            if (connected) {
                Divider()
                SwitchRow("Sync with this sheet", s.sheetsOn, { on -> Prefs.edit { putBoolean("sheets_on", on) }; if (on) Sheets.pullSoon() })
            }
        }
        if (connected) {
            Group("PC app") {
                Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Open your Web app URL in any browser on your PC and enter your Rattle ID. You can see, add, edit and delete entries there. Your phone picks up PC changes whenever you open Rattle.",
                        style = MaterialTheme.typography.bodyMedium)
                    SecondaryButton("Send PC link", {
                        ctx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(android.content.Intent.EXTRA_TEXT, "Rattle on PC: ${s.sheetsUrl}"), "Send the PC link").addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
                    }, Modifier.fillMaxWidth())
                }
            }
            Group("Status") {
                Column(Modifier.padding(Space.l)) {
                    Text(
                        when {
                            s.sheetsLastError.isNotBlank() -> "Last attempt failed: ${s.sheetsLastError}"
                            s.sheetsLastOk > 0 -> "Last synced ${Periods.dayLabel(s.sheetsLastOk).lowercase()} at ${Periods.time(s.sheetsLastOk)}"
                            else -> "Not synced yet"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (s.sheetsLastError.isNotBlank()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    )
                    Text(if (pending == 0) "Everything from this phone is in the sheet" else "$pending ${if (pending == 1) "change" else "changes"} waiting to send",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.size(Space.m))
                    PrimaryButton(if (syncing) "Syncing…" else "Sync now", {
                        syncing = true
                        scope.launch {
                            val r = withContext(Dispatchers.IO) { Sheets.sync() }
                            syncing = false
                            snack(r.fold({ (a, b) -> if (a + b == 0) "Already up to date" else "Sent $a, received $b" }, { "Sync failed: ${it.message}" }))
                        }
                    }, Modifier.fillMaxWidth(), enabled = !syncing, icon = Icons.Rounded.Sync)
                    Spacer(Modifier.size(Space.s))
                    TextButton(onClick = {
                        val f = java.io.File(java.io.File(ctx.cacheDir, "exports").apply { mkdirs() }, "Rattle_sheet_script.txt")
                        f.writeText(Sheets.script(ctx))
                        com.dyk.rattle.reports.Reports.share(ctx, f, "text/plain", "Rattle – Google Sheets script")
                    }) { Text("Send the latest script (after an update)") }
                }
            }
        }
    }
}

/**
 * Android 13+ blocks "Display over other apps", notification access and SMS for apps installed from an APK file
 * ("App was denied access") until the owner allows restricted settings once. This explains exactly how.
 */
@Composable
fun RestrictedHelp(onOpenSetting: () -> Unit, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Allow Rattle to pop up") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("If Android says \"App was denied access\" (restricted setting), do this once:", style = MaterialTheme.typography.bodyMedium)
                listOf(
                    "Tap Open app info below.",
                    "Tap ⋮ (top right) → Allow restricted settings, and confirm with your PIN or fingerprint.",
                    "Come back here and tap Open setting, then turn Rattle on.",
                ).forEachIndexed { i, t -> Text("${i + 1}.  $t", style = MaterialTheme.typography.bodyMedium) }
                Text("If you don't see ⋮ yet, tap Open setting once first (Android shows the block), then come back to app info.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = onOpenSetting) { Text("Open setting") } },
        dismissButton = {
            TextButton(onClick = {
                Perms.open(ctx, Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)))
            }) { Text("Open app info") }
        },
    )
}
