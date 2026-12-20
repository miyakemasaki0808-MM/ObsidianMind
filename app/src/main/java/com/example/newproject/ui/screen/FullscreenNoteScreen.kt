package com.example.newproject.ui.screen

import com.example.newproject.ui.AppScaffold
import com.example.newproject.ui.component.IconPill
import com.example.newproject.ui.component.IconPillLook
import com.example.newproject.ui.component.NoteContentPanel
import com.example.newproject.ui.markdown.QuoteSelection
import com.example.newproject.ui.markdown.EndSpace
import com.example.newproject.ui.markdown.rememberEndSpace
import com.example.newproject.ui.markdown.NoteImageLoader
import com.example.newproject.ui.markdown.NoteImageMeasurements
import com.example.newproject.ui.markdown.SkippedImageMeasurement
import com.example.newproject.ui.component.ReadingProgressReporter
import android.app.Activity
import android.widget.Toast
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.example.newproject.domain.isQuotable
import com.example.newproject.domain.NoteLink
import com.example.newproject.domain.NoteLinkResolution
import com.example.newproject.domain.FolderContents
import com.example.newproject.model.DocumentRef
import com.example.newproject.model.RelatedNote
import com.example.newproject.model.state.NoteState
import com.example.newproject.model.NoteUiState
import com.example.newproject.model.MarginMemo
import com.example.newproject.model.MemoPassage
import com.example.newproject.model.SectionRef
import com.example.newproject.model.state.MarginMemoDraft
import com.example.newproject.domain.markdown.NoteSectionModel
import com.example.newproject.ui.theme.AccentGlass
import com.example.newproject.ui.theme.OnVibrant
import com.example.newproject.ui.theme.notePaperColor
import kotlin.math.roundToInt
import androidx.compose.material3.Icon
import com.example.newproject.ui.component.rememberReadingHold
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.newproject.ui.icon.AppIcons

// ---------------------------------------------------------------------------
// 全画面ノート（独立ルート note_fullscreen）
// バー/レールの外側に出すため AppScaffold の非タブルートとして表示する。
// ---------------------------------------------------------------------------

/**
 * 全画面のノート読書画面。
 * - 進入中はシステムバー（ナビ＋ステータス）を隠し、離脱時はナビバーのみ復元する
 *   （ステータスバーはアプリ全体仕様どおり隠したまま）。
 * - 背景はノートページ色で全ブリードし、紙は浮かせない。本文の列は本文の紙と同じ最大幅（`MarkdownBodyStyle.ColumnMaxWidth`）で中央に置く。
 * - タブ側の [tabListState] から開始位置を継承し、離脱時に書き戻す。
 */
