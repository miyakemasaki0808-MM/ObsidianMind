package com.example.newproject

import com.example.newproject.controller.ReadingPauseReason
import com.example.newproject.controller.ReadingTraceController
import com.example.newproject.controller.MemoDeleteOutcome
import com.example.newproject.controller.MemoSaveOutcome
import com.example.newproject.data.DeviceFolder
import com.example.newproject.data.HeldMemoStore
import com.example.newproject.data.ReadingTraceJson
import com.example.newproject.data.ReadingTraceReadResult
import com.example.newproject.data.ReadingTracePersistence
import com.example.newproject.data.ReadingTraceStore
import com.example.newproject.domain.composeMemoSectionTitle
import com.example.newproject.model.BesideNote
import com.example.newproject.model.ReadingTrace
import com.example.newproject.model.ReadingTraceLimits
import com.example.newproject.model.ReadingVisit
import com.example.newproject.model.MarginMemo
import com.example.newproject.model.MemoFileRead
import com.example.newproject.model.MemoPassage
import com.example.newproject.model.QuoteContext
import com.example.newproject.model.withVisit
import com.example.newproject.model.state.PreviousVisit
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.CoroutineContext

@OptIn(ExperimentalCoroutinesApi::class)
class ReadingTraceControllerTest {

    @Test
    fun `records a visit after reading long enough`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 3, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        val saved = persistence.saved.single()
        assertEquals("ideas/habit.md", saved.vaultRelativePath)
        assertEquals("習慣について", saved.noteTitle)
        assertEquals("doc-1", saved.documentId)
        val visit = saved.visits.single()
        assertEquals("導入", visit.deepestSectionTitle)
        assertEquals(40, visit.progressPercent)
    }

    /**
     * 生の見出しをそのまま記録すると、上限を超えた見出しは保存の検証で弾かれ、そのノートの訪問は二度と書けない。
     * **実物のエンコーダに通して**確かめる（このテストの保存先は検証をしない）。
     */
    @Test
    fun `records a visit whose deepest heading is over the limit`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)
        val longTitle = "\u0007長い見出し" + "あ".repeat(ReadingTraceLimits.MAX_SECTION_TITLE_BYTES / 3)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 3, blockFraction = 1f, totalBlocks = 10, sectionTitle = longTitle)
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        val saved = persistence.saved.single()
        ReadingTraceJson.encode(saved)
        assertEquals(composeMemoSectionTitle(longTitle), saved.visits.single().deepestSectionTitle)
    }

    // 一瞬引いてすぐ次のノートへ送った分を訪問に数えると痕跡が濁る。
    @Test
    fun `does not record a glance`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 0, blockFraction = 1f, totalBlocks = 10, sectionTitle = null)
        clock.advance(9_999L)
        controller.flush()
        advanceUntilIdle()

        assertTrue(persistence.saved.isEmpty())
    }

    // 1画面に収まる短いノートもスクロールなしで記録される（時間だけを条件にしている）。
    @Test
    fun `short note without scrolling is still recorded`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("short.md", "短いノート", null)
        controller.onReadingProgress(blockIndex = 0, blockFraction = 1f, totalBlocks = 1, sectionTitle = null)
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertEquals(100, persistence.saved.single().visits.single().progressPercent)
    }

    @Test
    fun `keeps the deepest point when scrolling back up`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 8, blockFraction = 1f, totalBlocks = 10, sectionTitle = "まとめ")
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        val visit = persistence.saved.single().visits.single()
        assertEquals("まとめ", visit.deepestSectionTitle)
        assertEquals(90, visit.progressPercent)
    }

    @Test
    fun `reading to the end reports full progress`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 9, blockFraction = 1f, totalBlocks = 10, sectionTitle = "まとめ")
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertEquals(100, persistence.saved.single().visits.single().progressPercent)
    }

    // 長大な段落・コードブロックは1ブロックとして描画される。冒頭しか見ていないのに
    // 「最後まで読んでいます」と断定してしまうのを防ぐ（機能の中心データが誤るため）。
    @Test
    fun `a single huge block seen only at the top is not complete`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("long.md", "長大な1ブロック", null)
        controller.onReadingProgress(blockIndex = 0, blockFraction = 0.1f, totalBlocks = 1, sectionTitle = null)
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertEquals(10, persistence.saved.single().visits.single().progressPercent)
    }

    // 100% は最終ブロックの末端が画面へ入った時だけ。末尾が少しでも残っていれば届かない。
    @Test
    fun `partially visible last block does not reach one hundred`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 9, blockFraction = 0.5f, totalBlocks = 10, sectionTitle = "まとめ")
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertEquals(95, persistence.saved.single().visits.single().progressPercent)
    }

    // 同じブロックに留まったまま読み進めた（長大ブロックのスクロール）分も最深に反映する。
    @Test
    fun `scrolling within the same block deepens the progress`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("long.md", "長大な1ブロック", null)
        controller.onReadingProgress(blockIndex = 0, blockFraction = 0.2f, totalBlocks = 1, sectionTitle = null)
        controller.onReadingProgress(blockIndex = 0, blockFraction = 0.8f, totalBlocks = 1, sectionTitle = null)
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertEquals(80, persistence.saved.single().visits.single().progressPercent)
    }

    // 巻き戻しは可視割合でも最深を下げない。
    @Test
    fun `scrolling back within the same block keeps the deepest fraction`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("long.md", "長大な1ブロック", null)
        controller.onReadingProgress(blockIndex = 0, blockFraction = 0.9f, totalBlocks = 1, sectionTitle = null)
        controller.onReadingProgress(blockIndex = 0, blockFraction = 0.2f, totalBlocks = 1, sectionTitle = null)
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertEquals(90, persistence.saved.single().visits.single().progressPercent)
    }

    // 見出しのないノートは sectionForBlockIndex が null を返すので、到達率だけが残る。
    @Test
    fun `note without headings records null section`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("plain.md", "見出しなし", null)
        controller.onReadingProgress(blockIndex = 2, blockFraction = 1f, totalBlocks = 4, sectionTitle = null)
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        val visit = persistence.saved.single().visits.single()
        assertNull(visit.deepestSectionTitle)
        assertEquals(75, visit.progressPercent)
    }

    @Test
    fun `visits accumulate across readings`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        repeat(3) {
            controller.onNoteOpened("ideas/habit.md", "習慣について", null)
            controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
            clock.advance(10_000L)
            controller.flush()
            advanceUntilIdle()
        }

        assertEquals(3, persistence.stored("ideas/habit.md")!!.visits.size)
    }

    @Test
    fun `visits are capped and the oldest is dropped`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        repeat(ReadingTraceLimits.MAX_VISITS + 3) {
            controller.onNoteOpened("ideas/habit.md", "習慣について", null)
            controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
            clock.advance(10_000L)
            controller.flush()
            advanceUntilIdle()
        }

        val visits = persistence.stored("ideas/habit.md")!!.visits
        assertEquals(ReadingTraceLimits.MAX_VISITS, visits.size)
        // 昇順に積まれ、古い方から捨てられている
        assertEquals(visits.sortedBy { it.atEpochMillis }, visits)
    }

    // ノート切替とアプリ背面化で flush が二重に走っても訪問は増えない。
    @Test
    fun `flushing twice records only one visit`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(10_000L)
        controller.flush()
        controller.flush()
        advanceUntilIdle()

        assertEquals(1, persistence.saved.size)
    }

    // ── 背面化・復帰（pause / resume）──────────────────────────────────────────

    // 背面のままプロセスが終了しても読書が失われないよう、背面化の時点で書き出す。
    @Test
    fun `pause records the visit without ending the session`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(10_000L)
        controller.pause(ReadingPauseReason.AppBackground)
        advanceUntilIdle()

        assertEquals(1, persistence.stored("ideas/habit.md")!!.visits.size)
    }

    // ホームボタンを押すたび「これまで◯回開いています」が増えてはいけない。
    // 復帰後に読み進めた分は、訪問を増やさず同じ1件を更新する。
    @Test
    fun `reading after resume updates the same visit instead of adding one`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(10_000L)
        controller.pause(ReadingPauseReason.AppBackground)
        advanceUntilIdle()

        controller.resume(ReadingPauseReason.AppBackground)
        controller.onReadingProgress(blockIndex = 8, blockFraction = 1f, totalBlocks = 10, sectionTitle = "まとめ")
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        val stored = persistence.stored("ideas/habit.md")!!
        assertEquals(1, stored.visits.size)
        // 累計も増えない。保持件数だけ見ていると 30 件で頭打ちになって
        // この誤りが隠れるので、累計そのものを確かめる。
        assertEquals(1, stored.totalVisitCount)
        // 復帰後に読み進めた最深が残っていること
        assertEquals(90, stored.visits.single().progressPercent)
        assertEquals("まとめ", stored.visits.single().deepestSectionTitle)
    }

    /**
     * **冊子を眺めた時間は読書時間に入らない。**
     *
     * 冊子はルート遷移なので Activity は `onStop` しない。冊子側で明示的に止めないと、
     * 眺めていた時間が直前のノートの読書時間として積まれ、**訪問条件を満たさないはずの
     * 短い閲覧が訪問になる**（→ features/booklet_mode.md 判断3）。
     */
    @Test
    fun `冊子を眺めた時間は読書時間へ積まれない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(5_000L)

        // 冊子へ入る → 20秒眺める → 冊子を出る
        controller.pause(ReadingPauseReason.Booklet)
        advanceUntilIdle()
        clock.advance(20_000L)
        controller.resume(ReadingPauseReason.Booklet)

        controller.flush()
        advanceUntilIdle()

        assertNull("5秒しか読んでいないのに訪問が記録された", persistence.stored("ideas/habit.md"))
    }

    /**
     * **冊子を開いたまま背面へ回って戻っても、計測は再開しない。**
     *
     * `onStart()` はどのルートが前面かを知らないので、真偽1つで停止を持つと
     * 背面復帰が冊子の停止理由まで解いてしまう。停止理由を数える形にした理由がこれ。
     */
    @Test
    fun `冊子表示中に背面復帰しても読書時間は再開しない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(5_000L)

        controller.pause(ReadingPauseReason.Booklet)
        advanceUntilIdle()
        // 冊子のままホームへ出て、戻る。
        controller.pause(ReadingPauseReason.AppBackground)
        advanceUntilIdle()
        controller.resume(ReadingPauseReason.AppBackground)

        clock.advance(20_000L)
        controller.flush()
        advanceUntilIdle()

        assertNull("冊子を見ている間の20秒が読書時間へ入った", persistence.stored("ideas/habit.md"))
    }

    /**
     * **停止中に始まったセッションは、その時点から計測しない。**
     *
     * 遅いSAFで「これを読む」を押し、本文が出る前にホームへ出ると、
     * **セッションは背面で作られる**。作った時刻から数えると、本文が一度も前景に
     * 出ていないノートが訪問条件を満たす。
     */
    @Test
    fun `背面で始まったセッションは背面時間を計測しない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.pause(ReadingPauseReason.AppBackground)
        advanceUntilIdle()
        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")

        clock.advance(20_000L)
        controller.resume(ReadingPauseReason.AppBackground)
        clock.advance(5_000L)
        controller.flush()
        advanceUntilIdle()

        assertNull("背面の20秒が読書時間へ入った", persistence.stored("ideas/habit.md"))
    }

    /** 復帰してから読み進めれば、**復帰後の時間だけ**で条件を満たす。 */
    @Test
    fun `復帰後に読んだ時間だけで訪問になる`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.pause(ReadingPauseReason.AppBackground)
        advanceUntilIdle()
        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")

        clock.advance(20_000L)
        controller.resume(ReadingPauseReason.AppBackground)
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertEquals(1, persistence.stored("ideas/habit.md")!!.visits.size)
    }

    /** 冊子が前面のまま読込が終わった場合も同じ。 */
    @Test
    fun `冊子表示中に始まったセッションも冊子の時間を計測しない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.pause(ReadingPauseReason.Booklet)
        advanceUntilIdle()
        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")

        clock.advance(20_000L)
        controller.resume(ReadingPauseReason.Booklet)
        clock.advance(5_000L)
        controller.flush()
        advanceUntilIdle()

        assertNull("冊子を見ている間の20秒が読書時間へ入った", persistence.stored("ideas/habit.md"))
    }

    /** 背面のまま冊子を閉じても、背面の時間は積まない。 */
    @Test
    fun `背面のまま冊子を閉じても背面時間は積まない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(5_000L)

        controller.pause(ReadingPauseReason.Booklet)
        advanceUntilIdle()
        controller.pause(ReadingPauseReason.AppBackground)
        advanceUntilIdle()
        // 背面にいる間に冊子ルートが破棄される（effect の onDispose）。
        controller.resume(ReadingPauseReason.Booklet)

        clock.advance(20_000L)
        controller.resume(ReadingPauseReason.AppBackground)
        controller.flush()
        advanceUntilIdle()

        assertNull("背面の20秒が読書時間へ入った", persistence.stored("ideas/habit.md"))
    }

    /** 冊子から戻って読み進めれば、**冊子の20秒を除いた合計**で条件を満たす。 */
    @Test
    fun `冊子から戻って読み進めれば冊子の時間を除いた合計で訪問になる`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(5_000L)
        controller.pause(ReadingPauseReason.Booklet)
        advanceUntilIdle()
        clock.advance(20_000L)
        controller.resume(ReadingPauseReason.Booklet)

        clock.advance(5_000L)
        controller.flush()
        advanceUntilIdle()

        val stored = persistence.stored("ideas/habit.md")!!
        assertEquals(1, stored.visits.size)
    }

    // ── 保存の寿命と失敗の扱い ──────────────────────────────────────────────

    // 消費済みの印（dirty=false / recordedVisit）は保存の起動前に立てている。
    // 書けなかったのに戻さないと、そのセッションの訪問は恒久的に失われる。
    //
    // 背面化のあと **resume を挟まずに** 離脱するのが要点。resume() は無条件に
    // dirty を立てるので、それを挟むと巻き戻しを経由しなくても通ってしまう。
    @Test
    fun `保存に失敗したら次の契機で書き直される`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = null)
        clock.advance(10_000L)
        persistence.failSave = true
        controller.pause(ReadingPauseReason.AppBackground)
        advanceUntilIdle()
        assertTrue(persistence.saved.isEmpty())

        // 背面のまま離脱する（＝次の契機）。dirty が戻っていなければ二度と書かれない。
        persistence.failSave = false
        controller.flush()
        advanceUntilIdle()

        assertEquals(1, persistence.saved.size)
        assertEquals(1, persistence.stored("ideas/habit.md")!!.totalVisitCount)
    }

    // 成功した保存のあとに失敗した保存が続いても、読み進めた分が失われない。
    // 巻き戻しが「自分が書いた訪問がまだ最新のときだけ」に効くことの確認でもある。
    @Test
    fun `後続の保存が失敗しても読み進めた分は次の契機で書かれる`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = null)
        clock.advance(10_000L)
        controller.pause(ReadingPauseReason.AppBackground)
        advanceUntilIdle()
        assertEquals(20, persistence.stored("ideas/habit.md")!!.visits.single().progressPercent)

        // 復帰して読み進めるが、その保存は失敗する
        persistence.failSave = true
        controller.resume(ReadingPauseReason.AppBackground)
        controller.onReadingProgress(blockIndex = 8, blockFraction = 1f, totalBlocks = 10, sectionTitle = null)
        clock.advance(1_000L)
        controller.pause(ReadingPauseReason.AppBackground)
        advanceUntilIdle()

        // さらに次の契機で書き直される。訪問は増えず、最深だけが進む。
        persistence.failSave = false
        controller.flush()
        advanceUntilIdle()

        val stored = persistence.stored("ideas/habit.md")!!
        assertEquals(1, stored.visits.size)
        assertEquals(1, stored.totalVisitCount)
        assertEquals(90, stored.visits.single().progressPercent)
    }

    // 保存2件が同時に飛んでいるとき、先に失敗した方の巻き戻しが後発の訪問を潰さない。
    //
    // 巻き戻しは「自分が書こうとした訪問がまだ最新のときだけ」に限っている。
    // その照合が無いと、先発の失敗が recordedVisit を古い値へ戻してしまい、
    // 次の離脱で同じ閲覧が2件目の訪問として積まれる（1回の閲覧＝1訪問が崩れる）。
    @Test
    fun `先行した保存の失敗が後発の訪問を巻き戻さない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)
        persistence.failSaveOnAttempt = 1

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = null)
        clock.advance(10_000L)
        // 1件目の保存を起動したまま（advanceUntilIdle を挟まない）読み進めて2件目を起動する
        controller.pause(ReadingPauseReason.AppBackground)
        controller.resume(ReadingPauseReason.AppBackground)
        controller.onReadingProgress(blockIndex = 8, blockFraction = 1f, totalBlocks = 10, sectionTitle = null)
        clock.advance(1_000L)
        controller.pause(ReadingPauseReason.AppBackground)
        advanceUntilIdle()

        // 2件目は成功しているので、離脱時に書き直すものは無い
        controller.flush()
        advanceUntilIdle()

        val stored = persistence.stored("ideas/habit.md")!!
        assertEquals(1, stored.visits.size)
        assertEquals(1, stored.totalVisitCount)
        assertEquals(90, stored.visits.single().progressPercent)
    }

    // ── 累計回数（保持件数と分離）────────────────────────────────────────────

    // 保持は30件で頭打ちになるが、累計は積み上がる。
    @Test
    fun `訪問の保持上限を超えても累計は増える`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val cap = ReadingTraceLimits.MAX_VISITS
        persistence.put(
            ReadingTrace(
                vaultRelativePath = "ideas/habit.md",
                noteTitle = "習慣について",
                documentId = null,
                visits = List(cap) { ReadingVisit(it.toLong(), null, 10) },
                totalVisitCount = cap
            )
        )
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 5, blockFraction = 1f, totalBlocks = 10, sectionTitle = null)
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        val stored = persistence.stored("ideas/habit.md")!!
        assertEquals(cap, stored.visits.size)
        assertEquals(cap + 1, stored.totalVisitCount)
    }

    // 背面にいた時間を10秒判定へ混ぜない（実際には短時間しか読んでいない）。
    @Test
    fun `time spent in the background does not count towards the threshold`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(5_000L)
        controller.pause(ReadingPauseReason.AppBackground)
        clock.advance(600_000L) // 10分放置
        controller.resume(ReadingPauseReason.AppBackground)
        clock.advance(3_000L)
        controller.flush()
        advanceUntilIdle()

        assertTrue(persistence.saved.isEmpty())
    }

    // 背面をまたいでも能動読書時間は積算される（5秒＋6秒で条件を満たす）。
    @Test
    fun `active reading time accumulates across a background trip`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(5_000L)
        controller.pause(ReadingPauseReason.AppBackground)
        clock.advance(600_000L)
        controller.resume(ReadingPauseReason.AppBackground)
        clock.advance(6_000L)
        controller.flush()
        advanceUntilIdle()

        assertEquals(1, persistence.stored("ideas/habit.md")!!.visits.size)
    }

    // 何も変わっていなければ書き込まない（クラウドVaultでの無駄な同期を出さない）。
    @Test
    fun `pausing again without any change does not write`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(10_000L)
        controller.pause(ReadingPauseReason.AppBackground)
        advanceUntilIdle()
        val afterFirstPause = persistence.saveAttempts

        controller.pause(ReadingPauseReason.AppBackground)
        advanceUntilIdle()

        assertEquals(afterFirstPause, persistence.saveAttempts)
    }

    // 別端末が後から追記していれば末尾が自分の訪問ではない。その場合は差し替えず追記する。
    @Test
    fun `a visit appended by another device is not overwritten`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(10_000L)
        controller.pause(ReadingPauseReason.AppBackground)
        advanceUntilIdle()

        // 同期で別端末の訪問が末尾に足された
        val synced = persistence.stored("ideas/habit.md")!!
        persistence.put(synced.withVisit(ReadingVisit(9_999_999L, "別端末", 50)))

        controller.resume(ReadingPauseReason.AppBackground)
        controller.onReadingProgress(blockIndex = 8, blockFraction = 1f, totalBlocks = 10, sectionTitle = "まとめ")
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        val stored = persistence.stored("ideas/habit.md")!!
        assertEquals(3, stored.visits.size)
        assertEquals("別端末", stored.visits[1].deepestSectionTitle)
    }

    @Test
    fun `resume without a session does nothing`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.resume(ReadingPauseReason.AppBackground)
        controller.pause(ReadingPauseReason.AppBackground)
        advanceUntilIdle()

        assertTrue(persistence.saved.isEmpty())
    }

    // 保存先は書き込み時点の vaultUri から解決されるため、切替前に捨てないと
    // 旧Vaultのノートの痕跡が新Vaultへ書き込まれる。
    @Test
    fun `discard drops the session without recording`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(10_000L)
        controller.discard()
        controller.flush()
        advanceUntilIdle()

        assertTrue(persistence.saved.isEmpty())
    }

    // 保存は非同期に走るため、書込時点の現在Vaultから保存先を解決すると、切替後の
    // 新Vaultへ旧ノートの痕跡が書き込まれ得る。要求は常に「開いた時点のVault」へ向かう。
    @Test
    fun `a save requested before a vault switch still targets the old vault`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val vault = FakeVault(VAULT_A)
        val controller = controller(persistence, clock, vault = vault)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(10_000L)
        controller.flush()
        // 保存コルーチンが走る前にVaultが切り替わる
        vault.key = VAULT_B
        advanceUntilIdle()

        assertEquals(listOf(VAULT_A), persistence.savedVaultKeys)
    }

    // 切替後に開いたノートは、新しいVaultへ向けて記録される。
    @Test
    fun `a note opened after the switch targets the new vault`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val vault = FakeVault(VAULT_A)
        val controller = controller(persistence, clock, vault = vault)

        vault.key = VAULT_B
        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertEquals(listOf(VAULT_B), persistence.savedVaultKeys)
    }

    // Vault未選択なら保存先が無いので、そもそも追跡しない。
    @Test
    fun `no vault means no tracking`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock, vault = FakeVault(null))

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertTrue(persistence.saved.isEmpty())
    }

    // 相対パスが最後まで分からなかったノート（さがすで _AI補記 配下を開いた等）は追跡しない。
    @Test
    fun `unresolved relative path is not tracked`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened(null, "パス不明", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertTrue(persistence.saved.isEmpty())
    }

    @Test
    fun `blank relative path is treated as unresolved`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("", "パス不明", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertTrue(persistence.saved.isEmpty())
    }

    // さがす・関連から開いた場合、相対パスは表示後にしか分からない。パス未確定でも
    // セッションを作って進捗を溜め、後から結び付けられること。
    @Test
    fun `path bound after display still records the visit`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        val session = controller.onNoteOpened(null, "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 4, blockFraction = 1f, totalBlocks = 10, sectionTitle = "本題")
        controller.bindPath(session, "ideas/habit.md")
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        val saved = persistence.saved.single()
        assertEquals("ideas/habit.md", saved.vaultRelativePath)
        // 結び付ける前に届いた進捗も残っていること
        assertEquals("本題", saved.visits.single().deepestSectionTitle)
        assertEquals(50, saved.visits.single().progressPercent)
    }

    @Test
    fun `bind does not overwrite an already known path`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        val session = controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        controller.bindPath(session, "other/note.md")
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertEquals("ideas/habit.md", persistence.saved.single().vaultRelativePath)
    }

    // パス未確定のノートを続けて開いた時、前のノートの遅れた解決結果が次のセッションへ
    // 吸い込まれないこと（吸い込まれると別ノートのパスで訪問を記録してしまう）。
    @Test
    fun `late bind for a previous session is ignored`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        val first = controller.onNoteOpened(null, "A", null)
        controller.onNoteOpened(null, "B", null)
        // Aの解決結果が遅れて届く
        controller.bindPath(first, "a.md")
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 2, sectionTitle = null)
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        // Bはパス未確定のままなので記録されない（a.md で記録されてはならない）
        assertTrue(persistence.saved.isEmpty())
    }

    @Test
    fun `bind is ignored when no session is active`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.bindPath(1L, "ideas/habit.md")
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertTrue(persistence.saved.isEmpty())
    }

    // 本文がまだ描画されていない（進捗報告が来ていない）表示は読んだと見なさない。
    @Test
    fun `no progress report means no visit`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        clock.advance(60_000L)
        controller.flush()
        advanceUntilIdle()

        assertTrue(persistence.saved.isEmpty())
    }

    @Test
    fun `switching notes records each separately`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("a.md", "A", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 2, sectionTitle = null)
        clock.advance(10_000L)
        controller.flush()

        controller.onNoteOpened("b.md", "B", null)
        controller.onReadingProgress(blockIndex = 0, blockFraction = 1f, totalBlocks = 2, sectionTitle = null)
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertEquals(1, persistence.stored("a.md")!!.visits.size)
        assertEquals(1, persistence.stored("b.md")!!.visits.size)
    }

    /** 壊れて見えるファイルにも、利用者が書いたメモが入っている。訪問の保存で作り直すと、直せたはずのメモまで消える。 */
    @Test
    fun `壊れた痕跡を訪問の保存で作り直さない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        persistence.put(storedTrace(count = 1))
        persistence.corruptPaths += "ideas/habit.md"
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertTrue(persistence.saved.isEmpty())
    }

    // 改名や別端末での再バインドに追従して、タイトルと documentId を最新へ寄せ直す。
    @Test
    fun `existing trace has title and document id refreshed`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        persistence.put(
            ReadingTrace(
                vaultRelativePath = "ideas/habit.md",
                noteTitle = "古いタイトル",
                documentId = "old-doc",
                visits = listOf(ReadingVisit(1L, "導入", 10))
            )
        )
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "新しいタイトル", "new-doc")
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        val stored = persistence.stored("ideas/habit.md")!!
        assertEquals("新しいタイトル", stored.noteTitle)
        assertEquals("new-doc", stored.documentId)
        assertEquals(2, stored.visits.size)
    }

    @Test
    fun `save failure does not crash`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence().apply { failSave = true }
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", null)
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertEquals(1, persistence.saveAttempts)
    }

    // ── 余白メモの保存 ──────────────────────────────────────────────────────
    //
    // メモの真実は**永続ファイルと預かり**の2箇所に分かれて存在しうる。
    // どれか1つを真実と見なすと、独立に並ぶ要素が静かに消える
    // （→ features/reflect_margin_memo.md §7）。

    @Test
    fun `痕跡があればメモは離脱を待たずに書かれる`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        persistence.put(storedTrace(count = 1))
        val controller = controller(persistence, clock)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")

        val outcome = controller.appendMemo("ideas/habit.md", memoOf("ここが引っかかる", at = 5_000L))
        advanceUntilIdle()

        assertEquals(MemoSaveOutcome.Saved, outcome)
        assertEquals(
            listOf("ここが引っかかる"),
            persistence.stored("ideas/habit.md")?.memos?.map { it.text }
        )
    }

    /**
     * **痕跡ファイルがまだ無い初読でも失わない。**
     *
     * 訪問は離脱・背面化でしか書かれず、検証は訪問が1件以上あることを要求する。
     * **保存の可否を「生成物があるか」に結び付けない**のがこの機能の契約なので、
     * ここは純粋に「置き場所がまだ無い」だけを表す（→ 判断3）。
     */
    @Test
    fun `痕跡が未作成でもメモは離脱時に書かれる`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")

        val outcome = controller.appendMemo("ideas/habit.md", memoOf("初読のメモ", at = 5_000L))
        advanceUntilIdle()
        assertEquals(MemoSaveOutcome.Held, outcome)
        assertNull(persistence.stored("ideas/habit.md"))

        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        val stored = persistence.stored("ideas/habit.md")!!
        assertEquals(listOf("初読のメモ"), stored.memos.map { it.text })
        assertEquals(1, stored.visits.size)
    }

    /**
     * **門番の例外。** 10秒・1ブロックは「一瞬引いてすぐ送った表示」を弾く条件だが、
     * メモを置いたならスクロールより強い関与である。通さないと、条件未達で離れた
     * 瞬間に預かったメモが消える。
     */
    @Test
    fun `メモを置いてすぐ離れても保存される`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")

        controller.appendMemo("ideas/habit.md", memoOf("すぐ離れる", at = 1_000L))
        advanceUntilIdle()
        clock.advance(500L)
        controller.flush()
        advanceUntilIdle()

        assertEquals(
            listOf("すぐ離れる"),
            persistence.stored("ideas/habit.md")?.memos?.map { it.text }
        )
    }

    @Test
    fun `メモが無ければ短い滞在は記録しない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = null)

        clock.advance(500L)
        controller.flush()
        advanceUntilIdle()

        assertTrue(persistence.saved.isEmpty())
    }

    /** **上限で置けないときは、古いものから捨てずに断る。** */
    @Test
    fun `上限に達したら置けないと返す`() = runTest {
        val persistence = FakePersistence()
        persistence.put(
            storedTrace(count = 1).copy(
                memos = (1..ReadingTraceLimits.MAX_MEMOS).map { memoOf("既存$it", at = it * 10L) }
            )
        )
        val controller = controller(persistence, TestClock())
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")

        val outcome = controller.appendMemo("ideas/habit.md", memoOf("あふれる1件", at = 99_000L))
        advanceUntilIdle()

        assertEquals(MemoSaveOutcome.Full, outcome)
        assertEquals(
            "古いメモを捨てた",
            ReadingTraceLimits.MAX_MEMOS,
            persistence.stored("ideas/habit.md")?.memos?.size
        )
        assertTrue(
            "断ったのに書き込んだ",
            persistence.stored("ideas/habit.md")?.memos?.none { it.text == "あふれる1件" } == true
        )
    }

    @Test
    fun `セッションが無ければメモは失われたと返す`() = runTest {
        val persistence = FakePersistence()
        val controller = controller(persistence, TestClock())

        val outcome = controller.appendMemo("ideas/habit.md", memoOf("行き先の無いメモ", at = 1_000L))
        advanceUntilIdle()

        assertEquals(MemoSaveOutcome.Lost, outcome)
        assertTrue(persistence.saved.isEmpty())
    }

    /** 読込中にノートが変わったら、前のノートのメモを新しいノートへ預けない。 */
    @Test
    fun `読込中にノートが変わったらメモを新しいノートへ預けない`() = runTest {
        val persistence = FakePersistence()
        val controller = controller(persistence, TestClock())
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        persistence.onLoad = {
            persistence.onLoad = null
            controller.onNoteOpened("journal/2026.md", "2026年", "doc-2")
        }

        val outcome = controller.appendMemo("ideas/habit.md", memoOf("前のノートのメモ", at = 1_000L))
        advanceUntilIdle()
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = null)
        controller.flush()
        advanceUntilIdle()

        assertEquals(MemoSaveOutcome.Lost, outcome)
        assertTrue(
            "別ノートの痕跡へ混ぜた",
            persistence.saved.none { it.memos.any { memo -> memo.text == "前のノートのメモ" } }
        )
    }

    /**
     * 端末にもファイルにも書けないのに受け取ると、入力欄が空になり、アプリが終わった時点でメモが消える。
     * 受け取らないなら一覧にも後の書き込みにも載せない — 入力欄に残った文字を置き直したとき2件になる。
     */
    @Test
    fun `控えられないメモは受け取らず、どこにも残さない`() = runTest {
        for (firstReading in listOf(true, false)) {
            val clock = TestClock()
            val persistence = FakePersistence()
            if (!firstReading) persistence.put(storedTrace(count = 1))
            val controller = controller(persistence, clock, heldStore = HeldMemoStore(unwritableDeviceFolder()))
            controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
            controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")

            persistence.failSave = true
            val outcome = controller.appendMemo("ideas/habit.md", memoOf("控えられないメモ", at = 1_000L))
            assertEquals("初読=$firstReading", MemoSaveOutcome.Lost, outcome)
            assertTrue(controller.loadMemos("ideas/habit.md").memos.isEmpty())

            persistence.failSave = false
            clock.advance(10_000L)
            controller.flush()
            advanceUntilIdle()
            assertTrue("前提: 訪問は書けた", persistence.stored("ideas/habit.md") != null)
            assertTrue(persistence.stored("ideas/habit.md")?.memos.orEmpty().isEmpty())
        }
    }

    /** 大きさの上限は、待っても直らない。預かると「離れるときに置きます」のまま、二度とファイルに載らない。 */
    @Test
    fun `ファイルに入りきらないメモは預からず、いっぱいだと返す`() = runTest {
        val persistence = FakePersistence().apply { saveTooLarge = true }
        persistence.put(storedTrace(count = 1))
        val controller = controller(persistence, TestClock())
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")

        assertEquals(MemoSaveOutcome.Full, controller.appendMemo("ideas/habit.md", memoOf("入りきらないメモ", at = 1_000L)))

        assertTrue(controller.loadMemos("ideas/habit.md").memos.isEmpty())
    }

    // ── ファイルと預かりの合流（§7 の契約）────────────────────────────────

    /**
     * **契約2・3。** Aの保存が失敗して預かったまま、Bを置いて保存にも失敗する。
     * 預かりを丸ごと置換する実装だと、ここでAが消える。
     */
    @Test
    fun `連続して失敗したメモは回復後に両方とも残る`() = runTest {
        val persistence = FakePersistence()
        persistence.put(storedTrace(count = 1))
        val controller = controller(persistence, TestClock())
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")

        persistence.failSave = true
        controller.appendMemo("ideas/habit.md", memoOf("A", at = 1_000L))
        advanceUntilIdle()
        controller.appendMemo("ideas/habit.md", memoOf("B", at = 2_000L))
        advanceUntilIdle()

        persistence.failSave = false
        controller.appendMemo("ideas/habit.md", memoOf("C", at = 3_000L))
        advanceUntilIdle()

        assertEquals(
            listOf("A", "B", "C"),
            persistence.stored("ideas/habit.md")?.memos?.map { it.text }
        )
    }

    /**
     * **契約3。** 訪問だけの保存が成功しても、預かりのメモは書けていない。
     * ノート単位で預かりを丸ごと忘れると、ここでメモが消える。
     */
    @Test
    fun `離れるときの保存が成功したら、預かっていたメモも載る`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        persistence.put(storedTrace(count = 1))
        val controller = controller(persistence, clock)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")

        persistence.failSave = true
        controller.appendMemo("ideas/habit.md", memoOf("預かるメモ", at = 1_000L))
        advanceUntilIdle()

        // 訪問の保存だけが成功する契機を作る
        persistence.failSave = false
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertEquals(
            listOf("預かるメモ"),
            persistence.stored("ideas/habit.md")?.memos?.map { it.text }
        )
    }

    /**
     * **契約4・5。** 保存に失敗して預かった後に削除されたメモを、
     * 遅れて走る書き込みが**復活させない**こと。
     */
    @Test
    fun `削除したメモは遅れて走る預かりの書き直しで復活しない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        persistence.put(storedTrace(count = 1))
        val controller = controller(persistence, clock)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")

        persistence.failSave = true
        controller.appendMemo("ideas/habit.md", memoOf("消すメモ", at = 1_000L))
        advanceUntilIdle()

        persistence.failSave = false
        val deleted = controller.deleteMemo("ideas/habit.md", memoOf("消すメモ", at = 1_000L))
        advanceUntilIdle()
        assertEquals(MemoDeleteOutcome.Deleted, deleted)

        // 次の書き込み契機で預かりの書き直しが走る
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = null)
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertTrue(
            "消したメモが復活した",
            persistence.stored("ideas/habit.md")?.memos.orEmpty().none { it.text == "消すメモ" }
        )
    }

    /** 読み出しも3箇所を合流する。ファイルだけ見せると、預かり中のメモが画面から消える。 */
    @Test
    fun `読み出しは預かり中のメモも含める`() = runTest {
        val persistence = FakePersistence()
        persistence.put(storedTrace(count = 1).copy(memos = listOf(memoOf("保存済み", at = 1_000L))))
        val controller = controller(persistence, TestClock())
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")

        persistence.failSave = true
        controller.appendMemo("ideas/habit.md", memoOf("まだ書けていない", at = 2_000L))
        advanceUntilIdle()

        val memos = controller.loadMemos("ideas/habit.md").memos
        advanceUntilIdle()

        assertEquals(listOf("保存済み", "まだ書けていない"), memos.map { it.text })
    }

    // ── 読み込みの確かさ（→ features/margin_pane.md §6.3）────────────────────────

    @Test
    fun `ファイルを読めたら読めたと返す`() = runTest {
        val persistence = FakePersistence()
        persistence.put(storedTrace(count = 1).copy(memos = listOf(memoOf("保存済み", at = 1_000L))))
        val controller = controller(persistence, TestClock())

        val load = controller.loadMemos("ideas/habit.md", confirmAbsence = true)

        assertEquals(MemoFileRead.Read, load.fileRead)
        assertEquals(listOf("保存済み"), load.memos.map { it.text })
    }

    /** 置き場を列挙して無いと確かめたときだけ「無い」と言う。預かり中のメモは一覧に残す。 */
    @Test
    fun `列挙で無いと確かめたら不在を返し、預かりは一覧に残す`() = runTest {
        val persistence = FakePersistence()
        val controller = controller(persistence, TestClock())
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.appendMemo("ideas/habit.md", memoOf("預けたメモ", at = 2_000L))
        advanceUntilIdle()

        val load = controller.loadMemos("ideas/habit.md", confirmAbsence = true)

        assertEquals(MemoFileRead.ConfirmedAbsent, load.fileRead)
        assertEquals(listOf("預けたメモ"), load.memos.map { it.text })
    }

    /**
     * **読めなかったことを無いことに畳まない**（→ lessons L47）。実体があるのに読み取りだけ失敗した・
     * 置き場を列挙できない・壊れている、のどれも「確かめられない」。
     */
    @Test
    fun `読めないときは確かめられないと返す`() = runTest {
        val persistence = FakePersistence()
        persistence.put(storedTrace(count = 1))
        persistence.put(storedTrace(count = 1, path = "ideas/broken.md"))
        persistence.unreadablePaths += "ideas/habit.md"
        persistence.corruptPaths += "ideas/broken.md"
        val controller = controller(persistence, TestClock())

        assertEquals(
            "読み取りの失敗を不在と読んだ",
            MemoFileRead.Unconfirmed,
            controller.loadMemos("ideas/habit.md", confirmAbsence = true).fileRead
        )
        assertEquals(
            "壊れた痕跡を不在と読んだ",
            MemoFileRead.Unconfirmed,
            controller.loadMemos("ideas/broken.md", confirmAbsence = true).fileRead
        )

        persistence.listable = false
        assertEquals(
            "列挙できないのに不在と言った",
            MemoFileRead.Unconfirmed,
            controller.loadMemos("ideas/absent.md", confirmAbsence = true).fileRead
        )
    }

    /** 置き場の列挙は全走査なので、**照合が要るとき以外は走らせない。** */
    @Test
    fun `確認を頼まれなければ置き場を列挙しない`() = runTest {
        val persistence = FakePersistence()
        val controller = controller(persistence, TestClock())

        val load = controller.loadMemos("ideas/absent.md")

        assertEquals(MemoFileRead.Unconfirmed, load.fileRead)
        assertEquals(0, persistence.listKeysCalls)
    }

    // ── 前回の読書（→ features/margin_pane.md §5.7・§6.3）──────────────────────────

    /**
     * 背面へ回すと今の読書の訪問が書かれる。**読み直してもそれを前回に数えない** —
     * 「保存を確かめる」はノートを開いたまま一覧を読み直す。
     */
    @Test
    fun `前回の読書は今の読書より前の最新の訪問から選ぶ`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        persistence.put(storedTrace(count = 3))
        val controller = controller(persistence, clock)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 8, blockFraction = 1f, totalBlocks = 10, sectionTitle = "まとめ")
        clock.advance(10_000L)
        controller.pause(ReadingPauseReason.AppBackground)
        advanceUntilIdle()
        assertEquals("今の読書の訪問がファイルに書かれていない", 4, persistence.stored("ideas/habit.md")!!.visits.size)
        // 戻ってしばらくしてから読み直す。読み直した時刻ではなく、ノートを開いた時刻で区切る。
        controller.resume(ReadingPauseReason.AppBackground)
        clock.advance(5_000L)

        val load = controller.loadMemos("ideas/habit.md")

        assertEquals(PreviousVisit("導入", 3_000L, readToEnd = false), load.previousVisit)
    }

    /**
     * 訪問はノートを離れてから書かれる。**書き終わりを待たない**ので、離れてすぐ戻るとファイルにはまだ無い。
     * 書けなかった訪問も、読んだことには変わりない。
     */
    @Test
    fun `離れてすぐ戻って訪問がまだファイルに無くても、前回に数える`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        persistence.put(storedTrace(count = 1))
        val controller = controller(persistence, clock)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 5, blockFraction = 1f, totalBlocks = 10, sectionTitle = "本論")
        clock.advance(10_000L)
        persistence.failSave = true
        controller.flush()
        advanceUntilIdle()
        val leftAt = clock.now()

        clock.advance(1_000L)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        val load = controller.loadMemos("ideas/habit.md")

        assertEquals(1, persistence.stored("ideas/habit.md")!!.visits.size)
        assertEquals(PreviousVisit("本論", leftAt, readToEnd = false), load.previousVisit)
    }

    /**
     * **今の読書の訪問で、前の読書の分を押し出さない。** 前回の保存に失敗すると前回はメモリにしか無い。
     * 今の読書を背面へ回すとその訪問も頼まれるが、読み直したときに前回が古い訪問へ戻ってはいけない。
     * 背面化を2回にするのは、同じ読書の頼み直しが前の読書の分を押し出さないことも見るため。
     */
    @Test
    fun `前回の保存に失敗した後、今の読書を背面へ回して読み直しても同じ前回を返す`() = runTest {
        listOf(
            "前回は最後まで読んだ" to (9 to "まとめ"),
            "前回は途中まで読んだ" to (5 to "本論")
        ).forEach { (label, deepest) ->
            val clock = TestClock()
            val persistence = FakePersistence()
            persistence.put(storedTrace(count = 1))
            val controller = controller(persistence, clock)
            controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
            controller.onReadingProgress(deepest.first, blockFraction = 1f, totalBlocks = 10, sectionTitle = deepest.second)
            clock.advance(10_000L)
            persistence.failSave = true
            controller.flush()
            advanceUntilIdle()

            clock.advance(1_000L)
            controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
            val first = controller.loadMemos("ideas/habit.md").previousVisit
            persistence.failSave = false
            repeat(2) { round ->
                controller.onReadingProgress(round + 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
                clock.advance(10_000L)
                controller.pause(ReadingPauseReason.AppBackground)
                advanceUntilIdle()
                controller.resume(ReadingPauseReason.AppBackground)
            }
            clock.advance(5_000L)

            assertEquals(label, deepest.second, first?.sectionTitle)
            assertEquals(label, first, controller.loadMemos("ideas/habit.md").previousVisit)
        }
    }

    /** メモリの訪問は Vault とノートで分ける。別のノート・別の Vault の前回に混ざらない。 */
    @Test
    fun `頼んだ訪問は別のノートと別のVaultの前回に混ざらない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val vault = FakeVault()
        val controller = controller(persistence, clock, vault)
        persistence.failSave = true
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 5, blockFraction = 1f, totalBlocks = 10, sectionTitle = "本論")
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()
        clock.advance(1_000L)

        controller.onNoteOpened("ideas/other.md", "別のノート", "doc-2")
        assertNull("別のノート", controller.loadMemos("ideas/other.md").previousVisit)

        vault.key = VAULT_B
        controller.discard()
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        assertNull("別のVault", controller.loadMemos("ideas/habit.md").previousVisit)
    }

    @Test
    fun `訪問が無ければ前回は無い`() = runTest {
        val persistence = FakePersistence()
        val controller = controller(persistence, TestClock())
        controller.onNoteOpened("ideas/absent.md", "初めて", null)

        assertNull(controller.loadMemos("ideas/absent.md").previousVisit)
    }

    /**
     * **上限を超えても、保存済みのメモを切り落とさない。**
     *
     * 切り詰めて書いていたころは、別端末や読み戻しで入った20件のうち末尾が消えた。
     * しかも超過分は終了済みセッションへ戻していたので、離脱すると回収できなかった。
     */
    @Test
    fun `合流が上限を超えたら訪問だけ書き、保存済みのメモを削らない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = null)

        // 痕跡が無いうちに1件預ける（古い時刻）。
        controller.appendMemo("ideas/habit.md", memoOf("預けた古いメモ", at = 1L))
        advanceUntilIdle()
        // その間に別の書き手が上限ぶんを保存する。
        persistence.put(
            storedTrace(count = 1).copy(
                memos = (1..ReadingTraceLimits.MAX_MEMOS).map { memoOf("既存$it", at = 100L + it) }
            )
        )

        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        val stored = persistence.stored("ideas/habit.md")!!
        assertEquals(
            "保存済みのメモを削った",
            (1..ReadingTraceLimits.MAX_MEMOS).map { "既存$it" },
            stored.memos.map { it.text }
        )
        // 預けた分は消えていない。上限が空けば次の契機で書かれる。
        assertTrue(
            "預けたメモを失った",
            controller.loadMemos("ideas/habit.md").memos.any { it.text == "預けた古いメモ" }
        )
    }

    /**
     * **起動して待っている訪問保存より先に削除しても、メモは戻らない**（→ §7 の契約4）。
     *
     * 起動前に預かりをローカルへ取り出していたころは、それが削除の届かない第4の写しになり、
     * 錠を共有していても書き戻された。
     */
    @Test
    fun `待機中の訪問保存より先に削除してもメモは復活しない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val sharedMutex = Mutex()
        val controller = controller(persistence, clock, writeMutex = sharedMutex)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = null)
        val target = memoOf("消すメモ", at = 1_000L)
        controller.appendMemo("ideas/habit.md", target)
        advanceUntilIdle()

        // 訪問保存を起動し、錠の手前で待たせる。
        sharedMutex.lock()
        clock.advance(10_000L)
        controller.pause(ReadingPauseReason.AppBackground)
        advanceUntilIdle()

        // 待っているあいだに削除を完了させる（削除も同じ錠を待つので、順に入る）。
        sharedMutex.unlock()
        controller.deleteMemo("ideas/habit.md", target)
        advanceUntilIdle()

        controller.resume(ReadingPauseReason.AppBackground)
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertTrue(
            "消したメモが訪問保存で戻った",
            persistence.stored("ideas/habit.md")?.memos.orEmpty().none { it.text == "消すメモ" }
        )
    }

    /**
     * **読めなかったファイルを「無い」と扱わない。**
     *
     * `None` はファイルが無いときだけでなく読み取りに失敗したときにも返る。
     * 成功と言うと、ディスクに残ったメモを画面から消したまま確定してしまう。
     */
    @Test
    fun `痕跡を読めないときの削除は成功と言わない`() = runTest {
        val persistence = FakePersistence()
        persistence.put(storedTrace(count = 1).copy(memos = listOf(memoOf("ディスクに残る", at = 100L))))
        val controller = controller(persistence, TestClock())
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        persistence.unreadablePaths += "ideas/habit.md"

        val outcome = controller.deleteMemo("ideas/habit.md", memoOf("ディスクに残る", at = 100L))
        advanceUntilIdle()

        assertEquals(MemoDeleteOutcome.Failed, outcome)
        assertEquals(
            listOf("ディスクに残る"),
            persistence.stored("ideas/habit.md")?.memos?.map { it.text }
        )
    }

    /** 壊れている痕跡でも同じ — 中身を判断できないので消せたと言わない。 */
    @Test
    fun `壊れた痕跡への削除は成功と言わない`() = runTest {
        val persistence = FakePersistence()
        persistence.put(storedTrace(count = 1).copy(memos = listOf(memoOf("残る", at = 100L))))
        persistence.corruptPaths += "ideas/habit.md"
        val controller = controller(persistence, TestClock())
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")

        val outcome = controller.deleteMemo("ideas/habit.md", memoOf("残る", at = 100L))
        advanceUntilIdle()

        assertEquals(MemoDeleteOutcome.Failed, outcome)
    }

    /**
     * **読めなかったファイルを新規扱いしない。**
     *
     * `None` は不在と読み取り失敗の両方で返る。畳むと、訪問の保存が
     * **読めていないだけの保存済みメモを上書きして消す。**
     * 削除側だけ直しても、保存側に同じ規則を当てなければ残る。
     */
    @Test
    fun `痕跡を読めないときは訪問保存で上書きしない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        persistence.put(storedTrace(count = 1).copy(memos = listOf(memoOf("保存済み", at = 100L))))
        val controller = controller(persistence, clock)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = null)

        // 読み取りだけが失敗する状態にしてから、新しいメモを預ける。
        persistence.unreadablePaths += "ideas/habit.md"
        controller.appendMemo("ideas/habit.md", memoOf("預けた", at = 200L))
        advanceUntilIdle()
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertEquals(
            "読めないファイルを新規で上書きした",
            listOf("保存済み"),
            persistence.stored("ideas/habit.md")?.memos?.map { it.text }
        )

        // 読めるようになれば、預かりは次の契機で載る。
        persistence.unreadablePaths.clear()
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = null)
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertEquals(
            listOf("保存済み", "預けた"),
            persistence.stored("ideas/habit.md")?.memos?.map { it.text }
        )
    }

    /** 未作成なら、これまでどおり新規として作れる。 */
    @Test
    fun `本当に未作成なら訪問保存で新規に作る`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = null)

        controller.appendMemo("ideas/habit.md", memoOf("初読のメモ", at = 200L))
        advanceUntilIdle()
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertEquals(
            listOf("初読のメモ"),
            persistence.stored("ideas/habit.md")?.memos?.map { it.text }
        )
    }

    /**
     * **削除が失敗したら、預かりを元のまま残す。**
     *
     * 先にメモリ側を消していたころは、永続側が `Failed` を返しても預かりが戻らず、
     * **画面の一覧だけが復旧して、次に開くと消えていた。**
     */
    @Test
    fun `削除に失敗したメモは預かりから消えない`() = runTest {
        val persistence = FakePersistence()
        val controller = controller(persistence, TestClock())
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        val target = memoOf("預けたメモ", at = 1_000L)
        controller.appendMemo("ideas/habit.md", target)
        advanceUntilIdle()

        // 置き場を列挙できない＝不在を確かめられない。
        persistence.listable = false
        val outcome = controller.deleteMemo("ideas/habit.md", target)
        advanceUntilIdle()

        assertEquals(MemoDeleteOutcome.Failed, outcome)
        assertEquals(
            "失敗したのに預かりから消えた",
            listOf("預けたメモ"),
            controller.loadMemos("ideas/habit.md").memos.map { it.text }
        )

        // 回復すれば消せる。
        persistence.listable = true
        assertEquals(
            MemoDeleteOutcome.Deleted,
            controller.deleteMemo("ideas/habit.md", target)
        )
    }

    /** 預かったメモは、切り替えた新しいVaultへ書かない。 */
    @Test
    fun `預かったメモは、切り替えた先のVaultへ書かれない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        persistence.put(storedTrace(count = 1))
        val vault = FakeVault()
        val controller = controller(persistence, clock, vault)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")

        persistence.failSave = true
        controller.appendMemo("ideas/habit.md", memoOf("旧Vaultのメモ", at = 1_000L))
        advanceUntilIdle()

        persistence.failSave = false
        vault.key = VAULT_B
        controller.discard()
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = null)
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()

        assertTrue(
            "旧Vaultのメモを新しいVaultへ書いた",
            persistence.saved.none { it.memos.any { memo -> memo.text == "旧Vaultのメモ" } }
        )
    }

    // ── 預かりの控え（→ features/reflect_margin_memo.md 判断12）──────────────

    /** 初読で置いたメモは、離れる前にプロセスが終わっても残り、次に読んで離れたときにファイルへ書かれる。 */
    @Test
    fun `初読で置いたメモはプロセスが終わっても次の起動で書かれる`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val device = emptyDeviceFolder()
        val memo = memoOf("初読のメモ", section = "導入").copy(
            passage = MemoPassage.Quoted("引いた一節", QuoteContext(before = "前", after = ""), truncated = true)
        )
        val died = controller(persistence, clock, heldStore = HeldMemoStore(device))
        died.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        assertEquals(MemoSaveOutcome.Held, died.appendMemo("ideas/habit.md", memo))

        val restarted = controller(persistence, clock, heldStore = HeldMemoStore(device))
        restarted.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        assertEquals(listOf(memo), restarted.loadMemos("ideas/habit.md").memos)
        restarted.onReadingProgress(blockIndex = 0, blockFraction = 1f, totalBlocks = 10, sectionTitle = null)
        restarted.flush()
        advanceUntilIdle()

        assertEquals(listOf(memo), persistence.stored("ideas/habit.md")!!.memos)
        assertTrue("書けたメモの控えは残さない", device.readAll().isEmpty())
    }

    /**
     * 戻したメモは、読み進めなくても・すぐに離れても、ファイルへ載る。載らないと、画面には在るのに
     * Obsidian や別の端末からは見えず、アプリを消すと失われる。
     */
    @Test
    fun `戻したメモは、読み進めずにすぐ離れてもファイルへ載る`() = runTest {
        for (listShown in listOf(true, false)) {
            val clock = TestClock()
            val persistence = FakePersistence()
            val device = emptyDeviceFolder()
            val died = controller(persistence, clock, heldStore = HeldMemoStore(device))
            died.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
            died.appendMemo("ideas/habit.md", memoOf("戻したメモ"))

            val restarted = controller(persistence, clock, heldStore = HeldMemoStore(device))
            restarted.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
            if (listShown) restarted.loadMemos("ideas/habit.md")
            clock.advance(1_000L)
            restarted.flush()
            advanceUntilIdle()

            assertEquals("一覧を読んだ=$listShown", listOf("戻したメモ"), persistence.stored("ideas/habit.md")?.memos?.map { it.text })
            assertTrue(device.readAll().isEmpty())
        }
    }

    /** 預かりが無ければ、控えを読む前に離れたノートも、これまでどおり一瞬の表示を訪問に数えない。 */
    @Test
    fun `預かりが無ければ、すぐに離れたノートを記録しない`() = runTest {
        val persistence = FakePersistence()
        val controller = controller(persistence, TestClock())
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = null)
        controller.flush()
        advanceUntilIdle()

        assertTrue(persistence.saved.isEmpty())
        assertEquals(null, controller.loadMemos("ideas/habit.md").previousVisit)
    }

    /** 預かりを読む間の時間まで読書に数えると、一瞬引いただけのノートに、読んでいない訪問が残る。 */
    @Test
    fun `預かりを読み終えるのが遅くても、離れた瞬間までの時間で決める`() = runTest {
        for ((readMillis, visits) in listOf(9_800L to 0, 10_000L to 1)) {
            val clock = TestClock()
            val persistence = FakePersistence()
            val controller = controller(persistence, clock)
            controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
            controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = null)
            clock.advance(readMillis)
            controller.flush()
            clock.advance(250)
            advanceUntilIdle()

            assertEquals("$readMillis ミリ秒", visits, persistence.saved.size)
        }
    }

    /** メモ1件を載せるための訪問を開いた回数だけ書くと、「これまで◯回開いています」が増える。 */
    @Test
    fun `預かり1件のために書く訪問は、2回開いてすぐ離れても1件`() = runTest {
        for (alreadyRestored in listOf(false, true)) {
            val clock = TestClock()
            val persistence = FakePersistence()
            val device = emptyDeviceFolder()
            assertTrue(HeldMemoStore(device).hold(VAULT_A, "ideas/habit.md", memoOf("初読のメモ")))
            val controller = controller(persistence, clock, heldStore = HeldMemoStore(device))
            if (alreadyRestored) controller.loadMemos("ideas/habit.md")
            repeat(2) {
                controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
                clock.advance(1_000)
                controller.flush()
            }
            advanceUntilIdle()

            val trace = persistence.stored("ideas/habit.md")!!
            assertEquals(1, trace.totalVisitCount)
            assertEquals(listOf("初読のメモ"), trace.memos.map { it.text })
            clock.advance(1_000)
            controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
            assertEquals(
                "書かなかった訪問を前回に出さない",
                trace.visits.single().atEpochMillis,
                controller.loadMemos("ideas/habit.md").previousVisit?.atEpochMillis
            )
        }
    }

    /** 待たずに照合すると痕跡がまだ無く、最初の再会でカードが出ない。書かないと決まったら待ち続けない。 */
    @Test
    fun `離れたノートを引き直すと、預かりを確かめている保存も待つ`() = runTest {
        for (memos in listOf(listOf(memoOf("初読のメモ")), emptyList())) {
            val persistence = FakePersistence()
            val device = emptyDeviceFolder()
            memos.forEach { HeldMemoStore(device).hold(VAULT_A, "ideas/habit.md", it) }
            val controller = controller(persistence, TestClock(), heldStore = HeldMemoStore(device))
            controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
            controller.flush()

            controller.awaitVisitSaves(VAULT_A, "ideas/habit.md")
            assertEquals(memos, persistence.stored("ideas/habit.md")?.memos.orEmpty())
            advanceUntilIdle()
            assertEquals(0, controller.runningVisitSaveCount())
        }
    }

    /**
     * 整理で消した痕跡を、消す前から開いていた読書の訪問が作り直すと、消したはずの記録が一覧へ戻る。
     * **消した後に開いた読書**はふつうに残し、消した後に置いたメモは失わない。
     */
    @Test
    fun `整理で消した痕跡は、消す前からの読書では作り直さない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        persistence.put(storedTrace(count = 1))
        val controller = controller(persistence, clock)
        fun read() {
            controller.onReadingProgress(blockIndex = 3, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
            clock.advance(20_000L)
        }
        suspend fun clean() = assertTrue(controller.deleteTrace(ReadingTraceStore.keyFor("ideas/habit.md"), VAULT_A, "ideas/habit.md") { true })

        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        read()
        controller.pause(ReadingPauseReason.AppBackground)
        clean()
        advanceUntilIdle()
        assertNull("錠を待っていた訪問", persistence.stored("ideas/habit.md"))

        controller.resume(ReadingPauseReason.AppBackground)
        read()
        controller.flush()
        advanceUntilIdle()
        assertNull("開いたままだった読書", persistence.stored("ideas/habit.md"))

        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        assertNull(controller.loadMemos("ideas/habit.md").previousVisit)
        read()
        controller.flush()
        advanceUntilIdle()
        assertEquals("開き直した読書", 1, persistence.stored("ideas/habit.md")?.totalVisitCount)

        clean()
        clock.advance(1_000)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        assertNull("消した読書を前回に出さない", controller.loadMemos("ideas/habit.md").previousVisit)
        persistence.put(storedTrace(count = 1))
        clean()
        assertEquals(MemoSaveOutcome.Held, controller.appendMemo("ideas/habit.md", memoOf("消した後に置いた")))
        controller.flush()
        advanceUntilIdle()
        assertEquals(listOf("消した後に置いた"), persistence.stored("ideas/habit.md")?.memos?.map { it.text })
    }

    /**
     * 整理の前から待っていた訪問が、消した後に置いたメモを使って書くと、消したはずの読書がその時刻で戻る。
     * 節は同じ閲覧で最も深く着いた所なので、消した後に浅い所へ戻っても、次に開く位置は戻らない。
     */
    @Test
    fun `整理の前に頼んだ訪問は、消した後に置いたメモがあっても書かない`() = runTest {
        for ((leavesFirst, blockAfter) in listOf(false to 5, true to 5, false to 1, true to 1)) {
            val clock = TestClock()
            val persistence = FakePersistence()
            persistence.put(storedTrace(count = 1))
            val io = HoldingDispatcher(StandardTestDispatcher(testScheduler))
            val controller = controller(persistence, clock, ioDispatcher = io)
            controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
            controller.onReadingProgress(blockIndex = 3, blockFraction = 1f, totalBlocks = 10, sectionTitle = "消す前の節")
            clock.advance(20_000L)
            io.hold()
            controller.pause(ReadingPauseReason.AppBackground)
            testScheduler.runCurrent()
            io.passOthers()
            assertTrue(controller.deleteTrace(ReadingTraceStore.keyFor("ideas/habit.md"), VAULT_A, "ideas/habit.md") { true })

            controller.resume(ReadingPauseReason.AppBackground)
            controller.onReadingProgress(blockIndex = blockAfter, blockFraction = 1f, totalBlocks = 10, sectionTitle = "消した後の節")
            clock.advance(5_000L)
            assertEquals(MemoSaveOutcome.Held, controller.appendMemo("ideas/habit.md", memoOf("消した後に置いた")))
            val steps = listOf(io::release, controller::flush)
            for (step in if (leavesFirst) steps.reversed() else steps) {
                step()
                advanceUntilIdle()
            }

            val stored = persistence.stored("ideas/habit.md")!!
            assertEquals(listOf("消した後に置いた"), stored.memos.map { it.text })
            val deepest = if (blockAfter > 3) "消した後の節" else "消す前の節"
            assertEquals("離れるのが先=$leavesFirst", listOf(clock.now() to deepest), stored.visits.map { it.atEpochMillis to it.deepestSectionTitle })
            assertEquals(1, stored.totalVisitCount)
        }
    }

    /** 背面へ回したときの保存が離れたときの保存に追い越されると、1回の読書が2回に数えられ、次に開くと古い位置へ戻る。 */
    @Test
    fun `同じ読書の古い訪問が後から順番を得ても、新しい訪問を残す`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val io = HoldingDispatcher(StandardTestDispatcher(testScheduler))
        val controller = controller(persistence, clock, ioDispatcher = io)
        val other = ReadingVisit(5_000L, "別の端末の節", 10)
        fun sections() = persistence.stored("ideas/habit.md")?.visits?.map { it.deepestSectionTitle }

        /** 背面へ回した訪問を止めたまま、離れた訪問を先に終わらせる。 */
        fun readUntilLeft() {
            controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
            controller.onReadingProgress(blockIndex = 3, blockFraction = 1f, totalBlocks = 10, sectionTitle = "途中の節")
            clock.advance(20_000L)
            io.hold()
            controller.pause(ReadingPauseReason.AppBackground)
            testScheduler.runCurrent()
            io.passOthers()
            controller.resume(ReadingPauseReason.AppBackground)
            controller.onReadingProgress(blockIndex = 8, blockFraction = 1f, totalBlocks = 10, sectionTitle = "最後の節")
            clock.advance(20_000L)
            controller.flush()
            advanceUntilIdle()
        }

        readUntilLeft()
        io.release()
        advanceUntilIdle()
        assertEquals(listOf("最後の節"), sections())
        assertEquals(1, persistence.stored("ideas/habit.md")?.totalVisitCount)

        readUntilLeft()
        persistence.put(persistence.stored("ideas/habit.md")!!.withVisit(other))
        io.release()
        advanceUntilIdle()
        assertEquals("別の端末の訪問が続いた後", listOf("最後の節", "最後の節", "別の端末の節"), sections())

        persistence.failSave = true
        readUntilLeft()
        persistence.failSave = false
        io.release()
        advanceUntilIdle()
        assertEquals("新しいほうを書けなかった", listOf("最後の節", "最後の節", "別の端末の節", "途中の節"), sections())
    }

    /** 整理で痕跡を消せなかったのに、預かっていたメモだけを失うと、置いたと伝えた言葉がどこにも残らない。 */
    @Test
    fun `整理で痕跡を消せなければ、端末の空きが無くてもメモが残る`() = runTest {
        val persistence = FakePersistence()
        val directory = emptyDeviceDirectory()
        val controller = controller(persistence, TestClock(), heldStore = HeldMemoStore(DeviceFolder(directory)))
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.appendMemo("ideas/habit.md", memoOf("まだ書けていないメモ"))
        persistence.put(storedTrace(count = 1))
        persistence.beforeFailedDelete = { directory.setWritable(false) }

        assertFalse(controller.deleteTrace(ReadingTraceStore.keyFor("ideas/habit.md"), VAULT_A, "ideas/habit.md") { true })
        directory.setWritable(true)

        val restarted = controller(persistence, TestClock(), heldStore = HeldMemoStore(DeviceFolder(directory)))
        assertEquals(listOf("まだ書けていないメモ"), restarted.loadMemos("ideas/habit.md").memos.map { it.text })
    }

    /** ファイルへ書けなかったメモは、そのときもう別のノートへ移っていても、プロセスの終了をまたいで残る。 */
    @Test
    fun `書けなかったメモはノートを移った後でもプロセスの終了をまたいで残る`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        persistence.put(storedTrace(count = 1))
        val device = emptyDeviceFolder()
        val died = controller(persistence, clock, heldStore = HeldMemoStore(device))
        died.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        persistence.failSave = true
        persistence.onLoad = {
            persistence.onLoad = null
            died.onNoteOpened("ideas/other.md", "別のノート", "doc-2")
        }
        assertEquals(MemoSaveOutcome.Held, died.appendMemo("ideas/habit.md", memoOf("書けなかったメモ")))

        val restarted = controller(persistence, clock, heldStore = HeldMemoStore(device))
        assertEquals(listOf("書けなかったメモ"), restarted.loadMemos("ideas/habit.md").memos.map { it.text })
    }

    /** 消したメモが、次の起動で控えから戻ってこない。 */
    @Test
    fun `消したメモは次の起動でも戻らない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val device = emptyDeviceFolder()
        val first = controller(persistence, clock, heldStore = HeldMemoStore(device))
        first.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        first.appendMemo("ideas/habit.md", memoOf("残すメモ", at = 1_000L))
        first.appendMemo("ideas/habit.md", memoOf("消すメモ", at = 2_000L))

        // 起動し直して、一覧を読む前に消す。もう1件の控えを巻き込まない。
        val second = controller(persistence, clock, heldStore = HeldMemoStore(device))
        assertEquals(MemoDeleteOutcome.Deleted, second.deleteMemo("ideas/habit.md", memoOf("消すメモ", at = 2_000L)))

        val third = controller(persistence, clock, heldStore = HeldMemoStore(device))
        assertEquals(listOf("残すメモ"), third.loadMemos("ideas/habit.md").memos.map { it.text })
    }

    /** 整理で痕跡を消したのに、まだ書けていなかったメモが残ると、同じ名前のノートを作ったときに消したはずの言葉が戻る。 */
    @Test
    fun `整理で消した痕跡のメモは戻らず、消せなかったときは残る`() = runTest {
        val persistence = FakePersistence()
        val device = emptyDeviceFolder()
        val controller = controller(persistence, TestClock(), heldStore = HeldMemoStore(device))
        for (path in listOf("ideas/deleted.md", "ideas/kept.md")) {
            persistence.put(storedTrace(count = 1).copy(vaultRelativePath = path))
            controller.onNoteOpened(path, "ノート", "doc-1")
            persistence.failSave = true
            assertEquals(MemoSaveOutcome.Held, controller.appendMemo(path, memoOf("まだ書けていないメモ")))
            persistence.failSave = false
        }

        assertTrue(controller.deleteTrace(ReadingTraceStore.keyFor("ideas/deleted.md"), VAULT_A, "ideas/deleted.md") { true })
        persistence.beforeFailedDelete = {}
        assertFalse(controller.deleteTrace(ReadingTraceStore.keyFor("ideas/kept.md"), VAULT_A, "ideas/kept.md") { true })

        // 次の書き込みのついでに、書けなかった分の書き直しが走る。
        controller.onNoteOpened("ideas/other.md", "別のノート", "doc-2")
        controller.appendMemo("ideas/other.md", memoOf("次の書き込み"))
        assertEquals(null, persistence.stored("ideas/deleted.md"))
        val restarted = controller(persistence, TestClock(), heldStore = HeldMemoStore(device))
        assertTrue(restarted.loadMemos("ideas/deleted.md").memos.isEmpty())
        assertEquals(1, restarted.loadMemos("ideas/kept.md").memos.size)
    }

    /** 書けなかったメモを預かる途中で Vault を替えても、前から預かっていたメモを控えから落とさない。 */
    @Test
    fun `預かる途中でVaultを替えても前から預かっていたメモが残る`() = runTest {
        val clock = TestClock()
        val vault = FakeVault()
        val persistence = FakePersistence()
        persistence.put(storedTrace(count = 1))
        persistence.failSave = true
        val device = emptyDeviceFolder()
        val first = controller(persistence, clock, vault, heldStore = HeldMemoStore(device))
        first.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        first.appendMemo("ideas/habit.md", memoOf("前から預かっていたメモ", at = 1_000L))
        persistence.onLoad = {
            persistence.onLoad = null
            vault.key = VAULT_B
            first.discard()
        }
        first.appendMemo("ideas/habit.md", memoOf("替える途中のメモ", at = 2_000L))

        vault.key = VAULT_A
        val restarted = controller(persistence, clock, vault, heldStore = HeldMemoStore(device))
        assertEquals(
            setOf("前から預かっていたメモ", "替える途中のメモ"),
            restarted.loadMemos("ideas/habit.md").memos.map { it.text }.toSet()
        )
    }

    /**
     * 履歴から消してすぐ開き直すと、プロセスは同じまま画面だけが作り直される。
     * 前の画面の片付けが、次の画面で置いたばかりのメモの控えまで消すと、そこで落ちたときに失う。
     */
    @Test
    fun `前の画面の片付けは、次の画面で置いたメモの控えを消さない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val device = emptyDeviceFolder()
        val held = HeldMemoStore(device)
        val closing = controller(persistence, clock, heldStore = held)
        closing.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        closing.appendMemo("ideas/habit.md", memoOf("前の画面で置いたメモ", at = 1_000L))
        val reopened = controller(persistence, clock, heldStore = held)
        reopened.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        reopened.appendMemo("ideas/habit.md", memoOf("次の画面で置いたメモ", at = 2_000L))

        closing.flush()
        advanceUntilIdle()

        val restarted = controller(persistence, clock, heldStore = HeldMemoStore(device))
        assertEquals(
            listOf("前の画面で置いたメモ", "次の画面で置いたメモ"),
            restarted.loadMemos("ideas/habit.md").memos.map { it.text }
        )
    }

    /** 書けていたのに失敗と返った保存の控えを残さない。残すと、別の端末で消したメモが次の起動で戻る。 */
    @Test
    fun `ファイルに在ると分かったメモは控えからも外れる`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        persistence.put(storedTrace(count = 1))
        persistence.failSave = true
        val device = emptyDeviceFolder()
        val controller = controller(persistence, clock, heldStore = HeldMemoStore(device))
        val memo = memoOf("書けていたメモ")
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.appendMemo("ideas/habit.md", memo)
        persistence.failSave = false
        persistence.put(storedTrace(count = 1).copy(memos = listOf(memo)))

        controller.onNoteOpened("ideas/other.md", "別のノート", "doc-2")
        controller.appendMemo("ideas/other.md", memoOf("次の書き込み"))

        persistence.put(storedTrace(count = 1))
        val restarted = controller(persistence, clock, heldStore = HeldMemoStore(device))
        assertTrue(restarted.loadMemos("ideas/habit.md").memos.isEmpty())
    }

    /** 端末内の控えを一度読み損ねただけで無いと決めると、次に置いたメモが前のメモの控えを消す。 */
    @Test
    fun `控えを一度読み損ねても、次に置いたメモが前のメモを消さない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val directory = emptyDeviceDirectory()
        val first = controller(persistence, clock, heldStore = HeldMemoStore(DeviceFolder(directory)))
        first.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        first.appendMemo("ideas/habit.md", memoOf("A", at = 1_000L))

        val second = controller(persistence, clock, heldStore = HeldMemoStore(DeviceFolder(directory)))
        second.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        val file = directory.listFiles()!!.single()
        file.setReadable(false)
        assertEquals("読めないのに無いと言わない", MemoFileRead.Unconfirmed, second.loadMemos("ideas/habit.md", confirmAbsence = true).fileRead)
        assertEquals(MemoSaveOutcome.Lost, second.appendMemo("ideas/habit.md", memoOf("B", at = 2_000L)))
        file.setReadable(true)
        assertEquals(MemoSaveOutcome.Held, second.appendMemo("ideas/habit.md", memoOf("C", at = 3_000L)))

        val third = controller(persistence, clock, heldStore = HeldMemoStore(DeviceFolder(directory)))
        assertEquals(listOf("A", "C"), third.loadMemos("ideas/habit.md").memos.map { it.text })
    }

    /** 端末内の控えに残っているのに「消した」と返すと、消した言葉が次の起動で戻る。 */
    @Test
    fun `控えから消せなかったメモは、消したと返さない`() = runTest {
        val persistence = FakePersistence()
        val directory = emptyDeviceDirectory()
        val memos = listOf(memoOf("A", at = 1_000L), memoOf("B", at = 2_000L))
        val controller = controller(persistence, TestClock(), heldStore = HeldMemoStore(DeviceFolder(directory)))
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        memos.forEach { controller.appendMemo("ideas/habit.md", it) }
        persistence.put(storedTrace(count = 1))

        directory.setWritable(false)
        assertEquals(MemoDeleteOutcome.Failed, controller.deleteMemo("ideas/habit.md", memos.first()))
        assertFalse(controller.deleteTrace(ReadingTraceStore.keyFor("ideas/habit.md"), VAULT_A, "ideas/habit.md") { true })
        assertEquals(memos, controller.loadMemos("ideas/habit.md").memos)

        directory.setWritable(true)
        assertTrue("もう一度頼めば続きから消せる", controller.deleteTrace(ReadingTraceStore.keyFor("ideas/habit.md"), VAULT_A, "ideas/habit.md") { true })
        val restarted = controller(persistence, TestClock(), heldStore = HeldMemoStore(DeviceFolder(directory)))
        assertTrue(restarted.loadMemos("ideas/habit.md").memos.isEmpty())
    }

    /**
     * 一覧を作る途中で前の訪問の保存が終わると、メモは預かりからファイルへ移る。別々の時点を見て合わせると、
     * どちらにも無いことになり、受け取ったメモを「置けませんでした」と返して送り直させる。
     */
    @Test
    fun `一覧を作る途中で保存が終わっても、受け取ったメモが一覧に在る`() = runTest {
        // 待ちが解けた仕事を、解いた側の次の行より先に走らせる。
        val inline = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) = block.run()
        }
        val persistence = FakePersistence()
        val clock = TestClock()
        val controller = ReadingTraceController(
            persistScope = CoroutineScope(inline),
            persistence = persistence,
            heldStore = emptyHeldMemos(),
            currentVaultKey = { VAULT_A },
            clock = clock::now,
            elapsedMillis = clock::now,
            ioDispatcher = inline
        )
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.appendMemo("ideas/habit.md", memoOf("置いたメモ"))
        persistence.onListKeys = {
            persistence.onListKeys = null
            controller.flush()
        }

        val loaded = controller.loadMemos("ideas/habit.md", confirmAbsence = true)

        assertTrue("前提: 途中で保存が終わった", persistence.stored("ideas/habit.md") != null)
        assertEquals(listOf("置いたメモ"), loaded.memos.map { it.text })
    }

    /** 書き直せた後も待ちが残ると、別の端末で消したメモを、次の書き込みのついでに戻す。 */
    @Test
    fun `書き直せたメモは、別の端末で消した後に戻らない`() = runTest {
        val persistence = FakePersistence()
        persistence.put(storedTrace(count = 1))
        val controller = controller(persistence, TestClock())
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        persistence.failSave = true
        controller.appendMemo("ideas/habit.md", memoOf("書き直すメモ", at = 1_000L))
        persistence.failSave = false
        controller.onNoteOpened("ideas/other.md", "別のノート", "doc-2")
        controller.appendMemo("ideas/other.md", memoOf("次の書き込み", at = 2_000L))
        assertEquals("前提: 書き直せた", 1, persistence.stored("ideas/habit.md")!!.memos.size)

        persistence.put(storedTrace(count = 1))
        controller.appendMemo("ideas/other.md", memoOf("その次の書き込み", at = 3_000L))

        assertTrue(persistence.stored("ideas/habit.md")!!.memos.isEmpty())
    }

    /** 初めてのノートで置いて離れた訪問の保存に失敗しても、次の書き込みのついでに訪問とメモを書く。 */
    @Test
    fun `初めてのノートで書けなかった訪問とメモは、次の書き込みで1件ずつ載る`() = runTest {
        val persistence = FakePersistence()
        val controller = controller(persistence, TestClock())
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.appendMemo("ideas/habit.md", memoOf("置いたメモ"))
        persistence.failSave = true
        controller.flush()
        advanceUntilIdle()
        persistence.failSave = false

        controller.onNoteOpened("ideas/other.md", "別のノート", "doc-2")
        controller.appendMemo("ideas/other.md", memoOf("次の書き込み"))
        advanceUntilIdle()

        val stored = persistence.stored("ideas/habit.md")!!
        assertEquals("習慣について", stored.noteTitle)
        assertEquals(1, stored.totalVisitCount)
        assertEquals(listOf("置いたメモ"), stored.memos.map { it.text })
    }

    /** 別のノートの保存が、順番を待っている間に代わりに書いた訪問を、もう一度足さない。1回の読書が2回と数えられる。 */
    @Test
    fun `別のノートの書き込みが先に載せた訪問を、2回と数えない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val writeMutex = Mutex()
        val controller = controller(persistence, clock, writeMutex = writeMutex)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.appendMemo("ideas/habit.md", memoOf("置いたメモ"))

        writeMutex.lock()
        controller.onNoteOpened("ideas/other.md", "別のノート", "doc-2")
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = null)
        clock.advance(10_000L)
        controller.flush()
        advanceUntilIdle()
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.flush()
        writeMutex.unlock()
        advanceUntilIdle()

        assertEquals(1, persistence.stored("ideas/habit.md")!!.totalVisitCount)
        assertEquals(1, persistence.stored("ideas/habit.md")!!.memos.size)
    }

    /** 控えは Vault ごとに分かれる。同じ相対パスのノートへ混ざらず、元の Vault へ戻れば読める。 */
    @Test
    fun `控えたメモは別のVaultの同じ名前のノートに出ない`() = runTest {
        val vault = FakeVault()
        val controller = controller(FakePersistence(), TestClock(), vault)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.appendMemo("ideas/habit.md", memoOf("VaultAのメモ"))

        controller.discard()
        vault.key = VAULT_B
        assertTrue(controller.loadMemos("ideas/habit.md").memos.isEmpty())

        controller.discard()
        vault.key = VAULT_A
        assertEquals(listOf("VaultAのメモ"), controller.loadMemos("ideas/habit.md").memos.map { it.text })
    }

    // ── 並べた相手（→ features/desk_memory.md §5）─────────────────────────────

    @Test
    fun `右に資料として30秒並べた相手が訪問に載る`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 3, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        controller.onBesideShown("refs/a.md", "A")
        clock.advance(30_000L)
        controller.flush()
        advanceUntilIdle()

        assertEquals(BesideNote("refs/a.md", "A"), persistence.saved.single().visits.single().beside)
    }

    @Test
    fun `30秒に届かない相手と、見えなくなった後の時間は載せない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 3, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        controller.onBesideShown("refs/a.md", "A")
        clock.advance(29_999L)
        controller.onBesideShown(null, null)
        clock.advance(60_000L)
        controller.flush()
        advanceUntilIdle()

        assertNull(persistence.saved.single().visits.single().beside)
    }

    /** 背面の間は数えない（読書時間と同じ止め方）。戻ってからの分だけが足される。 */
    @Test
    fun `背面の間は並べた時間を数えない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 3, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        controller.onBesideShown("refs/a.md", "A")
        clock.advance(20_000L)
        controller.pause(ReadingPauseReason.AppBackground)
        clock.advance(60_000L)
        controller.resume(ReadingPauseReason.AppBackground)
        clock.advance(5_000L)
        controller.flush()
        advanceUntilIdle()

        assertNull(persistence.stored("ideas/habit.md")!!.visits.single().beside)
    }

    /**
     * **保存の途中に30秒を越える。** 背面へ回って訪問を書きに出た後、その保存が走る前に戻って並べ続けると、
     * 離れたときの訪問が同じ1件を差し替えて相手を載せる（訪問を2件にしない・前の保存の結果で相手を落とさない）。
     */
    @Test
    fun `背面の保存が走る前に戻って30秒を越えると、同じ訪問に相手が載る`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 3, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        controller.onBesideShown("refs/a.md", "A")
        clock.advance(20_000L)
        controller.pause(ReadingPauseReason.AppBackground)
        controller.resume(ReadingPauseReason.AppBackground)
        clock.advance(15_000L)
        controller.flush()
        advanceUntilIdle()

        val visit = persistence.stored("ideas/habit.md")!!.visits.single()
        assertEquals(BesideNote("refs/a.md", "A"), visit.beside)
    }

    /** 数えている途中にノートを替えると、前のノートの訪問に載り、次のノートには持ち越さない。 */
    @Test
    fun `数えている途中にノートを替えると、相手は前のノートの訪問にだけ載る`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)

        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 3, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        controller.onBesideShown("refs/a.md", "A")
        clock.advance(35_000L)
        controller.flush()
        controller.onNoteOpened("ideas/next.md", "次のノート", "doc-2")
        controller.onReadingProgress(blockIndex = 3, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(40_000L)
        controller.flush()
        advanceUntilIdle()

        assertEquals(BesideNote("refs/a.md", "A"), persistence.stored("ideas/habit.md")!!.visits.single().beside)
        assertNull(persistence.stored("ideas/next.md")!!.visits.single().beside)
    }

    // ── 戻る操作で戻った読書（→ features/note_return.md 判断4）──────────────────

    @Test
    fun `リンクを往復して戻った読書は、離れる前と同じ1回の訪問になる`() = runTest {
        // 離れたときの書き込みが終わってから戻る場合と、終わる前に戻る場合。
        for (writtenBeforeReturn in listOf(true, false)) {
            val clock = TestClock()
            val persistence = FakePersistence()
            persistence.put(storedTrace(count = 2))
            val controller = controller(persistence, clock)

            controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
            controller.onReadingProgress(blockIndex = 3, blockFraction = 1f, totalBlocks = 10, sectionTitle = "本論")
            clock.advance(12_000L)
            controller.keepForReturn()
            controller.flush()
            if (writtenBeforeReturn) advanceUntilIdle()
            controller.onNoteOpened("ideas/next.md", "次のノート", "doc-2")
            controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 4, sectionTitle = "導入")
            clock.advance(15_000L)
            controller.flush()
            if (writtenBeforeReturn) advanceUntilIdle()

            controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1", continuing = true)
            assertEquals(
                "戻っただけで、数分前の自分が前回の読書になっている",
                PreviousVisit("導入", 2_000L, readToEnd = false),
                controller.loadMemos("ideas/habit.md").previousVisit
            )
            controller.onReadingProgress(blockIndex = 7, blockFraction = 1f, totalBlocks = 10, sectionTitle = "まとめ")
            clock.advance(5_000L)
            controller.flush()
            advanceUntilIdle()

            val trace = persistence.stored("ideas/habit.md")!!
            assertEquals("往復で訪問が増えている（書き終えてから戻る=$writtenBeforeReturn）", 3, trace.visits.size)
            assertEquals(3, trace.totalVisitCount)
            assertEquals("まとめ", trace.visits.last().deepestSectionTitle)
            assertEquals(1, persistence.stored("ideas/next.md")!!.visits.size)
        }
    }

    @Test
    fun `戻った読書は離れる前と合わせて10秒を数え、離れていた間は数えない`() = runTest {
        // 前の6秒と合わせて10秒を越えるか。離れていた60秒はどちらの場合も数えない。
        for ((after, recorded) in listOf(4_000L to true, 3_000L to false)) {
            val clock = TestClock()
            val persistence = FakePersistence()
            val controller = controller(persistence, clock)

            controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
            controller.onReadingProgress(blockIndex = 3, blockFraction = 1f, totalBlocks = 10, sectionTitle = "本論")
            clock.advance(6_000L)
            controller.keepForReturn()
            controller.flush()
            controller.onNoteOpened("ideas/next.md", "次のノート", "doc-2")
            clock.advance(60_000L)
            controller.flush()
            controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1", continuing = true)
            clock.advance(after)
            controller.flush()
            advanceUntilIdle()

            assertEquals("戻ってから${after}ミリ秒", recorded, persistence.stored("ideas/habit.md") != null)
        }
    }

    @Test
    fun `読んでいた記録を整理で消した後に戻っても、消した記録は作り直さない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 3, blockFraction = 1f, totalBlocks = 10, sectionTitle = "本論")
        clock.advance(12_000L)
        controller.keepForReturn()
        controller.flush()
        controller.onNoteOpened("ideas/next.md", "次のノート", "doc-2")
        advanceUntilIdle()
        assertTrue(controller.deleteTrace(ReadingTraceStore.keyFor("ideas/habit.md"), VAULT_A, "ideas/habit.md") { true })

        controller.flush()
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1", continuing = true)
        clock.advance(20_000L)
        controller.flush()
        advanceUntilIdle()

        assertNull(persistence.stored("ideas/habit.md"))
    }

    /** 冊子を見ている間に読み込みが終わったときなど。止めている理由が残っているのに数え始めてはいけない。 */
    @Test
    fun `止めている間に戻った読書は、再開するまで時間を数えない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 3, blockFraction = 1f, totalBlocks = 10, sectionTitle = "本論")
        clock.advance(6_000L)
        controller.keepForReturn()
        controller.flush()
        controller.onNoteOpened("ideas/next.md", "次のノート", "doc-2")
        controller.flush()

        controller.pause(ReadingPauseReason.AppBackground)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1", continuing = true)
        clock.advance(60_000L)
        controller.flush()
        advanceUntilIdle()

        assertNull(persistence.stored("ideas/habit.md"))
    }

    @Test
    fun `Vaultを替えた後に戻っても、前のVaultの読書は続けない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)
        val left = controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.keepForReturn()
        controller.flush()

        controller.discard()
        assertTrue(
            "前のVaultの読書を続けている",
            controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1", continuing = true) != left
        )
    }

    /** 並べ読みはノートを替えると終わる。戻っても右には何も出ていないので、相手の時間は動かない。 */
    @Test
    fun `戻った読書では、離れる前に並べていた相手の時間は進まない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 3, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        controller.onBesideShown("refs/a.md", "A")
        clock.advance(20_000L)
        controller.keepForReturn()
        controller.flush()
        controller.onNoteOpened("ideas/next.md", "次のノート", "doc-2")
        controller.flush()

        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1", continuing = true)
        clock.advance(20_000L)
        controller.flush()
        advanceUntilIdle()

        assertNull(persistence.stored("ideas/habit.md")!!.visits.single().beside)
    }

    /** さがすから同じノートを開き直すと、同じノートの閲覧が2つになる。戻る操作で続けるのは、控えたほうだけ。 */
    @Test
    fun `同じノートを開き直してから戻ると、離れる前の閲覧の続きになる`() = runTest {
        // 最初に読んだ秒数・戻って読んだ秒数。1件目は合わせて初めて10秒に届き、2件目は離れたときにもう書かれている。
        for ((first, after) in listOf(6_000L to 4_000L, 12_000L to 11_000L)) {
            val clock = TestClock()
            val persistence = FakePersistence()
            persistence.put(storedTrace(count = 2))
            val controller = controller(persistence, clock)
            controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
            controller.onReadingProgress(blockIndex = 8, blockFraction = 1f, totalBlocks = 10, sectionTitle = "まとめ")
            clock.advance(first)
            controller.keepForReturn()
            controller.flush()
            advanceUntilIdle()
            controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
            controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
            clock.advance(1_000L)
            controller.flush()

            controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1", continuing = true)
            assertEquals(PreviousVisit("導入", 2_000L, readToEnd = false), controller.loadMemos("ideas/habit.md").previousVisit)
            clock.advance(after)
            controller.flush()
            advanceUntilIdle()

            val trace = persistence.stored("ideas/habit.md")!!
            assertEquals("最初に${first}ミリ秒", 3, trace.visits.size)
            assertEquals(90, trace.visits.last().progressPercent)
        }
    }

    @Test
    fun `同じノートの2回の閲覧がどちらも書かれた後に戻っても、3件目は増えない`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 5, blockFraction = 1f, totalBlocks = 10, sectionTitle = "本論")
        clock.advance(12_000L)
        controller.keepForReturn()
        controller.flush()
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(12_000L)
        controller.flush()

        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1", continuing = true)
        controller.onReadingProgress(blockIndex = 8, blockFraction = 1f, totalBlocks = 10, sectionTitle = "まとめ")
        clock.advance(5_000L)
        controller.flush()
        advanceUntilIdle()

        val trace = persistence.stored("ideas/habit.md")!!
        assertEquals(listOf("導入", "まとめ"), trace.visits.map { it.deepestSectionTitle })
        assertEquals(2, trace.totalVisitCount)
    }

    /** 離れている間にノートを別のフォルダへ移すと、文書IDは同じでパスだけが替わる保存先がある。前のパスは、もう別のノートのものかもしれない。 */
    @Test
    fun `離れている間に移したノートへ戻ると、訪問もメモも新しいパスへ書く`() = runTest {
        // 戻った時点で新しいパスが分かっている場合と、後から分かる場合。
        for (knownAtReturn in listOf(true, false)) {
            val clock = TestClock()
            val persistence = FakePersistence()
            val controller = controller(persistence, clock)
            controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
            controller.onReadingProgress(blockIndex = 3, blockFraction = 1f, totalBlocks = 10, sectionTitle = "本論")
            clock.advance(12_000L)
            controller.keepForReturn()
            controller.flush()
            advanceUntilIdle()
            val beforeMove = persistence.stored("ideas/habit.md")

            val id = controller.onNoteOpened("other/habit.md".takeIf { knownAtReturn }, "習慣について", "doc-1", continuing = true)
            if (!knownAtReturn) {
                assertNull("パスが分かる前に、前のパスを渡している", controller.currentPath())
                controller.bindPath(id, "other/habit.md")
            }
            assertEquals("other/habit.md", controller.currentPath())
            controller.appendMemo(controller.currentPath()!!, MarginMemo("移した後の言葉", 1_000L))
            clock.advance(5_000L)
            controller.flush()
            advanceUntilIdle()

            assertEquals("前のパスの記録が変わっている", beforeMove, persistence.stored("ideas/habit.md"))
            val moved = persistence.stored("other/habit.md")!!
            assertEquals(listOf("移した後の言葉"), moved.memos.map { it.text })
            assertEquals(1, moved.visits.size)
        }
    }

    @Test
    fun `控えた読書を、違うノートの読書として続けない`() = runTest {
        val controller = controller(FakePersistence(), TestClock())
        val kept = controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.keepForReturn()
        controller.flush()

        assertTrue(controller.onNoteOpened("ideas/next.md", "次のノート", "doc-2", continuing = true) != kept)
    }

    /** 端末がアプリを終わらせると、画面の戻り先は残るが、続ける閲覧は残らない。復元した閲覧を続きと取り違えてはいけない。 */
    @Test
    fun `控えた閲覧がもう無ければ、戻った読書は新しく数える`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence()
        val controller = controller(persistence, clock)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 5, blockFraction = 1f, totalBlocks = 10, sectionTitle = "本論")
        clock.advance(6_000L)
        controller.flush()

        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1", continuing = true)
        controller.onReadingProgress(blockIndex = 5, blockFraction = 1f, totalBlocks = 10, sectionTitle = "本論")
        clock.advance(5_000L)
        controller.flush()
        advanceUntilIdle()

        assertNull(persistence.stored("ideas/habit.md"))
    }

    /**
     * **相手の値のせいで、訪問と預かったメモの保存を止めない**（→ features/desk_memory.md 判断9）。初読のノートでメモを預かり、
     * 上限を超えた相対パス・上限ちょうどの相対パス・上限を超えたタイトル・制御文字を含む相対パスとタイトルの相手を並べて離れる。
     * 保存先は本物の Store と同じく検証と上限を通すので、候補を作る規則を外すと訪問ごと保存できずに落ちる。
     */
    @Test
    fun `相手の値が上限や制御文字に当たっても、初読の訪問と預かったメモは保存される`() = runTest {
        val pathAtLimit = "a".repeat(ReadingTraceLimits.MAX_RELATIVE_PATH_BYTES - 3) + ".md"
        val titleOver = "あ".repeat(ReadingTraceLimits.MAX_NOTE_TITLE_BYTES / 3) + "abc"
        val cases = listOf(
            Triple("a$pathAtLimit", "長いパス", null),
            Triple(pathAtLimit, "ちょうど", BesideNote(pathAtLimit, "ちょうど")),
            Triple("refs/a.md", titleOver, BesideNote("refs/a.md", titleOver.dropLast(1))),
            Triple("refs/\u0001.md", "制御文字のパス", null),
            Triple("refs/b.md", "制御\u0001文字", BesideNote("refs/b.md", "制御文字"))
        )

        cases.forEach { (path, title, expected) ->
            val clock = TestClock()
            val persistence = FakePersistence().apply { encodeLikeStore = true }
            val controller = controller(persistence, clock)
            controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
            controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
            assertEquals(MemoSaveOutcome.Held, controller.appendMemo("ideas/habit.md", memoOf("初読のメモ", at = 5_000L)))
            controller.onBesideShown(path, title)
            clock.advance(30_000L)
            controller.flush()
            advanceUntilIdle()

            val stored = persistence.stored("ideas/habit.md") ?: error("訪問とメモが保存されなかった: $title")
            val reread = (ReadingTraceJson.decode(ReadingTraceJson.encode(stored)) as ReadingTraceReadResult.Valid).trace
            assertEquals(title, listOf("初読のメモ"), reread.memos.map { it.text })
            assertEquals(title, expected, reread.visits.single().beside)
        }
    }

    /**
     * **整えた相手は保存して読み直しても同じ値で、同じ読書が2訪問に増えない。** 保存先は書いたバイト列を読み直すので、
     * タイトルを絵文字の途中で切ると、背面での保存を差し替えられずに訪問が増える。保存を待つ間に戻る順序も同じ結果になる。
     */
    @Test
    fun `絵文字が上限に掛かるタイトルの相手でも、背面と復帰をまたいだ読書は1訪問のまま`() = runTest {
        listOf(true, false).forEach { saveBeforeResume ->
            val clock = TestClock()
            val persistence = FakePersistence().apply { encodeLikeStore = true }
            val controller = controller(persistence, clock)
            controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
            controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
            controller.appendMemo("ideas/habit.md", memoOf("初読のメモ", at = 5_000L))
            controller.onBesideShown("refs/a.md", "あ".repeat(170) + "😀")
            clock.advance(30_000L)
            controller.pause(ReadingPauseReason.AppBackground)
            if (saveBeforeResume) advanceUntilIdle()
            controller.resume(ReadingPauseReason.AppBackground)
            clock.advance(1_000L)
            controller.flush()
            advanceUntilIdle()

            val stored = persistence.stored("ideas/habit.md")!!
            val label = if (saveBeforeResume) "保存が済んでから戻る" else "保存を待つ間に戻る"
            assertEquals(label, 1, stored.visits.size)
            assertEquals(label, 1, stored.totalVisitCount)
            assertEquals(label, BesideNote("refs/a.md", "あ".repeat(170)), stored.visits.single().beside)
            assertEquals(label, listOf("初読のメモ"), stored.memos.map { it.text })
        }
    }

    /** 同じ切り方は訪問の見出し名にも効く。上限に絵文字が掛かる見出しでも、背面と復帰をまたいだ読書は1訪問のまま。 */
    @Test
    fun `絵文字が上限に掛かる見出しでも、背面と復帰をまたいだ読書は1訪問のまま`() = runTest {
        val clock = TestClock()
        val persistence = FakePersistence().apply { encodeLikeStore = true }
        val controller = controller(persistence, clock)
        controller.onNoteOpened("ideas/habit.md", "習慣について", "doc-1")
        controller.onReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = "あ".repeat(170) + "😀")
        clock.advance(10_000L)
        controller.pause(ReadingPauseReason.AppBackground)
        advanceUntilIdle()
        controller.resume(ReadingPauseReason.AppBackground)
        clock.advance(1_000L)
        controller.flush()
        advanceUntilIdle()

        val stored = persistence.stored("ideas/habit.md")!!
        assertEquals(1, stored.visits.size)
        assertEquals("あ".repeat(170), stored.visits.single().deepestSectionTitle)
    }
}

// --- ヘルパ ---------------------------------------------------------------

private fun TestScope.controller(
    persistence: ReadingTracePersistence,
    clock: TestClock,
    vault: FakeVault = FakeVault(),
    persistScope: CoroutineScope = this,
    writeMutex: Mutex = Mutex(),
    heldStore: HeldMemoStore = emptyHeldMemos(),
    ioDispatcher: CoroutineDispatcher = StandardTestDispatcher(testScheduler)
): ReadingTraceController {
    return ReadingTraceController(
        persistScope = persistScope,
        persistence = persistence,
        heldStore = heldStore,
        currentVaultKey = { vault.key },
        clock = clock::now,
        // 並べた相手の時間も同じ時計で進める（本番は単調な時計を別に渡す）。
        elapsedMillis = clock::now,
        ioDispatcher = ioDispatcher,
        writeMutex = writeMutex
    )
}
