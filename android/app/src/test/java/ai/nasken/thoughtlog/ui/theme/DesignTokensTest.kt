package ai.nasken.thoughtlog.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.contentColorFor
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Pure JVM tests of the values generated from design/tokens.json and of the colour scheme
 * built from them. They run on every build, so a change to the tokens file that breaks a rule
 * fails the build and CI.
 */
class DesignTokensTest {
    private val themes = mapOf("light" to DesignTokens.light, "dark" to DesignTokens.dark)

    @Test
    fun everyContrastPairMeetsItsLimitInBothThemes() {
        val tooLow = mutableListOf<String>()
        themes.forEach { (theme, colors) ->
            DesignTokens.contrastPairs.forEach { pair ->
                val foreground = colors.byName.getValue(pair.foreground)
                val background = colors.byName.getValue(pair.background)
                val ratio = contrast(foreground, background)
                val limit = limitFor(pair.kind)
                if (ratio < limit) {
                    val found = "%.2f".format(ratio)
                    val pairName = "${pair.foreground} on ${pair.background}"
                    tooLow += "$theme: $pairName is $found, needs $limit"
                }
            }
        }
        assertEquals("Pairs under their contrast limit", emptyList<String>(), tooLow)
    }

    @Test
    fun theGeneratedColoursAreTheColoursInTheTokensFile() {
        // Unit tests run in android/app, so the tokens file is two folders up.
        val file = File("../../design/tokens.json")
        assertTrue("Not found: ${file.absolutePath}", file.isFile)
        val inFile = Regex("#[0-9A-Fa-f]{6}")
            .findAll(file.readText())
            .map { it.value.uppercase() }
            .toList()
        val generated = themes.values
            .flatMap { it.byName.values }
            .map { "#%06X".format(it and 0xFFFFFFL) }
        // Same codes in the same order: the light roles, then the dark roles.
        assertEquals(inFile, generated)
    }

    @Test
    fun theTokensNameTheFontsTheAppBundles() {
        assertEquals(BUNDLED_LATIN_FONT, DesignTokens.Font.latin)
        assertEquals(BUNDLED_KANNADA_FONT, DesignTokens.Font.kannada)
    }

    @Test
    fun noMaterialDefaultColourIsLeftInTheColourSchemes() {
        val schemes = mapOf(
            LIGHT_COLOR_SCHEME to DesignTokens.light,
            DARK_COLOR_SCHEME to DesignTokens.dark,
        )
        schemes.forEach { (scheme, tokens) ->
            val tokenColours = tokens.byName.values.map { Color(it) }.toSet()
            val notFromTokens = rolesOf(scheme)
                .filterValues { it !in tokenColours }
                .keys
                // Left to Material on purpose: no component of ours reads these.
                .filterNot { it == "scrim" || "Fixed" in it }
            assertEquals(
                "Roles whose colour is not in the tokens",
                emptyList<String>(),
                notFromTokens,
            )
        }
    }

    @Test
    fun everyBackgroundGetsTheTextColourMeantForIt() {
        // Material picks the text colour on a background with contentColorFor, which takes the
        // first role in a fixed order that has the background's colour. A role that shares its
        // colour with an earlier role gets that role's text colour. All 19 background roles of
        // that order are here.
        val wrong = mutableListOf<String>()
        mapOf("light" to LIGHT_COLOR_SCHEME, "dark" to DARK_COLOR_SCHEME).forEach { (theme, s) ->
            val backgrounds = listOf(
                Triple("primary", s.primary, s.onPrimary),
                Triple("secondary", s.secondary, s.onSecondary),
                Triple("tertiary", s.tertiary, s.onTertiary),
                Triple("error", s.error, s.onError),
                Triple("background", s.background, s.onBackground),
                Triple("surface", s.surface, s.onSurface),
                // surfaceVariant shares the colour of surface, so it gets onSurface (Color.kt).
                Triple("surfaceVariant", s.surfaceVariant, s.onSurface),
                Triple("surfaceBright", s.surfaceBright, s.onSurface),
                Triple("surfaceDim", s.surfaceDim, s.onSurface),
                Triple("surfaceContainerLowest", s.surfaceContainerLowest, s.onSurface),
                Triple("surfaceContainerLow", s.surfaceContainerLow, s.onSurface),
                Triple("surfaceContainer", s.surfaceContainer, s.onSurface),
                Triple("surfaceContainerHigh", s.surfaceContainerHigh, s.onSurface),
                Triple("surfaceContainerHighest", s.surfaceContainerHighest, s.onSurface),
                Triple("primaryContainer", s.primaryContainer, s.onPrimaryContainer),
                Triple("secondaryContainer", s.secondaryContainer, s.onSecondaryContainer),
                Triple("tertiaryContainer", s.tertiaryContainer, s.onTertiaryContainer),
                Triple("errorContainer", s.errorContainer, s.onErrorContainer),
                Triple("inverseSurface", s.inverseSurface, s.inverseOnSurface),
            )
            backgrounds.forEach { (role, background, text) ->
                if (s.contentColorFor(background) != text) wrong += "$theme: $role"
            }
        }
        assertEquals("Backgrounds that get another text colour", emptyList<String>(), wrong)
    }

    /** Design doc section 15: 4.5:1 for text, 3:1 for icons and borders. */
    private fun limitFor(kind: String): Double = when (kind) {
        "text" -> 4.5
        "icon", "border" -> 3.0
        else -> throw AssertionError("Unknown kind in contrastPairs: $kind")
    }

    /** Contrast ratio of two 0xAARRGGBB colours (WCAG 2.1), from 1 to 21. */
    private fun contrast(first: Long, second: Long): Double {
        val lighter = max(luminance(first), luminance(second))
        val darker = min(luminance(first), luminance(second))
        return (lighter + 0.05) / (darker + 0.05)
    }

    /** Relative luminance of a 0xAARRGGBB colour (WCAG 2.1), from 0 (black) to 1 (white). */
    private fun luminance(colour: Long): Double {
        fun channel(shift: Int): Double {
            val value = ((colour shr shift) and 0xFF) / 255.0
            return if (value <= 0.03928) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(16) + 0.7152 * channel(8) + 0.0722 * channel(0)
    }

    /**
     * Every colour role a scheme holds, by name. ColorScheme has no list of its roles, so this
     * reads its getters: each role is a getter that returns the colour as a packed number.
     */
    private fun rolesOf(scheme: ColorScheme): Map<String, Color> =
        ColorScheme::class.java.methods
            .filter { it.name.startsWith("get") && it.parameterCount == 0 }
            .filter { it.returnType == Long::class.javaPrimitiveType }
            .associate { getter ->
                val role = getter.name.removePrefix("get").substringBefore('-')
                val packed = getter.invoke(scheme) as Long
                role.replaceFirstChar { it.lowercase() } to Color(packed.toULong())
            }
}
