package com.example.newproject.ui.component

import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newproject.ui.theme.AccentText
import com.example.newproject.ui.theme.AccentTint
import com.example.newproject.ui.theme.OnSurfaceMuted
import com.example.newproject.ui.theme.PanelChip

/**
 * 地の上で2つのモードを切り替える片方。選んでいる方だけ淡いアクセントの面にする。
 * **アクセントで塗らない** — 同じ画面の主役のボタンと並ぶので、同じ色を取ると主役が2つになる。
 */
@Composable
internal fun ModeToggleChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            // 文字を大きくすると高さも伸ばす。固定すると字の下が欠ける。
            .heightIn(min = 40.dp)
            // **選ばれているかを読み上げにも出す。** 色と塗りだけだと、
            // 見えない利用者にはどちらを見ているのか分からない。
            .semantics { stateDescription = if (selected) "選択中" else "未選択" },
        colors = filledButtonColors(
            container = if (selected) AccentTint else PanelChip,
            content = if (selected) AccentText else OnSurfaceMuted
        ),
        shape = RoundedCornerShape(20.dp)
    ) {
        Text(
            text = label,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            // 長いノート名でもトグルの高さを変えない。名前の頭は残る。
            overflow = TextOverflow.Ellipsis
        )
    }
}
