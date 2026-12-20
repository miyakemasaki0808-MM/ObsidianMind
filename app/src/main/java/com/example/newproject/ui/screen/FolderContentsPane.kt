package com.example.newproject.ui.screen

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.toPath
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.view.WindowInsetsCompat
import com.example.newproject.domain.FolderContents
import com.example.newproject.domain.FolderPage
import com.example.newproject.domain.FolderTab
import com.example.newproject.model.DocumentRef
import com.example.newproject.model.RelatedNote
import com.example.newproject.ui.component.AppTextButton
import com.example.newproject.ui.component.FocusRing
import com.example.newproject.ui.component.KeepBarsHidden
import com.example.newproject.ui.component.SheetGrip
import com.example.newproject.ui.component.SheetTopShape
import com.example.newproject.ui.component.pressShrink
import com.example.newproject.ui.icon.AppIcons
import com.example.newproject.ui.theme.AccentSurface
import com.example.newproject.ui.theme.AccentText
import com.example.newproject.ui.theme.FolderFace
import com.example.newproject.ui.theme.OnSurface
import com.example.newproject.ui.theme.OnSurfaceMuted
import com.example.newproject.ui.theme.ReadingCard
import java.io.Serializable
import kotlin.math.abs
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

// ---------------------------------------------------------------------------
// 配下だけの目次の面（→ docs/dev/features/folder_contents.md）。
// フォルダを開いて中の紙を見渡す。シート（スマホ・全画面）と補助の面（開いた Fold の机）で同じ中身を使う。
// ---------------------------------------------------------------------------

/** 配下だけの目次を出している場所。[Pane] は机の補助の面で、机を出せない窓の間は何も出さずに保つ。 */
internal enum class FolderContentsPlace { Closed, Sheet, Pane }

/** 出している目次と、その中での今のノート。[from] はまとまりを決めたノートで、目次ノートへ移った後だけ今のノートと違う。 */
internal data class ShownContents(val contents: FolderContents, val current: DocumentRef, val from: DocumentRef = current)

/**
 * 出す目次。閉じている間は null。今のノート [noteUri] が替わったらそのノートのまとまりへ替え、まとまりが無ければ [onNothing] で閉じる。
 * **[onFind] が替わっても引き直す** — 走査の結果が替わったことは、呼ぶ側が [onFind] を作り直して伝える。
 * [place] が替わったら開き直しとして今のノートから引く。机に預けた目次は、目次ノートへ移る前のまとまりを保っているので引き継がない。
 */
@Composable
internal fun rememberShownContents(
    place: FolderContentsPlace,
    noteUri: String?,
    onFind: (DocumentRef) -> FolderContents?,
    onNothing: () -> Unit
): ShownContents? {
    val open = place != FolderContentsPlace.Closed
    val last = remember(place) { LastShown() }
    val shown = remember(place, noteUri, onFind) {
        (if (open) contentsToShow(last.value, noteUri?.let(::DocumentRef), onFind) else null).also { last.value = it }
    }
    val currentOnNothing by rememberUpdatedState(onNothing)
    LaunchedEffect(open, noteUri, shown == null) {
        if (open && noteUri != null && shown == null) currentOnNothing()
    }
    return shown
}

/**
 * 直前に出していた [before] の次に出す目次。
 *
 * - **読み込み中（[current] が null）は直前のまとまりを保つ** — 紙を押すたびに面が消えて出直すのを防ぐ
 * - **目次ノートへ移ったときも保つ** — 目次ノートは別のフォルダにあることが多く、そこから引くとそのフォルダの全部が並ぶ
 * - **今のノートが同じまま引けなくなったときも保つ** — Vault を読めなかった走査は空の結果を公開する。閉じると、見ていた一覧が消える
 */
internal fun contentsToShow(before: ShownContents?, current: DocumentRef?, find: (DocumentRef) -> FolderContents?): ShownContents? = when {
    current == null -> before
    before != null && (current == before.current || current == before.contents.contentsNote?.ref) ->
        before.copy(contents = find(before.from) ?: before.contents, current = current)
    else -> find(current)?.let { ShownContents(it, current) }
}

private class LastShown(var value: ShownContents? = null)

