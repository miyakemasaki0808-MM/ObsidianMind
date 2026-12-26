package com.example.newproject

import com.example.newproject.data.DeviceFolder
import com.example.newproject.data.HeldMemoStore
import com.example.newproject.data.ReadingTraceFolderStatus
import com.example.newproject.data.ReadingTraceJson
import com.example.newproject.data.ReadingTraceKeyListing
import com.example.newproject.data.ReadingTracePersistence
import com.example.newproject.data.ReadingTraceReadResult
import com.example.newproject.data.ReadingTraceSaveResult
import com.example.newproject.data.ReadingTraceStore
import com.example.newproject.model.ReadingTrace
import com.example.newproject.model.ReadingTraceLimits
import com.example.newproject.model.ReadingVisit
import com.example.newproject.model.MarginMemo
import com.example.newproject.model.ReunionKind
import java.io.File
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Runnable
import java.nio.file.Files

// 読書痕跡の2つの Controller（訪問と再会カード）のテストが共有する足場。
/** 現在選択中のVault。切替を再現するために書き換えられる。 */
internal class FakeVault(var key: String? = VAULT_A)

internal const val VAULT_A = "content://vault-a"
internal const val VAULT_B = "content://vault-b"

/** テスト用の余白メモ。日時は明示できる（合流の重複排除が日時を見るため）。 */
internal fun memoOf(text: String, at: Long = 1_000L, section: String? = null) =
    MarginMemo(text = text, writtenAtEpochMillis = at, sectionTitle = section)

/** 訪問 [count] 件を持つ痕跡。到達率は 10×件数% で、最後の訪問は途中まで（件数が10未満のとき）。 */
internal fun storedTrace(
    count: Int,
    path: String = "ideas/habit.md",
    aiSummary: String? = null,
    aiSummaryVisitCount: Int? = null
) = ReadingTrace(
    vaultRelativePath = path,
    noteTitle = "習慣について",
    documentId = "doc-1",
    visits = (1..count).map { ReadingVisit(it * 1_000L, "導入", 10 * it) },
    aiSummary = aiSummary,
    aiSummaryVisitCount = aiSummaryVisitCount,
    // 種別は「最後に試みた生成」に付く（→ validateReadingTrace）。
    aiSummaryKind = aiSummaryVisitCount?.let { ReunionKind.Overview }
)

/**
 * 「まだ考えたい」の印が付いた痕跡。**画面からは付けられないが、既存のファイルには残っている**ので、
 * 読み書き・合流・退避が欄を落とさないことを確かめるときに使う。
 */
internal fun ReadingTrace.withMark(summary: String, kind: ReunionKind, atEpochMillis: Long): ReadingTrace = copy(
    markedAtEpochMillis = atEpochMillis,
    markedSummary = summary,
    markedKind = kind
)

/** 端末内のフォルダ。**同じものを2つの Controller へ順に渡すと、プロセスが終わって起動し直した形になる。** */
internal fun emptyDeviceFolder() = DeviceFolder(emptyDeviceDirectory())

/** [emptyDeviceFolder] の実体。読めない・消せない端末を作るときに、権限を触るために使う。 */
internal fun emptyDeviceDirectory(): File = Files.createTempDirectory("device-folder").toFile().apply { deleteOnExit() }

internal fun emptyHeldMemos() = HeldMemoStore(emptyDeviceFolder())

/** 端末の空きが無いときのように、何も書けない置き場。 */
internal fun unwritableDeviceFolder(): DeviceFolder =
    DeviceFolder(File.createTempFile("device-folder", null).apply { deleteOnExit() })

/** [hold] の間に頼まれた仕事だけを [release] まで溜めておく。ほかは [next] へそのまま渡す。 */
internal class HoldingDispatcher(private val next: CoroutineDispatcher) : CoroutineDispatcher() {
    private val held = mutableListOf<Pair<CoroutineContext, Runnable>>()
    private var holding = false

    override fun dispatch(context: CoroutineContext, block: Runnable) {
        if (holding) held += context to block else next.dispatch(context, block)
    }

    fun hold() {
        holding = true
    }

    /** これから頼まれる仕事は通す。溜めた分は止めたまま。 */
    fun passOthers() {
        holding = false
    }

    fun release() {
        holding = false
        held.toList().also { held.clear() }.forEach { (context, block) -> next.dispatch(context, block) }
    }
}

internal class TestClock(private var current: Long = 1_000_000L) {
    fun now(): Long = current
    fun advance(millis: Long) {
        current += millis
    }
}

internal class FakePersistence : ReadingTracePersistence {
    val saved = mutableListOf<ReadingTrace>()
    val savedVaultKeys = mutableListOf<String>()
    val corruptPaths = mutableSetOf<String>()

    /**
     * 実体はあるのに読み取りだけ失敗する経路。
     *
     * **実Storeの `None` は不在と読み取り失敗の両方で返る**（gateway が null を返す
     * 経路が2つある）ので、「無い」と区別できないことをテストでも再現する。
     */
    val unreadablePaths = mutableSetOf<String>()

