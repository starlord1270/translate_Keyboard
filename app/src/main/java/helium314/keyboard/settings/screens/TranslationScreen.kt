package helium314.keyboard.settings.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import helium314.keyboard.latin.R
import helium314.keyboard.latin.translation.TranslationManager
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.settings.preferences.Preference

@Composable
fun TranslationScreen(
    onClickBack: () -> Unit,
) {
    val context = LocalContext.current
    val manager = remember { TranslationManager.getInstance(context) }
    var targetLang by remember { mutableStateOf(manager.targetLanguage) }

    SearchSettingsScreen(
        onClickBack = onClickBack,
        title = "Traducción Off-line",
        settings = emptyList(),
    ) {
        Scaffold(contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)) { innerPadding ->
            Column(
                Modifier
                    .verticalScroll(rememberScrollState())
                    .then(Modifier.padding(innerPadding))
            ) {
                Preference(
                    name = "Idioma de Destino",
                    description = when (targetLang) {
                        "es" -> "Español"
                        "en" -> "Inglés"
                        "pt" -> "Portugués"
                        else -> targetLang
                    },
                    icon = R.drawable.ic_translate,
                    onClick = {
                        targetLang = manager.cycleTargetLanguage()
                    }
                )
                Preference(
                    name = "Motor de Traducción Activo",
                    description = manager.activeEngine.name,
                    icon = R.drawable.ic_settings_preferences,
                    onClick = {}
                )
                Preference(
                    name = "Privacidad Estricta",
                    description = "Sin acceso a internet. Traducción 100% interna en el dispositivo.",
                    icon = R.drawable.ic_settings_advanced,
                    onClick = {}
                )
            }
        }
    }
}
