package com.example.newproject.ui

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

// 結晶ができた瞬間（→ docs/dev/features/crystal_gallery.md §5.8）。どの宝石をいつ動かすかと、進み具合ごとの形を決める。
// 描く側はここを読むだけにして、時刻と割合を描画の中へ書かない。長さは宝石の幅 40 のときの値で持ち、描く側が拡大する。

/** できた瞬間の長さ（秒）。 */
internal const val CRYSTAL_FORMATION_SECONDS = 2.4f

/** 長さの値が前提にする宝石の幅。描く側は `宝石の幅 ÷ これ` を掛ける。 */
internal const val CRYSTAL_FORMATION_GEM_WIDTH = 40f

/** 輪の半径（外は2つ目の分野の色の線、内は1つ目の分野の色の破線）と、広がりきったときの倍率。 */
internal const val CRYSTAL_FORMATION_RING_OUTER = 30f
internal const val CRYSTAL_FORMATION_RING_INNER = 24f
internal const val CRYSTAL_FORMATION_RING_STROKE = 1.5f
internal const val CRYSTAL_FORMATION_RING_MAX_SCALE = 1.8f

/** 輪の外の縁が、宝石の中心から届く最大の長さ。 */
internal const val CRYSTAL_FORMATION_RING_REACH =
    (CRYSTAL_FORMATION_RING_OUTER + CRYSTAL_FORMATION_RING_STROKE / 2) * CRYSTAL_FORMATION_RING_MAX_SCALE

/** 宝石の枠の上の余白（dp）。宝石の描画領域は、段の上端からこの分だけ下に始まる。 */
internal const val CRYSTAL_GEM_TOP_PADDING_DP = 8f

/**
 * 月の見出しの高さの下限（dp）。輪は月の最初の段から上へはみ出すので、
 * **見出しがこれより低いと、輪が月のケースの上へ出て凡例や前の月にかかる。**
 */
internal const val CRYSTAL_MONTH_HEADING_MIN_DP = 30f

/** 宝石の枠の高さの下限（dp）と、月の最後の段の下の余白（dp）。**合わせて輪の届く長さより低いと、輪が月のケースの下へ出る。** */
internal const val CRYSTAL_SHELF_CELL_MIN_DP = 76f
internal const val CRYSTAL_CASE_BOTTOM_PADDING_DP = 10f

/** 2つの欠片が重なり、そのまま1つの宝石になる時点。**欠片を描くのはこの前だけ、宝石を描くのはこの後だけ。** */
internal const val CRYSTAL_FORMATION_JOIN = 0.52f

/** 最後に宝石を通る光の筋の強さ。常時の筋の頂点（1）より強くし、一度きりの仕上げだと分かるようにする。 */
private const val FORMATION_SWEEP_INTENSITY = 1.3f

/** 欠片1つの形。[offsetX]・[offsetY] は収まる位置からのずれ、[degrees] は欠片の中心まわりの傾き。 */
internal data class CrystalShardFrame(val alpha: Float, val offsetX: Float, val offsetY: Float, val degrees: Float)

/**
 * できた瞬間の、ある時点の形。
 * [joined] が偽の間は2つの欠片、真になったら宝石を描く。[lightAlpha] は台座と宝石の後ろの光、[seamAlpha] は継ぎ目の白い光、
 * [sweep] は最後に通る光の筋、[ownLightAlpha] はその宝石が常時持つ光の筋と星の濃さ。
 */
internal data class CrystalFormationFrame(
    val leftShard: CrystalShardFrame,
    val rightShard: CrystalShardFrame,
    val joined: Boolean,
    val gemScale: Float,
    val lightAlpha: Float,
    val seamAlpha: Float,
    val sweep: CrystalGemStreak?,
    val ownLightAlpha: Float,
    val ringAlpha: Float,
    val ringScale: Float,
    val starAlpha: Float,
    val starScale: Float,
    val starDegrees: Float
)

private val ShardEasing: Easing = CubicBezierEasing(0.2f, 0.7f, 0.2f, 1f)
private val FadeEasing: Easing = CubicBezierEasing(0f, 0f, 0.58f, 1f)
private val SettleEasing: Easing = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

/** [from]〜[to] の間の進み（0f..1f）に [easing] をかける。範囲の外は端で止まる。 */
private fun section(progress: Float, from: Float, to: Float, easing: Easing): Float =
    easing.transform(((progress - from) / (to - from)).coerceIn(0f, 1f))