/** 目次のシートが下がる途中か。シートを出す画面が持ち、[FolderContentsSheet] が書く。 */
internal class SheetClosing {
    var now: () -> Boolean = { false }

    /** 開いているかを画面の保存値に置くときの写し方。**下がる途中なら、閉じたこととして残す。** */
    fun openSaver(): Saver<Boolean, Boolean> = Saver(save = { open -> open && !now() }, restore = { it })
}

/**
 * 目次のシート。今の紙を押すと閉じるだけ。
 *
 * **閉じたこと（[onDismiss]）は、どの閉じ方でも下がり切ってから届く** — 戻る操作で閉じ始めたことは、Material 3 が外へ知らせない。
 * その間に画面が作り直されると「開いている」が残り、閉じたはずのシートが移った先の本文の上に出直す。
 * 画面を捨てるときに閉じ、保存値に置く画面は [SheetClosing.openSaver] で写す。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FolderContentsSheet(
    shown: ShownContents,
    onOpen: (RelatedNote) -> Unit,
    onDismiss: () -> Unit,
    closing: SheetClosing = remember { SheetClosing() },
    /** 下の画面が隠しているシステムバー（→ [KeepBarsHidden]）。 */
    hiddenBars: Int = WindowInsetsCompat.Type.statusBars()
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    DisposableEffect(closing, sheetState) {
        closing.now = { pressed || sheetState.targetValue == SheetValue.Hidden }
        onDispose {
            if (closing.now()) currentOnDismiss()
            closing.now = { false }
        }
    }
    val close: () -> Unit = {
        pressed = true
        // 動きが途中で止められても、時間で必ず閉じる。
        scope.launch { withTimeoutOrNull(SHEET_HIDE_LIMIT_MILLIS) { sheetState.hide() } }.invokeOnCompletion { currentOnDismiss() }
    }
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = SheetTopShape,
        dragHandle = { SheetGrip() },
        scrimColor = BottomSheetDefaults.ScrimColor.copy(alpha = 0.5f)
    ) {
        KeepBarsHidden(hiddenBars)
        FolderContentsFace(
            shown = shown,
            onOpen = { note ->
                if (!pressed) {
                    if (note.ref != shown.current) onOpen(note)
                    close()
                }
            },
            onClose = { if (!pressed) close() },
            currentPressable = true,
            modifier = Modifier.fillMaxHeight(0.9f).pointerInput(Unit) { cancelPressOnSidewaysDrag() }
        )
    }
}

private const val SHEET_HIDE_LIMIT_MILLIS = 600L

/**
 * 横に動いた指で、子の押下を取り消す。取り消さないと、払った指が同じ紙の上で離れたときに、触れただけのノートへ移る。
 *
 * **子の後に見る（Main の段）。** 紙を縦に送る・耳を横に送る・シートを下げる動きが先に取った指には手を出さない。
 * 机の横の払い（[detectDeskSpread]）は長押しの後と斜めの動きを本文へ譲るので、ここには使えない。
 */
private suspend fun PointerInputScope.cancelPressOnSidewaysDrag() = awaitEachGesture {
    val down = awaitFirstDown(requireUnconsumed = false)
    // 指ごとの、触れ始めの位置。子が取った指と取り消しを済ませた指は null。
    // 子の押下は最後の指が離れたときに成立するので、最初の指だけを追うと、残った指の払いが押したことになる。
    val starts = mutableMapOf<PointerId, Offset?>(down.id to down.position)
    while (true) {
        val changes = awaitPointerEvent().changes
        if (changes.none { it.pressed }) break
        for (change in changes) {
            if (change.id !in starts) starts[change.id] = change.position
            val moved = change.position - (starts[change.id] ?: continue)
            if (change.isConsumed && change.previousPressed) {
                starts[change.id] = null
            } else if (change.pressed && abs(moved.x) > viewConfiguration.touchSlop && abs(moved.x) > abs(moved.y)) {
                change.consume()
                starts[change.id] = null
            }
        }
    }
}

