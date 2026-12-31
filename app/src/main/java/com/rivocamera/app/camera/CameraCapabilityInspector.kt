package com.rivocamera.app.camera

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CameraMetadata
import android.os.Build
import android.util.Range
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraInfo
import androidx.camera.core.CameraSelector
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import com.rivocamera.app.data.HardwareCapabilities
import com.rivocamera.app.data.VideoQualityOption

object CameraCapabilityInspector {

    @OptIn(ExperimentalCamera2Interop::class)
    fun inspect(
        context: Context,
        cameraInfo: CameraInfo,
        cameraSelector: CameraSelector,
        extensionsManager: ExtensionsManager?,
        isFront: Boolean
    ): HardwareCapabilities {
        val c2Info = Camera2CameraInfo.from(cameraInfo)
        val cameraId = c2Info.cameraId
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val chars = runCatching { manager.getCameraCharacteristics(cameraId) }.getOrNull()

        val hwLevel = chars?.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)
        val hwLevelName = when (hwLevel) {
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
            CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "EXTERNAL"
            else -> "LEGACY"
        }

        val capabilities = chars?.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: IntArray(0)
        val supportsManualSensor = capabilities.contains(
            CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR
        )
        val supportsManualPost = capabilities.contains(
            CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_POST_PROCESSING
        )

        val zoomState = cameraInfo.zoomState.value
        val minZoom = zoomState?.minZoomRatio ?: 1.0f
        val maxHwZoom = zoomState?.maxZoomRatio ?: (
            chars?.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 1.0f
        )

        // Check actual optical focal lengths or physical sub-cameras for honest optical zoom reporting
        val focalLengths = chars?.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
        var maxOptical = 1.0f
        if (focalLengths != null && focalLengths.size > 1) {
            val minF = focalLengths.minOrNull() ?: 1f
            val maxF = focalLengths.maxOrNull() ?: 1f
            if (minF > 0f) {
                maxOptical = (maxF / minF).coerceAtLeast(1.0f)
            }
        }
        // Check multi-camera physical lenses on API 28+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P &&
            capabilities.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_LOGICAL_MULTI_CAMERA)
        ) {
            val physicalIds = chars?.physicalCameraIds.orEmpty()
            val physicalFocals = physicalIds.mapNotNull { pid ->
                runCatching {
                    manager.getCameraCharacteristics(pid)
                        .get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                        ?.firstOrNull()
                }.getOrNull()
            }
            if (physicalFocals.size >= 2) {
                val baseFocal = physicalFocals.sorted().let { list ->
                    // Usually wide is the second smallest if ultra-wide exists, or smallest
                    if (minZoom < 0.85f && list.size >= 2) list[1] else list.first()
                }
                val maxFocal = physicalFocals.maxOrNull() ?: baseFocal
                if (baseFocal > 0f) {
                    maxOptical = maxOf(maxOptical, maxFocal / baseFocal)
                }
            }
        }

        val isoRange = chars?.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
        val exposureRange = chars?.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
        val minFocusDist = chars?.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f

        val exposureState = cameraInfo.exposureState
        val evRange = exposureState.exposureCompensationRange
        val evStep = exposureState.exposureCompensationStep.toFloat()

        val fpsRanges = chars?.get(CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES)
            ?.toList()
            ?: listOf(Range(30, 30))

        val streamConfig = chars?.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
        val highSpeedRanges = runCatching {
            streamConfig?.highSpeedVideoFpsRanges?.toList() ?: emptyList()
        }.getOrDefault(emptyList())

        val photoSizes = runCatching {
            streamConfig?.getOutputSizes(ImageFormat.JPEG)
                ?.sortedByDescending { it.width * it.height }
                ?: emptyList()
        }.getOrDefault(emptyList())

        val supportedQualities = QualitySelector.getSupportedQualities(cameraInfo)
        val videoQualityOptions = buildList {
            if (supportedQualities.contains(Quality.UHD)) add(VideoQualityOption.UHD_4K)
            if (supportedQualities.contains(Quality.FHD)) add(VideoQualityOption.FHD_1080P)
            if (supportedQualities.contains(Quality.HD)) add(VideoQualityOption.HD_720P)
            if (isEmpty()) add(VideoQualityOption.FHD_1080P)
        }

        val oisModes = chars?.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION)
        val supportsOis = oisModes?.contains(CameraMetadata.LENS_OPTICAL_STABILIZATION_MODE_ON) == true
        val eisModes = chars?.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES)
        val supportsEis = eisModes?.any { it != CameraMetadata.CONTROL_VIDEO_STABILIZATION_MODE_OFF } == true

        val supportsNight = extensionsManager?.isExtensionAvailable(cameraSelector, ExtensionMode.NIGHT) == true
        val supportsBokeh = extensionsManager?.isExtensionAvailable(cameraSelector, ExtensionMode.BOKEH) == true
        val supportsHdr = extensionsManager?.isExtensionAvailable(cameraSelector, ExtensionMode.HDR) == true

        return HardwareCapabilities(
            cameraId = cameraId,
            isFront = isFront,
            hasFlash = cameraInfo.hasFlashUnit(),
            hardwareLevelName = hwLevelName,
            supportsManualSensor = supportsManualSensor,
            supportsManualPostProcessing = supportsManualPost,
            minHardwareZoom = minZoom,
            maxHardwareZoom = maxHwZoom,
            maxOpticalZoom = maxOptical,
            hasUltraWide = minZoom < 0.85f,
            isoRange = isoRange,
            exposureTimeRangeNs = exposureRange,
            minFocusDistance = minFocusDist,
            evRange = evRange,
            evStep = evStep,
            availableFpsRanges = fpsRanges,
            highSpeedFpsRanges = highSpeedRanges,
            supportedPhotoSizes = photoSizes,
            supportedVideoQualities = videoQualityOptions,
            supportsOis = supportsOis,
            supportsEis = supportsEis,
            supportsNightExtension = supportsNight,
            supportsBokehExtension = supportsBokeh,
            supportsHdrExtension = supportsHdr
        )
    }
}
