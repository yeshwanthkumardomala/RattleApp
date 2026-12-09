package com.rattle.ext;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.biometrics.BiometricPrompt;
import android.os.Build;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Base for all Rattle+ screens: theme (navy/brass or AMOLED), insets, optional biometric lock, view helpers. */
public abstract class Base extends Activity {
    public static int BG, CARD, TEXT, SUB, ACCENT;
    protected LinearLayout root;
    private boolean unlocked;
    private static long lastUnlock;

    static void palette(Context c) {
        boolean amoled = Ext.prefs(c).getBoolean("amoled", false);
        BG = amoled ? 0xFF000000 : 0xFF0B1320;
        CARD = amoled ? 0xFF111111 : 0xFF16223A;
        TEXT = 0xFFF5EFE0;
        SUB = 0xFFB8B2A3;
        ACCENT = 0xFFC5A059;
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Ext.init(getApplication());
        palette(this);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        ScrollView sv = new ScrollView(this);
        sv.setBackgroundColor(BG);
        sv.setFillViewport(true);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        int p = dp(16);
        root.setPadding(p, p, p, p);
        sv.addView(root);
        // Edge-to-edge safe (Android 15/16 enforce it): pad by system bars.
        sv.setOnApplyWindowInsetsListener((v, ins) -> {
            int top, bottom;
            if (Build.VERSION.SDK_INT >= 30) {
                android.graphics.Insets i = ins.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime());
                top = i.top; bottom = i.bottom;
            } else { top = ins.getSystemWindowInsetTop(); bottom = ins.getSystemWindowInsetBottom(); }
            v.setPadding(0, top, 0, bottom);
            return ins;
        });
        setContentView(sv);
        if (needsLock() && Ext.prefs(this).getBoolean("lock", false) && System.currentTimeMillis() - lastUnlock > 60_000) {
            root.setVisibility(View.INVISIBLE);
            authenticate();
        } else { unlocked = true; build(); }
    }

    protected boolean needsLock() { return true; }
    protected abstract void build();

    /** True if the phone has a PIN/pattern/password (needed for any lock to mean something). */
    public static boolean deviceSecure(android.content.Context c) {
        KeyguardManager km = (KeyguardManager) c.getSystemService(KEYGUARD_SERVICE);
        return km != null && km.isDeviceSecure();
    }

    private void authenticate() {
        Runnable ok = () -> { lastUnlock = System.currentTimeMillis(); unlocked = true; root.setVisibility(View.VISIBLE); build(); };
        if (!deviceSecure(this)) {
            // no screen lock on the phone: a Rattle+ lock can't work, and must never lock the user out of their own data
            toast("Rattle+ lock is off until you set a screen lock (PIN / pattern / fingerprint) on this phone");
            ok.run(); return;
        }
        if (Build.VERSION.SDK_INT >= 30) {
            BiometricPrompt bp = new BiometricPrompt.Builder(this).setTitle("Rattle+")
                    .setAllowedAuthenticators(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_WEAK | android.hardware.biometrics.BiometricManager.Authenticators.DEVICE_CREDENTIAL).build();
            bp.authenticate(new CancellationSignal(), getMainExecutor(), new BiometricPrompt.AuthenticationCallback() {
                @Override public void onAuthenticationSucceeded(BiometricPrompt.AuthenticationResult r) { ok.run(); }
                @Override public void onAuthenticationError(int c, CharSequence s) {
                    // 1 HW_UNAVAILABLE, 11 NO_BIOMETRICS, 12 HW_NOT_PRESENT, 14 NO_DEVICE_CREDENTIAL: nothing to unlock with -> let the owner in
                    if (c == 1 || c == 11 || c == 12 || c == 14) ok.run(); else finish(); // user cancelled / too many tries
                }
            });
        } else {
            KeyguardManager km = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
            Intent i = km.createConfirmDeviceCredentialIntent("Rattle+", null);
            if (i == null) ok.run(); else startActivityForResult(i, 9911);
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        if (req == 9911) {
            if (res == RESULT_OK) { lastUnlock = System.currentTimeMillis(); unlocked = true; root.setVisibility(View.VISIBLE); build(); } else finish();
            return;
        }
        onResult(req, res, data);
    }

    protected void onResult(int req, int res, Intent data) {}

    @Override public void finish() {
        super.finish();
        if (isTaskRoot()) Ext.relaunchMainIfDirty(this);
    }

    // ---------- helpers ----------
    public int dp(float v) { return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()); }

    protected void rebuild() { root.removeAllViews(); build(); }

    protected TextView title(String s) {
        TextView t = text(s, 22, ACCENT, true);
        t.setPadding(0, 0, 0, dp(12));
        root.addView(t);
        return t;
    }

    protected TextView text(String s, float sp, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT_BOLD);
        return t;
    }

    protected TextView label(ViewGroup parent, String s) {
        TextView t = text(s, 14, SUB, false);
        t.setPadding(0, dp(6), 0, dp(2));
        parent.addView(t);
        return t;
    }

    protected LinearLayout card(ViewGroup parent) {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD); g.setCornerRadius(dp(14));
        l.setBackground(g);
        l.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(5), 0, dp(5));
        parent.addView(l, lp);
        return l;
    }

    protected Button button(ViewGroup parent, String s, View.OnClickListener on) {
        Button b = new Button(this);
        b.setText(s); b.setAllCaps(false); b.setTextColor(0xFF0B1320); b.setTextSize(15);
        GradientDrawable g = new GradientDrawable();
        g.setColor(ACCENT); g.setCornerRadius(dp(12));
        b.setBackground(g);
        b.setMinHeight(dp(48));
        b.setOnClickListener(on);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, dp(4), 0, dp(4));
        parent.addView(b, lp);
        return b;
    }

    protected Button smallButton(ViewGroup row, String s, View.OnClickListener on) {
        Button b = new Button(this);
        b.setText(s); b.setAllCaps(false); b.setTextColor(ACCENT); b.setTextSize(13);
        GradientDrawable g = new GradientDrawable();
        g.setColor(0x00000000); g.setStroke(dp(1), ACCENT); g.setCornerRadius(dp(10));
        b.setBackground(g);
        b.setOnClickListener(on);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.setMargins(dp(3), dp(3), dp(3), dp(3));
        row.addView(b, lp);
        return b;
    }

    protected LinearLayout row(ViewGroup parent) {
        LinearLayout r = new LinearLayout(this);
        r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(r, new LinearLayout.LayoutParams(-1, -2));
        return r;
    }

    protected EditText input(ViewGroup parent, String hint, String value, boolean number) {
        EditText e = new EditText(this);
        e.setHint(hint); e.setText(value == null ? "" : value);
        e.setTextColor(TEXT); e.setHintTextColor(SUB);
        if (number) e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        parent.addView(e, new LinearLayout.LayoutParams(-1, -2));
        return e;
    }

    protected void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }

    protected AlertDialog.Builder dialog(String title) {
        return new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert).setTitle(title);
    }

    protected void bg(Runnable work, Runnable done) {
        new Thread(() -> {
            try { work.run(); } catch (Throwable t) { Ext.log(this, t); runOnUiThread(() -> toast("Error: " + t.getMessage())); return; }
            if (done != null) runOnUiThread(done);
        }).start();
    }

    /** "₹1,234" / "-₹1,234" */
    public static String rupees(double v) { return (v < 0 ? "-₹" : "₹") + money(Math.abs(v)); }

    public static String money(double v) {
        if (Math.abs(v - Math.rint(v)) < 0.005) return String.format(java.util.Locale.US, "%,.0f", v);
        return String.format(java.util.Locale.US, "%,.2f", v);
    }
}
