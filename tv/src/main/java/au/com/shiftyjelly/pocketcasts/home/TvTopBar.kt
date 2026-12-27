package au.com.shiftyjelly.pocketcasts.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.MaterialTheme
import au.com.shiftyjelly.pocketcasts.theme.TvButtonDefaults
import au.com.shiftyjelly.pocketcasts.theme.TvTheme
import au.com.shiftyjelly.pocketcasts.theme.tvColors
import au.com.shiftyjelly.pocketcasts.R
import au.com.shiftyjelly.pocketcasts.images.R as IR
import au.com.shiftyjelly.pocketcasts.localization.R as LR

@Composable
fun TvTopBar(
    tabs: List<TvTab>,
    selectedTabIndex: Int,
    onTabSelect: (Int) -> Unit,
    onProfileClick: () -> Unit,
    modifier: Modifier = Modifier,
    onTabClick: (Int) -> Unit = {},
    autoFocusSelectedTab: Boolean = true,
    onSelectedTabFocus: () -> Unit = {},
    focusSelectedTab: Boolean = false,
    onConsumeFocusRequest: () -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 42.dp, end = 42.dp, top = 24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TvProfileButton(
            onClick = onProfileClick,
        )
        Spacer(modifier = Modifier.weight(1f))
        TvTabBar(
            tabs = tabs,
            selectedTabIndex = selectedTabIndex,
            onTabSelect = onTabSelect,
            onTabClick = onTabClick,
            autoFocusSelectedTab = autoFocusSelectedTab,
            onSelectedTabFocus = onSelectedTabFocus,
            focusSelectedTab = focusSelectedTab,
            onConsumeFocusRequest = onConsumeFocusRequest,
        )
        Spacer(modifier = Modifier.weight(1f))
        Image(
            painter = painterResource(R.drawable.podhopper_tv_logo),
            contentDescription = stringResource(LR.string.app_name),
            // The full PodHopper logo with the name. The picture is exactly 4.5 times as wide
            // as it is tall.
            modifier = Modifier.size(width = 162.dp, height = 36.dp),
        )
    }
}

@Composable
private fun TvProfileButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(
        onClick = onClick,
        colors = TvButtonDefaults.iconButtonColors(containerColor = MaterialTheme.tvColors.backgroundOverlay),
        modifier = modifier.size(30.dp),
    ) {
        Icon(
            painter = painterResource(IR.drawable.ic_profile),
            contentDescription = stringResource(LR.string.profile),
            modifier = Modifier.padding(8.dp),
        )
    }
}

@Preview(device = Devices.TV_1080p)
@Composable
private fun TvTopBarPreview() {
    TvTheme {
        var selectedIndex by remember { mutableIntStateOf(1) }
        TvTopBar(
            tabs = TvTab.entries,
            selectedTabIndex = selectedIndex,
            onTabSelect = { selectedIndex = it },
            onProfileClick = {},
        )
    }
}
