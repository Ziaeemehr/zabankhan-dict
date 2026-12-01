package com.ziaee.zabankhan.dict

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import okio.Path.Companion.toPath

private val lightDictionaryColors = lightColorScheme(
    primary = Color(0xFF176B58),
    onPrimary = Color.White,
    secondaryContainer = Color(0xFFD8EEE5),
    onSecondaryContainer = Color(0xFF153C32),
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
    base.copy(
        headlineMedium = base.headlineMedium.copy(fontFamily = dictionaryFont),
        titleLarge = base.titleLarge.copy(fontFamily = dictionaryFont),
        titleMedium = base.titleMedium.copy(fontFamily = dictionaryFont),
        titleSmall = base.titleSmall.copy(fontFamily = dictionaryFont),
        bodyLarge = base.bodyLarge.copy(fontFamily = dictionaryFont),
        bodyMedium = base.bodyMedium.copy(fontFamily = dictionaryFont),
        bodySmall = base.bodySmall.copy(fontFamily = dictionaryFont),
        labelLarge = base.labelLarge.copy(fontFamily = dictionaryFont),
        labelMedium = base.labelMedium.copy(fontFamily = dictionaryFont),
        labelSmall = base.labelSmall.copy(fontFamily = dictionaryFont),
    )
}

class MainActivity : ComponentActivity() {
    private lateinit var speech: DictionarySpeech

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val dictionary = (application as? DictionaryApp)?.dictionary ?: error("DictionaryApp missing")
        speech = DictionarySpeech(this)
        val prefs = getSharedPreferences("settings", MODE_PRIVATE)
        val initial = intent.sharedText()
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkDictionaryColors else lightDictionaryColors, typography = dictionaryTypography) {
                DictionaryScreen(
                    dictionary = dictionary,
                    lang = Languages.FRENCH,
                    initialQuery = initial,
                    initialTarget = prefs.getString("target", Languages.PERSIAN.code) ?: Languages.PERSIAN.code,
                    onTargetChange = { prefs.edit().putString("target", it).apply() },
                    speak = speech::speak,
                )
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
