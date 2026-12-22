package com.insightsforgelabs.kharchai.data.db

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.test.platform.app.InstrumentationRegistry
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import org.junit.Assert.assertEquals
import org.junit.Test

class ConfirmDraftsMigrationTest {

    @Test
    fun migrationConfirmsExistingDraftsWithoutChangingConfirmedRows() {
        System.loadLibrary("sqlcipher")
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val databaseName = "confirm-drafts-migration-test.db"
        context.deleteDatabase(databaseName)
        val callback = object : SupportSQLiteOpenHelper.Callback(5) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE expenses (id INTEGER PRIMARY KEY NOT NULL, isDraft INTEGER NOT NULL)")
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }
        val configuration = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(databaseName)
            .callback(callback)
            .build()
        val helper = SupportOpenHelperFactory("migration-test".toByteArray()).create(configuration)

        try {
            val database = helper.writableDatabase
            database.execSQL("INSERT INTO expenses (id, isDraft) VALUES (1, 1)")
            database.execSQL("INSERT INTO expenses (id, isDraft) VALUES (2, 0)")

            KharchaiDatabase.MIGRATION_5_6.migrate(database)

            val cursor = database.query("SELECT isDraft FROM expenses ORDER BY id")
            cursor.use {
                it.moveToNext()
                assertEquals(0, it.getInt(0))
                it.moveToNext()
                assertEquals(0, it.getInt(0))
            }
        } finally {
            helper.close()
            context.deleteDatabase(databaseName)
        }
    }
}
