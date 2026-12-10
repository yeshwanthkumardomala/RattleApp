package com.dyk.rattle.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.dyk.rattle.core.Categories
import com.dyk.rattle.core.DetectedPayment
import com.dyk.rattle.core.Periods
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.util.UUID
import kotlin.math.abs

/**
 * Single source of truth. Every write bumps [changes]; screens observe queries with [live],
 * so all screens (and the Quick Entry popup) stay in step without restarts.
 */
object Repo {
    private lateinit var db: Db
    private val sql: SQLiteDatabase get() = db.writableDatabase
    val changes = MutableStateFlow(0L)
    /** Called after each write that Google Sheets should hear about. */
    var onSheetsDirty: (() -> Unit)? = null

    fun init(c: Context) {
        if (!::db.isInitialized) { safetyCopy(c.applicationContext); db = Db(c.applicationContext) }
    }

    /** After an app update (new version code) and before the database is opened, keep a copy of it (last 3). */
    private fun safetyCopy(c: Context) {
        try {
            val f = c.getDatabasePath("rattle3.db"); if (!f.exists()) return
            val ver = c.packageManager.getPackageInfo(c.packageName, 0).let { if (android.os.Build.VERSION.SDK_INT >= 28) it.longVersionCode else @Suppress("DEPRECATION") it.versionCode.toLong() }
            val sp = c.getSharedPreferences("rattle3", Context.MODE_PRIVATE)
            if (sp.getLong("db_copy_ver", 0) == ver) return
            val dir = java.io.File(c.filesDir, "pre_update").apply { mkdirs() }
            java.io.File(f.parentFile, "rattle3.db-wal").let { if (it.exists()) android.database.sqlite.SQLiteDatabase.openDatabase(f.path, null, android.database.sqlite.SQLiteDatabase.OPEN_READWRITE).use { d -> d.rawQuery("PRAGMA wal_checkpoint(FULL)", null).use { c2 -> c2.moveToFirst() } } }
            f.copyTo(java.io.File(dir, "rattle3_before_$ver.db"), overwrite = true)
            dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(3)?.forEach { it.delete() }
            sp.edit().putLong("db_copy_ver", ver).apply()
        } catch (_: Throwable) { /* a failed safety copy must never stop the app from opening */ }
    }

    // ---- shared ledger: the other person's entries
    class PartnerRow(val uuid: String, val person: String, val amount: Long, val category: String, val note: String, val ts: Long, val kind: String)

    fun partnerUpsert(uuid: String, person: String, amount: Long, category: String, note: String, ts: Long, kind: String, updated: Long): Boolean {
        if (uuid.isBlank() || amount <= 0) return false
        val cur = sql.rawQuery("SELECT updated FROM partner_expenses WHERE uuid=?", arrayOf(uuid)).use { if (it.moveToFirst()) it.getLong(0) else null }
        if (cur != null && cur >= updated) return false
        sql.execSQL("INSERT OR REPLACE INTO partner_expenses(uuid,person,amount,category,note,ts,kind,updated) VALUES(?,?,?,?,?,?,?,?)",
            arrayOf<Any>(uuid, person, amount, category, note, ts, kind, updated))
        return true
    }
    /** The other people's entries in [range] (null = all time), optionally matching [text] in note / category / person. */
    fun partnerIn(range: LongRange?, text: String = ""): List<PartnerRow> {
        val where = ArrayList<String>(); val args = ArrayList<String>()
        if (range != null) { where += "ts BETWEEN ? AND ?"; args += range.first.toString(); args += range.last.toString() }
        if (text.isNotBlank()) { where += "(note LIKE ? OR category LIKE ? OR person LIKE ?)"; repeat(3) { args += "%${text.trim()}%" } }
        val q = "SELECT uuid,person,amount,category,note,ts,kind FROM partner_expenses" + (if (where.isEmpty()) "" else " WHERE " + where.joinToString(" AND ")) + " ORDER BY ts DESC LIMIT 2000"
        return sql.rawQuery(q, args.toTypedArray()).use { buildList { while (it.moveToNext()) add(PartnerRow(it.getString(0), it.getString(1), it.getLong(2), it.getString(3), it.getString(4), it.getLong(5), it.getString(6))) } }
    }
    fun partnerPeople(): List<String> = sql.rawQuery("SELECT DISTINCT person FROM partner_expenses ORDER BY person", null).use { buildList { while (it.moveToNext()) add(it.getString(0)) } }

