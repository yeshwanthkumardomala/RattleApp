package com.rattle.ext;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/** PBKDF2-HMAC-SHA256 for old Android versions that lack the JCE provider. */
final class Pbkdf2 {
    static byte[] sha256(byte[] pw, byte[] salt, int iter, int len) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(pw, "HmacSHA256"));
        byte[] out = new byte[len];
        int blocks = (len + 31) / 32;
        for (int b = 1; b <= blocks; b++) {
            mac.update(salt);
            mac.update(new byte[]{(byte) (b >>> 24), (byte) (b >>> 16), (byte) (b >>> 8), (byte) b});
            byte[] u = mac.doFinal(), t = u.clone();
            for (int i = 1; i < iter; i++) { u = mac.doFinal(u); for (int j = 0; j < t.length; j++) t[j] ^= u[j]; }
            System.arraycopy(t, 0, out, (b - 1) * 32, Math.min(32, len - (b - 1) * 32));
        }
        return out;
    }
}
