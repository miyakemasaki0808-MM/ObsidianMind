package com.example.newproject.ui.screen

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newproject.ui.TitleBody
import com.example.newproject.ui.component.GradientHeader
import com.example.newproject.ui.component.ModeToggleChip
import com.example.newproject.ui.component.SCREEN_HORIZONTAL_PADDING
import com.example.newproject.ui.component.TabScreen
import com.example.newproject.ui.component.accentButtonColors
import com.example.newproject.ui.component.contentInsets
import com.example.newproject.ui.component.titlePassed
import com.example.newproject.ui.icon.AppIcons
import com.example.newproject.ui.titleBodyFor
import com.example.newproject.ui.titleMatchLocation
import com.example.newproject.model.ExploreQueryStore
import com.example.newproject.model.HistoryEntry
import com.example.newproject.model.NoteFolder
import com.example.newproject.model.NoteUiState
import com.example.newproject.model.state.SearchState
import com.example.newproject.model.state.TitleMatch
import com.example.newproject.model.state.TitleSearchState
import com.example.newproject.model.RelatedNote
import com.example.newproject.ui.theme.PanelChip
import com.example.newproject.ui.theme.PanelDividerStrong
import com.example.newproject.ui.theme.OnSurfaceFaint
import com.example.newproject.ui.theme.OnSurfaceMuted
import com.example.newproject.ui.theme.ErrorText
import com.example.newproject.ui.theme.AccentText
import com.example.newproject.ui.theme.AccentTint
import com.example.newproject.ui.theme.OnSurface
import com.example.newproject.ui.theme.Panel
import com.example.newproject.ui.theme.PanelDivider

private enum class ExploreMode { Title, Ai }

/**
 * Explore（さがすタブ → features/ai_picker.md）。タイトルから探すか、ことばで Nano に3件選ばせる。
 *
 * タイトルの結果は Vault 全体の件数まで伸びるので、タブ全体を遅延リストで組む。
 * 打った言葉は [query]（ViewModel が持つ Compose の状態）に置き、タブを離れても範囲と結果と一緒に残す。
 * モードだけはここが持ち、タブを離れると最初へ戻る。開くたびにタイトルから始めるのはこのため。
 */
