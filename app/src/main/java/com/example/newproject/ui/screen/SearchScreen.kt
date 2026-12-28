package com.example.newproject.ui.screen

import com.example.newproject.ui.component.FocusRing
import androidx.compose.foundation.indication
import androidx.compose.foundation.clickable
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.IconButton
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import com.example.newproject.ui.component.FocusCircle
import com.example.newproject.ui.component.pressShrink
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import com.example.newproject.ui.component.AppButton
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.example.newproject.ui.component.AppTextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newproject.model.ExploreQueryStore
import com.example.newproject.model.HistoryEntry
import com.example.newproject.model.NoteFolder
import com.example.newproject.model.NoteUiState
import com.example.newproject.model.RelatedNote
import com.example.newproject.model.state.SearchState
import com.example.newproject.model.state.TitleMatch
import com.example.newproject.model.state.TitleSearchState
import com.example.newproject.ui.TitleBody
import com.example.newproject.ui.component.GROUP_CORNER
import com.example.newproject.ui.component.GROUP_GAP
import com.example.newproject.ui.component.GROUP_INSET
import com.example.newproject.ui.component.GradientHeader
import com.example.newproject.ui.component.GroupBodyPadding
import com.example.newproject.ui.component.GroupDivider
import com.example.newproject.ui.component.GroupPanel
import com.example.newproject.ui.component.SCREEN_HORIZONTAL_PADDING
import com.example.newproject.ui.component.SegmentedSwitch
import com.example.newproject.ui.component.TabScreen
import com.example.newproject.ui.component.accentButtonColors
import com.example.newproject.ui.component.contentInsets
import com.example.newproject.ui.component.titlePassed
import com.example.newproject.ui.icon.AppIcons
import com.example.newproject.ui.theme.AccentText
import com.example.newproject.ui.theme.AccentTint
import com.example.newproject.ui.theme.ErrorText
import com.example.newproject.ui.theme.OnSurface
import com.example.newproject.ui.theme.OnSurfaceFaint
import com.example.newproject.ui.theme.OnSurfaceMuted
import com.example.newproject.ui.theme.Panel
import com.example.newproject.ui.titleBodyFor
import com.example.newproject.ui.titleMatchLocation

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
    onStopSearch: () -> Unit,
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
                SegmentedSwitch(
                    labels = listOf("タイトル", "AI"),
                    selectedIndex = mode.ordinal,
                    onSelect = { index ->
                        val next = ExploreMode.entries[index]
                        // AI のモードで打った言葉はまだ照らしていないので、戻ったときに照らす。
                        if (next == ExploreMode.Title && mode != ExploreMode.Title) onSearchTitle(query.text)
                        mode = next
                    },
                    modifier = Modifier.exploreRowPadding().padding(top = 10.dp)
                )
            }
            // モードを替えても入力欄の位置とフォーカスを保つ。範囲のチップは入力欄の下に置く。
            item(key = "query") {
                ExploreField(
                    text = query.text,
                    onTextChange = {
                        query.set(it)
                        // タイトルは打つたびに Vault 全体を照らす。AI のモードでは結果を出さないので照らさない。
                        if (mode == ExploreMode.Title) onSearchTitle(it)
                    },
                    placeholder = if (mode == ExploreMode.Title) "タイトルの一部" else "例: 習慣化について書いたやつ",
                    onDone = { focusManager.clearFocus() },
                    modifier = Modifier.exploreRowPadding().padding(top = 8.dp)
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
                        AppButton(
                            onClick = { onSearch(query.text) },
                            enabled = query.text.isNotBlank() && !isLoading,
                            modifier = Modifier
                                .exploreRowPadding()
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .heightIn(min = 48.dp),
                            colors = accentButtonColors(),
                            shape = RoundedCornerShape(24.dp)
                        ) { Text("ことばでさがす") }
                    }
                    item(key = "result") {
                        SearchResultPanel(
                            state = uiState.searchState,
                            onStop = onStopSearch,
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

/** 言葉を入れる欄。枠線は引かず、面の形だけで見せる。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExploreField(text: String, onTextChange: (String) -> Unit, placeholder: String, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    // ✕ で消しても、欄は描き直すまで消す前の文字を持っている。その間に変換の取り消しなどが届くと、
    // 残っていた文字が打った言葉として戻る。消す前に描いた欄からの編集は受け取らない。
    var clearCount by remember { mutableIntStateOf(0) }
    val drawnClearCount = clearCount
    BasicTextField(
        value = text,
        onValueChange = { if (drawnClearCount == clearCount) onTextChange(it) },
        // 案内の言葉も、この欄の読み上げに入れる。
        modifier = modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.heightIn(min = 48.dp).focusRequester(focusRequester),
        textStyle = LocalTextStyle.current.copy(color = OnSurface, fontSize = 16.sp),
        cursorBrush = SolidColor(AccentText),
        singleLine = true,
        // AI の検索は数十秒かかるので、確定キーでは走らせない。ボタンを押したときだけ。
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        interactionSource = interaction
    ) { field ->
        OutlinedTextFieldDefaults.DecorationBox(
            value = text,
            innerTextField = field,
            enabled = true,
            singleLine = true,
            visualTransformation = VisualTransformation.None,
            interactionSource = interaction,
            placeholder = { Text(placeholder, color = OnSurfaceFaint, fontSize = 16.sp) },
            // 言葉を入れて入力を終えると、カーソルも案内の文字も消える。枠は無いので、虫眼鏡が欄の目印になる。
            leadingIcon = {
                Icon(AppIcons.Search, contentDescription = null, tint = OnSurfaceMuted, modifier = Modifier.size(20.dp))
            },
            // 言葉はタブを離れても残るので、一度に消す口を置く。消したら続けて打てるよう、入力へ戻す。
            trailingIcon = if (text.isEmpty()) null else {
                {
                    ClearQueryButton(
                        onClick = {
                            clearCount++
                            onTextChange("")
                            focusRequester.requestFocus()
                            keyboard?.show()
                        }
                    )
                }
            },
            contentPadding = PaddingValues(end = GROUP_INSET, top = 8.dp, bottom = 8.dp),
            // 面は不透明にする。透かすと、打った文字の読みやすさが下地しだいで変わる。
            container = { Box(modifier = Modifier.background(Panel, RoundedCornerShape(24.dp))) }
        )
    }
}

@Composable
private fun ClearQueryButton(onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    IconButton(
        onClick = onClick,
        interactionSource = source,
        modifier = Modifier.indication(source, FocusCircle).semantics { contentDescription = CLEAR_QUERY_DESCRIPTION }
    ) { Icon(AppIcons.Close, contentDescription = null, tint = OnSurfaceMuted, modifier = Modifier.pressShrink(source).size(18.dp)) }
}

/** 入力欄の ✕ の読み上げ名。 */
internal const val CLEAR_QUERY_DESCRIPTION = "ことばを消す"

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
                AppTextButton(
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
            modifier = Modifier.exploreRowPadding().padding(top = GROUP_GAP)
        )
    }
}

/** 結果の1行。遅延リストの行どうしが1枚のパネルに見えるよう、端の行だけ角を丸める。 */
@Composable
private fun TitleMatchRow(match: TitleMatch, isFirst: Boolean, isLast: Boolean, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .exploreRowPadding()
            .fillMaxWidth()
            .padding(top = if (isFirst) 16.dp else 0.dp),
        color = Panel,
        shape = RoundedCornerShape(
            topStart = if (isFirst) GROUP_CORNER else 0.dp,
            topEnd = if (isFirst) GROUP_CORNER else 0.dp,
            bottomStart = if (isLast) GROUP_CORNER else 0.dp,
            bottomEnd = if (isLast) GROUP_CORNER else 0.dp
        )
    ) {
        Column {
            RelatedNoteItem(
                note = match.note,
                detail = titleMatchLocation(match.folderPath),
                grouped = true,
                onClick = onClick
            )
            if (!isLast) GroupDivider()
        }
    }
}

