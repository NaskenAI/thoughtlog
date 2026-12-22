package ai.nasken.thoughtlog.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/**
 * App theme. Every screen and preview sits inside it. Colours, type and shapes come from
 * design/tokens.json, through the generated DesignTokens, in a light and a dark version.
 *
 * There is no dynamic colour: colours taken from the phone's wallpaper would replace the
 * tokens, and their contrast is not checked.
 */
@Composable
fun ThoughtLogTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    // The font family is built once for the whole app (see appFontFamily). The type scale made
    // from it is kept while this theme is on screen.
    val appTypography = remember(context) { typography(appFontFamily(context)) }

    CompositionLocalProvider(
        LocalExtraColors provides if (darkTheme) DARK_EXTRA_COLORS else LIGHT_EXTRA_COLORS,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DARK_COLOR_SCHEME else LIGHT_COLOR_SCHEME,
            typography = appTypography,
            shapes = SHAPES,
            content = content,
        )
    }
}

/** The parts of the theme that MaterialTheme has no place for. */
object ThoughtLogTheme {
    /** The colour roles of the tokens that Material 3 has no slot for. */
    val extraColors: ExtraColors
        @Composable
        @ReadOnlyComposable
        get() = LocalExtraColors.current
}
