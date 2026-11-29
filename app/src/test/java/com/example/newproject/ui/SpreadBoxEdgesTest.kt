package com.example.newproject.ui

import com.example.newproject.ui.screen.SpreadBlock
import com.example.newproject.ui.screen.SpreadKeep
import com.example.newproject.ui.screen.SpreadLine
import com.example.newproject.ui.screen.SpreadTableRow
import com.example.newproject.ui.screen.paginateSpread
import com.example.newproject.ui.screen.chunks
import com.example.newproject.ui.screen.unitCount
import com.example.newproject.ui.screen.withBoxEdges
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 箱の端の寸法（→ `docs/dev/features/note_typesetting.md` 判断19）。上下の余白は箱の最初と最後のブロックの端の単位にだけ付き、
 * ページのどこで割れても計測した高さは変わらない。
 */
class SpreadBoxEdgesTest {

    private fun lines(vararg heights: Float) = SpreadBlock.Lines(
        heights.mapIndexed { i, h -> SpreadLine(h, i * 10) },
        textLength = heights.size * 10,
        keep = SpreadKeep.Whole
    )

    @Test
    fun `上の余白は最初の行に、下の余白は最後の行にだけ足し、間の行と文字の数え方は変えない`() {
        val edged = lines(30f, 30f, 30f).withBoxEdges(top = 14f, bottom = 16f) as SpreadBlock.Lines
        assertEquals(listOf(44f, 30f, 46f), edged.lines.map { it.height })
        assertEquals(listOf(0, 10, 20), edged.lines.map { it.charStart })
        assertEquals(30, edged.textLength)
        assertEquals(SpreadKeep.Whole, edged.keep)
    }

    @Test
    fun `1行のブロックが箱の最初と最後を兼ねれば、その行に両方を足す`() {
        val edged = lines(30f).withBoxEdges(top = 14f, bottom = 14f) as SpreadBlock.Lines
        assertEquals(listOf(58f), edged.lines.map { it.height })
    }

    @Test
    fun `箱の端でなければ寸法をそのまま返す`() {
        val block = lines(30f, 30f)
        assertSame(block, block.withBoxEdges(top = 0f, bottom = 0f))
    }

    @Test
    fun `見出しの脇の印の枠は、上の余白の下に取るので最低の高さにも上の余白を足す`() {
        val label = SpreadBlock.Lines(listOf(SpreadLine(18f, 0)), textLength = 4, minHeight = 48f)
        assertEquals(62f, (label.withBoxEdges(top = 14f, bottom = 0f) as SpreadBlock.Lines).minHeight)
        // 印の無い見出しは最低の高さを持たないまま。
        val plain = SpreadBlock.Lines(listOf(SpreadLine(18f, 0)), textLength = 4)
        assertEquals(0f, (plain.withBoxEdges(top = 14f, bottom = 0f) as SpreadBlock.Lines).minHeight)
    }

    @Test
    fun `表は箱の上の余白を最初の単位に、下の余白を最後の単位にだけ足し、行の余白は変えない`() {
        val table = SpreadBlock.Table(
            rows = listOf(
                SpreadTableRow(listOf(listOf(SpreadLine(20f, 0))), padding = 18f),
                SpreadTableRow(listOf(listOf(SpreadLine(20f, 2))), padding = 18f),
                SpreadTableRow(listOf(listOf(SpreadLine(20f, 4))), padding = 18f)
            ),
            textLength = 5
        )
        val edged = table.withBoxEdges(top = 16f, bottom = 14f) as SpreadBlock.Table
        assertEquals(listOf(18f, 18f, 18f), edged.rows.map { it.padding })
        assertEquals(listOf(54f, 38f, 52f), edged.chunks(fitHeight = 1000f).map { it.second.height })
    }

    @Test
    fun `箱の末尾のページより高い行を割っても、箱の下の余白は最後の切れ端にだけ付く`() {
        // セル12行×30・行の余白18・箱の下の余白16・ページの高さ360。割った2つの切れ端の合計は 360＋18×2＋16＝412。
        val tall = SpreadTableRow(listOf((0 until 12).map { SpreadLine(30f, it) }), padding = 18f)
        val table = SpreadBlock.Table(rows = listOf(tall), textLength = 12).withBoxEdges(top = 0f, bottom = 16f) as SpreadBlock.Table
        val chunks = table.chunks(fitHeight = 360f)
        assertEquals(2, chunks.size)
        assertEquals(412f, chunks.sumOf { it.second.height.toDouble() }.toFloat())
        assertTrue("どの切れ端もページに収まる", chunks.all { it.second.height <= 360f })
        val placed = paginateSpread(listOf(table), leftPageHeight = 360f, blockSpacing = 0f).flatMap { it.slices }
        assertEquals(412f, placed.sumOf { it.height.toDouble() }.toFloat())
        assertEquals(chunks.size, table.unitCount(fitHeight = 360f))
        // セルの行は欠けも重なりも無く、全部の切れ端に1度ずつ出る。
        assertEquals((0 until 12).toList(), chunks.flatMap { it.second.cellLines.single().toList() })
    }

    @Test
    fun `箱がページをまたいでも、ページに置いた切れ端の高さの合計は箱の高さと同じ`() {
        // 目的の箱（頭の言葉・段落2つ）。上下の余白は端のブロックにだけ付く。
        val box = listOf(
            lines(18f).withBoxEdges(top = 14f, bottom = 0f),
            lines(30f, 30f, 30f),
            lines(30f, 30f).withBoxEdges(top = 0f, bottom = 14f)
        )
        val whole = 18f + 14f + 30f * 5 + 14f
        listOf(60f, 80f, 120f, 1000f).forEach { pageHeight ->
            val pages = paginateSpread(box, leftPageHeight = pageHeight, blockSpacing = 0f)
            val placed = pages.flatMap { it.slices }.sumOf { it.height.toDouble() }.toFloat()
            assertEquals("ページの高さ $pageHeight", whole, placed)
            assertTrue(pages.isNotEmpty())
        }
    }

    @Test
    fun `単位の数は描く側が箱を閉じるかを決める数で、表はページより高い行を割った数で数える`() {
        assertEquals(3, lines(30f, 30f, 30f).unitCount(fitHeight = 100f))
        val tall = SpreadBlock.Table(
            rows = listOf(SpreadTableRow(listOf(listOf(SpreadLine(40f, 0), SpreadLine(40f, 1), SpreadLine(40f, 2))), padding = 10f)),
            textLength = 3
        )
        assertEquals(1, tall.unitCount(fitHeight = 200f))
        assertEquals(3, tall.unitCount(fitHeight = 60f))
        assertEquals(1, SpreadBlock.Image(500f).unitCount(fitHeight = 100f))
        assertEquals(1, SpreadBlock.Rule(17f).unitCount(fitHeight = 100f))
    }
}
