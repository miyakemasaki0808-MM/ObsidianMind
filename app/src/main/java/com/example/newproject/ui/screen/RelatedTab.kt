package com.example.newproject.ui.screen

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newproject.model.NoteLoadId
import com.example.newproject.model.NoteUiState
import com.example.newproject.model.RelatedNote
import com.example.newproject.model.state.BacklinkRow
import com.example.newproject.model.state.RebuttalSentence
import com.example.newproject.model.state.RelatedNotesState
import com.example.newproject.ui.component.GROUP_GAP
import com.example.newproject.ui.component.GROUP_INSET
import com.example.newproject.ui.component.GroupBodyPadding
import com.example.newproject.ui.component.GroupDivider
import com.example.newproject.ui.component.GroupHeading
import com.example.newproject.ui.component.GroupPanel
import com.example.newproject.ui.component.ScrollingTabScreen
import com.example.newproject.ui.relatedReasonLabel
import com.example.newproject.ui.theme.AccentText
import com.example.newproject.ui.theme.OnSurface
import com.example.newproject.ui.theme.OnSurfaceFaint
import com.example.newproject.ui.theme.OnSurfaceMetaBlue
import com.example.newproject.ui.theme.OnSurfaceMuted
import com.example.newproject.ui.theme.PanelChip
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ---------------------------------------------------------------------------
// タブ2: 関連ノート
// ---------------------------------------------------------------------------

@Composable
fun RelatedTab(
    uiState: NoteUiState,
    onOpenNote: (RelatedNote) -> Unit,
    /** バックナンバーの行を、今のノートとしてリンクのある節の見出しから開く（→ features/backlinks.md §3）。 */
    onOpenBacklink: (BacklinkRow) -> Unit
) {
    ScrollingTabScreen(title = "Connect", subtitle = "いま読んでいるノートと、つながる思考。") {
        Column(modifier = Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(GROUP_GAP)) {
            if (uiState.relatedNotesState is RelatedNotesState.Idle) {
                GroupPanel {
                    Text(
                        text = "ノートを開くと、リンクとAIの関連がここに集まります。",
                        color = OnSurfaceFaint,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(GroupBodyPadding)
                    )
                }
            } else {
                RelatedNotesPanel(
                    state = uiState.relatedNotesState,
                    onNoteClick = onOpenNote
                )
            }
            // 選べたときだけ出す。探している途中も、見つからなかったことも出さない（自動で走る機能）。
            uiState.rebuttalSentence?.let { sentence -> RebuttalPanel(sentence = sentence, onOpenSource = onOpenNote) }
            val backlinks = backlinksSectionFor(uiState.backlinks, uiState.knowledgeIndexProgress)
            if (backlinks != BacklinksSection.Hidden) {
                BacklinksPanel(section = backlinks, noteLoadId = uiState.noteLoadId, onOpen = onOpenBacklink)
            }
        }
    }
}

/**
 * 関連タブの「このノートのバックナンバー」（→ features/backlinks.md §3）。**節は畳まずに出す** — タブを開いた人は一覧を読みに来ている。
 * 行は3件までで、残りは「ほか N 件」に畳む。関連の一覧とは混ぜず、別の枠に置く。
 */
@Composable
internal fun BacklinksPanel(
    section: BacklinksSection,
    noteLoadId: NoteLoadId,
    onOpen: (BacklinkRow) -> Unit,
    modifier: Modifier = Modifier
) {
    val more = rememberBacklinksExpansion(noteLoadId)
    Column(modifier = modifier) {
        val count = (section as? BacklinksSection.Rows)?.rows?.size
        GroupHeading("$BACKLINKS_HEADING${count?.let { " ${it}件" }.orEmpty()}")
        GroupPanel {
            when (section) {
                is BacklinksSection.Rows -> BacklinkRowList(rows = section.rows, more = more, grouped = true, onOpen = onOpen)
                is BacklinksSection.Building ->
                    Text(backlinksProgressText(section), fontSize = 13.sp, color = OnSurfaceMuted, modifier = Modifier.padding(GroupBodyPadding))
                BacklinksSection.Unavailable ->
                    Text(BACKLINKS_UNAVAILABLE_TEXT, fontSize = 13.sp, color = OnSurfaceFaint, modifier = Modifier.padding(GroupBodyPadding))
                BacklinksSection.Hidden -> Unit
            }
        }
    }
}

/**
 * 反証の一文の枠（→ features/rebuttal_sentence.md §5.7）。**色も形も足さない** — 関連ノートと同じ面に載せる。
 * 出どころの行を押すと、関連ノートと同じくそのノートへ移る。
 */
@Composable
internal fun RebuttalPanel(
    sentence: RebuttalSentence,
    onOpenSource: (RelatedNote) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        GroupHeading(REBUTTAL_HEADING)
        GroupPanel { RebuttalSentenceBody(sentence = sentence, grouped = true, onOpenSource = onOpenSource) }
    }
}

/**
 * 反証の一文の中身。関連タブの枠と余白ペインで共有する。見出しの見え方だけが置き場で違う。
 *
 * **出どころは関連ノートの行をそのまま使う**（→ features/rebuttal_sentence.md 判断6）。
 * 同じ意味の行が2つの見た目で並ばないように、タップの先・linked・更新日を関連ノートと揃える。
 * [grouped] は [RelatedNoteItem] と同じ。
 */
