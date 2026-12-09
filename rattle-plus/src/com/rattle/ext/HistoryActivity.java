package com.rattle.ext;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import java.io.File;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/** Browse any month, search/filter, edit or delete any past entry, add expenses/income, receipts, ATM → cash. */
public class HistoryActivity extends Base {
    private int year, month;
    private boolean allMonths;
    private String q = "", fCat = null, fTrip = null;
    private long fWallet = -1;
    private double fMin = -1, fMax = -1;
    private Db.Expense pendingReceipt;
    private EditText searchBox;
    static final SimpleDateFormat DF = new SimpleDateFormat("EEE dd MMM, HH:mm", Locale.getDefault());

    private boolean openedPrefill;

    @Override protected void build() {
        if (year == 0) { Calendar k = Calendar.getInstance(); year = k.get(Calendar.YEAR); month = k.get(Calendar.MONTH); }
        if (!openedPrefill && getIntent() != null && getIntent().hasExtra("new_amount")) {
            // opened from the shake/voice quick-add panel: continue in the full editor
            openedPrefill = true;
            Db.Expense e = new Db.Expense();
            e.amount = getIntent().getDoubleExtra("new_amount", 0);
            e.note = getIntent().getStringExtra("new_note");
            String cat = getIntent().getStringExtra("new_category"); if (cat != null) e.category = cat;
            long w = getIntent().getLongExtra("new_wallet", 0);
            if (w > 0) e.walletId = w;
            root.post(() -> edit(e));
        }
        title(Str.t("history"));
        LinearLayout nav = row(root);
        smallButton(nav, "◀", v -> { shift(-1); });
        TextView mt = text(allMonths ? "All time" : Report.monthName(year, month), 17, TEXT, true);
        mt.setGravity(android.view.Gravity.CENTER);
        nav.addView(mt, new LinearLayout.LayoutParams(0, -2, 2f));
        smallButton(nav, "▶", v -> { shift(1); });

        searchBox = input(root, "🔍 " + Str.t("search"), q, false);
        searchBox.setOnEditorActionListener((v, a, e) -> { q = v.getText().toString(); rebuild(); return true; });
        LinearLayout fr = row(root);
        CheckBox all = new CheckBox(this); all.setText("All months"); all.setTextColor(SUB); all.setChecked(allMonths);
        all.setOnCheckedChangeListener((b, c) -> { allMonths = c; rebuild(); });
        fr.addView(all);
        smallButton(fr, "Filters" + (filtersOn() ? " •" : ""), v -> filters());
        smallButton(fr, "Apply", v -> { q = searchBox.getText().toString(); rebuild(); });

        LinearLayout acts = row(root);
        smallButton(acts, "➕ Expense", v -> edit(new Db.Expense()));
        smallButton(acts, "➕ " + Str.t("income"), v -> editIncome(new Db.Income()));

        long[] r = allMonths ? new long[]{0, Long.MAX_VALUE} : Report.monthRange(year, month);
        List<Db.Expense> list = filter(Db.expenses(this, r[0], r[1]));
        List<Db.Income> inc = Db.incomes(this, r[0], r[1]);

        double spent = Report.total(Report.spending(list)), atmSum = Report.total(Report.atm(list));
        double earned = 0; for (Db.Income i : inc) earned += i.amount;
        LinearLayout sum = card(root);
        sum.addView(text("Spent ₹" + money(spent) + "  ·  " + list.size() + " entries", 15, TEXT, true));
        if (atmSum > 0) sum.addView(text("ATM → cash ₹" + money(atmSum) + " (not counted)", 13, SUB, false));
        if (earned > 0) sum.addView(text(Str.t("income") + " ₹" + money(earned) + "  ·  " + Str.t("savings") + " " + rupees(earned - spent), 14, ACCENT, false));
        LinearLayout ex = row(sum);
        smallButton(ex, "PDF", v -> exportPdf());
        smallButton(ex, "CSV", v -> bg(() -> Share.file(this, Exporter.csv(this, list, "History"), "text/csv"), null));
        smallButton(ex, "Excel", v -> bg(() -> Share.file(this, Exporter.xlsx(this, list, inc, "History"), "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"), null));

        List<Db.Expense> atm = Atm.candidates(list);
        if (!atm.isEmpty() && Db.cashWalletId(this) > 0) {
            LinearLayout b = card(root);
            TextView t = text(Str.f("atm_banner", atm.size()), 14, ACCENT, false);
            b.addView(t);
            b.setOnClickListener(v -> { Atm.convert(this, atm); toast("Moved to Cash wallet"); rebuild(); });
        }

        for (Db.Income i : inc) {
            LinearLayout c = card(root);
            c.addView(text("+ ₹" + money(i.amount) + "  " + (i.note == null ? Str.t("income") : i.note), 15, 0xFF8BD17C, true));
            c.addView(text(DF.format(i.ts), 12, SUB, false));
            c.setOnClickListener(v -> editIncome(i));
        }
        String lastDay = "";
        for (Db.Expense e : list) {
            String day = new SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(e.ts);
            if (!day.equals(lastDay)) { label(root, day); lastDay = day; }
            LinearLayout c = card(root);
            LinearLayout line = row(c);
            View dot = new View(this); dot.setBackgroundColor(Cat.color(e.category));
            line.addView(dot, new LinearLayout.LayoutParams(dp(6), dp(32)));
            LinearLayout mid = new LinearLayout(this); mid.setOrientation(LinearLayout.VERTICAL); mid.setPadding(dp(10), 0, 0, 0);
            mid.addView(text(e.label() + (e.receipt != null ? "  🧾" : "") + (e.trip != null && !e.trip.isEmpty() ? "  #" + e.trip : "") + (e.split != null && !e.split.isEmpty() ? "  👥" : ""), 15, TEXT, true));
            mid.addView(text(Cat.label(e.category) + " · " + (e.walletName == null ? "" : e.walletName) + " · " + DF.format(e.ts), 12, SUB, false));
            line.addView(mid, new LinearLayout.LayoutParams(0, -2, 1f));
            line.addView(text("₹" + money(e.amount), 16, ACCENT, true));
            c.setOnClickListener(v -> edit(e));
            c.setOnLongClickListener(v -> { confirmDelete(e); return true; });
        }
        if (list.isEmpty()) root.addView(text("No entries.", 14, SUB, false));
    }

