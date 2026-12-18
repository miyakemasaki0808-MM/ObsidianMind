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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newproject.ui.theme.OnSurfaceMuted
import com.example.newproject.ui.theme.Panel
import com.example.newproject.ui.theme.PanelDivider

// 触る画面のリストの形（→ docs/dev/system/theme_and_ui_refactor.md 判断9）。
// 関連する行を1枚の面にまとめ、行の間だけを細い線で仕切る。見出しは面の外、上に置く。

/** まとまりの面の角。 */
internal val GROUP_CORNER = 14.dp

/** 面の左右の内側の余白。見出しの字の頭も、行の字の頭も、ここにそろえる。 */
internal val GROUP_INSET = 16.dp

/** まとまりとまとまりの間。 */
internal val GROUP_GAP = 20.dp

/** 面の中に字や部品をそのまま置くときの余白。 */
internal val GroupBodyPadding = PaddingValues(horizontal = GROUP_INSET, vertical = 14.dp)

/** まとまりの見出し。地に直に置くので、これより弱い文字の色へ替えない。 */
@Composable
internal fun GroupHeading(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        color = OnSurfaceMuted,
        fontSize = 13.sp,
        modifier = modifier
            .padding(start = GROUP_INSET, end = GROUP_INSET, bottom = 7.dp)
            .semantics { heading() }
    )
}

/** まとまりの面。**左右の余白は持たない** — 押した印と仕切りの線が面の端まで届くように、行が自分で取る。 */
@Composable
internal fun GroupPanel(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier = modifier.fillMaxWidth(), color = Panel, shape = RoundedCornerShape(GROUP_CORNER)) {
        Column(content = content)
    }
}

/** 行の間の線。左は行の字の頭から始め、右は面の端まで引く。 */
@Composable
internal fun GroupDivider(start: Dp = GROUP_INSET) {
    HorizontalDivider(modifier = Modifier.padding(start = start), thickness = 0.5.dp, color = PanelDivider)
}
