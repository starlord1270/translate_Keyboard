package helium314.keyboard.latin.translation

import android.content.Context

interface TranslationEngine {
    val name: String
    fun isAvailable(context: Context): Boolean
    suspend fun translate(text: String, sourceLang: String, targetLang: String, context: Context): String
}
