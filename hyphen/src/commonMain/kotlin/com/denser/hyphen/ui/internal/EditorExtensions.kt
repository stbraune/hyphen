package com.denser.hyphen.ui.internal

import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.ScrollState
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.runtime.Composable
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.denser.hyphen.markdown.MarkdownConstants
import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.StyleSets
import com.denser.hyphen.model.TextRangeWith
import com.denser.hyphen.state.BlockStyleManager
import com.denser.hyphen.state.HyphenTextState
import com.denser.hyphen.ui.style.HyphenStyleConfig

/**
 * The upstream slot spacing (0.8 em) — the default look, kept when no extra gap
 * is configured.
 */
internal const val CHECKBOX_SLOT_BASE_LETTER_SPACING_EM = 0.8f

/**
 * Letter spacing of the two placeholder characters that reserve the room for an
 * overlaid checkbox.
 *
 * A todo line's Markdown prefix (`- [ ] `, six characters) is collapsed to TWO
 * spaces in the visible text and the Material3 checkbox is drawn over them (see
 * [InlineContentHost]). Those two characters are the ONLY lever for the room
 * between checkbox and label text: their width is the reserved slot and the
 * label starts behind it — the checkbox itself is an overlay placed at the line
 * start, so padding it would only move the box into the text.
 *
 * [HyphenStyleConfig.checkboxTextGap] is added on top of
 * [CHECKBOX_SLOT_BASE_LETTER_SPACING_EM], split over both characters, so the
 * slot grows by exactly that much. The result stays in em (relative to the font
 * size): that is what the slot styling already uses, it needs no density, and
 * the gap keeps its proportion to the text when the system font scale changes.
 *
 * @param styleConfig the caller's configuration — reads [HyphenStyleConfig.checkboxTextGap].
 * @param baseTextStyle the editor's [TextStyle]; its font size converts the Dp
 *   gap into em. Falls back to 16 sp when the size is not expressed in sp — the
 *   same fallback [com.denser.hyphen.ui.checkbox.InlineCheckbox] uses.
 */
internal fun checkboxSlotLetterSpacing(
    styleConfig: HyphenStyleConfig,
    baseTextStyle: TextStyle,
): TextUnit {
    val gap = styleConfig.checkboxTextGap.value
    val fontSizeSp = (baseTextStyle.fontSize.takeIf { it.isSp } ?: 16.sp).value
    val extraEm = if (gap > 0f && fontSizeSp > 0f) gap / (2f * fontSizeSp) else 0f
    return (CHECKBOX_SLOT_BASE_LETTER_SPACING_EM + extraEm).em
}

/**
 * Letter spacing of a list marker glyph — the room between `\u2022` and what stands behind it.
 *
 * On an ordinary list line that is the air between the point and its text. On a checklist line the
 * character behind the glyph starts the checkbox slot, and the overlay is placed at the RIGHT EDGE of
 * the glyph — so this very value is the air between point and checkbox (owner picture, 2026-12-11:
 * "Punkt -> Kaestchen mit schmalem Luftabstand"). The checkbox-to-label gap is NOT affected by it.
 *
 * The arithmetic mirrors [checkboxSlotLetterSpacing] — the Dp is converted against the font size into
 * em, so the gap keeps its proportion when the system font scale changes — but it lands on ONE
 * character instead of being split over two, and (since [checkboxSlotStyleOffset]) it is the only
 * spacing that character carries.
 *
 * Letter spacing is paint-time only: no line length, offset or cursor mapping changes.
 */
internal fun bulletGlyphLetterSpacing(
    styleConfig: HyphenStyleConfig,
    baseTextStyle: TextStyle,
): TextUnit? {
    val gap = styleConfig.bulletTextGap.value
    if (gap <= 0f) return null
    val fontSizeSp = (baseTextStyle.fontSize.takeIf { it.isSp } ?: 16.sp).value
    if (fontSizeSp <= 0f) return null
    return (gap / fontSizeSp).em
}

