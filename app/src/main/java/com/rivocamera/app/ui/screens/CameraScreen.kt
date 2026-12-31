package com.rivocamera.app.ui.screens

import android.content.res.Configuration
import android.widget.Toast
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FlashAuto
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GridOn
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import com.rivocamera.app.R
import com.rivocamera.app.camera.CameraController
import com.rivocamera.app.data.FlashMode
import com.rivocamera.app.data.GridType
import com.rivocamera.app.data.HardwareCapabilities
import com.rivocamera.app.data.MediaItem
import com.rivocamera.app.data.ProSettings
import com.rivocamera.app.data.ShootingMode
import com.rivocamera.app.data.UserSettings
import com.rivocamera.app.data.WhiteBalanceMode
import com.rivocamera.app.gallery.MediaRepository
import com.rivocamera.app.ui.components.FocusRing
import com.rivocamera.app.ui.components.GlassIconButton
import com.rivocamera.app.ui.components.GridOverlay
import com.rivocamera.app.ui.components.HistogramView
import com.rivocamera.app.ui.components.HorizonLevelerOverlay
import com.rivocamera.app.ui.components.PurpleLoadingSpinner
import com.rivocamera.app.ui.components.RivoLogoGlow
import com.rivocamera.app.ui.components.ZoomRulerBar
import com.rivocamera.app.ui.theme.RivoColors
import com.rivocamera.app.ui.theme.rivoGlassSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CameraScreen(
    controller: CameraController,
    settings: UserSettings,
    hasAudioPermission: Boolean,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit,
    onCycleGrid: (GridType) -> Unit,
    onToggleHistogram: (Boolean) -> Unit,
    onUpdateFps: (Int) -> Unit,
    onUpdatePhotoRes: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    val capabilities by controller.capabilities.collectAsState()
    val histogram by controller.histogram.collectAsState()
    val horizonDeg by controller.horizonDegrees.collectAsState()
    val gyroOffset by controller.gyroStabilityOffset.collectAsState()
    val isRecording by controller.isRecording.collectAsState()
    val isPaused by controller.isRecordingPaused.collectAsState()
    val recDurationMs by controller.recordingDurationMs.collectAsState()
    val isPanoramaActive by controller.isPanoramaActive.collectAsState()
    val panoramaCount by controller.panoramaFramesCount.collectAsState()
    val isTimeLapseActive by controller.isTimeLapseActive.collectAsState()
    val timeLapseCount by controller.timeLapseFrameCount.collectAsState()

    var currentMode by remember { mutableStateOf(ShootingMode.PHOTO) }
    var isFrontCamera by remember { mutableStateOf(false) }
    var flashMode by remember { mutableStateOf(FlashMode.OFF) }
    var proSettings by remember { mutableStateOf(ProSettings(targetFps = settings.targetFps)) }
    var showProPanel by remember { mutableStateOf(false) }
    var showZoomBar by remember { mutableStateOf(true) }

    var currentZoom by remember { mutableFloatStateOf(1.0f) }
    var digitalExtraScale by remember { mutableFloatStateOf(1.0f) }
    var focusPoint by remember { mutableStateOf<Offset?>(null) }
    var showFocusRing by remember { mutableStateOf(false) }
    var shutterFlashAlpha by remember { mutableFloatStateOf(0f) }
    var isStitchingPano by remember { mutableStateOf(false) }
    var cameraFlipRotation by remember { mutableFloatStateOf(0f) }

    val mediaRepo = remember(context) { MediaRepository(context) }
    var latestMedia by remember { mutableStateOf<MediaItem?>(null) }

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    LaunchedEffect(Unit) {
        controller.startSensors()
        latestMedia = mediaRepo.getLatestMediaItem()
    }
    DisposableEffect(Unit) {
        onDispose { controller.stopSensors() }
    }

    // Rebind camera when mode, lens, or key settings change
    LaunchedEffect(
        currentMode,
        isFrontCamera,
        settings.photoResolution,
        settings.videoQuality,
        settings.targetFps,
        settings.showHistogram
    ) {
        controller.bindCamera(
            lifecycleOwner = lifecycleOwner,
            previewView = previewView,
            mode = currentMode,
            isFront = isFrontCamera,
            settings = settings,
            proSettings = proSettings,
            flashMode = flashMode,
            onError = { err ->
                Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
            }
        )
    }

    // Auto-hide focus ring
    LaunchedEffect(focusPoint) {
        if (focusPoint != null) {
            showFocusRing = true
            delay(1800L)
            showFocusRing = false
        }
    }

    // Shutter flash decay
    val animatedFlashAlpha by animateFloatAsState(
        targetValue = shutterFlashAlpha,
        animationSpec = tween(140),
        label = "flash_overlay"
    )
    LaunchedEffect(shutterFlashAlpha) {
        if (shutterFlashAlpha > 0f) {
            delay(90L)
            shutterFlashAlpha = 0f
        }
    }

    fun applyZoom(newZoom: Float) {
        val clamped = newZoom.coerceIn(capabilities.minHardwareZoom, 100f)
        currentZoom = clamped
        digitalExtraScale = controller.setZoom(clamped)
    }

    fun triggerCaptureAction() {
        if (settings.hapticFeedback) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        when {
            currentMode == ShootingMode.TIME_LAPSE -> {
                controller.toggleTimeLapse(
                    settings = settings,
                    onFrameSaved = { scope.launch { latestMedia = mediaRepo.getLatestMediaItem() } },
                    onError = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                )
            }
            currentMode == ShootingMode.PANORAMA -> {
                controller.startOrFinishPanorama(
                    settings = settings,
                    onStitching = { isStitchingPano = true },
                    onSaved = {
                        isStitchingPano = false
                        scope.launch { latestMedia = mediaRepo.getLatestMediaItem() }
                        Toast.makeText(
                            context,
                            context.getString(R.string.capture_saved, settings.saveLocation.displayName),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onError = {
                        isStitchingPano = false
                        Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
                    }
                )
            }
            currentMode.isVideoMode -> {
                controller.startOrStopVideoRecording(
                    settings = settings,
                    hasAudioPermission = hasAudioPermission,
                    onSaved = {
                        scope.launch { latestMedia = mediaRepo.getLatestMediaItem() }
                        Toast.makeText(
                            context,
                            context.getString(R.string.capture_saved, settings.saveLocation.displayName),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onError = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                )
            }
            else -> {
                shutterFlashAlpha = 0.72f
                controller.capturePhoto(
                    mode = currentMode,
                    settings = settings,
                    onSuccess = {
                        scope.launch { latestMedia = mediaRepo.getLatestMediaItem() }
                    },
                    onError = {
                        Toast.makeText(
                            context,
                            context.getString(R.string.capture_error, it),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                )
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RivoColors.DeepBlack)
    ) {
        // Live Camera Preview with Pinch-to-Zoom, Tap-to-Focus, and Gyro-Damped 100x Digital Stabilization
        AndroidView(
            factory = { previewView },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = digitalExtraScale
                    scaleY = digitalExtraScale
                    if (digitalExtraScale > 1.05f) {
                        translationX = gyroOffset.first
                        translationY = gyroOffset.second
                    }
                }
                .pointerInput(Unit) {
                    detectTransformGestures { _, _, zoom, _ ->
                        if (zoom != 1f) {
                            applyZoom(currentZoom * zoom)
                        }
                    }
                }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        focusPoint = offset
                        controller.tapToFocus(previewView, offset.x, offset.y)
                    }
                }
        )

        // Grid Overlay
        GridOverlay(gridType = settings.gridType)

        // Focus Reticle
        FocusRing(position = focusPoint, visible = showFocusRing)

        // Horizon Leveler
        if (settings.showLeveler) {
            HorizonLevelerOverlay(
                degrees = horizonDeg,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        // Shutter Flash Overlay
        if (animatedFlashAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = animatedFlashAlpha))
            )
        }

        // Top / Side Status & Controls
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
        ) {
            // Top Bar (Portrait) or Left/Right arrangement in Landscape
            TopUtilityBar(
                isLandscape = isLandscape,
                flashMode = flashMode,
                hasFlash = capabilities.hasFlash,
                isProMode = currentMode == ShootingMode.PRO,
                showProPanel = showProPanel,
                settings = settings,
                isRecording = isRecording,
                recDurationMs = recDurationMs,
                isTimeLapseActive = isTimeLapseActive,
                timeLapseCount = timeLapseCount,
                isPanoramaActive = isPanoramaActive,
                panoramaCount = panoramaCount,
                digitalExtraScale = digitalExtraScale,
                capabilities = capabilities,
                currentMode = currentMode,
                onCycleFlash = {
                    if (!capabilities.hasFlash) {
                        Toast.makeText(context, context.getString(R.string.flash_unavailable), Toast.LENGTH_SHORT).show()
                    } else {
                        flashMode = when (flashMode) {
                            FlashMode.OFF -> FlashMode.AUTO
                            FlashMode.AUTO -> FlashMode.ON
                            FlashMode.ON -> FlashMode.TORCH
                            FlashMode.TORCH -> FlashMode.OFF
                        }
                        controller.setFlashMode(flashMode)
                    }
                },
                onToggleProPanel = { showProPanel = !showProPanel },
                onOpenSettings = onOpenSettings,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            )

            // Live Histogram when enabled
            if (settings.showHistogram) {
                HistogramView(
                    data = histogram,
                    glassIntensity = settings.glassBlurIntensity,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 70.dp, end = 14.dp)
                )
            }

            // Bottom Control Dock (adapts cleanly for Portrait & Landscape)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Panorama Action Strip
                if (currentMode == ShootingMode.PANORAMA) {
                    Row(
                        modifier = Modifier
                            .rivoGlassSurface(shape = CircleShape, intensity = settings.glassBlurIntensity)
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = if (isPanoramaActive) {
                                stringResource(R.string.panorama_captured, panoramaCount, 6)
                            } else {
                                stringResource(R.string.panorama_hint)
                            },
                            color = RivoColors.TextPrimary,
                            fontSize = 12.sp
                        )
                        if (isPanoramaActive) {
                            GlassIconButton(
                                icon = Icons.Rounded.Check,
                                contentDescription = "Add Frame",
                                onClick = {
                                    controller.capturePanoramaFrame {
                                        Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                size = 34.dp,
                                active = true
                            )
                        }
                    }
                }

                // Pro Mode Collapsible Panel
                AnimatedVisibility(
                    visible = currentMode == ShootingMode.PRO && showProPanel,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically()
                ) {
                    ProControlPanel(
                        capabilities = capabilities,
                        proSettings = proSettings,
                        settings = settings,
                        onProChange = { updated ->
                            proSettings = updated
                            controller.applyProControls(updated)
                        },
                        onCycleGrid = onCycleGrid,
                        onToggleHistogram = onToggleHistogram,
                        onUpdateFps = { fps ->
                            proSettings = proSettings.copy(targetFps = fps)
                            onUpdateFps(fps)
                        },
                        onUpdatePhotoRes = onUpdatePhotoRes
                    )
                }

                // 0.5x - 100x Zoom Ruler Bar
                AnimatedVisibility(visible = showZoomBar) {
                    ZoomRulerBar(
                        currentZoom = currentZoom,
                        minZoom = capabilities.minHardwareZoom,
                        maxOpticalZoom = capabilities.maxOpticalZoom,
                        maxHardwareZoom = capabilities.maxHardwareZoom,
                        onZoomChange = { applyZoom(it) },
                        glassIntensity = settings.glassBlurIntensity,
                        modifier = Modifier.fillMaxWidth(if (isLandscape) 0.58f else 0.96f)
                    )
                }

                // Shooting Modes Carousel
                ModeSelectorRow(
                    currentMode = currentMode,
                    glassIntensity = settings.glassBlurIntensity,
                    onModeSelected = { newMode ->
                        if (!isRecording && !isTimeLapseActive) {
                            if (settings.hapticFeedback) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            currentMode = newMode
                            showProPanel = (newMode == ShootingMode.PRO)
                        }
                    }
                )

                // Primary Shutter Row: Gallery | Pause (if rec) | Shutter | Switch Camera
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Gallery Thumbnail Button
                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.5.dp, RivoColors.GlassBorder, RoundedCornerShape(14.dp))
                            .background(RivoColors.Obsidian)
                            .clickable { onOpenGallery() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (latestMedia != null) {
                            AsyncImage(
                                model = latestMedia?.uri,
                                contentDescription = stringResource(R.string.open_gallery),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = stringResource(R.string.open_gallery),
                                tint = RivoColors.LavenderGlow
                            )
                        }
                    }

                    // Pause / Resume Video when recording
                    if (isRecording) {
                        GlassIconButton(
                            icon = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                            contentDescription = "Pause/Resume",
                            onClick = { controller.togglePauseVideo() },
                            size = 46.dp,
                            active = isPaused,
                            glassIntensity = settings.glassBlurIntensity
                        )
                    } else {
                        // Zoom bar toggle pill
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .rivoGlassSurface(shape = CircleShape, intensity = settings.glassBlurIntensity)
                                .clickable { showZoomBar = !showZoomBar }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (currentZoom >= 10f) "${currentZoom.roundToInt()}x" else String.format("%.1fx", currentZoom),
                                color = RivoColors.LavenderGlow,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    // Animated Circular Shutter / Video Record Button
                    ShutterButton(
                        isVideoMode = currentMode.isVideoMode,
                        isRecording = isRecording || isTimeLapseActive || isPanoramaActive,
                        onClick = { triggerCaptureAction() }
                    )

                    Spacer(modifier = Modifier.width(6.dp))

                    // Switch Front / Back Camera with 180° flip animation
                    val flipAngle by animateFloatAsState(
                        targetValue = cameraFlipRotation,
                        animationSpec = spring(dampingRatio = 0.65f, stiffness = 350f),
                        label = "cam_flip"
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.Cameraswitch,
                        contentDescription = stringResource(R.string.switch_camera),
                        onClick = {
                            if (!isRecording && !isTimeLapseActive) {
                                cameraFlipRotation += 180f
                                isFrontCamera = !isFrontCamera
                            }
                        },
                        enabled = !isRecording,
                        size = 50.dp,
                        glassIntensity = settings.glassBlurIntensity,
                        modifier = Modifier.rotate(flipAngle)
                    )
                }
            }
        }

        // Panorama Stitching Loading Overlay
        if (isStitchingPano) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.65f)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PurpleLoadingSpinner(size = 54.dp)
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.panorama_stitching),
                        color = RivoColors.LavenderGlow,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun TopUtilityBar(
    isLandscape: Boolean,
    flashMode: FlashMode,
    hasFlash: Boolean,
    isProMode: Boolean,
    showProPanel: Boolean,
    settings: UserSettings,
    isRecording: Boolean,
    recDurationMs: Long,
    isTimeLapseActive: Boolean,
    timeLapseCount: Int,
    isPanoramaActive: Boolean,
    panoramaCount: Int,
    digitalExtraScale: Float,
    capabilities: HardwareCapabilities,
    currentMode: ShootingMode,
    onCycleFlash: () -> Unit,
    onToggleProPanel: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .rivoGlassSurface(shape = CircleShape, intensity = settings.glassBlurIntensity)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            GlassIconButton(
                icon = when (flashMode) {
                    FlashMode.OFF -> Icons.Rounded.FlashOff
                    FlashMode.AUTO -> Icons.Rounded.FlashAuto
                    FlashMode.ON -> Icons.Rounded.FlashOn
                    FlashMode.TORCH -> Icons.Rounded.FlashlightOn
                },
                contentDescription = "Flash",
                onClick = onCycleFlash,
                enabled = hasFlash,
                active = flashMode != FlashMode.OFF && hasFlash,
                size = 38.dp,
                glassIntensity = settings.glassBlurIntensity
            )

            // Center Brand / Recording Timer
            if (isRecording) {
                RecordingTimerBadge(recDurationMs)
            } else if (isTimeLapseActive) {
                Text(
                    text = stringResource(R.string.timelapse_running, timeLapseCount),
                    color = RivoColors.NeonViolet,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RivoLogoGlow(compact = true, modifier = Modifier.size(26.dp))
                    Text(
                        text = "RIVO",
                        color = RivoColors.TextPrimary,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 3.sp,
                        fontSize = 14.sp
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isProMode) {
                    GlassIconButton(
                        icon = Icons.Rounded.Tune,
                        contentDescription = stringResource(R.string.pro_panel),
                        onClick = onToggleProPanel,
                        active = showProPanel,
                        size = 38.dp,
                        glassIntensity = settings.glassBlurIntensity
                    )
                }
                GlassIconButton(
                    icon = Icons.Rounded.Settings,
                    contentDescription = stringResource(R.string.open_settings),
                    onClick = onOpenSettings,
                    size = 38.dp,
                    glassIntensity = settings.glassBlurIntensity
                )
            }
        }

        // Honest Hardware Capability / Stabilization Status Chips
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (digitalExtraScale > 1.05f && (capabilities.supportsOis || capabilities.supportsEis)) {
                StatusChip(stringResource(R.string.stabilization_active))
            }
            if (currentMode == ShootingMode.SLOW_MOTION && capabilities.maxHighSpeedFps < 120) {
                StatusChip(stringResource(R.string.slowmo_unsupported_note, capabilities.maxSupportedFps))
            }
            if (currentMode == ShootingMode.MACRO && capabilities.minFocusDistance <= 0f) {
                StatusChip(stringResource(R.string.macro_unsupported_note))
            }
        }
    }
}

