package com.rivocamera.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rivocamera.app.R
import com.rivocamera.app.data.GridType
import com.rivocamera.app.data.HistogramData
import com.rivocamera.app.data.ZoomTier
import com.rivocamera.app.ui.theme.RivoColors
import com.rivocamera.app.ui.theme.rivoGlassSurface
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

@Composable
fun RivoLogoGlow(
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val infiniteTransition = rememberInfiniteTransition(label = "rivo_glow")
    val pulse by infiniteTransition.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val sweep by infiniteTransition.animateFloat(
        initialValue = -0.5f,
        targetValue = 1.5f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep"
    )

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(if (compact) 46.dp else 112.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val radius = size.minDimension / 2f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            RivoColors.NeonViolet.copy(alpha = 0.50f * pulse),
                            RivoColors.DeepPurple.copy(alpha = 0.25f * pulse),
                            Color.Transparent
                        )
                    ),
                    radius = radius * 1.25f
                )
                drawCircle(
                    brush = Brush.sweepGradient(
                        colors = listOf(
                            RivoColors.NeonViolet,
                            RivoColors.LavenderGlow,
                            RivoColors.RoyalPurple,
                            RivoColors.NeonViolet
                        )
                    ),
                    radius = radius * 0.72f,
                    style = Stroke(width = if (compact) 3f else 6f)
                )
                drawCircle(
                    color = RivoColors.Obsidian,
                    radius = radius * 0.56f
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            RivoColors.LavenderGlow,
                            RivoColors.ElectricPurple,
                            Color.Transparent
                        )
                    ),
                    radius = radius * 0.26f * pulse
                )
            }
        }
        if (!compact) {
            Spacer(modifier = Modifier.height(18.dp))
            Text(
                text = "RIVO CAMERA",
                fontSize = 28.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 6.sp,
                color = RivoColors.TextPrimary,
                modifier = Modifier.alpha(0.85f + 0.15f * pulse)
            )
            Spacer(modifier = Modifier.height(6.dp))
            Box(
                modifier = Modifier
                    .width(160.dp)
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            0f to Color.Transparent,
                            sweep.coerceIn(0f, 1f) to RivoColors.LavenderGlow,
                            1f to Color.Transparent
                        )
                    )
            )
        }
    }
}

@Composable
fun PurpleLoadingSpinner(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp
) {
    val infinite = rememberInfiniteTransition(label = "spinner")
    val angle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = LinearEasing)
        ),
        label = "angle"
    )
    Canvas(modifier = modifier.size(size)) {
        drawArc(
            brush = Brush.sweepGradient(
                listOf(
                    Color.Transparent,
                    RivoColors.ElectricPurple,
                    RivoColors.LavenderGlow
                )
            ),
            startAngle = angle,
            sweepAngle = 270f,
            useCenter = false,
            style = Stroke(width = 6f, cap = StrokeCap.Round)
        )
    }
}

@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    tint: Color = RivoColors.TextPrimary,
    active: Boolean = false,
    enabled: Boolean = true,
    hapticsEnabled: Boolean = true,
    glassIntensity: Float = 0.85f
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
        label = "btn_scale"
    )

    Box(
        modifier = modifier
            .size(size)
            .scale(scale)
            .alpha(if (enabled) 1f else 0.38f)
            .rivoGlassSurface(
                shape = CircleShape,
                intensity = glassIntensity,
                highlighted = active
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled
            ) {
                if (hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) RivoColors.LavenderGlow else tint,
            modifier = Modifier.size(size * 0.48f)
        )
    }
}

@Composable
fun GridOverlay(
    gridType: GridType,
    modifier: Modifier = Modifier
) {
    if (gridType == GridType.OFF) return
    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val lineColor = Color.White.copy(alpha = 0.28f)
        val stroke = 1.5f

        when (gridType) {
            GridType.THIRDS -> {
                for (i in 1..2) {
                    val x = w * i / 3f
                    val y = h * i / 3f
                    drawLine(lineColor, Offset(x, 0f), Offset(x, h), stroke)
                    drawLine(lineColor, Offset(0f, y), Offset(w, y), stroke)
                }
            }
            GridType.GOLDEN -> {
                val g1 = 0.382f
                val g2 = 0.618f
                drawLine(lineColor, Offset(w * g1, 0f), Offset(w * g1, h), stroke)
                drawLine(lineColor, Offset(w * g2, 0f), Offset(w * g2, h), stroke)
                drawLine(lineColor, Offset(0f, h * g1), Offset(w, h * g1), stroke)
                drawLine(lineColor, Offset(0f, h * g2), Offset(w, h * g2), stroke)
            }
            GridType.CROSSHAIR -> {
                val cx = w / 2f
                val cy = h / 2f
                drawLine(lineColor, Offset(cx - 32f, cy), Offset(cx + 32f, cy), stroke * 1.4f)
                drawLine(lineColor, Offset(cx, cy - 32f), Offset(cx, cy + 32f), stroke * 1.4f)
            }
            GridType.OFF -> Unit
        }
    }
}

