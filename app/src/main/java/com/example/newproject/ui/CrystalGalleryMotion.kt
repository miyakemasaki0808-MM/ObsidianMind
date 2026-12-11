package com.example.newproject.ui

import com.example.newproject.model.state.CrystalLogState
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

// 結晶の展示室 区切り2の単一時計と動きの導出（→ docs/dev/features/crystal_gallery.md §5.7）。
// 描画の段（Canvas / drawBehind / drawWithContent）からだけ読み、@Composable の本体では読まない。

internal const val CRYSTAL_MIN_MOTION_PERIOD_SECONDS = 3.0f

internal const val CRYSTAL_SWEEP_PERIOD_SECONDS = 11.0f
internal const val CRYSTAL_SPARKLE_PERIOD_SECONDS = 4.8f
internal const val CRYSTAL_STREAK_PERIOD_SECONDS = 5.5f
internal const val CRYSTAL_FLOAT_PERIOD_SECONDS = 6.5f
internal const val CRYSTAL_MAGIC_OUTER_PERIOD_SECONDS = 90.0f
internal const val CRYSTAL_MAGIC_INNER_PERIOD_SECONDS = 56.0f
internal const val CRYSTAL_MOTE_PERIOD_SECONDS = 7.0f
internal const val CRYSTAL_STARDUST_PERIOD_SECONDS = 3.6f

/** 開いた額の宝石が上下に動く全幅（dp）。中心から上下に半分（3dp）ずつ動く。 */
internal const val CRYSTAL_FLOAT_RANGE_DP = 6.0f

/** 棚をよぎる斜めの白い帯のピーク不透明度（8.5%）。 */
internal const val CRYSTAL_SWEEP_PEAK_ALPHA = 0.085f

/** 区切り2で使うすべての周期（秒）。bearing_channels §11 の「ゆっくり（3秒以上）」を検査で固定する。 */
internal val CrystalGalleryMotionPeriods: Map<String, Float> = mapOf(
    "棚をよぎる光" to CRYSTAL_SWEEP_PERIOD_SECONDS,
    "宝石のきらめき" to CRYSTAL_SPARKLE_PERIOD_SECONDS,
    "宝石の光の筋" to CRYSTAL_STREAK_PERIOD_SECONDS,
    "開いた宝石の浮き沈み" to CRYSTAL_FLOAT_PERIOD_SECONDS,
    "魔法陣・外の輪" to CRYSTAL_MAGIC_OUTER_PERIOD_SECONDS,
    "魔法陣・内の輪" to CRYSTAL_MAGIC_INNER_PERIOD_SECONDS,
    "光の粒" to CRYSTAL_MOTE_PERIOD_SECONDS,
    "星屑" to CRYSTAL_STARDUST_PERIOD_SECONDS
)

private const val NANOS_PER_SECOND = 1_000_000_000.0

/** 展示室の常時の動きの時計を動かしてよい状態か。読込中や0件の空一覧では時計を起動しない。 */
internal fun crystalGalleryShouldRunClock(state: CrystalLogState): Boolean =
    state is CrystalLogState.Loaded && state.crystals.isNotEmpty()

/**
 * 展示室の画面に1つだけ置く時計。
 *
 * - アニメーション無効（[animatorsEnabled] が偽）の間はフレームが届いても進まず、止まった時刻（0秒）を返す。
 * - [pause] で止めている間は進まず、[resume] で止めた位置からそのまま進む（区切り3のできた瞬間が走る間に使う）。
 * - 画面が非表示から戻った直後や再開直後に時刻が跳ばないよう、停止のたびに前フレームの基準時刻を切る。
 */
