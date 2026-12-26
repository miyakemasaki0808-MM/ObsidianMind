package com.example.newproject

import com.example.newproject.domain.BacklinkCandidate
import com.example.newproject.domain.IndexedLink
import com.example.newproject.domain.IndexedLinkKind
import com.example.newproject.domain.NoteLinkIndex
import com.example.newproject.data.BacklinkLinks
import com.example.newproject.data.IndexedNoteRecord
import com.example.newproject.data.KnowledgeIndexSnapshot
import com.example.newproject.data.KnowledgeIndexStore
import com.example.newproject.ai.AiAvailability
import com.example.newproject.controller.NoteSessionCoordinator
import com.example.newproject.controller.NoteDwellGate
import com.example.newproject.controller.NoteReadGate
import com.example.newproject.model.state.SectionChatProblem
import com.example.newproject.controller.ReadingPauseReason
import com.example.newproject.domain.SectionBatchStatus
import com.example.newproject.domain.isBatchRunning
import com.example.newproject.domain.sectionBatchStatus
import com.example.newproject.controller.ReadingTraceController
import com.example.newproject.controller.SearchController
import com.example.newproject.data.DistillPersistence
import com.example.newproject.data.DistillRecoveryAssessment
import com.example.newproject.data.DistillRecoveryResolutionResult
import com.example.newproject.data.DistillWriteRequest
import com.example.newproject.data.DistillWriteResult
import com.example.newproject.model.BesideNote
import com.example.newproject.model.DocumentRef
import com.example.newproject.model.BookletEntry
import com.example.newproject.model.NoteFile
import com.example.newproject.model.NoteScanKind
import com.example.newproject.model.PublishedNoteScan
import com.example.newproject.model.RelatedNote
import com.example.newproject.model.HistoryEntry
import com.example.newproject.data.HistoryStore
import com.example.newproject.data.NoteFieldStore
import com.example.newproject.domain.noteFieldHint
import com.example.newproject.domain.noteFieldInputVersion
import com.example.newproject.model.NoteExcerpt
import com.example.newproject.domain.noteFieldPathKey
import com.example.newproject.model.NoteField
import com.example.newproject.model.NoteFieldClassification
import com.example.newproject.model.NoteFolder
import com.example.newproject.data.NoteRepository
import com.example.newproject.data.PendingDistillOriginal
import com.example.newproject.data.sha256Hex
import com.example.newproject.domain.SearchPickerUseCase
import com.example.newproject.domain.SummarizeUseCase
import com.example.newproject.model.state.BookletBundle
import com.example.newproject.model.state.WeaveState
import com.example.newproject.model.state.BookletState
import com.example.newproject.model.state.BacklinksState
import com.example.newproject.model.state.KnowledgeIndexProgress
import com.example.newproject.model.state.DistillState
import com.example.newproject.model.state.NoteState
import com.example.newproject.model.NoteLoadId
import com.example.newproject.model.NoteUiState
import com.example.newproject.model.NotePaperTone
import com.example.newproject.model.NoteUiStateStore
import com.example.newproject.model.state.MarginMemoState
import com.example.newproject.model.state.MarginMemoDraft
import com.example.newproject.model.state.MemoSaveStatus
import com.example.newproject.domain.summaryOf
import com.example.newproject.model.SectionRef
import com.example.newproject.model.state.ReadingTraceBackupState
import com.example.newproject.model.state.ReadingTraceCleanupState
import com.example.newproject.model.ReadingTrace
import com.example.newproject.data.ReadingTraceStore
import com.example.newproject.model.state.ReadingTraceCard
import com.example.newproject.model.state.RebuttalSentence
import com.example.newproject.model.ReadingVisit
import com.example.newproject.model.ReunionKind
import com.example.newproject.domain.ReunionSlot
import com.example.newproject.domain.reunionSlot
import com.example.newproject.model.state.RelatedNotesState
import com.example.newproject.model.state.SearchState
import com.example.newproject.model.state.TitleSearchState
import com.example.newproject.model.state.SectionChatState
import com.example.newproject.model.state.SectionSummary
import com.example.newproject.model.state.SideFace
import com.example.newproject.model.state.SideReadingState
import com.example.newproject.model.state.SummaryState
import com.example.newproject.model.Crystal
import com.example.newproject.model.CrystalSource
import com.example.newproject.model.state.CrystalLogState
import com.example.newproject.fakes.FakeAiClient
import com.example.newproject.fakes.InMemorySummaryCache
import com.example.newproject.fakes.InMemoryCrystalMaterials
import com.example.newproject.fakes.InMemoryCrystalStore
import android.net.Uri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.Job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier
import com.example.newproject.model.NoteExcerptLimits
import com.example.newproject.domain.buildNoteExcerpt
import com.example.newproject.ai.PromptBuilder
import com.example.newproject.model.CrystalMaterial
import com.example.newproject.model.CrystalMaterialLog
import kotlinx.coroutines.CoroutineDispatcher
import kotlin.coroutines.CoroutineContext
import com.example.newproject.domain.markdown.buildNoteSectionModel

/**
 * Vault切替・ノート切替の一斉初期化を固定する。
 *
 * この調停は「リセット漏れ→旧状態の残留」という最も再発しやすいバグの発生源だが、
 * [NoteViewModel] は `Uri` / `SharedPreferences` / `ContentResolver` に依存するため
 * 素のJVMテストではインスタンスを作れず、410件のテストが1件も通っていなかった。
 * Android APIを呼ばない [NoteSessionCoordinator] へ調停を出したことで、ここが検証できる。
 *
 * テストは3層で見る。
 *  - **状態変換の網羅**（[NoteUiStateStore.beginNoteLoad] /
 *    [NoteUiStateStore.resetVaultScoped]）:
 *    全フィールドを埋めた状態から、何が消えて何が残るかをリフレクションで漏れなく突き合わせる。
 *    フィールドを足してリセット登録を忘れたら落ちる。
 *  - **調停の結線**: 7 Controller すべてのUI状態を非初期状態にしてから切替を通す。
 *    UI状態の一括リセットと重複して観測できない内部状態（Searchのキャッシュ／Job）は、
 *    実物Controllerへテスト用の値を直接積んで個別に確認する。
 *  - **ジョブ停止**: 走行中のAI生成を止めずに切り替えると旧結果が後着することの確認。
 *    状態リセットだけでは防げないので、対になっていること自体をここで担保する。
 */
@OptIn(ExperimentalCoroutinesApi::class)
class NoteSessionCoordinatorTest {

    // ── 状態変換の網羅 ──────────────────────────────────────────────────────

    /**
     * 状態変換 [NoteUiStateStore.resetVaultScoped] が落とさないフィールド。
     * **ここに無いフィールドは必ず初期値へ戻る。**
     *
     * 新しい状態を [NoteUiState] へ足してリセット登録を忘れると、下のテストが
     * 「初期値へ戻っていない」で落ちる。意図して残す場合だけ、理由を添えてここへ足す。
     */
    private val survivesVaultChangeTransform = mapOf(
        // 選択済みであることそのもの（切替先を選んだ直後なので true）
        "vaultSelected" to true,
        // 切替直後に loadRandomNote が走って差し替わるため、ここで落とすと画面が点滅する
        "noteState" to NoteState.Success(title = "旧ノート", content = "本文"),
        "wikilinkTitles" to setOf("旧リンク"),
        // ノートの表示の番号は戻さない。戻すと、Vault をまたいで同じ番号が出て、前の表示の画面の状態を今のものと取り違える。
        "noteLoadId" to NoteLoadId(issuer = 3L, count = 7L),
        // 蒸留は**状態変換ではなくController側が落とす**。
        // 復旧待ち（RecoveryRequired）だけは残す判断があるため
        // DistillController.cancelForNoteChange() が持つ。
        // ここで二重に落とすと、その判断が状態変換側にも分裂する。
        // 実際に Idle へ戻ることは下の結線テストで確かめている。
        "distillState" to DistillState.Saved(sourceTitle = "旧ノート", changedCount = 3)
    )

    /**
     * **起動復元でも保存済みの分野を読む（P2-1）。**
     *
     * 読込は `onVaultChanged` にしかなく、**保存が効くのはVaultを選び直した経路だけ**だった。
     * 通常の再起動では確定の色が戻らず、本文を開くたびに生成し直していた。
     * **入口が2つある機能は、後から足したほうを取り残す**（→ lessons.md L14）。
     */
    @Test
    fun `起動復元でも保存済みの分野を読む`() = runTest {
        val env = Env(this)
        env.noteFields.save(
            "vault-a",
            noteFieldPathKey("技術/Flow.md"),
            NoteFieldClassification.Confirmed(NoteField.Technical, inputVersion = "v1")
        )
        val coordinator = env.coordinator()

        coordinator.onVaultRestored()

        assertEquals("起動復元でも1回読む", 1, env.noteFields.loads)
    }

    /**
     * **復元した確定が索引Bへも届く（P2-5 の配線）。**
     *
     * 索引Bを永続しないという判断は、復元時に作り直すことで成立している。
     * **Controller に作り直す口があっても、Coordinator が呼ばなければ意味が無い** —
     * ここが落ちると、移動先を開いたときに保存済みの結果を使わず生成し直す。
     */
    @Test
    fun `起動復元で読んだ確定は索引Bへも届く`() = runTest {
        val env = Env(this)
        val content = "Kotlin の Flow について"
        val hint = noteFieldHint("技術/A.md")
        val inputVersion = noteFieldInputVersion("A.md", NoteExcerpt(content, isAbridged = false), hint)
        env.noteFields.save(
            "vault-a",
            noteFieldPathKey("技術/A.md"),
            NoteFieldClassification.Confirmed(NoteField.Technical, inputVersion)
        )
        val coordinator = env.coordinator()
        coordinator.onVaultRestored()

        // **保存されているのとは別のパス**（移動先）を開く。**ファイル名・本文・ヒントは同じ。**
        coordinator.classifyNoteField(DocumentRef("content://note/2"), content, "技術/古い/A.md")
        advanceUntilIdle()

        assertEquals("索引Bから復元できるので生成しない", 0, env.ai.generateCalls)
        assertEquals(
            NoteField.Technical,
            (coordinator.uiState.value.noteFields[DocumentRef("content://note/2")]
                as NoteFieldClassification.Confirmed).field
        )
    }

    /** 走査へ復元が届く。**読んだだけで索引Aへ入らなければ、色は出ない。** */
    @Test
    fun `起動復元で読んだ確定が走査で索引へ入る`() = runTest {
        val env = Env(this)
        val stored = NoteFieldClassification.Confirmed(NoteField.Technical, inputVersion = "v1")
        env.noteFields.save("vault-a", noteFieldPathKey("料理/カレー.md"), stored)
        val coordinator = env.coordinator()

        coordinator.onVaultRestored()
        coordinator.indexNoteFields(
            listOf(
                NoteFile(
                    name = "カレー.md",
                    ref = DocumentRef("content://note/1"),
                    vaultRelativePath = "料理/カレー.md"
                )
            )
        )

        assertEquals(
            "ヒントは Living だが、復元した確定が勝つ",
            stored,
            coordinator.uiState.value.noteFields[DocumentRef("content://note/1")]
        )
    }

    /**
     * **開いて失効を確認したノートは、次の走査でも旧確定へ戻らない（P2-1 の配線）。**
     *
     * Controller が復元材料から外しても、**Coordinator が走査へ永続をそのまま渡していれば戻る。**
     * 索引Aへ書くのは Coordinator なので、ここを通さないと配線が検査されない。
     */
    @Test
    fun `失効を確認したノートは再走査で旧確定へ戻らない`() = runTest {
        val env = Env(this)
        env.ai.availability = AiAvailability.NeedsDownload
        env.noteFields.save(
            "vault-a",
            noteFieldPathKey("料理/カレー.md"),
            NoteFieldClassification.Confirmed(NoteField.Creative, inputVersion = "旧い版")
        )
        val coordinator = env.coordinator()
        val note = NoteFile(
            name = "カレー.md",
            ref = DocumentRef("content://note/1"),
            vaultRelativePath = "料理/カレー.md"
        )
        coordinator.onVaultRestored()
        coordinator.indexNoteFields(listOf(note))

        // 本文が変わっているので降格する（モデルが無いので生成はしない）。
        coordinator.classifyNoteField(note.ref, "新しい本文", "料理/カレー.md")
        advanceUntilIdle()

        // TTL失効後の再走査。
        coordinator.indexNoteFields(listOf(note))

        assertEquals(
            "失効を確認済みなので、ヒントの暫定のまま",
            NoteFieldClassification.Provisional(NoteField.Living),
            coordinator.uiState.value.noteFields[note.ref]
        )
    }

    /**
     * **リセット検査の入力そのものを検査する。**
     *
     * [assertEachFieldReset] はリフレクションで全欄を見るが、**入力（[fullyPopulatedState]）は
     * 手で書いている**。欄を足して入力へ登録し忘れると、その欄については
     * 「初期値が初期値へ戻ったこと」しか見なくなり、**検査は緑のまま何も見ていない状態になる**。
     * リセットの登録を丸ごと落としても落ちない（→ [lessons L46](../../../../../../../docs/dev/lessons.md)）。
     *
     * リセット漏れそのものは下の2件が見るので、ここが見るのは「入力が全欄を埋めているか」だけ。
     */
    @Test
    fun `リセット検査の入力は全フィールドが初期値と異なる`() {
        val populated = fullyPopulatedState()
        val defaults = NoteUiState()
        val unregistered = NoteUiState::class.java.declaredFields
            .filterNot { it.isSynthetic || Modifier.isStatic(it.modifiers) }
            .onEach { it.isAccessible = true }
            .filter { it.get(populated) == it.get(defaults) }
            .map { it.name }

        assertEquals(
            "fullyPopulatedState() に登録されていない欄がある" +
                "（この欄についてはリセット検査が何も見ていない）",
            emptyList<String>(),
            unregistered
        )
    }

    @Test
    fun `Vault切替の状態リセットに登録漏れが無い`() {
        val store = NoteUiStateStore(fullyPopulatedState())
        store.resetVaultScoped()
        val reset = store.value

        assertEachFieldReset(actual = reset, survivors = survivesVaultChangeTransform)
    }

    @Test
    fun `ノート切替ではVault単位の状態が残る`() {
        val store = NoteUiStateStore(fullyPopulatedState())
        store.beginNoteLoad()
        val reset = store.value

        // さがすタブのスコープはノートと無関係なので、
        // ノートを開き直しただけで消えてはいけない（A案で分けた二層の担保）。
        assertEquals(1, reset.folders.size)
        assertEquals("下書き", reset.selectedFolder?.name)
        assertTrue(reset.searchState is SearchState.Success)
        assertEquals("列挙できませんでした", reset.foldersError)
        assertEquals(1, reset.todayHistory.size)
        // 痕跡の整理・退避もVault単位。書き出しの結果がノートを開き直すたびに
        // 消えると、何件書き出せたのかを確かめる前に流れてしまう。
        assertTrue(reset.readingTraceCleanupState is ReadingTraceCleanupState.Success)
        assertTrue(reset.readingTraceBackupState is ReadingTraceBackupState.Exported)
        // 冊子もVault単位。**ここが消えると「これを読む」で渡って戻る道が切れる**
        // （戻れば同じ10枚が残る、が冊子の目的そのもの）。
        assertTrue(reset.bookletState is BookletState.Open)
        // 結晶の一覧もVault単位。ノートを切り替えただけで一覧が消えるのは誤り。
        assertTrue(reset.crystalLog is CrystalLogState.Loaded)
        // できたばかりの印も一覧と同じ寿命。ノートを移ってから一覧を開いた人にも、できた瞬間を見せる。
        assertEquals(setOf("1.json"), reset.crystalJustFormed)

        // ノート単位はすべて消える
        assertTrue(reset.summaryState is SummaryState.Idle)
        assertTrue(reset.relatedNotesState is RelatedNotesState.Idle)
        assertTrue(reset.marginMemoState is MarginMemoState.Idle)
        // **シートの可視も落ちること。** 落とさないと、切替後に
        // 前のノートのメモを載せたシートが開いたまま残る。
        assertEquals(false, reset.isMarginMemoSheetVisible)
        assertEquals(SectionChatState(), reset.sectionChat)
        // 右で眺めていたノート。残すと、次のノートのペインに前のノートの関連が開いたまま出る。
        assertEquals(SideReadingState.Idle, reset.sideReading)
        assertNull(reset.readingTraceCard)
        // 残すと、次のノートの関連タブに前のノートと食い違う文が出る。
        assertNull(reset.rebuttalSentence)
        // 残すと、次のノートのペインに前のノートへのリンクが出る。
        assertEquals(BacklinksState.Idle, reset.backlinks)
        assertEquals(NotePaperTone.Fresh, reset.notePaperTone)
        // 索引の進み具合は Vault 単位。ノートを開き直しただけで「作っています」が消えるのは誤り。
        assertEquals(KnowledgeIndexProgress.Building(1, 2), reset.knowledgeIndexProgress)
    }

