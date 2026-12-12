package com.example.newproject.model

import com.example.newproject.model.HistoryEntry
import com.example.newproject.model.NoteFolder
import com.example.newproject.model.NotePaperTone
import com.example.newproject.model.state.BacklinksState
import com.example.newproject.model.state.BookletState
import com.example.newproject.model.state.CrystalLogState
import com.example.newproject.model.state.ReadingTraceBackupState
import com.example.newproject.model.state.ReadingTraceCleanupState
import com.example.newproject.model.state.DistillState
import com.example.newproject.model.state.KnowledgeIndexProgress
import com.example.newproject.model.state.NoteState
import com.example.newproject.model.state.MarginMemoState
import com.example.newproject.model.state.ReadingTraceCard
import com.example.newproject.model.state.RebuttalSentence
import com.example.newproject.model.state.RelatedNotesState
import com.example.newproject.model.state.SearchState
import com.example.newproject.model.state.TitleSearchState
import com.example.newproject.model.state.SectionChatState
import com.example.newproject.model.state.SideReadingState
import com.example.newproject.model.state.SummaryState

data class NoteUiState(
    val vaultSelected: Boolean = false,
    val noteState: NoteState = NoteState.Idle,
    // ノートを開くたびに進む表示の番号（[NoteUiStateStore.beginNoteLoad]）。蒸留の差し替えでは進まず、Vault 切替でも戻さない。
    // 画面の一時的な状態（節の開閉）が、今の表示のものかを見分ける。参照で比べると A→B→A で同じ値に戻る。
    val noteLoadId: NoteLoadId = NoteLoadId(issuer = 0L, count = 0L),
    // 本文を載せる紙の地色の段階。Vault全体の最終更新の分布から決まるので、
    // 材料（走査キャッシュ）が冷えていれば Fresh のまま＝見た目は現行と変わらない。
    val notePaperTone: NotePaperTone = NotePaperTone.Fresh,
    val summaryState: SummaryState = SummaryState.Idle,
    val relatedNotesState: RelatedNotesState = RelatedNotesState.Idle,
    val marginMemoState: MarginMemoState = MarginMemoState.Idle,
    /**
     * 「この部分」のシートが出ているか。余白メモと部分要約は同じ面に載るので、シートは1枚だけ
     * （→ features/margin_pane.md §6）。
     */
    val isMarginMemoSheetVisible: Boolean = false,
    val wikilinkTitles: Set<String> = emptySet(),
    val distillState: DistillState = DistillState.Idle,
    // 読書痕跡の整理画面。Vault単位（ノート切替では消えない）。
    val readingTraceCleanupState: ReadingTraceCleanupState = ReadingTraceCleanupState.Idle,
    // 読書痕跡の退避（書き出し／読み戻し）。整理と同じくVault単位。
    val readingTraceBackupState: ReadingTraceBackupState = ReadingTraceBackupState.Idle,
    // 冊子（10枚の束）。**ノート切替では消さない** — 戻れば同じ10枚が残るのが目的なので、
    // Vault単位として扱う（→ features/booklet_mode.md 判断6）。
    val bookletState: BookletState = BookletState.Idle,
    // 索引A（ノート → 分野の分類）。**冊子の紙の地色がこれを引く。**
    // 冊子と同じくVault単位で、ノート切替では消さない（→ features/note_field_color.md 判断10）。
    // **暫定は永続しない**ので、ここは走査のたびに作り直される導出値である（判断14）。
    val noteFields: Map<DocumentRef, NoteFieldClassification> = emptyMap(),
    // この Vault の結晶の一覧。**Vault単位**で、ノートを切り替えても消さない
    // （→ features/reflect_crystal.md §6）。
    val crystalLog: CrystalLogState = CrystalLogState.NotLoaded,
    // できたばかりの結晶のファイル名。このアプリの保存が一覧へ足した結晶だけが入り、一覧ができた瞬間を見せ始めたら消える。
    // 一覧と同じ**Vault単位**（→ features/crystal_gallery.md §6）。
    val crystalJustFormed: Set<String> = emptySet(),
    // 部分要約。ノートを開いている間、最近作った3節分を持つ。**面を閉じても消さない**（→ features/margin_pane.md §5.8）。
    val sectionChat: SectionChatState = SectionChatState(),
    // 並べ読み。ペインの右で眺めている関連ノート。**ノート単位**（→ features/margin_pane.md §5.9）。
    val sideReading: SideReadingState = SideReadingState.Idle,
    // Rediscover で引いた時だけ入る「前回のあなた」カード
    val readingTraceCard: ReadingTraceCard? = null,
    // 反証の一文。関連ノートの結果から選ぶ。**ノート単位**（→ features/rebuttal_sentence.md §6）。
    val rebuttalSentence: RebuttalSentence? = null,
    // 今のノートへのリンク。**ノート単位**（→ features/backlinks.md §6）。
    val backlinks: BacklinksState = BacklinksState.Idle,
    // 知識索引の最初の作成の進み具合。**Vault単位**で、ノートを替えても消さない（→ system/knowledge_index.md §5）。
    val knowledgeIndexProgress: KnowledgeIndexProgress = KnowledgeIndexProgress.Unknown,
    // Explore（さがすタブ）
    val folders: List<NoteFolder> = emptyList(),
    val selectedFolder: NoteFolder? = null,   // null = すべて
    // フォルダ列挙に失敗したときだけ入る。「すべて」は使えるので致命的ではないが、
    // 黙って chips が出ないと「フォルダが無い」のか「取れなかった」のか区別できない。
    // Vault単位の状態なので、リセットは NoteUiStateStore.resetVaultScoped が持つ。
    val foldersError: String? = null,
    val searchState: SearchState = SearchState.Idle,
    val titleSearch: TitleSearchState = TitleSearchState.Idle,
    // 当日分のみの閲覧履歴（`NoteHistoryStore` が日付判定を担当）
    val todayHistory: List<HistoryEntry> = emptyList()
)

/**
 * 蒸留は意味を変えずMarkdown装飾だけを更新するため、ノート全体から得たAI結果は維持する。
 * 一方、生Markdownの節の本文に結び付く部分要約は照合不能になるため破棄する。
 *
 * 再会カード（[NoteUiState.readingTraceCard]）も維持する。同じノートのままで、痕跡は
 * vault相対パスをキーにしているため有効なまま（維持しないと Rediscover→蒸留保存で
 * カードだけが消える）。反証の一文（[NoteUiState.rebuttalSentence]）も他ノートの原文なので維持する。
 * 今のノートへのリンク（[NoteUiState.backlinks]）もほかのノートの本文から引くので維持する。
 */
internal fun NoteUiState.withDistillBodyReloaded(loaded: NoteState.Success): NoteUiState = copy(
    noteState = loaded,
    sectionChat = SectionChatState()
)
