package com.seel.widget.example.torrid

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasAnyChild
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.seel.widget.ui.SeelCheckoutPlusView
import com.seel.widget.ui.SeelWFPView
import com.seel.widget.ui.layout.WFPWidgetLayoutProvider
import org.junit.After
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
    fun aCardRemovedWhileItsQuoteIsInFlightDoesNotWriteIntoTheHolder() {
        val state = shipOnly()
        val server = quoteHost().server
        var show by mutableStateOf(true)
        rule.setContent {
            if (show) TorridCard(state, { TorridCheckoutCardLayout(TorridCheckoutCardLayout.Mode.CHECKBOX) })
        }
        awaitMain { server.requestCount == 1 }
        val released = wfpViews().single()

        show = false
        rule.waitForIdle()
        quoteHost().enqueue(TorridFixtures.QUOTE_JSON.replace("1.98", "9.99"))
        awaitMain { released.texts().any { it.endsWith("\$9.99") } }

        assertEquals(1.98, state.price!!, 0.0)
    }

    @Test
    fun theCheckoutScreenRequestsOneQuoteAndRendersTheReviewCardFromTheHolder() {
        val state = TorridBagState()
        repeat(3) { quoteHost().enqueue(TorridFixtures.QUOTE_JSON) }
        rule.setContent { TorridTemplateApp(state) }
        awaitMain { state.quote != null }

        rule.runOnIdle { checkoutPlus().getChildAt(0).performClick() }
        rule.waitForIdle()
        awaitMain { quoteHost().server.requestCount >= 2 }
        rule.waitForIdle()

        assertEquals(1, wfpViews().size)
        assertEquals(2, quoteHost().server.requestCount)
        assertEquals(2, rule.activity.window.decorView.texts().count { it == "Worry-Free Purchase® for \$1.98" })
    }

    @Test
    fun theReviewCardIsHiddenUntilTheShopperOptsIn() {
        val state = TorridBagState()
        repeat(3) { quoteHost().enqueue(TorridFixtures.QUOTE_JSON) }
        rule.setContent { TorridTemplateApp(state) }
        awaitMain { state.quote != null }
        rule.runOnIdle { checkoutPlus().getChildAt(1).performClick() }
        rule.waitForIdle()
        awaitMain { quoteHost().server.requestCount >= 2 }
        rule.waitForIdle()

        assertFalse(state.optedIn)
        assertEquals(1, rule.activity.window.decorView.texts().count { it == "Worry-Free Purchase® for \$1.98" })
        rule.onNodeWithText("Review").assertDoesNotExist()
    }

    @Test
    fun theScenarioPickerScrollsSidewaysAndStaysBelowATallScreen() {
        val state = TorridBagState()
        quoteHost().enqueue(TorridFixtures.QUOTE_JSON)
        rule.setContent { TorridTemplateApp(state) }
        awaitMain { state.quote != null }

        rule.onNodeWithText(TorridScenario.SHIP_ONLY.label).assertIsDisplayed()
        rule.onNode(hasAnyChild(hasText(TorridScenario.SHIP_ONLY.label)), useUnmergedTree = true)
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange))
    }

    @Test
    fun learnMoreOnTheReviewCardOpensTheInfoCard() {
        val state = shipOnly().also { it.setOptedIn(true) }
        rule.setContent { TorridReviewCard(state, { TorridCheckoutCardLayout(TorridCheckoutCardLayout.Mode.READ_ONLY) }) }
        rule.waitForIdle()
        rule.onNode(isDialog()).assertDoesNotExist()

        val learnMore = rule.activity.window.decorView.all<TextView>().first { it.text.toString().replace('\u00A0', ' ').contains("Learn more") }
        rule.runOnIdle { learnMore.performClick() }
        rule.waitForIdle()

        rule.onNode(isDialog()).assertExists()
    }

    @Test
    fun theReviewInfoCardChoicesWriteTheHolderAndDismiss() {
        val state = shipOnly()
        var dismissed = 0
        val actions = torridInfoActions(rule.activity, state) { dismissed++ }

        actions.onOptIn.run()
        assertTrue(state.optedIn)
        actions.onNoNeed.run()
        assertFalse(state.optedIn)
        assertEquals(2, dismissed)

        TorridScenario.MIXED.applyTo(state)
        actions.onOptIn.run()
        assertFalse("a mixed cart refuses the opt-in", state.optedIn)
    }

    private var host: QuoteHost? = null

    private fun quoteHost() = host ?: QuoteHost(rule.activity.applicationContext).also { host = it }

    @After
    fun tearDown() {
        host?.close()
    }

    private fun wfpViews() = rule.activity.window.decorView.all<SeelWFPView>()

    @Test
    fun eachCardGetsItsOwnProviderInstance() {
        val state = shipOnly()
        val made = mutableListOf<WFPWidgetLayoutProvider>()
        val factory = { TorridCheckoutCardLayout(TorridCheckoutCardLayout.Mode.CHECKBOX).also { made += it } }
        rule.setContent {
            TorridCard(state, factory)
            TorridCard(state, factory)
            TorridReviewCard(state, factory)
        }
        rule.waitForIdle()
        assertEquals(3, made.size)
        assertEquals(3, made.toSet().size)
    }
}