@Composable
fun SearchTab(
    uiState: NoteUiState,
    query: ExploreQueryStore,
    onSelectFolder: (NoteFolder?) -> Unit,
    onSearchTitle: (String) -> Unit,
    onSearch: (String) -> Unit,
    onSearchWholeVault: (String) -> Unit,
    onOpenNote: (RelatedNote) -> Unit
) {
    var mode by remember { mutableStateOf(ExploreMode.Title) }
    val focusManager = LocalFocusManager.current
    val isLoading = uiState.searchState is SearchState.Loading

    val listState = rememberLazyListState()
    TabScreen(title = "Explore", scroll = listState, titlePassed = listState::titlePassed) {
        LazyColumn(
            state = listState,
            // 一覧は画面の端まで広げ、左右の余白は各行で取る（一覧は自分の枠で中身を切る）。
            // **キーボードの分は一覧の外で避ける。** 一覧が低くなれば、打っている欄が見える所まで自動で送られる。中の余白で避けると送られない。
            modifier = Modifier.fillMaxSize().imePadding().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            contentPadding = contentInsets().exclude(WindowInsets.ime).only(WindowInsetsSides.Vertical).add(WindowInsets(top = 8.dp, bottom = 12.dp)).asPaddingValues()
        ) {
            item(key = "header") {
                GradientHeader(
                    title = "Explore",
                    subtitle = "タイトルで探すか、ことばで手繰る。",
                    modifier = Modifier.exploreRowPadding()
                )
            }
            item(key = "mode") {
                Row(
                    modifier = Modifier
                        .exploreRowPadding()
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ModeToggleChip(
                        label = "タイトル",
                        selected = mode == ExploreMode.Title,
                        modifier = Modifier.weight(1f)
                    ) {
                        // AI のモードで打った言葉はまだ照らしていないので、戻ったときに照らす。
                        if (mode != ExploreMode.Title) onSearchTitle(query.text)
                        mode = ExploreMode.Title
                    }
                    ModeToggleChip(
                        label = "AI",
                        selected = mode == ExploreMode.Ai,
                        modifier = Modifier.weight(1f)
                    ) { mode = ExploreMode.Ai }
                }
            }
            // モードを替えても入力欄の位置とフォーカスを保つ。範囲のチップは入力欄の下に置く。
            item(key = "query") {
                OutlinedTextField(
                    value = query.text,
                    onValueChange = {
                        query.set(it)
                        // タイトルは打つたびに Vault 全体を照らす。AI のモードでは結果を出さないので照らさない。
                        if (mode == ExploreMode.Title) onSearchTitle(it)
                    },
                    modifier = Modifier
                        .exploreRowPadding()
                        .fillMaxWidth()
                        .padding(top = 14.dp),
                    placeholder = {
                        Text(if (mode == ExploreMode.Title) "タイトルの一部" else "例: 習慣化について書いたやつ")
                    },
                    // 言葉を入れて入力を終えると、カーソルも案内の文字も消える。枠は薄いので、虫眼鏡が欄の目印になる。
                    leadingIcon = {
                        Icon(AppIcons.Search, contentDescription = null, tint = OnSurfaceMuted, modifier = Modifier.size(20.dp))
                    },
                    singleLine = true,
                    // AI の検索は数十秒かかるので、確定キーでは走らせない。ボタンを押したときだけ。
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    shape = RoundedCornerShape(16.dp),
                    // 入力欄も不透明な面を持たせる。透けたままだと入力文字のコントラストが
                    // 背後の停止色で変わり、Aqua帯では白文字が 2.07 まで落ちる。
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Panel,
                        unfocusedContainerColor = Panel,
                        focusedTextColor = OnSurface,
                        unfocusedTextColor = OnSurface,
                        cursorColor = AccentText,
                        focusedBorderColor = AccentText,
                        unfocusedBorderColor = PanelDividerStrong,
                        focusedPlaceholderColor = OnSurfaceFaint,
                        unfocusedPlaceholderColor = OnSurfaceFaint
                    )
                )
            }
            when (mode) {
                ExploreMode.Title -> titleResults(
                    query = query.text,
                    uiState = uiState,
                    onOpenNote = onOpenNote,
                    onSearchWithAi = {
                        mode = ExploreMode.Ai
                        onSearchWholeVault(query.text)
                    }
                )
                ExploreMode.Ai -> {
                    item(key = "scope") { ScopeChips(uiState = uiState, onSelectFolder = onSelectFolder) }
                    item(key = "search") {
                        Button(
                            onClick = { onSearch(query.text) },
                            enabled = query.text.isNotBlank() && !isLoading,
                            modifier = Modifier
                                .exploreRowPadding()
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .height(48.dp),
                            colors = accentButtonColors(),
                            shape = RoundedCornerShape(24.dp)
                        ) { Text("ことばでさがす") }
                    }
                    item(key = "result") {
                        SearchResultPanel(
                            state = uiState.searchState,
                            onNoteClick = onOpenNote,
                            modifier = Modifier.exploreRowPadding().padding(top = 16.dp)
                        )
                    }
                    historyPanel(uiState.todayHistory, onOpenNote)
                }
            }
        }
    }
}

private fun Modifier.exploreRowPadding(): Modifier = padding(horizontal = SCREEN_HORIZONTAL_PADDING)

