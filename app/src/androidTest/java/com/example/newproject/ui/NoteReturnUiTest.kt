package com.example.newproject.ui

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.domain.NoteLinkResolution
import com.example.newproject.domain.markdown.NoteSectionModel
import com.example.newproject.domain.markdown.buildNoteSectionModel
import com.example.newproject.model.DocumentRef
import com.example.newproject.model.NoteUiState
import com.example.newproject.model.RelatedNote
import com.example.newproject.model.state.MarginMemoDraft
import com.example.newproject.model.state.NoteState
import com.example.newproject.ui.markdown.rememberEndSpace
import com.example.newproject.ui.screen.BodyPosition
import com.example.newproject.ui.screen.FullscreenNoteScreen
import com.example.newproject.ui.screen.NoteReaderTab
import com.example.newproject.ui.screen.NoteReturnPoint
import com.example.newproject.ui.screen.ReaderFoldInfo
import com.example.newproject.ui.screen.openNoteFromTop
import com.example.newproject.ui.screen.rememberNoteReturn
import com.example.newproject.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 端末の戻る操作で1つ前のノートへ戻る（→ features/note_return.md §5.2）。
 *
 * **JVMでは書けない** — 戻る操作をどの受け手が先に受けるかは、画面と画面の行き先を実際に組まないと決まらない。
 * 一覧の位置も、前のノートの一覧に縮められていないかは組んでみないと出ない。戻る順の規則そのものは `NoteReturnTest` が持つ。
 * 行き先と戻り先の口は本番と同じもの（[rememberNoteReturn]）を使い、ノートの読み込みだけを差し替える。
 */