@Composable
private fun MessagePanel(content: @Composable ColumnScope.() -> Unit) {
    GroupPanel(modifier = Modifier.exploreRowPadding().padding(top = 16.dp)) {
        Column(modifier = Modifier.padding(GroupBodyPadding), content = content)
    }
}

@Composable
private fun LoadingRow(text: String, onStop: (() -> Unit)? = null) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = AccentText)
        Spacer(modifier = Modifier.width(8.dp))
        Text(text, fontSize = 13.sp, color = OnSurfaceMuted, modifier = Modifier.weight(1f))
        if (onStop != null) AppTextButton(onClick = onStop) { Text("止める", color = OnSurface) }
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
    GroupPanel(modifier = modifier, heading = "今日読んだノート") {
        entries.forEachIndexed { index, entry ->
            if (index > 0) GroupDivider()
            val note = RelatedNote(title = entry.title, ref = entry.ref, isWikilinked = false)
            RelatedNoteItem(note = note, grouped = true, onClick = { onNoteClick(note) })
        }
    }
}

@Composable
private fun FolderChip(label: String, selected: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(999.dp)
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            // 選ばれているかを読み上げにも出す。太字と面の色だけだと、見えない利用者にはどの範囲で探すのか分からない。
            .semantics(mergeDescendants = true) { stateDescription = if (selected) "選択中" else "未選択" }
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            // 未選択も不透明にする。透かすと、文字の読みやすさが下地しだいで変わる。
            .pressShrink(source, face = if (selected) AccentTint else Panel, shape = shape)
            .indication(source, FocusRing(shape))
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
    onStop: () -> Unit,
    onNoteClick: (RelatedNote) -> Unit,
    modifier: Modifier = Modifier
) {
    GroupPanel(modifier = modifier) {
        val results = (state as? SearchState.Success)?.results.orEmpty()
        if (results.isEmpty() || (state as? SearchState.Success)?.isAiAssisted == false) {
            // 一覧が続くときは、断り書きと最初の行の間を空けすぎない。
            Column(modifier = Modifier.padding(start = GROUP_INSET, end = GROUP_INSET, top = 14.dp, bottom = if (results.isEmpty()) 14.dp else 2.dp)) {
                when (state) {
                    is SearchState.Idle -> Text(
                        SEARCH_IDLE_TEXT,
                        fontSize = 13.sp,
                        color = OnSurfaceFaint
                    )
                    is SearchState.Loading -> LoadingRow("さがしています…", onStop = onStop)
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
                        }
                        if (results.isEmpty()) {
                            if (!state.isAiAssisted) Spacer(modifier = Modifier.height(6.dp))
                            Text("見つかりませんでした。", fontSize = 13.sp, color = OnSurfaceFaint)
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
        results.forEachIndexed { index, row ->
            if (index > 0) GroupDivider()
            RelatedNoteItem(
                note = row.note,
                detail = titleMatchLocation(row.folderPath),
                grouped = true,
                onClick = { onNoteClick(row.note) }
            )
        }
    }
}
