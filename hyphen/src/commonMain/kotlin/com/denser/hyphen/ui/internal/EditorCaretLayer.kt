package com.denser.hyphen.ui.internal

import androidx.compose.foundation.ScrollState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.state.HyphenTextState
import com.denser.hyphen.ui.style.HyphenStyleConfig

/** The font size assumed when the editor's style does not carry one — the library default is 16 sp. */
internal val CARET_FALLBACK_FONT_SIZE = 16.sp

/**
 * Paints the editor's own caret ([HyphenStyleConfig.caret]) at the position the text layout reports.
 *
 * **The position is not invented here.** [TextLayoutResult.getCursorRect] is what the platform uses
 * to stand the built-in caret, including end of line, bidi and right-to-left; only its HEIGHT is
 * ignored (that is the line box — see [caretRect]). The index handed to it is a VISUAL one: the
 * source selection goes through [HyphenOffsetMapper.toVisual], the very mapping the checkboxes,
 * links and mentions are placed with, so the caret never lands on a collapsed Markdown prefix.
 *
 * **Scrolling** is applied the same way as for every other overlay of this editor (`- scrollY`):
 * the coordinates come from the unscrolled layout, the drawing happens in the viewport.
 *
 * **Blinking** comes from [blinkElapsedMillis], a draw-time read of the running blink animation
 * (see [caretBlinkVisible]). It is a parameter rather than something created here because a Modifier
 * factory cannot be a composable — and because reading it inside `drawWithContent` keeps the blink
 * off the recomposition path: the animation invalidates drawing, nothing else.
 */
internal fun Modifier.drawEditorCaret(
    state: HyphenTextState,
    textLayoutResult: () -> TextLayoutResult?,
    textStyle: TextStyle,
    styleConfig: HyphenStyleConfig,
    scrollState: ScrollState,
    isFocused: Boolean,
    readOnly: Boolean,
    brush: Brush,
    blinkElapsedMillis: () -> Long,
): Modifier = this.drawWithContent {
    drawContent()
    val layout = textLayoutResult() ?: return@drawWithContent
    val caret = styleConfig.caret ?: return@drawWithContent
    val selection = state.selection
    // ONE rule decides whether the caret is drawn — [caretBlinkVisible]: focused, editable, no
    // selection, and inside the lit half of its blink cycle. The elapsed time is read HERE (draw
    // time), so the animation drives repaints without recomposing anything.
    if (!caretBlinkVisible(
            focused = isFocused && !readOnly,
            hasSelection = selection.start != selection.end,
            elapsedMillis = blinkElapsedMillis(),
        )
    ) return@drawWithContent
    val glyph = usableBulletGlyph(styleConfig.bulletGlyph)

    val visibleLength = layout.layoutInput.text.length
    val sourceLength = state.textFieldState.text.length
    val visualIndex = HyphenOffsetMapper
        .toVisual(state.selection.end.coerceIn(0, sourceLength), state, glyph)
        .coerceIn(0, visibleLength)

    val cursor = layout.getCursorRect(visualIndex)
    // The box of the character at (or right before) the caret sets how tall the caret is; an empty
    // line has none and falls back to the font size.
    val glyphBox = if (visibleLength > 0) {
        layout.getBoundingBox(visualIndex.coerceIn(0, visibleLength - 1))
    } else {
        null
    }
    val baseline = layout.getLineBaseline(layout.getLineForOffset(visualIndex))

    val fontSizePx = resolvedFontSize(textStyle.fontSize, CARET_FALLBACK_FONT_SIZE)
        .value * fontScale * density
    val isRtl = layout.layoutInput.layoutDirection == LayoutDirection.Rtl
    // A caret that stands behind a letter-spaced character (the checkbox slot, a marker glyph) has
    // to be pushed by the share of that spacing the platform paints in front of the next character
    // — otherwise it lands in the middle of the reserved room instead of on the letters.
    val placeholderStarts = state.spans
        .filter { it.style is MarkupStyle.CheckboxUnchecked || it.style is MarkupStyle.CheckboxChecked }
        .map { HyphenOffsetMapper.toVisual(it.start, state, styleConfig.bulletGlyph).coerceIn(0, visibleLength) }
    val spacingBeforeEm = letterSpacingBeforeCaretEm(
        visualIndex = visualIndex,
        placeholderStarts = placeholderStarts,
        placeholderLength = checkboxPlaceholderLength(glyph),
        slotSpacingEm = checkboxSlotLetterSpacing(styleConfig, textStyle).value,
        markerSpacingEm = bulletGlyphLetterSpacing(styleConfig, textStyle)?.value,
    )
    val rect = caretRect(
        cursor = cursor,
        glyphBox = glyphBox,
        baseline = baseline,
        fontSizePx = fontSizePx,
        widthPx = with(this) { caret.width.toPx() },
        isRtl = isRtl,
        trailingSpacingPx = spacingBeforeEm * fontSizePx,
    )

    drawRect(
        brush = brush,
        topLeft = Offset(rect.left, rect.top - scrollState.value),
        size = Size(rect.right - rect.left, rect.bottom - rect.top),
    )
}