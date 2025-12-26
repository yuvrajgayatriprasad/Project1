package com.example.chatcircuit

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatHistoryDao {
    @Query("SELECT * FROM chat_history ORDER BY timestamp DESC")
    fun getAll(): Flow<List<ChatHistory>>

    @Query("SELECT * FROM chat_history WHERE id = :id")
    suspend fun getChatHistoryById(id: Long): ChatHistory?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(chatHistory: ChatHistory): Long

    @Update
    suspend fun update(chatHistory: ChatHistory)

    @Query("DELETE FROM chat_history WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM chat_history")
    suspend fun deleteAll()
}