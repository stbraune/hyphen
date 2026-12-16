package com.denser.hyphen.ui.style

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Visual style applied to the prefix marker and content text of a list item.
 *
 * Used for [HyphenStyleConfig.bulletListStyle] and [HyphenStyleConfig.orderedListStyle].
 * Checkboxes do not use this type — see [HyphenStyleConfig.checkboxCheckedStyle].
 *
 * @property prefixStyle [SpanStyle] applied to the marker (e.g. `- `, `1.`).
 *   Defaults to `null` (inherits base [androidx.compose.ui.text.TextStyle]).
 * @property contentStyle [SpanStyle] applied to the text after the marker.
 *   Defaults to `null` (inherits base [androidx.compose.ui.text.TextStyle]).
 */
@Immutable
data class ListItemStyle(
    val prefixStyle: SpanStyle? = null,
    val contentStyle: SpanStyle? = null,
)

/**
 * The caret of the editor, used when [HyphenStyleConfig.caret] is set.
 *
 * @property width How thin the caret bar is. A caret is a hairline marker, not a block — the
 *   platform default of `BasicTextField` is 2.dp, which is kept here as well.
 * @property brush What the caret is painted with. `null` (the default) uses the editor's
 *   `cursorBrush`, so one colour setting keeps covering both the built-in and this caret.
 */
@Immutable
data class CaretStyle(
    val width: Dp = 2.dp,
    val brush: Brush? = null,
)

/**
 * Visual configuration for the Hyphen editor's inline and block formatting styles.
 *
 * **Checkbox Rendering**
 *
 * Checkboxes are rendered using a native Material3 [androidx.compose.material3.Checkbox]
 * widget overlaid on the editor at the line start. The raw Markdown prefix (`- [ ] ` or `- [x] `)
 * is internally collapsed so it does not interfere with text layout.
 *
 * Use [checkboxCheckedStyle] and [checkboxUncheckedStyle] to style the **label text** of the
 * checkbox item (e.g., adding a strikethrough to checked items).
 *
 * ```kotlin
 * HyphenBasicTextEditor(
 *     state = state,
 *     styleConfig = HyphenStyleConfig(
 *         checkboxCheckedStyle = SpanStyle(
 *             textDecoration = TextDecoration.LineThrough,
 *             color = Color.Gray,
 *         ),
 *     ),
 * )
 * ```
 *
 * @property boldStyle Applied to [com.denser.hyphen.model.MarkupStyle.Bold] spans.
 * @property italicStyle Applied to [com.denser.hyphen.model.MarkupStyle.Italic] spans.
 * @property underlineStyle Applied to [com.denser.hyphen.model.MarkupStyle.Underline] spans.
 * @property strikethroughStyle Applied to [com.denser.hyphen.model.MarkupStyle.Strikethrough] spans.
 * @property highlightStyle Applied to [com.denser.hyphen.model.MarkupStyle.Highlight] spans.
 * @property inlineCodeStyle Applied to [com.denser.hyphen.model.MarkupStyle.InlineCode] spans.
 * @property blockquoteSpanStyle Applied to [com.denser.hyphen.model.MarkupStyle.Blockquote] spans.
 * @property bulletListStyle Controls bullet list item appearance (prefix + content).
 * @property orderedListStyle Controls ordered list item appearance (prefix + content).
 * @property checkboxCheckedStyle [SpanStyle] applied to the **label text** of checked
 *   items. Defaults to [TextDecoration.LineThrough]. Set to `null` to disable formatting.
 * @property checkboxUncheckedStyle [SpanStyle] applied to the **label text** of unchecked
 *   items. Defaults to `null`.
 * @property h1Style Applied to [com.denser.hyphen.model.MarkupStyle.H1] spans.
 * @property h2Style Applied to [com.denser.hyphen.model.MarkupStyle.H2] spans.
 * @property h3Style Applied to [com.denser.hyphen.model.MarkupStyle.H3] spans.
 * @property h4Style Applied to [com.denser.hyphen.model.MarkupStyle.H4] spans.
 * @property h5Style Applied to [com.denser.hyphen.model.MarkupStyle.H5] spans.
 * @property h6Style Applied to [com.denser.hyphen.model.MarkupStyle.H6] spans.
 * @property linkStyle Applied to [com.denser.hyphen.model.MarkupStyle.Link] spans.
 * @property mentionStyle Default [SpanStyle] applied to [com.denser.hyphen.model.MarkupStyle.Mention] spans.
 * @property mentionStyles Map of specific [SpanStyle] overrides for different mention schemes (e.g., "user", "tag").
 * @property caret Draws the caret itself instead of the built-in one — see below. `null` (the
 *   default) keeps the editor exactly as it was.
 */
