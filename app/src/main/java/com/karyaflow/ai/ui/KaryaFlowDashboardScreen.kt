package com.karyaflow.ai.ui

import android.graphics.BitmapFactory
import android.net.Uri
import android.webkit.ValueCallback
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.StayCurrentLandscape
import androidx.compose.material.icons.rounded.StayCurrentPortrait
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.karyaflow.ai.domain.model.AspectRatioOption
import com.karyaflow.ai.domain.model.AudienceTarget
import com.karyaflow.ai.domain.model.ContentGoal
import com.karyaflow.ai.domain.model.DramaBgmMood
import com.karyaflow.ai.domain.model.GeminiVoiceOption
import com.karyaflow.ai.domain.model.MasterVisualAsset
import com.karyaflow.ai.domain.model.NichePreset
import com.karyaflow.ai.domain.model.SCENE_COUNT_OPTIONS
import com.karyaflow.ai.domain.model.SavedDramaProjectSummary
import com.karyaflow.ai.domain.model.ScheduleSlot
import com.karyaflow.ai.domain.model.SocialPlatform
import com.karyaflow.ai.domain.model.StoryGenre
import com.karyaflow.ai.domain.model.VideoIdea
import com.karyaflow.ai.domain.model.WorkflowStep
import com.karyaflow.ai.domain.model.resolveGlobalSceneNumber
import com.karyaflow.ai.ui.components.FinalExportFolderSection
import com.karyaflow.ai.ui.components.MasterVisualAssetSheetSection
import com.karyaflow.ai.ui.components.OfficeSimulationCanvas
import com.karyaflow.ai.ui.components.ProductionWorkspaceSection
import com.karyaflow.ai.ui.components.ScriptCheckWorkspaceSection
import com.karyaflow.ai.ui.components.ScriptWriterFolderSection
import com.karyaflow.ai.ui.components.TrendAnalysisFolderSection
import com.karyaflow.ai.ui.theme.CardBorder
import com.karyaflow.ai.ui.theme.CoolGray
import com.karyaflow.ai.ui.theme.CrispWhite
import com.karyaflow.ai.ui.theme.CyanGlow
import com.karyaflow.ai.ui.theme.ElectricIndigo
import com.karyaflow.ai.ui.theme.ElevatedIndigo
import com.karyaflow.ai.ui.theme.ObsidianBg
import com.karyaflow.ai.ui.theme.SlateNavy
import com.karyaflow.ai.ui.theme.StudioAmber
import com.karyaflow.ai.ui.theme.StudioEmerald
import com.karyaflow.ai.ui.theme.StudioInputBg
import com.karyaflow.ai.ui.theme.StudioRed
import com.karyaflow.ai.ui.theme.studioTextFieldColors
import kotlinx.coroutines.delay

