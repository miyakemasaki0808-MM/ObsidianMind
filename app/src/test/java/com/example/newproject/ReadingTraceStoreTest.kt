package com.example.newproject

import com.example.newproject.data.DeviceFolder
import com.example.newproject.data.NoteFileTooLargeException
import com.example.newproject.data.ReadingTraceDocumentGateway
import com.example.newproject.data.ReadingTraceFolderStatus
import com.example.newproject.data.ReadingTraceJson
import com.example.newproject.data.ReadingTraceKeyListing
import com.example.newproject.data.ReadingTraceReadResult
import com.example.newproject.data.ReadingTraceSaveResult
import com.example.newproject.data.ReadingTraceStore
import com.example.newproject.model.MarginMemo
import com.example.newproject.model.MemoPassage
import com.example.newproject.model.ReadingTrace
import com.example.newproject.model.ReadingTraceLimits
import com.example.newproject.model.ReadingVisit
import com.example.newproject.model.ReunionKind
import com.example.newproject.model.withVisit
import java.io.IOException
import java.nio.file.Files
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadingTraceStoreTest {

    /** 書き込みの途中で落ちても、前から在るメモは次の起動で読める。どこまで書けていても同じ。 */
    @Test
    fun `書き込みの途中で落ちた保存は起きなかったことになる`() {
        val before = trace().copy(memos = listOf(MarginMemo("前から在るメモ", 1_000L)))
        val after = before.copy(memos = before.memos + MarginMemo("書いている途中のメモ", 2_000L))
        val size = ReadingTraceJson.encode(after).size

        for (written in listOf(0, 1, size / 2, size - 1, size)) {
            val gateway = FakeGateway()
            val journal = emptyDeviceFolder()
            store(gateway, journal).save(before, VAULT)
            gateway.dieAfterBytes = written
            assertThrows(ProcessDied::class.java) { store(gateway, journal).save(after, VAULT) }
            gateway.dieAfterBytes = null

            // 起動し直した。端末に残っているのは、壊れたファイルと控えだけ。
            val restarted = store(gateway, journal)
            assertEquals("$written バイトで落ちた", ReadingTraceReadResult.Valid(before), restarted.load(after.vaultRelativePath, VAULT))

            // 次の保存でファイルも直る。控えが無くても読める。
            assertEquals(ReadingTraceSaveResult.Success, restarted.save(after, VAULT))
            assertEquals(ReadingTraceReadResult.Valid(after), store(gateway).load(after.vaultRelativePath, VAULT))
        }
    }

    /**
     * 失敗と返した保存が後から成立すると、置き直したメモが2件になり、消せなかったはずのメモが消える。
     * 逆に、書き終えていたのに失敗と返しても同じことが起きる。
     */
    @Test
    fun `失敗と返した保存は残らず、残った保存は失敗と返さない`() {
        val before = trace().copy(memos = listOf(MarginMemo("前から在るメモ", 1_000L)))
        val after = before.copy(memos = before.memos + MarginMemo("新しいメモ", 2_000L))
        val size = ReadingTraceJson.encode(after).size

        for (written in listOf(0, 3, size - 1, size)) {
            val gateway = FakeGateway()
            val journal = emptyDeviceFolder()
            store(gateway, journal).save(before, VAULT)
            gateway.failAfterBytes = written
            val saved = store(gateway, journal).save(after, VAULT)
            gateway.failAfterBytes = null

            val expected = if (saved is ReadingTraceSaveResult.Success) after else before
            assertEquals("$written バイトで失敗", ReadingTraceReadResult.Valid(expected), store(gateway, journal).load(before.vaultRelativePath, VAULT))
            assertEquals("$written バイトで失敗", written == size, saved is ReadingTraceSaveResult.Success)
        }
    }

    /** 書き終えたかを確かめられなければ失敗と返す。後で読めるようになっても、その保存は成立させない。 */
    @Test
    fun `書き終えたかを確かめられない保存は、後から成立しない`() {
        val before = trace().copy(memos = listOf(MarginMemo("前から在るメモ", 1_000L)))
        val after = before.copy(memos = before.memos + MarginMemo("新しいメモ", 2_000L))
        val gateway = FakeGateway()
        val journal = emptyDeviceFolder()
        store(gateway, journal).save(before, VAULT)
        gateway.failAfterBytes = Int.MAX_VALUE
        gateway.unreadableAfterWrite = true

        assertTrue(store(gateway, journal).save(after, VAULT) is ReadingTraceSaveResult.Failure)

        assertEquals(ReadingTraceReadResult.Valid(before), store(gateway, journal).load(before.vaultRelativePath, VAULT))
    }

    /** 初めて書くファイルが書きかけで止まると、読めないファイルが残る。読めないままだと、そのノートの記録がずっと止まる。 */
    @Test
    fun `初めての書き込みが途中で止まったファイルは、まだ書いていないと分かり、次の保存で直る`() {
        val gateway = FakeGateway()
        val journal = emptyDeviceFolder()
        gateway.dieAfterBytes = 0
        assertThrows(ProcessDied::class.java) { store(gateway, journal).save(trace(), VAULT) }
        gateway.dieAfterBytes = null

        val restarted = store(gateway, journal)
        assertEquals(ReadingTraceReadResult.NeverWritten, restarted.load(trace().vaultRelativePath, VAULT))
        assertEquals(ReadingTraceSaveResult.Success, restarted.save(trace(), VAULT))
        assertEquals(ReadingTraceReadResult.Valid(trace()), store(gateway).load(trace().vaultRelativePath, VAULT))
    }

    /** 端末内の控えを消せないと古い控えが残り続ける。それを書き戻すと、別の端末から届いた新しいメモが消える。 */
    @Test
    fun `消せずに残った控えは、正しく読めるファイルを変えない`() {
        val gateway = FakeGateway()
        val directory = Files.createTempDirectory("journal").toFile()
        val journal = DeviceFolder(directory)
        gateway.dieAfterBytes = 3
        assertThrows(ProcessDied::class.java) { store(gateway, journal).save(trace(), VAULT) }
        gateway.dieAfterBytes = null
        val key = ReadingTraceStore.keyFor(trace().vaultRelativePath)
        val arrived = ReadingTraceJson.encode(trace().copy(memos = listOf(MarginMemo("別の端末のメモ", 3_000L))))
        gateway.syncFromOutside(key, arrived)

        directory.setWritable(false)
        try {
            val restarted = store(gateway, journal)
            val loaded = restarted.load(trace().vaultRelativePath, VAULT) as ReadingTraceReadResult.Valid
            assertTrue(restarted.save(loaded.trace.withVisit(ReadingVisit(9_000L, null, 10)), VAULT) is ReadingTraceSaveResult.Failure)
        } finally {
            directory.setWritable(true)
        }

        assertArrayEquals(arrived, gateway.files[key])
    }

    /**
     * 端末内の控えを消せない間に、同期でファイルが別の中身になり、また元へ戻ることがある。
     * 一度用済みになった控えを当て直すと、別の端末が既に見せていたメモを次の保存が消す。
     */
    @Test
    fun `別の中身を読んだ後は、消せずに残った控えを二度と当てない`() {
        val gateway = FakeGateway()
        val directory = Files.createTempDirectory("journal").toFile()
        val journal = DeviceFolder(directory)
        val key = ReadingTraceStore.keyFor(trace().vaultRelativePath)
        store(gateway, journal).save(trace(), VAULT)
        val written = trace().copy(memos = listOf(MarginMemo("新しいメモ", 2_000L)))
        gateway.afterWrite = { directory.setWritable(false) }
        assertTrue(store(gateway, journal).save(written, VAULT) is ReadingTraceSaveResult.Failure)
        gateway.afterWrite = {}

        gateway.syncFromOutside(key, ReadingTraceJson.encode(trace().copy(noteTitle = "別の端末で書いた")))
        store(gateway, journal).load(trace().vaultRelativePath, VAULT)
        gateway.syncFromOutside(key, ReadingTraceJson.encode(written))
        directory.setWritable(true)

        val reopened = store(gateway, journal)
        val loaded = reopened.load(trace().vaultRelativePath, VAULT) as ReadingTraceReadResult.Valid
        assertEquals(written.memos, loaded.trace.memos)
        assertEquals(ReadingTraceSaveResult.Success, reopened.save(loaded.trace.withVisit(ReadingVisit(9_000L, null, 10)), VAULT))
        assertEquals(written.memos, (store(gateway).load(trace().vaultRelativePath, VAULT) as ReadingTraceReadResult.Valid).trace.memos)
    }

    /** 控えが残っている間は書く前の中身を読むので、成功と返すと、置いたと伝えたメモが次に開いたときに無い。 */
    @Test
    fun `控えを片付けられない保存は成功と返さず、書く前の中身のままになる`() {
        val gateway = FakeGateway()
        val directory = Files.createTempDirectory("journal").toFile()
        val journal = DeviceFolder(directory)
        store(gateway, journal).save(trace(), VAULT)
        gateway.afterWrite = { directory.setWritable(false) }

        val saved = store(gateway, journal).save(trace().copy(memos = listOf(MarginMemo("新しいメモ", 2_000L))), VAULT)

        assertTrue(saved is ReadingTraceSaveResult.Failure)
        assertEquals(ReadingTraceReadResult.Valid(trace()), store(gateway, journal).load(trace().vaultRelativePath, VAULT))
        directory.setWritable(true)
    }

    /** 今の中身を読めないまま書き始めると、途中で止まったときに戻す中身が無い。 */
    @Test
    fun `今の中身を読めないファイルには書かない`() {
        val gateway = FakeGateway()
        store(gateway).save(trace(), VAULT)
        gateway.failNextReadAndDropIndex = true

        assertTrue(store(gateway).save(trace().copy(noteTitle = "改名"), VAULT) is ReadingTraceSaveResult.Failure)

        assertEquals(1, gateway.writeCount)
    }

    /** 控えられないのに書くと、途中で落ちたときに前のメモまで失う。端末の空きが無いときに起きる。 */
    @Test
    fun `控えられないときはファイルに触らない`() {
        val gateway = FakeGateway()
        val saved = trace().copy(memos = listOf(MarginMemo("前から在るメモ", 1_000L)))
        store(gateway).save(saved, VAULT)

        val result = store(gateway, unwritableDeviceFolder()).save(saved.copy(memos = emptyList()), VAULT)

        assertTrue(result is ReadingTraceSaveResult.Failure)
        assertEquals(1, gateway.writeCount)
        assertEquals(ReadingTraceReadResult.Valid(saved), store(gateway).load(saved.vaultRelativePath, VAULT))
    }

    /** 控えが残ると、消したメモの言葉が端末内に残り、後でファイルが壊れたときに古い中身が戻る。 */
    @Test
    fun `書けた後と消した後には控えが残らない`() {
        val gateway = FakeGateway()
        val journal = emptyDeviceFolder()
        val trace = trace()
        val key = ReadingTraceStore.keyFor(trace.vaultRelativePath)

        store(gateway, journal).save(trace, VAULT)
        assertTrue("書けた後", journal.readAll().isEmpty())

        gateway.dieAfterBytes = 1
        assertThrows(ProcessDied::class.java) { store(gateway, journal).save(trace, VAULT) }
        assertEquals("前提: 落ちたので控えが在る", 1, journal.readAll().size)
        assertTrue(store(gateway, journal).deleteByKey(key, VAULT))
        assertTrue("消した後", journal.readAll().isEmpty())
    }

    /** 別の端末が後から書いた正しいファイルを、古い控えで隠さない。別の Vault の控えも使わない。 */
    @Test
    fun `正しく読めるファイルと別のVaultには控えを当てない`() {
        val gateway = FakeGateway()
        val journal = emptyDeviceFolder()
        val trace = trace()
        val key = ReadingTraceStore.keyFor(trace.vaultRelativePath)
        gateway.dieAfterBytes = 1
        assertThrows(ProcessDied::class.java) { store(gateway, journal).save(trace, VAULT) }

        val fromOtherDevice = trace.copy(memos = listOf(MarginMemo("別の端末のメモ", 3_000L)))
        gateway.syncFromOutside(key, ReadingTraceJson.encode(fromOtherDevice))
        assertEquals(ReadingTraceReadResult.Valid(fromOtherDevice), store(gateway, journal).load(trace.vaultRelativePath, VAULT))

        gateway.currentVaultKey = "content://other-vault"
        gateway.syncFromOutside(key, "壊れた".toByteArray())
        assertTrue(store(gateway, journal).load(trace.vaultRelativePath, gateway.currentVaultKey) is ReadingTraceReadResult.Corrupt)
    }

    /** 正しく読めたら控えは用済み。残すと、後でそのファイルが壊れたときに古い中身が戻る。 */
    @Test
    fun `正しく読めた後には控えが残らない`() {
        val gateway = FakeGateway()
        val journal = emptyDeviceFolder()
        val trace = trace()
        gateway.dieAfterBytes = 1
        assertThrows(ProcessDied::class.java) { store(gateway, journal).save(trace, VAULT) }

        val fromOtherDevice = trace.copy(memos = listOf(MarginMemo("別の端末のメモ", 3_000L)))
        gateway.syncFromOutside(ReadingTraceStore.keyFor(trace.vaultRelativePath), ReadingTraceJson.encode(fromOtherDevice))
        store(gateway, journal).load(trace.vaultRelativePath, VAULT)

        assertTrue(journal.readAll().isEmpty())
    }

    /** 書きかけの跡でないファイルに控えを当てると、別の端末から届く途中の新しいメモを、次の保存が古い中身で上書きする。 */
    @Test
    fun `自分の書きかけでない壊れ方には控えを当てない`() {
        val gateway = FakeGateway()
        val journal = emptyDeviceFolder()
        val trace = trace()
        gateway.dieAfterBytes = 1
        assertThrows(ProcessDied::class.java) { store(gateway, journal).save(trace, VAULT) }

        val arriving = ReadingTraceJson.encode(trace.copy(memos = listOf(MarginMemo("別の端末のメモ", 3_000L))))
        gateway.syncFromOutside(ReadingTraceStore.keyFor(trace.vaultRelativePath), arriving.copyOf(arriving.size - 1))

        assertTrue(store(gateway, journal).load(trace.vaultRelativePath, VAULT) is ReadingTraceReadResult.Corrupt)
    }

    /** ファイルに触る前に止まった保存の控えは、ファイルの中身と関係が無い。残すと、後の壊れ方に古い中身が当たる。 */
    @Test
    fun `ファイルに触る前に止まった保存の控えは残らない`() {
        val gateway = FakeGateway()
        val journal = emptyDeviceFolder()
        store(gateway, journal).save(trace(), VAULT)
        gateway.folderAvailable = false

        assertTrue(store(gateway, journal).save(trace().copy(noteTitle = "改名"), VAULT) is ReadingTraceSaveResult.Failure)

        assertTrue(journal.readAll().isEmpty())
    }

    /**
     * 壊れたファイルを直す保存も途中で落ちうる。前の中身を言えるのは前の控えだけなので、
     * 壊れた中身を「書く前の中身」として控え直すと、前のメモまで読めなくなる。
     */
    @Test
    fun `壊れたファイルを直す保存がまた止まっても前のメモは読める`() {
        val before = trace().copy(memos = listOf(MarginMemo("前から在るメモ", 1_000L)))
        val after = before.copy(memos = before.memos + MarginMemo("新しいメモ", 2_000L))
        val half = ReadingTraceJson.encode(before).size / 2

        val stops = mapOf<String, FakeGateway.() -> Unit>(
            "触る前に断られた" to { folderAvailable = false },
            "開く前に落ちた" to { dieBeforeWrite = 1 },
            "書きかけで落ちた" to { dieAfterBytes = half }
        )
        for ((name, stop) in stops) {
            val gateway = FakeGateway()
            val journal = emptyDeviceFolder()
            store(gateway, journal).save(before, VAULT)
            gateway.dieAfterBytes = half
            assertThrows(ProcessDied::class.java) { store(gateway, journal).save(before.copy(noteTitle = "改名"), VAULT) }
            gateway.dieAfterBytes = null

            gateway.stop()
            runCatching { store(gateway, journal).save(after, VAULT) }
            gateway.folderAvailable = true
            gateway.dieBeforeWrite = null
            gateway.dieAfterBytes = null

            val loaded = store(gateway, journal).load(before.vaultRelativePath, VAULT)
            assertEquals(name, before.memos, (loaded as? ReadingTraceReadResult.Valid)?.trace?.memos)
        }
    }

    @Test
    fun `saves then loads a trace`() {
        val gateway = FakeGateway()
        val store = store(gateway)
        val trace = trace()

        assertEquals(ReadingTraceSaveResult.Success, store.save(trace, VAULT))
        assertEquals(ReadingTraceReadResult.Valid(trace), store.load(trace.vaultRelativePath, VAULT))
    }

    @Test
    fun `unknown note reports none`() {
        val store = store(FakeGateway())

        assertEquals(ReadingTraceReadResult.None, store.load("never/read.md", VAULT))
    }

    @Test
    fun `corrupt bytes report corrupt without touching the note`() {
        val gateway = FakeGateway()
        gateway.files[ReadingTraceStore.keyFor("ideas/habit.md")] = "これはJSONではない".toByteArray()
        val store = store(gateway)

        assertTrue(store.load("ideas/habit.md", VAULT) is ReadingTraceReadResult.Corrupt)
        assertEquals(0, gateway.writeCount)
    }

    // ファイル名は相対パスのハッシュなので、中身のパスが食い違うのは
    // ハッシュ衝突か手による改変。信用せず孤立扱いにする。
    @Test
    fun `mismatched path inside the file is corrupt`() {
        val gateway = FakeGateway()
        // "other/note.md" の痕跡を "ideas/habit.md" のキーの位置へ置く
        gateway.files[ReadingTraceStore.keyFor("ideas/habit.md")] =
            ReadingTraceJson.encode(trace(path = "other/note.md"))
        val store = store(gateway)

        assertTrue(store.load("ideas/habit.md", VAULT) is ReadingTraceReadResult.Corrupt)
    }

    @Test
    fun `folder status reports ready when the sidecar folder exists`() {
        assertEquals(ReadingTraceFolderStatus.Ready, store(FakeGateway()).folderStatus())
    }

    @Test
    fun `folder status reports unavailable when the folder cannot be made`() {
        val gateway = FakeGateway().apply { folderAvailable = false }

        val status = store(gateway).folderStatus()

        assertTrue(status is ReadingTraceFolderStatus.Unavailable)
    }

    @Test
    fun `save fails when the folder cannot be made`() {
        val gateway = FakeGateway().apply { folderAvailable = false }

        val result = store(gateway).save(trace(), VAULT)

        assertTrue(result is ReadingTraceSaveResult.Failure)
    }

    @Test
    fun `write failure is reported without throwing`() {
        val gateway = FakeGateway().apply { writeError = IOException("書き込めませんでした") }

        val result = store(gateway).save(trace(), VAULT)

        assertEquals("書き込めませんでした", (result as ReadingTraceSaveResult.Failure).message)
    }

    /**
     * **上限を超える痕跡は書かずに断る。**
     *
     * 各欄の上限を満たしていても、JSONのエスケープで読込上限を超えられる。
     * 書いてしまうと**保存は成功し、次に開いたとき痕跡が消える**
     * （→ features/reflect_margin_memo.md 判断11）。
     *
     * **これは机上の心配ではない。** `ReadingTraceLimitsTest` が測る最悪ケースは、書く前に制御文字を落とす欄を
     * 「エスケープで2倍」で数えている。旧版が整えずに書いた見出し名や選別の文に制御文字（`\u00XX` で6倍）があれば、
     * 全欄が上限内のままファイルの上限を超えうる。ここがその最後の砦になる。
     */
    @Test
    fun `encode後に上限を超える痕跡は書かずに失敗を返す`() {
        val gateway = FakeGateway()
        val store = store(gateway)
        store.save(trace(), VAULT)
        val writesBefore = gateway.writeCount
        // 制御文字は1バイトが `\u0001` の6バイトへ広がる。正規化を通らない欄で再現する。
        val control = "\u0001"
        val huge = trace(
            visits = List(ReadingTraceLimits.MAX_VISITS) { index ->
                ReadingVisit(
                    atEpochMillis = index.toLong(),
                    deepestSectionTitle = control.repeat(ReadingTraceLimits.MAX_SECTION_TITLE_BYTES),
                    progressPercent = 50
                )
            }
        ).copy(
            aiSummary = control.repeat(ReadingTraceLimits.MAX_AI_SUMMARY_BYTES),
            aiSummaryVisitCount = ReadingTraceLimits.MAX_VISITS,
            aiSummaryKind = ReunionKind.Overview,
            markedAtEpochMillis = 1L,
            markedSummary = control.repeat(ReadingTraceLimits.MAX_AI_SUMMARY_BYTES),
            markedKind = ReunionKind.Overview,
            // メモの**本文**は入力時に正規化されるが、**見出し名は本文から来る**ので通らない。
            memos = List(ReadingTraceLimits.MAX_MEMOS) { index ->
                MarginMemo(
                    text = "普通の断片",
                    writtenAtEpochMillis = index.toLong(),
                    sectionTitle = control.repeat(ReadingTraceLimits.MAX_SECTION_TITLE_BYTES),
                    // 引用は入力時に整えるが、**最後の砦は整え方に頼らない**。上の欄だけでは上限に届かない。
                    passage = MemoPassage.Quoted(control.repeat(ReadingTraceLimits.MAX_QUOTE_BYTES), context = null, truncated = false)
                )
            }
        )

        val result = store.save(huge, VAULT)

        assertTrue("上限超過を書き込んだか、直らない失敗だと伝えていない", (result as? ReadingTraceSaveResult.Failure)?.tooLarge == true)
        assertEquals("既存のファイルへ触れた", writesBefore, gateway.writeCount)
    }

    /**
     * **288KB まで書けた痕跡は、これからも読める。** 上限を下げると、その大きさのメモと訪問が画面から消える。
     *
     * 旧版が整えずに書いた見出し名は6倍に膨らむ制御文字を含みうるので、`ReadingTraceLimitsTest` が測る最悪より大きくなる。
     * そちらは「これから書くもの」が収まることだけを見ていて、保存済みのものが読めることは言わない。
     */
    @Test
    fun `上限の近くまで書かれた保存済みの痕跡を読める`() {
        val inflating = { bytes: Int -> "\u0001".repeat(bytes) }
        val saved = trace(
            path = inflating(ReadingTraceLimits.MAX_RELATIVE_PATH_BYTES),
            visits = List(ReadingTraceLimits.MAX_VISITS) { ReadingVisit(it.toLong(), inflating(ReadingTraceLimits.MAX_SECTION_TITLE_BYTES), 50) }
        ).copy(
            documentId = inflating(ReadingTraceLimits.MAX_DOCUMENT_ID_BYTES),
            aiSummary = inflating(ReadingTraceLimits.MAX_AI_SUMMARY_BYTES),
            aiSummaryVisitCount = ReadingTraceLimits.MAX_VISITS,
            aiSummaryKind = ReunionKind.Overview,
            markedAtEpochMillis = 1L,
            markedSummary = inflating(ReadingTraceLimits.MAX_AI_SUMMARY_BYTES),
            markedKind = ReunionKind.Overview,
            memos = List(ReadingTraceLimits.MAX_MEMOS) { index ->
                MarginMemo(
                    text = "\"".repeat(ReadingTraceLimits.MAX_MEMO_BYTES),
                    writtenAtEpochMillis = index.toLong(),
                    sectionTitle = inflating(ReadingTraceLimits.MAX_SECTION_TITLE_BYTES),
                    passage = MemoPassage.Quoted("\"".repeat(ReadingTraceLimits.MAX_QUOTE_BYTES), context = null, truncated = false)
                )
            }
        )
        val bytes = ReadingTraceJson.encode(saved)
        assertTrue("前提: 288KB の近くの大きさになっていない（${bytes.size}）", bytes.size in 272 * 1024 + 1..288 * 1024)
        val gateway = FakeGateway()
        val store = store(gateway)
        gateway.syncFromOutside(ReadingTraceStore.keyFor(saved.vaultRelativePath), bytes)

        assertEquals(ReadingTraceReadResult.Valid(saved), store.load(saved.vaultRelativePath, VAULT))
    }

    @Test
    fun `invalid trace is rejected before any write`() {
        val gateway = FakeGateway()

        val result = store(gateway).save(trace(visits = emptyList()), VAULT)

        assertTrue(result is ReadingTraceSaveResult.Failure)
        assertEquals(0, gateway.writeCount)
    }

    @Test
    fun `saving twice overwrites the same file`() {
        val gateway = FakeGateway()
        val store = store(gateway)
        val first = trace()
        val second = first.withVisit(ReadingVisit(2_000L, "まとめ", 100))

        store.save(first, VAULT)
        store.save(second, VAULT)

        assertEquals(1, gateway.files.size)
        assertEquals(ReadingTraceReadResult.Valid(second), store.load(second.vaultRelativePath, VAULT))
    }

    @Test
    fun `key is stable per path and differs across paths`() {
        assertEquals(
            ReadingTraceStore.keyFor("ideas/habit.md"),
            ReadingTraceStore.keyFor("ideas/habit.md")
        )
        assertTrue(
            ReadingTraceStore.keyFor("ideas/habit.md") != ReadingTraceStore.keyFor("ideas/other.md")
        )
    }

    // ファイル名に使えない文字（"/" 等）が残らないこと
    @Test
    fun `key is filename safe hex`() {
        val key = ReadingTraceStore.keyFor("ideas/2026/日本語 のノート.md")

        assertTrue("16進64桁でない: $key", Regex("[0-9a-f]{64}").matches(key))
    }

    // ── Vault識別子の受け渡し ──────────────────────────────────────────────────

    // 「どのVaultへの要求か」はStoreが判断せず、そのままGatewayへ運ぶ。
    // 実際の照合はGateway（＝書き込み直前）で行うことで、切替との競合を閉じる。
    @Test
    fun `vault key is forwarded to the gateway`() {
        val gateway = FakeGateway().apply { currentVaultKey = "content://old-vault" }
        val store = store(gateway)

        store.save(trace(), "content://old-vault")
        store.load("ideas/habit.md", "content://old-vault")

        assertEquals(listOf("content://old-vault"), gateway.writtenVaultKeys)
        assertEquals(setOf("content://old-vault"), gateway.readVaultKeys.toSet())
    }

    // 切替後のVaultへ旧Vault向けの要求が届いても、書かずに失敗として返る。
    @Test
    fun `save for a stale vault is rejected`() {
        val gateway = FakeGateway().apply { currentVaultKey = "content://new-vault" }
        val store = store(gateway)

        val result = store.save(trace(), "content://old-vault")

        assertTrue(result is ReadingTraceSaveResult.Failure)
        assertTrue(gateway.files.isEmpty())
    }

    @Test
    fun `load for a stale vault reports none`() {
        val gateway = FakeGateway()
        val store = store(gateway)
        store.save(trace(), VAULT)
        gateway.currentVaultKey = "content://new-vault"

        assertEquals(ReadingTraceReadResult.None, store.load("ideas/habit.md", VAULT))
    }

    // --- 列挙API（段階1）-------------------------------------------------------
    //
    // 孤児判定はキーの集合差で行う（キー = sha256(相対パス) なのでファイルを1つも
    // 読まずに済む）。したがって「列挙できなかった」を「1件も無い」に畳むと、
    // 全痕跡が孤児に見える。ここはその一点を守るためのテスト群。

    @Test
    fun `listKeys returns the key of every saved trace`() {
        val store = store(FakeGateway())
        store.save(trace(path = "ideas/habit.md"), VAULT)
        store.save(trace(path = "journal/2026.md"), VAULT)

        val listing = store.listKeys(VAULT)

        assertEquals(
            setOf(
                ReadingTraceStore.keyFor("ideas/habit.md"),
                ReadingTraceStore.keyFor("journal/2026.md")
            ),
            (listing as ReadingTraceKeyListing.Available).keys
        )
    }

    @Test
    fun `listKeys reports unavailable instead of an empty set when listing fails`() {
        val gateway = FakeGateway()
        val store = store(gateway)
        store.save(trace(), VAULT)
        gateway.listingUnreadable = true

        // ここが空集合になると、保存済みの痕跡がすべて孤児として削除候補になる。
        assertTrue(store.listKeys(VAULT) is ReadingTraceKeyListing.Unavailable)
    }

    @Test
    fun `listKeys returns an empty set when nothing has been saved`() {
        val store = store(FakeGateway())

        // 「本当に0件」は Available(empty)。Unavailable と混ぜない。
        assertEquals(
            emptySet<String>(),
            (store.listKeys(VAULT) as ReadingTraceKeyListing.Available).keys
        )
    }

    @Test
    fun `listKeys is unavailable for a different vault`() {
        val gateway = FakeGateway()
        val store = store(gateway)
        store.save(trace(), VAULT)
        gateway.currentVaultKey = "content://new-vault"

        assertTrue(store.listKeys(VAULT) is ReadingTraceKeyListing.Unavailable)
    }

    @Test
    fun `listKeys surfaces gateway exceptions as unavailable`() {
        val store = store(ThrowingListGateway())

        assertTrue(store.listKeys(VAULT) is ReadingTraceKeyListing.Unavailable)
    }

    // --- キー指定の読み出し（孤児はパスが分からないため必要）---------------------

    @Test
    fun `loadByKey reads a trace when only the key is known`() {
        val store = store(FakeGateway())
        store.save(trace(path = "ideas/habit.md"), VAULT)

        val result = store.loadByKey(ReadingTraceStore.keyFor("ideas/habit.md"), VAULT)

        assertEquals(
            "ideas/habit.md",
            (result as ReadingTraceReadResult.Valid).trace.vaultRelativePath
        )
    }

    @Test
    fun `loadByKey returns none for an unknown key`() {
        val store = store(FakeGateway())

        assertEquals(
            ReadingTraceReadResult.None,
            store.loadByKey(ReadingTraceStore.keyFor("missing.md"), VAULT)
        )
    }

    // --- 索引の陳腐化（外部同期で後から増えたファイル）-----------------------------
    //
    // Gateway は置き場の子一覧を1回だけ読んで索引に持つ。別端末が作った痕跡が
    // 後から同期されても自力では気づけないので、**不在だった時にだけ**索引を捨てて
    // 作り直す。作り直しには頻度の上限があり、未読ノートを開くたびに全走査しない。

    @Test
    fun `a trace that arrived by external sync becomes readable after the index is rebuilt`() {
        val clock = ElapsedClock()
        val gateway = FakeGateway()
        val store = store(gateway, clock)
        // 索引を作る（この時点では空）
        store.load("ideas/habit.md", VAULT)
        // 別端末が作った痕跡が、索引を作った後に同期で着地する
        val synced = trace(path = "ideas/habit.md")
        gateway.syncFromOutside(ReadingTraceStore.keyFor("ideas/habit.md"), ReadingTraceJson.encode(synced))
        clock.advance(REFRESH_INTERVAL)

        assertEquals(ReadingTraceReadResult.Valid(synced), store.load("ideas/habit.md", VAULT))
    }

    // 索引に無いまま保存すると、SAF実装は createDocument して同じキーのファイルを2つ作る。
    // Controller は必ず load → save の順で書くので、load 側で作り直せばここも塞がる。
    @Test
    fun `appending to an externally synced trace does not create a second file`() {
        val clock = ElapsedClock()
        val gateway = FakeGateway()
        val store = store(gateway, clock)
        store.load("ideas/habit.md", VAULT)
        gateway.syncFromOutside(
            ReadingTraceStore.keyFor("ideas/habit.md"),
            ReadingTraceJson.encode(trace(path = "ideas/habit.md"))
        )
        clock.advance(REFRESH_INTERVAL)

        val existing = store.load("ideas/habit.md", VAULT) as ReadingTraceReadResult.Valid
        store.save(existing.trace.withVisit(ReadingVisit(2_000L, "まとめ", 100)), VAULT)

        assertEquals(0, gateway.createCount)
        assertEquals(1, gateway.files.size)
    }

    // 見つかっている間は索引を疑わない。ここが崩れると、キャッシュを置いた意味が消える。
    @Test
    fun `a hit never rebuilds the index`() {
        val clock = ElapsedClock()
        val gateway = FakeGateway()
        val store = store(gateway, clock)
        store.save(trace(), VAULT)

        clock.advance(REFRESH_INTERVAL * 10)
        store.load("ideas/habit.md", VAULT)

        assertEquals(0, gateway.invalidateCount)
    }

    // 未読ノートを続けて開くと毎回ミスする。ここで毎回作り直すと全走査が復活する。
    @Test
    fun `repeated misses within the interval rebuild the index only once`() {
        val clock = ElapsedClock()
        val gateway = FakeGateway()
        val store = store(gateway, clock)

        store.load("never/read.md", VAULT)
        clock.advance(REFRESH_INTERVAL - 1)
        store.load("never/read.md", VAULT)

        assertEquals(1, gateway.invalidateCount)
    }

    @Test
    fun `a miss after the interval rebuilds the index again`() {
        val clock = ElapsedClock()
        val gateway = FakeGateway()
        val store = store(gateway, clock)

        store.load("never/read.md", VAULT)
        clock.advance(REFRESH_INTERVAL)
        store.load("never/read.md", VAULT)

        assertEquals(2, gateway.invalidateCount)
    }

    // 壊れたファイルは「見えている」ので、索引が古いことの証拠にならない。
    @Test
    fun `a corrupt file does not rebuild the index`() {
        val clock = ElapsedClock()
        val gateway = FakeGateway()
        gateway.files[ReadingTraceStore.keyFor("ideas/habit.md")] = "これはJSONではない".toByteArray()
        val store = store(gateway, clock)

        assertTrue(store.load("ideas/habit.md", VAULT) is ReadingTraceReadResult.Corrupt)
        assertEquals(0, gateway.invalidateCount)
    }

    // 作り直しは1回だけ。本当に無いものを探して読み出しが繰り返されない。
    @Test
    fun `a trace that is really absent reports none after a single retry`() {
        val clock = ElapsedClock()
        val gateway = FakeGateway()
        val store = store(gateway, clock)

        assertEquals(ReadingTraceReadResult.None, store.load("never/read.md", VAULT))
        assertEquals(2, gateway.readCount)
    }

    // Gateway は読込に失敗すると**自力で索引を捨ててから** null を返す。
    // 「実際に捨てたか」を作り直しの条件にすると、この直後だけ読み直しが行われず、
    // 作り直せば読めるはずの痕跡をその回だけ取りこぼす。
    @Test
    fun `a read that already dropped the index still gets its rebuild`() {
        val clock = ElapsedClock()
        val gateway = FakeGateway()
        val store = store(gateway, clock)
        val existing = trace(path = "ideas/habit.md")
        gateway.syncFromOutside(ReadingTraceStore.keyFor("ideas/habit.md"), ReadingTraceJson.encode(existing))
        gateway.failNextReadAndDropIndex = true

        assertEquals(ReadingTraceReadResult.Valid(existing), store.load("ideas/habit.md", VAULT))
    }

    // 旧Vaultの索引を抱えたまま切り替わり、新Vaultへ一度も触れないうちに
    // 遅れた旧Vault向けの読み出しが届く順序。索引が旧Vaultのものかどうかで判定すると
    // ここで枠を食い、直後の正当なミスが60秒作り直せなくなる。
    @Test
    fun `a stale vault load does not spend the budget when the cached index is also stale`() {
        val clock = ElapsedClock()
        val gateway = FakeGateway()
        val store = store(gateway, clock)
        // Vault A の索引を作る（1回目の作り直しがここで起きる）
        store.load("ideas/habit.md", VAULT)
        clock.advance(REFRESH_INTERVAL)
        // Vault B へ切替。Bへは一度も触れていないので、索引はAのまま残っている。
        gateway.currentVaultKey = "content://b"

        // 切替前に出た A 向けの読み出しが遅れて届く
        store.load("ideas/habit.md", VAULT)
        assertEquals(1, gateway.invalidateCount)

        // 枠が残っているので、B の正当なミスはちゃんと作り直せる
        store.load("ideas/habit.md", "content://b")
        assertEquals(2, gateway.invalidateCount)
    }

    // 旧Vault向けの遅れた読み出しが、現在のVaultの正常な索引を捨ててはいけない。
    // 枠も消費させない（消費されると、直後の正当なミスが作り直せなくなる）。
    @Test
    fun `a load for a stale vault neither drops the current index nor spends the budget`() {
        val clock = ElapsedClock()
        val gateway = FakeGateway().apply { currentVaultKey = "content://b" }
        val store = store(gateway, clock)
        // Vault B の索引を作る（1回目の作り直しがここで起きる）
        store.load("ideas/habit.md", "content://b")
        clock.advance(REFRESH_INTERVAL)

        // 切替前の Vault A へ向けた読み出しが遅れて届く
        store.load("ideas/habit.md", "content://a")
        assertEquals(1, gateway.invalidateCount)

        // 枠が残っているので、直後の B のミスはちゃんと作り直せる
        store.load("ideas/habit.md", "content://b")
        assertEquals(2, gateway.invalidateCount)
    }

    @Test
    fun `loadByKey rejects a file whose contents do not match its key`() {
        val gateway = FakeGateway()
        val store = store(gateway)
        // 中身は habit.md のまま、別キーのファイルとして置く（改名・取り違えの再現）。
        // 索引を作る前に置くのは、**この検査が索引の作り直しに依存しないようにする**ため。
        gateway.files[ReadingTraceStore.keyFor("journal/other.md")] =
            ReadingTraceJson.encode(trace(path = "ideas/habit.md"))

        val result = store.loadByKey(ReadingTraceStore.keyFor("journal/other.md"), VAULT)

        assertTrue(result is ReadingTraceReadResult.Corrupt)
    }
}

