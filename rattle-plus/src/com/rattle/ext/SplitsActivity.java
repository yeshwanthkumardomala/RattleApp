package com.rattle.ext;

import android.content.Intent;
import android.net.Uri;
import android.widget.LinearLayout;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Who owes you, from expenses marked as split. "Ask" sends a WhatsApp/any-app message. */
public class SplitsActivity extends Base {
    @Override protected void build() {
        title(Str.t("splits"));
        root.addView(text("Add a split while editing an expense in History: \"Ravi:200, Sita:150\".", 13, SUB, false));
        Map<String, Double> owed = new LinkedHashMap<>();
        Map<String, StringBuilder> detail = new LinkedHashMap<>();
        List<Db.Expense> all = Db.allExpenses(this);
        for (Db.Expense e : all) {
            for (Map.Entry<String, Double> s : Splits.parse(e.split).entrySet()) {
                if (Splits.k(s.getKey())) continue;
                String n = s.getKey();
                owed.put(n, (owed.containsKey(n) ? owed.get(n) : 0) + s.getValue());
                if (!detail.containsKey(n)) detail.put(n, new StringBuilder());
                detail.get(n).append("• ").append(e.label()).append(" ₹").append(money(s.getValue())).append('\n');
            }
        }
        if (owed.isEmpty()) { root.addView(text("Nobody owes you anything 🎉", 15, TEXT, false)); return; }
        for (Map.Entry<String, Double> o : owed.entrySet()) {
            LinearLayout c = card(root);
            c.addView(text(o.getKey() + " owes you ₹" + money(o.getValue()), 16, TEXT, true));
            c.addView(text(detail.get(o.getKey()).toString().trim(), 12, SUB, false));
            LinearLayout r = row(c);
            smallButton(r, "Ask on WhatsApp", v -> {
                String msg = "Hi " + o.getKey() + ", gentle reminder: you owe me ₹" + money(o.getValue()) + "\n" + detail.get(o.getKey());
                Intent w = new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, msg).setPackage("com.whatsapp");
                try { startActivity(w); } catch (Exception ex) { Share.text(this, msg); }
            });
            smallButton(r, "Settled ✓", v -> bg(() -> {
                for (Db.Expense e : all) if (e.split != null && Splits.parse(e.split).containsKey(o.getKey())) {
                    e.split = Splits.settle(e.split, o.getKey()); e.updatedAt = System.currentTimeMillis(); Db.saveMeta(this, e);
                }
            }, this::rebuild));
        }
    }
}
