package com.example.newproject

import androidx.activity.SystemBarStyle
import androidx.compose.runtime.Composable
import androidx.navigation.compose.currentBackStackEntryAsState
import com.example.newproject.controller.ReadingPauseReason
import com.example.newproject.domain.isDuplicateLauncherLaunch
import com.example.newproject.model.DocumentRef
import com.example.newproject.model.state.BookletState
import com.example.newproject.model.state.NoteState
import com.example.newproject.ui.darkNavigationBarIcons
import com.example.newproject.ui.screen.FolderContentsPlace
import com.example.newproject.ui.screen.DraftQuoteActions
import com.example.newproject.ui.markdown.rememberEndSpace
import com.example.newproject.ui.screen.BookletScreen
import com.example.newproject.ui.screen.openFromBooklet
import com.example.newproject.ui.screen.BodyPosition
import com.example.newproject.ui.screen.openNoteFromTop
import com.example.newproject.ui.screen.PendingNoteStart
import com.example.newproject.ui.screen.openNoteAt
import com.example.newproject.ui.screen.noteLinkHeadingMissingText
import com.example.newproject.ui.screen.rememberNoteStart
import com.example.newproject.ui.screen.NoteReturnPoint
import com.example.newproject.ui.screen.RestoreReadingNote
import com.example.newproject.ui.screen.rememberBodyPosition
import com.example.newproject.ui.screen.rememberNoteReturn
import android.content.Intent
import android.widget.Toast
import androidx.core.graphics.drawable.toDrawable
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.activity.viewModels
import androidx.compose.material3.SnackbarHostState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.example.newproject.ui.markdown.NoteImageMeasurements
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.newproject.domain.readingTraceBackupFileName
import com.example.newproject.ui.screen.AiTab
import com.example.newproject.ui.screen.CrystalListScreen
import com.example.newproject.ui.screen.DataManagementScreen
import com.example.newproject.ui.screen.ReadingTraceCleanupScreen
import com.example.newproject.ui.AppDestination
import com.example.newproject.ui.AppScaffold
import com.example.newproject.ui.screen.FullscreenNoteScreen
import com.example.newproject.ui.navigateToTab
import com.example.newproject.ui.screen.NoteReaderTab
import com.example.newproject.ui.screen.ReaderChoice
import com.example.newproject.ui.screen.ReaderRegion
import com.example.newproject.ui.screen.ReaderWindowEffect
import com.example.newproject.ui.screen.readerWindowFor
import com.example.newproject.ui.readerChoiceAfterRailTap
import com.example.newproject.ui.screen.OpeningScreen
import com.example.newproject.ui.screen.OptionsScreen
import com.example.newproject.ui.screen.RelatedTab
import com.example.newproject.ui.screen.SearchTab
import com.example.newproject.ui.screen.rememberReaderFold
import com.example.newproject.ui.theme.AppTheme

class MainActivity : ComponentActivity() {

    private val viewModel: NoteViewModel by viewModels()