@Composable
private fun StatusChip(text: String) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(RivoColors.Obsidian.copy(alpha = 0.78f))
            .border(1.dp, RivoColors.GlassBorder, CircleShape)
            .padding(horizontal = 10.dp, vertical = 4.dp)
    ) {
        Text(text = text, color = RivoColors.LavenderGlow, fontSize = 10.sp)
    }
}

@Composable
private fun RecordingTimerBadge(durationMs: Long) {
    val infinite = rememberInfiniteTransition(label = "rec_dot")
    val dotAlpha by infinite.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(600), RepeatMode.Reverse),
        label = "dot"
    )
    val totalSec = (durationMs / 1000).coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .alpha(dotAlpha)
                .background(RivoColors.RecordRed, CircleShape)
        )
        Text(
            text = String.format(Locale.US, "%02d:%02d", min, sec),
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp
        )
    }
}

@Composable
private fun ShutterButton(
    isVideoMode: Boolean,
    isRecording: Boolean,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(dampingRatio = 0.5f, stiffness = 450f),
        label = "shutter_scale"
    )
    val innerSize by animateDpAsState(
        targetValue = if (isRecording) 30.dp else 56.dp,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "inner_size"
    )
    val innerCorner by animateDpAsState(
        targetValue = if (isRecording) 8.dp else 28.dp,
        animationSpec = tween(220),
        label = "inner_corner"
    )

    Box(
        modifier = Modifier
            .size(76.dp)
            .scale(scale)
            .clip(CircleShape)
            .border(
                width = 3.5.dp,
                brush = Brush.sweepGradient(
                    listOf(RivoColors.NeonViolet, RivoColors.LavenderGlow, RivoColors.ElectricPurple, RivoColors.NeonViolet)
                ),
                shape = CircleShape
            )
            .clickable(interactionSource = interaction, indication = null) { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(innerSize)
                .clip(RoundedCornerShape(innerCorner))
                .background(
                    if (isVideoMode || isRecording) RivoColors.RecordRed else RivoColors.TextPrimary
                )
        )
    }
}

