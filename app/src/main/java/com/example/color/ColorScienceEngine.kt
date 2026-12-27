package com.example.color

import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import androidx.core.graphics.get
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Pure deterministic color science engine implementing:
 * 1. Circular trimmed-mean pixel sampling in linear light (rejects glossy specular glare and layer creases).
 * 2. Bradford Chromatic Adaptation (sRGB -> Linear -> CIE XYZ -> Bradford LMS -> D65 Target -> Linear -> sRGB).
 * 3. Calibration diagnostics (clipped highlights, underexposure, uneven texture).
 * 4. Exact HEX, RGB, HSL, and CMYK conversions plus fast full-frame preview white balancing.
 */
object ColorScienceEngine {

    private data class LinearRgb(val r: Float, val g: Float, val b: Float)

    private data class SampleResult(
        val linear: LinearRgb,
        val srgb: RgbColor,
        val clippedFraction: Float,
        val luminanceStdDev: Float,
        val meanLuminance: Float
    )

    // Precomputed lookup table for fast sRGB [0..255] -> Linear [0..1]
    private val srgbToLinearLut = FloatArray(256) { i ->
        srgbChannelToLinear(i / 255f)
    }

    // Precomputed lookup table for fast Linear [0..1] -> sRGB [0..255]
    private const val LINEAR_LUT_SIZE = 4096
    private val linearToSrgbLut = IntArray(LINEAR_LUT_SIZE + 1) { i ->
        (linearChannelToSrgb(i / LINEAR_LUT_SIZE.toFloat()) * 255f).roundToInt().coerceIn(0, 255)
    }

    // Standard IEC 61966-2-1 sRGB (D65) -> CIE XYZ
    private val srgbToXyz = floatArrayOf(
        0.4124564f, 0.3575761f, 0.1804375f,
        0.2126729f, 0.7151522f, 0.0721750f,
        0.0193339f, 0.1191920f, 0.9503041f
    )

    // Standard CIE XYZ -> sRGB (D65)
    private val xyzToSrgb = floatArrayOf(
        3.2404542f, -1.5371385f, -0.4985314f,
        -0.9692660f, 1.8760108f, 0.0415560f,
        0.0556434f, -0.2040259f, 1.0572252f
    )

    // Bradford cone response matrix
    private val bradfordM = floatArrayOf(
        0.8951000f, 0.2664000f, -0.1614000f,
        -0.7502000f, 1.7135000f, 0.0367000f,
        0.0389000f, -0.0685000f, 1.0296000f
    )

    // Inverse Bradford cone response matrix
    private val bradfordMInv = floatArrayOf(
        0.9869929f, -0.1470543f, 0.1599627f,
        0.4323053f, 0.5183603f, 0.0492912f,
        -0.0085287f, 0.0400428f, 0.9684867f
    )

    // Pre-multiplied sRGB -> LMS and LMS -> sRGB matrices
    private val srgbToLms = multiply3x3(bradfordM, srgbToXyz)
    private val lmsToSrgb = multiply3x3(xyzToSrgb, bradfordMInv)

    fun effectivePixelRadius(
        imageWidth: Int,
        imageHeight: Int,
        sampleRadius: SampleRadius
    ): Int {
        val scaleFactor = (min(imageWidth, imageHeight) / 1080f).coerceIn(0.4f, 1.8f)
        return max(2, (sampleRadius.pixelRadius * scaleFactor).roundToInt())
    }

