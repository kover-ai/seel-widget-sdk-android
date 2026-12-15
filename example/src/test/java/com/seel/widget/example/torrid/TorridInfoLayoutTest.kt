package com.seel.widget.example.torrid

import android.app.Application
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.ScrollView
import androidx.test.core.app.ApplicationProvider
import com.google.gson.Gson
import com.seel.widget.example.R
import com.seel.widget.models.QuotesResponse
import com.seel.widget.ui.layout.WFPInfoLayoutActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TorridInfoLayoutTest {

    private val context: Application = ApplicationProvider.getApplicationContext()
    private val calls = mutableListOf<String>()
    private val actions = WFPInfoLayoutActions(
        { calls += "close" }, { calls += "optIn" }, { calls += "noNeed" }, { calls += "privacy" }, { calls += "terms" },
    )

    private fun root(): ViewGroup = TorridInfoLayout().build(context, TorridFixtures.quote(), actions) as ViewGroup

    private fun View.laidOutAt360dp() = apply {
        val d = resources.displayMetrics
        measure(
            View.MeasureSpec.makeMeasureSpec((360 * d.density).toInt(), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec((800 * d.density).toInt(), View.MeasureSpec.EXACTLY),
        )
        layout(0, 0, measuredWidth, measuredHeight)
    }

    @Test
    fun tappingTheBackdropClosesButTappingTheCardDoesNot() {
        val root = root().also { it.laidOutAt360dp() }
        root.getChildAt(0).performClick()
        assertTrue(calls.isEmpty())

        root.performClick()
        assertEquals(listOf("close"), calls)
    }

    @Test
    fun closeControlIsLabelledAndAtLeast48dp() {
        val root = root().laidOutAt360dp() as ViewGroup
        val close = root.all<ImageView>().single { it.contentDescription == "Close" }
        assertTrue("size ${close.width}x${close.height}", close.width >= root.dpToPx(48) && close.height >= root.dpToPx(48))
        close.performClick()
        assertEquals(listOf("close"), calls)
    }

    @Test
    fun cardSizesToItsContentInsteadOfFillingTheScreen() {
        val root = root().laidOutAt360dp() as ViewGroup
        val card = root.getChildAt(0)
        assertTrue("card ${card.height} root ${root.height}", card.height < root.height)
        assertTrue(card.left > 0 && card.right < root.width)
        assertTrue("card is vertically centred", card.top > 0 && card.bottom < root.height)
    }

    @Test
    fun cardStaysWithinTheScreenOnASmallPhoneAndScrolls() {
        val root = root()
        val d = context.resources.displayMetrics
        root.measure(
            View.MeasureSpec.makeMeasureSpec((320 * d.density).toInt(), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec((300 * d.density).toInt(), View.MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        val card = root.getChildAt(0)
        assertTrue("card ${card.height} within ${root.height}", card.height <= root.height)
        assertNotNull(root.all<ScrollView>().singleOrNull())
    }

    @Test
    fun footerLinksReachTheHost() {
        val root = root().laidOutAt360dp() as ViewGroup
        root.textView("Privacy Policy").performClick()
        root.textView("Terms of Service").performClick()
        assertEquals(listOf("privacy", "terms"), calls)
    }

    @Test
    fun showsTheTorridHeaderCoveredRowsTilesAndAttribution() {
        val texts = root().laidOutAt360dp().texts()
        listOf(
            "TORRID", "Worry-Free Purchase® for \$1.98", "We've got you covered for complete peace of mind.", "What's covered",
            "Defective", "Not delivered", "Significantly delayed", "Free return shipping", "Extended returns",
            "Instant resolution", "24/7 support", "Powered by Seel",
        ).forEach { assertTrue("missing $it in $texts", it in texts) }
    }

    private fun quoteWith(coverage: List<String>?): QuotesResponse {
        val json = Gson().toJson(mapOf(
            "quote_id" to "q", "type" to "seel-wfp", "price" to 1.98, "currency" to "USD", "status" to "accepted",
            "extra_info" to if (coverage == null) emptyMap<String, Any>() else mapOf("widget_title" to "Worry-Free Purchase®", "coverage_details_text" to coverage),
        ))
        return Gson().fromJson(json, QuotesResponse::class.java)
    }

    private val body = "Covers shipping mishaps."

    @Test
    fun serverRowsStartAtIndexOneAndIndexZeroIsNeverReused() {
        val rows = TorridCoveredRows.from(quoteWith(listOf(body, "A\nB", " C \n D ")))
        assertEquals(listOf("A" to "B", "C" to "D"), rows.map { it.title to it.text })
        assertEquals(listOf(R.drawable.ic_torrid_defective, R.drawable.ic_torrid_not_delivered), rows.map { it.icon })
    }

    @Test
    fun aWellFormedIndexZeroEntryIsNeverShownAsARow() {
        val rows = TorridCoveredRows.from(quoteWith(listOf("Zero\nZcap", "A\nB")))
        assertEquals(listOf("A" to "B"), rows.map { it.title to it.text })
    }

    @Test
    fun noUsableServerRowsFallBackToTheCodeCopy() {
        listOf(
            null,
            emptyList(),
            listOf(body),
            listOf(body, "no newline"),
            listOf(body, "Title\n   "),
            listOf(body, "\nCaption only"),
            listOf(body, "", "  \n  "),
        ).forEach { assertEquals("for $it", TorridCoveredRows.FALLBACK, TorridCoveredRows.from(quoteWith(it))) }
        assertEquals(TorridCoveredRows.FALLBACK, TorridCoveredRows.from(null))
        assertEquals(TorridCoveredRows.FALLBACK, TorridCoveredRows.from(TorridFixtures.quote()))
    }

    @Test
    fun malformedEntriesAreSkippedAndTheRestKeepTheirPositionalIcons() {
        val rows = TorridCoveredRows.from(quoteWith(listOf(body, "bad", "A\nB", "", "C\nD")))
        assertEquals(listOf("A", "C"), rows.map { it.title })
        assertEquals(listOf(R.drawable.ic_torrid_defective, R.drawable.ic_torrid_not_delivered), rows.map { it.icon })
    }

    @Test
    fun rowsBeyondTheFiveCodeIconsGetTheGenericIcon() {
        val entries = listOf(body) + (1..7).map { "T$it\nC$it" }
        val rows = TorridCoveredRows.from(quoteWith(entries))
        assertEquals(7, rows.size)
        assertEquals(R.drawable.ic_torrid_calendar, rows[4].icon)
        assertEquals(listOf(R.drawable.ic_torrid_checkmark, R.drawable.ic_torrid_checkmark), rows.drop(5).map { it.icon })
    }

    @Test
    fun builtViewShowsServerRowsInsteadOfTheFallbackCopy() {
        val quote = quoteWith(listOf(body, "Server one\nCaption one", "Server two\nCaption two"))
        val texts = (TorridInfoLayout().build(context, quote, actions).laidOutAt360dp()).texts()
        listOf("Server one", "Caption one", "Server two", "Caption two", "Instant resolution", "24/7 support").forEach {
            assertTrue("missing $it in $texts", it in texts)
        }
        assertTrue("fallback leaked: $texts", "Defective" !in texts && "Extended returns" !in texts)
        assertTrue("index 0 shown twice: $texts", body !in texts)
    }
}
