package com.seel.widget.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.test.core.app.ApplicationProvider;

import com.seel.widget.theme.SeelCheckoutPlusCopy;
import com.seel.widget.theme.SeelCheckoutPlusState;
import com.seel.widget.theme.SeelTheme;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

import java.util.concurrent.atomic.AtomicInteger;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SeelCheckoutPlusViewTest {

    private Context context;
    private SeelCheckoutPlusView view;
    private final AtomicInteger plus = new AtomicInteger();
    private final AtomicInteger plain = new AtomicInteger();

    @Before
    public void setUp() {
        context = ApplicationProvider.getApplicationContext();
        view = new SeelCheckoutPlusView(context);
        view.setOnCheckoutPlusClickListener(plus::incrementAndGet);
        view.setOnCheckoutClickListener(plain::incrementAndGet);
    }

    private SeelCheckoutPlusState.Builder quoted() {
        return new SeelCheckoutPlusState.Builder().setSubtotal(100).setQuotePrice(2.5);
    }

    private View primary() {
        return view.getChildAt(0);
    }

    private View secondary() {
        return view.getChildAt(1);
    }

    private void layout() {
        float density = context.getResources().getDisplayMetrics().density;
        int width = Math.round(390 * density);
        view.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        view.layout(0, 0, view.getMeasuredWidth(), view.getMeasuredHeight());
    }

    private ProgressBar progress() {
        ViewGroup row = (ViewGroup) ((ViewGroup) primary()).getChildAt(0);
        return (ProgressBar) row.getChildAt(0);
    }

    @Test
    public void noQuoteHidesPrimaryAndCheckoutStillFiresOnce() {
        view.setState(new SeelCheckoutPlusState.Builder().build());
        assertEquals(View.GONE, primary().getVisibility());
        secondary().performClick();
        assertEquals(1, plain.get());
        assertEquals(0, plus.get());
    }

    @Test
    public void ineligibleDisablesPrimaryAndIgnoresClicks() {
        view.setState(quoted().setEligible(false).build());
        assertEquals(View.VISIBLE, primary().getVisibility());
        assertFalse(primary().isEnabled());
        primary().performClick();
        assertEquals(0, plus.get());
        secondary().performClick();
        assertEquals(1, plain.get());
    }

    @Test
    public void eligibleFiresOncePerClick() {
        view.setState(quoted().build());
        assertTrue(primary().isEnabled());
        primary().performClick();
        assertEquals(1, plus.get());
        primary().performClick();
        assertEquals(2, plus.get());
        secondary().performClick();
        assertEquals(1, plain.get());
    }

    @Test
    public void loadingShowsProgressAndIgnoresClicks() {
        view.setState(quoted().setLoading(true).build());
        assertEquals(View.VISIBLE, progress().getVisibility());
        assertFalse(primary().isEnabled());
        primary().performClick();
        assertEquals(0, plus.get());
        secondary().performClick();
        assertEquals(1, plain.get());
        view.setState(quoted().build());
        assertEquals(View.GONE, progress().getVisibility());
    }

    @Test
    public void bothButtonsAreAtLeast48dpTallAt390dpWidth() {
        view.setState(quoted().build());
        layout();
        float min = 48 * context.getResources().getDisplayMetrics().density;
        assertTrue(primary().getHeight() >= min);
        assertTrue(secondary().getHeight() >= min);
    }

    @Test
    public void contentDescriptionJoinsTitleAndSubtitleOnlyWhenSubtitleShows() {
        SeelTheme withSubtitle = SeelTheme.defaultTheme().toBuilder().setCheckoutPlusCopy(
                new SeelCheckoutPlusCopy.Builder().setPrimaryTitle("Checkout+")
                        .setPrimarySubtitle("{subtotal} + {price}").build()).build();
        view.setTheme(withSubtitle);
        view.setState(quoted().build());
        assertEquals("Checkout+, $100.00 + $2.50", primary().getContentDescription().toString());

        view.setTheme(SeelTheme.defaultTheme().toBuilder().setCheckoutPlusCopy(
                new SeelCheckoutPlusCopy.Builder().setPrimaryTitle("Checkout+").build()).build());
        assertEquals("Checkout+", primary().getContentDescription().toString());
    }

    @Test
    public void optedInSelectsPrimary() {
        view.setState(quoted().setOptedIn(true).build());
        assertTrue(primary().isSelected());
        view.setState(quoted().setOptedIn(false).build());
        assertFalse(primary().isSelected());
    }

    @Test
    public void themeChangeRepaintsPrimaryBackground() {
        view.setState(quoted().build());
        view.setTheme(SeelTheme.defaultTheme().toBuilder().setPrimaryButtonBackground(0xFF123456).build());
        GradientDrawable bg = (GradientDrawable) primary().getBackground();
        assertEquals(0xFF123456, bg.getColor().getDefaultColor());
    }

    @Test
    public void loadingPrimaryIsNotTallerThanEnabledPrimary() {
        view.setState(quoted().build());
        layout();
        int enabled = primary().getHeight();
        view.setState(quoted().setLoading(true).build());
        layout();
        assertEquals(enabled, primary().getHeight());
    }

    @Test
    public void loadingUsesDisabledColoursAndTintsSpinnerLikeTheText() {
        // Default primary and disabled text are both white, so distinct colours make the tint check meaningful.
        SeelTheme theme = SeelTheme.defaultTheme().toBuilder()
                .setPrimaryButtonText(0xFF0000AA).setDisabledButtonText(0xFF00AA00).build();
        view.setTheme(theme);
        view.setState(quoted().setLoading(true).build());
        assertEquals(0xFF00AA00, progress().getIndeterminateTintList().getDefaultColor());
        GradientDrawable bg = (GradientDrawable) primary().getBackground();
        assertEquals(theme.getDisabledButtonBackground(), bg.getColor().getDefaultColor());
    }

    @Test
    public void buttonsReportTheButtonClassForAccessibility() {
        assertEquals("android.widget.Button",
                primary().createAccessibilityNodeInfo().getClassName().toString());
        assertEquals("android.widget.Button",
                secondary().createAccessibilityNodeInfo().getClassName().toString());
    }

    @Test
    public void loadingAndOptedInKeepsSelectedInStateDescription() {
        view.setState(quoted().setLoading(true).setOptedIn(true).build());
        assertEquals("Loading, selected", primary().getStateDescription().toString());
    }

    @Test
    public void loadingSetsStateDescription() {
        view.setState(quoted().setLoading(true).build());
        assertEquals("Loading", primary().getStateDescription().toString());
        view.setState(quoted().build());
        assertEquals(null, primary().getStateDescription());
    }

    private static final int PRIMARY_BG = 0xFF111111;
    private static final int PRIMARY_TEXT = 0xFF0000AA;
    private static final int SECONDARY_BG = 0xFFEEEEEE;
    private static final int SECONDARY_TEXT = 0xFF00AA00;

    private void useDistinctButtonColours() {
        view.setTheme(SeelTheme.defaultTheme().toBuilder()
                .setPrimaryButtonBackground(PRIMARY_BG).setPrimaryButtonText(PRIMARY_TEXT)
                .setSecondaryButtonBackground(SECONDARY_BG).setSecondaryButtonText(SECONDARY_TEXT)
                .build());
    }

    private int secondaryFill() {
        return ((GradientDrawable) secondary().getBackground()).getColor().getDefaultColor();
    }

    private int secondaryTextColor() {
        return ((TextView) ((ViewGroup) secondary()).getChildAt(0)).getCurrentTextColor();
    }

    @Test
    public void checkoutLeadsWithPrimaryColoursWhenCheckoutPlusIsHidden() {
        useDistinctButtonColours();
        view.setState(new SeelCheckoutPlusState.Builder().build());
        assertEquals(PRIMARY_BG, secondaryFill());
        assertEquals(PRIMARY_TEXT, secondaryTextColor());
    }

    @Test
    public void checkoutLeadsWithPrimaryColoursWhenCheckoutPlusIsDisabledAndNotLoading() {
        useDistinctButtonColours();
        view.setState(quoted().setEligible(false).build());
        assertEquals(PRIMARY_BG, secondaryFill());
        assertEquals(PRIMARY_TEXT, secondaryTextColor());
    }

    @Test
    public void checkoutKeepsSecondaryColoursWhileLoadingAndWhenCheckoutPlusIsEnabled() {
        useDistinctButtonColours();
        view.setState(quoted().setLoading(true).build());
        assertEquals(SECONDARY_BG, secondaryFill());
        assertEquals(SECONDARY_TEXT, secondaryTextColor());
        view.setState(quoted().build());
        assertEquals(SECONDARY_BG, secondaryFill());
        assertEquals(SECONDARY_TEXT, secondaryTextColor());
    }

    @Test
    public void checkoutColoursResetBothWaysOnRerender() {
        useDistinctButtonColours();
        view.setState(quoted().setEligible(false).build());
        assertEquals(PRIMARY_BG, secondaryFill());
        view.setState(quoted().build());
        assertEquals(SECONDARY_BG, secondaryFill());
        assertEquals(SECONDARY_TEXT, secondaryTextColor());
        view.setState(new SeelCheckoutPlusState.Builder().build());
        assertEquals(PRIMARY_BG, secondaryFill());
    }

    @Test
    public void hiddenCheckoutPlusLeavesNoGapAboveCheckout() {
        view.setState(new SeelCheckoutPlusState.Builder().setSubtotal(100).build());
        layout();

        assertEquals(View.GONE, primary().getVisibility());
        assertEquals(0, secondary().getTop());
        assertEquals(secondary().getHeight(), view.getHeight());
    }

    @Test
    public void theGapComesBackWhenCheckoutPlusShowsAgain() {
        int gap = Math.round(8 * context.getResources().getDisplayMetrics().density);
        view.setState(new SeelCheckoutPlusState.Builder().setSubtotal(100).build());
        layout();

        view.setState(quoted().build());
        layout();

        assertEquals(primary().getBottom() + gap, secondary().getTop());
    }
}
