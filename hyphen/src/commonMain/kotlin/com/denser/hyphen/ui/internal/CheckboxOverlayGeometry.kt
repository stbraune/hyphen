package com.denser.hyphen.ui.internal

import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/**
 * The drawing scale of the checkbox overlay, and the ONE measured constant this package carries.
 *
 * Both live here — next to the rule that uses them — because they are two halves of one sentence:
 * the overlay is drawn scaled down ([CHECKBOX_DRAW_SCALE]), and the square inside it is NOT exactly
 * in the middle of the widget's own layout box (see [CHECKBOX_INK_CENTRE_SHIFT_DP]). Anything that
 * places the overlay has to know both, so neither may be recomputed somewhere else.
 */
internal const val CHECKBOX_DRAW_SCALE = 0.85f

/** The scale [com.denser.hyphen.ui.checkbox.InlineCheckbox] draws at: its own size relative to 16 sp. */
internal fun checkboxScaleFactor(fontSize: TextUnit): Float {
    val fontSizeSp = (fontSize.takeIf { it.isSp } ?: 16.sp).value
    return CHECKBOX_DRAW_SCALE * fontSizeSp / 16f
}

/**
 * How far LEFT of its layout box's centre the visible square sits, in dp of the UNSCALED box.
 *
 * MEASURED, not assumed — and the assumption it replaces is exactly what went wrong before
 * (owner screenshots 2026-12-14 13:41/13:46: centring the box centred nothing visible). The old rule
 * put the box's centre on the room midpoint and the pin behind it measured the 24 dp touch target,
 * which IS centred — so the test was green while the square stood ~5 px left of centre on the device.
 *
 * The measurement (S24, density override 280 → 1.75 px/dp, font scale 0.8, 17 sp editor font →
 * 23.8 px, line `•␣␣Eier …`): text origin 38.0 px (the point's ink [44..52] fills the right part of
 * its 14.0 px advance), so the measured room runs 38.0 + 14.0 = 52.0 to 38.0 + 74.5 = 112.5 px —
 * those are the Robolectric bounding boxes (10.0 / 53.2 dp at 17 sp = 0.588 / 3.129 em) scaled to the
 * device's text size, and they agree with the ink: the label glyph starts 1.5 px behind its box.
 * The rule put the box centre at the room midpoint 82.25 px; the square's ink measured
 * [61.5..93] → centre 77.2 px. Difference 5.05 px, unscaled by the drawing scale (0.903) and the
 * density (1.75): **3.2 dp**.
 *
 * It is a property of the widget's drawing, not of a room or a font size, so it is stated once here
 * and multiplied by the scale where it is used ([checkboxInkCentreShiftPx]).
 */
internal const val CHECKBOX_INK_CENTRE_SHIFT_DP = 3.2f

/** The same shift in pixels: unscaled dp × the drawing scale × the screen density. */
internal fun checkboxInkCentreShiftPx(fontSize: TextUnit, densityPxPerDp: Float): Float =
    CHECKBOX_INK_CENTRE_SHIFT_DP * checkboxScaleFactor(fontSize) * densityPxPerDp

/**
 * How far BELOW the middle of the line box the centre of the visible square has to stand.
 *
 * The vertical half of the same lesson as [CHECKBOX_INK_CENTRE_SHIFT_DP] — and measured the same
 * way (owner screenshots, 2026-12-14 14:15, S24: density override 280 → 1.75 px/dp, system font
 * scale 0.8, 17 sp editor font → 23.8 px of type). Seven checklist lines were measured from the
 * picture: the square's ink centre sat at 357 / 405 / 453 / 501 / 549 / 693 / 741 px and the ink
 * centre of the letters beside it 5 to 7 px LOWER (mean +6.5 px).
 *
 * The square stood where the rule puts it — the middle of the LINE BOX — and that is not where the
 * eye reads a line of text: with an editor that sets a generous line height (Vesta's notes editor:
 * 34 sp over 17 sp) the letters sit low in their box, so a box centred on the box floats above
 * them. The same
 * picture proves it independently: the caret is centred on the glyph box and measured 789.5 px on a
 * line whose square measured 789.0 — both at the line-box middle, both above the letters.
 *
 * +6.5 px of 23.8 px is **0.25 em**, and that is where it belongs typographically too: half the
 * x-height of the default fonts (Roboto's is ≈ 0.53 em) — the middle of the letters' ink. So the
 * correction is stated as an em fraction, never as a pixel or dp value: it grows with the font size
 * and with the system font scale on its own.
 */
