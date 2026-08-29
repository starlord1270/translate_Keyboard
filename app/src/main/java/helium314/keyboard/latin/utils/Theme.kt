// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import helium314.keyboard.latin.R

@Composable
fun Theme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val outfitFamily = FontFamily(Font(R.font.outfit))
    val material3 = Typography()
    
    val baseDarkScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(LocalContext.current)
    } else {
        darkColorScheme(primary = colorResource(R.color.accent))
    }

    // Force Pure OLED Black (#000000) for all backgrounds and surfaces in dark theme
    val colorScheme = if (dark) {
        baseDarkScheme.copy(
            background = Color.Black,
            surface = Color.Black,
            surfaceContainer = Color.Black,
            surfaceContainerHigh = Color.Black,
            surfaceContainerHighest = Color.Black,
            surfaceContainerLow = Color.Black,
            surfaceContainerLowest = Color.Black,
            surfaceVariant = Color.Black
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
        typography = Typography(
            bodyLarge = material3.bodyLarge.copy(fontFamily = outfitFamily),
            bodyMedium = material3.bodyMedium.copy(fontFamily = outfitFamily),
            titleLarge = material3.titleLarge.copy(fontWeight = FontWeight.Bold, fontFamily = outfitFamily),
            titleMedium = material3.titleMedium.copy(fontWeight = FontWeight.Bold, fontFamily = outfitFamily),
            titleSmall = material3.titleSmall.copy(fontWeight = FontWeight.Bold, fontFamily = outfitFamily)
        ),
        content = content
    )
}

const val previewDark = true
