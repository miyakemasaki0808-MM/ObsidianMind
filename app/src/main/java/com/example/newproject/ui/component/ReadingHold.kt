package com.example.newproject.ui.component

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import com.example.newproject.ui.screen.BodyPlace
import com.example.newproject.ui.screen.BodyPosition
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
 *
 * 位置は、本文の位置のどの番号の書き込みまで見たか（[seenRequest]）と一組で覚える。
 * **画面を離れている間に別のノートが開くことがある** — 番号を見ないと、離れたノートの位置を開いたノートへ当てる。
 */
@Stable
internal class ReadingHold(private var block: Int, private var offset: Int, private var seenRequest: Long) {
    /** 組んだ時点で重なっているか。 */
    var covered by mutableStateOf(false)

    /** 動きの途中で替わる重なり（シートの位置・キーボードの高さ）。 */
    var coveredNow: () -> Boolean by mutableStateOf({ false })

    /** 重なりが無くなってから、本文の配置が落ち着くまで。 */
    private var settling by mutableStateOf(false)

    val held: Boolean get() = covered || coveredNow() || settling

    /**
     * 重なっている間に一覧が動いた分を除いた、利用者が最後に置いた位置。一覧の今の位置がそのまま正しければ null
     * （重なっていないか、[request] の書き込みをまだ見ていない）。
     */
    fun kept(request: Long): BodyPlace? = if (held && request == seenRequest) BodyPlace(block, offset) else null

    /** 本文の位置に新しい書き込みがあれば、その送り先を利用者が置いた位置として扱う。 */
    suspend fun follow(position: BodyPosition) = coroutineScope {
        val listState = position.listState
        val request = { position.lastRequest.request }
        launch {
            snapshotFlow { covered || coveredNow() }.collectLatest { over ->
                if (over) {
                    settling = true
                } else if (settling) {
                    // 上の操作と再会カードは、重なりが無くなった後の組み直しで戻る。戻る前の配置はまだ高い。
                    repeat(SETTLE_FRAMES) { withFrameNanos { } }
                    val moved = listState.firstVisibleItemIndex != block || listState.firstVisibleItemScrollOffset != offset
                    // 待っている間に新しい送りが来ていれば、そちらが勝つ。下の見張りは、まだ気づいていないことがある。
                    if (moved && request() == seenRequest && !listState.isScrollInProgress) position.returnTo(block, offset)
                    settling = false
                }
            }
        }
        val reader = ReaderScroll()
        snapshotFlow { Triple(held, position.lastRequest, listState.placement()) }.collect { (held, request, now) ->
            val byReader = reader.moved(now)
            if (!held || byReader) {
                block = now.block
                offset = now.offset
            } else if (request.request != seenRequest) {
                // 一覧からは読まない。気づいた時点で、もう高さに合わせて手前へ縮んでいることがある。
                block = request.blockIndex
                offset = request.offset
            }
            seenRequest = request.request
        }
    }

    companion object {
        private const val SETTLE_FRAMES = 2

        /** **保存値は型を確かめて受け取る** — アプリの更新をまたぐと形の違う値が届き、そのまま受けると読書画面を開けない。 */
        val Saver: Saver<ReadingHold, Any> = Saver(
            save = { longArrayOf(it.block.toLong(), it.offset.toLong(), it.seenRequest) },
            restore = { saved ->
                (saved as? LongArray)?.takeIf { it.size == SAVED_SIZE }?.let { (block, offset, seen) ->
                    ReadingHold(block.toInt(), offset.toInt(), seen)
                }
            }
        )

        private const val SAVED_SIZE = 3
    }
}

/** 本文の一覧の今の置かれ方。[viewport] は一覧の高さ（px）。 */
internal data class ListPlacement(val block: Int, val offset: Int, val viewport: Int, val scrolling: Boolean)

internal fun LazyListState.placement() =
    ListPlacement(firstVisibleItemIndex, firstVisibleItemScrollOffset, layoutInfo.viewportSize.height, isScrollInProgress)

/**
 * 利用者が自分で送って位置が動いたかを、続けて届く置かれ方から見分ける。
 * **送っている最中かだけでは見分けない** — 指を置いたまま、または慣性の途中で一覧の高さが替わると、広がって見えた分まで送ったことになる。
 * 高さが替わった回は、動いていても数えない（末尾の近くでは、高くなっただけで位置が縮む）。
 */
internal class ReaderScroll {
    private var last: ListPlacement? = null

    fun moved(now: ListPlacement): Boolean {
        val before = last
        last = now
        // 送り終わりは、最後の1画素と同じときに届くことがある。
        return before != null && (now.scrolling || before.scrolling) && now.viewport == before.viewport &&
            (now.block != before.block || now.offset != before.offset)
    }
}

/**
 * 覚えた位置は画面の保存値に置く。窓の大きさが変わると画面ごと作り直され、縮んだ後の位置だけが残るため。
 * [position] にも覚えた位置を渡す（→ [BodyPosition.place]）。
 */
@Composable
internal fun rememberReadingHold(
    position: BodyPosition,
    covered: Boolean,
    coveredNow: () -> Boolean
): ReadingHold {
    val listState = position.listState
    val hold = rememberSaveable(listState, saver = ReadingHold.Saver) {
        ReadingHold(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset, position.lastRequest.request)
    }
    SideEffect {
        hold.covered = covered
        hold.coveredNow = coveredNow
        position.hold = hold
    }
    LaunchedEffect(hold, position) { hold.follow(position) }
    return hold
}
