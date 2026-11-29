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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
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
import com.example.newproject.ui.CrystalGemFacets
import com.example.newproject.ui.CrystalGemGirdleEdge
import com.example.newproject.ui.CrystalGemOutline
import com.example.newproject.ui.CrystalGemSparkles
import com.example.newproject.ui.CrystalGemTableEdge
import com.example.newproject.ui.GemSide
import com.example.newproject.ui.crystalDayLabel
import com.example.newproject.ui.crystalCaseFrame
import com.example.newproject.ui.crystalGemDescription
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

// 結晶の展示室の部品（→ docs/dev/features/crystal_gallery.md §5）。並べ方は `crystalShelf` が決め、ここは描くだけ。

/** ガラスのケースの角の丸み。 */
internal val CrystalCaseCorner = 14.dp

/** ケースの中の左右の余白。1段の宝石の数は、この内側の幅で決める（→ `crystalShelfColumns`）。 */
internal val CrystalShelfInnerPadding = 10.dp

/** 一覧の宝石の色。地が常に暗いので、テーマに関わらずダークの組（→ crystal_gallery 判断3）。 */
internal val CrystalNightGemShades: CrystalGemShades = DarkCrystalGemShades

/**
 * 宝石1つ（16面の切り子）。[fields] の1つ目で左8面、2つ目で右8面を塗り、1つなら両方、空なら灰色にする。
 * **混ぜない** — 6分野は色相を等間隔に置いたので、2色の中間が別の分野の色相になる（→ reflect_crystal.md 判断11）。
 * 2色のときは境に [seam] の細い線を引く。[sparkles] は静止したきらめき（一覧の宝石だけに置く）。読み上げは持たない（押せる枠が持つ）。
 */
@Composable
internal fun CrystalGem(
    fields: List<NoteField>,
    shades: CrystalGemShades,
    seam: Color,
    modifier: Modifier = Modifier,
    width: Dp = 40.dp,
    sparkles: Boolean = false
) {
    val left = shades.shadesOf(fields.getOrNull(0))
    val right = shades.shadesOf(fields.getOrNull(1) ?: fields.getOrNull(0))
    val split = fields.size > 1
    Canvas(modifier = modifier.size(width = width, height = width * CRYSTAL_GEM_HEIGHT / CRYSTAL_GEM_WIDTH)) {
        val unit = size.width / CRYSTAL_GEM_WIDTH
        CrystalGemFacets.forEach { facet ->
            drawPath(gemPath(facet.points, unit), if (facet.side == GemSide.Left) left[facet.shade] else right[facet.shade])
        }
        // 左上から右下への映り込み。面の色を持たない白なので、左右をまたいでも色は混ざらない。
        drawPath(
            gemPath(CrystalGemOutline, unit),
            Brush.linearGradient(
                0f to Color.White.copy(alpha = 0.5f),
                0.45f to Color.White.copy(alpha = 0f),
                start = Offset.Zero,
                end = Offset(size.width, size.height)
            )
        )
        gemEdge(CrystalGemGirdleEdge, unit, Color.White.copy(alpha = 0.35f), 0.5f)
        gemEdge(CrystalGemTableEdge, unit, Color.White.copy(alpha = 0.75f), 0.7f)
        if (split) {
            drawLine(seam, Offset(CRYSTAL_GEM_MIDLINE * unit, 4.4f * unit), Offset(CRYSTAL_GEM_MIDLINE * unit, 37.6f * unit), strokeWidth = 0.9f * unit)
        }
        if (sparkles) {
            CrystalGemSparkles.forEach { (x, y) -> drawSparkle(Offset(x * unit, y * unit), 5.5f * unit, Color.White.copy(alpha = 0.55f)) }
        }
    }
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
                        sparkles = true,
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
 * 面は上端の区切りから下端の区切りへ、濃い白から淡い白へ移る。
 */
internal fun Modifier.crystalCaseSegment(top: Boolean, bottom: Boolean): Modifier = drawBehind {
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
    clipRect {
        drawPath(path, face)
        drawPath(path, CrystalCaseRim, style = Stroke(width = stroke))
        if (top) {
            // 上端の映り込み。縁の線のすぐ内側に置き、縁と重ねない。
            val y = frame.top + stroke
            drawLine(CrystalCaseGleam, Offset(corner, y), Offset(size.width - corner, y), strokeWidth = stroke)
        }
    }
}
