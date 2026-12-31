package com.rivocamera.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "rivo_camera_prefs")

data class UserSettings(
    val gridType: GridType = GridType.THIRDS,
    val showHistogram: Boolean = false,
    val showLeveler: Boolean = true,
    val glassBlurIntensity: Float = 0.85f,
    val shutterSound: Boolean = true,
    val hapticFeedback: Boolean = true,
    val recordAudio: Boolean = true,
    val videoQuality: VideoQualityOption = VideoQualityOption.FHD_1080P,
    val targetFps: Int = 30,
    val photoResolution: String = "MAX",
    val saveLocation: SaveLocationOption = SaveLocationOption.DCIM,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val aiEnabled: Boolean = false,
    val geminiApiKey: String = "",
    val aiPrompt: String = "Enhance this photo naturally, improve lighting and detail, upscale to 4K, preserve the subject and composition."
)

class AppPreferences(private val context: Context) {

    private object Keys {
        val GRID_TYPE = stringPreferencesKey("grid_type")
        val SHOW_HISTOGRAM = booleanPreferencesKey("show_histogram")
        val SHOW_LEVELER = booleanPreferencesKey("show_leveler")
        val GLASS_INTENSITY = floatPreferencesKey("glass_intensity")
        val SHUTTER_SOUND = booleanPreferencesKey("shutter_sound")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val RECORD_AUDIO = booleanPreferencesKey("record_audio")
        val VIDEO_QUALITY = stringPreferencesKey("video_quality")
        val TARGET_FPS = intPreferencesKey("target_fps")
        val PHOTO_RES = stringPreferencesKey("photo_res")
        val SAVE_LOCATION = stringPreferencesKey("save_location")
        val LANGUAGE = stringPreferencesKey("language")
        val AI_ENABLED = booleanPreferencesKey("ai_enabled")
        val GEMINI_KEY = stringPreferencesKey("gemini_api_key")
        val AI_PROMPT = stringPreferencesKey("ai_prompt")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            gridType = prefs[Keys.GRID_TYPE]?.let { runCatching { GridType.valueOf(it) }.getOrNull() }
                ?: GridType.THIRDS,
            showHistogram = prefs[Keys.SHOW_HISTOGRAM] ?: false,
            showLeveler = prefs[Keys.SHOW_LEVELER] ?: true,
            glassBlurIntensity = prefs[Keys.GLASS_INTENSITY] ?: 0.85f,
            shutterSound = prefs[Keys.SHUTTER_SOUND] ?: true,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            recordAudio = prefs[Keys.RECORD_AUDIO] ?: true,
            videoQuality = prefs[Keys.VIDEO_QUALITY]?.let {
                runCatching { VideoQualityOption.valueOf(it) }.getOrNull()
            } ?: VideoQualityOption.FHD_1080P,
            targetFps = prefs[Keys.TARGET_FPS] ?: 30,
            photoResolution = prefs[Keys.PHOTO_RES] ?: "MAX",
            saveLocation = prefs[Keys.SAVE_LOCATION]?.let {
                runCatching { SaveLocationOption.valueOf(it) }.getOrNull()
            } ?: SaveLocationOption.DCIM,
            language = prefs[Keys.LANGUAGE]?.let {
                runCatching { AppLanguage.valueOf(it) }.getOrNull()
            } ?: AppLanguage.SYSTEM,
            aiEnabled = prefs[Keys.AI_ENABLED] ?: false,
            geminiApiKey = prefs[Keys.GEMINI_KEY] ?: "",
            aiPrompt = prefs[Keys.AI_PROMPT] ?: "Enhance this photo naturally, improve lighting and detail, upscale to 4K, preserve the subject and composition."
        )
    }

    suspend fun setGridType(gridType: GridType) {
        context.dataStore.edit { it[Keys.GRID_TYPE] = gridType.name }
    }

    suspend fun setShowHistogram(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_HISTOGRAM] = enabled }
    }

    suspend fun setShowLeveler(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_LEVELER] = enabled }
    }

    suspend fun setGlassBlurIntensity(value: Float) {
        context.dataStore.edit { it[Keys.GLASS_INTENSITY] = value.coerceIn(0f, 1f) }
    }

    suspend fun setShutterSound(enabled: Boolean) {
        context.dataStore.edit { it[Keys.SHUTTER_SOUND] = enabled }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.dataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    }

    suspend fun setRecordAudio(enabled: Boolean) {
        context.dataStore.edit { it[Keys.RECORD_AUDIO] = enabled }
    }

    suspend fun setVideoQuality(quality: VideoQualityOption) {
        context.dataStore.edit { it[Keys.VIDEO_QUALITY] = quality.name }
    }

    suspend fun setTargetFps(fps: Int) {
        context.dataStore.edit { it[Keys.TARGET_FPS] = fps }
    }

    suspend fun setPhotoResolution(res: String) {
        context.dataStore.edit { it[Keys.PHOTO_RES] = res }
    }

    suspend fun setSaveLocation(location: SaveLocationOption) {
        context.dataStore.edit { it[Keys.SAVE_LOCATION] = location.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setAiEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AI_ENABLED] = enabled }
    }

    suspend fun setGeminiApiKey(apiKey: String) {
        context.dataStore.edit { it[Keys.GEMINI_KEY] = apiKey.trim() }
    }

    suspend fun setAiPrompt(prompt: String) {
        context.dataStore.edit { it[Keys.AI_PROMPT] = prompt }
    }
}
