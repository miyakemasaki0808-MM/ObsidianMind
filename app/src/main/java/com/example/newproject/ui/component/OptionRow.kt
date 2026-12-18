package com.example.newproject.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newproject.ui.icon.AppIcons
import com.example.newproject.ui.theme.AccentText
import com.example.newproject.ui.theme.OnSurface
import com.example.newproject.ui.theme.OnSurfaceFaint

/** 設定の行の頭の記号。行の言葉が意味を持つので、読み上げに出さない。 */
@Composable
internal fun OptionIcon(icon: ImageVector) {
    Icon(icon, contentDescription = null, tint = AccentText, modifier = Modifier.size(24.dp))
}

private val OPTION_ICON_GAP = 14.dp

/** 設定の行を仕切る線の始まり。記号の右、行の字の頭にそろえる。 */
internal val OPTION_DIVIDER_START = GROUP_INSET + 24.dp + OPTION_ICON_GAP

/** 設定の行の器。面は持たない（→ [GroupPanel]）。[modifier] は押す動作と読み上げを持つ。 */
@Composable
internal fun OptionRowLayout(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(horizontal = GROUP_INSET, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(OPTION_ICON_GAP)
    ) {
        OptionIcon(icon)
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = OnSurface, fontSize = 16.sp)
            // 任意のαで薄めない。12sp は AA の大文字例外に入らないので、
            // 弱い文字は名前付きトークンの範囲から選ぶ。
            subtitle?.let { Text(it, color = OnSurfaceFaint, fontSize = 12.sp) }
        }
        trailing()
    }
}

/** 押すと次の画面へ行く行。右端の「›」が、押すと画面が替わることを言う。 */
@Composable
internal fun OptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    onClick: () -> Unit
) {
    OptionRowLayout(icon = icon, title = title, subtitle = subtitle, modifier = Modifier.clickable(onClick = onClick)) { RowChevron() }
}

/** 別の画面へ進む行の右端の記号。読み上げに出さない。 */
@Composable
internal fun RowChevron() {
    Icon(AppIcons.ChevronRight, contentDescription = null, tint = OnSurfaceFaint, modifier = Modifier.size(16.dp))
}
