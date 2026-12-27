package au.com.shiftyjelly.pocketcasts.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import au.com.shiftyjelly.pocketcasts.preferences.Settings
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class TvSettingsViewModel @Inject constructor(
    private val settings: Settings,
) : ViewModel() {

    val uiState: StateFlow<TvSettingsUiState> = settings.artworkConfiguration.flow
        .map { artworkConfiguration -> TvSettingsUiState(useEpisodeArtwork = artworkConfiguration.useEpisodeArtwork) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = TvSettingsUiState(
                useEpisodeArtwork = settings.artworkConfiguration.value.useEpisodeArtwork,
            ),
        )

    fun setUseEpisodeArtwork(value: Boolean) {
        val currentConfiguration = settings.artworkConfiguration.value
        settings.artworkConfiguration.set(currentConfiguration.copy(useEpisodeArtwork = value), updateModifiedAt = true)
    }
}

private const val STOP_TIMEOUT_MILLIS = 5_000L

data class TvSettingsUiState(
    val useEpisodeArtwork: Boolean = false,
)
