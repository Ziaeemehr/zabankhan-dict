package com.ziaee.zabankhan.dict

import androidx.annotation.StringRes

/** One grammar fact shown at the top of an entry. [auxiliary] is the helper verb a participle takes. */
internal data class KeyFact(@StringRes val label: Int, val value: String, val note: String = "", val auxiliary: String = "")

/** [shownForms] are the form keys the facts show in full, so the forms section does not repeat them. */
internal data class KeyFacts(val facts: List<KeyFact>, val shownForms: Set<String>)

/** The forms a learner checks first. Only what the pack holds is shown; nothing is guessed. */
internal fun entryKeyFacts(entry: Entry, lang: LanguageSpec): KeyFacts {
    val facts = mutableListOf<KeyFact>()
    val shown = mutableSetOf<String>()
    fun values(key: String) = entry.forms[key].orEmpty().filter(String::isNotBlank).distinct()
    fun form(key: String, label: Int, transform: (String) -> String = { it }) {
        val found = values(key)
        if (found.isEmpty()) return
        facts += KeyFact(label, found.joinToString(" / ", transform = transform))
        shown += key
    }
    /** First singular of a tense with its pronoun, plus the first plural of the present. The conjugation table has the rest. */
    fun tense(key: String, label: Int) {
        val forms = entry.forms[key].orEmpty()
        val pronouns = tensePronouns(key, lang)
        fun person(index: Int) = forms.getOrNull(index)?.takeIf(String::isNotBlank)
            ?.let { withPronoun(pronouns.getOrElse(index) { "" }, it, lang) }.orEmpty()
        if (person(0).isNotEmpty()) facts += KeyFact(label, person(0), if (key == "present") person(3) else "")
    }
    fun participle() {
        val found = values("past_participle")
        if (found.isEmpty()) return
        facts += KeyFact(R.string.own_form_pp, found.joinToString(" / "), auxiliary = values("auxiliary").joinToString(" / "))
        shown += setOf("past_participle", "auxiliary")
    }
    when (entry.pos) {
        "verb" -> when (lang.code) {
            Languages.FRENCH.code -> {
                participle()
                form("present_participle", R.string.own_es_gerund) { "en $it" }
                tense("present", R.string.own_form_pres)
                tense("future", R.string.own_form_fut)
            }
            Languages.GERMAN.code -> {
                form("third_person", R.string.own_form_pres) { "er/sie/es $it" }
                form("past", R.string.own_de_preterite)
                participle()
                form("zu_infinitive", R.string.own_de_zu_infinitive)
            }
            Languages.RUSSIAN.code -> {
                form("aspect_partner", R.string.own_ru_aspect_partner)
                if (values("present").isNotEmpty()) tense("present", R.string.own_form_pres) else tense("future", R.string.own_form_fut)
                values("past").takeIf { it.isNotEmpty() }?.let { facts += KeyFact(R.string.own_form_past, it.first(), it.getOrElse(1) { "" }) }
                values("imperative").takeIf { it.isNotEmpty() }?.let { facts += KeyFact(R.string.own_form_imp, it.joinToString(" / ")) }
            }
            Languages.SPANISH.code, Languages.ITALIAN.code -> {
                participle()
                form("gerund", R.string.own_es_gerund)
                tense("present", R.string.own_form_pres)
                if (lang.code == Languages.SPANISH.code) tense("preterite", R.string.own_es_preterite)
                else tense("past_historic", R.string.own_it_past_historic)
                tense("future", R.string.own_form_fut)
            }
            else -> {
                form("past", R.string.own_form_past)
                participle()
                form("third_person", R.string.own_form_3s)
                form("present_participle", R.string.own_form_ppr)
            }
        }
        "noun" -> if (lang.code == Languages.RUSSIAN.code) {
            entry.forms["genitive"]?.firstOrNull()?.takeIf(String::isNotBlank)?.let { facts += KeyFact(R.string.own_ru_genitive, it) }
            entry.forms["nominative"]?.getOrNull(1)?.takeIf(String::isNotBlank)?.let { facts += KeyFact(R.string.own_form_pl, it) }
        } else {
            // An irregular feminine plural (le uova) is listed once, under its own name.
            if (values("plural") == values("plural_feminine")) shown += "plural"
            else form("plural", R.string.own_form_pl) { withPluralArticle(it, entry.gender, lang) }
            form("feminine", R.string.own_form_f) { entry.copy(word = it, gender = "f").headwordArticle(lang).orEmpty() + it }
            form("plural_feminine", R.string.own_fr_feminine_plural) { withPluralArticle(it, "f", lang) }
            form("genitive", R.string.own_de_genitive)
        }
        "adjective" -> {
            if (lang.code == Languages.RUSSIAN.code) entry.forms["nominative"]?.takeIf { it.size == 4 }?.let { cells ->
                listOf(R.string.own_form_m, R.string.own_de_neuter, R.string.own_form_f, R.string.own_form_pl)
                    .zip(cells).filter { it.second.isNotBlank() }.forEach { (label, value) -> facts += KeyFact(label, value) }
            } else {
                if (values("masculine").isNotEmpty()) form("masculine", R.string.own_form_m)
                else if (values("feminine").isNotEmpty()) facts += KeyFact(R.string.own_form_m, entry.word)
                form("feminine", R.string.own_form_f)
                form("masculine_plural", if (values("feminine_plural").isNotEmpty()) R.string.own_fr_masculine_plural else R.string.own_form_pl)
                form("plural", R.string.own_form_pl)
                form("feminine_plural", R.string.own_fr_feminine_plural)
                form("plural_feminine", R.string.own_fr_feminine_plural)
            }
            form("comparative", R.string.own_form_comparative)
            form("superlative", R.string.own_form_superlative)
        }
        "adverb" -> entry.wordFamily.filter { it.pos == "adjective" }
            .maxByOrNull { it.word.commonPrefixWith(entry.word, ignoreCase = true).length }
            ?.takeIf { it.word.commonPrefixWith(entry.word, ignoreCase = true).length >= 3 }
            ?.let { facts += KeyFact(R.string.own_from_adjective, it.word) }
    }
    return KeyFacts(facts, shown)
}

/** French conjugation group (1, 2 or 3), or null when the pack has no conjugation to tell. */
internal fun frenchVerbGroup(entry: Entry, lang: LanguageSpec): Int? {
    if (lang.code != Languages.FRENCH.code || entry.pos != "verb") return null
    val infinitive = entry.forms["infinitive"]?.firstOrNull() ?: return null
    val participle = entry.forms["present_participle"]?.firstOrNull()?.takeIf(String::isNotBlank) ?: return null
    return when {
        infinitive == "aller" -> 3
        infinitive.endsWith("er") -> 1
        (infinitive.endsWith("ir") || infinitive.endsWith("ïr")) && (participle.endsWith("issant") || participle.endsWith("ïssant")) -> 2
        else -> 3
    }
}

private fun withPronoun(pronoun: String, form: String, lang: LanguageSpec): String {
    if (pronoun.isEmpty()) return form
    val initial = form.first().lowercaseChar()
    if (lang.code == Languages.FRENCH.code && pronoun == "je") {
        if (initial in lang.dictionaryElidingInitials) return "j'$form"
        // Spelling does not tell whether h blocks elision (j'habite, je hais).
        if (initial in lang.dictionaryAmbiguousArticleInitials) return form
    }
    return "$pronoun $form"
}
