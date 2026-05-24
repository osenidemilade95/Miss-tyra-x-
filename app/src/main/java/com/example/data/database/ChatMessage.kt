package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "chat_messages")
data class ChatMessage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val sender: String, // "user" or "tyrax"
    val text: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isPending: Boolean = false,
    val isError: Boolean = false,
    val isVoice: Boolean = false,
    val audioPath: String? = null,
    val durationSecs: Int = 0,
    val imageUri: String? = null,
    val botId: String = "tyrax"
)
