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
            // が供給するため、ここで contentDescription を重ねると二重読み上げになる。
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
 * 名前は梟の下に重ね、梟の位置を押し上げない。
 */
@Composable
private fun OpeningBrand(
    motion: VigilithOpeningMotion,
    modifier: Modifier = Modifier
) {
    val titleTranslation = with(LocalDensity.current) {
        (8.dp * motion.titleLiftFraction).toPx()
    }

    BoxWithConstraints(modifier = modifier) {
        val owlBox = openingOwlBoxSize(maxWidth, maxHeight)
        val titleSize = if (maxWidth < 360.dp) 24.sp else 28.sp

        Image(
            painter = painterResource(R.drawable.ic_vigilith),
            contentDescription = null,
            modifier = Modifier
                .align(Alignment.Center)
                .size(owlBox)
                .graphicsLayer { alpha = motion.owlAlpha }
        )

        Text(
            text = "Vigilith AI",
            color = OnSurface,
            fontSize = titleSize,
            fontWeight = FontWeight.Medium,
            letterSpacing = 1.2.sp,
            maxLines = 1,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = maxHeight / 2 + openingOwlBottomFromCenter(owlBox) + OpeningTitleGap)
                .graphicsLayer {
                    alpha = motion.titleAlpha
                    translationY = titleTranslation
                }
        )
    }
}

/** 起動の1枚が梟の絵を描く大きさ（アイコンを地の円なしで置くときの、端末の決まった大きさ）。 */
internal val SplashIconBox = 288.dp

/** 梟の絵の中で、中心から梟の下端までの割合（ic_vigilith.xml の 108 のうち 32.34）。 */
private const val OwlBottomFraction = 32.34f / 108f

internal val OpeningTitleGap = 16.dp

/** 名前に要る高さ（28sp の1行）。これが入らない低い窓では梟を縮める。 */
internal val OpeningTitleRoom = 40.dp

internal fun openingOwlBottomFromCenter(owlBox: Dp): Dp = owlBox * OwlBottomFraction

/**
 * 梟の絵の大きさ。ふつうの窓では起動の1枚と同じ [SplashIconBox] にして、切り替わりで跳ねさせない。
 * 名前が入らない低い窓（分割画面など）と狭い窓でだけ縮める。そのときだけ切り替わりで大きさが変わる。
 */
internal fun openingOwlBoxSize(maxWidth: Dp, maxHeight: Dp): Dp {
    val roomBelowCenter = maxHeight / 2 - OpeningTitleGap - OpeningTitleRoom
    val byHeight = SplashIconBox * ((roomBelowCenter / openingOwlBottomFromCenter(SplashIconBox)).coerceAtLeast(0f))
    return minOf(SplashIconBox, maxWidth, byHeight)
}
