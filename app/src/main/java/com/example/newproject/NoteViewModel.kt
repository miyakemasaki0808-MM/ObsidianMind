package com.example.newproject

import com.example.newproject.domain.FailureScene
import com.example.newproject.domain.failureText
import com.example.newproject.domain.resolveBesideNote
import com.example.newproject.model.AppAccent
import com.example.newproject.model.BesideNote
import com.example.newproject.controller.NoteSessionCoordinator
import com.example.newproject.controller.KeptMarginMemoDrafts
import com.example.newproject.controller.ReadingPauseReason
import com.example.newproject.data.NoteImageGateway
import com.example.newproject.data.VaultImageIndexStore
import com.example.newproject.ui.markdown.NoteImageLoader
import com.example.newproject.data.InvalidNoteEncodingException
import com.example.newproject.model.BookletEntry
import com.example.newproject.model.NoteFile
import com.example.newproject.data.NoteFileTooLargeException
import com.example.newproject.model.NoteFolder
import com.example.newproject.model.state.SideFace
import com.example.newproject.model.state.BookletMode
import com.example.newproject.model.state.DistillRangeEdge
import com.example.newproject.model.state.DistillRangeEdgeMove
import com.example.newproject.model.state.DistillRangePreset
import com.example.newproject.model.state.NoteState
import com.example.newproject.model.NoteUiState
import com.example.newproject.model.state.RelatedNotesState
import com.example.newproject.ui.screen.NoteReaderTab
import android.app.Application
import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import androidx.core.net.toUri
import com.example.newproject.data.toUri as toDocumentUri
import com.example.newproject.model.DocumentRef
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.newproject.model.MarginMemo
import com.example.newproject.model.MemoPassage
import com.example.newproject.model.SectionRef
import com.example.newproject.model.state.MarginMemoDraft
import com.example.newproject.ui.screen.ComposeExploreQuery
import com.example.newproject.ui.screen.ComposeMarginMemoDrafts
import com.example.newproject.model.RelatedNote
import com.example.newproject.domain.NoteLink
import com.example.newproject.domain.NoteLinkResolution
import com.example.newproject.domain.RelatedNotesResult
import com.example.newproject.domain.resolveNoteLink
import com.example.newproject.domain.FolderContents
import com.example.newproject.domain.folderContentsFor
import com.example.newproject.domain.hasFolderContents
import com.example.newproject.ui.screen.FolderContentsPlace
import com.example.newproject.domain.notePaperTone
import com.example.newproject.domain.notePaperToneForCandidate
import com.example.newproject.model.DistillLimits
import com.example.newproject.model.ReadingTraceBackupLimits
import com.example.newproject.domain.markdown.MarkdownBlock
import com.example.newproject.domain.markdown.NoteSectionModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex

// 状態定義は NoteUiState.kt を参照。

/**
 * 画面の窓口。**Android（SAF・SharedPreferences・Uri）に触れる仕事だけ**を持ち、
 * Controller間の調停と状態の所有は [NoteSessionCoordinator] へ委ねる。
 *
 * 手元に残しているのは、いずれも `Uri` か `ContentResolver` を解決する処理:
 * Vault走査のTTLキャッシュ・ノート本文の読込・関連ノート・痕跡の相対パス解決。
 */
