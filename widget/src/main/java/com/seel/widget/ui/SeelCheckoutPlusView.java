package com.seel.widget.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.seel.widget.theme.SeelCheckoutPlusLabels;
import com.seel.widget.theme.SeelCheckoutPlusState;
import com.seel.widget.theme.SeelTheme;

/** Experimental two-button Checkout+ / Checkout view; it reflects the host's state and never changes it. */
public class SeelCheckoutPlusView extends LinearLayout {

    private static final int MIN_HEIGHT_DP = 48;
    private static final int GAP_DP = 8;
    private static final int SPINNER_DP = 16;

    private final LinearLayout primary;
    private final TextView primaryTitle;
    private final TextView primarySubtitle;
    private final ProgressBar progress;
    private final LinearLayout secondary;
    private final TextView secondaryTitle;

    @NonNull private SeelTheme theme = SeelTheme.defaultTheme();
    @NonNull private SeelCheckoutPlusState state = new SeelCheckoutPlusState.Builder().build();
    @Nullable private SeelCheckoutPlusLabels.Resolved resolved;
    @Nullable private Runnable onCheckoutPlus;
    @Nullable private Runnable onCheckout;

    public SeelCheckoutPlusView(Context context) {
        this(context, null);
    }

    public SeelCheckoutPlusView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setOrientation(VERTICAL);

        primaryTitle = label();
        primarySubtitle = label();
        progress = new ProgressBar(context);
        progress.setIndeterminate(true);
        LinearLayout titleRow = new LinearLayout(context);
        titleRow.setOrientation(HORIZONTAL);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        LayoutParams spinnerParams = new LayoutParams(dp(SPINNER_DP), dp(SPINNER_DP));
        spinnerParams.setMarginEnd(dp(GAP_DP));
        titleRow.addView(progress, spinnerParams);
        titleRow.addView(primaryTitle, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        primary = button(titleRow, primarySubtitle);
        secondaryTitle = label();
        secondary = button(secondaryTitle);

        LayoutParams gap = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        gap.topMargin = dp(GAP_DP);
        addView(primary, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        addView(secondary, gap);

        primary.setOnClickListener(v -> {
            SeelCheckoutPlusLabels.Resolved r = resolved;
            Runnable l = onCheckoutPlus;
            // performClick runs the listener even on a disabled view, so the state is the gate.
            if (r != null && r.primaryVisible && r.primaryEnabled && l != null) l.run();
        });
        secondary.setOnClickListener(v -> {
            Runnable l = onCheckout;
            if (l != null) l.run();
        });
        render();
    }

    public void setTheme(@NonNull SeelTheme theme) {
        this.theme = theme;
        render();
    }

    public void setState(@NonNull SeelCheckoutPlusState state) {
        this.state = state;
        render();
    }

    public void setOnCheckoutPlusClickListener(@Nullable Runnable listener) {
        onCheckoutPlus = listener;
    }

    public void setOnCheckoutClickListener(@Nullable Runnable listener) {
        onCheckout = listener;
    }

    private void render() {
        SeelCheckoutPlusLabels.Resolved r = SeelCheckoutPlusLabels.resolve(state, theme.getCheckoutPlusCopy());
        resolved = r;
        float radius = dp(theme.getButtonCornerRadiusDp());

        primary.setVisibility(r.primaryVisible ? VISIBLE : GONE);
        // The gap belongs between the two buttons; with Checkout+ gone it would pad the top of Checkout.
        LayoutParams secondaryParams = (LayoutParams) secondary.getLayoutParams();
        int gap = r.primaryVisible ? dp(GAP_DP) : 0;
        if (secondaryParams.topMargin != gap) {
            secondaryParams.topMargin = gap;
            secondary.requestLayout();
        }
        primary.setEnabled(r.primaryEnabled);
        primary.setSelected(state.isOptedIn());
        int primaryBg = r.primaryEnabled
                ? theme.getPrimaryButtonBackground() : theme.getDisabledButtonBackground();
        int primaryFg = r.primaryEnabled
                ? theme.getPrimaryButtonText() : theme.getDisabledButtonText();
        primary.setBackground(shape(primaryBg, radius, 0, 0));
        style(primaryTitle, r.primaryTitle, primaryFg, theme.getButtonTitleTypeface(), theme.getButtonTitleTextSizeSp());
        style(primarySubtitle, r.primarySubtitle, primaryFg,
                theme.getButtonSubtitleTypeface(), theme.getButtonSubtitleTextSizeSp());
        progress.setIndeterminateTintList(ColorStateList.valueOf(primaryFg));
        progress.setVisibility(r.primaryLoading ? VISIBLE : GONE);

        String description = r.primarySubtitle == null || r.primarySubtitle.isEmpty()
                ? r.primaryTitle : r.primaryTitle + ", " + r.primarySubtitle;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            String loading = state.isOptedIn() ? "Loading, selected" : "Loading";
            primary.setStateDescription(r.primaryLoading ? loading : null);
        } else if (r.primaryLoading) {
            description += ", loading";
        }
        primary.setContentDescription(description);

        // With no live Checkout+ beside it (hidden, or disabled and not loading) Checkout becomes the lead action.
        boolean secondaryLeads = !r.primaryVisible || (!r.primaryEnabled && !r.primaryLoading);
        int secondaryBg = secondaryLeads ? theme.getPrimaryButtonBackground() : theme.getSecondaryButtonBackground();
        int secondaryBorder = secondaryLeads ? theme.getPrimaryButtonBackground() : theme.getSecondaryButtonBorder();
        int secondaryFg = secondaryLeads ? theme.getPrimaryButtonText() : theme.getSecondaryButtonText();
        secondary.setBackground(shape(secondaryBg, radius, dp(1), secondaryBorder));
        style(secondaryTitle, r.secondaryTitle, secondaryFg,
                theme.getButtonTitleTypeface(), theme.getButtonTitleTextSizeSp());
        secondary.setContentDescription(r.secondaryTitle);
    }

    private void style(TextView view, @Nullable String text, int color, android.graphics.Typeface face, float sp) {
        boolean show = text != null && !text.isEmpty();
        view.setVisibility(show ? VISIBLE : GONE);
        view.setText(text);
        view.setTextColor(color);
        view.setTypeface(face);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
    }

    private TextView label() {
        TextView t = new TextView(getContext());
        t.setGravity(Gravity.CENTER);
        // The button container owns the description; the children would read twice.
        t.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        return t;
    }

    private LinearLayout button(View... children) {
        LinearLayout b = new LinearLayout(getContext()) {
            // TalkBack announces a clickable LinearLayout as a plain view without this role.
            @Override
            public CharSequence getAccessibilityClassName() {
                return Button.class.getName();
            }

            @Override
            public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(info);
                info.setClassName(Button.class.getName());
            }
        };
        b.setOrientation(VERTICAL);
        b.setGravity(Gravity.CENTER);
        b.setClickable(true);
        b.setFocusable(true);
        b.setMinimumHeight(dp(MIN_HEIGHT_DP));
        int pad = dp(8);
        b.setPadding(dp(16), pad, dp(16), pad);
        for (View c : children) {
            b.addView(c, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        }
        return b;
    }

    private static GradientDrawable shape(int fill, float radiusPx, int strokePx, int stroke) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(radiusPx);
        if (strokePx > 0) d.setStroke(strokePx, stroke);
        return d;
    }

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }
}
