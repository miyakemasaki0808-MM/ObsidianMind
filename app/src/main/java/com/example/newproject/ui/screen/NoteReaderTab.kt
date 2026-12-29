package com.example.newproject.ui.screen

import com.example.newproject.ui.component.retreatsBottomBar
import com.example.newproject.ui.component.shrinkClickable
import com.example.newproject.ui.component.rememberReadingHold
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberStandardBottomSheetState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.snapshotFlow
import com.example.newproject.ui.component.HeaderActions
import com.example.newproject.ui.component.LocalBottomBarCover
import com.example.newproject.ui.component.SCREEN_BOTTOM_PADDING
import com.example.newproject.ui.component.accentButtonColors
import com.example.newproject.ui.component.fadeBehindBottomBar
import com.example.newproject.ui.component.readerEndInsets
import com.example.newproject.ui.component.filledButtonColors
import com.example.newproject.ui.component.steadyInsets
import com.example.newproject.ui.component.tintButtonColors
import com.example.newproject.ui.theme.PanelChip
import com.example.newproject.ui.theme.OnSurface
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.geometry.Rect
import androidx.compose.foundation.layout.Spacer
import com.example.newproject.ui.theme.Panel
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import com.example.newproject.ui.theme.AccentText
import com.example.newproject.ui.theme.notePaperColor
import com.example.newproject.ui.component.SELECT_VAULT_LABEL
import com.example.newproject.ui.component.DRAW_NOTE_LABEL
import com.example.newproject.ui.component.emptyPlaceText
import com.example.newproject.ui.component.EmptyPlacePanel
import com.example.newproject.ui.component.GradientHeader
import com.example.newproject.ui.component.bleedScreenPadding
import com.example.newproject.ui.component.screenContentPadding
import com.example.newproject.ui.component.screenHorizontalPadding
import com.example.newproject.ui.component.ICON_PILL_TOUCH_SIZE
import com.example.newproject.ui.component.IconPill
import com.example.newproject.ui.component.NoteContentPanel
import com.example.newproject.ui.markdown.QuoteOffers
import com.example.newproject.ui.markdown.placeBlockAtTop
import com.example.newproject.ui.markdown.rememberEndSpace
import com.example.newproject.ui.markdown.QuoteSelection
import com.example.newproject.ui.markdown.HeadingAccessoryHeight
import com.example.newproject.ui.markdown.HeadingAccessoryWidth
import com.example.newproject.ui.markdown.NoteImageLoader
import com.example.newproject.ui.markdown.NoteImageMeasurements
import com.example.newproject.ui.markdown.SkippedImageMeasurement
import com.example.newproject.ui.component.ReadingProgressReporter
import com.example.newproject.ui.component.ReadingTraceCardPanel
import com.example.newproject.domain.isQuotable
import com.example.newproject.domain.isBatchRunning
import com.example.newproject.domain.isQueued
import com.example.newproject.domain.sectionBatchEntryCount
import com.example.newproject.domain.sectionBatchEntryDescription
import com.example.newproject.domain.sectionBatchNote
import com.example.newproject.domain.sectionBatchStatus
import com.example.newproject.domain.showsResultOnPress
import com.example.newproject.domain.summaryOf
import android.widget.Toast
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.sizeIn
import androidx.activity.compose.BackHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.newproject.ui.component.AppButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newproject.model.BesideNote
import com.example.newproject.model.state.face
import com.example.newproject.model.state.SideFace
import com.example.newproject.model.state.NoteState
import com.example.newproject.model.NoteUiState
import com.example.newproject.model.MarginMemo
import com.example.newproject.model.RelatedNote
import com.example.newproject.model.MemoPassage
import com.example.newproject.model.SectionRef
import com.example.newproject.model.state.MarginMemoDraft
import com.example.newproject.model.state.MarginMemoState
import com.example.newproject.model.state.BacklinkRow
import com.example.newproject.model.state.SideReadingState
import com.example.newproject.model.state.note
import com.example.newproject.domain.NoteLink
import com.example.newproject.model.DocumentRef
import com.example.newproject.domain.NoteLinkResolution
import com.example.newproject.domain.FolderContents
import com.example.newproject.domain.markdown.MarkdownBlock
import com.example.newproject.domain.markdown.NoteSectionModel
import com.example.newproject.domain.reunionSlot
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import com.example.newproject.ui.theme.ReadingGround
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.newproject.ui.icon.AppIcons
import com.example.newproject.domain.SectionBatchStatus

// ---------------------------------------------------------------------------
// タブ1: ノート（本文リーダー）
//
// 全画面読書は FullscreenNoteScreen.kt、タブと全画面で共用する部品は
// NoteComponents.kt にある。
// ---------------------------------------------------------------------------

