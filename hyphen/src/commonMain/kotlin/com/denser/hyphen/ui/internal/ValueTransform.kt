package com.denser.hyphen.ui.internal

import androidx.compose.foundation.text.input.TextFieldBuffer

/**
 * Wozu: Der Editor committet jede Eingabe in seinen Text-State, und der Aufrufer bekommt nur
 * die Meldung („der Text hat sich geaendert“). `valueTransform` gibt ihm DAGEGEN eine Stimme,
 * bevor geschrieben wird — ein Caller darf den Wert eines Schritts umschreiben. Der Anlass ist
 * die Grossschreibung am Zeilenanfang (Owner 2026-12-14): die Tastatur wechselt nach einer
 * neuen Zeile nicht automatisch, also korrigiert der Caller das soeben eingegebene Zeichen.
 *
 * **Warum VOR `processMarkdownInput`:** dort liest man `state.text` als den vorherigen Stand,
 * und das gilt nur so lange, bis eine Markdown-Regel eingreift (SmartEnter reverted zeilenweise).
 * Die Transformation laeuft deshalb auf dem ROHEN Puffer — mit derselben Kopel
 * („vorheriger Stand, gebuellter Wert“), die dort schon verwendet wird.
 *
 * **Der Caret bleibt, wo er ist:** ersetzt wird nur der Bereich, in dem sich gebuellter Wert und
 * Ergebnis unterscheiden (kein Umbau von vornherein). Eine Ein-Zeichen-Korrektur laesst die
 * Laenge gleich, damit die Auswahl nicht ueber einen Index springen kann.
 */

/** Der Unterschied zwischen `next` und dem Ergebnis, in den Koordinaten von `next`. */
internal data class ValueEdit(val start: Int, val end: Int, val replacement: String)

/**
 * Reine Regel: Welcher Bereich von `next` wird durch das Ergebnis ersetzt? `null` heisst
 * „unveraendert ueberlassen“. Der Vergleich laeuft gegen `next` (dem Puffer), nicht gegen
 * `previous` — sonst wuerde eine Einfuegung am Zeilenanfang das neue Zeichen VOR dem neuen
 * Zeichen setzen, statt es zu ersetzen.
 */
internal fun valueTransformEdit(next: String, result: String): ValueEdit? {
    if (result == next) return null
    var start = 0
    val sharedPrefix = minOf(next.length, result.length)
    while (start < sharedPrefix && next[start] == result[start]) start++
    var endNext = next.length
    var endResult = result.length
    while (endNext > start && endResult > start && next[endNext - 1] == result[endResult - 1]) {
        endNext--
        endResult--
    }
    return ValueEdit(start, endNext, result.substring(start, endResult))
}

/**
 * Wendet [transform] auf den Puffer an. `transform == null` ist der Default und laesst den
 * Puffer byte-identisch — fuer jeden bestehenden Aufrufer aendert sich damit nichts.
 * Rueckgabe: ob etwas geschrieben wurde (Test-Pin fuer „der Transform hat gegriffen“).
 */
internal fun applyValueTransform(
    buffer: TextFieldBuffer,
    previous: String,
    transform: ((previous: String, next: String) -> String)?,
): Boolean {
    if (transform == null) return false
    val next = buffer.asCharSequence().toString()
    val edit = valueTransformEdit(next, transform(previous, next)) ?: return false
    buffer.replace(edit.start.coerceAtMost(buffer.length), edit.end.coerceIn(edit.start, buffer.length), edit.replacement)
    return true
}