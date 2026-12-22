package ai.nasken.thoughtlog

import ai.nasken.thoughtlog.feature.onboarding.HowItWorksScreen
import ai.nasken.thoughtlog.feature.onboarding.InviteCodeScreen
import ai.nasken.thoughtlog.feature.onboarding.InviteCodeUiState
import ai.nasken.thoughtlog.feature.onboarding.ParticipantNoticeScreen
import ai.nasken.thoughtlog.feature.onboarding.ParticipantNoticeUiState
import ai.nasken.thoughtlog.feature.onboarding.SetAppLockScreen
import ai.nasken.thoughtlog.feature.onboarding.SetAppLockUiState
import ai.nasken.thoughtlog.feature.onboarding.SignInScreen
import ai.nasken.thoughtlog.feature.onboarding.SignInUiState
import ai.nasken.thoughtlog.feature.onboarding.WelcomeScreen
import ai.nasken.thoughtlog.ui.theme.Sizes
import ai.nasken.thoughtlog.ui.theme.ThoughtLogTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The six onboarding steps as plain screens, without the app around them, in a 360 dp wide
 * frame (a small phone). Each step is shown in the states with the most text: the errors, the
 * resend wait, each of the three cards.
 */
@RunWith(AndroidJUnit4::class)
class OnboardingScreensTest {
    @get:Rule
    val composeRule = createComposeRule()

    /**
     * In light and dark, at 100% and 200% font: no text is cut off, no line ends inside a word,
     * and every tap target is at least 48 x 48 dp. The frame is higher than any step, so nothing
     * is scrolled out of sight; the test checks that too.
     */
    @Test
    fun everyStepFitsAndEveryTapTargetIsBigEnough() {
        val cases = STEP_SCREENS.flatMap { screen ->
            listOf(false, true).flatMap { dark ->
                listOf(1f, 2f).map { fontScale -> Case(screen, dark, fontScale) }
            }
        }

        val problems = showEach(cases) { textProblems() + smallTargets() + scrolledParts() }

        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    /**
     * The top app bar has one line for its title. "Step n of 6" must fit in it at 200% font:
     * one line, no ellipsis, not higher than the bar and not wider than its place in the bar.
     */
    @Test
    fun theStepTitleFitsInOneLineAt200PercentFont() {
        val cases = STEP_SCREENS.map { screen -> Case(screen, dark = false, fontScale = 2f) }

        val problems = showEach(cases) { case ->
            val title = string(R.string.onboarding_step, case.screen.step, STEP_COUNT)
            val layouts = composeRule
                .onAllNodes(hasText(title), useUnmergedTree = true)
                .fetchSemanticsNodes()
                .mapNotNull { node -> node.textLayout() }
            val layout = layouts.singleOrNull()
            when {
                layout == null -> listOf("\"$title\" is on the screen ${layouts.size} times")

                layout.lineCount != 1 -> listOf("\"$title\" takes ${layout.lineCount} lines")

                layout.isLineEllipsized(0) -> listOf("\"$title\" ends with an ellipsis")

                layout.didOverflowHeight -> listOf("\"$title\" is higher than the bar")

                // Not didOverflowWidth: on the emulator it was true for a title that fits. It
                // looks at the room the text may take, not at the room the text needs.
                layout.getLineRight(0) - layout.getLineLeft(0) > layout.size.width ->
                    listOf("\"$title\" is wider than its place in the bar")

                else -> emptyList()
            }
        }

        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    /**
     * Design doc section 4: "Accept" is on only after the notice was scrolled to its end. The
     * frame is a small phone at 200% font, so the notice is much longer than the screen.
     */
    @Test
    fun acceptTurnsOnOnlyAfterTheNoticeWasScrolledToItsEnd() {
        val uiState = mutableStateOf(ParticipantNoticeUiState())
        composeRule.setContent {
            Frame(dark = false, fontScale = 2f, height = PHONE_HEIGHT) {
                ParticipantNoticeScreen(
                    uiState = uiState.value,
                    onReadToEnd = { uiState.value = uiState.value.copy(readToEnd = true) },
                    onAccept = {},
                    onNotNow = {},
                    onOpenPrivacyNotice = {},
                    onClosePrivacyNotice = {},
                    onBack = {},
                    onHelp = {},
                )
            }
        }
        val accept = string(R.string.notice_accept)
        composeRule.onNodeWithText(accept).assertIsNotEnabled()

        composeRule.onNode(hasScrollAction())
            .performSemanticsAction(SemanticsActions.ScrollBy) { scrollBy ->
                scrollBy(0f, TO_THE_END)
            }

        composeRule.onNodeWithText(accept).assertIsEnabled()
    }

    /** Shows one case after the other and collects what [check] finds, with the case's name. */
    private fun showEach(
        cases: List<Case>,
        check: (Case) -> List<String>,
    ): List<String> {
        val current = mutableStateOf(cases.first())
        composeRule.setContent {
            val case = current.value
            // key: a new case starts from nothing, also when the screen is the same kind.
            key(case) {
                Frame(dark = case.dark, fontScale = case.fontScale, height = TALL_HEIGHT) {
                    case.screen.content()
                }
            }
        }
        return cases.flatMap { case ->
            current.value = case
            composeRule.waitForIdle()
            check(case).map { "$case: $it" }
        }
    }

    /**
     * Texts that are cut off at the bottom, and texts with a line that ends inside a word. A
     * text with a line limit (a one-line field) is left out. A message shows only the start of
     * a text: no long sentence of the app is copied into a test log.
     */
    private fun textProblems(): List<String> =
        composeRule
            .onAllNodes(
                SemanticsMatcher.keyIsDefined(SemanticsActions.GetTextLayoutResult),
                useUnmergedTree = true,
            )
            .fetchSemanticsNodes()
            .mapNotNull { node ->
                val layout = node.textLayout() ?: return@mapNotNull null
                val input = layout.layoutInput
                val start = input.text.text.take(MESSAGE_TEXT_LENGTH)
                when {
                    layout.didOverflowHeight && input.maxLines == Int.MAX_VALUE ->
                        "the text that starts \"$start\" is cut off"

                    input.style.hyphens != Hyphens.Auto && layout.breaksAWord() ->
                        "the text that starts \"$start\" breaks inside a word"

                    else -> null
                }
            }

    /** Tap targets smaller than the touch target of the tokens (48 dp) in width or height. */
    private fun smallTargets(): List<String> =
        composeRule.onAllNodes(hasClickAction()).fetchSemanticsNodes().mapNotNull { node ->
            val bounds = node.touchBoundsInRoot
            val width = with(composeRule.density) { bounds.width.toDp() }
            val height = with(composeRule.density) { bounds.height.toDp() }
            if (width < Sizes.touchTarget || height < Sizes.touchTarget) {
                "tap target \"${node.name()}\" is $width x $height"
            } else {
                null
            }
        }

    /**
     * Step content that could still scroll up or down. Then the frame was too low, and the two
     * checks above did not see all of the step.
     */
    private fun scrolledParts(): List<String> =
        composeRule
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange))
            .fetchSemanticsNodes()
            .mapNotNull { node ->
                val range = node.config[SemanticsProperties.VerticalScrollAxisRange]
                if (range.maxValue() > 0f) "the frame is too low: the step can scroll" else null
            }

