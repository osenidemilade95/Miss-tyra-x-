package com.example.data.database

import androidx.room.*
import kotlinx.coroutines.flow.Flow

@Dao
interface BotDao {
    @Query("SELECT * FROM bots ORDER BY isCustom ASC, name ASC")
    fun getAllBots(): Flow<List<BotEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBot(bot: BotEntity)

    @Query("DELETE FROM bots WHERE id = :id")
    suspend fun deleteBotById(id: String)

    @Query("SELECT * FROM bots WHERE id = :id")
    suspend fun getBotById(id: String): BotEntity?
}