private class ThrowingListGateway : ReadingTraceDocumentGateway {
    override fun isAbsent(key: String, vaultKey: String): Boolean = false
    override fun ensureFolder(): Boolean = true
    override fun read(key: String, maximumBytes: Int, vaultKey: String): ByteArray? = null
    override fun write(key: String, bytes: ByteArray, vaultKey: String) = Unit
    override fun listKeys(vaultKey: String): Set<String>? = throw RuntimeException("boom")
    override fun delete(key: String, vaultKey: String): Boolean = throw RuntimeException("boom")
    override fun prepareIndexRebuild(vaultKey: String): Boolean = false
}

private const val VAULT = "content://vault"

private val REFRESH_INTERVAL = ReadingTraceStore.DEFAULT_INDEX_REFRESH_INTERVAL_MILLIS

/**
 * 経過時間の偽装。**0 から始める** — 本番の測定源が 0 付近を返す状況を含めて、
 * 初回の作り直しが抑止されないことを確かめたい。
 */
private class ElapsedClock {
    private var current = 0L

    fun now(): Long = current

    fun advance(by: Long) {
        current += by
    }
}

private fun store(gateway: FakeGateway, clock: ElapsedClock) =
    ReadingTraceStore(gateway, emptyDeviceFolder(), clock::now, REFRESH_INTERVAL)