internal const val CHECKBOX_INK_BELOW_LINE_CENTRE_EM = 0.25f

/**
 * The correction in pixels: [CHECKBOX_INK_BELOW_LINE_CENTRE_EM] × the font size IN PIXELS.
 *
 * The editor's font size is an sp value; what the placement needs is the size the layout actually
 * drew — that is [fontScale] (see [checkboxLayoutFontScale]).
 */
internal fun checkboxInkBelowLineCentrePx(fontSize: TextUnit, fontScale: Float): Float =
    CHECKBOX_INK_BELOW_LINE_CENTRE_EM * (fontSize.takeIf { it.isSp } ?: 16.sp).value * fontScale

/**
 * The scale the layout applied to sp values — density × system font scale — read FROM THE LAYOUT.
 *
 * A checkbox overlay is placed inside `SubcomposeLayout`, where composition locals are out of reach
 * (the density has to be read one level up for exactly that reason), and what matters here is not
 * the density alone but the size the platform finally drew: on a device with a 0.8 font scale every
 * correction has to shrink by the same 0.8.
 *
 * The style's line height and the line box the layout reports are the same quantity in two units,
 * so their ratio IS that scale. Without a line height in the style there is nothing to compare
 * against and the caller's density is the fallback — the pre-font-scale world.
 */
internal fun checkboxLayoutFontScale(
    styleLineHeight: TextUnit,
    measuredLineHeightPx: Float,
    fallbackDensity: Float,
): Float = if (styleLineHeight.isSp && styleLineHeight.value > 0f && measuredLineHeightPx > 0f) {
    measuredLineHeightPx / styleLineHeight.value
} else {
    fallbackDensity
}

/**
 * Where a checklist line's checkbox overlay stands vertically: the middle of the line box, pulled
 * down to the letters by [checkboxInkBelowLineCentrePx].
 *
 * `0f` — the default — is exactly what every caller had before (the box centred in the line), so
 * nothing changes for an editor that does not ask for this.
 */
internal fun checkboxOverlayY(
    lineTop: Int,
    lineHeight: Int,
    overlayHeight: Int,
    inkBelowPx: Float = 0f,
): Int = (lineTop + (lineHeight - overlayHeight) / 2f + inkBelowPx).roundToInt()

/**
 * Where a checklist line's checkbox overlay stands, and which measured edge marks the start of its
 * label. Two pure functions — every input is measured from the text layout, nothing here guesses a
 * dp value (see [checkboxOverlayX]).
 */

