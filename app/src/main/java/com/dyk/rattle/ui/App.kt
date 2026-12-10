package com.dyk.rattle.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import com.dyk.rattle.core.Money
import com.dyk.rattle.data.Expense
import com.dyk.rattle.data.Prefs
import com.dyk.rattle.data.Repo
import com.dyk.rattle.data.Source
import com.dyk.rattle.ui.entry.EntryForm
import com.dyk.rattle.ui.home.HomeScreen
import com.dyk.rattle.ui.insights.InsightsScreen
import com.dyk.rattle.ui.ledger.LedgerScreen
import com.dyk.rattle.ui.settings.AboutScreen
import com.dyk.rattle.ui.settings.BudgetsScreen
import com.dyk.rattle.ui.settings.CaptureScreen
import com.dyk.rattle.ui.settings.CategoriesScreen
import com.dyk.rattle.ui.settings.SettingsScreen
import com.dyk.rattle.ui.settings.SheetsScreen
import com.dyk.rattle.ui.settings.WalletsScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class Tab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    LEDGER("Ledger", Icons.AutoMirrored.Rounded.ReceiptLong),
    INSIGHTS("Insights", Icons.Rounded.Insights),
    PLAN("Plan", Icons.Rounded.EventNote),
    SETTINGS("Settings", Icons.Rounded.Settings),
}

/** Screens opened from Settings (or from Home cards). */
object Sub {
    const val WALLETS = "wallets"
    const val CATEGORIES = "categories"
    const val BUDGETS = "budgets"
    const val CAPTURE = "capture"
    const val SHEETS = "sheets"
    const val TOGETHER = "together"
    const val CALC = "calc"
    const val ABOUT = "about"
    const val BACKUP = "backup"
    const val HELP = "help"
    const val SECURITY = "security"
}

/** Shared app-level actions handed to screens. */
class AppActions(
    val add: () -> Unit,
    val open: (Expense) -> Unit,
    val go: (String) -> Unit,
    val tab: (Tab) -> Unit,
    val snack: (String) -> Unit,
    val deleted: (Expense) -> Unit,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RattleRoot(startTab: Tab = Tab.HOME, startSub: String? = null) {
    var tab by rememberSaveable { mutableStateOf(startTab) }
    var sub by rememberSaveable { mutableStateOf(startSub) }
    var sheetOpen by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Expense?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val currency = Prefs.state.collectAsState().value.currency

    LaunchedEffect(startTab, startSub) { tab = startTab; if (startSub != null) sub = startSub }

    val actions = remember {
        AppActions(
            add = { editing = null; sheetOpen = true },
            open = { e -> editing = e; sheetOpen = true },
            go = { s -> sub = s },
            tab = { t -> sub = null; tab = t },
            snack = { msg -> scope.launch { snackbar.currentSnackbarData?.dismiss(); snackbar.showSnackbar(msg, duration = SnackbarDuration.Short) } },
            deleted = { e ->
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val r = snackbar.showSnackbar("Deleted ${Money.format(e.amount, currency)}", actionLabel = "Undo", duration = SnackbarDuration.Long)
                    if (r == SnackbarResult.ActionPerformed) withContext(Dispatchers.IO) { Repo.restore(e) }
                }
            },
        )
    }

    BackHandler(enabled = sub != null) { sub = null }
    BackHandler(enabled = sub == null && tab != Tab.HOME) { tab = Tab.HOME }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            if (sub == null) NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t, onClick = { tab = t },
                        icon = { Icon(t.icon, null) }, label = { Text(t.label, style = MaterialTheme.typography.labelMedium) },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = MaterialTheme.colorScheme.primaryContainer),
                    )
                }
            }
        },
        floatingActionButton = {
            if (sub == null && (tab == Tab.HOME || tab == Tab.LEDGER)) {
                ExtendedFloatingActionButton(
                    onClick = actions.add, icon = { Icon(Icons.Rounded.Add, null) }, text = { Text("Add expense") },
                    containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = MaterialTheme.shapes.large,
                )
            }
        },
        contentWindowInsets = WindowInsets(0),
        containerColor = MaterialTheme.colorScheme.background,
    ) { pad: PaddingValues ->
        AnimatedContent(
            targetState = sub ?: tab.name,
            transitionSpec = {
                if (sub != null) (slideInHorizontally(tween(220)) { it / 6 } + fadeIn(tween(220))) togetherWith fadeOut(tween(120))
                else fadeIn(tween(180)) togetherWith fadeOut(tween(120))
            },
            label = "screen",
            modifier = Modifier.fillMaxSize(),
        ) { key ->
            when (key) {
                Sub.WALLETS -> WalletsScreen(onBack = { sub = null })
                Sub.CATEGORIES -> CategoriesScreen(onBack = { sub = null })
                Sub.BUDGETS -> BudgetsScreen(onBack = { sub = null })
                Sub.CAPTURE -> CaptureScreen(onBack = { sub = null })
                Sub.SHEETS -> SheetsScreen(onBack = { sub = null }, snack = actions.snack)
                Sub.TOGETHER -> com.dyk.rattle.ui.settings.TogetherScreen(onBack = { sub = null }, snack = actions.snack)
                Sub.CALC -> com.dyk.rattle.ui.settings.CalculatorScreen(onBack = { sub = null }, snack = actions.snack)
                Sub.ABOUT -> AboutScreen(onBack = { sub = null })
                Sub.BACKUP -> com.dyk.rattle.ui.settings.BackupScreen(onBack = { sub = null }, snack = actions.snack)
                Sub.HELP -> com.dyk.rattle.ui.settings.HelpScreen(onBack = { sub = null })
                Tab.PLAN.name -> com.dyk.rattle.ui.plan.PlanScreen(pad, actions)
                Tab.LEDGER.name -> LedgerScreen(pad, actions)
                Tab.INSIGHTS.name -> InsightsScreen(pad, actions)
                Tab.SETTINGS.name -> SettingsScreen(pad, actions)
                else -> if (key.startsWith("trip:")) com.dyk.rattle.ui.plan.TripScreen(key.removePrefix("trip:"), onBack = { sub = null }, app = actions)
                    else HomeScreen(pad, actions)
            }
        }
    }

    if (sheetOpen) {
        val state = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { sheetOpen = false; editing = null },
            sheetState = state,
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            EntryForm(
                initial = editing,
                source = Source.MANUAL,
                onClose = { scope.launch { state.hide(); sheetOpen = false; editing = null } },
                onDone = { saved, deleted ->
                    scope.launch { state.hide(); sheetOpen = false; editing = null }
                    if (deleted != null) actions.deleted(deleted)
                    else if (saved != null) actions.snack("Saved " + Money.format(saved.amount, currency))
                },
            )
        }
    }
}
