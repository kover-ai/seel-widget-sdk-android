package com.seel.widget.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;
import android.os.Looper;

import androidx.test.core.app.ApplicationProvider;

import com.seel.widget.SeelWidgetSDK;
import com.seel.widget.TestSupport;
import com.seel.widget.core.Constants;
import com.seel.widget.core.SeelClient;
import com.seel.widget.core.SeelEnvironment;
import com.seel.widget.models.EventsRequest;
import com.seel.widget.models.EventsResponse;
import com.seel.widget.models.QuotesRequest;
import com.seel.widget.models.QuotesResponse;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowLog;

import java.io.IOException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.SocketPolicy;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SeelApiClientRetryTest {

    private MockWebServer server;
    private Context context;

    @Before
    public void setUp() throws Exception {
        server = new MockWebServer();
        server.start();
        context = ApplicationProvider.getApplicationContext();
        String base = server.url("/").toString();
        SeelClient.getInstance().configure(context, "sk_test", SeelEnvironment.DEVELOPMENT,
                base.substring(0, base.length() - 1));
        SeelApiClient.getInstance(context).reinitialize();
    }

    @After
    public void tearDown() throws Exception {
        server.shutdown();
        SeelClient.getInstance().reset();
    }

    private QuoteResult quote() throws InterruptedException {
        CountDownLatch done = new CountDownLatch(1);
        QuoteResult result = new QuoteResult();
        SeelApiClient.getInstance(context).getQuotes(new QuotesRequest(),
                new SeelApiClient.SeelApiCallback<QuotesResponse>() {
                    @Override
                    public void onSuccess(QuotesResponse response) {
                        result.success.set(response);
                        done.countDown();
                    }

                    @Override
                    public void onError(NetworkError error, String message) {
                        result.error.set(error);
                        done.countDown();
                    }
                });
        assertTrue("quote callback never fired", TestSupport.awaitWhileIdlingMain(done, 15_000));
        return result;
    }

    @Test
    public void clientErrorIsNotRetried() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(401).setBody("{}"));

        QuoteResult result = quote();

        assertEquals(1, server.getRequestCount());
        assertEquals(NetworkError.SERVER_ERROR, result.error.get());
    }

    @Test
    public void badRequestIsNotRetried() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(400).setBody("{}"));

        quote();

        assertEquals(1, server.getRequestCount());
    }

    @Test
    public void serverErrorIsRetriedUntilSuccess() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(503));
        server.enqueue(new MockResponse().setResponseCode(200).setBody("{\"quote_id\":\"q1\"}"));

        QuoteResult result = quote();

        assertEquals(2, server.getRequestCount());
        assertEquals("q1", result.success.get().getQuoteID());
        assertNull(result.error.get());
    }

    @Test
    public void serverErrorStopsAfterMaxAttempts() throws Exception {
        for (int i = 0; i < 5; i++) {
            server.enqueue(new MockResponse().setResponseCode(500));
        }

        QuoteResult result = quote();

        assertEquals(3, server.getRequestCount());
        assertEquals(NetworkError.SERVER_ERROR, result.error.get());
    }

    @Test
    public void serverErrorWithRetryAfterZeroStillStopsAtMaxAttempts() throws Exception {
        for (int i = 0; i < 10; i++) {
            server.enqueue(new MockResponse().setResponseCode(503).setHeader("Retry-After", "0"));
        }

        quote();

        assertEquals(Constants.MAX_RETRY_ATTEMPTS, server.getRequestCount());
    }

    @Test
    public void networkFailureIsRetried() throws Exception {
        server.enqueue(new MockResponse().setSocketPolicy(SocketPolicy.DISCONNECT_AT_START));
        server.enqueue(new MockResponse().setResponseCode(200).setBody("{\"quote_id\":\"q2\"}"));

        QuoteResult result = quote();

        assertEquals("q2", result.success.get().getQuoteID());
    }

    @Test
    public void eventPostIsNeverRetried() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(503));
        server.enqueue(new MockResponse().setResponseCode(200).setBody("{}"));

        Request post = new Request.Builder()
                .url(server.url("/v1/ecommerce/events"))
                .post(RequestBody.create("{}", MediaType.get("application/json")))
                .build();
        try (Response response = SeelApiClient.getInstance(context).eventsHttpClient().newCall(post).execute()) {
            assertEquals(503, response.code());
        }

        assertEquals(1, server.getRequestCount());
    }

    @Test
    public void createEventsServerErrorIsNotRetried() throws Exception {
        String base = server.url("/").toString();
        SeelApiClient.getInstance(context).reinitialize(base.substring(0, base.length() - 1));
        server.enqueue(new MockResponse().setResponseCode(503).setHeader("Retry-After", "0"));
        server.enqueue(new MockResponse().setResponseCode(200).setBody("{}"));

        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<NetworkError> error = new AtomicReference<>();
        AtomicBoolean onMain = new AtomicBoolean(false);
        SeelApiClient.getInstance(context).createEvents(new EventsRequest(),
                new SeelApiClient.SeelApiCallback<EventsResponse>() {
                    @Override
                    public void onSuccess(EventsResponse response) {
                        done.countDown();
                    }

                    @Override
                    public void onError(NetworkError e, String message) {
                        error.set(e);
                        onMain.set(Looper.myLooper() == Looper.getMainLooper());
                        done.countDown();
                    }
                });

        assertTrue(TestSupport.awaitWhileIdlingMain(done, 10_000));
        assertEquals(1, server.getRequestCount());
        assertEquals(NetworkError.SERVER_ERROR, error.get());
        assertTrue(onMain.get());
        assertEquals("/v1/ecommerce/events", server.takeRequest().getPath());
    }

    @Test
    public void eventsClientKeepsOkHttpStalePooledConnectionRecovery() {
        assertTrue(SeelApiClient.getInstance(context).eventsHttpClient().retryOnConnectionFailure());
    }

    @Test
    public void eventAfterIdleKeepAliveCloseIsStillDelivered() throws Exception {
        server.enqueue(new MockResponse().setBody("{}").setSocketPolicy(SocketPolicy.DISCONNECT_AT_END));
        server.enqueue(new MockResponse().setResponseCode(200).setBody("{}"));
        OkHttpClient events = SeelApiClient.getInstance(context).eventsHttpClient();

        for (int i = 0; i < 2; i++) {
            Request post = new Request.Builder()
                    .url(server.url("/v1/ecommerce/events"))
                    .post(RequestBody.create("{}", MediaType.get("application/json")))
                    .build();
            try (Response response = events.newCall(post).execute()) {
                assertEquals(200, response.code());
            }
        }
    }

    @Test
    public void directApiClientCreateEventsFillsMissingEventIdAndKeepsAnExistingOne() throws Exception {
        String base = server.url("/").toString();
        SeelApiClient.getInstance(context).reinitialize(base.substring(0, base.length() - 1));
        server.enqueue(new MockResponse().setResponseCode(200).setBody("{}"));
        server.enqueue(new MockResponse().setResponseCode(200).setBody("{}"));

        EventsRequest withoutId = new EventsRequest();
        EventsRequest withId = new EventsRequest();
        withId.setEventID("evt_caller");
        for (EventsRequest request : new EventsRequest[] {withoutId, withId}) {
            CountDownLatch done = new CountDownLatch(1);
            SeelApiClient.getInstance(context).createEvents(request,
                    new SeelApiClient.SeelApiCallback<EventsResponse>() {
                        @Override
                        public void onSuccess(EventsResponse response) {
                            done.countDown();
                        }

                        @Override
                        public void onError(NetworkError e, String message) {
                            done.countDown();
                        }
                    });
            assertTrue(TestSupport.awaitWhileIdlingMain(done, 10_000));
        }

        Pattern id = Pattern.compile("\"event_id\":\"([^\"]+)\"");
        Matcher first = id.matcher(server.takeRequest().getBody().readUtf8());
        Matcher second = id.matcher(server.takeRequest().getBody().readUtf8());
        assertTrue("a request without an id must get one", first.find());
        assertTrue(second.find());
        assertEquals("evt_caller", second.group(1));
    }

    @Test
    public void everyCreateEventsCallCarriesAFreshEventId() throws Exception {
        String base = server.url("/").toString();
        SeelApiClient.getInstance(context).reinitialize(base.substring(0, base.length() - 1));
        server.enqueue(new MockResponse().setResponseCode(200).setBody("{}"));
        server.enqueue(new MockResponse().setResponseCode(200).setBody("{}"));

        for (int i = 0; i < 2; i++) {
            CountDownLatch done = new CountDownLatch(1);
            SeelWidgetSDK.getInstance().createEvents(new EventsRequest(),
                    new SeelApiClient.SeelApiCallback<EventsResponse>() {
                        @Override
                        public void onSuccess(EventsResponse response) {
                            done.countDown();
                        }

                        @Override
                        public void onError(NetworkError e, String message) {
                            done.countDown();
                        }
                    });
            assertTrue(TestSupport.awaitWhileIdlingMain(done, 10_000));
        }

        Pattern id = Pattern.compile("\"event_id\":\"([^\"]+)\"");
        Matcher first = id.matcher(server.takeRequest().getBody().readUtf8());
        Matcher second = id.matcher(server.takeRequest().getBody().readUtf8());
        assertTrue(first.find());
        assertTrue(second.find());
        assertNotEquals(first.group(1), second.group(1));
    }

    @Test
    public void apiKeyHeaderIsSentButRedactedFromLogs() throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody("{}"));

        ShadowLog.clear();

        quote();

        assertEquals("sk_test", server.takeRequest().getHeader("X-Seel-Api-Key"));
        boolean sawHeaderLine = false;
        for (ShadowLog.LogItem item : ShadowLog.getLogs()) {
            assertFalse("API key leaked to logcat: " + item.msg, item.msg != null && item.msg.contains("sk_test"));
            sawHeaderLine |= item.msg != null && item.msg.startsWith("X-Seel-Api-Key:");
        }
        assertTrue("expected the redacted header line in DEVELOPMENT logs", sawHeaderLine);
    }

    private static final class QuoteResult {
        final AtomicReference<QuotesResponse> success = new AtomicReference<>();
        final AtomicReference<NetworkError> error = new AtomicReference<>();
    }
}
