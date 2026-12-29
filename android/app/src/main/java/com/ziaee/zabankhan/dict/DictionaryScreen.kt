package com.ziaee.zabankhan.dict

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private data class SearchPreview(
    val id: Long,
    val headword: DictionaryHeadword,
    val meaning: String,
    val target: String,
    val entry: Entry? = null,
    val displayWord: String = headword.word,
)

private data class LookupRequest(val headword: DictionaryHeadword, val typedForm: String? = null)

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DictionaryScreen(
    dictionary: OwnDictionary, lang: LanguageSpec, initialQuery: String,
    packs: OfflinePacks, sections: EntrySections, onLanguageChange: (LanguageSpec) -> Unit,
    target: String, onTargetChange: (String) -> Unit, speak: (String) -> Unit,
    appearance: Appearance, onAppearanceChange: (Appearance) -> Unit,
) {
    var query by remember { mutableStateOf(initialQuery) }
    var results by remember { mutableStateOf(emptyList<SearchPreview>()) }
    var searching by remember { mutableStateOf(false) }
    var searchFailed by remember { mutableStateOf(false) }
    // A back stack of opened headwords, so following a word-family link can be undone.
    var history by remember { mutableStateOf(emptyList<LookupRequest>()) }
    val selected = history.lastOrNull()
    var lookupFailed by remember(selected) { mutableStateOf(false) }
    var lookup by remember(selected) { mutableStateOf<DictionaryLookup?>(null) }
    var showLanguages by rememberSaveable { mutableStateOf(false) }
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
                    SearchPreview(it.id, it.headword, it.meaning, searchTarget, displayWord = it.displayWord)
                }
            } else {
                dictionary.search(query, lang, target = searchTarget).map {
                    SearchPreview(it.id, DictionaryHeadword(it.word, it.pos),
                        it.shortMeaning(searchTarget, lang), searchTarget, it, it.displayDictionaryHeadword(lang))
                }
            }
        }
        catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { results = emptyList(); searchFailed = true }
        finally { searching = false }
    }
    LaunchedEffect(selected) {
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
    fun openLanguages() {
        keyboard?.hide()
        focus.clearFocus()
        showLanguages = true
    }
    val keyboardVisible = WindowInsets.isImeVisible
    // Let Android dismiss the IME before the dictionary consumes system Back.
    BackHandler(enabled = !showAppearance && !showLanguages && selected != null && !keyboardVisible) { history = history.dropLast(1) }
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

    val entry = selected != null
    Surface(color = MaterialTheme.colorScheme.background) {
        Column(
            Modifier.fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top))
                .navigationBarsPadding().imePadding().padding(top = 4.dp)
        ) {
            if (!entry) {
                Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) {
                        Row(
                            Modifier.heightIn(min = 48.dp)
                                .clickable(role = Role.Button, onClickLabel = stringResource(R.string.change_dictionary_language),
                                    onClick = ::openLanguages),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            LanguageFlag(lang)
                            Text(stringResource(R.string.dictionary_pair, languageName(lang.code), languageName(target)),
                                Modifier.weight(1f, fill = false), style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp),
                                fontWeight = FontWeight.SemiBold)
                            Chevron()
                        }
                    }
                    IconButton(onClick = {
                        keyboard?.hide()
                        focus.clearFocus()
                        showAppearance = true
                    }, modifier = Modifier.size(48.dp)) {
                        Icon(painterResource(R.drawable.ic_dict_settings), stringResource(R.string.appearance_title),
                            Modifier.size(22.dp))
                    }
                }
            }
            // Keep the editable field at this call site when typing clears the entry history.
            Row(
                Modifier.fillMaxWidth().padding(start = if (entry) 0.dp else 16.dp, end = 16.dp,
                    top = if (entry) 0.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (entry) IconButton(onClick = ::back, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back), Modifier.size(22.dp))
                }
                DictionarySearchField(query, persianInput, entry, lang, Modifier.weight(1f),
                    onChange = { query = it; history = emptyList() },
                    onSearch = { keyboard?.hide(); focus.clearFocus() })
                if (entry) {
                    Spacer(Modifier.width(4.dp))
                    val description = stringResource(R.string.change_dictionary_language)
                    IconButton(onClick = ::openLanguages, modifier = Modifier.size(48.dp)
                        .semantics { contentDescription = description }) {
                        LanguageFlag(lang)
                    }
                }
            }

            val typography = MaterialTheme.typography
            val reading = typography.copy(
                headlineMedium = typography.headlineMedium.copy(fontSize = 34.sp, lineHeight = 46.sp),
                titleMedium = typography.titleMedium.copy(fontSize = 18.sp, lineHeight = 27.sp),
                bodyLarge = typography.bodyLarge.copy(fontSize = 18.sp),
                bodyMedium = typography.bodyMedium.copy(fontSize = 16.sp, lineHeight = 24.sp),
                bodySmall = typography.bodySmall.copy(fontSize = 14.sp),
                labelSmall = typography.labelSmall.copy(fontSize = 13.sp, lineHeight = 20.sp),
            ).readingTypography(appearance.textSize)
            MaterialTheme(typography = reading) {
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)) {
                    val current = lookup.takeIf { entry }
                    when {
                        entry && current == null -> Status(stringResource(R.string.own_searching), loading = true)
                        lookupFailed && entry && current?.entries.isNullOrEmpty() ->
                            Status(stringResource(R.string.own_search_error), MaterialTheme.colorScheme.error)
                        current != null -> LookupView(current, dictionary, lang, target, sections, speak, onTargetChange,
                            onSearch = { query = it; history = history + LookupRequest(DictionaryHeadword(it, "")) },
                            onOpen = { history = history + LookupRequest(it) })
                        searching -> Status(stringResource(R.string.own_searching), loading = true)
                        searchFailed -> Status(stringResource(R.string.own_search_error), MaterialTheme.colorScheme.error)
                        query.isBlank() -> RecentWords(recent, dictionary, lang, target,
                            header = { OfflineHome(lang, packs) },
                            onOpen = { query = it; history = listOf(LookupRequest(DictionaryHeadword(it, ""))) },
                            onClear = { recent = emptyList(); prefs.edit().remove(lang.recentKey).apply() })
                        results.isEmpty() -> Status(stringResource(R.string.own_no_entry))
                        else -> LazyColumn(
                            Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(top = 12.dp, bottom = 16.dp),
                        ) {
                            items(results, key = { it.id }) { preview ->
                                ResultRow(preview, lang, dictionary) {
                                    val typedForm = query.takeIf {
                                        lang.dictionaryPronouns.isNotEmpty() && !persianInput &&
                                            it != preview.headword.word
                                    }
                                    history = listOf(LookupRequest(preview.headword, typedForm))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showLanguages) LanguageSheet(lang, target, packs,
        onLanguage = {
            showLanguages = false
            if (it != lang) onLanguageChange(it)
        },
        onTarget = onTargetChange,
        onDismiss = { showLanguages = false },
    )
}

@Composable
private fun DictionarySearchField(
    query: String, persianInput: Boolean, entry: Boolean, lang: LanguageSpec, modifier: Modifier,
    onChange: (String) -> Unit, onSearch: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val focusRequester = remember { FocusRequester() }
    val focused by interaction.collectIsFocusedAsState()
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(if (entry) 14.dp else 16.dp)
    val style = MaterialTheme.typography.bodyLarge.copy(
        color = colors.onSurface, fontSize = 17.sp, lineHeight = 24.sp,
        textDirection = if (persianInput) TextDirection.Rtl else TextDirection.Ltr,
        textAlign = layoutStartAlignment(),
    )
    val description = stringResource(R.string.search)
    BasicTextField(
        value = query, onValueChange = onChange, modifier = modifier.focusRequester(focusRequester).semantics { contentDescription = description },
        interactionSource = interaction, cursorBrush = SolidColor(colors.primary), singleLine = true,
        textStyle = style, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        decorationBox = { input ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = if (entry) 48.dp else 56.dp)
                    .background(colors.surfaceContainer, shape)
                    .then(if (focused) Modifier.border(1.dp, colors.primary, shape) else Modifier)
                    .padding(start = if (entry) 14.dp else 16.dp, end = if (query.isNotEmpty() && !entry) 0.dp else 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (entry) 10.dp else 12.dp),
            ) {
                Icon(Icons.Default.Search, null, Modifier.size(22.dp), tint = colors.onSurfaceVariant)
                Box(Modifier.weight(1f).padding(vertical = 4.dp), contentAlignment = Alignment.CenterStart,
                    propagateMinConstraints = true) {
                    if (query.isEmpty()) Text(stringResource(R.string.own_search_hint, languageName(lang.code)),
                        style = style.copy(color = colors.onSurfaceVariant, textDirection = TextDirection.Content,
                            textAlign = layoutStartAlignment()))
                    input()
                }
                if (!entry && query.isNotEmpty()) IconButton(onClick = { onChange(""); focusRequester.requestFocus() }, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Default.Clear, stringResource(R.string.clear_search), Modifier.size(20.dp),
                        tint = colors.onSurfaceVariant)
                }
            }
        },
    )
}

