package com.ziaee.zabankhan.dict

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.NumberFormat

@Composable
internal fun languageName(code: String): String = stringResource(when (code) {
    "fr" -> R.string.language_french
    "es" -> R.string.language_spanish
    "de" -> R.string.language_german
    "en" -> R.string.language_english
    "it" -> R.string.language_italian
    "ru" -> R.string.language_russian
    else -> R.string.language_persian
})

@Composable
internal fun wiktionaryName(lang: LanguageSpec): String = stringResource(when (lang.code) {
    "fr" -> R.string.wiktionary_fr
    "es" -> R.string.wiktionary_es
    else -> R.string.wiktionary_de
})

@Composable
internal fun nativeDefinitionUnavailable(lang: LanguageSpec): String =
    stringResource(R.string.native_definition_unavailable, languageName(lang.code))

@Composable
internal fun MeaningTargetButtons(
    lang: LanguageSpec, target: String, onTarget: (String) -> Unit, modifier: Modifier = Modifier,
) {
    val options = listOfNotNull("fa", "en", lang.code.takeIf { lang.monolingualPackId != null })
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (code in options) {
            val selected = code == target
            Surface(
                Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp))
                    .selectable(selected, role = Role.RadioButton, onClick = { onTarget(code) }),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            ) {
                Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 6.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center) {
                    Text(languageName(code), textAlign = TextAlign.Center,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
    }
}

@Composable
internal fun localNumber(number: Int): String =
    NumberFormat.getIntegerInstance(LocalConfiguration.current.locales[0]).format(number)

@Composable
internal fun Chevron(modifier: Modifier = Modifier) {
    Icon(painterResource(R.drawable.ic_dict_chevron), null, modifier.size(18.dp))
}

