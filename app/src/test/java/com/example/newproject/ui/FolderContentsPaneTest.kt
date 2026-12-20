package com.example.newproject.ui

import com.example.newproject.domain.FolderContents
import com.example.newproject.domain.FolderPage
import com.example.newproject.domain.FolderTab
import com.example.newproject.model.DocumentRef
import com.example.newproject.model.RelatedNote
import com.example.newproject.ui.screen.OpenedTab
import com.example.newproject.ui.screen.openTabFor
import org.junit.Assert.assertEquals
import org.junit.Test

/** 配下だけの目次の面が、どの耳とどの紙から始まるか（→ docs/dev/features/folder_contents.md §4）。 */
class FolderContentsPaneTest {

    private fun contents(folder: String, vararg tabs: List<String>) = FolderContents(
        folder, title = folder, contentsNote = null,
        tabs = tabs.map { refs -> FolderTab("", "", refs.map { FolderPage(null, it, RelatedNote(it, DocumentRef(it), isWikilinked = false)) }) }
    )

    /** 無い耳を開こうとすると、画面を作り直したときにアプリが落ちる。 */
    @Test
    fun `控えた耳が今のまとまりに無ければ、今のノートの耳を開く`() {
        val fewer = contents("G", listOf("index", "x"))

        assertEquals(0, openTabFor(fewer, DocumentRef("index"), OpenedTab("F", "index", tab = 1)))
        assertEquals(0, openTabFor(fewer, DocumentRef("index"), OpenedTab("G", "index", tab = 1)))
    }

    @Test
    fun `今のノートが替わればその耳、目次ノートへ移れば開いていた耳を開く`() {
        val two = contents("F", listOf("a"), listOf("b"))

        assertEquals("見ている間は選んだ耳のまま", 0, openTabFor(two, DocumentRef("b"), OpenedTab("F", "b", tab = 0)))
        assertEquals(1, openTabFor(two, DocumentRef("b"), OpenedTab("F", "a", tab = 0)))
        assertEquals(1, openTabFor(two, DocumentRef("outside"), OpenedTab("F", "b", tab = 1)))
        assertEquals(1, openTabFor(two, DocumentRef("b"), last = null))
    }
}
