package com.example.newproject.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.model.state.NoteState
import com.example.newproject.model.NoteUiState
import com.example.newproject.ui.component.EmptyPlacePanel
import com.example.newproject.ui.component.NoteContentPanel
import com.example.newproject.ui.component.emptyPlaceText
import com.example.newproject.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 最初の1枚を引く前の場（→ docs/dev/features/note_typesetting.md §5.7）。 */
@RunWith(AndroidJUnit4::class)
class EmptyPlacePanelUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    /** 広い紙では本文の列が中央に寄る。文だけを左端に置くと、1枚目を引いた瞬間に横へ跳ぶ。 */
    @Test
    fun 広い紙では_案内の文が本文の列の左端にそろう() {
        val state = NoteUiState(noteState = NoteState.Idle, vaultSelected = true)
        val text = checkNotNull(emptyPlaceText(state.noteState, state.vaultSelected))
        composeRule.setContent {
            // 720dp の紙が窓に収まる密度。
            CompositionLocalProvider(LocalDensity provides Density(1f, 1f)) {
                AppTheme(darkTheme = false) {
                    Column(modifier = Modifier.requiredWidth(720.dp).testTag(TAG)) {
                        EmptyPlacePanel(text = text, modifier = Modifier.requiredHeight(200.dp))
                        NoteContentPanel(uiState = state, modifier = Modifier.requiredHeight(200.dp))
                    }
                }
            }
        }

        val lefts = composeRule.onAllNodesWithText(text).fetchSemanticsNodes().map { it.positionInRoot.x }
        assertEquals("引く前の場と本文の紙の両方に文が出るはず", 2, lefts.size)
        assertEquals("案内の文の左端", lefts[1], lefts[0], 0.5f)
        val paperLeft = composeRule.onNodeWithTag(TAG).fetchSemanticsNode().positionInRoot.x
        assertTrue("列が中央に寄らず、この検査が効いていない", lefts[1] - paperLeft > 40f)
    }

    private companion object {
        const val TAG = "papers"
    }
}
