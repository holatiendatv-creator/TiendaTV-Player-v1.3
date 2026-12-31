package com.tiendatv.player.data.local

import java.util.Locale

enum class ContentLanguageFilter(val code: String) {
    ALL("ALL"),
    ES("ES"),
    EN("EN");

    companion object {
        fun fromCode(raw: String?): ContentLanguageFilter {
            val clean = raw?.trim()?.uppercase(Locale.ROOT).orEmpty()
            return entries.firstOrNull { it.code == clean } ?: ALL
        }
    }
}

/**
 * Lightweight, zero-overhead category language classifier for TiendaTV+.
 * Filters only the ~100-300 category names already in memory so Firestick RAM is unaffected.
 *
 * Rules:
 * - ALL: every category is allowed.
 * - Dual-Audio / Bilingual / Subtitled categories are ALWAYS kept in both ES and EN modes.
 * - Neutral categories (e.g. PPV, general Sports, 24/7, Music) are ALWAYS kept.
 * - EN mode hides Spanish-only categories; ES mode hides English-only categories.
 */
object CategoryLanguageFilter {

    private val DUAL_MARKERS = listOf(
        "DUAL", "MULTI", "BILINGUAL", "BILINGUE", "BILINGÜE",
        "EN/ES", "ES/EN", "ENG/ESP", "ESP/ENG", "LAT/ENG", "ENG/LAT",
        "SPA/ENG", "ENG/SPA", "CAST/ENG", "SUBTITULAD", "SUB ESP", "SUB-ESP"
    )

    private val SPANISH_MARKERS = listOf(
        "LATINO", "LATAM", "ESPANOL", "ESPAÑOL", "SPANISH", "CASTELLANO",
        "MEXICO", "MÉXICO", "COLOMBIA", "ARGENTINA", "CHILE", "PERU", "PERÚ",
        "VENEZUELA", "ECUADOR", "BOLIVIA", "PARAGUAY", "URUGUAY",
        "GUATEMALA", "HONDURAS", "EL SALVADOR", "NICARAGUA", "COSTA RICA",
        "PANAMA", "PANAMÁ", "CUBA", "DOMINICANA", "PUERTO RICO", "ESPAÑA", "SPAIN",
        "NOVELAS", "TELENOVELAS", "CINE LAT", "ESTRENOS", "PELICULAS", "PELÍCULAS",
        "INFANTILES", "ANIMADAS", "DEPORTES", "NOTICIAS", "LIGA MX",
        "TUDN", "UNIVISION", "TELEMUNDO", "CARACOL", "RCN", "TELEVISA",
        "TV AZTECA", "CLARO", "IZZI", "SKY MX", "TOTALPLAY", "MOVISTAR",
        "LAT |", "| LAT", "ES |", "| ES", "MX |", "| MX", "SP |", "| SP",
        "ESP |", "| ESP", "LA |", "| LA", "LAT:", "ES:", "MX:", "ESP:",
        "(LAT)", "[LAT]", "(ESP)", "[ESP]", "(ES)", "[ES]", "(MX)", "[MX]",
        "LAT -", "- LAT", "ES -", "- ES", "MX -", "- MX"
    )

    private val ENGLISH_MARKERS = listOf(
        "ENGLISH", "INGLES", "INGLÉS", "UNITED STATES", "UNITED KINGDOM",
        "CANADA", "CANADÁ", "AUSTRALIA", "NEW ZEALAND", "IRELAND",
        "AMERICAN", "BRITISH",
        "USA", "US |", "| US", "UK |", "| UK", "CA |", "| CA", "AU |", "| AU",
        "NZ |", "| NZ", "EN |", "| EN", "ENG |", "| ENG",
        "US:", "UK:", "CA:", "EN:", "ENG:", "USA:",
        "(EN)", "[EN]", "(ENG)", "[ENG]", "(US)", "[US]", "(USA)", "[USA]",
        "(UK)", "[UK]", "(CA)", "[CA]", "(CAN)", "[CAN]",
        "US -", "- US", "UK -", "- UK", "CA -", "- CA", "EN -", "- EN",
        "SPORTSNET", "TSN", "CBS", "NBC", "ABC", "SHOWTIME", "STARZ",
        "PEACOCK", "PARAMOUNT", "HULU", "ESPN US", "FOX SPORTS US",
        "MOVIES (EN)", "SERIES (EN)", "KIDS (EN)", "NETFLIX EN", "DISNEY+ EN", "PRIME EN"
    )

    fun isCategoryAllowed(categoryName: String, filter: ContentLanguageFilter): Boolean {
        if (filter == ContentLanguageFilter.ALL) return true
        val upper = " ${categoryName.trim().uppercase(Locale.ROOT)} "
        if (DUAL_MARKERS.any { upper.contains(it) }) return true

        val isEs = SPANISH_MARKERS.any { upper.contains(it) } ||
            upper.startsWith(" LAT ") || upper.startsWith(" ES ") || upper.startsWith(" MX ") || upper.startsWith(" ESP ")
        val isEn = ENGLISH_MARKERS.any { upper.contains(it) } ||
            upper.startsWith(" US ") || upper.startsWith(" UK ") || upper.startsWith(" CA ") || upper.startsWith(" EN ") || upper.startsWith(" ENG ")

        // If a category matches BOTH markers (e.g. "USA / LATINO"), keep it for both!
        if (isEs && isEn) return true

        return when (filter) {
            ContentLanguageFilter.ALL -> true
            ContentLanguageFilter.EN -> !isEs
            ContentLanguageFilter.ES -> !isEn
        }
    }
}
