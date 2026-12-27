package au.com.shiftyjelly.pocketcasts.settings.privacy

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import au.com.shiftyjelly.pocketcasts.compose.AppThemeWithBackground
import au.com.shiftyjelly.pocketcasts.compose.bars.ThemedTopAppBar
import au.com.shiftyjelly.pocketcasts.compose.extensions.contentWithoutConsumedInsets
import au.com.shiftyjelly.pocketcasts.compose.theme
import au.com.shiftyjelly.pocketcasts.preferences.Settings
import au.com.shiftyjelly.pocketcasts.utils.extensions.pxToDp
import au.com.shiftyjelly.pocketcasts.views.fragments.BaseFragment
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import au.com.shiftyjelly.pocketcasts.localization.R as LR

@AndroidEntryPoint
class PrivacyFragment : BaseFragment() {

    @Inject
    lateinit var settings: Settings

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ) = contentWithoutConsumedInsets {
        val bottomInset = settings.bottomInset.collectAsStateWithLifecycle(initialValue = 0)
        AppThemeWithBackground(theme.activeTheme) {
            PrivacyPolicyScreen(
                bottomInset = bottomInset.value.pxToDp(LocalContext.current).dp,
                onBackPress = {
                    activity?.onBackPressedDispatcher?.onBackPressed()
                },
            )
        }
    }
}

/**
 * PodHopper: the phone Privacy Policy screen. The text comes from [PodHopperPrivacyText], the same
 * text the car shows, so the two can never drift apart.
 */
@Composable
private fun PrivacyPolicyScreen(
    bottomInset: Dp,
    onBackPress: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.theme.colors.primaryText01
    val secondary = MaterialTheme.theme.colors.primaryText02
    Column(
        modifier = modifier
            .background(MaterialTheme.theme.colors.primaryUi02)
            .fillMaxHeight(),
    ) {
        ThemedTopAppBar(
            title = stringResource(LR.string.settings_title_privacy),
            onNavigationClick = onBackPress,
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = bottomInset + 16.dp),
        ) {
            item {
                Text(
                    text = PodHopperPrivacyText.TITLE,
                    style = MaterialTheme.typography.h6,
                    fontWeight = FontWeight.Bold,
                    color = primary,
                )
            }
            item {
                Text(
                    text = PodHopperPrivacyText.LAST_UPDATED,
                    style = MaterialTheme.typography.body2,
                    color = secondary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 16.dp),
                )
            }
            items(PodHopperPrivacyText.intro) { paragraph ->
                Text(
                    text = paragraph,
                    style = MaterialTheme.typography.body1,
                    color = primary,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
            }
            PodHopperPrivacyText.sections.forEach { section ->
                item {
                    Text(
                        text = section.heading,
                        style = MaterialTheme.typography.subtitle1,
                        fontWeight = FontWeight.Bold,
                        color = primary,
                        modifier = Modifier.padding(top = 16.dp, bottom = 4.dp),
                    )
                }
                items(section.blocks) { block ->
                    val lead = block.lead
                    val blockText = buildAnnotatedString {
                        if (lead != null) {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = primary)) {
                                append(lead)
                            }
                            append(" ")
                        }
                        append(block.text)
                    }
                    when (block) {
                        is PodHopperPrivacyBlock.Paragraph -> {
                            Text(
                                text = blockText,
                                style = MaterialTheme.typography.body1,
                                color = secondary,
                                modifier = Modifier.padding(bottom = 8.dp),
                            )
                        }

                        is PodHopperPrivacyBlock.Bullet -> {
                            Row(modifier = Modifier.padding(start = 8.dp, bottom = 6.dp)) {
                                Text(
                                    text = "\u2022",
                                    style = MaterialTheme.typography.body1,
                                    color = secondary,
                                    modifier = Modifier.padding(end = 8.dp),
                                )
                                Text(
                                    text = blockText,
                                    style = MaterialTheme.typography.body1,
                                    color = secondary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
