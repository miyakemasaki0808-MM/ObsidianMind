package com.example.newproject.ui.screen

import com.example.newproject.ui.theme.CrystalNightText
import com.example.newproject.ui.component.shrinkClickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newproject.model.Crystal
import com.example.newproject.model.NoteField
import com.example.newproject.ui.CRYSTAL_GEM_HEIGHT
import com.example.newproject.ui.CRYSTAL_GEM_MIDLINE
import com.example.newproject.ui.CRYSTAL_GEM_WIDTH
import com.example.newproject.ui.CRYSTAL_MONTH_HEADING_MIN_DP
import com.example.newproject.ui.CRYSTAL_SHELF_CELL_MIN_DP
import com.example.newproject.ui.CRYSTAL_NO_FIELD_LABEL
import com.example.newproject.ui.CrystalFormationFrame
import com.example.newproject.ui.CrystalFormationStage
import com.example.newproject.ui.CrystalGalleryClock
import com.example.newproject.ui.CrystalGemCacheKey
import com.example.newproject.ui.CrystalGemCacheMemo
import com.example.newproject.ui.CrystalGemCrownBrightGlint
import com.example.newproject.ui.CrystalGemFacets
import com.example.newproject.ui.CrystalGemGirdleEdge
import com.example.newproject.ui.CrystalGemInnerRidges
import com.example.newproject.ui.CrystalGemLeftCrownRimEdge
import com.example.newproject.ui.CrystalGemOutline
import com.example.newproject.ui.CrystalGemPrimarySpecular
import com.example.newproject.ui.CrystalGemRightPavilionRimEdge
import com.example.newproject.ui.CrystalGemSecondarySpecular
import com.example.newproject.ui.CrystalGemSparkles
import com.example.newproject.ui.CrystalGemTableEdge
import com.example.newproject.ui.CrystalSweepBand
import com.example.newproject.ui.GemSide
import com.example.newproject.ui.crystalCaseFrame
import com.example.newproject.ui.crystalCaseSweepBand
import com.example.newproject.ui.crystalDayLabel
import com.example.newproject.ui.crystalDetailSparkleIntensity
import com.example.newproject.ui.crystalGemDescription
import com.example.newproject.ui.crystalGemStreak
import com.example.newproject.ui.crystalGemStreakBlades
import com.example.newproject.ui.crystalShelfSparkleIntensity
import com.example.newproject.ui.crystalStablePhase
import com.example.newproject.ui.gemGlowRegions
import com.example.newproject.ui.theme.CrystalCaseFaceBottom
import com.example.newproject.ui.theme.CrystalCaseFaceTop
import com.example.newproject.ui.theme.CrystalCaseGleam
import com.example.newproject.ui.theme.CrystalCaseHeadingLine
import com.example.newproject.ui.theme.CrystalCaseRim
import com.example.newproject.ui.theme.CrystalGemShades
import com.example.newproject.ui.theme.CrystalNightGround
import com.example.newproject.ui.theme.CrystalNightHeading
import com.example.newproject.ui.theme.CrystalNightTextMuted
import com.example.newproject.ui.theme.CrystalSelectedCell
import com.example.newproject.ui.theme.DarkCrystalGemShades
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.max

// 結晶の展示室の部品（→ docs/dev/features/crystal_gallery.md §5）。並べ方は `crystalShelf` が決め、ここは描くだけ。

/** ガラスのケースの角の丸み。 */
internal val CrystalCaseCorner = 14.dp

/** ケースの中の左右の余白。1段の宝石の数は、この内側の幅で決める（→ `crystalShelfColumns`）。 */
internal val CrystalShelfInnerPadding = 10.dp

/** 一覧の宝石の色。地が常に暗いので、テーマに関わらずダークの組（→ crystal_gallery 判断3）。 */
internal val CrystalNightGemShades: CrystalGemShades = DarkCrystalGemShades

/** 棚の宝石の左右の境に引く線の色。できた瞬間の欠片も同じ線で描く。 */
internal val CrystalShelfGemSeam: Color = CrystalNightGround.copy(alpha = 0.5f)

/** 宝石に載せる星の種類。棚の宝石は2つ、開いた額の大きな宝石はテーブル角に1つだけ置く。 */
internal enum class GemSparkleKind { None, Shelf, Detail }

