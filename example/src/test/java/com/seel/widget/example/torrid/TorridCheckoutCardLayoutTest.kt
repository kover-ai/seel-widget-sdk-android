package com.seel.widget.example.torrid

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.view.View
import android.widget.CheckBox
import android.widget.FrameLayout
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.seel.widget.ui.SeelWFPView
import com.seel.widget.ui.layout.ToggleStyle
import com.seel.widget.ui.layout.WFPWidgetLayoutActions
import com.seel.widget.ui.layout.WFPWidgetLayoutData
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
class TorridCheckoutCardLayoutTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private lateinit var host: QuoteHost

    @Before
    fun setUp() {
        host = QuoteHost(context)
    }

    @After
    fun tearDown() = host.close()

    private val view: SeelWFPView get() = host.view

    private fun install(mode: TorridCheckoutCardLayout.Mode): TorridCheckoutCardLayout {
        val provider = TorridCheckoutCardLayout(mode)
        view.setLayoutProvider(provider)
        return provider
    }

    private fun checkbox() = view.all<CheckBox>().single()

    @Test
    fun checkboxIsAtLeast48dp() {
        install(TorridCheckoutCardLayout.Mode.CHECKBOX)
        host.load(TorridFixtures.QUOTE_JSON)
        view.layoutAt360dp()
        val box = checkbox()
        assertTrue("width ${box.width}", box.width >= view.dpToPx(48))
        assertTrue("height ${box.height}", box.height >= view.dpToPx(48))
        assertTrue("a touch area outside the card is clipped and cannot be tapped", box.left >= 0 && box.top >= 0)
    }

    @Test
    fun checkboxMirrorsTheSdkToggleBothWays() {
        install(TorridCheckoutCardLayout.Mode.CHECKBOX)
        host.load(TorridFixtures.QUOTE_JSON)
        assertTrue(checkbox().isChecked)

        view.setToggleState(false)
        assertFalse(checkbox().isChecked)

        view.setToggleState(true)
        assertTrue(checkbox().isChecked)
    }

    @Test
    fun checkboxMirrorsTheToggleWhileLoadingWithNoQuote() {
        val provider = install(TorridCheckoutCardLayout.Mode.CHECKBOX)

        provider.updateLayout(view, loadingData(toggleOn = true))
        assertTrue(checkbox().isChecked)

        provider.updateLayout(view, loadingData(toggleOn = false))
        assertFalse(checkbox().isChecked)
    }

    @Test
    fun tapAsksForTheOppositeAndReportsFalseThenTrue() {
        install(TorridCheckoutCardLayout.Mode.CHECKBOX)
        host.load(TorridFixtures.QUOTE_JSON)
        host.optedIn.clear()

        checkbox().performClick()
        assertFalse(checkbox().isChecked)
        checkbox().performClick()
        assertTrue(checkbox().isChecked)

        assertEquals(listOf(false, true), host.optedIn.toList())
    }

    @Test
    fun tapDoesNotFlipTheBoxUntilTheSdkAnswers() {
        val orphan = TorridCheckoutCardLayout(TorridCheckoutCardLayout.Mode.CHECKBOX)
        val frame = FrameLayout(context)
        orphan.buildLayout(frame, WFPWidgetLayoutActions({}, {}, {}))
        orphan.updateLayout(frame, loadingData(toggleOn = true))

        val box = frame.all<CheckBox>().single()
        box.performClick()

        assertTrue("with no host answering, the box stays where the data put it", box.isChecked)
    }

    @Test
    fun checkboxIsDisabledAndAsksNothingWhileLoadingOrWithoutAQuote() {
        val requests = mutableListOf<Boolean>()
        val provider = TorridCheckoutCardLayout(TorridCheckoutCardLayout.Mode.CHECKBOX)
        val container = FrameLayout(context)
        provider.buildLayout(container, WFPWidgetLayoutActions({}, { requests += it }, {}))
        val box = container.all<CheckBox>().single()

        provider.updateLayout(container, loadingData(false))
        assertFalse(box.isEnabled)
        box.performClick()

        val quoted = WFPWidgetLayoutData(TorridFixtures.quote(), false, ToggleStyle.CHECKBOX_STYLE, false, null, null, null, true)
        provider.updateLayout(container, WFPWidgetLayoutData(TorridFixtures.quote(), true, ToggleStyle.CHECKBOX_STYLE, false, null, null, null, true))
        assertFalse("a refresh in flight", box.isEnabled)
        box.performClick()
        assertTrue(requests.isEmpty())

        provider.updateLayout(container, quoted)
        assertTrue(box.isEnabled)
        box.performClick()
        assertEquals(listOf(true), requests)
    }

    @Test
    fun readOnlyHasNoCheckbox() {
        install(TorridCheckoutCardLayout.Mode.READ_ONLY)
        host.load(TorridFixtures.QUOTE_JSON)
        assertTrue(view.all<CheckBox>().isEmpty())
        assertTrue(view.texts().contains("Worry-Free Purchase® for \$1.98"))
    }

    @Test
    fun bodyIsTheFirstCoverageLineFollowedByLearnMore() {
        install(TorridCheckoutCardLayout.Mode.CHECKBOX)
        host.load(TorridFixtures.QUOTE_JSON)
        val coverage = "Covers shipping mishaps (lost, stolen, and damaged packages), free returns, and extended return windows."
        assertTrue(view.texts().contains("$coverage $LEARN_MORE_NBSP"))
        assertTrue(view.texts().contains("Powered by Seel"))
    }

    @Test
    fun learnMoreTargetIsAtLeast48dpWithShortCoverageCopy() {
        install(TorridCheckoutCardLayout.Mode.READ_ONLY)
        val longCopy = TorridFixtures.quote().extraInfo!!.coverageDetailsText!!.first()
        host.load(TorridFixtures.QUOTE_JSON.replace(longCopy, "Short."))
        view.layoutAt360dp()
        val body = view.all<TextView>().single { it.text.endsWith(LEARN_MORE_NBSP) }
        assertTrue("height ${body.height}", body.height >= view.dpToPx(48))
    }

    @Test
    fun learnMoreIsReachableThroughALabelledAccessibilityAction() {
        install(TorridCheckoutCardLayout.Mode.CHECKBOX)
        host.load(TorridFixtures.QUOTE_JSON)
        val body = view.all<TextView>().first { it.text.endsWith(LEARN_MORE_NBSP) }
        val info = body.createAccessibilityNodeInfo()
        val action = info.actionList.firstOrNull { it.label == "Learn more" }
        assertNotNull("no Learn more action", action)

        assertTrue(body.performAccessibilityAction(action!!.id, null))
        val started = shadowOf(context as android.app.Application).nextStartedActivity
        assertEquals("com.seel.widget.ui.SeelWFPInfoActivity", started.component?.className)
    }

    @Test
    fun hiddenWithNoQuoteAndForARejectedQuote() {
        install(TorridCheckoutCardLayout.Mode.CHECKBOX)
        assertEquals(View.GONE, view.visibility)

        host.load(rejected(TorridFixtures.QUOTE_JSON))
        assertEquals(View.GONE, view.visibility)
    }

    @Test
    fun hiddenForAnAcceptedQuoteWithoutAPrice() {
        install(TorridCheckoutCardLayout.Mode.CHECKBOX)
        host.load(TorridFixtures.QUOTE_JSON.replace("\"price\":1.98", "\"price\":null"))
        assertEquals(View.GONE, view.visibility)
    }

    @Test
    fun cardDefaultsToNoDisclaimer() {
        assertFalse(TorridCheckoutCardLayout(TorridCheckoutCardLayout.Mode.CHECKBOX).defaults().showDisclaimer)
        assertTrue(TorridCartCardLayout().defaults().showDisclaimer)
    }

    @Test
    fun hiddenForAnUnknownQuoteStatus() {
        install(TorridCheckoutCardLayout.Mode.CHECKBOX)
        host.load(unknownStatus(TorridFixtures.QUOTE_JSON))
        assertEquals(View.GONE, view.visibility)
    }

    private fun boxFill(box: CheckBox): Int {
        val shown = (box.buttonDrawable as InsetDrawable).drawable!!.current
        val shape = (if (shown is LayerDrawable) shown.getDrawable(0) else shown) as GradientDrawable
        return shape.color!!.defaultColor
    }

    @Test
    fun checkboxIsAccentFilledOnlyWhenChecked() {
        install(TorridCheckoutCardLayout.Mode.CHECKBOX)
        host.load(TorridFixtures.QUOTE_JSON)
        val accent = TorridTheme.make().accent

        view.setToggleState(true)
        assertEquals(accent, boxFill(checkbox()))
        view.setToggleState(false)
        assertNotEquals(accent, boxFill(checkbox()))
        assertEquals(android.graphics.Color.WHITE, boxFill(checkbox()))
    }

    @Test
    fun cardBackgroundIsTheFigmaTintInBothModes() {
        for (mode in TorridCheckoutCardLayout.Mode.values()) {
            install(mode)
            host.load(TorridFixtures.QUOTE_JSON)
            val fill = (view.background as GradientDrawable).color!!.defaultColor
            assertEquals(mode.name, TorridTheme.CHECKOUT_CARD_BACKGROUND, fill)
        }
    }
}
