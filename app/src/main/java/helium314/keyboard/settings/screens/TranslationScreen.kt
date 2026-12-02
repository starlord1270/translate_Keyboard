// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.translation.TranslateLanguages
import helium314.keyboard.latin.translation.TranslationManager
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.previewDark
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.settings.Setting
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.SettingsWithoutKey
import helium314.keyboard.settings.initPreview
import helium314.keyboard.settings.preferences.InfoRow
import helium314.keyboard.settings.preferences.ListPreference
import helium314.keyboard.settings.preferences.Preference
import helium314.keyboard.settings.preferences.SwitchPreference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

internal val TRANSLATION_PENDING_DOT_COLOR = Color(0xFF2196F3)

@Composable
internal fun rememberTranslationSettingItems(): List<Any?> = listOf(
    R.string.settings_category_input,
    Settings.PREF_TRANSLATION_SOURCE_LANGUAGE,
    Settings.PREF_TRANSLATION_TARGET_LANGUAGE,
    Settings.PREF_TRANSLATION_USE_SYSTEM_ENGINE,
    R.string.settings_category_miscellaneous,
    SettingsWithoutKey.TRANSLATION_ENGINE,
    SettingsWithoutKey.TRANSLATION_HOW_IT_WORKS,
    SettingsWithoutKey.TRANSLATION_TOOLBAR_HINT,
)

@Composable
fun TranslationScreen(
    onClickBack: () -> Unit,
) {
    SearchSettingsScreen(
        onClickBack = onClickBack,
        title = stringResource(R.string.settings_screen_translation),
        settings = rememberTranslationSettingItems()
    )
}

private fun languageItems(context: Context): List<Pair<String, String>> {
    val manager = TranslationManager.getInstance(context)
    return TranslateLanguages.supported.map { manager.getLanguageDisplayName(it) to it }
}

