package com.example.newproject.ui.screen

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import com.example.newproject.model.Crystal
import com.example.newproject.model.NoteField
import com.example.newproject.ui.CRYSTAL_FORMATION_GEM_WIDTH
import com.example.newproject.ui.CRYSTAL_FORMATION_RING_INNER
import com.example.newproject.ui.CRYSTAL_FORMATION_RING_OUTER
import com.example.newproject.ui.CRYSTAL_FORMATION_RING_REACH
import com.example.newproject.ui.CRYSTAL_FORMATION_RING_STROKE
import com.example.newproject.ui.CRYSTAL_GEM_HEIGHT
import com.example.newproject.ui.CRYSTAL_GEM_MIDLINE
import com.example.newproject.ui.CRYSTAL_GEM_TOP_PADDING_DP
import com.example.newproject.ui.CRYSTAL_GEM_WIDTH
import com.example.newproject.ui.CrystalFormationFrame
import com.example.newproject.ui.CrystalFormationPlayer
import com.example.newproject.ui.CrystalFormationStage
import com.example.newproject.ui.CrystalGalleryClock
import com.example.newproject.ui.CrystalShardFrame
import com.example.newproject.ui.CrystalShelfItem
import com.example.newproject.ui.CrystalVisibleItem
import com.example.newproject.ui.GemSide
import com.example.newproject.ui.crystalFormationsToStart
import com.example.newproject.ui.crystalGemCenterX
import com.example.newproject.ui.crystalGemSpans
import kotlin.math.roundToInt

// 結晶ができた瞬間の描画と進行（→ docs/dev/features/crystal_gallery.md §5.8）。時刻と形は `crystalFormationFrame` が決める。

/** 棚の宝石の幅・枠の中の上の余白・枠どうしの間。**見えているかの判定と輪の中心が引くので、棚の組み立てと同じ値を使う。** */
internal val CrystalShelfGemWidth: Dp = CRYSTAL_FORMATION_GEM_WIDTH.dp
internal val CrystalShelfGemHeight: Dp = CrystalShelfGemWidth * (CRYSTAL_GEM_HEIGHT / CRYSTAL_GEM_WIDTH)
internal val CrystalShelfGemTop: Dp = CRYSTAL_GEM_TOP_PADDING_DP.dp
internal val CrystalShelfCellGap: Dp = 2.dp

/**
 * 一覧の、できた瞬間の進行役。[justFormed] の宝石が表示範囲に収まったら一度だけ動かし、始めた時点で [onShown] へ伝える。
 *
 * - **画面が前面（`RESUMED`）になるまで始めない。** 一覧へ移る画面の切り替えの間、行き先の画面は `STARTED` に留まる。
 *   そこで始めると、欠片が寄る前半が切り替えのフェードに隠れる
 * - 走る間は常時の動きの [clock] を止め、終わったら止めた位置から続ける（→ bearing_channels §11）
 */
@Composable
internal fun rememberCrystalFormationStage(
    justFormed: Set<String>,
    items: List<CrystalShelfItem>,
    listState: LazyListState,
    clock: CrystalGalleryClock,
    readClock: () -> CrystalGalleryClock,
    onShown: (String) -> Unit
): CrystalFormationStage {
    val player = remember { CrystalFormationPlayer() }
    val currentJustFormed by rememberUpdatedState(justFormed)
    val currentItems by rememberUpdatedState(items)
    val currentOnShown by rememberUpdatedState(onShown)
    val gemTop = with(LocalDensity.current) { CrystalShelfGemTop.roundToPx() }
    val gemHeight = with(LocalDensity.current) { CrystalShelfGemHeight.roundToPx() }
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val inFront = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val waiting = justFormed.any { it !in player.started }

    LaunchedEffect(player, clock, listState, gemTop, gemHeight, inFront, waiting) {
        if (!inFront || !waiting) return@LaunchedEffect
        snapshotFlow {
            val info = listState.layoutInfo
            val visible = info.visibleItemsInfo.map { CrystalVisibleItem(it.key, it.offset) }
            crystalFormationsToStart(
                justFormed = currentJustFormed,
                started = player.started,
                gems = crystalGemSpans(currentItems, visible, gemTop, gemHeight),
                viewportTop = info.viewportStartOffset,
                viewportBottom = info.viewportEndOffset
            )
        }.collect { fileNames ->
            if (fileNames.isEmpty()) return@collect
            if (clock.animatorsEnabled) player.start(fileNames) else player.showSettled(fileNames)
            fileNames.forEach(currentOnShown)
        }
    }

    val playing = player.playing.isNotEmpty()
    LaunchedEffect(player, clock, playing) {
        if (!playing) return@LaunchedEffect
        clock.pause()
        try {
            while (player.playing.isNotEmpty()) withFrameNanos(player::advanceToFrame)
        } finally {
            clock.resume()
        }
    }

    return remember(player, justFormed, readClock) {
        CrystalFormationStage(player, justFormed) { readClock().animatorsEnabled }
    }
}

