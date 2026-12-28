package com.example.newproject.ui.markdown

import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.newproject.domain.FormBoxKind
import com.example.newproject.domain.FormPart
import com.example.newproject.domain.FormRole
import com.example.newproject.domain.markdown.ListMarker
import com.example.newproject.domain.markdown.ListItem
import com.example.newproject.domain.markdown.MarkdownBlock
import com.example.newproject.domain.markdown.renderedRows
import com.example.newproject.domain.markdown.listMarkerText
import com.example.newproject.domain.markdown.sourceText
import com.example.newproject.ui.theme.OnIntroBand
import com.example.newproject.ui.screen.QuoteChildLayout
import com.example.newproject.ui.screen.listSpreadBlock
import com.example.newproject.ui.screen.quoteChildSlice
import com.example.newproject.ui.screen.quoteSpreadBlock
import com.example.newproject.ui.screen.SpreadBlock
import com.example.newproject.ui.screen.SpreadLine
import com.example.newproject.ui.screen.SpreadSlice
import com.example.newproject.ui.screen.SpreadTableRow
import com.example.newproject.ui.screen.spreadKeepOf
import com.example.newproject.ui.screen.withKeep
import com.example.newproject.ui.screen.withBoxEdges
import com.example.newproject.ui.screen.unitCount
import com.example.newproject.ui.screen.SpreadTableUnits
import kotlin.math.roundToInt

// 本文の見開き — ブロックを描画と同じ書式で測り、ページの切れ端を描く（→ features/note_spread.md §5・§8 判断5・判断8）。
// 測るのも描くのも、解析済みの表示文字列（記法を消し、リンクを表示名へ替えたもの）。原文を切って解析し直さない。

/**
 * 測ったブロック。ページへ詰める寸法（[spread]）と、切れ端を描くための文字（[render]）を一緒に持つ。
 * [part] は型の部品の役で、箱に入るブロックはページの切れ端を箱の切れ端の中に描く（→ `SpreadPageView`）。
 */
internal data class MeasuredSpreadBlock(val spread: SpreadBlock, val render: SpreadBlockRender, val part: FormPart = FormPart.Plain)

/** 切れ端を描くための、ブロックの表示文字列。位置は [SpreadBlock] の行と同じ数え方。 */
internal sealed interface SpreadBlockRender {
    /** [lead] ならリード文（→ [isLeadParagraph]）。 */
    data class Paragraph(val text: AnnotatedString, val lead: Boolean = false) : SpreadBlockRender
    /** [boxHead] があれば、その箱の頭の見出し（→ [MarkdownHeadingText]）。[ownWords] なら字の後ろに自分の言葉の札を置く。 */
    data class Heading(
        val level: Int,
        val text: AnnotatedString,
        val boxHead: FormBoxKind? = null,
        val ownWords: Boolean = false,
        /** 章の扉（→ [MarkdownHeadingText] の `door`）。 */
        val door: Boolean = false
    ) : SpreadBlockRender

    /** 頭の小さな言葉として組む見出し（→ [MarkdownHeadLabel]）。[topPadding] は切れ端ごとに上に空ける余白。 */
    data class HeadLabel(val text: AnnotatedString, val kind: FormBoxKind?, val topPadding: Dp = 0.dp) : SpreadBlockRender

    /** レベルの札（→ [MarkdownLevelChip]）。 */
    data class LevelChip(val text: AnnotatedString) : SpreadBlockRender

    /**
     * リストの項目。[offsets] は項目の文字がブロックの中で始まる位置（項目の間に1文字ぶんの区切りを数える）。
     * [quoted] なら引用の中のリストで、引用の書式で描く。
     */
    data class ListItems(
        val items: List<ListItem>,
        val texts: List<AnnotatedString>,
        val offsets: List<Int>,
        val quoted: Boolean = false,
        /** 型の部品の組み方（→ [ListLook]）。部品なら [texts] は部品の書式を付けた文字で、記号を置かない。 */
        val look: ListLook = ListLook.Plain,
        /** 紹介文の帯の中の箇条で、帯の字の色で描く。 */
        val band: Boolean = false
    ) : SpreadBlockRender

    /** 引用の中の行（1行ずつ別の文字）。[offsets] は行の文字がブロックの中で始まる位置。[band] なら紹介文の帯の中の行。 */
    data class QuoteLines(val lines: List<AnnotatedString>, val offsets: List<Int>, val pull: Boolean = false, val band: Boolean = false) : SpreadBlockRender

    /**
     * 引用。子（コールアウトの頭と中のブロック）を測ったものと、子が引用の単位のどこを占めるか（→ [quoteSpreadBlock]）。
     * [band] なら紹介文の帯で、切れ端ごとに帯の面で囲む。
     */
    data class Quote(val children: List<Pair<MeasuredSpreadBlock, QuoteChildLayout>>, val face: CalloutFace? = null, val band: Boolean = false) : SpreadBlockRender

    /** 紹介文の帯の題（→ [IntroBandTitleText]）。 */
    data class BandTitle(val text: AnnotatedString) : SpreadBlockRender

    /** コールアウトの頭。位置は題の文字で数える。 */
    data class CalloutHeader(val label: CalloutLabel, val title: AnnotatedString, val face: CalloutFace? = null) : SpreadBlockRender
    data class Code(val text: AnnotatedString, val language: String?) : SpreadBlockRender

    /** 表。最初の行は見出しの行。セルは行ごとの頭の位置（セルの中の位置）を持つ。 */
    data class Table(val rows: List<List<SpreadTableCell>>) : SpreadBlockRender
    data class Image(val block: MarkdownBlock.Image) : SpreadBlockRender
    data object Rule : SpreadBlockRender
}

/** 表の1セル。[lineStarts] はセルの中の行の頭の位置。 */
internal data class SpreadTableCell(val text: AnnotatedString, val lineStarts: List<Int>)

