package com.seel.widget.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.os.Looper;

import androidx.test.core.app.ApplicationProvider;

import com.google.gson.Gson;
import com.seel.widget.core.Constants;
import com.seel.widget.core.SeelClient;
import com.seel.widget.core.SeelEnvironment;
import com.seel.widget.models.QuotesRequest;
import com.seel.widget.models.QuotesResponse;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLog;

import java.lang.ref.WeakReference;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import okhttp3.mockwebserver.MockWebServer;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@SuppressWarnings("deprecation")
public class HostProviderQuoteTest {

    private static final String QUOTE_JSON = "{\"quote_id\":\"q1\",\"status\":\"accepted\",\"price\":2.99}";

    private Context context;
    private MockWebServer server;
    private FakeProvider provider;

    @Before
    public void setUp() throws Exception {
        context = ApplicationProvider.getApplicationContext();
        server = new MockWebServer();
        server.start();
        String base = server.url("/").toString();
        // Retrofit keeps the mock base URL after the provider configure, so any HTTP leak is counted.
        SeelClient.getInstance().configure(context, "sk_unused", SeelEnvironment.DEVELOPMENT,
                base.substring(0, base.length() - 1));
        SeelApiClient.getInstance(context).reinitialize();
        provider = new FakeProvider();
        SeelClient.getInstance().configure(context, provider, SeelEnvironment.DEVELOPMENT);
    }

    @After
    public void tearDown() throws Exception {
        idle(Constants.CALL_TIMEOUT * 3L);
        server.shutdown();
        SeelClient.getInstance().reset();
    }

    @Test
    public void quoteGoesToProviderWithKeyModeBodyAndNeverToTheNetwork() throws Exception {
        ShadowLog.clear();
        QuotesRequest request = sampleRequest();
        Recorder recorder = new Recorder();

        SeelApiClient.getInstance(context).getQuotes(request, recorder);
        idle(0);

        assertEquals(1, provider.count());
        SeelHostRequest sent = provider.get(0).request;
        assertEquals(SeelHostOperation.QUOTE, sent.getOperation());
        assertEquals("/v1/ecommerce/quotes", sent.getPath());
        assertEquals(new Gson().toJson(request), sent.getBody());
        assertEquals(Constants.VERSION, sent.getApiVersion());
        assertTrue(provider.get(0).onMain);

        provider.get(0).callback.onResponse(200, QUOTE_JSON);
        idle(Constants.CALL_TIMEOUT * 2L);

        assertEquals(0, server.getRequestCount());
        assertEquals(1, recorder.size());
        for (ShadowLog.LogItem item : ShadowLog.getLogs()) {
            assertFalse("key warning in provider mode: " + item.msg,
                    item.msg != null && item.msg.contains("API key is missing"));
        }
    }

    @Test
    public void quoteFromBackgroundThreadStillCallsProviderOnMain() throws Exception {
        Recorder recorder = new Recorder();

        Thread worker = new Thread(() -> SeelApiClient.getInstance(context).getQuotes(sampleRequest(), recorder));
        worker.start();
        worker.join();
        idle(0);

        assertEquals(1, provider.count());
        assertTrue(provider.get(0).onMain);
    }

    @Test
    public void validQuoteAnsweredFromBackgroundThreadIsDeliveredOnMain() throws Exception {
        Recorder recorder = new Recorder();
        SeelApiClient.getInstance(context).getQuotes(sampleRequest(), recorder);
        idle(0);

        Thread host = new Thread(() -> provider.get(0).callback.onResponse(200, QUOTE_JSON));
        host.start();
        host.join();
        idle(0);

        assertEquals(1, recorder.size());
        Delivery d = recorder.get(0);
        assertNull(d.error);
        assertEquals("q1", d.response.getQuoteID());
        assertEquals("accepted", d.response.getStatus());
        assertTrue(d.onMain);
    }

    @Test
    public void synchronousAnswerInsideSendIsDeliveredLaterNotReentrantly() {
        provider.answerInline = cb -> cb.onResponse(200, QUOTE_JSON);
        Recorder recorder = new Recorder();

        SeelApiClient.getInstance(context).getQuotes(sampleRequest(), recorder);
        assertEquals(0, recorder.size());

        idle(0);
        assertEquals(1, recorder.size());
        assertEquals("q1", recorder.get(0).response.getQuoteID());
    }

    @Test
    public void literalNullBodyIsServerErrorAndNeverSuccess() {
        Delivery d = singleAnswer(200, "null");
        assertEquals(NetworkError.SERVER_ERROR, d.error);
        assertEquals("Server error: 200", d.message);
        assertNull(d.response);
    }

