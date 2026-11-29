package com.example.newproject.domain

import com.example.newproject.domain.markdown.CalloutRole
import com.example.newproject.domain.markdown.InlineSpanKind
import com.example.newproject.domain.markdown.ListItem
import com.example.newproject.domain.markdown.ListMarker
import com.example.newproject.domain.markdown.MarkdownBlock
import com.example.newproject.domain.markdown.inlineVisibleText
import com.example.newproject.domain.markdown.scanInlineSyntax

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
            INTRO_WORD -> placeIntroBand(blocks, parts, start, end)
        }
    }
    placeTitleNumber(blocks, parts, leadingMark = true)
    placeHeadingNumbers(blocks, parts)
}

/** 役の無い見出しのうち、頭に章・部か `1.1` の番号を持つものに番号の役を置く。題の番号を持つ題は先に役を持つので外れる。 */
private fun placeHeadingNumbers(blocks: List<MarkdownBlock>, parts: MutableList<FormPart>) {
    blocks.forEachIndexed { index, block ->
        val heading = block as? MarkdownBlock.Heading ?: return@forEachIndexed
        if (parts[index] != FormPart.Plain) return@forEachIndexed
        headingNumberOf(inlineVisibleText(heading.text))?.let { parts[index] = FormPart(it) }
    }
}

/**
 * 見出しの表示の文字 [visible] の番号。**章と部の番号の書き方はノートごとにそろっていない**（`---1章 題---`・`第1章：題`・`◆1章`・`# I部 題`）が、
 * どの形も頭の飾りの後ろに「（第）数字＋章か部」を持つので、その番号だけを読む。飾りは字を変えずに淡くする（→ features/note_typesetting.md §5.10）。
 * 数字を持たない見出し（`序章`・`はじめに`）は扉にしない。`1.1` の形の番号は文字の頭にあるときだけ読む（飾りの後ろは読まない）。
 */
internal fun headingNumberOf(visible: String): FormRole.HeadingNumber? {
    val lead = visible.indexOfFirst { it !in HEADING_DECORATIONS }
    if (lead < 0) return null
    ChapterNumber.find(visible.substring(lead))?.let { match ->
        val end = lead + match.value.length
        val trail = visible.indexOfLast { it !in HEADING_DECORATIONS } + 1
        val decorations = listOfNotNull(
            (0 until lead).takeIf { lead > 0 },
            (trail until visible.length).takeIf { trail < visible.length && trail >= end }
        )
        return FormRole.HeadingNumber(lead, end, decorations, door = true)
    }
    val sub = SubNumber.find(visible) ?: return null
    return FormRole.HeadingNumber(0, sub.value.length, emptyList(), door = false)
}

/** 章と部の見出しの頭と末尾に置かれる飾り。長音の `ー` は語の頭に来うるので入れない。 */
private const val HEADING_DECORATIONS = "-‐–—―=＝~〜◆◇■□●○・ \u3000"

/**
 * 章・部・編の番号。**後ろに漢字が続くものは数えない** — `3部署`・`第1部門`・`第1編集部` は語の頭で、章ではない。
 * 仮名や約物や空白が続くもの（`第1章のまとめ`・`第1章：`・`1章 - `）は番号として読む。
 * 漢字は `\p{sc=Han}` で書く。スクリプトの名前の頭に `Is` を付ける書き方は Android 10 からの記法で、`minSdk` 26〜28 の端末では正規表現を組めずに落ちる（→ `RegexApiLevelScanTest`）。
 */
private val ChapterNumber = Regex("^(?:第\\s*[0-9０-９一二三四五六七八九十百]+\\s*[章部編]|[0-9０-９]+\\s*[章部]|[IVXⅠ-Ⅻ]+\\s*部)(?!\\p{sc=Han})")

/** `1.1`・`1.2.5` の形。`1.` のような箇条の番号は数えない。 */
private val SubNumber = Regex("^\\d+(?:\\.\\d+)+(?=\\s|$)")

/**
 * 紹介文の節の、見出しの次のブロックが種類 `quote`・`cite` のコールアウトで、中身が段落と箇条だけなら、帯にする。
 * **中身を段落と箇条に限る** — 帯は深い藍の上に白の字で組むので、コードの窓・表・入れ子の引用のように自分の地の色を持つ部品は置かない。
 */
