package com.rattle.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rattle.app.data.local.BudgetEntity
import com.rattle.app.data.model.ExpenseCategory
import com.rattle.app.ui.theme.BrassGold
import com.rattle.app.ui.theme.BrassGoldDark
import com.rattle.app.ui.theme.NavyCard
import com.rattle.app.ui.theme.NavyCardBorder
import com.rattle.app.ui.theme.NavyDeep
import com.rattle.app.ui.theme.NavySurface
import com.rattle.app.ui.theme.PaperCream
import com.rattle.app.ui.theme.PaperCreamDark
import com.rattle.app.ui.theme.PaperLine
import java.util.Locale

@Composable
fun EditBudgetDialog(
    budgets: List<BudgetEntity>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSaveBudget: (category: String?, limit: Double) -> Unit,
    onDeleteBudget: (budgetId: Long) -> Unit
) {
    val overall = budgets.firstOrNull { it.category.isNullOrEmpty() }
    var overallLimitText by remember {
        mutableStateOf(if (overall != null && overall.monthlyLimit > 0) String.format(Locale.US, "%.0f", overall.monthlyLimit) else "")
    }

    val catLimits = remember {
        val map = mutableStateMapOf<String, String>()
        budgets.filter { !it.category.isNullOrEmpty() }.forEach { b ->
            b.category?.let { cat ->
                map[cat] = String.format(Locale.US, "%.0f", b.monthlyLimit)
            }
        }
        map
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = NavySurface,
        title = {
            Text(
                text = "MONTHLY BUDGETS",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                color = BrassGold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Overall Monthly Limit",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = PaperCream
                )
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = overallLimitText,
                    onValueChange = { overallLimitText = it },
                    placeholder = { Text("e.g. 20000", color = Color(0xFF64748B)) },
                    prefix = { Text(currencySymbol, fontFamily = FontFamily.Monospace, color = BrassGold) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = BrassGold,
                        unfocusedBorderColor = NavyCardBorder,
                        focusedTextColor = PaperCream,
                        unfocusedTextColor = PaperCream
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = "Category Limits (Optional)",
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    color = PaperCream
                )
                Spacer(modifier = Modifier.height(8.dp))

                ExpenseCategory.entries.forEach { category ->
                    val textVal = catLimits[category.displayName] ?: ""

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(category.color)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = category.displayName,
                            fontSize = 13.sp,
                            color = PaperCream,
                            modifier = Modifier.width(80.dp)
                        )

                        OutlinedTextField(
                            value = textVal,
                            onValueChange = { input ->
                                catLimits[category.displayName] = input
                            },
                            placeholder = { Text("No limit", color = Color(0xFF64748B), fontSize = 12.sp) },
                            prefix = { Text(currencySymbol, fontFamily = FontFamily.Monospace, color = BrassGold, fontSize = 12.sp) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = BrassGold,
                                unfocusedBorderColor = NavyCardBorder,
                                focusedTextColor = PaperCream,
                                unfocusedTextColor = PaperCream
                            ),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val overallVal = overallLimitText.toDoubleOrNull()
                    if (overallVal != null && overallVal > 0) {
                        onSaveBudget(null, overallVal)
                    } else if (overall != null) {
                        onDeleteBudget(overall.id)
                    }

                    ExpenseCategory.entries.forEach { category ->
                        val catVal = catLimits[category.displayName]?.toDoubleOrNull()
                        val existing = budgets.firstOrNull { it.category == category.displayName }
                        if (catVal != null && catVal > 0) {
                            onSaveBudget(category.displayName, catVal)
                        } else if (existing != null) {
                            onDeleteBudget(existing.id)
                        }
                    }

                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = BrassGold,
                    contentColor = NavyDeep
                )
            ) {
                Text("Save Budgets", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = Color(0xFF94A3B8))
            }
        }
    )
}
