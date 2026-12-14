package com.karyaflow.ai.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.documentfile.provider.DocumentFile
import com.karyaflow.ai.data.local.ProjectStoragePaths
import com.karyaflow.ai.data.remote.GeminiService
import com.karyaflow.ai.domain.model.AspectRatioOption
import com.karyaflow.ai.domain.model.AudienceTarget
import com.karyaflow.ai.domain.model.ContentGoal
import com.karyaflow.ai.domain.model.DramaBgmMood
import com.karyaflow.ai.domain.model.DramaCameraShot
import com.karyaflow.ai.domain.model.DramaEpisodeOutline
import com.karyaflow.ai.domain.model.DramaSeriesProfile
import com.karyaflow.ai.domain.model.EpisodeProductionStatus
import com.karyaflow.ai.domain.model.GeminiVoiceOption
import com.karyaflow.ai.domain.model.MasterStoryBlueprint
import com.karyaflow.ai.domain.model.MasterVisualAsset
import com.karyaflow.ai.domain.model.MasterVisualAssetType
import com.karyaflow.ai.domain.model.NichePreset
import com.karyaflow.ai.domain.model.ScheduleSlot
import com.karyaflow.ai.domain.model.ScheduleSlotStatus
import com.karyaflow.ai.domain.model.SocialPlatform
import com.karyaflow.ai.domain.model.VideoIdea
import com.karyaflow.ai.domain.model.VideoRenderEngine
import com.karyaflow.ai.domain.model.VideoScript
import com.karyaflow.ai.domain.model.WorkflowStep
import com.karyaflow.ai.domain.model.buildEpisodeSceneClipFileName
import com.karyaflow.ai.domain.model.formatGlobalSceneNumber2
import com.karyaflow.ai.domain.model.resolveEpisodeGlobalSceneRange
import com.karyaflow.ai.domain.model.resolveGlobalSceneNumber
import com.karyaflow.ai.domain.model.resolveRenderEngineForScene
import com.karyaflow.ai.schedule.DailyScheduleManager
import com.karyaflow.ai.ui.KaryaFlowUiState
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
import com.karyaflow.ai.ui.theme.studioTextFieldColors
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun WorkspaceBottomPanel(
    state: KaryaFlowUiState,
    isSpeakingVo: Boolean,
    onGenerateDramaEpisode: (Boolean) -> Unit,
    onToggleTrendsFilterByNiche: (Boolean) -> Unit,
    onRefreshTrendingTopics: () -> Unit,
    onStartCycle: () -> Unit,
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
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = SlateNavy,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            WorkspacePanelHeader(step = state.activeStep)
            HorizontalDivider(color = CardBorder)

            when (state.activeStep) {
                WorkflowStep.IDE, WorkflowStep.PILIH_IDE -> {
                    IdeasWorkspaceSection(
                        state = state,
                        onGenerateDramaEpisode = onGenerateDramaEpisode,
                        onToggleTrendsFilterByNiche = onToggleTrendsFilterByNiche,
                        onRefreshTrendingTopics = onRefreshTrendingTopics,
                        onStartCycle = onStartCycle,
                        onSelectIdea = onSelectIdea
                    )
                }

                WorkflowStep.NASKAH, WorkflowStep.CEK_NASKAH -> {
                    ScriptCheckWorkspaceSection(
                        state = state,
                        onUpdateScriptScene = onUpdateScriptScene,
                        onUpdateDramaScriptScene = onUpdateDramaScriptScene,
                        onApproveScript = onApproveScript,
                        onRegenerateScript = onRegenerateScript,
                        onRegenerateScriptLive = onRegenerateScriptLive,
                        onGenerateDramaEpisode = onGenerateDramaEpisode
                    )
                }

                WorkflowStep.PRODUKSI -> {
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
                        onMergeFinal30sVideo = onMergeFinal30sVideo,
                        onProceedToVideoCheck = onProceedToVideoCheck
                    )
                }

                WorkflowStep.CEK_VIDEO -> {
                    VideoCheckWorkspaceSection(
                        state = state,
                        onRefreshLocalClips = onRefreshLocalClips,
                        onToggleBurnSubtitleOverlay = onToggleBurnSubtitleOverlay,
                        onMergeFinal30sVideo = onMergeFinal30sVideo,
                        onApproveVideo = onApproveVideo,
                        onRepeatProduction = onRepeatProduction
                    )
                }

                WorkflowStep.POSTING -> {
                    PostingWorkspaceSection(
                        state = state,
                        onToggleScheduleAutoUpload = onToggleScheduleAutoUpload,
                        onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                        onCopyBestCaption = onCopyBestCaption,
                        onTriggerSlotNow = onTriggerSlotNow,
                        onShareToPlatform = onShareToPlatform,
                        onProceedToAnalytics = onProceedToAnalytics,
                        onGenerateDramaEpisode = onGenerateDramaEpisode
                    )
                }

                WorkflowStep.ANALISA -> {
                    AnalyticsWorkspaceSection(
                        state = state,
                        onSaveAnalytics = onSaveAnalytics,
                        onStartNextCycle = onStartCycle,
                        onGenerateDramaEpisode = onGenerateDramaEpisode
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkspacePanelHeader(step: WorkflowStep) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .background(
                    color = if (step.isHumanCheckpoint) StudioAmber else ElectricIndigo,
                    shape = RoundedCornerShape(9.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = step.stepNumber.toString(),
                color = if (step.isHumanCheckpoint) ObsidianBg else CrispWhite,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 13.sp
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${step.stepNumber}. ${step.title}",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = CrispWhite
            )
            Text(
                text = step.description,
                fontSize = 12.sp,
                color = if (step.isHumanCheckpoint) StudioAmber else CoolGray,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IdeasWorkspaceSection(
    state: KaryaFlowUiState,
    onGenerateDramaEpisode: (Boolean) -> Unit,
    onToggleTrendsFilterByNiche: (Boolean) -> Unit,
    onRefreshTrendingTopics: () -> Unit,
    onStartCycle: () -> Unit,
    onSelectIdea: (VideoIdea) -> Unit
) {
    val activeNiche: String = if (state.selectedNichePreset == NichePreset.CUSTOM.label) {
        state.customNicheText.ifBlank { NichePreset.TECH.label }
    } else {
        state.selectedNichePreset
    }
    val nicheTokens: List<String> = remember(activeNiche) {
        activeNiche
            .lowercase()
            .split(Regex("[\\s&/,_-]+"))
            .filter { it.length >= 3 }
    }
    val isDrama = state.contentGoal == ContentGoal.DRAMA_SERIES
    val filteredTrends = remember(state.trendingTopics, state.trendsFilterByNiche, nicheTokens) {
        if (!state.trendsFilterByNiche || nicheTokens.isEmpty()) {
            state.trendingTopics
        } else {
            val matched = state.trendingTopics.filter { topic ->
                val haystack = topic.title.lowercase()
                nicheTokens.any { token -> haystack.contains(token) }
            }
            matched.ifEmpty { state.trendingTopics }
        }
    }

    androidx.compose.animation.AnimatedVisibility(visible = !isDrama) {
        Surface(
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
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TrendingUp,
                            contentDescription = null,
                            tint = CyanGlow,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "TREN REAL-TIME (${if (state.audienceTarget == AudienceTarget.GLOBAL_ENGLISH) "GLOBAL" else "INDONESIA"})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp,
                                color = CrispWhite
                            )
                            Text(
                                text = "${state.trendingTopics.size} topik terdeteksi",
                                fontSize = 11.sp,
                                color = CoolGray
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onRefreshTrendingTopics,
                        enabled = !state.isLoadingTrends,
                        modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CardBorder),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        if (state.isLoadingTrends) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 2.dp,
                                color = CyanGlow
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Segarkan Tren",
                                tint = CyanGlow,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Refresh", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = CrispWhite)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = state.trendsFilterByNiche,
                        onClick = { onToggleTrendsFilterByNiche(!state.trendsFilterByNiche) },
                        modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                        label = {
                            Text(
                                text = "Sesuaikan Niche ($activeNiche)",
                                fontSize = 11.sp
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElevatedIndigo,
                            selectedLabelColor = CrispWhite,
                            containerColor = SlateNavy,
                            labelColor = CoolGray
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = state.trendsFilterByNiche,
                            borderColor = CardBorder,
                            selectedBorderColor = ElectricIndigo
                        )
                    )
                }

                if (state.trendsError != null && state.trendingTopics.isEmpty()) {
                    Text(
                        text = state.trendsError,
                        fontSize = 11.sp,
                        color = CoolGray
                    )
                } else if (filteredTrends.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        filteredTrends.take(15).forEach { topic ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SlateNavy,
                                border = BorderStroke(1.dp, CardBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = topic.title,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CrispWhite
                                    )
                                    if (topic.approxTraffic.isNotBlank()) {
                                        Text(
                                            text = "• ${topic.approxTraffic}",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = StudioEmerald
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (state.ideas.isEmpty()) {
        val aspectOption = AspectRatioOption.fromCode(state.selectedAspectRatio)
        val scCount = if (isDrama) 6 else state.selectedSceneCount
        val perSceneSec = if (isDrama) 10 else 5
        val totalSeconds = scCount * perSceneSec
        Text(
            text = if (isDrama) {
                "Siap menyusun Character Bible & Episode ${state.dramaSeriesProfile.episodeNumber} ($scCount Adegan × ${perSceneSec}s · ${aspectOption.code} · ${state.selectedGenre.label})."
            } else {
                "Siap meriset 5 konsep video ($scCount Scene × ${perSceneSec}s = ${totalSeconds}s · ${aspectOption.code} · $activeNiche)."
            },
            fontSize = 13.sp,
            color = CoolGray
        )
        Button(
            onClick = { if (isDrama) onGenerateDramaEpisode(false) else onStartCycle() },
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
        ) {
            Text(
                text = if (isDrama) {
                    "Buat Judul & Episode ${state.dramaSeriesProfile.episodeNumber}"
                } else {
                    "Riset 5 Konsep Sekarang"
                },
                fontWeight = FontWeight.Bold
            )
        }
        return
    }

    Text(
        text = "Pilih konsep untuk langsung menyusun naskah & prompt visual:",
        fontSize = 12.sp,
        color = CoolGray
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        state.ideas.forEachIndexed { index, idea ->
            val isSelected = state.selectedIdea?.id == idea.id
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectIdea(idea) },
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) ElevatedIndigo else StudioInputBg
                ),
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) ElectricIndigo else CardBorder
                )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "KONSEP #${index + 1} · ${idea.angleTag.uppercase()}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            color = CyanGlow
                        )
                        if (isSelected) {
                            Text(
                                text = "Terpilih",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = StudioEmerald
                            )
                        } else if (index == 0) {
                            Text(
                                text = "Top Trend #1",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = StudioAmber
                            )
                        }
                    }
                    Text(
                        text = idea.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = CrispWhite
                    )
                    Text(
                        text = "Hook: \"${idea.hookAngle}\"",
                        fontSize = 12.sp,
                        color = CoolGray
                    )
                    if (idea.trendSource.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = StudioEmerald.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "Sumber: ${idea.trendSource}",
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = StudioEmerald
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScriptCheckWorkspaceSection(
    state: KaryaFlowUiState,
    onUpdateScriptScene: (Int, String, String) -> Unit,
    onUpdateDramaScriptScene: (Int, String, String, Boolean, String) -> Unit,
    onApproveScript: () -> Unit,
    onRegenerateScript: (String) -> Unit,
    onRegenerateScriptLive: suspend (String) -> Result<Unit>,
    onGenerateDramaEpisode: (Boolean) -> Unit
) {
    val triggerLiveRevision: (String) -> Unit = { note ->
        if (!state.isLoading) {
            onRegenerateScript(note)
        }
    }

    val script = state.script
    if (script == null) {
        if (state.isLoading) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = CyanGlow
                )
                Text(
                    text = "Sedang menyusun cerita, nama tokoh & dialog baru dari Gemini API...",
                    fontSize = 13.sp,
                    color = CyanGlow
                )
            }
        } else if (!state.errorMessage.isNullOrBlank() && state.selectedIdea != null) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = state.errorMessage,
                    fontSize = 12.sp,
                    color = Color(0xFFFCA5A5)
                )
                Button(
                    onClick = { triggerLiveRevision("") },
                    enabled = !state.isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Coba Revisi Ulang", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        } else {
            Text(
                text = "Pilih konsep pada langkah sebelumnya untuk menyusun naskah & breakdown adegan.",
                fontSize = 13.sp,
                color = CoolGray
            )
        }
        return
    }

    val isDrama = state.contentGoal == ContentGoal.DRAMA_SERIES
    val currentEp = state.dramaSeriesProfile.episodeNumber.coerceAtLeast(1)
    val aspectOption = AspectRatioOption.fromCode(state.selectedAspectRatio)
    val scCount = if (isDrama) {
        script.scenes.size.takeIf { it > 0 } ?: 6
    } else {
        script.scenes.size.takeIf { it > 0 } ?: state.selectedSceneCount
    }
    val epRange = resolveEpisodeGlobalSceneRange(currentEp, scCount)
    val perSceneSec = if (isDrama) 10 else 5
    val totalSeconds = scCount * perSceneSec
    val activeNiche = if (state.selectedNichePreset == NichePreset.CUSTOM.label) {
        state.customNicheText.ifBlank { NichePreset.TECH.label }
    } else {
        state.selectedNichePreset
    }
    var revisionNote by remember { mutableStateOf("") }

    Text(
        text = if (isDrama) {
            "EPISODE $currentEp (Adegan ${epRange.first} - ${epRange.last}) · $scCount Adegan × ${perSceneSec}s = ${totalSeconds}s · ${aspectOption.code} · ${state.selectedGenre.label}"
        } else {
            "$scCount Scene × ${perSceneSec}s = ${totalSeconds}s · ${aspectOption.code} · $activeNiche"
        },
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = CyanGlow
    )

    if (script.masterVisualAnchor.isNotBlank()) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ElevatedIndigo,
            border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.6f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = if (isDrama) {
                        "MULTI-CAST & MASTER VISUAL ANCHOR (ADEGAN ${epRange.first}–${epRange.last})"
                    } else {
                        "MASTER VISUAL ANCHOR (SCENE 1–$scCount)"
                    },
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = CyanGlow
                )
                Text(
                    text = script.masterVisualAnchor,
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = CrispWhite
                )
            }
        }
    }

    if (script.scenes.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            script.scenes.forEach { scene ->
                val durSec = if (isDrama) 10 else perSceneSec
                val startSec = (scene.sceneIndex - 1) * durSec
                val endSec = scene.sceneIndex * durSec
                val calculatedWindow = String.format("%02d:%02d - %02d:%02d", startSec / 60, startSec % 60, endSec / 60, endSec % 60)
                val timeLabel = calculatedWindow
                val globalNum = resolveGlobalSceneNumber(scene.sceneIndex, currentEp, isDrama)
                val paddedGlobal = formatGlobalSceneNumber2(globalNum)
                val roleLabel = scene.roleLabel.ifBlank {
                    if (isDrama) "Adegan $globalNum" else "Scene ${scene.sceneIndex}"
                }
                val refLabel = when (scene.referenceType) {
                    "MODEL" -> "Foto Model"
                    "PRODUCT" -> "Foto Produk"
                    "MODEL_AND_PRODUCT" -> "Model + Produk"
                    "CONTINUITY_FRAME" -> if (isDrama) {
                        "Frame Adegan ${formatGlobalSceneNumber2((globalNum - 1).coerceAtLeast(1))}"
                    } else {
                        "Frame Scene ${scene.sceneIndex - 1}"
                    }
                    else -> if (isDrama) {
                        if (state.selectedGenre.isAnimated3D) "3D CGI" else state.selectedGenre.label
                    } else {
                        "Auto Visual"
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StudioInputBg,
                    border = BorderStroke(1.dp, CardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = ElevatedIndigo,
                                    border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        text = if (isDrama) paddedGlobal else scene.sceneIndex.toString().padStart(2, '0'),
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = CyanGlow
                                    )
                                }
                                Column {
                                    Text(
                                        text = roleLabel,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CrispWhite,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "$timeLabel · ${durSec}s",
                                        fontSize = 10.sp,
                                        color = CoolGray
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isDrama) {
                                    val shotBadge = scene.cameraShotLabel.ifBlank {
                                        DramaCameraShot.resolveForScene(scene.sceneIndex).badgeLabel
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = StudioAmber.copy(alpha = 0.16f),
                                        border = BorderStroke(1.dp, StudioAmber.copy(alpha = 0.55f))
                                    ) {
                                        Text(
                                            text = shotBadge,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = StudioAmber,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = ElevatedIndigo
                                ) {
                                    Text(
                                        text = refLabel,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CrispWhite
                                    )
                                }
                            }
                        }

                        if (isDrama) {
                            if (scene.castInScene.isNotEmpty() || scene.backgroundExtras.isNotBlank()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    scene.castInScene.forEach { castName ->
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = ElectricIndigo.copy(alpha = 0.18f),
                                            border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.45f))
                                        ) {
                                            Text(
                                                text = "Pemeran: $castName",
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = CrispWhite
                                            )
                                        }
                                    }
                                    if (scene.backgroundExtras.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = CyanGlow.copy(alpha = 0.12f),
                                            border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.35f))
                                        ) {
                                            Text(
                                                text = "Figuran: ${scene.backgroundExtras}",
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Medium,
                                                color = CyanGlow
                                            )
                                        }
                                    }
                                }
                            }

                            val activeDialogText = scene.dialogAktor.ifBlank { scene.voiceOverLine }
                            val spokenDialogOnly = GeminiService.sanitizePureDialogForMetaAi(activeDialogText)
                            val dialogWords = spokenDialogOnly.trim().split(Regex("\\s+")).count { it.isNotBlank() }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Dialog Aktor (10s · ${if (state.audienceTarget == AudienceTarget.GLOBAL_ENGLISH) "English" else "Indonesia"})",
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CyanGlow,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "$dialogWords/12–16 kata",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (dialogWords in 12..16) StudioEmerald else StudioAmber,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            OutlinedTextField(
                                value = activeDialogText,
                                onValueChange = { newDialog ->
                                    onUpdateDramaScriptScene(
                                        scene.sceneIndex,
                                        newDialog,
                                        scene.narasiVo,
                                        scene.voEnabled,
                                        scene.visualPrompt
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                placeholder = { Text("Tulis dialog lisan aktor yang diucapkan di adegan ini", fontSize = 11.sp) },
                                colors = studioTextFieldColors(),
                                shape = RoundedCornerShape(10.dp),
                                textStyle = androidx.compose.ui.text.TextStyle(
                                    fontSize = 12.sp,
                                    color = CrispWhite
                                )
                            )

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (scene.voEnabled) ElevatedIndigo else SlateNavy,
                                border = BorderStroke(
                                    1.dp,
                                    if (scene.voEnabled) ElectricIndigo.copy(alpha = 0.65f) else CardBorder
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Narasi Voice-Over (VO Kondisional)",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = CrispWhite
                                        )
                                        Text(
                                            text = if (scene.voEnabled) {
                                                "VO Aktif · Audio dialog aktor diturunkan (25%)"
                                            } else {
                                                "Tanpa VO · Fokus 100% suara dialog aktor Meta AI"
                                            },
                                            fontSize = 10.sp,
                                            color = if (scene.voEnabled) CyanGlow else CoolGray
                                        )
                                    }
                                    Switch(
                                        checked = scene.voEnabled,
                                        onCheckedChange = { checked ->
                                            onUpdateDramaScriptScene(
                                                scene.sceneIndex,
                                                activeDialogText,
                                                scene.narasiVo,
                                                checked,
                                                scene.visualPrompt
                                            )
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedTrackColor = ElectricIndigo,
                                            checkedThumbColor = CrispWhite,
                                            uncheckedTrackColor = StudioInputBg,
                                            uncheckedThumbColor = CoolGray
                                        )
                                    )
                                }
                            }

                            androidx.compose.animation.AnimatedVisibility(visible = scene.voEnabled) {
                                OutlinedTextField(
                                    value = scene.narasiVo,
                                    onValueChange = { newNarasiVo ->
                                        onUpdateDramaScriptScene(
                                            scene.sceneIndex,
                                            activeDialogText,
                                            newNarasiVo,
                                            true,
                                            scene.visualPrompt
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    minLines = 2,
                                    label = { Text("Narasi VO Pengantar/Klimaks", fontSize = 11.sp) },
                                    placeholder = { Text("Misal: Malam itu, rahasia yang ia simpan akhirnya terbongkar.", fontSize = 11.sp) },
                                    colors = studioTextFieldColors(),
                                    shape = RoundedCornerShape(10.dp),
                                    textStyle = androidx.compose.ui.text.TextStyle(
                                        fontSize = 12.sp,
                                        color = CrispWhite
                                    )
                                )
                            }

                            Text(
                                text = "Prompt Visual Meta AI (English · Tanpa Teks Layar)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoolGray
                            )

                            OutlinedTextField(
                                value = scene.visualPrompt,
                                onValueChange = { newPrompt ->
                                    onUpdateDramaScriptScene(
                                        scene.sceneIndex,
                                        activeDialogText,
                                        scene.narasiVo,
                                        scene.voEnabled,
                                        newPrompt
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 3,
                                colors = studioTextFieldColors(),
                                shape = RoundedCornerShape(10.dp),
                                textStyle = androidx.compose.ui.text.TextStyle(
                                    fontSize = 11.sp,
                                    color = CrispWhite
                                )
                            )
                        } else {
                            val wordCount = scene.voiceOverLine
                                .trim()
                                .split(Regex("\\s+"))
                                .count { it.isNotBlank() }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Narasi VO (${if (state.audienceTarget == AudienceTarget.GLOBAL_ENGLISH) "English" else "Indonesia"})",
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(end = 8.dp),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CoolGray,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val isWordCountGood = wordCount >= 10
                                Text(
                                    text = "$wordCount kata",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isWordCountGood) StudioEmerald else StudioAmber,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }

                            OutlinedTextField(
                                value = scene.voiceOverLine,
                                onValueChange = { newVo ->
                                    onUpdateScriptScene(scene.sceneIndex, newVo, scene.visualPrompt)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2,
                                colors = studioTextFieldColors(),
                                shape = RoundedCornerShape(10.dp),
                                textStyle = androidx.compose.ui.text.TextStyle(
                                    fontSize = 12.sp,
                                    color = CrispWhite
                                )
                            )

                            Text(
                                text = "Prompt Visual (English)",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CoolGray
                            )

                            OutlinedTextField(
                                value = scene.visualPrompt,
                                onValueChange = { newPrompt ->
                                    onUpdateScriptScene(scene.sceneIndex, scene.voiceOverLine, newPrompt)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 3,
                                colors = studioTextFieldColors(),
                                shape = RoundedCornerShape(10.dp),
                                textStyle = androidx.compose.ui.text.TextStyle(
                                    fontSize = 11.sp,
                                    color = CrispWhite
                                )
                            )
                        }
                    }
                }
            }
        }
    } else {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = StudioInputBg,
            border = BorderStroke(1.dp, CardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Durasi Target: ${totalSeconds}s ($scCount Scene × ${perSceneSec}s · ${aspectOption.code})",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = CyanGlow
                )
                ScriptBlock(label = "SCENE 1 · HOOK (0–${perSceneSec}s)", content = script.hook)
                ScriptBlock(label = "SCENE 2–${(scCount - 1).coerceAtLeast(2)} · KONFLIK", content = script.body)
                ScriptBlock(label = "SCENE $scCount · KLIMAKS (${(scCount - 1) * perSceneSec}–${totalSeconds}s)", content = script.cta)
            }
        }
    }

    if (script.cliffhangerSummary.isNotBlank()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = ElevatedIndigo,
            border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = "CLIFFHANGER EPISODE ${state.dramaSeriesProfile.episodeNumber}",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    color = CyanGlow
                )
                Text(
                    text = script.cliffhangerSummary,
                    fontSize = 12.sp,
                    color = CrispWhite
                )
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = StudioAmber.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, StudioAmber.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "CATATAN KUALITAS AI",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.5.sp,
                color = StudioAmber
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = script.selfCritiqueNote,
                fontSize = 12.sp,
                color = CrispWhite
            )
        }
    }

    OutlinedTextField(
        value = revisionNote,
        onValueChange = { revisionNote = it },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Catatan revisi (opsional)", fontSize = 12.sp) },
        placeholder = { Text("Misal: Hook lebih emosional atau tempo lebih cepat", fontSize = 12.sp) },
        singleLine = true,
        colors = studioTextFieldColors(),
        shape = RoundedCornerShape(12.dp)
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = { triggerLiveRevision(revisionNote) },
            enabled = !state.isLoading,
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 46.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, CardBorder)
        ) {
            if (state.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = CyanGlow
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Merombak...", fontWeight = FontWeight.SemiBold, color = CyanGlow)
            } else {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = CoolGray, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Revisi Naskah", fontWeight = FontWeight.SemiBold, color = CrispWhite)
            }
        }
        Button(
            onClick = onApproveScript,
            enabled = !state.isLoading,
            modifier = Modifier
                .weight(1.2f)
                .defaultMinSize(minHeight = 46.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
        ) {
            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Setujui & Lanjut Produksi", fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }

    if (isDrama) {
        OutlinedButton(
            onClick = { onGenerateDramaEpisode(true) },
            enabled = !state.isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 44.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, CyanGlow)
        ) {
            Text(
                text = "Lanjut Otomatis Episode ${state.dramaSeriesProfile.episodeNumber + 1}",
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = CyanGlow
            )
        }
    }
}

