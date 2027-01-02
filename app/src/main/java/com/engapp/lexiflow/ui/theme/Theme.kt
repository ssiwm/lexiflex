package com.engapp.lexiflow.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp
import com.engapp.lexiflow.ui.i18n.AppLang
import kotlin.math.abs

const val MIN_TEXT_SCALE = 0.90f
const val MAX_TEXT_SCALE = 1.45f
const val DEFAULT_TEXT_SCALE = 1.15f

enum class TextScalePreset(
    val scale: Float,
    val percentLabel: String,
    val labelPl: String,
    val labelEn: String
) {
    STANDARD(1.00f, "100%", "Standard", "Standard"),
    LARGE(1.15f, "115%", "Duża", "Large"),
    EXTRA_LARGE(1.30f, "130%", "Bardzo duża", "Extra Large"),
    MAX(1.45f, "145%", "Maks.", "Max");

    fun label(lang: AppLang): String = lang.pick(labelPl, labelEn)

    companion object {
        fun clamp(raw: Float): Float =
            if (raw.isNaN() || raw.isInfinite()) DEFAULT_TEXT_SCALE
            else raw.coerceIn(MIN_TEXT_SCALE, MAX_TEXT_SCALE)

        fun nearest(scale: Float): TextScalePreset =
            entries.minBy { abs(it.scale - clamp(scale)) }

        fun next(currentScale: Float): TextScalePreset {
            val idx = entries.indexOf(nearest(currentScale))
            return entries[(idx + 1) % entries.size]
        }
    }
}

enum class UiStyle(val key: String) {
    NEON("NEON"),
    APPLE_GLASS("APPLE_GLASS");

    fun label(lang: AppLang): String = when (this) {
        NEON -> lang.pick("Neon Pulse", "Neon Pulse")
        APPLE_GLASS -> lang.pick("Glass Minimal", "Glass Minimal")
    }

    companion object {
        fun fromKey(raw: String?): UiStyle =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: APPLE_GLASS
    }
}

enum class ApplePalette(val key: String) {
    NEON_CRIMSON("NEON_CRIMSON"),
    CLASSIC_BLUE("CLASSIC_BLUE");

    fun label(lang: AppLang): String = when (this) {
        NEON_CRIMSON -> lang.pick("Neon Róż / Fiolet", "Neon Rose / Purple")
        CLASSIC_BLUE -> lang.pick("Klasyczny Blue", "Classic Blue")
    }

    companion object {
        fun fromKey(raw: String?): ApplePalette =
            entries.firstOrNull { it.key.equals(raw?.trim(), ignoreCase = true) } ?: NEON_CRIMSON
    }
}

val BrandPurple = Color(0xFF9D25F6)
val BrandPink = Color(0xFFA855F7)
val BrandCyan = Color(0xFF33B5C8)
val BrandGold = Color(0xFFFFB830)
val ObsidianBg = Color(0xFF121216)
val ObsidianCard = Color(0xFF1C1C23)
val ObsidianElevated = Color(0xFF252530)

val IndigoPrimary = BrandPurple
val VioletDeep = Color(0xFF4F1D95)
val VioletSoft = Color(0xFFC084FC)
val TealAccent = BrandCyan
val TealLight = Color(0xFF4DD4E6)
val KnownGreen = Color(0xFF33B5C8)
val AmberWarn = BrandGold
val RoseError = Color(0xFFF43F5E)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFC084FC),
    onPrimary = Color(0xFF240046),
    primaryContainer = Color(0xFF31184F),
    onPrimaryContainer = Color(0xFFEBD9FF),
    secondary = BrandCyan,
    onSecondary = Color(0xFF002D34),
    secondaryContainer = Color(0xFF103E47),
    onSecondaryContainer = Color(0xFFBDF5FC),
    tertiary = BrandGold,
    onTertiary = Color(0xFF2C1B00),
    background = ObsidianBg,
    onBackground = Color(0xFFF5F5FA),
    surface = ObsidianCard,
    onSurface = Color(0xFFF5F5FA),
    surfaceVariant = ObsidianElevated,
    onSurfaceVariant = Color(0xFFA0A3B8),
    outline = Color(0xFF323240),
    error = Color(0xFFFB7185),
    onError = Color(0xFF4C0519),
    errorContainer = Color(0xFF28131A),
    onErrorContainer = Color(0xFFFECACA)
)

