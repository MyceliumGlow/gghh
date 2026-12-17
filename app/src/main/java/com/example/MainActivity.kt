package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.local.PersonaEntity
import com.example.ui.MainViewModel
import com.example.ui.screens.CharacterEditorScreen
import com.example.ui.screens.CharactersHubScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ChatsHistoryScreen
import com.example.ui.screens.PresetEditorScreen
import com.example.ui.screens.PresetsScreen
import com.example.ui.screens.SettingsAndPersonasScreen
import com.example.ui.theme.LoomTheme
import kotlinx.serialization.Serializable

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            LoomRootApp()
        }
    }
}

@Serializable
data object CharactersRoute

@Serializable
data object ChatsRoute

@Serializable
data object PresetsRoute

@Serializable
data object SettingsRoute

@Serializable
data class CharEditorRoute(val id: String? = null)

@Serializable
data class PresetEditorRoute(val id: String? = null)

@Serializable
data class ChatRoute(val sessionId: String)

@Composable
fun LoomRootApp(vm: MainViewModel = viewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val characters by vm.characters.collectAsStateWithLifecycle()
    val personas by vm.personas.collectAsStateWithLifecycle()
    val presets by vm.presets.collectAsStateWithLifecycle()
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    val activePreset by vm.activePreset.collectAsStateWithLifecycle()
    val chatUiState by vm.chatUiState.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        vm.toastEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val isCharacters = currentDest?.hasRoute<CharactersRoute>() == true
    val isChats = currentDest?.hasRoute<ChatsRoute>() == true
    val isPresets = currentDest?.hasRoute<PresetsRoute>() == true
    val isSettings = currentDest?.hasRoute<SettingsRoute>() == true
    val showBottomBar = isCharacters || isChats || isPresets || isSettings

    LoomTheme(themeId = settings.themeId) {
        Scaffold(
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showBottomBar) {
                    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                        NavigationBarItem(
                            selected = isCharacters,
                            onClick = {
                                navController.navigate(CharactersRoute) {
                                    popUpTo(CharactersRoute) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.Rounded.Group, contentDescription = "Characters") },
                            label = { Text("Characters") }
                        )
                        NavigationBarItem(
                            selected = isChats,
                            onClick = {
                                navController.navigate(ChatsRoute) {
                                    popUpTo(CharactersRoute) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = "Chats") },
                            label = { Text("Chats") }
                        )
                        NavigationBarItem(
                            selected = isPresets,
                            onClick = {
                                navController.navigate(PresetsRoute) {
                                    popUpTo(CharactersRoute) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.Rounded.Tune, contentDescription = "Presets") },
                            label = { Text("Presets") }
                        )
                        NavigationBarItem(
                            selected = isSettings,
                            onClick = {
                                navController.navigate(SettingsRoute) {
                                    popUpTo(CharactersRoute) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(Icons.Rounded.Settings, contentDescription = "Settings") },
                            label = { Text("Settings") }
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(modifier = Modifier.padding(innerPadding)) {
                NavHost(
                    navController = navController,
                    startDestination = CharactersRoute
                ) {
                    composable<CharactersRoute> {
                        CharactersHubScreen(
                            characters = characters,
                            personas = personas,
                            sessions = sessions,
                            onCreateCharacter = { navController.navigate(CharEditorRoute()) },
                            onEditCharacter = { char ->
                                navController.navigate(CharEditorRoute(id = char.id))
                            },
                            onDeleteCharacter = vm::deleteCharacter,
                            onImportCardUri = { uri -> vm.importCharacterCard(uri) },
                            onExportPng = vm::exportCharacterPngToUri,
                            onExportJson = vm::exportCharacterJsonToUri,
                            onStartNewChat = { char, personaId, greetingIdx ->
                                vm.startNewChat(char, personaId, greetingIdx) { newSessionId ->
                                    navController.navigate(ChatRoute(sessionId = newSessionId))
                                }
                            },
                            onResumeSession = { sessionId ->
                                navController.navigate(ChatRoute(sessionId = sessionId))
                            },
                            onQuickCreatePersona = { name, desc ->
                                vm.savePersona(PersonaEntity(name = name, description = desc))
                            }
                        )
                    }

                    composable<ChatsRoute> {
                        ChatsHistoryScreen(
                            sessions = sessions,
                            characters = characters,
                            onOpenSession = { id -> navController.navigate(ChatRoute(sessionId = id)) },
                            onDeleteSession = vm::deleteSession
                        )
                    }

                    composable<PresetsRoute> {
                        PresetsScreen(
                            presets = presets,
                            activePresetId = activePreset?.id,
                            onSelectActive = vm::selectActivePreset,
                            onEditPreset = { preset ->
                                navController.navigate(PresetEditorRoute(id = preset.id))
                            },
                            onNewPreset = { navController.navigate(PresetEditorRoute()) },
                            onDuplicatePreset = vm::duplicatePreset,
                            onDeletePreset = vm::deletePreset
                        )
                    }

                    composable<SettingsRoute> {
                        SettingsAndPersonasScreen(
                            settings = settings,
                            personas = personas,
                            onUpdateSettings = vm::updateSettings,
                            onSavePersona = vm::savePersona,
                            onSetDefaultPersona = vm::setDefaultPersona,
                            onDeletePersona = vm::deletePersona,
                            onSaveAvatarFromUri = vm::saveAvatarFromUri,
                            onExportBackup = vm::exportFullBackupToUri,
                            onImportBackup = vm::importFullBackupFromUri
                        )
                    }

                    composable<CharEditorRoute> { entry ->
                        val route = entry.toRoute<CharEditorRoute>()
                        val existing = characters.firstOrNull { it.id == route.id }
                        CharacterEditorScreen(
                            existingCharacter = existing,
                            onSaveAvatarFromUri = vm::saveAvatarFromUri,
                            onSave = { entity ->
                                vm.saveCharacter(entity) { navController.popBackStack() }
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<PresetEditorRoute> { entry ->
                        val route = entry.toRoute<PresetEditorRoute>()
                        val existing = presets.firstOrNull { it.id == route.id }
                        PresetEditorScreen(
                            existingPreset = existing,
                            onFetchModels = vm::fetchModels,
                            onSave = { saved ->
                                vm.savePreset(saved, activate = existing == null)
                                navController.popBackStack()
                            },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable<ChatRoute> { entry ->
                        val route = entry.toRoute<ChatRoute>()
                        val sessionId = route.sessionId
                        val session = sessions.firstOrNull { it.id == sessionId }
                        val character = characters.firstOrNull { it.id == session?.characterId }
                        val persona = personas.firstOrNull { it.id == session?.personaId }
                            ?: personas.firstOrNull { it.isDefault }
                        val messages by vm.observeMessages(sessionId)
                            .collectAsStateWithLifecycle(initialValue = emptyList())

                        ChatScreen(
                            session = session,
                            character = character,
                            persona = persona,
                            personas = personas,
                            presets = presets,
                            activePreset = activePreset,
                            messages = messages,
                            chatUiState = chatUiState,
                            settings = settings,
                            onBack = {
                                vm.stopGeneration()
                                navController.popBackStack()
                            },
                            onSendMessage = { text -> vm.sendUserMessage(sessionId, text) },
                            onEditMessage = vm::editMessage,
                            onSwitchVariant = vm::switchMessageVariant,
                            onDeleteMessage = vm::deleteMessage,
                            onRewindFromMessage = vm::deleteMessagesFrom,
                            onRegenerate = { vm.regenerateLastAssistant(sessionId) },
                            onContinue = { vm.continueLastAssistant(sessionId) },
                            onStopGenerating = vm::stopGeneration,
                            onDismissError = vm::dismissChatError,
                            onSelectPreset = { vm.selectActivePreset(it.id) },
                            onNavigateToPresets = { navController.navigate(PresetsRoute) },
                            onChangePersona = { pId -> vm.updateSessionPersona(sessionId, pId) },
                            onResetChat = { vm.clearChatToGreeting(sessionId) },
                            onCopyToast = { vm.emitToast("Copied to clipboard") }
                        )
                    }
                }
            }
        }
    }
}
