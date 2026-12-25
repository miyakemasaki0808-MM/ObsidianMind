package com.example.newproject.ui.component

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.FocusInteraction
import androidx.compose.foundation.interaction.HoverInteraction
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.newproject.ui.theme.LocalAppColors
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

// 押したときの手触り（→ docs/dev/system/theme_and_ui_refactor.md 判断10）。
// 面や絵を持つ部品は縮んで戻り（[pressShrink]）、行は面の色だけが変わる（[PressTint]）。

/** 面を持つボタンが押されている間の大きさ。 */
internal const val PRESSED_SCALE = 0.97f

/** 丸いボタン・タブ・字だけのボタンが押されている間の大きさ。小さい部品は、同じ割合では縮んだと分からない。 */
internal const val PRESSED_SCALE_SMALL = 0.92f

/** 押されている間の面の濃さ。 */
internal const val PRESSED_FACE_ALPHA = 0.85f

/** 指を離して元の大きさへ戻るときの弾み。 */
private val ShrinkReturn: AnimationSpec<Float> = spring(dampingRatio = 0.55f, stiffness = 500f)

private val TintReturn: AnimationSpec<Float> = tween(250, easing = LinearOutSlowInEasing)

private const val PRESS_IN_MILLIS = 100

/**
 * 押されている度合い（0〜1、弾みで少し越える）。
 * **すぐ離しても、押し込み切ってから戻す** — 流れる画面では押した知らせと離した知らせが同じときに届くので、待たないと何も見えない。
 * 送り始めて押下が取り消されたときは待たずに戻す。
 */
private class PressAmount(private val returnSpec: AnimationSpec<Float>) {
    private val amount = Animatable(0f)
    val value: Float get() = amount.value

    suspend fun follow(source: InteractionSource, window: WindowInfo) = coroutineScope {
        var pressing: Job? = null
        var returning: Job? = null
        // 続いている押下と、それがフォーカスのある間に始まったか。
        val held = mutableMapOf<PressInteraction.Press, Boolean>()
        var focused = false
        fun press(press: PressInteraction.Press) {
            held[press] = focused
            // 前の押下が戻るのを待っていると、その戻りが今の押下を打ち消す。
            returning?.cancel()
            pressing = launch { amount.animateTo(1f, tween(PRESS_IN_MILLIS, easing = LinearOutSlowInEasing)) }
        }
        fun lift(press: PressInteraction.Press, wait: Boolean) {
            if (held.remove(press) == null || held.isNotEmpty()) return
            val entering = pressing
            returning = launch {
                if (wait) entering?.join()
                amount.animateTo(0f, returnSpec)
            }
        }
        // キーを離した知らせは、フォーカスのある部品にだけ届く。
        fun liftKeys() = held.filterValues { it }.keys.toList().forEach { lift(it, wait = true) }
        // 別の窓へ移っても部品はフォーカスを持ったままで、離した知らせも外れた知らせも届かない。
        launch { snapshotFlow { window.isWindowFocused }.collect { if (!it) liftKeys() } }
        source.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> press(interaction)
                is PressInteraction.Release -> {
                    // フォーカスが移って終えた押下は、部品の側では続いている。戻ってもう一度押すと、押した知らせは無く、離した知らせだけが届く。
                    if (interaction.press !in held) press(interaction.press)
                    lift(interaction.press, wait = true)
                }
                is PressInteraction.Cancel -> lift(interaction.press, wait = false)
                is FocusInteraction.Focus -> focused = true
                // キーを押したままフォーカスが移ると、離した知らせは移った先へ行き、ここには届かない。
                is FocusInteraction.Unfocus -> {
                    focused = false
                    liftKeys()
                }
            }
        }
    }
}

/**
 * 押している間だけ、少し縮める。面 [face] を渡すとここで描き、押している間だけ薄くする。**字は薄くしない** — 淡い面の上では、字まで薄くすると読みやすさの基準を割る。
 * 本文の上に浮く部品は、薄くした面から下の字が透けないよう [behind] に不透明な色を渡す。
 * **押せる範囲の修飾子より内側に付ける** — 外側に付けると押せる範囲も一緒に縮み、端を押した指が範囲の外に出て押下が取り消される。
 */
