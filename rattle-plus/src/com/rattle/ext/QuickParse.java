package com.rattle.ext;

import android.content.Context;
import com.rattle.app.util.ParsedVoiceExpense;
import com.rattle.app.util.VoiceExpenseParser;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Text → expenses. Uses Rattle's own voice parser when possible, else a simple "amount + words" rule. */
public final class QuickParse {
    static final Pattern NUM = Pattern.compile("(?i)(?:rs\\.?|inr|₹)?\\s*([0-9]+(?:[,.][0-9]+)*)");

    public static List<Db.Expense> parse(Context c, String text) {
        List<Db.Expense> out = new ArrayList<>();
        try {
            List<ParsedVoiceExpense> l = VoiceExpenseParser.INSTANCE.parseMultiple(text, new ArrayList<>());
            if (l != null) for (ParsedVoiceExpense p : l) {
                if (p.getAmount() == null || p.getAmount() <= 0) continue;
                Db.Expense e = new Db.Expense();
                e.amount = p.getAmount();
                e.category = p.getCategory() == null ? Cat.guess(text) : p.getCategory().name();
                e.merchant = p.getMerchant(); e.note = p.getNote();
                if ((e.note == null || e.note.isEmpty()) && (e.merchant == null || e.merchant.isEmpty())) e.note = text;
                e.source = "QUICK";
                e.walletId = Db.defaultWalletId(c);
                out.add(e);
            }
        } catch (Throwable t) { Ext.log(c, t); }
        if (!out.isEmpty()) return out;
        Db.Expense e = simple(text);
        if (e != null) { e.walletId = Db.defaultWalletId(c); out.add(e); }
        return out;
    }

    /** "120 lunch", "lunch 120", "Rs 1,250.50 groceries at dmart" */
    public static Db.Expense simple(String text) {
        if (text == null) return null;
        Matcher m = NUM.matcher(text);
        if (!m.find()) return null;
        String n = m.group(1).replace(",", "");
        double a;
        try { a = Double.parseDouble(n); } catch (Exception x) { return null; }
        if (a <= 0) return null;
        String rest = (text.substring(0, m.start()) + " " + text.substring(m.end()))
                .replaceAll("(?i)\\b(spent|paid|on|for|rs|rupees|inr)\\b", " ").replaceAll("\\s+", " ").trim();
        Db.Expense e = new Db.Expense();
        e.amount = a; e.note = rest.isEmpty() ? null : rest; e.category = Cat.guess(rest); e.source = "QUICK";
        return e;
    }
}
