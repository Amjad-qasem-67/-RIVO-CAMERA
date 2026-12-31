package com.rivocamera.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rivocamera.app.R
import com.rivocamera.app.data.AppLanguage
import com.rivocamera.app.data.GridType
import com.rivocamera.app.data.HardwareCapabilities
import com.rivocamera.app.data.SaveLocationOption
import com.rivocamera.app.data.UserSettings
import com.rivocamera.app.data.VideoQualityOption
import com.rivocamera.app.ui.components.GlassIconButton
import com.rivocamera.app.ui.theme.RivoColors
import com.rivocamera.app.ui.theme.rivoGlassSurface

@Composable
fun SettingsScreen(
    settings: UserSettings,
    capabilities: HardwareCapabilities,
    hasCameraPerm: Boolean,
    hasMicPerm: Boolean,
    hasStoragePerm: Boolean,
    onBack: () -> Unit,
    onUpdatePhotoRes: (String) -> Unit,
    onUpdateVideoQuality: (VideoQualityOption) -> Unit,
    onUpdateFps: (Int) -> Unit,
    onUpdateSaveLocation: (SaveLocationOption) -> Unit,
    onUpdateGrid: (GridType) -> Unit,
    onUpdateHistogram: (Boolean) -> Unit,
    onUpdateLeveler: (Boolean) -> Unit,
    onUpdateGlassIntensity: (Float) -> Unit,
    onUpdateShutterSound: (Boolean) -> Unit,
    onUpdateHaptics: (Boolean) -> Unit,
    onUpdateRecordAudio: (Boolean) -> Unit,
    onUpdateLanguage: (AppLanguage) -> Unit,
    onUpdateAiEnabled: (Boolean) -> Unit,
    onUpdateGeminiKey: (String) -> Unit,
    onUpdateAiPrompt: (String) -> Unit,
    onOpenSystemSettings: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        RivoColors.DeepBlack,
                        RivoColors.DeepPurple.copy(alpha = 0.35f),
                        RivoColors.DeepBlack
                    )
                )
            )
            .systemBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    glassIntensity = settings.glassBlurIntensity
                )
                Text(
                    text = stringResource(R.string.settings_title),
                    color = RivoColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Capture & Video
            SettingsSectionTitle(stringResource(R.string.settings_section_capture))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .rivoGlassSurface(intensity = settings.glassBlurIntensity)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                val resOptions = remember(capabilities.supportedPhotoSizes) {
                    listOf("MAX") + capabilities.supportedPhotoSizes
                        .take(6)
                        .map { "${it.width}x${it.height}" }
                }
                SettingsDropdownRow(
                    title = stringResource(R.string.settings_photo_res),
                    currentLabel = if (settings.photoResolution == "MAX") stringResource(R.string.res_max) else settings.photoResolution,
                    options = resOptions.map { it to if (it == "MAX") stringResource(R.string.res_max) else it },
                    onSelect = onUpdatePhotoRes
                )

                SettingsDropdownRow(
                    title = stringResource(R.string.settings_video_quality),
                    currentLabel = settings.videoQuality.label,
                    options = capabilities.supportedVideoQualities.map { it to it.label },
                    onSelect = onUpdateVideoQuality
                )

                val fpsChoices = remember(capabilities.availableFpsRanges) {
                    val supported = capabilities.availableFpsRanges.map { it.upper }.distinct().sorted()
                    supported.ifEmpty { listOf(30) }
                }
                SettingsDropdownRow(
                    title = stringResource(R.string.settings_fps),
                    currentLabel = "${settings.targetFps} FPS",
                    options = fpsChoices.map { it to "$it FPS" },
                    onSelect = onUpdateFps
                )

                SettingsDropdownRow(
                    title = stringResource(R.string.settings_save_location),
                    currentLabel = settings.saveLocation.displayName,
                    options = SaveLocationOption.entries.map { it to it.displayName },
                    onSelect = onUpdateSaveLocation
                )
            }

            // UI & Assists
            SettingsSectionTitle(stringResource(R.string.settings_section_ui))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .rivoGlassSurface(intensity = settings.glassBlurIntensity)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SettingsDropdownRow(
                    title = stringResource(R.string.settings_grid),
                    currentLabel = gridLabel(settings.gridType),
                    options = GridType.entries.map { it to gridLabel(it) },
                    onSelect = onUpdateGrid
                )
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_histogram),
                    checked = settings.showHistogram,
                    onCheckedChange = onUpdateHistogram
                )
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_leveler),
                    checked = settings.showLeveler,
                    onCheckedChange = onUpdateLeveler
                )
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(stringResource(R.string.settings_glass_intensity), color = RivoColors.TextPrimary, fontSize = 14.sp)
                        Text("${(settings.glassBlurIntensity * 100).toInt()}%", color = RivoColors.LavenderGlow, fontSize = 13.sp)
                    }
                    Slider(
                        value = settings.glassBlurIntensity,
                        onValueChange = onUpdateGlassIntensity,
                        colors = SliderDefaults.colors(
                            thumbColor = RivoColors.LavenderGlow,
                            activeTrackColor = RivoColors.NeonViolet
                        )
                    )
                }
            }

            // Sound & Haptics
            SettingsSectionTitle(stringResource(R.string.settings_sound_haptics))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .rivoGlassSurface(intensity = settings.glassBlurIntensity)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_shutter_sound),
                    checked = settings.shutterSound,
                    onCheckedChange = onUpdateShutterSound
                )
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_haptic_feedback),
                    checked = settings.hapticFeedback,
                    onCheckedChange = onUpdateHaptics
                )
                SettingsSwitchRow(
                    title = stringResource(R.string.settings_record_audio),
                    checked = settings.recordAudio,
                    onCheckedChange = onUpdateRecordAudio
                )
            }

            // Gemini AI photo enhancement
            SettingsSectionTitle("GEMINI AI PHOTO ENHANCEMENT")
            Column(
                modifier = Modifier.fillMaxWidth().rivoGlassSurface(intensity = settings.glassBlurIntensity).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingsSwitchRow("Auto-enhance every photo", settings.aiEnabled, onUpdateAiEnabled)
                OutlinedTextField(
                    value = settings.geminiApiKey,
                    onValueChange = onUpdateGeminiKey,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Gemini API Key") },
                    singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = RivoColors.TextPrimary, unfocusedTextColor = RivoColors.TextPrimary, focusedBorderColor = RivoColors.LavenderGlow, unfocusedBorderColor = RivoColors.RoyalPurple, focusedLabelColor = RivoColors.LavenderGlow, unfocusedLabelColor = RivoColors.TextSecondary)
                )
                OutlinedTextField(
                    value = settings.aiPrompt,
                    onValueChange = onUpdateAiPrompt,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Your photo editing request") },
                    minLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = RivoColors.TextPrimary, unfocusedTextColor = RivoColors.TextPrimary, focusedBorderColor = RivoColors.LavenderGlow, unfocusedBorderColor = RivoColors.RoyalPurple, focusedLabelColor = RivoColors.LavenderGlow, unfocusedLabelColor = RivoColors.TextSecondary)
                )
                Text("AI processing needs internet and may use Google AI API quota. The original is kept if enhancement fails. API key is stored on this device.", color = RivoColors.TextSecondary, fontSize = 12.sp)
            }

            // Language & Privacy
            SettingsSectionTitle(stringResource(R.string.settings_section_general))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .rivoGlassSurface(intensity = settings.glassBlurIntensity)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SettingsDropdownRow(
                    title = stringResource(R.string.settings_language),
                    currentLabel = when (settings.language) {
                        AppLanguage.SYSTEM -> stringResource(R.string.lang_system)
                        AppLanguage.EN -> stringResource(R.string.lang_en)
                        AppLanguage.AR -> stringResource(R.string.lang_ar)
                    },
                    options = listOf(
                        AppLanguage.SYSTEM to stringResource(R.string.lang_system),
                        AppLanguage.EN to stringResource(R.string.lang_en),
                        AppLanguage.AR to stringResource(R.string.lang_ar)
                    ),
                    onSelect = onUpdateLanguage
                )

                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.settings_privacy_perms),
                    color = RivoColors.LavenderGlow,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                PermissionStatusLine(stringResource(R.string.perm_camera_title), hasCameraPerm)
                PermissionStatusLine(stringResource(R.string.perm_mic_title), hasMicPerm)
                PermissionStatusLine(stringResource(R.string.perm_storage_title), hasStoragePerm)
                Text(
                    text = stringResource(R.string.perm_open_settings),
                    color = RivoColors.NeonViolet,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.sp,
                    modifier = Modifier
                        .clickable { onOpenSystemSettings() }
                        .padding(vertical = 4.dp)
                )
            }

            // Hardware Capabilities Inspector
            SettingsSectionTitle(stringResource(R.string.settings_hw_caps))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .rivoGlassSurface(intensity = settings.glassBlurIntensity)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                InfoRow("Camera ID / Level", "${capabilities.cameraId} (${capabilities.hardwareLevelName})")
                InfoRow("Hardware Zoom", "${String.format("%.1f", capabilities.minHardwareZoom)}x – ${String.format("%.1f", capabilities.maxHardwareZoom)}x")
                InfoRow("Optical Zoom", "${String.format("%.1f", capabilities.maxOpticalZoom)}x")
                InfoRow("Manual Sensor (Pro)", if (capabilities.supportsManualSensor) "Supported" else "Limited")
                InfoRow("OIS / EIS", "${capabilities.supportsOis} / ${capabilities.supportsEis}")
                InfoRow("Max FPS / High-Speed", "${capabilities.maxSupportedFps} / ${capabilities.maxHighSpeedFps}")
                InfoRow("Night / Portrait Ext", "${capabilities.supportsNightExtension} / ${capabilities.supportsBokehExtension}")
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SettingsSectionTitle(title: String) {
    Text(
        text = title,
        color = RivoColors.LavenderGlow,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 4.dp)
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = title, color = RivoColors.TextPrimary, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = RivoColors.LavenderGlow,
                checkedTrackColor = RivoColors.RoyalPurple
            )
        )
    }
}

