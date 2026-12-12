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
import com.example.newproject.ui.markdown.MarkdownTable
import com.example.newproject.ui.theme.AppTheme
import com.example.newproject.ui.theme.LightAppColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import kotlin.math.roundToInt

/**
 * 本文の表の罫線を画素で見る。左のセルだけが何行にも折り返す表で、右の短いセルの線が途中で切れず、
 * 行の間の線がどの列でも同じ太さになること（→ docs/dev/features/note_typesetting.md §3 の「表」）。
 *
 * 画素で見るので、密度は端末から取らずに決めて渡す。行の間の線（0.5dp）は密度によって色が混ざるので、線の色ではなく、
 * **面の色でない画素**として数える。
 */
@RunWith(Parameterized::class)
class MarkdownTableUiTest(private val density: Float) {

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

    /**
     * **列が多くても、幅が割り切れなくても、縦線はセルの境目にある。** `Row` は割り切れない余りを先頭のセルから1画素ずつ配るので、
     * 線の位置を幅の割り算で求めると、列の途中で差が積み上がって線がセルの中へ入る。
     */
    @Test
    fun 割り切れない幅と多い列でも_縦線はセルの境目に1本ずつ引かれる() {
        val columns = 12
        var widthPx by mutableStateOf(1014)
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density)) {
                AppTheme(darkTheme = false) {
                    Box(modifier = Modifier.width((widthPx / density).dp).background(Color.White).testTag("table")) {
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
            assumeTrue("表が窓の幅に収まらない（要 $width、置けたのは ${image.width}）", image.width == width)
            val starts = (0 until columns).map { columnStart("h$it") }
            listOf("h0", "s0", "e0").forEach { row ->
                val cell = composeRule.onNodeWithText(row).fetchSemanticsNode().boundsInRoot
                // 文字の上の余白の中。文字の画素を線と取り違えない。
                val y = (cell.top - table.top).roundToInt() - px(2)
                val lines = (px(2) until image.width - px(2)).filter { image[it, y] == line }
                assertEquals("幅 $width の行 $row の縦線", starts.drop(1).flatMap { it until it + px(1) }, lines)
            }
        }
    }

    /** x の列で、表の面の色（頭の行と本文の行）でない高さ。 */
    private fun PixelMap.lineRows(x: Int): List<Int> =
        clearOfCorners().filter { y -> this[x, y] != Color.White && this[x, y] != LightAppColors.readingChip }

    /** 外枠と角の丸みにかからない高さ。 */
    private fun PixelMap.clearOfCorners() = px(CORNER_DP) until height - px(CORNER_DP)

    /** 頭の行の [header] のセルの左端（表の左端から）。 */
    private fun columnStart(header: String): Int {
        val table = composeRule.onNodeWithTag("table").fetchSemanticsNode().boundsInRoot
        return (composeRule.onNodeWithText(header).fetchSemanticsNode().boundsInRoot.left - table.left).roundToInt() - px(PADDING_DP)
    }

    private fun px(dp: Int) = (dp * density).roundToInt()

    private fun table(): PixelMap {
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density)) {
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
        }
        return composeRule.onNodeWithTag("table").captureToImage().toPixelMap()
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "密度{0}")
        fun densities() = listOf(1f, 2f, 2.4375f)

        /** セルの左右の余白（→ `MarkdownBodyStyle.TableCellPaddingHorizontal`）。 */
        private const val PADDING_DP = 12

        /** 表の角の丸み（→ `MarkdownBodyStyle.TableCorner`）より広い高さ。 */
        private const val CORNER_DP = 12
    }
}