    fun measure(
        bitmap: Bitmap,
        whitePoint: NormalizedPoint,
        filamentPoint: NormalizedPoint,
        sampleRadius: SampleRadius,
        referenceMode: WhiteReferenceMode
    ): ColorMeasurement {
        val whiteSample = sampleCircularRegion(bitmap, whitePoint, sampleRadius)
        val filamentSample = sampleCircularRegion(bitmap, filamentPoint, sampleRadius)

        val adaptationMatrix = buildAdaptationMatrix(whiteSample.linear, referenceMode)
        val correctedLinear = applyMatrix(adaptationMatrix, filamentSample.linear)
        val correctedRgb = linearToRgbColor(correctedLinear)

        val diagnostic = evaluateCalibration(whiteSample, referenceMode)
        val shift = classifyShift(whiteSample.linear)

        return ColorMeasurement(
            whiteReferenceRaw = whiteSample.srgb,
            filamentRaw = filamentSample.srgb,
            filamentCorrected = correctedRgb,
            hex = correctedRgb.toHex(),
            hsl = rgbToHsl(correctedRgb),
            cmyk = rgbToCmyk(correctedRgb),
            calibrationStatus = diagnostic,
            shift = shift
        )
    }

    /**
     * Pure math helper for direct RGB testing and calibration verification.
     */
    fun whiteBalanceRgb(
        whiteCardRgb: RgbColor,
        filamentRgb: RgbColor,
        referenceMode: WhiteReferenceMode
    ): RgbColor {
        val whiteLin = LinearRgb(
            srgbToLinearLut[whiteCardRgb.r.coerceIn(0, 255)],
            srgbToLinearLut[whiteCardRgb.g.coerceIn(0, 255)],
            srgbToLinearLut[whiteCardRgb.b.coerceIn(0, 255)]
        )
        val filamentLin = LinearRgb(
            srgbToLinearLut[filamentRgb.r.coerceIn(0, 255)],
            srgbToLinearLut[filamentRgb.g.coerceIn(0, 255)],
            srgbToLinearLut[filamentRgb.b.coerceIn(0, 255)]
        )
        val matrix = buildAdaptationMatrix(whiteLin, referenceMode)
        return linearToRgbColor(applyMatrix(matrix, filamentLin))
    }

    /**
     * Renders a white-balanced copy of a downscaled preview bitmap using the same Bradford matrix.
     */
    fun createWhiteBalancedPreview(
        previewSource: Bitmap,
        whiteReferenceBitmap: Bitmap,
        whitePoint: NormalizedPoint,
        sampleRadius: SampleRadius,
        referenceMode: WhiteReferenceMode
    ): Bitmap {
        val whiteSample = sampleCircularRegion(whiteReferenceBitmap, whitePoint, sampleRadius)
        val m = buildAdaptationMatrix(whiteSample.linear, referenceMode)

        val width = previewSource.width
        val height = previewSource.height
        val pixels = IntArray(width * height)
        previewSource.getPixels(pixels, 0, width, 0, 0, width, height)

        val m0 = m[0]; val m1 = m[1]; val m2 = m[2]
        val m3 = m[3]; val m4 = m[4]; val m5 = m[5]
        val m6 = m[6]; val m7 = m[7]; val m8 = m[8]

        for (i in pixels.indices) {
            val px = pixels[i]
            val rLin = srgbToLinearLut[(px ushr 16) and 0xFF]
            val gLin = srgbToLinearLut[(px ushr 8) and 0xFF]
            val bLin = srgbToLinearLut[px and 0xFF]

            val outR = (m0 * rLin + m1 * gLin + m2 * bLin).coerceIn(0f, 1f)
            val outG = (m3 * rLin + m4 * gLin + m5 * bLin).coerceIn(0f, 1f)
            val outB = (m6 * rLin + m7 * gLin + m8 * bLin).coerceIn(0f, 1f)

            val sr = linearToSrgbLut[(outR * LINEAR_LUT_SIZE).toInt()]
            val sg = linearToSrgbLut[(outG * LINEAR_LUT_SIZE).toInt()]
            val sb = linearToSrgbLut[(outB * LINEAR_LUT_SIZE).toInt()]

            pixels[i] = (0xFF shl 24) or (sr shl 16) or (sg shl 8) or sb
        }

        val outBitmap = createBitmap(width, height)
        outBitmap.setPixels(pixels, 0, width, 0, 0, width, height)
        return outBitmap
    }

