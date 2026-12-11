package com.seel.widget.theme;

import android.graphics.Typeface;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;

/**
 * Experimental: immutable default look of the Seel widgets; use {@link #toBuilder()} to brand it.
 */
public final class SeelTheme {

    private static final Typeface MEDIUM = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    @ColorInt private final int accent;
    @ColorInt private final int primaryButtonBackground;
    @ColorInt private final int primaryButtonText;
    @ColorInt private final int secondaryButtonBackground;
    @ColorInt private final int secondaryButtonText;
    @ColorInt private final int secondaryButtonBorder;
    @ColorInt private final int disabledButtonBackground;
    @ColorInt private final int disabledButtonText;
    @ColorInt private final int textPrimary;
    @ColorInt private final int textSecondary;
    @ColorInt private final int cardBackground;
    @ColorInt private final int cardHeaderBackground;
    @ColorInt private final int cardBorder;
    @ColorInt private final int link;

    @NonNull private final Typeface titleTypeface;
    private final float titleTextSizeSp;
    @NonNull private final Typeface bodyTypeface;
    private final float bodyTextSizeSp;
    @NonNull private final Typeface captionTypeface;
    private final float captionTextSizeSp;
    @NonNull private final Typeface buttonTitleTypeface;
    private final float buttonTitleTextSizeSp;
    @NonNull private final Typeface buttonSubtitleTypeface;
    private final float buttonSubtitleTextSizeSp;
    private final float buttonCornerRadiusDp;
    private final float cardCornerRadiusDp;
    @NonNull private final SeelCheckoutPlusCopy checkoutPlusCopy;

    private SeelTheme(Builder b) {
        accent = b.accent;
        primaryButtonBackground = b.primaryButtonBackground;
        primaryButtonText = b.primaryButtonText;
        secondaryButtonBackground = b.secondaryButtonBackground;
        secondaryButtonText = b.secondaryButtonText;
        secondaryButtonBorder = b.secondaryButtonBorder;
        disabledButtonBackground = b.disabledButtonBackground;
        disabledButtonText = b.disabledButtonText;
        textPrimary = b.textPrimary;
        textSecondary = b.textSecondary;
        cardBackground = b.cardBackground;
        cardHeaderBackground = b.cardHeaderBackground;
        cardBorder = b.cardBorder;
        link = b.link;
        titleTypeface = b.titleTypeface;
        titleTextSizeSp = b.titleTextSizeSp;
        bodyTypeface = b.bodyTypeface;
        bodyTextSizeSp = b.bodyTextSizeSp;
        captionTypeface = b.captionTypeface;
        captionTextSizeSp = b.captionTextSizeSp;
        buttonTitleTypeface = b.buttonTitleTypeface;
        buttonTitleTextSizeSp = b.buttonTitleTextSizeSp;
        buttonSubtitleTypeface = b.buttonSubtitleTypeface;
        buttonSubtitleTextSizeSp = b.buttonSubtitleTextSizeSp;
        buttonCornerRadiusDp = b.buttonCornerRadiusDp;
        cardCornerRadiusDp = b.cardCornerRadiusDp;
        checkoutPlusCopy = b.checkoutPlusCopy;
    }

    @NonNull
    public static SeelTheme defaultTheme() {
        return new Builder().build();
    }

    @NonNull
    public Builder toBuilder() {
        return new Builder(this);
    }

    @ColorInt
    public int getAccent() {
        return accent;
    }

    @ColorInt
    public int getPrimaryButtonBackground() {
        return primaryButtonBackground;
    }

    @ColorInt
    public int getPrimaryButtonText() {
        return primaryButtonText;
    }

    @ColorInt
    public int getSecondaryButtonBackground() {
        return secondaryButtonBackground;
    }

    @ColorInt
    public int getSecondaryButtonText() {
        return secondaryButtonText;
    }

    @ColorInt
    public int getSecondaryButtonBorder() {
        return secondaryButtonBorder;
    }

    @ColorInt
    public int getDisabledButtonBackground() {
        return disabledButtonBackground;
    }

    @ColorInt
    public int getDisabledButtonText() {
        return disabledButtonText;
    }

    @ColorInt
    public int getTextPrimary() {
        return textPrimary;
    }

    @ColorInt
    public int getTextSecondary() {
        return textSecondary;
    }

    @ColorInt
    public int getCardBackground() {
        return cardBackground;
    }

    @ColorInt
    public int getCardHeaderBackground() {
        return cardHeaderBackground;
    }

