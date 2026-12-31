# RIVO CAMERA — Pro Android Camera Application

## Build & Run
1. Open the `RivoCamera` folder in **Android Studio Ladybug (2024.2+)** or newer.
2. Let Gradle sync dependencies (Android SDK 35, JDK 17, CameraX 1.4.1, Jetpack Compose, Media3 ExoPlayer, Coil, DataStore).
3. Connect a physical Android device (Android 8.0 / API 26+) and click **Run**.

## Architecture
- `camera/CameraCapabilityInspector.kt`: Real `CameraCharacteristics` + `ExtensionsManager` hardware capability inspection.
- `camera/CameraController.kt`: CameraX + `Camera2Interop` + `SensorManager` (0.5x–100x zoom, Pro Mode ISO/Shutter/Focus/WB/EV/FPS, Video/Slow-Mo/Time-Lapse/Panorama, live YUV RGB/Luma Histogram, Gyro stabilization & Horizon Leveler).
- `camera/ImageProcessor.kt`: Digital 100x bicubic upscaling + unsharp mask sharpening, Night/Portrait software fallbacks, Panorama horizontal feather stitching, and full-resolution Photo Editor export.
- `gallery/MediaRepository.kt`: `MediaStore` date-grouped gallery, delete requests, and sharing.
- `ui/`: Deep Black & Dark Purple Glassmorphism UI in Kotlin + Jetpack Compose with full Arabic (RTL) and English localization.
