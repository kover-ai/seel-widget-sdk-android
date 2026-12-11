package com.seel.widget.theme;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.seel.widget.core.FormatMoney;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Experimental; public only so the view in com.seel.widget.ui can call it. */
public final class SeelCheckoutPlusLabels {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([A-Za-z]+)\\}");

    public static final class Resolved {
        public final boolean primaryVisible;
        public final boolean primaryEnabled;
        public final boolean primaryLoading;
        @NonNull public final String primaryTitle;
        @Nullable public final String primarySubtitle;
        @NonNull public final String secondaryTitle;

        Resolved(boolean visible, boolean enabled, boolean loading, @NonNull String title,
                 @Nullable String subtitle, @NonNull String secondary) {
            primaryVisible = visible;
            primaryEnabled = enabled;
            primaryLoading = loading;
            primaryTitle = title;
            primarySubtitle = subtitle;
            secondaryTitle = secondary;
        }
    }

    @NonNull
    public static Resolved resolve(@NonNull SeelCheckoutPlusState state, @NonNull SeelCheckoutPlusCopy copy) {
        String secondary = fill(copy.getSecondaryTitle(), state, copy);
        String disabledOrPrimary = copy.getDisabledTitle() != null
                ? copy.getDisabledTitle() : copy.getPrimaryTitle();

        if (state.isLoading()) {
            return new Resolved(true, false, true, fill(disabledOrPrimary, state, copy), null, secondary);
        }
        if (!isFinite(state.getQuotePrice())) {
            return new Resolved(false, false, false, "", null, secondary);
        }
        if (!state.isEligible()) {
            String subtitle = state.getIneligibleReason() != null
                    ? state.getIneligibleReason() : copy.getPrimarySubtitle();
            return new Resolved(true, false, false, fill(disabledOrPrimary, state, copy),
                    subtitle == null ? null : fill(subtitle, state, copy), secondary);
        }
        String subtitle = copy.getPrimarySubtitle();
        return new Resolved(true, true, false, fill(copy.getPrimaryTitle(), state, copy),
                subtitle == null ? null : fill(subtitle, state, copy), secondary);
    }

    // A host NaN or Infinity is treated like a missing amount; BigDecimal.valueOf would throw on it.
    private static boolean isFinite(@Nullable Double value) {
        return value != null && !value.isNaN() && !value.isInfinite();
    }

    // valueOf goes through Double.toString, so 2.675 stays 2.675 instead of its binary expansion.
    private static BigDecimal round2(double value) {
        return BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP);
    }

    private static String money(BigDecimal amount, String currency) {
        // Labels read "$213.85", not the widget's "$213.85 USD".
        FormatMoney.Options options = new FormatMoney.Options();
        options.showCurrency = false;
        return FormatMoney.formatMoney(amount.doubleValue(), currency, options);
    }

    private static String fill(String template, SeelCheckoutPlusState state, SeelCheckoutPlusCopy copy) {
        String currency = state.getCurrency();
        double subtotal = state.getSubtotal();
        boolean subtotalOk = isFinite(subtotal);
        Double quote = isFinite(state.getQuotePrice()) ? state.getQuotePrice() : null;

        String subtotalText = subtotalOk ? money(round2(subtotal), currency) : null;
        String priceText = quote == null ? null : money(round2(quote), currency);
        String totalText = quote == null || !subtotalOk ? null
                : money(BigDecimal.valueOf(subtotal).add(BigDecimal.valueOf(quote))
                        .setScale(2, RoundingMode.HALF_UP), currency);
        String name = state.getProductName();
        String nameText = name == null || name.isEmpty() ? copy.getDefaultProductName() : name;

        // One pass so a product name containing "{price}" is never re-expanded.
        Matcher m = PLACEHOLDER.matcher(template);
        StringBuffer out = new StringBuffer();
        while (m.find()) {
            String replacement;
            switch (m.group(1)) {
                case "subtotal": replacement = subtotalText == null ? "" : subtotalText; break;
                case "price": replacement = priceText == null ? "" : priceText; break;
                case "total": replacement = totalText == null ? "" : totalText; break;
                case "name": replacement = nameText; break;
                default: replacement = m.group();
            }
            m.appendReplacement(out, Matcher.quoteReplacement(replacement));
        }
        m.appendTail(out);

        // Only ' ' is collapsed and stripped, matching iOS so both SDKs print identical strings.
        return out.toString().replaceAll(" {2,}", " ").replaceAll("\\A | \\z", "");
    }

    private SeelCheckoutPlusLabels() {}
}
