package com.example.newproject.ui.component

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

// 下から出るシートに共通の形（→ docs/dev/system/theme_and_ui_refactor.md 判断10）。

internal val SheetTopShape: Shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SheetGrip() = BottomSheetDefaults.DragHandle(width = 36.dp, height = 5.dp)
