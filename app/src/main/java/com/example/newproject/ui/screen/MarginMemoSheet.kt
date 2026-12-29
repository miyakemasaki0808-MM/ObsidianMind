package com.example.newproject.ui.screen

import com.example.newproject.ui.component.ConfirmDialog
import com.example.newproject.ui.component.FocusCircle
import androidx.compose.foundation.indication
import com.example.newproject.ui.component.SheetGrip
import com.example.newproject.ui.component.SheetTopShape
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.example.newproject.ui.component.pressShrink
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.draw.clipToBounds
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.BottomSheetScaffold
import com.example.newproject.ui.component.AppButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.ui.unit.LayoutDirection
import com.example.newproject.model.state.DraftQuote
import com.example.newproject.model.QuoteContext
import com.example.newproject.domain.markdown.NoteSectionModel
import com.example.newproject.domain.quoteKey
import com.example.newproject.domain.QuoteCandidate
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.SheetState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.example.newproject.ui.component.AppTextButton
import androidx.compose.material3.rememberBottomSheetScaffoldState
import androidx.compose.material3.rememberStandardBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newproject.domain.ArrangedMemos
import com.example.newproject.domain.MemoPlacement
import com.example.newproject.domain.MemoSectionMatch
import com.example.newproject.domain.MemoSendAction
import com.example.newproject.domain.isMemoOverSoftLimit
import com.example.newproject.domain.sendAction
import com.example.newproject.model.MarginMemo
import com.example.newproject.model.MemoPassage
import com.example.newproject.model.RelatedNote
import com.example.newproject.model.SectionRef
import com.example.newproject.model.state.MarginMemoDraft
import com.example.newproject.model.state.MarginMemoState
import com.example.newproject.model.state.MemoSaveStatus
import com.example.newproject.model.state.BacklinkRow
import com.example.newproject.model.state.RebuttalSentence
import com.example.newproject.ui.component.FoldRow
import com.example.newproject.ui.component.accentButtonColors
import com.example.newproject.ui.theme.AccentText
import com.example.newproject.ui.theme.DangerAction
import com.example.newproject.ui.theme.OnSurface
import com.example.newproject.ui.theme.OnSurfaceFaint
import com.example.newproject.ui.theme.OnSurfaceMuted
import com.example.newproject.ui.theme.Panel
import com.example.newproject.ui.theme.PanelChip
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.material3.Icon
import com.example.newproject.ui.icon.AppIcons

/**
 * 余白メモのシートを、本文と**併存させて**出す器（→ features/margin_pane.md §5.5）。[body] は本文側。
 *
 * **暗幕を出さない。** `ModalBottomSheet` は暗幕を透明にしても背後の本文を触らせないので、主画面と併存する
 * `BottomSheetScaffold` を使う。書いていない間は半分の高さで止め、本文をスクロールできるまま残す。
 * 半分は**今の領域の**半分 — キーボードを避けた領域に置くので、キーボードが出ると一緒に低くなる。
 *
 * **ルートを増やさない。** 結果が長くも遅くもないので、専用画面にすると「読む → 書く → 戻る」の往復が重くなる。
 * **置いても閉じない。** 続けて書けることがこの機能の要点。
 *
 * 戻る操作は内側から順に閉じる。キーボード（IME が先に閉じる）、画面いっぱいなら半分へ、半分なら閉じる。
 * **下へ払うときも同じ順にする。** 書いている間はシートを払わせず、つまみを下へ引いたらキーボードだけを閉じる（→ [SheetHandle]）。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MarginMemoSheetHost(
    visible: Boolean,
    /** 目的のメモまで送る依頼が来ている。メモが半分の外にあることがあるので、出せるなら画面いっぱいにする。 */
    expandRequested: Boolean,
    onDismiss: () -> Unit,
    /** シートの中身。器の見えている高さを [SheetFrame] で受け取る。 */
    sheet: @Composable (SheetFrame) -> Unit,
    /** 器そのものの修飾。器は本文とシートを自分の枠で切るので、枠を広げたいときはここで広げる。 */
    modifier: Modifier = Modifier,
    /** シートの状態。テストが広げる途中に割り込むために渡す。 */
    sheetState: SheetState = rememberStandardBottomSheetState(
        initialValue = SheetValue.Hidden,
        skipHiddenState = false
    ),
    body: @Composable () -> Unit
) {
    val scaffoldState = rememberBottomSheetScaffoldState(bottomSheetState = sheetState)
    val scope = rememberCoroutineScope()
    val currentVisible by rememberUpdatedState(visible)
    val currentOnDismiss by rememberUpdatedState(onDismiss)

    // 送る依頼の保留（下）。**閉じたら捨てる** — 次に ✎ で出したとき、古い依頼で画面いっぱいへ広げない。
    var expandPending by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) {
            sheetState.partialExpand()
        } else {
            expandPending = false
            hideUntilHidden(sheetState)
        }
    }
    // **下へ払って隠したら、閉じたことにする。** 最初の値は見ない — 出す前の Hidden を閉じたと読まない。
    LaunchedEffect(sheetState) {
        snapshotFlow { sheetState.currentValue }
            .drop(1)
            .collect { value -> if (value == SheetValue.Hidden && currentVisible) currentOnDismiss() }
    }
    // **送る依頼は、広げ終えるまで持つ。** 依頼そのものは面が送り終えると消えるので、それに合わせて止めると
    // 広げる途中で止まる。ほかの節を開いて中身が伸び、画面いっぱいの止まりどころが現れるのも待つ。
    // **止まりどころが無いときは頼まない** — 無い止まりどころを頼むと、状態だけが「いっぱい」になってシートは動かない
    // （Material3 1.3.0 の実装）。
    LaunchedEffect(expandRequested) { if (expandRequested) expandPending = true }
    // **見張りは1本で、保留をキーにしない。** キーにすると、閉じた面から印を押したとき（出す依頼と広げる依頼が
    // 同じ再構成で届く）に、保留が立った変化で効果が自分を取り消し、先に始めた partialExpand ごと止まってシートが開かない。
    // **広げるのは子に任せる。** 利用者が払って止めると Material3 は広げている呼び出し元を取り消すので、
    // 見張りが直接呼ぶと見張りごと止まる。子なら止められても見張りは続き、保留は終えたときも止められたときも外れる。
    LaunchedEffect(sheetState) {
        snapshotFlow { expandPending && currentVisible }
            .filter { it }
            .collect {
                withTimeoutOrNull(REVEAL_LAYOUT_TIMEOUT_MILLIS) {
                    snapshotFlow { sheetState.hasExpandedState }.first { it }
                }
                // 待っている間に閉じられたら広げない（閉じると保留は外れている）。
                if (expandPending && currentVisible && sheetState.hasExpandedState) {
                    coroutineScope { launch { sheetState.expand() } }
                }
                expandPending = false
            }
    }
    BackHandler(enabled = visible) {
        scope.launch {
            if (sheetState.currentValue == SheetValue.Expanded) sheetState.partialExpand() else currentOnDismiss()
        }
    }

    val keyboard = WindowInsets.ime
    val sheetCover = remember(keyboard) { SheetCover(keyboard) }
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        // **閉じたシートは描かない。** 閉じたシートは本文の領域のすぐ下に置かれ、面とハンドルは中身と別に常に組まれる
        // （Material3 1.3.0）。描くと上端が下の余白へはみ出し、開いていないのに白い面とハンドルが下端に見える。
        // 出ている間と、出す・しまう動きの間だけ面とハンドルを描く。
        val sheetShown = visible || sheetState.isVisible
        val frame = remember(sheetState) { SheetFrame { sheetOffsetOrNull(sheetState) } }
        val restHeight = sheetRestHeight(maxHeight, with(LocalDensity.current) { frame.typingHeight.toDp() })
        val restOffset = with(LocalDensity.current) { (maxHeight - restHeight).roundToPx() }
        SideEffect {
            frame.containerHeight = constraints.maxHeight
            frame.restOffset = restOffset
        }
        // **領域の高さが動いている間は払わせない。** 払って半分の位置からずれている間にキーボードで領域が縮むと、
        // Material3 は縮んだ後の止まりどころと比べて「隠す」と読み、書いているシートがキーボードの裏へ落ちる（1.3.0 の `updateAnchors`）。
        // **高さごとに持ち直す。** 止まった高さを覚えて比べると、すぐ元の高さへ戻る途中を「止まっている」と読む。
        var heightSettled by remember(constraints.maxHeight) { mutableStateOf(false) }
        LaunchedEffect(constraints.maxHeight) {
            delay(SHEET_SWIPE_RESUME_MILLIS)
            heightSettled = true
        }
        // 書いている間は止まる位置が中身（引用・行数）でも変わる。指を置いたまま変わると、離しただけで閉じる（上と同じ `updateAnchors`）。
        val movable = heightSettled && !frame.writing
        BottomSheetScaffold(
            scaffoldState = scaffoldState,
            sheetPeekHeight = restHeight,
            sheetShape = SheetTopShape,
            sheetSwipeEnabled = movable,
            sheetContainerColor = if (sheetShown) Panel else Color.Transparent,
            sheetShadowElevation = if (sheetShown) BottomSheetDefaults.Elevation else 0.dp,
            sheetDragHandle = if (sheetShown) {
                {
                    SheetHandle(
                        writing = frame.writing,
                        onPress = {
                            // 払えない間は、押しても高さを変えない。画面いっぱいの止まりどころが無いときも頼まない（→ 上の送る依頼）。
                            if (movable) scope.launch {
                                if (sheetState.currentValue == SheetValue.Expanded) sheetState.partialExpand()
                                else if (sheetState.hasExpandedState) sheetState.expand()
                            }
                        }
                    )
                }
            } else {
                null
            },
            containerColor = Color.Transparent,
            snackbarHost = {},
            // 隠れている間は中身を組まない — 画面の外に置いたままだと、読み上げが隠れたメモへ移れてしまう。
            sheetContent = { if (sheetShown) sheet(frame) }
        ) { _ ->
            // **本文はシートが覆う分だけ低くして組む**（→ features/margin_pane.md §5.5）。この器は本文を全高で組むので、
            // そのままだと本文の末尾がシートの背後でスクロールの限界に達し、背後のブロックまで「読めた」と報告される。
            // 覆う高さはシートの位置から組むたびに求める — 払う途中も、画面いっぱいも、キーボードが出たときも同じ式で済む。
            // 覆った分は、器が避けたキーボードの分と合わせて下の Insets から消費する。本文が下端で避けるタブバーとシステムバーは、
            // シートとキーボードが覆えばその後ろにある。
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layout { measurable, constraints ->
                        val covered = sheetCoveredHeight(constraints.maxHeight, sheetOffsetOrNull(sheetState))
                        // 本文を測る前に書く — 本文の中の余白は測るときにこの高さを読む。
                        sheetCover.height = covered
                        val placeable = measurable.measure(
                            constraints.copy(minHeight = 0, maxHeight = constraints.maxHeight - covered)
                        )
                        layout(constraints.maxWidth, constraints.maxHeight) { placeable.place(0, 0) }
                    }
                    .consumeWindowInsets(sheetCover)
            ) { body() }
        }
    }
}

