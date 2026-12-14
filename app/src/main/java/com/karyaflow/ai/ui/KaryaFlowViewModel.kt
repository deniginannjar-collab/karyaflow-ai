package com.karyaflow.ai.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.karyaflow.ai.data.local.JsonMapper
import com.karyaflow.ai.data.local.entity.AnalyticsInsightEntity
import com.karyaflow.ai.data.local.entity.ContentProjectEntity
import com.karyaflow.ai.data.remote.GeminiService
import com.karyaflow.ai.data.repository.KaryaFlowRepository
import com.karyaflow.ai.domain.model.AspectRatioOption
import com.karyaflow.ai.domain.model.AudienceTarget
import com.karyaflow.ai.domain.model.CaptionOption
import com.karyaflow.ai.domain.model.ContentGoal
import com.karyaflow.ai.domain.model.DownloadedClip
import com.karyaflow.ai.domain.model.DramaBgmMood
import com.karyaflow.ai.domain.model.DramaSeriesProfile
import com.karyaflow.ai.domain.model.EpisodeProductionStatus
import com.karyaflow.ai.domain.model.GeminiVoiceOption
import com.karyaflow.ai.domain.model.MasterStoryBlueprint
import com.karyaflow.ai.domain.model.MasterVisualAsset
import com.karyaflow.ai.domain.model.NichePreset
import com.karyaflow.ai.domain.model.SavedDramaProjectSummary
import com.karyaflow.ai.domain.model.ScenePrompt
import com.karyaflow.ai.domain.model.ScheduleSlot
import com.karyaflow.ai.domain.model.ScheduleSlotStatus
import com.karyaflow.ai.domain.model.SocialPlatform
import com.karyaflow.ai.domain.model.StoryGenre
import com.karyaflow.ai.domain.model.TrendingTopic
import com.karyaflow.ai.domain.model.VideoIdea
import com.karyaflow.ai.domain.model.VideoScript
import com.karyaflow.ai.domain.model.WorkflowStep
import com.karyaflow.ai.domain.model.buildEpisodeSceneClipFileName
import com.karyaflow.ai.domain.model.formatGlobalSceneNumber2
import com.karyaflow.ai.domain.model.resolveEpisodeSlotIndex
import com.karyaflow.ai.domain.model.resolveGlobalSceneNumber
import com.karyaflow.ai.schedule.DailyScheduleManager
import com.karyaflow.ai.util.VideoProductionManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

data class KaryaFlowUiState(
    val selectedAspectRatio: String = AspectRatioOption.VERTICAL_9_16.code,
    val selectedGenre: StoryGenre = StoryGenre.DRAMA_ID,
    val dramaSeriesProfile: DramaSeriesProfile = DramaSeriesProfile(),
    val masterStoryBlueprint: MasterStoryBlueprint? = null,
    val dramaStoryIdeaInput: String = "",
    val contentGoal: ContentGoal = ContentGoal.EDUCATION_VIRAL,
    val selectedMode: String = ContentGoal.EDUCATION_VIRAL.label,
    val audienceTarget: AudienceTarget = AudienceTarget.INDONESIA,
    val selectedSceneCount: Int = 6,
    val sceneDurationSeconds: Int = 5,
    val isGlobalVoEnabled: Boolean = true,
    val selectedVoiceOption: GeminiVoiceOption = GeminiVoiceOption.AOEDE,
    val trendingTopics: List<TrendingTopic> = emptyList(),
    val isLoadingTrends: Boolean = false,
    val trendsFilterByNiche: Boolean = false,
    val trendsError: String? = null,
    val salesProductName: String = "",
    val salesMainBenefitPromo: String = "",
    val salesTargetProblem: String = "",
    val selectedNichePreset: String = NichePreset.TECH.label,
    val customNicheText: String = "",
    val isDemoMode: Boolean = false,
    val autoSelectBestIdea: Boolean = true,
    val hasApiKey: Boolean = false,
    val showApiKeyDialog: Boolean = false,
    val savedCustomApiKey: String = "",
    val activeStep: WorkflowStep = WorkflowStep.IDE,
    val currentProject: ContentProjectEntity? = null,
    val ideas: List<VideoIdea> = emptyList(),
    val selectedIdea: VideoIdea? = null,
    val script: VideoScript? = null,
    val scenes: List<ScenePrompt> = emptyList(),
    val voiceOverText: String = "",
    val srtContent: String = "",
    val downloadedClips: List<DownloadedClip> = emptyList(),
    val scannedLocalClips: List<DownloadedClip> = emptyList(),
    val captions: List<CaptionOption> = emptyList(),
    val recentInsights: List<AnalyticsInsightEntity> = emptyList(),
    val autoDriveBackup: Boolean = false,
    val driveFolderUri: String? = null,
    val autoDeleteDriveEnabled: Boolean = true,
    val lastDriveCleanupTimestamp: Long = 0L,
    val lastDriveCleanupDeletedCount: Int = 0,
    val isLoading: Boolean = false,
    val loadingMessage: String = "",
    val errorMessage: String? = null,
    val statusBanner: String? = null,
    val autoPromptRunning: Boolean = false,
    val autoStartProduction: Boolean = false,
    val isMetaAiFullScreen: Boolean = false,
    val modelPhotoUri: String? = null,
    val productPhotoUris: List<String> = emptyList(),
    val finalVideoUri: String? = null,
    val finalVideoFileName: String? = null,
    val exportedVideoFile: File? = null,
    val scanStatusMessage: String? = null,
    val localMediaRefreshTick: Int = 0,
    val isMergingVideo: Boolean = false,
    val scheduleAutoUploadEnabled: Boolean = true,
    val canScheduleExactAlarms: Boolean = true,
    val webhookUrl: String = "",
    val scheduleSlots: List<ScheduleSlotStatus> = emptyList(),
    val captionAutoCopied: Boolean = false,
    val metaAiLoginEmail: String = "",
    val metaAiLoginPassword: String = "",
    val lastFrameUri: String? = null,
    val referenceFrameFile: File? = null,
    val burnSubtitleOverlay: Boolean = true,
    val autoHybridMode: Boolean = true,
    val activeProjectId: String = "proj_default",
    val savedProjects: List<SavedDramaProjectSummary> = emptyList(),
    val selectedBgmMood: DramaBgmMood = DramaBgmMood.TEGANG_MISTERI,
    val customBgmUri: String? = null,
    val pendingFlowSheetPrompt: String? = null,
    val pendingFlowSheetTitle: String? = null,
    val pendingFlowSheetAssetId: String? = null
)

