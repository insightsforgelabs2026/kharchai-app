package com.insightsforgelabs.kharchai.domain

import android.content.Context
import com.insightsforgelabs.kharchai.data.dao.CategoryRuleDao
import com.insightsforgelabs.kharchai.data.dao.ExpenseDao
import com.insightsforgelabs.kharchai.data.model.CategoryRuleEntity
import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import com.insightsforgelabs.kharchai.data.security.KeyStoreManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Encrypted + plain JSON backup/restore for expenses and category rules.
 * Encrypted backups use AES/GCM with a key derived from the SQLCipher passphrase.
 */
object BackupManager {

    private const val AES_MODE = "AES/GCM/NoPadding"
    private const val GCM_TAG_LENGTH = 128
    private const val GCM_IV_LENGTH = 12

    private val json = Json { prettyPrint = true }

    suspend fun exportJson(context: Context, expenseDao: ExpenseDao, categoryRuleDao: CategoryRuleDao): File =
        withContext(Dispatchers.IO) {
            val allExpenses = expenseDao.exportAll()
            val allRules = categoryRuleDao.getAll()
            val dto = BackupDto(
                version = 1,
                exportedAt = System.currentTimeMillis(),
                expenses = allExpenses,
                rules = allRules
            )
            val file = File(
                context.getExternalFilesDir(null),
                "kharchai_export_${timestamp()}.json"
            )
            file.writeText(json.encodeToString(dto))
            LogReporter.log("info", "json_export", "file=${file.name} expenses=${allExpenses.size} rules=${allRules.size}")
            file
        }

    suspend fun exportEncrypted(
        context: Context,
        expenseDao: ExpenseDao,
        categoryRuleDao: CategoryRuleDao
    ): File = withContext(Dispatchers.IO) {
        val allExpenses = expenseDao.exportAll()
        val allRules = categoryRuleDao.getAll()
        val dto = BackupDto(
            version = 1,
            exportedAt = System.currentTimeMillis(),
            expenses = allExpenses,
            rules = allRules
        )
        val plaintext = json.encodeToString(dto).toByteArray(Charsets.UTF_8)
        val encrypted = encrypt(context, plaintext)
        val file = File(
            context.getExternalFilesDir(null),
            "kharchai_backup_${timestamp()}.enc"
        )
        file.writeBytes(encrypted)
        LogReporter.log("info", "backup_export", "file=${file.name} expenses=${allExpenses.size} rules=${allRules.size}")
        file
    }

    suspend fun restoreFrom(
        context: Context,
        file: File,
        expenseDao: ExpenseDao,
        categoryRuleDao: CategoryRuleDao
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            val decrypted = decrypt(context, file.readBytes())
            val dto = json.decodeFromString<BackupDto>(decrypted.toString(Charsets.UTF_8))
            expenseDao.deleteAll()
            categoryRuleDao.deleteAll()
            expenseDao.insertAll(dto.expenses)
            categoryRuleDao.insertAll(dto.rules)
            LogReporter.log("info", "backup_restore", "expenses=${dto.expenses.size} rules=${dto.rules.size}")
            true
        } catch (t: Throwable) {
            LogReporter.log("error", "backup_restore_failed", "${t.javaClass.simpleName}: ${t.message}")
            false
        }
    }

    private fun encrypt(context: Context, plaintext: ByteArray): ByteArray {
        val key = deriveKey(context)
        val cipher = Cipher.getInstance(AES_MODE)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext)
        return iv + ciphertext
    }

    private fun decrypt(context: Context, combined: ByteArray): ByteArray {
        val key = deriveKey(context)
        val iv = combined.copyOfRange(0, GCM_IV_LENGTH)
        val ciphertext = combined.copyOfRange(GCM_IV_LENGTH, combined.size)
        val cipher = Cipher.getInstance(AES_MODE)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_LENGTH, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun deriveKey(context: Context): SecretKeySpec {
        val passphrase = KeyStoreManager.getOrCreatePassphrase(context)
        // Derive a 256-bit AES key from the passphrase using SHA-256
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val keyBytes = digest.digest(passphrase)
        return SecretKeySpec(keyBytes, "AES")
    }

    private fun timestamp(): String {
        return SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
    }
}

@Serializable
private data class BackupDto(
    val version: Int,
    val exportedAt: Long,
    val expenses: List<ExpenseEntity>,
    val rules: List<CategoryRuleEntity>
)
