package com.seel.widget.network;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.os.Looper;

import androidx.test.core.app.ApplicationProvider;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.seel.widget.SeelWidgetSDK;
import com.seel.widget.TestSupport;
import com.seel.widget.core.Constants;
import com.seel.widget.core.SeelClient;
import com.seel.widget.core.SeelEnvironment;
import com.seel.widget.models.EventsRequest;
import com.seel.widget.models.EventsResponse;
import com.seel.widget.models.UserConfigRequest;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@SuppressWarnings("deprecation")
public class HostProviderEventsUserConfigTest {

    private Context context;
    private MockWebServer server;
    private String base;
    private HostProviderQuoteTest.FakeProvider provider;

    @Before
    public void setUp() throws Exception {
        context = ApplicationProvider.getApplicationContext();
        server = new MockWebServer();
        server.start();
        String url = server.url("/").toString();
        base = url.substring(0, url.length() - 1);
        SeelClient.getInstance().configure(context, "sk_unused", SeelEnvironment.DEVELOPMENT, base);
        SeelApiClient.getInstance(context).reinitialize(base);
        provider = new HostProviderQuoteTest.FakeProvider();
        SeelClient.getInstance().configure(context, provider, SeelEnvironment.DEVELOPMENT);
    }

    @After
    public void tearDown() throws Exception {
        idle(Constants.CALL_TIMEOUT * 3L);
        server.shutdown();
        SeelClient.getInstance().reset();
    }

    @Test
    public void sdkEventGoesToProviderWithEventIdAndNeverToTheNetwork() {
        EventsRecorder recorder = new EventsRecorder();
        SeelWidgetSDK.getInstance().createEvents(sampleEvent(), recorder);
        idle(0);

        assertEquals(1, provider.count());
        SeelHostRequest sent = provider.get(0).request;
        assertEquals(SeelHostOperation.EVENT, sent.getOperation());
        assertEquals("/v1/ecommerce/events", sent.getPath());
        assertEquals(Constants.VERSION, sent.getApiVersion());
        JsonObject body = JsonParser.parseString(sent.getBody()).getAsJsonObject();
        assertTrue(body.has("event_id"));
        assertFalse(body.get("event_id").getAsString().isEmpty());
        assertTrue(provider.get(0).onMain);

        provider.get(0).callback.onResponse(200, "{}");
        idle(0);
        assertEquals(1, recorder.size());
        assertEquals(0, server.getRequestCount());
    }

    @Test
    public void directApiClientEventWithoutIdStillCarriesAGeneratedId() {
        EventsRequest request = sampleEvent();
        SeelApiClient.getInstance(context).createEvents(request, new EventsRecorder());
        idle(0);

        JsonObject body = JsonParser.parseString(provider.get(0).request.getBody()).getAsJsonObject();
        assertNotNull(body.get("event_id"));
        assertFalse(body.get("event_id").getAsString().isEmpty());
        assertEquals(request.getEventID(), body.get("event_id").getAsString());
    }

    @Test
    public void directApiClientEventKeepsACallerSuppliedId() {
        EventsRequest request = sampleEvent();
        request.setEventID("evt_caller");
        SeelApiClient.getInstance(context).createEvents(request, new EventsRecorder());
        idle(0);

        assertEquals("evt_caller",
                JsonParser.parseString(provider.get(0).request.getBody()).getAsJsonObject().get("event_id").getAsString());
    }

    @Test
    public void eventOkWithJsonIsSuccess() {
        EventsRecorder recorder = new EventsRecorder();
        SeelApiClient.getInstance(context).createEvents(sampleEvent(), recorder);
        idle(0);
        provider.get(0).callback.onResponse(200, "{\"event_id\":\"e1\"}");
        idle(0);

        assertEquals(1, recorder.size());
        assertEquals(null, recorder.errors.get(0));
    }

    @Test
    public void eventServerErrorIsFinalAfterExactlyOneSend() {
        EventsRecorder recorder = new EventsRecorder();
        SeelApiClient.getInstance(context).createEvents(sampleEvent(), recorder);
        idle(0);
        provider.get(0).callback.onResponse(500, "boom");
        idle(Constants.CALL_TIMEOUT * 2L);

        assertEquals(1, provider.count());
        assertEquals(1, recorder.size());
        assertEquals(NetworkError.SERVER_ERROR, recorder.errors.get(0));
        assertEquals("Server error: 500", recorder.messages.get(0));
    }

