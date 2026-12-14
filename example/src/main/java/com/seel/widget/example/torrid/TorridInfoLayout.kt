package com.seel.widget.example.torrid

import android.app.Activity
import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.ViewCompat
import com.seel.widget.example.R
import com.seel.widget.example.torrid.TorridCardParts.dp
import com.seel.widget.models.QuotesResponse
import com.seel.widget.theme.SeelTheme
import com.seel.widget.ui.CoverageDetailsView
import com.seel.widget.ui.CoverageInfoFooter
import com.seel.widget.ui.CoverageTipsView
import com.seel.widget.ui.layout.WFPInfoLayoutActions
import com.seel.widget.ui.layout.WFPInfoLayoutProvider

// Set on the Torrid card only, so the SDK's default full-screen info page stays as it is for every other brand.
class TorridInfoLayout(private val theme: SeelTheme = TorridTheme.make()) : WFPInfoLayoutProvider {

    override fun buildLayout(activity: Activity, quoteResponse: QuotesResponse?, actions: WFPInfoLayoutActions) {
        activity.setContentView(build(activity, quoteResponse, actions))
    }

    internal fun build(context: Context, quote: QuotesResponse?, actions: WFPInfoLayoutActions): View {
        val root = FrameLayout(context).apply {
            setBackgroundColor(BACKDROP)
            setOnClickListener { actions.onClose.run() }
            // The close icon is the labelled way out for TalkBack; an unlabelled full-screen target is noise.
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val card = MaxHeightLinearLayout(context, context.resources.displayMetrics.heightPixels * 85 / 100).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            background = GradientDrawable().apply {
                setColor(theme.cardBackground)
                setStroke(dp(context, 1), theme.cardBorder)
                cornerRadius = dp(context, CARD_RADIUS_DP).toFloat()
            }
            clipToOutline = true
        }
        card.addView(header(context, quote, actions))
        card.addView(body(context, quote, actions))
        root.addView(
            card,
            FrameLayout.LayoutParams(
                // Capped so a tablet or landscape card stays a card instead of stretching edge to edge.
                minOf(dp(context, MAX_WIDTH_DP), context.resources.displayMetrics.widthPixels - dp(context, 2 * SIDE_MARGIN_DP)),
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            ),
        )
        return root
    }

    private fun header(context: Context, quote: QuotesResponse?, actions: WFPInfoLayoutActions): View {
        val icon = ImageView(context).apply {
            setImageResource(com.seel.widget.R.mipmap.seel_icon)
            // Decorative: the title beside it already names the product.
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        // Wraps under the icon instead of squeezing the price into a one-letter column on a narrow card.
        val title = TorridCardParts.textView(context, 16f, Typeface.DEFAULT_BOLD, theme.textPrimary).apply {
            text = quote?.let { TorridCardParts.titleText(it, theme) }
            ViewCompat.setAccessibilityHeading(this, true)
        }
        val close = ImageView(context).apply {
            setImageResource(R.drawable.ic_torrid_close)
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = context.getString(com.seel.widget.R.string.seel_close)
            setOnClickListener { actions.onClose.run() }
        }
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(theme.cardHeaderBackground)
            setPadding(dp(context, 20), dp(context, 8), dp(context, 4), dp(context, 8))
            addView(icon, LinearLayout.LayoutParams(dp(context, 40), dp(context, 40)))
            addView(title, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(context, 10) })
            // 48dp is the minimum touch target.
            addView(close, LinearLayout.LayoutParams(dp(context, 48), dp(context, 48)))
        }
    }

    private fun body(context: Context, quote: QuotesResponse?, actions: WFPInfoLayoutActions): View {
        val label = TextView(context).apply {
            text = context.getString(com.seel.widget.R.string.seel_whats_covered_by_seel)
            setTextColor(theme.textPrimary)
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 16f)
            setTypeface(null, Typeface.BOLD)
        }
        val details = CoverageDetailsView(context).apply {
            background = GradientDrawable().apply {
                setColor(0xFF333333.toInt())
                cornerRadius = dp(context, 4).toFloat()
            }
            if (quote != null) {
                setQuoteResponse(quote)
                updateViews()
            }
        }
        val tips = CoverageTipsView(context)
        val footer = CoverageInfoFooter(context).apply {
            setOptedInClickListener { actions.onOptIn.run() }
            setNoNeedClickListener { actions.onNoNeed.run() }
            setPrivacyPolicyClickListener { actions.onPrivacyPolicy.run() }
            setTermsClickListener { actions.onTerms.run() }
        }
        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 20), dp(context, 20), dp(context, 20), dp(context, 18))
            val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
            val match = ViewGroup.LayoutParams.MATCH_PARENT
            addView(label, LinearLayout.LayoutParams(match, wrap))
            addView(details, LinearLayout.LayoutParams(match, wrap).apply { topMargin = dp(context, 16) })
            addView(tips, LinearLayout.LayoutParams(match, wrap).apply { topMargin = dp(context, 20); marginStart = dp(context, 10); marginEnd = dp(context, 10) })
            addView(footer, LinearLayout.LayoutParams(match, wrap).apply { topMargin = dp(context, 20) })
        }
        return ScrollView(context).apply {
            setBackgroundColor(theme.cardBackground)
            addView(content)
        }
    }

    // A card taller than the screen would push the footer off; capping it lets the body scroll instead.
    private class MaxHeightLinearLayout(context: Context, private val maxHeight: Int) : LinearLayout(context) {
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val capped = MeasureSpec.makeMeasureSpec(
                minOf(maxHeight, MeasureSpec.getSize(heightMeasureSpec)),
                MeasureSpec.AT_MOST,
            )
            super.onMeasure(widthMeasureSpec, capped)
        }
    }

    private companion object {
        const val BACKDROP = 0x99000000.toInt()
        const val CARD_RADIUS_DP = 8
        const val MAX_WIDTH_DP = 420
        const val SIDE_MARGIN_DP = 20
    }
}