/** 一覧の窓の位置と高さ。ケースの区切りどうしで斜めの光の帯をつなぐ基準座標に使う（組み直しを起こさないただの入れ物）。 */
internal class CrystalViewportAnchor {
    var topInWindow: Float = 0f
    var heightPx: Float = 0f
}

private const val SPARKLE_PHASE_SALT = 101
private const val STREAK_PHASE_SALT = 202

/** 宝石1個分の静止描画キャッシュ。寸法・分野・継ぎ目色が変わらない間はパスとブラシを1度だけ組み立てて再利用する。 */
private class CrystalGemStaticCache(
    val unit: Float,
    val outlinePath: Path,
    val facetDraws: List<Pair<Path, Color>>,
    val depthBrush: Brush,
    val primarySpecularPath: Path,
    val primarySpecularBrush: Brush,
    val secondarySpecularPath: Path,
    val crownBrightGlintPath: Path,
    val ridgeLines: List<CachedGemLine>,
    val outerLines: List<CachedGemLine>,
    val caustics: List<CachedCausticRegion>
)

private class CachedGemLine(
    val start: Offset,
    val end: Offset,
    val color: Color,
    val strokeWidth: Float
)

private class CachedCausticRegion(
    val clipLeft: Float?,
    val clipRight: Float?,
    val coreCenter: Offset,
    val coreRadius: Float,
    val coreBrush: Brush,
    val bounceCenter: Offset,
    val bounceRadius: Float,
    val bounceBrush: Brush
)

private fun buildCrystalGemStaticCache(
    size: Size,
    fields: List<NoteField>,
    shades: CrystalGemShades,
    seam: Color
): CrystalGemStaticCache {
    val left = shades.shadesOf(fields.getOrNull(0))
    val right = shades.shadesOf(fields.getOrNull(1) ?: fields.getOrNull(0))
    val split = fields.size > 1
    val unit = size.width / CRYSTAL_GEM_WIDTH

    val outlinePath = gemPath(CrystalGemOutline, unit)
    val facetDraws = CrystalGemFacets.map { facet ->
        val color = if (facet.side == GemSide.Left) left[facet.shade] else right[facet.shade]
        gemPath(facet.points, unit) to color
    }
    val depthBrush = Brush.linearGradient(
        0f to Color.Transparent,
        0.45f to CrystalNightGround.copy(alpha = 0.24f),
        0.72f to CrystalNightGround.copy(alpha = 0.34f),
        1f to CrystalNightGround.copy(alpha = 0.10f),
        start = Offset(0f, 4f * unit),
        end = Offset(size.width, 38f * unit)
    )
    val primarySpecularPath = gemPath(CrystalGemPrimarySpecular, unit)
    val primarySpecularBrush = Brush.linearGradient(
        0f to Color.White.copy(alpha = 0.62f),
        0.52f to Color.White.copy(alpha = 0.24f),
        1f to Color.White.copy(alpha = 0.03f),
        start = Offset(6f * unit, 4f * unit),
        end = Offset(18f * unit, 20f * unit)
    )
    val secondarySpecularPath = gemPath(CrystalGemSecondarySpecular, unit)
    val crownBrightGlintPath = gemPath(CrystalGemCrownBrightGlint, unit)

    val ridgeWidth = max(0.45f, 0.42f * unit)
    val ridgeLines = CrystalGemInnerRidges.map { ridge ->
        CachedGemLine(
            start = Offset(ridge.from.first * unit, ridge.from.second * unit),
            end = Offset(ridge.to.first * unit, ridge.to.second * unit),
            color = Color.White.copy(alpha = ridge.alpha),
            strokeWidth = ridgeWidth
        )
    }

    fun edgeLine(edge: Pair<Pair<Float, Float>, Pair<Float, Float>>, color: Color, width: Float): CachedGemLine =
        CachedGemLine(
            start = Offset(edge.first.first * unit, edge.first.second * unit),
            end = Offset(edge.second.first * unit, edge.second.second * unit),
            color = color,
            strokeWidth = width * unit
        )

    val outerLines = buildList {
        add(edgeLine(CrystalGemGirdleEdge, Color.White.copy(alpha = 0.52f), 0.6f))
        add(edgeLine(CrystalGemTableEdge, Color.White.copy(alpha = 0.92f), 0.85f))
        add(edgeLine(CrystalGemLeftCrownRimEdge, Color.White.copy(alpha = 0.68f), 0.65f))
        add(edgeLine(CrystalGemRightPavilionRimEdge, Color.White.copy(alpha = 0.30f), 0.55f))
        if (split) {
            add(
                CachedGemLine(
                    start = Offset(CRYSTAL_GEM_MIDLINE * unit, 4.4f * unit),
                    end = Offset(CRYSTAL_GEM_MIDLINE * unit, 37.6f * unit),
                    color = seam,
                    strokeWidth = 0.9f * unit
                )
            )
        }
    }

    val coreCenter = Offset(22f * unit, 28f * unit)
    val coreRadius = 15f * unit
    val bounceCenter = Offset(26f * unit, 24f * unit)
    val bounceRadius = 9f * unit
    val caustics = gemGlowRegions(
        fieldCount = fields.size,
        centerX = CRYSTAL_GEM_MIDLINE * unit,
        centerY = size.height / 2f,
        radiusX = size.width,
        radiusY = size.height
    ).map { region ->
        val sideShades = if (region.side == GemSide.Right) right else left
        val bright = sideShades[0]
        val base = sideShades[2]
        CachedCausticRegion(
            clipLeft = if (region.side == null) null else region.left,
            clipRight = if (region.side == null) null else region.right,
            coreCenter = coreCenter,
            coreRadius = coreRadius,
            coreBrush = Brush.radialGradient(
                0f to bright.copy(alpha = 0.52f),
                0.45f to base.copy(alpha = 0.24f),
                1f to base.copy(alpha = 0f),
                center = coreCenter,
                radius = coreRadius
            ),
            bounceCenter = bounceCenter,
            bounceRadius = bounceRadius,
            bounceBrush = Brush.radialGradient(
                0f to Color.White.copy(alpha = 0.26f),
                0.5f to bright.copy(alpha = 0.16f),
                1f to Color.Transparent,
                center = bounceCenter,
                radius = bounceRadius
            )
        )
    }

    return CrystalGemStaticCache(
        unit = unit,
        outlinePath = outlinePath,
        facetDraws = facetDraws,
        depthBrush = depthBrush,
        primarySpecularPath = primarySpecularPath,
        primarySpecularBrush = primarySpecularBrush,
        secondarySpecularPath = secondarySpecularPath,
        crownBrightGlintPath = crownBrightGlintPath,
        ridgeLines = ridgeLines,
        outerLines = outerLines,
        caustics = caustics
    )
}