private fun between(start: Float, end: Float, fraction: Float): Float = start + (end - start) * fraction

/**
 * 進み [progress]（0f..1f）の形。**0 では何も描かれず、1 では静止した宝石と同じになる** —
 * 動く前の宝石は 0 の形で隠しておくので、端がずれると始まりと終わりで宝石が跳ぶ。
 *
 * **[CRYSTAL_FORMATION_JOIN] では、欠片のずれが 0、宝石の大きさが 1 でそろう。** 欠片は宝石の左右の半分そのものなので、
 * ここがそろっていれば入れ替わりは見えない。消してから出し直すと、宝石が一度途切れて見える。
 */
internal fun crystalFormationFrame(progress: Float): CrystalFormationFrame {
    val p = progress.coerceIn(0f, 1f)

    val gather = section(p, 0f, CRYSTAL_FORMATION_JOIN, ShardEasing)
    val shardAlpha = section(p, 0f, 0.25f, ShardEasing)

    val swell = section(p, CRYSTAL_FORMATION_JOIN, 0.60f, FadeEasing)
    val settle = section(p, 0.60f, 0.74f, SettleEasing)

    val seamIn = section(p, CRYSTAL_FORMATION_JOIN, 0.57f, FadeEasing)
    val seamOut = section(p, 0.57f, 0.72f, FadeEasing)

    val ringIn = section(p, 0.50f, 0.58f, FadeEasing)
    val ringOut = section(p, 0.58f, 1f, FadeEasing)

    val starIn = section(p, 0.66f, 0.80f, FadeEasing)
    val starOut = section(p, 0.80f, 1f, FadeEasing)
    val starRising = p <= 0.80f

    return CrystalFormationFrame(
        leftShard = CrystalShardFrame(
            alpha = shardAlpha,
            offsetX = between(-34f, 0f, gather),
            offsetY = between(-12f, 0f, gather),
            degrees = between(-30f, 0f, gather)
        ),
        rightShard = CrystalShardFrame(
            alpha = shardAlpha,
            offsetX = between(34f, 0f, gather),
            offsetY = between(10f, 0f, gather),
            degrees = between(28f, 0f, gather)
        ),
        joined = p >= CRYSTAL_FORMATION_JOIN,
        gemScale = if (p <= 0.60f) between(1f, 1.12f, swell) else between(1.12f, 1f, settle),
        lightAlpha = section(p, CRYSTAL_FORMATION_JOIN, 0.72f, FadeEasing),
        seamAlpha = if (p <= 0.57f) seamIn else 1f - seamOut,
        sweep = if (p > 0.72f && p < 0.98f) CrystalGemStreak((p - 0.72f) / 0.26f, FORMATION_SWEEP_INTENSITY) else null,
        ownLightAlpha = section(p, 0.95f, 1f, FadeEasing),
        ringAlpha = if (p <= 0.58f) 0.85f * ringIn else 0.85f * (1f - ringOut),
        ringScale = if (p <= 0.58f) between(0.3f, 0.7f, ringIn) else between(0.7f, CRYSTAL_FORMATION_RING_MAX_SCALE, ringOut),
        starAlpha = if (starRising) starIn else 1f - starOut,
        starScale = if (starRising) between(0.2f, 1.15f, starIn) else between(1.15f, 0.4f, starOut),
        starDegrees = if (starRising) between(0f, 45f, starIn) else between(45f, 90f, starOut)
    )
}

/**
 * 段の中の [index] 番目の宝石の中心の x（段の左端から）。段は [innerPadding] を左右に空け、[columns] 個の枠を [gap] ずつ離して等分する。
 * 段は先頭から並べるので、右から左の並び（[rtl]）では右端が 0 番になる。
 */
internal fun crystalGemCenterX(index: Int, columns: Int, rowWidth: Float, innerPadding: Float, gap: Float, rtl: Boolean): Float {
    val cell = (rowWidth - innerPadding * 2 - gap * (columns - 1)) / columns
    val fromStart = innerPadding + index * (cell + gap) + cell / 2
    return if (rtl) rowWidth - fromStart else fromStart
}

/** 一覧の表示範囲にかかっている項目1つ。[offset] は一覧の座標での上端。 */
internal data class CrystalVisibleItem(val key: Any, val offset: Int)

/** 宝石1つの描画領域の縦の範囲（一覧の座標）。 */
internal data class CrystalGemSpan(val fileName: String, val top: Int, val bottom: Int)

