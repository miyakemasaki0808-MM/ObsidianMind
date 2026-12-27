package com.example.newproject.domain.markdown

/** 画面に出る文字ごとの、原文の中の位置。小さい順に並ぶ。 */
internal class DrawnOffsets(capacity: Int) {
    private var offsets = IntArray(capacity.coerceAtLeast(1))

    var size = 0
        private set

    operator fun get(index: Int): Int = offsets[index]

    fun add(offset: Int) {
        if (size == offsets.size) offsets = offsets.copyOf(size * 2)
        offsets[size++] = offset
    }
}

/**
 * ブロックを書き戻した原文 [markdown]（→ [blocksToMarkdown]）の中で、画面に出る文字がどこにあるか。
 *
 * 読んだ割合は画面に出る文字で数えて記録するので、原文を割る側も同じ文字で数える。原文の長さで割ると、
 * リンク先のような画面に出ない文字が後ろにあるだけで、まだ出していない文が読んだ側に入る。
 *
 * 部品（段落・項目・引用の行・セル）の間は、見開きの計測と同じく1字と数える（`measureSpreadBlock` の `offsets`）。
 * 部品は原文に描く順で現れるので、前の部品の後ろから順に探す。**同じ文字が記号の側に先に見つかっても、位置は手前へしかずれない** —
 * 読んでいない文を読んだ側へ入れる向きにはならない。
 */
internal fun drawnOffsetsIn(block: MarkdownBlock, markdown: String): DrawnOffsets {
    val drawn = DrawnOffsets(markdown.length)
    var cursor = 0
    drawnPartsOf(block).forEachIndexed { index, part ->
        if (index > 0) drawn.add(cursor)
        val start = markdown.indexOf(part.source, cursor)
        if (start < 0) {
            // 原文に続けて現れない部品。手前の位置に置いて、読んだ側を長くしない。
            repeat(part.source.length) { drawn.add(cursor) }
        } else {
            if (part.isCode) part.source.indices.forEach { drawn.add(start + it) } else addInlineDrawnOffsets(part.source, start, drawn)
            cursor = start + part.source.length
        }
    }
    return drawn
}

/** 1つの文字列として描く単位の原文。[isCode] なら記法を読まずにそのまま描く。 */
private class DrawnPart(val source: String, val isCode: Boolean = false)

private fun drawnPartsOf(block: MarkdownBlock): List<DrawnPart> = when (block) {
    is MarkdownBlock.Paragraph -> listOf(DrawnPart(block.text))
    is MarkdownBlock.Heading -> listOf(DrawnPart(block.text))
    is MarkdownBlock.ListBlock -> block.items.map { DrawnPart(it.text) }
    is MarkdownBlock.CodeBlock -> listOf(DrawnPart(block.code.trimEnd(), isCode = true))
    is MarkdownBlock.Table -> (block.headers + block.renderedRows().flatten()).map { DrawnPart(it.trim()) }
    is MarkdownBlock.Blockquote -> listOfNotNull(block.content.callout?.let { DrawnPart(it.title) }) + block.content.blocks.flatMap { child ->
        // 引用の中の段落は、行ごとに描く。
        if (child is MarkdownBlock.Paragraph) child.text.lines().map { DrawnPart(it) } else drawnPartsOf(child)
    }
    is MarkdownBlock.Image, MarkdownBlock.HorizontalRule -> emptyList()
}
