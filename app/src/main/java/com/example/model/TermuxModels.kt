package com.example.model

enum class ResponseLanguage(val label: String, val instruction: String) {
    ENGLISH(
        label = "English",
        instruction = "Write all explanations, problemTitle, rootCauseSummary, step titles, step explanations, and proTip in clear, concise English. Keep all Termux commands and package names in exact executable bash syntax."
    ),
    BANGLA(
        label = "বাংলা",
        instruction = "Write problemTitle, rootCauseSummary, step titles, step explanations, and proTip in natural, easy-to-understand Bengali script (বাংলা). Keep all Termux commands, file paths, and package names in exact executable English bash syntax."
    ),
    BANGLISH(
        label = "Banglish",
        instruction = "Write problemTitle, rootCauseSummary, step titles, step explanations, and proTip in clear, friendly Banglish (Bengali language written using English letters, e.g., 'Apnar Python package install kora nei'). Keep all Termux commands, file paths, and package names in exact executable bash syntax."
    )
}

enum class AppLanguage(val tag: String, val label: String) {
    ENGLISH("en", "English"),
    BANGLA("bn", "বাংলা")
}

data class LoadedFileInfo(
    val fileName: String,
    val extension: String,
    val languageLabel: String,
    val sizeBytes: Long,
    val content: String,
    val isTruncated: Boolean,
    val isBinary: Boolean,
    val lineCount: Int
)

data class GuidelineStep(
    val stepNumber: Int,
    val title: String,
    val explanation: String,
    val command: String?
)

data class DiagnosisResult(
    val problemTitle: String,
    val category: String,
    val rootCauseSummary: String,
    val requiredTermuxPackages: List<String>,
    val requiredRuntimePackages: List<String>,
    val steps: List<GuidelineStep>,
    val allInOneCommand: String,
    val proTip: String
)

data class DiagnosisRecord(
    val id: Long,
    val fileName: String?,
    val terminalPreview: String,
    val result: DiagnosisResult,
    val createdAt: Long = System.currentTimeMillis()
)

sealed interface DiagnosisUiState {
    data object Idle : DiagnosisUiState
    data object Loading : DiagnosisUiState
    data class Streaming(val receivedChars: Int) : DiagnosisUiState
    data class Success(val result: DiagnosisResult) : DiagnosisUiState
    data class Error(val message: String) : DiagnosisUiState
}

fun DiagnosisResult.toCopyableGuidelinesText(): String = buildString {
    appendLine("=== TERMUX AID DIAGNOSIS ===")
    appendLine("Problem: $problemTitle")
    appendLine("Category: $category")
    appendLine()
    appendLine("Summary:")
    appendLine(rootCauseSummary)
    appendLine()
    if (requiredTermuxPackages.isNotEmpty()) {
        appendLine("Required Termux Packages (pkg):")
        appendLine("pkg install -y ${requiredTermuxPackages.joinToString(" ")}")
        appendLine()
    }
    if (requiredRuntimePackages.isNotEmpty()) {
        appendLine("Required Language/Runtime Packages:")
        requiredRuntimePackages.forEach { appendLine("- $it") }
        appendLine()
    }
    appendLine("Step-by-Step Guidelines:")
    steps.forEach { step ->
        appendLine("${step.stepNumber}. ${step.title}")
        appendLine("   ${step.explanation}")
        if (!step.command.isNullOrBlank()) {
            appendLine("   Command: ${step.command}")
        }
    }
    if (allInOneCommand.isNotBlank()) {
        appendLine()
        appendLine("All-in-One Termux Command:")
        appendLine(allInOneCommand)
    }
    if (proTip.isNotBlank()) {
        appendLine()
        appendLine("Termux Tip:")
        appendLine(proTip)
    }
}

enum class AppScreen {
    TROUBLESHOOT,
    PROJECT_RUNNER,
    BUG_FIXER,
    FEATURE_EXPLORER,
    COMMAND_LIBRARY,
    API_SETTINGS,
    PROJECT_ANALYZER
}

data class ProjectRunStep(
    val stepNumber: Int,
    val title: String,
    val instruction: String,
    val command: String
)

data class ProjectRunGuideResult(
    val projectTitle: String,
    val targetEnvironment: String,
    val overview: String,
    val steps: List<ProjectRunStep>,
    val allCommandsScript: String
)

