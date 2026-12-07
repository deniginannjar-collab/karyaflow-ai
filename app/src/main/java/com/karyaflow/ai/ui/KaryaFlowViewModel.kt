package com.karyaflow.ai.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.karyaflow.ai.data.local.JsonMapper
import com.karyaflow.ai.data.local.entity.AnalyticsInsightEntity
import com.karyaflow.ai.data.local.entity.ContentProjectEntity
import com.karyaflow.ai.data.repository.KaryaFlowRepository
import com.karyaflow.ai.domain.model.CaptionOption
import com.karyaflow.ai.domain.model.ContentGoal
import com.karyaflow.ai.domain.model.DownloadedClip
import com.karyaflow.ai.domain.model.NichePreset
import com.karyaflow.ai.domain.model.ScenePrompt
import com.karyaflow.ai.domain.model.ScheduleSlot
import com.karyaflow.ai.domain.model.ScheduleSlotStatus
import com.karyaflow.ai.domain.model.SocialPlatform
import com.karyaflow.ai.domain.model.VideoIdea
import com.karyaflow.ai.domain.model.VideoScript
import com.karyaflow.ai.domain.model.WorkflowStep
import com.karyaflow.ai.schedule.DailyScheduleManager
import com.karyaflow.ai.util.VideoProductionManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class KaryaFlowUiState(
    val contentGoal: ContentGoal = ContentGoal.EDUCATION_VIRAL,
    val salesProductName: String = "",
    val salesMainBenefitPromo: String = "",
    val salesTargetProblem: String = "",
    val selectedNichePreset: String = NichePreset.TECH.label,
    val customNicheText: String = "",
    val isDemoMode: Boolean = false,
    val autoSelectBestIdea: Boolean = true,
    val hasApiKey: Boolean = false,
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
    val isMergingVideo: Boolean = false,
    val scheduleAutoUploadEnabled: Boolean = true,
    val canScheduleExactAlarms: Boolean = true,
    val webhookUrl: String = "",
    val scheduleSlots: List<ScheduleSlotStatus> = emptyList(),
    val captionAutoCopied: Boolean = false,
    val metaAiLoginEmail: String = "",
    val metaAiLoginPassword: String = "",
    val lastFrameUri: String? = null
)