    @ColorInt
    public int getCardBorder() {
        return cardBorder;
    }

    @ColorInt
    public int getLink() {
        return link;
    }

    @NonNull
    public Typeface getTitleTypeface() {
        return titleTypeface;
    }

    public float getTitleTextSizeSp() {
        return titleTextSizeSp;
    }

    @NonNull
    public Typeface getBodyTypeface() {
        return bodyTypeface;
    }

    public float getBodyTextSizeSp() {
        return bodyTextSizeSp;
    }

    @NonNull
    public Typeface getCaptionTypeface() {
        return captionTypeface;
    }

    public float getCaptionTextSizeSp() {
        return captionTextSizeSp;
    }

    @NonNull
    public Typeface getButtonTitleTypeface() {
        return buttonTitleTypeface;
    }

    public float getButtonTitleTextSizeSp() {
        return buttonTitleTextSizeSp;
    }

    @NonNull
    public Typeface getButtonSubtitleTypeface() {
        return buttonSubtitleTypeface;
    }

    public float getButtonSubtitleTextSizeSp() {
        return buttonSubtitleTextSizeSp;
    }

    public float getButtonCornerRadiusDp() {
        return buttonCornerRadiusDp;
    }

    public float getCardCornerRadiusDp() {
        return cardCornerRadiusDp;
    }

    @NonNull
    public SeelCheckoutPlusCopy getCheckoutPlusCopy() {
        return checkoutPlusCopy;
    }

    /** Experimental: mutable builder seeded with Seel's defaults. */
    public static final class Builder {
        @ColorInt private int accent = 0xFF635BFF;
        @ColorInt private int primaryButtonBackground = 0xFF000000;
        @ColorInt private int primaryButtonText = 0xFFFFFFFF;
        @ColorInt private int secondaryButtonBackground = 0xFFFFFFFF;
        @ColorInt private int secondaryButtonText = 0xFF000000;
        @ColorInt private int secondaryButtonBorder = 0xFF000000;
        @ColorInt private int disabledButtonBackground = 0xFF6B6B6B;
        @ColorInt private int disabledButtonText = 0xFFFFFFFF;
        @ColorInt private int textPrimary = 0xFF000000;
        @ColorInt private int textSecondary = 0xFF5C5F62;
        @ColorInt private int cardBackground = 0xFFFFFFFF;
        @ColorInt private int cardHeaderBackground = 0xFFF4F3FF;
        @ColorInt private int cardBorder = 0xFFE0E4FF;
        @ColorInt private int link = 0xFF4B44C9;
        @NonNull private Typeface titleTypeface = Typeface.DEFAULT_BOLD;
        private float titleTextSizeSp = 12f;
        @NonNull private Typeface bodyTypeface = Typeface.DEFAULT;
        private float bodyTextSizeSp = 14f;
        @NonNull private Typeface captionTypeface = Typeface.DEFAULT;
        private float captionTextSizeSp = 12f;
        @NonNull private Typeface buttonTitleTypeface = MEDIUM;
        private float buttonTitleTextSizeSp = 14f;
        @NonNull private Typeface buttonSubtitleTypeface = Typeface.DEFAULT;
        private float buttonSubtitleTextSizeSp = 12f;
        private float buttonCornerRadiusDp = 4f;
        private float cardCornerRadiusDp = 8f;
        @NonNull private SeelCheckoutPlusCopy checkoutPlusCopy = new SeelCheckoutPlusCopy.Builder().build();

        public Builder() {
        }

        private Builder(SeelTheme t) {
            accent = t.accent;
            primaryButtonBackground = t.primaryButtonBackground;
            primaryButtonText = t.primaryButtonText;
            secondaryButtonBackground = t.secondaryButtonBackground;
            secondaryButtonText = t.secondaryButtonText;
            secondaryButtonBorder = t.secondaryButtonBorder;
            disabledButtonBackground = t.disabledButtonBackground;
            disabledButtonText = t.disabledButtonText;
            textPrimary = t.textPrimary;
            textSecondary = t.textSecondary;
            cardBackground = t.cardBackground;
            cardHeaderBackground = t.cardHeaderBackground;
            cardBorder = t.cardBorder;
            link = t.link;
            titleTypeface = t.titleTypeface;
            titleTextSizeSp = t.titleTextSizeSp;
            bodyTypeface = t.bodyTypeface;
            bodyTextSizeSp = t.bodyTextSizeSp;
            captionTypeface = t.captionTypeface;
            captionTextSizeSp = t.captionTextSizeSp;
            buttonTitleTypeface = t.buttonTitleTypeface;
            buttonTitleTextSizeSp = t.buttonTitleTextSizeSp;
            buttonSubtitleTypeface = t.buttonSubtitleTypeface;
            buttonSubtitleTextSizeSp = t.buttonSubtitleTextSizeSp;
            buttonCornerRadiusDp = t.buttonCornerRadiusDp;
            cardCornerRadiusDp = t.cardCornerRadiusDp;
            checkoutPlusCopy = t.checkoutPlusCopy;
        }

