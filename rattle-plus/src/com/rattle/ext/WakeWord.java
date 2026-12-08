package com.rattle.ext;

import android.content.Context;

/** Offline wake word engine (filled in by the openWakeWord/LiteRT implementation). */
public abstract class WakeWord {
    public interface Callback { void onWake(String spoken); }
    public abstract void resume();
    public abstract void pause();
    public abstract void stop();

    public static WakeWord create(Context c, Callback cb) {
        try {
            Class<?> k = Class.forName("com.rattle.ext.OwwWakeWord");
            return (WakeWord) k.getConstructor(Context.class, Callback.class).newInstance(c, cb);
        } catch (Throwable t) { Ext.log(c, t); return null; }
    }
}