    @Test
    public void emptyOrBlankOrMissingBodyIsNetworkError() {
        for (String body : new String[] {"", "   \n", null}) {
            Delivery d = singleAnswer(200, body);
            assertEquals("body <" + body + ">", NetworkError.NETWORK_ERROR, d.error);
            assertEquals("Network request failed", d.message);
        }
    }

    @Test
    public void unparsableOrWrongShapeBodyIsNetworkError() {
        for (String body : new String[] {"not json", "[1,2]", "\"text\"", "{\"quote_id\":\"q1\"} trailing"}) {
            Delivery d = singleAnswer(200, body);
            assertEquals("body <" + body + ">", NetworkError.NETWORK_ERROR, d.error);
            assertEquals("Network request failed", d.message);
        }
    }

    @Test
    public void noContentStatusIsServerErrorAsRetrofitSkipsTheConverter() {
        Delivery d = singleAnswer(204, "");
        assertEquals(NetworkError.SERVER_ERROR, d.error);
        assertEquals("Server error: 204", d.message);
    }

    @Test
    public void twoServiceUnavailableThenOkSucceedsAfterThreeSendsWithBackoff() {
        Recorder recorder = new Recorder();
        SeelApiClient.getInstance(context).getQuotes(sampleRequest(), recorder);
        idle(0);

        provider.get(0).callback.onResponse(503, "{}");
        idle(Constants.RETRY_BASE_DELAY_MS - 1);
        assertEquals("first retry waits at least the base delay", 1, provider.count());
        idle(Constants.RETRY_BASE_DELAY_MS);
        assertEquals(2, provider.count());

        provider.get(1).callback.onResponse(503, "{}");
        idle(2 * Constants.RETRY_BASE_DELAY_MS - 1);
        assertEquals("second retry waits at least twice the base delay", 2, provider.count());
        idle(Constants.RETRY_BASE_DELAY_MS);
        assertEquals(3, provider.count());

        provider.get(2).callback.onResponse(200, QUOTE_JSON);
        idle(Constants.CALL_TIMEOUT * 2L);

        assertEquals(3, provider.count());
        assertEquals(1, recorder.size());
        assertEquals("q1", recorder.get(0).response.getQuoteID());
    }

    @Test
    public void badRequestIsFinalAfterOneSend() {
        Recorder recorder = new Recorder();
        SeelApiClient.getInstance(context).getQuotes(sampleRequest(), recorder);
        idle(0);

        provider.get(0).callback.onResponse(400, "{\"error\":\"merchant not found\"}");
        idle(Constants.CALL_TIMEOUT * 2L);

        assertEquals(1, provider.count());
        assertEquals(1, recorder.size());
        assertEquals(NetworkError.SERVER_ERROR, recorder.get(0).error);
        assertEquals("Server error: 400", recorder.get(0).message);
    }

    @Test
    public void serverErrorOnEveryAttemptIsServerErrorAfterThreeSends() {
        Recorder recorder = new Recorder();
        SeelApiClient.getInstance(context).getQuotes(sampleRequest(), recorder);
        answerEachAttempt(cb -> cb.onResponse(500, "boom"));

        assertEquals(Constants.MAX_RETRY_ATTEMPTS, provider.count());
        assertEquals(1, recorder.size());
        assertEquals(NetworkError.SERVER_ERROR, recorder.get(0).error);
        assertEquals("Server error: 500", recorder.get(0).message);
    }

    @Test
    public void failureOnEveryAttemptIsNetworkErrorAfterThreeSends() {
        Recorder recorder = new Recorder();
        SeelApiClient.getInstance(context).getQuotes(sampleRequest(), recorder);
        answerEachAttempt(cb -> cb.onFailure(new java.io.IOException("offline")));

        assertEquals(Constants.MAX_RETRY_ATTEMPTS, provider.count());
        assertEquals(1, recorder.size());
        assertEquals(NetworkError.NETWORK_ERROR, recorder.get(0).error);
        assertEquals("Network request failed", recorder.get(0).message);
    }

    @Test
    public void quoteGsonCannotSerialiseIsOneNetworkErrorOnMainAndNeverSent() {
        QuotesRequest request = sampleRequest();
        QuotesRequest.LineItem item = new QuotesRequest.LineItem();
        item.setPrice(Double.NaN);
        request.setLineItems(Collections.singletonList(item));
        Recorder recorder = new Recorder();

        SeelApiClient.getInstance(context).getQuotes(request, recorder);
        assertEquals("the error is posted, not thrown or delivered inline", 0, recorder.size());
        idle(Constants.CALL_TIMEOUT * 2L);

        assertEquals(0, provider.count());
        assertEquals(1, recorder.size());
        assertEquals(NetworkError.NETWORK_ERROR, recorder.get(0).error);
        assertEquals("Network request failed", recorder.get(0).message);
        assertTrue(recorder.get(0).onMain);
    }