    fun partnerDelete(uuid: String): Boolean = sql.delete("partner_expenses", "uuid=?", arrayOf(uuid)) > 0
    fun partnerClear() { sql.delete("partner_expenses", null, null) }
    fun partnerRecent(limit: Int = 40): List<PartnerRow> = sql.rawQuery("SELECT uuid,person,amount,category,note,ts,kind FROM partner_expenses ORDER BY ts DESC LIMIT $limit", null).use {
        buildList { while (it.moveToNext()) add(PartnerRow(it.getString(0), it.getString(1), it.getLong(2), it.getString(3), it.getString(4), it.getLong(5), it.getString(6))) } }
    /** Per person: total spent in [range] (transfers are not spending). */
    fun partnerTotals(range: LongRange): List<Pair<String, Long>> = sql.rawQuery(
        "SELECT person, SUM(amount) FROM partner_expenses WHERE kind='EXPENSE' AND ts BETWEEN ? AND ? GROUP BY person ORDER BY 2 DESC", arrayOf(range.first.toString(), range.last.toString())).use {
        buildList { while (it.moveToNext()) add(it.getString(0) to it.getLong(1)) } }

    fun <T> live(query: Repo.() -> T): Flow<T> = changes.map { query() }.flowOn(Dispatchers.IO)

    /** Direct database access for backup/restore only. */
    internal fun raw(): SQLiteDatabase = sql

    /** Tell all screens (and the widget) that data changed outside the normal save paths. */
    fun changed(fromSync: Boolean = false) = bump(sheets = !fromSync)

    /**
     * Applies an entry that came from the Google Sheet / PC app. Newer edits win (by updated time).
     * Category and wallet arrive as names and are matched (a new category is created if needed).
     * Stored as already-synced, so it isn't sent back. Returns true when something changed.
     */
    fun applyRemote(uuid: String, ts: Long, amount: Long, category: String, wallet: String, note: String, kind: String, trip: String, updated: Long): Boolean {
        if (uuid.isBlank() || amount <= 0) return false
        val cur = sql.rawQuery("SELECT id, updated_at FROM expenses WHERE uuid=?", arrayOf(uuid)).use { if (it.moveToFirst()) it.getLong(0) to it.getLong(1) else null }
        if (cur != null && cur.second >= updated) return false
        val cats = categories(includeHidden = true)
        val k = when {
            kind == Kind.TRANSFER -> "TRANSFER"
            else -> cats.firstOrNull { it.label.equals(category.trim(), true) || it.key.equals(category.trim(), true) }?.key
                ?: if (category.isBlank()) "OTHER" else addCategory(category.trim(), com.dyk.rattle.core.Categories.PALETTE[(category.hashCode() and 0x7fffffff) % com.dyk.rattle.core.Categories.PALETTE.size])
        }
        val ws = wallets(true)
        val from = wallet.substringBefore(" → ").trim()
        val to = wallet.substringAfter(" → ", "").trim()
        val wId = ws.firstOrNull { it.name.equals(from, true) }?.id ?: defaultWalletId()
        val toId = if (kind == Kind.TRANSFER) ws.firstOrNull { it.name.equals(to, true) }?.id ?: 0 else 0
        val v = ContentValues().apply {
            put("uuid", uuid); put("amount", amount); put("category", k); put("wallet_id", wId); put("note", note.trim())
            put("ts", if (ts > 0) ts else System.currentTimeMillis()); put("kind", if (kind in listOf(Kind.EXPENSE, Kind.INCOME, Kind.TRANSFER)) kind else Kind.EXPENSE)
            put("trip", trip.trim()); put("to_wallet_id", toId); put("updated_at", updated); put("synced", 1)
        }
        if (cur != null) sql.update("expenses", v, "id=?", arrayOf(cur.first.toString()))
        else { v.put("source", "PC"); v.put("created_at", updated); sql.insert("expenses", null, v) }
        return true
    }

    /** An entry deleted on the PC / in the sheet. */
    fun deleteRemote(uuid: String): Boolean {
        partnerDelete(uuid)
        val n = sql.delete("expenses", "uuid=?", arrayOf(uuid))
        sql.delete("splits", "expense_uuid=?", arrayOf(uuid))
        return n > 0
    }

    /** Called after every change (widget refresh, alerts). */
    var onChanged: (() -> Unit)? = null
    /** Called after an expense is saved (budget / unusual-spend alerts). */
    var onSaved: ((Expense) -> Unit)? = null

    private fun bump(sheets: Boolean = false) {
        changes.value = changes.value + 1
        if (sheets) onSheetsDirty?.invoke()
        onChanged?.invoke()
    }

