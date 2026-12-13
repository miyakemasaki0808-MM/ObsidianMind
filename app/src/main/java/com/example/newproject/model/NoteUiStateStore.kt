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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.random.Random

interface SummaryStateWriter {
    val current: SummaryState
    fun update(transform: (SummaryState) -> SummaryState)
}

/**
 * メモの中身とシートの可視を**1つのスライスで持つ**。シートは部分要約と共用の「この部分」の1枚である。
 *
 * 分けると「シートは開いているが中身は Idle」のような中間状態を作れてしまい、
 * ノート切替で片方だけ落とす取りこぼしが起きる。
 */
data class MarginMemoSlice(
    val marginMemoState: MarginMemoState,
    val isMarginMemoSheetVisible: Boolean
)

interface MarginMemoStateWriter {
    val current: MarginMemoSlice
    fun update(transform: (MarginMemoSlice) -> MarginMemoSlice)
}

/**
 * 冊子（Vault単位）。**ノート単位の Writer と分ける**のは寿命が違うから —
 * ノートを開き直しただけで束が消えると、冊子から「これを読む」で渡って戻る道が切れる。
 */
interface BookletStateWriter {
    val current: BookletState
    fun update(transform: (BookletState) -> BookletState)
}

data class SearchSlice(
    val folders: List<NoteFolder>,
    val selectedFolder: NoteFolder?,
    val foldersError: String?,
    val searchState: SearchState,
    val titleSearch: TitleSearchState
)

interface SearchStateWriter {
    val current: SearchSlice
    fun update(transform: (SearchSlice) -> SearchSlice)
}

interface DistillStateWriter {
    val current: DistillState
    fun update(transform: (DistillState) -> DistillState)
}

interface SectionChatStateWriter {
    val current: SectionChatState
    fun update(transform: (SectionChatState) -> SectionChatState)
}

/** 並べ読み（ノート単位）。本文の解析結果は `domain` の型なので Controller が別に持つ。 */
interface SideReadingStateWriter {
    val current: SideReadingState
    fun set(state: SideReadingState)
}

interface ReadingTraceStateWriter {
    val current: ReadingTraceCard?
    fun update(transform: (ReadingTraceCard?) -> ReadingTraceCard?)
}

/** 反証の一文（ノート単位）。null が「出さない」。 */
interface RebuttalStateWriter {
    val current: RebuttalSentence?
    fun update(transform: (RebuttalSentence?) -> RebuttalSentence?)
}

/** 今のノートへのリンク（ノート単位）。 */
interface BacklinksStateWriter {
    val current: BacklinksState
    fun set(state: BacklinksState)
}

/** 知識索引の進み具合（Vault単位）。**ノート単位の Writer と分ける**のは寿命が違うから。 */
interface KnowledgeIndexProgressWriter {
    fun set(progress: KnowledgeIndexProgress)
}

interface ReadingTraceCleanupStateWriter {
    val current: ReadingTraceCleanupState
    fun set(state: ReadingTraceCleanupState)
}

/**
 * 痕跡の退避（Vault単位）。整理と別のWriterにするのは、**同じ画面から使われても
 * 状態は独立している**ため（書き出しの結果表示が孤児の洗い出しで消えては困る）。
 */
interface ReadingTraceBackupStateWriter {
    val current: ReadingTraceBackupState
    fun set(state: ReadingTraceBackupState)
}

/**
 * 索引A（ノート → 分野）の書き手。**Vault単位のスライス**なので、ノート単位の契約には載らない。
 *
 * 合成の規則そのものは `domain` が持つ（`model` は `domain` を import できない）。
 * ここが型として保証するのは**書き込み口が1つであること**である（→ 判断16）。
 */
interface NoteFieldStateWriter {
    val current: Map<DocumentRef, NoteFieldClassification>
    fun update(
        transform: (Map<DocumentRef, NoteFieldClassification>) -> Map<DocumentRef, NoteFieldClassification>
    )
}

/**
 * 結晶の一覧（Vault単位）。書き手は結晶の Controller だけで、Vault 切替でだけ落ちる。
 */
data class CrystalSlice(
    val log: CrystalLogState,
    /** できたばかりの結晶のファイル名（→ [NoteUiState.crystalJustFormed]）。**[log] へ足すのと同じ `update` で足す。** */
    val justFormed: Set<String>
)

interface CrystalStateWriter {
    val current: CrystalSlice
    fun update(transform: (CrystalSlice) -> CrystalSlice)
}

