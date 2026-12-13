package com.example.newproject.ui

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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.ui.component.BottomBarCover
import com.example.newproject.ui.component.LocalBottomBarCover
import com.example.newproject.ui.component.ScrollingTabScreen
import com.example.newproject.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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
    }

    private companion object {
        const val SCREEN = "タブの画面"
        val COVER = 80.dp
    }
}