class KaryaFlowViewModel(
    private val repository: KaryaFlowRepository,
    private val videoManager: VideoProductionManager,
    private val scheduleManager: DailyScheduleManager
) : ViewModel() {

    private val prefs = repository.preferencesStore
    val geminiService: GeminiService get() = repository.geminiService

    private var activeProductionJob: Job? = null
    private var activeMergeJob: Job? = null

    private val initialHydratedBlueprint: MasterStoryBlueprint? =
        prefs.masterStoryBlueprint?.let { loaded ->
            val hydrated = GeminiService.ensureMasterVisualAssets(loaded)
            if (hydrated != loaded) {
                prefs.masterStoryBlueprint = hydrated
            }
            hydrated
        }

    private val localControlState = MutableStateFlow(
        LocalControlState(
            selectedAspectRatio = prefs.selectedAspectRatio,
            selectedGenre = prefs.selectedGenre,
            dramaSeriesProfile = prefs.dramaSeriesProfile,
            masterStoryBlueprint = initialHydratedBlueprint,
            contentGoal = prefs.contentGoal,
            selectedMode = if (prefs.contentGoal == ContentGoal.DRAMA_SERIES) "Drama Series" else prefs.contentGoal.label,
            audienceTarget = prefs.audienceTarget,
            selectedSceneCount = if (prefs.contentGoal == ContentGoal.DRAMA_SERIES) 6 else prefs.selectedSceneCount,
            sceneDurationSeconds = if (prefs.contentGoal == ContentGoal.DRAMA_SERIES) 10 else 5,
            isGlobalVoEnabled = prefs.contentGoal != ContentGoal.DRAMA_SERIES,
            selectedVoiceOption = prefs.selectedVoiceOption,
            salesProductName = prefs.salesProductName,
            salesMainBenefitPromo = prefs.salesMainBenefitPromo,
            salesTargetProblem = prefs.salesTargetProblem,
            selectedNichePreset = prefs.selectedNichePreset,
            customNicheText = prefs.customNicheText,
            isDemoMode = prefs.isDemoMode || !repository.hasGeminiApiKey,
            autoSelectBestIdea = prefs.autoSelectBestIdea,
            savedCustomApiKey = repository.getUserSavedGeminiApiKey(),
            autoDriveBackup = prefs.autoDriveBackup,
            driveFolderUri = prefs.driveFolderUri,
            autoDeleteDriveEnabled = prefs.autoDeleteDriveEnabled,
            lastDriveCleanupTimestamp = prefs.lastDriveCleanupTimestamp,
            lastDriveCleanupDeletedCount = prefs.lastDriveCleanupDeletedCount,
            modelPhotoUri = prefs.modelPhotoUri,
            productPhotoUris = prefs.productPhotoUris,
            scheduleAutoUploadEnabled = prefs.scheduleAutoUploadEnabled,
            canScheduleExactAlarms = scheduleManager.canScheduleExactAlarms(),
            webhookUrl = prefs.webhookUrl,
            scheduleSlots = prefs.getAllSlotStatuses(),
            metaAiLoginEmail = prefs.metaAiLoginEmail,
            metaAiLoginPassword = prefs.metaAiLoginPassword,
            burnSubtitleOverlay = prefs.burnSubtitleOverlay,
            autoHybridMode = prefs.autoHybridMode,
            activeProjectId = prefs.activeProjectId,
            savedProjects = prefs.listSavedDramaProjects(),
            selectedBgmMood = prefs.selectedBgmMood,
            customBgmUri = prefs.customBgmUri,
            referenceFrameFile = videoManager.getScene1ReferenceFrameFile()
        )
    )

    val uiState: StateFlow<KaryaFlowUiState> = combine(
        repository.observeLatestProject(),
        repository.observeRecentInsights(),
        localControlState
    ) { project, insights, local ->
        val ideas = project?.let { JsonMapper.jsonToIdeas(it.ideasJson) }.orEmpty()
        val selectedIdea = ideas.firstOrNull { it.id == project?.selectedIdeaId }
        val script = JsonMapper.jsonToScript(project?.scriptJson)
        val scenes = project?.let { JsonMapper.jsonToScenes(it.scenesJson) }.orEmpty()
        val clips = project?.let { JsonMapper.jsonToClips(it.downloadedClipsJson) }.orEmpty()
        val captions = project?.let { JsonMapper.jsonToCaptions(it.captionsJson) }.orEmpty()
        val activeStep = local.manualStepOverride
            ?: WorkflowStep.fromNumber(project?.currentStep ?: 1)

        val effectiveClips = if (local.isFinalClearedByReset) {
            emptyList()
        } else {
            (clips + local.scannedSceneClips)
                .filter { it.sceneIndex in 1..12 && it.localUri.isNotBlank() }
                .distinctBy { it.sceneIndex }
                .sortedBy { it.sceneIndex }
        }
        val effectiveFinalUri = if (local.isFinalClearedByReset) null else (project?.finalVideoUri ?: local.scannedFinalVideoUri)
        val effectiveFinalFileName = if (local.isFinalClearedByReset) null else (project?.finalVideoFileName ?: local.scannedFinalVideoFileName)
        val effectiveExportedFile = if (local.isFinalClearedByReset) null else local.exportedVideoFile

        KaryaFlowUiState(
            selectedAspectRatio = local.selectedAspectRatio,
            selectedGenre = local.selectedGenre,
            dramaSeriesProfile = local.dramaSeriesProfile,
            masterStoryBlueprint = local.masterStoryBlueprint,
            dramaStoryIdeaInput = local.dramaStoryIdeaInput,
            contentGoal = local.contentGoal,
            selectedMode = local.selectedMode,
            audienceTarget = local.audienceTarget,
            selectedSceneCount = if (local.contentGoal == ContentGoal.DRAMA_SERIES) 6 else local.selectedSceneCount,
            sceneDurationSeconds = if (local.contentGoal == ContentGoal.DRAMA_SERIES) 10 else local.sceneDurationSeconds,
            isGlobalVoEnabled = if (local.contentGoal == ContentGoal.DRAMA_SERIES) false else local.isGlobalVoEnabled,
            selectedVoiceOption = local.selectedVoiceOption,
            trendingTopics = local.trendingTopics,
            isLoadingTrends = local.isLoadingTrends,
            trendsFilterByNiche = local.trendsFilterByNiche,
            trendsError = local.trendsError,
            salesProductName = local.salesProductName,
            salesMainBenefitPromo = local.salesMainBenefitPromo,
            salesTargetProblem = local.salesTargetProblem,
            selectedNichePreset = local.selectedNichePreset,
            customNicheText = local.customNicheText,
            isDemoMode = local.isDemoMode,
            autoSelectBestIdea = local.autoSelectBestIdea,
            hasApiKey = repository.hasGeminiApiKey,
            showApiKeyDialog = local.showApiKeyDialog,
            savedCustomApiKey = local.savedCustomApiKey,
            activeStep = activeStep,
            currentProject = project,
            ideas = ideas,
            selectedIdea = selectedIdea,
            script = script,
            scenes = scenes,
            voiceOverText = project?.voiceOverText.orEmpty(),
            srtContent = project?.srtContent.orEmpty(),
            downloadedClips = effectiveClips,
            scannedLocalClips = if (local.isFinalClearedByReset) emptyList() else local.scannedLocalClips,
            captions = captions,
            recentInsights = insights,
            autoDriveBackup = local.autoDriveBackup,
            driveFolderUri = local.driveFolderUri,
            autoDeleteDriveEnabled = local.autoDeleteDriveEnabled,
            lastDriveCleanupTimestamp = local.lastDriveCleanupTimestamp,
            lastDriveCleanupDeletedCount = local.lastDriveCleanupDeletedCount,
            isLoading = local.isLoading,
            loadingMessage = local.loadingMessage,
            errorMessage = local.errorMessage,
            statusBanner = local.statusBanner,
            autoPromptRunning = local.autoPromptRunning,
            autoStartProduction = local.autoStartProduction,
            isMetaAiFullScreen = local.isMetaAiFullScreen,
            modelPhotoUri = local.modelPhotoUri,
            productPhotoUris = local.productPhotoUris,
            finalVideoUri = effectiveFinalUri,
            finalVideoFileName = effectiveFinalFileName,
            exportedVideoFile = effectiveExportedFile,
            scanStatusMessage = local.scanStatusMessage,
            localMediaRefreshTick = local.localMediaRefreshTick,
            isMergingVideo = local.isMergingVideo,
            scheduleAutoUploadEnabled = local.scheduleAutoUploadEnabled,
            canScheduleExactAlarms = local.canScheduleExactAlarms,
            webhookUrl = local.webhookUrl,
            scheduleSlots = local.scheduleSlots,
            captionAutoCopied = local.captionAutoCopied,
            metaAiLoginEmail = local.metaAiLoginEmail,
            metaAiLoginPassword = local.metaAiLoginPassword,
            lastFrameUri = local.lastFrameUri,
            referenceFrameFile = local.referenceFrameFile,
            burnSubtitleOverlay = local.burnSubtitleOverlay,
            autoHybridMode = local.autoHybridMode,
            activeProjectId = local.activeProjectId,
            savedProjects = local.savedProjects,
            selectedBgmMood = local.selectedBgmMood,
            customBgmUri = local.customBgmUri,
            pendingFlowSheetPrompt = local.pendingFlowSheetPrompt,
            pendingFlowSheetTitle = local.pendingFlowSheetTitle,
            pendingFlowSheetAssetId = local.pendingFlowSheetAssetId
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = KaryaFlowUiState(
            selectedAspectRatio = prefs.selectedAspectRatio,
            selectedGenre = prefs.selectedGenre,
            dramaSeriesProfile = prefs.dramaSeriesProfile,
            masterStoryBlueprint = initialHydratedBlueprint,
            contentGoal = prefs.contentGoal,
            selectedMode = if (prefs.contentGoal == ContentGoal.DRAMA_SERIES) "Drama Series" else prefs.contentGoal.label,
            audienceTarget = prefs.audienceTarget,
            selectedSceneCount = if (prefs.contentGoal == ContentGoal.DRAMA_SERIES) 6 else prefs.selectedSceneCount,
            sceneDurationSeconds = if (prefs.contentGoal == ContentGoal.DRAMA_SERIES) 10 else 5,
            isGlobalVoEnabled = prefs.contentGoal != ContentGoal.DRAMA_SERIES,
            selectedVoiceOption = prefs.selectedVoiceOption,
            salesProductName = prefs.salesProductName,
            salesMainBenefitPromo = prefs.salesMainBenefitPromo,
            salesTargetProblem = prefs.salesTargetProblem,
            selectedNichePreset = prefs.selectedNichePreset,
            customNicheText = prefs.customNicheText,
            isDemoMode = prefs.isDemoMode || !repository.hasGeminiApiKey,
            autoSelectBestIdea = prefs.autoSelectBestIdea,
            hasApiKey = repository.hasGeminiApiKey,
            savedCustomApiKey = repository.getUserSavedGeminiApiKey(),
            autoDriveBackup = prefs.autoDriveBackup,
            driveFolderUri = prefs.driveFolderUri,
            autoDeleteDriveEnabled = prefs.autoDeleteDriveEnabled,
            lastDriveCleanupTimestamp = prefs.lastDriveCleanupTimestamp,
            lastDriveCleanupDeletedCount = prefs.lastDriveCleanupDeletedCount,
            modelPhotoUri = prefs.modelPhotoUri,
            productPhotoUris = prefs.productPhotoUris,
            scheduleAutoUploadEnabled = prefs.scheduleAutoUploadEnabled,
            canScheduleExactAlarms = scheduleManager.canScheduleExactAlarms(),
            webhookUrl = prefs.webhookUrl,
            scheduleSlots = prefs.getAllSlotStatuses(),
            metaAiLoginEmail = prefs.metaAiLoginEmail,
            metaAiLoginPassword = prefs.metaAiLoginPassword,
            burnSubtitleOverlay = prefs.burnSubtitleOverlay,
            autoHybridMode = prefs.autoHybridMode,
            activeProjectId = prefs.activeProjectId,
            savedProjects = prefs.listSavedDramaProjects(),
            selectedBgmMood = prefs.selectedBgmMood,
            customBgmUri = prefs.customBgmUri
        )
    )

    init {
        videoManager.registerReceiver()
        refreshLocalVideos()
        refreshTrendingTopics()
        scheduleManager.scheduleDriveAutoCleanup()
        viewModelScope.launch {
            val summary = scheduleManager.runDriveAutoCleanupIfNeeded(forceCheck = false)
            if (!summary.skipped) {
                localControlState.update {
                    it.copy(
                        lastDriveCleanupTimestamp = summary.checkedAtMillis,
                        lastDriveCleanupDeletedCount = summary.deletedCount,
                        statusBanner = if (summary.deletedCount > 0) {
                            "Auto-Hapus Drive (2 Hari): ${summary.deletedCount} file video lama (>48 jam) dibersihkan."
                        } else {
                            it.statusBanner
                        }
                    )
                }
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        videoManager.unregisterReceiver()
    }

    fun selectAspectRatio(code: String) {
        val option = AspectRatioOption.fromCode(code)
        prefs.selectedAspectRatio = option.code
        localControlState.update {
            it.copy(
                selectedAspectRatio = option.code,
                statusBanner = "Orientasi layar diatur ke ${option.label}."
            )
        }
    }

    fun selectGenre(genre: StoryGenre) {
        val previousGenre = prefs.selectedGenre
        val genreChanged = previousGenre != genre
        prefs.selectedGenre = genre
        val isDrama = prefs.contentGoal == ContentGoal.DRAMA_SERIES
        if (genreChanged && isDrama) {
            prefs.resetDramaStoryToEpisode1()
            viewModelScope.launch(Dispatchers.IO) {
                videoManager.deleteMasterVisualAssetFiles()
            }
        }
        val refreshedProfile = prefs.dramaSeriesProfile
        localControlState.update {
            it.copy(
                selectedGenre = genre,
                activeProjectId = prefs.activeProjectId,
                savedProjects = prefs.listSavedDramaProjects(),
                dramaSeriesProfile = if (genreChanged && isDrama) refreshedProfile else it.dramaSeriesProfile,
                masterStoryBlueprint = if (genreChanged && isDrama) null else it.masterStoryBlueprint,
                lastFrameUri = if (genreChanged && isDrama) null else it.lastFrameUri,
                referenceFrameFile = if (genreChanged && isDrama) null else it.referenceFrameFile,
                statusBanner = if (genreChanged && isDrama) {
                    "Genre diubah ke ${genre.label} — membuka proyek baru yang bersih agar serial lama tetap aman tersimpan."
                } else {
                    "Genre Film/Drama dipilih: ${genre.label}."
                }
            )
        }
    }

    fun selectDramaBgmMood(mood: DramaBgmMood) {
        prefs.selectedBgmMood = mood
        localControlState.update {
            it.copy(
                selectedBgmMood = mood,
                statusBanner = if (mood == DramaBgmMood.NONE) {
                    "Musik latar BGM dimatikan — audio final memakai dialog & SFX saja."
                } else {
                    "Musik latar DramaBox: ${mood.label} (Auto-Ducking 20% saat dialog + SFX klimaks aktif)."
                }
            )
        }
    }

    fun setCustomDramaBgmUri(uriString: String?) {
        prefs.customBgmUri = uriString
        localControlState.update {
            it.copy(
                customBgmUri = uriString,
                selectedBgmMood = if (!uriString.isNullOrBlank()) DramaBgmMood.CUSTOM_MP3 else it.selectedBgmMood
            )
        }
    }

    fun switchSavedDramaProject(projectId: String) {
        activeProductionJob?.cancel()
        activeProductionJob = null
        activeMergeJob?.cancel()
        activeMergeJob = null

        val bp = prefs.switchActiveProject(projectId)
        val switchedProfile = prefs.dramaSeriesProfile
        val refreshedSaved = prefs.listSavedDramaProjects()
        lastScannedFileMtimes.clear()

        localControlState.update {
            it.copy(
                contentGoal = ContentGoal.DRAMA_SERIES,
                selectedMode = "Drama Series",
                selectedSceneCount = 6,
                sceneDurationSeconds = 10,
                isGlobalVoEnabled = false,
                selectedGenre = prefs.selectedGenre,
                activeProjectId = prefs.activeProjectId,
                savedProjects = refreshedSaved,
                dramaSeriesProfile = switchedProfile,
                masterStoryBlueprint = bp,
                dramaStoryIdeaInput = "",
                isLoading = false,
                loadingMessage = "",
                isMergingVideo = false,
                errorMessage = null,
                isFinalClearedByReset = false,
                scannedLocalClips = emptyList(),
                scannedSceneClips = emptyList(),
                scannedFinalVideoUri = null,
                scannedFinalVideoFileName = null,
                exportedVideoFile = null,
                lastFrameUri = null,
                referenceFrameFile = videoManager.getScene1ReferenceFrameFile(),
                localMediaRefreshTick = it.localMediaRefreshTick + 1,
                manualStepOverride = WorkflowStep.IDE,
                statusBanner = "Proyek \"${switchedProfile.seriesTitle.ifBlank { "Drama Baru" }}\" (Ep #${switchedProfile.episodeNumber}) dimuat beserta aset Master Sheet-nya!"
            )
        }

        viewModelScope.launch {
            val activeEp = switchedProfile.episodeNumber.coerceAtLeast(1)
            val epHasScript = bp?.episodes?.firstOrNull { it.episodeNumber == activeEp }?.generatedScript != null
            if (bp != null && epHasScript) {
                repository.activateBlueprintEpisode(activeEp, autoApproveForWorkspace = true)
            } else {
                repository.insertCleanProjectPlaceholderForSwitch(
                    niche = prefs.getEffectiveNiche(),
                    step = if (bp != null) 3 else 1
                )
            }
            refreshLocalVideos()
        }
    }

    fun createNewSavedDramaProject() {
        activeProductionJob?.cancel()
        activeProductionJob = null
        activeMergeJob?.cancel()
        activeMergeJob = null

        prefs.createNewIsolatedProject(keepGenre = true)
        val refreshedProfile = prefs.dramaSeriesProfile
        val refreshedSaved = prefs.listSavedDramaProjects()
        lastScannedFileMtimes.clear()

        localControlState.update {
            it.copy(
                contentGoal = ContentGoal.DRAMA_SERIES,
                selectedMode = "Drama Series",
                selectedSceneCount = 6,
                sceneDurationSeconds = 10,
                isGlobalVoEnabled = false,
                activeProjectId = prefs.activeProjectId,
                savedProjects = refreshedSaved,
                dramaSeriesProfile = refreshedProfile,
                masterStoryBlueprint = null,
                dramaStoryIdeaInput = "",
                isLoading = false,
                loadingMessage = "",
                isMergingVideo = false,
                errorMessage = null,
                isFinalClearedByReset = true,
                scannedLocalClips = emptyList(),
                scannedSceneClips = emptyList(),
                scannedFinalVideoUri = null,
                scannedFinalVideoFileName = null,
                exportedVideoFile = null,
                lastFrameUri = null,
                referenceFrameFile = null,
                localMediaRefreshTick = it.localMediaRefreshTick + 1,
                manualStepOverride = WorkflowStep.IDE,
                statusBanner = "Slot proyek baru dibuat! Proyek serial & gambar Master lama tetap aman tersimpan."
            )
        }

        viewModelScope.launch {
            repository.insertCleanProjectPlaceholderForSwitch(
                niche = prefs.getEffectiveNiche(),
                step = 1
            )
        }
    }

    fun deleteSavedDramaProject(projectId: String) {
        val nextProjectId = prefs.deleteSavedProject(projectId)
        switchSavedDramaProject(nextProjectId)
        localControlState.update {
            it.copy(statusBanner = "Proyek drama terisolasi dihapus. Menampilkan proyek aktif berikutnya.")
        }
    }

    fun updateDramaSeriesProfile(
        seriesTitle: String,
        synopsis: String,
        characterBible: String
    ) {
        val updated = localControlState.value.dramaSeriesProfile.copy(
            seriesTitle = seriesTitle,
            synopsis = synopsis,
            characterBible = characterBible
        )
        prefs.dramaSeriesProfile = updated
        localControlState.update { it.copy(dramaSeriesProfile = updated) }
    }

    fun updateDramaCastAndLocation(
        seriesTitle: String,
        synopsis: String,
        mainLocation: String,
        castMembers: List<String>,
        characterBible: String
    ) {
        val cleanCast = castMembers.map { it.trim() }.filter { it.isNotBlank() }.take(5)
        val combinedBible = characterBible.ifBlank {
            buildString {
                if (cleanCast.isNotEmpty()) append("Cast: ${cleanCast.joinToString("; ")}. ")
                if (mainLocation.isNotBlank()) append("Location: ${mainLocation.trim()}.")
            }.trim()
        }
        val updated = localControlState.value.dramaSeriesProfile.copy(
            seriesTitle = seriesTitle,
            synopsis = synopsis,
            mainLocation = mainLocation,
            castMembers = cleanCast,
            characterBible = combinedBible
        )
        prefs.dramaSeriesProfile = updated
        prefs.syncActiveProjectMeta()
        localControlState.update {
            it.copy(
                dramaSeriesProfile = updated,
                savedProjects = prefs.listSavedDramaProjects()
            )
        }
    }

    fun toggleIncludeBackgroundExtras(enabled: Boolean) {
        val updated = localControlState.value.dramaSeriesProfile.copy(
            includeBackgroundExtras = enabled
        )
        prefs.dramaSeriesProfile = updated
        localControlState.update {
            it.copy(
                dramaSeriesProfile = updated,
                statusBanner = if (enabled) {
                    "Aktor Figuran Realistis (Background Extras) diaktifkan untuk adegan drama."
                } else {
                    "Aktor Figuran dimatikan — fokus penuh hanya pada pemeran utama."
                }
            )
        }
    }

    fun toggleBurnSubtitleOverlay(enabled: Boolean) {
        prefs.burnSubtitleOverlay = enabled
        localControlState.update {
            it.copy(
                burnSubtitleOverlay = enabled,
                statusBanner = if (enabled) {
                    "Subtitle DramaBox: ON — teks dialog otomatis ditanam saat gabung video."
                } else {
                    "Subtitle DramaBox: OFF — video final bersih tanpa teks."
                }
            )
        }
    }

    fun toggleAutoHybridMode(enabled: Boolean) {
        prefs.autoHybridMode = enabled
        localControlState.update {
            it.copy(
                autoHybridMode = enabled,
                statusBanner = if (enabled) {
                    "Auto Hybrid aktif: Adegan 1, 5, 6 → Google Flow · Adegan 2, 3, 4 → Meta AI."
                } else {
                    "Auto Hybrid nonaktif: seluruh adegan diarahkan ke Meta AI."
                }
            )
        }
    }

    fun updateDramaStoryIdeaInput(input: String) {
        localControlState.update { it.copy(dramaStoryIdeaInput = input) }
    }

    fun startNewDramaStory() {
        activeProductionJob?.cancel()
        activeProductionJob = null
        prefs.resetDramaStoryToEpisode1()
        prefs.contentGoal = ContentGoal.DRAMA_SERIES
        prefs.selectedMode = "Drama Series"
        prefs.selectedSceneCount = 6
        prefs.sceneDurationSeconds = 10
        prefs.isGlobalVoEnabled = false
        val resetProfile = prefs.dramaSeriesProfile
        localControlState.update {
            it.copy(
                contentGoal = ContentGoal.DRAMA_SERIES,
                selectedMode = "Drama Series",
                selectedSceneCount = 6,
                sceneDurationSeconds = 10,
                isGlobalVoEnabled = false,
                activeProjectId = prefs.activeProjectId,
                savedProjects = prefs.listSavedDramaProjects(),
                dramaSeriesProfile = resetProfile,
                masterStoryBlueprint = null,
                dramaStoryIdeaInput = "",
                lastFrameUri = null,
                referenceFrameFile = null,
                scannedLocalClips = emptyList(),
                scannedSceneClips = emptyList(),
                scannedFinalVideoUri = null,
                scannedFinalVideoFileName = null,
                exportedVideoFile = null,
                isFinalClearedByReset = true,
                scanStatusMessage = null,
                localMediaRefreshTick = it.localMediaRefreshTick + 1,
                isLoading = false,
                loadingMessage = "",
                errorMessage = null,
                manualStepOverride = WorkflowStep.NASKAH,
                statusBanner = "Mode Episode 1 (Cerita Baru di Slot Terisolasi) aktif! Proyek lama tetap tersimpan."
            )
        }
        viewModelScope.launch {
            repository.clearDramaProjectDraftForNewEpisode(uiState.value.currentProject)
            withContext(Dispatchers.IO) {
                videoManager.resetProductionFiles(includeFinalOutputs = true)
            }
        }
    }

    fun prepareNextDramaEpisode() {
        val currentProfile = localControlState.value.dramaSeriesProfile
        val currentScript = uiState.value.script
        val currentScenes = currentScript?.scenes?.ifEmpty { uiState.value.scenes } ?: uiState.value.scenes

        val hasExistingStory = currentProfile.seriesTitle.isNotBlank() ||
            currentProfile.characterBible.isNotBlank() ||
            currentScenes.isNotEmpty()
        if (!hasExistingStory) {
            localControlState.update {
                it.copy(
                    errorMessage = "Buat atau jalankan Episode 1 terlebih dahulu sebelum melanjutkan ke Episode berikutnya."
                )
            }
            return
        }

        activeProductionJob?.cancel()
        activeProductionJob = null

        val scene6 = currentScenes.lastOrNull()
        val currentEpNum = currentProfile.episodeNumber.coerceAtLeast(1)
        val extractedCliffhanger = currentScript?.cliffhangerSummary?.takeIf { it.isNotBlank() }
            ?: scene6?.let { sc ->
                val line = sc.dialogAktor.ifBlank { sc.narasiVo.ifBlank { sc.voiceOverLine } }
                val action = sc.visualPrompt.take(180)
                val globalSceneLabel = "Adegan ${resolveGlobalSceneNumber(sc.sceneIndex, currentEpNum, true)}"
                if (line.isNotBlank()) "$globalSceneLabel: $line ($action)" else action
            }?.takeIf { it.isNotBlank() }
            ?: currentProfile.lastCliffhangerSummary

        val lockedBible = currentProfile.characterBible.ifBlank {
            currentScript?.masterVisualAnchor.orEmpty()
        }
        val lockedTitle = currentProfile.seriesTitle.ifBlank {
            currentScript?.seriesTitle?.substringBefore("—")?.trim().orEmpty()
                .ifBlank { uiState.value.selectedIdea?.title?.trim().orEmpty() }
                .ifBlank { "Serial DramaBox" }
        }
        val lockedCast = currentProfile.castMembers.ifEmpty {
            currentScenes.flatMap { it.castInScene }.map { it.trim() }.filter { it.isNotBlank() }.distinct().take(5)
        }
        val nextEp = currentProfile.episodeNumber.coerceAtLeast(1) + 1
        val nextProfile = currentProfile.copy(
            seriesTitle = lockedTitle,
            episodeNumber = nextEp,
            characterBible = lockedBible,
            castMembers = lockedCast,
            lastCliffhangerSummary = extractedCliffhanger
        )
        prefs.dramaSeriesProfile = nextProfile
        prefs.contentGoal = ContentGoal.DRAMA_SERIES
        prefs.selectedMode = "Drama Series"
        prefs.selectedSceneCount = 6
        prefs.sceneDurationSeconds = 10
        prefs.isGlobalVoEnabled = false

        localControlState.update {
            it.copy(
                contentGoal = ContentGoal.DRAMA_SERIES,
                selectedMode = "Drama Series",
                selectedSceneCount = 6,
                sceneDurationSeconds = 10,
                isGlobalVoEnabled = false,
                dramaSeriesProfile = nextProfile,
                dramaStoryIdeaInput = "",
                lastFrameUri = null,
                referenceFrameFile = null,
                isLoading = false,
                loadingMessage = "",
                errorMessage = null,
                manualStepOverride = WorkflowStep.NASKAH,
                statusBanner = "Mode Episode $nextEp (Lanjutan Episode ${nextEp - 1}) siap! Character Bible & cliffhanger terkunci."
            )
        }

        viewModelScope.launch {
            repository.clearDramaProjectDraftForNewEpisode(uiState.value.currentProject)
            withContext(Dispatchers.IO) {
                videoManager.resetProductionFiles(includeFinalOutputs = false)
            }
            refreshLocalVideos()
        }
    }

    fun generateDramaEpisodeFromFolder03() {
        if (!localControlState.value.isDemoMode && !repository.hasGeminiApiKey) {
            localControlState.update {
                it.copy(
                    isLoading = false,
                    showApiKeyDialog = true,
                    savedCustomApiKey = repository.getUserSavedGeminiApiKey(),
                    errorMessage = "GEMINI_API_KEY belum tersedia. Tempelkan Gemini API Key Anda untuk membuat episode drama."
                )
            }
            return
        }
        val currentProfile = localControlState.value.dramaSeriesProfile
        val targetEp = currentProfile.episodeNumber.coerceAtLeast(1)
        val isContinuation = targetEp >= 2
        if (isContinuation && currentProfile.seriesTitle.isBlank() && currentProfile.characterBible.isBlank()) {
            localControlState.update {
                it.copy(errorMessage = "Data Character Bible Episode 1 belum tersedia. Mulai Cerita Baru (Ep 1) terlebih dahulu.")
            }
            return
        }

        val niche = prefs.getEffectiveNiche()
        val customIdea = localControlState.value.dramaStoryIdeaInput.trim()

        activeProductionJob?.cancel()
        activeProductionJob = viewModelScope.launch {
            val thisJob = currentCoroutineContext()[Job]
            try {
                withContext(Dispatchers.IO) {
                    videoManager.resetProductionFiles(includeFinalOutputs = false)
                }
                refreshLocalVideos()
                prefs.contentGoal = ContentGoal.DRAMA_SERIES
                prefs.selectedMode = "Drama Series"
                prefs.selectedSceneCount = 6
                prefs.sceneDurationSeconds = 10
                prefs.isGlobalVoEnabled = false
                localControlState.update {
                    it.copy(
                        contentGoal = ContentGoal.DRAMA_SERIES,
                        selectedMode = "Drama Series",
                        selectedSceneCount = 6,
                        sceneDurationSeconds = 10,
                        isGlobalVoEnabled = false,
                        lastFrameUri = null,
                        referenceFrameFile = null,
                        isLoading = true,
                        loadingMessage = if (isContinuation) {
                            "Menyusun Episode $targetEp (Lanjutan langsung cliffhanger Ep ${targetEp - 1} + Character Bible terkunci)..."
                        } else {
                            "Membuat Episode 1 dari nol (Narrator Hook 0-5s + Character Bible + 6 Adegan)..."
                        },
                        errorMessage = null
                    )
                }
                val result = repository.generateDramaSeriesAndDraftEpisode(
                    niche = niche,
                    isNextEpisode = false,
                    trendingTopics = emptyList(),
                    customIdeaInput = customIdea,
                    useProfileEpisodeAsTarget = true
                )
                if (!isActive) return@launch
                result.fold(
                    onSuccess = { (finalProfile, projectEntity) ->
                        val generatedScript = JsonMapper.jsonToScript(projectEntity.scriptJson)
                        val sceneCount = generatedScript?.scenes?.size ?: 0
                        if (sceneCount < 6) {
                            localControlState.update {
                                it.copy(
                                    isLoading = false,
                                    errorMessage = "Data 6 adegan drama belum diterima lengkap ($sceneCount/6). Silakan generate ulang."
                                )
                            }
                            return@fold
                        }
                        localControlState.update {
                            it.copy(
                                dramaSeriesProfile = finalProfile,
                                masterStoryBlueprint = prefs.masterStoryBlueprint,
                                activeProjectId = prefs.activeProjectId,
                                savedProjects = prefs.listSavedDramaProjects(),
                                dramaStoryIdeaInput = "",
                                isLoading = false,
                                manualStepOverride = WorkflowStep.NASKAH,
                                errorMessage = null,
                                statusBanner = "${finalProfile.seriesTitle} — Episode ${finalProfile.episodeNumber} (Adegan ${resolveGlobalSceneNumber(1, finalProfile.episodeNumber, true)}–${resolveGlobalSceneNumber(6, finalProfile.episodeNumber, true)}) siap dicek!"
                            )
                        }
                        refreshLocalVideos()
                    },
                    onFailure = { err ->
                        val msg = formatUserErrorMessage(err.message, "Gagal membuat naskah Drama Series.")
                        val isKeyMissing = msg.contains("GEMINI_API_KEY", ignoreCase = true)
                        localControlState.update {
                            it.copy(
                                isLoading = false,
                                showApiKeyDialog = isKeyMissing,
                                savedCustomApiKey = if (isKeyMissing) repository.getUserSavedGeminiApiKey() else it.savedCustomApiKey,
                                errorMessage = msg
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val msg = formatUserErrorMessage(e.message, "Gagal membuat naskah Drama Series.")
                localControlState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = msg
                    )
                }
            } finally {
                if (activeProductionJob == thisJob) {
                    localControlState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    fun generateMasterStoryBlueprint90() {
        if (!localControlState.value.isDemoMode && !repository.hasGeminiApiKey) {
            localControlState.update {
                it.copy(
                    isLoading = false,
                    showApiKeyDialog = true,
                    savedCustomApiKey = repository.getUserSavedGeminiApiKey(),
                    errorMessage = "GEMINI_API_KEY belum tersedia. Masukkan Gemini API Key untuk merancang Master Blueprint 90 Menit."
                )
            }
            return
        }
        val niche = prefs.getEffectiveNiche()
        val customIdea = localControlState.value.dramaStoryIdeaInput.trim()
        val trends = localControlState.value.trendingTopics

        activeProductionJob?.cancel()
        activeProductionJob = viewModelScope.launch {
            val thisJob = currentCoroutineContext()[Job]
            try {
                prefs.resetDramaStoryToEpisode1()
                withContext(Dispatchers.IO) {
                    videoManager.resetProductionFiles(includeFinalOutputs = false)
                    videoManager.deleteMasterVisualAssetFiles()
                }
                refreshLocalVideos()
                prefs.contentGoal = ContentGoal.DRAMA_SERIES
                prefs.selectedMode = "Drama Series"
                prefs.selectedSceneCount = 6
                prefs.sceneDurationSeconds = 10
                prefs.isGlobalVoEnabled = false

                val includeExtras = prefs.dramaSeriesProfile.includeBackgroundExtras
                localControlState.update {
                    it.copy(
                        contentGoal = ContentGoal.DRAMA_SERIES,
                        selectedMode = "Drama Series",
                        selectedSceneCount = 6,
                        sceneDurationSeconds = 10,
                        isGlobalVoEnabled = false,
                        activeProjectId = prefs.activeProjectId,
                        savedProjects = prefs.listSavedDramaProjects(),
                        dramaSeriesProfile = DramaSeriesProfile(includeBackgroundExtras = includeExtras),
                        masterStoryBlueprint = null,
                        lastFrameUri = null,
                        referenceFrameFile = null,
                        isLoading = true,
                        loadingMessage = "01 Raka & 02 Nadia merancang Master Blueprint 90 Menit (Tokoh & Latar 100% Baru + 90 Episode Babak 1–4)...",
                        errorMessage = null
                    )
                }

                val result = repository.generateMasterStoryBlueprint90(
                    niche = niche,
                    customIdeaInput = customIdea,
                    trendingTopics = trends
                )
                if (!isActive) return@launch
                result.fold(
                    onSuccess = { (blueprint, _) ->
                        localControlState.update {
                            it.copy(
                                masterStoryBlueprint = blueprint,
                                dramaSeriesProfile = prefs.dramaSeriesProfile,
                                activeProjectId = prefs.activeProjectId,
                                savedProjects = prefs.listSavedDramaProjects(),
                                dramaStoryIdeaInput = "",
                                isLoading = false,
                                manualStepOverride = WorkflowStep.NASKAH,
                                errorMessage = null,
                                statusBanner = "Master Blueprint 90 Menit \"${blueprint.seriesTitle}\" (${blueprint.episodes.size} Episode) siap di Folder 03 (03 Dimas)!"
                            )
                        }
                    },
                    onFailure = { err ->
                        val msg = formatUserErrorMessage(err.message, "Gagal merancang Master Blueprint 90 Menit.")
                        val isKeyMissing = msg.contains("GEMINI_API_KEY", ignoreCase = true)
                        localControlState.update {
                            it.copy(
                                isLoading = false,
                                showApiKeyDialog = isKeyMissing,
                                savedCustomApiKey = if (isKeyMissing) repository.getUserSavedGeminiApiKey() else it.savedCustomApiKey,
                                errorMessage = msg
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val msg = formatUserErrorMessage(e.message, "Gagal merancang Master Blueprint 90 Menit.")
                localControlState.update {
                    it.copy(isLoading = false, errorMessage = msg)
                }
            } finally {
                if (activeProductionJob == thisJob) {
                    localControlState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    fun importMasterVisualAssetImage(assetId: String, sourceUri: Uri) {
        val stateSnap = localControlState.value
        val hydratedBp = GeminiService.ensureMasterVisualAssetsFromState(
            blueprint = stateSnap.masterStoryBlueprint ?: prefs.masterStoryBlueprint,
            profile = stateSnap.dramaSeriesProfile,
            storyGenre = stateSnap.selectedGenre
        ) ?: return
        val targetAsset = hydratedBp.masterVisualAssets.firstOrNull { it.id == assetId } ?: return

        viewModelScope.launch {
            val savedFile = withContext(Dispatchers.IO) {
                videoManager.saveMasterVisualAssetImage(assetId = assetId, sourceUri = sourceUri)
            }
            if (savedFile == null) {
                localControlState.update {
                    it.copy(errorMessage = "Gagal mengimpor gambar Master untuk ${targetAsset.title}.")
                }
                return@launch
            }
            val updatedAssets = hydratedBp.masterVisualAssets.map { asset ->
                if (asset.id == assetId) {
                    asset.copy(localImagePath = savedFile.absolutePath)
                } else {
                    asset
                }
            }
            val updatedBp = hydratedBp.copy(masterVisualAssets = updatedAssets)
            prefs.masterStoryBlueprint = updatedBp
            localControlState.update {
                it.copy(
                    masterStoryBlueprint = updatedBp,
                    savedProjects = prefs.listSavedDramaProjects(),
                    localMediaRefreshTick = it.localMediaRefreshTick + 1,
                    errorMessage = null,
                    statusBanner = "Gambar Master ${targetAsset.title} disimpan (${savedFile.name}) & siap dipakai otomatis di Folder 05!"
                )
            }
        }
    }

    fun clearMasterVisualAssetImage(assetId: String) {
        val stateSnap = localControlState.value
        val hydratedBp = GeminiService.ensureMasterVisualAssetsFromState(
            blueprint = stateSnap.masterStoryBlueprint ?: prefs.masterStoryBlueprint,
            profile = stateSnap.dramaSeriesProfile,
            storyGenre = stateSnap.selectedGenre
        ) ?: return
        val targetAsset = hydratedBp.masterVisualAssets.firstOrNull { it.id == assetId } ?: return
        val oldPath = targetAsset.localImagePath
        val updatedBp = hydratedBp.copy(
            masterVisualAssets = hydratedBp.masterVisualAssets.map { asset ->
                if (asset.id == assetId) asset.copy(localImagePath = "") else asset
            }
        )
        prefs.masterStoryBlueprint = updatedBp
        localControlState.update {
            it.copy(
                masterStoryBlueprint = updatedBp,
                savedProjects = prefs.listSavedDramaProjects(),
                localMediaRefreshTick = it.localMediaRefreshTick + 1,
                statusBanner = "Gambar Master ${targetAsset.title} dilepas dari slot."
            )
        }
        if (oldPath.isNotBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching { File(oldPath).delete() }
            }
        }
    }

    fun launchMasterAssetInGoogleFlow(asset: MasterVisualAsset) {
        videoManager.copyToClipboard(asset.storyboardPrompt)
        localControlState.update {
            it.copy(
                pendingFlowSheetPrompt = asset.storyboardPrompt,
                pendingFlowSheetTitle = asset.title,
                pendingFlowSheetAssetId = asset.id,
                manualStepOverride = WorkflowStep.PRODUKSI,
                errorMessage = null,
                statusBanner = "Prompt \"${asset.title}\" disalin! Membuka Google Flow (labs.google/fx/tools/flow) Mode Gambar — tinggal tempel & klik Generate."
            )
        }
    }

    fun consumePendingFlowSheetPrompt() {
        localControlState.update {
            it.copy(
                pendingFlowSheetPrompt = null,
                pendingFlowSheetTitle = null,
                pendingFlowSheetAssetId = null
            )
        }
    }

    fun generateBatchDramaEpisodes(startEpisode: Int, batchCount: Int) {
        if (!localControlState.value.isDemoMode && !repository.hasGeminiApiKey) {
            localControlState.update {
                it.copy(
                    isLoading = false,
                    showApiKeyDialog = true,
                    savedCustomApiKey = repository.getUserSavedGeminiApiKey(),
                    errorMessage = "GEMINI_API_KEY belum tersedia. Masukkan Gemini API Key terlebih dahulu."
                )
            }
            return
        }
        val safeStart = startEpisode.coerceIn(1, 90)
        val safeCount = batchCount.coerceIn(1, 5)
        val safeEnd = (safeStart + safeCount - 1).coerceAtMost(90)
        val niche = prefs.getEffectiveNiche()
        val customNote = localControlState.value.dramaStoryIdeaInput.trim()

        activeProductionJob?.cancel()
        activeProductionJob = viewModelScope.launch {
            val thisJob = currentCoroutineContext()[Job]
            try {
                withContext(Dispatchers.IO) {
                    videoManager.resetProductionFiles(includeFinalOutputs = false)
                }
                refreshLocalVideos()
                prefs.contentGoal = ContentGoal.DRAMA_SERIES
                prefs.selectedMode = "Drama Series"
                prefs.selectedSceneCount = 6
                prefs.sceneDurationSeconds = 10
                prefs.isGlobalVoEnabled = false

                localControlState.update {
                    it.copy(
                        contentGoal = ContentGoal.DRAMA_SERIES,
                        selectedMode = "Drama Series",
                        selectedSceneCount = 6,
                        sceneDurationSeconds = 10,
                        isGlobalVoEnabled = false,
                        lastFrameUri = null,
                        referenceFrameFile = null,
                        isLoading = true,
                        errorMessage = null
                    )
                }

                if (prefs.masterStoryBlueprint == null) {
                    localControlState.update {
                        it.copy(loadingMessage = "01 Raka & 02 Nadia menyiapkan Master Blueprint 90 Menit terlebih dahulu...")
                    }
                    val bpResult = repository.generateMasterStoryBlueprint90(
                        niche = niche,
                        customIdeaInput = customNote,
                        trendingTopics = localControlState.value.trendingTopics
                    )
                    if (!isActive) return@launch
                    bpResult.onSuccess { (bp, _) ->
                        localControlState.update {
                            it.copy(
                                masterStoryBlueprint = bp,
                                dramaSeriesProfile = prefs.dramaSeriesProfile,
                                activeProjectId = prefs.activeProjectId,
                                savedProjects = prefs.listSavedDramaProjects()
                            )
                        }
                    }.onFailure { err ->
                        val msg = formatUserErrorMessage(err.message, "Gagal membuat Master Blueprint 90 Menit.")
                        localControlState.update { it.copy(isLoading = false, errorMessage = msg) }
                        return@launch
                    }
                }

                var completed = 0
                var lastSuccessEp = safeStart
                val totalToBuild = (safeEnd - safeStart + 1).coerceAtLeast(1)

                for (ep in safeStart..safeEnd) {
                    if (!isActive) return@launch
                    val stepNum = ep - safeStart + 1
                    localControlState.update {
                        it.copy(
                            isLoading = true,
                            loadingMessage = "03 Dimas menyusun Naskah Episode $ep/90 ($stepNum/$totalToBuild · 6 Adegan × 10s)..."
                        )
                    }
                    val res = repository.generateDramaEpisodeFromBlueprint(
                        niche = niche,
                        targetEpisode = ep,
                        customDirectionNote = if (ep == safeStart) customNote else ""
                    )
                    if (!isActive) return@launch
                    val failed = res.exceptionOrNull()
                    if (failed != null) {
                        val msg = formatUserErrorMessage(failed.message, "Gagal menyusun naskah Episode $ep.")
                        val isKeyMissing = msg.contains("GEMINI_API_KEY", ignoreCase = true)
                        localControlState.update {
                            it.copy(
                                isLoading = false,
                                masterStoryBlueprint = prefs.masterStoryBlueprint,
                                dramaSeriesProfile = prefs.dramaSeriesProfile,
                                showApiKeyDialog = isKeyMissing,
                                savedCustomApiKey = if (isKeyMissing) repository.getUserSavedGeminiApiKey() else it.savedCustomApiKey,
                                errorMessage = if (completed > 0) {
                                    "Berhasil menyusun $completed episode, terhenti di Episode $ep: $msg"
                                } else {
                                    msg
                                }
                            )
                        }
                        return@launch
                    }

                    val (updatedBp, updatedProfile, _) = res.getOrThrow()
                    completed++
                    lastSuccessEp = ep
                    localControlState.update {
                        it.copy(
                            masterStoryBlueprint = updatedBp,
                            dramaSeriesProfile = updatedProfile,
                            dramaStoryIdeaInput = ""
                        )
                    }
                    if (ep < safeEnd && !localControlState.value.isDemoMode) {
                        delay(1_500L)
                    }
                }

                localControlState.update {
                    it.copy(
                        isLoading = false,
                        masterStoryBlueprint = prefs.masterStoryBlueprint,
                        dramaSeriesProfile = prefs.dramaSeriesProfile,
                        activeProjectId = prefs.activeProjectId,
                        savedProjects = prefs.listSavedDramaProjects(),
                        manualStepOverride = WorkflowStep.NASKAH,
                        errorMessage = null,
                        statusBanner = if (completed > 1) {
                            "03 Dimas selesai menyusun $completed Episode bertahap (Ep $safeStart–$lastSuccessEp)! Pilih episode untuk dicek/diproduksi."
                        } else {
                            "${prefs.dramaSeriesProfile.seriesTitle} — Episode $lastSuccessEp (6 Adegan × 10 Detik) siap!"
                        }
                    )
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val msg = formatUserErrorMessage(e.message, "Gagal menyusun batch episode drama.")
                localControlState.update {
                    it.copy(isLoading = false, errorMessage = msg)
                }
            } finally {
                if (activeProductionJob == thisJob) {
                    localControlState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    fun activateBlueprintEpisode(episodeNumber: Int) {
        viewModelScope.launch {
            val res = repository.activateBlueprintEpisode(episodeNumber)
            res.fold(
                onSuccess = { (profile, _) ->
                    withContext(Dispatchers.IO) {
                        videoManager.resetProductionFiles(includeFinalOutputs = false)
                    }
                    refreshLocalVideos()
                    localControlState.update {
                        it.copy(
                            dramaSeriesProfile = profile,
                            masterStoryBlueprint = prefs.masterStoryBlueprint,
                            activeProjectId = prefs.activeProjectId,
                            savedProjects = prefs.listSavedDramaProjects(),
                            manualStepOverride = WorkflowStep.NASKAH,
                            errorMessage = null,
                            statusBanner = "Episode ${profile.episodeNumber} dimuat ke editor aktif (6 Adegan × 10s siap Review/Produksi)."
                        )
                    }
                },
                onFailure = { err ->
                    localControlState.update {
                        it.copy(errorMessage = err.message ?: "Gagal memuat Episode $episodeNumber.")
                    }
                }
            )
        }
    }

    fun generateDramaEpisode(isNextEpisode: Boolean) {
        if (!localControlState.value.isDemoMode && !repository.hasGeminiApiKey) {
            localControlState.update {
                it.copy(
                    isLoading = false,
                    showApiKeyDialog = true,
                    savedCustomApiKey = repository.getUserSavedGeminiApiKey(),
                    errorMessage = "GEMINI_API_KEY belum tersedia. Tempelkan Gemini API Key Anda untuk membuat episode drama."
                )
            }
            return
        }
        val niche = prefs.getEffectiveNiche()
        val currentProfile = localControlState.value.dramaSeriesProfile
        val currentScript = uiState.value.script
        val currentScenes = currentScript?.scenes?.ifEmpty { uiState.value.scenes } ?: uiState.value.scenes
        if (isNextEpisode && currentProfile.seriesTitle.isBlank() && currentProfile.characterBible.isBlank()) {
            localControlState.update {
                it.copy(errorMessage = "Buat atau isi Judul Serial Episode 1 terlebih dahulu sebelum lanjut episode berikutnya.")
            }
            return
        }
        if (isNextEpisode) {
            val scene6 = currentScenes.lastOrNull()
            val currentEpNum = currentProfile.episodeNumber.coerceAtLeast(1)
            val cliffhangerFromScript = currentScript?.cliffhangerSummary?.takeIf { it.isNotBlank() }
                ?: scene6?.let { sc ->
                    val line = sc.dialogAktor.ifBlank { sc.narasiVo.ifBlank { sc.voiceOverLine } }
                    val action = sc.visualPrompt.take(180)
                    val globalSceneLabel = "Adegan ${resolveGlobalSceneNumber(sc.sceneIndex, currentEpNum, true)}"
                    if (line.isNotBlank()) "$globalSceneLabel: $line ($action)" else action
                }?.takeIf { it.isNotBlank() }
                ?: currentProfile.lastCliffhangerSummary
            val lockedBible = currentProfile.characterBible.ifBlank {
                currentScript?.masterVisualAnchor.orEmpty()
            }
            val lockedProfile = currentProfile.copy(
                characterBible = lockedBible,
                lastCliffhangerSummary = cliffhangerFromScript
            )
            prefs.dramaSeriesProfile = lockedProfile
            localControlState.update { it.copy(dramaSeriesProfile = lockedProfile) }
        }
        val customIdea = if (isNextEpisode) "" else localControlState.value.dramaStoryIdeaInput.trim()
        activeProductionJob?.cancel()
        activeProductionJob = viewModelScope.launch {
            val thisJob = currentCoroutineContext()[Job]
            try {
                if (!isNextEpisode) {
                    prefs.resetDramaStoryToEpisode1()
                }
                withContext(Dispatchers.IO) {
                    videoManager.resetProductionFiles()
                }
                refreshLocalVideos()
                prefs.contentGoal = ContentGoal.DRAMA_SERIES
                prefs.selectedMode = "Drama Series"
                prefs.selectedSceneCount = 6
                prefs.sceneDurationSeconds = 10
                prefs.isGlobalVoEnabled = false
                val includeExtras = prefs.dramaSeriesProfile.includeBackgroundExtras
                localControlState.update {
                    it.copy(
                        contentGoal = ContentGoal.DRAMA_SERIES,
                        selectedMode = "Drama Series",
                        selectedSceneCount = 6,
                        sceneDurationSeconds = 10,
                        isGlobalVoEnabled = false,
                        activeProjectId = prefs.activeProjectId,
                        savedProjects = prefs.listSavedDramaProjects(),
                        dramaSeriesProfile = if (isNextEpisode) it.dramaSeriesProfile else DramaSeriesProfile(includeBackgroundExtras = includeExtras),
                        masterStoryBlueprint = if (isNextEpisode) it.masterStoryBlueprint else null,
                        lastFrameUri = null,
                        referenceFrameFile = null,
                        isLoading = true,
                        loadingMessage = if (isNextEpisode) {
                            "Merancang Episode ${currentProfile.episodeNumber + 1} melanjutkan cliffhanger (6 Adegan × 10 Detik = 60s)..."
                        } else {
                            "Membuat Judul Serial, Tokoh Baru & Naskah Episode 1 (6 Adegan × 10 Detik = 60s)..."
                        },
                        errorMessage = null
                    )
                }
                withContext(Dispatchers.IO) {
                    videoManager.resetProductionFiles(includeFinalOutputs = false)
                }
                refreshLocalVideos()
                val result = repository.generateDramaSeriesAndDraftEpisode(
                    niche = niche,
                    isNextEpisode = isNextEpisode,
                    trendingTopics = emptyList(),
                    customIdeaInput = customIdea,
                    useProfileEpisodeAsTarget = false
                )
                if (!isActive) return@launch
                result.fold(
                    onSuccess = { (finalProfile, projectEntity) ->
                        val generatedScript = JsonMapper.jsonToScript(projectEntity.scriptJson)
                        val sceneCount = generatedScript?.scenes?.size ?: 0
                        if (sceneCount < 6) {
                            localControlState.update {
                                it.copy(
                                    isLoading = false,
                                    errorMessage = "Data 6 adegan drama belum diterima lengkap ($sceneCount/6). Tetap di Konsep — silakan generate ulang."
                                )
                            }
                            return@fold
                        }
                        localControlState.update {
                            it.copy(
                                dramaSeriesProfile = finalProfile,
                                masterStoryBlueprint = prefs.masterStoryBlueprint,
                                activeProjectId = prefs.activeProjectId,
                                savedProjects = prefs.listSavedDramaProjects(),
                                dramaStoryIdeaInput = "",
                                isLoading = false,
                                manualStepOverride = WorkflowStep.NASKAH,
                                errorMessage = null,
                                statusBanner = "${finalProfile.seriesTitle} — Episode ${finalProfile.episodeNumber} (Adegan ${resolveGlobalSceneNumber(1, finalProfile.episodeNumber, true)}–${resolveGlobalSceneNumber(6, finalProfile.episodeNumber, true)}) siap dicek di Langkah 3!"
                            )
                        }
                        refreshLocalVideos()
                    },
                    onFailure = { err ->
                        val msg = formatUserErrorMessage(err.message, "Gagal membuat naskah Drama Series.")
                        val isKeyMissing = msg.contains("GEMINI_API_KEY", ignoreCase = true)
                        localControlState.update {
                            it.copy(
                                isLoading = false,
                                showApiKeyDialog = isKeyMissing,
                                savedCustomApiKey = if (isKeyMissing) repository.getUserSavedGeminiApiKey() else it.savedCustomApiKey,
                                errorMessage = msg
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                val msg = formatUserErrorMessage(e.message, "Gagal membuat naskah Drama Series.")
                localControlState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = msg
                    )
                }
            } finally {
                if (activeProductionJob == thisJob) {
                    localControlState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    fun selectAudienceTarget(target: AudienceTarget) {
        prefs.audienceTarget = target
        localControlState.update {
            it.copy(
                audienceTarget = target,
                statusBanner = if (target == AudienceTarget.GLOBAL_ENGLISH) {
                    "Mode Target Global aktif: riset Google Trends US & seluruh naskah, VO, serta caption 100% Bahasa Inggris."
                } else {
                    "Mode Target Indonesia aktif: riset Google Trends ID & seluruh naskah, VO, serta caption Bahasa Indonesia."
                }
            )
        }
        refreshTrendingTopics(target)
    }

    fun selectSceneCount(count: Int) {
        if (localControlState.value.contentGoal == ContentGoal.DRAMA_SERIES) {
            localControlState.update {
                it.copy(selectedSceneCount = 6, statusBanner = "Mode Drama Series terkunci di 6 Adegan × 10 Detik = 60 Detik.")
            }
            return
        }
        prefs.selectedSceneCount = count
        val safeCount = prefs.selectedSceneCount
        localControlState.update {
            it.copy(
                selectedSceneCount = safeCount,
                statusBanner = "Durasi diatur ke $safeCount Scene (${safeCount * 5} detik total)."
            )
        }
    }

    fun selectVoiceOption(voice: GeminiVoiceOption) {
        prefs.selectedVoiceOption = voice
        localControlState.update {
            it.copy(
                selectedVoiceOption = voice,
                statusBanner = "Suara VO Gemini dipilih: ${voice.label}."
            )
        }
    }

    fun toggleTrendsFilterByNiche(enabled: Boolean) {
        localControlState.update { it.copy(trendsFilterByNiche = enabled) }
    }

    fun refreshTrendingTopics(targetOverride: AudienceTarget? = null) {
        val target = targetOverride ?: localControlState.value.audienceTarget
        viewModelScope.launch {
            try {
                localControlState.update { it.copy(isLoadingTrends = true, trendsError = null) }
                val result = repository.fetchTrendingTopics(target)
                result.fold(
                    onSuccess = { topics ->
                        localControlState.update {
                            it.copy(
                                trendingTopics = topics,
                                isLoadingTrends = false,
                                trendsError = null
                            )
                        }
                    },
                    onFailure = { err ->
                        localControlState.update {
                            it.copy(
                                isLoadingTrends = false,
                                trendsError = err.message ?: "Gagal mengambil Google Trends RSS."
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                localControlState.update {
                    it.copy(
                        isLoadingTrends = false,
                        trendsError = e.message ?: "Gagal mengambil Google Trends RSS."
                    )
                }
            } finally {
                localControlState.update { it.copy(isLoadingTrends = false) }
            }
        }
    }

    fun selectContentGoal(goal: ContentGoal) {
        val previousGoal = localControlState.value.contentGoal
        if (previousGoal != goal) {
            activeProductionJob?.cancel()
            activeProductionJob = null
        }
        prefs.contentGoal = goal
        if (goal == ContentGoal.DRAMA_SERIES) {
            val defaultGenre = if (!prefs.hasStoredGenre() || localControlState.value.selectedGenre.label.isBlank()) {
                StoryGenre.DRAMA_ID
            } else {
                localControlState.value.selectedGenre
            }
            prefs.selectedMode = "Drama Series"
            prefs.selectedSceneCount = 6
            prefs.sceneDurationSeconds = 10
            prefs.isGlobalVoEnabled = false
            prefs.selectedGenre = defaultGenre
            localControlState.update {
                it.copy(
                    contentGoal = goal,
                    selectedMode = "Drama Series",
                    selectedSceneCount = 6,
                    sceneDurationSeconds = 10,
                    isGlobalVoEnabled = false,
                    selectedGenre = defaultGenre,
                    isLoading = false,
                    loadingMessage = "",
                    errorMessage = null,
                    trendsError = null,
                    statusBanner = "Mode Drama Series aktif: 6 Adegan × 10 Detik (60s), dialog langsung aktif & VO global dimatikan."
                )
            }
        } else {
            val safeCount = prefs.selectedSceneCount
            prefs.selectedMode = goal.label
            prefs.sceneDurationSeconds = 5
            prefs.isGlobalVoEnabled = true
            localControlState.update {
                it.copy(
                    contentGoal = goal,
                    selectedMode = goal.label,
                    selectedSceneCount = safeCount,
                    sceneDurationSeconds = 5,
                    isGlobalVoEnabled = true,
                    isLoading = false,
                    loadingMessage = "",
                    errorMessage = null,
                    trendsError = null,
                    statusBanner = "${goal.label} aktif: ${safeCount} Scene × 5s (${safeCount * 5}s) & Voice-Over Gemini aktif."
                )
            }
        }
    }

    fun updateSalesProductName(value: String) {
        prefs.salesProductName = value
        localControlState.update { it.copy(salesProductName = value) }
    }

    fun updateSalesBenefitPromo(value: String) {
        prefs.salesMainBenefitPromo = value
        localControlState.update { it.copy(salesMainBenefitPromo = value) }
    }

    fun updateSalesTargetProblem(value: String) {
        prefs.salesTargetProblem = value
        localControlState.update { it.copy(salesTargetProblem = value) }
    }

    fun selectNichePreset(preset: NichePreset) {
        prefs.selectedNichePreset = preset.label
        localControlState.update { it.copy(selectedNichePreset = preset.label) }
    }

    fun updateCustomNiche(value: String) {
        prefs.customNicheText = value
        localControlState.update { it.copy(customNicheText = value) }
    }

    fun openApiKeyDialog() {
        localControlState.update {
            it.copy(
                showApiKeyDialog = true,
                savedCustomApiKey = repository.getUserSavedGeminiApiKey()
            )
        }
    }

    fun dismissApiKeyDialog() {
        localControlState.update { it.copy(showApiKeyDialog = false) }
    }

    fun saveGeminiApiKey(rawKey: String) {
        val cleaned = rawKey.trim().replace("\"", "")
        if (cleaned.isBlank()) {
            localControlState.update {
                it.copy(errorMessage = "Gemini API Key tidak boleh kosong.")
            }
            return
        }
        repository.saveGeminiApiKey(cleaned)
        prefs.isDemoMode = false
        localControlState.update {
            it.copy(
                isDemoMode = false,
                showApiKeyDialog = false,
                savedCustomApiKey = cleaned,
                errorMessage = null,
                statusBanner = "Gemini API Key tersimpan permanen di perangkat! Mode Live AI aktif."
            )
        }
    }

    fun clearSavedGeminiApiKey() {
        repository.clearSavedGeminiApiKey()
        val hasBuiltIn = repository.hasGeminiApiKey
        if (!hasBuiltIn) {
            prefs.isDemoMode = true
        }
        localControlState.update {
            it.copy(
                savedCustomApiKey = "",
                isDemoMode = prefs.isDemoMode || !hasBuiltIn,
                statusBanner = if (hasBuiltIn) {
                    "Kunci kustom dihapus; kembali memakai BuildConfig bawaan."
                } else {
                    "Kunci tersimpan dihapus. Masukkan API Key baru atau gunakan Mode Demo."
                }
            )
        }
    }

    fun toggleDemoMode(enabled: Boolean) {
        if (!enabled && !repository.hasGeminiApiKey) {
            localControlState.update {
                it.copy(
                    isDemoMode = true,
                    showApiKeyDialog = true,
                    savedCustomApiKey = repository.getUserSavedGeminiApiKey(),
                    errorMessage = "GEMINI_API_KEY belum tersedia. Masukkan Gemini API Key untuk mengaktifkan Live AI."
                )
            }
            return
        }
        prefs.isDemoMode = enabled
        localControlState.update {
            it.copy(
                isDemoMode = enabled,
                errorMessage = null,
                statusBanner = if (enabled) {
                    "Mode Demo aktif: seluruh 8 langkah bisa diuji instan tanpa kuota API."
                } else {
                    "Mode Gemini Live aktif."
                }
            )
        }
    }

    fun toggleAutoSelectBestIdea(enabled: Boolean) {
        prefs.autoSelectBestIdea = enabled
        localControlState.update {
            it.copy(
                autoSelectBestIdea = enabled,
                statusBanner = if (enabled) {
                    "Auto-Pilih Ide aktif: Ide #1 otomatis dipilih & ditulis naskahnya hingga Langkah 4."
                } else {
                    "Auto-Pilih Ide dimatikan: siklus berhenti di Langkah 2 untuk pilih ide manual."
                }
            )
        }
    }

    fun selectWorkflowStep(step: WorkflowStep) {
        localControlState.update { it.copy(manualStepOverride = step, errorMessage = null) }
    }

    fun clearMessages() {
        localControlState.update { it.copy(errorMessage = null, statusBanner = null) }
    }

    private fun formatUserErrorMessage(raw: String?, fallback: String): String {
        val text = raw?.trim().orEmpty()
        if (text.isBlank()) return fallback
        if (text.contains("429") ||
            text.contains("RESOURCE_EXHAUSTED", ignoreCase = true) ||
            text.contains("quota", ignoreCase = true) ||
            text.contains("rate limit", ignoreCase = true)
        ) {
            return if (text.contains("Kuota Gemini API", ignoreCase = true)) {
                text
            } else {
                "Kuota Gemini API penuh (Error 429: terlalu banyak permintaan). Tunggu 30–60 detik lalu coba lagi, atau aktifkan Mode Demo."
            }
        }
        return text
    }

    fun startDailyCycle() {
        if (!localControlState.value.isDemoMode && !repository.hasGeminiApiKey) {
            localControlState.update {
                it.copy(
                    isLoading = false,
                    showApiKeyDialog = true,
                    savedCustomApiKey = repository.getUserSavedGeminiApiKey(),
                    errorMessage = "GEMINI_API_KEY belum tersedia. Masukkan Gemini API Key terlebih dahulu."
                )
            }
            return
        }
        val niche = prefs.getEffectiveNiche()
        val audience = localControlState.value.audienceTarget
        val isAutoMode = localControlState.value.autoSelectBestIdea
        activeProductionJob?.cancel()
        activeProductionJob = viewModelScope.launch {
            val thisJob = currentCoroutineContext()[Job]
            try {
                withContext(Dispatchers.IO) {
                    videoManager.resetProductionFiles()
                }
                refreshLocalVideos()
                localControlState.update {
                    it.copy(
                        lastFrameUri = null,
                        referenceFrameFile = null,
                        isLoading = true,
                        loadingMessage = "Tahap 1/3 (Konsep): Menyiapkan parameter niche \"$niche\"...",
                        errorMessage = null,
                        manualStepOverride = null
                    )
                }

                // Jeda berurutan 3 detik: Konsep -> Tren (anti-limit 429)
                if (!localControlState.value.isDemoMode) {
                    delay(3_000L)
                }
                if (!isActive) return@launch

                localControlState.update {
                    it.copy(
                        loadingMessage = "Tahap 2/3 (Tren): Mengambil Google Trends ${audience.geo} & meriset 5 konsep ($niche)..."
                    )
                }

                var trends = localControlState.value.trendingTopics
                if (trends.isEmpty()) {
                    val trendsRes = repository.fetchTrendingTopics(audience)
                    trends = trendsRes.getOrDefault(emptyList())
                    if (trends.isNotEmpty()) {
                        localControlState.update { it.copy(trendingTopics = trends, trendsError = null) }
                    }
                }

                val result = repository.startDailyCycle(niche, trends)
                if (!isActive) return@launch
                result.fold(
                    onSuccess = { project ->
                        val ideas = JsonMapper.jsonToIdeas(project.ideasJson)
                        if (isAutoMode && ideas.isNotEmpty()) {
                            val bestIdea = ideas.first()
                            localControlState.update {
                                it.copy(
                                    isLoading = true,
                                    loadingMessage = "Tren & 5 konsep siap! Jeda 3 detik sebelum menyusun naskah...",
                                    manualStepOverride = WorkflowStep.PILIH_IDE,
                                    statusBanner = "5 ide video berbasis tren siap. Menunggu jeda 3 detik (anti-limit) sebelum menyusun naskah..."
                                )
                            }
                            if (!localControlState.value.isDemoMode) {
                                delay(3_000L)
                            }
                            if (!isActive) return@launch

                            localControlState.update {
                                it.copy(
                                    isLoading = true,
                                    loadingMessage = "Tahap 3/3 (Naskah): Menyusun naskah ${localControlState.value.selectedSceneCount} Scene dengan gemini-3.5-flash-lite..."
                                )
                            }
                            val scriptResult = repository.selectIdeaAndDraftScript(
                                project = project,
                                idea = bestIdea,
                                trendingTopics = trends
                            )
                            if (!isActive) return@launch
                            scriptResult.fold(
                                onSuccess = {
                                    localControlState.update {
                                        it.copy(
                                            isLoading = false,
                                            manualStepOverride = WorkflowStep.CEK_NASKAH,
                                            statusBanner = "Ide #1 dipilih otomatis & naskah ${localControlState.value.selectedSceneCount} Scene selesai diperiksa AI. Menunggu persetujuanmu di Langkah 4."
                                        )
                                    }
                                },
                                onFailure = { err ->
                                    val msg = formatUserErrorMessage(
                                        err.message,
                                        "Gagal menulis naskah otomatis. Silakan coba lagi beberapa saat."
                                    )
                                    val isKeyMissing = msg.contains("GEMINI_API_KEY", ignoreCase = true)
                                    localControlState.update {
                                        it.copy(
                                            isLoading = false,
                                            showApiKeyDialog = isKeyMissing,
                                            savedCustomApiKey = if (isKeyMissing) repository.getUserSavedGeminiApiKey() else it.savedCustomApiKey,
                                            manualStepOverride = WorkflowStep.PILIH_IDE,
                                            errorMessage = msg
                                        )
                                    }
                                }
                            )
                        } else {
                            localControlState.update {
                                it.copy(
                                    isLoading = false,
                                    manualStepOverride = WorkflowStep.PILIH_IDE,
                                    statusBanner = "5 ide video baru siap dipilih di Langkah 2!"
                                )
                            }
                        }
                    },
                    onFailure = { err ->
                        val msg = formatUserErrorMessage(
                            err.message,
                            "Gagal meriset ide konten. Aktifkan Mode Demo untuk uji instan."
                        )
                        val isKeyMissing = msg.contains("GEMINI_API_KEY", ignoreCase = true)
                        localControlState.update {
                            it.copy(
                                isLoading = false,
                                showApiKeyDialog = isKeyMissing,
                                savedCustomApiKey = if (isKeyMissing) repository.getUserSavedGeminiApiKey() else it.savedCustomApiKey,
                                errorMessage = msg
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                localControlState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = formatUserErrorMessage(e.message, "Gagal membuat ide konten.")
                    )
                }
            } finally {
                if (activeProductionJob == thisJob) {
                    localControlState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    fun selectIdea(idea: VideoIdea) {
        if (!localControlState.value.isDemoMode && !repository.hasGeminiApiKey) {
            localControlState.update {
                it.copy(
                    isLoading = false,
                    showApiKeyDialog = true,
                    savedCustomApiKey = repository.getUserSavedGeminiApiKey(),
                    errorMessage = "GEMINI_API_KEY belum tersedia. Masukkan Gemini API Key terlebih dahulu."
                )
            }
            return
        }
        val project = uiState.value.currentProject ?: return
        val scCount = localControlState.value.selectedSceneCount
        val trends = localControlState.value.trendingTopics
        activeProductionJob?.cancel()
        activeProductionJob = viewModelScope.launch {
            val thisJob = currentCoroutineContext()[Job]
            try {
                localControlState.update {
                    it.copy(
                        isLoading = true,
                        loadingMessage = "Menyiapkan antrean Naskah (jeda 3 detik anti-limit 429)...",
                        errorMessage = null
                    )
                }
                if (!localControlState.value.isDemoMode) {
                    delay(3_000L)
                }
                if (!isActive) return@launch
                localControlState.update {
                    it.copy(
                        isLoading = true,
                        loadingMessage = "Menulis naskah ${scCount * 5} detik ($scCount Scene × 5 detik) dengan gemini-3.5-flash-lite..."
                    )
                }
                val result = repository.selectIdeaAndDraftScript(
                    project = project,
                    idea = idea,
                    trendingTopics = trends
                )
                if (!isActive) return@launch
                result.fold(
                    onSuccess = {
                        localControlState.update {
                            it.copy(
                                isLoading = false,
                                manualStepOverride = WorkflowStep.CEK_NASKAH,
                                statusBanner = "Naskah selesai diperiksa AI. Menunggu persetujuanmu di Langkah 4."
                            )
                        }
                    },
                    onFailure = { err ->
                        val msg = formatUserErrorMessage(err.message, "Gagal menulis naskah.")
                        val isKeyMissing = msg.contains("GEMINI_API_KEY", ignoreCase = true)
                        localControlState.update {
                            it.copy(
                                isLoading = false,
                                showApiKeyDialog = isKeyMissing,
                                savedCustomApiKey = if (isKeyMissing) repository.getUserSavedGeminiApiKey() else it.savedCustomApiKey,
                                errorMessage = msg
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                localControlState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = formatUserErrorMessage(e.message, "Gagal menulis naskah.")
                    )
                }
            } finally {
                if (activeProductionJob == thisJob) {
                    localControlState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    suspend fun regenerateScriptLive(revisionNote: String): Result<Unit> {
        if (!localControlState.value.isDemoMode && !repository.hasGeminiApiKey) {
            val msg = "GEMINI_API_KEY belum tersedia. Masukkan Gemini API Key terlebih dahulu."
            localControlState.update {
                it.copy(
                    isLoading = false,
                    showApiKeyDialog = true,
                    savedCustomApiKey = repository.getUserSavedGeminiApiKey(),
                    errorMessage = msg
                )
            }
            return Result.failure(IllegalStateException(msg))
        }
        val project = uiState.value.currentProject
            ?: return Result.failure(IllegalStateException("Proyek belum tersedia untuk direvisi."))
        val idea = uiState.value.selectedIdea
            ?: uiState.value.ideas.firstOrNull()
            ?: return Result.failure(IllegalStateException("Konsep cerita belum dipilih."))
        val trends = localControlState.value.trendingTopics
        val prevScript = uiState.value.script
        val prevScenes = prevScript?.scenes?.ifEmpty { uiState.value.scenes } ?: uiState.value.scenes
        val prevProfile = localControlState.value.dramaSeriesProfile

        val previousScriptSummary = buildString {
            if (prevProfile.seriesTitle.isNotBlank()) append("Series Title: ${prevProfile.seriesTitle}\n")
            if (prevProfile.castMembers.isNotEmpty()) append("Character Names: ${prevProfile.castMembers.joinToString(", ")}\n")
            if (prevProfile.mainLocation.isNotBlank()) append("Location: ${prevProfile.mainLocation}\n")
            append("Idea Title: ${idea.title}\n")
            if (prevScript != null) {
                if (prevScript.masterVisualAnchor.isNotBlank()) append("Anchor: ${prevScript.masterVisualAnchor}\n")
                if (prevScript.hook.isNotBlank()) append("Hook: ${prevScript.hook}\n")
                if (prevScript.cliffhangerSummary.isNotBlank()) append("Cliffhanger: ${prevScript.cliffhangerSummary}\n")
            }
            prevScenes.forEach { sc ->
                val cast = sc.castInScene.joinToString(", ")
                val line = sc.dialogAktor.ifBlank { sc.narasiVo.ifBlank { sc.voiceOverLine } }
                append("Scene ${sc.sceneIndex} [$cast]: $line\n")
            }
        }.trim().take(1800)

        activeProductionJob?.cancel()
        activeProductionJob = null
        return try {
            val clearedProject = repository.clearActiveProjectScriptAndScenes(project)
            if (localControlState.value.contentGoal == ContentGoal.DRAMA_SERIES) {
                prefs.clearActiveEpisodeScriptCache()
            }
            val requestId = UUID.randomUUID().toString()
            val timestamp = System.currentTimeMillis()
            val isDrama = localControlState.value.contentGoal == ContentGoal.DRAMA_SERIES
            localControlState.update {
                it.copy(
                    dramaSeriesProfile = prefs.dramaSeriesProfile,
                    isLoading = true,
                    loadingMessage = "Merombak total cerita, tokoh (${it.selectedGenre.label}) & dialog baru via Gemini Live...",
                    errorMessage = null,
                    statusBanner = null
                )
            }
            val result = repository.selectIdeaAndDraftScript(
                project = clearedProject,
                idea = idea,
                trendingTopics = if (isDrama) emptyList() else trends,
                revisionNote = revisionNote,
                previousScriptSummary = previousScriptSummary,
                isFreshRevision = true,
                requestId = requestId,
                timestamp = timestamp,
                temperature = if (isDrama) 1.15 else 1.25
            )
            result.fold(
                onSuccess = {
                    localControlState.update {
                        it.copy(
                            dramaSeriesProfile = prefs.dramaSeriesProfile,
                            isLoading = false,
                            manualStepOverride = WorkflowStep.CEK_NASKAH,
                            errorMessage = null,
                            statusBanner = "Naskah 100% baru (${it.selectedGenre.label}) selesai digenerate secara live!"
                        )
                    }
                    Result.success(Unit)
                },
                onFailure = { err ->
                    val msg = formatUserErrorMessage(
                        err.message,
                        "Gagal menghubungi Gemini API saat merevisi naskah."
                    )
                    val isKeyMissing = msg.contains("GEMINI_API_KEY", ignoreCase = true)
                    localControlState.update {
                        it.copy(
                            isLoading = false,
                            showApiKeyDialog = isKeyMissing,
                            savedCustomApiKey = if (isKeyMissing) repository.getUserSavedGeminiApiKey() else it.savedCustomApiKey,
                            manualStepOverride = WorkflowStep.CEK_NASKAH,
                            errorMessage = msg
                        )
                    }
                    Result.failure(err)
                }
            )
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            val msg = formatUserErrorMessage(
                e.message,
                "Gagal menghubungi Gemini API saat merevisi naskah."
            )
            localControlState.update {
                it.copy(
                    isLoading = false,
                    manualStepOverride = WorkflowStep.CEK_NASKAH,
                    errorMessage = msg
                )
            }
            Result.failure(e)
        } finally {
            localControlState.update { it.copy(isLoading = false) }
        }
    }

    fun regenerateScript(revisionNote: String) {
        activeProductionJob?.cancel()
        activeProductionJob = viewModelScope.launch {
            regenerateScriptLive(revisionNote)
        }
    }

    fun updateScriptScene(sceneIndex: Int, voiceOverLine: String, visualPrompt: String) {
        val project = uiState.value.currentProject ?: return
        val currentScript = uiState.value.script ?: return
        if (currentScript.scenes.isEmpty()) return

        val updatedScenes = currentScript.scenes.map { sc ->
            if (sc.sceneIndex == sceneIndex) {
                sc.copy(voiceOverLine = voiceOverLine, narasiVo = voiceOverLine, visualPrompt = visualPrompt)
            } else {
                sc
            }
        }
        val updatedScript = currentScript.copy(
            hook = updatedScenes.firstOrNull()?.voiceOverLine ?: currentScript.hook,
            body = updatedScenes.drop(1).dropLast(1).joinToString(" ") { it.voiceOverLine },
            cta = updatedScenes.lastOrNull()?.voiceOverLine ?: currentScript.cta,
            scenes = updatedScenes
        )

        viewModelScope.launch {
            repository.updateScriptInProject(project, updatedScript)
        }
    }

    fun updateDramaScriptScene(
        sceneIndex: Int,
        dialogAktor: String,
        narasiVo: String,
        voEnabled: Boolean,
        visualPrompt: String
    ) {
        val project = uiState.value.currentProject ?: return
        val currentScript = uiState.value.script ?: return
        if (currentScript.scenes.isEmpty()) return

        val dramaProfile = localControlState.value.dramaSeriesProfile
        val audience = localControlState.value.audienceTarget
        val aspectOption = AspectRatioOption.fromCode(localControlState.value.selectedAspectRatio)
        val genre = localControlState.value.selectedGenre

        val updatedScenes = currentScript.scenes.map { sc ->
            if (sc.sceneIndex == sceneIndex) {
                val nextVp = if (dialogAktor != sc.dialogAktor || voEnabled != sc.voEnabled) {
                    repository.geminiService.buildDramaCinematicVisualPrompt(
                        rawActionPrompt = visualPrompt,
                        dramaProfile = dramaProfile,
                        castInScene = sc.castInScene,
                        backgroundExtras = sc.backgroundExtras,
                        dialogAktor = dialogAktor,
                        sceneIndex = sceneIndex,
                        audienceTarget = audience,
                        aspectRatio = aspectOption,
                        storyGenre = genre,
                        voEnabled = voEnabled
                    )
                } else {
                    visualPrompt
                }
                val displayVo = if (voEnabled && narasiVo.isNotBlank()) narasiVo else dialogAktor
                sc.copy(
                    dialogAktor = dialogAktor,
                    narasiVo = narasiVo,
                    voEnabled = voEnabled,
                    voiceOverLine = displayVo,
                    visualPrompt = nextVp
                )
            } else {
                sc
            }
        }
        val updatedScript = currentScript.copy(
            hook = updatedScenes.firstOrNull()?.let { it.dialogAktor.ifBlank { it.voiceOverLine } } ?: currentScript.hook,
            body = updatedScenes.drop(1).dropLast(1).joinToString(" ") { it.dialogAktor.ifBlank { it.voiceOverLine } },
            cta = updatedScenes.lastOrNull()?.let { it.dialogAktor.ifBlank { it.voiceOverLine } } ?: currentScript.cta,
            scenes = updatedScenes
        )

        viewModelScope.launch {
            repository.updateScriptInProject(project, updatedScript)
        }
    }

    fun copyPromptToClipboard(label: String, promptText: String) {
        val copied = videoManager.copyToClipboard(promptText)
        localControlState.update {
            it.copy(
                statusBanner = if (copied) {
                    "$label berhasil disalin ke Clipboard HP!"
                } else {
                    "Gagal menyalin $label ke Clipboard."
                }
            )
        }
    }

    fun approveScript() {
        val project = uiState.value.currentProject ?: return
        val idea = uiState.value.selectedIdea ?: return
        val script = uiState.value.script ?: return
        val isDrama = localControlState.value.contentGoal == ContentGoal.DRAMA_SERIES
        val scCount = if (isDrama) 6 else (script.scenes.size.takeIf { it > 0 } ?: localControlState.value.selectedSceneCount)
        val perSceneSec = if (isDrama) 10 else (script.scenes.firstOrNull()?.durationSec?.coerceAtLeast(5) ?: 5)
        val totalDurationSec = scCount * perSceneSec
        val aspectCode = localControlState.value.selectedAspectRatio
        activeProductionJob?.cancel()
        activeProductionJob = viewModelScope.launch {
            val thisJob = currentCoroutineContext()[Job]
            try {
                withContext(Dispatchers.IO) {
                    videoManager.resetProductionFiles()
                }
                repository.resetProjectClips(project.id)
                refreshLocalVideos()
                localControlState.update {
                    it.copy(
                        lastFrameUri = null,
                        referenceFrameFile = null,
                        isLoading = true,
                        loadingMessage = "Menyiapkan $scCount prompt video $aspectCode ($perSceneSec detik/scene = $totalDurationSec detik), VO & .SRT...",
                        errorMessage = null
                    )
                }
                val result = repository.approveScriptAndGenerateProduction(project, idea, script)
                if (!isActive) return@launch
                result.fold(
                    onSuccess = {
                        localControlState.update {
                            it.copy(
                                dramaSeriesProfile = prefs.dramaSeriesProfile,
                                isLoading = false,
                                manualStepOverride = WorkflowStep.PRODUKSI,
                                autoStartProduction = true,
                                isMetaAiFullScreen = true,
                                statusBanner = "Naskah disetujui! Membuka Meta AI Studio & menyiapkan auto-prompt $scCount Scene ($aspectCode) otomatis..."
                            )
                        }
                    },
                    onFailure = { err ->
                        localControlState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = err.message ?: "Gagal menyiapkan paket produksi."
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                localControlState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Gagal menyiapkan paket produksi."
                    )
                }
            } finally {
                if (activeProductionJob == thisJob) {
                    localControlState.update { it.copy(isLoading = false) }
                }
            }
        }
    }

    fun importScriptFromTxt(rawText: String, onResult: ((Boolean, Int, String?) -> Unit)? = null) {
        viewModelScope.launch {
            try {
                localControlState.update {
                    it.copy(
                        isLoading = true,
                        loadingMessage = "Memproses dan memuat adegan dari file .txt...",
                        errorMessage = null
                    )
                }
                val parsed = com.karyaflow.ai.util.TxtScriptParser.parseTxtToScenes(rawText)
                val scenes = parsed.scenes
                val script = parsed.script
                val profile = parsed.dramaProfile

                val project = repository.getOrCreateActiveProject()
                repository.importScenesAndScript(project, scenes, script, profile)
                refreshLocalVideos()

                val isDrama = scenes.any { it.durationSec == 10 || it.visualPrompt.contains("vertical cinematic drama", ignoreCase = true) } ||
                    localControlState.value.contentGoal == ContentGoal.DRAMA_SERIES
                val finalGoal = if (isDrama) ContentGoal.DRAMA_SERIES else localControlState.value.contentGoal
                val resolvedProfile = profile ?: localControlState.value.dramaSeriesProfile

                localControlState.update {
                    it.copy(
                        isLoading = false,
                        contentGoal = finalGoal,
                        selectedSceneCount = scenes.size,
                        dramaSeriesProfile = resolvedProfile,
                        manualStepOverride = WorkflowStep.PRODUKSI,
                        statusBanner = "Berhasil memuat ${scenes.size} adegan dari file .txt — Siap dijalankan di Meta AI"
                    )
                }
                onResult?.invoke(true, scenes.size, null)
            } catch (e: Exception) {
                val errorMsg = e.message ?: "Gagal memproses file .txt"
                localControlState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = errorMsg
                    )
                }
                onResult?.invoke(false, 0, errorMsg)
            }
        }
    }

    fun setMetaAiFullScreen(fullScreen: Boolean) {
        localControlState.update { it.copy(isMetaAiFullScreen = fullScreen) }
    }

    fun consumeAutoStartProduction() {
        localControlState.update { it.copy(autoStartProduction = false) }
    }

    fun setAutoPromptRunning(running: Boolean) {
        localControlState.update { it.copy(autoPromptRunning = running) }
    }

    fun saveMetaAiLoginCredentials(email: String, password: String) {
        val trimmedEmail = email.trim()
        if (trimmedEmail.isBlank() || password.isBlank()) {
            localControlState.update {
                it.copy(errorMessage = "Isi Email / Username dan Password terlebih dahulu sebelum menyimpan di HP.")
            }
            return
        }
        prefs.saveMetaAiLoginCredentials(trimmedEmail, password)
        localControlState.update {
            it.copy(
                metaAiLoginEmail = trimmedEmail,
                metaAiLoginPassword = password,
                errorMessage = null,
                statusBanner = "Akun Auto-Login Meta AI tersimpan terenkripsi secara lokal di HP. Siap auto-fill saat halaman login Meta / FB / IG muncul."
            )
        }
    }

    fun clearMetaAiLoginCredentials() {
        prefs.clearMetaAiLoginCredentials()
        localControlState.update {
            it.copy(
                metaAiLoginEmail = "",
                metaAiLoginPassword = "",
                statusBanner = "Data akun Auto-Login Meta AI dihapus dari penyimpanan lokal HP."
            )
        }
    }

    fun setModelPhotoUri(uri: String) {
        prefs.modelPhotoUri = uri
        localControlState.update {
            it.copy(
                modelPhotoUri = uri,
                statusBanner = "Foto Model / Wajah disimpan. Akan disuntikkan otomatis ke Scene 1, 2, dan 6 di Meta AI."
            )
        }
    }

    fun clearModelPhoto() {
        prefs.modelPhotoUri = null
        localControlState.update {
            it.copy(
                modelPhotoUri = null,
                statusBanner = "Foto Model dihapus. AI akan memakai deskripsi karakter Indonesia fotorealistik."
            )
        }
    }

    fun addProductPhotoUris(newUris: List<String>) {
        if (newUris.isEmpty()) return
        val merged = (localControlState.value.productPhotoUris + newUris)
            .filter { it.isNotBlank() }
            .distinct()
            .take(3)
        prefs.productPhotoUris = merged
        localControlState.update {
            it.copy(
                productPhotoUris = merged,
                statusBanner = "${merged.size} Foto Produk Asli siap disuntikkan ke Scene 3, 4, 5 & 6 di Meta AI."
            )
        }
    }

    fun removeProductPhotoUri(uri: String) {
        val updated = localControlState.value.productPhotoUris.filterNot { it == uri }
        prefs.productPhotoUris = updated
        localControlState.update {
            it.copy(
                productPhotoUris = updated,
                statusBanner = if (updated.isEmpty()) {
                    "Semua foto produk dihapus."
                } else {
                    "Tersisa ${updated.size} Foto Produk Asli."
                }
            )
        }
    }

    fun clearAllProductPhotos() {
        prefs.productPhotoUris = emptyList()
        localControlState.update {
            it.copy(
                productPhotoUris = emptyList(),
                statusBanner = "Semua Foto Produk Asli dihapus."
            )
        }
    }

    fun handleMetaAiVideoReady(
        sceneIndex: Int,
        videoUrl: String,
        onFinished: ((Boolean, String?) -> Unit)? = null
    ) {
        val projectId = uiState.value.currentProject?.id ?: 0L
        val driveUri = if (prefs.autoDriveBackup) prefs.driveFolderUri else null
        val isDrama = localControlState.value.contentGoal == ContentGoal.DRAMA_SERIES
        val epNum = prefs.dramaSeriesProfile.episodeNumber.coerceAtLeast(1)
        val safeSlot = resolveEpisodeSlotIndex(sceneIndex, isDrama)
        val globalSceneNum = resolveGlobalSceneNumber(safeSlot, epNum, isDrama)
        val sceneDisplayLabel = if (isDrama) {
            "Adegan ${formatGlobalSceneNumber2(globalSceneNum)}"
        } else {
            "Scene $safeSlot"
        }

        val onClipSaved: (DownloadedClip) -> Unit = { downloadedClip ->
            viewModelScope.launch {
                try {
                    localControlState.update { state ->
                        val updatedSceneClips = (
                            state.scannedSceneClips.filterNot { it.sceneIndex == downloadedClip.sceneIndex } +
                                downloadedClip
                            ).sortedBy { it.sceneIndex }
                        state.copy(
                            isFinalClearedByReset = false,
                            scanStatusMessage = null,
                            scannedSceneClips = updatedSceneClips,
                            statusBanner = "$sceneDisplayLabel selesai & tersimpan: ${downloadedClip.fileName}"
                        )
                    }

                    if (projectId > 0L) {
                        repository.addDownloadedClip(projectId, downloadedClip)
                    }
                    refreshLocalVideos()

                    var frameUriStr: String? = null
                    var extractedScene1Ref: File? = null
                    val clipUri = runCatching { Uri.parse(downloadedClip.localUri) }.getOrNull()
                    val maxScenes = uiState.value.scenes.size.takeIf { it > 0 } ?: localControlState.value.selectedSceneCount
                    if (safeSlot == 1) {
                        extractedScene1Ref = withContext(Dispatchers.IO) {
                            videoManager.extractScene1ReferenceFrame(
                                clipUri = clipUri,
                                localPath = downloadedClip.localPath
                            )
                        }
                    }
                    if (safeSlot in 1 until maxScenes) {
                        val frameFile = withContext(Dispatchers.IO) {
                            videoManager.extractLastFrame(
                                sceneIndex = safeSlot,
                                fallbackUri = clipUri,
                                episodeNumber = epNum,
                                isDramaSeries = isDrama
                            )
                        }
                        if (frameFile != null) {
                            frameUriStr = videoManager.getLastFrameUri()?.toString()
                        }
                    }

                    localControlState.update { state ->
                        val updatedSceneClips = (
                            state.scannedSceneClips.filterNot { it.sceneIndex == downloadedClip.sceneIndex } +
                                downloadedClip
                            ).sortedBy { it.sceneIndex }
                        val refRangeLabel = if (isDrama) {
                            "Adegan ${formatGlobalSceneNumber2(resolveGlobalSceneNumber(2, epNum, true))}–${formatGlobalSceneNumber2(resolveGlobalSceneNumber(4, epNum, true))}"
                        } else {
                            "Scene 2–4"
                        }
                        state.copy(
                            isFinalClearedByReset = false,
                            scanStatusMessage = null,
                            scannedSceneClips = updatedSceneClips,
                            lastFrameUri = frameUriStr ?: state.lastFrameUri,
                            referenceFrameFile = extractedScene1Ref ?: state.referenceFrameFile,
                            statusBanner = buildString {
                                append("$sceneDisplayLabel tersimpan: ${downloadedClip.fileName}")
                                if (safeSlot == 1 && extractedScene1Ref != null) {
                                    append(" · Referensi Visual $sceneDisplayLabel siap untuk $refRangeLabel")
                                }
                                if (downloadedClip.driveBackedUp) append(" + Backup Google Drive")
                            }
                        )
                    }

                    onFinished?.invoke(true, null)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    val errMsg = e.message ?: "Gagal menyimpan klip $sceneDisplayLabel ke proyek."
                    localControlState.update {
                        it.copy(
                            errorMessage = errMsg,
                            autoPromptRunning = false
                        )
                    }
                    onFinished?.invoke(false, errMsg)
                }
            }
        }

        if (videoUrl.startsWith("file://", ignoreCase = true)) {
            viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                runCatching {
                    val localPath = Uri.parse(videoUrl).path.orEmpty()
                    val localFile = java.io.File(localPath)
                    require(localFile.exists() && localFile.length() > 10_000L) {
                        "File video Google Flow tidak ditemukan, kosong, atau belum selesai diunduh."
                    }
                    val fileUri = Uri.fromFile(localFile)
                    val backedUp = if (!driveUri.isNullOrBlank()) {
                        videoManager.copyUriToDocumentTree(
                            sourceUri = fileUri,
                            treeUriString = driveUri,
                            fileName = localFile.name
                        )
                    } else {
                        false
                    }
                    val clip = DownloadedClip(
                        sceneIndex = safeSlot,
                        fileName = localFile.name,
                        localUri = fileUri.toString(),
                        localPath = localFile.absolutePath,
                        driveBackedUp = backedUp
                    )
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        onClipSaved(clip)
                    }
                }.onFailure { err ->
                    val errMsg = err.message ?: "Gagal membaca file video Google Flow."
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                        localControlState.update {
                            it.copy(
                                errorMessage = errMsg,
                                autoPromptRunning = false
                            )
                        }
                        onFinished?.invoke(false, errMsg)
                    }
                }
            }
            return
        }

        if (videoUrl.startsWith("data:")) {
            viewModelScope.launch {
                val saveRes = videoManager.saveBase64SceneClip(
                    sceneIndex = safeSlot,
                    dataUrl = videoUrl,
                    driveTreeUri = driveUri,
                    episodeNumber = epNum,
                    isDramaSeries = isDrama,
                    onComplete = onClipSaved
                )
                saveRes.onFailure { err ->
                    val errMsg = err.message ?: "Gagal menyimpan blob video Meta AI."
                    localControlState.update {
                        it.copy(
                            errorMessage = errMsg,
                            autoPromptRunning = false
                        )
                    }
                    onFinished?.invoke(false, errMsg)
                }
            }
            return
        }

        val sceneDurationSec = if (isDrama) 10 else 5
        val enqueueResult = videoManager.enqueueMetaAiDownload(
            projectId = projectId,
            sceneIndex = safeSlot,
            videoUrl = videoUrl,
            driveTreeUri = driveUri,
            aspectRatioCode = localControlState.value.selectedAspectRatio,
            sceneDurationSec = sceneDurationSec,
            episodeNumber = epNum,
            isDramaSeries = isDrama,
            onComplete = onClipSaved,
            onFailure = { errMsg ->
                localControlState.update {
                    it.copy(
                        errorMessage = errMsg,
                        autoPromptRunning = false
                    )
                }
                onFinished?.invoke(false, errMsg)
            }
        )

        enqueueResult.onFailure { err ->
            val errMsg = err.message ?: "Gagal mengunduh klip Meta AI."
            localControlState.update {
                it.copy(
                    errorMessage = errMsg,
                    autoPromptRunning = false
                )
            }
            onFinished?.invoke(false, errMsg)
        }
    }

    fun toggleAutoDriveBackup(enabled: Boolean) {
        prefs.autoDriveBackup = enabled
        localControlState.update { it.copy(autoDriveBackup = enabled) }
    }

    fun saveDriveTreeUri(uri: Uri?) {
        val value = uri?.toString()
        prefs.driveFolderUri = value
        prefs.autoDriveBackup = value != null
        localControlState.update {
            it.copy(
                driveFolderUri = value,
                autoDriveBackup = value != null,
                statusBanner = if (value != null) {
                    "Folder backup Google Drive terhubung! Auto-Hapus Drive (2 Hari) aktif."
                } else {
                    "Pemilihan folder Google Drive dibatalkan."
                }
            )
        }
        if (value != null) {
            scheduleManager.scheduleDriveAutoCleanup()
            viewModelScope.launch {
                val summary = scheduleManager.runDriveAutoCleanupIfNeeded(forceCheck = true)
                if (!summary.skipped) {
                    localControlState.update {
                        it.copy(
                            lastDriveCleanupTimestamp = summary.checkedAtMillis,
                            lastDriveCleanupDeletedCount = summary.deletedCount
                        )
                    }
                }
            }
        }
    }

    private val lastScannedFileMtimes = mutableMapOf<String, Long>()

    fun refreshLocalVideos(fromUserScan: Boolean = false) {
        viewModelScope.launch {
            val prevState = uiState.value
            val prevLocal = localControlState.value
            val activeEpNum = prefs.dramaSeriesProfile.episodeNumber.coerceAtLeast(1)
            val isDrama = prevLocal.contentGoal == ContentGoal.DRAMA_SERIES
            val allScanned = withContext(Dispatchers.IO) {
                videoManager.scanMoviesFolderClips(
                    activeEpisodeNumber = activeEpNum,
                    isDramaSeries = isDrama
                )
            }
            val validClips = allScanned.filter { clip ->
                clip.localUri.isNotBlank() && (
                    clip.localPath.isBlank() ||
                        File(clip.localPath).let { f -> !f.exists() || f.length() > 0L }
                    )
            }
            val latestFinal = validClips.firstOrNull { it.sceneIndex == 0 || it.fileName.startsWith("FINAL_", ignoreCase = true) }
            val scannedScenes = validClips
                .filter { it.sceneIndex in 1..12 }
                .distinctBy { it.sceneIndex }
                .sortedBy { it.sceneIndex }

            val currentMtimes = validClips.associate { clip ->
                val mtime = clip.localPath.takeIf { it.isNotBlank() }?.let { p ->
                    runCatching { File(p).lastModified() }.getOrDefault(0L)
                } ?: 0L
                "${clip.sceneIndex}:${clip.fileName}:${clip.localUri}" to mtime
            }
            val hasTimestampChanges = currentMtimes.any { (key, mtime) ->
                val prev = lastScannedFileMtimes[key]
                prev == null || (mtime > 0L && prev != mtime)
            }
            lastScannedFileMtimes.clear()
            lastScannedFileMtimes.putAll(currentMtimes)

            val prevSceneMap = prevState.downloadedClips.associateBy { it.sceneIndex }
            val hasNewFinal = latestFinal != null && (
                prevState.finalVideoUri.isNullOrBlank() ||
                    latestFinal.localUri != prevState.finalVideoUri ||
                    latestFinal.fileName != prevState.finalVideoFileName
                )
            val hasNewScenes = scannedScenes.any { sc ->
                val old = prevSceneMap[sc.sceneIndex]
                old == null || old.localUri != sc.localUri || old.fileName != sc.fileName
            }
            val foundValidUpdates = validClips.isNotEmpty() &&
                (hasNewFinal || hasNewScenes || hasTimestampChanges || prevLocal.isFinalClearedByReset)

            if (!fromUserScan && prevLocal.isFinalClearedByReset) {
                return@launch
            }

            if (fromUserScan && !foundValidUpdates) {
                localControlState.update {
                    it.copy(
                        scanStatusMessage = "Tidak ada video baru ditemukan di penyimpanan",
                        statusBanner = "Tidak ada video baru ditemukan di penyimpanan"
                    )
                }
                return@launch
            }

            val activeProject = prevState.currentProject
            if (fromUserScan && activeProject != null) {
                if (latestFinal != null && (hasNewFinal || prevState.finalVideoUri.isNullOrBlank())) {
                    repository.saveFinalMergedVideo(activeProject.id, latestFinal)
                }
                scannedScenes.forEach { sc ->
                    val old = prevSceneMap[sc.sceneIndex]
                    if (old == null || old.localUri != sc.localUri) {
                        repository.addDownloadedClip(activeProject.id, sc)
                    }
                }
            }

            val resolvedExportedFile = latestFinal?.localPath
                ?.takeIf { it.isNotBlank() }
                ?.let { File(it) }
                ?.takeIf { it.exists() && it.length() > 0L }

            localControlState.update {
                it.copy(
                    isFinalClearedByReset = false,
                    scannedLocalClips = validClips,
                    scannedSceneClips = scannedScenes,
                    scannedFinalVideoUri = latestFinal?.localUri,
                    scannedFinalVideoFileName = latestFinal?.fileName,
                    exportedVideoFile = resolvedExportedFile ?: it.exportedVideoFile,
                    localMediaRefreshTick = if (fromUserScan) it.localMediaRefreshTick + 1 else it.localMediaRefreshTick,
                    scanStatusMessage = if (fromUserScan) "Pemindaian selesai: video terbaru dimuat" else it.scanStatusMessage,
                    statusBanner = if (fromUserScan) "Pemindaian selesai: video terbaru dimuat" else it.statusBanner
                )
            }
        }
    }

    fun mergeFinal30sVideo() {
        val project = uiState.value.currentProject ?: return
        val isDrama = localControlState.value.contentGoal == ContentGoal.DRAMA_SERIES
        val targetSceneCount = if (isDrama) 6 else (uiState.value.scenes.size.takeIf { it > 0 } ?: localControlState.value.selectedSceneCount)
        val perSceneSec = if (isDrama) 10 else 5
        val totalDurationSec = targetSceneCount * perSceneSec
        val aspectCode = localControlState.value.selectedAspectRatio
        val storyGenre = localControlState.value.selectedGenre
        val combinedClips = uiState.value.downloadedClips
            .filter { it.sceneIndex in 1..targetSceneCount && it.localUri.isNotBlank() }
            .sortedBy { it.sceneIndex }
            .distinctBy { it.sceneIndex }

        if (combinedClips.size < targetSceneCount) {
            val activeEpNum = prefs.dramaSeriesProfile.episodeNumber.coerceAtLeast(1)
            val firstName = buildEpisodeSceneClipFileName(activeEpNum, 1, isDrama)
            val lastName = buildEpisodeSceneClipFileName(activeEpNum, targetSceneCount, isDrama)
            localControlState.update {
                it.copy(
                    errorMessage = "Butuh $targetSceneCount klip ($firstName s.d. $lastName) sebelum digabungkan menjadi $totalDurationSec detik. Baru tersedia ${combinedClips.size}/$targetSceneCount klip."
                )
            }
            return
        }

        val voiceOver = uiState.value.voiceOverText
        val currentScenes = uiState.value.scenes
        val burnSubOverlay = localControlState.value.burnSubtitleOverlay
        val driveUri = if (prefs.autoDriveBackup) prefs.driveFolderUri else null
        val audience = localControlState.value.audienceTarget
        val voice = localControlState.value.selectedVoiceOption
        val demoMode = localControlState.value.isDemoMode
        val hasDramaVo = isDrama && currentScenes.any { it.voEnabled && it.narasiVo.isNotBlank() }
        val seriesTitle = prefs.dramaSeriesProfile.seriesTitle.ifBlank {
            uiState.value.selectedIdea?.title?.substringBefore("—")?.trim().orEmpty()
        }
        val episodeNumber = prefs.dramaSeriesProfile.episodeNumber.coerceAtLeast(1)
        val blueprintOutline = localControlState.value.masterStoryBlueprint
            ?.episodes
            ?.firstOrNull { it.episodeNumber == episodeNumber }
        val resolvedEpisodeTitle = sequenceOf(
            blueprintOutline?.episodeTitle,
            uiState.value.script?.episodeTitle,
            uiState.value.selectedIdea?.title?.substringAfter(":", ""),
            blueprintOutline?.coreSummary?.substringBefore(".")?.substringBefore(",")?.take(36),
            prefs.dramaSeriesProfile.synopsis.substringBefore(".")?.substringBefore(",")?.take(36)
        )
            .mapNotNull { it?.trim() }
            .map { raw ->
                raw.replace(Regex("^(?:EPISODE|EP)\\s*\\d+\\s*[:\\-–—]?\\s*", RegexOption.IGNORE_CASE), "")
                    .trim()
            }
            .firstOrNull { it.isNotBlank() && !it.equals(seriesTitle, ignoreCase = true) }
            .orEmpty()
        val bgmMood = if (isDrama) localControlState.value.selectedBgmMood else DramaBgmMood.NONE
        val customBgmUri = localControlState.value.customBgmUri

        activeMergeJob?.cancel()
        activeMergeJob = viewModelScope.launch {
            val thisJob = currentCoroutineContext()[Job]
            try {
                localControlState.update {
                    it.copy(
                        isMergingVideo = true,
                        isLoading = true,
                        loadingMessage = if (isDrama) {
                            "Media3 merender Episode $episodeNumber (${totalDurationSec}s · $aspectCode): Judul Pembuka + Dialog" +
                                (if (hasDramaVo) " + VO Gemini" else "") +
                                (if (bgmMood != DramaBgmMood.NONE) " + BGM ${bgmMood.label} & SFX Klimaks" else "") +
                                (if (burnSubOverlay) " + Subtitle DramaBox" else "") +
                                " + Cliffhanger Zoom..."
                        } else {
                            "Media3 menggabungkan $targetSceneCount klip ($totalDurationSec dtk · $aspectCode) + Gemini VO (100%) + Backsound Meta AI (20%)" +
                                (if (burnSubOverlay) " + Auto-Subtitle DramaBox" else "") +
                                "..."
                        },
                        errorMessage = null
                    )
                }
                val mergeResult = videoManager.mergeClipsWithVoiceOver(
                    sceneClips = combinedClips,
                    expectedSceneCount = targetSceneCount,
                    expectedSceneDurationSec = perSceneSec,
                    aspectRatioCode = aspectCode,
                    voiceOverText = voiceOver,
                    scenes = currentScenes,
                    isDramaSeries = isDrama,
                    burnSubtitleOverlay = burnSubOverlay,
                    audienceTarget = audience,
                    voiceOption = voice,
                    storyGenre = storyGenre,
                    geminiService = repository.geminiService,
                    useDemoMode = demoMode,
                    driveTreeUri = driveUri,
                    seriesTitle = seriesTitle,
                    episodeNumber = episodeNumber,
                    episodeTitle = resolvedEpisodeTitle,
                    bgmMood = bgmMood,
                    customBgmUri = customBgmUri
                )
                if (!isActive) return@launch
                mergeResult.fold(
                    onSuccess = { finalClip ->
                        repository.saveFinalMergedVideo(project.id, finalClip)
                        val updatedBp = if (isDrama) {
                            repository.markBlueprintEpisodeStatus(
                                episodeNumber = prefs.dramaSeriesProfile.episodeNumber,
                                status = EpisodeProductionStatus.SELESAI
                            )
                        } else {
                            prefs.masterStoryBlueprint
                        }
                        val exportedFile = finalClip.localPath.takeIf { it.isNotBlank() }?.let { File(it) }
                        localControlState.update {
                            it.copy(
                                isFinalClearedByReset = false,
                                exportedVideoFile = exportedFile,
                                scannedFinalVideoUri = finalClip.localUri,
                                scannedFinalVideoFileName = finalClip.fileName,
                                scanStatusMessage = null,
                                localMediaRefreshTick = it.localMediaRefreshTick + 1,
                                isMergingVideo = false,
                                isLoading = false,
                                masterStoryBlueprint = updatedBp,
                                savedProjects = prefs.listSavedDramaProjects(),
                                manualStepOverride = WorkflowStep.CEK_VIDEO,
                                statusBanner = "Video final $totalDurationSec detik selesai digabung: Movies/KARYAFLOW_AI/${finalClip.fileName}" +
                                    if (finalClip.driveBackedUp) " + Backup Google Drive" else ""
                            )
                        }
                        refreshLocalVideos()
                    },
                    onFailure = { err ->
                        localControlState.update {
                            it.copy(
                                isMergingVideo = false,
                                isLoading = false,
                                errorMessage = err.message ?: "Gagal menggabungkan $targetSceneCount klip dengan Media3 Transformer."
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                localControlState.update {
                    it.copy(
                        isMergingVideo = false,
                        isLoading = false,
                        errorMessage = e.message ?: "Gagal menggabungkan $targetSceneCount klip dengan Media3 Transformer."
                    )
                }
            } finally {
                if (activeMergeJob == thisJob) {
                    localControlState.update { it.copy(isMergingVideo = false, isLoading = false) }
                }
            }
        }
    }

    fun proceedToVideoCheck() {
        val project = uiState.value.currentProject ?: return
        viewModelScope.launch {
            repository.goToStep(project, 6)
            refreshLocalVideos()
            localControlState.update { it.copy(manualStepOverride = WorkflowStep.CEK_VIDEO) }
        }
    }

    fun resetProduction(clearFiles: Boolean = true) {
        activeProductionJob?.cancel()
        activeProductionJob = null
        activeMergeJob?.cancel()
        activeMergeJob = null

        localControlState.update {
            it.copy(
                autoPromptRunning = false,
                autoStartProduction = false,
                isMetaAiFullScreen = false,
                isLoading = false,
                loadingMessage = "",
                isMergingVideo = false,
                errorMessage = null,
                lastFrameUri = null,
                referenceFrameFile = null,
                scannedLocalClips = emptyList(),
                scannedSceneClips = emptyList(),
                scannedFinalVideoUri = null,
                scannedFinalVideoFileName = null,
                exportedVideoFile = null,
                isFinalClearedByReset = true,
                scanStatusMessage = null,
                localMediaRefreshTick = it.localMediaRefreshTick + 1,
                manualStepOverride = WorkflowStep.IDE
            )
        }

        viewModelScope.launch {
            if (clearFiles) {
                withContext(Dispatchers.IO) {
                    videoManager.resetProductionFiles(includeFinalOutputs = true)
                }
            }
            lastScannedFileMtimes.clear()
            repository.deleteAllActiveProjects()
            prefs.clearActiveProjectDraft()
            localControlState.update {
                it.copy(
                    dramaSeriesProfile = prefs.dramaSeriesProfile,
                    masterStoryBlueprint = prefs.masterStoryBlueprint,
                    activeProjectId = prefs.activeProjectId,
                    savedProjects = prefs.listSavedDramaProjects(),
                    dramaStoryIdeaInput = "",
                    salesProductName = prefs.salesProductName,
                    salesMainBenefitPromo = prefs.salesMainBenefitPromo,
                    salesTargetProblem = prefs.salesTargetProblem,
                    modelPhotoUri = prefs.modelPhotoUri,
                    productPhotoUris = prefs.productPhotoUris,
                    autoPromptRunning = false,
                    autoStartProduction = false,
                    isMetaAiFullScreen = false,
                    isLoading = false,
                    isMergingVideo = false,
                    lastFrameUri = null,
                    referenceFrameFile = null,
                    scannedLocalClips = emptyList(),
                    scannedSceneClips = emptyList(),
                    scannedFinalVideoUri = null,
                    scannedFinalVideoFileName = null,
                    exportedVideoFile = null,
                    isFinalClearedByReset = true,
                    scanStatusMessage = null,
                    localMediaRefreshTick = it.localMediaRefreshTick + 1,
                    manualStepOverride = WorkflowStep.IDE,
                    statusBanner = "Proyek berhasil dihapus & studio direset."
                )
            }
        }
    }

    fun repeatProduction() {
        val project = uiState.value.currentProject ?: return
        val scCount = uiState.value.scenes.size.takeIf { it > 0 } ?: localControlState.value.selectedSceneCount
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                videoManager.resetProductionFiles()
            }
            repository.resetProjectClips(project.id)
            refreshLocalVideos()
            repository.goToStep(project, 5)
            localControlState.update {
                it.copy(
                    lastFrameUri = null,
                    referenceFrameFile = null,
                    manualStepOverride = WorkflowStep.PRODUKSI,
                    statusBanner = "Produksi diulang dari nol: antrean $scCount Scene dikosongkan & file lama dibersihkan."
                )
            }
        }
    }

    fun approveVideoAndGenerateCaptions() {
        val project = uiState.value.currentProject ?: return
        val idea = uiState.value.selectedIdea ?: return
        val script = uiState.value.script ?: return
        viewModelScope.launch {
            try {
                localControlState.update {
                    it.copy(
                        isLoading = true,
                        loadingMessage = "Meracik 1 caption terbaik & menyiapkan 3 slot jadwal tayang...",
                        errorMessage = null
                    )
                }
                val result = repository.approveVideoAndGenerateCaptions(project, idea, script)
                result.fold(
                    onSuccess = { updatedProject ->
                        val bestCaption = JsonMapper.jsonToCaptions(updatedProject.captionsJson).firstOrNull()
                        val copied = if (bestCaption != null) {
                            videoManager.copyToClipboard("${bestCaption.caption}\n\n${bestCaption.hashtags}".trim())
                        } else {
                            false
                        }
                        if (prefs.scheduleAutoUploadEnabled) {
                            scheduleManager.scheduleAllDailySlots()
                        }
                        if (localControlState.value.contentGoal == ContentGoal.DRAMA_SERIES) {
                            repository.markBlueprintEpisodeStatus(
                                episodeNumber = prefs.dramaSeriesProfile.episodeNumber,
                                status = EpisodeProductionStatus.SELESAI
                            )
                        }
                        localControlState.update {
                            it.copy(
                                isLoading = false,
                                masterStoryBlueprint = prefs.masterStoryBlueprint,
                                manualStepOverride = WorkflowStep.POSTING,
                                captionAutoCopied = copied,
                                scheduleSlots = prefs.getAllSlotStatuses(),
                                statusBanner = if (copied) {
                                    "Video disetujui! Caption terbaik otomatis tersalin ke Clipboard & 3 slot jadwal siap."
                                } else {
                                    "Video disetujui! 1 caption terbaik & 3 slot jadwal tayang siap."
                                }
                            )
                        }
                    },
                    onFailure = { err ->
                        localControlState.update {
                            it.copy(
                                isLoading = false,
                                errorMessage = err.message ?: "Gagal membuat caption."
                            )
                        }
                    }
                )
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                localControlState.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = e.message ?: "Gagal membuat caption."
                    )
                }
            } finally {
                localControlState.update { it.copy(isLoading = false) }
            }
        }
    }

    fun updateWebhookUrl(url: String) {
        prefs.webhookUrl = url
        localControlState.update { it.copy(webhookUrl = url) }
    }

    fun toggleScheduleAutoUpload(enabled: Boolean) {
        prefs.scheduleAutoUploadEnabled = enabled
        scheduleManager.syncSchedules(enabled)
        localControlState.update {
            it.copy(
                scheduleAutoUploadEnabled = enabled,
                canScheduleExactAlarms = scheduleManager.canScheduleExactAlarms(),
                scheduleSlots = prefs.getAllSlotStatuses(),
                statusBanner = if (enabled) {
                    "Jadwal otomatis 3x sehari aktif: AlarmManager & WorkManager disetel untuk 06:00, 13:00, dan 18:00 WIB."
                } else {
                    "Pengingat & jadwal upload otomatis 3x sehari dinonaktifkan."
                }
            )
        }
    }

    fun refreshScheduleStatus() {
        localControlState.update {
            it.copy(
                canScheduleExactAlarms = scheduleManager.canScheduleExactAlarms(),
                scheduleSlots = prefs.getAllSlotStatuses()
            )
        }
    }

    fun copyBestCaptionToClipboard(captionText: String) {
        val copied = videoManager.copyToClipboard(captionText)
        localControlState.update {
            it.copy(
                captionAutoCopied = copied,
                statusBanner = if (copied) "Caption terbaik tersalin ke Clipboard HP." else null
            )
        }
    }

    fun triggerScheduleSlotNow(slot: ScheduleSlot) {
        val current = uiState.value
        val best = current.captions.firstOrNull()
        val fullCaption = best?.let { "${it.caption}\n\n${it.hashtags}".trim() }
            ?: current.selectedIdea?.title.orEmpty()
        if (fullCaption.isNotBlank()) {
            videoManager.copyToClipboard(fullCaption)
        }
        val fallbackDur = if (current.contentGoal == ContentGoal.DRAMA_SERIES) 60 else current.selectedSceneCount * 5
        val fileName = current.finalVideoFileName ?: "FINAL_${fallbackDur}s.mp4"
        scheduleManager.enqueueSlotUploadWork(slot, fileName)
        viewModelScope.launch {
            delay(500L)
            localControlState.update {
                it.copy(
                    captionAutoCopied = fullCaption.isNotBlank(),
                    scheduleSlots = prefs.getAllSlotStatuses(),
                    statusBanner = "Slot ${slot.periodName} (${slot.timeLabel}) dipicu: caption tersalin & notifikasi/WorkManager dijalankan."
                )
            }
        }
    }

    fun handleScheduledIntentOpen(slotNumber: Int) {
        val slot = ScheduleSlot.fromNumber(slotNumber)
        val best = uiState.value.captions.firstOrNull()
        val fullCaption = best?.let { "${it.caption}\n\n${it.hashtags}".trim() }.orEmpty()
        val copied = if (fullCaption.isNotBlank()) videoManager.copyToClipboard(fullCaption) else false
        localControlState.update {
            it.copy(
                manualStepOverride = WorkflowStep.POSTING,
                captionAutoCopied = copied,
                scheduleSlots = prefs.getAllSlotStatuses(),
                statusBanner = "Waktunya Tayang ${slot.title} (${slot.timeLabel})! Caption sudah disalin ke Clipboard — ketuk Facebook, TikTok, atau YouTube."
            )
        }
    }

    fun shareSrtSubtitle() {
        val srt = uiState.value.srtContent
        if (srt.isBlank()) return
        videoManager.shareSrtSubtitle(srt)
    }

    fun shareToPlatform(slot: ScheduleSlot, platform: SocialPlatform) {
        val state = uiState.value
        val best = state.captions.firstOrNull()
        val captionText = best?.let { "${it.caption}\n\n${it.hashtags}".trim() }
            ?: state.selectedIdea?.title
            ?: "Video KARYAFLOW AI"
        val finalClip = resolveBestFinalClip(state)
        val launchedDirect = videoManager.shareVideoToPlatform(platform, finalClip, captionText)
        val timestamp = DailyScheduleManager.formatWibTimestamp()
        prefs.setSlotStatus(
            slot = slot,
            statusText = "Dibuka ke ${platform.displayName}",
            lastTriggeredLabel = timestamp,
            webhookSent = prefs.getSlotStatus(slot).webhookSent
        )
        localControlState.update {
            it.copy(
                captionAutoCopied = true,
                scheduleSlots = prefs.getAllSlotStatuses(),
                statusBanner = if (launchedDirect) {
                    "Caption tersalin & meluncurkan ${platform.displayName} untuk ${slot.title} (${slot.timeLabel})."
                } else {
                    "Caption tersalin. ${platform.displayName} belum terpasang—membuka chooser Android standar."
                }
            )
        }
    }

    fun shareToSocial(captionText: String) {
        val state = uiState.value
        val finalClip = resolveBestFinalClip(state)
        videoManager.shareVideoToSocial(finalClip, captionText)
        val project = uiState.value.currentProject ?: return
        viewModelScope.launch {
            repository.markPublishedAndAdvanceToAnalytics(project)
            localControlState.update {
                it.copy(
                    manualStepOverride = WorkflowStep.ANALISA,
                    statusBanner = "Siap tayang! Setelah posting, catat performa di Langkah 8."
                )
            }
        }
    }

    private fun resolveBestFinalClip(state: KaryaFlowUiState): DownloadedClip? {
        val fallbackDur = if (state.contentGoal == ContentGoal.DRAMA_SERIES) 60 else state.selectedSceneCount * 5
        return if (!state.finalVideoUri.isNullOrBlank()) {
            DownloadedClip(
                sceneIndex = 0,
                fileName = state.finalVideoFileName ?: "FINAL_${fallbackDur}s.mp4",
                localUri = state.finalVideoUri
            )
        } else {
            state.scannedLocalClips.firstOrNull { it.fileName.startsWith("FINAL_", ignoreCase = true) }
                ?: state.downloadedClips.firstOrNull()
        }
    }

    fun proceedToAnalyticsStep() {
        val project = uiState.value.currentProject ?: return
        viewModelScope.launch {
            repository.markPublishedAndAdvanceToAnalytics(project)
            localControlState.update { it.copy(manualStepOverride = WorkflowStep.ANALISA) }
        }
    }

    fun saveAnalytics(views: Long, likes: Long, notes: String) {
        val project = uiState.value.currentProject ?: return
        val title = uiState.value.selectedIdea?.title ?: "Video ${project.niche}"
        viewModelScope.launch {
            repository.saveAnalyticsInsight(
                project = project,
                ideaTitle = title,
                views = views,
                likes = likes,
                notes = notes
            )
            localControlState.update {
                it.copy(
                    statusBanner = "Analisa tersimpan! Besok AI akan memakai insight ini untuk ide yang lebih tajam."
                )
            }
        }
    }

    private data class LocalControlState(
        val selectedAspectRatio: String = AspectRatioOption.VERTICAL_9_16.code,
        val selectedGenre: StoryGenre = StoryGenre.DRAMA_ID,
        val dramaSeriesProfile: DramaSeriesProfile = DramaSeriesProfile(),
        val masterStoryBlueprint: MasterStoryBlueprint? = null,
        val dramaStoryIdeaInput: String = "",
        val contentGoal: ContentGoal = ContentGoal.EDUCATION_VIRAL,
        val selectedMode: String = ContentGoal.EDUCATION_VIRAL.label,
        val audienceTarget: AudienceTarget = AudienceTarget.INDONESIA,
        val selectedSceneCount: Int = 6,
        val sceneDurationSeconds: Int = 5,
        val isGlobalVoEnabled: Boolean = true,
        val selectedVoiceOption: GeminiVoiceOption = GeminiVoiceOption.AOEDE,
        val trendingTopics: List<TrendingTopic> = emptyList(),
        val isLoadingTrends: Boolean = false,
        val trendsFilterByNiche: Boolean = false,
        val trendsError: String? = null,
        val salesProductName: String = "",
        val salesMainBenefitPromo: String = "",
        val salesTargetProblem: String = "",
        val selectedNichePreset: String = NichePreset.TECH.label,
        val customNicheText: String = "",
        val isDemoMode: Boolean = false,
        val autoSelectBestIdea: Boolean = true,
        val showApiKeyDialog: Boolean = false,
        val savedCustomApiKey: String = "",
        val autoDriveBackup: Boolean = false,
        val driveFolderUri: String? = null,
        val autoDeleteDriveEnabled: Boolean = true,
        val lastDriveCleanupTimestamp: Long = 0L,
        val lastDriveCleanupDeletedCount: Int = 0,
        val scannedLocalClips: List<DownloadedClip> = emptyList(),
        val scannedSceneClips: List<DownloadedClip> = emptyList(),
        val scannedFinalVideoUri: String? = null,
        val scannedFinalVideoFileName: String? = null,
        val exportedVideoFile: File? = null,
        val isFinalClearedByReset: Boolean = false,
        val scanStatusMessage: String? = null,
        val localMediaRefreshTick: Int = 0,
        val manualStepOverride: WorkflowStep? = null,
        val isLoading: Boolean = false,
        val loadingMessage: String = "",
        val errorMessage: String? = null,
        val statusBanner: String? = null,
        val autoPromptRunning: Boolean = false,
        val autoStartProduction: Boolean = false,
        val isMetaAiFullScreen: Boolean = false,
        val modelPhotoUri: String? = null,
        val productPhotoUris: List<String> = emptyList(),
        val isMergingVideo: Boolean = false,
        val scheduleAutoUploadEnabled: Boolean = true,
        val canScheduleExactAlarms: Boolean = true,
        val webhookUrl: String = "",
        val scheduleSlots: List<ScheduleSlotStatus> = emptyList(),
        val captionAutoCopied: Boolean = false,
        val metaAiLoginEmail: String = "",
        val metaAiLoginPassword: String = "",
        val lastFrameUri: String? = null,
        val referenceFrameFile: File? = null,
        val burnSubtitleOverlay: Boolean = true,
        val autoHybridMode: Boolean = true,
        val activeProjectId: String = "proj_default",
        val savedProjects: List<SavedDramaProjectSummary> = emptyList(),
        val selectedBgmMood: DramaBgmMood = DramaBgmMood.TEGANG_MISTERI,
        val customBgmUri: String? = null,
        val pendingFlowSheetPrompt: String? = null,
        val pendingFlowSheetTitle: String? = null,
        val pendingFlowSheetAssetId: String? = null
    )

    class Factory(
        private val repository: KaryaFlowRepository,
        private val videoManager: VideoProductionManager,
        private val scheduleManager: DailyScheduleManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return KaryaFlowViewModel(repository, videoManager, scheduleManager) as T
        }
    }
}
