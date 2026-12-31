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
        Regex("\\b(?:ULTIMOS|ÚLTIMOS|NUEVOS)\\s+ESTRENOS\\b", RegexOption.IGNORE_CASE) to "New Releases",
        Regex("\\b(?:RECIEN|RECIÉN)\\s+AGREGAD(?:AS|OS)\\b", RegexOption.IGNORE_CASE) to "Recently Added",
        Regex("\\bCIENCIA\\s+FICCI(?:ON|ÓN)\\b", RegexOption.IGNORE_CASE) to "Sci-Fi",
        Regex("\\bARTES\\s+MARCIALES\\b", RegexOption.IGNORE_CASE) to "Martial Arts",
        Regex("\\bDIBUJOS\\s+ANIMADOS\\b", RegexOption.IGNORE_CASE) to "Cartoons",
        Regex("\\bCINE\\s+CL(?:A|Á)SICO\\b", RegexOption.IGNORE_CASE) to "Classic Movies",
        Regex("\\bCINE\\s+FAMILIAR\\b", RegexOption.IGNORE_CASE) to "Family Movies",
        Regex("\\bCINE\\s+INFANTIL\\b", RegexOption.IGNORE_CASE) to "Kids Movies",
        Regex("\\bCINE\\s+MEXICANO\\b", RegexOption.IGNORE_CASE) to "Mexican Cinema",
        Regex("\\bCINE\\s+LATINO\\b", RegexOption.IGNORE_CASE) to "Latin Cinema",
        Regex("\\bCINE\\s+ESPA(?:N|Ñ)OL\\b", RegexOption.IGNORE_CASE) to "Spanish Cinema",
        Regex("\\b(?:CINE|PEL(?:I|Í)CULAS)\\s+DE\\s+TERROR\\b", RegexOption.IGNORE_CASE) to "Horror Movies",
        Regex("\\b(?:CINE|PEL(?:I|Í)CULAS)\\s+DE\\s+ACCI(?:O|Ó)N\\b", RegexOption.IGNORE_CASE) to "Action Movies",
        Regex("\\bPARA\\s+NI(?:N|Ñ)OS\\b", RegexOption.IGNORE_CASE) to "Kids",
        Regex("\\b(?:BASADAS\\s+EN\\s+)?HECHOS\\s+REALES\\b", RegexOption.IGNORE_CASE) to "True Stories",
        Regex("\\bEN\\s+INGL(?:E|É)S\\b", RegexOption.IGNORE_CASE) to "English",
        Regex("\\bEN\\s+ESPA(?:N|Ñ)OL\\b", RegexOption.IGNORE_CASE) to "Spanish",
        // Single-word Spanish genres & headers
        Regex("\\bESTRENOS\\b", RegexOption.IGNORE_CASE) to "New Releases",
        Regex("\\bESTRENO\\b", RegexOption.IGNORE_CASE) to "New Release",
        Regex("\\bPEL(?:I|Í)CULAS\\b", RegexOption.IGNORE_CASE) to "Movies",
        Regex("\\bPEL(?:I|Í)CULA\\b", RegexOption.IGNORE_CASE) to "Movie",
        Regex("\\bACCI(?:O|Ó)N\\b", RegexOption.IGNORE_CASE) to "Action",
        Regex("\\bAVENTURAS?\\b", RegexOption.IGNORE_CASE) to "Adventure",
        Regex("\\bCOMEDIAS?\\b", RegexOption.IGNORE_CASE) to "Comedy",
        Regex("\\bTERROR\\b", RegexOption.IGNORE_CASE) to "Horror",
        Regex("\\bSUSPENSO\\b", RegexOption.IGNORE_CASE) to "Thriller",
        Regex("\\b(?:INFANTILES|INFANTIL|NI(?:N|Ñ)OS)\\b", RegexOption.IGNORE_CASE) to "Kids",
        Regex("\\b(?:ANIMADAS|ANIMACI(?:O|Ó)N)\\b", RegexOption.IGNORE_CASE) to "Animation",
        Regex("\\bDOCUMENTALES?\\b", RegexOption.IGNORE_CASE) to "Documentaries",
        Regex("\\bFANTAS(?:I|Í)A\\b", RegexOption.IGNORE_CASE) to "Fantasy",
        Regex("\\b(?:GUERRA|B(?:E|É)LIC(?:AS|OS|O|A))\\b", RegexOption.IGNORE_CASE) to "War",
        Regex("\\b(?:CRIMEN|POLICIALES|POLICIAL)\\b", RegexOption.IGNORE_CASE) to "Crime",
        Regex("\\bMISTERIO\\b", RegexOption.IGNORE_CASE) to "Mystery",
        Regex("\\bROM(?:A|Á)NTICAS?\\b", RegexOption.IGNORE_CASE) to "Romance",
        Regex("\\bFAMILIARES?\\b", RegexOption.IGNORE_CASE) to "Family",
        Regex("\\bFAMILIA\\b", RegexOption.IGNORE_CASE) to "Family",
        Regex("\\bCL(?:A|Á)SIC(?:OS|AS)\\b", RegexOption.IGNORE_CASE) to "Classics",
        Regex("\\b(?:DEPORTES|DEPORTIVAS)\\b", RegexOption.IGNORE_CASE) to "Sports",
        Regex("\\b(?:MUSICALES|M(?:U|Ú)SICA)\\b", RegexOption.IGNORE_CASE) to "Music",
        Regex("\\bCONCIERTOS\\b", RegexOption.IGNORE_CASE) to "Concerts",
        Regex("\\b(?:HISTORIA|HIST(?:O|Ó)RICAS?)\\b", RegexOption.IGNORE_CASE) to "History",
        Regex("\\bBIOGRAF(?:I|Í)AS?\\b", RegexOption.IGNORE_CASE) to "Biography",
        Regex("\\b(?:VAQUEROS|OESTE)\\b", RegexOption.IGNORE_CASE) to "Western",
        Regex("\\b(?:CRISTIANAS|RELIGIOSAS)\\b", RegexOption.IGNORE_CASE) to "Faith & Family",
        Regex("\\bSAGAS\\b", RegexOption.IGNORE_CASE) to "Collections",
        Regex("\\bSUBTITULAD(?:AS|OS|O|A)\\b", RegexOption.IGNORE_CASE) to "Subtitled",
        Regex("\\bESPA(?:N|Ñ)OL\\b", RegexOption.IGNORE_CASE) to "Spanish",
        Regex("\\bINGL(?:E|É)S\\b", RegexOption.IGNORE_CASE) to "English",
        Regex("\\bCINE\\b", RegexOption.IGNORE_CASE) to "Movies"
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
        return MULTI_SPACE_REGEX.replace(result, " ").trim()
    }
}
