package com.example.data

import android.util.Log
import com.example.model.AiProviderConfig
import com.example.model.AiProviderPreset
import com.example.model.BugFixPromptResult
import com.example.model.BugLocationItem
import com.example.model.BugScanResult
import com.example.model.DiagnosisResult
import com.example.model.FileFeatureAnalysisResult
import com.example.model.FileFeatureItem
import com.example.model.FixedFileResult
import com.example.model.GuidelineStep
import com.example.model.LoadedFileInfo
import com.example.model.LoadedProjectBundle
import com.example.model.ProjectAnalysisResult
import com.example.model.ProjectFileRole
import com.example.model.ProjectIssueItem
import com.example.model.ProjectRunGuideResult
import com.example.model.ProjectRunStep
import com.example.model.ResponseLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "TermuxDiagnosticsRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class TermuxDiagnosticsRepository(
    private val activeConfigProvider: suspend () -> AiProviderConfig = { AiProviderConfig() }
) {

    private val diagnosisSchema = Schema.obj(
        properties = mapOf(
            "problemTitle" to Schema.string(
                description = "Short, clear title describing why the file fails in Termux"
            ),
            "category" to Schema.enumeration(
                values = listOf(
                    "MISSING_PACKAGE",
                    "PERMISSION_ERROR",
                    "SYNTAX_OR_CODE_BUG",
                    "ENVIRONMENT_OR_PATH",
                    "BINARY_COMPATIBILITY",
                    "NETWORK_OR_REPO",
                    "OTHER"
                ),
                description = "Root cause category"
            ),
            "rootCauseSummary" to Schema.string(
                description = "Concise explanation of what went wrong and why the file could not run in Termux"
            ),
            "requiredTermuxPackages" to Schema.array(
                items = Schema.string(),
                description = "Exact Termux pkg package names to install (e.g. python, clang, nodejs, git, dos2unix). Empty list if none needed."
            ),
            "requiredRuntimePackages" to Schema.array(
                items = Schema.string(),
                description = "Exact runtime/language package install commands (e.g. 'pip install requests', 'npm install axios'). Empty list if none needed."
            ),
            "steps" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "stepNumber" to Schema.integer(description = "1-based step index"),
                        "title" to Schema.string(description = "Short step action title"),
                        "explanation" to Schema.string(description = "Clear instruction explaining what this step does"),
                        "command" to Schema.string(
                            description = "Exact copy-ready bash command for Termux, or empty string if no command is required for this step",
                            nullable = true
                        )
                    ),
                    optionalProperties = listOf("command")
                ),
                description = "Ordered troubleshooting and installation steps"
            ),
            "allInOneCommand" to Schema.string(
                description = "A single chained bash command (using &&) to update/install required packages and run or fix the file in Termux"
            ),
            "proTip" to Schema.string(
                description = "One practical Termux-specific tip (e.g. termux-setup-storage, termux-change-repo, proot-distro, or Termux shebang)"
            )
        )
    )

    private val diagnosisSystemText = """
        You are Termux Aid, an expert Android Termux Linux environment troubleshooter.
        Your job is to diagnose why a user's file/script fails to run in Termux on Android,
        identify exact missing Termux packages (`pkg install ...`) or language packages (`pip`, `npm`, `cargo`, `gem`),
        permission issues (`chmod +x`, `termux-setup-storage`, Android `/sdcard` noexec restriction),
        shebang mismatches (`#!/data/data/com.termux/files/usr/bin/bash` or `#!/usr/bin/env python3`),
        CRLF line endings (`dos2unix`), missing C/Rust compilers for native wheels (`clang`, `make`, `python-dev`, `libxml2`, `libxslt`),
        or glibc vs bionic binary incompatibility (`CANNOT LINK EXECUTABLE`, `proot-distro`).
        Always give accurate, safe, copy-ready Termux commands. Never invent fake packages.
        Keep `allInOneCommand` directly executable in Termux.
    """.trimIndent()

    private val systemPrompt = content { text(diagnosisSystemText) }

    private val diagnosisRestSchema by lazy {
        GeminiRestClient.schemaObj(
            properties = mapOf(
                "problemTitle" to GeminiRestClient.schemaStr("Short, clear title describing why the file fails in Termux"),
                "category" to GeminiRestClient.schemaEnum(
                    listOf("MISSING_PACKAGE", "PERMISSION_ERROR", "SYNTAX_OR_CODE_BUG", "ENVIRONMENT_OR_PATH", "BINARY_COMPATIBILITY", "NETWORK_OR_REPO", "OTHER"),
                    "Root cause category"
                ),
                "rootCauseSummary" to GeminiRestClient.schemaStr("Concise explanation of what went wrong and why the file could not run in Termux"),
                "requiredTermuxPackages" to GeminiRestClient.schemaArr(GeminiRestClient.schemaStr(), "Exact Termux pkg package names to install"),
                "requiredRuntimePackages" to GeminiRestClient.schemaArr(GeminiRestClient.schemaStr(), "Exact runtime/language package install commands"),
                "steps" to GeminiRestClient.schemaArr(
                    GeminiRestClient.schemaObj(
                        properties = mapOf(
                            "stepNumber" to GeminiRestClient.schemaInt("1-based step index"),
                            "title" to GeminiRestClient.schemaStr("Short step action title"),
                            "explanation" to GeminiRestClient.schemaStr("Clear instruction explaining what this step does"),
                            "command" to GeminiRestClient.schemaStr("Exact copy-ready bash command for Termux", nullable = true)
                        ),
                        optionalProperties = setOf("command")
                    ),
                    "Ordered troubleshooting and installation steps"
                ),
                "allInOneCommand" to GeminiRestClient.schemaStr("A single chained bash command (using &&) to update/install required packages and run or fix the file in Termux"),
                "proTip" to GeminiRestClient.schemaStr("One practical Termux-specific tip")
            )
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = diagnosisSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private val runnerSchema = Schema.obj(
        properties = mapOf(
            "projectTitle" to Schema.string(
                description = "Detected project or file type title"
            ),
            "targetEnvironment" to Schema.string(
                description = "Target platform/environment where the user wants to run the project"
            ),
            "overview" to Schema.string(
                description = "Concise overview of prerequisites and how to run this project on the target platform"
            ),
            "steps" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "stepNumber" to Schema.integer(description = "1-based step index"),
                        "title" to Schema.string(description = "Short step title"),
                        "instruction" to Schema.string(description = "What this step sets up or runs"),
                        "command" to Schema.string(description = "Exact copy-ready command for the target terminal/environment")
                    )
                ),
                description = "Ordered setup, dependency installation, and run commands"
            ),
            "allCommandsScript" to Schema.string(
                description = "All required commands combined sequentially (one per line or chained) ready to copy and paste"
            )
        )
    )

    private val runnerSystemText = """
        You are an expert software environment & DevOps guide.
        Given a user's project file (or code snippet) and the target platform/environment where they want to run it
        (e.g. Termux, Ubuntu/Linux, Windows PowerShell/CMD, macOS, Kali NetHunter, Docker, VS Code, Android Pydroid, etc.),
        provide accurate, complete setup & execution guidelines and every exact command needed to install dependencies and run the project cleanly.
        Never invent fake packages. Keep all commands copy-ready and tailored specifically to the user's chosen target environment.
    """.trimIndent()

    private val runnerSystemPrompt = content { text(runnerSystemText) }

    private val runnerRestSchema by lazy {
        GeminiRestClient.schemaObj(
            properties = mapOf(
                "projectTitle" to GeminiRestClient.schemaStr("Detected project or file type title"),
                "targetEnvironment" to GeminiRestClient.schemaStr("Target platform/environment where the user wants to run the project"),
                "overview" to GeminiRestClient.schemaStr("Concise overview of prerequisites and how to run this project on the target platform"),
                "steps" to GeminiRestClient.schemaArr(
                    GeminiRestClient.schemaObj(
                        properties = mapOf(
                            "stepNumber" to GeminiRestClient.schemaInt("1-based step index"),
                            "title" to GeminiRestClient.schemaStr("Short step title"),
                            "instruction" to GeminiRestClient.schemaStr("What this step sets up or runs"),
                            "command" to GeminiRestClient.schemaStr("Exact copy-ready command for the target terminal/environment")
                        )
                    ),
                    "Ordered setup, dependency installation, and run commands"
                ),
                "allCommandsScript" to GeminiRestClient.schemaStr("All required commands combined sequentially")
            )
        )
    }

    private fun buildRunnerConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = runnerSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryRunnerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildRunnerConfig(ThinkingLevel.LOW),
            systemInstruction = runnerSystemPrompt
        )
    }

    private val fallbackRunnerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildRunnerConfig(ThinkingLevel.MINIMAL),
            systemInstruction = runnerSystemPrompt
        )
    }

    private val bugScanSchema = Schema.obj(
        properties = mapOf(
            "fileSummary" to Schema.string(
                description = "Overall code health summary and what the file does"
            ),
            "bugCount" to Schema.integer(
                description = "Total number of bugs, syntax errors, runtime traps, or security issues found"
            ),
            "bugs" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "severity" to Schema.enumeration(
                            values = listOf("CRITICAL", "HIGH", "MEDIUM", "LOW"),
                            description = "Severity level of this bug"
                        ),
                        "lineOrSection" to Schema.string(
                            description = "Exact line number(s), function, or code snippet location where the bug exists"
                        ),
                        "bugTitle" to Schema.string(
                            description = "Concise title of the bug"
                        ),
                        "potentialProblem" to Schema.string(
                            description = "What error, crash, wrong output, or vulnerability this bug will cause"
                        ),
                        "fixGuideline" to Schema.string(
                            description = "Clear guideline explaining how to fix this bug"
                        )
                    )
                ),
                description = "List of bugs and locations found in the file"
            )
        )
    )

    private val bugScanSystemText = """
        You are an expert code auditor and bug hunter.
        Inspect the user's source file or code snippet carefully line by line.
        Identify every syntax error, runtime crash, edge-case bug, missing import, wrong path, infinite loop, or security vulnerability.
        Always specify the exact line number or section where each bug lives, explain what problem it causes, and give clear fix guidelines.
    """.trimIndent()

    private val bugScanSystemPrompt = content { text(bugScanSystemText) }

    private val bugScanRestSchema by lazy {
        GeminiRestClient.schemaObj(
            properties = mapOf(
                "fileSummary" to GeminiRestClient.schemaStr("Overall code health summary and what the file does"),
                "bugCount" to GeminiRestClient.schemaInt("Total number of bugs found"),
                "bugs" to GeminiRestClient.schemaArr(
                    GeminiRestClient.schemaObj(
                        properties = mapOf(
                            "severity" to GeminiRestClient.schemaEnum(listOf("CRITICAL", "HIGH", "MEDIUM", "LOW"), "Severity level of this bug"),
                            "lineOrSection" to GeminiRestClient.schemaStr("Exact line number(s), function, or code snippet location"),
                            "bugTitle" to GeminiRestClient.schemaStr("Concise title of the bug"),
                            "potentialProblem" to GeminiRestClient.schemaStr("What error, crash, wrong output, or vulnerability this bug will cause"),
                            "fixGuideline" to GeminiRestClient.schemaStr("Clear guideline explaining how to fix this bug")
                        )
                    ),
                    "List of bugs and locations found in the file"
                )
            )
        )
    }

    private fun buildBugScanConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = bugScanSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryBugScanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildBugScanConfig(ThinkingLevel.LOW),
            systemInstruction = bugScanSystemPrompt
        )
    }

    private val fallbackBugScanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildBugScanConfig(ThinkingLevel.MINIMAL),
            systemInstruction = bugScanSystemPrompt
        )
    }

    private val bugFixSchema = Schema.obj(
        properties = mapOf(
            "fixSummary" to Schema.string(
                description = "Summary of all bugs fixed in the repaired file"
            ),
            "changesApplied" to Schema.array(
                items = Schema.string(),
                description = "Short bullet list of each specific change made to fix bugs"
            ),
            "fixedFileContent" to Schema.string(
                description = "The complete, runnable, bug-free repaired file source code from start to finish (do not omit unchanged lines)"
            )
        )
    )

    private val bugFixSystemText = """
        You are an expert automated software repair engineer.
        Fix every bug, syntax issue, runtime crash, and bad edge case in the provided file while preserving the user's intended logic and style.
        Output the COMPLETE repaired file content inside `fixedFileContent` so the user can download and run it immediately without missing lines.
    """.trimIndent()

    private val bugFixSystemPrompt = content { text(bugFixSystemText) }

    private val bugFixRestSchema by lazy {
        GeminiRestClient.schemaObj(
            properties = mapOf(
                "fixSummary" to GeminiRestClient.schemaStr("Summary of all bugs fixed in the repaired file"),
                "changesApplied" to GeminiRestClient.schemaArr(GeminiRestClient.schemaStr(), "Short bullet list of each specific change made"),
                "fixedFileContent" to GeminiRestClient.schemaStr("The complete, runnable, bug-free repaired file source code from start to finish")
            )
        )
    }

    private fun buildBugFixConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = bugFixSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryBugFixModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildBugFixConfig(ThinkingLevel.LOW),
            systemInstruction = bugFixSystemPrompt
        )
    }

    private val fallbackBugFixModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildBugFixConfig(ThinkingLevel.MINIMAL),
            systemInstruction = bugFixSystemPrompt
        )
    }

    private val bugPromptSchema = Schema.obj(
        properties = mapOf(
            "promptTitle" to Schema.string(
                description = "Short title describing the generated bug-fix prompt file"
            ),
            "promptContent" to Schema.string(
                description = "Complete, well-structured AI coding prompt text instructing an assistant exactly where every bug is, what must be fixed, constraints to preserve, and including the full original code"
            )
        )
    )

    private val bugPromptSystemText = """
        You are a senior prompt engineer for software debugging.
        Given a source file (and optional bug scan findings), craft a crystal-clear, standalone prompt file (`promptContent`)
        that the user can save as a .txt file or pass to any AI coding tool to fix every bug in the file.
        Include:
        1) Role & Objective
        2) File Context & Language
        3) Exact Bug Locations, Root Causes & Repair Requirements
        4) Constraints (preserve intended logic, handle edge cases, return complete runnable code)
        5) The complete original source code block.
    """.trimIndent()

    private val bugPromptSystemPrompt = content { text(bugPromptSystemText) }

    private val bugPromptRestSchema by lazy {
        GeminiRestClient.schemaObj(
            properties = mapOf(
                "promptTitle" to GeminiRestClient.schemaStr("Short title describing the generated bug-fix prompt file"),
                "promptContent" to GeminiRestClient.schemaStr("Complete, well-structured AI coding prompt text")
            )
        )
    }

    private fun buildBugPromptConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = bugPromptSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryBugPromptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildBugPromptConfig(ThinkingLevel.LOW),
            systemInstruction = bugPromptSystemPrompt
        )
    }

    private val fallbackBugPromptModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildBugPromptConfig(ThinkingLevel.MINIMAL),
            systemInstruction = bugPromptSystemPrompt
        )
    }

    private val featureExplorerSchema = Schema.obj(
        properties = mapOf(
            "fileOverview" to Schema.string(
                description = "High-level summary explaining what this entire file/script is built to do"
            ),
            "featureCount" to Schema.integer(
                description = "Total number of distinct features/capabilities discovered in the file"
            ),
            "features" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "featureNumber" to Schema.integer(description = "1-based feature index"),
                        "featureName" to Schema.string(description = "Clear descriptive name of this feature"),
                        "purpose" to Schema.string(description = "What this feature accomplishes for the user or program"),
                        "locationHint" to Schema.string(description = "Function, class, or line range in the file where this feature lives"),
                        "howItWorksSteps" to Schema.array(
                            items = Schema.string(),
                            description = "Ordered step-by-step explanation (dape dape) of exactly how this feature executes from start to finish"
                        )
                    )
                ),
                description = "Detailed list of all features inside the file and how each works step-by-step"
            )
        )
    )

    private val featureExplorerSystemText = """
        You are an expert code architect and technical educator.
        Inspect the provided file or code snippet carefully and break down EVERY feature, module, or capability inside it.
        For each feature:
        1) Give it a clear, accurate name (`featureName`).
        2) Explain its purpose (`purpose`) and where it is in the code (`locationHint`).
        3) Explain step-by-step (`howItWorksSteps`) how it executes in sequence from input/trigger to output/result so even a learner clearly understands how the code works.
    """.trimIndent()

    private val featureExplorerSystemPrompt = content { text(featureExplorerSystemText) }

    private val featureExplorerRestSchema by lazy {
        GeminiRestClient.schemaObj(
            properties = mapOf(
                "fileOverview" to GeminiRestClient.schemaStr("High-level summary explaining what this entire file/script is built to do"),
                "featureCount" to GeminiRestClient.schemaInt("Total number of distinct features discovered in the file"),
                "features" to GeminiRestClient.schemaArr(
                    GeminiRestClient.schemaObj(
                        properties = mapOf(
                            "featureNumber" to GeminiRestClient.schemaInt("1-based feature index"),
                            "featureName" to GeminiRestClient.schemaStr("Clear descriptive name of this feature"),
                            "purpose" to GeminiRestClient.schemaStr("What this feature accomplishes"),
                            "locationHint" to GeminiRestClient.schemaStr("Function, class, or line range in the file"),
                            "howItWorksSteps" to GeminiRestClient.schemaArr(
                                GeminiRestClient.schemaStr(),
                                "Ordered step-by-step explanation of how this feature works"
                            )
                        )
                    ),
                    "Detailed list of all features inside the file"
                )
            )
        )
    }

    private fun buildFeatureExplorerConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = featureExplorerSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryFeatureExplorerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildFeatureExplorerConfig(ThinkingLevel.LOW),
            systemInstruction = featureExplorerSystemPrompt
        )
    }

    private val fallbackFeatureExplorerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildFeatureExplorerConfig(ThinkingLevel.MINIMAL),
            systemInstruction = featureExplorerSystemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryModel,
        fallback: GenerativeModel = fallbackModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun executeAiJsonStream(
        promptText: String,
        systemText: String,
        restSchema: JSONObject,
        maxOutputTokens: Int,
        primaryFirebaseModel: GenerativeModel,
        fallbackFirebaseModel: GenerativeModel,
        onStreamProgress: (Int) -> Unit
    ): String {
        val activeConfig = activeConfigProvider()
        if (activeConfig.provider != AiProviderPreset.GEMINI) {
            return UniversalAiRestClient.generateStructuredJson(
                config = activeConfig,
                systemInstruction = systemText,
                promptText = promptText,
                responseSchema = restSchema,
                maxOutputTokens = maxOutputTokens,
                onStreamProgress = onStreamProgress
            )
        }

        val resolvedGeminiKey = GeminiRestClient.resolveApiKey(activeConfig.apiKey)
        if (resolvedGeminiKey != null) {
            return UniversalAiRestClient.generateStructuredJson(
                config = activeConfig.copy(apiKey = resolvedGeminiKey),
                systemInstruction = systemText,
                promptText = promptText,
                responseSchema = restSchema,
                maxOutputTokens = maxOutputTokens,
                onStreamProgress = onStreamProgress
            )
        }

        return try {
            runWithFallback(
                primary = primaryFirebaseModel,
                fallback = fallbackFirebaseModel
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(promptText).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        onStreamProgress(buffer.length)
                    }
                }
                buffer.toString()
            }
        } catch (e: Exception) {
            val msg = e.message.orEmpty()
            if ("app check" in msg.lowercase()) {
                throw IllegalStateException(
                    "App Check token is invalid on this device because no AI API key is configured. Open 3-line Menu > AI & API Settings to set Gemini, OpenAI, Groq, OpenRouter, DeepSeek, Claude, or Custom API.",
                    e
                )
            }
            throw e
        }
    }

    suspend fun diagnoseIssue(
        fileInfo: LoadedFileInfo?,
        manualCode: String,
        terminalLog: String,
        language: ResponseLanguage,
        onStreamProgress: (Int) -> Unit
    ): DiagnosisResult {
        val promptText = buildPrompt(fileInfo, manualCode, terminalLog, language)

        val jsonString = executeAiJsonStream(
            promptText = promptText,
            systemText = diagnosisSystemText,
            restSchema = diagnosisRestSchema,
            maxOutputTokens = 4096,
            primaryFirebaseModel = primaryModel,
            fallbackFirebaseModel = fallbackModel,
            onStreamProgress = onStreamProgress
        )

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI model returned an empty diagnosis.")
        }

        return parseDiagnosisJson(jsonString)
    }

    private fun buildPrompt(
        fileInfo: LoadedFileInfo?,
        manualCode: String,
        terminalLog: String,
        language: ResponseLanguage
    ): String = buildString {
        appendLine("Language requirement: ${language.instruction}")
        appendLine()
        if (fileInfo != null) {
            appendLine("=== INPUT FILE ===")
            appendLine("File name: ${fileInfo.fileName}")
            appendLine("Extension: ${fileInfo.extension}")
            appendLine("Detected type: ${fileInfo.languageLabel}")
            appendLine("Size: ${fileInfo.sizeBytes} bytes, Lines: ${fileInfo.lineCount}")
            if (fileInfo.isBinary) {
                appendLine("Note: This is a binary / non-text file.")
            } else {
                appendLine("File content${if (fileInfo.isTruncated) " (truncated)" else ""}:")
                appendLine("```")
                appendLine(fileInfo.content)
                appendLine("```")
            }
            appendLine()
        }

        if (manualCode.isNotBlank()) {
            appendLine("=== ADDITIONAL CODE / FILE SNIPPET ===")
            appendLine("```")
            appendLine(manualCode.trim())
            appendLine("```")
            appendLine()
        }

        if (terminalLog.isNotBlank()) {
            appendLine("=== TERMUX TERMINAL COMMAND & ERROR OUTPUT ===")
            appendLine("```")
            appendLine(terminalLog.trim())
            appendLine("```")
            appendLine()
        }

        appendLine("Diagnose the exact problem, list required Termux/runtime packages, provide clear copyable step-by-step guidelines, and generate a single ready-to-run Termux command.")
    }

    private fun parseDiagnosisJson(jsonString: String): DiagnosisResult {
        val json = JSONObject(jsonString)

        val termuxPkgsArray = json.optJSONArray("requiredTermuxPackages")
        val termuxPkgs = buildList {
            if (termuxPkgsArray != null) {
                for (i in 0 until termuxPkgsArray.length()) {
                    val pkg = termuxPkgsArray.optString(i).trim()
                    if (pkg.isNotEmpty()) add(pkg)
                }
            }
        }

        val runtimePkgsArray = json.optJSONArray("requiredRuntimePackages")
        val runtimePkgs = buildList {
            if (runtimePkgsArray != null) {
                for (i in 0 until runtimePkgsArray.length()) {
                    val pkg = runtimePkgsArray.optString(i).trim()
                    if (pkg.isNotEmpty()) add(pkg)
                }
            }
        }

        val stepsArray = json.optJSONArray("steps")
        val steps = buildList {
            if (stepsArray != null) {
                for (i in 0 until stepsArray.length()) {
                    val stepObj = stepsArray.optJSONObject(i) ?: continue
                    val cmdRaw = if (stepObj.isNull("command")) null else stepObj.optString("command").trim()
                    add(
                        GuidelineStep(
                            stepNumber = stepObj.optInt("stepNumber", i + 1),
                            title = stepObj.optString("title", "Step ${i + 1}"),
                            explanation = stepObj.optString("explanation", ""),
                            command = cmdRaw?.takeIf { it.isNotBlank() }
                        )
                    )
                }
            }
        }

        return DiagnosisResult(
            problemTitle = json.optString("problemTitle", "Termux Execution Issue"),
            category = json.optString("category", "OTHER"),
            rootCauseSummary = json.optString("rootCauseSummary", ""),
            requiredTermuxPackages = termuxPkgs,
            requiredRuntimePackages = runtimePkgs,
            steps = steps,
            allInOneCommand = json.optString("allInOneCommand", ""),
            proTip = json.optString("proTip", "")
        )
    }

    suspend fun generateProjectRunGuide(
        fileInfo: LoadedFileInfo?,
        manualCode: String,
        targetEnvironment: String,
        language: ResponseLanguage,
        onStreamProgress: (Int) -> Unit
    ): ProjectRunGuideResult {
        val promptText = buildString {
            appendLine("Language requirement: ${language.instruction}")
            appendLine()
            appendLine("=== TARGET ENVIRONMENT WHERE USER WANTS TO RUN PROJECT ===")
            appendLine(targetEnvironment.ifBlank { "Termux (Android)" })
            appendLine()
            if (fileInfo != null) {
                appendLine("=== PROJECT FILE ===")
                appendLine("File name: ${fileInfo.fileName}")
                appendLine("Extension: ${fileInfo.extension}")
                appendLine("Detected type: ${fileInfo.languageLabel}")
                appendLine("Size: ${fileInfo.sizeBytes} bytes, Lines: ${fileInfo.lineCount}")
                if (!fileInfo.isBinary && fileInfo.content.isNotBlank()) {
                    appendLine("Content${if (fileInfo.isTruncated) " (truncated)" else ""}:")
                    appendLine("```")
                    appendLine(fileInfo.content)
                    appendLine("```")
                }
                appendLine()
            }
            if (manualCode.isNotBlank()) {
                appendLine("=== PROJECT CODE / NOTES ===")
                appendLine("```")
                appendLine(manualCode.trim())
                appendLine("```")
                appendLine()
            }
            appendLine("Provide clear setup & execution guidelines and every command required to run this project in the specified target environment.")
        }

        val jsonString = executeAiJsonStream(
            promptText = promptText,
            systemText = runnerSystemText,
            restSchema = runnerRestSchema,
            maxOutputTokens = 4096,
            primaryFirebaseModel = primaryRunnerModel,
            fallbackFirebaseModel = fallbackRunnerModel,
            onStreamProgress = onStreamProgress
        )

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI model returned an empty run guide.")
        }

        return parseRunnerJson(jsonString, targetEnvironment)
    }

    private fun parseRunnerJson(
        jsonString: String,
        fallbackTarget: String
    ): ProjectRunGuideResult {
        val json = JSONObject(jsonString)
        val stepsArray = json.optJSONArray("steps")
        val steps = buildList {
            if (stepsArray != null) {
                for (i in 0 until stepsArray.length()) {
                    val obj = stepsArray.optJSONObject(i) ?: continue
                    add(
                        ProjectRunStep(
                            stepNumber = obj.optInt("stepNumber", i + 1),
                            title = obj.optString("title", "Step ${i + 1}"),
                            instruction = obj.optString("instruction", ""),
                            command = obj.optString("command", "").trim()
                        )
                    )
                }
            }
        }
        return ProjectRunGuideResult(
            projectTitle = json.optString("projectTitle", "Project Run Guide"),
            targetEnvironment = json.optString("targetEnvironment", fallbackTarget.ifBlank { "Termux" }),
            overview = json.optString("overview", ""),
            steps = steps,
            allCommandsScript = json.optString("allCommandsScript", "")
        )
    }

    suspend fun scanFileForBugs(
        fileInfo: LoadedFileInfo?,
        manualCode: String,
        language: ResponseLanguage,
        onStreamProgress: (Int) -> Unit
    ): BugScanResult {
        val numberedSource = buildNumberedSource(fileInfo, manualCode)
        val promptText = buildString {
            appendLine("Language requirement: ${language.instruction}")
            appendLine()
            if (fileInfo != null) {
                appendLine("File: ${fileInfo.fileName} (${fileInfo.languageLabel}, ${fileInfo.lineCount} lines)")
            }
            appendLine("Analyze this code with line numbers, report every bug, exact line/location, what problem it can cause, and fix guidelines:")
            appendLine("```")
            appendLine(numberedSource)
            appendLine("```")
        }

        val jsonString = executeAiJsonStream(
            promptText = promptText,
            systemText = bugScanSystemText,
            restSchema = bugScanRestSchema,
            maxOutputTokens = 4096,
            primaryFirebaseModel = primaryBugScanModel,
            fallbackFirebaseModel = fallbackBugScanModel,
            onStreamProgress = onStreamProgress
        )

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI model returned an empty bug scan.")
        }

        val json = JSONObject(jsonString)
        val bugsArray = json.optJSONArray("bugs")
        val bugs = buildList {
            if (bugsArray != null) {
                for (i in 0 until bugsArray.length()) {
                    val obj = bugsArray.optJSONObject(i) ?: continue
                    add(
                        BugLocationItem(
                            severity = obj.optString("severity", "MEDIUM"),
                            lineOrSection = obj.optString("lineOrSection", "Unknown location"),
                            bugTitle = obj.optString("bugTitle", "Issue ${i + 1}"),
                            potentialProblem = obj.optString("potentialProblem", ""),
                            fixGuideline = obj.optString("fixGuideline", "")
                        )
                    )
                }
            }
        }
        return BugScanResult(
            fileSummary = json.optString("fileSummary", ""),
            bugCount = json.optInt("bugCount", bugs.size),
            bugs = bugs
        )
    }

    suspend fun fixBugsInFile(
        fileInfo: LoadedFileInfo?,
        manualCode: String,
        scanResult: BugScanResult?,
        language: ResponseLanguage,
        onStreamProgress: (Int) -> Unit
    ): FixedFileResult {
        val rawCode = when {
            fileInfo != null && fileInfo.content.isNotBlank() && manualCode.isNotBlank() ->
                "${fileInfo.content}\n\n${manualCode.trim()}"
            fileInfo != null && fileInfo.content.isNotBlank() -> fileInfo.content
            else -> manualCode.trim()
        }
        val promptText = buildString {
            appendLine("Language requirement for summary/changes: ${language.instruction}")
            appendLine("Keep `fixedFileContent` purely valid executable source code without markdown code fences.")
            appendLine()
            if (fileInfo != null) {
                appendLine("Original file name: ${fileInfo.fileName} (${fileInfo.languageLabel})")
            }
            if (scanResult != null && scanResult.bugs.isNotEmpty()) {
                appendLine("Previously detected bugs to fix:")
                scanResult.bugs.forEach { bug ->
                    appendLine("- [${bug.lineOrSection}] ${bug.bugTitle}: ${bug.fixGuideline}")
                }
                appendLine()
            }
            appendLine("Original file content:")
            appendLine("```")
            appendLine(rawCode)
            appendLine("```")
        }

        val jsonString = executeAiJsonStream(
            promptText = promptText,
            systemText = bugFixSystemText,
            restSchema = bugFixRestSchema,
            maxOutputTokens = 8192,
            primaryFirebaseModel = primaryBugFixModel,
            fallbackFirebaseModel = fallbackBugFixModel,
            onStreamProgress = onStreamProgress
        )

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI model returned an empty repaired file.")
        }

        val json = JSONObject(jsonString)
        val changesArray = json.optJSONArray("changesApplied")
        val changes = buildList {
            if (changesArray != null) {
                for (i in 0 until changesArray.length()) {
                    val item = changesArray.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }
        return FixedFileResult(
            fixedFileName = com.example.util.buildFixedFileName(fileInfo?.fileName),
            fixSummary = json.optString("fixSummary", "All detected bugs have been resolved."),
            changesApplied = changes,
            fixedFileContent = json.optString("fixedFileContent", "")
        )
    }

    private fun buildNumberedSource(
        fileInfo: LoadedFileInfo?,
        manualCode: String
    ): String {
        val source = when {
            fileInfo != null && !fileInfo.isBinary && fileInfo.content.isNotBlank() -> fileInfo.content
            else -> manualCode.trim()
        }
        return source.lines().mapIndexed { index, line ->
            "${index + 1}: $line"
        }.joinToString("\n")
    }

    suspend fun generateBugFixPromptFile(
        fileInfo: LoadedFileInfo?,
        manualCode: String,
        scanResult: BugScanResult?,
        language: ResponseLanguage,
        onStreamProgress: (Int) -> Unit
    ): BugFixPromptResult {
        val numberedSource = buildNumberedSource(fileInfo, manualCode)
        val promptInput = buildString {
            appendLine("Language requirement for prompt instructions: ${language.instruction}")
            appendLine()
            if (fileInfo != null) {
                appendLine("File: ${fileInfo.fileName} (${fileInfo.languageLabel}, ${fileInfo.lineCount} lines)")
            }
            if (scanResult != null && scanResult.bugs.isNotEmpty()) {
                appendLine("Known bugs found in this file:")
                scanResult.bugs.forEach { bug ->
                    appendLine("- [${bug.severity}] ${bug.lineOrSection} (${bug.bugTitle}): ${bug.potentialProblem} | Fix: ${bug.fixGuideline}")
                }
                appendLine()
            }
            appendLine("Source code with line numbers:")
            appendLine("```")
            appendLine(numberedSource)
            appendLine("```")
            appendLine()
            appendLine("Create a complete, ready-to-use bug-fix prompt file (`promptContent`) for this file.")
        }

        val jsonString = executeAiJsonStream(
            promptText = promptInput,
            systemText = bugPromptSystemText,
            restSchema = bugPromptRestSchema,
            maxOutputTokens = 8192,
            primaryFirebaseModel = primaryBugPromptModel,
            fallbackFirebaseModel = fallbackBugPromptModel,
            onStreamProgress = onStreamProgress
        )

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI model returned an empty prompt file.")
        }

        val json = JSONObject(jsonString)
        return BugFixPromptResult(
            promptFileName = com.example.util.buildPromptFileName(fileInfo?.fileName),
            promptTitle = json.optString("promptTitle", "Bug-Fix Prompt File"),
            promptContent = json.optString("promptContent", "")
        )
    }

    suspend fun exploreFileFeatures(
        fileInfo: LoadedFileInfo?,
        manualCode: String,
        language: ResponseLanguage,
        onStreamProgress: (Int) -> Unit
    ): FileFeatureAnalysisResult {
        val numberedSource = buildNumberedSource(fileInfo, manualCode)
        val promptInput = buildString {
            appendLine("Language requirement: ${language.instruction}")
            appendLine()
            if (fileInfo != null) {
                appendLine("File: ${fileInfo.fileName} (${fileInfo.languageLabel}, ${fileInfo.lineCount} lines)")
            }
            appendLine("List every feature in this file, name each feature clearly, and explain step by step how each feature works:")
            appendLine("```")
            appendLine(numberedSource)
            appendLine("```")
        }

        val jsonString = executeAiJsonStream(
            promptText = promptInput,
            systemText = featureExplorerSystemText,
            restSchema = featureExplorerRestSchema,
            maxOutputTokens = 8192,
            primaryFirebaseModel = primaryFeatureExplorerModel,
            fallbackFirebaseModel = fallbackFeatureExplorerModel,
            onStreamProgress = onStreamProgress
        )

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI model returned an empty feature analysis.")
        }

        val json = JSONObject(jsonString)
        val featuresArray = json.optJSONArray("features")
        val features = buildList {
            if (featuresArray != null) {
                for (i in 0 until featuresArray.length()) {
                    val obj = featuresArray.optJSONObject(i) ?: continue
                    val stepsArr = obj.optJSONArray("howItWorksSteps")
                    val steps = buildList {
                        if (stepsArr != null) {
                            for (j in 0 until stepsArr.length()) {
                                val stepText = stepsArr.optString(j).trim()
                                if (stepText.isNotEmpty()) add(stepText)
                            }
                        }
                    }
                    add(
                        FileFeatureItem(
                            featureNumber = obj.optInt("featureNumber", i + 1),
                            featureName = obj.optString("featureName", "Feature ${i + 1}"),
                            purpose = obj.optString("purpose", ""),
                            locationHint = obj.optString("locationHint", ""),
                            howItWorksSteps = steps
                        )
                    )
                }
            }
        }

        return FileFeatureAnalysisResult(
            fileOverview = json.optString("fileOverview", ""),
            featureCount = json.optInt("featureCount", features.size),
            features = features
        )
    }

    private val projectAnalyzerSchema = Schema.obj(
        properties = mapOf(
            "projectName" to Schema.string(description = "Detected project name or application type"),
            "entryPointFile" to Schema.string(description = "Primary entry point file path (e.g. main.py, index.js, index.php)"),
            "architectureSummary" to Schema.string(description = "Clear summary of how the project files work together"),
            "detectedTechStack" to Schema.array(
                items = Schema.string(),
                description = "Frameworks, languages, databases, and key dependencies found across files"
            ),
            "fileRoles" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "fileName" to Schema.string(description = "Relative file path or file name"),
                        "roleSummary" to Schema.string(description = "What this file handles in the project")
                    )
                ),
                description = "Role of each analyzed file"
            ),
            "crossFileIssues" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "severity" to Schema.enumeration(listOf("CRITICAL", "HIGH", "MEDIUM", "LOW"), "Severity level"),
                        "filesInvolved" to Schema.string(description = "File path(s) affected"),
                        "title" to Schema.string(description = "Short issue title"),
                        "description" to Schema.string(description = "Bug, broken import, config mismatch, or security risk across files"),
                        "fixSuggestion" to Schema.string(description = "How to fix this issue")
                    )
                ),
                description = "Cross-file bugs, missing dependency declarations, or misconfigurations"
            ),
            "setupAndRunCommands" to Schema.array(
                items = Schema.string(),
                description = "Ordered copy-ready terminal commands to install packages and run the project on the target platform"
            )
        )
    )

    private val projectAnalyzerSystemText = """
        You are an expert full-stack software architect and Termux/Linux systems engineer.
        Given a multi-file project or extracted ZIP repository, analyze the project as a whole:
        1) Identify the project type, entry point file, and tech stack.
        2) Explain how the files connect together (`architectureSummary` and `fileRoles`).
        3) Detect cross-file bugs, mismatched imports/filenames, missing dependencies (e.g. missing requirements.txt / package.json entries), hardcoded paths, or security issues (`crossFileIssues`).
        4) Provide exact ordered setup & run commands tailored to the user's target environment.
    """.trimIndent()

    private val projectAnalyzerSystemPrompt = content { text(projectAnalyzerSystemText) }

    private val projectAnalyzerRestSchema by lazy {
        GeminiRestClient.schemaObj(
            properties = mapOf(
                "projectName" to GeminiRestClient.schemaStr("Detected project name or application type"),
                "entryPointFile" to GeminiRestClient.schemaStr("Primary entry point file path"),
                "architectureSummary" to GeminiRestClient.schemaStr("Clear summary of how the project files work together"),
                "detectedTechStack" to GeminiRestClient.schemaArr(GeminiRestClient.schemaStr(), "Frameworks, languages, and key dependencies"),
                "fileRoles" to GeminiRestClient.schemaArr(
                    GeminiRestClient.schemaObj(
                        properties = mapOf(
                            "fileName" to GeminiRestClient.schemaStr("File path"),
                            "roleSummary" to GeminiRestClient.schemaStr("Role of this file")
                        )
                    ),
                    "Role of each analyzed file"
                ),
                "crossFileIssues" to GeminiRestClient.schemaArr(
                    GeminiRestClient.schemaObj(
                        properties = mapOf(
                            "severity" to GeminiRestClient.schemaEnum(listOf("CRITICAL", "HIGH", "MEDIUM", "LOW"), "Severity"),
                            "filesInvolved" to GeminiRestClient.schemaStr("Affected file path(s)"),
                            "title" to GeminiRestClient.schemaStr("Issue title"),
                            "description" to GeminiRestClient.schemaStr("Bug or mismatch description"),
                            "fixSuggestion" to GeminiRestClient.schemaStr("Fix instruction")
                        )
                    ),
                    "Cross-file bugs and risks"
                ),
                "setupAndRunCommands" to GeminiRestClient.schemaArr(GeminiRestClient.schemaStr(), "Ordered setup and run commands")
            )
        )
    }

    private fun buildProjectAnalyzerConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = projectAnalyzerSchema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryProjectAnalyzerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildProjectAnalyzerConfig(ThinkingLevel.LOW),
            systemInstruction = projectAnalyzerSystemPrompt
        )
    }

    private val fallbackProjectAnalyzerModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildProjectAnalyzerConfig(ThinkingLevel.MINIMAL),
            systemInstruction = projectAnalyzerSystemPrompt
        )
    }

    suspend fun analyzeMultiFileProject(
        bundle: LoadedProjectBundle,
        targetEnvironment: String,
        language: ResponseLanguage,
        onStreamProgress: (Int) -> Unit
    ): ProjectAnalysisResult {
        val promptInput = buildString {
            appendLine("Language requirement: ${language.instruction}")
            appendLine("Target runtime environment: ${targetEnvironment.ifBlank { "Termux (Android)" }}")
            appendLine("Project source: ${bundle.sourceLabel} (${bundle.files.size} readable files analyzed, ${bundle.skippedEntriesCount} binary/ignored entries skipped)")
            appendLine()
            appendLine("=== PROJECT FILE TREE ===")
            bundle.files.forEach { file ->
                appendLine("- ${file.path} (${file.languageLabel}, ${file.lineCount} lines)")
            }
            appendLine()
            appendLine("=== PROJECT FILE CONTENTS ===")
            bundle.files.forEach { file ->
                appendLine("--- FILE: ${file.path}${if (file.isTruncated) " (truncated)" else ""} ---")
                appendLine("```")
                appendLine(file.content)
                appendLine("```")
                appendLine()
            }
            appendLine("Analyze the complete project architecture, file roles, cross-file issues, and exact setup/run commands.")
        }

        val jsonString = executeAiJsonStream(
            promptText = promptInput,
            systemText = projectAnalyzerSystemText,
            restSchema = projectAnalyzerRestSchema,
            maxOutputTokens = 8192,
            primaryFirebaseModel = primaryProjectAnalyzerModel,
            fallbackFirebaseModel = fallbackProjectAnalyzerModel,
            onStreamProgress = onStreamProgress
        )

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI model returned an empty project analysis.")
        }

        val json = JSONObject(jsonString)

        val stackArr = json.optJSONArray("detectedTechStack")
        val stack = buildList {
            if (stackArr != null) {
                for (i in 0 until stackArr.length()) {
                    val item = stackArr.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }

        val rolesArr = json.optJSONArray("fileRoles")
        val roles = buildList {
            if (rolesArr != null) {
                for (i in 0 until rolesArr.length()) {
                    val obj = rolesArr.optJSONObject(i) ?: continue
                    add(
                        ProjectFileRole(
                            fileName = obj.optString("fileName", "File ${i + 1}"),
                            roleSummary = obj.optString("roleSummary", "")
                        )
                    )
                }
            }
        }

        val issuesArr = json.optJSONArray("crossFileIssues")
        val issues = buildList {
            if (issuesArr != null) {
                for (i in 0 until issuesArr.length()) {
                    val obj = issuesArr.optJSONObject(i) ?: continue
                    add(
                        ProjectIssueItem(
                            severity = obj.optString("severity", "MEDIUM"),
                            filesInvolved = obj.optString("filesInvolved", ""),
                            title = obj.optString("title", "Project Issue ${i + 1}"),
                            description = obj.optString("description", ""),
                            fixSuggestion = obj.optString("fixSuggestion", "")
                        )
                    )
                }
            }
        }

        val cmdsArr = json.optJSONArray("setupAndRunCommands")
        val cmds = buildList {
            if (cmdsArr != null) {
                for (i in 0 until cmdsArr.length()) {
                    val cmd = cmdsArr.optString(i).trim()
                    if (cmd.isNotEmpty()) add(cmd)
                }
            }
        }

        return ProjectAnalysisResult(
            projectName = json.optString("projectName", bundle.sourceLabel),
            entryPointFile = json.optString("entryPointFile", ""),
            architectureSummary = json.optString("architectureSummary", ""),
            detectedTechStack = stack,
            fileRoles = roles,
            crossFileIssues = issues,
            setupAndRunCommands = cmds
        )
    }
}