/**
 * SAF実装の構造を写したFake。**`files`（ディスク）と `indexedKeys`（索引）を分ける**のが要点で、
 * 分けないと「外部同期でディスクにだけ増えたファイル」という状態を作れず、
 * 索引の陳腐化を再現できない。
 *
 * 読み書きは索引経由。索引が null なら次の読み書きが `files` から作り直す
 * （SAF実装の `folderIndexOf` と同じく遅延再構築）。
 */
private fun store(gateway: ReadingTraceDocumentGateway, journal: DeviceFolder = emptyDeviceFolder()) =
    ReadingTraceStore(gateway, journal)

/** プロセスの死。**`Exception` にしない** — 本番の `catch (error: Exception)` は、死んだプロセスでは走らない。 */
private class ProcessDied : Error()

private class FakeGateway : ReadingTraceDocumentGateway {
    val files = mutableMapOf<String, ByteArray>()
    val readVaultKeys = mutableListOf<String>()
    val writtenVaultKeys = mutableListOf<String>()
    var folderAvailable = true
    var writeError: Exception? = null

    /** 次の [write] が、前の中身を消してここまで書いたところでプロセスごと落ちる。 */
    var dieAfterBytes: Int? = null

    /** [write] が、前の中身を消してここまで書いたところで失敗する。プロセスは生きている。 */
    var failAfterBytes: Int? = null

