package com.denser.hyphen.ui.internal

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.denser.hyphen.ui.style.HyphenStyleConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The room between an overlaid checkbox and its label text is the width of the
 * two placeholder characters that replace the `- [ ] ` prefix — so the knob
 * ([HyphenStyleConfig.checkboxTextGap]) has to widen exactly those characters.
 *
 * These pins cover the derivation (Dp gap -> em letter spacing, split over the
 * two characters) and, above all, that the DEFAULT configuration keeps the
 * upstream spacing bit-for-bit: an editor that ignores the new property must
 * look exactly like it did before.
 */
class CheckboxSlotSpacingTest {

    private fun spacing(gap: Dp, fontSize: TextUnit = 16.sp): TextUnit =
        checkboxSlotLetterSpacing(HyphenStyleConfig(checkboxTextGap = gap), TextStyle(fontSize = fontSize))

    @Test
    fun `default configuration keeps the upstream slot spacing`() {
        assertEquals(0.8.em, checkboxSlotLetterSpacing(HyphenStyleConfig(), TextStyle(fontSize = 16.sp)))
        assertEquals(0.8.em, spacing(0.dp))
    }

    @Test
    fun `a gap widens the slot by half of it per placeholder character`() {
        // 8 dp at a 16 sp font: 8 / (2 * 16) = 0.25 em per character.
        assertEquals(0.25f, spacing(8.dp).value - CHECKBOX_SLOT_BASE_LETTER_SPACING_EM, 1e-6f)
    }

    @Test
    fun `the gap grows monotonically with its configured value`() {
        val none = spacing(0.dp).value
        val small = spacing(4.dp).value
        val large = spacing(12.dp).value
        assertTrue(none < small && small < large, "more gap must mean a wider slot")
    }

    @Test
    fun `the derivation is relative to the font size`() {
        // The same 8 dp gap is a smaller em amount on a larger font — that is
        // what keeps it proportional to the text instead of fixed in pixels.
        assertEquals(0.125f, spacing(8.dp, fontSize = 32.sp).value - CHECKBOX_SLOT_BASE_LETTER_SPACING_EM, 1e-6f)
    }

    @Test
    fun `a font size that is not in sp falls back to 16 sp`() {
        assertEquals(spacing(8.dp), spacing(8.dp, fontSize = TextUnit.Unspecified))
        assertEquals(spacing(8.dp), spacing(8.dp, fontSize = 1.em))
    }

    @Test
    fun `a negative gap cannot shrink the slot below the default`() {
        assertEquals(0.8.em, spacing((-4).dp))
    }
}