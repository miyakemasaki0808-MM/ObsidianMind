package com.example.newproject.ui.screen

import com.example.newproject.domain.markdown.MarkdownBlock
import kotlin.math.max
import kotlin.math.min

// 本文の見開き — 計測済みの寸法をページへ割り、読む位置と見開きを対応づける純関数（→ features/note_spread.md）。
// 高さの単位は呼ぶ側にそろえる（ページの高さと同じ単位なら dp でも px でもよい）。

/**
 * 見開きで組む本文の1ブロック。計測した結果を、割れる単位（行・表の行）の高さで持つ。
 * [textLength] は表示文字列（記法を消し、リンクを表示名へ替えた文字列）の長さで、読書の記録の割合の分母になる。
 */
internal sealed interface SpreadBlock {
    val textLength: Int

    /** 見開きの境目で割らないまとまりとしての扱い（→ [SpreadKeep]）。本文に直に置いたブロックだけが持ち、引用の子は持たない。 */
    val keep: SpreadKeep

    /**
     * 行の境目で割れるブロック（段落・見出し・リストの項目・引用・コード）。
     * [fragmentPadding] は切れ端ごとに上下へ付く余白の合計（コードの面の内側の余白など）で、ページをまたいで割ると切れ端の数だけ付く。
     * [keep] が見出しなら、ページの末尾に見出しだけを残さない。
     * [minHeight] は最初の行を含む切れ端の最低の高さ（見出しの脇の印の枠。文字が低くても枠の高さを取る）。
     * [startAdjust] は行ごとの、その行から始まる切れ端（ブロックの途中から）の高さに足す量で、負にもなる。
     * 引用の子の途中から始まれば子の余白（コードの面・入れ子の引用の上下）を足し、子の先頭やリストの項目の先頭から始まれば
     * 描かれない間の余白を引く（→ [quoteSpreadBlock]・[listSpreadBlock]）。無い行は0。
     */
    data class Lines(
        val lines: List<SpreadLine>,
        override val textLength: Int,
        val fragmentPadding: Float = 0f,
        override val keep: SpreadKeep = SpreadKeep.None,
        val minHeight: Float = 0f,
        val startAdjust: List<Float> = emptyList()
    ) : SpreadBlock {
        val heading: Boolean get() = keep is SpreadKeep.Heading
    }

    /** 割らない画像。ページの高さに収まらなければ、ページの高さまで縮める。 */
    data class Image(val height: Float) : SpreadBlock {
        override val textLength: Int get() = 0
        override val keep: SpreadKeep get() = SpreadKeep.None
    }

    /** 割らない水平線。 */
    data class Rule(val height: Float) : SpreadBlock {
        override val textLength: Int get() = 0
        override val keep: SpreadKeep get() = SpreadKeep.None
    }

    /**
     * 表。行の境目で割り、ページより高い行はセルの1行ずつで割る（→ [SpreadTableUnits]）。
     * [edgeTop]・[edgeBottom] は箱の端の余白（→ [withBoxEdges]）で、行の余白とは別に、表の最初の単位と最後の単位にだけ付く。
     */
    data class Table(
        val rows: List<SpreadTableRow>,
        override val textLength: Int,
        override val keep: SpreadKeep = SpreadKeep.None,
        val edgeTop: Float = 0f,
        val edgeBottom: Float = 0f
    ) : SpreadBlock
}

/**
 * 見開きの境目（右ページから次の左ページ）で割らないまとまり（→ features/note_spread.md §5「見開きの境目」・§8 判断15）。
 * 左右のページの間では割ってよい — 両方が同時に見えている。
 */
internal sealed interface SpreadKeep {
    /** まとまりにしない（段落・画像・水平線）。見開きの境目で割る。 */
    data object None : SpreadKeep

    /** ブロック1つで1つのまとまり（箇条・表・引用・コード）。 */
    data object Whole : SpreadKeep

    /** 見出し。同じか上の階層（[level] 以下）の次の見出しの手前までが、その節のまとまり。 */
    data class Heading(val level: Int) : SpreadKeep
}

/** 本文に直に置いたブロックが、見開きの境目でどうまとまるか（→ features/note_spread.md §8 判断15）。 */
internal fun spreadKeepOf(block: MarkdownBlock): SpreadKeep = when (block) {
    is MarkdownBlock.Heading -> SpreadKeep.Heading(block.level)
    is MarkdownBlock.ListBlock, is MarkdownBlock.Table, is MarkdownBlock.Blockquote, is MarkdownBlock.CodeBlock -> SpreadKeep.Whole
    is MarkdownBlock.Paragraph, is MarkdownBlock.Image, MarkdownBlock.HorizontalRule -> SpreadKeep.None
}

/** [keep] を持たせたブロック。画像と水平線はいつもまとまりにしない（→ [spreadKeepOf]）ので、そのまま返す。 */
internal fun SpreadBlock.withKeep(keep: SpreadKeep): SpreadBlock = when (this) {
    is SpreadBlock.Lines -> copy(keep = keep)
    is SpreadBlock.Table -> copy(keep = keep)
    is SpreadBlock.Image, is SpreadBlock.Rule -> this
}

/**
 * 箱の端のブロックの寸法（→ features/note_typesetting.md 判断19）。箱の上の余白 [top] を最初の単位に、下の余白 [bottom] を最後の単位に足す。
 * **端の余白は箱の最初と最後のブロックにしか付かない**ので、ページのどこで割れても高さは変わらない（ページの境目では箱を閉じない）。
 * 最低の高さ（見出しの脇の印の枠）は最初の行を含む切れ端と比べるので、上の余白を足す。下の余白は足さない — 見出しは箱の終わりにならない
 * （`formPartsOf` が箱の末尾の見出しを箱の外に出す）。画像は箱に入れない（ページの高さへ縮めるとき余白と取り合う）。
 */
