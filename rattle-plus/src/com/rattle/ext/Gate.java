package com.rattle.ext;

import android.content.Context;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Small entry points called from patched original code (smali hooks). */
public final class Gate {
    /** Only payment / banking apps may be read by the notification listener (the original parsed every app's notifications). */
    static final Set<String> PAYMENT_APPS = new HashSet<>(Arrays.asList(
            "com.google.android.apps.nbu.paisa.user", "com.phonepe.app", "net.one97.paytm", "in.org.npci.upiapp", "com.dreamplug.androidapp",
            "com.mobikwik_new", "in.amazon.mShop.android.shopping", "com.amazon.mShop.android.shopping", "com.freecharge.android", "money.super.payments",
            "com.sbi.lotusintouch", "com.sbi.upi", "com.sbi.SBIFreedomPlus", "com.snapwork.hdfc", "com.hdfcbank.payzapp", "com.csam.icici.bank.imobile",
            "com.icicibank.pockets", "com.axis.mobile", "com.msf.kbank.mobile", "com.kotak811mobilebankingapp.instantsavingsupiscanandpayrecharge",
            "com.bankofbaroda.mconnect", "com.infrasoft.uboi", "com.canarabank.mobility", "com.pnb.pnbone", "com.indusind.indie", "com.yesbank.yesmobile",
            "com.idfcfirstbank.optimus", "com.fss.unbipay", "com.samsung.android.spay"));

    public static boolean allowPackage(String pkg) {
        return pkg != null && PAYMENT_APPS.contains(pkg);
    }

    /** Old Settings toggled the gesture engine: keep Rattle+'s switch in step and run the new service instead. */
    public static void shake(Context c, boolean on) {
        Ext.prefs(c).edit().putBoolean("shake_on", on).apply();
        if (on || Ext.prefs(c).getBoolean("voice_on", false)) GestureService.reconfigure(c); else GestureService.stop(c);
    }
}