@Composable
internal fun LanguageFlag(lang: LanguageSpec) {
    val outline = MaterialTheme.colorScheme.outlineVariant
    Canvas(Modifier.size(30.dp).clip(CircleShape)) {
        fun stripe(color: Long, start: Float, end: Float) {
            val vertical = lang.code == "fr" || lang.code == "it"
            drawRect(
                Color(color),
                topLeft = if (vertical) Offset(size.width * start, 0f) else Offset(0f, size.height * start),
                size = if (vertical) Size(size.width * (end - start), size.height)
                else Size(size.width, size.height * (end - start)),
            )
        }
        when (lang.code) {
            "fr" -> {
                drawRect(Color(0xFFFFFFFF))
                stripe(0xFF1F3F94, 0f, 1f / 3)
                stripe(0xFFD7323E, 2f / 3, 1f)
            }
            "es" -> {
                drawRect(Color(0xFFC8202F))
                stripe(0xFFF6C21C, .27f, .73f)
            }
            "de" -> {
                drawRect(Color(0xFFD6202B))
                stripe(0xFF1A1A1A, 0f, 1f / 3)
                stripe(0xFFF4C400, 2f / 3, 1f)
            }
            "it" -> {
                drawRect(Color(0xFFFFFFFF))
                stripe(0xFF138A4B, 0f, 1f / 3)
                stripe(0xFFCE2B37, 2f / 3, 1f)
            }
            "ru" -> {
                drawRect(Color(0xFFFFFFFF))
                stripe(0xFF1C4FA1, 1f / 3, 2f / 3)
                stripe(0xFFD52B1E, 2f / 3, 1f)
            }
            "en" -> {
                val white = Color(0xFFFFFFFF)
                val red = Color(0xFFC8102E)
                fun cross(color: Color, width: Float) {
                    drawLine(color, Offset(center.x, 0f), Offset(center.x, size.height), size.width * width)
                    drawLine(color, Offset(0f, center.y), Offset(size.width, center.y), size.width * width)
                }
                fun diagonals(color: Color, width: Float) {
                    drawLine(color, Offset.Zero, Offset(size.width, size.height), size.width * width)
                    drawLine(color, Offset(size.width, 0f), Offset(0f, size.height), size.width * width)
                }
                drawRect(Color(0xFF012169))
                diagonals(white, .2f)
                diagonals(red, .07f)
                cross(white, .34f)
                cross(red, .2f)
            }
        }
        val stroke = 1.dp.toPx()
        drawCircle(outline.copy(alpha = .65f), radius = size.minDimension / 2 - stroke / 2, style = Stroke(stroke))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LanguageSheet(
    lang: LanguageSpec,
    target: String,
    packs: OfflinePacks,
    onLanguage: (LanguageSpec) -> Unit,
    onTarget: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var delete by remember { mutableStateOf<LanguageSpec?>(null) }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        scrimColor = if (MaterialTheme.colorScheme.surface.luminance() > .5f) Color(0x73141E1A) else Color(0x99000000),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        dragHandle = null,
    ) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(start = 8.dp, end = 8.dp, top = 24.dp, bottom = 28.dp)) {
            Text(stringResource(R.string.dictionary_language), Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp), fontWeight = FontWeight.SemiBold)
            Languages.learnable.forEach { option ->
                LanguageRow(option, lang == option, packs, { onLanguage(option) }, { delete = option })
            }
            Text(stringResource(R.string.meaning_language), Modifier.padding(start = 8.dp, end = 8.dp, top = 20.dp, bottom = 8.dp),
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            MeaningTargetButtons(lang, target, onTarget, Modifier.padding(horizontal = 8.dp))
        }
    }
    delete?.let { option ->
        AlertDialog(
            onDismissRequest = { delete = null },
            title = { Text(stringResource(R.string.offline_delete)) },
            text = { Text(stringResource(R.string.offline_confirm_delete, languageName(option.code))) },
            confirmButton = {
                TextButton(onClick = { delete = null; packs.delete(option) }) {
                    Text(stringResource(R.string.offline_delete))
                }
            },
            dismissButton = { TextButton(onClick = { delete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LanguageRow(lang: LanguageSpec, selected: Boolean, packs: OfflinePacks,
    onPick: () -> Unit, onDelete: () -> Unit,
) {
    val pack = packs[lang]
    Surface(
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(14.dp),
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    Modifier.weight(1f).selectable(selected, role = Role.RadioButton, onClick = onPick)
                        .heightIn(min = 72.dp).padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LanguageFlag(lang)
                    Column {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(languageName(lang.code), style = MaterialTheme.typography.titleMedium.copy(fontSize = 17.sp),
                                fontWeight = FontWeight.SemiBold)
                            if (lang.experimental) Text(stringResource(R.string.language_experimental),
                                Modifier.align(Alignment.CenterVertically), style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        val subtitle = stringResource(R.string.language_entries, localNumber(lang.approximateEntriesThousands))
                        Text(subtitle,
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (pack.busy) {
                    CompactPackProgress(pack, Modifier.weight(.62f)) { packs.cancel(lang) }
                } else if (pack.loaded || pack.failure != null) {
                    var menu by remember { mutableStateOf(false) }
                    Box(Modifier.weight(.52f, fill = false)) {
                        if (pack.ready) {
                            PackAction(stringResource(R.string.offline_ready), { menu = true }) {
                                Icon(Icons.Default.Check, null, Modifier.size(18.dp))
                            }
                        } else {
                            PackAction(packSize(lang), { packs.download(lang) },
                                stringResource(R.string.offline_download_size, packSize(lang))) {
                                Icon(painterResource(R.drawable.ic_dict_download), null, Modifier.size(18.dp))
                            }
                        }
                        DropdownMenu(menu, onDismissRequest = { menu = false }) {
                            if (pack.canUpgrade) DropdownMenuItem(
                                text = { Text(stringResource(R.string.offline_update)) },
                                onClick = { menu = false; packs.download(lang, upgrade = true) },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.offline_delete)) },
                                onClick = { menu = false; onDelete() },
                            )
                        }
                    }
                }
            }
            pack.failure?.let {
                Text(stringResource(it), Modifier.padding(bottom = 8.dp), color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun PackAction(label: String, onClick: () -> Unit, actionLabel: String? = null, icon: @Composable () -> Unit) {
    Row(
        Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClickLabel = actionLabel, onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.primary) {
            icon()
            Text(label, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun packSize(lang: LanguageSpec): String =
    stringResource(R.string.offline_size, localNumber(lang.approximatePackMegabytes))

@Composable
internal fun OfflineHome(lang: LanguageSpec, packs: OfflinePacks) {
    val pack = packs[lang]
    if (pack.adopting || !pack.busy && (pack.ready || (!pack.loaded && pack.failure == null))) return
    Column(Modifier.padding(top = 16.dp)) {
        if (pack.busy) PackProgressLine(pack) { packs.cancel(lang) }
        else {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                val failure = pack.failure
                Text(
                    stringResource(
                        if (pack.bilingualReady) R.string.offline_definitions_missing else R.string.offline_internet_only,
                        languageName(lang.code),
                    ),
                    Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FilledTonalButton(
                    onClick = { packs.download(lang) },
                    modifier = Modifier.weight(.72f, fill = false).heightIn(min = 48.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Text(if (failure == null) stringResource(R.string.offline_download_size, packSize(lang))
                        else stringResource(R.string.retry), textAlign = TextAlign.Center, fontSize = 15.sp)
                }
            }
            pack.failure?.let {
                Text(stringResource(it), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun PackProgressLine(pack: PackStatus, onCancel: () -> Unit) {
    Row(
        Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val progress = pack.progress
        if (pack.queued) Text(stringResource(R.string.offline_queued), Modifier.weight(1f))
        else {
            PackProgressBar(progress, Modifier.weight(1f))
            if (progress != null) Text(localPercent(progress), style = MaterialTheme.typography.bodyMedium)
        }
        TextButton(onClick = onCancel, modifier = Modifier.heightIn(min = 48.dp)) {
            Text(stringResource(R.string.cancel))
        }
    }
}

@Composable
private fun CompactPackProgress(pack: PackStatus, modifier: Modifier, onCancel: () -> Unit) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val progress = pack.progress
            if (pack.queued) Text(stringResource(R.string.offline_queued), style = MaterialTheme.typography.bodySmall)
            else {
                if (progress != null) Text(localPercent(progress), style = MaterialTheme.typography.bodySmall)
                PackProgressBar(progress, Modifier.fillMaxWidth())
            }
        }
        IconButton(onClick = onCancel, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Default.Close, stringResource(R.string.cancel), Modifier.size(18.dp))
        }
    }
}

@Composable
private fun PackProgressBar(progress: Float?, modifier: Modifier) {
    if (progress == null) LinearProgressIndicator(modifier.height(3.dp))
    else LinearProgressIndicator(progress = { progress }, modifier = modifier.height(3.dp))
}

@Composable
private fun localPercent(progress: Float): String =
    NumberFormat.getPercentInstance(LocalConfiguration.current.locales[0]).format(progress.toDouble())
