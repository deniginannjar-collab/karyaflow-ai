package com.karyaflow.ai.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.FactCheck
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HeadsetMic
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartDisplay
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.karyaflow.ai.domain.model.ContentGoal
import com.karyaflow.ai.domain.model.WorkflowStep
import com.karyaflow.ai.ui.KaryaFlowUiState
import com.karyaflow.ai.ui.theme.CardBorder
import com.karyaflow.ai.ui.theme.CoolGray
import com.karyaflow.ai.ui.theme.CrispWhite
import com.karyaflow.ai.ui.theme.ObsidianBg
import com.karyaflow.ai.ui.theme.SlateNavy
import com.karyaflow.ai.ui.theme.StudioAmber
import com.karyaflow.ai.ui.theme.StudioEmerald
import com.karyaflow.ai.ui.theme.StudioInputBg

private enum class DivisionBadgeStatus {
    ACTIVE,
    COMPLETED,
    WAITING,
    LOCKED
}

private data class EmployeeDivisionSpec(
    val number: Int,
    val codeTitle: String,
    val shortName: String,
    val subtitle: String,
    val accent: Color,
    val secondaryAccent: Color,
    val mappedStep: WorkflowStep
)

private val EMPLOYEE_DIVISIONS = listOf(
    EmployeeDivisionSpec(
        number = 1,
        codeTitle = "01. KARYAWAN KONSEP",
        shortName = "Karyawan Konsep",
        subtitle = "Divisi Ide & Riset Kreatif",
        accent = Color(0xFF06B6D4),
        secondaryAccent = Color(0xFF38BDF8),
        mappedStep = WorkflowStep.IDE
    ),
    EmployeeDivisionSpec(
        number = 2,
        codeTitle = "02. KARYAWAN TREN",
        shortName = "Karyawan Tren",
        subtitle = "Divisi Riset & Analisis Tren",
        accent = Color(0xFF10B981),
        secondaryAccent = Color(0xFF34D399),
        mappedStep = WorkflowStep.PILIH_IDE
    ),
    EmployeeDivisionSpec(
        number = 3,
        codeTitle = "03. KARYAWAN NASKAH",
        shortName = "Karyawan Naskah",
        subtitle = "Divisi Penulis Skenario",
        accent = Color(0xFF8B5CF6),
        secondaryAccent = Color(0xFFA78BFA),
        mappedStep = WorkflowStep.NASKAH
    ),
    EmployeeDivisionSpec(
        number = 4,
        codeTitle = "04. KARYAWAN REVIEW",
        shortName = "Karyawan Review",
        subtitle = "Divisi Kalibrasi & Kurasi",
        accent = Color(0xFFF59E0B),
        secondaryAccent = Color(0xFFFBBF24),
        mappedStep = WorkflowStep.CEK_NASKAH
    ),
    EmployeeDivisionSpec(
        number = 5,
        codeTitle = "05. KARYAWAN PRODUKSI",
        shortName = "Karyawan Produksi",
        subtitle = "Divisi Render & Voice-Over",
        accent = Color(0xFF4F46E5),
        secondaryAccent = Color(0xFF60A5FA),
        mappedStep = WorkflowStep.PRODUKSI
    ),
    EmployeeDivisionSpec(
        number = 6,
        codeTitle = "06. KARYAWAN FINAL",
        shortName = "Karyawan Final",
        subtitle = "Divisi Ekspor & Publikasi",
        accent = Color(0xFFEF4444),
        secondaryAccent = Color(0xFFF87171),
        mappedStep = WorkflowStep.POSTING
    )
)

