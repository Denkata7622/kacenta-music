package code.name.monkey.retromusic.db

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class Migration24To25Test {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before
    fun setUp() {
        context.deleteDatabase(DATABASE_NAME)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(DATABASE_NAME)
    }

    @Test
    fun migrationPreservesExistingDataAndCreatesEnhancementTables() {
        openDatabase(24, createVersion24 = true).use { helper ->
            helper.writableDatabase.apply {
                execSQL("INSERT INTO PlaylistEntity(id, name) VALUES(1, 'Favorites')")
                execSQL("INSERT INTO HistoryEntity(songId) VALUES(42)")
            }
        }

        openDatabase(25, createVersion24 = false).use { helper ->
            val database = helper.writableDatabase
            assertEquals("Favorites", database.stringValue("SELECT name FROM PlaylistEntity WHERE id = 1"))
            assertEquals(42L, database.longValue("SELECT songId FROM HistoryEntity WHERE songId = 42"))
            assertTrue(database.hasTable("LyricsEntity"))
            assertTrue(database.hasTable("ReplayGainEntity"))
        }
    }

    private fun openDatabase(version: Int, createVersion24: Boolean): SupportSQLiteOpenHelper {
        val callback = object : SupportSQLiteOpenHelper.Callback(version) {
            override fun onCreate(database: SupportSQLiteDatabase) {
                if (createVersion24) {
                    database.execSQL(
                        "CREATE TABLE PlaylistEntity(id INTEGER NOT NULL PRIMARY KEY, name TEXT NOT NULL)"
                    )
                    database.execSQL(
                        "CREATE TABLE HistoryEntity(songId INTEGER NOT NULL PRIMARY KEY)"
                    )
                }
            }

            override fun onUpgrade(database: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {
                if (oldVersion == 24 && newVersion == 25) MIGRATION_24_25.migrate(database)
            }
        }
        return FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(DATABASE_NAME)
                .callback(callback)
                .build()
        )
    }

    private fun SupportSQLiteDatabase.hasTable(name: String): Boolean =
        query("SELECT name FROM sqlite_master WHERE type = 'table' AND name = ?", arrayOf(name))
            .use { it.moveToFirst() }

    private fun SupportSQLiteDatabase.stringValue(query: String): String =
        query(query).use {
            check(it.moveToFirst())
            it.getString(0)
        }

    private fun SupportSQLiteDatabase.longValue(query: String): Long =
        query(query).use {
            check(it.moveToFirst())
            it.getLong(0)
        }

    companion object {
        private const val DATABASE_NAME = "migration-24-25-test.db"
    }
}