@Composable
internal fun NoteReaderTab(
    uiState: NoteUiState,
    /**
     * 本文のパース結果。Main の外で1回だけ作られ全画面表示と共有する（→ NoteSectionController）。
     * 解析中は null で、その間は本文を描かない（描くと描画側がMainで解析し直してしまう）。
     */
    sectionModel: NoteSectionModel?,
    imageLoader: NoteImageLoader?,
    /** 画像の寸法を通常表示と全画面で共有する（→ NoteImageMeasurements）。 */
    imageMeasurements: NoteImageMeasurements?,
    onSelectVault: () -> Unit,
    onRandomNote: () -> Unit,
    /** 10枚を引いて冊子ルートへ入る。**ここでは記録もAIも始まらない**（→ booklet_mode 判断3）。 */
    onOpenBooklet: () -> Unit,
    /** その節の部分要約を頼む（→ features/margin_pane.md §5.8）。持っていれば作り直さない。面の「この節を要約」が呼ぶ。 */
    onRequestSectionSummary: (SectionRef) -> Unit,
    /** 全節の要約を頼む（→ features/section_ai_chat.md §5）。見出しの要約ボタンが呼ぶ。`quietly` は面を出さずに頼んだか（→ [opensFaceForNotice]）。 */
    onRequestAllSectionSummaries: (section: SectionRef, quietly: Boolean) -> Unit,
    onStopAllSectionSummaries: () -> Unit,
    /** 面の節が替わった。全節の間は、その節を次に作る。 */
    onSummaryFaceSectionChange: (SectionRef?) -> Unit,
    /** 面を出さずに頼んだ要約の、端末AIが使えない理由を見せた。要求の番号で伝える。 */
    onAcknowledgeSectionSummaryNotice: (requestId: Long) -> Unit,
    onRetrySectionSummary: (SectionRef) -> Unit,
    onCancelSectionSummary: (SectionRef) -> Unit,
    noteListState: LazyListState,
    /** 本文の位置を書く口。Activity で [noteListState] と一緒に1つだけ作って渡す（→ [BodyPosition]）。 */
    bodyPosition: BodyPosition = rememberBodyPosition(noteListState),
    onEnterFullscreen: () -> Unit,
    /** シートを出す。読み込み済みなら読み直さない（ペインの書きかけをシートへ移すときにも使う）。 */
    onOpenMarginMemo: () -> Unit,
    /** 余白ペインが出ている間、このノートのメモを持たせる。読み込み済みなら何もしない。 */
    onLoadMarginMemoForPane: () -> Unit,
    /**
     * 余白ペインの開閉。**端末に保存しない** — 開くのは ✎ と別のノートへのリンクだけで、出せない窓へ移ったら外殻が閉じる
     * （→ features/margin_pane.md §5.4）。外殻が閉じても並べ読みは終えない。
     */
    marginPaneOpen: Boolean,
    onSetMarginPaneOpen: (Boolean) -> Unit,
    /** 窓の横幅が Expanded か。折り目の無い広い窓でペインを出すかを決める。 */
    expandedWidth: Boolean,
    /**
     * 窓に報告された折り目（→ [rememberReaderFold]）。**ここで読まずに外から受け取る** — 机の画面のテストは、
     * 端末の持ち方によらず自分で決めた折り目で机を組む（→ system/instrumentation_testing.md 判断12）。
     */
    foldInfo: ReaderFoldInfo,
    /**
     * 外殻が観測した窓の値（→ [readerWindowFor]）。**ペインを出せるかはこの値で決め、この画面で測り直した可否を使わない** —
     * 閉じる判定と同じ値を読まないと、片方だけが出せると決めて机が残る（→ features/margin_pane.md §5.4）。
     * 外殻の無い組み立て（画面だけのテスト）と、値が揃う前は、この画面の本文領域で決める。
     */
    readerWindow: ReaderWindow? = null,
    /** 読む形が見開きか（レールの見開きのタブ → features/note_spread.md §5「見開きのタブ」）。選んでいなければ見開きにしない。 */
    spreadSelected: Boolean = false,
    /** 読む形を替える。見開きの戻る操作でノートのタブへ戻すのに使う。 */
    onSelectSpread: (Boolean) -> Unit = {},
    /** 机の形（余白ペイン・本文の見開き）が出ているかを外殻へ知らせる。出ている間、外殻はタブのレールを畳む（→ `showsRail`）。 */
    onMarginPaneVisibleChange: (Boolean) -> Unit,
    /** 机の形の帯が出ているかを外殻へ知らせる。出ている間、外殻はレールを重ねて出す（→ `overlaysRail`）。 */
    onDeskBarShownChange: (Boolean) -> Unit = {},
    /** 重ねて出したレールでタブが押されるたびに進む番号。進んだら帯をしまう。 */
    deskBarHideRequest: Long = 0L,
    /** このノートの余白メモの書きかけ。**ViewModel 側の Compose の状態**を直接渡す（→ features/margin_pane.md §6.1）。 */
    memoDraft: MarginMemoDraft,
    /** 書きかけを変える。今の本文の節を添える（書き始めた瞬間だけ書き込み先になる）。 */
    onEditMarginMemo: (text: String, bodySection: SectionRef?, seenAtStart: MemoPassage.Seen?) -> Unit,
    /** 本文の選択メニューの「引用して書く」。[model] は選んだ本文の解析結果（→ features/margin_quote.md §5.2）。 */
    onQuoteMarginMemo: (selection: QuoteSelection, bodySection: SectionRef?, model: NoteSectionModel) -> Unit,
    /** 並べ読みの間の右の面の出し分け（書きかけ｜資料 → features/margin_quote.md §5.6）。 */
    onShowSideFace: (SideFace) -> Unit = {},
    /** 右に資料として見えている並べ読みのノート。見えなくなれば null（→ features/desk_memory.md §5）。 */
    onBesideShownChange: (RelatedNote?) -> Unit = {},
    /** 再会カードの相手の名前を押したときの引き当て（→ features/desk_memory.md §5）。保存した相対パスの完全一致で引く。 */
    onResolveBesideNote: (BesideNote) -> NoteLinkResolution = { NoteLinkResolution.NotReady },
    /** 書きかけに付けた引用の欄の操作（✕・付ける場で候補を選ぶ）。 */
    quoteActions: DraftQuoteActions = DraftQuoteActions.None,
    /** 置くボタン。新しく置くか、未確定の送信を確かめるかは書きかけで決まる。 */
    onSubmitMarginMemo: (bodySection: SectionRef?) -> Unit,
    onDeleteMarginMemo: (MarginMemo) -> Unit,
    onDismissMarginMemo: () -> Unit,
    /**
     * 入力欄で書いているつもりか。**画面の作り直しと全画面との往復をまたいで保つ** — 面が組み替わっても、
     * 新しい面の入力欄へフォーカスを戻す（→ features/margin_pane.md §5.4）。全画面と同じ値を共有する。
     */
    memoFocusIntent: Boolean,
    onMemoFocusIntentChange: (Boolean) -> Unit,
    onReadingProgress: (blockIndex: Int, blockFraction: Float, totalBlocks: Int, sectionTitle: String?) -> Unit,
    onDismissReadingTrace: () -> Unit,
    /** 並べ読みで右に出す本文の解析結果（→ features/margin_pane.md §5.9）。読める前と、並べ読みをしていない間は null。 */
    sideReadingBlocks: List<MarkdownBlock>?,
    /** 関連ノートを右で開く。**今のノートにはしない。** */
    onOpenSideReading: (RelatedNote) -> Unit,
    onCloseSideReading: () -> Unit,
    /** 関連ノートを普通に開く（関連タブと同じ経路）。右で読んでいた位置へ送るのはこの画面が行う。 */
    onOpenNote: (RelatedNote) -> Unit,
    /** 今の戻る操作で戻す、1つ前のノート（→ [NoteReturnRoute.point]）。戻さないなら null。 */
    returnPoint: NoteReturnPoint? = null,
    /** 1つ前のノートを開く。読んでいた位置へ送るのはこの画面が行う。 */
    onReturnToNote: (NoteReturnPoint) -> Unit = {},
    /** 今の戻る操作で冊子へ戻るか（→ [NoteReturnRoute.bookletNext]）。見開きと目次は冊子より前から開いているので、ここでは閉じない。 */
    bookletNext: Boolean = false,
    /** 本文のリンクを今の走査結果から引く（→ features/note_links.md）。押したときに同期で呼ぶ。 */
    onResolveNoteLink: (NoteLink) -> NoteLinkResolution,
    /** 右のノートの中のリンクを、右のノートを出発点に引く（→ features/desk_foundation.md §5）。押したときに同期で呼ぶ。 */
    onResolveSideNoteLink: (link: NoteLink, sideNote: DocumentRef) -> NoteLinkResolution,
    /** 押した操作の短い知らせ。既定は Toast で、Compose の木の外に出る。画面テストはここを差し替えて知らせを観測する。 */
    onNotice: (String) -> Unit = toastNotice(),
    /** 配下だけの目次を出している場所（→ features/folder_contents.md）。 */
    contentsPlace: FolderContentsPlace = FolderContentsPlace.Closed,
    onContentsPlaceChange: (FolderContentsPlace) -> Unit = {},
    /** 今のノートのまとまり。無ければ null で、「目次へ戻る」は普通のリンクとして開く。 */
    onFindContents: (DocumentRef) -> FolderContents? = { null },
    /** 今のノートにまとまりがあるか。**一覧を組まない速い口** — ノートを開くたびに呼ぶ。[onFindContents] と同じ答えを返す。 */
    onHasContents: (DocumentRef) -> Boolean = { onFindContents(it) != null }
) {
    val context = LocalContext.current
    val showNotice = onNotice

    LaunchedEffect((uiState.noteState as? NoteState.Error)?.id) {
        if (uiState.noteState is NoteState.Error) {
            Toast.makeText(context, uiState.noteState.message, Toast.LENGTH_SHORT).show()
        }
    }

    val isLoading = uiState.noteState is NoteState.Loading
    val successState = uiState.noteState as? NoteState.Success
    val hasNote = successState != null

    val listState = noteListState
    val coroutineScope = rememberCoroutineScope()
    // 見開きが出ているか。並べ方は下の窓の中で決まるので、そこで書く（節へ飛ぶ送り方と、本文の記録の入れ替えに使う）。
    var spreadShown by remember { mutableStateOf(false) }
    val face = rememberMarginFaceInputs(sectionModel, bodyPosition, uiState.marginMemoState, imageMeasurements) { !spreadShown }
    val bodySection = face.bodySection
    val arrangedMemos = face.arranged
    val previousReadingAt = face.previousReadingAt
    val jumpToSection = face.jumpToSection

    SkippedImageMeasurement(sectionModel, imageLoader, imageMeasurements, noteListState)

    // ノートを引くたびに本文パネルをふわっと出す（フェード＋0.95→1.0のスケール）。
    // AnimatedContent だと新旧リストが1つの listState を共有してしまうため graphicsLayer で行う。
    val noteAppear = remember { Animatable(1f) }
    LaunchedEffect(successState) {
        if (successState != null) {
            noteAppear.snapTo(0f)
            noteAppear.animateTo(1f, animationSpec = tween(300))
        }
    }

    // 面の節の要約と、全節の要約の状態。**見出しの要約ボタンの記号はノート全体を示す**（要約の行が面の節を示す）。
    val sectionChat = uiState.sectionChat
    val faceSummary = sectionChat.summaryOf(bodySection)
    val batchStatus = sectionBatchStatus(sectionChat)
    // 要約の行。**本文の節が分かるまでは出さない**（どの節の要約かが決まらない）。
    val summaryRow = bodySection?.let { section ->
        SummaryRowInputs(
            summary = faceSummary,
            onRequest = { onRequestSectionSummary(section) },
            onRetry = { onRetrySectionSummary(section) },
            onCancel = { onCancelSectionSummary(section) },
            onNoticeShown = onAcknowledgeSectionSummaryNotice,
            queued = sectionChat.isQueued(section),
            batchNote = sectionBatchNote(sectionChat),
            onStopAll = onStopAllSectionSummaries.takeIf { sectionChat.isBatchRunning }
        )
    }
    // 全節の間、読む位置の節を次に作る。**スクロールが止まって節が替わったときだけ届く。**
    val currentOnFaceSectionChange by rememberUpdatedState(onSummaryFaceSectionChange)
    LaunchedEffect(bodySection) { currentOnFaceSectionChange(bodySection) }
    // 面を要約の行まで送る依頼。**押すたびに新しい番号を振る** — 前の依頼が残っていても、次の押下で送り直せるように。
    // 面が送り終えたら（止められても）その番号の依頼を消す。
    var summaryReveal by remember { mutableStateOf<Long?>(null) }
    var summaryRevealCount by remember { mutableLongStateOf(0L) }

    // **書きかけは ViewModel 側が持つ**ので、シートとペインのどちらから書いても同じ一組になる。
    // 節は押した・打った時点のものを読む（ラムダの中で読むので、組み立て直しを待たない）。
    // 控える位置も渡す（直前にスクロールが止まっていた最上端から。本文の節と同じ基準）。控えるのは書き込み先を決める瞬間だけで、そこは規則が決める（→ features/margin_quote.md §5.4）。
    val seenAtStart = face.seenAtStart
    val onEditMemo: (String) -> Unit = { text -> onEditMarginMemo(text, bodySection, seenAtStart) }
    val onSubmitMemo: () -> Unit = { onSubmitMarginMemo(bodySection) }
    // 利用者が面を閉じたときは、書いているつもりも落とす。次に面を出したときに、頼んでいないキーボードを出さない。
    val dismissMemoSheet: () -> Unit = {
        onMemoFocusIntentChange(false)
        onDismissMarginMemo()
    }
    val currentNoteUri = successState?.targetUri
    val currentOnOpenMarginMemo by rememberUpdatedState(onOpenMarginMemo)
    val currentOnMarginPaneVisibleChange by rememberUpdatedState(onMarginPaneVisibleChange)
    // ペインの「このノートの関連」の並びと開閉。後から届いた候補は下へ足す（→ paneRelatedCandidates）。
    // **画面の保存値に置き、持ち主のノートを値として持つ。** 右で読んでいる間に画面が組み直されても、戻る先の一覧を失わない。
    var relatedList by rememberSaveable(stateSaver = PaneRelatedListSaver) { mutableStateOf<PaneRelatedList?>(null) }
    LaunchedEffect(currentNoteUri, uiState.relatedNotesState) {
        relatedList = paneRelatedListFor(relatedList, currentNoteUri, uiState.relatedNotesState)
    }
    val shownRelated = relatedList?.takeIf { it.owner == currentNoteUri }
    // ペインの「このノートのバックナンバー」の開閉。ノートの表示の番号で持つ（全画面の間の切り替えも見分ける → backlinksExpanded）。
    val backlinksExpansion = rememberBacklinksExpansion(uiState.noteLoadId)
    // その中の「ほか N 件」の開閉。右で開いて戻るとペインの中身が作り直されるので、ここで持つ。
    val backlinksMore = rememberBacklinksExpansion(uiState.noteLoadId)
    val backlinksSection = backlinksSectionFor(uiState.backlinks, uiState.knowledgeIndexProgress)
    // 並べ読みから戻ったときに、面をこの一覧まで送る依頼。戻るたびに新しい番号を振る。
    var relatedReveal by remember { mutableStateOf<Long?>(null) }
    var relatedRevealCount by remember { mutableLongStateOf(0L) }
    val sideReading = uiState.sideReading
    val reading = sideReading != SideReadingState.Idle
    // リンクから右で開いたノートと、その見出し（→ features/note_links.md）。関連の候補から開いたときは null。
    var sideLinkStart by rememberSaveable { mutableStateOf<SideLinkStart?>(null) }
    var sideLinkCount by rememberSaveable { mutableLongStateOf(0L) }
    // 右で辿り始めた入口が本文のリンクだったか。**最後に辿ったリンクではなく入口で決める** — 余白へ戻るとき、
    // 関連の候補から始めたなら一覧まで送る（→ features/desk_foundation.md §4）。
    var sideFromLink by rememberSaveable { mutableStateOf(false) }
    // 右の本文の位置と、送り終えたリンクの要求。**右の面ではなくここに置く** — 右の面はペインを出せない窓では組まれず、
    // 面に置くと、開き直したときに位置を失い、リンクの見出しへ送り直してしまう（→ features/desk_foundation.md 判断3）。
    // 位置は右のノートごとに先頭から始め、画面の作り直しでは保つ。
    val sideListState = rememberSaveable(sideReading.note?.ref?.value, saver = LazyListState.Saver) { LazyListState() }
    // 右の本文の末尾の余白（見出しを上端に置くため → EndSpace）。位置と同じく右のノートごとに、画面の保存値に持つ。
    val sideEndSpace = rememberEndSpace(sideListState, sideReading.note?.ref?.value)
    var sideLinkHandled by rememberSaveable { mutableLongStateOf(0L) }
    // 配下だけの目次（→ features/folder_contents.md）。**補助の面は1つ** — 余白を見せる入口と、右でノートを開く操作は目次を閉じる。
    val closeContents: () -> Unit = { if (contentsPlace != FolderContentsPlace.Closed) onContentsPlaceChange(FolderContentsPlace.Closed) }
    val contents = rememberShownContents(contentsPlace, currentNoteUri, onFindContents, closeContents)
    // 目次の入口を出すか。**開けないノートでは出さない** — 押しても何も起きないボタンになる。
    val hasContents = remember(currentNoteUri, onHasContents) { currentNoteUri?.let { onHasContents(DocumentRef(it)) } == true }
    // 右で開く。**書いているつもりは落とす** — 入力欄は面ごと隠れるので、戻ったときに頼んでいないキーボードを出さない。
    val openSide: (RelatedNote) -> Unit = { note ->
        onMemoFocusIntentChange(false)
        closeContents()
        sideLinkStart = null
        onOpenSideReading(note)
    }
    // 「← 余白へ戻る」と戻る操作。**元の場所へ戻す** — 関連の候補から開いたなら、選んだ一覧まで面を送る。
    // 本文のリンクから開いたなら、余白は開く前の位置のままでよい。
    val returnFromSide: () -> Unit = {
        onCloseSideReading()
        sideLinkStart = null
        if (!sideFromLink) relatedReveal = ++relatedRevealCount
    }
    // 余白から右で開く（関連の候補と、反証の一文の出どころ）。
    val openSideFromMargin: (RelatedNote) -> Unit = { note ->
        sideFromLink = false
        openSide(note)
    }
    // バックナンバーの行から右で開く。**入口は余白の一覧**（戻ると一覧まで送る）で、始まりはリンクのある節の見出し。
    val openBacklinkFromMargin: (BacklinkRow) -> Unit = { row ->
        openSideFromMargin(row.note)
        sideLinkStart = SideLinkStart(row.note.ref.value, row.sectionHeading, ++sideLinkCount, row.sectionHeadingOccurrence)
    }
    // 開いたノートの始まりの位置。「このノートへ移る」は右で読んでいたブロック、リンクは見出しから（→ rememberNoteStart）。
    val startNote = rememberNoteStart(bodyPosition, currentNoteUri, uiState.noteState is NoteState.Loading, sectionModel, imageMeasurements) { heading ->
        showNotice(noteLinkHeadingMissingText(heading, opened = true))
    }
    val moveToNote: (RelatedNote, Int) -> Unit = { note, block ->
        onOpenNote(note)
        startNote(PendingNoteStart(note.ref.value, block))
    }
    // 本文領域の左端（窓の座標）。折り目を本文領域の座標へ直すのに使う。最初の配置までは測れていない。
    var regionStartDp by remember { mutableStateOf<Float?>(null) }
    // 本文領域の上端（窓の座標）。机の画面で、つまみの上の余白まで払い始める場所に含めるのに使う（→ DeskGripReach）。
    var regionTopDp by remember { mutableStateOf<Float?>(null) }
    val density = LocalDensity.current
    val focusManager = LocalFocusManager.current
    val deskBackdrop = remember { DeskBackdrop() }
    // 利用者が机をしまう。**並べ読みを終えるのはこの操作だけ** — 外殻が窓のせいでペインを閉じたときは終えず、✎ で開けば同じ配置で戻る
    // （→ features/margin_pane.md §5.4・features/desk_foundation.md §5）。重ねたレールのタブで机をしまうときは外殻が同じことをする。
    val closeDesk: () -> Unit = {
        onMemoFocusIntentChange(false)
        onSetMarginPaneOpen(false)
        if (reading) onCloseSideReading()
        closeContents()
    }
    val onMemoToggle: (MarginToggle) -> Unit = { toggle ->
        when (toggle) {
            MarginToggle.HideSheet -> dismissMemoSheet()
            MarginToggle.ClosePane -> closeDesk()
            MarginToggle.OpenPane -> onSetMarginPaneOpen(true)
            MarginToggle.ShowSheet -> onOpenMarginMemo()
        }
    }

    // 並べ方ごとに置き場所だけを変える。**中身は1か所で組み立てる**（2列と縦積みと机の画面の帯で食い違わせない）。
    // afterAction はどのボタンを押した後にも呼ぶ。机の画面の帯は、押したら帯をしまう。
    val controls: @Composable ColumnScope.(
        memoToggle: MarginToggle,
        onSummaryEntry: () -> Unit,
        onContentsEntry: () -> Unit,
        afterAction: () -> Unit
    ) -> Unit = { memoToggle, onSummaryEntry, onContentsEntry, afterAction ->
        // 未選択時はVault案内、通常時はコンセプト文を出す。
        GradientHeader(
            title = "Rediscover",
            subtitle = if (!uiState.vaultSelected) "Vaultフォルダが未選択です"
            else "過去のノートから、思考をひとつ。",
            // **✎ を ⛶ の隣へ置く。** 本文のどこを読んでいても同じ位置にあり、
            // 本文スクロール・蒸留のつまみ・全画面の右下の丸と縁を取り合わない
            // （→ features/reflect_margin_memo.md 判断7）。ペインを出せる窓では、✎ がペインの開閉を兼ねる。
            trailing = if (hasNote) {
                {
                    HeaderActions {
                        // **左の端に置き、出さないノートでも場所を空けておく。** 詰めると、幅によってほかのボタンが題名の行と下の行を行き来する。
                        if (hasContents) {
                            IconPill(icon = AppIcons.Folder, contentDescription = "配下の目次をひらく") {
                                onContentsEntry()
                                afterAction()
                            }
                        } else {
                            Spacer(modifier = Modifier.size(ICON_PILL_TOUCH_SIZE))
                        }
                        // **要約の入口は ✎ と分ける。** ✎ は書く入口、💬 は AI の入口。
                        // 状態は記号で静かに示し、浮く通知は作らない（→ features/section_ai_chat.md）。
                        IconPill(
                            icon = sectionBatchEntryIcon(batchStatus),
                            label = sectionBatchEntryCount(batchStatus),
                            contentDescription = sectionBatchEntryDescription(batchStatus)
                        ) {
                            onSummaryEntry()
                            afterAction()
                        }
                        IconPill(icon = AppIcons.Memo, contentDescription = marginToggleDescription(memoToggle)) {
                            onMemoToggle(memoToggle)
                            afterAction()
                        }
                        // **出ていたシートはしまってから入る。** 全画面は本文だけで始める面である
                        // （→ features/note_fullscreen.md）。
                        IconPill(icon = AppIcons.Fullscreen, contentDescription = "全画面表示") {
                            dismissMemoSheet()
                            onEnterFullscreen()
                            afterAction()
                        }
                    }
                }
            } else null
        )

        // ボタンは画面の操作であってノートの操作ではないので、**状態によらず常にここ**。
        // ノートの有無で位置が動くと、同じボタンを毎回探し直すことになる。机の画面では帯に入るが、並びは同じ。
        NoteActionButtons(
            vaultSelected = uiState.vaultSelected,
            isLoading = isLoading,
            onSelectVault = {
                onSelectVault()
                afterAction()
            },
            onRandomNote = {
                onRandomNote()
                afterAction()
            },
            onOpenBooklet = {
                onOpenBooklet()
                afterAction()
            },
            modifier = Modifier.padding(top = 16.dp)
        )

        if (isLoading) {
            Surface(
                color = Panel,
                shape = CircleShape,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 16.dp)
            ) {
                CircularProgressIndicator(
                    color = AccentText,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }
    // 最初の1枚を引く前の場（→ features/note_typesetting.md §5.7）。**本文の紙と同じ位置・大きさのプレートを伸ばして置く** —
    // 1枚目を引いたとき、紙面が動かずに中身だけが入れ替わる。案内の文は [emptyPlaceText] の1か所から読む。
    val emptyNote: @Composable (Modifier, openEnd: Boolean) -> Unit = { modifier, openEnd ->
        EmptyPlacePanel(
            text = emptyPlaceText(uiState.noteState, uiState.vaultSelected),
            modifier = modifier.padding(top = 20.dp),
            openEnd = openEnd
        )
    }
    // 「前回のあなた」カード。NoteContentPanel の外側に置くので全画面には出ない
    // （NoteContentPanel は全画面と共用。LazyColumn の index もずらさないので
    //  セクション判定とスクロール継承を壊さない）。
    val visibleTraceCard = uiState.readingTraceCard?.takeIf { hasNote && !it.isDismissed }
    val traceCard: @Composable (Modifier, onOpenMemos: () -> Unit, onOpenBeside: ((BesideNote) -> Unit)?) -> Unit = { modifier, onOpenMemos, onOpenBeside ->
        if (visibleTraceCard != null) {
            ReadingTraceCardPanel(
                card = visibleTraceCard,
                onOpenBeside = visibleTraceCard.lastBeside?.let { beside -> onOpenBeside?.let { open -> { open(beside) } } },
                // 枠の中身は純関数で決める（→ features/reunion_card.md 判断6）。
                slot = reunionSlot(visibleTraceCard, uiState.summaryState),
                modifier = modifier,
                onDismiss = onDismissReadingTrace,
                onOpenMemos = onOpenMemos,
                onResume = {
                    // **畳むのは即時、送るのは別に走らせる。** 送りは suspend で完了の保証が無いので、
                    // その後ろに畳む操作を置かない（→ lessons L35）。
                    onDismissReadingTrace()
                    val target = visibleTraceCard.resumeBlockIndex
                    val blocks = sectionModel?.blocks
                    if (target != null && !blocks.isNullOrEmpty()) {
                        val clamped = target.coerceAtMost(blocks.lastIndex)
                        bodyPosition.moveTo(clamped)
                        // **飛び越した画像は描画されないので測られない。** 測らないと、その先の読書の
                        // 報告が止まり続ける。止める検査は緩めず、測り終えれば報告が再開する。
                        // **ここで測らず、ノート単位の入れ物へ依頼する** — この画面のスコープで測ると、
                        // 測定待ちの間に全画面へ移っただけでキャンセルされる。
                        imageMeasurements?.requestSkippedMeasurement(clamped)
                    }
                }
            )
        }
    }
    // 入力欄の編集の状態（文字・カーソルと選択・変換中の範囲）。**面の外でノートごとに持つ** — 並べ読みの右を資料に替えると入力欄は面ごと外れるので、
    // 面の中に置くと、書きかけへ戻すたびにカーソルと選択が先頭へ戻る（→ features/margin_quote.md §5.6）。シートとペインで同じ1つを使う。
    val memoField = remember(currentNoteUri) { MemoField(memoDraft.text) }
    // 面の中で目的のメモまで送る依頼。面が組み立てられて送り終えたら消す。
    var memoReveal by remember { mutableStateOf<MemoReveal?>(null) }
    // 机の札（→ QuoteChipLayer）。様子は入れ物ごと覚え、長く走る見張りからも同じ入れ物へ書く。面の位置は札を置く・落とす判定にだけ使う。
    val quoteOffers = remember { QuoteOffers() }
    val quoteChip = remember { mutableStateOf<QuoteChip>(QuoteChip.Hidden) }
    var deskMainBounds by remember { mutableStateOf<Rect?>(null) }
    var deskSupportingBounds by remember { mutableStateOf<Rect?>(null) }
    var deskPaneBounds by remember { mutableStateOf<Rect?>(null) }
    val notePanel: @Composable (Modifier, openEnd: Boolean, (@Composable (Int) -> Unit)?, (NoteLink) -> Unit, ((QuoteSelection) -> Unit)?, QuoteOffers?) -> Unit = { modifier, openEnd, headingMark, onLink, onQuote, quoteOffers ->
        NoteContentPanel(
            uiState = uiState,
            modifier = modifier
                .graphicsLayer {
                    alpha = noteAppear.value
                    val scale = 0.95f + 0.05f * noteAppear.value
                    scaleX = scale
                    scaleY = scale
                },
            listState = listState,
            precomputedBlocks = sectionModel?.blocks,
            imageLoader = imageLoader,
            imageMeasurements = imageMeasurements,
            headingAccessory = headingMark,
            onLink = onLink,
            onQuote = onQuote,
            quoteOffers = quoteOffers,
            endSpace = bodyPosition.endSpace,
            openEnd = openEnd,
            // 今のノートの相対パスは、結晶の絞り込みと同じくノートを開いて確定した値を読む（ノート単位で消える）。
            tags = sectionModel?.tags.orEmpty(),
            formParts = sectionModel?.formParts.orEmpty()
        )
    }

    // 見開きに入れるかの、本文の側の入力（巨大なブロックが無いか → spreadAllowed）。解析結果から1回だけ数える。
    val spreadBlockChars = remember(sectionModel) { sectionModel?.let { maxBlockChars(it.blocks) } }

    // 下に浮かぶタブバーのある窓では、画面を窓の下端まで組み、本文の紙をバーの後ろまで続ける（→ system/theme_and_ui_refactor.md 判断8）。
    // レールの窓は今までどおり下の余白で終える。
    val bottomCover = LocalBottomBarCover.current
    val openEnd = bottomCover != null
    val outerInsets = steadyInsets()
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            // 机の画面の帯は、この地と同じグラデーションをここに合わせて描く（→ DeskBar）。
            .reportDeskBackdrop(deskBackdrop)
            .background(ReadingGround)
            // **並べ方はキーボードを含めない大きさで決める**（→ readerLayoutFor）。キーボードの分は内側で避ける。
            .windowInsetsPadding(if (openEnd) outerInsets.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top) else outerInsets)
            // 下の余白は並べ方ごとに内側で取る（→ clearBottom）。シートの器は中身を自分の枠で切るので、外で取ると紙の影が切れる。
            .screenContentPadding(bottom = 0.dp)
            .onGloballyPositioned { coordinates ->
                regionStartDp = with(density) { coordinates.positionInWindow().x.toDp().value }
                regionTopDp = with(density) { coordinates.positionInWindow().y.toDp().value }
            }
    ) {
        val sideColumnWidth = sideColumnWidthDp(maxWidth.value).dp
        // 並べ方を決める高さ。外殻が測る本文領域（→ ReaderRegion）と同じく、タブバーとシステムバーと下の余白を除く。
        // **px で引いてから dp に直す** — 外殻は組んだ箱の px を測るので、dp のまま引くと丸めの差で境い目の判定が食い違う。
        val regionHeight = with(density) {
            val covered = bottomCover?.reserved?.union(outerInsets)?.getBottom(this) ?: 0
            (constraints.maxHeight - covered - SCREEN_BOTTOM_PADDING.roundToPx()).toDp()
        }
        // 窓の下端まで続けない中身が、下に空ける余白。
        val clearBottom = Modifier
            .then(if (openEnd) Modifier.windowInsetsPadding(readerEndInsets().only(WindowInsetsSides.Bottom)) else Modifier)
            .padding(bottom = SCREEN_BOTTOM_PADDING)
        // 机のペインはシートに覆われず、キーボードのすぐ上で書く。下の余白をキーボードの高さに足さず、重ねて数える —
        // 足すと、ペインとキーボードの間に何も無い帯が残る。**ほかの並べ方には使わない**（本文の一覧がその分だけ伸び縮みする）。
        val clearDeskBottom = Modifier.windowInsetsPadding(
            (bottomCover?.reserved?.union(outerInsets) ?: outerInsets)
                .add(WindowInsets(bottom = SCREEN_BOTTOM_PADDING))
                .only(WindowInsetsSides.Bottom)
        )
        val paperBottom = if (openEnd) Modifier else clearBottom
        val sharedWindow = readerWindow?.takeIf { it.known }
        val canShowPane = sharedWindow?.canShowPane ?: canShowMarginPane(
            widthDp = maxWidth.value,
            heightDp = regionHeight.value,
            expandedWidth = expandedWidth,
            fold = foldInfo.fold,
            regionStartDp = regionStartDp ?: 0f
        )
        val spreadFit = spreadFitFor(spreadSelected, hasNote, spreadBlockChars, density.fontScale)
        // ペインが余白の代わりに目次を出すか。
        val contentsInPane = contentsPlace == FolderContentsPlace.Pane && contents != null && !reading
        val layout = readerLayoutFor(
            widthDp = maxWidth.value,
            heightDp = regionHeight.value,
            // ノートが無いときはペインに置くものが無い。読み込み中は枠を保ち、ノートを引くたびに並びを揺らさない。
            // 目次は読み込みに失敗しても残す。消すと、元のノートへ戻る紙ごと無くなる。
            paneOpen = marginPaneOpen && (hasNote || isLoading || contentsInPane),
            expandedWidth = expandedWidth,
            fold = foldInfo.fold,
            regionStartDp = regionStartDp ?: 0f,
            spread = spreadFit
        )
        // 見開きを選んでいるのに、本文の側の条件を欠いて縦の流しにしたとき、その理由（→ features/note_spread.md §5「見開きにできないノート」）。
        val spreadRefusal = if (layout == ReaderLayout.Stacked) {
            spreadRefusalFor(maxWidth.value, regionHeight.value, foldInfo.fold, regionStartDp ?: 0f, spreadFit)
        } else {
            null
        }
        val paneVisible = layout is ReaderLayout.MarginPane
        // 本文の見開き（→ features/note_spread.md）。机と同じく、つまみで帯を呼び、外殻はレールを畳む。
        val spreadVisible = layout is ReaderLayout.Spread
        SideEffect { spreadShown = spreadVisible }
        // 見開きの間は本文の一覧が組まれない。縦の流しで走っていた送りは取り消す（遅れて終わって新しい位置を上書きしない）。
        LaunchedEffect(spreadVisible) { if (spreadVisible) bodyPosition.cancelAnimation() }
        // 本文領域の幅。つまみと帯を折り目の右の面いっぱいに置くのに使う。
        val regionWidth = maxWidth
        // 机の画面の操作の帯と広げ方（→ DeskSpread）。**しまった状態と2面から始める** — ペインを出し直したときも、ノートを替えたときも。
        var deskBarShown by remember(paneVisible || spreadVisible, currentNoteUri) { mutableStateOf(false) }
        // 帯が出ているかを外殻へ知らせる（レールを重ねて出す）。画面が組まれなくなったら、出ていない。
        val currentOnDeskBarShownChange by rememberUpdatedState(onDeskBarShownChange)
        LaunchedEffect(deskBarShown) { currentOnDeskBarShownChange(deskBarShown) }
        DisposableEffect(Unit) { onDispose { currentOnDeskBarShownChange(false) } }
        // 重ねて出したレールでタブが押されたら、帯ごとしまう。
        var seenHideRequest by remember { mutableLongStateOf(deskBarHideRequest) }
        LaunchedEffect(deskBarHideRequest) {
            if (deskBarHideRequest != seenHideRequest) {
                seenHideRequest = deskBarHideRequest
                deskBarShown = false
            }
        }
        var deskSpread by remember(paneVisible, currentNoteUri) { mutableStateOf(DeskSpread.Both) }
        // ペインの余白の面のスクロール。余白を1画面に広げて戻したときに位置を戻すため外で持つ（→ RestoreSupportingScroll）。
        // ペインを出し直したら先頭から始める（面ごと組み直していたときと同じ）。
        val paneScroll = rememberSaveable(paneVisible, saver = ScrollState.Saver) { ScrollState(0) }
        val paneScrollMemory = remember(paneVisible, currentNoteUri) { SpreadScrollMemory<Int>(DeskSpread.SupportingOnly) }
        // ほかの節のメモの開閉も、並べ読みで面が外れて戻ったときに位置ごと保つため外で持つ（→ MarginMemoSheetContent）。
        // **持ち主（ペインの出し直しとノート）を値と一緒に保存し、復元のときに照合する**（→ ownedExpansionSaver）。
        val paneOthersOwner = "$paneVisible:$currentNoteUri"
        val paneOthersExpanded = rememberSaveable(
            paneVisible, currentNoteUri,
            saver = remember(paneOthersOwner) { ownedExpansionSaver(paneOthersOwner) }
        ) { mutableStateOf(false) }
        // 本文と並べ読みの読む位置も、片側を1画面に広げて戻したときに戻す（→ RestoreLazyFacePosition）。
        // 並べ読みは右のノートごとに位置を持つので、覚えも右のノートごとに替える。
        val mainScrollMemory = remember(paneVisible, currentNoteUri) { SpreadScrollMemory<LazyFacePosition>(DeskSpread.MainOnly) }
        val sideScrollMemory = remember(paneVisible, currentNoteUri, sideListState) {
            SpreadScrollMemory<LazyFacePosition>(DeskSpread.SupportingOnly)
        }
        // 広げ方を替える。**本文だけにするときは書いているつもりを落とす** — 入力欄は組んだまま隠れるので、見えない欄へ打ち込ませない。
        val spreadTo: (DeskSpread) -> Unit = { next ->
            if (!next.shows(DeskFace.Supporting) && memoFocusIntent) {
                onMemoFocusIntentChange(false)
                focusManager.clearFocus()
            }
            deskBarShown = false
            paneScrollMemory.beforeSpread(deskSpread, next, paneScroll.value)
            mainScrollMemory.beforeSpread(deskSpread, next, listState)
            sideScrollMemory.beforeSpread(deskSpread, next, sideListState)
            deskSpread = next
        }
        // 面の中身へ送る依頼の前に、その面が隠れていれば2面へ戻す（→ deskSpreadShowing）。
        val showDeskFace: (DeskFace) -> Unit = { face -> spreadTo(deskSpreadShowing(deskSpread, face)) }
        // 今の本文を見出しへ送る。見出しが見つからなければ動かさずに知らせる。
        val scrollCurrentTo: (String?) -> Unit = { heading ->
            val target = currentNoteScrollTarget(sectionModel?.blocks, heading)
            if (target == null) {
                heading?.let { showNotice(noteLinkHeadingMissingText(it, opened = false)) }
            } else {
                bodyPosition.placeAtTop(target)
                imageMeasurements?.requestSkippedMeasurement(target)
            }
        }
        // 左の入口から右で開く（本文のリンク・再会カードの相手の名前）。**右を見える状態にし、資料として開き、押すたびに始まりへ送る**。
        // ペインを閉じていれば ✎ と同じく開き（端末には残さない）、本文だけにしていれば2面へ戻す。開く口は右の面を資料から始め、
        // 送る依頼は押すたびに新しくするので、同じノートを途中まで読んでいても始まりへ戻る。「← 余白へ戻る」は開く前の余白の位置へ戻る
        // （→ features/desk_memory.md 判断10）。
        val openOnSupporting: (RelatedNote, String?) -> Unit = { note, heading ->
            if (!marginPaneOpen) onSetMarginPaneOpen(true)
            if (paneVisible) showDeskFace(DeskFace.Supporting)
            sideFromLink = true
            openSide(note)
            sideLinkStart = SideLinkStart(note.ref.value, heading, ++sideLinkCount)
        }
        // 配下だけの目次を開く（→ features/folder_contents.md）。見出しのボタンと「目次へ戻る」が使う。まとまりが無ければ何もせず false。
        val openContents: () -> Boolean = {
            // **押した時点の答えで決める。** 走査の直後は、描いたときの [hasContents] が古いことがある。
            val found = currentNoteUri?.let { onHasContents(DocumentRef(it)) } == true
            if (found) {
                onMemoFocusIntentChange(false)
                focusManager.clearFocus()
                if (uiState.isMarginMemoSheetVisible) onDismissMarginMemo()
                if (canShowPane) {
                    if (reading) onCloseSideReading()
                    if (!marginPaneOpen) onSetMarginPaneOpen(true)
                    if (paneVisible) showDeskFace(DeskFace.Supporting)
                    onContentsPlaceChange(FolderContentsPlace.Pane)
                } else {
                    onContentsPlaceChange(FolderContentsPlace.Sheet)
                }
            }
            found
        }
        val openFromEntry: () -> Unit = { openContents() }
        // 目次の紙を押した。今のノートとして先頭から開く。机では目次を残し、本文が隠れていれば2面へ戻す。
        val openFromContents: (RelatedNote) -> Unit = { note ->
            if (paneVisible) showDeskFace(DeskFace.Main)
            moveToNote(note, 0)
        }
        // 本文のリンク（→ features/note_links.md）。開く面は窓で決める（→ noteLinkActionFor）。
        val openLink: (NoteLink) -> Unit = { link ->
            if (!(link.returnsToContents && openContents())) when (val action = noteLinkActionFor(onResolveNoteLink(link), canShowSupporting = canShowPane)) {
                is NoteLinkAction.ScrollCurrent -> scrollCurrentTo(action.heading)
                is NoteLinkAction.Open -> if (action.onSupporting) {
                    openOnSupporting(action.note, action.heading)
                } else {
                    onOpenNote(action.note)
                    startNote(PendingNoteStart(action.note.ref.value, block = 0, heading = action.heading))
                }
                is NoteLinkAction.Notice -> showNotice(action.text)
            }
        }
        // 右のノートの中のリンク（→ features/desk_foundation.md §5）。右のノートを出発点に引き、今のノートにはしない。
        // 辿り始めた入口（sideFromLink）は替えない。
        val openSideLink: (NoteLink) -> Unit = { link ->
            sideReading.note?.let { side ->
                when (val action = sideLinkActionFor(onResolveSideNoteLink(link, side.ref), currentNoteUri?.let(::DocumentRef))) {
                    is SideLinkAction.ScrollSide -> {
                        val target = currentNoteScrollTarget(sideReadingBlocks, action.heading)
                        if (target == null) {
                            action.heading?.let { showNotice(noteLinkHeadingMissingText(it, opened = false)) }
                        } else {
                            coroutineScope.launch { placeBlockAtTop(sideListState, sideEndSpace, target) }
                        }
                    }
                    is SideLinkAction.ScrollMain -> {
                        showDeskFace(DeskFace.Main)
                        scrollCurrentTo(action.heading)
                    }
                    is SideLinkAction.OpenSide -> {
                        openSide(action.note)
                        sideLinkStart = SideLinkStart(action.note.ref.value, action.heading, ++sideLinkCount)
                    }
                    is SideLinkAction.Notice -> showNotice(action.text)
                }
            }
        }
        // 再会カードの相手の名前（→ features/desk_memory.md §5）。保存した相対パスの完全一致で引き、右で始まりから開く。
        // **押せるのはペインを出せる窓だけ**（判断3）。見つからなければ知らせて何も替えない。
        val openBesideFromCard: ((BesideNote) -> Unit)? = if (!canShowPane) null else { beside ->
            when (val action = sideLinkActionFor(onResolveBesideNote(beside), currentNoteUri?.let(::DocumentRef))) {
                is SideLinkAction.OpenSide -> openOnSupporting(action.note, null)
                is SideLinkAction.ScrollMain -> scrollCurrentTo(action.heading)
                is SideLinkAction.ScrollSide -> Unit
                is SideLinkAction.Notice -> showNotice(action.text)
            }
        }
        // 横の払いで仕切りを1段動かす。**帯が出ている間は受けない** — 帯の操作と、本文に触れて帯をしまう操作が先。
        val onSpreadGesture: (DeskSpreadGesture) -> Unit = { gesture -> spreadTo(deskSpreadAfter(deskSpread, gesture)) }
        val currentOnSpreadGesture by rememberUpdatedState(onSpreadGesture)
        val spreadSwipe = Modifier.pointerInput(deskBarShown) {
            if (!deskBarShown) detectDeskSpread { gesture -> currentOnSpreadGesture(gesture) }
        }
        // 補助の面の側。払いは子より先に取るので、目次の耳を横に送れる間は、耳の行から始めた指を渡す。
        val contentsEars = remember { ContentsEars() }
        val supportingSwipe = Modifier.pointerInput(deskBarShown) {
            if (!deskBarShown) {
                detectDeskSpread(leaves = { at -> deskSupportingBounds?.let { contentsEars.scrollAt(at + it.topLeft) } == true }) { gesture ->
                    currentOnSpreadGesture(gesture)
                }
            }
        }
        // ペインが見えているか。本文だけにしている間は、組んだまま隠れている。
        val paneShown = paneVisible && deskSpread.shows(DeskFace.Supporting)
        // 並べた相手として見えていた時間を数える（→ features/desk_memory.md §5）。この画面が外れるときも見えなくなったと知らせる。
        val besideShown = besideShownNote(sideReading, paneShown)
        val currentOnBesideShownChange by rememberUpdatedState(onBesideShownChange)
        DisposableEffect(besideShown) {
            currentOnBesideShownChange(besideShown)
            onDispose { currentOnBesideShownChange(null) }
        }
        @OptIn(ExperimentalMaterial3Api::class)
        val memoSheetState = rememberStandardBottomSheetState(initialValue = SheetValue.Hidden, skipHiddenState = false)
        val memoToggle = marginToggleFor(canShowPane, marginPaneOpen, uiState.isMarginMemoSheetVisible)
        // 書いている間は、本文の列の上の操作を隠して本文に高さを回す（→ features/margin_pane.md §5.5）。
        // キーボードが出ると、残る高さを操作と再会カードが使い切って本文が消える。キーボードを閉じるか置けば戻る。
        @OptIn(ExperimentalMaterial3Api::class)
        val hideControls = hidesReaderControls(
            layout = layout,
            sheetVisible = uiState.isMarginMemoSheetVisible,
            writingWithKeyboard = memoFocusIntent && keyboardSettledForWriting(
                sheetState = memoSheetState.takeIf { uiState.isMarginMemoSheetVisible && !paneVisible }
            )
        )
        val keyboardInsets = WindowInsets.ime
        @OptIn(ExperimentalMaterial3Api::class)
        val readingHold = rememberReadingHold(
            listState = listState,
            covered = hideControls || uiState.isMarginMemoSheetVisible || (contents != null && contentsPlace == FolderContentsPlace.Sheet),
            coveredNow = remember(memoSheetState, keyboardInsets, density) {
                { memoSheetState.isVisible || keyboardInsets.getBottom(density) > 0 }
            },
            port = bodyPosition.port,
            request = { bodyPosition.lastRequest.request },
            onReturn = bodyPosition::returnTo
        )
        // **見開きの間は、縦の流しの本文の記録を組まない。** 一覧が最後に組まれたときの見えている範囲を読み、古い範囲を記録へ混ぜうる。
        // 見開きは自分で記録を送る（→ NoteSpread）。
        if (!spreadVisible) ReadingProgressReporter(sectionModel, listState, imageMeasurements, readingHold, bodyPosition.endSpace, onReadingProgress)
        // 目的のメモまで送る。**出せる面を出す** — ペインが出ていればシートを重ねない（→ features/margin_pane.md §5.4）。
        // **見る入口なので、書いているつもりを落とす。** 資料へ替えた後などに残っていると、開いた面が入力欄へフォーカスを戻し、
        // シートではキーボードでメモが畳まれて、行き先のメモが見えない。
        val revealMemos: (MemoReveal) -> Unit = { reveal ->
            onMemoFocusIntentChange(false)
            focusManager.clearFocus()
            // 並べ読みの間は閉じず、右を書きかけ（余白の面）へ替えて送る。右のノートは隠して位置ごと保つ（→ features/margin_quote.md §5.6）。
            // 出せる面がシートなら、シートを開く調停側の口が並べ読みを終える（→ features/desk_foundation.md 判断2）。
            if (reading) onShowSideFace(SideFace.Draft)
            closeContents()
            if (paneVisible) showDeskFace(DeskFace.Supporting) else onOpenMarginMemo()
            memoReveal = reveal
        }
        val openMemosFromCard: () -> Unit = { revealMemos(MemoReveal.AllMemos) }
        // 机の札（→ features/margin_quote.md §5.1）。**2面が並ぶ机で、帯をしまっているときだけ出す**（片側を1画面・帯・見開き・スマホ・全画面には出さない）。
        // 選択メニューが出ている間の範囲は本文の選択の容器が [quoteOffers] へ書く。窓・机の形が変わったら、運んでいる途中でも消す。
        // 並べ読みの間も出す — 右の面（右のノート）も落とし先で、落とすと右を書きかけに替える（→ features/margin_quote.md §5.1）。
        val chipEnabled = layout is ReaderLayout.MarginPane && deskSpread == DeskSpread.Both && !deskBarShown && sectionModel != null
        // 本文がスクロールしたとき・机の形が替わったときに消した札は、その選択では出し直さない（→ QuoteChip.Withdrawn）。
        QuoteChipEffects(quoteChip, quoteOffers, listState, layout, deskSpread, foldInfo.fold, chipEnabled)
        // 本文の選択メニューの「引用して書く」（→ features/margin_quote.md §5.1）。**✎ と同じ規則で面を出し、入力欄へフォーカスを送る** —
        // 引用には言葉が要るので、次にすることは書くこと。面が出ていれば面は替えずに引用だけを付ける。空白だけの選択では何も付けない。
        // **並べ読みの間は、右の面を書きかけへ替えて引用を付ける。** 右のノートは隠して位置ごと保つ（→ features/margin_quote.md §5.6）。
        val quoteFromBody: ((QuoteSelection) -> Unit)? = sectionModel?.let { model ->
            { selection ->
                if (isQuotable(selection.text)) {
                    if (reading) onShowSideFace(SideFace.Draft)
                    closeContents()
                    if (canShowPane) {
                        if (!marginPaneOpen) onSetMarginPaneOpen(true)
                        if (paneVisible) showDeskFace(DeskFace.Supporting)
                    } else if (!uiState.isMarginMemoSheetVisible) {
                        onOpenMarginMemo()
                    }
                    onMemoFocusIntentChange(true)
                    onQuoteMarginMemo(selection, bodySection, model)
                }
            }
        }
        // 見出しの要約ボタン（→ features/margin_pane.md §5.4）。全節を頼み、面が出ていればその面の要約の行まで送る。
        // **面が出ていなければ、作る押下は始めるだけ**で、生成中と作り終えた後はシートで見せに行く（→ summaryEntryFor）。
        // 持っている節は作り直さず、走っている間に押しても列を作り直さない（→ SectionChatController.requestAll）。
        // 本文だけにしている机の画面は、面が出ていないときと同じに扱い、見に行くときはシートに代えてペインを戻す。
        // 要約の行を見せる入口では、並べ読みを閉じずに右を書きかけ（余白の面）へ替える（→ showsSummaryRow）。
        val openSummary: () -> Unit = {
            val entry = summaryEntryFor(paneShown, uiState.isMarginMemoSheetVisible, showsResult = batchStatus.showsResultOnPress())
            if (reading && entry.showsSummaryRow()) onShowSideFace(SideFace.Draft)
            if (entry.showsSummaryRow()) closeContents()
            if (entry == SummaryEntry.Sheet) {
                if (paneVisible) showDeskFace(DeskFace.Supporting) else onOpenMarginMemo()
            }
            bodySection?.let { onRequestAllSectionSummaries(it, entry == SummaryEntry.Background) }
            if (entry != SummaryEntry.Background) summaryReveal = ++summaryRevealCount
        }
        // 面を出さずに頼んだ要約に、端末AIが使えない理由が届いていて、どの面も出ていなければ開く（→ opensFaceForNotice）。
        // **見るのは今の本文の節の要約だけ。** 見せたことは理由の行が組まれたときに行が伝えるので、ここでは開くだけにする。
        val opensNotice = opensFaceForNotice(
            faceSummary,
            // 目次は、シートの間も、窓のせいで隠れている間も数える — 理由を見せるために、選んで出した目次を閉じない。余白へ戻れば理由が出る。
            faceVisible = (paneVisible && deskPaneCountsAsFace(deskSpread, reading)) || uiState.isMarginMemoSheetVisible || contents != null
        )
        val currentPaneVisible by rememberUpdatedState(paneVisible)
        val currentShowDeskFace by rememberUpdatedState(showDeskFace)
        LaunchedEffect(faceSummary?.requestId, opensNotice) {
            if (opensNotice) {
                if (currentPaneVisible) currentShowDeskFace(DeskFace.Supporting) else currentOnOpenMarginMemo()
                summaryReveal = ++summaryRevealCount
            }
        }
        // 見出しの脇の印。**件数と飛ぶ先は面と同じ照合から作る**ので、メモを消せば印も同時に変わる。
        // 押すと、面をその節のメモまで送る。**本文は動かさない** — 見出しは押した指の下に見えているうえ、
        // 短い節は上端まで送れないので、面の節が本文についてくることを当てにできない。
        val headingMark: (@Composable (Int) -> Unit)? = arrangedMemos?.let { arranged ->
            { block ->
                val ref = sectionModel?.sectionRefAt(block)
                val count = ref?.let { arranged.countsBySection[it] } ?: 0
                if (ref != null && count > 0) {
                    HeadingMemoMark(count) { revealMemos(MemoReveal.Section(ref)) }
                }
            }
        }

        val windowKnown = foldInfo.isKnown && regionStartDp != null
        // 余白ペインが出ているかを外殻へ知らせる。**窓の情報が揃う前の仮の並べ方は知らせない** — 折り目が届く前に
        // 仮にペインが組まれると、レールが一瞬畳まれてから戻る。
        // **畳んだせいでペインが出せなくなってはいけない**（出せなくなるとレールが戻り、また畳む、を繰り返す）。
        // 折り目で割る窓では、畳んでも本文が左へ広がるだけでペインの幅は変わらない（ReaderLayoutTest）。
        // 折り目がレールの下に来ると割り方が替わるが、レールを出す Expanded の窓では折り目は窓の中ほどにある。
        LaunchedEffect(windowKnown, paneVisible, spreadVisible) {
            if (windowKnown) currentOnMarginPaneVisibleChange(paneVisible || spreadVisible)
        }
        // 見開きのタブでは、戻る操作でノートのタブへ戻る（→ features/note_spread.md §5「見開きのタブ」）。内側（帯・1画面・並べ読み）が先に効くよう、
        // それらより前に置く。見開きから入った机では、内側を閉じた後に机をしまってノートのタブへ戻る（レールの「ノート」と同じ）。
        BackHandler(enabled = spreadSelected && !bookletNext) {
            if (paneVisible) closeDesk()
            onSelectSpread(false)
        }
        BackHandler(enabled = contentsInPane && paneVisible && !bookletNext) { closeContents() }
        // 1つ前のノートへ戻る（→ features/note_return.md §5.2）。見開きと目次が先に開いていたかは [returnPoint] を渡す側が見ているので、
        // それらより後に置く。並べ読み・片側の1画面・帯はノートを替えた後にしか出ないので、それらより前に置く。
        BackHandler(enabled = returnPoint != null) {
            returnPoint?.let { point ->
                onReturnToNote(point)
                startNote(point.asStart())
            }
        }
        // 戻る操作は内側から — 右で眺めている間は余白へ戻る（→ features/margin_pane.md §5.4）。
        BackHandler(enabled = reading && paneVisible) { returnFromSide() }
        // 右が書きかけなら、戻る操作はまず資料（右のノート）へ戻す。引用と書いた言葉は書きかけに残る（→ features/margin_quote.md §5.6）。
        BackHandler(enabled = reading && sideReading.face == SideFace.Draft && paneVisible) { onShowSideFace(SideFace.Reference) }
        // 戻る操作は内側から — 帯が出ていればまず帯をしまい、片側を1画面にしていれば次に2面へ戻す
        // （後に置いた BackHandler ほど先に効く）。
        BackHandler(enabled = deskSpread != DeskSpread.Both && paneVisible) { spreadTo(DeskSpread.Both) }
        RestoreSupportingScroll(deskSpread, paneScroll, paneScrollMemory)
        RestoreLazyFacePosition(deskSpread, listState, mainScrollMemory)
        RestoreLazyFacePosition(deskSpread, sideListState, sideScrollMemory)
        BackHandler(enabled = deskBarShown && (paneVisible || spreadVisible)) { deskBarShown = false }
        // 全画面のシートで書いたまま戻ると、シートが出ている扱いのままペインの窓へ来る。
        // そのままだと ✎ の1回目が見えないシートをしまうだけになるので、ペインへ移したことにする。
        LaunchedEffect(windowKnown, paneVisible, uiState.isMarginMemoSheetVisible) {
            if (dropsHiddenSheet(windowKnown, paneVisible, uiState.isMarginMemoSheetVisible)) onDismissMarginMemo()
        }
        MarginWindowShiftEffect(
            // 外殻の値を使うときは、その値も揃ってから判定する。
            windowKnown = windowKnown && readerWindow?.known != false,
            canShowPane = canShowPane,
            paneOpen = marginPaneOpen,
            sheetVisible = uiState.isMarginMemoSheetVisible,
            // **書きかけがあるか入力中なら**シートへ移す（→ features/margin_pane.md §5.4 の2つ目の表）。並べ読み中は入力中だけ。
            // 引用だけの書きかけも「書きかけがある」に数える（→ features/margin_quote.md §5.7）。
            writing = writingForWindowShift(
                hasDraft = memoDraft.text.isNotEmpty() || memoDraft.quote != null,
                focusIntent = memoFocusIntent,
                // 目次の間も余白は隠れているので、並べ読みと同じに扱う。
                sideReading = reading || contentsInPane,
                draftOnRight = sideReading.face == SideFace.Draft
            ),
            onHideSheet = onDismissMarginMemo,
            onShowSheet = onOpenMarginMemo
        )
        if (paneVisible && hasNote) {
            // ペインが出たときと、ノート切替で読み込み前へ戻ったときに頼む。読み込み済みなら何もしない。
            // **鍵に状態そのものを使わない** — 読めなかったときに読み直しが止まらなくなる。
            val memoNotLoaded = uiState.marginMemoState is MarginMemoState.Idle
            LaunchedEffect(successState?.targetUri, memoNotLoaded) { onLoadMarginMemoForPane() }
        }

        if (contentsPlace == FolderContentsPlace.Sheet && contents != null) {
            FolderContentsSheet(shown = contents, onOpen = openFromContents, onDismiss = closeContents)
        }

        Box(modifier = Modifier.fillMaxSize().imePadding()) {
            // スマホのシートは本文と併存させる。**キーボードを避けた領域に置く**ので、半分はこの領域の半分になる。
            @OptIn(ExperimentalMaterial3Api::class)
            MarginMemoSheetHost(
                // **器を画面の端まで広げ、中身は同じ幅だけ戻す。** 器（Material3 のシート）は中身を自分の枠で切るので、
                // 余白の内側に置いたままだと紙の影が紙の縁で四角く切れる。シートも幅の上限（640dp）までは端まで広がる。
                modifier = Modifier.bleedScreenPadding(),
                sheetState = memoSheetState,
                // **ペインが出ている間はシートを出さない**（ペインとシートを同時に出さない → §5.4）。
                // Fold を開いた直後は窓の切り替わりの判定より先にペインが組まれるので、その間もシートを重ねない。
                visible = uiState.isMarginMemoSheetVisible && !paneVisible,
                // ペインへ送る依頼をシートに残さない。残すと、後でシートを出したときに古い依頼で広がる。
                expandRequested = memoReveal != null && !paneVisible,
                onDismiss = dismissMemoSheet,
                sheet = { frame ->
                    // **書いた場所は書き始めた時点の本文の節**（紐づけではなく当時の記録 → reflect_margin_memo 判断2）。
                    MarginMemoSheetContent(
                        state = uiState.marginMemoState,
                        draft = memoDraft,
                        section = bodySection,
                        hasHeadings = sectionModel?.hasHeadings ?: false,
                        onJumpToSection = jumpToSection,
                        arranged = arrangedMemos,
                        onJumpToBlock = face.jumpToBlock,
                        quoteCandidates = face.quoteCandidates,
                        quoteActions = quoteActions,
                        memoField = memoField,
                        reveal = memoReveal,
                        onRevealHandled = { handled -> memoReveal = pendingAfterReveal(memoReveal, handled) },
                        onEdit = onEditMemo,
                        onSubmit = onSubmitMemo,
                        onDelete = onDeleteMarginMemo,
                        asSheet = true,
                        sheetFrame = frame,
                        onClose = dismissMemoSheet,
                        focusIntent = memoFocusIntent,
                        onFocusIntentChange = onMemoFocusIntentChange,
                        active = uiState.isMarginMemoSheetVisible && !paneVisible,
                        previousReadingAt = previousReadingAt,
                        summaryRow = summaryRow,
                        revealSummary = summaryReveal.takeIf { !paneVisible },
                        onSummaryRevealHandled = { handled -> summaryReveal = pendingAfterReveal(summaryReveal, handled) }
                    )
                }
            ) {
                Box(modifier = Modifier.fillMaxSize().screenHorizontalPadding()) {
                    // 読み進めたら下のタブバーを退かせる。本文が窓の下端まで続く2つの並べ方の、本文だけに付ける。
                    val retreatBar = Modifier.retreatsBottomBar(
                        bottomCover, listState,
                        active = hasNote && (layout == ReaderLayout.Stacked || layout == ReaderLayout.SideBySide) && !uiState.isMarginMemoSheetVisible,
                        blocks = sectionModel?.blocks.orEmpty(),
                        startOver = uiState.noteLoadId to layout
                    )
                    when (layout) {
                        ReaderLayout.Stacked -> Column(modifier = Modifier.fillMaxSize().then(paperBottom)) {
                            if (!hideControls) controls(memoToggle, openSummary, openFromEntry) {}
                            if (spreadRefusal != null) SpreadRefusalLine(spreadRefusal)
                            if (!hasNote) {
                                emptyNote(Modifier.weight(1f), openEnd)
                            } else {
                                if (!hideControls) traceCard(Modifier.padding(top = 20.dp), openMemosFromCard, openBesideFromCard)
                                notePanel(
                                    Modifier
                                        .weight(1f)
                                        .then(retreatBar)
                                        .padding(
                                            top = when {
                                                hideControls -> 0.dp
                                                isLoading || visibleTraceCard != null -> 8.dp
                                                else -> 20.dp
                                            }
                                        ),
                                    openEnd,
                                    headingMark,
                                    openLink,
                                    quoteFromBody,
                                    null
                                )
                            }
                        }
                        // 左に操作とカード、右に本文。**左列だけをスクロールさせる** — カードが長くても本文の高さは削らない。
                        ReaderLayout.SideBySide -> Row(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier = Modifier
                                    .width(sideColumnWidth)
                                    .fillMaxHeight()
                                    // 紙は窓の下端まで続くが、こちらは地に直に載るので、ほかのタブと同じくタブバーの後ろで溶かす。
                                    .then(if (bottomCover != null) Modifier.fadeBehindBottomBar(bottomCover) else Modifier)
                                    .verticalScroll(rememberScrollState())
                                    .then(clearBottom)
                            ) {
                                controls(memoToggle, openSummary, openFromEntry) {}
                                traceCard(Modifier.padding(top = 16.dp), openMemosFromCard, openBesideFromCard)
                            }
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f).fillMaxHeight().then(paperBottom)) {
                                if (!hasNote) {
                                    emptyNote(Modifier.weight(1f), openEnd)
                                } else {
                                    notePanel(Modifier.weight(1f).then(retreatBar), openEnd, headingMark, openLink, quoteFromBody, null)
                                }
                            }
                        }
                        // 本文の見開き（→ features/note_spread.md）。本文を左右2ページに組み、横に払ってめくる。
                        // 操作は机と同じく、右ページの上のつまみで呼ぶ帯に入れる（→ 同 §8 判断3）。
                        is ReaderLayout.Spread -> Box(modifier = Modifier.fillMaxSize().then(clearBottom)) {
                            Column(modifier = Modifier.fillMaxSize()) {
                                DeskGripStrip(
                                    loading = isLoading,
                                    onShow = { deskBarShown = true },
                                    spread = null,
                                    onSpread = {},
                                    modifier = Modifier.padding(start = layout.gripStartDp.dp).width(layout.pageWidthDp.dp)
                                )
                                if (successState != null && sectionModel != null) {
                                    NoteSpread(
                                        noteKey = successState.targetUri,
                                        sectionModel = sectionModel,
                                        position = bodyPosition,
                                        paperColor = notePaperColor(uiState.notePaperTone),
                                        imageLoader = imageLoader,
                                        imageMeasurements = imageMeasurements,
                                        headingAccessory = headingMark,
                                        onLink = openLink,
                                        onReadingProgress = onReadingProgress,
                                        hold = readingHold,
                                        pageWidth = layout.pageWidthDp.dp,
                                        gutter = layout.gutterDp.dp,
                                        leftPageTop = if (visibleTraceCard != null && !hideControls) {
                                            { traceCard(Modifier, openMemosFromCard, openBesideFromCard) }
                                        } else {
                                            null
                                        },
                                        modifier = Modifier.weight(1f).padding(start = layout.pageStartDp.dp),
                                        onQuote = quoteFromBody
                                    )
                                }
                            }
                            DeskBarLayer(
                                shown = deskBarShown,
                                onHide = { deskBarShown = false },
                                backdrop = deskBackdrop,
                                start = layout.gripStartDp.dp,
                                width = layout.pageWidthDp.dp
                            ) {
                                controls(memoToggle, openSummary, openFromEntry) { deskBarShown = false }
                            }
                        }
                        // 机の画面（→ features/margin_pane.md §5.1）。本文とペインを**同じ大きさ**で並べ、見出しと操作の行は出さない。
                        // 上に同じ高さの余白を両方へ置き（右の余白の上につまみを重ねる）、操作はつまみで呼ぶ帯に入れる。帯の出し入れで大きさは変えない。
                        // **溝に折り目が入る**ので、文字と操作が折り目に重ならない。横に払うと片側を1画面にする（→ DeskFaces）。
                        // 札の層は面の上に重ねる兄弟 — 札から始まった指は、面の中の横の払いと本文のスクロールに届かない（→ QuoteChipLayer）。
                        is ReaderLayout.MarginPane -> Box(modifier = Modifier.fillMaxSize().then(clearDeskBottom)) {
                            DeskFaces(
                                spread = deskSpread,
                                mainWidth = layout.bodyWidthDp.dp,
                                gutter = layout.gutterDp.dp,
                                modifier = Modifier.fillMaxSize(),
                                main = {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .then(spreadSwipe)
                                            .onGloballyPositioned { deskMainBounds = it.boundsInRoot() }
                                            // 本文のほかの場所に触れたら札を消し、次の選択で出せるようにする。
                                            .quoteChipTouch(quoteChip)
                                    ) {
                                        Column(modifier = Modifier.fillMaxSize()) {
                                            Spacer(modifier = Modifier.height(DeskStripHeight))
                                            if (!hasNote) {
                                                emptyNote(Modifier.weight(1f), false)
                                            } else {
                                                // 再会カードは引いた直後だけ出る。閉じるまで左右の大きさが少しずれるのは受け入れる（一時的なため）。
                                                val cardShown = !hideControls && visibleTraceCard != null
                                                if (cardShown) traceCard(Modifier, openMemosFromCard, openBesideFromCard)
                                                notePanel(Modifier.weight(1f).padding(top = if (cardShown) 8.dp else 0.dp), false, headingMark, openLink, quoteFromBody, quoteOffers)
                                            }
                                        }
                                    }
                                },
                                supporting = {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .then(supportingSwipe)
                                            .onGloballyPositioned { deskSupportingBounds = it.boundsInRoot() }
                                    ) {
                                        Spacer(modifier = Modifier.height(DeskStripHeight))
                                        // 並べ読みの間に右の面が出すもの（→ features/margin_quote.md §5.6）。引用の有無ではなく出し分けの状態で決める。
                                        val sideFace = sideReading.face
                                        if (showsSideFaceSwitch(reading, sideFace, hasDraft = memoDraft.text.isNotEmpty() || memoDraft.quote != null)) {
                                            SideFaceSwitch(face = sideFace, title = sideReading.note?.title, onSelect = onShowSideFace)
                                        }
                                        MarginPanePanel(modifier = Modifier.weight(1f).fillMaxWidth().onGloballyPositioned { deskPaneBounds = it.boundsInRoot() }) {
                                            // 右で眺めている間は、余白の面に代えてそのノートを出す（右が書きかけのときは余白の面）。
                                            if (reading && sideFace == SideFace.Reference) {
                                                SideReadingPane(
                                                    state = sideReading,
                                                    blocks = sideReadingBlocks,
                                                    imageLoader = imageLoader,
                                                    onBack = returnFromSide,
                                                    onMove = moveToNote,
                                                    onRetry = onOpenSideReading,
                                                    listState = sideListState,
                                                    endSpace = sideEndSpace,
                                                    linkStart = sideLinkStart?.takeIf { it.noteUri == sideReading.note?.ref?.value },
                                                    handledLinkRequest = sideLinkHandled,
                                                    onLinkRequestHandled = { sideLinkHandled = it },
                                                    onHeadingMissing = { heading -> showNotice(noteLinkHeadingMissingText(heading, opened = true)) },
                                                    onLink = openSideLink
                                                )
                                            } else if (contentsInPane) {
                                                FolderContentsFace(
                                                    shown = contents,
                                                    onOpen = openFromContents,
                                                    onBack = closeContents,
                                                    // 読み込めていない間は、直前の紙も押せるようにする。押せないと、読み込みに失敗したときに元のノートへ戻れない。
                                                    currentPressable = currentNoteUri == null,
                                                    ears = contentsEars,
                                                    modifier = Modifier.padding(top = 16.dp)
                                                )
                                            } else MarginMemoSheetContent(
                                                state = uiState.marginMemoState,
                                                draft = memoDraft,
                                                section = bodySection,
                                                hasHeadings = sectionModel?.hasHeadings ?: false,
                                                // 本文へ飛ぶので、本文が隠れていれば2面へ戻す。
                                                onJumpToSection = { ref ->
                                                    showDeskFace(DeskFace.Main)
                                                    jumpToSection(ref)
                                                },
                                                arranged = arrangedMemos,
                                                onJumpToBlock = { block ->
                                                    showDeskFace(DeskFace.Main)
                                                    face.jumpToBlock(block)
                                                },
                                                quoteCandidates = face.quoteCandidates,
                                                quoteActions = quoteActions,
                                                memoField = memoField,
                                                reveal = memoReveal,
                                                onRevealHandled = { handled -> memoReveal = pendingAfterReveal(memoReveal, handled) },
                                                onEdit = onEditMemo,
                                                onSubmit = onSubmitMemo,
                                                onDelete = onDeleteMarginMemo,
                                                modifier = Modifier.padding(top = 16.dp),
                                                scrollState = paneScroll,
                                                othersExpandedState = paneOthersExpanded,
                                                focusIntent = memoFocusIntent,
                                                onFocusIntentChange = onMemoFocusIntentChange,
                                                active = deskSpread.shows(DeskFace.Supporting),
                                                previousReadingAt = previousReadingAt,
                                                summaryRow = summaryRow,
                                                revealSummary = summaryReveal,
                                                onSummaryRevealHandled = { handled -> summaryReveal = pendingAfterReveal(summaryReveal, handled) },
                                                related = PaneRelatedInputs(
                                                    candidates = shownRelated?.candidates,
                                                    expanded = shownRelated?.expanded ?: false,
                                                    onToggle = { shownRelated?.let { relatedList = it.copy(expanded = !it.expanded) } },
                                                    onOpen = openSideFromMargin,
                                                    reveal = relatedReveal,
                                                    onRevealHandled = { handled -> relatedReveal = pendingAfterReveal(relatedReveal, handled) },
                                                    rebuttal = uiState.rebuttalSentence,
                                                    backlinks = PaneBacklinksInputs(
                                                        section = backlinksSection,
                                                        expanded = backlinksExpansion.expanded,
                                                        onToggle = backlinksExpansion.toggle,
                                                        onOpen = openBacklinkFromMargin,
                                                        more = backlinksMore
                                                    )
                                                )
                                            )
                                        }
                                    }
                                }
                            )
                            // つまみと帯は面の外に重ねる。折り目の右の上に置き、片側を1画面にしても動かさない — 2面へ戻す口を隠さない。
                            val gripStart = layout.gripStartDp.dp
                            val gripWidth = regionWidth - gripStart
                            DeskGripStrip(
                                loading = isLoading,
                                onShow = { deskBarShown = true },
                                spread = deskSpread,
                                onSpread = spreadTo,
                                modifier = Modifier.padding(start = gripStart).width(gripWidth)
                            )
                            if (chipEnabled) {
                                QuoteChipLayer(
                                    chip = quoteChip.value,
                                    onEvent = { event -> quoteChip.value = quoteChipAfter(quoteChip.value, event) },
                                    // 面の上の余白の段には本文が無いので、札は段より下の本文に置く。
                                    main = { deskMainBounds?.let { bounds -> bounds.copy(top = bounds.top + with(density) { DeskStripHeight.toPx() }) } },
                                    supporting = { deskSupportingBounds },
                                    // 面にはつまみの段と並べ読みの切替の行も入っている。落とし先は、その下の余白の面そのものから取る。
                                    dropArea = { deskPaneBounds },
                                    onAttach = { selection -> quoteFromBody?.invoke(selection) }
                                )
                            }
                            DeskBarLayer(
                                shown = deskBarShown,
                                onHide = { deskBarShown = false },
                                backdrop = deskBackdrop,
                                start = gripStart,
                                width = gripWidth
                            ) {
                                controls(memoToggle, openSummary, openFromEntry) { deskBarShown = false }
                            }
                        }
                    }
                }
            }
            // 机の画面で帯がしまわれている間は、つまみの上の余白も払い始める場所にする（→ DeskGripReach）。
            // シートの器の外（ここ）に置く — 器の内側では、はみ出した分が指を受け取らない。
            if (layout is ReaderLayout.MarginPane && !deskBarShown) {
                DeskGripReach(
                    reachAbove = (regionTopDp ?: 0f).dp,
                    start = layout.gripStartDp.dp,
                    width = regionWidth - layout.gripStartDp.dp,
                    onShow = { deskBarShown = true },
                    onSpread = onSpreadGesture
                )
            }
            if (layout is ReaderLayout.Spread && !deskBarShown) {
                DeskGripReach(
                    reachAbove = (regionTopDp ?: 0f).dp,
                    start = layout.gripStartDp.dp,
                    width = layout.pageWidthDp.dp,
                    onShow = { deskBarShown = true },
                    onSpread = {}
                )
            }
        }
    }

}

