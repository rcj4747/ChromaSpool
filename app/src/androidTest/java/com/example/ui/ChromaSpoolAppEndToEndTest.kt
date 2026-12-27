package com.example.ui

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.R
import com.example.color.ColorFormat
import com.example.color.SampleRadius
import com.example.color.WhiteReferenceMode
import com.example.ui.theme.ChromaSpoolTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class ChromaSpoolAppEndToEndTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    private val tempFiles = mutableListOf<File>()

    @After
    fun tearDown() {
        tempFiles.forEach { it.delete() }
        tempFiles.clear()
    }

    @Test
    fun launchShowsLandingScreenAndTipsSheetCanBeOpenedAndDismissed() {
        val viewModel = ColorimeterViewModel()
        composeTestRule.setContent {
            ChromaSpoolTheme {
                ChromaSpoolApp(viewModel = viewModel)
            }
        }

        val res = composeTestRule.activity
        composeTestRule.onNodeWithText(res.getString(R.string.app_name)).assertIsDisplayed()
        composeTestRule.onNodeWithTag("landing_hero_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("back_to_home_button").assertDoesNotExist()

        composeTestRule.onNodeWithTag("calibration_tips_button").performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.guide_title)).assertIsDisplayed()
        composeTestRule.onNodeWithTag("guide_license_link_card").performScrollTo().assertIsDisplayed()

        composeTestRule.onNodeWithTag("guide_dismiss_button").performScrollTo().performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.guide_title)).assertDoesNotExist()
    }

    @Test
    fun invalidPhotoUriShowsErrorStateAndBackReturnsToLanding() {
        val viewModel = ColorimeterViewModel()
        composeTestRule.setContent {
            ChromaSpoolTheme {
                ChromaSpoolApp(viewModel = viewModel)
            }
        }

        val missingFile = File(composeTestRule.activity.cacheDir, "does_not_exist_test.png")
        composeTestRule.runOnIdle {
            viewModel.loadPhoto(composeTestRule.activity, Uri.fromFile(missingFile))
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule.onAllNodesWithTag("error_photo_view").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithTag("error_photo_view").assertIsDisplayed()
        composeTestRule.onNodeWithTag("error_retry_button").assertIsDisplayed()

        composeTestRule.onNodeWithTag("back_to_home_button").performClick()
        composeTestRule.onNodeWithTag("landing_hero_card").assertIsDisplayed()
    }

    @Test
    fun loadedSyntheticPhotoSupportsFullMeasurementWorkflow() {
        val viewModel = ColorimeterViewModel()
        val testPhotoUri = createSyntheticPhotoUri(
            referenceCardColor = Color.rgb(228, 214, 194),
            filamentColor = Color.rgb(72, 138, 206)
        )

        composeTestRule.setContent {
            ChromaSpoolTheme {
                ChromaSpoolApp(viewModel = viewModel)
            }
        }

        composeTestRule.runOnIdle {
            viewModel.loadPhoto(composeTestRule.activity, testPhotoUri)
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule
                .onAllNodesWithTag("photo_measurement_canvas")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        val res = composeTestRule.activity

        // Verify canvas, reticles, swatches, and optimal calibration status
        composeTestRule.onNodeWithTag("photo_measurement_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reticle_white_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reticle_filament_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("corrected_color_swatch").assertIsDisplayed()
        composeTestRule.onNodeWithTag("raw_color_swatch").assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.diag_optimal)).assertIsDisplayed()

        // Read initial HEX value and verify format cycling HEX -> RGB -> HSL -> CMYK -> HEX
        val initialHex = readActiveColorValue()
        assertTrue("Expected HEX format starting with #, got $initialHex", initialHex.startsWith("#"))

        composeTestRule.onNodeWithTag("switch_color_format_button").performClick()
        val rgbText = readActiveColorValue()
        assertNotEquals(initialHex, rgbText)
        assertEquals(ColorFormat.RGB, (viewModel.uiState.value as ColorimeterUiState.Measuring).selectedColorFormat)

        composeTestRule.onNodeWithTag("switch_color_format_button").performClick()
        assertTrue(readActiveColorValue().contains("°"))

        composeTestRule.onNodeWithTag("switch_color_format_button").performClick()
        assertTrue(readActiveColorValue().endsWith("%"))

        composeTestRule.onNodeWithTag("switch_color_format_button").performClick()
        assertEquals(initialHex, readActiveColorValue())

        // Toggle Original / Balanced preview
        composeTestRule.onNodeWithTag("preview_balanced_button").performClick()
        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            val state = viewModel.uiState.value as? ColorimeterUiState.Measuring
            state != null && state.showBalancedPreview && state.balancedPreviewBitmap != null
        }
        composeTestRule.onNodeWithTag("preview_original_button").performClick()
        composeTestRule.runOnIdle {
            val state = viewModel.uiState.value as ColorimeterUiState.Measuring
            assertEquals(false, state.showBalancedPreview)
        }

        // Switch reference card mode and verify measurement updates
        composeTestRule.onNodeWithTag("ref_mode_gray_card").performScrollTo().performClick()
        composeTestRule.runOnIdle {
            val state = viewModel.uiState.value as ColorimeterUiState.Measuring
            assertEquals(WhiteReferenceMode.GRAY_CARD, state.whiteReferenceMode)
        }
        val grayCardHex = readActiveColorValue()
        assertNotEquals(initialHex, grayCardHex)

        // Switch sample area radius and reset reticles
        composeTestRule.onNodeWithTag("radius_large_chip").performScrollTo().performClick()
        composeTestRule.runOnIdle {
            val state = viewModel.uiState.value as ColorimeterUiState.Measuring
            assertEquals(SampleRadius.LARGE, state.sampleRadius)
        }
        composeTestRule.onNodeWithTag("reset_reticles_button").performClick()

        // Copy active HEX value to clipboard and verify snackbar feedback
        val activeHex = readActiveColorValue()
        composeTestRule.onNodeWithTag("copy_active_color_button").performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.snackbar_copied, activeHex))
            .assertIsDisplayed()
        val clipboardText = composeTestRule.runOnUiThread {
            val clipboard = composeTestRule.activity
                .getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.primaryClip?.getItemAt(0)?.coerceToText(composeTestRule.activity)?.toString()
        }
        assertEquals(activeHex, clipboardText)

        // Return to landing screen via top bar back button
        composeTestRule.onNodeWithTag("back_to_home_button").performClick()
        composeTestRule.onNodeWithTag("landing_hero_card").assertIsDisplayed()
    }

    @Test
    fun clippedReferencePhotoShowsHighlightClippingDiagnosticWarning() {
        val viewModel = ColorimeterViewModel()
        val clippedPhotoUri = createSyntheticPhotoUri(
            referenceCardColor = Color.rgb(255, 255, 255),
            filamentColor = Color.rgb(180, 50, 50)
        )

        composeTestRule.setContent {
            ChromaSpoolTheme {
                ChromaSpoolApp(viewModel = viewModel)
            }
        }

        composeTestRule.runOnIdle {
            viewModel.loadPhoto(composeTestRule.activity, clippedPhotoUri)
        }

        composeTestRule.waitUntil(timeoutMillis = 5_000) {
            composeTestRule
                .onAllNodesWithTag("calibration_diagnostic_banner")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }

        val res = composeTestRule.activity
        composeTestRule.onNodeWithText(res.getString(R.string.diag_clipped)).assertIsDisplayed()

        composeTestRule.onNodeWithTag("calibration_diagnostic_banner").performClick()
        composeTestRule.onNodeWithText(res.getString(R.string.diag_clipped_detail)).assertIsDisplayed()
        composeTestRule.onNodeWithTag("calibration_modal_dismiss_button").performClick()
    }

    private fun readActiveColorValue(): String {
        val node = composeTestRule
            .onNodeWithTag("active_color_value_text", useUnmergedTree = true)
            .fetchSemanticsNode()
        return node.config[SemanticsProperties.Text].joinToString("") { it.text }
    }

    private fun createSyntheticPhotoUri(
        referenceCardColor: Int,
        filamentColor: Int
    ): Uri {
        val width = 400
        val height = 400
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Fill entire background with the reference card color (covers DEFAULT_WHITE_POINT 0.24, 0.78)
        canvas.drawColor(referenceCardColor)

        // Paint filament swatch centered over DEFAULT_FILAMENT_POINT (0.55, 0.46)
        val paint = Paint().apply { color = filamentColor }
        canvas.drawRect(140f, 110f, 300f, 250f, paint)

        val file = File(
            composeTestRule.activity.cacheDir,
            "ui_test_photo_${System.nanoTime()}.png"
        )
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bitmap.recycle()
        tempFiles.add(file)
        return Uri.fromFile(file)
    }
}