@Composable
internal fun Modifier.pressShrink(
    source: InteractionSource,
    scale: Float = PRESSED_SCALE_SMALL,
    face: Color = Color.Transparent,
    shape: Shape = RectangleShape,
    behind: Color = Color.Transparent
): Modifier {
    val press = remember(source) { PressAmount(ShrinkReturn) }
    val window = LocalWindowInfo.current
    LaunchedEffect(press, window) { press.follow(source, window) }
    return graphicsLayer {
        scaleX = 1f - (1f - scale) * press.value
        scaleY = scaleX
    }.drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        onDrawBehind {
            if (behind.alpha > 0f && press.value > 0f) drawOutline(outline, behind)
            if (face.alpha > 0f) drawOutline(outline, face, alpha = (1f - (1f - PRESSED_FACE_ALPHA) * press.value).coerceAtMost(1f))
        }
    }
}

/**
 * 物理キーボードの決定のキーを、この部品で押し始め、部品も窓もフォーカスを保ったまま離したときだけ届ける。
 * `clickable` は、よその部品で押し始めたキーを離した知らせでも `onClick` を呼ぶ。隣り合うボタンの間を移っただけで、移った先が押される。
 * **`clickable` より外側に付ける。**
 */
@Composable
internal fun Modifier.ownKeyPressOnly(): Modifier {
    val held = remember { mutableSetOf<Key>() }
    val window = LocalWindowInfo.current
    LaunchedEffect(window) { snapshotFlow { window.isWindowFocused }.collect { if (!it) held.clear() } }
    return onFocusChanged { if (!it.isFocused) held.clear() }
        .onPreviewKeyEvent { event ->
            when {
                event.key !in ClickKeys -> false
                event.type == KeyEventType.KeyDown -> {
                    // 押し続けている間も届くので、押し始めだけを数える。
                    if (event.nativeKeyEvent.repeatCount == 0) held += event.key
                    event.key !in held
                }
                event.type == KeyEventType.KeyUp -> !held.remove(event.key)
                else -> false
            }
        }
}

/** `clickable` が押した扱いにするキー。 */
private val ClickKeys = setOf(Key.Enter, Key.NumPadEnter, Key.DirectionCenter)

/** 押すと中身が縮む、行ではない小さな部品。面が無い・地が暗いなどで [PressTint] が見えない所にも使う。[ring] はフォーカスの縁の色。 */
@Composable
internal fun Modifier.shrinkClickable(
    onClickLabel: String? = null,
    role: Role? = null,
    ring: Color = Color.Unspecified,
    onClick: () -> Unit
): Modifier {
    val source = remember { MutableInteractionSource() }
    return clickable(interactionSource = source, indication = FocusRing(color = ring), onClickLabel = onClickLabel, role = role, onClick = onClick)
        .pressShrink(source)
}

/**
 * 行の押した印。押している間は面を薄く暗く（ダークでは明るく）し、離すと静かに戻す。**縮めない** — 面の中で行だけが縮むと、仕切りの線とずれる。
 * `LocalIndication` として全画面へ配る（→ AppTheme）。フォーカスとマウスは [FocusRing] と同じ縁で示す。
 *
 * **M3 の `ripple()` は使わない** — 押したときの濃さを0にしても、Android 13 以降は OS が光の粒を別に描く。
 */
internal data object PressTint : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = MarkNode(interactionSource, tintsPress = true, FocusRing())
}

/**
 * 物理キーボードのフォーカス（太い線）とマウスが重なったこと（細い線）を示す縁。[pressShrink] で縮む部品に付ける。消すと、今どこにいるか分からない。
 * **面に色を重ねない** — 淡い面では、その上の字が読みやすさの基準を割る。
 *
 * [circle] があれば、[shape] ではなくその半径の円を中央に描く（絵のまわりに面を持たない部品用）。[color] の既定は、いちばん強い字の色。
 */
internal data class FocusRing(val shape: Shape = RectangleShape, val color: Color = Color.Unspecified, val circle: Dp? = null) : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode = MarkNode(interactionSource, tintsPress = false, this)
}

/** 絵のまわりに面を持たない部品の、フォーカスの縁。 */
internal val FocusCircle = FocusRing(circle = 20.dp)