    @Test
    public void eventFailureIsFinalAfterExactlyOneSend() {
        EventsRecorder recorder = new EventsRecorder();
        SeelApiClient.getInstance(context).createEvents(sampleEvent(), recorder);
        idle(0);
        provider.get(0).callback.onFailure(new java.io.IOException("offline"));
        idle(Constants.CALL_TIMEOUT * 2L);

        assertEquals(1, provider.count());
        assertEquals(NetworkError.NETWORK_ERROR, recorder.errors.get(0));
    }

    @Test
    public void unansweredEventIsNetworkErrorAtTheFiveSecondAttemptTimeout() {
        EventsRecorder recorder = new EventsRecorder();
        SeelApiClient.getInstance(context).createEvents(sampleEvent(), recorder);
        idle(Constants.READ_TIMEOUT - 1);
        assertEquals(0, recorder.size());
        idle(1);

        assertEquals(1, recorder.size());
        assertEquals(NetworkError.NETWORK_ERROR, recorder.errors.get(0));
        idle(Constants.CALL_TIMEOUT * 2L);
        assertEquals(1, provider.count());
        assertEquals(1, recorder.size());
    }

    @Test
    public void eventProviderSneakyThrowingCheckedExceptionIsNetworkErrorWithoutEscaping() {
        provider.sneakyThrowOnSend = new java.io.IOException("checked from a Kotlin host");
        EventsRecorder recorder = new EventsRecorder();

        SeelApiClient.getInstance(context).createEvents(sampleEvent(), recorder);
        assertEquals(0, recorder.size());
        idle(Constants.CALL_TIMEOUT * 2L);

        assertEquals(1, provider.count());
        assertEquals(NetworkError.NETWORK_ERROR, recorder.errors.get(0));
    }

    @Test
    public void userConfigGoesToProviderWithEncodedPathAndGsonBody() {
        UserConfigRequest request = new UserConfigRequest("m_1", true);
        SeelApiClient.getInstance(context).postUserConfig("user/1 a?b#c", request);
        idle(0);

        assertEquals(1, provider.count());
        SeelHostRequest sent = provider.get(0).request;
        assertEquals(SeelHostOperation.USER_CONFIG, sent.getOperation());
        assertEquals("/v1/ecommerce/user-configs/user%2F1%20a%3Fb%23c", sent.getPath());
        assertEquals(new Gson().toJson(request), sent.getBody());
        assertEquals(Constants.VERSION, sent.getApiVersion());

        provider.get(0).callback.onResponse(200, "{}");
        idle(Constants.CALL_TIMEOUT * 2L);
        assertEquals(0, server.getRequestCount());
    }

    @Test
    public void userIdEncodingKeepsUnreservedAndEncodesUtf8WithoutPlusForSpace() {
        assertEquals("AZaz09-._~", SeelApiClient.encodePathSegment("AZaz09-._~"));
        assertEquals("a%20b", SeelApiClient.encodePathSegment("a b"));
        assertEquals("%2B%25%2F", SeelApiClient.encodePathSegment("+%/"));
        assertEquals("%C3%A9%E2%82%AC", SeelApiClient.encodePathSegment("é€"));
    }

    @Test
    public void userConfigServiceUnavailableThenOkIsTwoSends() {
        SeelApiClient.getInstance(context).postUserConfig("u1", new UserConfigRequest("m_1", true));
        idle(0);
        provider.get(0).callback.onResponse(503, "{}");
        idle(2 * Constants.RETRY_BASE_DELAY_MS);
        assertEquals(2, provider.count());
        provider.get(1).callback.onResponse(200, "{}");
        idle(Constants.CALL_TIMEOUT * 2L);

        assertEquals(2, provider.count());
        assertEquals(0, server.getRequestCount());
    }

    @Test
    public void userConfigNeverAnsweredStopsAtTheTenSecondDeadlineWithoutFurtherSends() {
        SeelApiClient.getInstance(context).postUserConfig("u1", new UserConfigRequest("m_1", true));
        idle(Constants.CALL_TIMEOUT);
        int sends = provider.count();
        idle(Constants.CALL_TIMEOUT * 2L);

        assertTrue(sends >= 2 && sends <= Constants.MAX_RETRY_ATTEMPTS);
        assertEquals(sends, provider.count());
    }

