package com.example.newproject.ui.screen

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 起動の画面の梟の大きさと名前の場所。起動の1枚と違う大きさにすると起動のたびに梟が跳ね、
 * 名前の場所を見誤ると、低い窓や大きい文字で名前が下のバーに入って欠ける。
 */
class OpeningLayoutTest {

    /** 「Vigilith AI」1行の高さ。文字の倍率 1.0・1.3・2.0 のおおよそ。 */
    private val titleHeights = listOf(37.dp, 48.dp, 74.dp)
    private val bottomInsets = listOf(0.dp, 24.dp, 48.dp)

    @Test
    fun `ふつうの窓では名前の高さや下のバーによらず起動の1枚と同じ288dpに置く`() {
        for (title in titleHeights) for (inset in bottomInsets) {
            for ((width, height) in listOf(412.dp to 915.dp, 884.dp to 1000.dp)) {
                val layout = openingLayout(width, height, title, inset)
                assertEquals("窓 $width×$height・名前 $title・バー $inset", 288.dp, layout.owlBox)
                assertTrue(layout.showTitle)
            }
        }
    }

    @Test
    fun `低い窓では名前が下のバーより上に入るまで梟を縮め、入らなければ名前を出さない`() {
        for (height in listOf(220.dp, 320.dp)) for (title in titleHeights) for (inset in bottomInsets) {
            val layout = openingLayout(800.dp, height, title, inset)
            val case = "窓 800×$height・名前 $title・バー $inset"
            assertTrue("$case: 梟が小さすぎる ${layout.owlBox}", layout.owlBox >= OpeningOwlMinBox)
            if (layout.showTitle) {
                assertTrue("$case: 名前の下端 ${titleBottom(height, layout.owlBox, title)}", titleBottom(height, layout.owlBox, title) <= height - inset + 0.5.dp)
            }
        }
        assertTrue("ふつうの文字・バー無しの低い窓では名前を出す", openingLayout(800.dp, 220.dp, 37.dp, 0.dp).showTitle)
    }

    /** 名前の下端。浮かび上がる前は [OpeningTitleLift] だけ下にいる。 */
    private fun titleBottom(height: Dp, owlBox: Dp, title: Dp): Dp =
        height / 2 + openingOwlBottomFromCenter(owlBox) + OpeningTitleGap + OpeningTitleLift + title
}
