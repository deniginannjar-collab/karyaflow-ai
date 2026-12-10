package com.karyaflow.ai.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.karyaflow.ai.ui.theme.CardBorder
import com.karyaflow.ai.ui.theme.CoolGray
import com.karyaflow.ai.ui.theme.CrispWhite
import com.karyaflow.ai.ui.theme.CyanGlow
import com.karyaflow.ai.ui.theme.ElevatedIndigo
import com.karyaflow.ai.ui.theme.ObsidianBg
import com.karyaflow.ai.ui.theme.SlateNavy
import com.karyaflow.ai.ui.theme.StudioEmerald
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

private enum class HairStyle {
    SPIKY,
    PONYTAIL,
    CURLY_GLASSES,
    BOB_CUT,
    CREW_FADE,
    HIGH_BUN
}

private data class OfficeStationSpec(
    val id: Int,
    val label: String,
    val employeeName: String,
    val accent: Color,
    val secondaryAccent: Color,
    val shirtColor: Color,
    val hairColor: Color,
    val skinTone: Color,
    val hairStyle: HairStyle,
    val normX: Float,
    val normY: Float,
    val isLeftColumn: Boolean
)

private val OFFICE_STATIONS = listOf(
    OfficeStationSpec(
        id = 1,
        label = "01 RAKA • Konsep",
        employeeName = "Raka",
        accent = Color(0xFF06B6D4),
        secondaryAccent = Color(0xFF38BDF8),
        shirtColor = Color(0xFF0891B2),
        hairColor = Color(0xFF1E293B),
        skinTone = Color(0xFFE8B89A),
        hairStyle = HairStyle.SPIKY,
        normX = 0.23f,
        normY = 0.25f,
        isLeftColumn = true
    ),
    OfficeStationSpec(
        id = 2,
        label = "02 NADIA • Tren",
        employeeName = "Nadia",
        accent = Color(0xFF10B981),
        secondaryAccent = Color(0xFF34D399),
        shirtColor = Color(0xFF059669),
        hairColor = Color(0xFF451A03),
        skinTone = Color(0xFFF3C6A5),
        hairStyle = HairStyle.PONYTAIL,
        normX = 0.77f,
        normY = 0.25f,
        isLeftColumn = false
    ),
    OfficeStationSpec(
        id = 3,
        label = "03 DIMAS • Naskah",
        employeeName = "Dimas",
        accent = Color(0xFF8B5CF6),
        secondaryAccent = Color(0xFFA78BFA),
        shirtColor = Color(0xFF7C3AED),
        hairColor = Color(0xFF0F172A),
        skinTone = Color(0xFFD9A27E),
        hairStyle = HairStyle.CURLY_GLASSES,
        normX = 0.23f,
        normY = 0.51f,
        isLeftColumn = true
    ),
    OfficeStationSpec(
        id = 4,
        label = "04 SINTA • Review",
        employeeName = "Sinta",
        accent = Color(0xFFF59E0B),
        secondaryAccent = Color(0xFFFBBF24),
        shirtColor = Color(0xFFD97706),
        hairColor = Color(0xFF27170E),
        skinTone = Color(0xFFF1C3A0),
        hairStyle = HairStyle.BOB_CUT,
        normX = 0.77f,
        normY = 0.51f,
        isLeftColumn = false
    ),
    OfficeStationSpec(
        id = 5,
        label = "05 BIMA • Produksi",
        employeeName = "Bima",
        accent = Color(0xFF4F46E5),
        secondaryAccent = Color(0xFF60A5FA),
        shirtColor = Color(0xFF4338CA),
        hairColor = Color(0xFF18181B),
        skinTone = Color(0xFFC98F6C),
        hairStyle = HairStyle.CREW_FADE,
        normX = 0.23f,
        normY = 0.77f,
        isLeftColumn = true
    ),
    OfficeStationSpec(
        id = 6,
        label = "06 TARA • Final",
        employeeName = "Tara",
        accent = Color(0xFFEF4444),
        secondaryAccent = Color(0xFFF87171),
        shirtColor = Color(0xFFDC2626),
        hairColor = Color(0xFF3B1E14),
        skinTone = Color(0xFFF5CEB0),
        hairStyle = HairStyle.HIGH_BUN,
        normX = 0.77f,
        normY = 0.77f,
        isLeftColumn = false
    )
)

