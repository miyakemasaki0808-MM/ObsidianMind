package com.example.newproject.ui

/** ガラスのケースの1区切りに描く、角の丸い枠の矩形（→ docs/dev/features/crystal_gallery.md §5.3）。 */
internal data class CrystalCaseFrame(val left: Float, val top: Float, val right: Float, val bottom: Float)

/**
 * ケースの1区切りの枠。区切りは自分の箱で切って描くので、
 * **閉じている辺は線の太さの半分だけ内側へ寄せる** — 縁の上に線の中心を置くと、外側の半分が切れて直線だけ細くなる。
 * 開いている辺（隣の区切りへ続く側）は角の丸みと線の太さより外まで伸ばし、境に線も角も出さない。
 */
internal fun crystalCaseFrame(width: Float, height: Float, top: Boolean, bottom: Boolean, corner: Float, stroke: Float): CrystalCaseFrame {
    val half = stroke / 2
    val reach = corner * 2 + stroke
    return CrystalCaseFrame(
        left = half,
        top = if (top) half else -reach,
        right = width - half,
        bottom = if (bottom) height - half else height + reach
    )
}

/** 開いた額の上の、宝石を見せる場の高さ（dp）。窓が高ければこの値（→ docs/dev/features/crystal_gallery.md §5.5）。 */
internal const val CRYSTAL_DETAIL_STAGE_FULL = 250f

/** 低い窓で縮めるときの下限（dp）。これより低いと大きな宝石と魔法陣が見分けられない。 */
internal const val CRYSTAL_DETAIL_STAGE_MIN = 96f

/** 舞台の外に要る高さ（dp）。押した宝石の段（76）・額の上の余白（8）・1文の頭の2行と根拠の行（96）。 */
private const val CRYSTAL_DETAIL_STAGE_OUTSIDE = 76f + 8f + 96f

/**
 * 開いた額の舞台の高さ（dp）。[viewportHeight] は一覧の見えている高さ（dp）。
 * 下端の宝石を押すと押した段を一覧の上端へ送るので、**段・舞台・1文の頭が一覧の中に収まるよう、低い窓では舞台を縮める**
 * （下端の宝石を押すと追加の払いなしで1文が見える → reflect_crystal.md 判断11）。
 */
internal fun crystalDetailStageHeight(viewportHeight: Float): Float =
    (viewportHeight - CRYSTAL_DETAIL_STAGE_OUTSIDE).coerceIn(CRYSTAL_DETAIL_STAGE_MIN, CRYSTAL_DETAIL_STAGE_FULL)