/**
 * 画面全体の [NoteUiState] を所有し、各 Controller には担当スライスだけを書ける
 * Writer を渡す。Controller が担当外フィールドを更新する経路を型で閉じる。
 */
internal class NoteUiStateStore(
    initialState: NoteUiState = NoteUiState(),
    /** この Store が発行するノートの表示の番号の印（→ [NoteLoadId.issuer]）。作り直した Store と重ならない値にする。 */
    private val loadIssuer: Long = Random.nextLong()
) {
    private val mutableState = MutableStateFlow(initialState)
    val uiState: StateFlow<NoteUiState> = mutableState.asStateFlow()
    val value: NoteUiState get() = mutableState.value

    val summaryWriter: SummaryStateWriter = object : SummaryStateWriter {
        override val current: SummaryState get() = mutableState.value.summaryState
        override fun update(transform: (SummaryState) -> SummaryState) {
            mutableState.update { it.copy(summaryState = transform(it.summaryState)) }
        }
    }

    val marginMemoWriter: MarginMemoStateWriter = object : MarginMemoStateWriter {
        override val current: MarginMemoSlice
            get() = mutableState.value.let {
                MarginMemoSlice(it.marginMemoState, it.isMarginMemoSheetVisible)
            }

        override fun update(transform: (MarginMemoSlice) -> MarginMemoSlice) {
            mutableState.update { state ->
                val next = transform(
                    MarginMemoSlice(state.marginMemoState, state.isMarginMemoSheetVisible)
                )
                state.copy(
                    marginMemoState = next.marginMemoState,
                    isMarginMemoSheetVisible = next.isMarginMemoSheetVisible
                )
            }
        }
    }

    val bookletWriter: BookletStateWriter = object : BookletStateWriter {
        override val current: BookletState get() = mutableState.value.bookletState
        override fun update(transform: (BookletState) -> BookletState) {
            mutableState.update { it.copy(bookletState = transform(it.bookletState)) }
        }
    }

    val searchWriter: SearchStateWriter = object : SearchStateWriter {
        override val current: SearchSlice
            get() = mutableState.value.let {
                SearchSlice(it.folders, it.selectedFolder, it.foldersError, it.searchState, it.titleSearch)
            }

        override fun update(transform: (SearchSlice) -> SearchSlice) {
            mutableState.update { state ->
                val next = transform(
                    SearchSlice(
                        state.folders,
                        state.selectedFolder,
                        state.foldersError,
                        state.searchState,
                        state.titleSearch
                    )
                )
                state.copy(
                    folders = next.folders,
                    selectedFolder = next.selectedFolder,
                    foldersError = next.foldersError,
                    searchState = next.searchState,
                    titleSearch = next.titleSearch
                )
            }
        }
    }

    val distillWriter: DistillStateWriter = object : DistillStateWriter {
        override val current: DistillState get() = mutableState.value.distillState
        override fun update(transform: (DistillState) -> DistillState) {
            mutableState.update { it.copy(distillState = transform(it.distillState)) }
        }
    }

    val sectionChatWriter: SectionChatStateWriter = object : SectionChatStateWriter {
        override val current: SectionChatState get() = mutableState.value.sectionChat
        override fun update(transform: (SectionChatState) -> SectionChatState) {
            mutableState.update { it.copy(sectionChat = transform(it.sectionChat)) }
        }
    }

    val sideReadingWriter: SideReadingStateWriter = object : SideReadingStateWriter {
        override val current: SideReadingState get() = mutableState.value.sideReading
        override fun set(state: SideReadingState) {
            mutableState.update { it.copy(sideReading = state) }
        }
    }

    val readingTraceWriter: ReadingTraceStateWriter = object : ReadingTraceStateWriter {
        override val current: ReadingTraceCard? get() = mutableState.value.readingTraceCard
        override fun update(transform: (ReadingTraceCard?) -> ReadingTraceCard?) {
            mutableState.update { it.copy(readingTraceCard = transform(it.readingTraceCard)) }
        }
    }

    val rebuttalWriter: RebuttalStateWriter = object : RebuttalStateWriter {
        override val current: RebuttalSentence? get() = mutableState.value.rebuttalSentence
        override fun update(transform: (RebuttalSentence?) -> RebuttalSentence?) {
            mutableState.update { it.copy(rebuttalSentence = transform(it.rebuttalSentence)) }
        }
    }

    val backlinksWriter: BacklinksStateWriter = object : BacklinksStateWriter {
        override val current: BacklinksState get() = mutableState.value.backlinks
        override fun set(state: BacklinksState) {
            mutableState.update { it.copy(backlinks = state) }
        }
    }

    val knowledgeIndexProgressWriter: KnowledgeIndexProgressWriter = object : KnowledgeIndexProgressWriter {
        override fun set(progress: KnowledgeIndexProgress) {
            mutableState.update { it.copy(knowledgeIndexProgress = progress) }
        }
    }

    val readingTraceCleanupWriter: ReadingTraceCleanupStateWriter =
        object : ReadingTraceCleanupStateWriter {
            override val current: ReadingTraceCleanupState
                get() = mutableState.value.readingTraceCleanupState

            override fun set(state: ReadingTraceCleanupState) {
                mutableState.update { it.copy(readingTraceCleanupState = state) }
            }
        }

    val readingTraceBackupWriter: ReadingTraceBackupStateWriter =
        object : ReadingTraceBackupStateWriter {
            override val current: ReadingTraceBackupState
                get() = mutableState.value.readingTraceBackupState

            override fun set(state: ReadingTraceBackupState) {
                mutableState.update { it.copy(readingTraceBackupState = state) }
            }
        }

    val crystalWriter: CrystalStateWriter = object : CrystalStateWriter {
        override val current: CrystalSlice
            get() = mutableState.value.crystalSlice()

        override fun update(transform: (CrystalSlice) -> CrystalSlice) {
            mutableState.update { state ->
                val next = transform(state.crystalSlice())
                state.copy(crystalLog = next.log, crystalJustFormed = next.justFormed)
            }
        }

        private fun NoteUiState.crystalSlice() = CrystalSlice(crystalLog, crystalJustFormed)
    }

    fun restoreVault(todayHistory: List<HistoryEntry>) {
        mutableState.update { it.copy(vaultSelected = true, todayHistory = todayHistory) }
    }

    fun beginNoteLoad() {
        mutableState.update {
            it.withNoteScopedReset().copy(
                noteState = NoteState.Loading,
                noteLoadId = NoteLoadId(issuer = loadIssuer, count = it.noteLoadId.count + 1)
            )
        }
    }

    /**
     * Vault切替時の一斉初期化。ノート単位の状態に加え、さがすタブのスコープと
     * 当日履歴も破棄する。`noteState` と `wikilinkTitles` は表示の点滅を避けるため残す。
     */
    fun resetVaultScoped() {
        mutableState.update { it.withNoteScopedReset().withVaultScopedReset() }
    }

    /**
     * 索引A（ノート → 分野）の唯一の書き込み口（→ 判断16）。
     *
     * **合成の規則は渡された `transform` が持つ。** `model` は `domain` を import できないので
     * 規則そのものはここに置けないが、**書き込み口を1つにすること**は型で守れる —
     * 呼び出し側がそれぞれ `update` すると、確定を残す規則が経路ごとに散る。
     */
    val noteFieldWriter: NoteFieldStateWriter = object : NoteFieldStateWriter {
        override val current: Map<DocumentRef, NoteFieldClassification>
            get() = mutableState.value.noteFields

        override fun update(
            transform: (Map<DocumentRef, NoteFieldClassification>) -> Map<DocumentRef, NoteFieldClassification>
        ) {
            mutableState.update { it.copy(noteFields = transform(it.noteFields)) }
        }
    }

    fun setNoteState(state: NoteState) {
        mutableState.update { it.copy(noteState = state) }
    }

    /**
     * 紙の地色の段階を決める。**本文を出す前に呼ぶ**（[setNoteState] より先）。
     * 後から呼ぶと、本文が現行のパネル色で1フレーム描かれてから色が変わる。
     */
    fun setNotePaperTone(tone: NotePaperTone) {
        mutableState.update { it.copy(notePaperTone = tone) }
    }

    fun currentNote(): NoteState.Success? = mutableState.value.noteState as? NoteState.Success

    fun setTodayHistory(history: List<HistoryEntry>) {
        mutableState.update { it.copy(todayHistory = history) }
    }

    fun setRelatedNotesState(state: RelatedNotesState) {
        mutableState.update { it.copy(relatedNotesState = state) }
    }

    fun setWikilinkTitles(titles: Set<String>) {
        mutableState.update { it.copy(wikilinkTitles = titles) }
    }

    fun applyReloadedBody(targetUri: String, loaded: NoteState.Success): Boolean {
        while (true) {
            val current = mutableState.value
            val active = current.noteState as? NoteState.Success ?: return false
            if (active.targetUri != targetUri) return false
            if (mutableState.compareAndSet(current, current.withDistillBodyReloaded(loaded))) {
                return true
            }
        }
    }
}

