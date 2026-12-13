package com.denser.hyphen.ui.internal

import kotlin.math.roundToInt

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
 * Measured in Vesta (Robolectric NATIVE, density 1, 17 sp editor font, one line `- [ ] milcha`):
 * the room is 35.2 dp at `checkboxTextGap = 0` and 43.2 dp at 8 dp — two dp of room per dp of dial.
 * The overlay measures 48 dp wide (the Material minimum touch target), so it deliberately reaches
 * past both edges: only its centre has to sit on the midpoint, the rest is transparent. That is why
 * the result is NOT clamped at zero either — a clamp would push the box back off-centre exactly on
 * the short lines where the room starts close to the editor's left edge.
 */
internal fun checkboxOverlayX(slotStart: Float, labelStart: Float, overlayWidth: Int, centered: Boolean): Int {
    if (!centered) return slotStart.roundToInt()
    val roomMidpoint = (slotStart + labelStart) / 2f
    return (roomMidpoint - overlayWidth / 2f).roundToInt()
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