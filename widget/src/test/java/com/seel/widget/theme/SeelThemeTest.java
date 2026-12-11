package com.seel.widget.theme;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.graphics.Color;
import android.graphics.Typeface;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34)
public class SeelThemeTest {

    private static double channel(int c) {
        double v = c / 255.0;
        return v <= 0.03928 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    private static double luminance(int color) {
        return 0.2126 * channel(Color.red(color))
                + 0.7152 * channel(Color.green(color))
                + 0.0722 * channel(Color.blue(color));
    }

    private static double contrast(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    private static void assertAccessible(String pair, int fg, int bg) {
        double ratio = contrast(fg, bg);
        assertTrue(pair + " contrast " + ratio, ratio >= 4.5);
    }

    @Test
    public void defaultColoursMatchTheContract() {
        SeelTheme t = SeelTheme.defaultTheme();
        assertEquals(0xFF635BFF, t.getAccent());
        assertEquals(0xFF000000, t.getPrimaryButtonBackground());
        assertEquals(0xFFFFFFFF, t.getPrimaryButtonText());
        assertEquals(0xFFFFFFFF, t.getSecondaryButtonBackground());
        assertEquals(0xFF000000, t.getSecondaryButtonText());
        assertEquals(0xFF000000, t.getSecondaryButtonBorder());
        assertEquals(0xFF6B6B6B, t.getDisabledButtonBackground());
        assertEquals(0xFFFFFFFF, t.getDisabledButtonText());
        assertEquals(0xFF000000, t.getTextPrimary());
        assertEquals(0xFF5C5F62, t.getTextSecondary());
        assertEquals(0xFFFFFFFF, t.getCardBackground());
        assertEquals(0xFFF4F3FF, t.getCardHeaderBackground());
        assertEquals(0xFFE0E4FF, t.getCardBorder());
        assertEquals(0xFF4B44C9, t.getLink());
    }

    @Test
    public void defaultFontsAndRadiiMatchTheContract() {
        SeelTheme t = SeelTheme.defaultTheme();
        assertSame(Typeface.DEFAULT_BOLD, t.getTitleTypeface());
        assertEquals(12f, t.getTitleTextSizeSp(), 0f);
        assertSame(Typeface.DEFAULT, t.getBodyTypeface());
        assertEquals(14f, t.getBodyTextSizeSp(), 0f);
        assertSame(Typeface.DEFAULT, t.getCaptionTypeface());
        assertEquals(12f, t.getCaptionTextSizeSp(), 0f);
        assertNotNull(t.getButtonTitleTypeface());
        assertNotSame(Typeface.DEFAULT, t.getButtonTitleTypeface());
        assertNotSame(Typeface.DEFAULT_BOLD, t.getButtonTitleTypeface());
        assertEquals(14f, t.getButtonTitleTextSizeSp(), 0f);
        assertSame(Typeface.DEFAULT, t.getButtonSubtitleTypeface());
        assertEquals(12f, t.getButtonSubtitleTextSizeSp(), 0f);
        assertEquals(4f, t.getButtonCornerRadiusDp(), 0f);
        assertEquals(8f, t.getCardCornerRadiusDp(), 0f);
    }

    @Test
    public void everyDefaultTextPairMeetsWcagAa() {
        SeelTheme t = SeelTheme.defaultTheme();
        assertAccessible("primaryButtonText/primaryButtonBackground", t.getPrimaryButtonText(), t.getPrimaryButtonBackground());
        assertAccessible("disabledButtonText/disabledButtonBackground", t.getDisabledButtonText(), t.getDisabledButtonBackground());
        assertAccessible("secondaryButtonText/secondaryButtonBackground", t.getSecondaryButtonText(), t.getSecondaryButtonBackground());
        assertAccessible("textPrimary/cardBackground", t.getTextPrimary(), t.getCardBackground());
        assertAccessible("textSecondary/cardBackground", t.getTextSecondary(), t.getCardBackground());
        assertAccessible("link/cardBackground", t.getLink(), t.getCardBackground());
    }

    @Test
    public void contrastHelperAnchors() {
        assertEquals(1.0, contrast(Color.WHITE, Color.WHITE), 1e-9);
        assertEquals(21.0, contrast(Color.BLACK, Color.WHITE), 1e-9);
    }

    @Test
    public void builderCopyLeavesTheSourceThemeUnchanged() {
        SeelTheme base = SeelTheme.defaultTheme();
        SeelTheme branded = base.toBuilder()
                .setAccent(Color.RED)
                .setCardCornerRadiusDp(16f)
                .setTitleTextSizeSp(20f)
                .setCheckoutPlusCopy(new SeelCheckoutPlusCopy.Builder().setPrimaryTitle("GO").build())
                .build();

        assertEquals(Color.RED, branded.getAccent());
        assertEquals(16f, branded.getCardCornerRadiusDp(), 0f);
        assertEquals(20f, branded.getTitleTextSizeSp(), 0f);
        assertEquals(0xFF635BFF, base.getAccent());
        assertEquals(8f, base.getCardCornerRadiusDp(), 0f);
        assertEquals(12f, base.getTitleTextSizeSp(), 0f);
        assertEquals(0xFF635BFF, SeelTheme.defaultTheme().getAccent());
        assertEquals(0xFF4B44C9, branded.getLink());
        assertEquals("GO", branded.getCheckoutPlusCopy().getPrimaryTitle());
        assertEquals("Checkout + {price} {name}", base.getCheckoutPlusCopy().getPrimaryTitle());
        assertEquals("GO", branded.toBuilder().build().getCheckoutPlusCopy().getPrimaryTitle());
    }
}
