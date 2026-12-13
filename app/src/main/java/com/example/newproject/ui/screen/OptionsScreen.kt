package com.example.newproject.ui.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newproject.model.AppAccent
import com.example.newproject.ui.accentLabel
import com.example.newproject.ui.notePaperOptionSubtitle
import com.example.newproject.ui.vaultOptionSubtitle
import com.example.newproject.ui.component.GradientHeader
import com.example.newproject.ui.component.screenContentPadding
import com.example.newproject.ui.component.OptionRow
import com.example.newproject.ui.theme.AccentSurface
import com.example.newproject.ui.theme.AccentTones
import com.example.newproject.ui.theme.ControlOff
import com.example.newproject.ui.theme.OnAccentSurface
import com.example.newproject.ui.theme.OnSurfaceFaint
import com.example.newproject.ui.theme.accentTones
import com.example.newproject.ui.theme.AppGradient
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
    accent: AppAccent,
    onSelectVault: () -> Unit,
    onManageData: () -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onSelectAccent: (AppAccent) -> Unit,
    onToggleNotePaperAging: (Boolean) -> Unit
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

        AccentRow(darkTheme = darkTheme, selected = accent, onSelect = onSelectAccent)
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
    }
}

/** アクセントの色を見本の丸から選ぶ行。丸の色は、今の明暗でそれを選んだときの色。 */
@Composable
private fun AccentRow(darkTheme: Boolean, selected: AppAccent, onSelect: (AppAccent) -> Unit) {
    Surface(modifier = Modifier.fillMaxWidth(), color = Panel, shape = RoundedCornerShape(12.dp)) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OptionIcon(AppIcons.Accent)
            Text(
                text = "アクセントの色",
                color = OnSurface,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 14.dp).weight(1f)
            )
            Row(modifier = Modifier.selectableGroup()) {
                AppAccent.entries.forEach { accent ->
                    AccentSwatch(
                        tones = accentTones(accent, darkTheme),
                        label = accentLabel(accent),
                        selected = accent == selected,
                        onClick = { onSelect(accent) }
                    )
                }
            }
        }
    }
}

/** 見本の丸。選んでいる方は印を載せる（色の違いだけで示さない）。 */
@Composable
private fun AccentSwatch(tones: AccentTones, label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.size(28.dp).background(tones.accent, CircleShape), contentAlignment = Alignment.Center) {
            if (selected) Icon(AppIcons.Check, contentDescription = null, tint = tones.onAccent, modifier = Modifier.size(18.dp))
        }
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
                    checkedThumbColor = OnAccentSurface,
                    checkedTrackColor = AccentSurface,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = ControlOff,
                    uncheckedBorderColor = ControlOff
                )
            )
        }
    }
}
