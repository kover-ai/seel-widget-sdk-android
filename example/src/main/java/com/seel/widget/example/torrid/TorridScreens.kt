package com.seel.widget.example.torrid

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.seel.widget.compose.SeelCheckoutPlus
import com.seel.widget.models.QuotesResponse
import com.seel.widget.ui.SeelWFPView
import com.seel.widget.ui.SeelWebViewController
import com.seel.widget.ui.layout.WFPInfoLayoutActions
import com.seel.widget.ui.layout.ToggleStyle
import com.seel.widget.ui.layout.WFPWidgetLayoutActions
import com.seel.widget.ui.layout.WFPWidgetLayoutData
import com.seel.widget.ui.layout.WFPWidgetLayoutProvider

@Composable
fun TorridBagScreen(
    state: TorridBagState,
    widget: @Composable () -> Unit,
    onNavigate: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme = remember { TorridTheme.make() }
    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp)) {
        Heading("Bag")
        Summary(state)
        widget()
        SeelCheckoutPlus(
            state = state.checkoutPlusState(),
            onCheckoutPlus = { state.setOptedIn(true); onNavigate() },
            onCheckout = { state.setOptedIn(false); onNavigate() },
            // AndroidView wraps its content by default, which shrinks the buttons to their label width.
            modifier = Modifier.fillMaxWidth(),
            theme = theme,
        )
    }
}

@Composable
fun TorridCheckoutScreen(
    state: TorridBagState,
    widget: @Composable () -> Unit,
    reviewWidget: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp)) {
        Heading("Checkout")
        widget()
        Summary(state)
        // The review card repeats the offer, so it only appears once the shopper has opted in.
        if (state.optedIn) {
            Heading("Review")
            reviewWidget()
        }
    }
}

@Composable
fun TorridCard(state: TorridBagState, newProvider: () -> WFPWidgetLayoutProvider, modifier: Modifier = Modifier) {
    val request = remember { TorridFixtures.request() }
    val infoLayout = remember { TorridInfoLayout() }
    AndroidView(
        factory = { context ->
            SeelWFPView(context).apply {
                // A released view can still run refreshLayout() when a late quote lands, so it must not share its provider.
                setLayoutProvider(newProvider())
                setInfoLayoutProvider(infoLayout)
                bindTo(state)
                setup(request, null)
            }
        },
        modifier = modifier.fillMaxWidth(),
        update = { it.setToggleState(state.optedIn) },
        // A request still in flight on a card that left the screen would otherwise write into the holder. A rotation
        // keeps only the info screen's path: it may be open over the activity and still opts in through this view.
        onRelease = {
            if (it.context.activity()?.isChangingConfigurations == true) it.mirrorShownQuoteOnly(state)
            else it.setOptedInCallback(null)
        },
    )
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

// Read-only cards render the holder's quote instead of hosting a SeelWFPView: a second view would request its
// own quote and both responses would race into the same holder.
@Composable
fun TorridReviewCard(state: TorridBagState, newProvider: () -> WFPWidgetLayoutProvider, modifier: Modifier = Modifier) {
    var showInfo by rememberSaveable { mutableStateOf(false) }
    val provider = remember { newProvider() }
    ProviderCard(provider, state.quote, state.optedIn, modifier, onInfoTapped = { showInfo = true })
    if (showInfo) TorridInfoDialog(state) { showInfo = false }
}

internal fun torridInfoActions(context: Context, state: TorridBagState, onDismiss: () -> Unit): WFPInfoLayoutActions {
    val extra = state.quote?.extraInfo
    fun open(url: String?) = url?.let { SeelWebViewController.show(context, it) }
    return WFPInfoLayoutActions(
        onDismiss,
        { state.setOptedIn(true); onDismiss() },
        { state.setOptedIn(false); onDismiss() },
        { open(extra?.privacyPolicyURL) },
        { open(extra?.termsURL) },
    )
}

// The SDK's info activity cannot take a custom layout from outside the SDK package, and the interactive card's view
// is not on this screen, so the read-only card hosts the same Torrid layout itself and writes the choice to the holder.
@Composable
private fun TorridInfoDialog(state: TorridBagState, onDismiss: () -> Unit) {
    val layout = remember { TorridInfoLayout() }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        AndroidView(
            factory = { context -> layout.build(context, state.quote, torridInfoActions(context, state, onDismiss)) },
            modifier = Modifier.fillMaxSize(),
        )
    }
}

// Previews and tests only: it feeds the provider through its public contract, so it never goes through setup
// or the opt-in callback, which an interactive card must.
@Composable
fun LayoutProviderPreview(
    provider: WFPWidgetLayoutProvider,
    quote: QuotesResponse = TorridFixtures.quote(),
    toggleOn: Boolean = false,
    modifier: Modifier = Modifier,
) = ProviderCard(provider, quote, toggleOn, modifier)

@Composable
private fun ProviderCard(
    provider: WFPWidgetLayoutProvider,
    quote: QuotesResponse?,
    toggleOn: Boolean,
    modifier: Modifier,
    onInfoTapped: () -> Unit = {},
) {
    AndroidView(
        factory = { context ->
            FrameLayout(context).also {
                provider.buildLayout(it, WFPWidgetLayoutActions({ onInfoTapped() }, WFPWidgetLayoutActions.OnToggleChanged { }, {}))
            }
        },
        modifier = modifier.fillMaxWidth(),
        update = {
            provider.updateLayout(it, WFPWidgetLayoutData(quote, false, ToggleStyle.CHECKBOX_STYLE, toggleOn, null, null, null, true))
        },
    )
}

enum class TorridScenario(val label: String) {
    SHIP_ONLY("Ship only"), OPTED_IN("Opted in"), MIXED("Mixed cart"), LOADING("Loading"), ERROR("Quote error");

    fun applyTo(state: TorridBagState) {
        state.setLoading(this == LOADING)
        state.setMixedCart(this == MIXED)
        state.setQuote(if (this == ERROR) null else TorridFixtures.quote())
        state.setOptedIn(this == OPTED_IN)
    }
}

// Offline demo of the Checkout+ and summary states: it drives only the holder. The cards render whatever the real
// quote says, so their states are covered by the card tests and screenshots, which use the fixture.
@Composable
fun TorridScenarioPicker(state: TorridBagState, modifier: Modifier = Modifier) {
    Row(modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), Arrangement.spacedBy(8.dp)) {
        TorridScenario.values().forEach { scenario ->
            BasicText(
                scenario.label,
                Modifier.heightIn(min = 48.dp).border(1.dp, Color.Black).clickable { scenario.applyTo(state) }
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                TextStyle(fontSize = 14.sp),
            )
        }
    }
}

@Composable
private fun Heading(text: String) = BasicText(text, style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold))

@Composable
private fun Summary(state: TorridBagState) {
    Column(Modifier.fillMaxWidth().background(Color.White)) {
        SummaryRow("Subtotal", state.money(state.subtotal))
        if (state.showsWorryFreeRow) SummaryRow(state.productName, state.money(state.price!!))
        SummaryRow("Estimated total", state.money(state.total), bold = true)
    }
}

@Composable
private fun SummaryRow(label: String, value: String, bold: Boolean = false) {
    val style = TextStyle(fontSize = 14.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal)
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
        BasicText(label, style = style)
        BasicText(value, style = style)
    }
}
