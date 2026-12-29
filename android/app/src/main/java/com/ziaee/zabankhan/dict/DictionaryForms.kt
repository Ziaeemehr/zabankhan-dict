package com.ziaee.zabankhan.dict

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp

private val spanishTenseResources = linkedMapOf(
    "present" to R.string.own_form_pres,
    "preterite" to R.string.own_es_preterite,
    "imperfect" to R.string.own_form_impf,
    "future" to R.string.own_form_fut,
    "conditional" to R.string.own_form_cond,
    "present_perfect" to R.string.own_es_present_perfect,
    "subjunctive_present" to R.string.own_es_subjunctive_present,
    "subjunctive_imperfect" to R.string.own_es_subjunctive_imperfect,
    "subjunctive_imperfect_se" to R.string.own_es_subjunctive_imperfect_se,
    "subjunctive_future" to R.string.own_es_subjunctive_future,
    "imperative" to R.string.own_form_imp,
)

private val spanishOtherFormResources = mapOf(
    "pl" to R.string.own_form_pl,
    "plural" to R.string.own_form_pl,
    "f" to R.string.own_form_f,
    "feminine" to R.string.own_form_f,
    "gerund" to R.string.own_es_gerund,
    "pp" to R.string.own_form_pp,
    "past_participle" to R.string.own_form_pp,
    "inf" to R.string.own_form_inf,
    "refl" to R.string.own_form_refl,
    "form" to R.string.own_form_form,
    "comparative" to R.string.own_form_comparative,
    "superlative" to R.string.own_form_superlative,
    "clitic" to R.string.own_es_clitic,
    "apocopic" to R.string.own_es_apocopic,
    "vos" to R.string.own_es_vos,
    "alt" to R.string.own_es_alternative,
    "alternative" to R.string.own_es_alternative,
)

private val italianTenseResources = linkedMapOf(
    "present" to R.string.own_form_pres,
    "imperfect" to R.string.own_it_imperfect,
    "past_historic" to R.string.own_it_past_historic,
    "future" to R.string.own_form_fut,
    "conditional" to R.string.own_form_cond,
    "present_perfect" to R.string.own_it_present_perfect,
    "subjunctive_present" to R.string.own_es_subjunctive_present,
    "subjunctive_imperfect" to R.string.own_it_subjunctive_imperfect,
    "imperative" to R.string.own_form_imp,
)

private val italianOtherFormResources = spanishOtherFormResources + mapOf(
    "auxiliary" to R.string.own_de_auxiliary,
    "plural_feminine" to R.string.own_fr_feminine_plural,
    "ppr" to R.string.own_form_ppr,
    "reflexive" to R.string.own_form_refl,
    "infinitive" to R.string.own_form_inf,
)

private val russianTenseResources = linkedMapOf(
    "present" to R.string.own_form_pres,
    "future" to R.string.own_form_fut,
    "past" to R.string.own_form_past,
    "imperative" to R.string.own_form_imp,
)

private val russianCaseResources = linkedMapOf(
    "nominative" to R.string.own_ru_nominative,
    "genitive" to R.string.own_ru_genitive,
    "dative" to R.string.own_ru_dative,
    "accusative" to R.string.own_ru_accusative,
    "instrumental" to R.string.own_ru_instrumental,
    "prepositional" to R.string.own_ru_prepositional,
)

private val russianOtherFormResources = russianCaseResources + mapOf(
    "nom" to R.string.own_ru_nominative,
    "gen" to R.string.own_ru_genitive,
    "dat" to R.string.own_ru_dative,
    "acc" to R.string.own_ru_accusative,
    "ins" to R.string.own_ru_instrumental,
    "prep" to R.string.own_ru_prepositional,
    "voc" to R.string.own_ru_vocative,
    "ind" to R.string.own_form_ind,
    "pres" to R.string.own_form_pres,
    "fut" to R.string.own_form_fut,
    "imp" to R.string.own_form_imp,
    "m" to R.string.own_form_m,
    "f" to R.string.own_form_f,
    "n" to R.string.own_de_neuter,
    "sg" to R.string.own_form_sg,
    "pl" to R.string.own_form_pl,
    "pp" to R.string.own_form_pp,
    "ppr" to R.string.own_form_ppr,
    "part" to R.string.own_ru_participle,
    "participles" to R.string.own_ru_participle,
    "gerund" to R.string.own_ru_gerund,
    "inf" to R.string.own_form_inf,
    "short" to R.string.own_ru_short_forms,
    "short_forms" to R.string.own_ru_short_forms,
    "comp" to R.string.own_form_comparative,
    "comparative" to R.string.own_form_comparative,
    "sup" to R.string.own_form_superlative,
    "superlative" to R.string.own_form_superlative,
    "aspect_partner" to R.string.own_ru_aspect_partner,
    "form" to R.string.own_form_form,
    "alt" to R.string.own_es_alternative,
)