private class MarkNode(private val source: InteractionSource, private val tintsPress: Boolean, private val ring: FocusRing) :
    Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    private var press = PressAmount(TintReturn)
    private var focuses by mutableIntStateOf(0)
    private var hovers by mutableIntStateOf(0)

    override fun onAttach() {
        // 押している途中で一覧から外れ、使い回されて戻ることがある。前の色と数を持ち越さない。
        val press = PressAmount(TintReturn).also { press = it }
        focuses = 0
        hovers = 0
        val window = currentValueOf(LocalWindowInfo)
        if (tintsPress) coroutineScope.launch { press.follow(source, window) }
        coroutineScope.launch {
            source.interactions.collect { interaction ->
                when (interaction) {
                    is FocusInteraction.Focus -> focuses++
                    is FocusInteraction.Unfocus -> focuses--
                    is HoverInteraction.Enter -> hovers++
                    is HoverInteraction.Exit -> hovers--
                }
            }
        }
    }

    override fun ContentDrawScope.draw() {
        drawContent()
        val onSurface = currentValueOf(LocalAppColors).onSurface
        val tint = PRESSED_TINT * press.value.coerceIn(0f, 1f)
        if (tint > 0f) drawRect(onSurface, alpha = tint)
        val width = (if (focuses > 0) FOCUSED_LINE else if (hovers > 0) HOVERED_LINE else return).toPx()
        val color = ring.color.takeOrElse { onSurface }
        if (ring.circle != null) {
            drawCircle(color, radius = ring.circle.toPx(), style = Stroke(width))
        } else {
            // 線の半分が面の外へ出て切り取られないよう、その分だけ内側に描く。
            inset(width / 2) { drawOutline(ring.shape.createOutline(size, layoutDirection, this), color, style = Stroke(width)) }
        }
    }
}

/** 行を押している間に重ねる色の濃さ。これより濃いと、行の2行目の淡い字が読みやすさの基準を割る。 */
internal const val PRESSED_TINT = 0.06f
private val FOCUSED_LINE = 2.dp
private val HOVERED_LINE = 1.dp

/**
 * 面を持つボタン。押すと面ごと縮む。**M3 の `Button` は使わない** — 押せる範囲と面が1つの部品に入っていて、面だけを縮める口が無い（→ [pressShrink]）。
 * 大きさ・字・余白の既定は M3 と同じ。
 */
@Composable
internal fun AppButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = ButtonDefaults.shape,
    colors: ButtonColors = ButtonDefaults.buttonColors(),
    border: BorderStroke? = null,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    pressedScale: Float = PRESSED_SCALE,
    content: @Composable RowScope.() -> Unit
) {
    val source = remember { MutableInteractionSource() }
    val contentColor = if (enabled) colors.contentColor else colors.disabledContentColor
    CompositionLocalProvider(
        LocalContentColor provides contentColor,
        LocalTextStyle provides LocalTextStyle.current.merge(MaterialTheme.typography.labelLarge)
    ) {
        Box(
            modifier = modifier
                .minimumInteractiveComponentSize()
                .clickable(interactionSource = source, indication = null, enabled = enabled, role = Role.Button, onClick = onClick)
                .pressShrink(source, pressedScale, if (enabled) colors.containerColor else colors.disabledContainerColor, shape)
                .then(if (border != null) Modifier.border(border, shape) else Modifier)
                .clip(shape)
                .indication(source, FocusRing(shape, contentColor)),
            propagateMinConstraints = true
        ) {
            Row(
                modifier = Modifier.defaultMinSize(ButtonDefaults.MinWidth, ButtonDefaults.MinHeight).padding(contentPadding),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                content = content
            )
        }
    }
}

/** 字だけのボタン。 */
@Composable
internal fun AppTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.textButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.TextButtonContentPadding,
    content: @Composable RowScope.() -> Unit
) = AppButton(
    onClick, modifier, enabled, ButtonDefaults.textShape, colors,
    contentPadding = contentPadding,
    pressedScale = PRESSED_SCALE_SMALL,
    content = content
)

/** 枠だけのボタン。 */
@Composable
internal fun AppOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: ButtonColors = ButtonDefaults.outlinedButtonColors(),
    content: @Composable RowScope.() -> Unit
) = AppButton(onClick, modifier, enabled, ButtonDefaults.outlinedShape, colors, border = ButtonDefaults.outlinedButtonBorder(enabled), content = content)
