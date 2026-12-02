// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.latin.utils

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings

/**
 * Single place that decides whether the app (settings UI + keyboard) should currently use
 * the light or the dark appearance.
 *
 * The user can pick one of three modes:
 *  - [SYSTEM]: follow the system. For the keyboard this additionally requires the
 *    "automatic day/night" setting, which is what that setting always meant.
 *  - [LIGHT] / [DARK]: force the appearance, regardless of the system setting.
 *
 * [toggle] is used by the light/dark quick toggle (settings UI and keyboard toolbar key).
 */
object ThemeMode {
    const val SYSTEM = "system"
    const val LIGHT = "light"
    const val DARK = "dark"

    val all = listOf(SYSTEM, LIGHT, DARK)

    fun read(prefs: SharedPreferences): String =
        prefs.getString(Settings.PREF_THEME_MODE, Defaults.PREF_THEME_MODE)
            ?.takeIf { it in all }
            ?: Defaults.PREF_THEME_MODE

    fun write(context: Context, mode: String) {
        context.prefs().edit { putString(Settings.PREF_THEME_MODE, mode) }
    }

    /** whether the keyboard should use its night colors right now */
    fun isDarkForKeyboard(prefs: SharedPreferences, systemIsNight: Boolean): Boolean = when (read(prefs)) {
        DARK -> true
        LIGHT -> false
        else -> systemIsNight && prefs.getBoolean(Settings.PREF_THEME_DAY_NIGHT, Defaults.PREF_THEME_DAY_NIGHT)
    }

    /**
     * whether the settings UI should use its dark colors right now.
     * @param mode the mode already read with [read], so that Compose callers can observe changes
     */
    fun isDarkForApp(mode: String, systemIsNight: Boolean): Boolean = when (mode) {
        DARK -> true
        LIGHT -> false
        else -> systemIsNight
    }

    /**
     * Switches to the opposite of [currentlyDark] and returns the newly selected mode.
     * The caller passes the appearance that is effectively in use, because in [SYSTEM] mode
     * that depends on the system.
     */
    fun toggle(context: Context, currentlyDark: Boolean): String {
        val next = if (currentlyDark) LIGHT else DARK
        write(context, next)
        return next
    }
}
