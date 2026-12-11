package com.example.newproject.ui

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.example.newproject.model.Crystal
import com.example.newproject.model.CrystalSource
import com.example.newproject.model.NoteField
import com.example.newproject.model.state.CrystalLogState
import com.example.newproject.ui.screen.crystalGalleryLifecycleObserver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 結晶の展示室 区切り2（常時の動き）の単一時計と位相・座標の純関数テスト（→ docs/dev/features/crystal_gallery.md §5.7・§10）。 */
class CrystalGalleryMotionTest {

    private fun nanosOfSeconds(seconds: Double): Long = (seconds * 1_000_000_000.0).toLong()

    @Test
    fun `アニメーション無効ならフレームが届いても時計は止まった時刻を返す`() {
        val disabledFromStart = CrystalGalleryClock(animatorsEnabled = false)
        assertFalse(disabledFromStart.advanceToFrame(nanosOfSeconds(1.0)))
        assertFalse(disabledFromStart.advanceToFrame(nanosOfSeconds(5.5)))
        assertEquals(0f, disabledFromStart.seconds(), 0f)
        assertEquals(0f, disabledFromStart.phase(CRYSTAL_SWEEP_PERIOD_SECONDS), 0f)

        // 動いている途中で OS 設定が無効に替わった場合も、止まった時刻を返し、区切り1の静止状態になる。
        val toggledOff = CrystalGalleryClock(animatorsEnabled = true)
        toggledOff.advanceToFrame(nanosOfSeconds(1.0))
        toggledOff.advanceToFrame(nanosOfSeconds(4.0))
        assertEquals(3.0f, toggledOff.seconds(), 0.001f)

        toggledOff.setAnimatorsEnabled(false)
        assertFalse(toggledOff.advanceToFrame(nanosOfSeconds(10.0)))
        assertEquals(0f, toggledOff.seconds(), 0f)
        assertNull(crystalCaseSweepBand(toggledOff, caseWidth = 340f, viewportHeight = 640f, segmentYInViewport = 0f, segmentHeight = 80f))
        assertNull(crystalGemStreak(toggledOff, phaseOffset = 0f))
        assertEquals(0f, crystalDetailFloatOffsetDp(toggledOff, stageScale = 1f), 0f)
        assertEquals(CrystalMagicCircleAngles(0f, 0f), crystalMagicCircleAngles(toggledOff))
        assertNull(crystalMoteFrame(toggledOff, CrystalStageMotes.first()))
        assertEquals(0f, crystalStardustIntensity(toggledOff, CrystalStageStardust.first()), 0f)
    }

    @Test
    fun `止めている間は時計が進まず、続けると止めた位置から跳ばずに進む`() {
        val clock = CrystalGalleryClock(animatorsEnabled = true)
        clock.advanceToFrame(nanosOfSeconds(10.0))
        clock.advanceToFrame(nanosOfSeconds(12.5))
        assertEquals(2.5f, clock.seconds(), 0.0001f)

        // 区切り3のできた瞬間が走る間（12.5s〜20.0s）は時計を止める。
        clock.pause()
        assertTrue(clock.isPaused)
        assertFalse(clock.advanceToFrame(nanosOfSeconds(15.0)))
        assertFalse(clock.advanceToFrame(nanosOfSeconds(20.0)))
        assertEquals(2.5f, clock.seconds(), 0.0001f)

        // 再開した最初のフレームは新しい基準時刻を取るだけで跳ばず、次のフレーム差から加算を再開する。
        clock.resume()
        assertFalse(clock.isPaused)
        assertFalse(clock.advanceToFrame(nanosOfSeconds(30.0)))
        assertEquals(2.5f, clock.seconds(), 0.0001f)

        assertTrue(clock.advanceToFrame(nanosOfSeconds(31.2)))
        assertEquals(3.7f, clock.seconds(), 0.0001f)
    }

