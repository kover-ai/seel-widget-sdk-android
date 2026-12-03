package com.seel.widget.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.google.gson.Gson
import com.seel.widget.models.QuotesRequest
import com.seel.widget.models.QuotesResponse
import com.seel.widget.network.NetworkError
import com.seel.widget.network.SeelApiClient
import com.seel.widget.ui.SeelWFPView

/**
 * Worry-Free Purchase widget for Compose screens, backed by [SeelWFPView].
 *
 * The opted-in state belongs to the caller. Keep it in `rememberSaveable` so it survives rotation:
 *
 * ```
 * var optedIn by rememberSaveable { mutableStateOf(true) }
 * SeelWFPWidget(quote = cartQuote, optedIn = optedIn, onOptedInChange = { on, _ -> optedIn = on })
 * ```
 *
 * [onOptedInChange] reports what the widget applies, so it reports `false` while there is no
 * accepted quote, without clearing the shopper's choice for the next quote.
 * A quote with the same content as the last one is not requested again, so building a new
 * [QuotesRequest] on every recomposition is safe.
 *
 * @param update runs on every recomposition, for [SeelWFPView] styling such as colors or corner radius.
 */
@Composable
fun SeelWFPWidget(
    quote: QuotesRequest,
    optedIn: Boolean,
    onOptedInChange: (optedIn: Boolean, quote: QuotesResponse?) -> Unit,
    modifier: Modifier = Modifier,
    onQuoteResult: SeelApiClient.SeelApiCallback<QuotesResponse>? = null,
    update: (SeelWFPView) -> Unit = {},
) {
    val currentOnOptedInChange by rememberUpdatedState(onOptedInChange)
    val currentOnQuoteResult by rememberUpdatedState(onQuoteResult)
    val quoteKey = remember(quote) { QUOTE_KEY_GSON.toJson(quote) }
    val host = remember { WidgetHost() }

    AndroidView(
        factory = { context ->
            SeelWFPView(context).apply {
                setOptedInCallback { reported, response ->
                    host.lastApplied = reported
                    currentOnOptedInChange(reported, response)
                }
            }
        },
        modifier = modifier,
        update = { view ->
            // Echoing the widget's own forced `false` (no quote yet, rejected quote) back into it
            // would turn the toggle off for the next quote, so only push a caller change.
            if (optedIn != host.lastApplied) {
                view.setToggleState(optedIn)
                host.lastApplied = optedIn
            }
            update(view)
            if (quoteKey != host.requestedQuoteKey) {
                val callback = object : SeelApiClient.SeelApiCallback<QuotesResponse> {
                    override fun onSuccess(response: QuotesResponse) {
                        if (!host.released) currentOnQuoteResult?.onSuccess(response)
                    }

                    override fun onError(error: NetworkError, message: String?) {
                        if (!host.released) currentOnQuoteResult?.onError(error, message)
                    }
                }
                if (host.requestedQuoteKey == null) {
                    view.setup(quote, callback)
                } else {
                    view.updateWidgetWhenChanged(quote, callback)
                }
                host.requestedQuoteKey = quoteKey
            }
        },
        onRelease = { view ->
            host.released = true
            view.setOptedInCallback(null)
        },
    )
}

private val QUOTE_KEY_GSON = Gson()

private class WidgetHost {
    var requestedQuoteKey: String? = null
    var lastApplied: Boolean? = null
    var released = false
}
