package com.dyk.rattle.data

import com.dyk.rattle.core.CategoryDef

data class Expense(
    val id: Long = 0,
    val uuid: String = "",
    val amount: Long,               // paise
    val category: String,
    val walletId: Long,
    val note: String = "",
    val ts: Long,
    val source: String = Source.MANUAL,
    val kind: String = Kind.EXPENSE,
    val createdAt: Long = 0,
    val updatedAt: Long = 0,
    val synced: Boolean = false,
    val receipt: String? = null,    // file name in files/receipts
    val trip: String = "",
    val toWalletId: Long = 0,       // TRANSFER only (e.g. ATM: bank -> cash)
)

object Source {
    const val MANUAL = "MANUAL"
    const val SHAKE = "SHAKE"
    const val TILE = "TILE"
    const val SMS = "SMS"
    const val NOTIFICATION = "NOTIFICATION"
    const val VOICE = "VOICE"
    const val VOLUME = "VOLUME"
    const val SHARE = "SHARE"
    const val RECEIPT = "RECEIPT"
    const val REMINDER = "REMINDER"
}

object Kind {
    const val EXPENSE = "EXPENSE"
    const val INCOME = "INCOME"
    /** Money moved between your own wallets (ATM withdrawal, card bill). Not counted as spending. */
    const val TRANSFER = "TRANSFER"
}

data class Wallet(
    val id: Long = 0,
    val name: String,
    val type: String = WalletType.CASH,
    val isDefault: Boolean = false,
    val archived: Boolean = false,
    val opening: Long = 0,          // balance when added (paise)
)

object WalletType {
    const val CASH = "CASH"
    const val BANK = "BANK"
    const val CARD = "CARD"
    const val UPI = "UPI"
    val ALL = listOf(CASH, BANK, UPI, CARD)
    fun label(t: String) = when (t) { BANK -> "Bank account"; CARD -> "Card"; UPI -> "UPI"; else -> "Cash" }
}

data class Category(
    val key: String,
    val label: String,
    val color: Long,
    val icon: String,
    val builtIn: Boolean,
    val hidden: Boolean = false,
) {
    companion object {
        fun of(d: CategoryDef) = Category(d.key, d.label, d.color, d.icon, d.builtIn)
    }
}

/** A payment found in an SMS or a payment-app notification, shown in "Detected payments" until handled. */
data class Detected(
    val id: Long = 0,
    val amount: Long,
    val merchant: String,
    val category: String?,
    val bank: String,
    val last4: String?,
    val isCredit: Boolean,
    val source: String,
    val ts: Long,
    val status: String = DetectedStatus.NEW,
    val isAtm: Boolean = false,
)

object DetectedStatus {
    const val NEW = "NEW"
    const val ADDED = "ADDED"
    const val DISMISSED = "DISMISSED"
}

data class Totals(val today: Long, val month: Long, val monthIncome: Long, val budget: Long)

/** One-tap preset in Quick entry ("Tea ₹20"). */
data class Favourite(val id: Long = 0, val label: String, val amount: Long, val category: String, val walletId: Long = 0)

/** Savings goal. [deadline] = epoch day or 0. [uuid] syncs it with the sheet / PC. */
data class Goal(val id: Long = 0, val uuid: String = "", val name: String, val target: Long, val saved: Long = 0, val deadline: Long = 0, val updated: Long = 0)

/** A friend's share of an expense you paid. */
data class Split(val id: Long = 0, val expenseUuid: String, val person: String, val amount: Long, val settled: Boolean = false, val ts: Long = 0, val note: String = "")

/** A recurring bill / subscription. [day] = day of month it's due; [lastPaid] = "yyyy-MM" of the last month marked paid. */
data class Reminder(
    val id: Long = 0, val name: String, val amount: Long, val category: String = "BILLS", val walletId: Long = 0,
    val day: Int, val lastPaid: String = "", val active: Boolean = true,
)