@Immutable
data class LexiColors(
    val isDark: Boolean,
    val bg: Color,
    val card: Color,
    val cardSubtle: Color,
    val cardTinted: Color,
    val cardDanger: Color,
    val cardSuccess: Color,
    val cardInfo: Color,
    val elevated: Color,
    val pillDark: Color,
    val border: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val accentPurple: Color,
    val accentViolet: Color,
    val accentCyan: Color,
    val accentGold: Color,
    val accentGoldText: Color,
    val accentGreenText: Color,
    val accentRoseText: Color,
    val codeBg: Color,
    val matrixEmpty: Color,
    val matrixCurrentBorder: Color
)

val DarkLexiColors = LexiColors(
    isDark = true,
    bg = Color(0xFF121216),
    card = Color(0xFF1C1C23),
    cardSubtle = Color(0xFF171721),
    cardTinted = Color(0xFF1D182A),
    cardDanger = Color(0xFF1A1620),
    cardSuccess = Color(0xFF1A2229),
    cardInfo = Color(0xFF1E2430),
    elevated = Color(0xFF252530),
    pillDark = Color(0xFF12121A),
    border = Color(0xFF2E2E3B),
    borderStrong = Color(0xFF3A3A4A),
    textPrimary = Color(0xFFF5F5FA),
    textSecondary = Color(0xFFD1D5DB),
    textMuted = Color(0xFF9CA3AF),
    accentPurple = Color(0xFFD8B4FE),
    accentViolet = Color(0xFFC084FC),
    accentCyan = Color(0xFF33B5C8),
    accentGold = Color(0xFFFFB830),
    accentGoldText = Color(0xFFFEF3C7),
    accentGreenText = Color(0xFFA7F3D0),
    accentRoseText = Color(0xFFFECACA),
    codeBg = Color(0xFF0E0E14),
    matrixEmpty = Color(0xFF2D2D38),
    matrixCurrentBorder = Color.White
)

val LightLexiColors = LexiColors(
    isDark = false,
    bg = Color(0xFFF4F5FA),
    card = Color(0xFFFFFFFF),
    cardSubtle = Color(0xFFF8F9FD),
    cardTinted = Color(0xFFF3EEFF),
    cardDanger = Color(0xFFFFF1F2),
    cardSuccess = Color(0xFFECFDF5),
    cardInfo = Color(0xFFECFEFF),
    elevated = Color(0xFFE8EBF3),
    pillDark = Color(0xFFECEFF7),
    border = Color(0xFFD8DDEA),
    borderStrong = Color(0xFFC0C7DA),
    textPrimary = Color(0xFF141624),
    textSecondary = Color(0xFF374151),
    textMuted = Color(0xFF5A6078),
    accentPurple = Color(0xFF6D28D9),
    accentViolet = Color(0xFF6D28D9),
    accentCyan = Color(0xFF0B637A),
    accentGold = Color(0xFF92400E),
    accentGoldText = Color(0xFF78350F),
    accentGreenText = Color(0xFF046C4E),
    accentRoseText = Color(0xFFBE123C),
    codeBg = Color(0xFFECEFF7),
    matrixEmpty = Color(0xFFD6DAE8),
    matrixCurrentBorder = Color(0xFF141624)
)

val LocalLexiColors = staticCompositionLocalOf { AppleNeonDarkLexiColors }
val LocalUiStyle = staticCompositionLocalOf { UiStyle.APPLE_GLASS }
val LocalApplePalette = staticCompositionLocalOf { ApplePalette.NEON_CRIMSON }

object LexiTheme {
    val colors: LexiColors
        @Composable get() = LocalLexiColors.current

