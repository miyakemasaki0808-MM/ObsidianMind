package com.example.newproject.controller

import com.example.newproject.data.MarginMemoDraftFiles
import com.example.newproject.model.MarginMemoDraftStore
import com.example.newproject.model.state.MarginMemoDraft
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 書きかけの置き場に、端末内の控えを添える（→ features/margin_pane.md §6.1）。
 *
 * **画面が読むのは [memory] のまま**で、打つたびに I/O を待たせない。控えは後から追いかけて書く。
 * [scope] は**アプリ寿命で、Main が土台であること**。画面が破棄された後も最後の控えを書き終え、
 * [waiting] などの値は Main からだけ触る。
 */
internal class KeptMarginMemoDrafts(
    private val memory: MarginMemoDraftStore,
    private val files: MarginMemoDraftFiles,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : MarginMemoDraftStore {
    /** 控えがまだ追いついていないノート。 */
    private val waiting = LinkedHashSet<String>()

    /** 控えを戻し終える前に書き換えたノート。**戻した控えで上書きしない。** */
    private val editedBeforeRestore = HashSet<String>()
    private var restoreJob: Job? = null
    private var delayedWrite: Job? = null
    private val writeMutex = Mutex()

    /** 前のプロセスの書きかけを戻す。**起動時に1回だけ呼ぶ。** */
    fun restore() {
        restoreJob = scope.launch {
            val kept = withContext(ioDispatcher) { files.loadAll() }
            kept.forEach { (noteKey, draft) ->
                // 引用の結果を待つ印は今のものを残す。消すと、届いた引用が捨てられる。
                if (noteKey !in editedBeforeRestore) memory.update(noteKey) { now -> draft.copy(quoting = now.quoting) }
            }
        }
    }

    override suspend fun awaitRestored() {
        restoreJob?.join()
    }

    override fun draft(noteKey: String): MarginMemoDraft = memory.draft(noteKey)

    override fun update(noteKey: String, transform: (MarginMemoDraft) -> MarginMemoDraft) {
        val before = memory.draft(noteKey).withoutWait()
        memory.update(noteKey, transform)
        if (memory.draft(noteKey).withoutWait() == before) return
        if (restoreJob?.isActive == true) editedBeforeRestore += noteKey
        waiting += noteKey
        if (delayedWrite?.isActive == true) return
        delayedWrite = scope.launch {
            delay(WRITE_INTERVAL_MILLIS)
            writeWaiting()
        }
    }

    override fun clear() {
        restoreJob?.cancel()
        waiting.clear()
        memory.clear()
        scope.launch { writeMutex.withLock { withContext(ioDispatcher) { files.clear() } } }
    }

    /** 間隔を待たずに控える。背面へ回るときに呼ぶ — この後はいつ終了させられてもおかしくない。 */
    fun keepNow() {
        scope.launch { writeWaiting() }
    }

    /** 待つ側が取り消されても、控えは書き終える。 */
    override suspend fun awaitKept() = scope.launch { writeWaiting() }.join()

    private suspend fun writeWaiting() = writeMutex.withLock {
        while (waiting.isNotEmpty()) {
            val noteKey = waiting.first()
            waiting -= noteKey
            val draft = memory.draft(noteKey)
            withContext(ioDispatcher) { files.save(noteKey, draft) }
        }
    }

    private companion object {
        /** 打っている間に控える間隔。落ちたときに失うのは、長くてもこの間に打った分。 */
        const val WRITE_INTERVAL_MILLIS = 500L
    }
}
