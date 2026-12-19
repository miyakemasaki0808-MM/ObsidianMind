package com.example.newproject.ui

import com.example.newproject.ui.component.FocusCircle
import androidx.compose.foundation.indication
import androidx.compose.runtime.SideEffect
import com.example.newproject.ui.component.bottomBarMotion
import androidx.compose.foundation.interaction.MutableInteractionSource
import com.example.newproject.ui.component.pressShrink
import com.example.newproject.ui.component.retreatsBottomBar
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.example.newproject.ui.component.BottomBarCover
import com.example.newproject.ui.component.BottomBarTab
import com.example.newproject.ui.component.FloatingBottomBar
import com.example.newproject.ui.component.LocalBottomBarCover
import com.example.newproject.ui.component.screenContentPadding
import com.example.newproject.ui.component.steadyInsets
import com.example.newproject.ui.screen.DESK_BAR_HIDE_MILLIS
import com.example.newproject.ui.screen.DESK_MOTION_MILLIS
import com.example.newproject.ui.screen.ReaderChoice
import com.example.newproject.ui.screen.ReaderRegion
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.example.newproject.ui.theme.AccentText
import com.example.newproject.ui.theme.AccentTint
import com.example.newproject.ui.theme.AppGradient
import com.example.newproject.ui.theme.BarGlass
import com.example.newproject.ui.theme.BarHairline
import com.example.newproject.ui.theme.OnSurfaceMuted
import androidx.compose.material3.Icon
import com.example.newproject.ui.icon.AppIcons
import androidx.compose.ui.graphics.vector.ImageVector
import kotlin.math.roundToInt

/** トップレベルのタブ。route は NavHost のルート名と一致させる。**行き先の単一の定義元**で、見開きはここに足さない（→ [RailItem]）。 */
enum class AppDestination(val route: String, val label: String) {
    Note("note", "ノート"),
    Search("search", "さがす"),
    Related("related", "関連"),
    Ai("ai", "AI"),
    Options("options", "オプション")
}

/**
 * レールの項目。行き先のタブと、ノートの行き先の中の読む形を選ぶ「見開き」（→ features/note_spread.md §8 判断13）。
 * 見開きは NavHost の行き先ではない — ノートのタブと本文の一覧の状態と位置の口を1組のまま共有する。
 */
internal sealed interface RailItem {
    data class Tab(val destination: AppDestination) : RailItem
    data object Spread : RailItem
}

/** 見開きのタブの名前。記号は開いた本で、冊子のボタンの重ねた本と分ける（→ features/note_spread.md §5「見開きのタブ」）。 */
internal const val SPREAD_TAB_LABEL = "見開き"

/** レールの並び。**見開きは「ノート」のすぐ下で、見開きのタブを出す窓だけ**（→ `canShowSpreadTab`）。下のバーは行き先の5つのまま。 */
internal fun railItems(spreadTab: Boolean): List<RailItem> = AppDestination.entries.flatMap { dest ->
    if (dest == AppDestination.Note && spreadTab) listOf(RailItem.Tab(dest), RailItem.Spread) else listOf(RailItem.Tab(dest))
}

/** レールで選んでいる項目か。ノートの行き先では、読む形が見開きなら見開き、そうでなければノート。 */
internal fun railItemSelected(item: RailItem, currentRoute: String?, spreadChosen: Boolean): Boolean = when (item) {
    is RailItem.Tab -> currentRoute == item.destination.route && !(item.destination == AppDestination.Note && spreadChosen)
    RailItem.Spread -> currentRoute == AppDestination.Note.route && spreadChosen
}

/** レールで「ノート」か「見開き」を押した後の選択（→ [readerChoiceAfterRailTap]）。[closesDesk] は利用者が机をしまったか（並べ読みも終える）。 */
internal data class RailTap(val choice: ReaderChoice, val closesDesk: Boolean)

/**
 * レールの「ノート」（[spread] が偽）か「見開き」を押した。読む形をそれに替える。
 * **ノートの行き先で押したら机をしまう**（重ねたレールは机と見開きの帯にだけ出る → features/margin_pane.md §5.4）。✎ でしまうのと同じ扱いで、並べ読みも終える。
 * ほかのタブから押したときは机の開閉を変えない — ほかのタブとの往復では机へ戻る。
 */
