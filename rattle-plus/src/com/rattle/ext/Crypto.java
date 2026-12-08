package com.rattle.ext;

import java.nio.ByteBuffer;
import java.security.SecureRandom;
import javax.crypto.Cipher;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.PBEKeySpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Password encryption shared by backups, Drive sync and the PC web app (WebCrypto-compatible).
 * Format: "RTL1" | salt(16) | iv(12) | AES-256-GCM ciphertext+tag. Key = PBKDF2-HMAC-SHA256(password, salt, 210000).
 */
public final class Crypto {
    static final byte[] MAGIC = {'R', 'T', 'L', '1'};
    public static final int ITER = 210_000;

    public static byte[] key(char[] password, byte[] salt) throws Exception {
        SecretKeyFactory f;
        try { f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256"); }
        catch (Exception e) { return Pbkdf2.sha256(new String(password).getBytes("UTF-8"), salt, ITER, 32); } // Android < 8 fallback
        return f.generateSecret(new PBEKeySpec(password, salt, ITER, 256)).getEncoded();
    }

    public static byte[] encrypt(byte[] plain, char[] password) throws Exception {
        SecureRandom r = new SecureRandom();
        byte[] salt = new byte[16], iv = new byte[12];
        r.nextBytes(salt); r.nextBytes(iv);
        return encryptWithKey(plain, key(password, salt), salt, iv);
    }

    static byte[] encryptWithKey(byte[] plain, byte[] k, byte[] salt, byte[] iv) throws Exception {
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(k, "AES"), new GCMParameterSpec(128, iv));
        byte[] ct = c.doFinal(plain);
        return ByteBuffer.allocate(4 + 16 + 12 + ct.length).put(MAGIC).put(salt).put(iv).put(ct).array();
    }

    public static byte[] decrypt(byte[] blob, char[] password) throws Exception {
        if (blob.length < 32 || blob[0] != 'R' || blob[1] != 'T' || blob[2] != 'L' || blob[3] != '1') throw new IllegalArgumentException("Not a Rattle encrypted file");
        byte[] salt = java.util.Arrays.copyOfRange(blob, 4, 20), iv = java.util.Arrays.copyOfRange(blob, 20, 32);
        Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
        c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key(password, salt), "AES"), new GCMParameterSpec(128, iv));
        try { return c.doFinal(blob, 32, blob.length - 32); }
        catch (javax.crypto.AEADBadTagException e) { throw new SecurityException("Wrong password"); }
    }
}
