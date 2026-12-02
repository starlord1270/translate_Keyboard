// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import helium314.keyboard.latin.BuildConfig
import helium314.keyboard.latin.R
import helium314.keyboard.latin.translation.TranslateLanguages
import helium314.keyboard.latin.translation.TranslationManager
import helium314.keyboard.latin.utils.JniUtils
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.getActivity
import helium314.keyboard.latin.utils.previewDark
import helium314.keyboard.settings.InlineSettingsList
import helium314.keyboard.settings.SearchScreen
import helium314.keyboard.settings.SettingsActivity
import helium314.keyboard.settings.initPreview
import helium314.keyboard.settings.preferences.InfoRow
import helium314.keyboard.settings.preferences.Preference
import helium314.keyboard.settings.preferences.PreferenceCategory
import helium314.keyboard.settings.preferences.PreferenceGroupCard
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private enum class ConfigSection {
    TRANSLATION,
    LANGUAGES,
    APPEARANCE,
    PREFERENCES,
    TOOLBAR,
    CORRECTION,
    GESTURE,
    DICTIONARIES,
    ADVANCED,
}

private data class ExpandableConfigEntry(
    val section: ConfigSection,
    val title: String,
    val description: String,
    @param:DrawableRes val iconRes: Int,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MainSettingsScreen(
    onClickBack: () -> Unit,
) {
    val pagerState = rememberPagerState(pageCount = { 2 })
    val coroutineScope = rememberCoroutineScope()
    val activeSearchKeys = rememberActiveSearchKeys()

    SearchScreen(
        onClickBack = onClickBack,
        title = {
            Text(
                text = stringResource(R.string.english_ime_name),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        showBackButton = false,
        filteredItems = { SettingsActivity.settingsContainer.filter(it, allowedKeys = activeSearchKeys) },
        itemContent = { it.Preference() },
        content = {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom),
                containerColor = MaterialTheme.colorScheme.background
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(innerPadding)
                ) {
                    ModeSelectorCard(
                        selectedTab = pagerState.currentPage,
                        onSelectTab = { target ->
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(target)
                            }
                        }
                    )

                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) { page ->
                        if (page == 0) {
                            ConfigurationTab()
                        } else {
                            InformationTab()
                        }
                    }
                }
            }
        }
    )
}

@Composable
private fun rememberActiveSearchKeys(): Set<String> {
    val translationItems = rememberTranslationSettingItems()
    val appearanceItems = rememberAppearanceSettingItems()
    val preferencesItems = rememberPreferencesSettingItems()
    val toolbarItems = rememberToolbarSettingItems()
    val correctionItems = rememberTextCorrectionSettingItems()
    val gestureItems = if (JniUtils.sHaveGestureLib) rememberGestureTypingSettingItems() else emptyList()
    val advancedItems = rememberAdvancedSettingItems()
    return remember(
        translationItems,
        appearanceItems,
        preferencesItems,
        toolbarItems,
        correctionItems,
        gestureItems,
        advancedItems,
    ) {
        buildSet {
            listOf(
                translationItems,
                appearanceItems,
                preferencesItems,
                toolbarItems,
                correctionItems,
                gestureItems,
                advancedItems,
            ).forEach { items ->
                items.filterIsInstance<String>().forEach { add(it) }
            }
        }
    }
}

