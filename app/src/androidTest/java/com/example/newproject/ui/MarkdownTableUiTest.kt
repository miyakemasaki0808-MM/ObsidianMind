package com.example.newproject.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.positionInRoot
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
import com.example.newproject.ui.theme.LightAppColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.roundToInt

/**
 * 本文の表の罫線を画素で見る。左のセルだけが何行にも折り返す表で、右の短いセルの線が途中で切れず、
 * 行の間の線がどの列でも同じ太さになること（→ docs/dev/features/note_typesetting.md §3 の「表」）。
 *
 * 画素で見るので、密度は端末から取らずに決めて渡す。行の間の線（0.5dp）は密度によって色が混ざるので、線の色ではなく、
 * **面の色でない画素**として数える。
 */
@RunWith(AndroidJUnit4::class)
class MarkdownTableUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val line = LightAppColors.chatDivider

    @Test
    fun 列の境目の線は行の上から下まで届く() {
        val image = table()
        val boundary = columnStart("値")
        // 行の間の線の高さでは、縦線に横線が重なって色が変わる。そこは欠けに数えない。
        val between = image.lineRows(px(PADDING_DP) - 1).toSet()
        val gaps = image.clearOfCorners().filter { y ->
            y !in between && (boundary until boundary + px(1)).any { x -> image[x, y] != line }
        }
        assertTrue("境目の線が切れている y=${gaps.take(5)}…（${gaps.size}画素）", gaps.isEmpty())
    }

    @Test
    fun 行の間の線はどの列でも同じ太さになる() {
        val image = table()
        // 文字の無いセルの左の余白の中を、1列目と2列目で縦に見る。
        val firstX = px(PADDING_DP) - 1
        val secondX = columnStart("値") + px(PADDING_DP) - 1
        val first = image.lineRows(firstX)
        val runs = first.count { it - 1 !in first }
        assertEquals("1列目の、頭の行の下と行の間の線（$first）", 2, runs)
        assertEquals("2列目の線が1列目とそろわない", first, image.lineRows(secondX))
        first.forEach { y -> assertEquals("y=$y の線の色", image[firstX, y], image[secondX, y]) }
    }

    /** `Row` は割り切れない余りを先頭のセルから配るので、線の位置を幅の割り算で求めると、列の多い表で線がセルの中へ入る。 */
    @Test
    fun 列の多い表でも_縦線は内側の境目に1本ずつ引かれる() {
        val columns = 12
        val image = table(widthPx = 605, headers = List(columns) { "h$it" }, rows = listOf(List(columns) { "a$it" }))
        val starts = (1 until columns).map { columnStart("h$it") }
        val textTop = composeRule.onNodeWithText("h0").fetchSemanticsNode().positionInRoot.y
        // 文字の上の余白の中を横に見る。外枠と角の丸みにはかからない。
        val y = (textTop - composeRule.onNodeWithTag("table").fetchSemanticsNode().positionInRoot.y).roundToInt() - px(2)
        val lines = (px(2) until image.width - px(2)).filter { image[it, y] == line }
        assertEquals("縦線の位置", starts.flatMap { it until it + px(1) }, lines)
    }

    /** x の列で、表の面の色（頭の行と本文の行）でない高さ。 */
    private fun PixelMap.lineRows(x: Int): List<Int> =
        clearOfCorners().filter { y -> this[x, y] != Color.White && this[x, y] != LightAppColors.readingChip }

    /** 外枠と角の丸みにかからない高さ。 */
    private fun PixelMap.clearOfCorners() = px(CORNER_DP) until height - px(CORNER_DP)

    /**
     * 頭の行の [header] のセルの左端（表の左端から）。**文字ではなく、余白を含むいちばん外側の置き場所から読む** — セルが余白より狭いと
     * 文字の幅が0になり、文字の位置から余白を引いてもセルの左端にならない。
     */
    private fun columnStart(header: String): Int {
        val cell = composeRule.onNodeWithText(header).fetchSemanticsNode().layoutInfo.getModifierInfo().first().coordinates
        return (cell.positionInRoot().x - composeRule.onNodeWithTag("table").fetchSemanticsNode().positionInRoot.x).roundToInt()
    }

    private fun px(dp: Int) = (dp * DENSITY).roundToInt()

    private fun table(
        widthPx: Int = px(300),
        headers: List<String> = listOf("項目", "値"),
        rows: List<List<String>> = listOf(
            listOf("何行にも折り返す長い説明をここに置いて、左のセルだけを高くする", "短い"),
            listOf("もう一行も左だけが長い説明で、右は一言だけにしておく", "短い")
        )
    ): PixelMap {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(DENSITY)) {
                AppTheme(darkTheme = false) {
                    Box(modifier = Modifier.width((widthPx / DENSITY).dp).background(Color.White).testTag("table")) {
                        MarkdownTable(headers = headers, rows = rows)
                    }
                }
            }
        }
        return composeRule.onNodeWithTag("table").captureToImage().toPixelMap().also { assertEquals("表の幅", widthPx, it.width) }
    }

    private companion object {
        const val DENSITY = 2f

        /** セルの左右の余白（→ `MarkdownBodyStyle.TableCellPaddingHorizontal`）。 */
        const val PADDING_DP = 12

        /** 表の角の丸み（→ `MarkdownBodyStyle.TableCorner`）より広い高さ。 */
        const val CORNER_DP = 12
    }
}
