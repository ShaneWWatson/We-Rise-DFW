package com.riseup.werisedfw.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import com.riseup.werisedfw.AppConstants

/** Room DAO for the local services cache. */
@Dao
interface ServiceDao {

    /** Returns every [Service] row in the database, in no guaranteed order. */
    @Query("SELECT * FROM services")
    suspend fun all(): List<Service>

    /** Returns every [Service] row matching the given [source] tag. */
    @Query("SELECT * FROM services WHERE source = :source")
    suspend fun getBySource(source: String): List<Service>

    /**
     * Returns the [Service] with the given [id], or `null` if it does not exist.
     *
     * @param id Stable service identifier (e.g. `"food_north_texas_food_bank"` or `"osm_12345"`).
     */
    @Query("SELECT * FROM services WHERE id = :id")
    suspend fun getById(id: String): Service?

    /** Deletes every row in the `services` table. */
    @Query("DELETE FROM services")
    suspend fun clear()

    /** Deletes every row matching the given [source] tag. */
    @Query("DELETE FROM services WHERE source = :source")
    suspend fun deleteBySource(source: String)

    /**
     * Inserts or replaces all [items] in a single transaction.
     *
     * @param items Services to upsert.
     */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<Service>)

    /**
     * Atomically replaces the entire table with [items].
     *
     * @param items The new complete set of services.
     */
    @Transaction
    suspend fun replaceAll(items: List<Service>) {
        clear()
        insertAll(items)
    }

    /**
     * Atomically refreshes bundled seed rows without disturbing cached online results.
     */
    @Transaction
    suspend fun syncSeedServices(seeds: List<Service>) {
        deleteBySource(AppConstants.SOURCE_SEED)
        insertAll(seeds)
    }

    /**
     * Merges [incoming] online results into the cache without overwriting seed rows,
     * returning the count of genuinely new service IDs added.
     */
    @Transaction
    suspend fun mergeOnlineServices(incoming: List<Service>): Int {
        if (incoming.isEmpty()) return 0
        val existing = all()
        val seedIds = existing.asSequence()
            .filter { it.source == AppConstants.SOURCE_SEED }
            .map { it.id }
            .toSet()
        val existingIds = existing.map { it.id }.toSet()
        val safeIncoming = incoming
            .filter { it.id !in seedIds }
            .distinctBy { it.id }
        val addedCount = safeIncoming.count { it.id !in existingIds }
        if (safeIncoming.isNotEmpty()) {
            insertAll(safeIncoming)
        }
        return addedCount
    }
}