    private inline fun <T> Cursor.all(row: Cursor.() -> T): List<T> = use { c -> buildList { while (c.moveToNext()) add(c.row()) } }

    // ---------------- wallets ----------------
    fun wallets(includeArchived: Boolean = false): List<Wallet> =
        sql.rawQuery("SELECT id,name,type,is_default,archived,opening FROM wallets ${if (includeArchived) "" else "WHERE archived=0"} ORDER BY is_default DESC, id", null)
            .all { Wallet(getLong(0), getString(1), getString(2), getInt(3) == 1, getInt(4) == 1, getLong(5)) }

    /** Current balance of every wallet: opening + income - expenses +/- transfers. */
    fun balances(): Map<Long, Long> {
        val out = HashMap<Long, Long>()
        wallets(true).forEach { out[it.id] = it.opening }
        sql.rawQuery("SELECT wallet_id, kind, to_wallet_id, SUM(amount) FROM expenses GROUP BY wallet_id, kind, to_wallet_id", null).use { c ->
            while (c.moveToNext()) {
                val w = c.getLong(0); val k = c.getString(1); val to = c.getLong(2); val a = c.getLong(3)
                when (k) {
                    Kind.INCOME -> out[w] = (out[w] ?: 0) + a
                    Kind.TRANSFER -> { out[w] = (out[w] ?: 0) - a; if (to > 0) out[to] = (out[to] ?: 0) + a }
                    else -> out[w] = (out[w] ?: 0) - a
                }
            }
        }
        return out
    }

    fun defaultWalletId(): Long = wallets().firstOrNull { it.isDefault }?.id ?: wallets().firstOrNull()?.id ?: 1L

    fun saveWallet(w: Wallet): Long {
        val v = ContentValues().apply { put("name", w.name.trim()); put("type", w.type); put("archived", if (w.archived) 1 else 0); put("opening", w.opening) }
        val id = if (w.id > 0) { sql.update("wallets", v, "id=?", arrayOf(w.id.toString())); w.id }
        else { v.put("created_at", System.currentTimeMillis()); sql.insert("wallets", null, v) }
        if (w.isDefault) setDefaultWallet(id)
        bump(); return id
    }

    fun setDefaultWallet(id: Long) {
        sql.beginTransaction()
        try {
            sql.execSQL("UPDATE wallets SET is_default=0")
            sql.execSQL("UPDATE wallets SET is_default=1, archived=0 WHERE id=?", arrayOf(id))
            sql.setTransactionSuccessful()
        } finally { sql.endTransaction() }
        bump()
    }

    fun walletUseCount(id: Long): Int = sql.rawQuery("SELECT COUNT(*) FROM expenses WHERE wallet_id=?", arrayOf(id.toString())).use { it.moveToFirst(); it.getInt(0) }

    /** Deletes an unused wallet; a wallet with entries is archived instead (its history stays intact). */
    fun removeWallet(w: Wallet): Boolean {
        if (w.isDefault) return false
        if (walletUseCount(w.id) == 0) sql.delete("wallets", "id=?", arrayOf(w.id.toString()))
        else sql.execSQL("UPDATE wallets SET archived=1 WHERE id=?", arrayOf(w.id))
        bump(); return true
    }

    // ---------------- categories ----------------
    fun categories(includeHidden: Boolean = false): List<Category> =
        sql.rawQuery("SELECT key,label,color,icon,built_in,hidden FROM categories ${if (includeHidden) "" else "WHERE hidden=0"} ORDER BY sort, label", null)
            .all { Category(getString(0), getString(1), getLong(2), getString(3), getInt(4) == 1, getInt(5) == 1) }

    fun categoryMap(): Map<String, Category> = categories(includeHidden = true).associateBy { it.key }

    fun addCategory(label: String, color: Long): String {
        val key = "C_" + label.trim().uppercase().replace(Regex("[^A-Z0-9]+"), "_").take(24) + "_" + (System.currentTimeMillis() % 10000)
        val sort = sql.rawQuery("SELECT IFNULL(MAX(sort),0)+1 FROM categories", null).use { it.moveToFirst(); it.getInt(0) }
        sql.insert("categories", null, ContentValues().apply {
            put("key", key); put("label", label.trim()); put("color", color); put("icon", "custom"); put("built_in", 0); put("sort", sort)
        })
        bump(); return key
    }

