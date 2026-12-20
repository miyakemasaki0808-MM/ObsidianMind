package com.example.newproject.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.saveable.autoSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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
 * 配下だけの目次のシート（→ features/folder_contents.md）。**本物のシートの下がる動きと、画面の保存・復元**は JVM では動かせないので、ここに置く。
 */
@RunWith(AndroidJUnit4::class)
class FolderContentsSheetUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val here = page("今の紙")
    private val next = page("次の紙")
    private val opened = mutableListOf<RelatedNote>()

    private fun page(title: String) = RelatedNote(title, DocumentRef(title), isWikilinked = false)

    private val shown = ShownContents(
        FolderContents("F", "まとまり", contentsNote = null, tabs = listOf(FolderTab("", "", listOf(here, next).map { FolderPage(null, it.title, it) }))),
        here.ref
    )

    @Composable
    private fun Sheet() {
        // 値を写して保存する。既定では復元の前後が同じ入れ物を使い、作り直す前の画面の後始末が、作り直した後の値まで変える。
        var open by rememberSaveable(stateSaver = autoSaver()) { mutableStateOf(true) }
        AppTheme(darkTheme = false) {
            FolderContentsSheet(
                shown = shown.takeIf { open },
                onOpen = { opened += it },
                onDismiss = { open = false }
            )
        }
    }

    private fun waitUntilGone() =
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithText(next.title).fetchSemanticsNodes().isEmpty() }

    /** シートが残ると、開いたノートに触れない。 */
    @Test
    fun 紙を押すとそのノートを開いてシートが残らない() {
        composeRule.setContent { Sheet() }

        composeRule.onNodeWithText(next.title).performClick()

        waitUntilGone()
        composeRule.runOnIdle { assertEquals(listOf(next), opened) }
    }

    /** 開き直すと、読んでいた位置が先頭へ戻る。 */
    @Test
    fun 今の紙を押すと開き直さずに閉じる() {
        composeRule.setContent { Sheet() }

        composeRule.onNodeWithText(here.title).performClick()

        waitUntilGone()
        composeRule.runOnIdle { assertEquals(emptyList<RelatedNote>(), opened) }
    }

    /** 閉じたことを動きの終わりまで伝えないと、閉じたはずのシートが移った先の本文の上に出直す。 */
    @Test
    fun 紙を押して下がる途中で画面が作り直されても_シートが出直さない() {
        // StateRestorationTester は使えない。時計を止めていると組み直しが進まず、画面を捨てないまま「復元」が終わる。
        var registry by mutableStateOf<SaveableStateRegistry?>(SaveableStateRegistry(null) { true })
        composeRule.setContent {
            registry?.let { CompositionLocalProvider(LocalSaveableStateRegistry provides it) { Sheet() } }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithText(next.title).performClick()
        composeRule.mainClock.advanceTimeBy(48)

        val saved = composeRule.runOnUiThread { registry!!.performSave().also { registry = null } }
        repeat(2) { composeRule.mainClock.advanceTimeByFrame() }
        composeRule.onNodeWithText(next.title).assertDoesNotExist()
        composeRule.runOnUiThread { registry = SaveableStateRegistry(saved) { true } }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        composeRule.onNodeWithText(next.title).assertDoesNotExist()
        composeRule.runOnIdle { assertEquals(listOf(next), opened) }
    }
}