    val uiStyle: UiStyle
        @Composable get() = LocalUiStyle.current

    val applePalette: ApplePalette
        @Composable get() = LocalApplePalette.current

    val isApple: Boolean
        @Composable get() = LocalUiStyle.current == UiStyle.APPLE_GLASS

    val isAppleNeon: Boolean
        @Composable get() = LocalUiStyle.current == UiStyle.APPLE_GLASS &&
            LocalApplePalette.current == ApplePalette.NEON_CRIMSON
}

val AppleNeonDarkLexiColors = LexiColors(
    isDark = true,
    bg = Color(0xFF000000),
    card = Color(0xFF1C1C1E),
    cardSubtle = Color(0xFF141416),
    cardTinted = Color(0xFF221320),
    cardDanger = Color(0xFF28131A),
    cardSuccess = Color(0xFF1E1428),
    cardInfo = Color(0xFF201426),
    elevated = Color(0xFF2C2C2E),
    pillDark = Color(0xFF121214),
    border = Color(0xFF3C2B37),
    borderStrong = Color(0xFF52394A),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFD1D1D6),
    textMuted = Color(0xFF98989F),
    accentPurple = Color(0xFFC084FC),
    accentViolet = Color(0xFFC084FC),
    accentCyan = Color(0xFFFF5CA8),
    accentGold = Color(0xFFFF7AB6),
    accentGoldText = Color(0xFFFFC2DC),
    accentGreenText = Color(0xFFD8B4FE),
    accentRoseText = Color(0xFFFF5A78),
    codeBg = Color(0xFF121214),
    matrixEmpty = Color(0xFF2C2C2E),
    matrixCurrentBorder = Color(0xFFFFFFFF)
)

val AppleNeonLightLexiColors = LexiColors(
    isDark = false,
    bg = Color(0xFFF2F2F7),
    card = Color(0xFFFFFFFF),
    cardSubtle = Color(0xFFF7F7FA),
    cardTinted = Color(0xFFFFF0F7),
    cardDanger = Color(0xFFFFF0F3),
    cardSuccess = Color(0xFFF5EEFF),
    cardInfo = Color(0xFFF8F0FF),
    elevated = Color(0xFFE5E5EA),
    pillDark = Color(0xFFE5E5EA),
    border = Color(0xFFDECBD6),
    borderStrong = Color(0xFFCCAEC0),
    textPrimary = Color(0xFF000000),
    textSecondary = Color(0xFF3C3C43),
    textMuted = Color(0xFF5C5C60),
    accentPurple = Color(0xFF6D28D9),
    accentViolet = Color(0xFF6D28D9),
    accentCyan = Color(0xFFB81862),
    accentGold = Color(0xFF9D174D),
    accentGoldText = Color(0xFF7A103B),
    accentGreenText = Color(0xFF6D28D9),
    accentRoseText = Color(0xFFB91C3C),
    codeBg = Color(0xFFE5E5EA),
    matrixEmpty = Color(0xFFD1D1D6),
    matrixCurrentBorder = Color(0xFF000000)
)

private val AppleNeonDarkColors = darkColorScheme(
    primary = Color(0xFFFF5CA8),
    onPrimary = Color(0xFF2D0016),
    primaryContainer = Color(0xFF3B1228),
    onPrimaryContainer = Color(0xFFFFD6EA),
    secondary = Color(0xFFC084FC),
    onSecondary = Color(0xFF1E0538),
    secondaryContainer = Color(0xFF2B1742),
    onSecondaryContainer = Color(0xFFEBD8FF),
    tertiary = Color(0xFFFF5A78),
    onTertiary = Color(0xFF33040E),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF1C1C1E),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFF98989F),
    outline = Color(0xFF3C2B37),
    error = Color(0xFFFF5A78),
    onError = Color(0xFF33040E),
    errorContainer = Color(0xFF28131A),
    onErrorContainer = Color(0xFFFF9FB0)
)

