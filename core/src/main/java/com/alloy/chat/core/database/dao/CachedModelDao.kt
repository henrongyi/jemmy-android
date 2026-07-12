package com.alloy.chat.core.database.dao

import androidx.room.*
import com.alloy.chat.core.database.entity.CachedModelEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CachedModelDao {
    @Query("SELECT * FROM cached_models WHERE provider = :provider AND is_hidden = 0 ORDER BY is_pinned DESC, model_id ASC")
    fun getByProvider(provider: String): Flow<List<CachedModelEntity>>

    @Query("SELECT * FROM cached_models WHERE provider = :provider ORDER BY is_pinned DESC, is_hidden ASC, model_id ASC")
    fun getByProviderAll(provider: String): Flow<List<CachedModelEntity>>

    @Query("SELECT * FROM cached_models WHERE is_hidden = 0 ORDER BY provider ASC, is_pinned DESC, model_id ASC")
    fun getAllVisible(): Flow<List<CachedModelEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(models: List<CachedModelEntity>)

    @Query("UPDATE cached_models SET is_hidden = :hidden WHERE model_id = :modelId AND provider = :provider")
    suspend fun setHidden(modelId: String, provider: String, hidden: Boolean)

    @Query("UPDATE cached_models SET is_pinned = :pinned WHERE model_id = :modelId AND provider = :provider")
    suspend fun setPinned(modelId: String, provider: String, pinned: Boolean)

    @Query(
        """
        UPDATE cached_models
        SET service_type = :serviceType,
            input_modalities = :inputModalities,
            output_modalities = :outputModalities,
            abilities = :abilities,
            supports_vision = :supportsVision
        WHERE model_id = :modelId AND provider = :provider
        """
    )
    suspend fun updateCapabilities(
        modelId: String,
        provider: String,
        serviceType: String,
        inputModalities: String,
        outputModalities: String,
        abilities: String,
        supportsVision: Boolean
    )
}