    @Test
    public void providerThrowingInsideSendIsRetriedThenNetworkError() {
        provider.throwOnSend = new IllegalStateException("host bug");
        Recorder recorder = new Recorder();

        SeelApiClient.getInstance(context).getQuotes(sampleRequest(), recorder);
        assertEquals("a throw must not deliver inside getQuotes", 0, recorder.size());
        idle(Constants.CALL_TIMEOUT * 2L);

        assertEquals(Constants.MAX_RETRY_ATTEMPTS, provider.count());
        assertEquals(1, recorder.size());
        assertEquals(NetworkError.NETWORK_ERROR, recorder.get(0).error);
    }

    @Test
    public void providerSneakyThrowingCheckedExceptionIsRetriedThenNetworkError() {
        provider.sneakyThrowOnSend = new java.io.IOException("checked from a Kotlin host");
        Recorder recorder = new Recorder();

        SeelApiClient.getInstance(context).getQuotes(sampleRequest(), recorder);
        assertEquals(0, recorder.size());
        idle(Constants.CALL_TIMEOUT * 2L);

        assertEquals(Constants.MAX_RETRY_ATTEMPTS, provider.count());
        assertEquals(1, recorder.size());
        assertEquals(NetworkError.NETWORK_ERROR, recorder.get(0).error);
        assertEquals("Network request failed", recorder.get(0).message);
    }

    @Test
    public void settledCallDoesNotPinTheIntegratorCallbackWhileTheHostKeepsItsCallback() throws Exception {
        WeakReference<Recorder> integrator = startQuoteWithUnreferencedRecorder();
        idle(0);
        idle(Constants.CALL_TIMEOUT * 2L);
        assertTrue("the host still holds its callbacks", provider.count() >= 1);

        for (int i = 0; i < 20 && integrator.get() != null; i++) {
            System.gc();
            Thread.sleep(20);
        }

        assertNull("integrator callback still reachable after the call settled", integrator.get());
        assertNotNull(provider.get(0).callback);
    }

    private WeakReference<Recorder> startQuoteWithUnreferencedRecorder() {
        Recorder recorder = new Recorder();
        SeelApiClient.getInstance(context).getQuotes(sampleRequest(), recorder);
        return new WeakReference<>(recorder);
    }

    @Test
    public void duplicateAndLateAnswersNeverStartASecondRetryChain() {
        Recorder recorder = new Recorder();
        SeelApiClient.getInstance(context).getQuotes(sampleRequest(), recorder);
        idle(0);

        SeelHostCallback first = provider.get(0).callback;
        first.onResponse(503, "{}");
        first.onResponse(503, "{}");
        idle(2 * Constants.RETRY_BASE_DELAY_MS);
        assertEquals(2, provider.count());

        first.onResponse(200, "{\"quote_id\":\"late\"}");
        first.onFailure(null);
        idle(0);
        assertEquals(0, recorder.size());

        provider.get(1).callback.onResponse(200, "{\"quote_id\":\"q2\"}");
        provider.get(1).callback.onResponse(200, "{\"quote_id\":\"dup\"}");
        idle(Constants.CALL_TIMEOUT * 2L);

        assertEquals(2, provider.count());
        assertEquals(1, recorder.size());
        assertEquals("q2", recorder.get(0).response.getQuoteID());
    }

    @Test
    public void everyAttemptAnsweringTwiceStillSendsAtMostThreeTimesAndDeliversOnce() {
        Recorder recorder = new Recorder();
        SeelApiClient.getInstance(context).getQuotes(sampleRequest(), recorder);
        answerEachAttempt(cb -> {
            cb.onResponse(503, "{}");
            cb.onResponse(503, "{}");
        });
        idle(Constants.CALL_TIMEOUT * 2L);

        assertEquals(Constants.MAX_RETRY_ATTEMPTS, provider.count());
        assertEquals(1, recorder.size());
    }

    @Test
    public void silentProviderTimesOutEachAttemptAndFailsAtTheCallDeadline() {
        Recorder recorder = new Recorder();
        SeelApiClient.getInstance(context).getQuotes(sampleRequest(), recorder);
        idle(0);
        assertEquals(1, provider.count());

        idle(Constants.READ_TIMEOUT - 1);
        assertEquals(1, provider.count());
        idle(1 + 2 * Constants.RETRY_BASE_DELAY_MS);
        assertEquals("a timed-out attempt is retried", 2, provider.count());

        idle(Constants.CALL_TIMEOUT - Constants.READ_TIMEOUT - 2 * Constants.RETRY_BASE_DELAY_MS - 1);
        assertEquals(0, recorder.size());
        idle(1);
        assertEquals(1, recorder.size());
        assertEquals(NetworkError.NETWORK_ERROR, recorder.get(0).error);
        assertEquals("Network request failed", recorder.get(0).message);

        provider.get(0).callback.onResponse(200, QUOTE_JSON);
        provider.get(1).callback.onResponse(200, QUOTE_JSON);
        idle(Constants.CALL_TIMEOUT * 3L);
        assertEquals(1, recorder.size());
        assertEquals(2, provider.count());
    }

