package com.example.newproject.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import com.example.newproject.ui.theme.AccentText
import com.example.newproject.ui.theme.DeskGrip
import com.example.newproject.ui.theme.Panel
import com.example.newproject.ui.theme.ReadingGround
import com.example.newproject.ui.theme.ReadingGroundStops
import com.example.newproject.ui.theme.diagonalGradientOver
import kotlin.math.abs

// 開いた Fold で ✎ を押した後の「机の画面」の操作（→ features/margin_pane.md §5.1）。
// 机の画面では本文とペインを同じ大きさで並べ、見出しと操作の行は出さない。
// 折り目の右の面の上のつまみを押すか下へ払うと、操作の帯が面の上に重なって出る。帯の出し入れで本文とペインの大きさは変えない。
// つまみと帯は面の外に置く — 片側を1画面にしても、同じ場所に残して2面へ戻す口を隠さない（→ features/margin_pane.md §5.1）。

/** つまみに触れて離したときの扱い。 */
internal enum class DeskBarGesture {
    /** 動かさずに離した。押した扱い。 */
    Tap,
    Show,
    Hide,
    None
}

/**
 * つまみに触れて離したときの扱いを決める。[moved] は指が触れた位置から動いたと言える距離（タッチスロップ）を越えたか、
 * [vertical] は越えた時点で縦に払っていたか（→ [isVerticalSwipe]）、[dragDp] は触れた位置から離した位置までの縦の距離
 * （下向きが正）、[velocityDpPerSec] は離したときの縦の速さ。
 *
 * **横に払ったときは、縦に少しずれていても帯の操作にしない。** 縦の成分だけを見ると、横へ払うつもりの指で帯が開閉する
 * （縦は操作を呼び、横は片側を広げる、と分けているため）。
 * **縦なら、距離か速さのどちらかで決める。** 短く素早く払う（フリック）は距離が足りなくても開閉する — 距離だけで決めると、
 * 短く素早く払っても何も起きない。向きは距離の符号で決め、速さが逆向きなら数えない。
 */
internal fun deskBarGestureFor(moved: Boolean, vertical: Boolean, dragDp: Float, velocityDpPerSec: Float): DeskBarGesture = when {
    !moved -> DeskBarGesture.Tap
    !vertical -> DeskBarGesture.None
    dragDp > 0f && (dragDp >= DESK_BAR_SWIPE_DP || velocityDpPerSec >= DESK_BAR_FLING_DP_PER_SEC) -> DeskBarGesture.Show
    dragDp < 0f && (dragDp <= -DESK_BAR_SWIPE_DP || velocityDpPerSec <= -DESK_BAR_FLING_DP_PER_SEC) -> DeskBarGesture.Hide
    else -> DeskBarGesture.None
}

/**
 * 指が動いたと言えた時点の移動（[dx], [dy]）から、縦に払っているかを決める。**縦が横より大きいときだけ縦**で、斜め45度は縦にしない。
 * 向きは動き始めで決め、払っている途中で縦横を入れ替えない（スクロールと同じ決め方）。
 */
internal fun isVerticalSwipe(dx: Float, dy: Float): Boolean = abs(dy) > abs(dx)

/** 速さが足りないときに、帯を出し入れするのに払う距離。 */
internal const val DESK_BAR_SWIPE_DP = 24f

/** 距離が足りなくても出し入れする速さ。Material3 のシートが払いで開閉する速さ（125dp/秒）にそろえる。 */
internal const val DESK_BAR_FLING_DP_PER_SEC = 125f

/**
 * 帯が降りて出る時間と、仕切りが滑る時間。机の画面で動くものはこの速さにそろえ、終わりで減速する。
 */
internal const val DESK_MOTION_MILLIS = 250

/** 帯が巻き上がってしまう時間。出るときより短い — しまうのは読むことへ戻る操作なので、待たせない。 */
internal const val DESK_BAR_HIDE_MILLIS = 200

/**
 * 机の画面で、本文とペインの上に置く余白の高さ。**両方に同じだけ置く** — 片方にだけ置くと上端がずれ、同じ大きさに見えない。
 * 折り目の右ではここがつまみになり、払い始められる高さを兼ねる（触れる部品の下限 48dp）。
 */
