package com.rattle.ext;

import android.content.BroadcastReceiver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/** Bills & subscriptions + recurring-payment suggestions. */
public class RemindersActivity extends Base {
    @Override protected void build() {
        title(Str.t("reminders"));
        button(root, "➕ New reminder", v -> edit(0, "", 0, "BILLS", 1));
        Cursor q = Db.ext(this).rawQuery("SELECT id,name,amount,category,day,last_paid FROM reminders ORDER BY day", null);
        String ym = new java.text.SimpleDateFormat("yyyy-MM", Locale.US).format(System.currentTimeMillis());
        while (q.moveToNext()) {
            long id = q.getLong(0); String n = q.getString(1); double a = q.getDouble(2); String cat = q.getString(3); int day = q.getInt(4);
            boolean paid = ym.equals(q.getString(5));
            LinearLayout c = card(root);
            c.addView(text(n + "  ·  ₹" + money(a), 16, TEXT, true));
            c.addView(text("Due day " + day + " every month · " + Cat.label(cat) + (paid ? " · ✓ paid this month" : ""), 13, paid ? 0xFF8BD17C : SUB, false));
            LinearLayout r = row(c);
            if (!paid) smallButton(r, Str.t("paid"), v -> bg(() -> PaidReceiver.markPaid(this, id), this::rebuild));
            smallButton(r, "Edit", v -> edit(id, n, a, cat, day));
            smallButton(r, Str.t("delete"), v -> { deleteReminder(id); rebuild(); });
        }
        q.close();
        List<String[]> sug = recurring(this);
        if (!sug.isEmpty()) {
            label(root, "Looks recurring — tap to make a reminder:");
            for (String[] s : sug) {
                LinearLayout c = card(root);
                c.addView(text(s[0] + " · ₹" + s[1] + " · around day " + s[2], 14, ACCENT, false));
                c.setOnClickListener(v -> edit(0, s[0], Double.parseDouble(s[1].replace(",", "")), s[3], Integer.parseInt(s[2])));
            }
        }
    }

    void edit(long id, String name, double amt, String cat, int day) {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(18), dp(8), dp(18), 0);
        label(l, "Name (Netflix, Rent, EMI…)"); EditText n = input(l, "Name", name, false);
        label(l, Str.t("amount")); EditText a = input(l, "₹", amt > 0 ? money(amt).replace(",", "") : "", true);
        label(l, "Due day of month (1-31)"); EditText d = input(l, "Day", "" + day, true);
        label(l, Str.t("category"));
        Spinner s = new Spinner(this);
        s.setAdapter(new android.widget.ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, HistoryActivity.catLabels()));
        s.setSelection(Cat.index(cat)); l.addView(s);
        dialog(id == 0 ? "New reminder" : "Edit reminder").setView(l).setPositiveButton(Str.t("save"), (dd, x) -> {
            ContentValues v = new ContentValues();
            v.put("name", n.getText().toString().trim());
            v.put("amount", HistoryActivity.num(a, 0));
            v.put("day", Math.max(1, Math.min(31, (int) HistoryActivity.num(d, 1))));
            v.put("category", Cat.KEYS[s.getSelectedItemPosition()]);
            v.put("wallet_id", Db.defaultWalletId(this));
            v.put("updated_at", System.currentTimeMillis());
            if (id == 0) { v.put("uuid", UUID.randomUUID().toString()); Db.ext(this).insert("reminders", null, v); }
            else Db.ext(this).update("reminders", v, "id=?", new String[]{"" + id});
            rebuild();
        }).setNegativeButton(Str.t("cancel"), null).show();
    }

    /** Same merchant, similar amount (±10%), in 2+ different recent months, not already a reminder. */
    static List<String[]> recurring(Context c) {
        long since = System.currentTimeMillis() - 120L * 24 * 3600 * 1000;
        Map<String, List<Db.Expense>> g = new HashMap<>();
        for (Db.Expense e : Db.expenses(c, since, Long.MAX_VALUE)) {
            String k = e.label().toLowerCase(Locale.ROOT).replaceAll("[^a-z]", "");
            if (k.length() < 3) continue;
            if (!g.containsKey(k)) g.put(k, new ArrayList<>());
            g.get(k).add(e);
        }
        List<String[]> out = new ArrayList<>();
        Cursor q = Db.ext(c).rawQuery("SELECT lower(name) FROM reminders", null);
        List<String> have = new ArrayList<>(); while (q.moveToNext()) have.add(q.getString(0).replaceAll("[^a-z]", "")); q.close();
        for (Map.Entry<String, List<Db.Expense>> en : g.entrySet()) {
            if (have.contains(en.getKey())) continue;
            List<Db.Expense> l = en.getValue();
            java.util.Set<String> months = new java.util.HashSet<>();
            Db.Expense last = l.get(0);
            for (Db.Expense e : l) {
                if (Math.abs(e.amount - last.amount) > last.amount * 0.1) continue;
                Calendar k = Calendar.getInstance(); k.setTimeInMillis(e.ts);
                months.add(k.get(Calendar.YEAR) + "-" + k.get(Calendar.MONTH));
            }
            if (months.size() >= 2) {
                Calendar k = Calendar.getInstance(); k.setTimeInMillis(last.ts);
                out.add(new String[]{last.label(), money(last.amount), "" + k.get(Calendar.DAY_OF_MONTH), last.category});
            }
            if (out.size() >= 8) break;
        }
        return out;
    }

    void deleteReminder(long id) {
        Cursor q = Db.ext(this).rawQuery("SELECT uuid FROM reminders WHERE id=?", new String[]{"" + id});
        if (q.moveToFirst()) {
            ContentValues t = new ContentValues(); t.put("uuid", q.getString(0)); t.put("kind", "reminder"); t.put("deleted_at", System.currentTimeMillis());
            Db.ext(this).insertWithOnConflict("tombstones", null, t, android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE);
        }
        q.close();
        Db.ext(this).delete("reminders", "id=?", new String[]{"" + id});
    }
}
