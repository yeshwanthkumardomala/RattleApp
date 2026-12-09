package com.rattle.ext;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.List;

/**
 * Bottom "quick add" panel drawn over whatever app is open (needs "Display over other apps").
 * Opened by the shake gesture / wake word, so the user types the amount right away instead of
 * having to tap a notification. "More / Edit" opens the full editor (allowed while our window is visible).
 */
public final class QuickSheet {
    static final int BG = 0xFF101A2C, CARD = 0xFF1B2840, TEXT = 0xFFF5EFE0, SUB = 0xFFB8B2A3, ACCENT = 0xFFC5A059;
    private static View shown;

    /** True if the panel can be shown now (overlay permission granted and phone unlocked). */
    public static boolean available(Context c) {
        if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(c)) return false;
        KeyguardManager km = (KeyguardManager) c.getSystemService(Context.KEYGUARD_SERVICE);
        return km == null || !km.isKeyguardLocked();
    }

    public static void show(Context ctx, String source, String spoken) {
        new Handler(Looper.getMainLooper()).post(() -> {
            try { build(ctx.getApplicationContext(), source, spoken); } catch (Throwable t) { Ext.log(ctx, t); }
        });
    }

    static void dismiss(Context c) {
        if (shown == null) return;
        try {
            InputMethodManager im = (InputMethodManager) c.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (im != null) im.hideSoftInputFromWindow(shown.getWindowToken(), 0);
            ((WindowManager) c.getSystemService(Context.WINDOW_SERVICE)).removeView(shown);
        } catch (Throwable ignored) {}
        shown = null;
    }

    private static int dp(Context c, float v) { return Math.round(v * c.getResources().getDisplayMetrics().density); }

    private static GradientDrawable round(int color, float r, int stroke) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(r);
        if (stroke != 0) d.setStroke(2, stroke);
        return d;
    }

    private static void build(Context c, String source, String spoken) {
        if (shown != null) return;
        Str.lang = Ext.prefs(c).getString("lang", "en");
        WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);

        // dimmed full-screen root: tap outside the panel closes it
        FrameLayout root = new FrameLayout(c) {
            @Override public boolean dispatchKeyEvent(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.KEYCODE_BACK && e.getAction() == KeyEvent.ACTION_UP) { dismiss(c); return true; }
                return super.dispatchKeyEvent(e);
            }
        };
        root.setBackgroundColor(0x88000000);

        LinearLayout sheet = new LinearLayout(c);
        sheet.setOrientation(LinearLayout.VERTICAL);
        sheet.setPadding(dp(c, 20), dp(c, 14), dp(c, 20), dp(c, 20));
        GradientDrawable sbg = new GradientDrawable(); sbg.setColor(BG);
        float r = dp(c, 22); sbg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        sheet.setBackground(sbg);
        sheet.setClickable(true); // touches on the panel don't close it
        root.setOnTouchListener((v, e) -> { if (e.getAction() == MotionEvent.ACTION_UP) dismiss(c); return true; });

        View handle = new View(c); handle.setBackground(round(0xFF3A4660, dp(c, 3), 0));
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(dp(c, 40), dp(c, 5)); hp.gravity = Gravity.CENTER_HORIZONTAL; hp.bottomMargin = dp(c, 10);
        sheet.addView(handle, hp);

        TextView title = new TextView(c);
        title.setText(("voice_wake_word".equals(source) ? "🎙 " : "⚡ ") + Str.t("add_expense"));
        title.setTextColor(ACCENT); title.setTextSize(16); title.setTypeface(null, android.graphics.Typeface.BOLD);
        sheet.addView(title);

        // amount
        LinearLayout amtRow = new LinearLayout(c); amtRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView rs = new TextView(c); rs.setText("₹"); rs.setTextColor(TEXT); rs.setTextSize(30);
        amtRow.addView(rs);
        EditText amt = new EditText(c);
        amt.setHint("0"); amt.setHintTextColor(0xFF5A6478); amt.setTextColor(TEXT); amt.setTextSize(30);
        amt.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        amt.setBackground(null); amt.setSingleLine(true);
        amtRow.addView(amt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        sheet.addView(amtRow);

        EditText note = new EditText(c);
        note.setHint(Str.t("note")); note.setHintTextColor(0xFF5A6478); note.setTextColor(TEXT); note.setTextSize(16);
        note.setSingleLine(true); note.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        note.setBackground(round(CARD, dp(c, 10), 0)); note.setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 10));
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); np.topMargin = dp(c, 4);
        sheet.addView(note, np);

        // category chips
        final String[] cat = {"OTHER"};
        final boolean[] catPicked = {false};
        LinearLayout chips = new LinearLayout(c);
        TextView[] catViews = new TextView[Cat.KEYS.length];
        Runnable paintCats = () -> {
            for (int i = 0; i < Cat.KEYS.length; i++) {
                boolean on = Cat.KEYS[i].equals(cat[0]);
                catViews[i].setBackground(round(on ? Cat.color(Cat.KEYS[i]) : CARD, dp(c, 16), 0));
                catViews[i].setTextColor(on ? 0xFF101010 : TEXT);
            }
        };
        for (int i = 0; i < Cat.KEYS.length; i++) {
            final String k = Cat.KEYS[i];
            TextView t = chip(c, Cat.label(k));
            t.setOnClickListener(v -> { cat[0] = k; catPicked[0] = true; paintCats.run(); });
            catViews[i] = t; chips.addView(t);
        }
        HorizontalScrollView hs = new HorizontalScrollView(c); hs.setHorizontalScrollBarEnabled(false); hs.addView(chips);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); cp.topMargin = dp(c, 12);
        sheet.addView(hs, cp);
        paintCats.run();
        note.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int d) {}
            public void onTextChanged(CharSequence s, int a, int b, int d) {}
            public void afterTextChanged(Editable s) { if (!catPicked[0]) { cat[0] = Cat.guess(s.toString()); paintCats.run(); } }
        });

        // wallet chips
        List<Db.Wallet> ws = Db.wallets(c);
        final long[] wallet = {ws.isEmpty() ? Db.defaultWalletId(c) : ws.get(0).id};
        if (ws.size() > 1) {
            LinearLayout wl = new LinearLayout(c);
            TextView[] wv = new TextView[ws.size()];
            Runnable paintW = () -> { for (int i = 0; i < ws.size(); i++) { boolean on = ws.get(i).id == wallet[0]; wv[i].setBackground(round(on ? ACCENT : CARD, dp(c, 16), 0)); wv[i].setTextColor(on ? 0xFF101010 : TEXT); } };
            for (int i = 0; i < ws.size(); i++) {
                final long id = ws.get(i).id;
                TextView t = chip(c, ws.get(i).name);
                t.setOnClickListener(v -> { wallet[0] = id; paintW.run(); });
                wv[i] = t; wl.addView(t);
            }
            HorizontalScrollView hw = new HorizontalScrollView(c); hw.setHorizontalScrollBarEnabled(false); hw.addView(wl);
            LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); wp.topMargin = dp(c, 8);
            sheet.addView(hw, wp);
            paintW.run();
        }

        // prefill from voice ("120 lunch")
        if (spoken != null && !spoken.trim().isEmpty()) {
            Db.Expense p = QuickParse.simple(spoken);
            if (p != null) {
                amt.setText(Base.money(p.amount).replace(",", ""));
                note.setText(p.merchant != null && !p.merchant.isEmpty() ? p.merchant : p.note);
                cat[0] = p.category == null ? Cat.guess(note.getText().toString()) : p.category; catPicked[0] = true; paintCats.run();
            } else note.setText(spoken);
        }

        // buttons
        LinearLayout btns = new LinearLayout(c);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); bp.topMargin = dp(c, 16);
        Button more = button(c, "✎ " + Str.t("more_edit"), CARD, TEXT);
        Button save = button(c, "✓ " + Str.t("save"), ACCENT, 0xFF101010);
        btns.addView(more, new LinearLayout.LayoutParams(0, dp(c, 50), 1));
        View gap = new View(c); btns.addView(gap, new LinearLayout.LayoutParams(dp(c, 10), 1));
        btns.addView(save, new LinearLayout.LayoutParams(0, dp(c, 50), 1.4f));
        sheet.addView(btns, bp);

        Runnable doSave = () -> {
            double a = parse(amt.getText().toString());
            if (a <= 0) { amt.setError(Str.t("amount")); amt.requestFocus(); return; }
            Db.Expense e = new Db.Expense();
            e.amount = a; e.category = cat[0]; e.walletId = wallet[0]; e.ts = System.currentTimeMillis();
            e.note = note.getText().toString().trim(); e.source = "gesture".equals(source) ? "SHAKE" : "VOICE";
            dismiss(c);
            new Thread(() -> {
                try {
                    Db.upsertExpense(c, e);
                    try { SheetsSync.push(c, e, false); } catch (Throwable ignored) {}
                    new Handler(Looper.getMainLooper()).post(() -> Toast.makeText(c, Str.f("logged", Base.money(e.amount), e.label()), Toast.LENGTH_SHORT).show());
                } catch (Throwable t) { Ext.log(c, t); }
            }).start();
        };
        save.setOnClickListener(v -> doSave.run());
        amt.setOnEditorActionListener((v, id, ev) -> { if (id == EditorInfo.IME_ACTION_DONE) { doSave.run(); return true; } return false; });
        amt.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        note.setImeOptions(EditorInfo.IME_ACTION_DONE);
        note.setOnEditorActionListener((v, id, ev) -> { if (id == EditorInfo.IME_ACTION_DONE) { doSave.run(); return true; } return false; });
        more.setOnClickListener(v -> {
            // full editor (date, trip, split, receipt), prefilled with what was typed
            Intent i = new Intent(c, HistoryActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    .putExtra("new_amount", parse(amt.getText().toString()))
                    .putExtra("new_note", note.getText().toString().trim())
                    .putExtra("new_category", cat[0]).putExtra("new_wallet", wallet[0]);
            dismiss(c);
            try { c.startActivity(i); } catch (Throwable t) { Ext.log(c, t); }
        });

        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        root.addView(sheet, sp);

        int type = Build.VERSION.SDK_INT >= 26 ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY : WindowManager.LayoutParams.TYPE_PHONE;
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, type,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT);
        lp.softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE;
        lp.gravity = Gravity.BOTTOM;
        lp.setTitle("Rattle quick add");
        wm.addView(root, lp);
        shown = root;
        // keep the panel above the keyboard and the navigation bar
        root.setOnApplyWindowInsetsListener((v, ins) -> {
            int bottom = ins.getSystemWindowInsetBottom();
            sheet.setPadding(dp(c, 20), dp(c, 14), dp(c, 20), dp(c, 20) + bottom);
            return ins.consumeSystemWindowInsets();
        });
        amt.requestFocus();
        amt.postDelayed(() -> {
            InputMethodManager im = (InputMethodManager) c.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (im != null) im.showSoftInput(amt, InputMethodManager.SHOW_IMPLICIT);
        }, 150);
        // close by itself if ignored
        root.postDelayed(() -> { if (shown == root && amt.getText().length() == 0 && note.getText().length() == 0) dismiss(c); }, 45_000);
    }

    private static TextView chip(Context c, String s) {
        TextView t = new TextView(c);
        t.setText(s); t.setTextSize(14); t.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT); p.rightMargin = dp(c, 8);
        t.setLayoutParams(p);
        return t;
    }

    private static Button button(Context c, String s, int bg, int fg) {
        Button b = new Button(c);
        b.setText(s); b.setAllCaps(false); b.setTextSize(16); b.setTextColor(fg);
        b.setBackground(round(bg, dp(c, 14), 0));
        return b;
    }

    static double parse(String s) {
        try { return Double.parseDouble(s.replace(",", "").replace("₹", "").trim()); } catch (Exception e) { return 0; }
    }
}
