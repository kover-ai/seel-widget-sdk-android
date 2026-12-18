package com.seel.widget.example.torrid

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.core.widget.ImageViewCompat
import com.seel.widget.example.R
import com.seel.widget.example.torrid.TorridCardParts.dp
import com.seel.widget.example.torrid.TorridCardParts.visibleIf
import com.seel.widget.theme.SeelTheme
import com.seel.widget.ui.layout.WFPWidgetLayoutActions
import com.seel.widget.ui.layout.WFPWidgetLayoutData
import com.seel.widget.ui.layout.WFPWidgetLayoutProvider

class TorridCartCardLayout(private val theme: SeelTheme = TorridTheme.make()) : WFPWidgetLayoutProvider {

    private var onInfoTapped: Runnable? = null
    private lateinit var title: TextView
    private lateinit var spinner: ProgressBar
    private lateinit var disclaimer: TextView
    private lateinit var rows: LinearLayout
    private lateinit var divider: View
    private lateinit var footer: LinearLayout

    override fun buildLayout(container: ViewGroup, actions: WFPWidgetLayoutActions) {
        val ctx = container.context
        onInfoTapped = actions.onInfoTapped
        // This provider owns the card background; a host calling setCornerRadius on the view would have
        // SeelWFPView.applyBackground replace the border.
        container.background = GradientDrawable().apply {
            setColor(theme.cardBackground)
            setStroke(dp(ctx, 1), theme.cardBorder)
            cornerRadius = dp(ctx, theme.cardCornerRadiusDp.toInt()).toFloat()
        }

        title = TorridCardParts.textView(ctx, theme.titleTextSizeSp, theme.titleTypeface, theme.textPrimary)
        spinner = ProgressBar(ctx, null, android.R.attr.progressBarStyleSmall).apply {
            isIndeterminate = true
            indeterminateTintList = ColorStateList.valueOf(theme.accent)
        }
        disclaimer = TorridCardParts.textView(ctx, theme.captionTextSizeSp, theme.captionTypeface, theme.textPrimary)
            .apply { gravity = Gravity.CENTER }
        val titleRow = LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(badge(), LinearLayout.LayoutParams(dp(ctx, 20), dp(ctx, 20)))
            addView(title, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(ctx, 6) })
            addView(spinner, LinearLayout.LayoutParams(dp(ctx, 16), dp(ctx, 16)).apply { marginStart = dp(ctx, 6) })
        }
        val header = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundColor(theme.cardHeaderBackground)
            setPadding(dp(ctx, 12), dp(ctx, 10), dp(ctx, 12), dp(ctx, 10))
            addView(titleRow)
            addView(disclaimer, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(ctx, 4) })
        }

        rows = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(ctx, 12), dp(ctx, 12), dp(ctx, 12), dp(ctx, 8))
        }
        divider = View(ctx).apply { setBackgroundColor(theme.cardBorder) }

        val learnMore = TorridCardParts.textView(ctx, theme.captionTextSizeSp, theme.captionTypeface, theme.link).apply {
            text = TorridCardParts.underlined(TorridCardParts.LEARN_MORE, theme.link)
            gravity = Gravity.CENTER_VERTICAL
            minimumHeight = dp(ctx, 48)
            setOnClickListener { onInfoTapped?.run() }
        }
        footer = LinearLayout(ctx).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(ctx, 12), 0, dp(ctx, 12), 0)
            addView(learnMore, LinearLayout.LayoutParams(0, -2, 1f))
            addView(TorridCardParts.poweredBy(ctx, theme))
        }

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(header)
            addView(rows)
            addView(divider, LinearLayout.LayoutParams(-1, dp(ctx, 1)))
            addView(footer)
        }
        container.addView(root, ViewGroup.LayoutParams(-1, -2))
    }

    override fun updateLayout(container: ViewGroup, data: WFPWidgetLayoutData) {
        container.visibleIf(TorridCardParts.shouldShow(data))
        val quote = data.quoteResponse
        spinner.visibleIf(quote == null)
        if (quote == null) {
            title.text = theme.checkoutPlusCopy.defaultProductName
            disclaimer.visibleIf(false)
            rows.visibleIf(false)
            divider.visibleIf(false)
            footer.visibleIf(false)
            return
        }
        title.text = TorridCardParts.titleText(quote, theme)
        val disclaimerText = quote.extraInfo?.widgetDisclaimer.orEmpty()
        disclaimer.text = disclaimerText
        disclaimer.visibleIf(data.isShowDisclaimer && disclaimerText.isNotEmpty())
        rows.visibleIf(true)
        divider.visibleIf(true)
        footer.visibleIf(true)

        rows.removeAllViews()
        quote.extraInfo?.displayWidgetText.orEmpty().forEachIndexed { index, entry ->
            rows.addView(row(entry, ROW_ICONS[index % ROW_ICONS.size]), LinearLayout.LayoutParams(-1, -2).apply {
                if (index > 0) topMargin = dp(container.context, 12)
            })
        }
    }

    private fun row(entry: String, iconRes: Int): View {
        val ctx = title.context
        val parts = entry.split("\n", limit = 2)
        val text = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(TorridCardParts.textView(ctx, theme.bodyTextSizeSp, theme.bodyTypeface, theme.textPrimary).apply { text = parts[0] })
            if (parts.size > 1) {
                addView(TorridCardParts.textView(ctx, theme.captionTextSizeSp, theme.captionTypeface, theme.textSecondary)
                    .apply { text = parts[1] })
            }
        }
        return LinearLayout(ctx).apply {
            addView(icon(iconRes), LinearLayout.LayoutParams(dp(ctx, 20), dp(ctx, 20)))
            addView(text, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(ctx, 10) })
        }
    }

    private fun badge(): View {
        val ctx = title.context
        return FrameLayout(ctx).apply {
            tag = BADGE_TAG
            background = GradientDrawable().apply {
                setColor(theme.accent)
                cornerRadius = dp(ctx, 4).toFloat()
            }
            addView(ImageView(ctx).apply {
                setImageResource(R.drawable.ic_torrid_returns)
                ImageViewCompat.setImageTintList(this, ColorStateList.valueOf(Color.WHITE))
            }, FrameLayout.LayoutParams(dp(ctx, 14), dp(ctx, 14), Gravity.CENTER))
        }
    }

    private fun icon(res: Int) = ImageView(title.context).apply {
        setImageResource(res)
        ImageViewCompat.setImageTintList(this, ColorStateList.valueOf(theme.accent))
    }

    internal companion object {
        const val BADGE_TAG = "torrid.cart.badge"
        private val ROW_ICONS = intArrayOf(R.drawable.ic_torrid_returns, R.drawable.ic_torrid_extra_days, R.drawable.ic_torrid_shipping)
    }
}
