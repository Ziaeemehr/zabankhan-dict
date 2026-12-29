package com.ziaee.zabankhan.dict

/** Masculine articles of nouns whose first letters match [initial]; the first matching rule wins. */
data class DictionaryArticleRule(val initial: Regex, val singular: String, val plural: String)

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
    val dictionaryMasculineArticleRules: List<DictionaryArticleRule> = emptyList(),
    val dictionaryElidingInitials: String = "",
    /** First letters whose spelling does not tell whether they block elision; such nouns get no article. */
    val dictionaryAmbiguousArticleInitials: String = "",
    val dictionaryUnelidedHeadwords: Set<String> = emptySet(),
    /** Search also offers other accents when the typed word has one: "perchè" finds "perché". */
    val dictionarySearchFoldsTypedAccents: Boolean = false,
    /** Repository whose website serves this language's packs. */
    val contentRepo: String = "zabankhan-dict",
) {
    val dictionaryBaseUrl get() = "https://ziaeemehr.github.io/$contentRepo"

    /** True when [target] asks for this language's own definitions; English meanings of English words are ordinary senses. */
    fun isNativeTarget(target: String) = target == code && code != "en"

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
        dictionaryNounArticles = mapOf("m" to "le", "f" to "la", "mf" to "le/la", "p" to "les"),
        dictionaryElidingInitials = "aàâæeéèêëiîïoôœuùûü",
        dictionaryAmbiguousArticleInitials = "hy",
        dictionaryUnelidedHeadwords = setOf("onze", "oui", "un"),
        hasBundledDictionaryLinks = true,
        monolingualPackId = "fr/monolingual",
        learnerPackId = "fr/learner",
        monolingualSourceUrlTemplate = "https://fr.wiktionary.org/wiki/{word}",
    )
    val SPANISH = LanguageSpec(
        code = "es", ttsLocale = "es-ES",
        approximateEntriesThousands = 34, approximatePackMegabytes = 44,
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
        approximateEntriesThousands = 29, approximatePackMegabytes = 57,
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
    val ENGLISH = LanguageSpec(
        code = "en", ttsLocale = "en-US",
        approximateEntriesThousands = 97, approximatePackMegabytes = 59,
        ownDictionaryAvailable = true,
        onlineVoice = "en-US-AriaNeural",
        conjugationUrlTemplate = "https://conjugator.reverso.net/conjugation-english-verb-{word}.html",
        dictionaryLeadingArticles = setOf("the", "a", "an"),
    )
    val ITALIAN = LanguageSpec(
        code = "it", ttsLocale = "it-IT",
        approximateEntriesThousands = 32, approximatePackMegabytes = 28,
        ownDictionaryAvailable = true,
        experimental = true,
        onlineVoice = "it-IT-IsabellaNeural",
        conjugationUrlTemplate = "https://conjugator.reverso.net/conjugation-italian-verb-{word}.html",
        dictionaryLeadingArticles = setOf("il", "lo", "la", "i", "gli", "le", "l'", "un", "uno", "una", "un'"),
        dictionaryIgnoredPunctuation = "«»?!",
        matchDistinctAccents = "èéàìòù",
        dictionarySearchFoldsTypedAccents = true,
        dictionaryHeadwordArticles = true,
        dictionaryNounArticles = mapOf("m" to "il", "f" to "la", "mf" to "il/la"),
        dictionaryMasculineArticleRules = listOf(
            DictionaryArticleRule(Regex("^(?:s[^aeiouàèéìòù]|[zx]|gn|pn|ps|[iy][aeiou])", RegexOption.IGNORE_CASE), "lo", "gli"),
            DictionaryArticleRule(Regex("^[aàeèéiìoòuùh]", RegexOption.IGNORE_CASE), "l'", "gli"),
        ),
        dictionaryPluralArticles = mapOf("m" to "i", "f" to "le", "mf" to "i/le"),
        dictionaryPronouns = listOf("io", "tu", "lui/lei", "noi", "voi", "loro"),
        contentRepo = "zabankhan-langs",
    )
    val RUSSIAN = LanguageSpec(
        code = "ru", ttsLocale = "ru-RU",
        approximateEntriesThousands = 27, approximatePackMegabytes = 47,
        ownDictionaryAvailable = true,
        experimental = true,
        onlineVoice = "ru-RU-SvetlanaNeural",
        conjugationUrlTemplate = "https://conjugator.reverso.net/conjugation-russian-verb-{word}.html",
        dictionaryIgnoredPunctuation = "«»„“?!",
        dictionaryPronouns = listOf("я", "ты", "он/она/оно", "мы", "вы", "они"),
        contentRepo = "zabankhan-langs",
    )
    val learnable = listOf(FRENCH, ENGLISH, SPANISH, GERMAN, ITALIAN, RUSSIAN)

    fun byCode(code: String?): LanguageSpec = learnable.firstOrNull { it.code == code?.lowercase() } ?: FRENCH

    val PERSIAN = LanguageSpec("fa", "fa-IR")
}