private val AppleNeonLightColors = lightColorScheme(
    primary = Color(0xFFB81862),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFE4F1),
    onPrimaryContainer = Color(0xFF590930),
    secondary = Color(0xFF6D28D9),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0E6FF),
    onSecondaryContainer = Color(0xFF2E0D68),
    tertiary = Color(0xFFB91C3C),
    onTertiary = Color.White,
    background = Color(0xFFF2F2F7),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFE5E5EA),
    onSurfaceVariant = Color(0xFF5C5C60),
    outline = Color(0xFFDECBD6),
    error = Color(0xFFB91C3C),
    onError = Color.White,
    errorContainer = Color(0xFFFFF0F3),
    onErrorContainer = Color(0xFF881337)
)

val AppleDarkLexiColors = LexiColors(
    isDark = true,
    bg = Color(0xFF000000),
    card = Color(0xFF1C1C1E),
    cardSubtle = Color(0xFF141416),
    cardTinted = Color(0xFF151E2E),
    cardDanger = Color(0xFF281517),
    cardSuccess = Color(0xFF12261A),
    cardInfo = Color(0xFF122132),
    elevated = Color(0xFF2C2C2E),
    pillDark = Color(0xFF121214),
    border = Color(0xFF38383A),
    borderStrong = Color(0xFF48484A),
    textPrimary = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFD1D1D6),
    textMuted = Color(0xFF98989F),
    accentPurple = Color(0xFFA5A3FF),
    accentViolet = Color(0xFFA5A3FF),
    accentCyan = Color(0xFF409CFF),
    accentGold = Color(0xFFFFB340),
    accentGoldText = Color(0xFFFFD699),
    accentGreenText = Color(0xFF32D74B),
    accentRoseText = Color(0xFFFF6961),
    codeBg = Color(0xFF121214),
    matrixEmpty = Color(0xFF2C2C2E),
    matrixCurrentBorder = Color(0xFFFFFFFF)
)

val AppleLightLexiColors = LexiColors(
    isDark = false,
    bg = Color(0xFFF2F2F7),
    card = Color(0xFFFFFFFF),
    cardSubtle = Color(0xFFF7F7FA),
    cardTinted = Color(0xFFEEF5FF),
    cardDanger = Color(0xFFFFF0F0),
    cardSuccess = Color(0xFFEAFBF0),
    cardInfo = Color(0xFFEBF5FF),
    elevated = Color(0xFFE5E5EA),
    pillDark = Color(0xFFE5E5EA),
    border = Color(0xFFD1D1D6),
    borderStrong = Color(0xFFC7C7CC),
    textPrimary = Color(0xFF000000),
    textSecondary = Color(0xFF3C3C43),
    textMuted = Color(0xFF5C5C60),
    accentPurple = Color(0xFF4B48C4),
    accentViolet = Color(0xFF4B48C4),
    accentCyan = Color(0xFF0055B8),
    accentGold = Color(0xFF8A4700),
    accentGoldText = Color(0xFF6B3700),
    accentGreenText = Color(0xFF146C2E),
    accentRoseText = Color(0xFFB81D2B),
    codeBg = Color(0xFFE5E5EA),
    matrixEmpty = Color(0xFFD1D1D6),
    matrixCurrentBorder = Color(0xFF000000)
)

private val AppleDarkColors = darkColorScheme(
    primary = Color(0xFF409CFF),
    onPrimary = Color(0xFF001D3D),
    primaryContainer = Color(0xFF12263F),
    onPrimaryContainer = Color(0xFFCFE6FF),
    secondary = Color(0xFF9D9BFF),
    onSecondary = Color(0xFF111033),
    secondaryContainer = Color(0xFF23224A),
    onSecondaryContainer = Color(0xFFDFDFFF),
    tertiary = Color(0xFFFFB340),
    onTertiary = Color(0xFF2C1B00),
    background = Color(0xFF000000),
    onBackground = Color(0xFFFFFFFF),
    surface = Color(0xFF1C1C1E),
    onSurface = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFF2C2C2E),
    onSurfaceVariant = Color(0xFF98989F),
    outline = Color(0xFF38383A),
    error = Color(0xFFFF6961),
    onError = Color(0xFF3B0909),
    errorContainer = Color(0xFF281517),
    onErrorContainer = Color(0xFFFF9F99)
)

