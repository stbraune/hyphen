package com.denser.hyphen.ui.internal

import androidx.compose.ui.text.TextRange
import com.denser.hyphen.markdown.MarkdownSerializer
import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.MarkupStyleRange
import com.denser.hyphen.model.TextRangeWith

/**
 * Returns the Markdown to put on the clipboard in place of [clipText], or `null` if the clip is
 * our own write, was not copied from [selection], or needs no change.
 */
internal fun markdownForCopiedClip(
    clipText: CharSequence?,
    lastMarkdownWrite: String?,
    text: String,
    spans: List<MarkupStyleRange>,
    selection: TextRange,
    bulletGlyph: String? = null,
): String? {
    val clip = clipText?.toString() ?: return null
    if (clip == lastMarkdownWrite || selection.collapsed || selection.max > text.length) return null

    val start = selection.min
    val end = selection.max
    // Invisible stand-ins are written as escapes on purpose: they do not survive a copy-paste
    // through an editor untouched, and a silently different character here would quietly
    // disable the markdown rewrite.
    val normalizedClip = clip.filterNot { it == '\u200B' || it == '\u200E' }.replace('\u00A0', ' ')
    if (normalizedClip != copiedPlainText(text, spans, start, end, bulletGlyph)) return null

    return MarkdownSerializer.serialize(text, spans, start, end).takeIf { it != clip }
}

/**
 * The text field copies its visual text, where checkbox prefixes are two placeholder characters,
 * list markers may be drawn as another glyph and blockquote prefixes are hidden (see
 * [applyMarkdownStyles]).
 *
 * [bulletGlyph] is the configured [com.denser.hyphen.ui.style.HyphenStyleConfig.bulletGlyph];
 * `null` (or an unusable value) means the visible text carries the markers as typed.
 */
internal fun copiedPlainText(
    text: String,
    spans: List<MarkupStyleRange>,
    start: Int,
    end: Int,
    bulletGlyph: String? = null,
): String {
    // List prefixes come from the very function the editor renders them with — a drift here
    // would make the comparison below fail and copying would silently stop yielding Markdown.
    val prefixes = listPrefixReplacements(
        sourceText = text,
        spans = spans,
        glyph = usableBulletGlyph(bulletGlyph),
        limit = text.length,
    ) + spans.mapNotNull { span ->
        when (span.style) {
            is MarkupStyle.Blockquote -> {
                val next = text.getOrNull(span.start + 1)
                TextRangeWith(span.start, span.start + if (next == ' ' || next == '\u00A0') 2 else 1, "")
            }

            else -> null
        }
    }.sortedBy { it.start }

    val builder = StringBuilder(end - start)
    var index = start
    for (prefix in prefixes) {
        if (prefix.end <= index) continue
        if (prefix.start >= end) break
        if (prefix.start > index) builder.appendRange(text, index, prefix.start)
        builder.append(prefix.value)
        index = prefix.end
    }
    if (index < end) builder.appendRange(text, index, end)
    return builder.toString()
}