@Composable
fun KaryaFlowDashboardScreen(
    state: KaryaFlowUiState,
    isSpeakingVo: Boolean,
    onSelectAspectRatio: (String) -> Unit,
    onSelectGenre: (StoryGenre) -> Unit,
    onUpdateDramaSeriesProfile: (String, String, String) -> Unit,
    onUpdateDramaCastAndLocation: (String, String, String, List<String>, String) -> Unit,
    onToggleIncludeBackgroundExtras: (Boolean) -> Unit,
    onGenerateDramaEpisode: (Boolean) -> Unit,
    onUpdateDramaStoryIdeaInput: (String) -> Unit = {},
    onStartNewDramaStory: () -> Unit = {},
    onPrepareNextDramaEpisode: () -> Unit = {},
    onGenerateActiveDramaEpisode: () -> Unit = {},
    onGenerateMasterBlueprint90: () -> Unit = {},
    onGenerateBatchDramaEpisodes: (Int, Int) -> Unit = { _, _ -> },
    onActivateBlueprintEpisode: (Int) -> Unit = {},
    onSelectAudienceTarget: (AudienceTarget) -> Unit,
    onSelectSceneCount: (Int) -> Unit,
    onSelectVoiceOption: (GeminiVoiceOption) -> Unit,
    onToggleTrendsFilterByNiche: (Boolean) -> Unit,
    onRefreshTrendingTopics: () -> Unit,
    onSelectContentGoal: (ContentGoal) -> Unit,
    onUpdateSalesProductName: (String) -> Unit,
    onUpdateSalesBenefitPromo: (String) -> Unit,
    onUpdateSalesTargetProblem: (String) -> Unit,
    onSelectNichePreset: (NichePreset) -> Unit,
    onUpdateCustomNiche: (String) -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onOpenApiKeyDialog: () -> Unit = {},
    onDismissApiKeyDialog: () -> Unit = {},
    onSaveApiKey: (String) -> Unit = {},
    onClearSavedApiKey: () -> Unit = {},
    onToggleAutoSelectBestIdea: (Boolean) -> Unit,
    onUpdateWebhookUrl: (String) -> Unit,
    onStartDailyCycle: () -> Unit,
    onSelectWorkflowStep: (WorkflowStep) -> Unit,
    onSelectIdea: (VideoIdea) -> Unit,
    onUpdateScriptScene: (Int, String, String) -> Unit,
    onUpdateDramaScriptScene: (Int, String, String, Boolean, String) -> Unit,
    onApproveScript: () -> Unit,
    onRegenerateScript: (String) -> Unit,
    onRegenerateScriptLive: suspend (String) -> Result<Unit> = { Result.success(Unit) },
    onCopyPromptText: (String, String) -> Unit,
    onSpeakVo: (String) -> Unit,
    onStopVo: () -> Unit,
    onShareSrt: () -> Unit,
    onPickModelPhoto: () -> Unit,
    onClearModelPhoto: () -> Unit,
    onPickProductPhotos: () -> Unit,
    onRemoveProductPhoto: (String) -> Unit,
    onClearAllProductPhotos: () -> Unit,
    onToggleFullScreenMetaAi: (Boolean) -> Unit,
    onConsumeAutoStartProduction: () -> Unit,
    onToggleAutoPrompt: (Boolean) -> Unit,
    onSaveMetaAiLoginCredentials: (String, String) -> Unit,
    onClearMetaAiLoginCredentials: () -> Unit,
    onResetProduction: () -> Unit,
    onVideoReadyFromWebView: (Int, String, ((Boolean, String?) -> Unit)?) -> Unit,
    onOpenManualWebViewFilePicker: (ValueCallback<Array<Uri>>) -> Unit,
    onToggleAutoDriveBackup: (Boolean) -> Unit,
    onPickDriveFolder: () -> Unit,
    onToggleBurnSubtitleOverlay: (Boolean) -> Unit,
    onToggleAutoHybridMode: (Boolean) -> Unit = {},
    onMergeFinal30sVideo: () -> Unit,
    onProceedToVideoCheck: () -> Unit,
    onRefreshLocalClips: () -> Unit,
    onApproveVideo: () -> Unit,
    onRepeatProduction: () -> Unit,
    onToggleScheduleAutoUpload: (Boolean) -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onCopyBestCaption: (String) -> Unit,
    onTriggerSlotNow: (ScheduleSlot) -> Unit,
    onShareToPlatform: (ScheduleSlot, SocialPlatform) -> Unit,
    onProceedToAnalytics: () -> Unit,
    onSaveAnalytics: (Long, Long, String) -> Unit,
    onLaunchMasterAssetInGoogleFlow: (MasterVisualAsset) -> Unit = {},
    onImportMasterAssetImage: (String, Uri) -> Unit = { _, _ -> },
    onClearMasterAssetImage: (String) -> Unit = {},
    onConsumePendingFlowSheetPrompt: () -> Unit = {},
    onSelectBgmMood: (DramaBgmMood) -> Unit = {},
    onSelectCustomBgmUri: (String?) -> Unit = {},
    onSwitchSavedDramaProject: (String) -> Unit = {},
    onCreateNewSavedDramaProject: () -> Unit = {},
    onDeleteSavedDramaProject: (String) -> Unit = {}
) {
    var activeFolderIndex by remember { mutableStateOf<Int?>(null) }
    var processingDivisionOverride by remember { mutableStateOf<Int?>(null) }
    var lastKnownStep by remember { mutableStateOf(state.activeStep) }
    var isStudioConfigExpanded by remember { mutableStateOf(true) }
    val gridScrollState = rememberScrollState()
    val folderScrollState = rememberScrollState()

    val stepDivisionNumber = when (state.activeStep) {
        WorkflowStep.IDE -> 1
        WorkflowStep.PILIH_IDE -> 2
        WorkflowStep.NASKAH -> 3
        WorkflowStep.CEK_NASKAH -> 4
        WorkflowStep.PRODUKSI -> 5
        WorkflowStep.CEK_VIDEO, WorkflowStep.POSTING, WorkflowStep.ANALISA -> 6
    }
    val activeDivisionNumber = processingDivisionOverride ?: stepDivisionNumber

    val openDivisionFolder: (Int) -> Unit = { folderNumber ->
        processingDivisionOverride = null
        val safeFolder = folderNumber.coerceIn(1, 6)
        val targetStep = when (safeFolder) {
            1 -> WorkflowStep.IDE
            2 -> WorkflowStep.PILIH_IDE
            3 -> WorkflowStep.NASKAH
            4 -> WorkflowStep.CEK_NASKAH
            5 -> WorkflowStep.PRODUKSI
            6 -> {
                if (!state.finalVideoFileName.isNullOrBlank() &&
                    state.currentProject?.isVideoApproved != true
                ) {
                    WorkflowStep.CEK_VIDEO
                } else {
                    WorkflowStep.POSTING
                }
            }
            else -> WorkflowStep.IDE
        }
        onSelectWorkflowStep(targetStep)
        activeFolderIndex = safeFolder
    }

    val returnToLiveOfficeOnProcess: (Int) -> Unit = { divisionNumber ->
        processingDivisionOverride = divisionNumber.coerceIn(1, 6)
        activeFolderIndex = null
    }

    BackHandler(enabled = activeFolderIndex != null) {
        activeFolderIndex = null
    }

    LaunchedEffect(state.activeStep) {
        if (state.activeStep != lastKnownStep) {
            lastKnownStep = state.activeStep
            if (activeFolderIndex != null) {
                activeFolderIndex = when (state.activeStep) {
                    WorkflowStep.IDE -> 1
                    WorkflowStep.PILIH_IDE -> 2
                    WorkflowStep.NASKAH -> 3
                    WorkflowStep.CEK_NASKAH -> 4
                    WorkflowStep.PRODUKSI -> 5
                    WorkflowStep.CEK_VIDEO, WorkflowStep.POSTING, WorkflowStep.ANALISA -> 6
                }
            }
        }
    }

    LaunchedEffect(state.isMetaAiFullScreen) {
        if (state.isMetaAiFullScreen && activeFolderIndex != 5) {
            processingDivisionOverride = null
            activeFolderIndex = 5
        }
    }

    LaunchedEffect(state.pendingFlowSheetPrompt) {
        if (!state.pendingFlowSheetPrompt.isNullOrBlank()) {
            processingDivisionOverride = null
            activeFolderIndex = 5
        }
    }

    LaunchedEffect(
        processingDivisionOverride,
        state.activeStep,
        state.isLoading,
        state.isMergingVideo,
        state.isLoadingTrends,
        state.autoPromptRunning,
        state.showApiKeyDialog
    ) {
        if (processingDivisionOverride != null) {
            if (state.showApiKeyDialog) {
                processingDivisionOverride = null
            } else if (!state.isLoading && !state.isMergingVideo && !state.isLoadingTrends && !state.autoPromptRunning) {
                delay(650L)
                if (!state.isLoading && !state.isMergingVideo && !state.isLoadingTrends && !state.autoPromptRunning) {
                    processingDivisionOverride = null
                }
            }
        }
    }

    LaunchedEffect(activeFolderIndex) {
        if (activeFolderIndex != null) {
            isStudioConfigExpanded = true
            folderScrollState.scrollTo(0)
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = ObsidianBg,
        topBar = {
            Column(modifier = Modifier.fillMaxWidth()) {
                StudioTopAppBar(
                    state = state,
                    onBadgeClick = onOpenApiKeyDialog
                )
                activeFolderIndex?.let { folderIdx ->
                    FolderBackNavigationBar(
                        folderIndex = folderIdx,
                        onBackClick = { activeFolderIndex = null }
                    )
                }
            }
        }
    ) { innerPadding ->
        val activeScroll = if (activeFolderIndex == null) gridScrollState else folderScrollState
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(activeScroll)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (activeFolderIndex == null) {
                LiveOfficeStatusAndPreviewBar(
                    state = state,
                    activeDivisionNumber = activeDivisionNumber,
                    onOpenPreviewOrFinal = { openDivisionFolder(6) },
                    onOpenActiveDivision = { openDivisionFolder(activeDivisionNumber) },
                    onOpenApiKeyDialog = onOpenApiKeyDialog
                )

                OfficeSimulationCanvas(
                    activeStep = activeDivisionNumber,
                    modifier = Modifier.fillMaxWidth(),
                    onStationClick = openDivisionFolder
                )

                QuickDivisionActionRow(
                    activeDivisionNumber = activeDivisionNumber,
                    onQuickButtonClick = openDivisionFolder
                )

                AutoHybridModeSwitchCard(
                    enabled = state.autoHybridMode,
                    isDramaSeries = state.contentGoal == ContentGoal.DRAMA_SERIES,
                    episodeNumber = state.dramaSeriesProfile.episodeNumber.coerceAtLeast(1),
                    onToggle = onToggleAutoHybridMode
                )

                val homeMasterBlueprint = remember(
                    state.masterStoryBlueprint,
                    state.dramaSeriesProfile,
                    state.selectedGenre,
                    state.localMediaRefreshTick
                ) {
                    com.karyaflow.ai.data.remote.GeminiService.ensureMasterVisualAssetsFromState(
                        blueprint = state.masterStoryBlueprint,
                        profile = state.dramaSeriesProfile,
                        storyGenre = state.selectedGenre
                    )
                }
                if (homeMasterBlueprint != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = SlateNavy,
                        border = BorderStroke(1.dp, CardBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "RINGKASAN CERITA AKTIF (${homeMasterBlueprint.seriesTitle.uppercase()})",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = CyanGlow
                            )
                            if (homeMasterBlueprint.mainPremise.isNotBlank()) {
                                Text(
                                    text = homeMasterBlueprint.mainPremise,
                                    fontSize = 11.5.sp,
                                    lineHeight = 16.sp,
                                    color = CrispWhite,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (homeMasterBlueprint.mainLocation.isNotBlank()) {
                                Text(
                                    text = "Lokasi Utama: ${homeMasterBlueprint.mainLocation}",
                                    fontSize = 10.5.sp,
                                    color = CoolGray,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    MasterVisualAssetSheetSection(
                        blueprint = homeMasterBlueprint,
                        mediaRefreshTick = state.localMediaRefreshTick,
                        onCopyPromptText = onCopyPromptText,
                        onLaunchMasterAssetInGoogleFlow = onLaunchMasterAssetInGoogleFlow,
                        onImportMasterAssetImage = onImportMasterAssetImage,
                        onClearMasterAssetImage = onClearMasterAssetImage
                    )
                }
            } else {
                state.errorMessage?.let { error ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = StudioRed.copy(alpha = 0.14f),
                        border = BorderStroke(1.dp, StudioRed.copy(alpha = 0.55f))
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = error,
                                fontSize = 12.sp,
                                lineHeight = 17.sp,
                                color = Color(0xFFFCA5A5),
                                fontWeight = FontWeight.Medium
                            )
                            if (error.contains("GEMINI_API_KEY", ignoreCase = true) ||
                                error.contains("API Key", ignoreCase = true)
                            ) {
                                OutlinedButton(
                                    onClick = onOpenApiKeyDialog,
                                    modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, CyanGlow)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Key,
                                        contentDescription = null,
                                        tint = CyanGlow,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Masukkan Gemini API Key",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CyanGlow
                                    )
                                }
                            }
                        }
                    }
                }

                state.statusBanner?.let { banner ->
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = ElevatedIndigo,
                        border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.65f))
                    ) {
                        Text(
                            text = banner,
                            modifier = Modifier.padding(12.dp),
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = CrispWhite,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (state.isLoading) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        color = SlateNavy,
                        border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.6f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.5.dp,
                                color = CyanGlow
                            )
                            Text(
                                text = state.loadingMessage.ifBlank { "Memproses studio..." },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = CrispWhite
                            )
                        }
                    }
                }

                when (activeFolderIndex) {
                    1 -> {
                        val isDramaMode = state.selectedMode.contains("Drama", ignoreCase = true) ||
                            state.contentGoal == ContentGoal.DRAMA_SERIES
                        StudioSetupCard(
                            state = state,
                            expanded = isStudioConfigExpanded,
                            onToggleExpanded = { isStudioConfigExpanded = !isStudioConfigExpanded },
                            onSelectAspectRatio = onSelectAspectRatio,
                            onSelectGenre = onSelectGenre,
                            onUpdateDramaCastAndLocation = onUpdateDramaCastAndLocation,
                            onToggleIncludeBackgroundExtras = onToggleIncludeBackgroundExtras,
                            onGenerateDramaEpisode = { isNext ->
                                returnToLiveOfficeOnProcess(1)
                                onGenerateDramaEpisode(isNext)
                            },
                            onGenerateMasterBlueprint90 = {
                                returnToLiveOfficeOnProcess(1)
                                onGenerateMasterBlueprint90()
                            },
                            onSelectAudienceTarget = onSelectAudienceTarget,
                            onSelectSceneCount = onSelectSceneCount,
                            onSelectVoiceOption = onSelectVoiceOption,
                            onSelectContentGoal = onSelectContentGoal,
                            onUpdateSalesProductName = onUpdateSalesProductName,
                            onUpdateSalesBenefitPromo = onUpdateSalesBenefitPromo,
                            onUpdateSalesTargetProblem = onUpdateSalesTargetProblem,
                            onSelectNichePreset = onSelectNichePreset,
                            onUpdateCustomNiche = onUpdateCustomNiche,
                            onToggleDemoMode = onToggleDemoMode,
                            onOpenApiKeyDialog = onOpenApiKeyDialog,
                            onToggleAutoSelectBestIdea = onToggleAutoSelectBestIdea,
                            onUpdateWebhookUrl = onUpdateWebhookUrl,
                            onPickModelPhoto = onPickModelPhoto,
                            onClearModelPhoto = onClearModelPhoto,
                            onPickProductPhotos = onPickProductPhotos,
                            onRemoveProductPhoto = onRemoveProductPhoto,
                            onClearAllProductPhotos = onClearAllProductPhotos,
                            onCopyPromptText = onCopyPromptText,
                            onLaunchMasterAssetInGoogleFlow = onLaunchMasterAssetInGoogleFlow,
                            onImportMasterAssetImage = onImportMasterAssetImage,
                            onClearMasterAssetImage = onClearMasterAssetImage,
                            onSwitchSavedDramaProject = onSwitchSavedDramaProject,
                            onCreateNewSavedDramaProject = onCreateNewSavedDramaProject,
                            onDeleteSavedDramaProject = onDeleteSavedDramaProject
                        )

                    Button(
                        onClick = {
                            returnToLiveOfficeOnProcess(1)
                            if (isDramaMode) onGenerateMasterBlueprint90() else onStartDailyCycle()
                        },
                        enabled = !state.isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricIndigo,
                            contentColor = CrispWhite
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isDramaMode) {
                                if (state.masterStoryBlueprint == null) {
                                    "Buat Master Blueprint 90 Menit (90 Ep)"
                                } else {
                                    "Buat Ulang Master Blueprint 90 Menit (90 Ep)"
                                }
                            } else {
                                "Generate Ide & Konsep Cerita"
                            },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (state.ideas.isNotEmpty()) {
                        OutlinedButton(
                            onClick = {
                                onSelectWorkflowStep(WorkflowStep.PILIH_IDE)
                                activeFolderIndex = 2
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 44.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, CyanGlow)
                        ) {
                            Text(
                                text = "Buka Hasil (${state.ideas.size} Ide) di Folder 02 — Tren",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = CyanGlow
                            )
                        }
                    }

                    val folder01MasterBlueprint = remember(
                        state.masterStoryBlueprint,
                        state.dramaSeriesProfile,
                        state.selectedGenre,
                        state.localMediaRefreshTick
                    ) {
                        com.karyaflow.ai.data.remote.GeminiService.ensureMasterVisualAssetsFromState(
                            blueprint = state.masterStoryBlueprint,
                            profile = state.dramaSeriesProfile,
                            storyGenre = state.selectedGenre
                        )
                    }
                    if (folder01MasterBlueprint != null) {
                        MasterVisualAssetSheetSection(
                            blueprint = folder01MasterBlueprint,
                            mediaRefreshTick = state.localMediaRefreshTick,
                            onCopyPromptText = onCopyPromptText,
                            onLaunchMasterAssetInGoogleFlow = onLaunchMasterAssetInGoogleFlow,
                            onImportMasterAssetImage = onImportMasterAssetImage,
                            onClearMasterAssetImage = onClearMasterAssetImage
                        )
                    }
                }

                2 -> {
                    DivisionWorkspaceContainer {
                        TrendAnalysisFolderSection(
                            state = state,
                            onToggleTrendsFilterByNiche = onToggleTrendsFilterByNiche,
                            onRefreshTrendingTopics = {
                                returnToLiveOfficeOnProcess(2)
                                onRefreshTrendingTopics()
                            },
                            onStartCycle = {
                                returnToLiveOfficeOnProcess(2)
                                onStartDailyCycle()
                            },
                            onGenerateDramaEpisode = { isNext ->
                                returnToLiveOfficeOnProcess(2)
                                onGenerateDramaEpisode(isNext)
                            },
                            onGenerateMasterBlueprint90 = {
                                returnToLiveOfficeOnProcess(2)
                                onGenerateMasterBlueprint90()
                            },
                            onSelectIdea = { idea ->
                                returnToLiveOfficeOnProcess(3)
                                onSelectIdea(idea)
                            },
                            onCopyPromptText = onCopyPromptText,
                            onLaunchMasterAssetInGoogleFlow = onLaunchMasterAssetInGoogleFlow,
                            onImportMasterAssetImage = onImportMasterAssetImage,
                            onClearMasterAssetImage = onClearMasterAssetImage
                        )
                    }
                }

                3 -> {
                    DivisionWorkspaceContainer {
                        ScriptWriterFolderSection(
                            state = state,
                            onSelectIdea = { idea ->
                                returnToLiveOfficeOnProcess(3)
                                onSelectIdea(idea)
                            },
                            onGenerateDramaEpisode = { isNext ->
                                returnToLiveOfficeOnProcess(3)
                                onGenerateDramaEpisode(isNext)
                            },
                            onUpdateDramaStoryIdeaInput = onUpdateDramaStoryIdeaInput,
                            onStartNewDramaStory = onStartNewDramaStory,
                            onPrepareNextDramaEpisode = onPrepareNextDramaEpisode,
                            onGenerateActiveDramaEpisode = {
                                returnToLiveOfficeOnProcess(3)
                                onGenerateActiveDramaEpisode()
                            },
                            onGenerateMasterBlueprint90 = {
                                returnToLiveOfficeOnProcess(1)
                                onGenerateMasterBlueprint90()
                            },
                            onGenerateBatchDramaEpisodes = { startEp, count ->
                                returnToLiveOfficeOnProcess(3)
                                onGenerateBatchDramaEpisodes(startEp, count)
                            },
                            onActivateBlueprintEpisode = onActivateBlueprintEpisode,
                            onCopyPromptText = onCopyPromptText,
                            onOpenConceptFolder = {
                                onSelectWorkflowStep(WorkflowStep.IDE)
                                activeFolderIndex = 1
                            },
                            onOpenReviewFolder = {
                                onSelectWorkflowStep(WorkflowStep.CEK_NASKAH)
                                activeFolderIndex = 4
                            },
                            onLaunchMasterAssetInGoogleFlow = onLaunchMasterAssetInGoogleFlow,
                            onImportMasterAssetImage = onImportMasterAssetImage,
                            onClearMasterAssetImage = onClearMasterAssetImage
                        )
                    }
                }

                4 -> {
                    DivisionWorkspaceContainer {
                        ScriptCheckWorkspaceSection(
                            state = state,
                            onUpdateScriptScene = onUpdateScriptScene,
                            onUpdateDramaScriptScene = onUpdateDramaScriptScene,
                            onApproveScript = {
                                returnToLiveOfficeOnProcess(4)
                                onApproveScript()
                            },
                            onRegenerateScript = { note ->
                                returnToLiveOfficeOnProcess(4)
                                onRegenerateScript(note)
                            },
                            onRegenerateScriptLive = onRegenerateScriptLive,
                            onGenerateDramaEpisode = { isNext ->
                                returnToLiveOfficeOnProcess(4)
                                onGenerateDramaEpisode(isNext)
                            }
                        )
                    }
                }

                5 -> {
                    DivisionWorkspaceContainer {
                        ProductionWorkspaceSection(
                            state = state,
                            isSpeakingVo = isSpeakingVo,
                            onCopyPromptText = onCopyPromptText,
                            onSpeakVo = onSpeakVo,
                            onStopVo = onStopVo,
                            onShareSrt = onShareSrt,
                            onToggleFullScreenMetaAi = onToggleFullScreenMetaAi,
                            onConsumeAutoStartProduction = onConsumeAutoStartProduction,
                            onToggleAutoPrompt = onToggleAutoPrompt,
                            onSaveMetaAiLoginCredentials = onSaveMetaAiLoginCredentials,
                            onClearMetaAiLoginCredentials = onClearMetaAiLoginCredentials,
                            onResetProduction = onResetProduction,
                            onVideoReadyFromWebView = onVideoReadyFromWebView,
                            onOpenManualWebViewFilePicker = onOpenManualWebViewFilePicker,
                            onToggleAutoDriveBackup = onToggleAutoDriveBackup,
                            onPickDriveFolder = onPickDriveFolder,
                            onToggleBurnSubtitleOverlay = onToggleBurnSubtitleOverlay,
                            onMergeFinal30sVideo = {
                                returnToLiveOfficeOnProcess(5)
                                onMergeFinal30sVideo()
                            },
                            onProceedToVideoCheck = {
                                onProceedToVideoCheck()
                                activeFolderIndex = 6
                            },
                            onToggleAutoHybridMode = onToggleAutoHybridMode,
                            onSelectVoiceOption = onSelectVoiceOption,
                            onSelectBgmMood = onSelectBgmMood,
                            onSelectCustomBgmUri = onSelectCustomBgmUri,
                            onImportMasterAssetImage = onImportMasterAssetImage,
                            onClearMasterAssetImage = onClearMasterAssetImage,
                            onLaunchMasterAssetInGoogleFlow = onLaunchMasterAssetInGoogleFlow,
                            onConsumePendingFlowSheetPrompt = onConsumePendingFlowSheetPrompt,
                            onRefreshLocalVideos = onRefreshLocalClips
                        )
                    }
                }

                    6 -> {
                        DivisionWorkspaceContainer {
                            FinalExportFolderSection(
                                state = state,
                                onRefreshLocalClips = onRefreshLocalClips,
                                onToggleBurnSubtitleOverlay = onToggleBurnSubtitleOverlay,
                                onMergeFinal30sVideo = {
                                    returnToLiveOfficeOnProcess(5)
                                    onMergeFinal30sVideo()
                                },
                                onApproveVideo = {
                                    returnToLiveOfficeOnProcess(6)
                                    onApproveVideo()
                                },
                                onRepeatProduction = {
                                    onRepeatProduction()
                                    activeFolderIndex = 5
                                },
                                onToggleScheduleAutoUpload = onToggleScheduleAutoUpload,
                                onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                                onCopyBestCaption = onCopyBestCaption,
                                onTriggerSlotNow = onTriggerSlotNow,
                                onShareToPlatform = onShareToPlatform,
                                onProceedToAnalytics = onProceedToAnalytics,
                                onSaveAnalytics = onSaveAnalytics,
                                onStartNextCycle = {
                                    returnToLiveOfficeOnProcess(1)
                                    onStartDailyCycle()
                                },
                                onGenerateDramaEpisode = { isNext ->
                                    returnToLiveOfficeOnProcess(6)
                                    onGenerateDramaEpisode(isNext)
                                },
                                onResetProduction = onResetProduction,
                                onBackToGrid = { activeFolderIndex = null }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }

    if (state.showApiKeyDialog) {
        GeminiApiKeyDialog(
            savedCustomApiKey = state.savedCustomApiKey,
            hasActiveKey = state.hasApiKey,
            isDemoMode = state.isDemoMode,
            onDismiss = onDismissApiKeyDialog,
            onSaveApiKey = onSaveApiKey,
            onClearSavedApiKey = onClearSavedApiKey,
            onToggleDemoMode = onToggleDemoMode
        )
    }
}

@Composable
private fun GeminiApiKeyDialog(
    savedCustomApiKey: String,
    hasActiveKey: Boolean,
    isDemoMode: Boolean,
    onDismiss: () -> Unit,
    onSaveApiKey: (String) -> Unit,
    onClearSavedApiKey: () -> Unit,
    onToggleDemoMode: (Boolean) -> Unit
) {
    var apiKeyInput by remember(savedCustomApiKey) { mutableStateOf(savedCustomApiKey) }
    var showKey by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateNavy,
        titleContentColor = CrispWhite,
        textContentColor = CoolGray,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = CyanGlow,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "Masukkan Gemini API Key",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Simpan Gemini API Key secara permanen di perangkat (SharedPreferences) sebagai cadangan anti-reset agar Live AI langsung berjalan tanpa rebuild APK.",
                    fontSize = 12.sp,
                    lineHeight = 17.sp,
                    color = CoolGray
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (hasActiveKey) StudioEmerald.copy(alpha = 0.14f) else StudioAmber.copy(alpha = 0.14f),
                    border = BorderStroke(
                        1.dp,
                        if (hasActiveKey) StudioEmerald.copy(alpha = 0.55f) else StudioAmber.copy(alpha = 0.55f)
                    )
                ) {
                    Text(
                        text = when {
                            savedCustomApiKey.isNotBlank() -> "Status: Memakai kunci tersimpan di perangkat."
                            hasActiveKey -> "Status: Memakai BuildConfig.GEMINI_API_KEY bawaan APK."
                            else -> "Status: API Key belum tersedia. Tempelkan kunci AIza... Anda di bawah."
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CrispWhite
                    )
                }
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = { apiKeyInput = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Gemini API Key", fontSize = 12.sp) },
                    placeholder = { Text("AIzaSy...", fontSize = 12.sp) },
                    singleLine = true,
                    visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showKey) "Sembunyikan" else "Tampilkan",
                                tint = CoolGray
                            )
                        }
                    },
                    colors = studioTextFieldColors(),
                    shape = RoundedCornerShape(12.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Mode Demo Offline",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CrispWhite
                    )
                    Switch(
                        checked = isDemoMode,
                        onCheckedChange = { checked ->
                            onToggleDemoMode(checked)
                            if (checked) onDismiss()
                        },
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = StudioAmber,
                            checkedThumbColor = ObsidianBg,
                            uncheckedTrackColor = StudioEmerald,
                            uncheckedThumbColor = ObsidianBg
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSaveApiKey(apiKeyInput) },
                enabled = apiKeyInput.isNotBlank(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
            ) {
                Text("Simpan Kunci", fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (savedCustomApiKey.isNotBlank()) {
                    TextButton(onClick = {
                        apiKeyInput = ""
                        onClearSavedApiKey()
                    }) {
                        Text("Hapus", color = StudioRed, fontSize = 12.sp)
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text("Batal", color = CoolGray, fontSize = 12.sp)
                }
            }
        }
    )
}

