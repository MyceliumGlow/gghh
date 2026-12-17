package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.AppSettings
import com.example.data.local.BubbleStyle
import com.example.data.local.CharacterEntity
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.ModelPresetEntity
import com.example.data.local.PersonaEntity
import com.example.ui.ActiveChatUiState
import com.example.ui.components.AvatarImage
import com.example.ui.components.QuickPresetSwitcherSheet
import com.example.ui.components.ThinkingCollapsibleBox
import com.example.ui.components.formatRoleplayAnnotatedString
import com.example.ui.theme.LocalLoomExtras
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    session: ChatSessionEntity?,
    character: CharacterEntity?,
    persona: PersonaEntity?,
    personas: List<PersonaEntity>,
    presets: List<ModelPresetEntity>,
    activePreset: ModelPresetEntity?,
    messages: List<ChatMessageEntity>,
    chatUiState: ActiveChatUiState,
    settings: AppSettings,
    onBack: () -> Unit,
    onSendMessage: (String) -> Unit,
    onEditMessage: (ChatMessageEntity, String) -> Unit,
    onSwitchVariant: (ChatMessageEntity, Int) -> Unit,
    onDeleteMessage: (ChatMessageEntity) -> Unit,
    onRewindFromMessage: (ChatMessageEntity) -> Unit,
    onRegenerate: () -> Unit,
    onContinue: () -> Unit,
    onStopGenerating: () -> Unit,
    onDismissError: () -> Unit,
    onSelectPreset: (ModelPresetEntity) -> Unit,
    onNavigateToPresets: () -> Unit,
    onChangePersona: (String) -> Unit,
    onResetChat: () -> Unit,
    onCopyToast: () -> Unit
) {
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current

    var inputText by remember { mutableStateOf("") }
    var editingMessage by remember { mutableStateOf<ChatMessageEntity?>(null) }
    var menuMessage by remember { mutableStateOf<ChatMessageEntity?>(null) }
    var showPresetSheet by remember { mutableStateOf(false) }
    var showPersonaSheet by remember { mutableStateOf(false) }
    var showTopMenu by remember { mutableStateOf(false) }

    val totalItems = messages.size + if (chatUiState.isGenerating) 1 else 0
    LaunchedEffect(totalItems, chatUiState.streamingContent.length) {
        if (settings.autoScrollStreaming && totalItems > 0) {
            listState.animateScrollToItem(totalItems - 1)
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AvatarImage(
                            path = character?.avatarPath,
                            name = character?.name ?: "?",
                            size = 38.dp,
                            cornerRadius = 11.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = character?.name ?: "Roleplay",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = buildString {
                                    append(activePreset?.name ?: "No Preset")
                                    if (activePreset?.thinkingEnabled == true) {
                                        append(" • Think:${activePreset.thinkingLevel.label}")
                                    }
                                    if (persona != null) {
                                        append(" • As ${persona.name}")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showPresetSheet = true },
                        modifier = Modifier.testTag("chat_preset_button")
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = "Switch Model Preset")
                    }
                    Box {
                        IconButton(onClick = { showTopMenu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Chat Options")
                        }
                        DropdownMenu(
                            expanded = showTopMenu,
                            onDismissRequest = { showTopMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Switch Persona") },
                                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                                onClick = {
                                    showTopMenu = false
                                    showPersonaSheet = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Continue Reply") },
                                leadingIcon = { Icon(Icons.Rounded.FastForward, contentDescription = null) },
                                onClick = {
                                    showTopMenu = false
                                    onContinue()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Reset to Greeting") },
                                leadingIcon = { Icon(Icons.Rounded.RestartAlt, contentDescription = null) },
                                onClick = {
                                    showTopMenu = false
                                    onResetChat()
                                }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f)
                )
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .border(
                        width = 0.5.dp,
                        color = LocalLoomExtras.current.subtleBorder
                    )
                    .navigationBarsPadding()
                    .imePadding()
            ) {
                AnimatedVisibility(visible = chatUiState.thinkingNotice != null) {
                    Text(
                        text = chatUiState.thinkingNotice.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                }

                AnimatedVisibility(visible = chatUiState.errorBanner != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = chatUiState.errorBanner.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onDismissError) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Dismiss error",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text("Reply as ${persona?.name ?: "yourself"}...") },
                        maxLines = 5,
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )
                    Spacer(Modifier.width(8.dp))
                    if (chatUiState.isGenerating) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.2f),
                            modifier = Modifier
                                .size(48.dp)
                                .clickable { onStopGenerating() }
                                .testTag("stop_generation_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Rounded.Stop,
                                    contentDescription = "Stop generating",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    } else {
                        val canSend = inputText.isNotBlank()
                        Surface(
                            shape = CircleShape,
                            color = if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier
                                .size(48.dp)
                                .clickable(enabled = canSend) {
                                    val msg = inputText
                                    inputText = ""
                                    onSendMessage(msg)
                                }
                                .testTag("send_message_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send message",
                                    tint = if (canSend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            itemsIndexed(messages, key = { _, m -> m.id }) { idx, msg ->
                val isLastAssistant = idx == messages.lastIndex && msg.role == "assistant"
                val variants = msg.parsedVariants()
                MessageRow(
                    message = msg,
                    senderName = if (msg.role == "user") (persona?.name ?: "You") else (character?.name ?: "Bot"),
                    senderAvatar = if (msg.role == "user") persona?.avatarPath else character?.avatarPath,
                    variantCount = variants.size,
                    activeVariantIndex = msg.activeVariantIndex,
                    isLastAssistant = isLastAssistant && !chatUiState.isGenerating,
                    settings = settings,
                    onEdit = { editingMessage = msg },
                    onLongPress = { menuMessage = msg },
                    onPrevVariant = {
                        val prev = if (msg.activeVariantIndex <= 0) variants.lastIndex else msg.activeVariantIndex - 1
                        onSwitchVariant(msg, prev)
                    },
                    onNextVariant = {
                        val next = if (msg.activeVariantIndex >= variants.lastIndex) 0 else msg.activeVariantIndex + 1
                        onSwitchVariant(msg, next)
                    },
                    onRegenerate = onRegenerate,
                    onContinue = onContinue
                )
            }

            if (chatUiState.isGenerating) {
                item(key = "streaming_live") {
                    StreamingMessageRow(
                        charName = character?.name ?: "Bot",
                        charAvatar = character?.avatarPath,
                        content = chatUiState.streamingContent,
                        reasoning = chatUiState.streamingReasoning,
                        settings = settings
                    )
                }
            }
        }
    }

    editingMessage?.let { target ->
        var draft by remember(target.id) { mutableStateOf(target.content) }
        AlertDialog(
            onDismissRequest = { editingMessage = null },
            title = {
                Text(if (target.role == "user") "Edit Your Message" else "Edit Bot Message")
            },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    minLines = 5,
                    maxLines = 14,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onEditMessage(target, draft)
                        editingMessage = null
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { editingMessage = null }) { Text("Cancel") }
            }
        )
    }

    menuMessage?.let { target ->
        ModalBottomSheet(
            onDismissRequest = { menuMessage = null },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(bottom = 24.dp)) {
                SheetActionItem(Icons.Rounded.Edit, "Edit Message") {
                    menuMessage = null
                    editingMessage = target
                }
                SheetActionItem(Icons.Rounded.ContentCopy, "Copy Text") {
                    clipboard.setText(AnnotatedString(target.content))
                    menuMessage = null
                    onCopyToast()
                }
                if (target.orderIndex > 0) {
                    SheetActionItem(Icons.Rounded.RestartAlt, "Rewind Chat to Here") {
                        menuMessage = null
                        onRewindFromMessage(target)
                    }
                    SheetActionItem(
                        Icons.Rounded.DeleteOutline,
                        "Delete This Message",
                        tint = MaterialTheme.colorScheme.error
                    ) {
                        menuMessage = null
                        onDeleteMessage(target)
                    }
                }
            }
        }
    }

    if (showPresetSheet) {
        QuickPresetSwitcherSheet(
            presets = presets,
            activePresetId = activePreset?.id,
            onSelect = onSelectPreset,
            onManagePresets = onNavigateToPresets,
            onDismiss = { showPresetSheet = false }
        )
    }

    if (showPersonaSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPersonaSheet = false },
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp).padding(bottom = 24.dp)) {
                Text("Switch Active Persona", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.size(10.dp))
                personas.forEach { p ->
                    val selected = p.id == session?.personaId
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable {
                                onChangePersona(p.id)
                                showPersonaSheet = false
                            }
                    ) {
                        Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            AvatarImage(p.avatarPath, p.name, size = 34.dp)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(p.name, fontWeight = FontWeight.SemiBold)
                                if (p.description.isNotBlank()) {
                                    Text(
                                        p.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageRow(
    message: ChatMessageEntity,
    senderName: String,
    senderAvatar: String?,
    variantCount: Int,
    activeVariantIndex: Int,
    isLastAssistant: Boolean,
    settings: AppSettings,
    onEdit: () -> Unit,
    onLongPress: () -> Unit,
    onPrevVariant: () -> Unit,
    onNextVariant: () -> Unit,
    onRegenerate: () -> Unit,
    onContinue: () -> Unit
) {
    val isUser = message.role == "user"
    val extras = LocalLoomExtras.current
    val isStory = settings.bubbleStyle == BubbleStyle.STORY

    val bubbleBg = when {
        isStory -> Color.Transparent
        isUser -> extras.userBubble
        else -> extras.botBubble
    }

    val horizontalAlign = if (!isStory && isUser) Alignment.End else Alignment.Start

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = horizontalAlign
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            if (!isUser || isStory) {
                AvatarImage(senderAvatar, senderName, size = 24.dp, cornerRadius = 8.dp)
            }
            Text(
                text = senderName,
                style = MaterialTheme.typography.labelMedium,
                color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            if (settings.showTimestamps) {
                val timeStr = remember(message.createdAt) {
                    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.createdAt))
                }
                Text(timeStr, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = onEdit) {
                Icon(
                    Icons.Rounded.Edit,
                    contentDescription = "Edit message",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .then(
                    if (isStory) Modifier.fillMaxWidth()
                    else Modifier.widthIn(max = 335.dp)
                )
                .clip(
                    if (isStory) RoundedCornerShape(10.dp)
                    else RoundedCornerShape(
                        topStart = if (isUser) 18.dp else 6.dp,
                        topEnd = if (isUser) 6.dp else 18.dp,
                        bottomStart = 18.dp,
                        bottomEnd = 18.dp
                    )
                )
                .background(bubbleBg)
                .then(
                    if (!isStory) Modifier.border(
                        1.dp,
                        extras.subtleBorder,
                        RoundedCornerShape(
                            topStart = if (isUser) 18.dp else 6.dp,
                            topEnd = if (isUser) 6.dp else 18.dp,
                            bottomStart = 18.dp,
                            bottomEnd = 18.dp
                        )
                    ) else Modifier
                )
                .combinedClickable(
                    onClick = {},
                    onLongClick = onLongPress
                )
                .padding(horizontal = if (isStory) 6.dp else 14.dp, vertical = 10.dp)
        ) {
            if (settings.showThoughtProcess && message.reasoning.isNotBlank()) {
                ThinkingCollapsibleBox(
                    reasoning = message.reasoning,
                    isStreaming = false,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            val styled = formatRoleplayAnnotatedString(
                text = message.content,
                highlightEnabled = settings.highlightRoleplayText
            )
            Text(
                text = styled,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = settings.fontSizeSp.sp,
                    lineHeight = (settings.fontSizeSp * 1.45f).sp
                )
            )
        }

        if (!isUser && (variantCount > 1 || isLastAssistant)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(top = 4.dp, start = 4.dp)
            ) {
                if (variantCount > 1) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onPrevVariant) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous variant", modifier = Modifier.size(18.dp))
                            }
                            Text(
                                "${activeVariantIndex + 1} / $variantCount",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 2.dp)
                            )
                            IconButton(onClick = onNextVariant) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = "Next variant", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                if (isLastAssistant) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onRegenerate() }
                            .testTag("regenerate_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Regenerate", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Regenerate", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onContinue() }
                            .testTag("continue_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.FastForward, contentDescription = "Continue", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Continue", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StreamingMessageRow(
    charName: String,
    charAvatar: String?,
    content: String,
    reasoning: String,
    settings: AppSettings
) {
    val extras = LocalLoomExtras.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
        ) {
            AvatarImage(charAvatar, charName, size = 24.dp, cornerRadius = 8.dp)
            Text(
                "$charName • typing...",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        Column(
            modifier = Modifier
                .widthIn(max = 335.dp)
                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp))
                .background(if (settings.bubbleStyle == BubbleStyle.STORY) Color.Transparent else extras.botBubble)
                .border(
                    1.dp,
                    if (settings.bubbleStyle == BubbleStyle.STORY) Color.Transparent else extras.subtleBorder,
                    RoundedCornerShape(topStart = 6.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
                )
                .padding(14.dp)
        ) {
            if (settings.showThoughtProcess && reasoning.isNotBlank()) {
                ThinkingCollapsibleBox(
                    reasoning = reasoning,
                    isStreaming = true,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }
            val displayText = if (content.isBlank() && reasoning.isBlank()) "..." else content
            Text(
                text = formatRoleplayAnnotatedString(displayText, settings.highlightRoleplayText),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = settings.fontSizeSp.sp,
                    lineHeight = (settings.fontSizeSp * 1.45f).sp
                )
            )
        }
    }
}

@Composable
private fun SheetActionItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = tint, style = MaterialTheme.typography.bodyLarge)
    }
}
