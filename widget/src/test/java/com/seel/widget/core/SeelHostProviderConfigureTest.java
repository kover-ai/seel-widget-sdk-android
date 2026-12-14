package com.seel.widget.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;

import androidx.test.core.app.ApplicationProvider;

import com.seel.widget.SeelWidgetSDK;
import com.seel.widget.TestSupport;
import com.seel.widget.models.QuotesRequest;
import com.seel.widget.models.QuotesResponse;
import com.seel.widget.network.NetworkError;
import com.seel.widget.network.SeelApiClient;
import com.seel.widget.network.SeelHostCallback;
import com.seel.widget.network.SeelHostOperation;
import com.seel.widget.network.SeelHostProvider;
import com.seel.widget.network.SeelHostRequest;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import okhttp3.mockwebserver.RecordedRequest;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
@SuppressWarnings("deprecation")
public class SeelHostProviderConfigureTest {

    private final SeelHostProvider provider = (request, callback) -> { };
    private Context context;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        SeelClient.getInstance().reset();
    }

    @After
    public void tearDown() {
        SeelClient.getInstance().reset();
    }

    @Test
    public void providerConfigureSetsProviderAndNoKey() {
        SeelWidgetSDK.getInstance().configure(context, provider, SeelEnvironment.DEVELOPMENT);

        assertTrue(SeelWidgetSDK.getInstance().isConfigured());
        assertNull(SeelWidgetSDK.getInstance().getApiKey());
        assertSame(provider, SeelClient.getInstance().getHostProvider());
        assertEquals(SeelEnvironment.DEVELOPMENT, SeelClient.getInstance().getEnvironment());
    }

    @Test
    public void providerConfigureWithoutEnvironmentDefaultsToProduction() {
        SeelWidgetSDK.getInstance().configure(context, provider);

        assertTrue(SeelClient.getInstance().isConfigured());
        assertEquals(SeelEnvironment.PRODUCTION, SeelClient.getInstance().getEnvironment());
    }

    @Test
    public void providerConfigureAfterKeyClearsKey() {
        SeelClient.getInstance().configure(context, "sk_key", SeelEnvironment.DEVELOPMENT, null);

        SeelClient.getInstance().configure(context, provider, SeelEnvironment.DEVELOPMENT);

        assertNull(SeelClient.getInstance().getApiKey());
        assertSame(provider, SeelClient.getInstance().getHostProvider());
    }

    @Test
    public void keyConfigureAfterProviderClearsProvider() {
        SeelClient.getInstance().configure(context, provider, SeelEnvironment.DEVELOPMENT);

        SeelClient.getInstance().configure(context, "sk_key", SeelEnvironment.DEVELOPMENT, null);

        assertNull(SeelClient.getInstance().getHostProvider());
        assertEquals("sk_key", SeelClient.getInstance().getApiKey());
        assertTrue(SeelClient.getInstance().isConfigured());
    }

    @Test
    public void shortKeyConfigureAfterProviderClearsProvider() {
        SeelWidgetSDK.getInstance().configure(context, provider);

        SeelWidgetSDK.getInstance().configure(context, "sk_key");

        assertNull(SeelClient.getInstance().getHostProvider());
        assertEquals("sk_key", SeelClient.getInstance().getApiKey());
    }

    @Test
    public void resetClearsKeyAndProvider() {
        SeelClient.getInstance().configure(context, provider, null);
        SeelClient.getInstance().reset();
        assertNull(SeelClient.getInstance().getHostProvider());
        assertNull(SeelClient.getInstance().getApiKey());
        assertFalse(SeelClient.getInstance().isConfigured());

        SeelClient.getInstance().configure(context, "sk_key", null, null);
        SeelClient.getInstance().reset();
        assertNull(SeelClient.getInstance().getApiKey());
        assertFalse(SeelClient.getInstance().isConfigured());
    }

    @Test
    public void nullProviderThrows() {
        try {
            SeelWidgetSDK.getInstance().configure(context, (SeelHostProvider) null);
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            assertFalse(SeelClient.getInstance().isConfigured());
        }
    }

    @Test
    public void nullContextThrows() {
        try {
            SeelClient.getInstance().configure(null, provider, SeelEnvironment.PRODUCTION);
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            assertFalse(SeelClient.getInstance().isConfigured());
        }
    }

    @Test
    public void loadConfigurationKeepsProviderMode() {
        SeelClient.getInstance().configure(context, provider, SeelEnvironment.DEVELOPMENT);

        SeelClient.getInstance().loadConfiguration(context);

        assertTrue(SeelClient.getInstance().isConfigured());
        assertSame(provider, SeelClient.getInstance().getHostProvider());
    }

    @Test
    public void everyKeyConfigureOverloadIsDeprecated() {
        List<String> missing = new ArrayList<>();
        int found = 0;
        for (Class<?> type : new Class<?>[]{SeelClient.class, SeelWidgetSDK.class}) {
            for (Method m : type.getDeclaredMethods()) {
                Class<?>[] params = m.getParameterTypes();
                if (!m.getName().equals("configure") || params.length < 2 || params[1] != String.class) {
                    continue;
                }
                found++;
                if (!m.isAnnotationPresent(Deprecated.class)) {
                    missing.add(type.getSimpleName() + "." + m);
                }
            }
        }
        assertTrue("no key configure overloads found, the reflection filter is wrong", found > 0);
        assertTrue("not @Deprecated: " + missing, missing.isEmpty());
    }

    @Test
    public void hostRequestExposesItsFieldsAndRejectsNulls() {
        SeelHostRequest r = new SeelHostRequest(SeelHostOperation.QUOTE, "/v1/ecommerce/quotes", "{}", "v1");
        assertEquals(SeelHostOperation.QUOTE, r.getOperation());
        assertEquals("/v1/ecommerce/quotes", r.getPath());
        assertEquals("{}", r.getBody());
        assertEquals("v1", r.getApiVersion());
        try {
            new SeelHostRequest(SeelHostOperation.EVENT, null, "{}", "v1");
            fail("expected IllegalArgumentException");
        } catch (IllegalArgumentException expected) {
            // path is required
        }
        SeelHostCallback cb = new SeelHostCallback() {
            @Override public void onResponse(int statusCode, String body) { }
            @Override public void onFailure(Throwable error) { }
        };
        assertNotNull(cb);
    }

    @Test
    public void keyModeStillSendsApiKeyHeader() throws Exception {
        MockWebServer server = new MockWebServer();
        server.start();
        try {
            server.enqueue(new MockResponse().setResponseCode(200).setBody("{\"quote_id\":\"q1\"}"));
            String base = server.url("/").toString();
            SeelClient.getInstance().configure(context, "sk_regression", SeelEnvironment.DEVELOPMENT,
                    base.substring(0, base.length() - 1));
            SeelApiClient.getInstance(context).reinitialize();

            CountDownLatch done = new CountDownLatch(1);
            SeelApiClient.getInstance(context).getQuotes(new QuotesRequest(),
                    new SeelApiClient.SeelApiCallback<QuotesResponse>() {
                        @Override public void onSuccess(QuotesResponse response) { done.countDown(); }
                        @Override public void onError(NetworkError error, String message) { done.countDown(); }
                    });
            assertTrue(TestSupport.awaitWhileIdlingMain(done, 15_000));

            RecordedRequest recorded = server.takeRequest();
            assertEquals("sk_regression", recorded.getHeader("X-Seel-Api-Key"));
        } finally {
            server.shutdown();
        }
    }
}
