package com.insightsforgelabs.kharchai.domain

import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

object PinManager {
    private const val iterations = 120_000
    private val random = SecureRandom()

    fun isValid(pin: String): Boolean = pin.matches(Regex("\\d{4,6}"))

    fun hash(pin: String): String {
        require(isValid(pin))
        val salt = ByteArray(16)
        random.nextBytes(salt)
        val hash = derive(pin.toCharArray(), salt, iterations)
        return "v1:${java.util.Base64.getEncoder().encodeToString(salt)}:${java.util.Base64.getEncoder().encodeToString(hash)}"
    }

    fun verify(pin: String, stored: String): Boolean {
        if (!stored.startsWith("v1:")) return stored == pin
        return try {
            val parts = stored.split(':')
            val salt = java.util.Base64.getDecoder().decode(parts[1])
            val expected = java.util.Base64.getDecoder().decode(parts[2])
            val actual = derive(pin.toCharArray(), salt, iterations)
            java.security.MessageDigest.isEqual(expected, actual)
        } catch (_: Throwable) {
            false
        }
    }

    private fun derive(pin: CharArray, salt: ByteArray, rounds: Int): ByteArray {
        val spec = PBEKeySpec(pin, salt, rounds, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }
}
