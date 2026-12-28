package com.example.newproject.ui.markdown

import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.DisableSelection
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.draw.alpha
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableFloatState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.layout.FirstBaseline
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.example.newproject.domain.NoteLink
import com.example.newproject.domain.markdown.ListItem
import com.example.newproject.domain.markdown.ListMarker
import com.example.newproject.domain.markdown.listMarkerText
import com.example.newproject.domain.markdown.MarkdownBlock
import com.example.newproject.domain.markdown.QuoteContent
import com.example.newproject.domain.markdown.renderedRows
import com.example.newproject.domain.markdown.parseMarkdownBlocks
import com.example.newproject.domain.markdown.sourceText
import com.example.newproject.ui.theme.CodeWindowSelection
import com.example.newproject.ui.theme.InlineCodeWash
import com.example.newproject.ui.theme.ReadingAccent
import com.example.newproject.ui.theme.PointCard
import com.example.newproject.ui.theme.OnPointBadge
import com.example.newproject.ui.theme.IntroBand
import com.example.newproject.ui.theme.OnIntroBand
import com.example.newproject.ui.theme.ReadingChip
import com.example.newproject.ui.theme.ContentDivider
import com.example.newproject.ui.theme.OnSurfaceMuted
import com.example.newproject.ui.theme.OnSurfaceSubtle
import com.example.newproject.ui.theme.ChatDivider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.Density
import androidx.compose.foundation.layout.defaultMinSize
import com.example.newproject.ui.theme.ReadingBadge
import com.example.newproject.ui.theme.CalloutFaces
import com.example.newproject.ui.theme.CalloutFaceTone
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.foundation.text.InlineTextContent
import com.example.newproject.ui.theme.CodeNumber
import com.example.newproject.ui.theme.CodeComment
import com.example.newproject.ui.theme.CodeString
import com.example.newproject.ui.theme.CodeKeyword
import com.example.newproject.domain.markdown.CodeTokenKind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import com.example.newproject.ui.theme.OnCodeWindow
import com.example.newproject.ui.theme.CodeWindowRule
import com.example.newproject.ui.theme.CodeWindowLabel
import com.example.newproject.ui.theme.CodeWindow
import com.example.newproject.ui.theme.OnSurface
import com.example.newproject.ui.theme.FormBoxes
import com.example.newproject.ui.theme.FormBoxTone
import com.example.newproject.domain.FormBoxKind
import com.example.newproject.domain.FormPart
import com.example.newproject.domain.FormRole
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path

@Composable
internal fun MarkdownNoteContent(
    content: String,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    // セクションモデル側で既にパース済みなら渡して再パースを避ける
    precomputedBlocks: List<MarkdownBlock>? = null,
    // null なら画像を読み込まず原文のまま出す（画像を持たない文脈で使い回すため）
    imageLoader: NoteImageLoader? = null,
    // 画像の寸法を通常表示と全画面で共有する入れ物。null なら共有しない
    // （画像を持たない文脈や、進捗を報告しない画面で使い回すため）。
    imageMeasurements: NoteImageMeasurements? = null,
    // 見出しの脇に置くもの（ブロック番号を受け取る）。null なら見出しだけを描く。
    // **ブロックを増やさずに脇へ置く** — LazyColumn の index がずれると、節の判定と進捗の報告が壊れる。
    headingAccessory: (@Composable (blockIndex: Int) -> Unit)? = null,
    // ノートと見出しへのリンクを押したとき（→ features/note_links.md）。null ならリンクは押せない文字列のまま描く。
    onLink: ((NoteLink) -> Unit)? = null,
    // 選択メニューに「引用して書く」を置ける本文か（→ features/margin_quote.md §5.1）。**今のノートの本文だけが真にし、呼ぶ場所ごとに固定する。**
    quotable: Boolean = false,
    // 「引用して書く」の受け手。null の間は項目を出さない。
    onQuote: ((QuoteSelection) -> Unit)? = null,
    // 選択メニューが出ている間の範囲の書き先。机の札だけが渡す（→ QuoteOffers）。
    quoteOffers: QuoteOffers? = null,
    // 見出しを上端に置くための末尾の余白（→ EndSpace）。null なら末尾に余白を足さない。
    endSpace: EndSpace? = null,
    // 一覧の高さと一緒に伸ばす末尾の余白（px → ReaderPaperEnd）。測るときに読む。
    endExtension: () -> Int = NoExtension,
    // 本文の列を中央に置く左右の余白（→ MarkdownBodyStyle.columnInset）。一覧は幅いっぱいのまま内側に足す。
    columnInset: Dp = 0.dp,
    // 本文の末尾に並べるタグの札（→ NoteTagRow）。**最後のブロックと同じ項目の中に置き、一覧の項目を増やさない** —
    // 項目の番号はブロックの番号として節の判定・進捗の報告・末尾の余白が読むので、ブロックでない項目を足すと番号の外を指す。
    tags: List<String> = emptyList(),
    // ブロックごとの型の部品の役（→ NoteSectionModel.formParts）。[precomputedBlocks] と同じ解析から渡す。長さが合わなければ使わない。
    formParts: List<FormPart> = emptyList()
) {
    val blocks = remember(content, precomputedBlocks) {
        precomputedBlocks ?: parseMarkdownBlocks(content)
    }
    val parts = formParts.takeIf { it.size == blocks.size }
    // リンクの装飾は文字列ごとに覚えるので、口は作り直さずに中身だけ差し替える。
    val currentOnLink by rememberUpdatedState(onLink)
    val linkTaps = remember(onLink != null) { if (onLink != null) NoteLinkTaps { currentOnLink?.invoke(it) } else null }

    // 範囲の矩形（窓の座標）から始まりのブロックを決める材料。描き直しには使わないので状態にしない。
    val quoteGeometry = remember { QuoteGeometry() }
    val selectionAt: (String, Rect) -> QuoteSelection = { text, rect ->
        val boxes = listState.layoutInfo.visibleItemsInfo.map { item ->
            BlockBox(item.index, quoteGeometry.listTop + item.offset, quoteGeometry.listTop + item.offset + item.size)
        }
        // 一覧のいちばん上で張り付いているなら、始まりは見えている（→ quoteSourceAt）。
        val contentAbove = listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0
        val at = quoteSourceAt(rect.top, quoteGeometry.visibleTop, boxes, contentAbove)
        QuoteSelection(text, at.source, at.hint)
    }

    val endRequest = endSpace?.wanted
    if (endSpace != null && endRequest != null) {
        LaunchedEffect(endSpace, endRequest) { settleAtTop(listState, endSpace, endRequest) }
    }
    val density = LocalDensity.current
    val endPx = endSpace?.bottomPx ?: 0
    val bodyPadding = remember(density, columnInset, endPx, endExtension, endSpace) {
        BodyPadding(density, columnInset, endPx) { endExtension().also { endSpace?.extensionPx = it } }
    }

    QuoteSelectionContainer(quotable = quotable, onQuote = onQuote, selectionAt = selectionAt, modifier = modifier, offers = quoteOffers) {
        CompositionLocalProvider(LocalNoteLinkTaps provides linkTaps) {
            // **長押しの見張りは選択の容器の修飾子に付けない。** 付けると押下の途中で見張りが作り直され
            // （PointerInputResetException）、指離しを受け取れずに長押しでもリンクが開く。容器の修飾子は選択の状態で並びが変わる。
            // 見張りだけを持つ内側の層に置き、最小の大きさも渡して本文の並べ方を変えない。
            Box(
                modifier = (linkTaps?.let { Modifier.watchLinkPresses(it) } ?: Modifier)
                    .onGloballyPositioned { quoteGeometry.visibleTop = it.boundsInRoot().top },
                propagateMinConstraints = true
            ) {
                // **幅は内容で決めず、置かれた幅いっぱいに組む。** 机の画面は一覧の幅の変化で、広がる途中の縮みと送りを見分ける
                // （→ lazyFaceMoved）。内容で決めると、表示中の段落が替わるだけで幅が変わり、リンクの送りを縮みと取り違える。
                // 本文が無くタグだけのノートは、一覧の外に札の行だけを置く。一覧に項目を足すと、架空のブロックの進捗と引用元を報告する。
                // **空の一覧は組んでおく** — 組まないと、共有の listState に前のノートの配置が残り、進捗の報告や節の判定が前のノートの項目を読む。
                if (blocks.isEmpty()) {
                    Column {
                        if (tags.isNotEmpty()) NoteTagRow(tags, modifier = Modifier.padding(horizontal = columnInset))
                        LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().height(0.dp)) {}
                    }
                    return@Box
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { quoteGeometry.listTop = it.positionInRoot().y },
                    contentPadding = bodyPadding,
                    verticalArrangement = Arrangement.spacedBy(MarkdownBodyStyle.BlockSpacing)
                ) {
                    items(blocks.size) { i ->
                        val part = parts?.get(i) ?: FormPart.Plain
                        if (i == blocks.lastIndex && tags.isNotEmpty()) {
                            Column {
                                MarkdownBlockItem(blocks, i, part, headingAccessory, imageLoader, imageMeasurements)
                                Spacer(modifier = Modifier.height(MarkdownBodyStyle.BlockSpacing))
                                NoteTagRow(tags)
                            }
                        } else {
                            MarkdownBlockItem(blocks, i, part, headingAccessory, imageLoader, imageMeasurements)
                        }
                    }
                }
            }
        }
    }
}

