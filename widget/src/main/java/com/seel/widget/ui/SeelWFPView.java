package com.seel.widget.ui;

import static android.content.Context.MODE_PRIVATE;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.content.SharedPreferences;
import android.util.AttributeSet;
import android.widget.LinearLayout;

import com.seel.widget.SeelWidgetSDK;
import com.seel.widget.core.Constants;
import com.seel.widget.core.SeelEnvironment;
import com.seel.widget.models.QuotesRequest;
import com.seel.widget.models.QuotesResponse;
import com.seel.widget.models.UserConfigRequest;
import com.seel.widget.network.SeelApiClient;
import com.seel.widget.network.SeelApiClient.SeelApiCallback;
import com.seel.widget.network.NetworkError;
import androidx.annotation.Nullable;

import com.seel.widget.ui.layout.ToggleStyle;
import com.seel.widget.ui.layout.WFPInfoLayoutProvider;
import com.seel.widget.ui.layout.WFPWidgetLayoutActions;
import com.seel.widget.ui.layout.WFPWidgetLayoutData;
import com.seel.widget.ui.layout.WFPWidgetLayoutFactory;
import com.seel.widget.ui.layout.WFPWidgetLayoutProvider;

/**
 * Seel Worry-Free Purchase Main View.
 * Uses layout providers to support different brand-specific UI layouts.
 */
public class SeelWFPView extends LinearLayout {

    public interface WFPOptedInCallback {
        void onOptedIn(boolean optedIn, QuotesResponse quote);
    }

    /**
     * Opted Valid Time in seconds.
     * <=0: Never Expired.
     * Default is 365 days.
     */
    public static int optedValidTime = 365 * 24 * 3600;

    /**
     * Toggle style: SWITCH_STYLE (default) or CHECKBOX_STYLE
     */
    public static ToggleStyle toggleStyle = ToggleStyle.SWITCH_STYLE;

    /**
     * Background color for normal (unchecked) state.
     * null means the layout provider uses its own default.
     */
    private Integer normalBackgroundColor = null;

    /**
     * Background color for selected (opted-in) state.
     * null means the layout provider uses its own default.
     */
    private Integer selectedBackgroundColor = null;

    /**
     * Background color for disabled (rejected) state.
     * null means the layout provider uses its own default.
     */
    private Integer disabledBackgroundColor = null;

    /**
     * Whether to show the disclaimer text below the widget.
     * null means use the layout provider's default (e.g. false for EBTH, true for others).
     */
    private Boolean showDisclaimer = null;

    /**
     * Corner radius in pixels. 0 means no rounding.
     */
    private float cornerRadius = 0f;

    private WFPOptedInCallback optedInCallback;
    private QuotesResponse quoteResponse;
    private boolean loading = false;
    private boolean toggleIsOn = true;
    private WFPWidgetLayoutProvider layoutProvider;
    private WFPWidgetLayoutProvider customLayoutProvider;
    private WFPInfoLayoutProvider customInfoLayoutProvider;
    private int latestRequestToken = 0;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    public SeelWFPView(Context context) {
        super(context);
        init();
    }

    public SeelWFPView(Context context, AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    public SeelWFPView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init();
    }

    private void init() {
        setOrientation(VERTICAL);
        buildDefaultLayout();
    }

    private void buildDefaultLayout() {
        rebuildLayout(null, false);
    }

    /**
     * Tear down existing layout and rebuild with the correct provider for the given brandType.
     */
    private void rebuildLayout(String brandType, boolean resetContainer) {
        installLayoutProvider(WFPWidgetLayoutFactory.provider(brandType), resetContainer);
    }

    // Only a swap to or from a custom provider resets: built-in swaps (the first quote's type, default to EBTH)
    // must keep a click listener or clipToPadding the host set on this view, as released versions did.
    private void installLayoutProvider(WFPWidgetLayoutProvider provider, boolean resetContainer) {
        removeAllViews();
        if (resetContainer) resetContainer();
        layoutProvider = provider;
        layoutProvider.buildLayout(this, new WFPWidgetLayoutActions(
                this::displayInfo,
                this::statusChanged,
                this::showDisabledTooltip
        ));
        refreshLayout();
    }

    // Providers style this view itself (visibility, padding, background, alpha, a click listener), so whatever
    // the previous provider set would otherwise carry over into the next one.
    private void resetContainer() {
        setVisibility(VISIBLE);
        setPadding(0, 0, 0, 0);
        setBackground(null);
        setAlpha(1f);
        setClipToPadding(true);
        // setOnClickListener marks the view clickable even for null, so clickable is cleared after it.
        setOnClickListener(null);
        setClickable(false);
    }