/**
 * 開閉を持ち主と一組で保存し、復元のときに持ち主が違えば畳んだ値にする。
 * inputs は保存されないので、画面を離れている間に持ち主が替わっても復元はそれを知らない。
 * **鍵を持ち主ごとに分けない** — 消費されなかった前の持ち主の値が次の保存へ持ち越され、A→B→A で古い開閉が戻る。
 */
private fun ownedExpansionSaver(owner: String): Saver<MutableState<Boolean>, Any> = listSaver(
    save = { listOf(owner, it.value) },
    restore = { saved -> mutableStateOf(saved[0] == owner && saved[1] == true) }
)

@Composable
private fun toastNotice(): (String) -> Unit {
    val context = LocalContext.current
    return remember(context) { { text -> Toast.makeText(context, text, Toast.LENGTH_SHORT).show() } }
}

/**
 * 窓が切り替わったとき、出ている余白をもう一方へ移す（→ [marginWindowShiftFor]）。
 *
 * **前に見た窓の判定は画面の作り直しをまたいで保つ。** 折りたたみの開閉で Activity は作り直されるので、
 * `remember` では前の窓を覚えていられず、移すべき切り替わりを見落とす。
 * **窓の情報が揃う前は判定しない** — 折り目の報告と本文領域の位置が届く前の判定は仮のもので、
 * それを前の窓と比べると、切り替わってもいないのに移してしまう。
 */
