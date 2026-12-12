package com.example.newproject.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.ui.markdown.MarkdownTable
import com.example.newproject.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.roundToInt

/**
 * 本文の表の罫線を画素で見る。左のセルだけが何行にも折り返す表で、右の短いセルの線が途中で切れず、
 * 行の間の線がどの列でも同じ太さになること（→ docs/dev/features/note_typesetting.md §3 の「表」）。
 */
@RunWith(AndroidJUnit4::class)
class MarkdownTableUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val line = Color(0xFFE6E9F5)

    @Test
    fun 列の境目の線は行の上から下まで届く() {
        val image = table()
        val boundary = (image.width / 2f).roundToInt()
        val gaps = (edge() until image.height - edge()).filter { y -> (boundary - 1..boundary + 3).none { x -> image[x, y] == line } }
        assertTrue("境目の線が切れている y=${gaps.take(5)}…（${gaps.size}画素）", gaps.isEmpty())
    }

    @Test
    fun 行の間の線はどの列でも同じ太さになる() {
        val image = table()
        // 文字の無いセルの左の余白の中を、1列目と2列目で縦に見る。
        val inPadding = (6 * composeRule.density.density).roundToInt()
        val first = image.linesAt(inPadding)
        val second = image.linesAt(image.width / 2 + inPadding)
        // 外枠の上下・頭の行の下・行の間の1本。外枠は角の丸みに掛かるので、太さは中の2本で比べる。
        assertEquals("1列目の線の本数 $first", 4, first.size)
        assertEquals("2列目の線の本数 $second", 4, second.size)
        assertEquals("2列目の線が1列目とそろわない", first.subList(1, 3), second.subList(1, 3))
    }

    /**
     * **列が多くても、幅が割り切れなくても、縦線はセルの境目にある。** `Row` は割り切れない余りを先頭のセルから1画素ずつ配るので、
     * 線の位置を幅の割り算で求めると、列の途中で差が積み上がって線がセルの中へ入る。
     */
    @Test
    fun 割り切れない幅と多い列でも_縦線はセルの境目に1本ずつ引かれる() {
        val columns = 12
        var widthPx by mutableStateOf(1014)
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(2f)) {
                AppTheme(darkTheme = false) {
                    Box(modifier = Modifier.width((widthPx / 2).dp).background(Color.White).testTag("table")) {
                        MarkdownTable(
                            headers = List(columns) { "h$it" },
                            // 列の足りない行と、余分な列がある行。
                            rows = listOf(List(5) { "s$it" }, List(columns + 2) { "e$it" })
                        )
                    }
                }
            }
        }

        listOf(1014, 1008).forEach { width ->
            composeRule.runOnIdle { widthPx = width }
            val table = composeRule.onNodeWithTag("table").fetchSemanticsNode().boundsInRoot
            val image = composeRule.onNodeWithTag("table").captureToImage().toPixelMap()
            assertEquals("表の幅", width, image.width)
            val starts = (0 until columns).map { column ->
                (composeRule.onNodeWithText("h$column").fetchSemanticsNode().boundsInRoot.left - table.left).roundToInt() - 24
            }
            listOf("h0", "s0", "e0").forEach { row ->
                val cell = composeRule.onNodeWithText(row).fetchSemanticsNode().boundsInRoot
                // 文字の上の余白の中。文字の画素を線と取り違えない。
                val y = (cell.top - table.top).roundToInt() - 4
                val lines = (4 until image.width - 4).filter { image[it, y] == line }
                assertEquals("幅 $width の行 $row の縦線", starts.drop(1).flatMap { listOf(it, it + 1) }, lines)
            }
        }
    }

    /** x の列で線の色が続く範囲。 */
    private fun PixelMap.linesAt(x: Int): List<IntRange> {
        val found = mutableListOf<IntRange>()
        for (y in 0 until height) {
            if (this[x, y] != line) continue
            if (found.lastOrNull()?.last == y - 1) found[found.lastIndex] = found.last().first..y else found += y..y
        }
        return found
    }

    /** 角の丸みを避ける高さ。 */
    private fun edge() = (2 * composeRule.density.density).roundToInt()

    private fun table(): PixelMap {
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                Box(modifier = Modifier.width(300.dp).background(Color.White).testTag("table")) {
                    MarkdownTable(
                        headers = listOf("項目", "値"),
                        rows = listOf(
                            listOf("何行にも折り返す長い説明をここに置いて、左のセルだけを高くする", "短い"),
                            listOf("もう一行も左だけが長い説明で、右は一言だけにしておく", "短い")
                        )
                    )
                }
            }
        }
        return composeRule.onNodeWithTag("table").captureToImage().toPixelMap()
    }
}