private data class QuickDivisionButtonSpec(
    val number: Int,
    val code: String,
    val label: String,
    val accent: Color
)

private val QUICK_DIVISION_BUTTONS = listOf(
    QuickDivisionButtonSpec(1, "01", "Konsep", Color(0xFF06B6D4)),
    QuickDivisionButtonSpec(2, "02", "Tren", Color(0xFF10B981)),
    QuickDivisionButtonSpec(3, "03", "Naskah", Color(0xFF8B5CF6)),
    QuickDivisionButtonSpec(4, "04", "Review", Color(0xFFF59E0B)),
    QuickDivisionButtonSpec(5, "05", "Produksi", Color(0xFF4F46E5)),
    QuickDivisionButtonSpec(6, "06", "Final", Color(0xFFEF4444))
)

@Composable
private fun QuickDivisionActionRow(
    activeDivisionNumber: Int,
    onQuickButtonClick: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        QUICK_DIVISION_BUTTONS.forEach { spec ->
            val isSelected = spec.number == activeDivisionNumber
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 50.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onQuickButtonClick(spec.number) },
                shape = RoundedCornerShape(12.dp),
                color = if (isSelected) spec.accent.copy(alpha = 0.22f) else SlateNavy,
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) spec.accent else CardBorder
                )
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 3.dp, vertical = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = spec.code,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = spec.accent,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = spec.label,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CrispWhite,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

