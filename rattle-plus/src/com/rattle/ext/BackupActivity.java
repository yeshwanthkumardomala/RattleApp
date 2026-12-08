package com.rattle.ext;

import android.content.Intent;
import android.net.Uri;
import android.text.InputType;
import android.widget.EditText;
import android.widget.LinearLayout;
import java.text.SimpleDateFormat;
import java.util.Locale;

public class BackupActivity extends Base {
    private char[] pendingPw;

    @Override protected void build() {
        title(Str.t("backup"));
        root.addView(text("Backups are locked with your password (AES-256). Without it nobody — not even you — can open the file, so remember it.", 13, SUB, false));
        long last = Ext.prefs(this).getLong("last_backup", 0);
        root.addView(text("Last backup: " + (last == 0 ? "never" : new SimpleDateFormat("dd MMM yyyy HH:mm", Locale.getDefault()).format(last)), 14, ACCENT, false));
        button(root, "💾 Back up now (choose where to save)", v -> askPw("Backup password", true, pw -> {
            pendingPw = pw;
            startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE, Backup.fileName()), 601);
        }));
        button(root, "♻ Restore from a backup file", v -> askPw("Password of that backup", false, pw -> {
            pendingPw = pw;
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), 602);
        }));
        LinearLayout a = card(root);
        String tree = Ext.prefs(this).getString("auto_backup_tree", null);
        a.addView(text("Weekly auto-backup: " + (tree == null ? "off" : "on"), 15, TEXT, true));
        a.addView(text("Pick any folder (phone storage, SD card, or a cloud folder app). The newest 4 backups are kept.", 13, SUB, false));
        LinearLayout r = row(a);
        smallButton(r, tree == null ? "Turn on" : "Change folder", v -> askPw("Auto-backup password", true, pw -> {
            Vault.put(this, "backup_pw", new String(pw));
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), 603);
        }));
        if (tree != null) smallButton(r, "Turn off", v -> { Ext.prefs(this).edit().remove("auto_backup_tree").apply(); Vault.put(this, "backup_pw", null); rebuild(); });
    }

    interface PwCb { void ok(char[] pw); }

    void askPw(String title, boolean confirm, PwCb cb) {
        LinearLayout l = new LinearLayout(this); l.setOrientation(LinearLayout.VERTICAL); l.setPadding(dp(18), dp(8), dp(18), 0);
        EditText a = input(l, "Password (8+ characters)", "", false);
        a.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText b = confirm ? input(l, "Repeat password", "", false) : null;
        if (b != null) b.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        dialog(title).setView(l).setPositiveButton("OK", (d, w) -> {
            String p = a.getText().toString();
            if (p.length() < 8) { toast("Use at least 8 characters"); return; }
            if (b != null && !p.equals(b.getText().toString())) { toast("Passwords don't match"); return; }
            cb.ok(p.toCharArray());
        }).setNegativeButton(Str.t("cancel"), null).show();
    }

    @Override protected void onResult(int req, int res, Intent data) {
        if (res != RESULT_OK || data == null) return;
        Uri u = data.getData();
        if (req == 601) bg(() -> { try { Backup.writeTo(this, u, pendingPw); } catch (Exception e) { throw new RuntimeException(e); } }, () -> { toast("Backup saved ✓"); rebuild(); });
        if (req == 602) {
            final int[] n = {0};
            bg(() -> { try { n[0] = Backup.restore(this, u, pendingPw); } catch (Exception e) { throw new RuntimeException(e.getMessage()); } }, () -> { toast("Restored " + n[0] + " records ✓"); rebuild(); });
        }
        if (req == 603) {
            getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            Ext.prefs(this).edit().putString("auto_backup_tree", u.toString()).putLong("last_backup", 0).apply();
            bg(() -> { try { Backup.autoBackupIfDue(this); } catch (Exception e) { throw new RuntimeException(e); } }, () -> { toast("Auto-backup on ✓ (first backup written)"); rebuild(); });
        }
    }
}
