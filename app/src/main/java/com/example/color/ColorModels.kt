package com.example.color

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

@Immutable
data class NormalizedPoint(
    val x: Float,
    val y: Float
) {
    fun clamped(): NormalizedPoint = NormalizedPoint(
        x = x.coerceIn(0.01f, 0.99f),
        y = y.coerceIn(0.01f, 0.99f)
    )
}

enum class SampleRadius(val pixelRadius: Int) {
    SMALL(10),
    MEDIUM(26),
    LARGE(50)
}

/**
 * Calibration targets for the reference card/surface behind the filament.
 *
 * - [WHITE_CARD]: Calibrated photographic white card (~92% diffuse neutral reflectance).
 * - [GRAY_CARD]: Calibrated photographic 18% neutral gray card (avoids highlight clipping & HDR roll-off).
 * - [PRINTER_PAPER]: Standard white office/copy paper (~85% diffuse reflectance with subtle
 *   optical-brightener cool-bias compensation) for quick "close enough" everyday measurements.
 */
enum class WhiteReferenceMode(
    val targetLinearR: Float,
    val targetLinearG: Float,
    val targetLinearB: Float
) {
    WHITE_CARD(0.92f, 0.92f, 0.92f),
    GRAY_CARD(0.18f, 0.18f, 0.18f),
    PRINTER_PAPER(0.845f, 0.850f, 0.868f)
}

enum class CalibrationStatus {
    OPTIMAL,
    CLIPPED_HIGHLIGHTS,
    UNDEREXPOSED,
    HIGH_VARIANCE
}

enum class WhiteBalanceShift {
    NEUTRAL,
    WARM_CORRECTED,
    COOL_CORRECTED,
    GREEN_CORRECTED,
    MAGENTA_CORRECTED
}

enum class ReticleTarget {
    NONE,
    WHITE_CARD,
    FILAMENT
}

@Immutable
data class RgbColor(
    val r: Int,
    val g: Int,
    val b: Int
) {
    fun toComposeColor(): Color = Color(r, g, b)

    fun toHex(): String = String.format("#%02X%02X%02X", r, g, b)

    fun toRgbString(): String = "rgb($r, $g, $b)"
}

@Immutable
data class HslColor(
    val h: Int,
    val s: Int,
    val l: Int
) {
    fun toHslString(): String = "hsl(${h}°, ${s}%, ${l}%)"
}

@Immutable
data class CmykColor(
    val c: Int,
    val m: Int,
    val y: Int,
    val k: Int
) {
    fun toCmykString(): String = "cmyk(${c}%, ${m}%, ${y}%, ${k}%)"
}

enum class ColorFormat(val label: String) {
    HEX("HEX"),
    RGB("RGB"),
    HSL("HSL"),
    CMYK("CMYK");

    fun next(): ColorFormat {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }
}

@Immutable
data class ColorMeasurement(
    val whiteReferenceRaw: RgbColor,
    val filamentRaw: RgbColor,
    val filamentCorrected: RgbColor,
    val hex: String,
    val hsl: HslColor,
    val cmyk: CmykColor,
    val calibrationStatus: CalibrationStatus,
    val shift: WhiteBalanceShift
) {
    fun displayValue(format: ColorFormat): String = when (format) {
        ColorFormat.HEX -> hex
        ColorFormat.RGB -> "${filamentCorrected.r}, ${filamentCorrected.g}, ${filamentCorrected.b}"
        ColorFormat.HSL -> "${hsl.h}°, ${hsl.s}%, ${hsl.l}%"
        ColorFormat.CMYK -> "${cmyk.c}, ${cmyk.m}, ${cmyk.y}, ${cmyk.k}%"
    }

    fun clipboardValue(format: ColorFormat): String = when (format) {
        ColorFormat.HEX -> hex
        ColorFormat.RGB -> filamentCorrected.toRgbString()
        ColorFormat.HSL -> hsl.toHslString()
        ColorFormat.CMYK -> cmyk.toCmykString()
    }

    fun toCopyAllSummary(): String = buildString {
        appendLine("HEX: $hex")
        appendLine("RGB: ${filamentCorrected.toRgbString()}")
        appendLine("HSL: ${hsl.toHslString()}")
        append("CMYK: ${cmyk.toCmykString()}")
    }
}