@Composable
fun HorizonLevelerOverlay(
    degrees: Float,
    modifier: Modifier = Modifier
) {
    val isLevel = abs(degrees) < 1.5f
    val color = if (isLevel) RivoColors.NeonViolet else Color.White.copy(alpha = 0.55f)
    Canvas(modifier = modifier.size(140.dp, 24.dp)) {
        val cy = size.height / 2f
        val cx = size.width / 2f
        val rad = Math.toRadians(degrees.toDouble().coerceIn(-35.0, 35.0))
        val halfLen = 44f
        val dx = (kotlin.math.cos(rad) * halfLen).toFloat()
        val dy = (kotlin.math.sin(rad) * halfLen).toFloat()

        // Reference ticks
        drawLine(Color.White.copy(alpha = 0.3f), Offset(cx - 60f, cy), Offset(cx - 48f, cy), 2f)
        drawLine(Color.White.copy(alpha = 0.3f), Offset(cx + 48f, cy), Offset(cx + 60f, cy), 2f)
        // Tilt line
        drawLine(
            color = color,
            start = Offset(cx - dx, cy - dy),
            end = Offset(cx + dx, cy + dy),
            strokeWidth = if (isLevel) 4f else 2.5f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun HistogramView(
    data: HistogramData,
    modifier: Modifier = Modifier,
    glassIntensity: Float = 0.85f
) {
    Box(
        modifier = modifier
            .size(width = 128.dp, height = 62.dp)
            .rivoGlassSurface(shape = RoundedCornerShape(12.dp), intensity = glassIntensity)
            .padding(6.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            fun drawChannel(values: FloatArray, color: Color) {
                if (values.isEmpty()) return
                val path = Path().apply {
                    moveTo(0f, h)
                    values.forEachIndexed { i, v ->
                        val x = (i.toFloat() / (values.size - 1)) * w
                        val y = h - (v.coerceIn(0f, 1f) * h)
                        lineTo(x, y)
                    }
                    lineTo(w, h)
                    close()
                }
                drawPath(path, color = color)
            }
            drawChannel(data.red, Color(0x55EF4444))
            drawChannel(data.green, Color(0x5522C55E))
            drawChannel(data.blue, Color(0x553B82F6))
            drawChannel(data.luma, Color(0x66E9D5FF))
        }
    }
}

@Composable
fun FocusRing(
    position: Offset?,
    visible: Boolean
) {
    AnimatedVisibility(
        visible = visible && position != null,
        enter = fadeIn(tween(150)) + scaleIn(initialScale = 1.35f, animationSpec = tween(220)),
        exit = fadeOut(tween(300)) + scaleOut(targetScale = 0.85f)
    ) {
        position?.let { pos ->
            Box(
                modifier = Modifier
                    .offset { IntOffset((pos.x - 36.dp.toPx()).roundToInt(), (pos.y - 36.dp.toPx()).roundToInt()) }
                    .size(72.dp)
                    .border(1.8.dp, RivoColors.LavenderGlow, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .background(RivoColors.NeonViolet, CircleShape)
                )
            }
        }
    }
}

@Composable
fun ZoomRulerBar(
    currentZoom: Float,
    minZoom: Float,
    maxOpticalZoom: Float,
    maxHardwareZoom: Float,
    onZoomChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    glassIntensity: Float = 0.85f
) {
    val tier = when {
        currentZoom <= maxOpticalZoom + 0.05f -> ZoomTier.OPTICAL
        currentZoom <= maxHardwareZoom + 0.05f -> ZoomTier.HYBRID
        else -> ZoomTier.DIGITAL
    }
    val tierLabel = when (tier) {
        ZoomTier.OPTICAL -> stringResource(R.string.zoom_optical)
        ZoomTier.HYBRID -> stringResource(R.string.zoom_hybrid)
        ZoomTier.DIGITAL -> stringResource(R.string.zoom_digital)
    }

    // Logarithmic slider 0..1 mapped to minZoom..100x so 0.5x-10x is smooth and precise
    val sliderPos = remember(currentZoom, minZoom) {
        val safeMin = minZoom.coerceAtLeast(0.5f)
        val ratio = (currentZoom.coerceIn(safeMin, 100f) / safeMin)
        (ln(ratio) / ln(100f / safeMin)).coerceIn(0f, 1f)
    }

    Column(
        modifier = modifier
            .rivoGlassSurface(shape = RoundedCornerShape(20.dp), intensity = glassIntensity)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (currentZoom >= 10f) "${currentZoom.roundToInt()}x" else String.format("%.1fx", currentZoom),
                color = RivoColors.LavenderGlow,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(
                        when (tier) {
                            ZoomTier.OPTICAL -> RivoColors.RoyalPurple.copy(alpha = 0.7f)
                            ZoomTier.HYBRID -> RivoColors.ElectricPurple.copy(alpha = 0.5f)
                            ZoomTier.DIGITAL -> RivoColors.WarningAmber.copy(alpha = 0.3f)
                        }
                    )
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = tierLabel,
                    color = RivoColors.TextPrimary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Slider(
            value = sliderPos,
            onValueChange = { pos ->
                val safeMin = minZoom.coerceAtLeast(0.5f)
                val zoom = safeMin * (100f / safeMin).pow(pos)
                onZoomChange(zoom.coerceIn(safeMin, 100f))
            },
            colors = SliderDefaults.colors(
                thumbColor = RivoColors.LavenderGlow,
                activeTrackColor = RivoColors.NeonViolet,
                inactiveTrackColor = Color.White.copy(alpha = 0.2f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
        )

        // Quick jump chips
        val presets = buildList {
            if (minZoom <= 0.65f) add(0.5f)
            add(1f)
            add(2f)
            add(5f)
            add(10f)
            add(50f)
            add(100f)
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            presets.forEach { preset ->
                val selected = abs(currentZoom - preset) < (if (preset >= 10f) 1.5f else 0.25f)
                Text(
                    text = if (preset < 1f) "${preset}x" else "${preset.toInt()}x",
                    color = if (selected) RivoColors.LavenderGlow else RivoColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) RivoColors.RoyalPurple.copy(alpha = 0.6f) else Color.Transparent)
                        .clickable { onZoomChange(preset.coerceAtLeast(minZoom)) }
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                )
            }
        }
    }
}