@Composable
private fun ScriptBlock(label: String, content: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
            color = CoolGray
        )
        Text(
            text = content,
            fontSize = 13.sp,
            color = CrispWhite
        )
    }
}

@Composable
fun ProductionWorkspaceSection(
    state: KaryaFlowUiState,
    isSpeakingVo: Boolean,
    onCopyPromptText: (String, String) -> Unit,
    onSpeakVo: (String) -> Unit,
    onStopVo: () -> Unit,
    onShareSrt: () -> Unit,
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
    onMergeFinal30sVideo: () -> Unit,
    onProceedToVideoCheck: () -> Unit,
    onToggleAutoHybridMode: (Boolean) -> Unit = {},
    onSelectVoiceOption: (GeminiVoiceOption) -> Unit = {},
    onSelectBgmMood: (DramaBgmMood) -> Unit = {},
    onSelectCustomBgmUri: (String?) -> Unit = {},
    onImportMasterAssetImage: (String, Uri) -> Unit = { _, _ -> },
    onClearMasterAssetImage: (String) -> Unit = {},
    onLaunchMasterAssetInGoogleFlow: (MasterVisualAsset) -> Unit = {},
    onConsumePendingFlowSheetPrompt: () -> Unit = {},
    onRefreshLocalVideos: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                onRefreshLocalVideos()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }
    val isDrama = state.contentGoal == ContentGoal.DRAMA_SERIES
    val currentEp = state.dramaSeriesProfile.episodeNumber.coerceAtLeast(1)
    val aspectOption = AspectRatioOption.fromCode(state.selectedAspectRatio)
    val scCount = state.scenes.size.takeIf { it > 0 } ?: if (isDrama) 6 else state.selectedSceneCount
    val epRange = resolveEpisodeGlobalSceneRange(currentEp, scCount)
    val perSceneSec = if (isDrama) 10 else 5
    val totalSeconds = scCount * perSceneSec
    val activeNiche = if (state.selectedNichePreset == NichePreset.CUSTOM.label) {
        state.customNicheText.ifBlank { NichePreset.TECH.label }
    } else {
        state.selectedNichePreset
    }
    val effectiveMasterBlueprint = remember(
        state.masterStoryBlueprint,
        state.dramaSeriesProfile,
        state.selectedGenre,
        state.localMediaRefreshTick
    ) {
        GeminiService.ensureMasterVisualAssetsFromState(
            blueprint = state.masterStoryBlueprint,
            profile = state.dramaSeriesProfile,
            storyGenre = state.selectedGenre
        )
    }
    val masterAssets = remember(effectiveMasterBlueprint, state.localMediaRefreshTick) {
        effectiveMasterBlueprint?.masterVisualAssets.orEmpty()
    }
    var showInlineMasterManager by remember { mutableStateOf(false) }
    var pendingMasterImportAssetId by remember { mutableStateOf<String?>(null) }
    val importMasterSheetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { pickedUri ->
        val targetId = pendingMasterImportAssetId
        pendingMasterImportAssetId = null
        if (pickedUri != null && !targetId.isNullOrBlank()) {
            onImportMasterAssetImage(targetId, pickedUri)
        }
    }

    if (masterAssets.isNotEmpty() || isDrama) {
        MasterVisualProductionStatusCard(
            masterAssets = masterAssets,
            mediaRefreshTick = state.localMediaRefreshTick,
            isExpanded = showInlineMasterManager,
            onToggleExpanded = { showInlineMasterManager = !showInlineMasterManager }
        )
        if (showInlineMasterManager && effectiveMasterBlueprint != null) {
            MasterVisualAssetSheetSection(
                blueprint = effectiveMasterBlueprint,
                mediaRefreshTick = state.localMediaRefreshTick,
                onCopyPromptText = onCopyPromptText,
                onLaunchMasterAssetInGoogleFlow = onLaunchMasterAssetInGoogleFlow,
                onImportMasterAssetImage = onImportMasterAssetImage,
                onClearMasterAssetImage = onClearMasterAssetImage
            )
        }
    }

    if (state.scenes.isEmpty()) {
        if (masterAssets.isNotEmpty() || !state.pendingFlowSheetPrompt.isNullOrBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ElevatedIndigo,
                    border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.65f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "STUDIO GOOGLE FLOW — MASTER CHARACTER & LOCATION SHEET (MODE GAMBAR)",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp,
                            color = CyanGlow
                        )
                        Text(
                            text = if (!state.pendingFlowSheetTitle.isNullOrBlank()) {
                                "Sedang menyiapkan: ${state.pendingFlowSheetTitle}. Pastikan Google Flow berada di mode Gambar/Image, klik Generate, unduh hasilnya, lalu simpan lewat tombol Simpan / Impor Gambar di bawah."
                            } else {
                                "Buat gambar Master Karakter & Lokasi multi-sudut terlebih dahulu di Google Flow (Mode Gambar), lalu simpan hasilnya sebelum menyusun & merender episode."
                            },
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = CrispWhite
                        )
                        if (masterAssets.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                masterAssets.forEach { asset ->
                                    val saved = asset.localImagePath.isNotBlank() && File(asset.localImagePath).exists()
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = SlateNavy,
                                        border = BorderStroke(
                                            1.dp,
                                            if (saved) StudioEmerald.copy(alpha = 0.7f) else CyanGlow.copy(alpha = 0.45f)
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = "${asset.assetType.badge}: ${asset.title}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = CrispWhite,
                                                maxLines = 1
                                            )
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                OutlinedButton(
                                                    onClick = {
                                                        onLaunchMasterAssetInGoogleFlow(asset)
                                                        openGoogleFlowApp(context, asset.storyboardPrompt)
                                                    },
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(1.dp, CyanGlow),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Text("Buat di Google Flow", fontSize = 10.sp, color = CyanGlow, fontWeight = FontWeight.Bold)
                                                }
                                                OutlinedButton(
                                                    onClick = { onCopyPromptText("Prompt ${asset.title}", asset.storyboardPrompt) },
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(1.dp, CardBorder),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Text("Salin Prompt", fontSize = 10.sp, color = CrispWhite, fontWeight = FontWeight.Bold)
                                                }
                                                OutlinedButton(
                                                    onClick = {
                                                        pendingMasterImportAssetId = asset.id
                                                        importMasterSheetLauncher.launch(arrayOf("image/*"))
                                                    },
                                                    shape = RoundedCornerShape(8.dp),
                                                    border = BorderStroke(1.dp, if (saved) StudioEmerald else ElectricIndigo),
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                                ) {
                                                    Text(
                                                        text = if (saved) "Ganti Gambar" else "Simpan / Impor Gambar",
                                                        fontSize = 10.sp,
                                                        color = if (saved) StudioEmerald else CrispWhite,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                MetaAiWebViewPanel(
                    scenes = state.scenes,
                    contentGoal = state.contentGoal,
                    audienceTarget = state.audienceTarget,
                    selectedAspectRatio = state.selectedAspectRatio,
                    selectedGenre = state.selectedGenre,
                    episodeNumber = state.dramaSeriesProfile.episodeNumber,
                    autoHybridMode = true,
                    onToggleAutoHybridMode = onToggleAutoHybridMode,
                    isFullScreen = state.isMetaAiFullScreen,
                    isAutoPromptRunning = state.autoPromptRunning,
                    autoStartProduction = false,
                    modelPhotoUri = state.modelPhotoUri,
                    productPhotoUris = state.productPhotoUris,
                    lastFrameUri = state.lastFrameUri,
                    referenceFrameFile = state.referenceFrameFile,
                    masterVisualAssets = masterAssets,
                    pendingFlowSheetPrompt = state.pendingFlowSheetPrompt,
                    pendingFlowSheetTitle = state.pendingFlowSheetTitle,
                    onConsumePendingFlowSheetPrompt = onConsumePendingFlowSheetPrompt,
                    metaAiLoginEmail = state.metaAiLoginEmail,
                    metaAiLoginPassword = state.metaAiLoginPassword,
                    onToggleFullScreen = onToggleFullScreenMetaAi,
                    onConsumeAutoStartProduction = onConsumeAutoStartProduction,
                    onToggleAutoPrompt = onToggleAutoPrompt,
                    onResetProduction = onResetProduction,
                    onVideoReady = onVideoReadyFromWebView,
                    onOpenManualFilePicker = onOpenManualWebViewFilePicker,
                    onCopyPromptText = onCopyPromptText
                )
            }
            return
        }
        Text(
            text = "Setujui naskah pada langkah Review untuk membuka daftar prompt visual (${aspectOption.code}), Voice-Over Gemini, dan studio render.",
            fontSize = 13.sp,
            color = CoolGray
        )
        return
    }

    val readySceneClips = remember(state.downloadedClips, scCount) {
        state.downloadedClips
            .filter { it.sceneIndex in 1..scCount }
            .sortedBy { it.sceneIndex }
            .distinctBy { it.sceneIndex }
    }
    val coroutineScope = rememberCoroutineScope()
    var pendingImportSceneIndex by remember { mutableIntStateOf(1) }
    val importSceneVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { pickedUri ->
        if (pickedUri == null) return@rememberLauncherForActivityResult
        val targetSceneIdx = pendingImportSceneIndex.coerceIn(1, scCount.coerceAtLeast(1))
        val globalImportNum = resolveGlobalSceneNumber(targetSceneIdx, currentEp, isDrama)
        val importDisplayLabel = if (isDrama) "Adegan ${formatGlobalSceneNumber2(globalImportNum)}" else "Scene $targetSceneIdx"
        coroutineScope.launch {
            val savedFile = withContext(Dispatchers.IO) {
                runCatching {
                    val destFile = ProjectStoragePaths.getSceneClipFile(
                        context = context,
                        slotOneBased = targetSceneIdx,
                        episodeNumber = currentEp,
                        isDramaSeries = isDrama
                    )
                    val epDir = (destFile.parentFile ?: context.filesDir).apply { mkdirs() }
                    val tempFile = File(
                        epDir,
                        "scene_${targetSceneIdx}.${System.currentTimeMillis()}.import.tmp"
                    )
                    try {
                        val input = context.contentResolver.openInputStream(pickedUri)
                            ?: return@runCatching null
                        input.use { stream ->
                            FileOutputStream(tempFile).use { out ->
                                stream.copyTo(out)
                            }
                        }
                        if (!tempFile.exists() || tempFile.length() <= 10_000L) {
                            tempFile.delete()
                            return@runCatching null
                        }
                        if (destFile.exists()) destFile.delete()
                        val moved = tempFile.renameTo(destFile)
                        if (!moved) {
                            tempFile.inputStream().use { src ->
                                FileOutputStream(destFile).use { dst ->
                                    src.copyTo(dst)
                                }
                            }
                            tempFile.delete()
                        }
                        destFile.takeIf { it.exists() && it.length() > 10_000L }
                    } catch (_: Throwable) {
                        tempFile.delete()
                        null
                    }
                }.getOrNull()
            }
            if (savedFile != null) {
                onVideoReadyFromWebView(
                    targetSceneIdx,
                    Uri.fromFile(savedFile).toString()
                ) { success, errMsg ->
                    Toast.makeText(
                        context,
                        if (success) {
                            "Video $importDisplayLabel diimpor & tersimpan!"
                        } else {
                            errMsg ?: "Gagal menyimpan video $importDisplayLabel."
                        },
                        Toast.LENGTH_SHORT
                    ).show()
                }
            } else {
                Toast.makeText(
                    context,
                    "Gagal membaca file MP4 untuk $importDisplayLabel.",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }
    var showResetConfirmDialog by remember { mutableStateOf(false) }

    if (showResetConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showResetConfirmDialog = false },
            containerColor = SlateNavy,
            titleContentColor = CrispWhite,
            textContentColor = CoolGray,
            title = {
                Text(
                    text = "Reset & Hapus Proyek",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = CrispWhite
                )
            },
            text = {
                Text(
                    text = "Reset & Hapus Proyek Aktif? Semua klip video dan naskah pada proyek ini akan dihapus.",
                    fontSize = 13.sp,
                    color = CoolGray
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetConfirmDialog = false
                        onStopVo()
                        onResetProduction()
                        Toast.makeText(
                            context,
                            "Proyek berhasil dihapus & studio direset.",
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricIndigo,
                        contentColor = CrispWhite
                    )
                ) {
                    Text("Ya, Hapus Proyek", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirmDialog = false }) {
                    Text("Batal", color = CoolGray, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                }
            }
        )
    }

    // Timeline Editor Progress Panel
    Surface(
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TIMELINE EDITOR (${readySceneClips.size}/$scCount KLIP)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        color = CyanGlow
                    )
                    Text(
                        text = if (isDrama) {
                            "EPISODE $currentEp (Adegan ${epRange.first} - ${epRange.last}) · $scCount Adegan × ${perSceneSec}s = ${totalSeconds}s · ${aspectOption.code}"
                        } else {
                            "$scCount Scene × ${perSceneSec}s = ${totalSeconds}s · ${aspectOption.code} · $activeNiche"
                        },
                        fontSize = 11.sp,
                        color = CoolGray
                    )
                    if (state.autoHybridMode) {
                        val flowNums = listOf(1, 5, 6).joinToString(", ") { resolveGlobalSceneNumber(it, currentEp, true).toString() }
                        val metaNums = listOf(2, 3, 4).joinToString(", ") { resolveGlobalSceneNumber(it, currentEp, true).toString() }
                        Text(
                            text = if (isDrama) {
                                "Auto Hybrid: Adegan $flowNums → Google Flow · Adegan $metaNums → Meta AI"
                            } else {
                                "Auto Hybrid: Adegan 1, 5, 6 → Google Flow · Adegan 2, 3, 4 → Meta AI"
                            },
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CyanGlow
                        )
                    }
                }
                OutlinedButton(
                    onClick = { showResetConfirmDialog = true },
                    modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CardBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = CoolGray, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Reset", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = CrispWhite)
                }
            }

            LinearProgressIndicator(
                progress = { (readySceneClips.size.toFloat() / scCount.coerceAtLeast(1)).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(4.dp)),
                color = if (readySceneClips.size >= scCount) StudioEmerald else CyanGlow,
                trackColor = CardBorder
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                (1..scCount).forEach { idx ->
                    val clip = readySceneClips.firstOrNull { it.sceneIndex == idx }
                    val dur = if (isDrama) 10 else perSceneSec
                    val startSec = (idx - 1) * dur
                    val endSec = idx * dur
                    val timeWindow = String.format("%02d:%02d - %02d:%02d", startSec / 60, startSec % 60, endSec / 60, endSec % 60)
                    val isCurrentActive = clip == null && state.autoPromptRunning && idx == readySceneClips.size + 1

                    val statusColor = when {
                        clip != null -> StudioEmerald
                        isCurrentActive -> StudioAmber
                        else -> CoolGray
                    }
                    val statusLabel = when {
                        clip != null -> "Selesai"
                        isCurrentActive -> "Proses"
                        else -> "Antrean"
                    }
                    val sceneEngine = resolveRenderEngineForScene(idx, state.autoHybridMode)
                    val isFlowEngine = sceneEngine == VideoRenderEngine.GOOGLE_FLOW
                    val engineBadgeColor = if (isFlowEngine) CyanGlow else Color(0xFFA78BFA)
                    val globalNum = resolveGlobalSceneNumber(idx, currentEp, isDrama)
                    val paddedGlobal = formatGlobalSceneNumber2(globalNum)
                    val cardDisplayLabel = if (isDrama) "Adegan $paddedGlobal" else "Scene $idx"
                    val expectedFileName = buildEpisodeSceneClipFileName(currentEp, idx, isDrama)

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SlateNavy,
                        border = BorderStroke(
                            width = 1.dp,
                            color = when {
                                clip != null -> StudioEmerald.copy(alpha = 0.55f)
                                isCurrentActive -> StudioAmber.copy(alpha = 0.65f)
                                else -> CardBorder
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .background(statusColor.copy(alpha = 0.16f), RoundedCornerShape(9.dp))
                                        .border(1.dp, statusColor.copy(alpha = 0.5f), RoundedCornerShape(9.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isDrama) paddedGlobal else idx.toString().padStart(2, '0'),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = statusColor
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "$cardDisplayLabel (${dur}s)",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = CrispWhite,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = engineBadgeColor.copy(alpha = 0.14f),
                                            border = BorderStroke(1.dp, engineBadgeColor.copy(alpha = 0.5f))
                                        ) {
                                            Text(
                                                text = sceneEngine.badgeLabel,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = engineBadgeColor,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                    Text(
                                        text = clip?.let { savedClip ->
                                            val locationPrefix = if (
                                                savedClip.localPath.contains("/files/") ||
                                                savedClip.fileName.startsWith("scene_", ignoreCase = true) ||
                                                savedClip.fileName.startsWith("ep", ignoreCase = true)
                                            ) {
                                                savedClip.fileName
                                            } else {
                                                "Movies/KARYAFLOW_AI/${savedClip.fileName}"
                                            }
                                            "$timeWindow · $locationPrefix" + if (savedClip.driveBackedUp) " · Drive" else ""
                                        } ?: "$timeWindow · $expectedFileName (${dur}s)",
                                        fontSize = 10.sp,
                                        color = CoolGray,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (isDrama) {
                                        val shotLabel = state.scenes.firstOrNull { it.sceneIndex == idx }
                                            ?.cameraShotLabel
                                            ?.ifBlank { DramaCameraShot.resolveForScene(idx).badgeLabel }
                                            ?: DramaCameraShot.resolveForScene(idx).badgeLabel
                                        Text(
                                            text = "Kamera: $shotLabel",
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = StudioAmber,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = statusColor.copy(alpha = 0.16f)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (clip != null) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = StudioEmerald,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                        Text(
                                            text = statusLabel,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = statusColor,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }

                            if (isCurrentActive) {
                                LinearProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(2.dp)),
                                    color = StudioAmber,
                                    trackColor = CardBorder
                                )
                            } else {
                                LinearProgressIndicator(
                                    progress = { if (clip != null) 1f else 0.06f },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(3.dp)
                                        .clip(RoundedCornerShape(2.dp)),
                                    color = if (clip != null) StudioEmerald else CardBorder,
                                    trackColor = CardBorder
                                )
                            }

                            val scenePromptObj = state.scenes.firstOrNull { it.sceneIndex == idx }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val promptToCopy = scenePromptObj?.let { sc ->
                                            buildFinalMetaAiPrompt(
                                                scene = sc,
                                                refPrefix = "",
                                                aspectRatio = aspectOption,
                                                storyGenre = state.selectedGenre,
                                                contentGoal = state.contentGoal,
                                                audienceTarget = state.audienceTarget,
                                                episodeNumber = state.dramaSeriesProfile.episodeNumber,
                                                engine = sceneEngine
                                            )
                                        }.orEmpty().ifBlank { scenePromptObj?.visualPrompt.orEmpty() }

                                        if (promptToCopy.isBlank()) {
                                            Toast.makeText(
                                                context,
                                                "Prompt $cardDisplayLabel belum tersedia.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        } else {
                                            runCatching {
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                                clipboard?.setPrimaryClip(
                                                    ClipData.newPlainText("Prompt $cardDisplayLabel", promptToCopy)
                                                )
                                            }
                                            onCopyPromptText("Prompt $cardDisplayLabel", promptToCopy)
                                            Toast.makeText(
                                                context,
                                                "Prompt $cardDisplayLabel disalin!",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 36.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, CardBorder),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        tint = CyanGlow,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Salin Prompt",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CrispWhite,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        val promptToCopy = scenePromptObj?.let { sc ->
                                            buildFinalMetaAiPrompt(
                                                scene = sc,
                                                refPrefix = "",
                                                aspectRatio = aspectOption,
                                                storyGenre = state.selectedGenre,
                                                contentGoal = state.contentGoal,
                                                audienceTarget = state.audienceTarget,
                                                episodeNumber = state.dramaSeriesProfile.episodeNumber,
                                                engine = sceneEngine
                                            )
                                        }.orEmpty().ifBlank { scenePromptObj?.visualPrompt.orEmpty() }
                                        openGoogleFlowApp(context, promptToCopy)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 36.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.7f)),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = CyanGlow,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        text = "Buka di Aplikasi Flow",
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = CyanGlow,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        pendingImportSceneIndex = idx
                                        importSceneVideoLauncher.launch(arrayOf("video/*"))
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .defaultMinSize(minHeight = 36.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    border = BorderStroke(
                                        1.dp,
                                        if (clip != null) StudioEmerald.copy(alpha = 0.65f) else CyanGlow.copy(alpha = 0.7f)
                                    ),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FileUpload,
                                        contentDescription = null,
                                        tint = if (clip != null) StudioEmerald else CyanGlow,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "Save / Impor MP4",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (clip != null) StudioEmerald else CyanGlow,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Primary Fullscreen Meta AI Studio launcher button
    Button(
        onClick = { onToggleFullScreenMetaAi(true) },
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = ElectricIndigo,
            contentColor = CrispWhite
        )
    ) {
        Icon(
            imageVector = Icons.Rounded.Movie,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = if (state.autoHybridMode) {
                "Buka Studio Hybrid Flow + Meta AI (${readySceneClips.size}/$scCount Klip)"
            } else {
                "Buka Studio Meta AI (${readySceneClips.size}/$scCount Klip)"
            },
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }

    // Studio Hybrid / Meta AI WebView & Auto-Login
    Text(
        text = if (state.autoHybridMode) {
            "STUDIO AUTO HYBRID (GOOGLE FLOW + META AI) & AUTO-DOWNLOADER"
        } else {
            "STUDIO META AI & AUTO-DOWNLOADER"
        },
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp,
        color = CoolGray
    )

    MetaAiAutoLoginCard(
        savedEmail = state.metaAiLoginEmail,
        savedPassword = state.metaAiLoginPassword,
        onSaveCredentials = onSaveMetaAiLoginCredentials,
        onClearCredentials = onClearMetaAiLoginCredentials
    )

    val savedCharCount = masterAssets.count {
        it.assetType == MasterVisualAssetType.CHARACTER &&
            it.localImagePath.isNotBlank() && File(it.localImagePath).exists()
    }
    val savedLocCount = masterAssets.count {
        it.assetType == MasterVisualAssetType.LOCATION &&
            it.localImagePath.isNotBlank() && File(it.localImagePath).exists()
    }
    if (savedCharCount > 0 || savedLocCount > 0) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(10.dp),
            color = StudioEmerald.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, StudioEmerald.copy(alpha = 0.5f))
        ) {
            Text(
                text = "Referensi Master Visual Aktif: $savedCharCount Gambar Karakter · $savedLocCount Gambar Lokasi otomatis disuntikkan ke Google Flow & Meta AI bersama frame kontinuitas.",
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = StudioEmerald
            )
        }
    }

    MetaAiWebViewPanel(
        scenes = state.scenes,
        contentGoal = state.contentGoal,
        audienceTarget = state.audienceTarget,
        selectedAspectRatio = state.selectedAspectRatio,
        selectedGenre = state.selectedGenre,
        episodeNumber = state.dramaSeriesProfile.episodeNumber,
        autoHybridMode = state.autoHybridMode,
        onToggleAutoHybridMode = onToggleAutoHybridMode,
        isFullScreen = state.isMetaAiFullScreen,
        isAutoPromptRunning = state.autoPromptRunning,
        autoStartProduction = state.autoStartProduction,
        modelPhotoUri = state.modelPhotoUri,
        productPhotoUris = state.productPhotoUris,
        lastFrameUri = state.lastFrameUri,
        referenceFrameFile = state.referenceFrameFile,
        masterVisualAssets = masterAssets,
        pendingFlowSheetPrompt = state.pendingFlowSheetPrompt,
        pendingFlowSheetTitle = state.pendingFlowSheetTitle,
        onConsumePendingFlowSheetPrompt = onConsumePendingFlowSheetPrompt,
        metaAiLoginEmail = state.metaAiLoginEmail,
        metaAiLoginPassword = state.metaAiLoginPassword,
        onToggleFullScreen = onToggleFullScreenMetaAi,
        onConsumeAutoStartProduction = onConsumeAutoStartProduction,
        onToggleAutoPrompt = onToggleAutoPrompt,
        onResetProduction = onResetProduction,
        onVideoReady = onVideoReadyFromWebView,
        onOpenManualFilePicker = onOpenManualWebViewFilePicker,
        onCopyPromptText = onCopyPromptText
    )

    // Voice Over & Subtitle Controls
    Text(
        text = "AUDIO NARASI GEMINI (${state.selectedVoiceOption.label}) & SUBTITLE",
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp,
        color = CoolGray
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
                    .defaultMinSize(minHeight = 40.dp)
                    .clickable { onSelectVoiceOption(voice) },
                shape = RoundedCornerShape(10.dp),
                color = if (isSelected) ElevatedIndigo else StudioInputBg,
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) CyanGlow else CardBorder
                )
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = voice.label,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (isSelected) CrispWhite else CoolGray,
                        maxLines = 1
                    )
                }
            }
        }
    }

    val speakableVoPreview = remember(state.voiceOverText, state.scenes, isDrama) {
        if (!isDrama) {
            state.voiceOverText
        } else {
            val activeVoLines = state.scenes
                .filter { it.voEnabled && it.narasiVo.isNotBlank() }
                .joinToString(". ") { it.narasiVo.trim() }
            activeVoLines.ifBlank {
                state.scenes.joinToString(". ") { it.dialogAktor.ifBlank { it.voiceOverLine } }
            }
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = {
                if (isSpeakingVo) onStopVo() else onSpeakVo(speakableVoPreview)
            },
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 44.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, CardBorder)
        ) {
            Icon(
                imageVector = if (isSpeakingVo) Icons.Rounded.Stop else Icons.Rounded.VolumeUp,
                contentDescription = null,
                tint = if (isSpeakingVo) StudioAmber else CyanGlow,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isSpeakingVo) "Stop VO" else if (isDrama) "Putar VO Selektif" else "Putar VO",
                fontSize = 12.sp,
                color = CrispWhite
            )
        }

        OutlinedButton(
            onClick = onShareSrt,
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 44.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, CardBorder)
        ) {
            Icon(Icons.Rounded.Download, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Ekspor .SRT", fontSize = 12.sp, color = CrispWhite)
        }
    }

    val customBgmPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { pickedUri ->
        if (pickedUri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    pickedUri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            onSelectCustomBgmUri(pickedUri.toString())
            onSelectBgmMood(DramaBgmMood.CUSTOM_MP3)
            Toast.makeText(context, "Audio BGM kustom dipilih!", Toast.LENGTH_SHORT).show()
        }
    }

    if (isDrama) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = StudioInputBg,
            border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            tint = StudioAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "MUSIK LATAR DRAMA (BGM + DUCKING) & SFX",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            color = StudioAmber
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = ElevatedIndigo,
                        border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.5f))
                    ) {
                        Text(
                            text = if (state.selectedBgmMood == DramaBgmMood.NONE) "OFF" else "AUTO 0–60s",
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (state.selectedBgmMood == DramaBgmMood.NONE) CoolGray else CyanGlow
                        )
                    }
                }

                Text(
                    text = "BGM mengalun kontinu sepanjang 60s (Auto-Ducking 20% saat dialog/VO · 45% saat jeda) + Boom SFX klimaks di 50s & 58s.",
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    color = CoolGray
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    DramaBgmMood.entries.forEach { mood ->
                        val isSelected = state.selectedBgmMood == mood
                        Surface(
                            modifier = Modifier
                                .defaultMinSize(minHeight = 36.dp)
                                .clickable {
                                    if (mood == DramaBgmMood.CUSTOM_MP3 && state.customBgmUri.isNullOrBlank()) {
                                        customBgmPickerLauncher.launch(arrayOf("audio/*"))
                                    } else {
                                        onSelectBgmMood(mood)
                                    }
                                },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSelected) ElevatedIndigo else ObsidianBg.copy(alpha = 0.55f),
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) StudioAmber else CardBorder
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mood.label,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (isSelected) CrispWhite else CoolGray,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                if (state.selectedBgmMood == DramaBgmMood.CUSTOM_MP3) {
                    val customAudioLabel = remember(state.customBgmUri) {
                        state.customBgmUri?.let { uriStr ->
                            DocumentFile.fromSingleUri(context, Uri.parse(uriStr))?.name ?: "File audio kustom terpilih"
                        } ?: "Belum memilih file MP3/M4A/WAV"
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = customAudioLabel,
                            modifier = Modifier.weight(1f),
                            fontSize = 11.sp,
                            color = if (state.customBgmUri.isNullOrBlank()) StudioAmber else StudioEmerald,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        OutlinedButton(
                            onClick = { customBgmPickerLauncher.launch(arrayOf("audio/*")) },
                            shape = RoundedCornerShape(9.dp),
                            border = BorderStroke(1.dp, CyanGlow),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Pilih Audio MP3", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = CyanGlow)
                        }
                    }
                }
            }
        }
    }

    // Prompt Cards
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (isDrama) {
                "DAFTAR PROMPT (EP $currentEp · Adegan ${epRange.first}–${epRange.last})"
            } else {
                "DAFTAR PROMPT ($scCount SCENE)"
            },
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = CoolGray
        )
        OutlinedButton(
            onClick = {
                val allText = state.scenes.joinToString("\n\n") { scene ->
                    val durSec = if (isDrama) 10 else perSceneSec
                    val startSec = (scene.sceneIndex - 1) * durSec
                    val endSec = scene.sceneIndex * durSec
                    val timeLabel = String.format("%02d:%02d - %02d:%02d", startSec / 60, startSec % 60, endSec / 60, endSec % 60)
                    val roleText = if (scene.roleLabel.isNotBlank()) " — ${scene.roleLabel}" else ""
                    val engine = resolveRenderEngineForScene(scene.sceneIndex, state.autoHybridMode)
                    val globalNum = resolveGlobalSceneNumber(scene.sceneIndex, currentEp, isDrama)
                    val formattedPrompt = buildFinalMetaAiPrompt(
                        scene = scene,
                        refPrefix = "",
                        aspectRatio = aspectOption,
                        storyGenre = state.selectedGenre,
                        contentGoal = state.contentGoal,
                        audienceTarget = state.audienceTarget,
                        episodeNumber = currentEp,
                        engine = engine
                    )
                    if (isDrama) {
                        val dlg = scene.dialogAktor.ifBlank { scene.voiceOverLine }
                        val voPart = if (scene.voEnabled && scene.narasiVo.isNotBlank()) "\n[Narasi VO]: ${scene.narasiVo}" else "\n[Narasi VO]: (Tanpa VO — Fokus Dialog Aktor)"
                        "Adegan ${formatGlobalSceneNumber2(globalNum)} ($timeLabel · 10s) ${engine.badgeLabel}$roleText\n[Dialog Aktor]: $dlg$voPart\n[Prompt ${engine.shortName}]: $formattedPrompt"
                    } else {
                        "Scene ${scene.sceneIndex} ($timeLabel · ${durSec}s) ${engine.badgeLabel}$roleText\n[VO]: ${scene.voiceOverLine}\n[Prompt ${engine.shortName}]: $formattedPrompt"
                    }
                }
                val copyLabel = if (isDrama) {
                    "Semua Prompt (Ep $currentEp · Adegan ${epRange.first}–${epRange.last})"
                } else {
                    "Semua Prompt ($scCount Scene)"
                }
                onCopyPromptText(copyLabel, allText)
            },
            modifier = Modifier.defaultMinSize(minHeight = 40.dp),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, CardBorder),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(14.dp))
            Spacer(modifier = Modifier.width(5.dp))
            Text("Salin Semua", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = CrispWhite)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        state.scenes.forEach { scene ->
            val durSec = if (isDrama) 10 else perSceneSec
            val startSec = (scene.sceneIndex - 1) * durSec
            val endSec = scene.sceneIndex * durSec
            val timeLabel = String.format("%02d:%02d - %02d:%02d", startSec / 60, startSec % 60, endSec / 60, endSec % 60)
            val sceneEngine = resolveRenderEngineForScene(scene.sceneIndex, state.autoHybridMode)
            val isFlowEngine = sceneEngine == VideoRenderEngine.GOOGLE_FLOW
            val engineBadgeColor = if (isFlowEngine) CyanGlow else Color(0xFFA78BFA)
            val globalNum = resolveGlobalSceneNumber(scene.sceneIndex, currentEp, isDrama)
            val paddedGlobal = formatGlobalSceneNumber2(globalNum)
            val formattedMetaPrompt = buildFinalMetaAiPrompt(
                scene = scene,
                refPrefix = "",
                aspectRatio = aspectOption,
                storyGenre = state.selectedGenre,
                contentGoal = state.contentGoal,
                audienceTarget = state.audienceTarget,
                episodeNumber = currentEp,
                engine = sceneEngine
            )
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StudioInputBg,
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (isDrama) "Adegan $paddedGlobal · $timeLabel" else "Scene ${scene.sceneIndex} · $timeLabel",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = CyanGlow,
                                maxLines = 1
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = engineBadgeColor.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, engineBadgeColor.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = sceneEngine.badgeLabel,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = engineBadgeColor,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            if (isDrama) {
                                val shotLabel = scene.cameraShotLabel.ifBlank {
                                    DramaCameraShot.resolveForScene(scene.sceneIndex).badgeLabel
                                }
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = StudioAmber.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, StudioAmber.copy(alpha = 0.5f))
                                ) {
                                    Text(
                                        text = shotLabel,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = StudioAmber,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                        Surface(
                            modifier = Modifier.clickable {
                                onCopyPromptText(
                                    if (isDrama) "Prompt Adegan $paddedGlobal" else "Prompt Scene ${scene.sceneIndex}",
                                    formattedMetaPrompt
                                )
                            },
                            shape = RoundedCornerShape(8.dp),
                            color = ElevatedIndigo,
                            border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(12.dp))
                                Text("Salin", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CrispWhite)
                            }
                        }
                    }

                    if (isDrama) {
                        val dlg = scene.dialogAktor.ifBlank { scene.voiceOverLine }
                        Text(
                            text = "Dialog: \"$dlg\"",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = CrispWhite
                        )
                        Text(
                            text = if (scene.voEnabled && scene.narasiVo.isNotBlank()) {
                                "VO Aktif: ${scene.narasiVo}"
                            } else {
                                "Tanpa VO · Audio Dialog Meta AI 100%"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (scene.voEnabled && scene.narasiVo.isNotBlank()) StudioEmerald else CoolGray
                        )
                    } else {
                        Text(
                            text = scene.voiceOverLine,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = CrispWhite
                        )
                    }

                    Text(
                        text = scene.visualPrompt,
                        fontSize = 11.sp,
                        color = CoolGray,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    // Drive Backup & Continuity Card
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = StudioInputBg,
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Backup Otomatis Google Drive",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = CrispWhite
                    )
                    val folderLabel = remember(state.driveFolderUri) {
                        state.driveFolderUri?.let { uriStr ->
                            DocumentFile.fromTreeUri(context, Uri.parse(uriStr))?.name ?: "Folder terpilih"
                        } ?: "Belum pilih folder Drive"
                    }
                    Text(text = folderLabel, fontSize = 11.sp, color = CoolGray)
                    val cleanupNote = remember(
                        state.autoDeleteDriveEnabled,
                        state.driveFolderUri,
                        state.lastDriveCleanupTimestamp,
                        state.lastDriveCleanupDeletedCount
                    ) {
                        when {
                            !state.autoDeleteDriveEnabled -> "Auto-Hapus Drive (2 Hari): Nonaktif"
                            state.driveFolderUri.isNullOrBlank() -> "Auto-Hapus Drive (2 Hari): Aktif (menunggu Drive terhubung)"
                            state.lastDriveCleanupTimestamp > 0L -> {
                                val deletedSuffix = if (state.lastDriveCleanupDeletedCount > 0) {
                                    " · ${state.lastDriveCleanupDeletedCount} file lama dihapus"
                                } else {
                                    ""
                                }
                                "Auto-Hapus Drive (2 Hari): Aktif · ${DailyScheduleManager.formatWibTimestamp(state.lastDriveCleanupTimestamp)}$deletedSuffix"
                            }
                            else -> "Auto-Hapus Drive (2 Hari): Aktif"
                        }
                    }
                    Text(text = cleanupNote, fontSize = 10.sp, color = CyanGlow)
                }
                Switch(
                    checked = state.autoDriveBackup,
                    onCheckedChange = { checked ->
                        if (checked && state.driveFolderUri == null) {
                            onPickDriveFolder()
                        } else {
                            onToggleAutoDriveBackup(checked)
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = ElectricIndigo,
                        checkedThumbColor = CrispWhite,
                        uncheckedTrackColor = SlateNavy,
                        uncheckedThumbColor = CoolGray
                    )
                )
            }
            OutlinedButton(
                onClick = onPickDriveFolder,
                modifier = Modifier.defaultMinSize(minHeight = 42.dp),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pilih Folder Drive", fontSize = 12.sp, color = CrispWhite)
            }
        }
    }

    if (!state.finalVideoFileName.isNullOrBlank()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = StudioEmerald.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, StudioEmerald.copy(alpha = 0.6f))
        ) {
            Text(
                text = "Ekspor Final ${totalSeconds}s Siap: Movies/KARYAFLOW_AI/${state.finalVideoFileName}",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = StudioEmerald
            )
        }
    }

    DramaBoxMergeWithSubtitleRow(
        totalSeconds = totalSeconds,
        isMergingVideo = state.isMergingVideo,
        mergeEnabled = !state.isMergingVideo && !state.isLoading && readySceneClips.size >= scCount,
        subtitleEnabled = state.burnSubtitleOverlay,
        onToggleSubtitle = onToggleBurnSubtitleOverlay,
        onMergeClick = onMergeFinal30sVideo
    )

    OutlinedButton(
        onClick = onProceedToVideoCheck,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 44.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Text("Buka Pratinjau Video", fontWeight = FontWeight.SemiBold, color = CrispWhite)
    }
}

