package com.rattle.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        ExpenseEntity::class,
        WalletEntity::class,
        BudgetEntity::class,
        ProjectEntity::class,
        ActivityEntity::class,
        TodaySessionEntity::class,
        PendingTransactionEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun expenseDao(): ExpenseDao
    abstract fun walletDao(): WalletDao
    abstract fun budgetDao(): BudgetDao
    abstract fun projectDao(): ProjectDao
    abstract fun activityDao(): ActivityDao
    abstract fun todaySessionDao(): TodaySessionDao
    abstract fun pendingTransactionDao(): PendingTransactionDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS pending_transactions (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        amount REAL NOT NULL,
                        merchant TEXT NOT NULL,
                        category TEXT NOT NULL,
                        bank_name TEXT NOT NULL,
                        account_last4 TEXT,
                        timestamp INTEGER NOT NULL,
                        raw_sms TEXT NOT NULL,
                        is_credit INTEGER NOT NULL DEFAULT 0,
                        is_handled INTEGER NOT NULL DEFAULT 0
                    )
                """.trimIndent())
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "rattle_database"
                )
                    .addCallback(DatabaseCallback())
                    .addMigrations(MIGRATION_2_3)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class DatabaseCallback : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                CoroutineScope(Dispatchers.IO).launch {
                    INSTANCE?.let { database ->
                        // Prepopulate default "Cash" wallet
                        if (database.walletDao().getWalletCount() == 0) {
                            database.walletDao().insertWallet(
                                WalletEntity(
                                    name = "Cash",
                                    colorHex = "#D4AF37",
                                    isDefault = true,
                                    createdAt = System.currentTimeMillis()
                                )
                            )
                        }

                        // Prepopulate initial starter project "XT Plotter"
                        if (database.projectDao().getProjectCount() == 0) {
                            val now = System.currentTimeMillis()
                            val dateFmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT)

                            val t1 = now - 8 * 86400000L
                            val t2 = now - 5 * 86400000L
                            val t3 = now - 2 * 86400000L

                            val projectId = database.projectDao().insertProject(
                                ProjectEntity(
                                    name = "XT Plotter",
                                    description = "Automated CNC Pen Plotter & Robotic Arm",
                                    status = "ACTIVE",
                                    progressPercent = 80,
                                    createdAt = now - 12 * 86400000L
                                )
                            )
                            database.activityDao().insertActivity(
                                ActivityEntity(
                                    projectId = projectId,
                                    projectName = "XT Plotter",
                                    content = "Mechanical assembly completed",
                                    type = "MILESTONE",
                                    timestamp = t1,
                                    isCompleted = true,
                                    dayClosed = true,
                                    dateKey = dateFmt.format(java.util.Date(t1))
                                )
                            )
                            database.activityDao().insertActivity(
                                ActivityEntity(
                                    projectId = projectId,
                                    projectName = "XT Plotter",
                                    content = "Motor system completed & calibrated",
                                    type = "ACCOMPLISHMENT",
                                    timestamp = t2,
                                    isCompleted = true,
                                    dayClosed = true,
                                    dateKey = dateFmt.format(java.util.Date(t2))
                                )
                            )
                            database.activityDao().insertActivity(
                                ActivityEntity(
                                    projectId = projectId,
                                    projectName = "XT Plotter",
                                    content = "Camera integrated for computer vision",
                                    type = "MILESTONE",
                                    timestamp = t3,
                                    isCompleted = true,
                                    dayClosed = true,
                                    dateKey = dateFmt.format(java.util.Date(t3))
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
