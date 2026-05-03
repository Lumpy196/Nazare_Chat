package com.nazare.assistant.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.nazare.assistant.database.entity.RequestLogEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RequestLogDao {

    @Query("SELECT * FROM request_logs ORDER BY timestamp DESC")
    fun getAll(): Flow<List<RequestLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: RequestLogEntity)

    @Query("DELETE FROM request_logs WHERE timestamp < :before")
    suspend fun deleteOlderThan(before: Long)
}
