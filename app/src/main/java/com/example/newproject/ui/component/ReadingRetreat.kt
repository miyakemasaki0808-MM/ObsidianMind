package com.example.newproject.ui.component

import androidx.compose.ui.unit.Dp
import com.example.newproject.domain.markdown.MarkdownBlock
import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.newproject.ui.screen.DESK_BAR_HIDE_MILLIS
import com.example.newproject.ui.screen.DESK_MOTION_MILLIS
import kotlin.math.roundToInt

// 読むときに下のタブバーを退かせる（→ docs/dev/system/theme_and_ui_refactor.md 判断11）。

/** 続けてこれだけ読み進めたら、タブバーを退かせる。 */
private val RETREAT_AFTER = 32.dp

/** 続けてこれだけ戻したら、タブバーを出す。 */
private val RETURN_AFTER = 24.dp

/** 利用者が送った量を数え、タブバーの出入りを決める。向きが替わるたびに数え直す。 */
internal class RetreatMeter(private val retreatAfterPx: Float, private val returnAfterPx: Float) {
    private var forward = 0f
    private var back = 0f

    /** [forwardPx] だけ読み進めた（負なら戻した）。退かせるなら真、出すなら偽、今のままなら null。[roomAhead] は、退かせて見える続きがあるか。 */
    fun scrolled(forwardPx: Float, roomAhead: Boolean): Boolean? {
        if (forwardPx > 0f) {
            forward += forwardPx
            back = 0f
        } else if (forwardPx < 0f) {
            back -= forwardPx
            forward = 0f
        }
        return when {
            forward >= retreatAfterPx && roomAhead -> true
            back >= returnAfterPx -> false
            else -> null
        }
    }

    fun reset() {
        forward = 0f
        back = 0f
    }
}

/** タブバーが出入りする動き。バーと本文の伸び縮みで同じものを使う。 */
internal fun bottomBarMotion(shown: Boolean): FiniteAnimationSpec<Float> =
    if (shown) tween(DESK_MOTION_MILLIS, easing = FastOutSlowInEasing) else tween(DESK_BAR_HIDE_MILLIS, easing = FastOutLinearInEasing)

/**
 * 本文の一覧 [listState] を読み進めたら [cover] のタブバーを退かせる修飾子。**状態はこの画面の中だけに置く** — ノートを替える・画面を離れる・作り直すと出た状態から始まる。
 *
 * - 数えるのは利用者が自分で送った分だけ。見出しやリンクへの送りでは動かさない
 * - [blocks] は一覧に並ぶ本文。続きが残り少ない所では退かせない
 * - 先頭と末尾では出す。読み終えた人の次の操作は、別のタブか別のノートである
 * - [startOver] が替わったら（ノート・並べ方）、出た状態から始める
 * - [active] が偽の間（余白メモのシート）と、別の画面へ移る途中は退かせない
 * - **読み上げで触って探している間も退かせない。** 退くとタブが読み上げから消え、送って出し直せることに気づけない
 */
@Composable
internal fun Modifier.retreatsBottomBar(cover: BottomBarCover?, listState: LazyListState, active: Boolean, blocks: List<MarkdownBlock>, startOver: Any?): Modifier {
    if (cover == null) return this
    val density = LocalDensity.current
    val enabled = active && cover.noteInFront && !touchExplorationEnabled()
    val currentEnabled by rememberUpdatedState(enabled)
    val meter = remember(density) { with(density) { RetreatMeter(RETREAT_AFTER.toPx(), RETURN_AFTER.toPx()) } }
    val reach = animateFloatAsState(if (cover.readingAhead) 1f else 0f, bottomBarMotion(shown = !cover.readingAhead), label = "readingAhead")
    SideEffect { cover.reach = { reach.value } }
    DisposableEffect(cover) {
        onDispose {
            cover.readingAhead = false
            cover.reach = { 0f }
        }
    }
    LaunchedEffect(cover, enabled, startOver) {
        meter.reset()
        cover.readingAhead = false
    }
    LaunchedEffect(cover, listState, meter) {
        snapshotFlow { listState.canScrollForward && listState.canScrollBackward }.collect { between ->
            if (!between) {
                meter.reset()
                cover.readingAhead = false
            }
        }
    }
    val currentBlocks by rememberUpdatedState(blocks)
    val connection = remember(cover, listState, meter, density) {
        object : NestedScrollConnection {
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (currentEnabled) meter.scrolled(-consumed.y, listState.hasMoreThan(cover.barHeight, currentBlocks, density))?.let { cover.readingAhead = it }
                return Offset.Zero
            }
        }
    }
    return nestedScroll(connection)
}

