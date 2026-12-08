import com.rattle.ext.*;
import java.io.FileOutputStream;
import java.util.*;

/** Writes sample CSV + XLSX exports for tests/check_exports.py (Excel/LibreOffice-readable check). */
public class ExportFiles {
    static Db.Expense ex(String uuid, double amt, String cat, String wallet, String merchant, String note, String trip, String split, long ts) {
        Db.Expense e = new Db.Expense();
        e.uuid = uuid; e.amount = amt; e.category = cat; e.walletName = wallet; e.merchant = merchant; e.note = note; e.trip = trip; e.split = split; e.ts = ts;
        return e;
    }
    public static void main(String[] a) throws Exception {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"));
        long t0 = Report.monthRange(2026, 11)[0];
        List<Db.Expense> l = Arrays.asList(
            ex("u1", 120, "FOOD", "Cash", "", "lunch, \"dosa\"", "", null, t0 + 3600_000L * 13),
            ex("u2", 1250.5, "TRANSPORT", "HDFC", "Uber", "", "Goa", null, t0 + 86400_000L * 2),
            ex("u3", 999, "SHOPPING", "UPI", "=HYPERLINK(\"http://x\")", "@cmd", "", Splits.fromText("Ravi:300, Sita:200"), t0 + 86400_000L * 5),
            ex("u4", 80, "FOOD", "Cash", "", "చాయ్ / चाय", "", null, t0 + 86400_000L * 5 + 1));
        Db.Income in = new Db.Income(); in.amount = 50000; in.note = "Salary"; in.ts = t0 + 86400_000L;
        FileOutputStream o = new FileOutputStream(a[0] + "/export.csv"); Exporter.writeCsv(o, l); o.close();
        o = new FileOutputStream(a[0] + "/export.xlsx"); Exporter.writeXlsx(o, l, Collections.singletonList(in)); o.close();
    }
}