internal fun SpreadBlock.withBoxEdges(top: Float, bottom: Float): SpreadBlock {
    if (top == 0f && bottom == 0f) return this
    return when (this) {
        is SpreadBlock.Lines -> if (lines.isEmpty()) this else copy(
            lines = lines.mapIndexed { i, line ->
                line.copy(height = line.height + (if (i == 0) top else 0f) + (if (i == lines.lastIndex) bottom else 0f))
            },
            minHeight = if (minHeight > 0f) minHeight + top else 0f
        )
        // 行の余白に足すと、ページより高い行を割ったときに切れ端ごとに数える。端の余白として別に持つ。
        is SpreadBlock.Table -> if (rows.isEmpty()) this else copy(edgeTop = edgeTop + top, edgeBottom = edgeBottom + bottom)
        is SpreadBlock.Image -> copy(height = height + top + bottom)
        is SpreadBlock.Rule -> copy(height = height + top + bottom)
    }
}

/** ブロックの単位の数（→ [paginateSpread] が詰める単位）。表は [fitHeight] より高い行をセルの1行ずつで数える（→ [SpreadTableUnits]）。 */
internal fun SpreadBlock.unitCount(fitHeight: Float): Int = when (this) {
    is SpreadBlock.Lines -> lines.size
    is SpreadBlock.Table -> SpreadTableUnits(this, fitHeight).count
    is SpreadBlock.Image, is SpreadBlock.Rule -> 1
}

/** 表の切れ端が出す1つの行。どのセルも [from] 行目から [to] 行目の手前までを出す（セルの行が先に終われば、そのセルは最後まで）。 */
internal data class SpreadTablePart(val row: Int, val from: Int, val to: Int) {
    /** セルの行の並び（[size] 個）のうち、この切れ端が出す範囲。 */
    fun linesOf(size: Int): IntRange = min(from, size) until min(to, size)
}

/**
 * 表の単位の数え方。行をそのまま1単位にし、[fitHeight] より高い行だけをセルの1行ずつの単位にする
 * （k 番目の単位は、どのセルも k 行目）。**ページの高さの切れ端に切り分けない** — 最初の切れ端が手前のページの残りに入らず、
 * 下が大きく空く（→ features/note_spread.md §8 判断16）。
 *
 * **ページへ詰めるのも、単位を数えるのも、切れ端を描くのもこれを使う。** 持つのは行ごとの始まりだけで、単位は並べない —
 * 切れ端を描くたびに作るので、並べると長いセルの表をめくるたびに表の長さの手間がかかる。
 * 箱の端の余白を持つ行は、その分だけ低い高さに収まるかで割るかを決めるので、余白を足してもページに収まる。
 */
internal class SpreadTableUnits(private val table: SpreadBlock.Table, fitHeight: Float) {
    /** 行ごとの最初の単位の番号。末尾は単位の数。 */
    private val starts = IntArray(table.rows.size + 1).also { starts ->
        table.rows.forEachIndexed { i, row ->
            val room = fitHeight - (if (i == 0) table.edgeTop else 0f) - (if (i == table.rows.lastIndex) table.edgeBottom else 0f)
            starts[i + 1] = starts[i] + if (row.height <= room) 1 else max(row.lineCount, 1)
        }
    }

    val count: Int get() = starts.last()

    fun rowOf(unit: Int): Int = starts.binarySearch(unit).let { if (it >= 0) it else -it - 2 }

    /** 単位 [unit] が出す最初の文字の位置。**単位ごとに異なる** — 読む位置がどの切れ端かを見分けられるように。 */
    fun charStart(unit: Int): Int {
        val row = rowOf(unit)
        val line = unit - starts[row]
        return table.rows[row].cells.firstNotNullOfOrNull { it.getOrNull(line) }?.charStart ?: 0
    }

    /** 単位 [start] until [end] の切れ端が出す行。**同じ行の単位は1つにまとめる** — 分けて描くと、余白と罫が単位の数だけ付く。 */
    fun parts(start: Int, end: Int): List<SpreadTablePart> = (rowOf(start)..rowOf(end - 1)).map { part(it, start, end) }

    private fun part(row: Int, start: Int, end: Int): SpreadTablePart {
        val lines = table.rows[row].lineCount
        if (starts[row + 1] - starts[row] <= 1) return SpreadTablePart(row, 0, lines)
        return SpreadTablePart(row, max(start - starts[row], 0), min(end - starts[row], lines))
    }

    /** 単位 [start] until [end] の切れ端の高さ。箱の端の余白は表の最初と最後の単位にだけ足す。 */
    fun height(start: Int, end: Int): Float {
        val first = rowOf(start)
        val last = rowOf(end - 1)
        var height = partHeight(first, start, end)
        if (last > first) {
            height += partHeight(last, start, end)
            for (row in first + 1 until last) height += table.rows[row].height
        }
        return height + (if (start == 0) table.edgeTop else 0f) + (if (end == count) table.edgeBottom else 0f)
    }

    /** 単位 [start] until [end] の切れ端が出す文字の範囲（セルごと）。行の途中を出さなければ、1本の範囲で足りるので null。 */
    fun drawn(start: Int, end: Int): List<IntRange>? {
        val parts = parts(start, end)
        if (parts.all { it.from == 0 && it.to == table.rows[it.row].lineCount }) return null
        return parts.flatMap { part ->
            table.rows[part.row].cells.mapIndexedNotNull { cell, lines ->
                part.linesOf(lines.size).takeUnless { it.isEmpty() }?.let { shown ->
                    lines[shown.first].charStart until (lines.getOrNull(shown.last + 1)?.charStart ?: cellEnd(part.row, cell))
                }
            }
        }
    }

    /** セルの終わりの位置（次のセルの始まり）。 */
    private fun cellEnd(row: Int, cell: Int): Int =
        (table.rows[row].cells.getOrNull(cell + 1) ?: table.rows.getOrNull(row + 1)?.cells?.firstOrNull())?.firstOrNull()?.charStart ?: table.textLength

