package com.example.newproject.ui.component

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newproject.ui.theme.AppGradient
import com.example.newproject.ui.theme.BarGlass
import com.example.newproject.ui.theme.BarHairline
import com.example.newproject.ui.theme.OnSurface

/**
 * 触るタブの画面の骨組み。地を敷き、中身を窓の上下の端まで流し、大きい題名が上へ流れ去ったら縮んだ題名の帯を出す
 * （→ docs/dev/system/theme_and_ui_refactor.md 判断5・判断8）。中身の余白は、流れる側が [contentInsets] から取る。
 */
@Composable
internal fun TabScreen(title: String, scroll: ScrollableState, titlePassed: (thresholdPx: Int) -> Boolean, content: @Composable () -> Unit) {
    val cover = LocalBottomBarCover.current
    val density = LocalDensity.current
    val keyboard = WindowInsets.ime
    var height by remember { mutableIntStateOf(0) }
    val compactShown = remember(titlePassed, density, keyboard) {
        derivedStateOf {
            // キーボードで残りが低くなった窓では帯を出さない。打っている欄は残った高さの中へ送られるので、重なる帯があると欄が隠れる。
            val keyboardPx = keyboard.getBottom(density)
            val roomForBar = keyboardPx == 0 || height - keyboardPx >= with(density) { COMPACT_TITLE_MIN_ROOM.roundToPx() }
            roomForBar && titlePassed(with(density) { COMPACT_TITLE_THRESHOLD.roundToPx() })
        }
    }
    Box(modifier = Modifier.fillMaxSize().background(AppGradient).onSizeChanged { height = it.height }) {
        Box(modifier = Modifier.fillMaxSize().then(if (cover != null) Modifier.fadeBehindBottomBar(cover) else Modifier)) { content() }
        CompactTitleBar(title, compactShown, scroll, Modifier.align(Alignment.TopCenter))
    }
}

/** 1本の流れに並べるタブの画面。見出しも一緒に流す。 */
@Composable
internal fun ScrollingTabScreen(title: String, subtitle: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val scrollState = rememberScrollState()
    TabScreen(title, scrollState, titlePassed = { scrollState.value > it }) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .windowInsetsPadding(contentInsets())
                .screenContentPadding()
        ) {
            GradientHeader(title = title, subtitle = subtitle)
            content()
        }
    }
}

/** 見出しを先頭の項目に持つ一覧で、題名が流れ去ったか。 */
internal fun LazyListState.titlePassed(thresholdPx: Int): Boolean = firstVisibleItemIndex > 0 || firstVisibleItemScrollOffset > thresholdPx

/**
 * 縮んだ題名の帯。大きい題名と同じ言葉なので、読み上げには出さない。**指は帯が受けて、後ろの一覧 [scroll] を送る** —
 * 後ろへ通すと、隠れて見えない項目が押せる。受けるだけだと、帯の上から送り始められない。消えていく間も同じ。
 *
 * **指を受ける器は帯が消えても外さない。** 帯と一緒に外すと、帯の上から先頭へ戻す途中で、帯が消えた所で送りも慣性も止まる。
 * 帯の無い間は高さが0になり、新しい押下は後ろへ届く。
 */
@Composable
private fun CompactTitleBar(title: String, shown: State<Boolean>, scroll: ScrollableState, modifier: Modifier) {
    val hairline = BarHairline
    Box(modifier = modifier.fillMaxWidth().clearAndSetSemantics {}.scrollable(scroll, Orientation.Vertical, reverseDirection = true)) {
        AnimatedVisibility(visible = shown.value, enter = fadeIn(tween(160)), exit = fadeOut(tween(120))) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    // 大きい題名がすぐ後ろを通るので、下のタブバーより濃くする。透けると、同じ言葉が二重に見える。
                    .background(BarGlass.copy(alpha = 0.97f))
                    .drawWithContent {
                        drawContent()
                        val line = 0.5.dp.toPx().coerceAtLeast(1f)
                        drawRect(hairline, topLeft = Offset(0f, size.height - line), size = Size(size.width, line))
                    }
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal))
                    .heightIn(min = 44.dp)
                    .padding(horizontal = SCREEN_HORIZONTAL_PADDING, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(title, color = OnSurface, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** 大きい題名が縮んだ帯の後ろへ隠れるまでの送り。 */
private val COMPACT_TITLE_THRESHOLD = 44.dp

/** キーボードの上に残る高さがこれより低ければ、縮んだ題名の帯を出さない。文字2倍の帯と入力欄が並んで収まる高さ。 */
private val COMPACT_TITLE_MIN_ROOM = 200.dp
