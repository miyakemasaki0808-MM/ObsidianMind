package com.example.newproject.controller

import com.example.newproject.ai.AiClient
import com.example.newproject.data.CrystalMaterialPersistence
import com.example.newproject.data.CrystalPersistence
import com.example.newproject.data.DistillPersistence
import com.example.newproject.data.HistoryStore
import com.example.newproject.model.BookletSeed
import com.example.newproject.model.DocumentRef
import com.example.newproject.model.NoteFile
import com.example.newproject.model.NoteFolder
import com.example.newproject.model.NotePaperTone
import com.example.newproject.data.NoteRepository
import com.example.newproject.data.VaultBrowser
import com.example.newproject.data.HeldMemoStore
import com.example.newproject.data.ReadingTracePersistence
import com.example.newproject.model.MarginMemo
import com.example.newproject.model.ExploreQueryStore
import com.example.newproject.model.MarginMemoDraftStore
import com.example.newproject.model.MemoPassage
import com.example.newproject.model.SectionRef
import com.example.newproject.model.RelatedNote
import com.example.newproject.data.NoteFieldStore
import com.example.newproject.data.KnowledgeIndexStore
import com.example.newproject.model.PublishedNoteScan
import com.example.newproject.domain.hasNoticeWithSummary
import com.example.newproject.domain.summaryOf
import com.example.newproject.domain.NoteLinkIndex
import com.example.newproject.domain.PassageIndex
import com.example.newproject.domain.indexNoteFieldHints
import com.example.newproject.domain.SearchPickerUseCase
import com.example.newproject.domain.SummarizeUseCase
import com.example.newproject.domain.SummaryCache
import com.example.newproject.domain.markdown.MarkdownBlock
import com.example.newproject.domain.markdown.NoteSectionModel
import com.example.newproject.model.NoteUiState
import com.example.newproject.model.NoteUiStateStore
import com.example.newproject.model.state.SideFace
import com.example.newproject.model.state.BookletMode
import com.example.newproject.model.state.DistillRangeEdge
import com.example.newproject.model.state.DistillRangeEdgeMove
import com.example.newproject.model.state.DistillRangePreset
import com.example.newproject.model.state.NoteState
import com.example.newproject.model.state.RelatedNotesState
import com.example.newproject.model.state.SummaryState
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex

/**
 * 機能Controllerを束ね、**Controller間の調停**（ノート切替・Vault切替での
 * 一斉停止と一斉初期化）を担う。画面状態 [NoteUiState] の唯一の持ち主でもある。
 * 束ねる Controller の**件数は書かない**（足すたびに古くなる。系統図は architecture.md が持つ）。
 *
 * **Android の型に触れない。** この調停は最も壊れやすく最も検証が要る部分で、
 * `NoteSessionCoordinatorTest` が素のJVMで組み立てて確かめる。`Uri` や `ContentResolver` は
 * 引数として素通しすることもできない — 型が残るとテストがそれを作れなくなるため、
 * `PackageDependencyTest` が `android.*` の出現を落とす（→ architecture.md 判断5）。
 * Uri を解決する処理（Vault走査キャッシュ・ノート読込・関連ノート）は
 * [com.example.newproject.NoteViewModel] が持ち、本クラスはその結果を受け取って状態へ反映する。
 */
