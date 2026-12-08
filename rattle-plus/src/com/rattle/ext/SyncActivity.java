package com.rattle.ext;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import org.json.JSONObject;

/** Google Drive sync setup: sign in (device code), sync password, sync now, sign out. */
public class SyncActivity extends Base {
    private final AtomicBoolean cancel = new AtomicBoolean();

    @Override protected void build() {
        title(Str.t("sync"));
        root.addView(text("Your data syncs through YOUR Google Drive in a hidden app folder. It is encrypted on this phone with your sync password before upload — Google, GitHub or anyone else only ever sees scrambled bytes. Use the same password on every phone and on the PC app.", 13, SUB, false));
        boolean signed = Vault.get(this, "g_refresh") != null, pw = Vault.get(this, "sync_pw") != null;
        long last = Ext.prefs(this).getLong("last_sync", 0);

        LinearLayout a = card(root);
        a.addView(text("1. Sync password: " + (pw ? "✓ set" : "not set"), 15, TEXT, true));
        button(a, pw ? "Change sync password" : "Set sync password", v -> setPw());

        LinearLayout b = card(root);
        b.addView(text("2. Google account: " + (signed ? "✓ signed in" : "not signed in"), 15, TEXT, true));
        if (DriveSync.clientId(this).isEmpty() || Ext.prefs(this).getBoolean("show_client", false)) {
            b.addView(text("Google sign-in ID (from your own free Google Cloud project — see the setup guide in the repo, docs/DRIVE_SYNC_SETUP.md):", 12, SUB, false));
            EditText id = input(b, "Client ID …apps.googleusercontent.com", DriveSync.clientId(this), false);
            EditText sec = input(b, "Client secret", "", false);
            sec.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            button(b, "Save IDs", v -> {
                Ext.prefs(this).edit().putString("g_client_id", id.getText().toString().trim()).putBoolean("show_client", false).apply();
                if (!sec.getText().toString().trim().isEmpty()) Vault.put(this, "g_client_secret", sec.getText().toString().trim());
                rebuild();
            });
        } else if (!signed) {
            button(b, "Sign in with Google", v -> signIn());
        } else {
            LinearLayout r = row(b);
            smallButton(r, "Sign out", v -> bg(() -> DriveSync.signOut(this), this::rebuild));
            smallButton(r, "Change IDs", v -> { Ext.prefs(this).edit().putBoolean("show_client", true).apply(); rebuild(); });
        }

        LinearLayout c = card(root);
        c.addView(text("3. Sync", 15, TEXT, true));
        c.addView(text("Last sync: " + (last == 0 ? "never" : new SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(last)) + " · runs daily and whenever you open Rattle+", 13, SUB, false));
        TextView status = text("", 13, ACCENT, false);
        c.addView(status);
        if (signed && pw) button(c, "🔄 Sync now", v -> {
            status.setText("Syncing…");
            final String[] msg = {""};
            new Thread(() -> {
                try { msg[0] = DriveSync.sync(this); } catch (Exception e) { msg[0] = "⚠ " + e.getMessage(); Ext.log(this, e); }
                runOnUiThread(() -> status.setText(msg[0]));
            }).start();
        });
        c.addView(text("PC version: open the Rattle web app (GitHub Pages link in the repo README) in Chrome/Edge → Install → sign in with the same Google account and password.", 12, SUB, false));
    }

    void setPw() {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(18), dp(8), dp(18), 0);
        EditText p1 = input(l, "Sync password (10+ characters)", "", false), p2 = input(l, "Repeat", "", false);
        p1.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        p2.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        dialog("Sync password").setView(l).setPositiveButton(Str.t("save"), (d, w) -> {
            String s = p1.getText().toString();
            if (s.length() < 10) { toast("Use at least 10 characters"); return; }
            if (!s.equals(p2.getText().toString())) { toast("Passwords don't match"); return; }
            Vault.put(this, "sync_pw", s);
            rebuild();
        }).setNegativeButton(Str.t("cancel"), null).show();
    }

    void signIn() {
        toast("Contacting Google…");
        new Thread(() -> {
            try {
                JSONObject flow = DriveSync.startDeviceFlow(this);
                if (!flow.has("user_code")) throw new Exception(flow.optString("error_description", flow.toString()));
                String code = flow.getString("user_code"), url = flow.optString("verification_url", "https://www.google.com/device");
                runOnUiThread(() -> {
                    ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    cm.setPrimaryClip(ClipData.newPlainText("code", code));
                    dialog("Sign in with Google").setMessage("1. Your code (copied):\n\n      " + code + "\n\n2. Tap Open, choose your Google account and paste the code.\n3. Come back here — Rattle finishes automatically.")
                            .setPositiveButton("Open", (d, w) -> startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url))))
                            .setNegativeButton(Str.t("cancel"), (d, w) -> cancel.set(true)).show();
                });
                cancel.set(false);
                boolean ok = DriveSync.pollDeviceFlow(this, flow, cancel);
                runOnUiThread(() -> { toast(ok ? "Signed in ✓" : "Sign-in not completed"); rebuild(); });
            } catch (Exception e) {
                Ext.log(this, e);
                runOnUiThread(() -> toast("Sign-in failed: " + e.getMessage()));
            }
        }).start();
    }

    @Override protected void onDestroy() { cancel.set(true); super.onDestroy(); }
}