@Composable
private fun MetaAiAutoLoginCard(
    savedEmail: String,
    savedPassword: String,
    onSaveCredentials: (String, String) -> Unit,
    onClearCredentials: () -> Unit
) {
    val hasSavedCreds = savedEmail.isNotBlank() && savedPassword.isNotBlank()
    var expanded by remember { mutableStateOf(false) }
    var emailInput by remember(savedEmail) { mutableStateOf(savedEmail) }
    var passwordInput by remember(savedPassword) { mutableStateOf(savedPassword) }
    var showPassword by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = StudioInputBg,
        border = BorderStroke(1.dp, if (hasSavedCreds) StudioEmerald.copy(alpha = 0.7f) else CardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 44.dp)
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = if (hasSavedCreds) StudioEmerald else CyanGlow,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Auto-Login Meta AI (Lokal)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = CrispWhite
                        )
                        Text(
                            text = if (hasSavedCreds) {
                                "Tersimpan terenkripsi di perangkat"
                            } else {
                                "Opsional · Isi sekali untuk auto-fill login"
                            },
                            fontSize = 11.sp,
                            color = if (hasSavedCreds) StudioEmerald else CoolGray
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Tutup" else "Buka",
                    tint = CoolGray
                )
            }

            androidx.compose.animation.AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Disimpan terenkripsi lokal di perangkat melalui EncryptedSharedPreferences.",
                        fontSize = 11.sp,
                        color = CoolGray
                    )

                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Email / Username Instagram / Facebook", fontSize = 11.sp) },
                        placeholder = { Text("nama@email.com atau username_ig", fontSize = 11.sp) },
                        singleLine = true,
                        colors = studioTextFieldColors(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Password", fontSize = 11.sp) },
                        placeholder = { Text("Masukkan password akun", fontSize = 11.sp) },
                        singleLine = true,
                        colors = studioTextFieldColors(),
                        visualTransformation = if (showPassword) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { showPassword = !showPassword }) {
                                Icon(
                                    imageVector = if (showPassword) {
                                        Icons.Rounded.VisibilityOff
                                    } else {
                                        Icons.Rounded.Visibility
                                    },
                                    tint = CoolGray,
                                    contentDescription = if (showPassword) "Sembunyikan password" else "Lihat password"
                                )
                            }
                        },
                        shape = RoundedCornerShape(10.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onSaveCredentials(emailInput, passwordInput) },
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 44.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
                        ) {
                            Text("Simpan Lokal", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        if (hasSavedCreds) {
                            OutlinedButton(
                                onClick = {
                                    emailInput = ""
                                    passwordInput = ""
                                    onClearCredentials()
                                },
                                modifier = Modifier.defaultMinSize(minHeight = 44.dp),
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, CardBorder)
                            ) {
                                Text("Hapus", fontSize = 12.sp, color = CoolGray)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DramaBoxMergeWithSubtitleRow(
    totalSeconds: Int,
    isMergingVideo: Boolean,
    mergeEnabled: Boolean,
    subtitleEnabled: Boolean,
    onToggleSubtitle: (Boolean) -> Unit,
    onMergeClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = onMergeClick,
            enabled = mergeEnabled,
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 52.dp),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ElectricIndigo,
                contentColor = CrispWhite,
                disabledContainerColor = ElevatedIndigo.copy(alpha = 0.45f),
                disabledContentColor = CoolGray
            )
        ) {
            Text(
                text = if (isMergingVideo) {
                    "Menggabungkan (${totalSeconds}s)..."
                } else {
                    "Gabungkan Video Final (${totalSeconds}s)"
                },
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }

        Surface(
            modifier = Modifier
                .defaultMinSize(minHeight = 52.dp)
                .clickable { onToggleSubtitle(!subtitleEnabled) },
            shape = RoundedCornerShape(12.dp),
            color = if (subtitleEnabled) ElevatedIndigo else StudioInputBg,
            border = BorderStroke(
                width = 1.dp,
                color = if (subtitleEnabled) StudioAmber else CardBorder
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(horizontalAlignment = Alignment.Start) {
                    Text(
                        text = "Subtitle DramaBox",
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = CrispWhite,
                        maxLines = 1,
                        softWrap = false
                    )
                    Text(
                        text = if (subtitleEnabled) "ON" else "OFF",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (subtitleEnabled) StudioAmber else CoolGray,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Switch(
                    checked = subtitleEnabled,
                    onCheckedChange = onToggleSubtitle,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = ElectricIndigo,
                        checkedThumbColor = StudioAmber,
                        uncheckedTrackColor = SlateNavy,
                        uncheckedThumbColor = CoolGray
                    )
                )
            }
        }
    }
}

@Composable
private fun VideoCheckWorkspaceSection(
    state: KaryaFlowUiState,
    onRefreshLocalClips: () -> Unit,
    onToggleBurnSubtitleOverlay: (Boolean) -> Unit,
    onMergeFinal30sVideo: () -> Unit,
    onApproveVideo: () -> Unit,
    onRepeatProduction: () -> Unit
) {
    val isDrama = state.contentGoal == ContentGoal.DRAMA_SERIES
    val currentEp = state.dramaSeriesProfile.episodeNumber.coerceAtLeast(1)
    val aspectOption = AspectRatioOption.fromCode(state.selectedAspectRatio)
    val scCount = if (isDrama) 6 else (state.scenes.size.takeIf { it > 0 } ?: state.selectedSceneCount)
    val epRange = resolveEpisodeGlobalSceneRange(currentEp, scCount)
    val perSceneSec = if (isDrama) 10 else (state.scenes.firstOrNull()?.durationSec?.coerceAtLeast(5) ?: 5)
    val totalSeconds = if (isDrama) scCount * 10 else (state.scenes.sumOf { it.durationSec.coerceAtLeast(5) }.takeIf { it > 0 } ?: (scCount * perSceneSec))
    val sceneClips = remember(state.downloadedClips, scCount) {
        state.downloadedClips
            .filter { it.sceneIndex in 1..scCount }
            .sortedBy { it.sceneIndex }
            .distinctBy { it.sceneIndex }
    }
    val finalVideoClip = remember(state.finalVideoUri, state.finalVideoFileName, totalSeconds) {
        val uri = state.finalVideoUri
        if (!uri.isNullOrBlank()) {
            com.karyaflow.ai.domain.model.DownloadedClip(
                sceneIndex = 0,
                fileName = state.finalVideoFileName ?: "FINAL_${totalSeconds}s.mp4",
                localUri = uri
            )
        } else {
            null
        }
    }
    val previewItems = remember(finalVideoClip, sceneClips) {
        buildList {
            if (finalVideoClip != null) add(finalVideoClip)
            addAll(sceneClips)
        }
    }

    var selectedClipIdx by remember(previewItems.size, state.localMediaRefreshTick) { mutableIntStateOf(0) }
    val activeClip = previewItems.getOrNull(selectedClipIdx)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isDrama) {
                    "PRATINJAU TIMELINE EP $currentEp (Adegan ${epRange.first}–${epRange.last} · ${totalSeconds}s · ${aspectOption.code})"
                } else {
                    "PRATINJAU TIMELINE (${totalSeconds}s · ${aspectOption.code})"
                },
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = CyanGlow
            )
            Text(
                text = activeClip?.fileName ?: "Belum ada file video aktif",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = CrispWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        OutlinedButton(
            onClick = onRefreshLocalClips,
            modifier = Modifier.defaultMinSize(minHeight = 40.dp),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, CardBorder)
        ) {
            Text("↻ Scan", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = CrispWhite)
        }
    }

    state.scanStatusMessage?.takeIf { it.isNotBlank() }?.let { scanMsg ->
        Text(
            text = scanMsg,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            color = if (scanMsg.contains("dimuat", ignoreCase = true)) StudioEmerald else StudioAmber
        )
    }

    // Timeline Clip Strip (Chip Final hanya tampil jika finalVideoUri != null)
    if (previewItems.isNotEmpty()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            previewItems.forEachIndexed { idx, clip ->
                val isSelected = selectedClipIdx == idx
                val startSec = if (clip.sceneIndex == 0) 0 else (clip.sceneIndex - 1) * perSceneSec
                val endSec = if (clip.sceneIndex == 0) totalSeconds else clip.sceneIndex * perSceneSec
                val tc = String.format("%02d:%02d-%02d:%02d", startSec / 60, startSec % 60, endSec / 60, endSec % 60)

                Surface(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .clickable { selectedClipIdx = idx },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) ElevatedIndigo else StudioInputBg,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) ElectricIndigo else CardBorder
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .background(
                                    color = if (clip.sceneIndex == 0) StudioEmerald else CyanGlow,
                                    shape = CircleShape
                                )
                        )
                        Column {
                            Text(
                                text = when {
                                    clip.sceneIndex == 0 -> "Final ${totalSeconds}s"
                                    isDrama -> "Adegan ${formatGlobalSceneNumber2(resolveGlobalSceneNumber(clip.sceneIndex, currentEp, true))}"
                                    else -> "Scene ${clip.sceneIndex}"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CrispWhite
                            )
                            Text(
                                text = tc,
                                fontSize = 9.sp,
                                color = CoolGray
                            )
                        }
                    }
                }
            }
        }
    }

    if (finalVideoClip == null) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = StudioInputBg,
            border = BorderStroke(1.dp, CardBorder)
        ) {
            Text(
                text = "Belum ada video final. Selesaikan render & penggabungan klip di 05 Bima terlebih dahulu.",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 22.dp),
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                color = CoolGray
            )
        }
    }

    if (activeClip != null) {
        ExoVideoPlayer(
            videoUriString = activeClip.localUri,
            aspectRatio = aspectOption.ratioFloat,
            refreshKey = state.localMediaRefreshTick
        )
    }

    if (sceneClips.size >= scCount) {
        DramaBoxMergeWithSubtitleRow(
            totalSeconds = totalSeconds,
            isMergingVideo = state.isMergingVideo,
            mergeEnabled = !state.isMergingVideo && !state.isLoading,
            subtitleEnabled = state.burnSubtitleOverlay,
            onToggleSubtitle = onToggleBurnSubtitleOverlay,
            onMergeClick = onMergeFinal30sVideo
        )
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onRepeatProduction,
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 46.dp),
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, CardBorder)
        ) {
            Text("Ulangi Produksi", fontWeight = FontWeight.SemiBold, color = CrispWhite)
        }
        Button(
            onClick = onApproveVideo,
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 46.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
        ) {
            Text("Setuju & Publikasi", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun PostingWorkspaceSection(
    state: KaryaFlowUiState,
    onToggleScheduleAutoUpload: (Boolean) -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onCopyBestCaption: (String) -> Unit,
    onTriggerSlotNow: (ScheduleSlot) -> Unit,
    onShareToPlatform: (ScheduleSlot, SocialPlatform) -> Unit,
    onProceedToAnalytics: () -> Unit,
    onGenerateDramaEpisode: (Boolean) -> Unit
) {
    val isDrama = state.contentGoal == ContentGoal.DRAMA_SERIES
    val aspectOption = AspectRatioOption.fromCode(state.selectedAspectRatio)
    val scCount = if (isDrama) 6 else (state.scenes.size.takeIf { it > 0 } ?: state.selectedSceneCount)
    val perSceneSec = if (isDrama) 10 else (state.scenes.firstOrNull()?.durationSec?.coerceAtLeast(5) ?: 5)
    val totalSeconds = if (isDrama) scCount * 10 else (state.scenes.sumOf { it.durationSec.coerceAtLeast(5) }.takeIf { it > 0 } ?: (scCount * perSceneSec))
    val bestCaption = state.captions.firstOrNull()
    val fullCaptionText = bestCaption?.let { "${it.caption}\n\n${it.hashtags}".trim() }
        ?: state.selectedIdea?.title.orEmpty()
    val finalFileName = state.finalVideoFileName ?: "FINAL_${totalSeconds}s.mp4"

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (state.scheduleAutoUploadEnabled) ElevatedIndigo else StudioInputBg,
        border = BorderStroke(1.dp, if (state.scheduleAutoUploadEnabled) ElectricIndigo else CardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = CyanGlow,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Pengingat & Jadwal Rilis 3x Sehari",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = CrispWhite
                        )
                        Text(
                            text = if (state.scheduleAutoUploadEnabled) {
                                "Aktif harian · 06:00, 13:00, 18:00 WIB"
                            } else {
                                "Nonaktif · Aktifkan untuk pengingat otomatis"
                            },
                            fontSize = 11.sp,
                            color = if (state.scheduleAutoUploadEnabled) CyanGlow else CoolGray
                        )
                    }
                }
                Switch(
                    checked = state.scheduleAutoUploadEnabled,
                    onCheckedChange = onToggleScheduleAutoUpload,
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = ElectricIndigo,
                        checkedThumbColor = CrispWhite,
                        uncheckedTrackColor = SlateNavy,
                        uncheckedThumbColor = CoolGray
                    )
                )
            }

            if (state.scheduleAutoUploadEnabled && !state.canScheduleExactAlarms) {
                OutlinedButton(
                    onClick = onOpenExactAlarmSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 42.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, StudioAmber)
                ) {
                    Text(
                        text = "Izinkan Alarm Tepat Waktu",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = StudioAmber
                    )
                }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = StudioEmerald.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, StudioEmerald.copy(alpha = 0.55f))
    ) {
        Text(
            text = "Siap Upload (${totalSeconds}s · ${aspectOption.code}): Movies/KARYAFLOW_AI/$finalFileName",
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = StudioEmerald
        )
    }

    if (bestCaption == null) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = StudioInputBg,
            border = BorderStroke(1.dp, CardBorder)
        ) {
            Text(
                text = "Setujui video pada langkah Pratinjau untuk menghasilkan caption & hashtag otomatis.",
                modifier = Modifier.padding(12.dp),
                fontSize = 12.sp,
                color = CoolGray
            )
        }
    } else {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = StudioInputBg,
            border = BorderStroke(1.dp, CardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "CAPTION & HASHTAG UTAMA",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp,
                        color = CyanGlow
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = StudioEmerald.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = if (state.captionAutoCopied) "Tersalin ✓" else "Siap Salin",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = StudioEmerald
                        )
                    }
                }
                Text(text = bestCaption.caption, fontSize = 13.sp, color = CrispWhite)
                Text(text = bestCaption.hashtags, fontSize = 12.sp, color = CoolGray)
                OutlinedButton(
                    onClick = { onCopyBestCaption(fullCaptionText) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 42.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, CardBorder)
                ) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Salin Caption ke Clipboard", fontSize = 12.sp, color = CrispWhite)
                }
            }
        }
    }

    Text(
        text = "SLOT JADWAL HARIAN",
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp,
        color = CoolGray
    )

    val slotsToShow = if (state.scheduleSlots.isNotEmpty()) {
        state.scheduleSlots
    } else {
        ScheduleSlot.entries.map { ScheduleSlotStatus(slot = it) }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        slotsToShow.forEach { slotState ->
            val slot = slotState.slot
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = StudioInputBg,
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = slot.title,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = CrispWhite
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = StudioAmber.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = slot.timeLabel,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = StudioAmber
                            )
                        }
                    }

                    Text(
                        text = "$finalFileName • ${slotState.statusText}" +
                            if (slotState.lastTriggeredLabel.isNotBlank()) " (${slotState.lastTriggeredLabel})" else "",
                        fontSize = 11.sp,
                        color = if (slotState.webhookSent) StudioEmerald else CoolGray,
                        fontWeight = FontWeight.Medium
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SocialPlatform.entries.forEach { platform ->
                            val btnColor = when (platform) {
                                SocialPlatform.FACEBOOK -> Color(0xFF1877F2)
                                SocialPlatform.TIKTOK -> ElevatedIndigo
                                SocialPlatform.YOUTUBE -> Color(0xFFDC2626)
                            }
                            Button(
                                onClick = { onShareToPlatform(slot, platform) },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 42.dp),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = btnColor,
                                    contentColor = CrispWhite
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Share,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = platform.displayName,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { onTriggerSlotNow(slot) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 42.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CardBorder)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = CyanGlow,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.webhookUrl.isNotBlank()) {
                                "Kirim Notifikasi + Webhook (${slot.timeLabel})"
                            } else {
                                "Uji Notifikasi ${slot.timeLabel}"
                            },
                            fontSize = 11.sp,
                            color = CrispWhite
                        )
                    }
                }
            }
        }
    }

    OutlinedButton(
        onClick = onProceedToAnalytics,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 44.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Text("Catat Analisa Performa", color = CrispWhite)
    }

    if (isDrama) {
        Button(
            onClick = { onGenerateDramaEpisode(true) },
            enabled = !state.isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 46.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
        ) {
            Text(
                text = "Lanjut Otomatis Episode ${state.dramaSeriesProfile.episodeNumber + 1}",
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun AnalyticsWorkspaceSection(
    state: KaryaFlowUiState,
    onSaveAnalytics: (Long, Long, String) -> Unit,
    onStartNextCycle: () -> Unit,
    onGenerateDramaEpisode: (Boolean) -> Unit
) {
    var viewsText by remember { mutableStateOf("") }
    var likesText by remember { mutableStateOf("") }
    var notesText by remember { mutableStateOf("") }

    Text(
        text = "Catat metrik penayangan untuk memperkuat strategi konsep episode berikutnya.",
        fontSize = 13.sp,
        color = CoolGray
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = viewsText,
            onValueChange = { viewsText = it.filter { ch -> ch.isDigit() } },
            modifier = Modifier.weight(1f),
            label = { Text("Views") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            colors = studioTextFieldColors(),
            shape = RoundedCornerShape(12.dp)
        )
        OutlinedTextField(
            value = likesText,
            onValueChange = { likesText = it.filter { ch -> ch.isDigit() } },
            modifier = Modifier.weight(1f),
            label = { Text("Likes") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            colors = studioTextFieldColors(),
            shape = RoundedCornerShape(12.dp)
        )
    }

    OutlinedTextField(
        value = notesText,
        onValueChange = { notesText = it },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Catatan evaluasi") },
        placeholder = { Text("Misal: Hook pembuka kuat, retensi tinggi") },
        colors = studioTextFieldColors(),
        shape = RoundedCornerShape(12.dp)
    )

    Button(
        onClick = {
            onSaveAnalytics(
                viewsText.toLongOrNull() ?: 0L,
                likesText.toLongOrNull() ?: 0L,
                notesText.ifBlank { "Performa stabil." }
            )
            viewsText = ""
            likesText = ""
            notesText = ""
        },
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 46.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
    ) {
        Text("Simpan Analisa", fontWeight = FontWeight.Bold)
    }

    if (state.recentInsights.isNotEmpty()) {
        HorizontalDivider(color = CardBorder)
        Text(
            text = "RIWAYAT INSIGHT",
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            color = CoolGray
        )
        state.recentInsights.take(4).forEach { insight ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StudioInputBg,
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "${insight.ideaTitle} (${insight.niche})",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CrispWhite
                    )
                    Text(
                        text = "${insight.views} views • ${insight.likes} likes — ${insight.notes}",
                        fontSize = 11.sp,
                        color = CoolGray
                    )
                }
            }
        }
    }

    if (state.contentGoal == ContentGoal.DRAMA_SERIES) {
        Button(
            onClick = { onGenerateDramaEpisode(true) },
            enabled = !state.isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 46.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
        ) {
            Text(
                text = "Lanjut Otomatis Episode ${state.dramaSeriesProfile.episodeNumber + 1}",
                fontWeight = FontWeight.Bold
            )
        }
    }

    OutlinedButton(
        onClick = onStartNextCycle,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 44.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, CardBorder)
    ) {
        Text("Mulai Produksi Baru", color = CrispWhite)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TrendAnalysisFolderSection(
    state: KaryaFlowUiState,
    onToggleTrendsFilterByNiche: (Boolean) -> Unit,
    onRefreshTrendingTopics: () -> Unit,
    onStartCycle: () -> Unit,
    onGenerateDramaEpisode: (Boolean) -> Unit,
    onGenerateMasterBlueprint90: () -> Unit = {},
    onSelectIdea: (VideoIdea) -> Unit,
    onCopyPromptText: (String, String) -> Unit,
    onLaunchMasterAssetInGoogleFlow: (MasterVisualAsset) -> Unit = {},
    onImportMasterAssetImage: (String, Uri) -> Unit = { _, _ -> },
    onClearMasterAssetImage: (String) -> Unit = {}
) {
    val activeNiche = if (state.selectedNichePreset == NichePreset.CUSTOM.label) {
        state.customNicheText.ifBlank { NichePreset.TECH.label }
    } else {
        state.selectedNichePreset
    }
    val isDrama = state.contentGoal == ContentGoal.DRAMA_SERIES
    val nicheSlug = activeNiche.lowercase().replace(Regex("[^a-z0-9]+"), "")
    val trendHashtags = remember(state.trendingTopics, state.captions, activeNiche, state.selectedGenre, isDrama) {
        val fromCaptions = state.captions.firstOrNull()?.hashtags
            ?.split(Regex("\\s+"))
            ?.filter { it.startsWith("#") && it.length > 1 }
            .orEmpty()
        val fromTrends = state.trendingTopics.take(4).mapNotNull { topic ->
            val clean = topic.title.lowercase().replace(Regex("[^a-z0-9]+"), "")
            if (clean.length >= 3) "#${clean.take(20)}" else null
        }
        val baseTags = if (isDrama) {
            val genreTag = "#" + state.selectedGenre.label.lowercase().replace(Regex("[^a-z0-9]+"), "")
            listOf("#dramashorts", "#ceritapendek", genreTag, "#karyaflow", "#fyp")
        } else {
            listOf("#$nicheSlug", "#kontenviral", "#tips${nicheSlug.take(12)}", "#karyaflow", "#fyp")
        }
        (fromCaptions + fromTrends + baseTags).distinct().take(8)
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Viral Trend Header + Riset Ulang Tren button
        Surface(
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
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TrendingUp,
                            contentDescription = null,
                            tint = StudioEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = "ANALISIS TREN VIRAL (${if (state.audienceTarget == AudienceTarget.GLOBAL_ENGLISH) "GLOBAL" else "INDONESIA"})",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = CrispWhite
                            )
                            Text(
                                text = "${state.trendingTopics.size} topik tren terpantau",
                                fontSize = 11.sp,
                                color = CoolGray
                            )
                        }
                    }
                    Button(
                        onClick = onRefreshTrendingTopics,
                        enabled = !state.isLoadingTrends,
                        modifier = Modifier.defaultMinSize(minHeight = 40.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StudioEmerald, contentColor = ObsidianBg)
                    ) {
                        if (state.isLoadingTrends) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 2.dp,
                                color = ObsidianBg
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Riset Ulang Tren", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                FilterChip(
                    selected = state.trendsFilterByNiche,
                    onClick = { onToggleTrendsFilterByNiche(!state.trendsFilterByNiche) },
                    modifier = Modifier.defaultMinSize(minHeight = 38.dp),
                    label = { Text("Filter Niche: $activeNiche", fontSize = 11.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElevatedIndigo,
                        selectedLabelColor = CrispWhite,
                        containerColor = SlateNavy,
                        labelColor = CoolGray
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = state.trendsFilterByNiche,
                        borderColor = CardBorder,
                        selectedBorderColor = ElectricIndigo
                    )
                )

                if (state.trendingTopics.isEmpty()) {
                    Text(
                        text = state.trendsError ?: "Belum ada daftar tren dimuat. Tekan \"Riset Ulang Tren\" untuk mengambil topik viral terbaru.",
                        fontSize = 12.sp,
                        color = CoolGray
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.trendingTopics.take(15).forEach { topic ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SlateNavy,
                                border = BorderStroke(1.dp, CardBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = topic.title,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CrispWhite
                                    )
                                    if (topic.approxTraffic.isNotBlank()) {
                                        Text(
                                            text = "• ${topic.approxTraffic}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = StudioEmerald
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Rekomendasi Hashtag Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = StudioInputBg,
            border = BorderStroke(1.dp, CardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "REKOMENDASI HASHTAG",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = CyanGlow
                    )
                    Surface(
                        modifier = Modifier.clickable {
                            onCopyPromptText("Hashtag Tren", trendHashtags.joinToString(" "))
                        },
                        shape = RoundedCornerShape(8.dp),
                        color = ElevatedIndigo,
                        border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(12.dp))
                            Text("Salin", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CrispWhite)
                        }
                    }
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    trendHashtags.forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = StudioEmerald.copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, StudioEmerald.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = tag,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF6EE7B7)
                            )
                        }
                    }
                }
            }
        }

        // Sudut Pandang Konten (Angle) & Ide Terpilih
        Text(
            text = "SUDUT PANDANG KONTEN (ANGLE) & IDE",
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.5.sp,
            color = CoolGray
        )

        if (isDrama) {
            val bp = state.masterStoryBlueprint
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ElevatedIndigo,
                border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "KOLABORASI 01 RAKA & 02 NADIA • MASTER BLUEPRINT 90 MENIT",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = CyanGlow
                    )
                    if (bp != null) {
                        val readyCount = bp.episodes.count { it.status != EpisodeProductionStatus.BELUM_DIBUAT }
                        Text(
                            text = "${bp.seriesTitle} (${bp.episodes.size} Episode · $readyCount/${bp.totalEpisodes} Naskah Siap)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = CrispWhite
                        )
                        Text(
                            text = bp.mainPremise,
                            fontSize = 11.sp,
                            color = CoolGray
                        )
                    } else {
                        Text(
                            text = "Gabungkan tren viral 02 Nadia + konsep 01 Raka untuk membangun 90 Episode berurutan (Babak 1–4) dan Character Bible permanen.",
                            fontSize = 11.sp,
                            color = CoolGray
                        )
                    }
                    Button(
                        onClick = onGenerateMasterBlueprint90,
                        enabled = !state.isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CyanGlow, contentColor = ObsidianBg)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (bp != null) "Buat Ulang Master Blueprint 90 Menit" else "Buat Master Blueprint 90 Menit (90 Ep)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            val trendMasterBlueprint = remember(
                state.masterStoryBlueprint,
                state.dramaSeriesProfile,
                state.selectedGenre,
                state.localMediaRefreshTick
            ) {
                GeminiService.ensureMasterVisualAssetsFromState(
                    blueprint = state.masterStoryBlueprint,
                    profile = state.dramaSeriesProfile,
                    storyGenre = state.selectedGenre
                )
            }
            if (trendMasterBlueprint != null) {
                MasterVisualAssetSheetSection(
                    blueprint = trendMasterBlueprint,
                    mediaRefreshTick = state.localMediaRefreshTick,
                    onCopyPromptText = onCopyPromptText,
                    onLaunchMasterAssetInGoogleFlow = onLaunchMasterAssetInGoogleFlow,
                    onImportMasterAssetImage = onImportMasterAssetImage,
                    onClearMasterAssetImage = onClearMasterAssetImage
                )
            }
        }

        if (state.ideas.isEmpty()) {
            Surface(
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
                    Text(
                        text = "Belum ada sudut pandang konten yang diriset. Jalankan riset ide untuk menghasilkan 5 angle viral berbasis tren.",
                        fontSize = 12.sp,
                        color = CoolGray
                    )
                    Button(
                        onClick = { if (isDrama) onGenerateDramaEpisode(false) else onStartCycle() },
                        enabled = !state.isLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isDrama) "Riset & Buat Episode 1 Langsung" else "Riset 5 Angle & Konsep",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        } else {
            state.ideas.forEachIndexed { idx, idea ->
                val isSelected = state.selectedIdea?.id == idea.id
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectIdea(idea) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) ElevatedIndigo else StudioInputBg
                    ),
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) StudioEmerald else CardBorder
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "ANGLE #${idx + 1} · ${idea.angleTag.uppercase()}",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = CyanGlow
                            )
                            if (isSelected) {
                                Text("Terpilih", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = StudioEmerald)
                            }
                        }
                        Text(
                            text = idea.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = CrispWhite
                        )
                        Text(
                            text = "Hook Angle: \"${idea.hookAngle}\"",
                            fontSize = 12.sp,
                            color = CoolGray
                        )
                        if (idea.trendSource.isNotBlank()) {
                            Text(
                                text = "Sumber Tren: ${idea.trendSource}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = StudioEmerald
                            )
                        }
                    }
                }
            }
        }
    }
}

