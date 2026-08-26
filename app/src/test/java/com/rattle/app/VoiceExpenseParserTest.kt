package com.rattle.app

import com.rattle.app.data.local.WalletEntity
import com.rattle.app.data.model.ExpenseCategory
import com.rattle.app.util.VoiceExpenseParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class VoiceExpenseParserTest {

    private val wallets = listOf(
        WalletEntity(id = 1, name = "Cash", isDefault = true),
        WalletEntity(id = 2, name = "Bank", isDefault = false),
        WalletEntity(id = 3, name = "Card", isDefault = false)
    )

    @Test
    fun testParseSimpleExpense() {
        val result = VoiceExpenseParser.parse("Lunch 150", wallets)
        assertEquals(150.0, result.amount)
        assertEquals(ExpenseCategory.FOOD, result.category)
    }

    @Test
    fun testParseTransportWithWallet() {
        val result = VoiceExpenseParser.parse("Taxi to office 45.50 on Card", wallets)
        assertEquals(45.50, result.amount)
        assertEquals(ExpenseCategory.TRANSPORT, result.category)
        assertEquals(3L, result.walletId)
    }

    @Test
    fun testParseBillsWithWordNumber() {
        val result = VoiceExpenseParser.parse("Fifty electricity bill on Bank", wallets)
        assertEquals(50.0, result.amount)
        assertEquals(ExpenseCategory.BILLS, result.category)
        assertEquals(2L, result.walletId)
    }

    @Test
    fun testParseHealthShopping() {
        val result = VoiceExpenseParser.parse("Medicine 80 pharmacy", wallets)
        assertEquals(80.0, result.amount)
        assertEquals(ExpenseCategory.HEALTH, result.category)
    }

    @Test
    fun testParseQuantityVsAmount() {
        val result1 = VoiceExpenseParser.parse("Bought 2 coffees for 250", wallets)
        assertEquals(250.0, result1.amount)
        assertEquals(ExpenseCategory.FOOD, result1.category)

        val result2 = VoiceExpenseParser.parse("Spent 500 on 3 items", wallets)
        assertEquals(500.0, result2.amount)

        val result3 = VoiceExpenseParser.parse("2 burgers 340 rs", wallets)
        assertEquals(340.0, result3.amount)
        assertEquals(ExpenseCategory.FOOD, result3.category)
    }
}
