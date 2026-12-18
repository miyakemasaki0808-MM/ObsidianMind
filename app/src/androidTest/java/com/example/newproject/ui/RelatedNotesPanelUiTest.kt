package com.example.newproject.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.model.DocumentRef
import com.example.newproject.model.RelatedNote
import com.example.newproject.model.state.RelatedNotesState
import com.example.newproject.ui.screen.RelatedNotesPanel
import com.example.newproject.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 関連ノートと AI推薦の面の出し分けを固定する（→ features/related_notes_ai.md）。
 * AI推薦が出るかは AI しだいなので、片方だけの画面が欠けても、使っていて「出ない日だった」としか見えない。
 */
@RunWith(AndroidJUnit4::class)
class RelatedNotesPanelUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var state by mutableStateOf<RelatedNotesState>(RelatedNotesState.Idle)

    @Test
    fun 出ている側の見出しと行だけを1回ずつ出す() {
        composeRule.setContent { AppTheme(darkTheme = false) { RelatedNotesPanel(state = state, onNoteClick = {}) } }

        shows(RelatedNotesState.Loading, RELATED, LOADING)
        shows(RelatedNotesState.Success(listOf(LINKED), emptyList()), RELATED, LINKED.title)
        shows(RelatedNotesState.Success(emptyList(), listOf(PICKED)), AI, PICKED.title)
        shows(RelatedNotesState.Success(listOf(LINKED), listOf(PICKED)), RELATED, LINKED.title, AI, PICKED.title)
        shows(RelatedNotesState.Success(emptyList(), emptyList()), RELATED, NONE)
    }

    private fun shows(next: RelatedNotesState, vararg expected: String) {
        composeRule.runOnIdle { state = next }
        ALL.forEach { text -> composeRule.onAllNodesWithText(text).assertCountEquals(if (text in expected) 1 else 0) }
        // 見出しの役割が外れても画面は変わらず、読み上げの見出し移動だけが効かなくなる。
        HEADINGS.forEach { text -> composeRule.onAllNodes(isHeading() and hasText(text)).assertCountEquals(if (text in expected) 1 else 0) }
        // 行がもう片方の見出しの下に入っても件数は変わらないので、上からの順も見る。
        val tops = expected.map { composeRule.onNodeWithText(it).fetchSemanticsNode().positionInRoot.y }
        assertEquals(tops.sorted(), tops)
    }

    private companion object {
        val LINKED = RelatedNote(title = "つながるノート.md", ref = DocumentRef("content://vault/linked"), isWikilinked = true)
        val PICKED = RelatedNote(title = "選ばれたノート.md", ref = DocumentRef("content://vault/picked"), isWikilinked = false)
        const val RELATED = "関連ノート"
        const val AI = "AI推薦"
        const val LOADING = "関連ノートを検索中…"
        const val NONE = "関連ノートは見つかりませんでした。"
        val HEADINGS = listOf(RELATED, AI)
        val ALL = listOf(RELATED, AI, LOADING, NONE, LINKED.title, PICKED.title)
    }
}
