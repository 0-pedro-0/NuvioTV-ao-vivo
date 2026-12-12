package com.nuvio.tv.core.player

import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import java.net.SocketTimeoutException

/**
 * Política pura e testável de recuperação automática para transmissões de TV ao vivo / IPTV.
 *
 * Resolve travamentos recorrentes (~1 minuto) causados por:
 * 1. Queda silenciosa da conexão TCP pelo servidor IPTV (ExoPlayer entra em STATE_ENDED).
 * 2. Janela deslizante HLS expirada (BehindLiveWindowException).
 * 3. Quedas transitórias de rede / timeout / reset de socket (ERROR_CODE_IO_*).
 * 4. Travamento silencioso em STATE_BUFFERING após o início da reprodução.
 */
object TvLiveRecoveryPolicy {
    const val MAX_CONSECUTIVE_RECONNECTS = 5
    const val STABLE_PLAYBACK_RESET_MS = 15_000L
    const val INITIAL_BUFFER_TIMEOUT_MS = 14_000L
    const val MID_PLAYBACK_STALL_TIMEOUT_MS = 12_000L

    sealed interface Action {
        /** Reposiciona imediatamente na borda ao vivo sem recriar o MediaSource. */
        data object SeekToLiveEdge : Action

        /** Reconecta o MediaSource ao vivo após [delayMs] milissegundos. */
        data class ReconnectMediaSource(val delayMs: Long) : Action

        /** Falha definitiva: exibir mensagem de erro ao usuário. */
        data object Fail : Action
    }

    fun backoffDelayMs(attemptIndex: Int): Long = when (attemptIndex) {
        0 -> 500L
        1 -> 1_200L
        2 -> 2_500L
        3 -> 4_000L
        else -> 5_000L
    }

    /**
     * Decide o que fazer quando uma transmissão ao vivo entra em [androidx.media3.common.Player.STATE_ENDED].
     * Canais ao vivo não terminam naturalmente: STATE_ENDED indica encerramento da conexão pelo servidor.
     */
    fun onStreamEnded(isPlaying: Boolean, consecutiveAttempts: Int): Action {
        if (!isPlaying) return Action.Fail
        if (consecutiveAttempts >= MAX_CONSECUTIVE_RECONNECTS) return Action.Fail
        return Action.ReconnectMediaSource(backoffDelayMs(consecutiveAttempts))
    }

    /**
     * Decide o que fazer quando o player fica travado em STATE_BUFFERING durante a reprodução.
     */
    fun onMidPlaybackStall(isPlaying: Boolean, consecutiveAttempts: Int): Action {
        if (!isPlaying) return Action.Fail
        if (consecutiveAttempts >= MAX_CONSECUTIVE_RECONNECTS) return Action.Fail
        return Action.ReconnectMediaSource(backoffDelayMs(consecutiveAttempts))
    }

    /**
     * Decide a recuperação para um [PlaybackException] durante TV ao vivo.
     */
    fun onPlayerError(
        errorCode: Int,
        httpResponseCode: Int?,
        consecutiveAttempts: Int
    ): Action {
        // Janela HLS/DASH expirou: volta imediatamente para a borda ao vivo
        if (errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
            return if (consecutiveAttempts < MAX_CONSECUTIVE_RECONNECTS) {
                Action.SeekToLiveEdge
            } else {
                Action.Fail
            }
        }

        if (consecutiveAttempts >= MAX_CONSECUTIVE_RECONNECTS) {
            return Action.Fail
        }

        // Códigos HTTP permanentes não devem entrar em loop de reconexão
        if (httpResponseCode != null && httpResponseCode in PERMANENT_HTTP_ERROR_CODES) {
            return Action.Fail
        }

        return if (isTransientLiveErrorCode(errorCode)) {
            Action.ReconnectMediaSource(backoffDelayMs(consecutiveAttempts))
        } else {
            Action.Fail
        }
    }

    fun onPlayerError(
        error: PlaybackException,
        consecutiveAttempts: Int
    ): Action {
        val httpCode = findHttpResponseCode(error)
        return onPlayerError(
            errorCode = error.errorCode,
            httpResponseCode = httpCode,
            consecutiveAttempts = consecutiveAttempts
        )
    }

    private fun findHttpResponseCode(throwable: Throwable): Int? {
        var current: Throwable? = throwable
        while (current != null) {
            if (current is HttpDataSource.InvalidResponseCodeException) {
                return current.responseCode
            }
            current = current.cause
        }
        return null
    }

    private fun isTransientLiveErrorCode(errorCode: Int): Boolean = when (errorCode) {
        PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
        PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
        PlaybackException.ERROR_CODE_TIMEOUT,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FAILED,
        PlaybackException.ERROR_CODE_UNSPECIFIED -> true
        else -> false
    }

    private val PERMANENT_HTTP_ERROR_CODES = setOf(400, 401, 403, 404, 410)
}

/**
 * Política de retry em nível de rede (Media3 LoadErrorHandlingPolicy) dedicada a streams IPTV ao vivo.
 * Permite até 6 retentativas rápidas em oscilações/timeouts e fallback automático de faixa HLS em 404.
 */
@UnstableApi
class TvLiveLoadErrorHandlingPolicy : DefaultLoadErrorHandlingPolicy(6) {

    override fun getFallbackSelectionFor(
        fallbackOptions: LoadErrorHandlingPolicy.FallbackOptions,
        loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo
    ): LoadErrorHandlingPolicy.FallbackSelection? {
        val responseCode = findInvalidResponseCode(loadErrorInfo.exception)
        if (
            responseCode == 404 &&
            loadErrorInfo.mediaLoadData.dataType == C.DATA_TYPE_MEDIA &&
            fallbackOptions.isFallbackAvailable(LoadErrorHandlingPolicy.FALLBACK_TYPE_TRACK)
        ) {
            return LoadErrorHandlingPolicy.FallbackSelection(
                LoadErrorHandlingPolicy.FALLBACK_TYPE_TRACK,
                DefaultLoadErrorHandlingPolicy.DEFAULT_TRACK_EXCLUSION_MS
            )
        }
        return super.getFallbackSelectionFor(fallbackOptions, loadErrorInfo)
    }

    override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
        val responseCode = findInvalidResponseCode(loadErrorInfo.exception)
        if (responseCode != null && responseCode in setOf(400, 401, 403, 404, 410)) {
            return C.TIME_UNSET
        }
        val isTimeout = hasCause<SocketTimeoutException>(loadErrorInfo.exception)
        return if (isTimeout) {
            when (loadErrorInfo.errorCount) {
                1 -> 600L
                2 -> 1_200L
                else -> 2_500L
            }
        } else {
            super.getRetryDelayMsFor(loadErrorInfo)
        }
    }

    private fun findInvalidResponseCode(throwable: Throwable): Int? {
        var current: Throwable? = throwable
        while (current != null) {
            if (current is HttpDataSource.InvalidResponseCodeException) {
                return current.responseCode
            }
            current = current.cause
        }
        return null
    }

    private inline fun <reified T : Throwable> hasCause(throwable: Throwable): Boolean {
        var current: Throwable? = throwable
        while (current != null) {
            if (current is T) return true
            current = current.cause
        }
        return false
    }
}
