package com.example.newproject.domain

import com.example.newproject.domain.markdown.ListItem
import com.example.newproject.domain.markdown.ListMarker
import com.example.newproject.domain.markdown.MarkdownBlock
import com.example.newproject.domain.markdown.inlineVisibleText
import com.example.newproject.model.NoteForm

/**
 * 型に意味のある部品（層3）で、1つのブロックが担う役（→ `docs/dev/features/note_typesetting.md` §5.10）。ブロックごとに1つ。
 *
 * **部品はブロックを足さず消さず動かさない**（→ 同 判断18）。役は「そのブロックをどう組むか」だけを決め、
 * 節の判定・進捗・読む位置・末尾の余白・見開きは今のブロックの番号のまま読む。
 */
internal data class FormPart(
    val role: FormRole = FormRole.Plain,
    /** ブロックが入る箱の切れ端。箱に入らなければ null。 */
    val box: FormBox? = null
) {
    companion object {
        val Plain = FormPart()
    }
}

/** ブロックの組み方。 */
internal sealed interface FormRole {
    /** 層1・層2のまま組む。 */
    data object Plain : FormRole

    /** 箱の頭の小さな言葉として組む見出し。 */
    data object BoxLabel : FormRole

    /** 箱の頭の見出し。段の大きさのまま、上の余白と藍の線を付けず、字を箱の色にする。 */
    data object BoxHeading : FormRole

    /** 節の頭の小さな言葉として組む見出し（レベルの見出し）。箱に入らない。 */
    data object LevelLabel : FormRole

    /** 淡い面の札として組む短い段落（レベルの値）。 */
    data object LevelChip : FormRole

    /**
     * 頭に採番を持つ題（最初の H1）。表示の文字の [start] から [prefixLength] 字が採番で、字は変えず書式だけを変える。
     * [start] は採番の前の記号（読書ノートの `📘 `）の字数で、技術書は 0。
     */
    data class TitleNumber(val prefixLength: Int, val start: Int = 0) : FormRole

    /** 用語集として組む箇条。[splits] は項目ごとの語と説明の切れ目で、項目と同じ数。 */
    data class Glossary(val splits: List<GlossarySplit>) : FormRole

    /** リード文の書式で組む段落。 */
    data object BoxLead : FormRole

    /** 情報カードの行として組む箇条（読書ノートの概要）。[splits] は項目ごとの項目名と値の切れ目で、項目と同じ数。 */
    data class InfoRows(val splits: List<InfoSplit>) : FormRole

    /** 要点カードとして組む箇条（読書ノートの要点メモ）。頭の番号は描くだけで、字ではない。 */
    data object PointCards : FormRole

    /** 関連の札として組む箇条（読書ノートの関連）。項目ごとに丸い札にする。 */
    data object RelatedChips : FormRole

    /** 字の後ろに「自分の言葉」の札を置く見出し（読書ノートのコメント）。札はノートの字ではない。 */
    data object OwnWordsHeading : FormRole

    /**
     * 頭に番号を持つ見出し（読書ノートの章・部と `1.1` の小見出し）。表示の文字の [numberStart] から [numberEnd] の手前までが番号、
     * [decorations] は頭と末尾の飾り（`---`・`◆`）。字は変えず書式だけを変える。[door] なら章の扉で、段に関わらず藍の短い線を付ける。
     */
    data class HeadingNumber(val numberStart: Int, val numberEnd: Int, val decorations: List<IntRange>, val door: Boolean) : FormRole

    /** 紹介文の帯として組む引用（読書ノートの紹介文の `[!quote]`）。中身は段落と箇条だけ。 */
    data object IntroBand : FormRole
}

/** 点を描くか。**描かない箇条は、引用の照らし直しの文字も点を持たない**（→ `MemoPassages`）。 */
internal val FormRole.drawsListMarker: Boolean
    get() = this !is FormRole.Glossary && this !is FormRole.InfoRows && this != FormRole.PointCards && this != FormRole.RelatedChips

/**
 * 情報カードの1行の切れ目。**表示の文字で数える**（用語集の [GlossarySplit] と同じ）。
 * [keyEnd] までが項目名、[valueStart] からが値で、間は区切り（`：` と前後の空白）。区切りは文字として残し、描かない。
 * [status] ならステータスの行で、値を札にする（値が空なら偽）。
 */
internal data class InfoSplit(val keyEnd: Int, val valueStart: Int, val status: Boolean = false)

/**
 * 用語集の1項目の切れ目。**表示の文字（記法を消した文字 → [inlineVisibleText]）で数える。**
 * [termEnd] までが語、[descStart] からが説明で、間は区切り（`: `・`：`）。区切りは文字として残し、描かない。
 */
internal data class GlossarySplit(val termEnd: Int, val descStart: Int)

/** 箱の種類。 */
internal enum class FormBoxKind {
    /** 目的の箱（藍の淡い面）。 */
    Purpose,

    /** 注意点の箱（黄土の淡い面）。 */
    Caution,

    /** 読書ノートの情報カード（淡い面）。 */
    Info
}

