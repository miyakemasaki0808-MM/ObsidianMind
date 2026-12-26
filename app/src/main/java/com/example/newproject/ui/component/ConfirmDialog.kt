package com.example.newproject.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.intl.LocaleList
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newproject.ui.theme.DangerAction
import com.example.newproject.ui.theme.DialogButtonFace
import com.example.newproject.ui.theme.DialogInset
import com.example.newproject.ui.theme.OnSurface
import com.example.newproject.ui.theme.OnSurfaceMuted
import com.example.newproject.ui.theme.PanelDivider

/**
 * 操作の前に出す確認の窓（→ docs/dev/system/theme_and_ui_refactor.md 判断12）。左が取り消し、右が決定。
 *
 * [items] は決める対象の文の一覧で、多いときはその中を送る。**[caution] とボタンは、窓がどれだけ低くても送らずに見える** —
 * 取り消せないことに気づかずに決定できてしまう。
 * [destructive] は消す操作。アクセントで塗ると、消すことを勧めているように見える。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConfirmDialog(
    title: String,
    messages: List<String>,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    /** 取り消せないこと。太字の別の行で言う（→ docs/dev/system/ui_copy.md §2 の6）。 */
    caution: String? = null,
    items: List<String> = emptyList(),
    destructive: Boolean = false
) {
    BasicAlertDialog(onDismissRequest = onDismiss, modifier = Modifier.widthIn(max = DIALOG_WIDTH).fillMaxWidth()) {
        ConfirmPanel(title, messages, confirmLabel, onConfirm, onDismiss, caution, items, destructive)
    }
}

/** 窓の中身。**低い窓で縮むのは題と文の側**で、[caution] とボタンの高さを先に取る。 */
@Composable
internal fun ConfirmPanel(
    title: String,
    messages: List<String>,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    caution: String?,
    items: List<String>,
    destructive: Boolean
) {
    Surface(color = AlertDialogDefaults.containerColor, contentColor = OnSurface, shape = RoundedCornerShape(24.dp)) {
        Column(
            modifier = Modifier.padding(start = 16.dp, top = 22.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f, fill = false).padding(horizontal = 6.dp),
                verticalArrangement = Arrangement.spacedBy(DIALOG_TEXT_GAP)
            ) {
                BoxWithConstraints(Modifier.weight(1f, fill = false)) {
                    DialogBody(
                        room = constraints.maxHeight,
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        title = { Text(title, style = TitleStyle, modifier = Modifier.semantics { heading() }) },
                        items = { if (items.isNotEmpty()) DialogItems(items, Modifier.padding(vertical = 4.dp)) },
                        messages = { messages.forEach { Text(it, color = OnSurfaceMuted, style = MessageStyle) } }
                    )
                }
                caution?.let { Text(it, fontWeight = FontWeight.Bold, style = MessageStyle) }
            }
            // 文字を大きくして片方だけが2行になっても、2つの高さをそろえる。
            Row(modifier = Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DialogChoice(onDismiss, filledButtonColors(DialogButtonFace, OnSurface)) {
                    Text("キャンセル", fontSize = 16.sp, textAlign = TextAlign.Center)
                }
                DialogChoice(onConfirm, if (destructive) filledButtonColors(DialogButtonFace, DangerAction) else accentButtonColors()) {
                    Text(confirmLabel, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

/**
 * 題・一覧・説明を縦に並べる。見せられる高さ [room] に足りなければ**一覧から縮め**、1文も読めない低さになる手前で止めて、
 * 残りは全体を送らせる。説明を先に切ると、行の境目で切れて別の意味に読める。
 */
@Composable
private fun DialogBody(
    room: Int,
    modifier: Modifier,
    title: @Composable () -> Unit,
    items: @Composable () -> Unit,
    messages: @Composable () -> Unit
) = Layout(contents = listOf(title, items, messages), modifier = modifier) { (titles, lists, texts), constraints ->
    val gap = DIALOG_TEXT_GAP.roundToPx()
    val top = titles.map { it.measure(constraints) }
    val bottom = texts.map { it.measure(constraints) }
    val rest = (top + bottom).sumOf { it.height + gap }
    val listHeight = (room - rest).coerceIn(DIALOG_ITEMS_MIN_HEIGHT.roundToPx(), DIALOG_ITEMS_HEIGHT.roundToPx())
    val all = top + lists.map { it.measure(constraints.copy(maxHeight = listHeight)) } + bottom
    layout(constraints.maxWidth, all.sumOf { it.height } + gap * (all.size - 1)) {
        var y = 0
        all.forEach {
            it.place(0, y)
            y += it.height + gap
        }
    }
}

@Composable
private fun RowScope.DialogChoice(onClick: () -> Unit, colors: ButtonColors, label: @Composable RowScope.() -> Unit) = AppButton(
    onClick = onClick,
    modifier = Modifier.weight(1f).fillMaxHeight().heightIn(min = 48.dp),
    shape = RoundedCornerShape(24.dp),
    colors = colors,
    // 文字を1.3倍にした6文字の決定の言葉が、1行に入る幅を残す。
    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
    content = label
)

@Composable
private fun DialogItems(items: List<String>, modifier: Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(DialogInset)
            .verticalScroll(rememberScrollState())
    ) {
        items.forEachIndexed { i, item ->
            if (i > 0) HorizontalDivider(color = PanelDivider)
            Text(
                item,
                fontSize = 13.sp,
                lineHeight = 19.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
            )
        }
    }
}

private val DIALOG_WIDTH = 312.dp

/** 一覧の最大の高さ。2行の文が並んだとき、行の途中で切れる高さにする — 行の境目で切れると、続きがあると気づけない。 */
private val DIALOG_ITEMS_HEIGHT = 284.dp

/** 低い窓で一覧を縮める下限。文字が1.3倍でも、2行の文が1つ読める。 */
private val DIALOG_ITEMS_MIN_HEIGHT = 80.dp
private val DIALOG_TEXT_GAP = 8.dp

// 語の途中で折ると、最後の1〜2文字だけが次の行へ落ちる。語の区切りは日本語と分かっている文でだけ効くので、端末の言語に任せない。
private val Japanese = LocaleList("ja")
private val PhraseBreak = LineBreak(LineBreak.Strategy.HighQuality, LineBreak.Strictness.Strict, LineBreak.WordBreak.Phrase)
private val TitleStyle = TextStyle(fontSize = 17.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold, lineBreak = PhraseBreak, localeList = Japanese)
private val MessageStyle = TextStyle(fontSize = 14.sp, lineHeight = 21.sp, lineBreak = PhraseBreak, localeList = Japanese)
