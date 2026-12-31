package com.rivocamera.app.data

import android.hardware.camera2.CaptureRequest
import android.net.Uri
import android.util.Range
import android.util.Size

enum class ShootingMode(val isVideoMode: Boolean) {
    PHOTO(false),
    VIDEO(true),
    PORTRAIT(false),
    NIGHT(false),
    PRO(false),
    MACRO(false),
    SLOW_MOTION(true),
    TIME_LAPSE(true),
    PANORAMA(false)
}

enum class FlashMode {
    OFF, AUTO, ON, TORCH
}

enum class GridType {
    OFF, THIRDS, GOLDEN, CROSSHAIR
}

enum class WhiteBalanceMode(val awbValue: Int) {
    AUTO(CaptureRequest.CONTROL_AWB_MODE_AUTO),
    DAYLIGHT(CaptureRequest.CONTROL_AWB_MODE_DAYLIGHT),
    CLOUDY(CaptureRequest.CONTROL_AWB_MODE_CLOUDY_DAYLIGHT),
    TUNGSTEN(CaptureRequest.CONTROL_AWB_MODE_INCANDESCENT),
    FLUORESCENT(CaptureRequest.CONTROL_AWB_MODE_FLUORESCENT)
}

enum class VideoQualityOption(val label: String, val height: Int) {
    UHD_4K("4K UHD", 2160),
    FHD_1080P("1080p FHD", 1080),
    HD_720P("720p HD", 720)
}

enum class SaveLocationOption(val relativePath: String, val displayName: String) {
    DCIM("DCIM/RivoCamera", "DCIM/RivoCamera"),
    PICTURES("Pictures/RivoCamera", "Pictures/RivoCamera"),
    MOVIES("Movies/RivoCamera", "Movies/RivoCamera")
}

enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    EN("en"),
    AR("ar")
}

enum class FilterPreset {
    ORIGINAL,
    VIVID,
    RIVO_PURPLE,
    NOIR,
    VINTAGE,
    CINEMA
}

enum class ZoomTier {
    OPTICAL,
    HYBRID,
    DIGITAL
}

data class HardwareCapabilities(
    val cameraId: String = "0",
    val isFront: Boolean = false,
    val hasFlash: Boolean = false,
    val hardwareLevelName: String = "LIMITED",
    val supportsManualSensor: Boolean = false,
    val supportsManualPostProcessing: Boolean = false,
    val minHardwareZoom: Float = 1.0f,
    val maxHardwareZoom: Float = 1.0f,
    val maxOpticalZoom: Float = 1.0f,
    val hasUltraWide: Boolean = false,
    val isoRange: Range<Int>? = null,
    val exposureTimeRangeNs: Range<Long>? = null,
    val minFocusDistance: Float = 0f,
    val evRange: Range<Int> = Range(0, 0),
    val evStep: Float = 0.33f,
    val availableFpsRanges: List<Range<Int>> = listOf(Range(30, 30)),
    val highSpeedFpsRanges: List<Range<Int>> = emptyList(),
    val supportedPhotoSizes: List<Size> = emptyList(),
    val supportedVideoQualities: List<VideoQualityOption> = listOf(VideoQualityOption.FHD_1080P),
    val supportsOis: Boolean = false,
    val supportsEis: Boolean = false,
    val supportsNightExtension: Boolean = false,
    val supportsBokehExtension: Boolean = false,
    val supportsHdrExtension: Boolean = false
) {
    val maxSupportedFps: Int
        get() = availableFpsRanges.maxOfOrNull { it.upper } ?: 30

    val maxHighSpeedFps: Int
        get() = highSpeedFpsRanges.maxOfOrNull { it.upper } ?: 0
}

data class ProSettings(
    val iso: Int? = null, // null = AUTO
    val shutterNs: Long? = null, // null = AUTO
    val focusDistance: Float? = null, // null = AUTO AF
    val whiteBalance: WhiteBalanceMode = WhiteBalanceMode.AUTO,
    val evIndex: Int = 0,
    val targetFps: Int = 30
)

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val dateAddedSec: Long,
    val mimeType: String,
    val isVideo: Boolean,
    val durationMs: Long = 0L,
    val sizeBytes: Long = 0L,
    val width: Int = 0,
    val height: Int = 0
)

data class MediaDateGroup(
    val label: String,
    val items: List<MediaItem>
)

data class HistogramData(
    val luma: FloatArray = FloatArray(32),
    val red: FloatArray = FloatArray(32),
    val green: FloatArray = FloatArray(32),
    val blue: FloatArray = FloatArray(32)
) {
    override fun equals(other: Any?): Boolean = false
    override fun hashCode(): Int = System.identityHashCode(this)
}

data class ImageEditParams(
    val filter: FilterPreset = FilterPreset.ORIGINAL,
    val brightness: Float = 0f,     // -100f..100f
    val contrast: Float = 1f,       // 0.5f..1.8f
    val saturation: Float = 1f,     // 0f..2f
    val warmth: Float = 0f,         // -1f..1f
    val sharpness: Float = 0f       // 0f..1f
)
