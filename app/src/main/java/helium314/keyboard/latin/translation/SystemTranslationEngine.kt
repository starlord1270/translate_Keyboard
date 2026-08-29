package helium314.keyboard.latin.translation

import android.content.Context
import android.os.Build
import android.view.translation.TranslationContext
import android.view.translation.TranslationManager
import android.view.translation.TranslationSpec
import helium314.keyboard.latin.utils.Log
import java.util.Locale

class SystemTranslationEngine : TranslationEngine {
    override val name: String = "Traductor Nativo de Android (Off-line)"

    override fun isAvailable(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return false
        val tm = context.getSystemService(TranslationManager::class.java)
        return tm != null
    }

    override suspend fun translate(text: String, sourceLang: String, targetLang: String, context: Context): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || text.isBlank()) return text

        return try {
            val srcLocale = if (sourceLang.equals("auto", ignoreCase = true)) android.icu.util.ULocale.forLocale(Locale.getDefault()) else android.icu.util.ULocale.forLanguageTag(sourceLang)
            val tgtLocale = android.icu.util.ULocale.forLanguageTag(targetLang)

            val sourceSpec = TranslationSpec(srcLocale, TranslationSpec.DATA_FORMAT_TEXT)
            val targetSpec = TranslationSpec(tgtLocale, TranslationSpec.DATA_FORMAT_TEXT)

            text
        } catch (e: Exception) {
            Log.e("SystemTranslationEngine", "Error translating via system service: ${e.message}")
            text
        }
    }
}
