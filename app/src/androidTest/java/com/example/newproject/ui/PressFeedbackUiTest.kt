package com.example.newproject.ui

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
}