    /** [failAfterBytes] で失敗した直後の1回だけ、読み取りも失敗する。 */
    var unreadableAfterWrite = false

    /** [write] が書き終えた直後に走る。 */
    var afterWrite: () -> Unit = {}

    /** この回数目の [write] で、ファイルに触る前にプロセスごと落ちる。 */
    var dieBeforeWrite: Int? = null
    /** SAF実装と同じく、要求のVaultキーが現在のVaultと違えば拒む。 */
    var currentVaultKey = VAULT
    var readCount = 0
        private set
    var writeCount = 0
        private set

    /**
     * 索引に載っていないキーへ書いた回数＝**SAF実装が `createDocument` する回数**。
     * 物理的な `hash (1).json` は再現しないが、「新規作成という判断が起きたか」は数えられる。
     */
    var createCount = 0
        private set
    var invalidateCount = 0
        private set

    /** SAF実装が「列挙できなかった」を返す状態。空フォルダとは区別する。 */
    var listingUnreadable = false
    var listKeysCount = 0
        private set

    /** null なら索引未構築。次の読み書きが `files` から作り直す。 */
    private var indexedKeys: MutableSet<String>? = null

    /** 索引がどのVaultのものか。SAF実装の `FolderIndex.vault` にあたる。 */
    private var indexedVaultKey: String? = null

