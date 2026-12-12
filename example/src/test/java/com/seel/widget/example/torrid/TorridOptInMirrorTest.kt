package com.seel.widget.example.torrid

import android.content.Context
import android.os.Looper
import android.widget.CheckBox
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TorridOptInMirrorTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var host: QuoteHost
    private val state = TorridBagState()

    @Before
    fun setUp() {
        host = QuoteHost(context)
        host.view.setLayoutProvider(TorridCheckoutCardLayout(TorridCheckoutCardLayout.Mode.CHECKBOX))
        host.view.bindTo(state)
    }

    @After
    fun tearDown() = host.close()

    @Test
    fun anOptedOutHolderStaysOptedOutAfterTheFirstQuoteAndTapsLandInTheHolder() {
        host.load(TorridFixtures.QUOTE_JSON)
        assertNotNull(state.quote)
        assertEquals(1.98, state.price!!, 0.0)
        assertFalse(state.optedIn)
        assertEquals("211.87", state.total.toPlainString())

        val checkbox = host.view.all<CheckBox>().single()
        checkbox.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(state.optedIn)
        assertTrue(state.showsWorryFreeRow)
        assertEquals("213.85", state.total.toPlainString())

        checkbox.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(state.optedIn)
    }

    @Test
    fun aRefusedOptInInAMixedCartLeavesTheCheckboxUnchecked() {
        state.setMixedCart(true)
        host.load(TorridFixtures.QUOTE_JSON)
        val checkbox = host.view.all<CheckBox>().single()
        checkbox.performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertFalse(state.optedIn)
        assertFalse(checkbox.isChecked)
    }

    @Test
    fun aRejectedQuoteArrivesWithoutAPriceSoCheckoutPlusStaysHidden() {
        host.load(rejected(TorridFixtures.QUOTE_JSON))
        assertNotNull(state.quote)
        assertEquals(null, state.price)
        assertFalse(state.optedIn)
    }

    @Test
    fun aQuoteErrorKeepsTheShoppersOptInAndTheNextAcceptedQuoteRestoresCoverage() {
        host.load(TorridFixtures.QUOTE_JSON)
        host.view.all<CheckBox>().single().performClick()
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(state.optedIn)

        host.loadError()
        assertTrue(state.optedIn)
        assertNull(state.quote)
        assertNull(state.price)
        assertFalse(state.showsWorryFreeRow)
        assertEquals("211.87", state.total.toPlainString())

        host.load(TorridFixtures.QUOTE_JSON)
        assertTrue(state.optedIn)
        assertTrue(state.showsWorryFreeRow)
        assertEquals("213.85", state.total.toPlainString())
        assertTrue(host.view.all<CheckBox>().single().isChecked)
    }

    @Test
    fun aRejectedQuoteKeepsTheShoppersOptInWithoutPricingIt() {
        host.load(TorridFixtures.QUOTE_JSON)
        host.view.all<CheckBox>().single().performClick()
        shadowOf(Looper.getMainLooper()).idle()

        host.load(rejected(TorridFixtures.QUOTE_JSON))

        assertTrue(state.optedIn)
        assertNull(state.price)
        assertFalse(state.showsWorryFreeRow)
    }
}
