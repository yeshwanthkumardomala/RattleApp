package com.dyk.rattle.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.dyk.rattle.core.Categories

/** Rattle 3 database. A fresh file (rattle3.db): the v2.x data is not read. */
class Db(context: Context) : SQLiteOpenHelper(context, "rattle3.db", null, VERSION) {

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(false)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """CREATE TABLE wallets(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                type TEXT NOT NULL DEFAULT 'CASH',
                is_default INTEGER NOT NULL DEFAULT 0,
                archived INTEGER NOT NULL DEFAULT 0,
                created_at INTEGER NOT NULL)"""
        )
        db.execSQL(
            """CREATE TABLE categories(
                key TEXT PRIMARY KEY,
                label TEXT NOT NULL,
                color INTEGER NOT NULL,
                icon TEXT NOT NULL,
                built_in INTEGER NOT NULL DEFAULT 0,
                hidden INTEGER NOT NULL DEFAULT 0,
                sort INTEGER NOT NULL DEFAULT 0)"""
        )
        db.execSQL(
            """CREATE TABLE expenses(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                uuid TEXT NOT NULL UNIQUE,
                amount INTEGER NOT NULL,
                category TEXT NOT NULL,
                wallet_id INTEGER NOT NULL,
                note TEXT NOT NULL DEFAULT '',
                ts INTEGER NOT NULL,
                source TEXT NOT NULL DEFAULT 'MANUAL',
                kind TEXT NOT NULL DEFAULT 'EXPENSE',
                created_at INTEGER NOT NULL,
                updated_at INTEGER NOT NULL,
                synced INTEGER NOT NULL DEFAULT 0)"""
        )
        db.execSQL("CREATE INDEX idx_exp_ts ON expenses(ts)")
        db.execSQL("CREATE TABLE budgets(category TEXT PRIMARY KEY, amount INTEGER NOT NULL)")
        db.execSQL(
            """CREATE TABLE detected(
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                amount INTEGER NOT NULL,
                merchant TEXT NOT NULL,
                category TEXT,
                bank TEXT NOT NULL,
                last4 TEXT,
                is_credit INTEGER NOT NULL DEFAULT 0,
                source TEXT NOT NULL,
                ts INTEGER NOT NULL,
                fingerprint TEXT NOT NULL UNIQUE,
                status TEXT NOT NULL DEFAULT 'NEW')"""
        )
        // pending deletes for Google Sheets (rows are matched by uuid)
        db.execSQL("CREATE TABLE sheet_deletes(uuid TEXT PRIMARY KEY)")

        val now = System.currentTimeMillis()
        db.execSQL("INSERT INTO wallets(name,type,is_default,created_at) VALUES('Cash','CASH',1,$now)")
        db.execSQL("INSERT INTO wallets(name,type,is_default,created_at) VALUES('UPI / Bank','UPI',0,$now)")
        Categories.BUILT_IN.forEachIndexed { i, c ->
            db.execSQL(
                "INSERT INTO categories(key,label,color,icon,built_in,sort) VALUES(?,?,?,?,1,?)",
                arrayOf<Any>(c.key, c.label, c.color, c.icon, i)
            )
        }
        upgrade(db, 1)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = upgrade(db, oldVersion)

    /** One step per version, so any older database is brought up to date in order. */
    private fun upgrade(db: SQLiteDatabase, from: Int) {
        if (from < 2) {
            db.execSQL("ALTER TABLE expenses ADD COLUMN receipt TEXT")
            db.execSQL("ALTER TABLE expenses ADD COLUMN trip TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE expenses ADD COLUMN to_wallet_id INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE wallets ADD COLUMN opening INTEGER NOT NULL DEFAULT 0")
            db.execSQL("ALTER TABLE detected ADD COLUMN is_atm INTEGER NOT NULL DEFAULT 0")
            db.execSQL(
                """CREATE TABLE splits(
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    expense_uuid TEXT NOT NULL,
                    person TEXT NOT NULL,
                    amount INTEGER NOT NULL,
                    settled INTEGER NOT NULL DEFAULT 0,
                    ts INTEGER NOT NULL,
                    note TEXT NOT NULL DEFAULT '')"""
            )
            db.execSQL("CREATE INDEX idx_split_exp ON splits(expense_uuid)")
            db.execSQL(
                """CREATE TABLE reminders(
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    name TEXT NOT NULL,
                    amount INTEGER NOT NULL,
                    category TEXT NOT NULL DEFAULT 'BILLS',
                    wallet_id INTEGER NOT NULL DEFAULT 0,
                    day INTEGER NOT NULL,
                    last_paid TEXT NOT NULL DEFAULT '',
                    active INTEGER NOT NULL DEFAULT 1,
                    created_at INTEGER NOT NULL)"""
            )
        }
        if (from < 4) {
            // the other person's entries in a shared ledger (kept apart from your own, so your totals never change)
            db.execSQL("CREATE TABLE IF NOT EXISTS partner_expenses(uuid TEXT PRIMARY KEY, person TEXT NOT NULL, amount INTEGER NOT NULL, category TEXT NOT NULL DEFAULT '', note TEXT NOT NULL DEFAULT '', ts INTEGER NOT NULL, kind TEXT NOT NULL DEFAULT 'EXPENSE', updated INTEGER NOT NULL DEFAULT 0)")
        }
        if (from < 3) {
            db.execSQL("CREATE TABLE favourites(id INTEGER PRIMARY KEY AUTOINCREMENT, label TEXT NOT NULL, amount INTEGER NOT NULL, category TEXT NOT NULL, wallet_id INTEGER NOT NULL DEFAULT 0, sort INTEGER NOT NULL DEFAULT 0)")
            db.execSQL("CREATE TABLE goals(id INTEGER PRIMARY KEY AUTOINCREMENT, uuid TEXT NOT NULL UNIQUE, name TEXT NOT NULL, target INTEGER NOT NULL, saved INTEGER NOT NULL DEFAULT 0, deadline INTEGER NOT NULL DEFAULT 0, updated INTEGER NOT NULL, synced INTEGER NOT NULL DEFAULT 0)")
        }
    }

    companion object { const val VERSION = 4 }
}