private val NoExtension: () -> Int = { 0 }

/** 本文の一覧の内側の余白。末尾の伸び [extension] は、組み直さずに測るときだけ読む。 */
private class BodyPadding(private val density: Density, private val side: Dp, private val endPx: Int, private val extension: () -> Int) : PaddingValues {
    override fun calculateLeftPadding(layoutDirection: LayoutDirection) = side
    override fun calculateTopPadding() = 0.dp
    override fun calculateRightPadding(layoutDirection: LayoutDirection) = side
    override fun calculateBottomPadding() = with(density) { (endPx + extension()).toDp() }
}

/**
 * 本文の一覧の1項目。[i] 番目のブロックを、型の部品の役 [part] で描く。
 * 箱に入るブロックは箱の切れ端の中に描く。縦の流しでは箱のブロックが続けて並ぶので、箱の終わりでなければ下のブロックの間を面で埋める。
 */
@Composable
private fun MarkdownBlockItem(
    blocks: List<MarkdownBlock>,
    i: Int,
    part: FormPart,
    headingAccessory: (@Composable (blockIndex: Int) -> Unit)?,
    imageLoader: NoteImageLoader?,
    imageMeasurements: NoteImageMeasurements?
) {
    val box = part.box
    if (box == null) {
        MarkdownBlockBody(blocks, i, part, headingAccessory, imageLoader, imageMeasurements)
    } else {
        FormBoxSlice(
            kind = box.kind,
            top = box.first,
            bottom = box.last,
            fillBelow = if (box.last) 0.dp else MarkdownBodyStyle.BlockSpacing
        ) {
            MarkdownBlockBody(blocks, i, part, headingAccessory, imageLoader, imageMeasurements)
        }
    }
}

@Composable
private fun MarkdownBlockBody(
    blocks: List<MarkdownBlock>,
    i: Int,
    part: FormPart,
    headingAccessory: (@Composable (blockIndex: Int) -> Unit)?,
    imageLoader: NoteImageLoader?,
    imageMeasurements: NoteImageMeasurements?
) {
    when (val block = blocks[i]) {
        is MarkdownBlock.Heading       -> {
            val boxKind = part.box?.kind
            val heading: @Composable () -> Unit = when {
                part.role == FormRole.BoxLabel && boxKind != null -> { { MarkdownHeadLabel(rememberInline(block.text), boxKind) } }
                part.role is FormRole.TitleNumber -> {
                    {
                        val text = rememberInline(block.text)
                        val accent = ReadingAccent
                        val role = part.role as FormRole.TitleNumber
                        MarkdownHeadingText(block.level, remember(text, role, accent) { numberedTitleText(text, role.prefixLength, accent, role.start) })
                    }
                }
                part.role == FormRole.LevelLabel -> {
                    { MarkdownHeadLabel(rememberInline(block.text), kind = null, topPadding = MarkdownBodyStyle.headingTopPadding(block.level)) }
                }
                part.role == FormRole.BoxHeading && boxKind != null -> { { MarkdownHeading(block, boxHead = boxKind) } }
                part.role == FormRole.OwnWordsHeading -> { { MarkdownHeadingText(block.level, rememberInline(block.text), ownWords = OwnWords.Shown) } }
                part.role is FormRole.HeadingNumber -> {
                    {
                        val text = rememberInline(block.text)
                        val role = part.role as FormRole.HeadingNumber
                        val accent = ReadingAccent
                        val faint = OnSurfaceSubtle
                        MarkdownHeadingText(
                            block.level,
                            remember(text, role, accent, faint) { headingNumberText(text, role, accent, faint) },
                            door = role.door
                        )
                    }
                }
                else -> { { MarkdownHeading(block) } }
            }
            if (headingAccessory == null) {
                heading()
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(modifier = Modifier.weight(1f)) { heading() }
                    // 脇の印は本文ではないので、選択のコピーに入れない（→ features/margin_quote.md §11）。
                    DisableSelection { headingAccessory(i) }
                }
            }
        }
        is MarkdownBlock.Paragraph     -> if (part.role == FormRole.LevelChip) {
            MarkdownLevelChip(rememberInline(block.text))
        } else {
            MarkdownParagraph(block.text, lead = isLeadParagraph(i, block, part))
        }
        is MarkdownBlock.Image         -> MarkdownImage(block, imageLoader, imageMeasurements)
        is MarkdownBlock.ListBlock     -> when (val role = part.role) {
            is FormRole.Glossary -> MarkdownGlossary(block.items, role)
            is FormRole.InfoRows -> MarkdownInfoRows(block.items, role)
            FormRole.PointCards -> MarkdownList(block.items, look = ListLook.Points)
            FormRole.RelatedChips -> MarkdownList(block.items, look = ListLook.Related)
            else -> MarkdownList(block.items)
        }
        is MarkdownBlock.CodeBlock     -> MarkdownCodeBlock(rememberCodeText(block), block.language)
        is MarkdownBlock.HorizontalRule -> MarkdownHorizontalRule()
        is MarkdownBlock.Blockquote    -> if (part.role == FormRole.IntroBand) MarkdownIntroBand(block.content) else MarkdownBlockquote(block.content)
        is MarkdownBlock.Table         -> MarkdownTable(block.headers, block.rows)
    }
}

