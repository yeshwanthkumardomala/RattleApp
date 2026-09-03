package com.rattle.app

import com.rattle.app.data.model.ExpenseCategory
import com.rattle.app.util.ReceiptScannerHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class ReceiptScannerHelperTest {

    @Test
    fun testIndianRestaurantBillWithTaxesAndServiceCharge() {
        val receiptText = """
            PARADISE BIRYANI RESTAURANT
            Road No 36, Jubilee Hills, Hyderabad
            GSTIN: 36AAAAA0000A1Z5
            Date: 31/08/2026 Time: 20:15
            Table: 12  Order: #8491
            --------------------------------
            1. Mutton Biryani        450.00
            2. Chicken Tikka Kebab   380.00
            3. Butter Naan (2 pcs)   120.00
            4. Fresh Lime Soda        90.00
            --------------------------------
            SUB TOTAL:              1040.00
            CGST (2.5%):              26.00
            SGST (2.5%):              26.00
            Service Charge (5%):      52.00
            ROUND OFF:                 0.00
            NET PAYABLE:          ₹ 1,144.00
            --------------------------------
            Thank you! Visit Again!
        """.trimIndent()

        val result = ReceiptScannerHelper.extractReceiptDetailsFromText(receiptText)
        assertNotNull(result.amount)
        assertEquals(1144.00, result.amount!!, 0.01)
        assertEquals("PARADISE BIRYANI RESTAURANT", result.merchantName)
        assertEquals(ExpenseCategory.FOOD, result.suggestedCategory)
    }

    @Test
    fun testSupermarketBillWithDiscountsAndSavings() {
        val receiptText = """
            DMART SUPERMARKET
            Avenue Supermarts Ltd
            Tel: 9876543210
            Tax Invoice / Bill of Supply
            --------------------------------
            1. Fortune Sunlite Oil   185.00
            2. Basmati Rice 5kg      420.00
            3. Tata Salt 1kg          28.00
            4. Maggi Noodles Pack     96.00
            --------------------------------
            Total Items: 4
            Gross Amount:            729.00
            Discount Savings:        -65.00
            GRAND TOTAL:           ₹ 664.00
            Cash Tendered:          1000.00
            Change Due:              336.00
            --------------------------------
            You Saved ₹65.00 Today!
        """.trimIndent()

        val result = ReceiptScannerHelper.extractReceiptDetailsFromText(receiptText)
        assertNotNull(result.amount)
        assertEquals(664.00, result.amount!!, 0.01)
        assertEquals("DMART SUPERMARKET", result.merchantName)
        assertEquals(ExpenseCategory.FOOD, result.suggestedCategory)
    }

    @Test
    fun testPetrolBunkFuelReceipt() {
        val receiptText = """
            SHELL PETROL STATION
            NH 44 Highway, Bangalore
            Date: 2026-08-31
            Nozzle: 04  Fuel: SPEED PETROL
            Rate: ₹ 108.50 / Ltr
            Volume: 18.43 Ltr
            --------------------------------
            TOTAL AMOUNT:          ₹ 2,000.00
            --------------------------------
            Paid via UPI / Fastag
        """.trimIndent()

        val result = ReceiptScannerHelper.extractReceiptDetailsFromText(receiptText)
        assertNotNull(result.amount)
        assertEquals(2000.00, result.amount!!, 0.01)
        assertEquals("SHELL PETROL STATION", result.merchantName)
        assertEquals(ExpenseCategory.TRANSPORT, result.suggestedCategory)
    }

    @Test
    fun testPharmacyBill() {
        val receiptText = """
            APOLLO PHARMACY
            Retail Invoice
            Date: 31-08-2026
            --------------------------------
            Dolo 650 Strip (15 tab)   32.50
            Augmentin 625 Duo        204.00
            Azithral 500             118.00
            --------------------------------
            Total MRP:               354.50
            Discount:                  0.00
            AMOUNT DUE:            Rs. 354.50
            --------------------------------
            Get Well Soon!
        """.trimIndent()

        val result = ReceiptScannerHelper.extractReceiptDetailsFromText(receiptText)
        assertNotNull(result.amount)
        assertEquals(354.50, result.amount!!, 0.01)
        assertEquals("APOLLO PHARMACY", result.merchantName)
        assertEquals(ExpenseCategory.HEALTH, result.suggestedCategory)
    }

    @Test
    fun testThermalReceiptSplitLines() {
        val receiptText = """
            Starbucks Coffee
            Table 5
            1x Iced Caramel Macchiato
            1x Butter Croissant
            TOTAL
            $ 14.50
            THANK YOU
        """.trimIndent()

        val result = ReceiptScannerHelper.extractReceiptDetailsFromText(receiptText)
        assertNotNull(result.amount)
        assertEquals(14.50, result.amount!!, 0.01)
        assertEquals("Starbucks Coffee", result.merchantName)
        assertEquals(ExpenseCategory.FOOD, result.suggestedCategory)
    }
}
