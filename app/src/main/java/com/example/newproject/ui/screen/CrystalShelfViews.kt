package com.example.newproject.ui.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import com.example.newproject.ui.CRYSTAL_NO_FIELD_LABEL
import com.example.newproject.ui.CrystalGalleryClock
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
import kotlin.math.hypot
import kotlin.math.max

// 結晶の展示室の部品（→ docs/dev/features/crystal_gallery.md §5）。並べ方は `crystalShelf` が決め、ここは描くだけ。

/** ガラスのケースの角の丸み。 */
internal val CrystalCaseCorner = 14.dp

/** ケースの中の左右の余白。1段の宝石の数は、この内側の幅で決める（→ `crystalShelfColumns`）。 */
internal val CrystalShelfInnerPadding = 10.dp

/** 一覧の宝石の色。地が常に暗いので、テーマに関わらずダークの組（→ crystal_gallery 判断3）。 */
internal val CrystalNightGemShades: CrystalGemShades = DarkCrystalGemShades

/** 宝石に載せる星の種類。棚の宝石は2つ、開いた額の大きな宝石はテーブル角に1つだけ置く。 */
internal enum class GemSparkleKind { None, Shelf, Detail }

/** 一覧の窓の位置と高さ。ケースの区切りどうしで斜めの光の帯をつなぐ基準座標に使う（組み直しを起こさないただの入れ物）。 */
internal class CrystalViewportAnchor {
    var topInWindow: Float = 0f
    var heightPx: Float = 0f
}

private const val SPARKLE_PHASE_SALT = 101
private const val STREAK_PHASE_SALT = 202

/**
 * 宝石1つ（16面の切り子＋内部透過・鏡面反射）。[fields] の1つ目で左8面、2つ目で右8面を塗り、1つなら両方、空なら灰色にする。
 * **混ぜない** — 6分野は色相を等間隔に置いたので、2色の中間が別の分野の色相になる（→ reflect_crystal.md 判断11）。
 * 内部の透過光も [gemGlowRegions] で左右を整数画素で分けて描き、2分野の境に [seam] の細い線を引く。
 * 時計 [readClock] は Canvas の描画段の中でだけ読む。読み上げは持たない（押せる枠が持つ）。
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
    readClock: (() -> CrystalGalleryClock)? = null
) {
    val left = shades.shadesOf(fields.getOrNull(0))
    val right = shades.shadesOf(fields.getOrNull(1) ?: fields.getOrNull(0))
    val split = fields.size > 1
    val sparkleOffset = crystalStablePhase(phaseKey, salt = SPARKLE_PHASE_SALT)
    val streakOffset = crystalStablePhase(phaseKey, salt = STREAK_PHASE_SALT)

    Canvas(modifier = modifier.size(width = width, height = width * CRYSTAL_GEM_HEIGHT / CRYSTAL_GEM_WIDTH)) {
        val clock = readClock?.invoke()
        val unit = size.width / CRYSTAL_GEM_WIDTH
        val outlinePath = gemPath(CrystalGemOutline, unit)

        CrystalGemFacets.forEach { facet ->
            drawPath(gemPath(facet.points, unit), if (facet.side == GemSide.Left) left[facet.shade] else right[facet.shade])
        }

        // クリスタル光沢: 全体を白く霞ませず、中腹の深い陰影・下部の内部透過反射・冠の鋭い鏡面・切り子稜線ハイライトを重ねる。
        clipPath(outlinePath) {
            drawRect(
                Brush.linearGradient(
                    0f to Color.Transparent,
                    0.45f to CrystalNightGround.copy(alpha = 0.24f),
                    0.72f to CrystalNightGround.copy(alpha = 0.34f),
                    1f to CrystalNightGround.copy(alpha = 0.10f),
                    start = Offset(0f, 4f * unit),
                    end = Offset(size.width, 38f * unit)
                )
            )

            drawInternalCaustic(fields.size, left, right, unit)

            drawPath(
                gemPath(CrystalGemPrimarySpecular, unit),
                Brush.linearGradient(
                    0f to Color.White.copy(alpha = 0.62f),
                    0.52f to Color.White.copy(alpha = 0.24f),
                    1f to Color.White.copy(alpha = 0.03f),
                    start = Offset(6f * unit, 4f * unit),
                    end = Offset(18f * unit, 20f * unit)
                )
            )
            drawPath(gemPath(CrystalGemSecondarySpecular, unit), Color.White.copy(alpha = 0.28f))
            drawPath(gemPath(CrystalGemCrownBrightGlint, unit), Color.White.copy(alpha = 0.32f))

            val ridgeWidth = max(0.45f, 0.42f * unit)
            CrystalGemInnerRidges.forEach { ridge ->
                drawLine(
                    color = Color.White.copy(alpha = ridge.alpha),
                    start = Offset(ridge.from.first * unit, ridge.from.second * unit),
                    end = Offset(ridge.to.first * unit, ridge.to.second * unit),
                    strokeWidth = ridgeWidth
                )
            }

            if (clock != null) {
                crystalGemStreak(clock, streakOffset)?.let { streak ->
                    drawGemLightStreak(streak.progress, streak.intensity)
                }
            }
        }

        gemEdge(CrystalGemGirdleEdge, unit, Color.White.copy(alpha = 0.52f), 0.6f)
        gemEdge(CrystalGemTableEdge, unit, Color.White.copy(alpha = 0.92f), 0.85f)
        gemEdge(CrystalGemLeftCrownRimEdge, unit, Color.White.copy(alpha = 0.68f), 0.65f)
        gemEdge(CrystalGemRightPavilionRimEdge, unit, Color.White.copy(alpha = 0.30f), 0.55f)

        if (split) {
            drawLine(seam, Offset(CRYSTAL_GEM_MIDLINE * unit, 4.4f * unit), Offset(CRYSTAL_GEM_MIDLINE * unit, 37.6f * unit), strokeWidth = 0.9f * unit)
        }

        when (sparkleKind) {
            GemSparkleKind.None -> Unit
            GemSparkleKind.Shelf -> if (clock == null || !clock.animatorsEnabled) {
                CrystalGemSparkles.forEach { (x, y) ->
                    drawSparkle(Offset(x * unit, y * unit), 5.5f * unit, Color.White.copy(alpha = 0.55f))
                }
            } else {
                CrystalGemSparkles.forEachIndexed { idx, (x, y) ->
                    val k = crystalShelfSparkleIntensity(clock, sparkleOffset, idx)
                    if (k > 0.01f) {
                        drawSparkle(Offset(x * unit, y * unit), (2.2f + 4.8f * k) * unit, Color.White.copy(alpha = 0.85f * k))
                    }
                }
            }

            GemSparkleKind.Detail -> {
                val (x, y) = CrystalGemSparkles.first()
                if (clock == null || !clock.animatorsEnabled) {
                    drawSparkle(Offset(x * unit, y * unit), 11f * unit, Color.White.copy(alpha = 0.85f))
                } else {
                    val k = crystalDetailSparkleIntensity(clock, sparkleOffset)
                    drawSparkle(Offset(x * unit, y * unit), (6.5f + 6.0f * k) * unit, Color.White.copy(alpha = 0.92f * k))
                }
            }
        }
    }
}

/**
 * 宝石の下部に集まる内部透過反射。2分野のときは [gemGlowRegions] で左右を整数の画素境界に分け、
 * 左の分野と右の分野の加算光が1画素も重ならないようにする（→ crystal_gallery 判断4）。
 */