@Composable
private fun AutoHybridModeSwitchCard(
    enabled: Boolean,
    isDramaSeries: Boolean = false,
    episodeNumber: Int = 1,
    onToggle: (Boolean) -> Unit
) {
    val flowNums = listOf(1, 5, 6).joinToString(", ") { resolveGlobalSceneNumber(it, episodeNumber, isDramaSeries).toString() }
    val metaNums = listOf(2, 3, 4).joinToString(", ") { resolveGlobalSceneNumber(it, episodeNumber, isDramaSeries).toString() }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = SlateNavy,
        border = BorderStroke(
            width = 1.dp,
            color = if (enabled) CyanGlow.copy(alpha = 0.55f) else CardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(
                        color = if (enabled) CyanGlow.copy(alpha = 0.16f) else ElevatedIndigo,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .border(
                        width = 1.dp,
                        color = if (enabled) CyanGlow.copy(alpha = 0.5f) else CardBorder,
                        shape = RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = if (enabled) CyanGlow else CoolGray,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = "Auto Hybrid (Flow + Meta AI)",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = CrispWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (enabled) {
                        if (isDramaSeries) {
                            "Aktif (Ep $episodeNumber) · Adegan $flowNums → Google Flow · Adegan $metaNums → Meta AI"
                        } else {
                            "Aktif · Adegan 1, 5, 6 → Google Flow · Adegan 2, 3, 4 → Meta AI"
                        }
                    } else {
                        "Nonaktif · Semua adegan diarahkan ke Meta AI"
                    },
                    fontSize = 11.sp,
                    color = if (enabled) StudioEmerald else CoolGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = CyanGlow,
                    checkedThumbColor = ObsidianBg,
                    uncheckedTrackColor = ElevatedIndigo,
                    uncheckedThumbColor = CoolGray
                )
            )
        }
    }
}

