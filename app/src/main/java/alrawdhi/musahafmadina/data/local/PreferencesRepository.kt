package alrawdhi.musahafmadina.data.local

import alrawdhi.musahafmadina.data.model.AudioStorageMode
import alrawdhi.musahafmadina.data.model.PageFrameStyle
import alrawdhi.musahafmadina.data.model.ReadingDisplayMode
import alrawdhi.musahafmadina.data.model.ReadingThemeMode
import alrawdhi.musahafmadina.data.model.ReciterCatalog
import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.mushafDataStore: DataStore<Preferences> by preferencesDataStore(name = "mushaf_prefs")

data class UserPreferences(
    val lastPage: Int = 1,
    val themeMode: ReadingThemeMode = ReadingThemeMode.SEPIA,
    val displayMode: ReadingDisplayMode = ReadingDisplayMode.OFFICIAL_PAGES,
    val pageFrameStyle: PageFrameStyle = PageFrameStyle.NONE,
    val flexibleFontSizeSp: Float = 24f,
    val reversePortraitSwipe: Boolean = false,
    val selectedReciterId: String = ReciterCatalog.reciters.first().id,
    val favoriteReciterIds: Set<String> = emptySet(),
    val dailyReminderEnabled: Boolean = false,
    val reminderHour: Int = 20,
    val reminderMinute: Int = 0,
    val fridayKahfReminderEnabled: Boolean = false,
    val audioStorageMode: AudioStorageMode = AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL,
    val internalDownloadsTreeUri: String = "",
    val externalDownloadsTreeUri: String = "",
    val downloadWifiOnly: Boolean = false,
    val offlineOnlyPlayback: Boolean = false,
    val updateSnoozeUntilMillis: Long = 0L,
    val dismissedUpdateVersion: String = ""
) {
    val activeStorageTreeUri: String
        get() = when (audioStorageMode) {
            AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL -> internalDownloadsTreeUri
            AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL -> externalDownloadsTreeUri
            AudioStorageMode.APP_INTERNAL -> ""
        }

    fun treeUriForMode(mode: AudioStorageMode): String = when (mode) {
        AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL -> internalDownloadsTreeUri
        AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL -> externalDownloadsTreeUri
        AudioStorageMode.APP_INTERNAL -> ""
    }
}

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val LAST_PAGE = intPreferencesKey("last_page")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DISPLAY_MODE = stringPreferencesKey("display_mode")
        val PAGE_FRAME_STYLE = stringPreferencesKey("page_frame_style")
        val FLEXIBLE_FONT_SIZE = floatPreferencesKey("flexible_font_size")
        val REVERSE_PORTRAIT_SWIPE = booleanPreferencesKey("reverse_portrait_swipe")
        val SELECTED_RECITER = stringPreferencesKey("selected_reciter")
        val FAVORITE_RECITERS = stringSetPreferencesKey("favorite_reciters")
        val DAILY_REMINDER_ENABLED = booleanPreferencesKey("daily_reminder_enabled")
        val REMINDER_HOUR = intPreferencesKey("reminder_hour")
        val REMINDER_MINUTE = intPreferencesKey("reminder_minute")
        val FRIDAY_KAHF_ENABLED = booleanPreferencesKey("friday_kahf_enabled")
        val AUDIO_STORAGE_MODE = stringPreferencesKey("audio_storage_mode")
        val INTERNAL_DOWNLOADS_TREE_URI = stringPreferencesKey("internal_downloads_tree_uri")
        val CUSTOM_STORAGE_TREE_URI = stringPreferencesKey("custom_storage_tree_uri")
        val DOWNLOAD_WIFI_ONLY = booleanPreferencesKey("download_wifi_only")
        val OFFLINE_ONLY_PLAYBACK = booleanPreferencesKey("offline_only_playback")
        val UPDATE_SNOOZE_UNTIL = longPreferencesKey("update_snooze_until")
        val DISMISSED_UPDATE_VERSION = stringPreferencesKey("dismissed_update_version")
    }

    val preferencesFlow: Flow<UserPreferences> = context.mushafDataStore.data.map { prefs ->
        UserPreferences(
            lastPage = (prefs[Keys.LAST_PAGE] ?: 1).coerceIn(1, 604),
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                ReadingThemeMode.entries.firstOrNull { it.name == name }
            } ?: ReadingThemeMode.SEPIA,
            displayMode = prefs[Keys.DISPLAY_MODE]?.let { name ->
                ReadingDisplayMode.entries.firstOrNull { it.name == name }
            } ?: ReadingDisplayMode.OFFICIAL_PAGES,
            pageFrameStyle = prefs[Keys.PAGE_FRAME_STYLE]?.let { name ->
                PageFrameStyle.entries.firstOrNull { it.name == name }
            } ?: PageFrameStyle.NONE,
            flexibleFontSizeSp = (prefs[Keys.FLEXIBLE_FONT_SIZE] ?: 24f).coerceIn(18f, 38f),
            reversePortraitSwipe = prefs[Keys.REVERSE_PORTRAIT_SWIPE] ?: false,
            selectedReciterId = prefs[Keys.SELECTED_RECITER] ?: ReciterCatalog.reciters.first().id,
            favoriteReciterIds = prefs[Keys.FAVORITE_RECITERS] ?: emptySet(),
            dailyReminderEnabled = prefs[Keys.DAILY_REMINDER_ENABLED] ?: false,
            reminderHour = prefs[Keys.REMINDER_HOUR] ?: 20,
            reminderMinute = prefs[Keys.REMINDER_MINUTE] ?: 0,
            fridayKahfReminderEnabled = prefs[Keys.FRIDAY_KAHF_ENABLED] ?: false,
            audioStorageMode = AudioStorageMode.fromStoredName(prefs[Keys.AUDIO_STORAGE_MODE]),
            internalDownloadsTreeUri = prefs[Keys.INTERNAL_DOWNLOADS_TREE_URI] ?: "",
            externalDownloadsTreeUri = prefs[Keys.CUSTOM_STORAGE_TREE_URI] ?: "",
            downloadWifiOnly = prefs[Keys.DOWNLOAD_WIFI_ONLY] ?: false,
            offlineOnlyPlayback = prefs[Keys.OFFLINE_ONLY_PLAYBACK] ?: false,
            updateSnoozeUntilMillis = prefs[Keys.UPDATE_SNOOZE_UNTIL] ?: 0L,
            dismissedUpdateVersion = prefs[Keys.DISMISSED_UPDATE_VERSION] ?: ""
        )
    }

    suspend fun setLastPage(page: Int) {
        context.mushafDataStore.edit { it[Keys.LAST_PAGE] = page.coerceIn(1, 604) }
    }

    suspend fun setThemeMode(mode: ReadingThemeMode) {
        context.mushafDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDisplayMode(mode: ReadingDisplayMode) {
        context.mushafDataStore.edit { it[Keys.DISPLAY_MODE] = mode.name }
    }

    suspend fun setPageFrameStyle(style: PageFrameStyle) {
        context.mushafDataStore.edit { it[Keys.PAGE_FRAME_STYLE] = style.name }
    }

    suspend fun setFlexibleFontSize(sizeSp: Float) {
        context.mushafDataStore.edit { it[Keys.FLEXIBLE_FONT_SIZE] = sizeSp.coerceIn(18f, 38f) }
    }

    suspend fun setReversePortraitSwipe(reverse: Boolean) {
        context.mushafDataStore.edit { it[Keys.REVERSE_PORTRAIT_SWIPE] = reverse }
    }

    suspend fun setSelectedReciter(reciterId: String) {
        context.mushafDataStore.edit { it[Keys.SELECTED_RECITER] = reciterId }
    }

    suspend fun toggleFavoriteReciter(reciterId: String) {
        context.mushafDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_RECITERS]?.toMutableSet() ?: mutableSetOf()
            if (reciterId in current) {
                current.remove(reciterId)
            } else {
                current.add(reciterId)
            }
            prefs[Keys.FAVORITE_RECITERS] = current
        }
    }

    suspend fun setDailyReminder(enabled: Boolean, hour: Int, minute: Int) {
        context.mushafDataStore.edit {
            it[Keys.DAILY_REMINDER_ENABLED] = enabled
            it[Keys.REMINDER_HOUR] = hour.coerceIn(0, 23)
            it[Keys.REMINDER_MINUTE] = minute.coerceIn(0, 59)
        }
    }

    suspend fun setFridayKahfReminder(enabled: Boolean) {
        context.mushafDataStore.edit { it[Keys.FRIDAY_KAHF_ENABLED] = enabled }
    }

    suspend fun setAudioStorageLocation(mode: AudioStorageMode, treeUri: String = "") {
        context.mushafDataStore.edit {
            it[Keys.AUDIO_STORAGE_MODE] = mode.name
            if (treeUri.isNotBlank()) {
                when (mode) {
                    AudioStorageMode.DEVICE_DOWNLOADS_INTERNAL -> it[Keys.INTERNAL_DOWNLOADS_TREE_URI] = treeUri
                    AudioStorageMode.DEVICE_DOWNLOADS_EXTERNAL -> it[Keys.CUSTOM_STORAGE_TREE_URI] = treeUri
                    AudioStorageMode.APP_INTERNAL -> Unit
                }
            }
        }
    }

    suspend fun setDownloadWifiOnly(wifiOnly: Boolean) {
        context.mushafDataStore.edit { it[Keys.DOWNLOAD_WIFI_ONLY] = wifiOnly }
    }

    suspend fun setOfflineOnlyPlayback(offlineOnly: Boolean) {
        context.mushafDataStore.edit { it[Keys.OFFLINE_ONLY_PLAYBACK] = offlineOnly }
    }

    suspend fun setUpdateSnooze(untilMillis: Long, versionName: String) {
        context.mushafDataStore.edit {
            it[Keys.UPDATE_SNOOZE_UNTIL] = untilMillis
            it[Keys.DISMISSED_UPDATE_VERSION] = versionName
        }
    }
}