internal class CrystalGalleryClock(
    animatorsEnabled: Boolean = true,
    lifecycleStarted: Boolean = true
) {
    var animatorsEnabled: Boolean = animatorsEnabled
        private set

    var isPaused: Boolean = false
        private set

    var isLifecycleStarted: Boolean = lifecycleStarted
        private set

    private var elapsedNanos: Long = 0L
    private var lastFrameNanos: Long? = null
    private var onStateChanged: (() -> Unit)? = null

    internal fun bindStateObserver(observer: (() -> Unit)?) {
        onStateChanged = observer
    }

    fun setAnimatorsEnabled(enabled: Boolean) {
        if (animatorsEnabled == enabled) return
        animatorsEnabled = enabled
        lastFrameNanos = null
        onStateChanged?.invoke()
    }

    fun pause() {
        if (isPaused) return
        isPaused = true
        lastFrameNanos = null
        onStateChanged?.invoke()
    }

    fun resume() {
        if (!isPaused) return
        isPaused = false
        lastFrameNanos = null
        onStateChanged?.invoke()
    }

    fun setLifecycleStarted(started: Boolean) {
        if (!started) {
            lastFrameNanos = null
        }
        if (isLifecycleStarted == started) return
        isLifecycleStarted = started
        onStateChanged?.invoke()
    }

    fun onLifecycleStopped() {
        lastFrameNanos = null
    }

    /** フレーム時刻（ナノ秒）で時計を進める。経過時間が実際に進んだときだけ真を返す。 */
    fun advanceToFrame(frameNanos: Long): Boolean {
        if (!animatorsEnabled || isPaused || !isLifecycleStarted) {
            lastFrameNanos = null
            return false
        }
        val previous = lastFrameNanos
        lastFrameNanos = frameNanos
        if (previous == null) return false
        val delta = frameNanos - previous
        if (delta <= 0L) return false
        elapsedNanos += delta
        return true
    }

    /** 経過秒。アニメーション無効の間は常に止まった時刻（0f）を返す。 */
    fun seconds(): Float =
        if (!animatorsEnabled) 0f else (elapsedNanos.toDouble() / NANOS_PER_SECOND).toFloat()

    /** [periodSeconds] 周期の位相（0f 以上 1f 未満）。長時間開いても精度が落ちないようナノ秒から直接求める。 */
    fun phase(periodSeconds: Float, phaseOffset: Float = 0f): Float {
        require(periodSeconds > 0f) { "周期は正の値が必要です: $periodSeconds" }
        if (!animatorsEnabled) return 0f
        val periodNanos = periodSeconds.toDouble() * NANOS_PER_SECOND
        val raw = (elapsedNanos.toDouble() % periodNanos) / periodNanos + phaseOffset.toDouble()
        val wrapped = raw - floor(raw)
        return wrapped.toFloat().coerceIn(0f, 0.999999f)
    }
}

/**
 * ファイル名など変わらない識別子から、宝石ごとの安定した位相（0f 以上 1f 未満）を導く。
 * 一覧の送り直しや組み直しで位相が跳ばないよう、乱数や要素番号を使わない。
 */
internal fun crystalStablePhase(key: String, salt: Int = 0): Float {
    var hash = (0x811C9DC5L xor salt.toLong()) and 0xFFFFFFFFL
    for (ch in key) {
        hash = (hash xor ch.code.toLong()) and 0xFFFFFFFFL
        hash = (hash * 0x01000193L) and 0xFFFFFFFFL
    }
    return ((hash % 10_000L).toFloat()) / 10_000f
}

/** ケースの1区切りに描く、斜めの白い光の帯の区切り内座標。 */
internal data class CrystalSweepBand(
    val topCenterX: Float,
    val bottomCenterX: Float,
    val halfWidth: Float,
    val slope: Float,
    val peakAlpha: Float
)

private const val SWEEP_ACTIVE_FRACTION = 0.28f
private const val SWEEP_SLOPE = 0.34f

/**
 * 棚をよぎる光（11秒周期）の、各区切り（Month / Row / Detail）での帯の位置。
 *
 * **区切りの境で帯がずれないよう、区切りごとの局所 y ではなく一覧の窓の中の y（[segmentYInViewport]）で傾きを通す。**
 * 隣り合う2つの区切りで `次の上端 y == 前の下端 y` なら、`前の bottomCenterX == 次の topCenterX` になり1本の帯につながる。
 */