/** タイトルのモードの、入力欄より下。 */
private fun LazyListScope.titleResults(
    query: String,
    uiState: NoteUiState,
    onOpenNote: (RelatedNote) -> Unit,
    onSearchWithAi: () -> Unit
) {
    when (titleBodyFor(query, uiState.titleSearch)) {
        TitleBody.History -> historyPanel(uiState.todayHistory, onOpenNote)
        TitleBody.Scanning -> item(key = "title-message") {
            MessagePanel { LoadingRow("ノートの一覧を読んでいます…") }
        }
        TitleBody.Failed -> item(key = "title-message") {
            // 失敗の文は FailureScene.NoteList が決める。例外の文を後ろへ足さない。
            val message = (uiState.titleSearch as? TitleSearchState.Error)?.message ?: "ノートの一覧を読めませんでした。"
            MessagePanel {
                Text(message, fontSize = 13.sp, color = ErrorText)
            }
        }
        TitleBody.NoMatch -> item(key = "title-message") {
            MessagePanel {
                Text("タイトルに見つかりませんでした。", fontSize = 13.sp, color = OnSurfaceFaint)
                TextButton(
                    onClick = onSearchWithAi,
                    colors = ButtonDefaults.textButtonColors(contentColor = AccentText)
                ) { Text("同じことばを AI でさがす") }
            }
        }
        TitleBody.Matches -> {
            val matches = (uiState.titleSearch as? TitleSearchState.Matches)?.matches.orEmpty()
            itemsIndexed(matches, key = { _, match -> match.note.ref.value }) { index, match ->
                TitleMatchRow(
                    match = match,
                    isFirst = index == 0,
                    isLast = index == matches.lastIndex,
                    onClick = { onOpenNote(match.note) }
                )
            }
        }
    }
}

private fun LazyListScope.historyPanel(entries: List<HistoryEntry>, onNoteClick: (RelatedNote) -> Unit) {
    if (entries.isEmpty()) return
    item(key = "history") {
        TodayHistoryPanel(
            entries = entries,
            onNoteClick = onNoteClick,
            modifier = Modifier.exploreRowPadding().padding(top = 16.dp)
        )
    }
}

/** 結果の1行。遅延リストの行どうしが1枚のパネルに見えるよう、端の行だけ角を丸める。 */
@Composable
private fun TitleMatchRow(match: TitleMatch, isFirst: Boolean, isLast: Boolean, onClick: () -> Unit) {
    val corner = 8.dp
    Surface(
        modifier = Modifier
            .exploreRowPadding()
            .fillMaxWidth()
            .padding(top = if (isFirst) 16.dp else 0.dp),
        color = Panel,
        shape = RoundedCornerShape(
            topStart = if (isFirst) corner else 0.dp,
            topEnd = if (isFirst) corner else 0.dp,
            bottomStart = if (isLast) corner else 0.dp,
            bottomEnd = if (isLast) corner else 0.dp
        )
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp)) {
            RelatedNoteItem(
                note = match.note,
                detail = titleMatchLocation(match.folderPath),
                onClick = onClick
            )
            if (!isLast) HorizontalDivider(color = PanelDivider, thickness = 0.5.dp)
        }
    }
}

@Composable
private fun MessagePanel(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier
            .exploreRowPadding()
            .fillMaxWidth()
            .padding(top = 16.dp),
        color = Panel,
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), content = content)
    }
}

@Composable
private fun LoadingRow(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AccentText)
        Spacer(modifier = Modifier.width(8.dp))
        Text(text, fontSize = 13.sp, color = OnSurfaceMuted)
    }
}

/** AI のモードの範囲。「すべて」の限界はここで言う — 候補はタイトルが近い40本に絞られる。 */
@Composable
private fun ScopeChips(uiState: NoteUiState, onSelectFolder: (NoteFolder?) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
        // 横に送るチップは画面の端まで届かせ、中身の余白で揃える。
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .exploreRowPadding(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FolderChip(label = "すべて", selected = uiState.selectedFolder == null) {
                onSelectFolder(null)
            }
            uiState.folders.forEach { folder ->
                FolderChip(
                    label = folder.name,
                    selected = uiState.selectedFolder?.documentId == folder.documentId
                ) { onSelectFolder(folder) }
            }
        }
        if (uiState.selectedFolder == null) {
            // 既定の状態で出る注記なので、失敗の色を使わずに静かに出す（→ ai_picker 判断1・system/ui_copy.md §5）。
            ScopeNote(SEARCH_ALL_SCOPE_NOTE)
        }
        // フォルダ列挙に失敗しても「すべて」では検索できる。操作を止めない注記に留める。
        uiState.foldersError?.let { ScopeNote(it) }
    }
}

