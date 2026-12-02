// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.translation

import android.content.Context
import androidx.annotation.StringRes

/**
 * A translation backend.
 *
 * Implementations must never throw for "not possible": they return `null` instead,
 * so that [TranslationManager] can fall back to another engine and the UI can show
 * an honest message instead of silently doing nothing.
 */
interface TranslationEngine {
    /** label shown in the translation settings */
    @get:StringRes
    val nameRes: Int

    /** whether this engine can be used at all on this device / Android version */
    fun isAvailable(context: Context): Boolean

    /**
     * @return the translated text, or `null` if this engine could not translate
     *   (model not available, no service installed, ...)
     */
    suspend fun translate(text: String, sourceLang: String, targetLang: String, context: Context): String?
}
