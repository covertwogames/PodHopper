package au.com.shiftyjelly.pocketcasts.onboarding.signin

import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import au.com.shiftyjelly.pocketcasts.repositories.podhopper.PodHopperTerms
import au.com.shiftyjelly.pocketcasts.repositories.podhopper.SupabaseClient
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

/**
 * PodHopper: drives the TV sign-in screen. The TV shows a short code, the person enters it in
 * the PodHopper app on their phone, and the TV is signed in to that account. This is the same
 * code sign-in the car and watch use. There is no other way to sign in on a TV.
 *
 * The screen says that signing in means agreeing to the Terms of Service and Privacy Policy, so a
 * completed sign-in is recorded as that agreement and copied to the account.
 */
@HiltViewModel
class TvSignInViewModel @Inject constructor(
    private val supabaseClient: SupabaseClient,
    private val podHopperTerms: PodHopperTerms,
) : ViewModel() {

    private val _uiState = MutableStateFlow<TvSignInUiState>(TvSignInUiState.Loading)
    val uiState: StateFlow<TvSignInUiState> = _uiState.asStateFlow()

    private var pollJob: Job? = null

    init {
        requestCode()
    }

    /** Asks for a fresh code and starts waiting for the phone to approve it. */
    fun retry() {
        requestCode()
    }

    private fun requestCode() {
        pollJob?.cancel()
        _uiState.value = TvSignInUiState.Loading
        pollJob = viewModelScope.launch {
            val code = try {
                withContext(Dispatchers.IO) { supabaseClient.startPairing(deviceName()) }
            } catch (e: Exception) {
                Timber.e(e, "PodHopper TV sign-in: could not get a code")
                _uiState.value = TvSignInUiState.Error
                return@launch
            }
            _uiState.value = TvSignInUiState.Ready(code)

            var consecutiveFailures = 0
            while (isActive) {
                delay(POLL_INTERVAL_MS)
                val tokenHash = try {
                    val result = withContext(Dispatchers.IO) { supabaseClient.pollPairing(code) }
                    consecutiveFailures = 0
                    result
                } catch (e: Exception) {
                    if (e.message?.contains("expired", ignoreCase = true) == true) {
                        Timber.i("PodHopper TV sign-in: code expired")
                        _uiState.value = TvSignInUiState.Expired
                        return@launch
                    }
                    Timber.w(e, "PodHopper TV sign-in: could not check the code")
                    consecutiveFailures++
                    if (consecutiveFailures >= MAX_POLL_FAILURES) {
                        _uiState.value = TvSignInUiState.Error
                        return@launch
                    }
                    null
                }
                if (tokenHash != null) {
                    val signedIn = try {
                        withContext(Dispatchers.IO) { supabaseClient.claimPairingSession(tokenHash) }
                        supabaseClient.isLoggedIn()
                    } catch (e: Exception) {
                        Timber.e(e, "PodHopper TV sign-in: could not finish signing in")
                        false
                    }
                    if (signedIn) {
                        podHopperTerms.recordAgreement(PodHopperTerms.METHOD_SIGN_IN)
                        podHopperTerms.syncToAccountAsync()
                        _uiState.value = TvSignInUiState.Complete
                    } else {
                        _uiState.value = TvSignInUiState.Error
                    }
                    return@launch
                }
            }
        }
    }

    private fun deviceName(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        val combined = listOf(manufacturer, model).filter { it.isNotEmpty() }.joinToString(" ")
        return combined.ifBlank { "TV" }
    }

    override fun onCleared() {
        super.onCleared()
        pollJob?.cancel()
    }

    private companion object {
        const val POLL_INTERVAL_MS = 3000L
        const val MAX_POLL_FAILURES = 4
    }
}

sealed interface TvSignInUiState {
    /** Asking the server for a code. */
    data object Loading : TvSignInUiState

    /** Showing [code] and waiting for it to be entered on the phone. */
    data class Ready(val code: String) : TvSignInUiState

    /** The code was not entered in time. */
    data object Expired : TvSignInUiState

    /** The server could not be reached. */
    data object Error : TvSignInUiState

    /** This TV is signed in. */
    data object Complete : TvSignInUiState
}
