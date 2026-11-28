package com.example.newproject.domain

import com.example.newproject.domain.markdown.MarkdownBlock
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

    /** リード文の書式で組む段落。 */
    data object BoxLead : FormRole
}

/** 箱の種類。 */
internal enum class FormBoxKind {
    /** 目的の箱（藍の淡い面）。 */
    Purpose,

    /** 注意点の箱（黄土の淡い面）。 */
    Caution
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
    if (form != NoteForm.TechBook) return parts
    for (start in blocks.indices) {
        val heading = blocks[start] as? MarkdownBlock.Heading ?: continue
        val end = boxEnd(blocks, start, sectionEnd(blocks, start, heading.level))
        // 箱は重ねない。先に置いた箱のブロックを含むなら置かない。
        if ((start until end).any { parts[it].box != null }) continue
        val word = headingWord(heading.text)
        when {
            word == PURPOSE_WORD -> placePurposeBox(blocks, parts, start, end)
            word.startsWith(CAUTION_WORD) -> placeCautionBox(blocks, parts, start, end)
        }
    }
    return parts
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

/** [start] の見出しの節の終わり（同じか浅い段の次の見出し、無ければ本文の末尾）。`buildNoteSectionModel` と同じ区切り方。 */
private fun sectionEnd(blocks: List<MarkdownBlock>, start: Int, level: Int): Int =
    (start + 1 until blocks.size).firstOrNull { (blocks[it] as? MarkdownBlock.Heading)?.level?.let { next -> next <= level } == true }
        ?: blocks.size

/**
 * 箱に入れる範囲の終わり。**節の末尾から続く、リンク1つだけの段落は箱の外に出す** — 技術書のノートは末尾に目次へ戻るリンクを置くことが多く、
 * 最後の節の箱に目次への道が入ってしまう（→ 同 §5.10）。
 */
private fun boxEnd(blocks: List<MarkdownBlock>, start: Int, sectionEnd: Int): Int {
    var end = sectionEnd
    while (end > start + 1 && (blocks[end - 1] as? MarkdownBlock.Paragraph)?.let { isLinkOnly(it.text) } == true) end--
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
