package com.seel.widget.example.torrid

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.seel.widget.ui.SeelCheckoutPlusView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TorridScreensTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun checkoutPlus(): SeelCheckoutPlusView {
        fun find(v: View): SeelCheckoutPlusView? =
            if (v is SeelCheckoutPlusView) v
            else (v as? ViewGroup)?.let { g -> (0 until g.childCount).firstNotNullOfOrNull { find(g.getChildAt(it)) } }
        return find(rule.activity.window.decorView)!!
    }

    private fun shipOnly() = TorridBagState().also { it.setQuote(TorridFixtures.quote()) }

    @Test
    fun checkoutPlusOptsInAndNavigatesOnce() {
        val state = shipOnly()
        var navigated = 0
        rule.setContent { TorridBagScreen(state, widget = {}, onNavigate = { navigated++ }) }
        rule.runOnIdle { checkoutPlus().getChildAt(0).performClick() }
        rule.waitForIdle()
        assertTrue(state.optedIn)
        assertEquals(1, navigated)
    }

    @Test
    fun checkoutOptsOutAndNavigatesOnce() {
        val state = shipOnly().also { it.setOptedIn(true) }
        var navigated = 0
        rule.setContent { TorridBagScreen(state, widget = {}, onNavigate = { navigated++ }) }
        rule.runOnIdle { checkoutPlus().getChildAt(1).performClick() }
        rule.waitForIdle()
        assertFalse(state.optedIn)
        assertEquals(1, navigated)
    }

    @Test
    fun theWorryFreeRowAppearsLiveWhenOptedIn() {
        val state = shipOnly()
        rule.setContent { TorridBagScreen(state, widget = {}, onNavigate = {}) }
        rule.onNodeWithText("Worry-Free Purchase®").assertDoesNotExist()
        rule.runOnIdle { state.setOptedIn(true) }
        rule.onNodeWithText("Worry-Free Purchase®").assertIsDisplayed()
        rule.onNodeWithText("\$213.85").assertIsDisplayed()
    }

    @Test
    fun scenariosDriveTheHolder() {
        val state = shipOnly()
        TorridScenario.OPTED_IN.applyTo(state)
        assertTrue(state.showsWorryFreeRow)
        TorridScenario.MIXED.applyTo(state)
        assertTrue(state.isMixedCart && !state.optedIn)
        TorridScenario.LOADING.applyTo(state)
        assertTrue(state.isLoading && state.price == null)
        TorridScenario.ERROR.applyTo(state)
        assertTrue(state.quote == null && state.checkoutPlusState().quotePrice == null)
        TorridScenario.SHIP_ONLY.applyTo(state)
        assertTrue(state.price == 1.98 && !state.optedIn && !state.isMixedCart)
    }

    @Test
    fun previewRendersTheProviderWithTheFixtureQuote() {
        rule.setContent { LayoutProviderPreview(TorridCheckoutCardLayout(TorridCheckoutCardLayout.Mode.READ_ONLY)) }
        rule.waitForIdle()
        assertTrue(rule.activity.window.decorView.texts().contains("Worry-Free Purchase® for \$1.98"))
    }

    @Test
    fun theOptInSurvivesRecreation() {
        val restoration = StateRestorationTester(rule)
        var state: TorridBagState? = null
        restoration.setContent {
            state = rememberSaveable(saver = TorridBagStateSaver) { TorridBagState() }
        }
        rule.runOnIdle { state!!.setOptedIn(true) }
        restoration.emulateSavedInstanceStateRestore()
        rule.runOnIdle { assertTrue(state!!.optedIn) }
    }
}
