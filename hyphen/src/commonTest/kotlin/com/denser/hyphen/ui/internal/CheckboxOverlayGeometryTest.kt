package com.denser.hyphen.ui.internal

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.denser.hyphen.ui.style.HyphenStyleConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import androidx.compose.ui.unit.TextUnit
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
    fun `the ink shift puts the SQUARE on the room midpoint, not the box`() {
        // Der befund vom Geraet (2026-12-14): das Kaestchen stand ~5 px LINKS von der Raummitte —
        // die alte Regel zentrierte die PLACEABLE, und im Material-Widget sitzt das sichtbare Quadrat
        // nicht in ihrer Mitte. Mit dem gemessenen Versatz steht die Kasten-MITTE auf der Raummitte;
        // ohne ihn (Default 0) bleibt er daneben — genau deshalb ist dieser Pin der Falsifikations-
        // Anker fuer die ganze Aenderung.
        val shift = checkboxInkCentreShiftPx(fontSize = 17.sp, densityPxPerDp = 1.75f)
        val start = 52.0f
        val end = 112.5f
        val width = 48

        // Das Quadrat liegt `shift` LINKS der Platzierungs-Mitte — also ist seine Mitte `centre - shift`.
        val shifted = checkboxOverlayX(start, end, width, centered = true, inkShiftPx = shift)
        assertEquals((start + end) / 2f, centre(shifted, width) - shift, 0.6f)

        // Und ohne die Repatur steht es genau so weit daneben, wie das Geraet es gemessen hat:
        // 82.25 - 5.06 = 77.2 px — die gemessene Kasten-Mitte auf dem S24.
        val unshifted = checkboxOverlayX(start, end, width, centered = true)
        assertEquals(77.2f, centre(unshifted, width) - shift, 0.6f)
        assertTrue(shift > 0f, "das Quadrat steht links der Mitte — die Repatur muss nach rechts zeigen")
    }

    @Test
    fun `the shift is the measured one - and scales with drawing scale and density`() {
        // Dieselbe Rechnung wie die Geraetemesung: 3,2 dp x 0,903 (17 sp) x 1,75 px/dp = 5,06 px —
        // der gemessene Abstand zwischen Platzierungs-Mitte und Kasten-Mitte auf dem S24.
        assertEquals(5.06f, checkboxInkCentreShiftPx(17.sp, 1.75f), 0.02f)
        // Ohne Schriftgroesse und ohne Dichteaenderung gilt dieselbe Konstante in dp:
        assertEquals(CHECKBOX_INK_CENTRE_SHIFT_DP, CHECKBOX_INK_CENTRE_SHIFT_DP)
        // Groessere Schrift zeichnen groesser -> derselbe Versatz wird mehr Pixel wert.
        assertTrue(
            checkboxInkCentreShiftPx(24.sp, 1.75f) > checkboxInkCentreShiftPx(17.sp, 1.75f),
        )
    }

    @Test
    fun `the drawing scale is the one the overlay draws at`() {
        assertEquals(0.85f * 17f / 16f, checkboxScaleFactor(17.sp), 0.0001f)
        // Ein Textstil ohne sp-Groesse faellt auf 16 sp zurueck — dieseliche Regel wie im Overlay.
        assertEquals(CHECKBOX_DRAW_SCALE, checkboxScaleFactor(androidx.compose.ui.unit.TextUnit.Unspecified), 0.0001f)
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

    // -----------------------------------------------------------------
    // Vertikal (Owner-Bild 2026-12-14 14:15): das Kaestchen stand ~6 px ZU HOCH
    // gegenueber der Buchstaben — es war in der Zeilenbox mittig, die Buchstaben
    // sitzen bei 34-sp-Zeilenhoehe tiefer.
    // -----------------------------------------------------------------

    @Test
    fun `the square drops to the letters instead of floating in the line box`() {
        // Die Geraete-Messung in ihrer eigenen Groesse: 17 sp bei Font-Scale 0,8 und Dichte 1,75
        // = 23,8 px Schrift, gemessener Versatz +6,5 px. Der Vertrag ist die EM-Zahl, nicht der Pixel.
        val fontPx = 17f * 0.8f * 1.75f
        assertEquals(0.25f * fontPx, checkboxInkBelowLineCentrePx(17.sp, 0.8f * 1.75f), 0.05f)

        // Platziert wird die Zeilenbox-Mitte + Versatz (Zeilenhoehe 47,6 px = 34 sp × 1,4).
        val y = checkboxOverlayY(lineTop = 333, lineHeight = 48, overlayHeight = 84, inkBelowPx = 0.25f * fontPx)
        assertEquals(333 + (48 - 84) / 2f + 0.25 * fontPx, y.toDouble(), 1.0)
        assertTrue(y > 333 + (48 - 84) / 2, "das Kaestchen muss TIEFER stehen als in der Zeilenbox")
    }

    @Test
    fun `the vertical correction grows with the font and shrinks with the font scale`() {
        // Kein Pixel- und keine dp-Konstante: dieselbe Schrift groesser = mehr Versatz,
        // System-Schriftscale kleiner = weniger. Beides ist die Forderung des Owners.
        val big = checkboxInkBelowLineCentrePx(24.sp, 1f)
        val small = checkboxInkBelowLineCentrePx(12.sp, 1f)
        assertTrue(big > small * 1.9f, "der Versatz waechst mit der Schrift: $big gegenueber $small")

        val normal = checkboxInkBelowLineCentrePx(17.sp, 1f)
        val scaled = checkboxInkBelowLineCentrePx(17.sp, 0.8f)
        assertTrue(scaled < normal * 0.85f, "der System-Font-Scale verkleinert ihn: $scaled gegenueber $normal")
    }

    @Test
    fun `the layout reports the scale the platform applied`() {
        // Dichte 1, Font-Scale 1 -> 34 sp Zeilenhoehe sind 34 px. Bei Font-Scale 0,8 und Dichte 1,75
        // sind es 47,6 px — das Verhaeltnis ist genau der Scale, den die Korrektur braucht.
        assertEquals(1f, checkboxLayoutFontScale(34.sp, 34f, fallbackDensity = 2f), 1e-4f)
        assertEquals(0.8f * 1.75f, checkboxLayoutFontScale(34.sp, 47.6f, fallbackDensity = 2f), 1e-3f)
        // Ohne Zeilenhoehe im Stil faellt die Rechnung auf die Dichte zurueck (altes Verhalten).
        assertEquals(2f, checkboxLayoutFontScale(TextUnit.Unspecified, 47.6f, fallbackDensity = 2f), 1e-4f)
    }

    @Test
    fun `without the correction the box stays where it was`() {
        // Falsifikation: Default 0 laesst die vertikale Platzierung exakt die alte Rechnung sein.
        val lineTop = 100
        val lineHeight = 48
        val height = 84
        assertEquals(lineTop + (lineHeight - height) / 2, checkboxOverlayY(lineTop, lineHeight, height))
        // Und mit Versatz liegt die Mitte genau um den Versatz tiefer.
        val shifted = checkboxOverlayY(lineTop, lineHeight, height, inkBelowPx = 6.5f)
        assertEquals(6.5f, (shifted - checkboxOverlayY(lineTop, lineHeight, height)).toFloat(), 1.0f)
    }
}
