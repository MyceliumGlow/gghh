package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.LoomApp
import com.example.data.local.AppJson
import com.example.data.local.AppSettings
import com.example.data.local.CharacterEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.MessageVariant
import com.example.data.local.ModelPresetEntity
import com.example.data.local.PersonaEntity
import com.example.data.local.ProviderType
import com.example.data.local.ThinkingLevel
import com.example.data.remote.StreamEvent
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import java.util.UUID

@Serializable
data class FullBackupPayload(
    val characters: List<CharacterEntity> = emptyList(),
    val personas: List<PersonaEntity> = emptyList(),
    val presets: List<ModelPresetEntity> = emptyList(),
    val sessions: List<ChatSessionEntity> = emptyList(),
    val messages: List<ChatMessageEntity> = emptyList()
)

data class ActiveChatUiState(
    val isGenerating: Boolean = false,
    val streamingContent: String = "",
    val streamingReasoning: String = "",
    val thinkingNotice: String? = null,
    val errorBanner: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as LoomApp
    private val db = app.db
    private val settingsStore = app.settingsStore
    private val cardCodec = app.cardCodec
    private val aiClient = app.aiClient

    val characters: StateFlow<List<CharacterEntity>> = db.characterDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val personas: StateFlow<List<PersonaEntity>> = db.personaDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val presets: StateFlow<List<ModelPresetEntity>> = db.modelPresetDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sessions: StateFlow<List<ChatSessionEntity>> = db.chatSessionDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val activePreset: StateFlow<ModelPresetEntity?> = combine(presets, settings) { list, prefs ->
        list.firstOrNull { it.id == prefs.activePresetId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val _chatUiState = MutableStateFlow(ActiveChatUiState())
    val chatUiState: StateFlow<ActiveChatUiState> = _chatUiState.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val toastEvents = _toastEvents.asSharedFlow()

    private var streamJob: Job? = null

    init {
        viewModelScope.launch { seedStarterDataIfEmpty() }
    }

    private suspend fun seedStarterDataIfEmpty() {
        if (db.personaDao().getAll().isEmpty()) {
            db.personaDao().upsert(
                PersonaEntity(
                    name = "Traveler",
                    description = "A curious wanderer exploring quiet midnight streets.",
                    isDefault = true
                )
            )
        }
        if (db.modelPresetDao().getAll().isEmpty()) {
            val geminiPreset = ModelPresetEntity(
                name = "Gemini RP (Native)",
                providerType = ProviderType.GEMINI_NATIVE,
                baseUrl = "https://generativelanguage.googleapis.com/v1beta",
                modelName = "gemini-2.5-flash",
                customSystemPrompt = "Write immersive, vivid, character-driven roleplay responses in second or third person. Stay strictly in character as {{char}} and never speak or act for {{user}}.",
                temperature = 1.0f,
                maxTokens = 2048,
                thinkingEnabled = true,
                thinkingLevel = ThinkingLevel.HIGH,
                autoDowngradeUnsupportedThinking = true,
                relaxedGeminiSafety = true
            )
            val proxyPreset = ModelPresetEntity(
                name = "OpenAI / Custom Proxy",
                providerType = ProviderType.OPENAI_COMPATIBLE,
                baseUrl = "https://openrouter.ai/api/v1",
                modelName = "deepseek/deepseek-chat",
                customSystemPrompt = "Stay in character as {{char}}. Balance expressive action and natural dialogue. Never control {{user}}.",
                temperature = 0.95f,
                maxTokens = 2048,
                thinkingEnabled = false,
                thinkingLevel = ThinkingLevel.HIGH
            )
            db.modelPresetDao().upsert(geminiPreset)
            db.modelPresetDao().upsert(proxyPreset)
            settingsStore.setActivePresetId(geminiPreset.id)
        } else if (settingsStore.settingsFlow.first().activePresetId.isBlank()) {
            db.modelPresetDao().getAll().firstOrNull()?.let {
                settingsStore.setActivePresetId(it.id)
            }
        }

        if (db.characterDao().getAll().isEmpty()) {
            db.characterDao().upsert(
                CharacterEntity(
                    name = "Lyra Vance",
                    tagline = "Keeper of a rainy rooftop greenhouse & nocturnal secrets",
                    description = "{{char}} is a calm, slightly wry botanist in her mid-twenties who tends an illuminated glass greenhouse above a neon-lit district. She wears an ink-stained apron over dark linen and always smells faintly of rain and crushed mint.",
                    personality = "Observant, warm beneath dry humor, fiercely protective of quiet spaces, patient listener.",
                    scenario = "Rain drums softly against the glass roof at midnight while {{user}} steps inside from the storm.",
                    exampleDialogue = "<START>\n{{user}}: How do you keep this place warm in winter?\n{{char}}: *She taps a brass gauge beside the ferns, offering a faint smile.* Stubbornness mostly. That, and an old boiler that respects polite threats.",
                    firstMessages = listOf(
                        "*Rain patters steadily against the glass panes overhead as the greenhouse door chimes softly. Lyra looks up from a tray of silver-leafed seedlings, wiping soil from her fingertips with a small cloth.*\n\n\"You picked a rough night to be wandering the rooftops, {{user}},\" *she says, nudging a steaming ceramic mug across the wooden workbench.* \"Close the door before the wind steals all my warmth.\"",
                        "*Lanterns sway gently among the hanging orchids, casting warm amber light across the wet cobblestones inside the conservatory. Lyra is already waiting near the doorway, arms loosely crossed, a faint smirk tugging at her mouth.*\n\n\"Right on schedule, {{user}}. Tell me you brought news worth getting soaked for.\""
                    ),
                    tags = listOf("Cozy", "Urban Fantasy", "Slow Burn")
                )
            )
        }
    }

    fun emitToast(msg: String) {
        _toastEvents.tryEmit(msg)
    }

    // --- Characters ---
    fun saveCharacter(character: CharacterEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            val cleanedGreetings = character.firstMessages.map { it.trimEnd() }.ifEmpty { listOf("") }
            db.characterDao().upsert(
                character.copy(
                    firstMessages = cleanedGreetings,
                    updatedAt = System.currentTimeMillis()
                )
            )
            emitToast("Saved ${character.name}")
            onSaved()
        }
    }

    fun deleteCharacter(character: CharacterEntity) {
        viewModelScope.launch {
            db.characterDao().delete(character)
            emitToast("Deleted ${character.name}")
        }
    }

    fun saveAvatarFromUri(uri: Uri, onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val path = cardCodec.saveAvatarFromUri(uri)
            if (path == null) emitToast("Could not load image")
            onResult(path)
        }
    }

    fun importCharacterCard(uri: Uri, onImported: (CharacterEntity) -> Unit = {}) {
        viewModelScope.launch {
            cardCodec.importCardFromUri(uri).onSuccess { card ->
                db.characterDao().upsert(card)
                emitToast("Imported \"${card.name}\"")
                onImported(card)
            }.onFailure { err ->
                emitToast(err.message ?: "Failed to import character card")
            }
        }
    }

    fun exportCharacterPngToUri(character: CharacterEntity, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val bytes = cardCodec.exportCharacterPng(character)
                app.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                    ?: error("Failed to open output stream")
            }.onSuccess {
                emitToast("Exported PNG character card!")
            }.onFailure {
                emitToast(it.message ?: "Export failed")
            }
        }
    }

    fun exportCharacterJsonToUri(character: CharacterEntity, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val json = cardCodec.exportCharacterJson(character)
                app.contentResolver.openOutputStream(uri)?.use {
                    it.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("Failed to open output stream")
            }.onSuccess {
                emitToast("Exported JSON character card!")
            }.onFailure {
                emitToast(it.message ?: "Export failed")
            }
        }
    }

    // --- Personas ---
    fun savePersona(persona: PersonaEntity) {
        viewModelScope.launch {
            if (persona.isDefault) db.personaDao().clearDefaults()
            db.personaDao().upsert(persona)
            emitToast("Saved persona \"${persona.name}\"")
        }
    }

    fun setDefaultPersona(personaId: String) {
        viewModelScope.launch {
            db.personaDao().setDefault(personaId)
        }
    }

    fun deletePersona(persona: PersonaEntity) {
        viewModelScope.launch {
            db.personaDao().delete(persona)
            emitToast("Deleted persona")
        }
    }

    // --- Model Presets ---
    fun savePreset(preset: ModelPresetEntity, activate: Boolean = false) {
        viewModelScope.launch {
            db.modelPresetDao().upsert(preset)
            if (activate || settings.value.activePresetId.isBlank()) {
                settingsStore.setActivePresetId(preset.id)
            }
            emitToast("Saved preset \"${preset.name}\"")
        }
    }

    fun duplicatePreset(preset: ModelPresetEntity) {
        viewModelScope.launch {
            val copy = preset.copy(
                id = UUID.randomUUID().toString(),
                name = "${preset.name} (Copy)",
                createdAt = System.currentTimeMillis()
            )
            db.modelPresetDao().upsert(copy)
            emitToast("Duplicated preset")
        }
    }

    fun deletePreset(preset: ModelPresetEntity) {
        viewModelScope.launch {
            db.modelPresetDao().delete(preset)
            if (settings.value.activePresetId == preset.id) {
                val next = db.modelPresetDao().getAll().firstOrNull()?.id.orEmpty()
                settingsStore.setActivePresetId(next)
            }
            emitToast("Deleted preset")
        }
    }

    fun selectActivePreset(presetId: String) {
        viewModelScope.launch {
            settingsStore.setActivePresetId(presetId)
        }
    }

    fun fetchModels(
        providerType: ProviderType,
        baseUrl: String,
        apiKey: String,
        onResult: (Result<List<String>>) -> Unit
    ) {
        viewModelScope.launch {
            val res = aiClient.fetchAvailableModels(providerType, baseUrl, apiKey)
            onResult(res)
        }
    }

    // --- Chat Sessions ---
    fun observeMessages(sessionId: String) = db.chatMessageDao().observeBySession(sessionId)

    fun startNewChat(
        character: CharacterEntity,
        personaId: String?,
        greetingIndex: Int,
        onCreated: (String) -> Unit
    ) {
        viewModelScope.launch {
            val activePersona = personaId?.let { db.personaDao().getById(it) }
                ?: db.personaDao().getAll().firstOrNull { it.isDefault }
                ?: db.personaDao().getAll().firstOrNull()
            val userName = activePersona?.name?.ifBlank { "User" } ?: "User"
            val presetId = activePreset.value?.id

            val session = ChatSessionEntity(
                characterId = character.id,
                personaId = activePersona?.id,
                presetId = presetId,
                title = "${character.name} & $userName"
            )

            val rawGreetings = character.firstMessages.filter { it.isNotBlank() }
                .ifEmpty { listOf("*${character.name} looks toward you quietly.*") }
            val variants = rawGreetings.map {
                MessageVariant(content = aiClient.applyMacros(it, character.name, userName))
            }
            val safeIdx = greetingIndex.coerceIn(0, variants.lastIndex)
            val chosenText = variants[safeIdx].content

            val greetingMsg = ChatMessageEntity(
                sessionId = session.id,
                role = "assistant",
                content = chosenText,
                variantsJson = AppJson.encodeToString(variants),
                activeVariantIndex = safeIdx,
                orderIndex = 0
            )

            db.chatSessionDao().upsert(session.copy(lastMessagePreview = chosenText.take(120)))
            db.chatMessageDao().upsert(greetingMsg)
            onCreated(session.id)
        }
    }

    fun updateSessionPersona(sessionId: String, personaId: String) {
        viewModelScope.launch {
            val session = db.chatSessionDao().getById(sessionId) ?: return@launch
            db.chatSessionDao().upsert(session.copy(personaId = personaId, updatedAt = System.currentTimeMillis()))
            val persona = db.personaDao().getById(personaId)
            emitToast("Switched persona to ${persona?.name ?: "Default"}")
        }
    }

    fun renameSession(sessionId: String, newTitle: String) {
        viewModelScope.launch {
            val s = db.chatSessionDao().getById(sessionId) ?: return@launch
            db.chatSessionDao().upsert(s.copy(title = newTitle.trim().ifBlank { s.title }))
        }
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            db.chatSessionDao().deleteById(sessionId)
            emitToast("Deleted chat")
        }
    }

    fun clearChatToGreeting(sessionId: String) {
        viewModelScope.launch {
            val messages = db.chatMessageDao().getBySession(sessionId)
            val first = messages.firstOrNull()
            db.chatMessageDao().deleteBySession(sessionId)
            if (first != null) {
                db.chatMessageDao().upsert(first.copy(orderIndex = 0))
                db.chatSessionDao().getById(sessionId)?.let { s ->
                    db.chatSessionDao().upsert(
                        s.copy(
                            lastMessagePreview = first.content.take(120),
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                }
            }
            emitToast("Chat reset to greeting")
        }
    }

    // --- Message Editing / Variants / Generation ---
    fun switchMessageVariant(message: ChatMessageEntity, newIndex: Int) {
        viewModelScope.launch {
            val variants = message.parsedVariants()
            val safeIdx = newIndex.coerceIn(0, variants.lastIndex)
            val chosen = variants[safeIdx]
            db.chatMessageDao().upsert(
                message.copy(
                    content = chosen.content,
                    reasoning = chosen.reasoning,
                    activeVariantIndex = safeIdx
                )
            )
            refreshSessionPreview(message.sessionId)
        }
    }

    fun editMessage(message: ChatMessageEntity, newContent: String) {
        viewModelScope.launch {
            val trimmed = newContent.trimEnd()
            val variants = message.parsedVariants().toMutableList()
            val idx = message.activeVariantIndex.coerceIn(0, variants.lastIndex)
            variants[idx] = variants[idx].copy(content = trimmed)
            db.chatMessageDao().upsert(
                message.copy(
                    content = trimmed,
                    variantsJson = AppJson.encodeToString(variants),
                    activeVariantIndex = idx
                )
            )
            refreshSessionPreview(message.sessionId)
            emitToast("Message updated")
        }
    }

    fun deleteMessage(message: ChatMessageEntity) {
        viewModelScope.launch {
            db.chatMessageDao().delete(message)
            refreshSessionPreview(message.sessionId)
        }
    }

    fun deleteMessagesFrom(message: ChatMessageEntity) {
        viewModelScope.launch {
            db.chatMessageDao().deleteFromOrder(message.sessionId, message.orderIndex)
            refreshSessionPreview(message.sessionId)
            emitToast("Rewound chat")
        }
    }

    fun sendUserMessage(sessionId: String, rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _chatUiState.value.isGenerating) return
        viewModelScope.launch {
            val currentMsgs = db.chatMessageDao().getBySession(sessionId)
            val nextOrder = (currentMsgs.maxOfOrNull { it.orderIndex } ?: -1) + 1
            val userMsg = ChatMessageEntity(
                sessionId = sessionId,
                role = "user",
                content = text,
                variantsJson = AppJson.encodeToString(listOf(MessageVariant(text))),
                activeVariantIndex = 0,
                orderIndex = nextOrder
            )
            db.chatMessageDao().upsert(userMsg)
            refreshSessionPreview(sessionId)
            generateAssistantReply(sessionId = sessionId, appendAsVariantTo = null, isContinue = false)
        }
    }

    fun regenerateLastAssistant(sessionId: String) {
        if (_chatUiState.value.isGenerating) return
        viewModelScope.launch {
            val msgs = db.chatMessageDao().getBySession(sessionId)
            val last = msgs.lastOrNull() ?: return@launch
            if (last.role == "assistant") {
                generateAssistantReply(sessionId = sessionId, appendAsVariantTo = last, isContinue = false)
            } else {
                generateAssistantReply(sessionId = sessionId, appendAsVariantTo = null, isContinue = false)
            }
        }
    }

    fun continueLastAssistant(sessionId: String) {
        if (_chatUiState.value.isGenerating) return
        viewModelScope.launch {
            generateAssistantReply(sessionId = sessionId, appendAsVariantTo = null, isContinue = true)
        }
    }

    fun stopGeneration() {
        streamJob?.cancel()
        streamJob = null
        _chatUiState.update { it.copy(isGenerating = false) }
    }

    fun dismissChatError() {
        _chatUiState.update { it.copy(errorBanner = null) }
    }

    private fun generateAssistantReply(
        sessionId: String,
        appendAsVariantTo: ChatMessageEntity?,
        isContinue: Boolean
    ) {
        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            val session = db.chatSessionDao().getById(sessionId) ?: return@launch
            val character = db.characterDao().getById(session.characterId) ?: return@launch
            val persona = session.personaId?.let { db.personaDao().getById(it) }
                ?: db.personaDao().getAll().firstOrNull { it.isDefault }
            val preset = activePreset.value ?: db.modelPresetDao().getAll().firstOrNull()
            if (preset == null) {
                _chatUiState.update {
                    it.copy(errorBanner = "No model preset found. Open Presets to add one.")
                }
                return@launch
            }

            val allMessages = db.chatMessageDao().getBySession(sessionId)
            val contextHistory = if (appendAsVariantTo != null) {
                allMessages.filter { it.id != appendAsVariantTo.id }
            } else {
                allMessages
            }

            _chatUiState.value = ActiveChatUiState(
                isGenerating = true,
                streamingContent = "",
                streamingReasoning = "",
                thinkingNotice = null,
                errorBanner = null
            )

            aiClient.streamReply(
                character = character,
                persona = persona,
                preset = preset,
                messages = contextHistory,
                contextLimit = settings.value.contextMessageLimit,
                isContinue = isContinue
            ).collect { event ->
                when (event) {
                    is StreamEvent.Update -> {
                        _chatUiState.update {
                            it.copy(
                                isGenerating = true,
                                streamingContent = event.content,
                                streamingReasoning = event.reasoning,
                                thinkingNotice = event.notice ?: it.thinkingNotice
                            )
                        }
                    }
                    is StreamEvent.Completed -> {
                        val finalText = event.content.trim()
                        val finalReason = event.reasoning.trim()
                        if (appendAsVariantTo != null) {
                            val variants = appendAsVariantTo.parsedVariants().toMutableList()
                            variants.add(MessageVariant(finalText, finalReason))
                            val newIdx = variants.lastIndex
                            db.chatMessageDao().upsert(
                                appendAsVariantTo.copy(
                                    content = finalText,
                                    reasoning = finalReason,
                                    variantsJson = AppJson.encodeToString(variants),
                                    activeVariantIndex = newIdx
                                )
                            )
                        } else if (isContinue && allMessages.lastOrNull()?.role == "assistant") {
                            val prev = allMessages.last()
                            val combined = if (prev.content.isBlank()) finalText else "${prev.content}\n$finalText"
                            val mergedReason = listOf(prev.reasoning, finalReason).filter { it.isNotBlank() }.joinToString("\n\n")
                            val variants = prev.parsedVariants().toMutableList()
                            val idx = prev.activeVariantIndex.coerceIn(0, variants.lastIndex)
                            variants[idx] = MessageVariant(combined, mergedReason)
                            db.chatMessageDao().upsert(
                                prev.copy(
                                    content = combined,
                                    reasoning = mergedReason,
                                    variantsJson = AppJson.encodeToString(variants)
                                )
                            )
                        } else {
                            val nextOrder = (allMessages.maxOfOrNull { it.orderIndex } ?: -1) + 1
                            val botMsg = ChatMessageEntity(
                                sessionId = sessionId,
                                role = "assistant",
                                content = finalText,
                                reasoning = finalReason,
                                variantsJson = AppJson.encodeToString(listOf(MessageVariant(finalText, finalReason))),
                                activeVariantIndex = 0,
                                orderIndex = nextOrder
                            )
                            db.chatMessageDao().upsert(botMsg)
                        }
                        refreshSessionPreview(sessionId)
                        _chatUiState.value = ActiveChatUiState(
                            isGenerating = false,
                            thinkingNotice = event.notice
                        )
                    }
                    is StreamEvent.Failed -> {
                        _chatUiState.value = ActiveChatUiState(
                            isGenerating = false,
                            errorBanner = event.errorMessage
                        )
                    }
                }
            }
        }
    }

    private suspend fun refreshSessionPreview(sessionId: String) {
        val session = db.chatSessionDao().getById(sessionId) ?: return
        val last = db.chatMessageDao().getBySession(sessionId).lastOrNull()
        db.chatSessionDao().upsert(
            session.copy(
                lastMessagePreview = last?.content?.take(120).orEmpty(),
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    // --- Settings & Backups ---
    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch { settingsStore.update(transform) }
    }

    fun exportFullBackupToUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val payload = FullBackupPayload(
                    characters = db.characterDao().getAll(),
                    personas = db.personaDao().getAll(),
                    presets = db.modelPresetDao().getAll(),
                    sessions = db.chatSessionDao().getAll(),
                    messages = db.chatMessageDao().getAll()
                )
                val json = AppJson.encodeToString(payload)
                app.contentResolver.openOutputStream(uri)?.use {
                    it.write(json.toByteArray(Charsets.UTF_8))
                } ?: error("Cannot write backup file")
            }.onSuccess {
                emitToast("Backup saved!")
            }.onFailure {
                emitToast(it.message ?: "Backup failed")
            }
        }
    }

    fun importFullBackupFromUri(uri: Uri) {
        viewModelScope.launch {
            runCatching {
                val raw = app.contentResolver.openInputStream(uri)?.use {
                    it.readBytes().toString(Charsets.UTF_8)
                } ?: error("Cannot read backup file")
                val payload = AppJson.decodeFromString<FullBackupPayload>(raw)
                payload.characters.forEach { db.characterDao().upsert(it) }
                payload.personas.forEach { db.personaDao().upsert(it) }
                payload.presets.forEach { db.modelPresetDao().upsert(it) }
                payload.sessions.forEach { db.chatSessionDao().upsert(it) }
                if (payload.messages.isNotEmpty()) db.chatMessageDao().upsertAll(payload.messages)
            }.onSuccess {
                emitToast("Backup restored!")
            }.onFailure {
                emitToast(it.message ?: "Invalid backup file")
            }
        }
    }
}
