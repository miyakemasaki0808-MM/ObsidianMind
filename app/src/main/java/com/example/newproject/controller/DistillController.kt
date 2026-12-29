package com.example.newproject.controller

import com.example.newproject.domain.FailureScene
import com.example.newproject.domain.failureText
import com.example.newproject.data.DistillPersistence
import com.example.newproject.data.DistillRecoveryAssessment
import com.example.newproject.data.DistillRecoveryResolutionResult
import com.example.newproject.data.DistillWriteRequest
import com.example.newproject.data.DistillWriteResult
import com.example.newproject.model.state.DistillCandidateItem
import com.example.newproject.model.state.DistillRangeEdge
import com.example.newproject.model.state.DistillRangeEdgeMove
import com.example.newproject.model.state.DistillRangePreset
import com.example.newproject.model.state.DistillRecoveryKind
import com.example.newproject.model.state.DistillState
import com.example.newproject.model.state.NoteState
import com.example.newproject.model.DistillStateWriter
import com.example.newproject.ai.AiAvailability
import com.example.newproject.ai.AiClient
import com.example.newproject.ai.PromptBuilder
import com.example.newproject.model.DistillCandidate
import com.example.newproject.model.DistillConfirmedRange
import com.example.newproject.model.DistillLimits
import com.example.newproject.model.DistillSentence
import com.example.newproject.model.DistillSourceModel
import com.example.newproject.model.DistillTextRange
import com.example.newproject.domain.aiStatusNotice
import com.example.newproject.domain.applyDistillBold
import com.example.newproject.domain.availableDistillEdgeMoves
import com.example.newproject.domain.buildDistillSourceModel
import com.example.newproject.domain.distillProtectedSpansWithin
import com.example.newproject.domain.hasOverlappingDistillRanges
import com.example.newproject.domain.isWithinDistillBoldLimit
import com.example.newproject.domain.nudgeDistillRangeEdge
import com.example.newproject.domain.parseDistillResponseIds
import com.example.newproject.domain.DistillRangeOption
import com.example.newproject.domain.presetRangesFor
import com.example.newproject.domain.projectedBoldRatio
import com.example.newproject.domain.resolveOverlaps
import com.example.newproject.domain.selectDistillCandidates
import com.example.newproject.domain.snapDistillRangeEdge
import com.google.mlkit.genai.common.DownloadStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Reflectの蒸留分析・候補選択・保存・復旧を1つのrequestIdで直列化する。 */
internal class DistillController(
    private val scope: CoroutineScope,
    private val aiClient: AiClient,
    private val state: DistillStateWriter,
    private val currentNote: () -> NoteState.Success?,
    private val persistence: DistillPersistence,
    private val reloadBody: suspend (targetUri: String, expectedHash: String?) -> Boolean,
    /**
     * 本文を書き終えた（保存・保存前の本文への復元）。**I/O のスレッドから、書き込みの完了の直後に呼ぶ** —
     * 戻った後はノート切替の取り消しで止まりうるうえ、画面用の読み直しの成否と切り離すため（→ docs/dev/system/knowledge_index.md §3 の手順4）。
     * 受ける側は Main へ移してから状態に触る。
     */
    private val onBodyWritten: (targetUri: String) -> Unit = {},
    private val analysisDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private data class AnalysisInput(
        val title: String,
        val content: String,
        val targetUri: String,
        val baselineHash: String
    )

    private data class ActiveSession(
        val requestId: Long,
        val input: AnalysisInput,
        val model: DistillSourceModel,
        val candidatesById: Map<String, DistillCandidate>,
        /**
         * 候補ID → 実際に `**` を挿す範囲。**未調整なら提案範囲と同じ。**
         *
         * **提案範囲（`sentence.range`）を上書きしない。** 段はここから引くので、上書きすると
         * 段のボタンで元の範囲へ戻れなくなる。原文offsetを持つのでUI状態へは出さない。
         *
         * **シートを閉じても消えない。** 破棄の契機は候補セッションのキャンセル・再解析・
         * ノート切替・保存完了の4つだけで、閉じることは破棄ではない。
         */
        val confirmedRanges: Map<String, DistillConfirmedRange>,
        /**
         * 候補ID → 選べる段。**セッション中は変わらないので1度だけ引く。**
         *
         * 段の導出は `model.sentences` を舐めるので入力サイズに比例する。
         * **自由範囲のドラッグは指の動きに合わせて候補状態を作り直す**ので、
         * ここで毎回引くと大きなノートでフレームごとに候補数×文数が走る。
         */
        val presetOptionsById: Map<String, List<DistillRangeOption>>,
        /** 競合の後に本文を読み直している間だけ持つ、元の競合の表示。読み直しを止めたら、ここへ戻す。 */
        val reloadingAfter: DistillState.Conflict? = null
    )

    private var activeRequestId = 0L
    private var job: Job? = null
    private var pendingDownload: AnalysisInput? = null
    private var session: ActiveSession? = null

    /**
     * 復旧確認の追跡Job。**分析（[job]・[activeRequestId]）とは寿命が違う**ので別に持つ。
     *
     * 復旧レコードはアプリ内部ストレージにある未解決1件で、ノートにもVaultにも紐づかない。
     * したがってノート切替では止めてはならず（[cancelForNoteChange] は触らない）、
     * 取り下げの契機は「次の [checkRecovery] が始まったとき」だけである。
     * 分析側の世代へ相乗りさせると、確認中にユーザーが蒸留を始めただけで
     * データ安全性の警告が捨てられてしまう。
     */
    private var recoveryJob: Job? = null

    /**
     * 分析を始めてよい表示か。**始める口（[start]・[retry]）は、表示を書き換える前にどちらもこれを見る。**
     * 前の表示のボタンは描き直されるまで押せるので、走っている間の連打と、復旧の警告に替わった直後の操作が届く。
     * 警告を消すと、保存前の本文へ戻す口も書き出す口も画面から無くなる。
     */
    private val canBegin: Boolean
        get() = when (state.current) {
            is DistillState.Analyzing, is DistillState.Downloading, is DistillState.Saving, is DistillState.RecoveryRequired -> false
            else -> true
        }

    fun start() {
        if (!canBegin) return

        val note = currentNote()
        if (note == null) {
            update(DistillState.Error("ノートを開くと使えます。", canRetry = false))
            return
        }
        note.distillUnavailableReason?.let { reason ->
            update(DistillState.Unavailable(reason))
            return
        }
        val hash = note.originalHash
        if (note.targetUri.isBlank() || hash == null) {
            update(DistillState.Unavailable("このノートは蒸留用の安全確認情報を取得できません。"))
            return
        }

        val input = AnalysisInput(note.title, note.content, note.targetUri, hash)
        val requestId = ++activeRequestId
        pendingDownload = null
        session = null
        update(DistillState.Analyzing(note.title))
        job?.cancel()
        job = scope.launch {
            try {
                when (val availability = aiClient.checkAvailability()) {
                    AiAvailability.Ready -> analyze(requestId, input)
                    AiAvailability.NeedsDownload -> ifCurrent(requestId) {
                        pendingDownload = input
                        updateAiNotice(availability)
                    }
                    // **DL中は待つだけ。** `downloadModel()` を呼んで合流はできない
                    // （→ AiAvailability.Downloading）。CTAも出さないので、
                    // ユーザーは完了後にもう一度押すことになる。
                    // 非対応は再試行を出さず、一時的な不可は出す。畳むとどちらかが必ず誤る。
                    AiAvailability.Downloading,
                    AiAvailability.Unsupported,
                    is AiAvailability.TemporarilyUnavailable -> ifCurrent(requestId) {
                        pendingDownload = null
                        updateAiNotice(availability)
                    }
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                ifCurrent(requestId) {
                    update(DistillState.Error(failureText(error, FailureScene.DistillStart)))
                }
            }
        }
    }

    fun downloadModelAndResume() {
        val input = pendingDownload ?: return
        val requestId = activeRequestId
        job?.cancel()
        job = scope.launch { collectDownload(requestId, input) }
    }

    /**
     * DLの進捗を購読し、完了したら分析へ進む。
     *
     * **呼ぶのは [downloadModelAndResume] だけ**、つまり
     * [AiAvailability.NeedsDownload]（＝`DOWNLOADABLE`）を見てユーザーが承諾した後に限る。
     * 既にDL中の状態からここへ来てはいけない理由は [AiAvailability.Downloading] にある。
     */
    private suspend fun collectDownload(requestId: Long, input: AnalysisInput) {
        update(DistillState.Downloading(input.title, downloaded = -1L, total = 0L))
        try {
            aiClient.downloadModel().collect { status ->
                if (!isCurrent(requestId)) return@collect
                when (status) {
                    is DownloadStatus.DownloadStarted -> update(
                        DistillState.Downloading(input.title, 0L, status.bytesToDownload)
                    )
                    is DownloadStatus.DownloadProgress -> {
                        val total = (state.current as? DistillState.Downloading)?.total ?: 0L
                        update(DistillState.Downloading(input.title, status.totalBytesDownloaded, total))
                    }
                    is DownloadStatus.DownloadCompleted -> {
                        pendingDownload = null
                        update(DistillState.Analyzing(input.title))
                        analyze(requestId, input)
                    }
                    is DownloadStatus.DownloadFailed -> update(
                        DistillState.Error(failureText(status.e, FailureScene.ModelDownload))
                    )
                }
            }
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            ifCurrent(requestId) {
                update(DistillState.Error(failureText(error, FailureScene.ModelDownload)))
            }
        }
    }

    /**
     * 端末AIの状態を、蒸留パネルが描ける形へ移す。
     *
     * `aiStatusNotice()` が全域関数なので、状態が増えても取りこぼしはここで起きない。
     * [AiAvailability.Ready] だけが null を返すが、その枝はここへ来ない。
     */
    private fun updateAiNotice(availability: AiAvailability) {
        val notice = aiStatusNotice(availability, DISTILL_FEATURE_LABEL) ?: return
        update(DistillState.AiNotice(notice))
    }

    private suspend fun analyze(requestId: Long, input: AnalysisInput) {
        val prepared = withContext(analysisDispatcher) {
            val model = buildDistillSourceModel(input.content)
            val candidates = selectDistillCandidates(model, input.title)
            Triple(model, candidates, PromptBuilder.buildDistillPrompt(input.title, candidates))
        }
        if (!isCurrent(requestId)) return
        val (model, _, prompt) = prepared
        if (prompt.candidates.isEmpty()) {
            update(DistillState.Error("蒸留できる本文候補がありません。", canRetry = false))
            return
        }

        val response = aiClient.generate(prompt.text)
        if (!isCurrent(requestId)) return
        val selectedIds = parseDistillResponseIds(response, prompt.validIds)
        if (selectedIds.isEmpty()) {
            update(DistillState.Error("AIが候補を選べませんでした。やり直せます。"))
            return
        }
        val byId = prompt.candidates.associateBy { it.id }
        val selectedCandidates = selectedIds.mapNotNull(byId::get)
        val initialSelectionIds = initialSelectionIds(model, selectedCandidates)
        val candidatesById = byId.filterKeys(selectedIds::contains)
        session = ActiveSession(
            requestId,
            input,
            model,
            candidatesById,
            confirmedRanges = candidatesById.mapValues { (_, candidate) ->
                DistillConfirmedRange(candidate.sentence.contextRange, candidate.sentence.range)
            },
            presetOptionsById = candidatesById.mapValues { (_, candidate) ->
                presetRangesFor(model, candidate.sentence)
            }
        )
        val items = selectedCandidates.map { candidate ->
            val sentence = candidate.sentence
            DistillCandidateItem(
                id = candidate.id,
                text = sentence.text,
                heading = sentence.heading,
                positionLabel = positionLabel(model, sentence),
                context = candidateContext(model, sentence),
                isTerm = sentence.isTerm,
                isSelected = candidate.id in initialSelectionIds
            )
        }
        updateCandidateState(input.title, items)
    }

    /**
     * ノート内位置。**数えるのは本文の線形構造だけで、語句は親の位置を借りる。**
     *
     * 内部draft列には語句候補が親と重なって並ぶので、その番号をそのまま出すと
     * 1文しか無いノートで `2 / 5` のような位置になる（実機で発生）。
     * 語句は線形位置を持たない存在なので、自前の番号を与えず、含まれる文・句の位置を示す。
     */
    private fun positionLabel(model: DistillSourceModel, sentence: DistillSentence): String {
        val linear = model.sentences.filterNot { it.isTerm }
        val index = if (sentence.isTerm) {
            linear.indexOfFirst { it.range.overlaps(sentence.range) }
        } else {
            linear.indexOfFirst { it.sourceIndex == sentence.sourceIndex }
        }
        return "${index.coerceAtLeast(0) + 1} / ${linear.size}"
    }

    /**
     * 候補カードの文脈欄に出す原文。
     *
     * **句なら自分の親文、未分割文なら直前の候補単位の親文を出す。**
     * どちらも `contextRange` から引く。**直前の候補単位の `text` を使ってはいけない** —
     * 直前が分割された文だと、その最後の句だけが文脈になり「直前1文」の契約が縮む。
     * 段階1で1文が複数候補へ割れるようになったとき、この読み手だけが子のまま取り残された。
     */
    private fun candidateContext(model: DistillSourceModel, sentence: DistillSentence): String? {
        val source = if (sentence.contextRange != sentence.range) {
            sentence.contextRange
        } else {
            model.sentences.getOrNull(sentence.sourceIndex - 1)?.contextRange ?: return null
        }
        return model.content.substring(source.start, source.endExclusive)
    }

    fun toggleCandidate(id: String) {
        val current = state.current as? DistillState.Candidates ?: return
        val active = session ?: return
        if (!active.candidatesById.containsKey(id)) return
        val toggled = current.items.map { item ->
            if (item.id == id) item.copy(isSelected = !item.isSelected) else item
        }
        // **チェックし直しただけで重なりが復活しないようにする。** 解消を範囲変更だけに置くと、
        // 外された候補をもう一度チェックする経路が素通りする。最後の明示操作を残す。
        val resolved = if (toggled.first { it.id == id }.isSelected) {
            resolveSelectionOverlaps(active, toggled, priorityId = id)
        } else {
            toggled to emptyList()
        }
        updateCandidateState(current.sourceTitle, resolved.first, current.rangeSheetCandidateId, resolved.second)
    }

    /** 調整シートを開く。**確定範囲は触らない。** */
    fun openRangeSheet(id: String) {
        val current = state.current as? DistillState.Candidates ?: return
        if (session?.candidatesById?.containsKey(id) != true) return
        updateCandidateState(current.sourceTitle, current.items, id, current.overlapDeselectedIds)
    }

    /**
     * 調整シートを閉じる。**閉じることが確定。**
     *
     * キャンセルを別に置かない。取り消しは段のボタンが兼ねる。
     */
    fun closeRangeSheet() {
        val current = state.current as? DistillState.Candidates ?: return
        updateCandidateState(current.sourceTitle, current.items, null, current.overlapDeselectedIds)
    }

    /** 確定範囲を段へ合わせる。存在しない段は無視する（画面にも出ない）。 */
    fun applyRange(id: String, preset: DistillRangePreset) {
        val active = session ?: return
        if (!active.candidatesById.containsKey(id)) return
        val option = active.presetOptionsById[id]
            ?.firstOrNull { it.preset == preset } ?: return
        changeConfirmedRange(id, option.range)
    }

    /**
     * 自由範囲 — ハンドルを引いた先へ端を寄せる。
     *
     * **受けるのは親文の中の位置で、原文offsetではない。** UI状態へ原文offsetを出さない契約
     * （`ActiveSession` が確定範囲を持つ理由）をドラッグでも崩さない。
     * 置ける位置へ寄せるのは [snapDistillRangeEdge] の仕事で、**UIは寄せ先を知らない。**
     *
     * **[fromOffsetInParent] は指が直前に指していた位置**で、UIがジェスチャの間だけ覚える。
     * 向きの判定に使う（→ [snapDistillRangeEdge]）。
     */
    fun dragRangeEdge(
        id: String,
        edge: DistillRangeEdge,
        offsetInParent: Int,
        fromOffsetInParent: Int
    ) {
        adjustRange(id) { content, context, current, protectedSpans ->
            snapDistillRangeEdge(
                content = content,
                context = context,
                current = current,
                edge = edge,
                desiredOffset = context.start + offsetInParent,
                // **指が直前に指していた位置を渡す。** 寄せた結果から向きを推測すると、
                // 指が止まっていても端が同じ2点を往復する。
                fromOffset = context.start + fromOffsetInParent,
                protectedSpans = protectedSpans
            )
        }
    }

    /** 自由範囲 — 端を置ける位置ひとつぶん動かす。**指で狙えない1文字はこちらが受ける。** */
    fun nudgeRangeEdge(id: String, move: DistillRangeEdgeMove) {
        adjustRange(id) { content, context, current, protectedSpans ->
            nudgeDistillRangeEdge(content, context, current, move, protectedSpans)
        }
    }

    /**
     * 自由範囲の共通経路。**プリセットと同じ [changeConfirmedRange] へ合流させる。**
     *
     * 重なりの解消・告知の寿命・太字率の引き直しは入口ごとに書かない。
     * 自由範囲だけ別経路にすると、**調整の口が増えるたびに同じ契約を数え直す**ことになる。
     */
    private fun adjustRange(
        id: String,
        next: (
            content: String,
            context: DistillTextRange,
            current: DistillTextRange,
            protectedSpans: List<DistillTextRange>
        ) -> DistillTextRange?
    ) {
        val active = session ?: return
        val candidate = active.candidatesById[id] ?: return
        val context = candidate.sentence.contextRange
        val current = active.confirmedRanges[id]?.range ?: candidate.sentence.range
        val range = next(
            active.model.content,
            context,
            current,
            distillProtectedSpansWithin(active.model, context)
        ) ?: return
        changeConfirmedRange(id, DistillConfirmedRange(context, range))
    }

    private fun changeConfirmedRange(id: String, range: DistillConfirmedRange) {
        val active = session ?: return
        val current = state.current as? DistillState.Candidates ?: return
        // **確定範囲が変わらないなら何もしない。** 告知は「次に選択集合か確定範囲が変わったとき」に
        // 消える契約なので、選択済みの段をもう一度押しただけで
        // 「なぜチェックが外れたか」の理由を失わせてはいけない。
        // **UI側でボタンを無効化しても、ここは残す** — 別の呼び出し口から同じ形を作れる。
        if (active.confirmedRanges[id] == range) return
        session = active.copy(confirmedRanges = active.confirmedRanges + (id to range))
        val updated = session ?: return
        // **未選択の候補を調整しても、他候補の選択状態は変わらない。**
        // 保存対象でないものの編集が取捨を動かしてはいけない、という契約は
        // `resolveOverlaps` が持つ（選択集合に居ない候補は誰も押し出さない）。
        // ここで `isSelected` を見て分岐すると、落ちるテストを書けない等価な分岐が増える。
        val resolved = resolveSelectionOverlaps(updated, current.items, priorityId = id)
        updateCandidateState(current.sourceTitle, resolved.first, current.rangeSheetCandidateId, resolved.second)
    }

    /** 重なる既選択候補の選択を外し、外した候補IDを返す。 */
    private fun resolveSelectionOverlaps(
        active: ActiveSession,
        items: List<DistillCandidateItem>,
        priorityId: String
    ): Pair<List<DistillCandidateItem>, List<String>> {
        val selectedIds = items.filter { it.isSelected }.map { it.id }
        val rangesById = selectedIds.mapNotNull { id ->
            confirmedRangeOf(active, id)?.let { id to it }
        }.toMap()
        val deselected = resolveOverlaps(selectedIds, rangesById, priorityId).deselectedIds
        if (deselected.isEmpty()) return items to emptyList()
        return items.map { item ->
            if (item.id in deselected.toSet()) item.copy(isSelected = false) else item
        } to deselected
    }

    private fun confirmedRangeOf(active: ActiveSession, id: String): DistillTextRange? =
        active.confirmedRanges[id]?.range ?: active.candidatesById[id]?.sentence?.range

    /**
     * 候補状態を作り直す。**範囲に由来する表示は毎回ここで引き直す。**
     *
     * 太字率・カードの本文はすべて**確定範囲**から作る。
     * 提案範囲を読む箇所がここに1つでも残ると、「表示は広がったが保存は元の範囲」になり、
     * しかも未調整のときは同じ出力になるためテストが緑のまま通る。
     */
    private fun updateCandidateState(
        title: String,
        items: List<DistillCandidateItem>,
        rangeSheetCandidateId: String? = null,
        overlapDeselectedIds: List<String> = emptyList()
    ) {
        val active = session ?: return
        val decorated = items.map { item -> withConfirmedRange(active, item) }
        val selectedItems = decorated.filter { it.isSelected }
        val ranges = selectedItems.mapNotNull { confirmedRangeOf(active, it.id) }
        update(
            DistillState.Candidates(
                sourceTitle = title,
                items = decorated,
                projectedBoldRatio = projectedBoldRatio(active.model, ranges),
                isWithinBoldLimit = isWithinDistillBoldLimit(active.model, ranges),
                rangeSheetCandidateId = rangeSheetCandidateId,
                overlapDeselectedIds = overlapDeselectedIds
            )
        )
    }

    /** 確定範囲から、カードと調整シートが読む表示欄を作り直す。 */
    private fun withConfirmedRange(
        active: ActiveSession,
        item: DistillCandidateItem
    ): DistillCandidateItem {
        val sentence = active.candidatesById[item.id]?.sentence ?: return item
        val confirmed = active.confirmedRanges[item.id]?.range ?: sentence.range
        val context = sentence.contextRange
        val options = active.presetOptionsById[item.id].orEmpty()
        return item.copy(
            text = active.model.content.substring(confirmed.start, confirmed.endExclusive),
            parentText = active.model.content.substring(context.start, context.endExclusive),
            boldStartInParent = confirmed.start - context.start,
            boldEndInParent = confirmed.endExclusive - context.start,
            availablePresets = options.map { it.preset },
            // **自由範囲へ動かすと、どの段にも一致しなくなって null になる。**
            // 段のボタンは残す（1タップで済む一番多い操作なので、自由範囲は足す口であって置き換えではない）。
            currentPreset = options.firstOrNull { it.range.range == confirmed }?.preset,
            availableEdgeMoves = availableDistillEdgeMoves(
                active.model.content,
                context,
                confirmed,
                distillProtectedSpansWithin(active.model, context)
            )
        )
    }

    fun saveSelection() {
        val active = session ?: return
        val current = state.current as? DistillState.Candidates ?: return
        val selected = current.items.filter { it.isSelected }
        if (!current.canSaveSelection) return
        val ranges = selected.mapNotNull { confirmedRangeOf(active, it.id) }
        // **保存直前の検証は「念のため」ではない。** [applyDistillBold] はここから
        // Main で `try` なしに同期呼び出しされるので、重なりは例外ではなくその場のクラッシュになる。
        // 同一範囲なら `distinct()` に畳まれて落ちない代わりに、画面の選択件数と保存件数が食い違う。
        // **`require` へユーザー操作から到達できない状態にする**のがこのガードの目的で、
        // 通常の操作では重なりが操作時に解消済みなのでここへは来ない。
        if (ranges.size != selected.size || hasOverlappingDistillRanges(ranges)) return
        val transformed = applyDistillBold(active.input.content, ranges).content
        val requestId = active.requestId
        update(DistillState.Saving(active.input.title, verifying = true))
        job?.cancel()
        job = scope.launch {
            val result = withContext(ioDispatcher) {
                persistence.write(
                    DistillWriteRequest(
                        targetUri = active.input.targetUri,
                        baselineHash = active.input.baselineHash,
                        outputBytes = transformed.toByteArray(Charsets.UTF_8)
                    )
                ).also { written ->
                    val touched = written is DistillWriteResult.Success ||
                        (written is DistillWriteResult.Failure && written.documentMayHaveChanged)
                    if (touched) onBodyWritten(active.input.targetUri)
                }
            }
            if (!isCurrent(requestId)) return@launch
            when (result) {
                is DistillWriteResult.Success -> {
                    val reloaded = reloadBody(active.input.targetUri, result.outputHash)
                    if (!isCurrent(requestId)) return@launch
                    if (reloaded) {
                        session = null
                        update(DistillState.Saved(active.input.title, selected.size))
                    } else {
                        update(DistillState.Error("保存は完了しましたが、本文を再読込できませんでした。"))
                    }
                }
                is DistillWriteResult.Conflict -> update(DistillState.Conflict(result.message))
                is DistillWriteResult.InsufficientStorage -> update(
                    DistillState.Error("内部ストレージの空き容量が不足しています。", canRetry = false)
                )
                is DistillWriteResult.StorageUnavailable -> update(
                    DistillState.Error(result.message, canRetry = false)
                )
                is DistillWriteResult.PendingRecovery -> showRecoveryAssessment(
                    withContext(ioDispatcher) { persistence.assessPendingRecovery() }
                )
                is DistillWriteResult.Failure -> {
                    if (result.recoveryRequired) {
                        showRecoveryAssessment(withContext(ioDispatcher) { persistence.assessPendingRecovery() })
                    } else {
                        update(DistillState.Error(result.message))
                    }
                }
            }
        }
    }

    /**
     * 最初に付けるチェック。AIの重要度順を保ち、目安の太字率へ収まる候補だけに付ける。
     *
     * **目安を超える太字は利用者が自分でチェックしたときだけ足される。** 保存を止めないので、
     * これと1回の件数の上限が、蒸留を重ねたときの歯止めになる（→ reflect_distill 判断21）。
     */
    private fun initialSelectionIds(
        model: DistillSourceModel,
        candidates: List<DistillCandidate>
    ): Set<String> {
        val selectedIds = linkedSetOf<String>()
        val selectedRanges = mutableListOf<DistillTextRange>()
        candidates.forEach { candidate ->
            val proposed = selectedRanges + candidate.sentence.range
            if (isWithinDistillBoldLimit(model, proposed)) {
                selectedIds += candidate.id
                selectedRanges += candidate.sentence.range
            }
        }
        if (selectedIds.isNotEmpty()) return selectedIds

        // 既存太字だけで目安に達しているノートには付けない。本文が短く、
        // どの候補も1件で目安を超えるときだけ、最重要の1箇所に付ける。
        val existingRatio = if (model.eligibleBodyCharacterCount <= 0) 0.0 else {
            model.existingBoldCharacterCount.toDouble() / model.eligibleBodyCharacterCount
        }
        val topCandidate = candidates.firstOrNull() ?: return emptySet()
        val topSentenceRatio = projectedBoldRatio(model.copy(existingBoldCharacterCount = 0), listOf(topCandidate.sentence.range))
        return if (
            existingRatio < DistillLimits.MAX_BOLD_RATIO &&
            topSentenceRatio > DistillLimits.MAX_BOLD_RATIO
        ) setOf(topCandidate.id) else emptySet()
    }

    /** やり直す。**競合の後は、本文を読み直せるまで分析しない。** 画面に残る古い本文から選び直しても、保存した所でまた競合する。 */
    fun retry() {
        if (!canBegin) return
        val conflict = state.current as? DistillState.Conflict
        val conflicted = session
        if (conflict != null && conflicted != null) {
            val requestId = ++activeRequestId
            job?.cancel()
            session = conflicted.copy(reloadingAfter = conflict)
            update(DistillState.Analyzing(conflicted.input.title))
            job = scope.launch {
                val reloaded = reloadBody(conflicted.input.targetUri, null)
                if (!isCurrent(requestId)) return@launch
                if (!reloaded) {
                    update(DistillState.Conflict("最新の本文を読み直せませんでした。"))
                    return@launch
                }
                session = null
                update(DistillState.Idle)
                start()
            }
        } else {
            update(DistillState.Idle)
            start()
        }
    }

    /**
     * 分析を止め、始める前の表示へ戻す。
     * **分析の間だけ効く。** 押す直前に候補が届いていたら消さず、保存と復旧には触れない。
     *
     * **競合の後の読み直しを止めたら、競合の表示へ戻す。** 画面の本文はまだ古いので、
     * 競合を忘れると次の分析が古い本文から始まり、選び終えて保存した所でまた競合する。
     */
    fun stopAnalysis() {
        if (state.current !is DistillState.Analyzing) return
        val conflict = session?.reloadingAfter
        if (conflict == null) {
            cancelForNoteChange()
            return
        }
        activeRequestId++
        job?.cancel()
        job = null
        update(conflict)
    }

    fun dismissResult() {
        if (state.current is DistillState.RecoveryRequired) return
        session = null
        update(DistillState.Idle)
    }

    /**
     * 起動時とVault切替時に、中断された保存の痕跡（未解決の復旧レコード）を確認する。
     *
     * SAF I/O を伴うので遅れることがあり、その間にユーザーが蒸留を始められる。
     * そのため結果の反映は [applyRecoveryResult] を通し、**表示の直前に分析世代を
     * 無効化する**。世代を進めないと、復旧警告を出した直後に走行中の分析が候補を返して
     * 上書きしてしまう（保存層が未解決レコードを再確認するので危険な書き込みは止まるが、
     * 警告が消えて不要なAI実行も走る）。
     */
    fun checkRecovery() {
        // 走行中の確認を先に取り下げる。これが「取り下げた確認の結果が届かない」唯一の仕組み。
        recoveryJob?.cancel()
        recoveryJob = scope.launch {
            val assessment = withContext(ioDispatcher) { persistence.assessPendingRecovery() }
            when (assessment) {
                is DistillRecoveryAssessment.OriginalStillPresent,
                is DistillRecoveryAssessment.ExpectedOutputPresent -> {
                    val deleted = withContext(ioDispatcher) { persistence.discardResolvedRecovery(assessment) }
                    // 解決済みなら黙って捨てる（起動のたびに知らせる意味がない）。
                    // 削除に失敗したときだけ、確認を促すために表示する。
                    if (!deleted) applyRecoveryResult(resolvedButUndeletableState(assessment))
                }
                DistillRecoveryAssessment.None -> Unit
                else -> unresolvedRecoveryState(assessment)?.let { applyRecoveryResult(it) }
            }
        }
    }

    /**
     * 復旧の判定結果を画面へ反映する。分析の無効化をここ1箇所へ集約する
     * （呼び出し側へ散らすと、テストで検出できない等価な分岐が増える）。
     *
     * 取り下げられた確認の結果が届かないのは [recoveryJob] のキャンセルによる。
     * `recoveryRequestId` との照合は書いた上で1行消す変異確認を行ったが
     * **どのテストも落ちなかった** — `recoveryRequestId` を進めるのは [checkRecovery] だけで、
     * そこでは必ず先にJobをキャンセルするため照合へ到達する経路が無い。
     * `NoteSectionController` と同じ判断で冗長として削除した。
     * **再び足す場合は、先に「照合を消すと落ちるテスト」を書けることを確かめること。**
     */
    private fun applyRecoveryResult(next: DistillState) {
        // 走行中の分析を無効化してから表示する。順序が要点で、先に表示すると
        // 直後に返ってきた候補が同じ世代のまま復旧表示を上書きする。
        activeRequestId++
        job?.cancel()
        job = null
        pendingDownload = null
        session = null
        update(next)
    }

    private fun resolvedButUndeletableState(assessment: DistillRecoveryAssessment) = DistillState.RecoveryRequired(
        DistillRecoveryKind.Corrupt,
        resolvedButUndeletableMessage(saved = assessment is DistillRecoveryAssessment.ExpectedOutputPresent),
        canRestore = false,
        canExport = false,
        canKeepCurrent = true
    )

    /** 中断・破損の3種を表示状態へ写す（I/Oなし）。解決済みの2種はここでは扱わないので null。 */
    private fun unresolvedRecoveryState(assessment: DistillRecoveryAssessment): DistillState? =
        when (assessment) {
            is DistillRecoveryAssessment.Diverged -> DistillState.RecoveryRequired(
                DistillRecoveryKind.Diverged,
                "保存が途中で止まったか、外で書き換えられました。",
                canRestore = true,
                canExport = true,
                canKeepCurrent = true
            )
            is DistillRecoveryAssessment.Inaccessible -> DistillState.RecoveryRequired(
                DistillRecoveryKind.Inaccessible,
                "元のノートを開けません。保存前の本文は書き出せます。",
                canRestore = false,
                canExport = true,
                canKeepCurrent = false
            )
            is DistillRecoveryAssessment.Corrupt -> DistillState.RecoveryRequired(
                DistillRecoveryKind.Corrupt,
                "保存前の本文を読み取れません。今のファイルを確かめて、維持して終えられます。",
                canRestore = false,
                canExport = false,
                canKeepCurrent = true
            )
            else -> null
        }

    /**
     * ユーザー操作（復元の失敗後）から呼ぶ判定表示。起動時の [checkRecovery] と違い、
     * 解決済みだったことを黙らせずに知らせる（ユーザーが自分で操作した結果のため）。
     */
    private suspend fun showRecoveryAssessment(assessment: DistillRecoveryAssessment) {
        val state = unresolvedRecoveryState(assessment) ?: when (assessment) {
            is DistillRecoveryAssessment.OriginalStillPresent,
            is DistillRecoveryAssessment.ExpectedOutputPresent -> {
                val deleted = withContext(ioDispatcher) { persistence.discardResolvedRecovery(assessment) }
                if (deleted) {
                    DistillState.RecoveryResolved("前の保存を確かめました。もう一度始められます。")
                } else {
                    resolvedButUndeletableState(assessment)
                }
            }
            else -> DistillState.Idle
        }
        update(state)
    }

    fun keepCurrentAndFinishRecovery() {
        scope.launch {
            val deleted = withContext(ioDispatcher) { persistence.discardPendingRecovery() }
            update(
                if (deleted) DistillState.RecoveryResolved("現在のファイルを維持しました。")
                else DistillState.Error("保存前の本文を消せませんでした。", canRetry = false)
            )
        }
    }

    fun restoreOriginal() {
        update(DistillState.Saving("復旧", verifying = true))
        scope.launch {
            val restored = withContext(ioDispatcher) {
                persistence.restoreOriginal().also { result ->
                    when (result) {
                        is DistillRecoveryResolutionResult.Restored -> onBodyWritten(result.targetUri)
                        // 書き込みを始めた後の失敗は、本文が変わっているかもしれない。
                        is DistillRecoveryResolutionResult.Failure -> result.touchedTargetUri?.let(onBodyWritten)
                        DistillRecoveryResolutionResult.NoValidRecord -> Unit
                    }
                }
            }
            when (val result = restored) {
                is DistillRecoveryResolutionResult.Restored -> {
                    reloadBody(result.targetUri, result.originalHash)
                    update(DistillState.RecoveryResolved("保存前の本文へ復元しました。"))
                }
                is DistillRecoveryResolutionResult.Failure -> showRecoveryAssessment(
                    withContext(ioDispatcher) { persistence.assessPendingRecovery() }
                )
                DistillRecoveryResolutionResult.NoValidRecord -> update(
                    DistillState.Error("復元できる本文がありません。", canRetry = false)
                )
            }
        }
    }

    fun exportOriginal(write: suspend (ByteArray) -> Unit) {
        scope.launch {
            try {
                val original = withContext(ioDispatcher) { persistence.pendingOriginal() }
                if (original == null) {
                    update(DistillState.Error("書き出せる元本文がありません。", canRetry = false))
                    return@launch
                }
                withContext(ioDispatcher) { write(original.bytes) }
                val deleted = withContext(ioDispatcher) { persistence.discardPendingRecovery() }
                update(
                    if (deleted) DistillState.RecoveryResolved("保存前の本文を書き出しました。")
                    else DistillState.Error("書き出した後、保存前の本文を消せませんでした。", canRetry = false)
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                update(DistillState.Error(failureText(error, FailureScene.DistillExport), canRetry = false))
            }
        }
    }

    fun cancelForNoteChange() {
        activeRequestId++
        job?.cancel()
        job = null
        pendingDownload = null
        session = null
        if (state.current !is DistillState.RecoveryRequired) update(DistillState.Idle)
    }

    private fun update(next: DistillState) {
        state.update { next }
    }

    private fun isCurrent(requestId: Long): Boolean = requestId == activeRequestId

    private inline fun ifCurrent(requestId: Long, block: () -> Unit) {
        if (isCurrent(requestId)) block()
    }

    private companion object {
        /** 説明文へ埋め込む機能名（「この端末では**蒸留**を利用できません。」）。 */
        const val DISTILL_FEATURE_LABEL = "蒸留"
    }
}

/**
 * 前の保存の決着がついていて、保存前の本文の控えだけを消せなかったときの文（→ features/reflect_distill.md の起動時の判定）。
 * **2つの決着を同じ文にしない** — 書き込む前に止まった（[saved] が偽、ノートは元のまま）のに「保存できた」と言うと、
 * 太字が保存されていないのに保存できたと伝える。
 */
internal fun resolvedButUndeletableMessage(saved: Boolean): String =
    if (saved) "前の保存はできていました。保存前の本文を消せませんでした。"
    else "前の保存は書き込む前に止まっていて、ノートは元のままです。保存前の本文を消せませんでした。"
