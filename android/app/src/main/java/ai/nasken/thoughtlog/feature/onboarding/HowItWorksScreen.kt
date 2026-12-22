package ai.nasken.thoughtlog.feature.onboarding

import ai.nasken.thoughtlog.R
import ai.nasken.thoughtlog.ui.components.ComponentSizes
import ai.nasken.thoughtlog.ui.components.PrimaryButton
import ai.nasken.thoughtlog.ui.theme.Spacing
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import kotlinx.coroutines.launch

private const val STEP = 4

/** One card: its icon and its text. */
private class HowCard(@param:DrawableRes val icon: Int, @param:StringRes val text: Int)

/** The three cards of design doc section 4, in its order. */
private val CARDS = listOf(
    HowCard(R.drawable.ic_type_typed, R.string.how_card_1),
    HowCard(R.drawable.ic_tab_summaries, R.string.how_card_2),
    HowCard(R.drawable.ic_lock, R.string.how_card_3),
)

/**
 * Step 4 of onboarding (design doc section 4): three short cards that can be swiped. The button
 * goes to the next card too, so the step works without swiping; on the last card it is
 * "Continue". The card on show is kept by [pagerState], which saves itself, so this step needs
 * no ViewModel.
 */
@Composable
fun HowItWorksScreen(
    onContinue: () -> Unit,
    onBack: () -> Unit,
    onHelp: () -> Unit,
    modifier: Modifier = Modifier,
    pagerState: PagerState = rememberPagerState { CARDS.size },
) {
    val scope = rememberCoroutineScope()
    val isLastCard = pagerState.currentPage == CARDS.lastIndex
    OnboardingScreen(
        step = STEP,
        heading = stringResource(R.string.how_heading),
        onHelp = onHelp,
        modifier = modifier,
        onBack = onBack,
        actions = {
            PrimaryButton(
                text = stringResource(
                    if (isLastCard) R.string.onboarding_continue else R.string.how_next,
                ),
                onClick = {
                    if (isLastCard) {
                        onContinue()
                    } else {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }
                },
            )
        },
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth(),
            pageSpacing = Spacing.m,
            verticalAlignment = Alignment.Top,
        ) { page ->
            HowCardView(card = CARDS[page], position = page + 1)
        }
    }
}

@Composable
private fun HowCardView(
    card: HowCard,
    position: Int,
    modifier: Modifier = Modifier,
) {
    OutlinedCard(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.outlinedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
        ),
        // The same card look as an entry card (design doc section 3: borders in outline).
        border = BorderStroke(ComponentSizes.Border, MaterialTheme.colorScheme.outline),
    ) {
        // Merged, so TalkBack reads "Card 1 of 3" and the text as one item.
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .semantics(mergeDescendants = true) {}
                .padding(Spacing.m),
            verticalArrangement = Arrangement.spacedBy(Spacing.s),
        ) {
            // No content description: the icon only decorates the text.
            Icon(
                painter = painterResource(card.icon),
                contentDescription = null,
                modifier = Modifier.size(ComponentSizes.Icon),
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = stringResource(R.string.how_card_position, position, CARDS.size),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge,
            )
            Text(
                text = stringResource(card.text),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

@Preview(showBackground = true)
@Preview(showBackground = true, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun HowItWorksScreenPreview() {
    ThoughtLogTheme {
        HowItWorksScreen(onContinue = {}, onBack = {}, onHelp = {})
    }
}