/**
 * 段の宝石の後ろに、寄ってくる欠片と広がる輪を描く。宝石の枠より大きく広がるので段ごとに描き、**月のケースの中で切る**。
 * 切るのは左右だけ。上下の段へはみ出してよく（同じケースの中）、ケースの上端と下端へは寸法で届かない（→ `CRYSTAL_SHELF_CELL_MIN_DP`）。
 *
 * **欠片は、収まった宝石と同じ描き方の左右の半分。** 大きさと位置も画素でそろえてあるので、重なった時点で
 * 宝石（[crystalFormationGem]）へ入れ替えても継ぎ目が動かない。
 */
internal fun Modifier.crystalFormationBackdrop(
    crystals: List<Crystal>,
    columns: Int,
    fieldsOf: (Crystal) -> List<NoteField>,
    stage: CrystalFormationStage
): Modifier {
    val forming = crystals.withIndex().filter { stage.isForming(it.value.fileName) }
    if (forming.isEmpty()) return this
    return drawWithCache {
        val k = CrystalShelfGemWidth.toPx() / CRYSTAL_FORMATION_GEM_WIDTH
        val beyond = CRYSTAL_FORMATION_RING_REACH * k
        val strokes = CrystalFormationStrokes(k)
        val gemSize = Size(CrystalShelfGemWidth.roundToPx().toFloat(), CrystalShelfGemHeight.roundToPx().toFloat())
        val gemTop = CrystalShelfGemTop.roundToPx().toFloat()
        val gems = forming.map { (index, crystal) ->
            val x = crystalGemCenterX(
                index = index,
                columns = columns,
                rowWidth = size.width,
                innerPadding = CrystalShelfInnerPadding.toPx(),
                gap = CrystalShelfCellGap.toPx(),
                rtl = layoutDirection == LayoutDirection.Rtl
            )
            FormingGem(
                fileName = crystal.fileName,
                bounds = Rect(Offset((x - gemSize.width / 2).roundToInt().toFloat(), gemTop), gemSize),
                fields = fieldsOf(crystal)
            )
        }
        onDrawBehind {
            clipRect(left = 0f, top = -beyond, right = size.width, bottom = size.height + beyond) {
                gems.forEach { gem ->
                    val frame = stage.frameOf(gem.fileName) ?: return@forEach
                    drawFormationRing(frame, gem, strokes)
                    if (!frame.joined) {
                        drawFormationShard(frame.leftShard, gem, GemSide.Left, k)
                        drawFormationShard(frame.rightShard, gem, GemSide.Right, k)
                    }
                }
            }
        }
    }
}

/**
 * 欠片が重なるまで宝石を隠し、重なった時点で出して弾ませる。継ぎ目の光と星を手前に一度ずつ光らせる。
 * [frameOf] が null を返す間は、静止した宝石のまま。
 */
internal fun Modifier.crystalFormationGem(frameOf: () -> CrystalFormationFrame?): Modifier = this
    .drawWithContent {
        drawContent()
        frameOf()?.let { drawFormationStar(it) }
    }
    .graphicsLayer {
        val frame = frameOf()
        alpha = if (frame == null || frame.joined) 1f else 0f
        scaleX = frame?.gemScale ?: 1f
        scaleY = frame?.gemScale ?: 1f
    }
    .drawWithContent {
        drawContent()
        frameOf()?.let { drawFormationSeam(it) }
    }