    /** 置き場を列挙できない状態。**痕跡が無いことを意味しない。** */
    var listable = true
    var failSave = false

    /** 書く中身がファイルの上限を超えた。**何度試しても書けない。** */
    var saveTooLarge = false

    /**
     * 本物の Store と同じく、書く前に実物のエンコーダ（検証つき）とファイルの上限を通し、**書いたバイト列を読み直した値を持つ**。
     * 値のせいで保存全体が止まる経路（→ features/desk_memory.md 判断9）と、保存の往復で値が替わって同じ読書の訪問を
     * 差し替えられない経路は、検証しない偽物・元の値を返す偽物では見えない。
     */
    var encodeLikeStore = false

    /** この回数目の保存だけを失敗させる（1始まり）。先行・後続の順序が要る検証用。 */
    var failSaveOnAttempt: Int? = null
    var saveAttempts = 0
        private set

    private val files = mutableMapOf<String, ReadingTrace>()

    fun put(trace: ReadingTrace) {
        files[trace.vaultRelativePath] = trace
    }

    fun stored(path: String): ReadingTrace? = files[path]

    override fun folderStatus(): ReadingTraceFolderStatus = ReadingTraceFolderStatus.Ready

    /**
     * 読込の**最中**に割り込むための口。
     *
     * `appendMemo` の読込は同期I/Oで、**戻る頃には別のノートを開いている**ことがある。
     * その順序をテストで作るには、読込そのものの中で切り替えるのが最も確実である。
     */
    var onLoad: (() -> Unit)? = null

    override fun load(vaultRelativePath: String, vaultKey: String): ReadingTraceReadResult = run {
        onLoad?.invoke()
        loadInternal(vaultRelativePath)
    }

    private fun loadInternal(vaultRelativePath: String): ReadingTraceReadResult = when {
        vaultRelativePath in corruptPaths -> ReadingTraceReadResult.Corrupt("壊れています")
        vaultRelativePath in unreadablePaths -> ReadingTraceReadResult.None
        else -> files[vaultRelativePath]
            ?.let { ReadingTraceReadResult.Valid(it) }
            ?: ReadingTraceReadResult.None
    }

    /** 置き場を列挙した回数。**列挙は全走査なので、読むたびには走らせない**ことを確かめる。 */
    var listKeysCalls = 0
        private set

    /** 置き場を列挙している最中に割り込む口。 */
    var onListKeys: (() -> Unit)? = null

    override fun listKeys(vaultKey: String): ReadingTraceKeyListing {
        listKeysCalls++
        onListKeys?.invoke()
        return if (!listable) {
            ReadingTraceKeyListing.Unavailable("列挙できませんでした")
        } else {
            ReadingTraceKeyListing.Available(files.keys.map { ReadingTraceStore.keyFor(it) }.toSet())
        }
    }

    override fun loadByKey(key: String, vaultKey: String): ReadingTraceReadResult =
        files.keys.firstOrNull { ReadingTraceStore.keyFor(it) == key }
            ?.let { load(it, vaultKey) }
            ?: ReadingTraceReadResult.None

    /** 痕跡のファイルを消せない状態にして、その直前に走る。 */
    var beforeFailedDelete: (() -> Unit)? = null

    override fun deleteByKey(key: String, vaultKey: String): Boolean =
        if (beforeFailedDelete != null) {
            beforeFailedDelete?.invoke()
            false
        } else files.keys.firstOrNull { ReadingTraceStore.keyFor(it) == key }
            ?.let { files.remove(it) != null } ?: false

    /**
     * 保存が**書けた直後**に割り込む口。書き込みは済んだのに結果が呼び出し元へ戻る前、
     * という順序（例: 置いた直後にノートを替えた）を作る。
     */
    var afterSave: (() -> Unit)? = null

    override fun save(trace: ReadingTrace, vaultKey: String): ReadingTraceSaveResult =
        saveInternal(trace, vaultKey).also { afterSave?.invoke() }

    private fun saveInternal(trace: ReadingTrace, vaultKey: String): ReadingTraceSaveResult {
        saveAttempts++
        savedVaultKeys += vaultKey
        if (failSave || failSaveOnAttempt == saveAttempts) {
            return ReadingTraceSaveResult.Failure("書き込めませんでした")
        }
        if (saveTooLarge) return ReadingTraceSaveResult.Failure("上限を超えます", tooLarge = true)
        val stored = if (encodeLikeStore) {
            val bytes = try {
                ReadingTraceJson.encode(trace)
            } catch (error: IllegalArgumentException) {
                return ReadingTraceSaveResult.Failure(error.message ?: "検証で弾かれました")
            }
            if (bytes.size > ReadingTraceLimits.MAX_FILE_BYTES) return ReadingTraceSaveResult.Failure("上限を超えます")
            (ReadingTraceJson.decode(bytes) as? ReadingTraceReadResult.Valid)?.trace ?: error("書いたバイト列を読み直せない")
        } else {
            trace
        }
        saved += stored
        files[trace.vaultRelativePath] = stored
        return ReadingTraceSaveResult.Success
    }
}