// inlineMarkdown（AnnotatedString構築）は軽くないため、再コンポジションの
// たびに作り直さないようテキスト単位でメモ化する。
@Composable
private fun rememberInline(text: String): AnnotatedString {
    // 色はテーマ由来なので、非Composableな remember ブロックの外で読んでキーに含める。
    val colors = InlineMarkdownColors(
        strikethrough = OnSurfaceSubtle,
        codeBackground = InlineCodeWash,
        link = ReadingAccent
    )
    val linkTaps = LocalNoteLinkTaps.current
    return remember(text, colors, linkTaps) { inlineMarkdown(text, colors, linkTaps) }
}

/** [boxHead] があれば、その箱の頭の見出しとして描く（→ [MarkdownHeadingText]）。 */
@Composable
internal fun MarkdownHeading(block: MarkdownBlock.Heading, boxHead: FormBoxKind? = null) {
    MarkdownHeadingText(block.level, rememberInline(block.text), boxHead = boxHead)
}

/** 見出しの字の後ろの「自分の言葉」の札（→ features/note_typesetting.md §5.10）。[Hidden] は札の幅だけ空ける（見開きで、前のページから続く見出しの続き）。 */
internal enum class OwnWords { None, Shown, Hidden }

/**
 * 見出しの文字。見開きは割った切れ端（[text] の一部）をこれで描く。
 * 文字より上に積む高さ（上の余白・線・線の下の間）は、見開きの計測が [MarkdownBodyStyle.headingSpaceAbovePx] で同じだけ足す。
 * [boxHead] があれば箱の頭の見出しで、箱の上の余白が見出しの上の余白の代わりになるので、上の余白と線を付けず字を箱の色にする
 * （見開きの計測も上に何も足さない）。
 * [ownWords] が [OwnWords.None] でなければ、字の後ろに自分の言葉の札を置き、字は札と間を引いた幅で組む（見開きの計測も同じ幅で測る）。
 * [door] なら読書ノートの章の扉で、段に関わらず藍の短い線と線の段の上の余白を付ける（見開きの計測も同じ高さを足す）。
 */
@Composable
internal fun MarkdownHeadingText(
    level: Int,
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    boxHead: FormBoxKind? = null,
    ownWords: OwnWords = OwnWords.None,
    door: Boolean = false
) {
    if (boxHead != null) {
        Text(
            text = text,
            color = formBoxTone(boxHead).title,
            style = LocalTextStyle.current.merge(MarkdownBodyStyle.heading(level)),
            modifier = modifier
        )
        return
    }
    Column(modifier = modifier.padding(top = MarkdownBodyStyle.headingTopPadding(level, door))) {
        if (MarkdownBodyStyle.hasHeadingMark(level, door)) {
            // 線は飾りなので、読み上げと選択のコピーに入れない（Box は文字を持たない）。
            Box(
                modifier = Modifier
                    .size(MarkdownBodyStyle.HeadingMarkWidth, MarkdownBodyStyle.HeadingMarkHeight)
                    .background(ReadingAccent, RoundedCornerShape(1.dp))
            )
            Spacer(modifier = Modifier.height(MarkdownBodyStyle.HeadingMarkGap))
        }
        val style = LocalTextStyle.current.merge(MarkdownBodyStyle.heading(level))
        val color = if (level >= 5) OnSurfaceMuted else OnSurface
        if (ownWords == OwnWords.None) {
            Text(text = text, color = color, style = style)
        } else {
            Row {
                Text(text = text, color = color, style = style, modifier = Modifier.weight(1f, fill = false))
                Spacer(modifier = Modifier.width(MarkdownBodyStyle.OwnWordsChipGap))
                OwnWordsChip(lineHeight = style.lineHeight, visible = ownWords == OwnWords.Shown)
            }
        }
    }
}

/**
 * 自分の言葉の札。見出しの最初の行の高さの中ほどに置き、見出しの高さを変えない。**札はノートの字ではない**ので選べない。
 * 幅は見開きの計測（[ownWordsChipWidthPx]）と同じく、字の幅と左右の余白（片側ずつ画素へ丸める）。
 */
@Composable
private fun OwnWordsChip(lineHeight: TextUnit, visible: Boolean) {
    val line = with(LocalDensity.current) { lineHeight.toDp() }
    DisableSelection {
        Box(
            modifier = Modifier.height(line).then(if (visible) Modifier else Modifier.alpha(0f).clearAndSetSemantics { }),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = MarkdownBodyStyle.OWN_WORDS_LABEL,
                color = OnSurfaceMuted,
                style = LocalTextStyle.current.merge(MarkdownBodyStyle.OwnWordsChip),
                maxLines = 1,
                modifier = Modifier
                    .border(1.dp, ChatDivider, RoundedCornerShape(percent = 50))
                    .padding(
                        horizontal = MarkdownBodyStyle.OwnWordsChipPaddingHorizontal,
                        vertical = MarkdownBodyStyle.OwnWordsChipPaddingVertical
                    )
            )
        }
    }
}

/** 要点カードの番号の札の幅の画素（→ [MarkdownBodyStyle.pointBadgeWidthPx]）。描画と見開きの計測が同じ式で求める。 */
internal fun pointBadgeWidthPx(measurer: TextMeasurer, baseStyle: TextStyle, density: Density, itemCount: Int): Int {
    val widest = measurer.measure(
        AnnotatedString(itemCount.coerceAtLeast(1).toString()),
        baseStyle.merge(MarkdownBodyStyle.PointBadgeText),
        maxLines = 1,
        softWrap = false,
        density = density
    ).size.width
    return MarkdownBodyStyle.pointBadgeWidthPx(widest, density)
}

/** 自分の言葉の札の幅の画素（描く側の `OwnWordsChip` と同じ）。見開きの計測は見出しの字の幅からこれと間を引く。 */
internal fun ownWordsChipWidthPx(measurer: TextMeasurer, baseStyle: TextStyle, density: Density): Int {
    val label = measurer.measure(
        AnnotatedString(MarkdownBodyStyle.OWN_WORDS_LABEL),
        baseStyle.merge(MarkdownBodyStyle.OwnWordsChip),
        maxLines = 1,
        density = density
    ).size.width
    return label + with(density) { MarkdownBodyStyle.OwnWordsChipPaddingHorizontal.roundToPx() * 2 }
}

/**
 * 頭の小さな言葉。[kind] があればその箱の頭（目的の見出し。箱の色）、無ければレベルの見出し（控えめな色）。藍の線は付けない。
 * [topPadding] は上に空ける余白で、箱の頭では箱の上の余白が代わりになるので0。見開きの計測（`measureSpreadBlock`）も同じ書式と余白で測る。
 */
@Composable
internal fun MarkdownHeadLabel(text: AnnotatedString, kind: FormBoxKind?, topPadding: Dp = 0.dp) {
    Text(
        text = text,
        color = kind?.let { formBoxTone(it).title } ?: OnSurfaceMuted,
        style = LocalTextStyle.current.merge(MarkdownBodyStyle.HeadLabel),
        modifier = Modifier.padding(top = topPadding)
    )
}

