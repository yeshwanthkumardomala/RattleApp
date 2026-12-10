package com.dyk.rattle.core

/** A payment found in a bank SMS or a payment-app notification, waiting for the user to accept it. */
data class DetectedPayment(
    val amountPaise: Long,
    val merchant: String,
    val category: String?,
    val bank: String,
    val accountLast4: String?,
    val isCredit: Boolean,
    /** Cash taken out at an ATM: really a transfer from the bank to your cash wallet, not spending. */
    val isAtm: Boolean = false,
)

/**
 * Bank SMS / payment notification parser (Indian banks and UPI apps).
 * Rejects OTPs, offers and promotions; returns null when the text isn't a real transaction.
 */
object PaymentParser {
    private val REJECT = Regex("(?i)\\b(otp|one time password|secret code|verification code|security code|do not share|win up to|pre-approved|apply now|congratulations|cashback offer|offer|loan offer|will be debited|due on|due date|reminder|request(ed)? (money|payment)|collect request|is due|minimum amount due)\\b")
    private val DEBIT = listOf("debited", "debit", "paid", "spent", "sent", "transferred", "purchase of", "charged", "txn of", "used at", "withdrawn")
    private val ATM = Regex("(?i)(\\batm\\b|cash withdrawal|withdrawn at|nfs\\b|cash wdl)")
    private val CREDIT = listOf("credited", "received", "deposited", "refund of", "refunded")

    private val AMOUNT = listOf(
        Regex("(?i)(?:rs\\.?|inr|₹)\\s*([0-9]{1,3}(?:,[0-9]{2,3})+(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)"),
        Regex("(?i)(?:debited|credited|paid|sent)\\s+(?:by|with|of|for)?\\s*(?:rs\\.?|inr|₹)?\\s*([0-9]{1,3}(?:,[0-9]{2,3})+(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)"),
    )
    private val ACCOUNT = listOf(
        Regex("(?i)(?:a/c|acct|acc|account|card)\\s*(?:no\\.?\\s*)?(?:ending\\s+(?:with\\s+)?)?[xX*]*([0-9]{3,4})\\b"),
        Regex("(?i)[xX*]{2,}([0-9]{3,4})\\b"),
    )
    private val MERCHANT = listOf(
        Regex("(?i)(?:paid to|sent to|to vpa|transfer(?:red)? to|trf to)\\s+([A-Za-z0-9@_.&' -]{2,40})"),
        Regex("(?i)\\b(?:at|to|towards|info:?)\\s+([A-Za-z0-9@_.&' -]{2,40})"),
    )
    private val BANKS = linkedMapOf(
        "HDFC Bank" to listOf("HDFCBK", "HDFC"), "SBI" to listOf("SBIPSG", "SBIUPI", "SBIINB", "SBIN", "STATE BANK"),
        "ICICI Bank" to listOf("ICICIB", "ICICI"), "Axis Bank" to listOf("AXISBK", "AXIS"), "Kotak" to listOf("KOTAKB", "KOTAK"),
        "Paytm" to listOf("PAYTM", "PYTM"), "Bank of Baroda" to listOf("BOBTXN", "BOBSMS", "BARODA"), "PNB" to listOf("PNBSMS", "PUNJAB NATIONAL"),
        "Canara Bank" to listOf("CANBNK", "CANARA"), "IndusInd" to listOf("INDUSB", "INDUSIND"), "IDFC First" to listOf("IDFCFB", "IDFC"),
        "Yes Bank" to listOf("YESBNK", "YES BANK"), "Federal Bank" to listOf("FEDBNK", "FEDERAL"), "Union Bank" to listOf("UNIONB", "UBOI"),
        "Google Pay" to listOf("GPAY", "GOOGLE PAY"), "PhonePe" to listOf("PHONEPE"), "Amazon Pay" to listOf("AMAZON PAY"),
    )

    /** Package names of payment / banking apps whose notifications we read (nothing else is read). */
    val PAYMENT_APPS = setOf(
        "com.google.android.apps.nbu.paisa.user", "com.phonepe.app", "net.one97.paytm", "in.org.npci.upiapp", "com.dreamplug.androidapp",
        "com.mobikwik_new", "in.amazon.mShop.android.shopping", "com.amazon.mShop.android.shopping", "com.freecharge.android", "money.super.payments",
        "com.sbi.lotusintouch", "com.sbi.upi", "com.sbi.SBIFreedomPlus", "com.snapwork.hdfc", "com.hdfcbank.payzapp", "com.csam.icici.bank.imobile",
        "com.icicibank.pockets", "com.axis.mobile", "com.msf.kbank.mobile", "com.kotak811mobilebankingapp.instantsavingsupiscanandpayrecharge",
        "com.bankofbaroda.mconnect", "com.infrasoft.uboi", "com.canarabank.mobility", "com.pnb.pnbone", "com.indusind.indie", "com.yesbank.yesmobile",
        "com.idfcfirstbank.optimus", "com.fss.unbipay", "com.samsung.android.spay",
    )

    fun parse(sender: String, body: String): DetectedPayment? {
        val text = body.trim().replace(Regex("\\s+"), " ")
        if (text.length < 12 || REJECT.containsMatchIn(text)) return null
        val lower = text.lowercase()
        val debit = DEBIT.any { Regex("\\b" + Regex.escape(it) + "\\b").containsMatchIn(lower) }
        val credit = CREDIT.any { Regex("\\b" + Regex.escape(it) + "\\b").containsMatchIn(lower) }
        if (!debit && !credit) return null
        var amount: Long? = null
        for (p in AMOUNT) {
            val m = p.find(text) ?: continue
            amount = Calc.paise(m.groupValues[1])
            if (amount != null) break
        }
        if (amount == null) return null
        val last4 = ACCOUNT.firstNotNullOfOrNull { it.find(text)?.groupValues?.get(1) }
        var merchant = MERCHANT.firstNotNullOfOrNull { r -> r.find(text)?.groupValues?.get(1)?.let { clean(it) }?.takeIf { it.length >= 2 } }.orEmpty()
        if (merchant.isEmpty()) merchant = if (credit && !debit) "Money received" else "Bank payment"
        val atm = !(credit && !debit) && ATM.containsMatchIn(text)
        return DetectedPayment(
            amountPaise = amount,
            merchant = if (atm) "ATM withdrawal" else merchant,
            category = Categories.guess("$merchant $lower"),
            bank = bank(sender, text),
            accountLast4 = last4,
            isCredit = credit && !debit,
            isAtm = atm,
        )
    }

    private fun clean(raw: String): String {
        var c = raw.trim()
        c = c.replace(Regex("(?i)\\s*\\b(on|via|using|upi|ref|ref no|refno|avl|avail|bal|balance|a/c|card|from|dated|txn|is|has|was|and)\\b.*$"), "")
        c = c.replace(Regex("\\s*\\d{6,}.*$"), "")
        return c.trim().trimEnd('.', ',', '-', ';', ':').trim()
    }

    private fun bank(sender: String, body: String): String {
        val s = sender.uppercase(); val b = body.uppercase()
        for ((name, aliases) in BANKS) if (aliases.any { s.contains(it) || b.contains(it) }) return name
        return sender.substringAfter('-').ifBlank { "Bank" }.take(12)
    }
}
