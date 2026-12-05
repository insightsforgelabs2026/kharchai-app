package com.insightsforgelabs.kharchai.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.insightsforgelabs.kharchai.data.dao.CategoryRuleDao
import com.insightsforgelabs.kharchai.data.dao.ExpenseDao
import com.insightsforgelabs.kharchai.data.dao.ProfileDao
import com.insightsforgelabs.kharchai.data.model.CategoryRuleEntity
import com.insightsforgelabs.kharchai.data.model.ExpenseEntity
import com.insightsforgelabs.kharchai.data.model.ProfileEntity
import com.insightsforgelabs.kharchai.data.security.KeyStoreManager
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [ExpenseEntity::class, ProfileEntity::class, CategoryRuleEntity::class],
    version = 3,
    exportSchema = false
)
abstract class KharchaiDatabase : RoomDatabase() {
    abstract fun expenseDao(): ExpenseDao
    abstract fun profileDao(): ProfileDao
    abstract fun categoryRuleDao(): CategoryRuleDao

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

        fun getInstance(context: Context): KharchaiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): KharchaiDatabase {
            // sqlcipher-android 4.5.x does NOT auto-load the native library;
            // nativeOpen fails with UnsatisfiedLinkError unless we load it first.
            System.loadLibrary("sqlcipher")
            val passphrase = KeyStoreManager.getOrCreatePassphrase(context)
            val factory = SupportOpenHelperFactory(passphrase)
            return Room.databaseBuilder(
                context.applicationContext,
                KharchaiDatabase::class.java,
                "kharchai.db"
            )
                .openHelperFactory(factory)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
        }
    }
}