/**
 * 箱の切れ端（→ 同 判断19）。箱はブロックごとの切れ端で描き、[first] のブロックが箱の上の余白を、[last] のブロックが下の余白を持つ。
 * 間のブロックはブロックの間を箱の面で埋める。
 */
internal data class FormBox(val kind: FormBoxKind, val first: Boolean, val last: Boolean)

/**
 * ノートの型と解析済みのブロックから、ブロックごとの役を決める。**返す一覧の長さはいつもブロックの数と同じ。**
 * 本文の長さに比例するので、本文の解析と一緒に Main の外で呼ぶ。
 */
internal fun formPartsOf(form: NoteForm, blocks: List<MarkdownBlock>): List<FormPart> {
    val parts = MutableList(blocks.size) { FormPart.Plain }
    when (form) {
        NoteForm.TechBook -> placeTechBookParts(blocks, parts)
        NoteForm.ReadingNote -> placeReadingNoteParts(blocks, parts)
        NoteForm.Standard -> Unit
    }
    return parts
}

/** 技術書の部品（→ 同 §5.10 の技術書）。 */
private fun placeTechBookParts(blocks: List<MarkdownBlock>, parts: MutableList<FormPart>) {
    for (start in blocks.indices) {
        val heading = blocks[start] as? MarkdownBlock.Heading ?: continue
        val end = boxEnd(blocks, start, sectionEnd(blocks, start, heading.level))
        // 箱は重ねない。先に置いた箱のブロックを含むなら置かない。
        if ((start until end).any { parts[it].box != null }) continue
        val word = headingWord(heading.text)
        when {
            word == PURPOSE_WORD -> placePurposeBox(blocks, parts, start, end)
            word.startsWith(CAUTION_WORD) -> placeCautionBox(blocks, parts, start, end)
            word == GLOSSARY_WORD -> placeGlossaries(blocks, parts, start, sectionEnd(blocks, start, heading.level))
            word == LEVEL_WORD -> placeLevel(blocks, parts, start, sectionEnd(blocks, start, heading.level))
        }
    }
    placeTitleNumber(blocks, parts, leadingMark = false)
}

/**
 * 最初のブロックが頭に採番を持つ H1 なら、採番の字を小さな等幅の字にする。採番は記法の外にあり、表示の文字と原文の頭が一致するときだけ。
 * [leadingMark] なら、採番の前の記号（読書ノートの題の `📘 ` → 文字でも数字でもない字）を飛ばしてから採番を探す。
 */
internal fun placeTitleNumber(blocks: List<MarkdownBlock>, parts: MutableList<FormPart>, leadingMark: Boolean) {
    val title = blocks.firstOrNull() as? MarkdownBlock.Heading ?: return
    if (title.level != 1 || parts[0] != FormPart.Plain) return
    val visible = inlineVisibleText(title.text)
    val start = if (leadingMark) visible.indexOfFirst(Char::isLetterOrDigit).takeIf { it >= 0 } ?: return else 0
    val prefix = TitleNumberPrefix.find(visible.substring(start))?.value ?: return
    val end = start + prefix.length
    if (!title.text.startsWith(visible.substring(0, end)) || visible.length == end) return
    parts[0] = FormPart(FormRole.TitleNumber(prefix.length, start))
}


/** 目的の節が見出しと段落だけでできていれば、見出しを箱の頭の言葉に、段落をリード文にして箱に入れる。 */
private fun placePurposeBox(blocks: List<MarkdownBlock>, parts: MutableList<FormPart>, start: Int, end: Int) {
    if (end <= start + 1) return
    if ((start + 1 until end).any { blocks[it] !is MarkdownBlock.Paragraph }) return
    for (index in start until end) {
        parts[index] = FormPart(
            role = if (index == start) FormRole.BoxLabel else FormRole.BoxLead,
            box = FormBox(FormBoxKind.Purpose, first = index == start, last = index == end - 1)
        )
    }
}

/**
 * 注意点の節を、見出しを箱の頭にして箱に入れる。中のブロック（箇条・コード・引用・小見出し）は層1・層2のまま組む。
 * **画像を含む節は箱にしない** — 見開きは画像をページの高さへ縮めて置くので、箱の端の余白と取り合う。
 */
private fun placeCautionBox(blocks: List<MarkdownBlock>, parts: MutableList<FormPart>, start: Int, end: Int) {
    if (end <= start + 1) return
    if ((start + 1 until end).any { blocks[it] is MarkdownBlock.Image }) return
    for (index in start until end) {
        parts[index] = FormPart(
            role = if (index == start) FormRole.BoxHeading else FormRole.Plain,
            box = FormBox(FormBoxKind.Caution, first = index == start, last = index == end - 1)
        )
    }
}

/**
 * レベルの節の最初のブロックが短い段落（[LEVEL_MAX_CHARS] 字以下・リンクだけでない）なら、見出しを小さな言葉に、段落を札にする。
 * **節は動かさない**（→ features/note_typesetting.md 判断18）。箱の中の節は箱のまま組む。
 */
