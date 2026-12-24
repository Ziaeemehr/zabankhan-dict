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
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException

internal enum class EntrySection { EXAMPLES, EXPRESSIONS, FORMS, FAMILY }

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
        "n" -> if (lang.code == Languages.GERMAN.code) stringResource(R.string.own_de_neuter) else gender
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
            val names = if (lang.dictionaryPronouns.isNotEmpty()) dictionaryFormCodeNames(lang) else emptyMap()
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium) {
                Text(lookup.via.joinToString(" · ") { redirect ->
                    val codes = redirect.labels.joinToString(";")
                    val label = if (names.isEmpty()) formLabelText(codes)
                        else formLabelText(codes) { code -> names[code] ?: code }
                    "${redirect.form} → ${redirect.lemma} · $label"
                }, Modifier.fillMaxWidth().padding(12.dp), style = MaterialTheme.typography.bodyMedium)
            }
        }
        itemsIndexed(entries, key = { _, entry -> entry.id }) { index, entry ->
            EntryContent(entry, dictionary, lang, target, sections, speak, onTarget.takeIf { index == 0 },
                onSearch, onOpen, tagNames, tagSeparator)
        }
        if (target == lang.code) item {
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
            Text(posAndGender(entry.pos, entry.gender, lang), style = metaStyle, color = colors.primary,
                fontWeight = FontWeight.SemiBold)
            if (entry.ipa.isNotBlank()) Text(entry.ipa, style = metaStyle.copy(textDirection = TextDirection.Ltr),
                color = colors.onSurfaceVariant)
            if (entry.freq > 0) Text(frequencyName(entry.freq), style = metaStyle, color = colors.onSurfaceVariant)
        }
        if (onTarget != null) MeaningTargetButtons(lang, target, onTarget, Modifier.padding(top = 20.dp))
        if (lang.hasBundledDictionaryLinks) entry.opposite?.let { opposite ->
            AssistChip(modifier = Modifier.heightIn(min = 48.dp), onClick = { onOpen(opposite) },
                label = { Text("${stringResource(R.string.own_dictionary_opposite)}: ${opposite.word}") })
        }
        if (target == lang.code) MonolingualSenses(entry, lang, speak, onSearch, uri::openUri, tagNames, tagSeparator)
        else {
            entry.senses.mapNotNull { sense ->
                val meaning = if (target == Languages.PERSIAN.code) sense.fa.ifBlank { sense.en } else sense.en
                if (meaning.isBlank()) null else sense to meaning
            }.forEachIndexed { index, (sense, meaning) ->
                SelectionContainer {
                    NumberedSense(index) {
                        MeaningText(meaning, target, Modifier.fillMaxWidth())
                        SenseTags(sense.tags, tagNames, tagSeparator)
                        sense.examples.firstOrNull()?.let { ExampleText(it, lang, target, speak, onSearch) }
                    }
                }
                WordChips(stringResource(R.string.own_dictionary_synonyms), sense.synonyms, onSearch)
            }
        }
        val examples = entry.senses.flatMap { it.examples.drop(1) }
        val hasForms = if (lang.dictionaryPronouns.isNotEmpty()) entry.forms.isNotEmpty() else entry.formLabels.isNotEmpty()
        val hasFamily = lang.hasBundledDictionaryLinks && entry.wordFamily.isNotEmpty()
        if (examples.isNotEmpty() || entry.expressions.isNotEmpty() || hasForms || hasFamily) {
            Spacer(Modifier.height(16.dp))
            DictionaryDivider()
            if (examples.isNotEmpty()) Expandable(R.string.own_compact_examples, EntrySection.EXAMPLES, sections) {
                examples.forEach { ExampleText(it, lang, target, speak, onSearch) }
            }
            if (entry.expressions.isNotEmpty()) Expandable(R.string.own_compact_expressions, EntrySection.EXPRESSIONS, sections) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column {
                        entry.expressions.forEach { expression ->
                            Text(expression, Modifier.fillMaxWidth().clickable { onSearch(expression) }
                                .heightIn(min = 48.dp).padding(vertical = 10.dp), color = colors.primary,
                                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr))
                        }
                    }
                }
            }
            if (hasForms) {
                val label = if (entry.pos.equals("verb", ignoreCase = true)) R.string.entry_conjugation else R.string.own_dictionary_forms
                Expandable(label, EntrySection.FORMS, sections) {
                    if (lang.dictionaryPronouns.isNotEmpty()) DictionaryForms(entry, lang)
                    else PlainForms(entry)
                }
            }
            if (hasFamily) WordFamily(entry, dictionary, lang, target, sections, onOpen)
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WordChips(label: String, words: List<String>, onSearch: (String) -> Unit) {
    if (words.isEmpty()) return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.Center) {
        Text("$label:", Modifier.align(Alignment.CenterVertically), style = MaterialTheme.typography.labelMedium)
        words.forEach { word -> SuggestionChip(modifier = Modifier.heightIn(min = 48.dp), onClick = { onSearch(word) }, label = { Text(word) }) }
    }
}

