package com.example.newproject

import com.example.newproject.controller.KeptMarginMemoDrafts
import com.example.newproject.controller.MarginMemoController
import com.example.newproject.controller.MemoDeleteOutcome
import com.example.newproject.controller.MemoLoad
import com.example.newproject.controller.MemoSaveOutcome
import com.example.newproject.data.DeviceFolder
import com.example.newproject.data.MarginMemoDraftFiles
import com.example.newproject.domain.markdown.buildNoteSectionModel
import com.example.newproject.model.MarginMemo
import com.example.newproject.model.MemoFileRead
import com.example.newproject.model.MemoPassage
import com.example.newproject.model.NoteUiState
import com.example.newproject.model.NoteUiStateStore
import com.example.newproject.model.QuoteContext
import com.example.newproject.model.SectionRef
import com.example.newproject.model.state.DraftQuote
import com.example.newproject.model.state.MarginMemoDraft
import com.example.newproject.model.state.MarginMemoState
import com.example.newproject.model.state.MemoSaveStatus
import com.example.newproject.model.state.MemoSubmission
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 余白メモの書きかけが、プロセスの終了をまたいで残ること（→ features/margin_pane.md §6.1）。
 * **同じ端末内のフォルダで置き場を作り直すと、起動し直した形になる。**
 */
@OptIn(ExperimentalCoroutinesApi::class)
class KeptMarginMemoDraftsTest {

    private val directory = emptyDeviceDirectory()
    private val device = DeviceFolder(directory)

    /** 欄を1つでも落とすと、書き込み先や付けた引用が替わったまま置かれる。 */
    @Test
    fun `起動し直しても書きかけが丸ごと戻る`() = runTest {
        val quoted = MarginMemoDraft(
            text = "引用に添えた言葉\n2行目",
            target = SectionRef("同じ名前の節", ordinal = 1),
            quote = DraftQuote(MemoPassage.Quoted("引いた一節", QuoteContext("前", ""), truncated = true), cut = "入らなかった分")
        )
        val submitted = MarginMemoDraft(
            text = "送った原文 ",
            target = SectionRef(title = null),
            seen = MemoPassage.Seen("読んでいた段落"),
            pending = MemoSubmission(
                raw = "送った原文 ",
                memo = MarginMemo("送った原文", 5_000L, sectionTitle = null, passage = MemoPassage.Seen("読んでいた段落")),
                wasTruncated = true,
                target = SectionRef(title = null)
            )
        )
        val choosing = MarginMemoDraft(quote = DraftQuote(MemoPassage.Quoted("2か所に在る一節", null, false), choosing = true))
        val died = drafts()
        died.update("quoted") { quoted.copy(quoting = 7L) }
        died.update("submitted") { submitted }
        died.update("choosing") { choosing }
        advanceUntilIdle()

        val restarted = restarted()

        // 引用の結果を待つ印は戻さない。戻すと、届かない結果を待って「置く」が押せない。
        assertEquals(quoted, restarted.draft("quoted"))
        assertEquals(submitted, restarted.draft("submitted"))
        assertEquals(choosing, restarted.draft("choosing"))
    }

    /** 手を止めたときにだけ控える形だと、続けて打っている間に落ちたとき全部を失う。 */
    @Test
    fun `打ち続けている間も控える`() = runTest {
        val drafts = drafts()
        repeat(20) { count ->
            drafts.update(NOTE) { MarginMemoDraft(text = "あ".repeat(count + 1)) }
            advanceTimeBy(100L)
        }

        val kept = MarginMemoDraftFiles(device).loadAll().getValue(NOTE).text
        assertTrue("控えたのは ${kept.length} 文字", kept.length >= 14)
    }

    @Test
    fun `空にした書きかけとVaultを替える前の書きかけは戻らない`() = runTest {
        val drafts = drafts()
        drafts.update(NOTE) { MarginMemoDraft(text = "消す文字") }
        advanceUntilIdle()
        drafts.update(NOTE) { MarginMemoDraft() }
        advanceUntilIdle()
        assertTrue("空にした", restarted().draft(NOTE).isEmpty)

        drafts.update(NOTE) { MarginMemoDraft(text = "前の Vault の書きかけ") }
        advanceUntilIdle()
        drafts.clear()
        advanceUntilIdle()
        assertTrue("Vault を替えた", restarted().draft(NOTE).isEmpty)
    }

