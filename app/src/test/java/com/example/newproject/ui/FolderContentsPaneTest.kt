package com.example.newproject.ui

import androidx.compose.ui.unit.dp
import com.example.newproject.domain.FolderContents
import com.example.newproject.domain.FolderPage
import com.example.newproject.domain.FolderTab
import com.example.newproject.model.DocumentRef
import com.example.newproject.model.RelatedNote
import com.example.newproject.ui.screen.OpenedTab
import com.example.newproject.ui.screen.ShownContents
import com.example.newproject.ui.screen.contentsToShow
import com.example.newproject.ui.screen.firstShownPage
import com.example.newproject.ui.screen.openTabFor
import org.junit.Assert.assertEquals
import org.junit.Test

/** 配下だけの目次の面が、どの耳とどの紙から始まるか（→ docs/dev/features/folder_contents.md §4）。 */
class FolderContentsPaneTest {

    private fun contents(folder: String, vararg tabs: Pair<String, List<String>>) = FolderContents(
        folder, title = folder, contentsNote = null,
        tabs = tabs.map { (name, refs) ->
            FolderTab(name, name, name, refs.map { FolderPage(null, it, RelatedNote(it, DocumentRef(it), isWikilinked = false)) })
        }
    )

    /** 無い耳を開こうとすると、画面を作り直したときにアプリが落ちる。 */
    @Test
    fun `控えた耳が今のまとまりに無ければ、今のノートの耳を開く`() {
        val fewer = contents("G", "X" to listOf("other"), "Y" to listOf("index"))

        assertEquals("別のまとまりの耳", 1, openTabFor(fewer, DocumentRef("index"), OpenedTab("F", "index", tab = "X")))
        assertEquals("消えた耳", 1, openTabFor(fewer, DocumentRef("index"), OpenedTab("G", "index", tab = "Z")))
    }

    /** 番号で覚えると、別の耳が開いて、今の紙が見えなくなる。 */
    @Test
    fun `前に耳が増えても、開いていた耳を開く`() {
        val more = contents("F", "00" to listOf("new"), "A" to listOf("a"), "B" to listOf("b"))

        assertEquals(2, openTabFor(more, DocumentRef("b"), OpenedTab("F", "b", tab = "B")))
    }

    /** 出したまま走査し直したとき。古いままだと、消えたノートの紙を押して読み込みに失敗し、増えたノートへは移れない。 */
    @Test
    fun `走査し直すと出している目次も替わり、読めなかった走査では保つ`() {
        val a = DocumentRef("a"); val b = DocumentRef("b"); val index = DocumentRef("index")
        val old = contents("F", "A" to listOf("a", "b")).copy(contentsNote = RelatedNote("目次", index, isWikilinked = false))
        val new = old.copy(tabs = contents("F", "A" to listOf("a", "c")).tabs)
        val first = contentsToShow(before = null, current = a) { old }!!

        assertEquals(ShownContents(new, a), contentsToShow(first, a) { new })
        assertEquals("読めなかった走査", first, contentsToShow(first, a) { null })
        assertEquals("ノートの読み込み中", first, contentsToShow(first, null) { new })
        assertEquals("まとまりの無いノートへ移った", null, contentsToShow(first, b) { null })

        val onIndex = contentsToShow(first, index) { from -> old.takeIf { from == a } }!!
        assertEquals("目次ノートでは、元のノートのまとまりで引き直す", new, contentsToShow(onIndex, index) { from -> new.takeIf { from == a } }!!.contents)
    }

    /** 入らない高さで上の段から見せると、今どこにいるかが、自分で送るまで分からない。 */
    @Test
    fun `今の紙まで入らない高さでは、今の紙の段から見せる`() {
        assertEquals("2段入る", 4, firstShownPage(at = 6, columns = 2, bodyHeight = 400.dp, pageHeight = 179.dp))
        assertEquals("1段しか入らない", 6, firstShownPage(at = 6, columns = 2, bodyHeight = 300.dp, pageHeight = 179.dp))
        assertEquals("今の紙が無い耳", 0, firstShownPage(at = -1, columns = 2, bodyHeight = 300.dp, pageHeight = 179.dp))
    }

    @Test
    fun `今のノートが替わればその耳、目次ノートへ移れば開いていた耳を開く`() {
        val two = contents("F", "A" to listOf("a"), "B" to listOf("b"))

        assertEquals("見ている間は選んだ耳のまま", 0, openTabFor(two, DocumentRef("b"), OpenedTab("F", "b", tab = "A")))
        assertEquals(1, openTabFor(two, DocumentRef("b"), OpenedTab("F", "a", tab = "A")))
        assertEquals(1, openTabFor(two, DocumentRef("outside"), OpenedTab("F", "b", tab = "B")))
        assertEquals(1, openTabFor(two, DocumentRef("b"), last = null))
    }
}