    private void refreshLayout() {
        if (layoutProvider != null) {
            boolean effectiveShowDisclaimer = showDisclaimer != null
                    ? showDisclaimer : layoutProvider.defaults().showDisclaimer;
            layoutProvider.updateLayout(this, new WFPWidgetLayoutData(
                    quoteResponse, loading, toggleStyle, toggleIsOn,
                    normalBackgroundColor, selectedBackgroundColor,
                    disabledBackgroundColor, effectiveShowDisclaimer
            ));
            applyBackground();
        }
    }

    /**
     * Applies background color (with optional corner radius) AFTER the layout provider
     * has called setBackgroundColor(). This ensures cornerRadius is never lost.
     */
    private void applyBackground() {
        if (cornerRadius <= 0) {
            setClipToOutline(false);
            return;
        }
        int color;
        if (getBackground() instanceof android.graphics.drawable.ColorDrawable) {
            color = ((android.graphics.drawable.ColorDrawable) getBackground()).getColor();
        } else {
            color = 0x00000000;
        }
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(cornerRadius);
        setBackground(bg);
        setClipToOutline(true);
    }

    private void sdkDebugLog(String message) {
        if (SeelWidgetSDK.getInstance().getEnvironment() == SeelEnvironment.PRODUCTION) return;
        android.util.Log.d("SeelWidgetSDK", message);
    }

    // MARK: - Public API

    /**
     * Set data and get quote
     */
    public void setup(QuotesRequest quote, SeelApiClient.SeelApiCallback<QuotesResponse> callback) {
        createQuote(quote, true, callback);
    }

    /**
     * Update component when cart info changes
     */
    public void updateWidgetWhenChanged(QuotesRequest quote, SeelApiClient.SeelApiCallback<QuotesResponse> callback) {
        createQuote(quote, false, callback);
    }

    /**
     * Update toggle UI state immediately.
     */
    public void setToggleState(boolean isOn) {
        toggleIsOn = isOn;
        refreshLayout();
    }

    /**
     * Experimental: replaces the built-in widget layout. The same instance is ignored so a
     * Compose host can pass it on every recomposition.
     */
    public void setLayoutProvider(@Nullable WFPWidgetLayoutProvider provider) {
        if (provider == customLayoutProvider) return;
        customLayoutProvider = provider;
        if (provider != null) {
            installLayoutProvider(provider, true);
        } else {
            rebuildLayout(quoteResponse != null ? quoteResponse.getType() : null, true);
        }
    }

    /**
     * Replaces the built-in info screen layout with the host's own (experimental).
     * Takes effect the next time the info screen opens.
     */
    public void setInfoLayoutProvider(@Nullable WFPInfoLayoutProvider provider) {
        this.customInfoLayoutProvider = provider;
    }

    public void setOptedInCallback(WFPOptedInCallback callback) {
        this.optedInCallback = callback;
    }

    public void setNormalBackgroundColor(int color) {
        this.normalBackgroundColor = color;
        refreshLayout();
    }

    public void setSelectedBackgroundColor(int color) {
        this.selectedBackgroundColor = color;
        refreshLayout();
    }

    public void setDisabledBackgroundColor(int color) {
        this.disabledBackgroundColor = color;
        refreshLayout();
    }

    public void setShowDisclaimer(boolean show) {
        this.showDisclaimer = show;
        refreshLayout();
    }

    /**
     * Set corner radius in pixels.
     */
    public void setCornerRadius(float radiusPx) {
        this.cornerRadius = radiusPx;
        refreshLayout();
    }

    // MARK: - Actions & Business Logic

    private void displayInfo() {
        if (quoteResponse == null) return;

        Context ctx = getContext();
        android.content.Intent intent = new android.content.Intent(ctx, SeelWFPInfoActivity.class);
        intent.putExtra("quote_response", quoteResponse);
        intent.putExtra("brand_type", quoteResponse.getType());

        if (!(ctx instanceof android.app.Activity)) {
            intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK);
        }

        // Always written, even when null, so another view's provider cannot leak into this info screen.
        SeelWFPInfoActivity.setStaticInfoLayoutProvider(customInfoLayoutProvider);
        SeelWFPInfoActivity.setStaticCallbacks(
                () -> {
                    updateLocalOptedIn(true);
                    turnOn(true);
                },
                () -> {
                    updateLocalOptedIn(false);
                    turnOn(false);
                    postOptOutUserConfig();
                },
                () -> {
                    if (quoteResponse.getExtraInfo() != null && quoteResponse.getExtraInfo().getPrivacyPolicyURL() != null) {
                        SeelWebViewController.show(ctx, quoteResponse.getExtraInfo().getPrivacyPolicyURL());
                    }
                },
                () -> {
                    if (quoteResponse.getExtraInfo() != null && quoteResponse.getExtraInfo().getTermsURL() != null) {
                        SeelWebViewController.show(ctx, quoteResponse.getExtraInfo().getTermsURL());
                    }
                }
        );