/**
 * 見えている最後の項目の下端 [lastBottom] から先に、[px] を超える続きがあるか。[unseen] は、まだ組まれていない項目のいちばん低い高さ（上の間を含む）。
 * **多く見積もらない** — 多いと、末尾の手前で退いてすぐ出直す。少なければ、退くのが控えめになるだけで済む。末尾の余白は、見せる続きではないので数えない。
 */
internal fun hasRoomAhead(lastBottom: Int, viewportEnd: Int, px: Int, unseen: Sequence<Int>): Boolean {
    var room = lastBottom - viewportEnd
    return room > px || unseen.any { room += it; room > px }
}

/** 組まれる前に分かる、ブロックのいちばん低い高さ。字が必ず1行は出るものだけを数える — 中身の無い引用は、上下の余白しか持たない。 */
internal fun leastHeight(block: MarkdownBlock): Dp = when (block) {
    is MarkdownBlock.Heading, is MarkdownBlock.Paragraph, is MarkdownBlock.ListBlock, is MarkdownBlock.CodeBlock, is MarkdownBlock.Table -> 16.dp
    is MarkdownBlock.Blockquote, is MarkdownBlock.Image, MarkdownBlock.HorizontalRule -> 0.dp
}

private fun LazyListState.hasMoreThan(px: Int, blocks: List<MarkdownBlock>, density: Density): Boolean {
    val layout = layoutInfo
    val last = layout.visibleItemsInfo.lastOrNull() ?: return false
    val unseen = (last.index + 1 until blocks.size).asSequence().map { with(density) { leastHeight(blocks[it]).roundToPx() } + layout.mainAxisItemSpacing }
    return hasRoomAhead(last.offset + last.size, layout.viewportEndOffset, px, unseen)
}

@Composable
private fun touchExplorationEnabled(): Boolean {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager }
    var enabled by remember(manager) { mutableStateOf(manager.isTouchExplorationEnabled) }
    DisposableEffect(manager) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { enabled = it }
        manager.addTouchExplorationStateChangeListener(listener)
        enabled = manager.isTouchExplorationEnabled
        onDispose { manager.removeTouchExplorationStateChangeListener(listener) }
    }
    return enabled
}

/**
 * 窓の下端まで続く本文の紙が、一覧の下に空ける範囲。ふだんは [full]（→ [readerEndInsets]）で、タブバーが退いた分 [reach] だけ [floor] まで縮む。
 *
 * **縮めた分 [extended] は、一覧の末尾の余白へ同じだけ足す。** 一覧の高さだけを伸ばすと、末尾の近くで読む位置が手前へ縮み、
 * 伸び縮みのたびに末尾に着いたり離れたりしてバーが出入りを繰り返す。両方を同じだけ変えると、送れる範囲と、
 * 読了を数える線（末尾の余白を除いた下端 → [ReadingProgressReporter]）はどちらも変わらない。
 */
@Stable
internal class ReaderPaperEnd(private val full: WindowInsets, private val floor: WindowInsets, private val reach: () -> Float) : WindowInsets {
    fun extended(density: Density): Int = ((full.getBottom(density) - floor.getBottom(density)).coerceAtLeast(0) * reach()).roundToInt()

    override fun getLeft(density: Density, layoutDirection: LayoutDirection) = 0
    override fun getTop(density: Density) = 0
    override fun getRight(density: Density, layoutDirection: LayoutDirection) = 0
    override fun getBottom(density: Density) = full.getBottom(density) - extended(density)
}

/** 伸びた本文は、ジェスチャーの線の後ろまで続け、押せるナビゲーションのボタンは避ける。 */
@Composable
internal fun readerPaperEnd(): ReaderPaperEnd {
    val cover = LocalBottomBarCover.current
    val full = readerEndInsets()
    val floor = WindowInsets.tappableElement
    return remember(cover, full, floor) { ReaderPaperEnd(full, floor) { cover?.reach?.invoke() ?: 0f } }
}
