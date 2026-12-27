package com.wishbuddy.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface StickerDao {
    @Query("SELECT * FROM stickers ORDER BY createdAt DESC, id")
    fun observeAll(): Flow<List<StickerEntity>>

    /** Ignore keeps the user's favourites when the bundled catalog is imported again. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNew(stickers: List<StickerEntity>)

    @Query("UPDATE stickers SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("UPDATE stickers SET lastUsedAt = :time WHERE id = :id")
    suspend fun markUsed(id: String, time: Long)
}

@Dao
interface ProjectDao {
    @Query("SELECT COUNT(*) FROM projects WHERE type = 'STICKER' AND isDraft = 0")
    fun observeStickerCount(): Flow<Int>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun find(id: Long): ProjectEntity?

    @Query("SELECT * FROM projects ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProjectEntity>>

    @Upsert
    suspend fun upsert(project: ProjectEntity): Long

    @Query("UPDATE projects SET title = :title WHERE id = :id")
    suspend fun rename(id: Long, title: String)

    @Query("UPDATE projects SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun delete(id: Long)
}

@Dao
interface BuddyDao {
    @Query("SELECT * FROM buddies ORDER BY name")
    fun observeAll(): Flow<List<BuddyEntity>>

    @Query("SELECT * FROM wish_types ORDER BY id")
    fun observeWishTypes(): Flow<List<WishTypeEntity>>

    @Insert
    suspend fun insertWishType(type: WishTypeEntity): Long

    @Upsert
    suspend fun upsert(buddy: BuddyEntity): Long

    @Query("DELETE FROM buddies WHERE id = :id")
    suspend fun delete(id: Long)
}
