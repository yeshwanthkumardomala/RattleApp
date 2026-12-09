package com.rattle.ext;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.pdf.PdfDocument;
import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Native PDF reports (no libraries): monthly, year-end, trip. Light or dark. */
public final class Pdf {
    static final int W = 595, H = 842, M = 36;
    private final PdfDocument doc = new PdfDocument();
    private PdfDocument.Page page;
    private Canvas cv;
    private int pageNo = 0;
    float y;
    private final boolean dark;
    final int bg, ink, sub, accent, card;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final String footer;

    Pdf(Context c, String footer) {
        dark = Ext.prefs(c).getBoolean("pdf_dark", false);
        bg = dark ? 0xFF0B1320 : 0xFFFFFFFF;
        ink = dark ? 0xFFF5EFE0 : 0xFF1B1B1B;
        sub = dark ? 0xFFB8B2A3 : 0xFF6B6B6B;
        accent = 0xFFC5A059;
        card = dark ? 0xFF16223A : 0xFFF6F2E8;
        this.footer = footer;
        newPage();
    }

    void newPage() {
        if (page != null) finishPage();
        pageNo++;
        page = doc.startPage(new PdfDocument.PageInfo.Builder(W, H, pageNo).create());
        cv = page.getCanvas();
        cv.drawColor(bg);
        y = M;
    }

    private void finishPage() {
        p.setColor(sub); p.setTextSize(8); p.setTypeface(Typeface.DEFAULT);
        cv.drawText(footer + "  ·  page " + pageNo, M, H - 18, p);
        p.setTextAlign(Paint.Align.RIGHT); cv.drawText("Rattle by " + Ext.AUTHOR + " · © 2026", W - M, H - 18, p); p.setTextAlign(Paint.Align.LEFT);
        doc.finishPage(page);
    }

    void need(float h) { if (y + h > H - 40) newPage(); }