private fun placeLevel(blocks: List<MarkdownBlock>, parts: MutableList<FormPart>, start: Int, end: Int) {
    val value = start + 1
    if (value >= end) return
    val paragraph = blocks[value] as? MarkdownBlock.Paragraph ?: return
    if (parts[start].box != null || parts[value].box != null) return
    val visible = inlineVisibleText(paragraph.text)
    if (visible.isBlank() || visible.length > LEVEL_MAX_CHARS || isLinkOnly(paragraph.text)) return
    parts[start] = parts[start].copy(role = FormRole.LevelLabel)
    parts[value] = parts[value].copy(role = FormRole.LevelChip)
}

/** 関連知識の節の中で、どの項目も `**語**: 説明` の形の箇条を用語集にする。1つでも形の違う項目があれば、その箇条は今の箇条のまま。 */
private fun placeGlossaries(blocks: List<MarkdownBlock>, parts: MutableList<FormPart>, start: Int, end: Int) {
    for (index in start + 1 until end) {
        val list = blocks[index] as? MarkdownBlock.ListBlock ?: continue
        val splits = list.items.map(::glossarySplitOf)
        if (splits.isEmpty() || null in splits) continue
        parts[index] = parts[index].copy(role = FormRole.Glossary(splits.filterNotNull()))
    }
}

/**
 * 用語集の項目なら、語と説明の切れ目。段を持たない点の項目で、`**語**: 説明`（`：` も可）の形のときだけ。
 * **切れ目は表示の文字で、語・区切り・説明を別々に表示の文字にしてつないだものが、項目全体の表示の文字と一致するときだけ返す** —
 * 一致しなければ描く側の文字の上で切れ目がずれるので、当てない。
 */
internal fun glossarySplitOf(item: ListItem): GlossarySplit? {
    if (item.depth != 0 || item.checked != null || item.marker !is ListMarker.Bullet) return null
    val match = GlossaryItem.matchEntire(item.text) ?: return null
    val term = inlineVisibleText("**" + match.groupValues[1] + "**")
    val separator = match.groupValues[2]
    if (term.isEmpty() || inlineVisibleText(item.text) != term + separator + inlineVisibleText(match.groupValues[3])) return null
    return GlossarySplit(termEnd = term.length, descStart = term.length + separator.length)
}

private val GlossaryItem = Regex("^\\*\\*(.+?)\\*\\*(\\s*[:：]\\s*)(\\S.*)$")

/** [start] の見出しの節の終わり（同じか浅い段の次の見出し、無ければ本文の末尾）。`buildNoteSectionModel` と同じ区切り方。 */
internal fun sectionEnd(blocks: List<MarkdownBlock>, start: Int, level: Int): Int =
    (start + 1 until blocks.size).firstOrNull { (blocks[it] as? MarkdownBlock.Heading)?.level?.let { next -> next <= level } == true }
        ?: blocks.size

/**
 * 箱に入れる範囲の終わり。節の末尾から続く、次のものは箱の外に出す。
 * - **リンク1つだけの段落** — 技術書のノートは末尾に目次へ戻るリンクを置くことが多く、最後の節の箱に目次への道が入ってしまう（→ 同 §5.10）
 * - **中身の無い見出し** — 箱は見出しで終わらない。見開きの計測は、箱の下の余白を見出しの脇の印の最低の高さと合算しない（→ `withBoxEdges`）
 */
private fun boxEnd(blocks: List<MarkdownBlock>, start: Int, sectionEnd: Int): Int {
    var end = sectionEnd
    while (end > start + 1) {
        val last = blocks[end - 1]
        if (last is MarkdownBlock.Heading || (last as? MarkdownBlock.Paragraph)?.let { isLinkOnly(it.text) } == true) end-- else break
    }
    return end
}

/** 段落がリンク1つだけか（`[[ノート|表示名]]` か `[表示名](先)`）。 */
internal fun isLinkOnly(text: String): Boolean {
    val trimmed = text.trim()
    return WikiLinkOnly.matches(trimmed) || MarkdownLinkOnly.matches(trimmed)
}

private val WikiLinkOnly = Regex("^\\[\\[[^\\[\\]]+]]$")
private val MarkdownLinkOnly = Regex("^\\[[^\\[\\]]*]\\([^()]*\\)$")

private const val PURPOSE_WORD = "目的"

/** 「注意点（シニアエンジニアからのコードレビュー）」のように後ろに続く見出しも当てる。 */
private const val CAUTION_WORD = "注意点"

private const val GLOSSARY_WORD = "関連知識"

private const val LEVEL_WORD = "レベル"

/**
 * 題の頭の採番。4桁の数字に、`_` でつないだ3〜4字の英数字の組（数字を1つは含む）が続き、`_` で終わる（`0500_000F_B026_`）。
 * 組に数字を求めるのは、`0500_000F_B01E_VSCode_Settings` の `VSCode_` のような題の語を採番に数えないため。
 */
private val TitleNumberPrefix = Regex("^\\d{4}(?:_(?=[A-Za-z]*\\d)[0-9A-Za-z]{3,4})+_")

/** レベルの札にする段落の字数の上限（表示の文字・UTF-16）。「🧑‍💻 Intermediate」は18。 */
private const val LEVEL_MAX_CHARS = 24