        @NonNull
        public Builder setAccent(@ColorInt int value) {
            accent = value;
            return this;
        }

        @NonNull
        public Builder setPrimaryButtonBackground(@ColorInt int value) {
            primaryButtonBackground = value;
            return this;
        }

        @NonNull
        public Builder setPrimaryButtonText(@ColorInt int value) {
            primaryButtonText = value;
            return this;
        }

        @NonNull
        public Builder setSecondaryButtonBackground(@ColorInt int value) {
            secondaryButtonBackground = value;
            return this;
        }

        @NonNull
        public Builder setSecondaryButtonText(@ColorInt int value) {
            secondaryButtonText = value;
            return this;
        }

        @NonNull
        public Builder setSecondaryButtonBorder(@ColorInt int value) {
            secondaryButtonBorder = value;
            return this;
        }

        @NonNull
        public Builder setDisabledButtonBackground(@ColorInt int value) {
            disabledButtonBackground = value;
            return this;
        }

        @NonNull
        public Builder setDisabledButtonText(@ColorInt int value) {
            disabledButtonText = value;
            return this;
        }

        @NonNull
        public Builder setTextPrimary(@ColorInt int value) {
            textPrimary = value;
            return this;
        }

        @NonNull
        public Builder setTextSecondary(@ColorInt int value) {
            textSecondary = value;
            return this;
        }

        @NonNull
        public Builder setCardBackground(@ColorInt int value) {
            cardBackground = value;
            return this;
        }

        @NonNull
        public Builder setCardHeaderBackground(@ColorInt int value) {
            cardHeaderBackground = value;
            return this;
        }

        @NonNull
        public Builder setCardBorder(@ColorInt int value) {
            cardBorder = value;
            return this;
        }

        @NonNull
        public Builder setLink(@ColorInt int value) {
            link = value;
            return this;
        }

        @NonNull
        public Builder setTitleTypeface(@NonNull Typeface value) {
            titleTypeface = value;
            return this;
        }

        @NonNull
        public Builder setTitleTextSizeSp(float value) {
            titleTextSizeSp = value;
            return this;
        }

        @NonNull
        public Builder setBodyTypeface(@NonNull Typeface value) {
            bodyTypeface = value;
            return this;
        }

        @NonNull
        public Builder setBodyTextSizeSp(float value) {
            bodyTextSizeSp = value;
            return this;
        }

        @NonNull
        public Builder setCaptionTypeface(@NonNull Typeface value) {
            captionTypeface = value;
            return this;
        }

        @NonNull
        public Builder setCaptionTextSizeSp(float value) {
            captionTextSizeSp = value;
            return this;
        }

        @NonNull
        public Builder setButtonTitleTypeface(@NonNull Typeface value) {
            buttonTitleTypeface = value;
            return this;
        }

        @NonNull
        public Builder setButtonTitleTextSizeSp(float value) {
            buttonTitleTextSizeSp = value;
            return this;
        }

        @NonNull
        public Builder setButtonSubtitleTypeface(@NonNull Typeface value) {
            buttonSubtitleTypeface = value;
            return this;
        }

        @NonNull
        public Builder setButtonSubtitleTextSizeSp(float value) {
            buttonSubtitleTextSizeSp = value;
            return this;
        }

        @NonNull
        public Builder setButtonCornerRadiusDp(float value) {
            buttonCornerRadiusDp = value;
            return this;
        }

        @NonNull
        public Builder setCardCornerRadiusDp(float value) {
            cardCornerRadiusDp = value;
            return this;
        }

        @NonNull
        public Builder setCheckoutPlusCopy(@NonNull SeelCheckoutPlusCopy value) {
            checkoutPlusCopy = value;
            return this;
        }

        @NonNull
        public SeelTheme build() {
            return new SeelTheme(this);
        }
    }
}
