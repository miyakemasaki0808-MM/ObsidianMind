package com.example.newproject.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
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
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.ui.theme.AppTheme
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

    private companion object {
        const val SHELL = "外殻"
    }
}