/**
 * 宝石1つ（16面の切り子＋内部透過・鏡面反射）。[fields] の1つ目で左8面、2つ目で右8面を塗り、1つなら両方、空なら灰色にする。
 * **混ぜない** — 6分野は色相を等間隔に置いたので、2色の中間が別の分野の色相になる（→ reflect_crystal.md 判断11）。
 * 静止形状のパスとブラシは [CrystalGemCacheMemo] と `drawWithCache` で保持し、時計 [readClock] は動く層（光の筋・星）だけで読む。
 * できた瞬間の途中（[formingFrame]）では、止まった時計の筋と星を伏せ、最後に通る光の筋だけを描く。
 * 読み上げは持たない（押せる枠が持つ）。
 */
@Composable
internal fun CrystalGem(
    fields: List<NoteField>,
    shades: CrystalGemShades,
    seam: Color,
    modifier: Modifier = Modifier,
    width: Dp = 40.dp,
    sparkleKind: GemSparkleKind = GemSparkleKind.None,
    phaseKey: String = "",
    readClock: (() -> CrystalGalleryClock)? = null,
    formingFrame: (() -> CrystalFormationFrame?)? = null,
    onStaticPathsBuilt: (() -> Unit)? = null,
    onDynamicDrawn: ((sparkle: Float, streakProgress: Float) -> Unit)? = null
) {
    val staticMemo = remember(shades) { CrystalGemCacheMemo<CrystalGemStaticCache>() }
    val sparkleOffset = crystalStablePhase(phaseKey, salt = SPARKLE_PHASE_SALT)
    val streakOffset = crystalStablePhase(phaseKey, salt = STREAK_PHASE_SALT)

    Spacer(
        modifier = modifier
            .size(width = width, height = width * CRYSTAL_GEM_HEIGHT / CRYSTAL_GEM_WIDTH)
            .drawWithCache {
                val key = CrystalGemCacheKey(size.width, size.height, fields, seam.value)
                val cache = staticMemo.getOrBuild(key) {
                    onStaticPathsBuilt?.invoke()
                    buildCrystalGemStaticCache(size, fields, shades, seam)
                }
                val scratchPath = Path()
                onDrawBehind {
                    drawCrystalGemStaticBody(cache)
                    val clock = readClock?.invoke()
                    drawCrystalGemDynamicOverlay(
                        clock = clock,
                        forming = formingFrame?.invoke(),
                        cache = cache,
                        scratchPath = scratchPath,
                        sparkleKind = sparkleKind,
                        sparkleOffset = sparkleOffset,
                        streakOffset = streakOffset,
                        onDynamicDrawn = onDynamicDrawn
                    )
                }
            }
    )
}