    /** 起動の直後に打ち始めた文字も、前に書いていた文字も失わない。ほかのノートの控えも戻す。 */
    @Test
    fun `戻し終える前に打った文字と前の文字の両方が残る`() = runTest {
        val died = drafts()
        died.update(NOTE) { MarginMemoDraft(text = "前の書きかけ") }
        died.update("other") { MarginMemoDraft(text = "別のノートの書きかけ") }
        advanceUntilIdle()

        val restarted = drafts()
        restarted.restore()
        restarted.update(NOTE) { MarginMemoDraft(text = "今打った文字") }
        advanceUntilIdle()

        for ((name, drafts) in mapOf("そのまま" to restarted, "もう一度起動" to restarted())) {
            assertEquals(name, "今打った文字\n前の書きかけ", drafts.draft(NOTE).text)
            assertEquals(name, "別のノートの書きかけ", drafts.draft("other").text)
        }
    }

    /** 起動の直後に打っただけで、前に付けた引用が黙って外れると、選び直すしかない。 */
    @Test
    fun `戻し終える前に打っても、前の引用と書き込み先が残る`() = runTest {
        val quote = DraftQuote(MemoPassage.Quoted("引いた一節", null, false))
        val died = drafts()
        died.update(NOTE) { MarginMemoDraft(quote = quote, target = SectionRef("引用元の節")) }
        advanceUntilIdle()

        val restarted = drafts()
        restarted.restore()
        controller(restarted, emptyList()) {}.edit("今打った文字", SectionRef("見ている節"), MemoPassage.Seen("見ている段落"))
        advanceUntilIdle()

        val expected = MarginMemoDraft(text = "今打った文字", quote = quote, target = SectionRef("引用元の節"))
        assertEquals(expected, restarted.draft(NOTE))
        assertEquals(expected, restarted().draft(NOTE))
    }

    /** 送った記録が外れると、置けていたメモと同じ文を打ち直したときに2件になる。 */
    @Test
    fun `戻し終える前に打っても、確かめていない送信が残る`() = runTest {
        val sent = MemoSubmission("置けたメモ", MarginMemo("置けたメモ", 5_000L), wasTruncated = false)
        val died = drafts()
        died.update(NOTE) { MarginMemoDraft(text = "置けたメモ", pending = sent) }
        advanceUntilIdle()

        val restarted = drafts()
        restarted.restore()
        restarted.update(NOTE) { MarginMemoDraft(text = "置けたメモ") }
        advanceUntilIdle()

        assertEquals(sent, restarted.draft(NOTE).pending)
        assertEquals("置けたメモ", restarted.draft(NOTE).text)
    }

    /** 起動するとすぐに前のノートが開く。戻し終える前の照合を飛ばすと、置けたメモの文字が入力欄に残り、2件目を置かせる。 */
    @Test
    fun `控えを戻し終える前にノートを開いても、置けたメモの文字は残らない`() = runTest {
        val memo = MarginMemo("置けたメモ", 5_000L)
        val died = drafts()
        died.update(NOTE) { MarginMemoDraft(text = memo.text, pending = MemoSubmission(memo.text, memo, wasTruncated = false)) }
        advanceUntilIdle()

        val restarted = drafts()
        restarted.restore()
        controller(restarted, listOf(memo)) {}.open(PATH)
        advanceUntilIdle()

        assertTrue(restarted.draft(NOTE).isEmpty)
    }

