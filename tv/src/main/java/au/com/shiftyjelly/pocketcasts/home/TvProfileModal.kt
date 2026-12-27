package au.com.shiftyjelly.pocketcasts.home

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import au.com.shiftyjelly.pocketcasts.BuildConfig
import au.com.shiftyjelly.pocketcasts.component.TvConfirmationContent
import au.com.shiftyjelly.pocketcasts.component.TvModal
import au.com.shiftyjelly.pocketcasts.component.TvModalButton
import au.com.shiftyjelly.pocketcasts.component.TvModalSurface
import au.com.shiftyjelly.pocketcasts.theme.TvTheme
import au.com.shiftyjelly.pocketcasts.theme.tvColors
import au.com.shiftyjelly.pocketcasts.theme.tvTypography
import au.com.shiftyjelly.pocketcasts.images.R as IR
import au.com.shiftyjelly.pocketcasts.localization.R as LR

@Composable
fun TvProfileModal(
    profile: TvProfileState,
    onDismissRequest: () -> Unit,
    onListeningHistory: () -> Unit,
    onSettings: () -> Unit,
    onLogOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TvModal(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
    ) {
        TvProfileModalContent(
            profile = profile,
            onListeningHistory = {
                dismiss()
                onListeningHistory()
            },
            onSettings = {
                dismiss()
                onSettings()
            },
            onLogOut = {
                dismiss()
                onLogOut()
            },
        )
    }
}

@Composable
private fun ColumnScope.TvProfileModalContent(
    profile: TvProfileState,
    onListeningHistory: () -> Unit,
    onSettings: () -> Unit,
    onLogOut: () -> Unit,
) {
    var isShowingLogoutConfirmation by remember { mutableStateOf(false) }
    var returnFocusToLogOut by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(isShowingLogoutConfirmation) {
        if (!isShowingLogoutConfirmation) {
            focusRequester.requestFocus()
        }
    }

    if (isShowingLogoutConfirmation) {
        fun cancel() {
            returnFocusToLogOut = true
            isShowingLogoutConfirmation = false
        }
        BackHandler(onBack = ::cancel)
        TvConfirmationContent(
            title = stringResource(LR.string.podhopper_tv_profile_sign_out_confirmation_title),
            message = stringResource(LR.string.podhopper_tv_profile_sign_out_confirmation_message),
            confirmLabel = stringResource(LR.string.podhopper_tv_profile_sign_out),
            onConfirm = onLogOut,
            onCancel = ::cancel,
        )
        return
    }

    TvProfileModalAvatar()
    if (profile.email != null) {
        Text(
            text = profile.email,
            color = MaterialTheme.tvColors.textPrimary,
            style = MaterialTheme.tvTypography.callout.copy(textAlign = TextAlign.Center),
            modifier = Modifier.padding(bottom = 12.dp),
        )
    }
    TvModalButton(
        text = stringResource(LR.string.profile_navigation_listening_history),
        onClick = onListeningHistory,
        modifier = if (returnFocusToLogOut) Modifier else Modifier.focusRequester(focusRequester),
    )
    TvModalButton(
        text = stringResource(LR.string.settings),
        onClick = onSettings,
    )
    TvModalButton(
        text = stringResource(LR.string.podhopper_tv_profile_sign_out),
        onClick = { isShowingLogoutConfirmation = true },
        modifier = if (returnFocusToLogOut) Modifier.focusRequester(focusRequester) else Modifier,
    )
    Text(
        text = stringResource(
            LR.string.settings_version,
            BuildConfig.VERSION_NAME,
            BuildConfig.VERSION_CODE.toString(),
        ),
        color = MaterialTheme.tvColors.textSecondary,
        style = MaterialTheme.tvTypography.caption1,
        modifier = Modifier.padding(top = 6.dp),
    )
}

@Composable
private fun TvProfileModalAvatar(modifier: Modifier = Modifier) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(AvatarSize)
            .background(MaterialTheme.tvColors.backgroundOverlay, CircleShape),
    ) {
        Icon(
            painter = painterResource(IR.drawable.ic_profile),
            contentDescription = null,
            tint = MaterialTheme.tvColors.textPrimary,
            modifier = Modifier.size(27.dp),
        )
    }
}

private val AvatarSize = 60.dp

@Preview
@Composable
private fun TvProfileModalPreview() {
    TvTheme {
        TvModalSurface {
            TvProfileModalContent(
                profile = TvProfileState(email = "listener@example.com"),
                onListeningHistory = {},
                onSettings = {},
                onLogOut = {},
            )
        }
    }
}
