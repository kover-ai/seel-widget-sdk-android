package com.seel.widget.example.torrid

import android.content.Context
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.UnderlineSpan
import android.util.TypedValue
import android.view.View
import android.widget.TextView
import com.seel.widget.core.FormatMoney
import com.seel.widget.models.QuoteStatus
import com.seel.widget.models.QuotesResponse
import com.seel.widget.theme.SeelCheckoutPlusCopy
import com.seel.widget.theme.SeelTheme
import com.seel.widget.ui.layout.WFPWidgetLayoutData

object TorridTheme {

    // Figma sample for the checkout card; example-level so the SDK theme keeps no one-off token.
    const val CHECKOUT_CARD_BACKGROUND = 0xFFF9F9FE.toInt()
    // A grey that clears 3:1 non-text contrast on the card background.
    const val CHECKBOX_BORDER = 0xFF767676.toInt()

    fun make(): SeelTheme = SeelTheme.defaultTheme().toBuilder()
        .setAccent(0xFF5B4CDB.toInt())
        .setPrimaryButtonBackground(0xFF222222.toInt())
        .setPrimaryButtonText(0xFFFFFFFF.toInt())
        .setSecondaryButtonBackground(0xFFFFFFFF.toInt())
        .setSecondaryButtonText(0xFF000000.toInt())
        .setSecondaryButtonBorder(0xFF000000.toInt())
        // Figma's grey is lighter than 4.5:1 against white text, so it is darkened.
        .setDisabledButtonBackground(0xFF707070.toInt())
        .setDisabledButtonText(0xFFFFFFFF.toInt())
        .setTextPrimary(0xFF000000.toInt())
        .setTextSecondary(0xFF666666.toInt())
        .setCardBackground(0xFFFFFFFF.toInt())
        .setCardHeaderBackground(0xFFEEEBFF.toInt())
        .setCardBorder(0xFFD6D6D6.toInt())
        .setLink(0xFF000000.toInt())
        .setButtonCornerRadiusDp(2f)
        .setCardCornerRadiusDp(2f)
        .setTitleTypeface(Typeface.DEFAULT_BOLD) // BRAND FONT: Torrid swaps in its own Typeface here
        .setTitleTextSizeSp(14f)
        .setCheckoutPlusCopy(
            SeelCheckoutPlusCopy.Builder()
                .setPrimaryTitle("CHECKOUT+ | {total}")
                .setPrimarySubtitle("{subtotal} + {price} {name}")
                .setDisabledTitle("CHECKOUT+")
                .setSecondaryTitle("CHECKOUT | {subtotal}")
                .build()
        )
        .build()
}

internal object TorridCardParts {

    const val LEARN_MORE = "Learn more"

    fun dp(context: Context, value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), context.resources.displayMetrics).toInt()

    fun textView(context: Context, sizeSp: Float, typeface: Typeface, color: Int) = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        setTypeface(typeface)
        setTextColor(color)
    }

    fun poweredBy(context: Context, theme: SeelTheme, sizeSp: Float = 10f) =
        textView(context, sizeSp, Typeface.DEFAULT, theme.textSecondary).apply { text = "Powered by Seel" }

    fun underlined(text: String, color: Int) = SpannableString(text).apply {
        setSpan(UnderlineSpan(), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        setSpan(ForegroundColorSpan(color), 0, length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }

    fun titleText(quote: QuotesResponse, theme: SeelTheme): String {
        val name = quote.extraInfo?.widgetTitle ?: theme.checkoutPlusCopy.defaultProductName
        val options = FormatMoney.Options().apply { showCurrency = false }
        return "$name for ${FormatMoney.formatMoney(quote.price, quote.currency, options)}"
    }

    // The one rule for a quote worth showing and pricing, shared by the cards and TorridBagState.price so a card
    // never shows a price the holder leaves out of the total.
    fun isUsable(quote: QuotesResponse): Boolean =
        quote.status == QuoteStatus.ACCEPTED.getValue() && quote.price?.isFinite() == true

    fun shouldShow(data: WFPWidgetLayoutData): Boolean = data.quoteResponse?.let(::isUsable) ?: data.isLoading

    fun View.visibleIf(show: Boolean) {
        visibility = if (show) View.VISIBLE else View.GONE
    }
}
