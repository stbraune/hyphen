package com.denser.hyphen.ui.internal

import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.StyleSets
import com.denser.hyphen.state.HyphenTextState

internal object HyphenOffsetMapper {
    /**
     * @param bulletGlyph [com.denser.hyphen.ui.style.HyphenStyleConfig.bulletGlyph] of the editor: a set glyph makes the
     *   checklist placeholder one character longer (see [checkboxPlaceholder]), which changes how much visible
     *   length six source characters cost.
     */
    fun toVisual(originalOffset: Int, state: HyphenTextState, bulletGlyph: String? = null): Int {
        val hasHeadingAnchor = state.spans.any { it.start == 0 && it.style in StyleSets.allHeadings }
        var visualOffset = originalOffset + (if (hasHeadingAnchor) 1 else 0)

        val checkboxes = state.spans
            .filter { it.style is MarkupStyle.CheckboxUnchecked || it.style is MarkupStyle.CheckboxChecked }
            .sortedBy { it.start }

        for (cb in checkboxes) {
            if (cb.start < originalOffset) {
                val charsBeforePrefix = (originalOffset - cb.start).coerceAtMost(6)
                // Six source characters cost two visible ones — three when the marker glyph is drawn in front
                // of them. Everything behind a checklist line shifts by that difference, so it has to be exactly
                // the number the renderer used (checkboxPlaceholderLength), or every later span lands wrong.
                val visualPrefix = checkboxPlaceholderLength(usableBulletGlyph(bulletGlyph))
                if (charsBeforePrefix >= 6) {
                    visualOffset -= 6 - visualPrefix
                } else if (charsBeforePrefix >= 3) {
                    visualOffset -= (charsBeforePrefix - 1)
                } else {
                    visualOffset -= charsBeforePrefix
                }
            }
        }

        val blockquotes = state.spans
            .filter { it.style is MarkupStyle.Blockquote }
            .sortedBy { it.start }

        for (bq in blockquotes) {
            if (bq.start < originalOffset) {
                val sourceText = state.textFieldState.text.toString()
                val prefixLen = if (bq.start + 1 < sourceText.length && 
                    (sourceText[bq.start + 1] == ' ' || sourceText[bq.start + 1] == '\u00A0')) 2 else 1
                
                val charsBeforePrefix = (originalOffset - bq.start).coerceAtMost(prefixLen)
                visualOffset -= (charsBeforePrefix - 1).coerceAtLeast(0)
            }
        }

        val mentions = state.spans
            .filter { it.style is MarkupStyle.Mention }

        val sourceText = state.textFieldState.text.toString()
        for (m in mentions) {
            if (originalOffset >= m.start) {
                val charAtStart = sourceText.getOrNull(m.start)
                if (charAtStart == '@' || charAtStart == '#' || charAtStart == '{') {
                    visualOffset += 1
                }
            }
        }

        return visualOffset
    }
}