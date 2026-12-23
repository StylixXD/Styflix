package com.aperture.app.ui.theme

import android.content.Context
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aperture.app.domain.model.ApertureUiStyle
import com.aperture.app.domain.model.ExpressiveColorTheme

@Immutable
data class AperturePalette(
    val pureBlack: Color,
    val surfaceDark: Color,
    val charcoal: Color,
    val charcoalElevated: Color,
    val expressiveSurface: Color,
    val expressiveContainer: Color,
    val glassSurface: Color,
    val glassBorder: Color,
    val glassBorderSubtle: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val accentWhite: Color,
    val onAccent: Color,
    val expressiveSilver: Color,
    val expressiveGlow: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val secondaryAccent: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiaryAccent: Color,
    val tertiaryContainer: Color,
    val onTertiaryContainer: Color,
    val heroTopScrim: Color,
    val heroBottomScrim: Color,
    val dockSurface: Color,
    val modalSurface: Color,
    val cardSurfaceTranslucent: Color,
    val errorRed: Color = Color(0xFFE5484D),
    val ratingGold: Color = Color(0xFFE5B84B),
)

/**
 * Styflix Pure Black Monochromatic Editorial palette:
 * near-black backgrounds (#08090B, #0D0E10), charcoal surfaces (#191A1D, #222326),
 * subtle hairline borders (#303135), crisp primary text (#F2F2F2),
 * muted secondary text (#929397), and zero neon/orange clutter.
 */
private val ExpressiveBlackPalette = AperturePalette(
    pureBlack = Color(0xFF08090B),
    surfaceDark = Color(0xFF0D0E10),
    charcoal = Color(0xFF191A1D),
    charcoalElevated = Color(0xFF222326),
    expressiveSurface = Color(0xE6141518),
    expressiveContainer = Color(0xF01E1F23),
    glassSurface = Color(0xE00D0E10),
    glassBorder = Color(0xFF303135),
    glassBorderSubtle = Color(0xFF242529),
    textPrimary = Color(0xFFF2F2F2),
    textSecondary = Color(0xFF929397),
    textTertiary = Color(0xFF6B6C70),
    accentWhite = Color(0xFFF2F2F2),
    onAccent = Color(0xFF08090B),
    expressiveSilver = Color(0xFFE5E5E7),
    expressiveGlow = Color(0x1AF2F2F2),
    accentContainer = Color(0xFF222326),
    onAccentContainer = Color(0xFFF2F2F2),
    secondaryAccent = Color(0xFFD4D5D8),
    secondaryContainer = Color(0xFF191A1D),
    onSecondaryContainer = Color(0xFFF2F2F2),
    tertiaryAccent = Color(0xFFC8C9CC),
    tertiaryContainer = Color(0xFF222326),
    onTertiaryContainer = Color(0xFFF2F2F2),
    heroTopScrim = Color(0xFF0D0E10),
    heroBottomScrim = Color(0xFF08090B),
    dockSurface = Color(0xE60D0E10),
    modalSurface = Color(0xFA111214),
    cardSurfaceTranslucent = Color(0xCC191A1D),
    errorRed = Color(0xFFE5484D),
    ratingGold = Color(0xFFF5B841),
)

private val ExpressiveGrayPalette = AperturePalette(
    pureBlack = Color(0xFF14161B),
    surfaceDark = Color(0xFF1C1E25),
    charcoal = Color(0xFF252831),
    charcoalElevated = Color(0xFF313540),
    expressiveSurface = Color(0xD8252831),
    expressiveContainer = Color(0xE6333845),
    glassSurface = Color(0xCC21242C),
    glassBorder = Color(0x36FFFFFF),
    glassBorderSubtle = Color(0x1EFFFFFF),
    textPrimary = Color(0xFFF3F4F7),
    textSecondary = Color(0xFFBEC3CD),
    textTertiary = Color(0xFF8C929E),
    accentWhite = Color(0xFFE5E8F0),
    onAccent = Color(0xFF15171C),
    expressiveSilver = Color(0xFFD4D8E2),
    expressiveGlow = Color(0x2ED4D8E2),
    accentContainer = Color(0xFF434957),
    onAccentContainer = Color(0xFFF5F7FA),
    secondaryAccent = Color(0xFFC8CDD7),
    secondaryContainer = Color(0xFF2F333E),
    onSecondaryContainer = Color(0xFFE6EAF2),
    tertiaryAccent = Color(0xFFB5BCCB),
    tertiaryContainer = Color(0xFF383D4A),
    onTertiaryContainer = Color(0xFFEBF0F8),
    heroTopScrim = Color(0xFF242730),
    heroBottomScrim = Color(0xFF181A20),
    dockSurface = Color(0xDC272B35),
    modalSurface = Color(0xF4262932),
    cardSurfaceTranslucent = Color(0xB8272A34),
)