        ctx.startActivity(intent);
    }

    private void showDisabledTooltip() {
        SeelTooltipView.show(getContext(), this, quoteResponse);
    }

    private void statusChanged(boolean isOn) {
        toggleIsOn = isOn;
        updateLocalOptedIn(isOn);
        optedChanged(isOn);
        refreshLayout();

        if (!isOn) {
            postOptOutUserConfig();
        }
    }

    /**
     * POST /v1/ecommerce/user-configs/{user_id} when the user opts out.
     * Only enabled for EBTH platform (type == "ebth-wfp").
     * Requires both merchant_id and customer.customer_id from the latest quote response.
     */
    private void postOptOutUserConfig() {
        if (quoteResponse == null || !"ebth-wfp".equals(quoteResponse.getType())) return;

        String merchantID = quoteResponse.getMerchantID();
        QuotesResponse.Customer customer = quoteResponse.getCustomer();
        String userID = customer != null ? customer.getCustomerID() : null;

        if (merchantID == null || merchantID.isEmpty() || userID == null || userID.isEmpty()) {
            sdkDebugLog("postOptOutUserConfig skipped => missing merchant_id or customer_id");
            return;
        }

        sdkDebugLog("postOptOutUserConfig => merchant_id: " + merchantID + ", user_id: " + userID);
        SeelApiClient.getInstance(getContext())
                .postUserConfig(userID, new UserConfigRequest(merchantID, true));
    }

    private void createQuote(QuotesRequest quote, boolean isSetup, SeelApiClient.SeelApiCallback<QuotesResponse> callback) {
        latestRequestToken++;
        final int requestToken = latestRequestToken;
        loading = true;
        refreshLayout();

        SeelApiClient.getInstance(getContext()).getQuotes(quote, new SeelApiCallback<>() {
            @Override
            public void onSuccess(QuotesResponse response) {
                mainHandler.post(() -> {
                    if (requestToken != latestRequestToken) {
                        sdkDebugLog("ignore stale quote response => token: " + requestToken + ", latest: " + latestRequestToken);
                        if (callback != null) callback.onSuccess(response);
                        return;
                    }

                    loading = false;
                    if (callback != null) callback.onSuccess(response);

                    sdkDebugLog("quote response => type: " + response.getType()
                            + ", status: " + response.getStatus()
                            + ", is_default_on: " + response.getIsDefaultOn());

                    String previousType = quoteResponse != null ? quoteResponse.getType() : null;
                    quoteResponse = response;

                    if (customLayoutProvider == null
                            && !java.util.Objects.equals(response.getType(), previousType)) {
                        rebuildLayout(response.getType(), false);
                    } else {
                        refreshLayout();
                    }

                    sdkDebugLog("ignore is_default_on for UI => server: " + response.getIsDefaultOn() + ", current toggle: " + toggleIsOn);
                    optedChanged(toggleIsOn);
                });
            }

            @Override
            public void onError(NetworkError error, String message) {
                mainHandler.post(() -> {
                    if (requestToken != latestRequestToken) {
                        if (callback != null) callback.onError(error, message);
                        return;
                    }

                    loading = false;
                    sdkDebugLog("quote request failed => " + message);
                    quoteResponse = null;
                    refreshLayout();
                    optedChanged(false);
                    if (callback != null) callback.onError(error, message);
                });
            }
        });
    }

    boolean turnOn(boolean on) {
        boolean isTargetOn = optedChanged(on);
        toggleIsOn = isTargetOn;
        refreshLayout();
        return isTargetOn;
    }

    private boolean canOptedIn() {
        return !loading && quoteResponse != null && !quoteResponse.isRejected();
    }

    private boolean optedChanged(boolean opted) {
        boolean isTargetOn = opted;
        if (!canOptedIn()) {
            isTargetOn = false;
        }
        if (optedInCallback != null) {
            optedInCallback.onOptedIn(isTargetOn, quoteResponse);
        }
        return isTargetOn;
    }

    // MARK: - Local Opted State Persistence

    public static void cleanLocalOpted(Context context) {
        SharedPreferences sharedPreferences = context.getSharedPreferences(Constants.SEEL_SHARED_PREFERENCES_NAME, MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.remove(Constants.OPTED_VALUE_KEY);
        editor.remove(Constants.OPTED_OPERATION_TIME_KEY);
        editor.apply();
    }

    private void updateLocalOptedIn(Boolean optedIn) {
        SharedPreferences sharedPreferences = getContext().getSharedPreferences(Constants.SEEL_SHARED_PREFERENCES_NAME, MODE_PRIVATE);
        SharedPreferences.Editor editor = sharedPreferences.edit();
        editor.putString(Constants.CART_ID_KEY, quoteResponse != null ? quoteResponse.getCartID() : null);
        editor.putBoolean(Constants.OPTED_VALUE_KEY, optedIn);
        editor.putLong(Constants.OPTED_OPERATION_TIME_KEY, System.currentTimeMillis());
        editor.apply();
    }
}
