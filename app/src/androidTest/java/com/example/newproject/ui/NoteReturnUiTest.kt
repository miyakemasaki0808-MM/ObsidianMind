package com.example.newproject.ui

import android.os.Build
import android.view.View
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.unit.dp
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.domain.NoteLinkResolution
import com.example.newproject.domain.markdown.MarkdownBlock
import com.example.newproject.domain.markdown.NoteSectionModel
import com.example.newproject.domain.markdown.buildNoteSectionModel
import com.example.newproject.model.DocumentRef
import com.example.newproject.model.NoteUiState
import com.example.newproject.model.RelatedNote
import com.example.newproject.model.state.MarginMemoDraft
import com.example.newproject.model.state.NoteState
import com.example.newproject.ui.markdown.NoteImageContent
import com.example.newproject.ui.markdown.NoteImageLoader
import com.example.newproject.ui.markdown.NoteImageMeasurement
import com.example.newproject.ui.markdown.NoteImageMeasurements
import com.example.newproject.ui.markdown.rememberEndSpace
import com.example.newproject.ui.screen.BodyPosition
import com.example.newproject.ui.screen.FullscreenNoteScreen
import com.example.newproject.ui.screen.NoteReaderTab
import com.example.newproject.ui.screen.NoteReturnPoint
import com.example.newproject.ui.screen.NoteReturnRoute
import com.example.newproject.ui.screen.ReaderFoldInfo
import com.example.newproject.ui.screen.RestoreReadingNote
import com.example.newproject.ui.screen.openNoteFromTop
import com.example.newproject.ui.screen.rememberBodyPosition
import com.example.newproject.ui.screen.rememberNoteReturn
import com.example.newproject.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.math.roundToInt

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

    /** 画面の作り直しでは生き残り、端末がアプリを終わらせると消えるもの（本番では ViewModel）。 */
    private class Notes {
        var state by mutableStateOf<NoteState>(NoteState.Idle)
        var model by mutableStateOf<NoteSectionModel?>(null)

        /** 画像の寸法は、解析が替わるたびに捨てる。 */
        var images by mutableStateOf(NoteImageMeasurements())
        var loading = ""
        var loads = 0

        fun load(name: String) {
            loading = name
            loads++
            state = NoteState.Loading
            model = null
            images = NoteImageMeasurements()
        }

        fun finish() {
            state = NoteState.Success(title = loading, content = bodyOf(loading), targetUri = "ref:$loading")
        }

        fun parse() {
            model = buildNoteSectionModel(bodyOf(loading))
            images = NoteImageMeasurements()
        }
    }

    private var notes = Notes()
    private var spread by mutableStateOf(false)
    private var memoSheet by mutableStateOf(false)
    private var draftText by mutableStateOf("")

    /** 全画面の本文のリンクの先と、その見出し。 */
    private var link: Pair<RelatedNote, String?> = RelatedNote(NOTE_B, DocumentRef("ref:$NOTE_B"), isWikilinked = true) to null

    /** 読み込みを終わらせない。読み込みの途中の操作を作る。 */
    private var holdLoading by mutableStateOf(false)

    /** 読み込みは終わらせ、解析だけを届かせない。本文はまだ出ない。 */
    private var holdParsing by mutableStateOf(false)
    private val reports = mutableListOf<Int>()

    /** [reports] のうち、全画面から届いた分。 */
    private val fullscreenReports = mutableListOf<Int>()

    /** 続ける読書として渡されたノート（渡された順）。 */
    private val kept = mutableListOf<String>()
    private lateinit var nav: NavHostController
    private lateinit var view: View
    private lateinit var keyboardHeight: () -> Int
    private lateinit var tabList: LazyListState
    private lateinit var tabPosition: BodyPosition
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

    /** 戻る途中でさがすから同じノートを開いたら、後から頼んだ先頭が勝つ。ノートの参照が同じなので、残った位置の依頼と見分けがつかない。 */
    @Test
    fun 戻る途中に同じノートをさがすから開き直すと_先頭から始まる() {
        composeRule.setContent { Reader() }
        open(NOTE_A)
        scrollTo(READ_BLOCK, READ_OFFSET)
        open(NOTE_B)
        holdLoading = true
        back()

        composeRule.runOnIdle { nav.navigateToTab(AppDestination.Search) }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            openFromTop(NOTE_A)
            nav.navigateToTab(AppDestination.Note)
        }
        composeRule.waitForIdle()
        holdLoading = false

        assertReading(NOTE_A, block = 0, offset = 0)
    }

    /** キーボードが閉じるとき、離れたノートで覚えた位置を開いたノートへ当てると、読んでいない所から始まる。 */
    @Test
    fun キーボードを出したままさがすから別のノートを開いても_先頭から始まる() {
        assumeTrue("Insets の注入は API 30 以上でだけ Compose へ届く", Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
        composeRule.setContent { Reader() }
        open(NOTE_A)
        scrollTo(READ_BLOCK, READ_OFFSET)
        composeRule.runOnIdle { nav.navigateToTab(AppDestination.Search) }
        composeRule.waitForIdle()
        keyboard(heightDp = 260)

        composeRule.runOnIdle {
            openFromTop(NOTE_WITH_HEADING)
            nav.navigateToTab(AppDestination.Note)
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertTrue("ノートの画面へ移る前にキーボードが閉じた", keyboardHeight() > 0) }
        keyboard(heightDp = 0)

        assertReading(NOTE_WITH_HEADING, block = 0, offset = 0)
    }

    /** 書いている間の Fold の開閉では、縮んだ一覧の位置だけが残る。覚えた位置まで捨てると、読んでいた所を失う。 */
    @Test
    fun メモの欄を出したまま画面を作り直しても_閉じると読んでいた位置へ戻る() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Reader() }
        open(NOTE_A)
        scrollTo(READ_BLOCK, READ_OFFSET)
        memoSheet = true
        composeRule.waitForIdle()
        composeRule.runOnIdle { tabList.requestScrollToItem(READ_BLOCK - 5) }

        composeRule.waitForIdle()
        restoration.emulateSavedInstanceStateRestore()
        memoSheet = false

        assertReading(NOTE_A, READ_BLOCK, READ_OFFSET)
    }

    /** 開いたことを読書画面が知る前に作り直されると、離れる前の位置だけが残り、読んでいない所から始まる。 */
    @Test
    fun さがすから開いてノートの画面へ移る前に画面を作り直しても_先頭から始まる() = reopenFromSearch { recreate ->
        open(NOTE_A)
        recreate()
    }

    /** 作り直しで書き込みの番号が戻ると、読んでいた頃と同じ番号になり、新しく開いたことに気づかない。 */
    @Test
    fun さがすにいる間に画面を作り直してから開いても_先頭から始まる() = reopenFromSearch { recreate ->
        recreate()
        open(NOTE_A)
    }

    /** 全画面のほうが本文の領域が高いので、キーボードが閉じると一覧は手前へ縮む。それを渡すと、末尾まで読んだのに手前から出る。 */
    @Test
    fun 全画面で書きながら末尾まで読み_キーボードを閉じてから戻っても_読んでいた位置へ戻る() {
        assumeTrue("Insets の注入は API 30 以上でだけ Compose へ届く", Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
        composeRule.setContent { Reader() }
        open(NOTE_A)
        scrollTo(READ_BLOCK, READ_OFFSET)
        goFullscreen()
        writeInSheet()
        keyboard(heightDp = 260)
        repeat(12) {
            composeRule.onNode(hasScrollToIndexAction()).performTouchInput { swipe(Offset(centerX, 160.dp.toPx()), Offset(centerX, 40.dp.toPx()), durationMillis = 60) }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals("全画面で末尾まで送れていない", 59, fullscreenReports.last()) }
        val readAt = topBlock()
        keyboard(heightDp = 0)
        assertTrue("一覧が手前へ縮んでいない（$readAt）", topBlock() < readAt)

        closeFullscreen()

        // シートを閉じると、ここへ戻す。閉じた後の一覧で比べると、ナビゲーションバーが出てくる途中の高さで結果が替わる。
        composeRule.runOnIdle { assertEquals("戻った先が覚えている位置", readAt, tabPosition.place.block) }
    }

    /** 最深到達点は下がらないので、閉じる動きで広がって見えただけの所が、読んだ所として残る。 */
    @Test
    fun 書きかけを残して全画面を閉じても_閉じる間に見えた所は読んだことにならない() {
        composeRule.setContent { Reader() }
        open(NOTE_A)
        scrollTo(READ_BLOCK, READ_OFFSET)
        goFullscreen()
        writeInSheet()
        composeRule.onNode(body(READ_BLOCK + 1)).performTouchInput {
            swipe(Offset(centerX, 240.dp.toPx()), Offset(centerX, 60.dp.toPx()), durationMillis = 600)
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertTrue("書きながら送った分が記録されない", fullscreenReports.isNotEmpty())
            fullscreenReports.clear()
        }

        closeFullscreen()

        composeRule.runOnIdle { assertEquals(emptyList<Int>(), fullscreenReports) }
    }

    /** 待っている始まりを失うと、飛び越した画像を測る依頼が出ず、その先の読書の記録が止まる。 */
    @Test
    fun 戻る途中で画面を作り直しても_離れた位置から出て_読書の報告も続く() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Reader() }
        open(NOTE_WITH_IMAGE)
        scrollTo(READ_BLOCK, READ_OFFSET, NOTE_WITH_IMAGE)
        open(NOTE_B)
        reports.clear()
        holdLoading = true
        back()

        restoration.emulateSavedInstanceStateRestore()
        holdLoading = false

        assertReading(NOTE_WITH_IMAGE, READ_BLOCK, READ_OFFSET)
        composeRule.runOnIdle { assertTrue("読書の報告が止まった: $reports", reports.any { it >= READ_BLOCK }) }
    }

    /** 閉じて開き直した全画面は、ノートを替えた後に開いたもの。先に抜けないと、戻る操作で見ていないノートが全画面に出る。 */
    @Test
    fun 全画面を閉じて開き直したら_開き直した全画面を先に抜ける() {
        composeRule.setContent { Reader() }
        open(NOTE_A)
        scrollTo(READ_BLOCK, READ_OFFSET)
        goFullscreen()
        composeRule.onNodeWithText(NOTE_B).performClick()
        composeRule.onNodeWithContentDescription("全画面表示を閉じる").performClick()
        composeRule.waitForIdle()
        goFullscreen()

        back()
        composeRule.runOnIdle { assertEquals("note", route()) }
        assertReading(NOTE_B, block = 0, offset = 0)

        back()
        assertReading(NOTE_A, READ_BLOCK, READ_OFFSET)
    }

    /** 見出しは、本文の解析が届くまで探せない。待っている間に全画面を閉じても、頼んだ見出しは残る。 */
    @Test
    fun 全画面でリンクを押し_本文が出る前に閉じても_見出しから始まる() {
        composeRule.setContent { Reader() }
        link = RelatedNote(NOTE_WITH_HEADING, DocumentRef("ref:$NOTE_WITH_HEADING"), isWikilinked = true) to HEADING
        open(NOTE_A)
        scrollTo(READ_BLOCK, READ_OFFSET)
        goFullscreen()
        holdLoading = true
        composeRule.onNodeWithText(NOTE_B).performClick()
        composeRule.onNodeWithContentDescription("全画面表示を閉じる").performClick()
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals("note", route()) }
        holdLoading = false

        assertReading(NOTE_WITH_HEADING, READ_BLOCK, offset = 0)
    }

    /** 待っている見出しは、画面が替わるたびに出ている側へ渡る。裏の画面に残ると、全画面が先頭から始まり、閉じるとその位置がふだんの画面へも戻る。 */
    @Test
    fun 本文が出る前に全画面を閉じて入り直しても_見出しから始まる() {
        composeRule.setContent { Reader() }
        link = RelatedNote(NOTE_WITH_HEADING, DocumentRef("ref:$NOTE_WITH_HEADING"), isWikilinked = true) to HEADING
        open(NOTE_A)
        scrollTo(READ_BLOCK, READ_OFFSET)
        goFullscreen()
        holdParsing = true
        composeRule.onNodeWithText(NOTE_B).performClick()
        composeRule.onNodeWithContentDescription("全画面表示を閉じる").performClick()
        composeRule.waitForIdle()
        goFullscreen()
        holdParsing = false

        composeRule.onNodeWithText(HEADING).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("全画面表示を閉じる").performClick()
        assertReading(NOTE_WITH_HEADING, READ_BLOCK, offset = 0)
    }

    /** 作り直した直後は行き先が分からない。全画面を閉じたと数えると、ノートより先に全画面を抜ける。 */
    @Test
    fun 全画面でノートを替えた後に画面を作り直しても_全画面のまま前のノートへ戻る() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Reader() }
        open(NOTE_A)
        scrollTo(READ_BLOCK, READ_OFFSET)
        goFullscreen()
        composeRule.onNodeWithText(NOTE_B).performClick()
        composeRule.waitForIdle()

        restoration.emulateSavedInstanceStateRestore()
        back()

        composeRule.runOnIdle { assertEquals("全画面を抜けた", "note_fullscreen", route()) }
        composeRule.onNodeWithText("$NOTE_A の段落$READ_BLOCK の", substring = true).assertIsDisplayed()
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
        composeRule.runOnIdle { assertEquals("出ているノートを読み直した", 2, notes.loads) }

        back()
        assertReading(NOTE_A, READ_BLOCK, READ_OFFSET)
    }

    // ── 端末がアプリを終わらせた後（→ features/note_return.md §5.4）───────────────────

    @Test
    fun 端末がアプリを終わらせた後に開くと_同じノートの同じ所から始まり_1つ前のノートへも戻れる() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Reader(processDies = true) }
        open(NOTE_A)
        scrollTo(READ_BLOCK, READ_OFFSET)

        restoration.emulateSavedInstanceStateRestore()
        assertReading(NOTE_A, READ_BLOCK, READ_OFFSET)

        composeRule.runOnIdle { openFromTop(NOTE_B) }
        composeRule.waitForIdle()
        restoration.emulateSavedInstanceStateRestore()
        assertReading(NOTE_B, block = 0, offset = 0)

        back()
        assertReading(NOTE_A, READ_BLOCK, READ_OFFSET)
    }

    /** 全画面の一覧は、ふだんの画面の一覧と別に持つ。どちらの位置も戻る。 */
    @Test
    fun 全画面で読んでいる間に終わらせられたら_全画面の同じ所から始まる() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Reader(processDies = true) }
        open(NOTE_A)
        scrollTo(READ_BLOCK, READ_OFFSET)
        goFullscreen()

        restoration.emulateSavedInstanceStateRestore()

        composeRule.runOnIdle { assertEquals("note_fullscreen", route()) }
        composeRule.onNodeWithText("$NOTE_A の段落$READ_BLOCK の", substring = true).assertIsDisplayed()
        back()
        assertReading(NOTE_A, READ_BLOCK, READ_OFFSET)
    }

    /**
     * 画面を作り直すと画像の寸法は捨てられ、位置だけが戻る。手前の画像は描かれないので、頼まないと測られず、
     * 読み進めても読書の記録が進まない。
     */
    @Test
    fun 画像より先を読んでいる間に終わらせられても_続きを読んだ所が記録される() {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Reader(processDies = true) }
        open(NOTE_WITH_IMAGE)
        scrollTo(READ_BLOCK, READ_OFFSET, NOTE_WITH_IMAGE)
        composeRule.runOnIdle { reports.clear() }

        restoration.emulateSavedInstanceStateRestore()
        assertReading(NOTE_WITH_IMAGE, READ_BLOCK, READ_OFFSET)

        composeRule.runOnIdle { assertTrue("読書の報告が止まった: $reports", reports.any { it >= READ_BLOCK }) }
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

    /** 見開きは冊子より前から開いていた。先に閉じると、冊子へ戻るまでに1回余計にかかり、見開きも失う。 */
    @Test
    fun 見開きのまま冊子から開いたノートは_見開きを閉じずに冊子へ戻る() {
        spread = true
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
            assertEquals("booklet" to true, route() to spread)
            nav.popBackStack()
        }
        back()
        assertReading(NOTE_A, READ_BLOCK, READ_OFFSET)
        composeRule.runOnIdle { assertTrue("ノートより先に見開きを閉じた", spread) }

        back()
        composeRule.runOnIdle { assertFalse("見開きが閉じない", spread) }
    }

    @Test
    fun 冊子から開いた後に見開きにしたら_見開きを閉じてから冊子へ戻る() {
        composeRule.setContent { Reader() }
        open(NOTE_A)
        composeRule.runOnIdle { nav.navigate("booklet") }
        composeRule.runOnIdle {
            openFromTop(NOTE_B)
            nav.navigate("note")
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { spread = true }

        back()
        composeRule.runOnIdle { assertEquals("note" to false, route() to spread) }
        back()
        composeRule.runOnIdle { assertEquals("booklet", route()) }
    }

    // ── 足場 ────────────────────────────────────────────────────────

    @Composable
    private fun Reader(processDies: Boolean = false) {
        // 画面の保存値に入れないので、作り直すと新しい入れ物になる。
        val notes = if (processDies) remember { Notes().also { notes = it } } else notes
        view = LocalView.current
        // 本番の外殻と同じく、画面を移る間もキーボードの高さを受け取り続ける。受け手が居なくなると、配った高さは本物の値へ戻る。
        val ime = WindowInsets.ime
        val density = LocalDensity.current
        keyboardHeight = { ime.getBottom(density) }
        nav = rememberNavController()
        backDispatcher = checkNotNull(LocalOnBackPressedDispatcherOwner.current).onBackPressedDispatcher
        val listState = rememberLazyListState()
        val endSpace = rememberEndSpace(listState)
        val position = rememberBodyPosition(listState, endSpace)
        val noteReturn = rememberNoteReturn(nav, spread = spread, contentsInPane = false, vault = { VAULT }, onKept = { kept += notes.loading })
        tabList = listState
        tabPosition = position
        openFromTop = { name -> openNoteFromTop(position, leaving = { noteReturn.leave(notes.state, notes.model != null, position) }) { notes.load(name) } }
        val returnTo: (NoteReturnPoint) -> Unit = { point ->
            noteReturn.clear()
            notes.load(point.note.title)
        }
        // 本番と同じく、開いた直後は読み込み中で本文が無く、後から届く。
        LaunchedEffect(notes.state, holdLoading, holdParsing) {
            if (notes.state is NoteState.Loading && !holdLoading) notes.finish()
            if (notes.state is NoteState.Success && notes.model == null && !holdParsing) notes.parse()
        }
        RestoreReadingNote(state = { notes.state }, vault = { VAULT }) { reading -> notes.load(reading.title) }
        AppTheme(darkTheme = false) {
            NavHost(navController = nav, startDestination = "note") {
                composable("note") { Tab(notes, position, noteReturn, returnTo) }
                composable("note_fullscreen") {
                    Fullscreen(notes, position, noteReturn.point, returnTo) { name, from ->
                        noteReturn.leave(notes.state, notes.model != null, from)
                        notes.load(name)
                    }
                }
                composable("booklet") { Text("冊子") }
                composable("search") { Text("さがす") }
            }
        }
    }

    @Composable
    private fun Tab(notes: Notes, position: BodyPosition, noteReturn: NoteReturnRoute, onReturn: (NoteReturnPoint) -> Unit) = NoteReaderTab(
        uiState = NoteUiState(vaultSelected = true, noteState = notes.state, isMarginMemoSheetVisible = memoSheet),
        sectionModel = notes.model,
        imageLoader = TallImages,
        imageMeasurements = notes.images,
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
        onReadingProgress = { index, _, _, _ -> reports += index },
        onDismissReadingTrace = {},
        sideReadingBlocks = null,
        onOpenSideReading = {},
        onCloseSideReading = {},
        onOpenNote = {},
        returnPoint = noteReturn.point,
        onReturnToNote = onReturn,
        bookletNext = noteReturn.bookletNext,
        spreadSelected = spread,
        onSelectSpread = { spread = it },
        onResolveNoteLink = { NoteLinkResolution.NotReady },
        onResolveSideNoteLink = { _, _ -> NoteLinkResolution.NotReady },
        onNotice = {}
    )

    @Composable
    private fun Fullscreen(
        notes: Notes,
        tabPosition: BodyPosition,
        returnPoint: NoteReturnPoint?,
        onReturn: (NoteReturnPoint) -> Unit,
        onOpen: (name: String, from: BodyPosition) -> Unit
    ) = FullscreenNoteScreen(
        uiState = NoteUiState(vaultSelected = true, noteState = notes.state, isMarginMemoSheetVisible = memoSheet),
        sectionModel = notes.model,
        imageLoader = TallImages,
        imageMeasurements = notes.images,
        tabListState = tabPosition.listState,
        tabPosition = tabPosition,
        onExit = { nav.popBackStack() },
        onOpenMarginMemo = {},
        onDismissMarginMemo = {},
        memoDraft = MarginMemoDraft(text = draftText),
        onEditMarginMemo = { _, _, _ -> },
        onQuoteMarginMemo = { _, _, _ -> },
        onSubmitMarginMemo = {},
        onDeleteMarginMemo = {},
        memoFocusIntent = false,
        onMemoFocusIntentChange = {},
        onReadingProgress = { index, _, _, _ ->
            reports += index
            fullscreenReports += index
        },
        onOpenNote = { opened, from -> onOpen(opened.title, from) },
        returnPoint = returnPoint,
        onReturnToNote = onReturn,
        onResolveNoteLink = { NoteLinkResolution.Open(link.first, heading = link.second) }
    )

    private fun route(): String? = nav.currentBackStackEntry?.destination?.route

    private fun open(name: String) {
        composeRule.runOnIdle { openFromTop(name) }
        composeRule.waitForIdle()
    }

    private fun scrollTo(block: Int, offset: Int, name: String = NOTE_A) {
        composeRule.runOnIdle { tabList.requestScrollToItem(block, offset) }
        assertReading(name, block, offset)
    }

    private fun goFullscreen() {
        composeRule.runOnIdle { nav.navigate("note_fullscreen") }
        composeRule.waitForIdle()
    }

    /** 本文の一覧。[block] は、いま見えている段落。 */
    private fun body(block: Int) = hasScrollToIndexAction() and hasAnyDescendant(hasText("$NOTE_A の段落$block の本文です。"))

    /** 出ている本文のいちばん上の段落。 */
    private fun topBlock() = (0 until 60).first { composeRule.onAllNodesWithText("$NOTE_A の段落$it の本文です。").fetchSemanticsNodes().isNotEmpty() }

    /** 全画面でシートを出して書きかける。 */
    private fun writeInSheet() {
        draftText = "書きかけ"
        memoSheet = true
        composeRule.waitForIdle()
    }

    private fun closeFullscreen() {
        composeRule.onNodeWithContentDescription("全画面表示を閉じる").performClick()
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals("note", route()) }
    }

    /** 途中まで読んだノートを、さがすで [steps] のとおりに開き直す。書く面が重なったまま戻り、しまった後が先頭であること。 */
    private fun reopenFromSearch(steps: (recreate: () -> Unit) -> Unit) {
        val restoration = StateRestorationTester(composeRule)
        restoration.setContent { Reader() }
        open(NOTE_A)
        scrollTo(READ_BLOCK, READ_OFFSET)
        composeRule.runOnIdle { nav.navigateToTab(AppDestination.Search) }
        composeRule.waitForIdle()

        steps { restoration.emulateSavedInstanceStateRestore() }
        memoSheet = true
        composeRule.runOnIdle { nav.navigateToTab(AppDestination.Note) }
        composeRule.waitForIdle()
        memoSheet = false

        assertReading(NOTE_A, block = 0, offset = 0)
    }

    private fun keyboard(heightDp: Int) {
        composeRule.runOnUiThread {
            val height = (heightDp * view.resources.displayMetrics.density).roundToInt()
            val insets = WindowInsetsCompat.Builder().setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, height)).build()
            ViewCompat.dispatchApplyWindowInsets(view, insets)
        }
        composeRule.waitForIdle()
    }

    /** 受け手を選ぶ所へ直接送る。`Espresso.pressBack` は窓のフォーカスを待つので、全画面に入ると端末が重ねる案内で止まる。 */
    private fun back() {
        composeRule.waitForIdle()
        composeRule.runOnUiThread { backDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    private fun assertReading(name: String, block: Int, offset: Int) {
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertEquals(name, (notes.state as? NoteState.Success)?.title)
            assertEquals("ブロック", block, tabList.firstVisibleItemIndex)
            assertEquals("ブロックの中のずれ", offset, tabList.firstVisibleItemScrollOffset)
        }
    }

    private companion object {
        const val VAULT = "vault-a"
        const val NOTE_A = "ノートA"
        const val NOTE_B = "ノートB"
        const val NOTE_C = "ノートC"
        const val NOTE_WITH_IMAGE = "画像のあるノート"
        const val NOTE_WITH_HEADING = "見出しのあるノート"
        const val HEADING = "途中の節"
        const val READ_BLOCK = 20
        const val READ_OFFSET = 15

        /** 離れた位置が短いノートの一覧に縮められていれば、戻った位置がずれるよう、ほかは短くする。[NOTE_A] は読んでいる所の先に [NOTE_B] へのリンクを置く。 */
        fun bodyOf(name: String) = (0 until if (name == NOTE_B || name == NOTE_C) 4 else 60).joinToString("\n\n") {
            when {
                name == NOTE_A && it == READ_BLOCK + 2 -> "[[$NOTE_B]]"
                name == NOTE_WITH_IMAGE && it == 5 -> "![[図.png]]"
                name == NOTE_WITH_HEADING && it == READ_BLOCK -> "## $HEADING"
                else -> "$name の段落$it の本文です。"
            }
        }

        /** 寸法だけを返す画像。 */
        val TallImages = object : NoteImageLoader {
            override suspend fun measure(image: MarkdownBlock.Image) = NoteImageMeasurement.Measured(width = 800, height = 600)
            override suspend fun load(image: MarkdownBlock.Image, targetWidthPx: Int) = NoteImageContent.Loaded(ImageBitmap(8, 6))
        }
    }
}
