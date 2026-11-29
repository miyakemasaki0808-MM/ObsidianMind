package com.example.newproject.ui

// 結晶の宝石の形（→ docs/dev/features/crystal_gallery.md §5.4）。座標は幅44・高さ40の箱の中で持ち、描く側が拡大する。
// 描く側はここを読むだけにして、面の割り方と明暗の段を描画の中へ書かない。

/** 宝石の左右。2分野の宝石は、左を1つ目・右を2つ目の分野の色で塗る。**境をまたぐ面を持たない**（混ぜない）。 */
internal enum class GemSide { Left, Right }

/** 宝石の面1つ。[shade] は明暗の段（0 が最も明るい。`CrystalGemShades.shadesOf` の添字）。 */
internal class GemFacet(val side: GemSide, val shade: Int, val points: List<Pair<Float, Float>>)

internal const val CRYSTAL_GEM_WIDTH = 44f
internal const val CRYSTAL_GEM_HEIGHT = 40f

/** 左右の境の x。2分野の宝石は、ここに地の色の細い線を引く。 */
internal const val CRYSTAL_GEM_MIDLINE = 22f

/** 宝石の外形。映り込みはこの形に重ねる。 */
internal val CrystalGemOutline: List<Pair<Float, Float>> = listOf(10f to 4f, 34f to 4f, 42f to 14f, 22f to 38f, 2f to 14f)

/** テーブル（上端）の稜線と、冠と腰の境の稜線。 */
internal val CrystalGemTableEdge: Pair<Pair<Float, Float>, Pair<Float, Float>> = (10f to 4f) to (34f to 4f)
internal val CrystalGemGirdleEdge: Pair<Pair<Float, Float>, Pair<Float, Float>> = (2f to 14f) to (42f to 14f)

/**
 * 16面の切り子。冠（上の帯）を左右5面ずつ、腰から下を左右3面ずつ。光は左上から当たるので、右の面は左より1段暗い。
 * 面はすき間なく外形を埋める（`CrystalGemShapeTest`）。
 */
internal val CrystalGemFacets: List<GemFacet> = listOf(
    // 冠・左
    GemFacet(GemSide.Left, 2, listOf(10f to 4f, 2f to 14f, 9f to 14f)),
    GemFacet(GemSide.Left, 0, listOf(10f to 4f, 9f to 14f, 16f to 4f)),
    GemFacet(GemSide.Left, 1, listOf(16f to 4f, 9f to 14f, 15.5f to 14f)),
    GemFacet(GemSide.Left, 0, listOf(16f to 4f, 15.5f to 14f, 22f to 4f)),
    GemFacet(GemSide.Left, 2, listOf(22f to 4f, 15.5f to 14f, 22f to 14f)),
    // 冠・右
    GemFacet(GemSide.Right, 2, listOf(22f to 4f, 22f to 14f, 28.5f to 14f)),
    GemFacet(GemSide.Right, 1, listOf(22f to 4f, 28.5f to 14f, 28f to 4f)),
    GemFacet(GemSide.Right, 3, listOf(28f to 4f, 28.5f to 14f, 35f to 14f)),
    GemFacet(GemSide.Right, 1, listOf(28f to 4f, 35f to 14f, 34f to 4f)),
    GemFacet(GemSide.Right, 4, listOf(34f to 4f, 35f to 14f, 42f to 14f)),
    // 腰から下・左
    GemFacet(GemSide.Left, 4, listOf(2f to 14f, 9f to 14f, 22f to 38f)),
    GemFacet(GemSide.Left, 3, listOf(9f to 14f, 15.5f to 14f, 22f to 38f)),
    GemFacet(GemSide.Left, 2, listOf(15.5f to 14f, 22f to 14f, 22f to 38f)),
    // 腰から下・右
    GemFacet(GemSide.Right, 3, listOf(22f to 14f, 28.5f to 14f, 22f to 38f)),
    GemFacet(GemSide.Right, 4, listOf(28.5f to 14f, 35f to 14f, 22f to 38f)),
    GemFacet(GemSide.Right, 5, listOf(35f to 14f, 42f to 14f, 22f to 38f))
)

/** 静止したきらめきの位置（宝石の箱の座標）。一覧の宝石の上に2つ置く。 */
internal val CrystalGemSparkles: List<Pair<Float, Float>> = listOf(13f to 6.5f, 36f to 12.5f)
