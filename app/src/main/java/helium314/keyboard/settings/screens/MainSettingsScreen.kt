// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.settings.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import helium314.keyboard.latin.R
import helium314.keyboard.latin.utils.JniUtils
import helium314.keyboard.latin.utils.Theme
import helium314.keyboard.latin.utils.previewDark
import helium314.keyboard.settings.initPreview
import helium314.keyboard.settings.preferences.Preference
import kotlinx.coroutines.launch
import kotlin.math.abs

private data class SettingsPageItem(
    val title: String,
    val description: String,
    val iconRes: Int,
    val content: @Composable () -> Unit
)

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MainSettingsScreen(
    onClickAbout: () -> Unit,
    onClickTextCorrection: () -> Unit,
    onClickPreferences: () -> Unit,
    onClickToolbar: () -> Unit,
    onClickGestureTyping: () -> Unit,
    onClickDataGathering: () -> Unit,
    onClickAdvanced: () -> Unit,
    onClickAppearance: () -> Unit,
    onClickLanguage: () -> Unit,
    onClickLayouts: () -> Unit,
    onClickDictionaries: () -> Unit,
    onClickTranslation: () -> Unit = {},
    onClickBack: () -> Unit,
) {
    val pages = mutableListOf(
        SettingsPageItem(
            title = "Traducción",
            description = "Traducción off-line, idiomas y motor local",
            iconRes = R.drawable.ic_translate,
            content = { TranslationScreen(onClickBack = {}) }
        ),
        SettingsPageItem(
            title = stringResource(R.string.language_and_layouts_title),
            description = "Idiomas activos, teclados y distribuciones",
            iconRes = R.drawable.ic_settings_languages,
            content = { LanguageScreen(onClickBack = {}) }
        ),
        SettingsPageItem(
            title = stringResource(R.string.settings_screen_preferences),
            description = "Vibración, sonido, altura e interacción",
            iconRes = R.drawable.ic_settings_preferences,
            content = { PreferencesScreen(onClickBack = {}) }
        ),
        SettingsPageItem(
            title = stringResource(R.string.settings_screen_appearance),
            description = "Temas, colores, fuente Outfit y diseño visual",
            iconRes = R.drawable.ic_settings_appearance,
            content = { AppearanceScreen(onClickBack = {}) }
        ),
        SettingsPageItem(
            title = stringResource(R.string.settings_screen_toolbar),
            iconRes = R.drawable.ic_settings_toolbar,
            description = "Personalizar accesos directos de la barra superior",
            content = { ToolbarScreen(onClickBack = {}) }
        ),
        SettingsPageItem(
            title = stringResource(R.string.settings_screen_correction),
            description = "Autocorrección y sugerencias de texto",
            iconRes = R.drawable.ic_settings_correction,
            content = { TextCorrectionScreen(onClickBack = {}) }
        ),
        SettingsPageItem(
            title = stringResource(R.string.settings_screen_secondary_layouts),
            description = "Símbolos, números y caracteres secundarios",
            iconRes = R.drawable.ic_settings_layout,
            content = { SecondaryLayoutScreen(onClickBack = {}) }
        ),
        SettingsPageItem(
            title = stringResource(R.string.dictionary_settings_category),
            description = "Diccionario personal y palabras guardadas",
            iconRes = R.drawable.ic_dictionary,
            content = { DictionaryScreen(onClickBack = {}) }
        ),
        SettingsPageItem(
            title = stringResource(R.string.settings_screen_advanced),
            description = "Copia de seguridad, restauración y opciones avanzadas",
            iconRes = R.drawable.ic_settings_advanced,
            content = { AdvancedSettingsScreen(onClickBack = {}) }
        ),
        SettingsPageItem(
            title = stringResource(R.string.settings_screen_about),
            description = "Información de la app y licencias de código abierto",
            iconRes = R.drawable.ic_settings_about,
            content = { AboutScreen(onClickBack = {}) }
        )
    )

    if (JniUtils.sHaveGestureLib) {
        pages.add(
            5,
            SettingsPageItem(
                title = stringResource(R.string.settings_screen_gesture),
                description = "Escritura deslizando el dedo sobre las teclas",
                iconRes = R.drawable.ic_settings_gesture,
                content = { GestureTypingScreen(onClickBack = {}) }
            )
        )
    }

    val mainPagerState = rememberPagerState(pageCount = { pages.size })
    val coroutineScope = rememberCoroutineScope()

    // Page boundaries for 3 rigid pages:
    // Page 0: Items [0, 1, 2, 3] (4 icons)
    // Page 1: Items [4, 5, 6] (3 icons)
    // Page 2: Items [7..end] (3 icons)
    val pageSublists = remember(pages) {
        listOf(
            pages.subList(0, 4.coerceAtMost(pages.size)),
            pages.subList(4.coerceAtMost(pages.size), 7.coerceAtMost(pages.size)),
            pages.subList(7.coerceAtMost(pages.size), pages.size)
        )
    }

    val dockPagerState = rememberPagerState(pageCount = { 3 })

    var showSearchSheet by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val screenWidthDp = LocalConfiguration.current.screenWidthDp.dp
    // 1. Reduced max width of floating island to max 250.dp (62% width)
    val pillContainerWidthDp = (screenWidthDp * 0.62f).coerceAtMost(250.dp)
    // 3. Reduced fixed item width to 50.dp so icons hug the center tightly
    val itemWidthDp = 50.dp
    val sidePaddingDp = (pillContainerWidthDp - itemWidthDp) / 2

    // Helper to calculate active page from global index
    fun getPageFromGlobalIndex(index: Int): Int {
        return when {
            index < 4 -> 0
            index < 7 -> 1
            else -> 2
        }
    }

    // Keep dock pager synced with active main page
    LaunchedEffect(mainPagerState.currentPage) {
        val targetDockPage = getPageFromGlobalIndex(mainPagerState.currentPage)
        if (dockPagerState.currentPage != targetDockPage) {
            dockPagerState.animateScrollToPage(targetDockPage)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom),
        containerColor = Color.Black
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                // Main screen view displaying full window content directly (OLED Pure Black)
                HorizontalPager(
                    state = mainPagerState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color.Black)
                ) { page ->
                    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                        pages[page].content()
                    }
                }

                // Compact Center Floating Island Pill Dock (250.dp max width)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        modifier = Modifier
                            .width(pillContainerWidthDp)
                            .clip(RoundedCornerShape(26.dp))
                            .border(
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                                shape = RoundedCornerShape(26.dp)
                            )
                            .draggable(
                                state = rememberDraggableState { delta ->
                                    if (delta < -15) showSearchSheet = true
                                },
                                orientation = Orientation.Vertical
                            ),
                        color = Color.Black.copy(alpha = 0.90f),
                        shadowElevation = 0.dp
                    ) {
                        Column(
                            modifier = Modifier.padding(top = 6.dp, bottom = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // Minimalist drag-up handle indicator
                            Box(
                                modifier = Modifier
                                    .padding(bottom = 2.dp)
                                    .width(28.dp)
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(Color.White.copy(alpha = 0.40f))
                            )

                            // Outer Rigid HorizontalPager with 3 Pages
                            HorizontalPager(
                                state = dockPagerState,
                                modifier = Modifier.fillMaxWidth()
                            ) { dockPage ->
                                val pageItems = pageSublists[dockPage]
                                val pageOffsetStart = when (dockPage) {
                                    0 -> 0
                                    1 -> 4
                                    else -> 7
                                }

                                val listState = rememberLazyListState()
                                val snapFlingBehavior = rememberSnapFlingBehavior(lazyListState = listState)

                                // Detect centered item within this page's dial strip
                                val centeredRelativeIndex by remember {
                                    derivedStateOf {
                                        val layoutInfo = listState.layoutInfo
                                        val visibleItems = layoutInfo.visibleItemsInfo
                                        if (visibleItems.isEmpty()) 0
                                        else {
                                            val centerOffset = layoutInfo.viewportStartOffset + (layoutInfo.viewportEndOffset - layoutInfo.viewportStartOffset) / 2
                                            visibleItems.minByOrNull { abs((it.offset + it.size / 2) - centerOffset) }?.index ?: 0
                                        }
                                    }
                                }

                                // Auto-select setting window when dial settles on center axis inside active page
                                LaunchedEffect(centeredRelativeIndex, dockPagerState.currentPage) {
                                    if (dockPagerState.currentPage == dockPage) {
                                        val globalIndex = pageOffsetStart + centeredRelativeIndex
                                        if (globalIndex in 0 until pages.size && mainPagerState.currentPage != globalIndex) {
                                            mainPagerState.animateScrollToPage(globalIndex)
                                        }
                                    }
                                }

                                // Sync dial position when main pager is scrolled externally
                                LaunchedEffect(mainPagerState.currentPage) {
                                    if (getPageFromGlobalIndex(mainPagerState.currentPage) == dockPage) {
                                        val relIndex = mainPagerState.currentPage - pageOffsetStart
                                        if (relIndex in 0 until pageItems.size && !listState.isScrollInProgress) {
                                            listState.animateScrollToItem(relIndex)
                                        }
                                    }
                                }

                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    // Inner Dial Strip bounded strictly within this page (Tightly grouped 50dp items)
                                    LazyRow(
                                        state = listState,
                                        flingBehavior = snapFlingBehavior,
                                        contentPadding = PaddingValues(horizontal = sidePaddingDp),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        itemsIndexed(pageItems) { relIndex, item ->
                                            val globalIndex = pageOffsetStart + relIndex
                                            val isSelected = mainPagerState.currentPage == globalIndex

                                            // 2. Inactive icons: scale = 0.85f, alpha = 0.60f
                                            val scale by animateFloatAsState(
                                                targetValue = if (isSelected) 1.0f else 0.85f,
                                                animationSpec = spring(dampingRatio = 0.7f),
                                                label = "scale"
                                            )
                                            val alpha by animateFloatAsState(
                                                targetValue = if (isSelected) 1.0f else 0.60f,
                                                label = "alpha"
                                            )
                                            val pillBg by animateColorAsState(
                                                targetValue = if (isSelected) Color.White.copy(alpha = 0.14f) else Color.Transparent,
                                                animationSpec = tween(200),
                                                label = "pillBg"
                                            )
                                            val iconTint by animateColorAsState(
                                                targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.75f),
                                                animationSpec = tween(200),
                                                label = "iconTint"
                                            )

                                            Column(
                                                modifier = Modifier
                                                    .width(itemWidthDp)
                                                    .scale(scale)
                                                    .alpha(alpha)
                                                    .clickable {
                                                        coroutineScope.launch {
                                                            mainPagerState.animateScrollToPage(globalIndex)
                                                        }
                                                    }
                                                    .padding(vertical = 2.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center
                                            ) {
                                                // Circle active highlight container around the icon (38.dp size)
                                                Box(
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .clip(CircleShape)
                                                        .background(pillBg),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        painter = painterResource(item.iconRes),
                                                        contentDescription = item.title,
                                                        modifier = Modifier.size(20.dp),
                                                        tint = iconTint
                                                    )
                                                }

                                                if (isSelected) {
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = item.title,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = MaterialTheme.colorScheme.primary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        textAlign = TextAlign.Center
                                                    )
                                                } else {
                                                    Spacer(modifier = Modifier.height(2.dp))
                                                    Text(
                                                        text = "",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            // Integrated Page Dots Indicator INSIDE the Center Floating Island Dock
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(3) { index ->
                                    val active = dockPagerState.currentPage == index
                                    val width by animateFloatAsState(targetValue = if (active) 14f else 5f, label = "dotWidth")
                                    val color by animateColorAsState(
                                        targetValue = if (active) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.30f),
                                        label = "dotColor"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .height(5.dp)
                                            .width(width.dp)
                                            .clip(CircleShape)
                                            .background(color)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Modal Bottom Sheet Search Drawer
        if (showSearchSheet) {
            ModalBottomSheet(
                onDismissRequest = {
                    showSearchSheet = false
                    searchQuery = ""
                },
                sheetState = sheetState,
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "Buscar en Ajustes",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Escribe para buscar (ej. vibración, idioma, copia)...") },
                        leadingIcon = {
                            Icon(
                                painter = painterResource(R.drawable.sym_keyboard_search_rounded),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp)
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    val filteredPages = pages.filterIndexed { _, item ->
                        searchQuery.isBlank() ||
                                item.title.contains(searchQuery, ignoreCase = true) ||
                                item.description.contains(searchQuery, ignoreCase = true)
                    }

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp)
                    ) {
                        items(filteredPages) { item ->
                            val targetIndex = pages.indexOf(item)
                            Preference(
                                name = item.title,
                                description = item.description,
                                icon = item.iconRes,
                                onClick = {
                                    coroutineScope.launch {
                                        mainPagerState.animateScrollToPage(targetIndex)
                                        sheetState.hide()
                                        showSearchSheet = false
                                        searchQuery = ""
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview
@Composable
private fun PreviewScreen() {
    initPreview(LocalContext.current)
    Theme(previewDark) {
        Surface {
            MainSettingsScreen({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
        }
    }
}
