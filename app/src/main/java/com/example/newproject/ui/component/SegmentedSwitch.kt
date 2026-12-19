package com.example.newproject.ui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newproject.ui.theme.OnSurface
import com.example.newproject.ui.theme.OnSurfaceMuted
import com.example.newproject.ui.theme.SegmentThumb
import com.example.newproject.ui.theme.SegmentTray

/**
 * 1本の帯の中で、いつも選べる2〜3個の短い言葉を切り替える。選んでいる側へつまみが横に動く。
 * 選べない側があるときや、長い名前が入るところでは使わない（→ [ModeToggleChip]）。
 *
 * **帯の高さ（40dp）より押せる範囲（48dp）が広い。** 見える帯に合わせて押せる範囲を縮めない。
 */
@Composable
internal fun SegmentedSwitch(labels: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val position by animateFloatAsState(selectedIndex.toFloat(), tween(SEGMENT_MILLIS), label = "segment")
    Box(modifier = modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .padding(vertical = TRAY_MARGIN)
                .background(SegmentTray, RoundedCornerShape(12.dp))
                .padding(THUMB_MARGIN),
            // 右から左へ書く並びでは左右が入れ替わる。描画だけをずらすと帯の外へ出るので、置き場所で動かす。
            contentAlignment = BiasAlignment(horizontalBias = 2f * position / (labels.size - 1) - 1f, verticalBias = 0f)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(1f / labels.size)
                    .background(SegmentThumb, RoundedCornerShape(9.dp))
            )
        }
        // 文字を大きくして折り返した側に、もう片方の押せる範囲の高さも合わせる。
        Row(modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup()) {
            labels.forEachIndexed { index, label ->
                val selected = index == selectedIndex
                val interaction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = 48.dp)
                        .selectable(
                            selected = selected,
                            interactionSource = interaction,
                            // フォーカスの印は、押せる範囲ではなく帯の中のつまみの形で出す。
                            indication = null,
                            role = Role.RadioButton,
                            onClick = { onSelect(index) }
                        )
                        // つまみは帯の内側を等分するので、隣り合う側には余白を取らない。取ると、縁と字がつまみからずれる。
                        .padding(
                            start = if (index == 0) THUMB_MARGIN else 0.dp,
                            end = if (index == labels.lastIndex) THUMB_MARGIN else 0.dp,
                            top = TRAY_MARGIN + THUMB_MARGIN,
                            bottom = TRAY_MARGIN + THUMB_MARGIN
                        )
                        .clip(RoundedCornerShape(9.dp))
                        .indication(interaction, FocusRing(RoundedCornerShape(9.dp)))
                        .pressShrink(interaction),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        color = if (selected) OnSurface else OnSurfaceMuted,
                        fontSize = 13.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 4.dp)
                    )
                }
            }
        }
    }
}

private const val SEGMENT_MILLIS = 220

/** 押せる範囲の上下の端から、見える帯までの間。 */
private val TRAY_MARGIN = 4.dp

/** 帯の縁から、つまみまでの間。 */
private val THUMB_MARGIN = 3.dp
