package com.ziaee.zabankhan.dict

import android.content.SharedPreferences
import androidx.annotation.StringRes
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

internal enum class AppearanceTheme(@StringRes val label: Int) {
    SYSTEM(R.string.appearance_system),
    LIGHT(R.string.appearance_light),
    DARK(R.string.appearance_dark),
}

internal enum class PaperColor(@StringRes val label: Int) {
    DEFAULT(R.string.appearance_default),
    WARM(R.string.appearance_warm),
    COOL(R.string.appearance_cool);

    fun colors(base: ColorScheme, dark: Boolean): ColorScheme {
        if (this == DEFAULT) return base
        val (background, card, inset) = when (this) {
            WARM -> if (dark) {
                Triple(Color(0xFF221B16), Color(0xFF2C241C), Color(0xFF352B21))
            } else {
                Triple(Color(0xFFFFF1DC), Color(0xFFFFF8EE), Color(0xFFF7E9D3))
            }
            COOL -> if (dark) {
                Triple(Color(0xFF151E2A), Color(0xFF1E2938), Color(0xFF263447))
            } else {
                Triple(Color(0xFFEFF5FD), Color(0xFFF8FBFF), Color(0xFFE5EEF9))
            }
            DEFAULT -> return base
        }
        return base.copy(
            background = background,
            surface = background,
            surfaceContainerLow = card,
            surfaceContainer = inset,
        )
    }
}

internal data class Appearance(
    val theme: AppearanceTheme = AppearanceTheme.SYSTEM,
    val paper: PaperColor = PaperColor.DEFAULT,
    val textSize: Int = 100,
) {
    fun save(prefs: SharedPreferences) {
        prefs.edit()
            .putString("appearance_theme", theme.name)
            .putString("appearance_paper", paper.name)
            .putInt("appearance_text_size", textSize)
            .apply()
    }

    companion object {
        val textSizes = 90..140 step 10

        fun read(prefs: SharedPreferences): Appearance {
            val theme = prefs.getString("appearance_theme", null)
            val paper = prefs.getString("appearance_paper", null)
            val textSize = prefs.getInt("appearance_text_size", 100)
            return Appearance(
                theme = AppearanceTheme.entries.firstOrNull { it.name == theme } ?: AppearanceTheme.SYSTEM,
                paper = PaperColor.entries.firstOrNull { it.name == paper } ?: PaperColor.DEFAULT,
                textSize = textSize.takeIf { it in textSizes } ?: 100,
            )
        }
    }
}

internal fun Typography.readingTypography(percent: Int): Typography {
    val scale = percent / 100f
    fun TextStyle.scaled() = copy(fontSize = fontSize * scale, lineHeight = lineHeight * scale)
    return copy(
        headlineMedium = headlineMedium.scaled(),
        titleMedium = titleMedium.scaled(),
        titleSmall = titleSmall.scaled(),
        bodyLarge = bodyLarge.copy(lineHeight = 30.sp).scaled(),
        bodyMedium = bodyMedium.scaled(),
        bodySmall = bodySmall.copy(lineHeight = 24.sp).scaled(),
        labelLarge = labelLarge.scaled(),
        labelMedium = labelMedium.scaled(),
        labelSmall = labelSmall.scaled(),
    )
}