internal fun crystalCaseSweepBand(
    clock: CrystalGalleryClock,
    caseWidth: Float,
    viewportHeight: Float,
    segmentYInViewport: Float,
    segmentHeight: Float
): CrystalSweepBand? {
    if (!clock.animatorsEnabled || caseWidth <= 0f || viewportHeight <= 0f || segmentHeight <= 0f) return null
    val phase = clock.phase(CRYSTAL_SWEEP_PERIOD_SECONDS)
    if (phase >= SWEEP_ACTIVE_FRACTION) return null
    val progress = phase / SWEEP_ACTIVE_FRACTION
    val halfWidth = (caseWidth * 0.16f).coerceAtLeast(36f)
    val startBaseX = -viewportHeight * SWEEP_SLOPE - halfWidth * 1.4f
    val endBaseX = caseWidth + halfWidth * 1.4f
    val baseX = startBaseX + (endBaseX - startBaseX) * progress
    val topX = baseX + segmentYInViewport * SWEEP_SLOPE
    val bottomX = baseX + (segmentYInViewport + segmentHeight) * SWEEP_SLOPE
    return CrystalSweepBand(
        topCenterX = topX,
        bottomCenterX = bottomX,
        halfWidth = halfWidth,
        slope = SWEEP_SLOPE,
        peakAlpha = CRYSTAL_SWEEP_PEAK_ALPHA
    )
}

private const val SPARKLE_ACTIVE_FRACTION = 0.42f

/** 棚の宝石の星（2つ）の瞬きの強さ（0f..1f）。2つの星は半周期ずらして交互に瞬かせる。 */
internal fun crystalShelfSparkleIntensity(
    clock: CrystalGalleryClock,
    phaseOffset: Float,
    starIndex: Int
): Float {
    if (!clock.animatorsEnabled) return 0f
    val p = clock.phase(CRYSTAL_SPARKLE_PERIOD_SECONDS, phaseOffset + starIndex * 0.5f)
    if (p >= SPARKLE_ACTIVE_FRACTION) return 0f
    val s = sin((p / SPARKLE_ACTIVE_FRACTION).toDouble() * PI).toFloat()
    return (s * s).coerceIn(0f, 1f)
}

/** 開いた額の大きな宝石の、テーブル角の星1つの瞬きの強さ（0.22f..1f）。 */
internal fun crystalDetailSparkleIntensity(
    clock: CrystalGalleryClock,
    phaseOffset: Float
): Float {
    if (!clock.animatorsEnabled) return 1f
    val p = clock.phase(CRYSTAL_SPARKLE_PERIOD_SECONDS, phaseOffset)
    val wave = (0.5 - 0.5 * cos(p.toDouble() * 2.0 * PI)).toFloat()
    return (0.22f + 0.78f * wave * wave).coerceIn(0f, 1f)
}

/** 宝石の面を左から右へ横切る光の筋の状態。[progress] は 0f..1f、[intensity] は輝度の係数 0f..1f。 */
internal data class CrystalGemStreak(val progress: Float, val intensity: Float)

/**
 * 宝石の光の筋を構成する1本の斜め帯の座標と法線グラデーション端点。
 * 帯の中心線（`topCenterX` → `bottomCenterX`）上で常にグラデーション位置 `t = 0.5`（[peakAlpha]）、
 * 左右の縁（`±halfWidth`）で `t = 0` / `t = 1`（透明）になるよう法線方向へ端点を置く。
 */
