package com.riseup.werisedfw.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.riseup.werisedfw.i18n.TranslationCacheEntry
import com.riseup.werisedfw.i18n.TranslationDao

/** Room [TypeConverter]s for the [Category] enum. */
class CategoryConverters {
    /** @return the enum's name as a string for storage. */
    @TypeConverter
    @Suppress("unused")
    fun fromCategory(value: Category): String = value.name

    /**
     * Converts a stored string back to [Category].
     *
     * Falls back to [Category.FOOD] instead of throwing [IllegalArgumentException]
     * if an unrecognised value is encountered (e.g. after a schema downgrade).
     */
    @TypeConverter
    @Suppress("unused")
    fun toCategory(value: String): Category =
        Category.entries.find { it.name == value } ?: Category.FOOD
}

/**
 * The single Room database for the app.
 *
 * Holds two tables:
 *  - `services` — cached provider list (seed + online imports).
 *  - `translations` — cached ML Kit translations keyed by `(language, source)`.
 *
 * ## Schema changes
 *
 * Every version bump needs a [Migration] added to [MIGRATIONS]. Upgrades never
 * wipe the database: a missing migration crashes the app on launch, so the
 * mistake shows up in testing instead of silently deleting data. Only a
 * downgrade (installing an older build over a newer one) is destructive.
 *
 * The schema is exported to `app/schemas/` on every build. Commit those JSON
 * files, because they are the record of what each version looked like.
 */
@Database(
    entities = [Service::class, TranslationCacheEntry::class],
    version = 3,
    exportSchema = true,
)
@TypeConverters(CategoryConverters::class)
abstract class AppDatabase : RoomDatabase() {

    /** Returns the DAO for the `services` table. */
    abstract fun services(): ServiceDao

    /** Returns the DAO for the `translations` cache table. */
    abstract fun translations(): TranslationDao

    companion object {
        /**
         * Version 2 to 3: no structural change. The version was bumped in the
         * June 2026 security release while both tables stayed the same.
         */
        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Nothing to do: the v2 and v3 schemas are identical.
            }
        }

        /** Every upgrade path, oldest first. Add a new entry for each version bump. */
        internal val MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_2_3)

        @Volatile
        private var instance: AppDatabase? = null

        /**
         * Returns the process-wide singleton [AppDatabase], creating it on first call.
         *
         * @param context Any [Context]; the application context is used internally.
         */
        fun get(context: Context): AppDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(
                context.applicationContext,
                AppDatabase::class.java,
                "we_rise.db",
            )
                .addMigrations(*MIGRATIONS)
                // A downgrade has no migration path. The tables only hold a cache
                // that is rebuilt from SeedData, so dropping them is acceptable.
                .fallbackToDestructiveMigrationOnDowngrade(true)
                // Version 1 only existed under the old com.example package and was
                // never shipped with this app ID, so there is no schema to migrate from.
                .fallbackToDestructiveMigrationFrom(true, 1)
                .build()
                .also { instance = it }
        }
    }
}