    /** 起動の直後に付けた引用も、控えていた文字も失わない。 */
    @Test
    fun `控えを戻し終える前に引用しても、引用と前の文字の両方が残る`() = runTest {
        val died = drafts()
        died.update(NOTE) { MarginMemoDraft(text = "前の書きかけ", target = SectionRef("導入")) }
        advanceUntilIdle()

        // 端末の読み込みだけを遅らせ、引用元が先に決まる順を作る。
        val slowDevice = HoldingDispatcher(StandardTestDispatcher(testScheduler)).also { it.hold() }
        val restarted = drafts(ioDispatcher = slowDevice)
        restarted.restore()
        controller(restarted, emptyList()) {}.quote(
            selected = "引いた一節",
            sourceBlock = null,
            hintBlock = null,
            bodySection = SectionRef("導入"),
            passages = buildNoteSectionModel("引いた一節").passages
        )
        advanceUntilIdle()
        slowDevice.release()
        advanceUntilIdle()

        assertEquals("前の書きかけ", restarted.draft(NOTE).text)
        assertEquals("引いた一節", restarted.draft(NOTE).quote?.passage?.text)
    }

    /**
     * 履歴から消してすぐ開き直すと、プロセスは同じまま画面だけが作り直される。
     * 前の画面の最後の控えより先に読むと、直前に打った文字が消えて戻る。
     */
    @Test
    fun `前の画面の控えが書き終わってから次の画面が戻す`() = runTest {
        val files = MarginMemoDraftFiles(device)
        val slowDevice = HoldingDispatcher(StandardTestDispatcher(testScheduler)).also { it.hold() }
        val closing = drafts(files, ioDispatcher = slowDevice)
        closing.update(NOTE) { MarginMemoDraft(text = "直前に打った文字") }
        closing.keepNow()
        testScheduler.runCurrent()

        val reopened = drafts(files)
        reopened.restore()
        testScheduler.runCurrent()
        slowDevice.release()
        testScheduler.runCurrent()
        assertEquals("直前に打った文字", reopened.draft(NOTE).text)

        // 前の画面の0.5秒ごとの控えが後から動いても、次の画面で打った文字を古い文字へ戻さない。
        reopened.update(NOTE) { it.copy(text = "次の画面で打った文字") }
        reopened.keepNow()
        advanceUntilIdle()
        assertEquals("次の画面で打った文字", files.loadAll().getValue(NOTE).text)
    }

    /**
     * 前の画面で置いたメモの結果は、次の画面ができた後に届くことがある。そこで前の画面が自分の書きかけを控えると、
     * 次の画面で打った文字の控えが消え、落ちたときに戻らない。
     */
    @Test
    fun `前の画面に遅れて届いた結果は、次の画面の控えを消さない`() = runTest {
        val files = MarginMemoDraftFiles(device)
        val closing = drafts(files)
        closing.restore()
        closing.update(NOTE) { MarginMemoDraft(text = "前の画面で置いた") }
        closing.keepNow()
        testScheduler.runCurrent()
        closing.update(NOTE) { MarginMemoDraft() }

        val reopened = drafts(files)
        reopened.restore()
        testScheduler.runCurrent()
        reopened.update(NOTE) { MarginMemoDraft(text = "次の画面で打った文字") }
        reopened.keepNow()
        advanceUntilIdle()

        assertEquals("次の画面で打った文字", restarted().draft(NOTE).text)
    }

    /** 前の画面が控え損ねた文字は、画面が替わると誰も書き直さない。空きが戻っても、最後に打った文字が消える。 */
    @Test
    fun `前の画面が控え損ねた文字を、次の画面が引き継いで控え直す`() = runTest {
        val files = MarginMemoDraftFiles(device)
        val closing = drafts(files)
        closing.restore()
        closing.update(NOTE) { MarginMemoDraft(text = "古い文字") }
        closing.update("emptied") { MarginMemoDraft(text = "消す文字") }
        advanceUntilIdle()
        directory.setWritable(false)
        closing.update(NOTE) { MarginMemoDraft(text = "最新の文字") }
        closing.update("emptied") { MarginMemoDraft() }
        closing.keepNow()
        testScheduler.runCurrent()

        val reopened = drafts(files)
        reopened.restore()
        testScheduler.runCurrent()
        assertEquals("最新の文字", reopened.draft(NOTE).text)
        assertTrue(reopened.draft("emptied").isEmpty)
        assertFalse("引き渡した後は、前の画面から置かせない", closing.awaitKept(NOTE))

        directory.setWritable(true)
        reopened.keepNow()
        testScheduler.runCurrent()
        val restarted = restarted()
        assertEquals("最新の文字", restarted.draft(NOTE).text)
        assertTrue(restarted.draft("emptied").isEmpty)
    }

