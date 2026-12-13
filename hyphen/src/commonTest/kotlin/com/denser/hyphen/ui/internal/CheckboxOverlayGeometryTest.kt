package com.denser.hyphen.ui.internal

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.denser.hyphen.ui.style.HyphenStyleConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * The two gaps of a checklist line — marker point to checkbox, checkbox to label — have to be the
 * SAME (owner picture, 2026-12-13), and they are: [checkboxOverlayX] puts the overlay's centre on
 * the midpoint of the measured room, so the rule cannot depend on a font metric.
 *
 * These pins cover that invariant over a range of rooms and widths (including a 1.4× system font
 * scale, where the room grows but the dp-sized overlay does not), the untouched upstream look
 * without a marker glyph, and the label-edge probe — including the empty line, whose room would
 * otherwise be measured to the wrong edge.
 */
class CheckboxOverlayGeometryTest {

    /** The overlay's centre after placement — the only thing the gaps depend on. */
    private fun centre(x: Int, overlayWidth: Int) = x + overlayWidth / 2f

    @Test
    fun `the overlay centre lands on the middle of the measured room`() {
        // Vesta-Messung (Robolectric nativ, Dichte 1, 17 sp): Glyphe rechts bei 10 dp, Label ab
        // 45,2 dp, Overlay 48 dp breit.
        val x = checkboxOverlayX(slotStart = 10f, labelStart = 45.2f, overlayWidth = 48, centered = true)
        assertEquals(4, x) // round((10 + 45.2) / 2 - 24) = round(3.6) = 4
        assertEquals(28f, centre(x, 48), 0.5f) // == (10 + 45.2) / 2 = 27.6
    }

    @Test
    fun `both gaps are equal - whatever the room and the box`() {
        // Der eigentliche Vertrag: nicht die Zahl, sondern die GLEICHHEIT. Ueber viele Raume und
        // Kastenbreiten geprueft, damit niemand auf eine einzelne Messung setzt. Toleranz 1 px:
        // die Platzierung rechnet in ganzen Pixeln, jede Seite darf also eine halbe Rundung
        // abreissen.
        val overlayWidths = listOf(18, 24, 40, 48)
        val rooms = listOf(20f to 55.2f, 10f to 45.2f, 0f to 35.2f, 6f to 62f, 12f to 120f)
        rooms.forEach { (start, end) ->
            overlayWidths.forEach { width ->
                val x = checkboxOverlayX(start, end, width, centered = true)
                val mid = centre(x, width)
                assertEquals((start + end) / 2f, mid, 0.5f, "Raum [$start..$end], Kasten $width")
                assertTrue(
                    mid - start <= end - mid + 1f && end - mid <= mid - start + 1f,
                    "Raum [$start..$end], Kasten $width: links ${mid - start} != rechts ${end - mid}",
                )
            }
        }
    }

    @Test
    fun `the rule survives a font scale change`() {
        // Bei 1,4× Schriftscale waechst der RAUM (Schriftmetric), das Kasten-Ziel bleibt in dp —
        // genau deshalb darf keine Dp-Konstante in dieser Rechnung stehen.
        val scale = 1.4f
        val start = 10f * scale
        val end = 45.2f * scale
        val overlayWidth = (48 * scale).toInt()
        val x = checkboxOverlayX(start, end, overlayWidth, centered = true)
        assertEquals((start + end) / 2f, centre(x, overlayWidth), 0.5f)
    }

    @Test
    fun `a room narrower than the box still gets a centred box`() {
        // Enger Raum als das 48-dp-Ziel, und dazu noch nah an der linken Kante: das Overlay darf
        // BOTHEN ends ueber die Textflaeche hinaus — gezeichnet ist nur die Mitte. Eine Klammierung
        // auf 0 wuerde die Ungleichheit genau hier zurueckbringen.
        val x = checkboxOverlayX(slotStart = 10f, labelStart = 26f, overlayWidth = 48, centered = true)
        assertEquals(18f, centre(x, 48), 0.5f) // == (10 + 26) / 2
        assertTrue(x < 0, "das Overlay darf links der Glyphe beginnen: x=$x")
    }

