package com.example.newproject.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.newproject.ui.theme.AccentSurface
import com.example.newproject.ui.theme.ControlOff
import com.example.newproject.ui.theme.OnAccentSurface

/**
 * 枠線の無いスイッチの絵。**押す動作も読み上げも持たない** — 置く行が `toggleable`（`Role.Switch`）を持ち、
 * 行のどこを押しても替わり、読み上げも1つになるようにする。
 */
@Composable
internal fun CapsuleSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val position by animateFloatAsState(if (checked) 1f else 0f, tween(SWITCH_MILLIS), label = "switchThumb")
    val track by animateColorAsState(if (checked) AccentSurface else ControlOff, tween(SWITCH_MILLIS), label = "switchTrack")
    val thumb by animateColorAsState(if (checked) OnAccentSurface else Color.White, tween(SWITCH_MILLIS), label = "switchThumbColor")
    Box(
        modifier = modifier.size(width = 51.dp, height = 31.dp).background(track, CircleShape).padding(2.dp),
        // 右から左へ書く並びでは左右が入れ替わる。描画だけをずらすと溝の外へ出るので、置き場所で動かす。
        contentAlignment = BiasAlignment(horizontalBias = 2f * position - 1f, verticalBias = 0f)
    ) {
        Box(
            modifier = Modifier
                .size(27.dp)
                .background(thumb, CircleShape)
        )
    }
}

private const val SWITCH_MILLIS = 200
