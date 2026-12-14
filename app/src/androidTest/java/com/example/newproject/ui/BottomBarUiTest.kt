package com.example.newproject.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.ui.component.BottomBarTab
import com.example.newproject.ui.component.FloatingBottomBar
import com.example.newproject.ui.icon.AppIcons
import com.example.newproject.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 浮かぶタブバーを、本番の外殻（[AppScaffold]）の中で確かめる（→ system/theme_and_ui_refactor.md 判断8）。 */
@RunWith(AndroidJUnit4::class)
@OptIn(ExperimentalMaterial3WindowSizeClassApi::class, ExperimentalTestApi::class)
class BottomBarUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** 要約の知らせなどでシートが外から開くと、退いていく途中のタブに指やキーが届き、読んでいたノートから別のタブへ飛ぶ。 */
    @Test
    fun 余白メモでタブバーが退くと_途中でも後でも指とキーでタブが替わらず_戻ればまた押せる() {
        var sheetShown by mutableStateOf(false)
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                Box(modifier = Modifier.requiredSize(width = 400.dp, height = 700.dp).testTag(SHELL)) {
                    val nav = rememberNavController()
                    AppScaffold(
                        windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(400.dp, 700.dp)),
                        navController = nav,
                        snackbarHostState = remember { SnackbarHostState() },
                        notePaneVisible = false,
                        memoSheetShown = sheetShown
                    ) { modifier ->
                        NavHost(navController = nav, startDestination = AppDestination.Note.route, modifier = modifier) {
                            AppDestination.entries.forEach { tab -> composable(tab.route) { Text("画面 ${tab.route}") } }
                        }
                    }
                }
            }
        }
        val note = "画面 ${AppDestination.Note.route}"
        val search = "画面 ${AppDestination.Search.route}"
        val tab = composeRule.onNodeWithText(AppDestination.Search.label)
        tab.performSemanticsAction(SemanticsActions.RequestFocus)
        val shell = composeRule.onNodeWithTag(SHELL)
        val origin = shell.fetchSemanticsNode().boundsInRoot
        val center = tab.fetchSemanticsNode().boundsInRoot.center

        fun assertStays(moment: String) {
            shell.performTouchInput { click(Offset(center.x - origin.left, center.y - origin.top)) }
            shell.performKeyInput { pressKey(Key.Enter) }
            composeRule.mainClock.advanceTimeByFrame()
            composeRule.onNodeWithText(search).assertDoesNotExist()
            composeRule.onNodeWithText(note).assertExists(moment)
        }
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread { sheetShown = true }
        repeat(3) { composeRule.mainClock.advanceTimeByFrame() }
        assertStays("退く途中でタブが替わった")
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        assertStays("退いた後にタブが替わった")

        composeRule.runOnIdle { sheetShown = false }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(AppDestination.Search.label).performTouchInput { click() }
        composeRule.onNodeWithText(search).assertExists()
    }

    /** 5つに分けた幅にいちばん長い名前が収まらないと、「オプショ」のように端が欠け、どこへ行くタブか読めない。 */
    @Test
    fun 幅が狭く文字が大きくても_どのタブ名も欠けない() {
        var width by mutableStateOf(360.dp)
        var fontScale by mutableStateOf(1f)
        var density by mutableStateOf(3f)
        val labels = AppDestination.entries.map { it.label }
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                CompositionLocalProvider(LocalDensity provides Density(density, fontScale)) {
                    Box(modifier = Modifier.requiredSize(width = width, height = 120.dp)) {
                        FloatingBottomBar(labels.map { BottomBarTab(it, AppIcons.Search, selected = true) {} })
                    }
                }
            }
        }
        // 280dp は、320dp の窓の左右に切り欠きが合わせて 40dp ある場合の残り。
        for (w in listOf(280.dp, 320.dp, 360.dp)) for (scale in listOf(1f, 1.5f, 2f)) for (d in listOf(2.625f, 2.75f, 3f)) {
            composeRule.runOnIdle {
                width = w
                density = d
                fontScale = scale
            }
            labels.forEach { label ->
                val layouts = mutableListOf<TextLayoutResult>()
                val node = composeRule.onNodeWithText(label)
                node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }
                val text = layouts.single()
                assertEquals("幅 $w・文字 $scale 倍で「$label」の終わりが次の行へ落ちて消えた", label.length, text.getLineEnd(0))
                assertTrue("幅 $w・文字 $scale 倍で「$label」の端が欠ける", text.getLineRight(0) - text.getLineLeft(0) <= node.fetchSemanticsNode().size.width)
                // px への丸めで割らないことまで見る（許す差のある dp の比較では見えない）。
                assertTrue("幅 $w・密度 $d で「$label」が48dpより狭い", node.fetchSemanticsNode().size.width >= 48 * d)
            }
        }
    }

    private companion object {
        const val SHELL = "外殻"
    }
}
