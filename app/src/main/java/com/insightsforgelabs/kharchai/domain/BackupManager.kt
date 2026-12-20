package com.insightsforgelabs.kharchai.domain

import android.content.Context
import androidx.room.withTransaction
import com.insightsforgelabs.kharchai.data.db.KharchaiDatabase
import com.insightsforgelabs.kharchai.data.model.AccountEntity
import com.insightsforgelabs.kharchai.data.model.BalanceSnapshotEntity
import com.insightsforgelabs.kharchai.data.model.CategoryRuleEntity
import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import com.insightsforgelabs.kharchai.data.model.FailedPaymentEventEntity
import com.insightsforgelabs.kharchai.data.model.ProfileEntity
import com.insightsforgelabs.kharchai.data.model.UpcomingPaymentEntity
import com.insightsforgelabs.kharchai.data.security.KeyStoreManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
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

object BackupManager {
    private val json = Json { prettyPrint = true }

    suspend fun exportJson(context: Context, db: KharchaiDatabase): File = withContext(Dispatchers.IO) {
        val file = File(context.getExternalFilesDir(null), "kharchai_export_${timestamp()}.json")
        file.writeText(json.encodeToString(loadBackup(db)))
        file
    }

    suspend fun exportEncrypted(context: Context, db: KharchaiDatabase, passphrase: String): File = withContext(Dispatchers.IO) {
        require(passphrase.length >= 8)
        val plaintext = json.encodeToString(loadBackup(db)).toByteArray(Charsets.UTF_8)
        val file = File(context.getExternalFilesDir(null), "kharchai_backup_${timestamp()}.enc")
        file.writeBytes(BackupCrypto.encrypt(plaintext, passphrase))
        file
    }

    suspend fun restoreFrom(context: Context, file: File, db: KharchaiDatabase, passphrase: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val encrypted = file.readBytes()
                val plaintext = if (BackupCrypto.isPortableFormat(encrypted)) {
                    BackupCrypto.decrypt(encrypted, passphrase)
                } else {
                    decryptLegacy(context, encrypted)
                }
                val backup = json.decodeFromString<BackupDto>(plaintext.toString(Charsets.UTF_8))
                db.withTransaction {
                    db.expenseDao().deleteAll()
                    db.categoryRuleDao().deleteAll()
                    db.accountDao().deleteAll()
                    db.upcomingPaymentDao().deleteAll()
                    db.failedPaymentEventDao().deleteAll()
                    db.balanceSnapshotDao().deleteAll()
                    db.profileDao().deleteAll()

                    db.expenseDao().insertAll(backup.expenses)
                    db.categoryRuleDao().insertAll(backup.rules)
                    db.accountDao().insertAll(backup.accounts)
                    db.upcomingPaymentDao().insertAll(backup.upcomingPayments)
                    db.failedPaymentEventDao().insertAll(backup.failedPayments)
                    db.balanceSnapshotDao().insertAll(backup.balanceSnapshots)
                    db.profileDao().insertAll(backup.profiles)
                }
                true
            } catch (t: Throwable) {
                LogReporter.log("error", "backup_restore_failed", t.javaClass.simpleName)
                false
            }
        }

    private suspend fun loadBackup(db: KharchaiDatabase): BackupDto = withContext(Dispatchers.IO) {
        BackupDto(
            exportedAt = System.currentTimeMillis(),
            expenses = db.expenseDao().exportAll(),
            rules = db.categoryRuleDao().getAll(),
            accounts = db.accountDao().getAll(),
            upcomingPayments = db.upcomingPaymentDao().getAll(),
            failedPayments = db.failedPaymentEventDao().getAll(),
            balanceSnapshots = db.balanceSnapshotDao().getAll(),
            profiles = db.profileDao().observeAll().first()
        )
    }

    private fun decryptLegacy(context: Context, combined: ByteArray): ByteArray {
        val passphrase = KeyStoreManager.getOrCreatePassphrase(context)
        val keyBytes = java.security.MessageDigest.getInstance("SHA-256").digest(passphrase)
        val iv = combined.copyOfRange(0, 12)
        val ciphertext = combined.copyOfRange(12, combined.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(keyBytes, "AES"), GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }

    private fun timestamp(): String = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
}

@Serializable
private data class BackupDto(
    val version: Int = 2,
    val exportedAt: Long,
    val expenses: List<ExpenseEntity>,
    val rules: List<CategoryRuleEntity>,
    val accounts: List<AccountEntity> = emptyList(),
    val upcomingPayments: List<UpcomingPaymentEntity> = emptyList(),
    val failedPayments: List<FailedPaymentEventEntity> = emptyList(),
    val balanceSnapshots: List<BalanceSnapshotEntity> = emptyList(),
    val profiles: List<ProfileEntity> = emptyList()
)
