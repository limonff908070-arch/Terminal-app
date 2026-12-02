package com.example.ui

import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import java.util.Locale
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountTree
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BlurOff
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.FolderZip
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.model.AppLanguage
import com.example.model.AppScreen
import com.example.model.toCopyableBugReportText
import com.example.model.toCopyableFeatureAnalysisText
import com.example.model.toCopyableGuidelinesText
import com.example.model.toCopyableProjectAnalysisText
import com.example.model.toCopyableRunGuideText
import com.example.ui.components.ApiKeySettingsPanel
import com.example.ui.components.BugFixerInputPanel
import com.example.ui.components.BugFixerOutputPanel
import com.example.ui.components.CodeRainBackground
import com.example.ui.components.CommandLibraryPanel
import com.example.ui.components.FeatureExplorerInputPanel
import com.example.ui.components.FeatureExplorerOutputPanel
import com.example.ui.components.GuidelinesOutputPanel
import com.example.ui.components.InputWorkspacePanel
import com.example.ui.components.ProjectAnalyzerInputPanel
import com.example.ui.components.ProjectAnalyzerOutputPanel
import com.example.ui.components.ProjectRunnerInputPanel
import com.example.ui.components.ProjectRunnerOutputPanel
import com.example.ui.components.SqlDatabaseBottomSheet
import com.example.util.copyAndLaunchTermux
import com.example.util.copyToClipboard
import com.example.util.shareTextContent
import kotlinx.coroutines.launch