    @Test
    public void reconfigureMidRetryKeepsTheCallOnItsOriginalProvider() {
        Recorder recorder = new Recorder();
        SeelApiClient.getInstance(context).getQuotes(sampleRequest(), recorder);
        idle(0);
        provider.get(0).callback.onResponse(503, "{}");

        FakeProvider replacement = new FakeProvider();
        SeelClient.getInstance().configure(context, replacement, SeelEnvironment.DEVELOPMENT);
        idle(2 * Constants.RETRY_BASE_DELAY_MS);
        provider.get(1).callback.onFailure(null);
        idle(3 * Constants.RETRY_BASE_DELAY_MS);
        provider.get(2).callback.onResponse(200, QUOTE_JSON);
        idle(0);

        assertEquals(3, provider.count());
        assertEquals(0, replacement.count());
        assertEquals("q1", recorder.get(0).response.getQuoteID());

        SeelApiClient.getInstance(context).getQuotes(sampleRequest(), new Recorder());
        idle(0);
        assertEquals("a new call reads the new provider", 1, replacement.count());
    }

    private Delivery singleAnswer(int status, String body) {
        provider.clear();
        Recorder recorder = new Recorder();
        SeelApiClient.getInstance(context).getQuotes(sampleRequest(), recorder);
        idle(0);
        provider.get(0).callback.onResponse(status, body);
        idle(Constants.CALL_TIMEOUT * 2L);
        assertEquals(1, provider.count());
        assertEquals(1, recorder.size());
        return recorder.get(0);
    }

    private void answerEachAttempt(java.util.function.Consumer<SeelHostCallback> answer) {
        idle(0);
        for (int answered = 0; answered < provider.count(); answered++) {
            answer.accept(provider.get(answered).callback);
            idle(Constants.RETRY_BASE_DELAY_MS << (answered + 1));
        }
    }

    @SuppressWarnings("unchecked")
    private static <E extends Throwable> void sneakyThrow(Throwable t) throws E {
        throw (E) t;
    }

    private static void idle(long ms) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    private static QuotesRequest sampleRequest() {
        QuotesRequest r = new QuotesRequest();
        r.setType("seel-wfp");
        r.setCartID("cart_1");
        r.setMerchantID("m_1");
        r.setDeviceID("d_1");
        return r;
    }

    static final class Sent {
        final SeelHostRequest request;
        final SeelHostCallback callback;
        final boolean onMain;

        Sent(SeelHostRequest request, SeelHostCallback callback, boolean onMain) {
            this.request = request;
            this.callback = callback;
            this.onMain = onMain;
        }
    }

    static final class FakeProvider implements SeelHostProvider {
        private final List<Sent> sends = Collections.synchronizedList(new ArrayList<>());
        RuntimeException throwOnSend;
        Throwable sneakyThrowOnSend;
        java.util.function.Consumer<SeelHostCallback> answerInline;

        @Override
        public void send(SeelHostRequest request, SeelHostCallback callback) {
            sends.add(new Sent(request, callback, Looper.myLooper() == Looper.getMainLooper()));
            if (answerInline != null) answerInline.accept(callback);
            if (throwOnSend != null) throw throwOnSend;
            if (sneakyThrowOnSend != null) HostProviderQuoteTest.<RuntimeException>sneakyThrow(sneakyThrowOnSend);
        }

        int count() {
            return sends.size();
        }

        Sent get(int i) {
            return sends.get(i);
        }

        void clear() {
            sends.clear();
        }
    }

    static final class Delivery {
        final QuotesResponse response;
        final NetworkError error;
        final String message;
        final boolean onMain;

        Delivery(QuotesResponse response, NetworkError error, String message) {
            this.response = response;
            this.error = error;
            this.message = message;
            this.onMain = Looper.myLooper() == Looper.getMainLooper();
        }
    }

    static final class Recorder implements SeelApiClient.SeelApiCallback<QuotesResponse> {
        private final List<Delivery> deliveries = Collections.synchronizedList(new ArrayList<>());

        @Override
        public void onSuccess(QuotesResponse response) {
            deliveries.add(new Delivery(response, null, null));
        }

        @Override
        public void onError(NetworkError error, String message) {
            deliveries.add(new Delivery(null, error, message));
        }

        int size() {
            return deliveries.size();
        }

        Delivery get(int i) {
            return deliveries.get(i);
        }
    }
}
