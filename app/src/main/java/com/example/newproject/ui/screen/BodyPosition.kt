package com.example.newproject.ui.screen

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.newproject.ui.component.ReadingHold
import com.example.newproject.ui.markdown.EndSpace
import com.example.newproject.ui.markdown.EndSpaceSnapshot
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.random.Random

/**
 * 本文の一覧の位置を書く口（→ features/note_spread.md §5「位置の書き込み」・§6 の監査表）。
 * **本文の位置を書く経路はすべてここを通す。** Activity で本文の一覧の状態と一緒に1つだけ作る。
 *
 * - 書き込みは `requestScrollToItem` — 一覧が一度も組まれていなくても効く。`scrollToItem` は一覧の初回の配置を待つので、見開きの間に呼ぶと効かない
 * - 書くたびに要求の番号を進める（[lastRequest]）。同じ値の送りも見開きが見分けられるように
 * - アニメーションで送る口（[animateTo]）の Job は1本だけ持ち、次の書き込みで取り消す。遅れて終わった送りが新しい位置を上書きしない
 * - **番号は、口を見分ける値（[port]）と一緒に画面の保存値に置き、作り直しても続きから数える**（→ [BodyPositionRequests]）。
 *   数え直すと、作り直す直前の書き込みと、作り直しで戻っただけの位置を見分けられない
 * - 見出しへ送るときは [placeAtTop] を使う。末尾に近い見出しでも上端に置けるよう、[endSpace] に末尾の余白を足す。
 *   余白は次の書き込み（[moveTo]）で消すので、ほかのノートや先頭からの読み直しには残らない。
 *   **[endSpace] は画面の保存値に置いたものを渡す**（→ rememberEndSpace）。別の一覧（全画面）から戻るときは [takeOver] で余白ごと引き継ぐ
 * - 開いたノートの解析を待つ始まり（[pendingStart]）も位置と一緒に持ち、**ほかの書き込みが来たら捨てる。** 画面ごとに持つと、
 *   その画面が出ていない間に開き直した同じノートを、解析が届いた後で古い位置へ送る
 */
@Stable
internal class BodyPosition(
    val listState: LazyListState,
    /** 見出しを上端に置くための本文の末尾の余白。本文の一覧へ渡す（→ [EndSpace]）。 */
    val endSpace: EndSpace = EndSpace(),
    pendingStart: MutableState<PendingNoteStart?> = mutableStateOf(null),
    private val requests: BodyPositionRequests = BodyPositionRequests(listState.firstVisibleItemIndex)
) {
    /** 解析が届いたら置き直す始まり（→ [rememberNoteStart]）。待っていなければ null。 */
    var pendingStart by pendingStart
        private set

    val port: Long get() = requests.port

    private var animation: Job? = null

    /** 書く面が重なっている間の位置を覚えている側。**画面を離れても外さない** — ほかのタブからノートを開くときも、覚えた位置を控える。 */
    var hold: ReadingHold? = null

    /**
     * 利用者が読んでいる位置。**別の画面や戻り先へ運ぶときは、一覧ではなくここから取る。**
     * 書く面やキーボードが重なっている間、一覧は高さの変化で手前へ動いていることがある（→ [ReadingHold]）。
     */
    val place: BodyPlace
        get() = hold?.kept(lastRequest.request) ?: BodyPlace(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)

    /** 最後の書き込み。見開きはこの番号が進んだのを見て、外からの送りなら読む位置を替える。 */
    val lastRequest: BodyPositionRequest get() = requests.last

    /** 開いたノートの始まりを置き、解析が届くのを待つ。 */
    fun startNote(start: PendingNoteStart) {
        put(start)
        pendingStart = start
    }

    /** [start] の位置を書くだけで、待たない。 */
    fun put(start: PendingNoteStart) =
        if (start.endSpace == null) moveTo(start.block) else takeOver(start.block, start.offset, start.endSpace)

    /** 待っている始まりを使い終えたか、待つ意味が無くなった。 */
    fun finishStart() {
        pendingStart = null
    }

    fun moveTo(block: Int, offset: Int = 0, source: BodyPositionSource = BodyPositionSource.External) {
        supersede()
        endSpace.clear()
        listState.requestScrollToItem(block, offset)
        requests.record(block, source, offset)
    }

    /** [block] を上端に置く。末尾に近くて一覧が届かなければ、本文の一覧が足りない分の余白を足して送り直す。 */
    fun placeAtTop(block: Int) {
        moveTo(block)
        endSpace.want(block)
    }

    /** 別の一覧（全画面）で読んでいた位置を、その位置を成り立たせていた余白ごと引き継ぐ（→ [EndSpace.restore]）。 */
    fun takeOver(block: Int, offset: Int, space: EndSpaceSnapshot) {
        supersede()
        endSpace.restore(space)
        listState.requestScrollToItem(block, offset)
        requests.record(block, BodyPositionSource.External, offset)
    }

    /**
     * 書く面やキーボードで一覧の高さが替わり、動いてしまった位置を元へ戻す（→ ReadingHold）。
     * 利用者の送りではないので、余白も残し、番号も進めない。
     */
    fun returnTo(block: Int, offset: Int) = listState.requestScrollToItem(block, offset)

    /** [from]（全画面）で読んでいる位置を、余白ごと引き継ぐ。解析を待つ始まりがあれば、位置の代わりにそれを引き取る。 */
    fun takeOver(from: BodyPosition) {
        if (takeStart(from)) return
        val place = from.place
        takeOver(place.block, place.offset, from.endSpace.snapshot(place.block, place.offset))
    }

    /**
     * [from] が解析を待っていれば、その始まりを引き取って待つ。**ふだんの画面と全画面が替わるときは、どちらの向きでも渡す** —
     * 残すと、見出しへの送りが裏の一覧だけに届き、出ている画面は先頭から始まる。
     *
     * @return 引き取ったか。
     */
    fun takeStart(from: BodyPosition): Boolean {
        val waiting = from.pendingStart ?: return false
        from.finishStart()
        startNote(waiting)
        return true
    }

    /** 縦の流しで、アニメーションで送る。**一覧が組まれていないとき（見開きの間）は [moveTo] を使う** — 初回の配置を待って終わらない。 */
    fun animateTo(scope: CoroutineScope, block: Int) {
        supersede()
        requests.record(block, BodyPositionSource.External)
        animation = scope.launch { listState.animateScrollToItem(block) }
    }

    fun cancelAnimation() {
        animation?.cancel()
        animation = null
    }

    /** 新しい書き込みが、送りの途中と、解析を待つ始まりに勝つ。 */
    private fun supersede() {
        cancelAnimation()
        pendingStart = null
    }
}

