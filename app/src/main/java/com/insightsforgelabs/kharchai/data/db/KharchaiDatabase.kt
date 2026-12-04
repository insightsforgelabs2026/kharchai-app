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
import com.insightsforgelabs.kharchai.data.seed.DefaultCategoryRules
import com.insightsforgelabs.kharchai.data.security.KeyStoreManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [ExpenseEntity::class, ProfileEntity::class, CategoryRuleEntity::class],
    version = 2,
    exportSchema = false
)
abstract class KharchaiDatabase : RoomDatabase() {
    abstract fun expenseDao(): ExpenseDao
    abstract fun profileDao(): ProfileDao
    abstract fun categoryRuleDao(): CategoryRuleDao

    companion object {
        @Volatile
        private var INSTANCE: KharchaiDatabase? = null

        /** v1 → v2: adds smsHash dedupe column. Preserves all existing data. */
        private val MIGRATION_1_2 = object : androidx.room.migration.Migration(1, 2) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE expenses ADD COLUMN smsHash TEXT NOT NULL DEFAULT ''")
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
                .addMigrations(MIGRATION_1_2)
                .addCallback(object : Callback() {
                    override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                        super.onCreate(db)
                        // Seed default category rules on first database creation.
                        // We use runBlocking because onCreate is synchronous, but the insert
                        // is suspend. This is safe: it runs once, on a background thread.
                        runBlocking(Dispatchers.IO) {
                            getInstance(context).categoryRuleDao()
                                .insertAll(DefaultCategoryRules.ALL)
                        }
                    }
                })
                .build()
        }
    }
}
