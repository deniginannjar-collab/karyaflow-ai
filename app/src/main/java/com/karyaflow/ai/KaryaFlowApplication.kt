package com.karyaflow.ai

import android.app.Application
import com.karyaflow.ai.data.local.ApiKeyManager
import com.karyaflow.ai.data.local.KaryaFlowDatabase
import com.karyaflow.ai.data.local.PreferencesStore
import com.karyaflow.ai.data.remote.GeminiService
import com.karyaflow.ai.data.repository.KaryaFlowRepository
import com.karyaflow.ai.schedule.DailyScheduleManager
import com.karyaflow.ai.schedule.DriveAutoCleanupHelper
import com.karyaflow.ai.util.VideoProductionManager

class KaryaFlowApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.dailyScheduleManager.syncSchedules(container.preferencesStore.scheduleAutoUploadEnabled)
        DriveAutoCleanupHelper.schedulePeriodicCleanup(this)
    }
}

class AppContainer(application: Application) {
    private val database = KaryaFlowDatabase.getInstance(application)
    val preferencesStore = PreferencesStore(application)
    val apiKeyManager = ApiKeyManager(application)
    private val geminiService = GeminiService(apiKeyManager)
    val videoProductionManager = VideoProductionManager(application)
    val dailyScheduleManager = DailyScheduleManager(application)

    val repository = KaryaFlowRepository(
        projectDao = database.contentProjectDao(),
        analyticsDao = database.analyticsInsightDao(),
        geminiService = geminiService,
        preferencesStore = preferencesStore,
        apiKeyManager = apiKeyManager
    )
}