/** 範囲が「すべて」のときの注記。フォルダを選ぶと候補の絞り方が変わることだけを言い、内部の本数は出さない。 */
internal const val SEARCH_ALL_SCOPE_NOTE = "フォルダを選ぶと、中身まで深く探せます"

/** 結果の空の場。いくつ出るかは言わない。 */
internal const val SEARCH_IDLE_TEXT = "ことばを入れると、近いノートが出ます"

/** AI が選ばなかったときの断り書き。**理由は言わない**（→ features/ai_picker.md 判断1）。 */
internal const val SEARCH_KEYWORD_NOTICE = "ことばの一致で出しています"

/** グラデーション直上に文字を置かない。注記も面を持たせる。 */
@Composable
private fun ScopeNote(message: String, color: Color = OnSurfaceFaint) {
    Surface(
        color = Panel,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.exploreRowPadding().padding(top = 6.dp)
    ) {
        Text(
            text = message,
            color = color,
            fontSize = 12.sp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
        )
    }
}

/** 当日分の閲覧履歴。タップで検索結果と同じ導線でノートを開き直す。 */
@Composable
private fun TodayHistoryPanel(
    entries: List<HistoryEntry>,
    onNoteClick: (RelatedNote) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Panel,
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                "今日読んだノート",
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = OnSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            entries.forEachIndexed { index, entry ->
                val note = RelatedNote(title = entry.title, ref = entry.ref, isWikilinked = false)
                RelatedNoteItem(note = note, onClick = { onNoteClick(note) })
                if (index < entries.lastIndex) {
                    HorizontalDivider(color = PanelDivider, thickness = 0.5.dp)
                }
            }
        }
    }
}

@Composable
private fun FolderChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        // 選ばれているかを読み上げにも出す。太字と面の色だけだと、見えない利用者にはどの範囲で探すのか分からない。
        // 言い方はモードのチップ（ModeToggleChip）と揃える。
        modifier = Modifier.semantics { stateDescription = if (selected) "選択中" else "未選択" },
        shape = RoundedCornerShape(999.dp),
        // 未選択も不透明にする。透かすと、文字の読みやすさが下地しだいで変わる。
        color = if (selected) AccentTint else PanelChip
    ) {
        Text(
            text = label,
            color = if (selected) AccentText else OnSurfaceMuted,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
        )
    }
}

@Composable
private fun SearchResultPanel(
    state: SearchState,
    onNoteClick: (RelatedNote) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = Panel,
        shape = RoundedCornerShape(8.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            when (state) {
                is SearchState.Idle -> Text(
                    SEARCH_IDLE_TEXT,
                    fontSize = 13.sp,
                    color = OnSurfaceFaint
                )
                is SearchState.Loading -> LoadingRow("さがしています…")
                is SearchState.Success -> {
                    // AIが選ばなかったことだけを添える。**理由は書かない** —
                    // 使えなかったのか、動いてIDを返さなかったのかで、ここに出ているものは変わらないから。
                    // **0件でも出す。** 結果ありの枝に入れると、「見つかりませんでした。」だけが出て、
                    // AIを使わずに探した事実が消える。
                    if (!state.isAiAssisted) {
                        Text(
                            SEARCH_KEYWORD_NOTICE,
                            fontSize = 12.sp,
                            color = OnSurfaceFaint
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    if (state.results.isEmpty()) {
                        Text("見つかりませんでした。", fontSize = 13.sp, color = OnSurfaceFaint)
                    } else {
                        state.results.forEachIndexed { index, row ->
                            RelatedNoteItem(
                                note = row.note,
                                detail = titleMatchLocation(row.folderPath),
                                onClick = { onNoteClick(row.note) }
                            )
                            if (index < state.results.lastIndex) {
                                HorizontalDivider(color = PanelDivider, thickness = 0.5.dp)
                            }
                        }
                    }
                }
                // 失敗の文は FailureScene が決める。前置きを足すと「さがせませんでした」と二重になる。
                is SearchState.Error -> Text(
                    state.message,
                    fontSize = 13.sp,
                    color = ErrorText
                )
            }
        }
    }
}