/**
 * Official Google Material 3 Expressive dark tonal baseline palette:
 * deep plum-charcoal canvas (#141218), violet-tinted surface containers (#211F26 / #2B2930),
 * M3 Primary Lavender (#D0BCFF), Secondary (#CCC2DC), and Tertiary Rose (#EFB8C8).
 */
private val ExpressiveGoogleDefaultPalette = AperturePalette(
    pureBlack = Color(0xFF141218),
    surfaceDark = Color(0xFF1D1B20),
    charcoal = Color(0xFF211F26),
    charcoalElevated = Color(0xFF2B2930),
    expressiveSurface = Color(0xD8211F29),
    expressiveContainer = Color(0xE82D2A37),
    glassSurface = Color(0xCC1E1C25),
    glassBorder = Color(0x42D0BCFF),
    glassBorderSubtle = Color(0x24E6E0E9),
    textPrimary = Color(0xFFE6E0E9),
    textSecondary = Color(0xFFCAC4D0),
    textTertiary = Color(0xFF938F99),
    accentWhite = Color(0xFFD0BCFF),
    onAccent = Color(0xFF381E72),
    expressiveSilver = Color(0xFFEADDFF),
    expressiveGlow = Color(0x38D0BCFF),
    accentContainer = Color(0xFF4F378B),
    onAccentContainer = Color(0xFFEADDFF),
    secondaryAccent = Color(0xFFCCC2DC),
    secondaryContainer = Color(0xFF4A4458),
    onSecondaryContainer = Color(0xFFE8DEF8),
    tertiaryAccent = Color(0xFFEFB8C8),
    tertiaryContainer = Color(0xFF633B48),
    onTertiaryContainer = Color(0xFFFFD8E4),
    heroTopScrim = Color(0xFF261E36),
    heroBottomScrim = Color(0xFF17141D),
    dockSurface = Color(0xDF24212E),
    modalSurface = Color(0xF625222E),
    cardSurfaceTranslucent = Color(0xBC23202B),
)

/**
 * Rich Pixel Material You tonal blue/indigo fallback for Android versions below API 31 (Android 12)
 * or non-Android unit test hosts where [dynamicDarkColorScheme] is unavailable.
 */
private val ExpressiveDynamicFallbackPalette = AperturePalette(
    pureBlack = Color(0xFF11131A),
    surfaceDark = Color(0xFF191C24),
    charcoal = Color(0xFF1F232D),
    charcoalElevated = Color(0xFF2A2F3C),
    expressiveSurface = Color(0xD81D212B),
    expressiveContainer = Color(0xE8282E3B),
    glassSurface = Color(0xCC191D26),
    glassBorder = Color(0x44A8C7FA),
    glassBorderSubtle = Color(0x24C4C7D0),
    textPrimary = Color(0xFFE3E7F0),
    textSecondary = Color(0xFFC2C7D4),
    textTertiary = Color(0xFF8E94A4),
    accentWhite = Color(0xFFA8C7FA),
    onAccent = Color(0xFF062E6F),
    expressiveSilver = Color(0xFFD3E3FD),
    expressiveGlow = Color(0x38A8C7FA),
    accentContainer = Color(0xFF0842A0),
    onAccentContainer = Color(0xFFD3E3FD),
    secondaryAccent = Color(0xFFBFC6DC),
    secondaryContainer = Color(0xFF3A4458),
    onSecondaryContainer = Color(0xFFDBE2F9),
    tertiaryAccent = Color(0xFFDFB8F6),
    tertiaryContainer = Color(0xFF56396B),
    onTertiaryContainer = Color(0xFFF6D9FF),
    heroTopScrim = Color(0xFF182238),
    heroBottomScrim = Color(0xFF11131A),
    dockSurface = Color(0xDF1D222E),
    modalSurface = Color(0xF61F2430),
    cardSurfaceTranslucent = Color(0xBC1F2430),
)