@Composable
private fun <T> SettingsDropdownRow(
    title: String,
    currentLabel: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = true }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = title, color = RivoColors.TextPrimary, fontSize = 14.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = currentLabel, color = RivoColors.LavenderGlow, fontSize = 13.sp)
                Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = RivoColors.LavenderGlow)
            }
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.background(RivoColors.Obsidian)
        ) {
            options.forEach { (value, label) ->
                DropdownMenuItem(
                    text = { Text(label, color = RivoColors.TextPrimary) },
                    onClick = {
                        expanded = false
                        onSelect(value)
                    }
                )
            }
        }
    }
}

@Composable
private fun PermissionStatusLine(label: String, granted: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = RivoColors.TextSecondary, fontSize = 13.sp)
        Text(
            text = if (granted) stringResource(R.string.perm_granted) else stringResource(R.string.perm_missing),
            color = if (granted) RivoColors.SuccessGreen else RivoColors.WarningAmber,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = RivoColors.TextSecondary, fontSize = 12.sp)
        Text(value, color = RivoColors.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun gridLabel(gridType: GridType): String = when (gridType) {
    GridType.OFF -> stringResource(R.string.grid_off)
    GridType.THIRDS -> stringResource(R.string.grid_thirds)
    GridType.GOLDEN -> stringResource(R.string.grid_golden)
    GridType.CROSSHAIR -> stringResource(R.string.grid_crosshair)
}