/** レベルの札。淡い面に字の幅だけの札を置く。見開きの計測は字を札の左右の余白を引いた幅で測り、上下の余白を切れ端ごとに足す。 */
@Composable
internal fun MarkdownLevelChip(text: AnnotatedString) {
    Box(
        modifier = Modifier
            .background(ReadingChip, RoundedCornerShape(percent = 50))
            .padding(horizontal = MarkdownBodyStyle.LevelChipPaddingHorizontal, vertical = MarkdownBodyStyle.LevelChipPaddingVertical)
    ) {
        Text(text = text, color = OnSurface, style = LocalTextStyle.current.merge(MarkdownBodyStyle.LevelChip))
    }
}

/**
 * 型の部品の箱の切れ端（→ features/note_typesetting.md 判断19）。[top]・[bottom] なら箱の端で、角を丸めて上・下の余白を持つ。
 * [fillBelow] は切れ端の下へ面を伸ばす高さで、次の切れ端までのブロックの間を埋める（箱の終わりと見開きのページの最後の切れ端では 0）。
 * 左右の余白はどの切れ端も持つ。見開きの計測（`measureSpreadBlock`）は同じ値で幅と端の高さを測る。
 * 面は飾りなので、伸ばした分は並べ方の寸法に入らない（描くだけ）。
 */
@Composable
internal fun FormBoxSlice(kind: FormBoxKind, top: Boolean, bottom: Boolean, fillBelow: Dp, content: @Composable () -> Unit) {
    val color = formBoxTone(kind).surface
    val vertical = MarkdownBodyStyle.formBoxPaddingVertical(kind)
    val horizontal = MarkdownBodyStyle.formBoxPaddingHorizontal(kind)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .drawBehind {
                // 間はブロックの間（spacedBy は画素へ丸める）と同じ画素で埋め、継ぎ目に髪の毛ほどの隙間が出ないよう1画素重ねる。
                val below = if (fillBelow > 0.dp) fillBelow.roundToPx() + 1f else 0f
                val r = CornerRadius(MarkdownBodyStyle.FormBoxCorner.toPx())
                val path = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = 0f,
                            top = 0f,
                            right = size.width,
                            bottom = size.height + below,
                            topLeftCornerRadius = if (top) r else CornerRadius.Zero,
                            topRightCornerRadius = if (top) r else CornerRadius.Zero,
                            bottomRightCornerRadius = if (bottom) r else CornerRadius.Zero,
                            bottomLeftCornerRadius = if (bottom) r else CornerRadius.Zero
                        )
                    )
                }
                drawPath(path, color)
            }
            .padding(
                start = horizontal,
                end = horizontal,
                top = if (top) vertical else 0.dp,
                bottom = if (bottom) vertical else 0.dp
            )
    ) {
        content()
    }
}

/** 箱の種類の色。 */
@Composable
@ReadOnlyComposable
internal fun formBoxTone(kind: FormBoxKind): FormBoxTone = when (kind) {
    FormBoxKind.Purpose -> FormBoxes.purpose
    FormBoxKind.Caution -> FormBoxes.caution
    FormBoxKind.Info -> FormBoxes.info
}

@Composable
internal fun MarkdownHorizontalRule() {
    HorizontalDivider(
        color = ContentDivider,
        thickness = MarkdownBodyStyle.RuleThickness,
        modifier = Modifier.padding(vertical = MarkdownBodyStyle.RuleVerticalPadding)
    )
}

/**
 * 引用。コールアウトの頭と中のブロックを、縦線の内側か、種類ごとの面の内側に並べる（→ docs/dev/system/markdown_rendering.md §8・
 * features/note_typesetting.md §5.4）。中の並べ方は見開きの計測（`measureSpreadBlock`）と同じ寸法で組む。
 */
@Composable
internal fun MarkdownBlockquote(content: QuoteContent) {
    val face = calloutFaceOf(content.callout)
    QuoteOrFaceFrame(face) {
        content.callout?.let { MarkdownCalloutHeader(calloutLabelOf(it), rememberInline(it.title), showLabel = true, face = face) }
        content.blocks.forEach { MarkdownQuoteChild(it, pull = face == null) }
    }
}

/**
 * [face] があればコールアウトの面で、無ければ引用符の字下げで囲む。見開きは割った切れ端をこれで囲み、
 * 引用符は最初の切れ端だけに描く（[showMark]）。
 */
@Composable
internal fun QuoteOrFaceFrame(face: CalloutFace?, showMark: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    if (face == null) QuoteFrame(showMark, content) else CalloutFaceFrame(face, content)
}

/**
 * コールアウトの面。紙に薄い面を敷き、枠線は付けない（大きい面に輪郭を足さない → ui_design_principles §3）。
 * 内側の幅と上下の余白は、見開きの計測（[quoteInnerWidthPx]・`measureSpreadBlock`）が同じ値で引く。
 */
@Composable
internal fun CalloutFaceFrame(face: CalloutFace, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(calloutFaceTone(face).surface, RoundedCornerShape(MarkdownBodyStyle.CalloutCorner))
            .padding(horizontal = MarkdownBodyStyle.CalloutPaddingHorizontal, vertical = MarkdownBodyStyle.CalloutPaddingVertical),
        verticalArrangement = Arrangement.spacedBy(MarkdownBodyStyle.BlockSpacing),
        content = content
    )
}

/** 面の種類の色。 */
@Composable
@ReadOnlyComposable
internal fun calloutFaceTone(face: CalloutFace): CalloutFaceTone = with(CalloutFaces) {
    when (face) {
        CalloutFace.Summary -> summary
        CalloutFace.Question -> question
        CalloutFace.Example -> example
        CalloutFace.Caution -> caution
    }
}

/**
 * 面を敷かない引用。頭に藍の大きな引用符を置き、中身を字下げする（→ features/note_typesetting.md §5.4）。
 * **引用符は字下げの中に描くだけで、並べ方の寸法に入らない**（見開きの計測は字下げと上下の余白だけを足す）。
 * 引用符は本文ではないので、選択のコピーと読み上げに入れない（描いているだけで、文字として置いていない）。
 */
@Composable
internal fun QuoteFrame(showMark: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val measurer = rememberTextMeasurer()
    val markStyle = LocalTextStyle.current.merge(MarkdownBodyStyle.QuoteMarkText)
    val mark = remember(markStyle) { measurer.measure("\u201C", markStyle) }
    val markColor = ReadingAccent
    Column(
        modifier = Modifier
            .padding(vertical = MarkdownBodyStyle.QuoteVerticalPadding)
            .drawBehind { if (showMark) drawText(mark, color = markColor) }
            .padding(start = MarkdownBodyStyle.QuoteIndent),
        verticalArrangement = Arrangement.spacedBy(MarkdownBodyStyle.BlockSpacing),
        content = content
    )
}

/**
 * 紹介文の帯（→ features/note_typesetting.md §5.10）。コールアウトの題を大きな太字、中身を引用の書式で、深い藍の上に白の字で組む。
 * 頭の言葉（「引用」）は出さない。中身は段落と箇条だけ（→ `placeIntroBand`）。見開きの計測（`measureIntroBand`）は同じ並べ方で測る。
 */
