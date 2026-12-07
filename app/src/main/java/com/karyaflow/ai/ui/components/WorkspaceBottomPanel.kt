package com.karyaflow.ai.ui.components

import android.net.Uri
import android.webkit.ValueCallback
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.documentfile.provider.DocumentFile
import com.karyaflow.ai.domain.model.ContentGoal
import com.karyaflow.ai.domain.model.ScheduleSlot
import com.karyaflow.ai.domain.model.ScheduleSlotStatus
import com.karyaflow.ai.domain.model.SocialPlatform
import com.karyaflow.ai.domain.model.VideoIdea
import com.karyaflow.ai.domain.model.WorkflowStep
import com.karyaflow.ai.ui.KaryaFlowUiState
import com.karyaflow.ai.ui.theme.AmberGold
import com.karyaflow.ai.ui.theme.DarkText
import com.karyaflow.ai.ui.theme.EmeraldSuccess
import com.karyaflow.ai.ui.theme.GrayBadge
import com.karyaflow.ai.ui.theme.MutedText
import com.karyaflow.ai.ui.theme.NavyPrimary
import com.karyaflow.ai.ui.theme.PureWhite
import com.karyaflow.ai.ui.theme.SoftLightGray
import com.karyaflow.ai.ui.theme.SubtleBorder

@Composable
fun WorkspaceBottomPanel(
    state: KaryaFlowUiState,
    isSpeakingVo: Boolean,
    onStartCycle: () -> Unit,
    onSelectIdea: (VideoIdea) -> Unit,
    onUpdateScriptScene: (Int, String, String) -> Unit,
    onApproveScript: () -> Unit,
    onRegenerateScript: (String) -> Unit,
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
    onVideoReadyFromWebView: (Int, String, (() -> Unit)?) -> Unit,
    onOpenManualWebViewFilePicker: (ValueCallback<Array<Uri>>) -> Unit,
    onToggleAutoDriveBackup: (Boolean) -> Unit,
    onPickDriveFolder: () -> Unit,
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
        shape = RoundedCornerShape(20.dp),
        color = PureWhite,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, SubtleBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            WorkspacePanelHeader(step = state.activeStep)
            HorizontalDivider(color = SubtleBorder)

            when (state.activeStep) {
                WorkflowStep.IDE, WorkflowStep.PILIH_IDE -> {
                    IdeasWorkspaceSection(
                        state = state,
                        onStartCycle = onStartCycle,
                        onSelectIdea = onSelectIdea
                    )
                }

                WorkflowStep.NASKAH, WorkflowStep.CEK_NASKAH -> {
                    ScriptCheckWorkspaceSection(
                        state = state,
                        onUpdateScriptScene = onUpdateScriptScene,
                        onApproveScript = onApproveScript,
                        onRegenerateScript = onRegenerateScript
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
                        onMergeFinal30sVideo = onMergeFinal30sVideo,
                        onProceedToVideoCheck = onProceedToVideoCheck
                    )
                }

                WorkflowStep.CEK_VIDEO -> {
                    VideoCheckWorkspaceSection(
                        state = state,
                        onRefreshLocalClips = onRefreshLocalClips,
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
                        onProceedToAnalytics = onProceedToAnalytics
                    )
                }

                WorkflowStep.ANALISA -> {
                    AnalyticsWorkspaceSection(
                        state = state,
                        onSaveAnalytics = onSaveAnalytics,
                        onStartNextCycle = onStartCycle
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
                .size(28.dp)
                .background(
                    color = if (step.isHumanCheckpoint) AmberGold else NavyPrimary,
                    shape = RoundedCornerShape(8.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = step.stepNumber.toString(),
                color = if (step.isHumanCheckpoint) DarkText else PureWhite,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Ruang Kerja Langkah ${step.stepNumber}: ${step.title}",
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                color = DarkText
            )
            Text(
                text = if (step.isHumanCheckpoint) "Titik Cek Manusia • Perlu Persetujuanmu" else step.description,
                fontSize = 12.sp,
                color = if (step.isHumanCheckpoint) NavyPrimary else MutedText,
                fontWeight = if (step.isHumanCheckpoint) FontWeight.SemiBold else FontWeight.Normal
            )
        }
    }
}

@Composable
private fun IdeasWorkspaceSection(
    state: KaryaFlowUiState,
    onStartCycle: () -> Unit,
    onSelectIdea: (VideoIdea) -> Unit
) {
    if (state.ideas.isEmpty()) {
        Text(
            text = "Belum ada siklus hari ini. Tekan tombol di bawah untuk mengirim 5 ide video viral sesuai niche pilihanmu.",
            fontSize = 13.sp,
            color = MutedText
        )
        Button(
            onClick = onStartCycle,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
        ) {
            Text("Mulai Siklus Hari Ini", fontWeight = FontWeight.SemiBold)
        }
        return
    }

    Text(
        text = if (state.autoSelectBestIdea) {
            "Auto-Pilih Ide aktif: Ide #1 (skor viral tertinggi) dipilih otomatis setelah jeda 1 detik, atau ketuk ide lain secara manual:"
        } else {
            "Pilih 1 ide dari HP untuk langsung ditulis dan diperiksa AI:"
        },
        fontSize = 13.sp,
        color = MutedText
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
                    containerColor = if (isSelected) Color(0xFFEEF2FF) else SoftLightGray
                ),
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) NavyPrimary else SubtleBorder
                )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Ide #${index + 1} • ${idea.angleTag}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = NavyPrimary
                        )
                        if (isSelected) {
                            Text(
                                text = if (index == 0 && state.autoSelectBestIdea) {
                                    "Skor Tertinggi • Auto-Dipilih"
                                } else {
                                    "Dipilih"
                                },
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = EmeraldSuccess
                            )
                        } else if (index == 0) {
                            Text(
                                text = "Skor Viral #1",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AmberGold
                            )
                        }
                    }
                    Text(
                        text = idea.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkText
                    )
                    Text(
                        text = "Hook: \"${idea.hookAngle}\"",
                        fontSize = 12.sp,
                        color = MutedText
                    )
                }
            }
        }
    }
}

