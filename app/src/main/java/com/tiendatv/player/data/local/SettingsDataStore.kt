package com.tiendatv.player.data.local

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
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.tiendatv.player.config.AppConfig
import com.tiendatv.player.player.BufferPreset
import com.tiendatv.player.player.LiveStreamFormat
import com.tiendatv.player.player.SecureDnsMode
import com.tiendatv.player.player.VideoAspectMode
import com.tiendatv.player.ui.theme.themePresetForId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tiendaDataStore: DataStore<Preferences> by preferencesDataStore(name = "tiendatv_settings")

enum class AppLanguage(val code: String) {
    ES("es"),
    EN("en"),
    PT("pt");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ES
    }
}

enum class ResumeBehavior {
    ASK,
    ALWAYS_RESUME,
    START_OVER;

    companion object {
        fun fromName(name: String?): ResumeBehavior =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: ALWAYS_RESUME
    }
}

enum class CatalogSyncFrequency(val intervalMs: Long) {
    AUTO(12L * 60L * 60L * 1000L),          // Smart automatic (every 12h on open)
    DAILY(24L * 60L * 60L * 1000L),         // Daily (24h)
    EVERY_2_DAYS(48L * 60L * 60L * 1000L),  // Every 2 days (48h)
    WEEKLY(7L * 24L * 60L * 60L * 1000L);   // Weekly (7 days)

    companion object {
        fun fromName(name: String?): CatalogSyncFrequency =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: AUTO
    }
}

data class ViewerProfile(
    val id: String,
    val name: String,
    val isKids: Boolean = false,
    val slotIndex: Int = 0,
    val pin: String? = null,
    val childAge: Int? = null,
    val avatarId: Int? = null,
    val languageCode: String? = null
)

val DefaultViewerProfiles = listOf(
    ViewerProfile(id = "principal", name = "Principal", isKids = false, slotIndex = 0)
)

data class UserSettings(
    val darkCinemaMode: Boolean = true,
    val themeId: String = "noche",
    val language: AppLanguage = AppLanguage.ES,
    val bufferPreset: BufferPreset = BufferPreset.BALANCED,
    val liveStreamFormat: LiveStreamFormat = LiveStreamFormat.AUTO,
    val secureDnsMode: SecureDnsMode = SecureDnsMode.AUTO,
    val preferSoftwareDecoder: Boolean = false,
    val showStatsOverlay: Boolean = false,
    val defaultAspectMode: VideoAspectMode = VideoAspectMode.FIT,
    val parentalEnabled: Boolean = false,
    val parentalPin: String = "0000",
    // Watching & Playback
    val openOnLastChannel: Boolean = false,
    val autoPlayNextEpisode: Boolean = true,
    val sleepTimerMinutes: Int = 0,
    val resumeBehavior: ResumeBehavior = ResumeBehavior.ALWAYS_RESUME,
    val defaultAudioLang: String = "auto",
    val defaultSubtitleLang: String = "off",
    val subtitleScale: Float = 1.0f,
    val epgOnlyWithProgram: Boolean = false,
    val use24HourClock: Boolean = false,
    // Hidden categories ("$profileId|$type|$categoryId")
    val hiddenCategoryKeys: Set<String> = emptySet(),
    val contentLanguageFilter: ContentLanguageFilter = ContentLanguageFilter.ALL,
    val lastPanelContentLanguage: String = "",
    // People profiles (Principal / Kids / custom)
    val viewerProfiles: List<ViewerProfile> = DefaultViewerProfiles,
    val activeViewerProfileId: String = "principal",
    val askProfileOnLaunch: Boolean = false,
    // Last channel + Cross-device sync
    val lastLiveChannelUid: String = "",
    val syncCode: String = "",
    val syncEndpointUrl: String = AppConfig.SYNC_ENDPOINT_URL,
    val lastRenewalReminderDay: Long = 0L,
    val viewerProfilesUpdatedAt: Long = 0L,
    val catalogSyncFrequency: CatalogSyncFrequency = CatalogSyncFrequency.AUTO,
    val lastCatalogSyncMs: Long = 0L,
    val stillWatchingHours: Int = 4,
    val requirePinForPrincipal: Boolean = false,
    val useArrowPin: Boolean = false,
    val arrowPinCode: String = "UUDR"
) {
    val activeViewerProfile: ViewerProfile
        get() = viewerProfiles.firstOrNull { it.id == activeViewerProfileId }
            ?: viewerProfiles.firstOrNull()
            ?: DefaultViewerProfiles.first()

    val isKidsModeActive: Boolean
        get() = activeViewerProfile.isKids

    /**
     * Principal (slotIndex == 0) uses the exact playlist profileId (preserving 100% of existing history/favorites).
     * Additional family/Kids profiles get their own isolated derived ID with zero Room schema migration.
     */
    fun effectiveUserDataProfileId(playlistProfileId: Long): Long {
        val slot = activeViewerProfile.slotIndex
        return if (slot <= 0) playlistProfileId else playlistProfileId * 1000L + slot
    }
}

