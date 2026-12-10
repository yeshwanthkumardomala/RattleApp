package com.dyk.rattle.capture;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import java.io.FileInputStream;
import java.nio.ByteBuffer;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import org.tensorflow.lite.Interpreter;

/**
 * Offline wake word (openWakeWord pipeline on LiteRT). Everything runs on the phone; no audio leaves it.
 * 16 kHz mono PCM -> 80 ms chunks -> melspectrogram (32 bins) -> 96-d speech embedding every chunk
 * -> wake model over the last 16 embeddings -> score in [0,1].
 * Models: assets/wakeword/{melspectrogram,embedding_model,wakeword}.tflite. A custom model at
 * files/wakeword/wakeword.tflite (e.g. a trained "Hey Rattle") takes priority over the bundled one.
 */
public final class WakeEngine {
    /** Called on the main thread when the phrase is heard. */
    public interface Callback { void onWake(); }

    static final int RATE = 16000, CHUNK = 1280, MEL_CTX = 160 * 3, MEL_WIN = 76, EMB_WIN = 16, EMB = 96, MEL = 32;
    static final float THRESHOLD = 0.8f; // real phrase scores ~0.99; near-misses ("Hey Travis") reached 0.65
    static final long COOLDOWN_MS = 3000;

    private final Context c;
    private final Callback cb;
    private Interpreter mel, emb, wake;
    private volatile boolean running;
    private Thread thread;

    // ring buffers
    private final short[] audio = new short[CHUNK + MEL_CTX];
    private final float[][] melBuf = new float[MEL_WIN + 40][MEL]; // a little slack
    private int melCount = 0;
    private final float[][] embBuf = new float[EMB_WIN][EMB];
    private int embCount = 0;
    private long lastFire = 0;
    private float[][] melIn; private float[][][][] melOut;
    private final float[][][][] embIn = new float[1][MEL_WIN][MEL][1];
    private final float[][][][] embOut = new float[1][1][1][EMB];

    public WakeEngine(Context c, Callback cb) throws Exception {
        this.c = c.getApplicationContext();
        this.cb = cb;
        Interpreter.Options o = new Interpreter.Options().setNumThreads(1);
        mel = new Interpreter(load("melspectrogram.tflite"), o);
        emb = new Interpreter(load("embedding_model.tflite"), o);
        wake = new Interpreter(load("wakeword.tflite"), o);
        for (float[] r : melBuf) java.util.Arrays.fill(r, 1f); // openWakeWord starts the mel buffer at ones
    }

    private ByteBuffer load(String name) throws Exception {
        java.io.File custom = new java.io.File(new java.io.File(c.getFilesDir(), "wakeword"), name);
        if (custom.exists()) {
            FileChannel ch = new FileInputStream(custom).getChannel();
            return ch.map(FileChannel.MapMode.READ_ONLY, 0, ch.size());
        }
        AssetFileDescriptor fd = c.getAssets().openFd("wakeword/" + name); // stored uncompressed in the APK
        FileChannel ch = new FileInputStream(fd.getFileDescriptor()).getChannel();
        MappedByteBuffer b = ch.map(FileChannel.MapMode.READ_ONLY, fd.getStartOffset(), fd.getDeclaredLength());
        return b;
    }

    public synchronized void resume() {
        if (running) return;
        running = true;
        thread = new Thread(this::loop, "rattle-wake");
        thread.setPriority(Thread.NORM_PRIORITY - 1);
        thread.start();
    }

    public synchronized void pause() {
        running = false;
        if (thread != null) thread.interrupt();
        thread = null;
    }

    public synchronized void stop() {
        pause();
        try { mel.close(); emb.close(); wake.close(); } catch (Throwable ignored) {}
    }

