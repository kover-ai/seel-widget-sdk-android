package com.seel.widget.compose

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.google.gson.GsonBuilder
import com.seel.widget.models.QuotesRequest
import com.seel.widget.models.QuotesResponse
import com.seel.widget.network.NetworkError
import com.seel.widget.network.SeelApiClient
import com.seel.widget.ui.SeelWFPView
import com.seel.widget.ui.layout.WFPInfoLayoutProvider
import com.seel.widget.ui.layout.WFPWidgetLayoutProvider

/**
 * Worry-Free Purchase widget for Compose screens, backed by [SeelWFPView].
 *
 * [optedIn] is the shopper's choice and belongs to the caller. Keep it in `rememberSaveable` so it
 * survives rotation:
 *
 * ```
 * var optedIn by rememberSaveable { mutableStateOf(true) }
 * SeelWFPWidget(
 *     quote = cartQuote,
 *     optedIn = optedIn,
 *     onOptedInChange = { optedIn = it },
 *     onCoverageChange = { covered, quote -> cart.applySeel(covered, quote) },
 * )
 * ```
 *
 * [onOptedInChange] fires only when the shopper changes their choice (toggle or info page).
 * [onCoverageChange] reports what the widget applies to the cart: `false` while there is no
 * accepted quote, whatever the shopper chose.
 *
 * A quote with the same content as the last one is not requested again, so building a new
 * [QuotesRequest] on every recomposition is safe, provided its content is deterministic: the
 * content is re-serialized on every recomposition to compare it, so a field that changes over time
 * (a timestamp, a random id) makes the widget request a new quote each time.
 *
 * Pass a new [QuotesRequest] instance when the cart changes: editing one in place does not trigger
 * a recomposition, so the change is not seen.
 *
 * After a failed quote (reported to [onQuoteResult]) the widget hides; pass a new [refreshKey] to
 * request the same content again. Use a value whose equality and `toString()` both change, such as
 * a counter. Only the result of the quote currently shown reaches [onQuoteResult]; a superseded
 * request that resolves late is dropped.
 *
 * [layoutProvider] and [infoLayoutProvider] (experimental) replace the built-in widget and info
 * layouts. `remember` the instance: a new one on each recomposition rebuilds the widget every time.
 *
 * @param update runs on every recomposition, for [SeelWFPView] styling such as colors or corner radius.
 */