internal class NoteSessionCoordinator(
    private val scope: CoroutineScope,
    persistScope: CoroutineScope,
    repository: NoteRepository,
    vaultBrowser: VaultBrowser,
    aiClient: AiClient,
    summarizeUseCase: SummarizeUseCase,
    searchPickerUseCase: SearchPickerUseCase,
    distillPersistence: DistillPersistence,
    readingTracePersistence: ReadingTracePersistence,
    /** 置いたがまだ痕跡ファイルに無い余白メモの、端末内の控え（→ features/reflect_margin_memo.md 判断12）。 */
    heldMemoStore: HeldMemoStore,
    /**
     * 痕跡サイドカーの read-modify-write を直列化する錠。
     *
     * **同じ錠を read-modify-write する全経路へ配る。** 訪問の追記（[ReadingTraceController]）・
     * 選別結果の書き戻し（[ReunionCardController]）・読み戻しの適用（[ReadingTraceBackupController]）は
     * まったく同じ形で同じファイルを書くので、錠をクラスごとに持つと「錠はあるのに守られていない」状態になる。
     *
     * **[persistScope] と同じくプロセスの寿命で受け取る。** 画面が作り直されても、前の画面の書き出しは走り続ける。
     * 錠を作り直すと、読んだ後に次の画面が足したメモを、前の画面の書き出しが古い中身で上書きする。
     */
    traceWriteMutex: Mutex,
    /**
     * 再会カードの前後の要約の保存（→ features/reunion_card.md 判断6）。
     * **既定値を置かない** — 配線を落とすと、前後の要約が再会のたびに作り直されるだけで何も落ちない。
     */
    reunionPassageCache: SummaryCache,
    /**
     * 結晶の置き場（Vault 内）と材料の控え（端末内）。**既定値を置かない** —
     * 配線を落とすと、結晶が黙って1件もできなくなるだけで何も落ちない。
     */
    crystalPersistence: CrystalPersistence,
    crystalMaterials: CrystalMaterialPersistence,
    /**
     * 余白メモの書きかけの置き場（→ features/margin_pane.md §6.1）。**実体は ViewModel 側の Compose の状態。**
     * 既定値を置かない — 配線を落とすと、書きかけがノートの行き来で黙って消えるだけで何も落ちない。
     */
    marginMemoDrafts: MarginMemoDraftStore,
    /**
     * Explore の打った言葉の置き場（→ features/ai_picker.md §6）。**実体は ViewModel 側の Compose の状態。**
     * 既定値を置かない — 配線を落とすと、タブを離れて戻ったときに言葉だけが黙って消えるだけで何も落ちない。
     */
    exploreQuery: ExploreQueryStore,
    private val history: HistoryStore,
    private val currentVaultKey: () -> String?,
    /** 分野の確定の永続。**注入しなければ保存しない**（テストと、まだ配線していない経路のため）。 */
    private val noteFieldStore: NoteFieldStore? = null,
    /** 知識索引の置き場（→ docs/dev/system/knowledge_index.md）。**テストでは注入しない**（無ければ索引を作らない）。 */
    knowledgeIndexStore: KnowledgeIndexStore? = null,
    /** 走査の入れ物へ走査を頼む口（実装は ViewModel）。結果は [onScanPublished] で届く。 */
    requestNoteScan: suspend () -> Unit = {},
    /** 本文を書き換えた後に走査の一覧を捨てる口（実装は ViewModel の `NoteScanCache.expireAfterBodyWrite`）。 */
    private val expireNoteScan: () -> Unit = {},
    /** 走査の入れ物のリンクの索引（実装は ViewModel の `NoteScanCache.linkIndex`）。バックリンクを解くのに使う。 */
    noteLinkIndex: () -> NoteLinkIndex = { NoteLinkIndex.EMPTY },
    /** モデルDL完了で要約が再開されるとき、同じ入力で関連ノートも呼び戻す（実装は ViewModel）。 */
    onModelReady: (title: String, content: String) -> Unit,
    /** 蒸留保存後の本文読み直し（SAF I/O を伴うため実装は ViewModel）。 */
    reloadBody: suspend (targetUri: String, expectedHash: String?) -> Boolean,
    /**
     * 窓口（ViewModel）が持つノート単位ジョブ＝ノート読込・関連ノートの停止フック。
     * 契約 [cancelNoteScopedJobs] を1箇所に保つために、Controller の外にあるジョブも
     * ここから呼ぶ。ノート単位のジョブを ViewModel に足したらここへ登録する。
     */
    private val cancelHostJobs: () -> Unit = {},
    /**
     * 状態の初期値。本番は既定の [NoteUiState] のまま使う。
     * テストが「切替前にすべてのControllerが非初期値」の状況を作るための差し込み口。
     */
    initialState: NoteUiState = NoteUiState(),
    /**
     * 読書時間の計測に使う時計と、痕跡I/Oのディスパッチャ。
     * [ReadingTraceController] が同じ理由で持っているものをここから差し込めるようにしている
     * （Vault切替でセッションが捨てられること・照合の後着が止まることは、
     * 時間を進められないと検証できない）。
     */
    clock: () -> Long = System::currentTimeMillis,
    /**
     * 結晶の材料を控える線（[NoteReadGate]）が読んだ時間と、並べた相手が見えていた時間（[BesideTally]）を測る、単調に進む時計。
     * テストがテストスケジューラの時刻へ差し替える。
     */
    elapsedMillis: () -> Long = { System.nanoTime() / 1_000_000 },
    ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    /**
     * 表示用Markdownの解析を載せるディスパッチャ。既定は [NoteSectionController] 側の
     * `Dispatchers.Default`。テストがテストスケジューラへ差し替えるための口。
     */
    parseDispatcher: CoroutineDispatcher = Dispatchers.Default
) {

    private val stateStore = NoteUiStateStore(initialState)
    val uiState: StateFlow<NoteUiState> = stateStore.uiState

    /**
     * 表示用Markdownのパース結果。`NoteUiState` ではなく独立した [StateFlow] なのは、
     * `model` パッケージが葉で `domain` を import できないため（→ [NoteSectionController]）。
     */
    val sectionModel: StateFlow<NoteSectionModel?> get() = sections.model

    /** 並べ読みで右に出す本文の解析結果。`NoteUiState` の外にあるのは [sectionModel] と同じ理由。 */
    val sideReadingBlocks: StateFlow<List<MarkdownBlock>?> get() = sideReading.blocks

    /**
     * Vault単位の非同期要求の世代。[onVaultChanged] のたびに進めて、フォルダ一覧・
     * 孤児掃除などの結果が旧Vaultのものでないかを Controller 側が update 直前に照合する。
     *
     * `vaultUri` の比較で代用しないのは、A→B→A と選び直したときに同じ値になるため。
     *
     * ノート単位の世代は各Controllerが `activeRequestId` として自前で持つ（寿命が違う。
     * フォルダ一覧はノート切替では無効化してはいけない）。
     */
    var vaultGeneration = 0L

    /**
     * 知識索引を作る（**Vault 単位**）。ノート単位の契約2箇所には載せず、Vault 切替の後始末（[onVaultChanged]）だけで止める
     * （→ docs/dev/system/architecture.md 判断4 の2行目）。置き場が無ければ作らない。
     */
    private val knowledgeIndex: KnowledgeIndexController? = knowledgeIndexStore?.let { store ->
        KnowledgeIndexController(
            scope = scope,
            store = store,
            vault = vaultBrowser,
            vaultGeneration = { vaultGeneration },
            vaultKey = currentVaultKey,
            requestScan = requestNoteScan,
            progress = stateStore.knowledgeIndexProgressWriter,
            onChanged = { refreshBacklinks() },
            parseDispatcher = parseDispatcher
        )
    }

    /**
     * 今のノートへのリンクを引く（**ノート単位** → docs/dev/features/backlinks.md）。索引を作る側と置き場を共有し、
     * 置き場が無ければ作らない。ノートを開いたときと、索引か走査の公開が替わったときに引き直す（[refreshBacklinks]）。
     */
    private val backlinks: BacklinksController? = knowledgeIndexStore?.let { store ->
        BacklinksController(
            scope = scope,
            store = store,
            state = stateStore.backlinksWriter,
            vaultKey = currentVaultKey,
            latestScan = { knowledgeIndex?.latestScan },
            linkIndex = noteLinkIndex,
            traces = readingTracePersistence,
            resolveDispatcher = parseDispatcher,
            ioDispatcher = ioDispatcher
        )
    }

    /** 冊子の「これを読む」で始めた読込（→ [cancelBookletRead]）。 */
    private var bookletReadJob: Job? = null
        private set

    /**
     * 自動で走る生成の門番（→ background_ai_ux.md §7）。**Controller より先に宣言する** —
     * 自動起動の Controller へ [NoteDwellGate.await] を配るため。
     *
     * **自動起動の機能にだけ配る。** 押して使う機能（部分要約・余白メモ・蒸留）に配ると、
     * 押した直後の生成が理由もなく数秒待たされる。
     */
    private val dwell = NoteDwellGate(scope)

    /**
     * 結晶の材料を控える線（→ features/reflect_crystal.md 判断4）。**結晶にだけ配る。**
     * 門番と同じ入口で数え始め・止め・離れるが、冊子や背面から戻ると続きから足す（門番は数え直す）。
     */
    private val read = NoteReadGate(scope, elapsedMillis)

    // 機能ごとのController。各Controllerには担当領域だけを書けるWriterを渡す。
    // sections だけは NoteUiState の外に状態を持つ（理由は sectionModel のKDoc）。
    private val sections = NoteSectionController(scope, parseDispatcher)
    // 並べ読みの本文も最大1MBなので、**解析と同じ口**で Main の外へ。テストがテストスケジューラへ差し替えられる。
    private val sideReading = SideReadingController(scope, stateStore.sideReadingWriter, parseDispatcher)
    // 抜粋の組み立ては節の本文に比例するので Main の外へ。**解析と同じ口を使う** — テストがテストスケジューラへ
    // 差し替えられないと、生成の始まりを待てない。
    private val sectionChat = SectionChatController(
        scope = scope,
        aiClient = aiClient,
        state = stateStore.sectionChatWriter,
        excerptDispatcher = parseDispatcher
    )
    private val summary = SummaryController(
        scope = scope,
        summarizeUseCase = summarizeUseCase,
        aiClient = aiClient,
        state = stateStore.summaryWriter,
        onModelReady = onModelReady,
        awaitDwell = dwell::await
    )
    private val noteField = NoteFieldController(
        scope = scope,
        aiClient = aiClient,
        awaitDwell = dwell::await,
        state = stateStore.noteFieldWriter,
        // 抜粋の組み立ては本文サイズに比例するので Main の外へ。**解析と同じ口を使う** —
        // テストがテストスケジューラへ差し替えられないと、判定の完了を待てない。
        excerptDispatcher = parseDispatcher,
        store = noteFieldStore,
        vaultKey = currentVaultKey
    )

    /**
     * 反証の一文。関連ノートの結果が届いたときに [completeRelatedNotes] から始まる。
     * 候補の列挙は本文に比例するので、**解析と同じ口**に載せる（テストがテストスケジューラへ差し替えるため）。
     */
    private val rebuttal = RebuttalController(
        scope = scope,
        aiClient = aiClient,
        awaitDwell = dwell::await,
        state = stateStore.rebuttalWriter,
        excerptDispatcher = parseDispatcher
    )

    private val search = SearchController(
        scope = scope,
        vault = vaultBrowser,
        searchPickerUseCase = searchPickerUseCase,
        state = stateStore.searchWriter,
        query = exploreQuery,
        vaultGeneration = { vaultGeneration }
    )
    private val distill = DistillController(
        scope = scope,
        aiClient = aiClient,
        state = stateStore.distillWriter,
        currentNote = stateStore::currentNote,
        persistence = distillPersistence,
        reloadBody = reloadBody,
        onBodyWritten = ::onDistillBodyWritten,
        ioDispatcher = ioDispatcher
    )
    private val readingTrace = ReadingTraceController(
        persistScope = persistScope,
        persistence = readingTracePersistence,
        heldStore = heldMemoStore,
        currentVaultKey = currentVaultKey,
        clock = clock,
        elapsedMillis = elapsedMillis,
        ioDispatcher = ioDispatcher,
        writeMutex = traceWriteMutex
    )

    private val reunionCard = ReunionCardController(
        scope = scope,
        aiClient = aiClient,
        awaitDwell = dwell::await,
        state = stateStore.readingTraceWriter,
        persistence = readingTracePersistence,
        currentVaultKey = currentVaultKey,
        // **表示と同じ解析結果を待つ。** 番号が到達率と同じ並びになり、解析も1回で済む。
        // ノート切替で解析は捨てられ、照合のJobも止まるので、旧ノートの結果を掴まない。
        awaitSectionModel = { sections.model.filterNotNull().first() },
        passageCache = reunionPassageCache,
        awaitVisitSaves = readingTrace::awaitVisitSaves,
        ioDispatcher = ioDispatcher,
        // 候補の列挙も**解析と同じ口**に載せる。テストがテストスケジューラへ差し替えられないと、
        // 生のカードが出たところで止めて門番の手前を観測できない。
        scanDispatcher = parseDispatcher,
        writeMutex = traceWriteMutex
    )

    /**
     * 結晶。**[reunionCard] より後に宣言する** — 再会カードの照合が終わるのを待ってから錠を取るため。
     *
     * 生成のジョブはノート単位、一覧は Vault 単位（→ features/reflect_crystal.md 判断8）。
     */
    private val crystal = CrystalController(
        scope = scope,
        aiClient = aiClient,
        awaitRead = read::await,
        awaitSummary = ::awaitSummaryText,
        awaitReunionSettled = reunionCard::awaitSettled,
        state = stateStore.crystalWriter,
        store = crystalPersistence,
        materials = crystalMaterials,
        currentVaultKey = currentVaultKey,
        vaultGeneration = { vaultGeneration },
        clock = clock,
        ioDispatcher = ioDispatcher
    )

    /**
     * 余白メモ。**[readingTrace] より後に宣言する** — 保存の合流先が痕跡側なので、
     * 初期化順を逆にすると参照が未初期化になる。
     */
    private val marginMemo = MarginMemoController(
        scope = scope,
        state = stateStore.marginMemoWriter,
        drafts = marginMemoDrafts,
        // **ノートの識別は本文の URI。** 相対パスは表示の後に埋まることがあり、その間の入力を取りこぼす。
        currentNoteKey = { stateStore.currentNote()?.targetUri },
        loadMemos = { path, confirmAbsence -> readingTrace.loadMemos(path, confirmAbsence) },
        appendMemo = { path, memo -> readingTrace.appendMemo(path, memo) },
        deleteMemo = { path, memo -> readingTrace.deleteMemo(path, memo) },
        clock = clock,
        // **受理で今の書きかけを空にできたときだけ**、並べ読みの右を資料へ戻す（→ features/margin_quote.md §5.6）。
        onDraftConsumed = { sideReading.draftConsumed() }
    )

    /**
     * 読書痕跡の整理。**Vault単位**なのでノート単位の契約へは登録しない
     * （ノートを開き直しただけで洗い出しが消えるのは誤り）。
     */
    private val readingTraceCleanup = ReadingTraceCleanupController(
        scope = scope,
        vault = vaultBrowser,
        persistence = readingTracePersistence,
        deleteTrace = ::deleteTrace,
        state = stateStore.readingTraceCleanupWriter,
        currentVaultKey = currentVaultKey,
        vaultGeneration = { vaultGeneration },
        ioDispatcher = ioDispatcher
    )

    /**
     * 読書痕跡の退避。**整理と同じくVault単位**なのでノート単位の契約へは登録しない。
     * 別のControllerにしているのは、片方の状態がもう片方の操作で消えないようにするため。
     */
    private val readingTraceBackup = ReadingTraceBackupController(
        scope = scope,
        persistence = readingTracePersistence,
        state = stateStore.readingTraceBackupWriter,
        currentVaultKey = currentVaultKey,
        vaultGeneration = { vaultGeneration },
        clock = clock,
        writeMutex = traceWriteMutex
    )

    /**
     * 冊子。**Vault単位**なのでノート単位の契約へは登録しない
     * （ノートを開き直しただけで束が消えると、戻る道が切れる → features/booklet_mode.md 判断6）。
     */
    private val booklet = BookletController(
        scope = scope,
        vault = vaultBrowser,
        state = stateStore.bookletWriter,
        vaultGeneration = { vaultGeneration }
    )

    // ── 冊子 ───────────────────────────────────────────────────────────────

    /**
     * 冊子をひらく。**種と済んだAI推薦をここで確定させる。**
     *
     * 種は「冊子へ入る直前に開いていたノート」で、`relatedNotesState` はそのノートの結果である。
     * **どちらも読むのはこの一瞬だけ** — Controllerへ観測させると、ノート単位で消える値を
     * Vault単位の束が握り続けることになり、「これを読む」で渡った瞬間に編む束が消える
     * （→ features/booklet_mode.md 判断12）。
     *
     * 束の中身の並べ方そのものは葉の純関数（`buildWeaveState`）が持つので、
     * ここは**どの時点の値を渡すか**だけを決める。
     */
    fun openBooklet(loadNotes: suspend () -> List<NoteFile>) {
        val note = stateStore.currentNote()
        val seed = note?.let { BookletSeed(ref = DocumentRef(it.targetUri), title = it.title) }
        booklet.open(seed, stateStore.uiState.value.relatedNotesState, loadNotes)
    }

    /**
     * Vault走査の結果から、分野のヒントを索引Aへ一括で載せる（→ features/note_field_color.md 判断14）。
     *
     * **判定ではない。** ヒントは辞書照合の純関数なのでI/OもAIも要らず、
     * **走査のついでに全ノート分を作れる**。これをやらないと「開いた本数ぶんしか色が付かない」まま、
     * 起点の不満（冊子が真っ白）が最後まで解けない。
     *
     * **走査のたびに呼ばれてよい。** 確定を暫定で上書きしない規則は
     * [indexNoteFieldHints] が持つ（→ 判断16）。
     */
    fun indexNoteFields(notes: List<NoteFile>) {
        // **補完材料は Controller が持つ写しである**（→ 判断18）。永続をそのまま渡すと、
        // 開いて失効を確認した確定まで走査が戻す。
        stateStore.noteFieldWriter.update {
            indexNoteFieldHints(it, notes, noteField.restorableFields())
        }
    }

    /** 「もう10枚引く」。**引く束だけを作り直す**（種と編む束は動かさない）。 */
    fun drawBookletAgain(loadNotes: suspend () -> List<NoteFile>) = booklet.drawAgain(loadNotes)

    /** 引く⇄編むの切り替え。 */
    fun setBookletMode(mode: BookletMode) = booklet.setMode(mode)

    /**
     * 冊子の「これを読む」を始める。**開始と追跡を1手で行う。**
     *
     * 2手に分けて呼び出し側へ公開すると、**追跡の1行を落としても本番だけが壊れる** —
     * テストは自前のJobを渡せてしまうので、落としたことに気づけない。
     * `onNoteChanged()` を含めてここに閉じるのは、同じ理由で
     * [onNoteChanged] と [cancelNoteScopedJobs] を1手にした判断と同じ形。
     *
     * 追跡はノート単位の契約には載せない — ノート切替で止めるものではなく、
     * **冊子へ戻ったときだけ**取り消すため（→ [cancelBookletRead]）。
     */
    fun openBookletRead(load: suspend () -> Unit): Job {
        onNoteChanged()
        val job = scope.launch { load() }
        bookletReadJob = job
        return job
    }

    /**
     * 冊子から始めた読込を取り消す。**冊子へ戻ってきた時点で呼ぶ。**
     *
     * 取り消さないと、利用者が読込中にバックで冊子へ戻った後に読込が完走し、
     * **冊子が前面のまま**痕跡セッション・履歴・要約・関連ノートが始まる。
     * 「これを読む」で通常表示へ渡ってから記録が始まる、という画面の境界が崩れる
     * （→ features/booklet_mode.md 判断3・判断8）。
     *
     * 走行中だった場合だけ `Idle` へ戻すのは、待ち表示を残さないため。
     */
    fun cancelBookletRead() {
        val job = bookletReadJob ?: return
        bookletReadJob = null
        if (!job.isActive) return
        job.cancel()
        stateStore.setNoteState(NoteState.Idle)
    }

    fun onBookletPageSettled(page: Int) = booklet.onPageSettled(page)

    fun assessReadingTraceOrphans() = readingTraceCleanup.assess()

    fun deleteReadingTrace(key: String) = readingTraceCleanup.delete(key)

    /** 整理で痕跡を消す。**今のノートの痕跡なら、画面に出ている前のメモ・前回の読書・再会カードも下げる。** */
    private suspend fun deleteTrace(
        key: String,
        vaultKey: String,
        path: String,
        isStillOrphan: suspend () -> Boolean
    ): Boolean {
        val deleted = readingTrace.deleteTrace(key, vaultKey, path, isStillOrphan)
        if (deleted && vaultKey == currentVaultKey() && path == readingTrace.currentPath()) {
            reunionCard.discardCard()
            marginMemo.open(path)
        }
        return deleted
    }

    // ── 読書痕跡の退避（実装は ReadingTraceBackupController・Vault単位）──────

    fun exportReadingTraces(write: suspend (ByteArray) -> Unit) = readingTraceBackup.export(write)
    fun prepareReadingTraceImport(read: suspend () -> ByteArray) =
        readingTraceBackup.prepareImport(read)
    fun applyReadingTraceImport() = readingTraceBackup.applyImport()
    fun cancelReadingTraceBackup() = readingTraceBackup.cancel()
    fun dismissReadingTraceBackup() = readingTraceBackup.dismiss()

    // ── 契約: ノート単位の実行中ジョブの停止 ──────────────────────────────────
    // 対になる状態リセット側の契約は [NoteUiStateStore] 内の withNoteScopedReset。

    /**
     * ノート単位の実行中AIジョブをまとめて止める（状態リセットと対で呼ぶ）。
     * 旧ノートの生成が残っていると、結果の上書きだけでなく generate() の
     * 直列化ロックを握り続けて新ノートの要約開始も遅らせてしまう。
     */
    fun cancelNoteScopedJobs() {
        // ここは「ノートを離れる」唯一の合流点なので、離脱フックを別に設けず
        // 読書痕跡の確定もここで行う。
        // flush は自前のスナップショットで書くため、以降のキャンセルに影響されない。
        readingTrace.flush()
        // 門を待っている生成は、下の各 Job の停止と同じ手で取り消す。
        // **次のノートは最初から数える**（通った門を持ち越さない）。
        dwell.stop()
        read.stop()
        reunionCard.cancelForNoteChange()
        cancelHostJobs()
        sections.cancelAndClear()
        summary.cancelAndClear()
        // **索引Aには触らない。** ジョブだけ止める — 索引AはVault単位なので、
        // ノートを開き直しただけで冊子の色が消えるのは誤りである。
        noteField.cancelAndClear()
        // **生成だけを止める。** 保存に入った結晶と一覧（Vault単位）には触らない。
        crystal.cancelAndClear()
        marginMemo.cancelAndClear()
        sectionChat.cancelAndClear()
        rebuttal.cancelAndClear()
        // 右で眺めていたノートの読み込みも止める。状態は withNoteScopedReset() が落とす。
        sideReading.cancelAndClear()
        backlinks?.cancelAndClear()
        distill.cancelForNoteChange()
    }

    // ── Vaultのライフサイクル ────────────────────────────────────────────────

    /** 起動時に保存済みVaultを復元したときに呼ぶ。 */
    fun onVaultRestored() {
        stateStore.restoreVault(history.load())
        // **起動復元からも読む。** 読まないと、保存が効くのは「Vaultを選び直した」経路だけになる
        // （→ features/note_field_color.md 判断17）。入口は [onVaultChanged] とここの2つある（→ lessons.md L14）。
        loadPersistedNoteFields()
        // 知識索引も入口は2つ（ここと [onVaultChanged]）。後始末がすべて終わってから頼む。
        knowledgeIndex?.onVaultOpened()
    }

    /**
     * 永続の確定を読み、索引Aの補完材料と索引Bの両方へ渡す（→ 判断10・判断17）。
     *
     * **走査とは別経路である。** 走査へ相乗りさせると、冊子を開く経路に保存ストアI/Oが増える
     * （`openBooklet` が `collectAllNotesCached` を呼ぶため）。
     *
     * **同期で読む。** 後から届く経路が無いので、Vault世代の照合は要らない —
     * 非同期にしたときに初めて必要になる。
     */
    private fun loadPersistedNoteFields() {
        val restored = currentVaultKey()
            ?.let { key -> noteFieldStore?.load(key) }
            .orEmpty()
        // **索引Bと索引Aの補完材料を、まとめて Controller へ渡す。**
        // 索引Bを作り直さないと、索引Bを永続しないという判断が成立しない（→ 判断10）。
        noteField.restorePersisted(restored)
    }

    /**
     * Vault切替の一斉初期化。ノート単位の状態に加え、さがすタブのスコープと
     * 当日履歴も破棄する（`selectedFolder` は旧Vaultの documentId を保持しているため必須）。
     *
     * URIの保存は呼び出し側（ViewModel）の責務なので、[applyLocation] で受け取って
     * **世代を進めた直後**に反映させる。順序が要点で、新しいVaultを指す前に
     * 記録中のセッションを捨て、世代を進めてからでないと旧要求が素通りする。
     */
    fun onVaultChanged(applyLocation: () -> Unit = {}) {
        // 保存先は書き込み時点のVaultから解決されるため、切替前に記録中の
        // セッションを捨てる。捨てないと旧ノートの痕跡が新Vaultへ書き込まれる。
        readingTrace.discard()
        // 走行中のVault単位要求を無効化する。cancel より先に進めておかないと、
        // すでに結果を持ち帰っている要求が旧世代のまま素通りする。
        vaultGeneration++
        applyLocation()
        search.onVaultChanged()
        knowledgeIndex?.onVaultChanged()
        readingTraceCleanup.onVaultChanged()
        readingTraceBackup.onVaultChanged()
        booklet.onVaultChanged()
        // 索引Bと連続失敗の記録を捨てる。**別Vaultの結果と失敗回数を持ち越さない。**
        noteField.clearVaultScoped()
        // 読み込みと生成を止める。保存は止めないが、世代の照合で新しいVaultの一覧へは足さない。
        crystal.clearVaultScoped()
        // 余白メモの書きかけは Vault 単位。**ノート切替では預かり、ここでだけ捨てる。**
        marginMemo.clearVaultScoped()
        // **走査より先に読む。** 走査のときには揃っている状態にしておく（→ 判断17）。
        loadPersistedNoteFields()
        cancelNoteScopedJobs()
        // 旧VaultのURIは新Vaultでは開けないため、閲覧履歴も破棄する
        history.clear()
        stateStore.resetVaultScoped()
        distill.checkRecovery()
        // **後始末がすべて終わってから**新しい Vault の索引を作り始める（→ knowledge_index.md §3）。
        knowledgeIndex?.onVaultOpened()
    }

    /** 走査の入れ物が公開した（→ docs/dev/system/knowledge_index.md §3）。知識索引へ渡す。バックリンクは索引からの知らせで引き直す。 */
    fun onScanPublished(scan: PublishedNoteScan) {
        knowledgeIndex?.onScanPublished(scan)
    }

    /** 本文を出しているノートへのリンクを引き直す。本文が出る前は何もしない（出たときに [setNoteState] が引く）。 */
    private fun refreshBacklinks() {
        val note = stateStore.currentNote() ?: return
        backlinks?.refresh(DocumentRef(note.targetUri))
    }

    /**
     * 蒸留が本文を書き終えた（保存・保存前の本文への復元、書き込みを始めた後の失敗を含む）。**I/O のスレッドから来る。**
     * 知識索引の控えはここで同期で永続する — 画面のスコープが破棄されていても残る。走査の一覧を捨てて走査を頼むのは
     * Main へ移してから行う（→ docs/dev/system/knowledge_index.md §3 の手順4）。画面用の読み直しの成否やノート切替に関わらず届く。
     */
    private fun onDistillBodyWritten(targetUri: String) {
        knowledgeIndex?.markRewrittenNow(DocumentRef(targetUri))
        scope.launch {
            expireNoteScan()
            knowledgeIndex?.onNoteBodyWritten()
        }
    }

    // ── ノートのライフサイクル ──────────────────────────────────────────────

    /**
     * ノートを離れて次のノートの読込を始める。**ジョブ停止と状態リセットは必ずここで対になる。**
     *
     * 呼び出し側で2手に分けると、片方だけを消しても動いてしまい
     * 「旧ノートのAI結果が新しいノートの画面へ後着する」型のバグになる。
     */
    fun onNoteChanged() {
        cancelNoteScopedJobs()
        stateStore.beginNoteLoad()
    }

    /**
     * ノート本文の状態を反映し、表示用Markdownの解析を始める。
     *
     * **本文が変わる経路は2つしかない**（ここと [applyReloadedBody]）。解析の開始を
     * 呼び出し側へ配らずこの2つへ集約するのは、片方を足し忘れると
     * 「本文は新しいのにブロックが旧いまま」になるため。Success 以外では
     * ブロックを持たないので破棄する（プレースホルダ本文はここでは解析しない）。
     *
     * **自動生成の待ち時間もここから数える。** 本文が出た時点が「開いた」であって、
     * 読込を始めた時点ではない。[applyReloadedBody] では数え直さない（同じノートに居続けている）。
     *
     * **余白メモもここで1回だけ読む**（→ features/margin_pane.md §6.3）。見出しの印はペインを出さなくても要るので、
     * 面を出したときまで待たない。本文は待たせない。パスがまだ無ければ、確定したときに読む。
     */
    fun setNoteState(state: NoteState) {
        stateStore.setNoteState(state)
        if (state is NoteState.Success) {
            sections.parse(state.content)
            dwell.start()
            read.start()
            marginMemo.ensureLoaded(readingTrace.currentPath())
            refreshBacklinks()
        } else {
            sections.cancelAndClear()
        }
    }

    /**
     * 紙の地色の段階を決める。**[setNoteState] より先に呼ぶ**（理由は Store 側のKDoc）。
     * 段階の算出そのものはVault走査の結果が要るので、材料を持つ呼び出し側が行う。
     */
    fun setNotePaperTone(tone: NotePaperTone) {
        stateStore.setNotePaperTone(tone)
    }

    fun currentNote(): NoteState.Success? = stateStore.currentNote()

    /** ノートを開けた時点で当日履歴に積む。 */
    fun recordHistory(title: String, ref: DocumentRef) {
        stateStore.setTodayHistory(history.record(title, ref))
    }

    /**
     * 蒸留保存後の本文差し替え。対象ノートが変わっていたら何もせず false を返す。
     * 生Markdown文脈に依存するチャットだけを破棄し、ノート全体のAI結果は維持する。
     */
    fun applyReloadedBody(targetUri: String, loaded: NoteState.Success): Boolean {
        val latest = currentNote() ?: return false
        if (latest.targetUri != targetUri) return false
        // raw Markdownを保持しているジョブを先に止め、旧文脈の結果が後着しないようにする。
        // **余白メモは止めない。** 保存先は痕跡で本文は触らないので、差し替えで消すと見出しの印まで消える。
        sectionChat.cancelAndClear()
        val applied = stateStore.applyReloadedBody(targetUri, loaded)
        // 本文が変わったので解析し直す。ここを落とすと太字化した本文に対して
        // 旧いブロックが描かれ続ける（[setNoteState] と対になる2つ目の経路）。
        if (applied) sections.parse(loaded.content)
        return applied
    }

    // ── 要約・関連ノート ────────────────────────────────────────────────────

    fun fetchSummary(title: String, content: String) = summary.fetch(title, content)

    /**
     * 分野を判定する（→ features/note_field_color.md 判断6）。
     *
     * **要約と並べて呼ぶ。** どちらもノートを表示した契機で走り、Nano の Mutex で直列化される。
     * 分野判定は**失敗しても何も見せない**ので、要約の後ろへ回してよい。
     */
    fun classifyNoteField(ref: DocumentRef, content: String, vaultRelativePath: String) =
        noteField.classify(ref, content, vaultRelativePath)

    /**
     * 結晶を試す（→ features/reflect_crystal.md）。**相対パスが確定してから呼ぶ** —
     * 根拠をパスで持つので、確定しないノートは控えない。
     *
     * 一覧の読み込みもここから始める（AIを呼ばないので門番を待たない）。
     */
    fun crystallize(vaultRelativePath: String, title: String) {
        crystal.ensureLogLoaded()
        crystal.onNoteShown(vaultRelativePath, title)
    }

    /** 結晶の一覧を開いたときに呼ぶ。読込済みなら何もしない。 */
    fun loadCrystals() = crystal.ensureLogLoaded()

    /** 一覧が、できたばかりの結晶 [fileName] を見せ始めたときに1回呼ぶ。 */
    fun markCrystalFormationShown(fileName: String) = crystal.markFormationShown(fileName)

    /**
     * このノートの要約の終わりを待つ。**要約の生成・保存・表示は変えない**（結果を読むだけ）。
     * `beginNoteLoad()` が要約を `Idle` へ戻すので、前のノートの要約を掴まない。
     */
    private suspend fun awaitSummaryText(): String? {
        val settled = stateStore.uiState
            .map { it.summaryState }
            .first { it is SummaryState.Success || it is SummaryState.Error || it is SummaryState.AiUnavailable }
        return (settled as? SummaryState.Success)?.summary
    }

    /**
     * 自動で走る生成の門番を待つ。**関連ノートのAI推薦のため**（ジョブが ViewModel 側にある）。
     * Controller の中の自動生成には、組み立て時に同じ門番を配ってある。
     */
    suspend fun awaitNoteDwell() = dwell.await()

    fun setRelatedNotesState(state: RelatedNotesState) {
        stateStore.setRelatedNotesState(state)
    }

    /**
     * 関連ノートの結果を出し、**同じ1手で**反証の一文の選定を始める（→ features/rebuttal_sentence.md §7）。
     *
     * 呼び出し側へ2手を配らないのは、結果だけ出して選定を始め忘れる経路を作らないため。
     * 結果を書くのは窓口（ViewModel）の関連ノートのジョブで、ノート切替ではそのジョブごと止まる。
     *
     * @param readContent 関連ノートの本文の先頭を読む口。SAF を伴うので窓口が渡す。
     */
    fun completeRelatedNotes(
        currentTitle: String,
        currentContent: String,
        relatedNotes: List<RelatedNote>,
        aiNotes: List<RelatedNote>,
        readContent: suspend (DocumentRef) -> String
    ) {
        stateStore.setRelatedNotesState(RelatedNotesState.Success(relatedNotes = relatedNotes, aiNotes = aiNotes))
        rebuttal.select(currentTitle, currentContent, relatedNotes, aiNotes, readContent)
    }

    fun setWikilinkTitles(titles: Set<String>) {
        stateStore.setWikilinkTitles(titles)
    }

    // ── 読書痕跡（実装は ReadingTraceController と ReunionCardController）──────

    /**
     * [continuing] は、戻る操作で戻ったか（→ ReadingTraceController.onNoteOpened）。
     *
     * @return 読書セッションの識別子（[bindReadingTracePath] に渡す）。
     */
    fun startReadingTrace(title: String, vaultRelativePath: String?, documentId: String?, continuing: Boolean = false): Long =
        readingTrace.onNoteOpened(
            vaultRelativePath = vaultRelativePath,
            noteTitle = title,
            documentId = documentId,
            continuing = continuing
        )

    /** 今の読書を、戻る操作で戻ったら続ける1件にする（→ ReadingTraceController.keepForReturn）。 */
    fun keepReadingForReturn() = readingTrace.keepForReturn()

    fun bindReadingTracePath(sessionId: Long, path: String) {
        readingTrace.bindPath(sessionId, path)
        // **今のノートのパスとして埋まったときだけ**渡す。前のノートの確定が遅れて届いても、
        // `currentPath()` は今のセッションしか見ないので、別のノートのメモを読まない。
        readingTrace.currentPath()?.let { marginMemo.onPathBound(it) }
    }

    /**
     * 右に資料として見えている並べ読みのノート（→ features/desk_memory.md §5）。見えていないなら両方 null。
     * 時間を足すのは今のノートの読書の区間なので、ノートを替えれば一緒に捨てられる。
     */
    fun reportBesideShown(vaultRelativePath: String?, title: String?) =
        readingTrace.onBesideShown(vaultRelativePath, title)

    fun revealReadingTrace(vaultRelativePath: String, content: String) =
        reunionCard.revealTrace(vaultRelativePath, content)
    fun reportReadingProgress(
        blockIndex: Int,
        blockFraction: Float,
        totalBlocks: Int,
        sectionTitle: String?
    ) = readingTrace.onReadingProgress(blockIndex, blockFraction, totalBlocks, sectionTitle)
    /**
     * 冊子が前面に来た・アプリが背面へ回った。**読書時間と、自動生成の待ち時間と、結晶の材料の線をすべて止める。**
     * どれかにだけ伝えると、冊子をめくっている間に開いたノートの生成が始まる。全節の要約は背面でだけ止まる。
     */
    fun pauseReadingTrace(reason: ReadingPauseReason) {
        readingTrace.pause(reason)
        dwell.pause(reason)
        read.pause(reason)
        sectionChat.pause(reason)
    }

    fun resumeReadingTrace(reason: ReadingPauseReason) {
        readingTrace.resume(reason)
        dwell.resume(reason)
        read.resume(reason)
        sectionChat.resume(reason)
    }

    fun dismissReadingTraceCard() = reunionCard.dismissCard()

    // ── さがすタブ（実装は SearchController）────────────────────────────────

    fun openExplore(collectNotes: suspend () -> List<NoteFile>) = search.onOpened(collectNotes)
    fun selectSearchFolder(folder: NoteFolder?) = search.selectFolder(folder)
    fun searchTitle(query: String) = search.searchTitle(query)
    fun searchByKeyword(query: String, collectNotes: suspend () -> List<NoteFile>) =
        search.searchByKeyword(query, collectNotes)
    fun searchWholeVault(query: String, collectNotes: suspend () -> List<NoteFile>) =
        search.searchWholeVault(query, collectNotes)
    fun stopSearch() = search.stopSearch()

    // ── 余白メモ（実装は MarginMemoController）───────────────────────────────

    /**
     * シートを開く。メモはノートの表示の後に読んであるので、**ここでは読み直さない** — 読み直すと世代が進み、
     * 走行中の保存の結果が照合で捨てられる。読めなかったときだけ読み直す。
     * ペインの書きかけをシートへ移すときにも同じ口を使う。
     *
     * **シートを開いたら並べ読みを終える**（→ features/desk_foundation.md 判断2）。シートは狭い窓と全画面での補助の面で、
     * 余白を出すことは余白へ戻ることと同じ。画面の側でシートの可視を見て終えると、全画面の間に開いて閉じたシートを
     * 通常の画面が組まれていないために見落とすので、どの画面から開いても通るここで終える。
     */
    fun openMarginMemoSheet() {
        sideReading.close()
        marginMemo.setSheetVisible(true)
        marginMemo.ensureLoaded(readingTrace.currentPath())
    }

    fun dismissMarginMemoSheet() {
        marginMemo.setSheetVisible(false)
    }

    /**
     * 余白ペインを出したときに呼ぶ。**読み込み済みなら何もしない。**
     * 読めなかったときだけ、ペインを出し直したときに読み直す。
     */
    fun loadMarginMemoForPane() {
        marginMemo.ensureLoaded(readingTrace.currentPath())
    }

    /** 書きかけを変える。[bodySection] は今の本文の節で、書き始めた瞬間だけ書き込み先になる。 */
    fun editMarginMemo(text: String, bodySection: SectionRef?, seenAtStart: MemoPassage.Seen? = null) =
        marginMemo.edit(text, bodySection, seenAtStart)

    /** 選択メニューの「引用して書く」（→ features/margin_quote.md §5.2）。引用元は [passages] で決める。 */
    fun quoteMarginMemo(selected: String, sourceBlock: Int?, hintBlock: Int?, bodySection: SectionRef?, passages: PassageIndex) =
        marginMemo.quote(selected, sourceBlock, hintBlock, bodySection, passages)

    /** 付ける場で候補から引用元を選んだ（→ features/margin_quote.md 判断13）。 */
    fun chooseMarginMemoQuoteSource(quote: MemoPassage.Quoted, block: Int, passages: PassageIndex) =
        marginMemo.chooseQuoteSource(quote, block, passages)

    fun dismissMarginMemoQuoteChoice() = marginMemo.dismissQuoteChoice()

    /** 引用の ✕。引用だけを外す。 */
    fun detachMarginMemoQuote() = marginMemo.detachQuote()

    /**
     * 置くボタン。新しく置くか、未確定の送信を確かめるかは書きかけで決まる。
     * 見出しは書き込み先の節（**紐づけではなく当時の記録**）。
     */
    fun submitMarginMemo(bodySection: SectionRef?) =
        marginMemo.submit(readingTrace.currentPath(), bodySection)

    fun deleteMarginMemo(memo: MarginMemo) =
        marginMemo.delete(readingTrace.currentPath(), memo)

    // ── 蒸留（実装は DistillController）─────────────────────────────────────

    fun checkDistillRecovery() = distill.checkRecovery()
    fun startDistill() = distill.start()
    fun downloadDistillModel() = distill.downloadModelAndResume()
    fun toggleDistillCandidate(id: String) = distill.toggleCandidate(id)
    fun openDistillRangeSheet(id: String) = distill.openRangeSheet(id)
    fun closeDistillRangeSheet() = distill.closeRangeSheet()
    fun applyDistillRange(id: String, preset: DistillRangePreset) = distill.applyRange(id, preset)
    fun dragDistillRangeEdge(
        id: String,
        edge: DistillRangeEdge,
        offsetInParent: Int,
        fromOffsetInParent: Int
    ) =
        distill.dragRangeEdge(id, edge, offsetInParent, fromOffsetInParent)
    fun nudgeDistillRangeEdge(id: String, move: DistillRangeEdgeMove) =
        distill.nudgeRangeEdge(id, move)
    fun saveDistillSelection() = distill.saveSelection()
    fun stopDistill() = distill.stopAnalysis()
    fun retryDistill() = distill.retry()
    fun dismissDistillResult() = distill.dismissResult()
    fun keepCurrentAfterDistillRecovery() = distill.keepCurrentAndFinishRecovery()
    fun restoreDistillOriginal() = distill.restoreOriginal()
    fun exportDistillOriginal(write: suspend (ByteArray) -> Unit) = distill.exportOriginal(write)

    // ── 節ごとの部分要約（実装は SectionChatController）────────────────────

    /**
     * [section] の部分要約を頼む（→ features/margin_pane.md §5.8）。持っていれば作り直さない。
     * **節の本文は今の本文の解析から引く。** 解析の前・解析し直している間・節が今の本文に無いときは何もしない —
     * 蒸留の差し替えの後は解析が届くまで前の解析が描画に残るので、そこから引くと前の本文の要約が残る。
     */
    fun requestSectionSummary(section: SectionRef) {
        val note = currentNote() ?: return
        val source = sections.settledModel()?.summarySourceOf(section, note.title) ?: return
        sectionChat.request(section, source.title, source.text)
    }

    /**
     * 全節の要約を頼む（→ features/section_ai_chat.md §5）。[current] から順に作る。押し直しも同じ入口で、続きから作る。
     * 本文の引き方は [requestSectionSummary] と同じで、解析し直している間は何もしない。
     * **作れる節が1つも無いノートでは今の節だけを作る** — 押しても何も起きない入口にしない。
     */
    fun requestAllSectionSummaries(current: SectionRef, quietly: Boolean) {
        val note = currentNote() ?: return
        val model = sections.settledModel() ?: return
        fun sourceOf(section: SectionRef) = model.summarySourceOf(section, note.title)
            ?.let { SectionSummarySource(section, it.title, it.text) }
        val targets = model.summaryTargetsFrom(current).ifEmpty { listOf(current) }
        sectionChat.requestAll(targets.mapNotNull(::sourceOf), sourceOf(current), quietly)
    }

    /** 全節の生成を止める。できた要約は残り、押し直すと続きから作る。 */
    fun stopAllSectionSummaries() = sectionChat.stopAll()

    /** 面の節が替わった。全節の間は、その節を次に作る。 */
    fun onSummaryFaceSectionChanged(section: SectionRef?) = sectionChat.prioritize(section)

    /** 面を出さずに頼んだ要求の、端末AIが使えない理由を画面が見せた。 */
    fun acknowledgeSectionSummaryNotice(requestId: Long) = sectionChat.acknowledgeNotice(requestId)

    /**
     * 出せなかった要約を、頼んだときの本文のまま作り直す。
     * **要約に全節の理由を添えている節では全節を頼み直す** — この節には作るものが無い。
     */
    fun retrySectionSummary(section: SectionRef) {
        if (uiState.value.sectionChat.summaryOf(section)?.hasNoticeWithSummary() == true) {
            requestAllSectionSummaries(section, quietly = false)
        } else {
            sectionChat.retry(section)
        }
    }

    /** 生成を中止する。**余白メモには触らない** — 置いている途中の保存まで止めてしまう。 */
    fun cancelSectionSummary(section: SectionRef) = sectionChat.cancel(section)

    // ── 並べ読み（実装は SideReadingController）────────────────────────────

    /**
     * 関連ノートを右で開く（→ features/margin_pane.md §5.9）。**今のノートにはしない** — 訪問・履歴・要約・
     * 分野判定・余白メモのどれにも渡さない。[read] は本文を読む口（Android の I/O を持つ窓口が渡す）。
     */
    fun openSideReading(note: RelatedNote, read: suspend () -> String) = sideReading.open(note, read)

    /** 余白へ戻る・ペインを閉じる・余白のシートを出した。 */
    fun closeSideReading() = sideReading.close()

    /** 並べ読みの間の右の面の出し分け（→ features/margin_quote.md §5.6）。 */
    fun showSideFace(face: SideFace) = sideReading.showFace(face)
}