    void text(String s, float size, int color, boolean bold, float x) {
        p.setColor(color); p.setTextSize(size); p.setTypeface(bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
        cv.drawText(s, x, y, p);
    }

    void heading(String s) { heading(s, 60); }

    void heading(String s, float follow) {
        need(42 + follow); y += 22;
        text(s, 14, accent, true, M);
        y += 8;
        p.setColor(accent); p.setStrokeWidth(1);
        cv.drawLine(M, y, W - M, y, p);
        y += 12;
    }

    void header(String title, String subtitle) {
        p.setColor(dark ? 0xFF16223A : 0xFF0B1320);
        cv.drawRect(0, 0, W, 86, p);
        y = 40; text("⚡ RATTLE", 11, accent, true, M);
        y = 64; text(title, 20, 0xFFF5EFE0, true, M);
        y = 80; text(subtitle, 9, 0xFFB8B2A3, false, M);
        y = 110;
    }

    void kpis(String[][] kv) {
        float w = (W - 2 * M - (kv.length - 1) * 8f) / kv.length;
        float x = M;
        for (String[] k : kv) {
            p.setColor(card); cv.drawRoundRect(new RectF(x, y, x + w, y + 52), 8, 8, p);
            float yy = y;
            y = yy + 18; text(k[0], 8, sub, false, x + 10);
            y = yy + 40; text(k[1], 15, ink, true, x + 10);
            y = yy;
            x += w + 8;
        }
        y += 62;
    }

    void donut(Map<String, Double> data, boolean categories) {
        need(190);
        float cx = M + 85, cy = y + 85, r = 75;
        double tot = 0; for (double v : data.values()) tot += v;
        RectF o = new RectF(cx - r, cy - r, cx + r, cy + r);
        float a = -90; int i = 0;
        p.setStyle(Paint.Style.FILL);
        for (Map.Entry<String, Double> e : data.entrySet()) {
            float sw = tot <= 0 ? 0 : (float) (e.getValue() / tot * 360);
            p.setColor(categories ? Cat.color(e.getKey()) : palette(i));
            cv.drawArc(o, a, sw, true, p);
            a += sw; i++;
        }
        p.setColor(bg); cv.drawCircle(cx, cy, r * 0.55f, p);
        float yy = y;
        y = cy + 4; p.setTextAlign(Paint.Align.CENTER); text("₹" + Base.money(tot), 11, ink, true, cx); p.setTextAlign(Paint.Align.LEFT);
        // legend
        y = yy + 14; i = 0;
        for (Map.Entry<String, Double> e : data.entrySet()) {
            if (i >= 10) break;
            p.setColor(categories ? Cat.color(e.getKey()) : palette(i));
            cv.drawRect(M + 190, y - 8, M + 200, y + 2, p);
            String name = categories ? Cat.label(e.getKey()) : e.getKey();
            text(trim(name, 26), 10, ink, false, M + 208);
            String pct = tot > 0 ? String.format(Locale.US, "%.0f%%", e.getValue() / tot * 100) : "";
            p.setTextAlign(Paint.Align.RIGHT); text("₹" + Base.money(e.getValue()) + "  " + pct, 10, sub, false, W - M); p.setTextAlign(Paint.Align.LEFT);
            y += 16; i++;
        }
        y = Math.max(y, yy + 180);
    }

    void bars(double[] v, String[] labels, int every) {
        need(170);
        float top = y, h = 130, left = M + 34, right = W - M;
        double max = 0; for (double d : v) max = Math.max(max, d);
        double step = Report.niceStep(max); int steps = Math.max(1, (int) Math.ceil(max / step - 1e-9));
        max = step * steps;
        p.setColor(sub); p.setStrokeWidth(0.5f);
        for (int g = 0; g <= steps; g++) {
            float gy = top + h - h * g / (float) steps;
            cv.drawLine(left, gy, right, gy, p);
            y = gy + 3; text(Base.money(step * g), 7, sub, false, M);
        }
        float bw = (right - left) / v.length;
        for (int i = 0; i < v.length; i++) {
            float bh = (float) (v[i] / max * h);
            p.setColor(accent);
            cv.drawRect(left + i * bw + bw * 0.15f, top + h - bh, left + (i + 1) * bw - bw * 0.15f, top + h, p);
            if (i % every == 0) { y = top + h + 11; p.setTextAlign(Paint.Align.CENTER); text(labels[i], 7, sub, false, left + i * bw + bw / 2); p.setTextAlign(Paint.Align.LEFT); }
        }
        y = top + h + 24;
    }

    void hbars(Map<String, Double> data, Map<String, Double> limits, boolean categories) {
        double max = 0;
        for (double d : data.values()) max = Math.max(max, d);
        if (limits != null) for (double d : limits.values()) max = Math.max(max, d);
        if (max <= 0) max = 1;
        float left = M + 120, right = W - M - 90;
        int i = 0;
        for (Map.Entry<String, Double> e : data.entrySet()) {
            need(22);
            String name = categories ? Cat.label(e.getKey()) : e.getKey();
            text(trim(name, 22), 10, ink, false, M);
            float bw = (float) (e.getValue() / max * (right - left));
            Double lim = limits == null ? null : limits.get(e.getKey());
            p.setColor(card); cv.drawRoundRect(new RectF(left, y - 9, right, y + 2), 4, 4, p);
            p.setColor(lim != null && e.getValue() > lim ? 0xFFE76F51 : (categories ? Cat.color(e.getKey()) : palette(i)));
            cv.drawRoundRect(new RectF(left, y - 9, left + Math.max(2, bw), y + 2), 4, 4, p);
            if (lim != null && lim > 0) { float lx = left + (float) (lim / max * (right - left)); p.setColor(ink); p.setStrokeWidth(1.5f); cv.drawLine(lx, y - 12, lx, y + 5, p); }
            String val = "₹" + Base.money(e.getValue()) + (lim != null && lim > 0 ? " / " + Base.money(lim) : "");
            p.setTextAlign(Paint.Align.RIGHT); text(val, 9, sub, false, W - M); p.setTextAlign(Paint.Align.LEFT);
            y += 20; i++;
        }
    }

    void table(List<Db.Expense> list, boolean thumbs) {
        SimpleDateFormat df = new SimpleDateFormat("dd MMM", Locale.getDefault());
        float[] col = {M, M + 48, M + 260, M + 350, W - M};
        tableHead(col);
        int i = 0;
        for (Db.Expense e : list) {
            boolean hasImg = thumbs && e.receipt != null && new File(e.receipt).exists();
            float rh = hasImg ? 34 : 16;
            if (y + rh > H - 40) { newPage(); tableHead(col); }
            if (i++ % 2 == 0) { p.setColor(card); cv.drawRect(M - 4, y - 11, W - M + 4, y + rh - 11, p); }
            text(df.format(e.ts), 9, sub, false, col[0]);
            text(trim(e.label() + (e.trip != null && !e.trip.isEmpty() ? "  #" + e.trip : ""), 38), 9, ink, false, col[1]);
            text(trim(Cat.label(e.category), 14), 9, sub, false, col[2]);
            text(trim(e.walletName == null ? "" : e.walletName, 14), 9, sub, false, col[3]);
            p.setTextAlign(Paint.Align.RIGHT); text("₹" + Base.money(e.amount), 9, ink, true, col[4]); p.setTextAlign(Paint.Align.LEFT);
            if (hasImg) {
                Bitmap b = thumb(e.receipt);
                if (b != null) cv.drawBitmap(b, null, new RectF(col[2] - 34, y - 9, col[2] - 6, y + 19), null);
            }
            y += rh;
        }
    }

    private void tableHead(float[] col) {
        need(24);
        String[] h = {Str.t("date"), Str.t("note"), Str.t("category"), Str.t("wallet"), Str.t("amount")};
        for (int i = 0; i < 4; i++) text(h[i], 9, accent, true, col[i]);
        p.setTextAlign(Paint.Align.RIGHT); text(h[4], 9, accent, true, col[4]); p.setTextAlign(Paint.Align.LEFT);
        y += 14;
    }

    static Bitmap thumb(String path) {
        try {
            BitmapFactory.Options o = new BitmapFactory.Options(); o.inSampleSize = 8;
            return BitmapFactory.decodeFile(path, o);
        } catch (Throwable t) { return null; }
    }

    File save(Context c, String name) throws java.io.IOException {
        finishPage();
        page = null;
        File dir = new File(c.getCacheDir(), "plus"); dir.mkdirs();
        File f = new File(dir, name);
        FileOutputStream o = new FileOutputStream(f);
        doc.writeTo(o); o.close(); doc.close();
        return f;
    }

    static int palette(int i) { int[] c = {0xFFC5A059, 0xFF2A9D8F, 0xFFE76F51, 0xFF457B9D, 0xFFE9C46A, 0xFF9C6644, 0xFF8AB17D, 0xFFB56576, 0xFF6C757D, 0xFF264653}; return c[i % c.length]; }
    static String trim(String s, int n) { return s == null ? "" : s.length() <= n ? s : s.substring(0, n - 1) + "…"; }

    // ---------------- reports ----------------
    public static File month(Context c, int yr, int mo) {
        try {
            long[] r = Report.monthRange(yr, mo);
            List<Db.Expense> raw = Db.expenses(c, r[0], r[1]), l = Report.spending(raw), atm = Report.atm(raw);
            List<Db.Income> inc = Db.incomes(c, r[0], r[1]);
            double spent = Report.total(l), earned = 0; for (Db.Income i : inc) earned += i.amount;
            double budget = Db.budgetFor(c, null);
            String mn = Report.monthName(yr, mo);
            Pdf d = new Pdf(c, "Rattle · " + mn + " · generated " + new SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault()).format(System.currentTimeMillis()));
            d.header(Str.t("pdf_month") + " — " + mn, l.size() + " " + Str.t("transactions").toLowerCase() + " · private report, generated on-device");
            List<String[]> k = new ArrayList<>();
            k.add(new String[]{Str.t("month_total"), "₹" + Base.money(spent)});
            if (earned > 0) { k.add(new String[]{Str.t("income"), Base.rupees(earned)}); k.add(new String[]{Str.t("savings"), Base.rupees(earned - spent)}); }
            if (budget > 0) k.add(new String[]{Str.t("budget_left"), Base.rupees(budget - spent)});
            k.add(new String[]{"Avg / day", Base.rupees(Math.round(spent / Report.daysIn(yr, mo)))});
            d.kpis(k.toArray(new String[0][]));
            d.heading(Str.t("by_category")); d.donut(Report.byCategory(l), true);
            double[] days = Report.byDay(l, yr, mo);
            String[] lab = new String[days.length]; for (int i = 0; i < lab.length; i++) lab[i] = "" + (i + 1);
            d.heading(Str.t("by_day")); d.bars(days, lab, 3);
            d.heading(Str.t("by_wallet")); d.hbars(Report.byWallet(l), null, false);
            Map<String, Double> lim = new java.util.LinkedHashMap<>();
            Map<String, Double> cat = Report.byCategory(l);
            for (String key : Cat.KEYS) { double b = Db.budgetFor(c, key); if (b > 0) { lim.put(key, b); if (!cat.containsKey(key)) cat.put(key, 0.0); } }
            if (!lim.isEmpty() || budget > 0) {
                d.heading(Str.t("budget_vs"));
                if (budget > 0) { Map<String, Double> all = new java.util.LinkedHashMap<>(); all.put("Overall", spent); Map<String, Double> al = new java.util.LinkedHashMap<>(); al.put("Overall", budget); d.hbars(all, al, false); }
                Map<String, Double> withLim = new java.util.LinkedHashMap<>();
                for (String key : lim.keySet()) withLim.put(key, cat.get(key));
                d.hbars(withLim, lim, true);
            }
            Map<String, Double> tm = head(Report.byMerchant(l), 8);
            d.heading(Str.t("top_merchants"), Math.min(tm.size(), 4) * 20); d.hbars(tm, null, false);
            d.heading(Str.t("transactions"), 80); d.table(l, true);
            if (!atm.isEmpty()) { d.heading(Str.t("atm_section") + " — ₹" + Base.money(Report.total(atm)), 40); d.table(atm, false); }
            return d.save(c, "Rattle_" + yr + "-" + String.format(Locale.US, "%02d", mo + 1) + ".pdf");
        } catch (Exception e) { Ext.log(c, e); throw new RuntimeException(e); }
    }

