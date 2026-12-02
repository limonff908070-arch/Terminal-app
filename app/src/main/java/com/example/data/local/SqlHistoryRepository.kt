package com.example.data.local

import com.example.model.DiagnosisRecord
import com.example.model.DiagnosisResult
import com.example.model.GuidelineStep
import com.example.model.ResponseLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

class SqlHistoryRepository(
    private val dao: TerminalIdeDao
) {
    val diagnosisHistory: Flow<List<DiagnosisRecord>> =
        dao.observeDiagnosisHistory().map { entities ->
            entities.map { it.toDomainRecord() }
        }

    val workspaceRecords: Flow<List<WorkspaceSqlRecordEntity>> =
        dao.observeWorkspaceRecords()

    suspend fun saveDiagnosis(
        fileName: String?,
        terminalPreview: String,
        result: DiagnosisResult,
        language: ResponseLanguage
    ) {
        val entity = DiagnosisHistoryEntity(
            fileName = fileName,
            terminalPreview = terminalPreview,
            problemTitle = result.problemTitle,
            category = result.category,
            rootCauseSummary = result.rootCauseSummary,
            requiredTermuxPackagesJson = JSONArray(result.requiredTermuxPackages).toString(),
            requiredRuntimePackagesJson = JSONArray(result.requiredRuntimePackages).toString(),
            stepsJson = encodeSteps(result.steps),
            allInOneCommand = result.allInOneCommand,
            proTip = result.proTip,
            languageName = language.name
        )
        dao.insertDiagnosis(entity)
    }

    suspend fun deleteDiagnosis(id: Long) {
        dao.deleteDiagnosisById(id)
    }

    suspend fun clearAllDiagnosisHistory() {
        dao.clearDiagnosisHistory()
    }

    suspend fun saveWorkspaceRecord(
        toolType: String,
        title: String,
        fileName: String?,
        summary: String,
        contentText: String,
        language: ResponseLanguage
    ) {
        val entity = WorkspaceSqlRecordEntity(
            toolType = toolType,
            title = title,
            fileName = fileName,
            summary = summary,
            contentText = contentText,
            languageName = language.name
        )
        dao.insertWorkspaceRecord(entity)
    }

    suspend fun deleteWorkspaceRecord(id: Long) {
        dao.deleteWorkspaceRecordById(id)
    }

    suspend fun clearAllWorkspaceRecords() {
        dao.clearWorkspaceRecords()
    }

    suspend fun clearAllDatabaseRecords() {
        dao.clearDiagnosisHistory()
        dao.clearWorkspaceRecords()
    }

    private fun encodeSteps(steps: List<GuidelineStep>): String {
        val array = JSONArray()
        steps.forEach { step ->
            val obj = JSONObject().apply {
                put("stepNumber", step.stepNumber)
                put("title", step.title)
                put("explanation", step.explanation)
                put("command", step.command ?: "")
            }
            array.put(obj)
        }
        return array.toString()
    }

    private fun DiagnosisHistoryEntity.toDomainRecord(): DiagnosisRecord {
        val termuxPkgs = decodeStringList(requiredTermuxPackagesJson)
        val runtimePkgs = decodeStringList(requiredRuntimePackagesJson)
        val parsedSteps = decodeSteps(stepsJson)
        return DiagnosisRecord(
            id = id,
            fileName = fileName,
            terminalPreview = terminalPreview,
            result = DiagnosisResult(
                problemTitle = problemTitle,
                category = category,
                rootCauseSummary = rootCauseSummary,
                requiredTermuxPackages = termuxPkgs,
                requiredRuntimePackages = runtimePkgs,
                steps = parsedSteps,
                allInOneCommand = allInOneCommand,
                proTip = proTip
            ),
            createdAt = createdAt
        )
    }

    private fun decodeStringList(rawJson: String): List<String> = runCatching {
        val arr = JSONArray(rawJson)
        buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim()
                if (item.isNotEmpty()) add(item)
            }
        }
    }.getOrDefault(emptyList())

    private fun decodeSteps(rawJson: String): List<GuidelineStep> = runCatching {
        val arr = JSONArray(rawJson)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val cmd = obj.optString("command").trim().takeIf { it.isNotEmpty() }
                add(
                    GuidelineStep(
                        stepNumber = obj.optInt("stepNumber", i + 1),
                        title = obj.optString("title", "Step ${i + 1}"),
                        explanation = obj.optString("explanation", ""),
                        command = cmd
                    )
                )
            }
        }
    }.getOrDefault(emptyList())
}