/** 本文の位置を書く口を [listState] と並べて持つ。**待っている始まりと書き込みの番号は画面の保存値に置く**（読み込みの途中で画面が作り直されても失わない）。 */
@Composable
internal fun rememberBodyPosition(listState: LazyListState, endSpace: EndSpace = remember(listState) { EndSpace() }): BodyPosition {
    val pendingStart = rememberSaveable { mutableStateOf<PendingNoteStart?>(null) }
    val requests = rememberSaveable(listState, saver = BodyPositionRequests.Saver) { BodyPositionRequests(listState.firstVisibleItemIndex) }
    return remember(listState) { BodyPosition(listState, endSpace, pendingStart, requests) }
}

/** 本文の位置。いちばん上のブロックと、その中のずれ（px）。 */
internal data class BodyPlace(val block: Int, val offset: Int)

/** 本文の一覧の位置の書き込みの出どころ。 */
internal enum class BodyPositionSource {
    /** リンク・続きから読む・節へ飛ぶ・ノートの始まり・全画面からの戻りなど、見開きの外からの送り。 */
    External,

    /** 見開きのめくりが決まって、読む位置を書き戻した。 */
    SpreadTurn
}

/** 本文の一覧の位置への1回の書き込み。[request] は書くたびに進む番号で、同じ値の送りも見分ける。[offset] は送り先のブロックの中のずれ（px）。 */
internal data class BodyPositionRequest(val request: Long, val blockIndex: Int, val source: BodyPositionSource, val offset: Int = 0)

/** 口を作った時点の番号。この番号はまだ何も書いていないことを表す。 */
internal const val FIRST_BODY_REQUEST = 0L

/** 書き込みの番号を数える。番号は位置の値と別に持つ — 同じ値を書いても位置の値は変わらない。[port] は、どの数え始めの番号かを見分ける値。 */
internal class BodyPositionRequests private constructor(val port: Long, first: BodyPositionRequest) {
    constructor(initialBlock: Int) : this(Random.nextLong(), BodyPositionRequest(FIRST_BODY_REQUEST, initialBlock, BodyPositionSource.External))

    var last by mutableStateOf(first)
        private set

    fun record(block: Int, source: BodyPositionSource, offset: Int = 0): BodyPositionRequest {
        last = BodyPositionRequest(last.request + 1, block, source, offset)
        return last
    }

    companion object {
        val Saver: Saver<BodyPositionRequests, LongArray> = Saver(
            save = { longArrayOf(it.port, it.last.request, it.last.blockIndex.toLong(), it.last.source.ordinal.toLong(), it.last.offset.toLong()) },
            restore = { (port, request, block, source, offset) ->
                BodyPositionRequests(port, BodyPositionRequest(request, block.toInt(), BodyPositionSource.entries[source.toInt()], offset.toInt()))
            }
        )
    }
}