internal fun handleHardwareKeyEvent(
    event: KeyEvent,
    state: HyphenTextState,
    styleConfig: HyphenStyleConfig = HyphenStyleConfig(),
): Boolean {
    val isKeyDown = event.type == KeyEventType.KeyDown
    if (!isKeyDown) return false

    val isPrimaryModifier = event.isCtrlPressed || event.isMetaPressed
    val isShift = event.isShiftPressed
    val isAlt = event.isAltPressed

    return when {
        isPrimaryModifier && !isShift && !isAlt && event.key == Key.Enter -> {
            state.toggleCheckbox(state.selection.start)
            true
        }
        state.activeTrigger != null && !isPrimaryModifier && !isShift && !isAlt -> {
            when (event.key) {
                Key.DirectionDown -> {
                    if (state.suggestionCount > 0) {
                        state.suggestionSelectedIndex = (state.suggestionSelectedIndex + 1) % state.suggestionCount
                        true
                    } else false
                }
                Key.DirectionUp -> {
                    if (state.suggestionCount > 0) {
                        state.suggestionSelectedIndex = (state.suggestionSelectedIndex - 1 + state.suggestionCount) % state.suggestionCount
                        true
                    } else false
                }
                Key.Enter -> {
                    state.suggestionSelectionRequested = true
                    true
                }
                else -> false
            }
        }
        event.key == Key.Enter && !isPrimaryModifier && !isAlt -> {
            var consumed = false
            val hasSelection = !state.selection.collapsed
            if (!hasSelection && !isShift) {
                state.saveSnapshot(force = true)
                state.textFieldState.edit {
                    consumed = BlockStyleManager.handleSmartEnter(state, this)
                    if (consumed) {
                        state.processInput(this)
                    }
                }
            }
            if (!consumed) {
                state.saveSnapshot(force = true)
                state.textFieldState.edit {
                    val selStart = minOf(selection.start, selection.end)
                    val selEnd = maxOf(selection.start, selection.end)
                    replace(selStart, selEnd, "\n")
                    state.processInput(this)
                }
                consumed = true
            }
            consumed
        }

        event.key == Key.Tab && !isPrimaryModifier && !isAlt -> {
            state.saveSnapshot(force = true)
            state.textFieldState.edit {
                BlockStyleManager.handleIndent(state, this, isShift, styleConfig.indentSpaces)
            }
            true
        }

        isPrimaryModifier && !isShift && !isAlt -> {
            when (event.key) {
                Key.B -> { state.toggleStyle(MarkupStyle.Bold); true }
                Key.I -> { state.toggleStyle(MarkupStyle.Italic); true }
                Key.U -> { state.toggleStyle(MarkupStyle.Underline); true }
                Key.Z -> { state.undo(); true }
                Key.Y -> { state.redo(); true }
                Key.Spacebar -> { state.clearAllStyles(); true }
                Key.One -> { state.toggleStyle(MarkupStyle.H1); true }
                Key.Two -> { state.toggleStyle(MarkupStyle.H2); true }
                Key.Three -> { state.toggleStyle(MarkupStyle.H3); true }
                Key.Four -> { state.toggleStyle(MarkupStyle.H4); true }
                Key.Five -> { state.toggleStyle(MarkupStyle.H5); true }
                Key.Six -> { state.toggleStyle(MarkupStyle.H6); true }
                Key.K -> { state.toggleLink(); true }
                else -> false
            }
        }

        isPrimaryModifier && isShift -> {
            when (event.key) {
                Key.S -> { state.toggleStyle(MarkupStyle.Strikethrough); true }
                Key.H -> { state.toggleStyle(MarkupStyle.Highlight); true }
                Key.X -> { state.toggleStyle(MarkupStyle.Strikethrough); true }
                Key.Z -> { state.redo(); true }
                else -> false
            }
        }

        isPrimaryModifier && isAlt && event.key == Key.X -> {
            state.toggleStyle(MarkupStyle.Strikethrough)
            true
        }

        else -> false
    }
}