/** Form keys the headword and the labels at the top of an entry already show. */
private val hiddenForms = setOf("stressed", "animacy", "aspect", "indeclinable", "separable")

private val englishFormResources = mapOf(
    "plural" to R.string.own_form_pl,
    "pl" to R.string.own_form_pl,
    "third_person" to R.string.own_form_3s,
    "3s" to R.string.own_form_3s,
    "present_participle" to R.string.own_form_ppr,
    "ppr" to R.string.own_form_ppr,
    "past" to R.string.own_form_past,
    "past_participle" to R.string.own_form_pp,
    "pp" to R.string.own_form_pp,
    "comparative" to R.string.own_form_comparative,
    "comp" to R.string.own_form_comparative,
    "superlative" to R.string.own_form_superlative,
    "sup" to R.string.own_form_superlative,
    "alt" to R.string.own_es_alternative,
    "form" to R.string.own_form_form,
)

private fun tenseResources(lang: LanguageSpec): Map<String, Int> = when (lang.code) {
    Languages.SPANISH.code -> spanishTenseResources
    Languages.GERMAN.code -> germanTenseResources
    Languages.ITALIAN.code -> italianTenseResources
    Languages.RUSSIAN.code -> russianTenseResources
    Languages.FRENCH.code -> frenchTenseResources
    else -> emptyMap()
}

private fun otherFormResources(lang: LanguageSpec): Map<String, Int> = when (lang.code) {
    Languages.SPANISH.code -> spanishOtherFormResources
    Languages.GERMAN.code -> germanOtherFormResources
    Languages.ITALIAN.code -> italianOtherFormResources
    Languages.RUSSIAN.code -> russianOtherFormResources
    Languages.ENGLISH.code -> englishFormResources
    Languages.FRENCH.code -> frenchOtherFormResources
    else -> emptyMap()
}

/** Row labels of a tense: the Russian past agrees in gender, and its imperative has two forms. */
internal fun tensePronouns(tense: String, lang: LanguageSpec): List<String> = when {
    lang.code == Languages.RUSSIAN.code && tense == "past" -> listOf("он", "она", "оно", "они")
    lang.code == Languages.RUSSIAN.code && tense == "imperative" -> listOf("ты", "вы")
    lang.code == Languages.FRENCH.code -> listOf("je", "tu", "il/elle", "nous", "vous", "ils/elles")
    else -> lang.dictionaryPronouns
}

/** Case rows in grammar order, padded to one width: 1 column, sg/pl, or m/n/f/pl. */
internal fun russianCaseRows(forms: Map<String, List<String>>): List<Pair<String, List<String>>> {
    val found = russianCaseResources.keys.mapNotNull { case -> forms[case]?.let { case to it } }
    val width = found.maxOfOrNull { it.second.size } ?: return emptyList()
    return found.map { (case, cells) -> case to List(width) { cells.getOrElse(it) { "" } } }
}

private val frenchTenseResources = linkedMapOf(
    "present" to R.string.own_form_pres,
    "imperfect" to R.string.own_form_impf,
    "future" to R.string.own_form_fut,
    "conditional" to R.string.own_form_cond,
    "subjunctive" to R.string.own_form_subj,
)

private val frenchOtherFormResources = mapOf(
    "plural" to R.string.own_form_pl,
    "masculine" to R.string.own_form_m,
    "masculine_plural" to R.string.own_fr_masculine_plural,
    "feminine" to R.string.own_form_f,
    "feminine_plural" to R.string.own_fr_feminine_plural,
    "infinitive" to R.string.own_form_inf,
    "present_participle" to R.string.own_form_ppr,
    "past_participle" to R.string.own_form_pp,
    "auxiliary" to R.string.own_de_auxiliary,
    "ind" to R.string.own_form_ind,
    "subj" to R.string.own_form_subj,
    "cond" to R.string.own_form_cond,
    "imp" to R.string.own_form_imp,
    "pres" to R.string.own_form_pres,
    "impf" to R.string.own_form_impf,
    "fut" to R.string.own_form_fut,
    "past" to R.string.own_form_past,
    "pp" to R.string.own_form_pp,
    "ppr" to R.string.own_form_ppr,
    "inf" to R.string.own_form_inf,
    "m" to R.string.own_form_m,
    "f" to R.string.own_form_f,
    "sg" to R.string.own_form_sg,
    "pl" to R.string.own_form_pl,
    "refl" to R.string.own_form_refl,
    "form" to R.string.own_form_form,
)

