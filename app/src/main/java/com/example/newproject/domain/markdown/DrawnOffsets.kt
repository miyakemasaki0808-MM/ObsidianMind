package com.example.newproject.domain.markdown

/**
 * 画面に出る文字ごとの、原文 [markdown] の中の位置と、**その文字の手前で原文を割るときの位置**。どちらも小さい順に並ぶ。
 * 2つは、記法の頭で違う — `**太字**` の「太」の手前で割るなら `**` の手前、リンクの中の文字ならリンクの頭になる。
 */
internal class DrawnOffsets(private val markdown: String) {
    private var offsets = IntArray(markdown.length.coerceAtLeast(1))
    private var cuts = IntArray(offsets.size)

    var size = 0
        private set

    fun add(offset: Int, cut: Int) {
        if (size == offsets.size) {
            offsets = offsets.copyOf(size * 2)
            cuts = cuts.copyOf(size * 2)
        }
        offsets[size] = offset
        cuts[size] = cut
        size++
    }

    /**
     * 画面に出る文字を割合 [fraction]（1未満）まで出したところで、原文を割る位置。**文や行の区切りまで手前へ寄せる。**
     * 区切りは画面に出た文字と行の頭だけで見る。リンク先の `?` を文の終わりとみなすと、リンクの途中で割れる。
     */
    fun cutAt(fraction: Float): Int {
        val shown = (size * fraction).toInt()
        if (shown == 0) return 0
        val snapped = (shown downTo (shown - SNAP_REACH).coerceAtLeast(0) + 1).firstOrNull {
            markdown.getOrNull(cuts[it] - 1) == '\n' || markdown.getOrNull(offsets[it - 1]) in SENTENCE_ENDS
        }
        return cuts[snapped ?: shown]
    }

    private companion object {
        /** 区切りを探して手前へ寄せる距離（画面に出る文字の数）。 */
        const val SNAP_REACH = 120

        val SENTENCE_ENDS = setOf('。', '！', '？', '!', '?')
    }
}

/**
 * ブロックを書き戻した原文 [markdown]（→ [blocksToMarkdown]）の中で、画面に出る文字がどこにあるか。
 *
 * 読んだ割合は画面に出る文字で数えて記録するので、原文を割る側も同じ文字で数える。原文の長さで割ると、
 * リンク先のような画面に出ない文字が後ろにあるだけで、まだ出していない文が読んだ側に入る。
 *
 * 部品（段落・項目・引用の行・コードの行・セル）の間は、見開きの計測と同じく1字と数える（`measureSpreadBlock` の `offsets`）。
 * 部品は原文に描く順で現れるので、前の部品の後ろから順に探す。同じ文字が先に見つかっても位置は手前へしかずれず、
 * 読んでいない文を読んだ側へ入れる向きにはならない。
 * **部品は原文の1行に収まる単位に分ける。** 引用を書き戻すと行ごとに `> ` が付くので、複数行のまま探すと、
 * 自分の所では見つからずに、後ろの同じ行に当たって間の文を飛び越える。
 * **画面に出ないセルも順に探し、位置だけを送る。** 飛ばすと、次の行のセルをその中（リンクの途中など）に見つける。
 */
internal fun drawnOffsetsIn(block: MarkdownBlock, markdown: String): DrawnOffsets {
    val drawn = DrawnOffsets(markdown)
    var cursor = 0
    var isFirst = true
    sourcePartsOf(block).forEach { part ->
        val start = markdown.indexOf(part.source, cursor)
        if (part.look != PartLook.Hidden) {
            // 部品の頭で割るなら、記号（`- `・`> `・`| `）ごと後ろ側に残るよう、行の頭まで戻る。同じ行の2つ目のセルはその場で割る。
            val lineStart = markdown.lastIndexOf('\n', start - 1) + 1
            val head = if (lineStart > cursor) lineStart else start
            if (!isFirst) drawn.add(cursor, head)
            isFirst = false
            if (part.look == PartLook.Code) {
                part.source.indices.forEach { drawn.add(start + it, if (it == 0) head else start + it) }
            } else {
                addInlineDrawnOffsets(part.source, start, head, drawn)
            }
        }
        cursor = start + part.source.length
    }
    return drawn
}

/** 部品の描き方。[Code] は記法を読まずにそのまま描く。[Hidden] は原文にあるが描かない。 */
private enum class PartLook { Inline, Code, Hidden }

/** 1つの文字列として描く単位の原文。コードだけは行ごとに分ける。 */
private class SourcePart(val source: String, val look: PartLook = PartLook.Inline)

private fun sourcePartsOf(block: MarkdownBlock): List<SourcePart> = when (block) {
    is MarkdownBlock.Paragraph -> listOf(SourcePart(block.text))
    is MarkdownBlock.Heading -> listOf(SourcePart(block.text))
    is MarkdownBlock.ListBlock -> block.items.map { SourcePart(it.text) }
    is MarkdownBlock.CodeBlock -> block.code.trimEnd().lines().map { SourcePart(it, PartLook.Code) }
    is MarkdownBlock.Table -> block.headers.map { SourcePart(it.trim()) } + block.renderedRows().zip(block.rows).flatMap { (drawn, row) ->
        drawn.map { SourcePart(it.trim()) } + row.drop(drawn.size).map { SourcePart(it.trim(), PartLook.Hidden) }
    }
    is MarkdownBlock.Blockquote -> listOfNotNull(block.content.callout?.let { SourcePart(it.title) }) + block.content.blocks.flatMap { child ->
        // 引用の中の段落は、行ごとに描く。
        if (child is MarkdownBlock.Paragraph) child.text.lines().map { SourcePart(it) } else sourcePartsOf(child)
    }
    is MarkdownBlock.Image, MarkdownBlock.HorizontalRule -> emptyList()
}
