package com.example.newproject.data

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.newproject.model.DocumentRef
import com.example.newproject.testing.FakeVaultDocumentsProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * **実物のSAFを通す**走査（→ instrumentation_testing 段階2）。
 *
 * ## JVMでは書けない理由
 *
 * `NoteRepository` は `ContentResolver` と `DocumentsContract` を直に叩く。
 * 素のJVMでは `Uri` がスタブで例外を投げ、`ContentResolver` も作れない。
 * ここでは [FakeVaultDocumentsProvider]（debug ソースセットの `DocumentsProvider`）を
 * 相手に、**本番の `NoteRepository` と `SafVaultBrowser` をそのまま**動かす。
 *
 * ## 守っている一点
 *
 * **「ノートが無い」と「そのフォルダを読めなかった」を混ぜない。**
 * 痕跡の孤児判定は不在を根拠に削除するので、この区別が崩れると生きた痕跡を消す。
 * 実物のSAFでは読取失敗を意図的に起こせないため、この経路は
 * これまで実機の手動確認でしか触れなかった。
 */
@RunWith(AndroidJUnit4::class)
class VaultScanInstrumentationTest {

    private val contentResolver =
        InstrumentationRegistry.getInstrumentation().targetContext.contentResolver

    private fun browser() = SafVaultBrowser(
        contentResolver = contentResolver,
        repository = NoteRepository(),
        vaultUri = { FakeVaultDocumentsProvider.treeUri }
    )

    /** 実物の `ContentResolver` 経由で読む（偽Vaultの内部状態ではなくSAFの出力を見る）。 */
    private fun readText(ref: DocumentRef): String =
        requireNotNull(contentResolver.openInputStream(ref.toUri())) {
            "ストリームを開けなかった: $ref"
        }.use { it.readBytes().toString(Charsets.UTF_8) }

    @Before
    fun setUp() {
        FakeVaultDocumentsProvider.cacheRootHolder =
            InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
        FakeVaultDocumentsProvider.reset()
    }

    @Test
    fun 入れ子のノートを相対パスつきで集める() = runBlocking<Unit> {
        FakeVaultDocumentsProvider.putFile("root.md")
        FakeVaultDocumentsProvider.putFile("ideas/habit.md")
        FakeVaultDocumentsProvider.putFile("ideas/2026/deep.md")
        FakeVaultDocumentsProvider.putFile("ideas/notes.txt")

        val scan = requireNotNull(browser().current()).collectAllNotes()

        assertEquals(
            listOf("ideas/2026/deep.md", "ideas/habit.md", "root.md"),
            scan.notes.map { it.vaultRelativePath }.sorted()
        )
        assertTrue("読めなかったフォルダは無いはず", scan.unreadableFolderPaths.isEmpty())
    }

    /** 本番の走査が除外の一覧を渡していること。一覧そのものの中身は JVM の走査テストが見る。 */
    @Test
    fun 読むノートの走査は機能フォルダと設定フォルダのノートを集めない() = runBlocking<Unit> {
        FakeVaultDocumentsProvider.putFile("ideas/habit.md")
        FakeVaultDocumentsProvider.putFile("_AI補記/旧補記.md")
        FakeVaultDocumentsProvider.putFile(".obsidian/plugins/README.md")

        val scan = NoteRepository().collectNotes(contentResolver, FakeVaultDocumentsProvider.treeUri)

        assertEquals(listOf("ideas/habit.md"), scan.notes.map { it.vaultRelativePath })
    }

    /** 孤児判定が通る口。設定フォルダの元ノートを不在と読むと、生きた痕跡を消せてしまう。 */
    @Test
    fun 不在の判定の走査は設定フォルダのノートも集める() = runBlocking<Unit> {
        FakeVaultDocumentsProvider.putFile("ideas/habit.md")
        FakeVaultDocumentsProvider.putFile("_AI補記/旧補記.md")
        FakeVaultDocumentsProvider.putFile(".obsidian/plugins/README.md")

        val scan = requireNotNull(browser().current()).collectAllNotes()

        assertEquals(
            listOf(".obsidian/plugins/README.md", "ideas/habit.md"),
            scan.notes.map { it.vaultRelativePath }.sorted()
        )
    }

    /** Explore の範囲は全体の一覧を場所で絞るので、全体の走査が潜らないフォルダを選べても空になる。 */
    @Test
    fun フォルダの一覧は全体の走査が潜らないフォルダを出さない() = runBlocking<Unit> {
        FakeVaultDocumentsProvider.putFile("ideas/habit.md")
        FakeVaultDocumentsProvider.putFile("_AI補記/旧補記.md")
        FakeVaultDocumentsProvider.putFile(".obsidian/plugins/README.md")
        FakeVaultDocumentsProvider.putFile("_ReadingTraces/trace.json")

        val folders = requireNotNull(browser().current()).listTopLevelFolders()

        assertEquals(listOf("ideas"), folders.map { it.name })
    }