/**
 * シートの中身が受け取る、器の見えている範囲。**中身はこの範囲の中でスクロールする**（→ [sheetViewport]）。
 * シートは中身の高さいっぱいに組まれて下へはみ出すので、範囲を渡さないと、キーボードや窓の下端に隠れた操作へ送れない。
 */
@Stable
internal class SheetFrame(private val offset: () -> Float?) {
    /** シートを置く領域の高さ（px）。 */
    var containerHeight by mutableIntStateOf(0)

    /** 広げていないときのシートの上端（px）。 */
    var restOffset by mutableIntStateOf(0)

    /** 書いている間に見せたい高さ（px）。つまみから入力欄・置くボタンまで。書いていなければ0。 */
    var typingHeight by mutableIntStateOf(0)

    val writing: Boolean get() = typingHeight > 0

    /** 今のシートの上端（px）。 */
    fun top(): Int = (offset()?.roundToInt() ?: restOffset).coerceAtLeast(0)

    /** 広げていない位置から、下へどれだけ隠れかけているか（px）。 */
    fun sunk(): Int = (top() - restOffset).coerceAtLeast(0)

    /** 中身を見せる窓の高さ（px）。測るたびに書く。 */
    var windowHeight = 0
}

/**
 * シートのつまみ。書いていない間は、押すたびに [onPress] で半分と画面いっぱいを切り替える（Material3 1.3.0 のつまみは押す動作を持たない）。
 * 読み上げには、同じことをシートの器が「広げる」「折りたたむ」の操作で渡すので、ここでは押す操作を名乗らない。
 *
 * **書いている間に下へ引いたら、キーボードだけを閉じる。** 戻る操作と同じ順にし、書きかけを見失わせない。
 * 読み上げでは引けないので、同じことを操作として渡す。シートの器は、払えない間は自分の操作（閉じる・広げる）を出さない。
 * **中身をまとめたノードに付ける。** まとめないと、操作だけが読み上げの止まらないノードに付き、選べない。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SheetHandle(writing: Boolean, onPress: () -> Unit) {
    val focusManager = LocalFocusManager.current
    val currentOnPress by rememberUpdatedState(onPress)
    val closeKeyboard = Modifier.pointerInput(focusManager) {
        var pulled = 0f
        detectVerticalDragGestures(onDragStart = { pulled = 0f }) { change, dragAmount ->
            change.consume()
            pulled += dragAmount
            if (pulled > HANDLE_PULL.toPx()) focusManager.clearFocus()
        }
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (writing) {
                    closeKeyboard.semantics(mergeDescendants = true) {
                        onClick(label = "キーボードを閉じる") {
                            focusManager.clearFocus()
                            true
                        }
                    }
                } else {
                    Modifier.pointerInput(Unit) { detectTapGestures { currentOnPress() } }
                }
            ),
        contentAlignment = Alignment.Center
    ) { SheetGrip() }
}

/** 書いている間につまみをこれだけ下へ引いたら、キーボードを閉じる。 */
private val HANDLE_PULL = 24.dp

/**
 * シートの中身の高さは変えずに、スクロールする範囲だけを見えている高さに合わせる。[scrollState] は直後に付ける縦のスクロールのもの。
 * **高さを見えている分にすると、シートの止まりどころ（画面いっぱい）が消える。**
 *
 * 押せるシステムバー [bars] の後ろには中身を出さない。下へ引いている途中も、見えている範囲で切る。
 * **スクロールの範囲は、引いている途中には縮めない** — 縮めると、打っている欄を見せようとして中身が動く。
 */
@Composable
private fun Modifier.sheetViewport(frame: SheetFrame, scrollState: ScrollState, typing: Boolean, bars: WindowInsets): Modifier =
    this
        .layout { measurable, constraints ->
            val shown = (constraints.maxHeight - frame.top()).coerceAtLeast(0)
            val placeable = measurable.measure(constraints.copy(minHeight = 0, maxHeight = shown))
            // 直後のスクロールが測った中身の全高と、その下で避けたシステムバーの分。
            val whole = scrollState.viewportSize + scrollState.maxValue + (placeable.height - frame.windowHeight)
            // 領域の高さと中身の上限の差が、中身の上にあるつまみの高さ。
            val handle = (frame.containerHeight - constraints.maxHeight).coerceAtLeast(0)
            frame.typingHeight = if (typing) handle + whole - SHEET_BOTTOM_PADDING.roundToPx() else 0
            layout(placeable.width, whole.coerceAtMost(constraints.maxHeight)) { placeable.place(0, 0) }
        }
        .windowInsetsPadding(bars)
        .clipToBounds()
        .layout { measurable, constraints ->
            val placeable = measurable.measure(constraints.copy(maxHeight = constraints.maxHeight + frame.sunk()))
            val height = placeable.height.coerceAtMost(constraints.maxHeight)
            frame.windowHeight = height
            layout(placeable.width, height) { placeable.place(0, 0) }
        }

