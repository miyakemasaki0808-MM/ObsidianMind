package com.example.newproject.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.domain.FormBoxKind
import com.example.newproject.domain.FormPart
import com.example.newproject.domain.FormRole
import com.example.newproject.domain.markdown.buildNoteSectionModel
import com.example.newproject.ui.markdown.InfoRowColors
import com.example.newproject.ui.markdown.InlineMarkdownColors
import com.example.newproject.ui.markdown.MarkdownBodyStyle
import com.example.newproject.ui.markdown.MeasuredSpreadBlock
import com.example.newproject.ui.markdown.SpreadBlockRender
import com.example.newproject.ui.markdown.SpreadMeasureInputs
import com.example.newproject.ui.markdown.SpreadPageSlice
import com.example.newproject.ui.markdown.isLeadParagraph
import com.example.newproject.ui.markdown.measureSpreadBlock
import com.example.newproject.ui.screen.SpreadPage
import com.example.newproject.ui.screen.paginateSpread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 技術書の部品（箱・用語集）の見開きの計測が、描画と合うこと（→ docs/dev/features/note_typesetting.md §5.10・判断19）。
 * 密度 2.75 では箱の上下の余白14dpが38.5px、左右の余白16dpが44pxになる。リード文の1行がちょうど入る幅の境い目を作り、
 * ページごとの描いた高さが計測した切れ端の高さの合計と合うかを見る（1行ぶんの違いは数十画素なので、3画素までは許す）。
 * 1つのテストで `setContent` は1回しか呼べないので、場合ごとにテストを分ける。
 */
