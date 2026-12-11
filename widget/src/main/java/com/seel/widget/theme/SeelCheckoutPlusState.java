package com.seel.widget.theme;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Experimental: what the host knows about the cart and quote; the button labels are derived from it.
 */
public final class SeelCheckoutPlusState {

    private final double subtotal;
    @NonNull private final String currency;
    @Nullable private final Double quotePrice;
    private final boolean loading;
    @Nullable private final String productName;
    private final boolean optedIn;
    private final boolean eligible;
    @Nullable private final String ineligibleReason;

    private SeelCheckoutPlusState(Builder b) {
        subtotal = b.subtotal;
        currency = b.currency;
        quotePrice = b.quotePrice;
        loading = b.loading;
        productName = b.productName;
        optedIn = b.optedIn;
        eligible = b.eligible;
        ineligibleReason = b.ineligibleReason;
    }

    public double getSubtotal() {
        return subtotal;
    }

    @NonNull
    public String getCurrency() {
        return currency;
    }

    @Nullable
    public Double getQuotePrice() {
        return quotePrice;
    }

    public boolean isLoading() {
        return loading;
    }

    @Nullable
    public String getProductName() {
        return productName;
    }

    public boolean isOptedIn() {
        return optedIn;
    }

    public boolean isEligible() {
        return eligible;
    }

    @Nullable
    public String getIneligibleReason() {
        return ineligibleReason;
    }

    @NonNull
    public Builder toBuilder() {
        return new Builder(this);
    }

    /** Experimental: mutable builder; eligible by default, no quote, not loading. */
    public static final class Builder {
        private double subtotal;
        @NonNull private String currency = "USD";
        @Nullable private Double quotePrice;
        private boolean loading;
        @Nullable private String productName;
        private boolean optedIn;
        private boolean eligible = true;
        @Nullable private String ineligibleReason;

        public Builder() {
        }

        private Builder(SeelCheckoutPlusState s) {
            subtotal = s.subtotal;
            currency = s.currency;
            quotePrice = s.quotePrice;
            loading = s.loading;
            productName = s.productName;
            optedIn = s.optedIn;
            eligible = s.eligible;
            ineligibleReason = s.ineligibleReason;
        }

        @NonNull
        public Builder setSubtotal(double value) {
            subtotal = value;
            return this;
        }

        @NonNull
        public Builder setCurrency(@NonNull String value) {
            currency = value;
            return this;
        }

        @NonNull
        public Builder setQuotePrice(@Nullable Double value) {
            quotePrice = value;
            return this;
        }

        @NonNull
        public Builder setLoading(boolean value) {
            loading = value;
            return this;
        }

        @NonNull
        public Builder setProductName(@Nullable String value) {
            productName = value;
            return this;
        }

        @NonNull
        public Builder setOptedIn(boolean value) {
            optedIn = value;
            return this;
        }

        @NonNull
        public Builder setEligible(boolean value) {
            eligible = value;
            return this;
        }

        @NonNull
        public Builder setIneligibleReason(@Nullable String value) {
            ineligibleReason = value;
            return this;
        }

        @NonNull
        public SeelCheckoutPlusState build() {
            return new SeelCheckoutPlusState(this);
        }
    }
}
