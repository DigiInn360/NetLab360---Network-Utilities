package com.digiinn360.netlab.app.ui.screens.oui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.digiinn360.netlab.app.R
import com.digiinn360.netlab.app.ui.theme.NetLabTheme
import com.digiinn360.netlab.core.network.oui.LocalAdministration
import com.digiinn360.netlab.core.network.oui.MacAddressInfo
import com.digiinn360.netlab.core.network.oui.MacAddressKind
import com.digiinn360.netlab.core.network.oui.MacInputProblem
import com.digiinn360.netlab.core.network.oui.MacLookupEntry
import com.digiinn360.netlab.core.network.oui.OuiBlockSize
import com.digiinn360.netlab.core.network.oui.VendorResult
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * MAC Lookup renders its idle, result and error states. The view model is mocked, so no
 * registry read or clipboard access runs during the test.
 */
@RunWith(AndroidJUnit4::class)
class OuiLookupScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun viewModel(state: OuiLookupUiState): OuiLookupViewModel {
        val viewModel = mockk<OuiLookupViewModel>(relaxed = true)
        every { viewModel.uiState } returns MutableStateFlow(state)
        every { viewModel.recentLookups } returns MutableStateFlow(emptyList())
        return viewModel
    }

    @Test
    fun lookupIsDisabledUntilAnEntryIsTyped() {
        composeRule.setContent {
            NetLabTheme { OuiLookupScreen(viewModel(OuiLookupUiState())) }
        }

        composeRule.onNodeWithTag(OuiLookupTestTags.LOOKUP).assertIsNotEnabled()
        composeRule.onNodeWithTag(OuiLookupTestTags.PASTE).assertIsEnabled()
    }

    @Test
    fun resultsShowTheVendorAndBlockForAnAddress() {
        val address =
            MacLookupEntry.Address(
                input = "B8:27:EB:11:22:33",
                info =
                    MacAddressInfo(
                        hex = "B827EB112233",
                        kind = MacAddressKind.UNICAST,
                        localAdministration = LocalAdministration.UNIVERSAL,
                        vendor = VendorResult.Known("Raspberry Pi Foundation", OuiBlockSize.MA_L),
                    ),
            )
        val state =
            OuiLookupUiState(
                input = "B8:27:EB:11:22:33",
                phase = OuiLookupPhase.Results(listOf(address), truncated = false),
            )
        composeRule.setContent {
            NetLabTheme { OuiLookupScreen(viewModel(state)) }
        }

        composeRule.onNodeWithTag(OuiLookupTestTags.RESULTS).assertIsDisplayed()
        composeRule.onNodeWithText("Raspberry Pi Foundation").assertIsDisplayed()
        composeRule.onNodeWithTag(OuiLookupTestTags.RESULT_ACTIONS).assertIsDisplayed()
    }

    @Test
    fun editInputMovesFocusBackToTheField() {
        val state =
            OuiLookupUiState(
                input = "B8:27:EB",
                phase =
                    OuiLookupPhase.Results(
                        listOf(MacLookupEntry.Rejected("zz", MacInputProblem.LENGTH)),
                        truncated = false,
                    ),
            )
        composeRule.setContent {
            NetLabTheme { OuiLookupScreen(viewModel(state)) }
        }

        composeRule.onNodeWithTag(OuiLookupTestTags.EDIT_INPUT).performScrollTo().performClick()

        composeRule.onNodeWithTag(OuiLookupTestTags.INPUT).assertIsFocused()
    }

    @Test
    fun aFailedLookupShowsItsReasonWithATryAgainAction() {
        val state = OuiLookupUiState(phase = OuiLookupPhase.Failed(OuiLookupFailure.NO_VALID_ENTRY))
        composeRule.setContent {
            NetLabTheme { OuiLookupScreen(viewModel(state)) }
        }

        val context = ApplicationProvider.getApplicationContext<Context>()
        composeRule.onNodeWithText(context.getString(R.string.oui_failed_no_valid_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.oui_retry)).assertIsDisplayed()
    }
}