@Composable
fun SeelWFPWidget(
    quote: QuotesRequest,
    optedIn: Boolean,
    onOptedInChange: (optedIn: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    onCoverageChange: (covered: Boolean, quote: QuotesResponse?) -> Unit = { _, _ -> },
    onQuoteResult: SeelApiClient.SeelApiCallback<QuotesResponse>? = null,
    refreshKey: Any? = null,
    layoutProvider: WFPWidgetLayoutProvider? = null,
    infoLayoutProvider: WFPInfoLayoutProvider? = null,
    update: (SeelWFPView) -> Unit = {},
) {
    val currentOnOptedInChange by rememberUpdatedState(onOptedInChange)
    val currentOnCoverageChange by rememberUpdatedState(onCoverageChange)
    val currentOnQuoteResult by rememberUpdatedState(onQuoteResult)
    val currentOptedIn by rememberUpdatedState(optedIn)
    val quoteKey = remember(quote, refreshKey) { quoteKeyOf(quote) + "#" + refreshKey }
    val host = remember { WidgetHost() }
    host.acceptInfoChoice = { applied -> if (applied != currentOptedIn) currentOnOptedInChange(applied) }

    AndroidView(
        factory = { context ->
            InfoChoiceBridge.register(host)
            SeelWFPView(context).apply {
                setOptedInCallback { applied, response ->
                    // The view also reports a forced `false` while loading or without an accepted
                    // quote; treating that as the shopper's choice would lose it for the next quote
                    // and across rotation.
                    val forced = host.loading || response == null || response.isRejected
                    host.lastResponse = response
                    if (!forced) {
                        host.lastApplied = applied
                        if (applied != currentOptedIn) currentOnOptedInChange(applied)
                    }
                    currentOnCoverageChange(applied, response)
                }
            }
        },
        modifier = modifier,
        update = { view ->
            if (optedIn != host.lastApplied) {
                view.setToggleState(optedIn)
                host.lastApplied = optedIn
                // setToggleState does not report back, so the cart would keep the old coverage.
                val applied = host.lastResponse
                if (applied != null && !applied.isRejected && !host.loading) {
                    currentOnCoverageChange(optedIn, applied)
                }
            }
            view.setLayoutProvider(layoutProvider)
            view.setInfoLayoutProvider(infoLayoutProvider)
            update(view)
            if (quoteKey != host.requestedQuoteKey) {
                val token = ++host.requestToken
                host.loading = true
                // The view only reports at the end of a load, so without this the previous cart's
                // quote would stay applied to the cart while the new one is in flight.
                val previous = host.lastResponse
                host.lastResponse = null
                if (previous != null && !previous.isRejected) currentOnCoverageChange(false, null)
                val callback = object : SeelApiClient.SeelApiCallback<QuotesResponse> {
                    // SeelWFPView still reports superseded responses to its callback; the caller must
                    // only see the result of the quote the widget is showing.
                    override fun onSuccess(response: QuotesResponse) {
                        if (token != host.requestToken) return
                        host.loading = false
                        if (!host.released) currentOnQuoteResult?.onSuccess(response)
                    }

                    override fun onError(error: NetworkError, message: String?) {
                        if (token != host.requestToken) return
                        host.loading = false
                        if (!host.released) currentOnQuoteResult?.onError(error, message)
                    }
                }
                if (host.requestedQuoteKey == null) {
                    view.setup(quote, callback)
                } else {
                    view.updateWidgetWhenChanged(quote, callback)
                }
                host.requestedQuoteKey = quoteKey
                InfoChoiceBridge.takePending(quoteKey)?.let { host.acceptInfoChoice(it) }
            }
        },
        onRelease = { view ->
            host.released = true
            InfoChoiceBridge.unregister(host)
            val shown = host.lastResponse
            val key = host.requestedQuoteKey
            // A rotation keeps the info screen open over the activity, and its opt-in still lands on this released
            // view. Hand that one choice to the recreated widget; a late quote result carries a new response object
            // and stays dropped.
            if (key != null && shown != null && !shown.isRejected && view.context.activity()?.isChangingConfigurations == true) {
                view.setOptedInCallback { applied, response ->
                    if (response === shown) InfoChoiceBridge.forward(key, applied)
                }
            } else {
                view.setOptedInCallback(null)
            }
        },
    )
}

private tailrec fun Context.activity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.activity()
    else -> null
}

// Main thread only. It carries an info-screen choice from a view released by a rotation to the widget that replaced it,
// or parks it until the next widget requests a quote, which takes it only for the same key so it cannot go stale.
private object InfoChoiceBridge {
    private val live = mutableSetOf<WidgetHost>()
    private var pendingKey: String? = null
    private var pendingChoice = false

    fun register(host: WidgetHost) {
        live.add(host)
    }

    fun unregister(host: WidgetHost) {
        live.remove(host)
    }

    fun forward(key: String, applied: Boolean) {
        val target = live.firstOrNull { it.requestedQuoteKey == key }
        if (target != null) {
            target.acceptInfoChoice(applied)
        } else {
            pendingKey = key
            pendingChoice = applied
        }
    }

    fun takePending(key: String): Boolean? {
        val choice = if (pendingKey == key) pendingChoice else null
        pendingKey = null
        return choice
    }
}

private val QUOTE_KEY_GSON = GsonBuilder().serializeSpecialFloatingPointValues().create()

// A request gson cannot serialize falls back to instance identity rather than crashing composition;
// the quote call itself then reports the error the View API would.
private fun quoteKeyOf(quote: QuotesRequest): String =
    runCatching { QUOTE_KEY_GSON.toJson(quote) }
        .getOrElse { "instance:" + System.identityHashCode(quote) }

private class WidgetHost {
    var requestedQuoteKey: String? = null
    var requestToken = 0
    var loading = false
    var lastApplied: Boolean? = null
    var lastResponse: QuotesResponse? = null
    var released = false
    var acceptInfoChoice: (Boolean) -> Unit = {}
}
