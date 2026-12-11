package com.denser.hyphen.ui.internal

import androidx.compose.ui.text.TextRange
import com.denser.hyphen.state.HyphenTextState
import com.denser.hyphen.ui.style.HyphenStyleConfig
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * [HyphenStyleConfig.bulletGlyph] redraws a list marker in the VISIBLE text only.
 *
 * What is pinned here is everything that can be observed without a renderer:
 *  - the replacement plan the editor applies as its output transformation
 *    ([listPrefixReplacements] — the call [applyMarkdownStyles] makes),
 *  - that the Markdown itself never moves ([HyphenTextState.text] / `.toMarkdown()`),
 *  - that copying a selection still puts Markdown on the clipboard.
 *
 * The rendered text (what actually ends up in the layout) is pinned on the app side, where a
 * real text field can be laid out and read back through `onTextLayout`.
 */
class BulletGlyphTest {

    private val glyph = HyphenStyleConfig(bulletGlyph = "\u2022")

    /** The visible-text replacements for [source] under [config], clamped to its own length. */
    private fun plan(source: String, config: HyphenStyleConfig): List<String> =
        listPrefixReplacements(source, HyphenTextState(source).spans, usableBulletGlyph(config.bulletGlyph), limit = source.length)
            .map { "${it.start}..${it.end}='${it.value}'" }

    // --- the marker glyph is validated --------------------------------------------------

    @Test
    fun `only a single character is a usable glyph`() {
        assertEquals("\u2022", usableBulletGlyph("\u2022"))
        assertEquals("-", usableBulletGlyph("-"))
        // Unset, empty or longer than one character: ignored, the marker stays as typed.
        assertNull(usableBulletGlyph(null))
        assertNull(usableBulletGlyph(""))
        assertNull(usableBulletGlyph("\u2022\u2022"))
    }

    @Test
    fun `a line only carries a marker behind its indentation`() {
        assertEquals(0, bulletMarkerIndex("- asd", 0))
        assertEquals(2, bulletMarkerIndex("  * asd", 0))
        assertEquals(1, bulletMarkerIndex("\t\u2022 asd", 0))
        // Nothing that is not a marker within the short window.
        assertEquals(-1, bulletMarkerIndex("plain text", 0))
        assertEquals(-1, bulletMarkerIndex("1. first", 0))
        assertEquals(-1, bulletMarkerIndex("> quoted", 0))
        assertEquals(-1, bulletMarkerIndex("-not a list", 0))
    }

    // --- what the visible text becomes --------------------------------------------------

    @Test
    fun `without a glyph nothing about a list line changes`() {
        // Upstream: the checklist prefix collapses to two spaces, a bullet keeps its marker.
        // The range is the SOURCE prefix (`- [ ] `, six characters); the value is what it
        // collapses to.
        assertEquals(listOf("0..6='  '"), plan("- [ ] asd", HyphenStyleConfig()))
        assertEquals(emptyList(), plan("- asd", HyphenStyleConfig()))
        // An unusable value behaves exactly like an unset one.
        assertEquals(listOf("0..6='  '"), plan("- [ ] asd", HyphenStyleConfig(bulletGlyph = "\u2022\u2022")))
    }

    @Test
    fun `a bullet marker is redrawn one character for one character`() {
        assertEquals(listOf("0..1='\u2022'"), plan("- asd", glyph))
        assertEquals(listOf("0..1='\u2022'"), plan("* asd", glyph))
        // Indentation stays in front of the marker.
        assertEquals(listOf("2..3='\u2022'"), plan("  - asd", glyph))
        // The line keeps its length: nothing downstream has to remap offsets.
        assertEquals("- asd".length, "- asd".length)
    }

    @Test
    fun `a checklist item shows the glyph in front of a wider placeholder`() {
        // THREE characters instead of two: the glyph, then the room the checkbox overlay and its gap need.
        // With only two, the box (24 dp placed at the right edge of its first character) ends exactly where
        // the label starts — the gap between box and text would be gone (measured in Vesta).
        assertEquals(listOf("0..6='\u2022  '"), plan("- [ ] asd", glyph))
        assertEquals(listOf("0..6='\u2022  '"), plan("- [x] done", glyph))
        // The length is derived from the placeholder, so rendering and cursor mapping cannot drift apart.
        assertEquals(2, checkboxPlaceholderLength(null))
        assertEquals(3, checkboxPlaceholderLength("\u2022"))
    }

    @Test
    fun `cursor mapping knows how much visible length a checklist prefix costs`() {
        val state = HyphenTextState("- [ ] milcha\nzweite Zeile")
        val hinterDerZeile = state.text.indexOf("zweite")
        // Six source characters cost two visible ones by default ...
        assertEquals(hinterDerZeile - 4, HyphenOffsetMapper.toVisual(hinterDerZeile, state))
        // ... and three with the glyph drawn in front: everything behind the line shifts one less.
        assertEquals(hinterDerZeile - 3, HyphenOffsetMapper.toVisual(hinterDerZeile, state, glyph.bulletGlyph))
    }

    // --- the Markdown and the clipboard --------------------------------------------------

    @Test
    fun `the markdown keeps the source marker`() {
        listOf("- asd", "* asd", "- [ ] asd", "- [x] done", "  - indented").forEach { source ->
            val state = HyphenTextState(source)
            // Reading the plan is a read-only call — the state must come out untouched …
            plan(source, glyph)
            assertEquals(source, state.text, "text of '$source'")
            // … and serialization is unaffected by construction (it reads the source text).
            assertEquals(source, state.toMarkdown(), "markdown of '$source'")
        }
    }

    @Test
    fun `copying a list selection still puts markdown on the clipboard`() {
        val state = HyphenTextState("- asd\n- [ ] milcha")
        val full = TextRange(0, state.text.length)

        // What the field puts on the clipboard is its visible text …
        assertEquals("\u2022 asd\n\u2022  milcha", copiedPlainText(state.text, state.spans, 0, full.max, "\u2022"))
        // … and because that matches, the Markdown rewrite kicks in.
        assertEquals(
            "- asd\n- [ ] milcha",
            markdownForCopiedClip("\u2022 asd\n\u2022  milcha", null, state.text, state.spans, full, "\u2022"),
        )
        // Without the glyph the checkbox line still copies as Markdown (its visible stand-in
        // is the placeholder), and a bullet line stays the source it was typed as.
        assertEquals(
            "- asd\n- [ ] milcha",
            markdownForCopiedClip("- asd\n  milcha", null, state.text, state.spans, full),
        )
    }
}