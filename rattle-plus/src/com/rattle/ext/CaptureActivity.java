package com.rattle.ext;

import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Parcelable;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import com.rattle.app.util.BankSmsParser;
import com.rattle.app.util.ParsedBankTransaction;
import com.rattle.app.util.ParsedReceipt;
import com.rattle.app.util.ReceiptScannerHelper;
import java.io.File;

/** "Share to Rattle" (text or screenshot) and the "Scan receipt" shortcut → confirm → saved with receipt photo. */
public class CaptureActivity extends Base {
    private Uri image;
    private File camFile;

    @Override protected boolean needsLock() { return false; }

    @Override protected void build() {
        title("➕ Rattle");
        Intent in = getIntent();
        String type = in.getType();
        if (Intent.ACTION_SEND.equals(in.getAction()) && type != null && type.startsWith("text/")) {
            String t = in.getStringExtra(Intent.EXTRA_TEXT);
            fromText(t == null ? "" : t);
        } else if (Intent.ACTION_SEND.equals(in.getAction()) && type != null && type.startsWith("image/")) {
            Parcelable p = in.getParcelableExtra(Intent.EXTRA_STREAM);
            if (p instanceof Uri) ocr((Uri) p); else finish();
        } else {
            root.addView(text("Scan a bill or payment screenshot", 15, TEXT, false));
            button(root, "📷 Take photo", v -> camera());
            button(root, "🖼 Choose from gallery", v -> startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), 702));
        }
    }

    void fromText(String t) {
        Db.Expense e = null;
        try {
            ParsedBankTransaction p = BankSmsParser.INSTANCE.parse("SHARE", t);
            if (p != null && !p.isCredit() && p.getAmount() > 0) {
                e = new Db.Expense(); e.amount = p.getAmount(); e.merchant = p.getMerchant();
                e.category = p.getCategory() == null ? Cat.guess(t) : p.getCategory().name();
                e.extId = p.getReferenceId(); e.source = "SHARE";
            }
        } catch (Throwable x) { Ext.log(this, x); }
        if (e == null) e = QuickParse.simple(t);
        if (e == null) { e = new Db.Expense(); e.note = t.length() > 80 ? t.substring(0, 80) : t; }
        confirm(e);
    }

    void camera() {
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(android.Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{android.Manifest.permission.CAMERA}, 71);
            return;
        }
        File d = new File(getCacheDir(), "plus"); d.mkdirs();
        camFile = new File(d, "cam_" + System.currentTimeMillis() + ".jpg");
        Uri u = Share.uri(this, camFile);
        Intent i = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).putExtra(android.provider.MediaStore.EXTRA_OUTPUT, u)
                .addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try { startActivityForResult(i, 701); } catch (Exception ex) { toast("No camera app"); }
    }

    @Override public void onRequestPermissionsResult(int req, String[] p, int[] g) {
        if (req == 71 && g.length > 0 && g[0] == PackageManager.PERMISSION_GRANTED) camera();
    }

    @Override protected void onResult(int req, int res, Intent data) {
        if (res != RESULT_OK) return;
        if (req == 701 && camFile != null && camFile.length() > 0) ocr(Uri.fromFile(camFile));
        if (req == 702 && data != null && data.getData() != null) ocr(data.getData());
    }

    /** OCR with Rattle's own on-device ML Kit receipt engine (suspend fun called via a Continuation). */
    void ocr(Uri u) {
        image = u;
        toast("Reading receipt…");
        root.removeAllViews();
        title("➕ Rattle");
        root.addView(text("Reading receipt on-device…", 15, SUB, false));
        w3.d cont = new w3.d() {
            @Override public w3.i getContext() { return w3.j.m; }
            @Override public void resumeWith(Object o) { runOnUiThread(() -> afterOcr(o instanceof ParsedReceipt ? (ParsedReceipt) o : null)); }
        };
        try {
            Object r = ReceiptScannerHelper.INSTANCE.scanReceiptUri(this, u, cont);
            if (r instanceof ParsedReceipt) afterOcr((ParsedReceipt) r);
        } catch (Throwable t) { Ext.log(this, t); afterOcr(null); }
    }

    private boolean ocrDone;

    void afterOcr(ParsedReceipt r) {
        if (ocrDone) return;
        ocrDone = true;
        // diagnostics only (no receipt text in logs): did OCR read anything?
        android.util.Log.i("RattleOCR", r == null ? "no result" : "chars=" + (r.getRawText() == null ? 0 : r.getRawText().length()) + " amount=" + (r.getAmount() != null));
        Db.Expense e = new Db.Expense();
        if (r != null) {
            if (r.getAmount() != null) e.amount = r.getAmount();
            e.merchant = r.getMerchantName();
            e.category = r.getSuggestedCategory() == null ? Cat.guess(e.merchant) : r.getSuggestedCategory().name();
        }
        e.source = "RECEIPT";
        confirm(e);
    }

    void confirm(Db.Expense e) {
        root.removeAllViews();
        title("➕ Rattle");
        LinearLayout l = card(root);
        label(l, Str.t("amount"));
        EditText amt = input(l, "₹", e.amount > 0 ? money(e.amount).replace(",", "") : "", true);
        label(l, Str.t("note"));
        EditText note = input(l, "", e.merchant != null ? e.merchant : e.note, false);
        label(l, Str.t("category"));
        Spinner cat = new Spinner(this);
        cat.setAdapter(new android.widget.ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, HistoryActivity.catLabels()));
        cat.setSelection(Cat.index(e.category));
        l.addView(cat);
        if (image != null) l.addView(text("🧾 Receipt photo will be attached", 13, ACCENT, false));
        button(root, Str.t("save"), v -> {
            double a = HistoryActivity.num(amt, -1);
            if (a <= 0) { toast("Enter an amount"); return; }
            e.amount = a;
            String n = note.getText().toString().trim();
            if (e.merchant != null) e.merchant = n; else e.note = n;
            e.category = Cat.KEYS[cat.getSelectedItemPosition()];
            e.walletId = Db.defaultWalletId(this);
            e.ts = System.currentTimeMillis();
            bg(() -> {
                Db.upsertExpense(this, e);
                if (image != null) { e.receipt = Receipts.save(this, image, e.uuid); Db.saveMeta(this, e); }
                if (camFile != null) camFile.delete();
            }, () -> { toast(Str.f("logged", money(e.amount), e.label())); finish(); });
        });
        button(root, Str.t("cancel"), v -> finish());
    }
}
