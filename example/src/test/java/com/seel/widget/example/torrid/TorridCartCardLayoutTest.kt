package com.seel.widget.example.torrid

import android.content.Context
import android.view.View
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.seel.widget.ui.SeelWFPView
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TorridCartCardLayoutTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var host: QuoteHost
    private val provider = TorridCartCardLayout()

    @Before
    fun setUp() {
        host = QuoteHost(context)
        host.view.setLayoutProvider(provider)
    }

    @After
    fun tearDown() = host.close()

    private val view: SeelWFPView get() = host.view

    @Test
    fun headerReadsTitleForPrice() {
        host.load(TorridFixtures.QUOTE_JSON)
        assertTrue(view.texts().contains("Worry-Free Purchase® for \$1.98"))
        assertEquals(View.VISIBLE, view.visibility)
    }

    @Test
    fun disclaimerShowsTheQuoteTextAndHidesWhenTheFlagIsOff() {
        host.load(TorridFixtures.QUOTE_JSON)
        val text = "Available only when all items ship to your home."
        assertTrue(view.texts().contains(text))

        view.setShowDisclaimer(false)
        assertFalse(view.texts().contains(text))

        view.setShowDisclaimer(true)
        assertTrue(view.texts().contains(text))
    }

    @Test
    fun disclaimerHidesWhenTheQuoteCarriesNone() {
        host.load(TorridFixtures.QUOTE_JSON.replace("\"widget_disclaimer\":\"Available only when all items ship to your home.\",", ""))
        assertFalse(view.texts().any { it.startsWith("Available only") })
        val label = view.all<TextView>().filter { it.visibleToUser() && it.text.isEmpty() }
        assertTrue("an empty disclaimer must not take space", label.isEmpty())
    }

    @Test
    fun threeRowsSplitTitleAndCaptionOnTheFirstNewline() {
        host.load(TorridFixtures.QUOTE_JSON)
        val texts = view.texts()
        assertTrue(texts.contains("Free returns"))
        assertTrue(texts.contains("Torrid's \$6.00 return fee is waived."))
        assertTrue(texts.contains("30 extra days to return"))
        assertTrue(texts.contains("Shipping mishaps (lost, stolen, and damaged packages)"))
        assertTrue(texts.contains("Covers a refund or free reship."))
    }

    @Test
    fun everyRowHasAnAccentIconAndTheThreeCycle() {
        host.load(TorridFixtures.QUOTE_JSON)
        val titles = listOf("Free returns", "30 extra days to return", "Shipping mishaps (lost, stolen, and damaged packages)")
        val icons = titles.map { title ->
            val row = view.textView(title).parent.parent as android.view.ViewGroup
            val icon = row.all<ImageView>().singleOrNull()
            assertNotNull("row \"$title\" has no icon", icon?.drawable)
            shadowOf(icon!!.drawable).createdFromResId
        }
        assertEquals("each row gets its own icon", 3, icons.toSet().size)
    }

    @Test
    fun iconsCycleBeyondThreeRows() {
        val four = TorridFixtures.QUOTE_JSON.replace(
            "\"display_widget_text\":[", "\"display_widget_text\":[\"Extra\\nCaption\",")
        host.load(four)
        val first = view.textView("Extra").let { (it.parent.parent as android.view.ViewGroup).all<ImageView>().single() }
        val fourth = view.textView("Shipping mishaps (lost, stolen, and damaged packages)")
            .let { (it.parent.parent as android.view.ViewGroup).all<ImageView>().single() }
        assertEquals(shadowOf(first.drawable).createdFromResId, shadowOf(fourth.drawable).createdFromResId)
    }

    @Test
    fun learnMoreIsAtLeast48dpAndOpensInfo() {
        host.load(TorridFixtures.QUOTE_JSON)
        view.layoutAt360dp()
        val learnMore = view.textView("Learn more")
        assertTrue("height ${learnMore.height}", learnMore.height >= view.dpToPx(48))

        // The info screen is the SDK's activity; a started intent proves the action was invoked.
        learnMore.performClick()
        val started = shadowOf(context as android.app.Application).nextStartedActivity
        assertNotNull(started)
        assertEquals("com.seel.widget.ui.SeelWFPInfoActivity", started.component?.className)
    }

    @Test
    fun poweredBySeelIsAtLeast10sp() {
        host.load(TorridFixtures.QUOTE_JSON)
        val powered = view.textView("Powered by Seel")
        assertTrue(powered.textSize / powered.resources.displayMetrics.scaledDensity >= 10f)
    }

    @Test
    fun hiddenWithNoQuoteAndForARejectedQuote() {
        assertEquals("no quote and not loading", View.GONE, view.visibility)

        host.load(rejected(TorridFixtures.QUOTE_JSON))
        assertEquals(View.GONE, view.visibility)
    }

    @Test
    fun loadingWithNoQuoteShowsTheHeaderAndASpinnerOnly() {
        val data = loadingData(toggleOn = true)
        provider.updateLayout(view, data)

        assertEquals(View.VISIBLE, view.visibility)
        assertTrue(view.texts().contains("Protection"))
        assertTrue(view.all<ProgressBar>().single().visibleToUser())
        assertFalse(view.texts().contains("Learn more"))
        assertFalse(view.texts().contains("Powered by Seel"))
    }

    @Test
    fun spinnerGoesAwayOnceTheQuoteArrives() {
        provider.updateLayout(view, loadingData(toggleOn = true))
        host.load(TorridFixtures.QUOTE_JSON)
        assertFalse(view.all<ProgressBar>().single().visibleToUser())
    }

    @Test
    fun hiddenForAnUnknownQuoteStatus() {
        host.load(unknownStatus(TorridFixtures.QUOTE_JSON))
        assertEquals(View.GONE, view.visibility)
    }

    @Test
    fun headerIconIsAnAccentBadgeWithAWhiteGlyph() {
        host.load(TorridFixtures.QUOTE_JSON)
        val badge = view.allViews().first { it.tag == TorridCartCardLayout.BADGE_TAG } as android.view.ViewGroup
        assertEquals(TorridTheme.make().accent, (badge.background as android.graphics.drawable.GradientDrawable).color!!.defaultColor)
        val glyph = badge.all<ImageView>().single()
        assertNotNull(glyph.drawable)
        assertEquals(android.graphics.Color.WHITE, glyph.imageTintList!!.defaultColor)
        assertEquals(view.dpToPx(20).toInt(), badge.layoutParams.width)
    }

    @Test
    fun rowIconsFollowBoxCartTruckOrder() {
        host.load(TorridFixtures.QUOTE_JSON)
        val titles = listOf("Free returns", "30 extra days to return", "Shipping mishaps (lost, stolen, and damaged packages)")
        val ids = titles.map { title ->
            val row = view.textView(title).parent.parent as android.view.ViewGroup
            shadowOf(row.all<ImageView>().single().drawable).createdFromResId
        }
        assertEquals(
            listOf(com.seel.widget.example.R.drawable.ic_torrid_returns,
                com.seel.widget.example.R.drawable.ic_torrid_extra_days,
                com.seel.widget.example.R.drawable.ic_torrid_shipping), ids)
    }
}
