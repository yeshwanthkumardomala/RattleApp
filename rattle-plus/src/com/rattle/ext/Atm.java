package com.rattle.ext;

import android.content.ContentValues;
import android.content.Context;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** ATM withdrawals are transfers (bank -> cash), not spending. */
public final class Atm {
    public static boolean isAtm(Db.Expense e) {
        String t = (e.label() + " " + (e.note == null ? "" : e.note)).toLowerCase();
        return t.matches(".*\\b(atm|cash withdrawal|cash wdl|atm wdl|atw|nwd|cash wd)\\b.*");
    }

    public static List<Db.Expense> candidates(List<Db.Expense> l) {
        List<Db.Expense> o = new ArrayList<>();
        for (Db.Expense e : l) if (isAtm(e)) o.add(e);
        return o;
    }

    public static void convert(Context c, List<Db.Expense> list) {
        long cash = Db.cashWalletId(c);
        if (cash <= 0) return;
        for (Db.Expense e : list) {
            if (e.walletId == cash) continue;
            ContentValues v = new ContentValues();
            v.put("uuid", UUID.randomUUID().toString()); v.put("from_wallet", e.walletId); v.put("to_wallet", cash);
            v.put("amount", e.amount); v.put("ts", e.ts); v.put("note", e.label()); v.put("updated_at", System.currentTimeMillis());
            Db.ext(c).insert("transfers", null, v);
            Db.deleteExpense(c, e);                 // no longer "spent"
            Db.adjustOpening(c, e.walletId, -e.amount); // money left the bank
            Db.adjustOpening(c, cash, e.amount);        // and arrived in cash
        }
    }
}
