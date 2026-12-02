// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.SystemClock
import android.provider.Settings as AndroidSettings
import android.view.inputmethod.InputMethodManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.edit
import helium314.keyboard.keyboard.KeyboardSwitcher
import helium314.keyboard.keyboard.KeyboardTheme
import helium314.keyboard.keyboard.internal.KeyboardIconsSet
import helium314.keyboard.latin.R
import helium314.keyboard.latin.settings.Defaults
import helium314.keyboard.latin.settings.Settings
import helium314.keyboard.latin.settings.createPrefKeyForBooleanSettings
import helium314.keyboard.latin.settings.findIndexOfDefaultSetting
import helium314.keyboard.latin.utils.FoldableUtils
import kotlin.math.roundToInt
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.ThemeMode
import helium314.keyboard.latin.utils.getStringResourceOrName
import helium314.keyboard.latin.utils.prefs
import helium314.keyboard.latin.utils.previewDark
import helium314.keyboard.settings.SearchSettingsScreen
import helium314.keyboard.settings.Setting
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.SettingsWithoutKey
import helium314.keyboard.settings.dialogs.CustomizeIconsDialog
import helium314.keyboard.settings.dialogs.ThreeButtonAlertDialog
import helium314.keyboard.settings.initPreview
import helium314.keyboard.settings.preferences.BackgroundImagePref
import helium314.keyboard.settings.preferences.KeyboardScalePreference
import helium314.keyboard.settings.preferences.ListPreference
import helium314.keyboard.settings.preferences.Preference
import helium314.keyboard.settings.preferences.SwitchPreference

private data class ColorSwatchTheme(
    val id: String,
    val bgColor: Color,
    val keyColor: Color,
    val accentColor: Color,
    val textColor: Color
)

private val COLOR_SWATCHES = listOf(
    ColorSwatchTheme(KeyboardTheme.THEME_BLACK, Color(0xFF000000), Color(0xFF161B22), Color(0xFF00E5FF), Color.White),
    ColorSwatchTheme(KeyboardTheme.THEME_OCEAN, Color(0xFF0B132B), Color(0xFF1C2541), Color(0xFF3A86FF), Color.White),
    ColorSwatchTheme(KeyboardTheme.THEME_VIOLETTE, Color(0xFF120A2A), Color(0xFF221545), Color(0xFFD800FF), Color.White),
    ColorSwatchTheme(KeyboardTheme.THEME_CLOUDY, Color(0xFF191C24), Color(0xFF283040), Color(0xFFFF7181), Color.White),
    ColorSwatchTheme(KeyboardTheme.THEME_DYNAMIC, Color(0xFF1D1420), Color(0xFF2D1F33), Color(0xFFFF9100), Color.White),
    ColorSwatchTheme(KeyboardTheme.THEME_LIGHT, Color(0xFFF5F5F7), Color(0xFFFFFFFF), Color(0xFF0066FF), Color.Black)
)