/**
 * 測るための入力。[baseStyle] は描画が重ねる `LocalTextStyle`、[textWidthPx] はページの本文の幅。
 * [headingAccessoryPx] は見出しの脇の印のために空ける幅（印を出すときだけ）。空けるときは、見出しの高さも印の枠を下回らない。
 * [imageHeightPx] は画像の高さ。寸法が分からなければ大きい側（ページいっぱい）に取るよう、大きな値を返す。
 */
internal class SpreadMeasureInputs(
    val measurer: TextMeasurer,
    val baseStyle: TextStyle,
    val density: Density,
    val textWidthPx: Int,
    val headingAccessoryPx: Int,
    val colors: InlineMarkdownColors,
    val linkTaps: NoteLinkTaps?,
    /** 情報カードの文字の色。見開きは計測で作った文字をそのまま描くので、描く色を渡す。 */
    val infoColors: InfoRowColors = InfoRowColors.Unspecified,
    val imageHeightPx: (MarkdownBlock.Image) -> Float
)

/**
 * 本文に直に置いた1つのブロックを測る。**1回の呼び出しは途中で止められない**ので、巨大なブロックは見開きに入る前に弾く（→ `spreadAllowed`）。
 * 見開きの境目で割らないまとまりかを、ここで持たせる（→ [spreadKeepOf]）。引用の子はまとまりを持たない。
 * [lead] は本文の何番目のブロックかと型の部品の役から決まる（→ [isLeadParagraph]）。描画と同じ判定を呼び手が渡す。
 * [part] が箱に入るなら、箱の左右の余白を引いた幅で測り、箱の端なら上下の余白を端の行に足す（→ [FormBoxSlice]・`withBoxEdges`）。
 */
internal fun measureSpreadBlock(
    block: MarkdownBlock,
    inputs: SpreadMeasureInputs,
    lead: Boolean = false,
    part: FormPart = FormPart.Plain
): MeasuredSpreadBlock {
    val box = part.box
    val widthPx = box?.let { MarkdownBodyStyle.formBoxInnerWidthPx(inputs.textWidthPx, it.kind, inputs.density) } ?: inputs.textWidthPx
    val role = part.role
    val measured = if (block is MarkdownBlock.Heading && box != null && (role == FormRole.BoxLabel || role == FormRole.BoxHeading)) {
        measureBoxHead(block, role, box.kind, inputs, widthPx)
    } else if (block is MarkdownBlock.Heading && role is FormRole.TitleNumber) {
        measureHeading(block.level, numberedTitleText(inputs.inline(block.text), role.prefixLength, inputs.colors.link, role.start), inputs, widthPx, inputs.headingAccessoryPx)
    } else if (block is MarkdownBlock.Heading && role is FormRole.HeadingNumber) {
        val text = headingNumberText(inputs.inline(block.text), role, inputs.colors.link, inputs.colors.strikethrough)
        measureHeading(block.level, text, inputs, widthPx, inputs.headingAccessoryPx, door = role.door)
    } else if (block is MarkdownBlock.Blockquote && role == FormRole.IntroBand) {
        measureIntroBand(block, inputs, widthPx)
    } else if (block is MarkdownBlock.Heading && role == FormRole.OwnWordsHeading) {
        val chip = ownWordsChipWidthPx(inputs.measurer, inputs.baseStyle, inputs.density) + inputs.px(MarkdownBodyStyle.OwnWordsChipGap).toInt()
        val heading = measureHeading(block.level, inputs.inline(block.text), inputs, widthPx - chip, inputs.headingAccessoryPx)
        heading.copy(render = (heading.render as SpreadBlockRender.Heading).copy(ownWords = true))
    } else if (block is MarkdownBlock.Heading && role == FormRole.LevelLabel) {
        measureHeadLabel(block, kind = null, MarkdownBodyStyle.headingTopPadding(block.level), inputs, widthPx)
    } else if (block is MarkdownBlock.Paragraph && role == FormRole.LevelChip) {
        measureLevelChip(block, inputs, widthPx)
    } else if (block is MarkdownBlock.ListBlock && role is FormRole.Glossary) {
        measureGlossary(block, role, inputs, widthPx)
    } else if (block is MarkdownBlock.ListBlock && role is FormRole.InfoRows) {
        measureInfoRows(block, role, inputs, widthPx)
    } else if (block is MarkdownBlock.ListBlock && role == FormRole.PointCards) {
        measurePointCards(block, inputs, widthPx)
    } else if (block is MarkdownBlock.ListBlock && role == FormRole.RelatedChips) {
        measureRelatedChips(block, inputs, widthPx)
    } else {
        measureBlock(block, inputs, widthPx, inputs.headingAccessoryPx, quoted = false, lead = lead)
    }
    val kept = measured.spread.withKeep(spreadKeepOf(block))
    val spread = if (box == null) {
        kept
    } else {
        val edge = with(inputs.density) { MarkdownBodyStyle.formBoxPaddingVertical(box.kind).roundToPx().toFloat() }
        kept.withBoxEdges(top = if (box.first) edge else 0f, bottom = if (box.last) edge else 0f)
    }
    return MeasuredSpreadBlock(spread, measured.render, part)
}

/** 用語集を測る（描く側の [MarkdownGlossary] と同じ文字と書式）。記号の幅と間を引かず、項目の間を用語集の間で数える。 */
private fun measureGlossary(block: MarkdownBlock.ListBlock, role: FormRole.Glossary, inputs: SpreadMeasureInputs, widthPx: Int): MeasuredSpreadBlock =
    with(inputs) {
        val texts = block.items.mapIndexed { i, item -> glossaryText(inline(item.text), role.splits[i], colors.link) }
        val offsets = texts.runningFold(0) { offset, text -> offset + text.length + 1 }.dropLast(1)
        val itemLines = texts.mapIndexed { i, text -> spreadLines(measure(text, MarkdownBodyStyle.Paragraph, widthPx), offsets[i]) }
        MeasuredSpreadBlock(
            listSpreadBlock(itemLines, px(MarkdownBodyStyle.GlossaryItemSpacing), (offsets.lastOrNull() ?: 0) + (texts.lastOrNull()?.length ?: 0)),
            SpreadBlockRender.ListItems(block.items, texts, offsets, look = ListLook.Glossary)
        )
    }

