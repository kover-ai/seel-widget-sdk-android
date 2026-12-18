package com.seel.widget.compose

import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.seel.widget.core.SeelClient
import com.seel.widget.core.SeelEnvironment
import com.seel.widget.models.QuotesRequest
import com.seel.widget.models.QuotesResponse
import com.seel.widget.network.NetworkError
import com.seel.widget.network.SeelApiClient
import com.seel.widget.ui.SeelSwitch
import com.seel.widget.ui.SeelWFPInfoActivity
import com.seel.widget.ui.SeelWFPView
import com.seel.widget.ui.layout.WFPWidgetLayoutActions
import com.seel.widget.ui.layout.WFPWidgetLayoutData
import com.seel.widget.ui.layout.WFPWidgetLayoutProvider
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SeelWFPWidgetTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private val server = MockWebServer()
    @Volatile private var rejectQuotes = false
    @Volatile private var failQuotes = false
    @Volatile private var holdQuotes: CountDownLatch? = null
    private val heldCarts = java.util.concurrent.ConcurrentHashMap<String, CountDownLatch>()
    private val failingCarts = java.util.concurrent.ConcurrentHashMap.newKeySet<String>()

    @Before
    fun setUp() {
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val cart = CART_ID.find(request.body.readUtf8())?.groupValues?.get(1)
                heldCarts[cart]?.await(5, TimeUnit.SECONDS)
                return when {
                    holdQuotes?.await(5, TimeUnit.SECONDS) == false -> MockResponse().setResponseCode(504)
                    failQuotes || cart in failingCarts -> MockResponse().setResponseCode(400)
                    else -> MockResponse().setBody(
                        (if (rejectQuotes) REJECTED_QUOTE else ACCEPTED_QUOTE).replace("q_1", "q_$cart"),
                    )
                }
            }
        }
        server.start()
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val base = server.url("/").toString().trimEnd('/')
        SeelClient.getInstance().configure(context, "sk_test", SeelEnvironment.DEVELOPMENT, base)
        SeelApiClient.getInstance(context).reinitialize()
    }

    @After
    fun tearDown() {
        server.shutdown()
        SeelClient.getInstance().reset()
    }

    @Test
    fun sameQuoteContentIsRequestedOnceAndChangedContentAgain() {
        var cartId by mutableStateOf("cart_1")
        var recompositions by mutableStateOf(0)
        var reported: Boolean? = null
        rule.setContent {
            recompositions.let { }
            SeelWFPWidget(
                quote = quoteFor(cartId),
                optedIn = true,
                onOptedInChange = {},
                onCoverageChange = { covered, _ -> reported = covered },
            )
        }
        awaitUntil { reported == true }
        assertEquals(1, server.requestCount)

        recompositions++
        rule.waitForIdle()
        drainMain()
        assertEquals("a new QuotesRequest with the same content must not refetch", 1, server.requestCount)

        cartId = "cart_2"
        awaitUntil { server.requestCount == 2 }
    }

    @Test
    fun shopperToggleIsHoistedToCaller() {
        var optedIn by mutableStateOf(true)
        var loaded = false
        rule.setContent {
            SeelWFPWidget(
                quote = quoteFor("cart_1"),
                optedIn = optedIn,
                onOptedInChange = { optedIn = it },
                onCoverageChange = { _, quote -> loaded = loaded || quote != null },
            )
        }
        awaitUntil { loaded }

        rule.runOnUiThread { toggle().toggle() }
        rule.waitForIdle()

        assertFalse(optedIn)
        assertFalse(toggle().isOn)
    }

    @Test
    fun callerStateDrivesToggle() {
        var optedIn by mutableStateOf(true)
        var loaded = false
        rule.setContent {
            SeelWFPWidget(
                quote = quoteFor("cart_1"),
                optedIn = optedIn,
                onOptedInChange = { optedIn = it },
                onCoverageChange = { _, quote -> loaded = loaded || quote != null },
            )
        }
        awaitUntil { loaded }
        assertTrue(toggle().isOn)

        optedIn = false
        rule.waitForIdle()
        assertFalse(toggle().isOn)

        optedIn = true
        rule.waitForIdle()
        assertTrue("toggling back must reach the view", toggle().isOn)
    }

    @Test
    fun callerOptOutReachesCoverage() {
        var optedIn by mutableStateOf(true)
        val coverage = mutableListOf<Boolean>()
        rule.setContent {
            SeelWFPWidget(
                quote = quoteFor("cart_1"),
                optedIn = optedIn,
                onOptedInChange = { optedIn = it },
                onCoverageChange = { covered, _ -> coverage.add(covered) },
            )
        }
        awaitUntil { coverage.lastOrNull() == true }

        optedIn = false
        rule.waitForIdle()
        assertEquals("the cart must drop coverage the caller turned off", false, coverage.last())

        optedIn = true
        rule.waitForIdle()
        assertEquals(true, coverage.last())
    }

    @Test
    fun optOutSurvivesRotation() {
        val restoration = StateRestorationTester(rule)
        var lastQuoteSeen = 0
        var reported: Boolean? = null
        var optOut: () -> Unit = {}
        restoration.setContent {
            var optedIn by rememberSaveable { mutableStateOf(true) }
            optOut = { optedIn = false }
            SeelWFPWidget(
                quote = quoteFor("cart_1"),
                optedIn = optedIn,
                onOptedInChange = { optedIn = it },
                onCoverageChange = { covered, quote ->
                    reported = covered
                    if (quote != null) lastQuoteSeen = server.requestCount
                },
            )
        }
        awaitUntil { lastQuoteSeen == 1 }
        optOut()
        rule.waitForIdle()

        restoration.emulateSavedInstanceStateRestore()

        awaitUntil { lastQuoteSeen == 2 }
        assertEquals("the rebuilt widget must report the restored choice", false, reported)
        assertFalse(toggle().isOn)
    }

    @Test
    fun rejectedQuoteDoesNotClearChoiceForNextQuote() {
        rejectQuotes = true
        var cartId by mutableStateOf("cart_1")
        var optedIn by mutableStateOf(true)
        val reports = mutableListOf<Boolean>()
        rule.setContent {
            SeelWFPWidget(
                quote = quoteFor(cartId),
                optedIn = optedIn,
                onOptedInChange = { optedIn = it },
                onCoverageChange = { covered, _ -> reports.add(covered) },
            )
        }
        awaitUntil { reports.isNotEmpty() }
        assertEquals(listOf(false), reports)
        assertTrue("a rejected quote is not the shopper's choice", optedIn)

        rejectQuotes = false
        cartId = "cart_2"
        awaitUntil { reports.size == 2 }
        assertEquals("an accepted quote after a rejection must restore the shopper's choice", true, reports[1])
    }

    @Test
    fun toggleWhileQuoteLoadsIsKeptAcrossRecomposition() {
        var cartId by mutableStateOf("cart_1")
        var optedIn by mutableStateOf(false)
        var recompositions by mutableStateOf(0)
        val coverage = mutableListOf<Boolean>()
        rule.setContent {
            recompositions.let { }
            SeelWFPWidget(
                quote = quoteFor(cartId),
                optedIn = optedIn,
                onOptedInChange = { optedIn = it },
                onCoverageChange = { covered, _ -> coverage.add(covered) },
            )
        }
        awaitUntil { coverage.isNotEmpty() }

        val gate = CountDownLatch(1)
        holdQuotes = gate
        cartId = "cart_2"
        awaitUntil { server.requestCount == 2 }
        rule.runOnUiThread { toggle().toggle() }
        recompositions++
        rule.waitForIdle()

        gate.countDown()
        awaitUntil { optedIn }
        assertEquals("the shopper's toggle during loading must apply once the quote lands", true, coverage.last())
    }

    @Test
    fun rotationAfterRejectedQuoteKeepsChoice() {
        rejectQuotes = true
        val restoration = StateRestorationTester(rule)
        val reports = mutableListOf<Boolean>()
        var savedChoice: Boolean? = null
        restoration.setContent {
            var optedIn by rememberSaveable { mutableStateOf(true) }
            savedChoice = optedIn
            SeelWFPWidget(
                quote = quoteFor("cart_1"),
                optedIn = optedIn,
                onOptedInChange = { optedIn = it },
                onCoverageChange = { covered, _ -> reports.add(covered) },
            )
        }
        awaitUntil { reports.isNotEmpty() }

        rejectQuotes = false
        restoration.emulateSavedInstanceStateRestore()

        awaitUntil { reports.size == 2 }
        assertEquals(true, savedChoice)
        assertEquals("an accepted quote after rotation must apply the shopper's choice", true, reports[1])
    }

    @Test
    fun infoScreenOptInSurvivesRotationWhileItIsOpen() {
        val restoration = StateRestorationTester(rule)
        var optedIn: Boolean? = null
        var loaded = false
        restoration.setContent {
            var saved by rememberSaveable { mutableStateOf(false) }
            optedIn = saved
            SeelWFPWidget(
                quote = quoteFor("cart_1"),
                optedIn = saved,
                onOptedInChange = { saved = it },
                onCoverageChange = { _, quote -> loaded = loaded || quote != null },
            )
        }
        awaitUntil { loaded }
        val view = findSeelView(rule.activity.window.decorView) ?: error("no SeelWFPView in the hierarchy")
        rule.runOnUiThread {
            SeelWFPView::class.java.getDeclaredMethod("displayInfo").apply { isAccessible = true }.invoke(view)
        }

        // Robolectric has no real recreation, so the flag the release hook reads is set by hand.
        org.robolectric.util.ReflectionHelpers.setField(rule.activity, "mChangingConfigurations", true)
        loaded = false
        restoration.emulateSavedInstanceStateRestore()
        awaitUntil { loaded }
        assertEquals(false, optedIn)

        val listener = SeelWFPInfoActivity::class.java.getDeclaredField("staticOptedInClickListener")
            .apply { isAccessible = true }.get(null) as SeelWFPInfoActivity.OptedInClickListener
        rule.runOnUiThread { listener.onOptedInClicked() }

        awaitUntil { optedIn == true }
        assertTrue("the recreated toggle must show the choice made on the info screen", toggle().isOn)
    }

    @Test
    fun aLateQuoteResultOnAReleasedViewDoesNotChangeTheChoice() {
        val restoration = StateRestorationTester(rule)
        var optedIn: Boolean? = null
        var loaded = false
        restoration.setContent {
            var saved by rememberSaveable { mutableStateOf(false) }
            optedIn = saved
            SeelWFPWidget(
                quote = quoteFor("cart_1"),
                optedIn = saved,
                onOptedInChange = { saved = it },
                onCoverageChange = { _, quote -> loaded = loaded || quote != null },
            )
        }
        awaitUntil { loaded }
        val view = findSeelView(rule.activity.window.decorView) ?: error("no SeelWFPView in the hierarchy")
        org.robolectric.util.ReflectionHelpers.setField(rule.activity, "mChangingConfigurations", true)
        loaded = false
        restoration.emulateSavedInstanceStateRestore()
        awaitUntil { loaded }

        val callback = SeelWFPView::class.java.getDeclaredField("optedInCallback")
            .apply { isAccessible = true }.get(view) as SeelWFPView.WFPOptedInCallback
        rule.runOnUiThread { callback.onOptedIn(true, QuotesResponse()) }
        pumpFor(300)

        assertEquals(false, optedIn)
    }

    @Test
    fun refreshKeyRetriesSameQuoteAfterError() {
        failQuotes = true
        var attempt by mutableStateOf(0)
        var errors = 0
        val coverage = mutableListOf<Boolean>()
        rule.setContent {
            SeelWFPWidget(
                quote = quoteFor("cart_1"),
                optedIn = true,
                onOptedInChange = {},
                onCoverageChange = { covered, _ -> coverage.add(covered) },
                onQuoteResult = object : SeelApiClient.SeelApiCallback<QuotesResponse> {
                    override fun onSuccess(response: QuotesResponse) {}
                    override fun onError(error: NetworkError, message: String?) { errors++ }
                },
                refreshKey = attempt,
            )
        }
        awaitUntil { errors == 1 }
        assertEquals("a failed quote must not be retried on its own", 1, server.requestCount)

        failQuotes = false
        attempt++
        awaitUntil { coverage.lastOrNull() == true }
        assertEquals(2, server.requestCount)
    }

    @Test
    fun unserializableQuoteFailsLikeTheViewApiInsteadOfCrashing() {
        var error: NetworkError? = null
        val quote = quoteFor("cart_1").apply {
            lineItems = listOf(QuotesRequest.LineItem().apply { price = Double.NaN })
        }
        rule.setContent {
            SeelWFPWidget(
                quote = quote,
                optedIn = true,
                onOptedInChange = {},
                onQuoteResult = object : SeelApiClient.SeelApiCallback<QuotesResponse> {
                    override fun onSuccess(response: QuotesResponse) {}
                    override fun onError(e: NetworkError, message: String?) { error = e }
                },
            )
        }
        awaitUntil { error != null }
    }

    @Test
    fun coverageIsClearedWhileANewCartQuoteLoads() {
        var cartId by mutableStateOf("cart_1")
        val coverage = java.util.Collections.synchronizedList(mutableListOf<Boolean>())
        rule.setContent {
            SeelWFPWidget(
                quote = quoteFor(cartId),
                optedIn = true,
                onOptedInChange = {},
                onCoverageChange = { covered, _ -> coverage.add(covered) },
            )
        }
        awaitUntil { coverage.lastOrNull() == true }

        val gate = CountDownLatch(1)
        heldCarts["cart_2"] = gate
        cartId = "cart_2"
        awaitUntil { server.requestCount == 2 }
        pumpFor(300)
        assertEquals("the old cart's quote must not stay applied while the new one loads", false, coverage.last())

        gate.countDown()
        awaitUntil { coverage.lastOrNull() == true }
    }

    @Test
    fun staleQuoteResponseIsNotForwardedToOnQuoteResult() {
        val results = java.util.Collections.synchronizedList(mutableListOf<String>())
        var cartId by mutableStateOf("cart_1")
        val gate = CountDownLatch(1)
        heldCarts["cart_1"] = gate
        rule.setContent {
            SeelWFPWidget(
                quote = quoteFor(cartId),
                optedIn = true,
                onOptedInChange = {},
                onQuoteResult = object : SeelApiClient.SeelApiCallback<QuotesResponse> {
                    override fun onSuccess(response: QuotesResponse) { results.add("ok:" + response.quoteID) }
                    override fun onError(error: NetworkError, message: String?) { results.add("err") }
                },
            )
        }
        awaitUntil { server.requestCount == 1 }

        cartId = "cart_2"
        awaitUntil { results.isNotEmpty() }
        gate.countDown()
        pumpFor(1_500)

        assertEquals("the older request resolving last must not reach the caller", listOf("ok:q_cart_2"), results)
    }

    @Test
    fun staleQuoteErrorIsNotForwardedToOnQuoteResult() {
        val results = java.util.Collections.synchronizedList(mutableListOf<String>())
        var cartId by mutableStateOf("cart_1")
        val gate = CountDownLatch(1)
        heldCarts["cart_1"] = gate
        failingCarts.add("cart_1")
        rule.setContent {
            SeelWFPWidget(
                quote = quoteFor(cartId),
                optedIn = true,
                onOptedInChange = {},
                onQuoteResult = object : SeelApiClient.SeelApiCallback<QuotesResponse> {
                    override fun onSuccess(response: QuotesResponse) { results.add("ok:" + response.quoteID) }
                    override fun onError(error: NetworkError, message: String?) { results.add("err") }
                },
            )
        }
        awaitUntil { server.requestCount == 1 }

        cartId = "cart_2"
        awaitUntil { results.isNotEmpty() }
        gate.countDown()
        pumpFor(1_500)

        assertEquals(listOf("ok:q_cart_2"), results)
    }

    private fun quoteFor(cartId: String) = QuotesRequest().apply {
        setCartID(cartId)
        setMerchantID("m_1")
        setType("seel-wfp")
    }

    @Test
    fun layoutProviderIsAppliedAndNotRebuiltAcrossRecompositions() {
        val spy = SpyProvider()
        var recompositions by mutableStateOf(0)
        var loaded = false
        rule.setContent {
            recompositions.let { }
            SeelWFPWidget(
                quote = quoteFor("cart_1"),
                optedIn = true,
                onOptedInChange = {},
                onCoverageChange = { _, quote -> loaded = loaded || quote != null },
                layoutProvider = spy,
            )
        }
        awaitUntil { loaded }
        assertEquals(1, spy.builds)
        assertTrue(spy.updates > 0)
        assertNull("the built-in toggle must be replaced", findView(rule.activity.window.decorView))

        recompositions++
        rule.waitForIdle()
        drainMain()

        assertEquals(1, spy.builds)
    }

    @Test
    fun aTrailingLambdaIsTheUpdateBlockAndRunsWithTheProviderApplied() {
        val spy = SpyProvider()
        var updatedWith: SeelWFPView? = null
        var buildsSeenByUpdate = -1
        rule.setContent {
            SeelWFPWidget(quoteFor("cart_1"), optedIn = true, onOptedInChange = {}, layoutProvider = spy) { view ->
                updatedWith = view
                buildsSeenByUpdate = spy.builds
            }
        }
        rule.waitForIdle()

        assertTrue(updatedWith != null)
        assertEquals(1, buildsSeenByUpdate)
    }

    @Test
    fun omittedLayoutProviderDoesNotRebuildOnRecomposition() {
        var recompositions by mutableStateOf(0)
        var loaded = false
        rule.setContent {
            recompositions.let { }
            SeelWFPWidget(
                quote = quoteFor("cart_1"),
                optedIn = true,
                onOptedInChange = {},
                onCoverageChange = { _, quote -> loaded = loaded || quote != null },
            )
        }
        awaitUntil { loaded }
        val before = toggle()

        recompositions++
        rule.waitForIdle()
        drainMain()

        assertSame(before, toggle())
    }

    private class SpyProvider : WFPWidgetLayoutProvider {
        var builds = 0
        var updates = 0

        override fun buildLayout(container: ViewGroup, actions: WFPWidgetLayoutActions) {
            builds++
            container.addView(View(container.context))
        }

        override fun updateLayout(container: ViewGroup, data: WFPWidgetLayoutData) {
            updates++
        }
    }

    private fun toggle(): SeelSwitch =
        findView(rule.activity.window.decorView) ?: error("no SeelSwitch in the hierarchy")

    private fun findSeelView(view: View): SeelWFPView? {
        if (view is SeelWFPView) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) findSeelView(view.getChildAt(i))?.let { return it }
        }
        return null
    }

    private fun findView(view: View): SeelSwitch? {
        if (view is SeelSwitch) return view
        if (view is ViewGroup) {
            for (i in 0 until view.childCount) findView(view.getChildAt(i))?.let { return it }
        }
        return null
    }

    private fun drainMain() = shadowOf(Looper.getMainLooper()).idle()

    private fun pumpFor(ms: Long) {
        val deadline = System.currentTimeMillis() + ms
        while (System.currentTimeMillis() < deadline) {
            rule.waitForIdle()
            drainMain()
            Thread.sleep(10)
        }
    }

    // Robolectric's waitUntil advances a virtual clock, but quote responses arrive on real OkHttp threads.
    private fun awaitUntil(timeoutMs: Long = 10_000, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            rule.waitForIdle()
            drainMain()
            if (condition()) return
            Thread.sleep(10)
        }
        throw AssertionError("condition not met within ${timeoutMs}ms")
    }

    private companion object {
        val CART_ID = Regex("\"cart_id\"\\s*:\\s*\"([^\"]+)\"")
        const val ACCEPTED_QUOTE = """{"quote_id":"q_1","cart_id":"cart_1","merchant_id":"m_1","type":"seel-wfp",
            "price":2.99,"currency":"USD","status":"accepted","is_default_on":true,
            "extra_info":{"widget_title":"Worry-Free Purchase","display_widget_text":["line one"]}}"""
        const val REJECTED_QUOTE = """{"quote_id":"q_2","cart_id":"cart_1","merchant_id":"m_1","type":"seel-wfp",
            "price":0.0,"currency":"USD","status":"rejected"}"""
    }
}
