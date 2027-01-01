package com.tiendatv.player.data.local

import android.content.Context
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Lightweight, zero-overhead local store for viewer watch statistics and
 * TiendaTV+ savings estimates (modeled after tiendatv.net CAD reference rates).
 *
 * Uses SharedPreferences with batched writes (every ~15s of active playback)
 * so Firestick RAM and flash wear remain unaffected.
 */
data class SavingsServiceItem(
    val id: String,
    val nameEn: String,
    val nameEs: String,
    val namePt: String,
    val subtitleEn: String,
    val subtitleEs: String,
    val subtitlePt: String,
    val monthlyCad: Double,
    val defaultSelected: Boolean
) {
    fun localizedName(lang: AppLanguage): String = when (lang) {
        AppLanguage.ES -> nameEs
        AppLanguage.EN -> nameEn
        AppLanguage.PT -> namePt
    }

    fun localizedSubtitle(lang: AppLanguage): String = when (lang) {
        AppLanguage.ES -> subtitleEs
        AppLanguage.EN -> subtitleEn
        AppLanguage.PT -> subtitlePt
    }
}

data class WatchStatsSnapshot(
    val totalWatchSeconds: Long = 0L,
    val liveWatchSeconds: Long = 0L,
    val movieWatchSeconds: Long = 0L,
    val seriesWatchSeconds: Long = 0L,
    val moviesWatchedCount: Int = 0,
    val episodesWatchedCount: Int = 0,
    val skipIntroSecondsSaved: Long = 0L,
    val skipIntroCount: Int = 0,
    val firstTrackedAtMs: Long = 0L,
    val selectedServiceIds: Set<String> = WatchStatsStore.DEFAULT_SELECTED_SERVICE_IDS,
    val useYearlyPlanRate: Boolean = true
)

data class SavingsBreakdown(
    val planTierName: String,
    val screenCount: Int,
    val replacedMonthlyCad: Double,
    val replacedYearlyCad: Double,
    val tiendaMonthlyCad: Double,
    val tiendaYearlyCad: Double,
    val monthlySavingsCad: Double,
    val yearlySavingsCad: Double,
    val yearlyPlanBonusSavingsCad: Double,
    val activeMonths: Double,
    val estimatedSavingsSoFarCad: Double,
    val hasAccountStartDate: Boolean
)

object WatchStatsStore {
    private const val PREFS_NAME = "tiendatv_watch_stats"
    private const val KEY_TOTAL_SEC = "total_watch_sec"
    private const val KEY_LIVE_SEC = "live_watch_sec"
    private const val KEY_MOVIE_SEC = "movie_watch_sec"
    private const val KEY_SERIES_SEC = "series_watch_sec"
    private const val KEY_MOVIES_COUNT = "movies_watched_count"
    private const val KEY_EPISODES_COUNT = "episodes_watched_count"
    private const val KEY_SEEN_MOVIES = "seen_movie_uids"
    private const val KEY_SEEN_EPISODES = "seen_episode_uids"
    private const val KEY_SKIP_INTRO_SEC = "skip_intro_sec"
    private const val KEY_SKIP_INTRO_COUNT = "skip_intro_count"
    private const val KEY_FIRST_TRACKED_MS = "first_tracked_ms"
    private const val KEY_SELECTED_SERVICES = "selected_service_ids"
    private const val KEY_SERVICES_CUSTOMIZED = "services_customized"
    private const val KEY_USE_YEARLY_RATE = "use_yearly_plan_rate"

    private const val MAX_SEEN_UIDS = 400
    private val lock = Any()

    /**
     * Exact reference services & CAD monthly pricing from https://tiendatv.net
     * Default ON: Cable ($78) + Netflix ($18.99) = $96.99/mo (~$1,164/yr); users can add/remove any service.
     */
    val SAVINGS_SERVICES: List<SavingsServiceItem> = listOf(
        SavingsServiceItem(
            id = "cable",
            nameEn = "Traditional Cable TV",
            nameEs = "TV por Cable Tradicional",
            namePt = "TV a Cabo Tradicional",
            subtitleEn = "e.g. Optik / Rogers",
            subtitleEs = "ej. Optik / Rogers",
            subtitlePt = "ex. Optik / Rogers",
            monthlyCad = 78.00,
            defaultSelected = true
        ),
        SavingsServiceItem(
            id = "netflix",
            nameEn = "Netflix Standard",
            nameEs = "Netflix Estándar",
            namePt = "Netflix Padrão",
            subtitleEn = "Ad-free",
            subtitleEs = "Sin anuncios",
            subtitlePt = "Sem anúncios",
            monthlyCad = 18.99,
            defaultSelected = true
        ),
        SavingsServiceItem(
            id = "sportsnet",
            nameEn = "Sportsnet+ Standard",
            nameEs = "Sportsnet+ Estándar",
            namePt = "Sportsnet+ Padrão",
            subtitleEn = "Live sports",
            subtitleEs = "Deportes en vivo",
            subtitlePt = "Esportes ao vivo",
            monthlyCad = 34.99,
            defaultSelected = false
        ),
        SavingsServiceItem(
            id = "dazn",
            nameEn = "DAZN Canada",
            nameEs = "DAZN Canadá",
            namePt = "DAZN Canadá",
            subtitleEn = "NFL, Champions & boxing",
            subtitleEs = "NFL, Champions y boxeo",
            subtitlePt = "NFL, Champions e boxe",
            monthlyCad = 34.99,
            defaultSelected = false
        ),
        SavingsServiceItem(
            id = "disney_crave",
            nameEn = "Disney+ & Crave (HBO)",
            nameEs = "Disney+ y Crave (HBO)",
            namePt = "Disney+ e Crave (HBO)",
            subtitleEn = "Premium Bundle",
            subtitleEs = "Paquete Premium",
            subtitlePt = "Pacote Premium",
            monthlyCad = 29.25,
            defaultSelected = false
        ),
        SavingsServiceItem(
            id = "prime",
            nameEn = "Amazon Prime Video",
            nameEs = "Amazon Prime Video",
            namePt = "Amazon Prime Video",
            subtitleEn = "Monthly",
            subtitleEs = "Mensual",
            subtitlePt = "Mensal",
            monthlyCad = 9.99,
            defaultSelected = false
        )
    )

