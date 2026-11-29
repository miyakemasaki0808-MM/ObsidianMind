package com.example.newproject.domain

import com.example.newproject.domain.markdown.ListItem
import com.example.newproject.domain.markdown.ListMarker
import com.example.newproject.domain.markdown.MarkdownBlock
import com.example.newproject.domain.markdown.inlineVisibleText

// 読書ノートの部品（→ `docs/dev/features/note_typesetting.md` §5.10 の読書ノート）。技術書と同じく、
// 部品は見出しの語で見つけ、その見出しの節の中だけで効く。どの部品もブロックの並びと番号を変えない（→ 同 判断18）。

/** 読書ノートの部品を [parts] に置く。[parts] はブロックと同じ長さで、呼ぶ前はどれも役なし。 */
internal fun placeReadingNoteParts(blocks: List<MarkdownBlock>, parts: MutableList<FormPart>) {
    for (start in blocks.indices) {
        val heading = blocks[start] as? MarkdownBlock.Heading ?: continue
        val end = sectionEnd(blocks, start, heading.level)
        when (headingWord(heading.text)) {
            INFO_WORD -> placeInfoCard(blocks, parts, start, end)
            in POINT_WORDS -> placeLeadingLists(blocks, parts, start, end, FormRole.PointCards)
            RELATED_WORD -> placeLeadingLists(blocks, parts, start, end, FormRole.RelatedChips)
            OWN_WORDS_WORD -> if (parts[start] == FormPart.Plain) parts[start] = FormPart(FormRole.OwnWordsHeading)
        }
    }
}

/**
 * 節の頭の箇条（最初の小見出しより前）のうち、どの項目も段を持たない点の項目で、空でない箇条に [role] を置く。
 * **小見出しより後ろは当てない** — 要点メモの節は後ろに「コード一覧」の小見出しと表が続くことがあり、そこは要点ではない。
 */
private fun placeLeadingLists(blocks: List<MarkdownBlock>, parts: MutableList<FormPart>, start: Int, end: Int, role: FormRole) {
    for (index in start + 1 until end) {
        val block = blocks[index]
        if (block is MarkdownBlock.Heading) return
        val list = block as? MarkdownBlock.ListBlock ?: continue
        if (parts[index] != FormPart.Plain || !list.items.all(::isPlainTopItem)) continue
        parts[index] = FormPart(role)
    }
}

/** 段を持たない点の項目で、表示の文字が空でない。 */
private fun isPlainTopItem(item: ListItem): Boolean =
    item.depth == 0 && item.checked == null && item.marker is ListMarker.Bullet && inlineVisibleText(item.text).isNotBlank()

/**
 * 概要の節の、見出しの次のブロックが `項目：値` の箇条なら、見出しとその箇条を情報カードの箱に入れる。
 * **箱は見出しと箇条だけ** — 後ろに続く表紙の画像などは箱の外に出す（見開きは画像をページの高さへ縮めて置き、箱の端の余白と取り合う）。
 */
private fun placeInfoCard(blocks: List<MarkdownBlock>, parts: MutableList<FormPart>, start: Int, end: Int) {
    val listIndex = start + 1
    if (listIndex >= end) return
    val list = blocks[listIndex] as? MarkdownBlock.ListBlock ?: return
    if (parts[start] != FormPart.Plain || parts[listIndex] != FormPart.Plain) return
    val splits = list.items.map(::infoSplitOf)
    if (splits.isEmpty() || null in splits) return
    parts[start] = FormPart(FormRole.BoxLabel, FormBox(FormBoxKind.Info, first = true, last = false))
    parts[listIndex] = FormPart(FormRole.InfoRows(splits.filterNotNull()), FormBox(FormBoxKind.Info, first = false, last = true))
}

/**
 * 情報カードの行なら、項目名と値の切れ目。段を持たない点の項目で、表示の文字が `項目：値`（`:` も可。値は空でもよい）の形のときだけ。
 * 項目名は [INFO_KEY_MAX_CHARS] 字以下で文字を含む — 「例：…」のような文の項目まで行にしないため。
 */
internal fun infoSplitOf(item: ListItem): InfoSplit? {
    if (item.depth != 0 || item.checked != null || item.marker !is ListMarker.Bullet) return null
    val visible = inlineVisibleText(item.text)
    val match = InfoItem.matchEntire(visible) ?: return null
    val key = match.groupValues[1]
    if (key.length > INFO_KEY_MAX_CHARS || key.none(Char::isLetter)) return null
    val valueStart = key.length + match.groupValues[2].length
    val status = key == STATUS_KEY && visible.substring(valueStart).isNotBlank()
    return InfoSplit(keyEnd = key.length, valueStart = valueStart, status = status)
}

/** 項目名は区切りと空白を含まず、区切りの前後の空白（全角も）は区切りに数える。 */
private val InfoItem = Regex("^([^:：\\s　]+)([\\s　]*[:：][\\s　]*)(.*)$")

private const val INFO_WORD = "概要"

private val POINT_WORDS = setOf("要点メモ", "要点")

private const val RELATED_WORD = "関連"

/** 自分の言葉の札を添える見出し。節には面を敷かない（→ features/note_typesetting.md 判断24）。 */
private const val OWN_WORDS_WORD = "コメント"

private const val STATUS_KEY = "ステータス"

/** 情報カードの項目名の字数の上限（表示の文字）。「ステータス」「現在位置」は5字以下。 */
private const val INFO_KEY_MAX_CHARS = 10