sealed interface ProjectRunnerUiState {
    data object Idle : ProjectRunnerUiState
    data object Loading : ProjectRunnerUiState
    data class Streaming(val receivedChars: Int) : ProjectRunnerUiState
    data class Success(val result: ProjectRunGuideResult) : ProjectRunnerUiState
    data class Error(val message: String) : ProjectRunnerUiState
}

fun ProjectRunGuideResult.toCopyableRunGuideText(): String = buildString {
    appendLine("=== PROJECT RUN GUIDELINES ===")
    appendLine("Project: $projectTitle")
    appendLine("Run Target: $targetEnvironment")
    appendLine()
    appendLine("Overview:")
    appendLine(overview)
    appendLine()
    appendLine("Commands & Steps:")
    steps.forEach { step ->
        appendLine("${step.stepNumber}. ${step.title}")
        if (step.instruction.isNotBlank()) {
            appendLine("   ${step.instruction}")
        }
        if (step.command.isNotBlank()) {
            appendLine("   $ ${step.command}")
        }
    }
    if (allCommandsScript.isNotBlank()) {
        appendLine()
        appendLine("All Commands (Ready to Run):")
        appendLine(allCommandsScript)
    }
}

data class BugLocationItem(
    val severity: String,
    val lineOrSection: String,
    val bugTitle: String,
    val potentialProblem: String,
    val fixGuideline: String
)

data class BugScanResult(
    val fileSummary: String,
    val bugCount: Int,
    val bugs: List<BugLocationItem>
)

data class FixedFileResult(
    val fixedFileName: String,
    val fixSummary: String,
    val changesApplied: List<String>,
    val fixedFileContent: String
)

sealed interface BugScanUiState {
    data object Idle : BugScanUiState
    data object Loading : BugScanUiState
    data class Streaming(val receivedChars: Int) : BugScanUiState
    data class Success(val result: BugScanResult) : BugScanUiState
    data class Error(val message: String) : BugScanUiState
}

sealed interface BugFixUiState {
    data object Idle : BugFixUiState
    data object Loading : BugFixUiState
    data class Streaming(val receivedChars: Int) : BugFixUiState
    data class Success(val result: FixedFileResult) : BugFixUiState
    data class Error(val message: String) : BugFixUiState
}

data class BugFixPromptResult(
    val promptFileName: String,
    val promptTitle: String,
    val promptContent: String
)

sealed interface BugPromptUiState {
    data object Idle : BugPromptUiState
    data object Loading : BugPromptUiState
    data class Streaming(val receivedChars: Int) : BugPromptUiState
    data class Success(val result: BugFixPromptResult) : BugPromptUiState
    data class Error(val message: String) : BugPromptUiState
}

fun BugScanResult.toCopyableBugReportText(): String = buildString {
    appendLine("=== BUG SCAN REPORT & GUIDELINES ===")
    appendLine("Total Bugs / Issues Found: $bugCount")
    appendLine("Summary: $fileSummary")
    appendLine()
    if (bugs.isEmpty()) {
        appendLine("No critical bugs detected.")
    } else {
        bugs.forEachIndexed { index, bug ->
            appendLine("${index + 1}. [${bug.severity}] ${bug.bugTitle}")
            appendLine("   Location: ${bug.lineOrSection}")
            appendLine("   Potential Problem: ${bug.potentialProblem}")
            appendLine("   Guideline: ${bug.fixGuideline}")
            appendLine()
        }
    }
}

data class FileFeatureItem(
    val featureNumber: Int,
    val featureName: String,
    val purpose: String,
    val locationHint: String,
    val howItWorksSteps: List<String>
)

data class FileFeatureAnalysisResult(
    val fileOverview: String,
    val featureCount: Int,
    val features: List<FileFeatureItem>
)

sealed interface FeatureExplorerUiState {
    data object Idle : FeatureExplorerUiState
    data object Loading : FeatureExplorerUiState
    data class Streaming(val receivedChars: Int) : FeatureExplorerUiState
    data class Success(val result: FileFeatureAnalysisResult) : FeatureExplorerUiState
    data class Error(val message: String) : FeatureExplorerUiState
}

