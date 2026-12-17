package com.example.data.remote

import com.example.data.local.AppJson
import com.example.data.local.CharacterEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ModelPresetEntity
import com.example.data.local.PersonaEntity
import com.example.data.local.ProviderType
import com.example.data.local.ThinkingLevel
import com.example.data.local.ThinkingParamMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

sealed interface StreamEvent {
    data class Update(
        val content: String,
        val reasoning: String,
        val notice: String? = null
    ) : StreamEvent

    data class Completed(
        val content: String,
        val reasoning: String,
        val notice: String? = null
    ) : StreamEvent

    data class Failed(val errorMessage: String) : StreamEvent
}

class AiClient(private val client: OkHttpClient) {

    // Caches effective downgraded thinking levels per (provider|baseUrl|model|requestedLevel)
    private val effectiveThinkingCache = ConcurrentHashMap<String, ThinkingLevel>()
    private val forceBudgetCache = ConcurrentHashMap<String, Boolean>()

    fun applyMacros(text: String, charName: String, userName: String): String {
        if (text.isBlank()) return text
        return text
            .replace("{{char}}", charName, ignoreCase = true)
            .replace("{{user}}", userName, ignoreCase = true)
            .replace("<BOT>", charName, ignoreCase = true)
            .replace("<USER>", userName, ignoreCase = true)
    }

