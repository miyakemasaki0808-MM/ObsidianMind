package com.example.newproject.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.runtime.snapshots.Snapshot
import com.example.newproject.ui.component.ReadingHold
import com.example.newproject.ui.markdown.EndSpaceSnapshot
import com.example.newproject.ui.screen.BodyPosition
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
    private val hold = ReadingHold(20, 15, position.port, seenRequest = position.lastRequest.request)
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

    /** 端末が保存値を持ったままアプリを更新すると、型の違いで読書画面を開けない。 */
    @Test
    fun `形の違う保存値は使わず、今の一覧の位置から始める`() {
        val saver = ReadingHold.saver(position.port)
        assertNull(saver.restore(intArrayOf(20, 15)))
        assertNull(saver.restore(longArrayOf(20, 15)))
    }

    private fun following(steps: () -> Unit) = runBlocking {
        // Unconfined なので、フレームと書き込みの知らせを受けた側は、その場で動く。
        val job = launch(Dispatchers.Unconfined + clock) {
            hold.follow(listState, { position.lastRequest.request }, position::returnTo)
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
