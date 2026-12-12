package com.nuvio.tv.core.player

import androidx.media3.common.PlaybackException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TvLiveRecoveryPolicyTest {

    @Test
    fun `behind live window seeks immediately to live edge`() {
        val action = TvLiveRecoveryPolicy.onPlayerError(
            errorCode = PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW,
            httpResponseCode = null,
            consecutiveAttempts = 0
        )
        assertEquals(TvLiveRecoveryPolicy.Action.SeekToLiveEdge, action)
    }

    @Test
    fun `stream ended while playing triggers reconnect with backoff`() {
        val first = TvLiveRecoveryPolicy.onStreamEnded(isPlaying = true, consecutiveAttempts = 0)
        val second = TvLiveRecoveryPolicy.onStreamEnded(isPlaying = true, consecutiveAttempts = 1)
        val exhausted = TvLiveRecoveryPolicy.onStreamEnded(
            isPlaying = true,
            consecutiveAttempts = TvLiveRecoveryPolicy.MAX_CONSECUTIVE_RECONNECTS
        )

        assertEquals(TvLiveRecoveryPolicy.Action.ReconnectMediaSource(500L), first)
        assertEquals(TvLiveRecoveryPolicy.Action.ReconnectMediaSource(1_200L), second)
        assertEquals(TvLiveRecoveryPolicy.Action.Fail, exhausted)
    }

    @Test
    fun `transient network error triggers reconnect`() {
        val action = TvLiveRecoveryPolicy.onPlayerError(
            errorCode = PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
            httpResponseCode = null,
            consecutiveAttempts = 0
        )
        assertTrue(action is TvLiveRecoveryPolicy.Action.ReconnectMediaSource)
    }

    @Test
    fun `permanent http 403 or 404 fails immediately without retry loop`() {
        val forbidden = TvLiveRecoveryPolicy.onPlayerError(
            errorCode = PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            httpResponseCode = 403,
            consecutiveAttempts = 0
        )
        val notFound = TvLiveRecoveryPolicy.onPlayerError(
            errorCode = PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            httpResponseCode = 404,
            consecutiveAttempts = 0
        )
        val serverError = TvLiveRecoveryPolicy.onPlayerError(
            errorCode = PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
            httpResponseCode = 503,
            consecutiveAttempts = 0
        )

        assertEquals(TvLiveRecoveryPolicy.Action.Fail, forbidden)
        assertEquals(TvLiveRecoveryPolicy.Action.Fail, notFound)
        assertTrue(serverError is TvLiveRecoveryPolicy.Action.ReconnectMediaSource)
    }

    @Test
    fun `mid playback stall triggers reconnect up to limit`() {
        val action = TvLiveRecoveryPolicy.onMidPlaybackStall(isPlaying = true, consecutiveAttempts = 2)
        val exhausted = TvLiveRecoveryPolicy.onMidPlaybackStall(
            isPlaying = true,
            consecutiveAttempts = TvLiveRecoveryPolicy.MAX_CONSECUTIVE_RECONNECTS
        )

        assertEquals(TvLiveRecoveryPolicy.Action.ReconnectMediaSource(2_500L), action)
        assertEquals(TvLiveRecoveryPolicy.Action.Fail, exhausted)
    }
}
