package com.example.newproject.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.snapshots.Snapshot
import com.example.newproject.ui.component.ReadingHold
import com.example.newproject.ui.markdown.EndSpaceSnapshot
import com.example.newproject.ui.screen.BodyPlace
import com.example.newproject.ui.screen.BodyPosition
import com.example.newproject.ui.screen.NoteReturn
import com.example.newproject.ui.screen.ReadingNote
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// 書く面が重なっている間に読む位置を保つ仕組み（→ features/margin_pane.md §5.5）の、フレームと書き込みの順。
class ReadingHoldTest {

    private val listState = LazyListState(20, 15)
    private val position = BodyPosition(listState)
    private val hold = ReadingHold(20, 15, seenRequest = position.lastRequest.request)
    private val clock = BroadcastFrameClock()

    /** 戻すと、押した見出しではなく、押す前に読んでいた所が出る。 */
    @Test
    fun `シートが消えて落ち着くのを待つ間に送った先は、覚えた位置で上書きされない`() = following {
        cover(true)
        cover(false)
        frame()
        // 送りを見張る側が気づくより先に、位置を戻す側が動く順。
        position.takeOver(17, 9, EndSpaceSnapshot(bottomPx = 120, block = 17, replace = false))
        frame()
        settle()

        assertEquals(17 to 9, place())
        assertEquals("末尾の余白", 120, position.endSpace.bottomPx)
    }

    @Test
    fun `シートが重なっている間に一覧だけが動いた分は、消えたら戻す`() = following {
        cover(true)
        listState.requestScrollToItem(12)
        settle()
        cover(false)
        frame()
        frame()
        settle()

        assertEquals(20 to 15, place())
    }

    /** 縮んだほうを覚えると、全画面で末尾まで読んだのに、戻った画面では手前から出る。 */
    @Test
    fun `シートが重なっている間に届いた送り先は、気づく前に一覧が縮んでいても覚える`() = following {
        cover(true)
        position.takeOver(53, 9, EndSpaceSnapshot(bottomPx = 0, block = null, replace = false))
        listState.requestScrollToItem(45)
        settle()
        cover(false)
        frame()
        frame()

        assertEquals(53 to 9, place())
    }

    /** 縮んだ位置を渡すと、全画面を閉じた後も、1つ前のノートへ戻ったときも、読んでいた所を失う。 */
    @Test
    fun `シートが重なっている間に一覧だけが動いても、運ぶのは読んでいた位置`() = following {
        position.hold = hold
        cover(true)
        listState.requestScrollToItem(12)
        settle()
        val tab = BodyPosition(LazyListState())
        val leaving = NoteReturn()

        tab.takeOver(from = position)
        leaving.leave(ReadingNote("vault", "ref:a", "a"), position)

        assertEquals(20 to 15, tab.listState.firstVisibleItemIndex to tab.listState.firstVisibleItemScrollOffset)
        assertEquals(20 to 15, leaving.point?.let { it.block to it.offset })

        position.moveTo(30)
        assertEquals("書いている間に送った先", BodyPlace(30, 0), position.place)
    }

    /** 端末が保存値を持ったままアプリを更新すると、型の違いで読書画面を開けない。 */
    @Test
    fun `形の違う保存値は使わず、今の一覧の位置から始める`() {
        assertNull(ReadingHold.Saver.restore(intArrayOf(20, 15)))
        assertNull(ReadingHold.Saver.restore(longArrayOf(20, 15)))
    }

    private fun following(steps: () -> Unit) = runBlocking {
        // Unconfined なので、フレームと書き込みの知らせを受けた側は、その場で動く。
        val job = launch(Dispatchers.Unconfined + clock) {
            hold.follow(position)
        }
        steps()
        job.cancel()
    }

    private fun cover(over: Boolean) {
        hold.covered = over
        settle()
    }

    private fun frame() = clock.sendFrame(0L)

    /** 書き込みを、見張っている側へ知らせる。 */
    private fun settle() = Snapshot.sendApplyNotifications()

    private fun place() = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
}
