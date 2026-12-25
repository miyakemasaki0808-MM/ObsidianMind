package com.example.newproject.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.ui.component.ConfirmDialog
import com.example.newproject.ui.component.ConfirmPanel
import com.example.newproject.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    /**
     * 横向きや分割で窓が低く、文字も大きいとき。**取り消せないことが見切れると、知らないまま本文を書き換える。**
     * 一覧が潰れると、何を書き換えるのかを確かめられない。
     */
    @Test
    fun 窓が低くて文字が大きくても_取り消せないこととボタンが全部見え_一覧へ届く() {
        var height by mutableStateOf(320.dp)
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale = 1.3f)) {
                AppTheme(darkTheme = false) {
                    Box(Modifier.size(width = 312.dp, height = height)) {
                        ConfirmPanel(
                            title = "選択した40箇所を太字にします",
                            messages = listOf("文字は消えず、太字が加わります。"),
                            confirmLabel = "保存",
                            onConfirm = {},
                            onDismiss = {},
                            caution = "取り消せません。",
                            items = List(40) { "${it + 1}番目の、二行に折り返すくらいの長さを持った選んだ文。" },
                            destructive = false
                        )
                    }
                }
            }
        }

        for (window in listOf(320.dp, 260.dp)) {
            height = window
            composeRule.waitForIdle()
            for (label in listOf("取り消せません。", "キャンセル", "保存")) {
                val bounds = composeRule.onNodeWithText(label).assertIsDisplayed().getUnclippedBoundsInRoot()
                assertTrue("$window の窓で「$label」が切れた: $bounds", bounds.top >= 0.dp && bounds.bottom <= window)
            }
            for (number in listOf(1, 40)) {
                composeRule.onNodeWithText("${number}番目の、二行に折り返すくらいの長さを持った選んだ文。").performScrollTo().assertIsDisplayed()
            }
            composeRule.onNodeWithText("文字は消えず、太字が加わります。").performScrollTo().assertIsDisplayed()
        }
    }
}
