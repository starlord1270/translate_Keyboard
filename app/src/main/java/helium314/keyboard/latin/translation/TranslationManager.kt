// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.translation

import android.content.Context
import androidx.core.content.edit
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.latin.utils.prefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.cancellation.CancellationException

/**
 * Holds the translation configuration and runs the translation, trying the available
 * engines in order until one of them returns a result.
 */
class TranslationManager private constructor(private val context: Context) {

    private val prefs = context.prefs()

    private val systemEngine = SystemTranslationEngine()
    private val mlKitEngine = MlKitTranslationEngine()

    private val _downloadedLanguagesFlow = MutableStateFlow<Set<String>?>(null)
    val downloadedLanguagesFlow: StateFlow<Set<String>?> = _downloadedLanguagesFlow.asStateFlow()

    /** language the text is translated from; one of [TranslateLanguages.supported] */
    var sourceLanguage: String
        get() = prefs.getString(Settings.PREF_TRANSLATION_SOURCE_LANGUAGE, TranslateLanguages.SPANISH)
            ?.takeIf { TranslateLanguages.isSupported(it) } ?: TranslateLanguages.SPANISH
        set(value) {
            if (!TranslateLanguages.isSupported(value)) return
            val previous = sourceLanguage
            prefs.edit {
                putString(Settings.PREF_TRANSLATION_SOURCE_LANGUAGE, value)
                if (value == targetLanguage) {
                    val replacement = if (previous != value) previous else TranslateLanguages.supported.first { it != value }
                    putString(Settings.PREF_TRANSLATION_TARGET_LANGUAGE, replacement)
                }
            }
        }

    /** language the text is translated to; one of [TranslateLanguages.supported] */
    var targetLanguage: String
        get() = prefs.getString(Settings.PREF_TRANSLATION_TARGET_LANGUAGE, TranslateLanguages.ENGLISH)
            ?.takeIf { TranslateLanguages.isSupported(it) } ?: TranslateLanguages.ENGLISH
        set(value) {
            if (!TranslateLanguages.isSupported(value)) return
            val previous = targetLanguage
            prefs.edit {
                putString(Settings.PREF_TRANSLATION_TARGET_LANGUAGE, value)
                if (value == sourceLanguage) {
                    val replacement = if (previous != value) previous else TranslateLanguages.supported.first { it != value }
                    putString(Settings.PREF_TRANSLATION_SOURCE_LANGUAGE, replacement)
                }
            }
        }

    /** whether the Android 12+ system translation service may be used in addition to ML Kit */
    var useSystemEngine: Boolean
        get() = prefs.getBoolean(Settings.PREF_TRANSLATION_USE_SYSTEM_ENGINE, false)
        set(value) {
            prefs.edit { putBoolean(Settings.PREF_TRANSLATION_USE_SYSTEM_ENGINE, value) }
        }

    /** the engine that is tried first right now (shown in the settings) */
    val activeEngine: TranslationEngine
        get() = if (useSystemEngine && systemEngine.isAvailable(context)) systemEngine else mlKitEngine

    /** whether the Android 12+ system translation service is available on this device */
    val systemEngineAvailable: Boolean
        get() = systemEngine.isAvailable(context)

    /**
     * Translates [text] from [sourceLanguage] to [targetLanguage].
     * @return the translated text, or `null` if no engine was able to translate it
     */
    suspend fun translateText(text: String): String? = withContext(Dispatchers.Default) {
        if (text.isBlank()) return@withContext text
        val source = sourceLanguage
        val target = targetLanguage
        if (source == target) return@withContext null

        val engines = buildList {
            add(activeEngine)
            if (activeEngine !== mlKitEngine) add(mlKitEngine)
        }
        for (engine in engines) {
            val result = try {
                withTimeoutOrNull(TRANSLATION_TIMEOUT_MS) {
                    engine.translate(text, source, target, context)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "engine ${engine.nameRes} failed: ${e.message}")
                null
            }
            if (!result.isNullOrBlank()) {
                Log.i(TAG, "translated $source -> $target using engine ${engine.nameRes}")
                return@withContext result
            }
        }
        Log.w(TAG, "no engine was able to translate $source -> $target")
        null
    }

    /** Returns which of [TranslateLanguages.supported] currently have downloaded ML Kit models. */
    suspend fun getDownloadedMlKitLanguages(): Set<String> = withContext(Dispatchers.Default) {
        val codes = mlKitEngine.getDownloadedLanguageCodes()
        TranslateLanguages.supported.filter { TranslateLanguages.toMlKitCode(it) in codes }.toSet()
    }

    /** Refreshes and emits [downloadedLanguagesFlow]. */
    suspend fun refreshDownloadedLanguages(): Set<String> {
        val result = getDownloadedMlKitLanguages()
        _downloadedLanguagesFlow.value = result
        return result
    }

    /** Downloads the requested offline ML Kit models with per-language progress callbacks. */
    suspend fun downloadModels(
        languages: List<String> = TranslateLanguages.supported,
        onProgress: (completedCount: Int, totalCount: Int, currentLanguage: String?, failedLanguage: String?) -> Unit = { _, _, _, _ -> },
    ): Boolean = withContext(Dispatchers.Default) {
        try {
            mlKitEngine.downloadLanguageModels(languages, onProgress)
        } finally {
            _downloadedLanguagesFlow.value = getDownloadedMlKitLanguages()
        }
    }

    /** Downloads all supported offline ML Kit models so every translation pair works offline. */
    suspend fun downloadAllModels(): Boolean = downloadModels(TranslateLanguages.supported)

    /** Cycles through all useful directional pairs (including en -> es and pt -> es). */
    fun cycleTranslationPair(): Pair<String, String> {
        val current = sourceLanguage to targetLanguage
        val idx = CYCLE_PAIRS.indexOf(current)
        val next = CYCLE_PAIRS[(idx + 1) % CYCLE_PAIRS.size]
        prefs.edit {
            putString(Settings.PREF_TRANSLATION_SOURCE_LANGUAGE, next.first)
            putString(Settings.PREF_TRANSLATION_TARGET_LANGUAGE, next.second)
        }
        return next
    }

    /** Cycles the target language, skipping the current source language. */
    fun cycleTargetLanguage(): String = cycleTranslationPair().second

    /** Name of [language] in the language the app is currently displayed in. */
    fun getLanguageDisplayName(language: String): String {
        val locale = Locale.forLanguageTag(language)
        val displayLocale = context.resources.configuration.locales[0]
        return locale.getDisplayName(displayLocale).replaceFirstChar { it.titlecase(displayLocale) }
    }

    companion object {
        private const val TAG = "TranslationManager"
        private const val TRANSLATION_TIMEOUT_MS = 30_000L
        private val CYCLE_PAIRS = listOf(
            TranslateLanguages.SPANISH to TranslateLanguages.ENGLISH,
            TranslateLanguages.SPANISH to TranslateLanguages.PORTUGUESE,
            TranslateLanguages.ENGLISH to TranslateLanguages.SPANISH,
            TranslateLanguages.PORTUGUESE to TranslateLanguages.SPANISH,
        )
        @Volatile
        private var instance: TranslationManager? = null

        fun getInstance(context: Context): TranslationManager {
            return instance ?: synchronized(this) {
                instance ?: TranslationManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
