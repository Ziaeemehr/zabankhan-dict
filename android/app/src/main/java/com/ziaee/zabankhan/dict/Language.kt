package com.ziaee.zabankhan.dict

/** Language-specific dictionary behavior and display settings. */
data class LanguageSpec(
    val code: String,
    val ttsLocale: String,
    val ownDictionaryAvailable: Boolean = false,
    val dictionaryLeadingArticles: Set<String> = emptySet(),
    val monolingualPackId: String? = null,
    val learnerPackId: String? = null,
    val hasBundledDictionaryLinks: Boolean = false,
    val monolingualSourceUrlTemplate: String? = null,
    val experimental: Boolean = false,
    val approximateEntriesThousands: Int = 0,
    val approximatePackMegabytes: Int = 0,
    val onlineVoice: String = "",
    val conjugationUrlTemplate: String? = null,
    val dictionaryIgnoredPunctuation: String = "",
    val matchDistinctAccents: String = "",
    val dictionaryHeadwordArticles: Boolean = false,
    val dictionaryNounArticles: Map<String, String> = emptyMap(),
    val dictionaryFeminineArticleOverrides: Map<String, String> = emptyMap(),
    val dictionaryUncertainFeminineArticle: Regex? = null,
    val dictionaryPluralArticles: Map<String, String> = emptyMap(),
    val dictionaryPronouns: List<String> = emptyList(),
) {
    val recentKey get() = if (code == "fr") "recent" else "recent_$code"
}

object Languages {
    val FRENCH = LanguageSpec(
        code = "fr", ttsLocale = "fr-FR",
        approximateEntriesThousands = 88, approximatePackMegabytes = 185,
        onlineVoice = "fr-FR-DeniseNeural",
        conjugationUrlTemplate = "https://conjugator.reverso.net/conjugation-french-verb-{word}.html",
        ownDictionaryAvailable = true,
        dictionaryLeadingArticles = setOf("le", "la", "les", "un", "une", "du", "des", "l'"),
        hasBundledDictionaryLinks = true,
        monolingualPackId = "fr/monolingual",
        learnerPackId = "fr/learner",
        monolingualSourceUrlTemplate = "https://fr.wiktionary.org/wiki/{word}",
    )
    val SPANISH = LanguageSpec(
        code = "es", ttsLocale = "es-ES",
        approximateEntriesThousands = 17, approximatePackMegabytes = 23,
        ownDictionaryAvailable = true,
        experimental = true,
        monolingualPackId = "es/monolingual",
        monolingualSourceUrlTemplate = "https://es.wiktionary.org/wiki/{word}",
        onlineVoice = "es-ES-ElviraNeural",
        conjugationUrlTemplate = "https://conjugator.reverso.net/conjugation-spanish-verb-{word}.html",
        dictionaryLeadingArticles = setOf("el", "la", "los", "las", "un", "una", "unos", "unas", "lo"),
        dictionaryIgnoredPunctuation = "¿¡«»?!",
        matchDistinctAccents = "ñ",
        dictionaryHeadwordArticles = true,
        dictionaryNounArticles = mapOf("m" to "el", "f" to "la", "mf" to "el/la"),
        dictionaryFeminineArticleOverrides = (
            "agua águila alma arma hambre hacha hada área aula ala arpa acta asma hampa habla alba ancla asta alga ama ave"
        ).split(' ').associateWith { "el" },
        dictionaryUncertainFeminineArticle = Regex("^h?[aá]", RegexOption.IGNORE_CASE),
        dictionaryPluralArticles = mapOf("m" to "los", "f" to "las", "mf" to "los/las"),
        dictionaryPronouns = listOf("yo", "tú", "él/ella/usted", "nosotros", "vosotros", "ellos/ustedes"),
    )
    val GERMAN = LanguageSpec(
        code = "de", ttsLocale = "de-DE",
        approximateEntriesThousands = 13, approximatePackMegabytes = 30,
        ownDictionaryAvailable = true,
        experimental = true,
        monolingualPackId = "de/monolingual",
        monolingualSourceUrlTemplate = "https://de.wiktionary.org/wiki/{word}",
        onlineVoice = "de-DE-KatjaNeural",
        conjugationUrlTemplate = "https://conjugator.reverso.net/conjugation-german-verb-{word}.html",
        dictionaryLeadingArticles = setOf(
            "der", "die", "das", "den", "dem", "des", "ein", "eine", "einen", "einem", "eines", "einer",
        ),
        dictionaryHeadwordArticles = true,
        dictionaryNounArticles = mapOf("m" to "der", "f" to "die", "n" to "das", "p" to "die"),
        dictionaryPronouns = listOf("ich", "du", "er/sie/es", "wir", "ihr", "sie/Sie"),
    )
    val learnable = listOf(FRENCH, SPANISH, GERMAN)

    fun byCode(code: String?): LanguageSpec = learnable.firstOrNull { it.code == code?.lowercase() } ?: FRENCH

    val PERSIAN = LanguageSpec("fa", "fa-IR")
    val ENGLISH = LanguageSpec("en", "en-US", dictionaryLeadingArticles = setOf("the", "a", "an"))
}