    @Test
    fun `非表示から前面へ戻った直後の最初のフレームで時刻が跳ばない`() {
        val clock = CrystalGalleryClock(animatorsEnabled = true)
        var currentState = Lifecycle.State.RESUMED
        val fakeOwner = object : LifecycleOwner {
            override val lifecycle: Lifecycle = object : Lifecycle() {
                override val currentState: State get() = currentState
                override fun addObserver(observer: androidx.lifecycle.LifecycleObserver) = Unit
                override fun removeObserver(observer: androidx.lifecycle.LifecycleObserver) = Unit
            }
        }
        val observer = crystalGalleryLifecycleObserver(clock, areAnimatorsEnabled = { true })

        clock.advanceToFrame(nanosOfSeconds(1.0))
        clock.advanceToFrame(nanosOfSeconds(2.0))
        assertEquals(1.0f, clock.seconds(), 0.0001f)

        // 再コンポーズやフレーム配信を1回も挟まずに ON_STOP → ON_START → ON_RESUME が連続して届く
        currentState = Lifecycle.State.CREATED
        observer.onStateChanged(fakeOwner, Lifecycle.Event.ON_STOP)
        currentState = Lifecycle.State.STARTED
        observer.onStateChanged(fakeOwner, Lifecycle.Event.ON_START)
        currentState = Lifecycle.State.RESUMED
        observer.onStateChanged(fakeOwner, Lifecycle.Event.ON_RESUME)

        // 60秒後に最初のフレームが届いても経過秒は停止前（1.0秒）のまま跳ばず、次のフレーム差から進むこと。
        assertFalse(clock.advanceToFrame(nanosOfSeconds(62.0)))
        assertEquals(1.0f, clock.seconds(), 0.0001f)
        assertTrue(clock.advanceToFrame(nanosOfSeconds(62.5)))
        assertEquals(1.5f, clock.seconds(), 0.0001f)
    }

    @Test
    fun `常時の動きの周期はどれも3秒以上である`() {
        assertEquals(8, CrystalGalleryMotionPeriods.size)
        CrystalGalleryMotionPeriods.forEach { (name, period) ->
            assertTrue(
                "$name の周期（${period}秒）が ${CRYSTAL_MIN_MOTION_PERIOD_SECONDS}秒未満です（→ bearing_channels §11）",
                period >= CRYSTAL_MIN_MOTION_PERIOD_SECONDS
            )
        }
    }

    @Test
    fun `各動きの関数が実際に宣言された周期で1周する`() {
        val clock = CrystalGalleryClock(animatorsEnabled = true)
        clock.advanceToFrame(0L)

        // 浮き沈み: 1/4周期で最大（+3dp）、半周期で0、1周期で0に戻る
        clock.advanceToFrame(nanosOfSeconds(CRYSTAL_FLOAT_PERIOD_SECONDS * 0.25))
        assertEquals(CRYSTAL_FLOAT_RANGE_DP / 2f, crystalDetailFloatOffsetDp(clock, stageScale = 1f), 0.01f)
        clock.advanceToFrame(nanosOfSeconds(CRYSTAL_FLOAT_PERIOD_SECONDS * 0.5))
        assertEquals(0f, crystalDetailFloatOffsetDp(clock, stageScale = 1f), 0.01f)
        clock.advanceToFrame(nanosOfSeconds(CRYSTAL_FLOAT_PERIOD_SECONDS * 0.75))
        assertEquals(-CRYSTAL_FLOAT_RANGE_DP / 2f, crystalDetailFloatOffsetDp(clock, stageScale = 1f), 0.01f)

        // 低い窓（stageScale = 0.5f）では浮き幅も半分に縮む
        assertEquals(-(CRYSTAL_FLOAT_RANGE_DP / 2f) * 0.5f, crystalDetailFloatOffsetDp(clock, stageScale = 0.5f), 0.01f)

        // 魔法陣: 外は時計回り（正）、内は逆回転（負）
        val magicClock = CrystalGalleryClock(animatorsEnabled = true)
        magicClock.advanceToFrame(0L)
        magicClock.advanceToFrame(nanosOfSeconds(CRYSTAL_MAGIC_OUTER_PERIOD_SECONDS * 0.5))
        assertEquals(180f, crystalMagicCircleAngles(magicClock).outerDegrees, 0.05f)
        assertTrue(crystalMagicCircleAngles(magicClock).innerDegrees < 0f)
    }

