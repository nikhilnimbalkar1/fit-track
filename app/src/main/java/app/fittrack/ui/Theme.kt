package app.fittrack.ui

import android.content.Context
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.fittrack.R
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import app.fittrack.data.Settings
import com.google.android.material.color.utilities.DynamicScheme
import com.google.android.material.color.utilities.Hct
import com.google.android.material.color.utilities.MaterialDynamicColors
import com.google.android.material.color.utilities.SchemeContent

data class ThemeOption(val key: String, val name: String, val seed: Long?)

val THEMES = listOf(
    ThemeOption("dynamic", "Wallpaper", null),
    ThemeOption("orange", "Ember", 0xFFFF6B1A),
    ThemeOption("ocean", "Ocean", 0xFF1E88E5),
    ThemeOption("forest", "Forest", 0xFF2E7D32),
    ThemeOption("berry", "Berry", 0xFFC2185B),
    ThemeOption("slate", "Slate", 0xFF546E7A),
)

val MODES = listOf("system" to "System", "light" to "Light", "dark" to "Dark")

private val colors = MaterialDynamicColors()

/** A full Material 3 scheme grown from one seed colour, the way Material You does it. */
fun seedScheme(seed: Long, dark: Boolean): ColorScheme {
    val s: DynamicScheme = SchemeContent(Hct.fromInt(seed.toInt()), dark, 0.0)
    fun c(dc: com.google.android.material.color.utilities.DynamicColor) = Color(dc.getArgb(s))
    val args = Args(
        primary = c(colors.primary()), onPrimary = c(colors.onPrimary()), primaryContainer = c(colors.primaryContainer()), onPrimaryContainer = c(colors.onPrimaryContainer()),
        inversePrimary = c(colors.inversePrimary()),
        secondary = c(colors.secondary()), onSecondary = c(colors.onSecondary()), secondaryContainer = c(colors.secondaryContainer()), onSecondaryContainer = c(colors.onSecondaryContainer()),
        tertiary = c(colors.tertiary()), onTertiary = c(colors.onTertiary()), tertiaryContainer = c(colors.tertiaryContainer()), onTertiaryContainer = c(colors.onTertiaryContainer()),
        background = c(colors.background()), onBackground = c(colors.onBackground()), surface = c(colors.surface()), onSurface = c(colors.onSurface()),
        surfaceVariant = c(colors.surfaceVariant()), onSurfaceVariant = c(colors.onSurfaceVariant()), surfaceTint = c(colors.surfaceTint()),
        inverseSurface = c(colors.inverseSurface()), inverseOnSurface = c(colors.inverseOnSurface()),
        error = c(colors.error()), onError = c(colors.onError()), errorContainer = c(colors.errorContainer()), onErrorContainer = c(colors.onErrorContainer()),
        outline = c(colors.outline()), outlineVariant = c(colors.outlineVariant()), scrim = c(colors.scrim()),
        surfaceBright = c(colors.surfaceBright()), surfaceDim = c(colors.surfaceDim()),
        surfaceContainer = c(colors.surfaceContainer()), surfaceContainerHigh = c(colors.surfaceContainerHigh()), surfaceContainerHighest = c(colors.surfaceContainerHighest()),
        surfaceContainerLow = c(colors.surfaceContainerLow()), surfaceContainerLowest = c(colors.surfaceContainerLowest()),
    )
    return if (dark) args.dark() else args.light()
}

