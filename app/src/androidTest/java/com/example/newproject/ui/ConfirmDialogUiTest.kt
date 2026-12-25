package com.example.newproject.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.ui.component.ConfirmDialog
import com.example.newproject.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ConfirmDialogUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    /**
     * **選んだ文がいくら多くても、取り消せないことと2つのボタンは、送らなくても見えている。** 一覧に押し出されると、
     * 取り消せないと知らないまま本文を書き換えるか、決めることもやめることもできなくなる。
     */
    @Test
    fun 一覧が長くても_取り消せないこととボタンは見えたまま() {
        val answered = mutableListOf<String>()
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                ConfirmDialog(
                    title = "選択した40箇所を太字にします",
                    messages = listOf("文字は消えず、太字が加わります。"),
                    caution = "取り消せません。",
                    items = List(40) { "${it + 1}番目の、二行に折り返すくらいの長さを持った選んだ文。" },
                    confirmLabel = "保存",
                    onConfirm = { answered += "保存" },
                    onDismiss = { answered += "キャンセル" }
                )
            }
        }

        val last = composeRule.onNodeWithText("40番目の、二行に折り返すくらいの長さを持った選んだ文。")
        last.assertIsNotDisplayed()
        composeRule.onNodeWithText("文字は消えず、太字が加わります。").assertIsDisplayed()
        composeRule.onNodeWithText("取り消せません。").assertIsDisplayed()
        composeRule.onNodeWithText("キャンセル").assertIsDisplayed().performClick()
        composeRule.onNodeWithText("保存").assertIsDisplayed().performClick()
        assertEquals(listOf("キャンセル", "保存"), answered)

        // 一覧の中だけを送って、最後の文まで確かめられる。
        last.performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("取り消せません。").assertIsDisplayed()
    }
}