/**
 * 情報カードの行を測る（描く側の [MarkdownInfoRows] と同じ文字と書式）。記号の幅と間を引かず、項目の間を間・罫・間の画素で数える。
 * **作った文字は見開きの描画がそのまま描く**ので、色も [SpreadMeasureInputs.infoColors] で付けて作る。
 */
private fun measureInfoRows(block: MarkdownBlock.ListBlock, role: FormRole.InfoRows, inputs: SpreadMeasureInputs, widthPx: Int): MeasuredSpreadBlock =
    with(inputs) {
        val texts = block.items.mapIndexed { i, item ->
            infoRowText(inline(item.text), role.splits[i], infoColors)
        }
        val offsets = texts.runningFold(0) { offset, text -> offset + text.length + 1 }.dropLast(1)
        val itemLines = texts.mapIndexed { i, text -> spreadLines(measure(text, MarkdownBodyStyle.InfoRow, widthPx), offsets[i]) }
        val spacing = px(MarkdownBodyStyle.InfoRowGap) * 2 + px(MarkdownBodyStyle.InfoRowRule)
        MeasuredSpreadBlock(
            listSpreadBlock(itemLines, spacing, (offsets.lastOrNull() ?: 0) + (texts.lastOrNull()?.length ?: 0)),
            SpreadBlockRender.ListItems(block.items, texts, offsets, look = ListLook.Info)
        )
    }

/**
 * 要点カードを測る（描く側の `PointCards` と同じ）。字は本文の書式で、カードの左右の余白・札・札と字の間を引いた幅で測り、項目の間をカードの間で数える。
 * カードは上下の余白を持たないので（→ features/note_typesetting.md 判断23）、項目の途中で割れても切れ端の端に何も足さない。
 */
private fun measurePointCards(block: MarkdownBlock.ListBlock, inputs: SpreadMeasureInputs, widthPx: Int): MeasuredSpreadBlock = with(inputs) {
    val texts = block.items.map { inline(it.text) }
    val offsets = texts.runningFold(0) { offset, text -> offset + text.length + 1 }.dropLast(1)
    val width = MarkdownBodyStyle.pointCardTextWidthPx(widthPx, pointBadgeWidthPx(measurer, baseStyle, density, block.items.size), density)
    val itemLines = texts.mapIndexed { i, text -> spreadLines(measure(text, MarkdownBodyStyle.Paragraph, width), offsets[i]) }
    MeasuredSpreadBlock(
        listSpreadBlock(itemLines, px(MarkdownBodyStyle.PointCardSpacing), (offsets.lastOrNull() ?: 0) + (texts.lastOrNull()?.length ?: 0)),
        SpreadBlockRender.ListItems(block.items, texts, offsets, look = ListLook.Points)
    )
}

/** 関連の札を測る（描く側の `RelatedChips` と同じ）。字は札の左右の余白を片側ずつ丸めて引いた幅で測り、項目の間を札の間で数える。 */
private fun measureRelatedChips(block: MarkdownBlock.ListBlock, inputs: SpreadMeasureInputs, widthPx: Int): MeasuredSpreadBlock = with(inputs) {
    val texts = block.items.map { inline(it.text) }
    val offsets = texts.runningFold(0) { offset, text -> offset + text.length + 1 }.dropLast(1)
    val width = widthPx - px(MarkdownBodyStyle.RelatedChipPaddingHorizontal).toInt() * 2
    val itemLines = texts.mapIndexed { i, text -> spreadLines(measure(text, MarkdownBodyStyle.RelatedChip, width), offsets[i]) }
    MeasuredSpreadBlock(
        listSpreadBlock(itemLines, px(MarkdownBodyStyle.RelatedChipSpacing), (offsets.lastOrNull() ?: 0) + (texts.lastOrNull()?.length ?: 0)),
        SpreadBlockRender.ListItems(block.items, texts, offsets, look = ListLook.Related)
    )
}

/**
 * 紹介文の帯を測る（描く側の [MarkdownIntroBand] と同じ並べ方）。題は帯の題の書式、中身は引用の書式（面を敷かない引用の行ではなく、コールアウトの中身と同じ）で、
 * 帯の左右の余白を片側ずつ丸めて引いた幅で測る。上下の余白は切れ端ごとに足す（各片をそれぞれ帯で描く）。
 */
private fun measureIntroBand(block: MarkdownBlock.Blockquote, inputs: SpreadMeasureInputs, widthPx: Int): MeasuredSpreadBlock = with(inputs) {
    val inner = widthPx - px(MarkdownBodyStyle.IntroBandPaddingHorizontal).toInt() * 2
    val children = buildList {
        block.content.callout?.title?.takeIf { it.isNotBlank() }?.let { title ->
            val text = inline(title)
            add(MeasuredSpreadBlock(SpreadBlock.Lines(spreadLines(measure(text, MarkdownBodyStyle.IntroBandTitle, inner), 0), text.length), SpreadBlockRender.BandTitle(text)))
        }
        block.content.blocks.forEach { child ->
            val measured = when (child) {
                is MarkdownBlock.Paragraph -> measureQuoteLines(child.text.lines(), inputs, inner, pull = false)
                else -> measureBlock(child, inputs, inner, headingAccessoryPx = 0, quoted = true)
            }
            add(measured.copy(render = measured.render.inBand()))
        }
    }
    val (spread, layouts) = quoteSpreadBlock(
        children.map { it.spread },
        spacing = px(MarkdownBodyStyle.BlockSpacing),
        padding = px(MarkdownBodyStyle.IntroBandPaddingVertical) * 2
    )
    MeasuredSpreadBlock(spread, SpreadBlockRender.Quote(children.zip(layouts), band = true))
}

/** 帯の中の子を、帯の字の色で描く印を付ける。 */
private fun SpreadBlockRender.inBand(): SpreadBlockRender = when (this) {
    is SpreadBlockRender.QuoteLines -> copy(band = true)
    is SpreadBlockRender.ListItems -> copy(band = true)
    else -> this
}

