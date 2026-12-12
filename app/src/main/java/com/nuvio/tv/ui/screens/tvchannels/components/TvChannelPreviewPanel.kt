package com.nuvio.tv.ui.screens.tvchannels.components

import android.view.KeyEvent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Button
import androidx.tv.material3.ButtonDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.nuvio.tv.R
import com.nuvio.tv.core.player.TvChannelPreviewPlayerPool
import com.nuvio.tv.domain.model.Stream
import com.nuvio.tv.domain.model.TvChannelGrouper
import com.nuvio.tv.domain.model.TvChannelItem
import com.nuvio.tv.domain.model.playableTvUrl
import com.nuvio.tv.ui.components.LoadingIndicator
import com.nuvio.tv.ui.theme.NuvioTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val PanelSurfaceBg = Color(0xFF111522)
private val EpgCardBg = Color(0xFF161C2E)
private val AccentCyan = Color(0xFF38BDF8)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TvChannelPreviewPanel(
    channel: TvChannelItem?,
    playingChannel: TvChannelItem? = channel,
    streams: List<Stream>,
    selectedStreamIndex: Int,
    selectedVariantIndex: Int = 0,
    isLoading: Boolean,
    errorMessage: String?,
    playerPool: TvChannelPreviewPlayerPool,
    isPreviewActive: Boolean = true,
    nowEpochMs: Long = System.currentTimeMillis(),
    onStartPlayback: () -> Unit = {},
    onWatchFullscreen: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenSchedule: () -> Unit,
    onStreamSelected: (Int) -> Unit,
    onVariantSelected: (Int) -> Unit = {},
    onPlaybackErrorFallback: () -> Unit = {},
    onRequestChannelListFocus: (() -> Unit)? = null,
    panelFocusRequester: FocusRequester? = null,
    modifier: Modifier = Modifier
) {
    val activeStream = streams.getOrNull(selectedStreamIndex)
    val playableUrl = activeStream?.playableTvUrl
    val streamHeaders = activeStream?.behaviorHints?.proxyHeaders?.request
    var playbackError by remember(playableUrl) { mutableStateOf<String?>(null) }
    var showTransientLivePill by remember(playableUrl) { mutableStateOf(false) }

    LaunchedEffect(playableUrl, isPreviewActive) {
        if (isPreviewActive && !playableUrl.isNullOrBlank()) {
            showTransientLivePill = true
            delay(3_000L)
            showTransientLivePill = false
        } else {
            showTransientLivePill = false
        }
    }

    val displayChannel = channel ?: playingChannel
    val isBrowsingOtherChannel = playingChannel != null &&
        displayChannel != null &&
        playingChannel.stableKey() != displayChannel.stableKey() &&
        isPreviewActive

    Column(
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(14.dp))
            .background(PanelSurfaceBg)
            .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
            .padding(11.dp)
    ) {
        if (displayChannel == null) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Rounded.Tv,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.25f),
                        modifier = Modifier.size(52.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.tv_channels_select_channel_preview),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.55f)
                    )
                }
            }
            return
        }

        // 1. Player de Vídeo 16:9 (SEM selo vermelho fixo sobre o placar!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.Black)
                .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (isPreviewActive && !playableUrl.isNullOrBlank()) {
                TvChannelPreviewPlayer(
                    streamUrl = playableUrl,
                    playerPool = playerPool,
                    isPlaying = playbackError == null,
                    headers = streamHeaders,
                    onError = { err ->
                        playbackError = err
                        onPlaybackErrorFallback()
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else if (isLoading) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    LoadingIndicator(modifier = Modifier.size(34.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.tv_channels_preview_loading),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 11.sp
                    )
                }
            } else {
                // Card inicial antes do primeiro clique
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(onClick = onStartPlayback)
                        .onPreviewKeyEvent { keyEvent ->
                            if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                                keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                            ) {
                                if (onRequestChannelListFocus != null) {
                                    onRequestChannelListFocus()
                                    return@onPreviewKeyEvent true
                                }
                            }
                            false
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val backdropUrl = displayChannel.poster ?: displayChannel.logo
                    if (!backdropUrl.isNullOrBlank()) {
                        val backdropCtx = LocalContext.current
                        val backdropReq = remember(backdropUrl, backdropCtx) {
                            ImageRequest.Builder(backdropCtx)
                                .data(backdropUrl)
                                .size(480, 270)
                                .build()
                        }
                        AsyncImage(
                            model = backdropReq,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black)
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.72f))
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(CircleShape)
                                .background(AccentCyan.copy(alpha = 0.9f))
                                .border(2.dp, Color.White.copy(alpha = 0.4f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Reproduzir Prévia",
                                tint = Color(0xFF0B0D14),
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.tv_channels_click_to_play),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            fontSize = 11.sp
                        )
                    }
                }
            }

            // Pill transitório discreto no canto inferior esquerdo (some após 3s para não cobrir placar)
            androidx.compose.animation.AnimatedVisibility(
                visible = showTransientLivePill,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(8.dp)
            ) {
                val activePlayingName = playingChannel?.name
                val activeQuality = playingChannel?.variants?.getOrNull(selectedVariantIndex)?.qualityLabel
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.75f))
                        .border(1.dp, AccentCyan.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF34D399))
                    )
                    Text(
                        text = if (!activePlayingName.isNullOrBlank() && !activeQuality.isNullOrBlank() && activeQuality != "Padrão") {
                            "$activePlayingName • $activeQuality"
                        } else {
                            activePlayingName ?: stringResource(R.string.tv_channels_live_badge)
                        },
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }

            // Quando o usuário navega por outro canal enquanto o anterior continua tocando
            if (isBrowsingOtherChannel && playingChannel != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.78f))
                        .border(1.dp, AccentCyan.copy(alpha = 0.45f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "Tocando: ${playingChannel.name}",
                        color = AccentCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }

            // Exibição de erro caso todas as rotas falhem
            val hasMoreVariants = (playingChannel?.variants?.size ?: 0) > selectedVariantIndex + 1
            if (playbackError != null && streams.size <= 1 && !hasMoreVariants) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.78f))
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = stringResource(R.string.tv_channels_stream_unavailable),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = playbackError ?: errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            fontSize = 10.sp,
                            color = Color.White.copy(alpha = 0.65f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // 2. Cabeçalho do Canal + Botões Rápidos na MESMA Linha (libera espaço para EPG visível!)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val logoUrl = displayChannel.displayLogo
            if (!logoUrl.isNullOrBlank()) {
                val logoCtx = LocalContext.current
                val logoReq = remember(logoUrl, logoCtx) {
                    ImageRequest.Builder(logoCtx)
                        .data(logoUrl)
                        .size(96, 96)
                        .build()
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(Color(0xFF1B2030))
                        .padding(3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = logoReq,
                        contentDescription = displayChannel.name,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = displayChannel.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = TvChannelGrouper.formatSourceSubtitle(displayChannel.addonName, displayChannel.catalogName),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF94A3B8),
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Botões compactos alinhados à direita
            var isFullscreenFocused by remember { mutableStateOf(false) }
            Button(
                onClick = onWatchFullscreen,
                shape = ButtonDefaults.shape(shape = RoundedCornerShape(7.dp)),
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 5.dp),
                colors = ButtonDefaults.colors(
                    containerColor = Color.White.copy(alpha = 0.14f),
                    focusedContainerColor = Color.White,
                    focusedContentColor = Color.Black
                ),
                modifier = (if (panelFocusRequester != null) Modifier.focusRequester(panelFocusRequester) else Modifier)
                    .height(32.dp)
                    .onFocusChanged { isFullscreenFocused = it.isFocused }
                    .onPreviewKeyEvent { keyEvent ->
                        if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                            keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                        ) {
                            if (onRequestChannelListFocus != null) {
                                onRequestChannelListFocus()
                                return@onPreviewKeyEvent true
                            }
                        }
                        false
                    }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Fullscreen,
                        contentDescription = null,
                        tint = if (isFullscreenFocused) Color.Black else Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.tv_channels_fullscreen_button),
                        color = if (isFullscreenFocused) Color.Black else Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            var isFavFocused by remember { mutableStateOf(false) }
            Button(
                onClick = onToggleFavorite,
                shape = ButtonDefaults.shape(shape = RoundedCornerShape(7.dp)),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                colors = ButtonDefaults.colors(
                    containerColor = if (displayChannel.isFavorite) Color(0xFFFFD700).copy(alpha = 0.18f) else Color.White.copy(alpha = 0.10f),
                    focusedContainerColor = Color.White,
                    focusedContentColor = Color.Black
                ),
                modifier = Modifier
                    .height(32.dp)
                    .onFocusChanged { isFavFocused = it.isFocused }
            ) {
                val starTint = when {
                    isFavFocused -> if (displayChannel.isFavorite) Color(0xFFB45309) else Color.Black
                    displayChannel.isFavorite -> Color(0xFFFFD700)
                    else -> Color.White
                }
                Icon(
                    imageVector = if (displayChannel.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                    contentDescription = stringResource(R.string.tv_channels_favorite_button),
                    tint = starTint,
                    modifier = Modifier.size(15.dp)
                )
            }

            var isScheduleFocused by remember { mutableStateOf(false) }
            Button(
                onClick = onOpenSchedule,
                shape = ButtonDefaults.shape(shape = RoundedCornerShape(7.dp)),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 5.dp),
                colors = ButtonDefaults.colors(
                    containerColor = Color.White.copy(alpha = 0.10f),
                    focusedContainerColor = Color.White,
                    focusedContentColor = Color.Black
                ),
                modifier = Modifier
                    .height(32.dp)
                    .onFocusChanged { isScheduleFocused = it.isFocused }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = if (isScheduleFocused) Color.Black else Color.White,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.tv_channels_guide_button),
                        color = if (isScheduleFocused) Color.Black else Color.White,
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        // 3. Seletor Rápido de Qualidades Agrupadas (4K / FHD / H265 / HD / SD) ou Fontes
        val variants = displayChannel.variants
        val isDisplayPlaying = playingChannel?.stableKey() == displayChannel.stableKey() && isPreviewActive
        if (variants.size > 1) {
            Spacer(modifier = Modifier.height(7.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Qualidade:",
                    fontSize = 10.5.sp,
                    color = Color(0xFF94A3B8)
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    itemsIndexed(variants) { idx, variant ->
                        val isSel = isDisplayPlaying && idx == selectedVariantIndex
                        var isChipFocused by remember { mutableStateOf(false) }
                        Button(
                            onClick = { onVariantSelected(idx) },
                            contentPadding = PaddingValues(horizontal = 9.dp, vertical = 3.dp),
                            modifier = Modifier
                                .height(26.dp)
                                .onFocusChanged { isChipFocused = it.isFocused }
                                .onPreviewKeyEvent { keyEvent ->
                                    if (idx == 0 && keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN &&
                                        keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_LEFT
                                    ) {
                                        if (onRequestChannelListFocus != null) {
                                            onRequestChannelListFocus()
                                            return@onPreviewKeyEvent true
                                        }
                                    }
                                    false
                                },
                            shape = ButtonDefaults.shape(shape = RoundedCornerShape(6.dp)),
                            colors = ButtonDefaults.colors(
                                containerColor = if (isSel) AccentCyan.copy(alpha = 0.28f) else Color(0xFF192033),
                                focusedContainerColor = Color.White,
                                focusedContentColor = Color.Black
                            )
                        ) {
                            Text(
                                text = variant.qualityLabel,
                                color = when {
                                    isChipFocused -> Color.Black
                                    isSel -> AccentCyan
                                    else -> Color(0xFFE2E8F0)
                                },
                                fontSize = 10.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        } else if (isDisplayPlaying && streams.size > 1) {
            Spacer(modifier = Modifier.height(7.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                itemsIndexed(streams) { idx, s ->
                    val isSel = idx == selectedStreamIndex
                    var isChipFocused by remember { mutableStateOf(false) }
                    Button(
                        onClick = { onStreamSelected(idx) },
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 3.dp),
                        modifier = Modifier
                            .height(26.dp)
                            .onFocusChanged { isChipFocused = it.isFocused },
                        shape = ButtonDefaults.shape(shape = RoundedCornerShape(6.dp)),
                        colors = ButtonDefaults.colors(
                            containerColor = if (isSel) AccentCyan.copy(alpha = 0.28f) else Color(0xFF192033),
                            focusedContainerColor = Color.White,
                            focusedContentColor = Color.Black
                        )
                    ) {
                        Text(
                            text = s.title ?: s.name ?: stringResource(R.string.tv_channels_source_n, idx + 1),
                            color = if (isChipFocused) Color.Black else Color.White,
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }

        // 4. Card AGORA NO AR + A SEGUIR (Sempre visível na metade inferior!)
        val scrollState = rememberScrollState()
        val coroutineScope = rememberCoroutineScope()
        val epg = displayChannel.epgInfo
        val nowProg = epg?.nowProgram

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(scrollState)
        ) {
            if (nowProg != null) {
                var isEpgCardFocused by remember { mutableStateOf(false) }
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isEpgCardFocused) Color(0xFF1D263E) else EpgCardBg)
                        .border(
                            width = if (isEpgCardFocused) 1.5.dp else 1.dp,
                            color = if (isEpgCardFocused) AccentCyan else Color.White.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .onFocusChanged { isEpgCardFocused = it.isFocused }
                        .focusable()
                        .onPreviewKeyEvent { keyEvent ->
                            if (keyEvent.nativeKeyEvent.action == KeyEvent.ACTION_DOWN) {
                                when (keyEvent.nativeKeyEvent.keyCode) {
                                    KeyEvent.KEYCODE_DPAD_LEFT -> {
                                        if (onRequestChannelListFocus != null) {
                                            onRequestChannelListFocus()
                                            return@onPreviewKeyEvent true
                                        }
                                    }
                                    KeyEvent.KEYCODE_DPAD_DOWN -> {
                                        if (scrollState.canScrollForward) {
                                            coroutineScope.launch {
                                                scrollState.animateScrollTo((scrollState.value + 180).coerceAtMost(scrollState.maxValue))
                                            }
                                            return@onPreviewKeyEvent true
                                        }
                                    }
                                    KeyEvent.KEYCODE_DPAD_UP -> {
                                        if (scrollState.canScrollBackward && scrollState.value > 10) {
                                            coroutineScope.launch {
                                                scrollState.animateScrollTo((scrollState.value - 180).coerceAtLeast(0))
                                            }
                                            return@onPreviewKeyEvent true
                                        }
                                    }
                                }
                            }
                            false
                        }
                        .padding(10.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = nowProg.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = nowProg.formattedTimeRange,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AccentCyan
                            )
                        }

                        val prog = nowProg.progress(nowEpochMs)
                        Spacer(modifier = Modifier.height(5.dp))
                        LinearProgressIndicator(
                            progress = { prog },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(CircleShape),
                            color = AccentCyan,
                            trackColor = Color.White.copy(alpha = 0.12f)
                        )

                        if (!nowProg.description.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(5.dp))
                            Text(
                                text = nowProg.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFCBD5E1),
                                maxLines = if (isEpgCardFocused) 10 else 2,
                                overflow = TextOverflow.Ellipsis,
                                fontSize = 11.sp
                            )
                        }

                        val nextProg = epg.nextProgram
                        if (nextProg != null) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.tv_channels_up_next_format, nextProg.title, nextProg.formattedTimeRange),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF94A3B8),
                                    fontSize = 10.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                val rem = nowProg.remainingMinutes(nowEpochMs)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (rem <= 0) "Finalizando" else stringResource(R.string.tv_channels_remaining_minutes, rem),
                                    fontSize = 10.sp,
                                    color = AccentCyan,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            } else if (!displayChannel.description.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(EpgCardBg)
                        .border(1.dp, Color.White.copy(alpha = 0.08f), RoundedCornerShape(10.dp))
                        .padding(10.dp)
                ) {
                    Text(
                        text = displayChannel.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFCBD5E1),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}
