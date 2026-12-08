package com.rattle.ext;

/** Categories exactly as stored by Rattle (ExpenseCategory enum names). */
public final class Cat {
    public static final String[] KEYS = {"FOOD", "TRANSPORT", "SHOPPING", "BILLS", "HEALTH", "FUN", "OTHER"};
    public static final int[] COLORS = {0xFFE76F51, 0xFF2A9D8F, 0xFFE9C46A, 0xFFF4A261, 0xFF457B9D, 0xFF9C6644, 0xFF6C757D};

    public static int index(String k) {
        for (int i = 0; i < KEYS.length; i++) if (KEYS[i].equalsIgnoreCase(k)) return i;
        return KEYS.length - 1;
    }
    public static int color(String k) { return COLORS[index(k)]; }
    public static String label(String k) { return Str.t("cat_" + KEYS[index(k)].toLowerCase()); }

    /** Guess a category from free text (used by share / reply / recurring). */
    public static String guess(String text) {
        String t = text == null ? "" : text.toLowerCase();
        if (t.matches(".*(swiggy|zomato|food|lunch|dinner|breakfast|cafe|coffee|tea|restaurant|hotel|biryani|pizza|grocer|bigbasket|blinkit|zepto|milk).*")) return "FOOD";
        if (t.matches(".*(uber|ola|rapido|petrol|fuel|diesel|metro|bus|train|irctc|cab|auto|parking|toll|fastag).*")) return "TRANSPORT";
        if (t.matches(".*(amazon|flipkart|myntra|ajio|meesho|shop|mall|store|cloth).*")) return "SHOPPING";
        if (t.matches(".*(bill|electric|recharge|jio|airtel|vi |bsnl|rent|emi|loan|broadband|wifi|gas|water|insurance|netflix|prime|hotstar|spotify|subscription).*")) return "BILLS";
        if (t.matches(".*(pharma|medic|hospital|doctor|clinic|apollo|1mg|netmeds|lab).*")) return "HEALTH";
        if (t.matches(".*(movie|pvr|inox|bookmyshow|game|party|trip|travel|bar|pub).*")) return "FUN";
        return "OTHER";
    }
}