internal fun applyMarkdownStyles(
    state: HyphenTextState,
    styleConfig: HyphenStyleConfig,
    baseTextStyle: TextStyle,
    buffer: TextFieldBuffer
) {
    with(buffer) {
        val visualOffsetCache = HashMap<Int, Int>(state.spans.size * 2 + 4)
        fun cachedToVisual(offset: Int): Int =
            visualOffsetCache.getOrPut(offset) { HyphenOffsetMapper.toVisual(offset, state, styleConfig.bulletGlyph) }

        val needsBaselineAnchor = state.spans.any { it.start == 0 && it.style in StyleSets.allHeadings }
        if (needsBaselineAnchor) {
            insert(0, "\u200B")
        }

        val adjustment = if (needsBaselineAnchor) 1 else 0
        val sourceText = state.textFieldState.text.toString()

        // How list lines look in the visible text: checklist prefixes collapse to their
        // placeholder and a bullet marker may be redrawn as HyphenStyleConfig.bulletGlyph.
        // The clipboard compares against THE SAME function (ListMarkers), so rendering and
        // copying cannot drift apart.
        val replacements = mutableListOf<TextRangeWith<String>>()
        replacements += listPrefixReplacements(
            sourceText = sourceText,
            spans = state.spans,
            glyph = usableBulletGlyph(styleConfig.bulletGlyph),
            adjustment = adjustment,
            limit = length,
        )

        val blockquotes = state.spans
            .filter { it.style is MarkupStyle.Blockquote }

        blockquotes.forEach { bq ->
            val sourceText = state.textFieldState.text.toString()
            val startIdx = bq.start
            val prefixLen = if (startIdx + 1 < sourceText.length && 
                (sourceText[startIdx + 1] == ' ' || sourceText[startIdx + 1] == '\u00A0')) 2 else 1

            val safeStart = (bq.start + adjustment).coerceIn(0, length)
            val safeEnd = (bq.start + adjustment + prefixLen).coerceIn(0, length)
            if (safeStart < safeEnd) {
                replacements.add(TextRangeWith(safeStart, safeEnd, "\u200B"))
            }
        }

        val mentions = state.spans
            .filter { it.style is MarkupStyle.Mention }

        mentions.forEach { m ->
            val safeStart = (m.start + adjustment).coerceIn(0, length)
            if (safeStart < length) {
                val charAtStart = sourceText.getOrNull(m.start)
                if (charAtStart == '@' || charAtStart == '#' || charAtStart == '{') {
                    replacements.add(TextRangeWith(safeStart, safeStart, "\u200E"))
                }
            }
        }

        replacements.sortByDescending { it.start }
        replacements.forEach { rep ->
            if (rep.start < length && rep.end <= length) {
                replace(rep.start, rep.end, rep.value)
            }
        }




        val currentTextSeq = asCharSequence()

        state.spans.forEach { span ->
            val visualStart = cachedToVisual(span.start).coerceIn(0, length)
            val visualEnd = cachedToVisual(span.end).coerceIn(0, length)
            if (visualStart >= visualEnd) return@forEach

            when (span.style) {
                is MarkupStyle.Bold -> addStyle(styleConfig.boldStyle, visualStart, visualEnd)
                is MarkupStyle.Italic -> addStyle(styleConfig.italicStyle, visualStart, visualEnd)
                is MarkupStyle.Underline -> addStyle(styleConfig.underlineStyle, visualStart, visualEnd)
                is MarkupStyle.Strikethrough -> addStyle(styleConfig.strikethroughStyle, visualStart, visualEnd)
                is MarkupStyle.Highlight -> addStyle(styleConfig.highlightStyle, visualStart, visualEnd)
                is MarkupStyle.InlineCode -> addStyle(styleConfig.inlineCodeStyle, visualStart, visualEnd)
                is MarkupStyle.Link -> addStyle(styleConfig.linkStyle, visualStart, visualEnd)
                is MarkupStyle.Mention -> {
                    val customStyle = styleConfig.mentionStyles[span.style.scheme]
                    addStyle(customStyle ?: styleConfig.mentionStyle, visualStart, visualEnd)
                }
                is MarkupStyle.Blockquote -> addStyle(styleConfig.blockquoteSpanStyle, visualStart, visualEnd)

                is MarkupStyle.BulletList -> {
                    val lineText = currentTextSeq.substring(visualStart, visualEnd)
                    val leadingSpaces = lineText.takeWhile { it == ' ' || it == '\t' }.length
                    val prefixEnd = (visualStart + leadingSpaces + 2).coerceAtMost(visualEnd)
                    // The glyph itself gets the configured room behind it — one character, not the
                    // whole prefix (the blank after it would otherwise be stretched as well).
                    bulletGlyphLetterSpacing(styleConfig, baseTextStyle)?.let { gap ->
                        addStyle(SpanStyle(letterSpacing = gap), visualStart, visualStart + 1)
                    }

                    styleConfig.bulletListStyle.prefixStyle?.let { addStyle(it, visualStart, prefixEnd) }
                    styleConfig.bulletListStyle.contentStyle?.let { addStyle(it, prefixEnd, visualEnd) }
                }

                is MarkupStyle.OrderedList -> {
                    val lineText = currentTextSeq.substring(visualStart, visualEnd)
                    val leadingSpaces = lineText.takeWhile { it == ' ' || it == '\t' }.length
                    val dotIndex = lineText.indexOf('.', leadingSpaces)
                    val prefixLen = if (dotIndex != -1) (dotIndex + 2).coerceAtMost(lineText.length) else leadingSpaces + 3
                    val prefixEnd = (visualStart + prefixLen).coerceAtMost(visualEnd)
                    styleConfig.orderedListStyle.prefixStyle?.let { addStyle(it, visualStart, prefixEnd) }
                    styleConfig.orderedListStyle.contentStyle?.let { addStyle(it, prefixEnd, visualEnd) }
                }

                is MarkupStyle.CheckboxUnchecked -> {
                // The slot length comes from the placeholder itself: with a marker glyph in front
                // of it there is one more character than the plain two.
                val placeholderLength = checkboxPlaceholderLength(usableBulletGlyph(styleConfig.bulletGlyph))
                    val slotStart = visualStart
                    val slotEnd = (visualStart + placeholderLength).coerceAtMost(visualEnd)
                    // The marker glyph is NOT part of the room (see [checkboxSlotStyleOffset]): it keeps
                    // its own dial, so the checkbox stands right behind the point instead of far behind it.
                    val slotSpacingStart =
                        (slotStart + checkboxSlotStyleOffset(placeholderLength)).coerceAtMost(slotEnd)
                    addStyle(
                        SpanStyle(letterSpacing = checkboxSlotLetterSpacing(styleConfig, baseTextStyle)),
                        slotSpacingStart,
                        slotEnd,
                    )
                    // With a marker glyph the FIRST placeholder character is that glyph. It carries ONLY
                    // this spacing — the slot spacing above starts behind it — so the value IS the air
                    // between point and checkbox, while the checkbox-to-label gap stays put (the label sits
                    // behind the whole placeholder and travels with the glyph).
                    if (placeholderLength > 2) {
                        bulletGlyphLetterSpacing(styleConfig, baseTextStyle)?.let { gap ->
                            addStyle(SpanStyle(letterSpacing = gap), slotStart, slotStart + 1)
                        }
                    }

                    styleConfig.checkboxUncheckedStyle?.let { addStyle(it, slotEnd, visualEnd) }
                }

                is MarkupStyle.CheckboxChecked -> {
                // The slot length comes from the placeholder itself: with a marker glyph in front
                // of it there is one more character than the plain two.
                val placeholderLength = checkboxPlaceholderLength(usableBulletGlyph(styleConfig.bulletGlyph))
                    val slotStart = visualStart
                    val slotEnd = (visualStart + placeholderLength).coerceAtMost(visualEnd)
                    // The marker glyph is NOT part of the room (see [checkboxSlotStyleOffset]): it keeps
                    // its own dial, so the checkbox stands right behind the point instead of far behind it.
                    val slotSpacingStart =
                        (slotStart + checkboxSlotStyleOffset(placeholderLength)).coerceAtMost(slotEnd)
                    addStyle(
                        SpanStyle(letterSpacing = checkboxSlotLetterSpacing(styleConfig, baseTextStyle)),
                        slotSpacingStart,
                        slotEnd,
                    )
                    // With a marker glyph the FIRST placeholder character is that glyph. It carries ONLY
                    // this spacing — the slot spacing above starts behind it — so the value IS the air
                    // between point and checkbox, while the checkbox-to-label gap stays put (the label sits
                    // behind the whole placeholder and travels with the glyph).
                    if (placeholderLength > 2) {
                        bulletGlyphLetterSpacing(styleConfig, baseTextStyle)?.let { gap ->
                            addStyle(SpanStyle(letterSpacing = gap), slotStart, slotStart + 1)
                        }
                    }

                    styleConfig.checkboxCheckedStyle?.let { addStyle(it, slotEnd, visualEnd) }
                }

                is MarkupStyle.H1 -> addStyle(styleConfig.h1Style, visualStart, visualEnd)
                is MarkupStyle.H2 -> addStyle(styleConfig.h2Style, visualStart, visualEnd)
                is MarkupStyle.H3 -> addStyle(styleConfig.h3Style, visualStart, visualEnd)
                is MarkupStyle.H4 -> addStyle(styleConfig.h4Style, visualStart, visualEnd)
                is MarkupStyle.H5 -> addStyle(styleConfig.h5Style, visualStart, visualEnd)
                is MarkupStyle.H6 -> addStyle(styleConfig.h6Style, visualStart, visualEnd)
                is MarkupStyle.Passthrough -> {
                    // Vesta editor audit B4 (2026-12-16): passthroughs were ALL plain
                    // monospace. Each kind now gets its own surface: fenced code and tables
                    // carry a drawn background ([drawMarkdownSurfaces]), a horizontal rule
                    // renders its text transparent and shows the drawn line, an image reads
                    // as a reference (configurable), everything else stays monospace.
                    val raw = span.style.rawMarkdown
                    val mono = SpanStyle(fontFamily = FontFamily.Monospace)
                    when {
                        MarkdownConstants.FENCED_CODE_REGEX.containsMatchIn(raw) -> {
                            addStyle(mono, visualStart, visualEnd)
                            // The two fence lines keep their offsets but drop their ink —
                            // a replacement string would shift every offset the caret
                            // maps through. The background covers the whole block.
                            val transparent = SpanStyle(color = Color.Transparent)
                            val headerEnd = raw.indexOf('\n')
                            if (headerEnd >= 0) {
                                addStyle(
                                    transparent,
                                    visualStart,
                                    cachedToVisual(span.start + headerEnd + 1).coerceIn(0, length),
                                )
                            }
                            // Der Footer zaehlt ab dem Letzten-der-Zeilen mit
                            // Schluss-Zaun — TRIMME ENDWEAERTS zuerst: die
                            // Passthrough-Spann kann ein abschliessendes \n
                            // tragen (Geraete-Fund 2026-12-16: sonst bleibt
                            // der Schluss-Zaun sichtbar).
                            val footerStart = raw.trimEnd().lastIndexOf('\n')
                            if (footerStart > headerEnd) {
                                addStyle(
                                    transparent,
                                    cachedToVisual(span.start + footerStart).coerceIn(0, length),
                                    visualEnd,
                                )
                            }
                        }

                        MarkdownConstants.IMAGE_REGEX.matches(raw) &&
                            styleConfig.imageSpanStyle != null -> {
                            addStyle(styleConfig.imageSpanStyle!!, visualStart, visualEnd)
                        }

                        MarkdownConstants.HORIZONTAL_RULE_REGEX.containsMatchIn(raw) -> {
                            addStyle(SpanStyle(color = Color.Transparent), visualStart, visualEnd)
                        }

                        else -> addStyle(mono, visualStart, visualEnd)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
internal fun processMarkdownInput(
    state: HyphenTextState,
    buffer: TextFieldBuffer
) {
    val previousText = state.text
    val newText = buffer.asCharSequence().toString()

    val cursorBefore = state.selection.start
    
    // Check if a single character was deleted (Backspace)
    if (newText.length == previousText.length - 1 && cursorBefore > 0) {
        val lastNewline = previousText.lastIndexOf('\n', (cursorBefore - 1).coerceAtLeast(0))
        val lineStart = if (lastNewline == -1) 0 else lastNewline + 1
        
        if (lineStart > 0 && previousText[lineStart - 1] == '\n') {
            val isBlockquote = state.isStyleAt(lineStart, MarkupStyle.Blockquote)
            if (isBlockquote) {
                val lineEnd = previousText.indexOf('\n', lineStart).let { if (it == -1) previousText.length else it }
                val lineText = previousText.substring(lineStart, lineEnd)
                val isPrefixOnly = lineText == "> " || lineText == ">\u00A0"
                if (isPrefixOnly && cursorBefore >= lineStart && cursorBefore <= lineStart + lineText.length) {
                    buffer.insert(lineStart - 1, "\n")
                    buffer.replace(lineStart, lineStart + lineText.length, "")
                    return
                }
            }
        }

        if (state.isStyleAt(lineStart, MarkupStyle.Blockquote) && cursorBefore == lineStart + 2) {
            if (lineStart < buffer.length && buffer.asCharSequence()[lineStart] == '>') {
                val hasSpace = lineStart + 1 < buffer.length && 
                    (buffer.asCharSequence()[lineStart + 1] == ' ' || buffer.asCharSequence()[lineStart + 1] == '\u00A0')
                if (!hasSpace) {
                    buffer.replace(lineStart, lineStart + 1, "")
                }
            }
        } else if ((state.isStyleAt(lineStart, MarkupStyle.CheckboxUnchecked) || state.isStyleAt(lineStart, MarkupStyle.CheckboxChecked)) && cursorBefore == lineStart + 6) {
            val prefixEnd = lineStart + 5
            if (prefixEnd <= buffer.length) {
                val prefix = buffer.asCharSequence().substring(lineStart, prefixEnd)
                if (prefix == "- [ ]" || prefix == "* [ ]" || prefix == "- [x]" || prefix == "* [x]" || prefix == "- [X]" || prefix == "* [X]") {
                    buffer.replace(lineStart, prefixEnd, "")
                }
            }
        }
    }

    val isSoftEnter = run {
        if (!state.selection.collapsed) return@run false
        var newlineInserted = false
        var newlineIndex = -1
        for (i in 0 until buffer.changes.changeCount) {
            val range = buffer.changes.getRange(i)
            val originalRange = buffer.changes.getOriginalRange(i)
            if (originalRange.collapsed) {
                val insertedText = buffer.asCharSequence().substring(range.min, range.max)
                val nlIdx = insertedText.indexOf('\n')
                if (nlIdx != -1) {
                    newlineInserted = true
                    newlineIndex = range.min + nlIdx
                    break
                }
            }
        }
        newlineInserted && newlineIndex == cursorBefore
    }

    if (isSoftEnter) {
        buffer.revertAllChanges()
        val handled = BlockStyleManager.handleSmartEnter(state, buffer)
        if (!handled) {
            buffer.insert(cursorBefore, "\n")
        }
    }

    state.processInput(buffer)
}

@Composable
internal expect fun rememberMarkdownClipboard(
    state: HyphenTextState,
    clipboardLabel: String,
): Clipboard

internal fun Modifier.drawBlockquotes(
    state: HyphenTextState,
    styleConfig: HyphenStyleConfig,
    textLayoutResult: () -> TextLayoutResult?,
    scrollState: ScrollState,
    horizontalPadding: Dp = 8.dp
): Modifier = this.drawBehind {
    val layout = textLayoutResult() ?: return@drawBehind
    val textLen = layout.layoutInput.text.length
    val scrollY = scrollState.value

    val bqVisualCache = HashMap<Int, Int>()
    fun cachedBqToVisual(offset: Int): Int =
        bqVisualCache.getOrPut(offset) { HyphenOffsetMapper.toVisual(offset, state, styleConfig.bulletGlyph) }

    val intervals = state.spans
        .filter { it.style is MarkupStyle.Blockquote }
        .mapNotNull { span ->
            val visualStart = cachedBqToVisual(span.start).coerceIn(0, textLen)
            val visualEnd = cachedBqToVisual(span.end).coerceIn(0, textLen)
            if (visualStart > visualEnd) return@mapNotNull null

            val startLine = layout.getLineForOffset(visualStart)
            val endLine = layout.getLineForOffset((visualEnd - 1).coerceAtLeast(visualStart))

            val top = layout.getLineTop(startLine) - scrollY
            val bottom = layout.getLineBottom(endLine) - scrollY
            top to bottom
        }
        .sortedBy { it.first }

    if (intervals.isNotEmpty()) {
        val mergedIntervals = mutableListOf<Pair<Float, Float>>()
        var current = intervals[0]
        for (i in 1 until intervals.size) {
            val next = intervals[i]
            if (next.first <= current.second + 2f) {
                current = current.first to maxOf(current.second, next.second)
            } else {
                mergedIntervals.add(current)
                current = next
            }
        }
        mergedIntervals.add(current)

        val bqStyle = styleConfig.blockquoteStyle
        val isRtl = layout.layoutInput.layoutDirection == LayoutDirection.Rtl

        mergedIntervals.forEach { (top, bottom) ->
            // Draw background with slightly rounded corners
            val bgLeft = if (isRtl) horizontalPadding.toPx() else 0f
            drawRoundRect(
                color = bqStyle.backgroundColor,
                topLeft = Offset(bgLeft, top),
                size = Size(size.width - horizontalPadding.toPx(), bottom - top),
                cornerRadius = CornerRadius(bqStyle.cornerRadius.toPx())
            )

            // Draw thick border on the right for RTL, left for LTR
            val borderWidth = bqStyle.borderWidth.toPx()
            val borderX = if (isRtl) size.width - borderWidth else 0f
            drawRoundRect(
                color = bqStyle.borderColor,
                topLeft = Offset(borderX, top),
                size = Size(borderWidth, bottom - top),
                cornerRadius = CornerRadius(bqStyle.borderCornerRadius.toPx())
            )
        }
    }
}
/**
 * The drawn markdown surfaces of the editor (Vesta editor audit B4,
 * 2026-12-16): the tonal block behind fenced code and table spans, and the
 * line that replaces a horizontal rule's text. Same drawing discipline as
 * [drawBlockquotes] — source offsets mapped through [HyphenOffsetMapper],
 * line boxes from the layout, scroll-adjusted, background BELOW the text
 * (it is a `drawBehind` in the same chain position).
 */
internal fun Modifier.drawMarkdownSurfaces(
    state: HyphenTextState,
    styleConfig: HyphenStyleConfig,
    textLayoutResult: () -> TextLayoutResult?,
    scrollState: ScrollState,
    horizontalPadding: Dp = 8.dp
): Modifier = this.drawBehind {
    val layout = textLayoutResult() ?: return@drawBehind
    val textLen = layout.layoutInput.text.length
    val scrollY = scrollState.value

    val surfaceVisualCache = HashMap<Int, Int>()
    fun cachedSurfaceToVisual(offset: Int): Int =
        surfaceVisualCache.getOrPut(offset) { HyphenOffsetMapper.toVisual(offset, state, styleConfig.bulletGlyph) }

    // --- code blocks and tables: one merged tonal rectangle each ----------
    val blockIntervals = state.spans
        .filter { it.style is MarkupStyle.Passthrough }
        .filter { span ->
            val raw = (span.style as? MarkupStyle.Passthrough)?.rawMarkdown ?: return@filter false
            MarkdownConstants.FENCED_CODE_REGEX.containsMatchIn(raw) ||
                MarkdownConstants.TABLE_BLOCK_REGEX.containsMatchIn(raw)
        }
        .mapNotNull { span ->
            val visualStart = cachedSurfaceToVisual(span.start).coerceIn(0, textLen)
            val visualEnd = cachedSurfaceToVisual(span.end).coerceIn(0, textLen)
            if (visualStart >= visualEnd) return@mapNotNull null
            val startLine = layout.getLineForOffset(visualStart)
            val endLine = layout.getLineForOffset((visualEnd - 1).coerceAtLeast(visualStart))
            (layout.getLineTop(startLine) - scrollY) to (layout.getLineBottom(endLine) - scrollY)
        }
        .sortedBy { it.first }

    if (blockIntervals.isNotEmpty()) {
        val merged = mutableListOf<Pair<Float, Float>>()
        var current = blockIntervals[0]
        for (i in 1 until blockIntervals.size) {
            val next = blockIntervals[i]
            if (next.first <= current.second + 2f) {
                current = current.first to maxOf(current.second, next.second)
            } else {
                merged.add(current)
                current = next
            }
        }
        merged.add(current)

        val codeStyle = styleConfig.codeBlockStyle
        val isRtl = layout.layoutInput.layoutDirection == LayoutDirection.Rtl
        merged.forEach { (top, bottom) ->
            val bgLeft = if (isRtl) horizontalPadding.toPx() else 0f
            drawRoundRect(
                color = codeStyle.backgroundColor,
                topLeft = Offset(bgLeft, top),
                size = Size(size.width - horizontalPadding.toPx(), bottom - top),
                cornerRadius = CornerRadius(codeStyle.cornerRadius.toPx()),
            )
        }
    }

    // --- horizontal rules: the drawn line ----------------------------------
    val hrStyle = styleConfig.horizontalRuleStyle
    state.spans
        .filter { it.style is MarkupStyle.Passthrough }
        .filter { span -> (span.style as? MarkupStyle.Passthrough)?.let { MarkdownConstants.HORIZONTAL_RULE_REGEX.containsMatchIn(it.rawMarkdown) } == true }
        .forEach { span ->
            val visualStart = cachedSurfaceToVisual(span.start).coerceIn(0, textLen)
            val line = layout.getLineForOffset(visualStart.coerceAtMost((textLen - 1).coerceAtLeast(0)))
            val y = (layout.getLineTop(line) + layout.getLineBottom(line)) / 2f - scrollY
            drawLine(
                color = hrStyle.color,
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = hrStyle.thickness.toPx(),
            )
        }
}
