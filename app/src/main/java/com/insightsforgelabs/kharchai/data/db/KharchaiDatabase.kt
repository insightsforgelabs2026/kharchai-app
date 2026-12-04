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
import net.zetetic.database.sqlcipher.SQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

@Database(
    entities = [ExpenseEntity::class, ProfileEntity::class, CategoryRuleEntity::class],
    version = 1,
    exportSchema = false
)
abstract class KharchaiDatabase : RoomDatabase() {
    abstract fun expenseDao(): ExpenseDao
    abstract fun profileDao(): ProfileDao
    abstract fun categoryRuleDao(): CategoryRuleDao

    companion object {
        @Volatile
        private var INSTANCE: KharchaiDatabase? = null

        fun getInstance(context: Context): KharchaiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): KharchaiDatabase {
            // SQLCipher's native library must be loaded before any DB use,
            // otherwise the app crashes on first database access.
            SQLiteDatabase.loadLibs(context.applicationContext)
            val passphrase = KeyStoreManager.getOrCreatePassphrase(context)
            val factory = SupportOpenHelperFactory(passphrase)
            return Room.databaseBuilder(
                context.applicationContext,
                KharchaiDatabase::class.java,
                "kharchai.db"
            )
                .openHelperFactory(factory)
                .build()
        }
    }
}
