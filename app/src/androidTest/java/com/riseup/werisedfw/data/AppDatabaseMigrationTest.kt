package com.riseup.werisedfw.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.riseup.werisedfw.i18n.cacheKey
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Checks that upgrading the database keeps the user's cached data.
 *
 * Builds a version 2 database by hand with plain SQLite, then opens it with
 * Room using the app's real migrations. Room validates the resulting schema
 * against the current entities, so this also fails if a migration leaves the
 * tables in the wrong shape.
 */
@RunWith(AndroidJUnit4::class)
class AppDatabaseMigrationTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(TEST_DB)
    }

    @After
    fun tearDown() {
        context.deleteDatabase(TEST_DB)
    }

    @Test
    fun migrate2To3_keepsCachedServicesAndTranslations() {
        createVersion2Database()

        val db = Room.databaseBuilder(context, AppDatabase::class.java, TEST_DB)
            .addMigrations(*AppDatabase.MIGRATIONS)
            .build()
        try {
            runBlocking {
                val service = db.services().getById("osm_123")
                assertNotNull("cached service was lost in the migration", service)
                assertEquals("Test Pantry", service!!.name)
                assertEquals(Category.FOOD, service.category)
                assertEquals("overpass", service.source)

                assertEquals("Hola", db.translations().get(cacheKey("es", "Hello")))
            }
        } finally {
            db.close()
        }
    }

    /** Writes a database with the exact version 2 schema and one row per table. */
    private fun createVersion2Database() {
        val file = context.getDatabasePath(TEST_DB)
        file.parentFile?.mkdirs()
        SQLiteDatabase.openOrCreateDatabase(file, null).use { db ->
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `services` (" +
                    "`id` TEXT NOT NULL, `name` TEXT NOT NULL, `category` TEXT NOT NULL, " +
                    "`address` TEXT NOT NULL, `phone` TEXT, `hours` TEXT NOT NULL, " +
                    "`latitude` REAL NOT NULL, `longitude` REAL NOT NULL, " +
                    "`faithBased` INTEGER NOT NULL, `blurb` TEXT NOT NULL, `website` TEXT, " +
                    "`source` TEXT NOT NULL, PRIMARY KEY(`id`))",
            )
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `translations` (" +
                    "`cacheKey` TEXT NOT NULL, `langCode` TEXT NOT NULL, " +
                    "`sourceHash` INTEGER NOT NULL, `translated` TEXT NOT NULL, " +
                    "PRIMARY KEY(`cacheKey`))",
            )
            db.execSQL(
                "INSERT INTO services VALUES ('osm_123', 'Test Pantry', 'FOOD', " +
                    "'1 Main St, Dallas, TX', NULL, 'Mo-Fr 09:00-17:00', 32.78, -96.80, " +
                    "0, 'Free groceries', NULL, 'overpass')",
            )
            db.execSQL(
                "INSERT INTO translations VALUES (?, 'es', ?, 'Hola')",
                arrayOf<Any>(cacheKey("es", "Hello"), "Hello".hashCode()),
            )
            db.version = 2
        }
    }

    private companion object {
        const val TEST_DB = "migration-test.db"
    }
}
