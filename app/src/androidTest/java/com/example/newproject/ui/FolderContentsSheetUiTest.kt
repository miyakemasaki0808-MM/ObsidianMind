package com.example.newproject.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.domain.FolderContents
import com.example.newproject.domain.FolderPage
import com.example.newproject.domain.FolderTab
import com.example.newproject.model.DocumentRef
import com.example.newproject.model.RelatedNote
import com.example.newproject.ui.screen.FolderContentsSheet
import com.example.newproject.ui.screen.ShownContents
import com.example.newproject.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 配下だけの目次のシート（→ features/folder_contents.md）。**本物のシートの下がる動きと閉じた知らせ**は JVM では動かせないので、ここに置く。
 */
@RunWith(AndroidJUnit4::class)
class FolderContentsSheetUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val here = RelatedNote("今の紙", DocumentRef("a"), isWikilinked = false)
    private val next = RelatedNote("次の紙", DocumentRef("b"), isWikilinked = false)
    private var open by mutableStateOf(true)
    private val opened = mutableListOf<RelatedNote>()

    private fun showSheet() = composeRule.setContent {
        AppTheme(darkTheme = false) {
            if (open) FolderContentsSheet(
                shown = ShownContents(
                    FolderContents("F", "まとまり", null, listOf(FolderTab("", "", listOf(here, next).map { FolderPage(null, it.title, it) }))),
                    here.ref
                ),
                onOpen = { opened += it },
                onDismiss = { open = false }
            )
        }
    }

    /** シートが残ると、開いたノートに触れない。 */
    @Test
    fun 紙を押すとそのノートを開いてシートが残らない() {
        showSheet()

        composeRule.onNodeWithText(next.title).performClick()

        composeRule.waitUntil(5_000) { !open }
        composeRule.onNodeWithText(next.title).assertDoesNotExist()
        composeRule.runOnIdle { assertEquals(listOf(next), opened) }
    }

    /** 開き直すと、読んでいた位置が先頭へ戻る。 */
    @Test
    fun 今の紙を押すと開き直さずに閉じる() {
        showSheet()

        composeRule.onNodeWithText(here.title).performClick()

        composeRule.waitUntil(5_000) { !open }
        composeRule.runOnIdle { assertEquals(emptyList<RelatedNote>(), opened) }
    }
}
