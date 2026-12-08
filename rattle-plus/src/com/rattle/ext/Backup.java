package com.rattle.ext;

import android.content.Context;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.database.Cursor;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.json.JSONObject;

/** Password-encrypted backups (.rattle) + weekly auto-backup into a user-chosen folder (keeps last 4). */
public final class Backup {
    public static byte[] create(Context c, char[] pw) throws Exception {
        byte[] json = Snapshot.build(c).toString().getBytes("UTF-8");
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        GZIPOutputStream z = new GZIPOutputStream(b); z.write(json); z.close();
        return Crypto.encrypt(b.toByteArray(), pw);
    }

    public static JSONObject open(byte[] blob, char[] pw) throws Exception {
        byte[] gz = Crypto.decrypt(blob, pw);
        GZIPInputStream in = new GZIPInputStream(new java.io.ByteArrayInputStream(gz));
        return new JSONObject(new String(readAll(in), "UTF-8"));
    }

    public static byte[] readAll(InputStream in) throws java.io.IOException {
        ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] buf = new byte[16384]; int n;
        while ((n = in.read(buf)) > 0) o.write(buf, 0, n);
        in.close();
        return o.toByteArray();
    }

    public static void writeTo(Context c, Uri uri, char[] pw) throws Exception {
        OutputStream o = c.getContentResolver().openOutputStream(uri, "wt");
        o.write(create(c, pw)); o.close();
        Ext.prefs(c).edit().putLong("last_backup", System.currentTimeMillis()).apply();
    }

    public static int restore(Context c, Uri uri, char[] pw) throws Exception {
        return Snapshot.merge(c, open(readAll(c.getContentResolver().openInputStream(uri)), pw));
    }

    public static String fileName() { return "Rattle_backup_" + new SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.US).format(System.currentTimeMillis()) + ".rattle"; }

    /** Called by the daily tick. */
    public static void autoBackupIfDue(Context c) throws Exception {
        String tree = Ext.prefs(c).getString("auto_backup_tree", null);
        String pw = Vault.get(c, "backup_pw");
        if (tree == null || pw == null) return;
        long last = Ext.prefs(c).getLong("last_backup", 0);
        if (System.currentTimeMillis() - last < 7L * 24 * 3600 * 1000) return;
        Uri t = Uri.parse(tree);
        Uri dir = DocumentsContract.buildDocumentUriUsingTree(t, DocumentsContract.getTreeDocumentId(t));
        Uri f = DocumentsContract.createDocument(c.getContentResolver(), dir, "application/octet-stream", fileName());
        if (f == null) return;
        writeTo(c, f, pw.toCharArray());
        // keep the newest 4
        Uri kids = DocumentsContract.buildChildDocumentsUriUsingTree(t, DocumentsContract.getTreeDocumentId(t));
        Cursor q = c.getContentResolver().query(kids, new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null);
        List<String[]> mine = new ArrayList<>();
        if (q != null) { while (q.moveToNext()) if (q.getString(1).startsWith("Rattle_backup_")) mine.add(new String[]{q.getString(1), q.getString(0)}); q.close(); }
        Collections.sort(mine, (a, b) -> b[0].compareTo(a[0]));
        for (int i = 4; i < mine.size(); i++) DocumentsContract.deleteDocument(c.getContentResolver(), DocumentsContract.buildDocumentUriUsingTree(t, mine.get(i)[1]));
    }
}