    private fun partHeight(row: Int, start: Int, end: Int): Float = part(row, start, end).let { table.rows[row].height(it.from, it.to) }
}

/**
 * 1行。[charStart] はブロックの表示文字列の中で、この行が始まる位置（UTF-16）。
 * [startExtra] は、この行から切れ端が始まるときに足す高さ（背の高い書体の行が、組み直すと最初の行になってはみ出す分）。
 */
internal data class SpreadLine(val height: Float, val charStart: Int, val startExtra: Float = 0f)

/**
 * 表の1行。[cells] はセルごとの行で、行の位置は表の表示文字列（セルを左から順につないだもの）の中で数える。
 * [padding] はセルの上下の余白と行の罫の合計で、切れ端ごとに1度付く。
 */
internal data class SpreadTableRow(val cells: List<List<SpreadLine>>, val padding: Float) {
    /** セルごとの、行の上端までの高さの積み上げ。末尾はセルの高さ。 */
    private val tops = cells.map { cell -> DoubleArray(cell.size + 1).also { tops -> cell.forEachIndexed { k, line -> tops[k + 1] = tops[k] + line.height } } }

    /** 最も行の多いセルの行数。 */
    val lineCount: Int = cells.maxOfOrNull { it.size } ?: 0

    val height: Float = height(0, lineCount)

    /**
     * どのセルも [from] 行目から [to] 行目の手前までを出す切れ端の高さ。**セルごとに積み上げてから、最も高いセルを採る** —
     * 行目ごとの最大を足すと、セルごとに行の高さが違う行を実際より高く数える。
     */
    fun height(from: Int, to: Int): Float =
        ((cells.indices.maxOfOrNull { cellHeight(it, from, to) } ?: 0.0) + padding).toFloat()

    private fun cellHeight(cell: Int, from: Int, to: Int): Double {
        val lines = cells[cell]
        if (from >= min(to, lines.size)) return 0.0
        return tops[cell][min(to, lines.size)] - tops[cell][from] + if (from > 0) lines[from].startExtra else 0f
    }
}

/**
 * ページの中の、1つのブロックの切れ端。[unitStart] until [unitEnd] はブロックの中の単位（行・表の行の切れ端）の範囲で、描画が使う。
 * [charStart] は最初に出す文字、[charEnd] は次の切れ端の [charStart]（最後なら表示文字列の長さ）。[height] は余白と縮めた画像を含む、この切れ端の高さ。
 *
 * **表の行の途中を出す切れ端では、出す文字は1本の範囲にならない**（左と右のセルの途中を同時に出す）。そのときだけ、実際に出す範囲を [drawn] に持つ。
 * [charEnd] は「原文の順でここまでは全部出した」位置のままで、右のセルに出した分を含まない（→ [spreadProgress]）。
 */
internal data class SpreadSlice(
    val blockIndex: Int,
    val unitStart: Int,
    val unitEnd: Int,
    val charStart: Int,
    val charEnd: Int,
    val height: Float,
    val drawn: List<IntRange>? = null
) {
    /** 位置 [offset] の文字を、この切れ端が出しているか。文字を持たないブロックは、始まりの位置を出しているとみなす。 */
    fun draws(offset: Int): Boolean = drawn?.any { offset in it } ?: (offset in charStart until max(charEnd, charStart + 1))
}

internal data class SpreadPage(val slices: List<SpreadSlice>)

/** 読む位置。ブロック番号と、そのブロックの表示文字列の位置（→ features/note_spread.md §5「読む位置」）。 */
internal data class SpreadAnchor(val blockIndex: Int, val charOffset: Int = 0)

/** 読書の記録へ送る位置。そのブロックの表示文字列をどこまで出したかの割合。 */
internal data class SpreadProgress(val blockIndex: Int, val fraction: Float)

/** 詰めるときに見るブロックの寸法。割れない単位の数と始まりの文字、続いた単位の切れ端の高さを持つ。 */
private interface PackedBlock {
    val count: Int
    fun charStart(unit: Int): Int

    /** 単位 [start] until [end] の切れ端が占める高さ。切れ端ごとに付く余白と、途中から始まるときに足す量を含む。 */
    fun height(start: Int, end: Int): Float

    /** → [SpreadSlice.drawn] */
    fun drawn(start: Int, end: Int): List<IntRange>? = null
}

/** 行の並び。最初の行を含めば最低の高さを下回らず、途中の行から始まれば、その行の [SpreadBlock.Lines.startAdjust] と [SpreadLine.startExtra] を足す。 */
private class PackedLines(private val block: SpreadBlock.Lines) : PackedBlock {
    private val tops = DoubleArray(block.lines.size + 1).also { tops -> block.lines.forEachIndexed { i, line -> tops[i + 1] = tops[i] + line.height } }
    override val count: Int get() = block.lines.size
    override fun charStart(unit: Int): Int = block.lines[unit].charStart
    override fun height(start: Int, end: Int): Float {
        val height = (tops[end] - tops[start]).toFloat() + block.fragmentPadding
        return if (start == 0) max(height, block.minHeight) else height + block.startAdjust.getOrElse(start) { 0f } + block.lines[start].startExtra
    }
}

private class PackedTable(private val units: SpreadTableUnits) : PackedBlock {
    override val count: Int get() = units.count
    override fun charStart(unit: Int): Int = units.charStart(unit)
    override fun height(start: Int, end: Int): Float = units.height(start, end)
    override fun drawn(start: Int, end: Int): List<IntRange>? = units.drawn(start, end)
}

/** 割れないブロック（画像・水平線）。 */
private class PackedWhole(private val height: Float) : PackedBlock {
    override val count: Int get() = 1
    override fun charStart(unit: Int): Int = 0
    override fun height(start: Int, end: Int): Float = height
}

