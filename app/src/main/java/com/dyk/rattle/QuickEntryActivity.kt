package com.dyk.rattle

import android.app.KeyguardManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dyk.rattle.core.Money
import com.dyk.rattle.core.QuickParse
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.data.Repo
import com.dyk.rattle.data.Source
import com.dyk.rattle.ui.entry.EntryForm
import com.dyk.rattle.ui.entry.TodayLine
import com.dyk.rattle.ui.theme.RattleTheme
import kotlinx.coroutines.delay

/**
 * Quick entry popup: opened by a shake, the Quick Settings tile, the launcher shortcut or a notification.
 * The app you were in stays visible (dimmed) behind it. Tap outside or Back to close.
 */
class QuickEntryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Prefs.init(this); Repo.init(this)
        (getSystemService(KEYGUARD_SERVICE) as KeyguardManager).requestDismissKeyguard(this, null)
        val source = intent.getStringExtra("source") ?: Source.MANUAL
        getSystemService(android.app.NotificationManager::class.java).cancel(com.dyk.rattle.capture.Notifier.ID_QUICK)
        val text = intent.getStringExtra("text")
        // a shared bank SMS / UPI message reads best with the payment parser; plain text ("120 lunch") with QuickParse
        val payment = text?.let { com.dyk.rattle.core.PaymentParser.parse("", it) }
        val spoken = if (payment != null) com.dyk.rattle.core.QuickText(payment.amountPaise, payment.merchant, payment.category) else QuickParse.parse(text)
        val mode = intent.getStringExtra("mode")
        val receipt: android.net.Uri? = if (android.os.Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra("receipt", android.net.Uri::class.java)
            else @Suppress("DEPRECATION") intent.getParcelableExtra("receipt")

        setContent {
            val settings by Prefs.state.collectAsState()
            var visible by remember { mutableStateOf(false) }
            LaunchedEffect(Unit) { visible = true }
            fun close() { visible = false }
            LaunchedEffect(visible) { if (!visible) { delay(180); finish(); overridePendingTransition(0, 0) } }

            RattleTheme(settings.theme) {
                Box(
                    Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, indication = null) { close() },
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    AnimatedVisibility(visible, enter = slideInVertically(tween(220)) { it }, exit = slideOutVertically(tween(160)) { it }) {
                        Surface(
                            modifier = Modifier.fillMaxWidth().statusBarsPadding().padding(top = 48.dp)
                                .clickable(remember { MutableInteractionSource() }, indication = null) { /* keep taps inside */ },
                            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            tonalElevation = 2.dp,
                        ) {
                            Column(Modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(top = 12.dp)) {
                                EntryForm(
                                    initial = null,
                                    source = source,
                                    prefillAmount = spoken?.amountPaise,
                                    prefillNote = spoken?.note,
                                    prefillCategory = spoken?.category,
                                    prefillReceipt = receipt,
                                    startVoice = mode == "voice",
                                    startScan = mode == "scan",
                                    headerExtra = { TodayLine() },
                                    compact = true,
                                    onClose = { close() },
                                    onDone = { saved, _ ->
                                        if (saved != null) Toast.makeText(this@QuickEntryActivity, "Saved " + Money.format(saved.amount, settings.currency), Toast.LENGTH_SHORT).show()
                                        close()
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