/**
 * 書いている間に、シートの中身を送る位置（px）。引用が届く・行が増えるなどで並びが変わるたびに求め直す。
 * 入力欄から「置く」までが入る高さなら両方を、入力欄だけなら欄を、欄も入らなければカーソルの行 [caret] を見せる。いまの位置で見えていれば動かさない。
 */
internal fun typingScroll(current: Int, field: IntRange, caret: IntRange, actionsBottom: Int, viewport: Int): Int {
    val shown = when {
        actionsBottom - field.first <= viewport -> field.first..actionsBottom
        field.last - field.first <= viewport -> field
        else -> caret
    }
    return current.coerceAtMost(shown.first).coerceAtLeast(shown.last - viewport).coerceAtLeast(0)
}

private data class TypingPlacement(val field: IntRange, val caret: IntRange, val actionsBottom: Int, val viewport: Int)

/**
 * 広げていないシートの高さ。ふだんは領域の半分。書いている間は、入力欄と置くボタンが入る [typing] まで上げる。
 * 上げるのは本文の数行（[SHEET_BODY_MIN]）を残せるところまで。**低い窓では入力を優先し**、本文を残すより入力欄を見せる。
 */
internal fun sheetRestHeight(container: Dp, typing: Dp): Dp {
    val room = maxOf(container - SHEET_BODY_MIN, minOf(container, SHEET_INPUT_MIN))
    return maxOf(container / 2, minOf(typing, room))
}

/** 書いている間に本文へ残す高さ。およそ3行が読める（紙の上下の余白と、下端で字が溶ける分を含む）。 */
internal val SHEET_BODY_MIN = 140.dp

/** 低い窓でも、書いている間のシートに渡す高さ。 */
internal val SHEET_INPUT_MIN = 220.dp

private val SHEET_BOTTOM_PADDING = 28.dp

/** 領域の高さが止まってから、シートをまた払えるようにするまでの間。 */
private const val SHEET_SWIPE_RESUME_MILLIS = 100L

/**
 * シートが本文の下端を覆う高さ（px）。**窓の下端から測る範囲としては、シートの下にあるキーボード [keyboard] の分を足す** —
 * Insets の消費は足し算ではなく大きい方を取るので、シートの高さだけを渡すと、キーボードと同時に動く間は避けた分を少なく数える。
 */
@Stable
private class SheetCover(private val keyboard: WindowInsets) : WindowInsets {
    var height by mutableIntStateOf(0)

    override fun getLeft(density: Density, layoutDirection: LayoutDirection) = 0
    override fun getTop(density: Density) = 0
    override fun getRight(density: Density, layoutDirection: LayoutDirection) = 0
    override fun getBottom(density: Density) = height + keyboard.getBottom(density)
}

/**
 * **隠し終えるまで頼み直す。** 隠す動きは、シートへ指で触れる・指を離した後に落ち着かせる動きに取り消される
 * （Material3 1.3.0 の `SheetState.hide()`）。1度頼んだだけだと、閉じた扱いのシートが画面に残り、
 * 閉じる・戻るが効かなくなる（どちらも閉じた扱いを閉じ直すだけになる）。
 *
 * **取り消しを握りつぶさない。** 器の効果そのものが止められたとき（出す側へ切り替わったとき）は投げ直す。
 * 止めたのがシートの別の動きなら、次のフレームで頼み直す — 指で押さえている間は頼んでも退けられる。
 */
@OptIn(ExperimentalMaterial3Api::class)
private suspend fun hideUntilHidden(sheetState: SheetState) {
    while (sheetState.isVisible) {
        try {
            sheetState.hide()
        } catch (e: CancellationException) {
            currentCoroutineContext().ensureActive()
            withFrameNanos { }
        }
    }
}

/** 開いたほかの節の組が並ぶのを待つ上限。並ばなければメモの並びの始まりへ送り、シートも広げない。 */
private const val REVEAL_LAYOUT_TIMEOUT_MILLIS = 500L

/** シートの上端の位置。最初に組まれる前は無い。 */
@OptIn(ExperimentalMaterial3Api::class)
private fun sheetOffsetOrNull(state: SheetState): Float? = try {
    state.requireOffset()
} catch (e: IllegalStateException) {
    null
}

/**
 * シートの中身。**`ModalBottomSheet` から切り出してあるのは、シートを開かずに
 * 入力の振る舞いを検査するため**（調整シートと同じ切り分け）。
 *
 * **書きかけ [draft] は ViewModel 側が持つ**（→ features/margin_pane.md §6.1）。文字・書き込み先・
 * 未確定の送信を一組で持ち、受理と入力欄を空にする判断も向こうで行う。この部品は描くだけで、
 * 何を送ったかを覚えない — 覚えると、保存中にペインをしまう・シートへ移すと対応が消える。
 *
 * **ボタンの役目は書きかけで決まる**（→ [sendAction]）。未確定の送信と整えた本文が同じなら、
 * 新しく置かずに元の送信を確かめる。
 */