class SettingsDataStore(private val context: Context) {

    private val gson = Gson()
    private val viewerListType = object : TypeToken<List<ViewerProfile>>() {}.type

    private object Keys {
        val DARK_CINEMA_MODE = booleanPreferencesKey("dark_cinema_mode")
        val THEME_ID = stringPreferencesKey("theme_id")
        val LANGUAGE = stringPreferencesKey("language")
        val BUFFER_PRESET = stringPreferencesKey("buffer_preset")
        val LIVE_STREAM_FORMAT = stringPreferencesKey("live_stream_format")
        val SECURE_DNS_MODE = stringPreferencesKey("secure_dns_mode")
        val PREFER_SOFTWARE_DECODER = booleanPreferencesKey("prefer_software_decoder")
        val SHOW_STATS_OVERLAY = booleanPreferencesKey("show_stats_overlay")
        val DEFAULT_ASPECT_MODE = stringPreferencesKey("default_aspect_mode")
        val PARENTAL_ENABLED = booleanPreferencesKey("parental_enabled")
        val PARENTAL_PIN = stringPreferencesKey("parental_pin")

        val OPEN_ON_LAST_CHANNEL = booleanPreferencesKey("open_on_last_channel")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next_episode")
        val SLEEP_TIMER_MIN = intPreferencesKey("sleep_timer_min")
        val RESUME_BEHAVIOR = stringPreferencesKey("resume_behavior")
        val DEFAULT_AUDIO_LANG = stringPreferencesKey("default_audio_lang")
        val DEFAULT_SUB_LANG = stringPreferencesKey("default_sub_lang")
        val SUBTITLE_SCALE = floatPreferencesKey("subtitle_scale")
        val EPG_ONLY_WITH_PROG = booleanPreferencesKey("epg_only_with_prog")
        val USE_24H_CLOCK = booleanPreferencesKey("use_24h_clock")

        val HIDDEN_CATEGORIES = stringSetPreferencesKey("hidden_category_keys")
        val CONTENT_LANGUAGE_FILTER = stringPreferencesKey("content_language_filter")
        val LAST_PANEL_CONTENT_LANG = stringPreferencesKey("last_panel_content_lang")
        val VIEWER_PROFILES_JSON = stringPreferencesKey("viewer_profiles_json")
        val ACTIVE_VIEWER_PROFILE_ID = stringPreferencesKey("active_viewer_profile_id")
        val ASK_PROFILE_ON_LAUNCH = booleanPreferencesKey("ask_profile_on_launch")

        val LAST_LIVE_UID = stringPreferencesKey("last_live_uid")
        val SYNC_CODE = stringPreferencesKey("sync_code")
        val SYNC_ENDPOINT_URL = stringPreferencesKey("sync_endpoint_url")
        val LAST_RENEWAL_REMINDER_DAY = longPreferencesKey("last_renewal_reminder_day")
        val VIEWER_PROFILES_UPDATED_AT = longPreferencesKey("viewer_profiles_updated_at")
        val CATALOG_SYNC_FREQ = stringPreferencesKey("catalog_sync_freq")
        val LAST_CATALOG_SYNC_MS = longPreferencesKey("last_catalog_sync_ms")
        val STILL_WATCHING_HOURS = intPreferencesKey("still_watching_hours")
        val REQUIRE_PIN_FOR_PRINCIPAL = booleanPreferencesKey("require_pin_for_principal")
        val USE_ARROW_PIN = booleanPreferencesKey("use_arrow_pin")
        val ARROW_PIN_CODE = stringPreferencesKey("arrow_pin_code")
    }