    @Test
    public void eventGsonCannotSerialiseIsOneNetworkErrorOnMainAndNeverSent() {
        EventsRequest request = sampleEvent();
        request.setEventInfo(Collections.<String, Object>singletonMap("amount", Double.NaN));
        EventsRecorder recorder = new EventsRecorder();

        SeelApiClient.getInstance(context).createEvents(request, recorder);
        assertEquals(0, recorder.size());
        idle(Constants.CALL_TIMEOUT * 2L);

        assertEquals(0, provider.count());
        assertEquals(1, recorder.size());
        assertEquals(NetworkError.NETWORK_ERROR, recorder.errors.get(0));
        assertTrue(recorder.onMain.get(0));
    }

    @Test
    public void keyModeUserConfigDotSegmentsNeverReachTheNetworkAndNeverThrow() throws Exception {
        SeelClient.getInstance().configure(context, "sk_key", SeelEnvironment.DEVELOPMENT, base);
        SeelApiClient.getInstance(context).reinitialize(base);

        for (String id : new String[]{".", ".."}) {
            SeelApiClient.getInstance(context).postUserConfig(id, new UserConfigRequest("m_1", true));
        }
        idle(500);
        Thread.sleep(300);

        assertEquals(0, server.getRequestCount());
    }

    @Test
    public void providerUserConfigDotSegmentsMatchKeyModeAndSendNothing() {
        for (String id : new String[]{".", ".."}) {
            SeelApiClient.getInstance(context).postUserConfig(id, new UserConfigRequest("m_1", true));
            idle(Constants.CALL_TIMEOUT * 2L);
        }

        assertEquals(0, provider.count());
        assertEquals(0, server.getRequestCount());
    }

    @Test
    public void providerUserConfigIdThatMerelyContainsDotsIsStillSent() {
        SeelApiClient.getInstance(context).postUserConfig("a.b", new UserConfigRequest("m_1", true));
        SeelApiClient.getInstance(context).postUserConfig("...", new UserConfigRequest("m_1", true));
        idle(0);

        assertEquals(2, provider.count());
        assertEquals("/v1/ecommerce/user-configs/a.b", provider.get(0).request.getPath());
    }

    @Test
    public void userConfigThrowingProviderNeverEscapes() {
        provider.sneakyThrowOnSend = new java.io.IOException("checked");
        SeelApiClient.getInstance(context).postUserConfig("u1", new UserConfigRequest("m_1", true));
        idle(Constants.CALL_TIMEOUT * 2L);

        assertEquals(Constants.MAX_RETRY_ATTEMPTS, provider.count());
    }

    @Test
    public void userConfigIgnoresTheBodyLikeKeyMode() {
        for (int i = 0; i < 3; i++) {
            provider.clear();
            SeelApiClient.getInstance(context).postUserConfig("u1", new UserConfigRequest("m_1", true));
            idle(0);
            int status = i == 2 ? 204 : 200;
            provider.get(0).callback.onResponse(status, i == 0 ? "<html>junk" : "");
            idle(Constants.CALL_TIMEOUT * 2L);
            assertEquals("status " + status + " is success, no retry", 1, provider.count());
        }
    }

    @Test
    public void voidResponseTypeTreatsAny2xxAsSuccessWithoutParsing() {
        String[][] answers = {{"200", "<html>junk"}, {"200", ""}, {"204", ""}, {"404", "{}"}};
        String[] expected = {"success", "success", "success", "error:SERVER_ERROR"};
        for (int i = 0; i < answers.length; i++) {
            provider.clear();
            List<String> outcomes = new ArrayList<>();
            HostProviderCall.start(provider,
                    new SeelHostRequest(SeelHostOperation.USER_CONFIG, "/v1/ecommerce/user-configs/u1", "{}", Constants.VERSION),
                    Void.class, 1, new SeelApiClient.SeelApiCallback<Void>() {
                        @Override public void onSuccess(Void response) { outcomes.add("success"); }
                        @Override public void onError(NetworkError error, String message) { outcomes.add("error:" + error); }
                    });
            idle(0);
            provider.get(0).callback.onResponse(Integer.parseInt(answers[i][0]), answers[i][1]);
            idle(0);
            assertEquals(answers[i][0] + " " + answers[i][1], Collections.singletonList(expected[i]), outcomes);
        }
    }

