package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.model.NavDestination
import com.example.ui.components.CompactMiniPlayerBar
import com.example.ui.components.VoiceForgeBrandMark
import com.example.ui.screens.CreateVoiceoverScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VoiceLibraryScreen
import com.example.ui.theme.CharcoalSurface
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.VioletContainer
import com.example.viewmodel.VoiceForgeViewModel

private data class NavTabSpec(
    val destination: NavDestination,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val studioTabs = listOf(
    NavTabSpec(NavDestination.DASHBOARD, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    NavTabSpec(NavDestination.CREATE, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    NavTabSpec(NavDestination.VOICES, Icons.Rounded.RecordVoiceOver, Icons.Outlined.RecordVoiceOver),
    NavTabSpec(NavDestination.PROJECTS, Icons.Rounded.Folder, Icons.Outlined.Folder),
    NavTabSpec(NavDestination.HISTORY, Icons.Rounded.History, Icons.Outlined.History),
    NavTabSpec(NavDestination.SETTINGS, Icons.Rounded.Settings, Icons.Outlined.Settings)
)

@Composable
fun VoiceForgeApp(
    viewModel: VoiceForgeViewModel = viewModel()
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: NavDestination.DASHBOARD.route

    val editor by viewModel.editor.collectAsStateWithLifecycle()
    val generation by viewModel.generation.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val history by viewModel.downloadHistory.collectAsStateWithLifecycle()
    val allVoices by viewModel.allVoices.collectAsStateWithLifecycle()
    val filteredVoices by viewModel.filteredVoices.collectAsStateWithLifecycle()
    val filters by viewModel.voiceFilters.collectAsStateWithLifecycle()
    val previewingVoiceId by viewModel.previewingVoiceId.collectAsStateWithLifecycle()
    val voiceDesigner by viewModel.voiceDesigner.collectAsStateWithLifecycle()
    val pendingExport by viewModel.pendingExport.collectAsStateWithLifecycle()

    val favoriteVoices = remember(allVoices) { allVoices.filter { it.isFavorite } }
    val customVoicesCount = remember(allVoices) {
        allVoices.count { it.source == com.example.data.model.VoiceSource.CUSTOM_AI }
    }
    var openDesignerTrigger by remember { mutableIntStateOf(0) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Zero-permission SAF launcher for importing TXT scripts
    val importTxtLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importScriptFromUri(uri)
        }
    }

    // Zero-permission SAF launcher for saving WAV / M4A audio files
    val exportWavLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/wav")
    ) { uri ->
        val req = pendingExport
        viewModel.consumePendingExport()
        if (uri != null && req != null) {
            viewModel.completeExportToUri(uri, req)
        }
    }

    val exportM4aLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/mp4")
    ) { uri ->
        val req = pendingExport
        viewModel.consumePendingExport()
        if (uri != null && req != null) {
            viewModel.completeExportToUri(uri, req)
        }
    }

    LaunchedEffect(pendingExport) {
        val req = pendingExport ?: return@LaunchedEffect
        when (req.format) {
            com.example.data.model.ExportFormat.WAV -> exportWavLauncher.launch(req.suggestedFileName)
            com.example.data.model.ExportFormat.M4A -> exportM4aLauncher.launch(req.suggestedFileName)
        }
    }

    val navigateTo: (NavDestination) -> Unit = { dest ->
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianBg, CharcoalSurface.copy(alpha = 0.92f), ObsidianBg)
                )
            )
    ) {
        val useSidebarRail = maxWidth >= 680.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useSidebarRail) {
                    Column(
                        modifier = Modifier
                            .background(CharcoalSurface.copy(alpha = 0.96f))
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        if (currentRoute != NavDestination.CREATE.route && playback.activeAudioPath != null) {
                            CompactMiniPlayerBar(
                                playback = playback,
                                onPlayPause = viewModel::togglePlayPause,
                                onOpenStudio = { navigateTo(NavDestination.CREATE) }
                            )
                        }
                        NavigationBar(
                            containerColor = CharcoalSurface,
                            tonalElevation = 0.dp
                        ) {
                            // Show all 6 compact tabs cleanly on mobile
                            studioTabs.forEach { tab ->
                                val selected = currentRoute == tab.destination.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(tab.destination) },
                                    modifier = Modifier.testTag("nav_${tab.destination.route}"),
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.destination.label
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.destination.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = ElectricBlue,
                                        selectedTextColor = TextPrimary,
                                        unselectedIconColor = TextMuted,
                                        unselectedTextColor = TextMuted,
                                        indicatorColor = VioletContainer
                                    )
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useSidebarRail) {
                    NavigationRail(
                        containerColor = CharcoalSurface,
                        modifier = Modifier.fillMaxHeight().width(88.dp),
                        header = {
                            Spacer(modifier = Modifier.height(12.dp))
                            VoiceForgeBrandMark(compact = true)
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    ) {
                        studioTabs.forEach { tab ->
                            val selected = currentRoute == tab.destination.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(tab.destination) },
                                modifier = Modifier.testTag("rail_${tab.destination.route}"),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.destination.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.destination.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricBlue,
                                    selectedTextColor = TextPrimary,
                                    unselectedIconColor = TextMuted,
                                    unselectedTextColor = TextMuted,
                                    indicatorColor = VioletContainer
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    NavHost(
                        navController = navController,
                        startDestination = NavDestination.DASHBOARD.route
                    ) {
                        composable(NavDestination.DASHBOARD.route) {
                            DashboardScreen(
                                diagnostics = diagnostics,
                                projects = projects,
                                favoriteVoices = favoriteVoices,
                                previewingVoiceId = previewingVoiceId,
                                totalAvailableVoices = allVoices.size,
                                customVoicesCount = customVoicesCount,
                                onCreateNew = {
                                    viewModel.startNewProject()
                                    navigateTo(NavDestination.CREATE)
                                },
                                onOpenVoices = { navigateTo(NavDestination.VOICES) },
                                onOpenVoiceDesigner = {
                                    openDesignerTrigger++
                                    navigateTo(NavDestination.VOICES)
                                },
                                onOpenProjects = { navigateTo(NavDestination.PROJECTS) },
                                onOpenSettings = { navigateTo(NavDestination.SETTINGS) },
                                onOpenProject = { project ->
                                    viewModel.openProject(project)
                                    navigateTo(NavDestination.CREATE)
                                },
                                onPreviewVoice = viewModel::previewVoice,
                                onUseVoice = { voice ->
                                    viewModel.selectDefaultVoice(voice.id)
                                    navigateTo(NavDestination.CREATE)
                                }
                            )
                        }

                        composable(NavDestination.CREATE.route) {
                            CreateVoiceoverScreen(
                                editor = editor,
                                generation = generation,
                                playback = playback,
                                diagnostics = diagnostics,
                                settings = settings,
                                voices = allVoices,
                                onTitleChange = viewModel::updateScriptTitle,
                                onScriptChange = viewModel::updateScriptText,
                                onSpeedChange = viewModel::updateSpeechSpeed,
                                onPitchChange = viewModel::updateSpeechPitch,
                                onChunkSizeChange = viewModel::updateChunkSize,
                                onToggleConsistency = { lock ->
                                    viewModel.updateSettings { it.copy(enforceProjectVoiceConsistency = lock) }
                                },
                                onSelectDefaultVoice = viewModel::selectDefaultVoice,
                                onApplyVoiceToAll = viewModel::applyVoiceToAllParagraphs,
                                onSetParagraphVoice = viewModel::setParagraphVoiceOverride,
                                onNewProject = viewModel::startNewProject,
                                onLoadSample = viewModel::loadSampleCreatorScript,
                                onClearScript = viewModel::clearScript,
                                onImportTxt = { importTxtLauncher.launch(arrayOf("text/plain", "text/*")) },
                                onOpenVoiceLibrary = { navigateTo(NavDestination.VOICES) },
                                onGenerate = viewModel::generateVoiceover,
                                onPauseGeneration = viewModel::pauseGeneration,
                                onResumeGeneration = viewModel::resumeGeneration,
                                onCancelGeneration = viewModel::cancelGeneration,
                                onRetryParagraph = viewModel::retrySingleParagraph,
                                onPreviewParagraph = viewModel::playParagraphPreview,
                                onPlayPause = viewModel::togglePlayPause,
                                onSeek = viewModel::seekPlayback,
                                onPlaybackSpeedChange = viewModel::setPlaybackSpeed,
                                onVolumeChange = viewModel::setPlaybackVolume,
                                onExport = viewModel::requestExportCurrentProject,
                                onRetryEngine = viewModel::retryTtsEngineInit
                            )
                        }

                        composable(NavDestination.VOICES.route) {
                            VoiceLibraryScreen(
                                allVoices = allVoices,
                                filteredVoices = filteredVoices,
                                selectedVoiceId = editor.defaultVoiceId,
                                filters = filters,
                                diagnostics = diagnostics,
                                previewingVoiceId = previewingVoiceId,
                                voiceDesigner = voiceDesigner,
                                openDesignerTrigger = openDesignerTrigger,
                                onFiltersChange = viewModel::updateVoiceFilters,
                                onToggleFavorite = viewModel::toggleFavoriteVoice,
                                onPreviewVoice = viewModel::previewVoice,
                                onSelectVoice = { voice ->
                                    viewModel.selectDefaultVoice(voice.id)
                                    navigateTo(NavDestination.CREATE)
                                },
                                onReloadVoices = viewModel::refreshVoicesAndDiagnostics,
                                onGenerateCustomVoicePreview = viewModel::generateCustomVoicePreview,
                                onReplayCustomVoicePreview = viewModel::replayCustomVoicePreview,
                                onSaveCustomVoice = { name, base, gender, accent, style, prompt, sample, onDone ->
                                    viewModel.saveCustomVoice(
                                        name = name,
                                        baseVoiceName = base,
                                        genderTag = gender,
                                        accentTag = accent,
                                        styleTag = style,
                                        stylePrompt = prompt,
                                        sampleText = sample,
                                        onSaved = { onDone() }
                                    )
                                },
                                onDeleteCustomVoice = viewModel::deleteCustomVoice,
                                onResetVoiceDesigner = viewModel::resetVoiceDesigner
                            )
                        }

                        composable(NavDestination.PROJECTS.route) {
                            ProjectsScreen(
                                projects = projects,
                                onCreateNew = {
                                    viewModel.startNewProject()
                                    navigateTo(NavDestination.CREATE)
                                },
                                onOpenProject = { project ->
                                    viewModel.openProject(project)
                                    navigateTo(NavDestination.CREATE)
                                },
                                onRenameProject = viewModel::renameProject,
                                onDeleteProject = viewModel::deleteProject
                            )
                        }

                        composable(NavDestination.HISTORY.route) {
                            HistoryScreen(
                                history = history,
                                onReExport = viewModel::requestReExportFromHistory,
                                onDeleteEntry = viewModel::deleteHistoryEntry,
                                onClearAll = viewModel::clearAllHistory,
                                onGoCreate = { navigateTo(NavDestination.CREATE) }
                            )
                        }

                        composable(NavDestination.SETTINGS.route) {
                            SettingsScreen(
                                settings = settings,
                                diagnostics = diagnostics,
                                onUpdateSettings = viewModel::updateSettings,
                                onSwitchEngine = viewModel::switchTtsEngine,
                                onClearPreviews = viewModel::clearCachedPreviews,
                                onClearAllAudio = viewModel::clearAllGeneratedAudio,
                                onRefreshDiagnostics = viewModel::refreshStorageDiagnostics
                            )
                        }
                    }
                }
            }
        }
    }
}
