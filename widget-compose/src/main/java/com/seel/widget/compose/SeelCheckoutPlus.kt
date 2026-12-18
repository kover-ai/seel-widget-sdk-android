package com.seel.widget.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.seel.widget.theme.SeelCheckoutPlusState
import com.seel.widget.theme.SeelTheme
import com.seel.widget.ui.SeelCheckoutPlusView

/** Experimental Checkout+ / Checkout button pair, backed by [SeelCheckoutPlusView]. */
@Composable
fun SeelCheckoutPlus(
    state: SeelCheckoutPlusState,
    onCheckoutPlus: () -> Unit,
    onCheckout: () -> Unit,
    modifier: Modifier = Modifier,
    theme: SeelTheme = SeelTheme.defaultTheme(),
) {
    // The listeners read the latest lambdas, so a recomposition never leaves a stale callback behind.
    val currentOnCheckoutPlus by rememberUpdatedState(onCheckoutPlus)
    val currentOnCheckout by rememberUpdatedState(onCheckout)
    AndroidView(
        factory = { context ->
            SeelCheckoutPlusView(context).apply {
                setOnCheckoutPlusClickListener { currentOnCheckoutPlus() }
                setOnCheckoutClickListener { currentOnCheckout() }
            }
        },
        modifier = modifier,
        update = { view ->
            view.setTheme(theme)
            view.setState(state)
        },
    )
}
