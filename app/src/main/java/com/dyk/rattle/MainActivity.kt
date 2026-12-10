package com.dyk.rattle

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.dyk.rattle.capture.GestureService
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.reports.Reports
import com.dyk.rattle.sync.Sheets
import com.dyk.rattle.system.Lock
import com.dyk.rattle.system.Updater
import com.dyk.rattle.ui.RattleRoot
import com.dyk.rattle.ui.Tab
import com.dyk.rattle.ui.kit.PrimaryButton
import com.dyk.rattle.ui.theme.RattleTheme
import com.dyk.rattle.ui.theme.Space

class MainActivity : FragmentActivity() {
    private var startTab by mutableStateOf(Tab.HOME)
    private var startSub by mutableStateOf<String?>(null)
    private var locked by mutableStateOf(false)
    private var lockError by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        read(intent)
        setContent {
            val settings by Prefs.state.collectAsState()
            RattleTheme(settings.theme) {
                when {
                    locked -> LockScreen(lockError) { unlock() }
                    !settings.tourDone -> com.dyk.rattle.ui.OnboardingTour { Prefs.edit { putBoolean("tour_done", true) } }
                    else -> RattleRoot(startTab, startSub)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        read(intent)
    }

    override fun onResume() {
        super.onResume()
        // with the lock on, keep the ledger out of screenshots and the recent-apps preview
        if (Prefs.now.lockOn) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) else window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (Lock.needed(this)) { locked = true; unlock() } else locked = false
        GestureService.sync(this) // the service may have been stopped by the system; the app is in front now, so it may start
        Sheets.schedule()
        Sheets.pullSoon() // bring in entries added on the PC
        if (Prefs.now.autoUpdate) kotlin.concurrent.thread { Updater.check() }
    }

    override fun onStop() {
        super.onStop()
        if (!locked && Prefs.now.lockOn && Lock.unlockedAt > 0) Lock.unlockedAt = System.currentTimeMillis() // timeout counts from leaving the app
    }

    private fun unlock() {
        lockError = null
        Lock.prompt(this, onOk = { locked = false }, onFail = { lockError = it })
    }

    private fun read(i: Intent?) {
        startTab = when {
            i?.action == "com.dyk.rattle.LEDGER" -> Tab.LEDGER
            i?.getStringExtra("tab") == "plan" -> Tab.PLAN
            else -> Tab.HOME
        }
        startSub = i?.getStringExtra("sub")
        i?.getStringExtra("report")?.let { ym ->
            i.removeExtra("report")
            kotlin.concurrent.thread {
                runCatching { Reports.monthPdf(this, java.time.YearMonth.parse(ym)) }.onSuccess { f ->
                    runOnUiThread { Reports.share(this, f, "application/pdf", "$ym – Rattle report") }
                }
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun LockScreen(error: String?, onUnlock: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(Space.xxl),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
    ) {
        Image(painterResource(R.mipmap.ic_launcher), null, Modifier.size(72.dp).clip(RoundedCornerShape(18.dp)))
        Spacer(Modifier.size(Space.l))
        Text("Rattle is locked", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.size(Space.s))
        Text(error ?: "Use your fingerprint, face or screen lock to open it.", style = MaterialTheme.typography.bodyMedium,
            color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.size(Space.xl))
        PrimaryButton("Unlock", onUnlock, icon = Icons.Rounded.Fingerprint)
    }
}
