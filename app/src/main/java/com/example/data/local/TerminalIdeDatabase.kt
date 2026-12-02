package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        DiagnosisHistoryEntity::class,
        WorkspaceSqlRecordEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TerminalIdeDatabase : RoomDatabase() {
    abstract fun terminalIdeDao(): TerminalIdeDao

    companion object {
        private const val DATABASE_NAME = "terminal_ide_sql.db"

        @Volatile
        private var instance: TerminalIdeDatabase? = null

        fun getInstance(context: Context): TerminalIdeDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TerminalIdeDatabase::class.java,
                    DATABASE_NAME
                ).build().also { instance = it }
            }
        }
    }
}
