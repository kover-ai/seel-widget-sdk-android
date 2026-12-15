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
import androidx.annotation.DrawableRes
import androidx.core.view.ViewCompat
import com.seel.widget.example.R
import com.seel.widget.example.torrid.TorridCardParts.dp
import com.seel.widget.models.QuotesResponse
import com.seel.widget.theme.SeelTheme
import com.seel.widget.ui.layout.WFPInfoLayoutActions
import com.seel.widget.ui.layout.WFPInfoLayoutProvider

// Set on the Torrid card only, so the SDK's default full-screen info page stays as it is for every other brand.
// Covered rows are server-driven from extra_info.coverage_details_text with a code fallback, and the header title
// from extra_info.widget_title; the tiles, TORRID wordmark text, tagline and icons are code-owned.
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
        val header = header(context, quote, actions)
        val body = body(context, quote)
        val footer = footer(context, actions)
        card.addView(header)
        card.addView(body)
        card.addView(footer)
        card.pin(header, body, footer)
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
        val wordmark = TextView(context).apply {
            text = WORDMARK
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, 22f)
            setTypeface(theme.titleTypeface, Typeface.BOLD)
            letterSpacing = 0.25f
            setTextColor(theme.textPrimary)
        }
        val close = ImageView(context).apply {
            setImageResource(R.drawable.ic_torrid_close)
            scaleType = ImageView.ScaleType.CENTER
            contentDescription = context.getString(com.seel.widget.R.string.seel_close)
            setOnClickListener { actions.onClose.run() }
        }
        val top = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(wordmark, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            // 48dp is the minimum touch target.
            addView(close, LinearLayout.LayoutParams(dp(context, 48), dp(context, 48)))
        }
        val icon = ImageView(context).apply {
            setImageResource(com.seel.widget.R.mipmap.seel_icon)
            // Decorative: the title beside it already names the product.
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }
        val title = TorridCardParts.textView(context, 18f, Typeface.DEFAULT_BOLD, theme.textPrimary).apply {
            text = quote?.let { TorridCardParts.titleText(it, theme) } ?: DEFAULT_TITLE
            ViewCompat.setAccessibilityHeading(this, true)
        }
        val titleRow = LinearLayout(context).apply {
            gravity = Gravity.CENTER
            addView(icon, LinearLayout.LayoutParams(dp(context, 28), dp(context, 28)))
            addView(title, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { marginStart = dp(context, 8) })
        }
        val tagline = TorridCardParts.textView(context, 13f, Typeface.DEFAULT, theme.textPrimary).apply {
            text = TAGLINE
            gravity = Gravity.CENTER
        }
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(theme.cardHeaderBackground)
            setPadding(dp(context, 20), dp(context, 8), dp(context, 8), dp(context, 16))
            addView(top)
            addView(titleRow, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            addView(tagline, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(context, 4); marginEnd = dp(context, 12) })
        }
    }

    private fun body(context: Context, quote: QuotesResponse?): MaxHeightScrollView {
        val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
        val match = ViewGroup.LayoutParams.MATCH_PARENT
        val heading = TorridCardParts.textView(context, 18f, Typeface.DEFAULT_BOLD, theme.textPrimary).apply {
            text = "What's covered"
            ViewCompat.setAccessibilityHeading(this, true)
        }
        val content = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(heading, LinearLayout.LayoutParams(match, wrap))
            TorridCoveredRows.from(quote).forEach { row ->
                addView(coveredRow(context, row.icon, row.title, row.text), LinearLayout.LayoutParams(match, wrap).apply { topMargin = dp(context, 18) })
            }
            addView(
                LinearLayout(context).apply {
                    addView(tile(context, TILES[0]), LinearLayout.LayoutParams(0, match, 1f).apply { marginEnd = dp(context, 6) })
                    addView(tile(context, TILES[1]), LinearLayout.LayoutParams(0, match, 1f).apply { marginStart = dp(context, 6) })
                },
                LinearLayout.LayoutParams(match, wrap).apply { topMargin = dp(context, 22) },
            )
            setPadding(dp(context, 20), dp(context, 20), dp(context, 20), dp(context, 20))
        }
        return MaxHeightScrollView(context).apply {
            setBackgroundColor(theme.cardBackground)
            addView(content)
        }
    }

    private fun icon(context: Context, @DrawableRes res: Int, sizeDp: Int) = ImageView(context).apply {
        setImageResource(res)
        setColorFilter(theme.accent)
        // The row title carries the meaning; the icon is decoration.
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        layoutParams = LinearLayout.LayoutParams(dp(context, sizeDp), dp(context, sizeDp))
    }

    private fun titleAndText(context: Context, title: String, text: String, titleSp: Float) = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        addView(TorridCardParts.textView(context, titleSp, Typeface.DEFAULT_BOLD, theme.textPrimary).apply { this.text = title })
        addView(
            TorridCardParts.textView(context, 14f, Typeface.DEFAULT, theme.textSecondary).apply { this.text = text },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(context, 2) },
        )
    }

    private fun coveredRow(context: Context, @DrawableRes res: Int, title: String, text: String) = LinearLayout(context).apply {
        addView(icon(context, res, 24).apply { (layoutParams as LinearLayout.LayoutParams).topMargin = dp(context, 2) })
        addView(
            titleAndText(context, title, text, 16f),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(context, 14) },
        )
    }

    private fun tile(context: Context, item: Triple<Int, String, String>) = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(context, 14), dp(context, 14), dp(context, 14), dp(context, 14))
        background = GradientDrawable().apply {
            setStroke(dp(context, 1), theme.cardBorder)
            cornerRadius = dp(context, 4).toFloat()
        }
        addView(icon(context, item.first, 22))
        addView(
            titleAndText(context, item.second, item.third, 15f),
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(context, 8) },
        )
    }

    private fun footer(context: Context, actions: WFPInfoLayoutActions): View {
        val link = { label: String, onTap: Runnable ->
            TorridCardParts.textView(context, 13f, Typeface.DEFAULT, theme.link).apply {
                text = TorridCardParts.underlined(label, theme.link)
                gravity = Gravity.CENTER_VERTICAL
                minHeight = dp(context, 48)
                setOnClickListener { onTap.run() }
            }
        }
        val links = LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(context, 20), 0, dp(context, 20), 0)
            addView(link("Privacy Policy", actions.onPrivacyPolicy))
            addView(link("Terms of Service", actions.onTerms), LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginStart = dp(context, 12) })
            // Weighted so it is the one that shrinks on a narrow phone, and a legal link is never clipped.
            addView(
                TorridCardParts.poweredBy(context, theme, 11f).apply {
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    gravity = Gravity.END or Gravity.CENTER_VERTICAL
                },
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(context, 8) },
            )
        }
        val divider = View(context).apply { setBackgroundColor(theme.cardBorder) }
        return LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            addView(divider, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 1)))
            addView(links, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(context, 4); bottomMargin = dp(context, 4) })
        }
    }

    private class MaxHeightScrollView(context: Context) : ScrollView(context) {
        var maxHeight = Int.MAX_VALUE
        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(maxHeight.coerceAtLeast(0), MeasureSpec.AT_MOST))
        }
    }

    // A card taller than the screen would push the footer off; the body scrolls in what is left between the pinned
    // header and footer, so the Privacy and Terms links never leave the card.
    private class MaxHeightLinearLayout(context: Context, private val maxHeight: Int) : LinearLayout(context) {
        private var header: View? = null
        private var body: MaxHeightScrollView? = null
        private var footer: View? = null

        fun pin(header: View, body: MaxHeightScrollView, footer: View) {
            this.header = header
            this.body = body
            this.footer = footer
        }

        override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
            val offered = MeasureSpec.getSize(heightMeasureSpec)
            // An unspecified height reports size 0, which would collapse the card.
            val cap = if (MeasureSpec.getMode(heightMeasureSpec) == MeasureSpec.UNSPECIFIED) maxHeight else minOf(maxHeight, offered)
            val unbounded = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
            header?.measure(widthMeasureSpec, unbounded)
            footer?.measure(widthMeasureSpec, unbounded)
            body?.maxHeight = (cap - (header?.measuredHeight ?: 0) - (footer?.measuredHeight ?: 0)).coerceAtLeast(0)
            super.onMeasure(widthMeasureSpec, MeasureSpec.makeMeasureSpec(cap, MeasureSpec.AT_MOST))
        }
    }

    private companion object {
        const val BACKDROP = 0x99000000.toInt()
        const val CARD_RADIUS_DP = 8
        const val MAX_WIDTH_DP = 420
        const val SIDE_MARGIN_DP = 20
        const val WORDMARK = "TORRID"
        const val DEFAULT_TITLE = "Worry-Free Purchase®"
        const val TAGLINE = "We've got you covered for complete peace of mind."

        val TILES = listOf(
            Triple(R.drawable.ic_torrid_instant, "Instant resolution", "Quick resolution in just a few clicks."),
            Triple(R.drawable.ic_torrid_support, "24/7 support", "Get help anytime with fast response."),
        )
    }
}

