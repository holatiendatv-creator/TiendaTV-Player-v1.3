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

    private val EN_DISPLAY_REPLACEMENTS: List<Pair<Regex, String>> = listOf(
        // Multi-word Spanish VOD/Series phrases first
        Regex("\\b(?:ULTIMOS|ÚLTIMOS|NUEVOS)\\s+ESTRENOS\\b", RegexOption.IGNORE_CASE) to "NEW RELEASES",
        Regex("\\b(?:RECIEN|RECIÉN)\\s+AGREGAD(?:AS|OS)\\b", RegexOption.IGNORE_CASE) to "RECENTLY ADDED",
        Regex("\\bCIENCIA\\s+FICCI(?:ON|ÓN)\\b", RegexOption.IGNORE_CASE) to "SCI-FI",
        Regex("\\bARTES\\s+MARCIALES\\b", RegexOption.IGNORE_CASE) to "MARTIAL ARTS",
        Regex("\\bDIBUJOS\\s+ANIMADOS\\b", RegexOption.IGNORE_CASE) to "CARTOONS",
        Regex("\\bCINE\\s+CL(?:A|Á)SICO\\b", RegexOption.IGNORE_CASE) to "CLASSIC MOVIES",
        Regex("\\bCINE\\s+FAMILIAR\\b", RegexOption.IGNORE_CASE) to "FAMILY MOVIES",
        Regex("\\bCINE\\s+INFANTIL\\b", RegexOption.IGNORE_CASE) to "KIDS MOVIES",
        Regex("\\bCINE\\s+MEXICANO\\b", RegexOption.IGNORE_CASE) to "MEXICAN CINEMA",
        Regex("\\bCINE\\s+LATINO\\b", RegexOption.IGNORE_CASE) to "LATIN CINEMA",
        Regex("\\bCINE\\s+ESPA(?:N|Ñ)OL\\b", RegexOption.IGNORE_CASE) to "SPANISH CINEMA",
        Regex("\\b(?:CINE|PEL(?:I|Í)CULAS)\\s+DE\\s+TERROR\\b", RegexOption.IGNORE_CASE) to "HORROR MOVIES",
        Regex("\\b(?:CINE|PEL(?:I|Í)CULAS)\\s+DE\\s+ACCI(?:O|Ó)N\\b", RegexOption.IGNORE_CASE) to "ACTION MOVIES",
        Regex("\\bPARA\\s+NI(?:N|Ñ)OS\\b", RegexOption.IGNORE_CASE) to "KIDS",
        Regex("\\b(?:BASADAS\\s+EN\\s+)?HECHOS\\s+REALES\\b", RegexOption.IGNORE_CASE) to "TRUE STORIES",
        Regex("\\bEN\\s+INGL(?:E|É)S\\b", RegexOption.IGNORE_CASE) to "ENGLISH",
        Regex("\\bEN\\s+ESPA(?:N|Ñ)OL\\b", RegexOption.IGNORE_CASE) to "SPANISH",
        // Single-word Spanish genres & headers
        Regex("\\bESTRENOS\\b", RegexOption.IGNORE_CASE) to "NEW RELEASES",
        Regex("\\bESTRENO\\b", RegexOption.IGNORE_CASE) to "NEW RELEASE",
        Regex("\\bPEL(?:I|Í)CULAS\\b", RegexOption.IGNORE_CASE) to "MOVIES",
        Regex("\\bPEL(?:I|Í)CULA\\b", RegexOption.IGNORE_CASE) to "MOVIE",
        Regex("\\bACCI(?:O|Ó)N\\b", RegexOption.IGNORE_CASE) to "ACTION",
        Regex("\\bAVENTURAS?\\b", RegexOption.IGNORE_CASE) to "ADVENTURE",
        Regex("\\bCOMEDIAS?\\b", RegexOption.IGNORE_CASE) to "COMEDY",
        Regex("\\bTERROR\\b", RegexOption.IGNORE_CASE) to "HORROR",
        Regex("\\bSUSPENSO\\b", RegexOption.IGNORE_CASE) to "THRILLER",
        Regex("\\b(?:INFANTILES|INFANTIL|NI(?:N|Ñ)OS)\\b", RegexOption.IGNORE_CASE) to "KIDS",
        Regex("\\b(?:ANIMADAS|ANIMACI(?:O|Ó)N)\\b", RegexOption.IGNORE_CASE) to "ANIMATION",
        Regex("\\bDOCUMENTALES?\\b", RegexOption.IGNORE_CASE) to "DOCUMENTARIES",
        Regex("\\bFANTAS(?:I|Í)A\\b", RegexOption.IGNORE_CASE) to "FANTASY",
        Regex("\\b(?:GUERRA|B(?:E|É)LIC(?:AS|OS|O|A))\\b", RegexOption.IGNORE_CASE) to "WAR",
        Regex("\\b(?:CRIMEN|POLICIALES|POLICIAL)\\b", RegexOption.IGNORE_CASE) to "CRIME",
        Regex("\\bMISTERIO\\b", RegexOption.IGNORE_CASE) to "MYSTERY",
        Regex("\\bROM(?:A|Á)NTICAS?\\b", RegexOption.IGNORE_CASE) to "ROMANCE",
        Regex("\\bFAMILIARES?\\b", RegexOption.IGNORE_CASE) to "FAMILY",
        Regex("\\bFAMILIA\\b", RegexOption.IGNORE_CASE) to "FAMILY",
        Regex("\\bCL(?:A|Á)SIC(?:OS|AS)\\b", RegexOption.IGNORE_CASE) to "CLASSICS",
        Regex("\\b(?:DEPORTES|DEPORTIVAS)\\b", RegexOption.IGNORE_CASE) to "SPORTS",
        Regex("\\b(?:MUSICALES|M(?:U|Ú)SICA)\\b", RegexOption.IGNORE_CASE) to "MUSIC",
        Regex("\\bCONCIERTOS\\b", RegexOption.IGNORE_CASE) to "CONCERTS",
        Regex("\\b(?:HISTORIA|HIST(?:O|Ó)RICAS?)\\b", RegexOption.IGNORE_CASE) to "HISTORY",
        Regex("\\bBIOGRAF(?:I|Í)AS?\\b", RegexOption.IGNORE_CASE) to "BIOGRAPHY",
        Regex("\\b(?:VAQUEROS|OESTE)\\b", RegexOption.IGNORE_CASE) to "WESTERN",
        Regex("\\b(?:CRISTIANAS|RELIGIOSAS)\\b", RegexOption.IGNORE_CASE) to "FAITH & FAMILY",
        Regex("\\bSAGAS\\b", RegexOption.IGNORE_CASE) to "COLLECTIONS",
        Regex("\\bSUBTITULAD(?:AS|OS|O|A)\\b", RegexOption.IGNORE_CASE) to "SUBTITLED",
        Regex("\\bESPA(?:N|Ñ)OL\\b", RegexOption.IGNORE_CASE) to "SPANISH",
        Regex("\\bINGL(?:E|É)S\\b", RegexOption.IGNORE_CASE) to "ENGLISH",
        Regex("\\bCINE\\b", RegexOption.IGNORE_CASE) to "MOVIES"
    )

    private val MULTI_SPACE_REGEX = Regex("\\s{2,}")

    /**
     * Translates common Spanish Movies/Series category names to English for display ONLY
     * when the app language is set to English. Original DB rows and category IDs stay untouched.
     */
    fun localizeVodCategoryToEnglish(rawName: String): String {
        var result = rawName
        for ((pattern, replacement) in EN_DISPLAY_REPLACEMENTS) {
            result = pattern.replace(result, replacement)
        }
        return MULTI_SPACE_REGEX.replace(result, " ").trim().uppercase(Locale.ENGLISH)
    }
}
