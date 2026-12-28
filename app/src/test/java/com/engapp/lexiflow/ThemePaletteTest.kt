package com.engapp.lexiflow

import androidx.compose.ui.graphics.Color
import com.engapp.lexiflow.ui.theme.AppleDarkLexiColors
import com.engapp.lexiflow.ui.theme.AppleLightLexiColors
import com.engapp.lexiflow.ui.theme.AppleNeonDarkLexiColors
import com.engapp.lexiflow.ui.theme.AppleNeonLightLexiColors
import com.engapp.lexiflow.ui.theme.ApplePalette
import com.engapp.lexiflow.ui.theme.DEFAULT_TEXT_SCALE
import com.engapp.lexiflow.ui.theme.DarkLexiColors
import com.engapp.lexiflow.ui.theme.LexiColors
import com.engapp.lexiflow.ui.theme.LightLexiColors
import com.engapp.lexiflow.ui.theme.MAX_TEXT_SCALE
import com.engapp.lexiflow.ui.theme.MIN_TEXT_SCALE
import com.engapp.lexiflow.ui.theme.TextScalePreset
import com.engapp.lexiflow.ui.theme.UiStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

class ThemePaletteTest {

    private fun linearize(channel: Float): Double =
        if (channel <= 0.03928f) channel / 12.92
        else ((channel + 0.055) / 1.055).pow(2.4)

    private fun relativeLuminance(c: Color): Double =
        0.2126 * linearize(c.red) + 0.7152 * linearize(c.green) + 0.0722 * linearize(c.blue)