    fun streamReply(
        character: CharacterEntity,
        persona: PersonaEntity?,
        preset: ModelPresetEntity,
        messages: List<ChatMessageEntity>,
        contextLimit: Int,
        isContinue: Boolean
    ): Flow<StreamEvent> = callbackFlow {
        val activeCall = AtomicReference<Call?>(null)
        val job = launch(Dispatchers.IO) {
            try {
                if (preset.apiKey.isBlank() && preset.providerType == ProviderType.GEMINI_NATIVE) {
                    trySend(StreamEvent.Failed("Missing API Key in preset \"${preset.name}\"."))
                    close()
                    return@launch
                }

                val userName = persona?.name?.takeIf { it.isNotBlank() } ?: "User"
                val charName = character.name.ifBlank { "Character" }

                val systemPrompt = buildSystemPrompt(character, persona, preset, charName, userName)
                val postHistory = buildPostHistoryPrompt(character, preset, charName, userName)

                val recentHistory = if (contextLimit > 0 && messages.size > contextLimit) {
                    messages.takeLast(contextLimit)
                } else {
                    messages
                }

                val cacheKey = "${preset.providerType.name}|${preset.baseUrl.trim()}|${preset.modelName.trim()}|${preset.thinkingLevel.name}"
                var currentLevel = if (preset.thinkingEnabled) {
                    effectiveThinkingCache[cacheKey] ?: preset.thinkingLevel
                } else {
                    ThinkingLevel.AUTO
                }
                var useBudget = forceBudgetCache[cacheKey]
                    ?: (preset.thinkingMode == ThinkingParamMode.GEMINI_BUDGET ||
                        (preset.thinkingMode == ThinkingParamMode.AUTO_SMART &&
                            preset.modelName.contains("2.5", ignoreCase = true)))

                var safetyThreshold = "OFF"
                var omitThinkingCompletely = !preset.thinkingEnabled
                var appliedNotice: String? = if (
                    preset.thinkingEnabled &&
                    currentLevel != preset.thinkingLevel
                ) {
                    "Thinking auto-capped: ${preset.thinkingLevel.label} → ${currentLevel.label}"
                } else null

                var attempt = 0
                val maxAttempts = 4
                var succeeded = false

                while (attempt < maxAttempts && !succeeded) {
                    attempt++
                    val request = buildHttpRequest(
                        preset = preset,
                        systemPrompt = systemPrompt,
                        postHistory = postHistory,
                        history = recentHistory,
                        charName = charName,
                        userName = userName,
                        isContinue = isContinue,
                        thinkingLevel = currentLevel,
                        useBudget = useBudget,
                        omitThinking = omitThinkingCompletely,
                        safetyThreshold = safetyThreshold
                    )

                    val call = client.newCall(request)
                    activeCall.set(call)
                    call.execute().use { response ->
                        if (!response.isSuccessful) {
                            val errBody = response.body?.string().orEmpty()
                            val lowerErr = errBody.lowercase()

                            val isThinkingError = response.code in 400..422 &&
                                preset.autoDowngradeUnsupportedThinking &&
                                preset.thinkingEnabled &&
                                !omitThinkingCompletely &&
                                (lowerErr.contains("thinking") ||
                                    lowerErr.contains("reasoning") ||
                                    lowerErr.contains("xhigh") ||
                                    lowerErr.contains("minimal") ||
                                    lowerErr.contains("budget") ||
                                    lowerErr.contains("level"))

                            val isSafetyError = response.code == 400 &&
                                preset.providerType == ProviderType.GEMINI_NATIVE &&
                                safetyThreshold != "NONE" &&
                                (lowerErr.contains("safety") || lowerErr.contains("harm") || lowerErr.contains("block_none"))

                            if (isThinkingError && attempt < maxAttempts) {
                                when {
                                    (lowerErr.contains("budget") && !useBudget && preset.providerType == ProviderType.GEMINI_NATIVE) -> {
                                        useBudget = true
                                        forceBudgetCache[cacheKey] = true
                                        appliedNotice = "Switched to Gemini thinking budget mode for this model"
                                    }
                                    (lowerErr.contains("thinkinglevel") || lowerErr.contains("thinking_level")) && useBudget -> {
                                        useBudget = false
                                        forceBudgetCache[cacheKey] = false
                                    }
                                    else -> {
                                        val stepped = stepDownThinkingLevel(currentLevel)
                                        if (stepped != null) {
                                            currentLevel = stepped
                                            effectiveThinkingCache[cacheKey] = stepped
                                            appliedNotice = "Thinking auto-adjusted: ${preset.thinkingLevel.label} → ${stepped.label} (model limit)"
                                        } else {
                                            omitThinkingCompletely = true
                                            appliedNotice = "Model rejected thinking params; sent standard request"
                                        }
                                    }
                                }
                                return@use
                            }

                            if (isSafetyError && attempt < maxAttempts) {
                                safetyThreshold = when (safetyThreshold) {
                                    "OFF" -> "BLOCK_NONE"
                                    "BLOCK_NONE" -> "NONE"
                                    else -> "NONE"
                                }
                                return@use
                            }

                            val prettyError = extractApiError(errBody, response.code, response.message)
                            trySend(StreamEvent.Failed(prettyError))
                            succeeded = true
                            return@use
                        }

                        succeeded = true
                        if (preset.streamingEnabled) {
                            handleStreamingResponse(
                                responseBody = response.body?.source(),
                                provider = preset.providerType,
                                initialNotice = appliedNotice,
                                onProgress = { c, r, n -> trySend(StreamEvent.Update(c, r, n)) },
                                onDone = { c, r, n -> trySend(StreamEvent.Completed(c, r, n)) },
                                onFail = { err -> trySend(StreamEvent.Failed(err)) }
                            )
                        } else {
                            val rawJson = response.body?.string().orEmpty()
                            val parsed = parseNonStreamingResponse(rawJson, preset.providerType)
                            if (parsed.first.isBlank() && parsed.second.isBlank()) {
                                trySend(StreamEvent.Failed("Model returned an empty response."))
                            } else {
                                trySend(StreamEvent.Completed(parsed.first, parsed.second, appliedNotice))
                            }
                        }
                    }
                }
            } catch (t: Throwable) {
                if (!isClosedForSend) {
                    trySend(StreamEvent.Failed(t.message ?: "Network request failed."))
                }
            } finally {
                close()
            }
        }

        awaitClose {
            activeCall.getAndSet(null)?.cancel()
            job.cancel()
        }
    }