private fun DrawScope.drawCrystalGemStaticBody(cache: CrystalGemStaticCache) {
    cache.facetDraws.forEach { (path, color) -> drawPath(path, color) }

    clipPath(cache.outlinePath) {
        drawRect(cache.depthBrush)
        cache.caustics.forEach { caustic ->
            if (caustic.clipLeft == null || caustic.clipRight == null) {
                drawCircle(caustic.coreBrush, radius = caustic.coreRadius, center = caustic.coreCenter, blendMode = BlendMode.Plus)
                drawCircle(caustic.bounceBrush, radius = caustic.bounceRadius, center = caustic.bounceCenter, blendMode = BlendMode.Plus)
            } else {
                clipRect(left = caustic.clipLeft, top = 0f, right = caustic.clipRight, bottom = size.height) {
                    drawCircle(caustic.coreBrush, radius = caustic.coreRadius, center = caustic.coreCenter, blendMode = BlendMode.Plus)
                    drawCircle(caustic.bounceBrush, radius = caustic.bounceRadius, center = caustic.bounceCenter, blendMode = BlendMode.Plus)
                }
            }
        }
        drawPath(cache.primarySpecularPath, cache.primarySpecularBrush)
        drawPath(cache.secondarySpecularPath, Color.White.copy(alpha = 0.28f))
        drawPath(cache.crownBrightGlintPath, Color.White.copy(alpha = 0.32f))
        cache.ridgeLines.forEach { line ->
            drawLine(line.color, line.start, line.end, strokeWidth = line.strokeWidth)
        }
    }
}

/** 収まった宝石の外縁と、2分野の境の線。 */
private fun DrawScope.drawCrystalGemEdges(cache: CrystalGemStaticCache) {
    cache.outerLines.forEach { line ->
        drawLine(line.color, line.start, line.end, strokeWidth = line.strokeWidth)
    }
}

/** 動く光を載せない宝石1つを、左右に割って描くための入れ物。できた瞬間の欠片が、収まった宝石と同じ形と光沢を引く。 */
internal class CrystalGemHalves(size: Size, fields: List<NoteField>, shades: CrystalGemShades, seam: Color) {
    private val cache = buildCrystalGemStaticCache(size, fields, shades, seam)
    private val around = Rect(Offset.Zero, size).inflate(2f * cache.unit)

    /** 左右を分ける x。整数の画素に置く — 画素の途中だと、並べたときに境の列だけ二重に塗られる。 */
    private val split = floor(size.width / 2 + 0.5f)
    private val left = Path().apply { addRect(Rect(around.left, around.top, split, around.bottom)) }
    private val right = Path().apply { addRect(Rect(split, around.top, around.right, around.bottom)) }
    private val fade = Paint()

    /**
     * [side] の半分を [scope] へ描く。左右を同じ場所に描くと、収まった宝石と同じ画素になる。
     * 透かすときは半分をまとめて透かす（面と光沢を1つずつ透かすと、重なった所だけ濃くなる）。
     * 傾けても切り口が滑らかになるよう、四角ではなくパスで切る。
     */
    fun draw(scope: DrawScope, side: GemSide, alpha: Float) = with(scope) {
        val canvas = drawContext.canvas
        if (alpha < 1f) canvas.saveLayer(around, fade.apply { this.alpha = alpha })
        clipPath(if (side == GemSide.Left) left else right) {
            drawCrystalGemStaticBody(cache)
            drawCrystalGemEdges(cache)
        }
        if (alpha < 1f) canvas.restore()
    }
}

