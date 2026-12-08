package com.rattle.ext;

import java.util.LinkedHashMap;
import java.util.Map;

/** Split storage format: "Name=amount;Name=amount!" ('!' suffix on a name = settled). */
public final class Splits {
    public static String fromText(String t) {
        if (t == null) return null;
        StringBuilder b = new StringBuilder();
        for (String part : t.split(",")) {
            String[] kv = part.trim().split(":");
            if (kv.length != 2) continue;
            try { double a = Double.parseDouble(kv[1].trim()); if (b.length() > 0) b.append(';'); b.append(kv[0].trim().replace("=", "").replace(";", "")).append('=').append(a); } catch (Exception ignored) {}
        }
        return b.length() == 0 ? null : b.toString();
    }

    public static String toText(String s) {
        if (s == null) return "";
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, Double> e : parse(s).entrySet()) { if (b.length() > 0) b.append(", "); b.append(e.getKey()).append(':').append(Base.money(e.getValue()).replace(",", "")); }
        return b.toString();
    }

    public static LinkedHashMap<String, Double> parse(String s) {
        LinkedHashMap<String, Double> m = new LinkedHashMap<>();
        if (s == null) return m;
        for (String p : s.split(";")) { String[] kv = p.split("="); if (kv.length == 2) try { m.put(kv[0], Double.parseDouble(kv[1])); } catch (Exception ignored) {} }
        return m;
    }

    public static String settle(String s, String name) {
        LinkedHashMap<String, Double> m = parse(s);
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, Double> e : m.entrySet()) {
            String k = e.getKey().equals(name) && !k(e.getKey()) ? e.getKey() + "!" : e.getKey();
            if (b.length() > 0) b.append(';'); b.append(k).append('=').append(e.getValue());
        }
        return b.toString();
    }

    public static boolean k(String name) { return name.endsWith("!"); }
}
