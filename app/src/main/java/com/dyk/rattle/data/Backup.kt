package com.dyk.rattle.data

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.util.Base64
import com.dyk.rattle.core.Vault
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Whole-ledger backup: every table + receipt photos, as gzipped JSON, encrypted with the user's password
 * (Vault: AES-256-GCM, PBKDF2 210k). Restore replaces everything after the password checks out.
 */
object Backup {
    private val TABLES = listOf("wallets", "categories", "expenses", "budgets", "splits", "reminders")
    data class Summary(val entries: Int, val wallets: Int, val receipts: Int, val created: Long)

    private fun Cursor.toJson(): JSONArray = JSONArray().also { arr ->
        use { c ->
            while (c.moveToNext()) {
                val o = JSONObject()
                for (i in 0 until c.columnCount) when (c.getType(i)) {
                    Cursor.FIELD_TYPE_NULL -> o.put(c.getColumnName(i), JSONObject.NULL)
                    Cursor.FIELD_TYPE_INTEGER -> o.put(c.getColumnName(i), c.getLong(i))
                    Cursor.FIELD_TYPE_FLOAT -> o.put(c.getColumnName(i), c.getDouble(i))
                    else -> o.put(c.getColumnName(i), c.getString(i))
                }
                arr.put(o)
            }
        }
    }

    fun export(c: Context, target: Uri, password: CharArray): Summary {
        val (enc, sum) = encrypted(c, password)
        c.contentResolver.openOutputStream(target, "wt")?.use { it.write(enc) } ?: error("Couldn't write the backup file")
        return sum
    }

    /** The whole backup, encrypted with [password], as bytes (for files and for Google Drive). */
    fun encrypted(c: Context, password: CharArray): Pair<ByteArray, Summary> {
        val db = Repo.raw()
        val root = JSONObject().put("app", "Rattle").put("format", 3).put("schema", Db.VERSION).put("created", System.currentTimeMillis())
        TABLES.forEach { t -> root.put(t, db.rawQuery("SELECT * FROM $t", null).toJson()) }
        val receipts = JSONObject()
        Receipts.dir(c).listFiles()?.forEach { f -> receipts.put(f.name, Base64.encodeToString(f.readBytes(), Base64.NO_WRAP)) }
        root.put("receipts", receipts)
        val zipped = ByteArrayOutputStream().also { b -> GZIPOutputStream(b).use { it.write(root.toString().toByteArray(Charsets.UTF_8)) } }.toByteArray()
        val enc = Vault.encrypt(zipped, password)
        return enc to Summary(root.getJSONArray("expenses").length(), root.getJSONArray("wallets").length(), receipts.length(), root.getLong("created"))
    }

    /** Reads and decrypts a backup without changing anything (for the confirm step). */
    fun read(c: Context, source: Uri, password: CharArray): JSONObject {
        val bytes = c.contentResolver.openInputStream(source)?.use { it.readBytes() } ?: error("Couldn't open the file")
        val plain = Vault.decrypt(bytes, password)
        val json = GZIPInputStream(plain.inputStream()).use { it.readBytes() }.toString(Charsets.UTF_8)
        val root = JSONObject(json)
        require(root.optString("app") == "Rattle") { "Not a Rattle backup" }
        return root
    }

    fun summary(root: JSONObject) = Summary(root.getJSONArray("expenses").length(), root.getJSONArray("wallets").length(),
        root.optJSONObject("receipts")?.length() ?: 0, root.optLong("created"))

    /** Replaces all data with the backup's. */
    fun restore(c: Context, root: JSONObject) {
        val db = Repo.raw()
        db.beginTransaction()
        try {
            (TABLES + listOf("detected", "sheet_deletes")).forEach { db.delete(it, null, null) }
            TABLES.forEach { t ->
                val arr = root.optJSONArray(t) ?: return@forEach
                val cols = db.rawQuery("SELECT * FROM $t LIMIT 0", null).use { it.columnNames.toSet() }
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val v = android.content.ContentValues()
                    o.keys().forEach { k ->
                        if (k !in cols) return@forEach
                        when (val x = o.get(k)) {
                            JSONObject.NULL -> v.putNull(k)
                            is Int -> v.put(k, x.toLong()); is Long -> v.put(k, x); is Double -> v.put(k, x)
                            is Boolean -> v.put(k, if (x) 1 else 0)
                            else -> v.put(k, x.toString())
                        }
                    }
                    if (t == "expenses") v.put("synced", 0) // the sheet re-syncs from the restored ledger
                    db.insertWithOnConflict(t, null, v, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        Receipts.dir(c).listFiles()?.forEach { it.delete() }
        root.optJSONObject("receipts")?.let { r -> r.keys().forEach { name -> if (!name.contains('/')) Receipts.file(c, name).writeBytes(Base64.decode(r.getString(name), Base64.NO_WRAP)) } }
        Repo.changed()
    }
}
