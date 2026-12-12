package com.seel.widget.example.torrid

import com.google.gson.Gson
import com.seel.widget.models.QuotesResponse
import com.seel.widget.theme.SeelCheckoutPlusLabels
import com.seel.widget.ui.layout.ToggleStyle
import com.seel.widget.ui.layout.WFPWidgetLayoutData
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Paparazzi swaps the unit-test android.jar for layoutlib, whose Typeface only initialises under Robolectric.
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TorridBagStateTest {

    private val copy = TorridTheme.make().checkoutPlusCopy

    private fun state(quoteJson: String? = TorridFixtures.QUOTE_JSON, subtotal: Double = TorridFixtures.BAG_SUBTOTAL) =
        TorridBagState(subtotal).also { s ->
            quoteJson?.let { s.setQuote(Gson().fromJson(it, QuotesResponse::class.java)) }
        }

    private fun resolved(s: TorridBagState) = SeelCheckoutPlusLabels.resolve(s.checkoutPlusState(), copy)

    @Test
    fun shipOnlyShowsTheTorridCheckoutPlusStringsAndNoSummaryRow() {
        val s = state()
        val r = resolved(s)
        assertTrue(r.primaryEnabled)
        assertEquals("CHECKOUT+ | \$213.85", r.primaryTitle)
        assertEquals("\$211.87 + \$1.98 Worry-Free Purchase®", r.primarySubtitle)
        assertEquals("CHECKOUT | \$211.87", r.secondaryTitle)
        assertFalse(s.showsWorryFreeRow)
        assertEquals("211.87", s.total.toPlainString())
    }

    @Test
    fun optedInAddsTheRowAndTheTotalIncludesThePrice() {
        val s = state()
        s.setOptedIn(true)
        assertTrue(s.showsWorryFreeRow)
        assertEquals("\$1.98", s.money(s.price!!))
        assertEquals("213.85", s.total.toPlainString())
        assertEquals("\$213.85", s.money(s.total))
        assertTrue(resolved(s).primaryEnabled)
    }

    @Test
    fun optedInThenQuoteErrorDropsTheRowAndHidesCheckoutPlus() {
        val s = state()
        s.setOptedIn(true)
        s.setQuote(null)
        assertFalse(s.showsWorryFreeRow)
        assertEquals("211.87", s.total.toPlainString())
        assertFalse(resolved(s).primaryVisible)
        assertNull(s.checkoutPlusState().quotePrice)
    }

    @Test
    fun theRowComesBackWhenAnAcceptedQuoteReturnsAfterAnError() {
        val s = state()
        s.setOptedIn(true)
        s.setQuote(null)
        s.setQuote(state().quote)
        assertTrue(s.showsWorryFreeRow)
        assertEquals("213.85", s.total.toPlainString())
    }

    @Test
    fun rejectedAndUnknownStatusesDropTheRowAndHideCheckoutPlus() {
        for (json in listOf(rejected(TorridFixtures.QUOTE_JSON), unknownStatus(TorridFixtures.QUOTE_JSON))) {
            val s = state(json)
            s.setOptedIn(true)
            assertFalse(s.showsWorryFreeRow)
            assertEquals("211.87", s.total.toPlainString())
            assertFalse(resolved(s).primaryVisible)
        }
    }

    @Test
    fun anAcceptedQuoteWithoutAUsablePriceIsNotPricedOrShown() {
        for (price in listOf(null, Double.NaN, Double.POSITIVE_INFINITY)) {
            val s = state()
            s.quote!!.price = price
            s.setOptedIn(true)
            assertNull(s.price)
            assertFalse(s.showsWorryFreeRow)
            assertFalse(TorridCardParts.shouldShow(WFPWidgetLayoutData(s.quote, false, ToggleStyle.CHECKBOX_STYLE, true, null, null, null, true)))
        }
    }

    @Test
    fun mixedCartDisablesCheckoutPlusWithTheHostReasonAndRefusesOptIn() {
        val s = state()
        s.setMixedCart(true)
        s.setOptedIn(true)
        assertFalse(s.optedIn)
        val r = resolved(s)
        assertTrue(r.primaryVisible)
        assertFalse(r.primaryEnabled)
        assertEquals("Worry-Free Purchase® is only available when all items ship to your home.", r.primarySubtitle)
    }

    @Test
    fun turningOnMixedCartClearsAnExistingOptIn() {
        val s = state()
        s.setOptedIn(true)
        s.setMixedCart(true)
        assertFalse(s.optedIn)
        assertFalse(s.showsWorryFreeRow)
        assertEquals("211.87", s.total.toPlainString())
    }

    @Test
    fun loadingHasNoPriceAndNoRow() {
        val s = state()
        s.setOptedIn(true)
        s.setLoading(true)
        assertNull(s.price)
        assertFalse(s.showsWorryFreeRow)
        val r = resolved(s)
        assertTrue(r.primaryLoading)
        assertFalse(r.primaryEnabled)
    }

    @Test
    fun totalsRoundHalfUpInDecimalNotBinary() {
        // 1.005 is 1.00499999999999989... as a Double, so Math.round(x * 100) / 100.0 gives 1.0; the
        // contract wants 1.01.
        val s = TorridBagState(1.005)
        s.setQuote(state().quote)
        assertEquals("1.005", BigDecimal.valueOf(1.005).toPlainString())
        assertEquals("1.01", s.total.toPlainString())
        assertEquals("\$1.01", s.money(1.005))
    }
}