@Composable
fun OfficeSimulationCanvas(
    activeStep: Int = 1,
    modifier: Modifier = Modifier,
    onStationClick: (Int) -> Unit = {}
) {
    val normalizedActiveStep = activeStep.coerceIn(1, 6)
    val latestOnStationClick by rememberUpdatedState(onStationClick)
    val textMeasurer = rememberTextMeasurer()

    val infiniteTransition = rememberInfiniteTransition(label = "office_simulation_transition")

    val corridorWalkA by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5400, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "corridor_walk_a"
    )

    val corridorWalkB by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6300, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "corridor_walk_b"
    )

    val stridePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 680, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "stride_phase"
    )

    val typingPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 920, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "typing_phase"
    )

    val pulsePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "active_pulse"
    )

    val activeWalkProgress = remember { Animatable(0f) }
    LaunchedEffect(normalizedActiveStep) {
        activeWalkProgress.snapTo(0f)
        activeWalkProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 950, easing = FastOutSlowInEasing)
        )
    }

    val nonActiveStations = remember(normalizedActiveStep) {
        OFFICE_STATIONS.filter { it.id != normalizedActiveStep }
    }
    val walkerIdA = nonActiveStations[1].id
    val walkerIdB = nonActiveStations[3].id

    val latestCorridorWalkA by rememberUpdatedState(corridorWalkA)
    val latestCorridorWalkB by rememberUpdatedState(corridorWalkB)
    val latestWalkerIdA by rememberUpdatedState(walkerIdA)
    val latestWalkerIdB by rememberUpdatedState(walkerIdB)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(380.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(ObsidianBg)
            .border(1.dp, CardBorder, RoundedCornerShape(20.dp))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { tapOffset ->
                        val w = size.width.toFloat()
                        val h = size.height.toFloat()

                        var clickedId: Int? = null
                        var bestDist = Float.MAX_VALUE
                        OFFICE_STATIONS.forEach { station ->
                            val center = Offset(w * station.normX, h * station.normY)
                            val hitRect = Rect(
                                left = center.x - w * 0.21f,
                                top = center.y - h * 0.12f,
                                right = center.x + w * 0.21f,
                                bottom = center.y + h * 0.13f
                            )
                            val dist = hypot(tapOffset.x - center.x, tapOffset.y - center.y)
                            if (hitRect.contains(tapOffset) && dist < bestDist) {
                                bestDist = dist
                                clickedId = station.id
                            }
                        }

                        if (clickedId == null) {
                            val walkerAPos = Offset(
                                x = w * 0.465f,
                                y = h * (0.24f + latestCorridorWalkA * 0.54f)
                            )
                            val walkerBPos = Offset(
                                x = w * 0.535f,
                                y = h * (0.24f + latestCorridorWalkB * 0.54f)
                            )
                            if (hypot(tapOffset.x - walkerAPos.x, tapOffset.y - walkerAPos.y) < w * 0.08f) {
                                clickedId = latestWalkerIdA
                            } else if (hypot(tapOffset.x - walkerBPos.x, tapOffset.y - walkerBPos.y) < w * 0.08f) {
                                clickedId = latestWalkerIdB
                            }
                        }

                        clickedId?.let { latestOnStationClick(it) }
                    }
                }
        ) {
            val w = size.width
            val h = size.height

            // 1. Isometric Office Floor & Architecture
            drawIsometricOfficeFloor(
                w = w,
                h = h,
                activeStep = normalizedActiveStep,
                pulse = pulsePhase,
                textMeasurer = textMeasurer
            )

            // 2. Draw all 6 isometric desk stations & labels
            OFFICE_STATIONS.forEach { station ->
                val isStationActive = station.id == normalizedActiveStep
                drawIsometricStation(
                    station = station,
                    center = Offset(w * station.normX, h * station.normY),
                    deskScale = minOf(w / 400f, h / 380f).coerceIn(0.72f, 1.35f),
                    isActive = isStationActive,
                    pulse = pulsePhase,
                    textMeasurer = textMeasurer
                )
            }

            // 3. Draw 6 employees (4 seated/working at desks + 2 walking in central corridor)
            val charScale = minOf(w / 400f, h / 380f).coerceIn(0.75f, 1.32f)

            // Draw seated/working characters first
            OFFICE_STATIONS.forEach { station ->
                val isWalker = station.id == walkerIdA || station.id == walkerIdB
                if (!isWalker) {
                    val deskCenter = Offset(w * station.normX, h * station.normY)
                    val seatOffset = if (station.isLeftColumn) {
                        Offset(deskCenter.x - 30f * charScale, deskCenter.y + 8f * charScale)
                    } else {
                        Offset(deskCenter.x + 30f * charScale, deskCenter.y + 8f * charScale)
                    }

                    val isActiveCharacter = station.id == normalizedActiveStep
                    val walkT = if (isActiveCharacter) activeWalkProgress.value else 1f
                    val corridorEntry = Offset(w * 0.50f, deskCenter.y + 12f * charScale)
                    val charPos = if (isActiveCharacter && walkT < 0.99f) {
                        Offset(
                            x = corridorEntry.x + (seatOffset.x - corridorEntry.x) * walkT,
                            y = corridorEntry.y + (seatOffset.y - corridorEntry.y) * walkT
                        )
                    } else {
                        seatOffset
                    }

                    val isCurrentlyWalkingToDesk = isActiveCharacter && walkT < 0.99f
                    drawOfficeCharacter(
                        station = station,
                        footAnchor = charPos,
                        scale = charScale,
                        isWalking = isCurrentlyWalkingToDesk,
                        hasFolder = isCurrentlyWalkingToDesk,
                        isActive = isActiveCharacter,
                        facingRight = if (isCurrentlyWalkingToDesk) !station.isLeftColumn else station.isLeftColumn,
                        stridePhase = stridePhase,
                        typingPhase = typingPhase,
                        pulse = pulsePhase,
                        textMeasurer = textMeasurer
                    )
                }
            }

            // Draw 2 corridor patrol employees carrying folders (back-and-forth)
            val walkerSpecA = OFFICE_STATIONS.first { it.id == walkerIdA }
            val walkerPosA = Offset(
                x = w * 0.465f + sin(corridorWalkA * PI.toFloat()) * 4f * charScale,
                y = h * (0.24f + corridorWalkA * 0.54f)
            )
            drawOfficeCharacter(
                station = walkerSpecA,
                footAnchor = walkerPosA,
                scale = charScale,
                isWalking = true,
                hasFolder = true,
                isActive = false,
                facingRight = true,
                stridePhase = stridePhase,
                typingPhase = typingPhase,
                pulse = pulsePhase,
                textMeasurer = textMeasurer
            )

            val walkerSpecB = OFFICE_STATIONS.first { it.id == walkerIdB }
            val walkerPosB = Offset(
                x = w * 0.535f - sin(corridorWalkB * PI.toFloat()) * 4f * charScale,
                y = h * (0.24f + corridorWalkB * 0.54f)
            )
            drawOfficeCharacter(
                station = walkerSpecB,
                footAnchor = walkerPosB,
                scale = charScale,
                isWalking = true,
                hasFolder = true,
                isActive = false,
                facingRight = false,
                stridePhase = stridePhase + 1.8f,
                typingPhase = typingPhase,
                pulse = pulsePhase,
                textMeasurer = textMeasurer
            )
        }
    }
}

