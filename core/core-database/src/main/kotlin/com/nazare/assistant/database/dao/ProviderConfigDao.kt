package com.nazare.assistant.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.nazare.assistant.database.entity.ProviderConfigEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ProviderConfigDao {

    @Query("SELECT * FROM provider_config")
    fun getAll(): Flow<List<ProviderConfigEntity>>

    @Query("SELECT * FROM provider_config WHERE providerId = :providerId")
    suspend fun getById(providerId: String): ProviderConfigEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(config: ProviderConfigEntity)
}
