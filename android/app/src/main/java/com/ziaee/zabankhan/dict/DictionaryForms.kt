package com.ziaee.zabankhan.dict

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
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

private val frenchFormResources = mapOf(
    "plural" to R.string.own_form_pl,
    "masculine" to R.string.own_form_m,
    "masculine_plural" to R.string.own_fr_masculine_plural,
    "feminine" to R.string.own_form_f,
    "feminine_plural" to R.string.own_fr_feminine_plural,
    "infinitive" to R.string.own_form_inf,
    "present_participle" to R.string.own_form_ppr,
    "past_participle" to R.string.own_form_pp,
    "present" to R.string.own_form_pres,
    "imperfect" to R.string.own_form_impf,
    "future" to R.string.own_form_fut,
    "conditional" to R.string.own_form_cond,
    "subjunctive" to R.string.own_form_subj,
    "auxiliary" to R.string.own_de_auxiliary,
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
    val resources = if (german) germanTenseResources + germanOtherFormResources
        else spanishTenseResources + spanishOtherFormResources
    val names = resources.mapValues { (_, id) -> stringResource(id) } +
        listOf("1s", "2s", "3s", "1p", "2p", "3p").zip(lang.dictionaryPronouns)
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

/** Forms of a language whose pack lists them without pronouns (French). */
@Composable
internal fun PlainForms(entry: Entry) {
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            entry.forms.forEach { (code, values) ->
                val label = frenchFormResources[code]?.let { stringResource(it) } ?: formLabelText(code)
                FormRow(label, values.filter(String::isNotBlank).joinToString(", "))
            }
        }
    }
}

@Composable
internal fun DictionaryForms(entry: Entry, lang: LanguageSpec) {
    val german = lang.code == Languages.GERMAN.code
    val names = dictionaryFormCodeNames(lang)
    val tenseOrder = if (german) germanTenseResources.keys else spanishTenseResources.keys
    fun tenseKey(code: String): String = if (german) germanTenseKey(code) else code
    val tenses = entry.forms.keys.filter { tenseKey(it) in tenseOrder && entry.forms[it].orEmpty().any(String::isNotBlank) }
        .sortedBy { tenseOrder.indexOf(tenseKey(it)) }
    val subordinate = if (german) stringResource(R.string.own_de_subordinate) else ""
    fun tenseName(code: String): String {
        val label = names[tenseKey(code)] ?: code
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
                        lang.dictionaryPronouns.zip(entry.forms.getValue(tense)).forEach { (pronoun, form) ->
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
    SelectionContainer {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            entry.forms.filterKeys { tenseKey(it) !in tenseOrder }.forEach { (code, forms) ->
                val values = forms.filter(String::isNotBlank)
                if (german && code == "separable" && values.firstOrNull() in listOf("true", "false")) {
                    val label = if (values.first() == "true") R.string.own_de_separable else R.string.own_de_inseparable
                    Text(stringResource(label), style = MaterialTheme.typography.bodySmall)
                } else if (values.isNotEmpty()) {
                    val article = lang.dictionaryPluralArticles[entry.gender]?.takeIf { code == "plural" && entry.pos == "noun" }
                    val text = values.joinToString(", ") { value ->
                        if (article == null || value.substringBefore(' ').lowercase() in lang.dictionaryLeadingArticles) value
                        else "$article $value"
                    }
                    FormRow(names[code] ?: code, text)
                }
            }
        }
    }
}
