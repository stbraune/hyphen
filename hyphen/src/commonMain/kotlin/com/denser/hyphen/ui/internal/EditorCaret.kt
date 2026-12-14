package com.denser.hyphen.ui.internal

import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.isSpecified

/**
 * The caret of the editor: where it stands, how tall and how wide it is — as plain functions over
 * numbers the text layout already provides.
 *
 * **Why this exists.** The caret built into `BasicTextField` follows the metrics of the current
 * line, so a large [TextStyle.lineHeight] makes it as tall as the whole line box: at twice the
 * line spacing that is a bar two lines high (an owner report from Vesta, 2026-12-11). There is no
 * knob for its size — the public surface offers only `cursorBrush`, i.e. the colour — so an editor
 * that wants a caret fitted to the letters has to paint it itself. Everything decided here is a
 * pure function of measured values, so the rule can be tested without rendering anything, and the
 * drawing layer keeps nothing but plugging numbers in.
 */

/**
 * How much taller than the font size the caret may become when the box of the character at its
 * position sets the height.
 *
 * The cap is there because a platform is not required to report a glyph-sized box: on some backends
 * the box of a character carries the entire line, leading included — exactly the value that makes
 * the built-in caret look enormous. Clamping to a ratio of the font size keeps the caret in the
 * range an editor caret lives in (about the height of the letters) whatever the layout reports.
 */
internal const val CARET_MAX_FONT_RATIO = 1.3f

/** The height used when there is no character to measure (an empty line, or the very end of text). */
internal const val CARET_FALLBACK_FONT_RATIO = 1.0f

/** The share of the caret above the baseline when no character box is available. */
internal const val CARET_ABOVE_BASELINE = 0.8f

/** The share below the baseline — it and [CARET_ABOVE_BASELINE] add up to `1f`. */
internal const val CARET_BELOW_BASELINE = 0.2f

/** Where a caret is drawn, in the coordinates of the text layout (before scrolling is applied). */
internal data class CaretRect(val left: Float, val top: Float, val right: Float, val bottom: Float)

/**
 * How much of the letter spacing behind the caret the platform paints in FRONT of the character
 * that follows, without its own cursor positions knowing about it.
 *
 * Letter spacing is a gap between characters. Where a spaced run ends, the platform hands out that
 * gap as two halves: the character at the end of the run keeps half of it in its advance, the
 * character behind gets the other half in front of its ink — while `getCursorRect` (and the line's
 * right edge) still report the position WITHOUT that second half. A caret at such a position would
 * therefore stand half a spacing left of where the next letter is painted: on an EMPTY checklist
 * line that is exactly the room reserved for the checkbox, so the bar stood in the middle of the
 * checkbox's slot instead of on the letters (owner report from Vesta, 2026-12-14; measured on a
 * device at two different spacings — 12.3 px of spacing cost 13 px, 43.7 px cost 23 px).
 *
 * Half, because that is the share the position model leaves out; nothing else about it is tuned.
 */
internal const val CARET_TRAILING_SPACING_SHARE = 0.5f

/**
 * The room the platform paints in front of the character behind a letter-spaced run.
 *
 * @param letterSpacingPx the letter spacing the character IN FRONT of the caret carries, in px —
 *   `0f` for ordinary text, where the caret already stands on the letters.
 */
internal fun caretTrailingSpacingPx(letterSpacingPx: Float): Float = letterSpacingPx * CARET_TRAILING_SPACING_SHARE

/**
 * The letter spacing of the character in front of the caret, in em — the ONE character that can
 * push the caret off the letters: a checklist placeholder or a list marker.
 *
 * Only characters this library styles itself carry letter spacing, so the question is where the
 * caret stands inside a placeholder: right behind the MARKER glyph it inherits the marker's gap
 * ([bulletGlyphLetterSpacing]), anywhere else inside the slot it inherits the SLOT spacing
 * ([checkboxSlotLetterSpacing]). Everywhere else — ordinary text, the end of a plain line — there
 * is nothing to add and the result is `0f`, so those carets do not move at all.
 *
 * @param visualIndex the caret's position in the visible text.
 * @param placeholderStarts the visible index of the first character of every checklist placeholder,
 *   as the renderer laid them out ([HyphenOffsetMapper.toVisual] per checkbox span).
 * @param placeholderLength [checkboxPlaceholderLength] of that placeholder.
 */
internal fun letterSpacingBeforeCaretEm(
    visualIndex: Int,
    placeholderStarts: List<Int>,
    placeholderLength: Int,
    slotSpacingEm: Float,
    markerSpacingEm: Float?,
): Float {
    if (visualIndex <= 0) return 0f
    val previous = visualIndex - 1
    // The marker glyph is NOT part of the room (see [checkboxSlotStyleOffset]) — without a glyph
    // the first placeholder character IS slot, so nothing may be read as a marker there.
    val slotOffset = checkboxSlotStyleOffset(placeholderLength)
    for (start in placeholderStarts) {
        val end = start + placeholderLength
        // The character in front of the caret has to be INSIDE the placeholder; anything behind it
        // is ordinary text again (and gets no correction).
        if (previous in start until end) {
            return if (previous < start + slotOffset) markerSpacingEm ?: 0f else slotSpacingEm
        }
    }
    return 0f
}

