package com.example.ui

import android.Manifest
import android.app.Application
import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.database.ChatMessage
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.net.Uri
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.Dp
import java.text.SimpleDateFormat
import java.util.*

@Composable
fun BotAvatar(
    botId: String,
    emoji: String,
    colorHex: String,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    if (botId == "tyrax") {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(Color(0xFFEADDFF))
                .border(2.dp, Color(0xFFD0BCFF), CircleShape)
        ) {
            androidx.compose.foundation.Image(
                painter = painterResource(id = R.drawable.tyrax_avatar),
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    } else {
        val parsedColor = remember(colorHex) {
            try {
                Color(android.graphics.Color.parseColor(colorHex))
            } catch (e: Exception) {
                Color(0xFF6750A4)
            }
        }
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(parsedColor)
                .border(1.5.dp, Color.White.copy(alpha = 0.6f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = emoji,
                fontSize = (size.value * 0.5f).sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalPermissionsApi::class)
@Composable
fun ChatScreen(
    modifier: Modifier = Modifier,
    viewModel: ChatViewModel = viewModel(
        factory = ChatViewModel.Factory(LocalContext.current.applicationContext as Application)
    )
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Screen State Channels
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val isTyping by viewModel.isTyping.collectAsStateWithLifecycle()
    val inputText by viewModel.inputText.collectAsStateWithLifecycle()

    val bots by viewModel.bots.collectAsStateWithLifecycle()
    val selectedBotId by viewModel.selectedBotId.collectAsStateWithLifecycle()
    val activeBot = remember(bots, selectedBotId) { bots.find { it.id == selectedBotId } }

    // Config Values
    val sassyLevel by viewModel.sassyLevel.collectAsStateWithLifecycle()
    val confidence by viewModel.confidence.collectAsStateWithLifecycle()
    val relationshipStatus by viewModel.relationshipStatus.collectAsStateWithLifecycle()
    val quirks by viewModel.quirks.collectAsStateWithLifecycle()
    val userInterests by viewModel.userInterests.collectAsStateWithLifecycle()
    val activeTopic by viewModel.activeTopic.collectAsStateWithLifecycle()

    // Recording states
    val isRecording by viewModel.isRecording.collectAsStateWithLifecycle()
    var spokenVoiceFallbackText by remember { mutableStateOf("") }
    var showRecordingModal by remember { mutableStateOf(false) }

    // Navigation state
    var currentTab by remember { mutableStateOf("Chats") }

    // TTS state
    var tts by remember { mutableStateOf<android.speech.tts.TextToSpeech?>(null) }
    var speakingMsgId by remember { mutableStateOf<Long?>(null) }

    // Audio Playback states
    var activePlayingMsgId by remember { mutableStateOf<Long?>(null) }
    var mediaPlayer by remember { mutableStateOf<android.media.MediaPlayer?>(null) }

    // UI Trigger dialogs
    var showProfileDialog by remember { mutableStateOf(false) }
    var showMenuDropdown by remember { mutableStateOf(false) }

    val lazyListState = rememberLazyListState()

    // Text To Speech initialization
    LaunchedEffect(Unit) {
        tts = android.speech.tts.TextToSpeech(context) { status ->
            if (status == android.speech.tts.TextToSpeech.SUCCESS) {
                tts?.language = Locale.getDefault()
                // Safely config dynamic female speech qualities
                val femaleVoice = tts?.voices?.find { it.name.contains("female", ignoreCase = true) }
                if (femaleVoice != null) {
                    try {
                        tts?.voice = femaleVoice
                        tts?.setPitch(1.3f) // energetic pitch
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            tts?.stop()
            tts?.shutdown()
            mediaPlayer?.stop()
            mediaPlayer?.release()
        }
    }

    // Auto Scroll on message updates
    LaunchedEffect(messages.size, isTyping) {
        if (messages.isNotEmpty()) {
            lazyListState.animateScrollToItem(messages.size - 1)
        }
    }

    // Permission check for Audio recording
    val recordAudioPermission = rememberPermissionState(permission = Manifest.permission.RECORD_AUDIO)

    // Palette Colors matches "Professional Polish" lavender accent specs
    val chatBackground = Color(0xFFFEF7FF)
    val headerBackground = Color(0xFFF3EDF7)
    val textPrimary = Color(0xFF1D1B20)
    val textSecondary = Color(0xFF49454F)
    val cardUserBg = Color(0xFFD0BCFF)
    val cardTyraxBg = Color(0xFFF3EDF7)
    val bubbleErrorBg = Color(0xFFFADBD8)
    val inputBorderColor = Color(0xFFCAC4D0)
    val brandPurple = Color(0xFF6750A4)

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = headerBackground,
                    titleContentColor = textPrimary
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clickable { showProfileDialog = true }
                            .padding(vertical = 4.dp)
                    ) {
                        BotAvatar(
                            botId = activeBot?.id ?: "tyrax",
                            emoji = activeBot?.emoji ?: "💅",
                            colorHex = activeBot?.colorHex ?: "#E11D48",
                            size = 40.dp
                        )

                        Spacer(modifier = Modifier.width(12.dp))

                        Column {
                            Text(
                                text = activeBot?.name ?: "Miss TyraX",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = textPrimary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF22C55E))
                                )
                                Text(
                                    text = if (isTyping) {
                                        if (selectedBotId == "tyrax") "typing sasses..." else "typing..."
                                    } else if (selectedBotId == "tyrax" && activeTopic != "No topic / Casual chat") {
                                        "talking $activeTopic"
                                    } else {
                                        "Active now"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 140.dp)
                                )
                            }
                        }
                    }
                },
                actions = {
                    if (currentTab == "Chats") {
                        if (selectedBotId == "tyrax") {
                            IconButton(
                                onClick = {
                                    viewModel.sendSuggestedMessage("Pick a topic for us right now! 🙄💅")
                                    Toast.makeText(context, "Topic prompt suggestion sent!", Toast.LENGTH_SHORT).show()
                                }
                            ) {
                                Icon(imageVector = Icons.Default.Topic, contentDescription = "Trigger topic", tint = brandPurple)
                            }
                        }

                        Box {
                            IconButton(
                                onClick = { showMenuDropdown = true },
                                modifier = Modifier.testTag("menu_btn")
                            ) {
                                Icon(imageVector = Icons.Default.MoreVert, contentDescription = "Options", tint = textPrimary)
                            }
                            DropdownMenu(
                                expanded = showMenuDropdown,
                                onDismissRequest = { showMenuDropdown = false },
                                modifier = Modifier.background(headerBackground)
                            ) {
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Outlined.Info, contentDescription = null, tint = textPrimary) },
                                    text = { Text("About " + (activeBot?.name ?: "Miss TyraX"), color = textPrimary) },
                                    onClick = {
                                        showMenuDropdown = false
                                        showProfileDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    leadingIcon = { Icon(Icons.Outlined.Delete, contentDescription = null, tint = textPrimary) },
                                    text = { Text("Clear Conversation", color = textPrimary) },
                                    onClick = {
                                        showMenuDropdown = false
                                        viewModel.clearChatForCurrentBot()
                                        Toast.makeText(context, "Convo cleared!", Toast.LENGTH_SHORT).show()
                                    }
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(chatBackground)
        ) {

            // Dynamic view based on Bottom Nav navigation state
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (currentTab) {
                    "Home" -> {
                        // Hub / Explore tab containing trending topics
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            // TyraX Interactive Hub Header Card
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = Color(0xFFF3EDF7),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(20.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(80.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFEADDFF))
                                            .border(1.5.dp, Color(0xFFD0BCFF), CircleShape)
                                    ) {
                                        androidx.compose.foundation.Image(
                                            painter = painterResource(id = R.drawable.tyrax_avatar),
                                            contentDescription = "Avatar icon",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Miss TyraX's Hub",
                                        fontSize = 20.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = textPrimary
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Current Persona: ${sassyLevel} • ${confidence}",
                                        fontSize = 12.sp,
                                        color = brandPurple,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Active Topic: ${activeTopic}",
                                        fontSize = 12.sp,
                                        color = textSecondary,
                                        fontWeight = FontWeight.Medium
                                    )
                                    if (userInterests.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        SuggestionChip(
                                            onClick = {},
                                            label = { Text("My Interests: $userInterests", fontSize = 11.sp) }
                                        )
                                    }
                                }
                            }

                            // Trending Convo Topics Header
                            Text(
                                text = "🔥 Pick a Topic to Discuss",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary,
                                modifier = Modifier.align(Alignment.Start)
                            )

                            // Dynamic Topic Selection list
                            val topicsList = listOf(
                                Triple("TikTok Gossip 🍿", "Get her hot opinions about pop star breakdowns, beauty drama, and influencer cancellations! \nSass levels: MAX.", "Let's talk about the TikTok gossip! What's your takes on influencers? 🙄"),
                                Triple("Pelumi's Secrets 💘", "Uncover mysterious secrets and romance rumors. Mentioning him sets off her ultimate blushing gush mode instantly!", "What's the tea with Pelumi x? Are you actually obsessed? 😍💍"),
                                Triple("Coding vs. Sassy Fashion 💻👗", "Savage girl logic vs tech nerdy coders. Let her rate your style or tease your computer habits!", "Computer geeks or high fashion? Honestly, tell me your takes on coding vs dress codes! 💅"),
                                Triple("Ask Me Anything 🙄💅", "Normal conversation. Perfect for asking her questions with customized cheeky answers.", "Tell me some truth about how stunning you are!")
                            )

                            topicsList.forEach { (topicTitle, desc, firstMessagePrompt) ->
                                Card(
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (activeTopic == topicTitle) Color(0xFFD0BCFF) else Color(0xFFF3EDF7)
                                    ),
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable {
                                            viewModel.updateActiveTopic(topicTitle)
                                            viewModel.sendSuggestedMessage(firstMessagePrompt)
                                            currentTab = "Chats"
                                            Toast
                                                .makeText(
                                                    context,
                                                    "Set topic to '$topicTitle' and sent starter conversation!",
                                                    Toast.LENGTH_SHORT
                                                )
                                                .show()
                                        }
                                ) {
                                    Column(modifier = Modifier.padding(16.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = topicTitle,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                                color = textPrimary
                                            )
                                            if (activeTopic == topicTitle) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = "Active topic indicator",
                                                    tint = brandPurple,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = desc,
                                            fontSize = 12.sp,
                                            color = textSecondary,
                                            lineHeight = 16.sp
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                        }
                    }

                    "Chats" -> {
                        // The Primary Message List Screen View
                         if (messages.isEmpty() && !isTyping) {
                            val activeBotSafe = activeBot
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(24.dp),
                                    color = Color(0xFFF3EDF7),
                                    modifier = Modifier
                                        .widthIn(max = 400.dp)
                                        .padding(16.dp)
                                ) {
                                    Column(
                                        modifier = Modifier.padding(28.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        BotAvatar(
                                            botId = activeBotSafe?.id ?: "tyrax",
                                            emoji = activeBotSafe?.emoji ?: "💅",
                                            colorHex = activeBotSafe?.colorHex ?: "#E11D48",
                                            size = 96.dp
                                        )
                                        Spacer(modifier = Modifier.height(16.dp))
                                        Text(
                                            text = activeBotSafe?.name ?: "Miss TyraX 💅",
                                            fontSize = 24.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = textPrimary
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = if (activeBotSafe == null || activeBotSafe.id == "tyrax") {
                                                "Embodying:\n💅 Sass: $sassyLevel\n👑 Confidence: $confidence\n💓 Heart: $relationshipStatus\n\nSend a direct voice note or text message to start!"
                                            } else {
                                                "${activeBotSafe.description}\n\nAsk me anything! I am fully synchronized and responsive."
                                            },
                                            fontSize = 14.sp,
                                            textAlign = TextAlign.Center,
                                            color = textSecondary,
                                            lineHeight = 22.sp
                                        )
                                    }
                                }
                            }
                        } else {
                            LazyColumn(
                                state = lazyListState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(messages, key = { it.id }) { msg ->
                                    val isUser = msg.sender == "user"
                                    val timeText = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(msg.timestamp))

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 1.dp),
                                        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                                    ) {
                                        if (!isUser) {
                                            BotAvatar(
                                                botId = activeBot?.id ?: "tyrax",
                                                emoji = activeBot?.emoji ?: "💅",
                                                colorHex = activeBot?.colorHex ?: "#E11D48",
                                                size = 34.dp,
                                                modifier = Modifier
                                                    .align(Alignment.Top)
                                                    .clickable { showProfileDialog = true }
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                        }

                                        Column(horizontalAlignment = if (isUser) Alignment.End else Alignment.Start) {
                                            Surface(
                                                color = if (isUser) cardUserBg else if (msg.isError) bubbleErrorBg else cardTyraxBg,
                                                shape = RoundedCornerShape(
                                                    topStart = if (isUser) 16.dp else 0.dp,
                                                    topEnd = if (isUser) 0.dp else 16.dp,
                                                    bottomStart = 16.dp,
                                                    bottomEnd = 16.dp
                                                ),
                                                tonalElevation = 1.dp,
                                                modifier = Modifier.widthIn(max = 290.dp)
                                            ) {
                                                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                                    // Typing response
                                                    if (msg.isPending) {
                                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                                            CircularProgressIndicator(
                                                                modifier = Modifier.size(12.dp),
                                                                strokeWidth = 1.5.dp,
                                                                color = brandPurple
                                                            )
                                                            Spacer(modifier = Modifier.width(8.dp))
                                                            Text(
                                                                text = "typing...",
                                                                fontSize = 13.sp,
                                                                color = textSecondary
                                                            )
                                                        }
                                                    } else if (msg.isVoice) {
                                                        // Highly polished Voice note Player View
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            modifier = Modifier.padding(vertical = 4.dp)
                                                        ) {
                                                            IconButton(
                                                                onClick = {
                                                                    if (activePlayingMsgId == msg.id) {
                                                                        mediaPlayer?.pause()
                                                                        activePlayingMsgId = null
                                                                    } else {
                                                                        // Real file Playback trigger
                                                                        try {
                                                                            mediaPlayer?.stop()
                                                                            mediaPlayer?.release()
                                                                            mediaPlayer = null
                                                                        } catch (e: Exception) {}

                                                                        if (msg.audioPath != null) {
                                                                            mediaPlayer = android.media.MediaPlayer().apply {
                                                                                setDataSource(msg.audioPath)
                                                                                prepare()
                                                                                start()
                                                                                setOnCompletionListener {
                                                                                    activePlayingMsgId = null
                                                                                }
                                                                            }
                                                                            activePlayingMsgId = msg.id
                                                                        } else {
                                                                            // Fallback simulator for mock values if file isn't found
                                                                            activePlayingMsgId = msg.id
                                                                            coroutineScope.launch {
                                                                                delay((msg.durationSecs * 1000).toLong())
                                                                                if (activePlayingMsgId == msg.id) {
                                                                                    activePlayingMsgId = null
                                                                                }
                                                                            }
                                                                        }
                                                                    }
                                                                },
                                                                modifier = Modifier.size(36.dp)
                                                            ) {
                                                                Icon(
                                                                    imageVector = if (activePlayingMsgId == msg.id) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                                    contentDescription = "Play/pause button",
                                                                    tint = brandPurple
                                                                )
                                                            }
                                                            Spacer(modifier = Modifier.width(6.dp))

                                                            // Decorative waveform amplitude
                                                            VoiceWaveformVisual(
                                                                isPlaying = activePlayingMsgId == msg.id,
                                                                modifier = Modifier
                                                                    .width(110.dp)
                                                                    .height(24.dp)
                                                            )

                                                            Spacer(modifier = Modifier.width(8.dp))
                                                            Text(
                                                                text = "0:${msg.durationSecs.toString().padStart(2, '0')}",
                                                                fontSize = 11.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = textSecondary
                                                            )
                                                        }
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                        // Audio raw transcripts
                                                        Text(
                                                            text = msg.text,
                                                            fontSize = 12.sp,
                                                            color = textSecondary.copy(alpha = 0.8f)
                                                        )
                                                    } else {
                                                        // Traditional Msg with optional Picture
                                                        if (msg.imageUri != null) {
                                                            coil.compose.AsyncImage(
                                                                model = msg.imageUri,
                                                                contentDescription = "User sent image",
                                                                contentScale = ContentScale.Crop,
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .heightIn(max = 240.dp)
                                                                    .clip(RoundedCornerShape(8.dp))
                                                                    .testTag("chat_image_${msg.id}")
                                                            )
                                                            if (msg.text.isNotEmpty()) {
                                                                Spacer(modifier = Modifier.height(6.dp))
                                                                Text(
                                                                    text = msg.text,
                                                                    color = textPrimary,
                                                                    fontSize = 14.sp,
                                                                    lineHeight = 20.sp
                                                                )
                                                            }
                                                        } else {
                                                            Text(
                                                                text = msg.text,
                                                                color = textPrimary,
                                                                fontSize = 14.sp,
                                                                lineHeight = 20.sp
                                                            )
                                                        }
                                                    }

                                                    Spacer(modifier = Modifier.height(6.dp))
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.End,
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Text(
                                                            text = timeText,
                                                            fontSize = 9.sp,
                                                            color = textSecondary.copy(alpha = 0.8f)
                                                        )
                                                        if (isUser) {
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Icon(
                                                                imageVector = Icons.Default.DoneAll,
                                                                contentDescription = null,
                                                                tint = brandPurple,
                                                                modifier = Modifier.size(13.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            // Text to Speech playback action on model replies
                                            if (!isUser && !msg.isPending && !msg.isVoice) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier
                                                        .clickable {
                                                            if (speakingMsgId == msg.id) {
                                                                tts?.stop()
                                                                speakingMsgId = null
                                                            } else {
                                                                tts?.speak(
                                                                    msg.text,
                                                                    android.speech.tts.TextToSpeech.QUEUE_FLUSH,
                                                                    null,
                                                                    "TTS_MSG"
                                                                )
                                                                speakingMsgId = msg.id
                                                            }
                                                        }
                                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (speakingMsgId == msg.id) Icons.Default.VolumeUp else Icons.Default.VolumeMute,
                                                        contentDescription = "Speak response",
                                                        tint = brandPurple,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = if (speakingMsgId == msg.id) "Speaking..." else "Listen response",
                                                        fontSize = 10.sp,
                                                        color = brandPurple,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    "Settings" -> {
                        // Exquisite 💅 Persona Creator Tab View
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                text = "💅 Modify Her Persona Traits",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                color = textPrimary
                            )

                            // 1. Sassy Level selector
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = headerBackground),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "Sassy Level",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = brandPurple
                                    )
                                    Text(
                                        text = "Define how sarcastic and cheeky she replies to you.",
                                        fontSize = 11.sp,
                                        color = textSecondary
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    val levels = listOf("Mild Sassy", "Very Sassy", "Total Savage Queen 💅")
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        levels.forEach { level ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (sassyLevel == level) Color(0xFFD0BCFF) else Color.Transparent)
                                                    .clickable { viewModel.updateSassyLevel(level) }
                                                    .padding(10.dp)
                                            ) {
                                                RadioButton(
                                                    selected = sassyLevel == level,
                                                    onClick = { viewModel.updateSassyLevel(level) },
                                                    colors = RadioButtonDefaults.colors(selectedColor = brandPurple)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(text = level, color = textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                            }
                                        }
                                    }
                                }
                            }

                            // 2. Confidence Selection
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = headerBackground),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "Confidence Traits",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = brandPurple
                                    )
                                    Text(
                                        text = "Specify her self-esteem and ego habits.",
                                        fontSize = 11.sp,
                                        color = textSecondary
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    val confideOptions = listOf("Shy Cute Girl", "Empowered Queen", "Unapologetically Cocky 👑")
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        confideOptions.forEach { option ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (confidence == option) Color(0xFFD0BCFF) else Color.Transparent)
                                                    .clickable { viewModel.updateConfidence(option) }
                                                    .padding(10.dp)
                                            ) {
                                                RadioButton(
                                                    selected = confidence == option,
                                                    onClick = { viewModel.updateConfidence(option) },
                                                    colors = RadioButtonDefaults.colors(selectedColor = brandPurple)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(text = option, color = textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                            }
                                        }
                                    }
                                }
                            }

                            // 3. Heart & Relationship Status
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = headerBackground),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "Relationship Status",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = brandPurple
                                    )
                                    Text(
                                        text = "Setting 'Obsessed with Pelumi' makes her soft or protective when Pelumi x is mentioned!",
                                        fontSize = 11.sp,
                                        color = textSecondary
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    val relations = listOf("Single & Free", "Completely Hates Flirting", "Deeply obsessed with Pelumi x 😍💍")
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        relations.forEach { status ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .background(if (relationshipStatus == status) Color(0xFFD0BCFF) else Color.Transparent)
                                                    .clickable { viewModel.updateRelationshipStatus(status) }
                                                    .padding(10.dp)
                                            ) {
                                                RadioButton(
                                                    selected = relationshipStatus == status,
                                                    onClick = { viewModel.updateRelationshipStatus(status) },
                                                    colors = RadioButtonDefaults.colors(selectedColor = brandPurple)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(text = status, color = textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                                            }
                                        }
                                    }
                                }
                            }

                            // 4. Character Quirks and Speech Habits
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = headerBackground),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "Sassy Quirks & Mannerisms",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = brandPurple
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    TextField(
                                        value = quirks,
                                        onValueChange = { viewModel.updateQuirks(it) },
                                        placeholder = { Text("Define text habits e.g., says bro, ends with trailing dots...") },
                                        colors = TextFieldDefaults.colors(
                                            focusedContainerColor = chatBackground,
                                            unfocusedContainerColor = chatBackground,
                                            cursorColor = brandPurple
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            // 5. User Interests Gatherer
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = headerBackground),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Text(
                                        text = "Tell Her Your Interests",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = brandPurple
                                    )
                                    Text(
                                        text = "The chatbot gathers these interests and subtly incorporates them into her messaging topics!",
                                        fontSize = 11.sp,
                                        color = textSecondary
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    TextField(
                                        value = userInterests,
                                        onValueChange = { viewModel.updateUserInterests(it) },
                                        placeholder = { Text("e.g. fashion design, shopping, synth music...") },
                                        colors = TextFieldDefaults.colors(
                                            focusedContainerColor = chatBackground,
                                            unfocusedContainerColor = chatBackground,
                                            cursorColor = brandPurple
                                        ),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(20.dp))
                        }
                    }
                    "Models" -> {
                        BotPlazaScreen(
                            bots = bots,
                            selectedBotId = selectedBotId,
                            onSelectBot = { botId ->
                                viewModel.selectBot(botId)
                                Toast.makeText(context, "Activated selected companion!", Toast.LENGTH_SHORT).show()
                            },
                            onCreateBot = { name, desc, emoji, prompt, colorHex ->
                                viewModel.createCustomBot(name, desc, emoji, prompt, colorHex)
                            },
                            onDeleteBot = { botId ->
                                viewModel.deleteBot(botId)
                            },
                            onNavigateToChat = {
                                currentTab = "Chats"
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }

            // Quick suggestion chips only on Chats view
            if (currentTab == "Chats" && messages.isNotEmpty()) {
                val currentSuggestions = when (activeTopic) {
                    "TikTok Gossip 🍿" -> listOf("Who got cancelled today? 😂", "Tell me the gossip! 🙄")
                    "Pelumi's Secrets 💘" -> listOf("Do you actually love Pelumi x? 😍💍", "Tell me Pelumi's secret! 🤫")
                    "Coding vs. Sassy Fashion 💻👗" -> listOf("Rate my coder outfit! 🙄👗", "Are coders actually boring?")
                    else -> listOf("Who is Pelumi x? 😍", "Give me some attitude! 🙄", "You are gorgeous 💅")
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .padding(horizontal = 14.dp)
                ) {
                    currentSuggestions.forEach { text ->
                        SuggestionChip(
                            onClick = { viewModel.sendSuggestedMessage(text) },
                            label = { Text(text, color = textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium) },
                            colors = SuggestionChipDefaults.suggestionChipColors(
                                containerColor = Color(0xFFF3EDF7)
                            ),
                            border = SuggestionChipDefaults.suggestionChipBorder(
                                enabled = true,
                                borderColor = inputBorderColor,
                                borderWidth = 0.5.dp
                            )
                        )
                    }
                }
            }

            // Bottom Input Layout Controls - Dynamic for Chats
            if (currentTab == "Chats") {
                val selectedImageUri by viewModel.selectedImageUri.collectAsStateWithLifecycle()
                val selectImageLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.GetContent()
                ) { uri ->
                    if (uri != null) {
                        viewModel.selectImage(context, uri.toString())
                    }
                }

                Surface(
                    color = chatBackground,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Image attachment preview panel
                        if (selectedImageUri != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 6.dp)
                                    .background(Color(0xFFF3EDF7), RoundedCornerShape(12.dp))
                                    .padding(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(60.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                ) {
                                    coil.compose.AsyncImage(
                                        model = selectedImageUri,
                                        contentDescription = "Selected Pre-send preview",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Text(
                                    text = "Ready to send picture... 📸",
                                    fontSize = 13.sp,
                                    color = textSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { viewModel.selectImage(context, null) },
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Cancel selected image",
                                        tint = Color.Red,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            // Play/Microphone button for recording voice notes
                            IconButton(
                                onClick = {
                                    if (recordAudioPermission.status.isGranted) {
                                        spokenVoiceFallbackText = ""
                                        showRecordingModal = true
                                        viewModel.startRecording(context)
                                    } else {
                                        recordAudioPermission.launchPermissionRequest()
                                    }
                                },
                                modifier = Modifier.testTag("record_audio_nav")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "Record Voice Note",
                                    tint = if (isRecording) Color.Red else brandPurple,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            // Gallery icon button to attach images
                            IconButton(
                                onClick = { selectImageLauncher.launch("image/*") },
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("gallery_attachment_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Image,
                                    contentDescription = "Attach Image",
                                    tint = brandPurple,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            TextField(
                                value = inputText,
                                onValueChange = { viewModel.onInputTextChanged(it) },
                                placeholder = { Text("Message Miss TyraX...", color = textSecondary, fontSize = 14.sp) },
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color(0xFFF3EDF7),
                                    unfocusedContainerColor = Color(0xFFF3EDF7),
                                    focusedTextColor = textPrimary,
                                    unfocusedTextColor = textPrimary,
                                    cursorColor = brandPurple,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                ),
                                shape = RoundedCornerShape(24.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("message_input")
                                    .border(1.dp, inputBorderColor, RoundedCornerShape(24.dp))
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            IconButton(
                                onClick = { viewModel.sendMessage() },
                                enabled = inputText.trim().isNotEmpty() || selectedImageUri != null,
                                colors = IconButtonDefaults.iconButtonColors(
                                    containerColor = brandPurple,
                                    contentColor = Color.White,
                                    disabledContainerColor = Color(0xFFEADDFF),
                                    disabledContentColor = textSecondary
                                ),
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .testTag("send_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Send,
                                    contentDescription = "Send",
                                    tint = if (inputText.trim().isNotEmpty() || selectedImageUri != null) Color.White else textSecondary.copy(alpha = 0.5f),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Centralized Bottom Tab Navigation system
            HorizontalDivider(color = Color(0xFFE6E0E9), thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(chatBackground)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Home Explore tab
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .alpha(if (currentTab == "Home") 1f else 0.5f)
                        .clickable { currentTab = "Home" }
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                ) {
                    Text("🏠", fontSize = 18.sp)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text("Topics Hub", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = textSecondary)
                }

                // Messages Chat Tab
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .alpha(if (currentTab == "Chats") 1f else 0.5f)
                        .clickable { currentTab = "Chats" }
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                ) {
                    Text("💬", fontSize = 18.sp)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text("Chat Room", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (currentTab == "Chats") brandPurple else textSecondary)
                }

                // Models Bot Directory Tab
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .alpha(if (currentTab == "Models") 1f else 0.5f)
                        .clickable { currentTab = "Models" }
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                ) {
                    Text("🤖", fontSize = 18.sp)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text("Bot Plaza", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (currentTab == "Models") brandPurple else textSecondary)
                }

                // Settings Persona Creator Tab
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .alpha(if (currentTab == "Settings") 1f else 0.5f)
                        .clickable { currentTab = "Settings" }
                        .padding(horizontal = 14.dp, vertical = 2.dp)
                ) {
                    Text("💅", fontSize = 18.sp)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text("Persona Creator", fontSize = 10.sp, fontWeight = FontWeight.Medium, color = textSecondary)
                }
            }
        }
    }

    // Voice Recorder Modal UI Popup Controls
    if (showRecordingModal) {
        Dialog(onDismissRequest = {
            viewModel.stopRecording(context, spokenVoiceFallbackText)
            showRecordingModal = false
        }) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = headerBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "🎙️ Recording Voice Note...",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.Red
                    )

                    // A beautiful custom pulsating waveform Canvas to demonstrate capture intensity
                    PulsingWaveformVisual(modifier = Modifier.size(150.dp, 80.dp))

                    Text(
                        text = "She is listening in real time! Standard hardware audio recording is active.",
                        fontSize = 12.sp,
                        color = textSecondary,
                        textAlign = TextAlign.Center
                    )

                    // Speech transcription simulator typing space for accessibility
                    TextField(
                        value = spokenVoiceFallbackText,
                        onValueChange = { spokenVoiceFallbackText = it },
                        placeholder = { Text("What are you saying? (TTS transcript)", fontSize = 13.sp) },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = chatBackground,
                            unfocusedContainerColor = chatBackground,
                            cursorColor = brandPurple
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            viewModel.stopRecording(context, spokenVoiceFallbackText)
                            showRecordingModal = false
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = brandPurple),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Finish Convo Note 💅")
                    }
                }
            }
        }
    }

    // Queen Profile Dialouge
    if (showProfileDialog) {
        val activeBotSafe = activeBot
        Dialog(onDismissRequest = { showProfileDialog = false }) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = headerBackground,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    BotAvatar(
                        botId = activeBotSafe?.id ?: "tyrax",
                        emoji = activeBotSafe?.emoji ?: "💅",
                        colorHex = activeBotSafe?.colorHex ?: "#E11D48",
                        size = 130.dp
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = activeBotSafe?.name ?: "Miss TyraX 💅",
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        color = textPrimary
                    )

                    Text(
                        text = if (activeBotSafe == null || activeBotSafe.id == "tyrax") {
                            "Active Persona Custom Settings Profile"
                        } else {
                            if (activeBotSafe.isCustom) "Custom Companion Bot" else "System Intelligent Companion"
                        },
                        fontSize = 12.sp,
                        color = brandPurple,
                        fontWeight = FontWeight.SemiBold
                    )

                    HorizontalDivider(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                        color = Color(0xFFD0BCFF)
                    )

                    if (activeBotSafe == null || activeBotSafe.id == "tyrax") {
                        Text(
                            text = "Current Traits Configured:",
                            fontSize = 12.sp,
                            color = textSecondary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.Start)
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Column(
                            modifier = Modifier.align(Alignment.Start),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(text = "• Sass Level: $sassyLevel", fontSize = 13.sp, color = textPrimary)
                            Text(text = "• Confidence: $confidence", fontSize = 13.sp, color = textPrimary)
                            Text(text = "• Heart State: $relationshipStatus", fontSize = 13.sp, color = textPrimary)
                            Text(text = "• Habits/Quirks: $quirks", fontSize = 13.sp, color = textPrimary)
                        }
                    } else {
                        Text(
                            text = "Biography & Specs:",
                            fontSize = 12.sp,
                            color = textSecondary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.align(Alignment.Start)
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = activeBotSafe.description,
                            fontSize = 13.sp,
                            color = textPrimary,
                            modifier = Modifier.align(Alignment.Start)
                        )

                        if (activeBotSafe.systemPrompt.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "System Directive / Persona Specs:",
                                fontSize = 11.sp,
                                color = textSecondary,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.align(Alignment.Start)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.White.copy(alpha = 0.5f),
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            ) {
                                Text(
                                    text = activeBotSafe.systemPrompt,
                                    fontSize = 11.sp,
                                    color = textSecondary,
                                    modifier = Modifier.padding(8.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = { showProfileDialog = false },
                        colors = ButtonDefaults.buttonColors(containerColor = brandPurple),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Awesome!", color = Color.White)
                    }
                }
            }
        }
    }
}

// Waveform graphics helper with clean animations
@Composable
fun VoiceWaveformVisual(isPlaying: Boolean, modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "waveform")

    val pulse1 by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "amplitude1"
    )

    val pulse2 by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "amplitude2"
    )

    val pulse3 by infiniteTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "amplitude3"
    )

    Canvas(modifier = modifier) {
        val width = size.width
        val height = size.height
        val barCount = 14
        val gap = 6.dp.toPx()
        val barWidth = (width - (gap * (barCount - 1))) / barCount

        for (i in 0 until barCount) {
            val scale = if (isPlaying) {
                when (i % 3) {
                    0 -> pulse1
                    1 -> pulse2
                    else -> pulse3
                }
            } else {
                0.2f
            }

            val barHeight = height * scale
            val x = i * (barWidth + gap)
            val y = (height - barHeight) / 2f

            drawRoundRect(
                color = Color(0xFF6750A4),
                topLeft = androidx.compose.ui.geometry.Offset(x, y),
                size = androidx.compose.ui.geometry.Size(barWidth, barHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(barWidth / 2f, barWidth / 2f)
            )
        }
    }
}

// Full Pulsing Waveform visualizer drawing canvas
@Composable
fun PulsingWaveformVisual(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulsing")
    val radiusPulse by infiniteTransition.animateFloat(
        initialValue = 10.dp.value,
        targetValue = 40.dp.value,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "radius"
    )

    Canvas(modifier = modifier) {
        val centerX = size.width / 2f
        val centerY = size.height / 2f

        // Draw multiple nested glowing circles
        drawCircle(
            color = Color(0xFF6750A4).copy(alpha = 0.15f),
            radius = radiusPulse * 2f,
            center = androidx.compose.ui.geometry.Offset(centerX, centerY)
        )

        drawCircle(
            color = Color(0xFF6750A4).copy(alpha = 0.3f),
            radius = radiusPulse,
            center = androidx.compose.ui.geometry.Offset(centerX, centerY)
        )

        drawCircle(
            color = Color(0xFF22C55E),
            radius = 12.dp.toPx(),
            center = androidx.compose.ui.geometry.Offset(centerX, centerY)
        )
    }
}
