package com.insightsforgelabs.kharchai.domain

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

object BackupCrypto {
    private const val version = 2
    private val magic = "KHARCHAI$version".toByteArray()
    private const val saltLength = 16
    private const val ivLength = 12
    private const val iterations = 120_000
    private val random = SecureRandom()

    fun encrypt(plaintext: ByteArray, passphrase: String): ByteArray {
        require(passphrase.length >= 8)
        val salt = ByteArray(saltLength)
        val iv = ByteArray(ivLength)
        random.nextBytes(salt)
        random.nextBytes(iv)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, deriveKey(passphrase, salt), GCMParameterSpec(128, iv))
        return magic + salt + iv + cipher.doFinal(plaintext)
    }

    fun decrypt(encrypted: ByteArray, passphrase: String): ByteArray {
        require(encrypted.size > magic.size + saltLength + ivLength)
        require(encrypted.copyOf(magic.size).contentEquals(magic))
        val saltStart = magic.size
        val ivStart = saltStart + saltLength
        val cipherStart = ivStart + ivLength
        val salt = encrypted.copyOfRange(saltStart, ivStart)
        val iv = encrypted.copyOfRange(ivStart, cipherStart)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, deriveKey(passphrase, salt), GCMParameterSpec(128, iv))
        return cipher.doFinal(encrypted.copyOfRange(cipherStart, encrypted.size))
    }

    fun isPortableFormat(encrypted: ByteArray): Boolean =
        encrypted.size > magic.size && encrypted.copyOf(magic.size).contentEquals(magic)

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, iterations, 256)
        val bytes = javax.crypto.SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        return SecretKeySpec(bytes, "AES")
    }
}