    /**
     * 読めなかったフォルダは、**空フォルダとしてではなく不完全として**返る。
     *
     * ここが崩れると、同期途中のVaultで痕跡がまとめて削除候補になる。
     */
    @Test
    fun 読めなかったフォルダは不在ではなく不完全として返る() = runBlocking<Unit> {
        FakeVaultDocumentsProvider.putFile("root.md")
        FakeVaultDocumentsProvider.putFile("ideas/habit.md")
        FakeVaultDocumentsProvider.makeUnreadable("ideas")

        val scan = requireNotNull(browser().current()).collectAllNotes()

        assertEquals(listOf("root.md"), scan.notes.map { it.vaultRelativePath })
        assertEquals(setOf("ideas"), scan.unreadableFolderPaths)
    }

    /**
     * 保存先は、読み込みの途中や失敗のときも、印を付けて見えている分だけを返してよい。
     * 全部とみなすと、まだ見えていないだけのノートの痕跡が、消せる候補に出る。見えている分は使う。
     */
    @Test
    fun 途中までの一覧は見えた分を返しつつ不完全と伝える() = runBlocking<Unit> {
        for ((name, extras) in unfinishedMarks()) {
            FakeVaultDocumentsProvider.reset()
            FakeVaultDocumentsProvider.putFile("ideas/seen.md")
            FakeVaultDocumentsProvider.putFile("ideas/later.md")
            FakeVaultDocumentsProvider.makeUnfinished("ideas", extras, hiddenName = "later.md")

            val scan = requireNotNull(browser().current()).collectAllNotes()

            assertEquals(name, listOf("ideas/seen.md"), scan.notes.map { it.vaultRelativePath })
            assertEquals(name, setOf("ideas"), scan.unreadableFolderPaths)
        }
    }

    /** ルートが読めなければ、Vault全体が不完全になる（1件も見えないのに「不在」と言わない）。 */
    @Test
    fun ルートが読めなければVault全体が不完全になる() = runBlocking<Unit> {
        FakeVaultDocumentsProvider.putFile("root.md")
        FakeVaultDocumentsProvider.makeUnreadable("")

        val scan = requireNotNull(browser().current()).collectAllNotes()

        assertTrue("1件も見えないはず", scan.notes.isEmpty())
        assertFalse("不完全であることが伝わっていない", scan.unreadableFolderPaths.isEmpty())
    }

    @Test
    fun 第一階層のフォルダだけを名前順に返す() = runBlocking<Unit> {
        FakeVaultDocumentsProvider.putFolder("journal")
        FakeVaultDocumentsProvider.putFolder("ideas")
        FakeVaultDocumentsProvider.putFolder("ideas/2026")
        FakeVaultDocumentsProvider.putFile("root.md")

        val folders = requireNotNull(browser().current()).listTopLevelFolders()

        assertEquals(listOf("ideas", "journal"), folders.map { it.name })
    }

    /**
     * **区切りだけが違うパスが、同じ実体を指さない。**
     *
     * 偽Vaultは document ID から実体ファイル名を作る。`/` を `_` へ置換していたため、
     * `a_b.md`（ID `root/a_b.md`）と `a/b.md`（ID `root/a/b.md`）が
     * **同じファイルへ潰れて後勝ちで上書き**されていた。
     * 現行のテストデータでは顕在化していなかったが、
     * **実プロバイダには無い衝突を観測する**土台になっていた。
     */
    @Test
    fun 区切りだけが違うパスは別の実体として扱われる() = runBlocking<Unit> {
        FakeVaultDocumentsProvider.putFile("a_b.md", content = "フラット側の本文")
        FakeVaultDocumentsProvider.putFile("a/b.md", content = "入れ子側の本文はこちらのほうが長い")

        val notes = requireNotNull(browser().current()).collectAllNotes().notes
            .associateBy { it.vaultRelativePath }

        val flat = requireNotNull(notes["a_b.md"]) { "フラット側が見つからない" }
        val nested = requireNotNull(notes["a/b.md"]) { "入れ子側が見つからない" }
        assertEquals(
            "区切りだけが違うパスが同じ実体を指している",
            "フラット側の本文",
            readText(flat.ref)
        )
        assertEquals("入れ子側の本文はこちらのほうが長い", readText(nested.ref))
    }

    /**
     * **同じパスを2回置いても列挙は1行のまま。**
     *
     * `nodes` は置換されるのに親の `childIds` へ無条件に足していたため、
     * 再投入すると**列挙だけが重複**していた。内容と更新日時だけが新しくなるのが正しい。
     */
    @Test
    fun 同じパスへ2回置いても列挙は重複しない() = runBlocking<Unit> {
        FakeVaultDocumentsProvider.putFile("ideas/habit.md", content = "1回目")
        FakeVaultDocumentsProvider.putFile("ideas/habit.md", content = "2回目の本文")

        val notes = requireNotNull(browser().current()).collectAllNotes().notes

        assertEquals("列挙が重複している", 1, notes.count { it.vaultRelativePath == "ideas/habit.md" })
        assertEquals("2回目の本文", readText(notes.single().ref))
    }
}