@Composable
private fun MarginWindowShiftEffect(
    windowKnown: Boolean,
    canShowPane: Boolean,
    paneOpen: Boolean,
    sheetVisible: Boolean,
    writing: Boolean,
    onHideSheet: () -> Unit,
    onShowSheet: () -> Unit
) {
    var previousCanShowPane by rememberSaveable { mutableStateOf<Boolean?>(null) }
    // **出せる窓で最後に見たペインの開閉。** 出せない窓へ移ると外殻がペインを閉じるので、移った時点の開閉ではなく移る前の開閉で決める。
    // 作り直しとほかのタブとの往復をまたいで保つ（ほかのタブにいる間に窓が替わっても、戻ったときに書きかけをシートへ移す）。
    var paneOpenWhenShowable by rememberSaveable { mutableStateOf(false) }
    if (windowKnown && canShowPane && paneOpenWhenShowable != paneOpen) {
        SideEffect { paneOpenWhenShowable = paneOpen }
    }
    val currentPaneOpen by rememberUpdatedState(if (canShowPane) paneOpen else paneOpenWhenShowable)
    val currentSheetVisible by rememberUpdatedState(sheetVisible)
    val currentWriting by rememberUpdatedState(writing)
    val currentOnHideSheet by rememberUpdatedState(onHideSheet)
    val currentOnShowSheet by rememberUpdatedState(onShowSheet)
    LaunchedEffect(windowKnown, canShowPane) {
        if (!windowKnown) return@LaunchedEffect
        val shift = marginWindowShiftFor(
            previousCanShowPane = previousCanShowPane,
            canShowPane = canShowPane,
            paneOpen = currentPaneOpen,
            sheetVisible = currentSheetVisible,
            writing = currentWriting
        )
        previousCanShowPane = canShowPane
        when (shift) {
            MarginWindowShift.SheetToPane -> currentOnHideSheet()
            MarginWindowShift.PaneToSheet -> currentOnShowSheet()
            MarginWindowShift.None -> Unit
        }
    }
}