    /**
     * 次の [read] で、キャッシュ済みUriの読込に失敗したことにする。
     * SAF実装はこの時**自力で索引を捨ててから** null を返す。
     */
    var failNextReadAndDropIndex = false

    /** 索引を経由せずディスクへ置く。外部同期で後からファイルが現れた状態を作る。 */
    fun syncFromOutside(key: String, bytes: ByteArray) {
        files[key] = bytes
    }

    /** SAF実装の `folderIndexOf` と同じく、別Vaultの索引は使わず作り直す。 */
    private fun index(): MutableSet<String> {
        indexedKeys?.let { if (indexedVaultKey == currentVaultKey) return it }
        return files.keys.toMutableSet().also {
            indexedKeys = it
            indexedVaultKey = currentVaultKey
        }
    }

    override fun ensureFolder(): Boolean = folderAvailable

    override fun isAbsent(key: String, vaultKey: String): Boolean =
        vaultKey == currentVaultKey && folderAvailable && key !in index()

    /**
     * SAF実装と同じく、**捨てるだけで作り直さない**（列挙は次の読み書きが行う）。
     * 判定は「現在のVaultか」だけ。索引が既に無くても、旧Vaultの索引を抱えていても、
     * 現在のVaultなら作り直す価値がある。
     */
    override fun prepareIndexRebuild(vaultKey: String): Boolean {
        if (vaultKey != currentVaultKey) return false
        invalidateCount++
        indexedKeys = null
        indexedVaultKey = null
        return true
    }

