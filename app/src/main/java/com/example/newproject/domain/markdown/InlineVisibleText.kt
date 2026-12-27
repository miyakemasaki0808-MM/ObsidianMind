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
 * [inlineVisibleText] の文字ごとに、原文のどこの文字かと、その手前で割る位置を [drawn] へ足す。
 * [base] は [text] の始まりの位置、[head] は最初の文字の手前で割る位置。
 * **見える文字の作り方は [inlineVisibleText] と同じ1つの処理**で、別に書かない。
 */
internal fun addInlineDrawnOffsets(text: String, base: Int, head: Int, drawn: DrawnOffsets) {
    val scan = scanInlineSyntax(text)
    val escapedBackslashes = scan.escapes.mapTo(HashSet()) { it.start }
    StringBuilder().appendVisible(text, scan.spans, 0, text.length, escapedBackslashes, HashMap(), InlineDrawnRecorder(drawn, base, head))
}

/** 見える文字を足すたびに、原文の位置を [drawn] へ控える。[opened] は、次の文字の手前で割る位置（記法の頭か部品の頭。無ければ -1）。 */
private class InlineDrawnRecorder(private val drawn: DrawnOffsets, private val base: Int, private var opened: Int) {
    /** 記法が始まった。次の文字の手前で割るなら、記号ごと後ろ側に残す。 */
    fun open(start: Int) {
        if (opened < 0) opened = base + start
    }

    fun char(index: Int) {
        drawn.add(base + index, if (opened >= 0) opened else base + index)
        opened = -1
    }

    /** リンクの見える文字。途中で割るとリンク先が片側に残って記法が壊れるので、どの文字の手前でもリンクの頭で割る。 */
    fun link(label: IntRange) {
        label.forEach { drawn.add(base + it, opened) }
        if (!label.isEmpty()) opened = -1
    }
}

/** リンクの見える文字。`[[note|表示名]]` は表示名、`[[note]]` はノート名、`[ラベル](URL)` はラベル。 */
internal fun linkLabel(text: String, span: InlineSpan): String {
    val content = text.substring(span.contentStart, span.contentEnd)
    return if (span.kind == InlineSpanKind.WikiLink) content.split("|").last() else content
}

/** 記法の外側の文字。エスケープは記号だけを出す（`\*` → `*`）。Obsidianと同じ見え方にする。 */
internal fun plainVisibleText(text: String, from: Int, to: Int, escapedBackslashes: Set<Int>): String =
    buildString { appendPlain(text, from, to, escapedBackslashes) }

/** [onEscape] には落とした `\` の、[onChar] には足した文字の、原文の位置を渡す。 */
private inline fun StringBuilder.appendPlain(
    text: String,
    from: Int,
    to: Int,
    escapedBackslashes: Set<Int>,
    onEscape: (Int) -> Unit = {},
    onChar: (Int) -> Unit = {}
) {
    var index = from
    while (index < to) {
        val isEscape = index in escapedBackslashes && index + 1 < to
        if (isEscape) onEscape(index++)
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
    recorder: InlineDrawnRecorder? = null
) {
    var index = from
    spans.forEach { span ->
        appendPlain(text, index, span.start, escapedBackslashes, { recorder?.open(it) }, { recorder?.char(it) })
        recorder?.open(span.start)
        val atomStart = length
        when (span.kind) {
            InlineSpanKind.WikiLink, InlineSpanKind.Link -> {
                // ラベルは中身の末尾にある（`[[note|表示名]]` は最後の `|` の後ろ）。
                val label = linkLabel(text, span)
                append(label)
                recorder?.link(span.contentEnd - label.length until span.contentEnd)
            }
            InlineSpanKind.Code -> {
                append(text, span.contentStart, span.contentEnd)
                recorder?.let { (span.contentStart until span.contentEnd).forEach(it::char) }
            }
            InlineSpanKind.BoldItalic,
            InlineSpanKind.Bold,
            InlineSpanKind.Italic,
            InlineSpanKind.Strikethrough ->
                appendVisible(text, span.children, span.contentStart, span.contentEnd, escapedBackslashes, atoms, recorder)
        }
        when (span.kind) {
            InlineSpanKind.WikiLink, InlineSpanKind.Link, InlineSpanKind.Code -> atoms[span.start] = atomStart until length
            else -> Unit
        }
        index = span.endExclusive
    }
    appendPlain(text, index, to, escapedBackslashes, { recorder?.open(it) }, { recorder?.char(it) })
}
