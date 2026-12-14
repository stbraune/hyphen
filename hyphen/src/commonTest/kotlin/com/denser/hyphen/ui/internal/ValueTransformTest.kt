package com.denser.hyphen.ui.internal

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.insert
import androidx.compose.ui.text.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Pins for the caller's voice on the edit path (Owner 2026-12-14: Grossschreibung am
 * Zeilenanfang). Two things have to hold: the DEFAULT must be a no-op, and a transform that
 * does fire must not move the caret.
 */
class ValueTransformTest {

    private fun editWith(
        start: String,
        typed: String,
        previous: String,
        transform: ((String, String) -> String)?,
    ): Pair<String, TextRange> {
        val field = TextFieldState(start)
        field.edit {
            insert(length, typed)
            applyValueTransform(this, previous, transform)
        }
        return field.text.toString() to field.selection
    }

    @Test
    fun `default null leaves the keystroke byte-identical`() {
        // null muss NAMHAFT uebergeben werden: als Trailing-Lambda ware der Transform genau da.
        val (text, selection) = editWith(
            start = "hallo ",
            typed = "w",
            previous = "hallo ",
            transform = null,
        )
        assertEquals("hallo w", text)
        assertEquals(TextRange(7), selection)
    }

    @Test
    fun `a transform that returns the value unchanged writes nothing`() {
        val (text, selection) = editWith("hallo ", "w", "hallo ") { _, _ -> "hallo w" }
        assertEquals("hallo w", text)
        assertEquals(TextRange(7), selection)
    }

    @Test
    fun `the transform decides the written value and the caret stays behind it`() {
        val cap = { _: String, next: String -> next.replace("w", "W") }
        val (text, selection) = editWith("hallo ", "w", "hallo ", cap)
        assertEquals("hallo W", text)
        // Der Caret steht HINTER dem korrigierten Zeichen — die Korrektur aendert die Laenge nicht.
        assertEquals(TextRange(7), selection)
    }

    @Test
    fun `an insertion at the line start keeps the caret behind the corrected char`() {
        val previous = "zeile eins\n"
        val capFirstOfLine = { _: String, next: String ->
            val head = next.take(next.length - 1).substringAfterLast('\n')
            if (head.isBlank() && next.last().isLowerCase()) {
                next.dropLast(1) + next.last().uppercaseChar()
            } else {
                next
            }
        }
        val (text, selection) = editWith(previous, "w", previous, capFirstOfLine)
        assertEquals("zeile eins\nW", text)
        assertEquals(TextRange(12), selection)
    }

    @Test
    fun `applyValueTransform reports whether it wrote`() {
        val field = TextFieldState("ab")
        var fired = false
        field.edit {
            insert(length, "c")
            fired = applyValueTransform(this, "ab", null)
            assertFalse(fired, "null darf nichts melden")
        }
        assertEquals("abc", field.text.toString())

        val other = TextFieldState("ab")
        other.edit {
            insert(length, "c")
            assertTrue(applyValueTransform(this, "ab") { _, _ -> "abd" }, "ein Anderer Wert muss gemeldet werden")
        }
        assertEquals("abd", other.text.toString())
    }

    @Test
    fun `the minimal edit is measured against the pending value, not the previous one`() {
        // "a" kommt neu dazu: ersetzt wird nur die Position 0 (nicht davor eingefuegt).
        val edit = valueTransformEdit("a", "A")
        assertEquals(ValueEdit(0, 1, "A"), edit)
        assertEquals(null, valueTransformEdit("a", "a"))
        // Ein Laengenwechsel bleibt ausdrueckbar (Ende in den Koordinaten des Puffers).
        assertEquals(ValueEdit(0, 3, "ABC"), valueTransformEdit("abc", "ABC"))
    }
}