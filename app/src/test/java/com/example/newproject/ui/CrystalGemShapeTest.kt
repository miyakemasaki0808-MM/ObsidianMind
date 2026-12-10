package com.example.newproject.ui

import com.example.newproject.ui.theme.CRYSTAL_GEM_SHADE_STEPS
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/** 宝石の16面の切り子（→ docs/dev/features/crystal_gallery.md §5.4）。 */
class CrystalGemShapeTest {

    @Test
    fun `切り子は16面で左右8面ずつ`() {
        assertEquals(16, CrystalGemFacets.size)
        assertEquals(8, CrystalGemFacets.count { it.side == GemSide.Left })
        assertEquals(8, CrystalGemFacets.count { it.side == GemSide.Right })
    }

    /** **境をまたぐ面が無い。** またぐと、2分野の宝石の1つの面に2色が乗る（混ぜない → reflect_crystal 判断11）。 */
    @Test
    fun `左の面は境より左に、右の面は境より右に収まる`() {
        CrystalGemFacets.forEach { facet ->
            facet.points.forEach { (x, _) ->
                when (facet.side) {
                    GemSide.Left -> assertTrue("左の面が境を越えています: $x", x <= CRYSTAL_GEM_MIDLINE)
                    GemSide.Right -> assertTrue("右の面が境を越えています: $x", x >= CRYSTAL_GEM_MIDLINE)
                }
            }
        }
    }

    /** 面の面積の和が外形の面積と一致し、どの面も外形の中にある。すき間か重なりがあると、地が透けるか色が濃くなる。 */
    @Test
    fun `面はすき間なく外形を埋める`() {
        val sum = CrystalGemFacets.sumOf { area(it.points) }
        assertEquals(area(CrystalGemOutline), sum, 0.001)
        CrystalGemFacets.forEach { facet ->
            facet.points.forEach { (x, y) ->
                assertTrue(x in 0f..CRYSTAL_GEM_WIDTH && y in 0f..CRYSTAL_GEM_HEIGHT)
            }
        }
    }

    @Test
    fun `明暗の段は用意した段の中にあり、右は左より暗い`() {
        CrystalGemFacets.forEach { assertTrue(it.shade in 0 until CRYSTAL_GEM_SHADE_STEPS) }
        val left = CrystalGemFacets.filter { it.side == GemSide.Left }.map { it.shade }.average()
        val right = CrystalGemFacets.filter { it.side == GemSide.Right }.map { it.shade }.average()
        assertTrue("光は左上から当たるので、右の面の平均は左より暗い段", right > left)
    }

    @Test
    fun `切り子内部の稜線は面の頂点をつなぎ、左上の光を受ける側ほど明るい`() {
        val vertices = CrystalGemFacets.flatMap { it.points }.toSet()
        CrystalGemInnerRidges.forEach { ridge ->
            assertTrue("始点が面の頂点にない: ${ridge.from}", ridge.from in vertices)
            assertTrue("終点が面の頂点にない: ${ridge.to}", ridge.to in vertices)
            assertTrue(ridge.alpha in 0.05f..1.0f)
        }
        val leftCrown = CrystalGemInnerRidges.filter { it.from.first < CRYSTAL_GEM_MIDLINE && it.to.second <= 14f }.map { it.alpha }.average()
        val rightPavilion = CrystalGemInnerRidges.filter { it.from.first > CRYSTAL_GEM_MIDLINE && it.to.second > 14f }.map { it.alpha }.average()
        assertTrue("左上から光が当たるので、左冠の稜線は右下の稜線より明るい", leftCrown > rightPavilion)
    }

    private fun area(points: List<Pair<Float, Float>>): Double {
        var twice = 0.0
        points.indices.forEach { i ->
            val (x1, y1) = points[i]
            val (x2, y2) = points[(i + 1) % points.size]
            twice += x1.toDouble() * y2 - x2.toDouble() * y1
        }
        return abs(twice) / 2
    }
}
