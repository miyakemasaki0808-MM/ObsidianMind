package com.example.newproject.domain.markdown

/**
 * インライン記法を落とした「本文に見える文字」。**本文の描画と同じ解釈器（[scanInlineSyntax]）から作る。**
 *
 * 記法を正規表現で別に落とすと、コードの中の `|` や `*` まで記法として消え、
 * `[[note|表示名]]` がリンク先の名前に化ける（本文は表示名を描く）。
 * 原文の1文をそのまま見せる用途では、**見える文字は描画と1つの規則で決める**（→ lessons L51）。
 *
 * - コードは中身をそのまま残す
 * - リンクは [linkLabel]（本文に見えるラベル）
 * - 強調は記号を落として中身を残す（入れ子も同じ）
 * - エスケープは記号だけを残す（`\*` → `*`）
 *
 * 入力の単位は [scanInlineSyntax] と同じく、表示側が1つの文字列として描く単位に揃える。
 */
internal fun inlineVisibleText(text: String): String = inlineVisibleLayout(text).text

/**
 * [inlineVisibleText] と同じ見える文字に、**リンクとコードが見える文字のどこに出たか**を添えたもの。
 * [atoms] は原文の記法の開始位置（[InlineSpan.start]）から、見える文字の中の範囲への対応で、入れ子の中のリンクも含む。
 * 見える文字の上で文を切るとき、リンクやコードの内側の句点で切らないために使う（→ docs/dev/system/knowledge_index.md §6）。
 * **見える文字の作り方は [inlineVisibleText] と同じ1つの処理**で、別に書かない。
 */
internal class InlineVisibleLayout(val text: String, val atoms: Map<Int, IntRange>)

internal fun inlineVisibleLayout(text: String): InlineVisibleLayout {
    val scan = scanInlineSyntax(text)
    val escapedBackslashes = scan.escapes.mapTo(HashSet()) { it.start }
    val atoms = HashMap<Int, IntRange>()
    val visible = buildString { appendVisible(text, scan.spans, 0, text.length, escapedBackslashes, atoms) }
    return InlineVisibleLayout(visible, atoms)
}

/**
 * [inlineVisibleText] の文字ごとに、原文のどこの文字かを [drawn] へ足す。[base] は [text] の始まりの位置。
 * **見える文字の作り方は [inlineVisibleText] と同じ1つの処理**で、別に書かない。
 */
internal fun addInlineDrawnOffsets(text: String, base: Int, drawn: DrawnOffsets) {
    val scan = scanInlineSyntax(text)
    StringBuilder().appendVisible(text, scan.spans, 0, text.length, scan.escapes.mapTo(HashSet()) { it.start }, HashMap()) { drawn.add(base + it) }
}

/** リンクの見える文字。`[[note|表示名]]` は表示名、`[[note]]` はノート名、`[ラベル](URL)` はラベル。 */
internal fun linkLabel(text: String, span: InlineSpan): String {
    val content = text.substring(span.contentStart, span.contentEnd)
    return if (span.kind == InlineSpanKind.WikiLink) content.split("|").last() else content
}

/** 記法の外側の文字。エスケープは記号だけを出す（`\*` → `*`）。Obsidianと同じ見え方にする。 */
internal fun plainVisibleText(text: String, from: Int, to: Int, escapedBackslashes: Set<Int>): String =
    buildString { appendPlain(text, from, to, escapedBackslashes) }

/** [onChar] には、足した文字ごとに原文の位置を渡す。 */
private inline fun StringBuilder.appendPlain(text: String, from: Int, to: Int, escapedBackslashes: Set<Int>, onChar: (Int) -> Unit = {}) {
    var index = from
    while (index < to) {
        if (index in escapedBackslashes && index + 1 < to) index++
        append(text[index])
        onChar(index)
        index++
    }
}

private fun StringBuilder.appendVisible(
    text: String,
    spans: List<InlineSpan>,
    from: Int,
    to: Int,
    escapedBackslashes: Set<Int>,
    atoms: MutableMap<Int, IntRange>,
    onChar: ((Int) -> Unit)? = null
) {
    var index = from
    spans.forEach { span ->
        appendPlain(text, index, span.start, escapedBackslashes) { onChar?.invoke(it) }
        val atomStart = length
        when (span.kind) {
            InlineSpanKind.WikiLink, InlineSpanKind.Link -> {
                // ラベルは中身の末尾にある（`[[note|表示名]]` は最後の `|` の後ろ）。
                val label = linkLabel(text, span)
                append(label)
                onChar?.let { (span.contentEnd - label.length until span.contentEnd).forEach(it) }
            }
            InlineSpanKind.Code -> {
                append(text, span.contentStart, span.contentEnd)
                onChar?.let { (span.contentStart until span.contentEnd).forEach(it) }
            }
            InlineSpanKind.BoldItalic,
            InlineSpanKind.Bold,
            InlineSpanKind.Italic,
            InlineSpanKind.Strikethrough ->
                appendVisible(text, span.children, span.contentStart, span.contentEnd, escapedBackslashes, atoms, onChar)
        }
        when (span.kind) {
            InlineSpanKind.WikiLink, InlineSpanKind.Link, InlineSpanKind.Code -> atoms[span.start] = atomStart until length
            else -> Unit
        }
        index = span.endExclusive
    }
    appendPlain(text, index, to, escapedBackslashes) { onChar?.invoke(it) }
}