@Composable
private fun LiveOfficeStatusAndPreviewBar(
    state: KaryaFlowUiState,
    activeDivisionNumber: Int,
    onOpenPreviewOrFinal: () -> Unit,
    onOpenActiveDivision: () -> Unit,
    onOpenApiKeyDialog: () -> Unit
) {
    val isBusy = state.isLoading || state.isMergingVideo || state.isLoadingTrends || state.autoPromptRunning
    val hasFinalResult = !state.finalVideoFileName.isNullOrBlank() ||
        !state.finalVideoUri.isNullOrBlank()
    val activeEmployeeLabel = when (activeDivisionNumber) {
        1 -> "01 Raka • Konsep"
        2 -> "02 Nadia • Tren"
        3 -> "03 Dimas • Naskah"
        4 -> "04 Sinta • Review"
        5 -> "05 Bima • Produksi"
        else -> "06 Tara • Final"
    }
    val hasError = !state.errorMessage.isNullOrBlank()
    val isFinalReady = !hasError && !isBusy && (hasFinalResult || activeDivisionNumber == 6)
    val accentColor = when {
        hasError -> StudioRed
        isBusy -> CyanGlow
        isFinalReady -> StudioEmerald
        else -> ElectricIndigo
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = when {
            hasError -> StudioRed.copy(alpha = 0.14f)
            isFinalReady -> StudioEmerald.copy(alpha = 0.12f)
            else -> SlateNavy
        },
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.6f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = CyanGlow
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .background(accentColor, CircleShape)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenActiveDivision() },
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    when {
                        hasError -> {
                            Text(
                                text = "PERHATIAN · $activeEmployeeLabel",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFFCA5A5),
                                maxLines = 1
                            )
                            Text(
                                text = state.errorMessage.orEmpty(),
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = Color(0xFFFCA5A5),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        isBusy -> {
                            Text(
                                text = "SEDANG BEKERJA · $activeEmployeeLabel",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = CyanGlow,
                                maxLines = 1
                            )
                            Text(
                                text = when {
                                    state.isMergingVideo -> state.loadingMessage.ifBlank { "Menggabungkan klip menjadi video final..." }
                                    state.isLoadingTrends -> "Mengambil Google Trends terbaru..."
                                    state.autoPromptRunning -> if (state.autoHybridMode) {
                                        "Antrean Auto Hybrid (Google Flow + Meta AI) sedang berjalan..."
                                    } else {
                                        "Antrean render Meta AI sedang berjalan..."
                                    }
                                    else -> state.loadingMessage.ifBlank { "Memproses studio..." }
                                },
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = CrispWhite,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        !state.statusBanner.isNullOrBlank() -> {
                            Text(
                                text = if (isFinalReady) {
                                    "SELESAI · $activeEmployeeLabel"
                                } else {
                                    "STATUS STUDIO · $activeEmployeeLabel"
                                },
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isFinalReady) StudioEmerald else CyanGlow,
                                maxLines = 1
                            )
                            Text(
                                text = state.statusBanner,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = CrispWhite,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        else -> {
                            Text(
                                text = "DENAH KANTOR LIVE · $activeEmployeeLabel",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = CyanGlow,
                                maxLines = 1
                            )
                            Text(
                                text = "Ketuk meja atau tombol 01–06 untuk membuka ruang divisi.",
                                fontSize = 11.sp,
                                color = CoolGray,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpenPreviewOrFinal() },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isFinalReady) StudioEmerald else ElevatedIndigo,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isFinalReady) StudioEmerald else CyanGlow.copy(alpha = 0.6f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Movie,
                            contentDescription = "Buka Pratinjau",
                            tint = if (isFinalReady) ObsidianBg else CyanGlow,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (hasFinalResult) "Hasil Final" else "Pratinjau",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isFinalReady) ObsidianBg else CrispWhite,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            if (hasError && (state.errorMessage.orEmpty().contains("GEMINI_API_KEY", ignoreCase = true) ||
                    state.errorMessage.orEmpty().contains("API Key", ignoreCase = true))
            ) {
                OutlinedButton(
                    onClick = onOpenApiKeyDialog,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 38.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CyanGlow)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Key,
                        contentDescription = null,
                        tint = CyanGlow,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Masukkan Gemini API Key",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CyanGlow
                    )
                }
            }
        }
    }
}