@Composable
internal fun layoutStartAlignment(): TextAlign =
    if (LocalLayoutDirection.current == LayoutDirection.Rtl) TextAlign.Right else TextAlign.Left

@Composable
internal fun Status(text: String, color: Color = MaterialTheme.colorScheme.onSurfaceVariant, loading: Boolean = false) {
    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(text, color = color, style = MaterialTheme.typography.bodyMedium)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResultRow(preview: SearchPreview, lang: LanguageSpec, dictionary: OwnDictionary, onClick: () -> Unit) {
    val gender by produceState(preview.entry?.gender.orEmpty(), preview.id, preview.entry) {
        // The reverse index omits gender. Resolve it only when the corresponding row is composed.
        if (preview.entry == null && preview.headword.pos in setOf("noun", "proper noun")) {
            value = dictionary.lookupOrEmpty(preview.headword.word, lang).entries
                .firstOrNull { it.id == preview.id }?.gender.orEmpty()
        }
    }
    Column(
        Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).heightIn(min = 75.dp)
            .padding(vertical = 10.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Headword(preview.displayWord, Modifier.align(Alignment.CenterVertically))
            Text(posAndGender(preview.headword.pos, gender, lang), Modifier.align(Alignment.CenterVertically),
                style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
        if (preview.meaning.isNotBlank()) {
            MeaningText(preview.meaning, preview.target, Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodySmall, soft = true, summary = true)
        } else if (lang.isNativeTarget(preview.target)) {
            Text(nativeDefinitionUnavailable(lang), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    DictionaryDivider()
}

internal fun Entry.shortMeaning(target: String, lang: LanguageSpec): String =
    wordFamilyMeaning(target, lang).ifBlank {
        if (target == Languages.PERSIAN.code) en.firstOrNull().orEmpty() else ""
    }

@Composable
private fun RecentWords(
    recent: List<String>, dictionary: OwnDictionary, lang: LanguageSpec, target: String,
    header: @Composable () -> Unit, onOpen: (String) -> Unit, onClear: () -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
        item { header() }
        if (recent.isEmpty()) item { Status(stringResource(R.string.start_hint, languageName(lang.code))) }
        else {
            item {
                Row(Modifier.padding(top = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.recent), Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = onClear, modifier = Modifier.heightIn(min = 48.dp),
                        contentPadding = PaddingValues(0.dp)) { Text(stringResource(R.string.clear)) }
                }
            }
            items(recent, key = { it }) { word ->
                val summaryTarget = if (lang.isNativeTarget(target)) Languages.PERSIAN.code else target
                val entries by produceState(emptyList<Entry>(), word, lang) {
                    val details = dictionary.lookupOrEmpty(word, lang)
                    value = details.entries + details.idioms
                }
                val meaning = entries.firstNotNullOfOrNull {
                    it.shortMeaning(summaryTarget, lang).takeIf(String::isNotBlank)
                }.orEmpty()
                Column(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(word) }
                        .heightIn(min = 67.dp).padding(vertical = 8.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Headword(word)
                    if (meaning.isNotBlank()) MeaningText(meaning, summaryTarget, Modifier.fillMaxWidth(),
                        style = MaterialTheme.typography.bodySmall, soft = true, summary = true)
                }
                DictionaryDivider()
            }
        }
    }
}

@Composable
internal fun sourceCredit(lang: LanguageSpec): String = stringResource(
    when (lang.code) {
        Languages.FRENCH.code -> R.string.source_credit_fr
        Languages.SPANISH.code -> R.string.source_credit_es
        Languages.GERMAN.code -> R.string.source_credit_de
        Languages.ENGLISH.code -> R.string.source_credit_en
        Languages.ITALIAN.code -> R.string.source_credit_it
        Languages.RUSSIAN.code -> R.string.source_credit_ru
        else -> R.string.source_credit
    },
)
