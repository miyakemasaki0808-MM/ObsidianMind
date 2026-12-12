package com.example.newproject.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.newproject.ui.markdown.MarkdownTable
import com.example.newproject.ui.theme.AppTheme
import com.example.newproject.ui.theme.LightAppColors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
     * **列の数・幅・並ぶ向きによらず、縦線は内側の境目だけにある。** `Row` は割り切れない余りを先頭のセルから1画素ずつ配るので、
     * 線の位置を幅の割り算で求めると、列の途中で差が積み上がって線がセルの中へ入る。右から左に並ぶ設定では先頭のセルが右端に来るので、
     * 先頭を左端と決めつけると、右端の列の線が消えて外枠に重なる。
     *
     * 幅は窓から決める（1,014px まで）。決め打ちにすると、狭い窓では何も確かめないまま終わる。
     */
    @Test
    fun 縦線は_割り切れない幅でも多い列でも_右から左の並びでも_内側の境目に1本ずつ引かれる() {
        var windowPx = 0
        var columns by mutableStateOf(2)
        var widthPx by mutableStateOf(0)
        var direction by mutableStateOf(LayoutDirection.Ltr)
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(density), LocalLayoutDirection provides direction) {
                AppTheme(darkTheme = false) {
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        windowPx = constraints.maxWidth
                        Box(modifier = Modifier.width((widthPx / density).dp).background(Color.White).testTag("table")) {
                            MarkdownTable(
                                headers = List(columns) { "h$it" },
                                // 列の足りない行と、余分な列がある行。
                                rows = listOf(listOf("s0"), List(columns + 2) { "e$it" })
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val limit = minOf(windowPx, 1014)
        // 外枠（1dp）と、頭の行の高さで角の丸みが内へ寄る分。
        val outline = px(2)

        for (layout in LayoutDirection.entries) for (count in listOf(2, 12)) for (remainder in listOf(count / 2, 0)) {
            val width = (limit downTo 1).first { it % count == remainder }
            composeRule.runOnIdle {
                direction = layout
                columns = count
                widthPx = width
            }
            val case = "$layout・$count 列・幅 $width"
            val tableTop = composeRule.onNodeWithTag("table").fetchSemanticsNode().positionInRoot.y
            val image = composeRule.onNodeWithTag("table").captureToImage().toPixelMap()
            assertEquals("$case の表の幅", width, image.width)
            val starts = (0 until count).map { columnStart("h$it") }.sorted()
            assertEquals("$case の左端のセル", 0, starts.first())
            listOf("h0", "s0", "e0").forEach { row ->
                val textTop = composeRule.onNodeWithText(row).fetchSemanticsNode().positionInRoot.y
                // 文字の上の余白の中。文字の画素を線と取り違えない。外枠より内側を端まで見る。
                val y = (textTop - tableTop).roundToInt() - px(2)
                val lines = (outline until image.width - outline).filter { image[it, y] == line }
                assertEquals("$case の行 $row の縦線", starts.drop(1).flatMap { it until it + px(1) }, lines)
            }
        }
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