private val AppleLightColors = lightColorScheme(
    primary = Color(0xFF0055B8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3F0FF),
    onPrimaryContainer = Color(0xFF00326B),
    secondary = Color(0xFF4B48C4),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFECEBFF),
    onSecondaryContainer = Color(0xFF1F1D66),
    tertiary = Color(0xFF8A4700),
    onTertiary = Color.White,
    background = Color(0xFFF2F2F7),
    onBackground = Color(0xFF000000),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF000000),
    surfaceVariant = Color(0xFFE5E5EA),
    onSurfaceVariant = Color(0xFF5C5C60),
    outline = Color(0xFFD1D1D6),
    error = Color(0xFFB81D2B),
    onError = Color.White,
    errorContainer = Color(0xFFFFF0F0),
    onErrorContainer = Color(0xFF7F1D1D)
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF7C3AED),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFF0E7FF),
    onPrimaryContainer = Color(0xFF2D0F5E),
    secondary = Color(0xFF0C667E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD6F7FC),
    onSecondaryContainer = Color(0xFF053844),
    tertiary = Color(0xFFB45309),
    background = Color(0xFFF4F5FA),
    onBackground = Color(0xFF141624),
    surface = Color.White,
    onSurface = Color(0xFF141624),
    surfaceVariant = Color(0xFFE8EBF3),
    onSurfaceVariant = Color(0xFF5A6078),
    outline = Color(0xFFD0D4E4),
    error = Color(0xFFBE123C),
    onError = Color.White,
    errorContainer = Color(0xFFFFF1F2),
    onErrorContainer = Color(0xFF881337)
)

private val LexiTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.2.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

@Composable
fun LexiFlowTheme(
    themeMode: String = "DARK",
    uiStyle: String = UiStyle.APPLE_GLASS.key,
    textScale: Float = DEFAULT_TEXT_SCALE,
    applePalette: String = ApplePalette.NEON_CRIMSON.key,
    content: @Composable () -> Unit
) {
    val dark = when (themeMode) {
        "DARK" -> true
        "LIGHT" -> false
        else -> isSystemInDarkTheme()
    }
    val resolvedStyle = UiStyle.fromKey(uiStyle)
    val resolvedApplePalette = ApplePalette.fromKey(applePalette)
    val palette = when (resolvedStyle) {
        UiStyle.APPLE_GLASS -> when (resolvedApplePalette) {
            ApplePalette.NEON_CRIMSON -> if (dark) AppleNeonDarkLexiColors else AppleNeonLightLexiColors
            ApplePalette.CLASSIC_BLUE -> if (dark) AppleDarkLexiColors else AppleLightLexiColors
        }
        UiStyle.NEON -> if (dark) DarkLexiColors else LightLexiColors
    }
    val scheme = when (resolvedStyle) {
        UiStyle.APPLE_GLASS -> when (resolvedApplePalette) {
            ApplePalette.NEON_CRIMSON -> if (dark) AppleNeonDarkColors else AppleNeonLightColors
            ApplePalette.CLASSIC_BLUE -> if (dark) AppleDarkColors else AppleLightColors
        }
        UiStyle.NEON -> if (dark) DarkColors else LightColors
    }
    val baseDensity = LocalDensity.current
    val effectiveScale = TextScalePreset.clamp(textScale)
    val scaledDensity = Density(
        density = baseDensity.density,
        fontScale = baseDensity.fontScale * effectiveScale
    )
    CompositionLocalProvider(
        LocalLexiColors provides palette,
        LocalUiStyle provides resolvedStyle,
        LocalApplePalette provides resolvedApplePalette,
        LocalDensity provides scaledDensity
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = LexiTypography,
            content = content
        )
    }
}
