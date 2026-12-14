package com.karyaflow.ai

import android.Manifest
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.ValueCallback
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.karyaflow.ai.schedule.DailyScheduleManager
import com.karyaflow.ai.ui.KaryaFlowDashboardScreen
import com.karyaflow.ai.ui.KaryaFlowViewModel
import com.karyaflow.ai.ui.theme.KaryaFlowTheme
import com.karyaflow.ai.util.VoiceOverPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class MainActivity : ComponentActivity() {

    private val viewModel: KaryaFlowViewModel by viewModels {
        val container = (application as KaryaFlowApplication).container
        KaryaFlowViewModel.Factory(
            repository = container.repository,
            videoManager = container.videoProductionManager,
            scheduleManager = container.dailyScheduleManager
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        handleScheduleIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            val voiceOverPlayer = remember { VoiceOverPlayer(this, viewModel.geminiService) }
            val isSpeakingVo by voiceOverPlayer.isSpeaking.collectAsStateWithLifecycle()

            DisposableEffect(Unit) {
                onDispose {
                    voiceOverPlayer.release()
                }
            }

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) {
                viewModel.refreshLocalVideos()
                viewModel.refreshScheduleStatus()
            }

            LaunchedEffect(Unit) {
                val permissions = buildList {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        add(Manifest.permission.READ_MEDIA_VIDEO)
                        add(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        add(Manifest.permission.READ_EXTERNAL_STORAGE)
                        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                            add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                        }
                    }
                }.toTypedArray()
                permissionLauncher.launch(permissions)
            }

            val driveFolderLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocumentTree()
            ) { uri ->
                if (uri != null) {
                    runCatching {
                        contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                                Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        )
                    }
                }
                viewModel.saveDriveTreeUri(uri)
            }

            val scope = rememberCoroutineScope()

            val modelPhotoPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.GetContent()
            ) { uri ->
                if (uri != null) {
                    scope.launch {
                        val savedUri = copyScaledImageToRefsDir(uri, "model_ref")
                        if (savedUri != null) {
                            viewModel.setModelPhotoUri(savedUri.toString())
                        }
                    }
                }
            }

            val productPhotosPickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.GetMultipleContents()
            ) { uris ->
                if (uris.isNotEmpty()) {
                    scope.launch {
                        val remainingSlots = (3 - state.productPhotoUris.size).coerceAtLeast(1)
                        val saved = uris.take(remainingSlots).mapIndexedNotNull { idx, uri ->
                            copyScaledImageToRefsDir(uri, "product_ref_${System.currentTimeMillis()}_$idx")?.toString()
                        }
                        if (saved.isNotEmpty()) {
                            viewModel.addProductPhotoUris(saved)
                        }
                    }
                }
            }

            var pendingWebViewFileCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
            val manualWebViewFilePickerLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.GetMultipleContents()
            ) { uris ->
                val callback = pendingWebViewFileCallback
                pendingWebViewFileCallback = null
                if (callback != null) {
                    callback.onReceiveValue(if (uris.isNotEmpty()) uris.toTypedArray() else null)
                }
            }

            KaryaFlowTheme {
                KaryaFlowDashboardScreen(
                    state = state,
                    isSpeakingVo = isSpeakingVo,
                    onSelectAspectRatio = viewModel::selectAspectRatio,
                    onSelectGenre = viewModel::selectGenre,
                    onUpdateDramaSeriesProfile = viewModel::updateDramaSeriesProfile,
                    onUpdateDramaCastAndLocation = viewModel::updateDramaCastAndLocation,
                    onToggleIncludeBackgroundExtras = viewModel::toggleIncludeBackgroundExtras,
                    onGenerateDramaEpisode = viewModel::generateDramaEpisode,
                    onUpdateDramaStoryIdeaInput = viewModel::updateDramaStoryIdeaInput,
                    onStartNewDramaStory = viewModel::startNewDramaStory,
                    onPrepareNextDramaEpisode = viewModel::prepareNextDramaEpisode,
                    onGenerateActiveDramaEpisode = viewModel::generateDramaEpisodeFromFolder03,
                    onGenerateMasterBlueprint90 = viewModel::generateMasterStoryBlueprint90,
                    onGenerateBatchDramaEpisodes = viewModel::generateBatchDramaEpisodes,
                    onActivateBlueprintEpisode = viewModel::activateBlueprintEpisode,
                    onSelectAudienceTarget = viewModel::selectAudienceTarget,
                    onSelectSceneCount = viewModel::selectSceneCount,
                    onSelectVoiceOption = viewModel::selectVoiceOption,
                    onToggleTrendsFilterByNiche = viewModel::toggleTrendsFilterByNiche,
                    onRefreshTrendingTopics = { viewModel.refreshTrendingTopics() },
                    onSelectContentGoal = viewModel::selectContentGoal,
                    onUpdateSalesProductName = viewModel::updateSalesProductName,
                    onUpdateSalesBenefitPromo = viewModel::updateSalesBenefitPromo,
                    onUpdateSalesTargetProblem = viewModel::updateSalesTargetProblem,
                    onSelectNichePreset = viewModel::selectNichePreset,
                    onUpdateCustomNiche = viewModel::updateCustomNiche,
                    onToggleDemoMode = viewModel::toggleDemoMode,
                    onOpenApiKeyDialog = viewModel::openApiKeyDialog,
                    onDismissApiKeyDialog = viewModel::dismissApiKeyDialog,
                    onSaveApiKey = viewModel::saveGeminiApiKey,
                    onClearSavedApiKey = viewModel::clearSavedGeminiApiKey,
                    onToggleAutoSelectBestIdea = viewModel::toggleAutoSelectBestIdea,
                    onUpdateWebhookUrl = viewModel::updateWebhookUrl,
                    onStartDailyCycle = viewModel::startDailyCycle,
                    onSelectWorkflowStep = viewModel::selectWorkflowStep,
                    onSelectIdea = viewModel::selectIdea,
                    onUpdateScriptScene = viewModel::updateScriptScene,
                    onUpdateDramaScriptScene = viewModel::updateDramaScriptScene,
                    onApproveScript = viewModel::approveScript,
                    onRegenerateScript = viewModel::regenerateScript,
                    onRegenerateScriptLive = viewModel::regenerateScriptLive,
                    onCopyPromptText = viewModel::copyPromptToClipboard,
                    onSpeakVo = { text ->
                        voiceOverPlayer.speak(
                            text = text,
                            audienceTarget = state.audienceTarget,
                            voiceOption = state.selectedVoiceOption,
                            storyGenre = state.selectedGenre,
                            useDemoMode = state.isDemoMode
                        )
                    },
                    onStopVo = voiceOverPlayer::stop,
                    onShareSrt = viewModel::shareSrtSubtitle,
                    onPickModelPhoto = { modelPhotoPickerLauncher.launch("image/*") },
                    onClearModelPhoto = viewModel::clearModelPhoto,
                    onPickProductPhotos = { productPhotosPickerLauncher.launch("image/*") },
                    onRemoveProductPhoto = viewModel::removeProductPhotoUri,
                    onClearAllProductPhotos = viewModel::clearAllProductPhotos,
                    onToggleFullScreenMetaAi = viewModel::setMetaAiFullScreen,
                    onConsumeAutoStartProduction = viewModel::consumeAutoStartProduction,
                    onToggleAutoPrompt = viewModel::setAutoPromptRunning,
                    onSaveMetaAiLoginCredentials = viewModel::saveMetaAiLoginCredentials,
                    onClearMetaAiLoginCredentials = viewModel::clearMetaAiLoginCredentials,
                    onResetProduction = { viewModel.resetProduction(true) },
                    onVideoReadyFromWebView = viewModel::handleMetaAiVideoReady,
                    onOpenManualWebViewFilePicker = { callback ->
                        pendingWebViewFileCallback?.onReceiveValue(null)
                        pendingWebViewFileCallback = callback
                        manualWebViewFilePickerLauncher.launch("image/*")
                    },
                    onToggleAutoDriveBackup = viewModel::toggleAutoDriveBackup,
                    onPickDriveFolder = { driveFolderLauncher.launch(null) },
                    onToggleBurnSubtitleOverlay = viewModel::toggleBurnSubtitleOverlay,
                    onToggleAutoHybridMode = viewModel::toggleAutoHybridMode,
                    onMergeFinal30sVideo = viewModel::mergeFinal30sVideo,
                    onProceedToVideoCheck = viewModel::proceedToVideoCheck,
                    onRefreshLocalClips = { viewModel.refreshLocalVideos(fromUserScan = true) },
                    onApproveVideo = viewModel::approveVideoAndGenerateCaptions,
                    onRepeatProduction = viewModel::repeatProduction,
                    onToggleScheduleAutoUpload = viewModel::toggleScheduleAutoUpload,
                    onOpenExactAlarmSettings = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            runCatching {
                                startActivity(
                                    Intent(
                                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                        Uri.parse("package:$packageName")
                                    )
                                )
                            }
                        }
                    },
                    onCopyBestCaption = viewModel::copyBestCaptionToClipboard,
                    onTriggerSlotNow = viewModel::triggerScheduleSlotNow,
                    onShareToPlatform = viewModel::shareToPlatform,
                    onProceedToAnalytics = viewModel::proceedToAnalyticsStep,
                    onSaveAnalytics = viewModel::saveAnalytics,
                    onLaunchMasterAssetInGoogleFlow = viewModel::launchMasterAssetInGoogleFlow,
                    onImportMasterAssetImage = viewModel::importMasterVisualAssetImage,
                    onClearMasterAssetImage = viewModel::clearMasterVisualAssetImage,
                    onConsumePendingFlowSheetPrompt = viewModel::consumePendingFlowSheetPrompt,
                    onSelectBgmMood = viewModel::selectDramaBgmMood,
                    onSelectCustomBgmUri = viewModel::setCustomDramaBgmUri,
                    onSwitchSavedDramaProject = viewModel::switchSavedDramaProject,
                    onCreateNewSavedDramaProject = viewModel::createNewSavedDramaProject,
                    onDeleteSavedDramaProject = viewModel::deleteSavedDramaProject
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleScheduleIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshScheduleStatus()
    }

    private fun handleScheduleIntent(incomingIntent: Intent?) {
        if (incomingIntent == null) return
        val openStep = incomingIntent.getIntExtra(DailyScheduleManager.EXTRA_OPEN_STEP, 0)
        if (openStep == 7) {
            val slotNumber = incomingIntent.getIntExtra(DailyScheduleManager.EXTRA_SLOT_NUMBER, 1)
            viewModel.handleScheduledIntentOpen(slotNumber)
        }
    }

    private suspend fun copyScaledImageToRefsDir(uri: Uri, prefix: String): Uri? =
        withContext(Dispatchers.IO) {
            runCatching {
                val refsDir = File(filesDir, "refs").apply { mkdirs() }
                if (prefix == "model_ref") {
                    refsDir.listFiles()?.filter { it.name.startsWith("model_ref") }?.forEach { it.delete() }
                }

                val original = contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                } ?: return@withContext null

                val maxSide = maxOf(original.width, original.height)
                val scaled = if (maxSide > 1024) {
                    val ratio = 1024f / maxSide.toFloat()
                    Bitmap.createScaledBitmap(
                        original,
                        (original.width * ratio).toInt().coerceAtLeast(1),
                        (original.height * ratio).toInt().coerceAtLeast(1),
                        true
                    )
                } else {
                    original
                }

                val outFile = File(refsDir, "${prefix}_${System.currentTimeMillis()}.jpg")
                FileOutputStream(outFile).use { fos ->
                    scaled.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                }
                if (scaled !== original) {
                    scaled.recycle()
                }
                original.recycle()

                FileProvider.getUriForFile(
                    this@MainActivity,
                    "${packageName}.fileprovider",
                    outFile
                )
            }.getOrNull()
        }
}
