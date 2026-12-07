package com.karyaflow.ai.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.karyaflow.ai.domain.model.ContentGoal
import com.karyaflow.ai.domain.model.NichePreset
import com.karyaflow.ai.domain.model.ScheduleSlot
import com.karyaflow.ai.domain.model.SocialPlatform
import com.karyaflow.ai.domain.model.VideoIdea
import com.karyaflow.ai.domain.model.WorkflowStep
import com.karyaflow.ai.ui.components.WorkspaceBottomPanel
import com.karyaflow.ai.ui.theme.AmberGold
import com.karyaflow.ai.ui.theme.DarkText
import com.karyaflow.ai.ui.theme.EmeraldSuccess
import com.karyaflow.ai.ui.theme.GrayBadge
import com.karyaflow.ai.ui.theme.MutedText
import com.karyaflow.ai.ui.theme.NavyPrimary
import com.karyaflow.ai.ui.theme.PureWhite
import com.karyaflow.ai.ui.theme.RedAlert
import com.karyaflow.ai.ui.theme.SoftLightGray
import com.karyaflow.ai.ui.theme.SubtleBorder
import android.webkit.ValueCallback

@Composable
fun KaryaFlowDashboardScreen(
    state: KaryaFlowUiState,
    isSpeakingVo: Boolean,
    onSelectContentGoal: (ContentGoal) -> Unit,
    onUpdateSalesProductName: (String) -> Unit,
    onUpdateSalesBenefitPromo: (String) -> Unit,
    onUpdateSalesTargetProblem: (String) -> Unit,
    onSelectNichePreset: (NichePreset) -> Unit,
    onUpdateCustomNiche: (String) -> Unit,
    onToggleDemoMode: (Boolean) -> Unit,
    onToggleAutoSelectBestIdea: (Boolean) -> Unit,
    onUpdateWebhookUrl: (String) -> Unit,
    onStartDailyCycle: () -> Unit,
    onSelectWorkflowStep: (WorkflowStep) -> Unit,
    onSelectIdea: (VideoIdea) -> Unit,
    onUpdateScriptScene: (Int, String, String) -> Unit,
    onApproveScript: () -> Unit,
    onRegenerateScript: (String) -> Unit,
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
    Scaffold(
        containerColor = SoftLightGray
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            HeaderSection(
                state = state,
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
                onClearAllProductPhotos = onClearAllProductPhotos,
                onStartDailyCycle = onStartDailyCycle
            )

            state.errorMessage?.let { error ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEF2F2),
                    border = BorderStroke(1.dp, Color(0xFFFECACA))
                ) {
                    Text(
                        text = error,
                        modifier = Modifier.padding(12.dp),
                        fontSize = 12.sp,
                        color = RedAlert
                    )
                }
            }

            state.statusBanner?.let { banner ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFEFF6FF),
                    border = BorderStroke(1.dp, Color(0xFFBFDBFE))
                ) {
                    Text(
                        text = banner,
                        modifier = Modifier.padding(12.dp),
                        fontSize = 12.sp,
                        color = NavyPrimary,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (state.isLoading) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, SubtleBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp,
                            color = NavyPrimary
                        )
                        Text(
                            text = state.loadingMessage.ifBlank { "Memproses..." },
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = DarkText
                        )
                    }
                }
            }

            WorkflowGrid(
                state = state,
                onStepClick = onSelectWorkflowStep
            )

            LegendRow()

            WorkspaceBottomPanel(
                state = state,
                isSpeakingVo = isSpeakingVo,
                onStartCycle = onStartDailyCycle,
                onSelectIdea = onSelectIdea,
                onUpdateScriptScene = onUpdateScriptScene,
                onApproveScript = onApproveScript,
                onRegenerateScript = onRegenerateScript,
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

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeaderSection(
    state: KaryaFlowUiState,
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
    onClearAllProductPhotos: () -> Unit,
    onStartDailyCycle: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = NavyPrimary
            ) {
                Text(
                    text = "KARYAFLOW AI",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    color = PureWhite,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.8.sp
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Auto-Pilih Ide",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MutedText
                    )
                    Switch(
                        checked = state.autoSelectBestIdea,
                        onCheckedChange = onToggleAutoSelectBestIdea,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = NavyPrimary,
                            checkedThumbColor = PureWhite
                        )
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = if (state.isDemoMode) "Mode Demo" else "Gemini Live",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MutedText
                    )
                    Switch(
                        checked = state.isDemoMode,
                        onCheckedChange = onToggleDemoMode,
                        colors = SwitchDefaults.colors(
                            checkedTrackColor = AmberGold,
                            checkedThumbColor = PureWhite
                        )
                    )
                }
            }
        }

        Text(
            text = "Studio Konten Otomatis • Karyawan AI Harian",
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            color = MutedText
        )

        Text(
            text = buildAnnotatedString {
                append("Studio konten yang jalan tiap hari. ")
                withStyle(
                    SpanStyle(
                        color = NavyPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                ) {
                    append("Kamu tinggal cek.")
                }
            },
            fontSize = 24.sp,
            lineHeight = 30.sp,
            fontWeight = FontWeight.Bold,
            color = DarkText
        )

        Text(
            text = "Tiap karyawan AI pegang satu tugas. Kamu cuma turun tangan di dua titik cek, sekitar 15 menit sehari.",
            fontSize = 13.sp,
            lineHeight = 19.sp,
            color = MutedText
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = PureWhite,
            border = BorderStroke(1.dp, SubtleBorder)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ContentGoal.entries.forEach { goal ->
                    val isSelected = state.contentGoal == goal
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSelectContentGoal(goal) },
                        shape = RoundedCornerShape(10.dp),
                        color = if (isSelected) NavyPrimary else Color.Transparent
                    ) {
                        Text(
                            text = goal.label,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (isSelected) PureWhite else DarkText,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        if (state.contentGoal == ContentGoal.SALES_AFFILIATE) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = PureWhite,
                border = BorderStroke(1.dp, SubtleBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = state.salesProductName,
                        onValueChange = onUpdateSalesProductName,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Nama Produk / Jasa", fontSize = 12.sp) },
                        placeholder = { Text("Contoh: Servis HP Antar Jemput / TWS Bass", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = state.salesMainBenefitPromo,
                        onValueChange = onUpdateSalesBenefitPromo,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Keunggulan Utama / Promo", fontSize = 12.sp) },
                        placeholder = { Text("Contoh: Gratis jemput, selesai hari ini, garansi", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )
                    OutlinedTextField(
                        value = state.salesTargetProblem,
                        onValueChange = onUpdateSalesTargetProblem,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Target Pembeli / Masalah yang Diselesaikan", fontSize = 12.sp) },
                        placeholder = { Text("Contoh: HP rusak tapi malas keluar rumah", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            }
        }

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
                    label = {
                        Text(
                            text = preset.label,
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NavyPrimary,
                        selectedLabelColor = PureWhite,
                        containerColor = PureWhite,
                        labelColor = DarkText
                    )
                )
            }
        }

        if (state.selectedNichePreset == NichePreset.CUSTOM.label) {
            OutlinedTextField(
                value = state.customNicheText,
                onValueChange = onUpdateCustomNiche,
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Tulis Custom Niche kamu") },
                placeholder = { Text("Misal: Review Kopi Lokal & Cafe") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp)
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = PureWhite,
            border = BorderStroke(1.dp, SubtleBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                OutlinedTextField(
                    value = state.webhookUrl,
                    onValueChange = onUpdateWebhookUrl,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Webhook URL (Make.com / n8n) — Opsional", fontSize = 12.sp) },
                    placeholder = { Text("https://hook.eu1.make.com/...", fontSize = 12.sp) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp)
                )
                Text(
                    text = "Opsional: jalankan direct-post otomatis di latar belakang pada jadwal 06:00, 13:00, & 18:00 WIB.",
                    fontSize = 10.sp,
                    color = MutedText
                )
            }
        }

        Button(
            onClick = onStartDailyCycle,
            modifier = Modifier.fillMaxWidth(),
            enabled = !state.isLoading,
            contentPadding = PaddingValues(vertical = 13.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = NavyPrimary,
                contentColor = PureWhite
            )
        ) {
            Text(
                text = "Mulai Siklus Hari Ini",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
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
        // Slot A: Foto Model / Wajah (Opsional) - selalu tampil
        Surface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(14.dp),
            color = PureWhite,
            border = BorderStroke(1.dp, if (modelPhotoUri != null) NavyPrimary else SubtleBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Face,
                        contentDescription = null,
                        tint = NavyPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Foto Model / Wajah (Opsional)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = DarkText,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Text(
                    text = "Konsisten di Scene 1, 2 & 6",
                    fontSize = 10.sp,
                    color = MutedText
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
                            color = Color(0xCC111827)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Hapus foto model",
                                tint = PureWhite,
                                modifier = Modifier
                                    .padding(4.dp)
                                    .size(14.dp)
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onPickModelPhoto,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Ganti Foto Model", fontSize = 11.sp, maxLines = 1)
                    }
                } else {
                    OutlinedButton(
                        onClick = onPickModelPhoto,
                        modifier = Modifier.fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AddPhotoAlternate,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Pilih Foto", fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }

        // Slot B: Foto Produk Asli (1-3 Foto) - khusus mode Konten Jualan
        if (isSales) {
            Surface(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                color = PureWhite,
                border = BorderStroke(1.dp, if (productPhotoUris.isNotEmpty()) NavyPrimary else SubtleBorder)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Inventory2,
                            contentDescription = null,
                            tint = NavyPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Foto Produk Asli (1–3 Foto)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = DarkText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = "Disuntik ke Scene 3, 4, 5 & 6 (${productPhotoUris.size}/3)",
                        fontSize = 10.sp,
                        color = if (productPhotoUris.isNotEmpty()) EmeraldSuccess else MutedText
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
                                        .background(SoftLightGray)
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
                                        color = Color(0xCC111827)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Hapus foto produk",
                                            tint = PureWhite,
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
                                    modifier = Modifier.weight(1f),
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text("+ Tambah", fontSize = 10.sp, maxLines = 1)
                                }
                            }
                            OutlinedButton(
                                onClick = onClearAllProductPhotos,
                                modifier = Modifier.weight(1f),
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Hapus", fontSize = 10.sp, maxLines = 1)
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = onPickProductPhotos,
                            modifier = Modifier.fillMaxWidth(),
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Pilih 1–3 Foto", fontSize = 11.sp, maxLines = 1)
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

@Composable
private fun WorkflowGrid(
    state: KaryaFlowUiState,
    onStepClick: (WorkflowStep) -> Unit
) {
    val rows = WorkflowStep.entries.chunked(2)
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                pair.forEach { step ->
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
                    WorkflowStepCard(
                        step = step,
                        isActive = state.activeStep == step,
                        isCompleted = isCompleted,
                        onClick = { onStepClick(step) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun WorkflowStepCard(
    step: WorkflowStep,
    isActive: Boolean,
    isCompleted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isCheckpoint = step.isHumanCheckpoint
    val cardColor = if (isCheckpoint) NavyPrimary else PureWhite
    val titleColor = if (isCheckpoint) PureWhite else DarkText
    val descColor = if (isCheckpoint) Color(0xFFD1D5DB) else MutedText
    val badgeBg = if (isCheckpoint) AmberGold else GrayBadge
    val badgeTextColor = DarkText

    val borderStroke = when {
        isActive && isCheckpoint -> BorderStroke(2.dp, AmberGold)
        isActive -> BorderStroke(2.dp, NavyPrimary)
        isCheckpoint -> BorderStroke(1.dp, NavyPrimary)
        else -> BorderStroke(1.dp, SubtleBorder)
    }

    Card(
        modifier = modifier
            .height(114.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = cardColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (isActive) 4.dp else 1.dp),
        border = borderStroke
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .background(badgeBg, RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = step.stepNumber.toString(),
                        color = badgeTextColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }

                if (isActive) {
                    Text(
                        text = "Aktif",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isCheckpoint) AmberGold else NavyPrimary
                    )
                } else if (isCompleted) {
                    Text(
                        text = "Selesai",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isCheckpoint) AmberGold else Color(0xFF059669)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = step.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                    maxLines = 1
                )
                Text(
                    text = step.description,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    color = descColor,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
private fun LegendRow() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .background(NavyPrimary, RoundedCornerShape(4.dp))
        )
        Text(
            text = "Titik cek: tidak ada yang tayang tanpa persetujuanmu.",
            fontSize = 12.sp,
            color = MutedText,
            fontWeight = FontWeight.Medium
        )
    }
}