/**
 * 箱の頭の見出しを測る。[role] が頭の小さな言葉なら [MarkdownHeadLabel] の書式で、頭の見出しなら段の書式で（→ [MarkdownHeadingText] の `boxHead`）。
 * どちらも見出しの上の余白と線を持たない（箱の上の余白が代わりになる）。脇の印の枠は見出しと同じに取る。
 */
private fun measureBoxHead(
    block: MarkdownBlock.Heading,
    role: FormRole,
    kind: FormBoxKind,
    inputs: SpreadMeasureInputs,
    widthPx: Int
): MeasuredSpreadBlock = with(inputs) {
    if (role == FormRole.BoxLabel) return@with measureHeadLabel(block, kind, 0.dp, inputs, widthPx)
    val text = inline(block.text)
    val layout = measure(text, MarkdownBodyStyle.heading(block.level), widthPx - headingAccessoryPx)
    MeasuredSpreadBlock(
        SpreadBlock.Lines(
            spreadLines(layout, 0),
            text.length,
            minHeight = if (headingAccessoryPx > 0) px(HeadingAccessoryHeight) else 0f
        ),
        SpreadBlockRender.Heading(block.level, text, boxHead = kind)
    )
}

/**
 * 頭の小さな言葉を測る（描く側の [MarkdownHeadLabel] と同じ書式と上の余白）。上の余白は見出しと同じく切れ端ごとに足し、脇の印の枠は見出しと同じに取る。
 * 印の枠は、上の余白と言葉を並べた列の横に置くので、最低の高さは上の余白を含む高さと比べる（見出しの [MarkdownBodyStyle.headingSpaceAbovePx] と同じ）。
 */
private fun measureHeadLabel(block: MarkdownBlock.Heading, kind: FormBoxKind?, topPadding: Dp, inputs: SpreadMeasureInputs, widthPx: Int): MeasuredSpreadBlock =
    with(inputs) {
        val text = inline(block.text)
        val layout = measure(text, MarkdownBodyStyle.HeadLabel, widthPx - headingAccessoryPx)
        MeasuredSpreadBlock(
            SpreadBlock.Lines(
                spreadLines(layout, 0),
                text.length,
                fragmentPadding = px(topPadding),
                minHeight = if (headingAccessoryPx > 0) px(HeadingAccessoryHeight) else 0f
            ),
            SpreadBlockRender.HeadLabel(text, kind, topPadding)
        )
    }

/** レベルの札を測る（描く側の [MarkdownLevelChip] と同じ）。字は札の左右の余白を片側ずつ丸めて引いた幅で測り、上下の余白を切れ端ごとに足す。 */
private fun measureLevelChip(block: MarkdownBlock.Paragraph, inputs: SpreadMeasureInputs, widthPx: Int): MeasuredSpreadBlock = with(inputs) {
    val text = inline(block.text)
    val inner = widthPx - with(density) { MarkdownBodyStyle.LevelChipPaddingHorizontal.roundToPx() * 2 }
    val layout = measure(text, MarkdownBodyStyle.LevelChip, inner)
    MeasuredSpreadBlock(
        SpreadBlock.Lines(spreadLines(layout, 0), text.length, fragmentPadding = px(MarkdownBodyStyle.LevelChipPaddingVertical) * 2),
        SpreadBlockRender.LevelChip(text)
    )
}

/** 描画の `padding`・`size`・`spacedBy` と同じく、寸法を1つずつ画素へ丸める。dp を足してから丸めない（端数の密度で描画とずれる）。 */
private fun SpreadMeasureInputs.px(dp: Dp): Float = with(density) { dp.roundToPx().toFloat() }

private fun SpreadMeasureInputs.measure(text: AnnotatedString, style: TextStyle, widthPx: Int): TextLayoutResult =
    measurer.measure(text, baseStyle.merge(style), constraints = Constraints(maxWidth = widthPx.coerceAtLeast(1)), density = density)

private fun SpreadMeasureInputs.inline(text: String): AnnotatedString = inlineMarkdown(text, colors, linkTaps)

/**
 * 幅 [widthPx] で1つのブロックを測る。[headingAccessoryPx] は見出しの脇の印の幅で、引用の中では0。
 * [quoted] なら引用の中のブロックで、リストを引用の書式で測る。
 */
