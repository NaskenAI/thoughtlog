package ai.nasken.thoughtlog.ui.theme

import ai.nasken.thoughtlog.R
import android.content.Context
import android.graphics.Typeface
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.AndroidFont
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontLoadingStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import android.graphics.fonts.Font as PlatformFont
import android.graphics.fonts.FontFamily as PlatformFontFamily

/** The typeface names inside the bundled font files. A unit test compares them to the tokens. */
internal const val BUNDLED_LATIN_FONT = "Noto Sans"
internal const val BUNDLED_KANNADA_FONT = "Noto Sans Kannada"

/**
 * The font family of the app.
 *
 * From Android 10 (API 29) it is one typeface with its own fallback: the bundled Noto Sans,
 * then the bundled Noto Sans Kannada for the letters Noto Sans does not have, then the system
 * fonts. So Kannada and English in one text are both drawn with the bundled fonts.
 *
 * Android 8 and 9 (API 26 to 28) cannot give a typeface its own fallback. There the app uses
 * the bundled Noto Sans, and Kannada is drawn with the phone's own Kannada font.
 *
 * It is built once and kept for as long as the app runs. Android keeps every weight that
 * `Typeface.create` makes from a typeface, and with it the font files in memory, until the app
 * ends (its cache is never emptied). So a new typeface for every screen that starts (a
 * rotation is enough) would take about 1 MB each time and never give it back.
 */
internal fun appFontFamily(context: Context): FontFamily =
    builtFontFamily ?: newFontFamily(context).also { builtFontFamily = it }

/**
 * Built at the first use. If two threads ever asked at the same moment, each could build one
 * and the second would stay: that costs one typeface more, once.
 */
@Volatile
private var builtFontFamily: FontFamily? = null

private fun newFontFamily(context: Context): FontFamily =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        // Not FontFamily(typeface): Compose does not pass the weight a text asks for on to a
        // loaded typeface, so medium text would be drawn with the regular font. One font per
        // weight tells Compose which weight to take from the one typeface.
        val typeface = typefaceWithKannadaFallback(context)
        FontFamily(
            WeightOfTypeface(typeface, FontWeight.Normal),
            WeightOfTypeface(typeface, FontWeight.Medium),
        )
    } else {
        FontFamily(
            Font(R.font.noto_sans_regular, FontWeight.Normal),
            Font(R.font.noto_sans_medium, FontWeight.Medium),
        )
    }

@RequiresApi(Build.VERSION_CODES.Q)
internal fun typefaceWithKannadaFallback(context: Context): Typeface {
    fun font(id: Int) = PlatformFont.Builder(context.resources, id).build()
    // One family holds the weights of one typeface. Android picks the weight a text asks for.
    val latin = PlatformFontFamily.Builder(font(R.font.noto_sans_regular))
        .addFont(font(R.font.noto_sans_medium))
        .build()
    val kannada = PlatformFontFamily.Builder(font(R.font.noto_sans_kannada_regular))
        .addFont(font(R.font.noto_sans_kannada_medium))
        .build()
    return Typeface.CustomFallbackBuilder(latin)
        .addCustomFallback(kannada)
        .setSystemFallback("sans-serif")
        .build()
}

/**
 * One weight of [typeface] as a Compose font. Compose picks the font with the weight a text asks
 * for, and [WeightLoader] gives it the typeface in that weight, with the same fallback.
 */
@RequiresApi(Build.VERSION_CODES.Q)
private class WeightOfTypeface(val typeface: Typeface, override val weight: FontWeight) :
    AndroidFont(FontLoadingStrategy.Blocking, WeightLoader, FontVariation.Settings()) {
    override val style: FontStyle = FontStyle.Normal
}

@RequiresApi(Build.VERSION_CODES.Q)
private object WeightLoader : AndroidFont.TypefaceLoader {
    override fun loadBlocking(context: Context, font: AndroidFont): Typeface {
        val weightOf = font as WeightOfTypeface
        return Typeface.create(weightOf.typeface, weightOf.weight.weight, false)
    }

    override suspend fun awaitLoad(context: Context, font: AndroidFont): Typeface =
        loadBlocking(context, font)
}

/**
 * The Material 3 type scale in the app's font.
 * - Six styles take size, line height and weight from design/tokens.json.
 * - Three more reuse a token style, as agreed in design/README.md: dialog titles
 *   (headlineSmall), small text under a field (bodySmall) and tab labels (labelMedium).
 * - The other six keep Material's sizes.
 *
 * The tokens have no letter spacing, so every style keeps Material's.
 */
internal fun typography(fontFamily: FontFamily): Typography {
    val material = Typography()

    fun TextStyle.inAppFont() = copy(fontFamily = fontFamily)

    fun TextStyle.from(token: DesignTokens.TextToken) = copy(
        fontFamily = fontFamily,
        fontSize = token.size.sp,
        lineHeight = token.lineHeight.sp,
        fontWeight = FontWeight(token.weight),
    )
    val tokens = DesignTokens.Type
    return Typography(
        displayLarge = material.displayLarge.inAppFont(),
        displayMedium = material.displayMedium.inAppFont(),
        displaySmall = material.displaySmall.inAppFont(),
        headlineLarge = material.headlineLarge.inAppFont(),
        headlineMedium = material.headlineMedium.inAppFont(),
        headlineSmall = material.headlineSmall.from(tokens.titleLarge),
        titleLarge = material.titleLarge.from(tokens.titleLarge),
        titleMedium = material.titleMedium.from(tokens.titleMedium),
        titleSmall = material.titleSmall.inAppFont(),
        bodyLarge = material.bodyLarge.from(tokens.bodyLarge),
        bodyMedium = material.bodyMedium.from(tokens.bodyMedium),
        bodySmall = material.bodySmall.from(tokens.labelSmall),
        labelLarge = material.labelLarge.from(tokens.labelLarge),
        labelMedium = material.labelMedium.from(tokens.labelSmall),
        labelSmall = material.labelSmall.from(tokens.labelSmall),
    )
}
