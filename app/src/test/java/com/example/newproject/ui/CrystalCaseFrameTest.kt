package com.example.newproject.ui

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
}
