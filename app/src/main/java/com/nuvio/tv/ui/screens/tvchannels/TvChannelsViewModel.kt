package com.nuvio.tv.ui.screens.tvchannels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nuvio.tv.core.player.TvChannelPreviewPlayerPool
import com.nuvio.tv.data.repository.TvChannelsRepository
import com.nuvio.tv.domain.model.TvChannelItem
import com.nuvio.tv.domain.model.TvChannelsUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class TvChannelsViewModel @Inject constructor(
    private val repository: TvChannelsRepository,
    val playerPool: TvChannelPreviewPlayerPool
) : ViewModel() {

    val uiState: StateFlow<TvChannelsUiState> = repository.uiState

    private var focusDebounceJob: Job? = null

    init {
        repository.initialize()
    }

    /**
     * Ao focar no canal com o controle remoto D-pad:
     * - Com autoplay desativado (padrão): atualiza apenas os metadados/EPG exibidos no painel,
     *   MANTENDO a reprodução do canal previamente iniciado sem interrupções!
     * - Com autoplay ativado: aguarda debounce de 450ms e troca a reprodução automaticamente.
     */
    fun onChannelFocused(channel: TvChannelItem) {
        if (uiState.value.previewChannel?.stableKey() == channel.stableKey()) return
        focusDebounceJob?.cancel()

        val isAutoplay = uiState.value.channelAutoplay
        if (!isAutoplay) {
            focusDebounceJob = viewModelScope.launch {
                delay(100L)
                repository.selectChannelMetadata(channel)
            }
        } else {
            focusDebounceJob = viewModelScope.launch {
                delay(450L)
                repository.selectChannelForPreview(channel, startPlayback = true)
            }
        }
    }

    /**
     * Ao clicar no canal:
     * - Se o canal clicado NÃO é o canal em reprodução atual: inicia a reprodução dele no painel split-screen
     *   (trocando o canal anterior apenas no momento do clique).
     * - Se o canal clicado JÁ está tocando (ou se openFullscreen=true via Grade EPG / Gaveta): abre em Tela Cheia.
     */
    fun onChannelClicked(channel: TvChannelItem, openFullscreen: Boolean = false) {
        focusDebounceJob?.cancel()
        val currentUiState = uiState.value
        val isAutoplay = currentUiState.channelAutoplay
        val activePlaying = currentUiState.playingChannel
        val isSamePlaying = activePlaying?.stableKey() == channel.stableKey()
        val isCurrentlyPlaying = isSamePlaying && currentUiState.isPreviewPlaybackActive && currentUiState.previewStreams.isNotEmpty()

        if (currentUiState.isFullscreen || openFullscreen) {
            if (!isSamePlaying || !isCurrentlyPlaying) {
                repository.selectChannelForPreview(channel, startPlayback = true)
            }
            repository.setFullscreen(true)
            return
        }

        if (!isAutoplay) {
            if (!isCurrentlyPlaying) {
                // 1º Clique: inicia a reprodução deste canal na prévia split-screen
                repository.selectChannelForPreview(channel, startPlayback = true)
            } else {
                // 2º Clique no mesmo canal já em reprodução: abre em Tela Cheia
                repository.setFullscreen(true)
            }
        } else {
            if (!isSamePlaying || currentUiState.previewStreams.isEmpty()) {
                repository.selectChannelForPreview(channel, startPlayback = true)
            }
            repository.setFullscreen(true)
        }
    }

    fun selectVariant(channel: TvChannelItem, variantIndex: Int) {
        focusDebounceJob?.cancel()
        repository.selectVariant(channel, variantIndex)
    }

    fun tryFallbackOnPlaybackError() {
        repository.tryFallbackOnPlaybackError()
    }

    fun startChannelPreviewPlayback(channel: TvChannelItem) {
        repository.selectChannelForPreview(channel, startPlayback = true)
    }

    fun setHideAdultChannels(hide: Boolean) {
        repository.setHideAdultChannels(hide)
    }

    fun setChannelAutoplay(enabled: Boolean) {
        repository.setChannelAutoplay(enabled)
    }

    fun toggleFavorite(channel: TvChannelItem) {
        repository.toggleFavorite(channel)
    }

    fun selectCategory(category: String) {
        repository.setCategory(category)
    }

    fun setSearchQuery(query: String) {
        repository.setSearchQuery(query)
    }

    fun toggleAddonSelection(manifestUrl: String) {
        repository.toggleAddonSelection(manifestUrl)
    }

    fun selectAllAddons() {
        repository.selectAllAddons()
    }

    fun deselectAllAddons() {
        repository.deselectAllAddons()
    }

    fun setAddonsDialogVisible(visible: Boolean) {
        repository.setAddonsDialogVisible(visible)
    }

    fun setScheduleDialogVisible(visible: Boolean) {
        repository.setScheduleDialogVisible(visible)
    }

    fun setFullscreen(fullscreen: Boolean) {
        repository.setFullscreen(fullscreen)
    }

    fun selectNextChannel() {
        repository.selectNextChannel()
    }

    fun selectPreviousChannel() {
        repository.selectPreviousChannel()
    }

    fun selectStreamIndex(index: Int) {
        repository.selectStreamIndex(index)
    }

    fun refresh() {
        repository.refresh()
    }

    override fun onCleared() {
        super.onCleared()
        focusDebounceJob?.cancel()
        playerPool.stop()
    }
}