internal fun readerChoiceAfterRailTap(choice: ReaderChoice, spread: Boolean, fromNoteRoute: Boolean): RailTap {
    val closesDesk = fromNoteRoute && choice.paneOpen
    return RailTap(ReaderChoice(paneOpen = choice.paneOpen && !closesDesk, spreadSelected = spread), closesDesk)
}

/**
 * 画面幅に応じてタブUIを切り替えるアプリの外殻。
 * Expanded（Fold展開など）は左サイドの NavigationRail、それ以外は下に浮かぶタブバー（→ [FloatingBottomBar]）。
 * タブ以外のルート（全画面・冊子など）ではバー/レールを出さない。
 * ノートタブで机の形（余白ペイン・本文の見開き）が出ている間はレールを畳み、帯が出ている間だけ重ねて出す（→ [showsRail]・[overlaysRail]）。
 * 縦の折り目のある開いた窓のレールには、ノートのすぐ下に見開きのタブを足す（→ [railItems]）。本文領域を測る見えない箱も置き、
 * ペインを出せる窓と見開きのタブを出す窓はその寸法で決める（→ [ReaderRegion]）。
 *
 * **[content] は、どの形でも「最初の子」として同じ位置で呼ぶ。** `rememberSaveable` は呼び出し位置で保存先を
 * 決め、その位置には**前にある兄弟グループの数**も入る。形ごとに呼ぶ場所を分けたり、条件付きのレールを前に
 * 置いたりすると、Fold の開閉（Activity の作り直し）で NavHost 配下の保存値が形ごとに別々に戻り、
 * 全画面へ移るときは NavHost ごと作り直されて各ルートの保存値が消える（→ features/margin_pane.md §11）。
 * レールとバーは [content] の**後ろ**に組み立て、並べる位置は [ScaffoldLayout] が決める。
 *
 * Scaffold を使わず手動レイアウトにしているのは、各タブが `safeDrawingPadding()` で
 * インセットを処理するため、Scaffold の contentPadding と二重付与になるのを避ける狙い。
 * **下のタブバーは本文の高さを取らない。** 本文は窓の下端まで組み、バーが覆う高さ（[BottomBarCover]）は各画面が末尾の余白で空ける。
 * バー/レール自身はシステムバーを避ける。レールを出している間は、レールが覆う幅だけ始まりの側の Insets を外殻が消費する（→ [RailCover]）。
 */
@OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
@Composable
internal fun AppScaffold(
    windowSizeClass: WindowSizeClass,
    navController: NavHostController,
    snackbarHostState: SnackbarHostState,
    /** ノートタブが机の形（余白ペイン・本文の見開き）を出しているか。出ている間はレールを畳む。 */
    notePaneVisible: Boolean,
    /** 机の形で、つまみで呼ぶ帯が出ているか。出ている間はレールを左端に重ねて出す（→ [overlaysRail]）。 */
    noteBarShown: Boolean = false,
    /** 重ねて出したレールでタブを押した。帯をしまわせる。 */
    onOverlayRailTab: () -> Unit = {},
    /** レールに見開きのタブを出す窓か（→ `canShowSpreadTab`）。 */
    spreadTab: Boolean = false,
    /** ノートの行き先の読む形が見開きか。 */
    spreadSelected: Boolean = false,
    /** レールの「ノート」（偽）か「見開き」（真）を押した。[fromNoteRoute] はノートの行き先で押したか（→ [readerChoiceAfterRailTap]）。 */
    onSelectReading: (spread: Boolean, fromNoteRoute: Boolean) -> Unit = { _, _ -> },
    /** 本文領域を測った（→ [ReaderRegion]）。ペインを出せる窓と見開きのタブを出す窓は、外殻がこれで決める。 */
    onReaderRegion: (ReaderRegion) -> Unit = {},
    /** ノートタブの余白メモのシートが出ているか。出ている間は下のタブバーを退かせる（→ [showsBottomBar]）。 */
    memoSheetShown: Boolean = false,
    content: @Composable (Modifier) -> Unit
) {
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val isTabRoute = AppDestination.entries.any { it.route == currentRoute }
    val useRail = windowSizeClass.widthSizeClass == WindowWidthSizeClass.Expanded
    val items = railItems(spreadTab)
    val spreadChosen = spreadSelected && spreadTab
    val selectRailItem: (RailItem) -> Unit = { item ->
        val onNote = currentRoute == AppDestination.Note.route
        when (item) {
            is RailItem.Tab -> {
                if (item.destination == AppDestination.Note) onSelectReading(false, onNote)
                navController.navigateToTab(item.destination)
            }
            RailItem.Spread -> {
                onSelectReading(true, onNote)
                navController.navigateToTab(AppDestination.Note)
            }
        }
    }
    val density = LocalDensity.current
    val railShown = showsRail(isTabRoute, useRail, currentRoute, notePaneVisible)
    // レールが覆う幅。各タブの `safeDrawingPadding()` がレールの下の切り欠きをレールの右にもう一度空けないよう、本文と測る箱で消費する（→ RailCover）。
    val bodyCover = remember { RailCover() }
    val probeCover = remember { RailCover() }
    val bottomCover = remember { BottomBarCover() }
    SideEffect { bottomCover.noteInFront = currentRoute == AppDestination.Note.route }
    val bottomBarShown = showsBottomBar(isTabRoute, useRail, currentRoute, memoSheetShown, bottomCover.readingAhead)

    // 1で出ている、0で窓の下へ退いている。
    val bottomBarPresence = animateFloatAsState(
        targetValue = if (bottomBarShown) 1f else 0f,
        animationSpec = bottomBarMotion(bottomBarShown),
        label = "bottomBar"
    )

    // 半透明のタブバーとレールの後ろに、タブの画面と同じ地を敷く。
    Box(modifier = Modifier.fillMaxSize().background(AppGradient)) {
        ScaffoldLayout(
            body = {
                CompositionLocalProvider(LocalBottomBarCover provides bottomCover.takeIf { !useRail }) {
                    content(Modifier.fillMaxSize().consumeWindowInsets(bodyCover))
                }
            },
            rail = if (railShown) {
                { TabRail(items, currentRoute, spreadChosen, selectRailItem) }
            } else null,
            // 帯と同時に、左の縁から滑り込む（→ features/note_spread.md §8 判断3）。しまうのも帯と同じ速さ。
            overlayRail = if (isTabRoute && useRail && currentRoute == AppDestination.Note.route) {
                {
                    AnimatedVisibility(
                        visible = overlaysRail(isTabRoute, useRail, currentRoute, notePaneVisible, noteBarShown),
                        enter = slideInHorizontally(
                            initialOffsetX = { -it },
                            animationSpec = tween(DESK_MOTION_MILLIS, easing = FastOutSlowInEasing)
                        ),
                        exit = slideOutHorizontally(
                            targetOffsetX = { -it },
                            animationSpec = tween(DESK_BAR_HIDE_MILLIS, easing = FastOutLinearInEasing)
                        )
                    ) {
                        TabRail(items, currentRoute, spreadChosen) { item ->
                            onOverlayRailTab()
                            selectRailItem(item)
                        }
                    }
                }
            } else null,
            // 退かせている間も組んだままにし、高さを測り続ける（→ BottomBarCover.barHeight）。読み上げには出さない。
            bottomBar = if (!useRail) {
                {
                    Box(modifier = if (bottomBarShown) Modifier else Modifier.clearAndSetSemantics {}) {
                        FloatingBottomBar(
                            tabs = AppDestination.entries.map { dest ->
                                val selected = currentRoute == dest.route
                                BottomBarTab(dest.label, tabIcon(RailItem.Tab(dest), selected), selected) { navController.navigateToTab(dest) }
                            },
                            enabled = bottomBarShown
                        )
                    }
                }
            } else null,
            bottomBarShown = bottomBarShown,
            bottomBarPresence = { bottomBarPresence.value },
            // レールを出していない間（机・見開き・タブ以外のルート）も、出したときと同じ項目のレールを見えないまま組んで幅だけ測る。
            // 定数の80dpでは足りない — レールは最小80dpで、ラベルの幅（文字の倍率）や左の Insets で広がる（→ features/margin_pane.md §5.4）。
            railMeasure = if (useRail) {
                { TabRail(items, currentRoute, spreadChosen) {} }
            } else null,
            // ノートの画面と同じ取り方で本文領域を測る（レールがある状態・キーボードを除く → features/margin_pane.md §5.4）。
            // レールがある状態の本文と同じく、レールが覆う幅だけ切り欠きを消費する。
            probe = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .consumeWindowInsets(probeCover)
                        .windowInsetsPadding(steadyInsets().union(bottomCover.reserved))
                        .screenContentPadding()
                        .onGloballyPositioned { coordinates ->
                            with(density) {
                                onReaderRegion(
                                    ReaderRegion(
                                        widthDp = coordinates.size.width.toDp().value,
                                        heightDp = coordinates.size.height.toDp().value,
                                        startDp = coordinates.positionInWindow().x.toDp().value
                                    )
                                )
                            }
                        }
                )
            },
            bodyCover = bodyCover,
            probeCover = probeCover,
            bottomCover = bottomCover
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                // タブバーの無い画面とレールの窓では、システムバーを避ける。
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom).union(bottomCover))
                .padding(bottom = 16.dp)
        )
    }
}