@Immutable
data class HyphenStyleConfig(
    val boldStyle: SpanStyle = SpanStyle(fontWeight = FontWeight.Bold),
    val italicStyle: SpanStyle = SpanStyle(fontStyle = FontStyle.Italic),
    val underlineStyle: SpanStyle = SpanStyle(textDecoration = TextDecoration.Underline),
    val strikethroughStyle: SpanStyle = SpanStyle(textDecoration = TextDecoration.LineThrough),
    val highlightStyle: SpanStyle = SpanStyle(background = Color(0xFFFFEB3B).copy(alpha = 0.4f)),
    val inlineCodeStyle: SpanStyle = SpanStyle(
        background = Color.Gray.copy(alpha = 0.15f),
        fontFamily = FontFamily.Monospace,
    ),
    val blockquoteSpanStyle: SpanStyle = SpanStyle(
        color = Color.Gray,
    ),
    val bulletListStyle: ListItemStyle = ListItemStyle(),
    val orderedListStyle: ListItemStyle = ListItemStyle(),
    val checkboxCheckedStyle: SpanStyle? = SpanStyle(
        textDecoration = TextDecoration.LineThrough,
    ),
    val checkboxUncheckedStyle: SpanStyle? = null,
    val h1Style: SpanStyle = SpanStyle(fontSize = 24.sp, fontWeight = FontWeight.Bold),
    val h2Style: SpanStyle = SpanStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold),
    val h3Style: SpanStyle = SpanStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold),
    val h4Style: SpanStyle = SpanStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold),
    val h5Style: SpanStyle = SpanStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold),
    val h6Style: SpanStyle = SpanStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold),
    val linkStyle: SpanStyle = SpanStyle(
        color = Color.Blue,
        textDecoration = TextDecoration.Underline,
    ),
    /**
     * Applied to [com.denser.hyphen.model.MarkupStyle.Mention] spans. Defaults to a blue,
     * medium-weight style. Use [mentionStyles] to override this for specific schemes.
     */
    val mentionStyle: SpanStyle = SpanStyle(
        color = Color(0xFF1976D2),
        fontWeight = FontWeight.Medium,
    ),

    /**
     * Map of mention schemes (e.g., "user", "tag") to their specific [SpanStyle].
     * If a scheme is not present in this map, it falls back to [mentionStyle].
     */
    val mentionStyles: Map<String, SpanStyle> = emptyMap(),
    val blockquoteStyle: BlockquoteStyle = BlockquoteStyle(),
    /**
     * The filled surface behind fenced code blocks and table blocks
     * (Vesta editor audit B4, 2026-12-16): those spans used to be plain
     * monospace with no boundary, so a code block was indistinguishable
     * from ordinary text once the fences stopped being readable.
     */
    val codeBlockStyle: CodeBlockStyle = CodeBlockStyle(),
    /**
     * The drawn horizontal rule (Vesta editor audit B4): the `---` text of
     * a rule is rendered transparent and replaced by this line, so the
     * separator reads as a line instead of as dashes.
     */
    val horizontalRuleStyle: HorizontalRuleStyle = HorizontalRuleStyle(),
    /**
     * Style for inline image passthroughs (`![alt](url)`). Null keeps the
     * monospace fallback; Vesta sets the link style here so an embed reads
     * as a reference, not as code.
     */
    val imageSpanStyle: SpanStyle? = null,
    val indentSpaces: Int = 2,

    /**
     * Extra room between an overlaid checkbox and the text of a checklist item.
     *
     * The Markdown prefix of a todo line (`- [ ] `, six characters) is collapsed
     * in the visible text to TWO placeholder characters, and the Material3
     * checkbox is drawn over them. The width of those two characters therefore IS
     * the room between checkbox and label — it is the only lever for that gap,
     * because the checkbox is an overlay and not part of the text layout.
     *
     * This property adds room on top of the library default; the default `0.dp`
     * keeps the upstream appearance exactly. The gap is applied as letter spacing
     * on the placeholder characters (half of it each), expressed relative to the
     * editor's font size, so it grows proportionally with the text — like the rest
     * of the typography. At the default system font scale the visible gap grows by
     * [checkboxTextGap].
     *
     * **Not** [checkboxCheckedStyle] / [checkboxUncheckedStyle]: those style the
     * label text itself. Letter spacing there stretches the whole line (every
     * character of the item), which is not this gap.
     *
     * ```kotlin
     * HyphenStyleConfig(checkboxTextGap = 8.dp)
     * ```
     */
    val checkboxTextGap: Dp = 0.dp,

    /**
     * The room between a list marker and what follows it.
     *
     * A bullet line shows `\u2022 item` and a checklist line `<glyph> [ ] item`: the glyph is a real
     * character, so the space behind it is one blank — noticeably tighter than the checkbox slot
     * (which reserves two placeholder characters). This gap widens JUST that character.
     *
     * On a checklist line the glyph is followed by the checkbox slot and the overlay is placed at the
     * glyph's right edge — there this value IS the air between point and checkbox, and it leaves the
     * checkbox-to-label gap exactly where [checkboxTextGap] put it (the label travels with the glyph).
     * On an ordinary list line it is the air between point and text.
     *
     * It never changes line lengths or offsets (letter spacing is paint-time only), and it is not
     * [HyphenStyleConfig.bulletGlyph]: that says WHICH character is shown, this says how much room
     * stands behind it.
     *
     * ```kotlin
     * HyphenStyleConfig(bulletTextGap = 8.dp)
     * ```
     */
    val bulletTextGap: Dp = 0.dp,

    /**
     * The character an unordered list's marker is SHOWN as.
     *
     * Markdown writes unordered items as `- item`, `* item` or `• item`. By default the
     * editor shows that marker exactly as typed, so a raw hyphen stays visible at the start of
     * every line. Setting this property replaces the marker in the visible text with the given
     * character (typically `•`), which is what a document editor usually shows.
     *
     * Checklist items get the same glyph in front of their checkbox: `- [ ] item` is shown as
     * `<glyph> item` with the Material3 checkbox drawn behind the glyph.
     *
     * **The Markdown never changes.** The replacement happens in the editor's output
     * transformation, so [com.denser.hyphen.state.HyphenTextState.text] and
     * [com.denser.hyphen.state.HyphenTextState.toMarkdown] keep returning `- ` (and
     * `- [ ] ` / `- [x] `), typing, the caret mapping and undo stay untouched, and copying a
     * selection still puts Markdown on the clipboard.
     *
     * **Exactly one character.** A bullet marker is a single character in the source and the
     * replacement keeps the line the same length; a longer value would shift offsets that are
     * mapped by hand (checkbox and blockquote overlays), so a value that is not one character
     * is ignored and the marker stays as typed. `null` (the default) also keeps the source
     * marker — the upstream appearance.
     *
     * The glyph inherits the marker's [bulletListStyle] `prefixStyle`, so it can be coloured or
     * weighted like any other prefix.
     *
     * ```kotlin
     * HyphenStyleConfig(bulletGlyph = "•")
     * ```
     */
    val bulletGlyph: String? = null,

    /**
     * Paints a caret that is fitted to the LETTERS instead of to the line.
     *
     * The built-in caret of `BasicTextField` follows the metrics of the current line, so a large
     * [androidx.compose.ui.text.TextStyle.lineHeight] makes it as tall as the whole line box — at
     * twice the line spacing that is a bar two lines high. There is no knob for its size (the only
     * cursor setting on the public surface is `cursorBrush`, the colour), so an editor with roomy
     * line spacing can set this and get a caret about the height of its characters instead.
     *
     * What stays the same: the position comes from the layout itself (`TextLayoutResult.getCursorRect`),
     * the colour from `cursorBrush` unless [CaretStyle.brush] says otherwise, and the caret still
     * blinks (500 ms lit, 500 ms dark — see `caretBlinkVisible`), still follows selection and scroll,
     * and is only drawn while the editor is focused and the selection is collapsed. The built-in caret is switched off (transparent brush) — it is not
     * drawn twice.
     *
     * ```kotlin
     * HyphenStyleConfig(caret = CaretStyle())
     * ```
     */
    val caret: CaretStyle? = null,
)

