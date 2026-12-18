package com.seel.widget.example.torrid

import androidx.core.graphics.ColorUtils
import com.seel.widget.theme.SeelTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TorridThemeTest {

    private val theme = TorridTheme.make()

    private fun assertContrast(name: String, text: Int, background: Int) {
        val ratio = ColorUtils.calculateContrast(text, background)
        assertTrue("$name contrast $ratio is below 4.5:1", ratio >= 4.5)
    }

    @Test
    fun tokensMatchTheFigmaValues() {
        assertEquals(0xFF5B4CDB.toInt(), theme.accent)
        assertEquals(0xFF222222.toInt(), theme.primaryButtonBackground)
        assertEquals(0xFF707070.toInt(), theme.disabledButtonBackground)
        assertEquals(0xFF666666.toInt(), theme.textSecondary)
        assertEquals(0xFFEEEBFF.toInt(), theme.cardHeaderBackground)
        assertEquals(0xFFD6D6D6.toInt(), theme.cardBorder)
        assertEquals(0xFF000000.toInt(), theme.link)
        assertEquals(2f, theme.buttonCornerRadiusDp, 0f)
        assertEquals(2f, theme.cardCornerRadiusDp, 0f)
    }

    @Test
    fun copyMatchesTheContract() {
        val copy = theme.checkoutPlusCopy
        assertEquals("CHECKOUT+ | {total}", copy.primaryTitle)
        assertEquals("{subtotal} + {price} {name}", copy.primarySubtitle)
        assertEquals("CHECKOUT+", copy.disabledTitle)
        assertEquals("CHECKOUT | {subtotal}", copy.secondaryTitle)
    }

    @Test
    fun everyTextBackgroundPairPasses() {
        assertContrast("primary button", theme.primaryButtonText, theme.primaryButtonBackground)
        assertContrast("disabled button", theme.disabledButtonText, theme.disabledButtonBackground)
        assertContrast("secondary button", theme.secondaryButtonText, theme.secondaryButtonBackground)
        assertContrast("title on card", theme.textPrimary, theme.cardBackground)
        assertContrast("caption on card", theme.textSecondary, theme.cardBackground)
        assertContrast("link on card", theme.link, theme.cardBackground)
        assertContrast("title on header band", theme.textPrimary, theme.cardHeaderBackground)
        assertContrast("caption on header band", theme.textSecondary, theme.cardHeaderBackground)
        assertContrast("link on header band", theme.link, theme.cardHeaderBackground)
        assertContrast("caption on checkout card", theme.textSecondary, TorridTheme.CHECKOUT_CARD_BACKGROUND)
        assertContrast("title on checkout card", theme.textPrimary, TorridTheme.CHECKOUT_CARD_BACKGROUND)
    }

    @Test
    fun checkboxBorderMeetsNonTextContrastOnTheCheckoutCard() {
        val ratio = ColorUtils.calculateContrast(TorridTheme.CHECKBOX_BORDER, TorridTheme.CHECKOUT_CARD_BACKGROUND)
        assertTrue("checkbox border contrast $ratio is below 3:1", ratio >= 3.0)
    }

    @Test
    fun theContrastCheckRejectsFigmasLighterDisabledGrey() {
        assertThrows(AssertionError::class.java) {
            assertContrast("figma disabled", 0xFFFFFFFF.toInt(), 0xFF9B9B9B.toInt())
        }
    }

    @Test
    fun defaultThemeIsUntouched() {
        assertEquals(0xFF635BFF.toInt(), SeelTheme.defaultTheme().accent)
    }
}