/**
 * レールを本文の横に並べて出すか。**ノートタブで机の形（余白ペイン・本文の見開き）が出ている間は畳む**（→ features/margin_pane.md §5.1）。
 * レールが本文の列の幅を取り、折り目で割った本文がペインより細くなる。畳めば本文とペイン（見開きの左右のページ）がほぼ等しくなる。
 * 見出しの行の操作は本文の列の上にあって幅を取らないので、畳まない。
 * 畳んでいる間は下のバーも出さない — タブへの道は、帯を出すと重ねて出すレール（→ [overlaysRail]）。
 */
internal fun showsRail(isTabRoute: Boolean, useRail: Boolean, currentRoute: String?, notePaneVisible: Boolean): Boolean =
    isTabRoute && useRail && !(currentRoute == AppDestination.Note.route && notePaneVisible)

/**
 * レールを本文の上に重ねて出すか。**机の形でレールを畳んでいる間、帯が出ているときだけ**（→ features/note_spread.md §8 判断3）。
 * 見開きにはペインをしまう先が無く、タブへの道がここしか無い。重ねるだけで本文の幅は変えない（帯を出すたびに並べ直さない）。
 */
internal fun overlaysRail(isTabRoute: Boolean, useRail: Boolean, currentRoute: String?, notePaneVisible: Boolean, noteBarShown: Boolean): Boolean =
    isTabRoute && useRail && currentRoute == AppDestination.Note.route && notePaneVisible && noteBarShown

/**
 * 下に浮かぶタブバーを出すか。**ノートタブで余白メモのシートが出ている間は退かせる** — シートは窓の下端から出るので、
 * 出したままだと入力欄と重なる。シートを閉じると戻る。本文を読み進めている間（[readingAhead]）も退かせる（→ [retreatsBottomBar]）。レールの窓にはバーが無い。
 */
internal fun showsBottomBar(isTabRoute: Boolean, useRail: Boolean, currentRoute: String?, memoSheetShown: Boolean, readingAhead: Boolean): Boolean =
    isTabRoute && !useRail && !(currentRoute == AppDestination.Note.route && (memoSheetShown || readingAhead))

