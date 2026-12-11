package com.tiendatv.player.config

import com.tiendatv.player.BuildConfig

/**
 * Central branding and default server configuration for TiendaTV Player.
 * To pre-configure a default Xtream Codes server for all customers, set either
 * DEFAULT_XTREAM_SERVER in app/build.gradle.kts or override DEFAULT_SERVER_URL below.
 */
object AppConfig {
    const val APP_NAME = "TiendaTV"
    const val APP_VERSION = BuildConfig.VERSION_NAME
    const val VERSION_CODE = BuildConfig.VERSION_CODE
    const val USER_AGENT = "TiendaTVPlayer/1.0 (AndroidTV; ExoPlayer)"
    const val STREAM_USER_AGENT = "VLC/3.0.20 LibVLC/3.0.20 (TiendaTV/${BuildConfig.VERSION_NAME})"

    const val VERSION_CHECK_URL =
        "https://github.com/holatiendatv-creator/tiendatv/releases/download/latest/version.json"
    const val SELLER_WHATSAPP_NUMBER = "16047219815"
    const val SELLER_WHATSAPP_DISPLAY = "+1 (604) 721-9815"
    const val SYNC_ENDPOINT_URL = "https://books.tiendatv.net/tiendatv-sync.php"
    const val MAC_API_URL = "https://books.tiendatv.net/panel/mac-api.php"
    const val MAC_API_SECRET = "ttv_9k4M7pQ2xR8vL3nW6zB1cF5hJ0dS"
    const val LATEST_APK_URL =
        "https://github.com/holatiendatv-creator/tiendatv/releases/download/latest/TiendaTV-latest.apk"

    /**
     * Optional pre-configured Xtream server URL (e.g., "http://tv.tiendatv.example:8080").
     * When non-blank, the Xtream login screen pre-fills this server URL automatically.
     */
    val DEFAULT_SERVER_URL: String
        get() = BuildConfig.DEFAULT_XTREAM_SERVER

    /** Batch size for streaming catalog inserts into Room (keeps RAM low on Firestick). */
    const val DB_INSERT_BATCH_SIZE = 2_000

    /** Page size for fast incremental grid loading across 80,000+ items. */
    const val CATALOG_PAGE_SIZE = 120

    /** Maximum automatic reconnect attempts on dropped live or VOD streams. */
    const val MAX_PLAYER_RETRIES = 5

    /** Keywords used to auto-flag adult/restricted categories for Parental Control PIN. */
    val ADULT_CATEGORY_KEYWORDS = listOf(
        "xxx", "adult", "adulto", "adultos", "+18", "18+", "porn", "erotic", "onlyfans"
    )
}
