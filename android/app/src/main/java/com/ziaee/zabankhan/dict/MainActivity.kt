package com.ziaee.zabankhan.dict

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import androidx.compose.material3.Typography
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import okio.Path.Companion.toPath

private val lightDictionaryColors = lightColorScheme(
    primary = Color(0xFF176B58),
    onPrimary = Color.White,
    secondaryContainer = Color(0xFFD8EEE5),
    onSecondaryContainer = Color(0xFF153C32),
    onBackground = Color(0xFF182420),
    onSurface = Color(0xFF182420),
    onSurfaceVariant = Color(0xFF44544D),
    surfaceContainer = Color(0xFFF0EEE7),
    background = Color(0xFFFCFAF5),
    surface = Color(0xFFFCFAF5),
    surfaceContainerLow = Color(0xFFF7F5EF),
    outlineVariant = Color(0xFFD9DDD6),
)

private val darkDictionaryColors = darkColorScheme(
    primary = Color(0xFF91D8BF),
    onPrimary = Color(0xFF00382D),
    secondaryContainer = Color(0xFF234A3E),
    onSecondaryContainer = Color(0xFFD0EEE2),
    onBackground = Color(0xFFE0EAE5),
    onSurface = Color(0xFFE0EAE5),
    onSurfaceVariant = Color(0xFFB7C7BF),
    surfaceContainer = Color(0xFF242E29),
    background = Color(0xFF151B18),
    surface = Color(0xFF151B18),
    surfaceContainerLow = Color(0xFF1C2420),
    outlineVariant = Color(0xFF3D4D45),
)

private val dictionaryFont = FontFamily(
    Font(R.font.vazirmatn_regular),
    Font(R.font.vazirmatn_semibold, FontWeight.SemiBold),
)
private val dictionaryTypography = Typography().let { base ->
    // Chrome follows the UI locale. Text can set its own direction for dictionary content.
    fun TextStyle.persian() = copy(fontFamily = dictionaryFont, textDirection = TextDirection.Content)
    base.copy(
        headlineMedium = base.headlineMedium.persian(),
        titleLarge = base.titleLarge.persian(),
        titleMedium = base.titleMedium.persian(),
        titleSmall = base.titleSmall.persian(),
        bodyLarge = base.bodyLarge.persian(),
        bodyMedium = base.bodyMedium.persian(),
        bodySmall = base.bodySmall.persian(),
        labelLarge = base.labelLarge.persian(),
        labelMedium = base.labelMedium.persian(),
        labelSmall = base.labelSmall.persian(),
    )
}

class MainActivity : ComponentActivity() {
    private lateinit var speech: DictionarySpeech

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dictionary = (application as? DictionaryApp)?.dictionary ?: error("DictionaryApp missing")
        speech = DictionarySpeech(this)
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val initial = intent.sharedText()
        val savedTarget = prefs.getString("target", null)
        val initialTarget = MeaningTarget.fromPreference(savedTarget)
        if (savedTarget != null && savedTarget != initialTarget.storedValue) {
            prefs.edit().putString("target", initialTarget.storedValue).apply()
        }
        setContent {
            var target by remember { mutableStateOf(initialTarget) }
            var lang by remember { mutableStateOf(Languages.byCode(prefs.getString("language", null))) }
            var initialQuery by rememberSaveable { mutableStateOf(initial) }
            var appearance by remember { mutableStateOf(Appearance.read(prefs)) }
            val scope = rememberCoroutineScope()
            val packs = remember { OfflinePacks(dictionary, scope) }
            val sections = remember { EntrySections(prefs) }
            LaunchedEffect(packs) { packs.loadStatuses() }
            LaunchedEffect(lang) { packs.adopt(lang) }
            val systemDark = isSystemInDarkTheme()
            val dark = when (appearance.theme) {
                AppearanceTheme.SYSTEM -> systemDark
                AppearanceTheme.LIGHT -> false
                AppearanceTheme.DARK -> true
            }
            val baseColors = if (dark) darkDictionaryColors else lightDictionaryColors
            SideEffect {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(0, 0) { dark },
                    navigationBarStyle = SystemBarStyle.auto(0xE6FFFFFF.toInt(), 0x801B1B1B.toInt()) { dark },
                )
            }
            MaterialTheme(colorScheme = appearance.paper.colors(baseColors, dark), typography = dictionaryTypography) {
                key(lang.code) {
                    DictionaryScreen(
                        dictionary = dictionary,
                        packs = packs,
                        sections = sections,
                        lang = lang,
                        onLanguageChange = {
                            speech.stop()
                            initialQuery = ""
                            prefs.edit().putString("language", it.code).apply()
                            lang = it
                        },
                        initialQuery = initialQuery,
                        target = target.resolve(lang),
                        onTargetChange = {
                            target = MeaningTarget.fromPreference(it)
                            prefs.edit().putString("target", target.storedValue).apply()
                        },
                        speak = { speech.speak(it, lang) },
                        appearance = appearance,
                        onAppearanceChange = {
                            appearance = it
                            it.save(prefs)
                        },
                    )
                }
            }
        }
    }

    override fun onStop() {
        speech.stop()
        super.onStop()
    }

    override fun onDestroy() {
        speech.close()
        super.onDestroy()
    }
}

/** Text selected in another app ("Zabankhan Dictionary" in the selection menu) or shared to it. */
private fun Intent.sharedText(): String =
    (getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT) ?: getCharSequenceExtra(Intent.EXTRA_TEXT))?.toString()?.trim().orEmpty()

class DictionaryApp : android.app.Application() {
    val dictionary: OwnDictionary by lazy {
        OwnDictionary(
            http = HttpClient(OkHttp) {
                install(HttpTimeout) {
                    connectTimeoutMillis = 3_000
                    requestTimeoutMillis = 15_000
                    socketTimeoutMillis = 10_000
                }
            },
            root = "${filesDir.absolutePath}/own-dictionary".toPath(),
            readAsset = { path -> assets.open(path).use { it.readBytes().decodeToString() } },
            readPeer = DictionaryShareProvider::readPeer,
        )
    }
}
