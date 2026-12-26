package com.example.newproject.data

import android.os.Bundle
import android.provider.DocumentsContract
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.newproject.controller.ReadingTraceController
import com.example.newproject.model.MarginMemo
import com.example.newproject.model.ReadingTrace
import com.example.newproject.model.ReadingVisit
import com.example.newproject.testing.FakeVaultDocumentsProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** 途中までの一覧に付く印。`queryChildDocuments` が認めているのはこの2つ。 */
internal fun unfinishedMarks(): Map<String, Bundle> = mapOf(
    "読み込み中" to Bundle().apply { putBoolean(DocumentsContract.EXTRA_LOADING, true) },
    "失敗した" to Bundle().apply { putString(DocumentsContract.EXTRA_ERROR, "読めませんでした") }
)

/**
 * 痕跡の置き場の一覧が途中までのとき（→ features/reflect_reading_trace.md 判断14）。
 * 印はカーソルの `extras` に付くので、JVM の偽の境界では書けない。
 */
@RunWith(AndroidJUnit4::class)
class ReadingTraceListingInstrumentationTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val vaultKey = FakeVaultDocumentsProvider.treeUri.toString()
    private val device = File(context.cacheDir, "trace-listing-test")
    private val trace = ReadingTrace(
        vaultRelativePath = PATH,
        noteTitle = "習慣について",
        documentId = null,
        visits = listOf(ReadingVisit(1_000L, "導入", 10))
    )

    private fun store() = ReadingTraceStore(
        SafReadingTraceDocumentGateway(context.contentResolver) { FakeVaultDocumentsProvider.treeUri },
        DeviceFolder(File(device, "journal"))
    )

    private fun heldMemos() = HeldMemoStore(DeviceFolder(File(device, "held")))

    private fun traceFileNames(): Set<String> = querySafChildren(
        context.contentResolver,
        FakeVaultDocumentsProvider.treeUri,
        "${FakeVaultDocumentsProvider.ROOT_ID}/$FOLDER"
    ).items.map { it.name }.toSet()

    @Before
    fun setUp() {
        FakeVaultDocumentsProvider.cacheRootHolder = context.cacheDir
    }

    @After
    fun tearDown() {
        device.deleteRecursively()
    }

    /** 消せなかった痕跡が、まだ一覧に出ていないだけで「もう無い」と読むと、置いたと伝えたメモの唯一の控えを捨てる。 */
    @Test
    fun 痕跡を消せなかった直後の一覧が途中なら預かったメモを捨てない() = runBlocking<Unit> {
        val memo = MarginMemo("まだ書けていないメモ", 2_000L)
        for ((mark, extras) in unfinishedMarks()) {
            for ((folder, hidden) in listOf("" to FOLDER, FOLDER to "$KEY.json")) {
                val case = "$mark・${folder.ifEmpty { "ルート" }}"
                FakeVaultDocumentsProvider.reset()
                val store = store()
                assertEquals(case, ReadingTraceSaveResult.Success, store.save(trace, vaultKey))
                assertTrue(case, heldMemos().hold(vaultKey, PATH, memo))
                val controller = ReadingTraceController(
                    persistScope = this,
                    persistence = store,
                    heldStore = heldMemos(),
                    currentVaultKey = { vaultKey }
                )

                FakeVaultDocumentsProvider.undeletable = true
                FakeVaultDocumentsProvider.makeUnfinished(folder, extras, hiddenName = hidden)
                assertFalse(case, controller.deleteTrace(KEY, vaultKey, PATH) { true })
                assertEquals(case, listOf(memo), heldMemos().memos(vaultKey, PATH))

                FakeVaultDocumentsProvider.undeletable = false
                FakeVaultDocumentsProvider.finishListings()
                assertTrue("$case: そろってから押し直す", controller.deleteTrace(KEY, vaultKey, PATH) { true })
                assertEquals(case, emptyList<MarginMemo>(), heldMemos().memos(vaultKey, PATH))
            }
        }
    }

    /** 見えている1つだけを消して「消した」と返すと、消したはずの記録が、一覧のそろった後の整理でまた出る。 */
    @Test
    fun 同じノートの痕跡が2つあり一覧に片方しか出ていなければ何も消さない() = runBlocking<Unit> {
        val memo = MarginMemo("まだ書けていないメモ", 2_000L)
        val both = setOf("$KEY.json", "$KEY (1).json")
        for ((mark, extras) in unfinishedMarks()) {
            FakeVaultDocumentsProvider.reset()
            assertEquals(mark, ReadingTraceSaveResult.Success, store().save(trace, vaultKey))
            FakeVaultDocumentsProvider.putFile("$FOLDER/$KEY (1).json", "{}")
            assertTrue(mark, heldMemos().hold(vaultKey, PATH, memo))
            val controller = ReadingTraceController(
                persistScope = this,
                persistence = store(),
                heldStore = heldMemos(),
                currentVaultKey = { vaultKey }
            )

            FakeVaultDocumentsProvider.makeUnfinished(FOLDER, extras, hiddenName = "$KEY (1).json")
            repeat(2) { assertFalse(mark, controller.deleteTrace(KEY, vaultKey, PATH) { true }) }
            FakeVaultDocumentsProvider.finishListings()
            assertEquals(mark, both, traceFileNames())
            assertEquals(mark, listOf(memo), heldMemos().memos(vaultKey, PATH))

            assertTrue("$mark: そろってから押し直す", controller.deleteTrace(KEY, vaultKey, PATH) { true })
            assertEquals(mark, emptySet<String>(), traceFileNames())
            assertEquals(mark, emptyList<MarginMemo>(), heldMemos().memos(vaultKey, PATH))
        }
    }

    /** 途中の一覧でも、見えているものは在る。まるごと読めない扱いにすると、同期の遅い Vault でメモが出ない。 */
    @Test
    fun 一覧が途中でも見えている痕跡は読める() {
        for ((mark, extras) in unfinishedMarks()) {
            FakeVaultDocumentsProvider.reset()
            assertEquals(mark, ReadingTraceSaveResult.Success, store().save(trace, vaultKey))
            FakeVaultDocumentsProvider.makeUnfinished("", extras)
            FakeVaultDocumentsProvider.makeUnfinished(FOLDER, extras)

            assertEquals(mark, ReadingTraceReadResult.Valid(trace), store().load(PATH, vaultKey))
        }
    }

    private companion object {
        const val PATH = "ideas/habit.md"
        const val FOLDER = "_ReadingTraces"
        val KEY = ReadingTraceStore.keyFor(PATH)
    }
}