/** 形になる途中の宝石1つ。[bounds] は段の座標での宝石の描画領域。 */
private class FormingGem(val fileName: String, val bounds: Rect, fields: List<NoteField>) {
    val halves = CrystalGemHalves(bounds.size, fields, CrystalNightGemShades, CrystalShelfGemSeam)
    val leftBase: Color = CrystalNightGemShades.base.color(fields.getOrNull(0))
    val rightBase: Color = CrystalNightGemShades.base.color(fields.getOrNull(1) ?: fields.getOrNull(0))
}

private class CrystalFormationStrokes(val k: Float) {
    val outerRing = Stroke(width = CRYSTAL_FORMATION_RING_STROKE * k)
    val innerRing = Stroke(width = 1f * k, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * k, 5f * k)))
}

/** 2色の輪。**加算で重ねない** — 2つの分野の色の光を足すと、別の分野の色相が出る（→ crystal_gallery 判断4）。 */
private fun DrawScope.drawFormationRing(frame: CrystalFormationFrame, gem: FormingGem, strokes: CrystalFormationStrokes) {
    if (frame.ringAlpha <= 0f) return
    val center = gem.bounds.center
    scale(frame.ringScale, pivot = center) {
        drawCircle(gem.rightBase, CRYSTAL_FORMATION_RING_OUTER * strokes.k, center, alpha = frame.ringAlpha, style = strokes.outerRing)
        drawCircle(gem.leftBase, CRYSTAL_FORMATION_RING_INNER * strokes.k, center, alpha = frame.ringAlpha, style = strokes.innerRing)
    }
}

/** 宝石の [side] の半分を、[shard] のずれと傾きで描く。傾きの軸は、その半分の真ん中あたり。 */
private fun DrawScope.drawFormationShard(shard: CrystalShardFrame, gem: FormingGem, side: GemSide, k: Float) {
    if (shard.alpha <= 0f) return
    val bounds = gem.bounds
    val pivotX = bounds.width / 2 + (if (side == GemSide.Left) -10f else 10f) * k
    translate(shard.offsetX * k, shard.offsetY * k) {
        inset(bounds.left, bounds.top, size.width - bounds.right, size.height - bounds.bottom) {
            rotate(shard.degrees, Offset(pivotX, bounds.height / 2)) {
                gem.halves.draw(this, side, shard.alpha)
            }
        }
    }
}

/** 2つの欠片が合わさった継ぎ目の、上から下までの白い光。 */
private fun DrawScope.drawFormationSeam(frame: CrystalFormationFrame) {
    if (frame.seamAlpha <= 0f) return
    val unit = size.width / CRYSTAL_GEM_WIDTH
    val x = CRYSTAL_GEM_MIDLINE * unit
    drawLine(
        color = Color.White.copy(alpha = frame.seamAlpha),
        start = Offset(x, 4.6f * unit),
        end = Offset(x, 37f * unit),
        strokeWidth = 1.5f * unit,
        cap = StrokeCap.Round
    )
}

/** 宝石の左上の角で一度だけ光る星。白いまま透かし、分野の色を足さない。 */
private fun DrawScope.drawFormationStar(frame: CrystalFormationFrame) {
    if (frame.starAlpha <= 0f) return
    val k = size.width / CRYSTAL_FORMATION_GEM_WIDTH
    val center = Offset(12f * k, 4f * k)
    val radius = 10f * k * frame.starScale
    val halo = Brush.radialGradient(
        listOf(Color.White.copy(alpha = 0.45f * frame.starAlpha), Color.White.copy(alpha = 0f)),
        center = center,
        radius = radius * 0.8f
    )
    drawCircle(halo, radius = radius * 0.8f, center = center)
    rotate(frame.starDegrees, center) { drawSparkle(center, radius, Color.White.copy(alpha = frame.starAlpha)) }
}
