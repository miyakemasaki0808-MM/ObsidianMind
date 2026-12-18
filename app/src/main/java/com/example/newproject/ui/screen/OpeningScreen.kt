package com.example.newproject.ui.screen

import com.example.newproject.ui.vigilith.VigilithOpeningMotion
import com.example.newproject.ui.vigilith.vigilithOpeningMotion
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import com.example.newproject.R
import com.example.newproject.ui.theme.OnSurface
import com.example.newproject.ui.theme.ReadingGround
import com.example.newproject.ui.theme.ReadingGroundStops

private const val OpeningDurationMillis = 2_000

/**
 * 起動時に一度だけ表示する起動の画面。地はノートの画面と同じで、梟は端末が出す起動の1枚と同じ位置・同じ大きさに置く。
 *
 * 進行を単一の [Animatable] から導出することで、固定delayを使わず、端末の
 * Animator duration scale（0倍を含む）へCompose標準の挙動で追従する。
 */
@Composable
fun OpeningScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnFinished by rememberUpdatedState(onFinished)
    val progress = remember { Animatable(0f) }
    var completionDispatched by remember { mutableStateOf(false) }

    fun finishOnce() {
        if (completionDispatched) return
        completionDispatched = true
        currentOnFinished()
    }

    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(
                durationMillis = OpeningDurationMillis,
                easing = LinearEasing
            )
        )
        finishOnce()
    }

    val interactionSource = remember { MutableInteractionSource() }
    val timeline = progress.value
    val motion = vigilithOpeningMotion(timeline)
    val groundStops = ReadingGroundStops
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ReadingGround)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClickLabel = "オープニングをスキップ",
                onClick = ::finishOnce
            )
            // OP全体を1つの読み上げ要素に束ねる。名称は可視の Text("Vigilith AI")
            // が供給するため、ここで contentDescription を重ねると二重読み上げになる。名称を出さない低い窓では読み上げにも出さない。
            .semantics(mergeDescendants = true) {}
    ) {
        // 起動の1枚の地（3色の真ん中の1色）。これが消えるにつれて、ノートの画面と同じ3色が隅から出る。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(groundStops[groundStops.size / 2].copy(alpha = motion.flatGroundAlpha))
        )
        OpeningBrand(motion = motion, modifier = Modifier.fillMaxSize())
    }
}

/**
 * 梟は**窓全体の中央**に置く。起動の1枚が窓全体の中央に描くので、システムバーを避けて置くと切り替わりで梟が跳ねる。
 * 名前は梟の下に重ね、梟の位置を押し上げない。名前の高さは今の文字の倍率で測り、下のバーより上に収める。
 */
@Composable
private fun OpeningBrand(
    motion: VigilithOpeningMotion,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val baseStyle = LocalTextStyle.current
    val topInset = with(density) { WindowInsets.safeDrawing.getTop(this).toDp() }
    val bottomInset = with(density) { WindowInsets.safeDrawing.getBottom(this).toDp() }
    val titleTranslation = with(density) { (OpeningTitleLift * motion.titleLiftFraction).toPx() }

    BoxWithConstraints(modifier = modifier) {
        val titleStyle = remember(maxWidth, density, baseStyle) {
            openingTitleStyle(baseStyle, maxWidth, density, measurer)
        }
        val titleHeight = remember(titleStyle, density) {
            with(density) { measurer.measure(OpeningTitle, titleStyle, maxLines = 1).size.height.toDp() }
        }
        val layout = openingLayout(maxWidth, maxHeight, titleHeight, topInset, bottomInset)

        Image(
            painter = painterResource(R.drawable.ic_vigilith),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.Center)
                .size(layout.owlBox)
                .graphicsLayer { alpha = motion.owlAlpha }
        )

        // 名前を出さない窓では Text ごと置かない。透明にして残すと、読み上げには名前が残る。
        if (layout.showTitle) {
            Text(
                text = OpeningTitle,
                color = OnSurface,
                style = titleStyle,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = maxHeight / 2 + openingOwlBottomFromCenter(layout.owlBox) + OpeningTitleGap)
                    .graphicsLayer {
                        alpha = motion.titleAlpha
                        translationY = titleTranslation
                    }
            )
        }
    }
}

