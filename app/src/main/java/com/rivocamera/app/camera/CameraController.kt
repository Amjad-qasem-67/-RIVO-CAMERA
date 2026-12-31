package com.rivocamera.app.camera

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraMetadata
import android.hardware.camera2.CaptureRequest
import android.media.MediaActionSound
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Range
import android.util.Size
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.MediaStoreOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.rivocamera.app.data.FlashMode
import com.rivocamera.app.data.HardwareCapabilities
import com.rivocamera.app.data.HistogramData
import com.rivocamera.app.data.ProSettings
import com.rivocamera.app.data.SaveLocationOption
import com.rivocamera.app.data.ShootingMode
import com.rivocamera.app.data.UserSettings
import com.rivocamera.app.data.VideoQualityOption
import com.rivocamera.app.data.WhiteBalanceMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.math.atan2
import kotlin.math.roundToInt

class CameraController(
    private val context: Context,
    private val scope: CoroutineScope
) : SensorEventListener {

    private var cameraProvider: ProcessCameraProvider? = null
    private var extensionsManager: ExtensionsManager? = null
    private var camera: Camera? = null
    private var preview: Preview? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var activeRecording: Recording? = null

    private val cameraExecutor: ExecutorService = Executors.newSingleThreadExecutor()
    private val mediaActionSound = MediaActionSound().apply {
        load(MediaActionSound.SHUTTER_CLICK)
        load(MediaActionSound.START_VIDEO_RECORDING)
        load(MediaActionSound.STOP_VIDEO_RECORDING)
    }

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val gyroSensor = sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)

    private val _capabilities = MutableStateFlow(HardwareCapabilities())
    val capabilities: StateFlow<HardwareCapabilities> = _capabilities.asStateFlow()

    private val _histogram = MutableStateFlow(HistogramData())
    val histogram: StateFlow<HistogramData> = _histogram.asStateFlow()

    private val _horizonDegrees = MutableStateFlow(0f)
    val horizonDegrees: StateFlow<Float> = _horizonDegrees.asStateFlow()

    private val _gyroStabilityOffset = MutableStateFlow(Pair(0f, 0f))
    val gyroStabilityOffset: StateFlow<Pair<Float, Float>> = _gyroStabilityOffset.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _isRecordingPaused = MutableStateFlow(false)
    val isRecordingPaused: StateFlow<Boolean> = _isRecordingPaused.asStateFlow()

    private val _recordingDurationMs = MutableStateFlow(0L)
    val recordingDurationMs: StateFlow<Long> = _recordingDurationMs.asStateFlow()

    private val _panoramaFramesCount = MutableStateFlow(0)
    val panoramaFramesCount: StateFlow<Int> = _panoramaFramesCount.asStateFlow()

    private val _isPanoramaActive = MutableStateFlow(false)
    val isPanoramaActive: StateFlow<Boolean> = _isPanoramaActive.asStateFlow()

    private val _isTimeLapseActive = MutableStateFlow(false)
    val isTimeLapseActive: StateFlow<Boolean> = _isTimeLapseActive.asStateFlow()

    private val _timeLapseFrameCount = MutableStateFlow(0)
    val timeLapseFrameCount: StateFlow<Int> = _timeLapseFrameCount.asStateFlow()

    private val panoramaBitmaps = mutableListOf<Bitmap>()
    private var timeLapseJob: Job? = null
    private var recordingTimerJob: Job? = null
    private var accumulatedYawRad = 0f
    private var lastGyroTimestamp = 0L

    private var currentZoomRatio = 1.0f
    private var currentMode = ShootingMode.PHOTO
    private var currentIsFront = false
    private var currentSettings = UserSettings()

    fun startSensors() {
        accelSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_UI)
        }
        gyroSensor?.let {
            sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
    }

    fun stopSensors() {
        sensorManager.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        when (event.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                val ax = event.values[0]
                val ay = event.values[1]
                val angleRad = atan2(ax.toDouble(), ay.toDouble())
                val deg = Math.toDegrees(angleRad).toFloat()
                // Smooth low-pass filter
                _horizonDegrees.value = _horizonDegrees.value * 0.8f + deg * 0.2f
            }
            Sensor.TYPE_GYROSCOPE -> {
                val gx = event.values[0]
                val gy = event.values[1]
                val gz = event.values[2]
                // Damped stabilization micro-offset for high zoom
                val sx = (_gyroStabilityOffset.value.first * 0.75f - gy * 4f).coerceIn(-18f, 18f)
                val sy = (_gyroStabilityOffset.value.second * 0.75f - gx * 4f).coerceIn(-18f, 18f)
                _gyroStabilityOffset.value = Pair(sx, sy)

                // Track yaw for Panorama auto-capture
                if (_isPanoramaActive.value && lastGyroTimestamp != 0L) {
                    val dt = (event.timestamp - lastGyroTimestamp) / 1_000_000_000f
                    accumulatedYawRad += kotlin.math.abs(gy * dt)
                }
                lastGyroTimestamp = event.timestamp
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    @OptIn(ExperimentalCamera2Interop::class)
    fun bindCamera(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        mode: ShootingMode,
        isFront: Boolean,
        settings: UserSettings,
        proSettings: ProSettings,
        flashMode: FlashMode,
        onError: (String) -> Unit
    ) {
        currentMode = mode
        currentIsFront = isFront
        currentSettings = settings

        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                cameraProvider = provider

                val extFuture = ExtensionsManager.getInstanceAsync(context, provider)
                extFuture.addListener({
                    try {
                        extensionsManager = extFuture.get()
                    } catch (_: Exception) {
                        extensionsManager = null
                    }
                    bindUseCasesInternal(
                        provider = provider,
                        lifecycleOwner = lifecycleOwner,
                        previewView = previewView,
                        mode = mode,
                        isFront = isFront,
                        settings = settings,
                        proSettings = proSettings,
                        flashMode = flashMode,
                        onError = onError
                    )
                }, ContextCompat.getMainExecutor(context))
            } catch (e: Exception) {
                onError(e.localizedMessage ?: "Camera initialization error")
            }
        }, ContextCompat.getMainExecutor(context))
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun bindUseCasesInternal(
        provider: ProcessCameraProvider,
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        mode: ShootingMode,
        isFront: Boolean,
        settings: UserSettings,
        proSettings: ProSettings,
        flashMode: FlashMode,
        onError: (String) -> Unit
    ) {
        try {
            provider.unbindAll()

            val baseSelector = if (isFront) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }

            // Pick extension selector if supported for Night / Portrait
            val desiredExtension = when (mode) {
                ShootingMode.NIGHT -> ExtensionMode.NIGHT
                ShootingMode.PORTRAIT -> ExtensionMode.BOKEH
                else -> ExtensionMode.NONE
            }
            val effectiveSelector = if (
                desiredExtension != ExtensionMode.NONE &&
                extensionsManager?.isExtensionAvailable(baseSelector, desiredExtension) == true
            ) {
                extensionsManager!!.getExtensionEnabledCameraSelector(baseSelector, desiredExtension)
            } else {
                baseSelector
            }

            val previewBuilder = Preview.Builder()
            val imageCaptureBuilder = ImageCapture.Builder()
                .setCaptureMode(
                    if (mode == ShootingMode.NIGHT || mode == ShootingMode.PRO) {
                        ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
                    } else {
                        ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
                    }
                )

            // Apply Photo Resolution if configured
            val parsedSize = parseResolution(settings.photoResolution)
            if (parsedSize != null) {
                val resSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            parsedSize,
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()
                imageCaptureBuilder.setResolutionSelector(resSelector)
            }

            // Apply Camera2 stabilization & FPS on Preview/Capture
            Camera2Interop.Extender(previewBuilder).apply {
                setCaptureRequestOption(
                    CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                    CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON
                )
                setCaptureRequestOption(
                    CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE,
                    CaptureRequest.LENS_OPTICAL_STABILIZATION_MODE_ON
                )
                val fps = if (mode == ShootingMode.PRO) proSettings.targetFps else settings.targetFps
                if (mode.isVideoMode || mode == ShootingMode.PRO) {
                    setCaptureRequestOption(
                        CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                        Range(fps, fps)
                    )
                }
            }

            preview = previewBuilder.build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }

            imageCapture = imageCaptureBuilder.build().also {
                it.flashMode = when (flashMode) {
                    FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
                    FlashMode.ON -> ImageCapture.FLASH_MODE_ON
                    else -> ImageCapture.FLASH_MODE_OFF
                }
            }

            // Video Recorder
            val quality = when (settings.videoQuality) {
                VideoQualityOption.UHD_4K -> Quality.UHD
                VideoQualityOption.FHD_1080P -> Quality.FHD
                VideoQualityOption.HD_720P -> Quality.HD
            }
            val recorder = Recorder.Builder()
                .setQualitySelector(
                    QualitySelector.from(
                        quality,
                        FallbackStrategy.higherQualityOrLowerThan(Quality.FHD)
                    )
                )
                .build()
            videoCapture = VideoCapture.withOutput(recorder)

            // Histogram ImageAnalysis (only when enabled to keep app light & fast)
            val useCases = mutableListOf<androidx.camera.core.UseCase>(preview!!)
            if (mode.isVideoMode && mode != ShootingMode.TIME_LAPSE) {
                useCases.add(videoCapture!!)
            } else {
                useCases.add(imageCapture!!)
            }

            if (settings.showHistogram && !mode.isVideoMode) {
                imageAnalysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                    .build().also { analysis ->
                        analysis.setAnalyzer(cameraExecutor) { image ->
                            computeHistogram(image)
                            image.close()
                        }
                    }
                useCases.add(imageAnalysis!!)
            } else {
                imageAnalysis = null
            }

            camera = provider.bindToLifecycle(
                lifecycleOwner,
                effectiveSelector,
                *useCases.toTypedArray()
            )

            // Inspect real hardware capabilities
            camera?.let { cam ->
                _capabilities.value = CameraCapabilityInspector.inspect(
                    context = context,
                    cameraInfo = cam.cameraInfo,
                    cameraSelector = baseSelector,
                    extensionsManager = extensionsManager,
                    isFront = isFront
                )

                // Torch state
                cam.cameraControl.enableTorch(flashMode == FlashMode.TORCH && _capabilities.value.hasFlash)

                // Re-apply zoom clamped to hardware range
                setZoom(currentZoomRatio)

                // Apply Pro or Macro controls
                if (mode == ShootingMode.PRO) {
                    applyProControls(proSettings)
                } else if (mode == ShootingMode.MACRO && _capabilities.value.minFocusDistance > 0f) {
                    applyMacroFocus(_capabilities.value.minFocusDistance)
                }
            }
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Failed to bind camera use cases")
        }
    }

    @OptIn(ExperimentalCamera2Interop::class)
    fun applyProControls(pro: ProSettings) {
        val cam = camera ?: return
        val caps = _capabilities.value
        runCatching {
            cam.cameraControl.setExposureCompensationIndex(
                pro.evIndex.coerceIn(caps.evRange.lower, caps.evRange.upper)
            )
            val c2Control = Camera2CameraControl.from(cam.cameraControl)
            val builder = CaptureRequestOptions.Builder()

            if (pro.iso != null || pro.shutterNs != null) {
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_MODE,
                    CameraMetadata.CONTROL_AE_MODE_OFF
                )
                pro.iso?.let { iso ->
                    val clamped = caps.isoRange?.let { iso.coerceIn(it.lower, it.upper) } ?: iso
                    builder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, clamped)
                }
                pro.shutterNs?.let { ns ->
                    val clamped = caps.exposureTimeRangeNs?.let { ns.coerceIn(it.lower, it.upper) } ?: ns
                    builder.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, clamped)
                }
            } else {
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_MODE,
                    CameraMetadata.CONTROL_AE_MODE_ON
                )
            }

            if (pro.focusDistance != null && caps.minFocusDistance > 0f) {
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    CameraMetadata.CONTROL_AF_MODE_OFF
                )
                builder.setCaptureRequestOption(
                    CaptureRequest.LENS_FOCUS_DISTANCE,
                    pro.focusDistance.coerceIn(0f, caps.minFocusDistance)
                )
            } else {
                builder.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AF_MODE,
                    CameraMetadata.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                )
            }

            builder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AWB_MODE,
                pro.whiteBalance.awbValue
            )

            c2Control.setCaptureRequestOptions(builder.build())
        }
    }

    @OptIn(ExperimentalCamera2Interop::class)
    private fun applyMacroFocus(minFocusDist: Float) {
        val cam = camera ?: return
        runCatching {
            val c2Control = Camera2CameraControl.from(cam.cameraControl)
            val opts = CaptureRequestOptions.Builder()
                .setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CameraMetadata.CONTROL_AF_MODE_OFF)
                .setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, minFocusDist * 0.92f)
                .build()
            c2Control.setCaptureRequestOptions(opts)
        }
    }

    /**
     * Sets zoom ratio from 0.5x to 100x.
     * Returns the extra digital multiplier (>1f) needed by UI PreviewView when exceeding maxHardwareZoom.
     */
    fun setZoom(requestedZoom: Float): Float {
        val caps = _capabilities.value
        val clamped = requestedZoom.coerceIn(caps.minHardwareZoom, 100f)
        currentZoomRatio = clamped
        val hwZoom = clamped.coerceIn(caps.minHardwareZoom, caps.maxHardwareZoom)
        camera?.cameraControl?.setZoomRatio(hwZoom)
        return if (clamped > caps.maxHardwareZoom && caps.maxHardwareZoom > 0f) {
            clamped / caps.maxHardwareZoom
        } else {
            1.0f
        }
    }

    fun setFlashMode(flashMode: FlashMode) {
        val hasFlash = _capabilities.value.hasFlash
        imageCapture?.flashMode = when (flashMode) {
            FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
            FlashMode.ON -> ImageCapture.FLASH_MODE_ON
            else -> ImageCapture.FLASH_MODE_OFF
        }
        camera?.cameraControl?.enableTorch(hasFlash && flashMode == FlashMode.TORCH)
    }

    fun tapToFocus(previewView: PreviewView, x: Float, y: Float) {
        val cam = camera ?: return
        val factory = previewView.meteringPointFactory
        val point = factory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()
        cam.cameraControl.startFocusAndMetering(action)
    }

    fun capturePhoto(
        mode: ShootingMode,
        settings: UserSettings,
        onSuccess: (Uri) -> Unit,
        onError: (String) -> Unit
    ) {
        val capture = imageCapture ?: run {
            onError("Camera not ready")
            return
        }

        if (settings.shutterSound) {
            runCatching { mediaActionSound.play(MediaActionSound.SHUTTER_CLICK) }
        }

        val caps = _capabilities.value
        val extraDigital = if (currentZoomRatio > caps.maxHardwareZoom && caps.maxHardwareZoom > 0f) {
            currentZoomRatio / caps.maxHardwareZoom
        } else {
            1.0f
        }
        val needsNightFallback = mode == ShootingMode.NIGHT && !caps.supportsNightExtension
        val needsPortraitFallback = mode == ShootingMode.PORTRAIT && !caps.supportsBokehExtension
        val needsPostProcessing = extraDigital > 1.02f || needsNightFallback || needsPortraitFallback

        if (!needsPostProcessing) {
            // Direct zero-overhead MediaStore capture at full native quality
            val name = "RIVO_${timestamp()}.jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, settings.saveLocation.relativePath)
                }
            }
            val outputOptions = ImageCapture.OutputFileOptions.Builder(
                context.contentResolver,
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                values
            ).build()

            capture.takePicture(
                outputOptions,
                cameraExecutor,
                object : ImageCapture.OnImageSavedCallback {
                    override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                        val savedUri = outputFileResults.savedUri
                        scope.launch(Dispatchers.Main) {
                            if (savedUri != null) {
                                if (settings.aiEnabled && settings.geminiApiKey.isNotBlank()) {
                                    scope.launch(Dispatchers.IO) {
                                        GeminiPhotoEnhancer.enhance(context, savedUri, settings.geminiApiKey, settings.aiPrompt)
                                        withContext(Dispatchers.Main) { onSuccess(savedUri) }
                                    }
                                } else onSuccess(savedUri)
                            } else onError("Saved URI null")
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        scope.launch(Dispatchers.Main) {
                            onError(exception.localizedMessage ?: "Capture error")
                        }
                    }
                }
            )
        } else {
            // In-memory capture -> real Bitmap processing (100x zoom / Night / Portrait) -> MediaStore
            capture.takePicture(
                cameraExecutor,
                object : ImageCapture.OnImageCapturedCallback() {
                    override fun onCaptureSuccess(image: ImageProxy) {
                        val rotation = image.imageInfo.rotationDegrees
                        val rawBitmap = imageProxyToBitmap(image)
                        image.close()

                        if (rawBitmap == null) {
                            scope.launch(Dispatchers.Main) { onError("Decode error") }
                            return
                        }

                        scope.launch(Dispatchers.Default) {
                            var processed = ImageProcessor.rotateBitmapIfNeeded(rawBitmap, rotation)
                            if (processed !== rawBitmap) rawBitmap.recycle()

                            if (extraDigital > 1.02f) {
                                val zoomed = ImageProcessor.processDigitalZoom(processed, extraDigital)
                                if (zoomed !== processed) processed.recycle()
                                processed = zoomed
                            }
                            if (needsNightFallback) {
                                val night = ImageProcessor.applyNightEnhancement(processed)
                                if (night !== processed) processed.recycle()
                                processed = night
                            }
                            if (needsPortraitFallback) {
                                val bokeh = ImageProcessor.applyPortraitBokehFallback(processed)
                                if (bokeh !== processed) processed.recycle()
                                processed = bokeh
                            }

                            val uri = ImageProcessor.saveBitmapToMediaStore(
                                context = context,
                                bitmap = processed,
                                displayName = "RIVO_${timestamp()}.jpg",
                                saveLocation = settings.saveLocation
                            )
                            processed.recycle()

                            if (uri != null && settings.aiEnabled && settings.geminiApiKey.isNotBlank()) {
                                withContext(Dispatchers.IO) { GeminiPhotoEnhancer.enhance(context, uri, settings.geminiApiKey, settings.aiPrompt) }
                            }
                            withContext(Dispatchers.Main) {
                                if (uri != null) onSuccess(uri)
                                else onError("Failed to save processed image")
                            }
                        }
                    }

                    override fun onError(exception: ImageCaptureException) {
                        scope.launch(Dispatchers.Main) {
                            onError(exception.localizedMessage ?: "Capture error")
                        }
                    }
                }
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun startOrStopVideoRecording(
        settings: UserSettings,
        hasAudioPermission: Boolean,
        onSaved: (Uri) -> Unit,
        onError: (String) -> Unit
    ) {
        val active = activeRecording
        if (active != null) {
            active.stop()
            activeRecording = null
            _isRecording.value = false
            _isRecordingPaused.value = false
            recordingTimerJob?.cancel()
            if (settings.shutterSound) {
                runCatching { mediaActionSound.play(MediaActionSound.STOP_VIDEO_RECORDING) }
            }
            return
        }

        val vc = videoCapture ?: run {
            onError("VideoCapture not ready")
            return
        }

        val name = "RIVO_VID_${timestamp()}.mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, settings.saveLocation.relativePath)
            }
        }
        val mediaStoreOutput = MediaStoreOutputOptions.Builder(
            context.contentResolver,
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        ).setContentValues(values).build()

        if (settings.shutterSound) {
            runCatching { mediaActionSound.play(MediaActionSound.START_VIDEO_RECORDING) }
        }

        val pending = vc.output.prepareRecording(context, mediaStoreOutput).apply {
            if (settings.recordAudio && hasAudioPermission) {
                withAudioEnabled()
            }
        }

        _recordingDurationMs.value = 0L
        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> {
                    _isRecording.value = true
                    _isRecordingPaused.value = false
                    startRecordingTimer()
                }
                is VideoRecordEvent.Pause -> {
                    _isRecordingPaused.value = true
                }
                is VideoRecordEvent.Resume -> {
                    _isRecordingPaused.value = false
                }
                is VideoRecordEvent.Finalize -> {
                    _isRecording.value = false
                    _isRecordingPaused.value = false
                    recordingTimerJob?.cancel()
                    activeRecording = null
                    if (event.hasError()) {
                        onError("Video error (${event.error})")
                    } else {
                        onSaved(event.outputResults.outputUri)
                    }
                }
            }
        }
    }

    fun togglePauseVideo() {
        val active = activeRecording ?: return
        if (_isRecordingPaused.value) {
            active.resume()
        } else {
            active.pause()
        }
    }

    fun toggleTimeLapse(
        settings: UserSettings,
        onFrameSaved: (Uri) -> Unit,
        onError: (String) -> Unit
    ) {
        if (_isTimeLapseActive.value) {
            _isTimeLapseActive.value = false
            timeLapseJob?.cancel()
            timeLapseJob = null
            return
        }

        _isTimeLapseActive.value = true
        _timeLapseFrameCount.value = 0
        timeLapseJob = scope.launch {
            while (_isTimeLapseActive.value) {
                capturePhoto(
                    mode = ShootingMode.PHOTO,
                    settings = settings,
                    onSuccess = { uri ->
                        _timeLapseFrameCount.value += 1
                        onFrameSaved(uri)
                    },
                    onError = onError
                )
                delay(2000L)
            }
        }
    }

    fun startOrFinishPanorama(
        settings: UserSettings,
        onStitching: () -> Unit,
        onSaved: (Uri) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!_isPanoramaActive.value) {
            panoramaBitmaps.forEach { it.recycle() }
            panoramaBitmaps.clear()
            _panoramaFramesCount.value = 0
            _isPanoramaActive.value = true
            accumulatedYawRad = 0f
            capturePanoramaFrame(onError)
        } else {
            finishPanorama(settings, onStitching, onSaved, onError)
        }
    }

    fun capturePanoramaFrame(onError: (String) -> Unit) {
        val capture = imageCapture ?: return
        if (panoramaBitmaps.size >= 6) return

        capture.takePicture(
            cameraExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val rot = image.imageInfo.rotationDegrees
                    val bmp = imageProxyToBitmap(image)
                    image.close()
                    if (bmp != null) {
                        val rotated = ImageProcessor.rotateBitmapIfNeeded(bmp, rot)
                        if (rotated !== bmp) bmp.recycle()
                        synchronized(panoramaBitmaps) {
                            panoramaBitmaps.add(rotated)
                            _panoramaFramesCount.value = panoramaBitmaps.size
                        }
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    scope.launch(Dispatchers.Main) {
                        onError(exception.localizedMessage ?: "Panorama frame failed")
                    }
                }
            }
        )
    }

    private fun finishPanorama(
        settings: UserSettings,
        onStitching: () -> Unit,
        onSaved: (Uri) -> Unit,
        onError: (String) -> Unit
    ) {
        _isPanoramaActive.value = false
        onStitching()
        scope.launch(Dispatchers.Default) {
            val framesCopy = synchronized(panoramaBitmaps) {
                val list = panoramaBitmaps.toList()
                panoramaBitmaps.clear()
                list
            }
            val stitched = ImageProcessor.stitchPanoramaFrames(framesCopy)
            if (stitched == null) {
                withContext(Dispatchers.Main) { onError("No panorama frames") }
                return@launch
            }
            val uri = ImageProcessor.saveBitmapToMediaStore(
                context = context,
                bitmap = stitched,
                displayName = "RIVO_PANO_${timestamp()}.jpg",
                saveLocation = settings.saveLocation
            )
            stitched.recycle()
            withContext(Dispatchers.Main) {
                if (uri != null) onSaved(uri)
                else onError("Failed to save panorama")
            }
        }
    }

    private fun startRecordingTimer() {
        recordingTimerJob?.cancel()
        recordingTimerJob = scope.launch {
            while (_isRecording.value) {
                delay(200L)
                if (!_isRecordingPaused.value) {
                    _recordingDurationMs.value += 200L
                }
            }
        }
    }

    private fun computeHistogram(image: ImageProxy) {
        val yPlane = image.planes[0]
        val uPlane = image.planes[1]
        val vPlane = image.planes[2]
        val yBuf = yPlane.buffer
        val uBuf = uPlane.buffer
        val vBuf = vPlane.buffer

        val lumaBins = IntArray(32)
        val rBins = IntArray(32)
        val gBins = IntArray(32)
        val bBins = IntArray(32)

        val width = image.width
        val height = image.height
        val yStride = yPlane.rowStride
        val uvStride = uPlane.rowStride
        val uvPixelStride = uPlane.pixelStride

        var samples = 0
        // Subsample every 8th pixel for fast 30fps performance
        for (y in 0 until height step 8) {
            for (x in 0 until width step 8) {
                val yIdx = y * yStride + x
                val uvIdx = (y / 2) * uvStride + (x / 2) * uvPixelStride
                if (yIdx >= yBuf.limit() || uvIdx >= uBuf.limit() || uvIdx >= vBuf.limit()) continue

                val yVal = (yBuf.get(yIdx).toInt() and 0xFF)
                val uVal = (uBuf.get(uvIdx).toInt() and 0xFF) - 128
                val vVal = (vBuf.get(uvIdx).toInt() and 0xFF) - 128

                val r = (yVal + 1.402f * vVal).roundToInt().coerceIn(0, 255)
                val g = (yVal - 0.344f * uVal - 0.714f * vVal).roundToInt().coerceIn(0, 255)
                val b = (yVal + 1.772f * uVal).roundToInt().coerceIn(0, 255)

                lumaBins[(yVal * 31) / 255]++
                rBins[(r * 31) / 255]++
                gBins[(g * 31) / 255]++
                bBins[(b * 31) / 255]++
                samples++
            }
        }

        if (samples > 0) {
            val maxCount = maxOf(
                lumaBins.maxOrNull() ?: 1,
                rBins.maxOrNull() ?: 1,
                gBins.maxOrNull() ?: 1,
                bBins.maxOrNull() ?: 1,
                1
            ).toFloat()

            _histogram.value = HistogramData(
                luma = FloatArray(32) { (lumaBins[it] / maxCount).coerceIn(0f, 1f) },
                red = FloatArray(32) { (rBins[it] / maxCount).coerceIn(0f, 1f) },
                green = FloatArray(32) { (gBins[it] / maxCount).coerceIn(0f, 1f) },
                blue = FloatArray(32) { (bBins[it] / maxCount).coerceIn(0f, 1f) }
            )
        }
    }

    private fun imageProxyToBitmap(image: ImageProxy): Bitmap? {
        val buffer = image.planes[0].buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    }

    private fun parseResolution(value: String): Size? {
        if (value == "MAX") return null
        val parts = value.split("x")
        if (parts.size != 2) return null
        val w = parts[0].toIntOrNull() ?: return null
        val h = parts[1].toIntOrNull() ?: return null
        return Size(w, h)
    }

    private fun timestamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())

    fun release() {
        stopSensors()
        recordingTimerJob?.cancel()
        timeLapseJob?.cancel()
        cameraExecutor.shutdown()
        mediaActionSound.release()
    }
}
