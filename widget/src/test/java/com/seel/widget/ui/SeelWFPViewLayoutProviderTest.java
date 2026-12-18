package com.seel.widget.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.ColorDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;

import androidx.test.core.app.ApplicationProvider;

import com.seel.widget.TestSupport;
import com.seel.widget.core.Constants;
import com.seel.widget.core.SeelClient;
import com.seel.widget.core.SeelEnvironment;
import com.seel.widget.models.QuotesRequest;
import com.seel.widget.models.QuotesResponse;
import com.seel.widget.network.NetworkError;
import com.seel.widget.network.SeelApiClient;
import com.seel.widget.ui.layout.WFPInfoLayoutActions;
import com.seel.widget.ui.layout.WFPInfoLayoutProvider;
import com.seel.widget.ui.layout.WFPWidgetLayoutActions;
import com.seel.widget.ui.layout.WFPWidgetLayoutData;
import com.seel.widget.ui.layout.WFPWidgetLayoutProvider;
import com.seel.widget.utils.DpPxUtils;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.annotation.Config;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SeelWFPViewLayoutProviderTest {

    private static final String DEFAULT_QUOTE = "{\"quote_id\":\"q1\",\"cart_id\":\"c1\",\"merchant_id\":\"m1\","
            + "\"type\":\"seel-wfp\",\"price\":2.99,\"currency\":\"USD\",\"status\":\"accepted\","
            + "\"extra_info\":{\"widget_title\":\"Worry-Free Purchase\"}}";
    private static final String EBTH_QUOTE = DEFAULT_QUOTE.replace("seel-wfp", "ebth-wfp");

    private Context context;
    private MockWebServer server;

    @Before
    public void setUp() throws Exception {
        context = ApplicationProvider.getApplicationContext();
        server = new MockWebServer();
        server.start();
        String base = server.url("/").toString();
        SeelClient.getInstance().configure(context, "sk_test", SeelEnvironment.DEVELOPMENT,
                base.substring(0, base.length() - 1));
        SeelApiClient.getInstance(context).reinitialize();
        SeelWFPInfoActivity.setStaticInfoLayoutProvider(null);
    }

    @After
    public void tearDown() throws Exception {
        server.shutdown();
        SeelClient.getInstance().reset();
        SeelWFPInfoActivity.setStaticInfoLayoutProvider(null);
        SeelWFPInfoActivity.setStaticCallbacks(null, null, null, null);
    }

    private static class SpyWidgetProvider implements WFPWidgetLayoutProvider {
        final AtomicInteger builds = new AtomicInteger();
        final List<WFPWidgetLayoutData> updates = new ArrayList<>();
        View marker;
        WFPWidgetLayoutActions actions;

        @Override
        public void buildLayout(ViewGroup container, WFPWidgetLayoutActions actions) {
            builds.incrementAndGet();
            this.actions = actions;
            marker = new View(container.getContext());
            container.addView(marker);
        }

        @Override
        public void updateLayout(ViewGroup container, WFPWidgetLayoutData data) {
            updates.add(data);
        }

        boolean isShownIn(ViewGroup container) {
            return marker != null && marker.getParent() == container;
        }
    }

    private static class SpyInfoProvider implements WFPInfoLayoutProvider {
        final AtomicInteger builds = new AtomicInteger();
        WFPInfoLayoutActions actions;
        Button optIn;

        @Override
        public void buildLayout(Activity activity, QuotesResponse quoteResponse, WFPInfoLayoutActions actions) {
            builds.incrementAndGet();
            this.actions = actions;
            optIn = new Button(activity);
            optIn.setOnClickListener(v -> actions.getOnOptIn().run());
            activity.setContentView(optIn);
        }
    }

    private void loadQuote(SeelWFPView view, String body, boolean first) throws Exception {
        server.enqueue(new MockResponse().setResponseCode(200).setBody(body));
        QuotesRequest request = new QuotesRequest();
        request.setCartID("c1");
        request.setMerchantID("m1");
        request.setType("seel-wfp");
        CountDownLatch done = new CountDownLatch(1);
        SeelApiClient.SeelApiCallback<QuotesResponse> callback = new SeelApiClient.SeelApiCallback<QuotesResponse>() {
            @Override
            public void onSuccess(QuotesResponse response) {
                done.countDown();
            }

            @Override
            public void onError(NetworkError error, String message) {
                done.countDown();
            }
        };
        if (first) {
            view.setup(request, callback);
        } else {
            view.updateWidgetWhenChanged(request, callback);
        }
        assertTrue(TestSupport.awaitWhileIdlingMain(done, 10_000));
    }

    private Intent tapInfoAndCaptureIntent(SpyWidgetProvider widgetSpy) {
        widgetSpy.actions.getOnInfoTapped().run();
        Intent started = shadowOf((Application) context).getNextStartedActivity();
        assertNotNull(started);
        return started;
    }

    @Test
    public void customProviderIsBuiltOnceAndReceivesUpdates() {
        SeelWFPView view = new SeelWFPView(context);
        SpyWidgetProvider spy = new SpyWidgetProvider();

        view.setLayoutProvider(spy);

        assertEquals(1, spy.builds.get());
        assertTrue(spy.isShownIn(view));
        assertEquals(1, view.getChildCount());
        assertFalse(spy.updates.isEmpty());
    }

    @Test
    public void sameProviderInstanceIsANoOp() {
        SeelWFPView view = new SeelWFPView(context);
        SpyWidgetProvider spy = new SpyWidgetProvider();
        view.setLayoutProvider(spy);
        View marker = spy.marker;

        view.setLayoutProvider(spy);
        view.setLayoutProvider(spy);

        assertEquals(1, spy.builds.get());
        assertSame(marker, spy.marker);
    }

    @Test
    public void nullOnAFreshViewDoesNotRebuildTheFactoryLayout() {
        SeelWFPView view = new SeelWFPView(context);
        assertTrue(view.getChildCount() > 0);
        View firstChild = view.getChildAt(0);

        view.setLayoutProvider(null);
        view.setLayoutProvider(null);

        assertSame("null with no custom provider must not rebuild", firstChild, view.getChildAt(0));
    }

    @Test
    public void quoteTypeChangeKeepsTheCustomProvider() throws Exception {
        SeelWFPView view = new SeelWFPView(context);
        SpyWidgetProvider spy = new SpyWidgetProvider();
        view.setLayoutProvider(spy);
        loadQuote(view, DEFAULT_QUOTE, true);
        int updatesAfterFirst = spy.updates.size();

        loadQuote(view, EBTH_QUOTE, false);

        assertEquals(1, spy.builds.get());
        assertTrue(spy.isShownIn(view));
        assertTrue(spy.updates.size() > updatesAfterFirst);
        assertEquals("ebth-wfp", spy.updates.get(spy.updates.size() - 1).getQuoteResponse().getType());
    }

    @Test
    public void nullAfterCustomRestoresTheFactoryLayoutForTheCurrentQuoteType() throws Exception {
        SeelWFPView view = new SeelWFPView(context);
        SpyWidgetProvider spy = new SpyWidgetProvider();
        view.setLayoutProvider(spy);
        loadQuote(view, EBTH_QUOTE, true);

        view.setLayoutProvider(null);
        int updatesAfterNull = spy.updates.size();

        assertFalse(spy.isShownIn(view));
        assertTrue(view.getChildCount() > 0);
        loadQuote(view, EBTH_QUOTE, false);
        assertEquals(1, spy.builds.get());
        assertEquals("the removed provider must get no more calls", updatesAfterNull, spy.updates.size());
    }

    @Test
    public void theDefaultLayoutKeepsItsPaddingAndBackgroundOnAFreshView() {
        SeelWFPView view = new SeelWFPView(context);

        int padding = DpPxUtils.dp(16);
        assertEquals(padding, view.getPaddingTop());
        assertEquals(padding, view.getPaddingStart());
        assertTrue(view.getBackground() instanceof ColorDrawable);
        assertEquals(Constants.BACKGROUND_COLOR, ((ColorDrawable) view.getBackground()).getColor());
    }

    @Test
    public void aCustomProviderStartsFromAPlainContainerAfterTheDefaultLayout() throws Exception {
        SeelWFPView view = new SeelWFPView(context);
        loadQuote(view, DEFAULT_QUOTE.replace("accepted", "rejected"), true);
        assertEquals(0.9f, view.getAlpha(), 0f);

        view.setLayoutProvider(new SpyWidgetProvider());

        assertEquals(0, view.getPaddingTop());
        assertEquals(0, view.getPaddingStart());
        assertEquals(0, view.getPaddingEnd());
        assertEquals(0, view.getPaddingBottom());
        assertNull(view.getBackground());
        assertEquals(1f, view.getAlpha(), 0f);
    }

    @Test
    public void aCustomProviderStartsFromAPlainContainerAfterTheEbthLayout() throws Exception {
        SeelWFPView view = new SeelWFPView(context);
        loadQuote(view, EBTH_QUOTE, true);
        assertTrue(view.hasOnClickListeners());
        assertFalse(view.getClipToPadding());

        view.setLayoutProvider(new SpyWidgetProvider());

        assertFalse(view.hasOnClickListeners());
        assertFalse(view.isClickable());
        assertTrue(view.getClipToPadding());
        assertEquals(0, view.getPaddingTop());
    }

    @Test
    public void aCustomProviderThatIgnoresVisibilityIsShownAfterTheDefaultLayoutHidItsContainer() {
        SeelWFPView view = new SeelWFPView(context);
        assertEquals("the default layout hides the view until a quote arrives", View.GONE, view.getVisibility());

        view.setLayoutProvider(new SpyWidgetProvider());

        assertEquals(View.VISIBLE, view.getVisibility());
    }

    @Test
    public void aHostClickListenerAndClipToPaddingSurviveTheFirstQuote() throws Exception {
        SeelWFPView view = new SeelWFPView(context);
        view.setOnClickListener(v -> { });
        view.setClipToPadding(false);

        loadQuote(view, DEFAULT_QUOTE, true);

        assertTrue(view.hasOnClickListeners());
        assertTrue(view.isClickable());
        assertFalse(view.getClipToPadding());
    }

    @Test
    public void viewWithoutAProviderKeepsTheFactoryLayout() {
        SeelWFPView withSpy = new SeelWFPView(context);
        SpyWidgetProvider spy = new SpyWidgetProvider();
        withSpy.setLayoutProvider(spy);

        SeelWFPView plain = new SeelWFPView(context);

        assertFalse(spy.isShownIn(plain));
        assertNotSame(plain.getChildAt(0), spy.marker);
        assertTrue(plain.getChildCount() > 0);
    }

    @Test
    public void infoActivityUsesTheCustomProvider() throws Exception {
        SeelWFPView view = new SeelWFPView(context);
        SpyWidgetProvider widgetSpy = new SpyWidgetProvider();
        SpyInfoProvider infoSpy = new SpyInfoProvider();
        view.setLayoutProvider(widgetSpy);
        view.setInfoLayoutProvider(infoSpy);
        loadQuote(view, DEFAULT_QUOTE, true);

        Intent intent = tapInfoAndCaptureIntent(widgetSpy);
        Robolectric.buildActivity(SeelWFPInfoActivity.class, intent).create().start().resume();

        assertEquals(1, infoSpy.builds.get());
    }

    @Test
    public void optInTappedAfterRecreateStillReachesTheViewCallback() throws Exception {
        SeelWFPView view = new SeelWFPView(context);
        SpyWidgetProvider widgetSpy = new SpyWidgetProvider();
        SpyInfoProvider infoSpy = new SpyInfoProvider();
        view.setLayoutProvider(widgetSpy);
        view.setInfoLayoutProvider(infoSpy);
        List<Boolean> opted = new ArrayList<>();
        view.setOptedInCallback((optedIn, quote) -> opted.add(optedIn));
        loadQuote(view, DEFAULT_QUOTE, true);
        opted.clear();

        Intent intent = tapInfoAndCaptureIntent(widgetSpy);
        ActivityController<SeelWFPInfoActivity> controller =
                Robolectric.buildActivity(SeelWFPInfoActivity.class, intent).create().start().resume();
        controller.recreate();

        assertEquals("the recreated activity must rebuild from the kept provider", 2, infoSpy.builds.get());
        infoSpy.optIn.performClick();

        assertFalse(opted.isEmpty());
        assertTrue(opted.get(opted.size() - 1));
    }

    @Test
    public void finishingTheInfoActivityClearsTheProviderAndCallbacks() throws Exception {
        SeelWFPView view = new SeelWFPView(context);
        SpyWidgetProvider widgetSpy = new SpyWidgetProvider();
        SpyInfoProvider infoSpy = new SpyInfoProvider();
        view.setLayoutProvider(widgetSpy);
        view.setInfoLayoutProvider(infoSpy);
        List<Boolean> opted = new ArrayList<>();
        view.setOptedInCallback((optedIn, quote) -> opted.add(optedIn));
        loadQuote(view, DEFAULT_QUOTE, true);
        Intent intent = tapInfoAndCaptureIntent(widgetSpy);

        ActivityController<SeelWFPInfoActivity> controller =
                Robolectric.buildActivity(SeelWFPInfoActivity.class, intent).create().start().resume();
        WFPInfoLayoutActions firstActions = infoSpy.actions;
        controller.get().finish();
        controller.pause().stop().destroy();
        opted.clear();

        firstActions.getOnOptIn().run();
        assertTrue("callbacks must be cleared once the screen is finished", opted.isEmpty());

        Robolectric.buildActivity(SeelWFPInfoActivity.class, intent).create();
        assertEquals("the provider must be cleared once the screen is finished", 1, infoSpy.builds.get());
    }

    @Test
    public void infoProviderOfOneViewDoesNotLeakIntoAnotherViewsInfoScreen() throws Exception {
        SeelWFPView first = new SeelWFPView(context);
        SpyWidgetProvider firstWidget = new SpyWidgetProvider();
        SpyInfoProvider infoSpy = new SpyInfoProvider();
        first.setLayoutProvider(firstWidget);
        first.setInfoLayoutProvider(infoSpy);
        loadQuote(first, DEFAULT_QUOTE, true);
        tapInfoAndCaptureIntent(firstWidget);

        SeelWFPView second = new SeelWFPView(context);
        SpyWidgetProvider secondWidget = new SpyWidgetProvider();
        second.setLayoutProvider(secondWidget);
        loadQuote(second, DEFAULT_QUOTE, true);
        Intent intent = tapInfoAndCaptureIntent(secondWidget);
        Robolectric.buildActivity(SeelWFPInfoActivity.class, intent).create();

        assertEquals("the second view has no info provider, so the spy must not build", 0, infoSpy.builds.get());
    }
}