    fun updateCategory(c: Category) {
        sql.update("categories", ContentValues().apply { put("label", c.label.trim()); put("color", c.color); put("hidden", if (c.hidden) 1 else 0) },
            "key=?", arrayOf(c.key))
        bump()
    }

    fun categoryUseCount(key: String): Int = sql.rawQuery("SELECT COUNT(*) FROM expenses WHERE category=?", arrayOf(key)).use { it.moveToFirst(); it.getInt(0) }

    /** Custom + unused: deleted. Otherwise hidden from pickers (past entries keep their category). */
    fun removeCategory(c: Category) {
        if (!c.builtIn && categoryUseCount(c.key) == 0) sql.delete("categories", "key=?", arrayOf(c.key))
        else sql.execSQL("UPDATE categories SET hidden=1 WHERE key=?", arrayOf(c.key))
        sql.delete("budgets", "category=?", arrayOf(c.key))
        bump()
    }

    // ---------------- expenses ----------------
    private const val EXP_COLS = "id,uuid,amount,category,wallet_id,note,ts,source,kind,created_at,updated_at,synced,receipt,trip,to_wallet_id"
    private fun Cursor.expense() = Expense(getLong(0), getString(1), getLong(2), getString(3), getLong(4), getString(5), getLong(6),
        getString(7), getString(8), getLong(9), getLong(10), getInt(11) == 1, getString(12), getString(13) ?: "", getLong(14))

    data class Filter(val range: LongRange? = null, val text: String = "", val category: String? = null, val walletId: Long? = null,
                      val kind: String? = Kind.EXPENSE, val trip: String? = null)

    fun expenses(f: Filter, limit: Int = 5000): List<Expense> {
        val where = ArrayList<String>(); val args = ArrayList<String>()
        f.range?.let { where += "ts>=? AND ts<=?"; args += it.first.toString(); args += it.last.toString() }
        f.category?.let { where += "category=?"; args += it }
        f.walletId?.let { where += "wallet_id=?"; args += it.toString() }
        f.kind?.let { where += "kind=?"; args += it }
        f.trip?.let { where += "trip=?"; args += it }
        if (f.text.isNotBlank()) {
            // matches the note, the category name, or the amount typed as rupees ("450")
            where += "(note LIKE ? OR trip LIKE ? OR category IN (SELECT key FROM categories WHERE label LIKE ?) OR CAST(amount/100 AS TEXT)=?)"
            val like = "%" + f.text.trim() + "%"; args += like; args += like; args += like; args += f.text.trim().replace(",", "")
        }
        val w = if (where.isEmpty()) "" else "WHERE " + where.joinToString(" AND ")
        return sql.rawQuery("SELECT $EXP_COLS FROM expenses $w ORDER BY ts DESC, id DESC LIMIT $limit", args.toTypedArray()).all { expense() }
    }

    fun recent(limit: Int = 6): List<Expense> = expenses(Filter(kind = null), limit)

    fun sum(range: LongRange, kind: String = Kind.EXPENSE): Long =
        sql.rawQuery("SELECT IFNULL(SUM(amount),0) FROM expenses WHERE kind=? AND ts>=? AND ts<=?", arrayOf(kind, range.first.toString(), range.last.toString()))
            .use { it.moveToFirst(); it.getLong(0) }

    fun totals(): Totals = Totals(sum(Periods.today()), sum(Periods.thisMonth()), sum(Periods.thisMonth(), Kind.INCOME), budgets()[""] ?: 0L)

    /** Spending per category in a range, biggest first. */
    fun byCategory(range: LongRange): List<Pair<String, Long>> =
        sql.rawQuery("SELECT category, SUM(amount) s FROM expenses WHERE kind='EXPENSE' AND ts>=? AND ts<=? GROUP BY category ORDER BY s DESC",
            arrayOf(range.first.toString(), range.last.toString())).all { getString(0) to getLong(1) }

    /** Spending per day (epoch day -> paise) in a range. */
    fun daily(range: LongRange): Map<Long, Long> {
        val out = HashMap<Long, Long>()
        sql.rawQuery("SELECT ts, amount FROM expenses WHERE kind='EXPENSE' AND ts>=? AND ts<=?", arrayOf(range.first.toString(), range.last.toString())).use { c ->
            while (c.moveToNext()) { val d = Periods.date(c.getLong(0)).toEpochDay(); out[d] = (out[d] ?: 0L) + c.getLong(1) }
        }
        return out
    }

    fun firstExpenseTs(): Long? = sql.rawQuery("SELECT MIN(ts) FROM expenses", null).use { if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else null }