private fun DrawScope.drawIsometricOfficeFloor(
    w: Float,
    h: Float,
    activeStep: Int,
    pulse: Float,
    textMeasurer: TextMeasurer
) {
    // Deep studio navy background gradient
    drawRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF0A0F1C),
                SlateNavy,
                Color(0xFF0B1120)
            )
        ),
        size = size
    )

    // Isometric room floor slab
    val floorMarginX = w * 0.035f
    val floorTopY = h * 0.11f
    val floorBottomY = h * 0.96f
    val floorRect = Rect(floorMarginX, floorTopY, w - floorMarginX, floorBottomY)

    // Subtle upper isometric walls
    val wallPath = Path().apply {
        moveTo(floorRect.left, floorRect.top + 18f)
        lineTo(w * 0.5f, floorRect.top - 16f)
        lineTo(floorRect.right, floorRect.top + 18f)
        lineTo(floorRect.right, floorRect.top + 38f)
        lineTo(w * 0.5f, floorRect.top + 4f)
        lineTo(floorRect.left, floorRect.top + 38f)
        close()
    }
    drawPath(
        path = wallPath,
        brush = Brush.horizontalGradient(
            colors = listOf(Color(0xFF172138), ElevatedIndigo, Color(0xFF172138))
        )
    )
    drawPath(
        path = wallPath,
        color = CardBorder,
        style = Stroke(width = 1.5f)
    )

    // Floor base surface
    drawRoundRect(
        brush = Brush.radialGradient(
            colors = listOf(Color(0xFF162038), Color(0xFF0E1526)),
            center = Offset(w * 0.5f, h * 0.53f),
            radius = w * 0.65f
        ),
        topLeft = Offset(floorRect.left, floorRect.top + 18f),
        size = Size(floorRect.width, floorRect.height - 18f),
        cornerRadius = CornerRadius(18f, 18f)
    )
    drawRoundRect(
        color = CardBorder.copy(alpha = 0.85f),
        topLeft = Offset(floorRect.left, floorRect.top + 18f),
        size = Size(floorRect.width, floorRect.height - 18f),
        cornerRadius = CornerRadius(18f, 18f),
        style = Stroke(width = 1.5f)
    )

    // Isometric diamond grid lines across the office floor
    val gridColor = Color(0xFF223050).copy(alpha = 0.42f)
    val step = 34f
    var offset = -floorRect.height
    while (offset < floorRect.width + floorRect.height) {
        val x1 = (floorRect.left + offset).coerceIn(floorRect.left, floorRect.right)
        val y1 = (floorRect.top + 22f + (x1 - (floorRect.left + offset)) * 0.55f)
            .coerceIn(floorRect.top + 22f, floorRect.bottom - 4f)
        val x2 = (floorRect.left + offset + floorRect.height * 1.4f).coerceIn(floorRect.left, floorRect.right)
        val y2 = (floorRect.top + 22f + (x2 - (floorRect.left + offset)) * 0.55f)
            .coerceIn(floorRect.top + 22f, floorRect.bottom - 4f)
        if (x2 > x1 && y2 > y1) {
            drawLine(gridColor, Offset(x1, y1), Offset(x2, y2), strokeWidth = 1f)
        }
        offset += step
    }

    // Central hallway corridor strip ("Lorong Tengah Kantor")
    val corridorLeft = w * 0.41f
    val corridorWidth = w * 0.18f
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color(0xFF1A2642).copy(alpha = 0.72f),
                Color(0xFF1E2D4F).copy(alpha = 0.88f),
                Color(0xFF1A2642).copy(alpha = 0.72f)
            )
        ),
        topLeft = Offset(corridorLeft, floorRect.top + 30f),
        size = Size(corridorWidth, floorRect.height - 46f),
        cornerRadius = CornerRadius(12f, 12f)
    )
    drawRoundRect(
        color = CyanGlow.copy(alpha = 0.22f),
        topLeft = Offset(corridorLeft, floorRect.top + 30f),
        size = Size(corridorWidth, floorRect.height - 46f),
        cornerRadius = CornerRadius(12f, 12f),
        style = Stroke(
            width = 1.2f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
        )
    )

    // Dashed centerline & workflow nodes along the corridor
    drawLine(
        color = CyanGlow.copy(alpha = 0.28f),
        start = Offset(w * 0.5f, floorRect.top + 42f),
        end = Offset(w * 0.5f, floorRect.bottom - 20f),
        strokeWidth = 1.5f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
    )

    // Subtle horizontal connector lines from corridor to active desk
    val activeStation = OFFICE_STATIONS.first { it.id == activeStep }
    val activeCenter = Offset(w * activeStation.normX, h * activeStation.normY)
    drawLine(
        color = activeStation.accent.copy(alpha = 0.45f + pulse * 0.35f),
        start = Offset(w * 0.5f, activeCenter.y + 4f),
        end = activeCenter,
        strokeWidth = 2.4f,
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
    )

    // Small decorative studio plants at top & bottom corridor corners
    drawMiniOfficePlant(Offset(w * 0.5f, floorRect.top + 36f), radius = 8f)
    drawMiniOfficePlant(Offset(w * 0.5f, floorRect.bottom - 18f), radius = 8f)

    // Studio header badge on top wall
    val headerLayout = textMeasurer.measure(
        text = "KARYAFLOW STUDIO • DENAH KANTOR LIVE",
        style = TextStyle(
            color = CrispWhite,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.7.sp
        )
    )
    val badgeW = headerLayout.size.width + 24f
    val badgeH = headerLayout.size.height + 10f
    val badgeLeft = (w - badgeW) * 0.5f
    val badgeTop = 10f
    drawRoundRect(
        color = ElevatedIndigo,
        topLeft = Offset(badgeLeft, badgeTop),
        size = Size(badgeW, badgeH),
        cornerRadius = CornerRadius(10f, 10f)
    )
    drawRoundRect(
        color = CyanGlow.copy(alpha = 0.55f),
        topLeft = Offset(badgeLeft, badgeTop),
        size = Size(badgeW, badgeH),
        cornerRadius = CornerRadius(10f, 10f),
        style = Stroke(width = 1.2f)
    )
    drawText(
        textLayoutResult = headerLayout,
        topLeft = Offset(badgeLeft + 12f, badgeTop + 5f)
    )
}

