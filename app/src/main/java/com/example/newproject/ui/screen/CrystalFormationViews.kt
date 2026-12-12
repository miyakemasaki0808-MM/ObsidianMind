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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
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
import com.example.newproject.ui.CRYSTAL_GEM_TOP_PADDING_DP
import com.example.newproject.ui.CRYSTAL_GEM_WIDTH
import com.example.newproject.ui.CrystalFormationFrame
import com.example.newproject.ui.CrystalFormationPlayer
import com.example.newproject.ui.CrystalFormationStage
import com.example.newproject.ui.CrystalGalleryClock
import com.example.newproject.ui.CrystalShardFrame
import com.example.newproject.ui.CrystalShelfItem
import com.example.newproject.ui.CrystalVisibleItem
import com.example.newproject.ui.crystalFormationsToStart
import com.example.newproject.ui.crystalGemCenterX
import com.example.newproject.ui.crystalGemSpans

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
        val shapes = CrystalFormationShapes(k)
        val centerY = (CrystalShelfGemTop + CrystalShelfGemHeight / 2).toPx()
        val gems = forming.map { (index, crystal) ->
            val x = crystalGemCenterX(
                index = index,
                columns = columns,
                rowWidth = size.width,
                innerPadding = CrystalShelfInnerPadding.toPx(),
                gap = CrystalShelfCellGap.toPx(),
                rtl = layoutDirection == LayoutDirection.Rtl
            )
            FormingGem(crystal.fileName, Offset(x, centerY), fieldsOf(crystal))
        }
        onDrawBehind {
            clipRect(left = 0f, top = -beyond, right = size.width, bottom = size.height + beyond) {
                gems.forEach { gem ->
                    val frame = stage.frameOf(gem.fileName) ?: return@forEach
                    drawFormationRing(frame, gem, shapes)
                    drawFormationShards(frame, gem, shapes)
                }
            }
        }
    }
}

/** 宝石そのものを小さく現して弾ませ、手前に星を一度光らせる。[frameOf] が null を返す間は、静止した宝石のまま。 */
internal fun Modifier.crystalFormationGem(frameOf: () -> CrystalFormationFrame?): Modifier = this
    .drawWithContent {
        drawContent()
        frameOf()?.let { drawFormationStar(it) }
    }
    .graphicsLayer {
        // 既定の合成は、透ける間だけ宝石を自分の箱の大きさの面へ描き、箱の外まで広がる後ろの光を四角く切る。
        compositingStrategy = CompositingStrategy.ModulateAlpha
        val frame = frameOf()
        alpha = frame?.gemAlpha ?: 1f
        scaleX = frame?.gemScale ?: 1f
        scaleY = frame?.gemScale ?: 1f
    }

private class FormingGem(val fileName: String, val center: Offset, fields: List<NoteField>) {
    private val left = CrystalNightGemShades.shadesOf(fields.getOrNull(0))
    private val right = CrystalNightGemShades.shadesOf(fields.getOrNull(1) ?: fields.getOrNull(0))
    val leftBase: Color = CrystalNightGemShades.base.color(fields.getOrNull(0))
    val rightBase: Color = CrystalNightGemShades.base.color(fields.getOrNull(1) ?: fields.getOrNull(0))
    val leftCrown: Color = left[0]
    val rightCrown: Color = right[1]
}

/** 欠片と輪の形。座標は宝石の中心を原点にした画素。欠片は宝石の左右の半分そのもので、重なると宝石の外形になる。 */
private class CrystalFormationShapes(val k: Float) {
    val leftBody = shard(10f to 4f, 22f to 4f, 22f to 38f, 2f to 14f)
    val leftCrown = shard(10f to 4f, 22f to 4f, 22f to 14f, 15.5f to 14f)
    val rightBody = shard(22f to 4f, 34f to 4f, 42f to 14f, 22f to 38f)
    val rightCrown = shard(22f to 4f, 34f to 4f, 28.5f to 14f, 22f to 14f)
    val leftPivot = Offset(-10f * k, 0f)
    val rightPivot = Offset(10f * k, 0f)
    val outerRing = Stroke(width = CRYSTAL_FORMATION_RING_STROKE * k)
    val innerRing = Stroke(width = 1f * k, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * k, 5f * k)))

    private fun shard(vararg points: Pair<Float, Float>): Path {
        val unit = k * CRYSTAL_FORMATION_GEM_WIDTH / CRYSTAL_GEM_WIDTH
        return Path().apply {
            points.forEachIndexed { i, (x, y) ->
                val px = (x - CRYSTAL_GEM_WIDTH / 2) * unit
                val py = (y - CRYSTAL_GEM_HEIGHT / 2) * unit
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }
    }
}

/** 2色の輪。**加算で重ねない** — 2つの分野の色の光を足すと、別の分野の色相が出る（→ crystal_gallery 判断4）。 */
private fun DrawScope.drawFormationRing(frame: CrystalFormationFrame, gem: FormingGem, shapes: CrystalFormationShapes) {
    if (frame.ringAlpha <= 0f) return
    scale(frame.ringScale, pivot = gem.center) {
        drawCircle(gem.rightBase, CRYSTAL_FORMATION_RING_OUTER * shapes.k, gem.center, alpha = frame.ringAlpha, style = shapes.outerRing)
        drawCircle(gem.leftBase, CRYSTAL_FORMATION_RING_INNER * shapes.k, gem.center, alpha = frame.ringAlpha, style = shapes.innerRing)
    }
}

private fun DrawScope.drawFormationShards(frame: CrystalFormationFrame, gem: FormingGem, shapes: CrystalFormationShapes) {
    fun shard(shard: CrystalShardFrame, pivot: Offset, body: Path, crown: Path, base: Color, bright: Color) {
        if (shard.alpha <= 0f) return
        translate(gem.center.x + shard.offsetX * shapes.k, gem.center.y + shard.offsetY * shapes.k) {
            rotate(shard.degrees, pivot) {
                drawPath(body, base, alpha = shard.alpha)
                drawPath(crown, bright, alpha = shard.alpha)
            }
        }
    }
    shard(frame.leftShard, shapes.leftPivot, shapes.leftBody, shapes.leftCrown, gem.leftBase, gem.leftCrown)
    shard(frame.rightShard, shapes.rightPivot, shapes.rightBody, shapes.rightCrown, gem.rightBase, gem.rightCrown)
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
