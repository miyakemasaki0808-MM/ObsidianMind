package com.example.newproject.ui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.newproject.ui.icon.AppIcons
import com.example.newproject.ui.theme.AccentSurface
import com.example.newproject.ui.theme.ControlOff
import com.example.newproject.ui.theme.OnAccentSurface

/**
 * 一覧の行の中で、行とは別に押して選ぶ丸いチェック（→ docs/dev/system/theme_and_ui_refactor.md 判断12）。
 * 行を押すと別のことが起きる所で使うので、押す動作も読み上げもこの部品が持つ。**何を選ぶのかは、置く側が [modifier] で名乗らせる。**
 * 本文のタスクの四角とは形を分ける — あちらは紙の中身で、押せない。
 */
@Composable
internal fun RoundCheck(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val source = remember { MutableInteractionSource() }
    val ring by animateColorAsState(if (checked) AccentSurface else ControlOff, tween(CHECK_MILLIS), label = "checkRing")
    val face by animateColorAsState(AccentSurface.copy(alpha = if (checked) 1f else 0f), tween(CHECK_MILLIS), label = "checkFace")
    Box(
        modifier = modifier
            .size(48.dp)
            .toggleable(value = checked, interactionSource = source, indication = FocusCircle, role = Role.Checkbox, onValueChange = onCheckedChange),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.pressShrink(source).size(24.dp).background(face, CircleShape).border(1.5.dp, ring, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (checked) Icon(AppIcons.CheckMark, contentDescription = null, tint = OnAccentSurface, modifier = Modifier.size(16.dp))
        }
    }
}

private const val CHECK_MILLIS = 150
