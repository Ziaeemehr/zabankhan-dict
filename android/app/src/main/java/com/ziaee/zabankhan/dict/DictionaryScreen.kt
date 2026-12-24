package com.ziaee.zabankhan.dict

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextAlign
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private data class SearchPreview(
    val id: Long,
    val headword: DictionaryHeadword,
    val ipa: String,
    val meaning: String,
    val target: String,
    val entry: Entry? = null,
    val displayWord: String = headword.word,
)

private data class LookupRequest(val headword: DictionaryHeadword, val typedForm: String? = null)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun DictionaryScreen(
    dictionary: OwnDictionary, lang: LanguageSpec, initialQuery: String,
    onLanguageChange: (LanguageSpec) -> Unit,
    initialTarget: String, onTargetChange: (String) -> Unit, speak: (String) -> Unit,
    appearance: Appearance, onAppearanceChange: (Appearance) -> Unit,
) {
    var query by remember { mutableStateOf(initialQuery) }
    var results by remember { mutableStateOf(emptyList<SearchPreview>()) }
    var searching by remember { mutableStateOf(false) }
    var searchFailed by remember { mutableStateOf(false) }
    var lookupFailed by remember { mutableStateOf(false) }
    // A back stack of opened headwords, so following a word-family link can be undone.
    var history by remember { mutableStateOf(emptyList<LookupRequest>()) }
    val selected = history.lastOrNull()
    var lookup by remember { mutableStateOf<DictionaryLookup?>(null) }
    val targets = listOfNotNull(
        Languages.PERSIAN.code to "فارسی",
        Languages.ENGLISH.code to "English",
        (lang.code to "Français").takeIf { lang == Languages.FRENCH },
    )
    var target by remember {
        mutableStateOf(initialTarget.takeIf { saved -> targets.any { it.first == saved } } ?: Languages.PERSIAN.code)
    }
    var showOffline by remember { mutableStateOf(false) }
    var showAppearance by rememberSaveable { mutableStateOf(false) }
    val prefs = LocalContext.current.getSharedPreferences("settings", android.content.Context.MODE_PRIVATE)
    var recent by remember { mutableStateOf(prefs.getString(lang.recentKey, "").orEmpty().lines().filter(String::isNotBlank)) }

    val keyboard = LocalSoftwareKeyboardController.current
    val focus = LocalFocusManager.current

    val persianInput = hasPersianSearchInput(query)
    val searchTarget = if (persianInput) Languages.PERSIAN.code else target
    LaunchedEffect(query, searchTarget) {
        if (query.isBlank()) { results = emptyList(); searchFailed = false; searching = false; return@LaunchedEffect }
        searching = true
        searchFailed = false
        try {
            delay(300)
            results = if (persianInput) {
                dictionary.searchPersian(query, lang).map {
                    SearchPreview(it.id, it.headword, it.ipa, it.meaning, searchTarget, displayWord = it.displayWord)
                }
            } else {
                dictionary.search(query, lang, target = searchTarget).map {
                    SearchPreview(it.id, DictionaryHeadword(it.word, it.pos), it.ipa,
                        it.shortMeaning(searchTarget, lang), searchTarget, it, it.displayDictionaryHeadword(lang))
                }
            }
        }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { results = emptyList(); searchFailed = true }
        finally { searching = false }
    }
    LaunchedEffect(selected) {
        lookup = null
        lookupFailed = false
        val request = selected ?: return@LaunchedEffect
        val entry = request.headword
        focus.clearFocus(force = true)
        keyboard?.hide()
        recent = (listOf(entry.word) + recent.filter { it != entry.word }).take(30)
        prefs.edit().putString(lang.recentKey, recent.joinToString("\n")).apply()
        lookup = try {
            // A blank POS means a tapped or recent word: look it up like the reader does, inflections included.
            val exact = entry.takeIf { it.pos.isNotBlank() }
            val typed = request.typedForm?.let { dictionary.lookup(it, lang, exactEntry = exact) }
            typed?.takeIf { it.entries.isNotEmpty() } ?: dictionary.lookup(entry.word, lang, exactEntry = exact)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            lookupFailed = true
            DictionaryLookup(entry.word, results.filter { it.headword == entry }.mapNotNull { it.entry }, emptyList(), emptyList())
        }
    }
    val keyboardVisible = WindowInsets.isImeVisible
    // Let Android dismiss the IME before the dictionary consumes system Back.
    BackHandler(enabled = !showAppearance && selected != null && !keyboardVisible) { history = history.dropLast(1) }
    if (showAppearance) {
        BackHandler { showAppearance = false }
        AppearanceScreen(appearance, onAppearanceChange, onBack = { showAppearance = false })
        return
    }
    fun back() {
        if (keyboardVisible) {
            keyboard?.hide()
            focus.clearFocus()
        } else history = history.dropLast(1)
    }

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        OfflineDownload(dictionary, lang, showOffline, { showOffline = false }) { offlineCard ->
            Scaffold(topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.app_name), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        if (selected != null) IconButton(onClick = ::back) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                        }
                    },
                    actions = {
                        TextButton(onClick = { showOffline = true }) {
                            Text("↓", style = MaterialTheme.typography.titleLarge)
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.offline))
                        }
                        IconButton(onClick = {
                            keyboard?.hide()
                            focus.clearFocus()
                            showAppearance = true
                        }) {
                            Icon(Icons.Default.Settings, stringResource(R.string.appearance_title))
                        }
                    },
                )
            }) { padding ->
                Column(Modifier.padding(padding).fillMaxSize().padding(horizontal = 16.dp)) {
                    LanguagePicker(lang) {
                        keyboard?.hide()
                        focus.clearFocus()
                        onLanguageChange(it)
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it; history = emptyList() },
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        shape = MaterialTheme.shapes.large,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        ),
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            textDirection = if (persianInput) TextDirection.Rtl else TextDirection.Ltr,
                            textAlign = if (persianInput) TextAlign.Right else TextAlign.Left,
                        ),
                        placeholder = { Text(stringResource(R.string.own_search_hint, languageName(lang))) },
                        leadingIcon = { Icon(Icons.Default.Search, null) },
                        trailingIcon = {
                            if (query.isNotEmpty()) IconButton(onClick = { query = ""; history = emptyList() }) {
                                Icon(Icons.Default.Clear, stringResource(R.string.clear))
                            }
                        },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            keyboard?.hide()
                            focus.clearFocus()
                        }),
                    )
                    TargetPicker(targets, target) { target = it; onTargetChange(it) }
                    Spacer(Modifier.height(10.dp))
                    MaterialTheme(typography = MaterialTheme.typography.readingTypography(appearance.textSize)) {
                        val current = lookup
                        when {
                            selected != null && current == null -> Status(stringResource(R.string.own_searching), loading = true)
                            lookupFailed && current?.entries.isNullOrEmpty() -> Status(stringResource(R.string.own_search_error), MaterialTheme.colorScheme.error)
                            current != null -> LookupView(current, dictionary, lang, target, speak,
                                onSearch = { query = it; history = history + LookupRequest(DictionaryHeadword(it, "")) },
                                onOpen = { history = history + LookupRequest(it) })
                            searching -> Status(stringResource(R.string.own_searching), loading = true)
                            searchFailed -> Status(stringResource(R.string.own_search_error), MaterialTheme.colorScheme.error)
                            query.isNotBlank() && results.isEmpty() -> Status(stringResource(R.string.own_no_entry))
                            query.isBlank() -> RecentWords(recent, lang,
                                header = offlineCard,
                                onOpen = { query = it; history = listOf(LookupRequest(DictionaryHeadword(it, ""))) },
                                onClear = { recent = emptyList(); prefs.edit().remove(lang.recentKey).apply() })
                            else -> LazyColumn(
                                Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(bottom = 16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                items(results, key = { it.id }) { entry ->
                                    ResultRow(entry, lang) {
                                        val typedForm = query.takeIf {
                                            lang.dictionaryPronouns.isNotEmpty() && !persianInput &&
                                                it != entry.headword.word
                                        }
                                        history = listOf(LookupRequest(entry.headword, typedForm))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Status(text: String, color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurfaceVariant, loading: Boolean = false) {
    Surface(Modifier.fillMaxWidth().padding(vertical = 16.dp), shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            Text(text, color = color, style = MaterialTheme.typography.bodyLarge)
        }
    }
}

@Composable
private fun languageName(lang: LanguageSpec): String =
    Locale.forLanguageTag(lang.ttsLocale).getDisplayLanguage(LocalConfiguration.current.locales[0])
        .replaceFirstChar { it.titlecase() }

@Composable
private fun LanguagePicker(lang: LanguageSpec, onChange: (LanguageSpec) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        TextButton(onClick = { expanded = true }) { Text("${languageOption(lang)} ▾") }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            Languages.learnable.forEach { option ->
                DropdownMenuItem(text = { Text(languageOption(option)) }, onClick = {
                    expanded = false
                    if (lang != option) onChange(option)
                })
            }
        }
    }
}

@Composable
private fun languageOption(lang: LanguageSpec): String {
    val name = languageName(lang)
    return if (lang.experimental) stringResource(R.string.language_experimental, name) else name
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TargetPicker(options: List<Pair<String, String>>, target: String, onChange: (String) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(top = 6.dp)) {
        options.forEachIndexed { index, (code, label) ->
            SegmentedButton(
                selected = code == target,
                onClick = { onChange(code) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                modifier = Modifier.heightIn(min = 48.dp),
                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }
    }
}

@Composable
private fun ResultRow(entry: SearchPreview, lang: LanguageSpec, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(entry.displayWord, Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium.copy(textDirection = TextDirection.Ltr),
                    fontWeight = FontWeight.SemiBold)
                if (entry.ipa.isNotBlank()) {
                    Text(
                        entry.ipa,
                        Modifier.widthIn(max = 112.dp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            val pos = posLabel(entry.headword.pos)
            val summary = entry.meaning.ifBlank {
                if (entry.target == lang.code) stringResource(R.string.french_definition_unavailable) else ""
            }
            Text(pos, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            MeaningText(summary, entry.target, Modifier.fillMaxWidth(), small = true, maxLines = 2)
        }
    }
}

internal fun Entry.shortMeaning(target: String, lang: LanguageSpec): String =
    wordFamilyMeaning(target, lang).ifBlank {
        if (target == Languages.PERSIAN.code) en.firstOrNull().orEmpty() else ""
    }

@Composable
private fun posLabel(pos: String): String = when (pos.lowercase()) {
    "noun" -> stringResource(R.string.pos_noun)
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
private fun LookupView(
    lookup: DictionaryLookup, dictionary: OwnDictionary, lang: LanguageSpec, target: String,
    speak: (String) -> Unit, onSearch: (String) -> Unit, onOpen: (DictionaryHeadword) -> Unit,
) {
    val entries = (lookup.entries + lookup.idioms).distinctBy { it.id }.take(8)
    if (entries.isEmpty()) { Status(stringResource(R.string.own_no_entry)); return }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
        items(entries, key = { it.id }) { entry -> EntryCard(entry, dictionary, lang, target, speak, onSearch, onOpen) }
        if (target == lang.code) item {
            Text(stringResource(R.string.own_dictionary_french_attribution), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryCard(
    entry: Entry, dictionary: OwnDictionary, lang: LanguageSpec, target: String,
    speak: (String) -> Unit, onSearch: (String) -> Unit, onOpen: (DictionaryHeadword) -> Unit,
) {
    val uri = LocalUriHandler.current
    OutlinedCard(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.outlinedCardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(entry.displayDictionaryHeadword(lang), Modifier.weight(1f),
                    style = MaterialTheme.typography.headlineMedium.copy(textDirection = TextDirection.Ltr),
                    fontWeight = FontWeight.SemiBold)
                IconButton(onClick = { speak(entry.word) }) { Icon(Icons.Default.PlayArrow, stringResource(R.string.own_listen)) }
            }
            if (entry.ipa.isNotBlank()) Text(entry.ipa, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(posLabel(entry.pos), genderLabel(entry.gender, lang)).filter(String::isNotBlank).forEach { label ->
                    Surface(shape = MaterialTheme.shapes.small, color = MaterialTheme.colorScheme.secondaryContainer) {
                        Text(label, Modifier.padding(horizontal = 10.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium)
                    }
                }
                if (entry.freq > 0) Text(stringResource(R.string.frequency, entry.freq.coerceIn(1, 5)),
                    Modifier.padding(vertical = 4.dp), style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            var linkFailed by remember(entry.id) { mutableStateOf(false) }
            val conjugationUrl = lang.conjugationUrlTemplate
            if (entry.pos.equals("verb", ignoreCase = true) && conjugationUrl != null) {
                val verb = Uri.encode(entry.word.trim())
                IconButton(onClick = {
                    linkFailed = runCatching {
                        uri.openUri(conjugationUrl.replace("{word}", verb))
                    }.isFailure
                }) {
                    Image(painterResource(R.drawable.ic_dict_reverso), stringResource(R.string.reverso_conjugation), Modifier.size(28.dp))
                }
                if (linkFailed) Text(stringResource(R.string.reverso_open_failed), color = MaterialTheme.colorScheme.error)
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            if (lang.hasBundledDictionaryLinks) entry.opposite?.let { opposite ->
                AssistChip(modifier = Modifier.heightIn(min = 48.dp), onClick = { onOpen(opposite) }, label = { Text("${stringResource(R.string.own_dictionary_opposite)}: ${opposite.word}") })
            }
            // Meaning text and example text follow their own languages.
            if (target == lang.code) MonolingualSenses(entry, lang, speak, onSearch, uri::openUri)
            else entry.senses.filter { (if (target == Languages.PERSIAN.code) it.fa.ifBlank { it.en } else it.en).isNotBlank() }
                .forEachIndexed { index, sense ->
                val meaning = if (target == Languages.PERSIAN.code) sense.fa.ifBlank { sense.en } else sense.en
                SelectionContainer {
                    NumberedSense(index) {
                        MeaningText(meaning, target, Modifier.fillMaxWidth())
                        if (sense.tags.isNotEmpty()) Text(sense.tags.joinToString(", "), style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        sense.examples.firstOrNull()?.let { ExampleText(it, lang, target, speak, onSearch) }
                    }
                }
                if (sense.synonyms.isNotEmpty()) WordChips(stringResource(R.string.own_dictionary_synonyms), sense.synonyms, onSearch)
            }
            val examples = entry.senses.flatMap { it.examples.drop(1) }
            if (examples.isNotEmpty()) Expandable(stringResource(R.string.own_compact_examples, examples.size)) {
                examples.forEach { ExampleText(it, lang, target, speak, onSearch) }
            }
            if (entry.expressions.isNotEmpty()) Expandable(stringResource(R.string.own_compact_expressions, entry.expressions.size)) {
                entry.expressions.forEach { expression ->
                    Text(expression, Modifier.fillMaxWidth().clickable { onSearch(expression) }.heightIn(min = 48.dp).padding(vertical = 10.dp),
                        color = MaterialTheme.colorScheme.primary)
                }
            }
            val forms = entry.formLabels
            if (entry.forms.isNotEmpty() && lang.dictionaryPronouns.isNotEmpty()) {
                Expandable(stringResource(R.string.own_dictionary_forms)) { DictionaryForms(entry, lang) }
            } else if (forms.isNotEmpty()) Expandable(stringResource(R.string.own_compact_forms, forms.size)) {
                SelectionContainer {
                    Column { entry.forms.forEach { (code, values) ->
                        Text("${formLabelText(code)}: ${values.joinToString(", ")}", style = MaterialTheme.typography.bodyMedium)
                    } }
                }
            }
            if (lang.hasBundledDictionaryLinks && entry.wordFamily.isNotEmpty()) WordFamily(entry, dictionary, lang, target, onOpen)
        }
    }
}

@Composable
private fun NumberedSense(index: Int, content: @Composable ColumnScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("${index + 1}", Modifier.width(20.dp).padding(top = 5.dp), style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
}

@Composable
private fun MeaningText(text: String, target: String, modifier: Modifier = Modifier, small: Boolean = false, maxLines: Int = Int.MAX_VALUE) {
    val persian = target == Languages.PERSIAN.code && text.any { it in '\u0600'..'\u06ff' }
    Text(text, modifier, maxLines = maxLines, overflow = TextOverflow.Ellipsis, style = (if (small) MaterialTheme.typography.bodySmall else MaterialTheme.typography.bodyLarge).copy(
        textDirection = if (persian) TextDirection.Rtl else TextDirection.Ltr,
        textAlign = if (persian) TextAlign.Right else TextAlign.Left),
        color = if (small) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
}

@Composable
private fun ExampleText(example: Example, lang: LanguageSpec, target: String, speak: (String) -> Unit, onSearch: (String) -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TappableLearningText("« ${example.text} »", lang, onSearch, Modifier.weight(1f).heightIn(min = 48.dp), selectable = true,
                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic, textDirection = TextDirection.Ltr))
                    IconButton(onClick = { speak(example.text) }) { Icon(Icons.Default.PlayArrow, stringResource(R.string.own_listen)) }
                }
            }
            val translation = if (target == Languages.PERSIAN.code) example.fa.ifBlank { example.en } else example.en
            if (translation.isNotBlank()) MeaningText(translation, target, Modifier.fillMaxWidth(), small = true)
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
private fun MonolingualSenses(entry: Entry, lang: LanguageSpec, speak: (String) -> Unit, onSearch: (String) -> Unit, openUri: (String) -> Unit) {
    val learner = entry.learner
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
            } else if (entry.monolingualDefinitions.isEmpty()) {
                Text(stringResource(R.string.french_definition_unavailable), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else entry.monolingualDefinitions.forEachIndexed { index, sense ->
                NumberedSense(index) {
                    Tap(sense.definition, lang, onSearch, MaterialTheme.typography.bodyLarge)
                    if (sense.tags.isNotEmpty()) Text(sense.tags.joinToString(", "), style = MaterialTheme.typography.labelSmall)
                    if (sense.example.isNotBlank()) ExampleText(Example(sense.example, "", ""), lang, lang.code, speak, onSearch)
                }
            }
            lang.monolingualSourceUrlTemplate?.let { template ->
                TextButton(onClick = { openUri(template.replace("{word}", entry.word.replace(" ", "_"))) },
                    contentPadding = PaddingValues(0.dp)) { Text("Wiktionnaire ↗", style = MaterialTheme.typography.labelSmall) }
            }
        }
    }
}

@Composable
private fun WordFamily(entry: Entry, dictionary: OwnDictionary, lang: LanguageSpec, target: String, onOpen: (DictionaryHeadword) -> Unit) {
    var relatives by remember(entry.id) { mutableStateOf<List<Entry>?>(null) }
    Expandable(stringResource(R.string.own_dictionary_word_family)) {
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
                if (meaning.isNotBlank()) MeaningText(meaning, target, Modifier.fillMaxWidth(), small = true)
            }
        }
    }
}

@Composable
private fun Expandable(title: String, content: @Composable ColumnScope.() -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.animateContentSize()) {
        TextButton(modifier = Modifier.heightIn(min = 48.dp), onClick = { expanded = !expanded }, contentPadding = PaddingValues(0.dp)) {
            Text("${if (expanded) "▾" else "▸"} $title", style = MaterialTheme.typography.titleSmall)
        }
        AnimatedVisibility(expanded) { Column(verticalArrangement = Arrangement.spacedBy(10.dp), content = content) }
    }
}

@Composable
private fun OfflineDownload(dictionary: OwnDictionary, lang: LanguageSpec, showDialog: Boolean, onDismiss: () -> Unit,
    content: @Composable (offlineCard: @Composable () -> Unit) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var main by remember { mutableStateOf<DictionaryDownload?>(null) }
    var definitions by remember { mutableStateOf<DictionaryDownload?>(null) }
    var progress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var operation by remember { mutableStateOf<Job?>(null) }
    var failure by remember { mutableStateOf<Int?>(null) }
    var phase by remember { mutableStateOf(R.string.offline_dictionary) }
    val busy = operation != null
    val hasDefinitions = lang.monolingualPackId != null
    val ready = lang.isOfflineReady(main, definitions)
    val statusLoaded = main != null && (!hasDefinitions || definitions != null)
    suspend fun refreshStatus() {
        main = dictionary.status(lang)
        if (hasDefinitions) definitions = dictionary.monolingualStatus(lang)
    }
    fun run(errorMessage: Int, block: suspend () -> Unit) {
        if (operation != null) return
        failure = null
        operation = scope.launch(start = CoroutineStart.LAZY) {
            try {
                block()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                failure = errorMessage
            } finally {
                // A cancelled download keeps completed parts so the next attempt can resume.
                withContext(NonCancellable) {
                    progress = null
                    try { refreshStatus() }
                    finally { operation = null }
                }
            }
        }
        operation?.start()
    }
    LaunchedEffect(showDialog) {
        if (busy) return@LaunchedEffect
        refreshStatus()
        // Reuse packs the Zabankhan app already downloaded instead of asking for a second download.
        if (!lang.isOfflineReady(main, definitions)) run(R.string.offline_failed) {
            phase = R.string.offline_dictionary
            dictionary.adoptPeerPacks(lang) { done, total -> progress = done to total }
        }
    }

    @Composable fun packStatus(label: Int, status: DictionaryDownload?) {
        Text(stringResource(label), style = MaterialTheme.typography.titleSmall)
        if (status != null && status.total > 0) {
            Text(stringResource(R.string.offline_status, status.completed, status.total,
                Formatter.formatShortFileSize(context, status.bytes)), style = MaterialTheme.typography.bodySmall)
        } else if (status != null) {
            Text(stringResource(R.string.offline_not_ready), style = MaterialTheme.typography.bodySmall)
        }
    }

    val statusContent: @Composable () -> Unit = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (ready) Text(stringResource(R.string.offline_ready), color = MaterialTheme.colorScheme.primary)
                packStatus(R.string.offline_dictionary, main)
                if (hasDefinitions) packStatus(R.string.offline_definitions, definitions)
                if (busy) {
                    val current = progress
                    if (current == null || current.second == 0) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    } else {
                        val (done, total) = current
                        Text(stringResource(R.string.offline_progress, stringResource(phase), done, total),
                            style = MaterialTheme.typography.bodySmall)
                        LinearProgressIndicator(progress = { done / total.toFloat() }, Modifier.fillMaxWidth())
                    }
                }
                failure?.let { Text(stringResource(it), color = MaterialTheme.colorScheme.error) }
                if (showDialog && !busy && (main?.bytes ?: 0L) + (definitions?.bytes ?: 0L) > 0L) {
                    TextButton(onClick = {
                        run(R.string.offline_delete_failed) {
                            dictionary.delete(lang)
                            if (hasDefinitions) dictionary.deleteMonolingual(lang)
                        }
                    }) { Text(stringResource(R.string.offline_delete)) }
                }
            }
        }
    val canUpgrade = showDialog && main?.complete == true && main?.supportsPersianSearch == false
    val downloadButton: @Composable () -> Unit = {
            if ((!ready || canUpgrade) && !busy) {
                Button(enabled = statusLoaded, onClick = {
                    run(R.string.offline_failed) {
                        if (main?.complete != true || canUpgrade) {
                            phase = R.string.offline_dictionary
                            dictionary.downloadAll(lang) { done, total -> progress = done to total }
                            main = dictionary.status(lang)
                        }
                        if (hasDefinitions && definitions?.complete != true) {
                            progress = null
                            phase = R.string.offline_definitions
                            dictionary.downloadAllMonolingual(lang) { done, total -> progress = done to total }
                        }
                    }
                }) { Text(stringResource(if (canUpgrade && ready) R.string.offline_update else R.string.offline_download)) }
            }
        }
    val dismissButton: @Composable () -> Unit = {
        TextButton(onClick = { if (busy) operation?.cancel() else onDismiss() }) {
            Text(stringResource(if (busy) R.string.cancel else R.string.close))
        }
    }
    content {
        if (!ready && statusLoaded) OutlinedCard(Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.offline_download), style = MaterialTheme.typography.titleMedium)
                statusContent()
                downloadButton()
                if (busy) dismissButton()
            }
        }
    }
    if (showDialog) AlertDialog(onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.offline)) }, text = statusContent,
        confirmButton = downloadButton, dismissButton = dismissButton)

}

@Composable
private fun RecentWords(recent: List<String>, lang: LanguageSpec, header: @Composable () -> Unit, onOpen: (String) -> Unit, onClear: () -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        item { header() }
        if (recent.isEmpty()) item { Status(stringResource(R.string.start_hint, languageName(lang))) }
        if (recent.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.recent), Modifier.weight(1f), textAlign = TextAlign.Left,
                        style = MaterialTheme.typography.titleSmall)
                    TextButton(onClick = onClear) { Text(stringResource(R.string.clear)) }
                }
            }
            items(recent) { word ->
                Text(word, Modifier.fillMaxWidth().clickable { onOpen(word) }.heightIn(min = 48.dp).padding(horizontal = 8.dp, vertical = 14.dp),
                    style = MaterialTheme.typography.bodyLarge)
                HorizontalDivider()
            }
        }
        item {
            Text(sourceCredit(lang), Modifier.padding(vertical = 16.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
internal fun sourceCredit(lang: LanguageSpec): String = stringResource(
    when (lang.code) {
        Languages.FRENCH.code -> R.string.source_credit_fr
        Languages.SPANISH.code -> R.string.source_credit_es
        Languages.GERMAN.code -> R.string.source_credit_de
        else -> R.string.source_credit
    },
)

/** Learning-language text whose words open their own entry when tapped; long press still selects. */
@Composable
private fun Tap(text: String, lang: LanguageSpec, onSearch: (String) -> Unit,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyMedium) =
    TappableLearningText(text, lang, onSearch, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), selectable = true, style = style.copy(textDirection = TextDirection.Ltr))