/**
 * 目次の中身。**[onBack]（余白へ戻る）は補助の面、[onClose]（閉じる）はシートだけが渡す。**
 *
 * - [currentPressable] は今の紙を押せるか。補助の面では、本文に出ているノートを開き直すと読んでいた位置を失うので押せない
 * - [ears] は耳の行の場所を伝える先。机の横の払いが、耳を送る指と取り合わないために要る
 */
@Composable
internal fun FolderContentsFace(
    shown: ShownContents,
    onOpen: (RelatedNote) -> Unit,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    onClose: (() -> Unit)? = null,
    currentPressable: Boolean = false,
    ears: ContentsEars? = null
) {
    val (contents, current) = shown
    var last by rememberSaveable { mutableStateOf<OpenedTab?>(null) }
    val selected = openTabFor(contents, current, last)
    val opened = { tab: Int -> OpenedTab(contents.folder, current.value, contents.tabs[tab].folder) }
    SideEffect { last = opened(selected) }
    Column(modifier = modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        if (onBack != null) {
            AppTextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) {
                Icon(AppIcons.Back, contentDescription = null, tint = AccentText, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("余白へ戻る", color = AccentText, fontSize = 13.sp)
            }
        }
        ContentsHeader(contents, current, onOpen, onClose)
        val tabbed = contents.tabs.size > 1 || contents.tabs.single().name.isNotEmpty()
        if (tabbed) FolderTabs(contents.tabs, selected, onSelect = { last = opened(it) }, ears = ears) else FolderStub()
        FolderBody(
            tab = contents.tabs[selected],
            current = current,
            gridKey = "${contents.folder}/${contents.tabs[selected].folder}",
            tabbed = tabbed,
            currentPressable = currentPressable,
            onOpen = onOpen,
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(12.dp))
    }
}

/** 最後に開いていた耳。[tab] は子フォルダの名前（→ [FolderTab.folder]）、[current] はそのときの今のノート。 */
internal data class OpenedTab(val folder: String, val current: String, val tab: String) : Serializable

/**
 * 開く耳の番号。今のノートが替わったらその耳、まとまりの外（目次ノート）へ移ったときは開いていた耳のまま。
 * [last] は前のまとまりのものでも、もう無い耳のものでもありうる — 画面の作り直しと走査のし直しをまたいで残る。
 */
internal fun openTabFor(contents: FolderContents, current: DocumentRef, last: OpenedTab?): Int {
    val kept = last?.takeIf { it.folder == contents.folder }
        ?.let { opened -> contents.tabs.indexOfFirst { it.folder == opened.tab } }
        ?.takeIf { it >= 0 }
    return kept?.takeIf { last.current == current.value } ?: contents.tabOf(current) ?: kept ?: 0
}

/** 開いたフォルダの絵と題名。目次ノートが見つかっていて今のノートでなければ、題名を押すとそのノートを開く。 */
@Composable
private fun ContentsHeader(contents: FolderContents, current: DocumentRef, onOpen: (RelatedNote) -> Unit, onClose: (() -> Unit)?) {
    val target = contents.contentsNote?.takeIf { it.ref != current }
    Row(modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        val source = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .weight(1f)
                .then(
                    if (target == null) Modifier else Modifier.clickable(
                        interactionSource = source,
                        indication = FocusRing(RoundedCornerShape(8.dp)),
                        onClickLabel = "目次ノートを開く",
                        role = Role.Button
                    ) { onOpen(target) }
                )
                .heightIn(min = 48.dp)
                .pressShrink(source),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OpenFolderPicture(modifier = Modifier.padding(start = 4.dp).size(width = 46.dp, height = 38.dp))
            Text(
                text = breakable(contents.title),
                color = OnSurface,
                fontSize = 19.sp,
                lineHeight = 25.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false).padding(start = 12.dp)
            )
            if (target != null) {
                Icon(AppIcons.ChevronRight, contentDescription = null, tint = OnSurfaceMuted, modifier = Modifier.padding(start = 4.dp).size(16.dp))
            }
        }
        if (onClose != null) {
            AppTextButton(onClick = onClose) { Text("閉じる", color = AccentText, fontSize = 13.sp) }
        }
    }
}