private fun measureBlock(
    block: MarkdownBlock,
    inputs: SpreadMeasureInputs,
    widthPx: Int,
    headingAccessoryPx: Int,
    quoted: Boolean,
    lead: Boolean = false
): MeasuredSpreadBlock = with(inputs) {
    when (block) {
        is MarkdownBlock.Paragraph -> {
            val text = inline(block.text)
            val layout = measure(text, if (lead) MarkdownBodyStyle.Lead else MarkdownBodyStyle.Paragraph, widthPx)
            MeasuredSpreadBlock(SpreadBlock.Lines(spreadLines(layout, 0), text.length), SpreadBlockRender.Paragraph(text, lead))
        }

        is MarkdownBlock.Heading -> measureHeading(block.level, inline(block.text), inputs, widthPx, headingAccessoryPx)

        is MarkdownBlock.ListBlock -> {
            val spacing = px(MarkdownBodyStyle.ListItemSpacing)
            val gap = px(MarkdownBodyStyle.ListMarkerGap)
            val texts = block.items.map { inline(it.text) }
            val offsets = texts.runningFold(0) { offset, text -> offset + text.length + 1 }.dropLast(1)
            val itemLines = block.items.mapIndexed { index, item ->
                val marker = if (item.checked != null) {
                    px(MarkdownBodyStyle.CheckboxSize)
                } else if (item.marker is ListMarker.Ordered) {
                    orderedBadgeWidthPx(listMarkerText(item), inputs).toFloat()
                } else {
                    measure(AnnotatedString(listMarkerText(item)), listTextStyle(quoted), widthPx).size.width.toFloat()
                }
                // 描画は字下げを1つの `padding(start = 字下げ × 深さ)` で付けるので、掛けてから丸める。
                val indent = px(MarkdownBodyStyle.ListIndentPerDepth * item.depth)
                val width = (widthPx - indent - marker - gap).roundToInt()
                spreadLines(measure(texts[index], listTextStyle(quoted), width), offsets[index])
            }
            MeasuredSpreadBlock(
                listSpreadBlock(itemLines, spacing, (offsets.lastOrNull() ?: 0) + (texts.lastOrNull()?.length ?: 0)),
                SpreadBlockRender.ListItems(block.items, texts, offsets, quoted)
            )
        }

        is MarkdownBlock.Blockquote -> {
            val face = calloutFaceOf(block.content.callout)
            val inner = quoteInnerWidthPx(widthPx, density, face)
            val children = buildList {
                block.content.callout?.let { add(measureCalloutHeader(calloutLabelOf(it), inline(it.title), face, inputs, inner)) }
                block.content.blocks.forEach { child ->
                    add(
                        when (child) {
                            is MarkdownBlock.Paragraph -> measureQuoteLines(child.text.lines(), inputs, inner, pull = face == null)
                            is MarkdownBlock.Image -> measureQuoteLines(listOf(child.sourceText()), inputs, inner, pull = face == null)
                            else -> measureBlock(child, inputs, inner, headingAccessoryPx = 0, quoted = true)
                        }
                    )
                }
            }
            val (spread, layouts) = quoteSpreadBlock(
                children.map { it.spread },
                spacing = px(MarkdownBodyStyle.BlockSpacing),
                // 切れ端ごとに、縦線の上下の余白か、面の上下の余白を足す（描画の QuoteOrFaceFrame と同じ）。
                padding = with(density) { (if (face == null) MarkdownBodyStyle.QuoteVerticalPadding else MarkdownBodyStyle.CalloutPaddingVertical).roundToPx() * 2f }
            )
            MeasuredSpreadBlock(spread, SpreadBlockRender.Quote(children.zip(layouts), face))
        }

        is MarkdownBlock.CodeBlock -> {
            val text = codeAnnotatedString(block)
            val layout = measure(text, MarkdownBodyStyle.Code, MarkdownBodyStyle.codeInnerWidthPx(widthPx, density))
            // 切れ端ごとに枠の上下の余白と、札があれば頭の行（札・間・罫・間）を足す。描画（MarkdownCodeBlock）と同じ順の寸法。
            val labelHeight = block.language?.let { language ->
                measurer.measure(AnnotatedString(language), baseStyle.merge(MarkdownBodyStyle.CodeLabel), maxLines = 1, density = density).size.height
            }
            MeasuredSpreadBlock(
                SpreadBlock.Lines(
                    spreadLines(layout, 0),
                    text.length,
                    fragmentPadding = MarkdownBodyStyle.codeFragmentPaddingPx(labelHeight, density).toFloat()
                ),
                SpreadBlockRender.Code(text, block.language)
            )
        }

        is MarkdownBlock.Table -> {
            val columns = block.headers.size.coerceAtLeast(1)
            // セルの余白と行の罫は、描画（`padding`・`HorizontalDivider`）と同じく1つずつ画素へ丸めてから足す。
            val cellWidth = widthPx / columns - with(density) { MarkdownBodyStyle.TableCellPaddingHorizontal.roundToPx() * 2 }
            val cellPadding = with(density) { MarkdownBodyStyle.TableCellPaddingVertical.roundToPx() * 2f }
            val texts = listOf(block.headers) + block.renderedRows()
            var offset = 0
            val rows = mutableListOf<SpreadTableRow>()
            val cells = texts.mapIndexed { rowIndex, row ->
                val style = if (rowIndex == 0) MarkdownBodyStyle.TableHeader else MarkdownBodyStyle.TableCell
                val divider = with(density) { (if (rowIndex == 0) 1.dp else 0.5.dp).roundToPx().toFloat() }
                val measured = row.map { cell ->
                    val text = inline(cell.trim())
                    val layout = measure(text, style, cellWidth)
                    val lines = spreadLines(layout, offset)
                    offset += text.length + 1
                    text to (lines to (0 until layout.lineCount).map { layout.getLineStart(it) })
                }
                rows += SpreadTableRow(measured.map { it.second.first }, padding = cellPadding + divider)
                measured.map { (text, lines) -> SpreadTableCell(text, lines.second) }
            }
            MeasuredSpreadBlock(SpreadBlock.Table(rows, offset), SpreadBlockRender.Table(cells))
        }

        is MarkdownBlock.Image -> MeasuredSpreadBlock(SpreadBlock.Image(imageHeightPx(block)), SpreadBlockRender.Image(block))

        MarkdownBlock.HorizontalRule -> MeasuredSpreadBlock(
            SpreadBlock.Rule(px(MarkdownBodyStyle.RuleThickness) + px(MarkdownBodyStyle.RuleVerticalPadding) * 2),
            SpreadBlockRender.Rule
        )
    }
}

/** 見出しを測る（描く側の [MarkdownHeadingText] と同じ）。[text] は描く文字で、型の部品が書式を変えた文字（→ [numberedTitleText]）もそのまま測る。 */
private fun measureHeading(
    level: Int,
    text: AnnotatedString,
    inputs: SpreadMeasureInputs,
    widthPx: Int,
    headingAccessoryPx: Int,
    door: Boolean = false
): MeasuredSpreadBlock =
    with(inputs) {
        val layout = measure(text, MarkdownBodyStyle.heading(level), widthPx - headingAccessoryPx)
        MeasuredSpreadBlock(
            SpreadBlock.Lines(
                spreadLines(layout, 0),
                text.length,
                fragmentPadding = MarkdownBodyStyle.headingSpaceAbovePx(level, density, door).toFloat(),
                minHeight = if (headingAccessoryPx > 0) px(HeadingAccessoryHeight) else 0f
            ),
            SpreadBlockRender.Heading(level, text, door = door)
        )
    }

