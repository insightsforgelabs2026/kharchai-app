package com.insightsforgelabs.kharchai.domain

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupCryptoTest {
    @Test
    fun `portable backup round trips with passphrase`() {
        val plaintext = "financial data with ₹ and accounts".toByteArray()
        val encrypted = BackupCrypto.encrypt(plaintext, "correct horse")
        assertTrue(BackupCrypto.isPortableFormat(encrypted))
        assertFalse(encrypted.contentEquals(plaintext))
        assertArrayEquals(plaintext, BackupCrypto.decrypt(encrypted, "correct horse"))
    }

    @Test(expected = javax.crypto.AEADBadTagException::class)
    fun `wrong passphrase is rejected`() {
        val encrypted = BackupCrypto.encrypt("data".toByteArray(), "correct horse")
        BackupCrypto.decrypt(encrypted, "wrong horse")
    }

    @Test(expected = javax.crypto.AEADBadTagException::class)
    fun `tampering is rejected`() {
        val encrypted = BackupCrypto.encrypt("data".toByteArray(), "correct horse")
        encrypted[encrypted.lastIndex] = (encrypted.last().toInt() xor 1).toByte()
        BackupCrypto.decrypt(encrypted, "correct horse")
    }
}
