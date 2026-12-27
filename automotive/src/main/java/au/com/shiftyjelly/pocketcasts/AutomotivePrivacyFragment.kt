package au.com.shiftyjelly.pocketcasts

import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.Fragment
import au.com.shiftyjelly.pocketcasts.compose.AutomotiveTheme
import au.com.shiftyjelly.pocketcasts.compose.extensions.contentWithoutConsumedInsets
import au.com.shiftyjelly.pocketcasts.compose.theme
import au.com.shiftyjelly.pocketcasts.settings.privacy.PodHopperPrivacyBlock
import au.com.shiftyjelly.pocketcasts.settings.privacy.PodHopperPrivacyText

/**
 * PodHopper: the car Privacy Policy screen, reached while parked from the About page. The car has
 * no web browser, so the full text is built in. It shows the exact same text the phone uses
 * ([PodHopperPrivacyText] in modules/features/settings), so the two can never drift apart, laid
 * out for the car with the same type sizes as the car Terms of Service page.
 */
class AutomotivePrivacyFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ) = contentWithoutConsumedInsets {
        AutomotiveTheme {
            PrivacyContent()
        }
    }
}

/**
 * A lazy list, because the policy is long and a head unit should only lay out what is on screen.
 */
@Composable
private fun PrivacyContent() {
    val primary = MaterialTheme.theme.colors.primaryText01
    val secondary = MaterialTheme.theme.colors.primaryText02

    LazyColumn(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 48.dp, vertical = 40.dp),
    ) {
        item {
            Text(
                text = PodHopperPrivacyText.TITLE,
                fontSize = 34.sp,
                fontWeight = FontWeight.Bold,
                color = primary,
            )
        }
        item {
            Text(
                text = PodHopperPrivacyText.LAST_UPDATED,
                fontSize = 20.sp,
                color = secondary,
                modifier = Modifier.padding(top = 6.dp),
            )
        }
        items(PodHopperPrivacyText.intro) { paragraph ->
            Text(
                text = paragraph,
                fontSize = 24.sp,
                lineHeight = 34.sp,
                color = primary,
                modifier = Modifier.padding(top = 20.dp),
            )
        }
        PodHopperPrivacyText.sections.forEach { section ->
            item {
                Text(
                    text = section.heading,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    color = primary,
                    modifier = Modifier.padding(top = 28.dp, bottom = 6.dp),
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
                            fontSize = 24.sp,
                            lineHeight = 34.sp,
                            color = secondary,
                            modifier = Modifier.padding(bottom = 14.dp),
                        )
                    }

                    is PodHopperPrivacyBlock.Bullet -> {
                        Row(modifier = Modifier.padding(start = 12.dp, bottom = 10.dp)) {
                            Text(
                                text = "\u2022",
                                fontSize = 24.sp,
                                lineHeight = 34.sp,
                                color = secondary,
                                modifier = Modifier.padding(end = 14.dp),
                            )
                            Text(
                                text = blockText,
                                fontSize = 24.sp,
                                lineHeight = 34.sp,
                                color = secondary,
                            )
                        }
                    }
                }
            }
        }
    }
}
