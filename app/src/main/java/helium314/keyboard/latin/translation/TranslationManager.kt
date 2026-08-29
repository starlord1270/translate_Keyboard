package helium314.keyboard.latin.translation

import android.content.Context
import android.os.Build
import helium314.keyboard.latin.utils.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class TranslationManager private constructor(private val context: Context) {

    var sourceLanguage: String = "es" // "es", "en", "pt", "auto"
    var targetLanguage: String = "en" // "en", "es", "pt"

    private val systemEngine = SystemTranslationEngine()
    private val localEngine = OnnxLocalTranslationEngine()

    val activeEngine: TranslationEngine
        get() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && systemEngine.isAvailable(context)) {
            systemEngine
        } else {
            localEngine
        }

    suspend fun translateText(text: String): String = withContext(Dispatchers.Default) {
        if (text.isBlank()) return@withContext text
        val engine = activeEngine
        Log.i(TAG, "Translating text using ${engine.name} [$sourceLanguage -> $targetLanguage]")
        try {
            engine.translate(text, sourceLanguage, targetLanguage, context)
        } catch (e: Exception) {
            Log.e(TAG, "Error in translation: ${e.message}")
            text
        }
    }

    /**
     * Alterna rápidamente entre los idiomas principales: Español (es), Inglés (en), Portugués (pt)
     */
    fun cycleTargetLanguage(): String {
        targetLanguage = when (targetLanguage) {
            "en" -> "es"
            "es" -> "pt"
            "pt" -> "en"
            else -> "en"
        }
        return targetLanguage
    }

    companion object {
        private const val TAG = "TranslationManager"
        
        @Volatile
        private var instance: TranslationManager? = null

        fun getInstance(context: Context): TranslationManager {
            return instance ?: synchronized(this) {
                instance ?: TranslationManager(context.applicationContext).also { instance = it }
            }
        }
    }
}
