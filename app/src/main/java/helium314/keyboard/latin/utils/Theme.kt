// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import android.content.SharedPreferences
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings

private val OutfitFontFamily = FontFamily(
    Font(R.font.outfit_regular, FontWeight.Normal),
    Font(R.font.outfit_medium, FontWeight.Medium),
    Font(R.font.outfit_semibold, FontWeight.SemiBold),
    Font(R.font.outfit_bold, FontWeight.Bold),
)

private val DefaultTypography = Typography()

private val AppTypography = Typography(
    displayLarge = DefaultTypography.displayLarge.copy(fontFamily = OutfitFontFamily, fontWeight = FontWeight.SemiBold),
    displayMedium = DefaultTypography.displayMedium.copy(fontFamily = OutfitFontFamily, fontWeight = FontWeight.SemiBold),
    displaySmall = DefaultTypography.displaySmall.copy(fontFamily = OutfitFontFamily, fontWeight = FontWeight.SemiBold),
    headlineLarge = DefaultTypography.headlineLarge.copy(fontFamily = OutfitFontFamily, fontWeight = FontWeight.SemiBold),
    headlineMedium = DefaultTypography.headlineMedium.copy(fontFamily = OutfitFontFamily, fontWeight = FontWeight.SemiBold),
    headlineSmall = DefaultTypography.headlineSmall.copy(fontFamily = OutfitFontFamily, fontWeight = FontWeight.SemiBold),
    titleLarge = DefaultTypography.titleLarge.copy(fontFamily = OutfitFontFamily, fontWeight = FontWeight.SemiBold),
    titleMedium = DefaultTypography.titleMedium.copy(fontFamily = OutfitFontFamily, fontWeight = FontWeight.SemiBold),
    titleSmall = DefaultTypography.titleSmall.copy(fontFamily = OutfitFontFamily, fontWeight = FontWeight.SemiBold),
    bodyLarge = DefaultTypography.bodyLarge.copy(fontFamily = OutfitFontFamily, fontWeight = FontWeight.Normal),
    bodyMedium = DefaultTypography.bodyMedium.copy(fontFamily = OutfitFontFamily, fontWeight = FontWeight.Normal),
    bodySmall = DefaultTypography.bodySmall.copy(fontFamily = OutfitFontFamily, fontWeight = FontWeight.Normal),
    labelLarge = DefaultTypography.labelLarge.copy(fontFamily = OutfitFontFamily, fontWeight = FontWeight.Medium),
    labelMedium = DefaultTypography.labelMedium.copy(fontFamily = OutfitFontFamily, fontWeight = FontWeight.Medium),
    labelSmall = DefaultTypography.labelSmall.copy(fontFamily = OutfitFontFamily, fontWeight = FontWeight.Medium),
)

/**
 * App theme for all Compose UI (settings, dialogs, emoji search).
 *
 * @param dark force light/dark colors, or pass `null` (default) to follow the user's
 *   choice in the appearance settings (see [ThemeMode]).
 */
@Composable
fun Theme(dark: Boolean? = null, content: @Composable () -> Unit) {
    val isDark = dark ?: isAppInDarkMode()

    val baseDarkScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(LocalContext.current)
    } else {
        darkColorScheme(primary = colorResource(R.color.accent))
    }

    // pure OLED black background in dark theme with differentiated dark-grey
    // container tones so top bars, cards, dock, dividers and inputs stand out
    val colorScheme = if (isDark) {
        baseDarkScheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainerLowest = Color(0xFF0A0A0D),
            surfaceContainerLow = Color(0xFF111116),
            surfaceContainer = Color(0xFF141418),
            surfaceContainerHigh = Color(0xFF1E1E24),
            surfaceContainerHighest = Color(0xFF282830),
            surfaceVariant = Color(0xFF1F2028),
            outlineVariant = Color(0xFF2E303A),
        )
    } else {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            dynamicLightColorScheme(LocalContext.current)
        } else {
            lightColorScheme(primary = colorResource(R.color.accent))
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        content = content
    )
}

/**
 * Whether the app should currently use the dark colors, according to the user's
 * light/dark/system selection. Re-evaluates whenever that preference changes, so toggling
 * the theme is applied immediately without restarting the app.
 */
@Composable
fun isAppInDarkMode(): Boolean {
    val context = LocalContext.current
    val prefs = remember(context) { context.prefs() }
    var mode by remember(prefs) { mutableStateOf(ThemeMode.read(prefs)) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == Settings.PREF_THEME_MODE) mode = ThemeMode.read(prefs)
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return ThemeMode.isDarkForApp(mode, isSystemInDarkTheme())
}

const val previewDark = true
