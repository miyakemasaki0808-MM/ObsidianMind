package com.example.newproject.domain

import com.example.newproject.domain.markdown.scanInlineSyntax
import com.example.newproject.model.DocumentRef
import com.example.newproject.model.NoteFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 配下だけの目次（→ docs/dev/features/folder_contents.md）。壊れると、今読んでいる所と違うまとまりが開くか、
 * 普通のリンクが目次に化けて行き先へ行けなくなる。フォルダとファイルの名前は Vault の形を写している。
 */
class FolderContentsTest {

    private fun contents(current: String, vararg others: String): FolderContents? {
        val notes = (listOf(current) + others).map { path ->
            NoteFile(name = path.substringAfterLast('/').removeSuffix(".md"), ref = DocumentRef(path), vaultRelativePath = path)
        }
        return folderContentsFor(DocumentRef(current), NoteLinkIndex(notes))
    }

    private fun FolderContents.paths(): List<List<String>> = tabs.map { tab -> tab.pages.map { it.note.ref.value } }

    @Test
    fun `子フォルダの中のノートからは、親のまとまり全体を章ごとの耳で開く`() {
        val found = contents(
            "Exam/01.Python/第02章_関数/b.md",
            "Exam/01.Python/第01章_文法/a.md", "Exam/01.Python/第01章_文法/深い/a2.md", "Exam/01.Python/目次.md", "Exam/02.Law/x.md", "top.md"
        )!!

        assertEquals(
            listOf(
                listOf("Exam/01.Python/第01章_文法/a.md", "Exam/01.Python/第01章_文法/深い/a2.md"),
                listOf("Exam/01.Python/第02章_関数/b.md"),
                listOf("Exam/01.Python/目次.md")
            ),
            found.paths()
        )
        assertEquals(listOf("第01章", "第02章", "ほか"), found.tabs.map { it.label })
        assertEquals(1, found.tabOf(DocumentRef("Exam/01.Python/第02章_関数/b.md")))
        assertEquals("Python", found.title)
        assertEquals("Exam/01.Python/目次.md", found.contentsNote?.ref?.value)
    }

    /** 例外になると、目次を押した所でアプリが落ちる。 */
    @Test
    fun `記号だけの名前の子フォルダも、そのままの名前の耳になる`() {
        listOf("_", "__", "_._").forEach { folder ->
            val found = contents("F/a.md", "F/$folder/b.md")!!

            assertEquals(folder, found.tabs.first().label)
            assertEquals(listOf(listOf("F/$folder/b.md"), listOf("F/a.md")), found.paths())
        }
    }

    /** 広げると、分類の違うものまで1つの目次に並ぶ。 */
    @Test
    fun `Vault直下のフォルダまでは広げない`() {
        val found = contents("Exam/01.Law/a.md", "Exam/01.Law/b.md", "Exam/02.Python/x.md")!!

        assertEquals(listOf(listOf("Exam/01.Law/a.md", "Exam/01.Law/b.md")), found.paths())
        assertEquals("", found.tabs.single().label)
    }

    @Test
    fun `根のノート・1本だけのフォルダ・走査に無いノートは、まとまりを持たない`() {
        assertNull(contents("a.md", "b.md"))
        assertNull(contents("F/a.md", "G/b.md"))
        assertNull(folderContentsFor(DocumentRef("F/a.md"), NoteLinkIndex.EMPTY))
    }

    /** 名前の頭が同じ隣のフォルダを配下に数えない。 */
    @Test
    fun `名前の頭が同じ隣のフォルダは混ざらない`() {
        val found = contents("F/a.md", "F/b.md", "F2/c.md")!!

        assertEquals(listOf(listOf("F/a.md", "F/b.md")), found.paths())
    }

    @Test
    fun `番号だけのフォルダは、別の場所の同じ番号の目次ノートから題名を借りる`() {
        val found = contents(
            "_FileData/0500_000F/0500_000F_0014_forif[].md",
            "_FileData/0500_000F/0500_000F_0015_zip.md",
            "Old/Complete/0500_000F - Pythonコードレシピ.md", "0500_000F - Pythonコードレシピ.md", "0500_000E - 別の目次.md"
        )!!

        assertEquals("Pythonコードレシピ", found.title)
        assertEquals("0500_000F - Pythonコードレシピ.md", found.contentsNote?.ref?.value)
        assertEquals(listOf("0014" to "forif[]", "0015" to "zip"), found.tabs.single().pages.map { it.number to it.title })
    }

    /** 番号の体系が違うノートが混ざっても、番号の欄に入る長さで、題名は失わない。 */
    @Test
    fun `番号の読み取りは、年や番号だけの名前を壊さない`() {
        val found = contents("F/2024年の記録.md", "F/0001.md", "F/1000_0045_0002_辞書.md", "F/0500_0001 - ピープルウェア.md")!!

        assertEquals(
            listOf(null to "0001", "0001" to "ピープルウェア", "0002" to "辞書", null to "2024年の記録"),
            found.tabs.single().pages.map { (it.number?.takeLast(4)) to it.title }
        )
        assertTrue(found.tabs.single().pages.all { (it.number?.length ?: 0) <= 8 })
    }

    @Test
    fun `表示名が目次へ戻るのリンクだけが、目次を開く`() {
        fun returns(text: String) = noteLinkOf(text, scanInlineSyntax(text).spans.single())!!.returnsToContents

        assertTrue(returns("[[0500_000F - Pythonコードレシピ|← 目次へ戻る]]"))
        assertTrue(returns("[[目次\\|目次に戻る]]"))
        assertTrue(returns("[🔙 目次へもどる](index.md)"))
        assertFalse(returns("[[目次]]"))
        assertFalse(returns("[[目次|目次を見る]]"))
        assertFalse(returns("[[目次へ戻る|前の章]]"))
    }
}
