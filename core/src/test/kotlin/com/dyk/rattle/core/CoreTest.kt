package com.dyk.rattle.core

import java.time.LocalDate
import java.time.ZoneId
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CoreTest {
    @Test fun money() {
        assertEquals("₹0", Money.format(0))
        assertEquals("₹999", Money.format(99_900))
        assertEquals("₹1,000", Money.format(1_000_00))
        assertEquals("₹12,34,567.89", Money.format(1_234_567_89))
        assertEquals("₹1,00,000.50", Money.format(1_00_000_50))
        assertEquals("−₹250", Money.format(-25_000))
        assertEquals("+₹250", Money.format(25_000, signed = true))
        assertEquals("₹12.5K", Money.compact(12_500_00))
        assertEquals("₹3.2L", Money.compact(3_20_000_00))
        assertEquals("120.5", Money.plain(12_050))
        assertEquals("100", Money.plain(10_000))
        assertEquals("99.05", Money.plain(9_905))
    }

    @Test fun calc() {
        assertEquals(7_000L, Calc.paise("50+20"))
        assertEquals(10_450L, Calc.paise("120-15.5"))
        assertEquals(8_000L, Calc.paise("2*35+10"))
        assertEquals(125_000L, Calc.paise("1,250"))
        assertEquals(5_000L, Calc.paise("50+"))          // still typing
        assertNull(Calc.paise("abc"))
        assertNull(Calc.paise(""))
        assertNull(Calc.paise("10/0"))
        assertNull(Calc.paise("20-50"))                  // negative total is not an expense
        assertTrue(Calc.isExpression("50+20"))
        assertFalse(Calc.isExpression("-50"))
        assertFalse(Calc.isExpression("120"))
    }

    @Test fun categoryGuess() {
        assertEquals("FOOD", Categories.guess("Swiggy dinner"))
        assertEquals("TRANSPORT", Categories.guess("Petrol"))
        assertEquals("GROCERIES", Categories.guess("blinkit order"))
        assertEquals("BILLS", Categories.guess("Jio recharge"))
        assertNull(Categories.guess("gift for amma"))
        assertNull(Categories.guess(""))
        assertEquals("OTHER", Categories.builtIn("other")?.key)
    }

    @Test fun quickParse() {
        val a = assertNotNull(QuickParse.parse("120 lunch"))
        assertEquals(12_000L, a.amountPaise); assertEquals("Lunch", a.note); assertEquals("FOOD", a.category)
        val b = assertNotNull(QuickParse.parse("spent 1,250.50 on petrol"))
        assertEquals(125_050L, b.amountPaise); assertEquals("TRANSPORT", b.category)
        assertNull(QuickParse.parse("hello"))
    }

    @Test fun paymentSms() {
        val hdfc = assertNotNull(PaymentParser.parse("VM-HDFCBK", "Sent Rs.450.00 From HDFC Bank A/C *1234 To SWIGGY On 09/12/26 Ref 634512345678 Not You?"))
        assertEquals(45_000L, hdfc.amountPaise); assertEquals("HDFC Bank", hdfc.bank); assertEquals("1234", hdfc.accountLast4)
        assertEquals("SWIGGY", hdfc.merchant); assertEquals("FOOD", hdfc.category); assertFalse(hdfc.isCredit)
        val sbi = assertNotNull(PaymentParser.parse("AD-SBIUPI", "Dear UPI user A/C X5678 debited by 1,299.00 on date 08Dec26 trf to AMAZON PAY Refno 123456789012"))
        assertEquals(129_900L, sbi.amountPaise); assertEquals("SBI", sbi.bank)
        val gpay = assertNotNull(PaymentParser.parse("Google Pay", "₹120 paid to Ramesh Tea Stall"))
        assertEquals(12_000L, gpay.amountPaise); assertEquals("Ramesh Tea Stall", gpay.merchant)
        val credit = assertNotNull(PaymentParser.parse("VM-ICICIB", "Your A/c XX9012 is credited with Rs 5,000.00 on 01-Dec-26 by NEFT"))
        assertTrue(credit.isCredit)
        assertNull(PaymentParser.parse("VM-HDFCBK", "Your OTP for txn of Rs 500 is 123456. Do not share."))
        assertNull(PaymentParser.parse("VM-ICICIB", "Congratulations! You are pre-approved for a loan of Rs 5,00,000. Apply now"))
        assertNull(PaymentParser.parse("VM-AIRTEL", "Your bill of Rs 499 is due on 12 Dec. Pay now"))
        assertNull(PaymentParser.parse("X", "hello there how are you"))
    }

    @Test fun shakeDoubleFlickFires() {
        val d = ShakeDetector()
        var t = 0L
        var fired = false
        repeat(50) { d.onLinear(0f, 0.2f, 0f, t); t += 10 }               // still
        fun flick() { d.onLinear(0f, 25f, 0f, t); t += 60; d.onLinear(0f, -20f, 0f, t); t += 60; repeat(5) { d.onLinear(0f, 0.3f, 0f, t); t += 10 } }
        flick(); t += 200
        d.onLinear(0f, 25f, 0f, t); t += 60
        fired = d.onLinear(0f, -20f, 0f, t)
        assertTrue(fired, "two quick flicks from stillness should fire")
    }

    @Test fun shakeIgnoresWalkingAndRunning() {
        // walking ~2 steps/s with ~8 m/s² peaks, running ~3 steps/s with ~14 m/s² peaks (sampled at 50 Hz)
        for ((hz, amp) in listOf(2.0 to 8f, 3.0 to 14f)) {
            val d = ShakeDetector()
            var fired = false
            for (i in 0 until 50 * 60) { // one minute
                val t = i * 20L
                val v = (amp * kotlin.math.sin(2 * Math.PI * hz * t / 1000.0)).toFloat()
                if (d.onLinear(v * 0.3f, v, v * 0.2f, t)) fired = true
            }
            assertFalse(fired, "rhythmic motion at $hz Hz / $amp m/s² must not fire")
        }
    }

    @Test fun volumeChordTwiceFires() {
        val v = VolumeChord()
        assertFalse(v.onPress(true, 0)); assertFalse(v.onPress(false, 80))      // first chord
        assertFalse(v.onPress(true, 500)); assertTrue(v.onPress(false, 560))     // second chord
    }
    @Test fun volumeChordIgnoresSingleKeysAndSlowPresses() {
        val v = VolumeChord()
        repeat(6) { i -> assertFalse(v.onPress(true, i * 400L)) }                 // volume up only
        val w = VolumeChord()
        assertFalse(w.onPress(true, 0)); assertFalse(w.onPress(false, 900))       // too far apart: not a chord
        assertFalse(w.onPress(true, 1800)); assertFalse(w.onPress(false, 2700))
        val x = VolumeChord()
        assertFalse(x.onPress(true, 0)); assertFalse(x.onPress(false, 50))
        assertFalse(x.onPress(true, 3000)); assertFalse(x.onPress(false, 3050))   // second chord too late
    }

    @Test fun togetherRouting() {
        assertEquals("Phone · Asha", Together.tag(" Asha "))
        assertEquals("Phone", Together.tag(""))
        assertFalse(Together.isTheirs("Phone · Ravi", "", true))        // sharing off: unchanged behaviour
        assertFalse(Together.isTheirs("Phone · Asha", "asha", true))    // my own row, any case
        assertTrue(Together.isTheirs("Phone · Ravi", "Asha", true))     // partner's row
        assertFalse(Together.isTheirs("PC", "Asha", true))              // owner keeps PC rows
        assertTrue(Together.isTheirs("PC", "Ravi", false))              // joiner: PC rows are the owner's
        assertTrue(Together.isTheirs("Phone", "Ravi", false))
    }

    @Test fun calculatorFull() {
        fun e(x: String) = Calc.evaluate(x)
        assertEquals(14.0, e("2+3*4")); assertEquals(20.0, e("(2+3)*4")); assertEquals(20.0, e("(2+3)×4"))
        assertEquals(590.0, e("500+18%")); assertEquals(450.0, e("500-10%")); assertEquals(36.0, e("200×18%"))
        assertEquals(0.5, e("50%")); assertEquals(-5.0, e("-(2+3)")); assertEquals(150.0, e("450÷3"))
        assertEquals(1250.5, e("1,250.5")); assertEquals(5.0, e("(2+3")) // unclosed bracket is closed
        assertNull(e("5/0")); assertNull(e("5+")); assertNull(e("()")); assertNull(e("2)"))
    }

    @Test fun sheetCheckExplainsFailures() {
        fun d(code: Int, body: String, url: String = "https://script.googleusercontent.com/macros/echo") = SheetCheck.diagnose(code, body, url)
        assertNull(d(200, """{"status":"success","message":"Rattle sheet connected","app":"Rattle"}"""))
        assertTrue(d(200, "<html><title>Sign in - Google Accounts</title>", "https://accounts.google.com/v3/signin/identifier")!!.contains("Anyone"))
        assertTrue(d(200, "<title>Error</title><div>Authorization is required to perform that action.</div>")!!.contains("authorizeDrive"))
        assertTrue(d(404, "<title>Page not found</title>")!!.contains("Manage deployments"))
        assertTrue(d(200, """{"status":"error","message":"Unauthorized"}""")!!.contains("different Rattle ID"))
        assertTrue(d(200, "<title>Error</title>Script function not found: doGet")!!.contains("different code"))
        assertTrue(d(200, "<html><title>Something else</title></html>")!!.contains("Something else"))
    }

    @Test fun shakeCooldown() {
        val d = ShakeDetector()
        var t = 0L
        var count = 0
        repeat(50) { d.onLinear(0f, 0.2f, 0f, t); t += 10 }
        // vigorous shaking for 2 seconds fires once, not repeatedly
        repeat(40) { i -> if (d.onLinear(0f, if (i % 2 == 0) 25f else -25f, 0f, t)) count++; t += 50 }
        assertEquals(1, count)
    }

    @Test fun periodsLabel() {
        Periods.zone = ZoneId.of("Asia/Kolkata")
        val today = LocalDate.of(2026, 12, 9)
        assertEquals("Today", Periods.dayLabel(Periods.millis(today) + 3_600_000, today))
        assertEquals("Yesterday", Periods.dayLabel(Periods.millis(today.minusDays(1)), today))
        assertEquals("Mon, 7 Dec", Periods.dayLabel(Periods.millis(today.minusDays(2)), today))
        assertEquals("Fri, 3 Jan 2025", Periods.dayLabel(Periods.millis(LocalDate.of(2025, 1, 3)), today))
    }

    @Test fun receipts() {
        val r1 = ReceiptParser.parse("""
            HOTEL SARAVANA BHAVAN
            GSTIN 33ABCDE1234F1Z5
            Bill No: 4521  Date: 09/12/2026
            Masala Dosa   1   120.00
            Filter Coffee 2    80.00
            Sub Total          200.00
            CGST 2.5%            5.00
            SGST 2.5%            5.00
            Grand Total        210.00
            Thank you visit again
        """.trimIndent())
        assertEquals(21_000L, r1.totalPaise); assertEquals("Hotel Saravana Bhavan", r1.merchant); assertEquals("FOOD", r1.category)

        val r2 = ReceiptParser.parse("DMart\nRice 5kg 425.50\nOil 1L 160.00\nTotal Items 2\nNet Amount\n585.50\nCash 600.00\nChange 14.50")
        assertEquals(58_550L, r2.totalPaise)

        val r3 = ReceiptParser.parse("Petrol Pump\nHPCL\nRate 102.50\nVolume 9.76\nAmount 1,000.00")
        assertEquals(1_000_00L, r3.totalPaise)

        assertNull(ReceiptParser.parse("hello world").totalPaise)
    }

    @Test fun atmIsTransfer() {
        val a = assertNotNull(PaymentParser.parse("VM-SBIINB", "Rs.2000 withdrawn at ATM S1AW0123 from A/c XX5678 on 10Dec26. Avl Bal Rs 12,000"))
        assertTrue(a.isAtm); assertEquals(2_000_00L, a.amountPaise)
        val b = assertNotNull(PaymentParser.parse("VM-HDFCBK", "Sent Rs.450.00 From HDFC Bank A/C *1234 To SWIGGY On 10/12/26"))
        assertFalse(b.isAtm)
    }

    @Test fun vaultRoundTrip() {
        val data = "ledger ₹ data".toByteArray()
        val enc = Vault.encrypt(data, "s3cret".toCharArray(), iterations = 20_000)
        assertTrue(enc.copyOfRange(0, 4).contentEquals("RTL3".toByteArray()))
        assertTrue(Vault.decrypt(enc, "s3cret".toCharArray()).contentEquals(data))
        var wrong = false
        try { Vault.decrypt(enc, "nope".toCharArray()) } catch (e: Vault.WrongPassword) { wrong = true }
        assertTrue(wrong, "wrong password must be rejected")
        var notBackup = false
        try { Vault.decrypt("hello world, this is not a backup file at all".toByteArray(), "x".toCharArray()) } catch (e: IllegalArgumentException) { notBackup = true }
        assertTrue(notBackup)
    }

    @Test fun tables() {
        assertEquals("'=1+1", Tables.safe("=1+1"))
        assertEquals("\"'@cmd\"", Tables.csvCell("@cmd"))
        assertEquals("\"say \"\"hi\"\"\"", Tables.csvCell("say \"hi\""))
        assertEquals("12.5", Tables.csvCell(12.5))
        assertEquals("AA", Tables.col(26))
        val out = java.io.ByteArrayOutputStream()
        Tables.xlsx(out, listOf(Sheet("Summary", listOf(listOf("A", "B"), listOf("x", 1.5)), listOf(10, 10))))
        val names = java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(out.toByteArray())).use { z -> generateSequence { z.nextEntry?.name }.toList() }
        assertTrue("xl/worksheets/sheet1.xml" in names && "[Content_Types].xml" in names)
    }

    @Test fun recurringDetection() {
        val today = LocalDate.of(2026, 12, 10)
        fun p(note: String, rs: Long, y: Int, m: Int, d: Int, cat: String = "BILLS") = PastPayment(note, rs * 100, LocalDate.of(y, m, d), cat)
        val pays = listOf(
            p("Netflix", 649, 2026, 9, 5), p("NETFLIX", 649, 2026, 10, 5), p("Netflix", 649, 2026, 11, 6), p("Netflix", 649, 2026, 12, 5),
            p("House rent", 15000, 2026, 10, 1), p("House rent", 15000, 2026, 11, 2), p("house rent", 15500, 2026, 12, 1),
            p("Swiggy", 300, 2026, 10, 3, "FOOD"), p("Swiggy", 900, 2026, 11, 20, "FOOD"), p("Swiggy", 120, 2026, 12, 8, "FOOD"),  // amounts vary
            p("Gym", 1000, 2026, 6, 1), p("Gym", 1000, 2026, 7, 1), p("Gym", 1000, 2026, 8, 1),  // stopped
            p("Petrol", 500, 2026, 11, 2), p("Petrol", 500, 2026, 12, 2),  // only 2 months
        )
        val g = Recurring.find(pays, today)
        assertEquals(listOf("house rent", "netflix"), g.map { it.key })
        assertEquals(15_000_00L, g[0].amountPaise); assertEquals(1, g[0].day)
        assertEquals(649_00L, g[1].amountPaise); assertEquals(5, g[1].day); assertEquals(4, g[1].months)
        assertEquals(listOf("house rent"), Recurring.find(pays, today, skip = setOf("netflix")).map { it.key })
    }

    @Test fun goalsPerMonth() {
        val today = LocalDate.of(2026, 12, 10)
        assertEquals(5_000_00L, Goals.perMonth(20_000_00, 5_000_00, today, LocalDate.of(2027, 2, 28)))   // 15k over Dec, Jan, Feb
        assertEquals(0L, Goals.perMonth(1_000_00, 1_000_00, today, LocalDate.of(2027, 1, 1)))
        assertEquals(1_000_00L, Goals.perMonth(1_000_00, 0, today, LocalDate.of(2026, 11, 1)))             // overdue: all now
        assertNull(Goals.perMonth(1_000_00, 0, today, null))
    }
}
