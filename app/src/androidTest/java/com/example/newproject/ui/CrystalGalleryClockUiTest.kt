package com.example.newproject.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.model.Crystal
import com.example.newproject.model.CrystalSource
import com.example.newproject.model.NoteField
import com.example.newproject.model.state.CrystalLogState
import com.example.newproject.ui.screen.CrystalGem
import com.example.newproject.ui.screen.CrystalListScreenContent
import com.example.newproject.ui.screen.CrystalNightGemShades
import com.example.newproject.ui.screen.GemSparkleKind
import com.example.newproject.ui.screen.rememberCrystalGalleryClock
import com.example.newproject.ui.theme.AppTheme
import com.example.newproject.ui.theme.CrystalNightGround
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 結晶の展示室 区切り2の単一時計と Compose ライフサイクル・表示状態の接続テスト（→ features/crystal_gallery.md §5.7）。 */
@RunWith(AndroidJUnit4::class)
class CrystalGalleryClockUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    /**
     * Compose のテスト時計を手動にし、フレームを配らず再コンポーズも挟まずに `ON_STOP → ON_START` を通しても、
     * 60秒後の最初のフレームで非表示時間が時計に加わらず、次のフレームから差分だけ進むこと。
     */
    @Test
    fun フレームを配らずに停止と再開を通しても_60秒後の最初のフレームで時計が跳ばない() {
        composeRule.mainClock.autoAdvance = false
        val frameDriver = ManualFrameDriver()
        lateinit var testOwner: TestLifecycle
        var capturedClock: CrystalGalleryClock? = null

        composeRule.runOnUiThread {
            testOwner = TestLifecycle(Lifecycle.State.RESUMED)
        }
        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides testOwner) {
                val (clock, _) = rememberCrystalGalleryClock(
                    areAnimatorsEnabled = { true },
                    awaitFrameNanos = frameDriver::awaitFrame
                )
                capturedClock = clock
            }
        }
        composeRule.mainClock.advanceTimeByFrame()

        composeRule.runOnUiThread {
            frameDriver.dispatch(1_000_000_000L)
            frameDriver.dispatch(2_500_000_000L)
        }
        assertEquals(1.5f, capturedClock!!.seconds(), 0.0001f)

        // フレームも再コンポーズも一切挟まずに停止と再開を連続で流す。
        composeRule.runOnUiThread {
            testOwner.handle(Lifecycle.Event.ON_PAUSE)
            testOwner.handle(Lifecycle.Event.ON_STOP)
            testOwner.handle(Lifecycle.Event.ON_START)
            testOwner.handle(Lifecycle.Event.ON_RESUME)
        }

        // 停止前の最後の時刻（2.5秒）から60秒後の最初のフレームを配っても経過秒は1.5秒のまま。
        composeRule.runOnUiThread {
            frameDriver.dispatch(62_500_000_000L)
        }
        assertEquals(1.5f, capturedClock!!.seconds(), 0.0001f)

        // 次のフレーム（+0.4秒）から差分だけ進む。
        composeRule.runOnUiThread {
            frameDriver.dispatch(62_900_000_000L)
        }
        assertEquals(1.9f, capturedClock!!.seconds(), 0.0001f)
    }

    /**
     * 実際の [CrystalGem] で寸法と分野を固定して60フレーム進めたとき、
     * 初回描画の後は静止パスの生成が0回（合計1回）であり、その間に星と光の筋の状態が変化すること。
     */
    @Test
    fun 実際のCrystalGemで60フレーム進めても静止パスの生成は初回のみで星と光の筋は変化する() {
        composeRule.mainClock.autoAdvance = false
        val frameDriver = ManualFrameDriver()
        var staticBuilds = 0
        val drawnSparkles = mutableSetOf<Int>()
        val drawnStreaks = mutableSetOf<Int>()

        composeRule.setContent {
            val (_, readClock) = rememberCrystalGalleryClock(
                areAnimatorsEnabled = { true },
                awaitFrameNanos = frameDriver::awaitFrame
            )
            CrystalGem(
                fields = listOf(NoteField.Technical, NoteField.Reflection),
                shades = CrystalNightGemShades,
                seam = Color(0x80050E1D),
                width = 40.dp,
                sparkleKind = GemSparkleKind.Shelf,
                phaseKey = "2026-12-10.json",
                readClock = readClock,
                onStaticPathsBuilt = { staticBuilds++ },
                onDynamicDrawn = { sparkle, streak ->
                    drawnSparkles += (sparkle * 1000f).toInt()
                    drawnStreaks += (streak * 1000f).toInt()
                }
            )
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        assertEquals("初回描画で静止パスが1回だけ作られる", 1, staticBuilds)

        composeRule.runOnUiThread { frameDriver.dispatch(0L) }
        drawnSparkles.clear()
        drawnStreaks.clear()

        for (frame in 1..60) {
            composeRule.runOnUiThread {
                frameDriver.dispatch(frame * 100_000_000L)
            }
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.waitForIdle()
        }

        assertEquals("60フレーム進めても静止パスの追加生成は0回", 1, staticBuilds)
        assertTrue("描画された星の状態が60フレームの間で変化する", drawnSparkles.size > 5)
        assertTrue("描画された光の筋の状態が60フレームの間で変化する", drawnStreaks.size > 5)
    }

    /**
     * 2分野の宝石（幅120dp）を光の筋ピーク時刻で固定したとき、
     * 中央の境界線が白く塗りつぶされず暗い線として残り、同時に細い副の筋の中心が谷より明るいこと。
     */
    @Test
    fun 光の筋のピークでも2分野の中央境界線が白く消えず_細い副の筋が谷より明るい() {
        val phaseKey = "2026-12-10.json"
        val streakOffset = crystalStablePhase(phaseKey, salt = 202)
        val peakPhase = ((0.12f - streakOffset) + 1f) % 1f
        val peakNanos = (peakPhase.toDouble() * CRYSTAL_STREAK_PERIOD_SECONDS * 1_000_000_000.0).toLong()
        val fixedClock = CrystalGalleryClock(animatorsEnabled = true).apply {
            advanceToFrame(0L)
            advanceToFrame(peakNanos)
        }
        val streak = crystalGemStreak(fixedClock, streakOffset)
        assertNotNull(streak)

        composeRule.setContent {
            Box(modifier = Modifier.background(CrystalNightGround)) {
                CrystalGem(
                    fields = listOf(NoteField.Technical, NoteField.Reflection),
                    shades = CrystalNightGemShades,
                    seam = CrystalNightGround.copy(alpha = 0.45f),
                    width = 120.dp,
                    sparkleKind = GemSparkleKind.None,
                    phaseKey = phaseKey,
                    readClock = { fixedClock },
                    modifier = Modifier.testTag("two-field-gem")
                )
            }
        }
        composeRule.waitForIdle()

        val bitmap = composeRule.onNodeWithTag("two-field-gem").captureToImage().asAndroidBitmap()
        fun brightness(pixel: Int): Int =
            android.graphics.Color.red(pixel) + android.graphics.Color.green(pixel) + android.graphics.Color.blue(pixel)

        // 中央の境界線: 白（765）に潰れず、45%の暗い継ぎ目が効いた中間の暗さを保つこと
        val seamPixel = bitmap.getPixel(bitmap.width / 2, bitmap.height / 2)
        val seamMaxChannel = maxOf(
            android.graphics.Color.red(seamPixel),
            android.graphics.Color.green(seamPixel),
            android.graphics.Color.blue(seamPixel)
        )
        assertTrue(
            "中央の境界線が白く塗りつぶされています: #${Integer.toHexString(seamPixel)}",
            seamMaxChannel < 220
        )

        // 腰付近で細い副の筋の中心が谷より明るいこと
        val blades = crystalGemStreakBlades(bitmap.width.toFloat(), bitmap.height.toFloat(), streak!!)
        val (mainBlade, thinBlade) = blades
        val girdleY = (bitmap.height * (14f / CRYSTAL_GEM_HEIGHT)).toInt().coerceIn(0, bitmap.height - 1)
        fun centerXAt(blade: CrystalStreakBlade, y: Float): Float =
            blade.topCenterX + (blade.bottomCenterX - blade.topCenterX) * (y / blade.height)
        val mainX = centerXAt(mainBlade, girdleY.toFloat())
        val thinX = centerXAt(thinBlade, girdleY.toFloat())
        val valleyX = (((mainX + mainBlade.halfWidth) + (thinX - thinBlade.halfWidth)) / 2f).toInt().coerceIn(0, bitmap.width - 1)
        val thinPixelX = thinX.toInt().coerceIn(0, bitmap.width - 1)

        val thinBrightness = brightness(bitmap.getPixel(thinPixelX, girdleY))
        val valleyBrightness = brightness(bitmap.getPixel(valleyX, girdleY))
        assertTrue(
            "細い副の筋（$thinBrightness）が谷（$valleyBrightness）より明るくありません",
            thinBrightness > valleyBrightness
        )
    }

    /**
     * 空一覧では展示室の時計へのフレーム要求・配信が0回であり、
     * 1件追加すると時計が進行し、再び空一覧になると配信が止まること。
     */
    @Test
    fun 空一覧ではフレームを要求せず_1件追加すると進行し_再び空になると止まる() {
        composeRule.mainClock.autoAdvance = false
        val frameDriver = ManualFrameDriver()
        val sample = Crystal(
            createdAt = 1_700_000_000_000L,
            sentence = "結晶の1文。",
            sources = listOf(CrystalSource("a.md", "a", "断片")),
            fileName = "a.json"
        )
        var logState by mutableStateOf<CrystalLogState>(CrystalLogState.Loaded(emptyList()))
        var activeClock: CrystalGalleryClock? = null

        composeRule.setContent {
            AppTheme(darkTheme = false) {
                CrystalListScreenContent(
                    state = logState,
                    knownNotes = emptyMap(),
                    noteFields = emptyMap(),
                    justFormed = emptySet(),
                    onLoad = {},
                    onFormationShown = {},
                    onOpenSource = {},
                    onBack = {},
                    areAnimatorsEnabled = { true },
                    awaitFrameNanos = frameDriver::awaitFrame,
                    onClockBound = { activeClock = it }
                )
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()

        // 空一覧では時計が組まれず、フレーム要求も配信も0回
        assertNull(activeClock)
        assertEquals(0, frameDriver.requestCount)
        assertFalse(frameDriver.hasPendingWaiter)

        // 1件追加すると時計が起動して進行する
        logState = CrystalLogState.Loaded(listOf(sample))
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        assertTrue(frameDriver.hasPendingWaiter)
        composeRule.runOnUiThread {
            assertTrue(frameDriver.dispatch(1_000_000_000L))
            assertTrue(frameDriver.dispatch(2_200_000_000L))
        }
        assertEquals(1.2f, activeClock!!.seconds(), 0.0001f)

        // 再び空一覧に戻すと時計が破棄され、フレーム配信が止まる
        logState = CrystalLogState.Loaded(emptyList())
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.waitForIdle()
        assertNull(activeClock)
        assertFalse(frameDriver.hasPendingWaiter)
        composeRule.runOnUiThread {
            assertFalse(frameDriver.dispatch(3_000_000_000L))
        }
    }

    /**
     * 同じ Composition を維持して `LocalLifecycleOwner` を `CREATED` から既存の `RESUMED` へ差し替えても、
     * 監視登録時に開始条件が同期されてフレーム待ちが成立し、停止時は進まないこと。
     */
    @Test
    fun ライフサイクル所有者をCREATEDからRESUMEDへ差し替えるとフレーム待ちが始まり停止時は進まない() {
        composeRule.mainClock.autoAdvance = false
        val frameDriver = ManualFrameDriver()
        lateinit var stoppedOwner: TestLifecycle
        lateinit var resumedOwner: TestLifecycle
        lateinit var currentOwner: androidx.compose.runtime.MutableState<LifecycleOwner>
        var capturedClock: CrystalGalleryClock? = null

        composeRule.runOnUiThread {
            stoppedOwner = TestLifecycle(Lifecycle.State.CREATED)
            resumedOwner = TestLifecycle(Lifecycle.State.RESUMED)
            currentOwner = mutableStateOf(stoppedOwner)
        }
        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides currentOwner.value) {
                val (clock, _) = rememberCrystalGalleryClock(
                    areAnimatorsEnabled = { true },
                    awaitFrameNanos = frameDriver::awaitFrame
                )
                capturedClock = clock
            }
        }
        repeat(4) { composeRule.mainClock.advanceTimeByFrame() }
        assertFalse("CREATED の間はフレーム待ちしない", frameDriver.hasPendingWaiter)
        assertEquals(0f, capturedClock!!.seconds(), 0f)

        composeRule.runOnUiThread { currentOwner.value = resumedOwner }
        repeat(4) { composeRule.mainClock.advanceTimeByFrame() }
        assertTrue("RESUMED の所有者へ差し替えるとフレーム待ちが成立する", frameDriver.hasPendingWaiter)
        composeRule.runOnUiThread {
            assertTrue(frameDriver.dispatch(1_000_000_000L))
            assertTrue(frameDriver.dispatch(1_500_000_000L))
        }
        assertEquals(0.5f, capturedClock!!.seconds(), 0.0001f)
    }

    /**
     * 時計生成時はアニメーション無効で、監視登録時から有効になった場合も
     * 開始条件が同期されてフレーム待ちが成立し、無効へ戻すと進まないこと。
     */
    @Test
    fun 時計生成時は無効で監視登録時から有効になってもフレーム待ちが始まり無効時は進まない() {
        composeRule.mainClock.autoAdvance = false
        val frameDriver = ManualFrameDriver()
        lateinit var owner: TestLifecycle
        var readCount = 0
        var enabledAfterInit = true
        var capturedClock: CrystalGalleryClock? = null

        composeRule.runOnUiThread {
            owner = TestLifecycle(Lifecycle.State.RESUMED)
        }
        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                val (clock, _) = rememberCrystalGalleryClock(
                    areAnimatorsEnabled = {
                        readCount++
                        // 初回（時計生成時）は無効、監視登録時以降は enabledAfterInit を返す
                        if (readCount == 1) false else enabledAfterInit
                    },
                    awaitFrameNanos = frameDriver::awaitFrame
                )
                capturedClock = clock
            }
        }
        repeat(4) { composeRule.mainClock.advanceTimeByFrame() }
        assertTrue("監視登録時の有効化が開始条件へ同期されフレーム待ちが成立する", frameDriver.hasPendingWaiter)
        composeRule.runOnUiThread {
            assertTrue(frameDriver.dispatch(1_000_000_000L))
            assertTrue(frameDriver.dispatch(1_800_000_000L))
        }
        assertEquals(0.8f, capturedClock!!.seconds(), 0.0001f)

        // 無効へ戻して ON_RESUME を流すとフレーム待ちが止まり時刻も 0f に戻る
        enabledAfterInit = false
        composeRule.runOnUiThread { owner.handle(Lifecycle.Event.ON_PAUSE); owner.handle(Lifecycle.Event.ON_RESUME) }
        repeat(4) { composeRule.mainClock.advanceTimeByFrame() }
        assertFalse("アニメーション無効時はフレーム待ちしない", frameDriver.hasPendingWaiter)
        assertEquals(0f, capturedClock!!.seconds(), 0f)
    }

    internal class TestLifecycle(initial: Lifecycle.State) : LifecycleOwner {
        private val registry = LifecycleRegistry(this).apply { currentState = initial }
        override val lifecycle: Lifecycle get() = registry
        fun handle(event: Lifecycle.Event) {
            registry.handleLifecycleEvent(event)
        }
    }

    internal class ManualFrameDriver {
        private var waiter: CancellableContinuation<Long>? = null
        var requestCount: Int = 0
            private set
        val hasPendingWaiter: Boolean
            get() = waiter != null

        suspend fun awaitFrame(onFrame: (Long) -> Unit) {
            requestCount++
            val nanos = suspendCancellableCoroutine<Long> { cont ->
                waiter = cont
                cont.invokeOnCancellation {
                    if (waiter === cont) waiter = null
                }
            }
            onFrame(nanos)
        }

        fun dispatch(frameNanos: Long): Boolean {
            val cont = waiter ?: return false
            waiter = null
            cont.resume(frameNanos)
            return true
        }
    }
}