private fun DrawScope.drawInternalCaustic(
    fieldCount: Int,
    leftShades: List<Color>,
    rightShades: List<Color>,
    unit: Float
) {
    val midX = CRYSTAL_GEM_MIDLINE * unit
    val coreCenter = Offset(22f * unit, 28f * unit)
    val coreRadius = 15f * unit
    val bounceCenter = Offset(26f * unit, 24f * unit)
    val bounceRadius = 9f * unit

    fun causticFor(shades: List<Color>) {
        val bright = shades[0]
        val base = shades[2]
        drawCircle(
            brush = Brush.radialGradient(
                0f to bright.copy(alpha = 0.52f),
                0.45f to base.copy(alpha = 0.24f),
                1f to base.copy(alpha = 0f),
                center = coreCenter,
                radius = coreRadius
            ),
            radius = coreRadius,
            center = coreCenter,
            blendMode = BlendMode.Plus
        )
        drawCircle(
            brush = Brush.radialGradient(
                0f to Color.White.copy(alpha = 0.26f),
                0.5f to bright.copy(alpha = 0.16f),
                1f to Color.Transparent,
                center = bounceCenter,
                radius = bounceRadius
            ),
            radius = bounceRadius,
            center = bounceCenter,
            blendMode = BlendMode.Plus
        )
    }

    gemGlowRegions(fieldCount, centerX = midX, centerY = size.height / 2f, radiusX = size.width, radiusY = size.height).forEach { region ->
        val shades = if (region.side == GemSide.Right) rightShades else leftShades
        if (region.side == null) {
            causticFor(shades)
        } else {
            clipRect(left = region.left, top = 0f, right = region.right, bottom = size.height) {
                causticFor(shades)
            }
        }
    }
}