class KaryaFlowViewModel(
    private val repository: KaryaFlowRepository,
    private val videoManager: VideoProductionManager,
    private val scheduleManager: DailyScheduleManager
) : ViewModel() {

    private val prefs = repository.preferencesStore

    private val localControlState = MutableStateFlow(
        LocalControlState(
            contentGoal = prefs.contentGoal,
            salesProductName = prefs.salesProductName,
            salesMainBenefitPromo = prefs.salesMainBenefitPromo,
            salesTargetProblem = prefs.salesTargetProblem,
            selectedNichePreset = prefs.selectedNichePreset,
            customNicheText = prefs.customNicheText,
            isDemoMode = prefs.isDemoMode || !repository.hasGeminiApiKey,
            autoSelectBestIdea = prefs.autoSelectBestIdea,
            autoDriveBackup = prefs.autoDriveBackup,
            driveFolderUri = prefs.driveFolderUri,
            modelPhotoUri = prefs.modelPhotoUri,
            productPhotoUris = prefs.productPhotoUris,
            scheduleAutoUploadEnabled = prefs.scheduleAutoUploadEnabled,
            canScheduleExactAlarms = scheduleManager.canScheduleExactAlarms(),
            webhookUrl = prefs.webhookUrl,
            scheduleSlots = prefs.getAllSlotStatuses(),
            metaAiLoginEmail = prefs.metaAiLoginEmail,
            metaAiLoginPassword = prefs.metaAiLoginPassword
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

        KaryaFlowUiState(
            contentGoal = local.contentGoal,
            salesProductName = local.salesProductName,
            salesMainBenefitPromo = local.salesMainBenefitPromo,
            salesTargetProblem = local.salesTargetProblem,
            selectedNichePreset = local.selectedNichePreset,
            customNicheText = local.customNicheText,
            isDemoMode = local.isDemoMode,
            autoSelectBestIdea = local.autoSelectBestIdea,
            hasApiKey = repository.hasGeminiApiKey,
            activeStep = activeStep,
            currentProject = project,
            ideas = ideas,
            selectedIdea = selectedIdea,
            script = script,
            scenes = scenes,
            voiceOverText = project?.voiceOverText.orEmpty(),
            srtContent = project?.srtContent.orEmpty(),
            downloadedClips = clips,
            scannedLocalClips = local.scannedLocalClips,
            captions = captions,
            recentInsights = insights,
            autoDriveBackup = local.autoDriveBackup,
            driveFolderUri = local.driveFolderUri,
            isLoading = local.isLoading,
            loadingMessage = local.loadingMessage,
            errorMessage = local.errorMessage,
            statusBanner = local.statusBanner,
            autoPromptRunning = local.autoPromptRunning,
            autoStartProduction = local.autoStartProduction,
            isMetaAiFullScreen = local.isMetaAiFullScreen,
            modelPhotoUri = local.modelPhotoUri,
            productPhotoUris = local.productPhotoUris,
            finalVideoUri = project?.finalVideoUri,
            finalVideoFileName = project?.finalVideoFileName,
            isMergingVideo = local.isMergingVideo,
            scheduleAutoUploadEnabled = local.scheduleAutoUploadEnabled,
            canScheduleExactAlarms = local.canScheduleExactAlarms,
            webhookUrl = local.webhookUrl,
            scheduleSlots = local.scheduleSlots,
            captionAutoCopied = local.captionAutoCopied,
            metaAiLoginEmail = local.metaAiLoginEmail,
            metaAiLoginPassword = local.metaAiLoginPassword,
            lastFrameUri = local.lastFrameUri
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = KaryaFlowUiState(
            contentGoal = prefs.contentGoal,
            salesProductName = prefs.salesProductName,
            salesMainBenefitPromo = prefs.salesMainBenefitPromo,
            salesTargetProblem = prefs.salesTargetProblem,
            selectedNichePreset = prefs.selectedNichePreset,
            customNicheText = prefs.customNicheText,
            isDemoMode = prefs.isDemoMode || !repository.hasGeminiApiKey,
            autoSelectBestIdea = prefs.autoSelectBestIdea,
            hasApiKey = repository.hasGeminiApiKey,
            autoDriveBackup = prefs.autoDriveBackup,
            driveFolderUri = prefs.driveFolderUri,
            modelPhotoUri = prefs.modelPhotoUri,
            productPhotoUris = prefs.productPhotoUris,
            scheduleAutoUploadEnabled = prefs.scheduleAutoUploadEnabled,
            canScheduleExactAlarms = scheduleManager.canScheduleExactAlarms(),
            webhookUrl = prefs.webhookUrl,
            scheduleSlots = prefs.getAllSlotStatuses(),
            metaAiLoginEmail = prefs.metaAiLoginEmail,
            metaAiLoginPassword = prefs.metaAiLoginPassword
        )
    )

    init {
        videoManager.registerReceiver()
        refreshLocalVideos()
    }

    override fun onCleared() {
        super.onCleared()
        videoManager.unregisterReceiver()
    }

    fun selectContentGoal(goal: ContentGoal) {
        prefs.contentGoal = goal
        localControlState.update { it.copy(contentGoal = goal) }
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

    fun toggleDemoMode(enabled: Boolean) {
        prefs.isDemoMode = enabled
        localControlState.update {
            it.copy(
                isDemoMode = enabled,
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

    fun startDailyCycle() {
        val niche = prefs.getEffectiveNiche()
        viewModelScope.launch {
            videoManager.resetProductionFiles()
            refreshLocalVideos()
            localControlState.update {
                it.copy(
                    lastFrameUri = null,
                    isLoading = true,
                    loadingMessage = "Karyawan AI sedang meriset 5 ide viral ($niche)...",
                    errorMessage = null,
                    manualStepOverride = null
                )
            }
            val result = repository.startDailyCycle(niche)
            result.fold(
                onSuccess = { project ->
                    val ideas = JsonMapper.jsonToIdeas(project.ideasJson)
                    if (localControlState.value.autoSelectBestIdea && ideas.isNotEmpty()) {
                        val bestIdea = ideas.first()
                        localControlState.update {
                            it.copy(
                                isLoading = true,
                                loadingMessage = "Auto-Pilih Ide: memilih Ide #1 (skor viral tertinggi)...",
                                manualStepOverride = WorkflowStep.PILIH_IDE,
                                statusBanner = "5 ide video selesai dibuat. Memilih Ide #1 otomatis dalam 1 detik..."
                            )
                        }
                        delay(1_000L)
                        localControlState.update {
                            it.copy(
                                loadingMessage = "Langkah 2 selesai • Menulis & memeriksa naskah (Langkah 3)...",
                                manualStepOverride = WorkflowStep.NASKAH
                            )
                        }
                        val scriptResult = repository.selectIdeaAndDraftScript(project, bestIdea)
                        scriptResult.fold(
                            onSuccess = {
                                localControlState.update {
                                    it.copy(
                                        isLoading = false,
                                        manualStepOverride = WorkflowStep.CEK_NASKAH,
                                        statusBanner = "Ide #1 dipilih otomatis & naskah selesai diperiksa AI. Menunggu persetujuanmu di Langkah 4."
                                    )
                                }
                            },
                            onFailure = { err ->
                                localControlState.update {
                                    it.copy(
                                        isLoading = false,
                                        manualStepOverride = WorkflowStep.PILIH_IDE,
                                        errorMessage = err.message ?: "Gagal menulis naskah otomatis."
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
                    localControlState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Gagal membuat ide. Aktifkan Mode Demo untuk uji instan."
                        )
                    }
                }
            )
        }
    }

    fun selectIdea(idea: VideoIdea) {
        val project = uiState.value.currentProject ?: return
        viewModelScope.launch {
            localControlState.update {
                it.copy(
                    isLoading = true,
                    loadingMessage = "Menulis naskah 30 detik (6 Scene × 5 detik) lalu diperiksa AI...",
                    errorMessage = null,
                    manualStepOverride = WorkflowStep.NASKAH
                )
            }
            val result = repository.selectIdeaAndDraftScript(project, idea)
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
                    localControlState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Gagal menulis naskah."
                        )
                    }
                }
            )
        }
    }

    fun regenerateScript(revisionNote: String) {
        val project = uiState.value.currentProject ?: return
        val idea = uiState.value.selectedIdea ?: return
        viewModelScope.launch {
            localControlState.update {
                it.copy(
                    isLoading = true,
                    loadingMessage = "Menulis ulang naskah dengan catatanmu...",
                    errorMessage = null
                )
            }
            val result = repository.selectIdeaAndDraftScript(project, idea, revisionNote)
            result.fold(
                onSuccess = {
                    localControlState.update {
                        it.copy(
                            isLoading = false,
                            manualStepOverride = WorkflowStep.CEK_NASKAH,
                            statusBanner = "Naskah versi revisi siap dicek ulang."
                        )
                    }
                },
                onFailure = { err ->
                    localControlState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = err.message ?: "Gagal merevisi naskah."
                        )
                    }
                }
            )
        }
    }

    fun updateScriptScene(sceneIndex: Int, voiceOverLine: String, visualPrompt: String) {
        val project = uiState.value.currentProject ?: return
        val currentScript = uiState.value.script ?: return
        if (currentScript.scenes.isEmpty()) return

        val updatedScenes = currentScript.scenes.map { sc ->
            if (sc.sceneIndex == sceneIndex) {
                sc.copy(voiceOverLine = voiceOverLine, visualPrompt = visualPrompt)
            } else {
                sc
            }
        }
        val updatedScript = currentScript.copy(
            hook = updatedScenes.firstOrNull()?.voiceOverLine ?: currentScript.hook,
            body = updatedScenes.drop(1).take(4).joinToString(" ") { it.voiceOverLine },
            cta = updatedScenes.lastOrNull()?.voiceOverLine ?: currentScript.cta,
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
        viewModelScope.launch {
            videoManager.resetProductionFiles()
            repository.resetProjectClips(project.id)
            refreshLocalVideos()
            localControlState.update {
                it.copy(
                    lastFrameUri = null,
                    isLoading = true,
                    loadingMessage = "Menyiapkan 6 prompt video 9:16 (5 detik/scene = 30 detik), VO & .SRT...",
                    errorMessage = null
                )
            }
            val result = repository.approveScriptAndGenerateProduction(project, idea, script)
            result.fold(
                onSuccess = {
                    localControlState.update {
                        it.copy(
                            isLoading = false,
                            manualStepOverride = WorkflowStep.PRODUKSI,
                            autoStartProduction = true,
                            isMetaAiFullScreen = true,
                            statusBanner = "Naskah disetujui! Membuka Meta AI Studio & menyiapkan auto-prompt 6 Scene otomatis..."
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
        onFinished: (() -> Unit)? = null
    ) {
        val projectId = uiState.value.currentProject?.id ?: 0L
        val driveUri = if (prefs.autoDriveBackup) prefs.driveFolderUri else null

        val onClipSaved: (DownloadedClip) -> Unit = { downloadedClip ->
            viewModelScope.launch {
                if (projectId > 0L) {
                    repository.addDownloadedClip(projectId, downloadedClip)
                }
                refreshLocalVideos()

                var frameUriStr: String? = null
                if (sceneIndex in 1..5) {
                    val clipUri = runCatching { Uri.parse(downloadedClip.localUri) }.getOrNull()
                    val frameFile = videoManager.extractLastFrame(sceneIndex, clipUri)
                    if (frameFile != null) {
                        frameUriStr = videoManager.getLastFrameUri()?.toString()
                    }
                }

                localControlState.update {
                    it.copy(
                        lastFrameUri = frameUriStr ?: it.lastFrameUri,
                        statusBanner = "Scene ${downloadedClip.sceneIndex} tersimpan: Movies/KARYAFLOW_AI/${downloadedClip.fileName}" +
                            if (downloadedClip.driveBackedUp) " + Backup Google Drive" else ""
                    )
                }

                onFinished?.invoke()
            }
        }

        if (videoUrl.startsWith("data:")) {
            viewModelScope.launch {
                val saveRes = videoManager.saveBase64SceneClip(
                    sceneIndex = sceneIndex,
                    dataUrl = videoUrl,
                    driveTreeUri = driveUri,
                    onComplete = onClipSaved
                )
                saveRes.onFailure { err ->
                    localControlState.update {
                        it.copy(errorMessage = err.message ?: "Gagal menyimpan blob video Meta AI.")
                    }
                    onFinished?.invoke()
                }
            }
            return
        }

        val enqueueResult = videoManager.enqueueMetaAiDownload(
            projectId = projectId,
            sceneIndex = sceneIndex,
            videoUrl = videoUrl,
            driveTreeUri = driveUri,
            onComplete = onClipSaved
        )

        enqueueResult.onFailure { err ->
            localControlState.update {
                it.copy(errorMessage = err.message ?: "Gagal mengunduh klip Meta AI.")
            }
            onFinished?.invoke()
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
                    "Folder backup Google Drive berhasil terhubung!"
                } else {
                    "Pemilihan folder Google Drive dibatalkan."
                }
            )
        }
    }

    fun refreshLocalVideos() {
        val clips = videoManager.scanMoviesFolderClips()
        localControlState.update { it.copy(scannedLocalClips = clips) }
    }

    fun mergeFinal30sVideo() {
        val project = uiState.value.currentProject ?: return
        val combinedClips = (uiState.value.downloadedClips + uiState.value.scannedLocalClips)
            .filter { it.sceneIndex in 1..6 && it.localUri.isNotBlank() }
            .sortedBy { it.sceneIndex }
            .distinctBy { it.sceneIndex }

        if (combinedClips.size < 6) {
            localControlState.update {
                it.copy(
                    errorMessage = "Butuh 6 klip (karyaflow_scene_1.mp4 s.d. karyaflow_scene_6.mp4) sebelum digabungkan menjadi 30 detik. Baru tersedia ${combinedClips.size}/6 klip."
                )
            }
            return
        }

        val voiceOver = uiState.value.voiceOverText
        val driveUri = if (prefs.autoDriveBackup) prefs.driveFolderUri else null

        viewModelScope.launch {
            localControlState.update {
                it.copy(
                    isMergingVideo = true,
                    isLoading = true,
                    loadingMessage = "Media3 Transformer menggabungkan 6 klip (30 detik) + audio VO TTS...",
                    errorMessage = null
                )
            }
            val mergeResult = videoManager.mergeSixClipsWithVoiceOver(
                sceneClips = combinedClips,
                voiceOverText = voiceOver,
                driveTreeUri = driveUri
            )
            mergeResult.fold(
                onSuccess = { finalClip ->
                    repository.saveFinalMergedVideo(project.id, finalClip)
                    refreshLocalVideos()
                    localControlState.update {
                        it.copy(
                            isMergingVideo = false,
                            isLoading = false,
                            manualStepOverride = WorkflowStep.CEK_VIDEO,
                            statusBanner = "Video final 30 detik selesai digabung: Movies/KARYAFLOW_AI/${finalClip.fileName}" +
                                if (finalClip.driveBackedUp) " + Backup Google Drive" else ""
                        )
                    }
                },
                onFailure = { err ->
                    localControlState.update {
                        it.copy(
                            isMergingVideo = false,
                            isLoading = false,
                            errorMessage = err.message ?: "Gagal menggabungkan 6 klip dengan Media3 Transformer."
                        )
                    }
                }
            )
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
        val projectId = uiState.value.currentProject?.id ?: 0L
        viewModelScope.launch {
            if (clearFiles) {
                videoManager.resetProductionFiles()
            }
            if (projectId > 0L) {
                repository.resetProjectClips(projectId)
            }
            refreshLocalVideos()
            localControlState.update {
                it.copy(
                    lastFrameUri = null,
                    statusBanner = if (clearFiles) {
                        "Produksi direset dari nol: antrean 6 Scene dikosongkan & klip video lama dihapus bersih."
                    } else {
                        "Antrean produksi dikosongkan."
                    }
                )
            }
        }
    }

    fun repeatProduction() {
        val project = uiState.value.currentProject ?: return
        viewModelScope.launch {
            videoManager.resetProductionFiles()
            repository.resetProjectClips(project.id)
            refreshLocalVideos()
            repository.goToStep(project, 5)
            localControlState.update {
                it.copy(
                    lastFrameUri = null,
                    manualStepOverride = WorkflowStep.PRODUKSI,
                    statusBanner = "Produksi diulang dari nol: antrean 6 Scene dikosongkan & file lama dibersihkan."
                )
            }
        }
    }

    fun approveVideoAndGenerateCaptions() {
        val project = uiState.value.currentProject ?: return
        val idea = uiState.value.selectedIdea ?: return
        val script = uiState.value.script ?: return
        viewModelScope.launch {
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
                    localControlState.update {
                        it.copy(
                            isLoading = false,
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
        val fileName = current.finalVideoFileName ?: "FINAL_30s.mp4"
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
        return if (!state.finalVideoUri.isNullOrBlank()) {
            DownloadedClip(
                sceneIndex = 0,
                fileName = state.finalVideoFileName ?: "FINAL_30s.mp4",
                localUri = state.finalVideoUri
            )
        } else {
            state.scannedLocalClips.firstOrNull { it.fileName.startsWith("FINAL_30s", ignoreCase = true) }
                ?: (state.downloadedClips + state.scannedLocalClips).firstOrNull()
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
        val contentGoal: ContentGoal = ContentGoal.EDUCATION_VIRAL,
        val salesProductName: String = "",
        val salesMainBenefitPromo: String = "",
        val salesTargetProblem: String = "",
        val selectedNichePreset: String = NichePreset.TECH.label,
        val customNicheText: String = "",
        val isDemoMode: Boolean = false,
        val autoSelectBestIdea: Boolean = true,
        val autoDriveBackup: Boolean = false,
        val driveFolderUri: String? = null,
        val scannedLocalClips: List<DownloadedClip> = emptyList(),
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
        val lastFrameUri: String? = null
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
