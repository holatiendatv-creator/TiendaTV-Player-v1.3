package com.tiendatv.player.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profiles ORDER BY isActive DESC, id ASC")
    fun observeAll(): Flow<List<ProfileEntity>>

    @Query("SELECT * FROM profiles WHERE isActive = 1 LIMIT 1")
    fun observeActive(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profiles WHERE isActive = 1 LIMIT 1")
    suspend fun getActive(): ProfileEntity?

    @Query("SELECT * FROM profiles ORDER BY id ASC")
    suspend fun getAll(): List<ProfileEntity>

    @Query("SELECT * FROM profiles WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): ProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: ProfileEntity): Long

    @Update
    suspend fun update(profile: ProfileEntity)

    @Query("UPDATE profiles SET isActive = 0")
    suspend fun deactivateAll()

    @Query("UPDATE profiles SET isActive = 1 WHERE id = :id")
    suspend fun activate(id: Long)

    @Query("UPDATE profiles SET lastSyncedAt = :timestamp, expirationDate = :expiration WHERE id = :id")
    suspend fun updateSyncInfo(id: Long, timestamp: Long, expiration: String)

    @Query("DELETE FROM profiles WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface CategoryDao {
    @Query(
        """
        SELECT * FROM categories
        WHERE profileId = :profileId AND type = :type
          AND (:includeAdult = 1 OR isAdult = 0)
        ORDER BY sortOrder ASC, name ASC
        """
    )
    suspend fun getCategories(profileId: Long, type: String, includeAdult: Boolean): List<CategoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(categories: List<CategoryEntity>)

    @Query("DELETE FROM categories WHERE profileId = :profileId AND type = :type")
    suspend fun deleteByProfileAndType(profileId: Long, type: String)

    @Query("DELETE FROM categories WHERE profileId = :profileId")
    suspend fun deleteByProfile(profileId: Long)
}

data class MediaTitleRef(
    val uid: String,
    val name: String,
    val categoryId: String
)

@Dao
interface MediaItemDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBatch(items: List<MediaItemEntity>)

    @Query("DELETE FROM media_items WHERE profileId = :profileId AND type = :type")
    suspend fun deleteByProfileAndType(profileId: Long, type: String)

    @Query("DELETE FROM media_items WHERE profileId = :profileId")
    suspend fun deleteByProfile(profileId: Long)

    @Query("SELECT COUNT(*) FROM media_items WHERE profileId = :profileId AND type = :type AND (:includeAdult = 1 OR isAdult = 0)")
    suspend fun countByType(profileId: Long, type: String, includeAdult: Boolean): Int

    @Query(
        """
        SELECT COUNT(*) FROM media_items
        WHERE profileId = :profileId
          AND type = :type
          AND categoryId = :categoryId
          AND (:includeAdult = 1 OR isAdult = 0)
        """
    )
    suspend fun countByCategory(
        profileId: Long,
        type: String,
        categoryId: String,
        includeAdult: Boolean
    ): Int

    @Query(
        """
        SELECT * FROM media_items
        WHERE profileId = :profileId
          AND type = :type
          AND categoryId = :categoryId
          AND (:includeAdult = 1 OR isAdult = 0)
        ORDER BY
          CASE WHEN :sortMode = 'RECENT' THEN addedTimestamp END DESC,
          CASE WHEN :sortMode = 'RATING' THEN rating END DESC,
          CASE WHEN :sortMode = 'AZ' THEN name END ASC,
          CASE WHEN :sortMode = 'ZA' THEN name END DESC,
          channelNumber ASC,
          name ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun queryByCategory(
        profileId: Long,
        type: String,
        categoryId: String,
        sortMode: String,
        includeAdult: Boolean,
        limit: Int,
        offset: Int
    ): List<MediaItemEntity>

    @Query(
        """
        SELECT * FROM media_items
        WHERE profileId = :profileId
          AND type = :type
          AND (:includeAdult = 1 OR isAdult = 0)
        ORDER BY addedTimestamp DESC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun queryAllRecent(
        profileId: Long,
        type: String,
        includeAdult: Boolean,
        limit: Int,
        offset: Int
    ): List<MediaItemEntity>

    @Query(
        """
        SELECT * FROM media_items
        WHERE profileId = :profileId
          AND type = :type
          AND (:includeAdult = 1 OR isAdult = 0)
        ORDER BY rating DESC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun queryAllRating(
        profileId: Long,
        type: String,
        includeAdult: Boolean,
        limit: Int,
        offset: Int
    ): List<MediaItemEntity>

    @Query(
        """
        SELECT * FROM media_items
        WHERE profileId = :profileId
          AND type = :type
          AND (:includeAdult = 1 OR isAdult = 0)
        ORDER BY name ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun queryAllAz(
        profileId: Long,
        type: String,
        includeAdult: Boolean,
        limit: Int,
        offset: Int
    ): List<MediaItemEntity>

    @Query(
        """
        SELECT * FROM media_items
        WHERE profileId = :profileId
          AND type = :type
          AND (:includeAdult = 1 OR isAdult = 0)
        ORDER BY name DESC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun queryAllZa(
        profileId: Long,
        type: String,
        includeAdult: Boolean,
        limit: Int,
        offset: Int
    ): List<MediaItemEntity>

    @Query(
        """
        SELECT COUNT(*) FROM media_items
        WHERE profileId = :profileId
          AND type = :type
          AND (:categoryId = '' OR categoryId = :categoryId)
          AND (:query = '' OR name LIKE '%' || :query || '%' OR plot LIKE '%' || :query || '%')
          AND (:includeAdult = 1 OR isAdult = 0)
        """
    )
    suspend fun countFiltered(
        profileId: Long,
        type: String,
        categoryId: String,
        query: String,
        includeAdult: Boolean
    ): Int

    @Query(
        """
        SELECT * FROM media_items
        WHERE profileId = :profileId
          AND type = :type
          AND (:categoryId = '' OR categoryId = :categoryId)
          AND (:query = '' OR name LIKE '%' || :query || '%' OR plot LIKE '%' || :query || '%')
          AND (:includeAdult = 1 OR isAdult = 0)
        ORDER BY
          CASE WHEN :sortMode = 'RECENT' THEN addedTimestamp END DESC,
          CASE WHEN :sortMode = 'RATING' THEN rating END DESC,
          CASE WHEN :sortMode = 'AZ' THEN name END ASC,
          CASE WHEN :sortMode = 'ZA' THEN name END DESC,
          channelNumber ASC,
          name ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun queryCatalog(
        profileId: Long,
        type: String,
        categoryId: String,
        query: String,
        sortMode: String,
        includeAdult: Boolean,
        limit: Int,
        offset: Int
    ): List<MediaItemEntity>

    @Query(
        """
        SELECT * FROM media_items
        WHERE profileId = :profileId
          AND (:type = '' OR type = :type)
          AND (name LIKE '%' || :query || '%' OR plot LIKE '%' || :query || '%')
          AND (:includeAdult = 1 OR isAdult = 0)
        ORDER BY
          CASE WHEN name LIKE '%' || :query || '%' THEN 0 ELSE 1 END,
          rating DESC, addedTimestamp DESC, name ASC
        LIMIT :limit
        """
    )
    suspend fun searchGlobal(
        profileId: Long,
        type: String,
        query: String,
        includeAdult: Boolean,
        limit: Int = 100
    ): List<MediaItemEntity>

    @Query(
        """
        SELECT COUNT(*) FROM media_items
        JOIN media_items_fts ON media_items.rowid = media_items_fts.docid
        WHERE media_items_fts MATCH :ftsQuery
          AND media_items.profileId = :profileId
          AND media_items.type = :type
          AND (:categoryId = '' OR media_items.categoryId = :categoryId)
          AND (:includeAdult = 1 OR media_items.isAdult = 0)
        """
    )
    suspend fun countFilteredFts(
        profileId: Long,
        type: String,
        categoryId: String,
        ftsQuery: String,
        includeAdult: Boolean
    ): Int

    @Query(
        """
        SELECT media_items.* FROM media_items
        JOIN media_items_fts ON media_items.rowid = media_items_fts.docid
        WHERE media_items_fts MATCH :ftsQuery
          AND media_items.profileId = :profileId
          AND media_items.type = :type
          AND (:categoryId = '' OR media_items.categoryId = :categoryId)
          AND (:includeAdult = 1 OR media_items.isAdult = 0)
        ORDER BY
          CASE WHEN :sortMode = 'RECENT' THEN media_items.addedTimestamp END DESC,
          CASE WHEN :sortMode = 'RATING' THEN media_items.rating END DESC,
          CASE WHEN :sortMode = 'AZ' THEN media_items.name END ASC,
          CASE WHEN :sortMode = 'ZA' THEN media_items.name END DESC,
          media_items.channelNumber ASC,
          media_items.name ASC
        LIMIT :limit OFFSET :offset
        """
    )
    suspend fun queryCatalogFts(
        profileId: Long,
        type: String,
        categoryId: String,
        ftsQuery: String,
        sortMode: String,
        includeAdult: Boolean,
        limit: Int,
        offset: Int
    ): List<MediaItemEntity>

    @Query(
        """
        SELECT media_items.* FROM media_items
        JOIN media_items_fts ON media_items.rowid = media_items_fts.docid
        WHERE media_items_fts MATCH :ftsQuery
          AND media_items.profileId = :profileId
          AND (:type = '' OR media_items.type = :type)
          AND (:includeAdult = 1 OR media_items.isAdult = 0)
        ORDER BY
          CASE WHEN media_items.name LIKE '%' || :rawQuery || '%' THEN 0 ELSE 1 END,
          media_items.rating DESC, media_items.addedTimestamp DESC, media_items.name ASC
        LIMIT :limit
        """
    )
    suspend fun searchGlobalFts(
        profileId: Long,
        type: String,
        ftsQuery: String,
        rawQuery: String,
        includeAdult: Boolean,
        limit: Int = 100
    ): List<MediaItemEntity>

    @Query(
        """
        SELECT * FROM media_items
        WHERE profileId = :profileId
          AND (:type = '' OR type = :type)
          AND name LIKE '%' || :query || '%'
          AND (:includeAdult = 1 OR isAdult = 0)
        ORDER BY rating DESC, addedTimestamp DESC, name ASC
        LIMIT :limit
        """
    )
    suspend fun searchByTitleOnly(
        profileId: Long,
        type: String,
        query: String,
        includeAdult: Boolean,
        limit: Int = 30
    ): List<MediaItemEntity>

    @Query(
        """
        SELECT * FROM media_items
        WHERE profileId = :profileId
          AND type = :type
          AND (:includeAdult = 1 OR isAdult = 0)
        ORDER BY addedTimestamp DESC, rating DESC
        LIMIT :limit
        """
    )
    suspend fun getFeatured(profileId: Long, type: String, includeAdult: Boolean, limit: Int = 20): List<MediaItemEntity>

    @Query(
        """
        SELECT * FROM media_items
        WHERE profileId = :profileId
          AND type = :type
          AND (:includeAdult = 1 OR isAdult = 0)
          AND (backdropUrl != '' OR logoUrl != '')
        ORDER BY RANDOM()
        LIMIT :limit
        """
    )
    suspend fun getRandomShowcase(profileId: Long, type: String, includeAdult: Boolean, limit: Int = 30): List<MediaItemEntity>

    @Query("SELECT * FROM media_items WHERE uid = :uid LIMIT 1")
    suspend fun getByUid(uid: String): MediaItemEntity?

    @Query("SELECT uid, name, categoryId FROM media_items WHERE profileId = :profileId AND type = :type AND (:includeAdult = 1 OR isAdult = 0)")
    suspend fun getTitleRefs(profileId: Long, type: String, includeAdult: Boolean): List<MediaTitleRef>

    @Query("SELECT * FROM media_items WHERE uid IN (:uids)")
    suspend fun getByUids(uids: List<String>): List<MediaItemEntity>

    @Query(
        """
        SELECT m.* FROM media_items m
        INNER JOIN favorites f ON m.uid = f.uid
        WHERE f.profileId = :profileId
          AND (:type = '' OR m.type = :type)
          AND (:includeAdult = 1 OR m.isAdult = 0)
        ORDER BY f.addedAt DESC
        LIMIT :limit
        """
    )
    suspend fun getFavoriteItems(
        profileId: Long,
        type: String = "",
        includeAdult: Boolean = false,
        limit: Int = 100
    ): List<MediaItemEntity>

    @Query(
        """
        SELECT m.* FROM media_items m
        INNER JOIN watch_history w ON m.uid = w.mediaUid
        WHERE w.profileId = :profileId
          AND (:type = '' OR m.type = :type)
          AND (:includeAdult = 1 OR m.isAdult = 0)
        GROUP BY m.uid
        ORDER BY MAX(w.lastWatchedAt) DESC
        LIMIT :limit
        """
    )
    suspend fun getHistoryItems(
        profileId: Long,
        type: String = "",
        includeAdult: Boolean = false,
        limit: Int = 100
    ): List<MediaItemEntity>
}

@Dao
interface FavoriteDao {
    @Query("SELECT uid FROM favorites WHERE profileId = :profileId")
    fun observeFavoriteUids(profileId: Long): Flow<List<String>>

    @Query("SELECT COUNT(*) FROM favorites WHERE profileId = :profileId")
    suspend fun countFavorites(profileId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE uid = :uid")
    suspend fun delete(uid: String)

    @Query("DELETE FROM favorites WHERE profileId = :profileId")
    suspend fun deleteByProfile(profileId: Long)
}

@Dao
interface WatchHistoryDao {
    @Query(
        """
        SELECT * FROM watch_history
        WHERE profileId = :profileId
          AND durationMs > 0
          AND positionMs > 15000
          AND (CAST(positionMs AS REAL) / CAST(durationMs AS REAL)) < 0.94
        ORDER BY lastWatchedAt DESC
        LIMIT :limit
        """
    )
    fun observeContinueWatching(profileId: Long, limit: Int = 20): Flow<List<WatchHistoryEntity>>

    @Query(
        """
        SELECT * FROM watch_history
        WHERE profileId = :profileId
        ORDER BY lastWatchedAt DESC
        LIMIT :limit
        """
    )
    fun observeRecentlyWatched(profileId: Long, limit: Int = 25): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE uid = :uid LIMIT 1")
    suspend fun getByUid(uid: String): WatchHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: WatchHistoryEntity)

    @Query("DELETE FROM watch_history WHERE profileId = :profileId")
    suspend fun clearProfileHistory(profileId: Long)

    @Query("DELETE FROM watch_history WHERE uid = :uid")
    suspend fun deleteByUid(uid: String)

    @Query("DELETE FROM watch_history WHERE profileId = :profileId AND mediaUid = :mediaUid")
    suspend fun deleteByMediaUid(profileId: Long, mediaUid: String)

    @Query("SELECT * FROM watch_history WHERE profileId = :profileId AND mediaUid = :mediaUid ORDER BY lastWatchedAt DESC")
    suspend fun getSeriesHistory(profileId: Long, mediaUid: String): List<WatchHistoryEntity>
}

@Dao
interface EpgDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBatch(programs: List<EpgProgramEntity>)

    @Query(
        """
        SELECT * FROM epg_programs
        WHERE profileId = :profileId
          AND channelId = :channelId
          AND endMs > :nowMs
        ORDER BY startMs ASC
        LIMIT :limit
        """
    )
    suspend fun getUpcomingPrograms(
        profileId: Long,
        channelId: String,
        nowMs: Long,
        limit: Int = 6
    ): List<EpgProgramEntity>

    @Query(
        """
        SELECT * FROM epg_programs
        WHERE profileId = :profileId
          AND channelId IN (:channelIds)
          AND startMs <= :nowMs AND endMs > :nowMs
        """
    )
    suspend fun getCurrentProgramsForChannels(
        profileId: Long,
        channelIds: List<String>,
        nowMs: Long
    ): List<EpgProgramEntity>

    @Query("DELETE FROM epg_programs WHERE profileId = :profileId AND endMs < :cutoffMs")
    suspend fun deleteExpired(profileId: Long, cutoffMs: Long)

    @Query("DELETE FROM epg_programs WHERE profileId = :profileId")
    suspend fun deleteByProfile(profileId: Long)
}