/**
 * The problem this solves (owner picture, 2026-12-13): the two gaps of a checklist line must be the
 * SAME.
 *
 * A checklist prefix (`- [ ] `) is replaced by placeholder characters in the visible text and the
 * checkbox is an overlay placed over them ([com.denser.hyphen.ui.checkbox.InlineCheckbox]). Two
 * independent dials shape that line — [com.denser.hyphen.ui.style.HyphenStyleConfig.bulletTextGap]
 * letter-spaces the marker glyph, [com.denser.hyphen.ui.style.HyphenStyleConfig.checkboxTextGap]
 * widens the two placeholder characters — and the overlay used to be pinned to the RIGHT EDGE of
 * the glyph. Those dials therefore produced two unrelated gaps: point-to-box and box-to-text could
 * never be equalised by turning a number, because the room between the two is a FONT metric (the
 * advance of two blanks plus their letter spacing) while the overlay is sized in dp — so any value
 * that looked right at one font size was wrong at the next.
 *
 * ## The rule here
 *
 * [com.denser.hyphen.ui.checkbox.InlineCheckbox] centres everything it draws in the one box it
 * reports, so placing it means choosing a single number: the x of its left edge. Choose it so that
 * the box's CENTRE lands on the MIDPOINT of the room between the two measured edges (marker glyph's
 * right edge, label's left edge) and both gaps are equal BY CONSTRUCTION — at any font size, any
 * system font scale, in any font:
 *
 * ```text
 *   point |<- g ->|        box        |<- g ->| label      g = (room - overlay) / 2 on BOTH sides
 *         glyphRight          mid           labelLeft
 *                 x ------------+--------------
 *                          mid - width / 2
 * ```
 *
 * Letter spacing stays paint-time only, so line lengths, the offset mapper, cursor mapping and the
 * copy path are untouched by this.
 *
 * **The one correction:** the midpoint above is the midpoint of the box, and the square inside the
 * box is not in its middle — [CHECKBOX_INK_CENTRE_SHIFT_DP] (measured on a device) says how far left
 * of it the ink sits. [inkShiftPx] moves the box right by exactly that much, so the midpoint of the
 * ROOM becomes the midpoint of the SQUARE. Default 0 keeps every other caller — and the upstream
 * look — as it was.
 *
 * Measured in Vesta (Robolectric NATIVE, density 1, 17 sp editor font, one line `- [ ] milcha`):
 * the room is 35.2 dp at `checkboxTextGap = 0` and 43.2 dp at 8 dp — two dp of room per dp of dial.
 * The overlay measures 48 dp wide (the Material minimum touch target), so it deliberately reaches
 * past both edges: only its centre has to sit on the midpoint, the rest is transparent. That is why
 * the result is NOT clamped at zero either — a clamp would push the box back off-centre exactly on
 * the short lines where the room starts close to the editor's left edge.
 */
internal fun checkboxOverlayX(
    slotStart: Float,
    labelStart: Float,
    overlayWidth: Int,
    centered: Boolean,
    inkShiftPx: Float = 0f,
): Int {
    if (!centered) return slotStart.roundToInt()
    val roomMidpoint = (slotStart + labelStart) / 2f
    return (roomMidpoint - overlayWidth / 2f + inkShiftPx).roundToInt()
}

/**
 * Which character's bounding box marks the start of a checklist line's label.
 *
 * @param placeholderStart the visual index of the prefix placeholder's first character — the marker
 *   glyph when one is drawn, the first blank otherwise (that is what [transformedIndex] resolves to
 *   for a checkbox span).
 * @param placeholderLength [checkboxPlaceholderLength]: the placeholder's own length, so this can
 *   never drift from the characters the renderer actually wrote.
 * @param textLength the length of the laid out (visible) text.
 *
 * A line whose label is EMPTY ends with the placeholder itself and has no character behind it to
 * measure: then [LabelEdge.edgeIsRight] is set and the caller reads the RIGHT edge of the last
 * placeholder character — the position its first label character would have had. Reading `.left` of
 * a clamped index instead would silently halve the room on every empty checklist line, and the box
 * would drift left onto the marker.
 */
internal fun checkboxLabelEdge(placeholderStart: Int, placeholderLength: Int, textLength: Int): LabelEdge {
    val labelIndex = placeholderStart + placeholderLength
    val safeIndex = labelIndex.coerceIn(0, (textLength - 1).coerceAtLeast(0))
    return if (labelIndex >= textLength) LabelEdge(safeIndex, edgeIsRight = true) else LabelEdge(safeIndex, false)
}

/**
 * A measured edge of a checklist line's room.
 *
 * @property index the character whose bounding box to read.
 * @property edgeIsRight whether that character's RIGHT edge (true — an empty label) or its LEFT
 *   edge (false — the normal case) is where the room ends.
 */
internal data class LabelEdge(val index: Int, val edgeIsRight: Boolean)