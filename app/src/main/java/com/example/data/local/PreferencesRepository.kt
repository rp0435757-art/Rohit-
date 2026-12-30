package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppPreferences
import com.example.data.model.ReaderBackground
import com.example.data.model.ReadingMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.inkFlowDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "inkflow_preferences"
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val DEFAULT_MANGA_MODE = stringPreferencesKey("default_manga_mode")
        val DEFAULT_MANHWA_MODE = stringPreferencesKey("default_manhwa_mode")
        val DEFAULT_MANHUA_MODE = stringPreferencesKey("default_manhua_mode")
        val READER_BG = stringPreferencesKey("reader_bg")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val TAP_NAVIGATION = booleanPreferencesKey("tap_navigation")
        val DATA_SAVER = booleanPreferencesKey("data_saver")
        val INCLUDE_SUGGESTIVE = booleanPreferencesKey("include_suggestive")
    }

    val preferencesFlow: Flow<AppPreferences> = context.inkFlowDataStore.data.map { prefs ->
        AppPreferences(
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            defaultMangaMode = ReadingMode.fromStorage(
                prefs[Keys.DEFAULT_MANGA_MODE] ?: ReadingMode.PAGED_RTL.name
            ),
            defaultManhwaMode = ReadingMode.fromStorage(
                prefs[Keys.DEFAULT_MANHWA_MODE] ?: ReadingMode.WEBTOON.name
            ),
            defaultManhuaMode = ReadingMode.fromStorage(
                prefs[Keys.DEFAULT_MANHUA_MODE] ?: ReadingMode.WEBTOON.name
            ),
            readerBackground = ReaderBackground.fromStorage(
                prefs[Keys.READER_BG] ?: ReaderBackground.OLED_BLACK.name
            ),
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            tapNavigation = prefs[Keys.TAP_NAVIGATION] ?: true,
            dataSaver = prefs[Keys.DATA_SAVER] ?: false,
            includeSuggestive = prefs[Keys.INCLUDE_SUGGESTIVE] ?: false
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.inkFlowDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setDefaultMangaMode(mode: ReadingMode) {
        context.inkFlowDataStore.edit { it[Keys.DEFAULT_MANGA_MODE] = mode.name }
    }

    suspend fun setDefaultManhwaMode(mode: ReadingMode) {
        context.inkFlowDataStore.edit { it[Keys.DEFAULT_MANHWA_MODE] = mode.name }
    }

    suspend fun setDefaultManhuaMode(mode: ReadingMode) {
        context.inkFlowDataStore.edit { it[Keys.DEFAULT_MANHUA_MODE] = mode.name }
    }

    suspend fun setReaderBackground(bg: ReaderBackground) {
        context.inkFlowDataStore.edit { it[Keys.READER_BG] = bg.name }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.inkFlowDataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setTapNavigation(enabled: Boolean) {
        context.inkFlowDataStore.edit { it[Keys.TAP_NAVIGATION] = enabled }
    }

    suspend fun setDataSaver(enabled: Boolean) {
        context.inkFlowDataStore.edit { it[Keys.DATA_SAVER] = enabled }
    }

    suspend fun setIncludeSuggestive(enabled: Boolean) {
        context.inkFlowDataStore.edit { it[Keys.INCLUDE_SUGGESTIVE] = enabled }
    }
}