private fun DrawScope.drawCrystalGemDynamicOverlay(
    clock: CrystalGalleryClock?,
    forming: CrystalFormationFrame?,
    cache: CrystalGemStaticCache,
    scratchPath: Path,
    sparkleKind: GemSparkleKind,
    sparkleOffset: Float,
    streakOffset: Float,
    onDynamicDrawn: ((sparkle: Float, streakProgress: Float) -> Unit)? = null
) {
    val unit = cache.unit
    val ownLight = forming?.ownLightAlpha ?: 1f
    var drawnStreakProgress = -1f
    if (clock != null && clock.animatorsEnabled) {
        crystalGemStreak(clock, streakOffset)?.let { streak ->
            drawnStreakProgress = streak.progress
            clipPath(cache.outlinePath) {
                drawGemLightStreak(streak.copy(intensity = streak.intensity * ownLight), scratchPath)
            }
        }
    }
    forming?.sweep?.let { sweep -> clipPath(cache.outlinePath) { drawGemLightStreak(sweep, scratchPath) } }

    // 外縁と2分野の境界線は光の筋の上・星の下に重ね、ピーク時にも暗い境界線が白く潰れないようにする。
    drawCrystalGemEdges(cache)

    var drawnSparkle = 0f
    when (sparkleKind) {
        GemSparkleKind.None -> Unit
        GemSparkleKind.Shelf -> if (clock == null || !clock.animatorsEnabled) {
            drawnSparkle = 0.55f
            CrystalGemSparkles.forEach { (x, y) ->
                drawSparkle(Offset(x * unit, y * unit), 5.5f * unit, Color.White.copy(alpha = 0.55f), scratchPath)
            }
        } else {
            CrystalGemSparkles.forEachIndexed { idx, (x, y) ->
                val k = crystalShelfSparkleIntensity(clock, sparkleOffset, idx) * ownLight
                if (k > drawnSparkle) drawnSparkle = k
                if (k > 0.01f) {
                    drawSparkle(Offset(x * unit, y * unit), (2.2f + 4.8f * k) * unit, Color.White.copy(alpha = 0.85f * k), scratchPath)
                }
            }
        }

        GemSparkleKind.Detail -> {
            val (x, y) = CrystalGemSparkles.first()
            if (clock == null || !clock.animatorsEnabled) {
                drawnSparkle = 0.85f
                drawSparkle(Offset(x * unit, y * unit), 11f * unit, Color.White.copy(alpha = 0.85f), scratchPath)
            } else {
                val k = crystalDetailSparkleIntensity(clock, sparkleOffset)
                drawnSparkle = k
                drawSparkle(Offset(x * unit, y * unit), (6.5f + 6.0f * k) * unit, Color.White.copy(alpha = 0.92f * k), scratchPath)
            }
        }
    }
    onDynamicDrawn?.invoke(drawnSparkle, drawnStreakProgress)
}

/** 宝石の切り子面を左から右へ走る2本の鋭い光の筋（5.5秒周期）。作業用 [scratchPath] を巻き戻して再利用する。 */
private fun DrawScope.drawGemLightStreak(
    streak: com.example.newproject.ui.CrystalGemStreak,
    scratchPath: Path
) {
    crystalGemStreakBlades(size.width, size.height, streak).forEach { blade ->
        val brush = Brush.linearGradient(
            0f to Color.Transparent,
            0.5f to Color.White.copy(alpha = blade.peakAlpha),
            1f to Color.Transparent,
            start = Offset(blade.gradientStartX, blade.gradientStartY),
            end = Offset(blade.gradientEndX, blade.gradientEndY)
        )
        scratchPath.rewind()
        scratchPath.moveTo(blade.topCenterX - blade.halfWidth, 0f)
        scratchPath.lineTo(blade.topCenterX + blade.halfWidth, 0f)
        scratchPath.lineTo(blade.bottomCenterX + blade.halfWidth, blade.height)
        scratchPath.lineTo(blade.bottomCenterX - blade.halfWidth, blade.height)
        scratchPath.close()
        drawPath(scratchPath, brush, blendMode = BlendMode.Plus)
    }
}

private fun gemPath(points: List<Pair<Float, Float>>, unit: Float): Path = Path().apply {
    points.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x * unit, y * unit) else lineTo(x * unit, y * unit) }
    close()
}