fun buildMasterBlueprintExportText(
    blueprint: MasterStoryBlueprint,
    aspectRatio: String
): String {
    return buildString {
        appendLine("=== MASTER STORY BLUEPRINT 90 MENIT: ${blueprint.seriesTitle.uppercase()} (${blueprint.totalEpisodes} EPISODE · $aspectRatio) ===")
        if (blueprint.mainPremise.isNotBlank()) {
            appendLine("Premis Utama: ${blueprint.mainPremise}")
        }
        if (blueprint.mainLocation.isNotBlank()) {
            appendLine("Lokasi Utama: ${blueprint.mainLocation}")
        }
        if (blueprint.castMembers.isNotEmpty()) {
            appendLine("Karakter Tetap: ${blueprint.castMembers.joinToString("; ")}")
        }
        if (blueprint.characterBible.isNotBlank()) {
            appendLine()
            appendLine("[CHARACTER BIBLE]")
            appendLine(blueprint.characterBible)
        }
        val hydrated = GeminiService.ensureMasterVisualAssets(blueprint)
        if (hydrated.masterVisualAssets.isNotEmpty()) {
            appendLine()
            appendLine("[MASTER STORYBOARD SHEET — KARAKTER & LOKASI (GOOGLE FLOW)]")
            hydrated.masterVisualAssets.forEach { asset ->
                appendLine("- ${asset.assetType.label} | ${asset.title}")
                if (asset.localImagePath.isNotBlank()) {
                    appendLine("  File Tersimpan: ${asset.localImagePath}")
                }
                appendLine("  Prompt Sheet: ${asset.storyboardPrompt}")
            }
        }
        appendLine()
        appendLine("[RINGKASAN ALUR 90 EPISODE]")
        var lastAct = ""
        blueprint.episodes.forEach { ep ->
            if (ep.actLabel != lastAct) {
                lastAct = ep.actLabel
                appendLine()
                appendLine("--- ${ep.actLabel} ---")
            }
            appendLine("Episode ${ep.episodeNumber} [${ep.status.label}]: ${ep.coreSummary}")
            if (ep.cliffhanger.isNotBlank()) {
                appendLine("  Cliffhanger: ${ep.cliffhanger}")
            }
        }
    }
}