internal data class CrystalStreakBlade(
    val topCenterX: Float,
    val bottomCenterX: Float,
    val halfWidth: Float,
    val height: Float,
    val gradientStartX: Float,
    val gradientStartY: Float,
    val gradientEndX: Float,
    val gradientEndY: Float,
    val peakAlpha: Float
) {
    /** 点 ([x], [y]) がこの帯の中にあれば `TileMode.Clamp` の線形グラデーションが返すアルファ（0f..[peakAlpha]）を返す。 */
    fun alphaAt(x: Float, y: Float): Float {
        if (height <= 0f || halfWidth <= 0f || peakAlpha <= 0f || y < 0f || y > height) return 0f
        val centerAtY = topCenterX + (bottomCenterX - topCenterX) * (y / height)
        if (x < centerAtY - halfWidth || x > centerAtY + halfWidth) return 0f
        val dx = gradientEndX - gradientStartX
        val dy = gradientEndY - gradientStartY
        val denom = dx * dx + dy * dy
        if (denom <= 0f) return 0f
        val t = (((x - gradientStartX) * dx + (y - gradientStartY) * dy) / denom).coerceIn(0f, 1f)
        val triangle = if (t <= 0.5f) t * 2f else (1f - t) * 2f
        return peakAlpha * triangle.coerceIn(0f, 1f)
    }
}

private const val STREAK_ACTIVE_FRACTION = 0.24f

/** 宝石の光の筋（5.5秒周期）。周期の一部の間だけ鋭い光沢が左から右へ走り、残りは静かに休む。 */
internal fun crystalGemStreak(
    clock: CrystalGalleryClock,
    phaseOffset: Float
): CrystalGemStreak? {
    if (!clock.animatorsEnabled) return null
    val p = clock.phase(CRYSTAL_STREAK_PERIOD_SECONDS, phaseOffset)
    if (p >= STREAK_ACTIVE_FRACTION) return null
    val u = (p / STREAK_ACTIVE_FRACTION).coerceIn(0f, 1f)
    val fade = sin(u.toDouble() * PI).toFloat().coerceIn(0f, 1f)
    return CrystalGemStreak(progress = u, intensity = fade)
}

/**
 * 宝石の光の筋の二重反射（主の筋＋控えめな細い副の筋）の描画座標。
 * どちらの筋も帯の中心線を基準に法線方向へグラデーションを張るため、上端から下端まで細い副の筋も消えずに光り、2本の間には透明な谷ができる。
 */
internal fun crystalGemStreakBlades(
    width: Float,
    height: Float,
    streak: CrystalGemStreak
): List<CrystalStreakBlade> {
    if (width <= 0f || height <= 0f) return emptyList()
    val peakAlpha = (0.72f * streak.intensity).coerceIn(0f, 1f)
    if (peakAlpha <= 0.005f) return emptyList()
    val sweepX = (-0.45f + streak.progress * 1.9f) * width
    val topShift = height * 0.42f * 0.35f
    val slope = -2f * topShift / height
    val norm = kotlin.math.hypot(1f, slope)
    val nx = 1f / norm
    val ny = -slope / norm
    val midY = height / 2f

    fun blade(offsetX: Float, halfWidth: Float, alpha: Float): CrystalStreakBlade {
        val midX = sweepX + offsetX
        val perpSpan = halfWidth / norm
        return CrystalStreakBlade(
            topCenterX = midX + topShift,
            bottomCenterX = midX - topShift,
            halfWidth = halfWidth,
            height = height,
            gradientStartX = midX - nx * perpSpan,
            gradientStartY = midY - ny * perpSpan,
            gradientEndX = midX + nx * perpSpan,
            gradientEndY = midY + ny * perpSpan,
            peakAlpha = alpha
        )
    }

    return listOf(
        blade(offsetX = 0f, halfWidth = width * 0.10f, alpha = peakAlpha),
        blade(offsetX = width * 0.17f, halfWidth = width * 0.04f, alpha = peakAlpha * 0.48f)
    )
}

/**
 * 開いた額の宝石の上下オフセット（dp）。
 * 低い窓で舞台が縮むとき（[stageScale] < 1f）は振幅も同じ比で縮め、`clipToBounds` の舞台に収める。
 */