    suspend fun fetchAvailableModels(
        providerType: ProviderType,
        baseUrl: String,
        apiKey: String
    ): Result<List<String>> = withContext(Dispatchers.IO) {
        runCatching {
            when (providerType) {
                ProviderType.GEMINI_NATIVE -> {
                    val base = normalizeGeminiBase(baseUrl)
                    val req = Request.Builder()
                        .url("$base/models")
                        .apply { if (apiKey.isNotBlank()) addHeader("x-goog-api-key", apiKey.trim()) }
                        .get()
                        .build()
                    client.newCall(req).execute().use { res ->
                        val body = res.body?.string().orEmpty()
                        if (!res.isSuccessful) error(extractApiError(body, res.code, res.message))
                        val root = AppJson.parseToJsonElement(body).jsonObject
                        val models = root["models"]?.jsonArray ?: JsonArray(emptyList())
                        models.mapNotNull { item ->
                            val obj = item.jsonObject
                            val name = obj["name"]?.jsonPrimitive?.content ?: return@mapNotNull null
                            val methods = obj["supportedGenerationMethods"]?.jsonArray
                                ?.mapNotNull { (it as? JsonPrimitive)?.content }.orEmpty()
                            if (methods.isEmpty() || methods.contains("generateContent")) {
                                name.removePrefix("models/")
                            } else null
                        }.distinct()
                    }
                }
                ProviderType.OPENAI_COMPATIBLE -> {
                    val modelsUrl = buildOpenAiModelsUrl(baseUrl)
                    val req = Request.Builder()
                        .url(modelsUrl)
                        .apply { if (apiKey.isNotBlank()) addHeader("Authorization", "Bearer ${apiKey.trim()}") }
                        .get()
                        .build()
                    client.newCall(req).execute().use { res ->
                        val body = res.body?.string().orEmpty()
                        if (!res.isSuccessful) error(extractApiError(body, res.code, res.message))
                        val root = AppJson.parseToJsonElement(body).jsonObject
                        val data = root["data"]?.jsonArray ?: JsonArray(emptyList())
                        data.mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.content }.distinct().sorted()
                    }
                }
                ProviderType.ANTHROPIC -> {
                    listOf(
                        "claude-sonnet-4-5",
                        "claude-opus-4-5",
                        "claude-3-7-sonnet-latest"
                    )
                }
            }
        }
    }

    private fun stepDownThinkingLevel(current: ThinkingLevel): ThinkingLevel? = when (current) {
        ThinkingLevel.EXTRA_HIGH -> ThinkingLevel.HIGH
        ThinkingLevel.HIGH -> ThinkingLevel.MEDIUM
        ThinkingLevel.MEDIUM -> ThinkingLevel.LOW
        ThinkingLevel.MINIMAL -> ThinkingLevel.LOW
        ThinkingLevel.LOW -> ThinkingLevel.AUTO
        ThinkingLevel.AUTO -> null
    }

    private fun buildSystemPrompt(
        character: CharacterEntity,
        persona: PersonaEntity?,
        preset: ModelPresetEntity,
        charName: String,
        userName: String
    ): String {
        val parts = mutableListOf<String>()
        if (preset.customSystemPrompt.isNotBlank()) {
            parts += applyMacros(preset.customSystemPrompt.trim(), charName, userName)
        }
        if (character.systemPromptOverride.isNotBlank()) {
            parts += applyMacros(character.systemPromptOverride.trim(), charName, userName)
        }
        val cardBuilder = StringBuilder()
        cardBuilder.appendLine("[Character: $charName]")
        if (character.description.isNotBlank()) {
            cardBuilder.appendLine("Description:\n${applyMacros(character.description.trim(), charName, userName)}")
        }
        if (character.personality.isNotBlank()) {
            cardBuilder.appendLine("Personality:\n${applyMacros(character.personality.trim(), charName, userName)}")
        }
        if (character.scenario.isNotBlank()) {
            cardBuilder.appendLine("Scenario:\n${applyMacros(character.scenario.trim(), charName, userName)}")
        }
        if (character.exampleDialogue.isNotBlank()) {
            cardBuilder.appendLine("Example Dialogue:\n${applyMacros(character.exampleDialogue.trim(), charName, userName)}")
        }
        parts += cardBuilder.toString().trim()

        if (persona != null && (persona.name.isNotBlank() || persona.description.isNotBlank())) {
            val pText = buildString {
                appendLine("[User Persona: $userName]")
                if (persona.description.isNotBlank()) {
                    append(applyMacros(persona.description.trim(), charName, userName))
                }
            }.trim()
            parts += pText
        }
        return parts.joinToString("\n\n")
    }

    private fun buildPostHistoryPrompt(
        character: CharacterEntity,
        preset: ModelPresetEntity,
        charName: String,
        userName: String
    ): String {
        val list = listOfNotNull(
            character.postHistoryInstructions.takeIf { it.isNotBlank() }?.let { applyMacros(it.trim(), charName, userName) },
            preset.postHistoryPrompt.takeIf { it.isNotBlank() }?.let { applyMacros(it.trim(), charName, userName) }
        )
        return list.joinToString("\n\n")
    }

    private fun buildHttpRequest(
        preset: ModelPresetEntity,
        systemPrompt: String,
        postHistory: String,
        history: List<ChatMessageEntity>,
        charName: String,
        userName: String,
        isContinue: Boolean,
        thinkingLevel: ThinkingLevel,
        useBudget: Boolean,
        omitThinking: Boolean,
        safetyThreshold: String
    ): Request {
        val mediaType = "application/json; charset=utf-8".toMediaType()
        return when (preset.providerType) {
            ProviderType.GEMINI_NATIVE -> {
                val base = normalizeGeminiBase(preset.baseUrl)
                val modelId = preset.modelName.trim().removePrefix("models/")
                val endpoint = if (preset.streamingEnabled) {
                    "$base/models/$modelId:streamGenerateContent?alt=sse"
                } else {
                    "$base/models/$modelId:generateContent"
                }
                val combinedSystem = if (postHistory.isNotBlank()) {
                    "$systemPrompt\n\n[Post-History Instructions]\n$postHistory"
                } else systemPrompt

                val contentsList = mutableListOf<Pair<String, String>>()
                for (msg in history) {
                    val geminiRole = if (msg.role == "user") "user" else "model"
                    val text = applyMacros(msg.content, charName, userName)
                    if (text.isBlank()) continue
                    if (contentsList.isNotEmpty() && contentsList.last().first == geminiRole) {
                        val prev = contentsList.removeAt(contentsList.lastIndex)
                        contentsList.add(geminiRole to "${prev.second}\n\n$text")
                    } else {
                        contentsList.add(geminiRole to text)
                    }
                }
                if (isContinue) {
                    contentsList.add("user" to "[Continue your previous response seamlessly as $charName without repeating what was already written.]")
                } else if (contentsList.isEmpty()) {
                    contentsList.add("user" to "Hello.")
                }

                val bodyJson = buildJsonObject {
                    put("systemInstruction", buildJsonObject {
                        put("parts", buildJsonArray {
                            add(buildJsonObject { put("text", combinedSystem) })
                        })
                    })
                    put("contents", buildJsonArray {
                        contentsList.forEach { (role, text) ->
                            add(buildJsonObject {
                                put("role", role)
                                put("parts", buildJsonArray {
                                    add(buildJsonObject { put("text", text) })
                                })
                            })
                        }
                    })
                    put("generationConfig", buildJsonObject {
                        put("temperature", preset.temperature.toDouble())
                        put("topP", preset.topP.toDouble())
                        if (preset.topK > 0) put("topK", preset.topK)
                        put("maxOutputTokens", preset.maxTokens.coerceAtLeast(128))
                        if (!omitThinking) {
                            put("thinkingConfig", buildJsonObject {
                                put("includeThoughts", preset.includeThoughtsInUi)
                                if (useBudget) {
                                    val budget = resolveThinkingBudget(thinkingLevel, preset.thinkingBudgetTokens)
                                    put("thinkingBudget", budget)
                                } else {
                                    val gVal = thinkingLevel.geminiValue
                                    if (gVal != null) put("thinkingLevel", gVal)
                                }
                            })
                        }
                    })
                    if (preset.relaxedGeminiSafety && safetyThreshold != "NONE") {
                        put("safetySettings", buildJsonArray {
                            listOf(
                                "HARM_CATEGORY_HARASSMENT",
                                "HARM_CATEGORY_HATE_SPEECH",
                                "HARM_CATEGORY_SEXUALLY_EXPLICIT",
                                "HARM_CATEGORY_DANGEROUS_CONTENT",
                                "HARM_CATEGORY_CIVIC_INTEGRITY"
                            ).forEach { cat ->
                                add(buildJsonObject {
                                    put("category", cat)
                                    put("threshold", safetyThreshold)
                                })
                            }
                        })
                    }
                }
                Request.Builder()
                    .url(endpoint)
                    .addHeader("Content-Type", "application/json")
                    .apply { if (preset.apiKey.isNotBlank()) addHeader("x-goog-api-key", preset.apiKey.trim()) }
                    .post(AppJson.encodeToString(JsonObject.serializer(), bodyJson).toRequestBody(mediaType))
                    .build()
            }

            ProviderType.OPENAI_COMPATIBLE -> {
                val url = buildOpenAiChatUrl(preset.baseUrl)
                val bodyJson = buildJsonObject {
                    put("model", preset.modelName.trim())
                    put("stream", preset.streamingEnabled)
                    put("temperature", preset.temperature.toDouble())
                    put("top_p", preset.topP.toDouble())
                    put("max_tokens", preset.maxTokens.coerceAtLeast(64))
                    if (preset.frequencyPenalty != 0f) put("frequency_penalty", preset.frequencyPenalty.toDouble())
                    if (preset.presencePenalty != 0f) put("presence_penalty", preset.presencePenalty.toDouble())

                    if (!omitThinking) {
                        val openAiEffort = thinkingLevel.openAiValue
                        if (preset.thinkingMode == ThinkingParamMode.GEMINI_LEVEL && thinkingLevel.geminiValue != null) {
                            put("reasoning_effort", thinkingLevel.openAiValue ?: "high")
                        } else if (openAiEffort != null) {
                            put("reasoning_effort", openAiEffort)
                        }
                    }

                    put("messages", buildJsonArray {
                        if (systemPrompt.isNotBlank()) {
                            add(buildJsonObject {
                                put("role", "system")
                                put("content", systemPrompt)
                            })
                        }
                        history.forEach { msg ->
                            val text = applyMacros(msg.content, charName, userName)
                            if (text.isNotBlank()) {
                                add(buildJsonObject {
                                    put("role", if (msg.role == "user") "user" else "assistant")
                                    put("content", text)
                                })
                            }
                        }
                        if (postHistory.isNotBlank()) {
                            add(buildJsonObject {
                                put("role", "system")
                                put("content", postHistory)
                            })
                        }
                        if (isContinue) {
                            add(buildJsonObject {
                                put("role", "user")
                                put("content", "[Continue your previous message seamlessly as $charName.]")
                            })
                        }
                    })
                }
                Request.Builder()
                    .url(url)
                    .addHeader("Content-Type", "application/json")
                    .apply { if (preset.apiKey.isNotBlank()) addHeader("Authorization", "Bearer ${preset.apiKey.trim()}") }
                    .post(AppJson.encodeToString(JsonObject.serializer(), bodyJson).toRequestBody(mediaType))
                    .build()
            }

            ProviderType.ANTHROPIC -> {
                val cleanBase = preset.baseUrl.trim().trimEnd('/')
                val url = if (cleanBase.endsWith("/messages")) cleanBase else "$cleanBase/messages"
                val combinedSystem = if (postHistory.isNotBlank()) "$systemPrompt\n\n$postHistory" else systemPrompt
                val anthropicMsgs = mutableListOf<Pair<String, String>>()
                for (msg in history) {
                    val role = if (msg.role == "user") "user" else "assistant"
                    val text = applyMacros(msg.content, charName, userName)
                    if (text.isBlank()) continue
                    if (anthropicMsgs.isNotEmpty() && anthropicMsgs.last().first == role) {
                        val prev = anthropicMsgs.removeAt(anthropicMsgs.lastIndex)
                        anthropicMsgs.add(role to "${prev.second}\n\n$text")
                    } else {
                        anthropicMsgs.add(role to text)
                    }
                }
                if (anthropicMsgs.firstOrNull()?.first == "assistant") {
                    anthropicMsgs.add(0, "user" to "[Begin roleplay]")
                }
                if (isContinue) {
                    anthropicMsgs.add("user" to "[Continue your previous response seamlessly as $charName.]")
                }

                val bodyJson = buildJsonObject {
                    put("model", preset.modelName.trim())
                    put("stream", preset.streamingEnabled)
                    put("max_tokens", preset.maxTokens.coerceAtLeast(1024))
                    if (omitThinking) {
                        put("temperature", preset.temperature.coerceIn(0f, 1f).toDouble())
                    } else {
                        val budget = resolveThinkingBudget(thinkingLevel, preset.thinkingBudgetTokens)
                            .coerceAtLeast(1024)
                        put("thinking", buildJsonObject {
                            put("type", "enabled")
                            put("budget_tokens", budget)
                        })
                    }
                    put("system", combinedSystem)
                    put("messages", buildJsonArray {
                        anthropicMsgs.forEach { (r, t) ->
                            add(buildJsonObject {
                                put("role", r)
                                put("content", t)
                            })
                        }
                    })
                }
                Request.Builder()
                    .url(url)
                    .addHeader("Content-Type", "application/json")
                    .addHeader("anthropic-version", "2023-06-01")
                    .apply { if (preset.apiKey.isNotBlank()) addHeader("x-api-key", preset.apiKey.trim()) }
                    .post(AppJson.encodeToString(JsonObject.serializer(), bodyJson).toRequestBody(mediaType))
                    .build()
            }
        }
    }

    private fun resolveThinkingBudget(level: ThinkingLevel, customBudget: Int): Int {
        return when (level) {
            ThinkingLevel.AUTO -> if (customBudget > 0) customBudget else -1
            ThinkingLevel.MINIMAL -> 512
            ThinkingLevel.LOW -> 1024
            ThinkingLevel.MEDIUM -> 8192
            ThinkingLevel.HIGH -> 24576
            ThinkingLevel.EXTRA_HIGH -> if (customBudget > 24576) customBudget else 32768
        }
    }

    private fun handleStreamingResponse(
        responseBody: okio.BufferedSource?,
        provider: ProviderType,
        initialNotice: String?,
        onProgress: (String, String, String?) -> Unit,
        onDone: (String, String, String?) -> Unit,
        onFail: (String) -> Unit
    ) {
        if (responseBody == null) {
            onFail("Empty response body.")
            return
        }
        val rawContent = StringBuilder()
        val explicitReasoning = StringBuilder()
        var blockReason: String? = null

        while (!responseBody.exhausted()) {
            val line = responseBody.readUtf8Line() ?: break
            if (line.isBlank() || line.startsWith(":")) continue
            if (!line.startsWith("data:")) continue
            val payload = line.removePrefix("data:").trim()
            if (payload == "[DONE]") break

            val root = runCatching { AppJson.parseToJsonElement(payload).jsonObject }.getOrNull() ?: continue
            root["error"]?.let { err ->
                onFail(err.toString())
                return
            }

            when (provider) {
                ProviderType.GEMINI_NATIVE -> {
                    val candidates = root["candidates"] as? JsonArray
                    val cand0 = candidates?.firstOrNull() as? JsonObject
                    val finish = cand0?.get("finishReason")?.jsonPrimitive?.content
                    if (finish == "SAFETY" || finish == "PROHIBITED_CONTENT" || finish == "RECITATION") {
                        blockReason = finish
                    }
                    val parts = (cand0?.get("content") as? JsonObject)?.get("parts") as? JsonArray
                    parts?.forEach { partEl ->
                        val partObj = partEl as? JsonObject ?: return@forEach
                        val txt = partObj["text"]?.jsonPrimitive?.content.orEmpty()
                        val isThought = partObj["thought"]?.jsonPrimitive?.booleanOrNull == true
                        if (txt.isNotEmpty()) {
                            if (isThought) explicitReasoning.append(txt)
                            else rawContent.append(txt)
                        }
                    }
                }

                ProviderType.OPENAI_COMPATIBLE -> {
                    val choices = root["choices"] as? JsonArray
                    val delta = (choices?.firstOrNull() as? JsonObject)?.get("delta") as? JsonObject
                    val rChunk = delta?.get("reasoning_content")?.let { (it as? JsonPrimitive)?.content }
                        ?: delta?.get("reasoning")?.let { (it as? JsonPrimitive)?.content }
                    if (!rChunk.isNullOrEmpty()) explicitReasoning.append(rChunk)

                    val cChunk = delta?.get("content")?.let { (it as? JsonPrimitive)?.content }
                    if (!cChunk.isNullOrEmpty()) rawContent.append(cChunk)
                }

                ProviderType.ANTHROPIC -> {
                    val type = root["type"]?.jsonPrimitive?.content
                    if (type == "content_block_delta") {
                        val delta = root["delta"] as? JsonObject
                        when (delta?.get("type")?.jsonPrimitive?.content) {
                            "thinking_delta" -> explicitReasoning.append(delta["thinking"]?.jsonPrimitive?.content.orEmpty())
                            "text_delta" -> rawContent.append(delta["text"]?.jsonPrimitive?.content.orEmpty())
                        }
                    }
                }
            }

            val (cleanContent, combinedReasoning) = splitThinkBlocks(rawContent.toString(), explicitReasoning.toString())
            onProgress(cleanContent, combinedReasoning, initialNotice)
        }

        val (finalContent, finalReasoning) = splitThinkBlocks(rawContent.toString(), explicitReasoning.toString())
        if (finalContent.isBlank() && finalReasoning.isBlank()) {
            val msg = if (blockReason != null) {
                "Response blocked by provider ($blockReason)."
            } else {
                "Model returned an empty response."
            }
            onFail(msg)
        } else {
            onDone(finalContent, finalReasoning, initialNotice)
        }
    }

    private fun parseNonStreamingResponse(rawJson: String, provider: ProviderType): Pair<String, String> {
        val root = runCatching { AppJson.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return "" to ""
        return when (provider) {
            ProviderType.GEMINI_NATIVE -> {
                val c = StringBuilder()
                val r = StringBuilder()
                val parts = ((root["candidates"]?.jsonArray?.firstOrNull() as? JsonObject)
                    ?.get("content") as? JsonObject)?.get("parts") as? JsonArray
                parts?.forEach { p ->
                    val obj = p as? JsonObject ?: return@forEach
                    val txt = obj["text"]?.jsonPrimitive?.content.orEmpty()
                    if (obj["thought"]?.jsonPrimitive?.booleanOrNull == true) r.append(txt) else c.append(txt)
                }
                splitThinkBlocks(c.toString(), r.toString())
            }
            ProviderType.OPENAI_COMPATIBLE -> {
                val msg = (root["choices"]?.jsonArray?.firstOrNull() as? JsonObject)?.get("message") as? JsonObject
                val content = (msg?.get("content") as? JsonPrimitive)?.content.orEmpty()
                val reason = (msg?.get("reasoning_content") as? JsonPrimitive)?.content
                    ?: (msg?.get("reasoning") as? JsonPrimitive)?.content.orEmpty()
                splitThinkBlocks(content, reason)
            }
            ProviderType.ANTHROPIC -> {
                val c = StringBuilder()
                val r = StringBuilder()
                val blocks = root["content"] as? JsonArray
                blocks?.forEach { b ->
                    val obj = b as? JsonObject ?: return@forEach
                    when (obj["type"]?.jsonPrimitive?.content) {
                        "thinking" -> r.append(obj["thinking"]?.jsonPrimitive?.content.orEmpty())
                        "text" -> c.append(obj["text"]?.jsonPrimitive?.content.orEmpty())
                    }
                }
                splitThinkBlocks(c.toString(), r.toString())
            }
        }
    }

    private fun splitThinkBlocks(rawContent: String, explicitReasoning: String): Pair<String, String> {
        val startTag = "<think>"
        val endTag = "</think>"
        val idxStart = rawContent.indexOf(startTag)
        if (idxStart == -1) {
            return rawContent to explicitReasoning.trim()
        }
        val idxEnd = rawContent.indexOf(endTag, idxStart + startTag.length)
        return if (idxEnd != -1) {
            val extracted = rawContent.substring(idxStart + startTag.length, idxEnd).trim()
            val cleaned = (rawContent.substring(0, idxStart) + rawContent.substring(idxEnd + endTag.length)).trimStart()
            val mergedReason = listOf(explicitReasoning.trim(), extracted).filter { it.isNotBlank() }.joinToString("\n\n")
            cleaned to mergedReason
        } else {
            val extracted = rawContent.substring(idxStart + startTag.length).trim()
            val visible = rawContent.substring(0, idxStart).trimEnd()
            val mergedReason = listOf(explicitReasoning.trim(), extracted).filter { it.isNotBlank() }.joinToString("\n\n")
            visible to mergedReason
        }
    }

    private fun normalizeGeminiBase(url: String): String {
        val trimmed = url.trim().ifBlank { "https://generativelanguage.googleapis.com/v1beta" }.trimEnd('/')
        return trimmed.substringBefore("/models/")
    }

    private fun buildOpenAiChatUrl(baseUrl: String): String {
        val clean = baseUrl.trim().ifBlank { "https://api.openai.com/v1" }.trimEnd('/')
        return if (clean.endsWith("/chat/completions")) clean else "$clean/chat/completions"
    }

    private fun buildOpenAiModelsUrl(baseUrl: String): String {
        val clean = baseUrl.trim().ifBlank { "https://api.openai.com/v1" }.trimEnd('/')
        return when {
            clean.endsWith("/chat/completions") -> clean.removeSuffix("/chat/completions") + "/models"
            clean.endsWith("/models") -> clean
            else -> "$clean/models"
        }
    }

    private fun extractApiError(body: String, code: Int, fallbackMsg: String): String {
        val parsed = runCatching {
            val obj = AppJson.parseToJsonElement(body).jsonObject
            val errObj = obj["error"]
            when (errObj) {
                is JsonObject -> errObj["message"]?.jsonPrimitive?.content ?: errObj.toString()
                is JsonPrimitive -> errObj.content
                else -> obj["message"]?.jsonPrimitive?.content ?: body
            }
        }.getOrNull()
        val msg = parsed?.takeIf { it.isNotBlank() } ?: fallbackMsg.ifBlank { "HTTP Error" }
        return "HTTP $code: $msg"
    }
}