@Composable
fun TermuxAidScreen(
    suppressBackgroundRain: Boolean = false,
    viewModel: TermuxAidViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val baseContext = LocalContext.current
    val baseConfiguration = LocalConfiguration.current

    val localizedSetup = remember(state.appLanguage, baseContext, baseConfiguration) {
        val locale = Locale.forLanguageTag(state.appLanguage.tag)
        val config = Configuration(baseConfiguration).apply {
            setLocale(locale)
        }
        val configContext = baseContext.createConfigurationContext(config)
        val wrappedContext = object : ContextWrapper(baseContext) {
            override fun getResources(): Resources = configContext.resources
        }
        config to wrappedContext
    }

    CompositionLocalProvider(
        LocalConfiguration provides localizedSetup.first,
        LocalContext provides localizedSetup.second
    ) {
        TermuxAidScreenBody(
            suppressBackgroundRain = suppressBackgroundRain,
            state = state,
            viewModel = viewModel
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TermuxAidScreenBody(
    suppressBackgroundRain: Boolean,
    state: TermuxAidScreenState,
    viewModel: TermuxAidViewModel
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    var showHistorySheet by remember { mutableStateOf(false) }

    val troubleshooterFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onFilePicked(context, uri)
        }
    }

    val runnerFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onRunnerFilePicked(context, uri)
        }
    }

    val bugFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onBugFilePicked(context, uri)
        }
    }

    val featureFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onFeatureFilePicked(context, uri)
        }
    }

    val projectZipPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.onProjectZipPicked(context, uri)
        }
    }

    val projectMultiFilesPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.onProjectFilesPicked(context, uris)
        }
    }

    fun showMessage(msg: String) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    val saveFixedFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        if (uri != null) {
            viewModel.saveFixedFileToUri(context, uri) { success, errMsg ->
                if (success) {
                    showMessage(context.getString(R.string.msg_fixed_file_saved))
                } else {
                    showMessage(errMsg ?: "Could not save fixed file.")
                }
            }
        }
    }

    val savePromptFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            viewModel.savePromptFileToUri(context, uri) { success, errMsg ->
                if (success) {
                    showMessage(context.getString(R.string.msg_prompt_file_saved))
                } else {
                    showMessage(errMsg ?: "Could not save prompt file.")
                }
            }
        }
    }

    BackHandler(enabled = drawerState.isOpen) {
        scope.launch { drawerState.close() }
    }

    BackHandler(enabled = state.currentScreen != AppScreen.TROUBLESHOOT && !drawerState.isOpen) {
        viewModel.onNavigateTo(AppScreen.TROUBLESHOOT)
    }

    fun handleCopyCommand(cmd: String) {
        copyToClipboard(context, "Termux Command", cmd)
        showMessage(context.getString(R.string.msg_copied))
    }

    fun handleCopyAndOpenTermux(cmd: String) {
        val launched = copyAndLaunchTermux(context, cmd)
        if (launched) {
            showMessage(context.getString(R.string.msg_termux_opened))
        } else {
            showMessage(context.getString(R.string.msg_termux_not_installed))
        }
    }

    fun handlePasteFromClipboard() {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val text = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
        if (!text.isNullOrBlank()) {
            viewModel.onAppendTerminalSample(text)
        } else {
            showMessage(context.getString(R.string.msg_clipboard_empty))
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = MaterialTheme.colorScheme.surface,
                drawerContentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)),
                            modifier = Modifier.size(40.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.Terminal,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.menu_header_title),
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.app_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    NavigationDrawerItem(
                        selected = state.currentScreen == AppScreen.TROUBLESHOOT,
                        onClick = {
                            scope.launch { drawerState.snapTo(DrawerValue.Closed) }
                            viewModel.onNavigateTo(AppScreen.TROUBLESHOOT)
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.BugReport,
                                contentDescription = null
                            )
                        },
                        label = {
                            Column {
                                Text(
                                    text = stringResource(R.string.menu_item_troubleshooter),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = stringResource(R.string.menu_item_troubleshooter_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.testTag("drawer_troubleshoot_button")
                    )

                    NavigationDrawerItem(
                        selected = state.currentScreen == AppScreen.PROJECT_RUNNER,
                        onClick = {
                            scope.launch { drawerState.snapTo(DrawerValue.Closed) }
                            viewModel.onNavigateTo(AppScreen.PROJECT_RUNNER)
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.RocketLaunch,
                                contentDescription = null
                            )
                        },
                        label = {
                            Column {
                                Text(
                                    text = stringResource(R.string.menu_item_project_runner),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = stringResource(R.string.menu_item_project_runner_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.testTag("drawer_project_runner_button")
                    )

                    NavigationDrawerItem(
                        selected = state.currentScreen == AppScreen.BUG_FIXER,
                        onClick = {
                            scope.launch { drawerState.snapTo(DrawerValue.Closed) }
                            viewModel.onNavigateTo(AppScreen.BUG_FIXER)
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.AutoFixHigh,
                                contentDescription = null
                            )
                        },
                        label = {
                            Column {
                                Text(
                                    text = stringResource(R.string.menu_item_bug_fixer),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = stringResource(R.string.menu_item_bug_fixer_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.testTag("drawer_bug_fixer_button")
                    )

                    NavigationDrawerItem(
                        selected = state.currentScreen == AppScreen.FEATURE_EXPLORER,
                        onClick = {
                            scope.launch { drawerState.snapTo(DrawerValue.Closed) }
                            viewModel.onNavigateTo(AppScreen.FEATURE_EXPLORER)
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.AccountTree,
                                contentDescription = null
                            )
                        },
                        label = {
                            Column {
                                Text(
                                    text = stringResource(R.string.menu_item_feature_explorer),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = stringResource(R.string.menu_item_feature_explorer_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.testTag("drawer_feature_explorer_button")
                    )

                    NavigationDrawerItem(
                        selected = state.currentScreen == AppScreen.COMMAND_LIBRARY,
                        onClick = {
                            scope.launch { drawerState.snapTo(DrawerValue.Closed) }
                            viewModel.onNavigateTo(AppScreen.COMMAND_LIBRARY)
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.LibraryBooks,
                                contentDescription = null
                            )
                        },
                        label = {
                            Column {
                                Text(
                                    text = stringResource(R.string.menu_item_command_library),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = stringResource(R.string.menu_item_command_library_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.testTag("drawer_command_library_button")
                    )

                    NavigationDrawerItem(
                        selected = state.currentScreen == AppScreen.PROJECT_ANALYZER,
                        onClick = {
                            scope.launch { drawerState.snapTo(DrawerValue.Closed) }
                            viewModel.onNavigateTo(AppScreen.PROJECT_ANALYZER)
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.FolderZip,
                                contentDescription = null
                            )
                        },
                        label = {
                            Column {
                                Text(
                                    text = stringResource(R.string.menu_item_project_analyzer),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = stringResource(R.string.menu_item_project_analyzer_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.testTag("drawer_project_analyzer_button")
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    NavigationDrawerItem(
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.snapTo(DrawerValue.Closed) }
                            showHistorySheet = true
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Storage,
                                contentDescription = null
                            )
                        },
                        label = {
                            val totalRows = state.history.size + state.sqlWorkspaceRecords.size
                            Column {
                                Text(
                                    text = stringResource(R.string.sql_sheet_title),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "$totalRows saved rows in SQLite",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            unselectedIconColor = MaterialTheme.colorScheme.secondary,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.testTag("drawer_sql_database_button")
                    )

                    NavigationDrawerItem(
                        selected = state.currentScreen == AppScreen.API_SETTINGS,
                        onClick = {
                            scope.launch { drawerState.snapTo(DrawerValue.Closed) }
                            viewModel.onNavigateTo(AppScreen.API_SETTINGS)
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null
                            )
                        },
                        label = {
                            Column {
                                Text(
                                    text = stringResource(R.string.menu_item_api_settings),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${state.activeProviderConfig.provider.shortBadge} • ${state.activeProviderConfig.modelName}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedIconColor = MaterialTheme.colorScheme.primary,
                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            unselectedTextColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.testTag("drawer_api_settings_button")
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Translate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = stringResource(R.string.app_language_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AppLanguage.entries.forEach { lang ->
                                    val selected = lang == state.appLanguage
                                    FilterChip(
                                        selected = selected,
                                        onClick = {
                                            viewModel.onAppLanguageSelected(lang)
                                            scope.launch { drawerState.snapTo(DrawerValue.Closed) }
                                            showMessage(
                                                if (lang == AppLanguage.BANGLA) {
                                                    "অ্যাপের ভাষা বাংলা করা হয়েছে"
                                                } else {
                                                    "App language switched to English"
                                                }
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = lang.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.primary,
                                            containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.7f),
                                            labelColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = selected,
                                            borderColor = MaterialTheme.colorScheme.outline,
                                            selectedBorderColor = MaterialTheme.colorScheme.primary
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("drawer_lang_${lang.name.lowercase()}_button")
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            CodeRainBackground(enabled = state.codeRainEnabled && !suppressBackgroundRain)

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.navigationBarsPadding()
                    )
                },
                topBar = {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.72f),
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        ),
                        navigationIcon = {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Menu,
                                    contentDescription = stringResource(R.string.action_open_menu),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        },
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                    ),
                                    modifier = Modifier.size(34.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = when (state.currentScreen) {
                                                AppScreen.TROUBLESHOOT -> Icons.Rounded.Terminal
                                                AppScreen.PROJECT_RUNNER -> Icons.Rounded.RocketLaunch
                                                AppScreen.BUG_FIXER -> Icons.Rounded.AutoFixHigh
                                                AppScreen.FEATURE_EXPLORER -> Icons.Rounded.AccountTree
                                                AppScreen.COMMAND_LIBRARY -> Icons.Rounded.LibraryBooks
                                                AppScreen.API_SETTINGS -> Icons.Rounded.Key
                                                AppScreen.PROJECT_ANALYZER -> Icons.Rounded.FolderZip
                                            },
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = when (state.currentScreen) {
                                            AppScreen.TROUBLESHOOT -> stringResource(R.string.app_name)
                                            AppScreen.PROJECT_RUNNER -> stringResource(R.string.runner_page_title)
                                            AppScreen.BUG_FIXER -> stringResource(R.string.bug_page_title)
                                            AppScreen.FEATURE_EXPLORER -> stringResource(R.string.feature_page_title)
                                            AppScreen.COMMAND_LIBRARY -> stringResource(R.string.command_page_title)
                                            AppScreen.API_SETTINGS -> stringResource(R.string.api_page_title)
                                            AppScreen.PROJECT_ANALYZER -> stringResource(R.string.project_analyzer_page_title)
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = when (state.currentScreen) {
                                            AppScreen.TROUBLESHOOT -> stringResource(R.string.app_subtitle)
                                            AppScreen.PROJECT_RUNNER -> stringResource(R.string.menu_item_project_runner_desc)
                                            AppScreen.BUG_FIXER -> stringResource(R.string.menu_item_bug_fixer_desc)
                                            AppScreen.FEATURE_EXPLORER -> stringResource(R.string.menu_item_feature_explorer_desc)
                                            AppScreen.COMMAND_LIBRARY -> stringResource(R.string.menu_item_command_library_desc)
                                            AppScreen.API_SETTINGS -> stringResource(R.string.menu_item_api_settings_desc)
                                            AppScreen.PROJECT_ANALYZER -> stringResource(R.string.menu_item_project_analyzer_desc)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { showHistorySheet = true },
                                modifier = Modifier.testTag("sql_database_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Storage,
                                    contentDescription = stringResource(R.string.action_sql_database),
                                    tint = if (state.history.isNotEmpty() || state.sqlWorkspaceRecords.isNotEmpty()) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                            IconButton(
                                onClick = viewModel::onToggleCodeRain,
                                modifier = Modifier.testTag("toggle_rain_button")
                            ) {
                                Icon(
                                    imageVector = if (state.codeRainEnabled) Icons.Rounded.BlurOn else Icons.Rounded.BlurOff,
                                    contentDescription = stringResource(R.string.action_toggle_rain),
                                    tint = if (state.codeRainEnabled) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    )
                }
            ) { innerPadding ->
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    val isWideScreen = remember(maxWidth) { maxWidth >= 840.dp }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .imePadding()
                    ) {

                    when (state.currentScreen) {
                        AppScreen.TROUBLESHOOT -> {
                            TroubleshootContent(
                                isWideScreen = isWideScreen,
                                state = state,
                                onPickFileClick = { troubleshooterFilePicker.launch(arrayOf("*/*")) },
                                onClearFile = viewModel::onClearFile,
                                onManualSnippetChange = viewModel::onManualSnippetChange,
                                onTerminalInputChange = viewModel::onTerminalInputChange,
                                onPasteTerminalClick = ::handlePasteFromClipboard,
                                onClearTerminalClick = viewModel::onClearTerminalInput,
                                onAppendTemplate = viewModel::onAppendTerminalSample,
                                onLanguageSelected = viewModel::onLanguageSelected,
                                onAnalyzeClick = viewModel::analyzeIssue,
                                onCopyCommand = ::handleCopyCommand,
                                onCopyFullGuidelines = { res ->
                                    copyToClipboard(
                                        context,
                                        "Termux Guidelines",
                                        res.toCopyableGuidelinesText()
                                    )
                                    showMessage(context.getString(R.string.msg_guidelines_copied))
                                },
                                onShareGuidelines = { res ->
                                    shareTextContent(
                                        context,
                                        res.problemTitle,
                                        res.toCopyableGuidelinesText()
                                    )
                                },
                                onCopyAndOpenTermux = ::handleCopyAndOpenTermux
                            )
                        }

                        AppScreen.PROJECT_RUNNER -> {
                            ProjectRunnerContent(
                                isWideScreen = isWideScreen,
                                state = state,
                                onPickFileClick = { runnerFilePicker.launch(arrayOf("*/*")) },
                                onClearFile = viewModel::onClearRunnerFile,
                                onManualSnippetChange = viewModel::onRunnerManualSnippetChange,
                                onTargetEnvironmentChange = viewModel::onRunnerTargetEnvChange,
                                onLanguageSelected = viewModel::onLanguageSelected,
                                onGenerateClick = viewModel::generateProjectRunGuide,
                                onCopyText = { text, kind ->
                                    copyToClipboard(context, "Project Run $kind", text)
                                    val msgRes = when (kind) {
                                        "guidelines" -> R.string.msg_guidelines_copied
                                        "commands" -> R.string.msg_all_commands_copied
                                        else -> R.string.msg_copied
                                    }
                                    showMessage(context.getString(msgRes))
                                },
                                onShareGuide = { res ->
                                    shareTextContent(
                                        context,
                                        res.projectTitle,
                                        res.toCopyableRunGuideText()
                                    )
                                },
                                onCopyAndOpenTermux = ::handleCopyAndOpenTermux
                            )
                        }

                        AppScreen.BUG_FIXER -> {
                            BugFixerContent(
                                isWideScreen = isWideScreen,
                                state = state,
                                onPickFileClick = { bugFilePicker.launch(arrayOf("*/*")) },
                                onClearFile = viewModel::onClearBugFile,
                                onManualSnippetChange = viewModel::onBugManualSnippetChange,
                                onLanguageSelected = viewModel::onLanguageSelected,
                                onScanBugsClick = viewModel::scanFileForBugs,
                                onFixAllBugsClick = viewModel::fixAllBugsInFile,
                                onBuildPromptFileClick = viewModel::generateBugFixPromptFile,
                                onCopyBugReport = { report ->
                                    copyToClipboard(
                                        context,
                                        "Bug Report",
                                        report.toCopyableBugReportText()
                                    )
                                    showMessage(context.getString(R.string.msg_bug_report_copied))
                                },
                                onCopyFixedCode = { code ->
                                    copyToClipboard(context, "Fixed Code", code)
                                    showMessage(context.getString(R.string.msg_fixed_code_copied))
                                },
                                onDownloadFixedFile = { fixed ->
                                    saveFixedFileLauncher.launch(fixed.fixedFileName)
                                },
                                onCopyPromptText = { promptText ->
                                    copyToClipboard(context, "Bug-Fix Prompt", promptText)
                                    showMessage(context.getString(R.string.msg_prompt_copied))
                                },
                                onDownloadPromptFile = { prompt ->
                                    savePromptFileLauncher.launch(prompt.promptFileName)
                                }
                            )
                        }

                        AppScreen.FEATURE_EXPLORER -> {
                            FeatureExplorerContent(
                                isWideScreen = isWideScreen,
                                state = state,
                                onPickFileClick = { featureFilePicker.launch(arrayOf("*/*")) },
                                onClearFile = viewModel::onClearFeatureFile,
                                onManualSnippetChange = viewModel::onFeatureManualSnippetChange,
                                onLanguageSelected = viewModel::onLanguageSelected,
                                onAnalyzeFeaturesClick = viewModel::analyzeFileFeatures,
                                onCopyBreakdown = { analysis ->
                                    copyToClipboard(
                                        context,
                                        "File Features",
                                        analysis.toCopyableFeatureAnalysisText()
                                    )
                                    showMessage(context.getString(R.string.msg_features_copied))
                                },
                                onShareBreakdown = { analysis ->
                                    shareTextContent(
                                        context,
                                        "File Features Breakdown",
                                        analysis.toCopyableFeatureAnalysisText()
                                    )
                                }
                            )
                        }

                        AppScreen.COMMAND_LIBRARY -> {
                            val savedCommands = remember(state.sqlWorkspaceRecords) {
                                state.sqlWorkspaceRecords
                                    .filter { it.toolType == "TERMUX_COMMAND" }
                                    .map { it.contentText }
                                    .toSet()
                            }
                            CommandLibraryPanel(
                                isWideScreen = isWideScreen,
                                selectedLanguage = state.selectedLanguage,
                                savedSqlCommands = savedCommands,
                                onLanguageSelected = viewModel::onLanguageSelected,
                                onCopyCommand = ::handleCopyCommand,
                                onCopyAndOpenTermux = ::handleCopyAndOpenTermux,
                                onShareCommand = { entry ->
                                    shareTextContent(
                                        context,
                                        "${entry.environment.shortBadge}: ${entry.title}",
                                        entry.command
                                    )
                                },
                                onSaveCommandToSql = { entry ->
                                    viewModel.saveCommandToSql(entry)
                                    showMessage(context.getString(R.string.msg_command_saved_sql))
                                }
                            )
                        }

                        AppScreen.API_SETTINGS -> {
                            ApiKeySettingsPanel(
                                isWideScreen = isWideScreen,
                                activeProviderConfig = state.activeProviderConfig,
                                providerProfiles = state.providerProfiles,
                                editingProvider = state.editingProvider,
                                hasBuildConfigApiKey = state.hasBuildConfigApiKey,
                                apiKeyInputDraft = state.apiKeyInputDraft,
                                modelNameDraft = state.modelNameDraft,
                                baseUrlDraft = state.baseUrlDraft,
                                discoveredModels = state.discoveredModels,
                                apiKeyTestState = state.apiKeyTestState,
                                onSelectProvider = viewModel::onSelectAiProvider,
                                onApiKeyInputChange = viewModel::onApiKeyInputChange,
                                onModelNameDraftChange = viewModel::onModelNameDraftChange,
                                onBaseUrlDraftChange = viewModel::onBaseUrlDraftChange,
                                onResetBaseUrlDraft = viewModel::resetBaseUrlDraft,
                                onPasteFromClipboard = {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    val text = clipboard?.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()
                                    if (!text.isNullOrBlank()) {
                                        viewModel.onApiKeyInputChange(text.trim())
                                    } else {
                                        showMessage(context.getString(R.string.msg_clipboard_empty))
                                    }
                                },
                                onSaveAndActivateProvider = {
                                    viewModel.saveAndActivateProvider { saved ->
                                        if (saved) {
                                            showMessage(context.getString(R.string.msg_provider_saved))
                                        } else {
                                            showMessage(context.getString(R.string.msg_api_key_empty_save))
                                        }
                                    }
                                },
                                onTestConnection = viewModel::testEditingProviderConnection,
                                onResetProvider = {
                                    viewModel.resetEditingProvider {
                                        showMessage(context.getString(R.string.msg_provider_cleared))
                                    }
                                }
                            )
                        }

                        AppScreen.PROJECT_ANALYZER -> {
                            ProjectAnalyzerContent(
                                isWideScreen = isWideScreen,
                                state = state,
                                onPickZipClick = {
                                    projectZipPicker.launch(
                                        arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream", "*/*")
                                    )
                                },
                                onPickMultipleFilesClick = {
                                    projectMultiFilesPicker.launch(arrayOf("*/*"))
                                },
                                onRemoveFile = viewModel::onRemoveProjectFile,
                                onClearBundle = viewModel::onClearProjectBundle,
                                onTargetEnvironmentChange = viewModel::onProjectTargetEnvChange,
                                onLanguageSelected = viewModel::onLanguageSelected,
                                onAnalyzeClick = viewModel::analyzeProjectBundle,
                                onCopyReport = { report ->
                                    copyToClipboard(
                                        context,
                                        "Project Analysis Report",
                                        report.toCopyableProjectAnalysisText()
                                    )
                                    showMessage(context.getString(R.string.msg_project_report_copied))
                                },
                                onShareReport = { report ->
                                    shareTextContent(
                                        context,
                                        report.projectName,
                                        report.toCopyableProjectAnalysisText()
                                    )
                                },
                                onCopyCommand = ::handleCopyCommand,
                                onCopyAndOpenTermux = ::handleCopyAndOpenTermux
                            )
                        }
                    }
                    }
                }
            }
        }
    }

    if (showHistorySheet) {
        SqlDatabaseBottomSheet(
            diagnosisRecords = state.history,
            workspaceRecords = state.sqlWorkspaceRecords,
            onDismiss = { showHistorySheet = false },
            onOpenDiagnosis = { record ->
                viewModel.onSelectHistoryRecord(record)
                showHistorySheet = false
            },
            onCopyContent = { text ->
                copyToClipboard(context, "SQL Record", text)
                showMessage(context.getString(R.string.msg_sql_record_copied))
            },
            onDeleteDiagnosis = viewModel::onDeleteDiagnosisRecord,
            onDeleteWorkspaceRecord = viewModel::onDeleteWorkspaceRecord,
            onClearAll = {
                viewModel.onClearAllSqlRecords()
                showMessage(context.getString(R.string.msg_sql_cleared))
            }
        )
    }
}

@Composable
private fun TroubleshootContent(
    isWideScreen: Boolean,
    state: TermuxAidScreenState,
    onPickFileClick: () -> Unit,
    onClearFile: () -> Unit,
    onManualSnippetChange: (String) -> Unit,
    onTerminalInputChange: (String) -> Unit,
    onPasteTerminalClick: () -> Unit,
    onClearTerminalClick: () -> Unit,
    onAppendTemplate: (String) -> Unit,
    onLanguageSelected: (com.example.model.ResponseLanguage) -> Unit,
    onAnalyzeClick: () -> Unit,
    onCopyCommand: (String) -> Unit,
    onCopyFullGuidelines: (com.example.model.DiagnosisResult) -> Unit,
    onShareGuidelines: (com.example.model.DiagnosisResult) -> Unit,
    onCopyAndOpenTermux: (String) -> Unit
) {
    if (isWideScreen) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                InputWorkspacePanel(
                    loadedFile = state.loadedFile,
                    fileReadError = state.fileReadError,
                    manualSnippet = state.manualSnippet,
                    terminalInput = state.terminalInput,
                    selectedLanguage = state.selectedLanguage,
                    diagnosisState = state.diagnosisState,
                    onPickFileClick = onPickFileClick,
                    onClearFile = onClearFile,
                    onManualSnippetChange = onManualSnippetChange,
                    onTerminalInputChange = onTerminalInputChange,
                    onPasteTerminalClick = onPasteTerminalClick,
                    onClearTerminalClick = onClearTerminalClick,
                    onAppendTemplate = onAppendTemplate,
                    onLanguageSelected = onLanguageSelected,
                    onAnalyzeClick = onAnalyzeClick
                )
            }

            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                GuidelinesOutputPanel(
                    diagnosisState = state.diagnosisState,
                    onRetryClick = onAnalyzeClick,
                    onCopyCommand = onCopyCommand,
                    onCopyFullGuidelines = onCopyFullGuidelines,
                    onShareGuidelines = onShareGuidelines,
                    onCopyAndOpenTermux = onCopyAndOpenTermux
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                InputWorkspacePanel(
                    loadedFile = state.loadedFile,
                    fileReadError = state.fileReadError,
                    manualSnippet = state.manualSnippet,
                    terminalInput = state.terminalInput,
                    selectedLanguage = state.selectedLanguage,
                    diagnosisState = state.diagnosisState,
                    onPickFileClick = onPickFileClick,
                    onClearFile = onClearFile,
                    onManualSnippetChange = onManualSnippetChange,
                    onTerminalInputChange = onTerminalInputChange,
                    onPasteTerminalClick = onPasteTerminalClick,
                    onClearTerminalClick = onClearTerminalClick,
                    onAppendTemplate = onAppendTemplate,
                    onLanguageSelected = onLanguageSelected,
                    onAnalyzeClick = onAnalyzeClick
                )

                GuidelinesOutputPanel(
                    diagnosisState = state.diagnosisState,
                    onRetryClick = onAnalyzeClick,
                    onCopyCommand = onCopyCommand,
                    onCopyFullGuidelines = onCopyFullGuidelines,
                    onShareGuidelines = onShareGuidelines,
                    onCopyAndOpenTermux = onCopyAndOpenTermux
                )

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun ProjectRunnerContent(
    isWideScreen: Boolean,
    state: TermuxAidScreenState,
    onPickFileClick: () -> Unit,
    onClearFile: () -> Unit,
    onManualSnippetChange: (String) -> Unit,
    onTargetEnvironmentChange: (String) -> Unit,
    onLanguageSelected: (com.example.model.ResponseLanguage) -> Unit,
    onGenerateClick: () -> Unit,
    onCopyText: (String, String) -> Unit,
    onShareGuide: (com.example.model.ProjectRunGuideResult) -> Unit,
    onCopyAndOpenTermux: (String) -> Unit
) {
    if (isWideScreen) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                ProjectRunnerInputPanel(
                    loadedFile = state.runnerFile,
                    fileReadError = state.runnerFileReadError,
                    manualSnippet = state.runnerManualSnippet,
                    targetEnvironment = state.runnerTargetEnv,
                    selectedLanguage = state.selectedLanguage,
                    runnerState = state.runnerState,
                    onPickFileClick = onPickFileClick,
                    onClearFile = onClearFile,
                    onManualSnippetChange = onManualSnippetChange,
                    onTargetEnvironmentChange = onTargetEnvironmentChange,
                    onLanguageSelected = onLanguageSelected,
                    onGenerateClick = onGenerateClick
                )
            }

            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                ProjectRunnerOutputPanel(
                    runnerState = state.runnerState,
                    onRetryClick = onGenerateClick,
                    onCopyText = onCopyText,
                    onShareGuide = onShareGuide,
                    onCopyAndOpenTermux = onCopyAndOpenTermux
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ProjectRunnerInputPanel(
                    loadedFile = state.runnerFile,
                    fileReadError = state.runnerFileReadError,
                    manualSnippet = state.runnerManualSnippet,
                    targetEnvironment = state.runnerTargetEnv,
                    selectedLanguage = state.selectedLanguage,
                    runnerState = state.runnerState,
                    onPickFileClick = onPickFileClick,
                    onClearFile = onClearFile,
                    onManualSnippetChange = onManualSnippetChange,
                    onTargetEnvironmentChange = onTargetEnvironmentChange,
                    onLanguageSelected = onLanguageSelected,
                    onGenerateClick = onGenerateClick
                )

                ProjectRunnerOutputPanel(
                    runnerState = state.runnerState,
                    onRetryClick = onGenerateClick,
                    onCopyText = onCopyText,
                    onShareGuide = onShareGuide,
                    onCopyAndOpenTermux = onCopyAndOpenTermux
                )

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun BugFixerContent(
    isWideScreen: Boolean,
    state: TermuxAidScreenState,
    onPickFileClick: () -> Unit,
    onClearFile: () -> Unit,
    onManualSnippetChange: (String) -> Unit,
    onLanguageSelected: (com.example.model.ResponseLanguage) -> Unit,
    onScanBugsClick: () -> Unit,
    onFixAllBugsClick: () -> Unit,
    onBuildPromptFileClick: () -> Unit,
    onCopyBugReport: (com.example.model.BugScanResult) -> Unit,
    onCopyFixedCode: (String) -> Unit,
    onDownloadFixedFile: (com.example.model.FixedFileResult) -> Unit,
    onCopyPromptText: (String) -> Unit,
    onDownloadPromptFile: (com.example.model.BugFixPromptResult) -> Unit
) {
    if (isWideScreen) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                BugFixerInputPanel(
                    loadedFile = state.bugFile,
                    fileReadError = state.bugFileReadError,
                    manualSnippet = state.bugManualSnippet,
                    selectedLanguage = state.selectedLanguage,
                    bugScanState = state.bugScanState,
                    bugFixState = state.bugFixState,
                    bugPromptState = state.bugPromptState,
                    onPickFileClick = onPickFileClick,
                    onClearFile = onClearFile,
                    onManualSnippetChange = onManualSnippetChange,
                    onLanguageSelected = onLanguageSelected,
                    onScanBugsClick = onScanBugsClick,
                    onFixAllBugsClick = onFixAllBugsClick,
                    onBuildPromptFileClick = onBuildPromptFileClick
                )
            }

            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                BugFixerOutputPanel(
                    bugScanState = state.bugScanState,
                    bugFixState = state.bugFixState,
                    bugPromptState = state.bugPromptState,
                    onRetryScan = onScanBugsClick,
                    onFixAllBugsClick = onFixAllBugsClick,
                    onBuildPromptFileClick = onBuildPromptFileClick,
                    onCopyBugReport = onCopyBugReport,
                    onCopyFixedCode = onCopyFixedCode,
                    onDownloadFixedFile = onDownloadFixedFile,
                    onCopyPromptText = onCopyPromptText,
                    onDownloadPromptFile = onDownloadPromptFile
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                BugFixerInputPanel(
                    loadedFile = state.bugFile,
                    fileReadError = state.bugFileReadError,
                    manualSnippet = state.bugManualSnippet,
                    selectedLanguage = state.selectedLanguage,
                    bugScanState = state.bugScanState,
                    bugFixState = state.bugFixState,
                    bugPromptState = state.bugPromptState,
                    onPickFileClick = onPickFileClick,
                    onClearFile = onClearFile,
                    onManualSnippetChange = onManualSnippetChange,
                    onLanguageSelected = onLanguageSelected,
                    onScanBugsClick = onScanBugsClick,
                    onFixAllBugsClick = onFixAllBugsClick,
                    onBuildPromptFileClick = onBuildPromptFileClick
                )

                BugFixerOutputPanel(
                    bugScanState = state.bugScanState,
                    bugFixState = state.bugFixState,
                    bugPromptState = state.bugPromptState,
                    onRetryScan = onScanBugsClick,
                    onFixAllBugsClick = onFixAllBugsClick,
                    onBuildPromptFileClick = onBuildPromptFileClick,
                    onCopyBugReport = onCopyBugReport,
                    onCopyFixedCode = onCopyFixedCode,
                    onDownloadFixedFile = onDownloadFixedFile,
                    onCopyPromptText = onCopyPromptText,
                    onDownloadPromptFile = onDownloadPromptFile
                )

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun FeatureExplorerContent(
    isWideScreen: Boolean,
    state: TermuxAidScreenState,
    onPickFileClick: () -> Unit,
    onClearFile: () -> Unit,
    onManualSnippetChange: (String) -> Unit,
    onLanguageSelected: (com.example.model.ResponseLanguage) -> Unit,
    onAnalyzeFeaturesClick: () -> Unit,
    onCopyBreakdown: (com.example.model.FileFeatureAnalysisResult) -> Unit,
    onShareBreakdown: (com.example.model.FileFeatureAnalysisResult) -> Unit
) {
    if (isWideScreen) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                FeatureExplorerInputPanel(
                    loadedFile = state.featureFile,
                    fileReadError = state.featureFileReadError,
                    manualSnippet = state.featureManualSnippet,
                    selectedLanguage = state.selectedLanguage,
                    featureState = state.featureState,
                    onPickFileClick = onPickFileClick,
                    onClearFile = onClearFile,
                    onManualSnippetChange = onManualSnippetChange,
                    onLanguageSelected = onLanguageSelected,
                    onAnalyzeFeaturesClick = onAnalyzeFeaturesClick
                )
            }

            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                FeatureExplorerOutputPanel(
                    featureState = state.featureState,
                    onRetryClick = onAnalyzeFeaturesClick,
                    onCopyBreakdown = onCopyBreakdown,
                    onShareBreakdown = onShareBreakdown
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                FeatureExplorerInputPanel(
                    loadedFile = state.featureFile,
                    fileReadError = state.featureFileReadError,
                    manualSnippet = state.featureManualSnippet,
                    selectedLanguage = state.selectedLanguage,
                    featureState = state.featureState,
                    onPickFileClick = onPickFileClick,
                    onClearFile = onClearFile,
                    onManualSnippetChange = onManualSnippetChange,
                    onLanguageSelected = onLanguageSelected,
                    onAnalyzeFeaturesClick = onAnalyzeFeaturesClick
                )

                FeatureExplorerOutputPanel(
                    featureState = state.featureState,
                    onRetryClick = onAnalyzeFeaturesClick,
                    onCopyBreakdown = onCopyBreakdown,
                    onShareBreakdown = onShareBreakdown
                )

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}

@Composable
private fun ProjectAnalyzerContent(
    isWideScreen: Boolean,
    state: TermuxAidScreenState,
    onPickZipClick: () -> Unit,
    onPickMultipleFilesClick: () -> Unit,
    onRemoveFile: (String) -> Unit,
    onClearBundle: () -> Unit,
    onTargetEnvironmentChange: (String) -> Unit,
    onLanguageSelected: (com.example.model.ResponseLanguage) -> Unit,
    onAnalyzeClick: () -> Unit,
    onCopyReport: (com.example.model.ProjectAnalysisResult) -> Unit,
    onShareReport: (com.example.model.ProjectAnalysisResult) -> Unit,
    onCopyCommand: (String) -> Unit,
    onCopyAndOpenTermux: (String) -> Unit
) {
    if (isWideScreen) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                ProjectAnalyzerInputPanel(
                    projectBundle = state.projectBundle,
                    readError = state.projectReadError,
                    targetEnvironment = state.projectTargetEnv,
                    selectedLanguage = state.selectedLanguage,
                    analyzerState = state.projectAnalyzerState,
                    onPickZipClick = onPickZipClick,
                    onPickMultipleFilesClick = onPickMultipleFilesClick,
                    onRemoveFile = onRemoveFile,
                    onClearBundle = onClearBundle,
                    onTargetEnvironmentChange = onTargetEnvironmentChange,
                    onLanguageSelected = onLanguageSelected,
                    onAnalyzeClick = onAnalyzeClick
                )
            }

            Column(
                modifier = Modifier
                    .weight(1.1f)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 24.dp)
            ) {
                ProjectAnalyzerOutputPanel(
                    analyzerState = state.projectAnalyzerState,
                    onRetryClick = onAnalyzeClick,
                    onCopyReport = onCopyReport,
                    onShareReport = onShareReport,
                    onCopyCommand = onCopyCommand,
                    onCopyAndOpenTermux = onCopyAndOpenTermux
                )
            }
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 640.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                ProjectAnalyzerInputPanel(
                    projectBundle = state.projectBundle,
                    readError = state.projectReadError,
                    targetEnvironment = state.projectTargetEnv,
                    selectedLanguage = state.selectedLanguage,
                    analyzerState = state.projectAnalyzerState,
                    onPickZipClick = onPickZipClick,
                    onPickMultipleFilesClick = onPickMultipleFilesClick,
                    onRemoveFile = onRemoveFile,
                    onClearBundle = onClearBundle,
                    onTargetEnvironmentChange = onTargetEnvironmentChange,
                    onLanguageSelected = onLanguageSelected,
                    onAnalyzeClick = onAnalyzeClick
                )

                ProjectAnalyzerOutputPanel(
                    analyzerState = state.projectAnalyzerState,
                    onRetryClick = onAnalyzeClick,
                    onCopyReport = onCopyReport,
                    onShareReport = onShareReport,
                    onCopyCommand = onCopyCommand,
                    onCopyAndOpenTermux = onCopyAndOpenTermux
                )

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }
}


