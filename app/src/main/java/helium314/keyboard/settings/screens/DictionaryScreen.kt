// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.dictionary.Dictionary
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.Links
import helium314.keyboard.latin.common.LocaleUtils
import helium314.keyboard.latin.common.LocaleUtils.localizedDisplayName
import helium314.keyboard.latin.common.splitOnWhitespace
import helium314.keyboard.latin.utils.CloseIcon
import helium314.keyboard.latin.utils.DictionaryInfoUtils
import helium314.keyboard.latin.utils.SearchIcon
import helium314.keyboard.latin.utils.SubtypeLocaleUtils
import helium314.keyboard.latin.utils.SubtypeSettings
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.getDictionaryLocales
import helium314.keyboard.latin.utils.htmlToAnnotated
import helium314.keyboard.latin.utils.locale
import helium314.keyboard.latin.utils.withHtmlLink
import helium314.keyboard.settings.SearchScreen
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.settings.dialogs.ConfirmationDialog
import helium314.keyboard.settings.dialogs.DictionaryDialog
import helium314.keyboard.settings.dictionaryFilePicker
import helium314.keyboard.settings.initPreview
import helium314.keyboard.latin.utils.previewDark
import java.io.File
import java.util.Locale

@Composable
fun DictionaryScreen(
    onClickBack: () -> Unit,
) {
    val ctx = LocalContext.current
    val enabledLanguages = SubtypeSettings.getEnabledSubtypes(true).map { it.locale().language }
    val cachedDictFolders = DictionaryInfoUtils.getCacheDirectories(ctx).map { it.name }
    val comparer = compareBy<Locale>({ it.language !in enabledLanguages }, { it.toLanguageTag() !in cachedDictFolders }, { it.displayName })
    val internalDicts = remember(ctx) { DictionaryInfoUtils.getAssetsDictionaryList(ctx)?.toList() }
    val dictionaryLocales = listOf<Locale?>(null) + getDictionaryLocales(ctx).sortedWith(comparer)
    var selectedLocale: Locale? by remember { mutableStateOf(null) }
    var showAddDictDialog by remember { mutableStateOf(false) }
    val dictPicker = dictionaryFilePicker(selectedLocale)
    SearchScreen(
        onClickBack = onClickBack,
        title = { Text(stringResource(R.string.dictionary_settings_category)) },
        filteredItems = { term ->
            if (term.isBlank()) dictionaryLocales
            else dictionaryLocales.filter { loc ->
                    loc != null
                    && loc.localizedDisplayName(ctx.resources).replace("(", "")
                        .splitOnWhitespace().any { it.startsWith(term, true) }
                }
        },
        itemContent = { locale ->
            if (locale == null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .clickable { showAddDictDialog = true }
                        .padding(vertical = 4.dp, horizontal = 16.dp)
                        .fillMaxWidth()
                ) {
                    Text(
                        stringResource(R.string.add_new_dictionary_title),
                    )
                    Icon(painterResource(R.drawable.ic_plus), stringResource(R.string.add_new_dictionary_title))
                }
            } else {
                DictionaryLocaleRow(locale, internalDicts, selectedLocale) { selectedLocale = locale }
            }
        }
    )
    if (showAddDictDialog) {
        ConfirmationDialog(
            onDismissRequest = { showAddDictDialog = false },
            onConfirmed = {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/octet-stream")
                dictPicker.launch(intent)
            },
            title = { Text(stringResource(R.string.add_new_dictionary_title)) },
            content = {
                val link = stringResource(R.string.dictionary_link_text).withHtmlLink(Links.DICTIONARY_URL)
                val addDictString = stringResource(R.string.add_dictionary, link)
                Text(addDictString.htmlToAnnotated())
            }
        )
    }
    if (selectedLocale != null) {
        DictionaryDialog(
            onDismissRequest = { selectedLocale = null },
            locale = selectedLocale!!
        )
    }
}

