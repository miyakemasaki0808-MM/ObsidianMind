package com.example.newproject.ui.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.newproject.ui.theme.OnSurfaceMuted
import com.example.newproject.ui.theme.Panel
import com.example.newproject.ui.theme.PanelDivider

// 触る画面のリストの形（→ docs/dev/system/theme_and_ui_refactor.md 判断9）。
// 関連する行を1枚の面にまとめ、細い線で仕切る。見出しも面の中の1行目に置く。

/** まとまりの面の角。 */
internal val GROUP_CORNER = 14.dp

/** 面の左右の内側の余白。見出しの字の頭も、行の字の頭も、ここにそろえる。 */
internal val GROUP_INSET = 16.dp

/** まとまりとまとまりの間。 */
internal val GROUP_GAP = 20.dp

/** 面の中に字や部品をそのまま置くときの余白。 */
internal val GroupBodyPadding = PaddingValues(horizontal = GROUP_INSET, vertical = 14.dp)

/**
 * まとまりの面。[heading] は面の中の1行目に置く。**面の外へ出さない** — 題名の下の副題と同じ地に並ぶと、見分けがつかない。
 *
 * **左右の余白は持たない** — 押した印と仕切りの線が面の端まで届くように、行が自分で取る。
 */
@Composable
internal fun GroupPanel(modifier: Modifier = Modifier, heading: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier = modifier.fillMaxWidth(), color = Panel, shape = RoundedCornerShape(GROUP_CORNER)) {
        Column {
            if (heading != null) {
                Text(
                    text = heading,
                    color = OnSurfaceMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.03.em,
                    modifier = Modifier
                        .padding(start = GROUP_INSET, end = GROUP_INSET, top = 11.dp, bottom = 9.dp)
                        .semantics { heading() }
                )
                // 行の間の線と違い、端から端まで引く。見出しが押せる行の1つに見えないようにする。
                GroupDivider(start = 0.dp)
            }
            content()
        }
    }
}

/** 行の間の線。左は行の字の頭から始め、右は面の端まで引く。 */
@Composable
internal fun GroupDivider(start: Dp = GROUP_INSET) {
    HorizontalDivider(modifier = Modifier.padding(start = start), thickness = 0.5.dp, color = PanelDivider)
}
