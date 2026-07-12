package com.alloy.chat.core.database.dao

import androidx.room.*
import com.alloy.chat.core.database.entity.DebateParticipantEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DebateParticipantDao {
    @Query("SELECT * FROM debate_participants WHERE debate_id = :debateId")
    fun getByDebate(debateId: Long): Flow<List<DebateParticipantEntity>>

    @Insert
    suspend fun insertAll(participants: List<DebateParticipantEntity>)
}
