package com.alloy.chat.core.database.dao

import androidx.room.*
import com.alloy.chat.core.database.entity.DebateEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DebateDao {
    @Query("SELECT * FROM debates ORDER BY created_at DESC")
    fun getAll(): Flow<List<DebateEntity>>

    @Query("SELECT * FROM debates WHERE id = :id")
    suspend fun getById(id: Long): DebateEntity?

    @Insert
    suspend fun insert(debate: DebateEntity): Long

    @Query("UPDATE debates SET status = :status, current_round = :round WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String, round: Int)

    @Query("UPDATE debates SET status = 'COMPLETED' WHERE id = :id")
    suspend fun markCompleted(id: Long)
}
