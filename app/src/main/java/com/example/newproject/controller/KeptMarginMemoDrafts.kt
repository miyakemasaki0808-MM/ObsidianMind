package com.example.newproject.controller

import com.example.newproject.data.MarginMemoDraftFiles
import com.example.newproject.domain.withRestored
import com.example.newproject.model.MarginMemoDraftStore
import com.example.newproject.model.state.MarginMemoDraft
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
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
) : MarginMemoDraftStore, MarginMemoDraftFiles.Owner {
    /** 控えがまだ追いついていないノート。控え損ねたノートも残り、次に書くときにやり直す。 */
    private val waiting = LinkedHashSet<String>()
    private var restoreJob: Job? = null
    private var delayedWrite: Job? = null

    /** 前のプロセスの書きかけを戻す。**起動時に1回だけ呼ぶ。** */
    fun restore() {
        restoreJob = scope.launch {
            // **順番を持ったまま合わせる。** 離すと、合わせる前の書きかけが先に控えへ書かれる。
            files.turn.withLock {
                val kept = withContext(ioDispatcher) { files.loadAll() }
                val unkept = files.owner?.handOver().orEmpty()
                files.owner = this@KeptMarginMemoDrafts
                (kept + unkept).forEach { (noteKey, draft) -> memory.update(noteKey) { it.withRestored(draft) } }
                unkept.keys.forEach(::keepLater)
            }
        }
    }

    override fun handOver(): Map<String, MarginMemoDraft> =
        waiting.associateWith(memory::draft).also { waiting.clear() }

    override suspend fun awaitRestored() {
        restoreJob?.join()
    }

    override fun draft(noteKey: String): MarginMemoDraft = memory.draft(noteKey)

    override fun update(noteKey: String, transform: (MarginMemoDraft) -> MarginMemoDraft) {
        val before = memory.draft(noteKey).withoutWait()
        memory.update(noteKey, transform)
        if (memory.draft(noteKey).withoutWait() != before) keepLater(noteKey)
    }

    private fun keepLater(noteKey: String) {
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
        scope.launch { files.turn.withLock { withContext(ioDispatcher) { files.clear() } } }
    }

    /** 間隔を待たずに控える。背面へ回るときに呼ぶ — この後はいつ終了させられてもおかしくない。 */
    fun keepNow() {
        scope.launch { writeWaiting() }
    }

    /** 待つ側が取り消されても、控えは書き終える。 */
    override suspend fun awaitKept(noteKey: String): Boolean = scope.async {
        writeWaiting()
        canWrite() && noteKey !in waiting
    }.await()

    private fun canWrite(): Boolean = files.owner == null || files.owner === this

    private suspend fun writeWaiting() = files.turn.withLock {
        if (!canWrite()) return@withLock
        // 控え損ねたノートは [waiting] へ戻す。**この回では試し直さない** — 書けない間、終わらなくなる。
        val failed = HashSet<String>()
        while (true) {
            val noteKey = waiting.firstOrNull { it !in failed } ?: break
            waiting -= noteKey
            val draft = memory.draft(noteKey)
            if (!withContext(ioDispatcher) { files.save(noteKey, draft) }) {
                failed += noteKey
                waiting += noteKey
            }
        }
    }

    private companion object {
        /** 打っている間に控える間隔。落ちたときに失うのは、長くてもこの間に打った分。 */
        const val WRITE_INTERVAL_MILLIS = 500L
    }
}