    override fun listKeys(vaultKey: String): Set<String>? {
        listKeysCount++
        if (vaultKey != currentVaultKey) return null
        if (listingUnreadable) return null
        return files.keys.toSet()
    }

    /** SAF実装と同じく、Vault不一致・削除失敗は false。 */
    var deleteSucceeds = true
    var deletedKeys = mutableListOf<String>()

    override fun delete(key: String, vaultKey: String): Boolean {
        if (vaultKey != currentVaultKey) return false
        if (!deleteSucceeds) return false
        deletedKeys += key
        indexedKeys?.remove(key)
        return files.remove(key) != null
    }

    override fun read(key: String, maximumBytes: Int, vaultKey: String): ByteArray? {
        readCount++
        readVaultKeys += vaultKey
        // SAF実装は openInputStream の失敗時、索引を捨ててから null を返す。
        if (failNextReadAndDropIndex) {
            failNextReadAndDropIndex = false
            indexedKeys = null
            indexedVaultKey = null
            return null
        }
        if (vaultKey != currentVaultKey) return null
        if (!folderAvailable) return null
        // 索引に載っていないものは、ディスクにあっても見えない（SAF実装と同じ）。
        if (key !in index()) return null
        val bytes = files[key] ?: return null
        if (bytes.size > maximumBytes) throw NoteFileTooLargeException(bytes.size, maximumBytes)
        return bytes.copyOf()
    }

