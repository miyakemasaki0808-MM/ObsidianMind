package com.example.newproject.ui.component

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * 書く面かキーボードが本文に重なっている間、**読む位置と到達率を、利用者が自分で送ったときだけ動かす**（→ features/margin_pane.md §5.5）。
 *
 * その間は上の操作と再会カードの出入り・シートとキーボードの動き・窓の大きさの変更で、本文の一覧の高さが何度も替わる。
 * 一瞬でも高くなると、見ていない末尾が「見えた」と報告され（最深到達点は下がらない）、末尾近くの読む位置は手前へ縮んで戻らない。
 * 高さの側をそろえようとすると、動く順序の組み合わせの数だけ抜け道が残る。
 *
 * - 報告は [held] の間、利用者が送った分だけ通す（→ [ReadingProgressReporter]・NoteSpread）
 * - 利用者が最後に置いた位置を覚え、何も重ならなくなったら、動いた分をそこへ戻す
 */
@Stable
internal class ReadingHold(private var block: Int, private var offset: Int) {
    /** 組んだ時点で重なっているか。 */
    var covered by mutableStateOf(false)

    /** 動きの途中で替わる重なり（シートの位置・キーボードの高さ）。 */
    var coveredNow: () -> Boolean by mutableStateOf({ false })

    /** 重なりが無くなってから、本文の配置が落ち着くまで。 */
    private var settling by mutableStateOf(false)

    val held: Boolean get() = covered || coveredNow() || settling

    /**
     * [request] は本文の位置を書いた要求の番号。進んだら、その送り先を利用者が置いた位置として扱う。
     * [onReturn] は動いた位置を戻す口（位置を書く経路は BodyPosition に1本化している）。
     */
    suspend fun follow(listState: LazyListState, request: () -> Long, onReturn: (block: Int, offset: Int) -> Unit) = coroutineScope {
        launch {
            snapshotFlow { covered || coveredNow() }.collectLatest { over ->
                if (over) {
                    settling = true
                } else if (settling) {
                    // 上の操作と再会カードは、重なりが無くなった後の組み直しで戻る。戻る前の配置はまだ高い。
                    repeat(SETTLE_FRAMES) { withFrameNanos { } }
                    val moved = listState.firstVisibleItemIndex != block || listState.firstVisibleItemScrollOffset != offset
                    if (moved && !listState.isScrollInProgress) onReturn(block, offset)
                    settling = false
                }
            }
        }
        var wasScrolling = false
        var lastRequest = request()
        snapshotFlow {
            Placement(held, listState.isScrollInProgress, request(), listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }.collect { now ->
            // 送り終わりは、最後の1画素と同じときに届くことがある。
            if (!now.held || now.scrolling || wasScrolling || now.request != lastRequest) {
                block = now.block
                offset = now.offset
            }
            wasScrolling = now.scrolling
            lastRequest = now.request
        }
    }

    private data class Placement(val held: Boolean, val scrolling: Boolean, val request: Long, val block: Int, val offset: Int)

    companion object {
        private const val SETTLE_FRAMES = 2

        val Saver: Saver<ReadingHold, IntArray> = Saver(
            save = { intArrayOf(it.block, it.offset) },
            restore = { ReadingHold(it[0], it[1]) }
        )
    }
}

/** 覚えた位置は画面の保存値に置く。窓の大きさが変わると画面ごと作り直され、縮んだ後の位置だけが残るため。 */
@Composable
internal fun rememberReadingHold(
    listState: LazyListState,
    covered: Boolean,
    coveredNow: () -> Boolean,
    request: () -> Long,
    onReturn: (block: Int, offset: Int) -> Unit
): ReadingHold {
    val hold = rememberSaveable(listState, saver = ReadingHold.Saver) {
        ReadingHold(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
    }
    val currentRequest by rememberUpdatedState(request)
    val currentOnReturn by rememberUpdatedState(onReturn)
    SideEffect {
        hold.covered = covered
        hold.coveredNow = coveredNow
    }
    LaunchedEffect(hold, listState) { hold.follow(listState, { currentRequest() }) { block, offset -> currentOnReturn(block, offset) } }
    return hold
}