    private fun sampleCircularRegion(
        bitmap: Bitmap,
        point: NormalizedPoint,
        sampleRadius: SampleRadius
    ): SampleResult {
        val w = bitmap.width
        val h = bitmap.height
        val cx = (point.x * (w - 1)).roundToInt().coerceIn(0, w - 1)
        val cy = (point.y * (h - 1)).roundToInt().coerceIn(0, h - 1)

        val r = effectivePixelRadius(w, h, sampleRadius)
        val stride = when {
            r > 45 -> 3
            r > 20 -> 2
            else -> 1
        }

        val x0 = (cx - r).coerceAtLeast(0)
        val x1 = (cx + r).coerceAtMost(w - 1)
        val y0 = (cy - r).coerceAtLeast(0)
        val y1 = (cy + r).coerceAtMost(h - 1)

        val boxW = x1 - x0 + 1
        val boxH = y1 - y0 + 1
        val boxPixels = IntArray(boxW * boxH)
        bitmap.getPixels(boxPixels, 0, boxW, x0, y0, boxW, boxH)

        val rSq = r * r
        val capacity = ((boxW / stride + 1) * (boxH / stride + 1)).coerceAtLeast(1)
        val lumList = FloatArray(capacity)
        val rLinList = FloatArray(capacity)
        val gLinList = FloatArray(capacity)
        val bLinList = FloatArray(capacity)
        var count = 0
        var clippedCount = 0

        var y = y0
        while (y <= y1) {
            val dy = y - cy
            val dySq = dy * dy
            val rowOffset = (y - y0) * boxW
            var x = x0
            while (x <= x1) {
                val dx = x - cx
                if (dx * dx + dySq <= rSq) {
                    val px = boxPixels[rowOffset + (x - x0)]
                    val ri = (px ushr 16) and 0xFF
                    val gi = (px ushr 8) and 0xFF
                    val bi = px and 0xFF

                    if (ri >= 252 || gi >= 252 || bi >= 252) {
                        clippedCount++
                    }

                    val rl = srgbToLinearLut[ri]
                    val gl = srgbToLinearLut[gi]
                    val bl = srgbToLinearLut[bi]
                    val lum = 0.2126f * rl + 0.7152f * gl + 0.0722f * bl

                    rLinList[count] = rl
                    gLinList[count] = gl
                    bLinList[count] = bl
                    lumList[count] = lum
                    count++
                }
                x += stride
            }
            y += stride
        }

        if (count == 0) {
            val px = bitmap[cx, cy]
            val ri = (px ushr 16) and 0xFF
            val gi = (px ushr 8) and 0xFF
            val bi = px and 0xFF
            val rl = srgbToLinearLut[ri]
            val gl = srgbToLinearLut[gi]
            val bl = srgbToLinearLut[bi]
            val lum = 0.2126f * rl + 0.7152f * gl + 0.0722f * bl
            return SampleResult(
                linear = LinearRgb(rl, gl, bl),
                srgb = RgbColor(ri, gi, bi),
                clippedFraction = if (ri >= 252 || gi >= 252 || bi >= 252) 1f else 0f,
                luminanceStdDev = 0f,
                meanLuminance = lum
            )
        }

        // Compute luminance stats across all pixels in disc
        var lumSum = 0f
        for (i in 0 until count) lumSum += lumList[i]
        val meanLum = lumSum / count
        var lumVarSum = 0f
        for (i in 0 until count) {
            val d = lumList[i] - meanLum
            lumVarSum += d * d
        }
        val stdDev = sqrt(lumVarSum / count)

        // Sort indices by luminance for 10% trimmed mean (drops specular highlights & deep creases)
        val indices = IntArray(count) { it }
        if (count >= 10) {
            // Simple insertion/quicksort via boxed Array only on small sample sizes (~50-900 pixels)
            val sortedIdx = indices.sortedBy { lumList[it] }
            val trim = (count * 0.10f).toInt().coerceAtMost((count - 1) / 3)
            var sumR = 0f
            var sumG = 0f
            var sumB = 0f
            val usedCount = count - 2 * trim
            for (k in trim until (count - trim)) {
                val idx = sortedIdx[k]
                sumR += rLinList[idx]
                sumG += gLinList[idx]
                sumB += bLinList[idx]
            }
            val lin = LinearRgb(sumR / usedCount, sumG / usedCount, sumB / usedCount)
            return SampleResult(
                linear = lin,
                srgb = linearToRgbColor(lin),
                clippedFraction = clippedCount.toFloat() / count,
                luminanceStdDev = stdDev,
                meanLuminance = meanLum
            )
        } else {
            var sumR = 0f
            var sumG = 0f
            var sumB = 0f
            for (i in 0 until count) {
                sumR += rLinList[i]
                sumG += gLinList[i]
                sumB += bLinList[i]
            }
            val lin = LinearRgb(sumR / count, sumG / count, sumB / count)
            return SampleResult(
                linear = lin,
                srgb = linearToRgbColor(lin),
                clippedFraction = clippedCount.toFloat() / count,
                luminanceStdDev = stdDev,
                meanLuminance = meanLum
            )
        }
    }

