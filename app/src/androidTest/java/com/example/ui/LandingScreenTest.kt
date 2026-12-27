package com.example.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.DeviceConfigurationOverride
import androidx.compose.ui.test.ForcedSize
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.R
import com.example.color.WhiteReferenceMode
import com.example.ui.theme.ChromaSpoolTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LandingScreenTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun displaysHeroCardActionsAndWorkflowSteps() {
        composeTestRule.setContent {
            ChromaSpoolTheme {
                LandingScreen(
                    selectedReferenceMode = WhiteReferenceMode.WHITE_CARD,
                    onWhiteReferenceModeChange = {},
                    onTakePhoto = {},
                    onChoosePhoto = {}
                )
            }
        }

        val res = composeTestRule.activity
        composeTestRule.onNodeWithTag("landing_hero_card").assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.landing_headline)).assertIsDisplayed()
        composeTestRule.onNodeWithTag("take_photo_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("choose_photo_button").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.step_one_title)).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.step_two_title)).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText(res.getString(R.string.step_three_title)).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun referenceCardSelectionInvokesCallback() {
        val selections = mutableListOf<WhiteReferenceMode>()

        composeTestRule.setContent {
            ChromaSpoolTheme {
                LandingScreen(
                    selectedReferenceMode = WhiteReferenceMode.WHITE_CARD,
                    onWhiteReferenceModeChange = { selections.add(it) },
                    onTakePhoto = {},
                    onChoosePhoto = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("ref_mode_gray_card").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("ref_mode_printer_paper").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("ref_mode_white_card").performScrollTo().performClick()

        assertEquals(
            listOf(
                WhiteReferenceMode.GRAY_CARD,
                WhiteReferenceMode.PRINTER_PAPER,
                WhiteReferenceMode.WHITE_CARD
            ),
            selections
        )
    }

    @Test
    fun primaryPhotoButtonsInvokeCallbacks() {
        var takePhotoClicked = false
        var choosePhotoClicked = false

        composeTestRule.setContent {
            ChromaSpoolTheme {
                LandingScreen(
                    selectedReferenceMode = WhiteReferenceMode.WHITE_CARD,
                    onWhiteReferenceModeChange = {},
                    onTakePhoto = { takePhotoClicked = true },
                    onChoosePhoto = { choosePhotoClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("take_photo_button").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("choose_photo_button").performScrollTo().performClick()

        assertTrue(takePhotoClicked)
        assertTrue(choosePhotoClicked)
    }

    @Test
    fun usesTwoColumnLayoutOnExpandedWidth() {
        composeTestRule.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(840.dp, 600.dp))
            ) {
                ChromaSpoolTheme {
                    LandingScreen(
                        selectedReferenceMode = WhiteReferenceMode.WHITE_CARD,
                        onWhiteReferenceModeChange = {},
                        onTakePhoto = {},
                        onChoosePhoto = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("landing_two_column_layout").assertIsDisplayed()
        composeTestRule.onNodeWithTag("landing_hero_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("take_photo_button").assertIsDisplayed()
    }

    @Test
    fun usesSingleColumnLayoutOnCompactPhoneWidth() {
        composeTestRule.setContent {
            DeviceConfigurationOverride(
                DeviceConfigurationOverride.ForcedSize(DpSize(360.dp, 740.dp))
            ) {
                ChromaSpoolTheme {
                    LandingScreen(
                        selectedReferenceMode = WhiteReferenceMode.WHITE_CARD,
                        onWhiteReferenceModeChange = {},
                        onTakePhoto = {},
                        onChoosePhoto = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("landing_two_column_layout").assertDoesNotExist()
        composeTestRule.onNodeWithTag("landing_hero_card").assertIsDisplayed()
    }
}