    @Test
    fun `without a marker glyph the overlay keeps sitting at the line start`() {
        // Upstream-Vertrag: ohne `bulletGlyph` ist die Zentrierung AUS — der Aufrufer sieht
        // wieder genau das, was er vorher sah.
        assertEquals(0, checkboxOverlayX(slotStart = 0f, labelStart = 45.2f, overlayWidth = 48, centered = false))
        assertEquals(10, checkboxOverlayX(slotStart = 10f, labelStart = 45.2f, overlayWidth = 48, centered = false))
    }

    @Test
    fun `the placement may reach past the line start`() {
        // Bewusst KEINE Klammierung: ein negatives x legt nur die transparenten Rander des Overlays
        // ausserhalb des Editors — die sichtbare Kastenflaeche bleibt in ihrer Mitte, und eine
        // Klammierung wuerde genau auf kurzen Zeilen wieder schiefer stellen.
        val x = checkboxOverlayX(slotStart = 0f, labelStart = 20f, overlayWidth = 48, centered = true)
        assertTrue(x < 0, "x=$x")
        assertEquals(10f, centre(x, 48), 0.5f)
    }

    @Test
    fun `the room is what the two dials measure - and only the slot dial widens it`() {
        // Gemessener Befund (Vesta-Probe, Dichte 1): `bulletTextGap` schiebt Glyphe UND Platzhalter
        // gleich weit nach rechts — der RAUM bleibt derselbe. `checkboxTextGap` weitet ihn um das
        // Doppelte des Reglers (zwei Platzhalterzeichen). Genau das ist es, was der Owner am
        // Geraet sieht: der erste Regler entscheidet ueber normale Aufzaehlungen, der zweite hier
        // ueber die Weite beider Kaestchen-Abstaende.
        val roomWithoutGlyphGap = 41.2f - 6f // Glyphe rechts 6, Label ab 41.2 (Regler 0 dp)
        val roomWithGlyphGap = 45.2f - 10f // Glyphe rechts 10, Label ab 45.2 (bulletTextGap 4 dp)
        assertEquals(roomWithoutGlyphGap, roomWithGlyphGap, 0.01f)

        val roomWithSlotGap = checkboxRoomWidth(HyphenStyleConfig(checkboxTextGap = 8.dp))
        assertTrue(roomWithSlotGap > roomWithoutGlyphGap, "der Slot-Regler weitet den Raum")
    }

    /** Der Raum in Zeichenbreite: zwei Platzhalter + ihre Laufweite — die Groesse, die der Regler sieht. */
    private fun checkboxRoomWidth(config: HyphenStyleConfig): Float {
        val style = checkboxSlotLetterSpacing(config, androidx.compose.ui.text.TextStyle(fontSize = 17.sp))
        // Ein Leerzeichen ist gemessen 4 dp breit bei 17 sp; die Laufweite kommt obendrauf.
        return 2 * (4f + style.value * 17f)
    }

    @Test
    fun `the label edge is the character behind the placeholder`() {
        // Drei Platzhalterzeichen (Glyphe + zwei Leerzeichen), Label ab Zeichen 3.
        val edge = checkboxLabelEdge(placeholderStart = 0, placeholderLength = 3, textLength = 12)
        assertEquals(3, edge.index)
        assertFalse(edge.edgeIsRight)
    }

    @Test
    fun `an empty checklist line measures the right edge of the last placeholder`() {
        // `- [ ]` ohne Text: der sichtbare Text endet mit dem Platzhalter — es gibt kein Zeichen
        // dahinter. Ein `.left` eines gecloampften Index haelt den Raum halbiert und zoeg das
        // Kaestchen auf den Punkt.
        val edge = checkboxLabelEdge(placeholderStart = 0, placeholderLength = 3, textLength = 3)
        assertEquals(2, edge.index)
        assertTrue(edge.edgeIsRight)
    }

    @Test
    fun `the label edge follows a placeholder that starts behind the marker`() {
        // Zeile mit Einrueckung oder vorangehenden Overlays: der Platzhalter beginnt nicht bei 0.
        val edge = checkboxLabelEdge(placeholderStart = 4, placeholderLength = 2, textLength = 20)
        assertEquals(6, edge.index)
        assertFalse(edge.edgeIsRight)
    }
}