fun FileFeatureAnalysisResult.toCopyableFeatureAnalysisText(): String = buildString {
    appendLine("=== FILE FEATURES & STEP-BY-STEP FLOW ===")
    appendLine("Total Features Found: $featureCount")
    appendLine("Overview: $fileOverview")
    appendLine()
    features.forEach { feature ->
        appendLine("${feature.featureNumber}. ${feature.featureName}")
        if (feature.locationHint.isNotBlank()) {
            appendLine("   Location: ${feature.locationHint}")
        }
        if (feature.purpose.isNotBlank()) {
            appendLine("   Purpose: ${feature.purpose}")
        }
        if (feature.howItWorksSteps.isNotEmpty()) {
            appendLine("   How It Works (Step-by-Step):")
            feature.howItWorksSteps.forEachIndexed { idx, step ->
                appendLine("     Step ${idx + 1}: $step")
            }
        }
        appendLine()
    }
}

enum class CommandEnvironment(val label: String, val shortBadge: String) {
    ALL("All Platforms", "All"),
    TERMUX("Termux (Android)", "Termux"),
    WINDOWS_CLI("Windows CLI", "Windows"),
    VPS_LINUX("VPS (Linux)", "VPS Linux")
}

enum class CommandCategory(val label: String) {
    ALL("All"),
    WEBSITES("Websites & Servers"),
    TELEGRAM_BOT("Telegram Bot"),
    SETUP("Setup & Storage"),
    PKG("Packages & Upgrade"),
    PYTHON("Python & Pip"),
    NODE("Node.js & NPM"),
    GIT("Git & GitHub"),
    FILES("Files & Perms"),
    NETWORK("Network & SSH"),
    DISTROS("Distro & Editors"),
    LANGUAGES("C / PHP / Java")
}

data class TermuxCommandEntry(
    val id: String,
    val title: String,
    val category: CommandCategory,
    val command: String,
    val descriptionEn: String,
    val descriptionBn: String,
    val descriptionBanglish: String,
    val environment: CommandEnvironment = CommandEnvironment.TERMUX
) {
    val searchIndex: String =
        "$title $command ${category.label} ${environment.label} $descriptionEn $descriptionBn $descriptionBanglish".lowercase()
}

sealed interface ApiKeyTestUiState {
    data object Idle : ApiKeyTestUiState
    data object Testing : ApiKeyTestUiState
    data class Success(val message: String, val discoveredModels: List<String> = emptyList()) : ApiKeyTestUiState
    data class Error(val message: String) : ApiKeyTestUiState
}

enum class AiProviderPreset(
    val id: String,
    val displayName: String,
    val shortBadge: String,
    val defaultBaseUrl: String,
    val defaultModel: String,
    val suggestedModels: List<String>,
    val keyHint: String,
    val supportsCustomBaseUrl: Boolean = true
) {
    GEMINI(
        id = "gemini",
        displayName = "Google Gemini",
        shortBadge = "Gemini",
        defaultBaseUrl = "https://generativelanguage.googleapis.com/v1beta/models",
        defaultModel = "gemini-4-hydrogen",
        suggestedModels = listOf(
            "gemini-4-hydrogen",
            "gemini-2.5-flash",
            "gemini-2.5-pro",
            "gemini-3.5-flash-lite"
        ),
        keyHint = "AIzaSy..."
    ),
    OPENAI(
        id = "openai",
        displayName = "OpenAI (ChatGPT)",
        shortBadge = "OpenAI",
        defaultBaseUrl = "https://api.openai.com/v1",
        defaultModel = "gpt-4o-mini",
        suggestedModels = listOf("gpt-4o-mini", "gpt-4o", "gpt-4.1-mini", "o3-mini"),
        keyHint = "sk-proj-..."
    ),
    OPENROUTER(
        id = "openrouter",
        displayName = "OpenRouter",
        shortBadge = "OpenRouter",
        defaultBaseUrl = "https://openrouter.ai/api/v1",
        defaultModel = "google/gemini-2.5-flash",
        suggestedModels = listOf(
            "google/gemini-2.5-flash",
            "openai/gpt-4o-mini",
            "anthropic/claude-3.5-sonnet",
            "deepseek/deepseek-chat"
        ),
        keyHint = "sk-or-v1-..."
    ),
    GROQ(
        id = "groq",
        displayName = "Groq (Fast)",
        shortBadge = "Groq",
        defaultBaseUrl = "https://api.groq.com/openai/v1",
        defaultModel = "llama-3.3-70b-versatile",
        suggestedModels = listOf(
            "llama-3.3-70b-versatile",
            "llama-3.1-8b-instant",
            "mixtral-8x7b-32768"
        ),
        keyHint = "gsk_..."
    ),
    DEEPSEEK(
        id = "deepseek",
        displayName = "DeepSeek",
        shortBadge = "DeepSeek",
        defaultBaseUrl = "https://api.deepseek.com/v1",
        defaultModel = "deepseek-chat",
        suggestedModels = listOf("deepseek-chat", "deepseek-reasoner"),
        keyHint = "sk-..."
    ),
    ANTHROPIC(
        id = "anthropic",
        displayName = "Anthropic (Claude)",
        shortBadge = "Claude",
        defaultBaseUrl = "https://api.anthropic.com/v1",
        defaultModel = "claude-sonnet-4-20250514",
        suggestedModels = listOf(
            "claude-sonnet-4-20250514",
            "claude-3-5-haiku-latest",
            "claude-3-7-sonnet-latest"
        ),
        keyHint = "sk-ant-..."
    ),
    CUSTOM_OPENAI(
        id = "custom_openai",
        displayName = "Custom OpenAI-Compatible",
        shortBadge = "Custom API",
        defaultBaseUrl = "https://api.together.xyz/v1",
        defaultModel = "meta-llama/Llama-3.3-70B-Instruct-Turbo",
        suggestedModels = emptyList(),
        keyHint = "Enter API key (or 'ollama' for local)"
    );

    companion object {
        fun fromId(id: String?): AiProviderPreset =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: GEMINI
    }
}

