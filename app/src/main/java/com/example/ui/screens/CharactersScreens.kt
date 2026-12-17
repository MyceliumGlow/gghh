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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CharacterEntity
import com.example.data.local.ChatSessionEntity
import com.example.data.local.PersonaEntity
import com.example.ui.components.AvatarImage
import com.example.ui.theme.LocalLoomExtras

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CharactersHubScreen(
    characters: List<CharacterEntity>,
    personas: List<PersonaEntity>,
    sessions: List<ChatSessionEntity>,
    onCreateCharacter: () -> Unit,
    onEditCharacter: (CharacterEntity) -> Unit,
    onDeleteCharacter: (CharacterEntity) -> Unit,
    onImportCardUri: (Uri) -> Unit,
    onExportPng: (CharacterEntity, Uri) -> Unit,
    onExportJson: (CharacterEntity, Uri) -> Unit,
    onStartNewChat: (character: CharacterEntity, personaId: String?, greetingIndex: Int) -> Unit,
    onResumeSession: (String) -> Unit,
    onQuickCreatePersona: (name: String, desc: String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var selectedCharacterForStart by remember { mutableStateOf<CharacterEntity?>(null) }
    var characterPendingExportPng by remember { mutableStateOf<CharacterEntity?>(null) }
    var characterPendingExportJson by remember { mutableStateOf<CharacterEntity?>(null) }
    var characterPendingDelete by remember { mutableStateOf<CharacterEntity?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onImportCardUri(uri)
    }

    val exportPngLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        val c = characterPendingExportPng
        if (uri != null && c != null) onExportPng(c, uri)
        characterPendingExportPng = null
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val c = characterPendingExportJson
        if (uri != null && c != null) onExportJson(c, uri)
        characterPendingExportJson = null
    }

    val filtered = remember(characters, searchQuery) {
        if (searchQuery.isBlank()) characters
        else {
            val q = searchQuery.trim().lowercase()
            characters.filter {
                it.name.lowercase().contains(q) ||
                    it.tagline.lowercase().contains(q) ||
                    it.tags.any { t -> t.lowercase().contains(q) }
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("LoomRP", fontWeight = FontWeight.Bold)
                        Text(
                            "${characters.size} character${if (characters.size == 1) "" else "s"} stored locally",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            importLauncher.launch(arrayOf("image/png", "application/json", "*/*"))
                        },
                        modifier = Modifier.testTag("import_card_button")
                    ) {
                        Icon(Icons.Rounded.FileUpload, contentDescription = "Import card", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Import Card")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onCreateCharacter,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("create_character_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create Character")
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search characters or tags...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = "Search") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .testTag("character_search_input")
            )
            Spacer(Modifier.height(12.dp))

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            if (characters.isEmpty()) "No characters yet" else "No matching characters",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Tap + to build one or Import Card (PNG / JSON).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 96.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                ) {
                    items(filtered, key = { it.id }) { character ->
                        val charSessions = sessions.filter { it.characterId == character.id }
                        var menuOpen by remember { mutableStateOf(false) }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    1.dp,
                                    LocalLoomExtras.current.subtleBorder,
                                    RoundedCornerShape(18.dp)
                                )
                                .clickable { selectedCharacterForStart = character }
                                .testTag("character_card_${character.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                AvatarImage(
                                    path = character.avatarPath,
                                    name = character.name,
                                    size = 64.dp,
                                    cornerRadius = 16.dp
                                )
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = character.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Box {
                                            IconButton(
                                                onClick = { menuOpen = true },
                                                modifier = Modifier.testTag("character_menu_${character.id}")
                                            ) {
                                                Icon(
                                                    Icons.Rounded.MoreVert,
                                                    contentDescription = "Character options",
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = menuOpen,
                                                onDismissRequest = { menuOpen = false }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("Edit Character") },
                                                    leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                                    onClick = {
                                                        menuOpen = false
                                                        onEditCharacter(character)
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Export PNG Card") },
                                                    leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                                                    onClick = {
                                                        menuOpen = false
                                                        characterPendingExportPng = character
                                                        exportPngLauncher.launch("${character.name.replace(" ", "_")}.png")
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Export JSON Card") },
                                                    leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                                                    onClick = {
                                                        menuOpen = false
                                                        characterPendingExportJson = character
                                                        exportJsonLauncher.launch("${character.name.replace(" ", "_")}.json")
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = {
                                                        Text("Delete", color = MaterialTheme.colorScheme.error)
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            Icons.Rounded.DeleteOutline,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.error
                                                        )
                                                    },
                                                    onClick = {
                                                        menuOpen = false
                                                        characterPendingDelete = character
                                                    }
                                                )
                                            }
                                        }
                                    }

                                    val sub = character.tagline.ifBlank {
                                        character.description.ifBlank { character.personality }
                                    }
                                    if (sub.isNotBlank()) {
                                        Text(
                                            text = sub,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    Spacer(Modifier.height(8.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (character.firstMessages.size > 1) {
                                            MiniBadge("${character.firstMessages.size} Greetings")
                                        }
                                        if (charSessions.isNotEmpty()) {
                                            MiniBadge("${charSessions.size} Saved Chat${if (charSessions.size > 1) "s" else ""}")
                                        }
                                        character.tags.take(3).forEach { tag ->
                                            MiniBadge(tag)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedCharacterForStart?.let { char ->
        StartChatPersonaSheet(
            character = char,
            personas = personas,
            existingSessions = sessions.filter { it.characterId == char.id },
            onStartNewChat = { personaId, greetingIdx ->
                selectedCharacterForStart = null
                onStartNewChat(char, personaId, greetingIdx)
            },
            onResumeSession = { sessionId ->
                selectedCharacterForStart = null
                onResumeSession(sessionId)
            },
            onQuickCreatePersona = onQuickCreatePersona,
            onEditCharacter = {
                selectedCharacterForStart = null
                onEditCharacter(char)
            },
            onDismiss = { selectedCharacterForStart = null }
        )
    }

    characterPendingDelete?.let { char ->
        AlertDialog(
            onDismissRequest = { characterPendingDelete = null },
            title = { Text("Delete ${char.name}?") },
            text = { Text("This deletes the character and all saved chats with them.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteCharacter(char)
                        characterPendingDelete = null
                    }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { characterPendingDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun MiniBadge(text: String) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartChatPersonaSheet(
    character: CharacterEntity,
    personas: List<PersonaEntity>,
    existingSessions: List<ChatSessionEntity>,
    onStartNewChat: (personaId: String?, greetingIndex: Int) -> Unit,
    onResumeSession: (String) -> Unit,
    onQuickCreatePersona: (name: String, desc: String) -> Unit,
    onEditCharacter: () -> Unit,
    onDismiss: () -> Unit
) {
    val defaultPersona = personas.firstOrNull { it.isDefault } ?: personas.firstOrNull()
    var selectedPersonaId by remember(personas) { mutableStateOf(defaultPersona?.id) }
    val greetings = character.firstMessages.filter { it.isNotBlank() }.ifEmpty { listOf("") }
    var greetingIndex by remember { mutableIntStateOf(0) }
    var showQuickPersonaDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AvatarImage(character.avatarPath, character.name, size = 56.dp, cornerRadius = 14.dp)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(character.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    if (character.tagline.isNotBlank()) {
                        Text(
                            character.tagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2
                        )
                    }
                }
                IconButton(onClick = onEditCharacter) {
                    Icon(Icons.Rounded.Edit, contentDescription = "Edit Character")
                }
            }

            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Choose Your Persona",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = { showQuickPersonaDialog = true }) {
                    Icon(Icons.Rounded.PersonAdd, contentDescription = "Create persona", modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New")
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                personas.forEach { p ->
                    val selected = p.id == selectedPersonaId
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                RoundedCornerShape(14.dp)
                            )
                            .clickable { selectedPersonaId = p.id }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AvatarImage(p.avatarPath, p.name, size = 26.dp)
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(p.name, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                if (p.description.isNotBlank()) {
                                    Text(
                                        p.description.take(28),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                            if (selected) {
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    Icons.Rounded.Check,
                                    contentDescription = "Selected",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            if (greetings.size > 1) {
                Spacer(Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Starting Greeting (${greetingIndex + 1} / ${greetings.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row {
                        IconButton(
                            onClick = {
                                greetingIndex = if (greetingIndex == 0) greetings.lastIndex else greetingIndex - 1
                            }
                        ) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous greeting")
                        }
                        IconButton(
                            onClick = {
                                greetingIndex = if (greetingIndex == greetings.lastIndex) 0 else greetingIndex + 1
                            }
                        ) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Next greeting")
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = greetings[greetingIndex],
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Spacer(Modifier.height(18.dp))
            Button(
                onClick = { onStartNewChat(selectedPersonaId, greetingIndex) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("start_roleplay_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Start New Roleplay", fontWeight = FontWeight.SemiBold)
            }

            if (existingSessions.isNotEmpty()) {
                Spacer(Modifier.height(18.dp))
                HorizontalDivider(color = LocalLoomExtras.current.subtleBorder)
                Spacer(Modifier.height(12.dp))
                Text(
                    "Continue Saved Chat",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                existingSessions.take(4).forEach { s ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { onResumeSession(s.id) }
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(s.title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            if (s.lastMessagePreview.isNotBlank()) {
                                Text(
                                    s.lastMessagePreview,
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

    if (showQuickPersonaDialog) {
        var pName by remember { mutableStateOf("") }
        var pDesc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showQuickPersonaDialog = false },
            title = { Text("Quick Create Persona") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = pName,
                        onValueChange = { pName = it },
                        label = { Text("Persona Name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = pDesc,
                        onValueChange = { pDesc = it },
                        label = { Text("Appearance / Traits") },
                        minLines = 3
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (pName.isNotBlank()) {
                            onQuickCreatePersona(pName.trim(), pDesc.trim())
                            showQuickPersonaDialog = false
                        }
                    }
                ) { Text("Create") }
            },
            dismissButton = {
                TextButton(onClick = { showQuickPersonaDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CharacterEditorScreen(
    existingCharacter: CharacterEntity?,
    onSaveAvatarFromUri: (Uri, (String?) -> Unit) -> Unit,
    onSave: (CharacterEntity) -> Unit,
    onBack: () -> Unit
) {
    var name by remember(existingCharacter) { mutableStateOf(existingCharacter?.name.orEmpty()) }
    var tagline by remember(existingCharacter) { mutableStateOf(existingCharacter?.tagline.orEmpty()) }
    var avatarPath by remember(existingCharacter) { mutableStateOf(existingCharacter?.avatarPath) }
    var description by remember(existingCharacter) { mutableStateOf(existingCharacter?.description.orEmpty()) }
    var personality by remember(existingCharacter) { mutableStateOf(existingCharacter?.personality.orEmpty()) }
    var scenario by remember(existingCharacter) { mutableStateOf(existingCharacter?.scenario.orEmpty()) }
    var exampleDialogue by remember(existingCharacter) { mutableStateOf(existingCharacter?.exampleDialogue.orEmpty()) }
    var systemPromptOverride by remember(existingCharacter) { mutableStateOf(existingCharacter?.systemPromptOverride.orEmpty()) }
    var postHistory by remember(existingCharacter) { mutableStateOf(existingCharacter?.postHistoryInstructions.orEmpty()) }
    var creatorNotes by remember(existingCharacter) { mutableStateOf(existingCharacter?.creatorNotes.orEmpty()) }
    var tagsText by remember(existingCharacter) {
        mutableStateOf(existingCharacter?.tags?.joinToString(", ").orEmpty())
    }

    val greetings = remember(existingCharacter) {
        mutableStateListOf<String>().apply {
            val init = existingCharacter?.firstMessages?.ifEmpty { listOf("") } ?: listOf("")
            addAll(init)
        }
    }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onSaveAvatarFromUri(uri) { saved ->
                if (saved != null) avatarPath = saved
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                title = {
                    Text(if (existingCharacter == null) "Create Character" else "Edit Character")
                },
                actions = {
                    Button(
                        enabled = name.isNotBlank(),
                        onClick = {
                            val tags = tagsText.split(",").map { it.trim() }.filter { it.isNotBlank() }
                            val entity = (existingCharacter ?: CharacterEntity(name = name.trim())).copy(
                                name = name.trim(),
                                tagline = tagline.trim(),
                                avatarPath = avatarPath,
                                description = description.trim(),
                                personality = personality.trim(),
                                scenario = scenario.trim(),
                                exampleDialogue = exampleDialogue.trim(),
                                firstMessages = greetings.toList().ifEmpty { listOf("") },
                                systemPromptOverride = systemPromptOverride.trim(),
                                postHistoryInstructions = postHistory.trim(),
                                creatorNotes = creatorNotes.trim(),
                                tags = tags
                            )
                            onSave(entity)
                        },
                        modifier = Modifier
                            .padding(end = 10.dp)
                            .testTag("save_character_button")
                    ) {
                        Text("Save")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable {
                            avatarPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("pick_character_avatar"),
                    contentAlignment = Alignment.BottomEnd
                ) {
                    AvatarImage(avatarPath, name.ifBlank { "?" }, size = 84.dp, cornerRadius = 20.dp)
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(4.dp).size(24.dp)
                    ) {
                        Icon(
                            Icons.Rounded.AddPhotoAlternate,
                            contentDescription = "Pick Photo",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(4.dp)
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Character Name *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("character_name_input")
                    )
                    OutlinedTextField(
                        value = tagline,
                        onValueChange = { tagline = it },
                        label = { Text("Short Tagline / Subtitle") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Text(
                "Tip: Use {{char}} and {{user}} anywhere below — they auto-fill with names.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description / Appearance & Backstory") },
                minLines = 3,
                maxLines = 8,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = personality,
                onValueChange = { personality = it },
                label = { Text("Personality") },
                minLines = 2,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = scenario,
                onValueChange = { scenario = it },
                label = { Text("Scenario") },
                minLines = 2,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "First Messages (${greetings.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(onClick = { greetings.add("") }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Greeting")
                }
            }

            greetings.forEachIndexed { idx, text ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, LocalLoomExtras.current.subtleBorder, RoundedCornerShape(14.dp))
                        .padding(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (idx == 0) "Primary First Message (#1)" else "Alternate Greeting #${idx + 1}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        if (greetings.size > 1) {
                            IconButton(
                                onClick = { greetings.removeAt(idx) }
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove greeting", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                    OutlinedTextField(
                        value = text,
                        onValueChange = { greetings[idx] = it },
                        placeholder = { Text("*Actions* and \"dialogue\" to start the roleplay...") },
                        minLines = 3,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Example Dialogue",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AssistChip(
                            onClick = {
                                val prefix = if (exampleDialogue.isBlank()) "" else "\n"
                                exampleDialogue += "$prefix<START>\n{{user}}: \n{{char}}: "
                            },
                            label = { Text("+ <START>") }
                        )
                    }
                }
                OutlinedTextField(
                    value = exampleDialogue,
                    onValueChange = { exampleDialogue = it },
                    placeholder = { Text("<START>\n{{user}}: Hi!\n{{char}}: *Smiles faintly.* Hello.") },
                    minLines = 3,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = tagsText,
                onValueChange = { tagsText = it },
                label = { Text("Tags (comma separated)") },
                placeholder = { Text("Fantasy, Slow Burn, Cozy") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = systemPromptOverride,
                onValueChange = { systemPromptOverride = it },
                label = { Text("Character System Prompt Override (Optional)") },
                minLines = 2,
                maxLines = 5,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = postHistory,
                onValueChange = { postHistory = it },
                label = { Text("Post-History Instructions (Optional)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = creatorNotes,
                onValueChange = { creatorNotes = it },
                label = { Text("Creator Notes (Not sent to AI)") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(36.dp))
        }
    }
}
