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
