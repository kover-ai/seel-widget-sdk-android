package com.seel.widget.example.torrid

import android.content.Context
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.seel.widget.core.SeelClient
import com.seel.widget.core.SeelEnvironment
import com.seel.widget.models.QuotesRequest
import com.seel.widget.models.QuotesResponse
import com.seel.widget.network.NetworkError
import com.seel.widget.network.SeelApiClient
import com.seel.widget.ui.SeelWFPView
import com.seel.widget.ui.layout.ToggleStyle
import com.seel.widget.ui.layout.WFPWidgetLayoutData
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.robolectric.Shadows.shadowOf

internal class QuoteHost(private val context: Context) {
    val server = MockWebServer().apply { start() }
    val view = SeelWFPView(context)
    val optedIn = mutableListOf<Boolean>()

    init {
        val base = server.url("/").toString().trimEnd('/')
        SeelClient.getInstance().configure(context, "sk_test", SeelEnvironment.DEVELOPMENT, base)
        SeelApiClient.getInstance(context).reinitialize()
        view.setOptedInCallback { opted, _ -> optedIn += opted }
    }

    fun enqueue(quoteJson: String, code: Int = 200, delayMs: Long = 0) {
        server.enqueue(MockResponse().setResponseCode(code).setBody(quoteJson).setBodyDelay(delayMs, TimeUnit.MILLISECONDS))
    }

    // A 4xx fails at once; a 5xx would be retried with backoff.
    fun loadError() = load("{}", 400)

    fun load(quoteJson: String, code: Int = 200) {
        enqueue(quoteJson, code)
        val request = QuotesRequest().apply {
            cartID = "c1"
            merchantID = "m1"
            type = "seel-wfp"
        }
        val done = CountDownLatch(1)
        view.setup(request, object : SeelApiClient.SeelApiCallback<QuotesResponse> {
            override fun onSuccess(response: QuotesResponse) = done.countDown()
            override fun onError(error: NetworkError, message: String) = done.countDown()
        })
        val deadline = System.currentTimeMillis() + 10_000
        while (done.count > 0 && System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            done.await(10, TimeUnit.MILLISECONDS)
        }
        shadowOf(Looper.getMainLooper()).idle()
        check(done.count == 0L) { "quote never arrived" }
    }

    fun close() {
        server.shutdown()
        SeelClient.getInstance().reset()
    }
}

internal fun rejected(json: String) = json.replace("\"accepted\"", "\"rejected\"")

internal fun unknownStatus(json: String) = json.replace("\"accepted\"", "\"declined\"")

internal fun loadingData(toggleOn: Boolean, style: ToggleStyle = ToggleStyle.CHECKBOX_STYLE) =
    WFPWidgetLayoutData(null, true, style, toggleOn, null, null, null, true)

internal fun View.allViews(): Sequence<View> = sequence {
    yield(this@allViews)
    if (this@allViews is ViewGroup) for (i in 0 until childCount) yieldAll(getChildAt(i).allViews())
}

internal inline fun <reified T : View> View.all() = allViews().filterIsInstance<T>().toList()

internal fun View.visibleToUser(): Boolean =
    visibility == View.VISIBLE && ((parent as? View)?.visibleToUser() ?: true)

internal fun View.texts() = all<TextView>().filter { it.visibleToUser() }.map { it.text.toString() }

internal fun View.textView(text: String) = all<TextView>().first { it.text.toString() == text }

internal fun View.layoutAt360dp() {
    val density = resources.displayMetrics.density
    val width = (360 * density).toInt()
    measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED)
    layout(0, 0, measuredWidth, measuredHeight)
}

internal fun View.dpToPx(dp: Int) = dp * resources.displayMetrics.density

internal fun awaitMain(timeoutMs: Long = 10_000, condition: () -> Boolean) {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (!condition() && System.currentTimeMillis() < deadline) {
        shadowOf(Looper.getMainLooper()).idle()
        Thread.sleep(10)
    }
    check(condition()) { "condition not met within ${timeoutMs}ms" }
}

// The card joins the two words with a no-break space so they wrap as one unit.
internal const val LEARN_MORE_NBSP = "Learn\u00a0more"
