package com.ziaee.zabankhan.dict

import android.content.SharedPreferences
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException

internal enum class EntrySection { MEANINGS, FORMS, EXPRESSIONS, EXAMPLES, FAMILY }

internal class EntrySections(private val prefs: SharedPreferences) {
    private val open = mutableStateMapOf<EntrySection, Boolean>().apply {
        EntrySection.entries.forEach { put(it, prefs.getBoolean(key(it), false)) }
    }

    operator fun get(section: EntrySection): Boolean = open.getValue(section)

    fun toggle(section: EntrySection) {
        val expanded = !get(section)
        prefs.edit().putBoolean(key(section), expanded).apply()
        open[section] = expanded
    }

    private fun key(section: EntrySection) = "entry_expanded_${section.name.lowercase()}"
}

@Composable
private fun posLabel(pos: String): String = when (pos.lowercase()) {
    "noun", "proper noun" -> stringResource(R.string.pos_noun)
    "verb" -> stringResource(R.string.pos_verb)
    "adjective" -> stringResource(R.string.pos_adjective)
    "adverb" -> stringResource(R.string.pos_adverb)
    "pronoun" -> stringResource(R.string.pos_pronoun)
    "preposition" -> stringResource(R.string.pos_preposition)
    "conjunction" -> stringResource(R.string.pos_conjunction)
    "interjection" -> stringResource(R.string.pos_interjection)
    "article" -> stringResource(R.string.pos_article)
    "abbreviation" -> stringResource(R.string.pos_abbreviation)
    "phrase" -> stringResource(R.string.pos_phrase)
    "prefix" -> stringResource(R.string.pos_prefix)
    "suffix" -> stringResource(R.string.pos_suffix)
    "particle" -> stringResource(R.string.pos_particle)
    "numeral" -> stringResource(R.string.pos_numeral)
    "phrasal verb" -> stringResource(R.string.pos_phrasal_verb)
    "contraction" -> stringResource(R.string.pos_contraction)
    else -> pos
}

@Composable
private fun genderLabel(gender: String, lang: LanguageSpec): String {
    if (lang.code == Languages.GERMAN.code && '/' in gender) {
        return gender.split('/').map { genderLabel(it, lang) }.joinToString(" / ")
    }
    return when (gender) {
        "m" -> stringResource(R.string.own_form_m)
        "f" -> stringResource(R.string.own_form_f)
        "mf" -> stringResource(R.string.own_form_m) + " / " + stringResource(R.string.own_form_f)
        "n" -> stringResource(R.string.own_de_neuter)
        "p" -> if (lang.code == Languages.GERMAN.code) stringResource(R.string.own_form_pl) else gender
        else -> gender
    }
}

@Composable
internal fun posAndGender(pos: String, gender: String, lang: LanguageSpec): String =
    listOf(posLabel(pos), genderLabel(gender, lang)).filter(String::isNotBlank).joinToString(" ")

@Composable
internal fun Headword(word: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.typography.titleMedium) {
    Text(word, modifier, style = style.copy(textDirection = TextDirection.Ltr, textAlign = layoutStartAlignment()),
        fontWeight = FontWeight.SemiBold)
}

@Composable
internal fun DictionaryDivider() = HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