@RunWith(AndroidJUnit4::class)
class FormPartsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val density = 2.75f
    private val lead = "番号も一緒に受け取る"
    private val note = "## 🎯 目的\n$lead$lead\n\n$lead\n\n## 🧪 構文\n本文"

    @Test
    fun リード文の1行がちょうど入る幅より1画素狭いと_計測も描画も折り返す() {
        assertPagesMatch(note, FormBoxKind.Purpose, shift = -1, pageHeightDp = 2000)
    }

    @Test
    fun リード文の1行がちょうど入る幅では_計測も描画も1行にする() {
        assertPagesMatch(note, FormBoxKind.Purpose, shift = 0, pageHeightDp = 2000)
    }

    /** 箱がページをまたぐと、前のページの最後の切れ端は閉じず、次のページの頭の切れ端は余白を持たない。それでも高さが合う。 */
    @Test
    fun 箱がページをまたいでも_ページごとの計測と描画が合う() {
        val pages = assertPagesMatch(note, FormBoxKind.Purpose, shift = -1, pageHeightDp = 90)
        assertTrue("箱が1ページに収まった: $pages", pages.count { page -> page.slices.any { it.blockIndex <= 2 } } > 1)
    }

    /** 注意点の箱は頭の見出しを段の大きさで組み、上の余白と線を持たない。中の箇条とコードが割れても高さが合う。 */
    @Test
    fun 注意点の箱がページをまたいでも_ページごとの計測と描画が合う() {
        val caution = "## ⚠️ 注意点\n- $lead$lead$lead\n- $lead\n\n```python\nfor i, name in enumerate(items):\n    print(i, name)\n```\n\n[[目次|目次へ戻る]]"
        val pages = assertPagesMatch(caution, FormBoxKind.Caution, shift = -1, pageHeightDp = 110)
        assertTrue("箱が1ページに収まった: $pages", pages.count { page -> page.slices.any { it.blockIndex <= 2 } } > 1)
    }

    /** 注意点の箱がページより高い表の行で終わる。行を割った切れ端のうち、最後の切れ端だけが箱の下の余白を持つ。 */
    @Test
    fun 注意点の箱の末尾の高い表の行を割っても_ページごとの計測と描画が合う() {
        val long = List(10) { lead }.joinToString("")
        val caution = "```python\nprint(1)\n```\n\n## 注意点\n| 手法 | 気をつけること |\n|---|---|\n| remember | $long |"
        val pages = assertPagesMatch(caution, FormBoxKind.Caution, shift = 0, pageHeightDp = 160)
        assertTrue("表の行が1ページに収まった: $pages", pages.count { page -> page.slices.any { it.blockIndex == 2 } } > 1)
    }

    /**
     * 行の高さより背の高い書体（チベット文字・ミャンマー文字）は、文字の最初の行にあるときだけ、上下にはみ出す分が高さに足される。
     * ページの途中から始まる切れ端では途中の行が最初の行になるので、全文の行の高さだけで詰めると下端の行が欠ける。
     */
    @Test
    fun 背の高い文字の行から切れ端が始まっても_ページごとの計測と描画が合う() {
        val mixed = List(40) { "བོད་ཡིག ${"あ".repeat(it % 5)} မြန်မာစာ" }.joinToString(" ")
        val body = "$mixed\n\n- $mixed\n\n> $mixed\n\n| 短い | 長い |\n|---|---|\n| 値 | $mixed |\n| $mixed | 値 |"
        val pages = assertPagesMatch(body, kind = null, shift = 0, pageHeightDp = 170) { it.role == FormRole.Plain }
        (0..3).forEach { block -> assertTrue("ブロック$block が1ページに収まった", pages.count { page -> page.slices.any { it.blockIndex == block } } > 1) }
    }

    /** 用語集は語と説明を1つの文字の2つの段落で組む。項目の途中でページが割れても、語の行の高さと項目の間が計測と合う。 */
    @Test
    fun 用語集がページをまたいでも_ページごとの計測と描画が合う() {
        val glossary = "## 📚 関連知識\n- **`zip()`**: $lead$lead$lead\n- **range(len(x))**：$lead\n- **enumerate**: $lead$lead\n\n```python\nprint(1)\n```"
        val pages = assertPagesMatch(glossary, kind = null, shift = -1, pageHeightDp = 100)
        assertTrue("用語集が1ページに収まった: $pages", pages.count { page -> page.slices.any { it.blockIndex == 1 } } > 1)
    }

    /** レベルの見出しは上の余白を持つ小さな言葉に、値は上下の余白を持つ札になる。どちらも計測と描画が合う。 */
    @Test
    fun レベルの言葉と札が_計測と描画で合う() {
        val level = "## 📶レベル\n🔰 Beginner\n\n## 注意点\n- $lead\n\n```python\nprint(1)\n```"
        assertPagesMatch(level, kind = null, shift = 0, pageHeightDp = 2000) { it.role == FormRole.LevelChip }
    }

    /** 情報カードは項目の間に間・罫・間を置く。行の途中でページが割れても、罫の高さと箱の端の余白が計測と合う。 */
    @Test
    fun 情報カードがページをまたいでも_ページごとの計測と描画が合う() {
        val overview = "## 🕓 概要\n- 開始日　　：2025/05/23\n- 現在位置　：$lead$lead$lead\n- ステータス：📖 読書中\n\n## 💡 要点メモ\n- $lead"
        val pages = assertPagesMatch(overview, FormBoxKind.Info, shift = -1, pageHeightDp = 80)
        assertTrue("情報カードが1ページに収まった: $pages", pages.count { page -> page.slices.any { it.blockIndex == 1 } } > 1)
    }

    /** 見開きは計測で作った情報カードの文字をそのまま描く。計測が描く色を付けていれば、割った後ろの切れ端にも色が残る。 */
    @Test
    fun 見開きの計測が作る情報カードの文字は_項目名とステータスの札の色を持つ() {
        val model = buildNoteSectionModel("## 🕓 概要\n- 開始日：2025/05/23\n- ステータス：📖 読書中\n\n## 💡 要点メモ\n- $lead")
        val colors = InfoRowColors(key = Color.Red, statusInk = Color.Green, statusSurface = Color.Blue)
        var texts: List<AnnotatedString> = emptyList()
        composeRule.setContent {
            val measurer = rememberTextMeasurer()
            val style = LocalTextStyle.current
            val current = LocalDensity.current
            texts = remember {
                val inputs = SpreadMeasureInputs(measurer, style, current, 600, 0, InlineMarkdownColors.Light, null, colors) { 0f }
                (measureSpreadBlock(model.blocks[1], inputs, part = model.formParts[1]).render as SpreadBlockRender.ListItems).texts
            }
        }
        composeRule.waitForIdle()
        assertTrue("項目名の色", texts[0].spanStyles.any { it.start == 0 && it.item.color == Color.Red })
        val tail = texts[1].subSequence(8, texts[1].length)
        assertTrue("後ろの切れ端にもステータスの札の色", tail.spanStyles.any { it.item.color == Color.Green && it.item.background == Color.Blue })
    }

    /** 要点カードは札の幅と左右の余白を引いた幅で字を組み、上下の余白を持たない。項目の途中でページが割れても計測と合う。 */
    @Test
    fun 要点カードがページをまたいでも_ページごとの計測と描画が合う() {
        val points = "## 💡 要点メモ\n- $lead$lead$lead\n- $lead\n- $lead$lead\n\n## ✍️ コメント\n本文"
        val pages = assertPagesMatch(points, kind = null, shift = -1, pageHeightDp = 70) { it.role == FormRole.PointCards }
        assertTrue("要点カードが1ページに収まった: $pages", pages.count { page -> page.slices.any { it.blockIndex == 1 } } > 1)
    }

    /** 番号の札は箇条でいちばん大きな番号の幅にそろう。文字の倍率を上げても桁が増えても番号は1行で、高さが計測と合う。 */
    @Test
    fun 要点カードの番号が倍率と桁で広がっても_計測と描画が合う() {
        val ten = "## 💡 要点メモ\n" + List(10) { "- $lead" }.joinToString("\n") + "\n\n## ✍️ コメント\n本文"
        assertPagesMatch(ten, kind = null, shift = 0, pageHeightDp = 2000, fontScale = 1.3f) { it.role == FormRole.PointCards }
    }

    @Test
    fun 要点カードが100項目でも_番号が1行で計測と描画が合う() {
        val hundred = "## 💡 要点メモ\n" + List(100) { "- 要点" }.joinToString("\n") + "\n\n## ✍️ コメント\n本文"
        assertPagesMatch(hundred, kind = null, shift = 0, pageHeightDp = 600, fontScale = 1.3f) { it.role == FormRole.PointCards }
    }

    /** 番号付きの箇条は、1行の項目が続くページほど札の高さのずれが積もる。ずれると、文字を大きくした人のページの最後の行が欠ける。 */
    @Test
    fun 番号付きの箇条の1行の項目が続いても_文字1点3倍でページごとの計測と描画が合う() {
        val numbered = (1..60).joinToString("\n") { "$it. 手順" }
        assertPagesMatch(numbered, kind = null, shift = 0, pageHeightDp = 600, fontScale = 1.3f) { it.role == FormRole.Plain }
    }

    /** 関連の札は札の左右の余白を引いた幅で字を組み、行の高さで札を描く。長い札が割れても計測と合う。 */
    @Test
    fun 関連の札がページをまたいでも_ページごとの計測と描画が合う() {
        // 「関連」は骨格の語に数えないので、読書ノートになるよう骨格の見出しを2つ置く（要点メモは段落なのでカードにならない）。
        val related = "## 🔗 関連\n- リンク：$lead$lead$lead$lead\n- [[VBAの絵本.pdf]]\n- $lead\n\n## ✍️ コメント\n本文\n\n## 💡 要点メモ\n本文"
        val pages = assertPagesMatch(related, kind = null, shift = -1, pageHeightDp = 60) { it.role == FormRole.RelatedChips }
        assertTrue("関連の札が1ページに収まった: $pages", pages.count { page -> page.slices.any { it.blockIndex == 1 } } > 1)
    }

    /** 自分の言葉の札を置く見出しは、札と間を引いた幅で字を組み、札は最初の行の高さに収まる。高さが計測と合う。 */
    @Test
    fun 自分の言葉の札の付いた見出しが_計測と描画で合う() {
        val comment = "## ✍️ コメント\n- $lead\n\n## 🕓 概要\n- 開始日：2025"
        assertPagesMatch(comment, kind = null, shift = 0, pageHeightDp = 2000) { it.role == FormRole.OwnWordsHeading }
    }

    /** 章の扉は H3 でも藍の線と線の段の上の余白を持ち、番号は小さな等幅の字になる。どちらも計測と描画で合う。 */
    @Test
    fun 章の扉と小見出しの番号が_計測と描画で合う() {
        val chapters = "## ✍️ コメント\n### ---1章 $lead$lead---\n#### 1.1 $lead\n- $lead\n\n## 🕓 概要\n- 開始日：2025"
        assertPagesMatch(chapters, kind = null, shift = -1, pageHeightDp = 2000) { (it.role as? FormRole.HeadingNumber)?.door == true }
    }

    /** 紹介文の帯は題・行・箇条を帯の余白の内側で組み、ページをまたぐと各片をそれぞれ帯で描く。どの片も計測と合う。 */
    @Test
    fun 紹介文の帯がページをまたいでも_ページごとの計測と描画が合う() {
        val intro = "## 📝 紹介文\n> [!quote] **$lead**\n> $lead$lead\n> $lead\n>\n> - $lead\n> - $lead$lead\n\n## 💡 要点メモ\n- $lead"
        val pages = assertPagesMatch(intro, kind = null, shift = -1, pageHeightDp = 90) { it.role == FormRole.IntroBand }
        assertTrue("帯が1ページに収まった: $pages", pages.count { page -> page.slices.any { it.blockIndex == 1 } } > 1)
    }

    /**
     * 本文の幅を、[kind] の箱の中（null なら箱の外）にリード文の2文が1行でちょうど入る幅から [shift] 画素動かし、ページの高さ [pageHeightDp] で [body] を組む。
     * ページごとに、切れ端を見開きのページと同じ並べ方（ブロックの間を空けて縦に積む）で描き、描いた高さと計測を比べる。
     */
    private fun assertPagesMatch(
        body: String,
        kind: FormBoxKind?,
        shift: Int,
        pageHeightDp: Int,
        fontScale: Float = 1f,
        expect: (FormPart) -> Boolean = { if (kind == null) it.role is FormRole.Glossary else it.box?.kind == kind }
    ): List<SpreadPage> {
        val model = buildNoteSectionModel(body)
        assertTrue("部品に当たっていない", model.formParts.any(expect))
        var pages: List<SpreadPage> = emptyList()
        var measuredBlocks: List<MeasuredSpreadBlock> = emptyList()
        var spacing = 0f
        val drawn = mutableMapOf<Int, Int>()
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                val current = LocalDensity.current
                val measurer = rememberTextMeasurer()
                val style = LocalTextStyle.current
                val widthPx = remember {
                    with(current) {
                        val line = measurer.measure(AnnotatedString(lead + lead), style.merge(MarkdownBodyStyle.Lead), density = current).size.width
                        line + (kind?.let { MarkdownBodyStyle.formBoxPaddingHorizontal(it).roundToPx() * 2 } ?: 0) + shift
                    }
                }
                val pageHeight = with(current) { pageHeightDp.toFloat() * density }
                spacing = with(current) { MarkdownBodyStyle.BlockSpacing.roundToPx().toFloat() }
                measuredBlocks = remember {
                    val inputs = SpreadMeasureInputs(measurer, style, current, widthPx, 0, InlineMarkdownColors.Light, null) { 0f }
                    model.blocks.mapIndexed { i, block ->
                        val part = model.formParts[i]
                        measureSpreadBlock(block, inputs, lead = isLeadParagraph(i, block, part), part = part)
                    }
                }
                pages = remember { paginateSpread(measuredBlocks.map { it.spread }, pageHeight, blockSpacing = spacing) }
                // ページの合計は画面より高くなりうる。スクロールの無い列は後ろのページへ残りの高さしか渡さず、ページを切り詰める。
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    pages.forEachIndexed { p, page ->
                        Box(modifier = Modifier.requiredWidth(with(current) { widthPx.toDp() }).onGloballyPositioned { drawn[p] = it.size.height }) {
                            Column(verticalArrangement = Arrangement.spacedBy(MarkdownBodyStyle.BlockSpacing)) {
                                page.slices.forEachIndexed { k, slice ->
                                    SpreadPageSlice(measuredBlocks[slice.blockIndex], slice, lastOnPage = k == page.slices.lastIndex, pageHeight, null, null, null)
                                }
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        assertTrue("組めていない", pages.isNotEmpty())
        pages.forEachIndexed { p, page ->
            if (page.slices.isEmpty()) return@forEachIndexed
            val measured = page.slices.sumOf { it.height.toDouble() }.toFloat() + spacing * (page.slices.size - 1)
            assertEquals("幅を $shift 画素動かした ${p}ページ目", measured, (drawn[p] ?: -1).toFloat(), 3f)
        }
        return pages
    }
}
