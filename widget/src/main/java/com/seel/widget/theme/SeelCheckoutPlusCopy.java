package com.seel.widget.theme;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * Experimental: copy templates for the Checkout+ buttons; placeholders are {price} {subtotal} {total} {name}.
 */
public final class SeelCheckoutPlusCopy {

    @NonNull private final String primaryTitle;
    @Nullable private final String primarySubtitle;
    @Nullable private final String disabledTitle;
    @NonNull private final String secondaryTitle;
    @NonNull private final String defaultProductName;

    private SeelCheckoutPlusCopy(Builder b) {
        primaryTitle = b.primaryTitle;
        primarySubtitle = b.primarySubtitle;
        disabledTitle = b.disabledTitle;
        secondaryTitle = b.secondaryTitle;
        defaultProductName = b.defaultProductName;
    }

    @NonNull
    public String getPrimaryTitle() {
        return primaryTitle;
    }

    @Nullable
    public String getPrimarySubtitle() {
        return primarySubtitle;
    }

    @Nullable
    public String getDisabledTitle() {
        return disabledTitle;
    }

    @NonNull
    public String getSecondaryTitle() {
        return secondaryTitle;
    }

    @NonNull
    public String getDefaultProductName() {
        return defaultProductName;
    }

    @NonNull
    public Builder toBuilder() {
        return new Builder(this);
    }

    /** Experimental: mutable builder seeded with the default copy. */
    public static final class Builder {
        @NonNull private String primaryTitle = "Checkout + {price} {name}";
        @Nullable private String primarySubtitle;
        @Nullable private String disabledTitle;
        @NonNull private String secondaryTitle = "Checkout without {name}";
        @NonNull private String defaultProductName = "Protection";

        public Builder() {
        }

        private Builder(SeelCheckoutPlusCopy c) {
            primaryTitle = c.primaryTitle;
            primarySubtitle = c.primarySubtitle;
            disabledTitle = c.disabledTitle;
            secondaryTitle = c.secondaryTitle;
            defaultProductName = c.defaultProductName;
        }

        @NonNull
        public Builder setPrimaryTitle(@NonNull String value) {
            primaryTitle = value;
            return this;
        }

        @NonNull
        public Builder setPrimarySubtitle(@Nullable String value) {
            primarySubtitle = value;
            return this;
        }

        @NonNull
        public Builder setDisabledTitle(@Nullable String value) {
            disabledTitle = value;
            return this;
        }

        @NonNull
        public Builder setSecondaryTitle(@NonNull String value) {
            secondaryTitle = value;
            return this;
        }

        @NonNull
        public Builder setDefaultProductName(@NonNull String value) {
            defaultProductName = value;
            return this;
        }

        @NonNull
        public SeelCheckoutPlusCopy build() {
            return new SeelCheckoutPlusCopy(this);
        }
    }
}