internal fun crystalDetailFloatOffsetDp(
    clock: CrystalGalleryClock,
    stageScale: Float = 1f
): Float {
    if (!clock.animatorsEnabled) return 0f
    val p = clock.phase(CRYSTAL_FLOAT_PERIOD_SECONDS)
    val amplitude = (CRYSTAL_FLOAT_RANGE_DP / 2f) * stageScale.coerceAtLeast(0f)
    return (sin(p.toDouble() * 2.0 * PI).toFloat()) * amplitude
}

/** 魔法陣の外の輪（時計回り）と内の輪（逆回転）の角度（度）。 */
internal data class CrystalMagicCircleAngles(val outerDegrees: Float, val innerDegrees: Float)

internal fun crystalMagicCircleAngles(clock: CrystalGalleryClock): CrystalMagicCircleAngles {
    if (!clock.animatorsEnabled) return CrystalMagicCircleAngles(0f, 0f)
    val outer = clock.phase(CRYSTAL_MAGIC_OUTER_PERIOD_SECONDS) * 360f
    val inner = -clock.phase(CRYSTAL_MAGIC_INNER_PERIOD_SECONDS) * 360f
    return CrystalMagicCircleAngles(outerDegrees = outer, innerDegrees = inner)
}

/** 開いた額の舞台を昇る光の粒1つの定義（比率座標・月光色）。 */
internal data class CrystalMoteSpec(
    val xFraction: Float,
    val phaseOffset: Float,
    val radiusDp: Float,
    val driftDp: Float,
    val argb: Long
)

/** 光の粒の1フレームの位置と不透明度。 */
internal data class CrystalMoteFrame(
    val xFraction: Float,
    val driftDp: Float,
    val yFraction: Float,
    val radiusDp: Float,
    val alpha: Float,
    val argb: Long
)

/** 開いた額の舞台で瞬く星屑1つの定義（比率座標・月光色）。 */
internal data class CrystalStardustSpec(
    val xFraction: Float,
    val yFraction: Float,
    val phaseOffset: Float,
    val radiusDp: Float,
    val argb: Long
)

internal val CrystalStageMotes: List<CrystalMoteSpec> = listOf(
    CrystalMoteSpec(xFraction = 0.22f, phaseOffset = 0.05f, radiusDp = 2.1f, driftDp = 6f, argb = 0xFFE6F0FF),
    CrystalMoteSpec(xFraction = 0.34f, phaseOffset = 0.27f, radiusDp = 1.5f, driftDp = -5f, argb = 0xFFB8E8FF),
    CrystalMoteSpec(xFraction = 0.45f, phaseOffset = 0.53f, radiusDp = 2.4f, driftDp = 4f, argb = 0xFFFFFFFF),
    CrystalMoteSpec(xFraction = 0.56f, phaseOffset = 0.16f, radiusDp = 1.6f, driftDp = -6f, argb = 0xFFD8E8FF),
    CrystalMoteSpec(xFraction = 0.67f, phaseOffset = 0.72f, radiusDp = 2.0f, driftDp = 5f, argb = 0xFFB8E8FF),
    CrystalMoteSpec(xFraction = 0.78f, phaseOffset = 0.39f, radiusDp = 1.4f, driftDp = -4f, argb = 0xFFE6F0FF),
    CrystalMoteSpec(xFraction = 0.29f, phaseOffset = 0.84f, radiusDp = 1.8f, driftDp = 5f, argb = 0xFFFFFFFF),
    CrystalMoteSpec(xFraction = 0.71f, phaseOffset = 0.61f, radiusDp = 1.9f, driftDp = -5f, argb = 0xFFD8E8FF)
)

