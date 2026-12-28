package com.example.newproject.ui

import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.model.DocumentRef
import com.example.newproject.model.NoteFolder
import com.example.newproject.model.NoteUiState
import com.example.newproject.model.RelatedNote
import com.example.newproject.model.state.TitleMatch
import com.example.newproject.model.state.TitleSearchState
import com.example.newproject.ui.screen.SEARCH_ALL_SCOPE_NOTE
import com.example.newproject.ui.screen.ComposeExploreQuery
import com.example.newproject.ui.screen.SearchTab
import com.example.newproject.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * **Explore の画面が、モードと結果を実際に描くことを固定する**（→ features/ai_picker.md）。
 * 照合と状態の配線はJVM側が押さえているが、チップやボタンの有無と、確定キーで AI を走らせないことは画面でしか見えない。
 */
@RunWith(AndroidJUnit4::class)
class SearchTabTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val titleQueries = mutableListOf<String>()
    private val aiQueries = mutableListOf<String>()
    private val wholeVaultQueries = mutableListOf<String>()
    private val query = ComposeExploreQuery()
    private val opened = mutableListOf<RelatedNote>()

    @Test
    fun 開いたときはタイトルのモードで_範囲もランダムも出ない() {
        show()

        composeRule.onNodeWithText("タイトルの一部").assertIsDisplayed()
        composeRule.onNodeWithText("すべて").assertDoesNotExist()
        composeRule.onNodeWithText("ことばでさがす").assertDoesNotExist()
        composeRule.onNodeWithText("🎰 ランダムに引く").assertDoesNotExist()
    }

    @Test
    fun タイトルは打つたびに照らし_確定キーではAIを走らせない() {
        show()

        input().performTextInput("習慣")
        input().performImeAction()

        assertEquals(listOf("習慣"), titleQueries)
        assertEquals(emptyList<String>(), aiQueries)
    }

    @Test
    fun タイトルの結果は全部並び_押すと開く() {
        val notes = (1..40).map { note("習慣$it.md") }
        show(NoteUiState(titleSearch = TitleSearchState.Matches(notes.map { TitleMatch(it) })))
        input().performTextInput("習慣")

        composeRule.onNode(hasScrollAction()).performScrollToNode(hasText("習慣40.md"))
        composeRule.onNodeWithText("習慣40.md").performClick()

        assertEquals(listOf(notes.last()), opened)
    }

    @Test
    fun 同じ名前のノートには場所を添える() {
        val matches = listOf(TitleMatch(note("メモ.md"), folderPath = "ideas/2026"))
        show(NoteUiState(titleSearch = TitleSearchState.Matches(matches)))
        input().performTextInput("メモ")

        composeRule.onNodeWithText("ideas/2026").assertIsDisplayed()
    }

    @Test
    fun タイトルが0件なら同じことばで_範囲を選んでいてもすべてで探す() {
        val folder = NoteFolder("ideas", "doc-ideas")
        show(NoteUiState(folders = listOf(folder), selectedFolder = folder, titleSearch = TitleSearchState.Matches(emptyList())))
        input().performTextInput("習慣")

        composeRule.onNodeWithText("同じことばを AI でさがす").performClick()

        assertEquals(listOf("習慣"), wholeVaultQueries)
        assertEquals("範囲つきの検索を頼んだ", emptyList<String>(), aiQueries)
        composeRule.onNodeWithText("すべて").assertIsDisplayed()
    }

    @Test
    fun タブを離れて戻っても打った言葉が残る() {
        query.set("習慣")

        show()

        composeRule.onNodeWithText("習慣").assertIsDisplayed()
        composeRule.onNodeWithText("タイトルの一部").assertDoesNotExist()
    }

    @Test
    fun AIは範囲が最初からすべてで_打った言葉を保ち_ボタンを押したときだけ走る() {
        val folder = NoteFolder("ideas", "doc-ideas")
        show(NoteUiState(folders = listOf(folder)))
        composeRule.onNodeWithText("ことばでさがす").assertDoesNotExist()
        input().performTextInput("習慣")

        composeRule.onNodeWithText("AI").performClick()

        composeRule.onNodeWithText("すべて").assertIsDisplayed()
        composeRule.onNodeWithText("ideas").assertIsDisplayed()
        composeRule.onNodeWithText("習慣").assertIsDisplayed()
        composeRule.onNodeWithText(SEARCH_ALL_SCOPE_NOTE).assertIsDisplayed()
        input().performImeAction()
        assertEquals(emptyList<String>(), aiQueries)

        composeRule.onNodeWithText("ことばでさがす").assertIsEnabled().performClick()
        assertEquals(listOf("習慣"), aiQueries)
    }

    @Test
    fun AIのモードで打つ間はタイトルを照らさず_タイトルへ戻すと今の言葉で照らす() {
        show()
        input().performTextInput("読")

        composeRule.onNodeWithText("AI").performClick()
        input().performTextInput("書")
        assertEquals("AI のモードの入力でタイトルを照らした", listOf("読"), titleQueries)

        composeRule.onNodeWithText("タイトル").performClick()
        assertEquals(listOf("読", "読書"), titleQueries)
    }

    /**
     * 消した言葉が戻ると、続けて打った言葉が前の言葉と混ざる。変換の途中で ✕ を押し、**欄が描き直される前に**変換が取り消される順を作る。
     * キーボードと同じ口（InputConnection）から送る。
     */
    @Test
    fun 変換の途中で消した言葉は_描き直す前に変換が取り消されても戻らない() {
        show()
        input().performTextInput("確定")
        val clear = composeRule.onNodeWithContentDescription("ことばを消す").fetchSemanticsNode().config[SemanticsActions.OnClick]

        composeRule.runOnUiThread {
            // 端末のキーボードは描き直しのたびに変換を確定させるので、変換から取り消しまでを1回の実行で送る。
            val connection = checkNotNull(checkNotNull(rootView).onCreateInputConnection(EditorInfo()))
            connection.setComposingText("ことば", 1)
            assertEquals("前提: 確定した文字と変換中の文字がある", "確定ことば", query.text)
            clear.action?.invoke()
            connection.setComposingText("", 1)
        }
        composeRule.runOnIdle { assertEquals("", query.text) }
        assertEquals("タイトルの照合も空へ戻す", "", titleQueries.last())

        input().performTextInput("読書")
        assertEquals("続けて打った言葉だけが残る", "読書", query.text)
    }

    @Test
    fun 範囲のチップは選択中か未選択かを読み上げに出す() {
        val folder = NoteFolder("ideas", "doc-ideas")
        show(NoteUiState(folders = listOf(folder), selectedFolder = folder))

        composeRule.onNodeWithText("AI").performClick()

        composeRule.onNodeWithText("ideas").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "選択中"))
        composeRule.onNodeWithText("すべて").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "未選択"))
    }

    @Test
    fun AIは何も打っていなければ押せない() {
        show()

        composeRule.onNodeWithText("AI").performClick()

        composeRule.onNodeWithText("ことばでさがす").assertIsNotEnabled()
    }

    @Test
    fun フォルダを選ぶと注記を出さない() {
        val folder = NoteFolder("ideas", "doc-ideas")
        show(NoteUiState(folders = listOf(folder), selectedFolder = folder))

        composeRule.onNodeWithText("AI").performClick()

        composeRule.onNodeWithText(SEARCH_ALL_SCOPE_NOTE).assertDoesNotExist()
    }

    private fun input() = composeRule.onNode(hasSetTextAction())

    /** 画面の根の View。キーボードと同じ口（InputConnection）を開くのに使う。 */
    private var rootView: View? = null

    private fun show(initial: NoteUiState = NoteUiState()) {
        composeRule.setContent {
            rootView = LocalView.current
            AppTheme(darkTheme = false) {
                SearchTab(
                    uiState = initial,
                    query = query,
                    onSelectFolder = {},
                    onSearchTitle = { titleQueries += it },
                    onSearch = { aiQueries += it },
                    onSearchWholeVault = { wholeVaultQueries += it },
                    onStopSearch = {},
                    onOpenNote = { opened += it }
                )
            }
        }
    }

    private fun note(title: String) = RelatedNote(title, DocumentRef("content://fake/$title"), isWikilinked = false)
}