private fun SpreadBlock.pack(pageHeight: Float): PackedBlock = when (this) {
    is SpreadBlock.Lines -> PackedLines(this)
    is SpreadBlock.Image -> PackedWhole(min(height, pageHeight))
    is SpreadBlock.Rule -> PackedWhole(height)
    is SpreadBlock.Table -> PackedTable(SpreadTableUnits(this, pageHeight))
}

/**
 * リストの項目の行（[items]、項目ごと）を1つのブロックへ並べる。項目の間の余白 [spacing] は2つ目以降の項目の最初の行に足し、
 * その行から始まる切れ端では引く — 描画（`MarkdownListRows`）は切れ端の中の項目どうしの間にだけ余白を置く。
 */
internal fun listSpreadBlock(items: List<List<SpreadLine>>, spacing: Float, textLength: Int): SpreadBlock.Lines {
    val lines = mutableListOf<SpreadLine>()
    val adjust = mutableListOf<Float>()
    items.forEachIndexed { index, itemLines ->
        itemLines.forEachIndexed { k, line ->
            val gap = if (k == 0 && index > 0) spacing else 0f
            lines += if (gap > 0f) line.copy(height = line.height + gap) else line
            adjust += if (gap > 0f) -gap else 0f
        }
    }
    return SpreadBlock.Lines(lines, textLength, startAdjust = adjust)
}

/**
 * 引用の中の1つの子が、引用の単位のどこを占めるか。[unitStart] は引用の単位の中の始まり、
 * [charStarts] は子の単位ごとの、子の表示文字列の中の始まり、[textLength] は子の表示文字列の長さ。
 */
internal data class QuoteChildLayout(val unitStart: Int, val charStarts: List<Int>, val textLength: Int)

/**
 * 引用の子（コールアウトの頭と中のブロック）の寸法を、引用の1つのブロックへ並べる（→ docs/dev/system/markdown_rendering.md §8.3）。
 * 子の単位をそのまま引用の単位にし、子の間の余白 [spacing] と子の余白（コードの面・入れ子の引用の上下）は子の最初の単位に足す。
 * 切れ端の頭で描かれ方が変わる分は [SpreadBlock.Lines.startAdjust] に持つ — 子の途中から始まる切れ端は、その子の余白をもう一度描くので足し、
 * 子の先頭から始まる切れ端は、子の間の余白を描かない（切れ端の中の子どうしの間にだけ置く）ので引く。
 * **子の表の行は割らない**（引用の単位は行で、ページより高い行はページからはみ出す）。
 * 表示文字列は子を順に、間に1文字ぶんの区切りを数えてつなぐ（リストの項目と同じ数え方）。[padding] は引用の上下の余白。
 */
internal fun quoteSpreadBlock(children: List<SpreadBlock>, spacing: Float, padding: Float): Pair<SpreadBlock.Lines, List<QuoteChildLayout>> {
    val lines = mutableListOf<SpreadLine>()
    val adjust = mutableListOf<Float>()
    val layouts = mutableListOf<QuoteChildLayout>()
    var offset = 0
    children.forEachIndexed { index, child ->
        val units = child.quoteUnits()
        val childPadding = (child as? SpreadBlock.Lines)?.fragmentPadding ?: 0f
        val childAdjust = (child as? SpreadBlock.Lines)?.startAdjust.orEmpty()
        layouts += QuoteChildLayout(lines.size, units.map { it.charStart }, child.textLength)
        units.forEachIndexed { k, unit ->
            val gap = if (index > 0) spacing else 0f
            val extra = if (k == 0) gap + childPadding else 0f
            lines += unit.copy(height = unit.height + extra, charStart = offset + unit.charStart)
            adjust += when {
                k > 0 -> childPadding + childAdjust.getOrElse(k) { 0f }
                index > 0 -> -spacing
                else -> 0f
            }
        }
        offset += child.textLength + 1
    }
    val textLength = if (children.isEmpty()) 0 else offset - 1
    return SpreadBlock.Lines(lines, textLength, fragmentPadding = padding, startAdjust = adjust) to layouts
}

/** 引用の子の単位。表は行を割らずに1行を1単位にする（→ [quoteSpreadBlock]）。 */
private fun SpreadBlock.quoteUnits(): List<SpreadLine> = when (this) {
    is SpreadBlock.Lines -> lines
    is SpreadBlock.Image -> listOf(SpreadLine(height, 0))
    is SpreadBlock.Rule -> listOf(SpreadLine(height, 0))
    is SpreadBlock.Table -> rows.map { row -> SpreadLine(row.height, row.cells.firstNotNullOfOrNull { it.firstOrNull()?.charStart } ?: 0) }
}

/**
 * 引用の切れ端 [slice] のうち、子 [child] が出す部分を子の単位と文字で数えた切れ端。出さなければ null。
 * 子の表は行を割らずに組んだので、描くときも割らない高さで引き直す。
 */
internal fun quoteChildSlice(slice: SpreadSlice, child: QuoteChildLayout): SpreadSlice? {
    val count = child.charStarts.size
    val from = max(slice.unitStart, child.unitStart) - child.unitStart
    val to = min(slice.unitEnd, child.unitStart + count) - child.unitStart
    if (from >= to) return null
    return SpreadSlice(
        blockIndex = slice.blockIndex,
        unitStart = from,
        unitEnd = to,
        charStart = child.charStarts[from],
        charEnd = if (to < count) child.charStarts[to] else child.textLength,
        height = 0f
    )
}