    private void loop() {
        AudioRecord rec = null;
        try {
            int min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT);
            rec = new AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION, RATE, AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT, Math.max(min, CHUNK * 4));
            if (rec.getState() != AudioRecord.STATE_INITIALIZED) { running = false; return; }
            rec.startRecording();
            short[] chunk = new short[CHUNK];
            while (running) {
                int n = 0;
                while (n < CHUNK && running) { int r = rec.read(chunk, n, CHUNK - n); if (r <= 0) break; n += r; }
                if (n < CHUNK) continue;
                float score = gatedFeed(chunk);
                long now = System.currentTimeMillis();
                if (score >= THRESHOLD && now - lastFire > COOLDOWN_MS) {
                    lastFire = now;
                    embCount = 0; // need fresh context before the next detection
                    // free the mic so speech input after the wake word can use it
                    running = false;
                    rec.stop(); rec.release(); rec = null;
                    new android.os.Handler(android.os.Looper.getMainLooper()).post(cb::onWake);
                    new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(this::resume, 10_000);
                    return;
                }
            }
        } catch (Throwable t) {
            running = false;
        } finally {
            if (rec != null) try { rec.stop(); rec.release(); } catch (Throwable ignored) {}
        }
    }

    // Silence gate: in a quiet room the three models are skipped. The last ~1.6 s of audio is kept and replayed
    // through the models when sound starts, so the first word of the phrase is never lost.
    static final int PREROLL = 20, QUIET_RMS = 120, HOLD_CHUNKS = 25; // 25 x 80 ms = 2 s of models after the last sound
    private final short[][] pre = new short[PREROLL][CHUNK];
    private int preN = 0, preHead = 0, loud = 0;

    private float gatedFeed(short[] chunk) {
        double sum = 0; for (short v : chunk) sum += (double) v * v;
        boolean sound = Math.sqrt(sum / chunk.length) > QUIET_RMS;
        if (sound) loud = HOLD_CHUNKS;
        if (loud > 0) {
            float best = 0;
            if (preN > 0) { // coming out of silence: replay what was held back, oldest first
                for (int k = 0; k < preN; k++) best = Math.max(best, feed(pre[(preHead + k) % PREROLL]));
                preN = 0;
            }
            if (!sound) loud--;
            return Math.max(best, feed(chunk));
        }
        System.arraycopy(chunk, 0, pre[(preHead + preN) % PREROLL], 0, CHUNK);
        if (preN < PREROLL) preN++; else preHead = (preHead + 1) % PREROLL;
        return 0;
    }

    /** One 80 ms chunk in, wake score out (0 until there is enough context). Visible for tests. */
    float feed(short[] chunk) {
        // slide raw audio: keep the 480-sample context in front of the new chunk
        System.arraycopy(audio, CHUNK, audio, 0, MEL_CTX);
        System.arraycopy(chunk, 0, audio, MEL_CTX, CHUNK);
        if (melIn == null) { // shapes never change: size the model once instead of every 80 ms
            melIn = new float[1][audio.length];
            mel.resizeInput(0, new int[]{1, audio.length});
            mel.allocateTensors();
            int[] os = mel.getOutputTensor(0).shape(); // [1,1,frames,32]
            melOut = new float[1][1][os[os.length - 2]][MEL];
        }
        float[][] in = melIn;
        for (int i = 0; i < audio.length; i++) in[0][i] = audio[i]; // model expects int16-range floats
        int frames = melOut[0][0].length;
        float[][][][] out = melOut;
        mel.run(in, out);
        for (int f = 0; f < frames; f++) {
            float[] row = melBuf[0];
            System.arraycopy(melBuf, 1, melBuf, 0, melBuf.length - 1);
            melBuf[melBuf.length - 1] = row;
            for (int k = 0; k < MEL; k++) row[k] = out[0][0][f][k] / 10f + 2f;
            melCount++;
        }
        if (melCount < MEL_WIN) return 0;
        float[][][][] ein = embIn;
        int base = melBuf.length - MEL_WIN;
        for (int i = 0; i < MEL_WIN; i++) for (int k = 0; k < MEL; k++) ein[0][i][k][0] = melBuf[base + i][k];
        float[][][][] eout = embOut;
        emb.run(ein, eout);
        float[] row = embBuf[0];
        System.arraycopy(embBuf, 1, embBuf, 0, EMB_WIN - 1);
        embBuf[EMB_WIN - 1] = row;
        System.arraycopy(eout[0][0][0], 0, row, 0, EMB);
        embCount++;
        if (embCount < EMB_WIN) return 0;
        float[][][] win = new float[1][EMB_WIN][];
        for (int i = 0; i < EMB_WIN; i++) win[0][i] = embBuf[i];
        float[][] s = new float[1][1];
        wake.run(win, s);
        return s[0][0];
    }
}
