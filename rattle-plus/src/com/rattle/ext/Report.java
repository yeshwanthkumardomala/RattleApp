package com.rattle.ext;

import java.text.DateFormatSymbols;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Pure aggregation helpers (unit-testable, no Android calls). */
public final class Report {
    public static long[] monthRange(int y, int m) {
        Calendar k = Calendar.getInstance();
        k.clear(); k.set(y, m, 1, 0, 0, 0);
        long a = k.getTimeInMillis();
        k.add(Calendar.MONTH, 1);
        return new long[]{a, k.getTimeInMillis()};
    }

    public static long[] yearRange(int y) {
        return new long[]{monthRange(y, 0)[0], monthRange(y + 1, 0)[0]};
    }

    public static long[] dayRange(long t) {
        Calendar k = Calendar.getInstance(); k.setTimeInMillis(t);
        k.set(Calendar.HOUR_OF_DAY, 0); k.set(Calendar.MINUTE, 0); k.set(Calendar.SECOND, 0); k.set(Calendar.MILLISECOND, 0);
        long a = k.getTimeInMillis(); k.add(Calendar.DAY_OF_MONTH, 1);
        return new long[]{a, k.getTimeInMillis()};
    }

    public static String monthName(int y, int m) {
        return new DateFormatSymbols(Locale.getDefault()).getMonths()[m] + " " + y;
    }

    public static int daysIn(int y, int m) {
        Calendar k = Calendar.getInstance(); k.clear(); k.set(y, m, 1);
        return k.getActualMaximum(Calendar.DAY_OF_MONTH);
    }

    /** Real spending: ATM withdrawals are cash transfers, not spending. */
    public static List<Db.Expense> spending(List<Db.Expense> l) {
        List<Db.Expense> o = new ArrayList<>(); for (Db.Expense e : l) if (!Atm.isAtm(e)) o.add(e); return o;
    }

    public static List<Db.Expense> atm(List<Db.Expense> l) { return Atm.candidates(l); }

    /** Round chart axis: 4 steps of 1/2/2.5/5 x 10^n that cover max. returns the step. */
    public static double niceStep(double max) {
        if (max <= 0) return 1;
        double raw = max / 4, p = Math.pow(10, Math.floor(Math.log10(raw))), f = raw / p;
        double n = f <= 1 ? 1 : f <= 2 ? 2 : f <= 2.5 ? 2.5 : f <= 5 ? 5 : 10;
        double s = n * p;
        return s < 1 ? 1 : s;
    }

    public static double total(List<Db.Expense> l) { double s = 0; for (Db.Expense e : l) s += e.amount; return s; }

    /** category -> total, sorted desc. */
    public static LinkedHashMap<String, Double> byCategory(List<Db.Expense> l) {
        Map<String, Double> m = new java.util.HashMap<>();
        for (Db.Expense e : l) { String k = Cat.KEYS[Cat.index(e.category)]; add(m, k, e.amount); }
        return sortDesc(m);
    }

    public static LinkedHashMap<String, Double> byWallet(List<Db.Expense> l) {
        Map<String, Double> m = new java.util.HashMap<>();
        for (Db.Expense e : l) { String k = e.walletName == null ? "—" : e.walletName; add(m, k, e.amount); }
        return sortDesc(m);
    }

    public static LinkedHashMap<String, Double> byMerchant(List<Db.Expense> l) {
        Map<String, Double> m = new java.util.HashMap<>();
        for (Db.Expense e : l) { String k = e.label().trim(); if (k.isEmpty()) continue; add(m, k, e.amount); }
        return sortDesc(m);
    }

    /** index = day-of-month - 1 */
    public static double[] byDay(List<Db.Expense> l, int y, int m) {
        double[] d = new double[daysIn(y, m)];
        Calendar k = Calendar.getInstance();
        for (Db.Expense e : l) { k.setTimeInMillis(e.ts); if (k.get(Calendar.YEAR) == y && k.get(Calendar.MONTH) == m) d[k.get(Calendar.DAY_OF_MONTH) - 1] += e.amount; }
        return d;
    }

    public static double[] byMonth(List<Db.Expense> l, int y) {
        double[] d = new double[12];
        Calendar k = Calendar.getInstance();
        for (Db.Expense e : l) { k.setTimeInMillis(e.ts); if (k.get(Calendar.YEAR) == y) d[k.get(Calendar.MONTH)] += e.amount; }
        return d;
    }

    public static List<Db.Expense> biggest(List<Db.Expense> l, int n) {
        List<Db.Expense> c = new ArrayList<>(l);
        Collections.sort(c, (a, b) -> Double.compare(b.amount, a.amount));
        return c.subList(0, Math.min(n, c.size()));
    }

    static void add(Map<String, Double> m, String k, double v) { Double o = m.get(k); m.put(k, (o == null ? 0 : o) + v); }

    static LinkedHashMap<String, Double> sortDesc(Map<String, Double> m) {
        List<Map.Entry<String, Double>> es = new ArrayList<>(m.entrySet());
        Collections.sort(es, (a, b) -> Double.compare(b.getValue(), a.getValue()));
        LinkedHashMap<String, Double> out = new LinkedHashMap<>();
        for (Map.Entry<String, Double> e : es) out.put(e.getKey(), e.getValue());
        return out;
    }
}
