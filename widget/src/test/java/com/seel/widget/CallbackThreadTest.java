package com.seel.widget;

import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.os.Looper;

import androidx.test.core.app.ApplicationProvider;

import com.seel.widget.core.SeelClient;
import com.seel.widget.core.SeelEnvironment;
import com.seel.widget.models.EventsRequest;
import com.seel.widget.models.QuotesRequest;
import com.seel.widget.models.QuotesResponse;
import com.seel.widget.network.NetworkError;
import com.seel.widget.network.SeelApiClient;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class CallbackThreadTest {

    private Context context;
    private MockWebServer server;

    @Before
    public void setUp() throws Exception {
        context = ApplicationProvider.getApplicationContext();
        server = new MockWebServer();
        server.start();
        SeelClient.getInstance().reset();
    }

    @After
    public void tearDown() throws Exception {
        server.shutdown();
        SeelClient.getInstance().reset();
    }

    private <T> SeelApiClient.SeelApiCallback<T> recordThread(AtomicBoolean onMain, CountDownLatch done) {
        return new SeelApiClient.SeelApiCallback<T>() {
            @Override
            public void onSuccess(T response) {
                onMain.set(Looper.myLooper() == Looper.getMainLooper());
                done.countDown();
            }

            @Override
            public void onError(NetworkError error, String message) {
                onMain.set(Looper.myLooper() == Looper.getMainLooper());
                done.countDown();
            }
        };
    }

    @Test
    public void createEventsErrorFromBackgroundThreadIsDeliveredOnMain() throws Exception {
        AtomicBoolean onMain = new AtomicBoolean(false);
        CountDownLatch done = new CountDownLatch(1);

        Thread worker = new Thread(() -> SeelWidgetSDK.getInstance().createEvents(
                new EventsRequest(), recordThread(onMain, done)));
        worker.start();
        worker.join();

        assertTrue(TestSupport.awaitWhileIdlingMain(done, 5_000));
        assertTrue("SDK-not-configured error must arrive on the main thread", onMain.get());
    }

    @Test
    public void quoteValidationErrorFromBackgroundThreadIsDeliveredOnMain() throws Exception {
        AtomicBoolean onMain = new AtomicBoolean(false);
        CountDownLatch done = new CountDownLatch(1);

        Thread worker = new Thread(() -> SeelApiClient.getInstance(context).getQuotes(
                new QuotesRequest(), recordThread(onMain, done)));
        worker.start();
        worker.join();

        assertTrue(TestSupport.awaitWhileIdlingMain(done, 5_000));
        assertTrue(onMain.get());
    }

    @Test
    public void quoteResponseIsDeliveredOnMain() throws Exception {
        String base = server.url("/").toString();
        SeelClient.getInstance().configure(context, "sk_test", SeelEnvironment.DEVELOPMENT,
                base.substring(0, base.length() - 1));
        SeelApiClient.getInstance(context).reinitialize();
        server.enqueue(new MockResponse().setResponseCode(200).setBody("{\"quote_id\":\"q1\"}"));

        AtomicBoolean onMain = new AtomicBoolean(false);
        CountDownLatch done = new CountDownLatch(1);
        SeelApiClient.getInstance(context).getQuotes(new QuotesRequest(),
                this.<QuotesResponse>recordThread(onMain, done));

        assertTrue(TestSupport.awaitWhileIdlingMain(done, 10_000));
        assertTrue("network response must arrive on the main thread", onMain.get());
    }
}
