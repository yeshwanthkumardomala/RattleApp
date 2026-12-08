package com.rattle.ext;

import android.app.AlertDialog;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.widget.LinearLayout;

/** Phone-specific setup so gestures/reminders survive battery savers (Samsung, Xiaomi, Oppo, Vivo, Realme, OnePlus, Moto, Pixel). */
public class SetupActivity extends Base {
    @Override protected boolean needsLock() { return false; }

    @Override protected void build() {
        title(Str.t("battery"));
        String brand = Build.MANUFACTURER.toLowerCase();
        root.addView(text("Detected: " + Build.MANUFACTURER + " " + Build.MODEL + " · Android " + Build.VERSION.RELEASE, 13, SUB, false));
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        boolean unrestricted = Build.VERSION.SDK_INT < 23 || pm.isIgnoringBatteryOptimizations(getPackageName());
        LinearLayout c = card(root);
        c.addView(text("1. Battery: " + (unrestricted ? "✓ Unrestricted" : "⚠ Optimized (shake/reminders may stop)"), 15, unrestricted ? 0xFF8BD17C : 0xFFE9C46A, true));
        c.addView(text(tip(brand), 13, SUB, false));
        button(c, "Open battery settings", v -> open(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS), appDetails()));
        Intent auto = autostart(brand);
        if (auto != null) button(c, "Open auto-start / background settings", v -> open(auto, appDetails()));

        LinearLayout n = card(root);
        n.addView(text("2. UPI payment capture (notification access)", 15, TEXT, true));
        button(n, "Turn on (read disclosure first)", v -> disclosure());

        LinearLayout o = card(root);
        o.addView(text("3. Floating bubble (optional)", 15, TEXT, true));
        o.addView(text("Needs \"Display over other apps\" only to draw the small Rattle bubble. Everything else works without it.", 13, SUB, false));
        button(o, "Allow display over apps", v -> open(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())), appDetails()));

        LinearLayout s = card(root);
        s.addView(text("4. Shortcuts that work on every phone", 15, TEXT, true));
        s.addView(text("• Long-press the Rattle icon: Quick add, Scan receipt, Voice add, Monthly report\n• Share any payment text or screenshot to Rattle\n• Quick Settings tile & notification reply (\"120 lunch\")\n• Link rattle://add — use in NFC tags, Samsung Modes & Routines, Moto/Google routines, Tasker\n• Hold power button: set Rattle as Digital assistant app (optional, replaces Assistant/Gemini)", 13, SUB, false));
        LinearLayout r = row(s);
        smallButton(r, "Add widget", v -> pinWidget());
        smallButton(r, "Assistant app", v -> open(new Intent(Settings.ACTION_VOICE_INPUT_SETTINGS), new Intent(Settings.ACTION_SETTINGS)));
        smallButton(r, "NFC tag help", v -> dialog("NFC sticker").setMessage("Install any free \"NFC Tools\" app → Write → Add record → URL/URI → rattle://add → write to a sticker. Tapping the sticker opens Rattle quick add.").setPositiveButton("OK", null).show());
    }

    static String tip(String b) {
        if (b.contains("samsung")) return "Samsung (One UI): Settings → Apps → Rattle → Battery → Unrestricted. Also Battery → Background usage limits → remove Rattle from Sleeping / Deep sleeping apps.";
        if (b.contains("xiaomi") || b.contains("redmi") || b.contains("poco")) return "Xiaomi/Redmi/POCO: App info → Battery saver → No restrictions, and enable Autostart. Lock Rattle in Recents (long-press → lock).";
        if (b.contains("oppo") || b.contains("realme") || b.contains("oneplus")) return "Oppo/Realme/OnePlus: App info → Battery usage → Allow background activity + Allow auto launch.";
        if (b.contains("vivo") || b.contains("iqoo")) return "Vivo/iQOO: Settings → Battery → Background power consumption → Rattle → Allow; i Manager → Autostart → Rattle on.";
        if (b.contains("motorola") || b.contains("lenovo")) return "Motorola: App info → Battery → Unrestricted. Moto Actions' \"chop twice\" / \"twist\" use similar motions — Rattle's default double wrist-flick avoids them.";
        if (b.contains("huawei") || b.contains("honor")) return "Huawei/Honor: Battery → App launch → Rattle → Manage manually (all three on).";
        return "Set Rattle's battery usage to Unrestricted / Don't optimize.";
    }

    static Intent autostart(String b) {
        String[][] c = {
                {"xiaomi", "com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
                {"redmi", "com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
                {"poco", "com.miui.securitycenter", "com.miui.permcenter.autostart.AutoStartManagementActivity"},
                {"oppo", "com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
                {"realme", "com.coloros.safecenter", "com.coloros.safecenter.permission.startup.StartupAppListActivity"},
                {"vivo", "com.vivo.permissionmanager", "com.vivo.permissionmanager.activity.BgStartUpManagerActivity"},
                {"huawei", "com.huawei.systemmanager", "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity"},
                {"samsung", "com.samsung.android.lool", "com.samsung.android.sm.battery.ui.BatteryActivity"},
        };
        for (String[] x : c) if (b.contains(x[0])) return new Intent().setComponent(new ComponentName(x[1], x[2]));
        return null;
    }

    Intent appDetails() { return new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName())); }

    void open(Intent i, Intent fallback) {
        try { startActivity(i); } catch (Exception e) { try { startActivity(fallback); } catch (Exception ignored) { toast("Not available on this phone"); } }
    }

    /** Prominent disclosure (Play policy) before sending the user to notification-access settings. */
    void disclosure() {
        new AlertDialog.Builder(this, android.R.style.Theme_DeviceDefault_Dialog_Alert)
                .setTitle("Allow Rattle to read payment notifications?")
                .setMessage("Rattle reads notifications ONLY from payment and banking apps (GPay, PhonePe, Paytm, BHIM, bank apps) to detect amounts you paid and suggest them as expenses.\n\n• Processed on this phone only\n• Never uploaded or shared\n• Other apps' notifications are ignored\n• You can turn it off any time in Settings")
                .setPositiveButton("Agree & open settings", (d, w) -> open(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"), appDetails()))
                .setNegativeButton("No thanks", null).show();
    }

    void pinWidget() {
        if (Build.VERSION.SDK_INT >= 26) {
            AppWidgetManager m = getSystemService(AppWidgetManager.class);
            if (m.isRequestPinAppWidgetSupported()) { m.requestPinAppWidget(new ComponentName(this, Widget.class), null, null); return; }
        }
        toast("Long-press your home screen → Widgets → Rattle");
    }
}