/** 番号の札の幅。描画（`OrderedBadge`）と同じく、最小の大きさと「字の幅＋左右の余白（片側ずつ画素へ丸める）」の大きいほう。 */
private fun orderedBadgeWidthPx(text: String, inputs: SpreadMeasureInputs): Int = with(inputs) {
    val textWidth = measurer.measure(AnnotatedString(text), baseStyle.merge(MarkdownBodyStyle.OrderedBadgeText), density = density).size.width
    with(density) {
        maxOf(MarkdownBodyStyle.OrderedBadgeMinSize.roundToPx(), textWidth + MarkdownBodyStyle.OrderedBadgePaddingHorizontal.roundToPx() * 2)
    }
}

/**
 * 引用の外の幅 [widthPx] から、中のブロックを並べる幅を出す。**描画（[QuoteFrame] の字下げ・[CalloutFaceFrame] の左右の余白）と同じく、余白を先に画素へ丸めてから引く。**
 * 引いてから丸めると、余白が半画素の密度で1画素広くなり、コールアウトの題を送るか（[calloutTitleBelow]）が描画と分かれる。
 */
internal fun quoteInnerWidthPx(widthPx: Int, density: Density, face: CalloutFace? = null): Int =
    widthPx - with(density) {
        // 面は左右の余白をそれぞれ画素へ丸める（Modifier.padding と同じ）。
        if (face == null) {
            MarkdownBodyStyle.QuoteIndent.roundToPx()
        } else {
            MarkdownBodyStyle.CalloutPaddingHorizontal.roundToPx() * 2
        }
    }

/** 引用の中の行を、1行ずつ別の文字として測る（描く側の [MarkdownQuoteLines] と同じ）。 */
private fun measureQuoteLines(raw: List<String>, inputs: SpreadMeasureInputs, widthPx: Int, pull: Boolean): MeasuredSpreadBlock = with(inputs) {
    val texts = raw.map { inline(it) }
    val offsets = texts.runningFold(0) { offset, text -> offset + text.length + 1 }.dropLast(1)
    val lines = texts.flatMapIndexed { index, text -> spreadLines(measure(text, quoteLineStyle(pull), widthPx), offsets[index]) }
    MeasuredSpreadBlock(
        SpreadBlock.Lines(lines, (offsets.lastOrNull() ?: 0) + (texts.lastOrNull()?.length ?: 0)),
        SpreadBlockRender.QuoteLines(texts, offsets, pull)
    )
}

/**
 * コールアウトの頭を測る（描く側の [MarkdownCalloutHeader] と同じ並べ方）。題が無ければ言葉の1行。
 * 言葉が長ければ題を次の行へ送り（→ [calloutTitleBelow]）、言葉の高さを題の最初の行に足す — 続きの切れ端には言葉を置かない。
 * 同じ行なら言葉と題は基線で揃うので、高いほうの基線に合わせて題をずらした分を最初の行に、言葉が題より下へ出る分を最後の行に足す。
 */
private fun measureCalloutHeader(
    label: CalloutLabel,
    title: AnnotatedString,
    face: CalloutFace?,
    inputs: SpreadMeasureInputs,
    widthPx: Int
): MeasuredSpreadBlock =
    with(inputs) {
        // 言葉は線画の置き場所込みで測る（描画の MarkdownCalloutHeader と同じ文字と置き場所）。
        val labelLayout = measurer.measure(
            calloutLabelText(label, face),
            baseStyle.merge(MarkdownBodyStyle.CalloutLabelText),
            constraints = Constraints(maxWidth = widthPx.coerceAtLeast(1)),
            placeholders = calloutLabelPlaceholders(label, face),
            density = density
        )
        val render = SpreadBlockRender.CalloutHeader(label, title, face)
        if (title.isEmpty()) {
            return@with MeasuredSpreadBlock(SpreadBlock.Lines(listOf(SpreadLine(labelLayout.size.height.toFloat(), 0)), 0), render)
        }
        val labelWidth = calloutLabelWidthPx(measurer, baseStyle, density, label, face)
        if (calloutTitleBelow(labelWidth.toFloat(), widthPx.toFloat())) {
            val titleLayout = measure(title, MarkdownBodyStyle.CalloutTitleText, widthPx)
            MeasuredSpreadBlock(SpreadBlock.Lines(spreadLines(titleLayout, 0, labelLayout.size.height.toFloat()), title.length), render)
        } else {
            measureCalloutTitle(labelLayout, title, render, inputs, widthPx)
        }
    }

private fun measureCalloutTitle(
    labelLayout: TextLayoutResult,
    title: AnnotatedString,
    render: SpreadBlockRender.CalloutHeader,
    inputs: SpreadMeasureInputs,
    widthPx: Int
): MeasuredSpreadBlock = with(inputs) {
    val gapPx = with(density) { MarkdownBodyStyle.CalloutLabelGap.roundToPx() }
    val titleWidth = (widthPx - labelLayout.size.width - gapPx).coerceAtLeast(1)
    val titleLayout = measure(title, MarkdownBodyStyle.CalloutTitleText, titleWidth)
    val top = maxOf(labelLayout.firstBaseline, titleLayout.firstBaseline)
    val titleShift = top - titleLayout.firstBaseline
    val labelBottom = top - labelLayout.firstBaseline + labelLayout.size.height
    val below = (labelBottom - (titleShift + titleLayout.size.height)).coerceAtLeast(0f)
    val lines = spreadLines(titleLayout, 0, titleShift).toMutableList()
    lines[lines.lastIndex] = lines.last().copy(height = lines.last().height + below)
    MeasuredSpreadBlock(SpreadBlock.Lines(lines, title.length), render)
}

/**
 * 測った行 [layout] を、見開きの行（高さと、ブロックの中の頭の位置）にする。[firstExtra] は最初の行に足す高さ（コールアウトの題を言葉の基線へ揃えてずらした分）。
 *
 * Compose は、**文字の最初の行**に行の高さより背の高い書体（チベット文字など）があると、はみ出す分を文字の上と下に足す。
 * ページの途中から始まる切れ端では途中の行が最初の行になり、全文の計測に出ない分が足されるので、その量を行ごとに [SpreadLine.startExtra] へ持つ。
 * 全文の計測に足された分は最初の行へまとめる — 下に足された分も、最初の行を含む切れ端にだけ付く。
 */