/** 中の紙が覗く、開いたフォルダの絵。 */
@Composable
private fun OpenFolderPicture(modifier: Modifier) {
    val tones = FolderFace
    val page = ReadingCard
    val paths = remember { FOLDER_PATHS.map { addPathNodes(it).toPath() } }
    Canvas(modifier = modifier) {
        val (back, lines, front, edge) = paths
        scale(scaleX = size.width / 48f, scaleY = size.height / 40f, pivot = Offset.Zero) {
            drawPath(back, tones.iconBack)
            val middle = Offset(24f, 20f)
            rotate(-5f, middle) { drawRoundRect(tones.iconEdge, Offset(10f, 3.5f), Size(25f, 24f), CornerRadius(1.5f)) }
            rotate(4f, middle) {
                drawRoundRect(page, Offset(13f, 2.5f), Size(25f, 24f), CornerRadius(1.5f))
                drawPath(lines, tones.pageCorner, style = Stroke(width = 1.4f, cap = StrokeCap.Round))
            }
            drawPath(front, tones.iconFront)
            drawPath(edge, tones.iconEdge, style = Stroke(width = 1.3f, cap = StrokeCap.Round))
        }
    }
}

/** 背・紙の行・手前・手前の縁。48×40 の枠での形。 */
private val FOLDER_PATHS = listOf(
    "M4 10a4 4 0 0 1 4-4h10.3a4 4 0 0 1 2.9 1.2l2.7 2.8H40a4 4 0 0 1 4 4v18a4 4 0 0 1-4 4H8a4 4 0 0 1-4-4z",
    "M17 7.5h11 M17 11h16 M17 14.5h13",
    "M1.9 20.8a3.2 3.2 0 0 1 3.1-3.9h38a3.2 3.2 0 0 1 3.1 3.9l-2.8 12.1a4 4 0 0 1-3.9 3.1H8.6a4 4 0 0 1-3.9-3.1z",
    "M4.8 18h38.4"
)