    /** 端末の空きが無いなどで一度控え損ねても、書けるようになったら背面へ回るときに控え直す。 */
    @Test
    fun `控え損ねた書きかけは、背面へ回るときに控え直す`() = runTest {
        val drafts = drafts()
        drafts.update(NOTE) { MarginMemoDraft(text = "古い文字") }
        advanceUntilIdle()
        directory.setWritable(false)
        drafts.update(NOTE) { MarginMemoDraft(text = "最新の文字") }
        advanceUntilIdle()

        directory.setWritable(true)
        drafts.keepNow()
        advanceUntilIdle()

        assertEquals("最新の文字", restarted().draft(NOTE).text)
    }

    /** 送った記録を控えられないまま置くと、直後に落ちたとき、置けたメモの文字が未送信として戻って2件目を置かせる。 */
    @Test
    fun `送った記録を控えられなければ置かず、文字を残す`() = runTest {
        val file = mutableListOf<MarginMemo>()
        val store = NoteUiStateStore(NoteUiState())
        val drafts = drafts()
        val controller = controller(drafts, file, store) { file += it }
        controller.open(PATH)
        controller.edit("置きたいメモ", SectionRef("導入"))
        advanceUntilIdle()

        directory.setWritable(false)
        controller.submit(PATH, SectionRef("導入"))
        advanceUntilIdle()
        directory.setWritable(true)

        assertTrue(file.isEmpty())
        assertEquals("保存中のままにしない", MemoSaveStatus.Failed, (store.value.marginMemoState as MarginMemoState.Ready).status)
        assertEquals("置きたいメモ", restarted().draft(NOTE).text)
    }

    /** 保存が済んだ直後に落ちても、置けたメモの文字が書きかけとして戻って、2件目を置かせない。 */
    @Test
    fun `置いた直後に落ちても同じメモを2件にしない`() = runTest {
        val file = mutableListOf<MarginMemo>()
        val first = drafts()
        val died = controller(first, file) {
            // ファイルへ書けたところでプロセスが終わった。結果は画面へ届かない。
            file += it
            awaitCancellation()
        }
        died.open(PATH)
        advanceUntilIdle()
        died.edit("置いたメモ", SectionRef("導入"))
        died.submit(PATH, SectionRef("導入"))
        advanceTimeBy(100L)
        assertEquals("前提: ファイルには書けた", 1, file.size)

        val second = restarted()
        assertEquals("前提: 送った文字は控えに在る", "置いたメモ", second.draft(NOTE).text)
        controller(second, file) { file += it }.open(PATH)
        advanceUntilIdle()

        assertTrue("戻って読んだら、置けたと分かって空になる", second.draft(NOTE).isEmpty)
        died.cancelAndClear()
    }

    private fun TestScope.drafts(
        files: MarginMemoDraftFiles = MarginMemoDraftFiles(device),
        ioDispatcher: CoroutineDispatcher = StandardTestDispatcher(testScheduler)
    ) = KeptMarginMemoDrafts(
        memory = InMemoryMarginMemoDrafts(),
        files = files,
        scope = this,
        ioDispatcher = ioDispatcher
    )

    private fun TestScope.restarted() = drafts().also {
        it.restore()
        testScheduler.runCurrent()
    }

    private fun TestScope.controller(
        drafts: KeptMarginMemoDrafts,
        file: List<MarginMemo>,
        store: NoteUiStateStore = NoteUiStateStore(NoteUiState()),
        append: suspend (MarginMemo) -> Unit
    ) = MarginMemoController(
        scope = this,
        state = store.marginMemoWriter,
        drafts = drafts,
        currentNoteKey = { NOTE },
        loadMemos = { _, _ -> MemoLoad(file.toList(), MemoFileRead.Read) },
        appendMemo = { _, memo -> append(memo).let { MemoSaveOutcome.Saved } },
        deleteMemo = { _, _ -> MemoDeleteOutcome.Deleted },
        quoteDispatcher = StandardTestDispatcher(testScheduler)
    )

    private companion object {
        const val NOTE = "content://vault/ideas/habit.md"
        const val PATH = "ideas/habit.md"
    }
}