    // ── 調停の結線 ─────────────────────────────────────────────────────────

    /**
     * **全Controllerを非初期状態にしてから** Vault を切り替える。
     *
     * 状態変換だけでは落ちない `distillState`（DistillController）を含めているので、
     * その後始末を [NoteSessionCoordinator.onVaultChanged] から消すと落ちる。
     */
    @Test
    fun `Vault切替で全Controller の状態が一斉に初期化される`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator(initialState = fullyPopulatedState())

        assertAllControllersDirty(coordinator.uiState.value)

        coordinator.onVaultChanged()
        advanceUntilIdle()

        // Vault切替後に残ってよいのは、直後の loadRandomNote で
        // 差し替わる表示中ノートだけ。
        assertEachFieldReset(
            actual = coordinator.uiState.value,
            survivors = mapOf(
                "vaultSelected" to true,
                "noteState" to NoteState.Success(title = "旧ノート", content = "本文"),
                "wikilinkTitles" to setOf("旧リンク"),
                "noteLoadId" to NoteLoadId(issuer = 3L, count = 7L)
            )
        )
        // 旧VaultのURIは新Vaultで開けないので履歴の永続化ごと捨てる
        assertEquals(1, env.history.clearCount)
    }

    /**
     * ノート切替は「ジョブ停止」と「状態リセット」が必ず対になる。
     * 呼び出し側で2手に分けると片方だけ消しても動いてしまうため、
     * 調停クラスの [NoteSessionCoordinator.onNoteChanged] 1手に閉じてある。
     */
    @Test
    fun `ノート切替でノート単位だけが初期化されVault単位は残る`() = runTest {
        val env = Env(this)
        var hostCancelCount = 0
        val coordinator = env.coordinator(
            initialState = fullyPopulatedState(),
            cancelHostJobs = { hostCancelCount++ }
        )

        assertAllControllersDirty(coordinator.uiState.value)

        coordinator.onNoteChanged()
        advanceUntilIdle()

        val state = coordinator.uiState.value
        // ノート単位はすべて消えて、次の読込中になる
        assertTrue(state.noteState is NoteState.Loading)
        assertTrue(state.summaryState is SummaryState.Idle)
        assertTrue(state.relatedNotesState is RelatedNotesState.Idle)
        assertTrue(state.marginMemoState is MarginMemoState.Idle)
        assertEquals(false, state.isMarginMemoSheetVisible)
        assertTrue(state.distillState is DistillState.Idle)
        assertEquals(SectionChatState(), state.sectionChat)
        assertEquals(SideReadingState.Idle, state.sideReading)
        assertNull(state.readingTraceCard)
        assertNull(state.rebuttalSentence)
        assertEquals(BacklinksState.Idle, state.backlinks)
        // 窓口が持つノート単位ジョブ（ノート読込・関連ノート）も同じ契約から止まる
        assertEquals(1, hostCancelCount)

        // Vault単位は巻き込まない（さがすタブのスコープ）
        assertEquals(1, state.folders.size)
        assertEquals("下書き", state.selectedFolder?.name)
        assertTrue(state.searchState is SearchState.Success)
        assertEquals(1, state.todayHistory.size)
        assertTrue(state.crystalLog is CrystalLogState.Loaded)
        assertEquals(setOf("1.json"), state.crystalJustFormed)
    }

    /**
     * 走査キャッシュの破棄は**実際に走査させて**確認する。
     *
     * 以前はここも `ContentResolver` を作れず、実物Controllerの private フィールドへ
     * 型消去で番兵を積んでいた。[FakeVaultBrowser]（N-7 段階7）で本来の経路を
     * 通せるようになったので、番兵をやめて回数で見る。
     */
    @Test
    fun `Vault切替でExploreが開いたときに受け取った一覧を捨てる`() = runTest {
        val env = Env(this)
        env.vault.handle = FakeVaultHandle()
        val coordinator = env.coordinator()
        coordinator.openExplore { listOf(noteFile("a.md")) }
        advanceUntilIdle()

        coordinator.onVaultChanged()
        coordinator.searchTitle("a")

        assertTrue("旧Vaultの一覧で照らした", coordinator.uiState.value.titleSearch is TitleSearchState.Scanning)
    }

    /**
     * Jobの停止だけは番兵が残る。走行中のJobを外から観測する手段が無く、
     * 「停止された」は private フィールドの状態でしか確かめられないため。
     *
     * private名への依存はあるが、名前変更でテストが落ちる方が、後始末が無検証になるより安全。
     */
    @Test
    fun `Vault切替でSearchの2種類のJobが停止される`() {
        val coordinator = Env(TestScope()).coordinator()
        val search: Any = privateField(coordinator, "search")
        val searchJob = Job()
        val foldersJob = Job()
        setPrivateField(search, "searchJob", searchJob)
        setPrivateField(search, "foldersJob", foldersJob)

        coordinator.onVaultChanged()

        assertTrue(searchJob.isCancelled)
        assertTrue(foldersJob.isCancelled)
        assertNull(privateField<Job?>(search, "searchJob"))
        assertNull(privateField<Job?>(search, "foldersJob"))
    }

    // ── ジョブ停止（状態リセットだけでは防げない後着）────────────────────────

    /**
     * 走行中のAI生成を抱えたままノートを切り替える。
     *
     * 状態リセットは切替の瞬間に効くだけなので、ジョブが生きていると
     * **リセットの後から**旧ノートの結果が書き戻される。
     * [NoteSessionCoordinator.cancelNoteScopedJobs] のどれか1行を消すと、
     * ここが「Idleのはずが Success」で落ちる。
     */
    @Test
    fun `ノート切替後に旧ノートのAI結果が後着しない`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()

        // 本文を出してから要約を始める。**出さないと要約は門番の手前で待ったまま**で、
        // 生成が走行中の状態を作れない（→ 下の「自動生成の門番」）。
        coordinator.setNoteState(successNote("Aの本文"))
        coordinator.fetchSummary("ノートA", "Aの本文")
        advanceUntilIdle()
        // 部分要約は今の解析から本文を引くので、解析の後に頼む。見出しの無いノートは全体が1つの節。
        coordinator.requestSectionSummary(SectionRef(title = null))
        advanceUntilIdle()

        // まだ生成は返っていない
        assertTrue("要約の生成が走っていない", env.ai.prompts.any { "Aの本文" in it })
        assertTrue(coordinator.uiState.value.summaryState is SummaryState.Loading)
        assertTrue("部分要約が走っていない", coordinator.uiState.value.sectionChat.summaries.single().isSummaryLoading)

        coordinator.onNoteChanged()
        advanceUntilIdle()

        // 切替後に生成が返ってきても、新しいノートの画面には書き戻らない
        env.ai.completeAll("生成結果")
        advanceUntilIdle()

        val state = coordinator.uiState.value
        assertTrue(state.summaryState is SummaryState.Idle)
        assertTrue(state.marginMemoState is MarginMemoState.Idle)
        assertEquals(false, state.isMarginMemoSheetVisible)
        assertEquals(SectionChatState(), state.sectionChat)
    }

    /**
     * 関連ノートの結果を出す1手で、反証の一文の選定が始まる（→ features/rebuttal_sentence.md §7）。
     * 結果だけ出して選定を始め忘れる経路を作らない。
     */
    @Test
    fun `関連ノートの完了から反証の一文が始まる`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        coordinator.startRebuttal()
        advanceUntilIdle()

        assertTrue(coordinator.uiState.value.relatedNotesState is RelatedNotesState.Success)
        assertTrue("反証の選定が始まっていない", env.ai.prompts.any { "X01 | $REBUTTAL_CLAIM" in it })

        env.ai.completeAll("X01")
        advanceUntilIdle()

        assertEquals(RebuttalSentence(REBUTTAL_CLAIM, SIDE_NOTE), coordinator.uiState.value.rebuttalSentence)
    }

    /**
     * 実物の Controller の選定が、ノート切替の契約から止まる。
     * 状態リセットだけでは、生きているジョブが**リセットの後から**旧ノートの一文を書き戻す。
     * `cancelNoteScopedJobs()` から外すとここが落ちる。
     */
    @Test
    fun `ノート切替後に旧ノートの反証の一文が後着しない`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        coordinator.startRebuttal()
        advanceUntilIdle()
        assertTrue("反証の選定が始まっていない", env.ai.prompts.any { "X01 | $REBUTTAL_CLAIM" in it })

        coordinator.onNoteChanged()
        advanceUntilIdle()
        env.ai.completeAll("X01")
        advanceUntilIdle()

        assertNull(coordinator.uiState.value.rebuttalSentence)
    }

    private fun NoteSessionCoordinator.startRebuttal() {
        // 本文を出してから始める。出さないと選定は門番の手前で待ったままになる。
        setNoteState(successNote(REBUTTAL_CURRENT))
        completeRelatedNotes(
            currentTitle = "睡眠について",
            currentContent = REBUTTAL_CURRENT,
            relatedNotes = listOf(SIDE_NOTE),
            aiNotes = emptyList(),
            readContent = { REBUTTAL_CLAIM }
        )
    }

    /**
     * セクションモデルは `NoteUiState` の外にあるため、リフレクションによる
     * 「リセット漏れ検査」の網に掛からない。切替で消えることを個別に固定する。
     */
    @Test
    fun `ノート切替でセクションモデルが破棄される`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()

        coordinator.setNoteState(successNote("# 見出し\n\n本文"))
        advanceUntilIdle()
        assertNotNull(coordinator.sectionModel.value)

        coordinator.onNoteChanged()

        assertNull(coordinator.sectionModel.value)
    }

    /** 本文が変わる2経路のうち、蒸留の差し替え側で解析し直しを落としていないこと。 */
    @Test
    fun `蒸留の本文差し替えでセクションモデルが作り直される`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()

        coordinator.setNoteState(successNote("# 蒸留前\n\n本文"))
        advanceUntilIdle()
        assertEquals(listOf("蒸留前"), coordinator.sectionModel.value?.sections?.map { it.title })

        val applied = coordinator.applyReloadedBody(
            targetUri = TARGET_URI,
            loaded = successNote("# 蒸留後\n\n**本文**")
        )
        advanceUntilIdle()

        assertTrue(applied)
        assertEquals(listOf("蒸留後"), coordinator.sectionModel.value?.sections?.map { it.title })
    }

    /** Success 以外へ遷移したら、直前のノートのブロックを残さない。 */
    @Test
    fun `ノートの読込に失敗するとセクションモデルが消える`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()

        coordinator.setNoteState(successNote("# 見出し\n\n本文"))
        advanceUntilIdle()
        assertNotNull(coordinator.sectionModel.value)

        coordinator.setNoteState(NoteState.Error("読み込めません"))

        assertNull(coordinator.sectionModel.value)
    }

    /**
     * Vault切替では、記録中の読書セッションを**記録せずに**捨てる。
     * 捨て損なうと、旧ノートの痕跡が切替後のVaultへ書き込まれる（C案で塞いだ経路）。
     */
    @Test
    fun `Vault切替で記録中の読書セッションが捨てられる`() = runTest {
        val clock = TestClock()
        val env = Env(this, clock)
        val coordinator = env.coordinator()

        coordinator.startReadingTrace("習慣について", "ideas/habit.md", "doc-1")
        coordinator.reportReadingProgress(
            blockIndex = 3,
            blockFraction = 1f,
            totalBlocks = 10,
            sectionTitle = "導入"
        )
        // 訪問として記録される条件（10秒以上）を満たしておく
        clock.advance(10_000L)

        coordinator.onVaultChanged()
        advanceUntilIdle()

        assertEquals(emptyList<ReadingTrace>(), env.trace.saved)
    }

    /**
     * **画面側のスコープがキャンセルされても、訪問は書き出される。**
     *
     * タスクスワイプでは `onStop()` → 背面化の直後に `onCleared()` が走る。訪問の書き出しが
     * 画面側のスコープに載っていると、IOへディスパッチされる前にキャンセルされて確定済みの訪問が消える。
     * 見るのは配線で、[ReadingTraceController] へ渡すのが `persistScope` であること。
     */
    @Test
    fun `画面側のスコープがキャンセルされても訪問は書き出される`() = runTest {
        val clock = TestClock()
        val env = Env(this, clock)
        val uiScope = CoroutineScope(StandardTestDispatcher(testScheduler))
        val coordinator = env.coordinator(uiScope = uiScope)

        coordinator.startReadingTrace("習慣について", "ideas/habit.md", null)
        coordinator.reportReadingProgress(
            blockIndex = 1,
            blockFraction = 1f,
            totalBlocks = 10,
            sectionTitle = null
        )
        clock.advance(10_000L)
        coordinator.pauseReadingTrace(ReadingPauseReason.AppBackground)
        // 書き出しがIOへ渡る前に ViewModel が畳まれる
        uiScope.cancel()
        advanceUntilIdle()

        assertEquals(1, env.trace.saved.size)
    }

    /**
     * **並べた相手の時間は、調停側の単調な時計で数え、背面の止め方も同じ口から届く**（→ features/desk_memory.md §5）。
     * 時計を渡し忘れると、仮想時間を進めても実時間でしか数えず、30秒並べても訪問に載らない。
     */
    @Test
    fun `並べた相手は調停側の単調な時計で数え、冊子の間は数えない`() = runTest {
        val clock = TestClock()
        val env = Env(this, clock)
        val coordinator = env.coordinator()

        coordinator.startReadingTrace("習慣について", "ideas/habit.md", "doc-1")
        coordinator.reportReadingProgress(blockIndex = 1, blockFraction = 1f, totalBlocks = 10, sectionTitle = null)
        coordinator.reportBesideShown("refs/a.md", "A")
        clock.advance(20_000L)
        advanceTimeBy(20_000L)
        coordinator.pauseReadingTrace(ReadingPauseReason.Booklet)
        advanceTimeBy(60_000L)
        coordinator.resumeReadingTrace(ReadingPauseReason.Booklet)
        coordinator.pauseReadingTrace(ReadingPauseReason.AppBackground)
        advanceUntilIdle()
        assertNull("冊子の間を数えた", env.trace.saved.last().visits.single().beside)

        coordinator.resumeReadingTrace(ReadingPauseReason.AppBackground)
        clock.advance(10_000L)
        advanceTimeBy(10_000L)
        coordinator.pauseReadingTrace(ReadingPauseReason.AppBackground)
        advanceUntilIdle()

        assertEquals(BesideNote("refs/a.md", "A"), env.trace.saved.last().visits.single().beside)
    }

    /**
     * 通常のノート切替では、離れるノートの読書セッションを捨てずに確定保存する。
     * Vault切替の [ReadingTraceController.discard] とは逆の契約なので別々に固定する。
     */
    @Test
    fun `ノート切替で離れるノートの読書痕跡が保存される`() = runTest {
        val clock = TestClock()
        val env = Env(this, clock)
        val coordinator = env.coordinator()

        coordinator.startReadingTrace("習慣について", "ideas/habit.md", "doc-1")
        coordinator.reportReadingProgress(
            blockIndex = 3,
            blockFraction = 1f,
            totalBlocks = 10,
            sectionTitle = "導入"
        )
        clock.advance(10_000L)

        coordinator.onNoteChanged()
        advanceUntilIdle()

        assertEquals(1, env.trace.saved.size)
        assertEquals("ideas/habit.md", env.trace.saved.single().vaultRelativePath)
    }

    /**
     * **初めて読んだノートを離れてすぐ同じノートを引くと、1回目の再会でカードが出る。**
     *
     * 離れた訪問の保存は `persistScope` で後から走る。再会の照合がそれより先に痕跡を読むと
     * 「痕跡なし」で終わり、その再会ではカードが出ない（実機では2回目に引いたときに出た）。
     * 並びは本番の Rediscover と同じ — 切替（離れた訪問の保存が始まる）→ 本文 → 照合。
     */
    @Test
    fun `初読直後に同じノートを引くと、1回目の再会でカードが出る`() = runTest {
        val clock = TestClock()
        val env = Env(this, clock)
        val coordinator = env.coordinator()

        coordinator.startReadingTrace("習慣について", "ideas/habit.md", "doc-1")
        coordinator.reportReadingProgress(blockIndex = 3, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(10_000L)

        coordinator.onNoteChanged()
        coordinator.setNoteState(successNote(PLAIN))
        coordinator.revealReadingTrace("ideas/habit.md", content = PLAIN)
        runCurrent()
        advanceTimeBy(NoteDwellGate.DWELL_MILLIS - 1)
        runCurrent()

        val card = coordinator.uiState.value.readingTraceCard
        assertTrue("保存前の痕跡を読んで、1回目の再会でカードが出ていない", card != null)
        assertEquals(1, card!!.visitCount)
        coordinator.onNoteChanged()
    }

    // ── 自動生成の門番（→ background_ai_ux.md §7）──────────────────────────
    // 門番そのものの規則は NoteDwellGateTest が見る。ここは**本番と同じ入口から**、
    // 自動で走る生成すべてに門番が配られていることと、切替の両方向を見る。

    /**
     * **留まる前に離れる。** 開いた瞬間に始まる自動の生成（要約・分野判定・再会カードの要約・
     * 関連ノートのAI推薦）が、1本も Nano を呼ばない。AIを呼ばずに出せるものは出ている。
     *
     * どれか1つに門番を配り忘れると、生成回数が0でなくなって落ちる。
     */
    @Test
    fun `留まる前にノートを切り替えると自動の生成は1回も呼ばれない`() = runTest {
        val env = Env(this)
        env.trace.put(traceNeedingSummary())
        val coordinator = env.coordinator()
        var relatedPassed = false

        coordinator.setNoteState(successNote("Kotlin の Flow について"))
        coordinator.revealReadingTrace("ideas/habit.md", content = "")
        coordinator.fetchSummary("ノートA", "Kotlin の Flow について")
        coordinator.classifyNoteField(DocumentRef(TARGET_URI), "Kotlin の Flow について", "技術/A.md")
        backgroundScope.launch {
            coordinator.awaitNoteDwell()
            relatedPassed = true
        }
        advance(NoteDwellGate.DWELL_MILLIS - 1)

        assertEquals("留まる前に Nano を呼んでいる", 0, env.ai.generateCalls)
        assertTrue(coordinator.uiState.value.summaryState is SummaryState.Loading)
        assertTrue(
            "生の再会カードまで門番で待たされている",
            coordinator.uiState.value.readingTraceCard?.isSummaryLoading == true
        )

        coordinator.onNoteChanged()
        advanceUntilIdle()

        assertEquals("離れたノートのために Nano を呼んでいる", 0, env.ai.generateCalls)
        assertFalse("関連ノートの門番が離れた後に開いている", relatedPassed)
    }

    /**
     * **留まった後に離れる。** 走り始めた生成の結果は次のノートへ書かず、
     * 次のノートは**開いた門を引き継がずに**留まり直すまで待つ。
     */
    @Test
    fun `留まった後に切り替えると次のノートは留まり直すまで生成しない`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()

        coordinator.setNoteState(successNote("Aの本文"))
        coordinator.fetchSummary("ノートA", "Aの本文")
        advance(NoteDwellGate.DWELL_MILLIS)
        assertEquals("留まったのに生成が始まらない", 1, env.ai.generateCalls)

        coordinator.onNoteChanged()
        coordinator.setNoteState(successNote("Bの本文"))
        coordinator.fetchSummary("ノートB", "Bの本文")
        advance(NoteDwellGate.DWELL_MILLIS - 1)
        assertEquals("前のノートで開いた門を引き継いでいる", 1, env.ai.generateCalls)

        // 旧ノートの生成が遅れて返っても、Bの要約欄には書かない。
        env.ai.completeAll("Aの要約")
        runCurrent()
        assertTrue(coordinator.uiState.value.summaryState is SummaryState.Loading)

        advance(1)
        assertEquals(2, env.ai.generateCalls)
        assertTrue("Bの本文で生成していない", "Bの本文" in env.ai.lastPrompt.orEmpty())
        // 保留した生成を返して、テストの終わりに走行中のジョブを残さない。
        env.ai.completeAll("Bの要約")
        advanceUntilIdle()
    }

    /** **保存済みの要約は門番の手前で出る。** 待たせると、開き直したノートの要約まで数秒遅れる。 */
    @Test
    fun `保存済みの要約は留まるのを待たずに出る`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        coordinator.setNoteState(successNote("本文"))
        coordinator.fetchSummary("ノート", "本文")
        advanceUntilIdle()
        env.ai.completeAll("保存される要約")
        advanceUntilIdle()

        coordinator.onNoteChanged()
        coordinator.setNoteState(successNote("本文"))
        coordinator.fetchSummary("ノート", "本文")
        runCurrent()

        assertEquals(SummaryState.Success("保存される要約"), coordinator.uiState.value.summaryState)
        assertEquals(1, env.ai.generateCalls)
    }

    /**
     * **冊子を見ている間は数えない。** 冊子から開いてすぐ戻ったノートに、
     * 冊子をめくっている間に Nano を使わない。止める合図は読書痕跡と同じ入口から来る。
     */
    @Test
    fun `冊子を見ている間は自動の生成を始めない`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        coordinator.setNoteState(successNote("本文"))
        coordinator.fetchSummary("ノート", "本文")

        coordinator.pauseReadingTrace(ReadingPauseReason.Booklet)
        advance(NoteDwellGate.DWELL_MILLIS * 10)
        assertEquals("冊子を見ている間に生成している", 0, env.ai.generateCalls)

        coordinator.resumeReadingTrace(ReadingPauseReason.Booklet)
        advance(NoteDwellGate.DWELL_MILLIS)
        assertEquals(1, env.ai.generateCalls)
        env.ai.completeAll("要約")
        advanceUntilIdle()
    }

    /** 最後の訪問で末尾まで読んだ痕跡。枠は問いか、ノートの要約になる。 */
    private fun finishedTrace() = ReadingTrace(
        vaultRelativePath = "ideas/habit.md",
        noteTitle = "習慣について",
        documentId = "doc-1",
        visits = listOf(
            ReadingVisit(atEpochMillis = 1L, progressPercent = 40, deepestSectionTitle = "導入"),
            ReadingVisit(atEpochMillis = 2L, progressPercent = 100, deepestSectionTitle = "結論")
        ),
        totalVisitCount = 2
    )

    /** 再会カードが前後の要約を作る痕跡（最後の訪問が途中まで）。 */
    private fun traceNeedingSummary() = ReadingTrace(
        vaultRelativePath = "ideas/habit.md",
        noteTitle = "習慣について",
        documentId = "doc-1",
        visits = listOf(
            ReadingVisit(atEpochMillis = 1L, progressPercent = 40, deepestSectionTitle = "導入"),
            ReadingVisit(atEpochMillis = 2L, progressPercent = 80, deepestSectionTitle = "結論")
        ),
        totalVisitCount = 2
    )

    /** 指定時間ちょうどに予定された処理まで流す。 */
    private fun TestScope.advance(millis: Long) {
        advanceTimeBy(millis)
        runCurrent()
    }

    /**
     * ノート切替では、走行中の痕跡照合も止める。
     * 止め損なうと、**リセットの後から**旧ノートの「前回のあなた」カードが出る。
     */
    @Test
    fun `ノート切替後に旧ノートの再会カードが後着しない`() = runTest {
        val env = Env(this)
        env.trace.put(
            ReadingTrace(
                vaultRelativePath = "ideas/habit.md",
                noteTitle = "習慣について",
                documentId = "doc-1",
                visits = listOf(
                    ReadingVisit(atEpochMillis = 1L, progressPercent = 40, deepestSectionTitle = "導入")
                ),
                totalVisitCount = 2
            )
        )
        val coordinator = env.coordinator()

        // 照合はIOディスパッチャへ渡った時点で待たされる（まだカードは出ていない）
        coordinator.revealReadingTrace("ideas/habit.md", content = "")
        assertNull(coordinator.uiState.value.readingTraceCard)

        coordinator.onNoteChanged()
        advanceUntilIdle()

        assertNull(coordinator.uiState.value.readingTraceCard)
    }

    // ── 再会カードの枠（→ features/reunion_card.md 判断6）──────────────────────

    /**
     * **要約が後から届く方向。** 枠はカードと要約の2つから決まる（→ lessons L56）。
     * 前のノートの要約が次のノートの要約の欄へ入ると、次のノートのカードに前のノートの1文が出る。
     */
    @Test
    fun `前のノートの要約が後から届いても、次のノートのカードには出ない`() = runTest {
        val env = Env(this)
        env.trace.put(finishedTrace())
        val coordinator = env.coordinator()

        coordinator.setNoteState(successNote(PLAIN))
        coordinator.revealReadingTrace("ideas/habit.md", content = PLAIN)
        coordinator.fetchSummary("ノートA", PLAIN)
        advance(NoteDwellGate.DWELL_MILLIS)
        coordinator.onNoteChanged()

        coordinator.setNoteState(successNote(PLAIN))
        coordinator.revealReadingTrace("ideas/habit.md", content = PLAIN)
        coordinator.fetchSummary("ノートB", PLAIN)
        env.ai.completeAll("Aの要約。")
        advanceUntilIdle()

        val state = coordinator.uiState.value
        assertEquals(ReunionSlot.Waiting, reunionSlot(state.readingTraceCard!!, state.summaryState))

        env.ai.completeAll("Bの要約。")
        advanceUntilIdle()

        val after = coordinator.uiState.value
        assertEquals(
            ReunionSlot.Shown("Bの要約。", ReunionKind.Overview),
            reunionSlot(after.readingTraceCard!!, after.summaryState)
        )
    }

    /** **カードが後から届く方向。** 前のノートの照合が終わる前に離れたら、次のノートの要約の横に出ない。 */
    @Test
    fun `前のノートのカードが後から届いても、次のノートには出ない`() = runTest {
        val env = Env(this)
        env.trace.put(finishedTrace())
        val coordinator = env.coordinator()

        coordinator.setNoteState(successNote(PLAIN))
        coordinator.revealReadingTrace("ideas/habit.md", content = PLAIN)
        coordinator.fetchSummary("ノートA", PLAIN)
        coordinator.onNoteChanged()

        // 次のノートは「さがす」から開いた（再会カードは出ない経路）。
        coordinator.setNoteState(successNote(PLAIN))
        coordinator.fetchSummary("ノートB", PLAIN)
        advanceUntilIdle()
        env.ai.completeAll("Bの要約。")
        advanceUntilIdle()

        assertNull(coordinator.uiState.value.readingTraceCard)
        assertEquals(SummaryState.Success("Bの要約。"), coordinator.uiState.value.summaryState)
    }

    // ── Vault世代 ──────────────────────────────────────────────────────────

    @Test
    fun `Vault切替のたびに世代が進む`() {
        val coordinator = Env(TestScope()).coordinator()

        assertEquals(0L, coordinator.vaultGeneration)
        coordinator.onVaultChanged()
        assertEquals(1L, coordinator.vaultGeneration)
        coordinator.onVaultChanged()
        assertEquals(2L, coordinator.vaultGeneration)
    }

    /** 新しいVaultを指すのは、記録中セッションの破棄と世代の採番が済んだ後。 */
    @Test
    fun `Vaultの差し替えは世代を進めた後に反映される`() {
        val coordinator = Env(TestScope()).coordinator()
        var generationWhenApplied = -1L

        coordinator.onVaultChanged { generationWhenApplied = coordinator.vaultGeneration }

        assertEquals(1L, generationWhenApplied)
    }

    // ── ヘルパー ───────────────────────────────────────────────────────────

    /** 切替前に**全Controllerが非初期状態**であることを明示する。 */
    private fun assertAllControllersDirty(state: NoteUiState) {
        assertTrue("Summary", state.summaryState !is SummaryState.Idle)
        assertTrue("MarginMemo(余白メモ)", state.marginMemoState !is MarginMemoState.Idle)
        assertTrue("SectionChat", state.sectionChat.summaries.isNotEmpty())
        assertTrue("SideReading(並べ読み)", state.sideReading != SideReadingState.Idle)
        assertTrue("Distill", state.distillState !is DistillState.Idle)
        assertTrue("ReadingTrace", state.readingTraceCard != null)
        assertTrue("Rebuttal(反証の一文)", state.rebuttalSentence != null)
        assertTrue("Backlinks(このノートのバックナンバー)", state.backlinks != BacklinksState.Idle)
        assertTrue("Search", state.searchState !is SearchState.Idle)
        assertTrue("ReadingTraceCleanup(整理)", state.readingTraceCleanupState !is ReadingTraceCleanupState.Idle)
        assertTrue("ReadingTraceBackup(退避)", state.readingTraceBackupState !is ReadingTraceBackupState.Idle)
        assertTrue("Crystal(一覧)", state.crystalLog !is CrystalLogState.NotLoaded)
        assertTrue("Crystal(できたばかり)", state.crystalJustFormed.isNotEmpty())
    }

    /**
     * 全フィールドを初期値と異なる値で埋めた状態。
     *
     * `Uri` を要する中身（候補ノート・ノートファイル）は素のJVMテストで
     * 作れないため、`Uri` を持たない派生や空リストで代用する。
     * `todayHistory` だけは**空だとリセット漏れを検出できない**ので、
     * 要素の中身を見ないことを承知のうえで型消去で非空にする。
     */
    @Suppress("UNCHECKED_CAST")
    private fun fullyPopulatedState() = NoteUiState(
        vaultSelected = true,
        noteState = NoteState.Success(title = "旧ノート", content = "本文"),
        notePaperTone = NotePaperTone.Weathered,
        summaryState = SummaryState.Success("要約"),
        relatedNotesState = RelatedNotesState.Success(emptyList(), emptyList()),
        marginMemoState = MarginMemoState.Ready(memos = emptyList()),
        isMarginMemoSheetVisible = true,
        wikilinkTitles = setOf("旧リンク"),
        distillState = DistillState.Saved(sourceTitle = "旧ノート", changedCount = 3),
        readingTraceCleanupState = ReadingTraceCleanupState.Success(emptyList(), emptyList()),
        readingTraceBackupState = ReadingTraceBackupState.Exported(written = 2, unreadableKeys = emptyList()),
        bookletState = BookletState.Open(
            BookletBundle(
                listOf(BookletEntry(ref = DocumentRef("content://old/booklet"), title = "旧Vaultの1枚"))
            )
        ),
        noteFields = mapOf(
            DocumentRef("content://old/booklet") to NoteFieldClassification.Provisional(NoteField.Living)
        ),
        crystalLog = CrystalLogState.Loaded(
            listOf(
                Crystal(
                    createdAt = 1L,
                    sentence = "旧Vaultの結晶の一文。",
                    sources = listOf(CrystalSource("a.md", "A", "断片"), CrystalSource("b.md", "B", "断片")),
                    fileName = "1.json"
                )
            )
        ),
        crystalJustFormed = setOf("1.json"),
        sectionChat = SectionChatState(
            listOf(SectionSummary(SectionRef("導入"), requestId = 1L, sectionTitle = "導入", sectionContext = "文脈"))
        ),
        sideReading = SideReadingState.Ready(SIDE_NOTE),
        readingTraceCard = ReadingTraceCard(
            visitCount = 2,
            lastVisitAtMillis = 1L,
            lastSectionTitle = "導入",
            lastProgressPercent = 40
        ),
        rebuttalSentence = RebuttalSentence(text = "旧ノートと食い違う一文。", source = SIDE_NOTE),
        backlinks = BacklinksState.Ready(emptyList()),
        knowledgeIndexProgress = KnowledgeIndexProgress.Building(1, 2),
        noteLoadId = NoteLoadId(issuer = 3L, count = 7L),
        folders = listOf(NoteFolder(name = "下書き", documentId = "old-folder")),
        selectedFolder = NoteFolder(name = "下書き", documentId = "old-folder"),
        foldersError = "列挙できませんでした",
        searchState = SearchState.Success(emptyList()),
        titleSearch = TitleSearchState.Scanning,
        todayHistory = listOf(HistoryEntry("旧Vaultの履歴", DocumentRef("content://old/1")))
    )

    /**
     * 初期値へ戻っていないフィールドを [survivors] と突き合わせる。
     *
     * `kotlin-reflect` を足さずに済ませるため Java のリフレクションで読む。
     * 個別に `assertEquals` を並べないのは、**フィールドを足したときに書き忘れる**のが
     * まさにこの契約で防ぎたい失敗だから（テスト自身が漏れては意味が無い）。
     */
    private fun assertEachFieldReset(actual: NoteUiState, survivors: Map<String, Any?>) {
        val defaults = NoteUiState()
        val unexpected = mutableListOf<String>()
        NoteUiState::class.java.declaredFields
            .filterNot { it.isSynthetic || Modifier.isStatic(it.modifiers) }
            .forEach { field ->
                field.isAccessible = true
                val actualValue = field.get(actual)
                val expected = if (survivors.containsKey(field.name)) {
                    survivors[field.name]
                } else {
                    field.get(defaults)
                }
                if (actualValue != expected) {
                    unexpected += "${field.name}: expected=$expected actual=$actualValue"
                }
            }
        assertEquals(
            "初期値へ戻っていないフィールドがある（リセット登録漏れ、または survivors への追記漏れ）",
            emptyList<String>(),
            unexpected
        )
    }

    @Suppress("UNCHECKED_CAST")
    private fun <T> privateField(owner: Any, name: String): T {
        val field = owner.javaClass.getDeclaredField(name)
        field.isAccessible = true
        return field.get(owner) as T
    }

    private fun setPrivateField(owner: Any, name: String, value: Any?) {
        val field = owner.javaClass.getDeclaredField(name)
        field.isAccessible = true
        field.set(owner, value)
    }

    // ── 編む冊子の種（判断12）────────────────────────────────────────────────

    /**
     * **種と済んだAI推薦は、冊子をひらいた一瞬の値をコピーする。**
     *
     * 観測し続ける形にすると、`relatedNotesState` は**ノート単位**で消える
     * （`withNoteScopedReset()`）のに束は**Vault単位**なので、
     * 冊子から「これを読む」で渡った瞬間に編む束が消える。
     * ここは寿命の違う2つを繋ぐ唯一の場所なので、**結果で固定する。**
     */
    @Test
    fun `ノートを切り替えても編む束は残る`() = runTest {
        val env = Env(this)
        val session = env.coordinator()
        session.setNoteState(successNote("本文"))
        session.setRelatedNotesState(
            RelatedNotesState.Success(
                relatedNotes = emptyList(),
                aiNotes = listOf(
                    RelatedNote(
                        title = "関連ノート.md",
                        ref = DocumentRef("content://vault/related.md"),
                        isWikilinked = false
                    )
                )
            )
        )

        session.openBooklet { listOf(NoteFile(name = "引く.md", ref = DocumentRef("content://vault/draw.md"))) }
        advanceUntilIdle()
        // 「これを読む」で通常表示へ渡ると、関連ノートはノート単位でリセットされる。
        session.onNoteChanged()
        advanceUntilIdle()

        val weave = (session.uiState.value.bookletState as BookletState.Open).weave
        assertEquals(RelatedNotesState.Idle, session.uiState.value.relatedNotesState)
        assertEquals(
            listOf("関連ノート.md"),
            (weave as WeaveState.Ready).bundle.entries.map { it.title }
        )
    }

    /** ノートを開いていなければ種は無い。**トグルそのものが出ない。** */
    @Test
    fun `ノートを開いていなければ種を持たない`() = runTest {
        val env = Env(this)
        val session = env.coordinator()

        session.openBooklet { listOf(NoteFile(name = "引く.md", ref = DocumentRef("content://vault/draw.md"))) }
        advanceUntilIdle()

        assertEquals(WeaveState.NoSeed, (session.uiState.value.bookletState as BookletState.Open).weave)
    }

    // ── 冊子から始めた読込の取消 ─────────────────────────────────────────────

    /**
     * **読込中にバックで冊子へ戻ったら、副作用は1つも始まらない。**
     *
     * 呼び出しの有無ではなく**結果**を見る。かつ、本番と同じ入口
     * （[NoteSessionCoordinator.openBookletRead]）を通す — 開始と追跡が1手なので、
     * 追跡の1行を落とすとこのテストが落ちる。
     */
    @Test
    fun `冊子から始めた読込を取り消すと副作用が1つも始まらない`() = runTest {
        val env = Env(this)
        val session = env.coordinator()
        val gate = CompletableDeferred<Unit>()
        val started = mutableListOf<String>()

        session.openBookletRead {
            gate.await()
            started += "痕跡"
            session.startReadingTrace("後着したノート", "notes/after.md", null)
            started += "履歴"
            session.recordHistory("後着したノート", DocumentRef(TARGET_URI))
            session.setNoteState(successNote("本文"))
            started += "要約"
            session.fetchSummary("後着したノート", "本文")
            started += "関連ノート"
            session.setRelatedNotesState(RelatedNotesState.Loading)
        }

        session.cancelBookletRead()
        gate.complete(Unit)
        advanceUntilIdle()

        assertEquals(emptyList<String>(), started)
        assertEquals(emptyList<String>(), env.history.recorded)
        assertTrue(session.uiState.value.noteState is NoteState.Idle)
        assertTrue(session.uiState.value.summaryState is SummaryState.Idle)
        assertTrue(session.uiState.value.relatedNotesState is RelatedNotesState.Idle)
    }

    /** 取り消さなければ、同じ入口から**各副作用が1回だけ**始まる。 */
    @Test
    fun `取り消さなければ冊子から始めた読込は副作用を1回ずつ始める`() = runTest {
        val env = Env(this)
        val session = env.coordinator()
        val started = mutableListOf<String>()

        session.openBookletRead {
            started += "痕跡"
            session.startReadingTrace("読んだノート", "notes/read.md", null)
            started += "履歴"
            session.recordHistory("読んだノート", DocumentRef(TARGET_URI))
            session.setNoteState(successNote("本文"))
            started += "要約"
            session.fetchSummary("読んだノート", "本文")
            started += "関連ノート"
            session.setRelatedNotesState(RelatedNotesState.Loading)
        }
        advanceUntilIdle()
        // 生成を返しておかないと要約のJobが走ったまま残る（対照なので結果は問わない）。
        env.ai.completeAll("要約")
        advanceUntilIdle()

        assertEquals(listOf("痕跡", "履歴", "要約", "関連ノート"), started)
        assertEquals(listOf("読んだノート"), env.history.recorded)
        assertTrue(session.uiState.value.noteState is NoteState.Success)
        assertTrue(session.uiState.value.summaryState is SummaryState.Success)
    }

    /** 既に終わっている要求へ取消が来ても、開いたノートを消さない。 */
    @Test
    fun `完了済みの読込を取り消しても表示は消えない`() = runTest {
        val env = Env(this)
        val session = env.coordinator()

        session.openBookletRead { session.setNoteState(successNote("本文")) }
        advanceUntilIdle()

        session.cancelBookletRead()

        assertTrue(session.uiState.value.noteState is NoteState.Success)
    }

    // ── 結晶と再会カードの順序（→ features/reflect_crystal.md 判断10）──────────────
    // 要約が保存済みで即座に出ても、結晶は再会カードの照合が終わるまで生成の錠を取らない。
    // 照合の前処理（訪問の保存待ち）は、訪問の保存を別のスケジューラに載せて止める。

    @Test
    fun `要約が保存済みでも、再会カードの照合が終わるまで結晶は錠を取らない`() = runTest {
        val clock = TestClock()
        val env = Env(this, clock)
        val persist = HeldDispatcher(StandardTestDispatcher(testScheduler))
        val coordinator = env.coordinator(persistScope = CoroutineScope(persist))
        env.readyForCrystal()

        env.leaveAfterFirstRead(coordinator, clock)
        env.openRediscovered(coordinator)
        advance(NoteReadGate.READ_MILLIS + 1_000)

        assertTrue(coordinator.uiState.value.summaryState is SummaryState.Success)
        assertEquals("照合の前処理を待たずに結晶が錠を取った", 0, env.ai.generateCalls)

        // 前処理が終わると、カードの生成が先に走る。
        releasePersist(persist)
        assertEquals("訪問の保存が済んでいない（照合を待たせる前提が崩れている）", 1, env.trace.saved.size)
        assertEquals(1, env.ai.generateCalls)
        assertTrue(env.ai.lastPrompt!!.contains(PromptBuilder.REUNION_READ_MARKER))

        // 逆向き — カードの生成中も結晶は待ち、カードが終わってから走る。
        env.ai.completeAll("前は導入の話、後は結論の話。")
        advanceUntilIdle()
        assertEquals(2, env.ai.generateCalls)
        assertTrue(env.ai.lastPrompt!!.contains("Candidates:"))

        env.ai.completeAll(CRYSTAL_ANSWER)
        advanceUntilIdle()
        assertEquals(1, env.crystals.stored("vault-a").size)
    }

    @Test
    fun `照合を待っている間にノートを切り替えると、カードも結晶も旧い要求が残らない`() = runTest {
        val clock = TestClock()
        val env = Env(this, clock)
        val persist = HeldDispatcher(StandardTestDispatcher(testScheduler))
        val coordinator = env.coordinator(persistScope = CoroutineScope(persist))
        env.readyForCrystal()

        env.leaveAfterFirstRead(coordinator, clock)
        env.openRediscovered(coordinator)
        advance(NoteReadGate.READ_MILLIS + 1_000)
        assertEquals(0, env.ai.generateCalls)

        coordinator.onNoteChanged()
        releasePersist(persist)

        assertEquals("切り替えた後にカードか結晶が生成した", 0, env.ai.generateCalls)
        assertEquals(0, env.crystals.appendCalls)
        assertNull("取り消した試行を数えた", env.crystalMaterials.load("vault-a").lastAttemptAt)
    }

    @Test
    fun `前後の要約が保存済みで済んだカードの後は、結晶が進む`() = runTest {
        val clock = TestClock()
        val env = Env(this, clock)
        val coordinator = env.coordinator()
        env.readyForCrystal()
        env.passageCache.entries[passagePromptAfterFirstRead()] = "前は導入の話、後は結論の話。"

        env.leaveAfterFirstRead(coordinator, clock)
        env.openRediscovered(coordinator)
        advance(NoteReadGate.READ_MILLIS + 1_000)
        advanceUntilIdle()

        assertEquals("カードは保存済みで済み、生成したのは結晶だけ", 1, env.ai.generateCalls)
        assertTrue(env.ai.lastPrompt!!.contains("Candidates:"))
        assertEquals("前は導入の話、後は結論の話。", coordinator.uiState.value.readingTraceCard?.aiSummary)
        env.ai.completeAll(CRYSTAL_ANSWER)
        advanceUntilIdle()
    }

    @Test
    fun `カードの生成が失敗した後は、結晶が進む`() = runTest {
        val clock = TestClock()
        val env = Env(this, clock)
        env.ai.onGenerate = { prompt ->
            if (prompt.contains(PromptBuilder.REUNION_READ_MARKER)) throw IllegalStateException("生成に失敗")
            CRYSTAL_ANSWER
        }
        val coordinator = env.coordinator()
        env.readyForCrystal()

        env.leaveAfterFirstRead(coordinator, clock)
        env.openRediscovered(coordinator)
        advance(NoteReadGate.READ_MILLIS + 1_000)
        advanceUntilIdle()

        assertEquals(2, env.ai.generateCalls)
        assertTrue("カードが先に生成した", env.ai.prompts[0].contains(PromptBuilder.REUNION_READ_MARKER))
        assertEquals(1, env.crystals.stored("vault-a").size)
    }

    /** [leaveAfterFirstRead] の訪問（導入まで・40%）で、再会カードが作る前後の要約のプロンプト。 */
    private fun passagePromptAfterFirstRead(): String {
        val model = buildNoteSectionModel(CRYSTAL_NOTE_BODY)
        val frontier = requireNotNull(model.readFrontier(sectionTitle = "導入", progressPercent = 40))
        return PromptBuilder.buildReunionPassagePrompt(
            noteTitle = CRYSTAL_NOTE_TITLE,
            passage = model.passageAround(frontier, NoteExcerptLimits.REUNION_PASSAGE)
        )
    }

    @Test
    fun `再会カードの無い経路では待たずに結晶を試す`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        env.readyForCrystal()

        coordinator.setNoteState(successNote(CRYSTAL_NOTE_BODY))
        coordinator.fetchSummary(CRYSTAL_NOTE_TITLE, CRYSTAL_NOTE_BODY)
        coordinator.crystallize(CRYSTAL_NOTE_PATH, CRYSTAL_NOTE_TITLE)
        advance(NoteReadGate.READ_MILLIS + 1_000)

        assertEquals(1, env.ai.generateCalls)
        assertTrue(env.ai.lastPrompt!!.contains("Candidates:"))
        env.ai.completeAll(CRYSTAL_ANSWER)
        advanceUntilIdle()
    }

    // ── 結晶の材料を控える線（→ features/reflect_crystal.md 判断4）────────────────
    // 線そのものの規則は NoteReadGateTest が見る。ここは本番と同じ入口から、結晶にだけ配られていることと、
    // 冊子・切替の両方向を見る。要約は保存済みで、3秒の門番は何も待たせない。

    /** **30秒読むまで材料を控えない。** 3秒の門番が開いても、結晶は控えも試行もしない。 */
    @Test
    fun `結晶は30秒読むまで材料を控えない`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        env.readyForCrystal()

        env.openWithoutReunion(coordinator)
        advance(NoteReadGate.READ_MILLIS - 1)
        assertEquals("30秒の手前で結晶が生成した", 0, env.ai.generateCalls)
        assertFalse("30秒の手前で材料を控えた", env.crystalMaterialRecorded())

        advance(1)
        assertTrue(env.crystalMaterialRecorded())
        assertEquals(1, env.ai.generateCalls)
        env.ai.completeAll(CRYSTAL_ANSWER)
        advanceUntilIdle()
    }

    /**
     * **冊子を見ている間とアプリが背面の間は数えず、戻ったら続きから足す。**
     * 3秒の門番のように最初から数え直すと、一瞬離れただけで30秒をやり直すことになる。
     */
    @Test
    fun `結晶の材料の線は冊子と背面の間は数えず、戻ったら続きから足す`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        env.readyForCrystal()

        env.openWithoutReunion(coordinator)
        advance(20_000L)
        coordinator.pauseReadingTrace(ReadingPauseReason.Booklet)
        advance(NoteReadGate.READ_MILLIS * 3)
        coordinator.resumeReadingTrace(ReadingPauseReason.Booklet)
        coordinator.pauseReadingTrace(ReadingPauseReason.AppBackground)
        advance(NoteReadGate.READ_MILLIS * 3)
        assertFalse("冊子か背面の間を読んだ時間に入れた", env.crystalMaterialRecorded())

        coordinator.resumeReadingTrace(ReadingPauseReason.AppBackground)
        advance(10_000L - 1)
        assertFalse(env.crystalMaterialRecorded())
        advance(1)
        assertTrue("戻った後に続きから足していない", env.crystalMaterialRecorded())
        assertEquals(1, env.ai.generateCalls)
        env.ai.completeAll(CRYSTAL_ANSWER)
        advanceUntilIdle()
    }

    /**
     * **30秒に届く前にノートを離れると控えず、次のノートは0から数える。** 読んだ時間を次のノートへ持ち越さない。
     * 届いた後に離れる向き（生成中の切替）は `CrystalControllerTest` と、照合を待つ間の切替の検査が見る。
     */
    @Test
    fun `30秒に届く前に離れると控えず、次のノートは0から数える`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        env.readyForCrystal()

        env.openWithoutReunion(coordinator)
        advance(NoteReadGate.READ_MILLIS - 1_000)
        coordinator.onNoteChanged()
        advanceUntilIdle()
        assertFalse("届く前に離れたノートを控えた", env.crystalMaterialRecorded())
        assertEquals(0, env.ai.generateCalls)

        env.openWithoutReunion(coordinator)
        advance(NoteReadGate.READ_MILLIS - 1)
        assertFalse("前のノートで読んだ時間を持ち越した", env.crystalMaterialRecorded())
        advance(1)
        assertTrue(env.crystalMaterialRecorded())
        env.ai.completeAll(CRYSTAL_ANSWER)
        advanceUntilIdle()
    }

    /** 再会カードを経ない並び — 本文 → 要約 → 結晶。 */
    private fun Env.openWithoutReunion(coordinator: NoteSessionCoordinator) {
        coordinator.setNoteState(successNote(CRYSTAL_NOTE_BODY))
        coordinator.fetchSummary(CRYSTAL_NOTE_TITLE, CRYSTAL_NOTE_BODY)
        coordinator.crystallize(CRYSTAL_NOTE_PATH, CRYSTAL_NOTE_TITLE)
    }

    private fun Env.crystalMaterialRecorded(): Boolean =
        crystalMaterials.load("vault-a").entries.any { it.vaultRelativePath == CRYSTAL_NOTE_PATH }

    /** 止めていた訪問の保存を流し、走り切らせる。 */
    private fun TestScope.releasePersist(persist: HeldDispatcher) {
        persist.release()
        advanceUntilIdle()
    }

    /**
     * 解くまで仕事を溜めておくディスパッチャ。**訪問の保存を止めたまま、照合を待たせる**ために使う。
     *
     * 別のテストスケジューラを使うと、I/O のディスパッチャ（同じスケジューラ）へ移るところで
     * スケジューラの混在として止まってしまう。同じスケジューラへ流す前に溜めるだけにする。
     */
    private class HeldDispatcher(private val delegate: CoroutineDispatcher) : CoroutineDispatcher() {
        private val held = mutableListOf<Pair<CoroutineContext, Runnable>>()
        private var released = false

        override fun dispatch(context: CoroutineContext, block: Runnable) {
            if (released) delegate.dispatch(context, block) else held += context to block
        }

        fun release() {
            released = true
            val pending = held.toList()
            held.clear()
            pending.forEach { (context, block) -> delegate.dispatch(context, block) }
        }
    }

    /** 他のノートを2件控え、今のノートの要約を保存済みにする。今のノートで3件そろう。 */
    private fun Env.readyForCrystal() {
        crystalMaterials.save(
            "vault-a",
            CrystalMaterialLog(
                entries = listOf(
                    CrystalMaterial("ideas/b.md", "B", "Bの要約。", lastSeenAt = 1),
                    CrystalMaterial("ideas/c.md", "C", "Cの要約。", lastSeenAt = 2)
                )
            )
        )
        val prompt = PromptBuilder.buildSummarizePrompt(
            CRYSTAL_NOTE_TITLE,
            buildNoteExcerpt(CRYSTAL_NOTE_BODY, NoteExcerptLimits.SUMMARY)
        )
        summaryCache.entries[prompt] = "習慣を小さく始める話。"
    }

    /** 初めて途中まで読んで離れる。**訪問の保存は persistScope に積まれたまま走らない。** */
    private fun Env.leaveAfterFirstRead(coordinator: NoteSessionCoordinator, clock: TestClock) {
        coordinator.startReadingTrace(CRYSTAL_NOTE_TITLE, CRYSTAL_NOTE_PATH, "doc-1")
        coordinator.reportReadingProgress(blockIndex = 3, blockFraction = 1f, totalBlocks = 10, sectionTitle = "導入")
        clock.advance(10_000L)
        coordinator.onNoteChanged()
    }

    /** Rediscover と同じ並び — 本文 → 照合 → 要約 → 結晶。 */
    private fun Env.openRediscovered(coordinator: NoteSessionCoordinator) {
        coordinator.setNoteState(successNote(CRYSTAL_NOTE_BODY))
        coordinator.revealReadingTrace(CRYSTAL_NOTE_PATH, CRYSTAL_NOTE_BODY)
        coordinator.fetchSummary(CRYSTAL_NOTE_TITLE, CRYSTAL_NOTE_BODY)
        coordinator.crystallize(CRYSTAL_NOTE_PATH, CRYSTAL_NOTE_TITLE)
    }

    private fun successNote(content: String) = NoteState.Success(
        title = "ノート",
        content = content,
        targetUri = TARGET_URI
    )

    // ── 余白メモの読み込み（→ features/margin_pane.md §6.3）──────────────────────

    /** **面を出さなくても、ノートを表示したら読む。** 見出しの印はペインの有無と関係なく要る。 */
    @Test
    fun `ノートを表示すると、面を出さなくてもメモを読む`() = runTest {
        val env = Env(this)
        env.trace.put(storedTrace(count = 1, path = "ideas/habit.md").copy(memos = listOf(memoOf("前に書いた"))))
        val coordinator = env.coordinator()

        coordinator.startReadingTrace("習慣について", "ideas/habit.md", null)
        coordinator.setNoteState(successNote("# 導入\n\n本文"))
        advanceUntilIdle()

        val ready = coordinator.uiState.value.marginMemoState as MarginMemoState.Ready
        assertEquals(listOf("前に書いた"), ready.memos.map { it.text })
    }

    /** 整理で消した後も読書画面に前のメモと再会カードが残ると、消えていないように見える。 */
    @Test
    fun `開いているノートの痕跡を整理で消すと、前のメモと前回の読書と再会カードが消える`() = runTest {
        val env = Env(this)
        env.vault.handle = FakeVaultHandle()
        env.trace.put(storedTrace(count = 2, path = "ideas/habit.md").copy(memos = listOf(memoOf("前に書いた"))))
        val coordinator = env.coordinator(initialState = NoteUiState(readingTraceCard = ReadingTraceCard(visitCount = 2, lastVisitAtMillis = 2_000L, lastSectionTitle = "導入", lastProgressPercent = 20)))
        coordinator.startReadingTrace("習慣について", "ideas/habit.md", null)
        coordinator.setNoteState(successNote("# 導入\n\n本文"))
        coordinator.assessReadingTraceOrphans()
        advanceUntilIdle()

        coordinator.deleteReadingTrace(ReadingTraceStore.keyFor("ideas/habit.md"))
        advanceUntilIdle()

        assertNull(env.trace.stored("ideas/habit.md"))
        assertEquals(MarginMemoState.Ready(memos = emptyList()), coordinator.uiState.value.marginMemoState)
        assertNull(coordinator.uiState.value.readingTraceCard)
    }

    /**
     * **両方向の1つ目。** 部分要約の生成中にメモを置いても、保存は待たされず、生成も止まらない。
     * 2つは同じ面に載るが、別の Controller が別の錠で動く（→ features/margin_pane.md §10）。
     */
    @Test
    fun `部分要約の生成中にメモを置いても、保存も生成も止まらない`() = runTest {
        val env = Env(this)
        // 痕跡ファイルがあるノート。無いと置いたメモは預かり（Held）になり、保存の終わりが見えない。
        env.trace.put(storedTrace(count = 1, path = "ideas/habit.md"))
        val coordinator = env.coordinator()
        coordinator.startReadingTrace("習慣について", "ideas/habit.md", null)
        coordinator.setNoteState(successNote("# 導入\n\n本文"))
        coordinator.openMarginMemoSheet()
        advanceUntilIdle()
        coordinator.requestSectionSummary(INTRO)
        advanceUntilIdle()
        assertTrue("要約が生成中でない", coordinator.uiState.value.sectionChat.summaryOf(INTRO)!!.isSummaryLoading)

        coordinator.editMarginMemo("要約を待ちながら書いた", INTRO)
        coordinator.submitMarginMemo(INTRO)
        advanceUntilIdle()

        val ready = coordinator.uiState.value.marginMemoState as MarginMemoState.Ready
        assertEquals(MemoSaveStatus.Saved, ready.status)
        assertEquals(listOf("要約を待ちながら書いた"), ready.memos.map { it.text })
        assertTrue("メモを置いて生成が止まった", coordinator.uiState.value.sectionChat.summaryOf(INTRO)!!.isSummaryLoading)

        env.ai.completeAll("導入の要約")
        advanceUntilIdle()
        assertEquals("導入の要約", coordinator.uiState.value.sectionChat.summaryOf(INTRO)?.summary)
        assertEquals(listOf("要約を待ちながら書いた"), (coordinator.uiState.value.marginMemoState as MarginMemoState.Ready).memos.map { it.text })
    }

    /** **両方向の2つ目。** メモの保存中に要約を始めても、保存の結果を捨てない。 */
    @Test
    fun `メモの保存中に部分要約を始めても、保存の結果を捨てない`() = runTest {
        val env = Env(this)
        // 痕跡ファイルがあるノート。無いと置いたメモは預かり（Held）になり、保存の終わりが見えない。
        env.trace.put(storedTrace(count = 1, path = "ideas/habit.md"))
        val coordinator = env.coordinator()
        coordinator.startReadingTrace("習慣について", "ideas/habit.md", null)
        coordinator.setNoteState(successNote("# 導入\n\n本文"))
        coordinator.openMarginMemoSheet()
        advanceUntilIdle()

        coordinator.editMarginMemo("保存中に要約を頼んだ", INTRO)
        coordinator.submitMarginMemo(INTRO)
        assertEquals(MemoSaveStatus.Saving, (coordinator.uiState.value.marginMemoState as MarginMemoState.Ready).status)
        coordinator.requestSectionSummary(INTRO)
        advanceUntilIdle()

        val ready = coordinator.uiState.value.marginMemoState as MarginMemoState.Ready
        assertEquals(MemoSaveStatus.Saved, ready.status)
        assertEquals(listOf("保存中に要約を頼んだ"), ready.memos.map { it.text })
        assertTrue("受理したのに入力欄が残った", env.drafts.draft(TARGET_URI).isEmpty)

        env.ai.completeAll("導入の要約")
        advanceUntilIdle()
        assertEquals("導入の要約", coordinator.uiState.value.sectionChat.summaryOf(INTRO)?.summary)
    }

    /**
     * **本文を解析し直している間は、部分要約を前の本文から作らない。** 蒸留の差し替えの後は解析が届くまで
     * 前の解析が描画に残る。そこから要求を作ると、新しい本文の節に前の本文の要約が残る。
     */
    @Test
    fun `本文を解析し直している間に頼んでも、前の本文から部分要約を作らない`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        coordinator.setNoteState(successNote("# B\n\nOLD_TEXT"))
        advanceUntilIdle()

        coordinator.applyReloadedBody(TARGET_URI, successNote("# B\n\nNEW_TEXT"))
        coordinator.requestSectionSummary(SectionRef("B"))
        advanceUntilIdle()
        assertTrue("解析の前に頼んだ要求が残った", coordinator.uiState.value.sectionChat.summaries.isEmpty())

        coordinator.requestSectionSummary(SectionRef("B"))
        advanceUntilIdle()
        env.ai.completeAll("Bの要約")
        advanceUntilIdle()

        val summary = requireNotNull(coordinator.uiState.value.sectionChat.summaryOf(SectionRef("B")))
        assertTrue(summary.sectionContext.contains("NEW_TEXT"))
        assertFalse("前の本文をプロンプトへ渡した", env.ai.prompts.any { "OLD_TEXT" in it })
    }

    /** 同名の見出しを消した差し替えでも、解析し直している間の要求で消えた節を要約しない。 */
    @Test
    fun `同名の見出しを消した差し替えの後、消えた節は要約しない`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        coordinator.setNoteState(successNote("# まとめ\n\n一つ目\n\n# まとめ\n\n二つ目"))
        advanceUntilIdle()

        coordinator.applyReloadedBody(TARGET_URI, successNote("# まとめ\n\n二つ目"))
        coordinator.requestSectionSummary(SectionRef("まとめ", ordinal = 1))
        advanceUntilIdle()
        coordinator.requestSectionSummary(SectionRef("まとめ", ordinal = 1))
        advanceUntilIdle()

        assertTrue(coordinator.uiState.value.sectionChat.summaries.isEmpty())
        assertEquals(0, env.ai.generateCalls)
    }

    /** 蒸留の差し替えも部分要約の中止も本文の外の話なので、**読んだメモを捨てない**（捨てると印が消える）。 */
    @Test
    fun `蒸留の差し替えと部分要約の中止では、読んだメモを捨てない`() = runTest {
        val env = Env(this)
        env.trace.put(storedTrace(count = 1, path = "ideas/habit.md").copy(memos = listOf(memoOf("前に書いた"))))
        val coordinator = env.coordinator()
        coordinator.startReadingTrace("習慣について", "ideas/habit.md", null)
        coordinator.setNoteState(successNote("# 導入\n\n本文"))
        advanceUntilIdle()

        coordinator.requestSectionSummary(SectionRef("導入"))
        coordinator.cancelSectionSummary(SectionRef("導入"))
        coordinator.applyReloadedBody(TARGET_URI, successNote("# 導入\n\n**本文**"))
        advanceUntilIdle()

        val ready = coordinator.uiState.value.marginMemoState as MarginMemoState.Ready
        assertEquals(listOf("前に書いた"), ready.memos.map { it.text })
    }

    /**
     * **パスの確定は表示の後に来ることがある**（さがす・関連から開き、走査のキャッシュが冷えているとき）。
     * 表示の時点でパスが無ければ、確定を待って読む。
     */
    @Test
    fun `パス未確定で開いたノートは、確定したときにメモを読む`() = runTest {
        val env = Env(this)
        env.trace.put(storedTrace(count = 1, path = "ideas/habit.md").copy(memos = listOf(memoOf("前に書いた"))))
        val coordinator = env.coordinator()

        val sessionId = coordinator.startReadingTrace("習慣について", vaultRelativePath = null, documentId = null)
        coordinator.setNoteState(successNote("# 導入\n\n本文"))
        advanceUntilIdle()
        assertTrue(coordinator.uiState.value.marginMemoState is MarginMemoState.Idle)

        coordinator.bindReadingTracePath(sessionId, "ideas/habit.md")
        advanceUntilIdle()

        val ready = coordinator.uiState.value.marginMemoState as MarginMemoState.Ready
        assertEquals(listOf("前に書いた"), ready.memos.map { it.text })
    }

    /**
     * **保存中にシートを閉じて開き直しても、保存の結果を捨てない。**
     *
     * 開き直しで読み直すと世代が進み、保存の結果が照合で捨てられる。書きかけはシートの外に残るので、
     * 受理が届かないまま受理済みの文字が入力欄に残り、押し直すと同じ文が別のメモとして増える。
     */
    @Test
    fun `保存中にシートを閉じて開き直しても、保存の結果を捨てない`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        coordinator.startReadingTrace("習慣について", "ideas/habit.md", null)
        coordinator.setNoteState(successNote("# 導入\n\n本文"))
        coordinator.openMarginMemoSheet()
        advanceUntilIdle()

        coordinator.editMarginMemo("保存中に閉じたメモ", bodySection = null)
        coordinator.submitMarginMemo(bodySection = null)
        coordinator.dismissMarginMemoSheet()
        coordinator.openMarginMemoSheet()
        advanceUntilIdle()

        val ready = coordinator.uiState.value.marginMemoState as MarginMemoState.Ready
        assertTrue("受理したのに入力欄が残った", env.drafts.draft(TARGET_URI).isEmpty)
        assertEquals(listOf("保存中に閉じたメモ"), ready.memos.map { it.text })
    }

    /** 前のノートのパスが遅れて届いても、**次のノートのペインへ前のノートのメモを読まない。** */
    @Test
    fun `前のノートのパスが遅れて届いても、次のノートのメモを読まない`() = runTest {
        val env = Env(this)
        env.trace.put(storedTrace(count = 1, path = "a.md").copy(memos = listOf(memoOf("Aのメモ"))))
        env.trace.put(storedTrace(count = 1, path = "b.md").copy(memos = listOf(memoOf("Bのメモ"))))
        val coordinator = env.coordinator()

        val first = coordinator.startReadingTrace("A", vaultRelativePath = null, documentId = null)
        coordinator.setNoteState(successNote("# A\n\n本文"))
        coordinator.onNoteChanged()
        val second = coordinator.startReadingTrace("B", vaultRelativePath = null, documentId = null)
        coordinator.setNoteState(successNote("# B\n\n本文"))

        coordinator.bindReadingTracePath(first, "a.md")
        advanceUntilIdle()
        assertTrue(
            "前のノートのパスで読んだ",
            coordinator.uiState.value.marginMemoState is MarginMemoState.Idle
        )

        coordinator.bindReadingTracePath(second, "b.md")
        advanceUntilIdle()
        val ready = coordinator.uiState.value.marginMemoState as MarginMemoState.Ready
        assertEquals(listOf("Bのメモ"), ready.memos.map { it.text })
    }

    // ── 書きかけと送信の照合（→ features/margin_pane.md §6.1・§6.2・§10）──────────────

    @Test
    fun `書きかけはノートを行き来しても書き込み先ごと戻る`() = runTest {
        val env = Env(this)
        env.trace.put(storedTrace(count = 1, path = "a.md"))
        env.trace.put(storedTrace(count = 1, path = "b.md"))
        val coordinator = env.coordinator()

        coordinator.show("a.md", URI_A)
        advanceUntilIdle()
        coordinator.editMarginMemo("Aに書きかけ", SectionRef("節B"))
        coordinator.show("b.md", URI_B)
        advanceUntilIdle()
        assertTrue("Bに前のノートの書きかけが出た", env.drafts.draft(URI_B).isEmpty)

        coordinator.show("a.md", URI_A)
        advanceUntilIdle()

        assertEquals(MarginMemoDraft(text = "Aに書きかけ", target = SectionRef("節B")), env.drafts.draft(URI_A))
    }

    /** 保存を頼んだが書き始める前に離れた。**戻って読めたのに無ければ未受理**で、原文を残す。 */
    @Test
    fun `書き始める前に離れた送信は、戻ったときに未受理として原文を残す`() = runTest {
        val env = Env(this)
        env.trace.put(storedTrace(count = 1, path = "a.md"))
        env.trace.put(storedTrace(count = 1, path = "b.md").copy(memos = listOf(memoOf("Bのメモ"))))
        val coordinator = env.coordinator()
        coordinator.show("a.md", URI_A)
        advanceUntilIdle()

        coordinator.editMarginMemo("置く前に離れた", bodySection = null)
        coordinator.submitMarginMemo(bodySection = null)
        coordinator.show("b.md", URI_B)
        advanceUntilIdle()

        val inB = coordinator.uiState.value.marginMemoState as MarginMemoState.Ready
        assertEquals("Bの画面が更新された", MemoSaveStatus.None, inB.status)
        assertEquals(listOf("Bのメモ"), inB.memos.map { it.text })

        coordinator.show("a.md", URI_A)
        advanceUntilIdle()

        val inA = coordinator.uiState.value.marginMemoState as MarginMemoState.Ready
        assertEquals(MemoSaveStatus.Failed, inA.status)
        assertEquals("置く前に離れた", env.drafts.draft(URI_A).text)
        assertNull(env.drafts.draft(URI_A).pending)
        assertTrue(env.trace.stored("a.md")!!.memos.isEmpty())
    }

    /**
     * 書けた直後に離れて、結果を受け取れなかった。**戻って読んだ一覧で受理が分かれば消費する。**
     * 受理件数で数えていたころは、ノートを替えると件数が0に戻り、受理済みの文字が入力欄に残った。
     */
    @Test
    fun `書けた直後に離れた送信は、戻ったときに受理して入力欄を空にする`() = runTest {
        val env = Env(this)
        env.trace.put(storedTrace(count = 1, path = "a.md"))
        env.trace.put(storedTrace(count = 1, path = "b.md"))
        val coordinator = env.coordinator()
        coordinator.show("a.md", URI_A)
        advanceUntilIdle()

        coordinator.editMarginMemo("書けた直後に離れた", bodySection = null)
        env.trace.afterSave = {
            env.trace.afterSave = null
            coordinator.show("b.md", URI_B)
        }
        coordinator.submitMarginMemo(bodySection = null)
        advanceUntilIdle()

        assertEquals("書き込みが起きていない", listOf("書けた直後に離れた"), env.trace.stored("a.md")!!.memos.map { it.text })
        val inB = coordinator.uiState.value.marginMemoState as MarginMemoState.Ready
        assertEquals("Bの画面が更新された", MemoSaveStatus.None, inB.status)
        assertTrue(inB.memos.isEmpty())

        coordinator.show("a.md", URI_A)
        advanceUntilIdle()

        val inA = coordinator.uiState.value.marginMemoState as MarginMemoState.Ready
        assertEquals(MemoSaveStatus.Saved, inA.status)
        assertTrue("受理済みの文字が入力欄に残った", env.drafts.draft(URI_A).isEmpty)
    }

    /**
     * **戻ったときに痕跡を読めなくても、未受理へ落とさない**（→ lessons L47）。読めないことと無いことは違う。
     * 読めるようになったら元の送信を確かめ、**同じメモを2件にしない。**
     */
    @Test
    fun `戻って痕跡を読めなければ未確定のまま持ち、読めるようになったら重複なく受理する`() = runTest {
        listOf("読み取りの失敗", "破損").forEach { failure ->
            val env = Env(this)
            env.trace.put(storedTrace(count = 1, path = "a.md"))
            env.trace.put(storedTrace(count = 1, path = "b.md"))
            val coordinator = env.coordinator()
            coordinator.show("a.md", URI_A)
            advanceUntilIdle()
            coordinator.editMarginMemo("読めない間のメモ", bodySection = null)
            env.trace.afterSave = {
                env.trace.afterSave = null
                coordinator.show("b.md", URI_B)
            }
            coordinator.submitMarginMemo(bodySection = null)
            advanceUntilIdle()

            if (failure == "破損") env.trace.corruptPaths += "a.md" else env.trace.unreadablePaths += "a.md"
            coordinator.show("a.md", URI_A)
            advanceUntilIdle()

            val unconfirmed = coordinator.uiState.value.marginMemoState as MarginMemoState.Ready
            assertEquals("$failure を未受理と読んだ", MemoSaveStatus.Unconfirmed, unconfirmed.status)
            assertEquals("読めない間のメモ", env.drafts.draft(URI_A).text)
            assertNotNull("$failure で送信を手放した", env.drafts.draft(URI_A).pending)

            env.trace.corruptPaths.clear()
            env.trace.unreadablePaths.clear()
            coordinator.submitMarginMemo(bodySection = null)
            advanceUntilIdle()

            val confirmed = coordinator.uiState.value.marginMemoState as MarginMemoState.Ready
            assertEquals(MemoSaveStatus.Saved, confirmed.status)
            assertTrue(env.drafts.draft(URI_A).isEmpty)
            assertEquals(
                "$failure の後に同じメモを2件にした",
                1,
                env.trace.stored("a.md")!!.memos.count { it.text == "読めない間のメモ" }
            )
        }
    }

    /** **Vault を替えたら書きかけを捨てる。** 戻っても、古い Vault での送信は新しい書きかけを消さない。 */
    @Test
    fun `Vaultを行き来しても、古い送信は新しい書きかけを消さない`() = runTest {
        val env = Env(this)
        env.trace.put(storedTrace(count = 1, path = "a.md"))
        val coordinator = env.coordinator()
        coordinator.show("a.md", URI_A)
        advanceUntilIdle()

        coordinator.editMarginMemo("同じ文", bodySection = null)
        env.trace.afterSave = {
            env.trace.afterSave = null
            coordinator.onVaultChanged()
        }
        coordinator.submitMarginMemo(bodySection = null)
        advanceUntilIdle()
        assertTrue("Vault切替で書きかけが残った", env.drafts.draft(URI_A).isEmpty)

        coordinator.onVaultChanged()
        coordinator.show("a.md", URI_A)
        advanceUntilIdle()
        coordinator.editMarginMemo("同じ文", bodySection = null)
        advanceUntilIdle()

        assertEquals(MarginMemoDraft(text = "同じ文"), env.drafts.draft(URI_A))
        val ready = coordinator.uiState.value.marginMemoState as MarginMemoState.Ready
        assertEquals(MemoSaveStatus.None, ready.status)
    }

    // ── 並べ読み（→ features/margin_pane.md §5.9）──────────────────────────────

    /**
     * 右の本文は `NoteUiState` の外にあるので、リフレクションのリセット検査に掛からない。
     * ノート切替で状態と一緒に消えることを個別に固定する。
     */
    @Test
    fun `ノート切替で並べ読みの本文が消える`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        coordinator.setNoteState(successNote("# 導入\n\n本文"))
        coordinator.openSideReading(SIDE_NOTE) { "# 右の見出し\n\n右の本文" }
        advanceUntilIdle()
        assertEquals(SideReadingState.Ready(SIDE_NOTE), coordinator.uiState.value.sideReading)
        assertNotNull(coordinator.sideReadingBlocks.value)

        coordinator.onNoteChanged()

        assertEquals(SideReadingState.Idle, coordinator.uiState.value.sideReading)
        assertNull(coordinator.sideReadingBlocks.value)
    }

    /**
     * **並べ読みの間に右を書きかけにして置き、その受理で書きかけを空にできたら右を資料へ戻す**（→ features/margin_quote.md §5.6）。
     * 保存を待つ間に書き直していたら、受け取れても書きかけのまま。調停側が書きかけの規則の結果を並べ読みへ伝える。
     */
    @Test
    fun `並べ読みの間に置いたメモの受理で書きかけを空にできたら右を資料へ戻す`() = runTest {
        listOf(false, true).forEach { editWhileSaving ->
            val env = Env(this)
            env.trace.put(storedTrace(count = 1, path = "ideas/habit.md"))
            val coordinator = env.coordinator()
            coordinator.startReadingTrace("習慣について", "ideas/habit.md", null)
            coordinator.setNoteState(successNote("# 導入\n\n本文"))
            coordinator.openMarginMemoSheet()
            advanceUntilIdle()
            coordinator.dismissMarginMemoSheet()
            coordinator.openSideReading(SIDE_NOTE) { "# 右の見出し" }
            advanceUntilIdle()
            coordinator.showSideFace(SideFace.Draft)

            coordinator.editMarginMemo("右を見ながら書いた", INTRO)
            coordinator.submitMarginMemo(INTRO)
            if (editWhileSaving) coordinator.editMarginMemo("右を見ながら書いた。続き", INTRO)
            advanceUntilIdle()

            val expected = if (editWhileSaving) SideFace.Draft else SideFace.Reference
            assertEquals("保存中に書き直した=$editWhileSaving", SideReadingState.Ready(SIDE_NOTE, expected), coordinator.uiState.value.sideReading)
        }
    }

    /** 読み込み中にノートを替える。**ジョブを止める側の登録を消すと、ここが後着で落ちる。** */
    @Test
    fun `ノート切替の後に、前のノートで開いた並べ読みが後着しない`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        coordinator.setNoteState(successNote("# 導入\n\n本文"))
        val body = CompletableDeferred<String>()
        coordinator.openSideReading(SIDE_NOTE) { body.await() }
        advanceUntilIdle()
        assertEquals(SideReadingState.Loading(SIDE_NOTE), coordinator.uiState.value.sideReading)

        coordinator.onNoteChanged()
        body.complete("# 右の見出し")
        advanceUntilIdle()

        assertEquals(SideReadingState.Idle, coordinator.uiState.value.sideReading)
        assertNull(coordinator.sideReadingBlocks.value)
    }

    /** Vault を A→B→A と選び直す間に、A で開いた読み込みが届く。戻った A に古い本文を出さない。 */
    @Test
    fun `Vaultを選び直す間に届いた並べ読みを書かない`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        coordinator.setNoteState(successNote("# 導入\n\n本文"))
        val body = CompletableDeferred<String>()
        coordinator.openSideReading(SIDE_NOTE) { body.await() }
        advanceUntilIdle()

        coordinator.onVaultChanged()
        coordinator.onVaultChanged()
        body.complete("# 右の見出し")
        advanceUntilIdle()

        assertEquals(SideReadingState.Idle, coordinator.uiState.value.sideReading)
        assertNull(coordinator.sideReadingBlocks.value)
    }

    /**
     * **取り消しに従わない読み出しが、ノート切替・Vault切替の後に成功でも失敗でも終わる。** 本番の読み出しは同期の I/O で、
     * 取り消した後に例外で終わると、その例外が取り消しより優先して届く。切替後の初期状態を上書きしない。
     */
    @Test
    fun `ノートやVaultを替えた後に右の読み出しが終わっても、成功でも失敗でも書かない`() = runTest {
        val switches: List<Pair<String, (NoteSessionCoordinator) -> Unit>> = listOf(
            "ノート切替" to { it.onNoteChanged() },
            "Vault切替" to { it.onVaultChanged() }
        )
        val endings: List<Pair<String, () -> String>> = listOf(
            "成功" to { "# 右の見出し" },
            "失敗" to { throw java.io.IOException("後着の失敗") }
        )
        switches.forEach { (switchLabel, switch) ->
            endings.forEach { (endingLabel, ending) ->
                val env = Env(this)
                val coordinator = env.coordinator()
                coordinator.setNoteState(successNote("# 導入\n\n本文"))
                val finish = CompletableDeferred<() -> String>()
                coordinator.openSideReading(SIDE_NOTE) {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { finish.await()() }
                }
                advanceUntilIdle()

                switch(coordinator)
                finish.complete(ending)
                advanceUntilIdle()

                assertEquals("$switchLabel→$endingLabel", SideReadingState.Idle, coordinator.uiState.value.sideReading)
                assertNull("$switchLabel→$endingLabel", coordinator.sideReadingBlocks.value)
            }
        }
    }

    /**
     * **右は眺めるだけ。** 開いても、今のノート・訪問・履歴・要約・分野判定・余白メモのどれも動かない
     * （→ features/margin_pane.md §5.9）。
     */
    @Test
    fun `右で眺めても、今のノートと記録は何も変わらない`() = runTest {
        val env = Env(this)
        env.trace.put(storedTrace(count = 1, path = "ideas/habit.md"))
        val coordinator = env.coordinator()
        coordinator.startReadingTrace("習慣について", "ideas/habit.md", null)
        coordinator.setNoteState(successNote("# 導入\n\n本文"))
        advanceUntilIdle()
        val before = coordinator.uiState.value
        val modelBefore = coordinator.sectionModel.value
        val savesBefore = env.trace.saveAttempts

        coordinator.openSideReading(SIDE_NOTE) { "# 右の見出し\n\n右の本文" }
        advance(NoteDwellGate.DWELL_MILLIS + 1_000)

        val after = coordinator.uiState.value
        assertEquals(SideReadingState.Ready(SIDE_NOTE), after.sideReading)
        assertEquals(before.copy(sideReading = after.sideReading), after)
        assertTrue("今のノートの解析が作り直された", modelBefore === coordinator.sectionModel.value)
        assertEquals("右で開いて生成を呼んだ", 0, env.ai.generateCalls)
        assertEquals("右で開いて履歴に積んだ", emptyList<String>(), env.history.recorded)
        assertEquals("右で開いて痕跡を書いた", savesBefore, env.trace.saveAttempts)
    }

    /**
     * **右で辿っても今のノートにはならない**（→ features/desk_foundation.md §7・system/fold_experience.md §9）。
     * 右のノートの中のリンクで2枚目へ移るのも、右で開くのと同じ口を通る。今のノートの切替と訪問の記録はどちらも動かない。
     */
    @Test
    fun `右で別のノートへ辿っても、今のノートと記録は何も変わらない`() = runTest {
        val env = Env(this)
        env.trace.put(storedTrace(count = 1, path = "ideas/habit.md"))
        val coordinator = env.coordinator()
        coordinator.startReadingTrace("習慣について", "ideas/habit.md", null)
        coordinator.setNoteState(successNote("# 導入\n\n本文"))
        advanceUntilIdle()
        val before = coordinator.uiState.value
        val savesBefore = env.trace.saveAttempts

        coordinator.openSideReading(SIDE_NOTE) { "# 右の見出し\n\n[[辿った先]]" }
        advanceUntilIdle()
        coordinator.openSideReading(LINKED_SIDE_NOTE) { "# 辿った先の見出し\n\n辿った先の本文" }
        advance(NoteDwellGate.DWELL_MILLIS + 1_000)

        val after = coordinator.uiState.value
        assertEquals(SideReadingState.Ready(LINKED_SIDE_NOTE), after.sideReading)
        assertEquals(before.copy(sideReading = after.sideReading), after)
        assertEquals("右で辿って生成を呼んだ", 0, env.ai.generateCalls)
        assertEquals("右で辿って履歴に積んだ", emptyList<String>(), env.history.recorded)
        assertEquals("右で辿って痕跡を書いた", savesBefore, env.trace.saveAttempts)
    }

    /**
     * **余白のシートを開くと並べ読みを終え、閉じても戻らない**（→ features/desk_foundation.md 判断2）。
     * 全画面の間に開いて閉じる順で、通常の画面が組まれていなくても終わるよう、シートを開く口そのもので終える。
     */
    @Test
    fun `余白のシートを開くと並べ読みを終え、閉じても戻らない`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        coordinator.setNoteState(successNote("# 導入\n\n本文"))
        coordinator.openSideReading(SIDE_NOTE) { "# 右の見出し\n\n右の本文" }
        advanceUntilIdle()
        assertEquals(SideReadingState.Ready(SIDE_NOTE), coordinator.uiState.value.sideReading)

        coordinator.openMarginMemoSheet()
        assertEquals("シートを開いても並べ読みが残った", SideReadingState.Idle, coordinator.uiState.value.sideReading)
        coordinator.dismissMarginMemoSheet()
        advanceUntilIdle()

        assertEquals("シートを閉じたら並べ読みが戻った", SideReadingState.Idle, coordinator.uiState.value.sideReading)
        assertNull(coordinator.sideReadingBlocks.value)
    }

    /** **両方向のもう1つ。** 右の読み込み中にシートを開くと、後から届いた本文で並べ読みを書き戻さない。 */
    @Test
    fun `右の読み込み中に余白のシートを開くと、後から届いた本文を書かない`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        coordinator.setNoteState(successNote("# 導入\n\n本文"))
        val body = CompletableDeferred<String>()
        coordinator.openSideReading(SIDE_NOTE) { body.await() }
        advanceUntilIdle()
        assertEquals(SideReadingState.Loading(SIDE_NOTE), coordinator.uiState.value.sideReading)

        coordinator.openMarginMemoSheet()
        body.complete("# 右の見出し")
        advanceUntilIdle()

        assertEquals(SideReadingState.Idle, coordinator.uiState.value.sideReading)
        assertNull(coordinator.sideReadingBlocks.value)
        assertTrue("シートが出ていない", coordinator.uiState.value.isMarginMemoSheetVisible)
    }

    // ── 全節の要約（本番と同じ入口から）────────────────────────────────

    /** 今の節から順に、**今の本文の解析から**作る。固有の本文が短い節は作らない。 */
    @Test
    fun `全節を頼むと今の節から順に作り、短い節は作らない`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        coordinator.setNoteState(successNote("# A\n\n${longBody("A本文")}\n\n# 短\n\n短い\n\n# B\n\n${longBody("B本文")}"))
        advanceUntilIdle()

        coordinator.requestAllSectionSummaries(SectionRef("B"), quietly = true)
        advanceUntilIdle()
        assertTrue("今の節から始めていない", "B本文" in env.ai.lastPrompt!!)

        env.ai.completeAll("Bの要約")
        advanceUntilIdle()
        assertTrue("残りの節へ回っていない", "A本文" in env.ai.lastPrompt!!)
        env.ai.completeAll("Aの要約")
        advanceUntilIdle()

        val chat = coordinator.uiState.value.sectionChat
        assertEquals(listOf(SectionRef("B"), SectionRef("A")), chat.batch?.targets)
        assertEquals("Aの要約", chat.summaryOf(SectionRef("A"))?.summary)
        assertNull(chat.summaryOf(SectionRef("短")))
        assertEquals(SectionBatchStatus.Ready, sectionBatchStatus(chat))
    }

    /** **押しても何も起きない入口にしない。** 全部の節が線より短いノートでは今の節だけを作る。 */
    @Test
    fun `作れる節が1つも無いノートでは今の節だけを作る`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        coordinator.setNoteState(successNote("# 短1\n\n短い\n\n# 短2\n\nとても短い"))
        advanceUntilIdle()

        coordinator.requestAllSectionSummaries(SectionRef("短2"), quietly = true)
        advanceUntilIdle()
        env.ai.completeAll("短2の要約")
        advanceUntilIdle()

        val chat = coordinator.uiState.value.sectionChat
        assertEquals(listOf(SectionRef("短2")), chat.batch?.targets)
        assertEquals("短2の要約", chat.summaryOf(SectionRef("短2"))?.summary)
        assertEquals(1, env.ai.generateCalls)
    }

    /** **端末AIが使えない理由は押した時点の今の節に出す。** 面は今の節を映すので、作る節の先頭に出すと見えない。 */
    @Test
    fun `端末AIが使えない理由は、作らない短い節でも今の節に出す`() = runTest {
        val env = Env(this)
        env.ai.availability = AiAvailability.Unsupported
        val coordinator = env.coordinator()
        coordinator.setNoteState(successNote("# 短\n\n短い\n\n# B\n\n${longBody("B本文")}"))
        advanceUntilIdle()

        coordinator.requestAllSectionSummaries(SectionRef("短"), quietly = true)
        advanceUntilIdle()

        val chat = coordinator.uiState.value.sectionChat
        assertTrue(chat.summaryOf(SectionRef("短"))?.summaryProblem is SectionChatProblem.AiStatus)
        assertTrue(chat.summaryOf(SectionRef("短"))?.noticePending == true)
        assertNull(chat.summaryOf(SectionRef("B")))
        assertEquals(0, env.ai.generateCalls)
    }

    /** **要約に添えた理由の再試行は全節を頼み直す。** この節には作るものが無く、1節の再試行では何も起きない。 */
    @Test
    fun `要約に理由を添えた節の再試行は全節を頼み直す`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        coordinator.setNoteState(successNote("# A\n\n${longBody("A本文")}\n\n# B\n\n${longBody("B本文")}"))
        advanceUntilIdle()
        coordinator.requestSectionSummary(SectionRef("A"))
        advanceUntilIdle()
        env.ai.completeAll("Aの要約")
        advanceUntilIdle()

        env.ai.availability = AiAvailability.TemporarilyUnavailable(IllegalStateException("一時的"))
        coordinator.requestAllSectionSummaries(SectionRef("A"), quietly = false)
        advanceUntilIdle()
        val noticed = requireNotNull(coordinator.uiState.value.sectionChat.summaryOf(SectionRef("A")))
        assertTrue(noticed.summaryProblem is SectionChatProblem.AiStatus)
        assertEquals("Aの要約", noticed.summary)

        env.ai.availability = AiAvailability.Ready
        coordinator.retrySectionSummary(SectionRef("A"))
        advanceUntilIdle()
        assertTrue("全節を頼み直していない", coordinator.uiState.value.sectionChat.isBatchRunning)
        assertTrue("B本文" in env.ai.lastPrompt!!)
        env.ai.completeAll("Bの要約")
        advanceUntilIdle()

        val chat = coordinator.uiState.value.sectionChat
        assertNull("古い理由が残った", chat.summaryOf(SectionRef("A"))?.summaryProblem)
        assertEquals("Bの要約", chat.summaryOf(SectionRef("B"))?.summary)
        assertEquals(SectionBatchStatus.Ready, sectionBatchStatus(chat))
    }

    /** **解析し直している間に頼んでも、前の本文から作らない。** 走行の印も立たない。 */
    @Test
    fun `本文を解析し直している間に全節を頼んでも、前の本文から作らない`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        coordinator.setNoteState(successNote("# B\n\n${longBody("OLD_TEXT")}"))
        advanceUntilIdle()

        coordinator.applyReloadedBody(TARGET_URI, successNote("# B\n\n${longBody("NEW_TEXT")}"))
        coordinator.requestAllSectionSummaries(SectionRef("B"), quietly = true)
        advanceUntilIdle()
        assertEquals(SectionChatState(), coordinator.uiState.value.sectionChat)

        coordinator.requestAllSectionSummaries(SectionRef("B"), quietly = true)
        advanceUntilIdle()
        assertTrue("NEW_TEXT" in env.ai.lastPrompt!!)
        assertFalse(env.ai.prompts.any { "OLD_TEXT" in it })
        env.ai.completeAll("要約")
        advanceUntilIdle()
    }

    /** **切替の3経路（ノート・Vault・蒸留の差し替え）で全節を止めて捨てる。** 後着も書かず、列も進まない。 */
    @Test
    fun `ノート切替とVault切替と蒸留の差し替えで全節を止めて捨てる`() = runTest {
        val stops: List<Pair<String, (NoteSessionCoordinator) -> Unit>> = listOf(
            "ノート切替" to { it.onNoteChanged() },
            "Vault切替" to { it.onVaultChanged() },
            "蒸留の差し替え" to { it.applyReloadedBody(TARGET_URI, successNote("# A\n\n${longBody("新しいA")}")) }
        )
        stops.forEach { (name, stop) ->
            val env = Env(this)
            val coordinator = env.coordinator()
            coordinator.setNoteState(successNote("# A\n\n${longBody("A本文")}\n\n# B\n\n${longBody("B本文")}"))
            advanceUntilIdle()
            coordinator.requestAllSectionSummaries(SectionRef("A"), quietly = false)
            advanceUntilIdle()
            assertTrue("$name: 走っていない", coordinator.uiState.value.sectionChat.isBatchRunning)
            val calls = env.ai.generateCalls

            stop(coordinator)
            assertEquals("$name: 状態が残った", SectionChatState(), coordinator.uiState.value.sectionChat)

            env.ai.completeAll("後着")
            advanceUntilIdle()
            assertEquals("$name: 後着を書いた", SectionChatState(), coordinator.uiState.value.sectionChat)
            assertEquals("$name: 列が進んだ", calls, env.ai.generateCalls)
        }
    }

    /** **背面の合図は調停側から届く。** 冊子では止めない（AICore は断らない）。 */
    @Test
    fun `背面の間は全節が次の節へ進まず、冊子では進む`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        coordinator.setNoteState(successNote("# A\n\n${longBody("A本文")}\n\n# B\n\n${longBody("B本文")}\n\n# C\n\n${longBody("C本文")}"))
        advanceUntilIdle()
        coordinator.requestAllSectionSummaries(SectionRef("A"), quietly = false)
        advanceUntilIdle()

        coordinator.pauseReadingTrace(ReadingPauseReason.Booklet)
        env.ai.completeAll("Aの要約")
        advanceUntilIdle()
        assertTrue("冊子で止まった", "B本文" in env.ai.lastPrompt!!)

        coordinator.pauseReadingTrace(ReadingPauseReason.AppBackground)
        env.ai.completeAll("Bの要約")
        advanceUntilIdle()
        assertFalse("背面で次の節を始めた", "C本文" in env.ai.lastPrompt!!)

        coordinator.resumeReadingTrace(ReadingPauseReason.AppBackground)
        advanceUntilIdle()
        assertTrue("前面へ戻っても再開しない", "C本文" in env.ai.lastPrompt!!)
        env.ai.completeAll("Cの要約")
        advanceUntilIdle()
        coordinator.resumeReadingTrace(ReadingPauseReason.Booklet)
    }

    @Test
    fun `全節の口は調停側から届く`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        coordinator.setNoteState(successNote("# A\n\n${longBody("A本文")}\n\n# B\n\n${longBody("B本文")}\n\n# C\n\n${longBody("C本文")}"))
        advanceUntilIdle()
        coordinator.requestAllSectionSummaries(SectionRef("A"), quietly = false)
        advanceUntilIdle()

        coordinator.onSummaryFaceSectionChanged(SectionRef("C"))
        env.ai.completeAll("Aの要約")
        advanceUntilIdle()
        assertTrue("読む位置の節を次に作っていない", "C本文" in env.ai.lastPrompt!!)

        coordinator.stopAllSectionSummaries()
        val chat = coordinator.uiState.value.sectionChat
        assertFalse(chat.isBatchRunning)
        assertEquals(SectionBatchStatus.Partial(1, 3), sectionBatchStatus(chat))
    }

    private fun longBody(mark: String) = mark + "。" + "本文".repeat(60)

    /** **両方向の1つ目。** 部分要約の生成中に右で開いても戻っても、生成は止まらない。 */
    @Test
    fun `部分要約の生成中に並べ読みを開いて戻っても、生成は止まらない`() = runTest {
        val env = Env(this)
        val coordinator = env.coordinator()
        coordinator.setNoteState(successNote("# 導入\n\n本文"))
        advanceUntilIdle()
        coordinator.requestSectionSummary(INTRO)
        advanceUntilIdle()
        assertTrue("要約が生成中でない", coordinator.uiState.value.sectionChat.summaryOf(INTRO)!!.isSummaryLoading)

        coordinator.openSideReading(SIDE_NOTE) { "# 右の見出し" }
        advanceUntilIdle()
        assertEquals(SideReadingState.Ready(SIDE_NOTE), coordinator.uiState.value.sideReading)
        coordinator.closeSideReading()
        assertTrue("並べ読みで生成が止まった", coordinator.uiState.value.sectionChat.summaryOf(INTRO)!!.isSummaryLoading)

        env.ai.completeAll("導入の要約")
        advanceUntilIdle()
        assertEquals("導入の要約", coordinator.uiState.value.sectionChat.summaryOf(INTRO)?.summary)
        assertEquals(SideReadingState.Idle, coordinator.uiState.value.sideReading)
    }

    /** **両方向の2つ目。** 右の読み込み中にメモを置いても、保存も読み込みも止まらない。 */
    @Test
    fun `並べ読みの読み込み中にメモを置いても、保存も読み込みも止まらない`() = runTest {
        val env = Env(this)
        env.trace.put(storedTrace(count = 1, path = "ideas/habit.md"))
        val coordinator = env.coordinator()
        coordinator.startReadingTrace("習慣について", "ideas/habit.md", null)
        coordinator.setNoteState(successNote("# 導入\n\n本文"))
        advanceUntilIdle()
        val body = CompletableDeferred<String>()
        coordinator.openSideReading(SIDE_NOTE) { body.await() }
        advanceUntilIdle()

        coordinator.editMarginMemo("右を待ちながら書いた", INTRO)
        coordinator.submitMarginMemo(INTRO)
        advanceUntilIdle()
        val ready = coordinator.uiState.value.marginMemoState as MarginMemoState.Ready
        assertEquals(MemoSaveStatus.Saved, ready.status)
        assertEquals(listOf("右を待ちながら書いた"), ready.memos.map { it.text })
        assertEquals(SideReadingState.Loading(SIDE_NOTE), coordinator.uiState.value.sideReading)

        body.complete("# 右の見出し")
        advanceUntilIdle()
        assertEquals(SideReadingState.Ready(SIDE_NOTE), coordinator.uiState.value.sideReading)
    }

    /** ノートを開いて本文を出す（ノート切替の契約を通す）。本文には見出しが2つある。 */
    private fun NoteSessionCoordinator.show(path: String, uri: String) {
        onNoteChanged()
        startReadingTrace(path, path, null)
        setNoteState(NoteState.Success(title = path, content = "冒頭\n\n# 節B\n\n本文\n\n# 節C\n\n続き", targetUri = uri))
    }

    private companion object {
        const val TARGET_URI = "content://vault/note.md"
        const val URI_A = "content://vault/a.md"
        const val URI_B = "content://vault/b.md"

        /** `# 導入` の節。部分要約とメモが同じ節を扱う両方向のテストで使う。 */
        val INTRO = SectionRef("導入")

        /** 並べ読みで右に開く関連ノート。 */
        val SIDE_NOTE = RelatedNote(title = "右のノート", ref = DocumentRef("content://vault/side.md"), isWikilinked = false)
        val LINKED_SIDE_NOTE = RelatedNote(title = "辿った先", ref = DocumentRef("content://vault/linked.md"), isWikilinked = true)

        /** 反証の一文の今のノートと、関連ノート（[SIDE_NOTE]）の本文の1文。 */
        const val REBUTTAL_CURRENT = "睡眠は朝の光で整う。夜更かしをしても朝に光を浴びれば戻る。"
        const val REBUTTAL_CLAIM = "睡眠は朝の光では整わない。"

        /** 問いも古い前提も無い本文。読了の枠はノートの要約になる。 */
        const val PLAIN = "これは説明だけの本文である。"

        const val CRYSTAL_NOTE_PATH = "ideas/habit.md"
        const val CRYSTAL_NOTE_TITLE = "習慣について"
        const val CRYSTAL_ANSWER = "選択: N1, N2\n結晶: どれも習慣を小さく始める工夫を扱っている。"

        /** 途中まで読んだ位置を求められるだけのブロックを持つ本文。 */
        val CRYSTAL_NOTE_BODY = buildString {
            append("# 導入\n\n")
            (1..5).forEach { append("導入の段落${it}。習慣は小さく始めると続く。\n\n") }
            append("# 結論\n\n")
            (1..5).forEach { append("結論の段落${it}。毎日同じ時刻に行う。\n\n") }
        }
    }

    /**
     * 蒸留が本文を書き終えたら、画面用の読み直しの成否に関わらず、走査の一覧を捨てて知識索引に読み直すと控えさせる
     * （→ docs/dev/system/knowledge_index.md §3 の手順4）。表示中でないノートの復元でも届く。
     */
    @Test
    fun `蒸留が本文を書き終えたら、走査の一覧を捨て、知識索引に読み直すと控えさせる`() = runTest {
        val env = Env(this)
        env.distill.restoreResult = DistillRecoveryResolutionResult.Restored("content://other", "hash")
        val store = RecordingKnowledgeIndexStore()
        var expired = 0
        val coordinator = env.coordinator(knowledgeIndexStore = store, expireNoteScan = { expired++ })

        coordinator.restoreDistillOriginal()
        advanceUntilIdle()

        assertEquals(1, expired)
        assertEquals(listOf("content://other"), store.rewritten)
    }

    /** 書いている途中に画面のスコープが破棄されても、書き終えた控えは置き場に残る（走査を頼むのは次に Vault を開いたとき）。 */
    @Test
    fun `復元の途中で画面のスコープが破棄されても、書き終えた控えは置き場に残る`() = runTest {
        val env = Env(this)
        val uiScope = CoroutineScope(StandardTestDispatcher(testScheduler) + Job())
        env.distill.restoreResult = DistillRecoveryResolutionResult.Restored("content://other", "hash")
        env.distill.duringRestore = { uiScope.cancel() }
        val store = RecordingKnowledgeIndexStore()
        var expired = 0
        val coordinator = env.coordinator(uiScope = uiScope, knowledgeIndexStore = store, expireNoteScan = { expired++ })

        coordinator.restoreDistillOriginal()
        advanceUntilIdle()

        assertEquals(listOf("content://other"), store.rewritten)
        assertEquals("破棄されたスコープでは走査を頼まない", 0, expired)
    }

    // ── このノートのバックナンバー（→ docs/dev/features/backlinks.md） ───────────

    /**
     * ノートを開いたら引き、走査の公開を受けたら引き直し、ノートを替えたら落とす。本文が出る前に届いた公開では引かない。
     * 索引の進み具合は Vault を開いたときから出す。
     */
    @Test
    fun `バックナンバーはノートを開いたときと公開を受けたときに引き、ノートを替えたら落とす`() = runTest {
        val env = Env(this)
        val store = RecordingKnowledgeIndexStore()
        val current = NoteFile(name = "習慣.md", ref = DocumentRef("content://vault/習慣.md"), lastModified = 1L, vaultRelativePath = "習慣.md")
        val source = NoteFile(name = "日記.md", ref = DocumentRef("content://vault/日記.md"), lastModified = 1L, vaultRelativePath = "日記.md")
        store.candidates = listOf(
            BacklinkCandidate("日記.md", 0, IndexedLinkKind.NAME, "習慣", null, null, 0, "習慣 を読む。", 0..1, 2)
        )
        val coordinator = env.coordinator(knowledgeIndexStore = store, noteLinkIndex = { NoteLinkIndex(listOf(current, source)) })

        coordinator.onVaultRestored()
        advanceUntilIdle()
        assertEquals(KnowledgeIndexProgress.Building(0, 0), coordinator.uiState.value.knowledgeIndexProgress)

        coordinator.onNoteChanged()
        coordinator.onScanPublished(PublishedNoteScan(listOf(current, source), NoteScanKind.COMPLETE, 1L, coordinator.vaultGeneration))
        advanceUntilIdle()
        assertEquals("本文が出る前は引かない", BacklinksState.Idle, coordinator.uiState.value.backlinks)

        coordinator.setNoteState(NoteState.Success(title = "習慣", content = "本文", targetUri = current.ref.value))
        advanceUntilIdle()
        assertEquals(listOf("日記.md"), (coordinator.uiState.value.backlinks as BacklinksState.Ready).rows.map { it.note.title })

        store.candidates = null
        coordinator.onScanPublished(PublishedNoteScan(listOf(current, source), NoteScanKind.COMPLETE, 2L, coordinator.vaultGeneration))
        advanceUntilIdle()
        assertEquals("公開を受けたら引き直す", BacklinksState.Unavailable, coordinator.uiState.value.backlinks)

        coordinator.onNoteChanged()
        advanceUntilIdle()
        assertEquals(BacklinksState.Idle, coordinator.uiState.value.backlinks)
    }

    /** ノートを替えたら、引いている途中の照会を契約（[NoteSessionCoordinator.cancelNoteScopedJobs]）が止める。次の本文が出る前に前のノートの行を出さない。 */
    @Test
    fun `ノートを替えたら引いている途中の照会を止め、次の本文が出る前に前のノートの行を書かない`() = runTest {
        val env = Env(this)
        val store = RecordingKnowledgeIndexStore()
        val current = NoteFile(name = "習慣.md", ref = DocumentRef("content://vault/習慣.md"), lastModified = 1L, vaultRelativePath = "習慣.md")
        val source = NoteFile(name = "日記.md", ref = DocumentRef("content://vault/日記.md"), lastModified = 1L, vaultRelativePath = "日記.md")
        store.candidates = listOf(
            BacklinkCandidate("日記.md", 0, IndexedLinkKind.NAME, "習慣", null, null, 0, "習慣 を読む。", 0..1, 2)
        )
        val held = CompletableDeferred<Unit>()
        store.beforeCandidates = { held.await() }
        val coordinator = env.coordinator(knowledgeIndexStore = store, noteLinkIndex = { NoteLinkIndex(listOf(current, source)) })
        coordinator.onScanPublished(PublishedNoteScan(listOf(current, source), NoteScanKind.COMPLETE, 1L, coordinator.vaultGeneration))
        coordinator.setNoteState(NoteState.Success(title = "習慣", content = "本文", targetUri = current.ref.value))
        runCurrent()

        coordinator.onNoteChanged()
        held.complete(Unit)
        advanceUntilIdle()

        assertEquals(BacklinksState.Idle, coordinator.uiState.value.backlinks)
    }

    private class Env(
        private val scope: TestScope,
        private val clock: TestClock = TestClock()
    ) {
        val ai = FakeAiClient.deferred()
        val vault = FakeVaultBrowser(handle = null)
        val history = FakeHistoryStore()
        val distill = FakeDistillPersistence()
        /** 痕跡の置き場。**失敗・読めない・書き込み中の割り込みを起こせる**共有の偽物を使う。 */
        val trace = FakePersistence()

        /** 再会カードの前後の要約の保存。 */
        val passageCache = InMemorySummaryCache()

        /** 分野の確定の永続。**読込回数を数える**（起動復元から読むかを見るため）。 */
        val noteFields = CountingNoteFieldStore()

        /** 結晶の置き場と材料の控え。 */
        val crystals = InMemoryCrystalStore()
        val crystalMaterials = InMemoryCrystalMaterials()

        /** 要約の保存。**結晶の順序を見るテストが保存済みの要約を仕込む**ために外へ出す。 */
        val summaryCache = InMemorySummaryCache()

        /** 余白メモの書きかけ。**Vault 単位**なので、ノートを替えても残ることを外から確かめる。 */
        val drafts = InMemoryMarginMemoDrafts()

        fun coordinator(
            cancelHostJobs: () -> Unit = {},
            initialState: NoteUiState = NoteUiState(),
            // 画面側のスコープ。**痕跡の書き出しだけはこちらに載らない**ことを確かめるときに分ける。
            uiScope: CoroutineScope = scope,
            // 訪問の保存を載せるスコープ。**別のスケジューラにすると、保存を止めたまま照合を待たせられる。**
            persistScope: CoroutineScope = scope,
            knowledgeIndexStore: KnowledgeIndexStore? = null,
            expireNoteScan: () -> Unit = {},
            noteLinkIndex: () -> NoteLinkIndex = { NoteLinkIndex.EMPTY }
        ) = NoteSessionCoordinator(
            scope = uiScope,
            persistScope = persistScope,
            repository = NoteRepository(),
            vaultBrowser = vault,
            aiClient = ai,
            summarizeUseCase = SummarizeUseCase(
                ai,
                summaryCache,
                excerptDispatcher = StandardTestDispatcher(scope.testScheduler)
            ),
            searchPickerUseCase = SearchPickerUseCase(ai),
            distillPersistence = distill,
            readingTracePersistence = trace,
            heldMemoStore = emptyHeldMemos(),
            traceWriteMutex = Mutex(),
            reunionPassageCache = passageCache,
            crystalPersistence = crystals,
            crystalMaterials = crystalMaterials,
            marginMemoDrafts = drafts,
            exploreQuery = InMemoryExploreQuery(),
            history = history,
            currentVaultKey = { "vault-a" },
            noteFieldStore = noteFields,
            knowledgeIndexStore = knowledgeIndexStore,
            expireNoteScan = expireNoteScan,
            noteLinkIndex = noteLinkIndex,
            onModelReady = { _, _ -> },
            reloadBody = { _, _ -> false },
            cancelHostJobs = cancelHostJobs,
            initialState = initialState,
            clock = clock::now,
            // 結晶の材料の線は、テストスケジューラの時刻で読んだ時間を測る。
            elapsedMillis = { scope.testScheduler.currentTime },
            // 痕跡I/Oもテストスケジューラに載せて、照合が走行中のまま切り替える状況を作る。
            ioDispatcher = StandardTestDispatcher(scope.testScheduler),
            // 表示用Markdownの解析も同様。解析中に切り替える状況を作れるようにする。
            parseDispatcher = StandardTestDispatcher(scope.testScheduler)
        )
    }

    private class TestClock {
        private var now = 0L
        fun now(): Long = now
        fun advance(millis: Long) {
            now += millis
        }
    }

    /** 分野の確定の永続の代わり。**読込回数**と中身だけを見る。 */