/** 子フォルダの無いまとまりの耳。文字も操作も無く、フォルダの形だけを保つ。 */
@Composable
private fun FolderStub() {
    Box(
        modifier = Modifier
            .padding(start = 16.dp)
            .size(width = 76.dp, height = 16.dp)
            .background(FolderFace.front, RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
    )
}

/** 耳の行の場所。**耳が入りきって送れないときは、ほかの所と同じに払える。** */
internal class ContentsEars {
    var bounds: Rect = Rect.Zero
    var scroll: ScrollState? = null

    /** 画面の座標 [at] から始めた横の動きを、耳の行が送りに使うか。 */
    fun scrollAt(at: Offset): Boolean = scroll?.let { it.maxValue > 0 && bounds.contains(at) } == true
}

@Composable
private fun FolderTabs(tabs: List<FolderTab>, selected: Int, onSelect: (Int) -> Unit, ears: ContentsEars?) {
    val tones = FolderFace
    val scroll = rememberScrollState()
    if (ears != null) DisposableEffect(ears, scroll) {
        ears.scroll = scroll
        onDispose { ears.scroll = null }
    }
    Box(modifier = Modifier.fillMaxWidth().onGloballyPositioned { ears?.bounds = it.boundsInRoot() }) {
        // 耳の後ろに覗く、フォルダの背。
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(26.dp)
                .background(tones.tabs.first(), RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
        )
        Row(
            modifier = Modifier.horizontalScroll(scroll).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            tabs.forEachIndexed { index, tab ->
                FolderTabEar(tab, index == selected, tones.tabs[index % tones.tabs.size]) { onSelect(index) }
            }
        }
    }
}

/** 耳1つ。閉じた耳は短い番号だけ、開いた耳は名前を全部出す。読み上げはどちらも名前と枚数。 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FolderTabEar(tab: FolderTab, selected: Boolean, closedColor: Color, onClick: () -> Unit) {
    val tones = FolderFace
    val source = remember { MutableInteractionSource() }
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(selected) {
        if (selected) {
            // 開いた耳は名前の分だけ広がる。広がった後の幅で寄せる。
            withFrameNanos { }
            requester.bringIntoView()
        }
    }
    val color = if (selected) tones.front else closedColor
    Box(
        modifier = Modifier
            // 開いた耳の裾を、隣の耳の手前に描く。
            .zIndex(if (selected) 1f else 0f)
            .bringIntoViewRequester(requester)
            .drawWithCache {
                val top = if (selected) 0f else 6.dp.toPx()
                val ear = earPath(size, top, corner = 13.dp.toPx(), flare = if (selected) 10.dp.toPx() else 0f)
                onDrawBehind { drawPath(ear, color) }
            }
            .selectable(selected = selected, interactionSource = source, indication = FocusRing(RoundedCornerShape(13.dp)), role = Role.Tab, onClick = onClick)
            .clearAndSetSemantics { contentDescription = "${tab.name}、${tab.pages.size}枚" }
            .heightIn(min = 48.dp)
            // 開いた耳の名前は略さない。入りきらなければ耳の行を送って読む。
            .widthIn(min = 52.dp, max = if (selected) Dp.Unspecified else 240.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = if (selected) tab.name else tab.label,
            color = if (selected) OnSurface else tones.onTab,
            fontSize = 13.sp,
            fontFamily = if (selected) FontFamily.Default else FontFamily.Monospace,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = if (selected) 0.dp else 6.dp).pressShrink(source)
        )
    }
}

/** 上の2つの角が丸い耳。[flare] があれば、足もとを外へ広げて本体とつなぐ。 */
private fun earPath(size: Size, top: Float, corner: Float, flare: Float) = Path().apply {
    moveTo(-flare, size.height)
    quadraticTo(0f, size.height, 0f, size.height - flare)
    lineTo(0f, top + corner)
    quadraticTo(0f, top, corner, top)
    lineTo(size.width - corner, top)
    quadraticTo(size.width, top, size.width, top + corner)
    lineTo(size.width, size.height - flare)
    quadraticTo(size.width, size.height, size.width + flare, size.height)
    close()
}

/** 開いたフォルダの面と、その中の紙。 */
@Composable
private fun FolderBody(
    tab: FolderTab,
    current: DocumentRef,
    gridKey: String,
    tabbed: Boolean,
    currentPressable: Boolean,
    onOpen: (RelatedNote) -> Unit,
    modifier: Modifier
) {
    val tones = FolderFace
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(
        modifier = modifier.drawBehind {
            val corner = CornerRadius(16.dp.toPx())
            // 上の角の外に、フォルダの背を覗かせる。
            if (tabbed) drawRect(tones.tabs.first(), size = Size(size.width, corner.y))
            drawRoundRect(Brush.verticalGradient(listOf(tones.front, tones.frontLow)), cornerRadius = corner)
        }
    ) {
        val columns = pageColumns(maxWidth, fontScale)
        val at = tab.pages.indexOfFirst { it.note.ref == current }
        val pageHeight = PageHeight * fontScale.coerceIn(1f, 2f)
        val first = firstShownPage(at, columns, maxHeight, pageHeight)
        val ribbonPx = with(LocalDensity.current) { RibbonHeight.roundToPx() }
        val gridState = rememberSaveable(gridKey, saver = LazyGridState.Saver) { LazyGridState(first) }
        LaunchedEffect(gridState, at) {
            if (at < 0) return@LaunchedEffect
            val info = snapshotFlow { gridState.layoutInfo }.first { it.totalItemsCount == tab.pages.size }
            // 栞の見える所が入っていれば動かさない。
            val inSight = info.visibleItemsInfo.any { it.index == at && it.offset.y >= 0 && it.offset.y + ribbonPx <= info.viewportEndOffset }
            if (!inSight) gridState.scrollToItem(first)
        }
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            state = gridState,
            contentPadding = PaddingValues(start = 13.dp, end = 13.dp, top = PagesTop, bottom = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(PageGap),
            modifier = Modifier.fillMaxSize()
        ) {
            items(tab.pages, key = { it.note.ref.value }) { page ->
                val isCurrent = page.note.ref == current
                PageSheet(
                    page = page,
                    isCurrent = isCurrent,
                    height = pageHeight,
                    onClick = { onOpen(page.note) }.takeIf { !isCurrent || currentPressable }
                )
            }
        }
    }
}

private val PageHeight = 112.dp
private val PagesTop = 18.dp
private val PageGap = 12.dp
private val RibbonHeight = 27.dp

/** 耳を開いたときに最初に見せる紙。今の紙の1つ上の段からで、今の紙まで入らない高さなら今の紙の段から。今の紙（[at]）が無い耳は先頭から。 */
internal fun firstShownPage(at: Int, columns: Int, bodyHeight: Dp, pageHeight: Dp): Int {
    val fitsTwoRows = PagesTop + pageHeight * 2 + PageGap <= bodyHeight
    return (if (fitsTwoRows) at - columns else at).coerceAtLeast(0)
}

/** 紙を並べる列の数。題名が1行に数文字しか入らなくなる前に減らす。 */
internal fun pageColumns(width: Dp, fontScale: Float): Int = (width.value / (80f * fontScale)).toInt().coerceIn(2, 4)

/** 紙1枚。今の紙は少し浮かせて栞を挟み、読み上げでも「今のノート」と示す。[onClick] が無ければ押せない。 */
@Composable
private fun PageSheet(page: FolderPage, isCurrent: Boolean, height: Dp, onClick: (() -> Unit)?) {
    val source = remember { MutableInteractionSource() }
    val lift by animateFloatAsState(if (isCurrent) 1f else 0f, tween(280), label = "紙の浮き")
    val paper = ReadingCard
    val fold = FolderFace.pageCorner
    val ribbon = AccentSurface
    Box(
        modifier = Modifier
            .graphicsLayer { translationY = -5.dp.toPx() * lift }
            .fillMaxWidth()
            .then(
                if (onClick == null) Modifier.semantics(mergeDescendants = true) {}
                else Modifier.clickable(interactionSource = source, indication = FocusRing(PageShape), role = Role.Button, onClick = onClick)
            )
            .semantics { if (isCurrent) stateDescription = "今のノート" }
            .pressShrink(source)
            .shadow(elevation = 1.dp + 5.dp * lift, shape = PageShape, clip = false)
            .background(paper, PageShape)
            .drawWithCache {
                val corner = PageFold.toPx()
                val turned = Path().apply {
                    moveTo(size.width - corner, 0f)
                    lineTo(size.width, corner)
                    lineTo(size.width - corner + 2.dp.toPx(), corner)
                    quadraticTo(size.width - corner, corner, size.width - corner, corner - 2.dp.toPx())
                    close()
                }
                val mark = ribbonPath(left = size.width - 28.dp.toPx(), top = -5.dp.toPx(), width = 11.dp.toPx(), height = RibbonHeight.toPx())
                onDrawWithContent {
                    drawPath(turned, fold)
                    drawContent()
                    if (lift > 0f) drawPath(mark, ribbon, alpha = lift)
                }
            }
            .height(height)
            .padding(start = 8.dp, end = 8.dp, top = 9.dp, bottom = 6.dp)
    ) {
        Column {
            // 番号の無い紙も、題名の頭の高さをそろえる。
            Text(
                text = page.number.orEmpty(),
                color = OnSurfaceMuted,
                fontSize = 11.sp,
                lineHeight = 14.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                modifier = Modifier.padding(end = if (isCurrent) 24.dp else PageFold)
            )
            Text(
                text = breakable(page.title),
                color = OnSurface,
                fontSize = 12.sp,
                lineHeight = 15.5.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 6.dp)
            )
        }
    }
}

private val PageFold = 14.dp

/** 右上を折った紙の形。 */
private val PageShape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val fold = with(density) { PageFold.toPx() }
        return Outline.Generic(Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width - fold, 0f)
            lineTo(size.width, fold)
            lineTo(size.width, size.height)
            lineTo(0f, size.height)
            close()
        })
    }
}

/** 下の端を切り込んだ栞。 */
private fun ribbonPath(left: Float, top: Float, width: Float, height: Float) = Path().apply {
    moveTo(left, top)
    lineTo(left + width, top)
    lineTo(left + width, top + height)
    lineTo(left + width / 2, top + height - width * 0.42f)
    lineTo(left, top + height)
    close()
}

/** `_` の後ろで折り返せるようにした表示用の文字。長い英語の名前が語の途中で割れるのを防ぐ。 */
private fun breakable(text: String): String = text.replace("_", "_\u200B")
