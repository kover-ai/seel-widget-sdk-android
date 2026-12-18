package com.seel.widget.example.torrid

import android.app.Application
import android.graphics.Bitmap
import android.view.View
import androidx.test.core.app.ApplicationProvider
import com.seel.widget.ui.layout.WFPInfoLayoutActions
import java.io.File
import org.junit.Assume.assumeNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

// Renders the card to PNGs for review when TORRID_SHOT_DIR is set; a normal test run skips it.
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w393dp-h851dp-xxhdpi")
class TorridInfoLayoutScreenshotTest {

    @Test
    fun rendersTheLearnMoreCard() {
        val dir = System.getenv("TORRID_SHOT_DIR")
        assumeNotNull(dir)
        val context = ApplicationProvider.getApplicationContext<Application>()
        val noop = Runnable {}
        val root = TorridInfoLayout().build(
            context, TorridFixtures.quote(), WFPInfoLayoutActions(noop, noop, noop, noop, noop),
        )
        val d = context.resources.displayMetrics
        root.measure(
            View.MeasureSpec.makeMeasureSpec(d.widthPixels, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(d.heightPixels, View.MeasureSpec.EXACTLY),
        )
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        val bitmap = Bitmap.createBitmap(root.width, root.height, Bitmap.Config.ARGB_8888)
        // Backdrop reads as dimmed only over something, so paint a light stand-in page first.
        android.graphics.Canvas(bitmap).apply { drawColor(0xFFF2F2F2.toInt()); root.draw(this) }
        File(dir, "android-after.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