    @Test
    fun `ケースの区切りをまたいでも棚をよぎる斜めの帯がずれずに1本につながる`() {
        val clock = CrystalGalleryClock(animatorsEnabled = true)
        clock.advanceToFrame(0L)
        // 11秒周期の活動区間の中央（phase = 0.14）へ進める
        clock.advanceToFrame(nanosOfSeconds(CRYSTAL_SWEEP_PERIOD_SECONDS * 0.14))

        val monthY = 48f
        val monthH = 40f
        val row1Y = monthY + monthH
        val row1H = 76f
        val row2Y = row1Y + row1H
        val row2H = 86f

        val monthBand = crystalCaseSweepBand(clock, caseWidth = 340f, viewportHeight = 680f, segmentYInViewport = monthY, segmentHeight = monthH)
        val row1Band = crystalCaseSweepBand(clock, caseWidth = 340f, viewportHeight = 680f, segmentYInViewport = row1Y, segmentHeight = row1H)
        val row2Band = crystalCaseSweepBand(clock, caseWidth = 340f, viewportHeight = 680f, segmentYInViewport = row2Y, segmentHeight = row2H)

        assertNotNull(monthBand)
        assertNotNull(row1Band)
        assertNotNull(row2Band)
        assertEquals("Month下端とRow1上端で帯の中心が一致する", monthBand!!.bottomCenterX, row1Band!!.topCenterX, 0.001f)
        assertEquals("Row1下端とRow2上端で帯の中心が一致する", row1Band.bottomCenterX, row2Band!!.topCenterX, 0.001f)

        // 低い窓（240px）で額の高さが窓内（120px）でも窓超え（400px）でも、棚の下端と額の上端の中心座標が一致すること
        listOf(120f, 400f).forEach { detailHeight ->
            val shortRow = crystalCaseSweepBand(clock, caseWidth = 340f, viewportHeight = 240f, segmentYInViewport = 0f, segmentHeight = 76f)
            val detail = crystalCaseSweepBand(clock, caseWidth = 340f, viewportHeight = 240f, segmentYInViewport = 76f, segmentHeight = detailHeight)
            assertNotNull(shortRow)
            assertNotNull(detail)
            assertEquals(
                "額の高さ $detailHeight で棚下端と額上端の帯がずれている",
                shortRow!!.bottomCenterX,
                detail!!.topCenterX,
                0.001f
            )
        }
    }

    @Test
    fun `宝石の光の筋はピーク時点で腰付近の主の筋と細い副の筋がともに光り間に谷ができる`() {
        val clock = CrystalGalleryClock(animatorsEnabled = true)
        clock.advanceToFrame(0L)
        // 5.5秒周期の活動区間（0.24）の中央＝ピーク輝度のフレーム（progress = 0.5, intensity = 1.0）
        clock.advanceToFrame(nanosOfSeconds(CRYSTAL_STREAK_PERIOD_SECONDS * 0.12))

        val streak = crystalGemStreak(clock, phaseOffset = 0f)
        assertNotNull(streak)
        val blades = crystalGemStreakBlades(width = CRYSTAL_GEM_WIDTH, height = CRYSTAL_GEM_HEIGHT, streak = streak!!)
        assertEquals(2, blades.size)

        val (mainBlade, thinBlade) = blades
        val girdleY = 14f
        fun centerXAt(blade: CrystalStreakBlade, y: Float): Float =
            blade.topCenterX + (blade.bottomCenterX - blade.topCenterX) * (y / blade.height)
        fun totalAlphaAt(x: Float, y: Float): Float =
            blades.sumOf { it.alphaAt(x, y).toDouble() }.toFloat()

        val mainX = centerXAt(mainBlade, girdleY)
        val thinX = centerXAt(thinBlade, girdleY)
        val valleyX = ((mainX + mainBlade.halfWidth) + (thinX - thinBlade.halfWidth)) / 2f

        val mainAlpha = totalAlphaAt(mainX, girdleY)
        val thinAlpha = totalAlphaAt(thinX, girdleY)
        val valleyAlpha = totalAlphaAt(valleyX, girdleY)

        assertTrue("主の筋の中心が光っていない: $mainAlpha", mainAlpha > 0.6f)
        assertTrue("細い副の筋の中心が光っていない: $thinAlpha", thinAlpha > 0.25f)
        assertTrue("2本の筋の間に谷が無い: valley=$valleyAlpha, thin=$thinAlpha", valleyAlpha < thinAlpha * 0.2f)

        // 上端（テーブル y=4）や下端付近（y=34）でも細い副の筋が透明に潰れないこと
        assertEquals(thinBlade.peakAlpha, thinBlade.alphaAt(centerXAt(thinBlade, 4f), 4f), 0.001f)
        assertEquals(thinBlade.peakAlpha, thinBlade.alphaAt(centerXAt(thinBlade, 34f), 34f), 0.001f)
    }

