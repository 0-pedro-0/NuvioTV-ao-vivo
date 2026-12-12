package com.nuvio.tv.ui.screens.tvchannels.components

import android.util.Log
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.nuvio.tv.core.player.TvChannelPreviewPlayerPool
import com.nuvio.tv.core.player.TvLiveMediaSourceFactory
import com.nuvio.tv.core.player.TvLiveRecoveryPolicy
import com.nuvio.tv.ui.components.LoadingIndicator
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
@Composable
fun TvChannelPreviewPlayer(
    streamUrl: String?,
    playerPool: TvChannelPreviewPlayerPool,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
    headers: Map<String, String>? = null,
    isMuted: Boolean = false,
    onFirstFrameRendered: () -> Unit = {},
    onError: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val coroutineScope = rememberCoroutineScope()

    val currentIsPlaying by rememberUpdatedState(isPlaying)
    val currentOnFirstFrame by rememberUpdatedState(onFirstFrameRendered)
    val currentOnError by rememberUpdatedState(onError)

    var hasRenderedFirstFrame by remember(streamUrl) { mutableStateOf(false) }
    var isBuffering by remember(streamUrl) { mutableStateOf(true) }
    var consecutiveRecoveryAttempts by remember(streamUrl) { mutableIntStateOf(0) }
    var reconnectNonce by remember(streamUrl) { mutableIntStateOf(0) }
    var pendingRecoveryJob by remember(streamUrl) { mutableStateOf<Job?>(null) }

    val player = remember(playerPool) {
        playerPool.acquire()
    }

    fun scheduleReconnect(delayMs: Long, reason: String) {
        pendingRecoveryJob?.cancel()
        val attempt = consecutiveRecoveryAttempts + 1
        consecutiveRecoveryAttempts = attempt
        isBuffering = true
        Log.w(
            "TvPreviewPlayer",
            "Live auto-reconnect #$attempt/${TvLiveRecoveryPolicy.MAX_CONSECUTIVE_RECONNECTS} in ${delayMs}ms (reason=$reason)"
        )
        pendingRecoveryJob = coroutineScope.launch {
            delay(delayMs)
            if (currentIsPlaying) {
                reconnectNonce += 1
            }
        }
    }

    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE -> player?.playWhenReady = false
                Lifecycle.Event.ON_RESUME -> if (currentIsPlaying) player?.playWhenReady = true
                Lifecycle.Event.ON_STOP -> {
                    pendingRecoveryJob?.cancel()
                    playerPool.stop()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            pendingRecoveryJob?.cancel()
            lifecycleOwner.lifecycle.removeObserver(observer)
            playerPool.stop()
        }
    }

    DisposableEffect(player, streamUrl) {
        val activePlayer = player ?: return@DisposableEffect onDispose {}

        val listener = object : Player.Listener {
            override fun onRenderedFirstFrame() {
                hasRenderedFirstFrame = true
                isBuffering = false
                currentOnFirstFrame()
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                when (playbackState) {
                    Player.STATE_BUFFERING -> isBuffering = true
                    Player.STATE_READY -> {
                        isBuffering = false
                        hasRenderedFirstFrame = true
                    }
                    Player.STATE_ENDED -> {
                        // Canais ao vivo não terminam naturalmente: STATE_ENDED indica encerramento
                        // de conexão pelo servidor IPTV/proxy. Reconecta automaticamente.
                        when (val action = TvLiveRecoveryPolicy.onStreamEnded(currentIsPlaying, consecutiveRecoveryAttempts)) {
                            is TvLiveRecoveryPolicy.Action.ReconnectMediaSource -> {
                                scheduleReconnect(action.delayMs, "STATE_ENDED")
                            }
                            TvLiveRecoveryPolicy.Action.SeekToLiveEdge -> {
                                activePlayer.seekToDefaultPosition()
                                activePlayer.prepare()
                                activePlayer.playWhenReady = true
                            }
                            TvLiveRecoveryPolicy.Action.Fail -> {
                                isBuffering = false
                                currentOnError("Transmissão ao vivo encerrada pelo servidor")
                            }
                        }
                    }
                    else -> Unit
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                Log.e("TvPreviewPlayer", "ExoPlayer playback error: ${error.errorCodeName} (${error.errorCode})", error)
                when (val action = TvLiveRecoveryPolicy.onPlayerError(error, consecutiveRecoveryAttempts)) {
                    TvLiveRecoveryPolicy.Action.SeekToLiveEdge -> {
                        consecutiveRecoveryAttempts += 1
                        isBuffering = true
                        Log.w("TvPreviewPlayer", "Behind live window — seeking immediately to live edge")
                        runCatching {
                            activePlayer.seekToDefaultPosition()
                            activePlayer.prepare()
                            activePlayer.playWhenReady = true
                        }.onFailure {
                            scheduleReconnect(TvLiveRecoveryPolicy.backoffDelayMs(consecutiveRecoveryAttempts), error.errorCodeName)
                        }
                    }
                    is TvLiveRecoveryPolicy.Action.ReconnectMediaSource -> {
                        scheduleReconnect(action.delayMs, error.errorCodeName)
                    }
                    TvLiveRecoveryPolicy.Action.Fail -> {
                        isBuffering = false
                        currentOnError(error.localizedMessage ?: "Erro ao reproduzir stream ao vivo")
                    }
                }
            }
        }

        activePlayer.addListener(listener)

        onDispose {
            pendingRecoveryJob?.cancel()
            activePlayer.removeListener(listener)
        }
    }

    // Zera o contador de reconexões após 15s de reprodução contínua saudável
    LaunchedEffect(streamUrl, isPlaying, isBuffering, hasRenderedFirstFrame, consecutiveRecoveryAttempts) {
        if (isPlaying && hasRenderedFirstFrame && !isBuffering && consecutiveRecoveryAttempts > 0) {
            delay(TvLiveRecoveryPolicy.STABLE_PLAYBACK_RESET_MS)
            if (isPlaying && hasRenderedFirstFrame && !isBuffering) {
                consecutiveRecoveryAttempts = 0
            }
        }
    }

    // Watchdog 1: Timeout inicial de conexão (antes do primeiro frame)
    LaunchedEffect(streamUrl, isBuffering, isPlaying, hasRenderedFirstFrame, reconnectNonce) {
        if (isPlaying && isBuffering && !hasRenderedFirstFrame && !streamUrl.isNullOrBlank()) {
            delay(TvLiveRecoveryPolicy.INITIAL_BUFFER_TIMEOUT_MS)
            if (isBuffering && !hasRenderedFirstFrame) {
                Log.w("TvPreviewPlayer", "Live stream initial buffering timeout after 14s for: $streamUrl")
                currentOnError("Tempo limite ao conectar à transmissão ao vivo")
            }
        }
    }

    // Watchdog 2: Travamento silencioso em buffering durante a reprodução (após primeiro frame)
    LaunchedEffect(streamUrl, isBuffering, isPlaying, hasRenderedFirstFrame, reconnectNonce) {
        if (isPlaying && isBuffering && hasRenderedFirstFrame && !streamUrl.isNullOrBlank()) {
            delay(TvLiveRecoveryPolicy.MID_PLAYBACK_STALL_TIMEOUT_MS)
            if (isPlaying && isBuffering && hasRenderedFirstFrame) {
                when (val action = TvLiveRecoveryPolicy.onMidPlaybackStall(isPlaying, consecutiveRecoveryAttempts)) {
                    is TvLiveRecoveryPolicy.Action.ReconnectMediaSource -> {
                        scheduleReconnect(action.delayMs, "MID_PLAYBACK_STALL")
                    }
                    TvLiveRecoveryPolicy.Action.SeekToLiveEdge -> {
                        player?.seekToDefaultPosition()
                        player?.prepare()
                        player?.playWhenReady = true
                    }
                    TvLiveRecoveryPolicy.Action.Fail -> {
                        isBuffering = false
                        currentOnError("Conexão com o canal ao vivo perdida")
                    }
                }
            }
        }
    }

    // Controle de volume separado para não reiniciar o stream ao mutar/desmutar
    LaunchedEffect(player, isMuted) {
        player?.volume = if (isMuted) 0f else 1f
    }

    // Preparação e reconexão da fonte de mídia ao vivo
    LaunchedEffect(player, streamUrl, headers, isPlaying, reconnectNonce) {
        val activePlayer = player ?: return@LaunchedEffect
        pendingRecoveryJob?.cancel()

        if (isPlaying && !streamUrl.isNullOrBlank()) {
            if (reconnectNonce == 0) {
                hasRenderedFirstFrame = false
            }
            isBuffering = true
            runCatching {
                val mediaSource = TvLiveMediaSourceFactory.createMediaSource(
                    context = context,
                    rawUrl = streamUrl,
                    headers = headers
                )
                activePlayer.setMediaSource(mediaSource, /* resetPosition = */ true)
                activePlayer.prepare()
                activePlayer.seekToDefaultPosition()
                activePlayer.playWhenReady = true
            }.onFailure { err ->
                Log.e("TvPreviewPlayer", "Failed to create live MediaSource: ${err.message}", err)
                isBuffering = false
                currentOnError(err.localizedMessage ?: "Falha ao preparar stream ao vivo")
            }
        } else {
            hasRenderedFirstFrame = false
            isBuffering = false
            activePlayer.playWhenReady = false
            activePlayer.stop()
            activePlayer.clearMediaItems()
        }
    }

    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        if (player != null) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        this.player = player
                        this.keepScreenOn = isPlaying
                    }
                },
                update = { view ->
                    if (view.player != player) {
                        view.player = player
                    }
                    val shouldKeepScreenOn = isPlaying || isBuffering
                    if (view.keepScreenOn != shouldKeepScreenOn) {
                        view.keepScreenOn = shouldKeepScreenOn
                    }
                }
            )
        }

        // Indicador de Carregamento inicial ou Buffering suave
        AnimatedVisibility(
            visible = isBuffering || !hasRenderedFirstFrame,
            enter = fadeIn(animationSpec = tween(250)),
            exit = fadeOut(animationSpec = tween(250))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (hasRenderedFirstFrame) 0.4f else 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                LoadingIndicator(modifier = Modifier.size(36.dp))
            }
        }
    }
}
