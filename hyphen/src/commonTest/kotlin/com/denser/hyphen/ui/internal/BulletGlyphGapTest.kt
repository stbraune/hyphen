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
import kotlin.test.assertNull

/**
 * The room behind a list marker (`•` on a bullet line, the glyph in front of a
 * checklist line's checkbox) is one character wide by default — noticeably tighter
 * than the checkbox slot. [HyphenStyleConfig.bulletTextGap] widens exactly that one
 * character; these pins cover the derivation and the untouched default.
 */
class BulletGlyphGapTest {

    private fun spacing(gap: Dp, fontSize: TextUnit = 17.sp): TextUnit? =
        bulletGlyphLetterSpacing(HyphenStyleConfig(bulletTextGap = gap), TextStyle(fontSize = fontSize))

    @Test
    fun `default configuration adds no room behind the marker`() {
        assertNull(bulletGlyphLetterSpacing(HyphenStyleConfig(), TextStyle(fontSize = 17.sp)))
        assertNull(spacing(0.dp))
    }

    @Test
    fun `the gap lands on the single glyph character, not on a split`() {
        // 8 dp at a 17 sp font: 8 / 17 em — the whole gap behind ONE character, unlike the
        // checkbox slot, which splits its gap over two placeholders.
        assertEquals(8.dp.value / 17f, spacing(8.dp)!!.value, 1e-4f)
        assertEquals((8.dp.value / 17f).em, spacing(8.dp))
    }

    @Test
    fun `a negative or unusable configuration changes nothing`() {
        assertNull(spacing((-4).dp))
        // Ohne sp-groesse faellt der Rechner auf die Haus-16-sp-Zahl zurueck (wie der
        // Checkbox-Slot) — er raet nicht mit einer anderen Einheitsannahme.
        assertEquals(0.5.em, bulletGlyphLetterSpacing(HyphenStyleConfig(bulletTextGap = 8.dp), TextStyle()))
    }
}