/**
 * ブロックを本文の順に、ページへ詰める（→ features/note_spread.md §5「ページの割り方」）。
 * [leftPageHeight]・[rightPageHeight] は左右のページの本文の高さ（再会カードが出ている間は左が短い）、
 * [firstPageHeight] は最初のページの本文の高さ（ノートの題名の分だけ短い。null なら左と同じ）、
 * [blockSpacing] はブロックの間の余白（ページの頭には付けない）。
 *
 * - **どのページにも少なくとも1つの単位を置く。** 空のページに収まらない単位でも置いて進めるので、かならず終わる
 * - 見出しは、次のブロックの最初の単位と一緒に収まらなければ次のページへ送る。**空のページでも一緒に収まらなければ、見出しだけで置く**
 * - 画像は低いほうのページの高さまで縮める（どちらのページに落ちても収まるように）。表の、低いほうのページより高い行はセルの1行ずつで割り、ページの残りから始める
 * - **見開きの境目では、まとまり（→ [SpreadKeep]）を割らない。** まとまりの頭で、今の見開きの残りに入らなければ
 *   次の見開きの左ページの頭から置く。箇条などは空の見開きに入るときだけ送り、見出しの節は長さにかかわらず送る。
 *   左ページから送れば、右ページは空のページになる（左ページはいつも1つ以上の切れ端を持つ）
 * - [complete] が偽（本文の途中まで測った）なら、判定に要るブロックが測れていないまとまりの頭で止める（→ [readySpreadCount]）
 */
internal fun paginateSpread(
    blocks: List<SpreadBlock>,
    leftPageHeight: Float,
    rightPageHeight: Float = leftPageHeight,
    firstPageHeight: Float? = null,
    blockSpacing: Float,
    complete: Boolean = true
): List<SpreadPage> = SpreadComposer(blocks, leftPageHeight, rightPageHeight, firstPageHeight, blockSpacing, complete).compose()

/**
 * 出してよい見開きの数。測り終えていれば全部（ページが無くても1つ）。
 * 測り終える前は、最後のページがまだ伸びるか、そこで組むのを止めているので、最後のページを含む見開きを出さない。
 */
internal fun readySpreadCount(pages: List<SpreadPage>, complete: Boolean): Int =
    if (complete) max(spreadCount(pages), 1) else (pages.size - 1).coerceAtLeast(0) / 2

/** 詰めている位置。[page] は開いているページの番号、[used] はそのページで使った高さ、[filled] はそのページに切れ端があるか。 */
private class SpreadCursor(var page: Int = 0, var used: Float = 0f, var filled: Boolean = false) {
    fun copy() = SpreadCursor(page, used, filled)

    fun nextPage() {
        page++
        used = 0f
        filled = false
    }
}

/** まとまりの頭での判定。 */
private enum class KeepTurn {
    /** 今の見開きに置く（入るか、箇条などが空の見開きにも入らないので割る）。 */
    Stay,

    /** 次の見開きの左ページの頭から置く。 */
    Turn,

    /** 判定に要るブロックがまだ測れていない。 */
    Unknown
}

/** 空の見開き（題名の無い2つ目以降）の左ページの番号。入るかを確かめるときに、ここから詰める。 */
private const val EMPTY_SPREAD_LEFT = 2

