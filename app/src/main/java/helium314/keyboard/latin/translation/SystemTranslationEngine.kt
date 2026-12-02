// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.translation

import android.content.Context
import android.os.Build
import android.os.CancellationSignal
import android.view.translation.TranslationContext
import android.view.translation.TranslationManager
import android.view.translation.TranslationRequest
import android.view.translation.TranslationRequestValue
import android.view.translation.TranslationResponse
import android.view.translation.TranslationSpec
import android.view.translation.Translator
import android.icu.util.ULocale
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.Log
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * Translation using the on-device translation service of Android 12+.
 *
 * This only works if the device actually has a translation service (on most devices that is a
 * Google Play Services module which has to be downloaded). If it is not usable, [translate]
 * returns `null` and [TranslationManager] falls back to the bundled ML Kit engine.
 */
class SystemTranslationEngine : TranslationEngine {
    override val nameRes: Int = R.string.translation_engine_system

    override fun isAvailable(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        return context.getSystemService(TranslationManager::class.java) != null
    }

    override suspend fun translate(text: String, sourceLang: String, targetLang: String, context: Context): String? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || text.isBlank()) return null
        val translationManager = context.getSystemService(TranslationManager::class.java) ?: return null
        if (!TranslateLanguages.isSupported(sourceLang) || !TranslateLanguages.isSupported(targetLang)) return null
        if (sourceLang == targetLang) return null

        val sourceSpec = TranslationSpec(ULocale.forLanguageTag(sourceLang), TranslationSpec.DATA_FORMAT_TEXT)
        val targetSpec = TranslationSpec(ULocale.forLanguageTag(targetLang), TranslationSpec.DATA_FORMAT_TEXT)
        val translationContext = TranslationContext.Builder(sourceSpec, targetSpec).build()
        val executor = context.mainExecutor

        var translator: Translator? = null
        return try {
            translator = suspendCoroutine<Translator?> { cont ->
                translationManager.createOnDeviceTranslator(translationContext, executor) { cont.resume(it) }
            } ?: return null

            val request = TranslationRequest.Builder()
                .setFlags(TranslationRequest.FLAG_TRANSLATION_RESULT)
                .setTranslationRequestValues(listOf(TranslationRequestValue.forText(text)))
                .build()
            val response = suspendCoroutine<TranslationResponse?> { cont ->
                translator.translate(request, CancellationSignal(), executor) { cont.resume(it) }
            }
            val translated = response?.translationResponseValues?.get(0)?.text
            if (translated.isNullOrBlank() || translated.toString() == text) null else translated.toString()
        } catch (e: Exception) {
            Log.w(TAG, "system translation service not usable: ${e.message}")
            null
        } finally {
            runCatching { translator?.destroy() }
        }
    }

    private companion object {
        const val TAG = "SystemTranslationEngine"
    }
}