/**
 * 見出しの脇の印（→ features/margin_pane.md §5.6）。**件数と読み上げ名を持ち、色だけにしない。**
 * 押せる範囲は広く取る — 見出しの脇の小さな印は、狭いと隣の本文を選んでしまう。
 */
@Composable
private fun HeadingMemoMark(count: Int, onClick: () -> Unit) {
    val description = headingMemoMarkDescription(count)
    Box(
        modifier = Modifier
            .sizeIn(minWidth = HeadingAccessoryWidth, minHeight = HeadingAccessoryHeight)
            .shrinkClickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Surface(color = PanelChip, shape = RoundedCornerShape(10.dp)) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp).clearAndSetSemantics {},
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(AppIcons.Memo, contentDescription = null, tint = AccentText, modifier = Modifier.size(13.dp))
                Text(text = "$count", color = AccentText, fontSize = 12.sp)
            }
        }
    }
}

/** 余白ペインの面。本文パネルと同じ地に載せ、右の列として区切る。 */
@Composable
private fun MarginPanePanel(modifier: Modifier, content: @Composable () -> Unit) {
    Surface(
        modifier = modifier,
        color = Panel,
        shape = RoundedCornerShape(8.dp)
    ) {
        content()
    }
}

/** 見出しの下の操作のボタンの形。 */
private val ActionButtonShape = RoundedCornerShape(14.dp)

