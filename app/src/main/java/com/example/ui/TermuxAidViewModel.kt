package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GeminiRestClient
import com.example.data.TermuxDiagnosticsRepository
import com.example.data.UniversalAiRestClient
import com.example.data.local.ApiKeyPreferences
import com.example.data.local.SqlHistoryRepository
import com.example.data.local.TerminalIdeDatabase
import com.example.data.local.WorkspaceSqlRecordEntity
import com.example.model.AiProviderConfig
import com.example.model.AiProviderPreset
import com.example.model.ApiKeyTestUiState
import com.example.model.AppLanguage
import com.example.model.AppScreen
import com.example.model.BugFixUiState
import com.example.model.BugPromptUiState
import com.example.model.BugScanUiState
import com.example.model.DiagnosisRecord
import com.example.model.DiagnosisUiState
import com.example.model.FeatureExplorerUiState
import com.example.model.LoadedFileInfo
import com.example.model.LoadedProjectBundle
import com.example.model.ProjectAnalyzerUiState
import com.example.model.ProjectRunnerUiState
import com.example.model.ResponseLanguage
import com.example.model.TermuxCommandEntry
import com.example.model.toCopyableBugReportText
import com.example.model.toCopyableFeatureAnalysisText
import com.example.model.toCopyableProjectAnalysisText
import com.example.model.toCopyableRunGuideText
import com.example.util.readFileFromUri
import com.example.util.readMultipleFilesAsBundle
import com.example.util.readZipProjectFromUri
import com.example.util.writeTextToUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "TermuxAidViewModel"

data class TermuxAidScreenState(
    val currentScreen: AppScreen = AppScreen.TROUBLESHOOT,
    val loadedFile: LoadedFileInfo? = null,
    val fileReadError: String? = null,
    val manualSnippet: String = "",
    val terminalInput: String = "",
    val selectedLanguage: ResponseLanguage = ResponseLanguage.ENGLISH,
    val codeRainEnabled: Boolean = true,
    val diagnosisState: DiagnosisUiState = DiagnosisUiState.Idle,
    val history: List<DiagnosisRecord> = emptyList(),
    val runnerFile: LoadedFileInfo? = null,
    val runnerFileReadError: String? = null,
    val runnerManualSnippet: String = "",
    val runnerTargetEnv: String = "",
    val runnerState: ProjectRunnerUiState = ProjectRunnerUiState.Idle,
    val bugFile: LoadedFileInfo? = null,
    val bugFileReadError: String? = null,
    val bugManualSnippet: String = "",
    val bugScanState: BugScanUiState = BugScanUiState.Idle,
    val bugFixState: BugFixUiState = BugFixUiState.Idle,
    val bugPromptState: BugPromptUiState = BugPromptUiState.Idle,
    val featureFile: LoadedFileInfo? = null,
    val featureFileReadError: String? = null,
    val featureManualSnippet: String = "",
    val featureState: FeatureExplorerUiState = FeatureExplorerUiState.Idle,
    val sqlWorkspaceRecords: List<WorkspaceSqlRecordEntity> = emptyList(),
    val activeProviderConfig: AiProviderConfig = AiProviderConfig(),
    val providerProfiles: Map<AiProviderPreset, AiProviderConfig> = emptyMap(),
    val editingProvider: AiProviderPreset = AiProviderPreset.GEMINI,
    val savedCustomApiKey: String = "",
    val hasBuildConfigApiKey: Boolean = GeminiRestClient.getConfiguredApiKey() != null,
    val apiKeyInputDraft: String = "",
    val modelNameDraft: String = AiProviderPreset.GEMINI.defaultModel,
    val baseUrlDraft: String = AiProviderPreset.GEMINI.defaultBaseUrl,
    val discoveredModels: List<String> = emptyList(),
    val apiKeyTestState: ApiKeyTestUiState = ApiKeyTestUiState.Idle,
    val projectBundle: LoadedProjectBundle? = null,
    val projectReadError: String? = null,
    val projectTargetEnv: String = "Termux (Android)",
    val projectAnalyzerState: ProjectAnalyzerUiState = ProjectAnalyzerUiState.Idle,
    val appLanguage: AppLanguage = AppLanguage.ENGLISH
)

class TermuxAidViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val apiKeyPreferences: ApiKeyPreferences = ApiKeyPreferences(application)
    private val repository: TermuxDiagnosticsRepository = TermuxDiagnosticsRepository(
        activeConfigProvider = { apiKeyPreferences.getActiveConfig() }
    )
    private val sqlRepository: SqlHistoryRepository = SqlHistoryRepository(
        TerminalIdeDatabase.getInstance(application).terminalIdeDao()
    )

    private val _state = MutableStateFlow(TermuxAidScreenState())
    val state: StateFlow<TermuxAidScreenState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            sqlRepository.diagnosisHistory.collect { records ->
                _state.update { it.copy(history = records) }
            }
        }
        viewModelScope.launch {
            sqlRepository.workspaceRecords.collect { records ->
                _state.update { it.copy(sqlWorkspaceRecords = records) }
            }
        }
        viewModelScope.launch {
            var initializedDraft = false
            apiKeyPreferences.activeConfigFlow.collect { activeCfg ->
                _state.update { current ->
                    if (!initializedDraft) {
                        initializedDraft = true
                        current.copy(
                            activeProviderConfig = activeCfg,
                            editingProvider = activeCfg.provider,
                            apiKeyInputDraft = activeCfg.apiKey,
                            modelNameDraft = activeCfg.modelName,
                            baseUrlDraft = activeCfg.baseUrl
                        )
                    } else {
                        current.copy(activeProviderConfig = activeCfg)
                    }
                }
            }
        }
        viewModelScope.launch {
            apiKeyPreferences.providerProfilesFlow.collect { profiles ->
                val geminiKey = profiles[AiProviderPreset.GEMINI]?.apiKey.orEmpty()
                _state.update {
                    it.copy(
                        providerProfiles = profiles,
                        savedCustomApiKey = geminiKey
                    )
                }
            }
        }
        viewModelScope.launch {
            var initializedLang = false
            apiKeyPreferences.appLanguageFlow.collect { savedLang ->
                _state.update { current ->
                    val syncedBotLang = if (!initializedLang) {
                        if (savedLang == AppLanguage.BANGLA) ResponseLanguage.BANGLA else current.selectedLanguage
                    } else {
                        current.selectedLanguage
                    }
                    initializedLang = true
                    current.copy(
                        appLanguage = savedLang,
                        selectedLanguage = syncedBotLang
                    )
                }
            }
        }
    }

    fun onFilePicked(context: Context, uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(fileReadError = null) }
            val result = readFileFromUri(context, uri)
            result.onSuccess { fileInfo ->
                _state.update {
                    it.copy(
                        loadedFile = fileInfo,
                        fileReadError = null
                    )
                }
            }.onFailure { error ->
                Log.e(TAG, "Failed to read file from URI", error)
                _state.update {
                    it.copy(fileReadError = error.localizedMessage ?: "Could not read selected file.")
                }
            }
        }
    }

    fun onClearFile() {
        _state.update { it.copy(loadedFile = null, fileReadError = null) }
    }

    fun onManualSnippetChange(value: String) {
        _state.update { it.copy(manualSnippet = value) }
    }

    fun onTerminalInputChange(value: String) {
        _state.update { it.copy(terminalInput = value) }
    }

    fun onAppendTerminalSample(snippet: String) {
        _state.update { current ->
            val updated = if (current.terminalInput.isBlank()) {
                snippet
            } else {
                "${current.terminalInput.trimEnd()}\n$snippet"
            }
            current.copy(terminalInput = updated)
        }
    }

    fun onClearTerminalInput() {
        _state.update { it.copy(terminalInput = "") }
    }

    fun onLanguageSelected(language: ResponseLanguage) {
        _state.update { it.copy(selectedLanguage = language) }
    }

    fun onAppLanguageSelected(language: AppLanguage) {
        val syncedBotLang = when (language) {
            AppLanguage.ENGLISH -> ResponseLanguage.ENGLISH
            AppLanguage.BANGLA -> ResponseLanguage.BANGLA
        }
        _state.update {
            it.copy(
                appLanguage = language,
                selectedLanguage = syncedBotLang
            )
        }
        viewModelScope.launch {
            runCatching { apiKeyPreferences.saveAppLanguage(language) }
                .onFailure { Log.e(TAG, "Failed to save app language", it) }
        }
    }

    fun onToggleCodeRain() {
        _state.update { it.copy(codeRainEnabled = !it.codeRainEnabled) }
    }

    fun onSelectHistoryRecord(record: DiagnosisRecord) {
        _state.update {
            it.copy(
                currentScreen = AppScreen.TROUBLESHOOT,
                diagnosisState = DiagnosisUiState.Success(record.result)
            )
        }
    }

    fun onDeleteDiagnosisRecord(id: Long) {
        viewModelScope.launch {
            runCatching { sqlRepository.deleteDiagnosis(id) }
                .onFailure { Log.e(TAG, "Failed to delete SQL diagnosis row", it) }
        }
    }

    fun onDeleteWorkspaceRecord(id: Long) {
        viewModelScope.launch {
            runCatching { sqlRepository.deleteWorkspaceRecord(id) }
                .onFailure { Log.e(TAG, "Failed to delete SQL workspace row", it) }
        }
    }

    fun onClearAllSqlRecords() {
        viewModelScope.launch {
            runCatching { sqlRepository.clearAllDatabaseRecords() }
                .onFailure { Log.e(TAG, "Failed to clear SQL database", it) }
        }
    }

    fun analyzeIssue() {
        val current = _state.value
        val hasFile = current.loadedFile != null
        val hasSnippet = current.manualSnippet.isNotBlank()
        val hasTerminal = current.terminalInput.isNotBlank()

        if (!hasFile && !hasSnippet && !hasTerminal) {
            _state.update {
                it.copy(
                    diagnosisState = DiagnosisUiState.Error(
                        "Please select a file, paste code, or enter your Termux terminal error first."
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(diagnosisState = DiagnosisUiState.Loading) }
            try {
                val result = repository.diagnoseIssue(
                    fileInfo = current.loadedFile,
                    manualCode = current.manualSnippet,
                    terminalLog = current.terminalInput,
                    language = current.selectedLanguage,
                    onStreamProgress = { chars ->
                        _state.update {
                            it.copy(diagnosisState = DiagnosisUiState.Streaming(chars))
                        }
                    }
                )
                _state.update { state ->
                    state.copy(diagnosisState = DiagnosisUiState.Success(result))
                }
                runCatching {
                    sqlRepository.saveDiagnosis(
                        fileName = current.loadedFile?.fileName,
                        terminalPreview = current.terminalInput.trim().lines().firstOrNull().orEmpty(),
                        result = result,
                        language = current.selectedLanguage
                    )
                }.onFailure { Log.e(TAG, "Failed to save diagnosis to SQL database", it) }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Termux diagnosis timed out", e)
                _state.update {
                    it.copy(
                        diagnosisState = DiagnosisUiState.Error(
                            "Analysis timed out. Check your internet connection and tap Analyze again."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Termux diagnosis failed", e)
                _state.update {
                    it.copy(
                        diagnosisState = DiagnosisUiState.Error(
                            e.localizedMessage ?: "Failed to analyze Termux issue."
                        )
                    )
                }
            }
        }
    }

    fun onNavigateTo(screen: AppScreen) {
        _state.update { it.copy(currentScreen = screen) }
    }

    fun onRunnerFilePicked(context: Context, uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(runnerFileReadError = null) }
            val result = readFileFromUri(context, uri)
            result.onSuccess { fileInfo ->
                _state.update {
                    it.copy(
                        runnerFile = fileInfo,
                        runnerFileReadError = null
                    )
                }
            }.onFailure { error ->
                Log.e(TAG, "Failed to read runner file from URI", error)
                _state.update {
                    it.copy(runnerFileReadError = error.localizedMessage ?: "Could not read selected file.")
                }
            }
        }
    }

    fun onClearRunnerFile() {
        _state.update { it.copy(runnerFile = null, runnerFileReadError = null) }
    }

    fun onRunnerManualSnippetChange(value: String) {
        _state.update { it.copy(runnerManualSnippet = value) }
    }

    fun onRunnerTargetEnvChange(value: String) {
        _state.update { it.copy(runnerTargetEnv = value) }
    }

    fun generateProjectRunGuide() {
        val current = _state.value
        val hasFile = current.runnerFile != null
        val hasSnippet = current.runnerManualSnippet.isNotBlank()
        val hasTarget = current.runnerTargetEnv.isNotBlank()

        if (!hasFile && !hasSnippet) {
            _state.update {
                it.copy(
                    runnerState = ProjectRunnerUiState.Error(
                        "Please select a project file or paste code snippet first."
                    )
                )
            }
            return
        }
        if (!hasTarget) {
            _state.update {
                it.copy(
                    runnerState = ProjectRunnerUiState.Error(
                        "Please enter where you want to run this project (e.g. Termux, Ubuntu, Windows)."
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(runnerState = ProjectRunnerUiState.Loading) }
            try {
                val result = repository.generateProjectRunGuide(
                    fileInfo = current.runnerFile,
                    manualCode = current.runnerManualSnippet,
                    targetEnvironment = current.runnerTargetEnv,
                    language = current.selectedLanguage,
                    onStreamProgress = { chars ->
                        _state.update {
                            it.copy(runnerState = ProjectRunnerUiState.Streaming(chars))
                        }
                    }
                )
                _state.update {
                    it.copy(runnerState = ProjectRunnerUiState.Success(result))
                }
                runCatching {
                    sqlRepository.saveWorkspaceRecord(
                        toolType = "PROJECT_RUNNER",
                        title = result.projectTitle,
                        fileName = current.runnerFile?.fileName,
                        summary = "${result.targetEnvironment} • ${result.steps.size} steps",
                        contentText = result.toCopyableRunGuideText(),
                        language = current.selectedLanguage
                    )
                }.onFailure { Log.e(TAG, "Failed to save run guide to SQL database", it) }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Project run guide timed out", e)
                _state.update {
                    it.copy(
                        runnerState = ProjectRunnerUiState.Error(
                            "Guide generation timed out. Please try again."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Project run guide generation failed", e)
                _state.update {
                    it.copy(
                        runnerState = ProjectRunnerUiState.Error(
                            e.localizedMessage ?: "Failed to generate run guidelines."
                        )
                    )
                }
            }
        }
    }

    fun onBugFilePicked(context: Context, uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(bugFileReadError = null) }
            val result = readFileFromUri(context, uri)
            result.onSuccess { fileInfo ->
                _state.update {
                    it.copy(
                        bugFile = fileInfo,
                        bugFileReadError = null,
                        bugScanState = BugScanUiState.Idle,
                        bugFixState = BugFixUiState.Idle,
                        bugPromptState = BugPromptUiState.Idle
                    )
                }
            }.onFailure { error ->
                Log.e(TAG, "Failed to read bug scan file from URI", error)
                _state.update {
                    it.copy(bugFileReadError = error.localizedMessage ?: "Could not read selected file.")
                }
            }
        }
    }

    fun onClearBugFile() {
        _state.update {
            it.copy(
                bugFile = null,
                bugFileReadError = null,
                bugScanState = BugScanUiState.Idle,
                bugFixState = BugFixUiState.Idle,
                bugPromptState = BugPromptUiState.Idle
            )
        }
    }

    fun onBugManualSnippetChange(value: String) {
        _state.update { it.copy(bugManualSnippet = value) }
    }

    fun scanFileForBugs() {
        val current = _state.value
        val hasFile = current.bugFile != null && !current.bugFile.isBinary && current.bugFile.content.isNotBlank()
        val hasSnippet = current.bugManualSnippet.isNotBlank()

        if (!hasFile && !hasSnippet) {
            _state.update {
                it.copy(
                    bugScanState = BugScanUiState.Error(
                        "Please select a text/code file or paste your code snippet first."
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _state.update {
                it.copy(
                    bugScanState = BugScanUiState.Loading,
                    bugFixState = BugFixUiState.Idle
                )
            }
            try {
                val result = repository.scanFileForBugs(
                    fileInfo = current.bugFile,
                    manualCode = current.bugManualSnippet,
                    language = current.selectedLanguage,
                    onStreamProgress = { chars ->
                        _state.update { it.copy(bugScanState = BugScanUiState.Streaming(chars)) }
                    }
                )
                _state.update { it.copy(bugScanState = BugScanUiState.Success(result)) }
                runCatching {
                    sqlRepository.saveWorkspaceRecord(
                        toolType = "BUG_SCAN",
                        title = "${current.bugFile?.fileName ?: "Code Snippet"} (${result.bugCount} bugs)",
                        fileName = current.bugFile?.fileName,
                        summary = result.fileSummary,
                        contentText = result.toCopyableBugReportText(),
                        language = current.selectedLanguage
                    )
                }.onFailure { Log.e(TAG, "Failed to save bug scan to SQL database", it) }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Bug scan timed out", e)
                _state.update {
                    it.copy(
                        bugScanState = BugScanUiState.Error(
                            "Bug scan timed out. Please try again."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Bug scan failed", e)
                _state.update {
                    it.copy(
                        bugScanState = BugScanUiState.Error(
                            e.localizedMessage ?: "Failed to scan file for bugs."
                        )
                    )
                }
            }
        }
    }

    fun fixAllBugsInFile() {
        val current = _state.value
        val hasFile = current.bugFile != null && !current.bugFile.isBinary && current.bugFile.content.isNotBlank()
        val hasSnippet = current.bugManualSnippet.isNotBlank()

        if (!hasFile && !hasSnippet) {
            _state.update {
                it.copy(
                    bugFixState = BugFixUiState.Error(
                        "Please select a text/code file or paste your code snippet first."
                    )
                )
            }
            return
        }

        val scanResult = (current.bugScanState as? BugScanUiState.Success)?.result

        viewModelScope.launch {
            _state.update { it.copy(bugFixState = BugFixUiState.Loading) }
            try {
                val fixed = repository.fixBugsInFile(
                    fileInfo = current.bugFile,
                    manualCode = current.bugManualSnippet,
                    scanResult = scanResult,
                    language = current.selectedLanguage,
                    onStreamProgress = { chars ->
                        _state.update { it.copy(bugFixState = BugFixUiState.Streaming(chars)) }
                    }
                )
                _state.update { it.copy(bugFixState = BugFixUiState.Success(fixed)) }
                runCatching {
                    sqlRepository.saveWorkspaceRecord(
                        toolType = "FIXED_FILE",
                        title = fixed.fixedFileName,
                        fileName = current.bugFile?.fileName,
                        summary = fixed.fixSummary,
                        contentText = fixed.fixedFileContent,
                        language = current.selectedLanguage
                    )
                }.onFailure { Log.e(TAG, "Failed to save fixed file to SQL database", it) }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Auto-fix timed out", e)
                _state.update {
                    it.copy(
                        bugFixState = BugFixUiState.Error(
                            "File repair timed out. Please try again."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Auto-fix failed", e)
                _state.update {
                    it.copy(
                        bugFixState = BugFixUiState.Error(
                            e.localizedMessage ?: "Failed to fix bugs in file."
                        )
                    )
                }
            }
        }
    }

    fun saveFixedFileToUri(
        context: Context,
        uri: Uri,
        onResult: (Boolean, String?) -> Unit
    ) {
        val fixedContent = (_state.value.bugFixState as? BugFixUiState.Success)?.result?.fixedFileContent
        if (fixedContent.isNullOrEmpty()) {
            onResult(false, "No fixed file content available.")
            return
        }
        viewModelScope.launch {
            val res = writeTextToUri(context, uri, fixedContent)
            res.onSuccess {
                onResult(true, null)
            }.onFailure { err ->
                Log.e(TAG, "Failed to write fixed file", err)
                onResult(false, err.localizedMessage ?: "Failed to save file.")
            }
        }
    }

    fun generateBugFixPromptFile() {
        val current = _state.value
        val hasFile = current.bugFile != null && !current.bugFile.isBinary && current.bugFile.content.isNotBlank()
        val hasSnippet = current.bugManualSnippet.isNotBlank()

        if (!hasFile && !hasSnippet) {
            _state.update {
                it.copy(
                    bugPromptState = BugPromptUiState.Error(
                        "Please select a text/code file or paste your code snippet first."
                    )
                )
            }
            return
        }

        val scanResult = (current.bugScanState as? BugScanUiState.Success)?.result

        viewModelScope.launch {
            _state.update { it.copy(bugPromptState = BugPromptUiState.Loading) }
            try {
                val promptFile = repository.generateBugFixPromptFile(
                    fileInfo = current.bugFile,
                    manualCode = current.bugManualSnippet,
                    scanResult = scanResult,
                    language = current.selectedLanguage,
                    onStreamProgress = { chars ->
                        _state.update { it.copy(bugPromptState = BugPromptUiState.Streaming(chars)) }
                    }
                )
                _state.update { it.copy(bugPromptState = BugPromptUiState.Success(promptFile)) }
                runCatching {
                    sqlRepository.saveWorkspaceRecord(
                        toolType = "BUG_PROMPT",
                        title = promptFile.promptFileName,
                        fileName = current.bugFile?.fileName,
                        summary = promptFile.promptTitle,
                        contentText = promptFile.promptContent,
                        language = current.selectedLanguage
                    )
                }.onFailure { Log.e(TAG, "Failed to save bug prompt to SQL database", it) }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Prompt file generation timed out", e)
                _state.update {
                    it.copy(
                        bugPromptState = BugPromptUiState.Error(
                            "Prompt generation timed out. Please try again."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Prompt file generation failed", e)
                _state.update {
                    it.copy(
                        bugPromptState = BugPromptUiState.Error(
                            e.localizedMessage ?: "Failed to generate bug-fix prompt file."
                        )
                    )
                }
            }
        }
    }

    fun savePromptFileToUri(
        context: Context,
        uri: Uri,
        onResult: (Boolean, String?) -> Unit
    ) {
        val promptContent = (_state.value.bugPromptState as? BugPromptUiState.Success)?.result?.promptContent
        if (promptContent.isNullOrEmpty()) {
            onResult(false, "No prompt file content available.")
            return
        }
        viewModelScope.launch {
            val res = writeTextToUri(context, uri, promptContent)
            res.onSuccess {
                onResult(true, null)
            }.onFailure { err ->
                Log.e(TAG, "Failed to write prompt file", err)
                onResult(false, err.localizedMessage ?: "Failed to save prompt file.")
            }
        }
    }

    fun onFeatureFilePicked(context: Context, uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(featureFileReadError = null) }
            val result = readFileFromUri(context, uri)
            result.onSuccess { fileInfo ->
                _state.update {
                    it.copy(
                        featureFile = fileInfo,
                        featureFileReadError = null,
                        featureState = FeatureExplorerUiState.Idle
                    )
                }
            }.onFailure { error ->
                Log.e(TAG, "Failed to read feature explorer file from URI", error)
                _state.update {
                    it.copy(featureFileReadError = error.localizedMessage ?: "Could not read selected file.")
                }
            }
        }
    }

    fun onClearFeatureFile() {
        _state.update {
            it.copy(
                featureFile = null,
                featureFileReadError = null,
                featureState = FeatureExplorerUiState.Idle
            )
        }
    }

    fun onFeatureManualSnippetChange(value: String) {
        _state.update { it.copy(featureManualSnippet = value) }
    }

    fun analyzeFileFeatures() {
        val current = _state.value
        val hasFile = current.featureFile != null && !current.featureFile.isBinary && current.featureFile.content.isNotBlank()
        val hasSnippet = current.featureManualSnippet.isNotBlank()

        if (!hasFile && !hasSnippet) {
            _state.update {
                it.copy(
                    featureState = FeatureExplorerUiState.Error(
                        "Please select a text/code file or paste your code snippet first."
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(featureState = FeatureExplorerUiState.Loading) }
            try {
                val result = repository.exploreFileFeatures(
                    fileInfo = current.featureFile,
                    manualCode = current.featureManualSnippet,
                    language = current.selectedLanguage,
                    onStreamProgress = { chars ->
                        _state.update { it.copy(featureState = FeatureExplorerUiState.Streaming(chars)) }
                    }
                )
                _state.update { it.copy(featureState = FeatureExplorerUiState.Success(result)) }
                runCatching {
                    sqlRepository.saveWorkspaceRecord(
                        toolType = "FEATURE_EXPLORER",
                        title = "${current.featureFile?.fileName ?: "Code Snippet"} (${result.featureCount} features)",
                        fileName = current.featureFile?.fileName,
                        summary = result.fileOverview,
                        contentText = result.toCopyableFeatureAnalysisText(),
                        language = current.selectedLanguage
                    )
                }.onFailure { Log.e(TAG, "Failed to save feature breakdown to SQL database", it) }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Feature exploration timed out", e)
                _state.update {
                    it.copy(
                        featureState = FeatureExplorerUiState.Error(
                            "Feature analysis timed out. Please try again."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Feature exploration failed", e)
                _state.update {
                    it.copy(
                        featureState = FeatureExplorerUiState.Error(
                            e.localizedMessage ?: "Failed to analyze file features."
                        )
                    )
                }
            }
        }
    }

    fun saveCommandToSql(entry: TermuxCommandEntry) {
        val currentLang = _state.value.selectedLanguage
        val description = when (currentLang) {
            ResponseLanguage.ENGLISH -> entry.descriptionEn
            ResponseLanguage.BANGLA -> entry.descriptionBn
            ResponseLanguage.BANGLISH -> entry.descriptionBanglish
        }
        viewModelScope.launch {
            runCatching {
                sqlRepository.saveWorkspaceRecord(
                    toolType = "TERMUX_COMMAND",
                    title = entry.title,
                    fileName = entry.category.label,
                    summary = description,
                    contentText = entry.command,
                    language = currentLang
                )
            }.onFailure { Log.e(TAG, "Failed to save Termux command to SQL database", it) }
        }
    }

    fun onSelectAiProvider(provider: AiProviderPreset) {
        _state.update { current ->
            val saved = current.providerProfiles[provider] ?: AiProviderConfig(provider = provider)
            current.copy(
                editingProvider = provider,
                apiKeyInputDraft = saved.apiKey,
                modelNameDraft = saved.modelName.ifBlank { provider.defaultModel },
                baseUrlDraft = saved.baseUrl.ifBlank { provider.defaultBaseUrl },
                discoveredModels = emptyList(),
                apiKeyTestState = ApiKeyTestUiState.Idle
            )
        }
    }

    fun onApiKeyInputChange(value: String) {
        _state.update {
            it.copy(
                apiKeyInputDraft = value,
                apiKeyTestState = ApiKeyTestUiState.Idle
            )
        }
    }

    fun onModelNameDraftChange(value: String) {
        _state.update {
            it.copy(
                modelNameDraft = value,
                apiKeyTestState = ApiKeyTestUiState.Idle
            )
        }
    }

    fun onBaseUrlDraftChange(value: String) {
        _state.update {
            it.copy(
                baseUrlDraft = value,
                apiKeyTestState = ApiKeyTestUiState.Idle
            )
        }
    }

    fun resetBaseUrlDraft() {
        _state.update {
            it.copy(
                baseUrlDraft = it.editingProvider.defaultBaseUrl,
                apiKeyTestState = ApiKeyTestUiState.Idle
            )
        }
    }

    fun saveAndActivateProvider(onSaved: (Boolean) -> Unit = {}) {
        val current = _state.value
        val provider = current.editingProvider
        val cleanedKey = current.apiKeyInputDraft.trim()
        val requiresKey = provider != AiProviderPreset.CUSTOM_OPENAI && provider != AiProviderPreset.GEMINI

        if (requiresKey && cleanedKey.isEmpty()) {
            onSaved(false)
            return
        }

        val configToSave = AiProviderConfig(
            provider = provider,
            apiKey = cleanedKey,
            modelName = current.modelNameDraft.trim().ifEmpty { provider.defaultModel },
            baseUrl = current.baseUrlDraft.trim().ifEmpty { provider.defaultBaseUrl }
        )

        viewModelScope.launch {
            runCatching {
                apiKeyPreferences.saveProviderConfig(configToSave, setAsActive = true)
            }.onSuccess {
                _state.update {
                    it.copy(
                        activeProviderConfig = configToSave,
                        apiKeyInputDraft = configToSave.apiKey,
                        modelNameDraft = configToSave.modelName,
                        baseUrlDraft = configToSave.baseUrl,
                        apiKeyTestState = ApiKeyTestUiState.Idle
                    )
                }
                onSaved(true)
            }.onFailure { err ->
                Log.e(TAG, "Failed to save AI provider configuration", err)
                _state.update {
                    it.copy(
                        apiKeyTestState = ApiKeyTestUiState.Error(
                            err.localizedMessage ?: "Failed to save provider configuration."
                        )
                    )
                }
            }
        }
    }

    fun resetEditingProvider(onCleared: () -> Unit = {}) {
        val provider = _state.value.editingProvider
        viewModelScope.launch {
            runCatching {
                apiKeyPreferences.clearProviderConfig(provider)
            }.onSuccess {
                _state.update { current ->
                    val defaultCfg = AiProviderConfig(provider = provider)
                    val updatedActive = if (current.activeProviderConfig.provider == provider) {
                        defaultCfg
                    } else {
                        current.activeProviderConfig
                    }
                    current.copy(
                        activeProviderConfig = updatedActive,
                        apiKeyInputDraft = "",
                        modelNameDraft = provider.defaultModel,
                        baseUrlDraft = provider.defaultBaseUrl,
                        discoveredModels = emptyList(),
                        apiKeyTestState = ApiKeyTestUiState.Idle
                    )
                }
                onCleared()
            }.onFailure { err ->
                Log.e(TAG, "Failed to reset AI provider configuration", err)
            }
        }
    }

    fun testEditingProviderConnection() {
        val current = _state.value
        val provider = current.editingProvider
        val savedForProvider = current.providerProfiles[provider]?.apiKey.orEmpty()
        val effectiveKey = current.apiKeyInputDraft.trim()
            .ifBlank { savedForProvider }
            .let { key ->
                if (key.isBlank() && provider == AiProviderPreset.GEMINI) {
                    GeminiRestClient.getConfiguredApiKey().orEmpty()
                } else {
                    key
                }
            }

        if (effectiveKey.isBlank() && provider != AiProviderPreset.CUSTOM_OPENAI) {
            _state.update {
                it.copy(
                    apiKeyTestState = ApiKeyTestUiState.Error(
                        "No API key entered. Paste your ${provider.displayName} API key first."
                    )
                )
            }
            return
        }

        val testConfig = AiProviderConfig(
            provider = provider,
            apiKey = effectiveKey,
            modelName = current.modelNameDraft.trim().ifEmpty { provider.defaultModel },
            baseUrl = current.baseUrlDraft.trim().ifEmpty { provider.defaultBaseUrl }
        )

        viewModelScope.launch {
            _state.update { it.copy(apiKeyTestState = ApiKeyTestUiState.Testing) }
            val res = UniversalAiRestClient.testConnectionAndFetchModels(testConfig)
            res.onSuccess { (msg, models) ->
                _state.update {
                    it.copy(
                        discoveredModels = models,
                        apiKeyTestState = ApiKeyTestUiState.Success(msg, models)
                    )
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        apiKeyTestState = ApiKeyTestUiState.Error(
                            err.localizedMessage ?: "Provider connection test failed."
                        )
                    )
                }
            }
        }
    }

    fun onProjectZipPicked(context: Context, uri: Uri) {
        viewModelScope.launch {
            _state.update { it.copy(projectReadError = null) }
            val result = readZipProjectFromUri(context, uri)
            result.onSuccess { bundle ->
                _state.update {
                    it.copy(
                        projectBundle = bundle,
                        projectReadError = null,
                        projectAnalyzerState = ProjectAnalyzerUiState.Idle
                    )
                }
            }.onFailure { err ->
                Log.e(TAG, "Failed to read project ZIP", err)
                _state.update {
                    it.copy(projectReadError = err.localizedMessage ?: "Could not read ZIP archive.")
                }
            }
        }
    }

    fun onProjectFilesPicked(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(projectReadError = null) }
            val currentBundle = _state.value.projectBundle
            val result = readMultipleFilesAsBundle(context, uris, existing = currentBundle)
            result.onSuccess { bundle ->
                _state.update {
                    it.copy(
                        projectBundle = bundle,
                        projectReadError = null,
                        projectAnalyzerState = ProjectAnalyzerUiState.Idle
                    )
                }
            }.onFailure { err ->
                Log.e(TAG, "Failed to read multiple project files", err)
                _state.update {
                    it.copy(projectReadError = err.localizedMessage ?: "Could not read selected files.")
                }
            }
        }
    }

    fun onRemoveProjectFile(path: String) {
        _state.update { current ->
            val bundle = current.projectBundle ?: return@update current
            val remaining = bundle.files.filterNot { it.path == path }
            if (remaining.isEmpty()) {
                current.copy(
                    projectBundle = null,
                    projectReadError = null,
                    projectAnalyzerState = ProjectAnalyzerUiState.Idle
                )
            } else {
                val updatedLabel = if (bundle.isZipArchive) bundle.sourceLabel else "${remaining.size} Project Files"
                current.copy(
                    projectBundle = bundle.copy(
                        sourceLabel = updatedLabel,
                        files = remaining
                    )
                )
            }
        }
    }

    fun onClearProjectBundle() {
        _state.update {
            it.copy(
                projectBundle = null,
                projectReadError = null,
                projectAnalyzerState = ProjectAnalyzerUiState.Idle
            )
        }
    }

    fun onProjectTargetEnvChange(value: String) {
        _state.update { it.copy(projectTargetEnv = value) }
    }

    fun analyzeProjectBundle() {
        val current = _state.value
        val bundle = current.projectBundle
        if (bundle == null || bundle.files.isEmpty()) {
            _state.update {
                it.copy(
                    projectAnalyzerState = ProjectAnalyzerUiState.Error(
                        "Please select a .zip archive or multiple project files first."
                    )
                )
            }
            return
        }

        viewModelScope.launch {
            _state.update { it.copy(projectAnalyzerState = ProjectAnalyzerUiState.Loading) }
            try {
                val result = repository.analyzeMultiFileProject(
                    bundle = bundle,
                    targetEnvironment = current.projectTargetEnv,
                    language = current.selectedLanguage,
                    onStreamProgress = { chars ->
                        _state.update { it.copy(projectAnalyzerState = ProjectAnalyzerUiState.Streaming(chars)) }
                    }
                )
                _state.update { it.copy(projectAnalyzerState = ProjectAnalyzerUiState.Success(result)) }
                runCatching {
                    sqlRepository.saveWorkspaceRecord(
                        toolType = "PROJECT_ZIP",
                        title = result.projectName,
                        fileName = bundle.sourceLabel,
                        summary = "${bundle.files.size} files • ${result.crossFileIssues.size} issues",
                        contentText = result.toCopyableProjectAnalysisText(),
                        language = current.selectedLanguage
                    )
                }.onFailure { Log.e(TAG, "Failed to save project ZIP scan to SQL database", it) }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Project ZIP analysis timed out", e)
                _state.update {
                    it.copy(
                        projectAnalyzerState = ProjectAnalyzerUiState.Error(
                            "Project scan timed out. Try again or remove large files."
                        )
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Project ZIP analysis failed", e)
                _state.update {
                    it.copy(
                        projectAnalyzerState = ProjectAnalyzerUiState.Error(
                            e.localizedMessage ?: "Failed to analyze project."
                        )
                    )
                }
            }
        }
    }
}