private fun DrawScope.drawMiniOfficePlant(center: Offset, radius: Float) {
    drawCircle(color = Color(0xFF334155), radius = radius * 0.75f, center = center)
    drawCircle(color = StudioEmerald.copy(alpha = 0.85f), radius = radius * 0.6f, center = center.copy(y = center.y - 3f))
    drawCircle(color = Color(0xFF34D399), radius = radius * 0.35f, center = center.copy(x = center.x + 2f, y = center.y - 5f))
}

private fun DrawScope.drawIsometricStation(
    station: OfficeStationSpec,
    center: Offset,
    deskScale: Float,
    isActive: Boolean,
    pulse: Float,
    textMeasurer: TextMeasurer
) {
    val deskHalfW = 46f * deskScale
    val deskHalfH = 19f * deskScale
    val deskThickness = 9f * deskScale

    // Active zone floor glow / spotlight
    if (isActive) {
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    station.accent.copy(alpha = 0.35f + pulse * 0.2f),
                    station.accent.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = center.copy(y = center.y + 6f * deskScale),
                radius = deskHalfW * 1.45f
            ),
            topLeft = Offset(center.x - deskHalfW * 1.45f, center.y - deskHalfH * 1.55f),
            size = Size(deskHalfW * 2.9f, deskHalfH * 3.3f)
        )
    }

    // Soft drop shadow under desk
    drawOval(
        color = Color.Black.copy(alpha = 0.42f),
        topLeft = Offset(center.x - deskHalfW * 0.95f, center.y + 2f * deskScale),
        size = Size(deskHalfW * 1.9f, deskHalfH * 1.3f)
    )

    // Ergonomic chair behind/beside desk
    val chairOffset = if (station.isLeftColumn) {
        Offset(center.x - 28f * deskScale, center.y + 7f * deskScale)
    } else {
        Offset(center.x + 28f * deskScale, center.y + 7f * deskScale)
    }
    drawCircle(
        color = Color(0xFF1F2937),
        radius = 9f * deskScale,
        center = chairOffset
    )
    drawCircle(
        color = station.accent.copy(alpha = 0.65f),
        radius = 9f * deskScale,
        center = chairOffset,
        style = Stroke(width = 1.4f * deskScale)
    )

    // Isometric desk diamond vertices
    val topPt = Offset(center.x, center.y - deskHalfH)
    val rightPt = Offset(center.x + deskHalfW, center.y)
    val bottomPt = Offset(center.x, center.y + deskHalfH)
    val leftPt = Offset(center.x - deskHalfW, center.y)

    // Left bevel side
    val leftSide = Path().apply {
        moveTo(leftPt.x, leftPt.y)
        lineTo(bottomPt.x, bottomPt.y)
        lineTo(bottomPt.x, bottomPt.y + deskThickness)
        lineTo(leftPt.x, leftPt.y + deskThickness)
        close()
    }
    drawPath(leftSide, color = Color(0xFF16213A))

    // Right bevel side
    val rightSide = Path().apply {
        moveTo(bottomPt.x, bottomPt.y)
        lineTo(rightPt.x, rightPt.y)
        lineTo(rightPt.x, rightPt.y + deskThickness)
        lineTo(bottomPt.x, bottomPt.y + deskThickness)
        close()
    }
    drawPath(rightSide, color = Color(0xFF11192E))

    // Desk top diamond surface
    val topSurface = Path().apply {
        moveTo(topPt.x, topPt.y)
        lineTo(rightPt.x, rightPt.y)
        lineTo(bottomPt.x, bottomPt.y)
        lineTo(leftPt.x, leftPt.y)
        close()
    }
    drawPath(
        path = topSurface,
        brush = Brush.linearGradient(
            colors = if (isActive) {
                listOf(Color(0xFF263558), Color(0xFF1C2845))
            } else {
                listOf(Color(0xFF1F2B48), Color(0xFF172038))
            },
            start = topPt,
            end = bottomPt
        )
    )
    drawPath(
        path = topSurface,
        color = if (isActive) station.secondaryAccent else station.accent.copy(alpha = 0.55f),
        style = Stroke(width = if (isActive) 2.2f * deskScale else 1.3f * deskScale)
    )

    // Desk station props / division icon on top of the desk
    drawStationPropIcon(
        station = station,
        deskTopCenter = center.copy(y = center.y - 3f * deskScale),
        scale = deskScale,
        isActive = isActive,
        pulse = pulse
    )

    // Active status indicator beacon (top corner of desk)
    val beaconPos = Offset(center.x + (if (station.isLeftColumn) 26f else -26f) * deskScale, center.y - 12f * deskScale)
    if (isActive) {
        drawCircle(
            color = StudioEmerald.copy(alpha = 0.35f + pulse * 0.35f),
            radius = (8f + pulse * 4f) * deskScale,
            center = beaconPos
        )
        drawCircle(
            color = StudioEmerald,
            radius = 4.2f * deskScale,
            center = beaconPos
        )
    } else {
        drawCircle(
            color = station.accent.copy(alpha = 0.7f),
            radius = 3f * deskScale,
            center = beaconPos
        )
    }

    // Label pill directly underneath the isometric desk
    val labelText = if (isActive) "${station.label} • AKTIF" else station.label
    val measured = textMeasurer.measure(
        text = labelText,
        style = TextStyle(
            color = if (isActive) CrispWhite else CrispWhite.copy(alpha = 0.92f),
            fontSize = 9.5.sp,
            fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.Bold
        ),
        maxLines = 1,
        softWrap = false
    )
    val pillW = measured.size.width + 14f
    val pillH = measured.size.height + 6f
    val pillLeft = center.x - pillW * 0.5f
    val pillTop = center.y + deskHalfH + deskThickness + 4f * deskScale
    drawRoundRect(
        color = if (isActive) station.accent.copy(alpha = 0.28f) else ObsidianBg.copy(alpha = 0.88f),
        topLeft = Offset(pillLeft, pillTop),
        size = Size(pillW, pillH),
        cornerRadius = CornerRadius(7f, 7f)
    )
    drawRoundRect(
        color = if (isActive) station.secondaryAccent else station.accent.copy(alpha = 0.45f),
        topLeft = Offset(pillLeft, pillTop),
        size = Size(pillW, pillH),
        cornerRadius = CornerRadius(7f, 7f),
        style = Stroke(width = if (isActive) 1.4f else 0.9f)
    )
    drawText(
        textLayoutResult = measured,
        topLeft = Offset(pillLeft + 7f, pillTop + 3f)
    )
}