private fun paletteFromDynamicScheme(
    scheme: ColorScheme,
    amoledBlack: Boolean,
): AperturePalette {
    val backgroundBase = if (amoledBlack) Color(0xFF090A0E) else scheme.surfaceContainerLowest
    val surfaceLow = if (amoledBlack) {
        scheme.surfaceContainerLow.copy(alpha = 0.85f)
    } else {
        scheme.surfaceContainerLow
    }
    return AperturePalette(
        pureBlack = backgroundBase,
        surfaceDark = surfaceLow,
        charcoal = scheme.surfaceContainer,
        charcoalElevated = scheme.surfaceContainerHigh,
        expressiveSurface = scheme.surfaceContainer.copy(alpha = 0.88f),
        expressiveContainer = scheme.surfaceContainerHigh.copy(alpha = 0.94f),
        glassSurface = scheme.surfaceContainerLow.copy(alpha = 0.86f),
        glassBorder = scheme.primary.copy(alpha = 0.28f),
        glassBorderSubtle = scheme.outlineVariant.copy(alpha = 0.35f),
        textPrimary = scheme.onSurface,
        textSecondary = scheme.onSurfaceVariant,
        textTertiary = scheme.outline,
        accentWhite = scheme.primary,
        onAccent = scheme.onPrimary,
        expressiveSilver = scheme.onPrimaryContainer,
        expressiveGlow = scheme.primary.copy(alpha = 0.22f),
        accentContainer = scheme.primaryContainer,
        onAccentContainer = scheme.onPrimaryContainer,
        secondaryAccent = scheme.secondary,
        secondaryContainer = scheme.secondaryContainer,
        onSecondaryContainer = scheme.onSecondaryContainer,
        tertiaryAccent = scheme.tertiary,
        tertiaryContainer = scheme.tertiaryContainer,
        onTertiaryContainer = scheme.onTertiaryContainer,
        heroTopScrim = scheme.surfaceContainerHigh,
        heroBottomScrim = backgroundBase,
        dockSurface = scheme.surfaceContainerHigh.copy(alpha = 0.90f),
        modalSurface = scheme.surfaceContainerHigh.copy(alpha = 0.97f),
        cardSurfaceTranslucent = scheme.surfaceContainer.copy(alpha = 0.80f),
        errorRed = scheme.error,
    )
}

fun expressivePaletteFor(
    colorTheme: ExpressiveColorTheme,
    amoledBlack: Boolean = true,
    context: Context? = null,
): AperturePalette = when (colorTheme) {
    ExpressiveColorTheme.DYNAMIC -> {
        if (context != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                paletteFromDynamicScheme(
                    scheme = dynamicDarkColorScheme(context),
                    amoledBlack = amoledBlack,
                )
            }.getOrElse {
                ExpressiveDynamicFallbackPalette
            }
        } else {
            ExpressiveDynamicFallbackPalette
        }
    }
    ExpressiveColorTheme.BLACK -> if (amoledBlack) {
        ExpressiveBlackPalette
    } else {
        ExpressiveBlackPalette.copy(
            pureBlack = Color(0xFF0A0B10),
            surfaceDark = Color(0xFF13151D),
        )
    }
    ExpressiveColorTheme.GRAY -> ExpressiveGrayPalette
    ExpressiveColorTheme.GOOGLE_DEFAULT -> ExpressiveGoogleDefaultPalette
}

fun classicPaletteFor(amoledBlack: Boolean = true): AperturePalette = if (amoledBlack) {
    ExpressiveBlackPalette
} else {
    ExpressiveBlackPalette.copy(
        pureBlack = Color(0xFF0A0A0C),
        surfaceDark = Color(0xFF121215),
    )
}

val LocalAperturePalette = compositionLocalOf { ExpressiveDynamicFallbackPalette }

object ApertureColors {
    val PureBlack: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.pureBlack

    val SurfaceDark: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.surfaceDark

    val Charcoal: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.charcoal

    val CharcoalElevated: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.charcoalElevated

    val ExpressiveSurface: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.expressiveSurface

    val ExpressiveContainer: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.expressiveContainer

    val GlassSurface: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.glassSurface

    val GlassBorder: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.glassBorder

    val GlassBorderSubtle: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.glassBorderSubtle

    val TextPrimary: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.textPrimary

    val TextSecondary: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.textSecondary

    val TextTertiary: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.textTertiary

    val AccentWhite: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.accentWhite

    val OnAccent: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.onAccent

    val ExpressiveSilver: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.expressiveSilver

    val ExpressiveGlow: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.expressiveGlow

    val AccentContainer: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.accentContainer

    val OnAccentContainer: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.onAccentContainer

    val SecondaryAccent: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.secondaryAccent

    val SecondaryContainer: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.secondaryContainer

    val OnSecondaryContainer: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.onSecondaryContainer