    fun save(e: Expense): Expense {
        val now = System.currentTimeMillis()
        val uuid = e.uuid.ifEmpty { UUID.randomUUID().toString() }
        val v = ContentValues().apply {
            put("uuid", uuid); put("amount", e.amount); put("category", e.category); put("wallet_id", e.walletId)
            put("note", e.note.trim()); put("ts", e.ts); put("source", e.source); put("kind", e.kind)
            put("updated_at", now); put("synced", 0)
            put("receipt", e.receipt); put("trip", e.trip.trim()); put("to_wallet_id", if (e.kind == Kind.TRANSFER) e.toWalletId else 0)
        }
        val id = if (e.id > 0 && sql.update("expenses", v, "id=?", arrayOf(e.id.toString())) > 0) e.id
        else {
            // new entry, or Undo of a delete (re-inserted with its original id so links stay valid)
            if (e.id > 0) v.put("id", e.id)
            v.put("created_at", if (e.createdAt > 0) e.createdAt else now)
            sql.insertWithOnConflict("expenses", null, v, SQLiteDatabase.CONFLICT_REPLACE)
        }
        sql.delete("sheet_deletes", "uuid=?", arrayOf(uuid))
        bump(sheets = true)
        val saved = e.copy(id = id, uuid = uuid, updatedAt = now, synced = false)
        if (e.id <= 0 && e.kind == Kind.EXPENSE) onSaved?.invoke(saved)
        return saved
    }

    fun get(id: Long): Expense? = sql.rawQuery("SELECT $EXP_COLS FROM expenses WHERE id=?", arrayOf(id.toString())).all { expense() }.firstOrNull()

    /** Deletes and returns the entry so the UI can offer Undo (which calls [restore]). */
    fun delete(e: Expense): Expense {
        sql.delete("expenses", "id=?", arrayOf(e.id.toString()))
        lastDeletedSplits = if (e.uuid.isNotEmpty()) splitsFor(e.uuid) else emptyList()
        if (e.uuid.isNotEmpty()) sql.delete("splits", "expense_uuid=?", arrayOf(e.uuid))
        if (e.uuid.isNotEmpty()) sql.insertWithOnConflict("sheet_deletes", null, ContentValues().apply { put("uuid", e.uuid) }, SQLiteDatabase.CONFLICT_IGNORE)
        bump(sheets = true)
        return e
    }

    private var lastDeletedSplits: List<Split> = emptyList()

    fun restore(e: Expense) {
        save(e)
        lastDeletedSplits.filter { it.expenseUuid == e.uuid }.forEach { addSplit(it) }
    }

    // ---------------- favourites ----------------
    fun favourites(): List<Favourite> = sql.rawQuery("SELECT id,label,amount,category,wallet_id FROM favourites ORDER BY sort, id", null)
        .all { Favourite(getLong(0), getString(1), getLong(2), getString(3), getLong(4)) }
    fun addFavourite(f: Favourite) {
        sql.insert("favourites", null, ContentValues().apply { put("label", f.label.trim()); put("amount", f.amount); put("category", f.category); put("wallet_id", f.walletId) }); bump()
    }
    fun deleteFavourite(id: Long) { sql.delete("favourites", "id=?", arrayOf(id.toString())); bump() }

    // ---------------- goals ----------------
    fun goals(): List<Goal> = sql.rawQuery("SELECT id,uuid,name,target,saved,deadline,updated FROM goals ORDER BY deadline=0, deadline, id", null)
        .all { Goal(getLong(0), getString(1), getString(2), getLong(3), getLong(4), getLong(5), getLong(6)) }
    fun saveGoal(g: Goal, fromSync: Boolean = false): Goal {
        val uuid = g.uuid.ifEmpty { UUID.randomUUID().toString() }
        val updated = if (fromSync) g.updated else System.currentTimeMillis()
        val v = ContentValues().apply { put("uuid", uuid); put("name", g.name.trim()); put("target", g.target); put("saved", g.saved); put("deadline", g.deadline); put("updated", updated); put("synced", if (fromSync) 1 else 0) }
        val exists = sql.rawQuery("SELECT id, updated FROM goals WHERE uuid=?", arrayOf(uuid)).use { if (it.moveToFirst()) it.getLong(0) to it.getLong(1) else null }
        if (exists != null) { if (fromSync && exists.second >= updated) return g; sql.update("goals", v, "id=?", arrayOf(exists.first.toString())) }
        else sql.insert("goals", null, v)
        bump(sheets = !fromSync)
        return g.copy(uuid = uuid, updated = updated)
    }
    fun deleteGoal(g: Goal) {
        sql.delete("goals", "uuid=?", arrayOf(g.uuid))
        sql.insertWithOnConflict("sheet_deletes", null, ContentValues().apply { put("uuid", "goal:" + g.uuid) }, SQLiteDatabase.CONFLICT_IGNORE)
        bump(sheets = true)
    }
    fun unsyncedGoals(): List<Goal> = sql.rawQuery("SELECT id,uuid,name,target,saved,deadline,updated FROM goals WHERE synced=0", null)
        .all { Goal(getLong(0), getString(1), getString(2), getLong(3), getLong(4), getLong(5), getLong(6)) }
    fun markGoalSynced(uuid: String) { sql.execSQL("UPDATE goals SET synced=1 WHERE uuid=?", arrayOf(uuid)) }
    fun deleteGoalRemote(uuid: String) { if (sql.delete("goals", "uuid=?", arrayOf(uuid)) > 0) bump() }

