package com.example.newproject.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.domain.markdown.buildNoteSectionModel
import com.example.newproject.ui.screen.BodyPosition
import com.example.newproject.ui.screen.NoteSpread
import com.example.newproject.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.roundToInt

/**
 * 見開きの左右のページが、縦に流す本文の紙と同じ縁・上端の光・影を持つこと（→ docs/dev/features/note_typesetting.md §5.1）。
 * ダークの紙と地の比は 1.1 に届かないので、縁と光が無いとページの輪郭と溝が沈む。
 */
@RunWith(AndroidJUnit4::class)
class SpreadPlateUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun ダークの左右のページは_明るい縁と上端の光を持つ() {
        val image = spread(dark = true, paper = Color(0xFF111A2E), ground = Color(0xFF071426))
        pageStarts().forEach { (name, left) ->
            val x = left + px(CLEAR_DP)
            val top = px(MARGIN_DP)
            assertBrighter("$name の上の縁", image[x, top + 1], image[x, top + px(8)])
            assertBrighter("$name の上端の光", image[x, top + px(8)], image[x, top + px(250)])
            val middle = image.height / 2
            assertBrighter("$name の左の縁", image[left + 1, middle], image[left + px(8), middle])
        }
    }

    @Test
    fun ライトの左右のページは_寝ている間は影で浮く() {
        val ground = Color(0xFFE8E9FC)
        val image = spread(dark = false, paper = Color(0xFFFDFEFF), ground = ground)
        pageStarts().forEach { (name, left) ->
            val x = left + px(PAGE_DP / 2)
            val bottom = (image.height - 1 downTo 0).first { image[x, it].near(Color(0xFFFDFEFF)) }
            assertBrighter("$name の下の影", ground, image[x, bottom + px(2)])
            // ページャの中で影を落とすと、ページャの横の縁で切れて、外側の角の影が途切れる。
            val outside = if (left == px(MARGIN_DP)) left - 2 else left + px(PAGE_DP) + 2
            assertBrighter("$name の外側の角の影", ground, image[outside, bottom - px(4)])
        }
    }

    @Test
    fun めくっている途中も_めくらない左ページの紙の色は変わらない() {
        val paper = Color(0xFFFDFEFF)
        val rest = spread(dark = false, paper = paper, ground = Color(0xFFE8E9FC))
        val x = pageStarts().first().second + px(CLEAR_DP)
        val column = (0 until rest.height).filter { rest[x, it].near(paper) }
        assertTrue("左ページの余白が見つからない", column.size > rest.height / 2)

        composeRule.onNodeWithTag(TAG).performTouchInput {
            down(Offset(centerX + 250.dp.toPx(), centerY))
            repeat(10) { moveBy(Offset(-20.dp.toPx(), 0f)) }
        }
        composeRule.waitForIdle()
        val turning = composeRule.onNodeWithTag(TAG).captureToImage().toPixelMap()
        composeRule.onNodeWithTag(TAG).performTouchInput { up() }

        assertEquals("紙の色が変わった画素", emptyList<Int>(), column.filterNot { turning[x, it].near(paper) })
    }

    /**
     * **再会カードが現れた・伸びた・消えた最初のフレームから、左ページの影は紙の横だけにある。**
     * 影を紙と別の所に置くと、前のフレームで測ったカードの高さで影が出て、カードの横に1フレーム残る。
     */
    @Test
    fun 再会カードの高さが変わった最初のフレームから_影はカードの横に出ない() {
        val ground = Color(0xFFE8E9FC)
        spread(dark = false, paper = Color(0xFFFDFEFF), ground = ground)
        composeRule.mainClock.autoAdvance = false
        val outside = px(MARGIN_DP) - 2
        fun shadowTopAfter(heightDp: Int?): Int {
            composeRule.runOnUiThread { cardHeight = heightDp }
            composeRule.mainClock.advanceTimeByFrame()
            fun top() = composeRule.onNodeWithTag(TAG).captureToImage().toPixelMap().let { image ->
                (px(MARGIN_DP) + px(30) until image.height).first { !image[outside, it].near(ground) }
            }
            val first = top()
            composeRule.mainClock.advanceTimeBy(500)
            assertEquals("カードの高さ $heightDp の最初のフレームと落ち着いた後の、影の上端", top(), first)
            return first
        }

        val small = shadowTopAfter(120)
        val tall = shadowTopAfter(180)
        assertTrue("影がカードの下へ動いていない（$small → $tall）", tall - small in px(50)..px(70))
        assertTrue("カードが消えた後の影が上へ戻っていない", shadowTopAfter(null) < small)
    }

    private var cardHeight by mutableStateOf<Int?>(null)

    private fun assertBrighter(name: String, bright: Color, dark: Color) =
        assertTrue("$name が見えない（$bright と $dark）", bright.luminance() > dark.luminance() + 0.0015f)

    private fun Color.near(other: Color) =
        maxOf(kotlin.math.abs(red - other.red), kotlin.math.abs(green - other.green), kotlin.math.abs(blue - other.blue)) < 0.008f

    private fun px(dp: Int) = (dp * composeRule.density.density).roundToInt()

    /** 左右のページの左端（画素）。 */
    private fun pageStarts() = listOf("左のページ" to px(MARGIN_DP), "右のページ" to px(MARGIN_DP + PAGE_DP + GUTTER_DP))

    private fun spread(dark: Boolean, paper: Color, ground: Color): PixelMap {
        val model = buildNoteSectionModel(BODY)
        composeRule.setContent {
            AppTheme(darkTheme = dark) {
                Box(
                    modifier = Modifier
                        .testTag(TAG)
                        .background(ground)
                        .padding(MARGIN_DP.dp)
                        .requiredSize(width = (PAGE_DP * 2 + GUTTER_DP).dp, height = 520.dp)
                ) {
                    NoteSpread(
                        noteKey = "content://vault/spread-plate.md",
                        sectionModel = model,
                        position = remember { BodyPosition(LazyListState()) },
                        paperColor = paper,
                        imageLoader = null,
                        imageMeasurements = null,
                        headingAccessory = null,
                        onLink = null,
                        onReadingProgress = { _, _, _, _ -> },
                        pageWidth = PAGE_DP.dp,
                        gutter = GUTTER_DP.dp,
                        leftPageTop = cardHeight?.let { height -> { Box(modifier = Modifier.fillMaxWidth().height(height.dp).background(Color.Blue)) } }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        return composeRule.onNodeWithTag(TAG).captureToImage().toPixelMap()
    }

    private companion object {
        const val TAG = "spread-plate"
        const val MARGIN_DP = 24
        const val PAGE_DP = 340
        const val GUTTER_DP = 16

        /** 角の丸み（16dp）を越え、文字の始まる前の列。 */
        const val CLEAR_DP = 17
        val BODY = (0 until 40).joinToString("\n\n") { "段落%02d の本文です。読みながら思ったことを、本文の横に短く残す。".format(it) }
    }
}
