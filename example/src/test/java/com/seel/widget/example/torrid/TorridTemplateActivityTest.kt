package com.seel.widget.example.torrid

import android.content.Context
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TorridTemplateActivityTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var host: QuoteHost? = null

    @After
    fun tearDown() {
        host?.close()
    }

    @Test
    fun theHolderSurvivesRotationSoAWriteThroughTheOldReferenceIsVisibleAfterwards() {
        host = QuoteHost(context).also { h -> repeat(2) { h.enqueue(TorridFixtures.QUOTE_JSON) } }
        ActivityScenario.launch(TorridTemplateActivity::class.java).use { scenario ->
            lateinit var before: TorridBagState
            scenario.onActivity { before = it.viewModel.state }

            scenario.recreate()
            before.setOptedIn(true)

            scenario.onActivity {
                assertSame(before, it.viewModel.state)
                assertTrue(it.viewModel.state.optedIn)
            }
        }
    }

    @Test
    fun theSavedBundleKeepsTheSubtotalAndTheShoppersChoices() {
        val restored = torridBagStateFrom(TorridBagState(99.5).also { it.setOptedIn(true) }.toBundle())
        assertEquals(99.5, restored.subtotal, 0.0)
        assertTrue(restored.optedIn)
        assertFalse(restored.isMixedCart)

        val mixed = torridBagStateFrom(TorridBagState(99.5).also { it.setMixedCart(true) }.toBundle())
        assertTrue(mixed.isMixedCart)
        assertFalse(mixed.optedIn)
    }

    @Test
    fun afterProcessDeathTheViewModelRestoresTheHolderFromSavedState() {
        val saved = TorridBagState(99.5).also { it.setOptedIn(true) }.toBundle()
        val state = TorridTemplateViewModel(SavedStateHandle(mapOf(TorridTemplateViewModel.STATE_KEY to saved))).state
        assertEquals(99.5, state.subtotal, 0.0)
        assertTrue(state.optedIn)
    }
}