    // ---------------- charts ----------------
    /** Spending and income for the last [n] months, oldest first. */
    fun months(n: Int): List<Triple<java.time.YearMonth, Long, Long>> {
        val now = java.time.YearMonth.now(Periods.zone)
        return (n - 1 downTo 0).map { i -> val ym = now.minusMonths(i.toLong()); Triple(ym, sum(Periods.month(ym)), sum(Periods.month(ym), Kind.INCOME)) }
    }

    // ---------------- recurring ----------------
    fun recurringGuesses(skip: Set<String>): List<com.dyk.rattle.core.RecurringGuess> {
        val from = Periods.month(java.time.YearMonth.now(Periods.zone).minusMonths(5)).first
        val pays = sql.rawQuery("SELECT note, amount, ts, category FROM expenses WHERE kind='EXPENSE' AND ts>=? AND note<>''", arrayOf(from.toString()))
            .all { com.dyk.rattle.core.PastPayment(getString(0), getLong(1), Periods.date(getLong(2)), getString(3)) }
        val have = reminders().map { com.dyk.rattle.core.Recurring.key(it.name) }.toSet()
        return com.dyk.rattle.core.Recurring.find(pays, java.time.LocalDate.now(Periods.zone), skip + have)
    }

    // ---------------- trips ----------------
    fun trips(): List<Pair<String, Long>> = sql.rawQuery(
        "SELECT trip, SUM(CASE WHEN kind='EXPENSE' THEN amount ELSE 0 END), MAX(ts) m FROM expenses WHERE trip<>'' GROUP BY trip ORDER BY m DESC", null
    ).all { getString(0) to getLong(1) }

    // ---------------- splits ----------------
    fun splitsFor(uuid: String): List<Split> = sql.rawQuery("SELECT id,expense_uuid,person,amount,settled,ts,note FROM splits WHERE expense_uuid=?", arrayOf(uuid))
        .all { Split(getLong(0), getString(1), getString(2), getLong(3), getInt(4) == 1, getLong(5), getString(6)) }

    fun splits(includeSettled: Boolean = false): List<Split> =
        sql.rawQuery("SELECT id,expense_uuid,person,amount,settled,ts,note FROM splits ${if (includeSettled) "" else "WHERE settled=0"} ORDER BY ts DESC", null)
            .all { Split(getLong(0), getString(1), getString(2), getLong(3), getInt(4) == 1, getLong(5), getString(6)) }

    /** What each friend owes you (unsettled), biggest first. */
    fun owedByPerson(): List<Pair<String, Long>> = sql.rawQuery(
        "SELECT person, SUM(amount) s FROM splits WHERE settled=0 GROUP BY LOWER(person) ORDER BY s DESC", null
    ).all { getString(0) to getLong(1) }

    fun people(): List<String> = sql.rawQuery("SELECT person, MAX(ts) m FROM splits GROUP BY LOWER(person) ORDER BY m DESC LIMIT 30", null).all { getString(0) }

    fun addSplit(s: Split) {
        sql.insert("splits", null, ContentValues().apply {
            put("expense_uuid", s.expenseUuid); put("person", s.person.trim()); put("amount", s.amount)
            put("settled", if (s.settled) 1 else 0); put("ts", if (s.ts > 0) s.ts else System.currentTimeMillis()); put("note", s.note)
        }); bump()
    }

