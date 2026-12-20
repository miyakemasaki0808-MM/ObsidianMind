package com.example.newproject

import java.io.IOException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** ノートの読み込みの失敗の出し方。 */
class NoteLoadTest {

    /**
     * 取り消しで止まらない読み込みを使う。出すと、続けて別のノートを開いたときに、正しく開けた本文が失敗の表示に替わる。
     */
    @Test
    fun `取り消した読み込みが後から失敗しても出さず、続く読み込みの失敗は出す`() = runBlocking {
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val failures = mutableListOf<String?>()
        val first = launch(Dispatchers.IO) {
            loadingNote({ failures += it.message }) {
                entered.countDown()
                release.await(10, TimeUnit.SECONDS)
                throw IOException("先のノート")
            }
        }
        assertTrue(entered.await(10, TimeUnit.SECONDS))
        first.cancel()
        release.countDown()
        first.join()
        assertEquals(emptyList<String?>(), failures)

        loadingNote({ failures += it.message }) { throw IOException("次のノート") }
        assertEquals(listOf<String?>("次のノート"), failures)
    }
}
