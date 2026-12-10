package com.example.newproject.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.ui.screen.rememberCrystalGalleryClock
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import org.junit.Assert.assertEquals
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