@Composable
private fun ScriptCheckWorkspaceSection(
    state: KaryaFlowUiState,
    onUpdateScriptScene: (Int, String, String) -> Unit,
    onApproveScript: () -> Unit,
    onRegenerateScript: (String) -> Unit
) {
    val script = state.script
    if (script == null) {
        Text(
            text = "Pilih salah satu ide di Langkah 2 terlebih dahulu agar AI bisa menulis dan memeriksa naskahmu.",
            fontSize = 13.sp,
            color = MutedText
        )
        return
    }

    var revisionNote by remember { mutableStateOf("") }

    Text(
        text = "Naskah Lengkap 6 Scene × 5 Detik = 30 Detik (Bisa Dibaca & Diedit Sebelum Setuju):",
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = NavyPrimary
    )

    if (script.masterVisualAnchor.isNotBlank()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFEFF6FF),
            border = BorderStroke(1.dp, Color(0xFFBFDBFE))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = "Master Visual Anchor (Kunci Konsistensi Scene 1–6)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = NavyPrimary
                )
                Text(
                    text = script.masterVisualAnchor,
                    fontSize = 11.sp,
                    color = DarkText
                )
            }
        }
    }

    if (script.scenes.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            script.scenes.forEach { scene ->
                val timeLabel = scene.timeWindow.ifBlank {
                    val startSec = (scene.sceneIndex - 1) * 5
                    val endSec = scene.sceneIndex * 5
                    String.format("00:%02d - 00:%02d", startSec, endSec)
                }
                val roleLabel = scene.roleLabel.ifBlank { "Adegan ${scene.sceneIndex}" }
                val refLabel = when (scene.referenceType) {
                    "MODEL" -> "Ref: Foto Model"
                    "PRODUCT" -> "Ref: Foto Produk"
                    "MODEL_AND_PRODUCT" -> "Ref: Model + Produk"
                    "CONTINUITY_FRAME" -> "Ref: Frame Akhir Scene ${scene.sceneIndex - 1}"
                    else -> "B-Roll Realistis"
                }
                val wordCount = scene.voiceOverLine
                    .trim()
                    .split(Regex("\\s+"))
                    .count { it.isNotBlank() }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SoftLightGray,
                    border = BorderStroke(1.dp, SubtleBorder)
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
                                text = "Scene ${scene.sceneIndex} ($timeLabel) — $roleLabel",
                                modifier = Modifier.weight(1f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = NavyPrimary
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = if (scene.referenceType.isNotBlank()) Color(0xFFDBEAFE) else GrayBadge
                            ) {
                                Text(
                                    text = refLabel,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (scene.referenceType.isNotBlank()) NavyPrimary else MutedText
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Dialog / Narasi VO (Indonesia):",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = DarkText
                            )
                            Text(
                                text = "$wordCount kata",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (wordCount >= 10) EmeraldSuccess else AmberGold
                            )
                        }

                        OutlinedTextField(
                            value = scene.voiceOverLine,
                            onValueChange = { newVo ->
                                onUpdateScriptScene(scene.sceneIndex, newVo, scene.visualPrompt)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            shape = RoundedCornerShape(10.dp),
                            textStyle = androidx.compose.ui.text.TextStyle(
                                fontSize = 12.sp,
                                color = DarkText
                            )
                        )

                        Text(
                            text = "Prompt Visual Meta AI (Inggris):",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkText
                        )

                        OutlinedTextField(
                            value = scene.visualPrompt,
                            onValueChange = { newPrompt ->
                                onUpdateScriptScene(scene.sceneIndex, scene.voiceOverLine, newPrompt)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3,
                            shape = RoundedCornerShape(10.dp),
                            textStyle = androidx.compose.ui.text.TextStyle(
                                fontSize = 11.sp,
                                color = DarkText
                            )
                        )
                    }
                }
            }
        }
    } else {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = SoftLightGray,
            border = BorderStroke(1.dp, SubtleBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Durasi Target: 30 detik utuh (6 Scene × 5 detik · 9:16)",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = NavyPrimary
                )
                ScriptBlock(label = "SCENE 1 · HOOK (0–5 dtk)", content = script.hook)
                ScriptBlock(label = "SCENE 2–5 · ISI / DEMO (5–25 dtk)", content = script.body)
                ScriptBlock(label = "SCENE 6 · CTA (25–30 dtk)", content = script.cta)
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFFFFBEB),
        border = BorderStroke(1.dp, Color(0xFFFDE68A))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = "Pemeriksaan Mandiri AI (Self-Critique)",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF92400E)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = script.selfCritiqueNote,
                fontSize = 12.sp,
                color = Color(0xFF78350F)
            )
        }
    }

    OutlinedTextField(
        value = revisionNote,
        onValueChange = { revisionNote = it },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Catatan revisi opsional (jika ingin buat ulang)") },
        placeholder = { Text("Misal: Buat hook lebih santai atau tambahkan contoh harga") },
        singleLine = true,
        shape = RoundedCornerShape(12.dp)
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = { onRegenerateScript(revisionNote) },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Buat Ulang", fontWeight = FontWeight.SemiBold)
        }
        Button(
            onClick = onApproveScript,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
        ) {
            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Setuju Naskah", fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ScriptBlock(label: String, content: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            color = MutedText
        )
        Text(
            text = content,
            fontSize = 13.sp,
            color = DarkText
        )
    }
}