@Composable
internal fun LookupView(
    lookup: DictionaryLookup, dictionary: OwnDictionary, lang: LanguageSpec, target: String,
    sections: EntrySections, speak: (String) -> Unit, onTarget: (String) -> Unit,
    onSearch: (String) -> Unit, onOpen: (DictionaryHeadword) -> Unit,
) {
    val entries = (lookup.entries + lookup.idioms).distinctBy { it.id }.take(8)
    if (entries.isEmpty()) { Status(stringResource(R.string.own_no_entry)); return }
    val tagRows = stringArrayResource(R.array.sense_tag_names)
    val tagNames = remember(tagRows.toList()) { parseSenseTagNames(tagRows) }
    val tagSeparator = stringResource(R.string.sense_tag_separator)
    LazyColumn(
        Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 20.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        if (lookup.via.isNotEmpty()) item {
            val names = dictionaryFormCodeNames(lang)
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
                Text(lookup.via.joinToString(" · ") { redirect ->
                    val codes = redirect.labels.joinToString(";")
                    val label = formLabelText(codes) { code -> names[code] ?: code }
                    "${redirect.form} → ${redirect.lemma} · $label"
                }, Modifier.fillMaxWidth().padding(12.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        itemsIndexed(entries, key = { _, entry -> entry.id }) { index, entry ->
            EntryContent(entry, dictionary, lang, target, sections, speak, onTarget.takeIf { index == 0 },
                onSearch, onOpen, tagNames, tagSeparator)
        }
        if (lang.isNativeTarget(target)) item {
            Text(stringResource(R.string.native_definition_attribution, wiktionaryName(lang)), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryContent(
    entry: Entry, dictionary: OwnDictionary, lang: LanguageSpec, target: String, sections: EntrySections,
    speak: (String) -> Unit, onTarget: ((String) -> Unit)?, onSearch: (String) -> Unit,
    onOpen: (DictionaryHeadword) -> Unit, tagNames: Map<String, String>, tagSeparator: String,
) {
    val colors = MaterialTheme.colorScheme
    val uri = LocalUriHandler.current
    Column(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Headword(entry.displayDictionaryHeadword(lang), Modifier.weight(1f),
                style = MaterialTheme.typography.headlineMedium)
            FilledIconButton(onClick = { speak(entry.word) }, modifier = Modifier.size(48.dp), shape = CircleShape) {
                Speaker(stringResource(R.string.listen_word))
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val metaStyle = MaterialTheme.typography.bodySmall
            val ipas = if (entry.ipaUk.isBlank() || entry.ipaUk == entry.ipa) listOf(entry.ipa)
                else listOf("US ${entry.ipa}".takeIf { entry.ipa.isNotBlank() }.orEmpty(), "UK ${entry.ipaUk}")
            ipas.filter(String::isNotBlank).forEach {
                Text(it, style = metaStyle.copy(textDirection = TextDirection.Ltr), color = colors.onSurfaceVariant)
            }
            if (entry.freq > 0) Text(frequencyName(entry.freq), style = metaStyle, color = colors.onSurfaceVariant)
        }
        EntryLabels(entry, lang)
        if (onTarget != null) MeaningTargetButtons(lang, target, onTarget, Modifier.padding(top = 16.dp))
        val keyFacts = remember(entry, lang) { entryKeyFacts(entry, lang) }
        KeyFactGrid(keyFacts.facts, speak)
        val native = lang.isNativeTarget(target)
        val rows = remember(entry, target) { entry.meaningRows(target, native) }
        if (native && rows.isEmpty()) Text(nativeDefinitionUnavailable(lang), Modifier.padding(top = 14.dp),
            style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        val meaningRow: @Composable (Int) -> Unit = { index ->
            MeaningLine(index, rows[index], lang, target, speak, onSearch, tagNames, tagSeparator)
        }
        for (index in 0 until minOf(SHOWN_MEANINGS, rows.size)) meaningRow(index)
        val learner = entry.learner.takeIf { native }
        listOfNotNull(learner?.pattern, learner?.note).filter(String::isNotBlank).forEach { Tap(it, lang, onSearch) }
        val antonyms = if (native) rows.take(SHOWN_MEANINGS).flatMap { it.antonyms } else entry.relatedWords({ it.antonyms }, { it.antonyms })
        if (!native) {
            WordChips(stringResource(R.string.own_dictionary_synonyms), entry.relatedWords({ it.synonyms }, { it.synonyms }), onSearch)
            WordChips(stringResource(R.string.own_dictionary_antonyms), antonyms, onSearch)
        }
        if (lang.hasBundledDictionaryLinks) entry.opposite?.takeIf { it.word !in antonyms }?.let { opposite ->
            AssistChip(modifier = Modifier.heightIn(min = 48.dp), onClick = { onOpen(opposite) },
                label = { Text("${stringResource(R.string.own_dictionary_opposite)}: ${opposite.word}") })
        }
        // Definitions carry their own example; the pack examples then all go to the section below.
        val packExamples = entry.senses.flatMap { it.examples } + entry.moreExamples.map { Example(it, "", "") }
        val preview = packExamples.firstOrNull()?.takeUnless { rows.take(SHOWN_MEANINGS).any { it.definition && it.example != null } }
        if (preview != null) ExampleText(preview, lang, target, speak, onSearch)
        val examples = if (preview != null) packExamples.drop(1) else packExamples
        val phrases = learner?.phrases.orEmpty().associate { it.phrase to it.definition }
        val expressions = (entry.expressions + phrases.keys).distinct()
        val formCount = dictionaryFormCount(entry, lang, keyFacts.shownForms)
        val hasFamily = lang.hasBundledDictionaryLinks && entry.wordFamily.isNotEmpty()
        Spacer(Modifier.height(16.dp))
        DictionaryDivider()
        if (rows.size > SHOWN_MEANINGS) Expandable(R.string.own_compact_all_meanings, rows.size - SHOWN_MEANINGS, EntrySection.MEANINGS, sections) {
            for (index in SHOWN_MEANINGS until rows.size) meaningRow(index)
        }
        if (formCount > 0) Expandable(
            if (entry.pos.equals("verb", ignoreCase = true)) R.string.entry_conjugation else R.string.own_dictionary_forms,
            formCount, EntrySection.FORMS, sections,
        ) { DictionaryForms(entry, lang, keyFacts.shownForms) }
        if (expressions.isNotEmpty()) Expandable(R.string.own_compact_expressions, expressions.size, EntrySection.EXPRESSIONS, sections) {
            Expressions(entry, expressions, phrases, dictionary, lang, target, onSearch, onOpen)
        }
        if (examples.isNotEmpty()) Expandable(R.string.own_compact_examples, examples.size, EntrySection.EXAMPLES, sections) {
            examples.forEach { ExampleText(it, lang, target, speak, onSearch) }
        }
        if (hasFamily) WordFamily(entry, dictionary, lang, target, sections, onOpen)
        // English packs list related words without a part of speech.
        else if (entry.familyWords.isNotEmpty()) Expandable(R.string.own_dictionary_word_family, entry.familyWords.size, EntrySection.FAMILY, sections) {
            WordChips("", entry.familyWords, onSearch)
        }
        if (rows.any { it.definition }) lang.monolingualSourceUrlTemplate?.let { template ->
            TextButton(onClick = { uri.openUri(template.replace("{word}", Uri.encode(entry.word.replace(" ", "_")))) },
                modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp)) {
                Text(stringResource(R.string.wiktionary_link, wiktionaryName(lang)), style = MaterialTheme.typography.labelSmall)
            }
        }
        val conjugationUrl = lang.conjugationUrlTemplate
        if (entry.pos.equals("verb", ignoreCase = true) && conjugationUrl != null) {
            var linkFailed by remember(entry.id) { mutableStateOf(false) }
            Row(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button) {
                    linkFailed = runCatching { uri.openUri(conjugationUrl.replace("{word}", Uri.encode(entry.word.trim()))) }.isFailure
                }.padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(painterResource(R.drawable.ic_dict_reverso), null, Modifier.size(28.dp))
                Text(stringResource(R.string.reverso_conjugation), color = colors.primary,
                    style = MaterialTheme.typography.bodyMedium)
            }
            if (linkFailed) Text(stringResource(R.string.reverso_open_failed), color = colors.error)
        }
    }
}

private const val SHOWN_MEANINGS = 3
private const val SHOWN_EXPRESSIONS = 6

/** One numbered meaning: a translated sense, or a definition in the learning language with its own example. */
internal data class MeaningRow(
    val text: String, val tags: List<String> = emptyList(), val definition: Boolean = false, val example: Example? = null,
    val synonyms: List<String> = emptyList(), val antonyms: List<String> = emptyList(),
)

/** Entries the bilingual pack lacks have only definitions, so those are shown for every target. */
internal fun Entry.meaningRows(target: String, native: Boolean): List<MeaningRow> {
    fun example(text: String) = text.takeIf(String::isNotBlank)?.let { Example(it, "", "") }
    if (!native && senses.isNotEmpty()) return senses.map { sense ->
        MeaningRow(if (target == Languages.PERSIAN.code) sense.fa.ifBlank { sense.en } else sense.en, sense.tags)
    }.filter { it.text.isNotBlank() }
    return learner?.let { learner ->
        learner.senses.map {
            MeaningRow(it.definition, listOf(it.register).filter(String::isNotBlank), true, example(it.example), it.synonyms, it.antonyms)
        } + learner.more.map { MeaningRow(it, definition = true) }
    } ?: monolingualDefinitions.map { MeaningRow(it.definition, it.tags, true, example(it.example)) }
}

@Composable
private fun MeaningLine(
    index: Int, row: MeaningRow, lang: LanguageSpec, target: String, speak: (String) -> Unit, onSearch: (String) -> Unit,
    tagNames: Map<String, String>, tagSeparator: String,
) {
    if (row.definition) CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        NumberedSense(index) {
            Tap(row.text, lang, onSearch, MaterialTheme.typography.bodyLarge)
            SenseTags(row.tags, tagNames, tagSeparator)
            row.example?.let { ExampleText(it, lang, lang.code, speak, onSearch) }
            WordChips(stringResource(R.string.own_dictionary_synonyms), row.synonyms, onSearch)
            WordChips(stringResource(R.string.own_dictionary_antonyms), row.antonyms, onSearch)
        }
    } else SelectionContainer {
        NumberedSense(index) {
            MeaningText(row.text, target, Modifier.fillMaxWidth())
            SenseTags(row.tags, tagNames, tagSeparator)
        }
    }
}

/** Part of speech, gender, verb group, transitivity and, for Russian, aspect and animacy. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryLabels(entry: Entry, lang: LanguageSpec) {
    val verbTags = if (entry.pos == "verb") entry.senses.flatMap { it.tags }.toSet() else emptySet()
    // Some packs tag only the reflexive senses; then the verb itself is reflexive only when all of them are.
    val reflexiveSenses = entry.senses.count { "reflexive" in it.tags || "pronominal" in it.tags }
    val reflexive = entry.pos == "verb" && reflexiveSenses > 0 &&
        (verbTags.any { it == "transitive" || it == "intransitive" } || reflexiveSenses == entry.senses.size)
    val imperfective = stringResource(R.string.own_ru_imperfective)
    val perfective = stringResource(R.string.own_ru_perfective)
    val labels = buildList {
        add(posLabel(entry.pos))
        add(genderLabel(entry.gender, lang))
        when (frenchVerbGroup(entry, lang)) {
            1 -> add(stringResource(R.string.own_verb_group_1))
            2 -> add(stringResource(R.string.own_verb_group_2))
            3 -> add(stringResource(R.string.own_verb_group_3))
        }
        add(listOfNotNull(
            if ("transitive" in verbTags) stringResource(R.string.own_transitive) else null,
            if ("intransitive" in verbTags) stringResource(R.string.own_intransitive) else null,
            if (reflexive) stringResource(R.string.own_form_refl) else null,
        ).joinToString(" / "))
        // The pack marks every other verb "false"; only a participle without ge- (verstanden) shows an inseparable prefix.
        val separable = entry.forms["separable"]?.firstOrNull()
        if (separable == "true") add(stringResource(R.string.own_de_separable))
        else if (separable != null && entry.forms["past_participle"]?.firstOrNull()
                ?.let { !it.startsWith("ge") && !entry.word.endsWith("ieren") } == true) add(stringResource(R.string.own_de_inseparable))
        when (entry.forms["aspect"]?.firstOrNull()) {
            "imperfective" -> add(imperfective)
            "perfective" -> add(perfective)
            "both" -> add("$imperfective / $perfective")
        }
        when (entry.forms["animacy"]?.firstOrNull()) {
            "animate" -> add(stringResource(R.string.own_ru_animate))
            "inanimate" -> add(stringResource(R.string.own_ru_inanimate))
        }
        if ("indeclinable" in entry.forms) add(stringResource(R.string.own_ru_indeclinable))
    }.filter(String::isNotBlank)
    FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEach { Label(it) }
    }
}

@Composable
private fun Label(text: String) {
    Surface(shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Text(text, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary)
    }
}

/** Two columns of forms in the learning language; a tap speaks the form. */
@Composable
private fun KeyFactGrid(facts: List<KeyFact>, speak: (String) -> Unit) {
    if (facts.isEmpty()) return
    val listen = stringResource(R.string.listen_word)
    Column(Modifier.padding(top = 16.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        facts.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                pair.forEach { fact ->
                    Surface(Modifier.weight(1f).fillMaxHeight()
                        .clickable(role = Role.Button, onClickLabel = listen) { speak(fact.value.replace(" / ", ", ")) },
                        color = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSurface) {
                        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            val form = TextStyle(textDirection = TextDirection.Ltr, textAlign = layoutStartAlignment())
                            Text(stringResource(fact.label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            Text(fact.value, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyLarge.merge(form), fontWeight = FontWeight.SemiBold)
                            if (fact.auxiliary.isNotBlank()) Text(stringResource(R.string.own_with_auxiliary, fact.auxiliary), style = MaterialTheme.typography.bodySmall)
                            else if (fact.note.isNotBlank()) Text(fact.note, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall.merge(form))
                        }
                    }
                }
            }
        }
    }
}

/** Expressions with their meaning; a tap opens the expression's own entry. Meanings load only once the section is open. */
@Composable
private fun Expressions(
    entry: Entry, expressions: List<String>, phrases: Map<String, String>, dictionary: OwnDictionary, lang: LanguageSpec, target: String,
    onSearch: (String) -> Unit, onOpen: (DictionaryHeadword) -> Unit,
) {
    var showAll by remember(entry.id) { mutableStateOf(false) }
    val shown = if (showAll) expressions else expressions.take(SHOWN_EXPRESSIONS)
    val loaded by produceState(emptyMap<String, Entry>(), shown, lang) {
        value = try { dictionary.expressionEntries(shown, lang) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { value }
    }
    shown.forEachIndexed { index, expression ->
        if (index > 0) DictionaryDivider()
        val found = loaded[expression]
        val meaning = phrases[expression].orEmpty().ifBlank {
            found?.wordFamilyMeaning(target, lang).orEmpty().ifBlank { found?.en?.firstOrNull().orEmpty() }
        }
        Column(Modifier.fillMaxWidth().clickable(role = Role.Button) {
            if (found != null) onOpen(DictionaryHeadword(found.word, found.pos)) else onSearch(expression)
        }.heightIn(min = 48.dp).padding(vertical = 8.dp), verticalArrangement = Arrangement.Center) {
            Text(expression, Modifier.fillMaxWidth(), fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr, textAlign = layoutStartAlignment()))
            if (meaning.isNotBlank()) MeaningText(meaning, target, Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall, soft = true, summary = true)
        }
    }
    if (expressions.size > SHOWN_EXPRESSIONS) TextButton(onClick = { showAll = !showAll }, modifier = Modifier.heightIn(min = 48.dp),
        contentPadding = PaddingValues(0.dp)) {
        Text(if (showAll) stringResource(R.string.own_show_less)
            else stringResource(R.string.own_show_n_more, localNumber(expressions.size - SHOWN_EXPRESSIONS)))
    }
}

@Composable
private fun frequencyName(freq: Int): String = stringResource(when (freq.coerceIn(1, 5)) {
    5 -> R.string.frequency_very_common
    4 -> R.string.frequency_common
    3 -> R.string.frequency_regular
    2 -> R.string.frequency_uncommon
    else -> R.string.frequency_rare
})

@Composable
private fun NumberedSense(index: Int, content: @Composable ColumnScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(localNumber(index + 1), style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.widthIn(min = 14.dp))
        Column(Modifier.weight(1f), content = content)
    }
}

@Composable
internal fun MeaningText(
    text: String, target: String, modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge, soft: Boolean = false, summary: Boolean = false,
) {
    // Some entries fall back to an English gloss when the Persian translation is missing.
    val persian = target == Languages.PERSIAN.code && (hasPersianSearchInput(text) || text.none(Char::isLetter))
    Text(text, modifier, style = style.copy(
        textDirection = if (persian) TextDirection.Rtl else TextDirection.Ltr,
        // One-line summaries sit under their headword; full meanings align with their own script.
        textAlign = if (summary) layoutStartAlignment() else if (persian) TextAlign.Right else TextAlign.Left,
    ), color = if (soft) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun SenseTags(tags: List<String>, names: Map<String, String>, separator: String) {
    if (tags.isNotEmpty()) {
        Text(translateSenseTags(tags, names, separator), Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.labelSmall.copy(textAlign = layoutStartAlignment()),
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun Speaker(description: String, tint: androidx.compose.ui.graphics.Color = LocalContentColor.current) {
    Icon(painterResource(R.drawable.ic_dict_speaker), description, Modifier.size(20.dp), tint = tint)
}

@Composable
private fun ExampleText(example: Example, lang: LanguageSpec, target: String, speak: (String) -> Unit, onSearch: (String) -> Unit) {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Surface(Modifier.fillMaxWidth().padding(top = 8.dp), shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainer) {
            Row(Modifier.padding(start = 14.dp, top = 10.dp, end = 4.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Column(Modifier.weight(1f)) {
                    TappableLearningText(example.text, lang, onSearch, Modifier.fillMaxWidth(), selectable = true,
                        style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr))
                    val translation = if (target == Languages.PERSIAN.code) example.fa.ifBlank { example.en } else example.en
                    if (translation.isNotBlank()) MeaningText(translation, target, Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodySmall, soft = true)
                }
                IconButton(onClick = { speak(example.text) }, modifier = Modifier.size(48.dp)) {
                    Speaker(stringResource(R.string.listen_example), tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun WordChips(label: String, words: List<String>, onSearch: (String) -> Unit) {
    if (words.isEmpty()) return
    // Wrapped rows of 48dp targets leave large gaps between small tags.
    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 36.dp) {
        FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            if (label.isNotEmpty()) Text("$label:", style = MaterialTheme.typography.labelMedium)
            words.forEach { word ->
                Surface(onClick = { onSearch(word) }, shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
                    Text(word, Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr))
                }
            }
        }
    }
}

private val familyPartsOfSpeech = listOf("noun", "adjective", "verb", "adverb")

/** Relatives by part of speech; a word and its negated partner (compréhensible ⇄ incompréhensible) share a row. */
@Composable
private fun WordFamily(entry: Entry, dictionary: OwnDictionary, lang: LanguageSpec, target: String, sections: EntrySections, onOpen: (DictionaryHeadword) -> Unit) {
    val self = DictionaryHeadword(entry.word, entry.pos)
    val count = entry.wordFamily.count { it != self && it.pos in familyPartsOfSpeech }
    if (count == 0) return
    var relatives by remember(entry.id) { mutableStateOf<List<Entry>?>(null) }
    Expandable(R.string.own_dictionary_word_family, relatives?.size ?: count, EntrySection.FAMILY, sections) {
        LaunchedEffect(entry.id) {
            relatives = try { dictionary.wordFamily(entry, lang).filter { it.pos in familyPartsOfSpeech && DictionaryHeadword(it.word, it.pos) != self } }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { emptyList() }
        }
        val loaded = relatives
        if (loaded == null) Text(stringResource(R.string.own_searching), style = MaterialTheme.typography.bodySmall)
        else for ((lead, pairs) in familyGroups(entry, loaded)) {
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
                color = if (lead) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    pairs.forEachIndexed { index, (word, negative) ->
                        if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 12.dp), color = MaterialTheme.colorScheme.outlineVariant)
                        if (negative == null) FamilyWord(word, self, lang, target, onOpen, Modifier.fillMaxWidth())
                        else CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                            val opposite = stringResource(R.string.own_dictionary_opposite)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                FamilyWord(word, self, lang, target, onOpen, Modifier.weight(1f))
                                Text("⇄", Modifier.semantics { contentDescription = opposite }, color = MaterialTheme.colorScheme.primary)
                                FamilyWord(negative, self, lang, target, onOpen, Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Groups in reading order: the headword's own opposite pair first (true), then each part of speech with negated partners paired. */
internal fun familyGroups(entry: Entry, relatives: List<Entry>): List<Pair<Boolean, List<Pair<Entry, Entry?>>>> {
    val byHeadword = relatives.associateBy { DictionaryHeadword(it.word, it.pos) }
    val ownOpposite = entry.opposite?.let(byHeadword::get)
    val lead = ownOpposite?.let { true to listOf(if (entry.negative) it to entry else entry to it) }
    val byPos = relatives.filter { it !== ownOpposite }.groupBy { it.pos }
    return listOfNotNull(lead) + familyPartsOfSpeech.mapNotNull { pos ->
        val group = byPos[pos] ?: return@mapNotNull null
        val partners = group.filter { !it.negative }.mapNotNull { word ->
            word.opposite?.let(byHeadword::get)?.takeIf { it in group }?.let { word.id to it }
        }.toMap()
        val paired = partners.values.map { it.id }.toSet()
        false to group.filter { it.id !in paired }.map { it to partners[it.id] }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FamilyWord(
    relative: Entry, current: DictionaryHeadword, lang: LanguageSpec, target: String, onOpen: (DictionaryHeadword) -> Unit, modifier: Modifier,
) {
    val headword = DictionaryHeadword(relative.word, relative.pos)
    Column(modifier.then(if (headword == current) Modifier else Modifier.clickable(role = Role.Button) { onOpen(headword) })
        .heightIn(min = 48.dp).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.Center) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
            Text(relative.displayDictionaryHeadword(lang), fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr),
                color = if (headword == current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            Text(posLabel(relative.pos), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        val meaning = relative.wordFamilyMeaning(target, lang)
        if (meaning.isNotBlank()) MeaningText(meaning, target, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, soft = true, summary = true)
    }
}

/** Learning-language text whose words open their own entry when tapped; long press still selects. */
@Composable
private fun Tap(text: String, lang: LanguageSpec, onSearch: (String) -> Unit,
    style: TextStyle = MaterialTheme.typography.bodyMedium) =
    TappableLearningText(text, lang, onSearch, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), selectable = true, style = style.copy(textDirection = TextDirection.Ltr))

@Composable
private fun Expandable(
    title: Int, count: Int, section: EntrySection, sections: EntrySections,
    content: @Composable ColumnScope.() -> Unit,
) {
    val expanded = sections[section]
    val state = stringResource(if (expanded) R.string.section_expanded else R.string.section_collapsed)
    val rotation by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).semantics { stateDescription = state }
            .clickable(role = Role.Button) { sections.toggle(section) }.padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(stringResource(title), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
        Text(localNumber(count), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Chevron(Modifier.rotate(rotation))
    }
    if (expanded) Column(Modifier.fillMaxWidth().padding(bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
    DictionaryDivider()
}