internal val DeskStripHeight = 48.dp

/**
 * 折り目の右の面の上のつまみ。**押すか、下へ払うと帯を出す**（→ features/margin_pane.md §5.1）。
 * 本文の縦のスクロールと取り合わないよう、縦の払いはここでだけ受ける（横の払いは面のどこからでも受ける → [detectDeskSpread]）。
 * **読み上げ（TalkBack）からは「操作を出す」の操作で開く。** これを外すと帯の ✎ にも届かず、机の画面から抜けられない。
 * 読み込み中は端にくるくるを出す — 帯がしまわれている間も、次のノートを読んでいることが分かるように。
 */
@Composable
internal fun DeskGripStrip(
    loading: Boolean,
    onShow: () -> Unit,
    /** 机の広げ方。見開き（片側を1画面にする操作が無い）では null。 */
    spread: DeskSpread?,
    onSpread: (DeskSpread) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnShow by rememberUpdatedState(onShow)
    val currentOnSpread by rememberUpdatedState(onSpread)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(DeskStripHeight)
            .pointerInput(Unit) {
                detectDeskGrip { gesture -> if (gesture.opensBarOnGrip()) currentOnShow() }
            }
            .semantics {
                role = Role.Button
                contentDescription = "操作を出す"
                onClick(label = "操作を出す") {
                    currentOnShow()
                    true
                }
                // 片側を1画面にする横の払いも、読み上げ中は払えないので操作として置く（→ deskSpreadActionsFor）。
                customActions = (spread?.let { deskSpreadActionsFor(it) } ?: emptyList()).map { (label, next) ->
                    CustomAccessibilityAction(label) {
                        currentOnSpread(next)
                        true
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        GripPill()
        if (loading) {
            Surface(color = Panel, shape = CircleShape, modifier = Modifier.align(Alignment.CenterEnd).padding(end = 4.dp)) {
                CircularProgressIndicator(color = AccentText, strokeWidth = 2.dp, modifier = Modifier.padding(6.dp).size(16.dp))
            }
        }
    }
}

/**
 * つまみの上の余白も、払い始める場所に含める。**画面の上の縁から引き下ろしても帯が出る**ようにするため。
 * つまみの上には切り欠きを避ける余白と画面の余白があり、上のほうから引き下ろすと指がそこに置かれる。
 * ここを受けないと、上のほうから引き下ろしても帯が出ない。
 *
 * つまみの真上に置き、[reachAbove] だけ上へはみ出させる。余白ペインの中身はシートの器（切り取りをする面）の内側にあるので、
 * **器の外に置かないと、はみ出した分が指を受け取らない。** 帯が出ている間は置かない — 帯の上の操作を横取りする。
 *
 * **押して開くのは、つまみの段だけ。** 上の余白は見た目に何も無いので、触れただけで開くと驚く。
 */
@Composable
internal fun DeskGripReach(reachAbove: Dp, start: Dp, width: Dp, onShow: () -> Unit, onSpread: (DeskSpreadGesture) -> Unit) {
    val currentOnShow by rememberUpdatedState(onShow)
    val currentOnSpread by rememberUpdatedState(onSpread)
    Box(
        modifier = Modifier
            .offset(x = start, y = -reachAbove)
            .width(width)
            .height(reachAbove + DeskStripHeight)
            // 面の上に重ねて置くので、ここで払い始めた指は面へ届かない。横の払いもここで受ける。
            .pointerInput(Unit) { detectDeskSpread { gesture -> currentOnSpread(gesture) } }
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().height(reachAbove).pointerInput(Unit) {
                detectDeskGrip { gesture -> if (gesture == DeskBarGesture.Show) currentOnShow() }
            }
        )
        Box(
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(DeskStripHeight).pointerInput(Unit) {
                detectDeskGrip { gesture -> if (gesture.opensBarOnGrip()) currentOnShow() }
            }
        )
    }
}

/** つまみの段で、帯を出す扱いか。 */
private fun DeskBarGesture.opensBarOnGrip(): Boolean = this == DeskBarGesture.Show || this == DeskBarGesture.Tap

/**
 * 本文の上に重なって出る操作の帯。中身は今の見出しの行と同じ並びで、**ボタンの位置を探し直さない。**
 * **帯のどこからでも上へ払うとしまう。** 下端のつまみは押してもしまう。
 * ボタンの上から払い始めても、そのボタンは押さない — 帯が子より先に指を見て、動いたと言えた時点で使うので、
 * ボタンは押下を取り消す。
 *
 * **地は画面の地と同じグラデーションを、画面の中のこの帯の位置から描く**（[backdrop]・[deskBackdropInBar]）。
 * 端点を地の箱の角に置いて渡す — 端点を描く大きさに任せると、藍から珊瑚色までの全部が帯の中へ縮まり、後ろの背景とつながらない。
 * 降りる途中も地は画面に留まり、背景が降りてくるように見える。
 * 下端には薄い影を落とし、本文との境目にする。**中身は帯の枠で切る** — 溝とペインの上へかけない。
 * 影は帯の外へ落ちるので、その分だけ下に余白を取る（帯を出し入れする器は、上の縁で切るために自分の外を切る）。
 */
@Composable
internal fun DeskBar(onHide: () -> Unit, backdrop: DeskBackdrop, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val currentOnHide by rememberUpdatedState(onHide)
    val stops = ReadingGroundStops
    var origin by remember { mutableStateOf(Offset.Zero) }
    Column(
        modifier = modifier
            .padding(bottom = DeskBarShadowRoom)
            .fillMaxWidth()
            .onGloballyPositioned { origin = it.positionInWindow() }
            .shadow(DeskBarElevation, RectangleShape, clip = false)
            .clipToBounds()
            .drawBehind { drawRect(diagonalGradientOver(stops, deskBackdropInBar(backdrop.origin, backdrop.size, origin))) }
            .pointerInput(Unit) {
                detectDeskGrip(PointerEventPass.Initial) { gesture -> if (gesture == DeskBarGesture.Hide) currentOnHide() }
            }
    ) {
        content()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                // 払ってしまうのは帯が受ける。ここは押してしまう分だけ。
                .pointerInput(Unit) {
                    detectDeskGrip { gesture -> if (gesture == DeskBarGesture.Tap) currentOnHide() }
                }
                .semantics {
                    role = Role.Button
                    contentDescription = "操作をしまう"
                    onClick(label = "操作をしまう") {
                        currentOnHide()
                        true
                    }
                },
            contentAlignment = Alignment.Center
        ) { GripPill() }
    }
}

