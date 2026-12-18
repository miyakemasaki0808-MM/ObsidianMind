package com.example.newproject.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.ui.component.CapsuleSwitch
import com.example.newproject.ui.component.SegmentedSwitch
import com.example.newproject.ui.theme.AccentSurface
import com.example.newproject.ui.theme.AppTheme
import com.example.newproject.ui.theme.ControlOff
import com.example.newproject.ui.theme.OnAccentSurface
import com.example.newproject.ui.theme.SegmentThumb
import com.example.newproject.ui.theme.SegmentTray
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 触る画面の部品の、描かれた画素でしか見えないことを固定する（→ system/theme_and_ui_refactor.md 判断9）。
 * 選んだ側を示す面が別の側や溝の外に出ても、選択の状態は正しいままなので、状態を見る検査では気づけない。
 */
@RunWith(AndroidJUnit4::class)
class ListPartsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var direction by mutableStateOf(LayoutDirection.Ltr)
    private var second by mutableStateOf(false)

    @Test
    fun 切り替えの明るい面は_左右どちらの並びでも選んだ側にある() {
        var thumb = Color.Unspecified
        var tray = Color.Unspecified
        show {
            thumb = SegmentThumb
            tray = SegmentTray
            SegmentedSwitch(listOf("一", "二"), if (second) 1 else 0, {}, Modifier.width(300.dp))
        }

        eachState { name, startSide ->
            assertEquals("$name 選んだ側", thumb, pixelAt(if (startSide) 0.06f else 0.94f))
            assertEquals("$name 選んでいない側", tray, pixelAt(if (startSide) 0.94f else 0.06f))
        }
    }

    @Test
    fun スイッチのつまみは_左右どちらの並びでも溝の中の正しい端にある() {
        val on = arrayOf(Color.Unspecified, Color.Unspecified)
        val off = arrayOf(Color.White, Color.Unspecified)
        show {
            on[0] = OnAccentSurface
            on[1] = AccentSurface
            off[1] = ControlOff
            CapsuleSwitch(checked = second)
        }

        eachState { name, startSide ->
            val (thumb, track) = if (second) on else off
            assertEquals("$name つまみ", thumb, pixelAt(if (startSide) 0.3f else 0.7f))
            assertEquals("$name 溝", track, pixelAt(if (startSide) 0.8f else 0.2f))
        }
    }

    /** 並びと状態の4通りで、つまみが画面の左の端にあるはずかどうかを渡す。 */
    private fun eachState(check: (name: String, leftSide: Boolean) -> Unit) {
        LayoutDirection.entries.forEach { nextDirection ->
            listOf(false, true).forEach { nextSecond ->
                composeRule.runOnIdle {
                    direction = nextDirection
                    second = nextSecond
                }
                composeRule.waitForIdle()
                check("$nextDirection・${if (nextSecond) "2つ目" else "1つ目"}", (nextDirection == LayoutDirection.Ltr) != nextSecond)
            }
        }
    }

    private fun pixelAt(horizontal: Float): Color {
        val pixels = composeRule.onNodeWithTag(PART).captureToImage().toPixelMap()
        return pixels[(pixels.width * horizontal).toInt(), pixels.height / 2]
    }

    private fun show(content: @Composable () -> Unit) {
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                CompositionLocalProvider(LocalLayoutDirection provides direction) { Box(Modifier.testTag(PART)) { content() } }
            }
        }
    }

    private companion object {
        const val PART = "部品"
    }
}
