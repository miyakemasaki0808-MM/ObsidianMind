package com.example.newproject.ui.screen

import com.example.newproject.ui.component.FocusTint
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.remember
import com.example.newproject.ui.component.pressShrink
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.newproject.ui.component.AppButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import com.example.newproject.ui.component.AppTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.Surface
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newproject.domain.NoteLink
import com.example.newproject.domain.markdown.MarkdownBlock
import com.example.newproject.model.RelatedNote
import com.example.newproject.ui.component.accentButtonColors
import com.example.newproject.ui.icon.AppIcons
import com.example.newproject.ui.theme.AccentTint
import com.example.newproject.model.state.SideFace
import com.example.newproject.model.state.SideReadingState
import com.example.newproject.model.state.note
import com.example.newproject.ui.markdown.MarkdownNoteContent
import com.example.newproject.ui.markdown.EndSpace
import com.example.newproject.ui.markdown.placeBlockAtTop
import com.example.newproject.ui.markdown.NoteImageLoader
import com.example.newproject.ui.theme.AccentText
import com.example.newproject.ui.theme.OnSurface
import com.example.newproject.ui.theme.OnSurfaceMuted

/**
 * 並べ読みの右側（→ features/margin_pane.md §5.9）。関連ノートを**眺めるだけ**で、今のノートにはしない。
 * 中のリンクは右のまま辿る（→ features/desk_foundation.md）。
 *
 * 進捗の報告も見出しの印も置かず、画像の寸法の入れ物も渡さない — 左の読書と、左の画像の測定に右を混ぜない。
 * 「このノートへ移る」は、右で読んでいたブロックを添えて普通に開く。
 */
@Composable
internal fun SideReadingPane(
    /** [SideReadingState.Idle] では呼ばない。 */
    state: SideReadingState,
    /** 読めたノートの本文の解析結果。読める前は null。 */
    blocks: List<MarkdownBlock>?,
    imageLoader: NoteImageLoader?,
    onBack: () -> Unit,
    /** 右で読んでいたブロック [startBlock] から、[RelatedNote] を普通に開く。 */
    onMove: (note: RelatedNote, startBlock: Int) -> Unit,
    onRetry: (RelatedNote) -> Unit,
    /**
     * 右の本文の位置。**右のノートごとに、呼ぶ側が持つ** — この面はペインを出せない窓では組まれないので、
     * ここに置くと開き直したときに失う（→ features/desk_foundation.md 判断3）。
     */
    listState: LazyListState,
    /** 右の本文の末尾の余白（見出しを上端に置くため → [EndSpace]）。**[listState] と同じく右のノートごとに呼ぶ側が持つ。** */
    endSpace: EndSpace,
    /** リンクから開いたなら、その見出し（→ features/note_links.md）。関連の候補から開いたなら null。 */
    linkStart: SideLinkStart?,
    /**
     * 送り終えたリンクの要求の番号。リンクの始まりへ送るのは、読めた後に要求ごとに1度だけ。
     * **位置と同じ寿命で呼ぶ側が持つ** — 面と一緒に消えると、開き直すたびに見出しへ送り直して読み進めた位置を戻す。
     */
    handledLinkRequest: Long,
    onLinkRequestHandled: (request: Long) -> Unit,
    /** リンクの見出しがこのノートに無かった。先頭から始めたことを知らせる。 */
    onHeadingMissing: (heading: String) -> Unit,
    /** 右のノートの中のリンクを押したとき（→ features/desk_foundation.md §5）。null ならリンクは押せない文字列のまま描く。 */
    onLink: ((NoteLink) -> Unit)?,
    modifier: Modifier = Modifier
) {
    val note = state.note ?: return
    val currentOnHeadingMissing by rememberUpdatedState(onHeadingMissing)
    val currentOnLinkRequestHandled by rememberUpdatedState(onLinkRequestHandled)
    val ready = state is SideReadingState.Ready && blocks != null
    LaunchedEffect(linkStart, ready) {
        val start = linkStart ?: return@LaunchedEffect
        if (!ready || start.request == handledLinkRequest) return@LaunchedEffect
        currentOnLinkRequestHandled(start.request)
        // **見出しが無くても見つからなくても先頭へ送る。** 同じノートを開き直したときは、位置がノートごとに残っている。
        val (block, headingMissing) = noteStartBlock(blocks, start.heading, fallback = 0, start.headingOccurrence)
        // 末尾に近い見出しでも上端に置く。前の見出しのための余白は消してから送る（→ placeBlockAtTop）。
        placeBlockAtTop(listState, endSpace, block)
        if (headingMissing && start.heading != null) currentOnHeadingMissing(start.heading)
    }
    Column(modifier = modifier.fillMaxSize().padding(start = 20.dp, end = 20.dp, top = 16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            AppTextButton(
                onClick = onBack,
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)
            ) {
                Icon(AppIcons.Back, contentDescription = null, tint = AccentText, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("余白へ戻る", color = AccentText, fontSize = 13.sp)
            }
            AppButton(
                // 読めていなければ先頭から開く。
                onClick = { onMove(note, if (state is SideReadingState.Ready) listState.firstVisibleItemIndex else 0) },
                colors = accentButtonColors(),
                shape = RoundedCornerShape(20.dp)
            ) { Text("このノートへ移る", fontSize = 13.sp) }
        }
        Text(
            text = note.title,
            color = OnSurface,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 8.dp)
        )
        when (state) {
            is SideReadingState.Loading -> CircularProgressIndicator(
                modifier = Modifier.padding(top = 16.dp).size(20.dp),
                color = AccentText,
                strokeWidth = 2.dp
            )

            // **失敗は右側だけに出す。** 左の読書と書きかけは止めない。
            is SideReadingState.Failed -> Column(modifier = Modifier.padding(top = 12.dp)) {
                Text(
                    text = state.message,
                    color = OnSurfaceMuted,
                    fontSize = 12.sp
                )
                AppTextButton(onClick = { onRetry(note) }) { Text("もう一度", color = AccentText, fontSize = 13.sp) }
            }

            // **解析が届くまで本文を描かない。** 描くと描画側の予備の解析が Main で走る（→ NoteContentPanel と同じ）。
            is SideReadingState.Ready -> if (blocks != null) {
                MarkdownNoteContent(
                    content = "",
                    modifier = Modifier.padding(top = 12.dp).weight(1f),
                    listState = listState,
                    precomputedBlocks = blocks,
                    imageLoader = imageLoader,
                    imageMeasurements = null,
                    onLink = onLink,
                    endSpace = endSpace
                )
            }

            SideReadingState.Idle -> Unit
        }
    }
}

