package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppThemeMode
import com.example.data.model.ImageQualityOption
import com.example.data.model.OcrLanguage
import com.example.data.model.OrientationOption
import com.example.data.model.PageSizeOption
import com.example.data.model.PinkAccentPreset
import com.example.data.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.pinkScanDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "pinkscan_settings"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val DEFAULT_PAGE_SIZE = stringPreferencesKey("default_page_size")
        val DEFAULT_ORIENTATION = stringPreferencesKey("default_orientation")
        val DEFAULT_IMAGE_QUALITY = stringPreferencesKey("default_image_quality")
        val AUTO_SAVE_TO_LIBRARY = booleanPreferencesKey("auto_save_to_library")
        val DEFAULT_OCR_LANGUAGE = stringPreferencesKey("default_ocr_language")
    }

    val preferencesFlow: Flow<UserPreferences> = context.pinkScanDataStore.data.map { prefs ->
        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
                ?: AppThemeMode.LIGHT,
            accentPreset = prefs[Keys.ACCENT_PRESET]?.let { runCatching { PinkAccentPreset.valueOf(it) }.getOrNull() }
                ?: PinkAccentPreset.SIGNATURE_PINK,
            defaultPageSize = prefs[Keys.DEFAULT_PAGE_SIZE]?.let { runCatching { PageSizeOption.valueOf(it) }.getOrNull() }
                ?: PageSizeOption.A4,
            defaultOrientation = prefs[Keys.DEFAULT_ORIENTATION]?.let { runCatching { OrientationOption.valueOf(it) }.getOrNull() }
                ?: OrientationOption.AUTO,
            defaultImageQuality = prefs[Keys.DEFAULT_IMAGE_QUALITY]?.let { runCatching { ImageQualityOption.valueOf(it) }.getOrNull() }
                ?: ImageQualityOption.HIGH,
            autoSaveToLibrary = prefs[Keys.AUTO_SAVE_TO_LIBRARY] ?: true,
            defaultOcrLanguage = prefs[Keys.DEFAULT_OCR_LANGUAGE]?.let { runCatching { OcrLanguage.valueOf(it) }.getOrNull() }
                ?: OcrLanguage.ENGLISH
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.pinkScanDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentPreset(preset: PinkAccentPreset) {
        context.pinkScanDataStore.edit { it[Keys.ACCENT_PRESET] = preset.name }
    }

    suspend fun setDefaultPageSize(size: PageSizeOption) {
        context.pinkScanDataStore.edit { it[Keys.DEFAULT_PAGE_SIZE] = size.name }
    }

    suspend fun setDefaultOrientation(orientation: OrientationOption) {
        context.pinkScanDataStore.edit { it[Keys.DEFAULT_ORIENTATION] = orientation.name }
    }

    suspend fun setDefaultImageQuality(quality: ImageQualityOption) {
        context.pinkScanDataStore.edit { it[Keys.DEFAULT_IMAGE_QUALITY] = quality.name }
    }

    suspend fun setAutoSaveToLibrary(enabled: Boolean) {
        context.pinkScanDataStore.edit { it[Keys.AUTO_SAVE_TO_LIBRARY] = enabled }
    }

    suspend fun setDefaultOcrLanguage(language: OcrLanguage) {
        context.pinkScanDataStore.edit { it[Keys.DEFAULT_OCR_LANGUAGE] = language.name }
    }
}