    public static File year(Context c, int yr) {
        try {
            long[] r = Report.yearRange(yr);
            List<Db.Expense> l = Report.spending(Db.expenses(c, r[0], r[1]));
            List<Db.Income> inc = Db.incomes(c, r[0], r[1]);
            double spent = Report.total(l), earned = 0; for (Db.Income i : inc) earned += i.amount;
            Pdf d = new Pdf(c, "Rattle · " + yr);
            d.header(Str.t("pdf_year") + " — " + yr, l.size() + " " + Str.t("transactions").toLowerCase());
            double[] months = Report.byMonth(l, yr); int active = 0; for (double v : months) if (v > 0) active++;
            List<String[]> k = new ArrayList<>();
            k.add(new String[]{"Spent " + yr, Base.rupees(spent)});
            if (earned > 0) { k.add(new String[]{Str.t("income"), Base.rupees(earned)}); k.add(new String[]{Str.t("savings"), Base.rupees(earned - spent)}); }
            k.add(new String[]{"Avg / month", Base.rupees(Math.round(spent / Math.max(1, active)))});
            d.kpis(k.toArray(new String[0][]));
            String[] ml = new java.text.DateFormatSymbols(Locale.getDefault()).getShortMonths();
            d.heading(Str.t("trend")); d.bars(months, java.util.Arrays.copyOf(ml, 12), 1);
            d.heading(Str.t("by_category")); d.donut(Report.byCategory(l), true);
            d.heading(Str.t("top_merchants"), 80); d.hbars(head(Report.byMerchant(l), 10), null, false);
            d.heading(Str.t("biggest"), 80); d.table(Report.biggest(l, 15), false);
            return d.save(c, "Rattle_Year_" + yr + ".pdf");
        } catch (Exception e) { Ext.log(c, e); throw new RuntimeException(e); }
    }

