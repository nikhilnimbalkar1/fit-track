package app.fittrack.ui

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.fittrack.R
import app.fittrack.data.Settings

/*
 * Paper: a warm off-white page, serif titles, and one colour for each part of the app.
 * Today is clay, Workout is sage, Food is saffron and Progress is lavender. A part keeps its colour wherever it shows up,
 * so the calories ring on Today is Food's colour and the workout card there is Workout's.
 */

/** The four parts of the app, each with its own colour. */
enum class Tab { Today, Workout, Food, Progress }

/**
 * One part's colours: [band] is its header, with [onBand] text and a [label] colour for small caps on it;
 * [accent] is for buttons, rings and bars ([onAccent] on them); [soft] tints chips and badges, with [onSoft] on them.
 */
data class TabColors(
    val band: Color, val onBand: Color, val label: Color,
    val accent: Color, val onAccent: Color, val soft: Color, val onSoft: Color,
)

object Paper {
    val ivory = Color(0xFFFAF9F5)
    val ink = Color(0xFF1F1E1D)
    val charcoal = Color(0xFF1F1E1D)
    val paper = Color(0xFFF3F1EA)

    private val light = mapOf(
        Tab.Today to TabColors(Color(0xFFF2DDD1), ink, Color(0xFF6E3A24), Color(0xFFA64B28), Color.White, Color(0xFFF8EAE2), Color(0xFF6E3A24)),
        Tab.Workout to TabColors(Color(0xFFDCE8DB), ink, Color(0xFF2D5A3E), Color(0xFF2F6B48), Color.White, Color(0xFFEAF2E9), Color(0xFF24503A)),
        Tab.Food to TabColors(Color(0xFFF4E4C1), ink, Color(0xFF6B4709), Color(0xFF8A5A0B), Color.White, Color(0xFFFAF0DA), Color(0xFF5E3F08)),
        Tab.Progress to TabColors(Color(0xFFE1E0F4), ink, Color(0xFF3F3B8F), Color(0xFF4E4AA8), Color.White, Color(0xFFEEEDF9), Color(0xFF3A3685)),
    )
    private val dark = mapOf(
        Tab.Today to TabColors(Color(0xFF4A2B1F), Color(0xFFF7EDE7), Color(0xFFF0B89E), Color(0xFFEE9F7C), charcoal, Color(0xFF3A2820), Color(0xFFF3C4AE)),
        Tab.Workout to TabColors(Color(0xFF22392B), Color(0xFFEAF3EC), Color(0xFFA7D3B5), Color(0xFF8CC8A0), charcoal, Color(0xFF25332A), Color(0xFFB5DCC2)),
        Tab.Food to TabColors(Color(0xFF41321A), Color(0xFFF7EEDC), Color(0xFFE9C98A), Color(0xFFE8B95A), charcoal, Color(0xFF3A311F), Color(0xFFEDD39E)),
        Tab.Progress to TabColors(Color(0xFF2E2C4F), Color(0xFFECEBFA), Color(0xFFBFBCF3), Color(0xFFABA7F0), charcoal, Color(0xFF2D2C40), Color(0xFFC9C6F5)),
    )

    fun colors(tab: Tab, dark: Boolean): TabColors = (if (dark) this.dark else light).getValue(tab)

    /** The whole Material scheme for one part, light or dark; [black] makes the dark page pure black for OLED screens. */
    fun scheme(dark: Boolean, tab: Tab = Tab.Today, black: Boolean = false): ColorScheme {
        val t = colors(tab, dark)
        val clay = colors(Tab.Today, dark)
        return if (!dark) lightColorScheme(
            primary = t.accent, onPrimary = t.onAccent, primaryContainer = t.soft, onPrimaryContainer = t.onSoft, inversePrimary = t.band,
            secondary = t.accent, onSecondary = t.onAccent, secondaryContainer = t.soft, onSecondaryContainer = t.onSoft,
            tertiary = clay.accent, onTertiary = clay.onAccent, tertiaryContainer = clay.soft, onTertiaryContainer = clay.onSoft,
            background = ivory, onBackground = ink, surface = ivory, onSurface = ink,
            surfaceVariant = Color(0xFFEFECE4), onSurfaceVariant = Color(0xFF5E5D59), surfaceTint = ivory,
            inverseSurface = Color(0xFF30302E), inverseOnSurface = paper,
            error = Color(0xFFB3261E), onError = Color.White, errorContainer = Color(0xFFF9DEDC), onErrorContainer = Color(0xFF410E0B),
            outline = Color(0xFF8C8A83), outlineVariant = Color(0xFFE8E5DC), scrim = Color.Black,
            surfaceBright = Color.White, surfaceDim = Color(0xFFE9E6DD),
            surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White,
            surfaceContainerHigh = Color(0xFFF2EFE8), surfaceContainerHighest = Color(0xFFEAE7DE),
        ) else {
            val s = darkColorScheme(
                primary = t.accent, onPrimary = t.onAccent, primaryContainer = t.soft, onPrimaryContainer = t.onSoft, inversePrimary = t.band,
                secondary = t.accent, onSecondary = t.onAccent, secondaryContainer = t.soft, onSecondaryContainer = t.onSoft,
                tertiary = clay.accent, onTertiary = clay.onAccent, tertiaryContainer = clay.soft, onTertiaryContainer = clay.onSoft,
                background = charcoal, onBackground = paper, surface = charcoal, onSurface = paper,
                surfaceVariant = Color(0xFF33322F), onSurfaceVariant = Color(0xFFB3B0A6), surfaceTint = charcoal,
                inverseSurface = paper, inverseOnSurface = Color(0xFF30302E),
                error = Color(0xFFF2B8B5), onError = Color(0xFF601410), errorContainer = Color(0xFF8C1D18), onErrorContainer = Color(0xFFF9DEDC),
                outline = Color(0xFF7A776F), outlineVariant = Color(0xFF3A3834), scrim = Color.Black,
                surfaceBright = Color(0xFF3A3834), surfaceDim = Color(0xFF1A1918),
                surfaceContainerLowest = Color(0xFF1A1918), surfaceContainerLow = Color(0xFF262523), surfaceContainer = Color(0xFF2A2927),
                surfaceContainerHigh = Color(0xFF33322F), surfaceContainerHighest = Color(0xFF3A3834),
            )
            if (black) s.pureBlack() else s
        }
    }
}