    val settingsFlow: Flow<UserSettings> = context.tiendaDataStore.data.map { prefs ->
        val legacyDark = prefs[Keys.DARK_CINEMA_MODE] ?: true
        val savedThemeId = prefs[Keys.THEME_ID] ?: if (legacyDark) "noche" else "atardecer"
        val resolvedPreset = themePresetForId(savedThemeId, fallbackDark = legacyDark)
        val parsedProfiles: List<ViewerProfile> = runCatching {
            val raw = prefs[Keys.VIEWER_PROFILES_JSON]
            if (raw.isNullOrBlank()) DefaultViewerProfiles
            else (gson.fromJson<List<ViewerProfile>>(raw, viewerListType) ?: DefaultViewerProfiles)
                .ifEmpty { DefaultViewerProfiles }
        }.getOrDefault(DefaultViewerProfiles)

        val activeVpId = prefs[Keys.ACTIVE_VIEWER_PROFILE_ID] ?: "principal"
        val activeVp = parsedProfiles.firstOrNull { it.id == activeVpId }
            ?: parsedProfiles.firstOrNull()
            ?: DefaultViewerProfiles.first()
        UserSettings(
            darkCinemaMode = resolvedPreset.isDark,
            themeId = resolvedPreset.id,
            language = AppLanguage.fromCode(activeVp.languageCode ?: prefs[Keys.LANGUAGE]),
            bufferPreset = BufferPreset.fromName(prefs[Keys.BUFFER_PRESET]),
            liveStreamFormat = LiveStreamFormat.fromName(prefs[Keys.LIVE_STREAM_FORMAT]),
            secureDnsMode = SecureDnsMode.fromName(prefs[Keys.SECURE_DNS_MODE]),
            preferSoftwareDecoder = prefs[Keys.PREFER_SOFTWARE_DECODER] ?: false,
            showStatsOverlay = prefs[Keys.SHOW_STATS_OVERLAY] ?: false,
            defaultAspectMode = VideoAspectMode.fromName(prefs[Keys.DEFAULT_ASPECT_MODE]),
            parentalEnabled = prefs[Keys.PARENTAL_ENABLED] ?: false,
            parentalPin = prefs[Keys.PARENTAL_PIN] ?: "0000",
            openOnLastChannel = prefs[Keys.OPEN_ON_LAST_CHANNEL] ?: false,
            autoPlayNextEpisode = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            sleepTimerMinutes = prefs[Keys.SLEEP_TIMER_MIN] ?: 0,
            resumeBehavior = ResumeBehavior.fromName(prefs[Keys.RESUME_BEHAVIOR]),
            defaultAudioLang = prefs[Keys.DEFAULT_AUDIO_LANG] ?: "auto",
            defaultSubtitleLang = prefs[Keys.DEFAULT_SUB_LANG] ?: "off",
            subtitleScale = prefs[Keys.SUBTITLE_SCALE] ?: 1.0f,
            epgOnlyWithProgram = prefs[Keys.EPG_ONLY_WITH_PROG] ?: false,
            use24HourClock = prefs[Keys.USE_24H_CLOCK] ?: false,
            hiddenCategoryKeys = prefs[Keys.HIDDEN_CATEGORIES] ?: emptySet(),
            contentLanguageFilter = ContentLanguageFilter.fromCode(prefs[Keys.CONTENT_LANGUAGE_FILTER]),
            lastPanelContentLanguage = prefs[Keys.LAST_PANEL_CONTENT_LANG] ?: "",
            viewerProfiles = parsedProfiles,
            activeViewerProfileId = prefs[Keys.ACTIVE_VIEWER_PROFILE_ID] ?: "principal",
            askProfileOnLaunch = prefs[Keys.ASK_PROFILE_ON_LAUNCH] ?: false,
            lastLiveChannelUid = prefs[Keys.LAST_LIVE_UID] ?: "",
            syncCode = prefs[Keys.SYNC_CODE] ?: "",
            syncEndpointUrl = prefs[Keys.SYNC_ENDPOINT_URL]?.takeIf { it.isNotBlank() } ?: AppConfig.SYNC_ENDPOINT_URL,
            lastRenewalReminderDay = prefs[Keys.LAST_RENEWAL_REMINDER_DAY] ?: 0L,
            viewerProfilesUpdatedAt = prefs[Keys.VIEWER_PROFILES_UPDATED_AT] ?: 0L,
            catalogSyncFrequency = CatalogSyncFrequency.fromName(prefs[Keys.CATALOG_SYNC_FREQ]),
            lastCatalogSyncMs = prefs[Keys.LAST_CATALOG_SYNC_MS] ?: 0L,
            stillWatchingHours = prefs[Keys.STILL_WATCHING_HOURS] ?: 4,
            requirePinForPrincipal = prefs[Keys.REQUIRE_PIN_FOR_PRINCIPAL] ?: false,
            useArrowPin = prefs[Keys.USE_ARROW_PIN] ?: false,
            arrowPinCode = prefs[Keys.ARROW_PIN_CODE]?.takeIf { it.length == 4 } ?: "UUDR"
        )
    }