fun createTranslationSettings(context: Context) = listOf(
    Setting(
        context,
        Settings.PREF_TRANSLATION_SOURCE_LANGUAGE,
        R.string.translation_source_language_title
    ) { setting ->
        val ctx = LocalContext.current
        val manager = remember(ctx) { TranslationManager.getInstance(ctx) }
        val prefVersion = (ctx.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()?.value
        var lastSource by remember { mutableStateOf(manager.sourceLanguage) }
        LaunchedEffect(prefVersion) {
            lastSource = manager.sourceLanguage
        }
        ListPreference(setting, languageItems(ctx), TranslateLanguages.SPANISH) { newSource ->
            if (newSource == manager.targetLanguage) {
                val swapTo = if (lastSource != newSource) lastSource else TranslateLanguages.supported.first { it != newSource }
                manager.targetLanguage = swapTo
            }
            lastSource = newSource
        }
    },
    Setting(
        context,
        Settings.PREF_TRANSLATION_TARGET_LANGUAGE,
        R.string.translation_target_language_title
    ) { setting ->
        val ctx = LocalContext.current
        val manager = remember(ctx) { TranslationManager.getInstance(ctx) }
        val prefVersion = (ctx.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()?.value
        var lastTarget by remember { mutableStateOf(manager.targetLanguage) }
        LaunchedEffect(prefVersion) {
            lastTarget = manager.targetLanguage
        }
        ListPreference(setting, languageItems(ctx), TranslateLanguages.ENGLISH) { newTarget ->
            if (newTarget == manager.sourceLanguage) {
                val swapTo = if (lastTarget != newTarget) lastTarget else TranslateLanguages.supported.first { it != newTarget }
                manager.sourceLanguage = swapTo
            }
            lastTarget = newTarget
        }
    },
    Setting(
        context,
        Settings.PREF_TRANSLATION_USE_SYSTEM_ENGINE,
        R.string.translation_prefer_system_engine,
        R.string.translation_prefer_system_engine_summary
    ) { setting ->
        val manager = TranslationManager.getInstance(LocalContext.current)
        if (manager.systemEngineAvailable)
            SwitchPreference(setting, false)
        else
            InfoRow(
                title = setting.title,
                description = stringResource(R.string.translation_engine_unavailable),
            )
    },
    Setting(context, SettingsWithoutKey.TRANSLATION_ENGINE, R.string.translation_engine_title) { setting ->
        val ctx = LocalContext.current
        val manager = remember(ctx) { TranslationManager.getInstance(ctx) }
        val scope = rememberCoroutineScope()
        val downloaded by manager.downloadedLanguagesFlow.collectAsState()
        var showDownloadModal by remember { mutableStateOf(false) }
        var isDownloading by remember { mutableStateOf(false) }
        var completedCount by remember { mutableIntStateOf(0) }
        var totalCount by remember { mutableIntStateOf(0) }
        var currentLanguage by remember { mutableStateOf<String?>(null) }
        var failedLanguage by remember { mutableStateOf<String?>(null) }
        var downloadJob by remember { mutableStateOf<Job?>(null) }

        LaunchedEffect(manager) {
            if (downloaded == null) manager.refreshDownloadedLanguages()
        }

        val engineName = stringResource(manager.activeEngine.nameRes)
        val missing = downloaded?.let { ready -> TranslateLanguages.supported.filter { it !in ready } }.orEmpty()

        fun startDownload() {
            val targets = missing.ifEmpty { TranslateLanguages.supported }
            completedCount = 0
            totalCount = targets.size
            currentLanguage = targets.firstOrNull()
            failedLanguage = null
            isDownloading = true
            showDownloadModal = true
            downloadJob?.cancel()
            downloadJob = scope.launch {
                try {
                    val ok = manager.downloadModels(targets) { done, total, current, failed ->
                        completedCount = done
                        totalCount = total
                        currentLanguage = current
                        failedLanguage = failed
                    }
                    isDownloading = false
                    if (ok) {
                        Toast.makeText(ctx, R.string.translation_models_downloaded, Toast.LENGTH_SHORT).show()
                    }
                } catch (_: CancellationException) {
                    isDownloading = false
                }
            }
        }

        when {
            downloaded == null -> {
                InfoRow(title = setting.title, description = engineName)
            }
            missing.isEmpty() && !showDownloadModal -> {
                InfoRow(
                    title = setting.title,
                    description = "$engineName\n" + stringResource(
                        R.string.translation_models_ready,
                        TranslateLanguages.supported.joinToString(", ") { manager.getLanguageDisplayName(it) }
                    )
                )
            }
            else -> {
                val buttonPercent = if (totalCount > 0) (completedCount * 100) / totalCount else 0
                val missingNames = missing.joinToString(", ") { manager.getLanguageDisplayName(it) }
                Preference(
                    name = setting.title,
                    description = if (missing.isEmpty()) engineName
                    else stringResource(R.string.translation_models_missing, missingNames),
                    onClick = { if (isDownloading) showDownloadModal = true else startDownload() }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (missing.isNotEmpty()) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(TRANSLATION_PENDING_DOT_COLOR)
                            )
                        }
                        FilledTonalButton(
                            onClick = { if (isDownloading) showDownloadModal = true else startDownload() },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp)
                        ) {
                            Text(
                                text = if (isDownloading) "$buttonPercent%" else stringResource(R.string.translation_download_button),
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }

        if (showDownloadModal) {
            TranslationDownloadDialog(
                manager = manager,
                downloaded = downloaded.orEmpty(),
                isDownloading = isDownloading,
                completedCount = completedCount,
                totalCount = totalCount,
                currentLanguage = currentLanguage,
                failedLanguage = failedLanguage,
                onRetry = ::startDownload,
                onCancel = {
                    downloadJob?.cancel()
                    isDownloading = false
                    showDownloadModal = false
                },
                onDismiss = {
                    if (!isDownloading) showDownloadModal = false
                }
            )
        }
    },
    Setting(
        context,
        SettingsWithoutKey.TRANSLATION_HOW_IT_WORKS,
        R.string.translation_how_it_works_title,
        R.string.translation_how_it_works_summary
    ) { setting ->
        InfoRow(title = setting.title, description = setting.description.orEmpty())
    },
    Setting(
        context,
        SettingsWithoutKey.TRANSLATION_TOOLBAR_HINT,
        R.string.translation_toolbar_hint_title,
        R.string.translation_toolbar_hint_summary
    ) { setting ->
        InfoRow(title = setting.title, description = setting.description.orEmpty())
    },
)

@Composable
private fun TranslationDownloadDialog(
    manager: TranslationManager,
    downloaded: Set<String>,
    isDownloading: Boolean,
    completedCount: Int,
    totalCount: Int,
    currentLanguage: String?,
    failedLanguage: String?,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    val targetFraction = when {
        totalCount <= 0 -> 0f
        !isDownloading && failedLanguage == null && completedCount >= totalCount -> 1f
        else -> completedCount.toFloat() / totalCount.toFloat()
    }
    val animatedProgress by animateFloatAsState(
        targetValue = targetFraction.coerceIn(0f, 1f),
        animationSpec = tween(250),
        label = "translationModelProgress"
    )
    val displayPercent = (animatedProgress * 100).roundToInt()

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            dismissOnBackPress = !isDownloading,
            dismissOnClickOutside = !isDownloading,
        ),
        title = {
            Text(stringResource(R.string.translation_download_dialog_title))
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "$displayPercent%",
                    style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (failedLanguage != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )

                LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp))
                )

                val statusText = when {
                    failedLanguage != null -> stringResource(
                        R.string.translation_download_failed_lang,
                        manager.getLanguageDisplayName(failedLanguage)
                    )
                    !isDownloading && completedCount >= totalCount && totalCount > 0 ->
                        stringResource(R.string.translation_models_downloaded)
                    currentLanguage != null -> stringResource(
                        R.string.translation_download_step,
                        manager.getLanguageDisplayName(currentLanguage),
                        (completedCount + 1).coerceAtMost(totalCount),
                        totalCount
                    )
                    else -> stringResource(R.string.translation_download_preparing)
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (failedLanguage != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(2.dp))

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TranslateLanguages.supported.forEach { lang ->
                        val isReady = lang in downloaded
                        val isCurrent = isDownloading && lang == currentLanguage
                        val isFailed = lang == failedLanguage
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = manager.getLanguageDisplayName(lang),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when {
                                    isReady -> "✓"
                                    isFailed -> "✕"
                                    isCurrent -> "…"
                                    else -> "·"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = when {
                                    isReady -> MaterialTheme.colorScheme.primary
                                    isFailed -> MaterialTheme.colorScheme.error
                                    isCurrent -> TRANSLATION_PENDING_DOT_COLOR
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
            }
        },
        dismissButton = {
            if (isDownloading) {
                TextButton(onClick = onCancel) {
                    Text(stringResource(android.R.string.cancel))
                }
            } else if (failedLanguage != null) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.dialog_close))
                }
            }
        },
        confirmButton = {
            if (failedLanguage != null) {
                TextButton(onClick = onRetry) {
                    Text(stringResource(R.string.translation_download_retry))
                }
            } else if (!isDownloading) {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.dialog_close))
                }
            }
        }
    )
}

@Preview
@Composable
private fun PreviewScreen() {
    initPreview(LocalContext.current)
    Theme(previewDark) {
        TranslationScreen(onClickBack = {})
    }
}