/** 4方向の星。中心から [radius] まで伸びる細い十字の光。[scratchPath] が渡されたら巻き戻して再利用する。 */
internal fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color, scratchPath: Path? = null) {
    val waist = radius * 0.15f
    val path = (scratchPath?.apply { rewind() } ?: Path()).apply {
        moveTo(center.x, center.y - radius)
        lineTo(center.x + waist, center.y - waist)
        lineTo(center.x + radius, center.y)
        lineTo(center.x + waist, center.y + waist)
        lineTo(center.x, center.y + radius)
        lineTo(center.x - waist, center.y + waist)
        lineTo(center.x - radius, center.y)
        lineTo(center.x - waist, center.y - waist)
        close()
    }
    drawPath(path, color)
}

/**
 * 宝石の色の淡い光（台座・後光）。描く範囲は [gemGlowRegions] が決める — 描く箱の四辺では切らず、
 * **2分野なら左半分を1つ目、右半分を2つ目の色で描き、境で重ねない**（加算の光を重ねると、境に別の分野の色相が出る → crystal_gallery 判断4）。
 * 光は呼び出し側の箱の外まで描くので、はみ出させたくない面は呼び出し側で切る。
 */
internal fun DrawScope.drawGemGlow(
    fields: List<NoteField>,
    shades: CrystalGemShades,
    center: Offset,
    radiusX: Float,
    radiusY: Float,
    alpha: Float
) {
    val left = shades.base.color(fields.getOrNull(0))
    val right = shades.base.color(fields.getOrNull(1) ?: fields.getOrNull(0))
    fun glow(color: Color) {
        val brush = Brush.radialGradient(listOf(color.copy(alpha = alpha), color.copy(alpha = 0f)), center = center, radius = radiusX)
        // 楕円の光は、円の光を縦に縮めて描く。
        scale(scaleX = 1f, scaleY = radiusY / radiusX, pivot = center) {
            drawCircle(brush, radius = radiusX, center = center, blendMode = BlendMode.Plus)
        }
    }
    gemGlowRegions(fields.size, center.x, center.y, radiusX, radiusY).forEach { region ->
        val color = if (region.side == GemSide.Right) right else left
        if (region.side == null) {
            glow(color)
        } else {
            clipRect(left = region.left, top = region.top, right = region.right, bottom = region.bottom) { glow(color) }
        }
    }
}

/** 一覧の上の凡例。宝石の色は分野を表すので、**色以外の手がかり**（1.4.1）として分野名を並べる。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CrystalShelfLegend(modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        (NoteField.entries.map { it to it.label } + (null to CRYSTAL_NO_FIELD_LABEL)).forEach { (field, label) ->
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CrystalFieldDot(field)
                Text(text = label, fontSize = 11.sp, color = CrystalNightTextMuted)
            }
        }
    }
}

/** 分野の色の点（8dp）と、同じ色の淡い光。凡例と額の分野の並びが使う。 */
@Composable
internal fun CrystalFieldDot(field: NoteField?, modifier: Modifier = Modifier) {
    val color = CrystalNightGemShades.base.color(field)
    Canvas(modifier = modifier.size(8.dp)) {
        drawCircle(
            Brush.radialGradient(listOf(color.copy(alpha = 0.7f), color.copy(alpha = 0f)), center = center, radius = size.minDimension),
            radius = size.minDimension,
            blendMode = BlendMode.Plus
        )
        drawCircle(color, radius = size.minDimension / 2)
    }
}

/** 月の見出し。小さな菱形・「2026年11月 · 9」・右へ消えていく銀の線。 */
@Composable
internal fun CrystalMonthHeading(text: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = CRYSTAL_MONTH_HEADING_MIN_DP.dp)
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(modifier = Modifier.size(8.dp)) {
            val path = Path().apply {
                moveTo(size.width / 2, 0f)
                lineTo(size.width, size.height / 2)
                lineTo(size.width / 2, size.height)
                lineTo(0f, size.height / 2)
                close()
            }
            drawPath(path, Color(0xFFC9D6F2).copy(alpha = 0.7f))
        }
        Text(text = text, fontSize = 13.sp, letterSpacing = 0.8.sp, color = CrystalNightHeading)
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(Brush.horizontalGradient(listOf(CrystalCaseHeadingLine, Color.Transparent)))
        )
    }
}

/**
 * 宝石の1段。[columns] 個の枠に左から置き、足りない分は空ける（月の終わりの段は欠けたまま）。
 * 宝石を押すと [onToggle] にその結晶を渡す。開いている宝石の枠には淡い面を敷く。
 * できたばかりの宝石は、動き出すまで日だけを見せ、[formation] の形に合わせて現す（後ろの欠片と輪は `crystalFormationBackdrop`）。
 */
