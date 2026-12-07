package com.karyaflow.ai.data.repository

import com.karyaflow.ai.data.local.JsonMapper
import com.karyaflow.ai.data.local.PreferencesStore
import com.karyaflow.ai.data.local.dao.AnalyticsInsightDao
import com.karyaflow.ai.data.local.dao.ContentProjectDao
import com.karyaflow.ai.data.local.entity.AnalyticsInsightEntity
import com.karyaflow.ai.data.local.entity.ContentProjectEntity
import com.karyaflow.ai.data.remote.GeminiService
import com.karyaflow.ai.domain.model.CaptionOption
import com.karyaflow.ai.domain.model.DownloadedClip
import com.karyaflow.ai.domain.model.ScenePrompt
import com.karyaflow.ai.domain.model.VideoIdea
import com.karyaflow.ai.domain.model.VideoScript
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class KaryaFlowRepository(
    private val projectDao: ContentProjectDao,
    private val analyticsDao: AnalyticsInsightDao,
    private val geminiService: GeminiService,
    val preferencesStore: PreferencesStore
) {
    fun observeLatestProject(): Flow<ContentProjectEntity?> = projectDao.observeLatestProject()

    fun observeAllProjects(): Flow<List<ContentProjectEntity>> = projectDao.observeAllProjects()

    fun observeRecentInsights(): Flow<List<AnalyticsInsightEntity>> = analyticsDao.observeRecentInsights()

    val hasGeminiApiKey: Boolean
        get() = geminiService.hasApiKey

    suspend fun startDailyCycle(niche: String): Result<ContentProjectEntity> {
        val recentInsights = analyticsDao.getTopRecentInsights()
        val ideasResult = geminiService.generateDailyIdeas(
            niche = niche,
            contentGoal = preferencesStore.contentGoal,
            salesBrief = preferencesStore.getSalesBrief(),
            recentInsights = recentInsights,
            useDemoMode = preferencesStore.isDemoMode
        )
        return ideasResult.map { ideas ->
            val dateLabel = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).format(Date())
            val entity = ContentProjectEntity(
                cycleDateLabel = dateLabel,
                niche = niche,
                currentStep = 2,
                ideasJson = JsonMapper.ideasToJson(ideas)
            )
            val id = projectDao.insertProject(entity)
            entity.copy(id = id)
        }
    }

    suspend fun selectIdeaAndDraftScript(
        project: ContentProjectEntity,
        idea: VideoIdea,
        revisionNote: String? = null
    ): Result<ContentProjectEntity> {
        val hasModel = !preferencesStore.modelPhotoUri.isNullOrBlank()
        val productCount = preferencesStore.productPhotoUris.size
        val scriptResult = geminiService.generateAndPolishScript(
            niche = project.niche,
            contentGoal = preferencesStore.contentGoal,
            salesBrief = preferencesStore.getSalesBrief(),
            idea = idea,
            revisionNote = revisionNote,
            useDemoMode = preferencesStore.isDemoMode,
            hasModelPhoto = hasModel,
            productPhotoCount = productCount
        )
        return scriptResult.map { script ->
            val updated = project.copy(
                selectedIdeaId = idea.id,
                scriptJson = JsonMapper.scriptToJson(script),
                currentStep = 4,
                isScriptApproved = false,
                updatedAt = System.currentTimeMillis()
            )
            projectDao.updateProject(updated)
            updated
        }
    }

    suspend fun updateScriptInProject(
        project: ContentProjectEntity,
        updatedScript: VideoScript
    ): ContentProjectEntity {
        val updated = project.copy(
            scriptJson = JsonMapper.scriptToJson(updatedScript),
            updatedAt = System.currentTimeMillis()
        )
        projectDao.updateProject(updated)
        return updated
    }

    suspend fun approveScriptAndGenerateProduction(
        project: ContentProjectEntity,
        idea: VideoIdea,
        script: VideoScript
    ): Result<ContentProjectEntity> {
        val prodResult = geminiService.generateProductionPack(
            niche = project.niche,
            contentGoal = preferencesStore.contentGoal,
            salesBrief = preferencesStore.getSalesBrief(),
            idea = idea,
            script = script,
            useDemoMode = preferencesStore.isDemoMode,
            hasModelPhoto = !preferencesStore.modelPhotoUri.isNullOrBlank(),
            productPhotoCount = preferencesStore.productPhotoUris.size
        )
        return prodResult.map { (scenes, srt) ->
            val fullVo = if (scenes.isNotEmpty()) {
                scenes.joinToString("\n\n") { it.voiceOverLine }
            } else {
                "${script.hook}\n\n${script.body}\n\n${script.cta}"
            }
            val updated = project.copy(
                isScriptApproved = true,
                currentStep = 5,
                scenesJson = JsonMapper.scenesToJson(scenes),
                voiceOverText = fullVo,
                srtContent = srt,
                updatedAt = System.currentTimeMillis()
            )
            projectDao.updateProject(updated)
            updated
        }
    }

    suspend fun addDownloadedClip(
        projectId: Long,
        clip: DownloadedClip
    ): ContentProjectEntity? {
        val project = projectDao.getProjectById(projectId) ?: return null
        val existing = JsonMapper.jsonToClips(project.downloadedClipsJson).toMutableList()
        existing.removeAll { it.sceneIndex == clip.sceneIndex && it.fileName == clip.fileName }
        existing.add(clip)
        val sorted = existing.sortedBy { it.sceneIndex }
        val updated = project.copy(
            downloadedClipsJson = JsonMapper.clipsToJson(sorted),
            updatedAt = System.currentTimeMillis()
        )
        projectDao.updateProject(updated)
        return updated
    }

    suspend fun resetProjectClips(projectId: Long): ContentProjectEntity? {
        val project = projectDao.getProjectById(projectId) ?: return null
        val updated = project.copy(
            downloadedClipsJson = "[]",
            updatedAt = System.currentTimeMillis()
        )
        projectDao.updateProject(updated)
        return updated
    }

    suspend fun saveFinalMergedVideo(
        projectId: Long,
        finalClip: DownloadedClip
    ): ContentProjectEntity? {
        val project = projectDao.getProjectById(projectId) ?: return null
        val updated = project.copy(
            finalVideoUri = finalClip.localUri,
            finalVideoFileName = finalClip.fileName,
            currentStep = 6,
            updatedAt = System.currentTimeMillis()
        )
        projectDao.updateProject(updated)
        return updated
    }

    suspend fun goToStep(project: ContentProjectEntity, step: Int) {
        val updated = project.copy(
            currentStep = step.coerceIn(1, 8),
            updatedAt = System.currentTimeMillis()
        )
        projectDao.updateProject(updated)
    }

    suspend fun approveVideoAndGenerateCaptions(
        project: ContentProjectEntity,
        idea: VideoIdea,
        script: VideoScript
    ): Result<ContentProjectEntity> {
        val captionsResult = geminiService.generateCaptions(
            niche = project.niche,
            contentGoal = preferencesStore.contentGoal,
            salesBrief = preferencesStore.getSalesBrief(),
            idea = idea,
            script = script,
            useDemoMode = preferencesStore.isDemoMode
        )
        return captionsResult.map { captions ->
            val updated = project.copy(
                isVideoApproved = true,
                currentStep = 7,
                captionsJson = JsonMapper.captionsToJson(captions),
                updatedAt = System.currentTimeMillis()
            )
            projectDao.updateProject(updated)
            updated
        }
    }

    suspend fun markPublishedAndAdvanceToAnalytics(project: ContentProjectEntity) {
        val updated = project.copy(
            isPublished = true,
            currentStep = 8,
            updatedAt = System.currentTimeMillis()
        )
        projectDao.updateProject(updated)
    }

    suspend fun saveAnalyticsInsight(
        project: ContentProjectEntity,
        ideaTitle: String,
        views: Long,
        likes: Long,
        notes: String
    ) {
        analyticsDao.insertInsight(
            AnalyticsInsightEntity(
                projectId = project.id,
                niche = project.niche,
                ideaTitle = ideaTitle,
                views = views,
                likes = likes,
                notes = notes
            )
        )
    }
}
