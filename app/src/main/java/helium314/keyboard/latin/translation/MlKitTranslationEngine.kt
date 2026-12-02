// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.translation

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.android.gms.tasks.Task
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.Log
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.coroutines.resume

/**
 * Offline translation with the ML Kit on-device translation models.
 *
 * The models are downloaded once (that is the only moment this app needs a network
 * connection) and are then used completely offline. Models are kept in RAM while the
 * keyboard is in use and released again after [MODEL_KEEP_ALIVE_MS] of inactivity to
 * avoid holding ~30 MB per language pair on low end devices.
 */
class MlKitTranslationEngine : TranslationEngine {
    override val nameRes: Int = R.string.translation_engine_mlkit

    private val translators = ConcurrentHashMap<String, Translator>()

    override fun isAvailable(context: Context): Boolean = true

    override suspend fun translate(text: String, sourceLang: String, targetLang: String, context: Context): String? {
        if (text.isBlank()) return text
        val source = TranslateLanguages.toMlKitCode(sourceLang) ?: return null
        val target = TranslateLanguages.toMlKitCode(targetLang) ?: return null
        if (source == target) return null
        val key = "$source-$target"

        val translator = translators.getOrPut(key) {
            Translation.getClient(
                TranslatorOptions.Builder()
                    .setSourceLanguage(source)
                    .setTargetLanguage(target)
                    .build()
            )
        }

        return try {
            val modelReady = translator
                .downloadModelIfNeeded(DownloadConditions.Builder().build())
                .awaitCompletion { Log.w(TAG, "translation model $key not available: ${it.message}") }
            if (!modelReady) {
                releaseTranslator(key)
                return null
            }
            scheduleAutoUnload(key)
            translator.translate(text).awaitValue {
                Log.e(TAG, "translation failed for $key: ${it.message}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "translation exception: ${e.message}")
            null
        }
    }

    suspend fun getDownloadedLanguageCodes(): Set<String> {
        val models = runCatching {
            RemoteModelManager.getInstance()
                .getDownloadedModels(TranslateRemoteModel::class.java)
                .awaitValue { Log.w(TAG, "failed to list downloaded models: ${it.message}") }
        }.getOrNull() ?: return emptySet()
        return models.mapTo(mutableSetOf()) { it.language }
    }

    suspend fun downloadLanguageModels(
        languages: List<String>,
        onProgress: (completedCount: Int, totalCount: Int, currentLanguage: String?, failedLanguage: String?) -> Unit = { _, _, _, _ -> },
    ): Boolean {
        val manager = RemoteModelManager.getInstance()
        val conditions = DownloadConditions.Builder().build()
        val total = languages.size
        if (total == 0) {
            onProgress(0, 0, null, null)
            return true
        }
        var completed = 0
        for (lang in languages) {
            currentCoroutineContext().ensureActive()
            onProgress(completed, total, lang, null)
            val mlKitCode = TranslateLanguages.toMlKitCode(lang)
            if (mlKitCode == null) {
                completed++
                continue
            }
            val model = TranslateRemoteModel.Builder(mlKitCode).build()
            val ok = manager.download(model, conditions).awaitCompletion {
                Log.w(TAG, "failed to download model $mlKitCode: ${it.message}")
            }
            if (!ok) {
                onProgress(completed, total, null, lang)
                return false
            }
            completed++
            onProgress(completed, total, null, null)
        }
        return true
    }

    private suspend fun Task<*>.awaitCompletion(onError: (Exception) -> Unit): Boolean =
        suspendCancellableCoroutine { cont ->
            val finished = AtomicBoolean(false)
            addOnSuccessListener {
                if (finished.compareAndSet(false, true) && cont.isActive) cont.resume(true)
            }
            addOnFailureListener { e ->
                if (finished.compareAndSet(false, true) && cont.isActive) {
                    onError(e)
                    cont.resume(false)
                }
            }
            addOnCanceledListener {
                if (finished.compareAndSet(false, true) && cont.isActive) cont.resume(false)
            }
        }

    private suspend fun <T : Any> Task<T>.awaitValue(onError: (Exception) -> Unit): T? =
        suspendCancellableCoroutine { cont ->
            val finished = AtomicBoolean(false)
            addOnSuccessListener { result ->
                if (finished.compareAndSet(false, true) && cont.isActive) cont.resume(result)
            }
            addOnFailureListener { e ->
                if (finished.compareAndSet(false, true) && cont.isActive) {
                    onError(e)
                    cont.resume(null)
                }
            }
            addOnCanceledListener {
                if (finished.compareAndSet(false, true) && cont.isActive) cont.resume(null)
            }
        }

    private fun releaseTranslator(key: String) {
        translators.remove(key)?.let {
            runCatching { it.close() }
            modelUnloadTasks.remove(key)?.let { task -> modelHandler.removeCallbacks(task) }
        }
    }

    /** Releases the model from RAM some time after the last use. */
    private fun scheduleAutoUnload(key: String) {
        modelUnloadTasks[key]?.let { modelHandler.removeCallbacks(it) }
        val task = Runnable { releaseTranslator(key) }
        modelUnloadTasks[key] = task
        modelHandler.postDelayed(task, MODEL_KEEP_ALIVE_MS)
    }

    private val modelHandler = Handler(Looper.getMainLooper())
    private val modelUnloadTasks = ConcurrentHashMap<String, Runnable>()

    private companion object {
        const val TAG = "MlKitTranslationEngine"
        const val MODEL_KEEP_ALIVE_MS = 60_000L
    }
}

/** Maps between the language codes used by this app and the ML Kit ones. */
object TranslateLanguages {
    const val SPANISH = "es"
    const val ENGLISH = "en"
    const val PORTUGUESE = "pt"

    /** Languages the translation feature offers, in the order they are cycled through. */
    val supported = listOf(SPANISH, ENGLISH, PORTUGUESE)

    fun toMlKitCode(language: String): String? = when (language.lowercase()) {
        SPANISH -> TranslateLanguage.SPANISH
        ENGLISH -> TranslateLanguage.ENGLISH
        PORTUGUESE -> TranslateLanguage.PORTUGUESE
        else -> null
    }

    fun isSupported(language: String) = toMlKitCode(language) != null
}