    val TertiaryAccent: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.tertiaryAccent

    val TertiaryContainer: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.tertiaryContainer

    val OnTertiaryContainer: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.onTertiaryContainer

    val HeroTopScrim: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.heroTopScrim

    val HeroBottomScrim: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.heroBottomScrim

    val DockSurface: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.dockSurface

    val ModalSurface: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.modalSurface

    val CardSurfaceTranslucent: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.cardSurfaceTranslucent

    val ErrorRed: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.errorRed

    val RatingGold: Color
        @Composable @ReadOnlyComposable get() = LocalAperturePalette.current.ratingGold
}

/**
 * Material 3 Expressive spring tokens tuned for crisp spatial movement and
 * responsive micro-interactions without sluggish overshoot on TV hardware.
 */
object ApertureMotion {
    fun <T> spatialFast(): SpringSpec<T> = spring(
        dampingRatio = 0.84f,
        stiffness = 520f,
    )

    fun <T> spatialDefault(): SpringSpec<T> = spring(
        dampingRatio = 0.82f,
        stiffness = 340f,
    )

    fun <T> spatialExpressiveBounce(): SpringSpec<T> = spring(
        dampingRatio = 0.72f,
        stiffness = 320f,
    )

    fun <T> spatialSlow(): SpringSpec<T> = spring(
        dampingRatio = 0.88f,
        stiffness = 190f,
    )

    fun <T> effectsDefault(): SpringSpec<T> = spring(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 300f,
    )
}

private fun colorSchemeFromPalette(
    palette: AperturePalette,
    isExpressive: Boolean,
): ColorScheme = darkColorScheme(
    primary = palette.accentWhite,
    onPrimary = palette.onAccent,
    primaryContainer = palette.accentContainer,
    onPrimaryContainer = palette.onAccentContainer,
    secondary = palette.secondaryAccent,
    onSecondary = palette.onAccent,
    secondaryContainer = palette.secondaryContainer,
    onSecondaryContainer = palette.onSecondaryContainer,
    tertiary = if (isExpressive) palette.tertiaryAccent else palette.expressiveSilver,
    onTertiary = palette.onAccent,
    tertiaryContainer = palette.tertiaryContainer,
    onTertiaryContainer = palette.onTertiaryContainer,
    background = palette.pureBlack,
    onBackground = palette.textPrimary,
    surface = palette.surfaceDark,
    onSurface = palette.textPrimary,
    surfaceVariant = palette.charcoal,
    onSurfaceVariant = palette.textSecondary,
    surfaceContainerLowest = palette.pureBlack,
    surfaceContainerLow = palette.surfaceDark,
    surfaceContainer = palette.charcoal,
    surfaceContainerHigh = palette.charcoalElevated,
    surfaceContainerHighest = palette.accentContainer,
    outline = palette.glassBorder,
    outlineVariant = palette.glassBorderSubtle,
    error = palette.errorRed,
    onError = palette.textPrimary,
)

private val ApertureTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.35).sp,
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 14.sp,
    ),
)

/**
 * Material 3 Expressive emphasized typography scale: heavier display and headline weights,
 * tighter display tracking, and crisp editorial hierarchy across cards, sheets, and player.
 */
private val ApertureExpressiveTypography = Typography(
    displaySmall = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 34.sp,
        lineHeight = 40.sp,
        letterSpacing = (-0.8).sp,
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.25).sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp,
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.15.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.25.sp,
    ),
)

private val ApertureClassicShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private val ApertureExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp),
)

@Composable
fun ApertureTheme(
    amoledBlack: Boolean = true,
    uiStyle: ApertureUiStyle = ApertureUiStyle.EXPRESSIVE,
    expressiveColorTheme: ExpressiveColorTheme = ExpressiveColorTheme.DYNAMIC,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val isExpressive = uiStyle == ApertureUiStyle.EXPRESSIVE
    val palette = if (isExpressive) {
        expressivePaletteFor(
            colorTheme = expressiveColorTheme,
            amoledBlack = amoledBlack,
            context = context,
        )
    } else {
        classicPaletteFor(amoledBlack = amoledBlack)
    }
    val scheme = colorSchemeFromPalette(palette = palette, isExpressive = isExpressive)

    CompositionLocalProvider(LocalAperturePalette provides palette) {
        MaterialTheme(
            colorScheme = scheme,
            typography = if (isExpressive) ApertureExpressiveTypography else ApertureTypography,
            shapes = if (isExpressive) ApertureExpressiveShapes else ApertureClassicShapes,
            content = content,
        )
    }
}
