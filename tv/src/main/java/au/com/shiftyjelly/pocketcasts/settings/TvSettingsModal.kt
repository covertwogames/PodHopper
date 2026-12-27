package au.com.shiftyjelly.pocketcasts.settings

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Button
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import au.com.shiftyjelly.pocketcasts.component.LocalTvModalBackdrop
import au.com.shiftyjelly.pocketcasts.component.TvModal
import au.com.shiftyjelly.pocketcasts.component.TvModalButton
import au.com.shiftyjelly.pocketcasts.component.TvModalSurface
import au.com.shiftyjelly.pocketcasts.preferences.Settings
import au.com.shiftyjelly.pocketcasts.qr.rememberQrPainter
import au.com.shiftyjelly.pocketcasts.theme.TvButtonDefaults
import au.com.shiftyjelly.pocketcasts.theme.TvTheme
import au.com.shiftyjelly.pocketcasts.theme.tvColors
import au.com.shiftyjelly.pocketcasts.theme.tvTypography
import au.com.shiftyjelly.pocketcasts.images.R as IR
import au.com.shiftyjelly.pocketcasts.localization.R as LR

/**
 * PodHopper: the TV settings menu. The Privacy Policy and Terms of Service open as a code to scan
 * with a phone, because a TV is no place to read them.
 */
@Composable
fun TvSettingsModal(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TvSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var subScreen by remember { mutableStateOf<TvSettingsSubScreen?>(null) }
    var lastSubScreen by remember { mutableStateOf<TvSettingsSubScreen?>(null) }
    val isSubScreenOpen = subScreen != null
    val backdrop = LocalTvModalBackdrop.current
    val backdropKey = remember { Any() }
    DisposableEffect(isSubScreenOpen) {
        backdrop.setActive(backdropKey, isSubScreenOpen)
        onDispose { backdrop.setActive(backdropKey, false) }
    }

    when (subScreen) {
        TvSettingsSubScreen.PrivacyPolicy -> TvQrLinkModal(
            title = stringResource(LR.string.podhopper_tv_settings_privacy_policy),
            message = stringResource(LR.string.podhopper_tv_settings_privacy_policy_qr_message),
            url = Settings.INFO_PRIVACY_URL,
            onDismissRequest = { subScreen = null },
        )

        TvSettingsSubScreen.TermsOfService -> TvQrLinkModal(
            title = stringResource(LR.string.podhopper_tv_settings_terms),
            message = stringResource(LR.string.podhopper_tv_settings_terms_qr_message),
            url = Settings.INFO_TOS_URL,
            onDismissRequest = { subScreen = null },
        )

        null -> TvModal(
            onDismissRequest = onDismissRequest,
            modifier = modifier,
        ) {
            TvSettingsMenuContent(
                useEpisodeArtwork = uiState.useEpisodeArtwork,
                initialFocus = lastSubScreen,
                onOpenSubScreen = {
                    lastSubScreen = it
                    subScreen = it
                },
                onToggleEpisodeArtwork = { viewModel.setUseEpisodeArtwork(!uiState.useEpisodeArtwork) },
            )
        }
    }
}

private enum class TvSettingsSubScreen {
    PrivacyPolicy,
    TermsOfService,
}

@Composable
private fun ColumnScope.TvSettingsMenuContent(
    useEpisodeArtwork: Boolean,
    initialFocus: TvSettingsSubScreen?,
    onOpenSubScreen: (TvSettingsSubScreen) -> Unit,
    onToggleEpisodeArtwork: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    val focusedSubScreen = initialFocus ?: TvSettingsSubScreen.PrivacyPolicy
    LaunchedEffect(focusedSubScreen) {
        focusRequester.requestFocus()
    }
    fun focusModifier(item: TvSettingsSubScreen) = if (item == focusedSubScreen) {
        Modifier.focusRequester(focusRequester)
    } else {
        Modifier
    }

    TvModalButton(
        text = stringResource(LR.string.podhopper_tv_settings_privacy_policy),
        onClick = { onOpenSubScreen(TvSettingsSubScreen.PrivacyPolicy) },
        modifier = focusModifier(TvSettingsSubScreen.PrivacyPolicy),
    )
    TvModalButton(
        text = stringResource(LR.string.podhopper_tv_settings_terms),
        onClick = { onOpenSubScreen(TvSettingsSubScreen.TermsOfService) },
        modifier = focusModifier(TvSettingsSubScreen.TermsOfService),
    )
    TvSettingsDivider()
    TvSettingsToggleRow(
        label = stringResource(LR.string.settings_use_episode_artwork),
        checked = useEpisodeArtwork,
        onClick = onToggleEpisodeArtwork,
    )
}

@Composable
private fun TvSettingsToggleRow(
    label: String,
    checked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Button(
        onClick = onClick,
        colors = TvButtonDefaults.filledButtonColors(),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = label,
                style = MaterialTheme.tvTypography.caption1,
                modifier = Modifier.weight(1f),
            )
            if (checked) {
                Icon(
                    painter = painterResource(IR.drawable.ic_check),
                    contentDescription = null,
                    modifier = Modifier.size(15.dp),
                )
            }
        }
    }
}

@Composable
private fun TvSettingsDivider() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.tvColors.overlayBorder),
    )
}

@Composable
private fun TvQrLinkModal(
    title: String,
    message: String,
    url: String,
    onDismissRequest: () -> Unit,
) {
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
    TvModal(onDismissRequest = onDismissRequest) {
        Text(
            text = title,
            color = MaterialTheme.tvColors.textPrimary,
            style = MaterialTheme.tvTypography.title2.copy(textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = message,
            color = MaterialTheme.tvColors.textSecondary,
            style = MaterialTheme.tvTypography.body.copy(textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth(),
        )
        TvQrCode(
            content = url,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        )
        Text(
            text = url,
            color = MaterialTheme.tvColors.textSecondary,
            style = MaterialTheme.tvTypography.caption1.copy(textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth(),
        )
        TvModalButton(
            text = stringResource(LR.string.done),
            onClick = onDismissRequest,
            modifier = Modifier.focusRequester(focusRequester),
        )
    }
}

@Composable
private fun TvQrCode(content: String, modifier: Modifier = Modifier) {
    val qrPainter = rememberQrPainter(content = content, size = QrSize)
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color.White)
            .padding(7.5.dp),
    ) {
        Image(
            painter = qrPainter,
            contentDescription = null,
            modifier = Modifier.size(QrSize),
        )
    }
}

private val QrSize = 120.dp

@Preview
@Composable
private fun TvSettingsMenuPreview() {
    TvTheme {
        TvModalSurface {
            TvSettingsMenuContent(
                useEpisodeArtwork = true,
                initialFocus = null,
                onOpenSubScreen = {},
                onToggleEpisodeArtwork = {},
            )
        }
    }
}