    /** Replaces the friends' shares of one expense. */
    fun setSplits(uuid: String, shares: List<Pair<String, Long>>, note: String, ts: Long) {
        sql.beginTransaction()
        try {
            sql.delete("splits", "expense_uuid=? AND settled=0", arrayOf(uuid))
            shares.filter { it.first.isNotBlank() && it.second > 0 }.forEach { (p, a) ->
                sql.insert("splits", null, ContentValues().apply { put("expense_uuid", uuid); put("person", p.trim()); put("amount", a); put("ts", ts); put("note", note) })
            }
            sql.setTransactionSuccessful()
        } finally { sql.endTransaction() }
        bump()
    }

    fun settlePerson(person: String) { sql.execSQL("UPDATE splits SET settled=1 WHERE settled=0 AND LOWER(person)=LOWER(?)", arrayOf(person)); bump() }

    // ---------------- reminders ----------------
    fun reminders(): List<Reminder> = sql.rawQuery("SELECT id,name,amount,category,wallet_id,day,last_paid,active FROM reminders ORDER BY day, name", null)
        .all { Reminder(getLong(0), getString(1), getLong(2), getString(3), getLong(4), getInt(5), getString(6), getInt(7) == 1) }

    fun saveReminder(r: Reminder): Long {
        val v = ContentValues().apply {
            put("name", r.name.trim()); put("amount", r.amount); put("category", r.category); put("wallet_id", r.walletId)
            put("day", r.day.coerceIn(1, 31)); put("last_paid", r.lastPaid); put("active", if (r.active) 1 else 0)
        }
        val id = if (r.id > 0) { sql.update("reminders", v, "id=?", arrayOf(r.id.toString())); r.id } else { v.put("created_at", System.currentTimeMillis()); sql.insert("reminders", null, v) }
        bump(); return id
    }

    fun deleteReminder(id: Long) { sql.delete("reminders", "id=?", arrayOf(id.toString())); bump() }

    fun reminder(id: Long): Reminder? = reminders().firstOrNull { it.id == id }

    /** Logs the bill as an expense (once per month) and marks it paid. Returns null if already paid this month. */
    fun payReminder(r: Reminder, ym: String = java.time.YearMonth.now(Periods.zone).toString()): Expense? {
        val fresh = reminder(r.id) ?: return null
        if (fresh.lastPaid == ym) return null
        val e = save(Expense(amount = fresh.amount, category = fresh.category, walletId = if (fresh.walletId > 0) fresh.walletId else defaultWalletId(),
            note = fresh.name, ts = System.currentTimeMillis(), source = Source.REMINDER))
        saveReminder(fresh.copy(lastPaid = ym))
        return e
    }

    /** Average expense in a category over the last 90 days (for "unusual spend" alerts). */
    fun categoryAverage(category: String, before: Long): Pair<Long, Int> = sql.rawQuery(
        "SELECT IFNULL(AVG(amount),0), COUNT(*) FROM expenses WHERE kind='EXPENSE' AND category=? AND ts<? AND ts>=?",
        arrayOf(category, before.toString(), (before - 90L * 86_400_000).toString())
    ).use { it.moveToFirst(); it.getDouble(0).toLong() to it.getInt(1) }

    fun allExpenses(): List<Expense> = sql.rawQuery("SELECT $EXP_COLS FROM expenses ORDER BY ts", null).all { expense() }

    // ---------------- budgets ----------------
    /** "" = overall monthly budget; other keys = category budgets. Paise. */
    fun budgets(): Map<String, Long> = sql.rawQuery("SELECT category, amount FROM budgets", null).all { getString(0) to getLong(1) }.toMap()

    fun setBudget(category: String, amount: Long?) {
        if (amount == null || amount <= 0) sql.delete("budgets", "category=?", arrayOf(category))
        else sql.insertWithOnConflict("budgets", null, ContentValues().apply { put("category", category); put("amount", amount) }, SQLiteDatabase.CONFLICT_REPLACE)
        bump()
    }

    // ---------------- detected payments ----------------
    fun detected(status: String = DetectedStatus.NEW): List<Detected> =
        sql.rawQuery("SELECT id,amount,merchant,category,bank,last4,is_credit,source,ts,status,is_atm FROM detected WHERE status=? ORDER BY ts DESC", arrayOf(status))
            .all { Detected(getLong(0), getLong(1), getString(2), getString(3), getString(4), getString(5), getInt(6) == 1, getString(7), getLong(8), getString(9), getInt(10) == 1) }