private data class Args(
    val primary: Color, val onPrimary: Color, val primaryContainer: Color, val onPrimaryContainer: Color, val inversePrimary: Color,
    val secondary: Color, val onSecondary: Color, val secondaryContainer: Color, val onSecondaryContainer: Color,
    val tertiary: Color, val onTertiary: Color, val tertiaryContainer: Color, val onTertiaryContainer: Color,
    val background: Color, val onBackground: Color, val surface: Color, val onSurface: Color, val surfaceVariant: Color, val onSurfaceVariant: Color,
    val surfaceTint: Color, val inverseSurface: Color, val inverseOnSurface: Color,
    val error: Color, val onError: Color, val errorContainer: Color, val onErrorContainer: Color,
    val outline: Color, val outlineVariant: Color, val scrim: Color,
    val surfaceBright: Color, val surfaceDim: Color, val surfaceContainer: Color, val surfaceContainerHigh: Color, val surfaceContainerHighest: Color,
    val surfaceContainerLow: Color, val surfaceContainerLowest: Color,
) {
    fun light() = lightColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        inversePrimary = inversePrimary,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceTint = surfaceTint,
        inverseSurface = inverseSurface,
        inverseOnSurface = inverseOnSurface,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
        outline = outline,
        outlineVariant = outlineVariant,
        scrim = scrim,
        surfaceBright = surfaceBright,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainerLowest = surfaceContainerLowest,
        surfaceDim = surfaceDim,
    )

    fun dark() = darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        inversePrimary = inversePrimary,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceTint = surfaceTint,
        inverseSurface = inverseSurface,
        inverseOnSurface = inverseOnSurface,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
        outline = outline,
        outlineVariant = outlineVariant,
        scrim = scrim,
        surfaceBright = surfaceBright,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainerLowest = surfaceContainerLowest,
        surfaceDim = surfaceDim,
    )
}

/** Pure black backgrounds for OLED screens; cards keep a little lift. */
fun ColorScheme.pureBlack(): ColorScheme = copy(
    background = Color.Black, surface = Color.Black, surfaceDim = Color.Black, surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0C0C0C), surfaceContainer = Color(0xFF131313), surfaceContainerHigh = Color(0xFF1B1B1B), surfaceContainerHighest = Color(0xFF242424),
)

/** The scheme for [s] in light or [dark] mode. */
fun schemeFor(context: Context, s: Settings, dark: Boolean): ColorScheme {
    val seed = THEMES.firstOrNull { it.key == s.theme }?.seed
    val base = when {
        seed != null -> seedScheme(seed, dark)
        Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        else -> seedScheme(0xFFFF6B1A, dark)
    }
    return if (dark && s.black) base.pureBlack() else base
}

fun isDark(s: Settings, system: Boolean) = when (s.mode) {
    "light" -> false
    "dark" -> true
    else -> system
}

/** Plus Jakarta Sans (SIL Open Font License) for headings and numbers; the system font for body text. */
val Jakarta = FontFamily(
    Font(R.font.jakarta_medium, FontWeight.Medium),
    Font(R.font.jakarta_semibold, FontWeight.SemiBold),
    Font(R.font.jakarta_bold, FontWeight.Bold),
    Font(R.font.jakarta_extrabold, FontWeight.ExtraBold),
)

private val base = Typography()

val FitType = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = Jakarta, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp),
    displayMedium = base.displayMedium.copy(fontFamily = Jakarta, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp),
    displaySmall = base.displaySmall.copy(fontFamily = Jakarta, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineLarge = base.headlineLarge.copy(fontFamily = Jakarta, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp),
    headlineMedium = base.headlineMedium.copy(fontFamily = Jakarta, fontWeight = FontWeight.Bold, letterSpacing = (-0.25).sp),
    headlineSmall = base.headlineSmall.copy(fontFamily = Jakarta, fontWeight = FontWeight.Bold),
    titleLarge = base.titleLarge.copy(fontFamily = Jakarta, fontWeight = FontWeight.Bold),
    titleMedium = base.titleMedium.copy(fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    titleSmall = base.titleSmall.copy(fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold),
)

val FitShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp),
)

@Composable
fun FitTheme(s: Settings = Settings(), content: @Composable () -> Unit) {
    val dark = isDark(s, isSystemInDarkTheme())
    val ctx = LocalContext.current
    val scheme = remember(s.theme, s.black, dark) { schemeFor(ctx, s, dark) }
    MaterialTheme(colorScheme = scheme, typography = FitType, shapes = FitShapes, content = content)
}
