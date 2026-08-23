package com.rattle.app.data.model

import androidx.room.Embedded
import androidx.room.Relation
import com.rattle.app.data.local.ExpenseEntity
import com.rattle.app.data.local.WalletEntity

data class ExpenseWithWallet(
    @Embedded val expense: ExpenseEntity,
    @Relation(
        parentColumn = "wallet_id",
        entityColumn = "id"
    )
    val wallet: WalletEntity?
)

data class CategorySpend(
    val category: String,
    val totalAmount: Double,
    val count: Int
)

data class DailySpend(
    val dayTimestamp: Long, // Start of day timestamp
    val dateString: String, // e.g. "Aug 24"
    val totalAmount: Double
)