@Composable
internal fun RebuttalSentenceBody(sentence: RebuttalSentence, grouped: Boolean = false, onOpenSource: (RelatedNote) -> Unit) {
    // 見出しの下に定義の文を添えない（→ system/ui_copy.md §2 の2）。何の一文かは見出しと出どころの行が言う。
    Text(
        text = sentence.text,
        fontSize = 14.sp,
        lineHeight = 19.sp,
        color = OnSurface,
        modifier = if (grouped) Modifier.padding(start = GROUP_INSET, end = GROUP_INSET, top = 12.dp) else Modifier
    )
    Spacer(modifier = Modifier.height(if (grouped) 12.dp else 8.dp))
    GroupDivider(start = if (grouped) GROUP_INSET else 0.dp)
    RelatedNoteItem(note = sentence.source, grouped = grouped, onClick = { onOpenSource(sentence.source) })
}

internal const val REBUTTAL_HEADING = "反証の一文"

/** 関連ノートとAI推薦。**別々のまとまりにする** — 選ばれ方が違い、どちらで出たのかは見出しだけが言う。 */
@Composable
internal fun RelatedNotesPanel(
    state: RelatedNotesState,
    onNoteClick: (RelatedNote) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(GROUP_GAP)) {
        when (state) {
            is RelatedNotesState.Idle -> Unit
            is RelatedNotesState.Loading -> NoteGroup(RELATED_HEADING) {
                Row(modifier = Modifier.padding(GroupBodyPadding), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = AccentText
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("関連ノートを検索中…", fontSize = 13.sp, color = OnSurfaceMuted)
                }
            }
            is RelatedNotesState.Success -> {
                val hasAi = state.aiNotes.isNotEmpty()
                if (state.relatedNotes.isNotEmpty()) {
                    NoteGroup(RELATED_HEADING) {
                        state.relatedNotes.forEachIndexed { index, note ->
                            if (index > 0) GroupDivider()
                            RelatedNoteItem(note = note, grouped = true, onClick = { onNoteClick(note) })
                        }
                    }
                } else if (!hasAi) {
                    NoteGroup(RELATED_HEADING) {
                        Text(
                            "関連ノートは見つかりませんでした。",
                            fontSize = 13.sp,
                            color = OnSurfaceFaint,
                            modifier = Modifier.padding(GroupBodyPadding)
                        )
                    }
                }
                // **AI推薦が無いなら見出しごと出さない。** 自動で走る機能なので、
                // 使えない理由も「見つかりませんでした」も画面に置かない。
                if (hasAi) {
                    NoteGroup("AI推薦") {
                        state.aiNotes.forEachIndexed { index, note ->
                            if (index > 0) GroupDivider()
                            // 近いと見た根拠を1つ、数字を使わずに添える（弱い根拠しか無ければ出さない）。
                            RelatedNoteItem(
                                note = note,
                                detail = note.reason?.let(::relatedReasonLabel),
                                grouped = true,
                                onClick = { onNoteClick(note) }
                            )
                        }
                    }
                }
            }
        }
    }
}

private const val RELATED_HEADING = "関連ノート"

@Composable
private fun NoteGroup(heading: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        GroupHeading(heading)
        GroupPanel(content = content)
    }
}

/** ノート1件の行。[grouped] は、まとまりの面（[GroupPanel]）に置くとき。左右の余白を行が持ち、押した印を面の端まで出す。 */
@Composable
internal fun RelatedNoteItem(note: RelatedNote, onClick: () -> Unit, detail: String? = null, grouped: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = noteRowMinHeight(grouped))
            .clickable(onClickLabel = "開く", onClick = onClick)
            .padding(noteRowPadding(grouped)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = note.title,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                color = OnSurface
            )
            detail?.let {
                Text(
                    text = it,
                    fontSize = 11.sp,
                    color = OnSurfaceMetaBlue,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            note.lastModified?.let { millis ->
                Text(
                    text = "更新 ${formatNoteDate(millis)}",
                    fontSize = 11.sp,
                    color = OnSurfaceMetaBlue,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (note.isWikilinked) {
            Surface(
                color = PanelChip,
                shape = RoundedCornerShape(4.dp)
            ) {
                Text(
                    text = "linked",
                    color = OnSurfaceMuted,
                    fontSize = 11.sp,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

/** 押せる行の余白と高さの下限。まとまりの面の中と、余白ペインの中で違う。 */
internal fun noteRowPadding(grouped: Boolean): PaddingValues =
    if (grouped) PaddingValues(horizontal = GROUP_INSET, vertical = 9.dp) else PaddingValues(vertical = 6.dp)

internal fun noteRowMinHeight(grouped: Boolean): Dp = if (grouped) 48.dp else 44.dp

// UIスレッドからのみ呼ぶ前提（SimpleDateFormatはスレッドセーフでないため）
private val noteDateFormat = SimpleDateFormat("yyyy/MM/dd", Locale.JAPAN)

private fun formatNoteDate(epochMillis: Long): String =
    noteDateFormat.format(Date(epochMillis))
