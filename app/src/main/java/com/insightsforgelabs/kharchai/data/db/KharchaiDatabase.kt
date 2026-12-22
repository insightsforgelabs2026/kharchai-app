package com.insightsforgelabs.kharchai.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.insightsforgelabs.kharchai.data.dao.AccountDao
import com.insightsforgelabs.kharchai.data.dao.BalanceSnapshotDao
import com.insightsforgelabs.kharchai.data.dao.CategoryRuleDao
import com.insightsforgelabs.kharchai.data.dao.ExpenseDao
import com.insightsforgelabs.kharchai.data.dao.FailedPaymentEventDao
import com.insightsforgelabs.kharchai.data.dao.ProfileDao
import com.insightsforgelabs.kharchai.data.dao.UpcomingPaymentDao
import com.insightsforgelabs.kharchai.data.model.AccountEntity
import com.insightsforgelabs.kharchai.data.model.BalanceSnapshotEntity
import com.insightsforgelabs.kharchai.data.model.CategoryRuleEntity
import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import com.insightsforgelabs.kharchai.data.model.FailedPaymentEventEntity
import com.insightsforgelabs.kharchai.data.model.ProfileEntity
import com.insightsforgelabs.kharchai.data.model.UpcomingPaymentEntity
import com.insightsforgelabs.kharchai.data.security.KeyStoreManager
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [
        ExpenseEntity::class, ProfileEntity::class, CategoryRuleEntity::class,
        AccountEntity::class, UpcomingPaymentEntity::class,
        FailedPaymentEventEntity::class, BalanceSnapshotEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class KharchaiDatabase : RoomDatabase() {
    abstract fun expenseDao(): ExpenseDao
    abstract fun profileDao(): ProfileDao
    abstract fun categoryRuleDao(): CategoryRuleDao
    abstract fun accountDao(): AccountDao
    abstract fun upcomingPaymentDao(): UpcomingPaymentDao
    abstract fun failedPaymentEventDao(): FailedPaymentEventDao
    abstract fun balanceSnapshotDao(): BalanceSnapshotDao

    companion object {
        @Volatile
        private var INSTANCE: KharchaiDatabase? = null

        /** v1 -> v2: adds smsHash dedupe column. Preserves all existing data. */
        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN smsHash TEXT NOT NULL DEFAULT ''")
            }
        }

        /** v2 -> v3: adds txnType to expenses, matchType and priority to category_rules. */
        private val MIGRATION_2_3 = object : androidx.room.migration.Migration(2, 3) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN txnType TEXT NOT NULL DEFAULT 'EXPENSE'")
                db.execSQL("ALTER TABLE category_rules ADD COLUMN matchType TEXT NOT NULL DEFAULT 'KEYWORD'")
                db.execSQL("ALTER TABLE category_rules ADD COLUMN priority INTEGER NOT NULL DEFAULT 0")
            }
        }

        /** v3 -> v4: adds paymentMode + accountId to expenses; new tables accounts, upcoming_payments, failed_payment_events, balance_snapshots. */
        private val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                // Add columns to expenses
                db.execSQL("ALTER TABLE expenses ADD COLUMN paymentMode TEXT NOT NULL DEFAULT 'UNKNOWN'")
                db.execSQL("ALTER TABLE expenses ADD COLUMN accountId INTEGER")

                // Create accounts table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS accounts (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        label TEXT NOT NULL,
                        bank TEXT NOT NULL,
                        hint TEXT NOT NULL,
                        accountType TEXT NOT NULL DEFAULT 'UNKNOWN',
                        isSalaryAccount INTEGER NOT NULL DEFAULT 0,
                        firstSeen INTEGER NOT NULL,
                        lastActivityAt INTEGER NOT NULL
                    )
                """.trimIndent())

                // Create upcoming_payments table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS upcoming_payments (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        amountPaise INTEGER NOT NULL,
                        expectedDate INTEGER NOT NULL,
                        merchant TEXT NOT NULL,
                        accountId INTEGER,
                        source TEXT NOT NULL DEFAULT 'SMS',
                        state TEXT NOT NULL DEFAULT 'ACTIVE',
                        sourceHash TEXT NOT NULL DEFAULT '',
                        createdAt INTEGER NOT NULL,
                        clearedAt INTEGER,
                        nextExpectedDate INTEGER,
                        missedCycles INTEGER NOT NULL DEFAULT 0
                    )
                """.trimIndent())

                // Create failed_payment_events table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS failed_payment_events (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        amountPaise INTEGER NOT NULL,
                        merchant TEXT NOT NULL,
                        accountId INTEGER,
                        ts INTEGER NOT NULL,
                        resolvedAt INTEGER,
                        sourceHash TEXT NOT NULL DEFAULT ''
                    )
                """.trimIndent())

                // Create balance_snapshots table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS balance_snapshots (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        accountId INTEGER NOT NULL,
                        balancePaise INTEGER NOT NULL,
                        ts INTEGER NOT NULL
                    )
                """.trimIndent())

                // Backfill accounts from existing expense notes
                val cursor = db.query("SELECT note FROM expenses WHERE note LIKE '%A/c%' OR note LIKE '%AC %'")
                val hints = mutableSetOf<String>()
                while (cursor.moveToNext()) {
                    val note = cursor.getString(0) ?: continue
                    val hint = extractHintFromNote(note)
                    if (hint != null) hints.add(hint)
                }
                cursor.close()

                for (hint in hints) {
                    val bank = extractBankFromNote(hint)
                    val label = "$bank $hint"
                    db.execSQL(
                        "INSERT INTO accounts (label, bank, hint, accountType, isSalaryAccount, firstSeen, lastActivityAt) VALUES (?, ?, ?, 'UNKNOWN', 0, ?, ?)",
                        arrayOf(label, bank, hint, System.currentTimeMillis(), System.currentTimeMillis())
                    )
                }

                // Link expenses to accounts by hint match
                val acCursor = db.query("SELECT id, hint FROM accounts")
                while (acCursor.moveToNext()) {
                    val accountId = acCursor.getLong(0)
                    val hint = acCursor.getString(1)
                    db.execSQL(
                        "UPDATE expenses SET accountId = ? WHERE note LIKE ?",
                        arrayOf(accountId, "%$hint%")
                    )
                }
                acCursor.close()
            }

            private fun extractHintFromNote(note: String): String? {
                val regex = Regex("""(?i)(?:A/c|AC)\s*(?:no\.?\s*)?((?:XX|xX|\*\*)?\*?\*?\s*[0-9Xx]{3,6})""")
                return regex.find(note)?.groupValues?.get(1)?.replace(" ", "")
            }

            private fun extractBankFromNote(hint: String): String {
                return "Bank" // simplified backfill
            }
        }

        private val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN direction TEXT NOT NULL DEFAULT 'DEBIT'")
            }
        }

        internal val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("UPDATE expenses SET isDraft = 0 WHERE isDraft = 1")
            }
        }

        fun getInstance(context: Context): KharchaiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): KharchaiDatabase {
            System.loadLibrary("sqlcipher")
            val passphrase = KeyStoreManager.getOrCreatePassphrase(context)
            val factory = SupportOpenHelperFactory(passphrase)
            return Room.databaseBuilder(
                context.applicationContext,
                KharchaiDatabase::class.java,
                "kharchai.db"
            )
                .openHelperFactory(factory)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .build()
        }
    }
}
