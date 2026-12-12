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
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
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
            awaitFrames { before.quote != null }
            scenario.onActivity { it.window.decorView.textView(TorridCardParts.LEARN_MORE).performClick() }
            val optIn = infoScreenOptIn()
            assertNotNull("Learn more should have opened the info screen", optIn)

            scenario.recreate()
            optIn!!.onOptedInClicked()
            awaitFrames { true }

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

    // Compose recomposes on Choreographer frames, which only run when the paused main looper's clock moves. With
    // idle() alone a later Compose test in the same JVM once never went idle.
    private fun awaitFrames(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        do {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(16))
            Thread.sleep(5)
        } while (!condition() && System.currentTimeMillis() < deadline)
        check(condition()) { "condition not met" }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
    }
}