@Composable
internal fun CrystalShelfRow(
    crystals: List<Crystal>,
    columns: Int,
    opened: String?,
    fieldsOf: (Crystal) -> List<NoteField>,
    readClock: () -> CrystalGalleryClock,
    formation: CrystalFormationStage,
    onToggle: (Crystal) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = CrystalShelfInnerPadding),
        horizontalArrangement = Arrangement.spacedBy(CrystalShelfCellGap)
    ) {
        repeat(columns) { i ->
            val crystal = crystals.getOrNull(i)
            if (crystal == null) {
                Spacer(modifier = Modifier.weight(1f))
            } else {
                val isOpen = crystal.fileName == opened
                val fields = fieldsOf(crystal)
                val forming = formation.isForming(crystal.fileName)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = CRYSTAL_SHELF_CELL_MIN_DP.dp)
                        .background(if (isOpen) CrystalSelectedCell else Color.Transparent, RoundedCornerShape(10.dp))
                        .semantics(mergeDescendants = true) {
                            contentDescription = crystalGemDescription(crystal.createdAt, fields)
                            stateDescription = if (isOpen) "開いています" else "閉じています"
                        }
                        .shrinkClickable(role = Role.Button, ring = CrystalNightText) { onToggle(crystal) }
                        .padding(top = CrystalShelfGemTop, bottom = 6.dp)
                ) {
                    CrystalGem(
                        fields = fields,
                        shades = CrystalNightGemShades,
                        seam = CrystalShelfGemSeam,
                        width = CrystalShelfGemWidth,
                        sparkleKind = GemSparkleKind.Shelf,
                        phaseKey = crystal.fileName,
                        readClock = readClock,
                        formingFrame = if (forming) ({ formation.frameOf(crystal.fileName) }) else null,
                        modifier = Modifier
                            .then(if (forming) Modifier.crystalFormationGem { formation.frameOf(crystal.fileName) } else Modifier)
                            .drawBehind {
                                val shown = if (forming) formation.frameOf(crystal.fileName)?.lightAlpha ?: 1f else 1f
                                drawGemGlow(fields, CrystalNightGemShades, center, size.width * 0.7f, size.height * 0.7f, alpha = 0.32f * shown)
                            }
                    )
                    // 台座。宝石1つずつには輪郭線を付けず、色の淡い光を敷く（→ crystal_gallery 判断5）。
                    Canvas(modifier = Modifier.size(width = 38.dp, height = 9.dp).clearAndSetSemantics {}) {
                        val shown = if (forming) formation.frameOf(crystal.fileName)?.lightAlpha ?: 1f else 1f
                        drawGemGlow(fields, CrystalNightGemShades, Offset(size.width / 2, 0.5f * size.height), size.width / 2, size.height / 2, alpha = 0.45f * shown)
                    }
                    Text(
                        text = crystalDayLabel(crystal.createdAt),
                        fontSize = 11.sp,
                        color = CrystalNightTextMuted,
                        modifier = Modifier.clearAndSetSemantics {}
                    )
                }
            }
        }
    }
}

/**
 * ガラスのケースの1区切り。月の見出しが上端、最後の段か中身が下端で、そこだけ角を丸め、縁の銀の線を閉じる。
 * 区切りどうしの境に線を出さないため、角の丸い枠を区切りの外まで伸ばして描き、区切りの中だけを残す（枠は `crystalCaseFrame`）。
 *
 * 棚をよぎる光（11秒周期）は、描画の瞬間の窓内 y 座標を [viewportAnchor] と突き合わせて傾きをそろえることで、
 * 区切りの境で帯がずれずケース全体で1本につながる。[foregroundSweep] が真の区切り（見出し・宝石の段）ではガラス前面（宝石の手前）に通し、
 * 偽の区切り（開いた額の段）では額の下のケース面だけに描いて額の文字と大きな宝石には被せない。
 */
internal fun Modifier.crystalCaseSegment(
    top: Boolean,
    bottom: Boolean,
    viewportAnchor: CrystalViewportAnchor? = null,
    readClock: (() -> CrystalGalleryClock)? = null,
    foregroundSweep: Boolean = true
): Modifier = this then CrystalCaseSegmentElement(
    top = top,
    bottom = bottom,
    viewportAnchor = viewportAnchor,
    readClock = readClock,
    foregroundSweep = foregroundSweep
)