    @Test
    public void userConfigClientErrorIsNotRetried() {
        SeelApiClient.getInstance(context).postUserConfig("u1", new UserConfigRequest("m_1", true));
        idle(0);
        provider.get(0).callback.onResponse(404, "{}");
        idle(Constants.CALL_TIMEOUT * 2L);
        assertEquals(1, provider.count());
    }

    @Test
    public void backgroundThreadCallsReachTheProviderOnMainAndDeliverOnMain() throws Exception {
        EventsRecorder recorder = new EventsRecorder();
        Thread worker = new Thread(() -> {
            SeelWidgetSDK.getInstance().createEvents(sampleEvent(), recorder);
            SeelApiClient.getInstance(context).postUserConfig("u1", new UserConfigRequest("m_1", true));
        });
        worker.start();
        worker.join();
        idle(0);

        assertEquals(2, provider.count());
        assertTrue(provider.get(0).onMain);
        assertTrue(provider.get(1).onMain);
        assertEquals(SeelHostOperation.EVENT, provider.get(0).request.getOperation());
        assertEquals(SeelHostOperation.USER_CONFIG, provider.get(1).request.getOperation());

        Thread host = new Thread(() -> provider.get(0).callback.onResponse(200, "{}"));
        host.start();
        host.join();
        idle(0);

        assertEquals(1, recorder.size());
        assertTrue(recorder.onMain.get(0));
    }

    @Test
    public void userConfigAfterSwitchingFromKeyToProviderUsesTheProvider() {
        SeelClient.getInstance().configure(context, "sk_key", SeelEnvironment.DEVELOPMENT, base);
        SeelApiClient.getInstance(context).reinitialize(base);
        SeelClient.getInstance().configure(context, provider, SeelEnvironment.DEVELOPMENT);

        SeelApiClient.getInstance(context).postUserConfig("u1", new UserConfigRequest("m_1", true));
        idle(0);
        assertEquals(1, provider.count());
    }

    @Test
    public void keyModeEventReachesTheLogHostWithTheApiKeyHeader() throws Exception {
        SeelClient.getInstance().configure(context, "sk_key_mode", SeelEnvironment.DEVELOPMENT, base);
        SeelApiClient.getInstance(context).reinitialize(base);
        server.enqueue(new MockResponse().setResponseCode(200).setBody("{}"));

        CountDownLatch done = new CountDownLatch(1);
        SeelWidgetSDK.getInstance().createEvents(sampleEvent(), new SeelApiClient.SeelApiCallback<EventsResponse>() {
            @Override
            public void onSuccess(EventsResponse response) {
                done.countDown();
            }

            @Override
            public void onError(NetworkError error, String message) {
                done.countDown();
            }
        });
        assertTrue(TestSupport.awaitWhileIdlingMain(done, 5000));

        RecordedRequest recorded = server.takeRequest();
        assertEquals("/v1/ecommerce/events", recorded.getPath());
        assertEquals("sk_key_mode", recorded.getHeader(Constants.API_KEY_HEADER));
        assertEquals(0, provider.count());
    }

    private static EventsRequest sampleEvent() {
        return new EventsRequest("session_1", "customer_1", "widget", "opt_in");
    }

    private static void idle(long ms) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }

    static final class EventsRecorder implements SeelApiClient.SeelApiCallback<EventsResponse> {
        final List<NetworkError> errors = Collections.synchronizedList(new ArrayList<>());
        final List<String> messages = Collections.synchronizedList(new ArrayList<>());
        final List<Boolean> onMain = Collections.synchronizedList(new ArrayList<>());

        @Override
        public void onSuccess(EventsResponse response) {
            errors.add(null);
            messages.add(null);
            onMain.add(Looper.myLooper() == Looper.getMainLooper());
        }

        @Override
        public void onError(NetworkError error, String message) {
            errors.add(error);
            messages.add(message);
            onMain.add(Looper.myLooper() == Looper.getMainLooper());
        }

        int size() {
            return errors.size();
        }
    }
}
