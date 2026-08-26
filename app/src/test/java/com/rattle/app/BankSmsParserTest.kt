package com.rattle.app

import com.rattle.app.data.model.ExpenseCategory
import com.rattle.app.util.BankSmsParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BankSmsParserTest {

    @Test
    fun testHdfcBankDebitSms() {
        val sms = "Rs.450.00 debited from HDFC Bank A/C **4821 on 26-AUG-26 to VPA swiggy@icici (UPI Ref: 423871928371). Avl Bal: Rs.14,210.00"
        val parsed = BankSmsParser.parse("VM-HDFCBK", sms)

        assertNotNull(parsed)
        assertEquals(450.0, parsed!!.amount, 0.01)
        assertEquals(ExpenseCategory.FOOD, parsed.category)
        assertEquals("HDFC", parsed.bankName)
        assertEquals("4821", parsed.accountLast4)
    }

    @Test
    fun testSbiDebitSms() {
        val sms = "Your A/C XXXXXX4821 Debited by Rs 150.00 on 26Aug26 transfer to Zomato UPI Ref 423871829102-SBI"
        val parsed = BankSmsParser.parse("SBIPSG", sms)

        assertNotNull(parsed)
        assertEquals(150.0, parsed!!.amount, 0.01)
        assertEquals(ExpenseCategory.FOOD, parsed.category)
        assertEquals("SBI", parsed.bankName)
        assertEquals("4821", parsed.accountLast4)
    }

    @Test
    fun testIciciDebitSms() {
        val sms = "Dear Customer, Acct XX123 debited with INR 1,200.00 on 26-Aug-26. Info: BIL*Amazon Pay. Avail Bal INR 5,430.00."
        val parsed = BankSmsParser.parse("ICICIB", sms)

        assertNotNull(parsed)
        assertEquals(1200.0, parsed!!.amount, 0.01)
        assertEquals(ExpenseCategory.SHOPPING, parsed.category)
        assertEquals("ICICI", parsed.bankName)
    }

    @Test
    fun testAxisBankUberSms() {
        val sms = "Axis Bank A/C XX4821 debited with INR 850.00 on 26-08-26 towards UBER INDIA. Avl Bal: INR 12,000.00."
        val parsed = BankSmsParser.parse("AXISBK", sms)

        assertNotNull(parsed)
        assertEquals(850.0, parsed!!.amount, 0.01)
        assertEquals(ExpenseCategory.TRANSPORT, parsed.category)
        assertEquals("Axis Bank", parsed.bankName)
        assertEquals("4821", parsed.accountLast4)
    }

    @Test
    fun testBlinkitPaymentSms() {
        val sms = "Paid ₹499 to Blinkit using Google Pay"
        val parsed = BankSmsParser.parse("PAYTM", sms)

        assertNotNull(parsed)
        assertEquals(499.0, parsed!!.amount, 0.01)
        assertEquals(ExpenseCategory.FOOD, parsed.category)
    }

    @Test
    fun testOtpRejection() {
        val otpSms = "Your HDFC Bank OTP is 839102 for txn of Rs 1,450.00 at Amazon. Do not share with anyone."
        val parsed = BankSmsParser.parse("HDFCBK", otpSms)

        assertNull("OTP message must be filtered out", parsed)
    }
}
