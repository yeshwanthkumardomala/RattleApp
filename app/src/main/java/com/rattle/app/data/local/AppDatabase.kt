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
        TodaySessionEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun expenseDao(): ExpenseDao
    abstract fun walletDao(): WalletDao
    abstract fun budgetDao(): BudgetDao
    abstract fun projectDao(): ProjectDao
    abstract fun activityDao(): ActivityDao
    abstract fun todaySessionDao(): TodaySessionDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "rattle_database"
                )
                    .addCallback(DatabaseCallback())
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
                            val projectId = database.projectDao().insertProject(
                                ProjectEntity(
                                    name = "XT Plotter",
                                    description = "Automated CNC Pen Plotter & Robotic Arm",
                                    status = "ACTIVE",
                                    progressPercent = 80,
                                    createdAt = System.currentTimeMillis() - 12 * 86400000L
                                )
                            )
                            database.activityDao().insertActivity(
                                ActivityEntity(
                                    projectId = projectId,
                                    projectName = "XT Plotter",
                                    content = "Mechanical assembly completed",
                                    type = "MILESTONE",
                                    timestamp = System.currentTimeMillis() - 8 * 86400000L,
                                    isCompleted = true,
                                    dayClosed = true,
                                    dateKey = "2026-08-16"
                                )
                            )
                            database.activityDao().insertActivity(
                                ActivityEntity(
                                    projectId = projectId,
                                    projectName = "XT Plotter",
                                    content = "Motor system completed & calibrated",
                                    type = "ACCOMPLISHMENT",
                                    timestamp = System.currentTimeMillis() - 5 * 86400000L,
                                    isCompleted = true,
                                    dayClosed = true,
                                    dateKey = "2026-08-19"
                                )
                            )
                            database.activityDao().insertActivity(
                                ActivityEntity(
                                    projectId = projectId,
                                    projectName = "XT Plotter",
                                    content = "Camera integrated for computer vision",
                                    type = "MILESTONE",
                                    timestamp = System.currentTimeMillis() - 2 * 86400000L,
                                    isCompleted = true,
                                    dayClosed = true,
                                    dateKey = "2026-08-22"
                                )
                            )
                        }
                    }
                }
            }
        }
    }
}
