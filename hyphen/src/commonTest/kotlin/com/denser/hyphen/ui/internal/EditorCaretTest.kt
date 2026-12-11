package com.denser.hyphen.ui.internal

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.denser.hyphen.ui.style.CaretStyle
import com.denser.hyphen.ui.style.HyphenStyleConfig
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertSame

/**
 * The caret that is fitted to the letters instead of to the line
 * ([HyphenStyleConfig.caret]).
 *
 * The reason it exists is a measurement on a device, not in these tests: a caret as tall as the
 * whole line box (an owner report from Vesta, 2026-12-11 — twice the line spacing, so a bar two
 * lines high). What CAN be pinned here is the rule that keeps that from happening — the height
 * comes from the character at the caret and is capped by the font size, never from the line — plus
 * the fact that the built-in caret is switched off when the editor paints its own.
 */
class EditorCaretTest {

    private val fontSizePx = 17f

    @Test
    fun `a glyph sized box sets the height`() {
        // Robolectric measures a 17 sp character at 20 px — that is the letters, so it is used.
        assertEquals(20f, caretHeight(20f, fontSizePx), 1e-4f)
    }

    @Test
    fun `a line box never reaches the caret`() {
        // The bug: a box that carries the whole line (here twice the line spacing) would make the
        // caret two lines tall. Capped at the font size, it stays a caret.
        val capped = caretHeight(40f, fontSizePx)
        assertEquals(fontSizePx * CARET_MAX_FONT_RATIO, capped, 1e-4f)
        assertEquals(22.1f, capped, 1e-2f)
    }

    @Test
    fun `without a character the font size is the height`() {
        // An empty line has no character to measure.
        assertEquals(fontSizePx * CARET_FALLBACK_FONT_RATIO, caretHeight(null, fontSizePx), 1e-4f)
        assertEquals(fontSizePx * CARET_FALLBACK_FONT_RATIO, caretHeight(0f, fontSizePx), 1e-4f)
    }

    // --- Blinken (Owner-Report 2026-12-11: "der eigene Cursor ... blinkt nicht") ---------------

    @Test
    fun `the caret is lit for half of every period`() {
        // Die Grenzen der Halbxzzeit — 499 noch hell, 500 dunkel, am Periodenende wieder hell.
        assertTrue(caretBlinkVisible(focused = true, hasSelection = false, elapsedMillis = 0L))
        assertTrue(caretBlinkVisible(focused = true, hasSelection = false, elapsedMillis = 499L))
        assertFalse(caretBlinkVisible(focused = true, hasSelection = false, elapsedMillis = 500L))
        assertFalse(caretBlinkVisible(focused = true, hasSelection = false, elapsedMillis = 999L))
        assertTrue(caretBlinkVisible(focused = true, hasSelection = false, elapsedMillis = 1_000L))
        // Und danach wieder von vorn: 1_600 liegt in der dritten Periode bei Phase 600 -> dunkel,
        // 2_400 bei Phase 400 -> hell. Die Phase waehlt den Rest der Periode, zaehlt nicht weiter.
        assertFalse(caretBlinkVisible(focused = true, hasSelection = false, elapsedMillis = 1_600L))
        assertTrue(caretBlinkVisible(focused = true, hasSelection = false, elapsedMillis = 2_400L))
    }

    @Test
    fun `an unfocused field never shows a caret`() {
        // Jeder Zeitpunkt — der Caret haengt am Fokus, nicht an der Phase.
        for (elapsed in listOf(0L, 250L, 499L, 750L, 5_000L)) {
            assertFalse(caretBlinkVisible(focused = false, hasSelection = false, elapsedMillis = elapsed))
        }
    }

    @Test
    fun `a selection replaces the caret`() {
        // Mit markiertem Text zeigt das Feld die Markierung — auch in der hellen Haelfte.
        assertFalse(caretBlinkVisible(focused = true, hasSelection = true, elapsedMillis = 0L))
        assertFalse(caretBlinkVisible(focused = true, hasSelection = true, elapsedMillis = 499L))
    }