class NoteViewModel internal constructor(
    application: Application,
    dependencies: NoteViewModelDependencies
) : AndroidViewModel(application) {

    constructor(application: Application) :
        this(application, NoteViewModelDependencies.default(application))

    private val preferences = dependencies.preferences
    private val repository = dependencies.repository
    private val relatedNotesUseCase = dependencies.relatedNotesUseCase
    private val vaultLocation = dependencies.vaultLocation

    /**
     * ノート単位ジョブを載せるスコープ。既定は `viewModelScope` で、
     * 差し替えられるのはテスト（`TestScope`）のため。
     * 痕跡の書き出しだけは寿命が違うので [readingTraceWriteScope] を使う。
     */
    private val scope: CoroutineScope = dependencies.scope ?: viewModelScope

    /**
     * 余白メモの書きかけ。**ViewModel が持つ**ので、シートとペインの切替・全画面との往復・
     * Fold の開閉や回転による作り直しをまたいで同じ一組を使う（→ features/margin_pane.md §6.1）。
     */
    private val marginMemoDrafts = ComposeMarginMemoDrafts()

    /** [marginMemoDrafts] に端末内の控えを添えたもの。**書き換えは必ずこちらを通す** — 直接書くと控えに残らない。 */
    private val keptMarginMemoDrafts =
        KeptMarginMemoDrafts(marginMemoDrafts, dependencies.marginMemoDraftFiles, scope = readingTraceWriteScope)

    /**
     * Explore の打った言葉。**ViewModel が持つ**ので、タブを離れて戻っても範囲と結果と一緒に残る
     * （→ features/ai_picker.md §6）。入力欄が直接読み書きし、Vault 切替で捨てる。
     */
    internal val exploreQuery = ComposeExploreQuery()

    private val session = NoteSessionCoordinator(
        scope = scope,
        persistScope = readingTraceWriteScope,
        repository = dependencies.repository,
        vaultBrowser = dependencies.vaultBrowser,
        aiClient = dependencies.aiClient,
        summarizeUseCase = dependencies.summarizeUseCase,
        searchPickerUseCase = dependencies.searchPickerUseCase,
        distillPersistence = dependencies.distillPersistence,
        readingTracePersistence = dependencies.readingTracePersistence,
        heldMemoStore = dependencies.heldMemoStore,
        traceWriteMutex = readingTraceWriteMutex,
        reunionPassageCache = dependencies.reunionPassageCache,
        crystalPersistence = dependencies.crystalPersistence,
        crystalMaterials = dependencies.crystalMaterials,
        marginMemoDrafts = keptMarginMemoDrafts,
        exploreQuery = exploreQuery,
        history = dependencies.history,
        currentVaultKey = { vaultLocation.uri?.toString() },
        noteFieldStore = dependencies.noteFieldStore,
        knowledgeIndexStore = dependencies.knowledgeIndexStore,
        requestNoteScan = ::requestScanForKnowledgeIndex,
        expireNoteScan = { noteScan.expireAfterBodyWrite() },
        noteLinkIndex = { noteScan.linkIndex },
        // 関連ノートは ViewModel が持つ走査キャッシュ（cachedNotes）に依存するので、ViewModel 側に置く。
        // モデルDL完了で要約が再開されるとき、同じ入力で関連ノートも呼び戻す。
        onModelReady = { title, content -> fetchRelatedNotes(title, content) },
        reloadBody = ::reloadNoteBody,
        cancelHostJobs = {
            noteLoadJob?.cancel()
            relatedNotesJob?.cancel()
        }
    )

    val uiState: StateFlow<NoteUiState> = session.uiState

    /**
     * 表示用Markdownのパース結果。Main の外で1回だけ作り、通常表示と全画面表示が共有する。
     * `uiState` と別の流れなのは `model` パッケージが `domain` を import できないため
     * （→ [com.example.newproject.controller.NoteSectionController]）。テーマと同じ扱い。
     */
    val sectionModel: StateFlow<NoteSectionModel?> = session.sectionModel

    /** 並べ読みで右に出す本文の解析結果（→ [openSideReading]）。[sectionModel] と同じく Main の外で作る。 */
    internal val sideReadingBlocks: StateFlow<List<MarkdownBlock>?> = session.sideReadingBlocks

    /**
     * ノート内画像の読み込み口。**Vault世代を Coordinator から受けるのでここで組み立てる**
     * （依存の組み立て時点では `vaultGeneration` がまだ存在しない）。
     * 索引はVault単位なので、ノート単位の契約2箇所には登録しない。
     */
    internal val imageLoader: NoteImageLoader = AppNoteImageLoader(
        NoteImageGateway(
            contentResolver = application.contentResolver,
            indexStore = VaultImageIndexStore(
                vault = dependencies.vaultBrowser,
                vaultGeneration = { session.vaultGeneration }
            ),
            loadScope = scope
        )
    )

    private val mutableDarkTheme = MutableStateFlow(preferences.darkTheme)
    val darkTheme: StateFlow<Boolean> = mutableDarkTheme.asStateFlow()

    private val mutableNotePaperAging = MutableStateFlow(preferences.notePaperAging)
    val notePaperAging: StateFlow<Boolean> = mutableNotePaperAging.asStateFlow()
    private val mutableAccent = MutableStateFlow(preferences.accent)
    val accent: StateFlow<AppAccent> = mutableAccent.asStateFlow()

    private val mutableMarginPaneOpen = MutableStateFlow(false)
    val marginPaneOpen: StateFlow<Boolean> = mutableMarginPaneOpen.asStateFlow()

    private val mutableSpreadSelected = MutableStateFlow(false)
    val spreadSelected: StateFlow<Boolean> = mutableSpreadSelected.asStateFlow()

    private val mutableFolderContentsPlace = MutableStateFlow(FolderContentsPlace.Closed)
    internal val folderContentsPlace: StateFlow<FolderContentsPlace> = mutableFolderContentsPlace.asStateFlow()

    /**
     * Vault全体の走査キャッシュ。**公開の直前にVaultの世代を照合する**ので、
     * 切替の前に始まった走査が後から返っても、新しいVaultのキャッシュを上書きしない。
     */
    private val noteScan: NoteScanCache = NoteScanCache(
        scope = scope,
        ttlMillis = NOTES_CACHE_TTL_MS,
        vaultGeneration = { session.vaultGeneration },
        onScanEvent = dependencies.onNoteScanEvent,
        // 公開のたびに種別をつけて知識索引へ渡す（→ docs/dev/system/knowledge_index.md §3）。
        onPublishedScan = { session.onScanPublished(it) }
    )
    private val cachedNotes: List<NoteFile> get() = noteScan.notes

    /**
     * 今の走査結果にあるノートの相対パスと参照。**結晶の一覧で、根拠のノート名を押せるかを決め**
     * （改名・移動・削除したノートは押せない表示にする → features/reflect_crystal.md §5）、宝石を塗る分野を引く（判断11）。
     */
    val knownNotes: StateFlow<Map<String, DocumentRef>> = noteScan.knownNotes

    /**
     * 結晶の一覧を開いたときの走査。**Vault単位**で、Vault切替で取り消す（ノート切替では止めない —
     * 一覧から根拠のノートを開いた後も、押せるかの判定は続けて使う）。
     */
    private var crystalListScanJob: Job? = null

    // ノート切替時に前のノートの読込・関連ノートが後から届いて上書きしないよう、
    // 実行中ジョブを保持して新規要求時にキャンセルする
    // （要約・セクションチャット等のジョブは各Controllerが保持）
    private var noteLoadJob: Job? = null
    private var relatedNotesJob: Job? = null

    /** 選択中Vault。痕跡のSAFゲートウェイと同じ実体を見る（[vaultLocation]）。 */
    val vaultUri: Uri?
        get() = vaultLocation.uri

    init {
        restoreVault()
        keptMarginMemoDrafts.restore()
        session.checkDistillRecovery()
    }

    /**
     * 表示テーマを切り替える。OS設定には追従しないので、ここが唯一の切替点。
     * 端末に残すのは真偽値1つだけで、Vaultにも痕跡にも書かない。
     */
    fun setDarkTheme(enabled: Boolean) {
        if (mutableDarkTheme.value == enabled) return
        preferences.darkTheme = enabled
        mutableDarkTheme.value = enabled
    }

    /**
     * 紙の地色の演出を切り替える。テーマ側の窓口が段階を色へ写す係なので、
     * **開いているノートを読み直さずに切替が反映される**（段階は `uiState` に載ったまま）。
     */
    fun setNotePaperAging(enabled: Boolean) {
        if (mutableNotePaperAging.value == enabled) return
        preferences.notePaperAging = enabled
        mutableNotePaperAging.value = enabled
    }

    /** アクセントの色を替える。テーマの切り替えと同じく、端末に残すのはこの値だけ。 */
    fun setAccent(accent: AppAccent) {
        if (mutableAccent.value == accent) return
        preferences.accent = accent
        mutableAccent.value = accent
    }

    /**
     * 余白ペインの開閉。**端末に保存しない** — 起動し直すと閉じていて、出せない窓へ移ったら外殻が閉じる
     * （→ features/margin_pane.md §5.4・features/fold_experience.md §6 の初期状態）。ノート単位ではないので
     * `NoteUiState` にも契約2箇所にも載せない（ノートを替えても机は閉じない）。Activity の作り直しはまたぐ。
     */
    fun setMarginPaneOpen(open: Boolean) {
        mutableMarginPaneOpen.value = open
    }

    /**
     * 読む形が見開きか（レールの見開きのタブ → features/note_spread.md §5「見開きのタブ」）。ペインの開閉と同じく端末に保存せず、
     * 見開きのタブを出せない窓へ移ったら外殻がふだんへ戻す。
     */
    fun setSpreadSelected(selected: Boolean) {
        mutableSpreadSelected.value = selected
    }

    /**
     * 配下だけの目次を出している場所（→ features/folder_contents.md §6）。ペインの開閉と同じく端末に保存せず、ノートを替えても残す。
     * Vault の切替と、余白のシートを開いたときに閉じる。
     */
    internal fun setFolderContentsPlace(place: FolderContentsPlace) {
        mutableFolderContentsPlace.value = place
    }

    /** [note] のまとまり。走査の結果のリンクの索引から組み、**I/Oはしない**。走査の前は null。 */
    internal fun folderContentsOf(note: DocumentRef): FolderContents? = folderContentsFor(note, noteScan.linkIndex)

    /** [note] にまとまりがあるか。一覧は組まない（→ [hasFolderContents]）。 */
    internal fun hasFolderContentsOf(note: DocumentRef): Boolean = hasFolderContents(note, noteScan.linkIndex)

    private fun restoreVault() {
        val savedUri = preferences.vaultUri ?: return
        vaultLocation.uri = savedUri.toUri()
        session.onVaultRestored()
    }

    fun saveVault(uri: Uri) {
        // 新しいVaultを指すのは、記録中セッションの破棄と世代の採番が済んだ後。
        // 順序は調停クラス側（onVaultChanged）が持つ。
        session.onVaultChanged {
            vaultLocation.uri = uri
            preferences.vaultUri = uri.toString()
            crystalListScanJob?.cancel()
            noteScan.clear()
            setFolderContentsPlace(FolderContentsPlace.Closed)
            relatedNotesUseCase.clearCache()
        }
    }

    // Vault全体のノート一覧をTTL付きで取得する。期限内はキャッシュを再利用し、
    // ランダム表示の連打や関連ノートの補填で毎回の全走査を避ける。
    // 走査の間にVaultが切り替わったら、結果を捨てて CancellationException で止まる（→ NoteScanCache）。
    private suspend fun collectAllNotesCached(
        contentResolver: ContentResolver,
        vaultUri: Uri
    ): List<NoteFile> = noteScan.getVault(
        // 走査が部分的に失敗していても、読めた分でランダム表示・関連ノートを続ける
        // （止めるほうが体験として悪い）。完全性を要求するのは、不在を根拠に
        // 何かを消す処理だけ。→ VaultScan のKDoc
        scanVault = { repository.collectNotes(contentResolver, vaultUri) },
        // **走査の直後に分野のヒントを載せる**（→ features/note_field_color.md 判断14）。
        // ここが全Vault走査の唯一の通り道なので、冊子・ランダム・関連のどの入口から来ても
        // 索引Aが同じ材料で揃う。
        onPublished = session::indexNoteFields
    )

    /**
     * 知識索引が頼む走査（→ docs/dev/system/knowledge_index.md §3）。**結果は入れ物の公開の知らせで索引へ届く**ので、ここでは受け取らない。
     * 寿命の中なら入れ物は走査し直さない。
     */
    private suspend fun requestScanForKnowledgeIndex() {
        val uri = vaultLocation.uri ?: return
        collectAllNotesCached(getApplication<Application>().contentResolver, uri)
    }

    private fun showLoadFailure(e: Exception) = session.setNoteState(NoteState.Error(failureText(e, FailureScene.NoteLoad)))

    fun loadRandomNote(contentResolver: ContentResolver) {
        val uri = vaultLocation.uri ?: return
        session.onNoteChanged()
        noteLoadJob = scope.launch {
            loadingNote(::showLoadFailure) {
                val notes = collectAllNotesCached(contentResolver, uri)
                if (notes.isEmpty()) {
                    session.setNoteState(NoteState.Empty)
                    return@loadingNote
                }
                presentDrawnNote(contentResolver, notes.random(), notes)
            }
        }
    }

    /**
     * 冊子の1枚を通常のノート表示へ渡す（「これを読む」）。
     *
     * **ここで初めて記録とAIが始まる。** 冊子側は扉のための8KBしか読んでおらず、
     * 訪問・要約・関連ノートには触れていない（→ features/booklet_mode.md 判断3・判断8）。
     *
     * 通す経路は Rediscover と同じ [presentDrawnNote] で、**再会カードも同じように出す** —
     * 冊子で引いた1枚も、ランダムに引いた1枚であることに変わりはない。
     */
    fun openBookletEntry(contentResolver: ContentResolver, entry: BookletEntry) {
        val uri = vaultLocation.uri ?: return
        // **開始と追跡は Coordinator の1手に閉じている。** ここで2手に分けると、
        // 追跡の1行を落としたときに本番だけが壊れる（→ [NoteSessionCoordinator.openBookletRead]）。
        noteLoadJob = session.openBookletRead {
            loadingNote(::showLoadFailure) {
                val notes = collectAllNotesCached(contentResolver, uri)
                // 走査に居れば相対パスと更新日時が揃う。束を作った後に消えていた場合は
                // 参照だけで開きにいき、読めなければ下の catch がエラー状態にする。
                val note = notes.firstOrNull { it.ref == entry.ref }
                    ?: NoteFile(name = entry.title, ref = entry.ref)
                presentDrawnNote(contentResolver, note, notes)
            }
        }
    }

    /** 冊子へ戻ったときに、走行中の「これを読む」を取り消す（→ [NoteSessionCoordinator.cancelBookletRead]）。 */
    fun cancelBookletRead() = session.cancelBookletRead()

    /**
     * 引いた1枚を画面へ出す。**Rediscover と冊子で共有する。**
     *
     * 分けて書くと、片方にだけ記録や再会カードが足されて**同じ「引く」体験が枝分かれする**。
     * 呼び出し順（セッション → 地色 → 本文）には理由があるので、各行のコメントを参照。
     */
    private suspend fun presentDrawnNote(
        contentResolver: ContentResolver,
        note: NoteFile,
        notes: List<NoteFile>
    ) {
        val loaded = loadNoteForDistill(contentResolver, note.name, note.ref)
        // 本文を出す前にセッションを作る。表示後だと、痕跡レポータの初回emitが
        // セッションより先に届いて訪問を取りこぼしうる。
        // 走査で得た NoteFile なので相対パスは常に揃っている。
        startReadingTrace(note.name, note.ref, note.vaultRelativePath)
        // 紙の地色は本文より先に決める（後だと現行色で1フレーム描かれる）。
        // この経路は走査結果を手元に持つので、常に段階が確定する。
        session.setNotePaperTone(notePaperTone(note.lastModified, notes.map { it.lastModified }))
        session.setNoteState(loaded)
        session.recordHistory(note.name, note.ref)
        // 「前回のあなた」カードは引いた経路だけで出す。openNote では呼ばない。
        // **抜粋ではなく原文を渡す。** 候補の列挙を抜粋へ当てると、
        // 長文で切り落とされた区間の問いが永久に届かない。
        session.revealReadingTrace(note.vaultRelativePath, loaded.content)
        session.fetchSummary(note.name, loaded.content)
        // 分野の判定。**走査経路なので相対パスが揃っており、ヒントを添えられる。**
        session.classifyNoteField(note.ref, loaded.content, note.vaultRelativePath)
        // 結晶。**再会カードの照合より後に呼ぶ** — 結晶はその照合が終わるのを待ってから錠を取る。
        session.crystallize(note.vaultRelativePath, note.name)
        fetchRelatedNotes(note.name, loaded.content)
    }

    // ── 冊子（実装は BookletController）─────────────────────────────────────

    /**
     * 10枚を引いて冊子を開く。**押すたびに新しい束**（→ features/booklet_mode.md 判断6）。
     *
     * 走査はTTLキャッシュ経由なので、連続で押してもVault全走査は繰り返さない。
     */
    fun openBooklet(contentResolver: ContentResolver) {
        val uri = vaultLocation.uri ?: return
        session.openBooklet { collectAllNotesCached(contentResolver, uri) }
    }

    /**
     * 「もう10枚引く」。**引く束だけを作り直す**（→ features/booklet_mode.md 判断12）。
     *
     * [openBooklet] を使い回さないのは、あちらが種を取り直してしまうため —
     * 冊子の中で別のノートを読んで戻った後だと、種が黙ってすり替わる。
     */
    fun drawBookletAgain(contentResolver: ContentResolver) {
        val uri = vaultLocation.uri ?: return
        session.drawBookletAgain { collectAllNotesCached(contentResolver, uri) }
    }

    /** 引く⇄編むの切り替え。 */
    fun setBookletMode(mode: BookletMode) = session.setBookletMode(mode)

    /** ページが決まったときに呼ぶ。現在ページを覚え、前後1ページの扉を用意する。 */
    fun onBookletPageSettled(page: Int) = session.onBookletPageSettled(page)

    fun openNote(contentResolver: ContentResolver, note: RelatedNote) = open(contentResolver, note)

    /** 画面が今のノートを戻り先に控えた。戻ったら、今の読書の続きとして数える（→ features/note_return.md §6）。 */
    fun keepReadingForReturn() = session.keepReadingForReturn()

    /** 戻る操作で1つ前のノートを開く（→ features/note_return.md）。開き方は [openNote] と同じで、読書だけを離れる前の続きとして数える。 */
    fun returnToNote(contentResolver: ContentResolver, note: RelatedNote) = open(contentResolver, note, continuing = true)

    /**
     * 端末がアプリを終わらせる前に読んでいたノートを出し直す（→ features/note_return.md §5.4）。読書は新しい1回として数える。
     * **読めなくても失敗を見せず、ノートの無い画面へ戻す。** 利用者が頼んだ読み込みではないので、失敗だけが出ると理由が分からない。
     */
    fun restoreNote(contentResolver: ContentResolver, note: RelatedNote) =
        open(contentResolver, note, onFailure = { session.setNoteState(NoteState.Idle) })

    private fun open(
        contentResolver: ContentResolver,
        note: RelatedNote,
        continuing: Boolean = false,
        onFailure: (Exception) -> Unit = ::showLoadFailure
    ) {
        session.onNoteChanged()
        noteLoadJob = scope.launch {
            loadingNote(onFailure) {
                val loaded = loadNoteForDistill(contentResolver, note.title, note.ref)
                // RelatedNote は相対パスを持たない。キャッシュにあれば即使い、無ければ
                // パス未確定でセッションだけ作る（表示前にVault走査を挟まないため）。
                // 本文を出す前に呼ぶ理由は presentDrawnNote 側のコメント参照。
                val sessionId = startReadingTrace(note.title, note.ref, cachedRelativePath(note.ref), continuing)
                session.setNotePaperTone(notePaperToneForCandidate(note, cachedNotes))
                session.setNoteState(loaded)
                session.recordHistory(note.title, note.ref)
                // 表示を終えてから相対パスを確定させる。一覧のキャッシュが切れていると、
                // ここで走査しないとそのノートが記録から漏れる。
                bindReadingTracePath(contentResolver, note.ref, sessionId)
                session.fetchSummary(note.title, loaded.content)
                // 相対パスを確定させた**後**に呼ぶ。先に呼ぶと、キャッシュが切れた後に開いたノートだけ
                // ヒント無しで判定され、同じノートでも入口によって入力版が変わってしまう。
                session.classifyNoteField(note.ref, loaded.content, cachedRelativePath(note.ref).orEmpty())
                // 結晶は根拠をパスで持つので、パスが確定しなかったノートでは試さない。
                cachedRelativePath(note.ref)?.let { path -> session.crystallize(path, note.title) }
                fetchRelatedNotes(note.title, loaded.content)
            }
        }
    }

    // ── 結晶（実装は CrystalController）──────────────────────────────────────────

    /** ✨タブを開いた。この Vault の結晶をまだ読んでいなければ読む。 */
    fun loadCrystals() = session.loadCrystals()

    /**
     * 結晶の一覧を開いた。一覧を読み、**根拠のノートが今の走査にあるか**を確かめる
     * （走査はTTLキャッシュ付きなので、通常は追加I/Oなし）。
     */
    fun openCrystalList(contentResolver: ContentResolver) {
        session.loadCrystals()
        val uri = vaultLocation.uri ?: return
        crystalListScanJob?.cancel()
        crystalListScanJob = scope.launch {
            try {
                collectAllNotesCached(contentResolver, uri)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 走査に失敗したら、根拠のノート名は押せない表示のまま残る。
            }
        }
    }

    /** 一覧が、できたばかりの結晶 [fileName] の形になる動きを見せ始めた。 */
    fun markCrystalFormationShown(fileName: String) = session.markCrystalFormationShown(fileName)

    /**
     * 結晶の根拠のノートを開く。**今の走査結果に無ければ何もしない**（画面側も押せない表示にしている）。
     * 開き方は関連・さがすと同じで、Rediscover 経路ではないので再会カードは出ない。
     */
    fun openCrystalSource(contentResolver: ContentResolver, vaultRelativePath: String) {
        // 本文の書き換えの後は一覧が空でも、押せると見せた根拠（knownNotes）はリンクの索引から引ける。
        val note = cachedNotes.firstOrNull { it.vaultRelativePath == vaultRelativePath }
            ?: noteScan.linkIndex.atExactPath(vaultRelativePath)
            ?: return
        openNote(
            contentResolver,
            RelatedNote(title = note.name, ref = note.ref, isWikilinked = false, lastModified = note.lastModified)
        )
    }

    /**
     * 本文のリンクを、今のノートを出発点に今の走査結果から引く（→ features/note_links.md）。
     * **押したときに同期で引くだけで、走査し直さない。** 走査は本文を出す経路が済ませている。
     */
    internal fun resolveNoteLink(link: NoteLink): NoteLinkResolution {
        val source = (uiState.value.noteState as? NoteState.Success)?.targetUri?.takeIf { it.isNotEmpty() }
        return resolveNoteLink(link, source?.let(::DocumentRef), noteScan.linkIndex)
    }

    /** 右（補助の面）のノートの中のリンクを、**右のノートを出発点に**引く（→ features/desk_foundation.md §5）。 */
    internal fun resolveSideNoteLink(link: NoteLink, sideNote: DocumentRef): NoteLinkResolution =
        resolveNoteLink(link, sideNote, noteScan.linkIndex)

    // ── 読書痕跡（実装は ReadingTraceController）────────────────────────────────

    /** 最終可視ブロックと、そのブロックの可視割合の報告。NoteReaderTab がスクロールに追従して呼ぶ。 */
    fun reportReadingProgress(
        blockIndex: Int,
        blockFraction: Float,
        totalBlocks: Int,
        sectionTitle: String?
    ) = session.reportReadingProgress(blockIndex, blockFraction, totalBlocks, sectionTitle)

    /** アプリが背面へ回るときに呼ぶ（ノート表示中のまま離れた訪問を取りこぼさないため）。 */
    internal fun pauseReadingTrace(reason: ReadingPauseReason) {
        session.pauseReadingTrace(reason)
        keptMarginMemoDrafts.keepNow()
    }

    /** 背面から復帰したときに呼ぶ（背面にいた時間を読書時間に含めないため）。 */
    internal fun resumeReadingTrace(reason: ReadingPauseReason) = session.resumeReadingTrace(reason)

    /** 「読んだ」でカードを畳む。永続化しないので次回 Rediscover では再表示される。 */
    fun dismissReadingTraceCard() = session.dismissReadingTraceCard()

    /** @return 読書セッションの識別子（[bindReadingTracePath] に渡す）。 */
    private fun startReadingTrace(title: String, ref: DocumentRef, vaultRelativePath: String?, continuing: Boolean = false): Long =
        session.startReadingTrace(
            title = title,
            vaultRelativePath = vaultRelativePath,
            // 端末内キャッシュとしてだけ持つ値なので、取れなければ null で構わない。
            documentId = runCatching { DocumentsContract.getDocumentId(ref.toDocumentUri()) }.getOrNull(),
            continuing = continuing
        )

    /**
     * uri から vault相対パスを引く。既に走査済みのキャッシュだけを見て、**I/Oはしない**。
     *
     * 表示前にVault全走査を挟むとノート表示が遅れ「本質（ノートを読む）を妨げない」に反する。
     * 加えて、ここで suspend すると uiState 更新とセッション開始の間でメインスレッドを譲り、
     * 痕跡レポータの初回emitを取りこぼして訪問がまるごと記録されなくなる。
     * キャッシュが冷えている場合は [bindReadingTracePath] が表示後に埋める。
     */
    private fun cachedRelativePath(ref: DocumentRef): String? =
        cachedNotes.firstOrNull { it.ref == ref }
            ?.vaultRelativePath
            ?.takeIf { it.isNotEmpty() }


    /**
     * 表示後に相対パスを確定させる。走査はTTLキャッシュ付きなので通常は追加I/Oなし。
     * `_AI補記` 配下は collectNotes の対象外なので見つからず、痕跡も残らない（意図どおり）。
     */
    private suspend fun bindReadingTracePath(
        contentResolver: ContentResolver,
        ref: DocumentRef,
        sessionId: Long
    ) {
        val vault = vaultLocation.uri ?: return
        val path = try {
            collectAllNotesCached(contentResolver, vault)
                .firstOrNull { it.ref == ref }
                ?.vaultRelativePath
                ?.takeIf { it.isNotEmpty() }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return
        session.bindReadingTracePath(sessionId, path)
    }

    // ── さがすタブ（実装は SearchController）──────────────────────────────────

    /** タブを開いた。Vault 全体の一覧は Rediscover と同じキャッシュから受け取る。 */
    fun openExplore(contentResolver: ContentResolver) {
        val uri = vaultLocation.uri ?: return
        session.openExplore { collectAllNotesCached(contentResolver, uri) }
    }

    fun selectSearchFolder(folder: NoteFolder?) = session.selectSearchFolder(folder)
    fun searchTitle(query: String) = session.searchTitle(query)

    fun searchByKeyword(contentResolver: ContentResolver, query: String) {
        val uri = vaultLocation.uri ?: return
        session.searchByKeyword(query) { collectAllNotesCached(contentResolver, uri) }
    }

    /** タイトルが0件の1行から、範囲を「すべて」へ戻して AI で探す。 */
    fun searchWholeVault(contentResolver: ContentResolver, query: String) {
        val uri = vaultLocation.uri ?: return
        session.searchWholeVault(query) { collectAllNotesCached(contentResolver, uri) }
    }

    fun stopSearch() = session.stopSearch()

    /** 読書痕跡の孤児候補を洗い出す（整理画面を開いたとき）。 */
    fun assessReadingTraceOrphans() = session.assessReadingTraceOrphans()

    /** 洗い出した候補を1件削除する。ノート本文には触れない。 */
    fun deleteReadingTrace(key: String) = session.deleteReadingTrace(key)

    // ── 読書痕跡の退避（実装は ReadingTraceBackupController・Vault単位）─────────
    //
    // 保存先・読み込み元の `Uri` はここで解決する。Controller は `Uri` を扱わない
    // （Android 非依存を保つ規律。蒸留の元本文書き出しと同じ形）。

    /** Vault内の全痕跡を1ファイルへ書き出す。書き込みは束ね終えた後の1回だけ。 */
    fun exportReadingTraces(contentResolver: ContentResolver, destination: Uri) =
        session.exportReadingTraces { bytes ->
            repository.writeDocumentBytes(contentResolver, destination, bytes)
        }

    /** 退避ファイルを読んで下見する。**この時点では1件も書かない。** */
    fun prepareReadingTraceImport(contentResolver: ContentResolver, source: Uri) =
        session.prepareReadingTraceImport {
            repository.readDocumentBytes(
                contentResolver,
                source,
                ReadingTraceBackupLimits.MAX_FILE_BYTES
            )
        }

    /** 下見の結果を確定させる。**ここから先は不可逆。** */
    fun applyReadingTraceImport() = session.applyReadingTraceImport()

    /** 走行中の書き出し・読み戻しを中断する。 */
    fun cancelReadingTraceBackup() = session.cancelReadingTraceBackup()

    /** 結果表示や下見を閉じる。 */
    fun dismissReadingTraceBackup() = session.dismissReadingTraceBackup()

    // ── 蒸留（実装は DistillController）──────────────────────────────────────

    fun startDistill() = session.startDistill()
    fun downloadDistillModel() = session.downloadDistillModel()
    fun toggleDistillCandidate(id: String) = session.toggleDistillCandidate(id)
    fun openDistillRangeSheet(id: String) = session.openDistillRangeSheet(id)
    fun closeDistillRangeSheet() = session.closeDistillRangeSheet()
    fun applyDistillRange(id: String, preset: DistillRangePreset) = session.applyDistillRange(id, preset)
    fun dragDistillRangeEdge(
        id: String,
        edge: DistillRangeEdge,
        offsetInParent: Int,
        fromOffsetInParent: Int
    ) =
        session.dragDistillRangeEdge(id, edge, offsetInParent, fromOffsetInParent)
    fun nudgeDistillRangeEdge(id: String, move: DistillRangeEdgeMove) =
        session.nudgeDistillRangeEdge(id, move)
    fun saveDistillSelection() = session.saveDistillSelection()
    fun stopDistill() = session.stopDistill()
    fun retryDistill() = session.retryDistill()
    fun dismissDistillResult() = session.dismissDistillResult()
    fun keepCurrentAfterDistillRecovery() = session.keepCurrentAfterDistillRecovery()
    fun restoreDistillOriginal() = session.restoreDistillOriginal()
    fun exportDistillOriginal(contentResolver: ContentResolver, destination: Uri) =
        session.exportDistillOriginal { bytes ->
            repository.writeDocumentBytes(contentResolver, destination, bytes)
        }

    // ── 節ごとの部分要約（実装は SectionChatController）─────────────────────

    fun requestSectionSummary(section: SectionRef) = session.requestSectionSummary(section)
    fun requestAllSectionSummaries(current: SectionRef, quietly: Boolean) = session.requestAllSectionSummaries(current, quietly)
    fun stopAllSectionSummaries() = session.stopAllSectionSummaries()
    fun onSummaryFaceSectionChanged(section: SectionRef?) = session.onSummaryFaceSectionChanged(section)
    fun acknowledgeSectionSummaryNotice(requestId: Long) = session.acknowledgeSectionSummaryNotice(requestId)
    fun retrySectionSummary(section: SectionRef) = session.retrySectionSummary(section)
    fun cancelSectionSummary(section: SectionRef) = session.cancelSectionSummary(section)

    // ── 並べ読み（実装は SideReadingController）────────────────────────────

    /**
     * 関連ノートをペインの右で眺める（→ features/margin_pane.md §5.9）。**今のノートにはしない。**
     * 本文は [openNote] と同じ読み方で読む — 「このノートへ移る」で右の位置を左へ渡すとき、ブロックの番号がそろう。
     */
    fun openSideReading(contentResolver: ContentResolver, note: RelatedNote) =
        session.openSideReading(note) { loadNoteForDistill(contentResolver, note.title, note.ref).content }

    fun closeSideReading() = session.closeSideReading()

    /**
     * 右に資料として見えている並べ読みのノート。見えていなければ null（→ features/desk_memory.md §5）。
     * 相対パスは走査の結果のリンクの索引から引き、**I/Oはしない**。走査の一覧（[cachedNotes]）は本文の書き換えで空になるので、
     * そちらから引くと、書き換えの後に右で開いたノートを取りこぼす。引けなければ候補にならない。
     */
    fun reportBesideShown(note: RelatedNote?) =
        session.reportBesideShown(note?.let { noteScan.relativePathOf(it.ref) }, note?.title)

    /**
     * 再会カードの相手の名前を押した（→ features/desk_memory.md §5）。走査の結果のリンクの索引から完全一致で引き、**I/Oはしない**。
     * 索引は本文の書き換えでも残り、Vault 切替で捨てる（[NoteScanCache.relativePathOf] と同じ）。
     */
    internal fun resolveBesideNote(beside: BesideNote): NoteLinkResolution = resolveBesideNote(beside, noteScan.linkIndex)

    /** 並べ読みの間の右の面の出し分け（書きかけ｜資料 → features/margin_quote.md §5.6）。 */
    fun showSideFace(face: SideFace) = session.showSideFace(face)

    // ── 余白メモ（実装は MarginMemoController）───────────────────────────────

    /**
     * シートを開く。メモはノートの表示の後に読んであるので、読めなかったときだけ読み直す。
     * **補助の面は1つなので、目次は閉じる** — 残すと、開いた Fold へ戻ったときに書いていた余白が目次に隠れる。
     */
    fun openMarginMemoSheet() {
        setFolderContentsPlace(FolderContentsPlace.Closed)
        session.openMarginMemoSheet()
    }

    fun dismissMarginMemoSheet() = session.dismissMarginMemoSheet()

    /** 余白ペインを出したとき。読めなかったときだけ読み直す。 */
    fun loadMarginMemoForPane() = session.loadMarginMemoForPane()

    /**
     * [noteKey] のノートの書きかけ。**Compose の状態なので、画面はここを直接読む** —
     * 打った文字が同じフレームのうちに入力欄へ戻る（StateFlow を挟むと変換中の入力が崩れやすい）。
     */
    internal fun marginMemoDraft(noteKey: String?): MarginMemoDraft =
        noteKey?.let(marginMemoDrafts::draft) ?: MarginMemoDraft()

    fun editMarginMemo(text: String, bodySection: SectionRef?, seenAtStart: MemoPassage.Seen? = null) =
        session.editMarginMemo(text, bodySection, seenAtStart)

    /**
     * 選択メニューの「引用して書く」。[model] は選んだ本文の解析結果で、[sourceBlock] と [hintBlock] はそのブロックの番号
     * （→ features/margin_quote.md §5.2）。
     */
    fun quoteMarginMemo(selected: String, sourceBlock: Int?, hintBlock: Int?, bodySection: SectionRef?, model: NoteSectionModel) =
        session.quoteMarginMemo(selected, sourceBlock, hintBlock, bodySection, model.passages)

    /** 付ける場で候補 [block] を引用元に選んだ。[model] は候補を出した解析結果。 */
    fun chooseMarginMemoQuoteSource(quote: MemoPassage.Quoted, block: Int, model: NoteSectionModel) =
        session.chooseMarginMemoQuoteSource(quote, block, model.passages)

    fun dismissMarginMemoQuoteChoice() = session.dismissMarginMemoQuoteChoice()

    fun detachMarginMemoQuote() = session.detachMarginMemoQuote()

    /** 置くボタン。新しく置くか、未確定の送信を確かめるかは書きかけで決まる。 */
    fun submitMarginMemo(bodySection: SectionRef?) = session.submitMarginMemo(bodySection)

    fun deleteMarginMemo(memo: MarginMemo) = session.deleteMarginMemo(memo)

    private suspend fun loadNoteForDistill(
        contentResolver: ContentResolver,
        title: String,
        ref: DocumentRef
    ): NoteState.Success {
        val uri = ref.toDocumentUri()
        return try {
            val snapshot = repository.readNoteSnapshot(
                contentResolver,
                uri,
                DistillLimits.MAX_FILE_BYTES + DISTILL_OUTPUT_GROWTH_BYTES
            )
            val tooLarge = snapshot.bytes.size > DistillLimits.MAX_FILE_BYTES
            NoteState.Success(
                title = title,
                content = snapshot.content,
                targetUri = uri.toString(),
                originalHash = snapshot.hash,
                distillUnavailableReason = if (tooLarge) DISTILL_TOO_LARGE_REASON else null
            )
        } catch (error: NoteFileTooLargeException) {
            displayFallback(
                contentResolver = contentResolver,
                title = title,
                uri = uri,
                reason = DISTILL_TOO_LARGE_REASON
            )
        } catch (error: InvalidNoteEncodingException) {
            displayFallback(
                contentResolver = contentResolver,
                title = title,
                uri = uri,
                reason = DISTILL_UNREADABLE_TEXT_REASON
            )
        }
    }

    /**
     * 蒸留できないノートを、表示だけはできるように読み直す。
     *
     * ここへ落ちてくるのは一番大きいノートなので読込にも上限がある。切り詰めたときは
     * 黙って先頭だけ見せるのではなく、蒸留できない理由と一緒にその旨を伝える
     * （この経路は理由を表示するので、別のUIの受け皿は要らない）。
     */
    private suspend fun displayFallback(
        contentResolver: ContentResolver,
        title: String,
        uri: Uri,
        reason: String
    ): NoteState.Success {
        val loaded = repository.readNoteForDisplay(contentResolver, uri)
        return NoteState.Success(
            title = title,
            content = loaded.text,
            targetUri = uri.toString(),
            distillUnavailableReason = if (loaded.isTruncated) {
                "$reason $DISPLAY_TRUNCATED_NOTICE"
            } else {
                reason
            }
        )
    }

    /**
     * 同一ノートの本文と基準ハッシュを更新する。読み直しだけを担当し、
     * 状態の差し替え（＝どのAI結果を捨てるか）は調停クラスが持つ。
     */
    private suspend fun reloadNoteBody(targetUri: String, expectedHash: String?): Boolean {
        val current = session.currentNote() ?: return false
        if (current.targetUri != targetUri) return false
        return try {
            val loaded = loadNoteForDistill(
                getApplication<Application>().contentResolver,
                current.title,
                // targetUri は元から Uri.toString() の文字列。Uri へ戻さず参照へ包む。
                DocumentRef(targetUri)
            )
            if (expectedHash != null && loaded.originalHash != expectedHash) return false
            if (!session.applyReloadedBody(targetUri, loaded)) return false
            noteScan.expireAfterBodyWrite()
            relatedNotesUseCase.clearCache()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
    }

    private fun fetchRelatedNotes(title: String, content: String) {
        relatedNotesJob?.cancel()
        relatedNotesJob = scope.launch {
            session.setRelatedNotesState(RelatedNotesState.Loading)

            // さがすタブ等、loadRandomNote を経由しない導線では未収集のことがあるため補填する
            if (cachedNotes.isEmpty()) {
                val uri = vaultLocation.uri
                if (uri != null) {
                    try {
                        collectAllNotesCached(getApplication<Application>().contentResolver, uri)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // 収集に失敗したら候補なしとして扱う（直後の空判定へ落ちる）
                    }
                }
            }
            if (cachedNotes.isEmpty()) {
                session.setRelatedNotesState(
                    RelatedNotesState.Success(relatedNotes = emptyList(), aiNotes = emptyList())
                )
                return@launch
            }

            val wikilinkTitles = repository.parseMeta(content).wikilinkTitles
            session.setWikilinkTitles(wikilinkTitles)
            val contentResolver = getApplication<Application>().contentResolver
            // 候補はスニペットとfront matterしか使わないので、先頭だけ読む。反証の一文も同じ口で読み直す。
            val readSnippet: suspend (DocumentRef) -> String =
                { ref -> repository.readNoteSnippet(contentResolver, ref.toDocumentUri()) }
            when (
                val result = relatedNotesUseCase.findRelated(
                    currentTitle = title,
                    currentContent = content,
                    allNotes = cachedNotes,
                    wikilinkTitles = wikilinkTitles,
                    readContent = readSnippet,
                    parseMeta = { repository.parseMeta(it) },
                    awaitDwell = session::awaitNoteDwell
                )
            ) {
                is RelatedNotesResult.Success -> session.completeRelatedNotes(
                    currentTitle = title,
                    currentContent = content,
                    relatedNotes = result.relatedNotes,
                    aiNotes = result.aiNotes,
                    readContent = readSnippet
                )
            }
        }
    }

    companion object {
        /**
         * 読書痕跡の書き出し専用スコープ。**プロセスと同じ寿命**。
         *
         * `viewModelScope` に載せると、タスクスワイプや Activity finish で
         * `onStop()` → `pauseReadingTrace()` の直後に `onCleared()` が走り、
         * IOへディスパッチされる前の保存がキャンセルされて訪問が失われる。
         * Activity も ViewModel も参照しないので、明示的なキャンセル契機は持たない。
         *
         * `Main.immediate` を土台にするのは `ReadingTraceController` の
         * スレッド規律（セッション状態はメインスレッドのみ）に合わせるため
         * （→ features/reflect_reading_trace.md 判断10）。
         */
        private val readingTraceWriteScope =
            CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

        /** 痕跡を読んで書き直す間の錠。[readingTraceWriteScope] の書き出しは画面の作り直しをまたぐので、錠も同じ寿命で持つ。 */
        private val readingTraceWriteMutex = Mutex()

        private const val DISTILL_OUTPUT_GROWTH_BYTES = DistillLimits.FINAL_SELECTION_LIMIT * 4
    }
}

/** 蒸留できない理由。上限のバイト数と文字コードの名前は画面に出さない（→ docs/dev/system/ui_copy.md §2 の3）。 */
internal const val DISTILL_TOO_LARGE_REASON = "大きすぎるので蒸留できません。"
internal const val DISTILL_UNREADABLE_TEXT_REASON = "文字を確かめられないので蒸留できません。"
internal const val DISPLAY_TRUNCATED_NOTICE = "大きすぎるので、初めの部分だけを出しています。"