    private fun buildAdaptationMatrix(
        measuredWhiteLinear: LinearRgb,
        referenceMode: WhiteReferenceMode
    ): FloatArray {
        val safeWhite = LinearRgb(
            r = measuredWhiteLinear.r.coerceAtLeast(0.015f),
            g = measuredWhiteLinear.g.coerceAtLeast(0.015f),
            b = measuredWhiteLinear.b.coerceAtLeast(0.015f)
        )
        val targetWhite = LinearRgb(
            r = referenceMode.targetLinearR,
            g = referenceMode.targetLinearG,
            b = referenceMode.targetLinearB
        )

        val srcLms = applyMatrix(srgbToLms, safeWhite)
        val dstLms = applyMatrix(srgbToLms, targetWhite)

        // Clamp cone scaling ratios safely so extreme shadows don't explode noise
        val scaleL = (dstLms.r / srcLms.r.coerceAtLeast(0.01f)).coerceIn(0.25f, 4.5f)
        val scaleM = (dstLms.g / srcLms.g.coerceAtLeast(0.01f)).coerceIn(0.25f, 4.5f)
        val scaleS = (dstLms.b / srcLms.b.coerceAtLeast(0.01f)).coerceIn(0.25f, 4.5f)

        val diag = floatArrayOf(
            scaleL, 0f, 0f,
            0f, scaleM, 0f,
            0f, 0f, scaleS
        )

        val scaledSrgbToLms = multiply3x3(diag, srgbToLms)
        return multiply3x3(lmsToSrgb, scaledSrgbToLms)
    }

    private fun evaluateCalibration(
        whiteSample: SampleResult,
        referenceMode: WhiteReferenceMode
    ): CalibrationStatus {
        val underexposedThreshold = if (referenceMode == WhiteReferenceMode.GRAY_CARD) 0.03f else 0.08f
        val varianceThreshold = if (referenceMode == WhiteReferenceMode.GRAY_CARD) 0.07f else 0.11f
        return when {
            whiteSample.clippedFraction > 0.35f -> CalibrationStatus.CLIPPED_HIGHLIGHTS
            whiteSample.meanLuminance < underexposedThreshold -> CalibrationStatus.UNDEREXPOSED
            whiteSample.luminanceStdDev > varianceThreshold -> CalibrationStatus.HIGH_VARIANCE
            else -> CalibrationStatus.OPTIMAL
        }
    }

    private fun classifyShift(whiteLin: LinearRgb): WhiteBalanceShift {
        val r = whiteLin.r.coerceAtLeast(0.001f)
        val g = whiteLin.g.coerceAtLeast(0.001f)
        val b = whiteLin.b.coerceAtLeast(0.001f)
        val rbRatio = r / b
        val gRatio = g / ((r + b) * 0.5f)
        return when {
            rbRatio > 1.12f -> WhiteBalanceShift.WARM_CORRECTED
            rbRatio < 0.89f -> WhiteBalanceShift.COOL_CORRECTED
            gRatio > 1.08f -> WhiteBalanceShift.GREEN_CORRECTED
            gRatio < 0.92f -> WhiteBalanceShift.MAGENTA_CORRECTED
            else -> WhiteBalanceShift.NEUTRAL
        }
    }

