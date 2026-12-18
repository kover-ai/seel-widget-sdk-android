package com.seel.widget.example.torrid

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.mutableStateOf
import androidx.core.os.bundleOf
import com.seel.widget.core.FormatMoney
import com.seel.widget.models.QuotesResponse
import com.seel.widget.theme.SeelCheckoutPlusState
import com.seel.widget.ui.SeelWFPView
import java.math.BigDecimal
import java.math.RoundingMode

class TorridBagState(val subtotal: Double = TorridFixtures.BAG_SUBTOTAL) {

    // Explicit setters (setOptedIn must refuse in a mixed cart), so the fields are private and read through getters.
    private val quoteState = mutableStateOf<QuotesResponse?>(null)
    private val optedInState = mutableStateOf(false)
    private val mixedCartState = mutableStateOf(false)
    private val loadingState = mutableStateOf(false)

    val quote: QuotesResponse? get() = quoteState.value
    val optedIn: Boolean get() = optedInState.value
    val isMixedCart: Boolean get() = mixedCartState.value
    val isLoading: Boolean get() = loadingState.value

    fun setQuote(value: QuotesResponse?) { quoteState.value = value }

    fun setLoading(value: Boolean) { loadingState.value = value }

    fun setOptedIn(value: Boolean) { optedInState.value = value && !isMixedCart }

    fun setMixedCart(value: Boolean) {
        mixedCartState.value = value
        if (value) optedInState.value = false
    }

    // A quote that is not accepted prices nothing, so every label drops it whatever optedIn was.
    val price: Double?
        get() = quote?.takeIf { !isLoading && TorridCardParts.isUsable(it) }?.price

    val showsWorryFreeRow: Boolean get() = optedIn && !isMixedCart && price != null

    private val currency: String get() = quote?.currency ?: "USD"

    val productName: String get() = quote?.extraInfo?.widgetTitle ?: TorridTheme.make().checkoutPlusCopy.defaultProductName

    // BigDecimal.valueOf goes through Double.toString, so 1.005 rounds up to 1.01 instead of its binary 1.00499...
    val total: BigDecimal
        get() = BigDecimal.valueOf(subtotal)
            .add(if (showsWorryFreeRow) BigDecimal.valueOf(price!!) else BigDecimal.ZERO)
            .setScale(2, RoundingMode.HALF_UP)

    fun money(amount: Double): String = money(BigDecimal.valueOf(amount).setScale(2, RoundingMode.HALF_UP))

    fun money(amount: BigDecimal): String = FormatMoney.formatMoney(
        amount.toDouble(), currency, FormatMoney.Options().apply { showCurrency = false },
    )

    fun checkoutPlusState(): SeelCheckoutPlusState = SeelCheckoutPlusState.Builder()
        .setSubtotal(subtotal)
        .setCurrency(currency)
        .setQuotePrice(price)
        .setLoading(isLoading)
        .setProductName(productName)
        .setOptedIn(optedIn)
        .setEligible(!isMixedCart)
        .setIneligibleReason(if (isMixedCart) TorridFixtures.mixedCartReason(productName) else null)
        .build()
}

fun SeelWFPView.mirrorInto(state: TorridBagState) = setOptedInCallback(mirrorCallback(state))

// For a card released by a rotation: the info screen it opened still reports the quote this card showed, while a
// request that lands late carries a new response object and must not overwrite a choice made on the new card.
// The holder's quote is this card's, since only one interactive card is on screen at a time.
fun SeelWFPView.mirrorShownQuoteOnly(state: TorridBagState) {
    val shown = state.quote
    val mirror = mirrorCallback(state)
    setOptedInCallback(
        shown?.let { SeelWFPView.WFPOptedInCallback { opted, quote -> if (quote === shown) mirror.onOptedIn(opted, quote) } },
    )
}

private fun SeelWFPView.mirrorCallback(state: TorridBagState) =
    SeelWFPView.WFPOptedInCallback { opted, quote ->
        state.setQuote(quote)
        // The SDK also reports a forced false on a quote error, a rejected quote or a tap while loading. That is not
        // the shopper's choice; the holder's price already drops coverage without an accepted quote.
        if (quote != null && TorridCardParts.isUsable(quote)) state.setOptedIn(opted)
        // The holder may refuse (mixed cart); the SDK has already flipped its own toggle and nothing recomposes.
        setToggleState(state.optedIn)
        // The info screen's opt-in assigns the SDK toggle after this callback returns, so re-assert once it has.
        if (state.optedIn != opted) mainHandler.post { setToggleState(state.optedIn) }
    }

// View.post queues on a detached view until it is attached; the re-assert must run either way.
private val mainHandler = Handler(Looper.getMainLooper())

// The view starts opted in, so align it before setup or the first quote would opt the shopper in.
fun SeelWFPView.bindTo(state: TorridBagState) {
    setToggleState(state.optedIn)
    mirrorInto(state)
}

// Quote and loading are re-fetched after process death, so only the cart and the shopper's choices are saved.
fun TorridBagState.toBundle(): Bundle =
    bundleOf(SUBTOTAL_KEY to subtotal, OPTED_IN_KEY to optedIn, MIXED_CART_KEY to isMixedCart)

fun torridBagStateFrom(saved: Bundle): TorridBagState =
    TorridBagState(saved.getDouble(SUBTOTAL_KEY, TorridFixtures.BAG_SUBTOTAL)).also {
        it.setMixedCart(saved.getBoolean(MIXED_CART_KEY))
        it.setOptedIn(saved.getBoolean(OPTED_IN_KEY))
    }

private const val SUBTOTAL_KEY = "subtotal"
private const val OPTED_IN_KEY = "optedIn"
private const val MIXED_CART_KEY = "mixedCart"
