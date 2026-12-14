package com.example.newproject.ui.component

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newproject.ui.icon.AppIcons
import com.example.newproject.ui.theme.OnSurfaceMuted

/** 下に続く一覧を開閉する行。開いているかは記号の向きで見せ、読み上げには名前と分けて状態として渡す。 */
@Composable
internal fun FoldRow(label: String, expanded: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(
        onClick = onToggle,
        contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp),
        modifier = modifier.semantics { stateDescription = foldStateLabel(expanded) }
    ) {
        Icon(
            if (expanded) AppIcons.ChevronDown else AppIcons.ChevronRight,
            contentDescription = null,
            tint = OnSurfaceMuted,
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(text = label, color = OnSurfaceMuted, fontSize = 13.sp)
    }
}

internal fun foldStateLabel(expanded: Boolean): String = if (expanded) "開いています" else "閉じています"
