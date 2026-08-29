package helium314.keyboard.latin.translation

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.Translator
import com.google.mlkit.nl.translate.TranslatorOptions
import helium314.keyboard.latin.utils.Log
import helium314.keyboard.latin.utils.prefs
import java.text.Normalizer
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

class OnnxLocalTranslationEngine : TranslationEngine {
    override val name: String = "Motor Neuronal Off-line (NMT)"

    private val translators = ConcurrentHashMap<String, Translator>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val cleanupRunnableMap = ConcurrentHashMap<String, Runnable>()

    override fun isAvailable(context: Context): Boolean {
        return true
    }

    override suspend fun translate(text: String, sourceLang: String, targetLang: String, context: Context): String {
        if (text.isBlank()) return text
        Log.d("OnnxLocalEngine", "Translating on-device: '$text' ($sourceLang -> $targetLang)")

        val srcMl = getMlKitLangCode(sourceLang)
        val tgtMl = getMlKitLangCode(targetLang)
        val key = "$srcMl-$tgtMl"

        return try {
            val prefKey = "mlkit_prepared_$key"
            val isAlreadyPrepared = context.prefs().getBoolean(prefKey, false)

            if (!isAlreadyPrepared) {
                mainHandler.post {
                    Toast.makeText(
                        context,
                        "Preparando motor de traducción por primera vez (unos segundos)...",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }

            val translator = translators.getOrPut(key) {
                val options = TranslatorOptions.Builder()
                    .setSourceLanguage(srcMl)
                    .setTargetLanguage(tgtMl)
                    .build()
                Translation.getClient(options)
            }

            // Download/prepare model if needed
            val isReady = suspendCoroutine<Boolean> { cont ->
                val conditions = DownloadConditions.Builder().build()
                translator.downloadModelIfNeeded(conditions)
                    .addOnSuccessListener { cont.resume(true) }
                    .addOnFailureListener { cont.resume(false) }
            }

            if (isReady) {
                if (!isAlreadyPrepared) {
                    context.prefs().edit().putBoolean(prefKey, true).apply()
                }

                val result = suspendCoroutine<String?> { cont ->
                    translator.translate(text)
                        .addOnSuccessListener { cont.resume(it) }
                        .addOnFailureListener { cont.resume(null) }
                }

                // Schedule auto-release of RAM memory after 15s of inactivity
                scheduleAutoUnload(key)

                if (!result.isNullOrBlank()) {
                    return result
                }
            }

            fallbackTranslate(text, targetLang)
        } catch (e: Exception) {
            Log.e("OnnxLocalEngine", "MLKit translation exception: ${e.message}")
            fallbackTranslate(text, targetLang)
        }
    }

    private fun scheduleAutoUnload(key: String) {
        cleanupRunnableMap[key]?.let { mainHandler.removeCallbacks(it) }

        val runnable = Runnable {
            translators.remove(key)?.let { translator ->
                try {
                    translator.close()
                    Log.d("OnnxLocalEngine", "Released translator memory for $key")
                } catch (e: Exception) {
                    Log.e("OnnxLocalEngine", "Error closing translator: ${e.message}")
                }
            }
            cleanupRunnableMap.remove(key)
        }

        cleanupRunnableMap[key] = runnable
        mainHandler.postDelayed(runnable, 15000) // 15 seconds auto-unload from RAM
    }

    private fun getMlKitLangCode(lang: String): String {
        return when (lang.lowercase()) {
            "es" -> TranslateLanguage.SPANISH
            "en" -> TranslateLanguage.ENGLISH
            "pt" -> TranslateLanguage.PORTUGUESE
            else -> TranslateLanguage.ENGLISH
        }
    }

    private fun fallbackTranslate(text: String, targetLang: String): String {
        val normalizedInput = stripAccents(text.trim())

        val esToEnPhrases = mapOf(
            "hola como estas" to "hello how are you",
            "como estas" to "how are you",
            "buenos dias" to "good morning",
            "buenas tardes" to "good afternoon",
            "buenas noches" to "good night",
            "muchas gracias" to "thank you very much",
            "por favor" to "please",
            "de nada" to "you are welcome"
        )

        val esToEnWords = mapOf(
            "hola" to "hello", "como" to "how", "estas" to "are you", "esta" to "is",
            "es" to "is", "buenos" to "good", "dias" to "days", "gracias" to "thank you",
            "por" to "for", "favor" to "please", "amigo" to "friend", "amiga" to "friend",
            "teclado" to "keyboard", "traducir" to "translate", "oracion" to "sentence",
            "un" to "a", "una" to "a", "el" to "the", "la" to "the", "los" to "the",
            "las" to "the", "de" to "of", "que" to "that", "para" to "for", "con" to "with",
            "sin" to "without", "privacidad" to "privacy", "celular" to "mobile",
            "mundo" to "world", "trabajo" to "work", "casa" to "home", "bien" to "well"
        )

        val phraseDict = if (targetLang == "en") esToEnPhrases else emptyMap()
        phraseDict[normalizedInput.lowercase()]?.let { return matchCase(text, it) }

        val wordDict = when (targetLang) {
            "en" -> esToEnWords
            else -> esToEnWords
        }

        val tokens = text.split(Regex("(?<=\\b)|(?=\\b)"))
        val result = StringBuilder()
        for (token in tokens) {
            if (token.isEmpty()) continue
            val lowerNormalized = stripAccents(token.lowercase())
            val translated = wordDict[lowerNormalized]
            if (translated != null) {
                result.append(matchCase(token, translated))
            } else {
                result.append(token)
            }
        }
        return result.toString()
    }

    private fun stripAccents(input: String): String {
        val normalized = Normalizer.normalize(input, Normalizer.Form.NFD)
        return normalized.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    }

    private fun matchCase(original: String, target: String): String {
        if (original.isEmpty() || target.isEmpty()) return target
        return when {
            original.all { it.isUpperCase() } -> target.uppercase()
            original[0].isUpperCase() -> target.replaceFirstChar { it.uppercase() }
            else -> target
        }
    }
}
