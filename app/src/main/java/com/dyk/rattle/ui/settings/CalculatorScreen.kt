package com.dyk.rattle.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dyk.rattle.capture.Notifier
import com.dyk.rattle.core.Calc
import com.dyk.rattle.data.Source
import com.dyk.rattle.ui.kit.Group
import com.dyk.rattle.ui.kit.PrimaryButton
import com.dyk.rattle.ui.kit.SecondaryButton
import com.dyk.rattle.ui.theme.Space
import com.dyk.rattle.ui.theme.tabular
import java.text.NumberFormat
import java.util.Locale

private const val HISTORY_KEY = "calc_history"
private const val HISTORY_MAX = 20

/** Number for display: Indian grouping, up to 6 decimals, no trailing zeros. */
private fun show(v: Double): String = NumberFormat.getNumberInstance(Locale("en", "IN")).apply { maximumFractionDigits = 6 }.format(v)
/** Number for re-use in an expression or an amount field: plain, no grouping. */
private fun plain(v: Double): String = java.math.BigDecimal(v).setScale(6, java.math.RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

/**
 * Built-in calculator for quick sums: splits, GST, discounts. Brackets and shop-style percent ("500+18%" = 590).
 * The result can be logged as an expense in one tap; past calculations are kept for reference.
 */
@Composable
fun CalculatorScreen(onBack: () -> Unit, snack: (String) -> Unit) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val sp = remember { ctx.getSharedPreferences("rattle3", android.content.Context.MODE_PRIVATE) }
    var expr by remember { mutableStateOf("") }
    var history by remember { mutableStateOf(sp.getString(HISTORY_KEY, "").orEmpty().split('\n').filter { it.isNotBlank() }) }
    val result = Calc.evaluate(expr)
    val isExpr = expr.drop(1).any { it in "+-×÷%()" }

    fun saveHistory(h: List<String>) { history = h; sp.edit().putString(HISTORY_KEY, h.joinToString("\n")).apply() }
    fun press(k: String) {
        val last = expr.lastOrNull()
        expr = when (k) {
            "C" -> ""
            "⌫" -> expr.dropLast(1)
            "( )" -> {
                val open = expr.count { it == '(' } - expr.count { it == ')' }
                if (open > 0 && last != null && (last.isDigit() || last == ')' || last == '%')) "$expr)"
                else if (last != null && (last.isDigit() || last == ')' || last == '%')) "$expr×(" else "$expr("
            }
            "+", "−", "×", "÷" -> {
                val op = if (k == "−") "-" else k
                when {
                    expr.isEmpty() -> if (op == "-") "-" else expr
                    last != null && last in "+-×÷" -> expr.dropLast(1) + op
                    last == '(' -> if (op == "-") "$expr-" else expr
                    else -> expr + op
                }
            }
            "%" -> if (last != null && (last.isDigit() || last == ')')) "$expr%" else expr
            "." -> {
                val num = expr.takeLastWhile { it.isDigit() || it == '.' }
                if (num.contains('.')) expr else if (num.isEmpty()) expr + "0." else "$expr."
            }
            "=" -> {
                val r = result
                if (r == null || !isExpr) expr
                else { saveHistory((listOf("$expr = ${show(r)}") + history).take(HISTORY_MAX)); plain(r) }
            }
            else -> if (expr.length >= 60) expr else expr + k // digits
        }
    }

    SubPage("Calculator", onBack) {
        // ---- display
        Surface(Modifier.padding(horizontal = Space.page).fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainer) {
            Column(Modifier.padding(Space.l), horizontalAlignment = Alignment.End) {
                Text(expr.ifEmpty { "0" }, style = MaterialTheme.typography.headlineMedium.tabular, textAlign = TextAlign.End,
                    maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
                Text(when {
                    expr.isEmpty() -> " "
                    result == null -> "…"
                    else -> "= " + show(result)
                }, style = MaterialTheme.typography.titleLarge.tabular, color = MaterialTheme.colorScheme.primary, textAlign = TextAlign.End, modifier = Modifier.fillMaxWidth())
            }
        }
        Spacer(Modifier.size(Space.m))

        // ---- keypad
        val rows = listOf(
            listOf("C", "( )", "%", "÷"),
            listOf("7", "8", "9", "×"),
            listOf("4", "5", "6", "−"),
            listOf("1", "2", "3", "+"),
            listOf("0", ".", "⌫", "="),
        )
        Column(Modifier.padding(horizontal = Space.page), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            rows.forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { k ->
                        val op = k in listOf("÷", "×", "−", "+", "%", "( )")
                        val eq = k == "="
                        Surface(
                            Modifier.weight(1f).aspectRatio(1.6f).clickable { press(k) },
                            shape = MaterialTheme.shapes.medium,
                            color = when { eq -> MaterialTheme.colorScheme.primary; op || k == "C" -> MaterialTheme.colorScheme.secondaryContainer; else -> MaterialTheme.colorScheme.surfaceContainerHigh },
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(k, style = MaterialTheme.typography.titleLarge,
                                    color = when { eq -> MaterialTheme.colorScheme.onPrimary; op || k == "C" -> MaterialTheme.colorScheme.onSecondaryContainer; else -> MaterialTheme.colorScheme.onSurface })
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.size(Space.m))

        // ---- use the result
        val amount = result?.takeIf { it > 0 }
        Column(Modifier.padding(horizontal = Space.page), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton(if (amount != null) "Log ${show(amount)} as an expense" else "Log as an expense", {
                val a = amount ?: return@PrimaryButton
                ctx.startActivity(Notifier.quickEntryIntent(ctx, Source.MANUAL).putExtra("text", plain(Math.round(a * 100) / 100.0)))
            }, Modifier.fillMaxWidth(), enabled = amount != null)
            SecondaryButton("Copy result", {
                result?.let { clip.setText(AnnotatedString(plain(it))); snack("Copied ${show(it)}") }
            }, Modifier.fillMaxWidth(), enabled = result != null)
        }

        // ---- history
        if (history.isNotEmpty()) Group("Earlier calculations") {
            Column {
                history.forEachIndexed { i, h ->
                    if (i > 0) Divider()
                    Text(h, style = MaterialTheme.typography.bodyLarge.tabular, maxLines = 2, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().clickable { expr = h.substringAfter("= ").replace(",", "") }.padding(horizontal = Space.l, vertical = 12.dp))
                }
                Divider()
                TextButton(onClick = { saveHistory(emptyList()) }, modifier = Modifier.padding(horizontal = Space.s)) { Text("Clear history") }
            }
        }
        Hint("Tip: \"500+18%\" adds 18% (590), \"500−10%\" takes 10% off (450), \"200×18%\" is 18% of 200 (36). Tap an earlier result to use it again.")
    }
}