    override fun write(key: String, bytes: ByteArray, vaultKey: String) {
        writeCount++
        writtenVaultKeys += vaultKey
        dieBeforeWrite?.let { remaining ->
            if (remaining <= 1) throw ProcessDied()
            dieBeforeWrite = remaining - 1
        }
        if (vaultKey != currentVaultKey) {
            throw IOException("Vaultが切り替わったため痕跡を保存しませんでした。")
        }
        if (!folderAvailable) throw IOException("痕跡の保存先を用意できませんでした。")
        dieAfterBytes?.let { written ->
            index().add(key)
            files[key] = bytes.copyOf(minOf(written, bytes.size))
            throw ProcessDied()
        }
        failAfterBytes?.let { written ->
            index().add(key)
            files[key] = bytes.copyOf(minOf(written, bytes.size))
            failNextReadAndDropIndex = unreadableAfterWrite
            throw IOException("途中で書けなくなった")
        }
        writeError?.let { throw it }
        // 索引に無ければ新規作成。SAF実装ではここで createDocument が走り、
        // 実体が既にディスクにあれば同じキーのファイルが2つできる。
        if (index().add(key)) createCount++
        files[key] = bytes.copyOf()
        afterWrite()
    }
}

private fun trace(
    path: String = "ideas/habit.md",
    visits: List<ReadingVisit> = listOf(ReadingVisit(1_000L, "導入", 40))
) = ReadingTrace(
    vaultRelativePath = path,
    noteTitle = "習慣について",
    documentId = "doc-1",
    visits = visits
)