@Composable
internal fun FullscreenNoteScreen(
    uiState: NoteUiState,
    /** タブ側と同じパース結果を受け取る。進入のたびに解析し直さないための共有（→ NoteSectionController）。 */
    sectionModel: NoteSectionModel?,
    imageLoader: NoteImageLoader?,
    /** 画像の寸法を通常表示と全画面で共有する（→ NoteImageMeasurements）。 */
    imageMeasurements: NoteImageMeasurements?,
    tabListState: LazyListState,
    /** タブ側の本文の位置を書く口。戻るときの書き戻しはここを通す（→ [BodyPosition]）。 */
    tabPosition: BodyPosition = remember(tabListState) { BodyPosition(tabListState) },
    onExit: () -> Unit,
    /** シートを出す。読み込み済みなら読み直さない。 */
    onOpenMarginMemo: () -> Unit,
    onDismissMarginMemo: () -> Unit,
    /** このノートの余白メモの書きかけ。通常画面と同じ一組（→ features/margin_pane.md §6.1）。 */
    memoDraft: MarginMemoDraft,
    onEditMarginMemo: (text: String, bodySection: SectionRef?, seenAtStart: MemoPassage.Seen?) -> Unit,
    /** 本文の選択メニューの「引用して書く」。[model] は選んだ本文の解析結果（→ features/margin_quote.md §5.2）。 */
    onQuoteMarginMemo: (selection: QuoteSelection, bodySection: SectionRef?, model: NoteSectionModel) -> Unit,
    /** 書きかけに付けた引用の欄の操作（✕・付ける場で候補を選ぶ）。 */
    quoteActions: DraftQuoteActions = DraftQuoteActions.None,
    onSubmitMarginMemo: (bodySection: SectionRef?) -> Unit,
    onDeleteMarginMemo: (MarginMemo) -> Unit,
    /** 入力欄で書いているつもりか。通常画面と共有する（戻った先の面へフォーカスを引き継ぐ）。 */
    memoFocusIntent: Boolean,
    onMemoFocusIntentChange: (Boolean) -> Unit,
    onReadingProgress: (blockIndex: Int, blockFraction: Float, totalBlocks: Int, sectionTitle: String?) -> Unit,
    /** リンク先を今のノートとして開く（関連タブと同じ経路）。全画面のまま続ける。 */
    onOpenNote: (RelatedNote) -> Unit,
    /** 本文のリンクを今の走査結果から引く（→ features/note_links.md）。 */
    onResolveNoteLink: (NoteLink) -> NoteLinkResolution,
    /** 今のノートのまとまり（→ features/folder_contents.md）。無ければ null で、「目次へ戻る」は普通のリンクとして開く。 */
    onFindContents: (DocumentRef) -> FolderContents? = { null }
) {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val activity = context.findActivity()
        val controller = activity?.let {
            WindowCompat.getInsetsController(it.window, it.window.decorView)
        }
        controller?.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            // ステータスバーは隠したまま、ナビゲーションバーだけ戻す。
            controller?.show(WindowInsetsCompat.Type.navigationBars())
        }
    }

    // 遷移アニメーション中は通常タブと全画面が同時にコンポーズされ、同一 LazyListState を
    // 2つの LazyColumn に装着すると例外になる。全画面は専用stateを持ち、開いた時点で
    // タブ側の位置から開始し、離脱時にタブ側へ書き戻すことでスクロール位置を継承する。
    val listState = rememberLazyListState(
        tabListState.firstVisibleItemIndex,
        tabListState.firstVisibleItemScrollOffset
    )
    val endSpace = rememberCarriedEndSpace(tabPosition, listState)
    // 閉じ始めた。**閉じる遷移の間もこの画面は組まれている**ので、ここからはシートを出さず、フォーカスも取りにいかない。
    // 取りにいくと戻った先の面とフォーカスを奪い合い、外れたことを「書くのをやめた」と読んでしまう。
    var leaving by remember { mutableStateOf(false) }
    val leaveWith: (() -> Unit) -> Unit = { action ->
        leaving = true
        // **書いていなければシートはしまう。** 書いている途中なら、戻った先で出せる面へ引き継ぐ
        // （窓が切り替わったときと同じ規則 → features/margin_pane.md §5.4）。
        if (memoDraft.text.isEmpty() && !memoFocusIntent) onDismissMarginMemo()
        // 閉じる処理(action)は必ず即実行する。以前は suspend の scrollToItem の完了後に
        // action を呼んでいたが（フリング中の書き戻し消失を防ぐ狙い）、Fold開閉による
        // Activity再生成後などに tabListState 側の coroutine が完了せず、✕もバックも
        // 無反応で全画面を解除できなくなった。非suspendの requestScrollToItem で保留位置を
        // 積むだけにし、書き戻しをベストエフォート化して閉じる導線から切り離す
        // （pop でルートが破棄されてもキャンセルの影響を受けない）。
        tabPosition.takeOver(listState, endSpace)
        action()
    }
    // システムバックでもスクロール位置を書き戻してから閉じる。シートが出ている間はシートの側が先に受ける。
    BackHandler { leaveWith(onExit) }

    // 通常表示で依頼された「飛び越した画像」の測定を、全画面でも引き継いで測る（→ NoteImageMeasurements）。
    SkippedImageMeasurement(sectionModel, imageLoader, imageMeasurements)

    // 面の節は全画面の本文についていく。通常画面と同じ規則で作る。
    // 全画面の一覧は全画面だけのもの。口も全画面の中で作る。
    val position = remember(listState) { BodyPosition(listState, endSpace) }
    val face = rememberMarginFaceInputs(sectionModel, position, uiState.marginMemoState, imageMeasurements)

    // 本文のリンク（→ features/note_links.md）。**全画面は面が1つなので、リンク先は今のノートとして開く**（→ noteLinkActionFor）。
    val showNotice: (String) -> Unit = { text -> Toast.makeText(context, text, Toast.LENGTH_SHORT).show() }
    val currentNoteUri = (uiState.noteState as? NoteState.Success)?.targetUri
    val startNote = rememberNoteStart(position, currentNoteUri, uiState.noteState is NoteState.Loading, sectionModel, imageMeasurements) { heading ->
        showNotice(noteLinkHeadingMissingText(heading, opened = true))
    }
    val coroutineScope = rememberCoroutineScope()
    // 配下だけの目次。**全画面の間だけのシート**で、机に出している目次とは別に持つ。
    val contentsClosing = remember { SheetClosing() }
    var contentsOpen by rememberSaveable(stateSaver = contentsClosing.openSaver()) { mutableStateOf(false) }
    val contents = rememberShownContents(if (contentsOpen) FolderContentsPlace.Sheet else FolderContentsPlace.Closed, currentNoteUri, onFindContents) { contentsOpen = false }
    val openLink: (NoteLink) -> Unit = { link ->
        if (link.returnsToContents && currentNoteUri != null && onFindContents(DocumentRef(currentNoteUri)) != null) {
            onMemoFocusIntentChange(false)
            if (uiState.isMarginMemoSheetVisible) onDismissMarginMemo()
            contentsOpen = true
        } else when (val action = noteLinkActionFor(onResolveNoteLink(link), canShowSupporting = false)) {
            is NoteLinkAction.ScrollCurrent -> {
                val target = currentNoteScrollTarget(sectionModel?.blocks, action.heading)
                if (target == null) {
                    action.heading?.let { showNotice(noteLinkHeadingMissingText(it, opened = false)) }
                } else {
                    position.placeAtTop(target)
                    imageMeasurements?.requestSkippedMeasurement(target)
                }
            }
            is NoteLinkAction.Open -> {
                onOpenNote(action.note)
                startNote(PendingNoteStart(action.note.ref.value, block = 0, heading = action.heading))
            }
            is NoteLinkAction.Notice -> showNotice(action.text)
        }
    }
    val sheetShown = uiState.isMarginMemoSheetVisible && !leaving
    val density = LocalDensity.current
    val keyboardInsets = WindowInsets.ime
    val readingHold = rememberReadingHold(
        listState = listState,
        covered = sheetShown || contents != null,
        coveredNow = remember(keyboardInsets, density) { { keyboardInsets.getBottom(density) > 0 } },
        request = { position.lastRequest.request },
        onReturn = position::returnTo
    )
    // 全画面でも読んだ位置を報告する。全画面は専用の listState を持つため、
    // ここで報告しないと「全画面で読み進めてそのままアプリを離れた」分が記録から漏れる。
    ReadingProgressReporter(sectionModel, listState, imageMeasurements, readingHold, onReadingProgress = onReadingProgress)
    // ✎ を指で動かした位置。キーボードの間は隠すだけなので、外で持って忘れない。
    var memoButtonOffset by remember { mutableStateOf(Offset.Zero) }
    val keyboardShown = keyboardInsets.getBottom(density) > 0
    val dismissSheet: () -> Unit = {
        onMemoFocusIntentChange(false)
        onDismissMarginMemo()
    }
    // 本文の選択メニューの「引用して書く」（→ features/margin_quote.md §5.1）。全画面では全画面の上のシートを出し、入力欄へフォーカスを送る。
    val quoteFromBody: ((QuoteSelection) -> Unit)? = sectionModel?.let { model ->
        { selection ->
            if (isQuotable(selection.text)) {
                if (!sheetShown) onOpenMarginMemo()
                onMemoFocusIntentChange(true)
                onQuoteMarginMemo(selection, face.bodySection, model)
            }
        }
    }

    // 全画面はパネルが画面いっぱいに広がるので、下地も同じ紙の色にする。
    // ここだけ Panel のままだと、縁に現行色の額縁が残る。
    Box(modifier = Modifier.fillMaxSize().background(notePaperColor(uiState.notePaperTone)).imePadding()) {
        // **全画面のシートは書くための面で、要約の行を出さない。** 要約は全画面に入る前のおさらい
        // （→ features/note_fullscreen.md）。見出しの印も出さない — 全画面は本文以外を消す面である。
        @OptIn(ExperimentalMaterial3Api::class)
        MarginMemoSheetHost(
            visible = sheetShown,
            expandRequested = false,
            onDismiss = dismissSheet,
            sheet = { frame ->
                MarginMemoSheetContent(
                    state = uiState.marginMemoState,
                    draft = memoDraft,
                    section = face.bodySection,
                    hasHeadings = sectionModel?.hasHeadings ?: false,
                    onJumpToSection = face.jumpToSection,
                    arranged = face.arranged,
                    onJumpToBlock = face.jumpToBlock,
                    quoteCandidates = face.quoteCandidates,
                    quoteActions = quoteActions,
                    onEdit = { text -> onEditMarginMemo(text, face.bodySection, face.seenAtStart) },
                    onSubmit = { onSubmitMarginMemo(face.bodySection) },
                    onDelete = onDeleteMarginMemo,
                    asSheet = true,
                    sheetFrame = frame,
                    // 上端の「閉じる」は出さない。✎ が同じ位置でしまう口を兼ねる。
                    focusIntent = memoFocusIntent,
                    onFocusIntentChange = onMemoFocusIntentChange,
                    active = sheetShown,
                    previousReadingAt = face.previousReadingAt
                )
            }
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                NoteContentPanel(
                    uiState = uiState,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxSize()
                        .safeDrawingPadding(),
                    listState = listState,
                    precomputedBlocks = sectionModel?.blocks,
                    imageLoader = imageLoader,
                    imageMeasurements = imageMeasurements,
                    onLink = openLink,
                    onQuote = quoteFromBody,
                    endSpace = position.endSpace,
                    floating = false,
                    // 今のノートの相対パスは、結晶の絞り込みと同じくノートを開いて確定した値を読む（ノート単位で消える）。
                    tags = sectionModel?.tags.orEmpty(),
                    formParts = sectionModel?.formParts.orEmpty()
                )
                IconPill(
                    icon = AppIcons.Close,
                    contentDescription = "全画面表示を閉じる",
                    modifier = Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(4.dp),
                    // 紙の上に浮くので、紙と同じ明るさの面にしない。
                    look = IconPillLook.Solid
                ) { leaveWith(onExit) }
            }
        }
        if (contents != null && !leaving) {
            FolderContentsSheet(
                shown = contents,
                onOpen = { note ->
                    onOpenNote(note)
                    startNote(PendingNoteStart(note.ref.value, block = 0))
                },
                onDismiss = { contentsOpen = false },
                closing = contentsClosing,
                hiddenBars = WindowInsetsCompat.Type.systemBars()
            )
        }
        // **全画面に置く入口は書くためのものだけ。** ✎ の規則は通常画面と同じで、出ている面をしまうか、シートを出す。
        // 本文の領域ではなく画面に付け、シートより手前に描く — シートが出ても押した位置に残り、指を動かさずにしまえる。
        // キーボードの間は隠す。真上に浮くと入力欄や「置く」に重なる。
        if (!keyboardShown) {
            FullscreenMemoButton(
                icon = fullscreenMemoIcon(sheetShown),
                description = fullscreenMemoDescription(sheetShown),
                offset = memoButtonOffset,
                onDrag = { dragAmount -> memoButtonOffset += dragAmount },
                onTap = { if (sheetShown) dismissSheet() else onOpenMarginMemo() }
            )
        }
    }
}

