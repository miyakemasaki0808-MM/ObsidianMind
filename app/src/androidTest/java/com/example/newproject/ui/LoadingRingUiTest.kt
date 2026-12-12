package com.example.newproject.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.model.DocumentRef
import com.example.newproject.model.state.MarginMemoDraft
import com.example.newproject.model.state.MarginMemoState
import com.example.newproject.model.RelatedNote
import com.example.newproject.model.state.SideReadingState
import com.example.newproject.ui.markdown.EndSpace
import com.example.newproject.ui.screen.MarginMemoSheetContent
import com.example.newproject.ui.screen.SideReadingPane
import com.example.newproject.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 読み込みの輪は、幅と高さを同じ大きさで渡す。**高さだけを渡すと、輪は幅（既定の40dp）から直径を決めて、置き場の高さからはみ出す。**
 */
@RunWith(AndroidJUnit4::class)
class LoadingRingUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun 余白メモの読み込みの輪は_置き場と同じ大きさの円() {
        assertRing {
            MarginMemoSheetContent(
                state = MarginMemoState.Loading,
                draft = MarginMemoDraft(),
                section = null,
                hasHeadings = false,
                onJumpToSection = {},
                arranged = null,
                onEdit = {},
                onSubmit = {},
                onDelete = {}
            )
        }
    }

    @Test
    fun 並べ読みの読み込みの輪は_置き場と同じ大きさの円() {
        assertRing {
            SideReadingPane(
                state = SideReadingState.Loading(RelatedNote("右のノート", DocumentRef("content://vault/side.md"), isWikilinked = false)),
                blocks = null,
                imageLoader = null,
                onBack = {},
                onMove = { _, _ -> },
                onRetry = {},
                listState = remember { LazyListState() },
                endSpace = remember { EndSpace() },
                linkStart = null,
                handledLinkRequest = 0L,
                onLinkRequestHandled = {},
                onHeadingMissing = {},
                onLink = null
            )
        }
    }

    private fun assertRing(content: @Composable () -> Unit) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AppTheme(darkTheme = false) { Box(modifier = Modifier.requiredSize(width = 400.dp, height = 600.dp)) { content() } }
        }
        composeRule.onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertWidthIsEqualTo(20.dp).assertHeightIsEqualTo(20.dp)
    }
}