@Stable
internal data class InlineDictionariesState(
    val query: String,
    val onQueryChange: (String) -> Unit,
    val showAll: Boolean,
    val onShowAllChange: (Boolean) -> Unit,
    val selectedLocale: Locale?,
    val onSelectLocale: (Locale?) -> Unit,
    val showAddDictDialog: Boolean,
    val onShowAddDictDialogChange: (Boolean) -> Unit,
    val totalCount: Int,
    val displayedLocales: List<Locale>,
    val internalDicts: List<String>?,
    val refreshKey: Any?,
)

@Composable
internal fun rememberInlineDictionariesState(): InlineDictionariesState {
    val ctx = LocalContext.current
    val prefVersion = (ctx.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()?.value
    val internalDicts = remember(ctx) { DictionaryInfoUtils.getAssetsDictionaryList(ctx)?.toList() }
    var selectedLocale: Locale? by remember { mutableStateOf(null) }
    var showAddDictDialog by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var showAll by remember { mutableStateOf(false) }

    val (enabledLanguages, cachedDictFolders, sortedLocales) = remember(ctx, prefVersion, selectedLocale, showAddDictDialog) {
        val enabled = SubtypeSettings.getEnabledSubtypes(true).map { it.locale().language }
        val cached = DictionaryInfoUtils.getCacheDirectories(ctx).map { it.name }
        val comparer = compareBy<Locale>({ it.language !in enabled }, { it.toLanguageTag() !in cached }, { it.displayName })
        Triple(enabled, cached, getDictionaryLocales(ctx).sortedWith(comparer))
    }

    val displayedLocales = remember(query, showAll, sortedLocales, enabledLanguages, cachedDictFolders) {
        val trimmed = query.trim()
        when {
            trimmed.isNotEmpty() -> sortedLocales.filter { loc ->
                loc.localizedDisplayName(ctx.resources).replace("(", "")
                    .splitOnWhitespace().any { it.startsWith(trimmed, true) }
            }
            showAll -> sortedLocales
            else -> sortedLocales.filter { it.language in enabledLanguages || it.toLanguageTag() in cachedDictFolders }
                .ifEmpty { sortedLocales.take(10) }
        }
    }

    return InlineDictionariesState(
        query = query,
        onQueryChange = { query = it },
        showAll = showAll,
        onShowAllChange = { showAll = it },
        selectedLocale = selectedLocale,
        onSelectLocale = { selectedLocale = it },
        showAddDictDialog = showAddDictDialog,
        onShowAddDictDialogChange = { showAddDictDialog = it },
        totalCount = sortedLocales.size,
        displayedLocales = displayedLocales,
        internalDicts = internalDicts,
        refreshKey = Pair(prefVersion, selectedLocale),
    )
}

internal fun LazyListScope.inlineDictionariesItems(
    state: InlineDictionariesState,
    isLastInGroup: Boolean,
) {
    item(key = "dict_controls") {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            shape = RectangleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                )
                OutlinedTextField(
                    value = state.query,
                    onValueChange = state.onQueryChange,
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    leadingIcon = { SearchIcon() },
                    trailingIcon = {
                        if (state.query.isNotEmpty()) {
                            IconButton(onClick = { state.onQueryChange("") }) { CloseIcon(android.R.string.cancel) }
                        }
                    },
                    placeholder = { Text(stringResource(R.string.dictionaries_search_placeholder)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .clickable { state.onShowAddDictDialogChange(true) }
                        .padding(vertical = 8.dp, horizontal = 16.dp)
                        .fillMaxWidth()
                ) {
                    Text(stringResource(R.string.add_new_dictionary_title))
                    Icon(painterResource(R.drawable.ic_plus), stringResource(R.string.add_new_dictionary_title))
                }
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                )
            }
        }
    }

    itemsIndexed(
        items = state.displayedLocales,
        key = { _, locale -> "dict_${locale.toLanguageTag()}" }
    ) { index, locale ->
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            shape = RectangleShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                DictionaryLocaleRow(locale, state.internalDicts, state.refreshKey) {
                    state.onSelectLocale(locale)
                }
                if (index < state.displayedLocales.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                    )
                }
            }
        }
    }

    item(key = "dict_footer") {
        val canShowAll = state.query.isBlank() && state.totalCount > state.displayedLocales.size
        val canShowActiveOnly = state.query.isBlank() && state.showAll && !canShowAll
        val bottomShape = if (isLastInGroup) RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp) else RectangleShape
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
            shape = bottomShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (canShowAll || canShowActiveOnly) {
                    TextButton(
                        onClick = { state.onShowAllChange(canShowAll) },
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(vertical = 4.dp)
                    ) {
                        Text(
                            if (canShowAll) stringResource(R.string.languages_show_all, state.totalCount)
                            else stringResource(R.string.languages_show_enabled_only)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(8.dp))
                }
                if (!isLastInGroup) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                    )
                }
            }
        }
    }
}