@Composable
private fun ModeSelectorRow(
    currentMode: ShootingMode,
    glassIntensity: Float,
    onModeSelected: (ShootingMode) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .rivoGlassSurface(shape = CircleShape, intensity = glassIntensity)
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 8.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        ShootingMode.entries.forEach { mode ->
            val selected = mode == currentMode
            val label = when (mode) {
                ShootingMode.PHOTO -> stringResource(R.string.mode_photo)
                ShootingMode.VIDEO -> stringResource(R.string.mode_video)
                ShootingMode.PORTRAIT -> stringResource(R.string.mode_portrait)
                ShootingMode.NIGHT -> stringResource(R.string.mode_night)
                ShootingMode.PRO -> stringResource(R.string.mode_pro)
                ShootingMode.MACRO -> stringResource(R.string.mode_macro)
                ShootingMode.SLOW_MOTION -> stringResource(R.string.mode_slow_mo)
                ShootingMode.TIME_LAPSE -> stringResource(R.string.mode_time_lapse)
                ShootingMode.PANORAMA -> stringResource(R.string.mode_panorama)
            }
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        if (selected) RivoColors.RoyalPurple.copy(alpha = 0.85f) else Color.Transparent
                    )
                    .clickable { onModeSelected(mode) }
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = label,
                    color = if (selected) RivoColors.LavenderGlow else RivoColors.TextSecondary,
                    fontSize = 12.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun ProControlPanel(
    capabilities: HardwareCapabilities,
    proSettings: ProSettings,
    settings: UserSettings,
    onProChange: (ProSettings) -> Unit,
    onCycleGrid: (GridType) -> Unit,
    onToggleHistogram: (Boolean) -> Unit,
    onUpdateFps: (Int) -> Unit,
    onUpdatePhotoRes: (String) -> Unit
) {
    var activeTab by remember { mutableIntStateOf(0) } // 0=ISO, 1=Shutter, 2=Focus, 3=WB, 4=EV

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .rivoGlassSurface(shape = RoundedCornerShape(20.dp), intensity = settings.glassBlurIntensity)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (!capabilities.supportsManualSensor) {
            Text(
                text = stringResource(R.string.pro_manual_unsupported),
                color = RivoColors.WarningAmber,
                fontSize = 11.sp
            )
        }

        // Pro Metric Tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val tabs = listOf(
                stringResource(R.string.pro_iso) to (proSettings.iso?.toString() ?: stringResource(R.string.pro_auto)),
                stringResource(R.string.pro_shutter) to (proSettings.shutterNs?.let { formatShutter(it) } ?: stringResource(R.string.pro_auto)),
                stringResource(R.string.pro_focus) to (proSettings.focusDistance?.let { String.format(Locale.US, "%.1f", it) } ?: stringResource(R.string.pro_auto)),
                stringResource(R.string.pro_wb) to proSettings.whiteBalance.name.take(4),
                stringResource(R.string.pro_ev) to String.format(Locale.US, "%+.1f", proSettings.evIndex * capabilities.evStep)
            )
            tabs.forEachIndexed { index, (label, value) ->
                val selected = activeTab == index
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (selected) RivoColors.RoyalPurple else RivoColors.Obsidian.copy(alpha = 0.7f))
                        .clickable { activeTab = index }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(label, color = RivoColors.TextSecondary, fontSize = 10.sp)
                    Text(value, color = RivoColors.LavenderGlow, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Active Control Slider / Chips
        when (activeTab) {
            0 -> { // ISO
                val range = capabilities.isoRange
                if (range != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProAutoChip(proSettings.iso == null) { onProChange(proSettings.copy(iso = null)) }
                        Slider(
                            value = (proSettings.iso ?: range.lower).toFloat(),
                            onValueChange = { onProChange(proSettings.copy(iso = it.roundToInt())) },
                            valueRange = range.lower.toFloat()..range.upper.toFloat(),
                            colors = SliderDefaults.colors(thumbColor = RivoColors.LavenderGlow, activeTrackColor = RivoColors.NeonViolet),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            1 -> { // Shutter Speed
                val range = capabilities.exposureTimeRangeNs
                if (range != null) {
                    val minNs = range.lower.coerceAtLeast(100_000L).toFloat()
                    val maxNs = range.upper.coerceAtMost(1_000_000_000L).toFloat()
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ProAutoChip(proSettings.shutterNs == null) { onProChange(proSettings.copy(shutterNs = null)) }
                        Slider(
                            value = (proSettings.shutterNs ?: minNs.toLong()).toFloat().coerceIn(minNs, maxNs),
                            onValueChange = { onProChange(proSettings.copy(shutterNs = it.toLong())) },
                            valueRange = minNs..maxNs,
                            colors = SliderDefaults.colors(thumbColor = RivoColors.LavenderGlow, activeTrackColor = RivoColors.NeonViolet),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
            2 -> { // Manual Focus
                val maxDist = capabilities.minFocusDistance.coerceAtLeast(1f)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProAutoChip(proSettings.focusDistance == null) { onProChange(proSettings.copy(focusDistance = null)) }
                    Slider(
                        value = proSettings.focusDistance ?: 0f,
                        onValueChange = { onProChange(proSettings.copy(focusDistance = it)) },
                        valueRange = 0f..maxDist,
                        colors = SliderDefaults.colors(thumbColor = RivoColors.LavenderGlow, activeTrackColor = RivoColors.NeonViolet),
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            3 -> { // White Balance
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WhiteBalanceMode.entries.forEach { wb ->
                        val selected = proSettings.whiteBalance == wb
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) RivoColors.RoyalPurple else RivoColors.Obsidian)
                                .clickable { onProChange(proSettings.copy(whiteBalance = wb)) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(wb.name, color = RivoColors.TextPrimary, fontSize = 11.sp)
                        }
                    }
                }
            }
            4 -> { // EV
                val minEv = capabilities.evRange.lower.toFloat()
                val maxEv = capabilities.evRange.upper.toFloat()
                if (maxEv > minEv) {
                    Slider(
                        value = proSettings.evIndex.toFloat(),
                        onValueChange = { onProChange(proSettings.copy(evIndex = it.roundToInt())) },
                        valueRange = minEv..maxEv,
                        colors = SliderDefaults.colors(thumbColor = RivoColors.LavenderGlow, activeTrackColor = RivoColors.NeonViolet)
                    )
                }
            }
        }

        // Quick Pro Toggles: FPS, Grid, Histogram, Resolution
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val nextGrid = when (settings.gridType) {
                GridType.OFF -> GridType.THIRDS
                GridType.THIRDS -> GridType.GOLDEN
                GridType.GOLDEN -> GridType.CROSSHAIR
                GridType.CROSSHAIR -> GridType.OFF
            }
            ProQuickToggle(
                icon = Icons.Rounded.GridOn,
                label = "${stringResource(R.string.pro_grid)}: ${settings.gridType.name}",
                active = settings.gridType != GridType.OFF
            ) { onCycleGrid(nextGrid) }

            ProQuickToggle(
                icon = Icons.Rounded.Tune,
                label = stringResource(R.string.pro_histogram),
                active = settings.showHistogram
            ) { onToggleHistogram(!settings.showHistogram) }

            val fpsOptions = capabilities.availableFpsRanges.map { it.upper }.distinct().sorted().ifEmpty { listOf(30) }
            val nextFps = fpsOptions[(fpsOptions.indexOf(proSettings.targetFps) + 1) % fpsOptions.size]
            ProQuickToggle(
                icon = null,
                label = "${proSettings.targetFps} FPS",
                active = true
            ) { onUpdateFps(nextFps) }

            val resList = listOf("MAX") + capabilities.supportedPhotoSizes.take(3).map { "${it.width}x${it.height}" }
            val nextRes = resList[(resList.indexOf(settings.photoResolution) + 1) % resList.size]
            ProQuickToggle(
                icon = null,
                label = if (settings.photoResolution == "MAX") "RES: MAX" else settings.photoResolution,
                active = false
            ) { onUpdatePhotoRes(nextRes) }
        }
    }
}

@Composable
private fun ProAutoChip(selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .padding(end = 8.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) RivoColors.RoyalPurple else RivoColors.Obsidian)
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 5.dp)
    ) {
        Text(stringResource(R.string.pro_auto), color = RivoColors.LavenderGlow, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ProQuickToggle(
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (active) RivoColors.RoyalPurple.copy(alpha = 0.7f) else RivoColors.Obsidian)
            .clickable { onClick() }
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = RivoColors.LavenderGlow, modifier = Modifier.size(14.dp))
        }
        Text(label, color = RivoColors.TextPrimary, fontSize = 11.sp)
    }
}

private fun formatShutter(ns: Long): String {
    if (ns <= 0L) return "AUTO"
    val sec = ns / 1_000_000_000.0
    return if (sec >= 1.0) {
        String.format(Locale.US, "%.1fs", sec)
    } else {
        "1/${(1.0 / sec).roundToInt()}s"
    }
}