private fun SpreadMeasureInputs.spreadLines(layout: TextLayoutResult, offset: Int, firstExtra: Float = 0f): List<SpreadLine> {
    val last = layout.lineCount - 1
    val heights = FloatArray(layout.lineCount) { layout.getLineBottom(it) - layout.getLineTop(it) }
    val alone = List(layout.lineCount) { if (last > 0) lineAlonePx(layout, it) else null }
    alone.firstOrNull()?.let { first ->
        // 段落を分けて組んだ文字（用語集）では、下に足された分が最後の行にあるとは限らない。引かずに多めに数える。
        if (layout.layoutInput.text.paragraphStyles.isEmpty()) heights[last] -= first - heights[0]
        heights[0] = first
    }
    return heights.mapIndexed { line, height ->
        SpreadLine(
            height = height + if (line == 0) firstExtra else 0f,
            charStart = offset + layout.getLineStart(line),
            startExtra = if (line == 0) 0f else ((alone[line] ?: height) - height).coerceAtLeast(0f)
        )
    }
}

/**
 * 行 [line] だけを組んだ高さ。**はみ出しうる行だけを測り、ほかは null を返す** — 全部の行を組み直すと、長い段落の計測が何倍にもなる。
 * 行の高さが字の1.5倍に足りない書式（見出し・題）では、和文でもはみ出しうるので全部の行を測る。
 */
private fun SpreadMeasureInputs.lineAlonePx(layout: TextLayoutResult, line: Int): Float? {
    val input = layout.layoutInput
    val text = input.text.subSequence(layout.getLineStart(line), layout.getLineEnd(line, visibleEnd = true))
    val style = input.style
    val roomy = style.lineHeight.isSp && style.fontSize.isSp && style.lineHeight.value >= style.fontSize.value * 1.5f
    if (text.isEmpty() || roomy && text.all { it.isCommonScript() }) return null
    return measurer.measure(text, style, constraints = input.constraints, density = density).size.height.toFloat()
}

/**
 * 行の高さが字の1.5倍あれば、行からはみ出さない字か。欧文・記号・かな・漢字・ハングル・全角・絵文字の範囲で、
 * `◌` と `☸` だけは背の高い書体（チベット文字など）で組まれる。ほかの用字は書体によるので、組んで確かめる。
 */
private fun Char.isCommonScript(): Boolean = this != '\u25CC' && this != '\u2638' && (
    this <= '\u024F' || this in '\u2000'..'\u2BFF' || this in '\u2E80'..'\u9FFF' || this in '\uAC00'..'\uD7AF' ||
        this in '\uFE00'..'\uFE0F' || this in '\uFF00'..'\uFFEF' || this in '\uD83C'..'\uD83E' || isLowSurrogate()
    )

/**
 * ページの1つの切れ端を描く。[fitHeightPx] は組版が表の行を割ったときの高さ（`paginateSpread` の低いほうのページの高さ）で、
 * 表の切れ端を同じ割り方で引き直すのに使う。
 */
@Composable
internal fun SpreadSliceView(
    measured: MeasuredSpreadBlock,
    slice: SpreadSlice,
    fitHeightPx: Float,
    imageLoader: NoteImageLoader?,
    imageMeasurements: NoteImageMeasurements?,
    headingAccessory: (@Composable (blockIndex: Int) -> Unit)?
) {
    val range = slice.charStart until slice.charEnd
    when (val render = measured.render) {
        is SpreadBlockRender.Paragraph -> MarkdownParagraphText(render.text.cut(range), render.lead)

        is SpreadBlockRender.Heading -> if (headingAccessory == null || slice.charStart > 0) {
            MarkdownHeadingText(render.level, render.text.cut(range), boxHead = render.boxHead, ownWords = render.ownWordsAt(slice), door = render.door)
        } else {
            // 印の枠は、印の有無にかかわらず計測と同じ寸法で取る。メモが届いても消えても組み直さずに済む。
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) {
                    MarkdownHeadingText(render.level, render.text.cut(range), boxHead = render.boxHead, ownWords = render.ownWordsAt(slice), door = render.door)
                }
                Box(modifier = Modifier.size(HeadingAccessoryWidth, HeadingAccessoryHeight), contentAlignment = Alignment.Center) {
                    // 脇の印は本文ではないので、選択のコピーに入れない（→ features/margin_quote.md §11）。
                    DisableSelection { headingAccessory(slice.blockIndex) }
                }
            }
        }

        is SpreadBlockRender.LevelChip -> MarkdownLevelChip(render.text.cut(range))

        is SpreadBlockRender.HeadLabel -> if (headingAccessory == null || slice.charStart > 0) {
            MarkdownHeadLabel(render.text.cut(range), render.kind, render.topPadding)
        } else {
            // 見出しと同じく、印の枠は計測と同じ寸法で取る。
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) { MarkdownHeadLabel(render.text.cut(range), render.kind, render.topPadding) }
                Box(modifier = Modifier.size(HeadingAccessoryWidth, HeadingAccessoryHeight), contentAlignment = Alignment.Center) {
                    DisableSelection { headingAccessory(slice.blockIndex) }
                }
            }
        }

        is SpreadBlockRender.ListItems -> MarkdownListRows(
            render.items.indices.mapNotNull { index ->
                val start = render.offsets[index]
                val end = start + render.texts[index].length
                if (!overlaps(start, end, slice)) return@mapNotNull null
                MarkdownListRow(
                    item = render.items[index],
                    text = render.texts[index].cut(maxOf(slice.charStart, start) - start until minOf(slice.charEnd, end) - start),
                    showMarker = slice.charStart <= start,
                    ordinal = index
                )
            },
            render.quoted,
            render.look,
            ink = if (render.band) OnIntroBand else null,
            itemCount = render.items.size
        )

        is SpreadBlockRender.QuoteLines -> MarkdownQuoteLines(
            render.lines.indices.mapNotNull { index ->
                val start = render.offsets[index]
                val end = start + render.lines[index].length
                if (!overlaps(start, end, slice)) return@mapNotNull null
                render.lines[index].cut(maxOf(slice.charStart, start) - start until minOf(slice.charEnd, end) - start)
            },
            render.pull,
            ink = if (render.band) OnIntroBand else null
        )

        // 子の表は行を割らずに組んだので、割らない高さで引き直す（→ quoteChildSlice）。
        is SpreadBlockRender.Quote -> {
            val children: @Composable ColumnScope.() -> Unit = {
                render.children.forEach { (child, layout) ->
                    quoteChildSlice(slice, layout)?.let { SpreadSliceView(child, it, Float.POSITIVE_INFINITY, imageLoader, imageMeasurements, null) }
                }
            }
            if (render.band) IntroBandFrame(children) else QuoteOrFaceFrame(render.face, showMark = slice.charStart == 0, content = children)
        }

        is SpreadBlockRender.BandTitle -> IntroBandTitleText(render.text.cut(range))

        is SpreadBlockRender.CalloutHeader -> MarkdownCalloutHeader(render.label, render.title.cut(range), showLabel = slice.unitStart == 0, face = render.face)

        is SpreadBlockRender.Code -> MarkdownCodeBlock(codeFragmentText(render.text, range), render.language)

        is SpreadBlockRender.Table -> {
            val lines = spreadTableLines(measured.spread as SpreadBlock.Table, render, slice, fitHeightPx)
            MarkdownTableView(lines.filter { it.header }.map { it.cells }, lines.filterNot { it.header }.map { it.cells })
        }

        is SpreadBlockRender.Image -> {
            val heightDp = with(LocalDensity.current) { slice.height.toDp().value.toInt() }
            MarkdownImage(render.block, imageLoader, imageMeasurements, maxHeightDp = heightDp)
        }

        SpreadBlockRender.Rule -> MarkdownHorizontalRule()
    }
}

