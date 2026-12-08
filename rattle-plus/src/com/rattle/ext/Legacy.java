package com.rattle.ext;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.File;
import java.io.FileWriter;
import java.text.SimpleDateFormat;
import java.util.Locale;

/** Old v2.1 DayZero / Trace / Journal tables (kept by the 2.6.1 migration fix): view & export. */
public final class Legacy {
    public static boolean available(Context c) {
        SQLiteDatabase d = Db.main(c);
        if (!Db.tableExists(d, "activities")) return false;
        Cursor q = d.rawQuery("SELECT COUNT(*) FROM activities", null);
        boolean b = q.moveToFirst() && q.getInt(0) > 0; q.close(); return b;
    }

    public static String markdown(Context c) {
        SQLiteDatabase d = Db.main(c);
        StringBuilder b = new StringBuilder("# Rattle — old Journal & Trace (v2.1)\n\n");
        SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        if (Db.tableExists(d, "projects")) {
            b.append("## Projects\n");
            Cursor p = d.rawQuery("SELECT id,name,description FROM projects", null);
            while (p.moveToNext()) b.append("- **").append(p.getString(1)).append("** — ").append(p.getString(2)).append('\n');
            p.close();
            b.append('\n');
        }
        b.append("## Entries\n");
        Cursor q = d.rawQuery("SELECT a.timestamp,a.type,a.content,a.is_completed," + (Db.tableExists(d, "projects") ? "(SELECT name FROM projects p WHERE p.id=a.project_id)" : "NULL") + " FROM activities a ORDER BY a.timestamp DESC", null);
        while (q.moveToNext()) {
            b.append("- ").append(f.format(q.getLong(0))).append(" · ").append(q.getString(1));
            if (q.getString(4) != null) b.append(" · ").append(q.getString(4));
            b.append(q.getInt(3) == 1 ? " ✓ " : " — ").append(q.getString(2)).append('\n');
        }
        q.close();
        if (Db.tableExists(d, "today_sessions")) {
            for (String col : new String[]{"elapsed_seconds", "duration_seconds"}) { // v2.1 vs 1.3 schema
                try {
                    Cursor s = d.rawQuery("SELECT COUNT(*), COALESCE(SUM(" + col + "),0) FROM today_sessions", null);
                    if (s.moveToFirst()) b.append("\n## Focus sessions\n").append(s.getInt(0)).append(" sessions, ").append(String.format(Locale.US, "%.1f", s.getLong(1) / 3600.0)).append(" hours total\n");
                    s.close();
                    break;
                } catch (Exception ignored) {}
            }
        }
        return b.toString();
    }

    public static File export(Context c) throws java.io.IOException {
        File f = Exporter.out(c, "Rattle_old_journal.md");
        FileWriter w = new FileWriter(f); w.write(markdown(c)); w.close();
        return f;
    }
}