@Composable
private fun TabRail(items: List<RailItem>, currentRoute: String?, spreadChosen: Boolean, onSelect: (RailItem) -> Unit) {
    val hairline = BarHairline
    NavigationRail(
        containerColor = BarGlass,
        // 本文との境は、右の縁の細い線だけで示す。
        modifier = Modifier.drawWithContent {
            drawContent()
            val line = 0.5.dp.toPx().coerceAtLeast(1f)
            val x = if (layoutDirection == LayoutDirection.Ltr) size.width - line else 0f
            drawRect(hairline, topLeft = Offset(x, 0f), size = Size(line, size.height))
        }
    ) {
        items.forEach { item ->
            val selected = railItemSelected(item, currentRoute, spreadChosen)
            val source = remember { MutableInteractionSource() }
            NavigationRailItem(
                selected = selected,
                onClick = { onSelect(item) },
                interactionSource = source,
                icon = { Box(modifier = Modifier.indication(source, FocusCircle).pressShrink(source)) { TabIcon(item, selected) } },
                label = { Box(modifier = Modifier.pressShrink(source)) { TabLabel(if (item is RailItem.Tab) item.destination.label else SPREAD_TAB_LABEL) } },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = AccentText,
                    selectedTextColor = AccentText,
                    unselectedIconColor = OnSurfaceMuted,
                    unselectedTextColor = OnSurfaceMuted,
                    indicatorColor = AccentTint
                )
            )
        }
    }
}

/**
 * 左にレール、残りに本文、その下端に重ねてバーを置く。**組み立ての順は本文が先**で、並べる位置だけをここで決める
 * （→ [AppScaffold]）。レールとバーはどちらか一方か、どちらも無い。
 * 重ねるレール（[overlayRail]）は本文の幅を取らず、本文の上の左端に置く。
 * [probe] は本文領域を測る見えない箱で、**レールの有無によらずレールがある状態の位置と幅**に置く。レールを出していない間は
 * [railMeasure]（同じ項目のレール）を測るだけ測って置かず、その幅を除く。
 */
@Composable
private fun ScaffoldLayout(
    body: @Composable () -> Unit,
    rail: (@Composable () -> Unit)?,
    overlayRail: (@Composable () -> Unit)?,
    bottomBar: (@Composable () -> Unit)?,
    bottomBarShown: Boolean,
    bottomBarPresence: () -> Float,
    railMeasure: (@Composable () -> Unit)?,
    probe: @Composable () -> Unit,
    bodyCover: RailCover,
    probeCover: RailCover,
    bottomCover: BottomBarCover
) {
    Layout(
        content = {
            Box(modifier = Modifier.layoutId(SLOT_CONTENT)) { body() }
            if (rail != null) Box(modifier = Modifier.layoutId(SLOT_RAIL)) { rail() }
            if (bottomBar != null) Box(modifier = Modifier.layoutId(SLOT_BAR)) { bottomBar() }
            if (overlayRail != null) Box(modifier = Modifier.layoutId(SLOT_OVERLAY_RAIL)) { overlayRail() }
            if (rail == null && railMeasure != null) {
                // 測るだけで置かない（描かず、指も受けない）。読み上げにも出さない。
                Box(modifier = Modifier.layoutId(SLOT_RAIL_MEASURE).clearAndSetSemantics {}) { railMeasure() }
            }
            Box(modifier = Modifier.layoutId(SLOT_PROBE)) { probe() }
        },
        modifier = Modifier.fillMaxSize()
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val railPlaceable = measurables.firstOrNull { it.layoutId == SLOT_RAIL }
            ?.measure(Constraints(maxWidth = width, minHeight = height, maxHeight = height))
        val barPlaceable = measurables.firstOrNull { it.layoutId == SLOT_BAR }
            ?.measure(Constraints(minWidth = width, maxWidth = width, maxHeight = height))
        val railWidth = railPlaceable?.width ?: 0
        // 本文を測る前に書く — 本文の中の余白は測るときにこの幅と高さを読む。
        bodyCover.width = railWidth
        // 覆う高さは、退く動きを待たずに0へ落とす。
        bottomCover.barHeight = barPlaceable?.height ?: 0
        bottomCover.shown = bottomBarShown
        val contentPlaceable = measurables.first { it.layoutId == SLOT_CONTENT }
            .measure(Constraints.fixed((width - railWidth).coerceAtLeast(0), height))
        val overlayPlaceable = measurables.firstOrNull { it.layoutId == SLOT_OVERLAY_RAIL }
            ?.measure(Constraints(maxWidth = width, minHeight = height, maxHeight = height))
        // レールがある状態の幅。出しているレールがあればその幅、無ければ見えないまま組んだレールの幅（どちらも同じ項目）。
        val probeRail = railPlaceable?.width
            ?: measurables.firstOrNull { it.layoutId == SLOT_RAIL_MEASURE }
                ?.measure(Constraints(maxWidth = width, minHeight = height, maxHeight = height))?.width
            ?: 0
        probeCover.width = probeRail
        val probePlaceable = measurables.first { it.layoutId == SLOT_PROBE }
            .measure(Constraints.fixed((width - probeRail).coerceAtLeast(0), height))
        layout(width, height) {
            probePlaceable.placeRelative(probeRail, 0)
            railPlaceable?.placeRelative(0, 0)
            contentPlaceable.placeRelative(railWidth, 0)
            val barPresence = bottomBarPresence()
            // 退ききったら置かない（描かず、指も受けない）。
            if (barPlaceable != null && barPresence > 0f) barPlaceable.placeRelative(0, height - (barPlaceable.height * barPresence).roundToInt())
            // 本文より後に置く — 後に置いたものが上に描かれる。
            overlayPlaceable?.placeRelative(0, 0)
        }
    }
}