@Composable
private fun MonolingualSenses(entry: Entry, lang: LanguageSpec, speak: (String) -> Unit, onSearch: (String) -> Unit, openUri: (String) -> Unit,
    tagNames: Map<String, String>, tagSeparator: String,
) {
    val learner = entry.learner
    if (learner == null && entry.monolingualDefinitions.isEmpty()) {
        Text(nativeDefinitionUnavailable(lang), Modifier.padding(top = 14.dp),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (learner != null) {
                learner.senses.forEachIndexed { index, sense ->
                    NumberedSense(index) {
                        Tap(sense.definition, lang, onSearch, MaterialTheme.typography.bodyLarge)
                        if (sense.register.isNotBlank()) Text(sense.register, style = MaterialTheme.typography.labelSmall)
                        if (sense.example.isNotBlank()) ExampleText(Example(sense.example, "", ""), lang, lang.code, speak, onSearch)
                    }
                    WordChips(stringResource(R.string.own_dictionary_synonyms), sense.synonyms, onSearch)
                    WordChips(stringResource(R.string.own_dictionary_antonyms), sense.antonyms, onSearch)
                }
                learner.phrases.forEach { phrase ->
                    Tap("${phrase.phrase}${if (phrase.definition.isNotBlank()) " — ${phrase.definition}" else ""}", lang, onSearch)
                }
                (listOf(learner.pattern, learner.note).filter(String::isNotBlank) + learner.more).forEach { Tap(it, lang, onSearch) }
            } else entry.monolingualDefinitions.forEachIndexed { index, sense ->
                NumberedSense(index) {
                    Tap(sense.definition, lang, onSearch, MaterialTheme.typography.bodyLarge)
                    SenseTags(sense.tags, tagNames, tagSeparator)
                    if (sense.example.isNotBlank()) ExampleText(Example(sense.example, "", ""), lang, lang.code, speak, onSearch)
                }
            }
            lang.monolingualSourceUrlTemplate?.let { template ->
                TextButton(onClick = { openUri(template.replace("{word}", Uri.encode(entry.word.replace(" ", "_")))) },
                    modifier = Modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(0.dp)) { Text(stringResource(R.string.wiktionary_link, wiktionaryName(lang)), style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}

@Composable
private fun WordFamily(entry: Entry, dictionary: OwnDictionary, lang: LanguageSpec, target: String, sections: EntrySections, onOpen: (DictionaryHeadword) -> Unit) {
    var relatives by remember(entry.id) { mutableStateOf<List<Entry>?>(null) }
    Expandable(R.string.own_dictionary_word_family, EntrySection.FAMILY, sections) {
        LaunchedEffect(entry.id) {
            relatives = try { dictionary.wordFamily(entry, lang) }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (_: Exception) { emptyList() }
        }
        val loaded = relatives
        if (loaded == null) Text(stringResource(R.string.own_searching), style = MaterialTheme.typography.bodySmall)
        else loaded.forEach { relative ->
            val current = relative.word == entry.word && relative.pos == entry.pos
            Column(Modifier.fillMaxWidth()
                .then(if (current) Modifier else Modifier.clickable { onOpen(DictionaryHeadword(relative.word, relative.pos)) })
                .heightIn(min = 48.dp).padding(vertical = 10.dp)) {
                Text("${relative.word} · ${posLabel(relative.pos)}", fontWeight = FontWeight.SemiBold,
                    color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                val meaning = relative.wordFamilyMeaning(target, lang)
                if (meaning.isNotBlank()) MeaningText(meaning, target, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodySmall, soft = true, summary = true)
            }
        }
    }
}

/** Learning-language text whose words open their own entry when tapped; long press still selects. */
@Composable
private fun Tap(text: String, lang: LanguageSpec, onSearch: (String) -> Unit,
    style: TextStyle = MaterialTheme.typography.bodyMedium) =
    TappableLearningText(text, lang, onSearch, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), selectable = true, style = style.copy(textDirection = TextDirection.Ltr))

@Composable
private fun Expandable(
    title: Int, section: EntrySection, sections: EntrySections,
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
        Chevron(Modifier.rotate(rotation))
    }
    if (expanded) Column(Modifier.fillMaxWidth().padding(bottom = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
    DictionaryDivider()
}