    private fun SemanticsNode.textLayout(): TextLayoutResult? {
        val results = mutableListOf<TextLayoutResult>()
        config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(results)
        return results.firstOrNull()
    }

    private fun SemanticsNode.name(): String {
        val text = config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }
        val description =
            config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ")
        return (text ?: description ?: "(no text)").take(MESSAGE_TEXT_LENGTH)
    }

    /** True when a line ends between two letters or digits: the word was cut in two. */
    private fun TextLayoutResult.breaksAWord(): Boolean {
        val text = layoutInput.text.text
        return (0 until lineCount - 1).any { line ->
            val end = getLineEnd(line)
            end in 1 until text.length && text[end - 1].isLetterOrDigit() &&
                text[end].isLetterOrDigit()
        }
    }

    private fun string(
        id: Int,
        vararg args: Any,
    ): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(id, *args)

    private class Case(val screen: StepScreen, val dark: Boolean, val fontScale: Float) {
        override fun toString(): String {
            val theme = if (dark) "dark" else "light"
            return "${screen.name}, $theme, font ${(fontScale * PERCENT).toInt()}%"
        }
    }

    private companion object {
        const val PERCENT = 100
        const val STEP_COUNT = 6

        /** How much of a text a failure message shows. */
        const val MESSAGE_TEXT_LENGTH = 24

        /** More than the notice is high, so a scroll by this much ends at the end. */
        const val TO_THE_END = 100_000f
    }
}

/** One step in one state, with a name for the failure messages. */
private class StepScreen(val name: String, val step: Int, val content: @Composable () -> Unit)

/** A small phone: 360 dp wide. */
private val FRAME_WIDTH = 360.dp