private const val SLOT_CONTENT = "content"
private const val SLOT_RAIL = "rail"
private const val SLOT_BAR = "bar"
private const val SLOT_OVERLAY_RAIL = "overlayRail"
private const val SLOT_PROBE = "probe"
private const val SLOT_RAIL_MEASURE = "railMeasure"

/**
 * レールが窓の始まりの側を覆う幅（px）。外殻が測るたびに書き、本文と測る箱はこの幅だけ始まりの側の Insets を消費する
 * （→ features/margin_pane.md §5.4）。**消費するのはレールが実際に覆う幅まで** — 既定のレールはシステムバーしか避けず、
 * 切り欠きを含まないので、レールより深い切り欠きの残りは本文が避ける。レールを出していない間は0。
 * 子の `windowInsetsPadding` は測るときに読むので、外殻は本文と測る箱を測る前に書く。
 */
@Stable
internal class RailCover : WindowInsets {
    var width by mutableIntStateOf(0)

    override fun getLeft(density: Density, layoutDirection: LayoutDirection) = if (layoutDirection == LayoutDirection.Ltr) width else 0
    override fun getTop(density: Density) = 0
    override fun getRight(density: Density, layoutDirection: LayoutDirection) = if (layoutDirection == LayoutDirection.Rtl) width else 0
    override fun getBottom(density: Density) = 0
}

/** タブの記号。選んでいる間は塗りの絵にする。名前はラベルが読み上げるので、記号は読み上げに出さない。 */
@Composable
private fun TabIcon(item: RailItem, selected: Boolean) {
    Icon(imageVector = tabIcon(item, selected), contentDescription = null, modifier = Modifier.size(24.dp))
}

private fun tabIcon(item: RailItem, selected: Boolean): ImageVector = when (item) {
    RailItem.Spread -> if (selected) AppIcons.SpreadSelected else AppIcons.Spread
    is RailItem.Tab -> when (item.destination) {
        AppDestination.Note -> if (selected) AppIcons.NoteSelected else AppIcons.Note
        AppDestination.Search -> if (selected) AppIcons.SearchSelected else AppIcons.Search
        AppDestination.Related -> if (selected) AppIcons.RelatedSelected else AppIcons.Related
        AppDestination.Ai -> if (selected) AppIcons.AiSelected else AppIcons.Ai
        AppDestination.Options -> if (selected) AppIcons.OptionsSelected else AppIcons.Options
    }
}

@Composable
private fun TabLabel(text: String) {
    Text(text, fontSize = 11.sp, fontWeight = FontWeight.Medium)
}

/**
 * タブ切替。バックスタックを積まず状態を保存/復元する標準構成。
 * MainActivity 側（検索・関連からノートを開く導線）でも共用する。
 */
internal fun NavHostController.navigateToTab(dest: AppDestination) {
    navigate(dest.route) {
        popUpTo(graph.startDestinationId) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}
