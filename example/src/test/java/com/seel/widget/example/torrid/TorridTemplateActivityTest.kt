package com.seel.widget.example.torrid

import android.content.Context
import android.os.Looper
import androidx.lifecycle.SavedStateHandle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.seel.widget.ui.SeelWFPInfoActivity
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
// Its own Robolectric sandbox (a distinct instrumentation config): after this class launches the real activity, the
// Compose rule tests sharing its sandbox never went idle (AppNotIdleException), whichever fix was in place.
@Config(sdk = [34], instrumentedPackages = ["com.seel.widget.example.torrid.isolated"])
class TorridTemplateActivityTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private var host: QuoteHost? = null

    @After
    fun tearDown() {
        host?.close()
        SeelWFPInfoActivity.setStaticCallbacks(null, null, null, null)
    }

    // The info activity calls this listener for its Opt in button and keeps it across a rotation.
    private fun infoScreenOptIn(): SeelWFPInfoActivity.OptedInClickListener? =
        SeelWFPInfoActivity::class.java.getDeclaredField("staticOptedInClickListener")
            .apply { isAccessible = true }
            .get(null) as SeelWFPInfoActivity.OptedInClickListener?

    @Test
    fun anInfoScreenOptInAfterARotationReachesTheViewModelHolder() {
        host = QuoteHost(context).also { h -> repeat(4) { h.enqueue(TorridFixtures.QUOTE_JSON) } }
        ActivityScenario.launch(TorridTemplateActivity::class.java).use { scenario ->
            lateinit var before: TorridBagState
            scenario.onActivity { before = it.viewModel.state }
            awaitMain { before.quote != null }
            scenario.onActivity { it.window.decorView.textView(TorridCardParts.LEARN_MORE).performClick() }
            val optIn = infoScreenOptIn()
            assertNotNull("Learn more should have opened the info screen", optIn)

            scenario.recreate()
            optIn!!.onOptedInClicked()
            shadowOf(Looper.getMainLooper()).idle()

            scenario.onActivity {
                assertSame(before, it.viewModel.state)
                assertTrue(it.viewModel.state.optedIn)
            }
        }
    }

    @Test
    fun aQuoteThatLandsLateOnTheCardReleasedByARotationDoesNotUndoTheNewCardsOptIn() {
        host = QuoteHost(context).also { h ->
            h.enqueue(TorridFixtures.QUOTE_JSON, delayMs = 1_500)
            repeat(2) { h.enqueue(TorridFixtures.QUOTE_JSON) }
        }
        ActivityScenario.launch(TorridTemplateActivity::class.java).use { scenario ->
            lateinit var state: TorridBagState
            scenario.onActivity { state = it.viewModel.state }
            awaitMain { host!!.server.requestCount == 1 }

            scenario.recreate()
            awaitMain { state.quote != null }
            state.setOptedIn(true)
            val lateArrives = System.currentTimeMillis() + 2_500
            awaitMain(timeoutMs = 5_000) { System.currentTimeMillis() > lateArrives }

            assertTrue(state.optedIn)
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
