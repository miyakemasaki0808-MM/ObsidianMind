package com.example.newproject.ui.component

import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.newproject.ui.theme.AccentSurface
import com.example.newproject.ui.theme.AccentText
import com.example.newproject.ui.theme.AccentTint
import com.example.newproject.ui.theme.OnAccentSurface
import com.example.newproject.ui.theme.OnSurfaceFaint
import com.example.newproject.ui.theme.PanelChip

/**
 * 画面の主役の操作。アクセントで塗る。**1つの面に1つだけ置く**（→ docs/dev/system/ui_design_principles.md §0.5）。
 * 色を渡さない M3 の `Button` も、有効なときは同じ色になる。
 */
@Composable
internal fun accentButtonColors(): ButtonColors = filledButtonColors(AccentSurface, OnAccentSurface)

/** 補助の操作と、くり返し押す操作。淡いアクセントの面にアクセントの字。 */
@Composable
internal fun tintButtonColors(): ButtonColors = filledButtonColors(AccentTint, AccentText)

/**
 * 塗りボタンの配色。**面を持つボタンはすべてここから引く** — 無効なときの面と文字も、同じ場所で不透明な組に決める。
 * 中の文字には色を渡さず、[content] を継がせる。渡すと、無効なときも有効なときの色で出る。
 */
@Composable
internal fun filledButtonColors(container: Color, content: Color): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = container,
    contentColor = content,
    disabledContainerColor = PanelChip,
    disabledContentColor = OnSurfaceFaint
)