/**
 * ノートを開き直す・Vaultを切り替える際に、ノート単位の状態をまとめて初期化する。
 * [NoteUiStateStore.beginNoteLoad] と [NoteUiStateStore.resetVaultScoped] が共有する
 * 唯一の登録点で、前者では `Loading` への遷移まで1回の更新にまとめる。
 *
 * **ノート単位の状態を [NoteUiState] へ足したら、ここへ必ず登録する。**
 * 対になるジョブ停止側の契約は
 * [com.example.newproject.controller.NoteSessionCoordinator.cancelNoteScopedJobs]。
 */
private fun NoteUiState.withNoteScopedReset(): NoteUiState = copy(
    // 紙の地色は前のノートの放置期間で決まっているので、必ず現行のパネル色へ戻す。
    // 残すと、新しいノートを開いた瞬間だけ旧ノートの色で本文が出る。
    notePaperTone = NotePaperTone.Fresh,
    summaryState = SummaryState.Idle,
    relatedNotesState = RelatedNotesState.Idle,
    marginMemoState = MarginMemoState.Idle,
    // **シートの可視も必ず落とす。** 落とさないと、切替後に
    // 前のノートのメモを載せたシートが開いたまま残る。
    isMarginMemoSheetVisible = false,
    sectionChat = SectionChatState(),
    // 右で眺めていたノート。残すと、次のノートのペインに前のノートの関連が開いたまま出る。
    sideReading = SideReadingState.Idle,
    // ここで必ず消えることが「カードは Rediscover でしか出ない」の担保。
    readingTraceCard = null,
    // 残すと、次のノートの関連タブに前のノートと食い違う文が出る。
    rebuttalSentence = null,
    // 残すと、次のノートのペインに前のノートへのリンクが出る。
    backlinks = BacklinksState.Idle
    // **結晶の一覧と、できたばかりの結晶は落とさない**（Vault単位）。
    // 落とすと、読み終えて次のノートへ移ってから一覧を開いた人には、できた瞬間が出ない。
)