/**
 * ノート画面の操作ボタン。
 *
 * **Vault未選択のときは「Vaultを選択」が主役になる。** その状態で唯一意味のある操作が
 * これで、「別のノートをひらく」は押しても開くノートが無い（無効にする）。
 * アクセントで塗るのは「Vaultを選択」だけにする。読んでいる間ずっと見えるボタンは淡い面に留める。
 */
@Composable
private fun NoteActionButtons(
    vaultSelected: Boolean,
    isLoading: Boolean,
    onSelectVault: () -> Unit,
    onRandomNote: () -> Unit,
    onOpenBooklet: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Vault切替はオプションへ移動。初回セットアップ時だけここにも出す。
        if (!vaultSelected) {
            AppButton(
                onClick = onSelectVault,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                colors = accentButtonColors(),
                shape = ActionButtonShape
            ) { Text(SELECT_VAULT_LABEL) }
        }
        AppButton(
            onClick = onRandomNote,
            enabled = !isLoading && vaultSelected,
            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
            colors = tintButtonColors(),
            shape = ActionButtonShape
        ) {
            Text(DRAW_NOTE_LABEL)
        }
        // 副。**幅を weight で分けない** — 3つ並ぶ初回セットアップ時に主が痩せる。
        // 面の色を隣と変える。同じ色で並ぶと区別できない（→ features/booklet_mode.md §8 の落とし穴）。
        AppButton(
            onClick = onOpenBooklet,
            enabled = !isLoading && vaultSelected,
            modifier = Modifier
                .width(52.dp)
                .height(48.dp)
                .semantics { contentDescription = "冊子をひらく" },
            contentPadding = PaddingValues(0.dp),
            colors = filledButtonColors(Panel, AccentText),
            shape = ActionButtonShape
        ) {
            Icon(AppIcons.Booklet, contentDescription = null, modifier = Modifier.size(22.dp))
        }
    }
}

