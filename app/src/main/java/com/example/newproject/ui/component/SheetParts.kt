package com.example.newproject.ui.component

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

// 下から出るシートに共通の形（→ docs/dev/system/theme_and_ui_refactor.md 判断10）。

internal val SheetTopShape: Shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SheetGrip() = BottomSheetDefaults.DragHandle(width = 36.dp, height = 5.dp)

/**
 * 下の画面が隠しているシステムバー [hidden]（[WindowInsetsCompat.Type] の値）を、シートの間も隠しておく。**シートの中身の中で呼ぶ。**
 * Material 3 のシートは自分の窓を持ち、バーを出すかは手前の窓が決めるので、下の画面が隠しただけでは出てしまう。
 */
@Composable
internal fun KeepBarsHidden(hidden: Int = WindowInsetsCompat.Type.statusBars()) {
    val view = LocalView.current
    DisposableEffect(view, hidden) {
        (view.parent as? DialogWindowProvider)?.window?.let { window ->
            WindowCompat.getInsetsController(window, view).apply {
                systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                hide(hidden)
            }
        }
        onDispose { }
    }
}
