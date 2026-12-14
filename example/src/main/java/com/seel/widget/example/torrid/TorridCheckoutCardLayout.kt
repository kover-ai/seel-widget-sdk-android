package com.seel.widget.example.torrid

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.InsetDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.util.TypedValue
import android.text.SpannableStringBuilder
import android.view.Gravity
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.view.ViewCompat
import com.seel.widget.example.torrid.TorridCardParts.dp
import com.seel.widget.example.torrid.TorridCardParts.visibleIf
import com.seel.widget.example.R
import com.seel.widget.theme.SeelTheme
import com.seel.widget.ui.layout.WFPWidgetDefaults
import com.seel.widget.ui.layout.WFPWidgetLayoutActions
import com.seel.widget.ui.layout.WFPWidgetLayoutData
import com.seel.widget.ui.layout.WFPWidgetLayoutProvider

class TorridCheckoutCardLayout(
    private val mode: Mode,
    private val theme: SeelTheme = TorridTheme.make(),
) : WFPWidgetLayoutProvider {

    enum class Mode { CHECKBOX, READ_ONLY }

    private var actions: WFPWidgetLayoutActions? = null
    // The SDK owns the toggle; this only remembers what it last said so a tap can ask for the opposite.
    private var isOn = false
    private lateinit var checkbox: CheckBox
    private lateinit var title: TextView
    private lateinit var body: TextView

    override fun defaults() = WFPWidgetDefaults().apply { showDisclaimer = false }

    override fun buildLayout(container: ViewGroup, actions: WFPWidgetLayoutActions) {
        val ctx = container.context
        this.actions = actions
        container.background = GradientDrawable().apply {
            setColor(TorridTheme.CHECKOUT_CARD_BACKGROUND)
            setStroke(dp(ctx, 1), theme.cardBorder)
            cornerRadius = dp(ctx, theme.cardCornerRadiusDp.toInt()).toFloat()
        }

        title = TorridCardParts.textView(ctx, theme.titleTextSizeSp, theme.titleTypeface, theme.textPrimary)
        body = TorridCardParts.textView(ctx, theme.captionTextSizeSp, theme.captionTypeface, theme.textSecondary).apply {
            // The body is the Learn more tap target, so short coverage copy must not shrink it below 48dp.
            minHeight = dp(ctx, 48)
            gravity = Gravity.CENTER_VERTICAL
            setOnClickListener { actions.onInfoTapped.run() }
            // TalkBack reads the body as one node, so Learn more needs its own labelled action.
            ViewCompat.addAccessibilityAction(this, TorridCardParts.LEARN_MORE) { _, _ ->
                actions.onInfoTapped.run()
                true
            }
        }
        val powered = TorridCardParts.poweredBy(ctx, theme, CAPTION_SP).apply { gravity = Gravity.END }
        val text = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            addView(title)
            addView(body, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(ctx, 4) })
            addView(powered, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(ctx, 2) })
        }

        // One inset for both modes so the checkout and review cards line up with each other and with Figma.
        val root = LinearLayout(ctx).apply { setPadding(dp(ctx, INSET_DP), dp(ctx, INSET_DP), dp(ctx, INSET_DP), dp(ctx, 6)) }
        checkbox = CheckBox(ctx).apply {
            minimumWidth = dp(ctx, 48)
            minimumHeight = dp(ctx, 48)
            // CompoundButton always draws its button at the view's left edge, so the inset inside the drawable is what
            // keeps the 48dp touch target around the 20dp box.
            val pad = dp(ctx, TOUCH_PAD_DP)
            buttonDrawable = InsetDrawable(checkboxDrawable(), pad, pad, pad, pad)
            // CheckBox flips itself on click; the SDK's answer, not the tap, decides the final state.
            setOnClickListener {
                isChecked = isOn
                // performClick runs the listener on a disabled view too; the SDK would answer with a forced false.
                if (isEnabled) actions.onToggleChanged.onChanged(!isOn)
            }
        }
        if (mode == Mode.CHECKBOX) {
            // Negative margins cancel the touch padding so the visible box sits on the card inset, top-aligned with
            // the title and GAP_DP from the text.
            root.addView(checkbox, LinearLayout.LayoutParams(-2, -2).apply {
                marginStart = -dp(ctx, TOUCH_PAD_DP)
                marginEnd = dp(ctx, GAP_DP - TOUCH_PAD_DP)
                topMargin = -dp(ctx, TOUCH_PAD_DP)
                bottomMargin = -dp(ctx, TOUCH_PAD_DP)
            })
        }
        root.addView(text, LinearLayout.LayoutParams(0, -2, 1f))
        container.addView(root, ViewGroup.LayoutParams(-1, -2))
    }

    override fun updateLayout(container: ViewGroup, data: WFPWidgetLayoutData) {
        isOn = data.isToggleOn
        checkbox.isChecked = isOn
        // Without a usable quote, or while one loads, the SDK refuses any opt-in, so the box must not offer one.
        checkbox.isEnabled = !data.isLoading && data.quoteResponse?.let(TorridCardParts::isUsable) == true
        container.visibleIf(TorridCardParts.shouldShow(data))
        val quote = data.quoteResponse
        if (quote == null) {
            title.text = theme.checkoutPlusCopy.defaultProductName
            body.text = ""
            return
        }
        title.text = TorridCardParts.titleText(quote, theme)
        checkbox.contentDescription = title.text
        val coverage = quote.extraInfo?.coverageDetailsText?.firstOrNull().orEmpty()
        body.text = SpannableStringBuilder().apply {
            if (coverage.isNotEmpty()) append(coverage).append(' ')
            append(TorridCardParts.underlined(TorridCardParts.LEARN_MORE.replace(" ", NBSP), theme.link))
        }
    }

    private fun CheckBox.checkboxDrawable(): StateListDrawable {
        val size = dp(context, BOX_DP)
        val radius = dp(context, 4).toFloat()
        val strokePx = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, 1.5f, resources.displayMetrics).toInt()
        val on = GradientDrawable().apply {
            setColor(theme.accent)
            cornerRadius = radius
            setSize(size, size)
        }
        val tick = requireNotNull(context.getDrawable(R.drawable.ic_torrid_checkmark)).mutate()
        val unchecked = GradientDrawable().apply {
            setColor(Color.WHITE)
            setStroke(strokePx, TorridTheme.CHECKBOX_BORDER)
            cornerRadius = radius
            setSize(size, size)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_checked), LayerDrawable(arrayOf(on, tick)))
            addState(intArrayOf(), unchecked)
        }
    }

    private companion object {
        const val BOX_DP = 20
        const val INSET_DP = 12
        const val GAP_DP = 10
        const val TOUCH_PAD_DP = 14
        const val CAPTION_SP = 9f
        // Keeps "Learn more" as one unit at the end of the description instead of splitting across two lines.
        const val NBSP = "\u00a0"
    }
}