private class SpreadComposer(
    private val blocks: List<SpreadBlock>,
    private val leftPageHeight: Float,
    private val rightPageHeight: Float,
    private val firstPageHeight: Float?,
    private val blockSpacing: Float,
    private val complete: Boolean
) {
    private val packed = minOf(leftPageHeight, rightPageHeight, firstPageHeight ?: leftPageHeight).let { fit -> blocks.map { it.pack(fit) } }

    private fun pageHeight(page: Int): Float = when {
        page == 0 && firstPageHeight != null -> firstPageHeight
        page % 2 == 0 -> leftPageHeight
        else -> rightPageHeight
    }

    fun compose(): List<SpreadPage> {
        val pages = mutableListOf<SpreadPage>()
        val current = mutableListOf<SpreadSlice>()
        val at = SpreadCursor()
        val close = {
            pages += SpreadPage(current.toList())
            current.clear()
        }
        for (index in blocks.indices) {
            if (keepHeadAt(index)) {
                when (keepTurn(at, index)) {
                    KeepTurn.Unknown -> break
                    KeepTurn.Stay -> Unit
                    // 今の見開きが空（本文の頭）なら、送り先も同じ見開きなので何も動かない。
                    KeepTurn.Turn -> {
                        if (at.filled) {
                            close()
                            at.nextPage()
                        }
                        while (at.page % 2 == 1) {
                            pages += SpreadPage(emptyList())
                            at.nextPage()
                        }
                    }
                }
            }
            place(at, index, slice = { current += it }, close = close)
        }
        if (current.isNotEmpty()) pages += SpreadPage(current.toList())
        return pages
    }

    /**
     * まとまりの頭か。**見出しのすぐ後のブロックは見ない** — 見出しの連なりの頭で、見出しと一緒にまとめて判定した。
     * 続く見出しも、見出しのすぐ後の箇条や表も、ここで単独で送ると見出しだけを見開きの末尾に残す。
     */
    private fun keepHeadAt(index: Int): Boolean =
        blocks[index].keep != SpreadKeep.None && blocks.getOrNull(index - 1)?.keep !is SpreadKeep.Heading

    /**
     * まとまりの頭 [start] で、次の見開きの頭へ送るか。
     * - **箇条・表・引用・コード:** 今の見開きの残りに入らず、空の見開きには入るときだけ送る。空の見開きにも入らなければ割る
     * - **見出し:** 節が今の見開きの残りに入らなければ、**1見開きに入るかにかかわらず**送る（→ [sectionTurn]）
     */
    private fun keepTurn(at: SpreadCursor, start: Int): KeepTurn = when {
        blocks[start].keep is SpreadKeep.Heading -> sectionTurn(at, start)
        fits(at.copy(), start, start + 1) -> KeepTurn.Stay
        fits(SpreadCursor(page = EMPTY_SPREAD_LEFT), start, start + 1) -> KeepTurn.Turn
        else -> KeepTurn.Stay
    }

    /**
     * 見出しの連なりの頭 [start] で、節を次の見開きの頭へ送るか。**節は、見開きの境目をまたぐなら見開きの頭から始める**ので、
     * 連なりで最も浅い見出しの節（連なりの中で最も大きい節）が今の見開きの残りに入らなければ送る。
     * 節は同じか浅い次の見出しの手前で閉じ、**終わりは最後の本文の直後** — 末尾の本文の無い見出しは、節を閉じる見出しと
     * 続けて並ぶので、その連なりの頭で判定する。数えると、末尾の見出しと次の行が入らないせいで、入る節まで送ってしまう。
     *
     * 今の見開きへ1度だけ詰めて入らなくなる最初のブロック（reach）を求め、節の本文が reach に届くかを連なりの先を1度だけなめて見る。
     * **候補ごとに頭から詰め直さない** — 見出しが本文を挟まず長く続くと二乗の手間になる。
     */
    private fun sectionTurn(at: SpreadCursor, start: Int): KeepTurn {
        var run = start
        var shallowest = Int.MAX_VALUE
        while (run < blocks.size) {
            val keep = blocks[run].keep as? SpreadKeep.Heading ?: break
            shallowest = min(shallowest, keep.level)
            run++
        }
        val cursor = at.copy()
        val lastPage = cursor.page / 2 * 2 + 1
        var reach = start
        while (reach < blocks.size && place(cursor, reach, lastPage)) reach++
        // 見出しの連なりだけで今の見開きの残りを越える（続きを測らなくても決まる）。
        if (reach < run) return KeepTurn.Turn
        var index = run
        while (index < blocks.size) {
            val keep = blocks[index].keep
            if (keep is SpreadKeep.Heading) {
                if (keep.level <= shallowest) return KeepTurn.Stay
            } else if (index >= reach) {
                return KeepTurn.Turn
            }
            index++
        }
        return if (complete) KeepTurn.Stay else KeepTurn.Unknown
    }

    /** [start] から [end] の手前までを [at] から詰めて、[at] の見開きの中に収まるか。[at] は動く。 */
    private fun fits(at: SpreadCursor, start: Int, end: Int): Boolean {
        val lastPage = at.page / 2 * 2 + 1
        return (start until end).all { index -> place(at, index, lastPage) }
    }

    /**
     * ブロック [index] を [at] から詰める。切れ端を [slice] へ渡し、ページを閉じるたびに [close] を呼ぶ。
     * ページ [lastPage] を越えたら、そこで止めて false を返す（入るかを確かめるときだけ）。
     */
    private fun place(
        at: SpreadCursor,
        index: Int,
        lastPage: Int = Int.MAX_VALUE,
        slice: (SpreadSlice) -> Unit = {},
        close: () -> Unit = {}
    ): Boolean {
        val block = blocks[index]
        val units = packed[index]
        if (units.count == 0) return true
        fun nextPage(): Boolean {
            close()
            at.nextPage()
            return at.page <= lastPage
        }
        if (block is SpreadBlock.Lines && block.heading && at.filled) {
            val next = packed.getOrNull(index + 1)?.takeIf { it.count > 0 }
            val withNext = blockSpacing + units.height(0, units.count) + (next?.let { blockSpacing + it.height(0, 1) } ?: 0f)
            if (at.used + withNext > pageHeight(at.page) && !nextPage()) return false
        }
        var unit = 0
        while (unit < units.count) {
            val spacing = if (at.filled) blockSpacing else 0f
            var end = unit
            while (end < units.count && (end == unit && !at.filled || at.used + spacing + units.height(unit, end + 1) <= pageHeight(at.page))) end++
            if (end == unit) {
                if (!nextPage()) return false
                continue
            }
            val height = units.height(unit, end)
            slice(
                SpreadSlice(
                    blockIndex = index,
                    unitStart = unit,
                    unitEnd = end,
                    charStart = units.charStart(unit),
                    charEnd = if (end < units.count) units.charStart(end) else block.textLength,
                    height = height,
                    drawn = units.drawn(unit, end)
                )
            )
            at.used += spacing + height
            at.filled = true
            unit = end
            if (unit < units.count && !nextPage()) return false
        }
        return true
    }
}

/** 見開きの数。2ページで1つ、最後の右ページは空でもよい。 */
internal fun spreadCount(pages: List<SpreadPage>): Int = (pages.size + 1) / 2

/**
 * 読む位置を含む見開きの番号（→ features/note_spread.md §8 判断11）。**組み直しても読む位置は変えず、それを含む見開きを出す。**
 * 読む位置がどのページにも無ければ（本文より先・まだ組まれていない）、最後の見開き。ページが無ければ0。
 */
internal fun spreadIndexOf(pages: List<SpreadPage>, anchor: SpreadAnchor): Int {
    val page = pages.indexOfFirst { page ->
        page.slices.any { it.blockIndex == anchor.blockIndex && it.draws(anchor.charOffset) }
    }.takeIf { it >= 0 } ?: pages.indexOfFirst { page -> page.slices.any { it.blockIndex > anchor.blockIndex } }
        .takeIf { it >= 0 }?.let { max(it - 1, 0) }
        ?: (pages.size - 1)
    return max(page, 0) / 2
}

/** めくりが決まったときの読む位置。その見開きの左ページの先頭。 */
internal fun anchorAfterTurn(pages: List<SpreadPage>, spread: Int): SpreadAnchor? =
    pages.getOrNull(spread * 2)?.slices?.firstOrNull()?.let { SpreadAnchor(it.blockIndex, it.charStart) }

/**
 * 見開きを出したときに読書の記録へ送る位置。出ている最後の切れ端（右ページが無いか空なら左ページの最後）のブロックと、
 * そのブロックの表示文字列をどこまで出したかの割合。文字を持たないブロックは出せば1。
 * **表の行の途中では、原文の順で手前を全部出した所までを数える** — 記録を読む側は、原文の順でその割合までを読んだとみなす（`splitRead`）。
 * 出した量で数えると、左のセルのまだ出していない文字が読んだ側に入る。
 */
