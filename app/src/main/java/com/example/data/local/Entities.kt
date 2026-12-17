package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

val AppJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    isLenient = true
}

@Serializable
enum class ProviderType(val label: String) {
    GEMINI_NATIVE("Google Gemini (Native)"),
    OPENAI_COMPATIBLE("OpenAI / Custom Proxy"),
    ANTHROPIC("Anthropic (Claude)")
}

@Serializable
enum class ThinkingLevel(val label: String, val geminiValue: String?, val openAiValue: String?) {
    AUTO("Auto / Default", null, null),
    MINIMAL("Minimal", "MINIMAL", "minimal"),
    LOW("Low", "LOW", "low"),
    MEDIUM("Medium", "MEDIUM", "medium"),
    HIGH("High", "HIGH", "high"),
    EXTRA_HIGH("Extra High", "XHIGH", "xhigh")
}

@Serializable
enum class ThinkingParamMode(val label: String) {
    AUTO_SMART("Smart Auto (Recommended)"),
    GEMINI_LEVEL("Gemini Thinking Level"),
    GEMINI_BUDGET("Gemini / Token Budget"),
    OPENAI_REASONING("OpenAI Reasoning Effort")
}

@Serializable
enum class BubbleStyle(val label: String) {
    ROUNDED("Soft Bubbles"),
    STORY("Story Prose")
}

@Serializable
enum class AppThemeId(val label: String) {
    MIDNIGHT_VELVET("Midnight Velvet"),
    OBSIDIAN_OLED("Obsidian OLED"),
    CRIMSON_NOIR("Crimson Noir"),
    EMERALD_MIST("Emerald Mist"),
    SOFT_CREAM("Soft Cream")
}

@Serializable
data class MessageVariant(
    val content: String,
    val reasoning: String = ""
)

@Serializable
@Entity(tableName = "characters")
data class CharacterEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val tagline: String = "",
    val avatarPath: String? = null,
    val description: String = "",
    val personality: String = "",
    val scenario: String = "",
    val exampleDialogue: String = "",
    val firstMessages: List<String> = listOf(""),
    val systemPromptOverride: String = "",
    val postHistoryInstructions: String = "",
    val creatorNotes: String = "",
    val tags: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "personas")
data class PersonaEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val description: String = "",
    val avatarPath: String? = null,
    val isDefault: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(tableName = "model_presets")
data class ModelPresetEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val name: String,
    val providerType: ProviderType = ProviderType.GEMINI_NATIVE,
    val baseUrl: String = "https://generativelanguage.googleapis.com/v1beta",
    val apiKey: String = "",
    val modelName: String = "gemini-2.5-flash",
    val customSystemPrompt: String = "",
    val postHistoryPrompt: String = "",
    val temperature: Float = 1.0f,
    val topP: Float = 0.95f,
    val topK: Int = 0,
    val maxTokens: Int = 2048,
    val frequencyPenalty: Float = 0.0f,
    val presencePenalty: Float = 0.0f,
    val streamingEnabled: Boolean = true,
    val relaxedGeminiSafety: Boolean = true,
    val thinkingEnabled: Boolean = false,
    val thinkingLevel: ThinkingLevel = ThinkingLevel.HIGH,
    val thinkingMode: ThinkingParamMode = ThinkingParamMode.AUTO_SMART,
    val thinkingBudgetTokens: Int = 8192,
    val includeThoughtsInUi: Boolean = true,
    val autoDowngradeUnsupportedThinking: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "chat_sessions",
    foreignKeys = [
        ForeignKey(
            entity = CharacterEntity::class,
            parentColumns = ["id"],
            childColumns = ["characterId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("characterId")]
)
data class ChatSessionEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val characterId: String,
    val personaId: String? = null,
    val presetId: String? = null,
    val title: String = "",
    val lastMessagePreview: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "chat_messages",
    foreignKeys = [
        ForeignKey(
            entity = ChatSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("sessionId")]
)
data class ChatMessageEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val sessionId: String,
    val role: String, // "user" or "assistant"
    val content: String,
    val reasoning: String = "",
    val variantsJson: String = "[]",
    val activeVariantIndex: Int = 0,
    val orderIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun parsedVariants(): List<MessageVariant> {
        val list = runCatching {
            AppJson.decodeFromString<List<MessageVariant>>(variantsJson)
        }.getOrDefault(emptyList())
        return list.ifEmpty { listOf(MessageVariant(content, reasoning)) }
    }
}

class Converters {
    @TypeConverter
    fun fromStringList(value: List<String>): String = AppJson.encodeToString(value)

    @TypeConverter
    fun toStringList(raw: String): List<String> =
        runCatching { AppJson.decodeFromString<List<String>>(raw) }.getOrDefault(emptyList())

    @TypeConverter
    fun fromProviderType(v: ProviderType): String = v.name

    @TypeConverter
    fun toProviderType(raw: String): ProviderType =
        runCatching { ProviderType.valueOf(raw) }.getOrDefault(ProviderType.OPENAI_COMPATIBLE)

    @TypeConverter
    fun fromThinkingLevel(v: ThinkingLevel): String = v.name

    @TypeConverter
    fun toThinkingLevel(raw: String): ThinkingLevel =
        runCatching { ThinkingLevel.valueOf(raw) }.getOrDefault(ThinkingLevel.HIGH)

    @TypeConverter
    fun fromThinkingMode(v: ThinkingParamMode): String = v.name

    @TypeConverter
    fun toThinkingMode(raw: String): ThinkingParamMode =
        runCatching { ThinkingParamMode.valueOf(raw) }.getOrDefault(ThinkingParamMode.AUTO_SMART)
}
