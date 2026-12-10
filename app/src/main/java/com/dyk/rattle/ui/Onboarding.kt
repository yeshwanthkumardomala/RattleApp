package com.dyk.rattle.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dyk.rattle.ui.kit.PrimaryButton
import com.dyk.rattle.ui.theme.Space
import kotlinx.coroutines.launch

private class TourPage(val emoji: String, val title: String, val body: String, val points: List<String>)

private val PAGES = listOf(
    TourPage("📳", "Log a spend in two seconds",
        "Rattle is built for the moment right after you pay.",
        listOf("Flick your phone twice: Quick entry opens over any app", "Or press volume up + down together, twice", "Type the amount, tap Save. Done.")),
    TourPage("💬", "Less typing",
        "Rattle can fill entries in for you. Everything is read on your phone.",
        listOf("Bank SMS and UPI alerts become suggested entries", "Share a bill or UPI screenshot to read the amount", "Widget, Quick Settings tile and a built-in calculator")),
    TourPage("📊", "See where it went",
        "Four tabs keep everything in view.",
        listOf("Home: this month, budget left and a safe daily amount", "Ledger and Insights: every entry, trends and categories", "Plan: bills with one-tap Paid, and savings goals")),
    TourPage("🔒", "Private and backed up",
        "No account, no ads, no tracking. Your data stays yours.",
        listOf("Every night at 10 PM: summary, sheet sync and backup", "Encrypted backups you can restore on a new phone", "Together: share a ledger with your partner if you want")),
)

/** Four-screen intro shown on first launch (and from Help › Replay the intro). */
@Composable
fun OnboardingTour(onDone: () -> Unit) {
    val pager = rememberPagerState { PAGES.size }
    val scope = rememberCoroutineScope()
    val last = pager.currentPage == PAGES.lastIndex
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = Space.s), horizontalArrangement = Arrangement.End) {
                if (!last) TextButton(onClick = onDone) { Text("Skip") } else Spacer(Modifier.height(48.dp))
            }
            HorizontalPager(pager, Modifier.weight(1f)) { i ->
                val p = PAGES[i]
                Column(Modifier.fillMaxSize().padding(horizontal = Space.xxl), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(120.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape), contentAlignment = Alignment.Center) {
                        Text(p.emoji, fontSize = 54.sp)
                    }
                    Spacer(Modifier.height(Space.xxl))
                    Text(p.title, style = MaterialTheme.typography.headlineMedium, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(Space.s))
                    Text(p.body, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(Space.xl))
                    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(Space.l), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            p.points.forEach { pt ->
                                Row(verticalAlignment = Alignment.Top) {
                                    Box(Modifier.padding(top = 7.dp).size(7.dp).background(MaterialTheme.colorScheme.primary, CircleShape))
                                    Spacer(Modifier.width(Space.m))
                                    Text(pt, style = MaterialTheme.typography.bodyLarge)
                                }
                            }
                        }
                    }
                }
            }
            // dots
            Row(Modifier.fillMaxWidth().padding(vertical = Space.l), horizontalArrangement = Arrangement.Center) {
                PAGES.indices.forEach { i ->
                    val on = i == pager.currentPage
                    val w by animateDpAsState(if (on) 22.dp else 8.dp, label = "dot")
                    val c by animateColorAsState(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline, label = "dotc")
                    Box(Modifier.padding(horizontal = 4.dp).height(8.dp).width(w).background(c, CircleShape))
                }
            }
            PrimaryButton(if (last) "Start using Rattle" else "Next", {
                if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            }, Modifier.fillMaxWidth().padding(horizontal = Space.xl).padding(bottom = Space.l))
        }
    }
}
