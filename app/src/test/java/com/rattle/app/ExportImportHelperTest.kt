package com.rattle.app

import com.rattle.app.data.local.BudgetEntity
import com.rattle.app.data.local.ExpenseEntity
import com.rattle.app.data.local.WalletEntity
import com.rattle.app.data.model.ExpenseWithWallet
import com.rattle.app.util.ExportImportHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExportImportHelperTest {

    @Test
    fun testGenerateCsv() {
        val wallet = WalletEntity(id = 1, name = "Cash", isDefault = true)
        val expense = ExpenseEntity(
            id = 10,
            amount = 45.50,
            category = "Food",
            walletId = 1,
            note = "Dinner with friends",
            timestamp = 1724457600000L,
            isSynced = true
        )
        val item = ExpenseWithWallet(expense = expense, wallet = wallet)

        val csv = ExportImportHelper.generateCsv(listOf(item), "₹")

        assertTrue(csv.contains("ID,Date,Time,Category,Wallet,Amount,Currency,Note,IsSynced"))
        assertTrue(csv.contains("45.5"))
        assertTrue(csv.contains("\"Food\""))
        assertTrue(csv.contains("\"Cash\""))
        assertTrue(csv.contains("\"Dinner with friends\""))
        assertTrue(csv.contains("true"))
    }

    @Test
    fun testJsonBackupAndRestore() {
        val wallets = listOf(
            WalletEntity(id = 1, name = "Cash", colorHex = "#D4AF37", isDefault = true, createdAt = 1000L),
            WalletEntity(id = 2, name = "Bank", colorHex = "#2A9D8F", isDefault = false, createdAt = 2000L)
        )
        val budgets = listOf(
            BudgetEntity(id = 1, category = null, monthlyLimit = 15000.0),
            BudgetEntity(id = 2, category = "Food", monthlyLimit = 4000.0)
        )
        val expenses = listOf(
            ExpenseEntity(
                id = 100,
                amount = 250.0,
                category = "Food",
                walletId = 1,
                note = "Groceries",
                timestamp = 3000L,
                isSynced = false
            )
        )

        val json = ExportImportHelper.generateJsonBackup(wallets, budgets, expenses)
        assertTrue(json.contains("\"app\": \"Rattle\""))

        val parsed = ExportImportHelper.parseJsonBackup(json)

        assertEquals(2, parsed.wallets.size)
        assertEquals("Cash", parsed.wallets[0].name)
        assertEquals(true, parsed.wallets[0].isDefault)
        assertEquals("Bank", parsed.wallets[1].name)

        assertEquals(2, parsed.budgets.size)
        assertEquals(null, parsed.budgets[0].category)
        assertEquals(15000.0, parsed.budgets[0].monthlyLimit, 0.001)
        assertEquals("Food", parsed.budgets[1].category)
        assertEquals(4000.0, parsed.budgets[1].monthlyLimit, 0.001)

        assertEquals(1, parsed.expenses.size)
        assertEquals(250.0, parsed.expenses[0].amount, 0.001)
        assertEquals("Food", parsed.expenses[0].category)
        assertEquals("Groceries", parsed.expenses[0].note)
    }
}
