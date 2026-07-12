package com.alloy.chat.core.database.dao

import androidx.room.*
import com.alloy.chat.core.database.entity.ProviderConfigEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProviderConfigDao {
    @Query("SELECT * FROM provider_configs ORDER BY display_order ASC")
    fun getAll(): Flow<List<ProviderConfigEntity>>

    @Query("SELECT * FROM provider_configs WHERE provider = :provider")
    suspend fun getById(provider: String): ProviderConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(config: ProviderConfigEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(configs: List<ProviderConfigEntity>)

    @Query("UPDATE provider_configs SET is_enabled = :enabled WHERE provider = :provider")
    suspend fun setEnabled(provider: String, enabled: Boolean)
}