internal object TorridCoveredRows {
    data class Row(@DrawableRes val icon: Int, val title: String, val text: String)

    private val POSITIONAL_ICONS = listOf(
        R.drawable.ic_torrid_defective,
        R.drawable.ic_torrid_not_delivered,
        R.drawable.ic_torrid_delayed,
        R.drawable.ic_torrid_shipping,
        R.drawable.ic_torrid_calendar,
    )
    private val GENERIC_ICON = R.drawable.ic_torrid_checkmark

    val FALLBACK = listOf(
        Row(POSITIONAL_ICONS[0], "Defective", "Product damaged during shipping or delivery."),
        Row(POSITIONAL_ICONS[1], "Not delivered", "The package was lost or never arrived."),
        Row(POSITIONAL_ICONS[2], "Significantly delayed", "Shipment is significantly delayed beyond the promised delivery date."),
        Row(POSITIONAL_ICONS[3], "Free return shipping", "Get your return shipping cost covered."),
        Row(
            POSITIONAL_ICONS[4], "Extended returns",
            "Enjoy an extra 30 days to return your items. Returns after the standard 60-day return window must be shipped back and cannot be returned in-store.",
        ),
    )

    // Entry 0 is already the checkout card body, so the info screen starts at 1 to avoid showing it twice.
    fun from(quote: QuotesResponse?): List<Row> {
        val entries = quote?.extraInfo?.coverageDetailsText.orEmpty().drop(1)
        val parsed = entries.mapNotNull { entry ->
            val title = entry.substringBefore('\n').trim()
            val caption = entry.substringAfter('\n', "").trim()
            if (title.isEmpty() || caption.isEmpty()) null else title to caption
        }
        if (parsed.isEmpty()) return FALLBACK
        return parsed.mapIndexed { i, (title, caption) -> Row(POSITIONAL_ICONS.getOrElse(i) { GENERIC_ICON }, title, caption) }
    }
}