data class AiProviderConfig(
    val provider: AiProviderPreset = AiProviderPreset.GEMINI,
    val apiKey: String = "",
    val modelName: String = provider.defaultModel,
    val baseUrl: String = provider.defaultBaseUrl
)

data class ProjectFileEntry(
    val path: String,
    val languageLabel: String,
    val sizeBytes: Long,
    val lineCount: Int,
    val content: String,
    val isTruncated: Boolean
)

data class LoadedProjectBundle(
    val sourceLabel: String,
    val isZipArchive: Boolean,
    val totalDiscoveredEntries: Int,
    val skippedEntriesCount: Int,
    val files: List<ProjectFileEntry>
)

data class ProjectFileRole(
    val fileName: String,
    val roleSummary: String
)

data class ProjectIssueItem(
    val severity: String,
    val filesInvolved: String,
    val title: String,
    val description: String,
    val fixSuggestion: String
)

data class ProjectAnalysisResult(
    val projectName: String,
    val entryPointFile: String,
    val architectureSummary: String,
    val detectedTechStack: List<String>,
    val fileRoles: List<ProjectFileRole>,
    val crossFileIssues: List<ProjectIssueItem>,
    val setupAndRunCommands: List<String>
)

sealed interface ProjectAnalyzerUiState {
    data object Idle : ProjectAnalyzerUiState
    data object Loading : ProjectAnalyzerUiState
    data class Streaming(val receivedChars: Int) : ProjectAnalyzerUiState
    data class Success(val result: ProjectAnalysisResult) : ProjectAnalyzerUiState
    data class Error(val message: String) : ProjectAnalyzerUiState
}

fun ProjectAnalysisResult.toCopyableProjectAnalysisText(): String = buildString {
    appendLine("=== MULTI-FILE / ZIP PROJECT ANALYSIS ===")
    appendLine("Project: $projectName")
    if (entryPointFile.isNotBlank()) {
        appendLine("Entry Point: $entryPointFile")
    }
    if (detectedTechStack.isNotEmpty()) {
        appendLine("Tech Stack: ${detectedTechStack.joinToString(", ")}")
    }
    appendLine()
    appendLine("Architecture Overview:")
    appendLine(architectureSummary)
    appendLine()
    if (fileRoles.isNotEmpty()) {
        appendLine("Files & Roles:")
        fileRoles.forEach { role ->
            appendLine("- ${role.fileName}: ${role.roleSummary}")
        }
        appendLine()
    }
    if (crossFileIssues.isNotEmpty()) {
        appendLine("Cross-File Bugs & Risks:")
        crossFileIssues.forEachIndexed { idx, issue ->
            appendLine("${idx + 1}. [${issue.severity}] ${issue.title} (${issue.filesInvolved})")
            appendLine("   Problem: ${issue.description}")
            appendLine("   Fix: ${issue.fixSuggestion}")
        }
        appendLine()
    }
    if (setupAndRunCommands.isNotEmpty()) {
        appendLine("Setup & Run Commands:")
        setupAndRunCommands.forEach { cmd ->
            appendLine("$ $cmd")
        }
    }
}



