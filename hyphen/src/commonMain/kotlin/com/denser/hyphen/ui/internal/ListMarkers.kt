package com.denser.hyphen.ui.internal

import com.denser.hyphen.model.MarkupStyle
import com.denser.hyphen.model.MarkupStyleRange
import com.denser.hyphen.model.TextRangeWith
import com.denser.hyphen.ui.style.HyphenStyleConfig

/**
 * The characters a Markdown unordered list may carry as its marker.
 *
 * Mirrors `MarkdownConstants.BULLET_LIST_REGEX` (`[\-*•]`) — the same three characters, so a
 * line that the parser calls a bullet is also a line whose marker can be redrawn here.
 */
internal val BULLET_MARKER_CHARS = charArrayOf('-', '*', '\u2022')

/**
 * The configured [HyphenStyleConfig.bulletGlyph], or `null` when it is unset or not usable.
 *
 * A glyph has to be exactly one character: it replaces a single marker character in the visible
 * text, which keeps every line the same length. Longer values would change line lengths and
 * with them the offsets that [HyphenOffsetMapper] computes by hand for the checkbox and
 * blockquote overlays — so they are ignored instead of silently misplacing those overlays.
 */
internal fun usableBulletGlyph(glyph: String?): String? = if (glyph != null && glyph.length == 1) glyph else null

/**
 * Index of the marker character of the line starting at [lineStart], or `-1` when the line does
 * not open with an unordered-list marker.
 *
 * Only indentation may precede the marker, and only within a short window (a marker is one
 * character; anything else on the line means this is not a list line we should touch).
 */
internal fun bulletMarkerIndex(line: CharSequence, lineStart: Int): Int {
    val end = minOf(line.length, lineStart + 4)
    for (index in lineStart until end) {
        val char = line[index]
        if (char == ' ' || char == '\t') continue
        // A marker is a marker only with its space behind it (`- item`) — the same rule
        // MarkdownConstants.BULLET_LIST_REGEX applies, so a hyphen inside a word is never redrawn.
        val followedBySpace = line.getOrNull(index + 1) == ' ' || line.getOrNull(index + 1) == '\u00A0'
        return if (BULLET_MARKER_CHARS.any { it == char } && followedBySpace) index else -1
    }
    return -1
}

/**
 * What a checklist item's prefix (`- [ ] `, six source characters) looks like in the visible
 * text: placeholder characters, because the checkbox is an overlay drawn over them.
 *
 * Two by default. With a [HyphenStyleConfig.bulletGlyph] configured there are THREE: the glyph
 * and two blanks behind it. The extra character is not decoration — the checkbox is a 24 dp
 * overlay placed at the right edge of its first character, and without it that first character
 * already covers the box, so the box would end exactly where the label starts (measured in
 * Vesta: box 23.6..45.3 px, label at 45.2). One more character keeps both gaps — glyph to box
 * and box to label — at their usual width.
 */
internal fun checkboxPlaceholder(glyph: String?): String = if (glyph != null) glyph + "  " else "  "

/** The length of [checkboxPlaceholder] — derived from it, so rendering and cursor mapping cannot drift apart. */
internal fun checkboxPlaceholderLength(glyph: String?): Int = checkboxPlaceholder(glyph).length

/**
 * How many characters at the START of a checklist placeholder are left out of the slot styling.
 *
 * Zero without a [HyphenStyleConfig.bulletGlyph]: the whole placeholder is the room the checkbox
 * is drawn in, and it all carries the slot's letter spacing. One with a glyph — that first
 * character is the bullet marker, not room, and giving it the slot spacing as well would push the
 * checkbox far behind the point (owner report, 2026-12-11). The marker gets its own dial instead,
 * [HyphenStyleConfig.bulletTextGap].
 *
 * Derived from the placeholder length, so rendering and overlay placement cannot drift apart.
 */
internal fun checkboxSlotStyleOffset(placeholderLength: Int): Int = if (placeholderLength > 2) 1 else 0
/**
 * How the prefixes of list lines look in the VISIBLE text: checklist prefixes collapse to their
 * placeholder (with the bullet glyph in front of it when one is configured) and a bullet marker
 * is redrawn as that glyph.
 *
 * One function for both consumers, because they have to agree character for character: the
 * editor applies these replacements as its output transformation (`applyMarkdownStyles`) and the
 * clipboard compares the copied text against them ([copiedPlainText]) to recognise that a clip
 * came from the editor — if the two drifted, copying would silently stop yielding Markdown.
 *
 * The replacements never touch the source text; they describe the rendered stand-in only.
 *
 * @param sourceText the editor's text (Markdown), the coordinate system the spans live in.
 * @param glyph an already validated [usableBulletGlyph]; `null` keeps the markers as typed.
 * @param adjustment offsets added to every result (the editor's zero-width heading anchor).
 * @param limit the length the results are clamped to.
 */
internal fun listPrefixReplacements(
    sourceText: String,
    spans: List<MarkupStyleRange>,
    glyph: String?,
    adjustment: Int = 0,
    limit: Int,
): List<TextRangeWith<String>> {
    val replacements = mutableListOf<TextRangeWith<String>>()

    spans
        .filter { it.style is MarkupStyle.CheckboxUnchecked || it.style is MarkupStyle.CheckboxChecked }
        .forEach { checkbox ->
            val start = (checkbox.start + adjustment).coerceIn(0, limit)
            val end = (checkbox.start + adjustment + CHECKBOX_PREFIX_LENGTH).coerceIn(start, limit)
            if (start < end) {
                replacements.add(TextRangeWith(start, end, checkboxPlaceholder(glyph)))
            }
        }

    if (glyph != null) {
        spans
            .filter { it.style is MarkupStyle.BulletList }
            .forEach { bullet ->
                val markerOffset = bulletMarkerIndex(sourceText, bullet.start.coerceIn(0, sourceText.length))
                if (markerOffset >= 0) {
                    val start = markerOffset + adjustment
                    if (start < limit) {
                        replacements.add(TextRangeWith(start, start + 1, glyph))
                    }
                }
            }
    }

    return replacements.sortedBy { it.start }
}

/** Length of a checklist prefix in the source (`- [ ] `, six characters). */
internal const val CHECKBOX_PREFIX_LENGTH = 6