internal fun spreadProgress(pages: List<SpreadPage>, spread: Int, blocks: List<SpreadBlock>): SpreadProgress? {
    val last = listOfNotNull(pages.getOrNull(spread * 2 + 1), pages.getOrNull(spread * 2)).firstNotNullOfOrNull { it.slices.lastOrNull() } ?: return null
    val length = blocks.getOrNull(last.blockIndex)?.textLength ?: 0
    val fraction = if (length <= 0) 1f else (last.charEnd.toFloat() / length).coerceIn(0f, 1f)
    return SpreadProgress(last.blockIndex, fraction)
}

/**
 * 書き込みを受けたあとの読む位置。**番号が進んだ外からの送りなら、値が同じでも送り先のブロックの先頭へ替える。**
 * 自分の書き戻しと、見たことのある番号では替えない。
 */
internal fun anchorAfterRequest(current: SpreadAnchor, seenRequest: Long, request: BodyPositionRequest): SpreadAnchor =
    if (request.request != seenRequest && request.source == BodyPositionSource.External) SpreadAnchor(request.blockIndex) else current

/**
 * 見開きの読む位置の保存値。どのノートのどの解析結果（[parse]）の読む位置で、本文の位置の口（[port]）のどの番号の書き込みまで処理したか。
 * 画面を離れて戻ると読む位置は保存値から戻るので、**留守の間の書き込みとノートの替わりは、この値を今の口と照らして見つける**。
 */
internal data class SpreadReading(val noteKey: String, val anchor: SpreadAnchor, val parse: Int, val port: Long, val seenRequest: Long)

/**
 * 保存値（無ければ null）を、今のノート・解析結果・本文の位置の口に合わせる。何も替わっていなければ [saved] をそのまま返す。
 * - ノートが違えば、一覧の位置（[listBlock]。新しいノートを開いた経路が書いたもの）から始める
 * - 同じノートで解析結果が替わっていれば、ブロックを保って文字の位置を0に戻す（→ [anchorAfterReparse]）。[parse] は解析結果の中身から作る鍵で、
 *   幅や画像の寸法が替わっただけの組み直しでは替わらない
 * - 口が違えば（番号を引き継げなかった）、番号は最初から数え直しなので、[FIRST_BODY_REQUEST] より後を新しい書き込みとみなす
 * - 処理していない外からの書き込みがあれば、その送り先のブロックの先頭へ替える（→ [anchorAfterRequest]）。解析し直しと重なれば送りを採る
 */
internal fun reconcileSpreadReading(
    saved: SpreadReading?,
    noteKey: String,
    parse: Int,
    blockCount: Int,
    port: Long,
    request: BodyPositionRequest,
    listBlock: () -> Int
): SpreadReading {
    if (saved == null || saved.noteKey != noteKey) return SpreadReading(noteKey, SpreadAnchor(listBlock()), parse, port, request.request)
    val anchor = if (saved.parse == parse) saved.anchor else anchorAfterReparse(saved.anchor, blockCount)
    val seen = if (saved.port == port) saved.seenRequest else FIRST_BODY_REQUEST
    val next = SpreadReading(noteKey, anchorAfterRequest(anchor, seen, request), parse, port, request.request)
    return if (next == saved) saved else next
}

/**
 * 見開きを組み始めて保存値を戻すときに、[reconcileSpreadReading] の前に1回だけ通す（→ features/note_spread.md §5「読む位置」・§8 判断14）。
 * 保存値が無いか別のノートのものなら、そのまま返して照合に任せる。戻した後の値は、今の解析結果・口・番号を処理済みとして持つ。
 */
internal fun restoreSpreadReading(
    saved: SpreadReading?,
    noteKey: String,
    parse: Int,
    blockCount: Int,
    port: Long,
    request: BodyPositionRequest,
    listBlock: () -> Int
): SpreadReading? {
    if (saved == null || saved.noteKey != noteKey) return saved
    val seen = if (saved.port == port) saved.seenRequest else FIRST_BODY_REQUEST
    val next = SpreadReading(noteKey, restoredAnchor(saved, parse, blockCount, seen, request, listBlock()), parse, port, request.request)
    return if (next == saved) saved else next
}

/**
 * 保存値を戻すときの読む位置（→ [restoreSpreadReading]）。**ブロックはいつも一覧から取る**（範囲に収める）。
 * 一覧を動かす書き手（口を通った送り・見開きの書き戻し・口を通らない指のスクロール）は、どれも書いた時点で一覧に入るので、
 * 見開きを離れている間に何が起きても一覧が最も新しい。要求の番号と解析結果は「見開きがまだ見ていない」ことしか表さない。
 * 文字の位置を保存値から借りるのは、同じ解析結果で、ブロックが一致し、処理していない外からの送りが無いときだけ。
 */
internal fun restoredAnchor(
    saved: SpreadReading,
    parse: Int,
    blockCount: Int,
    seenRequest: Long,
    request: BodyPositionRequest,
    listBlock: Int
): SpreadAnchor {
    val block = listBlock.coerceIn(0, max(blockCount - 1, 0))
    val sent = request.request != seenRequest && request.source == BodyPositionSource.External
    val keepsChar = saved.parse == parse && saved.anchor.blockIndex == block && !sent
    return SpreadAnchor(block, if (keepsChar) saved.anchor.charOffset else 0)
}

/** 同じノートで本文の解析結果が替わった。読む位置のブロックは保ち、文字の位置は古い表示文字列のものなので0に戻す。 */
internal fun anchorAfterReparse(current: SpreadAnchor, blockCount: Int): SpreadAnchor =
    SpreadAnchor(current.blockIndex.coerceIn(0, max(blockCount - 1, 0)))

/**
 * 見開きに入れるか（→ features/note_spread.md §8 判断9・判断10）。並べ方の条件（折り目・ペイン）とは別に、
 * **1行に入る字数**と**ページに入る行数**を文字の倍率込みで数え、巨大なブロックの無いノートだけを入れる。
 * [pageTextWidthDp]・[pageTextHeightDp] はページの本文の幅と高さ、[maxBlockChars] は本文のブロックの表示文字数の最大。
 */