private data class CrystalCaseSegmentElement(
    val top: Boolean,
    val bottom: Boolean,
    val viewportAnchor: CrystalViewportAnchor?,
    val readClock: (() -> CrystalGalleryClock)?,
    val foregroundSweep: Boolean
) : ModifierNodeElement<CrystalCaseSegmentNode>() {
    override fun create(): CrystalCaseSegmentNode =
        CrystalCaseSegmentNode(top, bottom, viewportAnchor, readClock, foregroundSweep)

    override fun update(node: CrystalCaseSegmentNode) {
        node.top = top
        node.bottom = bottom
        node.viewportAnchor = viewportAnchor
        node.readClock = readClock
        node.foregroundSweep = foregroundSweep
    }
}

private class CrystalCaseSegmentNode(
    var top: Boolean,
    var bottom: Boolean,
    var viewportAnchor: CrystalViewportAnchor?,
    var readClock: (() -> CrystalGalleryClock)?,
    var foregroundSweep: Boolean
) : Modifier.Node(), DrawModifierNode {

    override fun ContentDrawScope.draw() {
        val corner = CrystalCaseCorner.toPx()
        val stroke = 1.dp.toPx()
        val frame = crystalCaseFrame(size.width, size.height, top, bottom, corner, stroke)
        val rect = RoundRect(frame.left, frame.top, frame.right, frame.bottom, CornerRadius(corner))
        val path = Path().apply { addRoundRect(rect) }
        val middle = Color.White.copy(alpha = (CrystalCaseFaceTop.alpha + CrystalCaseFaceBottom.alpha) / 2)
        val face = when {
            top && bottom -> Brush.verticalGradient(listOf(CrystalCaseFaceTop, CrystalCaseFaceBottom))
            top -> Brush.verticalGradient(listOf(CrystalCaseFaceTop, middle))
            bottom -> Brush.verticalGradient(listOf(middle, CrystalCaseFaceBottom))
            else -> Brush.verticalGradient(listOf(middle, middle))
        }

        val clock = readClock?.invoke()
        val anchor = viewportAnchor
        val coords = if (node.isAttached) requireLayoutCoordinates().takeIf { it.isAttached } else null
        val sweepBand = if (clock != null && anchor != null && coords != null) {
            val segmentY = coords.positionInWindow().y - anchor.topInWindow
            crystalCaseSweepBand(
                clock = clock,
                caseWidth = size.width,
                viewportHeight = anchor.heightPx,
                segmentYInViewport = segmentY,
                segmentHeight = size.height
            )
        } else {
            null
        }

        clipRect {
            drawPath(path, face)
            if (!foregroundSweep && sweepBand != null) {
                clipPath(path) { drawCaseSweepBand(sweepBand) }
            }
            drawPath(path, CrystalCaseRim, style = Stroke(width = stroke))
            if (top) {
                // 上端の映り込み。縁の線のすぐ内側に置き、縁と重ねない。
                val y = frame.top + stroke
                drawLine(CrystalCaseGleam, Offset(corner, y), Offset(size.width - corner, y), strokeWidth = stroke)
            }
        }

        drawContent()

        if (foregroundSweep && sweepBand != null) {
            clipRect {
                clipPath(path) { drawCaseSweepBand(sweepBand) }
            }
        }
    }
}

private fun DrawScope.drawCaseSweepBand(band: CrystalSweepBand) {
    val norm = hypot(1f, band.slope)
    val nx = 1f / norm
    val ny = -band.slope / norm
    val midX = (band.topCenterX + band.bottomCenterX) / 2f
    val midY = size.height / 2f
    val brush = Brush.linearGradient(
        0f to Color.Transparent,
        0.5f to Color.White.copy(alpha = band.peakAlpha),
        1f to Color.Transparent,
        start = Offset(midX - nx * band.halfWidth, midY - ny * band.halfWidth),
        end = Offset(midX + nx * band.halfWidth, midY + ny * band.halfWidth)
    )
    val reach = band.halfWidth * 1.3f
    val bandPath = Path().apply {
        moveTo(band.topCenterX - reach, 0f)
        lineTo(band.topCenterX + reach, 0f)
        lineTo(band.bottomCenterX + reach, size.height)
        lineTo(band.bottomCenterX - reach, size.height)
        close()
    }
    drawPath(bandPath, brush)
}