    @Test
    fun `寸法と分野を固定して60フレーム進めても静止キャッシュの生成は初回1回だけで星と光の筋は変化する`() {
        val memo = CrystalGemCacheMemo<String>()
        val clock = CrystalGalleryClock(animatorsEnabled = true)
        val key = CrystalGemCacheKey(
            widthPx = 120f,
            heightPx = 109f,
            fields = listOf(NoteField.Technical, NoteField.Reflection),
            seamArgb = 0x80050E1DUL
        )
        val sparkleOffset = crystalStablePhase("2026-12-10.json", salt = 101)
        val streakOffset = crystalStablePhase("2026-12-10.json", salt = 202)

        // 初回描画（時刻 0）
        clock.advanceToFrame(0L)
        memo.getOrBuild(key) { "static-gem-paths" }
        assertEquals(1, memo.buildCount)

        val sparklesObserved = mutableSetOf<Int>()
        val streaksObserved = mutableSetOf<Int>()

        // 5.5秒全体を覆うよう60フレーム（1フレームあたり100ms）進める
        for (frame in 1..60) {
            clock.advanceToFrame(nanosOfSeconds(frame * 0.1))
            memo.getOrBuild(key) { "static-gem-paths" }
            val s0 = (crystalShelfSparkleIntensity(clock, sparkleOffset, 0) * 1000f).toInt()
            val st = ((crystalGemStreak(clock, streakOffset)?.progress ?: -1f) * 1000f).toInt()
            sparklesObserved += s0
            streaksObserved += st
        }

        // 初回描画の後の固定パス生成は0回（合計1回のまま）
        assertEquals(1, memo.buildCount)
        assertTrue("60フレームの間に星の状態が変化していない", sparklesObserved.size > 5)
        assertTrue("60フレームの間に光の筋の状態が変化していない", streaksObserved.size > 5)

        // 寸法か分野が変わったときだけ再生成される
        memo.getOrBuild(key.copy(widthPx = 240f)) { "resized-gem-paths" }
        assertEquals(2, memo.buildCount)
    }

    @Test
    fun `展示室の時計は結晶が1件以上読み込まれた状態でのみ起動条件を満たす`() {
        val sample = Crystal(
            createdAt = 1_700_000_000_000L,
            sentence = "結晶の1文。",
            sources = listOf(CrystalSource("a.md", "a", "断片")),
            fileName = "a.json"
        )
        assertFalse(crystalGalleryShouldRunClock(CrystalLogState.NotLoaded))
        assertFalse(crystalGalleryShouldRunClock(CrystalLogState.Loading))
        assertFalse(crystalGalleryShouldRunClock(CrystalLogState.Loaded(emptyList())))
        assertTrue(crystalGalleryShouldRunClock(CrystalLogState.Loaded(listOf(sample))))
    }

    @Test
    fun `宝石ごとの位相はファイル名に対して安定し、別ファイルや用途間で散る`() {
        val first = crystalStablePhase("2026-12-10_a.json", salt = 1)
        val repeated = crystalStablePhase("2026-12-10_a.json", salt = 1)
        val otherSalt = crystalStablePhase("2026-12-10_a.json", salt = 2)
        val otherFile = crystalStablePhase("2026-12-09_b.json", salt = 1)

        assertEquals(first, repeated, 0f)
        assertTrue(first in 0f..<1f)
        assertTrue(otherSalt in 0f..<1f)
        assertTrue(otherFile in 0f..<1f)
        assertNotEquals(first, otherSalt)
        assertNotEquals(first, otherFile)
    }
}