@Composable
private fun ModeSelectorCard(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ModeSelectorButton(
                title = stringResource(R.string.main_tab_configuration),
                iconRes = R.drawable.ic_settings_preferences,
                selected = selectedTab == 0,
                onClick = { onSelectTab(0) },
                modifier = Modifier.weight(1f)
            )
            ModeSelectorButton(
                title = stringResource(R.string.main_tab_information),
                iconRes = R.drawable.ic_settings_about,
                selected = selectedTab == 1,
                onClick = { onSelectTab(1) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ModeSelectorButton(
    title: String,
    @DrawableRes iconRes: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val containerColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
        animationSpec = tween(180),
        label = "tabContainer"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(180),
        label = "tabContent"
    )

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = contentColor
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ConfigurationTab() {
    var expandedSection by rememberSaveable { mutableStateOf<ConfigSection?>(null) }
    val listState = rememberLazyListState()
    val languagesState = rememberInlineLanguagesState()
    val dictionariesState = rememberInlineDictionariesState()

    BackHandler(enabled = expandedSection != null) {
        expandedSection = null
    }

    val coreEntries = listOf(
        ExpandableConfigEntry(
            section = ConfigSection.TRANSLATION,
            title = stringResource(R.string.settings_screen_translation),
            description = stringResource(R.string.settings_description_translation),
            iconRes = R.drawable.ic_translate,
        ),
        ExpandableConfigEntry(
            section = ConfigSection.LANGUAGES,
            title = stringResource(R.string.language_and_layouts_title),
            description = stringResource(R.string.settings_description_language),
            iconRes = R.drawable.ic_settings_languages,
        ),
    )

    val customizationEntries = listOf(
        ExpandableConfigEntry(
            section = ConfigSection.APPEARANCE,
            title = stringResource(R.string.settings_screen_appearance),
            description = stringResource(R.string.settings_description_appearance),
            iconRes = R.drawable.ic_settings_appearance,
        ),
        ExpandableConfigEntry(
            section = ConfigSection.PREFERENCES,
            title = stringResource(R.string.settings_screen_preferences),
            description = stringResource(R.string.settings_description_preferences),
            iconRes = R.drawable.ic_settings_preferences,
        ),
        ExpandableConfigEntry(
            section = ConfigSection.TOOLBAR,
            title = stringResource(R.string.settings_screen_toolbar),
            description = stringResource(R.string.settings_description_toolbar),
            iconRes = R.drawable.ic_settings_toolbar,
        ),
    )

    val typingEntries = buildList {
        add(
            ExpandableConfigEntry(
                section = ConfigSection.CORRECTION,
                title = stringResource(R.string.settings_screen_correction),
                description = stringResource(R.string.settings_description_correction),
                iconRes = R.drawable.ic_settings_correction,
            )
        )
        if (JniUtils.sHaveGestureLib) {
            add(
                ExpandableConfigEntry(
                    section = ConfigSection.GESTURE,
                    title = stringResource(R.string.settings_screen_gesture),
                    description = stringResource(R.string.settings_description_gesture),
                    iconRes = R.drawable.ic_settings_gesture,
                )
            )
        }
        add(
            ExpandableConfigEntry(
                section = ConfigSection.DICTIONARIES,
                title = stringResource(R.string.dictionary_settings_category),
                description = stringResource(R.string.settings_description_dictionary),
                iconRes = R.drawable.ic_dictionary,
            )
        )
        add(
            ExpandableConfigEntry(
                section = ConfigSection.ADVANCED,
                title = stringResource(R.string.settings_screen_advanced),
                description = stringResource(R.string.settings_description_advanced),
                iconRes = R.drawable.ic_settings_advanced,
            )
        )
    }

    val sectionIndexMap = remember(coreEntries, customizationEntries, typingEntries) {
        buildMap {
            var idx = 0
            listOf(coreEntries, customizationEntries, typingEntries).forEach { group ->
                idx++ // category title item
                group.forEach { entry ->
                    put(entry.section, idx++)
                }
            }
        }
    }

    LaunchedEffect(expandedSection) {
        val section = expandedSection ?: return@LaunchedEffect
        val targetIndex = sectionIndexMap[section] ?: return@LaunchedEffect
        delay(90)
        val layoutInfo = listState.layoutInfo
        val visibleItem = layoutInfo.visibleItemsInfo.firstOrNull { it.key == "sec_${section.name}" }
        val viewportHeight = layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset
        if (visibleItem == null || visibleItem.offset > viewportHeight * 0.35f) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    fun toggleSection(section: ConfigSection) {
        expandedSection = if (expandedSection == section) null else section
    }

    val coreTitle = stringResource(R.string.main_section_core)
    val customizationTitle = stringResource(R.string.main_section_customization)
    val typingTitle = stringResource(R.string.main_section_typing)
    val ctx = LocalContext.current
    val translationManager = remember(ctx) { TranslationManager.getInstance(ctx) }
    val downloadedTranslationLangs by translationManager.downloadedLanguagesFlow.collectAsState()
    LaunchedEffect(translationManager) {
        if (downloadedTranslationLangs == null) translationManager.refreshDownloadedLanguages()
    }
    val hasMissingTranslationModels = downloadedTranslationLangs?.let { ready ->
        TranslateLanguages.supported.any { it !in ready }
    } ?: false

    InlineDictionariesDialogs(dictionariesState)

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        expandableCategoryItems(
            categoryKey = "core",
            title = coreTitle,
            entries = coreEntries,
            expandedSection = expandedSection,
            onToggleSection = ::toggleSection,
            languagesState = languagesState,
            dictionariesState = dictionariesState,
            hasMissingTranslationModels = hasMissingTranslationModels,
        )
        expandableCategoryItems(
            categoryKey = "customization",
            title = customizationTitle,
            entries = customizationEntries,
            expandedSection = expandedSection,
            onToggleSection = ::toggleSection,
            languagesState = languagesState,
            dictionariesState = dictionariesState,
            hasMissingTranslationModels = false,
        )
        expandableCategoryItems(
            categoryKey = "typing",
            title = typingTitle,
            entries = typingEntries,
            expandedSection = expandedSection,
            onToggleSection = ::toggleSection,
            languagesState = languagesState,
            dictionariesState = dictionariesState,
            hasMissingTranslationModels = false,
        )
    }
}

private fun groupSectionShape(isFirst: Boolean, isLast: Boolean): Shape = when {
    isFirst && isLast -> RoundedCornerShape(20.dp)
    isFirst -> RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    isLast -> RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp)
    else -> RectangleShape
}

private fun LazyListScope.expandableCategoryItems(
    categoryKey: String,
    title: String,
    entries: List<ExpandableConfigEntry>,
    expandedSection: ConfigSection?,
    onToggleSection: (ConfigSection) -> Unit,
    languagesState: InlineLanguagesState,
    dictionariesState: InlineDictionariesState,
    hasMissingTranslationModels: Boolean,
) {
    item(key = "cat_$categoryKey") {
        PreferenceCategory(title)
    }

    entries.forEachIndexed { index, entry ->
        val isFirst = index == 0
        val isLast = index == entries.lastIndex
        val isExpanded = expandedSection == entry.section
        val isLazyBodySection = entry.section == ConfigSection.LANGUAGES || entry.section == ConfigSection.DICTIONARIES

        item(key = "sec_${entry.section.name}") {
            val chevronRotation by animateFloatAsState(
                targetValue = if (isExpanded) 90f else -90f,
                animationSpec = tween(180),
                label = "chevron_${entry.section.name}"
            )
            val headerTint by animateColorAsState(
                targetValue = if (isExpanded) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                animationSpec = tween(180),
                label = "chevronTint_${entry.section.name}"
            )
            val headerBackground by animateColorAsState(
                targetValue = if (isExpanded) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
                animationSpec = tween(180),
                label = "headerBg_${entry.section.name}"
            )
            val sectionShape = groupSectionShape(
                isFirst = isFirst,
                isLast = isLast && !(isExpanded && isLazyBodySection)
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp),
                shape = sectionShape,
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(modifier = Modifier.background(headerBackground)) {
                        Preference(
                            name = entry.title,
                            description = entry.description,
                            icon = entry.iconRes,
                            onClick = { onToggleSection(entry.section) },
                        ) {
                            if (entry.section == ConfigSection.TRANSLATION && hasMissingTranslationModels) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(TRANSLATION_PENDING_DOT_COLOR)
                                )
                            }
                            Icon(
                                painter = painterResource(R.drawable.ic_arrow_left),
                                contentDescription = null,
                                tint = headerTint,
                                modifier = Modifier.rotate(chevronRotation)
                            )
                        }
                    }

                    if (!isLazyBodySection) {
                        AnimatedVisibility(
                            visible = isExpanded,
                            enter = expandVertically(tween(200)) + fadeIn(tween(180)),
                            exit = shrinkVertically(tween(180)) + fadeOut(tween(140)),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                    .padding(bottom = 8.dp)
                            ) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )
                                ExpandableSectionBody(entry.section)
                            }
                        }
                    }

                    if (!isLast && !(isExpanded && isLazyBodySection)) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        )
                    }
                }
            }
        }

        if (isExpanded && entry.section == ConfigSection.LANGUAGES) {
            inlineLanguagesItems(state = languagesState, isLastInGroup = isLast)
        } else if (isExpanded && entry.section == ConfigSection.DICTIONARIES) {
            inlineDictionariesItems(state = dictionariesState, isLastInGroup = isLast)
        }
    }
}

