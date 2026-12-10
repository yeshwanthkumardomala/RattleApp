package com.dyk.rattle.ui.ledger

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dyk.rattle.core.Categories
import com.dyk.rattle.core.Money
import com.dyk.rattle.core.Periods
import com.dyk.rattle.data.Category
import com.dyk.rattle.data.Expense
import com.dyk.rattle.data.Kind
import com.dyk.rattle.data.Source
import com.dyk.rattle.data.Wallet
import com.dyk.rattle.ui.kit.CategoryBadge
import com.dyk.rattle.ui.theme.LocalSemantic
import com.dyk.rattle.ui.theme.Space
import com.dyk.rattle.ui.theme.tabular

@Composable
fun ExpenseRow(
    e: Expense,
    cats: Map<String, Category>,
    wallets: Map<Long, Wallet>,
    currency: String,
    onClick: () -> Unit,
    showDay: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val transfer = e.kind == Kind.TRANSFER
    val cat = cats[e.category]
    val label = if (transfer) "Transfer" else cat?.label ?: Categories.builtIn(e.category)?.label ?: e.category
    val title = e.note.ifBlank { label }
    val meta = buildList {
        if (transfer) add("${wallets[e.walletId]?.name ?: "?"} → ${wallets[e.toWalletId]?.name ?: "?"}")
        else {
            if (e.note.isNotBlank()) add(label)
            wallets[e.walletId]?.let { add(it.name) }
        }
        add(if (showDay) Periods.dayLabel(e.ts) else Periods.time(e.ts))
        if (e.trip.isNotBlank()) add(e.trip)
        if (e.receipt != null) add("receipt")
        when (e.source) { Source.SMS -> add("via SMS"); Source.NOTIFICATION -> add("via app alert"); Source.SHAKE -> add("via shake"); Source.VOICE -> add("via voice"); Source.VOLUME -> add("via volume keys") }
    }.joinToString(" · ")
    val income = e.kind == Kind.INCOME
    val amountText = Money.format(e.amount, currency, signed = income)
    Row(
        modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(onClick = onClick)
            .padding(horizontal = Space.page, vertical = Space.m)
            .semantics(mergeDescendants = true) { contentDescription = "$title, $amountText, $meta" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CategoryBadge(if (transfer) "transfer" else cat?.icon ?: Categories.builtIn(e.category)?.icon ?: "custom", if (transfer) 0xFF5B605C else cat?.color ?: 0xFF7A7468)
        Spacer(Modifier.width(Space.m))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(meta, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(Space.m))
        Text(amountText, style = MaterialTheme.typography.titleMedium.tabular,
            color = when { income -> LocalSemantic.current.income; transfer -> MaterialTheme.colorScheme.onSurfaceVariant; else -> MaterialTheme.colorScheme.onSurface }, maxLines = 1)
    }
}