@Composable
fun EmployeeWorkflowGrid(
    state: KaryaFlowUiState,
    onSelectWorkflowStep: (WorkflowStep) -> Unit,
    onOpenDivisionWorkspace: (WorkflowStep) -> Unit
) {
    val activeDivisionNumber = when (state.activeStep) {
        WorkflowStep.IDE -> 1
        WorkflowStep.PILIH_IDE -> 2
        WorkflowStep.NASKAH -> 3
        WorkflowStep.CEK_NASKAH -> 4
        WorkflowStep.PRODUKSI -> 5
        WorkflowStep.CEK_VIDEO, WorkflowStep.POSTING, WorkflowStep.ANALISA -> 6
    }

    val activeDivision = EMPLOYEE_DIVISIONS.firstOrNull { it.number == activeDivisionNumber }
        ?: EMPLOYEE_DIVISIONS.first()

    val isDrama = state.contentGoal == ContentGoal.DRAMA_SERIES
    val sceneTotal = if (isDrama) 6 else state.selectedSceneCount
    val readyClips = state.downloadedClips.size

    val activeDetailLabel = when (activeDivision.number) {
        1 -> if (state.ideas.isNotEmpty()) {
            "${state.ideas.size} Konsep Siap Diriset"
        } else {
            "Siapkan Niche & Konsep"
        }
        2 -> if (state.selectedIdea != null) {
            "Ide Terpilih: ${state.selectedIdea.title.take(26)}"
        } else if (state.ideas.isNotEmpty()) {
            "${state.ideas.size} Ide Tren Siap Dipilih"
        } else {
            "${state.trendingTopics.size} Tren Terpantau"
        }
        3 -> if (state.scenes.isNotEmpty()) {
            "${state.scenes.size} Adegan Siap Dicek"
        } else {
            "Susun Naskah $sceneTotal Adegan"
        }
        4 -> if (state.scenes.isNotEmpty()) {
            "${state.scenes.size} Adegan Menunggu Persetujuan"
        } else {
            "Belum Ada Naskah Direview"
        }
        5 -> if (!state.finalVideoFileName.isNullOrBlank()) {
            "Video Final Siap Diekspor"
        } else {
            "Render Meta AI ($readyClips/$sceneTotal Klip)"
        }
        else -> when {
            state.currentProject?.isPublished == true -> "Publikasi & Analisa Aktif"
            !state.finalVideoFileName.isNullOrBlank() -> "Video Final Siap Publikasi"
            else -> "Ekspor & Jadwal Tayang"
        }
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "ALUR PRODUKSI BERBASIS KARYAWAN",
                fontSize = 15.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.2.sp,
                color = CrispWhite
            )
            Text(
                text = "Kelola tahapan video oleh tim & divisi karyawan kreatif",
                fontSize = 12.sp,
                color = CoolGray
            )
        }

        val rows = EMPLOYEE_DIVISIONS.chunked(2)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { pair ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Max),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { division ->
                        val isActive = division.number == activeDivisionNumber
                        val (status, badgeLabel) = resolveDivisionStatus(
                            divisionNumber = division.number,
                            isActive = isActive,
                            state = state
                        )
                        EmployeeDivisionCard(
                            division = division,
                            status = status,
                            badgeLabel = badgeLabel,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            onClick = {
                                val target = resolveTargetStepForDivision(division.number, state)
                                onSelectWorkflowStep(target)
                            }
                        )
                    }
                }
            }
        }

        // Bottom active division status + primary button matching mockup
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = SlateNavy,
            border = BorderStroke(1.dp, activeDivision.accent.copy(alpha = 0.35f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Sedang Aktif:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = CrispWhite
                    )
                    Text(
                        text = "${activeDivision.shortName} — $activeDetailLabel",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        color = CoolGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = {
                        val target = resolveTargetStepForDivision(activeDivision.number, state)
                        onOpenDivisionWorkspace(target)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 46.dp),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = activeDivision.accent,
                        contentColor = if (activeDivision.number == 4) ObsidianBg else CrispWhite
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Buka Tugas ${activeDivision.shortName}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun resolveTargetStepForDivision(
    divisionNumber: Int,
    state: KaryaFlowUiState
): WorkflowStep {
    return when (divisionNumber) {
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
}

private fun resolveDivisionStatus(
    divisionNumber: Int,
    isActive: Boolean,
    state: KaryaFlowUiState
): Pair<DivisionBadgeStatus, String> {
    if (isActive) {
        return DivisionBadgeStatus.ACTIVE to "Sedang Dibuka"
    }

    val ideasCount = state.ideas.size
    val hasIdeas = ideasCount > 0
    val hasSelectedIdea = state.selectedIdea != null
    val hasScript = state.script != null && state.scenes.isNotEmpty()
    val isScriptApproved = state.currentProject?.isScriptApproved == true
    val hasFinalVideo = !state.finalVideoFileName.isNullOrBlank() ||
        state.currentProject?.isVideoApproved == true
    val isPublished = state.currentProject?.isPublished == true

    return when (divisionNumber) {
        1 -> when {
            hasIdeas -> DivisionBadgeStatus.COMPLETED to "Selesai ($ideasCount Ide)"
            else -> DivisionBadgeStatus.WAITING to "Siap Riset"
        }
        2 -> when {
            hasSelectedIdea -> DivisionBadgeStatus.COMPLETED to "Selesai"
            hasIdeas -> DivisionBadgeStatus.WAITING to "Menunggu"
            else -> DivisionBadgeStatus.LOCKED to "Terkunci"
        }
        3 -> when {
            hasScript -> DivisionBadgeStatus.COMPLETED to "Selesai"
            hasSelectedIdea -> DivisionBadgeStatus.WAITING to "Menunggu"
            else -> DivisionBadgeStatus.LOCKED to "Terkunci"
        }
        4 -> when {
            isScriptApproved -> DivisionBadgeStatus.COMPLETED to "Selesai"
            hasScript -> DivisionBadgeStatus.WAITING to "Menunggu"
            else -> DivisionBadgeStatus.LOCKED to "Terkunci"
        }
        5 -> when {
            hasFinalVideo -> DivisionBadgeStatus.COMPLETED to "Selesai"
            isScriptApproved -> DivisionBadgeStatus.WAITING to "Menunggu"
            else -> DivisionBadgeStatus.LOCKED to "Terkunci"
        }
        6 -> when {
            isPublished -> DivisionBadgeStatus.COMPLETED to "Selesai"
            hasFinalVideo -> DivisionBadgeStatus.WAITING to "Menunggu"
            else -> DivisionBadgeStatus.LOCKED to "Terkunci"
        }
        else -> DivisionBadgeStatus.LOCKED to "Terkunci"
    }
}

@Composable
private fun EmployeeDivisionCard(
    division: EmployeeDivisionSpec,
    status: DivisionBadgeStatus,
    badgeLabel: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val isActive = status == DivisionBadgeStatus.ACTIVE
    val cardBorderColor = if (isActive) division.accent else CardBorder
    val cardContainerBrush = if (isActive) {
        Brush.verticalGradient(
            colors = listOf(
                division.accent.copy(alpha = 0.22f),
                SlateNavy,
                division.accent.copy(alpha = 0.10f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                SlateNavy,
                Color(0xFF101726)
            )
        )
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        color = SlateNavy,
        border = BorderStroke(if (isActive) 1.6.dp else 1.dp, cardBorderColor),
        shadowElevation = if (isActive) 8.dp else 0.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(cardContainerBrush)
                .padding(11.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                EmployeeFolderIllustration(
                    division = division,
                    isActive = isActive
                )

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = division.codeTitle,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = CrispWhite,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = division.subtitle,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        color = CoolGray,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.weight(1f))

                DivisionStatusPill(
                    status = status,
                    label = badgeLabel,
                    accent = division.accent
                )
            }
        }
    }
}

@Composable
private fun DivisionStatusPill(
    status: DivisionBadgeStatus,
    label: String,
    accent: Color
) {
    val bgColor = when (status) {
        DivisionBadgeStatus.ACTIVE -> accent.copy(alpha = 0.22f)
        DivisionBadgeStatus.COMPLETED -> StudioEmerald.copy(alpha = 0.16f)
        DivisionBadgeStatus.WAITING -> StudioAmber.copy(alpha = 0.16f)
        DivisionBadgeStatus.LOCKED -> StudioInputBg.copy(alpha = 0.9f)
    }
    val borderColor = when (status) {
        DivisionBadgeStatus.ACTIVE -> accent.copy(alpha = 0.85f)
        DivisionBadgeStatus.COMPLETED -> StudioEmerald.copy(alpha = 0.6f)
        DivisionBadgeStatus.WAITING -> StudioAmber.copy(alpha = 0.65f)
        DivisionBadgeStatus.LOCKED -> CardBorder
    }
    val textColor = when (status) {
        DivisionBadgeStatus.ACTIVE -> CrispWhite
        DivisionBadgeStatus.COMPLETED -> Color(0xFF6EE7B7)
        DivisionBadgeStatus.WAITING -> Color(0xFFFCD34D)
        DivisionBadgeStatus.LOCKED -> CoolGray
    }

    Surface(
        shape = RoundedCornerShape(50),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            when (status) {
                DivisionBadgeStatus.ACTIVE -> {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(accent, CircleShape)
                    )
                }
                DivisionBadgeStatus.COMPLETED -> {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = StudioEmerald,
                        modifier = Modifier.size(11.dp)
                    )
                }
                DivisionBadgeStatus.WAITING -> {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(StudioAmber, CircleShape)
                    )
                }
                DivisionBadgeStatus.LOCKED -> {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = CoolGray,
                        modifier = Modifier.size(10.dp)
                    )
                }
            }
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun EmployeeFolderIllustration(
    division: EmployeeDivisionSpec,
    isActive: Boolean
) {
    val accent = division.accent
    val secondary = division.secondaryAccent
    val (primaryToolIcon, secondaryToolIcon, badgeTag) = when (division.number) {
        1 -> Triple(Icons.Rounded.Lightbulb, Icons.Rounded.Movie, "IDE")
        2 -> Triple(Icons.Rounded.TrendingUp, Icons.Rounded.Search, "TREN")
        3 -> Triple(Icons.Rounded.Computer, Icons.Rounded.Edit, "SCENE")
        4 -> Triple(Icons.Rounded.FactCheck, Icons.Rounded.HeadsetMic, "QA")
        5 -> Triple(Icons.Rounded.Videocam, Icons.Rounded.Mic, "VO")
        else -> Triple(Icons.Rounded.EmojiEvents, Icons.Rounded.SmartDisplay, "FINAL")
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(74.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        accent.copy(alpha = if (isActive) 0.28f else 0.14f),
                        Color.Transparent
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        // Pure Compose vector folder and sheet artwork
        Canvas(
            modifier = Modifier
                .width(126.dp)
                .height(68.dp)
        ) {
            val w = size.width
            val h = size.height

            // Back folder panel with top-left tab
            val backPath = Path().apply {
                moveTo(w * 0.08f, h * 0.16f)
                lineTo(w * 0.36f, h * 0.16f)
                lineTo(w * 0.44f, h * 0.26f)
                lineTo(w * 0.90f, h * 0.26f)
                lineTo(w * 0.90f, h * 0.92f)
                lineTo(w * 0.08f, h * 0.92f)
                close()
            }
            drawPath(
                path = backPath,
                brush = Brush.verticalGradient(
                    colors = listOf(
                        accent.copy(alpha = 0.65f),
                        accent.copy(alpha = 0.28f)
                    )
                )
            )

            // Crisp document paper peeking out inside folder
            drawRoundRect(
                color = Color(0xFFE2E8F0).copy(alpha = 0.88f),
                topLeft = Offset(w * 0.48f, h * 0.10f),
                size = Size(w * 0.34f, h * 0.56f),
                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
            )
            // Subtle script lines on document sheet
            drawLine(
                color = accent.copy(alpha = 0.65f),
                start = Offset(w * 0.53f, h * 0.22f),
                end = Offset(w * 0.76f, h * 0.22f),
                strokeWidth = 2.dp.toPx()
            )
            drawLine(
                color = Color(0xFF94A3B8).copy(alpha = 0.7f),
                start = Offset(w * 0.53f, h * 0.32f),
                end = Offset(w * 0.73f, h * 0.32f),
                strokeWidth = 1.6.dp.toPx()
            )

            // Front translucent folder pocket
            val frontRectTop = h * 0.34f
            drawRoundRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        secondary.copy(alpha = 0.46f),
                        accent.copy(alpha = 0.24f)
                    )
                ),
                topLeft = Offset(w * 0.06f, frontRectTop),
                size = Size(w * 0.88f, h * 0.59f),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
            )
            drawRoundRect(
                color = secondary.copy(alpha = if (isActive) 0.9f else 0.55f),
                topLeft = Offset(w * 0.06f, frontRectTop),
                size = Size(w * 0.88f, h * 0.59f),
                cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx()),
                style = Stroke(width = 1.2.dp.toPx())
            )
        }

        // Character & division role props inside the folder
        Row(
            modifier = Modifier
                .width(114.dp)
                .padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            // Left floating division tool badge
            Surface(
                modifier = Modifier
                    .size(26.dp)
                    .offset(x = 2.dp, y = (-4).dp),
                shape = CircleShape,
                color = SlateNavy.copy(alpha = 0.95f),
                border = BorderStroke(1.dp, secondary.copy(alpha = 0.7f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = primaryToolIcon,
                        contentDescription = null,
                        tint = secondary,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }

            // Center employee character badge
            Surface(
                modifier = Modifier.size(36.dp),
                shape = CircleShape,
                color = accent.copy(alpha = 0.28f),
                border = BorderStroke(1.5.dp, CrispWhite.copy(alpha = 0.75f))
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = CrispWhite,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Right mini role badge + tag
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.offset(x = (-2).dp, y = (-2).dp)
            ) {
                Surface(
                    modifier = Modifier.size(24.dp),
                    shape = RoundedCornerShape(7.dp),
                    color = SlateNavy.copy(alpha = 0.95f),
                    border = BorderStroke(1.dp, secondary.copy(alpha = 0.65f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = secondaryToolIcon,
                            contentDescription = null,
                            tint = CrispWhite,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = accent.copy(alpha = 0.9f)
                ) {
                    Text(
                        text = badgeTag,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                        fontSize = 7.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (division.number == 4) ObsidianBg else CrispWhite
                    )
                }
            }
        }
    }
}
