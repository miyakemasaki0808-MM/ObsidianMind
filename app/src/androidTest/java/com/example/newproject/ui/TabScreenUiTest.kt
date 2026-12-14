package com.example.newproject.ui

import android.os.Build
import android.view.View
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.ui.component.BottomBarCover
import com.example.newproject.ui.component.LocalBottomBarCover
import com.example.newproject.ui.component.ScrollingTabScreen
import com.example.newproject.ui.theme.AppTheme
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 触るタブの骨組み（→ system/theme_and_ui_refactor.md 判断8）。 */
@RunWith(AndroidJUnit4::class)
class TabScreenUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** 隠れた項目が押せると、見えていないノートが開いたり、設定が気づかないうちに切り替わったりする。 */
    @Test
    fun 上の題名の帯と下の端に隠れた項目は押せず_そこから送り始められ_見えている項目は押せる() {
        val pressed = mutableListOf<Int>()
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                val cover = BottomBarCover().apply {
                    barHeight = with(LocalDensity.current) { COVER.roundToPx() }
                    shown = true
                }
                CompositionLocalProvider(LocalBottomBarCover provides cover) {
                    Box(modifier = Modifier.requiredSize(width = 360.dp, height = 640.dp).testTag(SCREEN)) {
                        ScrollingTabScreen(title = "題名") {
                            repeat(40) { Text("項目$it", modifier = Modifier.fillMaxWidth().height(40.dp).clickable { pressed += it }) }
                        }
                    }
                }
            }
        }
        val screen = composeRule.onNodeWithTag(SCREEN)
        fun tapAt(fromTop: Float) {
            screen.performTouchInput { click(Offset(width / 2f, fromTop)) }
            composeRule.waitForIdle()
        }
        fun dragUpFrom(fromTop: Float) {
            screen.performTouchInput {
                down(Offset(width / 2f, fromTop))
                repeat(10) { moveBy(Offset(0f, -height / 20f)) }
                up()
            }
            composeRule.waitForIdle()
        }
        val height = screen.fetchSemanticsNode().size.height.toFloat()
        val unit = composeRule.density.density

        // 下の端（溶けきった所）は押せず、そこから送り始められる。
        tapAt(height - 8 * unit)
        assertEquals("下の端に隠れた項目が押せた", emptyList<Int>(), pressed)
        dragUpFrom(height - 8 * unit)
        tapAt(height / 2)
        assertEquals("見えている項目が押せない", 1, pressed.size)
        assertTrue("下の端から送り始められない（押せたのは項目${pressed.single()}）", pressed.single() > height / 2 / (40 * unit))

        // 題名が流れ去って帯が出た後は、帯の後ろの項目が押せない。
        pressed.clear()
        tapAt(10 * unit)
        assertEquals("題名の帯に隠れた項目が押せた", emptyList<Int>(), pressed)

        // 帯の上からも送れる。先頭まで戻すと帯が消えるが、消えていく途中はまだ隠れているので押せない。
        repeat(6) {
            composeRule.mainClock.autoAdvance = false
            screen.performTouchInput {
                down(Offset(width / 2f, 10 * unit))
                repeat(10) { moveBy(Offset(0f, height / 12f)) }
                up()
            }
            repeat(3) { composeRule.mainClock.advanceTimeByFrame() }
            screen.performTouchInput { click(Offset(width / 2f, 10 * unit)) }
            composeRule.mainClock.autoAdvance = true
            composeRule.waitForIdle()
            assertEquals("消えていく帯に隠れた項目が押せた", emptyList<Int>(), pressed)
        }
        composeRule.onNodeWithText("題名").assertIsDisplayed()
    }

    /** 帯と一緒に指の行き先が無くなると、先頭へ戻す途中で送りが止まり、指を置き直さないと戻れない。 */
    @Test
    fun 題名の帯の上から戻す途中で帯が消えても_同じ指と慣性で先頭まで送れる() {
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                Box(modifier = Modifier.requiredSize(width = 360.dp, height = 640.dp).testTag(SCREEN)) {
                    ScrollingTabScreen(title = "題名") { repeat(40) { Text("項目$it", modifier = Modifier.fillMaxWidth().height(40.dp)) } }
                }
            }
        }
        val screen = composeRule.onNodeWithTag(SCREEN)
        val unit = composeRule.density.density
        val title = composeRule.onNodeWithText("題名")
        val top = title.fetchSemanticsNode().positionInRoot.y
        fun shift() = top - title.fetchSemanticsNode().positionInRoot.y
        fun sendAway() {
            screen.performTouchInput {
                down(Offset(width / 2f, height * 0.8f))
                repeat(10) {
                    advanceEventTime(50)
                    moveBy(Offset(0f, -22 * unit))
                }
                // 止めてから離す。慣性を残さない。
                advanceEventTime(500)
                up()
            }
            composeRule.waitForIdle()
            assertTrue("帯が出る所まで送れていない（${shift()}px）", shift() > 100 * unit)
        }

        sendAway()
        screen.performTouchInput { down(Offset(width / 2f, 10 * unit)) }
        // 先頭まで 44dp より近づけて帯を消し、消え終わってから同じ指で残りを引く。
        repeat(40) {
            if (shift() > 30 * unit) screen.performTouchInput { moveBy(Offset(0f, 10 * unit)) }
            composeRule.waitForIdle()
        }
        composeRule.mainClock.advanceTimeBy(500)
        screen.performTouchInput { repeat(8) { moveBy(Offset(0f, 10 * unit)) } }
        composeRule.waitForIdle()
        screen.performTouchInput { up() }
        composeRule.waitForIdle()
        assertEquals("同じ指で先頭まで戻らない", 0f, shift(), 1f)

        sendAway()
        screen.performTouchInput { swipe(Offset(width / 2f, 10 * unit), Offset(width / 2f, 110 * unit), durationMillis = 50) }
        composeRule.waitForIdle()
        assertEquals("払った慣性が先頭まで続かない", 0f, shift(), 1f)
    }

    /** キーボードで残りが低くなった窓でも帯が出ると、打っている欄が帯の下に隠れ、何を打っているか見えない。 */
    @Test
    fun キーボードで残りが低い窓では_題名の帯を出さず後ろを隠さない() {
        assumeTrue("Insets の注入は API 30 以上でだけ Compose へ届く", Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
        val pressed = mutableListOf<Int>()
        lateinit var view: View
        composeRule.setContent {
            view = LocalView.current
            AppTheme(darkTheme = false) {
                Box(modifier = Modifier.requiredSize(width = 640.dp, height = 360.dp).testTag(SCREEN)) {
                    ScrollingTabScreen(title = "題名") {
                        repeat(40) { Text("項目$it", modifier = Modifier.fillMaxWidth().height(40.dp).clickable { pressed += it }) }
                    }
                }
            }
        }
        val screen = composeRule.onNodeWithTag(SCREEN)
        val unit = composeRule.density.density
        fun pressedAtTopWith(keyboardDp: Int): Boolean {
            composeRule.runOnUiThread {
                val insets = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, (keyboardDp * unit).roundToInt())).build()
                ViewCompat.dispatchApplyWindowInsets(view, insets)
            }
            composeRule.waitForIdle()
            pressed.clear()
            screen.performTouchInput { click(Offset(width / 2f, 20 * unit)) }
            composeRule.waitForIdle()
            return pressed.isNotEmpty()
        }
        screen.performTouchInput {
            down(Offset(width / 2f, height * 0.9f))
            repeat(10) { moveBy(Offset(0f, -height / 13f)) }
            up()
        }
        composeRule.waitForIdle()
        assertFalse("キーボードの無い窓で帯が出ていない", pressedAtTopWith(0))
        assertTrue("残りが低い窓で帯が出て、後ろを隠した", pressedAtTopWith(220))
        assertFalse("キーボードをしまっても帯が戻らない", pressedAtTopWith(0))
    }

    private companion object {
        const val SCREEN = "タブの画面"
        val COVER = 80.dp
    }
}
