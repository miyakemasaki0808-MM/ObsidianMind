package com.example.newproject.ui

import androidx.compose.runtime.withFrameNanos
import androidx.navigation.NavHostController
import androidx.compose.material3.Text
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import androidx.compose.foundation.MutatePriority
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.test.TouchInjectionScope
import android.graphics.Bitmap
import android.os.Build
import android.view.View
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalView
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.newproject.ui.theme.LightAppColors
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.PixelMap
import com.example.newproject.ui.screen.QUOTE_DROP_DESTINATION
import com.example.newproject.ui.screen.QUOTE_CHIP_DESCRIPTION
import androidx.compose.ui.test.longClick
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.isDisplayed
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.click
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.domain.NoteLink
import com.example.newproject.domain.FolderContents
import com.example.newproject.domain.FolderPage
import com.example.newproject.domain.FolderTab
import com.example.newproject.domain.NoteLinkResolution
import com.example.newproject.ui.screen.FolderContentsPlace
import com.example.newproject.domain.markdown.MarkdownBlock
import com.example.newproject.domain.markdown.NoteSectionModel
import com.example.newproject.domain.markdown.buildNoteSectionModel
import com.example.newproject.model.QuoteContext
import com.example.newproject.model.MemoPassage
import com.example.newproject.model.BesideNote
import com.example.newproject.model.NoteImageFailure
import com.example.newproject.model.NoteUiState
import com.example.newproject.model.ReunionKind
import com.example.newproject.model.MarginMemo
import com.example.newproject.model.DocumentRef
import com.example.newproject.model.RelatedNote
import com.example.newproject.model.SectionRef
import com.example.newproject.model.state.DraftQuote
import com.example.newproject.model.state.RelatedNotesState
import com.example.newproject.model.state.SideFace
import com.example.newproject.model.state.SideReadingState
import com.example.newproject.model.state.face
import com.example.newproject.model.state.note
import com.example.newproject.model.state.withFace
import com.example.newproject.model.state.SectionBatch
import com.example.newproject.model.state.SectionChatState
import com.example.newproject.model.state.SectionChatProblem
import com.example.newproject.model.state.AiStatusNotice
import com.example.newproject.model.state.AiNoticeAction
import com.example.newproject.model.state.SectionSummary
import com.example.newproject.model.state.MarginMemoDraft
import com.example.newproject.model.state.MarginMemoState
import com.example.newproject.model.state.NoteState
import com.example.newproject.model.state.ReadingTraceCard
import com.example.newproject.ui.markdown.NoteImageContent
import com.example.newproject.ui.markdown.NoteImageLoader
import com.example.newproject.ui.markdown.NoteImageMeasurement
import com.example.newproject.ui.markdown.NoteImageMeasurements
import com.example.newproject.ui.screen.DESK_MOTION_MILLIS
import com.example.newproject.ui.screen.FullscreenNoteScreen
import com.example.newproject.ui.screen.NoteReaderTab
import com.example.newproject.ui.screen.NoteSpread
import com.example.newproject.ui.screen.ReaderFold
import com.example.newproject.ui.screen.ReaderFoldInfo
import com.example.newproject.ui.screen.BodyPosition
import com.example.newproject.ui.screen.headingMemoMarkDescription
import com.example.newproject.ui.screen.openNoteFromTop
import com.example.newproject.ui.screen.spreadRefusalText
import com.example.newproject.ui.screen.SpreadRefusal
import com.example.newproject.ui.theme.AppTheme
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlin.math.roundToInt
import kotlin.math.abs
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 読書画面のうち、**実端末でしか確かめられないもの**だけを対象にする。
 *
 * ## ここへ何を書くか
 *
 * 判断の基準は「JVMで書けないか」を先に問うこと（→ system/instrumentation_testing 判断1）。
 * 純関数の値の伝播や分岐はJVM側が覆っているので、ここへ持ち込まない。
 * **残すのは Compose の実測（レイアウト・可視判定・再コンポーズ）が要るものだけ。**
 *
 * ## Fake も ViewModel も要らない理由
 *
 * [NoteReaderTab] と [FullscreenNoteScreen] は `NoteUiState` と `LazyListState` を
 * **素の引数として受け取る**（UIに業務ロジックを置かない規約の副産物）。
 * したがって ViewModel を組み立てず、状態を直接渡せる。
 * `androidTest` からは `internal` 宣言が見えるので、これがそのまま成立する。
 *
 * ## 本文のブロック番号と LazyColumn の index は一致する
 *
 * 本文の一覧が1ブロックを1項目として並べ、`ReadingProgressReporter` が項目の番号を
 * ブロック番号として報告しているため。したがって本文を「段落0」「段落1」…と
 * 並べておけば、**可視位置を本文の文言で特定できる**。
 */
@RunWith(AndroidJUnit4::class)
class NoteReadingFlowTest {

    @get:Rule
    val composeRule = createComposeRule()