private class CountingNoteFieldStore : NoteFieldStore {
    val entries = LinkedHashMap<String, NoteFieldClassification.Confirmed>()
    var loads = 0

    override fun load(vaultKey: String): Map<String, NoteFieldClassification.Confirmed> {
        loads++
        return entries.toMap()
    }

    override fun save(vaultKey: String, pathKey: String, confirmed: NoteFieldClassification.Confirmed) {
        entries[pathKey] = confirmed
    }

    override fun clear(vaultKey: String) = entries.clear()
}

private class FakeHistoryStore : HistoryStore {
        var clearCount = 0
            private set

        /** 記録されたタイトル。**冊子の取消で「記録が始まらない」ことを見るのに使う。** */
        val recorded = mutableListOf<String>()

        override fun load(): List<HistoryEntry> = emptyList()
        override fun record(title: String, ref: DocumentRef): List<HistoryEntry> {
            recorded += title
            return emptyList()
        }
        override fun clear() {
            clearCount++
        }
    }

    private class FakeDistillPersistence : DistillPersistence {
        override fun write(request: DistillWriteRequest): DistillWriteResult =
            DistillWriteResult.Success(sha256Hex(request.outputBytes), request.outputBytes.size)
        override fun assessPendingRecovery(): DistillRecoveryAssessment = DistillRecoveryAssessment.None
        override fun discardResolvedRecovery(assessment: DistillRecoveryAssessment): Boolean = true
        override fun discardPendingRecovery(): Boolean = true
        override fun pendingOriginal(): PendingDistillOriginal? = null
        var restoreResult: DistillRecoveryResolutionResult = DistillRecoveryResolutionResult.NoValidRecord
        /** 復元の I/O の途中で起こすこと（画面のスコープを破棄するなど）。 */
        var duringRestore: () -> Unit = {}
        override fun restoreOriginal(): DistillRecoveryResolutionResult {
            duringRestore()
            return restoreResult
        }
    }

    /** 知識索引の置き場の代わり。**読み直すと控えた参照**を記録し、バックリンクの照会には [candidates] を返す。 */
    private class RecordingKnowledgeIndexStore : KnowledgeIndexStore {
        val rewritten = mutableListOf<String>()
        var candidates: List<BacklinkCandidate>? = null
        var beforeCandidates: suspend () -> Unit = {}
        override suspend fun openVault(vaultKey: String) = KnowledgeIndexSnapshot(emptyMap(), emptyMap(), firstBuildDone = false)
        override fun markRewrittenNow(documentRef: String) {
            rewritten += documentRef
        }
        override suspend fun applyRead(vaultKey: String, note: IndexedNoteRecord, links: List<IndexedLink>, writeNumberAtRead: Long?) = true
        override suspend fun deleteNotes(vaultKey: String, relativePaths: List<String>) = Unit
        override suspend fun forgetMarks(vaultKey: String, documentRefs: List<String>) = Unit
        override suspend fun clearMark(vaultKey: String, documentRef: String, writeNumber: Long) = Unit
        override suspend fun markFirstBuildDone(vaultKey: String) = Unit
        override suspend fun backlinkLinks(vaultKey: String, nameKey: String, relativePath: String): BacklinkLinks? {
            beforeCandidates()
            return candidates?.let { BacklinkLinks(it, outgoing = emptyList()) }
        }
    }
}