/**
 * 帯を出している間の層。つまみより手前に重ねる。**帯の外に触れたら帯をしまう**受け口を敷き、帯は [start] から [width] の幅で
 * 面の上の縁からシャッターのように降りて、しまうときは巻き上がる。縁で切るので、窓の上の余白へははみ出さない。
 * 受け口は帯と一緒に動かさない — 帯の中に入れると、滑る距離が帯の高さではなく面の高さになる。
 */
@Composable
internal fun BoxScope.DeskBarLayer(
    shown: Boolean,
    onHide: () -> Unit,
    backdrop: DeskBackdrop,
    start: Dp,
    width: Dp,
    content: @Composable ColumnScope.() -> Unit
) {
    if (shown) DeskTouchCatcher(onTouch = onHide, modifier = Modifier.matchParentSize())
    AnimatedVisibility(
        visible = shown,
        modifier = Modifier.padding(start = start).clipToBounds(),
        enter = slideInVertically(
            initialOffsetY = { -it },
            animationSpec = tween(DESK_MOTION_MILLIS, easing = FastOutSlowInEasing)
        ),
        exit = slideOutVertically(
            targetOffsetY = { -it },
            animationSpec = tween(DESK_BAR_HIDE_MILLIS, easing = FastOutLinearInEasing)
        )
    ) {
        DeskBar(onHide = onHide, backdrop = backdrop, modifier = Modifier.width(width), content = content)
    }
}

/** 帯の下端に落とす影の高さ。 */
private val DeskBarElevation = 4.dp

/** 帯の影が落ちる分の、帯の下の余白。 */
private val DeskBarShadowRoom = 8.dp

/**
 * 読む画面の地（[ReadingGround]）を敷いた箱の、窓の中の位置と大きさ。帯の地をこれに合わせて描くと、帯が背景の続きに見える（→ [DeskBar]）。
 */
