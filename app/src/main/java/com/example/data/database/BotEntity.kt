package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "bots")
data class BotEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val emoji: String,
    val systemPrompt: String,
    val isCustom: Boolean = true,
    val colorHex: String = "#6750A4" // Hex representation for visual card styling
)