private fun NoteUiState.withVaultScopedReset(): NoteUiState = copy(
    vaultSelected = true,
    folders = emptyList(),
    selectedFolder = null,
    foldersError = null,
    searchState = SearchState.Idle,
    titleSearch = TitleSearchState.Idle,
    todayHistory = emptyList(),
    // 旧Vaultの候補を新Vaultの画面へ残さない。Controller 側ではなく状態変換で落とすのは、
    // 「別Vaultのノートを消しませんか」と尋ねる状態を作らないことを構造的に保証するため。
    readingTraceCleanupState = ReadingTraceCleanupState.Idle,
    // 退避も同じ理由で落とす。旧Vaultの下見を残すと、**確定を押した瞬間に
    // 別Vaultの痕跡へ書き込む**ことになる（Controller側も下見した時点のVaultと
    // 照合して弾くが、「確定できる状態」を画面に残さないことも状態変換で保証する）。
    readingTraceBackupState = ReadingTraceBackupState.Idle,
    // 旧Vaultのノートを指す束を新Vaultの画面へ残さない。「これを読む」で
    // **別Vaultのノートを開く**ことになる（参照は Vault をまたいで有効に見える）。
    bookletState = BookletState.Idle,
    // 旧Vaultのノートを指す分類を新Vaultへ持ち越さない。参照はVaultをまたいで有効に見えるので、
    // 残すと**別Vaultのノートの色が新しい束に出る**。走査すれば作り直せるので捨ててよい。
    noteFields = emptyMap(),
    // 旧Vaultの結晶を新Vaultの✨タブへ出さない。次に必要になったとき読み直す。
    crystalLog = CrystalLogState.NotLoaded,
    // 一覧と一緒に捨てる。残すと、別の Vault の同じ名前のファイルが、できたばかりとして動く。
    crystalJustFormed = emptySet(),
    // 前の Vault の進み具合を残さない。新しい Vault を開いたら作る側が書き直す。
    knowledgeIndexProgress = KnowledgeIndexProgress.Unknown
)
