package com.example.ui.viewmodel

import android.content.Context
import com.example.data.ai.FmaAiService
import com.example.data.backup.BackupManager
import com.example.data.local.FmaDatabase
import com.example.data.local.SettingsDataStore
import com.example.data.repository.FinanceRepository

class FmaAppContainer(context: Context) {
    private val appContext = context.applicationContext
    val database: FmaDatabase by lazy { FmaDatabase.getInstance(appContext) }
    val settingsStore: SettingsDataStore by lazy { SettingsDataStore(appContext) }
    val repository: FinanceRepository by lazy { FinanceRepository(appContext, database) }
    val aiService: FmaAiService by lazy { FmaAiService() }
    val backupManager: BackupManager by lazy { BackupManager(database) }

    companion object {
        @Volatile
        private var INSTANCE: FmaAppContainer? = null

        fun get(context: Context): FmaAppContainer {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: FmaAppContainer(context).also { INSTANCE = it }
            }
        }
    }
}
