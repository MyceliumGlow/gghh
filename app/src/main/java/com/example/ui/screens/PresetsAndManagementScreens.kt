package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.data.local.AppThemeId
import com.example.data.local.BubbleStyle
import com.example.data.local.CharacterEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.ModelPresetEntity
import com.example.data.local.PersonaEntity
import com.example.data.local.ProviderType
import com.example.data.local.ThinkingLevel
import com.example.data.local.ThinkingParamMode
import com.example.ui.components.AvatarImage
import com.example.ui.theme.LocalLoomExtras
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// --- 1. CHAT HISTORY TAB ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsHistoryScreen(
    sessions: List<ChatSessionEntity>,
    characters: List<CharacterEntity>,
    onOpenSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit
) {
    val charMap = remember(characters) { characters.associateBy { it.id } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Saved Chats", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        if (sessions.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "No saved chats yet. Pick a character to start!",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = 16.dp)
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 84.dp)
            ) {
                items(sessions, key = { it.id }) { session ->
                    val char = charMap[session.characterId]
                    val dateStr = remember(session.updatedAt) {
                        SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(session.updatedAt))
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, LocalLoomExtras.current.subtleBorder, RoundedCornerShape(16.dp))
                            .clickable { onOpenSession(session.id) }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarImage(char?.avatarPath, char?.name ?: "?", size = 50.dp, cornerRadius = 14.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        session.title.ifBlank { char?.name ?: "Chat" },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        dateStr,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    session.lastMessagePreview.ifBlank { "Empty chat" },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { onDeleteSession(session.id) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete chat",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// --- 2. MODEL PRESETS TAB & EDITOR ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PresetsScreen(
    presets: List<ModelPresetEntity>,
    activePresetId: String?,
    onSelectActive: (String) -> Unit,
    onEditPreset: (ModelPresetEntity) -> Unit,
    onNewPreset: () -> Unit,
    onDuplicatePreset: (ModelPresetEntity) -> Unit,
    onDeletePreset: (ModelPresetEntity) -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Model Presets", fontWeight = FontWeight.Bold)
                        Text(
                            "Tap a preset to activate • Custom URLs & Thinking supported",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onNewPreset,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_preset_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Add Preset")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            items(presets, key = { it.id }) { preset ->
                val isActive = preset.id == activePresetId
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (isActive) MaterialTheme.colorScheme.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            1.dp,
                            if (isActive) MaterialTheme.colorScheme.primary else LocalLoomExtras.current.subtleBorder,
                            RoundedCornerShape(18.dp)
                        )
                        .clickable { onSelectActive(preset.id) }
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                if (isActive) {
                                    Icon(
                                        Icons.Rounded.CheckCircle,
                                        contentDescription = "Active",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                }
                                Text(
                                    preset.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row {
                                IconButton(onClick = { onEditPreset(preset) }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = "Edit preset", modifier = Modifier.size(19.dp))
                                }
                                IconButton(onClick = { onDuplicatePreset(preset) }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Duplicate preset", modifier = Modifier.size(19.dp))
                                }
                                if (presets.size > 1) {
                                    IconButton(onClick = { onDeletePreset(preset) }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete preset", modifier = Modifier.size(19.dp))
                                    }
                                }
                            }
                        }

                        Text(
                            "${preset.providerType.label} • ${preset.modelName}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PresetChip("Temp ${"%.2f".format(preset.temperature)}")
                            PresetChip("Tokens ${preset.maxTokens}")
                            if (preset.thinkingEnabled) {
                                PresetChip("Think: ${preset.thinkingLevel.label}")
                            }
                        }
                        if (preset.apiKey.isBlank() && preset.providerType == ProviderType.GEMINI_NATIVE) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "API key needed — tap edit icon to add key",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetChip(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PresetEditorScreen(
    existingPreset: ModelPresetEntity?,
    onFetchModels: (ProviderType, String, String, (Result<List<String>>) -> Unit) -> Unit,
    onSave: (ModelPresetEntity) -> Unit,
    onBack: () -> Unit
) {
    var name by remember(existingPreset) { mutableStateOf(existingPreset?.name ?: "My Preset") }
    var provider by remember(existingPreset) { mutableStateOf(existingPreset?.providerType ?: ProviderType.GEMINI_NATIVE) }
    var baseUrl by remember(existingPreset) {
        mutableStateOf(existingPreset?.baseUrl ?: "https://generativelanguage.googleapis.com/v1beta")
    }
    var apiKey by remember(existingPreset) { mutableStateOf(existingPreset?.apiKey.orEmpty()) }
    var showKey by remember { mutableStateOf(false) }
    var modelName by remember(existingPreset) { mutableStateOf(existingPreset?.modelName ?: "gemini-2.5-flash") }
    var customSystemPrompt by remember(existingPreset) { mutableStateOf(existingPreset?.customSystemPrompt.orEmpty()) }
    var postHistoryPrompt by remember(existingPreset) { mutableStateOf(existingPreset?.postHistoryPrompt.orEmpty()) }
    var temperature by remember(existingPreset) { mutableFloatStateOf(existingPreset?.temperature ?: 1.0f) }
    var topP by remember(existingPreset) { mutableFloatStateOf(existingPreset?.topP ?: 0.95f) }
    var topK by remember(existingPreset) { mutableIntStateOf(existingPreset?.topK ?: 0) }
    var maxTokensText by remember(existingPreset) { mutableStateOf((existingPreset?.maxTokens ?: 2048).toString()) }
    var freqPenalty by remember(existingPreset) { mutableFloatStateOf(existingPreset?.frequencyPenalty ?: 0f) }
    var presPenalty by remember(existingPreset) { mutableFloatStateOf(existingPreset?.presencePenalty ?: 0f) }
    var streaming by remember(existingPreset) { mutableStateOf(existingPreset?.streamingEnabled ?: true) }
    var relaxedSafety by remember(existingPreset) { mutableStateOf(existingPreset?.relaxedGeminiSafety ?: true) }

    var thinkingEnabled by remember(existingPreset) { mutableStateOf(existingPreset?.thinkingEnabled ?: true) }
    var thinkingLevel by remember(existingPreset) { mutableStateOf(existingPreset?.thinkingLevel ?: ThinkingLevel.HIGH) }
    var thinkingMode by remember(existingPreset) { mutableStateOf(existingPreset?.thinkingMode ?: ThinkingParamMode.AUTO_SMART) }
    var thinkingBudgetText by remember(existingPreset) { mutableStateOf((existingPreset?.thinkingBudgetTokens ?: 8192).toString()) }
    var includeThoughtsInUi by remember(existingPreset) { mutableStateOf(existingPreset?.includeThoughtsInUi ?: true) }
    var autoDowngrade by remember(existingPreset) { mutableStateOf(existingPreset?.autoDowngradeUnsupportedThinking ?: true) }

    var fetchingModels by remember { mutableStateOf(false) }
    var fetchedModels by remember { mutableStateOf<List<String>?>(null) }
    var fetchError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = { Text(if (existingPreset == null) "New Preset" else "Edit Preset") },
                actions = {
                    Button(
                        enabled = name.isNotBlank() && modelName.isNotBlank(),
                        onClick = {
                            val entity = (existingPreset ?: ModelPresetEntity(name = name.trim())).copy(
                                name = name.trim(),
                                providerType = provider,
                                baseUrl = baseUrl.trim(),
                                apiKey = apiKey.trim(),
                                modelName = modelName.trim(),
                                customSystemPrompt = customSystemPrompt.trim(),
                                postHistoryPrompt = postHistoryPrompt.trim(),
                                temperature = temperature,
                                topP = topP,
                                topK = topK,
                                maxTokens = maxTokensText.toIntOrNull()?.coerceIn(64, 65536) ?: 2048,
                                frequencyPenalty = freqPenalty,
                                presencePenalty = presPenalty,
                                streamingEnabled = streaming,
                                relaxedGeminiSafety = relaxedSafety,
                                thinkingEnabled = thinkingEnabled,
                                thinkingLevel = thinkingLevel,
                                thinkingMode = thinkingMode,
                                thinkingBudgetTokens = thinkingBudgetText.toIntOrNull()?.coerceAtLeast(-1) ?: 8192,
                                includeThoughtsInUi = includeThoughtsInUi,
                                autoDowngradeUnsupportedThinking = autoDowngrade
                            )
                            onSave(entity)
                        },
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .testTag("save_preset_button")
                    ) { Text("Save") }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Preset Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Text("API Provider", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProviderType.entries.forEach { p ->
                    FilterChip(
                        selected = provider == p,
                        onClick = {
                            provider = p
                            if (baseUrl.isBlank() ||
                                baseUrl.contains("generativelanguage.googleapis") ||
                                baseUrl.contains("api.openai.com") ||
                                baseUrl.contains("api.anthropic.com")
                            ) {
                                baseUrl = when (p) {
                                    ProviderType.GEMINI_NATIVE -> "https://generativelanguage.googleapis.com/v1beta"
                                    ProviderType.OPENAI_COMPATIBLE -> "https://api.openai.com/v1"
                                    ProviderType.ANTHROPIC -> "https://api.anthropic.com/v1"
                                }
                            }
                        },
                        label = { Text(p.label) }
                    )
                }
            }

            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                label = { Text("Proxy / Base URL") },
                placeholder = { Text("https://your-proxy.example/v1") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("API Key") },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    IconButton(onClick = { showKey = !showKey }) {
                        Icon(
                            if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (showKey) "Hide key" else "Show key"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text("Model ID") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedButton(
                    enabled = !fetchingModels,
                    onClick = {
                        fetchingModels = true
                        fetchError = null
                        onFetchModels(provider, baseUrl, apiKey) { res ->
                            fetchingModels = false
                            res.onSuccess { fetchedModels = it }
                                .onFailure { fetchError = it.message ?: "Failed to fetch" }
                        }
                    },
                    modifier = Modifier.testTag("fetch_models_button")
                ) {
                    if (fetchingModels) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    }
                    Spacer(Modifier.width(4.dp))
                    Text("Fetch")
                }
            }

            if (fetchError != null) {
                Text(fetchError.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            // Thinking Section
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, LocalLoomExtras.current.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Psychology, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text("Thinking / Reasoning Requests", fontWeight = FontWeight.Bold)
                                Text(
                                    "Send thinking levels & inspect model thoughts",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(checked = thinkingEnabled, onCheckedChange = { thinkingEnabled = it })
                    }

                    if (thinkingEnabled) {
                        Text("Thinking Level", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ThinkingLevel.entries.forEach { lvl ->
                                FilterChip(
                                    selected = thinkingLevel == lvl,
                                    onClick = { thinkingLevel = lvl },
                                    label = { Text(lvl.label) }
                                )
                            }
                        }

                        Text("Request Format", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ThinkingParamMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = thinkingMode == mode,
                                    onClick = { thinkingMode = mode },
                                    label = { Text(mode.label) }
                                )
                            }
                        }

                        if (thinkingMode == ThinkingParamMode.GEMINI_BUDGET || provider == ProviderType.ANTHROPIC) {
                            OutlinedTextField(
                                value = thinkingBudgetText,
                                onValueChange = { thinkingBudgetText = it.filter { c -> c.isDigit() || c == '-' } },
                                label = { Text("Thinking Token Budget (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        ToggleRow(
                            title = "Auto-fit Unsupported Level (e.g. Extra High → High)",
                            subtitle = "Automatically steps down if your Gemini model caps at High",
                            checked = autoDowngrade,
                            onCheckedChange = { autoDowngrade = it }
                        )
                        ToggleRow(
                            title = "Include Thought Summary in Chat UI",
                            subtitle = "Shows a collapsible Thought Process card",
                            checked = includeThoughtsInUi,
                            onCheckedChange = { includeThoughtsInUi = it }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = customSystemPrompt,
                onValueChange = { customSystemPrompt = it },
                label = { Text("Custom System Prompt / Jailbreak") },
                minLines = 3,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = postHistoryPrompt,
                onValueChange = { postHistoryPrompt = it },
                label = { Text("Post-History Prompt (Optional)") },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )

            // Sampling Parameters
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, LocalLoomExtras.current.subtleBorder, RoundedCornerShape(16.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Generation Parameters", fontWeight = FontWeight.Bold)

                    LabeledSlider("Temperature", temperature, 0f..2f, "%.2f") { temperature = it }
                    LabeledSlider("Top-P", topP, 0.05f..1f, "%.2f") { topP = it }
                    LabeledSlider("Frequency Penalty", freqPenalty, -2f..2f, "%.2f") { freqPenalty = it }
                    LabeledSlider("Presence Penalty", presPenalty, -2f..2f, "%.2f") { presPenalty = it }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = maxTokensText,
                            onValueChange = { maxTokensText = it.filter { c -> c.isDigit() } },
                            label = { Text("Max Tokens") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = if (topK <= 0) "" else topK.toString(),
                            onValueChange = { topK = it.toIntOrNull() ?: 0 },
                            label = { Text("Top-K (0=auto)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    ToggleRow("Stream Responses", "Live word-by-word generation", streaming) { streaming = it }
                    if (provider == ProviderType.GEMINI_NATIVE) {
                        ToggleRow("Relaxed Gemini Safety", "Sends OFF / BLOCK_NONE thresholds", relaxedSafety) {
                            relaxedSafety = it
                        }
                    }
                }
            }

            Spacer(Modifier.height(36.dp))
        }
    }

    fetchedModels?.let { models ->
        AlertDialog(
            onDismissRequest = { fetchedModels = null },
            title = { Text("Select Model (${models.size})") },
            text = {
                LazyColumn(modifier = Modifier.height(320.dp)) {
                    items(models) { id ->
                        Text(
                            text = id,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    modelName = id
                                    fetchedModels = null
                                }
                                .padding(vertical = 12.dp, horizontal = 4.dp)
                        )
                        HorizontalDivider(color = LocalLoomExtras.current.subtleBorder)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { fetchedModels = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun LabeledSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    format: String,
    onChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodySmall)
            Text(format.format(value), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

// --- 3. PERSONAS & SETTINGS TAB ---
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsAndPersonasScreen(
    settings: AppSettings,
    personas: List<PersonaEntity>,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    onSavePersona: (PersonaEntity) -> Unit,
    onSetDefaultPersona: (String) -> Unit,
    onDeletePersona: (PersonaEntity) -> Unit,
    onSaveAvatarFromUri: (Uri, (String?) -> Unit) -> Unit,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit
) {
    var editingPersona by remember { mutableStateOf<PersonaEntity?>(null) }
    var creatingPersona by remember { mutableStateOf(false) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) onExportBackup(uri) }

    val importBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportBackup(uri) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Settings & Personas", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .widthIn(max = 720.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Personas Section
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, LocalLoomExtras.current.subtleBorder, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Your Personas", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = { creatingPersona = true }) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add")
                        }
                    }

                    personas.forEach { persona ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarImage(persona.avatarPath, persona.name, size = 40.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(persona.name, fontWeight = FontWeight.SemiBold)
                                    if (persona.isDefault) {
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            "DEFAULT",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                if (persona.description.isNotBlank()) {
                                    Text(
                                        persona.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (!persona.isDefault) {
                                IconButton(onClick = { onSetDefaultPersona(persona.id) }) {
                                    Icon(Icons.Rounded.Star, contentDescription = "Set Default", modifier = Modifier.size(18.dp))
                                }
                            }
                            IconButton(onClick = { editingPersona = persona }) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Edit persona", modifier = Modifier.size(18.dp))
                            }
                            if (personas.size > 1) {
                                IconButton(onClick = { onDeletePersona(persona) }) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete persona", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }
            }

            // Theme & Appearance
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, LocalLoomExtras.current.subtleBorder, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Theme & Aesthetic", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppThemeId.entries.forEach { t ->
                            FilterChip(
                                selected = settings.themeId == t,
                                onClick = { onUpdateSettings { it.copy(themeId = t) } },
                                label = { Text(t.label) }
                            )
                        }
                    }

                    Text("Chat Layout", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BubbleStyle.entries.forEach { style ->
                            FilterChip(
                                selected = settings.bubbleStyle == style,
                                onClick = { onUpdateSettings { it.copy(bubbleStyle = style) } },
                                label = { Text(style.label) }
                            )
                        }
                    }

                    LabeledSlider(
                        label = "Message Font Size",
                        value = settings.fontSizeSp,
                        range = 13f..20f,
                        format = "%.1f sp"
                    ) { size -> onUpdateSettings { it.copy(fontSizeSp = size) } }

                    ToggleRow(
                        "Highlight *Actions* & \"Dialogue\"",
                        "Styles roleplay prose automatically",
                        settings.highlightRoleplayText
                    ) { v -> onUpdateSettings { it.copy(highlightRoleplayText = v) } }

                    ToggleRow(
                        "Show Thought Process Boxes",
                        "Display collapsible thinking blocks in chat",
                        settings.showThoughtProcess
                    ) { v -> onUpdateSettings { it.copy(showThoughtProcess = v) } }

                    ToggleRow(
                        "Auto-scroll While Streaming",
                        "Keep newest generated lines in view",
                        settings.autoScrollStreaming
                    ) { v -> onUpdateSettings { it.copy(autoScrollStreaming = v) } }

                    ToggleRow(
                        "Show Timestamps",
                        "Display message times next to sender names",
                        settings.showTimestamps
                    ) { v -> onUpdateSettings { it.copy(showTimestamps = v) } }

                    LabeledSlider(
                        label = "Context Memory (Messages)",
                        value = settings.contextMessageLimit.toFloat(),
                        range = 10f..100f,
                        format = "%.0f msgs"
                    ) { v -> onUpdateSettings { it.copy(contextMessageLimit = v.toInt()) } }
                }
            }

            // Local Backup / Restore
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, LocalLoomExtras.current.subtleBorder, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Local Data & Backups", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "All characters, personas, presets, and chat history live locally on your device.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { exportBackupLauncher.launch("LoomRP-Backup.json") },
                            modifier = Modifier.weight(1f)
                        ) { Text("Export Backup") }
                        OutlinedButton(
                            onClick = { importBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.weight(1f)
                        ) { Text("Restore Backup") }
                    }
                }
            }

            Spacer(Modifier.height(84.dp))
        }
    }

    if (creatingPersona || editingPersona != null) {
        PersonaEditorDialog(
            persona = editingPersona,
            onSaveAvatarFromUri = onSaveAvatarFromUri,
            onSave = { saved ->
                onSavePersona(saved)
                creatingPersona = false
                editingPersona = null
            },
            onDismiss = {
                creatingPersona = false
                editingPersona = null
            }
        )
    }
}

@Composable
private fun PersonaEditorDialog(
    persona: PersonaEntity?,
    onSaveAvatarFromUri: (Uri, (String?) -> Unit) -> Unit,
    onSave: (PersonaEntity) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(persona) { mutableStateOf(persona?.name.orEmpty()) }
    var description by remember(persona) { mutableStateOf(persona?.description.orEmpty()) }
    var avatarPath by remember(persona) { mutableStateOf(persona?.avatarPath) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onSaveAvatarFromUri(uri) { saved -> if (saved != null) avatarPath = saved }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (persona == null) "New Persona" else "Edit Persona") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .clickable {
                                picker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                        contentAlignment = Alignment.BottomEnd
                    ) {
                        AvatarImage(avatarPath, name.ifBlank { "?" }, size = 56.dp)
                        Icon(
                            Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "Pick persona avatar",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Persona Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Appearance / Background / Pronouns") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank(),
                onClick = {
                    val saved = (persona ?: PersonaEntity(name = name.trim())).copy(
                        name = name.trim(),
                        description = description.trim(),
                        avatarPath = avatarPath
                    )
                    onSave(saved)
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