    private void shift(int d) {
        if (allMonths) return;
        month += d;
        if (month < 0) { month = 11; year--; } else if (month > 11) { month = 0; year++; }
        rebuild();
    }

    private boolean filtersOn() { return fCat != null || fWallet > 0 || fMin >= 0 || fMax >= 0 || fTrip != null; }

    private List<Db.Expense> filter(List<Db.Expense> in) {
        List<Db.Expense> out = new ArrayList<>();
        String s = q.toLowerCase();
        for (Db.Expense e : in) {
            if (!s.isEmpty() && !(e.label() + " " + (e.note == null ? "" : e.note) + " " + (e.trip == null ? "" : e.trip)).toLowerCase().contains(s)) continue;
            if (fCat != null && !fCat.equalsIgnoreCase(e.category)) continue;
            if (fWallet > 0 && e.walletId != fWallet) continue;
            if (fMin >= 0 && e.amount < fMin) continue;
            if (fMax >= 0 && e.amount > fMax) continue;
            if (fTrip != null && !fTrip.equalsIgnoreCase(e.trip)) continue;
            out.add(e);
        }
        return out;
    }

    private void filters() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(18), dp(8), dp(18), 0);
        Spinner cat = spinner(l, withAny(catLabels()), fCat == null ? 0 : Cat.index(fCat) + 1);
        List<Db.Wallet> ws = Db.wallets(this);
        List<String> wn = new ArrayList<>(); wn.add("Any wallet"); int sel = 0;
        for (int i = 0; i < ws.size(); i++) { wn.add(ws.get(i).name); if (ws.get(i).id == fWallet) sel = i + 1; }
        Spinner w = spinner(l, wn, sel);
        EditText min = inputIn(l, "Min ₹", fMin >= 0 ? money(fMin).replace(",", "") : "", true);
        EditText max = inputIn(l, "Max ₹", fMax >= 0 ? money(fMax).replace(",", "") : "", true);
        EditText trip = inputIn(l, Str.t("trip"), fTrip, false);
        dialog("Filters").setView(l).setPositiveButton("Apply", (d, x) -> {
            fCat = cat.getSelectedItemPosition() == 0 ? null : Cat.KEYS[cat.getSelectedItemPosition() - 1];
            fWallet = w.getSelectedItemPosition() == 0 ? -1 : ws.get(w.getSelectedItemPosition() - 1).id;
            fMin = num(min, -1); fMax = num(max, -1);
            fTrip = trip.getText().toString().trim().isEmpty() ? null : trip.getText().toString().trim();
            rebuild();
        }).setNeutralButton("Clear", (d, x) -> { fCat = null; fWallet = -1; fMin = fMax = -1; fTrip = null; rebuild(); }).show();
    }

    static List<String> catLabels() { List<String> l = new ArrayList<>(); for (String k : Cat.KEYS) l.add(Cat.label(k)); return l; }
    static List<String> withAny(List<String> l) { l.add(0, "Any category"); return l; }

    Spinner spinner(LinearLayout parent, List<String> items, int sel) {
        Spinner s = new Spinner(this);
        ArrayAdapter<String> a = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items);
        s.setAdapter(a); s.setSelection(Math.max(0, Math.min(sel, items.size() - 1)));
        parent.addView(s);
        return s;
    }

    EditText inputIn(LinearLayout parent, String hint, String val, boolean number) {
        label(parent, hint);
        return input(parent, hint, val, number);
    }

    static double num(EditText e, double def) {
        try { String s = e.getText().toString().replace(",", "").trim(); return s.isEmpty() ? def : Double.parseDouble(s); } catch (Exception x) { return def; }
    }

    /** Edit dialog for a new or existing expense. */
    void edit(Db.Expense e) {
        boolean isNew = e.id == 0;
        if (isNew) { if (e.ts <= 0) e.ts = System.currentTimeMillis(); if (e.walletId <= 0) e.walletId = Db.defaultWalletId(this); }
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(18), dp(8), dp(18), 0);
        EditText amt = inputIn(l, Str.t("amount"), e.amount > 0 ? money(e.amount).replace(",", "") : "", true);
        EditText note = inputIn(l, Str.t("note"), e.merchant != null && !e.merchant.isEmpty() ? e.merchant : e.note, false);
        label(l, Str.t("category"));
        Spinner cat = spinner(l, catLabels(), Cat.index(e.category));
        label(l, Str.t("wallet"));
        List<Db.Wallet> ws = Db.wallets(this);
        List<String> wn = new ArrayList<>(); int sel = 0;
        for (int i = 0; i < ws.size(); i++) { wn.add(ws.get(i).name); if (ws.get(i).id == e.walletId) sel = i; }
        Spinner w = spinner(l, wn, sel);
        final long[] ts = {e.ts};
        TextView date = text("📅 " + DF.format(ts[0]), 15, ACCENT, false);
        date.setPadding(0, dp(10), 0, dp(6));
        date.setOnClickListener(v -> {
            Calendar k = Calendar.getInstance(); k.setTimeInMillis(ts[0]);
            new DatePickerDialog(this, (dp, y, m, dd) -> { k.set(y, m, dd); ts[0] = k.getTimeInMillis(); date.setText("📅 " + DF.format(ts[0])); },
                    k.get(Calendar.YEAR), k.get(Calendar.MONTH), k.get(Calendar.DAY_OF_MONTH)).show();
        });
        l.addView(date);
        EditText trip = inputIn(l, Str.t("trip"), e.trip, false);
        EditText split = inputIn(l, Str.t("split"), Splits.toText(e.split), false);
        if (e.receipt != null && new File(e.receipt).exists()) {
            ImageView iv = new ImageView(this);
            Bitmap bm = Receipts.preview(e.receipt, 900);
            iv.setImageBitmap(bm); iv.setAdjustViewBounds(true); iv.setMaxHeight(dp(220));
            iv.setOnClickListener(v -> Share.file(this, new File(e.receipt), "image/jpeg"));
            l.addView(iv);
        }
        android.widget.ScrollView sv = new android.widget.ScrollView(this); sv.addView(l);
        android.app.AlertDialog.Builder b = dialog(isNew ? "New expense" : "Edit expense").setView(sv)
                .setPositiveButton(Str.t("save"), (d, x) -> {
                    if (!take(e, amt, note, cat, w, ws, ts[0], trip, split)) return;
                    bg(() -> { Db.upsertExpense(this, e); SheetsSync.push(this, e, false); }, this::rebuild);
                })
                .setNegativeButton(Str.t("cancel"), null)
                .setNeutralButton("🧾 " + Str.t("receipt"), (d, x) -> {
                    // keep what was typed: the receipt is attached after these fields are saved
                    if (!take(e, amt, note, cat, w, ws, ts[0], trip, split)) return;
                    pendingReceipt = e;
                    startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 501);
                });
        b.show();
    }

    @Override protected void onResult(int req, int res, Intent data) {
        if (req == 501 && res == RESULT_OK && data != null && pendingReceipt != null) {
            Uri u = data.getData();
            Db.Expense e = pendingReceipt;
            bg(() -> {
                Db.upsertExpense(this, e);
                e.receipt = Receipts.save(this, u, e.uuid);
                Db.saveMeta(this, e);
                SheetsSync.push(this, e, false);
            }, this::rebuild);
        }
    }

    /** Copies the dialog fields into e. false (with a toast) if the amount is missing. */
    private boolean take(Db.Expense e, EditText amt, EditText note, Spinner cat, Spinner w, List<Db.Wallet> ws, long ts, EditText trip, EditText split) {
        double a = num(amt, -1);
        if (a <= 0) { toast("Enter an amount"); return false; }
        e.amount = a;
        String n = note.getText().toString().trim();
        if (e.merchant != null && !e.merchant.isEmpty()) e.merchant = n; else e.note = n;
        e.category = Cat.KEYS[cat.getSelectedItemPosition()];
        if (!ws.isEmpty()) e.walletId = ws.get(w.getSelectedItemPosition()).id;
        e.ts = ts;
        e.trip = trip.getText().toString().trim();
        e.split = Splits.fromText(split.getText().toString());
        return true;
    }

    void confirmDelete(Db.Expense e) {
        dialog(Str.t("delete") + "?").setMessage("₹" + money(e.amount) + " · " + e.label())
                .setPositiveButton(Str.t("delete"), (d, x) -> bg(() -> { SheetsSync.push(this, e, true); Db.deleteExpense(this, e); }, this::rebuild))
                .setNegativeButton(Str.t("cancel"), null).show();
    }

    void editIncome(Db.Income i) {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(18), dp(8), dp(18), 0);
        EditText amt = inputIn(l, Str.t("amount"), i.amount > 0 ? money(i.amount).replace(",", "") : "", true);
        EditText note = inputIn(l, "Source (salary, refund…)", i.note, false);
        android.app.AlertDialog.Builder b = dialog(Str.t("income")).setView(l)
                .setPositiveButton(Str.t("save"), (d, x) -> {
                    double a = num(amt, -1); if (a <= 0) return;
                    i.amount = a; i.note = note.getText().toString().trim();
                    if (i.walletId == 0) i.walletId = Db.defaultWalletId(this);
                    bg(() -> Db.saveIncome(this, i), this::rebuild);
                }).setNegativeButton(Str.t("cancel"), null);
        if (i.id > 0) b.setNeutralButton(Str.t("delete"), (d, x) -> bg(() -> Db.deleteIncome(this, i), this::rebuild));
        b.show();
    }

    private void exportPdf() {
        toast("Creating PDF…");
        bg(() -> {
            File f = allMonths ? Pdf.year(this, year) : Pdf.month(this, year, month);
            Share.file(this, f, "application/pdf");
        }, null);
    }
}