@Composable
internal fun rememberAppearanceSettingItems(): List<Any?> {
    val ctx = LocalContext.current
    val prefs = ctx.prefs()
    val b = (ctx.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()
    return remember(b?.value) {
        listOf(
            R.string.settings_screen_theme,
            Settings.PREF_THEME_MODE,
            Settings.PREF_THEME_STYLE,
            Settings.PREF_ICON_STYLE,
            Settings.PREF_THEME_KEY_BORDERS,
            Settings.PREF_THEME_COLORS,
            Settings.PREF_NAVBAR_COLOR,
            SettingsWithoutKey.BACKGROUND_IMAGE,
            R.string.settings_category_miscellaneous,
            Settings.PREF_ENABLE_SPLIT_KEYBOARD,
            if (prefs.getBoolean(Settings.PREF_ENABLE_SPLIT_KEYBOARD_LANDSCAPE, Defaults.PREF_ENABLE_SPLIT_KEYBOARD)
                || prefs.getBoolean(Settings.PREF_ENABLE_SPLIT_KEYBOARD, Defaults.PREF_ENABLE_SPLIT_KEYBOARD)
                || prefs.getBoolean(Settings.PREF_ENABLE_SPLIT_KEYBOARD_FOLDED, Defaults.PREF_ENABLE_SPLIT_KEYBOARD)
                || prefs.getBoolean(Settings.PREF_ENABLE_SPLIT_KEYBOARD_FOLDED_LANDSCAPE, Defaults.PREF_ENABLE_SPLIT_KEYBOARD)
            )
                Settings.PREF_SPLIT_SPACER_SCALE_PREFIX else null,
            if (prefs.getBoolean(Settings.PREF_THEME_KEY_BORDERS, Defaults.PREF_THEME_KEY_BORDERS))
                Settings.PREF_KEY_GAP_SCALE_PREFIX else null,
            Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX,
            Settings.PREF_SPACE_BAR_TEXT,
            Settings.PREF_FONT_SCALE,
            if (prefs.getInt(Settings.PREF_EMOJI_MAX_SDK, 0) >= 24)
                Settings.PREF_EMOJI_SKIN_TONE else null,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceScreen(
    onClickBack: () -> Unit,
) {
    SearchSettingsScreen(
        onClickBack = onClickBack,
        title = stringResource(R.string.settings_screen_appearance),
        settings = rememberAppearanceSettingItems()
    )
}

@Composable
private fun LiveKeyboardTestField() {
    var testText by remember { mutableStateOf("") }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = stringResource(R.string.live_keyboard_test_title),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(4.dp))

        OutlinedTextField(
            value = testText,
            onValueChange = { testText = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.live_keyboard_test_placeholder)) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp)
        )
    }
}

