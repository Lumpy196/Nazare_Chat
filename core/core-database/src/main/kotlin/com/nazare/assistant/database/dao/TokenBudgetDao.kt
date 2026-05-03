package com.nazare.assistant.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.nazare.assistant.database.entity.TokenBudgetEntity

@Dao
interface TokenBudgetDao {

    @Query("SELECT * FROM token_budgets WHERE date = :date")
    suspend fun getByDate(date: String): TokenBudgetEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(budget: TokenBudgetEntity)

    @Query("UPDATE token_budgets SET usedToday = :usedToday WHERE date = :date")
    suspend fun updateUsage(date: String, usedToday: Int)
}
