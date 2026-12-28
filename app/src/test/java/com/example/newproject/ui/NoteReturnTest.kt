package com.example.newproject.ui

import androidx.compose.foundation.lazy.LazyListState
import com.example.newproject.model.state.NoteState
import com.example.newproject.ui.markdown.EndSpaceSnapshot
import com.example.newproject.ui.screen.BodyPosition
import com.example.newproject.ui.screen.NoteReturn
import com.example.newproject.ui.screen.NoteReturnPoint
import com.example.newproject.ui.screen.NoteReturnRoute
import com.example.newproject.ui.screen.PendingNoteStart
import com.example.newproject.ui.screen.ReaderShape
import com.example.newproject.ui.screen.ReaderShape.Booklet
import com.example.newproject.ui.screen.ReaderShape.Contents
import com.example.newproject.ui.screen.ReaderShape.Fullscreen
import com.example.newproject.ui.screen.ReaderShape.Spread
import com.example.newproject.ui.screen.ReadingNote
import com.example.newproject.ui.screen.bookletUnderNote
import com.example.newproject.ui.screen.noteToRestore
import com.example.newproject.ui.screen.noteToReturn
import com.example.newproject.ui.screen.readingNoteOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 戻る操作で1つ前のノートへ戻す条件（→ docs/dev/features/note_return.md §5）。 */
class NoteReturnTest {

    /** §5.2 の表。1回目の戻る操作で、ノートが戻るか、今開いているものが閉じるか。 */
    @Test
    fun `ノートを替えた後に開いたものがあれば先に閉じ、無ければノートを戻す`() {
        assertReturns("ふだんの画面で替えた", atChange = emptySet(), now = emptySet())
        assertReturns("全画面で替えた", atChange = setOf(Fullscreen), now = setOf(Fullscreen))
        assertReturns("見開きで替えた", atChange = setOf(Spread), now = setOf(Spread))
        assertReturns("机に目次を出して替えた", atChange = setOf(Contents), now = setOf(Contents))
        assertReturns("冊子から開いたノートの中で替えた", atChange = setOf(Booklet), now = setOf(Booklet))
        assertReturns("替えた後に全画面を抜けた", atChange = setOf(Fullscreen), now = emptySet())

        assertCloses("替えた後に全画面へ入った", atChange = emptySet(), now = setOf(Fullscreen))
        assertCloses("替えた後に見開きにした", atChange = emptySet(), now = setOf(Spread))
        assertCloses("替えた後に目次を出した", atChange = emptySet(), now = setOf(Contents))
        assertCloses("冊子から開いた", atChange = emptySet(), now = setOf(Booklet))
        assertCloses("冊子から開いたノートの中で替えた後に全画面へ入った", atChange = setOf(Booklet), now = setOf(Booklet, Fullscreen))
    }

    /** ほかのタブで開いたノートへ移ると、裏へしまわれていた冊子が一緒に戻る。後から開いたものと取り違えない。 */
    @Test
    fun `冊子の上でノートを読み、ほかのタブから別のノートを開いても、冊子より先にノートへ戻る`() {
        val reading = bookletUnderNote("note", inStack = true, last = false)
        val inSearch = bookletUnderNote("search", inStack = false, last = reading)
        val opened = bookletUnderNote("note", inStack = true, last = inSearch)
        assertEquals(listOf(true, true, true), listOf(reading, inSearch, opened))

        val inBooklet = bookletUnderNote("booklet", inStack = true, last = opened)
        assertEquals("冊子の画面から開くときは数えない", false, inBooklet)
        assertEquals("冊子を閉じた", false, bookletUnderNote("note", inStack = false, last = true))
    }

