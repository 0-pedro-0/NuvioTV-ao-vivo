@file:OptIn(ExperimentalTvMaterial3Api::class, androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.nuvio.tv.ui.screens.tvchannels

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Border
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.domain.model.AdultChannelDetector
import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.domain.model.TvChannelItem
import com.nuvio.tv.ui.components.BrandWordmark
import com.nuvio.tv.ui.components.LoadingIndicator
import com.nuvio.tv.ui.screens.tvchannels.components.TvAddonsSelectionDialog
import com.nuvio.tv.ui.screens.tvchannels.components.TvChannelFullscreenHud
import com.nuvio.tv.ui.screens.tvchannels.components.TvChannelListItem
import com.nuvio.tv.ui.screens.tvchannels.components.TvChannelPreviewPanel
import com.nuvio.tv.ui.screens.tvchannels.components.TvChannelScheduleDialog
import com.nuvio.tv.ui.screens.tvchannels.components.TvEpgGridGuide
import com.nuvio.tv.ui.theme.NuvioTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val DarkCinemaBg = Color(0xFF0B0D14)
private val TopControlBg = Color(0xFF141926)
private val AccentCyan = Color(0xFF38BDF8)

@Composable
fun TvChannelsScreen(
    viewModel: TvChannelsViewModel = hiltViewModel(),
    onWatchFullscreenInMainPlayer: ((TvChannelItem, Stream) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val keyboardController = LocalSoftwareKeyboardController.current

    // Relógio leve de 30s para manter barras de progresso e minutos restantes do EPG atualizados
    var nowEpochMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            nowEpochMs = System.currentTimeMillis()
        }
    }

    // Estado do modo de visualização: Grade EPG vs Lista Split-Screen
    var isEpgGridMode by rememberSaveable { mutableStateOf(false) }

    // Estado da barra de busca compacta (sem busca por voz)
    var searchQuery by rememberSaveable { mutableStateOf(state.searchQuery) }
    var isEditingSearch by rememberSaveable { mutableStateOf(false) }
    var hasFocusedSearchField by remember { mutableStateOf(false) }
    var isSearchBoxFocused by remember { mutableStateOf(false) }

    // FocusRequesters para navegação D-pad fluida
    val searchInputFocusRequester = remember { FocusRequester() }
    val activeSearchInputFocusRequester = remember { FocusRequester() }
    val clearSearchFocusRequester = remember { FocusRequester() }
    val gradeEpgFocusRequester = remember { FocusRequester() }
    val addonsFocusRequester = remember { FocusRequester() }
    val refreshFocusRequester = remember { FocusRequester() }
    val categoriesContainerFocusRequester = remember { FocusRequester() }
    val channelListContainerFocusRequester = remember { FocusRequester() }
    val channelFocusRequesters = remember { mutableMapOf<Int, FocusRequester>() }
    val previewPanelFocusRequester = remember { FocusRequester() }

    val categoryListState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var lastFocusedCategoryIndex by rememberSaveable { mutableIntStateOf(0) }
    var lastFocusedChannelIndex by rememberSaveable { mutableIntStateOf(0) }

    BackHandler(enabled = isEditingSearch) {
        keyboardController?.hide()
        isEditingSearch = false
        runCatching { searchInputFocusRequester.requestFocus() }
    }

    BackHandler(enabled = isEpgGridMode) {
        isEpgGridMode = false
        coroutineScope.launch {
            kotlinx.coroutines.yield()
            val focused = runCatching { gradeEpgFocusRequester.requestFocus() }.isSuccess
            if (!focused) {
                runCatching { channelListContainerFocusRequester.requestFocus() }
            }
        }
    }

    LaunchedEffect(isEditingSearch) {
        if (isEditingSearch) {
            hasFocusedSearchField = false
            for (attempt in 0..4) {
                kotlinx.coroutines.yield()
                try {
                    activeSearchInputFocusRequester.requestFocus()
                    keyboardController?.show()
                    break
                } catch (_: Exception) {
                    delay(20L)
                }
            }
        } else {
            hasFocusedSearchField = false
        }
    }

    // 1. Modo Tela Cheia Integrado com Zapping D-pad e Gaveta Lateral
    if (state.isFullscreen) {
        val eligibleChannels = remember(state.allChannels, state.hideAdultChannels) {
            if (state.hideAdultChannels) {
                state.allChannels.filter { !AdultChannelDetector.isAdult(it) }
            } else {
                state.allChannels
            }
        }
        val favoritesLabel = stringResource(R.string.tv_channels_favorites)
        val hudCategories = remember(state.categories, state.favoriteKeys, favoritesLabel) {
            (if (state.favoriteKeys.isNotEmpty()) listOf(favoritesLabel) else emptyList()) + state.categories
        }

        TvChannelFullscreenHud(
            channel = state.playingChannel ?: state.previewChannel,
            streams = state.previewStreams,
            selectedStreamIndex = state.selectedStreamIndex,
            playerPool = viewModel.playerPool,
            allChannels = eligibleChannels,
            categories = hudCategories,
            hideAdultChannels = state.hideAdultChannels,
            isLoading = state.isLoadingPreview,
            errorMessage = state.previewErrorMessage,
            onSelectChannel = { ch ->
                viewModel.onChannelClicked(ch, openFullscreen = true)
            },
            onExitFullscreen = { viewModel.setFullscreen(false) },
            onNextChannel = { viewModel.selectNextChannel() },
            onPreviousChannel = { viewModel.selectPreviousChannel() }
        )
        return
    }

    // 2. Modo Grade EPG Completa
    if (isEpgGridMode) {
        TvEpgGridGuide(
            channels = state.filteredChannels,
            selectedChannel = state.playingChannel ?: state.previewChannel,
            onSelectChannel = { ch, fullscreen ->
                viewModel.onChannelClicked(ch, openFullscreen = fullscreen)
            },
            onBackToList = {
                isEpgGridMode = false
                coroutineScope.launch {
                    kotlinx.coroutines.yield()
                    val focused = runCatching { gradeEpgFocusRequester.requestFocus() }.isSuccess
                    if (!focused) {
                        runCatching { channelListContainerFocusRequester.requestFocus() }
                    }
                }
            }
        )
        return
    }

    val allLabel = stringResource(R.string.tv_channels_category_all)
    val favoritesLabel = stringResource(R.string.tv_channels_favorites)
    val categories = remember(allLabel, favoritesLabel, state.favoriteKeys.size, state.categories) {
        listOf(allLabel) +
            (if (state.favoriteKeys.isNotEmpty()) listOf(favoritesLabel) else emptyList()) +
            state.categories
    }

    val selectedCategoryIndex = remember(categories, state.selectedCategory) {
        val idx = categories.indexOfFirst { cat ->
            val isAll = cat == allLabel || cat.equals("todos", ignoreCase = true) || cat.equals("all", ignoreCase = true)
            val isFavCat = cat == favoritesLabel || cat.equals("favoritos", ignoreCase = true) || cat.equals("favorites", ignoreCase = true)
            when {
                isAll -> state.selectedCategory.isBlank()
                isFavCat -> state.selectedCategory.equals("favoritos", ignoreCase = true) || state.selectedCategory.equals("favorites", ignoreCase = true) || state.selectedCategory.equals(favoritesLabel, ignoreCase = true)
                else -> state.selectedCategory.equals(cat, ignoreCase = true)
            }
        }
        if (idx >= 0) idx else 0
    }

    val categoryFocusRequesters = remember(categories.size) {
        List(categories.size) { FocusRequester() }
    }

    val focusChannelList: () -> Unit = remember(channelListContainerFocusRequester) {
        {
            runCatching { channelListContainerFocusRequester.requestFocus() }
        }
    }

    LaunchedEffect(state.selectedCategory) {
        lastFocusedChannelIndex = 0
        channelFocusRequesters.clear()
        runCatching { listState.scrollToItem(0) }
    }

    // 3. Tela Principal Dark Cinema (Topo unificado em 1 linha + Categorias slim + Split-Screen amplo)
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(DarkCinemaBg)
            .padding(horizontal = 20.dp, vertical = 10.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // LINHA 1 UNIFICADA: Logo Nuvio TV V1 + Busca Compacta + Grade EPG + Addons + Atualizar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Marca Nuvio TV + contador discreto
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BrandWordmark(
                        modifier = Modifier.height(26.dp),
                        contentDescription = stringResource(R.string.app_name),
                        drawableOverride = R.drawable.app_logo_wordmark
                    )
                    if (state.totalChannelsCount > 0) {
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(16.dp)
                                .background(Color.White.copy(alpha = 0.14f))
                        )
                        Text(
                            text = stringResource(R.string.settings_tv_channels_channels_count, state.filteredChannelsCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF94A3B8),
                            fontSize = 11.5.sp
                        )
                    }
                }

                // Controles compactos integrados na mesma linha (sem microfone/voz)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!isEditingSearch) {
                        Surface(
                            onClick = { isEditingSearch = true },
                            modifier = Modifier
                                .width(205.dp)
                                .height(36.dp)
                                .focusRequester(searchInputFocusRequester)
                                .focusProperties {
                                    right = if (searchQuery.isNotEmpty()) clearSearchFocusRequester else gradeEpgFocusRequester
                                    down = categoriesContainerFocusRequester
                                }
                                .onFocusChanged { isSearchBoxFocused = it.isFocused }
                                .onPreviewKeyEvent { keyEvent ->
                                    if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                                        when (keyEvent.nativeKeyEvent.keyCode) {
                                            KeyEvent.KEYCODE_DPAD_CENTER,
                                            KeyEvent.KEYCODE_ENTER,
                                            KeyEvent.KEYCODE_NUMPAD_ENTER -> {
                                                isEditingSearch = true
                                                true
                                            }
                                            KeyEvent.KEYCODE_DPAD_DOWN -> {
                                                runCatching { categoriesContainerFocusRequester.requestFocus() }
                                                true
                                            }
                                            else -> false
                                        }
                                    } else false
                                },
                            shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(8.dp)),
                            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.0f),
                            colors = ClickableSurfaceDefaults.colors(
                                containerColor = TopControlBg,
                                focusedContainerColor = Color(0xFF1C2538)
                            ),
                            border = ClickableSurfaceDefaults.border(
                                border = Border(
                                    border = BorderStroke(
                                        1.dp,
                                        if (searchQuery.isNotEmpty()) AccentCyan.copy(alpha = 0.5f) else Color.White.copy(alpha = 0.10f)
                                    ),
                                    shape = RoundedCornerShape(8.dp)
                                ),
                                focusedBorder = Border(
                                    border = BorderStroke(1.8.dp, AccentCyan),
                                    shape = RoundedCornerShape(8.dp)
                                )
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = if (isSearchBoxFocused || searchQuery.isNotEmpty()) AccentCyan else Color(0xFF94A3B8),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (searchQuery.isNotEmpty()) searchQuery else stringResource(R.string.tv_channels_search_hint),
                                    color = if (searchQuery.isNotEmpty()) Color.White else Color(0xFF94A3B8),
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { newQuery ->
                                searchQuery = newQuery
                                viewModel.setSearchQuery(newQuery)
                            },
                            modifier = Modifier
                                .width(240.dp)
                                .focusRequester(activeSearchInputFocusRequester)
                                .focusProperties {
                                    right = if (searchQuery.isNotEmpty()) clearSearchFocusRequester else gradeEpgFocusRequester
                                    down = categoriesContainerFocusRequester
                                }
                                .onFocusChanged { focusState ->
                                    if (focusState.isFocused) {
                                        hasFocusedSearchField = true
                                    } else if (hasFocusedSearchField && isEditingSearch) {
                                        isEditingSearch = false
                                        keyboardController?.hide()
                                    }
                                }
                                .onPreviewKeyEvent { keyEvent ->
                                    if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                                        when (keyEvent.nativeKeyEvent.keyCode) {
                                            KeyEvent.KEYCODE_ENTER,
                                            KeyEvent.KEYCODE_NUMPAD_ENTER,
                                            KeyEvent.KEYCODE_BACK -> {
                                                keyboardController?.hide()
                                                isEditingSearch = false
                                                runCatching { searchInputFocusRequester.requestFocus() }
                                                return@onPreviewKeyEvent true
                                            }
                                            KeyEvent.KEYCODE_DPAD_DOWN -> {
                                                keyboardController?.hide()
                                                isEditingSearch = false
                                                runCatching { categoriesContainerFocusRequester.requestFocus() }
                                                return@onPreviewKeyEvent true
                                            }
                                        }
                                    }
                                    false
                                },
                            keyboardOptions = KeyboardOptions.Default.copy(
                                imeAction = ImeAction.Search,
                                autoCorrectEnabled = false
                            ),
                            keyboardActions = KeyboardActions(
                                onSearch = {
                                    keyboardController?.hide()
                                    isEditingSearch = false
                                    runCatching { searchInputFocusRequester.requestFocus() }
                                }
                            ),
                            singleLine = true,
                            shape = RoundedCornerShape(8.dp),
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.tv_channels_search_hint),
                                    color = Color(0xFF94A3B8),
                                    fontSize = 11.5.sp
                                )
                            },
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = TopControlBg,
                                unfocusedContainerColor = TopControlBg,
                                focusedIndicatorColor = AccentCyan,
                                unfocusedIndicatorColor = Color.White.copy(alpha = 0.14f),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                cursorColor = AccentCyan
                            )
                        )
                    }

                    if (searchQuery.isNotEmpty()) {
                        var isClearFocused by remember { mutableStateOf(false) }
                        IconButton(
                            onClick = {
                                searchQuery = ""
                                viewModel.setSearchQuery("")
                                isEditingSearch = false
                                runCatching { searchInputFocusRequester.requestFocus() }
                            },
                            modifier = Modifier
                                .focusRequester(clearSearchFocusRequester)
                                .focusProperties {
                                    left = if (isEditingSearch) activeSearchInputFocusRequester else searchInputFocusRequester
                                    right = gradeEpgFocusRequester
                                    down = categoriesContainerFocusRequester
                                }
                                .onFocusChanged { isClearFocused = it.isFocused }
                                .size(36.dp)
                                .border(
                                    width = if (isClearFocused) 1.8.dp else 1.dp,
                                    color = if (isClearFocused) AccentCyan else Color.White.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .background(TopControlBg, RoundedCornerShape(8.dp))
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Limpar busca",
                                tint = if (isClearFocused) Color.White else Color(0xFF94A3B8),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    // Botão Grade EPG
                    Button(
                        onClick = { isEpgGridMode = !isEpgGridMode },
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .focusRequester(gradeEpgFocusRequester)
                            .focusProperties {
                                left = if (searchQuery.isNotEmpty()) clearSearchFocusRequester else searchInputFocusRequester
                                right = addonsFocusRequester
                                down = categoriesContainerFocusRequester
                            }
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                                    keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                                ) {
                                    runCatching { categoriesContainerFocusRequester.requestFocus() }
                                    return@onPreviewKeyEvent true
                                }
                                false
                            },
                        shape = ButtonDefaults.shape(shape = RoundedCornerShape(8.dp)),
                        colors = ButtonDefaults.colors(
                            containerColor = TopControlBg,
                            contentColor = Color(0xFFE2E8F0),
                            focusedContainerColor = Color.White,
                            focusedContentColor = Color.Black
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (isEpgGridMode) Icons.Rounded.ViewList else Icons.Rounded.GridView,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isEpgGridMode) stringResource(R.string.tv_channels_mode_list) else stringResource(R.string.tv_channels_mode_epg),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Botão Addons
                    Button(
                        onClick = { viewModel.setAddonsDialogVisible(true) },
                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .focusRequester(addonsFocusRequester)
                            .focusProperties {
                                left = gradeEpgFocusRequester
                                right = refreshFocusRequester
                                down = categoriesContainerFocusRequester
                            }
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                                    keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                                ) {
                                    runCatching { categoriesContainerFocusRequester.requestFocus() }
                                    return@onPreviewKeyEvent true
                                }
                                false
                            },
                        shape = ButtonDefaults.shape(shape = RoundedCornerShape(8.dp)),
                        colors = ButtonDefaults.colors(
                            containerColor = TopControlBg,
                            contentColor = Color(0xFFE2E8F0),
                            focusedContainerColor = Color.White,
                            focusedContentColor = Color.Black
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Extension,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = stringResource(R.string.tv_channels_addons_count, state.selectedAddonUrls.size),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    // Botão Atualizar
                    Button(
                        onClick = { viewModel.refresh() },
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp),
                        modifier = Modifier
                            .height(36.dp)
                            .focusRequester(refreshFocusRequester)
                            .focusProperties {
                                left = addonsFocusRequester
                                down = categoriesContainerFocusRequester
                            }
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                                    keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_DOWN
                                ) {
                                    runCatching { categoriesContainerFocusRequester.requestFocus() }
                                    return@onPreviewKeyEvent true
                                }
                                false
                            },
                        shape = ButtonDefaults.shape(shape = RoundedCornerShape(8.dp)),
                        colors = ButtonDefaults.colors(
                            containerColor = TopControlBg,
                            contentColor = Color(0xFFE2E8F0),
                            focusedContainerColor = Color.White,
                            focusedContentColor = Color.Black
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.tv_channels_refresh),
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(7.dp))

            // LINHA 2 SLIM: Faixa de Categorias
            LazyRow(
                state = categoryListState,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(categoriesContainerFocusRequester)
                    .focusRestorer(categoryFocusRequesters.getOrNull(selectedCategoryIndex) ?: FocusRequester.Default),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(categories) { index, cat ->
                    val isAll = cat == allLabel || cat.equals("todos", ignoreCase = true) || cat.equals("all", ignoreCase = true)
                    val isFavCat = cat == favoritesLabel || cat.equals("favoritos", ignoreCase = true) || cat.equals("favorites", ignoreCase = true)
                    val isSelected = when {
                        isAll -> state.selectedCategory.isBlank()
                        isFavCat -> state.selectedCategory.equals("favoritos", ignoreCase = true) || state.selectedCategory.equals("favorites", ignoreCase = true) || state.selectedCategory.equals(favoritesLabel, ignoreCase = true)
                        else -> state.selectedCategory.equals(cat, ignoreCase = true)
                    }
                    var isCatFocused by remember { mutableStateOf(false) }

                    Button(
                        onClick = {
                            val target = when {
                                isAll -> ""
                                isFavCat -> "Favoritos"
                                else -> cat
                            }
                            viewModel.selectCategory(target)
                        },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier
                            .height(30.dp)
                            .focusRequester(categoryFocusRequesters.getOrElse(index) { FocusRequester() })
                            .focusProperties {
                                up = searchInputFocusRequester
                                if (state.filteredChannels.isNotEmpty()) {
                                    down = channelListContainerFocusRequester
                                }
                            }
                            .onFocusChanged {
                                isCatFocused = it.isFocused
                                if (it.isFocused) {
                                    lastFocusedCategoryIndex = index
                                }
                            },
                        shape = ButtonDefaults.shape(shape = RoundedCornerShape(16.dp)),
                        colors = ButtonDefaults.colors(
                            containerColor = if (isSelected) AccentCyan else TopControlBg,
                            contentColor = if (isSelected) Color(0xFF0B0D14) else Color(0xFFCBD5E1),
                            focusedContainerColor = Color.White,
                            focusedContentColor = Color.Black
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val textColor = when {
                                isCatFocused -> Color.Black
                                isSelected -> Color(0xFF0B0D14)
                                else -> Color(0xFFE2E8F0)
                            }
                            if (isFavCat) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = when {
                                        isCatFocused -> Color.Black
                                        isSelected -> Color(0xFF0B0D14)
                                        else -> Color(0xFFFFD700)
                                    },
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = cat,
                                color = textColor,
                                fontSize = 11.5.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // ÁREA SPLIT-SCREEN AMPLA: 6–7 Canais à Esquerda + Vídeo/EPG Completo à Direita
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1.05f)
                        .fillMaxHeight()
                ) {
                    when {
                        state.selectedAddonUrls.isEmpty() -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Rounded.Extension,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.3f),
                                        modifier = Modifier.size(46.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = stringResource(R.string.tv_channels_no_addons_selected),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.tv_channels_no_addons_selected_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.6f)
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Button(
                                        onClick = { viewModel.setAddonsDialogVisible(true) },
                                        shape = ButtonDefaults.shape(shape = RoundedCornerShape(8.dp)),
                                        colors = ButtonDefaults.colors(
                                            containerColor = AccentCyan,
                                            contentColor = Color(0xFF0B0D14),
                                            focusedContainerColor = Color.White,
                                            focusedContentColor = Color.Black
                                        )
                                    ) {
                                        Text(text = stringResource(R.string.tv_channels_manage_addons_modal_title), fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }

                        state.isLoadingChannels && state.allChannels.isEmpty() -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    LoadingIndicator(modifier = Modifier.size(40.dp))
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = stringResource(R.string.tv_channels_loading_channels),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.6f)
                                    )
                                }
                            }
                        }

                        state.filteredChannels.isEmpty() -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tv,
                                        contentDescription = null,
                                        tint = Color.White.copy(alpha = 0.3f),
                                        modifier = Modifier.size(46.dp)
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        text = stringResource(R.string.tv_channels_empty_no_channels),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.tv_channels_empty_no_channels_desc),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.6f)
                                    )
                                }
                            }
                        }

                        else -> {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .focusRequester(channelListContainerFocusRequester)
                                    .focusRestorer(),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                itemsIndexed(
                                    items = state.filteredChannels,
                                    key = { _, channel -> channel.stableKey() }
                                ) { channelIndex, channel ->
                                    val isSelected = state.previewChannel?.stableKey() == channel.stableKey()
                                    val isPlaying = state.playingChannel?.stableKey() == channel.stableKey() &&
                                        state.isPreviewPlaybackActive
                                    val itemRequester = channelFocusRequesters.getOrPut(channelIndex) { FocusRequester() }

                                    TvChannelListItem(
                                        channel = channel,
                                        isSelected = isSelected,
                                        isPlaying = isPlaying,
                                        nowEpochMs = nowEpochMs,
                                        modifier = Modifier
                                            .focusRequester(itemRequester)
                                            .focusProperties {
                                                if (channelIndex == 0) {
                                                    up = categoriesContainerFocusRequester
                                                }
                                                right = previewPanelFocusRequester
                                            }
                                            .onPreviewKeyEvent { keyEvent ->
                                                if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                                                    keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_RIGHT
                                                ) {
                                                    runCatching { previewPanelFocusRequester.requestFocus() }
                                                    return@onPreviewKeyEvent true
                                                }
                                                false
                                            },
                                        onFocused = {
                                            lastFocusedChannelIndex = channelIndex
                                            viewModel.onChannelFocused(channel)
                                        },
                                        onClick = {
                                            // 1º clique troca a prévia para este canal; 2º clique no mesmo canal já tocando abre Tela Cheia
                                            viewModel.onChannelClicked(channel, openFullscreen = false)
                                        },
                                        onLongClick = {
                                            viewModel.toggleFavorite(channel)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Painel Direito: Player contínuo + Ações em 1 linha + Qualidades + EPG sempre visível
                val inspectedChannel = state.previewChannel ?: state.playingChannel
                TvChannelPreviewPanel(
                    channel = inspectedChannel,
                    playingChannel = state.playingChannel,
                    streams = state.previewStreams,
                    selectedStreamIndex = state.selectedStreamIndex,
                    selectedVariantIndex = state.selectedVariantIndex,
                    isLoading = state.isLoadingPreview,
                    errorMessage = state.previewErrorMessage,
                    playerPool = viewModel.playerPool,
                    isPreviewActive = state.isPreviewPlaybackActive,
                    nowEpochMs = nowEpochMs,
                    panelFocusRequester = previewPanelFocusRequester,
                    onRequestChannelListFocus = focusChannelList,
                    onStartPlayback = {
                        inspectedChannel?.let { viewModel.startChannelPreviewPlayback(it) }
                    },
                    onWatchFullscreen = {
                        val activeTarget = state.playingChannel ?: inspectedChannel
                        val activeStream = state.activeStream
                        if (onWatchFullscreenInMainPlayer != null && activeTarget != null && activeStream != null && state.isPreviewPlaybackActive) {
                            onWatchFullscreenInMainPlayer(activeTarget, activeStream)
                        } else {
                            if (!state.isPreviewPlaybackActive && activeTarget != null) {
                                viewModel.startChannelPreviewPlayback(activeTarget)
                            }
                            viewModel.setFullscreen(true)
                        }
                    },
                    onToggleFavorite = {
                        inspectedChannel?.let { viewModel.toggleFavorite(it) }
                    },
                    onOpenSchedule = {
                        viewModel.setScheduleDialogVisible(true)
                    },
                    onStreamSelected = { idx ->
                        viewModel.selectStreamIndex(idx)
                    },
                    onVariantSelected = { variantIdx ->
                        inspectedChannel?.let { viewModel.selectVariant(it, variantIdx) }
                    },
                    onPlaybackErrorFallback = {
                        viewModel.tryFallbackOnPlaybackError()
                    },
                    modifier = Modifier
                        .weight(1.0f)
                        .fillMaxHeight()
                )
            }
        }
    }

    // Diálogos Modais
    TvAddonsSelectionDialog(
        visible = state.isAddonsDialogVisible,
        addons = state.availableAddons,
        onToggleAddon = viewModel::toggleAddonSelection,
        onSelectAll = viewModel::selectAllAddons,
        onClearAll = viewModel::deselectAllAddons,
        onDismiss = { viewModel.setAddonsDialogVisible(false) }
    )

    TvChannelScheduleDialog(
        visible = state.isScheduleDialogVisible,
        channel = state.previewChannel ?: state.playingChannel,
        onOpenFullGuide = {
            viewModel.setScheduleDialogVisible(false)
            isEpgGridMode = true
        },
        onDismiss = { viewModel.setScheduleDialogVisible(false) }
    )
}
