package com.example.newproject.ui

import androidx.compose.ui.unit.dp
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.After
import org.junit.Assert.assertNotEquals
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.window.Dialog
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.ui.component.AppButton
import com.example.newproject.ui.component.IconPill
import com.example.newproject.ui.icon.AppIcons
import com.example.newproject.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 押すと縮む部品（→ system/theme_and_ui_refactor.md 判断10）。 */
@RunWith(AndroidJUnit4::class)
class PressFeedbackUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** キーボードで操作する状態は端末全体に残る。戻さないと、後に流れるテストでフォーカスを外しても外れない。 */
    @After
    fun backToTouchMode() = InstrumentationRegistry.getInstrumentation().setInTouchMode(true)

    /** 押せる範囲まで縮むと、端を押した指が範囲の外に出て、押したのに何も起きない。 */
    @Test
    fun 端を長めに押しても_縮んだせいで押下が取り消されない() {
        var buttons = 0
        var pills = 0
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                Column {
                    AppButton(onClick = { buttons++ }, modifier = Modifier.fillMaxWidth()) { Text("ひらく") }
                    IconPill(icon = AppIcons.Memo, contentDescription = "余白メモ") { pills++ }
                }
            }
        }
        listOf(composeRule.onNodeWithText("ひらく"), composeRule.onNodeWithContentDescription("余白メモ")).forEach { node ->
            node.performTouchInput { down(Offset(1f, center.y)) }
            composeRule.mainClock.advanceTimeBy(300)
            node.performTouchInput {
                moveBy(Offset(0f, 1f))
                up()
            }
            composeRule.waitForIdle()
        }
        assertEquals(1 to 1, buttons to pills)
    }

    /** 押したままフォーカスを移すと、離した知らせは移った先へ行く。縮んだまま残ると、どれを操作しているか分からない。 */
    @OptIn(ExperimentalComposeUiApi::class, ExperimentalTestApi::class)
    @Test
    fun Enterを押したままフォーカスを移すと_元のボタンは戻り_移った先にだけ印が付く() {
        val first = FocusRequester()
        val second = FocusRequester()
        lateinit var input: InputModeManager
        composeRule.setContent {
            input = LocalInputModeManager.current
            AppTheme(darkTheme = false) {
                Column {
                    AppButton(onClick = {}, modifier = Modifier.fillMaxWidth().focusRequester(first).testTag("元")) {}
                    AppButton(onClick = {}, modifier = Modifier.fillMaxWidth().focusRequester(second).testTag("先")) {}
                }
            }
        }
        // 左の端（縮むと面が無くなる所）と、フォーカスの縁が通る上の端。
        fun look(tag: String) = composeRule.onNodeWithTag(tag).captureToImage().toPixelMap().let { it[it.width / 100, it.height / 2] to it[it.width / 4, (it.height - with(composeRule.density) { 40.dp.roundToPx() }) / 2 + 1] }
        val resting = look("元")
        composeRule.runOnIdle {
            input.requestInputMode(InputMode.Keyboard)
            first.requestFocus()
        }
        composeRule.waitForIdle()
        // フォーカスの印だけでも色は変わる。縮んだことは、印の付いた姿と比べる。
        val focused = look("元")
        composeRule.onNodeWithTag("元").performKeyInput { keyDown(Key.Enter) }
        composeRule.waitForIdle()
        assertNotEquals("押している間に縮んでいない", focused.first, look("元").first)
        composeRule.runOnIdle { second.requestFocus() }
        composeRule.onNodeWithTag("先").performKeyInput { keyUp(Key.Enter) }
        composeRule.waitForIdle()
        assertEquals("元のボタンが戻っていない", resting, look("元"))
        assertNotEquals("移った先にフォーカスの印が無い", resting.second, look("先").second)

        composeRule.runOnIdle { first.requestFocus() }
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithTag("元").performKeyInput {
            keyDown(Key.Enter)
            keyUp(Key.Enter)
        }
        composeRule.mainClock.advanceTimeBy(96)
        assertNotEquals("戻ってもう一度押したのに縮まない", focused.first, look("元").first)
        composeRule.mainClock.autoAdvance = true
    }

    /** 全画面の ✕ と ✎ が当たる。移った先が押されると、選び直しただけで全画面を抜けたりシートが開いたりする。 */
    @OptIn(ExperimentalComposeUiApi::class, ExperimentalTestApi::class)
    @Test
    fun Enterを押したまま隣の丸へ移って離しても_どちらも押されない() {
        val pressed = mutableListOf<String>()
        lateinit var input: InputModeManager
        val focus = mapOf("左" to FocusRequester(), "右" to FocusRequester())
        composeRule.setContent {
            input = LocalInputModeManager.current
            AppTheme(darkTheme = false) {
                Column {
                    focus.forEach { (name, requester) ->
                        IconPill(icon = AppIcons.Memo, contentDescription = name, modifier = Modifier.focusRequester(requester)) { pressed += name }
                    }
                }
            }
        }
        composeRule.runOnIdle { input.requestInputMode(InputMode.Keyboard) }
        listOf("左" to "右", "右" to "左").forEach { (from, to) ->
            pressed.clear()
            composeRule.runOnIdle { focus.getValue(from).requestFocus() }
            composeRule.onNodeWithContentDescription(from).performKeyInput { keyDown(Key.Enter) }
            composeRule.runOnIdle { focus.getValue(to).requestFocus() }
            composeRule.onNodeWithContentDescription(to).assertIsFocused()
            composeRule.onNodeWithContentDescription(to).performKeyInput { keyUp(Key.Enter) }
            composeRule.waitForIdle()
            assertEquals("$from で押して $to で離した", emptyList<String>(), pressed)

            composeRule.onNodeWithContentDescription(to).performKeyInput { pressKey(Key.Enter) }
            composeRule.runOnIdle { focus.getValue(from).requestFocus() }
            composeRule.onNodeWithContentDescription(from).performKeyInput { pressKey(Key.Enter) }
            composeRule.waitForIdle()
            assertEquals("押し直したのに1回ずつ働かない", listOf(to, from), pressed)
        }
    }

    /** 通知シェードなどへ移って離すと、離した知らせもフォーカスが外れた知らせも届かない。縮んだまま残ると、押されているように見える。 */
    @OptIn(ExperimentalComposeUiApi::class, ExperimentalTestApi::class)
    @Test
    fun Enterを押したまま別の窓へ移ると_戻ったときには元の大きさで_押されていない() {
        var clicks = 0
        var otherWindow by mutableStateOf(false)
        val focus = FocusRequester()
        lateinit var input: InputModeManager
        lateinit var window: WindowInfo
        composeRule.setContent {
            input = LocalInputModeManager.current
            window = LocalWindowInfo.current
            AppTheme(darkTheme = false) {
                IconPill(icon = AppIcons.Memo, contentDescription = "丸", modifier = Modifier.focusRequester(focus)) { clicks++ }
                if (otherWindow) Dialog(onDismissRequest = {}) { Text("別の窓") }
            }
        }
        val pill = composeRule.onNodeWithContentDescription("丸")
        // 見える丸の左の端。縮むと面が無くなる。
        fun edge() = pill.captureToImage().toPixelMap().let { it[with(composeRule.density) { 5.dp.roundToPx() }, it.height / 2] }
        composeRule.runOnIdle {
            input.requestInputMode(InputMode.Keyboard)
            focus.requestFocus()
        }
        composeRule.waitForIdle()
        val resting = edge()
        pill.performKeyInput { keyDown(Key.Enter) }
        composeRule.waitForIdle()
        assertNotEquals("押している間に縮んでいない", resting, edge())

        otherWindow = true
        composeRule.waitUntil(5_000) { !window.isWindowFocused }
        pill.assertIsFocused()
        otherWindow = false
        composeRule.waitUntil(5_000) { window.isWindowFocused }
        composeRule.waitForIdle()
        assertEquals("戻ったのに縮んだまま", resting, edge())

        pill.performKeyInput { keyUp(Key.Enter) }
        composeRule.waitForIdle()
        assertEquals("別の窓へ移る前の押下で動いた", 0, clicks)
        pill.performKeyInput { pressKey(Key.Enter) }
        composeRule.waitForIdle()
        assertEquals("押し直しても1回だけ働かない", 1, clicks)
        assertEquals("押し直した後に戻っていない", resting, edge())
    }
}