@Composable
fun MasterVisualProductionStatusCard(
    masterAssets: List<MasterVisualAsset>,
    mediaRefreshTick: Int = 0,
    isExpanded: Boolean = false,
    onToggleExpanded: () -> Unit = {}
) {
    val charAssets = remember(masterAssets) {
        masterAssets.filter { it.assetType == MasterVisualAssetType.CHARACTER }
    }
    val locAssets = remember(masterAssets) {
        masterAssets.filter { it.assetType == MasterVisualAssetType.LOCATION }
    }
    val savedChars = remember(charAssets, mediaRefreshTick) {
        charAssets.filter { it.localImagePath.isNotBlank() && File(it.localImagePath).exists() }
    }
    val savedLocs = remember(locAssets, mediaRefreshTick) {
        locAssets.filter { it.localImagePath.isNotBlank() && File(it.localImagePath).exists() }
    }
    val charReady = savedChars.isNotEmpty()
    val locReady = savedLocs.isNotEmpty()
    val charPreviewFile = remember(savedChars, mediaRefreshTick) {
        savedChars.firstOrNull()?.localImagePath?.let { File(it) }?.takeIf { it.exists() }
    }
    val locPreviewFile = remember(savedLocs, mediaRefreshTick) {
        savedLocs.firstOrNull()?.localImagePath?.let { File(it) }?.takeIf { it.exists() }
    }
    val charThumb by produceState<ImageBitmap?>(initialValue = null, key1 = charPreviewFile?.absolutePath, key2 = mediaRefreshTick) {
        value = withContext(Dispatchers.IO) {
            if (charPreviewFile == null) return@withContext null
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                BitmapFactory.decodeFile(charPreviewFile.absolutePath, opts)?.asImageBitmap()
            }.getOrNull()
        }
    }
    val locThumb by produceState<ImageBitmap?>(initialValue = null, key1 = locPreviewFile?.absolutePath, key2 = mediaRefreshTick) {
        value = withContext(Dispatchers.IO) {
            if (locPreviewFile == null) return@withContext null
            runCatching {
                val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                BitmapFactory.decodeFile(locPreviewFile.absolutePath, opts)?.asImageBitmap()
            }.getOrNull()
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = ElevatedIndigo,
        border = BorderStroke(
            width = 1.dp,
            color = if (charReady && locReady) StudioEmerald.copy(alpha = 0.65f) else CyanGlow.copy(alpha = 0.55f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ASET MASTER VISUAL (KARAKTER & LOKASI)",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp,
                    color = CyanGlow,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    modifier = Modifier.clickable { onToggleExpanded() },
                    shape = RoundedCornerShape(8.dp),
                    color = SlateNavy,
                    border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.6f))
                ) {
                    Text(
                        text = if (isExpanded) "Tutup Sheet ▲" else "Kelola / Impor ▼",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = CyanGlow
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Status thumbnail Master Karakter
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    color = SlateNavy,
                    border = BorderStroke(
                        1.dp,
                        if (charReady) StudioEmerald.copy(alpha = 0.6f) else StudioAmber.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(ObsidianBg)
                                .border(1.dp, if (charReady) StudioEmerald else CardBorder, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (charThumb != null) {
                                Image(
                                    bitmap = charThumb!!,
                                    contentDescription = "Thumbnail Master Karakter",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Face,
                                    contentDescription = null,
                                    tint = StudioAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Master Karakter: ${if (charReady) "Siap" else "Belum"}",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (charReady) StudioEmerald else StudioAmber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${savedChars.size}/${charAssets.size.coerceAtLeast(1)} gambar",
                                fontSize = 9.5.sp,
                                color = CoolGray
                            )
                        }
                    }
                }

                // Status thumbnail Master Lokasi
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    color = SlateNavy,
                    border = BorderStroke(
                        1.dp,
                        if (locReady) StudioEmerald.copy(alpha = 0.6f) else StudioAmber.copy(alpha = 0.5f)
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(ObsidianBg)
                                .border(1.dp, if (locReady) StudioEmerald else CardBorder, RoundedCornerShape(8.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (locThumb != null) {
                                Image(
                                    bitmap = locThumb!!,
                                    contentDescription = "Thumbnail Master Lokasi",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Place,
                                    contentDescription = null,
                                    tint = CyanGlow,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Master Lokasi: ${if (locReady) "Siap" else "Belum"}",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (locReady) StudioEmerald else StudioAmber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${savedLocs.size}/${locAssets.size.coerceAtLeast(1)} gambar",
                                fontSize = 9.5.sp,
                                color = CoolGray
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MasterVisualAssetSheetSection(
    blueprint: MasterStoryBlueprint,
    mediaRefreshTick: Int = 0,
    onCopyPromptText: (String, String) -> Unit,
    onLaunchMasterAssetInGoogleFlow: (MasterVisualAsset) -> Unit,
    onImportMasterAssetImage: (String, Uri) -> Unit,
    onClearMasterAssetImage: (String) -> Unit
) {
    val effectiveAssets = remember(blueprint, mediaRefreshTick) {
        GeminiService.ensureMasterVisualAssets(blueprint).masterVisualAssets
    }
    if (effectiveAssets.isEmpty()) return

    var pendingAssetId by remember { mutableStateOf<String?>(null) }
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { pickedUri ->
        val targetId = pendingAssetId
        pendingAssetId = null
        if (pickedUri != null && !targetId.isNullOrBlank()) {
            onImportMasterAssetImage(targetId, pickedUri)
        }
    }

    val charAssets = remember(effectiveAssets) {
        effectiveAssets.filter { it.assetType == MasterVisualAssetType.CHARACTER }
    }
    val locAssets = remember(effectiveAssets) {
        effectiveAssets.filter { it.assetType == MasterVisualAssetType.LOCATION }
    }
    val savedCount = effectiveAssets.count {
        it.localImagePath.isNotBlank() && File(it.localImagePath).exists()
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = ElevatedIndigo,
        border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.55f))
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
                        text = "ASET MASTER VISUAL (KARAKTER & LOKASI)",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.5.sp,
                        color = CyanGlow
                    )
                    Text(
                        text = "MASTER KARAKTER & MASTER LOKASI (WAJIB SEBELUM RENDER VIDEO)",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = CrispWhite
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (savedCount == effectiveAssets.size) StudioEmerald.copy(alpha = 0.18f) else SlateNavy,
                    border = BorderStroke(
                        1.dp,
                        if (savedCount == effectiveAssets.size) StudioEmerald else CyanGlow.copy(alpha = 0.45f)
                    )
                ) {
                    Text(
                        text = "$savedCount/${effectiveAssets.size} Gambar",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (savedCount == effectiveAssets.size) StudioEmerald else CyanGlow
                    )
                }
            }

            Text(
                text = "Buat gambar Character Sheet & Location Sheet di Google Flow (Mode Gambar), lalu simpan hasilnya di tiap kartu agar Folder 05 otomatis mengunci wajah, pakaian & ruangan di seluruh adegan.",
                fontSize = 11.sp,
                lineHeight = 15.sp,
                color = CoolGray
            )

            if (charAssets.isNotEmpty()) {
                Text(
                    text = "MASTER KARAKTER (${charAssets.size} SHEET FULL BODY & MULTI-ANGLE)",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    color = StudioAmber
                )
                charAssets.forEach { asset ->
                    MasterVisualAssetCard(
                        asset = asset,
                        mediaRefreshTick = mediaRefreshTick,
                        onCopyPromptText = onCopyPromptText,
                        onLaunchGoogleFlow = { onLaunchMasterAssetInGoogleFlow(asset) },
                        onPickImage = {
                            pendingAssetId = asset.id
                            imagePickerLauncher.launch(arrayOf("image/*"))
                        },
                        onClearImage = { onClearMasterAssetImage(asset.id) }
                    )
                }
            }

            if (locAssets.isNotEmpty()) {
                Text(
                    text = "MASTER LOKASI (${locAssets.size} SHEET MULTI-ANGLE RUANGAN)",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.5.sp,
                    color = CyanGlow
                )
                locAssets.forEach { asset ->
                    MasterVisualAssetCard(
                        asset = asset,
                        mediaRefreshTick = mediaRefreshTick,
                        onCopyPromptText = onCopyPromptText,
                        onLaunchGoogleFlow = { onLaunchMasterAssetInGoogleFlow(asset) },
                        onPickImage = {
                            pendingAssetId = asset.id
                            imagePickerLauncher.launch(arrayOf("image/*"))
                        },
                        onClearImage = { onClearMasterAssetImage(asset.id) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MasterVisualAssetCard(
    asset: MasterVisualAsset,
    mediaRefreshTick: Int,
    onCopyPromptText: (String, String) -> Unit,
    onLaunchGoogleFlow: () -> Unit,
    onPickImage: () -> Unit,
    onClearImage: () -> Unit
) {
    val context = LocalContext.current
    var showFullPrompt by remember(asset.id) { mutableStateOf(false) }
    val imageFile = remember(asset.localImagePath, mediaRefreshTick) {
        asset.localImagePath.takeIf { it.isNotBlank() }?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
    }
    val thumbnailBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = imageFile?.absolutePath, key2 = mediaRefreshTick) {
        value = withContext(Dispatchers.IO) {
            if (imageFile == null) return@withContext null
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(imageFile.absolutePath, bounds)
                var sample = 1
                val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
                while (maxSide / sample > 768) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample.coerceAtLeast(1) }
                BitmapFactory.decodeFile(imageFile.absolutePath, opts)?.asImageBitmap()
            }.getOrNull()
        }
    }
    val isChar = asset.assetType == MasterVisualAssetType.CHARACTER

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = SlateNavy,
        border = BorderStroke(
            width = if (imageFile != null) 1.5.dp else 1.dp,
            color = if (imageFile != null) StudioEmerald.copy(alpha = 0.7f) else CardBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isChar) Icons.Rounded.Face else Icons.Rounded.Place,
                        contentDescription = null,
                        tint = if (isChar) StudioAmber else CyanGlow,
                        modifier = Modifier.size(16.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = asset.title,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = CrispWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (asset.subtitle.isNotBlank()) {
                            Text(
                                text = asset.subtitle,
                                fontSize = 10.sp,
                                color = CoolGray,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (imageFile != null) StudioEmerald.copy(alpha = 0.16f) else StudioInputBg,
                    border = BorderStroke(1.dp, if (imageFile != null) StudioEmerald.copy(alpha = 0.55f) else CardBorder)
                ) {
                    Text(
                        text = if (imageFile != null) "Tersimpan" else "Belum Diimpor",
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (imageFile != null) StudioEmerald else CoolGray
                    )
                }
            }

            if (thumbnailBitmap != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(ObsidianBg)
                        .border(1.dp, StudioEmerald.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                ) {
                    Image(
                        bitmap = thumbnailBitmap!!,
                        contentDescription = asset.title,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(152.dp),
                        contentScale = ContentScale.Fit
                    )
                    Surface(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .clickable { onClearImage() },
                        shape = CircleShape,
                        color = ObsidianBg.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, CardBorder)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Hapus gambar",
                            tint = CrispWhite,
                            modifier = Modifier
                                .padding(4.dp)
                                .size(14.dp)
                        )
                    }
                }
            }

            Text(
                text = if (isChar) {
                    "Tata Letak Kolase: Panel Kiri (Full Body Depan) · 3 Panel Atas (Samping Depan, Samping, Belakang) · 3 Panel Bawah (Close Up Wajah, Detail Pakaian, Detail Body/Postur) + Kotak Spesifikasi"
                } else {
                    "Tata Letak Kolase: 1 Panel Besar (Wide Establishing Shot) · 3 Sudut Ruangan (Kiri, Kanan, Sebaliknya) · 3 Detail Properti & Pencahayaan"
                },
                fontSize = 9.5.sp,
                lineHeight = 13.sp,
                color = if (isChar) StudioAmber.copy(alpha = 0.9f) else CyanGlow.copy(alpha = 0.9f)
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showFullPrompt = !showFullPrompt },
                shape = RoundedCornerShape(8.dp),
                color = StudioInputBg,
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (showFullPrompt) "Prompt Storyboard Sheet ▲" else "Lihat Prompt Storyboard Sheet ▼",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = CyanGlow
                    )
                    Text(
                        text = asset.storyboardPrompt,
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        color = CoolGray,
                        maxLines = if (showFullPrompt) 18 else 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Button(
                        onClick = {
                            onLaunchGoogleFlow()
                            openGoogleFlowApp(context, asset.storyboardPrompt)
                        },
                        modifier = Modifier
                            .weight(1.35f)
                            .defaultMinSize(minHeight = 40.dp),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricIndigo,
                            contentColor = CrispWhite
                        )
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Buat di Google Flow",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = { onCopyPromptText("Prompt ${asset.title}", asset.storyboardPrompt) },
                        modifier = Modifier
                            .weight(0.95f)
                            .defaultMinSize(minHeight = 40.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CardBorder),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = CyanGlow,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Salin Prompt",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = CrispWhite,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OutlinedButton(
                    onClick = onPickImage,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 40.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, if (imageFile != null) StudioEmerald else CyanGlow),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = null,
                        tint = if (imageFile != null) StudioEmerald else CyanGlow,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (imageFile != null) "Ganti / Simpan Gambar Master" else "Simpan / Impor Gambar",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (imageFile != null) StudioEmerald else CyanGlow,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

fun buildFullScriptExportText(
    script: VideoScript,
    profile: DramaSeriesProfile,
    isDrama: Boolean,
    perSceneSec: Int,
    aspectRatio: String,
    masterBlueprint: MasterStoryBlueprint? = null
): String {
    return buildString {
        if (isDrama && profile.seriesTitle.isNotBlank()) {
            val epRange = resolveEpisodeGlobalSceneRange(profile.episodeNumber, script.scenes.size.coerceAtLeast(6))
            appendLine("=== ${profile.seriesTitle.uppercase()} (EPISODE ${profile.episodeNumber} · Adegan ${epRange.first} - ${epRange.last}) ===")
            if (profile.mainLocation.isNotBlank()) {
                appendLine("Lokasi Utama: ${profile.mainLocation}")
            }
            if (profile.castMembers.isNotEmpty()) {
                appendLine("Karakter: ${profile.castMembers.joinToString(", ")}")
            }
            if (profile.characterBible.isNotBlank()) {
                appendLine()
                appendLine("[CHARACTER BIBLE]")
                appendLine(profile.characterBible)
            }
            appendLine()
        } else {
            appendLine("=== SKENARIO KARYAFLOW STUDIO (${script.scenes.size} ADEGAN · ${aspectRatio}) ===")
            if (script.masterVisualAnchor.isNotBlank()) {
                appendLine("Master Visual Anchor: ${script.masterVisualAnchor}")
            }
            appendLine()
        }

        if (isDrama && masterBlueprint != null && masterBlueprint.episodes.isNotEmpty()) {
            appendLine("[MASTER STORY BLUEPRINT 90 MENIT]")
            appendLine("Judul Serial: ${masterBlueprint.seriesTitle}")
            if (masterBlueprint.mainPremise.isNotBlank()) {
                appendLine("Premis Utama: ${masterBlueprint.mainPremise}")
            }
            appendLine("[RINGKASAN ALUR 90 EPISODE]")
            masterBlueprint.episodes.forEach { ep ->
                appendLine("Ep ${ep.episodeNumber} (${ep.status.label}): ${ep.coreSummary} | Cliffhanger: ${ep.cliffhanger}")
            }
            appendLine()
        }

        script.scenes.forEach { scene ->
            val startSec = (scene.sceneIndex - 1) * perSceneSec
            val endSec = scene.sceneIndex * perSceneSec
            val timeWindow = String.format("%02d:%02d - %02d:%02d", startSec / 60, startSec % 60, endSec / 60, endSec % 60)
            val globalNum = resolveGlobalSceneNumber(scene.sceneIndex, profile.episodeNumber, isDrama)
            val sceneTag = if (isDrama) "ADEGAN ${formatGlobalSceneNumber2(globalNum)}" else "ADEGAN ${scene.sceneIndex}"
            appendLine("--------------------------------------------------")
            appendLine("[$sceneTag] (${scene.roleLabel.ifBlank { "Adegan" }} · $timeWindow · ${perSceneSec}s)")
            if (scene.castInScene.isNotEmpty()) {
                appendLine("Karakter: ${scene.castInScene.joinToString(", ")}")
            }
            val dialogOrVo = if (isDrama) scene.dialogAktor.ifBlank { scene.voiceOverLine } else scene.voiceOverLine
            appendLine(if (isDrama) "Dialog: $dialogOrVo" else "VO: $dialogOrVo")
            if (scene.narasiVo.isNotBlank() && scene.voEnabled) {
                appendLine("Narasi VO: ${scene.narasiVo}")
            }
            appendLine()
            appendLine("Prompt Visual:")
            appendLine(scene.visualPrompt)
            appendLine()
        }
        appendLine("--------------------------------------------------")
        if (script.cliffhangerSummary.isNotBlank()) {
            appendLine("Cliffhanger / CTA: ${script.cliffhangerSummary}")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ScriptWriterFolderSection(
    state: KaryaFlowUiState,
    onSelectIdea: (VideoIdea) -> Unit,
    onGenerateDramaEpisode: (Boolean) -> Unit,
    onUpdateDramaStoryIdeaInput: (String) -> Unit = {},
    onStartNewDramaStory: () -> Unit = {},
    onPrepareNextDramaEpisode: () -> Unit = {},
    onGenerateActiveDramaEpisode: () -> Unit = {},
    onGenerateMasterBlueprint90: () -> Unit = {},
    onGenerateBatchDramaEpisodes: (Int, Int) -> Unit = { _, _ -> },
    onActivateBlueprintEpisode: (Int) -> Unit = {},
    onCopyPromptText: (String, String) -> Unit,
    onOpenConceptFolder: () -> Unit,
    onOpenReviewFolder: () -> Unit,
    onLaunchMasterAssetInGoogleFlow: (MasterVisualAsset) -> Unit = {},
    onImportMasterAssetImage: (String, Uri) -> Unit = { _, _ -> },
    onClearMasterAssetImage: (String) -> Unit = {}
) {
    val isDrama = state.contentGoal == ContentGoal.DRAMA_SERIES
    val aspectOption = AspectRatioOption.fromCode(state.selectedAspectRatio)
    val script = state.script
    val profile = state.dramaSeriesProfile
    val blueprint = state.masterStoryBlueprint
    val currentEp = profile.episodeNumber.coerceAtLeast(1)
    val isContinuation = currentEp >= 2
    val scCount = script?.scenes?.size?.takeIf { it > 0 } ?: if (isDrama) 6 else state.selectedSceneCount
    val epRange = resolveEpisodeGlobalSceneRange(currentEp, scCount)
    val perSceneSec = if (isDrama) 10 else 5

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Episode Mode & Continuity Tracker Banner + Buttons (Folder 03)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isContinuation) SlateNavy else ElevatedIndigo,
            border = BorderStroke(
                width = 1.dp,
                color = if (isContinuation) StudioAmber.copy(alpha = 0.65f) else CyanGlow.copy(alpha = 0.55f)
            )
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
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isContinuation) StudioAmber.copy(alpha = 0.16f) else CyanGlow.copy(alpha = 0.16f),
                        border = BorderStroke(
                            1.dp,
                            if (isContinuation) StudioAmber.copy(alpha = 0.65f) else CyanGlow.copy(alpha = 0.65f)
                        )
                    ) {
                        Text(
                            text = if (isContinuation) {
                                "MODE: EPISODE $currentEp (Adegan ${epRange.first}–${epRange.last}) • LANJUT EP ${currentEp - 1}"
                            } else {
                                "MODE: EPISODE 1 (Adegan 1–6) • BARU DARI NOL"
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.4.sp,
                            color = if (isContinuation) StudioAmber else CyanGlow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (isContinuation) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = StudioEmerald,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Bible Terkunci",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = StudioEmerald
                            )
                        }
                    }
                }

                Text(
                    text = if (isContinuation) {
                        "Adegan ${formatGlobalSceneNumber2(epRange.first)} (0–5 detik) langsung melanjutkan aksi fisik & cliffhanger Episode ${currentEp - 1} dengan nama tokoh, wajah, baju, dan rambut yang sama persis."
                    } else {
                        "Episode 1 (Adegan 1–6) wajib dibuka dengan Narrator Hook / pengenalan situasi & hubungan tokoh (0–5 detik) sebelum masuk konflik."
                    },
                    fontSize = 11.sp,
                    lineHeight = 16.sp,
                    color = CoolGray
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onStartNewDramaStory,
                        enabled = !state.isLoading,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 44.dp),
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.65f)),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = CyanGlow,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Mulai Cerita Baru (Ep 1)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = CyanGlow,
                            maxLines = 2
                        )
                    }

                    Button(
                        onClick = onPrepareNextDramaEpisode,
                        enabled = !state.isLoading,
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 44.dp),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ElectricIndigo,
                            contentColor = CrispWhite
                        ),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "Lanjut Episode Berikutnya (Ep +1)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2
                        )
                    }
                }
            }
        }

        // MASTER STORY BLUEPRINT 90 MENIT + BATCH EPISODE PRODUCER (HANYA Drama Series)
        if (isDrama) {
            if (blueprint == null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StudioInputBg,
                    border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "MASTER STORY BLUEPRINT 90 MENIT (90 EPISODE)",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp,
                            color = CyanGlow
                        )
                        Text(
                            text = "01 Raka & 02 Nadia akan merancang struktur utuh 90 episode (Babak 1–4) lengkap dengan Character Bible terkunci agar Anda bisa memproduksi naskah 1, 3, atau 5 episode sekaligus tanpa putus alur.",
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = CoolGray
                        )
                        Button(
                            onClick = onGenerateMasterBlueprint90,
                            enabled = !state.isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 44.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CyanGlow,
                                contentColor = ObsidianBg
                            )
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Buat Master Blueprint 90 Menit (90 Ep)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else {
                val readyScriptCount = blueprint.episodes.count { it.status != EpisodeProductionStatus.BELUM_DIBUAT }
                val completedCount = blueprint.episodes.count { it.status == EpisodeProductionStatus.SELESAI }
                val nextPendingEp = blueprint.episodes.firstOrNull { it.status == EpisodeProductionStatus.BELUM_DIBUAT }?.episodeNumber
                    ?: (blueprint.episodes.lastOrNull { it.status != EpisodeProductionStatus.BELUM_DIBUAT }?.episodeNumber?.plus(1)?.coerceAtMost(90) ?: 1)

                var startEpState by remember(blueprint.seriesTitle, readyScriptCount) {
                    mutableIntStateOf(nextPendingEp)
                }
                var batchSizeState by remember { mutableIntStateOf(3) }
                var selectedActFilter by remember { mutableIntStateOf(0) } // 0=All, 1=B1, 2=B2, 3=B3, 4=B4

                val safeStartEp = startEpState.coerceIn(1, 90)
                val safeEndEp = (safeStartEp + batchSizeState - 1).coerceAtMost(90)
                val actualBatchCount = (safeEndEp - safeStartEp + 1).coerceAtLeast(1)

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SlateNavy,
                    border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.6f))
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
                                    text = "MASTER BLUEPRINT 90 MENIT • 90 EPISODE",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.5.sp,
                                    color = CyanGlow
                                )
                                Text(
                                    text = blueprint.seriesTitle,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CrispWhite
                                )
                            }
                            Surface(
                                modifier = Modifier.clickable {
                                    val bpText = buildMasterBlueprintExportText(blueprint, aspectOption.code)
                                    onCopyPromptText("Master Blueprint 90 Ep (.txt)", bpText)
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = ElevatedIndigo,
                                border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(12.dp))
                                    Text("Salin 90 Ep", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CrispWhite)
                                }
                            }
                        }

                        if (blueprint.mainPremise.isNotBlank()) {
                            Text(
                                text = blueprint.mainPremise,
                                fontSize = 11.sp,
                                lineHeight = 16.sp,
                                color = CoolGray
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                color = StudioInputBg
                            ) {
                                Text(
                                    text = "Naskah Siap: $readyScriptCount / ${blueprint.totalEpisodes}",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = CyanGlow
                                )
                            }
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(8.dp),
                                color = StudioInputBg
                            ) {
                                Text(
                                    text = "Video Selesai: $completedCount / ${blueprint.totalEpisodes}",
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = StudioEmerald
                                )
                            }
                        }

                        // Batch Production Controls
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = StudioInputBg,
                            border = BorderStroke(1.dp, CardBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "PRODUKSI NASKAH BERTAHAP (03 DIMAS)",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = StudioAmber
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(1, 3, 5).forEach { countOption ->
                                        val selected = batchSizeState == countOption
                                        FilterChip(
                                            selected = selected,
                                            onClick = { batchSizeState = countOption },
                                            modifier = Modifier.weight(1f),
                                            label = {
                                                Text(
                                                    text = if (countOption == 1) "1 Ep" else "$countOption Ep Sekaligus",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = ElectricIndigo,
                                                selectedLabelColor = CrispWhite,
                                                containerColor = SlateNavy,
                                                labelColor = CoolGray
                                            ),
                                            border = FilterChipDefaults.filterChipBorder(
                                                enabled = true,
                                                selected = selected,
                                                borderColor = CardBorder,
                                                selectedBorderColor = CyanGlow
                                            )
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Mulai dari Episode:",
                                        fontSize = 11.sp,
                                        color = CoolGray
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { if (safeStartEp > 1) startEpState = safeStartEp - 1 },
                                            enabled = safeStartEp > 1 && !state.isLoading,
                                            modifier = Modifier.defaultMinSize(minWidth = 38.dp, minHeight = 36.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, CardBorder)
                                        ) {
                                            Text("-", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CrispWhite)
                                        }
                                        Text(
                                            text = "Ep $safeStartEp",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = CrispWhite
                                        )
                                        OutlinedButton(
                                            onClick = { if (safeStartEp < 90) startEpState = safeStartEp + 1 },
                                            enabled = safeStartEp < 90 && !state.isLoading,
                                            modifier = Modifier.defaultMinSize(minWidth = 38.dp, minHeight = 36.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            border = BorderStroke(1.dp, CardBorder)
                                        ) {
                                            Text("+", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CrispWhite)
                                        }
                                    }
                                }

                                Button(
                                    onClick = { onGenerateBatchDramaEpisodes(safeStartEp, actualBatchCount) },
                                    enabled = !state.isLoading,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 46.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ElectricIndigo,
                                        contentColor = CrispWhite
                                    )
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (actualBatchCount > 1) {
                                            "Susun Naskah Ep $safeStartEp–$safeEndEp ($actualBatchCount Episode)"
                                        } else {
                                            "Susun Naskah Episode $safeStartEp (6 Adegan)"
                                        },
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // Act Filter Chips + 90 Episode List
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val actTabs = listOf(
                                0 to "Semua (90)",
                                1 to "Babak 1 (1–20)",
                                2 to "Babak 2 (21–45)",
                                3 to "Babak 3 (46–75)",
                                4 to "Babak 4 (76–90)"
                            )
                            actTabs.forEach { (tabId, tabLabel) ->
                                val selected = selectedActFilter == tabId
                                FilterChip(
                                    selected = selected,
                                    onClick = { selectedActFilter = tabId },
                                    label = {
                                        Text(
                                            text = tabLabel,
                                            fontSize = 10.5.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = ElevatedIndigo,
                                        selectedLabelColor = CyanGlow,
                                        containerColor = StudioInputBg,
                                        labelColor = CoolGray
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = selected,
                                        borderColor = CardBorder,
                                        selectedBorderColor = CyanGlow
                                    )
                                )
                            }
                        }

                        val filteredEpisodes = remember(blueprint.episodes, selectedActFilter) {
                            blueprint.episodes.filter { ep ->
                                when (selectedActFilter) {
                                    1 -> ep.episodeNumber in 1..20
                                    2 -> ep.episodeNumber in 21..45
                                    3 -> ep.episodeNumber in 46..75
                                    4 -> ep.episodeNumber in 76..90
                                    else -> true
                                }
                            }
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            filteredEpisodes.forEach { epItem ->
                                val isCurrentActiveEp = epItem.episodeNumber == currentEp && script != null
                                val hasStoredScript = epItem.generatedScript != null && epItem.generatedScript.scenes.isNotEmpty()
                                val badgeColor = when (epItem.status) {
                                    EpisodeProductionStatus.SELESAI -> StudioEmerald
                                    EpisodeProductionStatus.NASKAH_SIAP -> CyanGlow
                                    EpisodeProductionStatus.BELUM_DIBUAT -> CoolGray
                                }
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            if (hasStoredScript) {
                                                onActivateBlueprintEpisode(epItem.episodeNumber)
                                            } else {
                                                startEpState = epItem.episodeNumber
                                            }
                                        },
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isCurrentActiveEp) ElevatedIndigo else StudioInputBg,
                                    border = BorderStroke(
                                        width = if (isCurrentActiveEp) 1.5.dp else 1.dp,
                                        color = if (isCurrentActiveEp) CyanGlow else CardBorder
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "EP ${epItem.episodeNumber} · ${epItem.actLabel.substringBefore(" (")}",
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = if (isCurrentActiveEp) CyanGlow else CrispWhite,
                                                modifier = Modifier.weight(1f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = badgeColor.copy(alpha = 0.16f),
                                                border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.5f))
                                            ) {
                                                Text(
                                                    text = epItem.status.label,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = badgeColor
                                                )
                                            }
                                        }
                                        Text(
                                            text = epItem.coreSummary,
                                            fontSize = 11.sp,
                                            lineHeight = 15.sp,
                                            color = CrispWhite.copy(alpha = 0.9f),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (epItem.cliffhanger.isNotBlank()) {
                                            Text(
                                                text = "Cliffhanger: ${epItem.cliffhanger}",
                                                fontSize = 10.sp,
                                                color = StudioAmber,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Text(
                                            text = if (hasStoredScript) {
                                                "Ketuk untuk muat naskah 6 adegan Episode ${epItem.episodeNumber}"
                                            } else {
                                                "Ketuk untuk set mulai batch dari Episode ${epItem.episodeNumber}"
                                            },
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (hasStoredScript) StudioEmerald else CoolGray
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            if (blueprint != null) {
                MasterVisualAssetSheetSection(
                    blueprint = blueprint,
                    mediaRefreshTick = state.localMediaRefreshTick,
                    onCopyPromptText = onCopyPromptText,
                    onLaunchMasterAssetInGoogleFlow = onLaunchMasterAssetInGoogleFlow,
                    onImportMasterAssetImage = onImportMasterAssetImage,
                    onClearMasterAssetImage = onClearMasterAssetImage
                )
            }
        }

        // Character Bible / Master Visual Anchor Card
        val anchorText = script?.masterVisualAnchor?.ifBlank { profile.characterBible } ?: profile.characterBible
        if (anchorText.isNotBlank() || (isDrama && (profile.seriesTitle.isNotBlank() || profile.castMembers.isNotEmpty() || (isContinuation && profile.lastCliffhangerSummary.isNotBlank())))) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ElevatedIndigo,
                border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.65f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isDrama) "CHARACTER BIBLE & MASTER VISUAL ANCHOR" else "MASTER VISUAL ANCHOR",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp,
                            color = CyanGlow,
                            modifier = Modifier.weight(1f)
                        )
                        if (isDrama && isContinuation) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = StudioEmerald.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, StudioEmerald.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = "TERKUNCI",
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = StudioEmerald
                                )
                            }
                        }
                    }
                    if (isDrama && profile.seriesTitle.isNotBlank()) {
                        Text(
                            text = "${profile.seriesTitle} — Episode $currentEp",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = CrispWhite
                        )
                    }
                    if (isDrama && profile.mainLocation.isNotBlank()) {
                        Text(
                            text = "Lokasi Tetap: ${profile.mainLocation}",
                            fontSize = 11.sp,
                            color = CoolGray
                        )
                    }
                    if (isDrama && profile.castMembers.isNotEmpty()) {
                        profile.castMembers.forEach { member ->
                            Text(
                                text = "• $member",
                                fontSize = 11.sp,
                                color = CrispWhite
                            )
                        }
                    }
                    if (anchorText.isNotBlank()) {
                        Text(
                            text = anchorText,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = CrispWhite.copy(alpha = 0.9f)
                        )
                    }
                    if (isDrama && isContinuation && profile.lastCliffhangerSummary.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = StudioAmber.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, StudioAmber.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "CLIFFHANGER EPISODE ${currentEp - 1} (AWAL ADEGAN 1 EP $currentEp):",
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = StudioAmber
                                )
                                Text(
                                    text = profile.lastCliffhangerSummary,
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp,
                                    color = CrispWhite
                                )
                            }
                        }
                    }
                }
            }
        }

        if (script == null || script.scenes.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = StudioInputBg,
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isDrama) {
                            if (isContinuation) {
                                "Siap menyusun Episode $currentEp (Lanjutan Episode ${currentEp - 1})"
                            } else {
                                "Siap menyusun Cerita Baru (Episode 1)"
                            }
                        } else {
                            "Naskah adegan (Scene 1–$scCount) belum disusun."
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = CrispWhite
                    )
                    Text(
                        text = if (isDrama) {
                            if (isContinuation) {
                                "Adegan ${formatGlobalSceneNumber2(epRange.first)} akan otomatis melanjutkan akhir Episode ${currentEp - 1} tanpa mengulang perkenalan tokoh dari nol."
                            } else {
                                "Masukkan premis atau ide cerita baru di bawah, lalu tekan Generate untuk membuat Character Bible & 6 adegan Episode 1."
                            }
                        } else {
                            "Anda dapat langsung membuat naskah dari ide terpilih atau mengatur parameter di Folder 01 (Konsep)."
                        },
                        fontSize = 12.sp,
                        color = CoolGray
                    )
                    val targetIdea = state.selectedIdea ?: state.ideas.firstOrNull()
                    if (isDrama) {
                        OutlinedTextField(
                            value = state.dramaStoryIdeaInput,
                            onValueChange = onUpdateDramaStoryIdeaInput,
                            modifier = Modifier.fillMaxWidth(),
                            label = {
                                Text(
                                    text = if (isContinuation) {
                                        "Arah Konflik Lanjutan Episode $currentEp (Opsional)"
                                    } else {
                                        "Ide Cerita Baru (Episode 1)"
                                    },
                                    fontSize = 12.sp
                                )
                            },
                            placeholder = {
                                Text(
                                    text = if (isContinuation) {
                                        "Contoh: Dokumen palsu terbongkar di depan keluarga besar..."
                                    } else {
                                        "Contoh: Suami menyamar jadi kurir demi menguji kesetiaan istri..."
                                    },
                                    fontSize = 11.sp
                                )
                            },
                            minLines = 2,
                            maxLines = 4,
                            colors = studioTextFieldColors(),
                            shape = RoundedCornerShape(10.dp)
                        )
                        Button(
                            onClick = onGenerateActiveDramaEpisode,
                            enabled = !state.isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (isContinuation) {
                                    "Generate Naskah Episode $currentEp (Lanjutan)"
                                } else {
                                    "Generate Naskah Episode 1 (Cerita Baru)"
                                },
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    } else if (targetIdea != null) {
                        Button(
                            onClick = { onSelectIdea(targetIdea) },
                            enabled = !state.isLoading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
                        ) {
                            Text("Susun Naskah dari \"${targetIdea.title.take(26)}\"", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    } else {
                        Button(
                            onClick = onOpenConceptFolder,
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 46.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
                        ) {
                            Text("Atur Konsep di Folder 01", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (isDrama) {
                        "EPISODE $currentEp (Adegan ${epRange.first} - ${epRange.last}) · ${scCount * perSceneSec}s · ${aspectOption.code}"
                    } else {
                        "SKENARIO LENGKAP ($scCount ADEGAN · ${scCount * perSceneSec}s · ${aspectOption.code})"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = CyanGlow,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    modifier = Modifier.clickable {
                        val fullTxt = buildFullScriptExportText(script, profile, isDrama, perSceneSec, aspectOption.code, blueprint)
                        onCopyPromptText("Skenario Lengkap (.txt)", fullTxt)
                    },
                    shape = RoundedCornerShape(8.dp),
                    color = ElevatedIndigo,
                    border = BorderStroke(1.dp, CyanGlow.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(12.dp))
                        Text("Salin Skenario (.txt)", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CrispWhite)
                    }
                }
            }

            script.scenes.forEach { scene ->
                val startSec = (scene.sceneIndex - 1) * perSceneSec
                val endSec = scene.sceneIndex * perSceneSec
                val timeWindow = String.format("%02d:%02d - %02d:%02d", startSec / 60, startSec % 60, endSec / 60, endSec % 60)
                val dialogOrVo = if (isDrama) {
                    scene.dialogAktor.ifBlank { scene.voiceOverLine }
                } else {
                    scene.voiceOverLine
                }
                val globalNum = resolveGlobalSceneNumber(scene.sceneIndex, currentEp, isDrama)
                val paddedGlobal = formatGlobalSceneNumber2(globalNum)

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = StudioInputBg,
                    border = BorderStroke(1.dp, CardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (isDrama) {
                                    "Adegan $paddedGlobal · ${scene.roleLabel.ifBlank { "Adegan" }} ($timeWindow · ${perSceneSec}s)"
                                } else {
                                    "Scene ${scene.sceneIndex} · ${scene.roleLabel.ifBlank { "Adegan" }} ($timeWindow · ${perSceneSec}s)"
                                },
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = CyanGlow,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                modifier = Modifier.clickable {
                                    onCopyPromptText(
                                        if (isDrama) "Prompt Adegan $paddedGlobal" else "Prompt Scene ${scene.sceneIndex}",
                                        scene.visualPrompt
                                    )
                                },
                                shape = RoundedCornerShape(8.dp),
                                color = ElevatedIndigo,
                                border = BorderStroke(1.dp, ElectricIndigo.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(12.dp))
                                    Text("Salin Prompt", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = CrispWhite)
                                }
                            }
                        }

                        if (isDrama) {
                            val shotSpec = DramaCameraShot.resolveForScene(scene.sceneIndex)
                            val shotBadge = scene.cameraShotLabel.ifBlank { shotSpec.badgeLabel }
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = StudioAmber.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, StudioAmber.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = "$shotBadge · ${shotSpec.arcStageLabel}",
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                    fontSize = 9.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = StudioAmber
                                )
                            }
                        }

                        if (isDrama && scene.castInScene.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                scene.castInScene.forEach { cast ->
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = ElectricIndigo.copy(alpha = 0.18f)
                                    ) {
                                        Text(
                                            text = cast,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            fontSize = 10.sp,
                                            color = CrispWhite
                                        )
                                    }
                                }
                            }
                        }

                        Text(
                            text = if (isDrama) "Dialog Aktor:" else "Teks Voice-Over:",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoolGray
                        )
                        Text(
                            text = dialogOrVo,
                            fontSize = 12.sp,
                            color = CrispWhite
                        )

                        if (isDrama && scene.voEnabled && scene.narasiVo.isNotBlank()) {
                            Text(
                                text = "Narasi VO Tambahan: ${scene.narasiVo}",
                                fontSize = 11.sp,
                                color = StudioEmerald
                            )
                        }

                        Text(
                            text = "Prompt Visual Meta AI:",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = CoolGray
                        )
                        Text(
                            text = scene.visualPrompt,
                            fontSize = 11.sp,
                            lineHeight = 16.sp,
                            color = CoolGray
                        )
                    }
                }
            }

            Button(
                onClick = onOpenReviewFolder,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 46.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Edit & Kalibrasi di Folder 04 (Review)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun FinalExportFolderSection(
    state: KaryaFlowUiState,
    onRefreshLocalClips: () -> Unit,
    onToggleBurnSubtitleOverlay: (Boolean) -> Unit,
    onMergeFinal30sVideo: () -> Unit,
    onApproveVideo: () -> Unit,
    onRepeatProduction: () -> Unit,
    onToggleScheduleAutoUpload: (Boolean) -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    onCopyBestCaption: (String) -> Unit,
    onTriggerSlotNow: (ScheduleSlot) -> Unit,
    onShareToPlatform: (ScheduleSlot, SocialPlatform) -> Unit,
    onProceedToAnalytics: () -> Unit,
    onSaveAnalytics: (Long, Long, String) -> Unit,
    onStartNextCycle: () -> Unit,
    onGenerateDramaEpisode: (Boolean) -> Unit,
    onResetProduction: () -> Unit,
    onBackToGrid: () -> Unit
) {
    val context = LocalContext.current
    val isDrama = state.contentGoal == ContentGoal.DRAMA_SERIES
    val aspectOption = AspectRatioOption.fromCode(state.selectedAspectRatio)
    val scCount = if (isDrama) 6 else (state.scenes.size.takeIf { it > 0 } ?: state.selectedSceneCount)
    val perSceneSec = if (isDrama) 10 else (state.scenes.firstOrNull()?.durationSec?.coerceAtLeast(5) ?: 5)
    val totalSeconds = if (isDrama) scCount * 10 else (state.scenes.sumOf { it.durationSec.coerceAtLeast(5) }.takeIf { it > 0 } ?: (scCount * perSceneSec))
    val sceneClips = remember(state.downloadedClips, scCount) {
        state.downloadedClips
            .filter { it.sceneIndex in 1..scCount }
            .sortedBy { it.sceneIndex }
            .distinctBy { it.sceneIndex }
    }
    val hasFinalClip = !state.finalVideoUri.isNullOrBlank()
    val finalFileName = state.finalVideoFileName
        ?: "FINAL_${totalSeconds}s.mp4"

    var showResetDialog by remember { mutableStateOf(false) }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = SlateNavy,
            titleContentColor = CrispWhite,
            textContentColor = CoolGray,
            title = { Text("Reset Proyek", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Text(
                    "Reset & hapus proyek aktif ini? Semua klip sementara dan naskah aktif akan dibersihkan.",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        onResetProduction()
                        onBackToGrid()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
                ) {
                    Text("Ya, Reset Proyek", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Batal", color = CoolGray, fontSize = 12.sp)
                }
            }
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // 1. Pratinjau Video Gabungan Akhir
        VideoCheckWorkspaceSection(
            state = state,
            onRefreshLocalClips = onRefreshLocalClips,
            onToggleBurnSubtitleOverlay = onToggleBurnSubtitleOverlay,
            onMergeFinal30sVideo = onMergeFinal30sVideo,
            onApproveVideo = onApproveVideo,
            onRepeatProduction = onRepeatProduction
        )

        // 2. Ekspor & Simpan ke Galeri (Movies/KARYAFLOW_AI/) + Kirim ke Webhook
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = StudioInputBg,
            border = BorderStroke(1.dp, if (hasFinalClip) StudioEmerald.copy(alpha = 0.6f) else CardBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "EKSPOR GALERI & WEBHOOK",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp,
                    color = CyanGlow
                )
                Text(
                    text = if (hasFinalClip) {
                        "Tersimpan di Galeri: Movies/KARYAFLOW_AI/$finalFileName (${totalSeconds}s · ${aspectOption.code})"
                    } else {
                        "Target Galeri: Movies/KARYAFLOW_AI/$finalFileName (${sceneClips.size}/$scCount klip siap)"
                    },
                    fontSize = 12.sp,
                    color = if (hasFinalClip) StudioEmerald else CoolGray
                )
                val driveCleanupLabel = remember(
                    state.autoDeleteDriveEnabled,
                    state.driveFolderUri,
                    state.lastDriveCleanupTimestamp,
                    state.lastDriveCleanupDeletedCount
                ) {
                    when {
                        !state.autoDeleteDriveEnabled -> "Auto-Hapus Drive (2 Hari): Nonaktif"
                        state.driveFolderUri.isNullOrBlank() -> "Auto-Hapus Drive (2 Hari): Aktif · Lewati aman jika Drive belum terhubung"
                        state.lastDriveCleanupTimestamp > 0L -> {
                            val deletedSuffix = if (state.lastDriveCleanupDeletedCount > 0) {
                                " (${state.lastDriveCleanupDeletedCount} file dihapus)"
                            } else {
                                ""
                            }
                            "Auto-Hapus Drive (2 Hari): Aktif · Cek ${DailyScheduleManager.formatWibTimestamp(state.lastDriveCleanupTimestamp)}$deletedSuffix"
                        }
                        else -> "Auto-Hapus Drive (2 Hari): Aktif"
                    }
                }
                Text(
                    text = driveCleanupLabel,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = CyanGlow
                )

                Button(
                    onClick = {
                        if (!hasFinalClip && sceneClips.size >= scCount) {
                            onMergeFinal30sVideo()
                        } else {
                            onRefreshLocalClips()
                            Toast.makeText(
                                context,
                                if (hasFinalClip) {
                                    "Video siap di Galeri: Movies/KARYAFLOW_AI/$finalFileName"
                                } else {
                                    "Selesaikan render $scCount klip di Folder 05 untuk mengekspor video final."
                                },
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    enabled = !state.isMergingVideo && !state.isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StudioEmerald, contentColor = ObsidianBg)
                ) {
                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (!hasFinalClip && sceneClips.size >= scCount) {
                            "Ekspor & Simpan ke Galeri (Movies/KARYAFLOW_AI/)"
                        } else {
                            "Simpan / Verifikasi Galeri (Movies/KARYAFLOW_AI/)"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (state.webhookUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = { onTriggerSlotNow(ScheduleSlot.MORNING) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 44.dp),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, CyanGlow)
                    ) {
                        Icon(Icons.Rounded.Send, contentDescription = null, tint = CyanGlow, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Kirim ke Webhook (${state.webhookUrl.take(28)}...)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = CyanGlow,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = CardBorder)

        // 3. Publikasi, Caption & Jadwal Harian
        PostingWorkspaceSection(
            state = state,
            onToggleScheduleAutoUpload = onToggleScheduleAutoUpload,
            onOpenExactAlarmSettings = onOpenExactAlarmSettings,
            onCopyBestCaption = onCopyBestCaption,
            onTriggerSlotNow = onTriggerSlotNow,
            onShareToPlatform = onShareToPlatform,
            onProceedToAnalytics = onProceedToAnalytics,
            onGenerateDramaEpisode = onGenerateDramaEpisode
        )

        HorizontalDivider(color = CardBorder)

        // 4. Lanjut Episode Berikutnya / Reset Proyek
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (isDrama) {
                Button(
                    onClick = { onGenerateDramaEpisode(true) },
                    enabled = !state.isLoading,
                    modifier = Modifier
                        .weight(1.3f)
                        .defaultMinSize(minHeight = 46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricIndigo, contentColor = CrispWhite)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Lanjut Episode ${state.dramaSeriesProfile.episodeNumber + 1}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
            OutlinedButton(
                onClick = { showResetDialog = true },
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 46.dp),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CardBorder)
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = CoolGray, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Reset Proyek", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = CrispWhite, maxLines = 1)
            }
        }

        HorizontalDivider(color = CardBorder)

        // 5. Analisa Performa
        AnalyticsWorkspaceSection(
            state = state,
            onSaveAnalytics = onSaveAnalytics,
            onStartNextCycle = onStartNextCycle,
            onGenerateDramaEpisode = onGenerateDramaEpisode
        )
    }
}

fun openGoogleFlowApp(context: Context, promptToCopy: String) {
    if (promptToCopy.isNotBlank()) {
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            val clip = ClipData.newPlainText("Flow Prompt", promptToCopy)
            clipboard?.setPrimaryClip(clip)
            Toast.makeText(context, "Prompt disalin! Tempel di aplikasi Flow", Toast.LENGTH_SHORT).show()
        }
    }

    val flowUri = Uri.parse("https://labs.google/fx/tools/flow")
    val pm = context.packageManager
    val flowCandidatePackages = listOf(
        "com.google.android.apps.labs.flow",
        "com.google.labs.flow",
        "com.google.android.apps.flow",
        "com.google.flow",
        "com.google.android.apps.ai.flow",
        "com.google.android.flow"
    )

    var launchIntent: Intent? = null

    // 1. Cek package aplikasi native Flow yang terpasang di perangkat
    for (pkg in flowCandidatePackages) {
        val intent = runCatching { pm.getLaunchIntentForPackage(pkg) }.getOrNull()
        if (intent != null) {
            launchIntent = intent.apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            break
        }
    }

    // 2. Cek apakah ada aplikasi terpasang dengan package name yang berkaitan dengan Google Flow
    if (launchIntent == null) {
        val installedApps = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(0)
            }
        }.getOrDefault(emptyList())

        val matchedPkg = installedApps.firstOrNull { app ->
            val name = app.packageName.lowercase()
            name.contains("labs.flow") || name == "com.google.flow" || (name.startsWith("com.google.") && name.endsWith(".flow"))
        }?.packageName

        if (matchedPkg != null) {
            launchIntent = runCatching { pm.getLaunchIntentForPackage(matchedPkg) }
                .getOrNull()
                ?.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        }
    }

    // 3. Jika belum terdeteksi lewat nama package, buat Intent ACTION_VIEW URL https://labs.google/fx/tools/flow agar Android App Link langsung membukanya di aplikasi Flow
    if (launchIntent == null) {
        val appLinkIntent = Intent(Intent.ACTION_VIEW, flowUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val resolveInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveActivity(appLinkIntent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.resolveActivity(appLinkIntent, PackageManager.MATCH_DEFAULT_ONLY)
            }
        }.getOrNull()

        val resolvedPkg = resolveInfo?.activityInfo?.packageName
        if (!resolvedPkg.isNullOrBlank() &&
            !resolvedPkg.contains("resolver") &&
            !resolvedPkg.contains("browser") &&
            resolvedPkg != "android"
        ) {
            appLinkIntent.setPackage(resolvedPkg)
        }
        launchIntent = appLinkIntent
    }

    // 4. Jalankan Intent dengan fallback browser Chrome / sistem
    try {
        context.startActivity(launchIntent)
    } catch (_: Exception) {
        try {
            val chromeIntent = Intent(Intent.ACTION_VIEW, flowUri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                setPackage("com.android.chrome")
            }
            context.startActivity(chromeIntent)
        } catch (_: Exception) {
            try {
                val fallbackIntent = Intent(Intent.ACTION_VIEW, flowUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallbackIntent)
            } catch (e: Exception) {
                Toast.makeText(context, "Tidak dapat membuka aplikasi Flow: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }
}