/**
 * How tall the caret is for a character box of [boxHeight] px at a font size of [fontSizePx].
 *
 * The measured box wins as long as it stays within [CARET_MAX_FONT_RATIO] of the font; beyond that
 * (a line box, not a glyph) the font size decides. Without a box — nothing to measure at this
 * position — the font size itself is the height.
 */
internal fun caretHeight(boxHeight: Float?, fontSizePx: Float): Float =
    if (boxHeight != null && boxHeight > 0f) {
        minOf(boxHeight, fontSizePx * CARET_MAX_FONT_RATIO)
    } else {
        fontSizePx * CARET_FALLBACK_FONT_RATIO
    }

/**
 * The rectangle of the editor's own caret.
 *
 * @param cursor the caret rectangle the layout reports for this position
 *   (`TextLayoutResult.getCursorRect`); its horizontal edge is exactly where the built-in caret
 *   stands, so the x is not recomputed here — end of line, bidi and right-to-left come from the
 *   platform. Its HEIGHT is deliberately ignored: that is the line box, and this is the bug.
 * @param glyphBox the box of the character at that position ([TextLayoutResult.getBoundingBox]),
 *   or `null` when there is none.
 * @param baseline the baseline of the line (`TextLayoutResult.getLineBaseline`).
 * @param fontSizePx the font size of the editor in px.
 * @param widthPx the caret width — thin, a couple of dp.
 * @param isRtl puts the caret on the left edge of [cursor] instead of the right one.
 * @param trailingSpacingPx the letter spacing of the character in front of the caret; see
 *   [caretTrailingSpacingPx] for why half of it is added along the reading direction.
 */
internal fun caretRect(
    cursor: Rect,
    glyphBox: Rect?,
    baseline: Float,
    fontSizePx: Float,
    widthPx: Float,
    isRtl: Boolean = false,
    trailingSpacingPx: Float = 0f,
): CaretRect {
    val height = caretHeight(glyphBox?.height?.takeIf { it > 0f }, fontSizePx)
    val top: Float
    val bottom: Float
    if (glyphBox != null && glyphBox.height > 0f) {
        // Around the middle of the character box: the caret covers the letters, not the line.
        val middle = (glyphBox.top + glyphBox.bottom) / 2f
        top = middle - height / 2f
        bottom = middle + height / 2f
    } else {
        top = baseline - height * CARET_ABOVE_BASELINE
        bottom = baseline + height * CARET_BELOW_BASELINE
    }
    val shift = caretTrailingSpacingPx(trailingSpacingPx)
    // Along the reading direction: right-to-left the gap is on the left edge instead.
    val left = if (isRtl) cursor.right - widthPx - shift else cursor.left + shift
    return CaretRect(left, top, left + widthPx, bottom)
}

/**
 * The blink cycle of the caret in milliseconds — half a period lit, half dark.
 *
 * A caret that stands still reads as a broken field (owner report from Vesta, 2026-12-11: "er
 * blinkt nicht"); half a second each way is the rhythm every text field uses.
 */
internal const val CARET_BLINK_PERIOD_MS = 1_000L

/** How long the caret stays lit inside one [CARET_BLINK_PERIOD_MS]. */
internal const val CARET_BLINK_ON_MS = 500L

/**
 * Whether the caret is drawn at [elapsedMillis] into its blink cycle.
 *
 * Two conditions come before the rhythm, and they are the ones that matter to a user: an
 * unfocused field has no caret at all, and a field with a SELECTION paints the highlight instead
 * of a blinking bar. Everything after that is arithmetic — the phase inside the period, wrapped so
 * a negative or oversized [elapsedMillis] behaves like the one before it.
 *
 * The blink itself (who keeps drawing frames, and how the value reaches the paint) is not here on
 * purpose: this is the whole rule, testable without rendering.
 */
internal fun caretBlinkVisible(focused: Boolean, hasSelection: Boolean, elapsedMillis: Long): Boolean {
    if (!focused || hasSelection) return false
    val phase = ((elapsedMillis % CARET_BLINK_PERIOD_MS) + CARET_BLINK_PERIOD_MS) % CARET_BLINK_PERIOD_MS
    return phase < CARET_BLINK_ON_MS
}

/**
 * The brush `BasicTextField` gets for its own caret.
 *
 * When [com.denser.hyphen.ui.style.HyphenStyleConfig.caret] is configured the editor paints the
 * caret itself, and the built-in one has to stay invisible — a fully transparent brush, because
 * `cursorBrush` has no "off" value and painting nothing is exactly that. Without a configured caret
 * the caller's brush passes through unchanged: an editor that does not ask for this looks exactly
 * as it did before.
 */
internal fun systemCursorBrushFor(caretConfigured: Boolean, callerBrush: Brush): Brush =
    if (caretConfigured) SolidColor(Color.Transparent) else callerBrush

/**
 * The font size of [style], or [fallback] when it is unspecified.
 *
 * The caret needs a number to work with; `TextUnit.Unspecified` (or a zero value) means "whatever
 * the platform default is", and guessing the platform default is worse than the editor's own
 * fallback size.
 */
internal fun resolvedFontSize(style: TextUnit, fallback: TextUnit): TextUnit =
    if (style.isSpecified && style.value > 0f) style else fallback