    private fun contrastRatio(fg: Color, bg: Color): Double {
        val l1 = relativeLuminance(fg)
        val l2 = relativeLuminance(bg)
        val hi = maxOf(l1, l2)
        val lo = minOf(l1, l2)
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun assertReadable(paletteName: String, label: String, fg: Color, bg: Color, minRatio: Double = 4.5) {
        val ratio = contrastRatio(fg, bg)
        assertTrue(
            "$paletteName contrast failed for $label: ${String.format("%.2f", ratio)}:1 (min $minRatio:1)",
            ratio >= minRatio
        )
    }

    private fun verifyPalette(name: String, c: LexiColors) {
        assertReadable(name, "textPrimary on bg", c.textPrimary, c.bg)
        assertReadable(name, "textPrimary on card", c.textPrimary, c.card)
        assertReadable(name, "textPrimary on cardSubtle", c.textPrimary, c.cardSubtle)
        assertReadable(name, "textPrimary on cardTinted", c.textPrimary, c.cardTinted)
        assertReadable(name, "textPrimary on elevated", c.textPrimary, c.elevated)
        assertReadable(name, "textSecondary on bg", c.textSecondary, c.bg)
        assertReadable(name, "textSecondary on card", c.textSecondary, c.card)
        assertReadable(name, "textMuted on card", c.textMuted, c.card)
        assertReadable(name, "accentPurple on card", c.accentPurple, c.card)
        assertReadable(name, "accentViolet on card", c.accentViolet, c.card)
        assertReadable(name, "accentCyan on card", c.accentCyan, c.card)
        assertReadable(name, "accentGold on card", c.accentGold, c.card)
        assertReadable(name, "accentGoldText on card", c.accentGoldText, c.card)
        assertReadable(name, "accentGreenText on card", c.accentGreenText, c.card)
        assertReadable(name, "accentRoseText on card", c.accentRoseText, c.card)
    }

    @Test
    fun darkAndLightPalettesAreDistinct() {
        assertEquals(true, DarkLexiColors.isDark)
        assertEquals(false, LightLexiColors.isDark)
        assertNotEquals(DarkLexiColors.bg, LightLexiColors.bg)
        assertNotEquals(DarkLexiColors.card, LightLexiColors.card)
        assertNotEquals(DarkLexiColors.textPrimary, LightLexiColors.textPrimary)
    }

    @Test
    fun darkPaletteMeetsWcagContrast() {
        verifyPalette("Dark", DarkLexiColors)
    }

    @Test
    fun lightPaletteMeetsWcagContrast() {
        verifyPalette("Light", LightLexiColors)
    }

    @Test
    fun applePalettesMeetWcagContrastAndUiStyleParsesSafely() {
        verifyPalette("AppleDark", AppleDarkLexiColors)
        verifyPalette("AppleLight", AppleLightLexiColors)
        assertEquals(Color(0xFF000000), AppleDarkLexiColors.bg)
        assertEquals(Color(0xFFF2F2F7), AppleLightLexiColors.bg)
        assertEquals(UiStyle.APPLE_GLASS, UiStyle.fromKey(null))
        assertEquals(UiStyle.APPLE_GLASS, UiStyle.fromKey("UNKNOWN"))
        assertEquals(UiStyle.NEON, UiStyle.fromKey("NEON"))
        assertEquals(UiStyle.NEON, UiStyle.fromKey("neon"))
        assertEquals(UiStyle.APPLE_GLASS, UiStyle.fromKey("APPLE_GLASS"))
        assertEquals(UiStyle.APPLE_GLASS, UiStyle.fromKey("apple_glass"))
        // Primary filled Apple buttons with white text must pass WCAG AA (4.5:1)
        assertReadable("ApplePrimaryButton", "white on #0066D6", Color.White, Color(0xFF0066D6))
        assertReadable("AppleGreenButton", "white on #146C2E", Color.White, Color(0xFF146C2E))
        assertReadable("AppleRedButton", "white on #C82333", Color.White, Color(0xFFC82333))
        assertReadable("AppleLightNav", "#0055B8 on #F2F2F7", Color(0xFF0055B8), Color(0xFFF2F2F7))
        assertReadable("AppleLightKnownPill", "#146C2E on #EDEDED", Color(0xFF146C2E), Color(0xFFEDEDED))
        // Apple Dark foreground tints (M3 primary + tinted icon badges on #1C1C1E)
        assertReadable("AppleDarkM3Primary", "#409CFF on #1C1C1E", Color(0xFF409CFF), AppleDarkLexiColors.card)
        assertReadable("AppleDarkM3OnPrimary", "#001D3D on #409CFF", Color(0xFF001D3D), Color(0xFF409CFF))
        assertReadable("AppleDarkRedTint", "#FF6961 on #1C1C1E", Color(0xFFFF6961), AppleDarkLexiColors.card)
        assertReadable("AppleDarkIndigoTint", "#9D9BFF on #1C1C1E", Color(0xFF9D9BFF), AppleDarkLexiColors.card)
    }

    @Test
    fun appleNeonCrimsonPaletteMeetsWcagContrastAndDefaultsCorrectly() {
        verifyPalette("AppleNeonDark", AppleNeonDarkLexiColors)
        verifyPalette("AppleNeonLight", AppleNeonLightLexiColors)
        assertEquals(Color(0xFF000000), AppleNeonDarkLexiColors.bg)
        assertEquals(Color(0xFFF2F2F7), AppleNeonLightLexiColors.bg)

        // Safe parsing defaults to NEON_CRIMSON
        assertEquals(ApplePalette.NEON_CRIMSON, ApplePalette.fromKey(null))
        assertEquals(ApplePalette.NEON_CRIMSON, ApplePalette.fromKey("UNKNOWN"))
        assertEquals(ApplePalette.NEON_CRIMSON, ApplePalette.fromKey("neon_crimson"))
        assertEquals(ApplePalette.CLASSIC_BLUE, ApplePalette.fromKey("CLASSIC_BLUE"))
        assertEquals(ApplePalette.CLASSIC_BLUE, ApplePalette.fromKey("classic_blue"))

        // All Silk Gradient (135°) & SRS buttons with white text must pass WCAG AA (4.5:1)
        listOf(
            "DarkSilkStart" to Color(0xFFE11D68),
            "DarkSilkEnd" to Color(0xFFB91C3C),
            "DarkSolidRose" to Color(0xFFD91B60),
            "LightSilkStart" to Color(0xFFC81E6E),
            "LightSilkEnd" to Color(0xFFA61439),
            "DarkPinkFill" to Color(0xFFD61F74),
            "DarkPurpleMid" to Color(0xFF8B2CE0),
            "DarkCrimsonFill" to Color(0xFFC8193B),
            "DarkPurpleFill" to Color(0xFF7E22CE),
            "DarkPlumHard" to Color(0xFF9D174D),
            "LightPinkFill" to Color(0xFFB81862),
            "LightPurpleFill" to Color(0xFF6D28D9),
            "LightCrimsonFill" to Color(0xFFB91C3C),
            "LightPlumHard" to Color(0xFF831843)
        ).forEach { (label, bg) ->
            assertReadable("AppleNeonButton", "white on $label", Color.White, bg)
        }

        // Foreground tints on Dark card/elevated and Light elevated (#E5E5EA)
        assertReadable("AppleNeonDarkPinkElev", "#FF5CA8 on #2C2C2E", Color(0xFFFF5CA8), AppleNeonDarkLexiColors.elevated)
        assertReadable("AppleNeonDarkPurpleElev", "#C084FC on #2C2C2E", Color(0xFFC084FC), AppleNeonDarkLexiColors.elevated)
        assertReadable("AppleNeonDarkRedElev", "#FF5A78 on #2C2C2E", Color(0xFFFF5A78), AppleNeonDarkLexiColors.elevated)
        assertReadable("AppleNeonLightPinkElev", "#B81862 on #E5E5EA", Color(0xFFB81862), AppleNeonLightLexiColors.elevated)
        assertReadable("AppleNeonLightPurpleElev", "#6D28D9 on #E5E5EA", Color(0xFF6D28D9), AppleNeonLightLexiColors.elevated)
        assertReadable("AppleNeonLightRedElev", "#B91C3C on #E5E5EA", Color(0xFFB91C3C), AppleNeonLightLexiColors.elevated)
    }

    @Test
    fun textScalePreset_defaultsClampsCyclesAndMapsNearest() {
        assertEquals(1.15f, DEFAULT_TEXT_SCALE, 0.001f)
        assertEquals(MIN_TEXT_SCALE, TextScalePreset.clamp(0.3f), 0.001f)
        assertEquals(MAX_TEXT_SCALE, TextScalePreset.clamp(3.0f), 0.001f)
        assertEquals(DEFAULT_TEXT_SCALE, TextScalePreset.clamp(Float.NaN), 0.001f)
        assertEquals(DEFAULT_TEXT_SCALE, TextScalePreset.clamp(Float.POSITIVE_INFINITY), 0.001f)

        assertEquals(TextScalePreset.STANDARD, TextScalePreset.nearest(1.02f))
        assertEquals(TextScalePreset.LARGE, TextScalePreset.nearest(1.14f))
        assertEquals(TextScalePreset.EXTRA_LARGE, TextScalePreset.nearest(1.31f))
        assertEquals(TextScalePreset.MAX, TextScalePreset.nearest(1.42f))

        assertEquals(TextScalePreset.LARGE, TextScalePreset.next(TextScalePreset.STANDARD.scale))
        assertEquals(TextScalePreset.EXTRA_LARGE, TextScalePreset.next(TextScalePreset.LARGE.scale))
        assertEquals(TextScalePreset.MAX, TextScalePreset.next(TextScalePreset.EXTRA_LARGE.scale))
        assertEquals(TextScalePreset.STANDARD, TextScalePreset.next(TextScalePreset.MAX.scale))
    }
}
