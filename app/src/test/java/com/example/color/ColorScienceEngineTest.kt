package com.example.color

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class ColorScienceEngineTest {

    @Test
    fun whiteBalance_neutralWhiteCard_preservesTrueColor() {
        // 92% linear reflectance is ~245 in sRGB
        val whiteCard = RgbColor(245, 245, 245)
        val terracottaFilament = RgbColor(204, 92, 74)

        val result = ColorScienceEngine.whiteBalanceRgb(
            whiteCardRgb = whiteCard,
            filamentRgb = terracottaFilament,
            referenceMode = WhiteReferenceMode.WHITE_CARD
        )

        assertTrue("Expected R near 204, got ${result.r}", abs(result.r - 204) <= 2)
        assertTrue("Expected G near 92, got ${result.g}", abs(result.g - 92) <= 2)
        assertTrue("Expected B near 74, got ${result.b}", abs(result.b - 74) <= 2)
    }

    @Test
    fun whiteBalance_warmLightingCast_neutralizesGrayFilament() {
        val warmWhiteCard = RgbColor(230, 200, 160)
        val warmGrayFilament = RgbColor(138, 120, 96)

        val corrected = ColorScienceEngine.whiteBalanceRgb(
            whiteCardRgb = warmWhiteCard,
            filamentRgb = warmGrayFilament,
            referenceMode = WhiteReferenceMode.WHITE_CARD
        )

        val maxDiff = maxOf(
            abs(corrected.r - corrected.g),
            abs(corrected.g - corrected.b),
            abs(corrected.r - corrected.b)
        )
        assertTrue("Expected neutralized gray, got $corrected", maxDiff <= 3)
    }

    @Test
    fun whiteBalance_grayCard18_preservesMidGrayAndNeutralizesCast() {
        // 18% linear neutral gray encodes to ~118 in sRGB
        val neutralGrayCard = RgbColor(118, 118, 118)
        val filament = RgbColor(45, 160, 195)

        val result = ColorScienceEngine.whiteBalanceRgb(
            whiteCardRgb = neutralGrayCard,
            filamentRgb = filament,
            referenceMode = WhiteReferenceMode.GRAY_CARD
        )

        assertTrue("Expected R near 45, got ${result.r}", abs(result.r - 45) <= 2)
        assertTrue("Expected G near 160, got ${result.g}", abs(result.g - 160) <= 2)
        assertTrue("Expected B near 195, got ${result.b}", abs(result.b - 195) <= 2)

        // Warm-tinted gray card should neutralize a matching warm gray filament back to ~118 neutral
        val warmGrayCard = RgbColor(136, 114, 90)
        val neutralized = ColorScienceEngine.whiteBalanceRgb(
            whiteCardRgb = warmGrayCard,
            filamentRgb = warmGrayCard,
            referenceMode = WhiteReferenceMode.GRAY_CARD
        )
        assertTrue("Expected R near 118, got ${neutralized.r}", abs(neutralized.r - 118) <= 2)
        assertTrue("Expected G near 118, got ${neutralized.g}", abs(neutralized.g - 118) <= 2)
        assertTrue("Expected B near 118, got ${neutralized.b}", abs(neutralized.b - 118) <= 2)
    }

    @Test
    fun whiteBalance_printerPaperMode_compensatesReflectanceAndOba() {
        val neutralPaper = RgbColor(236, 237, 239)
        val whiteCardResult = ColorScienceEngine.whiteBalanceRgb(
            whiteCardRgb = neutralPaper,
            filamentRgb = RgbColor(120, 120, 120),
            referenceMode = WhiteReferenceMode.WHITE_CARD
        )
        val paperResult = ColorScienceEngine.whiteBalanceRgb(
            whiteCardRgb = neutralPaper,
            filamentRgb = RgbColor(120, 120, 120),
            referenceMode = WhiteReferenceMode.PRINTER_PAPER
        )

        // Printer paper target (~85% reflectance) should yield slightly lower exposure than 92% white card
        assertTrue(
            "Expected paper mode (${paperResult.g}) < white card mode (${whiteCardResult.g})",
            paperResult.g < whiteCardResult.g
        )
    }

    @Test
    fun rgbToHsl_primaryRed_isExact() {
        val hsl = ColorScienceEngine.rgbToHsl(RgbColor(255, 0, 0))
        assertEquals(HslColor(0, 100, 50), hsl)
    }

    @Test
    fun rgbToCmyk_pureCyan_isExact() {
        val cmyk = ColorScienceEngine.rgbToCmyk(RgbColor(0, 255, 255))
        assertEquals(CmykColor(100, 0, 0, 0), cmyk)
    }

    @Test
    fun rgbToCmyk_pureBlack_isExact() {
        val cmyk = ColorScienceEngine.rgbToCmyk(RgbColor(0, 0, 0))
        assertEquals(CmykColor(0, 0, 0, 100), cmyk)
    }
}