val MODES = listOf("system" to "System", "light" to "Light", "dark" to "Dark")

/** Pure black backgrounds for OLED screens; cards keep a little lift. */
fun ColorScheme.pureBlack(): ColorScheme = copy(
    background = Color.Black, surface = Color.Black, surfaceDim = Color.Black, surfaceContainerLowest = Color.Black, surfaceTint = Color.Black,
    surfaceContainerLow = Color(0xFF0C0C0C), surfaceContainer = Color(0xFF151515), surfaceContainerHigh = Color(0xFF1E1E1E), surfaceContainerHighest = Color(0xFF282828),
    outlineVariant = Color(0xFF2E2E2E),
)

/** The scheme for [s] in light or [dark] mode, in [tab]'s colour. Widgets use this too. */
@Suppress("UNUSED_PARAMETER")
fun schemeFor(context: Context, s: Settings, dark: Boolean, tab: Tab = Tab.Today): ColorScheme = Paper.scheme(dark, tab, s.black)

fun isDark(s: Settings, system: Boolean) = when (s.mode) {
    "light" -> false
    "dark" -> true
    else -> system
}

/** Newsreader (SIL Open Font License) for titles. */
val Serif = FontFamily(
    Font(R.font.newsreader_medium, FontWeight.Medium),
    Font(R.font.newsreader_semibold, FontWeight.SemiBold),
)

/** Instrument Sans (SIL Open Font License) for everything else, numbers included. */
val Sans = FontFamily(
    Font(R.font.instrument_regular, FontWeight.Normal),
    Font(R.font.instrument_medium, FontWeight.Medium),
    Font(R.font.instrument_semibold, FontWeight.SemiBold),
    Font(R.font.instrument_bold, FontWeight.Bold),
)

private val base = Typography()

/** Display sizes are for big numbers and clocks, so they stay in the sans; headlines are the serif titles. */
val FitType = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = Sans, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp),
    displayMedium = base.displayMedium.copy(fontFamily = Sans, fontWeight = FontWeight.SemiBold, letterSpacing = (-1).sp),
    displaySmall = base.displaySmall.copy(fontFamily = Sans, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.5).sp),
    headlineLarge = base.headlineLarge.copy(fontFamily = Serif, fontWeight = FontWeight.Medium, letterSpacing = (-0.5).sp),
    headlineMedium = base.headlineMedium.copy(fontFamily = Serif, fontWeight = FontWeight.Medium, letterSpacing = (-0.25).sp),
    headlineSmall = base.headlineSmall.copy(fontFamily = Serif, fontWeight = FontWeight.Medium),
    titleLarge = base.titleLarge.copy(fontFamily = Sans, fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontFamily = Sans, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    titleSmall = base.titleSmall.copy(fontFamily = Sans, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    bodyLarge = base.bodyLarge.copy(fontFamily = Sans, letterSpacing = 0.sp),
    bodyMedium = base.bodyMedium.copy(fontFamily = Sans, letterSpacing = 0.sp),
    bodySmall = base.bodySmall.copy(fontFamily = Sans, letterSpacing = 0.sp),
    labelLarge = base.labelLarge.copy(fontFamily = Sans, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    labelMedium = base.labelMedium.copy(fontFamily = Sans, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    labelSmall = base.labelSmall.copy(fontFamily = Sans, fontWeight = FontWeight.SemiBold),
)

val FitShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

/** Whether the app is drawing dark, and pure black, so a part's colours can be picked to match. */
val LocalDark = staticCompositionLocalOf { false }
val LocalBlack = staticCompositionLocalOf { false }

/** The part of the app the content belongs to. */
val LocalTab = compositionLocalOf { Tab.Today }

/** The current part's colours. */
@Composable
fun tabColors(tab: Tab = LocalTab.current): TabColors = Paper.colors(tab, LocalDark.current)

/** Draws [content] in [tab]'s colours: its buttons, rings, bars and chips take that part's colour. */
@Composable
fun Domain(tab: Tab, content: @Composable () -> Unit) {
    val dark = LocalDark.current
    val black = LocalBlack.current
    val scheme = remember(tab, dark, black) { Paper.scheme(dark, tab, black) }
    MaterialTheme(colorScheme = scheme, typography = FitType, shapes = FitShapes) {
        CompositionLocalProvider(LocalTab provides tab, content = content)
    }
}

@Composable
fun FitTheme(s: Settings = Settings(), content: @Composable () -> Unit) {
    val dark = isDark(s, isSystemInDarkTheme())
    val scheme = remember(s.black, dark) { Paper.scheme(dark, Tab.Today, s.black) }
    CompositionLocalProvider(LocalDark provides dark, LocalBlack provides (dark && s.black)) {
        MaterialTheme(colorScheme = scheme, typography = FitType, shapes = FitShapes, content = content)
    }
}