@Stable
internal class DeskBackdrop {
    var origin by mutableStateOf(Offset.Zero)
    var size by mutableStateOf(Size.Zero)
}

/** この要素を、読む画面の地を敷いた箱として [backdrop] へ知らせる。地を敷くのと同じ要素の、地より前に付ける。 */
internal fun Modifier.reportDeskBackdrop(backdrop: DeskBackdrop): Modifier = onGloballyPositioned {
    backdrop.origin = it.positionInWindow()
    backdrop.size = it.size.toSize()
}

/**
 * 地を敷いた箱（窓の中の [backdropOrigin] と [backdropSize]）を、窓の中の [barOrigin] にある帯の座標で表す。
 * 帯の地はこの矩形に合わせて流す（→ [diagonalGradientOver]）。窓の同じ点は、帯の中でも地の上でも同じ色になる。
 */
internal fun deskBackdropInBar(backdropOrigin: Offset, backdropSize: Size, barOrigin: Offset): Rect =
    Rect(backdropOrigin - barOrigin, backdropSize)

/**
 * 帯が出ている間、本文への最初の一触れで帯をしまう。**その一触れは本文へ渡さない** — 渡すと、しまうつもりの指で本文が流れる。
 * 読み上げには載せない（しまう操作は帯のつまみと戻る操作が持つ）。
 */
@Composable
internal fun DeskTouchCatcher(onTouch: () -> Unit, modifier: Modifier = Modifier) {
    val currentOnTouch by rememberUpdatedState(onTouch)
    Box(
        modifier = modifier.pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown().consume()
                currentOnTouch()
            }
        }
    )
}

/**
 * つまみの見た目。地に直に置くので、**地のどの色の上でも 3:1 を割らない色**を使う（→ ui_design_principles §1、操作要素）。
 */
@Composable
private fun GripPill() {
    Box(
        modifier = Modifier
            .width(36.dp)
            .height(5.dp)
            .background(DeskGrip, RoundedCornerShape(3.dp))
    )
}

/**
 * つまみや帯に触れてから離すまでを見て、[deskBarGestureFor] の扱いを [onGesture] へ渡す。
 * [pass] は指を見る段。子にボタンを持つ帯は [PointerEventPass.Initial] で子より先に見て、動いた指を使って子の押下を取り消す。
 * **押すと払うを1つの検出で受ける。** 押す部品と払う部品を重ねると、払った量を指が動き始めてからしか数えず、
 * 短いフリックが判定に届かない。ここでは触れた位置から離した位置までを数える。
 * 動いたと言えてからの指は使い、ほかへ渡さない。
 * **取り消された指では何もしない**（Compose は使用済みの指離しとして渡してくる → [detectDeskSpread]）。
 * 自分で使う前から使用済みの指は、取り消されたか、ほかが取った指として手放す。
 */
internal suspend fun PointerInputScope.detectDeskGrip(
    pass: PointerEventPass = PointerEventPass.Main,
    onGesture: (DeskBarGesture) -> Unit
) {
    awaitEachGesture {
        // 子のボタンが触れた瞬間を使っていても見る。
        val down = awaitFirstDown(requireUnconsumed = false, pass = pass)
        val velocity = VelocityTracker().apply { addPointerInputChange(down) }
        var moved = false
        var vertical = false
        var last = down
        while (true) {
            val change = awaitPointerEvent(pass).changes.firstOrNull { it.id == down.id } ?: return@awaitEachGesture
            if (change.isConsumed) return@awaitEachGesture
            velocity.addPointerInputChange(change)
            last = change
            val offset = change.position - down.position
            if (!moved && offset.getDistance() > viewConfiguration.touchSlop) {
                moved = true
                vertical = isVerticalSwipe(offset.x, offset.y)
            }
            if (moved) change.consume()
            if (!change.pressed) break
        }
        val dragDp = (last.position.y - down.position.y).toDp().value
        val velocityDpPerSec = velocity.calculateVelocity().y.toDp().value
        onGesture(deskBarGestureFor(moved, vertical, dragDp, velocityDpPerSec))
    }
}
