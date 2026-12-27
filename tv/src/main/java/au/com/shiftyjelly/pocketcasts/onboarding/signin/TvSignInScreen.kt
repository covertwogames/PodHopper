package au.com.shiftyjelly.pocketcasts.onboarding.signin

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Button
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import au.com.shiftyjelly.pocketcasts.component.LocalTvFirstScreenReady
import au.com.shiftyjelly.pocketcasts.compose.loading.LoadingView
import au.com.shiftyjelly.pocketcasts.onboarding.tvOnboardingBackground
import au.com.shiftyjelly.pocketcasts.preferences.Settings
import au.com.shiftyjelly.pocketcasts.qr.rememberQrPainter
import au.com.shiftyjelly.pocketcasts.theme.TvButtonDefaults
import au.com.shiftyjelly.pocketcasts.theme.TvTheme
import au.com.shiftyjelly.pocketcasts.theme.tvColors
import au.com.shiftyjelly.pocketcasts.theme.tvTypography
import timber.log.Timber
import au.com.shiftyjelly.pocketcasts.localization.R as LR

/**
 * PodHopper: the TV sign-in screen. Shows the code to enter in the PodHopper app on a phone, the
 * steps to get there, and the Terms of Service and Privacy Policy as codes a phone can scan.
 */
@Composable
fun TvSignInScreen(
    onSignInComplete: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TvSignInViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnSignInComplete by rememberUpdatedState(onSignInComplete)

    // This screen is ready to be seen as soon as it is drawn, so the PodHopper splash can lift.
    val markFirstScreenReady = LocalTvFirstScreenReady.current
    LaunchedEffect(Unit) {
        markFirstScreenReady()
    }

    LaunchedEffect(uiState) {
        if (uiState is TvSignInUiState.Complete) {
            currentOnSignInComplete()
        }
    }

    TvSignInContent(
        uiState = uiState,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

@Composable
private fun TvSignInContent(
    uiState: TvSignInUiState,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .tvOnboardingBackground(MaterialTheme.tvColors.backgroundBase, MaterialTheme.tvColors.backgroundSunken),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 48.dp, vertical = 27.dp),
        ) {
            Text(
                text = stringResource(LR.string.podhopper_tv_pairing_title),
                color = MaterialTheme.tvColors.textPrimary,
                style = MaterialTheme.tvTypography.title2.copy(textAlign = TextAlign.Center),
            )
            Spacer(modifier = Modifier.height(28.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(56.dp),
            ) {
                Column(modifier = Modifier.width(360.dp)) {
                    Text(
                        text = stringResource(LR.string.podhopper_tv_pairing_instructions),
                        color = MaterialTheme.tvColors.textPrimary,
                        style = MaterialTheme.tvTypography.subtitle1,
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(LR.string.podhopper_tv_pairing_no_account),
                        color = MaterialTheme.tvColors.textSecondary,
                        style = MaterialTheme.tvTypography.body,
                    )
                }
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .width(320.dp)
                        .heightIn(min = 150.dp),
                ) {
                    when (uiState) {
                        is TvSignInUiState.Ready -> TvSignInCode(code = uiState.code)

                        is TvSignInUiState.Expired -> TvSignInProblem(
                            message = stringResource(LR.string.podhopper_tv_pairing_expired),
                            onRetry = onRetry,
                        )

                        is TvSignInUiState.Error -> TvSignInProblem(
                            message = stringResource(LR.string.podhopper_tv_pairing_error),
                            onRetry = onRetry,
                        )

                        is TvSignInUiState.Loading, is TvSignInUiState.Complete -> LoadingView(
                            color = MaterialTheme.tvColors.textPrimary,
                            modifier = Modifier.size(48.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(28.dp))
            Text(
                text = stringResource(LR.string.podhopper_tv_terms_notice),
                color = MaterialTheme.tvColors.textSecondary,
                style = MaterialTheme.tvTypography.body.copy(textAlign = TextAlign.Center),
            )
            Spacer(modifier = Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(48.dp)) {
                TvSignInLegalCode(
                    label = stringResource(LR.string.podhopper_tv_terms_scan),
                    url = Settings.INFO_TOS_URL,
                )
                TvSignInLegalCode(
                    label = stringResource(LR.string.podhopper_tv_privacy_scan),
                    url = Settings.INFO_PRIVACY_URL,
                )
            }
        }
    }
}

@Composable
private fun TvSignInCode(
    code: String,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier,
    ) {
        Text(
            text = stringResource(LR.string.podhopper_tv_pairing_code_label),
            color = MaterialTheme.tvColors.textSecondary,
            style = MaterialTheme.tvTypography.callout,
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = code,
            color = MaterialTheme.tvColors.textPrimary,
            style = MaterialTheme.tvTypography.title1.copy(
                fontSize = 54.sp,
                lineHeight = 62.sp,
                letterSpacing = 8.sp,
                textAlign = TextAlign.Center,
            ),
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = stringResource(LR.string.podhopper_tv_pairing_waiting),
            color = MaterialTheme.tvColors.textSecondary,
            style = MaterialTheme.tvTypography.body,
        )
    }
}

@Composable
private fun TvSignInProblem(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val focusRequester = remember { FocusRequester() }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier,
    ) {
        Text(
            text = message,
            color = MaterialTheme.tvColors.textPrimary,
            style = MaterialTheme.tvTypography.body.copy(textAlign = TextAlign.Center),
        )
        Spacer(modifier = Modifier.height(18.dp))
        Button(
            onClick = onRetry,
            colors = TvButtonDefaults.filledButtonColors(),
            modifier = Modifier.focusRequester(focusRequester),
        ) {
            Text(text = stringResource(LR.string.podhopper_tv_pairing_retry))
        }
    }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }.onFailure { Timber.e(it, "Failed to request focus") }
    }
}

@Composable
private fun TvSignInLegalCode(
    label: String,
    url: String,
    modifier: Modifier = Modifier,
) {
    val qrPainter = rememberQrPainter(content = url, size = LegalQrSize)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(5.dp))
                .background(Color.White)
                .padding(5.dp),
        ) {
            Image(
                painter = qrPainter,
                contentDescription = null,
                modifier = Modifier.size(LegalQrSize),
            )
        }
        Column {
            Text(
                text = label,
                color = MaterialTheme.tvColors.textPrimary,
                style = MaterialTheme.tvTypography.caption1,
            )
            Text(
                text = url.removePrefix("https://"),
                color = MaterialTheme.tvColors.textSecondary,
                style = MaterialTheme.tvTypography.caption1,
            )
        }
    }
}

private val LegalQrSize = 76.dp

@Preview(device = Devices.TV_1080p)
@Composable
private fun TvSignInScreenCodePreview() {
    TvTheme {
        TvSignInContent(
            uiState = TvSignInUiState.Ready(code = "482917"),
            onRetry = {},
        )
    }
}

@Preview(device = Devices.TV_1080p)
@Composable
private fun TvSignInScreenExpiredPreview() {
    TvTheme {
        TvSignInContent(
            uiState = TvSignInUiState.Expired,
            onRetry = {},
        )
    }
}
