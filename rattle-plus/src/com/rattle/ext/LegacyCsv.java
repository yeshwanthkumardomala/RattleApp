package com.rattle.ext;

import java.lang.reflect.Method;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Replacement for the original app's ExportImportHelper.generateCsv (smali hook).
 * Same columns as before, but every text cell is quoted and formula-safe
 * (a note like "=HYPERLINK(...)" no longer runs as a formula in Excel / Sheets).
 */
public final class LegacyCsv {
    private LegacyCsv() {}

    static Object call(Object o, String m) {
        if (o == null) return null;
        try { Method x = o.getClass().getMethod(m); return x.invoke(o); } catch (Throwable t) { return null; }
    }

    static String cell(Object v) { return Exporter.csvCell(v == null ? "" : String.valueOf(v)); }

    public static String generate(List<?> rows, String currency) {
        StringBuilder sb = new StringBuilder("ID,Date,Time,Category,Wallet,Amount,Currency,Note,IsSynced\n");
        SimpleDateFormat d = new SimpleDateFormat("yyyy-MM-dd", Locale.getDefault());
        SimpleDateFormat t = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());
        if (rows == null) return sb.toString();
        for (Object row : rows) {
            Object e = call(row, "getExpense");
            if (e == null) continue;
            Object w = call(row, "getWallet");
            Object wn = call(w, "getName");
            Object ts = call(e, "getTimestamp");
            long when = ts instanceof Number ? ((Number) ts).longValue() : 0L;
            Object cat = call(e, "getCategory");
            sb.append(call(e, "getId")).append(',')
              .append(cell(d.format(new Date(when)))).append(',')
              .append(cell(t.format(new Date(when)))).append(',')
              .append(cell(cat)).append(',')
              .append(cell(wn == null ? "Cash" : wn)).append(',')
              .append(call(e, "getAmount")).append(',')
              .append(cell(currency)).append(',')
              .append(cell(call(e, "getNote"))).append(',')
              .append(call(e, "isSynced")).append('\n');
        }
        return sb.toString();
    }
}