    suspend fun setDarkCinemaMode(enabled: Boolean) {
        context.tiendaDataStore.edit {
            it[Keys.DARK_CINEMA_MODE] = enabled
            it[Keys.THEME_ID] = if (enabled) "noche" else "atardecer"
        }
    }

    suspend fun setThemeId(themeId: String) {
        val preset = themePresetForId(themeId, fallbackDark = true)
        context.tiendaDataStore.edit {
            it[Keys.THEME_ID] = preset.id
            it[Keys.DARK_CINEMA_MODE] = preset.isDark
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.tiendaDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setContentLanguageFilter(filter: ContentLanguageFilter) {
        context.tiendaDataStore.edit { it[Keys.CONTENT_LANGUAGE_FILTER] = filter.code }
    }

    suspend fun applyPanelContentLanguage(panelCode: String) {
        val filter = ContentLanguageFilter.fromCode(panelCode)
        context.tiendaDataStore.edit { prefs ->
            prefs[Keys.LAST_PANEL_CONTENT_LANG] = filter.code
            prefs[Keys.CONTENT_LANGUAGE_FILTER] = filter.code
            // If admin activated an English-only client, also set English UI & audio defaults automatically
            if (filter == ContentLanguageFilter.EN) {
                prefs[Keys.LANGUAGE] = AppLanguage.EN.code
                if ((prefs[Keys.DEFAULT_AUDIO_LANG] ?: "auto") == "auto") {
                    prefs[Keys.DEFAULT_AUDIO_LANG] = "en"
                }
            }
        }
    }

    suspend fun setBufferPreset(preset: BufferPreset) {
        context.tiendaDataStore.edit { it[Keys.BUFFER_PRESET] = preset.name }
    }

    suspend fun setLiveStreamFormat(format: LiveStreamFormat) {
        context.tiendaDataStore.edit { it[Keys.LIVE_STREAM_FORMAT] = format.name }
    }

    suspend fun setSecureDnsMode(mode: SecureDnsMode) {
        context.tiendaDataStore.edit { it[Keys.SECURE_DNS_MODE] = mode.name }
    }

    suspend fun setPreferSoftwareDecoder(prefer: Boolean) {
        context.tiendaDataStore.edit { it[Keys.PREFER_SOFTWARE_DECODER] = prefer }
    }

    suspend fun setShowStatsOverlay(show: Boolean) {
        context.tiendaDataStore.edit { it[Keys.SHOW_STATS_OVERLAY] = show }
    }

    suspend fun setDefaultAspectMode(mode: VideoAspectMode) {
        context.tiendaDataStore.edit { it[Keys.DEFAULT_ASPECT_MODE] = mode.name }
    }

    suspend fun setParentalControl(enabled: Boolean, pin: String, updatedAt: Long = System.currentTimeMillis()) {
        context.tiendaDataStore.edit {
            it[Keys.PARENTAL_ENABLED] = enabled
            if (pin.length == 4) {
                it[Keys.PARENTAL_PIN] = pin
            }
            it[Keys.VIEWER_PROFILES_UPDATED_AT] = updatedAt
        }
    }

    suspend fun setOpenOnLastChannel(enabled: Boolean) {
        context.tiendaDataStore.edit { it[Keys.OPEN_ON_LAST_CHANNEL] = enabled }
    }

    suspend fun setAutoPlayNextEpisode(enabled: Boolean) {
        context.tiendaDataStore.edit { it[Keys.AUTO_PLAY_NEXT] = enabled }
    }

    suspend fun setSleepTimerMinutes(minutes: Int) {
        context.tiendaDataStore.edit { it[Keys.SLEEP_TIMER_MIN] = minutes }
    }

    suspend fun setStillWatchingHours(hours: Int) {
        context.tiendaDataStore.edit { it[Keys.STILL_WATCHING_HOURS] = hours.coerceAtLeast(0) }
    }

    suspend fun setRequirePinForPrincipal(enabled: Boolean, updatedAt: Long = System.currentTimeMillis()) {
        context.tiendaDataStore.edit {
            it[Keys.REQUIRE_PIN_FOR_PRINCIPAL] = enabled
            it[Keys.VIEWER_PROFILES_UPDATED_AT] = updatedAt
        }
    }

    suspend fun setUseArrowPin(enabled: Boolean, updatedAt: Long = System.currentTimeMillis()) {
        context.tiendaDataStore.edit {
            it[Keys.USE_ARROW_PIN] = enabled
            it[Keys.VIEWER_PROFILES_UPDATED_AT] = updatedAt
        }
    }

    suspend fun setArrowPinCode(code: String, updatedAt: Long = System.currentTimeMillis()) {
        val clean = code.uppercase().filter { it in "UDLR" }
        if (clean.length == 4) {
            context.tiendaDataStore.edit {
                it[Keys.ARROW_PIN_CODE] = clean
                it[Keys.VIEWER_PROFILES_UPDATED_AT] = updatedAt
            }
        }
    }

    suspend fun setResumeBehavior(behavior: ResumeBehavior) {
        context.tiendaDataStore.edit { it[Keys.RESUME_BEHAVIOR] = behavior.name }
    }

    suspend fun setDefaultAudioLang(lang: String) {
        context.tiendaDataStore.edit { it[Keys.DEFAULT_AUDIO_LANG] = lang }
    }

    suspend fun setDefaultSubtitleLang(lang: String) {
        context.tiendaDataStore.edit { it[Keys.DEFAULT_SUB_LANG] = lang }
    }

    suspend fun setSubtitleScale(scale: Float) {
        context.tiendaDataStore.edit { it[Keys.SUBTITLE_SCALE] = scale }
    }

    suspend fun setEpgOnlyWithProgram(enabled: Boolean) {
        context.tiendaDataStore.edit { it[Keys.EPG_ONLY_WITH_PROG] = enabled }
    }

    suspend fun setUse24HourClock(enabled: Boolean) {
        context.tiendaDataStore.edit { it[Keys.USE_24H_CLOCK] = enabled }
    }

    suspend fun toggleCategoryHidden(key: String) {
        context.tiendaDataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_CATEGORIES] ?: emptySet()
            prefs[Keys.HIDDEN_CATEGORIES] = if (current.contains(key)) current - key else current + key
        }
    }

