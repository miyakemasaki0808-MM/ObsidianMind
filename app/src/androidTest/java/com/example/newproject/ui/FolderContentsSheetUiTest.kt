package com.example.newproject.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.LocalSaveableStateRegistry
import androidx.compose.runtime.saveable.SaveableStateRegistry
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.TouchInjectionScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.unit.dp
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.domain.FolderContents
import com.example.newproject.domain.FolderPage
import com.example.newproject.domain.FolderTab
import com.example.newproject.model.DocumentRef
import com.example.newproject.model.RelatedNote
import com.example.newproject.ui.screen.FolderContentsSheet
import com.example.newproject.ui.screen.SheetClosing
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
    private var heldOpen by mutableStateOf(true)

    private fun page(title: String) = RelatedNote(title, DocumentRef(title), isWikilinked = false)

    private val shown = ShownContents(
        FolderContents("F", "まとまり", contentsNote = null, tabs = listOf(FolderTab("", "", "", listOf(here, next).map { FolderPage(null, it.title, it) }))),
        here.ref
    )

    /** [saved] なら全画面と同じく画面の保存値に、でなければノートのタブと同じく画面の外に、開いているかを置く。 */
    @Composable
    private fun Sheet(saved: Boolean = false, of: ShownContents = shown) {
        val closing = remember { SheetClosing() }
        var savedOpen by rememberSaveable(stateSaver = closing.openSaver()) { mutableStateOf(true) }
        val open = if (saved) savedOpen else heldOpen
        AppTheme(darkTheme = false) {
            if (open) {
                FolderContentsSheet(
                    shown = of,
                    onOpen = { opened += it },
                    onDismiss = { if (saved) savedOpen = false else heldOpen = false },
                    closing = closing
                )
            }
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

    /** 開くと、読んでいたノートが、触れただけの別のノートに替わる。 */
    @Test
    fun 紙と見出しの上を横に払っても開かず_耳の行は送れる() {
        val tabs = (0..11).map { tab -> FolderTab("耳$tab", "耳$tab", "耳$tab", listOf(page("紙$tab")).map { FolderPage(null, it.title, it) }) }
        composeRule.setContent { Sheet(of = ShownContents(FolderContents("F", "まとまり", contentsNote = next, tabs = tabs), DocumentRef("別"))) }

        val start = { scope: TouchInjectionScope -> Offset(scope.width * 0.2f, scope.centerY) }
        listOf("紙0", "まとまり").forEach { pressed ->
            composeRule.onNodeWithText(pressed).performTouchInput { swipe(start(this), start(this) + Offset(40.dp.toPx(), 0f), durationMillis = 200) }
            composeRule.onNodeWithText(pressed).performTouchInput {
                down(start(this))
                advanceEventTime(viewConfiguration.longPressTimeoutMillis + 150)
                moveBy(Offset(40.dp.toPx(), 0f))
                up()
            }
            composeRule.onNodeWithText(pressed).performTouchInput {
                val slop = viewConfiguration.touchSlop
                down(start(this))
                moveBy(Offset(slop * 0.95f, slop * 0.65f))
                moveBy(Offset(40.dp.toPx(), 0f))
                up()
            }
            composeRule.onNodeWithText(pressed).performTouchInput {
                down(0, start(this))
                down(1, center)
                up(0)
                moveBy(1, Offset(width * 0.4f, 0f))
                up(1)
            }
            composeRule.waitForIdle()
            composeRule.runOnIdle { assertEquals(pressed, emptyList<RelatedNote>(), opened) }
        }

        composeRule.onNodeWithContentDescription("耳11、1枚").assertIsNotDisplayed()
        repeat(6) {
            composeRule.onNodeWithContentDescription("耳2、1枚").performTouchInput { swipeLeft(startX = centerX, endX = centerX - 240.dp.toPx(), durationMillis = 200) }
        }
        composeRule.onNodeWithContentDescription("耳11、1枚").assertIsDisplayed()
    }

    /** 開き直すと、読んでいた位置が先頭へ戻る。 */
    @Test
    fun 今の紙を押すと開き直さずに閉じる() {
        composeRule.setContent { Sheet() }

        composeRule.onNodeWithText(here.title).performClick()

        waitUntilGone()
        composeRule.runOnIdle { assertEquals(emptyList<RelatedNote>(), opened) }
    }

    /** 出直すと、閉じたはずのシートが、移った先の本文の上に重なる。 */
    @Test
    fun 全画面で戻る操作で下がる途中に画面が作り直されても_シートが出直さない() =
        assertStaysClosed(saved = true) { Espresso.pressBack() }

    @Test
    fun 全画面で紙を押して下がる途中に画面が作り直されても_シートが出直さない() =
        assertStaysClosed(saved = true) { composeRule.onNodeWithText(next.title).performClick() }

    @Test
    fun ノートのタブで背景を押して下がる途中に画面が作り直されても_シートが出直さない() =
        assertStaysClosed(saved = false) {
            // 背景を押したときと払ったときは、動きが取り消されると Material 3 が閉じたことを知らせない。
            composeRule.onNode(SemanticsMatcher.keyIsDefined(SemanticsActions.Dismiss)).performSemanticsAction(SemanticsActions.Dismiss)
        }

    private fun assertStaysClosed(saved: Boolean, close: () -> Unit) {
        // StateRestorationTester は使えない。時計を止めていると組み直しが進まず、画面を捨てないまま「復元」が終わる。
        var registry by mutableStateOf<SaveableStateRegistry?>(SaveableStateRegistry(null) { true })
        composeRule.setContent {
            registry?.let { CompositionLocalProvider(LocalSaveableStateRegistry provides it) { Sheet(saved) } }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false
        close()
        composeRule.mainClock.advanceTimeBy(48)
        composeRule.onNodeWithText(next.title).assertExists("下がり切ってから作り直している")

        val values = composeRule.runOnUiThread { registry!!.performSave().also { registry = null } }
        repeat(2) { composeRule.mainClock.advanceTimeByFrame() }
        composeRule.onNodeWithText(next.title).assertDoesNotExist()
        composeRule.runOnUiThread { registry = SaveableStateRegistry(values) { true } }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        composeRule.onNodeWithText(next.title).assertDoesNotExist()
    }
}
