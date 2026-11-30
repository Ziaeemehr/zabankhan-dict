package com.ziaee.zabankhan.dict

/** The subset of Zabankhan's LanguageSpec that the dictionary engine reads. */
data class LanguageSpec(
    val code: String,
    val ttsLocale: String,
    val ownDictionaryAvailable: Boolean = false,
    val dictionaryLeadingArticles: Set<String> = emptySet(),
    val monolingualPackId: String? = null,
    val learnerPackId: String? = null,
    val hasBundledDictionaryLinks: Boolean = false,
    val monolingualSourceUrlTemplate: String? = null,
)

object Languages {
    val FRENCH = LanguageSpec(
        code = "fr", ttsLocale = "fr-FR",
        ownDictionaryAvailable = true,
        dictionaryLeadingArticles = setOf("le", "la", "les", "un", "une", "du", "des", "l'"),
        hasBundledDictionaryLinks = true,
        monolingualPackId = "fr/monolingual",
        learnerPackId = "fr/learner",
        monolingualSourceUrlTemplate = "https://fr.wiktionary.org/wiki/{word}",
    )
    val PERSIAN = LanguageSpec("fa", "fa-IR")
    val ENGLISH = LanguageSpec("en", "en-US", dictionaryLeadingArticles = setOf("the", "a", "an"))
}