private const val OpeningTitle = "Vigilith AI"

/** 名前の字の大きさ。狭い窓や大きい文字で窓の幅に入らないときは、入るまで縮める（1行のまま欠けさせない）。 */
private fun openingTitleStyle(base: TextStyle, maxWidth: Dp, density: Density, measurer: TextMeasurer): TextStyle {
    val fontSize = if (maxWidth < 360.dp) 24.sp else 28.sp
    val style = base.merge(TextStyle(fontSize = fontSize, fontWeight = FontWeight.Medium, letterSpacing = 1.2.sp))
    val width = measurer.measure(OpeningTitle, style, maxLines = 1, softWrap = false).size.width
    val room = with(density) { (maxWidth - OpeningTitleSideRoom * 2).toPx() }
    if (width <= room || width == 0) return style
    val shrink = room.coerceAtLeast(0f) / width
    return style.copy(fontSize = fontSize * shrink, letterSpacing = 1.2.sp * shrink, lineHeight = style.lineHeight * shrink)
}

/** 起動の1枚が梟の絵を描く大きさ（アイコンを地の円なしで置くときの、端末の決まった大きさ）。 */
internal val SplashIconBox = 288.dp

/** 梟の絵の中で、中心から梟の下端までの割合（ic_vigilith.xml の 108 のうち 32.34）。 */
private const val OwlBottomFraction = 32.34f / 108f

/** 中心から耳の先までの割合（108 のうち 27.86。体の輪郭の最上の点）。 */
private const val OwlTopFraction = 27.86f / 108f

internal val OpeningTitleGap = 16.dp

/** 名前が浮かび上がる前に下へずれている長さ。 */
internal val OpeningTitleLift = 8.dp

private val OpeningTitleSideRoom = 16.dp

/** これより小さくすると梟と分からないので、名前の方を出さない。 */
internal val OpeningOwlMinBox = 96.dp

internal fun openingOwlBottomFromCenter(owlBox: Dp): Dp = owlBox * OwlBottomFraction

internal fun openingOwlTopFromCenter(owlBox: Dp): Dp = owlBox * OwlTopFraction

internal data class OpeningLayout(val owlBox: Dp, val showTitle: Boolean)

/**
 * 梟の絵の大きさと、名前を出すか。ふつうの窓では起動の1枚と同じ [SplashIconBox] にして、切り替わりで跳ねさせない。
 * 名前（浮かび上がる前のずれ込み）が下のバーより上に入らない窓、梟が上下の余白に食い込む窓、狭い窓でだけ縮め、そのときだけ切り替わりで大きさが変わる。
 * [OpeningOwlMinBox] まで縮めても入らなければ、名前を出さず、梟だけを上下の余白の内側に収める。
 */
internal fun openingLayout(maxWidth: Dp, maxHeight: Dp, titleHeight: Dp, topInset: Dp, bottomInset: Dp): OpeningLayout {
    val roomAbove = maxHeight / 2 - topInset
    val roomBelow = maxHeight / 2 - bottomInset
    val withTitle = owlBoxFor(roomAbove, roomBelow - OpeningTitleGap - OpeningTitleLift - titleHeight, maxWidth)
    if (withTitle >= OpeningOwlMinBox) return OpeningLayout(withTitle, showTitle = true)
    return OpeningLayout(owlBoxFor(roomAbove, roomBelow, maxWidth), showTitle = false)
}

/** 中心から上に [roomAbove]、下に [roomBelow] しか無いとき、耳の先と体の下端がそこに収まる絵の大きさ。 */
private fun owlBoxFor(roomAbove: Dp, roomBelow: Dp, maxWidth: Dp): Dp = minOf(
    minOf(SplashIconBox, maxWidth),
    SplashIconBox * (roomAbove / openingOwlTopFromCenter(SplashIconBox)),
    SplashIconBox * (roomBelow / openingOwlBottomFromCenter(SplashIconBox))
).coerceAtLeast(0.dp)
