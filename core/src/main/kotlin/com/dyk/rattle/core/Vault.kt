package com.dyk.rattle.core

import java.nio.ByteBuffer
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Password-encrypted backup files.
 * Format: "RTL3" | iterations (int) | salt (16) | iv (12) | AES-256-GCM ciphertext+tag.
 * Key = PBKDF2-HMAC-SHA256(password, salt, 210 000 iterations). A wrong password fails the GCM tag check.
 */
object Vault {
    private val MAGIC = "RTL3".toByteArray()
    const val ITERATIONS = 210_000

    fun encrypt(plain: ByteArray, password: CharArray, iterations: Int = ITERATIONS): ByteArray {
        val rnd = SecureRandom()
        val salt = ByteArray(16).also { rnd.nextBytes(it) }
        val iv = ByteArray(12).also { rnd.nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key(password, salt, iterations), GCMParameterSpec(128, iv))
        c.updateAAD(MAGIC)
        val body = c.doFinal(plain)
        return ByteBuffer.allocate(4 + 4 + 16 + 12 + body.size).put(MAGIC).putInt(iterations).put(salt).put(iv).put(body).array()
    }

    /** @throws WrongPassword when the password doesn't match; IllegalArgumentException when it isn't a Rattle backup. */
    fun decrypt(data: ByteArray, password: CharArray): ByteArray {
        require(data.size > 36 && data.copyOfRange(0, 4).contentEquals(MAGIC)) { "Not a Rattle 3 backup file" }
        val b = ByteBuffer.wrap(data)
        b.position(4)
        val iterations = b.int
        require(iterations in 10_000..5_000_000) { "Damaged backup file" }
        val salt = ByteArray(16).also { b.get(it) }
        val iv = ByteArray(12).also { b.get(it) }
        val body = ByteArray(b.remaining()).also { b.get(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(password, salt, iterations), GCMParameterSpec(128, iv))
        c.updateAAD(MAGIC)
        return try { c.doFinal(body) } catch (e: javax.crypto.AEADBadTagException) { throw WrongPassword() }
    }

    private fun key(password: CharArray, salt: ByteArray, iterations: Int): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, iterations, 256)
        val k = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        spec.clearPassword()
        return SecretKeySpec(k, "AES")
    }

    class WrongPassword : Exception("Wrong password")
}