@Composable
internal fun InlineDictionariesDialogs(state: InlineDictionariesState) {
    val dictPicker = dictionaryFilePicker(state.selectedLocale)
    if (state.showAddDictDialog) {
        ConfirmationDialog(
            onDismissRequest = { state.onShowAddDictDialogChange(false) },
            onConfirmed = {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/octet-stream")
                dictPicker.launch(intent)
            },
            title = { Text(stringResource(R.string.add_new_dictionary_title)) },
            content = {
                val link = stringResource(R.string.dictionary_link_text).withHtmlLink(Links.DICTIONARY_URL)
                val addDictString = stringResource(R.string.add_dictionary, link)
                Text(addDictString.htmlToAnnotated())
            }
        )
    }
    state.selectedLocale?.let { locale ->
        DictionaryDialog(
            onDismissRequest = { state.onSelectLocale(null) },
            locale = locale
        )
    }
}

@Composable
private fun DictionaryLocaleRow(
    locale: Locale,
    internalDicts: List<String>?,
    refreshKey: Any?,
    onClick: () -> Unit,
) {
    val ctx = LocalContext.current
    val resources = LocalResources.current
    val internalSummaryLabel = stringResource(R.string.internal_dictionary_summary)
    val (displayName, typesText) = remember(locale, internalDicts, refreshKey, internalSummaryLabel, resources) {
        val (dicts, hasInternal) = getUserAndInternalDictionaries(ctx, locale, internalDicts)
        val types = dicts.mapTo(mutableListOf()) { it.name.substringBefore("_${DictionaryInfoUtils.USER_DICTIONARY_SUFFIX}") }
        if (hasInternal && !types.contains(Dictionary.TYPE_MAIN))
            types.add(0, internalSummaryLabel)
        locale.localizedDisplayName(resources) to types.joinToString(", ")
    }
    Column(
        Modifier
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 16.dp)
            .fillMaxWidth()
    ) {
        Text(displayName)
        Text(
            typesText,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** @return list of user dictionary files and whether an internal dictionary exists */
fun getUserAndInternalDictionaries(
    context: Context,
    locale: Locale,
    internalDicts: List<String>? = DictionaryInfoUtils.getAssetsDictionaryList(context)?.toList(),
): Pair<List<File>, Boolean> {
    val userDicts = mutableListOf<File>()
    var hasInternalDict = false
    val userLocaleDir = DictionaryInfoUtils.getCacheDirectoryForLocale(locale, context)?.let { File(it) }
    if (userLocaleDir?.exists() == true && userLocaleDir.isDirectory) {
        userLocaleDir.listFiles()?.forEach {
            if (it.name.endsWith(DictionaryInfoUtils.USER_DICTIONARY_SUFFIX))
                userDicts.add(it)
            else if (it.name.startsWith(DictionaryInfoUtils.MAIN_DICT_PREFIX))
                hasInternalDict = true
        }
    }
    if (hasInternalDict)
        return userDicts to true
    val assets = internalDicts ?: return userDicts to false
    val best = LocaleUtils.getBestMatch(locale, assets) {
        DictionaryInfoUtils.extractLocaleFromAssetsDictionaryFile(it)
    }
    return userDicts to (best != null)
}

@Preview
@Composable
private fun Preview() {
    initPreview(LocalContext.current)
    Theme(previewDark) {
        Surface {
            DictionaryScreen { }
        }
    }
}
