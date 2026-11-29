package com.example.newproject.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 宝石の光を描く範囲（→ docs/dev/features/crystal_gallery.md 判断4）。 */
class CrystalGlowRegionTest {

    @Test
    fun `光は描く箱の四辺で切らず、楕円の外接の範囲まで伸びる`() {
        // 宝石の箱は 40×36 で、光の半径はそれより大きい。
        val (left, right) = gemGlowRegions(fieldCount = 2, centerX = 20f, centerY = 18f, radiusX = 28f, radiusY = 25f)
        assertEquals(-8f, left.left)
        assertEquals(48f, right.right)
        listOf(left, right).forEach {
            assertEquals(-7f, it.top)
            assertEquals(43f, it.bottom)
        }
    }

    @Test
    fun `1分野と分野なしは左右に分けない`() {
        listOf(0, 1).forEach { count ->
            val regions = gemGlowRegions(fieldCount = count, centerX = 20f, centerY = 18f, radiusX = 28f, radiusY = 25f)
            assertEquals(1, regions.size)
            assertNull(regions.single().side)
            assertEquals(-8f, regions.single().left)
            assertEquals(48f, regions.single().right)
        }
    }

    /** 境が画素の途中だと、その1列に左右の光が半分ずつ重なる。 */
    @Test
    fun `2分野の境は整数の画素にそろい、左右で同じ値になる`() {
        val (left, right) = gemGlowRegions(fieldCount = 2, centerX = 52.5f, centerY = 4.5f, radiusX = 52.5f, radiusY = 4.5f)
        assertEquals(GemSide.Left, left.side)
        assertEquals(GemSide.Right, right.side)
        assertEquals(53f, left.right)
        assertEquals(53f, right.left)
    }
}