    suspend fun clearHiddenCategoriesForPrefix(prefix: String) {
        context.tiendaDataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_CATEGORIES] ?: emptySet()
            prefs[Keys.HIDDEN_CATEGORIES] = current.filterNot { it.startsWith(prefix) }.toSet()
        }
    }

    suspend fun saveViewerProfiles(
        profiles: List<ViewerProfile>,
        activeId: String,
        updatedAt: Long = System.currentTimeMillis()
    ) {
        context.tiendaDataStore.edit {
            it[Keys.VIEWER_PROFILES_JSON] = gson.toJson(profiles)
            it[Keys.ACTIVE_VIEWER_PROFILE_ID] = activeId
            it[Keys.VIEWER_PROFILES_UPDATED_AT] = updatedAt
        }
    }

    suspend fun setActiveViewerProfile(id: String) {
        context.tiendaDataStore.edit { it[Keys.ACTIVE_VIEWER_PROFILE_ID] = id }
    }

    suspend fun setViewerProfilePin(
        profiles: List<ViewerProfile>,
        targetId: String,
        newPin: String,
        updatedAt: Long = System.currentTimeMillis()
    ) {
        val updated = profiles.map { vp ->
            if (vp.id == targetId) vp.copy(pin = newPin.trim().ifBlank { null }) else vp
        }
        context.tiendaDataStore.edit {
            it[Keys.VIEWER_PROFILES_JSON] = gson.toJson(updated)
            it[Keys.VIEWER_PROFILES_UPDATED_AT] = updatedAt
        }
    }

    suspend fun setViewerProfileAvatar(
        profiles: List<ViewerProfile>,
        targetId: String,
        avatarId: Int,
        updatedAt: Long = System.currentTimeMillis()
    ) {
        val updated = profiles.map { vp ->
            if (vp.id == targetId) vp.copy(avatarId = avatarId) else vp
        }
        context.tiendaDataStore.edit {
            it[Keys.VIEWER_PROFILES_JSON] = gson.toJson(updated)
            it[Keys.VIEWER_PROFILES_UPDATED_AT] = updatedAt
        }
    }

    suspend fun updateViewerProfile(
        profiles: List<ViewerProfile>,
        targetId: String,
        newChildAge: Int?,
        newPin: String?,
        updatedAt: Long = System.currentTimeMillis()
    ) {
        val updated = profiles.map { vp ->
            if (vp.id == targetId) {
                vp.copy(
                    childAge = if (vp.isKids) newChildAge?.coerceIn(1, 17) else null,
                    pin = newPin?.trim()?.ifBlank { null }
                )
            } else vp
        }
        context.tiendaDataStore.edit {
            it[Keys.VIEWER_PROFILES_JSON] = gson.toJson(updated)
            it[Keys.VIEWER_PROFILES_UPDATED_AT] = updatedAt
        }
    }

    suspend fun setViewerProfileLanguage(
        profiles: List<ViewerProfile>,
        targetId: String,
        language: AppLanguage,
        updatedAt: Long = System.currentTimeMillis()
    ) {
        val updated = profiles.map { vp ->
            if (vp.id == targetId) vp.copy(languageCode = language.code) else vp
        }
        context.tiendaDataStore.edit {
            it[Keys.VIEWER_PROFILES_JSON] = gson.toJson(updated)
            it[Keys.VIEWER_PROFILES_UPDATED_AT] = updatedAt
            if (targetId == "principal") {
                it[Keys.LANGUAGE] = language.code
            }
        }
    }

    suspend fun setAskProfileOnLaunch(enabled: Boolean, updatedAt: Long = System.currentTimeMillis()) {
        context.tiendaDataStore.edit {
            it[Keys.ASK_PROFILE_ON_LAUNCH] = enabled
            it[Keys.VIEWER_PROFILES_UPDATED_AT] = updatedAt
        }
    }

    suspend fun setLastLiveChannelUid(uid: String) {
        context.tiendaDataStore.edit { it[Keys.LAST_LIVE_UID] = uid }
    }

    suspend fun setSyncCode(code: String) {
        context.tiendaDataStore.edit { it[Keys.SYNC_CODE] = code }
    }

    suspend fun setLastRenewalReminderDay(epochDay: Long) {
        context.tiendaDataStore.edit { it[Keys.LAST_RENEWAL_REMINDER_DAY] = epochDay }
    }

    suspend fun setCatalogSyncFrequency(freq: CatalogSyncFrequency) {
        context.tiendaDataStore.edit { it[Keys.CATALOG_SYNC_FREQ] = freq.name }
    }

    suspend fun setLastCatalogSyncMs(timestampMs: Long) {
        context.tiendaDataStore.edit { it[Keys.LAST_CATALOG_SYNC_MS] = timestampMs }
    }
}