    @Test
    fun `the period is one second split in half`() {
        assertEquals(1_000L, CARET_BLINK_PERIOD_MS)
        assertEquals(CARET_BLINK_PERIOD_MS / 2, CARET_BLINK_ON_MS)
    }

    @Test
    fun `the caret stands where the layout puts the cursor`() {
        // getCursorRect reports a zero-width position; the caret takes its edge and adds its own width.
        val rect = caretRect(
            cursor = Rect(30f, 0f, 30f, 40f),
            glyphBox = null,
            baseline = 16f,
            fontSizePx = fontSizePx,
            widthPx = 2f,
        )
        assertEquals(30f, rect.left, 1e-4f)
        assertEquals(32f, rect.right, 1e-4f)
    }

    @Test
    fun `right to left puts the caret on the other edge`() {
        val rect = caretRect(
            cursor = Rect(30f, 0f, 30f, 40f),
            glyphBox = null,
            baseline = 16f,
            fontSizePx = fontSizePx,
            widthPx = 2f,
            isRtl = true,
        )
        assertEquals(28f, rect.left, 1e-4f)
        assertEquals(30f, rect.right, 1e-4f)
    }

    @Test
    fun `the band covers the letters, not the line`() {
        // A 20 px box at a 17 sp font is the letters themselves (the cap of 22.1 px does not bite),
        // so the caret IS that box.
        val letters = caretRect(
            cursor = Rect(0f, 0f, 0f, 40f),
            glyphBox = Rect(0f, 0f, 9f, 20f),
            baseline = 16f,
            fontSizePx = fontSizePx,
            widthPx = 2f,
        )
        assertEquals(0f, letters.top, 1e-3f)
        assertEquals(20f, letters.bottom, 1e-3f)

        // A box that carries the whole line (twice the line spacing) is capped and then centred on
        // the box: the caret stays a caret instead of becoming the line.
        val inflated = caretRect(
            cursor = Rect(0f, 0f, 0f, 40f),
            glyphBox = Rect(0f, 0f, 9f, 40f),
            baseline = 16f,
            fontSizePx = fontSizePx,
            widthPx = 2f,
        )
        assertEquals(fontSizePx * CARET_MAX_FONT_RATIO, inflated.bottom - inflated.top, 1e-3f)
        assertEquals(20f, (inflated.top + inflated.bottom) / 2f, 1e-3f)
    }

    @Test
    fun `without a character the band sits on the baseline`() {
        val rect = caretRect(
            cursor = Rect(0f, 0f, 0f, 40f),
            glyphBox = null,
            baseline = 16f,
            fontSizePx = fontSizePx,
            widthPx = 2f,
        )
        assertEquals(16f - fontSizePx * CARET_ABOVE_BASELINE, rect.top, 1e-3f)
        assertEquals(16f + fontSizePx * CARET_BELOW_BASELINE, rect.bottom, 1e-3f)
    }

    @Test
    fun `the built in caret stays invisible once the editor paints its own`() {
        val caller = SolidColor(Color.Black)
        assertSame(caller, systemCursorBrushFor(false, caller), "ohne eigenen Caret bleibt der Pinsel des Aufrufers")

        val hidden = systemCursorBrushFor(true, caller)
        assertIs<SolidColor>(hidden)
        assertEquals(Color.Transparent, (hidden as SolidColor).value)
    }

    @Test
    fun `a caret is off by default and a hairline wide when configured`() {
        // Upstream behaviour stays: nothing is painted unless the caller asks for it.
        assertEquals(null, HyphenStyleConfig().caret)
        val config = HyphenStyleConfig(caret = CaretStyle())
        assertEquals(2.dp, config.caret?.width)
        assertEquals(null, config.caret?.brush)
    }

    @Test
    fun `an unspecified font size falls back to the editor default`() {
        assertEquals(16.sp, resolvedFontSize(TextUnit.Unspecified, 16.sp))
        assertEquals(TextUnit.Unspecified, resolvedFontSize(TextUnit.Unspecified, TextUnit.Unspecified))
        assertEquals(16.sp, resolvedFontSize(0.sp, 16.sp))
        assertEquals(22.sp, resolvedFontSize(22.sp, 16.sp))
    }
}