/** 見出しの要約ボタンの記号。状態はボタンの上で静かに示し、浮く通知は作らない。 */
private fun sectionBatchEntryIcon(status: SectionBatchStatus): ImageVector = when (status) {
    SectionBatchStatus.Idle, is SectionBatchStatus.Partial -> AppIcons.Summary
    is SectionBatchStatus.Working -> AppIcons.Working
    SectionBatchStatus.Ready -> AppIcons.Check
    SectionBatchStatus.Error -> AppIcons.Alert
}

/**
 * 見開きを選んでいるのに縦の流しで出すときの1行（→ features/note_spread.md §5「見開きにできないノート」）。
 * タブは選んだままなので、なぜ見開きでないかをここで言う。次のノートが条件を満たせば見開きに戻る。
 */
@Composable
private fun SpreadRefusalLine(refusal: SpreadRefusal) {
    Surface(
        color = PanelChip,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
    ) {
        Text(
            text = spreadRefusalText(refusal),
            color = OnSurface,
            fontSize = 13.sp,
            lineHeight = 18.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}

/**
 * 書くためのキーボードが出ていて、本文の上の操作を隠してよいか。**キーボードとシート [sheetState]（出していなければ null）が
 * 出終わるまでは隠さない** — どちらもまだ低いうちに操作を隠すと、その高さだけ本文の一覧が広がり、
 * 見ていない末尾が読了と記録され、末尾近くの読む位置も手前へ縮む。
 * 一度隠したら、シートを払って動かしても出し直さない。キーボードは、しまい始めた時点で無いものと数える。
 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun keyboardSettledForWriting(sheetState: SheetState?): Boolean {
    val density = LocalDensity.current
    val keyboard = WindowInsets.ime
    val target = WindowInsets.imeAnimationTarget
    val shown by remember(keyboard, target, density) {
        derivedStateOf { keyboard.getBottom(density) > 0 && target.getBottom(density) > 0 }
    }
    var settled by remember { mutableStateOf(false) }
    // 書いたまま面がシートとペインの間で替わっても、出し直さない。鍵にすると、替わるたびに操作が1度出る。
    val currentSheet by rememberUpdatedState(sheetState)
    LaunchedEffect(shown, keyboard, target, density) {
        settled = false
        if (!shown) return@LaunchedEffect
        snapshotFlow {
            val sheet = currentSheet
            keyboard.getBottom(density) >= target.getBottom(density) &&
                (sheet == null || (sheet.currentValue != SheetValue.Hidden && sheet.currentValue == sheet.targetValue))
        }.first { it }
        settled = true
    }
    return shown && settled
}