internal val CrystalStageStardust: List<CrystalStardustSpec> = listOf(
    CrystalStardustSpec(xFraction = 0.16f, yFraction = 0.22f, phaseOffset = 0.10f, radiusDp = 3.4f, argb = 0xFFE6F0FF),
    CrystalStardustSpec(xFraction = 0.84f, yFraction = 0.20f, phaseOffset = 0.42f, radiusDp = 3.0f, argb = 0xFFB8E8FF),
    CrystalStardustSpec(xFraction = 0.14f, yFraction = 0.64f, phaseOffset = 0.73f, radiusDp = 2.6f, argb = 0xFFFFFFFF),
    CrystalStardustSpec(xFraction = 0.86f, yFraction = 0.68f, phaseOffset = 0.26f, radiusDp = 3.2f, argb = 0xFFE6F0FF),
    CrystalStardustSpec(xFraction = 0.26f, yFraction = 0.82f, phaseOffset = 0.58f, radiusDp = 2.4f, argb = 0xFFB8E8FF),
    CrystalStardustSpec(xFraction = 0.75f, yFraction = 0.80f, phaseOffset = 0.89f, radiusDp = 2.8f, argb = 0xFFFFFFFF),
    CrystalStardustSpec(xFraction = 0.31f, yFraction = 0.14f, phaseOffset = 0.33f, radiusDp = 2.3f, argb = 0xFFD8E8FF),
    CrystalStardustSpec(xFraction = 0.69f, yFraction = 0.15f, phaseOffset = 0.67f, radiusDp = 2.5f, argb = 0xFFE6F0FF)
)

/** 光の粒（7秒周期）の現在位置と不透明度。アニメーション無効なら描かない（null）。 */
internal fun crystalMoteFrame(clock: CrystalGalleryClock, spec: CrystalMoteSpec): CrystalMoteFrame? {
    if (!clock.animatorsEnabled) return null
    val p = clock.phase(CRYSTAL_MOTE_PERIOD_SECONDS, spec.phaseOffset)
    val fade = sin(p.toDouble() * PI).toFloat().coerceIn(0f, 1f)
    val sway = sin(p.toDouble() * 2.0 * PI).toFloat() * spec.driftDp
    return CrystalMoteFrame(
        xFraction = spec.xFraction,
        driftDp = sway,
        yFraction = 0.92f - p * 0.84f,
        radiusDp = spec.radiusDp,
        alpha = 0.72f * fade,
        argb = spec.argb
    )
}

/** 星屑（3.6秒周期）の瞬きの強さ（0f..1f）。アニメーション無効なら描かない（0f）。 */
internal fun crystalStardustIntensity(clock: CrystalGalleryClock, spec: CrystalStardustSpec): Float {
    if (!clock.animatorsEnabled) return 0f
    val p = clock.phase(CRYSTAL_STARDUST_PERIOD_SECONDS, spec.phaseOffset)
    val wave = (0.5 - 0.5 * cos(p.toDouble() * 2.0 * PI)).toFloat()
    return (wave * wave).coerceIn(0f, 1f)
}

/**
 * 宝石の静止形状（外形・16面の切り子・鏡面・内部透過のブラシ）を識別する鍵。
 * 寸法・分野・継ぎ目色が変わらない限り、時計が進んでも同じキャッシュを使い回す。
 */
internal data class CrystalGemCacheKey(
    val widthPx: Float,
    val heightPx: Float,
    val fields: List<com.example.newproject.model.NoteField>,
    val seamArgb: ULong
)

/** 宝石の静止キャッシュを保持し、鍵が変わったときだけ [build] を1回呼ぶメモ。 */
internal class CrystalGemCacheMemo<T : Any> {
    private var lastKey: CrystalGemCacheKey? = null
    private var cached: T? = null
    var buildCount: Int = 0
        private set

    fun getOrBuild(key: CrystalGemCacheKey, build: () -> T): T {
        val existing = cached
        if (existing != null && lastKey == key) {
            return existing
        }
        buildCount++
        return build().also {
            lastKey = key
            cached = it
        }
    }
}