@Composable
internal fun MarkdownIntroBand(content: QuoteContent) {
    val ink = OnIntroBand
    IntroBandFrame {
        content.callout?.title?.takeIf { it.isNotBlank() }?.let { IntroBandTitleText(rememberInline(it)) }
        content.blocks.forEach { block ->
            when (block) {
                is MarkdownBlock.Paragraph -> MarkdownQuoteLines(block.text.lines().map { rememberInline(it) }, pull = false, ink = ink)
                is MarkdownBlock.ListBlock -> MarkdownList(block.items, quoted = true, ink = ink)
                else -> Unit
            }
        }
    }
}

/** 紹介文の帯の面。見開きは割った切れ端をこれで囲む（ページの境目では各片をそれぞれ帯で描く）。 */
@Composable
internal fun IntroBandFrame(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(IntroBand, RoundedCornerShape(MarkdownBodyStyle.IntroBandCorner))
            .padding(horizontal = MarkdownBodyStyle.IntroBandPaddingHorizontal, vertical = MarkdownBodyStyle.IntroBandPaddingVertical),
        verticalArrangement = Arrangement.spacedBy(MarkdownBodyStyle.BlockSpacing),
        content = content
    )
}

/** 紹介文の帯の題。 */
@Composable
internal fun IntroBandTitleText(text: AnnotatedString) {
    Text(text = text, color = OnIntroBand, style = LocalTextStyle.current.merge(MarkdownBodyStyle.IntroBandTitle))
}

/** 引用の中の1ブロック。段落は行ごとに、リストは引用の文字で描く。[pull] なら面を敷かない引用の行の書式で描く。 */
@Composable
private fun MarkdownQuoteChild(block: MarkdownBlock, pull: Boolean) {
    when (block) {
        is MarkdownBlock.Paragraph      -> MarkdownQuoteLines(block.text.lines().map { rememberInline(it) }, pull)
        is MarkdownBlock.ListBlock      -> MarkdownList(block.items, quoted = true)
        is MarkdownBlock.Blockquote     -> MarkdownBlockquote(block.content)
        is MarkdownBlock.Heading        -> MarkdownHeading(block)
        is MarkdownBlock.Table          -> MarkdownTable(block.headers, block.rows)
        is MarkdownBlock.CodeBlock      -> MarkdownCodeBlock(rememberCodeText(block), block.language)
        MarkdownBlock.HorizontalRule    -> MarkdownHorizontalRule()
        // 中身の解析が画像を段落へ替えているので届かない。届いても原文の文字で出す。
        is MarkdownBlock.Image          -> MarkdownQuoteLines(listOf(rememberInline(block.sourceText())), pull)
    }
}

/**
 * 引用の中の行。**1行ずつ別の文字として描く**（照らし直しの文字は行の間に何も挟まない → `MemoPassages`）。見開きは割った切れ端の行をこれで描く。
 * [ink] があれば字をその色で描く（紹介文の帯）。
 */
@Composable
internal fun MarkdownQuoteLines(lines: List<AnnotatedString>, pull: Boolean, ink: Color? = null) {
    val style = LocalTextStyle.current.merge(quoteLineStyle(pull))
    val color = ink ?: if (pull) OnSurface else OnSurfaceSubtle
    Column {
        lines.forEach { line -> Text(text = line, color = color, style = style) }
    }
}

/** 引用の中の行の書式。面を敷かない引用は [MarkdownBodyStyle.PullQuote]、コールアウトの中身は [MarkdownBodyStyle.Quote]。見開きの計測も同じものを読む。 */
internal fun quoteLineStyle(pull: Boolean): TextStyle = if (pull) MarkdownBodyStyle.PullQuote else MarkdownBodyStyle.Quote

/**
 * コールアウトの頭。種類の記号と言葉の後に題を続け、言葉と題の基線を揃える。**記号と言葉は選べない**（ノートに無い文字 → [CalloutLabel]）。
 * 言葉が長ければ題を次の行へ送る（→ [calloutTitleBelow]）。題はいつも正の幅を持つ。
 * [showLabel] が false なら見開きで前のページから続く題の続きで、同じ行なら言葉の幅だけ空け、次の行へ送った形なら言葉を置かない。
 * 見開きの計測（`measureCalloutHeader`）はこの並べ方と同じ寸法で測る。
 */
@Composable
internal fun MarkdownCalloutHeader(label: CalloutLabel, title: AnnotatedString, showLabel: Boolean, face: CalloutFace?) {
    val gap = MarkdownBodyStyle.CalloutLabelGap
    // 面を持つ種類は、記号の代わりに線画を言葉と同じ色で置く。言葉の幅は線画の置き場所込みで測る（→ calloutLabelWidthPx）。
    val labelColor = face?.let { calloutFaceTone(it).title } ?: OnSurfaceSubtle
    val inlineContent = if (face == null) {
        emptyMap()
    } else {
        val placeholder = calloutLabelPlaceholders(label, face).single().item
        mapOf(CALLOUT_ICON_ID to InlineTextContent(placeholder) { CalloutIcon(face, labelColor) })
    }
    Layout(
        content = {
            DisableSelection {
                Text(
                    text = calloutLabelText(label, face),
                    color = labelColor,
                    inlineContent = inlineContent,
                    style = LocalTextStyle.current.merge(MarkdownBodyStyle.CalloutLabelText),
                    modifier = if (showLabel) Modifier.clearAndSetSemantics { contentDescription = label.text } else Modifier.alpha(0f).clearAndSetSemantics { }
                )
            }
            if (title.isNotEmpty()) {
                Text(text = title, color = OnSurface, style = LocalTextStyle.current.merge(MarkdownBodyStyle.CalloutTitleText))
            }
        }
    ) { measurables, constraints ->
        val labelMeasurable = measurables[0]
        val titleMeasurable = measurables.getOrNull(1)
        val rowWidth = if (constraints.hasBoundedWidth) constraints.maxWidth else Constraints.Infinity
        if (titleMeasurable == null) {
            val labelPlaceable = labelMeasurable.measure(Constraints(maxWidth = rowWidth))
            return@Layout layout(labelPlaceable.width, labelPlaceable.height) { labelPlaceable.place(0, 0) }
        }
        val below = constraints.hasBoundedWidth &&
            calloutTitleBelow(labelMeasurable.maxIntrinsicWidth(Constraints.Infinity).toFloat(), rowWidth.toFloat())
        if (below) {
            val labelPlaceable = if (showLabel) labelMeasurable.measure(Constraints(maxWidth = rowWidth)) else null
            val titlePlaceable = titleMeasurable.measure(Constraints(maxWidth = rowWidth))
            val labelHeight = labelPlaceable?.height ?: 0
            layout(rowWidth, labelHeight + titlePlaceable.height) {
                labelPlaceable?.place(0, 0)
                titlePlaceable.place(0, labelHeight)
            }
        } else {
            val labelPlaceable = labelMeasurable.measure(Constraints(maxWidth = rowWidth))
            val gapPx = gap.roundToPx()
            val titleWidth = if (constraints.hasBoundedWidth) (rowWidth - labelPlaceable.width - gapPx).coerceAtLeast(1) else Constraints.Infinity
            val titlePlaceable = titleMeasurable.measure(Constraints(maxWidth = titleWidth))
            val top = maxOf(labelPlaceable[FirstBaseline], titlePlaceable[FirstBaseline])
            val labelY = top - labelPlaceable[FirstBaseline]
            val titleY = top - titlePlaceable[FirstBaseline]
            val width = if (constraints.hasBoundedWidth) rowWidth else labelPlaceable.width + gapPx + titlePlaceable.width
            layout(width, maxOf(labelY + labelPlaceable.height, titleY + titlePlaceable.height)) {
                labelPlaceable.place(0, labelY)
                titlePlaceable.place(labelPlaceable.width + gapPx, titleY)
            }
        }
    }
}