/** The height of a small phone. */
private val PHONE_HEIGHT = 640.dp

/** Higher than any step at 200% font, so a step shows all its content at once. */
private val TALL_HEIGHT = 6000.dp

private const val CARD_COUNT = 3

/** A frame of a fixed size at the top of the screen, also when it is higher than the screen. */
@Composable
private fun Frame(
    dark: Boolean,
    fontScale: Float,
    height: Dp,
    content: @Composable () -> Unit,
) {
    // A plain font scale of 1 or 2, whatever the phone is set to.
    val density = Density(LocalDensity.current.density, fontScale)
    CompositionLocalProvider(LocalDensity provides density) {
        ThoughtLogTheme(darkTheme = dark) {
            Box(
                Modifier
                    .requiredWidth(FRAME_WIDTH)
                    .wrapContentHeight(align = Alignment.Top, unbounded = true)
                    .height(height),
            ) {
                content()
            }
        }
    }
}

private val STEP_SCREENS: List<StepScreen> = listOf(
    StepScreen("welcome", step = 1) {
        WelcomeScreen(onGetStarted = {}, onHelp = {})
    },
    StepScreen("sign in, empty", step = 2) {
        SignIn(SignInUiState())
    },
    StepScreen("sign in, email error", step = 2) {
        SignIn(SignInUiState(email = "reader@example", emailError = true))
    },
    StepScreen("sign in, code error and resend wait", step = 2) {
        SignIn(
            SignInUiState(
                email = "reader@example.com",
                codeSent = true,
                code = "000000",
                codeError = true,
                secondsUntilResend = 30,
                isAdult = true,
            ),
        )
    },
    StepScreen("sign in, resend button", step = 2) {
        SignIn(SignInUiState(email = "reader@example.com", codeSent = true))
    },
    StepScreen("invite code, empty", step = 3) {
        InviteCode(InviteCodeUiState())
    },
    StepScreen("invite code, not valid", step = 3) {
        InviteCode(InviteCodeUiState(code = "ABCD2026", isInvalid = true))
    },
    StepScreen("invite code, already connected", step = 3) {
        InviteCode(InviteCodeUiState(code = "LINK2026", alreadyConnectedTo = "Dr. Rao"))
    },
    StepScreen("how it works, card 1", step = 4) { HowItWorks(page = 0) },
    StepScreen("how it works, card 2", step = 4) { HowItWorks(page = 1) },
    StepScreen("how it works, card 3", step = 4) { HowItWorks(page = 2) },
    StepScreen("participant notice", step = 5) {
        ParticipantNoticeScreen(
            uiState = ParticipantNoticeUiState(),
            onReadToEnd = {},
            onAccept = {},
            onNotNow = {},
            onOpenPrivacyNotice = {},
            onClosePrivacyNotice = {},
            onBack = {},
            onHelp = {},
        )
    },
    StepScreen("set app lock, empty", step = 6) {
        SetAppLock(SetAppLockUiState())
    },
    StepScreen("set app lock, PINs differ", step = 6) {
        SetAppLock(SetAppLockUiState(pin = "1234", confirmPin = "13"))
    },
    // The highest the step gets: the notice of a phone without a screen lock and the error.
    StepScreen("set app lock, no screen lock, PINs differ", step = 6) {
        SetAppLock(
            SetAppLockUiState(pin = "1234", confirmPin = "13", showScreenLockNotice = true),
        )
    },
)

@Composable
private fun SignIn(uiState: SignInUiState) {
    SignInScreen(
        uiState = uiState,
        onEmailChanged = {},
        onSendCode = {},
        onCodeChanged = {},
        onAdultChanged = {},
        onContinue = {},
        onBack = {},
        onHelp = {},
    )
}

@Composable
private fun InviteCode(uiState: InviteCodeUiState) {
    InviteCodeScreen(
        uiState = uiState,
        onCodeChanged = {},
        onContinue = {},
        onBack = {},
        onHelp = {},
    )
}

@Composable
private fun HowItWorks(page: Int) {
    HowItWorksScreen(
        onContinue = {},
        onBack = {},
        onHelp = {},
        pagerState = rememberPagerState(initialPage = page) { CARD_COUNT },
    )
}

@Composable
private fun SetAppLock(uiState: SetAppLockUiState) {
    SetAppLockScreen(
        uiState = uiState,
        onPinChanged = {},
        onConfirmPinChanged = {},
        onUseBiometricsChanged = {},
        onContinue = {},
        onBack = {},
        onHelp = {},
    )
}