/**
 * ページに置いた1つの切れ端を描く。箱に入るブロック（[MeasuredSpreadBlock.part]）は箱の切れ端の中に描く（→ features/note_typesetting.md 判断19）。
 * 箱は、箱の最初のブロックの最初の単位を出す切れ端だけが上の角と余白を、最後のブロックの最後の単位を出す切れ端だけが下の角と余白を持つ。
 * **ページの境目では箱を閉じない** — ページの最後の切れ端は面を下へ伸ばさず、角も丸めない。計測（`withBoxEdges`）と同じ規則。
 */
@Composable
internal fun SpreadPageSlice(
    measured: MeasuredSpreadBlock,
    slice: SpreadSlice,
    lastOnPage: Boolean,
    fitHeightPx: Float,
    imageLoader: NoteImageLoader?,
    imageMeasurements: NoteImageMeasurements?,
    headingAccessory: (@Composable (blockIndex: Int) -> Unit)?
) {
    val box = measured.part.box
    if (box == null) {
        SpreadSliceView(measured, slice, fitHeightPx, imageLoader, imageMeasurements, headingAccessory)
        return
    }
    val closes = box.last && slice.unitEnd == measured.spread.unitCount(fitHeightPx)
    FormBoxSlice(
        kind = box.kind,
        top = box.first && slice.unitStart == 0,
        bottom = closes,
        fillBelow = if (closes || lastOnPage) 0.dp else MarkdownBodyStyle.BlockSpacing
    ) {
        SpreadSliceView(measured, slice, fitHeightPx, imageLoader, imageMeasurements, headingAccessory)
    }
}

/** 自分の言葉の札の出し方。前のページから続く見出しの続きでは、札の幅だけ空けて字の折り返しを計測とそろえる。 */
private fun SpreadBlockRender.Heading.ownWordsAt(slice: SpreadSlice): OwnWords = when {
    !ownWords -> OwnWords.None
    slice.charStart == 0 -> OwnWords.Shown
    else -> OwnWords.Hidden
}

/** 表の切れ端で描く1行。[header] なら見出しの行（の切れ端）で、見出しの書式で描く。 */
internal data class SpreadTableLine(val header: Boolean, val cells: List<AnnotatedString>)

/** 表の切れ端 [slice] に出す行を、組版と同じ割り方（[fitHeightPx]）で引き直す（→ [SpreadTableUnits]）。 */
internal fun spreadTableLines(
    table: SpreadBlock.Table,
    render: SpreadBlockRender.Table,
    slice: SpreadSlice,
    fitHeightPx: Float
): List<SpreadTableLine> = SpreadTableUnits(table, fitHeightPx).parts(slice.unitStart, slice.unitEnd).map { part ->
    SpreadTableLine(
        header = part.row == 0,
        cells = render.rows[part.row].map { cell ->
            val lines = part.linesOf(cell.lineStarts.size)
            if (lines.isEmpty()) AnnotatedString("") else cell.text.cut(
                cell.lineStarts[lines.first] until (cell.lineStarts.getOrNull(lines.last + 1) ?: cell.text.length)
            )
        }
    )
}

/** 見出しの脇の印の枠。印（`HeadingMemoMark`）は押せる大きさとしてこの四方を取り、見開きはこの寸法で測って描く。 */
internal val HeadingAccessoryWidth = 48.dp
internal val HeadingAccessoryHeight = 48.dp

private fun overlaps(start: Int, end: Int, slice: SpreadSlice): Boolean =
    start < slice.charEnd && end > slice.charStart || start == end && start in slice.charStart until maxOf(slice.charEnd, slice.charStart + 1)

/**
 * コードの枠の切れ端の文字。切れ端の範囲は次の行の頭の手前までで、行の終わりの改行を含む。
 * **最後の改行を落とす** — 残すと空の行を1行余分に描き、計測した切れ端より1行高くなる（ページの下端で切れる）。
 */
internal fun codeFragmentText(text: AnnotatedString, range: IntRange): AnnotatedString {
    val cut = text.cut(range)
    return if (cut.endsWith('\n')) cut.subSequence(0, cut.length - 1) else cut
}

private fun AnnotatedString.cut(range: IntRange): AnnotatedString {
    val start = range.first.coerceIn(0, length)
    val end = (range.last + 1).coerceIn(start, length)
    return subSequence(start, end)
}