@Composable
private fun StudioTopAppBar(
    state: KaryaFlowUiState,
    onBadgeClick: () -> Unit
) {
    val aspectOption = AspectRatioOption.fromCode(state.selectedAspectRatio)

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SlateNavy,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(
                        brush = Brush.linearGradient(listOf(ElectricIndigo, CyanGlow)),
                        shape = RoundedCornerShape(11.dp)
                    )
                    .border(
                        width = 1.dp,
                        color = CyanGlow.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(11.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = null,
                    tint = CrispWhite,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "KARYAFLOW STUDIO",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.2.sp,
                    color = CrispWhite,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ElevatedIndigo,
                    border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.45f))
                ) {
                    Text(
                        text = "v1.0.23 • ${aspectOption.code}",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CoolGray,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .defaultMinSize(minHeight = 34.dp)
                    .clickable { onBadgeClick() },
                shape = RoundedCornerShape(10.dp),
                color = if (state.isDemoMode) StudioAmber.copy(alpha = 0.16f) else StudioEmerald.copy(alpha = 0.16f),
                border = BorderStroke(
                    width = 1.dp,
                    color = if (state.isDemoMode) StudioAmber.copy(alpha = 0.6f) else StudioEmerald.copy(alpha = 0.6f)
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(
                                color = if (state.isDemoMode) StudioAmber else StudioEmerald,
                                shape = CircleShape
                            )
                    )
                    Text(
                        text = if (state.isDemoMode) "Demo" else "Live AI",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (state.isDemoMode) StudioAmber else StudioEmerald,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudioSetupCard(
    state: KaryaFlowUiState,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onSelectAspectRatio: (String) -> Unit,
    onSelectGenre: (StoryGenre) -> Unit,
    onUpdateDramaCastAndLocation: (String, String, String, List<String>, String) -> Unit,
    onToggleIncludeBackgroundExtras: (Boolean) -> Unit,
    onGenerateDramaEpisode: (Boolean) -> Unit,
    onGenerateMasterBlueprint90: () -> Unit = {},
    onSelectAudienceTarget: (AudienceTarget) -> Unit,
    onSelectSceneCount: (Int) -> Unit,
    onSelectVoiceOption: (GeminiVoiceOption) -> Unit,
    onSelectContentGoal: (ContentGoal) -> Unit,
    onUpdateSalesProductName: (String) -> Unit,
    onUpdateSalesBenefitPromo: (String) -> Unit,
    onUpdateSalesTargetProblem: (String) -> Unit,
    onSelectNichePreset: (NichePreset) -> Unit,
    onUpdateCustomNiche: (String) -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onOpenApiKeyDialog: () -> Unit,
    onToggleAutoSelectBestIdea: (Boolean) -> Unit,
    onUpdateWebhookUrl: (String) -> Unit,
    onPickModelPhoto: () -> Unit,
    onClearModelPhoto: () -> Unit,
    onPickProductPhotos: () -> Unit,
    onRemoveProductPhoto: (String) -> Unit,
    onClearAllProductPhotos: () -> Unit,
    onCopyPromptText: (String, String) -> Unit = { _, _ -> },
    onLaunchMasterAssetInGoogleFlow: (MasterVisualAsset) -> Unit = {},
    onImportMasterAssetImage: (String, Uri) -> Unit = { _, _ -> },
    onClearMasterAssetImage: (String) -> Unit = {},
    onSwitchSavedDramaProject: (String) -> Unit = {},
    onCreateNewSavedDramaProject: () -> Unit = {},
    onDeleteSavedDramaProject: (String) -> Unit = {}
) {
    val aspectOption = AspectRatioOption.fromCode(state.selectedAspectRatio)
    val selectedMode = state.selectedMode
    val isDramaMode = selectedMode.contains("Drama", ignoreCase = true)
    val activeNiche = if (state.selectedNichePreset == NichePreset.CUSTOM.label) {
        state.customNicheText.ifBlank { NichePreset.TECH.label }
    } else {
        state.selectedNichePreset
    }
    val cardSummary = if (isDramaMode) {
        "Drama Series · ${aspectOption.code} · ${state.selectedGenre.label} · 6 Adegan × 10s = 60s"
    } else {
        "${state.contentGoal.label} · ${aspectOption.code} · $activeNiche · ${state.selectedSceneCount}x${state.sceneDurationSeconds}s"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = SlateNavy,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 44.dp)
                    .clickable { onToggleExpanded() },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(ElevatedIndigo, RoundedCornerShape(10.dp))
                            .border(1.dp, ElectricIndigo.copy(alpha = 0.5f), RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = CyanGlow,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "KONFIGURASI PRODUKSI",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = CyanGlow
                        )
                        Text(
                            text = cardSummary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = CrispWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Tutup konfigurasi" else "Buka konfigurasi",
                    tint = CoolGray
                )
            }

            androidx.compose.animation.AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (isDramaMode || state.savedProjects.isNotEmpty()) {
                        var pendingDeleteProject by remember { mutableStateOf<SavedDramaProjectSummary?>(null) }
                        pendingDeleteProject?.let { projToDelete ->
                            AlertDialog(
                                onDismissRequest = { pendingDeleteProject = null },
                                containerColor = SlateNavy,
                                titleContentColor = CrispWhite,
                                textContentColor = CoolGray,
                                title = {
                                    Text(
                                        text = "Hapus Proyek Serial?",
                                        fontWeight = FontWeight.Bold,
                                        color = CrispWhite
                                    )
                                },
                                text = {
                                    Text(
                                        text = "Hapus \"${projToDelete.seriesTitle}\" beserta seluruh gambar Master Character/Location dan klip episode terisolasinya? Proyek lain tidak terpengaruh.",
                                        fontSize = 13.sp,
                                        color = CoolGray
                                    )
                                },
                                confirmButton = {
                                    Button(
                                        onClick = {
                                            val id = projToDelete.projectId
                                            pendingDeleteProject = null
                                            onDeleteSavedDramaProject(id)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = StudioRed, contentColor = CrispWhite)
                                    ) {
                                        Text("Hapus Proyek", fontWeight = FontWeight.Bold)
                                    }
                                },
                                dismissButton = {
                                    TextButton(onClick = { pendingDeleteProject = null }) {
                                        Text("Batal", color = CoolGray)
                                    }
                                }
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                SectionMiniLabel("PROYEK SERIAL TERSIMPAN (${state.savedProjects.size})")
                                Surface(
                                    modifier = Modifier.clickable { onCreateNewSavedDramaProject() },
                                    shape = RoundedCornerShape(8.dp),
                                    color = ElevatedIndigo,
                                    border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.7f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Add,
                                            contentDescription = null,
                                            tint = CyanGlow,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Proyek Baru",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = CyanGlow
                                        )
                                    }
                                }
                            }

                            if (state.savedProjects.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = StudioInputBg,
                                    border = BorderStroke(1.dp, CardBorder)
                                ) {
                                    Text(
                                        text = "Belum ada serial tersimpan. Setiap serial memiliki folder Master & Episode terisolasi otomatis.",
                                        modifier = Modifier.padding(10.dp),
                                        fontSize = 11.sp,
                                        color = CoolGray
                                    )
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    state.savedProjects.forEach { proj ->
                                        val isActiveProj = proj.projectId == state.activeProjectId
                                        val genreLabel = runCatching {
                                            StoryGenre.fromName(proj.genreName).label
                                        }.getOrDefault("Drama")
                                        Surface(
                                            modifier = Modifier
                                                .width(205.dp)
                                                .clickable {
                                                    if (!isActiveProj) {
                                                        onSwitchSavedDramaProject(proj.projectId)
                                                    }
                                                },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isActiveProj) ElevatedIndigo else StudioInputBg,
                                            border = BorderStroke(
                                                width = if (isActiveProj) 1.5.dp else 1.dp,
                                                color = if (isActiveProj) CyanGlow else CardBorder
                                            )
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(5.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = if (isActiveProj) StudioEmerald.copy(alpha = 0.2f) else ObsidianBg.copy(alpha = 0.6f),
                                                        border = BorderStroke(
                                                            1.dp,
                                                            if (isActiveProj) StudioEmerald else CardBorder
                                                        )
                                                    ) {
                                                        Text(
                                                            text = if (isActiveProj) "AKTIF · Ep #${proj.activeEpisodeNumber}" else "Ep #${proj.activeEpisodeNumber}",
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                            fontSize = 9.sp,
                                                            fontWeight = FontWeight.ExtraBold,
                                                            color = if (isActiveProj) StudioEmerald else CoolGray
                                                        )
                                                    }
                                                    Icon(
                                                        imageVector = Icons.Rounded.DeleteOutline,
                                                        contentDescription = "Hapus proyek",
                                                        tint = CoolGray,
                                                        modifier = Modifier
                                                            .size(16.dp)
                                                            .clickable { pendingDeleteProject = proj }
                                                    )
                                                }
                                                Text(
                                                    text = proj.seriesTitle.ifBlank { "Proyek Drama Baru" },
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = CrispWhite,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "$genreLabel · ${proj.savedAssetCount}/${proj.totalAssetCount} Master Sheet",
                                                    fontSize = 10.sp,
                                                    color = if (proj.savedAssetCount > 0) CyanGlow else CoolGray,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 1. Mode Produksi (3 interactive thumb-friendly cards)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionMiniLabel("MODE PRODUKSI")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ContentGoal.entries.forEach { goal ->
                                val isSelected = state.contentGoal == goal
                                val icon = when (goal) {
                                    ContentGoal.EDUCATION_VIRAL -> Icons.Rounded.AutoAwesome
                                    ContentGoal.SALES_AFFILIATE -> Icons.Rounded.ShoppingBag
                                    ContentGoal.DRAMA_SERIES -> Icons.Rounded.Movie
                                }
                                val titleText = when (goal) {
                                    ContentGoal.EDUCATION_VIRAL -> "Kreator"
                                    ContentGoal.SALES_AFFILIATE -> "Affiliate"
                                    ContentGoal.DRAMA_SERIES -> "Drama 1M"
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 62.dp)
                                        .clickable { onSelectContentGoal(goal) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) ElevatedIndigo else StudioInputBg,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) ElectricIndigo else CardBorder
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = if (isSelected) CyanGlow else CoolGray,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = titleText,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                            color = if (isSelected) CrispWhite else CoolGray,
                                            textAlign = TextAlign.Center,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 2. Orientasi Layar (9:16 vs 16:9 with ratio icons)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionMiniLabel("ORIENTASI LAYAR")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AspectRatioOption.entries.forEach { ratioOpt ->
                                val isSelected = state.selectedAspectRatio == ratioOpt.code
                                val isVertical = ratioOpt == AspectRatioOption.VERTICAL_9_16
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 52.dp)
                                        .clickable { onSelectAspectRatio(ratioOpt.code) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) ElevatedIndigo else StudioInputBg,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) ElectricIndigo else CardBorder
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isVertical) {
                                                Icons.Rounded.StayCurrentPortrait
                                            } else {
                                                Icons.Rounded.StayCurrentLandscape
                                            },
                                            contentDescription = null,
                                            tint = if (isSelected) CyanGlow else CoolGray,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Column {
                                            Text(
                                                text = ratioOpt.shortLabel,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) CrispWhite else CoolGray,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = if (isVertical) "TikTok / Reels" else "YouTube / Wide",
                                                fontSize = 10.sp,
                                                color = CoolGray,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 3. Target Pasar (ID vs Global EN)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionMiniLabel("TARGET PASAR & BAHASA")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AudienceTarget.entries.forEach { target ->
                                val isSelected = state.audienceTarget == target
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 48.dp)
                                        .clickable { onSelectAudienceTarget(target) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isSelected) ElevatedIndigo else StudioInputBg,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) ElectricIndigo else CardBorder
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Public,
                                            contentDescription = null,
                                            tint = if (isSelected) CyanGlow else CoolGray,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = target.shortLabel,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                            color = if (isSelected) CrispWhite else CoolGray,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 4. Genre Film / Drama (HANYA untuk mode Drama Series)
                    androidx.compose.animation.AnimatedVisibility(visible = isDramaMode) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionMiniLabel("GENRE FILM & GAYA MUSIK DRAMA")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                StoryGenre.entries.forEach { genre ->
                                    val isSelected = state.selectedGenre == genre
                                    Surface(
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 44.dp)
                                            .clickable { onSelectGenre(genre) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isSelected) ElevatedIndigo else StudioInputBg,
                                        border = BorderStroke(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) ElectricIndigo else CardBorder
                                        )
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = genre.label,
                                                fontSize = 12.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                color = if (isSelected) CrispWhite else CoolGray,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 5. Durasi Serial Drama (Terkunci 60 Detik) vs Durasi & Jumlah Scene Reguler
                    androidx.compose.animation.AnimatedVisibility(visible = isDramaMode) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionMiniLabel("DURASI SERIAL (TERKUNCI 60 DETIK)")
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = ElevatedIndigo,
                                border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.6f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 11.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Terkunci: 6 Adegan × 10 Detik = 60 Detik",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CyanGlow
                                    )
                                    Text(
                                        text = "Dialog aktor langsung Meta AI + VO kondisional per adegan (VO global nonaktif)",
                                        fontSize = 11.sp,
                                        color = CrispWhite.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                    }

                    androidx.compose.animation.AnimatedVisibility(visible = !isDramaMode) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionMiniLabel("DURASI & JUMLAH SCENE (${state.selectedSceneCount * state.sceneDurationSeconds} DETIK)")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SCENE_COUNT_OPTIONS.forEach { count ->
                                    val isSelected = state.selectedSceneCount == count
                                    Surface(
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 44.dp)
                                            .clickable { onSelectSceneCount(count) },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (isSelected) ElevatedIndigo else StudioInputBg,
                                        border = BorderStroke(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) ElectricIndigo else CardBorder
                                        )
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "$count Scene (${count * 5}s)",
                                                fontSize = 12.sp,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                                color = if (isSelected) CrispWhite else CoolGray,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 6. Suara Narator & Voice-Over Gemini TTS (Aktif untuk Drama Series Ep 1 Hook, Konten Biasa & Jualan)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        SectionMiniLabel(
                            if (isDramaMode) "SUARA NARATOR DRAMA & VOICE-OVER GEMINI" else "SUARA VOICE-OVER GEMINI"
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GeminiVoiceOption.entries.forEach { voice ->
                                val isSelected = state.selectedVoiceOption == voice
                                Surface(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 44.dp)
                                        .clickable { onSelectVoiceOption(voice) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) ElevatedIndigo else StudioInputBg,
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) CyanGlow else CardBorder
                                    )
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = voice.label,
                                            fontSize = 12.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                            color = if (isSelected) CrispWhite else CoolGray,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 7. Multi-Cast Character Bible, Latar Lokasi & Background Extras (HANYA Drama Series)
                    androidx.compose.animation.AnimatedVisibility(visible = isDramaMode) {
                        val profile = state.dramaSeriesProfile
                        val editableCast = List(maxOf(3, profile.castMembers.size.coerceAtMost(5))) { idx ->
                            profile.castMembers.getOrElse(idx) { "" }
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = StudioInputBg,
                            border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.7f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Multi-Cast Character Bible & Latar Lokasi",
                                        modifier = Modifier.weight(1f),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CrispWhite
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = StudioAmber
                                    ) {
                                        Text(
                                            text = "Ep #${profile.episodeNumber}",
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = ObsidianBg
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = profile.seriesTitle,
                                    onValueChange = {
                                        onUpdateDramaCastAndLocation(
                                            it,
                                            profile.synopsis,
                                            profile.mainLocation,
                                            profile.castMembers,
                                            profile.characterBible
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Judul Serial", fontSize = 12.sp) },
                                    placeholder = { Text("Kosongkan agar Gemini merancang judul otomatis", fontSize = 12.sp) },
                                    singleLine = true,
                                    colors = studioTextFieldColors(),
                                    shape = RoundedCornerShape(12.dp)
                                )

                                OutlinedTextField(
                                    value = profile.synopsis,
                                    onValueChange = {
                                        onUpdateDramaCastAndLocation(
                                            profile.seriesTitle,
                                            it,
                                            profile.mainLocation,
                                            profile.castMembers,
                                            profile.characterBible
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Sinopsis Episode Ini", fontSize = 12.sp) },
                                    placeholder = { Text("Ringkasan konflik utama episode...", fontSize = 12.sp) },
                                    minLines = 2,
                                    colors = studioTextFieldColors(),
                                    shape = RoundedCornerShape(12.dp)
                                )

                                OutlinedTextField(
                                    value = profile.mainLocation,
                                    onValueChange = {
                                        onUpdateDramaCastAndLocation(
                                            profile.seriesTitle,
                                            profile.synopsis,
                                            it,
                                            profile.castMembers,
                                            profile.characterBible
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Latar Lokasi Utama (Inggris · Tetap Ep 1–dst)", fontSize = 11.sp) },
                                    placeholder = { Text("Otomatis diisi AI (atau isi set lokasi utama)", fontSize = 11.sp) },
                                    singleLine = true,
                                    colors = studioTextFieldColors(),
                                    shape = RoundedCornerShape(12.dp)
                                )

                                SectionMiniLabel("PEMERAN TETAP (${profile.castMembers.size.coerceAtLeast(3)}–5 TOKOH)")

                                editableCast.forEachIndexed { idx, castValue ->
                                    val roleHint = when (idx) {
                                        0 -> "Tokoh Utama 1 (Nama, usia, rambut, pakaian)"
                                        1 -> "Tokoh Utama 2 (Nama, usia, rambut, pakaian)"
                                        2 -> "Tokoh Pendukung / Antagonis (Nama, pakaian)"
                                        else -> "Tokoh Tambahan ${idx + 1} (Opsional)"
                                    }
                                    OutlinedTextField(
                                        value = castValue,
                                        onValueChange = { nextVal ->
                                            val updatedList = editableCast.toMutableList().apply {
                                                set(idx, nextVal)
                                            }
                                            onUpdateDramaCastAndLocation(
                                                profile.seriesTitle,
                                                profile.synopsis,
                                                profile.mainLocation,
                                                updatedList,
                                                profile.characterBible
                                            )
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text(roleHint, fontSize = 11.sp) },
                                        placeholder = { Text("Otomatis diisi AI saat Buat Episode 1", fontSize = 11.sp) },
                                        singleLine = true,
                                        colors = studioTextFieldColors(),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Sertakan Aktor Figuran Realistis",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = CrispWhite
                                        )
                                        Text(
                                            text = "Background extras alami di latar blur tanpa mencuri fokus",
                                            fontSize = 10.sp,
                                            color = CoolGray
                                        )
                                    }
                                    Switch(
                                        checked = profile.includeBackgroundExtras,
                                        onCheckedChange = onToggleIncludeBackgroundExtras,
                                        colors = SwitchDefaults.colors(
                                            checkedTrackColor = ElectricIndigo,
                                            checkedThumbColor = CrispWhite,
                                            uncheckedTrackColor = SlateNavy,
                                            uncheckedThumbColor = CoolGray
                                        )
                                    )
                                }

                                if (profile.lastCliffhangerSummary.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = StudioAmber.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, StudioAmber.copy(alpha = 0.5f))
                                    ) {
                                        Text(
                                            text = "Cliffhanger Ep ${profile.episodeNumber}: ${profile.lastCliffhangerSummary}",
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(10.dp),
                                            fontSize = 11.sp,
                                            color = CrispWhite
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onGenerateMasterBlueprint90,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 46.dp),
                                        enabled = !state.isLoading,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = CyanGlow,
                                            contentColor = ObsidianBg
                                        )
                                    ) {
                                        Text(
                                            text = if (state.masterStoryBlueprint == null) {
                                                "Buat Master Blueprint 90 Menit (90 Ep)"
                                            } else {
                                                "Buat Ulang Master Blueprint 90 Menit"
                                            },
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1
                                        )
                                    }

                                    OutlinedButton(
                                        onClick = { onGenerateDramaEpisode(false) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 44.dp),
                                        enabled = !state.isLoading,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, ElectricIndigo)
                                    ) {
                                        Text(
                                            text = "Buat Cepat Judul & Episode 1 Langsung",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = CrispWhite,
                                            maxLines = 1
                                        )
                                    }

                                    if (profile.seriesTitle.isNotBlank() ||
                                        profile.characterBible.isNotBlank() ||
                                        profile.mainLocation.isNotBlank() ||
                                        profile.castMembers.isNotEmpty()
                                    ) {
                                        OutlinedButton(
                                            onClick = { onGenerateDramaEpisode(true) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .defaultMinSize(minHeight = 46.dp),
                                            enabled = !state.isLoading,
                                            shape = RoundedCornerShape(12.dp),
                                            border = BorderStroke(1.dp, CyanGlow)
                                        ) {
                                            Text(
                                                text = "Lanjut Otomatis Episode ${profile.episodeNumber + 1}",
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = CyanGlow,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // MasterVisualAssetSheetSection ditampilkan terpisah tepat di bawah ringkasan konsep & konfigurasi Folder 01

                    // 8. Brief Produk (HANYA Konten Jualan / Affiliate)
                    androidx.compose.animation.AnimatedVisibility(visible = !isDramaMode && state.contentGoal == ContentGoal.SALES_AFFILIATE) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = StudioInputBg,
                            border = BorderStroke(1.dp, CardBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                SectionMiniLabel("DETAIL PRODUK & PROMO")
                                OutlinedTextField(
                                    value = state.salesProductName,
                                    onValueChange = onUpdateSalesProductName,
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Nama Produk / Jasa", fontSize = 12.sp) },
                                    placeholder = { Text("Contoh: TWS Bass / Servis HP", fontSize = 12.sp) },
                                    singleLine = true,
                                    colors = studioTextFieldColors(),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                OutlinedTextField(
                                    value = state.salesMainBenefitPromo,
                                    onValueChange = onUpdateSalesBenefitPromo,
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Keunggulan Utama / Promo", fontSize = 12.sp) },
                                    placeholder = { Text("Contoh: Gratis jemput & garansi resmi", fontSize = 12.sp) },
                                    singleLine = true,
                                    colors = studioTextFieldColors(),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                OutlinedTextField(
                                    value = state.salesTargetProblem,
                                    onValueChange = onUpdateSalesTargetProblem,
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Target Pembeli / Masalah", fontSize = 12.sp) },
                                    placeholder = { Text("Contoh: Suara kurang jernih saat meeting", fontSize = 12.sp) },
                                    singleLine = true,
                                    colors = studioTextFieldColors(),
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }
                        }
                    }

                    // 9. Referensi Visual (Foto Model & Produk - HANYA untuk Konten Biasa & Konten Jualan)
                    androidx.compose.animation.AnimatedVisibility(visible = !isDramaMode) {
                        ReferenceUploadSlotsSection(
                            contentGoal = state.contentGoal,
                            modelPhotoUri = state.modelPhotoUri,
                            productPhotoUris = state.productPhotoUris,
                            onPickModelPhoto = onPickModelPhoto,
                            onClearModelPhoto = onClearModelPhoto,
                            onPickProductPhotos = onPickProductPhotos,
                            onRemoveProductPhoto = onRemoveProductPhoto,
                            onClearAllProductPhotos = onClearAllProductPhotos
                        )
                    }

                    // 10. Topik / Niche Konten (HANYA untuk Konten Biasa & Konten Jualan)
                    androidx.compose.animation.AnimatedVisibility(visible = !isDramaMode) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionMiniLabel("NICHE & TOPIK KONTEN")
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                NichePreset.entries.forEach { preset ->
                                    val selected = state.selectedNichePreset == preset.label
                                    FilterChip(
                                        selected = selected,
                                        onClick = { onSelectNichePreset(preset) },
                                        modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                                        label = {
                                            Text(
                                                text = preset.label,
                                                fontSize = 12.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = ElevatedIndigo,
                                            selectedLabelColor = CrispWhite,
                                            containerColor = StudioInputBg,
                                            labelColor = CoolGray
                                        ),
                                        border = FilterChipDefaults.filterChipBorder(
                                            enabled = true,
                                            selected = selected,
                                            borderColor = CardBorder,
                                            selectedBorderColor = ElectricIndigo
                                        )
                                    )
                                }
                            }

                            if (state.selectedNichePreset == NichePreset.CUSTOM.label) {
                                OutlinedTextField(
                                    value = state.customNicheText,
                                    onValueChange = onUpdateCustomNiche,
                                    modifier = Modifier.fillMaxWidth(),
                                    label = { Text("Custom Niche", fontSize = 12.sp) },
                                    placeholder = { Text("Misal: Review Kopi Lokal & Cafe", fontSize = 12.sp) },
                                    singleLine = true,
                                    colors = studioTextFieldColors(),
                                    shape = RoundedCornerShape(12.dp)
                                )
                            }
                        }
                    }

                    // 11. Pengaturan Otomatis & Webhook
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = StudioInputBg,
                        border = BorderStroke(1.dp, CardBorder)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Auto-Kurasi Ide Terbaik",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CrispWhite
                                    )
                                    Text(
                                        text = "Otomatis memilih skor tren tertinggi",
                                        fontSize = 11.sp,
                                        color = CoolGray
                                    )
                                }
                                Switch(
                                    checked = state.autoSelectBestIdea,
                                    onCheckedChange = onToggleAutoSelectBestIdea,
                                    colors = SwitchDefaults.colors(
                                        checkedTrackColor = ElectricIndigo,
                                        checkedThumbColor = CrispWhite,
                                        uncheckedTrackColor = SlateNavy,
                                        uncheckedThumbColor = CoolGray
                                    )
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (state.isDemoMode) "Mode Preview Offline" else "Gemini AI Live",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CrispWhite
                                    )
                                    Text(
                                        text = if (state.isDemoMode) "Simulasi lokal cepat" else "Terhubung langsung ke Gemini",
                                        fontSize = 11.sp,
                                        color = CoolGray
                                    )
                                }
                                Switch(
                                    checked = state.isDemoMode,
                                    onCheckedChange = onToggleDemoMode,
                                    colors = SwitchDefaults.colors(
                                        checkedTrackColor = StudioAmber,
                                        checkedThumbColor = ObsidianBg,
                                        uncheckedTrackColor = StudioEmerald,
                                        uncheckedThumbColor = ObsidianBg
                                    )
                                )
                            }

                            OutlinedButton(
                                onClick = onOpenApiKeyDialog,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 42.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.6f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = CyanGlow,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (state.hasApiKey) {
                                        "Pengaturan Gemini API Key (Live AI Aktif)"
                                    } else {
                                        "Atur Gemini API Key (Live AI)"
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CyanGlow
                                )
                            }

                            OutlinedTextField(
                                value = state.webhookUrl,
                                onValueChange = onUpdateWebhookUrl,
                                modifier = Modifier.fillMaxWidth(),
                                label = { Text("Webhook URL (Make.com / n8n · Opsional)", fontSize = 11.sp) },
                                placeholder = { Text("https://hook.eu1.make.com/...", fontSize = 11.sp) },
                                singleLine = true,
                                colors = studioTextFieldColors(),
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FolderBackNavigationBar(
    folderIndex: Int,
    onBackClick: () -> Unit
) {
    val folderNumber: String
    val folderTitle: String
    val folderSubtitle: String
    val accent: Color
    when (folderIndex) {
        1 -> {
            folderNumber = "01"
            folderTitle = "KARYAWAN KONSEP"
            folderSubtitle = "Divisi Ide & Riset Kreatif"
            accent = CyanGlow
        }
        2 -> {
            folderNumber = "02"
            folderTitle = "KARYAWAN TREN"
            folderSubtitle = "Divisi Riset & Analisis Tren"
            accent = StudioEmerald
        }
        3 -> {
            folderNumber = "03"
            folderTitle = "KARYAWAN NASKAH"
            folderSubtitle = "Divisi Penulis Skenario"
            accent = Color(0xFFA855F7)
        }
        4 -> {
            folderNumber = "04"
            folderTitle = "KARYAWAN REVIEW"
            folderSubtitle = "Divisi Kalibrasi & Kurasi"
            accent = StudioAmber
        }
        5 -> {
            folderNumber = "05"
            folderTitle = "KARYAWAN PRODUKSI"
            folderSubtitle = "Divisi Render & Voice-Over"
            accent = ElectricIndigo
        }
        else -> {
            folderNumber = "06"
            folderTitle = "KARYAWAN FINAL"
            folderSubtitle = "Divisi Ekspor & Publikasi"
            accent = StudioRed
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SlateNavy,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onBackClick),
                shape = RoundedCornerShape(10.dp),
                color = ElevatedIndigo,
                border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.55f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Kembali",
                        tint = CyanGlow,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Kembali",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = CyanGlow,
                        maxLines = 1
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$folderNumber. $folderTitle",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = CrispWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = folderSubtitle,
                    fontSize = 10.sp,
                    color = CoolGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DivisionWorkspaceContainer(
    content: @Composable () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = SlateNavy,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            content()
        }
    }
}

@Composable
private fun SectionMiniLabel(text: String) {
    Text(
        text = text,
        fontSize = 10.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.8.sp,
        color = CoolGray
    )
}

@Composable
private fun ReferenceUploadSlotsSection(
    contentGoal: ContentGoal,
    modelPhotoUri: String?,
    productPhotoUris: List<String>,
    onPickModelPhoto: () -> Unit,
    onClearModelPhoto: () -> Unit,
    onPickProductPhotos: () -> Unit,
    onRemoveProductPhoto: (String) -> Unit,
    onClearAllProductPhotos: () -> Unit
) {
    val isSales = contentGoal == ContentGoal.SALES_AFFILIATE
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
            color = StudioInputBg,
            border = BorderStroke(1.dp, if (modelPhotoUri != null) ElectricIndigo else CardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Face,
                        contentDescription = null,
                        tint = CyanGlow,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Foto Model (Opsional)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CrispWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = "Kunci wajah di seluruh scene",
                    fontSize = 10.sp,
                    color = CoolGray
                )

                val modelBitmap = rememberUriThumbnail(modelPhotoUri)
                if (modelBitmap != null) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Image(
                            bitmap = modelBitmap,
                            contentDescription = "Foto Model Referensi",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(84.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .clickable { onClearModelPhoto() },
                            shape = RoundedCornerShape(8.dp),
                            color = ObsidianBg.copy(alpha = 0.85f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Hapus foto model",
                                tint = CrispWhite,
                                modifier = Modifier
                                    .padding(4.dp)
                                    .size(14.dp)
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onPickModelPhoto,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 40.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CardBorder)
                    ) {
                        Text("Ganti Foto", fontSize = 11.sp, color = CrispWhite, maxLines = 1)
                    }
                } else {
                    OutlinedButton(
                        onClick = onPickModelPhoto,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CardBorder)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = null,
                            tint = CyanGlow,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pilih Foto", fontSize = 11.sp, color = CrispWhite, maxLines = 1)
                    }
                }
            }
        }

        if (isSales) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                color = StudioInputBg,
                border = BorderStroke(1.dp, if (productPhotoUris.isNotEmpty()) ElectricIndigo else CardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Inventory2,
                            contentDescription = null,
                            tint = CyanGlow,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Foto Produk (1–3)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = CrispWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = "Terpasang ${productPhotoUris.size}/3 foto asli",
                        fontSize = 10.sp,
                        color = if (productPhotoUris.isNotEmpty()) StudioEmerald else CoolGray
                    )

                    if (productPhotoUris.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            productPhotoUris.take(3).forEachIndexed { idx, uriStr ->
                                val thumb = rememberUriThumbnail(uriStr)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(64.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(SlateNavy)
                                ) {
                                    if (thumb != null) {
                                        Image(
                                            bitmap = thumb,
                                            contentDescription = "Produk ${idx + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                    Surface(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(2.dp)
                                            .clickable { onRemoveProductPhoto(uriStr) },
                                        shape = RoundedCornerShape(6.dp),
                                        color = ObsidianBg.copy(alpha = 0.85f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Hapus foto produk",
                                            tint = CrispWhite,
                                            modifier = Modifier
                                                .padding(2.dp)
                                                .size(12.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (productPhotoUris.size < 3) {
                                OutlinedButton(
                                    onClick = onPickProductPhotos,
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 40.dp),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, CardBorder)
                                ) {
                                    Text("+ Tambah", fontSize = 10.sp, color = CrispWhite, maxLines = 1)
                                }
                            }
                            OutlinedButton(
                                onClick = onClearAllProductPhotos,
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 40.dp),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, CardBorder)
                            ) {
                                Text("Hapus", fontSize = 10.sp, color = CoolGray, maxLines = 1)
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = onPickProductPhotos,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 44.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, CardBorder)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = null,
                                tint = CyanGlow,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Pilih Foto", fontSize = 11.sp, color = CrispWhite, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberUriThumbnail(uriString: String?): ImageBitmap? {
    val context = LocalContext.current
    return remember(uriString) {
        if (uriString.isNullOrBlank()) return@remember null
        runCatching {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            context.contentResolver.openInputStream(Uri.parse(uriString))?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
            }
        }.getOrNull()
    }
}