    /**
     * 解析結果が届くまで本文を描かない。
     *
     * **描いてしまうと、描画側のフォールバックが Main で解析をやり直す。**
     * `MarkdownNoteContent` は `precomputedBlocks ?: parseMarkdownBlocks(content)` を
     * 持つので、待っている間に本文を描くと最大1MBの解析が Main へ戻ってきて、
     * 別スレッドへ逃がした意味が消えるどころか退避ぶんだけ遅くなる
     * （→ architecture.md 2026-07-31 の決定3）。
     *
     * **JVMでは書けない** — フォールバックが働くかどうかは実際に描画してみないと出ない。
     */
    @Test
    fun 解析結果が届くまで本文を描かない() {
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                ReaderTab(loadedNote(BODY), model = null, listState = rememberLazyListState())
            }
        }

        // 枠は先に出る（待っている間も画面は空にしない）。
        composeRule.onNodeWithText("別のノートをひらく").assertIsDisplayed()
        // 本文は1行も出ていない。
        composeRule.onNodeWithText(FIRST_PARAGRAPH, substring = true).assertDoesNotExist()
    }

    /** 解析が終われば本文が出る（上のガードが「常に描かない」になっていないこと）。 */
    @Test
    fun 解析結果が届いたら本文を描く() {
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                ReaderTab(loadedNote(BODY), buildNoteSectionModel(BODY), rememberLazyListState())
            }
        }

        composeRule.onNodeWithText(FIRST_PARAGRAPH, substring = true).assertIsDisplayed()
    }

    /**
     * 全画面は、タブ側で読んでいた位置を引き継ぐ。
     *
     * **JVMでは書けない** — 引き継ぎは `LazyListState` の実測値
     * （`firstVisibleItemIndex` / `firstVisibleItemScrollOffset`）に依存し、
     * 実際にレイアウトしないと値が入らない。
     *
     * 判定は**先頭可視ブロックの本文**で行う。全画面はシステムバーを隠して
     * 表示域が変わるため、末尾可視ブロックは1つずれ得るが、引き継がれるのは
     * 先頭位置なのでそこを見る。
     */
    @Test
    fun 全画面はタブ側のスクロール位置を引き継ぐ() {
        val model = buildNoteSectionModel(LONG_BODY)
        lateinit var tabListState: LazyListState
        var fullscreen by mutableStateOf(false)

        composeRule.setContent {
            AppTheme(darkTheme = false) {
                // if の外に置いて、全画面へ切り替えても同じ状態を保つ。
                val listState = rememberLazyListState()
                remember { tabListState = listState }
                if (fullscreen) {
                    FullscreenNoteScreen(
                        uiState = loadedNote(LONG_BODY),
                        sectionModel = model,
                        imageLoader = null,
                        imageMeasurements = null,
                        tabListState = listState,
                        onExit = {},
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
                        onOpenNote = {},
                        onResolveNoteLink = { NoteLinkResolution.NotReady }
                    )
                } else {
                    ReaderTab(loadedNote(LONG_BODY), model, listState)
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle { runBlocking { tabListState.scrollToItem(TARGET_BLOCK) } }
        composeRule.waitForIdle()

        val visibleBlock = tabListState.firstVisibleItemIndex
        assertTrue("スクロールできていない（前提が崩れている）", visibleBlock > 0)
        composeRule.onNodeWithText(markerAt(visibleBlock), substring = true).assertIsDisplayed()

        composeRule.runOnIdle { fullscreen = true }
        composeRule.waitForIdle()

        // 全画面でも同じブロックが見えている＝位置が引き継がれた。
        composeRule.onNodeWithText(markerAt(visibleBlock), substring = true).assertIsDisplayed()
    }

    /**
     * 全画面に置く入口は ✎ だけで、押すと「この部分」のシートが全画面の上に出て書ける。
     * **シートに要約の行を出さない** — 要約は全画面に入る前のおさらい（→ features/note_fullscreen.md）。
     * **✎ は押した位置に残り、そこを押すとしまう**（判断5）。指で動かした後の位置でも同じ。シートの上端に「閉じる」は無い。
     */
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun 全画面の書く入口はシートを出しそこで書けて要約の行は出ない() {
        val model = buildNoteSectionModel(LONG_BODY)
        var sheetVisible by mutableStateOf(false)
        var openCalls = 0
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                FullscreenNoteScreen(
                    uiState = loadedNote(LONG_BODY).copy(
                        marginMemoState = MarginMemoState.Ready(memos = emptyList()),
                        isMarginMemoSheetVisible = sheetVisible
                    ),
                    sectionModel = model,
                    imageLoader = null,
                    imageMeasurements = null,
                    tabListState = rememberLazyListState(),
                    onExit = {},
                    onOpenMarginMemo = {
                        openCalls++
                        sheetVisible = true
                    },
                    onDismissMarginMemo = { sheetVisible = false },
                    memoDraft = MarginMemoDraft(),
                    onEditMarginMemo = { _, _, _ -> },
                    onQuoteMarginMemo = { _, _, _ -> },
                    onSubmitMarginMemo = {},
                    onDeleteMarginMemo = {},
                    memoFocusIntent = false,
                    onMemoFocusIntentChange = {},
                    onReadingProgress = { _, _, _, _ -> },
                    onOpenNote = {},
                    onResolveNoteLink = { NoteLinkResolution.NotReady }
                )
            }
        }
        composeRule.onNode(hasSetTextAction()).assertDoesNotExist()

        fun assertTogglesInPlace() {
            val at = composeRule.onNodeWithContentDescription("このノートのメモ").getUnclippedBoundsInRoot()
            composeRule.onNodeWithContentDescription("このノートのメモ").performClick()
            composeRule.waitForIdle()
            composeRule.onNode(hasSetTextAction()).assertIsDisplayed()

            val hide = composeRule.onNodeWithContentDescription("メモをしまう").getUnclippedBoundsInRoot()
            assertEquals("シートが出たら ✎ が動いた（左右）", at.left.value, hide.left.value, 1f)
            assertEquals("シートが出たら ✎ が動いた（上下）", at.top.value, hide.top.value, 1f)
            composeRule.onNodeWithContentDescription("メモをしまう").performClick()
            composeRule.waitForIdle()

            composeRule.onNode(hasSetTextAction()).assertDoesNotExist()
            val back = composeRule.onNodeWithContentDescription("このノートのメモ").getUnclippedBoundsInRoot()
            assertEquals("しまったら ✎ が動いた", at.top.value, back.top.value, 1f)
        }

        assertTogglesInPlace()
        assertEquals(1, openCalls)

        val before = composeRule.onNodeWithContentDescription("このノートのメモ").getUnclippedBoundsInRoot()
        composeRule.onNodeWithContentDescription("このノートのメモ").performTouchInput {
            swipe(start = center, end = center + Offset(-100.dp.toPx(), -200.dp.toPx()), durationMillis = 300)
        }
        composeRule.waitForIdle()
        // 動き始めるまでの遊びがあるので、指の動いた分とは少しずれる。
        val after = composeRule.onNodeWithContentDescription("このノートのメモ").getUnclippedBoundsInRoot()
        assertTrue("✎ を指で動かせず、下の字を読めない", before.left - after.left > 60.dp && before.top - after.top > 150.dp)
        assertEquals("動かして離しただけでシートが出た", 1, openCalls)
        assertTogglesInPlace()

        // 物理キーボードでも選んで押せる。押せなくても見た目は変わらず、全画面から書く手段が無くなる。
        // 端末がタッチ操作の状態だと、押せる部品はフォーカスを受けない。
        try {
            InstrumentationRegistry.getInstrumentation().setInTouchMode(false)
            composeRule.waitForIdle()
            val memo = composeRule.onNodeWithContentDescription("このノートのメモ")
            memo.performSemanticsAction(SemanticsActions.RequestFocus)
            memo.assertIsFocused()
            memo.performKeyInput { pressKey(Key.Enter) }
            composeRule.waitForIdle()
        } finally {
            InstrumentationRegistry.getInstrumentation().setInTouchMode(true)
        }
        assertEquals("キーボードで押してもシートが出ない", 3, openCalls)
        composeRule.onNode(hasSetTextAction()).assertIsDisplayed()
        composeRule.onNodeWithText("この節を要約").assertDoesNotExist()
        composeRule.onNodeWithText("閉じる").assertDoesNotExist()
    }

    /**
     * 読書進捗は、実際に見えているブロックを総数つきで報告する。
     *
     * **JVMでは書けない** — 何が可視かは実測でしか決まらない。
     * ここで固定するのは値そのものではなく**報告の整合性**
     * （index が総数の範囲に収まる／総数がモデルと一致する）。
     */
    @Test
    fun 読書進捗は総ブロック数と整合する範囲で報告される() {
        val model = buildNoteSectionModel(LONG_BODY)
        val reports = mutableListOf<Pair<Int, Int>>()

        composeRule.setContent {
            AppTheme(darkTheme = false) {
                ReaderTab(
                    state = loadedNote(LONG_BODY),
                    model = model,
                    listState = rememberLazyListState(),
                    onReadingProgress = { index, _, total, _ -> reports += index to total }
                )
            }
        }
        composeRule.waitForIdle()

        assertTrue("進捗が1件も報告されていない", reports.isNotEmpty())
        reports.forEach { (index, total) ->
            assertEquals("総ブロック数がモデルと一致しない", model.blocks.size, total)
            assertTrue("報告された index が総数の範囲外: $index / $total", index in 0 until total)
        }
    }


    // --- 寸法未確定の画像より後ろを報告しない --------------------------------

    /**
     * **測定を待っている間は、画像より後ろの進捗を報告しない。**
     *
     * 画像は寸法が取れるまで画面1枚ぶんで確保するが、**それは元画像の高さの上限ではない。**
     * 縦長画像なら実際は画面2〜3枚ぶんになり得るので、確保が足りない間に
     * スクロールすると**まだ読んでいない後続ブロックが可視になる。**
     * 最深到達点は後から下がらないため、この誤りはサイドカーへ永続化される。
     *
     * **JVMでは書けない** — 何が可視かは実測でしか決まらない。
     */
    @Test
    fun 寸法未確定の画像より後ろは進捗を報告しない() {
        val loader = PendingImageLoader()
        val model = buildNoteSectionModel(IMAGE_BODY)
        val measurements = NoteImageMeasurements()
        val reports = mutableListOf<Int>()
        lateinit var listState: LazyListState

        composeRule.setContent {
            AppTheme(darkTheme = false) {
                listState = rememberLazyListState()
                ReaderTab(
                    state = loadedNote(IMAGE_BODY),
                    model = model,
                    listState = listState,
                    loader = loader,
                    measurements = measurements,
                    onReadingProgress = { index, _, _, _ -> reports += index }
                )
            }
        }
        composeRule.waitForIdle()

        // 測定を止めたまま、画像より後ろへスクロールする。
        composeRule.runOnIdle { runBlocking { listState.scrollToItem(model.blocks.size - 1) } }
        composeRule.waitForIdle()

        assertTrue(
            "寸法未確定の画像より後ろが報告された: $reports（画像は index $IMAGE_BLOCK_INDEX）",
            reports.none { it > IMAGE_BLOCK_INDEX }
        )

        // 測定が終われば報告は再開する（常に止めたままにはしない）。
        // **先に画像へ戻す** — 画面外にある間は Composable ごと破棄されており、
        // 測定コルーチンも動いていないので、settle() だけでは記録されない。
        composeRule.runOnIdle { runBlocking { listState.scrollToItem(0) } }
        composeRule.waitForIdle()
        composeRule.runOnIdle { loader.settle(width = 800, height = 600) }
        composeRule.waitForIdle()

        composeRule.runOnIdle { runBlocking { listState.scrollToItem(model.blocks.size - 1) } }
        composeRule.waitForIdle()

        assertTrue("測定後も報告が再開しない: $reports", reports.any { it > IMAGE_BLOCK_INDEX })
    }

    /**
     * **続きから読むで画像を飛び越しても、その後の進捗は報告される**（→ features/reunion_card.md 判断6）。
     *
     * 飛び越した画像は描画されないので、描画の中の測定では測られない。未測定の画像より後ろは報告しない契約なので、
     * 送るときに飛び越した画像を測らないと、再開した後に読んだところが痕跡へ残らない。
     */
    @Test
    fun 続きから読むで画像を飛び越しても測り終えれば進捗を報告する() {
        val loader = FixedImageLoader(NoteImageMeasurement.Measured(width = 800, height = 2_400))
        val reports = showResumableNote(loader)

        composeRule.onNodeWithText("続きから読む").performClick()
        composeRule.waitForIdle()

        assertTrue("送った先の進捗が報告されない: $reports", reports.any { it >= RESUME_TARGET })
        assertTrue("飛び越した画像を測っていない", loader.measureCount >= 1)
    }

    /** **測り終えるまでは、飛んだ先も報告しない。** 止める検査そのものは緩めていない。 */
    @Test
    fun 続きから読むで飛び越した画像を測り終えるまでは飛んだ先を報告しない() {
        val loader = PendingImageLoader()
        val reports = showResumableNote(loader)

        composeRule.onNodeWithText("続きから読む").performClick()
        composeRule.waitForIdle()

        assertTrue("飛び越した画像を測りに行っていない", loader.measureCount >= 1)
        assertTrue(
            "測り終える前に画像より後ろが報告された: $reports（画像は index $RESUME_IMAGE_INDEX）",
            reports.none { it > RESUME_IMAGE_INDEX }
        )
    }

    /**
     * **測定待ちの間に全画面へ移っても、全画面が測り終えて報告を再開する**（修正レビューで固定した受理条件）。
     *
     * 通常画面のスコープで測っていたころは、画面が破棄された時点で測定がキャンセルされ、
     * 飛び越した画像は全画面でも画面外なので二度と測られなかった。
     * **実 NavHost ではなく、同じ位置を共有する2つの画面を切り替えて通常画面を破棄する。**
     */
    @Test
    fun 続きから読むの測定待ちで全画面へ移っても全画面で測り終えて進捗を報告する() {
        val loader = PendingImageLoader()
        val (reports, fullscreen) = showResumableNoteWithFullscreen(loader)

        composeRule.onNodeWithText("続きから読む").performClick()
        composeRule.waitForIdle()
        composeRule.runOnIdle { fullscreen.value = true }
        composeRule.waitForIdle()
        assertTrue("測り終える前に報告された: $reports", reports.none { it > RESUME_IMAGE_INDEX })

        composeRule.runOnIdle { loader.settle(width = 800, height = 2_400) }
        composeRule.waitForIdle()

        assertTrue("全画面で報告が再開しない: $reports", reports.any { it >= RESUME_TARGET })
    }

    /** 全画面から通常画面へ戻った場合も、同じ依頼を拾って回復する。カードの再押下も画像へ戻る操作も要らない。 */
    @Test
    fun 続きから読むの測定待ちで全画面から戻っても通常画面で測り終えて進捗を報告する() {
        val loader = PendingImageLoader()
        val (reports, fullscreen) = showResumableNoteWithFullscreen(loader)

        composeRule.onNodeWithText("続きから読む").performClick()
        composeRule.waitForIdle()
        composeRule.runOnIdle { fullscreen.value = true }
        composeRule.waitForIdle()
        composeRule.runOnIdle { fullscreen.value = false }
        composeRule.waitForIdle()

        composeRule.runOnIdle { loader.settle(width = 800, height = 2_400) }
        composeRule.waitForIdle()

        assertTrue("通常画面で報告が再開しない: $reports", reports.any { it >= RESUME_TARGET })
    }

    /** 通常画面と全画面を、同じ一覧の位置と同じ測定の入れ物で切り替えられるように出す。 */
    private fun showResumableNoteWithFullscreen(
        loader: NoteImageLoader
    ): Pair<MutableList<Int>, androidx.compose.runtime.MutableState<Boolean>> {
        val model = buildNoteSectionModel(RESUME_IMAGE_BODY)
        val measurements = NoteImageMeasurements()
        val reports = mutableListOf<Int>()
        val fullscreen = mutableStateOf(false)
        val state = resumableState()
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                val listState = rememberLazyListState()
                if (fullscreen.value) {
                    FullscreenNoteScreen(
                        uiState = state,
                        sectionModel = model,
                        imageLoader = loader,
                        imageMeasurements = measurements,
                        tabListState = listState,
                        onExit = {},
                        onOpenMarginMemo = {},
                        onDismissMarginMemo = {},
                        memoDraft = MarginMemoDraft(),
                        onEditMarginMemo = { _, _, _ -> },
                        onQuoteMarginMemo = { _, _, _ -> },
                        onSubmitMarginMemo = {},
                        onDeleteMarginMemo = {},
                        memoFocusIntent = false,
                        onMemoFocusIntentChange = {},
                        onReadingProgress = { index, _, _, _ -> reports += index },
                        onOpenNote = {},
                        onResolveNoteLink = { NoteLinkResolution.NotReady }
                    )
                } else {
                    ReaderTab(
                        state = state,
                        model = model,
                        listState = listState,
                        loader = loader,
                        measurements = measurements,
                        onReadingProgress = { index, _, _, _ -> reports += index }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        return reports to fullscreen
    }

    private fun resumableState() = loadedNote(RESUME_IMAGE_BODY).copy(
        readingTraceCard = ReadingTraceCard(
            visitCount = 2,
            lastVisitAtMillis = 0L,
            lastSectionTitle = null,
            lastProgressPercent = 90,
            resumeBlockIndex = RESUME_TARGET
        )
    )

    /** 画像を第[RESUME_IMAGE_INDEX]ブロックに持つ長い本文を、送り先つきの再会カードと一緒に出す。 */
    private fun showResumableNote(loader: NoteImageLoader): MutableList<Int> {
        val model = buildNoteSectionModel(RESUME_IMAGE_BODY)
        val measurements = NoteImageMeasurements()
        val reports = mutableListOf<Int>()
        val state = resumableState()
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                ReaderTab(
                    state = state,
                    model = model,
                    listState = rememberLazyListState(),
                    loader = loader,
                    measurements = measurements,
                    onReadingProgress = { index, _, _, _ -> reports += index }
                )
            }
        }
        composeRule.waitForIdle()
        assertTrue("最初の画面に画像が入っている（飛び越しにならない）: $reports", reports.none { it >= RESUME_IMAGE_INDEX })
        return reports
    }

    /**
     * **全画面へ入っても測り直さない。**
     *
     * 全画面は位置を引き継ぐのに新しいコンポジションなので、寸法を共有しないと
     * **入った瞬間に未計測へ戻る**。その状態で引き継いだオフセットが仮の高さを超えると、
     * 後続ブロックが可視になって到達率が水増しされる。
     */
    @Test
    fun 全画面へ入っても画像の寸法を測り直さない() {
        val loader = PendingImageLoader()
        val model = buildNoteSectionModel(IMAGE_BODY)
        val measurements = NoteImageMeasurements()
        var fullscreen by mutableStateOf(false)

        composeRule.setContent {
            AppTheme(darkTheme = false) {
                val listState = rememberLazyListState()
                if (fullscreen) {
                    FullscreenNoteScreen(
                        uiState = loadedNote(IMAGE_BODY),
                        sectionModel = model,
                        imageLoader = loader,
                        imageMeasurements = measurements,
                        tabListState = listState,
                        onExit = {},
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
                        onOpenNote = {},
                        onResolveNoteLink = { NoteLinkResolution.NotReady }
                    )
                } else {
                    ReaderTab(
                        state = loadedNote(IMAGE_BODY),
                        model = model,
                        listState = listState,
                        loader = loader,
                        measurements = measurements
                    )
                }
            }
        }
        composeRule.runOnIdle { loader.settle(width = 800, height = 600) }
        composeRule.waitForIdle()
        val readOnce = loader.readCount

        composeRule.runOnIdle { fullscreen = true }
        composeRule.waitForIdle()

        // **見るのは「読み直したか」であって「呼んだか」ではない。** 呼び出しは
        // 世代が変わっていないことの確認に要る（→ 上書き後の縦横比のテスト）。
        assertEquals(
            "全画面でヘッダを読み直している（寸法が共有されていない）",
            readOnce,
            loader.readCount
        )
        assertTrue(
            "全画面で測り直している（寸法が共有されていない）",
            measurements.measuredReferences().isNotEmpty()
        )
    }

    /**
     * **上書きで縦横比が変わったら、確保する高さも新しい比率になる。**
     *
     * 共有の入れ物は参照文字列だけを鍵にするので、旧測定が残っていると
     * 新しいBitmapを**古い比率の枠へ**収めてしまう。Gateway単体のテストでは
     * この面を通らない（表示側のキャッシュを経由しないため）。
     */
    @Test
    fun 上書きで縦横比が変わったら確保高も新しい比率になる() {
        val model = buildNoteSectionModel(IMAGE_BODY)
        val measurements = NoteImageMeasurements()
        val block = model.blocks.filterIsInstance<MarkdownBlock.Image>().first()
        // 上書き前の測定（4:3）を共有済みにする。
        measurements.record(block, NoteImageMeasurement.Measured(width = 400, height = 300))
        // 上書き後は縦長（2:3）。
        val loader = FixedImageLoader(NoteImageMeasurement.Measured(width = 400, height = 600))

        composeRule.setContent {
            AppTheme(darkTheme = false) {
                ReaderTab(
                    state = loadedNote(IMAGE_BODY),
                    model = model,
                    listState = rememberLazyListState(),
                    loader = loader,
                    measurements = measurements
                )
            }
        }
        composeRule.waitForIdle()

        val bounds = composeRule
            .onNodeWithContentDescription("photo.png", substring = true)
            .getUnclippedBoundsInRoot()
        val ratio = (bounds.bottom - bounds.top).value / (bounds.right - bounds.left).value

        assertTrue(
            "旧測定の比率のまま描いている（縦横比 $ratio、期待は約1.5）",
            ratio in 1.3f..1.7f
        )
    }

    /**
     * **確かめ終えるまでBitmapを読み始めない。**
     *
     * 共有された旧寸法で先に復号すると、新しいBitmapが古い比率の枠へ収まった状態が
     * **見えている時間**になる。最終状態だけを見るテストでは通ってしまうので、
     * 測定をゲートで止めて完了前後の両方を観測する。
     */
    @Test
    fun 再確認が終わるまでBitmapを読み始めない() {
        val model = buildNoteSectionModel(IMAGE_BODY)
        val measurements = NoteImageMeasurements()
        val block = model.blocks.filterIsInstance<MarkdownBlock.Image>().first()
        // 上書き前の測定を共有済みにする（全画面へ入り直した状況）。
        measurements.record(block, NoteImageMeasurement.Measured(width = 400, height = 300))
        val loader = PendingImageLoader()

        composeRule.setContent {
            AppTheme(darkTheme = false) {
                ReaderTab(
                    state = loadedNote(IMAGE_BODY),
                    model = model,
                    listState = rememberLazyListState(),
                    loader = loader,
                    measurements = measurements
                )
            }
        }
        composeRule.waitForIdle()

        assertEquals("再確認の完了前に読み込みを始めている", 0, loader.loadCount)

        composeRule.runOnIdle { loader.settle(width = 400, height = 600) }
        composeRule.waitForIdle()

        assertTrue("再確認が終わっても読み込みが始まらない", loader.loadCount > 0)
    }

    /**
     * **失敗した測定でも、新しいコンポジションでは確かめ直す。**
     *
     * 「高さが確定した」ことと「もう試さない」ことを畳むと、TTL後に画像を足しても
     * プロバイダが復旧しても、失敗表示がノート切替まで残る。
     */
    @Test
    fun 失敗した測定でも新しいコンポジションで確かめ直す() {
        val model = buildNoteSectionModel(IMAGE_BODY)
        val measurements = NoteImageMeasurements()
        val block = model.blocks.filterIsInstance<MarkdownBlock.Image>().first()
        // 前回は見つからなかった、という共有状態から始める。
        measurements.record(block, NoteImageMeasurement.Failed(NoteImageFailure.NotFound))
        val loader = FixedImageLoader(NoteImageMeasurement.Measured(width = 400, height = 300))

        composeRule.setContent {
            AppTheme(darkTheme = false) {
                ReaderTab(
                    state = loadedNote(IMAGE_BODY),
                    model = model,
                    listState = rememberLazyListState(),
                    loader = loader,
                    measurements = measurements
                )
            }
        }
        composeRule.waitForIdle()

        assertTrue("失敗を共有していると測り直さない", loader.measureCount > 0)
        composeRule
            .onNodeWithContentDescription("photo.png", substring = true)
            .assertIsDisplayed()
    }

    /**
     * 測定を保留したまま止められるローダ。**未計測の状態を作るために要る。**
     *
     * **本番の口と同じ契約にする** — 呼ばれること自体は安く、世代が変わったときだけ
     * ヘッダを読み直す（`NoteImageGateway` は世代を鍵にした寸法キャッシュを持つ）。
     * [measureCount]（呼ばれた回数）と [readCount]（実際に読んだ回数）を分けないと、
     * 「呼ばない」を守っているのか「読まない」を守っているのかが混ざる。
     */
    private class PendingImageLoader : NoteImageLoader {
        private val gate = CompletableDeferred<NoteImageMeasurement>()

        @Volatile
        var measureCount = 0
            private set

        @Volatile
        var readCount = 0
            private set

        @Volatile
        private var settled: NoteImageMeasurement? = null

        fun settle(width: Int, height: Int) {
            gate.complete(NoteImageMeasurement.Measured(width, height))
        }

        override suspend fun measure(image: MarkdownBlock.Image): NoteImageMeasurement {
            measureCount++
            settled?.let { return it }
            val measured = gate.await()
            readCount++
            settled = measured
            return measured
        }

        override suspend fun load(image: MarkdownBlock.Image, targetWidthPx: Int): NoteImageContent {
            loadCount++
            return NoteImageContent.Failed(NoteImageFailure.Broken)
        }

        @Volatile
        var loadCount = 0
            private set
    }

    /** 測定結果を即座に返すローダ。**上書き後の世代を演じる。** */
    private class FixedImageLoader(
        private val measurement: NoteImageMeasurement
    ) : NoteImageLoader {

        @Volatile
        var measureCount = 0
            private set

        override suspend fun measure(image: MarkdownBlock.Image): NoteImageMeasurement {
            measureCount++
            return measurement
        }

        override suspend fun load(image: MarkdownBlock.Image, targetWidthPx: Int): NoteImageContent =
            NoteImageContent.Loaded(
                Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).asImageBitmap()
            )
    }

    // --- 補助 -----------------------------------------------------------------

    /**
     * **低い横長の画面でも、再会カードが本文を隠さない**（→ features/rediscover.md 判断6）。
     *
     * 縦に積むと、見出し・操作ボタン・カードが先に高さを取り、本文は残りだけになる。
     * 左右2列なら本文は高さをまるごと使う。**カードは左列でスクロールして届く**ことも見る。
     * 枠は多くの端末の縦幅に収まる大きさで、低い横長の条件（高さ480dp未満・幅＞高さ）を作る。
     */
    @Test
    fun 低い横長の画面では再会カードがあっても本文が見える() {
        val state = loadedNote(BODY).copy(
            readingTraceCard = ReadingTraceCard(
                visitCount = 3,
                lastVisitAtMillis = 0L,
                lastSectionTitle = "見出し",
                lastProgressPercent = 50,
                // **本文の文言（[FIRST_PARAGRAPH]）をカードの文へ入れない。** 部分一致の検索が
                // カードにも当たり、本文が見えているかを判定できなくなる。
                aiSummary = "直前は導入を読んでいた。この先は説明が続き、例が3つ並ぶ。",
                aiSummaryKind = ReunionKind.Passage,
                hasMemos = true,
                resumeBlockIndex = 0
            )
        )
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                Box(modifier = Modifier.requiredSize(width = 400.dp, height = 300.dp)) {
                    ReaderTab(state, buildNoteSectionModel(BODY), rememberLazyListState())
                }
            }
        }

        composeRule.onNodeWithText(FIRST_PARAGRAPH, substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("読んだ").performScrollTo().assertIsDisplayed()
        // スクロールしても本文は隠れない（左列だけが動く）。
        composeRule.onNodeWithText(FIRST_PARAGRAPH, substring = true).assertIsDisplayed()
    }

    /**
     * **メモのある見出しの脇に、件数つきの印が出る**（→ features/margin_pane.md §5.6）。色だけにせず件数を読み上げ、
     * 押すとメモの面を出す（縦積みの窓ではシート）。
     */
    @Test
    fun メモのある見出しの脇に件数つきの印が出て_押すとメモの面を出す() {
        var opened = 0
        val state = loadedNote(BODY).copy(
            marginMemoState = MarginMemoState.Ready(memos = listOf(MarginMemo("見出しのメモ", 1L, "見出し")))
        )
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                ReaderTab(state, buildNoteSectionModel(BODY), rememberLazyListState(), onOpenMarginMemo = { opened++ })
            }
        }

        composeRule.onNodeWithContentDescription("この節のメモ 1件").performClick()
        composeRule.runOnIdle { assertEquals(1, opened) }
    }

    /**
     * **本文を上端まで送れない短い2節のノートでも、印の1回の操作で行き先の節のメモが見える**（→ features/margin_pane.md §5.6）。
     * 面の節は本文についていくが、短い節は上端まで来ないので、それを当てにすると「ほかの節」に畳まれたまま残る。
     *
     * **シートは閉じた状態から始める。** 入口が本番と同じく面を開く状態更新を通さないと、閉じた面から開けない不具合を踏めない
     * （最初から開いた面で組むと、半分の面に本文が削られて印にも届かなかった）。
     */
    @Test
    fun 短い2節のノートでも_閉じたシートから印で行き先の節のメモが見える() {
        setReaderWithSheet(loadedNote(SHORT_TWO_SECTIONS).withMemos(MarginMemo("節Bのメモ", 1L, "節B")), SHORT_TWO_SECTIONS)
        composeRule.onNodeWithText("節Bのメモ").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("この節のメモ 1件").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("節Bのメモ").assertIsDisplayed()
    }

    /**
     * **印は見る入口なので、残っていた「書いているつもり」で入力欄へフォーカスを戻さない**（→ features/margin_pane.md §5.4）。
     * 並べ読みで書いて置いた後に右を資料へ替えると、書きかけへ戻ったときのために書いているつもりは残る。
     * そのまま Fold を閉じて印を押すと、開いたシートが入力欄へフォーカスを戻し、キーボードでメモが畳まれていた。
     */
    @Test
    fun 書いているつもりが残っていても_印は入力欄へフォーカスを戻さずメモを見せる() {
        setReaderWithSheet(
            loadedNote(SHORT_TWO_SECTIONS).withMemos(MarginMemo("節Bのメモ", 1L, "節B")),
            SHORT_TWO_SECTIONS,
            memoFocusIntent = true
        )

        composeRule.onNodeWithContentDescription("この節のメモ 1件").performClick()
        composeRule.waitForIdle()

        composeRule.onNode(hasSetTextAction() and isFocused()).assertDoesNotExist()
        composeRule.onNodeWithText("節Bのメモ").assertIsDisplayed()
    }

    @Test
    fun 短い2節のノートでも_ペインで印から行き先の節のメモが見える() {
        val state = loadedNote(SHORT_TWO_SECTIONS).withMemos(MarginMemo("節Bのメモ", 1L, "節B"))
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Book) { window ->
                    ReaderTab(
                        state,
                        buildNoteSectionModel(SHORT_TWO_SECTIONS),
                        rememberLazyListState(),
                        marginPaneOpen = true,
                        window = window
                    )
                }
            }
        }
        composeRule.onNodeWithText("節Bのメモ").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("この節のメモ 1件").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("節Bのメモ").assertIsDisplayed()
    }

    /** **末尾の短い節**の印でも、閉じたシートから1回で行き先のメモが見える。本文はそこまで送れない。 */
    @Test
    fun 長いノートの末尾の短い節でも_閉じたシートから印で行き先の節のメモが見える() {
        val listState = LazyListState()
        setReaderWithSheet(
            loadedNote(LONG_WITH_SHORT_TAIL).withMemos(MarginMemo("付記のメモ", 1L, "付記")),
            LONG_WITH_SHORT_TAIL,
            listState
        )
        composeRule.runOnIdle { runBlocking { listState.scrollToItem(buildNoteSectionModel(LONG_WITH_SHORT_TAIL).blocks.lastIndex) } }
        composeRule.waitForIdle()

        composeRule.onNodeWithContentDescription("この節のメモ 1件").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("付記のメモ").assertIsDisplayed()
    }

    /** 再会カードの「前回のメモを見る」も、**閉じたシートから**1回でメモの並びまで届く。 */
    @Test
    fun 再会カードの前回のメモを見るで_閉じたシートからメモの並びが見える() {
        val state = loadedNote(SHORT_TWO_SECTIONS)
            .withMemos(MarginMemo("節Bのメモ", 1L, "節B"))
            .copy(readingTraceCard = MEMO_CARD)
        setReaderWithSheet(state, SHORT_TWO_SECTIONS)

        composeRule.onNodeWithText("前回のメモを見る").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("節Bのメモ").assertIsDisplayed()
    }

    /**
     * **Fold を開いて画面を作り直しても、シートで書いていた入力はシートのまま、フォーカスを保つ**（→ features/margin_pane.md §5.4）。
     * 開いた直後の初期状態は閉じた画面と同じで、ペインは自分からは開かない（→ features/fold_experience.md §6）。
     * 閉じた外画面ではペインは閉じている（外殻が閉じる）ので、開いてもペインの開閉は閉じたまま。
     * 閉じた外画面から本の形の窓へ替えたうえで、画面の作り直しと復元を通す。
     */
    @Test
    fun Foldを開いて画面を作り直しても_シートの入力はシートのままフォーカスを保つ() {
        val restoration = StateRestorationTester(composeRule)
        var opened by mutableStateOf(false)
        var state by mutableStateOf(loadedNote(SHORT_TWO_SECTIONS).withMemos().copy(isMarginMemoSheetVisible = true))
        restoration.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(if (opened) Posture.Book else Posture.Closed) { window ->
                    ReaderTab(
                        state,
                        buildNoteSectionModel(SHORT_TWO_SECTIONS),
                        rememberLazyListState(),
                        onOpenMarginMemo = { state = state.copy(isMarginMemoSheetVisible = true) },
                        onDismissMarginMemo = { state = state.copy(isMarginMemoSheetVisible = false) },
                        marginPaneOpen = false,
                        window = window
                    )
                }
            }
        }
        composeRule.onNode(hasSetTextAction()).performClick()
        composeRule.onNode(hasSetTextAction()).assertIsFocused()

        composeRule.runOnIdle { opened = true }
        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.runOnIdle { assertEquals("開いただけでシートをしまった", true, state.isMarginMemoSheetVisible) }
        composeRule.onNode(hasSetTextAction() and isFocused()).assertExists()
    }

    /**
     * **面が出ていなければ、まだ頼んでいない節の要約ボタンは要約を始めるだけで、面を出さない**（→ features/margin_pane.md §5.4）。
     * 頼んだ節で押すと、シートを出して見せに行く。**ペインを出せる窓でペインが閉じていても、ペインは出さない。**
     * 見開きのタブを選んだ本の形では本文の見開きになり（→ features/note_spread.md）、ボタンはつまみで呼ぶ帯の中にある。
     */
    @Test
    fun 要約ボタンは_頼んでいない節では面を出さず_頼んだ節ではシートを出す() {
        var openCalls = 0
        val requests = mutableListOf<Pair<SectionRef, Boolean>>()
        var state by mutableStateOf(loadedNote(SHORT_TWO_SECTIONS).withMemos())
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Book) { window ->
                    ReaderTab(
                        state,
                        buildNoteSectionModel(SHORT_TWO_SECTIONS),
                        rememberLazyListState(),
                        onOpenMarginMemo = { openCalls++ },
                        onRequestAllSectionSummaries = { section, quietly -> requests += section to quietly },
                        marginPaneOpen = false,
                        window = window,
                        spreadSelected = true
                    )
                }
            }
        }

        openDeskBar()
        composeRule.onNodeWithContentDescription("全節を要約").performClick()
        composeRule.waitForIdle()
        assertEquals("面を出さずに頼んだことを伝えていない", listOf(SectionRef("節A") to true), requests)
        assertEquals("頼んでいない節で面を出した", 0, openCalls)
        composeRule.onNode(hasSetTextAction()).assertDoesNotExist()

        state = state.copy(
            sectionChat = SectionChatState(
                listOf(SectionSummary(SectionRef("節A"), requestId = 1, sectionTitle = "節A", sectionContext = "", summary = "要約")),
                SectionBatch(listOf(SectionRef("節A")))
            )
        )
        openDeskBar()
        composeRule.onNodeWithContentDescription("全節の要約あり。タップで開く").performClick()
        composeRule.waitForIdle()
        assertEquals("頼んだ節でシートを出さなかった", 1, openCalls)
        composeRule.onNode(hasSetTextAction()).assertDoesNotExist()
    }

    /**
     * **記号はノート全体の状態を示す**（→ features/section_ai_chat.md §5）。生成中は作るものが無いので見に行き、
     * 部分的に作って止まったら面を出さずに続きを頼む。数は記号に添え、丸の幅が伸びる。
     */
    @Test
    fun 全節の記号は_生成中はシートで見せ_部分的に止まったら面を出さず続きを頼む() {
        var openCalls = 0
        val requests = mutableListOf<Boolean>()
        val targets = listOf(SectionRef("節A"), SectionRef("節B"))
        var state by mutableStateOf(
            loadedNote(SHORT_TWO_SECTIONS).withMemos()
                .copy(sectionChat = SectionChatState(batch = SectionBatch(targets, isRunning = true)))
        )
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Book) { window ->
                    ReaderTab(
                        state,
                        buildNoteSectionModel(SHORT_TWO_SECTIONS),
                        rememberLazyListState(),
                        onOpenMarginMemo = { openCalls++ },
                        onRequestAllSectionSummaries = { _, quietly -> requests += quietly },
                        marginPaneOpen = false,
                        window = window,
                        spreadSelected = true
                    )
                }
            }
        }

        openDeskBar()
        composeRule.onNodeWithContentDescription("全節を要約中。2節中0節まで。タップで開く")
            .assertWidthIsAtLeast(48.dp)
            .performClick()
        composeRule.waitForIdle()
        assertEquals("生成中に押してシートを出さなかった", 1, openCalls)

        state = state.copy(
            sectionChat = SectionChatState(
                listOf(SectionSummary(SectionRef("節A"), requestId = 1, sectionTitle = "節A", sectionContext = "", summary = "要約")),
                SectionBatch(targets)
            )
        )
        openDeskBar()
        composeRule.onNodeWithContentDescription("全節の要約。2節中1節まで。タップで続きを作る").performClick()
        composeRule.waitForIdle()
        assertEquals("続きを頼んだのにシートを出した", 1, openCalls)
        assertEquals("面を出さずに続きを頼んでいない", listOf(false, true), requests)
    }

    /** **読み進めて節が替わったら画面が伝える**（全節の間はその節を次に作る）。 */
    @Test
    fun 面の節が替わると全節へ伝える() {
        val changes = mutableListOf<SectionRef?>()
        val body = (0 until 3).joinToString("\n\n") { section ->
            "# 節$section\n\n" + (0 until 30).joinToString("\n\n") { "${markerAt(it)} の本文です。" }
        }
        val model = buildNoteSectionModel(body)
        lateinit var listState: LazyListState
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                val state = rememberLazyListState()
                remember { listState = state }
                ReaderTab(loadedNote(body).withMemos(), model, state, onSummaryFaceSectionChange = { changes += it })
            }
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle { runBlocking { listState.scrollToItem(model.startBlockOf(SectionRef("節1"))!! + 5) } }
        composeRule.waitForIdle()
        composeRule.waitUntil(5_000) { changes.lastOrNull() == SectionRef("節1") }
    }

    /**
     * **面を出さずに頼んだ節の、端末AIが使えない理由は、その節を映しているときにだけ面を開いて見せる**（→ features/margin_pane.md §5.4）。
     * 理由が届く前に次の節まで読み進めていれば、そこでは開かない — 面は今の本文の節を映すので、開くと理由の無い面が出る。
     * 頼んだ節へ戻ると開き、理由が見える。
     */
    @Test
    fun 頼んだ節の利用不可の理由は_読み進めた先のまだ頼んでいない節では開かず_戻ると見せる() {
        noticeAfterReadingOn(secondHasSummary = false)
    }

    /** 読み進めた先の節が別の要約を持っていても、その要約で面を開かない。上の検査と対にする。 */
    @Test
    fun 頼んだ節の利用不可の理由は_読み進めた先が要約を持っていても開かず_戻ると見せる() {
        noticeAfterReadingOn(secondHasSummary = true)
    }

    /** 閉じると、選んで出した目次が、頼んでいない余白のシートに替わる。目次を閉じた後には見せる（対照）。 */
    @Test
    fun 目次のシートの間に利用不可の理由が届いても目次を閉じず_閉じた後に見せる() {
        var place by mutableStateOf(FolderContentsPlace.Sheet)
        var state by mutableStateOf(
            loadedNote(SHORT_TWO_SECTIONS).withMemos().withSummaries(listOf(quietRequest(SectionRef("節A"), requestId = 1)))
        )
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                Box(modifier = Modifier.requiredSize(width = 400.dp, height = 720.dp)) {
                    ReaderTab(
                        state,
                        remember { buildNoteSectionModel(SHORT_TWO_SECTIONS) },
                        rememberLazyListState(),
                        onOpenMarginMemo = { state = state.copy(isMarginMemoSheetVisible = true) },
                        onAcknowledgeSectionSummaryNotice = { id -> state = state.acknowledging(id) },
                        contentsPlace = place,
                        onContentsPlaceChange = { place = it },
                        onFindContents = { TWO_PAGES }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        state = state.withNoticeArrived(requestId = 1)
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertEquals(FolderContentsPlace.Sheet, place)
            assertFalse("目次の上から余白のシートを出した", state.isMarginMemoSheetVisible)
        }

        place = FolderContentsPlace.Closed
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertTrue("目次を閉じても理由を見せない", state.isMarginMemoSheetVisible) }
    }

    /** 第一の節で面を出さずに頼み、状態確認の結果が届く前に第二の節まで読み進め、そこで第一の利用不可の理由を届ける。 */
    private fun noticeAfterReadingOn(secondHasSummary: Boolean) {
        val model = buildNoteSectionModel(LONG_WITH_SHORT_TAIL)
        val secondHeading = model.blocks.indices.first { model.sectionRefAt(it) == SECOND }
        val listState = LazyListState()
        val acknowledged = mutableListOf<Long>()
        val second = SectionSummary(SECOND, requestId = 2, sectionTitle = "第二", sectionContext = "", summary = "第二の要約")
        var state by mutableStateOf(
            loadedNote(LONG_WITH_SHORT_TAIL).withMemos().withSummaries(
                listOfNotNull(quietRequest(FIRST, requestId = 1), second.takeIf { secondHasSummary })
            )
        )
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                Box(modifier = Modifier.requiredSize(width = 400.dp, height = 900.dp)) {
                    ReaderTab(
                        state,
                        model,
                        listState,
                        onOpenMarginMemo = { state = state.copy(isMarginMemoSheetVisible = true) },
                        onDismissMarginMemo = { state = state.copy(isMarginMemoSheetVisible = false) },
                        onAcknowledgeSectionSummaryNotice = { id ->
                            acknowledged += id
                            state = state.acknowledging(id)
                        }
                    )
                }
            }
        }
        composeRule.runOnIdle { runBlocking { listState.scrollToItem(secondHeading) } }
        composeRule.waitForIdle()

        state = state.withNoticeArrived(requestId = 1)
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertFalse("読み進めた先の節で面を開いた", state.isMarginMemoSheetVisible) }
        assertEquals("読み進めた先の節で見せたことにした", emptyList<Long>(), acknowledged)

        composeRule.runOnIdle { runBlocking { listState.scrollToItem(0) } }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertTrue("頼んだ節へ戻っても面を開かない", state.isMarginMemoSheetVisible) }
        composeRule.onNodeWithText(NOTICE_MESSAGE).performScrollTo().assertIsDisplayed()
        assertEquals(listOf(1L), acknowledged)
    }

    /**
     * **状態確認の途中で画面を作り直しても、届いた理由を一度だけ見せる**（→ features/margin_pane.md §5.4）。
     * 見せたかどうかは要約の状態（ViewModel の寿命）が持つ。見せた後に作り直しても、もう開かない。
     */
    @Test
    fun 状態確認の途中で画面を作り直しても_届いた理由を一度だけ見せる() {
        val restoration = StateRestorationTester(composeRule)
        var opens = 0
        val acknowledged = mutableListOf<Long>()
        var state by mutableStateOf(
            loadedNote(SHORT_TWO_SECTIONS).withMemos().withSummaries(listOf(quietRequest(SectionRef("節A"), requestId = 1)))
        )
        restoration.setContent {
            AppTheme(darkTheme = false) {
                Box(modifier = Modifier.requiredSize(width = 400.dp, height = 900.dp)) {
                    ReaderTab(
                        state,
                        buildNoteSectionModel(SHORT_TWO_SECTIONS),
                        rememberLazyListState(),
                        onOpenMarginMemo = {
                            opens++
                            state = state.copy(isMarginMemoSheetVisible = true)
                        },
                        onDismissMarginMemo = { state = state.copy(isMarginMemoSheetVisible = false) },
                        onAcknowledgeSectionSummaryNotice = { id ->
                            acknowledged += id
                            state = state.acknowledging(id)
                        }
                    )
                }
            }
        }

        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        state = state.withNoticeArrived(requestId = 1)
        composeRule.waitForIdle()
        assertEquals("作り直した後に届いた理由で面を開かない", 1, opens)
        assertEquals(listOf(1L), acknowledged)
        composeRule.onNodeWithText(NOTICE_MESSAGE).performScrollTo().assertIsDisplayed()

        state = state.copy(isMarginMemoSheetVisible = false)
        composeRule.waitForIdle()
        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        assertEquals("見せた理由で、作り直すたびに面を開く", 1, opens)
    }

    /**
     * **机の形（余白ペイン・本文の見開き）が出ているかを外殻へ知らせる**（→ features/margin_pane.md §5.1・features/note_spread.md）。
     * 外殻はこれでタブのレールを畳む。見開きのタブを選んだままペインを閉じると見開きになるので、畳んだまま。
     * ノートのタブ（ふだんの画面）へ戻すか、閉じた外画面へ替えて縦積みになると、出ていないことを知らせてレールを戻させる。
     */
    @Test
    fun 机の形が出ているかを外殻へ知らせ_縦積みになると戻す() {
        val reports = mutableListOf<Boolean>()
        var paneOpen by mutableStateOf(true)
        var spread by mutableStateOf(true)
        var opened by mutableStateOf(true)
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(if (opened) Posture.Book else Posture.Closed) { window ->
                    ReaderTab(
                        loadedNote(SHORT_TWO_SECTIONS).withMemos(),
                        buildNoteSectionModel(SHORT_TWO_SECTIONS),
                        rememberLazyListState(),
                        marginPaneOpen = paneOpen,
                        window = window,
                        onMarginPaneVisibleChange = { reports += it },
                        spreadSelected = spread
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).assertExists()
        assertEquals("ペインが出ているのに知らせていない: $reports", true, reports.lastOrNull())

        paneOpen = false
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).assertDoesNotExist()
        assertEquals("見開きなのに畳むのをやめさせた: $reports", true, reports.lastOrNull())

        spread = false
        composeRule.waitForIdle()
        assertEquals("ふだんの画面へ戻したのに知らせていない: $reports", false, reports.lastOrNull())

        spread = true
        composeRule.waitForIdle()
        opened = false
        composeRule.waitForIdle()
        assertEquals("縦積みになったのに知らせていない: $reports", false, reports.lastOrNull())
    }

    /**
     * **横の折り目（卓上の形）では机を組まず、縦に積む**（→ docs/dev/system/fold_experience.md §6）。ペインを開いていても
     * 入力欄は出ず、外殻へはペインが出ていないと知らせ、✎ はシートを出す。
     * テストが渡した折り目で並べ方が決まることの裏側でもある — 実窓の折り目を読んでいると、縦に持った内側の画面ではペインが出て落ちる。
     * **JVMでは書けない** — 渡した折り目が並べ方と ✎ の行き先まで届くかは、画面を組んでみないと出ない。
     */
    @Test
    fun 横の折り目では机を組まず_ペインを出さずにメモはシートで出す() {
        val reports = mutableListOf<Boolean>()
        var sheetOpens = 0
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Tabletop) { window ->
                    ReaderTab(
                        loadedNote(SHORT_TWO_SECTIONS).withMemos(),
                        buildNoteSectionModel(SHORT_TWO_SECTIONS),
                        rememberLazyListState(),
                        onOpenMarginMemo = { sheetOpens++ },
                        marginPaneOpen = true,
                        window = window,
                        onMarginPaneVisibleChange = { reports += it }
                    )
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.onNode(hasSetTextAction()).assertDoesNotExist()
        assertEquals("ペインを出していないのに出ていると知らせた: $reports", listOf(false), reports.distinct())

        // 箱の右端は狭い窓では窓の外へ出るので、座標に頼らず押す。
        composeRule.onNodeWithContentDescription("このノートのメモ").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.runOnIdle { assertEquals("✎ がシートを出さなかった", 1, sheetOpens) }
    }

    // ── 机の画面（→ features/margin_pane.md §5.1）───────────────────────────

    /**
     * **✎ の後の机の画面では、見出しと操作の行を出さない。** つまみを指で押しても帯は出ず、下へ払うと出る。
     * 帯のボタンを押すと、その操作をしてから帯がしまう。
     */
    @Test
    fun 机の画面では操作を出さず_つまみを押しても帯は出ず_下へ払うと出て_ボタンを押すとしまう() {
        var randoms = 0
        setDesk(onRandomNote = { randoms++ })
        composeRule.onNodeWithText("Rediscover").assertDoesNotExist()
        composeRule.onNodeWithText("別のノートをひらく").assertDoesNotExist()

        composeRule.onNodeWithContentDescription("操作を出す").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("別のノートをひらく").assertDoesNotExist()

        openDeskBar()
        composeRule.onNodeWithText("Rediscover").assertIsDisplayed()
        composeRule.onNodeWithText("別のノートをひらく").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(1, randoms)
        composeRule.onNodeWithText("別のノートをひらく").assertDoesNotExist()
    }

    /** つまみを下へ払うと帯が出て、帯のつまみを上へ払うとしまう。帯が出ている間に本文に触れてもしまう。 */
    @Test
    fun 机の画面ではつまみを下へ払うと帯が出て_上へ払うか本文に触れるとしまう() {
        setDesk()

        composeRule.onNodeWithContentDescription("操作を出す").performTouchInput { swipeDown(startY = top, endY = bottom + 300f) }
        composeRule.onNodeWithText("別のノートをひらく").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("操作をしまう").performTouchInput { swipeUp(startY = bottom, endY = top - 300f) }
        composeRule.onNodeWithText("別のノートをひらく").assertDoesNotExist()

        // 本文に触れる。帯は右の面の上に重なるので、左の面の中ほどを押す。
        // 箱の下端の近くは画面下のバーを避ける余白で、左の面の外になる。
        openDeskBar()
        composeRule.onNodeWithText("別のノートをひらく").assertIsDisplayed()
        composeRule.onNodeWithTag(DESK_TAG).performTouchInput { click(Offset(x = 100.dp.toPx(), y = centerY + 60.dp.toPx())) }
        composeRule.onNodeWithText("別のノートをひらく").assertDoesNotExist()
    }

    /**
     * **短く素早く払う（フリック）でも帯が出入りする。** 払った量を指が動き始めてからしか数えず距離だけで決めていたときは、
     * 押せば開閉するのにフリックでは何も起きなかった（実機で観測）。20dp を 40ms で払う。
     */
    @Test
    fun 机の画面ではつまみを短くフリックしても帯が出て_帯のつまみをフリックするとしまう() {
        setDesk()

        composeRule.onNodeWithContentDescription("操作を出す").performTouchInput {
            swipeDown(startY = centerY, endY = centerY + 20.dp.toPx(), durationMillis = 40)
        }
        composeRule.onNodeWithText("別のノートをひらく").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("操作をしまう").performTouchInput {
            swipeUp(startY = centerY, endY = centerY - 20.dp.toPx(), durationMillis = 40)
        }
        composeRule.onNodeWithText("別のノートをひらく").assertDoesNotExist()
    }

    /**
     * **帯のどこからでも上へ払うとしまう。** 「Rediscover」の見出しの上から短く払う。下端のつまみだけで受けていたときは、
     * 帯の本体を払っても何も起きなかった（実機で観測）。
     */
    @Test
    fun 机の画面では帯の見出しの上から上へフリックしても帯がしまう() {
        setDesk()
        openDeskBar()

        composeRule.onNodeWithText("Rediscover").performTouchInput {
            swipeUp(startY = centerY, endY = centerY - 20.dp.toPx(), durationMillis = 40)
        }
        composeRule.onNodeWithText("別のノートをひらく").assertDoesNotExist()
    }

    /** ボタンの上から払い始めても、そのボタンは押さずに帯をしまう。 */
    @Test
    fun 机の画面では帯のボタンの上から上へ払っても_ボタンは押されず帯がしまう() {
        var randoms = 0
        setDesk(onRandomNote = { randoms++ })
        openDeskBar()

        composeRule.onNodeWithText("別のノートをひらく").performTouchInput {
            swipeUp(startY = centerY, endY = centerY - 80.dp.toPx(), durationMillis = 120)
        }
        composeRule.waitForIdle()

        assertEquals("払っただけでボタンが押された", 0, randoms)
        composeRule.onNodeWithText("別のノートをひらく").assertDoesNotExist()
    }

    /** 横へ払っても帯は出ない。押した扱いにもしない（横の払いは片側を広げる操作に残す）。 */
    @Test
    fun 机の画面ではつまみを横へ払っても帯は出ない() {
        setDesk()

        composeRule.onNodeWithContentDescription("操作を出す").performTouchInput {
            swipeRight(startX = centerX, endX = centerX + 120.dp.toPx(), durationMillis = 120)
        }
        composeRule.onNodeWithText("別のノートをひらく").assertDoesNotExist()
    }

    /**
     * **横寄りに払っても、縦の成分だけで帯を出し入れしない。** 横120dp・縦30dp を 240ms で払う。
     * 縦の成分だけで決めていたときは、閉じた帯が開き、開いた帯がしまった。
     */
    @Test
    fun 机の画面では横寄りに払っても_帯は開かず_開いた帯もしまわない() {
        setDesk()

        composeRule.onNodeWithContentDescription("操作を出す").performTouchInput {
            swipe(start = center, end = center + Offset(120.dp.toPx(), 30.dp.toPx()), durationMillis = 240)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("別のノートをひらく").assertDoesNotExist()

        openDeskBar()
        composeRule.onNodeWithText("Rediscover").performTouchInput {
            swipe(start = center, end = center + Offset(120.dp.toPx(), -30.dp.toPx()), durationMillis = 240)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("別のノートをひらく").assertIsDisplayed()
    }

    /**
     * **読み上げ（TalkBack）からは「操作を出す」の操作で開く。** 読み上げ中は画面をなぞる操作が読み上げの移動に使われて払えず、
     * これが無いと帯の ✎ にも届かず、机の画面から抜けられない。指で押したときは呼ばれない（上の検査）。
     */
    @Test
    fun 机の画面では読み上げの操作で帯が開く() {
        setDesk()

        composeRule.onNodeWithContentDescription("操作を出す").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.onNodeWithText("別のノートをひらく").assertIsDisplayed()
    }

    /**
     * **帯の地は後ろの背景の続きに見える**（→ features/margin_pane.md §5.1）。帯の下端のつまみの段で、帯の左端の内側と、
     * その外の溝（背景がそのまま見える）の色を比べる。地を帯の大きさで流すと、藍から珊瑚色までの全部が帯の中へ縮まり、ここで大きく食い違う。
     * 帯の右端は、窓より大きい箱が中央に寄るので窓の外に出ることがあり、比べない。
     */
    @Test
    fun 机の画面の帯の地は_左の溝の背景と継ぎ目なくつながる() {
        setDesk()
        openDeskBar()

        val grip = composeRule.onNodeWithContentDescription("操作をしまう").fetchSemanticsNode().boundsInRoot
        val image = composeRule.onRoot().captureToImage().toPixelMap()
        val step = with(composeRule.density) { 8.dp.toPx() }
        val y = grip.center.y.roundToInt()
        val inside = image[(grip.left + step).roundToInt(), y]
        val outside = image[(grip.left - step).roundToInt(), y]

        listOf(inside.red to outside.red, inside.green to outside.green, inside.blue to outside.blue).forEach { (a, b) ->
            assertTrue("帯の内側 $inside と外の背景 $outside の色が違う", abs(a - b) <= SEAM_TOLERANCE)
        }
    }

    /**
     * **帯は上の縁からシャッターのように降りて出て、しまうときは巻き上がる。** 途中では、帯の見出しが出きった位置より上にあり、
     * しまう途中はまだ組まれている。瞬時に出入りしていたときは、払った次の瞬間に出きり、しまった次の瞬間に消えていた。
     */
    @Test
    fun 机の画面の帯は上の縁から降りて出て_しまうときは巻き上がる() {
        setDesk()
        composeRule.mainClock.autoAdvance = false

        composeRule.onNodeWithContentDescription("操作を出す").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.mainClock.advanceTimeBy(100)
        val descending = composeRule.onNodeWithText("Rediscover").getUnclippedBoundsInRoot().top
        composeRule.mainClock.advanceTimeBy(500)
        val shown = composeRule.onNodeWithText("Rediscover").getUnclippedBoundsInRoot().top
        assertTrue("降りている途中なのに出きっている: $descending / $shown", descending < shown)

        composeRule.onNodeWithContentDescription("操作をしまう").performSemanticsAction(SemanticsActions.OnClick)
        composeRule.mainClock.advanceTimeBy(100)
        val rising = composeRule.onNodeWithText("Rediscover").getUnclippedBoundsInRoot().top
        assertTrue("巻き上がっている途中なのに動いていない: $rising / $shown", rising < shown)
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.onNodeWithText("Rediscover").assertDoesNotExist()
    }

    // ── つまみと帯の場所（→ system/fold_experience.md §6）───────────────────

    /** **机のつまみと帯は折り目の右の面の上にある。** 帯はつまみと同じ幅で降り、左の面の上を払っても帯は出ない。 */
    @Test
    fun 机の画面ではつまみと帯は折り目の右にあり_左の面の上を払っても帯は出ない() {
        assumeDeskWindow()
        setDesk()
        assertGripOnRightOfFold()
    }

    /** **見開きも同じ場所。** 帯は右ページの上から降り、左ページの上を払っても帯は出ない。 */
    @Test
    fun 見開きではつまみと帯は右ページの上にあり_左ページの上を払っても帯は出ない() {
        assumeDeskWindow()
        setSpread(SPREAD_BODY)
        assertGripOnRightOfFold()
    }

    private fun assertGripOnRightOfFold() {
        val grip = composeRule.onNodeWithContentDescription("操作を出す").getUnclippedBoundsInRoot()
        val desk = composeRule.onNodeWithTag(DESK_TAG).getUnclippedBoundsInRoot()
        val center = deskCenter()
        assertTrue("つまみが折り目の右に無い（つまみの左端 ${grip.left}・折り目 $center）", grip.left.value > center)

        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            val x = ((center - desk.left.value) / 2f).dp.toPx()
            val y = (grip.top - desk.top).toPx() + 4.dp.toPx()
            swipe(start = Offset(x, y), end = Offset(x, y + 200.dp.toPx()), durationMillis = 300)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("別のノートをひらく").assertDoesNotExist()

        openDeskBar()
        val bar = composeRule.onNodeWithContentDescription("操作をしまう").getUnclippedBoundsInRoot()
        assertEquals("帯の左に空きがある", grip.left.value, bar.left.value, 1f)
        assertEquals("帯とつまみの幅が違う", grip.right.value, bar.right.value, 1f)
    }

    /**
     * **片側を1画面にしても、つまみは同じ場所に残る。** 帯を出せて、読み上げの操作で2面へ戻せる。
     * つまみを本文の面に置くと、余白だけのときに本文と一緒に隠れて、戻る操作でしか2面へ戻れない。
     */
    @Test
    fun 机の画面で片側を1画面にしても_つまみは同じ場所に残り_帯を出せて_読み上げで戻せる() {
        assumeDeskWindow()
        setDesk()
        val left = composeRule.onNodeWithContentDescription("操作を出す").getUnclippedBoundsInRoot().left

        listOf("本文を1画面に", "余白を1画面に").forEach { label ->
            performGripAction(label)
            val moved = composeRule.onNodeWithContentDescription("操作を出す").getUnclippedBoundsInRoot().left
            assertEquals("$label でつまみが動いた", left.value, moved.value, 1f)
            openDeskBar()
            composeRule.onNodeWithContentDescription("操作をしまう").performSemanticsAction(SemanticsActions.OnClick)
            composeRule.waitForIdle()
            performGripAction("2面に戻す")
        }

        composeRule.onNode(hasSetTextAction()).assertIsDisplayed()
    }

    // ── 片側を払って1画面に（→ features/margin_pane.md §5.1）───────────────

    /**
     * **本文の上のどこからでも、左へ払うと余白が1画面になり、右へ払うと2面へ戻る。** 本文は組んだまま隠れ、読み上げからも外れる。
     */
    @Test
    fun 机の画面では本文の上で左へ払うと余白が1画面になり_右へ払うと2面へ戻る() {
        assumeDeskWindow()
        setDesk()

        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeLeft(startX = 360.dp.toPx(), endX = 160.dp.toPx(), durationMillis = 300)
        }
        assertMainHidden()
        composeRule.onNode(hasSetTextAction()).assertIsDisplayed()

        // 余白の上から右へ払う。1画面の余白は窓いっぱいなので、窓の中ほどから払える。
        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeRight(startX = centerX - 100.dp.toPx(), endX = centerX + 100.dp.toPx(), durationMillis = 300)
        }
        assertMainShown()
        composeRule.onNode(hasSetTextAction()).assertIsDisplayed()
    }

    /**
     * **余白の上から右へ短くフリックすると本文が1画面になる。** 30dp を 40ms で払う（距離の線 56dp に届かず、速さで決まる）。
     * 余白は組んだまま隠れ、入力欄は読み上げからも外れる。戻る操作で2面へ戻る。
     */
    @Test
    fun 机の画面では余白の上で右へフリックすると本文が1画面になり_戻る操作で2面へ戻る() {
        assumeDeskWindow()
        setDesk()

        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeRight(startX = right - 240.dp.toPx(), endX = right - 210.dp.toPx(), durationMillis = 40)
        }
        composeRule.onNode(hasSetTextAction()).assertDoesNotExist()
        assertMainShown()

        Espresso.pressBack()
        composeRule.onNode(hasSetTextAction()).assertIsDisplayed()
        assertMainShown()
    }

    /** 本文を縦に払うとスクロールするだけで、片側は広げない（縦横は動き始めで決める）。 */
    @Test
    fun 机の画面では本文を縦に払うとスクロールし_片側は広げない() {
        val listState = LazyListState()
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Book, Modifier.testTag(DESK_TAG)) { window ->
                    ReaderTab(
                        loadedNote(LONG_BODY).withMemos(),
                        buildNoteSectionModel(LONG_BODY),
                        listState,
                        marginPaneOpen = true,
                        window = window
                    )
                }
            }
        }
        composeRule.onNode(hasSetTextAction()).assertExists()

        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipe(start = Offset(200.dp.toPx(), centerY + 150.dp.toPx()), end = Offset(230.dp.toPx(), centerY - 150.dp.toPx()), durationMillis = 300)
        }
        composeRule.waitForIdle()

        assertTrue("縦に払ったのにスクロールしていない", listState.firstVisibleItemIndex > 0 || listState.firstVisibleItemScrollOffset > 0)
        composeRule.onNode(hasSetTextAction()).assertIsDisplayed()
    }

    /**
     * **真斜め45度に払っても広げない。** 横とみなすのは横の移動が縦の2倍を超えたときだけ。縦より大きいだけで横にしていたときは、
     * 100dp ずつ右上・左上へ払うと片側が1画面になった（実機で観測）。
     */
    @Test
    fun 机の画面では真斜めに払っても片側を広げない() {
        assumeDeskWindow()
        setDesk()

        listOf(Offset(100f, -100f), Offset(-100f, -100f)).forEach { direction ->
            composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
                val start = Offset(250.dp.toPx(), centerY)
                swipe(start = start, end = start + direction * density, durationMillis = 300)
            }
            composeRule.waitForIdle()
            assertMainShown()
            composeRule.onNode(hasSetTextAction()).assertIsDisplayed()
        }
    }

    /**
     * **引用の札を右の面へ運んでいる間、落とし先の枠と案内はつまみの段にかからない**（→ features/margin_quote.md §5.1）。
     * 右の面の位置にはつまみの段も入っているので、段ごと渡すと、枠が面の上へはみ出し、案内がつまみと重なる。
     */
    @Test
    fun 引用の札を運んでいる間_落とし先の枠と案内はつまみの段にかからない() {
        assumeDeskWindow()
        setDesk()
        val strip = composeRule.onNodeWithContentDescription("操作を出す").fetchSemanticsNode().boundsInRoot

        val (label, image) = carryQuoteToPane()

        assertTrue("案内がつまみの段にかかる（案内の上端 ${label.top}、段の下端 ${strip.bottom}）", label.top >= strip.bottom)
        assertFrameBelow(image, label, strip)
    }

    /** 並べ読みの切替の行が出ている間は、落とし先は行の下の面から始まる。行は面の外にあり、高さも文字の倍率で変わる。 */
    @Test
    fun 並べ読みの切替の行が出ている間_落とし先の枠と案内は行にかからない() {
        assumeDeskWindow()
        var state by mutableStateOf(
            loadedNote(SHORT_TWO_SECTIONS).withMemos()
                .copy(relatedNotesState = RelatedNotesState.Success(listOf(SIDE_NOTE, OTHER_NOTE), emptyList()))
        )
        setSideReadingDesk(state = { state }, onState = { state = it }, onClose = {})
        composeRule.runOnIdle { state = state.copy(sideReading = state.sideReading.withFace(SideFace.Draft)) }
        val row = composeRule.onNodeWithText("書きかけ").assertIsDisplayed().fetchSemanticsNode().boundsInRoot

        val (label, image) = carryQuoteToPane()

        assertTrue("案内が切替の行にかかる（案内の上端 ${label.top}、行の下端 ${row.bottom}）", label.top >= row.bottom)
        assertFrameBelow(image, label, row)
    }

    /** 左の本文の一節を選び、札を右の面の中ほどまで運んだところの、案内の位置と画像を返す。指は離さずに取り消す。 */
    private fun carryQuoteToPane(): Pair<Rect, PixelMap> {
        composeRule.onAllNodesWithText("短い段落。").onFirst().performTouchInput { longClick() }
        val chip = composeRule.onNodeWithContentDescription(QUOTE_CHIP_DESCRIPTION)
        composeRule.waitUntil(5_000) { chip.isDisplayed() }
        val strip = composeRule.onNodeWithContentDescription("操作を出す").fetchSemanticsNode().boundsInRoot
        val chipCenter = chip.fetchSemanticsNode().boundsInRoot.center
        chip.performTouchInput {
            down(center)
            repeat(10) { moveBy((strip.center + Offset(0f, 250.dp.toPx()) - chipCenter) / 10f) }
        }
        composeRule.waitForIdle()
        val label = composeRule.onNodeWithText(QUOTE_DROP_DESTINATION).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val image = composeRule.onRoot().captureToImage().toPixelMap()
        chip.performTouchInput { cancel() }
        return label to image
    }

    /** 落とし先の枠の左の線が、案内の高さにはあり、[above] の高さには無い。 */
    private fun assertFrameBelow(image: PixelMap, label: Rect, above: Rect) {
        val lineX = composeRule.onNodeWithContentDescription("操作を出す").fetchSemanticsNode().boundsInRoot.left.roundToInt() + 1
        val line = LightAppColors.accentText
        val inside = image[lineX, (label.bottom + with(composeRule.density) { 24.dp.toPx() }).roundToInt()]
        assertTrue("枠の左の線が見つからず、この検査が効いていない（$inside）", inside.near(line))
        assertFalse("枠が上の段まで囲んでいる", image[lineX, above.center.y.roundToInt()].near(line))
    }

    /**
     * **余白を下のほうまで送ってから余白を1画面に広げ、2面へ戻すと、余白は元の位置に戻る。** 余白の面は画素で位置を持つので、
     * 広がって中身が短くなると位置が縮められ、戻しても元に戻らなかった（実機で、関連の見出しの上端が 1272→1452px）。
     */
    @Test
    fun 机の画面で余白を1画面にして戻しても_余白のスクロール位置が戻る() {
        assumeDeskWindow()
        val memos = (1..12).map { index ->
            MarginMemo("節Aのメモ$index。" + "読み返して引っかかったところを、本文の横に短く残しておく。".repeat(3), index.toLong(), "節A")
        }
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Book, Modifier.testTag(DESK_TAG)) { window ->
                    ReaderTab(
                        loadedNote(SHORT_TWO_SECTIONS).withMemos(*memos.toTypedArray()),
                        buildNoteSectionModel(SHORT_TWO_SECTIONS),
                        rememberLazyListState(),
                        marginPaneOpen = true,
                        window = window
                    )
                }
            }
        }
        // メモは新しい順に並ぶので、いちばん古いメモが余白の下端にある。そこまで送ると、位置が上限の近くになる。
        val bottomMemo = memos.first().text
        composeRule.onNodeWithText(bottomMemo).performScrollTo()
        composeRule.waitForIdle()
        val before = composeRule.onNodeWithText(bottomMemo).getUnclippedBoundsInRoot().top

        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeLeft(startX = 360.dp.toPx(), endX = 160.dp.toPx(), durationMillis = 300)
        }
        assertMainHidden()
        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeRight(startX = centerX - 100.dp.toPx(), endX = centerX + 100.dp.toPx(), durationMillis = 300)
        }
        assertMainShown()

        val after = composeRule.onNodeWithText(bottomMemo).getUnclippedBoundsInRoot().top
        assertEquals("余白の位置が戻っていない: $before → $after", before.value, after.value, 1f)
    }

    /**
     * **右の関連ノートを末尾の近くまで読んでから右を1画面に広げ、2面へ戻すと、右は元の段落の同じ位置に戻る。**
     * 右は段落で位置を持つが、広がって残りが窓に収まると位置が上限へ縮められ、戻しても元に戻らなかった（実機で、段落18が16へ）。
     */
    @Test
    fun 机の画面で並べ読みの右を1画面にして戻しても_末尾近くの読書位置が戻る() {
        assumeDeskWindow()
        setWrappingSideDesk()
        val before = firstShownWrapping(SIDE_WRAP)

        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeLeft(startX = 360.dp.toPx(), endX = 160.dp.toPx(), durationMillis = 300)
        }
        assertMainHidden()
        // 上限へ縮むと手前へ戻る。**段落の番号だけで見ない** — 文字の大きさによっては、同じ段落の中で戻るだけになる。
        val wide = firstShownWrapping(SIDE_WRAP)
        assertTrue(
            "広げても右の位置が縮まず、この検査が効いていない（$before → $wide）",
            wide.first < before.first || (wide.first == before.first && wide.second > before.second + 1f)
        )
        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeRight(startX = centerX - 100.dp.toPx(), endX = centerX + 100.dp.toPx(), durationMillis = 300)
        }
        assertMainShown()

        val after = firstShownWrapping(SIDE_WRAP)
        assertEquals("右の段落が戻っていない: $before → $after", before.first, after.first)
        assertEquals("右の段落の中の位置が戻っていない: $before → $after", before.second, after.second, 1f)
    }

    /** **右を1画面にしている間に縦に送ったら、2面へ戻してもその位置を残す。** 広げる前の位置へは戻さない。 */
    @Test
    fun 机の画面で並べ読みの右を1画面にしている間に縦に送った先は_戻しても残る() {
        assumeDeskWindow()
        setWrappingSideDesk()
        val before = firstShownWrapping(SIDE_WRAP)

        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeLeft(startX = 360.dp.toPx(), endX = 160.dp.toPx(), durationMillis = 300)
        }
        assertMainHidden()
        // 広がると、末尾に近い位置は上限へ縮められている。縦に送ったかは、縮んだ後の位置と比べる。
        val wide = firstShownWrapping(SIDE_WRAP).first
        // 見えている段落に指を置いて下へ動かし、手前の段落へ戻る向きに送る。
        // **座標で決め打ちしない** — 窓の上の余白で中身が下がり、右の題名の上から払うと一覧が送られない。
        val shown = composeRule.onAllNodesWithText(wrappingParagraph(SIDE_WRAP, wide))
        val node = (0 until shown.fetchSemanticsNodes().size).first { shown[it].isDisplayed() }
        shown[node].performTouchInput {
            down(center)
            repeat(10) { moveBy(Offset(0f, 30.dp.toPx())) }
            up()
        }
        composeRule.waitForIdle()
        val moved = firstShownWrapping(SIDE_WRAP).first
        assertTrue("縦に払ったのに右が送られていない（広げる前 ${before.first}・広げた後 $wide・払った後 $moved）", moved < wide)
        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeRight(startX = centerX - 100.dp.toPx(), endX = centerX + 100.dp.toPx(), durationMillis = 300)
        }
        assertMainShown()

        assertEquals("1画面の間に送った先が残っていない", moved, firstShownWrapping(SIDE_WRAP).first)
    }

    /**
     * **本文を末尾の近くまで読んでから本文を1画面に広げ、2面へ戻すと、本文は元の段落の同じ位置に戻る。**
     * 右と同じく、広がって残りが窓に収まると位置が上限へ縮められる。
     */
    @Test
    fun 机の画面で本文を1画面にして戻しても_末尾近くの読書位置が戻る() {
        assumeDeskWindow()
        val listState = LazyListState()
        setWrappingMainDesk(listState)
        val before = composeRule.runOnIdle { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }

        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeRight(startX = 160.dp.toPx(), endX = 360.dp.toPx(), durationMillis = 300)
        }
        composeRule.onNode(hasSetTextAction()).assertDoesNotExist()
        composeRule.runOnIdle {
            // 上限へ縮むと手前へ戻る。段落の番号だけで見ない（文字の大きさによっては、同じ段落の中で戻るだけになる）。
            val wide = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset
            assertTrue(
                "広げても本文の位置が縮まず、この検査が効いていない（$before → $wide）",
                wide.first < before.first || (wide.first == before.first && wide.second < before.second)
            )
        }
        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeLeft(startX = 360.dp.toPx(), endX = 160.dp.toPx(), durationMillis = 300)
        }
        composeRule.onNode(hasSetTextAction()).assertIsDisplayed()

        composeRule.runOnIdle {
            assertEquals("本文の位置が戻っていない", before, listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset)
        }
    }

    /**
     * **本文を1画面にしている間に見出しへ送ったら（リンクと同じ `scrollToItem`）、2面へ戻してもその位置を残す。**
     * この送りはスクロール中の印が同じフレームの中で立って消えるので、印だけで見ると広げる前の位置へ戻してしまう。
     */
    @Test
    fun 机の画面で本文を1画面にしている間に飛んだ先は_戻しても残る() {
        assumeDeskWindow()
        val listState = LazyListState()
        setWrappingMainDesk(listState)

        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeRight(startX = 160.dp.toPx(), endX = 360.dp.toPx(), durationMillis = 300)
        }
        composeRule.onNode(hasSetTextAction()).assertDoesNotExist()
        wrappingList(MAIN_WRAP).performScrollToIndex(JUMPED_BLOCK)
        composeRule.runOnIdle { assertEquals(JUMPED_BLOCK, listState.firstVisibleItemIndex) }
        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeLeft(startX = 360.dp.toPx(), endX = 160.dp.toPx(), durationMillis = 300)
        }
        composeRule.onNode(hasSetTextAction()).assertIsDisplayed()

        composeRule.runOnIdle { assertEquals("1画面の間に飛んだ先が残っていない", JUMPED_BLOCK, listState.firstVisibleItemIndex) }
    }

    /**
     * **本文を1画面から2面へ戻す途中に見出しへ送ったら（リンクと同じ `scrollToItem`）、戻り切った後も送った先が残る。**
     * 幅を待ち終えた復元が、戻る途中の送りを広げる前の位置で上書きしていた。時計を止めて、戻るアニメーションの半ばで送る。
     */
    @Test
    fun 机の画面で本文を2面へ戻す途中に飛んだ先は_戻り切っても残る() {
        assumeDeskWindow()
        val listState = LazyListState()
        setWrappingMainDesk(listState)
        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeRight(startX = 160.dp.toPx(), endX = 360.dp.toPx(), durationMillis = 300)
        }
        composeRule.onNode(hasSetTextAction()).assertDoesNotExist()

        composeRule.mainClock.autoAdvance = false
        swipeDeskWhilePaused(dxDp = -200f)
        composeRule.mainClock.advanceTimeBy(DESK_MOTION_MILLIS / 2L)
        wrappingList(MAIN_WRAP).performScrollToIndex(JUMPED_BLOCK)
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.runOnIdle { assertEquals("戻る途中に送れていない", JUMPED_BLOCK, listState.firstVisibleItemIndex) }
        composeRule.mainClock.autoAdvance = true
        composeRule.onNode(hasSetTextAction()).assertIsDisplayed()

        composeRule.runOnIdle {
            assertEquals("戻る途中に送った先が、広げる前の位置で上書きされた", JUMPED_BLOCK, listState.firstVisibleItemIndex)
        }
    }

    /** **右を1画面から2面へ戻す途中に送ったら、戻り切った後も送った先が残る。** 本文と同じ復元の仕組みを右でも確かめる。 */
    @Test
    fun 机の画面で並べ読みの右を2面へ戻す途中に飛んだ先は_戻り切っても残る() {
        assumeDeskWindow()
        setWrappingSideDesk()
        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeLeft(startX = 360.dp.toPx(), endX = 160.dp.toPx(), durationMillis = 300)
        }
        assertMainHidden()

        composeRule.mainClock.autoAdvance = false
        swipeDeskWhilePaused(dxDp = 200f)
        composeRule.mainClock.advanceTimeBy(DESK_MOTION_MILLIS / 2L)
        wrappingList(SIDE_WRAP).performScrollToIndex(JUMPED_BLOCK)
        composeRule.mainClock.advanceTimeByFrame()
        assertEquals("戻る途中に送れていない", JUMPED_BLOCK, firstShownWrapping(SIDE_WRAP).first)
        composeRule.mainClock.autoAdvance = true
        assertMainShown()

        assertEquals("戻る途中に送った先が、広げる前の位置で上書きされた", JUMPED_BLOCK, firstShownWrapping(SIDE_WRAP).first)
    }

    /** **本文を2面へ戻す途中に縦に送り始めたら、戻り切っても広げる前の位置へ戻さない。** 送り始めた操作を取り消さない。 */
    @Test
    fun 机の画面で本文を2面へ戻す途中に縦に送り始めたら_広げる前の位置へ戻さない() {
        assumeDeskWindow()
        val listState = LazyListState()
        setWrappingMainDesk(listState)
        val before = composeRule.runOnIdle { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeRight(startX = 160.dp.toPx(), endX = 360.dp.toPx(), durationMillis = 300)
        }
        composeRule.onNode(hasSetTextAction()).assertDoesNotExist()
        val wide = composeRule.runOnIdle { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }

        composeRule.mainClock.autoAdvance = false
        swipeDeskWhilePaused(dxDp = -200f)
        composeRule.mainClock.advanceTimeBy(DESK_MOTION_MILLIS / 2L)
        // 本文の面（箱の左寄り）を下へ送る。末尾の近くにいるので、手前の段落へ戻る向きに送れる。
        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            down(Offset(200.dp.toPx(), centerY))
            moveBy(Offset(0f, 120.dp.toPx()))
            up()
        }
        composeRule.mainClock.advanceTimeByFrame()
        composeRule.runOnIdle {
            assertTrue("戻る途中に縦に送れていない", (listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset) != wide)
        }
        composeRule.mainClock.autoAdvance = true
        composeRule.onNode(hasSetTextAction()).assertIsDisplayed()

        composeRule.runOnIdle {
            assertTrue(
                "戻る途中に送り始めたのに、広げる前の位置へ戻された",
                (listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset) != before
            )
        }
    }

    /**
     * **右を1画面にしている間に、短い段落の並ぶところへ飛んだら（リンクと同じ `scrollToItem`）、2面へ戻してもそこに残る。**
     * 一覧が表示中の段落の文字幅で自身の幅を決めていたときは、飛んだだけで一覧の幅が変わり、送りを広がる途中の縮みと取り違えて
     * 広げる前の位置へ戻した（実機で、右の自己リンクで段落30へ送ったのに、2面へ戻すと先頭へ）。
     */
    @Test
    fun 机の画面で並べ読みの右を1画面にしている間に短い段落へ飛んだ先は_戻しても残る() {
        assumeDeskWindow()
        setWrappingSideDesk(shortHead = SHORT_HEAD_COUNT)

        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeLeft(startX = 360.dp.toPx(), endX = 160.dp.toPx(), durationMillis = 300)
        }
        assertMainHidden()
        wrappingList(SIDE_WRAP).performScrollToIndex(0)
        composeRule.onNodeWithText(shortWrappingParagraph(SIDE_WRAP, 0)).assertIsDisplayed()
        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeRight(startX = centerX - 100.dp.toPx(), endX = centerX + 100.dp.toPx(), durationMillis = 300)
        }
        assertMainShown()

        composeRule.onNodeWithText(shortWrappingParagraph(SIDE_WRAP, 0)).assertIsDisplayed()
    }

    /**
     * 時計を止めたまま、机の画面を横に [dxDp] だけ払う（右が正）。払いの判定は時間を待たないので、止めた時計でも届く。
     * 片側を広げる・戻すアニメーションを途中で止めて、そこへ操作を挟むために使う。
     */
    private fun swipeDeskWhilePaused(dxDp: Float) {
        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            down(Offset(centerX - dxDp.dp.toPx() / 2f, centerY))
            repeat(4) { moveBy(Offset(dxDp.dp.toPx() / 4f, 0f)) }
            up()
        }
    }

    /** [WRAPPING_COUNT] 段落の本文を左に置いた机の画面。本文を末尾の近く（末尾から少し戻した位置）まで送って返す。 */
    private fun setWrappingMainDesk(listState: LazyListState) {
        val body = wrappingBody(MAIN_WRAP)
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Book, Modifier.testTag(DESK_TAG)) { window ->
                    ReaderTab(
                        loadedNote(body).withMemos(),
                        buildNoteSectionModel(body),
                        listState,
                        marginPaneOpen = true,
                        window = window
                    )
                }
            }
        }
        composeRule.onNode(hasSetTextAction()).assertExists()
        scrollNearEnd(MAIN_WRAP, backDp = 40)
    }

    /**
     * [WRAPPING_COUNT] 段落の関連ノートを右で開いた机の画面。右を末尾の近く（末尾から少し戻した位置）まで送って返す。
     * [shortHead] があれば、長い段落の前に1行で収まる短い段落をその数だけ置く。
     */
    private fun setWrappingSideDesk(shortHead: Int = 0) {
        val sideBlocks = buildNoteSectionModel(wrappingBody(SIDE_WRAP, shortHead)).blocks
        var state by mutableStateOf(
            loadedNote(SHORT_TWO_SECTIONS).withMemos()
                .copy(relatedNotesState = RelatedNotesState.Success(listOf(SIDE_NOTE, OTHER_NOTE), emptyList()))
        )
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Book, Modifier.testTag(DESK_TAG)) { window ->
                    ReaderTab(
                        state,
                        buildNoteSectionModel(SHORT_TWO_SECTIONS),
                        rememberLazyListState(),
                        marginPaneOpen = true,
                        window = window,
                        sideBlocks = sideBlocks.takeIf { state.sideReading is SideReadingState.Ready },
                        onOpenSideReading = { note -> state = state.copy(sideReading = SideReadingState.Ready(note)) }
                    )
                }
            }
        }
        composeRule.onNode(folded("このノートの関連 2件")).performScrollTo().performClick()
        composeRule.onNodeWithText(SIDE_NOTE.title).performScrollTo().performClick()
        val first = if (shortHead > 0) shortWrappingParagraph(SIDE_WRAP, 0) else wrappingParagraph(SIDE_WRAP, 0)
        composeRule.onNodeWithText(first).assertIsDisplayed()
        scrollNearEnd(SIDE_WRAP, lastIndex = shortHead + WRAPPING_COUNT - 1)
    }

    /**
     * 末尾まで送ってから少し戻す。**末尾そのものにはしない** — 末尾に留める直し方でも通ってしまう。
     * 残りは窓より少し長いだけなので、幅が倍ほどに広がって折り返しが減ると窓に収まり、位置が上限へ縮む。
     */
    private fun scrollNearEnd(side: String, lastIndex: Int = WRAPPING_COUNT - 1, backDp: Int = 200) {
        wrappingList(side).performScrollToIndex(lastIndex)
        val back = with(composeRule.density) { backDp.dp.toPx() }
        wrappingList(side).performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, -back) }
        composeRule.waitForIdle()
    }

    /** [side] の面の本文の一覧。 */
    private fun wrappingList(side: String) =
        composeRule.onNode(hasScrollToIndexAction() and hasAnyDescendant(hasText("${side}で折り返す段落", substring = true)))

    /**
     * [side] の面に**見えている**最初の段落の番号と、その上端（一覧の上へはみ出した分も含む）。
     * **組まれているだけの段落は数えない** — 一覧は見える範囲の外の段落も semantics に残すことがあり、
     * その上端は NaN になる。存在だけで選ぶと、実機で (27, NaN) を先頭として拾い、正しい往復を失敗と報告した。
     */
    private fun firstShownWrapping(side: String): Pair<Int, Float> {
        val index = (0 until WRAPPING_COUNT).first { i ->
            val nodes = composeRule.onAllNodesWithText(wrappingParagraph(side, i))
            (0 until nodes.fetchSemanticsNodes().size).any { nodes[it].isDisplayed() }
        }
        val nodes = composeRule.onAllNodesWithText(wrappingParagraph(side, index))
        val shown = (0 until nodes.fetchSemanticsNodes().size).first { nodes[it].isDisplayed() }
        val top = nodes[shown].getUnclippedBoundsInRoot().top.value
        assertTrue("見えている段落$index の上端が有限でない: $top", top.isFinite())
        return index to top
    }

    /** **長押ししてから横へ動かしても広げない。** 長押しの後の動きは本文の文字の選択が使う。 */
    @Test
    fun 机の画面では長押ししてから横へ動かしても片側を広げない() {
        assumeDeskWindow()
        setDesk()

        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            down(Offset(300.dp.toPx(), centerY))
            advanceEventTime(viewConfiguration.longPressTimeoutMillis + 200)
            moveTo(Offset(120.dp.toPx(), centerY))
            up()
        }
        composeRule.waitForIdle()

        assertMainShown()
        composeRule.onNode(hasSetTextAction()).assertIsDisplayed()
    }

    /** **帯が出ている間は横の払いで広げない。** 帯の操作と、本文に触れて帯をしまう操作が先。 */
    @Test
    fun 机の画面では帯が出ている間は横に払っても片側を広げない() {
        setDesk()
        openDeskBar()

        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeRight(startX = right - 300.dp.toPx(), endX = right - 100.dp.toPx(), durationMillis = 300)
        }
        composeRule.waitForIdle()

        composeRule.onNode(hasSetTextAction()).assertIsDisplayed()
    }

    /** 読み上げ（TalkBack）からは、つまみの操作で片側を1画面にして、2面へ戻せる。 */
    @Test
    fun 机の画面では読み上げの操作で片側を1画面にして戻せる() {
        setDesk()

        performGripAction("本文を1画面に")
        composeRule.onNode(hasSetTextAction()).assertDoesNotExist()

        performGripAction("2面に戻す")
        composeRule.onNode(hasSetTextAction()).assertIsDisplayed()
    }

    /**
     * **右で眺めている関連ノートを隠して本文だけにし、まだ頼んでいない節の要約を頼んでも、並べ読みは残る。**
     * 要約は面を出さずに1回だけ頼み、2面へ戻すと同じ関連ノートが出る。並べ読みを閉じていたときは、戻ると余白の面になっていた。
     */
    @Test
    fun 机の画面で並べ読みを隠して本文だけにし_要約を頼んでも_戻すと並べ読みが残っている() {
        var state by mutableStateOf(
            loadedNote(SHORT_TWO_SECTIONS).withMemos()
                .copy(relatedNotesState = RelatedNotesState.Success(listOf(SIDE_NOTE, OTHER_NOTE), emptyList()))
        )
        val requests = mutableListOf<Boolean>()
        var closes = 0
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Book, Modifier.testTag(DESK_TAG)) { window ->
                    ReaderTab(
                        state,
                        buildNoteSectionModel(SHORT_TWO_SECTIONS),
                        rememberLazyListState(),
                        onRequestAllSectionSummaries = { _, quietly -> requests += quietly },
                        marginPaneOpen = true,
                        window = window,
                        sideBlocks = buildNoteSectionModel(SIDE_BODY).blocks.takeIf { state.sideReading is SideReadingState.Ready },
                        onOpenSideReading = { note -> state = state.copy(sideReading = SideReadingState.Ready(note)) },
                        onCloseSideReading = {
                            closes++
                            state = state.copy(sideReading = SideReadingState.Idle)
                        }
                    )
                }
            }
        }
        composeRule.onNode(folded("このノートの関連 2件")).performScrollTo().performClick()
        composeRule.onNodeWithText(SIDE_NOTE.title).performScrollTo().performClick()
        composeRule.onNodeWithText(SIDE_PARAGRAPH).assertIsDisplayed()

        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeRight(startX = 160.dp.toPx(), endX = 360.dp.toPx(), durationMillis = 300)
        }
        composeRule.onNodeWithText(SIDE_PARAGRAPH).assertDoesNotExist()
        openDeskBar()
        composeRule.onNodeWithContentDescription("全節を要約").performClick()
        composeRule.waitForIdle()

        assertEquals("面を出さずに1回だけ頼んでいない", listOf(true), requests)
        assertEquals("背景で頼んだだけで並べ読みを閉じた", 0, closes)
        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeLeft(startX = 360.dp.toPx(), endX = 160.dp.toPx(), durationMillis = 300)
        }
        composeRule.onNodeWithText(SIDE_PARAGRAPH).assertIsDisplayed()
    }

    /** 数えると、次の再会で、読んでいない末尾まで「最後まで読みました」と出る。シートを閉じて見えた分は数える（対照）。 */
    @Test
    fun 目次のシートの間に窓が広がっても_見ていない末尾は読了にならない() {
        val model = buildNoteSectionModel(LONG_WITH_SHORT_TAIL)
        var place by mutableStateOf(FolderContentsPlace.Closed)
        var height by mutableStateOf(480.dp)
        var deepest = 0f
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                Box(modifier = Modifier.requiredSize(width = 400.dp, height = height)) {
                    ReaderTab(
                        remember { loadedNote(LONG_WITH_SHORT_TAIL).withMemos() },
                        model,
                        rememberLazyListState(),
                        onReadingProgress = { block, fraction, _, _ -> deepest = maxOf(deepest, block + fraction) },
                        contentsPlace = place,
                        onContentsPlaceChange = { place = it },
                        onFindContents = { TWO_PAGES }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val before = deepest

        place = FolderContentsPlace.Sheet
        composeRule.waitForIdle()
        height = 800.dp
        composeRule.waitForIdle()
        assertEquals("シートに隠れた本文の到達点が進んだ", before, deepest)

        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithText("閉じる").performClick()
        repeat(3) { composeRule.mainClock.advanceTimeByFrame() }
        height = 1100.dp
        repeat(4) { composeRule.mainClock.advanceTimeByFrame() }
        assertEquals("シートが下がる途中で、隠れた本文の到達点が進んだ", before, deepest)
        assertEquals("もう下がり切っている", FolderContentsPlace.Sheet, place)

        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        assertTrue("シートを閉じても到達点が進まない", deepest > before)
    }

    /**
     * **配下だけの目次は紙を押しても補助の面に残り、余白を見せる入口が閉じる。** 残らないとノートごとに目次を開き直すことになり、
     * 閉じないと、頼んだ要約が目次に隠れて何も起きないように見える（→ features/folder_contents.md §5）。
     */
    @Test
    fun 目次へ戻るで机に目次を出し_紙を押しても残り_要約を頼むと余白へ戻る() {
        val body = "[[一覧|目次へ戻る]]\n\n$SHORT_TWO_SECTIONS"
        var state by mutableStateOf(loadedNote(body, NOTE_A).withMemos())
        var paneOpen by mutableStateOf(false)
        var place by mutableStateOf(FolderContentsPlace.Closed)
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Book, Modifier.testTag(DESK_TAG)) { window ->
                    ReaderTab(
                        state,
                        remember { buildNoteSectionModel(body) },
                        rememberLazyListState(),
                        marginPaneOpen = paneOpen,
                        onSetMarginPaneOpen = { paneOpen = it },
                        window = window,
                        onOpenNote = { note -> state = loadedNote(body, note.ref.value).withMemos() },
                        contentsPlace = place,
                        onContentsPlaceChange = { place = it },
                        onFindContents = { TWO_PAGES }
                    )
                }
            }
        }
        composeRule.onNodeWithText("目次へ戻る").performClick()
        composeRule.onNodeWithText(NEXT_PAGE.title).assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        assertEquals(NOTE_B, (state.noteState as NoteState.Success).targetUri)
        composeRule.onNodeWithText(HERE_PAGE.title).assertIsDisplayed()

        openDeskBar()
        composeRule.onNodeWithContentDescription("全節を要約").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(HERE_PAGE.title).assertDoesNotExist()
        assertEquals(FolderContentsPlace.Closed, place)
    }

    /** 出ないと、「目次へ戻る」の無いノートから目次を開く道が無い。まとまりの無いノートで出ると、押しても何も起きない。 */
    @Test
    fun フォルダのボタンは_目次へ戻るの無いノートでも机に目次を出し_まとまりの無いノートでは出ない() {
        var state by mutableStateOf(loadedNote(SHORT_TWO_SECTIONS, NOTE_A).withMemos())
        var paneOpen by mutableStateOf(false)
        var place by mutableStateOf(FolderContentsPlace.Closed)
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Book) { window ->
                    ReaderTab(
                        state,
                        remember { buildNoteSectionModel(SHORT_TWO_SECTIONS) },
                        rememberLazyListState(),
                        marginPaneOpen = paneOpen,
                        onSetMarginPaneOpen = { paneOpen = it },
                        window = window,
                        contentsPlace = place,
                        onContentsPlaceChange = { place = it },
                        onFindContents = { note -> TWO_PAGES.takeIf { note.value == NOTE_A } }
                    )
                }
            }
        }
        composeRule.onNodeWithContentDescription("配下の目次をひらく").performClick()
        composeRule.onNodeWithText(NEXT_PAGE.title).assertIsDisplayed()

        composeRule.onNodeWithText("余白へ戻る").performClick()
        openDeskBar()
        composeRule.onNodeWithContentDescription("配下の目次をひらく").performClick()
        composeRule.onNodeWithText(NEXT_PAGE.title).assertIsDisplayed()
        composeRule.onNodeWithText("別のノートをひらく").assertDoesNotExist()

        state = loadedNote(SHORT_TWO_SECTIONS, NOTE_B).withMemos()
        composeRule.waitForIdle()
        openDeskBar()
        composeRule.onNodeWithContentDescription("配下の目次をひらく").assertDoesNotExist()
    }

    /** 描いたときの答えで決めると、目次もリンク先も開かず、押しても何も起きない。 */
    @Test
    fun 走査し直してまとまりが無くなった直後に目次へ戻るを押すと_リンクとして開く() {
        val body = "[[一覧|目次へ戻る]]\n\n$SHORT_TWO_SECTIONS"
        var alive = true
        var resolved = 0
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                ReaderTab(
                    remember { loadedNote(body, NOTE_A).withMemos() },
                    remember { buildNoteSectionModel(body) },
                    rememberLazyListState(),
                    onFindContents = remember { { TWO_PAGES.takeIf { alive } } },
                    onResolveNoteLink = { resolved++; NoteLinkResolution.NotReady }
                )
            }
        }
        composeRule.onNodeWithContentDescription("配下の目次をひらく").assertIsDisplayed()

        composeRule.runOnIdle { alive = false }
        composeRule.onNodeWithText("目次へ戻る").performClick()

        composeRule.runOnIdle { assertEquals(1, resolved) }
    }

    /** 動くと、ノートを替えるたびに同じボタンを探し直し、押し間違える。 */
    @Test
    fun フォルダのボタンの有無で_ほかのボタンの位置は動かない() {
        var found by mutableStateOf<FolderContents?>(null)
        var width by mutableStateOf(0.dp)
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                Box(modifier = Modifier.requiredSize(width = width, height = 700.dp)) {
                    val contents = found
                    ReaderTab(
                        remember { loadedNote(SHORT_TWO_SECTIONS, NOTE_A).withMemos() },
                        remember { buildNoteSectionModel(SHORT_TWO_SECTIONS) },
                        rememberLazyListState(),
                        onFindContents = remember(contents) { { contents } }
                    )
                }
            }
        }
        // 4つ入る幅と3つだけ入る幅の差（48dp）より細かく刻んで、その間の幅を必ず通る。
        (280..440 step 40).forEach { at ->
            val places = listOf(null, TWO_PAGES).map { contents ->
                width = at.dp
                found = contents
                composeRule.waitForIdle()
                composeRule.onAllNodesWithContentDescription("配下の目次をひらく").assertCountEquals(if (contents == null) 0 else 1)
                listOf("全節を要約", "全画面表示").map { composeRule.onNodeWithContentDescription(it).fetchSemanticsNode().boundsInRoot }
            }
            assertEquals("幅 ${at}dp", places[0], places[1])
        }
    }

    /** 引き継ぐと、今読んでいるノートと違うフォルダの紙が並び、今の紙がどこにも無い。 */
    @Test
    fun 机の目次から目次ノートへ移って閉じ_ボタンでシートを開くと今のノートのまとまりが出る() {
        val indexes = FolderContents("Indexes", "索引", contentsNote = null, tabs = listOf(FolderTab("", "", "", listOf(FolderPage(null, "索引の紙", RelatedNote("索引の紙", DocumentRef(NOTE_B), isWikilinked = false))))))
        val book = TWO_PAGES.copy(contentsNote = RelatedNote("目次ノート", DocumentRef(NOTE_B), isWikilinked = false))
        var state by mutableStateOf(loadedNote(SHORT_TWO_SECTIONS, NOTE_A).withMemos())
        var place by mutableStateOf(FolderContentsPlace.Pane)
        var posture by mutableStateOf(Posture.Book)
        var paneOpen by mutableStateOf(true)
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(posture) { window ->
                    ReaderTab(
                        state,
                        remember { buildNoteSectionModel(SHORT_TWO_SECTIONS) },
                        rememberLazyListState(),
                        marginPaneOpen = paneOpen,
                        onSetMarginPaneOpen = { paneOpen = it },
                        window = window,
                        onOpenNote = { note -> state = loadedNote(SHORT_TWO_SECTIONS, note.ref.value).withMemos() },
                        contentsPlace = place,
                        onContentsPlaceChange = { place = it },
                        onFindContents = { note -> if (note.value == NOTE_A) book else indexes }
                    )
                }
            }
        }
        composeRule.onNodeWithText(book.title).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(NEXT_PAGE.title).assertIsDisplayed()

        posture = Posture.Closed
        paneOpen = false
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("配下の目次をひらく").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("索引の紙").assertIsDisplayed()
        composeRule.onNodeWithText(NEXT_PAGE.title).assertDoesNotExist()
    }

    /** 取り合うと、画面の外の耳へ手が届かないか、目次の端から払っても面が替わらない。 */
    @Test
    fun 机の目次は_耳の行では耳だけが送られ_端の余白からは面が替わる() {
        val tabs = (0..11).map { tab -> FolderTab("耳$tab", "耳$tab", "耳$tab", listOf(FolderPage(null, "紙$tab", RelatedNote("紙$tab", DocumentRef("n$tab"), isWikilinked = false)))) }
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Book, Modifier.testTag(DESK_TAG)) { window ->
                    ReaderTab(
                        remember { loadedNote(SHORT_TWO_SECTIONS, NOTE_A).withMemos() },
                        remember { buildNoteSectionModel(SHORT_TWO_SECTIONS) },
                        rememberLazyListState(),
                        marginPaneOpen = true,
                        window = window,
                        contentsPlace = FolderContentsPlace.Pane,
                        onFindContents = { FolderContents("F", "まとまり", contentsNote = null, tabs = tabs) }
                    )
                }
            }
        }
        composeRule.onNodeWithContentDescription("耳11、1枚").assertIsNotDisplayed()
        repeat(4) {
            composeRule.onNodeWithContentDescription("耳2、1枚").performTouchInput { swipeLeft(startX = centerX, endX = centerX - 240.dp.toPx(), durationMillis = 200) }
        }
        composeRule.onNodeWithContentDescription("耳11、1枚").assertIsDisplayed()
        assertMainShown()

        val page = composeRule.onNodeWithText("紙0").fetchSemanticsNode().boundsInRoot
        val desk = composeRule.onNodeWithTag(DESK_TAG).fetchSemanticsNode().boundsInRoot
        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            val start = Offset(page.left - desk.left - 20.dp.toPx(), page.center.y - desk.top)
            swipe(start, start + Offset(200.dp.toPx(), 0f), durationMillis = 300)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("紙0").assertIsNotDisplayed()
    }

    /** 消えると、開けなかったノートから元のノートへ戻るのに、別の入口から探し直すことになる。 */
    @Test
    fun 机の目次から開いたノートを読み込めなくても_目次が残り元の紙で戻れる() {
        var state by mutableStateOf(loadedNote(SHORT_TWO_SECTIONS, NOTE_A).withMemos())
        val opened = mutableListOf<RelatedNote>()
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Book) { window ->
                    ReaderTab(
                        state,
                        remember { buildNoteSectionModel(SHORT_TWO_SECTIONS) },
                        rememberLazyListState(),
                        marginPaneOpen = true,
                        window = window,
                        onOpenNote = { note ->
                            opened += note
                            state = state.copy(noteState = NoteState.Loading)
                        },
                        contentsPlace = FolderContentsPlace.Pane,
                        onFindContents = { TWO_PAGES }
                    )
                }
            }
        }
        composeRule.onNodeWithText(NEXT_PAGE.title).performClick()
        composeRule.waitForIdle()
        state = state.copy(noteState = NoteState.Error("読み込めませんでした"))
        composeRule.waitForIdle()

        composeRule.onNodeWithText(HERE_PAGE.title).assertIsDisplayed().performClick()

        composeRule.runOnIdle { assertEquals(listOf(NEXT_PAGE, HERE_PAGE), opened) }
    }

    /**
     * **右が資料のときに見出しの印を押しても、並べ読みを閉じず、右を書きかけ（余白の面）へ替えてその節のメモまで送る。**
     * 「書きかけ｜資料」の切替が残り、資料へ替えると同じ右のノートが出る（→ features/margin_quote.md §5.6）。
     * 閉じていたときは右のノートが消え、並べ読みを開き直すことになった。
     */
    @Test
    fun 並べ読みで右が資料のとき見出しの印を押しても_閉じずに書きかけでメモを見せ_資料へ戻れる() {
        var state by mutableStateOf(
            loadedNote(SHORT_TWO_SECTIONS).withMemos(MarginMemo("節Bのメモ", 1L, "節B"))
                .copy(relatedNotesState = RelatedNotesState.Success(listOf(SIDE_NOTE, OTHER_NOTE), emptyList()))
        )
        var closes = 0
        setSideReadingDesk(
            state = { state },
            onState = { state = it },
            onClose = { closes++ }
        )
        composeRule.onNodeWithText(SIDE_PARAGRAPH).assertIsDisplayed()

        composeRule.onNodeWithContentDescription("この節のメモ 1件").performClick()
        composeRule.waitForIdle()

        assertEquals("印で並べ読みを閉じた", 0, closes)
        composeRule.runOnIdle { assertEquals(SideFace.Draft, state.sideReading.face) }
        composeRule.onNodeWithText("節Bのメモ").assertIsDisplayed()
        composeRule.onNodeWithText(SIDE_PARAGRAPH).assertDoesNotExist()

        composeRule.onNodeWithText("資料（${SIDE_NOTE.title}）").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(SIDE_PARAGRAPH).assertIsDisplayed()
    }

    /**
     * **右が書きかけのときに要約の入口を押しても、並べ読みを閉じず、書きかけの面のまま要約の行を見せる。**
     * 要約は面に出す形で1回だけ頼み、資料へ替えると同じ右のノートが出る（→ features/margin_quote.md §5.6）。
     */
    @Test
    fun 並べ読みで右が書きかけのとき要約の入口を押しても_閉じずに書きかけのまま資料へ戻れる() {
        var state by mutableStateOf(
            loadedNote(SHORT_TWO_SECTIONS).withMemos()
                .copy(relatedNotesState = RelatedNotesState.Success(listOf(SIDE_NOTE, OTHER_NOTE), emptyList()))
        )
        val requests = mutableListOf<Boolean>()
        var closes = 0
        setSideReadingDesk(
            state = { state },
            onState = { state = it },
            onClose = { closes++ },
            onRequestAllSectionSummaries = { _, quietly -> requests += quietly }
        )
        composeRule.onNodeWithText("資料（${SIDE_NOTE.title}）").assertDoesNotExist()
        composeRule.runOnIdle { state = state.copy(sideReading = state.sideReading.withFace(SideFace.Draft)) }
        composeRule.onNode(hasSetTextAction()).assertExists()

        openDeskBar()
        composeRule.onNodeWithContentDescription("全節を要約").performClick()
        composeRule.waitForIdle()

        assertEquals("面に出す形で1回だけ頼んでいない", listOf(false), requests)
        assertEquals("要約の入口で並べ読みを閉じた", 0, closes)
        composeRule.runOnIdle { assertEquals(SideFace.Draft, state.sideReading.face) }
        composeRule.onNode(hasSetTextAction()).assertExists()

        composeRule.onNodeWithText("資料（${SIDE_NOTE.title}）").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(SIDE_PARAGRAPH).assertIsDisplayed()
    }

    /**
     * **並べた相手として時間を数えるのは、右に資料として見えている間だけ**（→ features/desk_memory.md §5）。
     * 書きかけに替える・本文だけにして右を隠すと見えなくなったと知らせ、資料・2面へ戻すとまた知らせる。
     * **JVMでは書けない** — 画面の効果が状態の変化に合わせて知らせるかは、画面を組んでみないと出ない。
     */
    @Test
    fun 右に資料として見えている間だけ_並べた相手として知らせる() {
        var state by mutableStateOf(
            loadedNote(SHORT_TWO_SECTIONS).withMemos()
                .copy(relatedNotesState = RelatedNotesState.Success(listOf(SIDE_NOTE, OTHER_NOTE), emptyList()))
        )
        val reports = mutableListOf<RelatedNote?>()
        setSideReadingDesk(
            state = { state },
            onState = { state = it },
            onClose = {},
            onBesideShownChange = { reports += it }
        )
        composeRule.runOnIdle { assertEquals("右で開いたのに知らせない", SIDE_NOTE, reports.last()) }

        composeRule.runOnIdle { state = state.copy(sideReading = state.sideReading.withFace(SideFace.Draft)) }
        composeRule.runOnIdle { assertNull("書きかけを出している間を数えた", reports.last()) }

        composeRule.runOnIdle { state = state.copy(sideReading = state.sideReading.withFace(SideFace.Reference)) }
        composeRule.runOnIdle { assertEquals(SIDE_NOTE, reports.last()) }

        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeRight(startX = 160.dp.toPx(), endX = 360.dp.toPx(), durationMillis = 300)
        }
        composeRule.runOnIdle { assertNull("右を隠している間を数えた", reports.last()) }
    }

    // ── 再会カードの相手の名前（→ features/desk_memory.md §5・判断10）─────────────────────
    //
    // 名前の入口の4つの責務（右を見せる・資料にする・押すたびに始まりへ送る・戻り先を保つ）は画面にしか無いので、ここで固定する。
    // **前提と保ちたい値を実際に用意する** — 開いたペイン・空の書きかけから始めると、ペインを開く処理や戻り先を省いても緑になる。

    /**
     * **初めて開いたときも、同じ相手の読み直しを読み込み中で待たせた後も、右のリストがブロック0・オフセット0にある。**
     * 右の位置は相手ごとに覚えているので、開く口を呼ぶだけでは途中に残る。並べ読みは閉じず、今のノートは替わらない。
     * **始まりは押した結果から独立した基準で見る** — 初回の表示と比べると、毎回同じ誤った位置へ送る誤りを見逃す。
     */
    @Test
    fun 再会カードの相手の名前で右に始まりから開き_途中まで読んで読み直しを待たせても始まりへ戻る() {
        var opens = 0
        val desk = setBesideCardDesk(loadSlowly = true, onOpenNote = { opens++ })
        composeRule.onNodeWithText(BESIDE_LINE, substring = true).performClick()
        desk.finishLoading()
        composeRule.onNodeWithText(sideParagraph(0)).assertIsDisplayed()
        assertEquals("初めて開いたときに始まりにない", 0f, sideListScrollOffset())

        composeRule.onNode(hasScrollToIndexAction() and hasAnyDescendant(hasText(sideMarkerAt(0), substring = true)))
            .performScrollToIndex(KEPT_SIDE_BLOCK)
        composeRule.onNodeWithText(sideParagraph(0)).assertDoesNotExist()
        assertTrue("途中まで送れていない", sideListScrollOffset() > 0f)

        composeRule.onNodeWithText(BESIDE_LINE, substring = true).performClick()
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertTrue("読み直しを待たせていない", desk.side() is SideReadingState.Loading) }
        desk.finishLoading()

        composeRule.onNodeWithText(sideParagraph(0)).assertIsDisplayed()
        assertEquals("読み直しの後に始まり（ブロック0・オフセット0）へ戻っていない", 0f, sideListScrollOffset())
        composeRule.runOnIdle { assertEquals("今のノートを替えた", 0, opens) }
    }

    /**
     * 右のリストのスクロールの位置。**0 はブロック0・オフセット0。** Compose 1.7.3 の遅延リストは縦の範囲の値を
     * 「先頭に見えている項目の番号 × 500 ＋ その項目のオフセット」で出す（`estimatedLazyScrollOffset`。バイナリで確かめた）。
     * 右のリストは右のノートの段落を持つので、左の本文のリストとは取り違えない。
     */
    private fun sideListScrollOffset(): Float =
        composeRule.onNode(hasScrollToIndexAction() and hasAnyDescendant(hasText(SIDE_MARKER, substring = true)))
            .fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].value()

    /** **ペインを閉じていても、名前でペインを開いて机と資料を出す。** 開く処理を省くと、閉じたまま何も起きない。 */
    @Test
    fun 閉じたペインから再会カードの相手の名前で机と資料が出る() {
        val desk = setBesideCardDesk(paneOpenAtStart = false)
        composeRule.onNodeWithText(sideParagraph(0)).assertDoesNotExist()

        composeRule.onNodeWithText(BESIDE_LINE, substring = true).performClick()
        composeRule.waitForIdle()

        composeRule.runOnIdle { assertTrue("ペインを開いていない", desk.paneOpen()) }
        composeRule.onNodeWithText(sideParagraph(0)).assertIsDisplayed()
    }

    /** 見開きのタブで読んでいても、名前でペインを開くと机が見開きより先に出て、右に資料が出る。 */
    @Test
    fun 見開きのタブから再会カードの相手の名前で机と資料が出る() {
        val desk = setBesideCardDesk(paneOpenAtStart = false, spreadAtStart = true)

        composeRule.onNodeWithText(BESIDE_LINE, substring = true).performClick()
        composeRule.waitForIdle()

        composeRule.runOnIdle { assertTrue("ペインを開いていない", desk.paneOpen()) }
        composeRule.onNodeWithText(sideParagraph(0)).assertIsDisplayed()
    }

    /**
     * **書きかけ（引用・言葉・書き込み先）と余白の位置を保ったまま名前で開き、「← 余白へ戻る」で開く前の位置へ戻る。**
     * 戻り先を関連の一覧にすると、余白は一覧まで送られて、開く前に見ていたメモが外れる。
     */
    @Test
    fun 書きかけと余白の位置を保ったまま名前で開き_余白へ戻ると開く前の位置へ戻る() {
        val memos = (1..BESIDE_MEMOS).map { MarginMemo("並べる前のメモ$it\n${"続きの行。".repeat(4)}", it * 1_000L, "節A") }
        setBesideCardDesk(draft = BESIDE_DRAFT, memos = memos, related = true)
        composeRule.onNodeWithText("並べる前のメモ$BESIDE_KEPT_MEMO", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNode(folded("このノートの関連 2件")).assertIsNotDisplayed()

        composeRule.onNodeWithText(BESIDE_LINE, substring = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(sideParagraph(0)).assertIsDisplayed()

        composeRule.onNodeWithText("余白へ戻る").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("並べる前のメモ$BESIDE_KEPT_MEMO", substring = true).assertIsDisplayed()
        composeRule.onNode(folded("このノートの関連 2件")).assertIsNotDisplayed()
        composeRule.onNode(hasSetTextAction() and hasText(BESIDE_DRAFT.text)).assertExists()
        composeRule.onNodeWithText(BESIDE_QUOTE, substring = true).assertExists()
        composeRule.onNodeWithText("「節B」へ書き込み中").assertExists()
    }

    /**
     * **ほかの節のメモを開いて途中まで送ったまま名前で開き、「← 余白へ戻る」で開いたまま同じメモへ戻る。**
     * 開閉を余白の面の中で持つと、資料へ替えたときに面ごと外れて畳まれ、短くなった面に送っていた位置が収まらない。
     */
    @Test
    fun ほかの節のメモを開いて送ったまま名前で開き_余白へ戻ると開いたまま同じメモへ戻る() {
        val memos = (1..BESIDE_MEMOS).map { MarginMemo("ほかの節のメモ$it\n${"続きの行。".repeat(4)}", it * 1_000L, "節B") }
        setBesideCardDesk(draft = BESIDE_DRAFT, memos = memos, related = true)
        composeRule.onNode(folded("ほかの節のメモ ${BESIDE_MEMOS}件")).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ほかの節のメモ$BESIDE_KEPT_MEMO", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNode(folded("このノートの関連 2件")).assertIsNotDisplayed()

        composeRule.onNodeWithText(BESIDE_LINE, substring = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(sideParagraph(0)).assertIsDisplayed()

        composeRule.onNodeWithText("余白へ戻る").performClick()
        composeRule.waitForIdle()

        composeRule.onNode(unfolded("ほかの節のメモ ${BESIDE_MEMOS}件")).assertExists()
        composeRule.onNodeWithText("ほかの節のメモ$BESIDE_KEPT_MEMO", substring = true).assertIsDisplayed()
        composeRule.onNode(folded("このノートの関連 2件")).assertIsNotDisplayed()
        composeRule.onNode(hasSetTextAction() and hasText(BESIDE_DRAFT.text)).assertExists()
    }

    /**
     * **ほかの節のメモを開いたまま画面を離れ、留守の間に今のノートが替わると、戻ったときは畳まれている。A→B→A と2往復しても同じ。**
     * 開閉の持ち主を保存値で照合しないと、復元のときに前のノートの開閉を採る（画面が組まれている間の切替では起きない）。
     * ノートごとに保存の鍵を分けると、消費されなかった A の値が B の保存に持ち越され、A へ戻ったときに古い開閉が戻る。
     */
    @Test
    fun ほかの節のメモを開いたまま画面を離れ_留守中にノートが替わると戻ったとき畳まれている() {
        var note by mutableStateOf(otherSectionMemosNote(NOTE_A))
        var shown by mutableStateOf(true)
        setOtherSectionMemosDesk(note = { note }, shown = { shown })
        expandOtherSectionMemos()

        fun returnTo(uri: String) {
            composeRule.runOnIdle { shown = false }
            composeRule.waitForIdle()
            composeRule.runOnIdle { note = otherSectionMemosNote(uri) }
            composeRule.waitForIdle()
            composeRule.runOnIdle { shown = true }
            composeRule.waitForIdle()
        }
        returnTo(NOTE_B)
        composeRule.onNode(folded("ほかの節のメモ ${BESIDE_MEMOS}件")).assertExists()

        returnTo(NOTE_A)
        composeRule.onNode(folded("ほかの節のメモ ${BESIDE_MEMOS}件")).assertExists()
    }

    /** 対照: **同じノートのまま画面を離れて戻ると、ほかの節のメモは開いたまま**（復元そのものは効いている）。 */
    @Test
    fun ほかの節のメモを開いたまま画面を離れ_同じノートへ戻ると開いたまま() {
        var shown by mutableStateOf(true)
        setOtherSectionMemosDesk(note = { otherSectionMemosNote(NOTE_A) }, shown = { shown })
        expandOtherSectionMemos()

        composeRule.runOnIdle { shown = false }
        composeRule.waitForIdle()
        composeRule.runOnIdle { shown = true }
        composeRule.waitForIdle()

        composeRule.onNode(unfolded("ほかの節のメモ ${BESIDE_MEMOS}件")).assertExists()
    }

    /** 画面が組まれている間も、今のノートが替わったとき・ペインを閉じて開き直したときは、ほかの節のメモを畳む。 */
    @Test
    fun ほかの節のメモはノートを替えたときとペインを開き直したときに畳む() {
        var note by mutableStateOf(otherSectionMemosNote(NOTE_A))
        var paneOpen by mutableStateOf(true)
        setOtherSectionMemosDesk(note = { note }, paneOpen = { paneOpen })
        expandOtherSectionMemos()

        composeRule.runOnIdle { note = otherSectionMemosNote(NOTE_B) }
        composeRule.waitForIdle()
        composeRule.onNode(folded("ほかの節のメモ ${BESIDE_MEMOS}件")).assertExists()

        expandOtherSectionMemos()
        composeRule.runOnIdle { paneOpen = false }
        composeRule.waitForIdle()
        composeRule.runOnIdle { paneOpen = true }
        composeRule.waitForIdle()
        composeRule.onNode(folded("ほかの節のメモ ${BESIDE_MEMOS}件")).assertExists()
    }

    private fun otherSectionMemosNote(uri: String) = loadedNote(SHORT_TWO_SECTIONS, targetUri = uri)
        .withMemos(*(1..BESIDE_MEMOS).map { MarginMemo("ほかの節のメモ$it", it * 1_000L, "節B") }.toTypedArray())

    /** 本の形の机に、ほかの節のメモを持つノートを出す。[shown] が false の間は画面を離れ、保存値だけが残る（ナビゲーションの戻り先と同じ）。 */
    private fun setOtherSectionMemosDesk(
        note: () -> NoteUiState,
        shown: () -> Boolean = { true },
        paneOpen: () -> Boolean = { true }
    ) {
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                val holder = rememberSaveableStateHolder()
                // 左端に寄せ、戻った最初のフレームからペインを出す（本番の窓の値は外殻が先に持っている）。
                // 端末より広い箱がはみ出すと最初のフレームはペインを出さず、開閉が初期化されて復元の穴が見えなくなる。
                PostureBox(Posture.Book, anchorStart = true) { window ->
                    if (shown()) {
                        holder.SaveableStateProvider(NOTE_SCREEN) {
                            ReaderTab(
                                note(),
                                buildNoteSectionModel(SHORT_TWO_SECTIONS),
                                rememberLazyListState(),
                                marginPaneOpen = paneOpen(),
                                window = window
                            )
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    private fun expandOtherSectionMemos() {
        composeRule.onNode(folded("ほかの節のメモ ${BESIDE_MEMOS}件")).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNode(unfolded("ほかの節のメモ ${BESIDE_MEMOS}件")).assertExists()
    }

    /**
     * **本文だけにして右を隠していても、右が書きかけでも、名前で右に資料として相手を出す。** 書きかけは隠れるだけで残る。
     */
    @Test
    fun 本文だけでも右が書きかけでも_再会カードの相手の名前で右に資料として出す() {
        val desk = setBesideCardDesk(initialSide = SideReadingState.Ready(OTHER_NOTE, SideFace.Draft), draft = BESIDE_DRAFT)
        composeRule.onNode(hasSetTextAction() and hasText(BESIDE_DRAFT.text)).assertExists()
        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeRight(startX = 160.dp.toPx(), endX = 360.dp.toPx(), durationMillis = 300)
        }
        composeRule.onNode(hasSetTextAction()).assertDoesNotExist()

        composeRule.onNodeWithText(BESIDE_LINE, substring = true).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(sideParagraph(0)).assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals(SIDE_NOTE, desk.side().note)
            assertEquals(SideFace.Reference, desk.side().face)
        }
    }

    /**
     * 対照: **名前を押さずに窓を往復して ✎ で机を開くと、右は途中の位置のまま**（契約4）。カードから出した始まりへの依頼は、
     * 一度送った後は窓の往復で送り直さない。
     */
    @Test
    fun 名前で開いて途中まで読んだ後_窓を往復して机を開くと途中の位置のまま() {
        var opened by mutableStateOf(true)
        var paneOpen by mutableStateOf(true)
        var state by mutableStateOf(loadedNote(SHORT_TWO_SECTIONS).withMemos().copy(readingTraceCard = BESIDE_CARD))
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(if (opened) Posture.Book else Posture.Closed) { window ->
                    val current = state
                    ReaderTab(
                        current,
                        buildNoteSectionModel(SHORT_TWO_SECTIONS),
                        rememberLazyListState(),
                        marginPaneOpen = paneOpen,
                        window = window,
                        sideBlocks = buildNoteSectionModel(LONG_SIDE_BODY).blocks.takeIf { current.sideReading is SideReadingState.Ready },
                        onOpenSideReading = { note -> state = state.copy(sideReading = SideReadingState.Ready(note)) },
                        onShowSideFace = { face -> state = state.copy(sideReading = state.sideReading.withFace(face)) },
                        onSetMarginPaneOpen = { paneOpen = it },
                        onResolveBesideNote = { NoteLinkResolution.Open(SIDE_NOTE, heading = null) }
                    )
                }
            }
        }
        composeRule.onNodeWithText(BESIDE_LINE, substring = true).performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollToIndexAction() and hasAnyDescendant(hasText(sideMarkerAt(0), substring = true)))
            .performScrollToIndex(KEPT_SIDE_BLOCK)
        composeRule.onNodeWithText(sideParagraph(KEPT_SIDE_BLOCK)).assertIsDisplayed()

        composeRule.runOnIdle {
            opened = false
            paneOpen = false
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { opened = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("メモの欄を出す").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(sideParagraph(KEPT_SIDE_BLOCK)).assertIsDisplayed()
        composeRule.onNodeWithText(sideParagraph(0)).assertDoesNotExist()
    }

    /** 見つからない相手は知らせるだけで、右も今のノートも替えない。 */
    @Test
    fun 再会カードの相手が見つからなければ知らせて何も替えない() {
        val notices = mutableListOf<String>()
        val desk = setBesideCardDesk(resolve = { NoteLinkResolution.Missing(SIDE_NOTE.title) }, onNotice = { notices += it })

        composeRule.onNodeWithText(BESIDE_LINE, substring = true).performClick()
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            assertEquals(listOf("「${SIDE_NOTE.title}」は見つかりませんでした"), notices)
            assertEquals(SideReadingState.Idle, desk.side())
        }
    }

    /** **閉じた画面では名前を押せない**（判断3）。行は同じで、今のノートを替える入口を出さない。 */
    @Test
    fun 閉じた画面では再会カードの相手の名前は押せない() {
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                ReaderTab(
                    loadedNote(SHORT_TWO_SECTIONS).copy(readingTraceCard = BESIDE_CARD),
                    buildNoteSectionModel(SHORT_TWO_SECTIONS),
                    rememberLazyListState(),
                    onResolveBesideNote = { NoteLinkResolution.Open(SIDE_NOTE, heading = null) }
                )
            }
        }

        composeRule.onNodeWithText(BESIDE_LINE, substring = true).assertIsDisplayed().assertHasNoClickAction()
    }

    /** [setBesideCardDesk] が組んだ机。右の状態とペインの開閉を読み、遅らせた読み込みを終える。 */
    private class BesideDesk(
        val side: () -> SideReadingState,
        val paneOpen: () -> Boolean,
        private val finish: () -> Unit,
        private val composeRule: androidx.compose.ui.test.junit4.ComposeContentTestRule
    ) {
        /** 読み込み中の右を読めた状態へ進める。 */
        fun finishLoading() {
            composeRule.waitForIdle()
            composeRule.runOnIdle { finish() }
            composeRule.waitForIdle()
        }
    }

    /**
     * 本の形の机に、前回並べた相手を持つ再会カードを出す。**右の状態・ペインの開閉・見開きのタブはこの中で可変に持ち**、
     * 開く・閉じる・面の替え・ペインの開閉を状態へ書く。[loadSlowly] なら右を開くと読み込み中で止まり、[BesideDesk.finishLoading] で読めた状態へ進む。
     */
    private fun setBesideCardDesk(
        initialSide: SideReadingState = SideReadingState.Idle,
        resolve: (BesideNote) -> NoteLinkResolution = { NoteLinkResolution.Open(SIDE_NOTE, heading = null) },
        onOpenNote: (RelatedNote) -> Unit = {},
        paneOpenAtStart: Boolean = true,
        spreadAtStart: Boolean = false,
        draft: MarginMemoDraft = MarginMemoDraft(),
        memos: List<MarginMemo> = emptyList(),
        related: Boolean = false,
        loadSlowly: Boolean = false,
        onNotice: (String) -> Unit = {}
    ): BesideDesk {
        var state by mutableStateOf(
            loadedNote(SHORT_TWO_SECTIONS).withMemos(*memos.toTypedArray()).copy(
                readingTraceCard = BESIDE_CARD,
                sideReading = initialSide,
                relatedNotesState = if (related) RelatedNotesState.Success(listOf(SIDE_NOTE, OTHER_NOTE), emptyList()) else RelatedNotesState.Idle
            )
        )
        var paneOpen by mutableStateOf(paneOpenAtStart)
        var spread by mutableStateOf(spreadAtStart)
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Book, Modifier.testTag(DESK_TAG)) { window ->
                    val current = state
                    ReaderTab(
                        current,
                        buildNoteSectionModel(SHORT_TWO_SECTIONS),
                        rememberLazyListState(),
                        marginPaneOpen = paneOpen,
                        window = window,
                        sideBlocks = buildNoteSectionModel(LONG_SIDE_BODY).blocks.takeIf { current.sideReading is SideReadingState.Ready },
                        onOpenSideReading = { note ->
                            state = state.copy(sideReading = if (loadSlowly) SideReadingState.Loading(note) else SideReadingState.Ready(note))
                        },
                        onCloseSideReading = { state = state.copy(sideReading = SideReadingState.Idle) },
                        onShowSideFace = { face -> state = state.copy(sideReading = state.sideReading.withFace(face)) },
                        onResolveBesideNote = resolve,
                        onOpenNote = onOpenNote,
                        onSetMarginPaneOpen = { paneOpen = it },
                        spreadSelected = spread,
                        onSelectSpread = { spread = it },
                        memoDraft = draft,
                        onNotice = onNotice
                    )
                }
            }
        }
        composeRule.waitForIdle()
        return BesideDesk(
            side = { state.sideReading },
            paneOpen = { paneOpen },
            finish = {
                (state.sideReading as? SideReadingState.Loading)?.let { loading ->
                    state = state.copy(sideReading = SideReadingState.Ready(loading.note, loading.face))
                }
            },
            composeRule = composeRule
        )
    }

    /**
     * 本の形の机で、ペインの関連から [SIDE_NOTE] を右で開いたところまで組む。右の面の出し分けは状態へ書き、
     * 閉じる操作は [onClose] を呼んでから状態を落とす。
     */
    private fun setSideReadingDesk(
        state: () -> NoteUiState,
        onState: (NoteUiState) -> Unit,
        onClose: () -> Unit,
        onRequestAllSectionSummaries: (SectionRef, Boolean) -> Unit = { _, _ -> },
        onBesideShownChange: (RelatedNote?) -> Unit = {}
    ) {
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Book, Modifier.testTag(DESK_TAG)) { window ->
                    val current = state()
                    ReaderTab(
                        current,
                        buildNoteSectionModel(SHORT_TWO_SECTIONS),
                        rememberLazyListState(),
                        onRequestAllSectionSummaries = onRequestAllSectionSummaries,
                        marginPaneOpen = true,
                        window = window,
                        sideBlocks = buildNoteSectionModel(SIDE_BODY).blocks.takeIf { current.sideReading is SideReadingState.Ready },
                        onOpenSideReading = { note -> onState(state().copy(sideReading = SideReadingState.Ready(note))) },
                        onCloseSideReading = {
                            onClose()
                            onState(state().copy(sideReading = SideReadingState.Idle))
                        },
                        onShowSideFace = { face -> onState(state().copy(sideReading = state().sideReading.withFace(face))) },
                        onBesideShownChange = onBesideShownChange
                    )
                }
            }
        }
        composeRule.onNode(folded("このノートの関連 2件")).performScrollTo().performClick()
        composeRule.onNodeWithText(SIDE_NOTE.title).performScrollTo().performClick()
        composeRule.waitForIdle()
    }

    private fun performGripAction(label: String) {
        val actions = composeRule.onNodeWithContentDescription("操作を出す").fetchSemanticsNode()
            .config[SemanticsActions.CustomActions]
        composeRule.runOnIdle { assertTrue(actions.first { it.label == label }.action()) }
        composeRule.waitForIdle()
    }

    /** 机の画面の帯を、つまみを下へ払って出す。 */
    private fun openDeskBar() {
        composeRule.onNodeWithContentDescription("操作を出す").performTouchInput { swipeDown(startY = top, endY = bottom + 300f) }
        composeRule.onNodeWithText("別のノートをひらく").assertIsDisplayed()
    }

    /** 机の左の面に本文が出ている・いない。見出しの文字は余白の面にも出るので、段落の文字で見る。 */
    private fun assertMainShown() = composeRule.onAllNodesWithText(SHORT_PARAGRAPH).onFirst().assertIsDisplayed()

    private fun assertMainHidden() = composeRule.onAllNodesWithText(SHORT_PARAGRAPH).assertCountEquals(0)

    /** 本文とペインを並べた机の画面。ペインの入力欄が出ていることを確かめてから返す。 */
    private fun setDesk(onRandomNote: () -> Unit = {}) {
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                // 窓より大きいと中央に寄せて置かれるので、位置はこの箱から測る（→ DESK_TAG）。
                PostureBox(Posture.Book, Modifier.testTag(DESK_TAG)) { window ->
                    ReaderTab(
                        loadedNote(SHORT_TWO_SECTIONS).withMemos(),
                        buildNoteSectionModel(SHORT_TWO_SECTIONS),
                        rememberLazyListState(),
                        marginPaneOpen = true,
                        window = window,
                        onRandomNote = onRandomNote
                    )
                }
            }
        }
        composeRule.onNode(hasSetTextAction()).assertExists()
    }

    // ── 重ねて出すレールと帯（→ features/margin_pane.md §5.1）─────────────────────

    /** **文字の倍率でレールが広がっても、重ねて出したレールが机の帯にかからない。** 倍率2倍でレールは約113dpまで広がる。 */
    @Test
    fun 文字の倍率でレールが広がっても_重ねたレールが机の帯にかからない() {
        assumeDeskWindow()
        setShellWithBand(fontScale = 2f)
        assertBandClearOfRail(widened = true)
    }

    @Test
    fun 倍率1倍でも_重ねたレールは帯にかからない() {
        assumeDeskWindow()
        setShellWithBand(fontScale = 1f)
        assertBandClearOfRail(widened = false)
    }

    /**
     * 本番の外殻（[AppScaffold]）の中に、机のノートの画面を組む。外殻は帯が出ている間レールを重ねて出す。
     * 箱は本番の外殻と同じく窓の左端から置く。
     */
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    private fun setShellWithBand(fontScale: Float) {
        val body = SHORT_TWO_SECTIONS
        val model = buildNoteSectionModel(body)
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale)) {
                    PostureBox(Posture.Book, anchorStart = true) { window ->
                        val nav = rememberNavController()
                        var paneVisible by remember { mutableStateOf(false) }
                        var barShown by remember { mutableStateOf(false) }
                        AppScaffold(
                            windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(960.dp, 720.dp)),
                            navController = nav,
                            snackbarHostState = remember { SnackbarHostState() },
                            notePaneVisible = paneVisible,
                            noteBarShown = barShown,
                            spreadTab = false,
                            spreadSelected = false
                        ) { modifier ->
                            NavHost(navController = nav, startDestination = AppDestination.Note.route, modifier = modifier) {
                                composable(AppDestination.Note.route) {
                                    ReaderTab(
                                        loadedNote(body),
                                        model,
                                        rememberLazyListState(),
                                        marginPaneOpen = true,
                                        window = window,
                                        onMarginPaneVisibleChange = { paneVisible = it },
                                        onDeskBarShownChange = { barShown = it }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    /**
     * **余白メモのシートを出し入れしても、その途中で本文の一覧が広がらない**（→ system/theme_and_ui_refactor.md 判断8）。
     * 広がると、スクロールしていないのに末尾が見えた扱いになって読了と記録され、末尾近くの読む位置も手前へ縮んで戻らない。
     */
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    @Test
    fun シートを出し入れする途中で_本文の一覧が広がらず_末尾近くの読む位置も戻る() {
        val listState = LazyListState()
        val model = buildNoteSectionModel(SPREAD_BODY)
        var state by mutableStateOf(loadedNote(SPREAD_BODY))
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                Box(modifier = Modifier.requiredSize(width = 400.dp, height = 800.dp)) {
                    val nav = rememberNavController()
                    AppScaffold(
                        windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(400.dp, 800.dp)),
                        navController = nav,
                        snackbarHostState = remember { SnackbarHostState() },
                        notePaneVisible = false,
                        memoSheetShown = state.isMarginMemoSheetVisible
                    ) { modifier ->
                        NavHost(navController = nav, startDestination = AppDestination.Note.route, modifier = modifier) {
                            composable(AppDestination.Note.route) { ReaderTab(state, model, listState) }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { runBlocking { listState.scrollToItem(model.blocks.lastIndex) } }
        composeRule.waitForIdle()
        fun shown() = composeRule.runOnUiThread {
            val layout = listState.layoutInfo
            Triple(layout.viewportEndOffset - layout.viewportStartOffset, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
        val before = shown()

        composeRule.mainClock.autoAdvance = false
        listOf(true, false).forEach { open ->
            composeRule.runOnUiThread { state = state.copy(isMarginMemoSheetVisible = open) }
            var lowest = before.first
            repeat(60) {
                composeRule.mainClock.advanceTimeByFrame()
                val height = shown().first
                assertTrue("シートを${if (open) "出す" else "しまう"}途中で一覧が広がった（${before.first}px → ${height}px）", height <= before.first)
                lowest = minOf(lowest, height)
            }
            if (open) assertTrue("シートが本文を覆っていない（$lowest px）", lowest < before.first)
        }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        assertEquals("シートを閉じても読む位置が戻らない", before, shown())
    }

    /**
     * **読み進めるとタブバーが退き、少し戻すと出て、末尾でも出る**（→ system/theme_and_ui_refactor.md 判断11）。戻らないと、ほかのタブへ行けなくなる。
     * 退いた分だけ一覧が伸びても、読む位置と送れる範囲は変わらない。変わると、末尾の近くで読んでいた行が動き、最後の行がバーの後ろに残る。
     */
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class, ExperimentalFoundationApi::class)
    @Test
    fun 読み進めるとタブバーが退き_少し戻すか末尾に着くと出て_読む位置は動かない() {
        val listState = LazyListState()
        val model = buildNoteSectionModel(SPREAD_BODY)
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
                    Box(modifier = Modifier.requiredSize(width = 400.dp, height = 700.dp)) {
                        val nav = rememberNavController()
                        AppScaffold(
                            windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(400.dp, 700.dp)),
                            navController = nav,
                            snackbarHostState = remember { SnackbarHostState() },
                            notePaneVisible = false
                        ) { modifier ->
                            NavHost(navController = nav, startDestination = AppDestination.Note.route, modifier = modifier) {
                                composable(AppDestination.Note.route) { ReaderTab(loadedNote(SPREAD_BODY), model, listState) }
                                composable(AppDestination.Search.route) { Text("さがす画面") }
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        fun position() = composeRule.runOnIdle { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
        fun height() = composeRule.runOnIdle { listState.layoutInfo.viewportSize.height }
        val tab = composeRule.onNodeWithText(AppDestination.Search.label)
        composeRule.runOnIdle { runBlocking { listState.scrollToItem(model.blocks.lastIndex) } }
        val end = position()
        val shortHeight = height()
        val list = composeRule.onNode(hasScrollToIndexAction())
        // 指を止めてから離し、慣性で送らない。止めた位置と、バーが動き終えた後の位置を比べる。
        fun drag(dy: Dp) {
            list.performTouchInput {
                down(center)
                repeat(10) { moveBy(Offset(0f, dy.toPx() / 10)) }
                advanceEventTime(500)
            }
            composeRule.mainClock.advanceTimeByFrame()
            val held = composeRule.runOnUiThread { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            composeRule.waitForIdle()
            assertEquals("タブバーの動きで読む位置が動いた", held, position())
            list.performTouchInput { up() }
            composeRule.waitForIdle()
        }

        drag(260.dp)
        tab.assertExists("戻したのにタブバーが無い")
        drag((-70).dp)
        tab.assertDoesNotExist()
        assertTrue("退いた所まで本文が続いていない", height() > shortHeight)
        drag(50.dp)
        tab.assertExists("少し戻してもタブバーが出ない")
        assertEquals(shortHeight, height())
        drag((-70).dp)
        tab.assertDoesNotExist()
        drag((-400).dp)
        tab.assertExists("末尾でタブバーが出ない")
        assertEquals("末尾の位置が、バーの出ているときと違う", end, position())

        tab.performClick()
        composeRule.onNodeWithText("さがす画面").assertExists()
    }

    /**
     * **タブバーが退いて下に伸びて見えた分は、読んだ所に数えない。** 数えると、末尾を読んでいないノートが読了として残る。
     * 同じ位置なら、退いていてもいなくても同じ所まで読んだと報告する。
     * 退いたまま余白メモを出して閉じても、ノートを替えても、タブバーは出た状態へ戻る。
     */
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class, ExperimentalFoundationApi::class)
    @Test
    fun タブバーが退いて見えた末尾は読了にならず_メモを出すかノートを替えるとタブバーが戻る() {
        val listState = LazyListState()
        val model = buildNoteSectionModel(SPREAD_BODY)
        var state by mutableStateOf(loadedNote(SPREAD_BODY))
        var deepest = 0f
        var latest = 0 to 0f
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
                    Box(modifier = Modifier.requiredSize(width = 400.dp, height = 700.dp)) {
                        val nav = rememberNavController()
                        AppScaffold(
                            windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(400.dp, 700.dp)),
                            navController = nav,
                            snackbarHostState = remember { SnackbarHostState() },
                            notePaneVisible = false,
                            memoSheetShown = state.isMarginMemoSheetVisible
                        ) { modifier ->
                            NavHost(navController = nav, startDestination = AppDestination.Note.route, modifier = modifier) {
                                composable(AppDestination.Note.route) {
                                    ReaderTab(state, model, listState, onReadingProgress = { block, fraction, _, _ ->
                                        latest = block to fraction
                                        deepest = maxOf(deepest, block + fraction)
                                    })
                                }
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        fun lastShown() = composeRule.runOnIdle { listState.layoutInfo.visibleItemsInfo.last().index >= model.blocks.lastIndex }
        val tab = composeRule.onNodeWithText(AppDestination.Search.label)
        // 最後の段落が、タブバーの出ているときは見えず、退くと見える所まで、指で読み進める。
        fun readAlmostToEnd() {
            composeRule.runOnIdle { runBlocking { listState.scrollToItem(model.blocks.lastIndex) } }
            composeRule.waitForIdle()
            while (lastShown()) {
                composeRule.runOnIdle { listState.dispatchRawDelta(-8f) }
                composeRule.waitForIdle()
            }
            composeRule.runOnIdle { listState.dispatchRawDelta(with(composeRule.density) { -200.dp.toPx() }) }
            composeRule.waitForIdle()
            deepest = 0f
            composeRule.onNode(hasScrollToIndexAction()).performTouchInput {
                down(center)
                repeat(10) { moveBy(Offset(0f, (-20).dp.toPx())) }
                advanceEventTime(500)
                up()
            }
            composeRule.waitForIdle()
            tab.assertDoesNotExist()
        }
        fun position() = composeRule.runOnIdle { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }

        readAlmostToEnd()
        assertTrue("退いても末尾が見えていない（この位置では確かめられない）", lastShown())
        assertTrue("退いて見えただけの末尾まで読了になった（$deepest）", deepest <= model.blocks.lastIndex)
        val reading = position()
        listOf(true, false).forEach { open ->
            composeRule.runOnIdle { state = state.copy(isMarginMemoSheetVisible = open) }
            composeRule.waitForIdle()
        }
        tab.assertExists("シートを閉じてもタブバーが無い")
        assertEquals("シートを閉じると読む位置がずれる", reading, position())
        assertTrue("シートを出し入れして、見ていない末尾まで読了になった（$deepest）", deepest <= model.blocks.lastIndex)

        readAlmostToEnd()
        val readWhileRetreated = latest
        composeRule.runOnIdle { state = state.copy(noteLoadId = state.noteLoadId.copy(count = state.noteLoadId.count + 1)) }
        composeRule.waitForIdle()
        tab.assertExists("ノートを替えてもタブバーが無い")
        assertEquals("同じ位置なのに、退いている間は先まで読んだと報告した", latest, readWhileRetreated)
    }

    /** 移る途中で戻ると、ノートの画面は一度も外れない。**そのときも出し直さないと、ほかのタブへ行けなくなる。** */
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class, ExperimentalFoundationApi::class)
    @Test
    fun 全画面へ移る途中で戻っても_退いていたタブバーが出る() {
        val listState = LazyListState()
        val model = buildNoteSectionModel(SPREAD_BODY)
        lateinit var nav: NavHostController
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
                    Box(modifier = Modifier.requiredSize(width = 400.dp, height = 700.dp)) {
                        nav = rememberNavController()
                        AppScaffold(
                            windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(400.dp, 700.dp)),
                            navController = nav,
                            snackbarHostState = remember { SnackbarHostState() },
                            notePaneVisible = false
                        ) { modifier ->
                            NavHost(navController = nav, startDestination = AppDestination.Note.route, modifier = modifier) {
                                composable(AppDestination.Note.route) { ReaderTab(loadedNote(SPREAD_BODY), model, listState) }
                                composable("note_fullscreen") { Text("全画面") }
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val tab = composeRule.onNodeWithText(AppDestination.Search.label)
        fun drag(dy: Dp, x: Dp) {
            composeRule.onRoot().performTouchInput {
                down(Offset(x.toPx(), centerY))
                repeat(10) { moveBy(Offset(0f, dy.toPx() / 10)) }
                advanceEventTime(500)
                up()
            }
            composeRule.waitForIdle()
        }
        drag((-75).dp, x = 200.dp)
        tab.assertDoesNotExist()

        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread { nav.navigate("note_fullscreen") }
        composeRule.mainClock.advanceTimeBy(160)
        composeRule.runOnUiThread { nav.popBackStack() }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        composeRule.onNodeWithText("全画面").assertDoesNotExist()
        tab.assertExists("戻ったのにタブバーが無い")
    }

    /** 低い横長の窓は、本文の高さが一番足りない。左の操作の列を送っても退かせない。 */
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class, ExperimentalFoundationApi::class)
    @Test
    fun 左右2列の窓でも_右の本文を読み進めるとタブバーが退き_戻すと出る() {
        val listState = LazyListState()
        val model = buildNoteSectionModel(SPREAD_BODY)
        lateinit var nav: NavHostController
        var heightDp by mutableIntStateOf(380)
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
                    Box(modifier = Modifier.requiredSize(width = 400.dp, height = heightDp.dp)) {
                        nav = rememberNavController()
                        AppScaffold(
                            windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(400.dp, heightDp.dp)),
                            navController = nav,
                            snackbarHostState = remember { SnackbarHostState() },
                            notePaneVisible = false
                        ) { modifier ->
                            NavHost(navController = nav, startDestination = AppDestination.Note.route, modifier = modifier) {
                                composable(AppDestination.Note.route) { ReaderTab(loadedNote(SPREAD_BODY).copy(readingTraceCard = MEMO_CARD), model, listState) }
                                composable("note_fullscreen") { Text("全画面") }
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        val tab = composeRule.onNodeWithText(AppDestination.Search.label)
        fun drag(dy: Dp, x: Dp) {
            composeRule.onRoot().performTouchInput {
                down(Offset(x.toPx(), centerY + (heightDp / 2 - 130).dp.toPx())) // タブバーのすぐ上。縦に積む窓では、上の操作とカードの下の本文に当てる
                repeat(10) { moveBy(Offset(0f, dy.toPx() / 10)) }
                advanceEventTime(500)
                up()
            }
            composeRule.waitForIdle()
        }
        drag((-75).dp, x = 60.dp)
        tab.assertExists("左の列を送っただけでタブバーが退いた")
        drag((-75).dp, x = 320.dp)
        composeRule.runOnIdle { assertTrue("右の本文が送られていない", listState.canScrollBackward) }
        tab.assertDoesNotExist()
        drag(60.dp, x = 320.dp)
        tab.assertExists("戻してもタブバーが出ない")

        listOf(700, 380).forEach { next ->
            drag((-75).dp, x = 320.dp)
            assertEquals("高さ ${heightDp}dp で読み進めてもタブバーが退かない（${listState.firstVisibleItemIndex}）", 0, composeRule.onAllNodesWithText(AppDestination.Search.label).fetchSemanticsNodes().size)
            composeRule.runOnIdle { heightDp = next }
            composeRule.waitForIdle()
            tab.assertExists("退いたまま窓の高さが ${next}dp になり、並べ方が替わったのにタブバーが無い")
        }
    }

    /** **シートを画面いっぱいに広げてから下へ払って閉じても、末尾近くの読む位置が戻る。** 広げている間、本文の一覧は1行も残らないほど低くなる。 */
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    @Test
    fun シートを画面いっぱいに広げて払って閉じても_末尾近くの読む位置が戻る() {
        val listState = LazyListState()
        val model = buildNoteSectionModel(SPREAD_BODY)
        val memos = (1..20).map { MarginMemo("メモ$it", it.toLong(), null) }
        var state by mutableStateOf(loadedNote(SPREAD_BODY).withMemos(*memos.toTypedArray()))
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                Box(modifier = Modifier.requiredSize(width = 400.dp, height = 800.dp)) {
                    val nav = rememberNavController()
                    AppScaffold(
                        windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(400.dp, 800.dp)),
                        navController = nav,
                        snackbarHostState = remember { SnackbarHostState() },
                        notePaneVisible = false,
                        memoSheetShown = state.isMarginMemoSheetVisible
                    ) { modifier ->
                        NavHost(navController = nav, startDestination = AppDestination.Note.route, modifier = modifier) {
                            composable(AppDestination.Note.route) {
                                ReaderTab(state, model, listState, onDismissMarginMemo = { state = state.copy(isMarginMemoSheetVisible = false) })
                            }
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { runBlocking { listState.scrollToItem(model.blocks.lastIndex) } }
        composeRule.waitForIdle()
        fun shown() = composeRule.runOnIdle { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
        val before = shown()
        val fullHeight = composeRule.runOnIdle { listState.layoutInfo.viewportSize.height }

        composeRule.runOnIdle { state = state.copy(isMarginMemoSheetVisible = true) }
        composeRule.waitForIdle()
        composeRule.mainClock.advanceTimeBy(200)
        // 始点はシートの中（「閉じる」の左）に置く。上へは、広げ切った後に中身まで送ってしまわない距離にとどめる。
        val close = composeRule.onNodeWithText("閉じる")
        val start: TouchInjectionScope.() -> Offset = { Offset(center.x - 120.dp.toPx(), center.y) }
        close.performTouchInput { swipe(start(), start() - Offset(0f, 340.dp.toPx()), durationMillis = 200) }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertTrue("シートが画面いっぱいに広がっていない", listState.layoutInfo.viewportSize.height < fullHeight / 4) }
        close.performTouchInput { swipe(start(), start() + Offset(0f, 620.dp.toPx()), durationMillis = 200) }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertFalse("シートが閉じていない", state.isMarginMemoSheetVisible) }
        assertEquals("読む位置が戻らない", before, shown())
    }

    /**
     * 「引用して書く」では、シートとキーボードが一緒に上がる。**どちらもまだ低いうちに上の操作を隠すと、その高さだけ一覧が広がり**、
     * スクロールしていないのに末尾まで読了と記録される。
     */
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class, ExperimentalComposeUiApi::class)
    @Test
    fun シートとキーボードが一緒に動く途中でも_本文の一覧が広がらず_末尾近くの読む位置も戻る() {
        assumeTrue("Insets の注入は API 30 以上でだけ Compose へ届く", Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
        val listState = LazyListState()
        val model = buildNoteSectionModel(SPREAD_BODY)
        var state by mutableStateOf(loadedNote(SPREAD_BODY))
        lateinit var view: View
        composeRule.setContent {
            view = LocalView.current
            // 本物のキーボードは出さない。出ると、配った高さを上書きする。
            InterceptPlatformTextInput(interceptor = { _, _ -> awaitCancellation() }) {
                AppTheme(darkTheme = false) {
                    Box(modifier = Modifier.requiredSize(width = 400.dp, height = 800.dp)) {
                        val nav = rememberNavController()
                        AppScaffold(
                            windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(400.dp, 800.dp)),
                            navController = nav,
                            snackbarHostState = remember { SnackbarHostState() },
                            notePaneVisible = false,
                            memoSheetShown = state.isMarginMemoSheetVisible
                        ) { modifier ->
                            NavHost(navController = nav, startDestination = AppDestination.Note.route, modifier = modifier) {
                                composable(AppDestination.Note.route) { ReaderTab(state, model, listState, initialMemoFocusIntent = true) }
                            }
                        }
                    }
                }
            }
        }
        fun keyboard(heightDp: Int) = composeRule.runOnUiThread {
            val density = view.resources.displayMetrics.density
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, (24 * density).roundToInt()))
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, (heightDp * density).roundToInt()))
                .build()
            ViewCompat.dispatchApplyWindowInsets(view, insets)
        }
        keyboard(0)
        composeRule.waitForIdle()
        composeRule.runOnIdle { runBlocking { listState.scrollToItem(model.blocks.lastIndex) } }
        composeRule.waitForIdle()
        fun shown() = composeRule.runOnUiThread {
            val layout = listState.layoutInfo
            Triple(layout.viewportEndOffset - layout.viewportStartOffset, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
        val before = shown()

        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread { state = state.copy(isMarginMemoSheetVisible = true) }
        repeat(60) { frame ->
            keyboard(minOf(20 * frame, 260))
            composeRule.mainClock.advanceTimeByFrame()
            val height = shown().first
            assertTrue("出す途中の${frame}枚目で一覧が広がった（${before.first}px → ${height}px）", height <= before.first)
        }
        composeRule.onNodeWithText("Rediscover").assertDoesNotExist()
        composeRule.runOnUiThread { state = state.copy(isMarginMemoSheetVisible = false) }
        repeat(60) { frame ->
            keyboard(maxOf(260 - 20 * frame, 0))
            composeRule.mainClock.advanceTimeByFrame()
            val height = shown().first
            assertTrue("しまう途中の${frame}枚目で一覧が広がった（${before.first}px → ${height}px）", height <= before.first)
        }
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        assertEquals("シートを閉じても読む位置が戻らない", before, shown())
    }

    /**
     * **末尾をまだ見ていない位置で書き、キーボードを出したままシートを閉じても、読んでいない末尾まで読了にならず、読む位置も戻る。**
     * 書いている間は上の操作と再会カードを隠しているので、閉じる途中でその高さが本文に回ると、最後の段落が一瞬見えて読了として残る。
     */
    @Test
    fun 書いたままシートを閉じても_見ていない末尾は読了にならない() = assertClosingKeepsProgress(card = false)

    /** 再会カードがあると、隠して空く高さがさらに大きい。 */
    @Test
    fun 再会カードのあるノートで書いたままシートを閉じても_見ていない末尾は読了にならない() = assertClosingKeepsProgress(card = true)

    /** 分割画面のような低い窓では、隠して空く高さが、シートとキーボードが覆う高さを上回る。 */
    @Test
    fun 低い窓で書き始めても_見ていない末尾は読了にならない() = assertClosingKeepsProgress(card = true, windowDp = 480, keyboardTopDp = 100)

    /** 書いている間に分割画面の境い目を動かす・回転するなどで、窓の高さが変わる。 */
    @Test
    fun 書いている間に窓の高さが変わっても_見ていない末尾は読了にならない() =
        assertClosingKeepsProgress(card = true, windowDp = 480, keyboardTopDp = 100, grownWindowDp = 481)

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class, ExperimentalComposeUiApi::class, ExperimentalFoundationApi::class)
    private fun assertClosingKeepsProgress(card: Boolean, windowDp: Int = 800, keyboardTopDp: Int = 280, grownWindowDp: Int = windowDp) {
        assumeTrue("Insets の注入は API 30 以上でだけ Compose へ届く", Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
        val listState = LazyListState()
        val model = buildNoteSectionModel(SPREAD_BODY)
        val note = loadedNote(SPREAD_BODY).withMemos()
        var state by mutableStateOf(if (card) note.copy(readingTraceCard = MEMO_CARD) else note)
        var deepest = 0f
        var heightDp by mutableIntStateOf(windowDp)
        lateinit var view: View
        composeRule.setContent {
            view = LocalView.current
            InterceptPlatformTextInput(interceptor = { _, _ -> awaitCancellation() }) {
                AppTheme(darkTheme = false) {
                    // 端まで送ったときの伸びは、指を置いている間ずっと描き直すので、時計を止めたテストの待ちが終わらない。
                    CompositionLocalProvider(LocalOverscrollConfiguration provides null) {
                    Box(modifier = Modifier.requiredSize(width = 400.dp, height = heightDp.dp)) {
                        val nav = rememberNavController()
                        AppScaffold(
                            windowSizeClass = WindowSizeClass.calculateFromSize(DpSize(400.dp, heightDp.dp)),
                            navController = nav,
                            snackbarHostState = remember { SnackbarHostState() },
                            notePaneVisible = false,
                            memoSheetShown = state.isMarginMemoSheetVisible
                        ) { modifier ->
                            NavHost(navController = nav, startDestination = AppDestination.Note.route, modifier = modifier) {
                                composable(AppDestination.Note.route) {
                                    ReaderTab(
                                        state, model, listState,
                                        onReadingProgress = { block, fraction, _, _ -> deepest = maxOf(deepest, block + fraction) },
                                        onDismissMarginMemo = { state = state.copy(isMarginMemoSheetVisible = false) }
                                    )
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
        var keyboardDp = 0
        fun keyboard(heightDp: Int) = composeRule.runOnUiThread {
            keyboardDp = heightDp
            val density = view.resources.displayMetrics.density
            val insets = WindowInsetsCompat.Builder()
                .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, (24 * density).roundToInt()))
                .setInsets(WindowInsetsCompat.Type.ime(), Insets.of(0, 0, 0, (heightDp * density).roundToInt()))
                .build()
            ViewCompat.dispatchApplyWindowInsets(view, insets)
        }
        keyboard(0)
        composeRule.waitForIdle()
        composeRule.runOnIdle { runBlocking { listState.scrollToItem(model.blocks.lastIndex) } }
        composeRule.waitForIdle()
        fun shown() = composeRule.runOnUiThread {
            Triple(listState.layoutInfo.viewportSize.height, listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
        // 最後の段落が、ちょうど見えなくなるところまで戻す。
        while (composeRule.runOnIdle { listState.layoutInfo.visibleItemsInfo.last().index >= model.blocks.lastIndex }) {
            composeRule.runOnIdle { listState.dispatchRawDelta(-8f) }
            composeRule.waitForIdle()
        }
        val before = shown()

        listOf<Pair<String, () -> Unit>>(
            // 題名の行を引いても動かない。つまみを引くと、先にキーボードだけが閉じる。もう一度引くとシートが閉じる。
            "払って" to {
                listOf(false, true, true).forEachIndexed { pull, fromHandle ->
                    // 低い窓や大きい文字では題名の行が隠れるので、つまみそのものの位置から引く。
                    val handle = composeRule.onNode(isSheetHandle()).fetchSemanticsNode().boundsInRoot
                    val root = composeRule.onRoot()
                    root.performTouchInput { down(Offset(handle.center.x, if (fromHandle) handle.center.y else handle.bottom + 8.dp.toPx())) }
                    repeat(15) {
                        root.performTouchInput { moveBy(Offset(0f, 16.dp.toPx())) }
                        composeRule.mainClock.advanceTimeByFrame()
                    }
                    root.performTouchInput { up() }
                    if (pull == 1) composeRule.onNode(hasSetTextAction()).assertIsNotFocused()
                    repeat(60) {
                        if (pull > 0) keyboard(maxOf(keyboardDp - 20, 0))
                        composeRule.mainClock.advanceTimeByFrame()
                    }
                }
            },
            "閉じるボタンで" to {
                // 低い窓では、書いている間は入力欄まで送られていて、題名の行が上に隠れている。
                composeRule.mainClock.autoAdvance = true
                composeRule.onNodeWithText("閉じる").performScrollTo()
                composeRule.mainClock.autoAdvance = false
                composeRule.onNodeWithText("閉じる").performClick()
                // シートが隠れ切るまで、キーボードは出たままにする。
                repeat(60) { composeRule.mainClock.advanceTimeByFrame() }
                while (keyboardDp > 0) {
                    keyboard(maxOf(keyboardDp - 20, 0))
                    composeRule.mainClock.advanceTimeByFrame()
                }
            }
        ).forEach { (how, close) ->
            composeRule.runOnIdle {
                heightDp = windowDp
            }
            composeRule.waitForIdle()
            assertEquals("窓を戻した後の位置", before, shown())
            composeRule.runOnIdle {
                deepest = 0f
                state = state.copy(isMarginMemoSheetVisible = true)
            }
            composeRule.waitForIdle()
            composeRule.onNode(hasSetTextAction()).performClick()
            composeRule.mainClock.autoAdvance = false
            while (keyboardDp < keyboardTopDp) {
                keyboard(keyboardDp + 20)
                composeRule.mainClock.advanceTimeByFrame()
            }
            repeat(60) { composeRule.mainClock.advanceTimeByFrame() }
            composeRule.onNodeWithText("Rediscover").assertDoesNotExist()
            composeRule.runOnUiThread { heightDp = grownWindowDp }
            repeat(10) { composeRule.mainClock.advanceTimeByFrame() }

            close()

            composeRule.mainClock.autoAdvance = true
            composeRule.waitForIdle()
            composeRule.runOnIdle { assertFalse("${how}シートが閉じていない", state.isMarginMemoSheetVisible) }
            assertTrue("${how}閉じる途中で、見ていない末尾まで読了になった（$deepest）", deepest <= model.blocks.lastIndex)
            assertEquals("${how}閉じても読む位置が戻らない", before.second to before.third, shown().second to shown().third)
        }
        // 実際に末尾まで送れば、読了になる。
        composeRule.runOnIdle { runBlocking { listState.scrollToItem(model.blocks.lastIndex, 10_000) } }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals("末尾まで送ったのに読了にならない", model.blocks.size.toFloat(), deepest, 0.01f) }
    }

    /** シートのつまみ。書いている間はキーボードを閉じる操作を、ほかのときは器がシートを閉じる操作を持つ。 */
    private fun isSheetHandle() = SemanticsMatcher("シートのつまみ") { node ->
        SemanticsActions.Dismiss in node.config ||
            (SemanticsActions.OnClick in node.config && node.config[SemanticsActions.OnClick].label == "キーボードを閉じる")
    }

    /** 本文に指を置いたまま（慣性の途中でも同じ）窓が広がっても、広がって見えた分は送って読んだ分ではない。 */
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    @Test
    fun 本文を送っている最中に窓が広がっても_見ていない末尾は読了にならない() {
        val listState = LazyListState()
        val model = buildNoteSectionModel(SPREAD_BODY)
        val state = loadedNote(SPREAD_BODY).withMemos().copy(isMarginMemoSheetVisible = true)
        var heightDp by mutableIntStateOf(600)
        var deepest = 0f
        lateinit var scope: CoroutineScope
        lateinit var finger: Job
        composeRule.setContent {
            scope = rememberCoroutineScope()
            AppTheme(darkTheme = false) {
                Box(modifier = Modifier.requiredSize(width = 400.dp, height = heightDp.dp)) {
                    ReaderTab(state, model, listState, onReadingProgress = { block, fraction, _, _ -> deepest = maxOf(deepest, block + fraction) })
                }
            }
        }
        composeRule.runOnIdle { runBlocking { listState.scrollToItem(model.blocks.lastIndex - 1) } }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            deepest = 0f
            // 送ったところで止め、送りを終わらせない。
            finger = scope.launch {
                listState.scroll(MutatePriority.UserInput) {
                    scrollBy(8f)
                    awaitCancellation()
                }
            }
        }
        composeRule.waitForIdle()
        val read = composeRule.runOnIdle {
            assertTrue("前提: 送っている最中", listState.isScrollInProgress)
            assertTrue("前提: 送った分は記録され、末尾は見えていない（$deepest）", deepest > 0f && deepest < model.blocks.size)
            heightDp = 800
            deepest
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertFalse("前提: 広がって末尾まで見えている（${listState.layoutInfo.visibleItemsInfo.map { it.index }}・$read）", listState.canScrollForward)
            assertEquals("窓が広がっただけで記録が進んだ", read, deepest, 0.01f)
            finger.cancel()
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            assertFalse("前提: 指を離した", listState.isScrollInProgress)
            assertEquals("動かさずに指を離しただけで記録が進んだ", read, deepest, 0.01f)
        }
    }

    /** シートとキーボードに押されて本文が1行も見えない間にも、慣性の送りは続く。**見ていない節まで読んだことにしない。** */
    @Test
    fun 本文の高さが無い間に送っても_読んだ所に数えず_見えてから送ると数える() {
        val listState = LazyListState()
        val model = buildNoteSectionModel(SPREAD_BODY)
        val state = loadedNote(SPREAD_BODY).withMemos().copy(isMarginMemoSheetVisible = true)
        var heightDp by mutableIntStateOf(480)
        val reported = mutableListOf<Int>()
        lateinit var scope: CoroutineScope
        composeRule.setContent {
            scope = rememberCoroutineScope()
            AppTheme(darkTheme = false) {
                Box(modifier = Modifier.requiredSize(width = 400.dp, height = heightDp.dp)) {
                    ReaderTab(state, model, listState, onReadingProgress = { block, _, _, _ -> reported += block })
                }
            }
        }
        composeRule.waitForIdle()
        fun send(px: Float) {
            composeRule.runOnIdle { scope.launch { listState.scroll(MutatePriority.UserInput) { repeat(4) { scrollBy(px / 4); withFrameNanos { } } } } }
            composeRule.waitForIdle()
        }
        composeRule.runOnIdle {
            assertEquals("前提: 本文が見えていない", 0, listState.layoutInfo.viewportSize.height)
            reported.clear()
        }
        send(800f)
        composeRule.runOnIdle {
            assertTrue("前提: 位置は進んだ", listState.firstVisibleItemIndex > 0)
            assertEquals("見えていない段落を、読んだと報告した", emptyList<Int>(), reported)
            heightDp = 800
        }
        composeRule.waitForIdle()
        send(200f)
        composeRule.runOnIdle { assertTrue("見えてから送った分が報告されない", reported.isNotEmpty()) }
    }

    /** シートを出したまま本文を自分で送って読んだ分は、記録に残り、閉じても元の位置へ引き戻されない。 */
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    @Test
    fun シートを出したまま本文を末尾まで送れば_読了になり位置も残る() {
        val listState = LazyListState()
        val model = buildNoteSectionModel(SPREAD_BODY)
        var state by mutableStateOf(loadedNote(SPREAD_BODY).withMemos())
        var deepest = 0f
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                Box(modifier = Modifier.requiredSize(width = 400.dp, height = 800.dp)) {
                    ReaderTab(
                        state, model, listState,
                        onReadingProgress = { block, fraction, _, _ -> deepest = maxOf(deepest, block + fraction) },
                        onDismissMarginMemo = { state = state.copy(isMarginMemoSheetVisible = false) }
                    )
                }
            }
        }
        composeRule.runOnIdle { runBlocking { listState.scrollToItem(model.blocks.lastIndex - 12) } }
        composeRule.waitForIdle()
        composeRule.runOnIdle { state = state.copy(isMarginMemoSheetVisible = true) }
        composeRule.waitForIdle()
        composeRule.runOnIdle {
            deepest = 0f
            assertTrue("最初から末尾が見えている", listState.canScrollForward)
        }
        repeat(20) {
            if (composeRule.runOnIdle { listState.canScrollForward }) {
                composeRule.onNode(hasScrollToIndexAction()).performTouchInput { swipeUp() }
                composeRule.waitForIdle()
            }
        }
        composeRule.runOnIdle { assertEquals("自分で送って読んだのに読了にならない", model.blocks.size.toFloat(), deepest, 0.01f) }
        val read = composeRule.runOnIdle { listState.firstVisibleItemIndex }

        composeRule.onNodeWithText("閉じる").performClick()
        composeRule.waitForIdle()
        // 閉じると一覧が高くなり、末尾がそのまま見えている分だけ手前から始まる。前に読んでいた所までは戻らない。
        composeRule.runOnIdle {
            assertFalse("末尾から引き戻された（$read → ${listState.firstVisibleItemIndex}）", listState.canScrollForward)
        }
    }

    /**
     * 帯を出し、重ねて出したレールの右端と、帯の左端（下端のつまみの段）を比べる。
     * [widened] なら、先にレールが最小幅より広いことを確かめる — 広がっていなければ、確かめたいことが起きていない。
     */
    private fun assertBandClearOfRail(widened: Boolean) {
        openDeskBar()
        composeRule.waitForIdle()
        val rails = composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.SelectableGroup)).fetchSemanticsNodes()
        assertEquals("重ねて出したレールが1本ではない", 1, rails.size)
        val rail = rails.single().boundsInRoot
        val band = composeRule.onNodeWithContentDescription("操作をしまう").fetchSemanticsNode().boundsInRoot
        if (widened) {
            val minRail = with(composeRule.density) { 80.dp.toPx() }
            assertTrue("この倍率でレールが最小幅より広がっていない（幅 ${rail.width}px）", rail.width > minRail + 1f)
        }
        assertTrue("帯がレールの下に入った（レールの右端 ${rail.right}px・帯の左端 ${band.left}px）", band.left >= rail.right)
    }

    // ── 本文の見開き（→ features/note_spread.md）──────────────────────────────

    /** **見開きのタブを選ぶと、本文を左右2ページに組む。** 先頭は左ページ、続きは右ページに出て、どの段落も折り目をまたがない。 */
    @Test
    fun 見開きのタブを選ぶと_本文を左右2ページの見開きに組み_折り目をまたがない() {
        assumeDeskWindow()
        setSpread(SPREAD_BODY)
        val center = deskCenter()

        assertTrue("先頭が左ページに無い", shownBounds(paragraphText(0))!!.right <= center)
        assertNotNull("右ページに続きが出ていない", (1 until SPREAD_PARAGRAPHS).firstOrNull { (shownBounds(paragraphText(it))?.left ?: 0f) >= center })
        (0 until SPREAD_PARAGRAPHS).forEach { index ->
            shownBounds(paragraphText(index))?.let { bounds ->
                assertFalse("段落$index が折り目をまたぐ: $bounds / $center", bounds.left < center && bounds.right > center)
            }
        }
    }

    /** **左へ払うと次の見開きへめくり、読む位置（左ページの先頭）を一覧へ書き戻す。** 短い段落は割れないので、次の見開きは前の最後の段落の次から始まる。 */
    @Test
    fun 見開きを左へ払うと次の見開きへめくり_読む位置を一覧へ書き戻す() {
        assumeDeskWindow()
        val listState = LazyListState()
        setSpread(SPREAD_BODY, listState = listState)
        val lastOnFirst = (0 until SPREAD_PARAGRAPHS).last { shownBounds(paragraphText(it)) != null }

        turnSpread()

        composeRule.runOnIdle { assertEquals(lastOnFirst + 1, listState.firstVisibleItemIndex) }
        assertNotNull(shownBounds(paragraphText(lastOnFirst + 1)))
        assertNull("前の見開きが残っている", shownBounds(paragraphText(0)))
    }

    /**
     * **読み上げの操作で見開きを送れる**（→ features/note_spread.md §5「めくり」）。払ってめくったときと同じく、読む位置が次の見開きの
     * 左ページの先頭になって一覧へ書き戻され、今の位置を「n番目の見開き」で伝える。最初の見開きでは前へ送る操作を出さない。
     */
    @Test
    fun 読み上げの操作で見開きを送ると_読む位置を書き戻し_何番目の見開きかを伝える() {
        assumeDeskWindow()
        val listState = LazyListState()
        setSpread(SPREAD_BODY, listState = listState)
        val lastOnFirst = (0 until SPREAD_PARAGRAPHS).last { shownBounds(paragraphText(it)) != null }
        val pager = SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription) and
            SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions)
        fun labels() = composeRule.onNode(pager).fetchSemanticsNode().config[SemanticsActions.CustomActions].map { it.label }
        fun position() = composeRule.onNode(pager).fetchSemanticsNode().config[SemanticsProperties.StateDescription]

        assertEquals("1番目の見開き", position())
        assertEquals("最初の見開きで前へ送る操作を出した", listOf("次の見開きへ"), labels())

        val next = composeRule.onNode(pager).fetchSemanticsNode().config[SemanticsActions.CustomActions].single { it.label == "次の見開きへ" }
        composeRule.runOnIdle { assertTrue(next.action()) }
        composeRule.waitForIdle()

        composeRule.runOnIdle { assertEquals("送った見開きの読む位置を書き戻していない", lastOnFirst + 1, listState.firstVisibleItemIndex) }
        assertEquals("2番目の見開き", position())
        assertTrue("2番目の見開きで前へ送る操作が無い", "前の見開きへ" in labels())
        assertNotNull(shownBounds(paragraphText(lastOnFirst + 1)))
        assertNull("前の見開きが残っている", shownBounds(paragraphText(0)))
    }

    /**
     * **長い段落の途中までめくっても、同じ段落の先頭への送りで毎回先頭の見開きへ戻る**（→ features/note_spread.md §5「位置の書き込み」）。
     * めくっても一覧の位置は同じブロックのままなので、値の変化だけを見ると送りを見分けられない。何番目の見開きかで見分ける。
     */
    @Test
    fun 長い段落の途中までめくっても_同じ段落の先頭への送りで毎回先頭の見開きへ戻る() {
        assumeDeskWindow()
        val listState = LazyListState()
        val position = BodyPosition(listState)
        setSpread(LONG_PARAGRAPH, listState = listState, position = position)

        repeat(2) {
            turnSpread()
            assertEquals("2番目の見開き", spreadPosition())
            composeRule.runOnIdle { assertEquals("同じ段落の中のはず", 0, listState.firstVisibleItemIndex) }
            composeRule.runOnIdle { position.moveTo(0) }
            assertEquals(FIRST_SPREAD, spreadPosition())
        }
    }

    /** **一覧を一度も組まずに見開きへ入っても、送りが効く。** `scrollToItem` は一覧の初回の配置を待つので、口は配置を待たない形で書く。 */
    @Test
    fun 一覧を一度も組まずに見開きへ入っても_送りでその段落の見開きを出す() {
        assumeDeskWindow()
        val listState = LazyListState()
        val position = BodyPosition(listState)
        setSpread(SPREAD_BODY, listState = listState, position = position)

        composeRule.runOnIdle { position.moveTo(JUMPED_SPREAD_BLOCK) }

        assertNotNull("送った段落が出ていない", shownBounds(paragraphText(JUMPED_SPREAD_BLOCK)))
        assertNull(shownBounds(paragraphText(0)))
    }

    /** **めくり終えたら、出ている最後の段落までを読んだ位置として記録へ送る。** めくるほど先へ進む。 */
    @Test
    fun 見開きで読んだ位置を記録へ送り_めくると先へ進む() {
        assumeDeskWindow()
        val reports = mutableListOf<Int>()
        setSpread(SPREAD_BODY, onReadingProgress = { block, _, _, _ -> reports += block })
        val lastOnFirst = (0 until SPREAD_PARAGRAPHS).last { shownBounds(paragraphText(it)) != null }
        composeRule.runOnIdle { assertEquals("最初の見開きの最後の段落を送っていない: $reports", lastOnFirst, reports.lastOrNull()) }

        turnSpread()

        composeRule.runOnIdle { assertTrue("めくっても先へ進まない: $reports", (reports.lastOrNull() ?: -1) > lastOnFirst) }
    }

    /**
     * **閉じた外画面では読む位置のブロックから縦に流す。本の形へ戻すと、ふだんの画面で同じブロックから始まり、見開きを選び直すとそのブロックを含む見開き。**
     * ブロックで受け渡す。開いた直後に見開きへ入らないのは初期状態の規則で、外殻が閉じた窓で読む形をふだんへ戻す（→ features/fold_experience.md §6）。
     */
    @Test
    fun 閉じた外画面へ替えて戻すと_ふだんの画面で読む位置のブロックから読め_見開きを選び直すと同じブロック() {
        assumeDeskWindow()
        val listState = LazyListState()
        var opened by mutableStateOf(true)
        var spread by mutableStateOf(true)
        setSpread(SPREAD_BODY, listState = listState, opened = { opened }, spread = { spread })
        turnSpread()
        val anchor = composeRule.runOnIdle { listState.firstVisibleItemIndex }

        // 外殻と同じく、見開きのタブを出せない窓へ替えたら読む形をふだんへ戻す。
        composeRule.runOnIdle {
            opened = false
            spread = false
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals("縦の流しが読む位置のブロックから始まらない", anchor, listState.firstVisibleItemIndex) }

        opened = true
        composeRule.waitForIdle()
        composeRule.onNodeWithText("別のノートをひらく").assertIsDisplayed()
        composeRule.runOnIdle { assertEquals("ふだんの画面が読む位置のブロックから始まらない", anchor, listState.firstVisibleItemIndex) }

        spread = true
        composeRule.waitForIdle()
        assertNotNull("見開きを選び直した見開きに読む位置のブロックが無い", shownBounds(paragraphText(anchor)))
    }

    /**
     * **見開きのタブでは、戻る操作でノートのタブ（ふだんの画面）へ戻る**（→ features/note_spread.md §5「見開きのタブ」）。帯が出ていれば帯が先。
     */
    @Test
    fun 見開きでは戻る操作で_帯をしまってからノートのタブへ戻る() {
        assumeDeskWindow()
        var spread by mutableStateOf(true)
        setSpread(SPREAD_BODY, spread = { spread }, onSelectSpread = { spread = it })
        openDeskBar()

        Espresso.pressBack()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("別のノートをひらく").assertDoesNotExist()
        composeRule.runOnIdle { assertTrue("帯より先にノートのタブへ戻った", spread) }

        Espresso.pressBack()
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertFalse("戻る操作でノートのタブへ戻らない", spread) }
        composeRule.onNodeWithText("別のノートをひらく").assertIsDisplayed()
    }

    /** **見開きから ✎ で机へ入り、机の ✎ でしまうと見開きへ戻る**（入った元へ戻る → features/margin_pane.md §5.4）。 */
    @Test
    fun 見開きから入った机をしまうと見開きへ戻る() {
        assumeDeskWindow()
        var paneOpen by mutableStateOf(false)
        setSpread(SPREAD_BODY, paneOpen = { paneOpen }, onSetMarginPaneOpen = { paneOpen = it })
        val center = deskCenter()

        openDeskBar()
        composeRule.onNodeWithContentDescription("メモの欄を出す").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).assertExists()

        openDeskBar()
        composeRule.onNodeWithContentDescription("メモの欄をしまう").performClick()
        composeRule.waitForIdle()
        composeRule.onNode(hasSetTextAction()).assertDoesNotExist()
        assertNotNull("見開きへ戻らない", (1 until SPREAD_PARAGRAPHS).firstOrNull { (shownBounds(paragraphText(it))?.left ?: 0f) >= center })
    }

    /** **ペインを開くと机になり、左の本文は読む位置のブロックから始まる。** */
    @Test
    fun 見開きでペインを開くと_机の本文は読む位置のブロックから始まる() {
        assumeDeskWindow()
        val listState = LazyListState()
        var paneOpen by mutableStateOf(false)
        setSpread(SPREAD_BODY, listState = listState, paneOpen = { paneOpen })
        turnSpread()
        val anchor = composeRule.runOnIdle { listState.firstVisibleItemIndex }

        paneOpen = true
        composeRule.waitForIdle()

        composeRule.onNode(hasSetTextAction()).assertExists()
        composeRule.runOnIdle { assertEquals(anchor, listState.firstVisibleItemIndex) }
    }

    /**
     * **同じ窓で文字の倍率だけを上げると、1行の字数が下限を割って縦積みになる**（→ features/note_spread.md §8 判断9）。
     * 縦積みでは長い段落が1つの文字列として窓いっぱいに流れ、折り目をまたぐ。
     */
    @Test
    fun 文字の倍率を上げると見開きにせず縦積みにする() {
        assumeDeskWindow()
        setSpread(LONG_PARAGRAPH, fontScale = 1.8f)

        val center = deskCenter()
        val bounds = composeRule.onNodeWithText(LONG_PARAGRAPH).getUnclippedBoundsInRoot()
        assertTrue("縦積みになっていない: $bounds / $center", bounds.left.value < center && bounds.right.value > center)
        // 見開きのタブは選んだままなので、なぜ見開きでないかを1行で言う（→ features/note_spread.md §5「見開きにできないノート」）。
        composeRule.onNodeWithText(spreadRefusalText(SpreadRefusal.LargeText)).assertIsDisplayed()
    }

    /**
     * **見開きを離れている間の送りと、別のノートを開いたことを、戻ったときに見落とさない**（→ features/note_spread.md §5「読む位置」）。
     * ノートの画面は離れても読む位置を保存値に残し、戻ると保存値から戻す。全画面から戻る送りと、検索から別のノートを先頭で開く送りの両方。
     */
    @Test
    fun 見開きを離れている間の送りと別のノートを_戻ったときに見落とさない() {
        assumeDeskWindow()
        val listState = LazyListState()
        val position = BodyPosition(listState)
        var shown by mutableStateOf(true)
        var note by mutableStateOf(loadedNote(SPREAD_BODY, targetUri = NOTE_A))
        var model by mutableStateOf(buildNoteSectionModel(SPREAD_BODY))
        setSpreadAway({ note }, { model }, listState, position) { shown }
        composeRule.runOnIdle { position.moveTo(SAVED_SPREAD_BLOCK) }
        assertNotNull(shownBounds(paragraphText(SAVED_SPREAD_BLOCK)))
        assertNull(shownBounds(paragraphText(JUMPED_SPREAD_BLOCK)))

        // 全画面へ移り、先まで読んで戻る（戻る処理が本文の位置を書く）。
        leaveSpread { shown = it }
        composeRule.runOnIdle { position.moveTo(JUMPED_SPREAD_BLOCK) }
        composeRule.runOnIdle { shown = true }
        assertNotNull("留守の間の送りを見落とした", shownBounds(paragraphText(JUMPED_SPREAD_BLOCK)))

        // 検索へ移り、別のノートを先頭から開いて戻る。
        leaveSpread { shown = it }
        composeRule.runOnIdle {
            openNoteFromTop(position) {
                note = loadedNote(SPREAD_SIDE_BODY, targetUri = NOTE_B)
                model = buildNoteSectionModel(SPREAD_SIDE_BODY)
            }
            shown = true
        }
        assertNotNull("前のノートの読む位置を持ち込んだ", shownBounds(sideParagraph(0)))
    }

    /**
     * 長い段落の途中で離れて戻ると、**送りが無ければ同じ見開き**に戻る。**同じ段落への送りがあれば、その段落の先頭の見開き**へ戻る
     * （全画面で同じ段落から戻ったとき）。一覧の位置は同じブロックのままなので、番号で見分けるほかない。何番目の見開きかで見分ける。
     */
    @Test
    fun 長い段落の途中で離れて戻ると_送りが無ければ同じ見開き_同じ段落への送りなら先頭の見開き() {
        assumeDeskWindow()
        val listState = LazyListState()
        val position = BodyPosition(listState)
        var shown by mutableStateOf(true)
        setSpreadAway({ loadedNote(LONG_PARAGRAPH, targetUri = NOTE_A) }, { buildNoteSectionModel(LONG_PARAGRAPH) }, listState, position) { shown }
        turnSpread()
        assertEquals("2番目の見開き", spreadPosition())

        leaveSpread { shown = it }
        composeRule.runOnIdle { shown = true }
        composeRule.onAllNodesWithText(LONG_PARAGRAPH.take(4), substring = true).onFirst().assertIsDisplayed()
        assertEquals("2番目の見開き", spreadPosition())

        leaveSpread { shown = it }
        composeRule.runOnIdle { position.moveTo(0) }
        composeRule.runOnIdle { shown = true }
        assertEquals(FIRST_SPREAD, spreadPosition())
    }

    /**
     * **縦の流しで節へ飛ぶアニメーションの途中に見開きへ替わっても、遅れた送りが後の位置を上書きしない**（→ features/note_spread.md §10）。
     * 見開きを出す配線（`bodyPosition.cancelAnimation()`）を通すので、読書画面ごと組む。保存値の無い初回は、見開きが組まれたときの一覧の位置から入る。
     * 送り先は入った見開きに入らないほど遠くに置く — 打ち切った送りが遅れて届けば、入った位置もめくった位置もそこへ動く。
     */
    @Test
    fun 縦の流しの送りの途中に見開きへ替わると_遅れた送りが入った位置もめくった位置も上書きしない() {
        assumeDeskWindow()
        val body = (0 until 200).joinToString("\n\n") { paragraphText(it) }
        val model = buildNoteSectionModel(body)
        val listState = LazyListState()
        val position = BodyPosition(listState)
        var spread by mutableStateOf(false)
        lateinit var scope: CoroutineScope
        composeRule.setContent {
            scope = rememberCoroutineScope()
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Book, Modifier.testTag(DESK_TAG)) { window ->
                    ReaderTab(loadedNote(body), model, listState, window = window, bodyPosition = position, spreadSelected = spread)
                }
            }
        }
        composeRule.waitForIdle()

        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread { position.animateTo(scope, FAR_SEND) }
        composeRule.mainClock.advanceTimeBy(100)
        val beforeSwitch = composeRule.runOnUiThread { listState.firstVisibleItemIndex }
        assertTrue("送りが始まっていない（前提）: $beforeSwitch", beforeSwitch > 0)

        // 見開きが実際に組まれたフレームの位置を取る。切り替えを頼んでから組まれるまでに、一覧はまだ進みうる。
        composeRule.runOnUiThread { spread = true }
        var frames = 0
        while (composeRule.onAllNodes(SPREAD_ENTERED).fetchSemanticsNodes().isEmpty()) {
            check(++frames <= MAX_ENTRY_FRAMES) { "見開きが組まれない" }
            composeRule.mainClock.advanceTimeByFrame()
        }
        val entered = composeRule.runOnUiThread { listState.firstVisibleItemIndex }
        assertTrue("送り先が入った見開きに入りうる（前提）: $entered", entered < FAR_SEND - SPREAD_SPAN_PARAGRAPHS)

        composeRule.mainClock.advanceTimeBy(DELAYED_SEND_WAIT_MILLIS)
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals("遅れた送りが入った位置を書き替えた", entered, listState.firstVisibleItemIndex) }
        composeRule.onNodeWithText(paragraphText(entered)).assertIsDisplayed()
        composeRule.onAllNodesWithText(paragraphText(FAR_SEND)).assertCountEquals(0)

        turnSpread()
        val turned = composeRule.runOnIdle { listState.firstVisibleItemIndex }
        assertTrue("めくれていない: $entered → $turned", turned > entered)
        composeRule.mainClock.advanceTimeBy(DELAYED_SEND_WAIT_MILLIS)
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals("遅れた送りがめくった位置を上書きした", turned, listState.firstVisibleItemIndex) }
    }

    /**
     * **見開きを離れ、ふだんの画面で読み進めてから見開きへ入ると、読み進めたブロックから始まる**（→ features/note_spread.md §8 判断14）。
     * 見開きの読む位置の保存値は、見開きを組むまで消費されずに残る。読み進めたのは一覧を直接送る操作（口を通らない指のスクロールと同じ）。
     */
    @Test
    fun 見開きを離れてふだんの画面で読み進めてから見開きへ入ると_読み進めたブロックから始まる() {
        readOnInPlainThenReturn { _, _ -> }
    }

    /** 縦の流しで同じノートの見出しへの送り（口を通る）を適用した後に読み進めても、送り先ではなく読み進めたブロックから始まる。 */
    @Test
    fun ふだんの画面で送りを適用した後に読み進めても_見開きは読み進めたブロックから始まる() {
        readOnInPlainThenReturn { position, _ -> position.moveTo(LINK_SPREAD_BLOCK) }
    }

    /** 見開きの留守中に同じノートを解析し直してから読み進めても、古い保存ブロックではなく読み進めたブロックから始まる。 */
    @Test
    fun 見開きの留守中に解析し直してから読み進めても_見開きは読み進めたブロックから始まる() {
        readOnInPlainThenReturn { _, reparse -> reparse() }
    }

    /**
     * 見開きで [SAVED_SPREAD_BLOCK] を出して離れ、ふだんの画面で戻って [beforeReading] を行い、一覧を [JUMPED_SPREAD_BLOCK] まで送ってから見開きを選ぶ。
     * [beforeReading] には本文の位置の口と、同じノートの本文を解析し直す操作を渡す。
     */
    private fun readOnInPlainThenReturn(beforeReading: (BodyPosition, () -> Unit) -> Unit) {
        assumeDeskWindow()
        val listState = LazyListState()
        val position = BodyPosition(listState)
        var shown by mutableStateOf(true)
        var spread by mutableStateOf(true)
        var model by mutableStateOf(buildNoteSectionModel(SPREAD_BODY))
        setSpreadAway({ loadedNote(SPREAD_BODY, targetUri = NOTE_A) }, { model }, listState, position, spread = { spread }) { shown }
        composeRule.runOnIdle { position.moveTo(SAVED_SPREAD_BLOCK) }
        assertNotNull(shownBounds(paragraphText(SAVED_SPREAD_BLOCK)))

        // さがすへ移り、レールの「ノート」でふだんの画面へ戻る（見開きの保存値は消費されないまま残る）。
        leaveSpread { shown = it }
        composeRule.runOnIdle {
            spread = false
            shown = true
        }
        composeRule.waitForIdle()
        beforeReading(position) { model = buildNoteSectionModel("$SPREAD_BODY\n\n$REPARSED_TAIL") }
        composeRule.waitForIdle()
        // **一覧を中身の文字で探さない。** 送った後は段落0が画面外で、一覧の子に無い。ふだんの画面で送れる一覧は本文の1つだけ。
        composeRule.onNode(hasScrollToIndexAction()).performScrollToIndex(JUMPED_SPREAD_BLOCK)
        composeRule.runOnIdle { assertEquals(JUMPED_SPREAD_BLOCK, listState.firstVisibleItemIndex) }

        composeRule.runOnIdle { spread = true }
        composeRule.waitForIdle()
        assertNotNull("読み進めたブロックを含む見開きから始まらない", shownBounds(paragraphText(JUMPED_SPREAD_BLOCK)))
        assertNull("古い見開きの位置へ戻った", shownBounds(paragraphText(SAVED_SPREAD_BLOCK)))
    }

    /**
     * **同じノートで本文を解析し直すと（蒸留の保存など）、読む位置の段落の先頭の見開きへ戻る**（→ features/note_spread.md §5「読む位置」）。
     * 文字の位置は古い表示文字列のものなので持ち越さない。何番目の見開きかで見分ける。
     */
    @Test
    fun 長い段落の途中で本文を解析し直すと_その段落の先頭の見開きへ戻る() {
        assumeDeskWindow()
        val listState = LazyListState()
        val position = BodyPosition(listState)
        var model by mutableStateOf(buildNoteSectionModel(LONG_PARAGRAPH))
        setSpreadAway({ loadedNote(LONG_PARAGRAPH, targetUri = NOTE_A) }, { model }, listState, position) { true }
        turnSpread()
        assertEquals("2番目の見開き", spreadPosition())

        composeRule.runOnIdle { model = buildNoteSectionModel("$LONG_PARAGRAPH\n\n$REPARSED_TAIL") }

        assertEquals(FIRST_SPREAD, spreadPosition())
        composeRule.runOnIdle { assertEquals(0, listState.firstVisibleItemIndex) }
    }

    /**
     * **再会カードの高さを測る前の組版で、読んだ位置を記録へ送らない**（→ features/note_spread.md §5「他機能との連携」）。
     * カードを0として組んだ見開きは確定した表示より先まで入る。そこで送ると、記録の最深到達点は下がらないので取り消せない。
     * カードを畳んで低くすると、ページの番号は同じでも、組み直した中身で送り直す。
     */
    @Test
    fun 再会カードの高さを測る前の見開きでは_読んだ位置を記録へ送らない() {
        assumeDeskWindow()
        val reports = mutableListOf<Int>()
        var cardHeight by mutableStateOf(OPEN_CARD_HEIGHT)
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                Box(modifier = Modifier.requiredSize(width = 960.dp, height = 720.dp)) {
                    NoteSpread(
                        noteKey = NOTE_A,
                        sectionModel = remember { buildNoteSectionModel(SPREAD_BODY) },
                        position = remember { BodyPosition(LazyListState()) },
                        paperColor = Color.White,
                        imageLoader = null,
                        imageMeasurements = null,
                        headingAccessory = null,
                        onLink = null,
                        onReadingProgress = { block, _, _, _ -> reports += block },
                        pageWidth = 440.dp,
                        gutter = 24.dp,
                        leftPageTop = { Box(modifier = Modifier.fillMaxWidth().height(cardHeight)) },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        composeRule.waitForIdle()
        val lastShown = (0 until SPREAD_PARAGRAPHS).last { shownBounds(paragraphText(it)) != null }
        composeRule.runOnIdle {
            assertTrue("記録へ送っていない", reports.isNotEmpty())
            assertTrue("出ている最後の段落$lastShown より先を送った: $reports", reports.all { it <= lastShown })
            assertEquals(lastShown, reports.last())
        }

        composeRule.runOnIdle { cardHeight = FOLDED_CARD_HEIGHT }
        composeRule.waitForIdle()
        val lastFolded = (0 until SPREAD_PARAGRAPHS).last { shownBounds(paragraphText(it)) != null }
        composeRule.runOnIdle {
            assertTrue("畳んでも見開きに入る段落が増えていない", lastFolded > lastShown)
            assertEquals("組み直した中身で送り直していない", lastFolded, reports.last())
        }
    }

    /** 本の形の読書画面を、離れても保存値を残す形（ナビゲーションの戻り先と同じ）で組む。[shown] が false の間は画面を離れている。 */
    private fun setSpreadAway(
        note: () -> NoteUiState,
        model: () -> NoteSectionModel,
        listState: LazyListState,
        position: BodyPosition,
        spread: () -> Boolean = { true },
        shown: () -> Boolean
    ) {
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                val holder = rememberSaveableStateHolder()
                PostureBox(Posture.Book, Modifier.testTag(DESK_TAG)) { window ->
                    if (shown()) {
                        holder.SaveableStateProvider(NOTE_SCREEN) {
                            ReaderTab(note(), model(), listState, window = window, bodyPosition = position, spreadSelected = spread())
                        }
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    /** 読書画面を離れる。見開きが組みから外れて、読む位置が保存値になるまで待つ。 */
    private fun leaveSpread(setShown: (Boolean) -> Unit) {
        composeRule.runOnIdle { setShown(false) }
        composeRule.waitForIdle()
    }

    /**
     * 見出しの脇の印は枠（48dp）の高さを取る。**計測が文字の高さだけだと、印のある見出しが続くページの下で本文が切れる**
     * （ページは縦に送れず、次のページは計測した位置から始まるので、切れた行を読む手段が無い）。
     * メモが届く前と後で、最初の見開きに出た段落が1つも縮まず切れずに出ることを確かめる。
     */
    @Test
    fun 印のある見出しが続いても見開きのページの下で本文が切れない() {
        assumeDeskWindow()
        var memos by mutableStateOf(emptyList<MarginMemo>())
        setSpread(MARKED_SPREAD_BODY, memos = { memos })
        assertSpreadParagraphsWhole()

        memos = (0 until MARKED_SECTIONS).map { MarginMemo("印の節${it}のメモ", it.toLong(), markedSection(it)) }
        composeRule.waitForIdle()
        composeRule.onAllNodesWithContentDescription(headingMemoMarkDescription(1)).onFirst().assertIsDisplayed()
        assertSpreadParagraphsWhole()
    }

    /** 見開きに出た [MARKED_SPREAD_BODY] の段落が、どれも最初の段落と同じ高さで切れずに出ている。 */
    private fun assertSpreadParagraphsWhole() {
        val shown = (0 until MARKED_SECTIONS).flatMap { composeRule.onAllNodesWithText(markedParagraph(it)).fetchSemanticsNodes() }
        assertTrue("見開きに段落がほとんど出ていない: ${shown.size}", shown.size >= 6)
        val whole = shown.first().boundsInRoot.height
        val tolerance = with(composeRule.density) { 1.dp.toPx() }
        val cut = shown.filter { it.boundsInRoot.height < whole - tolerance }.map { it.boundsInRoot }
        assertTrue("ページの下で切れた段落がある: $cut（1行の高さ $whole）", cut.isEmpty())
    }

    /**
     * 本の形の窓で、見開きのタブを選んでペインを閉じた（見開きになる）読書画面。[fontScale] を渡すと、その文字の倍率で組む。[memos] を渡すと余白メモを読み込んだ状態にする。
     * [spread] は読む形、[onSetMarginPaneOpen]・[onSelectSpread] は画面が外殻へ頼む操作（✎・戻る操作）。
     */
    private fun setSpread(
        body: String,
        listState: LazyListState = LazyListState(),
        position: BodyPosition? = null,
        fontScale: Float? = null,
        memos: (() -> List<MarginMemo>)? = null,
        opened: () -> Boolean = { true },
        paneOpen: () -> Boolean = { false },
        spread: () -> Boolean = { true },
        onSetMarginPaneOpen: (Boolean) -> Unit = {},
        onSelectSpread: (Boolean) -> Unit = {},
        onReadingProgress: (Int, Float, Int, String?) -> Unit = { _, _, _, _ -> }
    ) {
        val model = buildNoteSectionModel(body)
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale ?: density.fontScale)) {
                    PostureBox(if (opened()) Posture.Book else Posture.Closed, Modifier.testTag(DESK_TAG)) { window ->
                        ReaderTab(
                            memos?.let { loadedNote(body).withMemos(*it().toTypedArray()) } ?: loadedNote(body),
                            model,
                            listState,
                            marginPaneOpen = paneOpen(),
                            window = window,
                            onReadingProgress = onReadingProgress,
                            bodyPosition = position,
                            onSetMarginPaneOpen = onSetMarginPaneOpen,
                            spreadSelected = spread(),
                            onSelectSpread = onSelectSpread
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    /** 今の見開きが何番目か（読み上げが伝える文）。 */
    private fun spreadPosition(): String = composeRule.onNode(
        SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription) and SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions)
    ).fetchSemanticsNode().config[SemanticsProperties.StateDescription]

    /** 見開きを左へ払って次の見開きへめくる。右ページの中ほどから払う。 */
    private fun turnSpread() {
        composeRule.onNodeWithTag(DESK_TAG).performTouchInput {
            swipeLeft(startX = centerX + 300.dp.toPx(), endX = centerX - 300.dp.toPx(), durationMillis = 300)
        }
        composeRule.waitForIdle()
    }

    /** 机の箱の左右の中央（折り目）。 */
    private fun deskCenter(): Float = composeRule.onNodeWithTag(DESK_TAG).getUnclippedBoundsInRoot().run { (left.value + right.value) / 2f }

    /** [text] の段落が見えていればその位置（dp）。見えていなければ null。 */
    private fun shownBounds(text: String): androidx.compose.ui.geometry.Rect? {
        val nodes = composeRule.onAllNodesWithText(text)
        val shown = (0 until nodes.fetchSemanticsNodes().size).firstOrNull { nodes[it].isDisplayed() } ?: return null
        return nodes[shown].getUnclippedBoundsInRoot().run { androidx.compose.ui.geometry.Rect(left.value, top.value, right.value, bottom.value) }
    }

    private fun paragraphText(index: Int) = "${markerAt(index)} の本文です。"

    /** 2つの色が、描画の誤差の範囲で同じか（1チャンネルあたり [PAPER_TOLERANCE]）。 */
    private fun Color.near(other: Color): Boolean =
        abs(red - other.red) <= PAPER_TOLERANCE && abs(green - other.green) <= PAPER_TOLERANCE && abs(blue - other.blue) <= PAPER_TOLERANCE

    // ── 別のノートを開く（→ features/rediscover.md §5）───────────────────────

    /**
     * **ランダム・さがす・関連などから別のノートを開くと、本文の先頭から始まる。** 本文の一覧の位置は Activity で共有され、
     * ノートを替えても戻らないので、開く経路が [openNoteFromTop] で戻す。一覧の実際の位置と、新しいノートの冒頭で確かめる。
     */
    @Test
    fun 別のノートを開くと_前のノートで読んでいた位置ではなく先頭から始まる() {
        val listState = LazyListState()
        var state by mutableStateOf(loadedNote(LONG_BODY, targetUri = NOTE_A))
        var model by mutableStateOf(buildNoteSectionModel(LONG_BODY))
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                ReaderTab(state, model, listState)
            }
        }
        composeRule.onNode(hasScrollToIndexAction() and hasAnyDescendant(hasText(markerAt(0), substring = true)))
            .performScrollToIndex(20)
        composeRule.runOnIdle { assertEquals(20, listState.firstVisibleItemIndex) }

        composeRule.runOnIdle {
            openNoteFromTop(BodyPosition(listState)) {
                state = loadedNote(LONG_SIDE_BODY, targetUri = NOTE_B)
                model = buildNoteSectionModel(LONG_SIDE_BODY)
            }
        }
        composeRule.waitForIdle()

        composeRule.runOnIdle { assertEquals(0, listState.firstVisibleItemIndex) }
        composeRule.onNode(hasText("${sideMarkerAt(0)} の本文", substring = true)).assertIsDisplayed()
    }

    // ── 並べ読み（→ features/margin_pane.md §5.9）───────────────────────────

    /**
     * ペインの「このノートの関連」から候補を右で開き、「← 余白へ戻る」で**選んだ一覧の場所へ戻る**。
     * 右で眺めている間は余白の面（入力欄）を出さない。
     */
    @Test
    fun ペインの関連から右で開き_余白へ戻ると関連の一覧へ戻る() {
        var state by mutableStateOf(
            loadedNote(SHORT_TWO_SECTIONS).withMemos()
                .copy(relatedNotesState = RelatedNotesState.Success(listOf(SIDE_NOTE, OTHER_NOTE), emptyList()))
        )
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Book) { window ->
                    ReaderTab(
                        state,
                        buildNoteSectionModel(SHORT_TWO_SECTIONS),
                        rememberLazyListState(),
                        marginPaneOpen = true,
                        window = window,
                        sideBlocks = buildNoteSectionModel(SIDE_BODY).blocks.takeIf { state.sideReading is SideReadingState.Ready },
                        onOpenSideReading = { note -> state = state.copy(sideReading = SideReadingState.Ready(note)) },
                        onCloseSideReading = { state = state.copy(sideReading = SideReadingState.Idle) }
                    )
                }
            }
        }
        composeRule.onNode(folded("このノートの関連 2件")).performScrollTo().performClick()
        composeRule.onNodeWithText(SIDE_NOTE.title).performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(SIDE_PARAGRAPH).assertIsDisplayed()
        composeRule.onNode(hasSetTextAction()).assertDoesNotExist()

        composeRule.onNodeWithText("余白へ戻る").performClick()
        composeRule.waitForIdle()

        composeRule.onNode(hasSetTextAction()).assertExists()
        composeRule.onNode(unfolded("このノートの関連 2件")).assertIsDisplayed()
    }

    /**
     * **右のノートの中のリンクを押すと、右のままそのノートへ辿る**（→ features/desk_foundation.md §4）。左の今のノートは替わらない。
     * 余白へ戻る先は、最後に辿ったリンクではなく辿り始めた入口（関連の候補）で決まり、関連の一覧まで送る。
     * **JVMでは書けない** — 右の本文に押す口が渡り、押した結果が右の面と戻り先まで届くかは、画面を組んでみないと出ない。
     */
    @Test
    fun 右のノートの中のリンクで右のまま辿り_余白へ戻ると関連の一覧へ戻る() {
        val resolvedFrom = mutableListOf<DocumentRef>()
        val opened = mutableListOf<RelatedNote>()
        var state by mutableStateOf(
            loadedNote(SHORT_TWO_SECTIONS, targetUri = NOTE_A).withMemos()
                .copy(relatedNotesState = RelatedNotesState.Success(listOf(SIDE_NOTE, OTHER_NOTE), emptyList()))
        )
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Book) { window ->
                    ReaderTab(
                        state,
                        buildNoteSectionModel(SHORT_TWO_SECTIONS),
                        rememberLazyListState(),
                        marginPaneOpen = true,
                        window = window,
                        sideBlocks = (state.sideReading as? SideReadingState.Ready)?.let { ready ->
                            buildNoteSectionModel(if (ready.note == SIDE_NOTE) SIDE_LINK_BODY else THIRD_BODY).blocks
                        },
                        onOpenSideReading = { note -> state = state.copy(sideReading = SideReadingState.Ready(note)) },
                        onCloseSideReading = { state = state.copy(sideReading = SideReadingState.Idle) },
                        onOpenNote = { opened += it },
                        onResolveSideNoteLink = { _, from ->
                            resolvedFrom += from
                            NoteLinkResolution.Open(THIRD_NOTE, heading = null)
                        }
                    )
                }
            }
        }
        composeRule.onNode(folded("このノートの関連 2件")).performScrollTo().performClick()
        composeRule.onNodeWithText(SIDE_NOTE.title).performScrollTo().performClick()
        composeRule.onNodeWithText(SIDE_LINK_TEXT).performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(THIRD_PARAGRAPH).assertIsDisplayed()
        composeRule.runOnIdle {
            assertEquals("右のノートを出発点に引いていない", listOf(SIDE_NOTE.ref), resolvedFrom)
            assertEquals("右で辿って今のノートを替えた", emptyList<RelatedNote>(), opened)
        }

        composeRule.onNodeWithText("余白へ戻る").performClick()
        composeRule.waitForIdle()

        composeRule.onNode(hasSetTextAction()).assertExists()
        composeRule.onNode(unfolded("このノートの関連 2件")).assertIsDisplayed()
    }

    /**
     * **右で読んでいる間に同じノートで画面を作り直しても、余白へ戻ると選んだ一覧へ戻る**（→ features/margin_pane.md §11）。
     * 右の本文は状態に残るので、戻る先の一覧の並びと開閉も同じだけ残らないと、戻った面で一覧が畳まれる。
     */
    @Test
    fun 右で読んでいる間に同じノートで作り直しても_余白へ戻ると関連の一覧へ戻る() {
        returnToRelatedAfterRestore(reloadBeforeRestore = false)
    }

    /**
     * 関連ノートを読み直している間（読み込み中）に作り直しても、候補は消えない。読み直しで届いた候補は
     * 並びを入れ替えず下へ足す。
     */
    @Test
    fun 関連ノートの読み直し中に作り直しても_余白へ戻ると関連の一覧と並びが残る() {
        returnToRelatedAfterRestore(reloadBeforeRestore = true)

        composeRule.runOnIdle {
            related = RelatedNotesState.Success(relatedNotes = listOf(OTHER_NOTE, SIDE_NOTE), aiNotes = listOf(THIRD_NOTE))
        }
        composeRule.waitForIdle()

        composeRule.onNode(unfolded("このノートの関連 3件")).assertIsDisplayed()
        // 送ると位置が動くので、送らずに並びの上下だけを比べる。
        val tops = listOf(SIDE_NOTE, OTHER_NOTE, THIRD_NOTE).map {
            composeRule.onNodeWithText(it.title).getUnclippedBoundsInRoot().top
        }
        assertEquals("並びが入れ替わった", tops.sorted(), tops)
    }

    /** **別のノートで作り直したら、関連の一覧を持ち越さない。** 保存値は別のノートを開いた状態で復元されることがある。 */
    @Test
    fun 別のノートで作り直すと_関連の一覧を持ち越さない() {
        val restoration = StateRestorationTester(composeRule)
        // **状態にしない。** 作り直す前に替えても、組み直しを起こさずに復元させるため。
        var current = loadedNote(SHORT_TWO_SECTIONS, targetUri = NOTE_A).withMemos()
            .copy(relatedNotesState = RelatedNotesState.Success(listOf(SIDE_NOTE, OTHER_NOTE), emptyList()))
        restoration.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Book) { window ->
                    ReaderTab(
                        current,
                        buildNoteSectionModel(SHORT_TWO_SECTIONS),
                        rememberLazyListState(),
                        marginPaneOpen = true,
                        window = window
                    )
                }
            }
        }
        composeRule.onNode(folded("このノートの関連 2件")).performScrollTo().performClick()
        composeRule.onNode(unfolded("このノートの関連 2件")).assertExists()

        current = loadedNote(SHORT_TWO_SECTIONS, targetUri = NOTE_B).withMemos()
            .copy(relatedNotesState = RelatedNotesState.Loading)
        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("このノートの関連", substring = true).assertDoesNotExist()
    }

    /** 関連ノートの状態。読み直し中の作り直しを作るために、テストの外から差し替える。 */
    private var related: RelatedNotesState by mutableStateOf(RelatedNotesState.Idle)

    /**
     * ペインで関連の一覧を開き、候補を右で読み、[reloadBeforeRestore] なら関連ノートを読み込み中にしてから、
     * 同じノートで画面を作り直す。余白へ戻ると、開いていた一覧が見える。
     * **1つのテストで1回だけ呼ぶ** — 画面を設定できるのはテストごとに1回で、2回目は例外になる。
     */
    private fun returnToRelatedAfterRestore(reloadBeforeRestore: Boolean) {
        val restoration = StateRestorationTester(composeRule)
        related = RelatedNotesState.Success(listOf(SIDE_NOTE, OTHER_NOTE), emptyList())
        var side by mutableStateOf<SideReadingState>(SideReadingState.Idle)
        restoration.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Book) { window ->
                    ReaderTab(
                        loadedNote(SHORT_TWO_SECTIONS, targetUri = NOTE_A).withMemos()
                            .copy(relatedNotesState = related, sideReading = side),
                        buildNoteSectionModel(SHORT_TWO_SECTIONS),
                        rememberLazyListState(),
                        marginPaneOpen = true,
                        window = window,
                        sideBlocks = buildNoteSectionModel(SIDE_BODY).blocks.takeIf { side is SideReadingState.Ready },
                        onOpenSideReading = { note -> side = SideReadingState.Ready(note) },
                        onCloseSideReading = { side = SideReadingState.Idle }
                    )
                }
            }
        }
        composeRule.onNode(folded("このノートの関連 2件")).performScrollTo().performClick()
        composeRule.onNodeWithText(SIDE_NOTE.title).performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(SIDE_PARAGRAPH).assertIsDisplayed()

        if (reloadBeforeRestore) composeRule.runOnIdle { related = RelatedNotesState.Loading }
        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(SIDE_PARAGRAPH).assertIsDisplayed()

        composeRule.onNodeWithText("余白へ戻る").performClick()
        composeRule.waitForIdle()

        composeRule.onNode(unfolded("このノートの関連 2件")).assertIsDisplayed()
        composeRule.onNodeWithText(OTHER_NOTE.title).assertExists()
    }

    /** 「このノートへ移る」は、**右で読んでいたブロック**を添えて開き、左の一覧をその位置に置く。 */
    @Test
    fun このノートへ移ると_右で読んでいたブロックから左で開く() {
        val listState = LazyListState()
        var opened: RelatedNote? = null
        val state = loadedNote(LONG_BODY).withMemos().copy(sideReading = SideReadingState.Ready(SIDE_NOTE))
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Book) { window ->
                    ReaderTab(
                        state,
                        buildNoteSectionModel(LONG_BODY),
                        listState,
                        marginPaneOpen = true,
                        window = window,
                        sideBlocks = buildNoteSectionModel(LONG_SIDE_BODY).blocks,
                        onOpenNote = { opened = it }
                    )
                }
            }
        }
        composeRule.onNode(hasScrollToIndexAction() and hasAnyDescendant(hasText(sideMarkerAt(0), substring = true)))
            .performScrollToIndex(SIDE_TARGET_BLOCK)
        composeRule.onNodeWithText("このノートへ移る").performClick()
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            assertEquals(SIDE_NOTE, opened)
            assertEquals(SIDE_TARGET_BLOCK, listState.firstVisibleItemIndex)
        }
    }

    // ── 窓が変わっても並べ読みを保つ（→ features/desk_foundation.md §5）─────────────────

    /**
     * **閉じた外画面へ替えても並べ読みを終えず、本の形へ戻した後に ✎ で机を開くと、同じノートを読んでいた位置で出す。**
     * 戻しただけでは机を出さない（初期状態 → features/fold_experience.md §6）。窓のせいでペインが閉じても並べ読みは終えない。
     * 右の位置は右の面ではなくノートの画面が持つので、右の面が組まれていない間も失わない（→ features/desk_foundation.md 判断3）。
     * **JVMでは書けない** — 右の面が組まれない間の位置の寿命は、画面を組み替えてみないと出ない。
     */
    @Test
    fun 閉じた外画面へ替えても並べ読みを終えず_本の形へ戻して机を開くと同じ位置で出す() {
        keepSideReadingAcrossClose(recreate = false)
    }

    /** 実機の Fold の開閉は画面を作り直すので、替えるたびに作り直しと復元を挟む形でも確かめる。 */
    @Test
    fun 作り直しを挟んで閉じて開いても_机を開くと並べ読みを同じ位置で出す() {
        keepSideReadingAcrossClose(recreate = true)
    }

    /**
     * 本の形で右のノートを [KEPT_SIDE_BLOCK] まで送り、閉じた外画面へ替えてから本の形へ戻し、✎ で机を開く。[recreate] なら替えるたびに
     * 画面の作り直しと復元を挟む。**1つのテストで1回だけ呼ぶ** — 画面を設定できるのはテストごとに1回。
     * 閉じた窓でペインを閉じるのは外殻の役目なので、ここではテストが外殻の代わりに閉じる（→ `readerChoiceAfterWindow`）。
     */
    private fun keepSideReadingAcrossClose(recreate: Boolean) {
        val restoration = StateRestorationTester(composeRule)
        var opened by mutableStateOf(true)
        var paneOpen by mutableStateOf(true)
        var closed = 0
        val state = loadedNote(SHORT_TWO_SECTIONS).withMemos().copy(sideReading = SideReadingState.Ready(SIDE_NOTE))
        restoration.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(if (opened) Posture.Book else Posture.Closed) { window ->
                    ReaderTab(
                        state,
                        buildNoteSectionModel(SHORT_TWO_SECTIONS),
                        rememberLazyListState(),
                        marginPaneOpen = paneOpen,
                        window = window,
                        sideBlocks = buildNoteSectionModel(LONG_SIDE_BODY).blocks,
                        onCloseSideReading = { closed++ },
                        onSetMarginPaneOpen = { paneOpen = it }
                    )
                }
            }
        }
        composeRule.onNode(hasScrollToIndexAction() and hasAnyDescendant(hasText(sideMarkerAt(0), substring = true)))
            .performScrollToIndex(KEPT_SIDE_BLOCK)
        composeRule.onNodeWithText(sideParagraph(KEPT_SIDE_BLOCK)).assertIsDisplayed()

        composeRule.runOnIdle {
            opened = false
            paneOpen = false
        }
        if (recreate) restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(sideParagraph(KEPT_SIDE_BLOCK)).assertDoesNotExist()
        composeRule.runOnIdle { assertEquals("閉じた外画面へ替えて並べ読みを終えた", 0, closed) }

        composeRule.runOnIdle { opened = true }
        if (recreate) restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        composeRule.onNodeWithText(sideParagraph(KEPT_SIDE_BLOCK)).assertDoesNotExist()
        composeRule.onNodeWithText("別のノートをひらく").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("メモの欄を出す").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(sideParagraph(KEPT_SIDE_BLOCK)).assertIsDisplayed()
        composeRule.onNodeWithText(sideParagraph(0)).assertDoesNotExist()
        composeRule.runOnIdle { assertEquals("開き直して並べ読みを終えた", 0, closed) }
    }

    /**
     * **✎ で机をしまうと並べ読みを終える。外殻が窓のせいでペインを閉じたときは終えない**（→ features/desk_foundation.md §5・features/margin_pane.md §5.4）。
     * 終えるのは利用者が机をしまう操作で、ペインの開閉の値の変化ではない。
     */
    @Test
    fun 机をしまう操作で並べ読みを終え_窓でペインが閉じても終えない() {
        var paneOpen by mutableStateOf(true)
        var closed = 0
        val state = loadedNote(SHORT_TWO_SECTIONS).withMemos().copy(sideReading = SideReadingState.Ready(SIDE_NOTE))
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(Posture.Book) { window ->
                    ReaderTab(
                        state,
                        buildNoteSectionModel(SHORT_TWO_SECTIONS),
                        rememberLazyListState(),
                        marginPaneOpen = paneOpen,
                        window = window,
                        sideBlocks = buildNoteSectionModel(SIDE_BODY).blocks,
                        onCloseSideReading = { closed++ },
                        onSetMarginPaneOpen = { paneOpen = it }
                    )
                }
            }
        }
        composeRule.onNodeWithText(SIDE_PARAGRAPH).assertIsDisplayed()
        composeRule.runOnIdle { assertEquals("ペインのまま終えた", 0, closed) }

        // 外殻が窓のせいでペインを閉じた（値が替わっただけ）。並べ読みは終えない。
        composeRule.runOnIdle { paneOpen = false }
        composeRule.waitForIdle()
        composeRule.runOnIdle { assertEquals("窓でペインが閉じただけで並べ読みを終えた", 0, closed) }

        composeRule.runOnIdle { paneOpen = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(SIDE_PARAGRAPH).assertIsDisplayed()

        openDeskBar()
        composeRule.onNodeWithContentDescription("メモの欄をしまう").performClick()
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            assertEquals(1, closed)
            assertFalse(paneOpen)
        }
    }

    /**
     * **隠している間に右の読み込みが終わっても、本の形へ戻して机を開くと読めた本文が出る。** 実機では読み込みが一瞬で終わり、
     * 閉じる操作と重ねられないので、ここで持つ（→ features/desk_foundation.md §10）。
     */
    @Test
    fun 隠している間に右の読み込みが終わっても_本の形へ戻して机を開くと本文が出る() {
        finishSideReadingWhileHidden(SideReadingState.Ready(SIDE_NOTE), shown = SIDE_PARAGRAPH)
    }

    @Test
    fun 隠している間に右の読み込みが失敗しても_本の形へ戻して机を開くと右だけに失敗が出る() {
        finishSideReadingWhileHidden(SideReadingState.Failed(SIDE_NOTE, "読めない"), shown = "読めない")
    }

    /**
     * 本の形で読み込み中のまま閉じた外画面へ替え、隠している間に [result] へ進めてから本の形へ戻し、✎ で机を開く。
     * 閉じた窓でペインを閉じるのは外殻の役目なので、ここではテストが外殻の代わりに閉じる。
     */
    private fun finishSideReadingWhileHidden(result: SideReadingState, shown: String) {
        var opened by mutableStateOf(true)
        var paneOpen by mutableStateOf(true)
        var side by mutableStateOf<SideReadingState>(SideReadingState.Loading(SIDE_NOTE))
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                PostureBox(if (opened) Posture.Book else Posture.Closed) { window ->
                    ReaderTab(
                        loadedNote(SHORT_TWO_SECTIONS).withMemos().copy(sideReading = side),
                        buildNoteSectionModel(SHORT_TWO_SECTIONS),
                        rememberLazyListState(),
                        marginPaneOpen = paneOpen,
                        window = window,
                        sideBlocks = buildNoteSectionModel(SIDE_BODY).blocks.takeIf { side is SideReadingState.Ready },
                        onSetMarginPaneOpen = { paneOpen = it }
                    )
                }
            }
        }
        composeRule.runOnIdle {
            opened = false
            paneOpen = false
        }
        composeRule.waitForIdle()
        composeRule.runOnIdle { side = result }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(shown, substring = true).assertDoesNotExist()

        composeRule.runOnIdle { opened = true }
        composeRule.waitForIdle()
        composeRule.onNodeWithText(shown, substring = true).assertDoesNotExist()
        composeRule.onNodeWithContentDescription("メモの欄を出す").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText(shown, substring = true).assertIsDisplayed()
    }

    /**
     * 縦積みの窓で、**閉じたシートから始める**読書画面。入口がシートを出す依頼をすると、本番と同じく状態を開いた側へ替える。
     * 高さは印が本文に見える程度に取る（シートが出る前の本文で押すため）。
     */
    private fun setReaderWithSheet(
        initial: NoteUiState,
        body: String,
        listState: LazyListState? = null,
        memoFocusIntent: Boolean = false
    ) {
        var state by mutableStateOf(initial)
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                Box(modifier = Modifier.requiredSize(width = 400.dp, height = 900.dp)) {
                    ReaderTab(
                        state,
                        buildNoteSectionModel(body),
                        listState ?: rememberLazyListState(),
                        onOpenMarginMemo = { state = state.copy(isMarginMemoSheetVisible = true) },
                        onDismissMarginMemo = { state = state.copy(isMarginMemoSheetVisible = false) },
                        initialMemoFocusIntent = memoFocusIntent
                    )
                }
            }
        }
    }

    private fun NoteUiState.withMemos(vararg memos: MarginMemo) =
        copy(marginMemoState = MarginMemoState.Ready(memos = memos.toList()))

    private fun NoteUiState.withSummaries(summaries: List<SectionSummary>) = copy(sectionChat = SectionChatState(summaries))

    /** 面を出さずに頼み、状態確認の結果を待っている要約。 */
    private fun quietRequest(section: SectionRef, requestId: Long) = SectionSummary(
        section,
        requestId = requestId,
        sectionTitle = section.title.orEmpty(),
        sectionContext = "",
        isSummaryLoading = true,
        noticePending = true
    )

    /** [requestId] の要求に、端末AIが使えない理由が届いた（Controller の書き方と同じく、番号の一致する要約にだけ書く）。 */
    private fun NoteUiState.withNoticeArrived(requestId: Long) = copy(
        sectionChat = SectionChatState(
            sectionChat.summaries.map {
                if (it.requestId == requestId) it.copy(isSummaryLoading = false, summaryProblem = NOTICE) else it
            }
        )
    )

    private fun NoteUiState.acknowledging(requestId: Long) = copy(
        sectionChat = SectionChatState(
            sectionChat.summaries.map { if (it.requestId == requestId) it.copy(noticePending = false) else it }
        )
    )

    /**
     * 箱で模す窓の姿勢（→ docs/dev/system/fold_experience.md §6 の姿勢の割り当て）。
     * **折り目はテストが決める。** 実窓の折り目を読むと、同じテストが端末の持ち方で机を組んだり組まなかったりして、
     * 前提が崩れたのか製品が壊れたのかを区別できない（→ docs/dev/system/instrumentation_testing.md 判断12）。
     */
    private enum class Posture {
        /** 開いた内側の画面の本の形。縦の折り目で主と補助に分ける。**机を保証する条件。** */
        Book,

        /** 開いた内側の画面を横に持った卓上の形。横の折り目では縦に積み、補助の面は出さない。 */
        Tabletop,

        /** 閉じた外画面。折り目が無く、ペインを出さない幅。 */
        Closed
    }

    /** 読書画面へ渡す窓の情報。本番では外殻が窓から読む2つを、テストが代わりに決める。 */
    private data class TestWindow(val foldInfo: ReaderFoldInfo, val expandedWidth: Boolean)

    /**
     * [posture] の窓を模した箱。開いた形は内側の画面を模した 960×720dp、閉じた形は 400×720dp。
     *
     * 縦の折り目は箱の中央に置く。折り目は窓の座標で渡すので、箱を置いて左端を測るまでは
     * 窓の情報が届く前として渡す（画面を作り直した直後と同じ）。箱の幅が替わったら、測り直すまで前の値を使わない。
     * [modifier] は大きさの後に付ける（目印の境界を箱の実寸にする）。
     * [anchorStart] なら、窓より大きい箱も中央へ寄せず窓の左上に置く。外殻（[AppScaffold]）を本番と同じく窓の左端から組むときに使う。
     */
    @Composable
    private fun PostureBox(
        posture: Posture,
        modifier: Modifier = Modifier,
        anchorStart: Boolean = false,
        content: @Composable (TestWindow) -> Unit
    ) {
        val width = if (posture == Posture.Closed) 400.dp else 960.dp
        val density = LocalDensity.current
        var placed by remember { mutableStateOf<Pair<Dp, Float>?>(null) }
        val startDp = placed?.takeIf { it.first == width }?.second
        Box(
            modifier = Modifier
                .then(if (anchorStart) Modifier.wrapContentSize(Alignment.TopStart, unbounded = true) else Modifier)
                .requiredSize(width = width, height = 720.dp)
                .then(modifier)
                .onGloballyPositioned { placed = width to with(density) { it.positionInWindow().x.toDp().value } }
        ) {
            content(posture.window(startDp, width))
        }
    }

    private fun Posture.window(boxStartDp: Float?, boxWidth: Dp): TestWindow = when (this) {
        Posture.Book -> TestWindow(
            foldInfo = boxStartDp?.let { start ->
                val center = start + boxWidth.value / 2f
                ReaderFoldInfo(isKnown = true, fold = ReaderFold(isVertical = true, startDp = center, endDp = center))
            } ?: ReaderFoldInfo(isKnown = false, fold = null),
            expandedWidth = true
        )
        // 横の折り目は位置を使わないので、測るのを待たない。
        Posture.Tabletop -> TestWindow(
            foldInfo = ReaderFoldInfo(isKnown = true, fold = ReaderFold(isVertical = false, startDp = 0f, endDp = 0f)),
            expandedWidth = true
        )
        Posture.Closed -> CLOSED_WINDOW
    }

    @Composable
    private fun ReaderTab(
        state: NoteUiState,
        model: NoteSectionModel?,
        listState: LazyListState,
        loader: NoteImageLoader? = null,
        measurements: NoteImageMeasurements? = null,
        onReadingProgress: (Int, Float, Int, String?) -> Unit = { _, _, _, _ -> },
        onOpenMarginMemo: () -> Unit = {},
        onDismissMarginMemo: () -> Unit = {},
        onRequestAllSectionSummaries: (SectionRef, Boolean) -> Unit = { _, _ -> },
        onSummaryFaceSectionChange: (SectionRef?) -> Unit = {},
        onRandomNote: () -> Unit = {},
        onAcknowledgeSectionSummaryNotice: (Long) -> Unit = {},
        marginPaneOpen: Boolean = false,
        // 既定は閉じた外画面。机を組むテストは PostureBox で姿勢を決めて渡す。
        window: TestWindow = CLOSED_WINDOW,
        onMarginPaneVisibleChange: (Boolean) -> Unit = {},
        sideBlocks: List<MarkdownBlock>? = null,
        onOpenSideReading: (RelatedNote) -> Unit = {},
        onCloseSideReading: () -> Unit = {},
        onShowSideFace: (SideFace) -> Unit = {},
        onBesideShownChange: (RelatedNote?) -> Unit = {},
        onResolveBesideNote: (BesideNote) -> NoteLinkResolution = { NoteLinkResolution.NotReady },
        onOpenNote: (RelatedNote) -> Unit = {},
        onResolveSideNoteLink: (NoteLink, DocumentRef) -> NoteLinkResolution = { _, _ -> NoteLinkResolution.NotReady },
        bodyPosition: BodyPosition? = null,
        // ペインの開閉と読む形は外殻（ViewModel）が持つ。ここでは呼び出したテストが持ち、窓が替わったときの外殻の戻しもテストが行う。
        onSetMarginPaneOpen: (Boolean) -> Unit = {},
        spreadSelected: Boolean = false,
        onSelectSpread: (Boolean) -> Unit = {},
        // 外殻と組むテストだけが渡す（→ setShellWithBand）。
        onDeskBarShownChange: (Boolean) -> Unit = {},
        memoDraft: MarginMemoDraft = MarginMemoDraft(),
        // 知らせは既定で Toast（Compose の木の外）。知らせを見るテストだけが受け取って数える。
        onNotice: (String) -> Unit = {},
        // 書いているつもりが前の操作から残っている状態で始めるテストだけが渡す。
        initialMemoFocusIntent: Boolean = false,
        contentsPlace: FolderContentsPlace = FolderContentsPlace.Closed,
        onContentsPlaceChange: (FolderContentsPlace) -> Unit = {},
        onFindContents: (DocumentRef) -> FolderContents? = { null },
        onResolveNoteLink: (NoteLink) -> NoteLinkResolution = { NoteLinkResolution.NotReady }
    ) {
        var memoFocusIntent by rememberSaveable { mutableStateOf(initialMemoFocusIntent) }
        NoteReaderTab(
            uiState = state,
            sectionModel = model,
            imageLoader = loader,
            imageMeasurements = measurements,
            noteListState = listState,
            bodyPosition = bodyPosition ?: remember(listState) { BodyPosition(listState) },
            onSelectVault = {},
            onRandomNote = onRandomNote,
            onRequestSectionSummary = {},
            onRequestAllSectionSummaries = onRequestAllSectionSummaries,
            onStopAllSectionSummaries = {},
            onSummaryFaceSectionChange = onSummaryFaceSectionChange,
            onAcknowledgeSectionSummaryNotice = onAcknowledgeSectionSummaryNotice,
            onRetrySectionSummary = {},
            onCancelSectionSummary = {},
            onOpenBooklet = {},
            onEnterFullscreen = {},
            onOpenMarginMemo = onOpenMarginMemo,
            onLoadMarginMemoForPane = {},
            // 読書の流れだけを見るテストは、どの端末でも縦に積む並べ方に固定する（既定）。
            marginPaneOpen = marginPaneOpen,
            onSetMarginPaneOpen = onSetMarginPaneOpen,
            expandedWidth = window.expandedWidth,
            foldInfo = window.foldInfo,
            spreadSelected = spreadSelected,
            onSelectSpread = onSelectSpread,
            onMarginPaneVisibleChange = onMarginPaneVisibleChange,
            onDeskBarShownChange = onDeskBarShownChange,
            memoDraft = memoDraft,
            onEditMarginMemo = { _, _, _ -> },
            onQuoteMarginMemo = { _, _, _ -> },
            onSubmitMarginMemo = {},
            onDeleteMarginMemo = {},
            onDismissMarginMemo = onDismissMarginMemo,
            memoFocusIntent = memoFocusIntent,
            onMemoFocusIntentChange = { memoFocusIntent = it },
            onReadingProgress = onReadingProgress,
            onDismissReadingTrace = {},
            sideReadingBlocks = sideBlocks,
            onOpenSideReading = onOpenSideReading,
            onCloseSideReading = onCloseSideReading,
            onShowSideFace = onShowSideFace,
            onBesideShownChange = onBesideShownChange,
            onResolveBesideNote = onResolveBesideNote,
            onOpenNote = onOpenNote,
            onResolveNoteLink = onResolveNoteLink,
            onResolveSideNoteLink = onResolveSideNoteLink,
            onNotice = onNotice,
            contentsPlace = contentsPlace,
            onContentsPlaceChange = onContentsPlaceChange,
            onFindContents = onFindContents
        )
    }

    private fun loadedNote(content: String, targetUri: String = "") = NoteUiState(
        vaultSelected = true,
        noteState = NoteState.Success(title = TITLE, content = content, targetUri = targetUri)
    )

    private companion object {
        val HERE_PAGE = RelatedNote("今の紙", DocumentRef(NOTE_A), isWikilinked = false)
        val NEXT_PAGE = RelatedNote("次の紙", DocumentRef(NOTE_B), isWikilinked = false)

        /** 子フォルダの無い、紙2枚のまとまり。 */
        val TWO_PAGES = FolderContents(
            folder = "F", title = "まとまり", contentsNote = null,
            tabs = listOf(FolderTab("", "", "", listOf(HERE_PAGE, NEXT_PAGE).map { FolderPage(null, it.title, it) }))
        )

        const val TITLE = "テスト用ノート"
        const val NOTE_A = "content://vault/a.md"
        const val NOTE_B = "content://vault/b.md"
        const val FIRST_PARAGRAPH = "最初の段落"
        const val NOTICE_MESSAGE = "この端末では、この部分の要約を使えません"
        const val DESK_TAG = "机の画面"
        val CLOSED_WINDOW = TestWindow(ReaderFoldInfo(isKnown = true, fold = null), expandedWidth = false)
        /** 帯の継ぎ目で許す色の差（1チャンネルあたり）。8dp 離れた2点のグラデーションの差と、描画の誤差を含む。 */
        const val SEAM_TOLERANCE = 12f / 255f
        /** 紙の色とみなす差（1チャンネルあたり）。紙は1色で塗るので、文字や背景とはこれより大きく離れる。 */
        const val PAPER_TOLERANCE = 6f / 255f
        val NOTICE = SectionChatProblem.AiStatus(
            AiStatusNotice(message = NOTICE_MESSAGE, action = AiNoticeAction.None, canTryAgainLater = false)
        )
        val FIRST = SectionRef("第一")
        val SECOND = SectionRef("第二")

        val BODY = """
            # 見出し

            $FIRST_PARAGRAPH です。
        """.trimIndent()

        const val TARGET_BLOCK = 12

        /** 長い4節の後に短い「付記」。付記の見出しは上端まで送れない。 */
        val LONG_WITH_SHORT_TAIL = buildString {
            listOf("第一", "第二", "第三", "第四").forEach { section ->
                append("## $section\n\n")
                (1..8).forEach { append("${section}の段落$it。読みながら思ったことを、本文の横に短く残す。\n\n") }
            }
            append("## 付記\n\n短い付記。\n")
        }

        const val SHORT_PARAGRAPH = "短い段落。"
        const val FIRST_SPREAD = "1番目の見開き"

        /** 本文領域に収まる短い2節。どちらの見出しも上端まで送れない。 */
        val SHORT_TWO_SECTIONS = """
            # 節A

            $SHORT_PARAGRAPH

            # 節B

            $SHORT_PARAGRAPH
        """.trimIndent()

        /** 画像を1枚挟んだ本文。画像の後ろにも十分なブロックを置く。 */
        const val IMAGE_BLOCK_INDEX = 2
        val IMAGE_BODY = buildString {
            appendLine("段落0 の本文です。")
            appendLine()
            appendLine("段落1 の本文です。")
            appendLine()
            appendLine("![](assets/photo.png)")
            (3 until 30).forEach {
                appendLine()
                appendLine("${markerAt(it)} の本文です。")
            }
        }

        /** 続きから読むの送り先と、その手前で飛び越す画像の位置。 */
        const val RESUME_TARGET = 88
        const val RESUME_IMAGE_INDEX = 20

        /** 100ブロック。第[RESUME_IMAGE_INDEX]ブロックだけが画像で、最初の画面には入らない。 */
        val RESUME_IMAGE_BODY = (0 until 100).joinToString("\n\n") { index ->
            if (index == RESUME_IMAGE_INDEX) "![](assets/tall.png)" else "${markerAt(index)} の本文です。"
        }

        /** 段落だけを並べた長文。ブロック番号を本文へ入れて可視位置を特定できるようにする。 */
        val LONG_BODY = (0 until 40).joinToString("\n\n") { "${markerAt(it)} の本文です。" }

        /** 打ち切った送りが遅れて届くなら届いているだけの時間。 */
        const val DELAYED_SEND_WAIT_MILLIS = 1_000L

        /** 見開きが組まれた（組んでいる間の表示か、めくるページャが出た）ことの目印。 */
        val SPREAD_ENTERED = hasText("組んでいます") or SemanticsMatcher.keyIsDefined(SemanticsProperties.HorizontalScrollAxisRange)

        /** 切り替えを頼んでから見開きが組まれるまでに待つフレームの上限。 */
        const val MAX_ENTRY_FRAMES = 60

        /** 縦の流しで送る先。入った見開きに入らないほど遠い。 */
        const val FAR_SEND = 190

        /** 見開き1つに入る段落の数より多い数。 */
        const val SPREAD_SPAN_PARAGRAPHS = 40

        fun markerAt(index: Int) = "段落$index"

        /** 並べ読みで右に開く関連ノート。 */
        val SIDE_NOTE = RelatedNote(title = "右のノート", ref = DocumentRef("content://vault/side.md"), isWikilinked = false)
        val OTHER_NOTE = RelatedNote(title = "もう1つの関連", ref = DocumentRef("content://vault/other.md"), isWikilinked = true)
        val THIRD_NOTE = RelatedNote(title = "後から届いた関連", ref = DocumentRef("content://vault/third.md"), isWikilinked = false)
        const val SIDE_PARAGRAPH = "右で眺める本文。"
        val SIDE_BODY = "# 右の見出し\n\n$SIDE_PARAGRAPH"
        const val SIDE_LINK_TEXT = "辿った先"
        val SIDE_LINK_BODY = "# 右の見出し\n\n$SIDE_PARAGRAPH\n\n[[$SIDE_LINK_TEXT]]"
        const val THIRD_PARAGRAPH = "右で辿った先の本文。"
        val THIRD_BODY = "# 辿った先の見出し\n\n$THIRD_PARAGRAPH"

        /** 右で送る先。左の [LONG_BODY] にも十分な後続がある位置。 */
        const val SIDE_TARGET_BLOCK = 12
        val LONG_SIDE_BODY = (0 until 40).joinToString("\n\n") { "${sideMarkerAt(it)} の本文です。" }

        fun sideMarkerAt(index: Int) = "$SIDE_MARKER$index"

        /** 右の長い本文の段落に共通する頭。右のリストを見分けるのに使う。 */
        const val SIDE_MARKER = "右の段落"

        /** [LONG_SIDE_BODY] の段落の文全体。番号の前方一致（「右の段落3」と「右の段落30」）で取り違えない。 */
        fun sideParagraph(index: Int) = "${sideMarkerAt(index)} の本文です。"

        /** 見開きで読む、短い段落だけの本文。最初の見開きには40段落ほどが入る。 */
        const val SPREAD_PARAGRAPHS = 120

        /** 前回のメモがある再会カード。 */
        val MEMO_CARD = ReadingTraceCard(
            visitCount = 2,
            lastVisitAtMillis = 0L,
            lastSectionTitle = "節A",
            lastProgressPercent = 50,
            aiSummary = null,
            aiSummaryKind = null,
            hasMemos = true,
            resumeBlockIndex = null
        )
        val SPREAD_BODY = (0 until SPREAD_PARAGRAPHS).joinToString("\n\n") { "${markerAt(it)} の本文です。" }

        /** 見出しと1行の段落を交互に並べた本文の節の数。最初の見開きは見出しで埋まる。 */
        const val MARKED_SECTIONS = 40

        fun markedSection(index: Int) = "印の節$index"

        fun markedParagraph(index: Int) = "印の節${index}の本文です。"

        val MARKED_SPREAD_BODY = (0 until MARKED_SECTIONS).joinToString("\n\n") { "## ${markedSection(it)}\n\n${markedParagraph(it)}" }

        /** 見開きを離れる前に読んでいる段落。[JUMPED_SPREAD_BLOCK] とは別の見開きに入る。 */
        const val SAVED_SPREAD_BLOCK = 40

        /** 見開きで読む、もう1つのノート。番号の前方一致を避けるため、目印は [sideParagraph] の文全体で探す。 */
        val SPREAD_SIDE_BODY = (0 until SPREAD_PARAGRAPHS).joinToString("\n\n") { sideParagraph(it) }

        /** 左ページの上に置く再会カードの高さ。開いたときと畳んだとき。 */
        val OPEN_CARD_HEIGHT = 240.dp
        val FOLDED_CARD_HEIGHT = 40.dp

        /** 解析し直した本文の末尾に足す段落。 */
        const val REPARSED_TAIL = "解析し直した後に足した段落。"

        /** 保存値を残す読書画面の鍵。 */
        const val NOTE_SCREEN = "note"

        /** 見開きで送る先。最初の見開きに入らないところ。 */
        const val JUMPED_SPREAD_BLOCK = 100

        /** ふだんの画面でリンクの送りを適用する先。保存した見開きとも、読み進める先とも別の見開きにある。 */
        const val LINK_SPREAD_BLOCK = 10

        /** いくつもの見開きにまたがる1つの段落（巨大なブロックの上限より短い）。 */
        val LONG_PARAGRAPH = "長い段落の文が続いていく。".repeat(300)

        /** 閉じて開いても保つ右の位置。開いた形の右の面に先頭の段落が入らないところ。 */
        const val KEPT_SIDE_BLOCK = 30

        /** 再会カードの名前の行の、名前より後ろ。名前は入口で違いうるので、行はこちらで探す。 */
        const val BESIDE_LINE = "と並べて読んでいました"

        /** 余白の面を長くするメモの数と、開く前に見ておくメモ（先頭でも関連の一覧でもない位置）。 */
        const val BESIDE_MEMOS = 12
        const val BESIDE_KEPT_MEMO = 6
        const val BESIDE_QUOTE = "引いておいた一節"

        /** 空でない書きかけ。引用・言葉・今の本文の節（節A）と違う書き込み先を持つ。 */
        val BESIDE_DRAFT = MarginMemoDraft(
            text = "書きかけの言葉",
            target = SectionRef("節B"),
            quote = DraftQuote(MemoPassage.Quoted(BESIDE_QUOTE, QuoteContext("", ""), truncated = false))
        )

        /** 前回の訪問で [SIDE_NOTE] を並べた再会カード。 */
        val BESIDE_CARD = ReadingTraceCard(
            visitCount = 2,
            lastVisitAtMillis = 0L,
            lastSectionTitle = null,
            lastProgressPercent = 100,
            lastBeside = BesideNote("side.md", "右のノート")
        )

        /** 片側を1画面に広げて戻す本文の段落の数と、その左右の目印。 */
        const val WRAPPING_COUNT = 32
        const val MAIN_WRAP = "左"
        const val SIDE_WRAP = "右"

        /** 本文を1画面にしている間に飛ぶ先。広げる前の位置から遠いところ。 */
        const val JUMPED_BLOCK = 5

        /** 2面と1画面で折り返しが大きく変わる長い段落。番号の前方一致（「段落3」と「段落30」）で取り違えないよう、文全体で探す。 */
        fun wrappingParagraph(side: String, index: Int) =
            "${side}で折り返す段落$index。" + "読み返すたびに引っかかるところが変わるので、同じ段落でも前とは違う問いが立つ。".repeat(3)

        /** 長い段落の前に置く、1行で収まる短い段落の数。窓の高さを短い段落だけで埋められる数にする。 */
        const val SHORT_HEAD_COUNT = 24

        /** 1行で収まる短い段落。一覧の目印（「…で折り返す段落」）を含めて、飛んだ先でも一覧を探せるようにする。 */
        fun shortWrappingParagraph(side: String, index: Int) = "${side}で折り返す段落の前置き$index。"

        fun wrappingBody(side: String, shortHead: Int = 0) =
            ((0 until shortHead).map { shortWrappingParagraph(side, it) } + (0 until WRAPPING_COUNT).map { wrappingParagraph(side, it) })
                .joinToString("\n\n")
    }
}