@Composable
internal fun MarginMemoSheetContent(
    state: MarginMemoState,
    draft: MarginMemoDraft,
    /** 今の本文の節（＝この面の節）。解析の前は null。 */
    section: SectionRef?,
    hasHeadings: Boolean,
    /** 本文をその節の始まりへ送る。 */
    onJumpToSection: (SectionRef) -> Unit,
    /** メモを今の見出しと照合して並べたもの（→ [arrangeMemos]）。本文の解析の前は null。 */
    arranged: ArrangedMemos?,
    /** 本文をそのブロックへ送る。引用した段落と書いた頃の位置へ飛ぶ（→ features/margin_quote.md §5.5）。 */
    onJumpToBlock: (Int) -> Unit = {},
    onEdit: (String) -> Unit,
    onSubmit: () -> Unit,
    onDelete: (MarginMemo) -> Unit,
    modifier: Modifier = Modifier,
    /** 目的のメモまで送る依頼（→ [MemoReveal]）。送り終えたら（止められても）[onRevealHandled] でその依頼を消してもらう。 */
    reveal: MemoReveal? = null,
    onRevealHandled: (MemoReveal) -> Unit = {},
    /**
     * スマホのシートとして出す。**書いている間は入力を優先して畳む**（→ [compactWhileTyping]）。
     * ペインは本文の横にあり高さが足りるので畳まない。
     */
    asSheet: Boolean = false,
    /** シートの見えている範囲（→ [SheetFrame]）。器の中に置くときだけ渡す。 */
    sheetFrame: SheetFrame? = null,
    /** 閉じるボタン。下へ払うほかに閉じる手段を置く（読み上げで払えないため）。null なら出さない。 */
    onClose: (() -> Unit)? = null,
    /**
     * 入力欄で書いているつもりか。**面の外で持つ** — 窓が切り替わって面が組み替わっても、
     * 新しい面の入力欄へフォーカスを戻すため（→ features/margin_pane.md §5.4）。
     */
    focusIntent: Boolean = false,
    onFocusIntentChange: (Boolean) -> Unit = {},
    /**
     * この面が今出ている面か。**フォーカスを取ってよいのは出ている面だけ**（→ features/margin_pane.md §5.4）。
     * Fold を開いた直後は、しまう途中のシートとペインが一瞬だけ両方組まれる。どちらもフォーカスを取りにいくと、
     * 後からしまわれるシートの入力欄がフォーカスを持ち去り、ペインに残らない。
     */
    active: Boolean = true,
    /**
     * この節に前回の読書の跡を出すなら、その訪問の日時（→ `showsPreviousReading`）。出さなければ null。
     * 照合は画面の外で済ませ、ここは行の出し方（→ [previousReadingRowFor]）だけを決める。
     */
    previousReadingAt: Long? = null,
    /** この節の部分要約の行（→ [SummaryRowInputs]）。null なら行を出さない。 */
    summaryRow: SummaryRowInputs? = null,
    /**
     * 要約の行まで送る依頼の番号。AI の入口を押すたびに新しくなる。送り終えたら（止められても）
     * [onSummaryRevealHandled] でその番号の依頼を消してもらう（→ [pendingAfterReveal]）。
     */
    revealSummary: Long? = null,
    onSummaryRevealHandled: (Long) -> Unit = {},
    /** このノートの関連（→ [PaneRelatedInputs]）。**ペインだけ**が渡す。null なら出さない。 */
    related: PaneRelatedInputs? = null,
    /** 面のスクロール。机の画面のペインは外で持ち、余白を1画面に広げて戻したときに位置を戻す（→ [RestoreSupportingScroll]）。 */
    scrollState: ScrollState = rememberScrollState(),
    /** 引用の候補を今の本文から探す口（→ [QuoteCandidateFinder]）。本文の解析の前は null で、候補を出さない。 */
    quoteCandidates: QuoteCandidateFinder? = null,
    /** 引用の欄の操作。 */
    quoteActions: DraftQuoteActions = DraftQuoteActions.None,
    /**
     * 入力欄の編集の状態（文字・カーソルと選択・変換中の範囲）の置き場。**面の外で持てば、面が外れて組み直されても保つ**（→ [MemoField]）。
     * null ならこの面の中で持つ。
     */
    memoField: MemoField? = null,
    /**
     * ほかの節のメモを開いているか。**机のペインは外で持つ** — 並べ読みで右を資料へ替えると面ごと外れ、戻ったときに畳まれていると、
     * 送っていた位置が短くなった面に収まらず失われる（→ features/desk_memory.md 判断10）。
     */
    othersExpandedState: MutableState<Boolean> = remember { mutableStateOf(false) }
) {
    var pendingDelete by remember { mutableStateOf<MarginMemo?>(null) }
    var inputFocused by remember { mutableStateOf(false) }
    // 書き始めたときに前回の跡の行があったか。書いていなければ null（→ [previousReadingRowFor]）。
    var previousRowAtFocus by remember { mutableStateOf<Boolean?>(null) }
    val focusRequester = remember { FocusRequester() }
    // 前の面で書いていたなら、この面の入力欄へフォーカスを戻す。**窓がフォーカスを得てからも頼み直す** —
    // 画面の作り直しの直後は窓がまだフォーカスを持たず、そのときに頼んでも残らないことがある。
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(active, focusIntent, windowFocused) {
        if (active && focusIntent && !inputFocused) focusRequester.requestFocus()
    }
    // **フォーカスが外れたことは、1フレーム後もこの面が出ているときだけ伝える。**
    // 面ごと組み替わって外れたときと、しまう途中の面から外れたときは伝えない — 伝えると、次の面へフォーカスを戻せない。
    var blurPending by remember { mutableStateOf(false) }
    val currentActive by rememberUpdatedState(active)
    LaunchedEffect(blurPending) {
        if (!blurPending) return@LaunchedEffect
        withFrameNanos { }
        blurPending = false
        if (currentActive) onFocusIntentChange(false)
    }
    val density = LocalDensity.current
    val imeVisible = WindowInsets.ime.getBottom(density) > 0
    val compact = compactWhileTyping(asSheet = asSheet, inputFocused = inputFocused, imeVisible = imeVisible)
    // 書いている間は、要約の行を書き始めたときの高さに保つ（→ features/margin_pane.md §5.2）。要約は遅れて届き、
    // 面の節は書いている間も本文についていくので、そのまま描くと入力欄が上下に動く。高さを超える分は行の中でスクロールする。
    // シートは書いている間に畳む側なので保たない。
    var summaryRowHeight by remember { mutableIntStateOf(0) }
    var heldSummaryRowHeight by remember { mutableStateOf<Int?>(null) }
    val holdSummaryRow = !asSheet && inputFocused && imeVisible
    LaunchedEffect(holdSummaryRow) { heldSummaryRowHeight = if (holdSummaryRow) summaryRowHeight else null }
    val previousRow = previousReadingRowFor(previousReadingAt, compact, previousRowAtFocus)
    val focusManager = LocalFocusManager.current
    // ほかの節のメモは畳んでおく。件数だけを見せ、開いたときに節ごとに並べる。
    var othersExpanded by othersExpandedState
    // メモの並びの始まり（この面の中の位置）。目的のメモまで送るときの行き先。
    var memosTop by remember { mutableIntStateOf(0) }
    // ほかの節の組の始まり（この面の中の位置）。印から来たときの行き先。
    val groupTops = remember { mutableStateMapOf<SectionRef, Int>() }
    // 要約の行の始まり（この面の中の位置）。AI の入口から来たときの行き先。
    var summaryTop by remember { mutableIntStateOf(0) }
    // このノートの関連の始まり（この面の中の位置）。並べ読みから戻ったときの行き先。
    var relatedTop by remember { mutableIntStateOf(0) }
    val currentRelated by rememberUpdatedState(related)
    LaunchedEffect(related?.reveal) {
        val request = related?.reveal ?: return@LaunchedEffect
        // 戻ってきたので、送る動きは見せずに元の場所へ置く。要約の行へ送るときと同じく、**止められても依頼を消す**。
        try {
            withFrameNanos { }
            scrollState.scrollTo(relatedTop)
        } finally {
            currentRelated?.onRevealHandled?.invoke(request)
        }
    }
    LaunchedEffect(revealSummary) {
        val request = revealSummary ?: return@LaunchedEffect
        // **止められても依頼を消す。** 送る動きは利用者のスクロールで取り消され、後ろに置いた解除まで届かない（→ lessons L35）。
        try {
            withFrameNanos { }
            scrollState.animateScrollTo(summaryTop)
        } finally {
            onSummaryRevealHandled(request)
        }
    }
    LaunchedEffect(reveal) {
        val target = reveal ?: return@LaunchedEffect
        // 要約の行へ送るときと同じく、**止められても依頼を消す**。
        try {
            val stop = memoRevealStop(target, section)
            if (stop is MemoRevealStop.OtherGroup) othersExpanded = true
            withFrameNanos { }
            val top = when (stop) {
                MemoRevealStop.CurrentMemos -> memosTop
                is MemoRevealStop.OtherGroup -> stop.section?.let { group ->
                    // **開いた組が並ぶのを待つ。** 開いた直後のフレームではまだ位置が無い。来なければ並びの始まりへ。
                    withTimeoutOrNull(REVEAL_LAYOUT_TIMEOUT_MILLIS) {
                        snapshotFlow { groupTops[group] }.filterNotNull().first()
                    }
                } ?: memosTop
            }
            scrollState.animateScrollTo(top)
        } finally {
            onRevealHandled(target)
        }
    }

    // 書いている間は、引用や行数が変わっても入力欄と「置く」を見せておく。**並びが変わったときだけ動かす** —
    // 引用を読み返すために利用者が送った位置は、打つまで戻さない。
    var inputTop by remember { mutableIntStateOf(0) }
    var inputBottom by remember { mutableIntStateOf(0) }
    var actionsBottom by remember { mutableIntStateOf(0) }
    // カーソルの行（入力欄の中の位置）。
    var caretLine by remember { mutableStateOf(0..0) }
    LaunchedEffect(compact && sheetFrame != null, scrollState) {
        if (!compact || sheetFrame == null) return@LaunchedEffect
        snapshotFlow {
            val viewport = scrollState.viewportSize
            // 欄が入る高さでは、カーソルが動いただけで送り直さない。
            val caret = if (inputBottom - inputTop > viewport) inputTop + caretLine.first..inputTop + caretLine.last else inputTop..inputBottom
            TypingPlacement(inputTop..inputBottom, caret, actionsBottom, viewport)
        }.collect { (field, caret, actions, viewport) ->
            val target = typingScroll(scrollState.value, field, caret, actions, viewport)
            // 利用者が送っている最中でも取り消されない口で動かす（`scrollTo` は取り消されると、この見張りごと止まる）。
            scrollState.dispatchRawDelta((target - scrollState.value).toFloat())
        }
    }

    val ready = state as? MarginMemoState.Ready
    val action = draft.sendAction()

    Column(
        modifier = modifier
            .fillMaxWidth()
            // **押せるシステムバー（3ボタン）の後ろには中身を流さない。** 入力欄と置くボタンが重ならない。
            // ジェスチャーの細い線の後ろには流し、末尾だけが避ける。
            .then(
                if (sheetFrame != null) {
                    Modifier.sheetViewport(sheetFrame, scrollState, typing = compact, bars = WindowInsets.tappableElement.only(WindowInsetsSides.Bottom))
                } else {
                    Modifier
                }
            )
            .verticalScroll(scrollState)
            // シートは窓の下端から出るので、末尾の操作が下のシステムバーに重ならないようにする。
            .then(if (asSheet) Modifier.windowInsetsPadding(WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)) else Modifier)
            .padding(start = 20.dp, end = 20.dp, bottom = SHEET_BOTTOM_PADDING)
    ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // **面の節は本文の節に常についていく**（書いている間も動く → features/margin_pane.md §5.3）。
                // **1行に収める。** 書いている間に長い見出しの節へ移って2行になると、入力欄が下がる。
                Text(
                    text = section?.let { sectionLabel(it, hasHeadings) } ?: "このノートのメモ",
                    color = OnSurface,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (onClose != null) {
                    AppTextButton(onClick = onClose) { Text("閉じる", color = OnSurfaceMuted, fontSize = 13.sp) }
                }
            }
            PreviousReadingLine(previousRow)
            val held = heldSummaryRowHeight
            val rowPlacement = Modifier.onGloballyPositioned { summaryTop = it.positionInParent().y.roundToInt() }
            when {
                compact -> Unit
                held != null -> Box(
                    modifier = rowPlacement
                        .fillMaxWidth()
                        .height(with(density) { held.toDp() })
                        .verticalScroll(rememberScrollState())
                ) {
                    summaryRow?.let { SectionSummaryRow(it) }
                }
                summaryRow != null -> Box(modifier = rowPlacement.onSizeChanged { summaryRowHeight = it.height }) {
                    // 行が消えたら高さは0。書き始めたときに行が無ければ、書き終えるまで足さない。
                    DisposableEffect(Unit) { onDispose { summaryRowHeight = 0 } }
                    SectionSummaryRow(summaryRow)
                }
            }
            // **この1行は高さを変えない。** 書き込み先の知らせが出入りしても、入力欄の画面上の位置を動かさない
            // （→ features/margin_pane.md §5.2）。知らせが無いときは使い方を出す。
            WriteTargetLine(
                notice = writeTargetNotice(draft.target, section),
                hasHeadings = hasHeadings,
                onJumpToSection = onJumpToSection,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))
            if (draft.quote != null || draft.quoting != null) {
                DraftQuoteField(draft.quote, quoting = draft.quoting != null, hasHeadings, quoteCandidates, quoteActions)
                Spacer(modifier = Modifier.height(8.dp))
            }
            MemoInputField(
                field = memoField ?: remember { MemoField(draft.text) },
                draftText = draft.text,
                onEdit = onEdit,
                onCaretLine = { caretLine = it },
                // 引用だけでは置けない（→ features/margin_quote.md 判断2）。引用があって言葉が空なら、添えることを促す。
                placeholder = memoInputPlaceholder(draft),
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned {
                        inputTop = it.positionInParent().y.roundToInt()
                        inputBottom = inputTop + it.size.height
                    }
                    .focusRequester(focusRequester)
                    .onFocusChanged { focus ->
                        if (focus.isFocused) onFocusIntentChange(true) else if (inputFocused) blurPending = true
                        previousRowAtFocus =
                            if (focus.isFocused) previousRowAtFocus ?: (previousRow != PreviousReadingRow.Hidden) else null
                        inputFocused = focus.isFocused
                    }
            )

            // **合図であって壁ではない。** 超えても切らないし、置けなくもならない。
            if (isMemoOverSoftLimit(draft.text)) {
                Text(
                    text = "少し長めです。このまま置けます。",
                    color = OnSurfaceMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { actionsBottom = it.positionInParent().y.roundToInt() + it.size.height }
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusText(state)
                Spacer(modifier = Modifier.height(0.dp))
                AppButton(
                    onClick = {
                        onSubmit()
                        // シートでは置いたらキーボードを閉じ、畳んだ要約とメモを戻す（→ features/margin_pane.md §5.5）。
                        // **入力欄は空にしない** — 空にするのは受理が分かったときだけ。
                        if (asSheet) focusManager.clearFocus()
                    },
                    // **受け付けられない状態では押させない。** 押せてしまうと、
                    // Controller が何もしないまま入力だけが宙に浮く。
                    enabled = ready != null &&
                        ready.status != MemoSaveStatus.Saving &&
                        action != MemoSendAction.None,
                    colors = accentButtonColors(),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(if (action == MemoSendAction.Verify) "保存を確かめる" else "置く")
                }
            }

            if (compact) {
                // **書いている間は入力を優先する。** 要約とメモは1行に畳み、置くかキーボードを閉じれば戻す。
                Text(
                    text = "${if (summaryRow != null) "要約とメモ" else "メモ"} ${ready?.memos?.size ?: 0}件",
                    color = OnSurfaceFaint,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(top = 8.dp)
                )
                return@Column
            }

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(
                modifier = Modifier.onGloballyPositioned { memosTop = it.positionInParent().y.roundToInt() }
            )
            Spacer(modifier = Modifier.height(12.dp))

            when (state) {
                is MarginMemoState.Loading -> CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = AccentText,
                    strokeWidth = 2.dp
                )

                is MarginMemoState.Error -> Text(
                    text = state.message,
                    color = OnSurfaceMuted,
                    fontSize = 12.sp
                )

                is MarginMemoState.Ready ->
                    if (arranged == null) {
                        // 本文の解析の前は節が分からない。照合せずに全件を出す。
                        state.memos.forEach { memo ->
                            MemoRow(memo = memo, match = null, onDelete = { pendingDelete = memo })
                        }
                    } else {
                        // **静かにするのは、この節のメモが0件のときだけ**（→ features/margin_pane.md §5.2）。
                        arranged.current.forEach { placed ->
                            MemoRow(
                                memo = placed.memo,
                                match = placed.match,
                                placement = placed.placement,
                                onJumpToBlock = onJumpToBlock,
                                onDelete = { pendingDelete = placed.memo },
                                hasHeadings = hasHeadings,
                                quoteCandidates = quoteCandidates
                            )
                        }
                        OtherSectionMemos(
                            arranged = arranged,
                            hasHeadings = hasHeadings,
                            quoteCandidates = quoteCandidates,
                            expanded = othersExpanded,
                            onToggle = {
                                othersExpanded = !othersExpanded
                                // 畳んだ組の位置は古くなるので捨てる（次に開いたときに並び直した位置を待つ）。
                                if (!othersExpanded) groupTops.clear()
                            },
                            onJumpToSection = onJumpToSection,
                            onJumpToBlock = onJumpToBlock,
                            onDelete = { pendingDelete = it },
                            onGroupPlaced = { group, top -> groupTops[group] = top }
                        )
                    }

                MarginMemoState.Idle -> Unit
            }

            related?.let { inputs ->
                PaneRelatedNotes(inputs, onPlaced = { relatedTop = it })
            }
    }

    // **消すのは不可逆なので確認を挟む。** 置くのは何度でもやり直せるが、消したものは戻らない。
    pendingDelete?.let { target ->
        ConfirmDialog(
            title = "このメモを消しますか？",
            messages = listOf("消したメモは戻せません。"),
            confirmLabel = "削除",
            destructive = true,
            onConfirm = {
                onDelete(target)
                pendingDelete = null
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

/**
 * ペインの「このノートの関連」（→ features/margin_pane.md §5.9）。並べ読みの入口で、**ペインだけ**に置く。
 * 候補はノートを開いたときに作った関連ノートで、ここから AI を呼ばない。
 */
internal class PaneRelatedInputs(
    /** 並べる候補（→ [paneRelatedCandidates]）。まだ届いていなければ null。 */
    val candidates: List<RelatedNote>?,
    val expanded: Boolean,
    val onToggle: () -> Unit,
    /** 候補を右で開く。 */
    val onOpen: (RelatedNote) -> Unit,
    /** 並べ読みから戻ったときに、この一覧まで送る依頼の番号。送り終えたら（止められても）[onRevealHandled] で消してもらう。 */
    val reveal: Long? = null,
    val onRevealHandled: (Long) -> Unit = {},
    /** 反証の一文（→ [PaneRebuttal]）。選べていなければ null。 */
    val rebuttal: RebuttalSentence? = null,
    /** このノートのバックナンバー（→ [PaneBacklinksInputs]）。関連と反証の一文の後に出す。 */
    val backlinks: PaneBacklinksInputs? = null
)

/**
 * ペインの「このノートのバックナンバー」（→ features/backlinks.md §3）。関連と同じく畳んで件数だけを出し、行は右で開く。
 * 畳む・開くはノートを替えると畳んだ状態に戻る（持ち主は画面）。開いた後の「ほか N 件」の開閉（[more]）も画面が持つ —
 * 右で開いて戻るとペインの中身が作り直されるので、ここで持つと畳まれる。
 */
internal class PaneBacklinksInputs(
    val section: BacklinksSection,
    val expanded: Boolean,
    val onToggle: () -> Unit,
    /** 行を右で開く。リンクのある節の見出しから始める。 */
    val onOpen: (BacklinkRow) -> Unit,
    val more: BacklinksExpansion
)

/**
 * **畳んで件数だけ**を出し、開くと候補を並べる。候補が無いか、まだ届いていなければ何も出さない
 * — 自動で走る機能なので、探している途中も見つからないことも面に置かない（関連タブの AI 推薦と同じ）。
 */
@Composable
private fun PaneRelatedNotes(inputs: PaneRelatedInputs, onPlaced: (Int) -> Unit) {
    // 並べ読みから戻ったときの行き先は、余白の一覧の始まり。関連を出していればその見出し、無ければバックナンバーの見出し
    // （並びは関連 → 反証の一文 → バックナンバー → features/backlinks.md 判断8）。
    val backlinks = inputs.backlinks?.takeIf { it.section != BacklinksSection.Hidden }
    val placed = Modifier.onGloballyPositioned { onPlaced(it.positionInParent().y.roundToInt()) }
    val candidates = inputs.candidates
    val showsRelated = !candidates.isNullOrEmpty()
    if (!candidates.isNullOrEmpty()) {
        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider()
        FoldRow("このノートの関連 ${candidates.size}件", expanded = inputs.expanded, onToggle = inputs.onToggle, modifier = placed)
        if (inputs.expanded) {
            candidates.forEach { note -> RelatedNoteItem(note = note, onClick = { inputs.onOpen(note) }) }
        }
    }
    inputs.rebuttal?.let { PaneRebuttal(it, onOpen = inputs.onOpen) }
    backlinks?.let { PaneBacklinks(it, modifier = if (showsRelated) Modifier else placed) }
}

/**
 * このノートのバックナンバーの節。作っている間は進み具合を1行で出し（押せない）、それ以外は畳んで件数だけ。開くと3件と「ほか N 件」。
 * 数えられなかったときは件数を出さず、開くとそう書く。[modifier] は見出しの行に付ける。
 */
@Composable
private fun PaneBacklinks(inputs: PaneBacklinksInputs, modifier: Modifier) {
    Spacer(modifier = Modifier.height(12.dp))
    HorizontalDivider()
    when (val section = inputs.section) {
        is BacklinksSection.Building -> Text(
            text = "$BACKLINKS_HEADING：${backlinksProgressText(section)}",
            color = OnSurfaceMuted,
            fontSize = 13.sp,
            modifier = modifier.padding(vertical = 12.dp)
        )
        BacklinksSection.Unavailable, is BacklinksSection.Rows -> {
            val count = (section as? BacklinksSection.Rows)?.rows?.size
            FoldRow(
                label = "$BACKLINKS_HEADING${count?.let { " ${it}件" }.orEmpty()}",
                expanded = inputs.expanded,
                onToggle = inputs.onToggle,
                modifier = modifier
            )
            if (inputs.expanded) {
                if (section is BacklinksSection.Rows) {
                    BacklinkRowList(rows = section.rows, more = inputs.more, grouped = false, onOpen = inputs.onOpen)
                } else {
                    Text(text = BACKLINKS_UNAVAILABLE_TEXT, color = OnSurfaceFaint, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
                }
            }
        }
        BacklinksSection.Hidden -> Unit
    }
}

/**
 * 反証の一文（→ features/rebuttal_sentence.md §5.7）。**関連の直下に、畳まずに出す** —
 * 畳んだ一覧の中に入れると、机の画面では目に入らない。
 * 出どころの行は関連の候補と同じく**右で開く**（今のノートは替えない）。反対の意見を隣に並べて読める。
 */
@Composable
private fun PaneRebuttal(sentence: RebuttalSentence, onOpen: (RelatedNote) -> Unit) {
    Spacer(modifier = Modifier.height(12.dp))
    HorizontalDivider()
    Text(
        text = REBUTTAL_HEADING,
        color = OnSurfaceMuted,
        fontSize = 13.sp,
        modifier = Modifier.padding(vertical = 8.dp).semantics { heading() }
    )
    RebuttalSentenceBody(sentence = sentence, onOpenSource = onOpen)
}

/**
 * 書き込み先の知らせか、安全の1行。**どちらでも高さを変えない**（[writeTargetLineHeight] が文字の倍率に合わせて2行分を取る）。
 * 安全の1行は折り返してよく、末尾で切らない。
 *
 * 書き込み先は書き始めた節で、本文を先へ進めても動かない（→ features/margin_pane.md §5.3）。
 * 「本文を戻す」でその節へ本文を送る。
 */
@Composable
internal fun WriteTargetLine(
    notice: SectionRef?,
    hasHeadings: Boolean,
    onJumpToSection: (SectionRef) -> Unit,
    modifier: Modifier = Modifier
) {
    // 2行分の高さは、描く字と同じ書式で測る。大きい倍率では行の高さを文字の大きさとの比で解くので、sp を換算しても合わない。
    val style = LocalTextStyle.current.merge(WRITE_TARGET_TEXT_STYLE)
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val twoLinesPx = remember(style, density) { measurer.measure(AnnotatedString("あ\nあ"), style, density = density).size.height }
    Row(
        modifier = modifier.fillMaxWidth().height(writeTargetLineHeight(twoLinesPx, density)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (notice == null) {
            Text(
                text = MEMO_INPUT_HINT,
                color = OnSurfaceFaint,
                style = style,
                maxLines = 2
            )
        } else {
            Text(
                text = "「${sectionLabel(notice, hasHeadings)}」へ書き込み中",
                color = OnSurface,
                style = style,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Text(" · ", color = OnSurfaceFaint, fontSize = 12.sp)
            AppTextButton(
                onClick = { onJumpToSection(notice) },
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
            ) { Text("本文を戻す", fontSize = 12.sp, color = AccentText) }
        }
    }
}

/** 書き込み先の1行の高さ。**知らせの有無で変えない**（入力欄を動かさないため）。 */
private val WRITE_TARGET_LINE_HEIGHT = 32.dp
/** 入力欄の上の行の字。安全の1行と書き込み先の知らせが同じ書式で組み、行の高さの予約もこれで測る。 */
private val WRITE_TARGET_TEXT_STYLE = TextStyle(fontSize = 12.sp, lineHeight = 16.sp)

/** 入力欄の上の安全の1行。ノート本体が変わらないことだけを言う（→ system/ui_copy.md §2 の2・5）。 */
internal const val MEMO_INPUT_HINT = "ノート本体は変わりません"

/**
 * 入力欄の上の行の高さ。書き込み先の知らせと安全の1行が出入りしても入力欄が動かないように、**描く字の2行分**（[twoLinesPx]、
 * 同じ書式で測った高さ）を取り、32dp を下回らない。大きい文字でも安全の1行が末尾で切れずに折り返せる。
 */
internal fun writeTargetLineHeight(twoLinesPx: Int, density: Density): Dp =
    maxOf(WRITE_TARGET_LINE_HEIGHT, with(density) { twoLinesPx.toDp() })

/**
 * 前回の読書の跡（→ features/margin_pane.md §5.7）。**知らせるだけで、押せない。**
 * 自動で出入りする行なので、読み上げの割り込み（ライブ領域）にもしない（→ §9）。
 */
@Composable
private fun PreviousReadingLine(row: PreviousReadingRow) {
    when (row) {
        PreviousReadingRow.Hidden -> Unit
        PreviousReadingRow.Reserved -> Spacer(modifier = Modifier.height(PREVIOUS_READING_LINE_HEIGHT))
        is PreviousReadingRow.Shown -> Box(
            modifier = Modifier.fillMaxWidth().height(PREVIOUS_READING_LINE_HEIGHT),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = previousReadingLabel(row.atEpochMillis, System.currentTimeMillis()),
                color = OnSurfaceMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** 前回の読書の跡の行の高さ。**取っておくときも同じ高さにする**（入力欄を動かさないため）。 */
private val PREVIOUS_READING_LINE_HEIGHT = 24.dp

/**
 * 保存の進み具合。**[MemoSaveStatus.Held] を「保存済み」と呼ばない** —
 * 預かった時点ではまだファイルに書かれていない。
 */
@Composable
private fun StatusText(state: MarginMemoState) {
    val ready = state as? MarginMemoState.Ready ?: return
    val text = when (ready.status) {
        MemoSaveStatus.None -> if (ready.wasTruncated) "長すぎたので、ここまでを置きました" else ""
        MemoSaveStatus.Saving -> "置いています…"
        MemoSaveStatus.Held -> "離れるときに置きます"
        MemoSaveStatus.Saved -> if (ready.wasTruncated) "長すぎたので、ここまでを置きました" else "置きました"
        // 置けるようになる件数は言わない。大きさの上限のときは、短いメモを1件消しても足りないことがある。
        MemoSaveStatus.Full -> "このノートのメモがいっぱいです。メモを減らすと置けます"
        MemoSaveStatus.Failed -> "置けませんでした"
        // **未保存と断定しない。** 読めないだけで、置けている場合がある。
        MemoSaveStatus.Unconfirmed -> "保存を確認できません"
    }
    if (text.isEmpty()) return
    Text(
        text = text,
        color = if (ready.status == MemoSaveStatus.Failed) DangerAction else OnSurfaceMuted,
        fontSize = 11.sp,
        modifier = Modifier.padding(end = 12.dp)
    )
}

/**
 * ほかの節のメモ。**畳んで件数だけ**を出し、開くと節ごとに本文の順で並べる（→ features/margin_pane.md §5.2 の8）。
 * 節の名前を押すと本文がその節へ飛ぶ。同名の見出しに共通のメモは候補のどの節にも並ぶので、
 * どの節へ飛ぶかは押した名前で決まる（黙って先頭へ決めない）。見出しが見つからないメモは飛べない。
 */
@Composable
private fun OtherSectionMemos(
    arranged: ArrangedMemos,
    hasHeadings: Boolean,
    quoteCandidates: QuoteCandidateFinder?,
    expanded: Boolean,
    onToggle: () -> Unit,
    onJumpToSection: (SectionRef) -> Unit,
    onJumpToBlock: (Int) -> Unit,
    onDelete: (MarginMemo) -> Unit,
    /** 節の組の見出しが並んだ位置（この面の中）。印から来たときの行き先に使う。 */
    onGroupPlaced: (SectionRef, Int) -> Unit
) {
    // **出すかは、ほかの組があるかで決める。** 件数で決めると、今の節と共通のメモだけを持つ同名の候補が選べなくなる。
    if (arranged.others.isEmpty()) return
    FoldRow("ほかの節のメモ ${arranged.otherCount}件", expanded = expanded, onToggle = onToggle)
    if (!expanded) return
    arranged.others.forEach { group ->
        val section = group.section
        if (section == null) {
            Text(
                text = if (group.scattered) "場所を一つに絞れないメモ" else "見出しが見つからないメモ",
                color = OnSurfaceFaint,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp)
            )
        } else {
            AppTextButton(
                onClick = { onJumpToSection(section) },
                contentPadding = PaddingValues(horizontal = 0.dp, vertical = 0.dp),
                modifier = Modifier
                    .semantics { contentDescription = "${sectionLabel(section, hasHeadings)}へ本文を送る" }
                    .onGloballyPositioned { onGroupPlaced(section, it.positionInParent().y.roundToInt()) }
            ) {
                Text(sectionLabel(section, hasHeadings), color = AccentText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
        group.memos.forEach { placed ->
            MemoRow(
                memo = placed.memo,
                match = placed.match,
                placement = placed.placement,
                onJumpToBlock = onJumpToBlock,
                onDelete = { onDelete(placed.memo) },
                hasHeadings = hasHeadings,
                quoteCandidates = quoteCandidates
            )
        }
    }
}

@Composable
private fun MemoRow(
    memo: MarginMemo,
    match: MemoSectionMatch?,
    onDelete: () -> Unit,
    placement: MemoPlacement? = null,
    onJumpToBlock: (Int) -> Unit = {},
    hasHeadings: Boolean = true,
    quoteCandidates: QuoteCandidateFinder? = null
) {
    // 確定した段落へは押すと飛ぶ。**特定できない引用は押すと候補を並べ、選んだ段落へ飛ぶ。選んだものは覚えない**（→ features/margin_quote.md §5.5・判断13）。
    // 見つからない・照らし直しの前は押せない。
    val located = placement as? MemoPlacement.Located
    val uncertain = placement is MemoPlacement.Uncertain && quoteCandidates != null
    var choosing by remember(memo) { mutableStateOf(false) }
    Surface(
        color = PanelChip,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            (memo.passage as? MemoPassage.Quoted)?.let { quote ->
                when {
                    located != null -> QuoteLine(quote, onJump = { onJumpToBlock(located.block) })
                    uncertain -> QuoteLine(quote, onJump = { choosing = !choosing }, jumpLabel = "同じ一節の候補を選ぶ")
                    else -> QuoteLine(quote, onJump = null)
                }
                if (choosing && quoteCandidates != null) {
                    QuoteCandidateList(quote, quoteCandidates.candidatesFor(quote, savedQuote = true), hasHeadings) { candidate, _ ->
                        choosing = false
                        onJumpToBlock(candidate.block)
                    }
                }
            }
            Text(memo.text, color = OnSurface, fontSize = 14.sp, lineHeight = 20.sp)
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 書いた場所は**紐づけではなく当時の記録**。見出しが消えても解決し直さない。
                Text(
                    text = memoCaption(memo, match, placement),
                    color = OnSurfaceFaint,
                    fontSize = 11.sp,
                    modifier = Modifier.weight(1f)
                )
                // **書いた頃の位置は手掛かりで、書いた対象ではない**（→ features/margin_quote.md 判断5）。語と読み上げを引用と分ける。
                if (located != null && memo.passage is MemoPassage.Seen) {
                    AppTextButton(
                        onClick = { onJumpToBlock(located.block) },
                        modifier = Modifier.semantics { contentDescription = "メモを書いた頃に読んでいた位置へ本文を送る" }
                    ) { Text("書いた頃の位置へ", color = AccentText, fontSize = 12.sp) }
                }
                AppTextButton(onClick = onDelete) { Text("消す", color = OnSurfaceMuted, fontSize = 12.sp) }
            }
        }
    }
}

/** メモの本文の上に出す引用。途中までの引用は末尾に「…」を付ける。[onJump] が null なら押せない（引用元が確定していない）。 */
@Composable
private fun QuoteLine(quote: MemoPassage.Quoted, onJump: (() -> Unit)?, jumpLabel: String = "引用した段落へ本文を送る") {
    val text = quoteDisplayText(quote)
    // 縦線は引用の高さに合わせる（複数行の引用でも左に1本通す）。
    val base = Modifier
        .fillMaxWidth()
        .height(IntrinsicSize.Min)
        .padding(bottom = 6.dp)
    Row(modifier = if (onJump == null) base else base.clickable(onClickLabel = jumpLabel, onClick = onJump)) {
        Box(modifier = Modifier.width(2.dp).fillMaxHeight().background(OnSurfaceFaint))
        Text(
            text = text,
            color = OnSurfaceMuted,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

/** 引用の見せ方。途中までの引用は末尾に「…」（→ features/margin_quote.md §5.2）。 */
internal fun quoteDisplayText(quote: MemoPassage.Quoted): String = if (quote.truncated) quote.text + "…" else quote.text

/**
 * メモの添え書き。節ごとに並べたときは節の名前を繰り返さない。
 * **同名の見出しに共通**なら、どの候補にも並んでいることを添える。見つからないメモは、控えた見出し名を
 * 当時の記録として添える（**紐づけではない**ので、今の見出しへ解決し直さない）。照合の前（[match] が null）も同じ。
 *
 * **照らし直しの結果（[placement]）が見出しの照合より先**（→ features/margin_quote.md §5.5）。段落が確定すれば節も1つに決まるので日時だけ、
 * 特定できない引用は似た一節の数を、見つからない引用はそのことを添える。黙って先の方を引用元と言わない。
 */
internal fun memoCaption(memo: MarginMemo, match: MemoSectionMatch?, placement: MemoPlacement? = null): String {
    val stamp = SimpleDateFormat("yyyy/MM/dd HH:mm", Locale.getDefault())
        .format(Date(memo.writtenAtEpochMillis))
    val byHeading = when (match) {
        MemoSectionMatch.Opening, is MemoSectionMatch.Unique -> stamp
        is MemoSectionMatch.Shared -> "$stamp ・ 同名の見出しに共通"
        MemoSectionMatch.Missing, null -> memo.sectionTitle?.let { "$stamp ・ $it のあたり" } ?: stamp
    }
    return when (placement) {
        is MemoPlacement.Located -> stamp
        is MemoPlacement.Uncertain -> "$stamp ・ 引用した場所を特定できません · 似た一節 ${placement.candidateCount} か所"
        MemoPlacement.Missing -> "$byHeading ・ 引用した一節は本文に見つかりません"
        null -> byHeading
    }
}

/** 引用の欄の操作（→ features/margin_quote.md §5.2・§5.3）。[onChoose] の番号は、候補を探した解析結果 [NoteSectionModel] のブロック。 */
internal class DraftQuoteActions(
    val onDetach: () -> Unit,
    val onChoose: (quote: MemoPassage.Quoted, block: Int, model: NoteSectionModel) -> Unit,
    val onDismissChoice: () -> Unit
) {
    companion object {
        val None = DraftQuoteActions(onDetach = {}, onChoose = { _, _, _ -> }, onDismissChoice = {})
    }
}

/** 入力欄の案内。引用があって言葉が空なら、添えることを促す（引用だけでは置けない → features/margin_quote.md 判断2）。 */
internal fun memoInputPlaceholder(draft: MarginMemoDraft): String =
    if (draft.quote != null && draft.text.isEmpty()) "引用にひとこと添えて置く" else "いま思ったこと"

/** 引用の欄の行き先の知らせ。右のノートを並べていても、左のノートのメモになり、まだ保存していないことが分かる。 */
internal const val DRAFT_QUOTE_DESTINATION = "今のノートの余白へ · まだ置いていません"

/** 引用の結果を待っている間の知らせ。届くまで置けないことを示す（→ features/margin_quote.md §5.3）。 */
internal const val DRAFT_QUOTE_PENDING = "引用を付けています…"

/** 上限で入らなかった部分の知らせ（→ features/margin_quote.md §5.2）。切れる部分は続けて薄く添える。 */
internal const val DRAFT_QUOTE_CUT_NOTICE = "ここから先は入りません"

/** 付ける場で候補を選んでもらう問い（→ features/margin_quote.md 判断13）。 */
internal fun quoteChoiceQuestion(count: Int): String = "この一節は本文に $count か所あります。どこから引用しましたか"

/** 候補を見分けるための抜き出し。鍵の前後に控えた文字を添え、ブロックの途中なら「…」で切れ目を示す。 */
internal fun candidateExcerpt(key: String, context: QuoteContext): String =
    (if (context.before.isEmpty()) "" else "…" + context.before) + key + (if (context.after.isEmpty()) "" else context.after + "…")

/**
 * 書きかけに付けた引用（→ features/margin_quote.md §5.2・§5.3）。引用の文字・入らない部分・行き先と未保存の知らせ・✕ を出す。
 * **引用元を付ける場で選んでいる間は、候補を並べる。** 選ばずに閉じても書く流れは止めない（入力欄は使える）。
 * [quoting] は引用の結果を待っている間で、その旨を出す（その間は置けない）。✕ は待っている要求も取り下げる。
 */
@Composable
private fun DraftQuoteField(quote: DraftQuote?, quoting: Boolean, hasHeadings: Boolean, finder: QuoteCandidateFinder?, actions: DraftQuoteActions) {
    Surface(color = PanelChip, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 8.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f).padding(top = 8.dp)) {
                    if (quote != null) QuoteLine(quote.passage.copy(truncated = false), onJump = null)
                    if (quoting) Text(DRAFT_QUOTE_PENDING, color = OnSurfaceFaint, fontSize = 11.sp)
                    if (quote != null && quote.cut.isNotEmpty()) {
                        Text(
                            text = "$DRAFT_QUOTE_CUT_NOTICE：${quote.cut.trim()}",
                            color = OnSurfaceFaint,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                val source = remember { MutableInteractionSource() }
                IconButton(
                    onClick = actions.onDetach,
                    interactionSource = source,
                    modifier = Modifier.indication(source, FocusCircle).semantics { contentDescription = "引用を外す" }
                ) { Icon(AppIcons.Close, contentDescription = null, tint = OnSurfaceMuted, modifier = Modifier.pressShrink(source).size(18.dp)) }
            }
            Text(DRAFT_QUOTE_DESTINATION, color = OnSurfaceMuted, fontSize = 11.sp, modifier = Modifier.padding(end = 12.dp))
            if (quote != null && quote.choosing && finder != null) {
                QuoteCandidateList(quote.passage, finder.candidatesFor(quote.passage, savedQuote = false), hasHeadings) { candidate, model ->
                    actions.onChoose(quote.passage, candidate.block, model)
                }
                AppTextButton(onClick = actions.onDismissChoice) { Text("選ばずに閉じる", color = OnSurfaceMuted, fontSize = 12.sp) }
            }
        }
    }
}

/**
 * 同じ一節の候補（→ features/margin_quote.md 判断13）。節の名前と前後の文字で見分けて選ぶ。**候補は削らない** — 多ければこの中でスクロールする。
 * 探している間は、その旨だけを出す。
 */
@Composable
private fun QuoteCandidateList(
    quote: MemoPassage.Quoted,
    found: QuoteCandidates?,
    hasHeadings: Boolean,
    onPick: (QuoteCandidate, NoteSectionModel) -> Unit
) {
    if (found == null) {
        Text("候補を探しています", color = OnSurfaceFaint, fontSize = 11.sp, modifier = Modifier.padding(vertical = 6.dp))
        return
    }
    val key = remember(quote) { quoteKey(quote.text) }
    Text(quoteChoiceQuestion(found.items.size), color = OnSurfaceMuted, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp, end = 12.dp))
    LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 240.dp)) {
        items(found.items.size) { k ->
            val candidate = found.items[k]
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = "この候補を引用元にする") { onPick(candidate, found.model) }
                    .padding(vertical = 6.dp)
            ) {
                Text(sectionLabel(candidate.section, hasHeadings), color = AccentText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Text(candidateExcerpt(key, candidate.context), color = OnSurfaceMuted, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