/**
 * Visual configuration for blockquotes.
 *
 * @property backgroundColor Color of the blockquote highlight block.
 * @property borderColor Color of the thick border on the left.
 * @property borderWidth Thickness of the left border.
 * @property cornerRadius Corner radius of the blockquote highlight background.
 * @property borderCornerRadius Corner radius of the thick border.
 */
@Immutable
data class BlockquoteStyle(
    val backgroundColor: Color = Color.Gray.copy(alpha = 0.08f),
    val borderColor: Color = Color.Gray.copy(alpha = 0.4f),
    val borderWidth: Dp = 4.dp,
    val cornerRadius: Dp = 4.dp,
    val borderCornerRadius: Dp = 2.dp,
)
/**
 * Visual configuration for the surface behind fenced code and table blocks
 * (Vesta editor audit B4, 2026-12-16). Same shape of idea as
 * [BlockquoteStyle]: a tonal block the monospace text sits on.
 *
 * @property backgroundColor Color of the block surface.
 * @property cornerRadius Corner radius of the block surface.
 */
@Immutable
data class CodeBlockStyle(
    val backgroundColor: Color = Color.Gray.copy(alpha = 0.10f),
    val cornerRadius: Dp = 4.dp,
)

/**
 * Visual configuration for horizontal rules (Vesta editor audit B4,
 * 2026-12-16): the rule text renders transparent and this line is drawn in
 * its place.
 *
 * @property color Color of the drawn line.
 * @property thickness Thickness of the drawn line.
 */
@Immutable
data class HorizontalRuleStyle(
    val color: Color = Color.Gray.copy(alpha = 0.4f),
    val thickness: Dp = 1.dp,
)
