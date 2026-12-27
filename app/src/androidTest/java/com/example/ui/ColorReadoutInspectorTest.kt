package com.example.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.R
import com.example.color.CalibrationStatus
import com.example.color.CmykColor
import com.example.color.ColorFormat
import com.example.color.ColorMeasurement
import com.example.color.HslColor
import com.example.color.RgbColor
import com.example.color.SampleRadius
import com.example.color.WhiteBalanceShift
import com.example.color.WhiteReferenceMode
import com.example.ui.theme.ChromaSpoolTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ColorReadoutInspectorTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private fun sampleMeasurement(
        status: CalibrationStatus = CalibrationStatus.OPTIMAL,
        shift: WhiteBalanceShift = WhiteBalanceShift.WARM_CORRECTED
    ) = ColorMeasurement(
        whiteReferenceRaw = RgbColor(235, 220, 200),
        filamentRaw = RgbColor(52, 128, 70),
        filamentCorrected = RgbColor(46, 125, 50),
        hex = "#2E7D32",
        hsl = HslColor(123, 46, 34),
        cmyk = CmykColor(63, 0, 60, 51),
        calibrationStatus = status,
        shift = shift
    )

    @Test
    fun displaysSwatchesAndCyclesColorFormats() {
        val measurement = sampleMeasurement()
        var currentFormat by mutableStateOf(ColorFormat.HEX)

        composeTestRule.setContent {
            ChromaSpoolTheme {
                ColorReadoutInspector(
                    measurement = measurement,
                    selectedColorFormat = currentFormat,
                    whiteReferenceMode = WhiteReferenceMode.WHITE_CARD,
                    sampleRadius = SampleRadius.MEDIUM,
                    onCycleColorFormat = { currentFormat = currentFormat.next() },
                    onWhiteReferenceModeChange = {},
                    onSampleRadiusChange = {},
                    onCopyActiveValue = { _, _ -> }
                )
            }
        }

        composeTestRule.onNodeWithTag("corrected_color_swatch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("raw_color_swatch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("active_color_value_text", useUnmergedTree = true)
            .assertTextEquals("#2E7D32")

        composeTestRule.onNodeWithTag("switch_color_format_button").performClick()
        composeTestRule.onNodeWithTag("active_color_value_text", useUnmergedTree = true)
            .assertTextEquals("46, 125, 50")

        composeTestRule.onNodeWithTag("switch_color_format_button").performClick()
        composeTestRule.onNodeWithTag("active_color_value_text", useUnmergedTree = true)
            .assertTextEquals("123°, 46%, 34%")

        composeTestRule.onNodeWithTag("switch_color_format_button").performClick()
        composeTestRule.onNodeWithTag("active_color_value_text", useUnmergedTree = true)
            .assertTextEquals("63, 0, 60, 51%")

        composeTestRule.onNodeWithTag("switch_color_format_button").performClick()
        composeTestRule.onNodeWithTag("active_color_value_text", useUnmergedTree = true)
            .assertTextEquals("#2E7D32")
    }

    @Test
    fun copyButtonPassesActiveFormatClipboardValue() {
        val measurement = sampleMeasurement()
        var copiedLabel: String? = null
        var copiedValue: String? = null

        composeTestRule.setContent {
            ChromaSpoolTheme {
                ColorReadoutInspector(
                    measurement = measurement,
                    selectedColorFormat = ColorFormat.RGB,
                    whiteReferenceMode = WhiteReferenceMode.WHITE_CARD,
                    sampleRadius = SampleRadius.MEDIUM,
                    onCycleColorFormat = {},
                    onWhiteReferenceModeChange = {},
                    onSampleRadiusChange = {},
                    onCopyActiveValue = { label, value ->
                        copiedLabel = label
                        copiedValue = value
                    }
                )
            }
        }

        composeTestRule.onNodeWithTag("copy_active_color_button").performClick()

        assertEquals("RGB", copiedLabel)
        assertEquals("rgb(46, 125, 50)", copiedValue)
    }

    @Test
    fun diagnosticBannerOpensAndDismissesDetailDialog() {
        val measurement = sampleMeasurement(
            status = CalibrationStatus.CLIPPED_HIGHLIGHTS,
            shift = WhiteBalanceShift.NEUTRAL
        )

        composeTestRule.setContent {
            ChromaSpoolTheme {
                ColorReadoutInspector(
                    measurement = measurement,
                    selectedColorFormat = ColorFormat.HEX,
                    whiteReferenceMode = WhiteReferenceMode.WHITE_CARD,
                    sampleRadius = SampleRadius.MEDIUM,
                    onCycleColorFormat = {},
                    onWhiteReferenceModeChange = {},
                    onSampleRadiusChange = {},
                    onCopyActiveValue = { _, _ -> }
                )
            }
        }

        val res = composeTestRule.activity
        composeTestRule.onNodeWithText(res.getString(R.string.diag_clipped)).assertIsDisplayed()

        composeTestRule.onNodeWithTag("calibration_diagnostic_banner").performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.diag_clipped_detail)).assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.ref_rgb_readout, 235, 220, 200))
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("calibration_modal_dismiss_button").performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.diag_clipped_detail)).assertDoesNotExist()
    }

    @Test
    fun diagnosticDialogStateSurvivesRestoration() {
        val restorationTester = StateRestorationTester(composeTestRule)
        val measurement = sampleMeasurement(status = CalibrationStatus.UNDEREXPOSED)

        restorationTester.setContent {
            ChromaSpoolTheme {
                ColorReadoutInspector(
                    measurement = measurement,
                    selectedColorFormat = ColorFormat.HEX,
                    whiteReferenceMode = WhiteReferenceMode.WHITE_CARD,
                    sampleRadius = SampleRadius.MEDIUM,
                    onCycleColorFormat = {},
                    onWhiteReferenceModeChange = {},
                    onSampleRadiusChange = {},
                    onCopyActiveValue = { _, _ -> }
                )
            }
        }

        val res = composeTestRule.activity
        composeTestRule.onNodeWithTag("calibration_diagnostic_banner").performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.diag_underexposed_detail)).assertIsDisplayed()

        restorationTester.emulateSavedInstanceStateRestore()

        composeTestRule.onNodeWithText(res.getString(R.string.diag_underexposed_detail)).assertIsDisplayed()
    }

    @Test
    fun sampleRadiusAndReferenceModeCallbacksFire() {
        val selectedRadii = mutableListOf<SampleRadius>()
        val selectedModes = mutableListOf<WhiteReferenceMode>()

        composeTestRule.setContent {
            ChromaSpoolTheme {
                ColorReadoutInspector(
                    measurement = sampleMeasurement(),
                    selectedColorFormat = ColorFormat.HEX,
                    whiteReferenceMode = WhiteReferenceMode.WHITE_CARD,
                    sampleRadius = SampleRadius.MEDIUM,
                    onCycleColorFormat = {},
                    onWhiteReferenceModeChange = { selectedModes.add(it) },
                    onSampleRadiusChange = { selectedRadii.add(it) },
                    onCopyActiveValue = { _, _ -> }
                )
            }
        }

        composeTestRule.onNodeWithTag("radius_small_chip").performClick()
        composeTestRule.onNodeWithTag("radius_large_chip").performClick()
        composeTestRule.onNodeWithTag("ref_mode_gray_card").performClick()
        composeTestRule.onNodeWithTag("ref_mode_printer_paper").performClick()

        assertEquals(listOf(SampleRadius.SMALL, SampleRadius.LARGE), selectedRadii)
        assertEquals(
            listOf(WhiteReferenceMode.GRAY_CARD, WhiteReferenceMode.PRINTER_PAPER),
            selectedModes
        )
    }
}
