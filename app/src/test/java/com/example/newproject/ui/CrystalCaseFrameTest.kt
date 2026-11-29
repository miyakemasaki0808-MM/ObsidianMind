package com.example.newproject.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** ガラスのケースの区切りの枠（→ docs/dev/features/crystal_gallery.md §5.3）。 */
class CrystalCaseFrameTest {

    private val stroke = 2f
    private val corner = 14f

    /** 線の外縁が区切りの箱に収まれば、箱で切っても直線の線幅は削られない。 */
    @Test
    fun `閉じている辺の線は区切りの箱の中に収まる`() {
        val frame = crystalCaseFrame(300f, 80f, top = true, bottom = true, corner = corner, stroke = stroke)
        assertTrue(frame.left - stroke / 2 >= 0f)
        assertTrue(frame.right + stroke / 2 <= 300f)
        assertTrue(frame.top - stroke / 2 >= 0f)
        assertTrue(frame.bottom + stroke / 2 <= 80f)
    }

    /** 開いている側は角と線ごと箱の外へ出し、隣の区切りとの境に線を出さない。 */
    @Test
    fun `開いている辺は角の丸みと線の外まで伸びる`() {
        val head = crystalCaseFrame(300f, 80f, top = true, bottom = false, corner = corner, stroke = stroke)
        assertTrue(head.top - stroke / 2 >= 0f)
        assertTrue(head.bottom - corner - stroke / 2 >= 80f)
        val middle = crystalCaseFrame(300f, 80f, top = false, bottom = false, corner = corner, stroke = stroke)
        assertTrue(middle.top + corner + stroke / 2 <= 0f)
        assertTrue(middle.bottom - corner - stroke / 2 >= 80f)
    }

    // ── 開いた額の舞台 ─────────────────────────────────────────────

    @Test
    fun `高い窓では舞台はモックどおりの高さ`() {
        assertEquals(CRYSTAL_DETAIL_STAGE_FULL, crystalDetailStageHeight(472f))
        assertEquals(CRYSTAL_DETAIL_STAGE_FULL, crystalDetailStageHeight(900f))
    }

    /** 下端の宝石を押すと押した段を上端へ送るので、段・舞台・1文の頭が見えている高さに収まる。 */
    @Test
    fun `低い窓では段と舞台と1文の頭が見えている高さに収まる`() {
        listOf(280f, 312f, 360f, 420f).forEach { viewport ->
            val stage = crystalDetailStageHeight(viewport)
            assertTrue("見えている高さ $viewport で舞台 $stage", 76f + 8f + stage + 96f <= viewport)
            assertTrue(stage < CRYSTAL_DETAIL_STAGE_FULL)
        }
    }

    @Test
    fun `とても低い窓でも舞台は下限より縮めない`() {
        assertEquals(CRYSTAL_DETAIL_STAGE_MIN, crystalDetailStageHeight(120f))
    }
}