    /**
     * Stores a detected payment unless the same amount was already seen within 10 minutes
     * (the same payment usually arrives as both a bank SMS and a UPI-app notification).
     * Returns the stored row, or null for a duplicate.
     */
    fun addDetected(p: DetectedPayment, source: String, ts: Long = System.currentTimeMillis()): Detected? {
        val window = 10 * 60_000L
        val dup = sql.rawQuery("SELECT COUNT(*) FROM detected WHERE amount=? AND is_credit=? AND ts BETWEEN ? AND ?",
            arrayOf(p.amountPaise.toString(), (if (p.isCredit) 1 else 0).toString(), (ts - window).toString(), (ts + window).toString()))
            .use { it.moveToFirst(); it.getInt(0) } > 0
        if (dup) return null
        val v = ContentValues().apply {
            put("amount", p.amountPaise); put("merchant", p.merchant); put("category", p.category); put("bank", p.bank); put("last4", p.accountLast4)
            put("is_credit", if (p.isCredit) 1 else 0); put("source", source); put("ts", ts); put("is_atm", if (p.isAtm) 1 else 0)
            put("fingerprint", "${p.amountPaise}:${p.isCredit}:${ts / window}:${p.merchant.lowercase()}")
        }
        val id = sql.insertWithOnConflict("detected", null, v, SQLiteDatabase.CONFLICT_IGNORE)
        if (id <= 0) return null
        bump()
        return Detected(id, p.amountPaise, p.merchant, p.category, p.bank, p.accountLast4, p.isCredit, source, ts, isAtm = p.isAtm)
    }

    fun detectedById(id: Long): Detected? = sql.rawQuery("SELECT id,amount,merchant,category,bank,last4,is_credit,source,ts,status,is_atm FROM detected WHERE id=?", arrayOf(id.toString()))
        .all { Detected(getLong(0), getLong(1), getString(2), getString(3), getString(4), getString(5), getInt(6) == 1, getString(7), getLong(8), getString(9), getInt(10) == 1) }.firstOrNull()

    /** Turns a detected payment into a ledger entry (expense, or income for credits). */
    /** Payments from bank SMS / UPI apps go to the first non-cash wallet (UPI, bank or card), else the default. */
    fun accountWalletId(): Long = wallets().firstOrNull { it.type != WalletType.CASH }?.id ?: defaultWalletId()

    fun acceptDetected(d: Detected, walletId: Long = accountWalletId(), category: String? = null): Expense {
        val cash = wallets().firstOrNull { it.type == WalletType.CASH }?.id
        val e = if (d.isAtm && cash != null && cash != walletId)
            save(Expense(amount = d.amount, category = "TRANSFER", walletId = walletId, toWalletId = cash, note = "ATM withdrawal", ts = d.ts, source = d.source, kind = Kind.TRANSFER))
        else save(Expense(amount = d.amount, category = category ?: d.category ?: "OTHER", walletId = walletId,
            note = d.merchant, ts = d.ts, source = d.source, kind = if (d.isCredit) Kind.INCOME else Kind.EXPENSE))
        setDetectedStatus(d.id, DetectedStatus.ADDED)
        return e
    }

    fun setDetectedStatus(id: Long, status: String) {
        sql.execSQL("UPDATE detected SET status=? WHERE id=?", arrayOf<Any>(status, id)); bump()
    }

    // ---------------- Google Sheets bookkeeping ----------------
    fun unsynced(limit: Int = 50): List<Expense> = sql.rawQuery("SELECT $EXP_COLS FROM expenses WHERE synced=0 ORDER BY updated_at LIMIT $limit", null).all { expense() }
    fun pendingDeletes(): List<String> = sql.rawQuery("SELECT uuid FROM sheet_deletes", null).all { getString(0) }
    fun markSynced(uuid: String, updatedAt: Long) {
        sql.execSQL("UPDATE expenses SET synced=1 WHERE uuid=? AND updated_at=?", arrayOf<Any>(uuid, updatedAt)); bump()
    }
    fun deleteSynced(uuid: String) { sql.delete("sheet_deletes", "uuid=?", arrayOf(uuid)) }
    fun unsyncedCount(): Int = sql.rawQuery("SELECT (SELECT COUNT(*) FROM expenses WHERE synced=0)+(SELECT COUNT(*) FROM sheet_deletes)", null).use { it.moveToFirst(); it.getInt(0) }

    fun near(a: Long, b: Long, ms: Long) = abs(a - b) <= ms

    fun categoryLabel(key: String, map: Map<String, Category>): String = map[key]?.label ?: Categories.builtIn(key)?.label ?: key
}