    @Test
    fun `本文が出ているノートだけを控え、読み込み中や失敗から開いたときは前の戻り先を残す`() {
        val returnTo = NoteReturn()
        val position = BodyPosition(LazyListState(firstVisibleItemIndex = 7, firstVisibleItemScrollOffset = 30))

        returnTo.leave(readingNoteOf(success("a"), VAULT), position, setOf(Spread))
        val left = NoteReturnPoint(ReadingNote(VAULT, "ref:a", "a"), 7, 30, EndSpaceSnapshot(0, null, replace = false), setOf(Spread))
        assertEquals(left, returnTo.point)

        for (state in listOf(NoteState.Loading, NoteState.Error("読めない"), NoteState.Idle, NoteState.Empty)) {
            returnTo.leave(readingNoteOf(state, VAULT), position, emptySet())
            assertEquals("$state", left, returnTo.point)
        }

        returnTo.leave(readingNoteOf(success("b"), VAULT), position, emptySet())
        assertEquals("次に開いたら置き換える", "ref:b", returnTo.point?.note?.uri)
        returnTo.clear()
        assertNull(returnTo.point)
    }

    /**
     * 本文は、読み込みが終わってから解析が届くまで出ない。その間に次を開いて戻り先が替わると、最後に読んでいたノートへ戻れない。
     * 続ける読書も、控えたときだけ替える。
     */
    @Test
    fun `読み込めても本文がまだ出ていないノートは、戻り先にも続ける読書にもしない`() {
        val held = NoteReturn()
        var kept = 0
        val route = NoteReturnRoute(held, openShapes = { emptySet() }, vault = { VAULT }, onKept = { kept++ })
        val position = BodyPosition(LazyListState())

        route.leave(success("a"), bodyShown = true, position)
        route.leave(success("b"), bodyShown = false, position)
        assertEquals("ref:a" to 1, held.point?.note?.uri to kept)

        route.leave(success("b"), bodyShown = true, position)
        assertEquals("ref:b" to 2, held.point?.note?.uri to kept)
    }

    /** 画面の保存値は、Vault を替える前の古いものが戻ることがある。 */
    @Test
    fun `控えたときと違う Vault では戻さない`() {
        assertNull(noteToReturn(point(emptySet()), "vault-b", emptySet()))
        assertNull(noteToReturn(point(emptySet()), null, emptySet()))
    }

    @Test
    fun `戻ったノートは、離れた位置を余白ごと置く`() {
        assertEquals(
            PendingNoteStart("ref:a", block = 7, offset = 30, endSpace = EndSpaceSnapshot(240, 9, replace = true)),
            point(emptySet()).asStart()
        )
    }

    /**
     * 回転や Fold の開閉ではノートが出たままなので、読み直さない。Vault を選び直した直後に復元が届いても、
     * 古い Vault のノートを新しい Vault の中で開かない。
     */
    @Test
    fun `読んでいたノートを出し直すのは、何も出ておらず Vault も同じときだけ`() {
        val mark = ReadingNote(VAULT, "ref:a", "a")
        assertEquals(mark, noteToRestore(mark, NoteState.Idle, VAULT))

        for (state in listOf(success("a"), NoteState.Loading, NoteState.Error("読めない"), NoteState.Empty)) {
            assertNull("$state", noteToRestore(mark, state, VAULT))
        }
        assertNull("Vault が違う", noteToRestore(mark, NoteState.Idle, "vault-b"))
        assertNull("Vault を選んでいない", noteToRestore(mark, NoteState.Idle, null))
        assertNull("控えが無い", noteToRestore(null, NoteState.Idle, VAULT))
    }

    private fun assertReturns(case: String, atChange: Set<ReaderShape>, now: Set<ReaderShape>) =
        assertEquals(case, point(atChange), noteToReturn(point(atChange), VAULT, now))

    private fun assertCloses(case: String, atChange: Set<ReaderShape>, now: Set<ReaderShape>) =
        assertNull(case, noteToReturn(point(atChange), VAULT, now))

    private fun point(openShapes: Set<ReaderShape>) =
        NoteReturnPoint(ReadingNote(VAULT, "ref:a", "a"), 7, 30, EndSpaceSnapshot(240, 9, replace = true), openShapes)

    private fun success(name: String) = NoteState.Success(title = name, content = "本文", targetUri = "ref:$name")

    private companion object {
        const val VAULT = "vault-a"
    }
}