    fun rgbToHsl(rgb: RgbColor): HslColor {
        val r = rgb.r / 255f
        val g = rgb.g / 255f
        val b = rgb.b / 255f
        val maxC = max(r, max(g, b))
        val minC = min(r, min(g, b))
        val delta = maxC - minC

        val l = (maxC + minC) / 2f
        val s = if (delta == 0f) {
            0f
        } else {
            delta / (1f - abs(2f * l - 1f))
        }

        val h = when {
            delta == 0f -> 0f
            maxC == r -> 60f * (((g - b) / delta) % 6f)
            maxC == g -> 60f * (((b - r) / delta) + 2f)
            else -> 60f * (((r - g) / delta) + 4f)
        }
        val normalizedH = ((h % 360f) + 360f) % 360f

        return HslColor(
            h = normalizedH.roundToInt() % 360,
            s = (s * 100f).roundToInt().coerceIn(0, 100),
            l = (l * 100f).roundToInt().coerceIn(0, 100)
        )
    }

    fun rgbToCmyk(rgb: RgbColor): CmykColor {
        val r = rgb.r / 255f
        val g = rgb.g / 255f
        val b = rgb.b / 255f
        val k = 1f - max(r, max(g, b))
        if (k >= 0.9999f) {
            return CmykColor(c = 0, m = 0, y = 0, k = 100)
        }
        val denom = 1f - k
        val c = (1f - r - k) / denom
        val m = (1f - g - k) / denom
        val y = (1f - b - k) / denom
        return CmykColor(
            c = (c * 100f).roundToInt().coerceIn(0, 100),
            m = (m * 100f).roundToInt().coerceIn(0, 100),
            y = (y * 100f).roundToInt().coerceIn(0, 100),
            k = (k * 100f).roundToInt().coerceIn(0, 100)
        )
    }

    private fun linearToRgbColor(lin: LinearRgb): RgbColor {
        val r = linearChannelToSrgb(lin.r.coerceIn(0f, 1f))
        val g = linearChannelToSrgb(lin.g.coerceIn(0f, 1f))
        val b = linearChannelToSrgb(lin.b.coerceIn(0f, 1f))
        return RgbColor(
            r = (r * 255f).roundToInt().coerceIn(0, 255),
            g = (g * 255f).roundToInt().coerceIn(0, 255),
            b = (b * 255f).roundToInt().coerceIn(0, 255)
        )
    }

    private fun srgbChannelToLinear(c: Float): Float {
        return if (c <= 0.04045f) {
            c / 12.92f
        } else {
            ((c + 0.055f) / 1.055f).pow(2.4f)
        }
    }

    private fun linearChannelToSrgb(c: Float): Float {
        return if (c <= 0.0031308f) {
            12.92f * c
        } else {
            1.055f * c.pow(1f / 2.4f) - 0.055f
        }
    }

    private fun applyMatrix(m: FloatArray, v: LinearRgb): LinearRgb {
        return LinearRgb(
            r = m[0] * v.r + m[1] * v.g + m[2] * v.b,
            g = m[3] * v.r + m[4] * v.g + m[5] * v.b,
            b = m[6] * v.r + m[7] * v.g + m[8] * v.b
        )
    }

    private fun multiply3x3(a: FloatArray, b: FloatArray): FloatArray {
        val out = FloatArray(9)
        for (row in 0..2) {
            for (col in 0..2) {
                out[row * 3 + col] =
                    a[row * 3] * b[col] +
                    a[row * 3 + 1] * b[3 + col] +
                    a[row * 3 + 2] * b[6 + col]
            }
        }
        return out
    }
}
