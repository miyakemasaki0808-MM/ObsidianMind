package com.example.newproject.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newproject.ui.notePaperOptionSubtitle
import com.example.newproject.ui.vaultOptionSubtitle
import com.example.newproject.ui.vividGroundOptionSubtitle
import com.example.newproject.ui.component.GradientHeader
import com.example.newproject.ui.component.screenContentPadding
import com.example.newproject.ui.component.OptionRow
import com.example.newproject.ui.theme.OnSurfaceFaint
import com.example.newproject.ui.theme.AppGradient
import com.example.newproject.ui.theme.ButtonAi
import com.example.newproject.ui.theme.OnButtonAi
import com.example.newproject.ui.theme.OnSurface
import com.example.newproject.ui.theme.Panel
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.newproject.ui.icon.AppIcons
import com.example.newproject.ui.component.OptionIcon

@Composable
fun OptionsScreen(
    vaultSelected: Boolean,
    darkTheme: Boolean,
    notePaperAging: Boolean,
    vividReadingGround: Boolean,
    onSelectVault: () -> Unit,
    onManageData: () -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onToggleNotePaperAging: (Boolean) -> Unit,
    onToggleVividReadingGround: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AppGradient)
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .screenContentPadding()
    ) {
        GradientHeader(title = "オプション")

        OptionRow(
            icon = AppIcons.Folder,
            title = "Vaultを変更",
            subtitle = vaultOptionSubtitle(vaultSelected),
            onClick = onSelectVault
        )
        Spacer(modifier = Modifier.height(10.dp))

        // 痕跡の退避と整理は「アプリが管理している非表示データを
        // 人間が扱えるようにする」という同じ性質なので、1画面へまとめる。
        OptionRow(
            icon = AppIcons.Drawers,
            title = "データ管理",
            subtitle = "読書痕跡の書き出し・読み戻し・整理",
            onClick = onManageData
        )
        Spacer(modifier = Modifier.height(10.dp))

        // OS設定には追従しない。暗い場所で読むかどうかは本人が決める。
        OptionSwitchRow(
            icon = if (darkTheme) AppIcons.Moon else AppIcons.Sun,
            title = "ダークモード",
            subtitle = null,
            checked = darkTheme,
            onCheckedChange = onToggleDarkTheme
        )
        Spacer(modifier = Modifier.height(10.dp))

        // ダークでは効かないので、その旨を説明文で言い切る（トグル自体は隠さない。
        // 隠すと「設定が消えた」に見えるうえ、ライトへ戻したときに気づけない）。
        OptionSwitchRow(
            icon = AppIcons.Paper,
            title = "ノートの紙色",
            subtitle = notePaperOptionSubtitle(darkTheme),
            checked = notePaperAging,
            onCheckedChange = onToggleNotePaperAging
        )
        Spacer(modifier = Modifier.height(10.dp))

        // 年代の紙と同じく、ダークでは効かないことを説明文で言い切り、トグルは隠さない。
        OptionSwitchRow(
            icon = AppIcons.Accent,
            title = "読む画面の背景を鮮やかにする",
            subtitle = vividGroundOptionSubtitle(darkTheme),
            checked = vividReadingGround,
            onCheckedChange = onToggleVividReadingGround
        )
    }
}

@Composable
private fun OptionSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            // 行全体をスイッチとして扱う。Switch本体だけでなく行のどこを押しても切り替わり、
            // TalkBackにも「スイッチ」として1つだけ読み上げさせる。
            .toggleable(
                value = checked,
                onValueChange = onCheckedChange,
                role = Role.Switch
            ),
        color = Panel,
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            OptionIcon(icon)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, color = OnSurface, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                // 任意のαで薄めない。12sp は AA の大文字例外に入らないので、
                // 弱い文字は名前付きトークンの範囲から選ぶ（旧 α=0.6 は 4.31 で未達）。
                subtitle?.let { Text(it, color = OnSurfaceFaint, fontSize = 12.sp) }
            }
            Switch(
                checked = checked,
                // 行側で toggleable を持つので、Switch自体はSemanticsから外して二重読み上げを防ぐ。
                onCheckedChange = null,
                modifier = Modifier.clearAndSetSemantics {},
                colors = SwitchDefaults.colors(
                    checkedThumbColor = OnButtonAi,
                    checkedTrackColor = ButtonAi,
                    uncheckedThumbColor = Panel,
                    uncheckedTrackColor = OnSurface.copy(alpha = 0.35f)
                )
            )
        }
    }
}