@Composable
internal fun MarkdownTable(headers: List<String>, rows: List<List<String>>) {
    val headerTexts = headers.map { rememberInline(it.trim()) }
    val rowTexts = MarkdownBlock.Table(headers, rows).renderedRows().map { row -> row.map { rememberInline(it.trim()) } }
    MarkdownTableView(listOf(headerTexts), rowTexts)
}

/**
 * 表。[headers] は見出しの書式で描く行で、ふつうは1行。見開きでは割れた見出しの行の切れ端が並び、
 * 見出しの行より後ろだけを出す切れ端では空になる。[rows] はセルの文字で、列の数は全行でそろっている前提。
 */
@Composable
internal fun MarkdownTableView(headers: List<List<AnnotatedString>>, rows: List<List<AnnotatedString>>) {
    val borderColor = ChatDivider
    val headerStyle = LocalTextStyle.current.merge(MarkdownBodyStyle.TableHeader)
    val cellStyle = LocalTextStyle.current.merge(MarkdownBodyStyle.TableCell)
    val cellPadding = Modifier.padding(
        horizontal = MarkdownBodyStyle.TableCellPaddingHorizontal,
        vertical = MarkdownBodyStyle.TableCellPaddingVertical
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MarkdownBodyStyle.TableCorner))
            .border(1.dp, borderColor, RoundedCornerShape(MarkdownBodyStyle.TableCorner))
    ) {
        headers.forEach { header ->
            val columnStarts = rememberColumnStarts(header.size)
            Row(modifier = Modifier.background(ReadingChip).columnLines(columnStarts, borderColor)) {
                header.forEachIndexed { column, text ->
                    Text(
                        text = text,
                        color = OnSurfaceMuted,
                        style = headerStyle,
                        modifier = Modifier.weight(1f).columnStart(columnStarts[column]).then(cellPadding)
                    )
                }
            }
            HorizontalDivider(color = borderColor, thickness = 1.dp)
        }
        rows.forEach { row ->
            val columnStarts = rememberColumnStarts(row.size)
            Row(modifier = Modifier.columnLines(columnStarts, borderColor)) {
                row.forEachIndexed { column, text ->
                    Text(
                        text = text,
                        color = OnSurface,
                        style = cellStyle,
                        modifier = Modifier.weight(1f).columnStart(columnStarts[column]).then(cellPadding)
                    )
                }
            }
            HorizontalDivider(color = borderColor, thickness = 0.5.dp)
        }
    }
}

/**
 * 表の列の境目の縦線。**セルではなく行に引く** — セルに枠を付けると、行の間の線と重なって太くなり、短いセルでは線が途中で切れる。
 * 描くだけで場所を取らないので、見開きの計測（SpreadBlocks）の高さは変わらない。
 *
 * **位置は置かれたセルから受け取る**（[columnStart]）。`Row` は割り切れない余りを端のセルから1画素ずつ配るので、
 * 幅の割り算で求めると、列が多いほど線がセルの中へ入る。
 */
private fun Modifier.columnLines(starts: List<MutableFloatState>, color: Color): Modifier = drawBehind {
    val stroke = 1.dp.roundToPx().toFloat()
    // 左端のセルの左は外枠なので引かない。並びの先頭が左端とは限らない（右から左に並ぶ設定では右端に来る）。
    starts.map { it.floatValue }.sorted().drop(1).forEach { start ->
        drawRect(color, topLeft = Offset(start, 0f), size = Size(stroke, size.height))
    }
}

/** 表の1行の、セルの左端。置いたときに [columnStart] が書き、同じフレームで [columnLines] が読む。 */
@Composable
private fun rememberColumnStarts(columns: Int): List<MutableFloatState> =
    remember(columns) { List(columns) { mutableFloatStateOf(0f) } }

private fun Modifier.columnStart(start: MutableFloatState): Modifier =
    onPlaced { start.floatValue = it.positionInParent().x }

/** [lead] ならリード文の書式で組む（→ [isLeadParagraph]）。 */
@Composable
internal fun MarkdownParagraph(text: String, lead: Boolean = false) {
    MarkdownParagraphText(rememberInline(text), lead)
}

/** 段落の文字。見開きは割った切れ端（[text] の一部）をこれで描く。 */
@Composable
internal fun MarkdownParagraphText(text: AnnotatedString, lead: Boolean = false) {
    Text(
        text = text,
        color = OnSurface,
        style = LocalTextStyle.current.merge(if (lead) MarkdownBodyStyle.Lead else MarkdownBodyStyle.Paragraph)
    )
}

/** [quoted] なら引用の中のリストで、文字を引用の書式と色で描く。[look] は型の部品の組み方で、字の書式を変えないもの。 */
@Composable
internal fun MarkdownList(items: List<ListItem>, quoted: Boolean = false, look: ListLook = ListLook.Plain, ink: Color? = null) {
    MarkdownListRows(items.mapIndexed { i, item -> MarkdownListRow(item, rememberInline(item.text), showMarker = true, ordinal = i) }, quoted, look, ink)
}

/** 用語集（→ [glossaryText]）。項目ごとに語の行と説明の行を組み、点は付けない。 */
@Composable
internal fun MarkdownGlossary(items: List<ListItem>, role: FormRole.Glossary) {
    val accent = ReadingAccent
    MarkdownListRows(
        items.mapIndexed { i, item ->
            val text = rememberInline(item.text)
            val split = role.splits[i]
            MarkdownListRow(item, remember(text, split, accent) { glossaryText(text, split, accent) }, showMarker = true)
        },
        look = ListLook.Glossary
    )
}

/** 情報カードの行（→ [infoRowText]）。項目ごとに1行で、行の間に罫を引き、点は付けない。 */
@Composable
internal fun MarkdownInfoRows(items: List<ListItem>, role: FormRole.InfoRows) {
    val colors = InfoRowColors(FormBoxes.info.title, FormBoxes.status.title, FormBoxes.status.surface)
    MarkdownListRows(
        items.mapIndexed { i, item ->
            val text = rememberInline(item.text)
            val split = role.splits[i]
            MarkdownListRow(item, remember(text, split, colors) { infoRowText(text, split, colors) }, showMarker = true)
        },
        look = ListLook.Info
    )
}

/**
 * 箇条の組み方（→ features/note_typesetting.md §5.10）。[Plain] のほかは型の部品で、点を置かない。
 * 見開きの計測（`measureSpreadBlock`）は、組み方ごとに描画と同じ書式と項目の間で測る。
 */
internal enum class ListLook {
    Plain,

    /** 用語集。項目の間は [MarkdownBodyStyle.GlossaryItemSpacing]。 */
    Glossary,

    /** 情報カードの行。項目の間は間・罫・間（[MarkdownBodyStyle.InfoRowGap]・[MarkdownBodyStyle.InfoRowRule]）。 */
    Info,

    /** 要点カード。項目の間は [MarkdownBodyStyle.PointCardSpacing]。 */
    Points,

