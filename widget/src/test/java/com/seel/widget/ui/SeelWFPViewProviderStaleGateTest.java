package com.seel.widget.ui;

import static org.junit.Assert.assertEquals;
import static org.robolectric.Shadows.shadowOf;

import android.content.Context;
import android.os.Looper;

import androidx.test.core.app.ApplicationProvider;

import com.seel.widget.core.SeelClient;
import com.seel.widget.core.SeelEnvironment;
import com.seel.widget.models.QuotesRequest;
import com.seel.widget.models.QuotesResponse;
import com.seel.widget.network.NetworkError;
import com.seel.widget.network.SeelApiClient;
import com.seel.widget.network.SeelHostCallback;
import com.seel.widget.network.SeelHostProvider;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SeelWFPViewProviderStaleGateTest {

    private final List<SeelHostCallback> held = new ArrayList<>();
    private final SeelHostProvider holdingProvider = (request, callback) -> held.add(callback);
    private Context context;

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        SeelClient.getInstance().reset();
        SeelClient.getInstance().configure(context, holdingProvider, SeelEnvironment.DEVELOPMENT);
        SeelApiClient.getInstance(context);
    }

    @After
    public void tearDown() {
        idle(30_000);
        SeelClient.getInstance().reset();
    }

    @Test
    public void supersededProviderAnswerReachesIntegratorButNotTheView() {
        SeelWFPView view = new SeelWFPView(context);
        List<String> viewQuotes = new ArrayList<>();
        view.setOptedInCallback((optedIn, quote) -> viewQuotes.add(quote != null ? quote.getQuoteID() : null));
        List<String> integrator = new ArrayList<>();
        SeelApiClient.SeelApiCallback<QuotesResponse> callback = new SeelApiClient.SeelApiCallback<QuotesResponse>() {
            @Override
            public void onSuccess(QuotesResponse response) {
                integrator.add(response.getQuoteID());
            }

            @Override
            public void onError(NetworkError error, String message) {
                integrator.add("error:" + error);
            }
        };

        view.setup(request("cart_1"), callback);
        view.updateWidgetWhenChanged(request("cart_2"), callback);
        idle(0);
        assertEquals(2, held.size());

        held.get(1).onResponse(200, "{\"quote_id\":\"q2\",\"status\":\"accepted\",\"price\":3.5}");
        idle(0);
        assertEquals(List.of("q2"), integrator);
        assertEquals(List.of("q2"), viewQuotes);

        held.get(0).onResponse(200, "{\"quote_id\":\"q1\",\"status\":\"accepted\",\"price\":1.0}");
        idle(0);
        assertEquals("the stale answer still reaches the integrator, as key mode", List.of("q2", "q1"), integrator);
        assertEquals("the stale answer must not touch the view", List.of("q2"), viewQuotes);

        view.turnOn(true);
        assertEquals("the view still holds request 2's quote", "q2", viewQuotes.get(viewQuotes.size() - 1));
        assertEquals(2, viewQuotes.size());
    }

    private static QuotesRequest request(String cartId) {
        QuotesRequest r = new QuotesRequest();
        r.setType("seel-wfp");
        r.setCartID(cartId);
        return r;
    }

    private static void idle(long ms) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms));
    }
}
