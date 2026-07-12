package com.alloy.chat.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity

@Entity(tableName = "cached_models", primaryKeys = ["model_id", "provider"])
data class CachedModelEntity(
    @ColumnInfo(name = "model_id") val modelId: String,
    @ColumnInfo(name = "provider") val provider: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "is_pinned") val isPinned: Boolean = false,
    @ColumnInfo(name = "is_hidden") val isHidden: Boolean = false,
    @ColumnInfo(name = "context_window") val contextWindow: Int = 4096,
    @ColumnInfo(name = "supports_vision") val supportsVision: Boolean = false,
    @ColumnInfo(name = "service_type") val serviceType: String = "chat",
    @ColumnInfo(name = "input_modalities") val inputModalities: String = "text",
    @ColumnInfo(name = "output_modalities") val outputModalities: String = "text",
    @ColumnInfo(name = "abilities") val abilities: String = "",
    @ColumnInfo(name = "detected_brand") val detectedBrand: String = "",
    @ColumnInfo(name = "last_fetched") val lastFetched: Long = System.currentTimeMillis()
)
