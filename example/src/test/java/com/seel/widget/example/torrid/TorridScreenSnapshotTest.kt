package com.seel.widget.example.torrid

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import org.junit.Rule
import org.junit.Test

class TorridScreenSnapshotTest {

    // The screens scroll, so SHRINK would hand them infinite height; the full Pixel 5 height holds them uncropped.
    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    private fun snap(name: String, content: @Composable () -> Unit) =
        paparazzi.snapshot(name) { Box(Modifier.background(Color.White)) { content() } }

    private fun card(mode: TorridCheckoutCardLayout.Mode, optedIn: Boolean) =
        @Composable { LayoutProviderPreview(TorridCheckoutCardLayout(mode), TorridFixtures.quote(), optedIn) }

    private fun bag(name: String, state: TorridBagState) = snap(name) {
        TorridBagScreen(
            state,
            widget = { LayoutProviderPreview(TorridCartCardLayout(), TorridFixtures.quote(), state.optedIn) },
            onNavigate = {},
        )
    }

    private fun checkout(name: String, state: TorridBagState) = snap(name) {
        TorridCheckoutScreen(
            state,
            widget = card(TorridCheckoutCardLayout.Mode.CHECKBOX, state.optedIn),
            reviewWidget = card(TorridCheckoutCardLayout.Mode.READ_ONLY, state.optedIn),
        )
    }

    @Test fun torridBagShipOnly() = bag("torrid-bag-ship-only", shipOnlyState())

    @Test fun torridBagMixedCart() = bag("torrid-bag-mixed-cart", shipOnlyState().also { it.setMixedCart(true) })

    @Test fun torridCheckoutOptedIn() = checkout("torrid-checkout-opted-in", shipOnlyState().also { it.setOptedIn(true) })

    @Test fun torridCheckoutOptedOut() = checkout("torrid-checkout-opted-out", shipOnlyState())

    // Contract names a standalone review state; the read-only card is the review surface, shown opted in.
    @Test fun torridReview() = snap("torrid-review") {
        Box(Modifier.padding(16.dp)) { card(TorridCheckoutCardLayout.Mode.READ_ONLY, true)() }
    }
}