private fun DrawScope.drawStationPropIcon(
    station: OfficeStationSpec,
    deskTopCenter: Offset,
    scale: Float,
    isActive: Boolean,
    pulse: Float
) {
    val cx = deskTopCenter.x
    val cy = deskTopCenter.y

    when (station.id) {
        1 -> {
            // 01 RAKA • Konsep: Idea whiteboard + glowing lightbulb
            drawRoundRect(
                color = Color(0xFF0F172A),
                topLeft = Offset(cx - 17f * scale, cy - 16f * scale),
                size = Size(20f * scale, 14f * scale),
                cornerRadius = CornerRadius(2.5f * scale, 2.5f * scale)
            )
            drawRoundRect(
                color = station.secondaryAccent,
                topLeft = Offset(cx - 17f * scale, cy - 16f * scale),
                size = Size(20f * scale, 14f * scale),
                cornerRadius = CornerRadius(2.5f * scale, 2.5f * scale),
                style = Stroke(width = 1.2f * scale)
            )
            drawLine(
                color = Color(0xFF38BDF8),
                start = Offset(cx - 13f * scale, cy - 11f * scale),
                end = Offset(cx - 2f * scale, cy - 11f * scale),
                strokeWidth = 1.3f * scale
            )
            drawLine(
                color = Color(0xFFFBBF24),
                start = Offset(cx - 13f * scale, cy - 7f * scale),
                end = Offset(cx - 5f * scale, cy - 7f * scale),
                strokeWidth = 1.3f * scale
            )
            // Lightbulb
            val bulbCenter = Offset(cx + 12f * scale, cy - 10f * scale)
            val bulbGlow = if (isActive) 0.5f + pulse * 0.45f else 0.3f
            drawCircle(
                color = Color(0xFFFDE047).copy(alpha = bulbGlow),
                radius = 9f * scale,
                center = bulbCenter
            )
            drawCircle(
                color = Color(0xFFFACC15),
                radius = 4.8f * scale,
                center = bulbCenter
            )
            drawRect(
                color = CoolGray,
                topLeft = Offset(bulbCenter.x - 2f * scale, bulbCenter.y + 4.2f * scale),
                size = Size(4f * scale, 2.5f * scale)
            )
        }

        2 -> {
            // 02 NADIA • Tren: Chart monitor
            drawRoundRect(
                color = Color(0xFF0B1324),
                topLeft = Offset(cx - 14f * scale, cy - 17f * scale),
                size = Size(28f * scale, 16f * scale),
                cornerRadius = CornerRadius(3f * scale, 3f * scale)
            )
            drawRoundRect(
                color = station.secondaryAccent,
                topLeft = Offset(cx - 14f * scale, cy - 17f * scale),
                size = Size(28f * scale, 16f * scale),
                cornerRadius = CornerRadius(3f * scale, 3f * scale),
                style = Stroke(width = 1.3f * scale)
            )
            // Stand
            drawLine(
                color = CoolGray,
                start = Offset(cx, cy - 1f * scale),
                end = Offset(cx, cy + 3f * scale),
                strokeWidth = 2f * scale
            )
            // Ascending trend graph
            val graphPath = Path().apply {
                moveTo(cx - 10f * scale, cy - 5f * scale)
                lineTo(cx - 4f * scale, cy - 9f * scale)
                lineTo(cx + 1f * scale, cy - 7f * scale)
                lineTo(cx + 10f * scale, cy - 14f * scale)
            }
            drawPath(
                path = graphPath,
                color = Color(0xFF34D399),
                style = Stroke(width = 2f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
            drawCircle(color = Color(0xFF6EE7B7), radius = 2f * scale, center = Offset(cx + 10f * scale, cy - 14f * scale))
        }

        3 -> {
            // 03 DIMAS • Naskah: Laptop & Clapperboard
            // Laptop screen
            drawRoundRect(
                color = Color(0xFF0F172A),
                topLeft = Offset(cx - 17f * scale, cy - 14f * scale),
                size = Size(18f * scale, 11f * scale),
                cornerRadius = CornerRadius(2f * scale, 2f * scale)
            )
            drawRoundRect(
                color = station.secondaryAccent,
                topLeft = Offset(cx - 17f * scale, cy - 14f * scale),
                size = Size(18f * scale, 11f * scale),
                cornerRadius = CornerRadius(2f * scale, 2f * scale),
                style = Stroke(width = 1.2f * scale)
            )
            // Keyboard deck
            drawRect(
                color = Color(0xFF475569),
                topLeft = Offset(cx - 19f * scale, cy - 3f * scale),
                size = Size(22f * scale, 3.5f * scale)
            )
            // Clapperboard on the right side
            drawRoundRect(
                color = Color(0xFF1E293B),
                topLeft = Offset(cx + 5f * scale, cy - 10f * scale),
                size = Size(14f * scale, 11f * scale),
                cornerRadius = CornerRadius(1.5f * scale, 1.5f * scale)
            )
            drawLine(
                color = CrispWhite,
                start = Offset(cx + 5f * scale, cy - 11f * scale),
                end = Offset(cx + 19f * scale, cy - 14f * scale),
                strokeWidth = 2.6f * scale
            )
            drawLine(
                color = station.secondaryAccent,
                start = Offset(cx + 8f * scale, cy - 11.5f * scale),
                end = Offset(cx + 11f * scale, cy - 12.5f * scale),
                strokeWidth = 2.6f * scale
            )
        }

        4 -> {
            // 04 SINTA • Review: Script document & Checkmark badge
            drawRoundRect(
                color = Color(0xFFF8FAFC),
                topLeft = Offset(cx - 12f * scale, cy - 15f * scale),
                size = Size(18f * scale, 17f * scale),
                cornerRadius = CornerRadius(2.5f * scale, 2.5f * scale)
            )
            drawLine(
                color = Color(0xFF64748B),
                start = Offset(cx - 9f * scale, cy - 11f * scale),
                end = Offset(cx + 3f * scale, cy - 11f * scale),
                strokeWidth = 1.4f * scale
            )
            drawLine(
                color = Color(0xFF94A3B8),
                start = Offset(cx - 9f * scale, cy - 7f * scale),
                end = Offset(cx + 2f * scale, cy - 7f * scale),
                strokeWidth = 1.4f * scale
            )
            drawLine(
                color = Color(0xFF94A3B8),
                start = Offset(cx - 9f * scale, cy - 3f * scale),
                end = Offset(cx, cy - 3f * scale),
                strokeWidth = 1.4f * scale
            )
            // Checkmark badge
            val badgeCenter = Offset(cx + 10f * scale, cy - 8f * scale)
            drawCircle(color = StudioEmerald, radius = 6.5f * scale, center = badgeCenter)
            val checkPath = Path().apply {
                moveTo(badgeCenter.x - 3f * scale, badgeCenter.y)
                lineTo(badgeCenter.x - 0.5f * scale, badgeCenter.y + 2.5f * scale)
                lineTo(badgeCenter.x + 3.5f * scale, badgeCenter.y - 2.2f * scale)
            }
            drawPath(
                path = checkPath,
                color = CrispWhite,
                style = Stroke(width = 1.7f * scale, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        5 -> {
            // 05 BIMA • Produksi: Studio cinema camera + studio key light
            drawRoundRect(
                color = Color(0xFF0F172A),
                topLeft = Offset(cx - 15f * scale, cy - 12f * scale),
                size = Size(16f * scale, 11f * scale),
                cornerRadius = CornerRadius(2.5f * scale, 2.5f * scale)
            )
            drawRoundRect(
                color = station.secondaryAccent,
                topLeft = Offset(cx - 15f * scale, cy - 12f * scale),
                size = Size(16f * scale, 11f * scale),
                cornerRadius = CornerRadius(2.5f * scale, 2.5f * scale),
                style = Stroke(width = 1.2f * scale)
            )
            // Camera lens cone
            val lensPath = Path().apply {
                moveTo(cx + 1f * scale, cy - 9f * scale)
                lineTo(cx + 6f * scale, cy - 11f * scale)
                lineTo(cx + 6f * scale, cy - 2f * scale)
                lineTo(cx + 1f * scale, cy - 4f * scale)
                close()
            }
            drawPath(lensPath, color = Color(0xFF93C5FD))
            // Studio light stand & glowing head
            drawLine(
                color = CoolGray,
                start = Offset(cx + 14f * scale, cy + 1f * scale),
                end = Offset(cx + 14f * scale, cy - 12f * scale),
                strokeWidth = 1.8f * scale
            )
            val lightAlpha = if (isActive) 0.55f + pulse * 0.4f else 0.35f
            drawCircle(
                color = Color(0xFF60A5FA).copy(alpha = lightAlpha),
                radius = 7.5f * scale,
                center = Offset(cx + 14f * scale, cy - 13f * scale)
            )
            drawCircle(
                color = CrispWhite,
                radius = 3.5f * scale,
                center = Offset(cx + 14f * scale, cy - 13f * scale)
            )
        }

        else -> {
            // 06 TARA • Final: Render monitor + star badge
            drawRoundRect(
                color = Color(0xFF0F172A),
                topLeft = Offset(cx - 16f * scale, cy - 16f * scale),
                size = Size(24f * scale, 15f * scale),
                cornerRadius = CornerRadius(2.5f * scale, 2.5f * scale)
            )
            drawRoundRect(
                color = station.secondaryAccent,
                topLeft = Offset(cx - 16f * scale, cy - 16f * scale),
                size = Size(24f * scale, 15f * scale),
                cornerRadius = CornerRadius(2.5f * scale, 2.5f * scale),
                style = Stroke(width = 1.3f * scale)
            )
            // Render timeline progress bar inside monitor
            drawRect(
                color = Color(0xFF334155),
                topLeft = Offset(cx - 12f * scale, cy - 7f * scale),
                size = Size(16f * scale, 3f * scale)
            )
            drawRect(
                color = Color(0xFFF87171),
                topLeft = Offset(cx - 12f * scale, cy - 7f * scale),
                size = Size(12f * scale, 3f * scale)
            )
            // 5-point Star
            drawFivePointStar(
                center = Offset(cx + 12f * scale, cy - 11f * scale),
                outerRadius = 6.5f * scale,
                innerRadius = 2.8f * scale,
                color = Color(0xFFFBBF24)
            )
        }
    }
}

private fun DrawScope.drawFivePointStar(
    center: Offset,
    outerRadius: Float,
    innerRadius: Float,
    color: Color
) {
    val path = Path()
    for (i in 0 until 10) {
        val angle = (-PI / 2.0) + (i * PI / 5.0)
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val x = center.x + (cos(angle) * r).toFloat()
        val y = center.y + (sin(angle) * r).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path = path, color = color, style = Fill)
}

private fun DrawScope.drawOfficeCharacter(
    station: OfficeStationSpec,
    footAnchor: Offset,
    scale: Float,
    isWalking: Boolean,
    hasFolder: Boolean,
    isActive: Boolean,
    facingRight: Boolean,
    stridePhase: Float,
    typingPhase: Float,
    pulse: Float,
    textMeasurer: TextMeasurer
) {
    val dir = if (facingRight) 1f else -1f
    val legSwing = if (isWalking) sin(stridePhase) * 18f else 0f
    val armSwing = if (isWalking) -sin(stridePhase) * 20f else 0f
    val bobY = if (isWalking) {
        -abs(sin(stridePhase)) * 2.5f * scale
    } else {
        sin(typingPhase) * 1.1f * scale
    }
    val headNod = if (isWalking) 0f else sin(typingPhase * 0.5f) * 1.1f * scale
    val typingArmOffset = if (isWalking) 0f else sin(typingPhase * 2f) * 2.2f * scale

    // Ground shadow
    drawOval(
        color = Color.Black.copy(alpha = 0.45f),
        topLeft = Offset(footAnchor.x - 9f * scale, footAnchor.y - 2.5f * scale),
        size = Size(18f * scale, 5.5f * scale)
    )

    // Active aura ring under active employee
    if (isActive) {
        drawOval(
            color = station.secondaryAccent.copy(alpha = 0.5f + pulse * 0.35f),
            topLeft = Offset(footAnchor.x - 13f * scale, footAnchor.y - 4.5f * scale),
            size = Size(26f * scale, 9f * scale),
            style = Stroke(width = 1.6f * scale)
        )
    }

    val hipY = footAnchor.y - 12f * scale + bobY
    val shoulderY = hipY - 13f * scale
    val headCenter = Offset(footAnchor.x, shoulderY - 7.5f * scale + headNod)

    // Legs (seated bent or walking swinging)
    val pantsColor = Color(0xFF1E293B)
    val shoeColor = Color(0xFF0F172A)
    if (isWalking) {
        // Left leg
        rotate(degrees = legSwing, pivot = Offset(footAnchor.x - 2.5f * scale, hipY)) {
            drawLine(
                color = pantsColor,
                start = Offset(footAnchor.x - 2.5f * scale, hipY),
                end = Offset(footAnchor.x - 2.5f * scale, footAnchor.y - 1f * scale),
                strokeWidth = 3.8f * scale,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = shoeColor,
                radius = 2.2f * scale,
                center = Offset(footAnchor.x - 2.5f * scale, footAnchor.y - 0.5f * scale)
            )
        }
        // Right leg
        rotate(degrees = -legSwing, pivot = Offset(footAnchor.x + 2.5f * scale, hipY)) {
            drawLine(
                color = Color(0xFF334155),
                start = Offset(footAnchor.x + 2.5f * scale, hipY),
                end = Offset(footAnchor.x + 2.5f * scale, footAnchor.y - 1f * scale),
                strokeWidth = 3.8f * scale,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = shoeColor,
                radius = 2.2f * scale,
                center = Offset(footAnchor.x + 2.5f * scale, footAnchor.y - 0.5f * scale)
            )
        }
    } else {
        // Seated bent legs toward desk
        drawLine(
            color = pantsColor,
            start = Offset(footAnchor.x - 2f * scale, hipY),
            end = Offset(footAnchor.x + dir * 7f * scale, hipY + 4f * scale),
            strokeWidth = 3.8f * scale,
            cap = StrokeCap.Round
        )
        drawLine(
            color = Color(0xFF334155),
            start = Offset(footAnchor.x + dir * 7f * scale, hipY + 4f * scale),
            end = Offset(footAnchor.x + dir * 7f * scale, footAnchor.y - 0.5f * scale),
            strokeWidth = 3.5f * scale,
            cap = StrokeCap.Round
        )
    }

    // Back Arm
    val backShoulder = Offset(footAnchor.x - dir * 4.5f * scale, shoulderY + 1.5f * scale)
    if (isWalking) {
        rotate(degrees = armSwing, pivot = backShoulder) {
            drawLine(
                color = station.shirtColor.copy(alpha = 0.85f),
                start = backShoulder,
                end = Offset(backShoulder.x, backShoulder.y + 10.5f * scale),
                strokeWidth = 3.2f * scale,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = station.skinTone,
                radius = 1.9f * scale,
                center = Offset(backShoulder.x, backShoulder.y + 11f * scale)
            )
        }
    }

    // Torso / Jacket
    drawRoundRect(
        color = station.shirtColor,
        topLeft = Offset(footAnchor.x - 6.2f * scale, shoulderY),
        size = Size(12.4f * scale, 13.5f * scale),
        cornerRadius = CornerRadius(4f * scale, 4f * scale)
    )
    drawRoundRect(
        color = station.secondaryAccent.copy(alpha = 0.5f),
        topLeft = Offset(footAnchor.x - 6.2f * scale, shoulderY),
        size = Size(12.4f * scale, 13.5f * scale),
        cornerRadius = CornerRadius(4f * scale, 4f * scale),
        style = Stroke(width = 0.9f * scale)
    )

    // Head
    drawCircle(
        color = station.skinTone,
        radius = 6f * scale,
        center = headCenter
    )

    // Hairstyles (6 distinct looks)
    drawCharacterHairAndDetails(
        hairStyle = station.hairStyle,
        hairColor = station.hairColor,
        headCenter = headCenter,
        dir = dir,
        scale = scale
    )

    // Front Arm (+ optional carried file folder when walking in corridor)
    val frontShoulder = Offset(footAnchor.x + dir * 4.5f * scale, shoulderY + 2f * scale)
    if (isWalking) {
        if (hasFolder) {
            // Arm bent forward holding a bright folder map berkas
            val elbow = Offset(frontShoulder.x + dir * 3f * scale, frontShoulder.y + 5.5f * scale)
            val hand = Offset(elbow.x + dir * 4.5f * scale, elbow.y - 1f * scale + sin(stridePhase) * 1.2f * scale)
            drawLine(
                color = station.shirtColor,
                start = frontShoulder,
                end = elbow,
                strokeWidth = 3.3f * scale,
                cap = StrokeCap.Round
            )
            drawLine(
                color = station.skinTone,
                start = elbow,
                end = hand,
                strokeWidth = 3f * scale,
                cap = StrokeCap.Round
            )
            // Carried file folder (map berkas)
            drawRoundRect(
                color = Color(0xFFFBBF24),
                topLeft = Offset(hand.x - 3f * scale, hand.y - 5.5f * scale),
                size = Size(7.5f * scale, 9.5f * scale),
                cornerRadius = CornerRadius(1.5f * scale, 1.5f * scale)
            )
            drawRect(
                color = CrispWhite,
                topLeft = Offset(hand.x - 1.5f * scale, hand.y - 4f * scale),
                size = Size(4.5f * scale, 1.5f * scale)
            )
        } else {
            rotate(degrees = -armSwing, pivot = frontShoulder) {
                drawLine(
                    color = station.shirtColor,
                    start = frontShoulder,
                    end = Offset(frontShoulder.x, frontShoulder.y + 10.5f * scale),
                    strokeWidth = 3.3f * scale,
                    cap = StrokeCap.Round
                )
                drawCircle(
                    color = station.skinTone,
                    radius = 1.9f * scale,
                    center = Offset(frontShoulder.x, frontShoulder.y + 11f * scale)
                )
            }
        }
    } else {
        // Typing arms reaching toward desk
        val handPos = Offset(frontShoulder.x + dir * 8.5f * scale, frontShoulder.y + 4.5f * scale + typingArmOffset)
        drawLine(
            color = station.shirtColor,
            start = frontShoulder,
            end = Offset(frontShoulder.x + dir * 4.5f * scale, frontShoulder.y + 4.5f * scale),
            strokeWidth = 3.2f * scale,
            cap = StrokeCap.Round
        )
        drawLine(
            color = station.skinTone,
            start = Offset(frontShoulder.x + dir * 4.5f * scale, frontShoulder.y + 4.5f * scale),
            end = handPos,
            strokeWidth = 2.8f * scale,
            cap = StrokeCap.Round
        )
    }

    // Floating character name tag above head for walkers & active worker
    if (isWalking || isActive) {
        val tagText = if (isActive) "${station.employeeName} ★" else station.employeeName
        val tagMeasure = textMeasurer.measure(
            text = tagText,
            style = TextStyle(
                color = CrispWhite,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1,
            softWrap = false
        )
        val tw = tagMeasure.size.width + 8f
        val th = tagMeasure.size.height + 3f
        val tx = headCenter.x - tw * 0.5f
        val ty = headCenter.y - 12f * scale - th
        drawRoundRect(
            color = if (isActive) station.accent.copy(alpha = 0.9f) else SlateNavy.copy(alpha = 0.9f),
            topLeft = Offset(tx, ty),
            size = Size(tw, th),
            cornerRadius = CornerRadius(5f, 5f)
        )
        drawText(
            textLayoutResult = tagMeasure,
            topLeft = Offset(tx + 4f, ty + 1.5f)
        )
    }
}

private fun DrawScope.drawCharacterHairAndDetails(
    hairStyle: HairStyle,
    hairColor: Color,
    headCenter: Offset,
    dir: Float,
    scale: Float
) {
    // Simple eyes
    drawCircle(
        color = Color(0xFF0F172A),
        radius = 0.9f * scale,
        center = Offset(headCenter.x + dir * 2.2f * scale, headCenter.y - 0.3f * scale)
    )

    when (hairStyle) {
        HairStyle.SPIKY -> {
            val hair = Path().apply {
                moveTo(headCenter.x - 6f * scale, headCenter.y - 1.5f * scale)
                lineTo(headCenter.x - 4f * scale, headCenter.y - 7.5f * scale)
                lineTo(headCenter.x - 0.5f * scale, headCenter.y - 6f * scale)
                lineTo(headCenter.x + 2.5f * scale, headCenter.y - 8.2f * scale)
                lineTo(headCenter.x + 6f * scale, headCenter.y - 2.5f * scale)
                close()
            }
            drawPath(hair, color = hairColor)
        }

        HairStyle.PONYTAIL -> {
            drawArc(
                color = hairColor,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(headCenter.x - 6.3f * scale, headCenter.y - 6.8f * scale),
                size = Size(12.6f * scale, 8.5f * scale)
            )
            // Back ponytail
            drawOval(
                color = hairColor,
                topLeft = Offset(headCenter.x - dir * 8.5f * scale - 2.5f * scale, headCenter.y - 3f * scale),
                size = Size(5f * scale, 9f * scale)
            )
        }

        HairStyle.CURLY_GLASSES -> {
            drawCircle(color = hairColor, radius = 4f * scale, center = Offset(headCenter.x - 3f * scale, headCenter.y - 5.2f * scale))
            drawCircle(color = hairColor, radius = 4.2f * scale, center = Offset(headCenter.x + 0.5f * scale, headCenter.y - 6f * scale))
            drawCircle(color = hairColor, radius = 3.6f * scale, center = Offset(headCenter.x + 3.8f * scale, headCenter.y - 4.8f * scale))
            // Stylish studio glasses
            drawRect(
                color = Color(0xFF38BDF8),
                topLeft = Offset(headCenter.x + dir * 0.5f * scale, headCenter.y - 1.5f * scale),
                size = Size(3.6f * scale, 2.3f * scale),
                style = Stroke(width = 0.8f * scale)
            )
        }

        HairStyle.BOB_CUT -> {
            drawArc(
                color = hairColor,
                startAngle = 165f,
                sweepAngle = 210f,
                useCenter = true,
                topLeft = Offset(headCenter.x - 6.8f * scale, headCenter.y - 6.8f * scale),
                size = Size(13.6f * scale, 11.5f * scale)
            )
        }

        HairStyle.CREW_FADE -> {
            drawRoundRect(
                color = hairColor,
                topLeft = Offset(headCenter.x - 5.5f * scale, headCenter.y - 6.8f * scale),
                size = Size(11f * scale, 4f * scale),
                cornerRadius = CornerRadius(2.5f * scale, 2.5f * scale)
            )
        }

        HairStyle.HIGH_BUN -> {
            drawArc(
                color = hairColor,
                startAngle = 180f,
                sweepAngle = 180f,
                useCenter = true,
                topLeft = Offset(headCenter.x - 6.2f * scale, headCenter.y - 6.6f * scale),
                size = Size(12.4f * scale, 8f * scale)
            )
            // Top hair bun
            drawCircle(
                color = hairColor,
                radius = 3.3f * scale,
                center = Offset(headCenter.x - dir * 1f * scale, headCenter.y - 8.2f * scale)
            )
        }
    }
}
