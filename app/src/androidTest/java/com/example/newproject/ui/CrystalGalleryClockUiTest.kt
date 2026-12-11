package com.example.newproject.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.model.NoteField
import com.example.newproject.ui.screen.CrystalGem
import com.example.newproject.ui.screen.CrystalNightGemShades
import com.example.newproject.ui.screen.GemSparkleKind
import com.example.newproject.ui.screen.rememberCrystalGalleryClock
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import org.junit.Assert.assertEquals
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

    internal class TestLifecycle(initial: Lifecycle.State) : LifecycleOwner {
        private val registry = LifecycleRegistry(this).apply { currentState = initial }
        override val lifecycle: Lifecycle get() = registry
        fun handle(event: Lifecycle.Event) {
            registry.handleLifecycleEvent(event)
        }
    }

    internal class ManualFrameDriver {
        private var waiter: CancellableContinuation<Long>? = null

        suspend fun awaitFrame(onFrame: (Long) -> Unit) {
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
