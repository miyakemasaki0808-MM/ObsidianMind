package com.example.newproject.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.model.AppAccent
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
            row.assertIsOff().clickAt(0.3f)
            row.assertIsOn().clickAt(0.93f)
            row.assertIsOff()
            assertEquals(listOf(name to true, name to false), calls)
        }
    }

    private fun SemanticsNodeInteraction.clickAt(horizontal: Float) {
        performTouchInput { click(Offset(width * horizontal, height / 2f)) }
        composeRule.waitForIdle()
    }

    private companion object {
        const val DARK = "ダークモード"
        const val PAPER = "ノートの紙色"
        val isSwitch = isToggleable() and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch)
    }
}
