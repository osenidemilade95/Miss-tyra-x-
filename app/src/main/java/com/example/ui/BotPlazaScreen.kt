package com.example.ui

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.database.BotEntity

@Composable
fun BotPlazaScreen(
    bots: List<BotEntity>,
    selectedBotId: String,
    onSelectBot: (String) -> Unit,
    onCreateBot: (name: String, description: String, emoji: String, systemPrompt: String, colorHex: String) -> Unit,
    onDeleteBot: (String) -> Unit,
    onNavigateToChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showCreateForm by remember { mutableStateOf(false) }

    // Custom Bot state values
    var botName by remember { mutableStateOf("") }
    var botDescription by remember { mutableStateOf("") }
    var botPrompt by remember { mutableStateOf("") }
    var selectedEmoji by remember { mutableStateOf("🤖") }
    var selectedColorHex by remember { mutableStateOf("#7C3AED") }

    val emojiList = listOf("🤖", "💅", "💻", "🎮", "🏛️", "🏋️", "🍳", "🔮", "🦖", "👽", "🦄", "🤠")
    val colorPresets = listOf(
        Pair("Purple", "#7C3AED"),
        Pair("Rose", "#E11D48"),
        Pair("Blue", "#2563EB"),
        Pair("Green", "#16A34A"),
        Pair("Amber", "#D97706"),
        Pair("Indigo", "#4F46E5")
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Welcome Header Banner
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Companion Bot Plaza 🤖✨",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Switch between elite AI personalities, or create your perfect customized companion!",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    )
                }
            }
        }

        // Create Bot Button or Expanding Form Card
        item {
            AnimatedVisibility(
                visible = !showCreateForm,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Button(
                    onClick = { showCreateForm = true },
                    modifier = Modifier.fillMaxWidth().testTag("add_bot_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Engineer a Custom Bot Model", fontWeight = FontWeight.Bold)
                }
            }

            AnimatedVisibility(
                visible = showCreateForm,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                ElevatedCard(
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Design Your AI Persona 🧬",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(onClick = { showCreateForm = false }) {
                                Icon(imageVector = Icons.Default.Close, contentDescription = "Close form", tint = MaterialTheme.colorScheme.error)
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Bot name input
                        OutlinedTextField(
                            value = botName,
                            onValueChange = { botName = it },
                            label = { Text("Display Name (e.g. Chef Pierre)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // Brief Slogan input
                        OutlinedTextField(
                            value = botDescription,
                            onValueChange = { botDescription = it },
                            label = { Text("Brief Tagline (e.g. Master Chef of culinary arts)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        // System instruction inputs
                        OutlinedTextField(
                            value = botPrompt,
                            onValueChange = { botPrompt = it },
                            label = { Text("AI Instructions / Specs") },
                            placeholder = { Text("How should this companion talk, act, or think?") },
                            minLines = 3,
                            maxLines = 5,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Emoji Avatar Selector Grid
                        Text(
                            text = "Choose Emoji Avatar:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            emojiList.take(6).forEach { emoji ->
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(if (selectedEmoji == emoji) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                        .border(
                                            width = if (selectedEmoji == emoji) 2.dp else 1.dp,
                                            color = if (selectedEmoji == emoji) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f),
                                            shape = CircleShape
                                        )
                                        .clickable { selectedEmoji = emoji },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = emoji, fontSize = 18.sp)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            emojiList.drop(6).forEach { emoji ->
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(if (selectedEmoji == emoji) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                        .border(
                                            width = if (selectedEmoji == emoji) 2.dp else 1.dp,
                                            color = if (selectedEmoji == emoji) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f),
                                            shape = CircleShape
                                        )
                                        .clickable { selectedEmoji = emoji },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = emoji, fontSize = 18.sp)
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Theme Color Grid Selector
                        Text(
                            text = "Select Avatar Accent Color:",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            colorPresets.forEach { (_, hex) ->
                                val parsedColor = remember(hex) { Color(android.graphics.Color.parseColor(hex)) }
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(parsedColor)
                                        .border(
                                            width = if (selectedColorHex == hex) 2.5.dp else 0.dp,
                                            color = if (selectedColorHex == hex) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                            shape = CircleShape
                                        )
                                        .clickable { selectedColorHex = hex }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(18.dp))

                        // Submit Button
                        Button(
                            onClick = {
                                if (botName.trim().isEmpty()) {
                                    Toast.makeText(context, "Please write a name first!", Toast.LENGTH_SHORT).show()
                                    return@Button
                                }
                                val activePrompt = botPrompt.trim().ifEmpty {
                                    "You are ${botName.trim()}. Talk nicely with the user."
                                }
                                onCreateBot(
                                    botName.trim(),
                                    botDescription.trim().ifEmpty { "A customized bot companion." },
                                    selectedEmoji,
                                    activePrompt,
                                    selectedColorHex
                                )
                                showCreateForm = false
                                // Reset fields
                                botName = ""
                                botDescription = ""
                                botPrompt = ""
                                selectedEmoji = "🤖"
                                selectedColorHex = "#7C3AED"
                                Toast.makeText(context, "Custom Companion Created!", Toast.LENGTH_SHORT).show()
                                onNavigateToChat()
                            },
                            modifier = Modifier.fillMaxWidth().testTag("save_bot_btn"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Spawn Companion Model 🌌", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Bots Section Header
        item {
            Text(
                text = "Available AI Companions",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        // Bots list rendering
        items(bots, key = { it.id }) { bot ->
            val isActive = bot.id == selectedBotId
            val botBgColor = remember(bot.colorHex) {
                try {
                    Color(android.graphics.Color.parseColor(bot.colorHex))
                } catch (e: Exception) {
                    Color(0xFF6750A4)
                }
            }

            OutlinedCard(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.outlinedCardColors(
                    containerColor = if (isActive) botBgColor.copy(alpha = 0.08f) else MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(
                    width = if (isActive) 2.dp else 1.dp,
                    color = if (isActive) botBgColor else Color.Gray.copy(alpha = 0.2f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        onSelectBot(bot.id)
                    }
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Bot Avatar Component
                    BotAvatar(
                        botId = bot.id,
                        emoji = bot.emoji,
                        colorHex = bot.colorHex,
                        size = 50.dp
                    )

                    Spacer(modifier = Modifier.width(14.dp))

                    // Bot Info
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = bot.name,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(6.dp))

                            // Badges: Built-in vs Custom Creator Badge
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (bot.isCustom) MaterialTheme.colorScheme.secondaryContainer else Color.LightGray.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = if (bot.id == "tyrax") "Original Queen 👑" else if (bot.isCustom) "Custom Dev AI" else "System bot",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (bot.isCustom) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = bot.description,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp,
                            maxLines = 3
                        )
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    // Action controllers (Chat vs Delete)
                    Column(horizontalAlignment = Alignment.End) {
                        IconButton(
                            onClick = {
                                onSelectBot(bot.id)
                                onNavigateToChat()
                            },
                            modifier = Modifier.testTag("chat_bot_${bot.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ChatBubbleOutline,
                                contentDescription = "Open chat log",
                                tint = botBgColor
                            )
                        }

                        if (bot.isCustom) {
                            IconButton(
                                onClick = {
                                    onDeleteBot(bot.id)
                                    Toast.makeText(context, "${bot.name} deleted successfully.", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.testTag("delete_bot_${bot.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete custom companion",
                                    tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
