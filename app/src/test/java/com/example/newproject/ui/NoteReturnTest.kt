package com.example.newproject.ui

import androidx.compose.foundation.lazy.LazyListState
import com.example.newproject.model.state.NoteState
import com.example.newproject.ui.markdown.EndSpaceSnapshot
import com.example.newproject.ui.screen.BodyPosition
import com.example.newproject.ui.screen.NoteReturn
import com.example.newproject.ui.screen.NoteReturnPoint
import com.example.newproject.ui.screen.NoteReturnRoute
import com.example.newproject.ui.screen.PendingNoteStart
import com.example.newproject.ui.screen.ReaderStep
import com.example.newproject.ui.screen.ReaderStep.Booklet
import com.example.newproject.ui.screen.ReaderStep.Contents
import com.example.newproject.ui.screen.ReaderStep.Fullscreen
import com.example.newproject.ui.screen.ReaderStep.Note
import com.example.newproject.ui.screen.ReaderStep.Spread
import com.example.newproject.ui.screen.ReadingNote
import com.example.newproject.ui.screen.bookletUnderNote
import com.example.newproject.ui.screen.noteToRestore
import com.example.newproject.ui.screen.openNoteFromTop
import com.example.newproject.ui.screen.readingNoteOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** 戻る操作で1つ前のノートへ戻す条件（→ docs/dev/features/note_return.md §5）。 */
class NoteReturnTest {

    /** §5.2 の表。[next] の引数は、画面が順に取った形（[NOTE] は別のノートを開いた）。答えは、1回目の戻る操作で戻すもの。 */
    @Test
    fun `ノートを替えた後に開いたものがあれば先に閉じ、無ければノートを戻す`() {
        assertEquals("ふだんの画面で替えた", Note, next(NONE, NOTE))
        for (shape in listOf(Fullscreen, Spread, Contents, Booklet)) {
            assertEquals("$shape のまま替えた", Note, next(setOf(shape), NOTE, setOf(shape)))
            assertEquals("替えた後に $shape を閉じた", Note, next(setOf(shape), NOTE, NONE))
            assertEquals("替えた後に $shape を開いた", shape, next(NONE, NOTE, setOf(shape)))
            assertEquals("$shape のまま替え、閉じて開き直した", shape, next(setOf(shape), NOTE, setOf(shape), NONE, setOf(shape)))
        }
        assertEquals("冊子から開いたノートの中で替えた後に全画面へ入った", Fullscreen, next(setOf(Booklet), NOTE, setOf(Booklet, Fullscreen)))
        assertEquals("見開きのまま冊子から開いた", Booklet, next(setOf(Spread), NOTE, setOf(Spread, Booklet)))
        assertEquals("冊子から開いた後に見開きにした", Spread, next(NONE, NOTE, setOf(Booklet), setOf(Spread, Booklet)))
        assertEquals("戻った後は、先に開いていたものを閉じる", Spread, next(setOf(Spread), NOTE, setOf(Spread), RETURNED))
        assertNull("戻った後に開いているものが無ければ、アプリを離れる", next(NONE, NOTE, RETURNED))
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

        returnTo.leave(readingNoteOf(success("a"), VAULT), position)
        val left = NoteReturnPoint(ReadingNote(VAULT, "ref:a", "a"), 7, 30, EndSpaceSnapshot(0, null, replace = false))
        assertEquals(left, returnTo.point)

        for (state in listOf(NoteState.Loading, NoteState.Error("読めない"), NoteState.Idle, NoteState.Empty)) {
            returnTo.leave(readingNoteOf(state, VAULT), position)
            assertEquals("$state", left, returnTo.point)
        }

        returnTo.leave(readingNoteOf(success("b"), VAULT), position)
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
        val route = NoteReturnRoute(held, vault = { VAULT }, onKept = { kept++ })
        val position = BodyPosition(LazyListState())

        route.leave(success("a"), bodyShown = true, position)
        route.leave(success("b"), bodyShown = false, position)
        assertEquals("ref:a" to 1, held.point?.note?.uri to kept)

        route.leave(success("b"), bodyShown = true, position)
        assertEquals("ref:b" to 2, held.point?.note?.uri to kept)
    }

    /** 画面の保存値は、Vault を替える前の古いものが戻ることがある。 */
    @Test
    fun `控えたときと違う Vault では戻さず、開いている形を先に閉じる`() {
        for (vault in listOf("vault-b", null)) {
            assertNull(next(NONE, NOTE, vault = vault))
            assertEquals(Spread, next(setOf(Spread), NOTE, setOf(Spread), vault = vault))
        }
    }

    @Test
    fun `戻ったノートは、離れた位置を余白ごと置く`() {
        assertEquals(
            PendingNoteStart("ref:a", block = 7, offset = 30, endSpace = EndSpaceSnapshot(240, 9, replace = true)),
            NoteReturnPoint(ReadingNote(VAULT, "ref:a", "a"), 7, 30, EndSpaceSnapshot(240, 9, replace = true)).asStart()
        )
    }

    /** 位置の依頼はノートの参照で照合するので、同じノートを先頭から開き直しても、残っていれば適用される。 */
    @Test
    fun `解析を待つ始まりは、後から先頭で開き直すと消える`() {
        val position = BodyPosition(LazyListState())
        val start = NoteReturnPoint(ReadingNote(VAULT, "ref:a", "a"), 7, 30, EndSpaceSnapshot(240, 9, replace = true)).asStart()

        position.startNote(start)
        assertEquals("待っている間は残す", start, position.pendingStart)

        openNoteFromTop(position, leaving = {}, open = {})
        assertNull(position.pendingStart)
        assertEquals(0 to 0, position.listState.firstVisibleItemIndex to position.listState.firstVisibleItemScrollOffset)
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

    private fun next(vararg events: Set<ReaderStep>, vault: String? = VAULT): ReaderStep? {
        val held = NoteReturn()
        for (event in events) when {
            event === NOTE -> held.leave(ReadingNote(VAULT, "ref:a", "a"), BodyPosition(LazyListState()))
            event === RETURNED -> held.clear()
            else -> held.onShapes(event)
        }
        return held.next(vault)
    }

    private fun success(name: String) = NoteState.Success(title = name, content = "本文", targetUri = "ref:$name")

    private companion object {
        const val VAULT = "vault-a"
        val NONE = emptySet<ReaderStep>()

        /** 別のノートを開いた・1つ前のノートへ戻った。形の集合と見分ける印。 */
        val NOTE = setOf(Note)
        val RETURNED = setOf(Note)
    }
}
