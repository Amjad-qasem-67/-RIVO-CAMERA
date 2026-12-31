package com.rivocamera.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.os.LocaleListCompat
import com.rivocamera.app.camera.CameraController
import com.rivocamera.app.data.AppLanguage
import com.rivocamera.app.data.AppPreferences
import com.rivocamera.app.data.UserSettings
import com.rivocamera.app.ui.screens.CameraScreen
import com.rivocamera.app.ui.screens.GalleryScreen
import com.rivocamera.app.ui.screens.PermissionScreen
import com.rivocamera.app.ui.screens.SettingsScreen
import com.rivocamera.app.ui.screens.SplashScreen
import com.rivocamera.app.ui.theme.RivoCameraTheme
import kotlinx.coroutines.launch

private enum class AppRoute {
    SPLASH, PERMISSIONS, CAMERA, GALLERY, SETTINGS
}

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            RivoCameraTheme {
                RivoRootHost()
            }
        }
    }

    @Composable
    private fun RivoRootHost() {
        val context = this@MainActivity
        val scope = rememberCoroutineScope()
        val prefs = remember { AppPreferences(context) }
        val settings by prefs.settingsFlow.collectAsState(initial = UserSettings())
        val cameraController = remember { CameraController(context, scope) }
        val capabilities by cameraController.capabilities.collectAsState()

        DisposableEffect(Unit) {
            onDispose { cameraController.release() }
        }

        // Apply language selection dynamically
        LaunchedEffect(settings.language) {
            val tag = settings.language.tag
            val desired = if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList()
            else LocaleListCompat.forLanguageTags(tag)
            if (AppCompatDelegate.getApplicationLocales() != desired) {
                AppCompatDelegate.setApplicationLocales(desired)
            }
        }

        val requiredPermissions = remember {
            buildList {
                add(Manifest.permission.CAMERA)
                add(Manifest.permission.RECORD_AUDIO)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    add(Manifest.permission.READ_MEDIA_IMAGES)
                    add(Manifest.permission.READ_MEDIA_VIDEO)
                } else {
                    add(Manifest.permission.READ_EXTERNAL_STORAGE)
                    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                        add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                    }
                }
            }.toTypedArray()
        }

        fun checkPerm(perm: String): Boolean =
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED

        var hasCamera by remember { mutableStateOf(checkPerm(Manifest.permission.CAMERA)) }
        var hasMic by remember { mutableStateOf(checkPerm(Manifest.permission.RECORD_AUDIO)) }
        var hasStorage by remember {
            mutableStateOf(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    checkPerm(Manifest.permission.READ_MEDIA_IMAGES) || checkPerm(Manifest.permission.READ_MEDIA_VIDEO)
                } else {
                    checkPerm(Manifest.permission.READ_EXTERNAL_STORAGE)
                }
            )
        }
        var permanentlyDenied by remember { mutableStateOf(false) }
        var currentRoute by remember { mutableStateOf(AppRoute.SPLASH) }

        fun refreshPermissions() {
            hasCamera = checkPerm(Manifest.permission.CAMERA)
            hasMic = checkPerm(Manifest.permission.RECORD_AUDIO)
            hasStorage = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                checkPerm(Manifest.permission.READ_MEDIA_IMAGES) || checkPerm(Manifest.permission.READ_MEDIA_VIDEO)
            } else {
                checkPerm(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }

        val permLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestMultiplePermissions()
        ) {
            refreshPermissions()
            if (hasCamera) {
                currentRoute = AppRoute.CAMERA
            } else {
                val canAskAgain = ActivityCompat.shouldShowRequestPermissionRationale(
                    this@MainActivity,
                    Manifest.permission.CAMERA
                )
                permanentlyDenied = !canAskAgain
            }
        }

        AnimatedContent(
            targetState = currentRoute,
            transitionSpec = {
                (fadeIn() + scaleIn(initialScale = 0.96f)) togetherWith fadeOut()
            },
            label = "app_navigation"
        ) { route ->
            when (route) {
                AppRoute.SPLASH -> {
                    SplashScreen(
                        onFinished = {
                            refreshPermissions()
                            currentRoute = if (hasCamera) AppRoute.CAMERA else AppRoute.PERMISSIONS
                        }
                    )
                }

                AppRoute.PERMISSIONS -> {
                    PermissionScreen(
                        hasCamera = hasCamera,
                        hasMic = hasMic,
                        hasStorage = hasStorage,
                        permanentlyDenied = permanentlyDenied,
                        onRequestPermissions = { permLauncher.launch(requiredPermissions) },
                        onOpenSettings = {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", packageName, null)
                            )
                            startActivity(intent)
                        }
                    )
                }

                AppRoute.CAMERA -> {
                    CameraScreen(
                        controller = cameraController,
                        settings = settings,
                        hasAudioPermission = hasMic,
                        onOpenGallery = { currentRoute = AppRoute.GALLERY },
                        onOpenSettings = { currentRoute = AppRoute.SETTINGS },
                        onCycleGrid = { grid -> scope.launch { prefs.setGridType(grid) } },
                        onToggleHistogram = { enabled -> scope.launch { prefs.setShowHistogram(enabled) } },
                        onUpdateFps = { fps -> scope.launch { prefs.setTargetFps(fps) } },
                        onUpdatePhotoRes = { res -> scope.launch { prefs.setPhotoResolution(res) } }
                    )
                }

                AppRoute.GALLERY -> {
                    GalleryScreen(
                        saveLocation = settings.saveLocation,
                        glassIntensity = settings.glassBlurIntensity,
                        onBackToCamera = { currentRoute = AppRoute.CAMERA }
                    )
                }

                AppRoute.SETTINGS -> {
                    SettingsScreen(
                        settings = settings,
                        capabilities = capabilities,
                        hasCameraPerm = hasCamera,
                        hasMicPerm = hasMic,
                        hasStoragePerm = hasStorage,
                        onBack = { currentRoute = AppRoute.CAMERA },
                        onUpdatePhotoRes = { res -> scope.launch { prefs.setPhotoResolution(res) } },
                        onUpdateVideoQuality = { q -> scope.launch { prefs.setVideoQuality(q) } },
                        onUpdateFps = { fps -> scope.launch { prefs.setTargetFps(fps) } },
                        onUpdateSaveLocation = { loc -> scope.launch { prefs.setSaveLocation(loc) } },
                        onUpdateGrid = { g -> scope.launch { prefs.setGridType(g) } },
                        onUpdateHistogram = { b -> scope.launch { prefs.setShowHistogram(b) } },
                        onUpdateLeveler = { b -> scope.launch { prefs.setShowLeveler(b) } },
                        onUpdateGlassIntensity = { v -> scope.launch { prefs.setGlassBlurIntensity(v) } },
                        onUpdateShutterSound = { b -> scope.launch { prefs.setShutterSound(b) } },
                        onUpdateHaptics = { b -> scope.launch { prefs.setHapticFeedback(b) } },
                        onUpdateRecordAudio = { b -> scope.launch { prefs.setRecordAudio(b) } },
                        onUpdateLanguage = { lang: AppLanguage -> scope.launch { prefs.setLanguage(lang) } },
                        onUpdateAiEnabled = { enabled -> scope.launch { prefs.setAiEnabled(enabled) } },
                        onUpdateGeminiKey = { key -> scope.launch { prefs.setGeminiApiKey(key) } },
                        onUpdateAiPrompt = { prompt -> scope.launch { prefs.setAiPrompt(prompt) } },
                        onOpenSystemSettings = {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", packageName, null)
                            )
                            startActivity(intent)
                        }
                    )
                }
            }
        }
    }
}