@Composable
private fun ColorThemeSwatchesRow(
    selectedThemeId: String,
    onSelectTheme: (ColorSwatchTheme) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Text(
            text = stringResource(R.string.main_color_theme_title),
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
        )

        val ctx = LocalContext.current
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(COLOR_SWATCHES, key = { it.id }) { swatch ->
                val isSelected = selectedThemeId.equals(swatch.id, ignoreCase = true)
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) swatch.accentColor else MaterialTheme.colorScheme.outline,
                    label = "border"
                )

                Surface(
                    modifier = Modifier
                        .size(width = 110.dp, height = 74.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .border(
                            border = BorderStroke(if (isSelected) 2.dp else 1.dp, borderColor),
                            shape = RoundedCornerShape(16.dp)
                        )
                        .clickable { onSelectTheme(swatch) },
                    color = swatch.bgColor
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(20.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(swatch.keyColor)
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(20.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(swatch.accentColor)
                            )
                        }

                        Text(
                            text = swatch.id.getStringResourceOrName("theme_name_", ctx),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                            color = swatch.textColor,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InteractiveKeyboardResizer() {
    val ctx = LocalContext.current
    val prefs = ctx.prefs()
    val prefVersion = (ctx.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()?.value
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isFolded = FoldableUtils.isFolded
    val isSplit = Settings.readSplitKeyboardEnabled(prefs, isLandscape, isFolded)

    val heightIndex = remember(isLandscape, isFolded) {
        findIndexOfDefaultSetting(isLandscape, isFolded)
    }
    val sidePaddingIndex = remember(isLandscape, isSplit, isFolded) {
        findIndexOfDefaultSetting(isLandscape, isSplit, isFolded)
    }
    val heightKey = remember(heightIndex) {
        createPrefKeyForBooleanSettings(Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX, heightIndex, 2)
    }
    val sidePaddingKey = remember(sidePaddingIndex) {
        createPrefKeyForBooleanSettings(Settings.PREF_SIDE_PADDING_SCALE_PREFIX, sidePaddingIndex, 3)
    }

    val defaultHeight = Defaults.PREF_KEYBOARD_HEIGHT_SCALE[heightIndex]
    val defaultSidePadding = Defaults.PREF_SIDE_PADDING_SCALE[sidePaddingIndex]

    var heightScale by remember(heightKey) {
        mutableFloatStateOf(prefs.getFloat(heightKey, defaultHeight).coerceIn(0.6f, 1.5f))
    }
    var sidePaddingScale by remember(sidePaddingKey) {
        mutableFloatStateOf(prefs.getFloat(sidePaddingKey, defaultSidePadding).coerceIn(0f, 3f))
    }
    var isDragging by remember { mutableStateOf(false) }
    var lastLiveReloadMs by remember { mutableLongStateOf(0L) }
    var testText by remember { mutableStateOf("") }

    LaunchedEffect(prefVersion, heightKey, sidePaddingKey) {
        if (!isDragging) {
            heightScale = prefs.getFloat(heightKey, defaultHeight).coerceIn(0.6f, 1.5f)
            sidePaddingScale = prefs.getFloat(sidePaddingKey, defaultSidePadding).coerceIn(0f, 3f)
        }
    }

    val defaultImeId = AndroidSettings.Secure.getString(ctx.contentResolver, AndroidSettings.Secure.DEFAULT_INPUT_METHOD)
    val isCurrentPackageIme = defaultImeId?.startsWith("${ctx.packageName}/") == true
    val isModified = heightScale != defaultHeight || sidePaddingScale != defaultSidePadding

    fun commitLiveGeometry(key: String, value: Float, force: Boolean) {
        val now = SystemClock.uptimeMillis()
        if (!force && now - lastLiveReloadMs < 55L) return
        lastLiveReloadMs = now
        prefs.edit { putFloat(key, value) }
        KeyboardSwitcher.getInstance().reloadKeyboardLive()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.keyboard_size_adjust_title),
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (isModified) {
                TextButton(
                    onClick = {
                        heightScale = defaultHeight
                        sidePaddingScale = defaultSidePadding
                        prefs.edit {
                            remove(heightKey)
                            remove(sidePaddingKey)
                        }
                        KeyboardSwitcher.getInstance().reloadKeyboardLive()
                    }
                ) {
                    Text(stringResource(R.string.button_default))
                }
            }
        }

        if (!isCurrentPackageIme) {
            Spacer(modifier = Modifier.height(6.dp))
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable {
                        (ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)?.showInputMethodPicker()
                    },
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(12.dp),
            ) {
                Text(
                    text = stringResource(R.string.keyboard_switch_active_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = testText,
            onValueChange = { testText = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = { Text(stringResource(R.string.live_keyboard_test_placeholder)) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Height scale slider for active orientation / folded state
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.keyboard_height_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${(heightScale * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = heightScale,
                onValueChange = {
                    isDragging = true
                    heightScale = it
                    commitLiveGeometry(heightKey, it, force = false)
                },
                onValueChangeFinished = {
                    isDragging = false
                    commitLiveGeometry(heightKey, heightScale, force = true)
                },
                valueRange = 0.6f..1.5f
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        // Side padding scale multiplier (0..3 -> multiplies theme's 8%p base padding)
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.keyboard_side_padding_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${(sidePaddingScale * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = sidePaddingScale,
                onValueChange = {
                    isDragging = true
                    sidePaddingScale = it
                    commitLiveGeometry(sidePaddingKey, it, force = false)
                },
                onValueChangeFinished = {
                    isDragging = false
                    commitLiveGeometry(sidePaddingKey, sidePaddingScale, force = true)
                },
                valueRange = 0f..3f
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Proportional visual preview: reflects both height scale and 8%p * sidePaddingScale margins
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .height(166.dp),
            contentAlignment = Alignment.Center
        ) {
            val previewHeight = (104.dp * heightScale).coerceIn(62.dp, 156.dp)
            val previewSideMargin = (maxWidth * (0.08f * sidePaddingScale)).coerceAtMost(maxWidth * 0.28f)
            val keyHeight = ((previewHeight - 28.dp) / 4f).coerceAtLeast(10.dp)

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = previewSideMargin)
                    .height(previewHeight),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp),
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    repeat(3) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            repeat(5) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(keyHeight)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                )
                            }
                            if (isSplit) {
                                Spacer(modifier = Modifier.width(12.dp))
                            }
                            repeat(5) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(keyHeight)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(2f)
                                .height(keyHeight)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        )
                        Box(
                            modifier = Modifier
                                .weight(5f)
                                .height(keyHeight)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                        Box(
                            modifier = Modifier
                                .weight(2f)
                                .height(keyHeight)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        )
                    }
                }
            }
        }
    }
}

fun createAppearanceSettings(context: Context) = listOf(
    // light/dark quick choice, available right at the top of the appearance settings
    Setting(context, Settings.PREF_THEME_MODE, R.string.theme_mode, R.string.theme_mode_summary) { setting ->
        val ctx = LocalContext.current
        val items = ThemeMode.all.map {
            ctx.getString(
                when (it) {
                    ThemeMode.LIGHT -> R.string.theme_mode_light
                    ThemeMode.DARK -> R.string.theme_mode_dark
                    else -> R.string.theme_mode_system
                }
            ) to it
        }
        ListPreference(setting, items, Defaults.PREF_THEME_MODE) {
            KeyboardIconsSet.needsReload = true
            KeyboardSwitcher.getInstance().setThemeNeedsReload()
        }
    },
    Setting(context, Settings.PREF_THEME_COLORS, R.string.theme_colors) { setting ->
        val ctx = LocalContext.current
        val prefs = ctx.prefs()
        val currentTheme = prefs.getString(setting.key, Defaults.PREF_THEME_COLORS) ?: ""

        Column {
            LiveKeyboardTestField()
            ColorThemeSwatchesRow(
                selectedThemeId = currentTheme,
                onSelectTheme = { swatch ->
                    prefs.edit {
                        putString(Settings.PREF_THEME_STYLE, KeyboardTheme.STYLE_ROUNDED)
                        putString(Settings.PREF_THEME_COLORS, swatch.id)
                        putString(Settings.PREF_THEME_COLORS_NIGHT, swatch.id)
                        putBoolean(Settings.PREF_THEME_DAY_NIGHT, false)
                        // the swatch is a fixed color scheme, so it must not be overridden by the
                        // forced light/dark selection
                        putString(Settings.PREF_THEME_MODE, ThemeMode.SYSTEM)
                    }
                    KeyboardIconsSet.needsReload = true
                    KeyboardSwitcher.getInstance().setThemeNeedsReload()
                }
            )
        }
    },
    Setting(context, Settings.PREF_KEYBOARD_HEIGHT_SCALE_PREFIX, R.string.settings_screen_appearance) { setting ->
        InteractiveKeyboardResizer()
    },
    Setting(context, Settings.PREF_THEME_STYLE, R.string.theme_style) { setting ->
        val ctx = LocalContext.current
        val prefs = ctx.prefs()
        val items = KeyboardTheme.STYLES.map {
            it.getStringResourceOrName("style_name_", ctx) to it
        }
        ListPreference(
            setting,
            items,
            KeyboardTheme.STYLE_ROUNDED
        ) {
            KeyboardIconsSet.needsReload = true
            KeyboardSwitcher.getInstance().setThemeNeedsReload()
        }
    },
    Setting(context, Settings.PREF_ICON_STYLE, R.string.icon_style) { setting ->
        val ctx = LocalContext.current
        val items = KeyboardTheme.STYLES.map { it.getStringResourceOrName("style_name_", ctx) to it }
        ListPreference(
            setting,
            items,
            Defaults.PREF_ICON_STYLE(ctx.prefs()),
            { ctx.prefs().edit { remove(Settings.PREF_ICON_STYLE) } }
        ) {
            KeyboardIconsSet.needsReload = true
            KeyboardSwitcher.getInstance().setThemeNeedsReload()
        }
    },
    Setting(context, Settings.PREF_CUSTOM_ICON_NAMES, R.string.customize_icons) { setting ->
        var showDialog by rememberSaveable { mutableStateOf(false) }
        Preference(
            name = setting.title,
            onClick = { showDialog = true }
        )
        if (showDialog) {
            KeyboardIconsSet.instance.loadIcons(LocalContext.current)
            CustomizeIconsDialog(setting.key) { showDialog = false }
        }
    },
    Setting(context, Settings.PREF_THEME_KEY_BORDERS, R.string.key_borders) {
        SwitchPreference(it, Defaults.PREF_THEME_KEY_BORDERS) { KeyboardSwitcher.getInstance().setThemeNeedsReload() }
    },
    Setting(context, Settings.PREF_NAVBAR_COLOR, R.string.theme_navbar, R.string.day_night_mode_summary) {
        SwitchPreference(it, Defaults.PREF_NAVBAR_COLOR)
    },
    Setting(context, SettingsWithoutKey.BACKGROUND_IMAGE, R.string.customize_background_image) {
        BackgroundImagePref(it, false)
    },
    Setting(context, SettingsWithoutKey.BACKGROUND_IMAGE_LANDSCAPE,
        R.string.customize_background_image_landscape, R.string.summary_customize_background_image_landscape)
    {
        BackgroundImagePref(it, true)
    },
    Setting(context, Settings.PREF_ENABLE_SPLIT_KEYBOARD, R.string.enable_split_keyboard) {
        var show by remember { mutableStateOf(false) }
        val prefAndName = listOfNotNull(
            Settings.PREF_ENABLE_SPLIT_KEYBOARD to stringResource(R.string.button_default),
            Settings.PREF_ENABLE_SPLIT_KEYBOARD_LANDSCAPE to stringResource(R.string.landscape),
            if (!FoldableUtils.isFoldable) null else
                Settings.PREF_ENABLE_SPLIT_KEYBOARD_FOLDED to stringResource(R.string.folded),
            if (!FoldableUtils.isFoldable) null else
                Settings.PREF_ENABLE_SPLIT_KEYBOARD_FOLDED_LANDSCAPE to stringResource(R.string.folded) + " / " + stringResource(R.string.landscape)
        )
        Preference(
            name = stringResource(R.string.enable_split_keyboard),
            onClick = { show = true },
            description = prefAndName.filter { LocalContext.current.prefs().getBoolean(it.first, Defaults.PREF_ENABLE_SPLIT_KEYBOARD) }
                .joinToString(", ") { it.second }.takeIf { it.isNotEmpty() }
        )
        if (show) {
            ThreeButtonAlertDialog(
                onDismissRequest = { show = false },
                onConfirmed = {},
                confirmButtonText = null,
                cancelButtonText = stringResource(R.string.dialog_close),
                content = {
                    Column {
                        prefAndName.forEach {
                            SwitchPreference(name = it.second, key = it.first, default = Defaults.PREF_ENABLE_SPLIT_KEYBOARD)
                        }
                    }
                }
            )
        }
    },
    Setting(context, Settings.PREF_SPLIT_SPACER_SCALE_PREFIX, R.string.split_spacer_scale) { setting ->
        KeyboardScalePreference(
            name = setting.title,
            baseKey = setting.key,
            dimensions = listOf(stringResource(R.string.landscape), stringResource(R.string.folded)),
            defaults = Defaults.PREF_SPLIT_SPACER_SCALE,
            range = 0.5f..2f,
            description = { "${(100 * it).toInt()}%" }
        ) { KeyboardSwitcher.getInstance().setThemeNeedsReload() }
    }
)

@Preview
@Composable
private fun PreviewScreen() {
    initPreview(LocalContext.current)
    Theme(previewDark) {
        Surface {
            AppearanceScreen(onClickBack = {})
        }
    }
}