/**
 * 全画面の ✎。通常FABの立体グラスは使わず小さなフラット円にする。
 * **指で動かせる** — 本文の右下に固定すると、その位置の文字を隠し続ける。
 */
@Composable
private fun BoxScope.FullscreenMemoButton(
    icon: ImageVector,
    description: String,
    offset: Offset,
    onDrag: (Offset) -> Unit,
    onTap: () -> Unit
) {
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnTap by rememberUpdatedState(onTap)
    Box(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .offset { IntOffset(offset.x.roundToInt(), offset.y.roundToInt()) }
            .safeDrawingPadding()
            .padding(end = 20.dp, bottom = 20.dp)
            .size(48.dp)
            .clip(CircleShape)
            .background(AccentGlass)
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    currentOnDrag(dragAmount)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onTap = { currentOnTap() })
            }
            // pointerInput はSemanticsを持たないため、スクリーンリーダー用に明示する。
            .clearAndSetSemantics {
                contentDescription = description
                role = Role.Button
                onClick { currentOnTap(); true }
            },
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = OnVibrant, modifier = Modifier.size(22.dp))
    }
}

internal fun Context.findActivity(): Activity? {
    var ctx: Context = this
    while (ctx is ContextWrapper) {
        if (ctx is Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

/**
 * 全画面の一覧の末尾の余白。**通常の画面の位置を成り立たせていた余白を引き継ぐ** — 位置だけを引き継ぐと末尾の上限で前の節が戻る。
 * 窓が違うので、見出しを置いていたなら全画面で置き直す（→ [EndSpace.restore]）。戻るときは [BodyPosition.takeOver] で返す。
 */
@Composable
internal fun rememberCarriedEndSpace(from: BodyPosition, listState: LazyListState): EndSpace =
    rememberEndSpace(listState) { EndSpace().apply { restore(from.endSpace.snapshot(from.listState)) } }