/** 宝石の切り子面を左から右へ走る2本の鋭い光の筋（5.5秒周期）。宝石の外形にクリップされた中で描く。 */
private fun DrawScope.drawGemLightStreak(progress: Float, intensity: Float) {
    val peakAlpha = (0.72f * intensity).coerceIn(0f, 1f)
    if (peakAlpha <= 0.005f) return
    val sweepX = (-0.45f + progress * 1.9f) * size.width
    val tilt = size.height * 0.42f

    fun drawBlade(offsetX: Float, halfWidth: Float, alpha: Float) {
        val x0 = sweepX + offsetX
        val brush = Brush.linearGradient(
            0f to Color.Transparent,
            0.5f to Color.White.copy(alpha = alpha),
            1f to Color.Transparent,
            start = Offset(x0 - halfWidth, 0f),
            end = Offset(x0 + halfWidth, tilt * 0.25f)
        )
        val blade = Path().apply {
            moveTo(x0 - halfWidth + tilt * 0.35f, 0f)
            lineTo(x0 + halfWidth + tilt * 0.35f, 0f)
            lineTo(x0 + halfWidth - tilt * 0.35f, size.height)
            lineTo(x0 - halfWidth - tilt * 0.35f, size.height)
            close()
        }
        drawPath(blade, brush, blendMode = BlendMode.Plus)
    }

    drawBlade(offsetX = 0f, halfWidth = size.width * 0.11f, alpha = peakAlpha)
    drawBlade(offsetX = size.width * 0.16f, halfWidth = size.width * 0.04f, alpha = peakAlpha * 0.55f)
}

private fun gemPath(points: List<Pair<Float, Float>>, unit: Float): Path = Path().apply {
    points.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x * unit, y * unit) else lineTo(x * unit, y * unit) }
    close()
}

private fun DrawScope.gemEdge(edge: Pair<Pair<Float, Float>, Pair<Float, Float>>, unit: Float, color: Color, width: Float) {
    val (from, to) = edge
    drawLine(color, Offset(from.first * unit, from.second * unit), Offset(to.first * unit, to.second * unit), strokeWidth = width * unit)
}

/** 4方向の星。中心から [radius] まで伸びる細い十字の光。 */
internal fun DrawScope.drawSparkle(center: Offset, radius: Float, color: Color) {
    val waist = radius * 0.15f
    val path = Path().apply {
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
        modifier = modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 6.dp),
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
 */
@Composable
internal fun CrystalShelfRow(
    crystals: List<Crystal>,
    columns: Int,
    opened: String?,
    fieldsOf: (Crystal) -> List<NoteField>,
    readClock: () -> CrystalGalleryClock,
    onToggle: (Crystal) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(modifier = modifier.fillMaxWidth().padding(horizontal = CrystalShelfInnerPadding), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
        repeat(columns) { i ->
            val crystal = crystals.getOrNull(i)
            if (crystal == null) {
                Spacer(modifier = Modifier.weight(1f))
            } else {
                val isOpen = crystal.fileName == opened
                val fields = fieldsOf(crystal)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 76.dp)
                        .background(if (isOpen) CrystalSelectedCell else Color.Transparent, RoundedCornerShape(10.dp))
                        .semantics(mergeDescendants = true) {
                            contentDescription = crystalGemDescription(crystal.createdAt, fields)
                            stateDescription = if (isOpen) "開いています" else "閉じています"
                        }
                        .clickable(role = Role.Button) { onToggle(crystal) }
                        .padding(top = 8.dp, bottom = 6.dp)
                ) {
                    CrystalGem(
                        fields = fields,
                        shades = CrystalNightGemShades,
                        seam = CrystalNightGround.copy(alpha = 0.5f),
                        sparkleKind = GemSparkleKind.Shelf,
                        phaseKey = crystal.fileName,
                        readClock = readClock,
                        modifier = Modifier.drawBehind {
                            drawGemGlow(fields, CrystalNightGemShades, center, size.width * 0.7f, size.height * 0.7f, alpha = 0.32f)
                        }
                    )
                    // 台座。宝石1つずつには輪郭線を付けず、色の淡い光を敷く（→ crystal_gallery 判断5）。
                    Canvas(modifier = Modifier.size(width = 38.dp, height = 9.dp).clearAndSetSemantics {}) {
                        drawGemGlow(fields, CrystalNightGemShades, Offset(size.width / 2, 0.5f * size.height), size.width / 2, size.height / 2, alpha = 0.45f)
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