@Composable
private fun ProductionWorkspaceSection(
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
    onVideoReadyFromWebView: (Int, String, (() -> Unit)?) -> Unit,
    onOpenManualWebViewFilePicker: (ValueCallback<Array<Uri>>) -> Unit,
    onToggleAutoDriveBackup: (Boolean) -> Unit,
    onPickDriveFolder: () -> Unit,
    onMergeFinal30sVideo: () -> Unit,
    onProceedToVideoCheck: () -> Unit
) {
    val context = LocalContext.current

    if (state.scenes.isEmpty()) {
        Text(
            text = "Setujui naskah di Langkah 4 terlebih dahulu untuk membuat 6 prompt visual Meta AI 9:16 (masing-masing 5 detik), Voice-Over, dan subtitle .SRT.",
            fontSize = 13.sp,
            color = MutedText
        )
        return
    }

    Text(
        text = "1. Daftar Prompt Siap Salin (6 Scene × 5 Detik = 30 Detik, 9:16)",
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = DarkText
    )

    OutlinedButton(
        onClick = {
            val allText = state.scenes.joinToString("\n\n") { scene ->
                val timeLabel = scene.timeWindow.ifBlank {
                    String.format("00:%02d - 00:%02d", (scene.sceneIndex - 1) * 5, scene.sceneIndex * 5)
                }
                val roleText = if (scene.roleLabel.isNotBlank()) " — ${scene.roleLabel}" else ""
                "Scene ${scene.sceneIndex} ($timeLabel)$roleText\n[VO]: ${scene.voiceOverLine}\n[Prompt Meta AI]: ${scene.visualPrompt}"
            }
            onCopyPromptText("Semua Prompt (6 Scene)", allText)
        },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Salin Semua Prompt (6 Scene)", fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        state.scenes.forEach { scene ->
            val timeLabel = scene.timeWindow.ifBlank {
                String.format("00:%02d - 00:%02d", (scene.sceneIndex - 1) * 5, scene.sceneIndex * 5)
            }
            val roleText = if (scene.roleLabel.isNotBlank()) " — ${scene.roleLabel}" else ""
            val refLabel = when (scene.referenceType) {
                "MODEL" -> "Ref: Foto Model"
                "PRODUCT" -> "Ref: Foto Produk Asli"
                "MODEL_AND_PRODUCT" -> "Ref: Foto Model + Produk"
                else -> "Photorealistic Otomatis"
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SoftLightGray,
                border = BorderStroke(1.dp, SubtleBorder)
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
                            text = "Scene ${scene.sceneIndex} ($timeLabel)$roleText",
                            modifier = Modifier.weight(1f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = NavyPrimary
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (scene.referenceType.isNotBlank()) Color(0xFFDBEAFE) else GrayBadge
                        ) {
                            Text(
                                text = refLabel,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (scene.referenceType.isNotBlank()) NavyPrimary else MutedText
                            )
                        }
                    }

                    Text(
                        text = "Dialog / Narasi VO: ${scene.voiceOverLine}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = DarkText
                    )

                    Text(
                        text = "Prompt Meta AI: ${scene.visualPrompt}",
                        fontSize = 11.sp,
                        color = MutedText
                    )

                    OutlinedButton(
                        onClick = {
                            onCopyPromptText("Prompt Scene ${scene.sceneIndex}", scene.visualPrompt)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            horizontal = 10.dp,
                            vertical = 6.dp
                        )
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Salin Prompt", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }

    Text(
        text = "2. Voice-Over (TextToSpeech) & Subtitle (.SRT)",
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = DarkText
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = {
                if (isSpeakingVo) onStopVo() else onSpeakVo(state.voiceOverText)
            },
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(
                imageVector = if (isSpeakingVo) Icons.Default.Stop else Icons.Default.VolumeUp,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isSpeakingVo) "Stop VO" else "Putar Suara VO",
                fontSize = 12.sp
            )
        }

        OutlinedButton(
            onClick = onShareSrt,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Unduh / Share .SRT", fontSize = 12.sp)
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SoftLightGray,
        border = BorderStroke(1.dp, SubtleBorder)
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto-Backup ke Google Drive",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = DarkText
                    )
                    val folderLabel = remember(state.driveFolderUri) {
                        state.driveFolderUri?.let { uriStr ->
                            DocumentFile.fromTreeUri(context, Uri.parse(uriStr))?.name ?: "Folder terpilih"
                        } ?: "Belum pilih folder Drive"
                    }
                    Text(text = folderLabel, fontSize = 11.sp, color = MutedText)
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
                    colors = SwitchDefaults.colors(checkedTrackColor = NavyPrimary)
                )
            }
            OutlinedButton(
                onClick = onPickDriveFolder,
                shape = RoundedCornerShape(10.dp)
            ) {
                Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Pilih Folder Google Drive (SAF)", fontSize = 12.sp)
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = SoftLightGray,
        border = BorderStroke(1.dp, SubtleBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Referensi & Kontinuitas Meta AI (Berurutan Ketat)",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = DarkText
            )
            val anchorText = state.script?.masterVisualAnchor.orEmpty()
            if (anchorText.isNotBlank()) {
                Text(
                    text = "✓ Master Visual Anchor aktif di semua 6 Scene (tokoh, pakaian & latar terkunci).",
                    fontSize = 11.sp,
                    color = NavyPrimary,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Text(
                text = if (!state.modelPhotoUri.isNullOrBlank()) {
                    if (state.contentGoal == ContentGoal.SALES_AFFILIATE) {
                        "✓ Foto Model aktif → dilampirkan ulang di Scene 1–6."
                    } else {
                        "✓ Foto Model aktif (Scene 1) → Scene 2–6 lanjut sambung last_frame.jpg."
                    }
                } else {
                    if (state.contentGoal == ContentGoal.SALES_AFFILIATE) {
                        "• Foto Model kosong → memakai deskripsi Master Visual Anchor realistis."
                    } else {
                        "✓ Kontinuitas Frame-to-Video aktif: frame akhir Scene N (last_frame.jpg) disambung ke Scene N+1."
                    }
                },
                fontSize = 11.sp,
                color = if (!state.modelPhotoUri.isNullOrBlank() || state.contentGoal == ContentGoal.EDUCATION_VIRAL) EmeraldSuccess else MutedText
            )
            if (state.contentGoal == ContentGoal.SALES_AFFILIATE) {
                Text(
                    text = if (state.productPhotoUris.isNotEmpty()) {
                        "✓ ${state.productPhotoUris.size} Foto Produk Asli aktif → dilampirkan ulang di Scene 1–6 agar bentuk barang akurat."
                    } else {
                        "• Foto Produk belum dipilih (bisa diunggah di bagian input atas)."
                    },
                    fontSize = 11.sp,
                    color = if (state.productPhotoUris.isNotEmpty()) EmeraldSuccess else MutedText
                )
            }
        }
    }

    Text(
        text = "3. Studio Meta AI WebView & Auto-Downloader",
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = DarkText
    )

    MetaAiAutoLoginCard(
        savedEmail = state.metaAiLoginEmail,
        savedPassword = state.metaAiLoginPassword,
        onSaveCredentials = onSaveMetaAiLoginCredentials,
        onClearCredentials = onClearMetaAiLoginCredentials
    )

    MetaAiWebViewPanel(
        scenes = state.scenes,
        contentGoal = state.contentGoal,
        isFullScreen = state.isMetaAiFullScreen,
        isAutoPromptRunning = state.autoPromptRunning,
        autoStartProduction = state.autoStartProduction,
        modelPhotoUri = state.modelPhotoUri,
        productPhotoUris = state.productPhotoUris,
        lastFrameUri = state.lastFrameUri,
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

    val readySceneClips = remember(state.downloadedClips, state.scannedLocalClips) {
        (state.downloadedClips + state.scannedLocalClips)
            .filter { it.sceneIndex in 1..6 }
            .sortedBy { it.sceneIndex }
            .distinctBy { it.sceneIndex }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Klip 5 Detik Siap (${readySceneClips.size}/6 Scene):",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (readySceneClips.size >= 6) EmeraldSuccess else NavyPrimary
        )
        OutlinedButton(
            onClick = onResetProduction,
            shape = RoundedCornerShape(8.dp),
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Refresh,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Reset & Ulangi Produksi",
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }

    (1..6).forEach { idx ->
        val clip = readySceneClips.firstOrNull { it.sceneIndex == idx }
        Text(
            text = if (clip != null) {
                "✓ Scene $idx (5s): Movies/KARYAFLOW_AI/${clip.fileName}" +
                    if (clip.driveBackedUp) " [Drive ✓]" else ""
            } else {
                "• Scene $idx (5s): Menunggu giliran (karyaflow_scene_$idx.mp4)"
            },
            fontSize = 11.sp,
            color = if (clip != null) EmeraldSuccess else MutedText
        )
    }

    if (!state.finalVideoFileName.isNullOrBlank()) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFECFDF5),
            border = BorderStroke(1.dp, Color(0xFFA7F3D0))
        ) {
            Text(
                text = "Video Final 30s Siap: Movies/KARYAFLOW_AI/${state.finalVideoFileName}",
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = EmeraldSuccess
            )
        }
    }

    Button(
        onClick = onMergeFinal30sVideo,
        enabled = !state.isMergingVideo && !state.isLoading && readySceneClips.size >= 6,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
    ) {
        Text(
            text = if (state.isMergingVideo) {
                "Menggabungkan 6 Klip + VO TTS (30s)..."
            } else {
                "Gabungkan 6 Klip + VO TTS (Media3 30 Detik)"
            },
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp
        )
    }

    OutlinedButton(
        onClick = onProceedToVideoCheck,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text("Lanjut Cek Video (Titik Cek 2)", fontWeight = FontWeight.SemiBold)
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
        shape = RoundedCornerShape(12.dp),
        color = SoftLightGray,
        border = BorderStroke(1.dp, if (hasSavedCreds) EmeraldSuccess else SubtleBorder)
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
                    .clickable { expanded = !expanded },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        tint = if (hasSavedCreds) EmeraldSuccess else NavyPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Pengaturan Auto-Login Meta AI",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkText
                        )
                        Text(
                            text = if (hasSavedCreds) {
                                "Tersimpan lokal di HP (auto-fill saat halaman login muncul)"
                            } else {
                                "Opsional · Isi sekali agar form login Meta/FB/IG terisi otomatis"
                            },
                            fontSize = 10.sp,
                            color = if (hasSavedCreds) EmeraldSuccess else MutedText
                        )
                    }
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Tutup pengaturan" else "Buka pengaturan",
                    tint = DarkText
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Kredensial hanya disimpan terenkripsi di HP kamu (EncryptedSharedPreferences) dan tidak pernah disimpan di kode sumber atau server.",
                        fontSize = 11.sp,
                        color = MutedText
                    )

                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Email / Username Instagram atau Facebook", fontSize = 11.sp) },
                        placeholder = { Text("nama@email.com atau username_ig", fontSize = 11.sp) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Password", fontSize = 11.sp) },
                        placeholder = { Text("Masukkan password akun Meta/FB/IG", fontSize = 11.sp) },
                        singleLine = true,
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
                                        Icons.Default.VisibilityOff
                                    } else {
                                        Icons.Default.Visibility
                                    },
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
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
                        ) {
                            Text("Simpan di HP", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }

                        if (hasSavedCreds) {
                            OutlinedButton(
                                onClick = {
                                    emailInput = ""
                                    passwordInput = ""
                                    onClearCredentials()
                                },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text("Hapus", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VideoCheckWorkspaceSection(
    state: KaryaFlowUiState,
    onRefreshLocalClips: () -> Unit,
    onMergeFinal30sVideo: () -> Unit,
    onApproveVideo: () -> Unit,
    onRepeatProduction: () -> Unit
) {
    val sceneClips = remember(state.downloadedClips, state.scannedLocalClips) {
        (state.downloadedClips + state.scannedLocalClips)
            .filter { it.sceneIndex in 1..6 }
            .sortedBy { it.sceneIndex }
            .distinctBy { it.sceneIndex }
    }
    val finalVideoClip = remember(state.finalVideoUri, state.finalVideoFileName, state.scannedLocalClips) {
        if (!state.finalVideoUri.isNullOrBlank()) {
            com.karyaflow.ai.domain.model.DownloadedClip(
                sceneIndex = 0,
                fileName = state.finalVideoFileName ?: "FINAL_30s.mp4",
                localUri = state.finalVideoUri
            )
        } else {
            state.scannedLocalClips.firstOrNull { it.fileName.startsWith("FINAL_30s", ignoreCase = true) }
        }
    }
    val previewItems = remember(finalVideoClip, sceneClips) {
        buildList {
            if (finalVideoClip != null) add(finalVideoClip)
            addAll(sceneClips)
        }
    }

    var selectedClipIdx by remember(previewItems.size) { mutableIntStateOf(0) }
    val activeClip = previewItems.getOrNull(selectedClipIdx)

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Pratinjau 30s dari Movies/KARYAFLOW_AI/",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = DarkText
        )
        OutlinedButton(onClick = onRefreshLocalClips, shape = RoundedCornerShape(10.dp)) {
            Text("Scan Folder", fontSize = 11.sp)
        }
    }

    if (previewItems.isNotEmpty()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            previewItems.forEachIndexed { idx, clip ->
                FilterChip(
                    selected = selectedClipIdx == idx,
                    onClick = { selectedClipIdx = idx },
                    label = {
                        Text(
                            text = if (clip.sceneIndex == 0) "Video Final 30s" else "Scene ${clip.sceneIndex} (5s)",
                            fontSize = 11.sp
                        )
                    }
                )
            }
        }
    }

    activeClip?.let {
        Text(
            text = "File: Movies/KARYAFLOW_AI/${it.fileName}",
            fontSize = 11.sp,
            color = if (it.sceneIndex == 0) EmeraldSuccess else MutedText,
            fontWeight = if (it.sceneIndex == 0) FontWeight.Bold else FontWeight.Normal
        )
    }

    ExoVideoPlayer(videoUriString = activeClip?.localUri.orEmpty())

    if (finalVideoClip == null && sceneClips.size >= 6) {
        OutlinedButton(
            onClick = onMergeFinal30sVideo,
            enabled = !state.isMergingVideo && !state.isLoading,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Gabungkan 6 Klip + VO TTS (Media3 30 Detik)", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onRepeatProduction,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Ulangi Produksi", fontWeight = FontWeight.SemiBold)
        }
        Button(
            onClick = onApproveVideo,
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
        ) {
            Text("Setuju Tayang", fontWeight = FontWeight.SemiBold)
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
    onProceedToAnalytics: () -> Unit
) {
    val bestCaption = state.captions.firstOrNull()
    val fullCaptionText = bestCaption?.let { "${it.caption}\n\n${it.hashtags}".trim() }
        ?: state.selectedIdea?.title.orEmpty()
    val finalFileName = state.finalVideoFileName ?: "FINAL_30s.mp4"

    // Master toggle: Jadwal Otomatis 3x Sehari (06:00, 13:00, 18:00 WIB)
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (state.scheduleAutoUploadEnabled) Color(0xFFEEF2FF) else SoftLightGray,
        border = BorderStroke(1.dp, if (state.scheduleAutoUploadEnabled) NavyPrimary else SubtleBorder)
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
                    Icon(
                        imageVector = Icons.Default.Alarm,
                        contentDescription = null,
                        tint = NavyPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Aktifkan Pengingat & Auto-Upload 3x Sehari (06:00, 13:00, 18:00)",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkText
                        )
                        Text(
                            text = if (state.scheduleAutoUploadEnabled) {
                                "AlarmManager (Exact) & WorkManager aktif setiap hari WIB"
                            } else {
                                "Jadwal otomatis nonaktif — aktifkan untuk notifikasi 3x sehari"
                            },
                            fontSize = 11.sp,
                            color = if (state.scheduleAutoUploadEnabled) NavyPrimary else MutedText
                        )
                    }
                }
                Switch(
                    checked = state.scheduleAutoUploadEnabled,
                    onCheckedChange = onToggleScheduleAutoUpload,
                    colors = SwitchDefaults.colors(checkedTrackColor = NavyPrimary)
                )
            }

            if (state.scheduleAutoUploadEnabled && !state.canScheduleExactAlarms) {
                OutlinedButton(
                    onClick = onOpenExactAlarmSettings,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "Izinkan Alarm Tepat Waktu (SCHEDULE_EXACT_ALARM)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFFECFDF5),
        border = BorderStroke(1.dp, Color(0xFFA7F3D0))
    ) {
        Text(
            text = "Antrean Video 30s (9:16): Movies/KARYAFLOW_AI/$finalFileName",
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = EmeraldSuccess
        )
    }

    if (bestCaption == null) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = SoftLightGray,
            border = BorderStroke(1.dp, SubtleBorder)
        ) {
            Text(
                text = "Setujui video di Langkah 6 untuk meracik 1 Caption Terbaik Otomatis + menyalin ke Clipboard. Tombol Facebook, TikTok & YouTube di bawah tetap siap dipakai.",
                modifier = Modifier.padding(12.dp),
                fontSize = 12.sp,
                color = MutedText
            )
        }
    } else {
        // 1 Caption Terbaik Otomatis (otomatis tersalin ke Clipboard HP)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = SoftLightGray,
            border = BorderStroke(1.dp, SubtleBorder)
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
                        text = "1 Caption Terbaik Otomatis",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = NavyPrimary
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = Color(0xFFECFDF5)
                    ) {
                        Text(
                            text = if (state.captionAutoCopied) "Tersalin ke Clipboard ✓" else "Siap Tempel",
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldSuccess
                        )
                    }
                }
                Text(text = bestCaption.caption, fontSize = 13.sp, color = DarkText)
                Text(text = bestCaption.hashtags, fontSize = 12.sp, color = MutedText)
                OutlinedButton(
                    onClick = { onCopyBestCaption(fullCaptionText) },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Salin Ulang Caption ke Clipboard", fontSize = 12.sp)
                }
            }
        }
    }

    Text(
        text = "3 Kartu Jadwal Tayang Harian (06:00 • 13:00 • 18:00 WIB):",
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        color = DarkText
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
                color = PureWhite,
                border = BorderStroke(1.dp, SubtleBorder),
                shadowElevation = 1.dp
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
                            color = NavyPrimary
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFFEF3C7)
                        ) {
                            Text(
                                text = slot.timeLabel,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF92400E)
                            )
                        }
                    }

                    Text(
                        text = "Antrean: $finalFileName • ${slotState.statusText}" +
                            if (slotState.lastTriggeredLabel.isNotBlank()) " (${slotState.lastTriggeredLabel})" else "",
                        fontSize = 11.sp,
                        color = if (slotState.webhookSent) EmeraldSuccess else MutedText,
                        fontWeight = FontWeight.Medium
                    )

                    if (fullCaptionText.isNotBlank()) {
                        Text(
                            text = "Caption otomatis: \"${fullCaptionText.take(90)}${if (fullCaptionText.length > 90) "..." else ""}\"",
                            fontSize = 11.sp,
                            color = DarkText
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SocialPlatform.entries.forEach { platform ->
                            val btnColor = when (platform) {
                                SocialPlatform.FACEBOOK -> Color(0xFF1877F2)
                                SocialPlatform.TIKTOK -> Color(0xFF111827)
                                SocialPlatform.YOUTUBE -> Color(0xFFDC2626)
                            }
                            Button(
                                onClick = { onShareToPlatform(slot, platform) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = androidx.compose.foundation.layout.PaddingValues(
                                    horizontal = 4.dp,
                                    vertical = 8.dp
                                ),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = btnColor,
                                    contentColor = PureWhite
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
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
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.webhookUrl.isNotBlank()) {
                                "Uji Notifikasi + Salin Caption + Kirim Webhook"
                            } else {
                                "Uji Notifikasi Jadwal ${slot.timeLabel} + Salin Caption"
                            },
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
    }

    OutlinedButton(
        onClick = onProceedToAnalytics,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text("Sudah Tayang • Catat Analisa (Langkah 8)")
    }
}

@Composable
private fun AnalyticsWorkspaceSection(
    state: KaryaFlowUiState,
    onSaveAnalytics: (Long, Long, String) -> Unit,
    onStartNextCycle: () -> Unit
) {
    var viewsText by remember { mutableStateOf("") }
    var likesText by remember { mutableStateOf("") }
    var notesText by remember { mutableStateOf("") }

    Text(
        text = "Catat hasil tayangan video ini agar Karyawan AI membuat ide berikutnya lebih tepat sasaran:",
        fontSize = 13.sp,
        color = MutedText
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
            shape = RoundedCornerShape(12.dp)
        )
        OutlinedTextField(
            value = likesText,
            onValueChange = { likesText = it.filter { ch -> ch.isDigit() } },
            modifier = Modifier.weight(1f),
            label = { Text("Likes") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )
    }

    OutlinedTextField(
        value = notesText,
        onValueChange = { notesText = it },
        modifier = Modifier.fillMaxWidth(),
        label = { Text("Catatan evaluasi (hook, komentar, retention)") },
        placeholder = { Text("Misal: Hook pertanyaan berhasil tarik banyak komentar") },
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
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = NavyPrimary)
    ) {
        Text("Simpan Analisa untuk Ide Besok", fontWeight = FontWeight.SemiBold)
    }

    if (state.recentInsights.isNotEmpty()) {
        HorizontalDivider(color = SubtleBorder)
        Text(
            text = "Riwayat Insight Tersimpan (Konteks AI):",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = DarkText
        )
        state.recentInsights.take(4).forEach { insight ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = SoftLightGray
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
                        color = DarkText
                    )
                    Text(
                        text = "${insight.views} views • ${insight.likes} likes — ${insight.notes}",
                        fontSize = 11.sp,
                        color = MutedText
                    )
                }
            }
        }
    }

    OutlinedButton(
        onClick = onStartNextCycle,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp)
    ) {
        Text("Mulai Siklus Baru dengan Insight Ini")
    }
}
