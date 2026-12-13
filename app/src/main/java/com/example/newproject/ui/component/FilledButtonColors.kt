package com.example.newproject.ui.component

import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.example.newproject.ui.theme.OnSurfaceFaint
import com.example.newproject.ui.theme.PanelChip

/**
 * 塗りボタンの配色。**塗りボタンはすべてここから引く** — 無効なときの面と文字も、同じ場所で不透明な組に決める。
 * 中の文字には色を渡さず、[content] を継がせる。渡すと、無効なときも有効なときの色で出る。
 */
@Composable
internal fun filledButtonColors(container: Color, content: Color): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = container,
    contentColor = content,
    disabledContainerColor = PanelChip,
    disabledContentColor = OnSurfaceFaint
)
