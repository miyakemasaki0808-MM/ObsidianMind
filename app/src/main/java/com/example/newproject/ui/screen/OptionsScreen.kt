package com.example.newproject.ui.screen

import com.example.newproject.ui.component.FocusRing
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import com.example.newproject.ui.component.pressShrink
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.newproject.model.AppAccent
import com.example.newproject.ui.accentLabel
import com.example.newproject.ui.component.CapsuleSwitch
import com.example.newproject.ui.component.GROUP_GAP
import com.example.newproject.ui.component.GroupDivider
import com.example.newproject.ui.component.GroupPanel
import com.example.newproject.ui.component.OPTION_DIVIDER_START
import com.example.newproject.ui.component.OptionRow
import com.example.newproject.ui.component.OptionRowLayout
import com.example.newproject.ui.component.ScrollingTabScreen
import com.example.newproject.ui.icon.AppIcons
import com.example.newproject.ui.notePaperOptionSubtitle
import com.example.newproject.ui.theme.AccentTones
import com.example.newproject.ui.theme.accentTones
import com.example.newproject.ui.vaultOptionSubtitle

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
    ScrollingTabScreen(title = "オプション") {
        GroupPanel {
            OptionRow(
                icon = AppIcons.Folder,
                title = "Vaultを変更",
                subtitle = vaultOptionSubtitle(vaultSelected),
                onClick = onSelectVault
            )
            GroupDivider(start = OPTION_DIVIDER_START)
            // 痕跡の退避と整理は「アプリが管理している非表示データを
            // 人間が扱えるようにする」という同じ性質なので、1画面へまとめる。
            OptionRow(
                icon = AppIcons.Drawers,
                title = "データ管理",
                subtitle = "読書痕跡の書き出し・読み戻し・整理",
                onClick = onManageData
            )
        }
        Spacer(modifier = Modifier.height(GROUP_GAP))
        GroupPanel {
            // OS設定には追従しない。暗い場所で読むかどうかは本人が決める。
            OptionSwitchRow(
                icon = if (darkTheme) AppIcons.Moon else AppIcons.Sun,
                title = "ダークモード",
                subtitle = null,
                checked = darkTheme,
                onCheckedChange = onToggleDarkTheme
            )
            GroupDivider(start = OPTION_DIVIDER_START)
            AccentRow(darkTheme = darkTheme, selected = accent, onSelect = onSelectAccent)
            GroupDivider(start = OPTION_DIVIDER_START)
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
}

/** アクセントの色を見本の丸から選ぶ行。丸の色は、今の明暗でそれを選んだときの色。 */
@Composable
private fun AccentRow(darkTheme: Boolean, selected: AppAccent, onSelect: (AppAccent) -> Unit) {
    OptionRowLayout(icon = AppIcons.Accent, title = "アクセントの色", subtitle = null) {
        // 丸の外側の押せる余白の分だけ右へ出し、丸の端をほかの行の右端にそろえる。
        Row(modifier = Modifier.offset(x = 10.dp).selectableGroup()) {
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

/** 見本の丸。選んでいる方は印を載せる（色の違いだけで示さない）。 */
@Composable
private fun AccentSwatch(tones: AccentTones, label: String, selected: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .selectable(selected = selected, interactionSource = source, indication = FocusRing(CircleShape), role = Role.RadioButton, onClick = onClick)
            .pressShrink(source)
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
    OptionRowLayout(
        icon = icon,
        title = title,
        subtitle = subtitle,
        // 行全体をスイッチとして扱う。スイッチの絵だけでなく行のどこを押しても切り替わり、
        // TalkBackにも「スイッチ」として1つだけ読み上げさせる。
        modifier = Modifier.toggleable(value = checked, onValueChange = onCheckedChange, role = Role.Switch)
    ) { CapsuleSwitch(checked = checked) }
}
