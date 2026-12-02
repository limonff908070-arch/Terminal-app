package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TerminalIdeDao {
    @Query("SELECT * FROM diagnosis_history ORDER BY createdAt DESC LIMIT 50")
    fun observeDiagnosisHistory(): Flow<List<DiagnosisHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDiagnosis(entity: DiagnosisHistoryEntity): Long

    @Query("DELETE FROM diagnosis_history WHERE id = :id")
    suspend fun deleteDiagnosisById(id: Long)

    @Query("DELETE FROM diagnosis_history")
    suspend fun clearDiagnosisHistory()

    @Query("SELECT * FROM saved_workspace_records ORDER BY createdAt DESC LIMIT 100")
    fun observeWorkspaceRecords(): Flow<List<WorkspaceSqlRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWorkspaceRecord(entity: WorkspaceSqlRecordEntity): Long

    @Query("DELETE FROM saved_workspace_records WHERE id = :id")
    suspend fun deleteWorkspaceRecordById(id: Long)

    @Query("DELETE FROM saved_workspace_records")
    suspend fun clearWorkspaceRecords()
}
