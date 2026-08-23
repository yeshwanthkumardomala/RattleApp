package com.rattle.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "budgets",
    indices = [Index(value = ["category"], unique = true)]
)
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /**
     * If category is null or empty, this is the Overall Monthly Budget limit.
     * If category has a string value (e.g. "Food"), this is the limit for that category.
     */
    @ColumnInfo(name = "category")
    val category: String? = null,
    @ColumnInfo(name = "monthly_limit")
    val monthlyLimit: Double
)