    public static File trip(Context c, String tag) {
        try {
            List<Db.Expense> l = new ArrayList<>();
            for (Db.Expense e : Report.spending(Db.allExpenses(c))) if (tag.equalsIgnoreCase(e.trip)) l.add(e);
            Pdf d = new Pdf(c, "Rattle · #" + tag);
            d.header(Str.t("pdf_trip") + " — #" + tag, l.size() + " " + Str.t("transactions").toLowerCase());
            d.kpis(new String[][]{{"Total", "₹" + Base.money(Report.total(l))}, {"Entries", "" + l.size()}});
            d.heading(Str.t("by_category")); d.donut(Report.byCategory(l), true);
            d.heading(Str.t("transactions")); d.table(l, true);
            return d.save(c, "Rattle_Trip_" + tag.replaceAll("[^A-Za-z0-9]", "_") + ".pdf");
        } catch (Exception e) { Ext.log(c, e); throw new RuntimeException(e); }
    }

    static Map<String, Double> head(Map<String, Double> m, int n) {
        Map<String, Double> o = new java.util.LinkedHashMap<>(); int i = 0;
        for (Map.Entry<String, Double> e : m.entrySet()) { if (i++ >= n) break; o.put(e.getKey(), e.getValue()); }
        return o;
    }
}
