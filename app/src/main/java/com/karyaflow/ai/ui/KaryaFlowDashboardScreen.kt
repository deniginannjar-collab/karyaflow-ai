package com.karyaflow.ai.ui

import android.graphics.BitmapFactory
import android.net.Uri
import android.webkit.ValueCallback
import android.widget.Toast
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
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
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
import androidx.compose.runtime.rememberCoroutineScope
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
import com.karyaflow.ai.domain.model.GeminiVoiceOption
import com.karyaflow.ai.domain.model.NichePreset
import com.karyaflow.ai.domain.model.SCENE_COUNT_OPTIONS
import com.karyaflow.ai.domain.model.ScheduleSlot
import com.karyaflow.ai.domain.model.SocialPlatform
import com.karyaflow.ai.domain.model.StoryGenre
import com.karyaflow.ai.domain.model.VideoIdea
import com.karyaflow.ai.domain.model.WorkflowStep
import com.karyaflow.ai.ui.components.WorkspaceBottomPanel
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
import kotlinx.coroutines.launch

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
    onVideoReadyFromWebView: (Int, String, (() -> Unit)?) -> Unit,
    onOpenManualWebViewFilePicker: (ValueCallback<Array<Uri>>) -> Unit,
    onToggleAutoDriveBackup: (Boolean) -> Unit,
    onPickDriveFolder: () -> Unit,
    onToggleBurnSubtitleOverlay: (Boolean) -> Unit,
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
    onSaveAnalytics: (Long, Long, String) -> Unit
) {
    var isStudioConfigExpanded by remember { mutableStateOf(true) }
    LaunchedEffect(state.activeStep) {
        isStudioConfigExpanded = state.activeStep == WorkflowStep.IDE
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = ObsidianBg,
        topBar = {
            StudioTopAppBar(
                state = state,
                onBadgeClick = onOpenApiKeyDialog
            )
        },
        bottomBar = {
            StickyBottomActionBar(
                state = state,
                onStartDailyCycle = onStartDailyCycle,
                onGenerateDramaEpisode = onGenerateDramaEpisode,
                onSelectIdea = onSelectIdea,
                onSelectWorkflowStep = onSelectWorkflowStep,
                onRegenerateScript = onRegenerateScript,
                onRegenerateScriptLive = onRegenerateScriptLive,
                onApproveScript = onApproveScript,
                onToggleFullScreenMetaAi = onToggleFullScreenMetaAi,
                onMergeFinal30sVideo = onMergeFinal30sVideo,
                onProceedToVideoCheck = onProceedToVideoCheck,
                onRepeatProduction = onRepeatProduction,
                onApproveVideo = onApproveVideo,
                onProceedToAnalytics = onProceedToAnalytics
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HorizontalPipelineStepper(
                state = state,
                onStepClick = onSelectWorkflowStep
            )

            StudioSetupCard(
                state = state,
                expanded = isStudioConfigExpanded,
                onToggleExpanded = { isStudioConfigExpanded = !isStudioConfigExpanded },
                onSelectAspectRatio = onSelectAspectRatio,
                onSelectGenre = onSelectGenre,
                onUpdateDramaCastAndLocation = onUpdateDramaCastAndLocation,
                onToggleIncludeBackgroundExtras = onToggleIncludeBackgroundExtras,
                onGenerateDramaEpisode = onGenerateDramaEpisode,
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
                onToggleAutoSelectBestIdea = onToggleAutoSelectBestIdea,
                onUpdateWebhookUrl = onUpdateWebhookUrl,
                onPickModelPhoto = onPickModelPhoto,
                onClearModelPhoto = onClearModelPhoto,
                onPickProductPhotos = onPickProductPhotos,
                onRemoveProductPhoto = onRemoveProductPhoto,
                onClearAllProductPhotos = onClearAllProductPhotos
            )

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

            WorkspaceBottomPanel(
                state = state,
                isSpeakingVo = isSpeakingVo,
                onGenerateDramaEpisode = onGenerateDramaEpisode,
                onToggleTrendsFilterByNiche = onToggleTrendsFilterByNiche,
                onRefreshTrendingTopics = onRefreshTrendingTopics,
                onStartCycle = onStartDailyCycle,
                onSelectIdea = onSelectIdea,
                onUpdateScriptScene = onUpdateScriptScene,
                onUpdateDramaScriptScene = onUpdateDramaScriptScene,
                onApproveScript = onApproveScript,
                onRegenerateScript = onRegenerateScript,
                onRegenerateScriptLive = onRegenerateScriptLive,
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
                onMergeFinal30sVideo = onMergeFinal30sVideo,
                onProceedToVideoCheck = onProceedToVideoCheck,
                onRefreshLocalClips = onRefreshLocalClips,
                onApproveVideo = onApproveVideo,
                onRepeatProduction = onRepeatProduction,
                onToggleScheduleAutoUpload = onToggleScheduleAutoUpload,
                onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                onCopyBestCaption = onCopyBestCaption,
                onTriggerSlotNow = onTriggerSlotNow,
                onShareToPlatform = onShareToPlatform,
                onProceedToAnalytics = onProceedToAnalytics,
                onSaveAnalytics = onSaveAnalytics
            )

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

@Composable
private fun StudioTopAppBar(
    state: KaryaFlowUiState,
    onBadgeClick: () -> Unit
) {
    val selectedMode = state.selectedMode
    val isDramaMode = selectedMode.contains("Drama", ignoreCase = true)
    val aspectOption = AspectRatioOption.fromCode(state.selectedAspectRatio)
    val activeNiche = if (state.selectedNichePreset == NichePreset.CUSTOM.label) {
        state.customNicheText.ifBlank { NichePreset.TECH.label }
    } else {
        state.selectedNichePreset
    }
    val statusSummary = if (isDramaMode) {
        "${aspectOption.code} • ${state.selectedGenre.label} • 6x10s (60s)"
    } else {
        "${aspectOption.code} • $activeNiche • ${state.selectedSceneCount}x${state.sceneDurationSeconds}s"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SlateNavy,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(
                        brush = Brush.linearGradient(listOf(ElectricIndigo, CyanGlow)),
                        shape = RoundedCornerShape(10.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = null,
                    tint = CrispWhite,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "KARYAFLOW STUDIO",
                        modifier = Modifier.weight(1f, fill = false),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.sp,
                        color = CrispWhite,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = ElevatedIndigo,
                        border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.55f))
                    ) {
                        Text(
                            text = "v1.0.20",
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = CyanGlow,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                Text(
                    text = statusSummary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = CoolGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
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

@Composable
private fun HorizontalPipelineStepper(
    state: KaryaFlowUiState,
    onStepClick: (WorkflowStep) -> Unit
) {
    val steps = WorkflowStep.entries
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = SlateNavy,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            steps.forEachIndexed { index, step ->
                val isCompleted = when (step) {
                    WorkflowStep.IDE -> state.ideas.isNotEmpty() && state.activeStep.stepNumber > 1
                    WorkflowStep.PILIH_IDE -> state.selectedIdea != null && state.activeStep.stepNumber > 2
                    WorkflowStep.NASKAH -> state.script != null && state.activeStep.stepNumber > 3
                    WorkflowStep.CEK_NASKAH -> (state.currentProject?.isScriptApproved == true) && state.activeStep.stepNumber > 4
                    WorkflowStep.PRODUKSI -> state.scenes.isNotEmpty() && state.activeStep.stepNumber > 5
                    WorkflowStep.CEK_VIDEO -> (state.currentProject?.isVideoApproved == true) && state.activeStep.stepNumber > 6
                    WorkflowStep.POSTING -> (state.currentProject?.isPublished == true) && state.activeStep.stepNumber > 7
                    WorkflowStep.ANALISA -> false
                }
                val isActive = state.activeStep == step

                Surface(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 44.dp)
                        .clickable { onStepClick(step) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isActive) ElevatedIndigo else Color.Transparent,
                    border = if (isActive) BorderStroke(1.dp, ElectricIndigo) else null
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(
                                    color = when {
                                        isActive -> ElectricIndigo
                                        isCompleted -> StudioEmerald
                                        else -> StudioInputBg
                                    },
                                    shape = CircleShape
                                )
                                .border(
                                    width = 1.dp,
                                    color = when {
                                        isActive -> CyanGlow
                                        isCompleted -> StudioEmerald
                                        step.isHumanCheckpoint -> StudioAmber.copy(alpha = 0.7f)
                                        else -> CardBorder
                                    },
                                    shape = CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isCompleted && !isActive) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = ObsidianBg,
                                    modifier = Modifier.size(14.dp)
                                )
                            } else {
                                Text(
                                    text = step.stepNumber.toString(),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (isActive) CrispWhite else CoolGray
                                )
                            }
                        }

                        Text(
                            text = "${step.stepNumber}. ${step.title}",
                            fontSize = 12.sp,
                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.SemiBold,
                            color = when {
                                isActive -> CrispWhite
                                isCompleted -> StudioEmerald
                                else -> CoolGray
                            },
                            maxLines = 1
                        )
                    }
                }

                if (index < steps.lastIndex) {
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .width(18.dp)
                            .height(2.dp)
                            .background(
                                color = if (isCompleted) StudioEmerald else CardBorder,
                                shape = RoundedCornerShape(2.dp)
                            )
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
    onToggleAutoSelectBestIdea: (Boolean) -> Unit,
    onUpdateWebhookUrl: (String) -> Unit,
    onPickModelPhoto: () -> Unit,
    onClearModelPhoto: () -> Unit,
    onPickProductPhotos: () -> Unit,
    onRemoveProductPhoto: (String) -> Unit,
    onClearAllProductPhotos: () -> Unit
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
        "Drama Series · ${aspectOption.code} · ${state.selectedGenre.label} · 6x10s (60s)"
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

                    // 6. Suara Narasi Gemini TTS (HANYA untuk Konten Biasa & Konten Jualan)
                    androidx.compose.animation.AnimatedVisibility(visible = !isDramaMode) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionMiniLabel("SUARA VOICE-OVER GEMINI")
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
                                        onClick = { onGenerateDramaEpisode(false) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 46.dp),
                                        enabled = !state.isLoading,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = ElectricIndigo,
                                            contentColor = CrispWhite
                                        )
                                    ) {
                                        Text(
                                            text = "Buat Otomatis Judul & Episode 1",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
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
private fun StickyBottomActionBar(
    state: KaryaFlowUiState,
    onStartDailyCycle: () -> Unit,
    onGenerateDramaEpisode: (Boolean) -> Unit,
    onSelectIdea: (VideoIdea) -> Unit,
    onSelectWorkflowStep: (WorkflowStep) -> Unit,
    onRegenerateScript: (String) -> Unit,
    onRegenerateScriptLive: suspend (String) -> Result<Unit>,
    onApproveScript: () -> Unit,
    onToggleFullScreenMetaAi: (Boolean) -> Unit,
    onMergeFinal30sVideo: () -> Unit,
    onProceedToVideoCheck: () -> Unit,
    onRepeatProduction: () -> Unit,
    onApproveVideo: () -> Unit,
    onProceedToAnalytics: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    var isRevising by remember { mutableStateOf(false) }
    val isDrama = state.contentGoal == ContentGoal.DRAMA_SERIES
    val scCount = state.scenes.size.takeIf { it > 0 } ?: if (isDrama) 6 else state.selectedSceneCount
    val perSceneSec = state.scenes.firstOrNull()?.durationSec?.coerceAtLeast(5) ?: if (isDrama) 10 else 5
    val totalSeconds = state.scenes.sumOf { it.durationSec.coerceAtLeast(5) }.takeIf { it > 0 } ?: (scCount * perSceneSec)
    val readyClipCount = remember(state.downloadedClips, state.scannedLocalClips, scCount) {
        (state.downloadedClips + state.scannedLocalClips)
            .filter { it.sceneIndex in 1..scCount }
            .distinctBy { it.sceneIndex }
            .size
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = SlateNavy,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            when (state.activeStep) {
                WorkflowStep.IDE, WorkflowStep.PILIH_IDE -> {
                    val hasIdeas = state.ideas.isNotEmpty()
                    if (hasIdeas && state.activeStep == WorkflowStep.PILIH_IDE) {
                        OutlinedButton(
                            onClick = onStartDailyCycle,
                            enabled = !state.isLoading,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, CardBorder)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoolGray)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Riset Ulang", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CrispWhite, maxLines = 1)
                        }
                        val nextIdea = state.selectedIdea ?: state.ideas.firstOrNull()
                        Button(
                            onClick = { nextIdea?.let(onSelectIdea) },
                            enabled = !state.isLoading && nextIdea != null,
                            modifier = Modifier
                                .weight(1.3f)
                                .defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
                        ) {
                            Text("Susun Naskah", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    } else {
                        Button(
                            onClick = {
                                if (isDrama) onGenerateDramaEpisode(false) else onStartDailyCycle()
                            },
                            enabled = !state.isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isDrama) {
                                    "Buat Episode ${state.dramaSeriesProfile.episodeNumber} (60s)"
                                } else {
                                    "Mulai Produksi Konsep"
                                },
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }
                }

                WorkflowStep.NASKAH, WorkflowStep.CEK_NASKAH -> {
                    if (state.script == null) {
                        Button(
                            onClick = { onSelectWorkflowStep(WorkflowStep.PILIH_IDE) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
                        ) {
                            Text("Pilih Konsep di Langkah 2", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                if (!isRevising && !state.isLoading) {
                                    coroutineScope.launch {
                                        isRevising = true
                                        try {
                                            val res = onRegenerateScriptLive("")
                                            res.onFailure { err ->
                                                Toast.makeText(
                                                    context,
                                                    err.message ?: "Gagal menghubungi Gemini AI.",
                                                    Toast.LENGTH_LONG
                                                ).show()
                                            }
                                        } finally {
                                            isRevising = false
                                        }
                                    }
                                }
                            },
                            enabled = !state.isLoading && !isRevising,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, CardBorder)
                        ) {
                            if (isRevising || state.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = CyanGlow
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Revisi...", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CyanGlow, maxLines = 1)
                            } else {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = CoolGray)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Revisi AI", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CrispWhite, maxLines = 1)
                            }
                        }
                        Button(
                            onClick = onApproveScript,
                            enabled = !state.isLoading && !isRevising,
                            modifier = Modifier
                                .weight(1.4f)
                                .defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Setujui & Render", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }

                WorkflowStep.PRODUKSI -> {
                    if (state.scenes.isEmpty()) {
                        Button(
                            onClick = { onSelectWorkflowStep(WorkflowStep.CEK_NASKAH) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
                        ) {
                            Text("Review Naskah Terlebih Dahulu", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onProceedToVideoCheck,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, CardBorder)
                        ) {
                            Text("Pratinjau", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CrispWhite, maxLines = 1)
                        }
                        when {
                            !state.finalVideoFileName.isNullOrBlank() -> {
                                Button(
                                    onClick = onProceedToVideoCheck,
                                    modifier = Modifier
                                        .weight(1.5f)
                                        .defaultMinSize(minHeight = 48.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = StudioEmerald, contentColor = ObsidianBg)
                                ) {
                                    Text("Tinjau Video Final", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
                                }
                            }
                            readyClipCount >= scCount -> {
                                Button(
                                    onClick = onMergeFinal30sVideo,
                                    enabled = !state.isMergingVideo && !state.isLoading,
                                    modifier = Modifier
                                        .weight(1.5f)
                                        .defaultMinSize(minHeight = 48.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
                                ) {
                                    Text(
                                        text = if (state.isMergingVideo) "Menggabungkan..." else "Ekspor Video (${totalSeconds}s)",
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1
                                    )
                                }
                            }
                            else -> {
                                Button(
                                    onClick = { onToggleFullScreenMetaAi(true) },
                                    modifier = Modifier
                                        .weight(1.5f)
                                        .defaultMinSize(minHeight = 48.dp),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
                                ) {
                                    Text("Studio Meta AI ($readyClipCount/$scCount)", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                WorkflowStep.CEK_VIDEO -> {
                    OutlinedButton(
                        onClick = onRepeatProduction,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, CardBorder)
                    ) {
                        Text("Produksi Ulang", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CrispWhite, maxLines = 1)
                    }
                    Button(
                        onClick = onApproveVideo,
                        modifier = Modifier
                            .weight(1.4f)
                            .defaultMinSize(minHeight = 48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Siap Publikasi", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }

                WorkflowStep.POSTING -> {
                    if (isDrama) {
                        OutlinedButton(
                            onClick = onProceedToAnalytics,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, CardBorder)
                        ) {
                            Text("Analisa", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CrispWhite, maxLines = 1)
                        }
                        Button(
                            onClick = { onGenerateDramaEpisode(true) },
                            enabled = !state.isLoading,
                            modifier = Modifier
                                .weight(1.4f)
                                .defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
                        ) {
                            Text("Lanjut Episode ${state.dramaSeriesProfile.episodeNumber + 1}", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    } else {
                        Button(
                            onClick = onProceedToAnalytics,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
                        ) {
                            Text("Catat Analisa Performa", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }

                WorkflowStep.ANALISA -> {
                    if (isDrama) {
                        OutlinedButton(
                            onClick = onStartDailyCycle,
                            enabled = !state.isLoading,
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, CardBorder)
                        ) {
                            Text("Konsep Baru", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = CrispWhite, maxLines = 1)
                        }
                        Button(
                            onClick = { onGenerateDramaEpisode(true) },
                            enabled = !state.isLoading,
                            modifier = Modifier
                                .weight(1.4f)
                                .defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
                        ) {
                            Text("Lanjut Episode ${state.dramaSeriesProfile.episodeNumber + 1}", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    } else {
                        Button(
                            onClick = onStartDailyCycle,
                            enabled = !state.isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
                        ) {
                            Text("Mulai Produksi Baru", fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                }
            }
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
