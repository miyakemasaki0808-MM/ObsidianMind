package com.example.newproject

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * ノートの読み込み [load] を行い、失敗したら [onFailure] で出す。
 *
 * **取り消された後の失敗は出さない。** 同期の読み込みは取り消しで止まらず、後から例外で終わることがある。
 * 出すと、その間に開いた別のノートの本文が、読み込み失敗の表示に替わる。
 */
internal suspend fun loadingNote(onFailure: (Exception) -> Unit, load: suspend () -> Unit) {
    try {
        load()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        currentCoroutineContext().ensureActive()
        onFailure(e)
    }
}
