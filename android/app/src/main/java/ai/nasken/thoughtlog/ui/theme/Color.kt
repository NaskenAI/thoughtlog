package ai.nasken.thoughtlog.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The two colour roles of design/tokens.json that Material 3 has no slot for.
 * Read them with `ThoughtLogTheme.extraColors`.
 */
@Immutable
data class ExtraColors(
    /** The Help icon and accents on the Help screen; never red (design doc section 3). */
    val help: Color,
    /** The background of content-hold and offline notices. */
    val warningContainer: Color,
)

internal val LIGHT_COLOR_SCHEME = colorScheme(DesignTokens.light, lightColorScheme())
internal val DARK_COLOR_SCHEME = colorScheme(DesignTokens.dark, darkColorScheme())
internal val LIGHT_EXTRA_COLORS = extraColors(DesignTokens.light)
internal val DARK_EXTRA_COLORS = extraColors(DesignTokens.dark)

internal val LocalExtraColors = staticCompositionLocalOf { LIGHT_EXTRA_COLORS }

private fun extraColors(tokens: DesignTokens.Colors) = ExtraColors(
    help = Color(tokens.help),
    warningContainer = Color(tokens.warningContainer),
)

/**
 * Fills the Material 3 colour roles from the tokens.
 * - 13 roles have a token of the same name.
 * - The others reuse a token colour, so that no Material default colour (purple) can show:
 *   ten as agreed in design/README.md, the rest on the same idea.
 * - Every text-on-background pairing made here is one that `contrastPairs` in the tokens
 *   file lists, so the contrast test covers it.
 * - Material finds the text colour for a background with `contentColorFor`: it takes the first
 *   role, in a fixed order, that has the background's colour. So a role may share its colour
 *   with an earlier role only if that role's text colour suits it too: `surfaceVariant` shares
 *   `surface` and gets `onSurface`. (`errorContainer` once had the card colour, and cards got
 *   red text.) A unit test checks the text colour of all 19 background roles.
 *
 * [material] only supplies `scrim` and the "fixed" roles, which no component of ours reads.
 */
private fun colorScheme(tokens: DesignTokens.Colors, material: ColorScheme): ColorScheme {
    val primary = Color(tokens.primary)
    val primaryContainer = Color(tokens.primaryContainer)
    val surface = Color(tokens.surface)
    val surfaceContainer = Color(tokens.surfaceContainer)
    val onSurface = Color(tokens.onSurface)
    val error = Color(tokens.error)
    val warningContainer = Color(tokens.warningContainer)
    return material.copy(
        // Tokens of the same name.
        primary = primary,
        onPrimary = Color(tokens.onPrimary),
        primaryContainer = primaryContainer,
        secondary = Color(tokens.secondary),
        onSecondary = Color(tokens.onSecondary),
        tertiary = Color(tokens.tertiary),
        surface = surface,
        onSurface = onSurface,
        onSurfaceVariant = Color(tokens.onSurfaceVariant),
        surfaceContainer = surfaceContainer,
        outline = Color(tokens.outline),
        outlineVariant = Color(tokens.outlineVariant),
        error = error,
        // Agreed in design/README.md ("Extra Material 3 roles").
        background = surface,
        onBackground = onSurface,
        onPrimaryContainer = onSurface,
        secondaryContainer = primaryContainer,
        onSecondaryContainer = onSurface,
        surfaceContainerLow = surfaceContainer,
        surfaceContainerHigh = surfaceContainer,
        surfaceContainerHighest = surfaceContainer,
        inverseSurface = onSurface,
        inverseOnSurface = surface,
        // The same idea for the roles that table does not list.
        inversePrimary = primaryContainer,
        onTertiary = surface,
        tertiaryContainer = primaryContainer,
        onTertiaryContainer = onSurface,
        surfaceVariant = surface,
        surfaceTint = primary,
        surfaceBright = surface,
        surfaceDim = surface,
        surfaceContainerLowest = surfaceContainer,
        onError = surface,
        errorContainer = warningContainer,
        onErrorContainer = onSurface,
    )
}
