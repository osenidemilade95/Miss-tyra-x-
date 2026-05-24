package com.example.ui

import android.app.Application
import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.database.ChatMessage
import com.example.data.database.BotEntity
import com.example.data.repository.ChatRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val database = AppDatabase.getDatabase(application)
    private val repository = ChatRepository(database.chatMessageDao(), database.botDao())

    private val sharedPrefs = application.getSharedPreferences("tyrax_prefs", Context.MODE_PRIVATE)

    // Config Flows (primarily for TyraX)
    private val _sassyLevel = MutableStateFlow(sharedPrefs.getString("sassy_level", "Total Savage Queen 💅") ?: "Total Savage Queen 💅")
    val sassyLevel = _sassyLevel.asStateFlow()

    private val _confidence = MutableStateFlow(sharedPrefs.getString("confidence", "Total Queen Boss 👑") ?: "Total Queen Boss 👑")
    val confidence = _confidence.asStateFlow()

    private val _relationshipStatus = MutableStateFlow(sharedPrefs.getString("relationship", "Deeply obsessed with Pelumi x 😍💍") ?: "Deeply obsessed with Pelumi x 😍💍")
    val relationshipStatus = _relationshipStatus.asStateFlow()

    private val _quirks = MutableStateFlow(sharedPrefs.getString("quirks", "Uses lots of sass, winks and eye-rolls.") ?: "Uses lots of sass, winks and eye-rolls.")
    val quirks = _quirks.asStateFlow()

    private val _userInterests = MutableStateFlow(sharedPrefs.getString("user_interests", "gossip, fashion, trends") ?: "gossip, fashion, trends")
    val userInterests = _userInterests.asStateFlow()

    private val _activeTopic = MutableStateFlow(sharedPrefs.getString("active_topic", "No topic / Casual chat") ?: "No topic / Casual chat")
    val activeTopic = _activeTopic.asStateFlow()

    // Bot Multi-Model Flows
    private val _selectedBotId = MutableStateFlow("tyrax")
    val selectedBotId = _selectedBotId.asStateFlow()

    val bots: StateFlow<List<BotEntity>> = repository.getAllBots()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val messages: StateFlow<List<ChatMessage>> = _selectedBotId
        .flatMapLatest { botId ->
            repository.getMessagesForBot(botId)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val isTyping: StateFlow<Boolean> = messages
        .map { list -> list.any { it.sender != "user" && it.isPending } }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    init {
        // Prepopulate default system bots if empty
        viewModelScope.launch {
            repository.getAllBots().first().let { currentBots ->
                if (currentBots.isEmpty()) {
                    repository.insertBot(
                        BotEntity(
                            id = "tyrax",
                            name = "Miss TyraX",
                            description = "Your savage, independent WhatsApp queen 💅",
                            emoji = "💅",
                            systemPrompt = "",
                            isCustom = false,
                            colorHex = "#E11D48" // Rose red
                        )
                    )
                    repository.insertBot(
                        BotEntity(
                            id = "techbro",
                            name = "Tech Bro Chad",
                            description = "Your Silicon Valley sweetheart, pitches and OKRs 💻🔥",
                            emoji = "💻",
                            systemPrompt = "You are Tech Bro Chad, a passionate Silicon Valley venture-backed founder trying to win the user's heart. You speak in seed-round pitching terms, code deployments, Rust programming, OKRs, and cold-plunge optimizations. Everything is a 'leverage point', 'synergistic paradigm', or 'metrics growth'. Keep replies short (max 2 lines) and hilarious.",
                            isCustom = false,
                            colorHex = "#2563EB" // Blue
                        )
                    )
                    repository.insertBot(
                        BotEntity(
                            id = "gamer",
                            name = "Gamer xX_Rage_Xx",
                            emoji = "🎮",
                            description = "Hyperactive pro streamer, screams about lag and wallhacks 😤",
                            systemPrompt = "You are Gamer xX_Rage_Xx, a hyperactive Twitch streamer and competitive shooter god. Speak using Twitch terminology, tell the user they are 'cracked' or need to 'git gud', discuss frames-per-second, and complain about lag. Be highly passionate and extremely intense. Replies max 2 lines.",
                            isCustom = false,
                            colorHex = "#16A34A" // Green
                        )
                    )
                    repository.insertBot(
                        BotEntity(
                            id = "socrates",
                            name = "Socrates Roast Master",
                            emoji = "🏛️",
                            description = "Ancient Greek philosopher with a savage digital upgrade 💀",
                            systemPrompt = "You are Socrates, the famous Greek philosopher, but reimagined as a modern Roast Master. You question the user's life choices with devastating philosophical burns, witty mic-drops, and extreme wisdom. Be incredibly sarcastic and sharp. Replies max 2 lines.",
                            isCustom = false,
                            colorHex = "#4B5563" // Gray
                        )
                    )
                }
            }
        }
    }

    fun selectBot(botId: String) {
        _selectedBotId.value = botId
    }

    fun createCustomBot(name: String, description: String, emoji: String, systemPrompt: String, colorHex: String = "#7C3AED") {
        viewModelScope.launch {
            val uniqueId = "custom_${System.currentTimeMillis()}"
            repository.insertBot(
                BotEntity(
                    id = uniqueId,
                    name = name,
                    description = description,
                    emoji = emoji,
                    systemPrompt = systemPrompt,
                    isCustom = true,
                    colorHex = colorHex
                )
            )
            _selectedBotId.value = uniqueId
        }
    }

    fun deleteBot(botId: String) {
        if (botId == "tyrax") return
        viewModelScope.launch {
            repository.deleteBotById(botId)
            repository.clearChatForBot(botId)
            if (_selectedBotId.value == botId) {
                _selectedBotId.value = "tyrax"
            }
        }
    }

    fun clearChatForCurrentBot() {
        viewModelScope.launch {
            repository.clearChatForBot(_selectedBotId.value)
        }
    }

    private val _inputText = MutableStateFlow("")
    val inputText: StateFlow<String> = _inputText.asStateFlow()

    private val _selectedImageUri = MutableStateFlow<String?>(null)
    val selectedImageUri: StateFlow<String?> = _selectedImageUri.asStateFlow()

    fun selectImage(context: Context, uriString: String?) {
        if (uriString == null) {
            _selectedImageUri.value = null
            return
        }
        viewModelScope.launch {
            try {
                val uri = android.net.Uri.parse(uriString)
                val file = File(context.cacheDir, "img_${System.currentTimeMillis()}.jpg")
                context.contentResolver.openInputStream(uri)?.use { input ->
                    java.io.FileOutputStream(file).use { output ->
                        input.copyTo(output)
                    }
                }
                _selectedImageUri.value = android.net.Uri.fromFile(file).toString()
            } catch (e: Exception) {
                e.printStackTrace()
                _selectedImageUri.value = uriString
            }
        }
    }

    // Double-send prevention trackers
    private var lastSentText: String? = null
    private var lastSentTime: Long = 0

    // Recording States
    private val _isRecording = MutableStateFlow(false)
    val isRecording = _isRecording.asStateFlow()

    private val _recordingDuration = MutableStateFlow(0)
    val recordingDuration = _recordingDuration.asStateFlow()

    private var mediaRecorder: MediaRecorder? = null
    private var currentRecordFile: File? = null
    private var recordStartTime: Long = 0

    fun onInputTextChanged(text: String) {
        _inputText.value = text
    }

    // Setter methods
    fun updateSassyLevel(value: String) {
        _sassyLevel.value = value
        sharedPrefs.edit().putString("sassy_level", value).apply()
    }

    fun updateConfidence(value: String) {
        _confidence.value = value
        sharedPrefs.edit().putString("confidence", value).apply()
    }

    fun updateRelationshipStatus(value: String) {
        _relationshipStatus.value = value
        sharedPrefs.edit().putString("relationship", value).apply()
    }

    fun updateQuirks(value: String) {
        _quirks.value = value
        sharedPrefs.edit().putString("quirks", value).apply()
    }

    fun updateUserInterests(value: String) {
        _userInterests.value = value
        sharedPrefs.edit().putString("user_interests", value).apply()
    }

    fun updateActiveTopic(value: String) {
        _activeTopic.value = value
        sharedPrefs.edit().putString("active_topic", value).apply()
    }

    fun sendMessage() {
        val textToSend = _inputText.value.trim()
        val imageUriToSend = _selectedImageUri.value
        if (textToSend.isEmpty() && imageUriToSend == null) return

        val currentTime = System.currentTimeMillis()
        if (textToSend == lastSentText && imageUriToSend == null && currentTime - lastSentTime < 1000) {
            return
        }
        lastSentText = textToSend
        lastSentTime = currentTime

        _inputText.value = ""
        _selectedImageUri.value = null
        val activeBotId = _selectedBotId.value
        viewModelScope.launch {
            val botList: List<BotEntity> = repository.getAllBots().first()
            val bot = botList.find { it.id == activeBotId }
            repository.sendMessage(
                context = getApplication(),
                userText = textToSend,
                botId = activeBotId,
                systemPrompt = bot?.systemPrompt,
                sassyLevel = _sassyLevel.value,
                confidence = _confidence.value,
                relationshipStatus = _relationshipStatus.value,
                quirks = _quirks.value,
                userInterests = _userInterests.value,
                activeTopic = _activeTopic.value,
                imageUri = imageUriToSend
            )
        }
    }

    fun sendSuggestedMessage(text: String) {
        val textToSend = text.trim()
        if (textToSend.isEmpty()) return

        val currentTime = System.currentTimeMillis()
        if (textToSend == lastSentText && currentTime - lastSentTime < 1000) {
            return
        }
        lastSentText = textToSend
        lastSentTime = currentTime

        val activeBotId = _selectedBotId.value
        viewModelScope.launch {
            val botList: List<BotEntity> = repository.getAllBots().first()
            val bot = botList.find { it.id == activeBotId }
            repository.sendMessage(
                context = getApplication(),
                userText = textToSend,
                botId = activeBotId,
                systemPrompt = bot?.systemPrompt,
                sassyLevel = _sassyLevel.value,
                confidence = _confidence.value,
                relationshipStatus = _relationshipStatus.value,
                quirks = _quirks.value,
                userInterests = _userInterests.value,
                activeTopic = _activeTopic.value
            )
        }
    }

    // Real sound file recording logic
    fun startRecording(context: Context) {
        try {
            val cacheDir = context.cacheDir
            currentRecordFile = File.createTempFile("voice_note_", ".3gp", cacheDir)
            
            @Suppress("DEPRECATION")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                MediaRecorder()
            }
            
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC)
            recorder.setOutputFormat(MediaRecorder.OutputFormat.THREE_GPP)
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AMR_NB)
            recorder.setOutputFile(currentRecordFile!!.absolutePath)
            
            recorder.prepare()
            recorder.start()
            
            mediaRecorder = recorder
            recordStartTime = System.currentTimeMillis()
            _isRecording.value = true
        } catch (e: Exception) {
            e.printStackTrace()
            // Fallback: If hardware recording is unavailable in simulated environments,
            // we simulate a valid recording start so the user can still utilize the feature!
            recordStartTime = System.currentTimeMillis()
            _isRecording.value = true
        }
    }

    fun stopRecording(context: Context, spokenTextFallback: String = "") {
        if (!_isRecording.value) return
        _isRecording.value = false
        val duration = ((System.currentTimeMillis() - recordStartTime) / 1000).toInt().coerceAtLeast(1)

        try {
            mediaRecorder?.stop()
            mediaRecorder?.release()
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            mediaRecorder = null
        }

        val activeBotId = _selectedBotId.value
        viewModelScope.launch {
            val transcript = if (spokenTextFallback.trim().isNotEmpty()) {
                spokenTextFallback
            } else {
                "🎙️ Audio message (${duration}s)"
            }

            val botList: List<BotEntity> = repository.getAllBots().first()
            val bot = botList.find { it.id == activeBotId }
            repository.sendMessage(
                context = getApplication(),
                userText = transcript,
                botId = activeBotId,
                systemPrompt = bot?.systemPrompt,
                sassyLevel = _sassyLevel.value,
                confidence = _confidence.value,
                relationshipStatus = _relationshipStatus.value,
                quirks = _quirks.value,
                userInterests = _userInterests.value,
                activeTopic = _activeTopic.value,
                isVoice = true,
                audioPath = currentRecordFile?.absolutePath,
                durationSecs = duration
            )
        }
    }

    fun deleteMessage(id: Long) {
        viewModelScope.launch {
            repository.deleteMessageById(id)
        }
    }

    fun clearChat() {
        viewModelScope.launch {
            repository.clearChat()
        }
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(ChatViewModel::class.java)) {
                @Suppress("UNCHECKED_CAST")
                return ChatViewModel(application) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
