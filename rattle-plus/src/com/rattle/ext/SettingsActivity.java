package com.rattle.ext;

import android.content.SharedPreferences;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;

public class SettingsActivity extends Base {
    @Override protected void build() {
        title(Str.t("settings"));
        SharedPreferences p = Ext.prefs(this);
        label(root, "Language / भाषा / భాష");
        LinearLayout l = row(root);
        lang(l, "English", "en"); lang(l, "हिन्दी", "hi"); lang(l, "తెలుగు", "te");
        check("AMOLED black theme (Rattle+ screens)", "amoled", false, true);
        check("Fingerprint / PIN lock for Rattle+", "lock", false, false);
        check("Smart alerts (budget 80%, unusual spends)", "alerts", true, false);
        check("Auto monthly PDF on the 1st", "auto_pdf", true, false);
        check("Dark PDF reports", "pdf_dark", false, false);
        check("Send History edits/deletes to Google Sheets", "sheets_edit_sync", true, false);
        label(root, "Google Sheets webhook URL (found automatically if set in Rattle)");
        EditText u = input(root, "https://script.google.com/macros/s/…/exec?key=…", SheetsSync.url(this), false);
        button(root, Str.t("save"), v -> { p.edit().putString("sheets_url", u.getText().toString().trim()).apply(); toast("Saved"); });
        root.addView(text("\nMain developer: " + Ext.AUTHOR + "\n" + Ext.COPYRIGHT, 13, ACCENT, false));
        root.addView(text("\nRattle+ keeps everything on this phone. Nothing is sent anywhere unless you turn on Google Drive Sync or Google Sheets.", 12, SUB, false));
    }

    void lang(LinearLayout r, String label, String code) {
        smallButton(r, (code.equals(Str.lang) ? "● " : "") + label, v -> { Str.lang = code; Ext.prefs(this).edit().putString("lang", code).apply(); rebuild(); });
    }

    void check(String label, String key, boolean def, boolean rebuildTheme) {
        CheckBox c = new CheckBox(this);
        c.setText(label); c.setTextColor(TEXT); c.setChecked(Ext.prefs(this).getBoolean(key, def));
        c.setOnCheckedChangeListener((b, on) -> {
            if ("lock".equals(key) && on && !deviceSecure(this)) {
                b.setChecked(false);
                toast("Set a screen lock (PIN / pattern / fingerprint) in phone Settings first");
                return;
            }
            Ext.prefs(this).edit().putBoolean(key, on).apply();
            if (rebuildTheme) recreate();
        });
        root.addView(c);
    }
}
