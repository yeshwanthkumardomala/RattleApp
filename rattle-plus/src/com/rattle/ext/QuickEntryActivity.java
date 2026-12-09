package com.rattle.ext;

import android.app.Activity;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Rattle's "Quick Entry" popup (opened by a shake, the wake word, the tile, shortcuts and the old
 * QuickAddActivity). Same look as the app's own sheet, plus: see-through background, category guessed
 * from the note, "More / Edit" to the full editor, today's total, and sums like 50+20.
 */
public class QuickEntryActivity extends Activity {
    static final int CARD = 0xFFF8F5EE, GOLD = 0xFFB8860B, GOLD_LINE = 0xFFC9A227, INK = 0xFF101828, SUB = 0xFF6B6558,
            FIELD = 0xFFF1ECE2, FIELD_LINE = 0xFFDDD5C5, CHIP = 0xFFECE5D6, NAVY = 0xFF0E1525;
    static final int REQ_VOICE = 51;

    EditText amt, note;
    String source;
    String cat = "OTHER";
    boolean catPicked;
    long wallet;
    List<Db.Wallet> wallets = new ArrayList<>();
    LinearLayout catBox;
    TextView walletChip, today;
    EditText customField;

    /** Called at the top of the old QuickAddActivity.onCreate (smali hook): open this screen instead. */
    public static boolean redirect(Activity a) {
        try {
            if (!Ext.prefs(a).getBoolean("new_quick_entry", true)) return false;
            Intent i = new Intent(a, QuickEntryActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            if (a.getIntent() != null && a.getIntent().getExtras() != null) i.putExtras(a.getIntent().getExtras());
            a.startActivity(i);
            a.finish();
            a.overridePendingTransition(0, 0);
            return true;
        } catch (Throwable t) { Ext.log(a, t); return false; }
    }

    int dp(float v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    static GradientDrawable round(int color, float r, int stroke, int strokeColor) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(r);
        if (stroke > 0) d.setStroke(stroke, strokeColor);
        return d;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Str.lang = Ext.prefs(this).getString("lang", "en");
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        Window w = getWindow();
        w.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        w.setDimAmount(0.45f);
        w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true); setTurnScreenOn(true);
            KeyguardManager km = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
            if (km != null) km.requestDismissKeyguard(this, null);
        } else {
            w.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);
        }
        source = getIntent().getStringExtra("trigger_source");
        if (source == null) source = "manual";
        build();
        String spoken = getIntent().getStringExtra("spoken_command");
        if (spoken != null && !spoken.trim().isEmpty()) prefill(spoken);
    }

    void build() {
        FrameLayout root = new FrameLayout(this);
        root.setOnTouchListener((v, e) -> { if (e.getAction() == MotionEvent.ACTION_UP) finish(); return true; });

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setClickable(true);
        card.setBackground(round(CARD, dp(28), dp(2), GOLD_LINE));
        card.setPadding(dp(20), dp(16), dp(20), dp(18));

        // header: icon · QUICK ENTRY · mic · camera · close
        LinearLayout head = new LinearLayout(this); head.setGravity(Gravity.CENTER_VERTICAL);
        TextView icon = new TextView(this); icon.setText("📳"); icon.setTextSize(17); icon.setGravity(Gravity.CENTER);
        icon.setBackground(round(GOLD, dp(20), 0, 0));
        head.addView(icon, new LinearLayout.LayoutParams(dp(40), dp(40)));
        TextView title = new TextView(this); title.setText("QUICK ENTRY"); title.setTextColor(INK); title.setTextSize(19);
        title.setTypeface(Typeface.DEFAULT_BOLD); title.setLetterSpacing(0.06f); title.setPadding(dp(12), 0, 0, 0);
        head.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        head.addView(roundBtn("🎙", v -> voice()), sq(44));
        View g1 = new View(this); head.addView(g1, new LinearLayout.LayoutParams(dp(6), 1));
        head.addView(roundBtn("📷", v -> scan()), sq(44));
        TextView close = new TextView(this); close.setText("✕"); close.setTextSize(22); close.setTextColor(INK); close.setGravity(Gravity.CENTER);
        close.setOnClickListener(v -> finish());
        head.addView(close, sq(44));
        card.addView(head);

        today = new TextView(this); today.setTextColor(SUB); today.setTextSize(13); today.setPadding(dp(2), dp(8), 0, 0);
        card.addView(today);
        refreshToday();

        // amount (sums allowed: 50+20)
        LinearLayout amtBox = new LinearLayout(this); amtBox.setGravity(Gravity.CENTER_VERTICAL);
        amtBox.setBackground(round(FIELD, dp(18), dp(1), FIELD_LINE));
        amtBox.setPadding(dp(16), dp(6), dp(12), dp(6));
        TextView rs = new TextView(this); rs.setText("₹"); rs.setTextColor(GOLD); rs.setTextSize(30); rs.setTypeface(Typeface.DEFAULT_BOLD);
        amtBox.addView(rs);
        amt = new EditText(this);
        amt.setHint("0.00 (or 50+20)"); amt.setHintTextColor(0xFFADA697); amt.setTextColor(INK); amt.setTextSize(26);
        amt.setInputType(InputType.TYPE_CLASS_PHONE); // digits + . + - and + on every keyboard
        amt.setBackground(null); amt.setSingleLine(true); amt.setPadding(dp(14), dp(10), 0, dp(10));
        amtBox.addView(amt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); ap.topMargin = dp(10);
        card.addView(amtBox, ap);

        // categories (wrap into rows)
        catBox = new LinearLayout(this); catBox.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); cp.topMargin = dp(12);
        card.addView(catBox, cp);
        customField = field("Custom category name");
        customField.setVisibility(View.GONE);
        customField.addTextChangedListener(watch(s -> { if (customField.getVisibility() == View.VISIBLE) { cat = s.trim().isEmpty() ? "OTHER" : s.trim(); catPicked = true; } }));
        LinearLayout.LayoutParams cfp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); cfp.topMargin = dp(6);
        card.addView(customField, cfp);

        // wallet + note
        LinearLayout row = new LinearLayout(this); row.setGravity(Gravity.CENTER_VERTICAL);
        wallets = Db.wallets(this);
        wallet = Ext.prefs(this).getLong("qe_wallet", -1);
        boolean found = false; for (Db.Wallet x : wallets) if (x.id == wallet) found = true;
        if (!found) wallet = wallets.isEmpty() ? Db.defaultWalletId(this) : pickDefault();
        walletChip = new TextView(this); walletChip.setTextColor(INK); walletChip.setTextSize(15); walletChip.setTypeface(Typeface.DEFAULT_BOLD);
        walletChip.setBackground(round(CHIP, dp(14), dp(1), FIELD_LINE)); walletChip.setPadding(dp(14), dp(14), dp(14), dp(14));
        walletChip.setSingleLine(true);
        walletChip.setOnClickListener(v -> nextWallet());
        paintWallet();
        row.addView(walletChip, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.8f));
        View g2 = new View(this); row.addView(g2, new LinearLayout.LayoutParams(dp(10), 1));
        note = field("Note (optional)");
        note.addTextChangedListener(watch(s -> { if (!catPicked) { String g = Cat.guess(s); if (!g.equals(cat)) { cat = g; paintCats(); } } }));
        row.addView(note, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.2f));
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); rp.topMargin = dp(12);
        card.addView(row, rp);

        // buttons
        LinearLayout btns = new LinearLayout(this);
        TextView more = new TextView(this); more.setText("✎ " + Str.t("more_edit")); more.setTextColor(INK); more.setTextSize(15);
        more.setGravity(Gravity.CENTER); more.setTypeface(Typeface.DEFAULT_BOLD);
        more.setBackground(round(CARD, dp(26), dp(2), GOLD_LINE));
        more.setOnClickListener(v -> more());
        btns.addView(more, new LinearLayout.LayoutParams(0, dp(54), 0.9f));
        View g3 = new View(this); btns.addView(g3, new LinearLayout.LayoutParams(dp(10), 1));
        TextView save = new TextView(this); save.setText("RECORD EXPENSE"); save.setTextColor(0xFFD4AF37); save.setTextSize(16);
        save.setGravity(Gravity.CENTER); save.setTypeface(Typeface.DEFAULT_BOLD); save.setLetterSpacing(0.08f);
        save.setBackground(round(NAVY, dp(26), 0, 0));
        save.setOnClickListener(v -> save());
        btns.addView(save, new LinearLayout.LayoutParams(0, dp(54), 1.4f));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT); bp.topMargin = dp(16);
        card.addView(btns, bp);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        lp.setMargins(dp(10), 0, dp(10), dp(10));
        root.addView(card, lp);
        root.setFitsSystemWindows(true);
        setContentView(root);
        paintCats();

        amt.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        note.setImeOptions(EditorInfo.IME_ACTION_DONE);
        note.setOnEditorActionListener((v, id, ev) -> { if (id == EditorInfo.IME_ACTION_DONE) { save(); return true; } return false; });
        amt.requestFocus();
        amt.postDelayed(() -> {
            InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (im != null) im.showSoftInput(amt, InputMethodManager.SHOW_IMPLICIT);
        }, 200);
    }

    long pickDefault() { for (Db.Wallet x : wallets) if (x.isDefault) return x.id; return wallets.get(0).id; }

    void nextWallet() {
        if (wallets.size() < 2) return;
        int i = 0; for (int k = 0; k < wallets.size(); k++) if (wallets.get(k).id == wallet) i = k;
        wallet = wallets.get((i + 1) % wallets.size()).id;
        paintWallet();
    }

    void paintWallet() {
        String name = "Cash";
        for (Db.Wallet x : wallets) if (x.id == wallet) name = x.name;
        walletChip.setText("👛 " + name + (wallets.size() > 1 ? "  ▾" : ""));
    }

    /** Built-in categories + custom ones already used in the ledger + "+ Custom". */
    List<String> categories() {
        List<String> l = new ArrayList<>();
        for (String k : Cat.KEYS) l.add(k);
        try {
            SQLiteDatabase d = Db.main(this);
            if (d != null) {
                Cursor q = d.rawQuery("SELECT category, MAX(timestamp) t FROM expenses GROUP BY category ORDER BY t DESC LIMIT 20", null);
                while (q.moveToNext()) {
                    String c = q.getString(0);
                    if (c == null || c.trim().isEmpty()) continue;
                    boolean builtIn = false; for (String k : Cat.KEYS) if (k.equalsIgnoreCase(c)) builtIn = true;
                    if (!builtIn && l.size() < Cat.KEYS.length + 4) l.add(c);
                }
                q.close();
            }
        } catch (Throwable ignored) {}
        return l;
    }

    List<String> cats;

    void paintCats() {
        if (cats == null) cats = categories();
        catBox.removeAllViews();
        int width = getResources().getDisplayMetrics().widthPixels - dp(20) - dp(40);
        LinearLayout line = null; int used = 0;
        List<View> chips = new ArrayList<>();
        for (String k : cats) chips.add(catChip(k));
        TextView custom = chipView("+ Custom", customField.getVisibility() == View.VISIBLE, GOLD_LINE, true);
        custom.setOnClickListener(v -> {
            boolean show = customField.getVisibility() != View.VISIBLE;
            customField.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) { customField.requestFocus(); } else { cat = Cat.guess(note.getText().toString()); catPicked = false; }
            paintCats();
        });
        chips.add(custom);
        for (View v : chips) {
            v.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
            int w = v.getMeasuredWidth() + dp(8);
            if (line == null || used + w > width) {
                line = new LinearLayout(this);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
                p.bottomMargin = dp(8);
                catBox.addView(line, p);
                used = 0;
            }
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            p.rightMargin = dp(8);
            line.addView(v, p); used += w;
        }
    }

    View catChip(String k) {
        boolean builtIn = false; for (String x : Cat.KEYS) if (x.equals(k)) builtIn = true;
        boolean on = customField.getVisibility() != View.VISIBLE && k.equalsIgnoreCase(cat);
        TextView t = chipView(builtIn ? Cat.label(k) : k, on, builtIn ? Cat.color(k) : GOLD, false);
        t.setOnClickListener(v -> { cat = k; catPicked = true; customField.setVisibility(View.GONE); paintCats(); });
        return t;
    }

    TextView chipView(String text, boolean on, int color, boolean outline) {
        TextView t = new TextView(this);
        t.setText(text); t.setTextSize(15); t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(dp(16), dp(9), dp(16), dp(9));
        if (outline) { t.setTextColor(GOLD); t.setBackground(round(on ? CHIP : CARD, dp(22), dp(2), GOLD_LINE)); }
        else if (on) { t.setTextColor(Color.WHITE); t.setBackground(round(color, dp(22), 0, 0)); }
        else { t.setTextColor(INK); t.setBackground(round(CHIP, dp(22), dp(1), FIELD_LINE)); }
        return t;
    }

    TextView roundBtn(String s, View.OnClickListener l) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(18); t.setGravity(Gravity.CENTER);
        t.setBackground(round(CHIP, dp(22), 0, 0)); t.setOnClickListener(l);
        return t;
    }

    LinearLayout.LayoutParams sq(int s) { return new LinearLayout.LayoutParams(dp(s), dp(s)); }

    EditText field(String hint) {
        EditText e = new EditText(this);
        e.setHint(hint); e.setHintTextColor(0xFFADA697); e.setTextColor(INK); e.setTextSize(15);
        e.setSingleLine(true); e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        e.setBackground(round(CHIP, dp(14), dp(1), FIELD_LINE)); e.setPadding(dp(14), dp(13), dp(14), dp(13));
        return e;
    }

    interface S { void on(String s); }

    static TextWatcher watch(S s) {
        return new TextWatcher() {
            public void beforeTextChanged(CharSequence a, int b, int c, int d) {}
            public void onTextChanged(CharSequence a, int b, int c, int d) {}
            public void afterTextChanged(Editable e) { s.on(e.toString()); }
        };
    }

    void refreshToday() {
        new Thread(() -> {
            try {
                Calendar k = Calendar.getInstance();
                k.set(Calendar.HOUR_OF_DAY, 0); k.set(Calendar.MINUTE, 0); k.set(Calendar.SECOND, 0); k.set(Calendar.MILLISECOND, 0);
                long from = k.getTimeInMillis();
                List<Db.Expense> l = Report.spending(Db.expenses(this, from, from + 86_400_000L));
                double sum = 0; for (Db.Expense e : l) sum += e.amount;
                String s = Str.t("today") + ": " + Base.rupees(sum) + " spent" + (l.isEmpty() ? "" : " · " + l.size() + (l.size() == 1 ? " entry" : " entries"));
                runOnUiThread(() -> today.setText(s));
            } catch (Throwable t) { Ext.log(this, t); }
        }).start();
    }

    /** "50+20", "120-15", "2*35" -> number; plain numbers too. Returns 0 if it can't be read. */
    public static double eval(String s) {
        if (s == null) return 0;
        s = s.replace(",", "").replace("₹", "").replace(" ", "").replace("×", "*").replace("x", "*").replace("X", "*");
        if (s.isEmpty()) return 0;
        try {
            double total = 0; double term = 0; char op = '+'; char tOp = '*'; double factor = 1; int i = 0;
            // terms separated by + / -, factors by * and /
            List<String> tok = new ArrayList<>();
            StringBuilder num = new StringBuilder();
            for (char ch : s.toCharArray()) {
                if ("+-*/".indexOf(ch) >= 0) { if (num.length() == 0 && ch == '-' && tok.isEmpty()) { num.append(ch); continue; } tok.add(num.toString()); tok.add(String.valueOf(ch)); num.setLength(0); }
                else num.append(ch);
            }
            tok.add(num.toString());
            term = Double.parseDouble(tok.get(0)); op = '+';
            for (i = 1; i + 1 < tok.size(); i += 2) {
                char o = tok.get(i).charAt(0); double v = Double.parseDouble(tok.get(i + 1));
                if (o == '*') term *= v;
                else if (o == '/') term = v == 0 ? 0 : term / v;
                else { total = op == '+' ? total + term : total - term; op = o; term = v; }
            }
            total = op == '+' ? total + term : total - term;
            return Double.isNaN(total) || Double.isInfinite(total) ? 0 : Math.round(total * 100) / 100.0;
        } catch (Exception e) { return 0; }
    }

    void prefill(String spoken) {
        Db.Expense p = QuickParse.simple(spoken);
        if (p != null) {
            amt.setText(Base.money(p.amount).replace(",", ""));
            String n = p.merchant != null && !p.merchant.isEmpty() ? p.merchant : p.note;
            note.setText(n == null ? "" : n);
            if (p.category != null) { cat = p.category; catPicked = true; }
        } else note.setText(spoken);
        paintCats();
        amt.setSelection(amt.getText().length());
    }

    String srcTag() {
        if ("gesture".equals(source)) return "SHAKE";
        if (source.startsWith("voice")) return "VOICE";
        return "MANUAL";
    }

    void save() {
        double a = eval(amt.getText().toString());
        if (a <= 0) { amt.setError("Enter an amount"); amt.requestFocus(); return; }
        Db.Expense e = new Db.Expense();
        e.amount = a; e.category = cat; e.walletId = wallet; e.ts = System.currentTimeMillis();
        e.note = note.getText().toString().trim(); e.source = srcTag();
        Ext.prefs(this).edit().putLong("qe_wallet", wallet).apply();
        Context c = getApplicationContext();
        finish();
        new Thread(() -> {
            try {
                Db.upsertExpense(c, e);
                try { SheetsSync.push(c, e, false); } catch (Throwable ignored) {}
                new android.os.Handler(android.os.Looper.getMainLooper()).post(() ->
                        Toast.makeText(c, Str.f("logged", Base.money(e.amount), e.label()), Toast.LENGTH_SHORT).show());
            } catch (Throwable t) { Ext.log(c, t); }
        }).start();
    }

    void more() {
        Intent i = new Intent(this, HistoryActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra("new_amount", eval(amt.getText().toString()))
                .putExtra("new_note", note.getText().toString().trim())
                .putExtra("new_category", cat).putExtra("new_wallet", wallet);
        startActivity(i);
        finish();
    }

    void voice() {
        try {
            startActivityForResult(new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                    .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                    .putExtra(RecognizerIntent.EXTRA_PROMPT, "Say: 120 lunch"), REQ_VOICE);
        } catch (Throwable t) { Toast.makeText(this, "Voice input isn't available on this phone", Toast.LENGTH_SHORT).show(); }
    }

    void scan() {
        try { startActivity(new Intent(this, CaptureActivity.class).setAction("com.rattle.ext.SCAN")); finish(); }
        catch (Throwable t) { Ext.log(this, t); }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req == REQ_VOICE && res == RESULT_OK && data != null) {
            ArrayList<String> r = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (r != null && !r.isEmpty()) { source = "voice_shortcut"; prefill(r.get(0)); }
        }
    }

    @Override public void finish() {
        try {
            InputMethodManager im = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (im != null && amt != null) im.hideSoftInputFromWindow(amt.getWindowToken(), 0);
        } catch (Throwable ignored) {}
        super.finish();
        overridePendingTransition(0, android.R.anim.fade_out);
    }
}