internal fun spreadAllowed(pageTextWidthDp: Float, pageTextHeightDp: Float, fontScale: Float, maxBlockChars: Int): Boolean =
    spreadRefusal(pageTextWidthDp, pageTextHeightDp, fontScale, maxBlockChars) == null

/** 見開きにできない理由（→ features/note_spread.md §5「見開きにできないノート」）。本文の側の条件だけで、窓の側の条件は含めない。 */
internal enum class SpreadRefusal {
    /** 表示文字数が上限を超えるブロックがある。文字の倍率を下げても入らないので、先に判定する。 */
    LongBlock,

    /** 文字の倍率で、1行の字数かページの行数が下限を割る。 */
    LargeText
}

/** 見開きを選んでいるのに縦の流しで出すときに添える1行。理由は短く言う。 */
internal fun spreadRefusalText(refusal: SpreadRefusal): String = when (refusal) {
    SpreadRefusal.LongBlock -> "このノートは見開きにできません（長い段落があるため）"
    SpreadRefusal.LargeText -> "このノートは見開きにできません（文字が大きいため）"
}

/** 見開きにできない理由。入れるなら null（→ [spreadAllowed]）。 */
internal fun spreadRefusal(pageTextWidthDp: Float, pageTextHeightDp: Float, fontScale: Float, maxBlockChars: Int): SpreadRefusal? {
    if (maxBlockChars > SPREAD_MAX_BLOCK_CHARS) return SpreadRefusal.LongBlock
    val charsPerLine = pageTextWidthDp / (SPREAD_BODY_FONT_SP * fontScale)
    val lines = pageTextHeightDp / (SPREAD_BODY_LINE_SP * fontScale)
    return if (charsPerLine >= SPREAD_MIN_CHARS_PER_LINE && lines >= SPREAD_MIN_LINES) null else SpreadRefusal.LargeText
}

/** 本文の段落の文字の大きさと行の高さ。`MarkdownBodyStyle.Paragraph` と同じ値でなければならない（`MarkdownBodyStyleTest` が見る）。 */
internal const val SPREAD_BODY_FONT_SP = 16f
internal const val SPREAD_BODY_LINE_SP = 30f

/** 見開きに入る、1行の字数の下限。倍率1.0で約22字、1.3で約17字、1.5で約15字になる幅を想定する。 */
internal const val SPREAD_MIN_CHARS_PER_LINE = 16f

/** 見開きに入る、ページの行数の下限。 */
internal const val SPREAD_MIN_LINES = 12f

/**
 * 見開きに入る、ブロックの表示文字数の上限。1回の計測は途中で止められず、字数にほぼ比例して Main を占める。
 * この字数で約2ms（→ features/note_spread.md §8 判断10 の実測）で、実際の本文で数倍かかっても 120Hz の1フレームに収まる。
 */
internal const val SPREAD_MAX_BLOCK_CHARS = 8_000

/**
 * 本文のブロックの文字数の最大。見開きに入るかの判定（[spreadAllowed]）に使う。
 * **原文の文字数で数える** — 表示文字列（記法を消したもの）より長いか同じなので、上限の判定は厳しい側に倒れる。
 * 組み始める前に解析結果だけから決まるので、読んでいる途中で並べ方が替わらない。
 */
internal fun maxBlockChars(blocks: List<MarkdownBlock>): Int = blocks.maxOfOrNull { block ->
    when (block) {
        is MarkdownBlock.Heading -> block.text.length
        is MarkdownBlock.Paragraph -> block.text.length
        is MarkdownBlock.ListBlock -> block.items.sumOf { it.text.length + 1 }
        is MarkdownBlock.CodeBlock -> block.code.length
        is MarkdownBlock.Blockquote -> block.lines.sumOf { it.length + 1 }
        is MarkdownBlock.Table -> (block.headers + block.rows.flatten()).sumOf { it.length + 1 }
        else -> 0
    }
} ?: 0

/** 本文の後に置く行（タグの札）を組んだ結果。[pages] は置いた後のページ、[pageIndex] は行を描くページ。 */
internal data class SpreadTrailer(val pages: List<SpreadPage>, val pageIndex: Int)

/**
 * 本文の後に高さ [trailerHeight] の行を置く（→ features/note_typesetting.md §5.3）。**行はブロックではないので、切れ端にしない** —
 * 切れ端はブロックの番号を持ち、読む位置・めくり・進捗がその番号を読むので、ブロックでないものを指させない。
 * 最後のページに間 [blockSpacing] と一緒に入ればそのページに、入らなければ切れ端の無いページを1枚足してそこに置く。
 * 高さが0なら何も置かない（null）。ページの高さの決め方は [paginateSpread] と同じ（1ページ目は [firstPageHeight]、偶数は左、奇数は右）。
 */
internal fun placeSpreadTrailer(
    pages: List<SpreadPage>,
    trailerHeight: Float,
    leftPageHeight: Float,
    rightPageHeight: Float = leftPageHeight,
    firstPageHeight: Float? = null,
    blockSpacing: Float
): SpreadTrailer? {
    if (trailerHeight <= 0f) return null
    if (pages.isEmpty()) return SpreadTrailer(listOf(SpreadPage(emptyList())), 0)
    val last = pages.lastIndex
    val capacity = when {
        last == 0 && firstPageHeight != null -> firstPageHeight
        last % 2 == 0 -> leftPageHeight
        else -> rightPageHeight
    }
    val slices = pages[last].slices
    val used = slices.sumOf { it.height.toDouble() }.toFloat() + blockSpacing * (slices.size - 1).coerceAtLeast(0)
    val needed = (if (slices.isEmpty()) 0f else blockSpacing) + trailerHeight
    return if (used + needed <= capacity) SpreadTrailer(pages, last)
    else SpreadTrailer(pages + SpreadPage(emptyList()), pages.size)
}