/**
 * 表示範囲にかかっている段から、宝石の描画領域を取り出す。[gemTop] は段の上端から宝石までの長さ、[gemHeight] は宝石の高さ。
 * **[visible] には、先読みで組まれただけの項目を渡さない**（`LazyListLayoutInfo.visibleItemsInfo` はそれを含まない）。
 */
internal fun crystalGemSpans(
    items: List<CrystalShelfItem>,
    visible: List<CrystalVisibleItem>,
    gemTop: Int,
    gemHeight: Int
): List<CrystalGemSpan> {
    val offsets = visible.associate { it.key to it.offset }
    return items.filterIsInstance<CrystalShelfItem.Row>().flatMap { row ->
        val top = offsets[row.key]?.plus(gemTop) ?: return@flatMap emptyList()
        row.crystals.map { CrystalGemSpan(it.fileName, top, top + gemHeight) }
    }
}

/**
 * いま動かし始める宝石。できたばかり（[justFormed]）で、この一覧ではまだ動かしておらず（[started]）、
 * **描画領域の全体が表示範囲に収まったものだけ。** 端が1画素かかっただけで始めると、一度きりの動きを見せずに終える。
 */
internal fun crystalFormationsToStart(
    justFormed: Set<String>,
    started: Set<String>,
    gems: List<CrystalGemSpan>,
    viewportTop: Int,
    viewportBottom: Int
): List<String> = gems
    .filter { it.fileName in justFormed && it.fileName !in started }
    .filter { it.top >= viewportTop && it.bottom <= viewportBottom }
    .map { it.fileName }

/**
 * できた瞬間の進行。一覧が画面にある間だけ生きる。
 * 同じ宝石を2回始めない（[started]）。一覧を離れて戻った後に始めないのは、できたばかりの印が消えていることが担う。
 */
internal class CrystalFormationPlayer {
    /** 走っている宝石。変わるのは始まりと終わりだけなので、組み立てから読んでよい。 */
    var playing: Set<String> by mutableStateOf(emptySet())
        private set

    /** この一覧で見せ始めた宝石（動かさずに見せたものを含む）。 */
    var started: Set<String> by mutableStateOf(emptySet())
        private set

    private val startNanos = mutableMapOf<String, Long>()
    private var frameNanos by mutableLongStateOf(0L)

    fun start(fileNames: Collection<String>) {
        val fresh = fileNames.filterNot { it in started }
        started = started + fresh
        playing = playing + fresh
    }

    /** 動かさずに、収まった姿で見せたことにする（アニメーション無効のとき）。 */
    fun showSettled(fileNames: Collection<String>) {
        started = started + fileNames
    }

    /** フレームの時刻で進める。始めてから最初のフレームを 0 とし、[CRYSTAL_FORMATION_SECONDS] を過ぎた宝石を終える。 */
    fun advanceToFrame(nanos: Long) {
        playing.forEach { startNanos.getOrPut(it) { nanos } }
        frameNanos = nanos
        val finished = playing.filter { progressOf(it) >= 1f }
        if (finished.isEmpty()) return
        playing = playing - finished.toSet()
        finished.forEach(startNanos::remove)
    }

    /** 走っている宝石の進み（0f..1f）。**描画の段からだけ読む** — 組み立てで読むと毎フレーム一覧が組み直される。 */
    fun progressOf(fileName: String): Float {
        val now = frameNanos
        val start = startNanos[fileName] ?: return 0f
        return ((now - start) / (CRYSTAL_FORMATION_SECONDS * 1_000_000_000.0)).toFloat().coerceIn(0f, 1f)
    }
}

/** 一覧の宝石が、できた瞬間の途中かどうかと、その形を引く口。 */
internal class CrystalFormationStage(
    private val player: CrystalFormationPlayer,
    private val justFormed: Set<String>,
    private val animatorsEnabled: () -> Boolean
) {
    /** 動いているか、これから動く宝石か。組み立てから読んでよい。 */
    fun isForming(fileName: String): Boolean =
        fileName in player.playing || (fileName in justFormed && fileName !in player.started)

    /**
     * [fileName] の今の形。収まった姿なら null。**描画の段からだけ読む。**
     * これから動く宝石は 0 の形（何も描かない）にする — 収まった姿で出してから動かすと、宝石が一度消える。
     */
    fun frameOf(fileName: String): CrystalFormationFrame? = when {
        !animatorsEnabled() -> null
        fileName in player.playing -> crystalFormationFrame(player.progressOf(fileName))
        isForming(fileName) -> crystalFormationFrame(0f)
        else -> null
    }
}