private fun placeIntroBand(blocks: List<MarkdownBlock>, parts: MutableList<FormPart>, start: Int, end: Int) {
    val index = start + 1
    if (index >= end || parts[index] != FormPart.Plain) return
    val quote = blocks[index] as? MarkdownBlock.Blockquote ?: return
    val callout = quote.content.callout ?: return
    if (callout.role != CalloutRole.Quote || quote.content.blocks.isEmpty()) return
    if (hasPaperColoredInline(callout.title) || !quote.content.blocks.all(::fitsIntroBand)) return
    parts[index] = FormPart(FormRole.IntroBand)
}

/**
 * 帯の中に置けるブロックか。段落と、チェックボックスの無い箇条で、**リンク・インラインのコード・取り消し線を含まない**もの —
 * これらは本文の紙の上で読める色（藍・淡い面・淡い字）で描かれ、深い藍の帯の上では読めない。コールアウトの題も同じに見る（呼び手）。
 */
private fun fitsIntroBand(block: MarkdownBlock): Boolean = when (block) {
    is MarkdownBlock.Paragraph -> block.text.lines().none(::hasPaperColoredInline)
    is MarkdownBlock.ListBlock -> block.items.none { it.checked != null || hasPaperColoredInline(it.text) }
    else -> false
}

/**
 * 紙の上の色で描く記法を含むか。**表示と同じ解釈器（[scanInlineSyntax]）で読む** — 文字の一致で探すと、閉じない `` ` `` や `~~`、
 * エスケープした記号まで記法に数え、紙の色の装飾を持たない引用を帯から外す（→ lessons L51）。段落は描くとおり1行ずつ読む。
 */
private fun hasPaperColoredInline(text: String): Boolean =
    text.lines().any { line -> scanInlineSyntax(line).flatten().any { it.kind in PaperColoredSpans } }

private val PaperColoredSpans = setOf(InlineSpanKind.WikiLink, InlineSpanKind.Link, InlineSpanKind.Code, InlineSpanKind.Strikethrough)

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
 * 情報カードの行なら、項目名と値の切れ目。段を持たない点の項目で、原文が `項目：値`（`:` も可。値は空でもよい）の形のときだけ。
 * 項目名は表示の文字で [INFO_KEY_MAX_CHARS] 字以下で文字を含む — 「例：…」のような文の項目まで行にしないため。
 * **区切りは原文で探し、項目名・区切り・値を別々に表示の文字にしてつないだものが、項目全体の表示の文字と一致するときだけ返す**（用語集の [glossarySplitOf] と同じ）。
 * 一致しなければ区切りがリンクやコードの中にある（`[参考：公式](…)`・`[[2025：記録]]`・`` `key: value` ``）。
 * 区切りの直後が `//` なら URL の頭（`https://…`）なので返さない。
 */
internal fun infoSplitOf(item: ListItem): InfoSplit? {
    if (item.depth != 0 || item.checked != null || item.marker !is ListMarker.Bullet) return null
    val match = InfoItem.matchEntire(item.text) ?: return null
    val (rawKey, separator, rawValue) = match.destructured
    if (rawValue.startsWith("//")) return null
    val key = inlineVisibleText(rawKey)
    val value = inlineVisibleText(rawValue)
    if (key.length > INFO_KEY_MAX_CHARS || key.none(Char::isLetter)) return null
    if (inlineVisibleText(item.text) != key + separator + value) return null
    val valueStart = key.length + separator.length
    val status = key == STATUS_KEY && value.isNotBlank()
    return InfoSplit(keyEnd = key.length, valueStart = valueStart, status = status)
}

/** 項目名は区切りと空白を含まず、区切りの前後の空白（全角も）は区切りに数える。 */
private val InfoItem = Regex("^([^:：\\s　]+)([\\s　]*[:：][\\s　]*)(.*)$")

private const val INFO_WORD = "概要"

private val POINT_WORDS = setOf("要点メモ", "要点")

private const val RELATED_WORD = "関連"

private const val INTRO_WORD = "紹介文"

/** 自分の言葉の札を添える見出し。節には面を敷かない（→ features/note_typesetting.md 判断24）。 */
private const val OWN_WORDS_WORD = "コメント"

private const val STATUS_KEY = "ステータス"

/** 情報カードの項目名の字数の上限（表示の文字）。「ステータス」「現在位置」は5字以下。 */
private const val INFO_KEY_MAX_CHARS = 10
