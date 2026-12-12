package com.seel.widget.example.torrid

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import com.seel.widget.SeelWidgetSDK

class TorridTemplateActivity : ComponentActivity() {

    internal val viewModel: TorridTemplateViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // MainActivity configures the SDK; after process restore this activity can come back without it.
        if (!SeelWidgetSDK.getInstance().isConfigured) {
            finish()
            return
        }
        setContent { TorridTemplateApp(viewModel.state) }
    }
}

// The info screen is translucent, so a rotation with it open recreates this activity underneath. It keeps the
// opening card's callback (TorridCard keeps it across a configuration change), and that callback holds this holder,
// so the holder must outlive the activity instead of being restored as a new instance.
class TorridTemplateViewModel(handle: SavedStateHandle) : ViewModel() {
    val state: TorridBagState = handle.get<Bundle>(STATE_KEY)?.let(::torridBagStateFrom) ?: TorridBagState()

    init {
        handle.setSavedStateProvider(STATE_KEY) { state.toBundle() }
    }

    companion object {
        const val STATE_KEY = "torridBag"
    }
}

@Composable
internal fun TorridTemplateApp(state: TorridBagState) {
    val cart = remember { TorridCartCardLayout() }
    val checkbox = remember { TorridCheckoutCardLayout(TorridCheckoutCardLayout.Mode.CHECKBOX) }
    val review = remember { TorridCheckoutCardLayout(TorridCheckoutCardLayout.Mode.READ_ONLY) }
    var onCheckout by rememberSaveable { mutableStateOf(false) }
    BackHandler(onCheckout) { onCheckout = false }

    Column(Modifier.fillMaxSize().background(Color.White).safeDrawingPadding()) {
        // Without the weight the scrolling screen takes every pixel and pushes the picker off screen.
        val screen = Modifier.weight(1f)
        if (onCheckout) {
            TorridCheckoutScreen(
                state,
                widget = { TorridCard(state, checkbox) },
                reviewWidget = { TorridReviewCard(state, review) },
                modifier = screen,
            )
        } else {
            TorridBagScreen(state, widget = { TorridCard(state, cart) }, onNavigate = { onCheckout = true }, modifier = screen)
        }
        TorridScenarioPicker(state)
    }
}
