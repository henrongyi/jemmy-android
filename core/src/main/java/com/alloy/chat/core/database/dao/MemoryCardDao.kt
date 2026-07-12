package com.alloy.chat.core.database.dao

import androidx.room.*
import com.alloy.chat.core.database.entity.MemoryCardEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryCardDao {
    @Query("SELECT * FROM memory_cards WHERE is_enabled = 1 ORDER BY group_name, key")
    fun getEnabled(): Flow<List<MemoryCardEntity>>

    @Query("SELECT * FROM memory_cards ORDER BY group_name, key")
    fun getAll(): Flow<List<MemoryCardEntity>>

    @Query("SELECT * FROM memory_cards WHERE id = :id")
    suspend fun getById(id: Long): MemoryCardEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(card: MemoryCardEntity): Long

    @Delete
    suspend fun delete(card: MemoryCardEntity)

    @Query("UPDATE memory_cards SET is_enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)
}