    private val exportDistillOriginal = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri ->
        uri ?: return@registerForActivityResult
        viewModel.exportDistillOriginal(contentResolver, uri)
    }

    // 保存先は**都度ユーザーが選ぶ**。初期フォルダを指定しないので、SAF は既定で
    // Vault の外（前回の保存先／ダウンロード）を開く（→ reading_trace_backup 判断2）。
    private val exportReadingTraces = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri ?: return@registerForActivityResult
        viewModel.exportReadingTraces(contentResolver, uri)
    }

    // MIME で絞らない。退避ファイルは拡張子が `.json` でも、プロバイダによっては
    // `application/octet-stream` を名乗る。**絞ると自分が書き出したファイルが
    // 選べない端末が出る**ので、中身の `format` と版で受け付けるかを決める。
    private val importReadingTraces = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri ?: return@registerForActivityResult
        viewModel.prepareReadingTraceImport(contentResolver, uri)
    }

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        // ランチャーの再タップで既存タスクの上へ積まれた1枚なら、何も組み立てずに畳んで
        // 既存タスクへ委ねる（→ domain/LauncherEntry.kt）。`launchMode` は変えない —
        // `singleTask` はタスク親和性ごと挙動が変わり、この1点に対して代償が大きい。
        //
        // installSplashScreen() より**前**に判定する。すぐ閉じるActivityにスプラッシュを
        // 掛けると、畳むまでの一瞬だけ起動画面が見える。
        val duplicateLaunch = isDuplicateLauncherLaunch(
            isTaskRoot = isTaskRoot,
            action = intent?.action,
            categories = intent?.categories,
            launcherAction = Intent.ACTION_MAIN,
            launcherCategory = Intent.CATEGORY_LAUNCHER
        )
        if (duplicateLaunch) {
            super.onCreate(savedInstanceState)
            finish()
            return
        }
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        hideStatusBar()
        paintWindowGround(viewModel.darkTheme.value)
        setContent {
            // テーマ判定に必要な1値だけをAppThemeの外で購読する。
            val darkTheme by viewModel.darkTheme.collectAsStateWithLifecycle()
            val notePaperAging by viewModel.notePaperAging.collectAsStateWithLifecycle()
            val accent by viewModel.accent.collectAsStateWithLifecycle()
            AppTheme(darkTheme = darkTheme, notePaperAging = notePaperAging, accent = accent) {
                val uiState by viewModel.uiState.collectAsStateWithLifecycle()
                // 本文のパース結果は Main の外で1回だけ作られる。noteListState と同じく
                // ここで受けて通常表示と全画面表示へ配り、進入のたびの再解析をなくす。
                val sectionModel by viewModel.sectionModel.collectAsStateWithLifecycle()
                // 並べ読みで右に出す本文の解析結果。本文と同じく Main の外で作られる。
                val sideReadingBlocks by viewModel.sideReadingBlocks.collectAsStateWithLifecycle()
                // 新規Activity起動時だけ再生する。回転・Fold開閉・プロセス復元では
                // savedInstanceStateが非nullになるため、OPを再生し直さない。
                var showOpening by remember { mutableStateOf(savedInstanceState == null) }
                if (showOpening) {
                    NavigationBarIcons(darkNavigationBarIcons(darkTheme, route = null))
                    OpeningScreen(onFinished = { showOpening = false })
                    return@AppTheme
                }

                val windowSizeClass = calculateWindowSizeClass(this)
                val expandedWidth = windowSizeClass.widthSizeClass == WindowWidthSizeClass.Expanded
                val marginPaneOpen by viewModel.marginPaneOpen.collectAsStateWithLifecycle()
                val spreadSelected by viewModel.spreadSelected.collectAsStateWithLifecycle()
                val folderContentsPlace by viewModel.folderContentsPlace.collectAsStateWithLifecycle()
                // ノートの一覧が替わるたびに作り直す。出している目次は、これが替わったことで引き直す（→ rememberShownContents）。
                val scannedNotes by viewModel.knownNotes.collectAsStateWithLifecycle()
                val findContents = remember(scannedNotes) { { note: DocumentRef -> viewModel.folderContentsOf(note) } }
                val hasContents = remember(scannedNotes) { { note: DocumentRef -> viewModel.hasFolderContentsOf(note) } }
                // 折り目はノートの画面と外殻で同じものを読む。外殻は本文領域と合わせて窓の値を作る（→ features/margin_pane.md §5.4）。
                val foldInfo = rememberReaderFold()
                var readerRegion by remember { mutableStateOf<ReaderRegion?>(null) }
                val readerWindow = readerWindowFor(readerRegion, expandedWidth, foldInfo)
                // **机と見開きは、出せない窓では閉じ、出せる窓へ戻っても開かない**（→ features/fold_experience.md §6 の初期状態）。
                // ノートの画面が組まれていない間（ほかのタブ）に窓が替わっても効くよう、ここで行う。閉じても並べ読みは終えない。
                ReaderWindowEffect(readerWindow, ReaderChoice(marginPaneOpen, spreadSelected)) { next ->
                    viewModel.setMarginPaneOpen(next.paneOpen)
                    viewModel.setSpreadSelected(next.spreadSelected)
                }
                val navController = rememberNavController()
                val currentEntry by navController.currentBackStackEntryAsState()
                NavigationBarIcons(darkNavigationBarIcons(darkTheme, currentEntry?.destination?.route))
                val snackbarHostState = remember { SnackbarHostState() }
                // 通常表示と全画面表示でスクロール位置を継承するため、listStateを共通スコープで持つ。
                val noteListState = rememberLazyListState()
                // 本文の位置を書く口。**本文の位置を書く経路はすべてここを通す**（→ BodyPosition）。
                // 見出しを上端に置くための末尾の余白は、位置と一緒に画面の保存値に置く（→ EndSpace）。
                val bodyEndSpace = rememberEndSpace(noteListState)
                val bodyPosition = rememberBodyPosition(noteListState, bodyEndSpace)
                // 1つ前のノート（→ features/note_return.md）。
                val noteReturn = rememberNoteReturn(
                    navController,
                    spread = spreadSelected,
                    contentsInPane = marginPaneOpen && folderContentsPlace == FolderContentsPlace.Pane,
                    vault = { viewModel.vaultUri?.toString() },
                    onKept = { viewModel.keepReadingForReturn() }
                )
                val leaveNote: (BodyPosition) -> Unit = { from ->
                    noteReturn.leave(viewModel.uiState.value.noteState, bodyShown = viewModel.sectionModel.value != null, from)
                }
                val returnToNote: (NoteReturnPoint) -> Unit = { point ->
                    noteReturn.clear()
                    viewModel.returnToNote(contentResolver, point.note.asCandidate())
                }
                // Vault を選ぶ画面の結果。選び直した直後に引くノートも、ほかの経路と同じく先頭から開く（→ features/rediscover.md §5）。
                // 本文の位置の口を使うので、Activity ではなくこのスコープで受ける。
                val openVault = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
                    uri ?: return@rememberLauncherForActivityResult
                    val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                    contentResolver.takePersistableUriPermission(uri, flags)
                    viewModel.saveVault(uri)
                    openNoteFromTop(bodyPosition, leaving = { noteReturn.clear() }) { viewModel.loadRandomNote(contentResolver) }
                }
                // 画像の寸法も同じスコープで持つ。**位置だけ引き継いで寸法を捨てると、
                // 全画面へ入った瞬間に未計測へ戻り、後続ブロックが可視になって到達率が
                // 水増しされる**（→ NoteImageMeasurements）。sectionModel を鍵にして
                // ノートが変われば捨てる。
                val noteImageMeasurements = remember(sectionModel) { NoteImageMeasurements() }
                // 関連タブの「このノートのバックナンバー」から開いたノートの始まり（→ features/backlinks.md §3）。
                // 押した時点ではノートの画面が組まれていないので、本文の位置と同じこのスコープで解析を待って見出しへ送る。
                val noticeContext = LocalContext.current
                val startNoteFromTab = rememberNoteStart(
                    bodyPosition,
                    (uiState.noteState as? NoteState.Success)?.targetUri,
                    uiState.noteState is NoteState.Loading,
                    sectionModel,
                    noteImageMeasurements
                ) { heading ->
                    Toast.makeText(noticeContext, noteLinkHeadingMissingText(heading, opened = true), Toast.LENGTH_SHORT).show()
                }
                // 余白メモの入力欄で書いているつもりか。**通常表示と全画面で共有する** — 全画面のシートで書いたまま戻ると、
                // 戻った先の面へフォーカスを引き継ぐ（→ features/margin_pane.md §5.4）。画面の作り直しもまたいで保つ。
                var memoFocusIntent by rememberSaveable { mutableStateOf(false) }
                RestoreReadingNote(state = { viewModel.uiState.value.noteState }, vault = { viewModel.vaultUri?.toString() }) { reading ->
                    // 書いていた面はもう出ていない。残すと、✎ を押していないのにキーボードが出る。
                    memoFocusIntent = false
                    viewModel.restoreNote(contentResolver, reading.asCandidate())
                }
                // 書きかけに付けた引用の欄の操作。通常画面と全画面で同じ一組を使う。
                val marginQuoteActions = remember {
                    DraftQuoteActions(
                        onDetach = { viewModel.detachMarginMemoQuote() },
                        onChoose = { quote, block, model -> viewModel.chooseMarginMemoQuoteSource(quote, block, model) },
                        onDismissChoice = { viewModel.dismissMarginMemoQuoteChoice() }
                    )
                }
                // ノートタブが机の形（余白ペイン・本文の見開き）を出しているか。出ている間は外殻がレールを畳む（→ showsRail）。
                // 画面の作り直しをまたいで保つ — 戻すと、Fold の開閉のたびにレールが一瞬出てから畳まれる。
                var notePaneVisible by rememberSaveable { mutableStateOf(false) }
                // 机の形で帯が出ているか（外殻がレールを重ねて出す → overlaysRail）と、重ねたレールでタブが押された回数（帯をしまわせる）。
                var noteBarShown by remember { mutableStateOf(false) }
                var noteBarHideRequest by remember { mutableLongStateOf(0L) }

                AppScaffold(
                    windowSizeClass = windowSizeClass,
                    navController = navController,
                    snackbarHostState = snackbarHostState,
                    notePaneVisible = notePaneVisible,
                    noteBarShown = noteBarShown,
                    onOverlayRailTab = { noteBarHideRequest++ },
                    spreadTab = readerWindow.spreadTab,
                    spreadSelected = spreadSelected,
                    onSelectReading = { spread, fromNoteRoute ->
                        val tap = readerChoiceAfterRailTap(ReaderChoice(marginPaneOpen, spreadSelected), spread, fromNoteRoute)
                        // 机をしまう操作は ✎ と同じ扱い — 書いているつもりを落とし、並べ読みも終える（→ features/margin_pane.md §5.4）。
                        if (tap.closesDesk) {
                            memoFocusIntent = false
                            viewModel.closeSideReading()
                            viewModel.setFolderContentsPlace(FolderContentsPlace.Closed)
                        }
                        viewModel.setMarginPaneOpen(tap.choice.paneOpen)
                        viewModel.setSpreadSelected(tap.choice.spreadSelected)
                    },
                    onReaderRegion = { readerRegion = it },
                    memoSheetShown = uiState.isMarginMemoSheetVisible
                ) { modifier ->
                    NavHost(
                        navController = navController,
                        startDestination = "note",
                        modifier = modifier
                    ) {
                        composable("note") {
                            NoteReaderTab(
                                uiState = uiState,
                                sectionModel = sectionModel,
                                imageLoader = viewModel.imageLoader,
                                imageMeasurements = noteImageMeasurements,
                                onSelectVault = { openVault.launch(null) },
                                onRandomNote = {
                                    if (viewModel.vaultUri != null) {
                                        openNoteFromTop(bodyPosition, { leaveNote(bodyPosition) }) { viewModel.loadRandomNote(contentResolver) }
                                    } else {
                                        openVault.launch(null)
                                    }
                                },
                                onRequestSectionSummary = { section -> viewModel.requestSectionSummary(section) },
                                onRequestAllSectionSummaries = { section, quietly -> viewModel.requestAllSectionSummaries(section, quietly) },
                                onStopAllSectionSummaries = { viewModel.stopAllSectionSummaries() },
                                onSummaryFaceSectionChange = { section -> viewModel.onSummaryFaceSectionChanged(section) },
                                onAcknowledgeSectionSummaryNotice = { requestId -> viewModel.acknowledgeSectionSummaryNotice(requestId) },
                                onRetrySectionSummary = { section -> viewModel.retrySectionSummary(section) },
                                onCancelSectionSummary = { section -> viewModel.cancelSectionSummary(section) },
                                noteListState = noteListState,
                                bodyPosition = bodyPosition,
                                onOpenBooklet = {
                                    // 冊子へ入る前に束を作り始める。ここでは記録もAIも動かない。
                                    viewModel.openBooklet(contentResolver)
                                    navController.navigate("booklet") {
                                        // 冊子から開いたノートで押し直した場合に冊子が二重に積まれる
                                        // のを防ぐ。スタックに無ければ何も起きない。
                                        popUpTo("booklet") { inclusive = true }
                                        launchSingleTop = true
                                    }
                                },
                                onEnterFullscreen = {
                                    // 進入前から表示中のSnackbarはHostが全画面でも描画し続けるため消す。
                                    snackbarHostState.currentSnackbarData?.dismiss()
                                    // ⛶連打での多重pushを防ぐ。
                                    navController.navigate("note_fullscreen") { launchSingleTop = true }
                                },
                                onReadingProgress = { blockIndex, blockFraction, totalBlocks, sectionTitle ->
                                    viewModel.reportReadingProgress(blockIndex, blockFraction, totalBlocks, sectionTitle)
                                },
                                onOpenMarginMemo = { viewModel.openMarginMemoSheet() },
                                onLoadMarginMemoForPane = { viewModel.loadMarginMemoForPane() },
                                marginPaneOpen = marginPaneOpen,
                                onSetMarginPaneOpen = { open -> viewModel.setMarginPaneOpen(open) },
                                expandedWidth = expandedWidth,
                                foldInfo = foldInfo,
                                readerWindow = readerWindow,
                                spreadSelected = spreadSelected,
                                onSelectSpread = { viewModel.setSpreadSelected(it) },
                                onMarginPaneVisibleChange = { notePaneVisible = it },
                                onDeskBarShownChange = { noteBarShown = it },
                                deskBarHideRequest = noteBarHideRequest,
                                memoDraft = viewModel.marginMemoDraft((uiState.noteState as? NoteState.Success)?.targetUri),
                                onEditMarginMemo = { text, section, seen -> viewModel.editMarginMemo(text, section, seen) },
                                onQuoteMarginMemo = { selection, section, model ->
                                    viewModel.quoteMarginMemo(selection.text, selection.source, selection.hint, section, model)
                                },
                                quoteActions = marginQuoteActions,
                                onSubmitMarginMemo = { section -> viewModel.submitMarginMemo(section) },
                                onDeleteMarginMemo = { viewModel.deleteMarginMemo(it) },
                                onDismissMarginMemo = { viewModel.dismissMarginMemoSheet() },
                                memoFocusIntent = memoFocusIntent,
                                onMemoFocusIntentChange = { memoFocusIntent = it },
                                onDismissReadingTrace = { viewModel.dismissReadingTraceCard() },
                                sideReadingBlocks = sideReadingBlocks,
                                onOpenSideReading = { note -> viewModel.openSideReading(contentResolver, note) },
                                onCloseSideReading = { viewModel.closeSideReading() },
                                onShowSideFace = { face -> viewModel.showSideFace(face) },
                                onBesideShownChange = { note -> viewModel.reportBesideShown(note) },
                                onResolveBesideNote = { beside -> viewModel.resolveBesideNote(beside) },
                                // 関連タブと同じ経路で開く。ノートタブの中なので画面は移らない。
                                onOpenNote = { note ->
                                    leaveNote(bodyPosition)
                                    viewModel.openNote(contentResolver, note)
                                },
                                returnPoint = noteReturn.point,
                                onReturnToNote = returnToNote,
                                bookletNext = noteReturn.bookletNext,
                                onResolveNoteLink = { link -> viewModel.resolveNoteLink(link) },
                                onResolveSideNoteLink = { link, sideNote -> viewModel.resolveSideNoteLink(link, sideNote) },
                                contentsPlace = folderContentsPlace,
                                onContentsPlaceChange = { viewModel.setFolderContentsPlace(it) },
                                onFindContents = findContents,
                                onHasContents = hasContents
                            )
                        }

                        composable("booklet") {
                            // プロセス復元で冊子ルートだけ戻り、束（メモリ上）が消えている場合は
                            // 空の冊子を見せずにノートタブへ返す（→ booklet_mode §10 の境界条件）。
                            val hasBundle = uiState.bookletState !is BookletState.Idle
                            LaunchedEffect(hasBundle) {
                                if (!hasBundle) navController.popBackStack()
                            }
                            DisposableEffect(Unit) {
                                // **冊子を眺めている時間は読書時間に入れない。** ルート遷移では
                                // Activity が onStop しないので、ここで止めないと直前のノートの
                                // 読書時間が冊子の滞在分だけ伸びる（→ booklet_mode 判断3）。
                                viewModel.pauseReadingTrace(ReadingPauseReason.Booklet)
                                // 読込中にバックで戻ってきた場合、その要求をここで捨てる。
                                // 冊子が前面のまま痕跡・履歴・AIが始まるのを防ぐ。
                                viewModel.cancelBookletRead()
                                onDispose { viewModel.resumeReadingTrace(ReadingPauseReason.Booklet) }
                            }
                            BookletScreen(
                                state = uiState.bookletState,
                                // 索引Aは状態から**そのまま**渡す。冊子側で引くのは `ref` だけで、
                                // 走査も保存ストアの読み出しも起こさない（→ 判断17）。
                                noteFields = uiState.noteFields,
                                onPageSettled = { page -> viewModel.onBookletPageSettled(page) },
                                onRead = { entry ->
                                    // 先頭から開くことは openFromBooklet が保証する。
                                    // **navigateToTab を使わない** — popUpTo(startDestination) が
                                    // 冊子ルートごと畳んでしまい、戻れなくなる
                                    // （→ features/booklet_mode.md 判断8）。
                                    openFromBooklet(
                                        position = bodyPosition,
                                        leaving = { leaveNote(bodyPosition) },
                                        open = { viewModel.openBookletEntry(contentResolver, entry) },
                                        navigateToNote = { navController.navigate("note") }
                                    )
                                },
                                // **引く束だけを作り直す。** `openBooklet` を使うと種を取り直し、
                                // 冊子の中で読んだノートへ黙ってすり替わる（→ 判断12）。
                                onDrawAgain = { viewModel.drawBookletAgain(contentResolver) },
                                onModeChange = { mode -> viewModel.setBookletMode(mode) },
                                onExit = { navController.popBackStack() }
                            )
                        }

                        composable("note_fullscreen") {
                            FullscreenNoteScreen(
                                uiState = uiState,
                                sectionModel = sectionModel,
                                imageLoader = viewModel.imageLoader,
                                imageMeasurements = noteImageMeasurements,
                                tabListState = noteListState,
                                tabPosition = bodyPosition,
                                onExit = { navController.popBackStack() },
                                onOpenMarginMemo = { viewModel.openMarginMemoSheet() },
                                onDismissMarginMemo = { viewModel.dismissMarginMemoSheet() },
                                memoDraft = viewModel.marginMemoDraft((uiState.noteState as? NoteState.Success)?.targetUri),
                                onEditMarginMemo = { text, section, seen -> viewModel.editMarginMemo(text, section, seen) },
                                onQuoteMarginMemo = { selection, section, model ->
                                    viewModel.quoteMarginMemo(selection.text, selection.source, selection.hint, section, model)
                                },
                                quoteActions = marginQuoteActions,
                                onSubmitMarginMemo = { section -> viewModel.submitMarginMemo(section) },
                                onDeleteMarginMemo = { viewModel.deleteMarginMemo(it) },
                                memoFocusIntent = memoFocusIntent,
                                onMemoFocusIntentChange = { memoFocusIntent = it },
                                onReadingProgress = { blockIndex, blockFraction, totalBlocks, sectionTitle ->
                                    viewModel.reportReadingProgress(blockIndex, blockFraction, totalBlocks, sectionTitle)
                                },
                                // リンク先は全画面のまま今のノートとして開く（→ features/note_links.md §5）。
                                onOpenNote = { note, from ->
                                    leaveNote(from)
                                    viewModel.openNote(contentResolver, note)
                                },
                                returnPoint = noteReturn.point,
                                onReturnToNote = returnToNote,
                                onResolveNoteLink = { link -> viewModel.resolveNoteLink(link) },
                                onFindContents = findContents
                            )
                        }

                        composable("search") {
                            LaunchedEffect(uiState.vaultSelected) {
                                if (uiState.vaultSelected) viewModel.openExplore(contentResolver)
                            }
                            SearchTab(
                                uiState = uiState,
                                query = viewModel.exploreQuery,
                                onSelectFolder = { folder -> viewModel.selectSearchFolder(folder) },
                                onSearchTitle = { q -> viewModel.searchTitle(q) },
                                onSearch = { q -> viewModel.searchByKeyword(contentResolver, q) },
                                onSearchWholeVault = { q -> viewModel.searchWholeVault(contentResolver, q) },
                                onStopSearch = { viewModel.stopSearch() },
                                onOpenNote = { note ->
                                    openNoteFromTop(bodyPosition, { leaveNote(bodyPosition) }) { viewModel.openNote(contentResolver, note) }
                                    navController.navigateToTab(AppDestination.Note)
                                }
                            )
                        }

                        composable("related") {
                            RelatedTab(
                                uiState = uiState,
                                onOpenNote = { note ->
                                    openNoteFromTop(bodyPosition, { leaveNote(bodyPosition) }) { viewModel.openNote(contentResolver, note) }
                                    navController.navigateToTab(AppDestination.Note)
                                },
                                onOpenBacklink = { row ->
                                    val start = PendingNoteStart(
                                        noteUri = row.note.ref.value,
                                        block = 0,
                                        heading = row.sectionHeading,
                                        headingOccurrence = row.sectionHeadingOccurrence
                                    )
                                    openNoteAt(start, startNoteFromTab, { leaveNote(bodyPosition) }) { viewModel.openNote(contentResolver, row.note) }
                                    navController.navigateToTab(AppDestination.Note)
                                }
                            )
                        }

                        composable("ai") {
                            AiTab(
                                uiState = uiState,
                                onStartDistill = { viewModel.startDistill() },
                                onDownloadDistillModel = { viewModel.downloadDistillModel() },
                                onToggleDistillCandidate = { id -> viewModel.toggleDistillCandidate(id) },
                                onOpenDistillRangeSheet = { id -> viewModel.openDistillRangeSheet(id) },
                                onCloseDistillRangeSheet = { viewModel.closeDistillRangeSheet() },
                                onSelectDistillRange = { id, preset -> viewModel.applyDistillRange(id, preset) },
                                onDragDistillRangeEdge = { id, edge, offset, from ->
                                    viewModel.dragDistillRangeEdge(id, edge, offset, from)
                                },
                                onNudgeDistillRangeEdge = { id, move -> viewModel.nudgeDistillRangeEdge(id, move) },
                                onSaveDistill = { viewModel.saveDistillSelection() },
                                onStopDistill = { viewModel.stopDistill() },
                                onRetryDistill = { viewModel.retryDistill() },
                                onDismissDistill = { viewModel.dismissDistillResult() },
                                onKeepCurrentRecovery = { viewModel.keepCurrentAfterDistillRecovery() },
                                onRestoreOriginal = { viewModel.restoreDistillOriginal() },
                                onExportOriginal = { exportDistillOriginal.launch("distill_original.md") },
                                onLoadCrystals = { viewModel.loadCrystals() },
                                onOpenCrystalList = { navController.navigate("crystal_list") }
                            )
                        }

                        composable("crystal_list") {
                            val knownNotes by viewModel.knownNotes.collectAsStateWithLifecycle()
                            CrystalListScreen(
                                state = uiState.crystalLog,
                                knownNotes = knownNotes,
                                noteFields = uiState.noteFields,
                                justFormed = uiState.crystalJustFormed,
                                onLoad = { viewModel.openCrystalList(contentResolver) },
                                onFormationShown = viewModel::markCrystalFormationShown,
                                onOpenSource = { path ->
                                    openNoteFromTop(bodyPosition, { leaveNote(bodyPosition) }) { viewModel.openCrystalSource(contentResolver, path) }
                                    navController.navigateToTab(AppDestination.Note)
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("options") {
                            OptionsScreen(
                                vaultSelected = uiState.vaultSelected,
                                darkTheme = darkTheme,
                                notePaperAging = notePaperAging,
                                accent = accent,
                                onSelectVault = { openVault.launch(null) },
                                onManageData = { navController.navigate("data_management") },
                                onToggleDarkTheme = { enabled ->
                                    applyThemeToWindow(enabled)
                                    viewModel.setDarkTheme(enabled)
                                },
                                onSelectAccent = viewModel::setAccent,
                                onToggleNotePaperAging = { enabled ->
                                    viewModel.setNotePaperAging(enabled)
                                }
                            )
                        }

                        composable("data_management") {
                            DataManagementScreen(
                                state = uiState.readingTraceBackupState,
                                vaultSelected = uiState.vaultSelected,
                                onExport = {
                                    exportReadingTraces.launch(
                                        readingTraceBackupFileName(System.currentTimeMillis())
                                    )
                                },
                                onImport = { importReadingTraces.launch(arrayOf("*/*")) },
                                onApplyImport = { viewModel.applyReadingTraceImport() },
                                onCancel = { viewModel.cancelReadingTraceBackup() },
                                onDismiss = { viewModel.dismissReadingTraceBackup() },
                                onManageReadingTraces = {
                                    navController.navigate("reading_trace_cleanup")
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable("reading_trace_cleanup") {
                            ReadingTraceCleanupScreen(
                                state = uiState.readingTraceCleanupState,
                                onLoad = { viewModel.assessReadingTraceOrphans() },
                                onDelete = { key -> viewModel.deleteReadingTrace(key) },
                                onBack = { navController.popBackStack() }
                            )
                        }

                    }
                }
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideStatusBar()
    }

    // 背面から戻ったら読書時間の計測を再開する。背面にいた時間を積算しないことで、
    // 「少し読んで放置し、戻ってすぐ離れた」が訪問条件（10秒）を満たさないようにする。
    override fun onStart() {
        super.onStart()
        viewModel.resumeReadingTrace(ReadingPauseReason.AppBackground)
        // onCreate の中では端末がまだこの Activity を見つけられず、Android 12 の初版は登録を黙って捨てる。
        rememberSplashTheme(viewModel.darkTheme.value)
    }

    // ノートを表示したままホームへ戻った読書を取りこぼさないため、背面に回る時点で
    // 読書痕跡を確定させる。セッションは残るので、復帰して読み進めれば同じ訪問が
    // 更新される（背面化のたびに閲覧回数が増えない）。
    // ノート切替時の確定は ViewModel 側（cancelNoteScopedJobs）が担う。
    override fun onStop() {
        super.onStop()
        viewModel.pauseReadingTrace(ReadingPauseReason.AppBackground)
    }

    /**
     * 窓の地と、次の起動の1枚の明暗をそろえる。明暗を替える操作の中で呼ぶ（開くときは窓の地を onCreate、登録を onStart で行う）。
     * 再コンポーズを待って渡すと、渡す前にプロセスが終わったとき次の起動の1枚だけが前の明暗になる。
     */
    private fun applyThemeToWindow(dark: Boolean) {
        rememberSplashTheme(dark)
        paintWindowGround(dark)
    }

    /**
     * 次の起動で端末が出す1枚の明暗を、アプリの設定に合わせて前もって渡す。端末はアプリが設定を読む前に1枚を出すため。
     * 渡したテーマは端末が覚える。Android 11 以前には仕組みが無く、いつもライトになる。
     */
    private fun rememberSplashTheme(dark: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
        splashScreen.setSplashScreenTheme(if (dark) R.style.Theme_Vigilith_Starting_Night else R.style.Theme_Vigilith_Starting)
    }

    /** 窓の地。テーマの XML はライトの1色しか持てないので、ダークのときはここで塗り替える。Compose が描く前の一瞬と、窓を広げる途中に出る。 */
    private fun paintWindowGround(dark: Boolean) {
        val color = getColor(if (dark) R.color.splash_ground_dark else R.color.splash_ground_light)
        window.setBackgroundDrawable(color.toDrawable())
    }

    private fun hideStatusBar() {
        WindowCompat.getInsetsController(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.statusBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
    }

    /**
     * 下のシステムバーの帯を透明にし、記号の明暗をアプリの地に合わせる（→ [darkNavigationBarIcons]）。
     * 帯の色まで渡すのは、Android 8〜9 では既定の帯の色も OS の明暗から決まるため。
     */
    @Composable
    private fun NavigationBarIcons(dark: Boolean) {
        LaunchedEffect(dark) {
            val transparent = android.graphics.Color.TRANSPARENT
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(transparent),
                navigationBarStyle = if (dark) SystemBarStyle.light(transparent, transparent) else SystemBarStyle.dark(transparent)
            )
        }
    }
}