@RunWith(AndroidJUnit4::class)
class NoteReturnUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private var note by mutableStateOf<NoteState>(NoteState.Idle)
    private var model by mutableStateOf<NoteSectionModel?>(null)
    private lateinit var nav: NavHostController
    private lateinit var tabList: LazyListState
    private lateinit var backDispatcher: OnBackPressedDispatcher

    /** さがすと同じ口で、別のノートを先頭から開く。 */
    private lateinit var openFromTop: (String) -> Unit

    @Test
    fun 別のノートを開いて戻ると_離れた位置から出る() {
        composeRule.setContent { Reader() }
        open(NOTE_A)
        scrollTo(READ_BLOCK, READ_OFFSET)

        composeRule.runOnIdle { openFromTop(NOTE_B) }
        assertReading(NOTE_B, block = 0, offset = 0)

        back()
        assertReading(NOTE_A, READ_BLOCK, READ_OFFSET)
    }

    /** 替えた後に入った全画面は先に抜け、ノートはその次に戻る。戻った後は、もう一度戻してもノートは替わらない。 */
    @Test
    fun 替えた後に全画面へ入ったら_全画面を抜けてからノートが戻る() {
        composeRule.setContent { Reader() }
        open(NOTE_A)
        scrollTo(READ_BLOCK, READ_OFFSET)
        composeRule.runOnIdle { openFromTop(NOTE_B) }
        goFullscreen()

        back()
        composeRule.runOnIdle { assertEquals("note", route()) }
        assertReading(NOTE_B, block = 0, offset = 0)

        back()
        assertReading(NOTE_A, READ_BLOCK, READ_OFFSET)
    }

    @Test
    fun 全画面の中でリンクから開いたノートは_全画面のまま戻り_次の戻る操作で全画面を抜ける() {
        composeRule.setContent { Reader() }
        open(NOTE_A)
        scrollTo(READ_BLOCK, READ_OFFSET)
        goFullscreen()
        composeRule.onNodeWithText(NOTE_B).performClick()
        composeRule.onNodeWithText("$NOTE_B の段落0", substring = true).assertIsDisplayed()

        back()
        composeRule.runOnIdle { assertEquals("全画面を抜けた", "note_fullscreen", route()) }
        composeRule.onNodeWithText("$NOTE_A の段落$READ_BLOCK の", substring = true).assertIsDisplayed()

        back()
        composeRule.runOnIdle { assertEquals("note", route()) }
        assertReading(NOTE_A, READ_BLOCK, READ_OFFSET)
    }

    /** Fold の開閉などで画面が作り直されても、戻り先は残る。 */
    @Test
    fun 画面を作り直しても_1つ前のノートへ戻れる() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Reader() }
        open(NOTE_A)
        scrollTo(READ_BLOCK, READ_OFFSET)
        composeRule.runOnIdle { openFromTop(NOTE_B) }
        composeRule.waitForIdle()

        restoration.emulateSavedInstanceStateRestore()

        back()
        assertReading(NOTE_A, READ_BLOCK, READ_OFFSET)
    }

    /**
     * 冊子から開いたノートは、まず冊子へ戻る（今と同じ）。**冊子の上でノートを読んでからほかのタブへ移ると、冊子ごと裏へしまわれ、
     * ノートのタブへ戻ると一緒に戻る** — そこで開いたノートの後の戻る操作は、冊子ではなく1つ前のノートへ戻す。
     */
    @Test
    fun 冊子の上で読んだ後にほかのタブから開いたノートは_冊子より先に1つ前のノートへ戻る() {
        composeRule.setContent { Reader() }
        open(NOTE_A)
        composeRule.runOnIdle { nav.navigate("booklet") }
        composeRule.runOnIdle {
            openFromTop(NOTE_B)
            nav.navigate("note")
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle { nav.navigateToTab(AppDestination.Search) }
        composeRule.runOnIdle {
            openFromTop(NOTE_C)
            nav.navigateToTab(AppDestination.Note)
        }
        assertReading(NOTE_C, block = 0, offset = 0)

        back()
        composeRule.runOnIdle { assertEquals("冊子が先に出た", "note", route()) }
        assertReading(NOTE_B, block = 0, offset = 0)

        back()
        composeRule.runOnIdle { assertEquals("booklet", route()) }
    }

    @Test
    fun 冊子から開いたノートは_先に冊子へ戻る() {
        composeRule.setContent { Reader() }
        open(NOTE_A)
        scrollTo(READ_BLOCK, READ_OFFSET)
        composeRule.runOnIdle { nav.navigate("booklet") }
        composeRule.runOnIdle {
            openFromTop(NOTE_B)
            nav.navigate("note")
        }
        composeRule.waitForIdle()

        back()
        composeRule.runOnIdle {
            assertEquals("booklet", route())
            nav.popBackStack()
        }
        assertReading(NOTE_B, block = 0, offset = 0)

        back()
        assertReading(NOTE_A, READ_BLOCK, READ_OFFSET)
    }

    // ── 足場 ────────────────────────────────────────────────────────

    @Composable
    private fun Reader() {
        nav = rememberNavController()
        backDispatcher = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
        val listState = rememberLazyListState()
        val endSpace = rememberEndSpace(listState)
        val position = remember(listState) { BodyPosition(listState, endSpace) }
        val noteReturn = rememberNoteReturn(nav, spread = false, contentsInPane = false, vault = { VAULT })
        tabList = listState
        openFromTop = { name -> openNoteFromTop(position, leaving = { noteReturn.leave(note, position) }) { load(name) } }
        val returnTo: (NoteReturnPoint) -> Unit = { point ->
            noteReturn.clear()
            load(point.note.title)
        }
        // 本番と同じく、開いた直後は読み込み中で本文が無く、後から届く。
        LaunchedEffect(note) {
            if (note is NoteState.Loading) {
                note = NoteState.Success(title = loading, content = bodyOf(loading), targetUri = "ref:$loading")
                model = buildNoteSectionModel(bodyOf(loading))
            }
        }
        AppTheme(darkTheme = false) {
            NavHost(navController = nav, startDestination = "note") {
                composable("note") { Tab(position, noteReturn.point, returnTo) }
                composable("note_fullscreen") {
                    Fullscreen(position, noteReturn.point, returnTo) { name, from ->
                        noteReturn.leave(note, from)
                        load(name)
                    }
                }
                composable("booklet") { Text("冊子") }
                composable("search") { Text("さがす") }
            }
        }
    }

    private var loading = ""

    private fun load(name: String) {
        loading = name
        note = NoteState.Loading
        model = null
    }

    @Composable
    private fun Tab(position: BodyPosition, returnPoint: NoteReturnPoint?, onReturn: (NoteReturnPoint) -> Unit) = NoteReaderTab(
        uiState = NoteUiState(vaultSelected = true, noteState = note),
        sectionModel = model,
        imageLoader = null,
        imageMeasurements = null,
        onSelectVault = {},
        onRandomNote = {},
        onOpenBooklet = {},
        onRequestSectionSummary = {},
        onRequestAllSectionSummaries = { _, _ -> },
        onStopAllSectionSummaries = {},
        onSummaryFaceSectionChange = {},
        onAcknowledgeSectionSummaryNotice = {},
        onRetrySectionSummary = {},
        onCancelSectionSummary = {},
        noteListState = position.listState,
        bodyPosition = position,
        onEnterFullscreen = {},
        onOpenMarginMemo = {},
        onLoadMarginMemoForPane = {},
        marginPaneOpen = false,
        onSetMarginPaneOpen = {},
        expandedWidth = false,
        foldInfo = ReaderFoldInfo(isKnown = true, fold = null),
        onMarginPaneVisibleChange = {},
        memoDraft = MarginMemoDraft(),
        onEditMarginMemo = { _, _, _ -> },
        onQuoteMarginMemo = { _, _, _ -> },
        onSubmitMarginMemo = {},
        onDeleteMarginMemo = {},
        onDismissMarginMemo = {},
        memoFocusIntent = false,
        onMemoFocusIntentChange = {},
        onReadingProgress = { _, _, _, _ -> },
        onDismissReadingTrace = {},
        sideReadingBlocks = null,
        onOpenSideReading = {},
        onCloseSideReading = {},
        onOpenNote = {},
        returnPoint = returnPoint,
        onReturnToNote = onReturn,
        onResolveNoteLink = { NoteLinkResolution.NotReady },
        onResolveSideNoteLink = { _, _ -> NoteLinkResolution.NotReady },
        onNotice = {}
    )

    @Composable
    private fun Fullscreen(
        tabPosition: BodyPosition,
        returnPoint: NoteReturnPoint?,
        onReturn: (NoteReturnPoint) -> Unit,
        onOpen: (name: String, from: BodyPosition) -> Unit
    ) = FullscreenNoteScreen(
        uiState = NoteUiState(vaultSelected = true, noteState = note),
        sectionModel = model,
        imageLoader = null,
        imageMeasurements = null,
        tabListState = tabPosition.listState,
        tabPosition = tabPosition,
        onExit = { nav.popBackStack() },
        onOpenMarginMemo = {},
        onDismissMarginMemo = {},
        memoDraft = MarginMemoDraft(),
        onEditMarginMemo = { _, _, _ -> },
        onQuoteMarginMemo = { _, _, _ -> },
        onSubmitMarginMemo = {},
        onDeleteMarginMemo = {},
        memoFocusIntent = false,
        onMemoFocusIntentChange = {},
        onReadingProgress = { _, _, _, _ -> },
        onOpenNote = { opened, from -> onOpen(opened.title, from) },
        returnPoint = returnPoint,
        onReturnToNote = onReturn,
        onResolveNoteLink = { NoteLinkResolution.Open(RelatedNote(NOTE_B, DocumentRef("ref:$NOTE_B"), isWikilinked = true), heading = null) }
    )

    private fun route(): String? = nav.currentBackStackEntry?.destination?.route

    private fun open(name: String) {
        composeRule.runOnIdle { openFromTop(name) }
        composeRule.waitForIdle()
    }

    private fun scrollTo(block: Int, offset: Int) {
        composeRule.runOnIdle { tabList.requestScrollToItem(block, offset) }
        assertReading(NOTE_A, block, offset)
    }

    private fun goFullscreen() {
        composeRule.runOnIdle { nav.navigate("note_fullscreen") }
        composeRule.waitForIdle()
    }

    /** 受け手を選ぶ所へ直接送る。`Espresso.pressBack` は窓のフォーカスを待つので、全画面に入ると端末が重ねる案内で止まる。 */
    private fun back() {
        composeRule.runOnUiThread { backDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    private fun assertReading(name: String, block: Int, offset: Int) {
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertEquals(name, (note as? NoteState.Success)?.title)
            assertEquals("ブロック", block, tabList.firstVisibleItemIndex)
            assertEquals("ブロックの中のずれ", offset, tabList.firstVisibleItemScrollOffset)
        }
    }

    private companion object {
        const val VAULT = "vault-a"
        const val NOTE_A = "ノートA"
        const val NOTE_B = "ノートB"
        const val NOTE_C = "ノートC"
        const val READ_BLOCK = 20
        const val READ_OFFSET = 15

        /** [NOTE_A] だけ長い。離れた位置が短いノートの一覧に縮められていれば、戻った位置がずれる。読んでいる所の先に [NOTE_B] へのリンクを置く。 */
        fun bodyOf(name: String) = (0 until if (name == NOTE_A) 60 else 4).joinToString("\n\n") {
            if (name == NOTE_A && it == READ_BLOCK + 2) "[[$NOTE_B]]" else "$name の段落$it の本文です。"
        }
    }
}