    /** 関連の札。項目の間は [MarkdownBodyStyle.RelatedChipSpacing]。 */
    Related
}

/**
 * リストの1項目の描き方。[showMarker] が false なら記号の幅だけ空ける（見開きで、前のページから続く項目の続き）。
 * [ordinal] は箇条の中の何番目の項目か（0起点）で、要点カードの番号に使う。見開きの切れ端でも箇条の中の番号のまま渡す。
 */
internal data class MarkdownListRow(val item: ListItem, val text: AnnotatedString, val showMarker: Boolean, val ordinal: Int = 0)

/** [look] が型の部品なら、記号を置かずその組み方で並べる（→ [ListLook]。見開きの計測も同じ）。[ink] があれば字と点をその色で描く（紹介文の帯）。 */
@Composable
internal fun MarkdownListRows(
    rows: List<MarkdownListRow>,
    quoted: Boolean = false,
    look: ListLook = ListLook.Plain,
    ink: Color? = null,
    // 箇条の項目の数。要点カードの札の幅を決める。見開きの切れ端では、切れ端の行ではなく箇条全体の数を渡す。
    itemCount: Int = rows.size
) {
    val style = LocalTextStyle.current.merge(listTextStyle(quoted))
    val textColor = ink ?: if (quoted) OnSurfaceSubtle else OnSurface
    when (look) {
        ListLook.Plain -> Unit
        ListLook.Glossary -> {
            Column(verticalArrangement = Arrangement.spacedBy(MarkdownBodyStyle.GlossaryItemSpacing)) {
                rows.forEach { row -> Text(text = row.text, color = textColor, style = style) }
            }
            return
        }
        ListLook.Info -> {
            val infoStyle = LocalTextStyle.current.merge(MarkdownBodyStyle.InfoRow)
            val rule = ChatDivider
            Column {
                rows.forEachIndexed { i, row ->
                    if (i > 0) {
                        Spacer(modifier = Modifier.height(MarkdownBodyStyle.InfoRowGap))
                        HorizontalDivider(thickness = MarkdownBodyStyle.InfoRowRule, color = rule)
                        Spacer(modifier = Modifier.height(MarkdownBodyStyle.InfoRowGap))
                    }
                    Text(text = row.text, color = OnSurface, style = infoStyle)
                }
            }
            return
        }
        ListLook.Points -> {
            PointCards(rows, style, itemCount)
            return
        }
        ListLook.Related -> {
            RelatedChips(rows)
            return
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(MarkdownBodyStyle.ListItemSpacing)) {
        rows.forEach { row ->
            val item = row.item
            val checked = item.checked
            Row(
                modifier = Modifier.padding(start = MarkdownBodyStyle.ListIndentPerDepth * item.depth),
                verticalAlignment = if (checked == null) Alignment.Top else Alignment.CenterVertically
            ) {
                val markerAlpha = if (row.showMarker) Modifier else Modifier.alpha(0f)
                if (checked == null) {
                    val marker: @Composable () -> Unit = {
                        if (item.marker is ListMarker.Ordered) {
                            OrderedBadge(listMarkerText(item), itemStyle = style, modifier = markerAlpha)
                        } else {
                            Text(
                                text = listMarkerText(item),
                                // 箇条の点は読む面のアクセント。引用の中は引用の色のまま。
                                color = if (!quoted) ReadingAccent else textColor,
                                style = style,
                                modifier = markerAlpha
                            )
                        }
                    }
                    // 前のページから続く項目の見えない記号は、選択のコピーに入れない（照らし直しの文字と揃える → features/margin_quote.md §11）。
                    if (row.showMarker) marker() else DisableSelection(marker)
                } else {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = null,
                        // 紙の上の色は、選んだアクセントに付いて動かさない。
                        colors = CheckboxDefaults.colors(
                            checkedColor = ReadingAccent,
                            uncheckedColor = OnSurfaceMuted,
                            checkmarkColor = OnPointBadge
                        ),
                        modifier = markerAlpha
                            .width(MarkdownBodyStyle.CheckboxSize)
                            .height(MarkdownBodyStyle.CheckboxSize)
                    )
                }
                Spacer(modifier = Modifier.width(MarkdownBodyStyle.ListMarkerGap))
                Text(
                    text = row.text,
                    // 中のコードは字の背景を持ち、選ぶとその上に選択の色も重なる。これより薄い字はそこで読めなくなる。
                    color = if (checked == true) OnSurfaceSubtle else textColor,
                    style = style,
                    textDecoration = if (checked == true) TextDecoration.LineThrough else TextDecoration.None,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

/**
 * 要点カード（→ features/note_typesetting.md §5.10）。項目ごとに藍の淡い面を敷き、頭に番号の札を置く。
 * **カードは上下の余白を持たない**（→ 同 判断23）。面は項目の字の行の高さで描き、札は最初の行の中ほどに置く。
 * **番号は描くだけで、ノートの字ではない**（書き手は点の箇条で書いた）。選択のコピーと読み上げに入れない。
 */
@Composable
private fun PointCards(rows: List<MarkdownListRow>, style: TextStyle, itemCount: Int) {
    val surface = PointCard
    val badge = ReadingAccent
    val badgeStyle = badgeTextStyle(MarkdownBodyStyle.PointBadgeText, style)
    val measurer = rememberTextMeasurer()
    val baseStyle = LocalTextStyle.current
    val density = LocalDensity.current
    val badgeWidth = remember(itemCount, baseStyle, density) {
        with(density) { pointBadgeWidthPx(measurer, baseStyle, density, itemCount).toDp() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(MarkdownBodyStyle.PointCardSpacing)) {
        rows.forEach { row ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(surface, RoundedCornerShape(MarkdownBodyStyle.PointCardCorner))
                    .padding(horizontal = MarkdownBodyStyle.PointCardPaddingHorizontal)
            ) {
                DisableSelection {
                    Box(
                        modifier = Modifier
                            .width(badgeWidth)
                            .clearAndSetSemantics { }
                            .then(if (row.showMarker) Modifier else Modifier.alpha(0f))
                            .drawBehind {
                                val side = MarkdownBodyStyle.PointBadgeSize.toPx().coerceAtMost(size.height)
                                drawRoundRect(
                                    color = badge,
                                    topLeft = Offset(0f, (size.height - side) / 2),
                                    size = Size(size.width, side),
                                    cornerRadius = CornerRadius(MarkdownBodyStyle.PointBadgeCorner.toPx())
                                )
                            },
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Text(text = (row.ordinal + 1).toString(), color = OnPointBadge, style = badgeStyle, maxLines = 1, softWrap = false)
                    }
                }
                Spacer(modifier = Modifier.width(MarkdownBodyStyle.PointBadgeGap))
                Text(text = row.text, color = OnSurface, style = style, modifier = Modifier.weight(1f))
            }
        }
    }
}

/**
 * 関連の札（→ features/note_typesetting.md §5.10）。項目ごとに字の幅だけの丸い札にし、1つずつ行を改める。
 * 札は上下の余白を持たず、高さは字の行の高さ（→ 同 判断23）。リンクは字の中の藍のまま押せる。
 */
@Composable
private fun RelatedChips(rows: List<MarkdownListRow>) {
    val chip = ReadingChip
    val style = LocalTextStyle.current.merge(MarkdownBodyStyle.RelatedChip)
    Column(verticalArrangement = Arrangement.spacedBy(MarkdownBodyStyle.RelatedChipSpacing)) {
        rows.forEach { row ->
            Box(
                modifier = Modifier
                    .background(chip, RoundedCornerShape(MarkdownBodyStyle.RelatedChipCorner))
                    .padding(horizontal = MarkdownBodyStyle.RelatedChipPaddingHorizontal)
            ) {
                Text(text = row.text, color = OnSurface, style = style)
            }
        }
    }
}

/**
 * 番号付きの箇条の番号の札。番号は原文の表記をそのまま出す（自動採番すると `1. 1. 1.` と書かれたノートで原文と食い違う）。
 * 札は項目の字 [itemStyle] の行の高さの中で上下の中ほどに置き、行の高さを変えない（→ [badgeTextStyle]）。幅は見開きの計測（`orderedBadgeWidthPx`）と同じ式で決まる。
 * **番号の字の部品は、項目の字と同じ高さ（行の頭）から置く。** 選択は字の部品を上から順に並べてつなぐので、
 * 字を行の中ほどへ下げて置くと、選んだ文字で番号が項目の後ろに回り、照らし直しの文字（番号が先）と一致しない。
 * 中ほどに見せるのは、行の高さの中で字を中央に寄せる書式（[LineHeightStyle]）と、中ほどに描く札の面でする。
 */
@Composable
private fun OrderedBadge(text: String, itemStyle: TextStyle, modifier: Modifier = Modifier) {
    val badge = ReadingBadge
    val style = badgeTextStyle(MarkdownBodyStyle.OrderedBadgeText, itemStyle)
    Box(
        modifier = modifier
            .defaultMinSize(minWidth = MarkdownBodyStyle.OrderedBadgeMinSize)
            .drawBehind {
                val height = MarkdownBodyStyle.OrderedBadgeMinSize.toPx().coerceAtMost(size.height)
                drawRoundRect(
                    color = badge,
                    topLeft = Offset(0f, (size.height - height) / 2),
                    size = Size(size.width, height),
                    cornerRadius = CornerRadius(MarkdownBodyStyle.OrderedBadgeCorner.toPx())
                )
            }
            .padding(horizontal = MarkdownBodyStyle.OrderedBadgePaddingHorizontal),
        contentAlignment = Alignment.TopCenter
    ) {
        Text(text = text, color = ReadingAccent, style = style)
    }
}

/**
 * 番号の札の字の書式。行の高さを、項目の字 [itemStyle] の1行と同じ画素にそろえる。
 * **`itemStyle.lineHeight` をそのまま渡さない** — 文字を拡大すると小さい字ほど倍率が大きく、行の高さは字に付いて伸びるので、
 * 札の行が項目の行より高くなり、1行の項目が続くページの下端が見開きの計測からはみ出す。
 * [itemStyle] が行の上下を切り詰めない（`Trim.None`）ことを前提にする。切り詰めると、インラインコードだけの項目の行が、ここで測る本文の字の行より低くなる。
 */
@Composable
private fun badgeTextStyle(badge: TextStyle, itemStyle: TextStyle): TextStyle {
    val base = LocalTextStyle.current.merge(badge)
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    return remember(base, itemStyle, density) {
        val linePx = measurer.measure(AnnotatedString("1"), itemStyle, density = density).size.height
        // 行の高さは画素へ切り上げられる。割って掛け直した端数で1画素高くならないよう、少しだけ低く渡す。
        val lineHeight = ((linePx - 0.01f) / with(density) { badge.fontSize.toPx() }).em
        base.merge(TextStyle(lineHeight = lineHeight, lineHeightStyle = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.None)))
    }
}

/** リストの文字の書式。引用の中は引用の書式で、見開きの計測も同じものを読む。 */
internal fun listTextStyle(quoted: Boolean): TextStyle = if (quoted) MarkdownBodyStyle.Quote else MarkdownBodyStyle.Paragraph

/**
 * コードの枠（暗い窓）。[language] があれば頭の行の右に札を出す（→ features/note_typesetting.md §5.4）。
 * 見開きで割れた切れ端もこれで描き、どの切れ端にも札を出す — 見開きの計測は切れ端ごとに同じ頭の高さを足す。
 * 札は本文ではないので、選択のコピーに入れない。
 */
@Composable
internal fun MarkdownCodeBlock(text: AnnotatedString, language: String?) {
    Surface(
        color = CodeWindow,
        shape = RoundedCornerShape(MarkdownBodyStyle.CodeWindowCorner),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = MarkdownBodyStyle.CodePaddingHorizontal,
                vertical = MarkdownBodyStyle.CodePaddingVertical
            )
        ) {
            if (language != null) {
                DisableSelection {
                    Text(
                        text = language,
                        color = CodeWindowLabel,
                        style = LocalTextStyle.current.merge(MarkdownBodyStyle.CodeLabel),
                        textAlign = TextAlign.End,
                        maxLines = 1,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Spacer(modifier = Modifier.height(MarkdownBodyStyle.CodeHeaderGap))
                HorizontalDivider(thickness = MarkdownBodyStyle.CodeHeaderRule, color = CodeWindowRule)
                Spacer(modifier = Modifier.height(MarkdownBodyStyle.CodeHeaderGap))
            }
            val selection = TextSelectionColors(handleColor = LocalTextSelectionColors.current.handleColor, backgroundColor = CodeWindowSelection)
            CompositionLocalProvider(LocalTextSelectionColors provides selection) {
                Text(text = text, color = OnCodeWindow, style = LocalTextStyle.current.merge(MarkdownBodyStyle.Code))
            }
        }
    }
}

/** コードの枠に描く文字（→ [codeAnnotatedString]）。 */
@Composable
private fun rememberCodeText(block: MarkdownBlock.CodeBlock): AnnotatedString =
    remember(block) { codeAnnotatedString(block) }

/**
 * コードの枠に描く文字。末尾の空行は描かず、色分けの切れ目（[MarkdownBlock.CodeBlock.tokens]）に色を付ける。
 * **縦の流しと見開きの計測・描画が同じ文字を使う**（色は字の幅を変えないので、計測には影響しない）。
 */
internal fun codeAnnotatedString(block: MarkdownBlock.CodeBlock): AnnotatedString {
    val text = block.code.trimEnd()
    return buildAnnotatedString {
        append(text)
        block.tokens.forEach { token ->
            val end = minOf(token.end, text.length)
            if (token.start < end) addStyle(SpanStyle(color = codeTokenColor(token.kind)), token.start, end)
        }
    }
}

private fun codeTokenColor(kind: CodeTokenKind): Color = when (kind) {
    CodeTokenKind.Keyword -> CodeKeyword
    CodeTokenKind.StringLiteral -> CodeString
    CodeTokenKind.Comment -> CodeComment
    CodeTokenKind.Number -> CodeNumber
}

/**
 * 選択の容器の見えている上端と、本文の一覧の上端（どちらも窓の座標）。選択メニューが渡す範囲の矩形と同じ座標で、
 * 一覧の見えている項目の位置を窓の座標へ直すのに使う（→ [quoteSourceAt]）。
 */
private class QuoteGeometry {
    var visibleTop = 0f
    var listTop = 0f
}