    val DEFAULT_SELECTED_SERVICE_IDS: Set<String> =
        SAVINGS_SERVICES.filter { it.defaultSelected }.map { it.id }.toSet()

    fun load(context: Context): WatchStatsSnapshot = synchronized(lock) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        var firstMs = prefs.getLong(KEY_FIRST_TRACKED_MS, 0L)
        if (firstMs <= 0L) {
            firstMs = now
            prefs.edit().putLong(KEY_FIRST_TRACKED_MS, firstMs).apply()
        }
        val customized = prefs.getBoolean(KEY_SERVICES_CUSTOMIZED, false)
        val selected = if (customized) {
            prefs.getStringSet(KEY_SELECTED_SERVICES, emptySet())?.toSet() ?: emptySet()
        } else {
            DEFAULT_SELECTED_SERVICE_IDS
        }
        WatchStatsSnapshot(
            totalWatchSeconds = prefs.getLong(KEY_TOTAL_SEC, 0L).coerceAtLeast(0L),
            liveWatchSeconds = prefs.getLong(KEY_LIVE_SEC, 0L).coerceAtLeast(0L),
            movieWatchSeconds = prefs.getLong(KEY_MOVIE_SEC, 0L).coerceAtLeast(0L),
            seriesWatchSeconds = prefs.getLong(KEY_SERIES_SEC, 0L).coerceAtLeast(0L),
            moviesWatchedCount = prefs.getInt(KEY_MOVIES_COUNT, 0).coerceAtLeast(0),
            episodesWatchedCount = prefs.getInt(KEY_EPISODES_COUNT, 0).coerceAtLeast(0),
            skipIntroSecondsSaved = prefs.getLong(KEY_SKIP_INTRO_SEC, 0L).coerceAtLeast(0L),
            skipIntroCount = prefs.getInt(KEY_SKIP_INTRO_COUNT, 0).coerceAtLeast(0),
            firstTrackedAtMs = firstMs,
            selectedServiceIds = selected,
            useYearlyPlanRate = prefs.getBoolean(KEY_USE_YEARLY_RATE, true)
        )
    }

    fun addWatchSeconds(
        context: Context,
        mediaType: String,
        itemUid: String,
        seconds: Long
    ) {
        if (seconds <= 0L) return
        synchronized(lock) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val editor = prefs.edit()
            if (prefs.getLong(KEY_FIRST_TRACKED_MS, 0L) <= 0L) {
                editor.putLong(KEY_FIRST_TRACKED_MS, System.currentTimeMillis())
            }
            val total = prefs.getLong(KEY_TOTAL_SEC, 0L) + seconds
            editor.putLong(KEY_TOTAL_SEC, total)

            when (mediaType) {
                MediaType.LIVE -> {
                    editor.putLong(KEY_LIVE_SEC, prefs.getLong(KEY_LIVE_SEC, 0L) + seconds)
                }
                MediaType.MOVIE -> {
                    editor.putLong(KEY_MOVIE_SEC, prefs.getLong(KEY_MOVIE_SEC, 0L) + seconds)
                    if (itemUid.isNotBlank()) {
                        val seen = prefs.getStringSet(KEY_SEEN_MOVIES, null)?.toMutableSet() ?: mutableSetOf()
                        if (!seen.contains(itemUid)) {
                            if (seen.size >= MAX_SEEN_UIDS) {
                                seen.remove(seen.first())
                            }
                            seen.add(itemUid)
                            editor.putStringSet(KEY_SEEN_MOVIES, seen)
                            editor.putInt(KEY_MOVIES_COUNT, prefs.getInt(KEY_MOVIES_COUNT, 0) + 1)
                        }
                    }
                }
                MediaType.SERIES -> {
                    editor.putLong(KEY_SERIES_SEC, prefs.getLong(KEY_SERIES_SEC, 0L) + seconds)
                    if (itemUid.isNotBlank()) {
                        val seen = prefs.getStringSet(KEY_SEEN_EPISODES, null)?.toMutableSet() ?: mutableSetOf()
                        if (!seen.contains(itemUid)) {
                            if (seen.size >= MAX_SEEN_UIDS) {
                                seen.remove(seen.first())
                            }
                            seen.add(itemUid)
                            editor.putStringSet(KEY_SEEN_EPISODES, seen)
                            editor.putInt(KEY_EPISODES_COUNT, prefs.getInt(KEY_EPISODES_COUNT, 0) + 1)
                        }
                    }
                }
            }
            editor.apply()
        }
    }

    fun recordSkipIntro(context: Context, skippedMs: Long) {
        val sec = (skippedMs / 1000L).coerceIn(1L, 300L)
        synchronized(lock) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putLong(KEY_SKIP_INTRO_SEC, prefs.getLong(KEY_SKIP_INTRO_SEC, 0L) + sec)
                .putInt(KEY_SKIP_INTRO_COUNT, prefs.getInt(KEY_SKIP_INTRO_COUNT, 0) + 1)
                .apply()
        }
    }

    fun toggleService(context: Context, serviceId: String): WatchStatsSnapshot = synchronized(lock) {
        val current = load(context)
        val updated = current.selectedServiceIds.toMutableSet()
        if (!updated.remove(serviceId)) {
            updated.add(serviceId)
        }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_SERVICES_CUSTOMIZED, true)
            .putStringSet(KEY_SELECTED_SERVICES, updated)
            .apply()
        current.copy(selectedServiceIds = updated)
    }

    fun setUseYearlyPlanRate(context: Context, useYearly: Boolean): WatchStatsSnapshot = synchronized(lock) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_USE_YEARLY_RATE, useYearly).apply()
        load(context)
    }

    fun computeSavings(
        snapshot: WatchStatsSnapshot,
        maxConnections: Int,
        createdAtEpochSec: Long?
    ): SavingsBreakdown {
        val screens = maxConnections.coerceIn(1, 3)
        val (tierName, monthlyPrice, yearlyPrice) = when (screens) {
            3 -> Triple("Home (3)", 50.0, 400.0)
            2 -> Triple("Familiar (2)", 40.0, 300.0)
            else -> Triple("Personal (1)", 25.0, 200.0)
        }
        val tiendaYearly = if (snapshot.useYearlyPlanRate) yearlyPrice else monthlyPrice * 12.0
        val tiendaMonthly = tiendaYearly / 12.0
        val yearlyBonus = (monthlyPrice * 12.0 - yearlyPrice).coerceAtLeast(0.0)

        val replacedMonthly = SAVINGS_SERVICES
            .filter { snapshot.selectedServiceIds.contains(it.id) }
            .sumOf { it.monthlyCad }
        val replacedYearly = replacedMonthly * 12.0

        val monthlySavings = (replacedMonthly - tiendaMonthly).coerceAtLeast(0.0)
        val yearlySavings = (replacedYearly - tiendaYearly).coerceAtLeast(0.0)

        val nowMs = System.currentTimeMillis()
        val validCreatedSec = createdAtEpochSec?.takeIf { it > 1_400_000_000L }
        val hasAccountStart = validCreatedSec != null
        val startMs = if (validCreatedSec != null) {
            validCreatedSec * 1000L
        } else {
            snapshot.firstTrackedAtMs.takeIf { it > 0L } ?: nowMs
        }
        val elapsedDays = ((nowMs - startMs).coerceAtLeast(0L)) / (1000.0 * 60.0 * 60.0 * 24.0)
        val activeMonths = max(1.0, elapsedDays / 30.4375)
        val soFar = monthlySavings * activeMonths

        return SavingsBreakdown(
            planTierName = tierName,
            screenCount = screens,
            replacedMonthlyCad = replacedMonthly,
            replacedYearlyCad = replacedYearly,
            tiendaMonthlyCad = tiendaMonthly,
            tiendaYearlyCad = tiendaYearly,
            monthlySavingsCad = monthlySavings,
            yearlySavingsCad = yearlySavings,
            yearlyPlanBonusSavingsCad = yearlyBonus,
            activeMonths = activeMonths,
            estimatedSavingsSoFarCad = soFar,
            hasAccountStartDate = hasAccountStart
        )
    }

    fun formatWatchTime(seconds: Long): String {
        val safe = seconds.coerceAtLeast(0L)
        if (safe < 60L) return if (safe == 0L) "0 min" else "< 1 min"
        val totalMin = safe / 60L
        if (totalMin < 60L) return "$totalMin min"
        val hours = safe / 3600.0
        return if (hours >= 100.0) {
            String.format(java.util.Locale.US, "%,d hrs", hours.roundToInt())
        } else {
            String.format(java.util.Locale.US, "%.1f hrs", hours)
        }
    }

    fun formatCad(amount: Double): String {
        return String.format(java.util.Locale.US, "$%,d CAD", amount.roundToInt())
    }
}
