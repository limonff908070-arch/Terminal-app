package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "diagnosis_history")
data class DiagnosisHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String?,
    val terminalPreview: String,
    val problemTitle: String,
    val category: String,
    val rootCauseSummary: String,
    val requiredTermuxPackagesJson: String,
    val requiredRuntimePackagesJson: String,
    val stepsJson: String,
    val allInOneCommand: String,
    val proTip: String,
    val languageName: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "saved_workspace_records")
data class WorkspaceSqlRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val toolType: String,
    val title: String,
    val fileName: String?,
    val summary: String,
    val contentText: String,
    val languageName: String,
    val createdAt: Long = System.currentTimeMillis()
)
