package com.seel.widget.example.torrid

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.ide.common.rendering.api.SessionParams.RenderingMode
import com.seel.widget.compose.SeelCheckoutPlus
import com.seel.widget.theme.SeelTheme
import org.junit.Rule
import org.junit.Test

private const val PIXEL_5_WIDTH_DP = 393

class TorridCheckoutPlusSnapshotTest {

    // SHRINK crops the image to the content, so the box pins the Pixel 5 width (1080px at 2.75 density); the screens use
    // the full device because they scroll.
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5, renderingMode = RenderingMode.SHRINK)

    private fun snap(name: String, state: TorridBagState, theme: SeelTheme) = paparazzi.snapshot(name) {
        Box(Modifier.width(PIXEL_5_WIDTH_DP.dp).background(Color.White)) {
            SeelCheckoutPlus(
                state.checkoutPlusState(), onCheckoutPlus = {}, onCheckout = {},
                modifier = Modifier.fillMaxWidth().padding(16.dp), theme = theme,
            )
        }
    }

    @Test fun checkoutPlusDefault() = snap("checkout-plus-default", shipOnlyState(), SeelTheme.defaultTheme())

    @Test fun checkoutPlusTorridEnabled() = snap("checkout-plus-torrid-enabled", shipOnlyState(), TorridTheme.make())

    @Test fun checkoutPlusTorridOptedIn() =
        snap("checkout-plus-torrid-opted-in", shipOnlyState().also { it.setOptedIn(true) }, TorridTheme.make())

    @Test fun checkoutPlusTorridDisabled() =
        snap("checkout-plus-torrid-disabled", shipOnlyState().also { it.setMixedCart(true) }, TorridTheme.make())

    @Test fun checkoutPlusTorridLoading() =
        snap("checkout-plus-torrid-loading", shipOnlyState().also { it.setLoading(true) }, TorridTheme.make())

    @Test fun checkoutPlusTorridNoQuote() = snap("checkout-plus-torrid-no-quote", TorridBagState(), TorridTheme.make())
}
