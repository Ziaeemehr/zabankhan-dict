package com.ziaee.zabankhan.dict

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppearanceScreen(
    appearance: Appearance,
    onChange: (Appearance) -> Unit,
    onBack: () -> Unit,
) {
    val sizes = Appearance.textSizes
    var sliderIndex by remember(appearance.textSize) {
        mutableFloatStateOf(((appearance.textSize - sizes.first) / sizes.step).toFloat())
    }
    fun selectedSize() = sizes.first + sliderIndex.roundToInt() * sizes.step
    val previewSize = selectedSize()
    val reading = MaterialTheme.typography.readingTypography(previewSize)
    val sizeLabel = stringResource(R.string.appearance_text_size)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.appearance_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            Modifier.padding(padding).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            AppearanceSection(stringResource(R.string.appearance_preview)) {
                Text("apprendre", style = reading.headlineMedium.copy(textDirection = TextDirection.Ltr))
                Text(
                    "یاد گرفتن، آموختن",
                    Modifier.fillMaxWidth(),
                    style = reading.bodyLarge.copy(textDirection = TextDirection.Rtl, textAlign = TextAlign.Right),
                )
            }
            AppearanceSection(sizeLabel) {
                Text(stringResource(R.string.appearance_percent, previewSize))
                Slider(
                    value = sliderIndex,
                    onValueChange = { sliderIndex = it },
                    onValueChangeFinished = { onChange(appearance.copy(textSize = selectedSize())) },
                    valueRange = 0f..((sizes.last - sizes.first) / sizes.step).toFloat(),
                    steps = sizes.count() - 2,
                    modifier = Modifier.semantics { contentDescription = sizeLabel },
                )
            }
            AppearanceSection(stringResource(R.string.appearance_theme)) {
                Column(Modifier.selectableGroup()) {
                    AppearanceTheme.entries.forEach { theme ->
                        AppearanceOption(stringResource(theme.label), theme == appearance.theme) {
                            onChange(appearance.copy(theme = theme))
                        }
                    }
                }
            }
            AppearanceSection(stringResource(R.string.appearance_background)) {
                Column(Modifier.selectableGroup()) {
                    PaperColor.entries.forEach { paper ->
                        AppearanceOption(stringResource(paper.label), paper == appearance.paper) {
                            onChange(appearance.copy(paper = paper))
                        }
                    }
                }
            }
            OutlinedButton(
                onClick = { onChange(Appearance()) },
                enabled = appearance != Appearance(),
            ) {
                Text(stringResource(R.string.appearance_reset))
            }
            val context = LocalContext.current
            val version = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName }
            AppearanceSection(stringResource(R.string.about_title)) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.about_version, version.orEmpty()), style = MaterialTheme.typography.bodyMedium)
                Text(stringResource(R.string.source_credit), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun AppearanceSection(title: String, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            content()
        }
    }
}

@Composable
private fun AppearanceOption(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