private val germanTenseResources = linkedMapOf(
    "present" to R.string.own_form_pres,
    "preterite" to R.string.own_de_preterite,
    "perfect" to R.string.own_de_perfect,
    "pluperfect" to R.string.own_de_pluperfect,
    "future" to R.string.own_de_future_i,
    "future_ii" to R.string.own_de_future_ii,
    "subjunctive_i" to R.string.own_de_subjunctive_i,
    "subjunctive_ii" to R.string.own_de_subjunctive_ii,
    "subjunctive_present" to R.string.own_de_subjunctive_present,
    "subjunctive_preterite" to R.string.own_de_subjunctive_preterite,
    "subjunctive_perfect" to R.string.own_de_subjunctive_perfect,
    "subjunctive_pluperfect" to R.string.own_de_subjunctive_pluperfect,
    "subjunctive_future" to R.string.own_de_subjunctive_future_i,
    "subjunctive_future_ii" to R.string.own_de_subjunctive_future_ii,
    "imperative" to R.string.own_form_imp,
)

private val germanOtherFormResources = mapOf(
    "pres" to R.string.own_form_pres,
    "fut" to R.string.own_de_future_i,
    "past" to R.string.own_de_preterite,
    "ind" to R.string.own_form_ind,
    "subj" to R.string.own_form_subj,
    "imp" to R.string.own_form_imp,
    "m" to R.string.own_form_m,
    "f" to R.string.own_form_f,
    "n" to R.string.own_de_neuter,
    "sg" to R.string.own_form_sg,
    "pl" to R.string.own_form_pl,
    "plural" to R.string.own_form_pl,
    "nom" to R.string.own_de_nominative,
    "acc" to R.string.own_de_accusative,
    "dat" to R.string.own_de_dative,
    "gen" to R.string.own_de_genitive,
    "genitive" to R.string.own_de_genitive,
    "comparative" to R.string.own_de_comparative,
    "comp" to R.string.own_de_comparative,
    "superlative" to R.string.own_de_superlative,
    "sup" to R.string.own_de_superlative,
    "auxiliary" to R.string.own_de_auxiliary,
    "separable" to R.string.own_de_separable,
    "inf" to R.string.own_form_inf,
    "infinitive" to R.string.own_form_inf,
    "zu_infinitive" to R.string.own_de_zu_infinitive,
    "pp" to R.string.own_form_pp,
    "past_participle" to R.string.own_form_pp,
    "ppr" to R.string.own_form_ppr,
    "present_participle" to R.string.own_form_ppr,
    "alt" to R.string.own_de_alternative,
    "form" to R.string.own_form_form,
)

private fun germanTenseKey(code: String): String = when (val base = code.removeSuffix("_subordinate")) {
    "pres" -> "present"
    "fut" -> "future"
    else -> base
}

@Composable
internal fun dictionaryFormCodeNames(lang: LanguageSpec): Map<String, String> {
    val german = lang.code == Languages.GERMAN.code
    val resources = tenseResources(lang) + otherFormResources(lang)
    val names = resources.mapValues { (_, id) -> stringResource(id) } +
        listOf("1s", "2s", "3s", "1p", "2p", "3p").zip(tensePronouns("present", lang))
    return if (german) names + mapOf(
        "i" to "I", "ii" to "II", "zu" to "zu",
        "third_person" to lang.dictionaryPronouns[2],
    ) else names
}

/** Label in the interface language, then the forms, both starting from the interface's own side. */
@Composable
private fun FormRow(label: String, forms: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, Modifier.alignByBaseline(), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Text(forms, Modifier.weight(1f, fill = false).alignByBaseline(), style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr))
    }
}

private fun tenseKey(code: String, lang: LanguageSpec): String = if (lang.code == Languages.GERMAN.code) germanTenseKey(code) else code

private fun entryTenses(entry: Entry, lang: LanguageSpec): List<String> {
    val order = tenseResources(lang).keys
    return entry.forms.keys.filter { tenseKey(it, lang) in order && entry.forms[it].orEmpty().any(String::isNotBlank) }
        .sortedBy { order.indexOf(tenseKey(it, lang)) }
}

