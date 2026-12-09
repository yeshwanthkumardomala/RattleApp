package com.rattle.ext;

import android.widget.CheckBox;
import android.widget.LinearLayout;
import java.io.File;
import java.util.Calendar;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class ReportsActivity extends Base {
    @Override protected void build() {
        title(Str.t("reports"));
        Calendar k = Calendar.getInstance();
        int y = k.get(Calendar.YEAR), m = k.get(Calendar.MONTH);
        CheckBox dark = new CheckBox(this); dark.setText("Dark PDF"); dark.setTextColor(SUB);
        dark.setChecked(Ext.prefs(this).getBoolean("pdf_dark", false));
        dark.setOnCheckedChangeListener((b, c) -> Ext.prefs(this).edit().putBoolean("pdf_dark", c).apply());
        root.addView(dark);
        label(root, Str.t("pdf_month"));
        for (int i = 0; i < 6; i++) {
            Calendar c = Calendar.getInstance(); c.add(Calendar.MONTH, -i);
            int yy = c.get(Calendar.YEAR), mm = c.get(Calendar.MONTH);
            LinearLayout r = row(root);
            r.addView(text(Report.monthName(yy, mm), 15, TEXT, false), new LinearLayout.LayoutParams(0, -2, 1.4f));
            smallButton(r, "PDF", v -> make(() -> Pdf.month(this, yy, mm), "application/pdf"));
            smallButton(r, "Excel", v -> make(() -> { long[] rr = Report.monthRange(yy, mm); return Exporter.xlsx(this, Db.expenses(this, rr[0], rr[1]), Db.incomes(this, rr[0], rr[1]), ym(yy, mm)); }, "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
            smallButton(r, "CSV", v -> make(() -> { long[] rr = Report.monthRange(yy, mm); return Exporter.csv(this, Db.expenses(this, rr[0], rr[1]), ym(yy, mm)); }, "text/csv"));
        }
        label(root, Str.t("pdf_year"));
        LinearLayout yr = row(root);
        smallButton(yr, "" + y, v -> make(() -> Pdf.year(this, y), "application/pdf"));
        smallButton(yr, "" + (y - 1), v -> make(() -> Pdf.year(this, y - 1), "application/pdf"));
        Set<String> trips = new LinkedHashSet<>();
        for (Db.Expense e : Db.allExpenses(this)) if (e.trip != null && !e.trip.isEmpty()) trips.add(e.trip);
        if (!trips.isEmpty()) {
            label(root, Str.t("pdf_trip"));
            for (String t : trips) button(root, "#" + t, v -> make(() -> Pdf.trip(this, t), "application/pdf"));
        }
        label(root, "Everything (all time)");
        LinearLayout all = row(root);
        smallButton(all, "Excel", v -> make(() -> Exporter.xlsx(this, Db.allExpenses(this), Db.incomes(this, 0, Long.MAX_VALUE), "All"), "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"));
        smallButton(all, "CSV", v -> make(() -> Exporter.csv(this, Db.allExpenses(this), "All"), "text/csv"));
    }

    interface Maker { File make(); }

    void make(Maker m, String mime) {
        toast("Creating…");
        bg(() -> Share.file(this, m.make(), mime), null);
    }
    static String ym(int y, int m) { return y + "-" + String.format(java.util.Locale.US, "%02d", m + 1); }
}
