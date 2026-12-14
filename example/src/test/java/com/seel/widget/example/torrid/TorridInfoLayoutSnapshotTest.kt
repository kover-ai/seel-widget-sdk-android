package com.seel.widget.example.torrid

import androidx.compose.ui.viewinterop.AndroidView
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.seel.widget.ui.layout.WFPInfoLayoutActions
import org.junit.Rule
import org.junit.Test

class TorridInfoLayoutSnapshotTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    private val noop = Runnable {}

    @Test fun torridLearnMoreCard() = paparazzi.snapshot("torrid-learn-more-card") {
        AndroidView(factory = { ctx ->
            TorridInfoLayout().build(ctx, TorridFixtures.quote(), WFPInfoLayoutActions(noop, noop, noop, noop, noop))
        })
    }
}
