package com.alloy.chat.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "debate_participants",
    foreignKeys = [
        ForeignKey(entity = DebateEntity::class, parentColumns = ["id"],
            childColumns = ["debate_id"], onDelete = ForeignKey.CASCADE)
    ],
    indices = [Index("debate_id")]
)
data class DebateParticipantEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "debate_id") val debateId: Long,
    @ColumnInfo(name = "model_provider") val modelProvider: String,
    @ColumnInfo(name = "model_id") val modelId: String,
    @ColumnInfo(name = "stance") val stance: String,
    @ColumnInfo(name = "round_number") val roundNumber: Int = 0
)