@Composable
private fun ExpandableSectionBody(section: ConfigSection) {
    when (section) {
        ConfigSection.TRANSLATION -> InlineSettingsList(rememberTranslationSettingItems())
        ConfigSection.APPEARANCE -> InlineSettingsList(rememberAppearanceSettingItems())
        ConfigSection.PREFERENCES -> InlineSettingsList(rememberPreferencesSettingItems())
        ConfigSection.TOOLBAR -> InlineSettingsList(rememberToolbarSettingItems())
        ConfigSection.CORRECTION -> InlineSettingsList(rememberTextCorrectionSettingItems())
        ConfigSection.GESTURE -> InlineSettingsList(rememberGestureTypingSettingItems())
        ConfigSection.ADVANCED -> InlineSettingsList(rememberAdvancedSettingItems())
        ConfigSection.LANGUAGES, ConfigSection.DICTIONARIES -> Unit
    }
}

@Composable
private fun InformationTab() {
    val ctx = LocalContext.current
    val prefVersion = (ctx.getActivity() as? SettingsActivity)?.prefChanged?.collectAsState()?.value
    val translationManager = remember(ctx) { TranslationManager.getInstance(ctx) }
    val (sourceName, targetName, activeEngineRes) = remember(prefVersion, translationManager) {
        Triple(
            translationManager.getLanguageDisplayName(translationManager.sourceLanguage),
            translationManager.getLanguageDisplayName(translationManager.targetLanguage),
            translationManager.activeEngine.nameRes
        )
    }
    val activeEngineName = stringResource(activeEngineRes)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        PreferenceGroupCard(modifier = Modifier.padding(top = 6.dp)) {
            Box(modifier = Modifier.padding(vertical = 12.dp, horizontal = 16.dp)) {
                AboutHeaderCardContent()
            }
        }

        PreferenceCategory(stringResource(R.string.info_section_links))
        PreferenceGroupCard {
            Box(modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)) {
                AboutActionsGrid()
            }
        }

        PreferenceCategory(stringResource(R.string.info_section_translation_guide))
        PreferenceGroupCard {
            InfoRow(
                title = stringResource(R.string.translation_how_it_works_title),
                description = stringResource(R.string.translation_how_it_works_summary),
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )
            InfoRow(
                title = stringResource(R.string.translation_toolbar_hint_title),
                description = stringResource(R.string.translation_toolbar_hint_summary),
            )
        }

        PreferenceCategory(stringResource(R.string.info_section_status))
        PreferenceGroupCard {
            InfoRow(
                title = stringResource(R.string.translation_engine_title),
                description = "$activeEngineName ($sourceName → $targetName)",
                icon = R.drawable.ic_translate
            )
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )
            InfoRow(
                title = stringResource(R.string.version),
                description = stringResource(R.string.version_text, BuildConfig.VERSION_NAME),
                icon = R.drawable.ic_settings_about_version
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            AboutVersionFooter()
        }
    }
}

@Preview
@Composable
private fun PreviewScreen() {
    initPreview(LocalContext.current)
    Theme(previewDark) {
        Surface {
            MainSettingsScreen {}
        }
    }
}