/**
 * 並べ読みの間に、右の面の上に「書きかけ｜資料」の切替を出すか（→ features/margin_quote.md §5.6）。
 * **右が書きかけのときは必ず出す** — 書きかけを空にしても、右のノートへ戻る入口を消さない。資料のときは書きかけがあるときだけ。
 */
internal fun showsSideFaceSwitch(reading: Boolean, face: SideFace, hasDraft: Boolean): Boolean =
    reading && (face == SideFace.Draft || hasDraft)

/**
 * 並べた相手として時間を数えるノート（→ features/desk_memory.md §5）。**右に資料として見えているときだけ**で、
 * 読み込み中・失敗・書きかけを出している間・右の面が隠れている間（[supportingShown] が偽）は null。
 */
internal fun besideShownNote(state: SideReadingState, supportingShown: Boolean): RelatedNote? =
    (state as? SideReadingState.Ready)?.takeIf { supportingShown && it.face == SideFace.Reference }?.note

/** 切替の資料の側の語。右のノートの題名を添え、何へ戻るかを分かるようにする。 */
internal fun sideReferenceLabel(title: String?): String = if (title.isNullOrBlank()) "資料" else "資料（$title）"

/**
 * 「書きかけ｜資料」の切替（→ features/margin_quote.md §5.6）。押すたびに右の面が替わり、どちらも位置を保つ。
 * **今どちらを出しているかを読み上げる**（選ばれた方を選択中として示す）。
 */
@Composable
internal fun SideFaceSwitch(face: SideFace, title: String?, onSelect: (SideFace) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier = modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        SideFaceTab(label = "書きかけ", selected = face == SideFace.Draft, onClick = { onSelect(SideFace.Draft) }, modifier = Modifier)
        SideFaceTab(label = sideReferenceLabel(title), selected = face == SideFace.Reference, onClick = { onSelect(SideFace.Reference) }, modifier = Modifier.weight(1f, fill = false))
    }
}

/** 見える面は小さく、押せる範囲だけを 48dp に取る。 */
@Composable
private fun SideFaceTab(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val source = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .selectable(selected = selected, interactionSource = source, indication = FocusTint, role = Role.Tab, onClick = onClick)
            .pressShrink(source)
            .heightIn(min = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(color = if (selected) AccentTint else Color.Transparent, shape = RoundedCornerShape(16.dp)) {
            Text(
                text = label,
                color = if (selected) AccentText else OnSurfaceMuted,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
    }
}
