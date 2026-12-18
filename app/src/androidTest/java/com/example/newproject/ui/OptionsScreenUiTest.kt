package com.example.newproject.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.model.AppAccent
import com.example.newproject.ui.component.GROUP_INSET
import com.example.newproject.ui.screen.OptionsScreen
import com.example.newproject.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * スイッチの行が、読み上げに名前と状態を渡し、どこを押しても1回だけ替わることを固定する
 * （→ system/theme_and_ui_refactor.md 判断9）。スイッチの絵は何も持たないので、行が落とすと読み上げで設定の状態が分からなくなる。
 */
@RunWith(AndroidJUnit4::class)
class OptionsScreenUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var dark by mutableStateOf(false)
    private var aging by mutableStateOf(false)
    private val calls = mutableListOf<Pair<String, Boolean>>()

    @Test
    fun スイッチの行は名前と状態を1つの対象で持ち_文字の側もつまみの側も1回だけ替わる() {
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                OptionsScreen(
                    vaultSelected = true,
                    darkTheme = dark,
                    notePaperAging = aging,
                    accent = AppAccent.Indigo,
                    onSelectVault = {},
                    onManageData = {},
                    onToggleDarkTheme = { calls += DARK to it; dark = it },
                    onSelectAccent = {},
                    onToggleNotePaperAging = { calls += PAPER to it; aging = it }
                )
            }
        }

        composeRule.onAllNodes(isSwitch).assertCountEquals(2)
        listOf(DARK, PAPER).forEach { name ->
            calls.clear()
            val row = composeRule.onNode(isSwitch and hasText(name)).performScrollTo()
            row.assertIsOff()
            composeRule.onNodeWithText(name, useUnmergedTree = true).performTouchInput { click() }
            row.assertIsOn()
            // スイッチの絵は行の右端の余白のすぐ内側にある。その真ん中を押す。
            row.performTouchInput { click(Offset(width - (GROUP_INSET + SWITCH_WIDTH / 2).toPx(), height / 2f)) }
            row.assertIsOff()
            composeRule.onAllNodes(hasClickAction() and hasAnyAncestor(isSwitch and hasText(name)), useUnmergedTree = true).assertCountEquals(0)
            assertEquals(listOf(name to true, name to false), calls)
        }
    }

    private companion object {
        const val DARK = "ダークモード"
        const val PAPER = "ノートの紙色"
        val SWITCH_WIDTH = 51.dp
        val isSwitch = isToggleable() and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)
    }
}
