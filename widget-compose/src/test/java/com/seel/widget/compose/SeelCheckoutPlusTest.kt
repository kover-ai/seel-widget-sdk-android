package com.seel.widget.compose

import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.seel.widget.theme.SeelCheckoutPlusState
import com.seel.widget.ui.SeelCheckoutPlusView
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SeelCheckoutPlusTest {

    @get:Rule
    val rule = createAndroidComposeRule<ComponentActivity>()

    private fun findView(root: View): SeelCheckoutPlusView? {
        if (root is SeelCheckoutPlusView) return root
        if (root is ViewGroup) {
            for (i in 0 until root.childCount) findView(root.getChildAt(i))?.let { return it }
        }
        return null
    }

    private fun view(): SeelCheckoutPlusView =
        findView(rule.activity.window.decorView)!!

    private val state = SeelCheckoutPlusState.Builder().setSubtotal(100.0).setQuotePrice(2.5).build()

    @Test
    fun rendersAndForwardsBothClicks() {
        var plus = 0
        var plain = 0
        rule.setContent { SeelCheckoutPlus(state, onCheckoutPlus = { plus++ }, onCheckout = { plain++ }) }
        rule.runOnIdle {
            val v = view()
            v.getChildAt(0).performClick()
            v.getChildAt(1).performClick()
        }
        assertEquals(1, plus)
        assertEquals(1, plain)
    }

    @Test
    fun recompositionWithNewLambdaCallsTheNewOne() {
        var first = 0
        var second = 0
        var handler by mutableStateOf<() -> Unit>({ first++ })
        rule.setContent { SeelCheckoutPlus(state, onCheckoutPlus = handler, onCheckout = {}) }
        rule.runOnIdle { view().getChildAt(0).performClick() }
        handler = { second++ }
        rule.runOnIdle { view().getChildAt(0).performClick() }
        assertEquals(1, first)
        assertEquals(1, second)
    }
}