/** Forms outside the tables that the top of the entry does not already show. */
private fun remainingForms(entry: Entry, lang: LanguageSpec, shown: Set<String>): Map<String, List<String>> {
    val hidden = shown + hiddenForms + entryTenses(entry, lang) +
        (if (lang.code == Languages.RUSSIAN.code) russianCaseResources.keys else emptySet())
    return entry.forms.filter { (key, values) ->
        key !in hidden && values.any(String::isNotBlank) && !(key == "infinitive" && values == listOf(entry.word))
    }
}

/** Number of tenses, cases and other forms the forms section would show; 0 hides it. */
internal fun dictionaryFormCount(entry: Entry, lang: LanguageSpec, shown: Set<String>): Int =
    entryTenses(entry, lang).size + remainingForms(entry, lang, shown).size +
        if (lang.code == Languages.RUSSIAN.code) russianCaseRows(entry.forms).size else 0

@Composable
internal fun DictionaryForms(entry: Entry, lang: LanguageSpec, shown: Set<String>) {
    val german = lang.code == Languages.GERMAN.code
    val names = dictionaryFormCodeNames(lang)
    val tenses = entryTenses(entry, lang)
    val subordinate = if (german) stringResource(R.string.own_de_subordinate) else ""
    fun tenseName(code: String): String {
        val label = names[tenseKey(code, lang)] ?: code
        return if (german && code.endsWith("_subordinate")) "$label ($subordinate)" else label
    }
    val formStyle = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr)
    if (tenses.isNotEmpty()) {
        var tense by remember(entry.id, tenses) { mutableStateOf(tenses.first()) }
        var expanded by remember(entry.id) { mutableStateOf(false) }
        Box {
            TextButton(onClick = { expanded = true }, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(tenseName(tense), Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(6.dp))
                Chevron()
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                tenses.forEach { code ->
                    DropdownMenuItem(text = { Text(tenseName(code)) }, onClick = {
                        tense = code
                        expanded = false
                    })
                }
            }
        }
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
                SelectionContainer {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        tensePronouns(tense, lang).zip(entry.forms.getValue(tense)).forEach { (pronoun, form) ->
                            if (form.isNotBlank()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(pronoun, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, style = formStyle)
                                Text(form, Modifier.weight(1f), style = formStyle)
                            }
                        }
                    }
                }
            }
        }
    }
    if (lang.code == Languages.RUSSIAN.code) RussianCaseTable(entry.forms)
    val remaining = remainingForms(entry, lang, shown)
    if (remaining.isNotEmpty()) SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            remaining.forEach { (code, forms) -> FormRow(names[code] ?: code, forms.filter(String::isNotBlank).joinToString(", ")) }
        }
    }
}

/**
 * Always left to right. Number heads two columns; the four gender forms carry their label and wrap whole, so long
 * adjectives fit a phone without breaking or scrolling.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RussianCaseTable(forms: Map<String, List<String>>) {
    val rows = russianCaseRows(forms)
    if (rows.isEmpty()) return
    val headers = when (rows.first().second.size) {
        2 -> listOf(R.string.own_form_sg, R.string.own_form_pl)
        4 -> listOf(R.string.own_form_m, R.string.own_de_neuter, R.string.own_form_f, R.string.own_form_pl)
        else -> emptyList()
    }.map { stringResource(it) }
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr)
    val labelStyle = MaterialTheme.typography.bodySmall
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Surface(color = MaterialTheme.colorScheme.surfaceContainer, shape = MaterialTheme.shapes.medium) {
            SelectionContainer {
                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (headers.size == 2) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        headers.forEach { Text(it, Modifier.weight(1f), color = labelColor, style = labelStyle, textAlign = TextAlign.Left) }
                    }
                    rows.forEachIndexed { index, (case, cells) ->
                        if (index > 0 || headers.size == 2) DictionaryDivider()
                        Text(stringResource(russianCaseResources.getValue(case)), color = MaterialTheme.colorScheme.primary, style = labelStyle)
                        if (headers.size == 4) FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            cells.zip(headers).forEach { (cell, header) ->
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(header, Modifier.alignByBaseline(), color = labelColor, style = labelStyle)
                                    Text(cell.ifBlank { "—" }, Modifier.alignByBaseline(), style = style)
                                }
                            }
                        } else Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            cells.forEach { Text(it.ifBlank { "—" }, Modifier.weight(1f), style = style) }
                        }
                    }
                }
            }
        }
    }
}
