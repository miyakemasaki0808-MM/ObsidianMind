package com.example.newproject.controller

import com.example.newproject.data.HeldMemoStore
import com.example.newproject.data.ReadingTracePersistence
import com.example.newproject.data.ReadingTraceKeyListing
import com.example.newproject.data.ReadingTraceReadResult
import com.example.newproject.data.ReadingTraceStore
import com.example.newproject.data.ReadingTraceSaveResult
import com.example.newproject.domain.composeBesideNote
import com.example.newproject.domain.composeMemoSectionTitle
import com.example.newproject.domain.previousVisitOf
import com.example.newproject.model.ReadingTrace
import com.example.newproject.model.ReadingVisit
import com.example.newproject.model.MarginMemo
import com.example.newproject.model.MemoFileRead
import com.example.newproject.model.ReadingTraceLimits
import com.example.newproject.model.mergeMarginMemos
import com.example.newproject.model.withVisit
import com.example.newproject.model.withoutVisit
import com.example.newproject.model.state.PreviousVisit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.withContext

/**
 * 読んだ位置を追跡してサイドカーへ記録し、ひとことと返事を同じサイドカーへ保存する。
 * 再会したときのカードは [ReunionCardController] が出す。
 *
 * ユーザーはこの機能を操作しない（残す導線もボタンも無い）。普通に読むだけで訪問が
 * 溜まる。中身は全部ユーザー自身の読み方なので「前回の自分」であり続ける。
 *
 * 進捗報告はスクロールごとに来るのでメモリ上の最大値更新だけに留め、
 * I/Oは離脱時（[flush]）と背面化時（[pause]）に絞る。背面化で書いた訪問は
 * 復帰後の離脱で差し替えるので、1回の閲覧＝1訪問が保たれる。
 */
internal class ReadingTraceController(
    /**
     * 訪問の書き出し専用スコープ。**アプリ寿命であること**が前提。
     *
     * `viewModelScope` に載せてはいけない。タスクスワイプや Activity finish では
     * `onStop()` → [pause] の直後に `onCleared()` が走るため、IOへディスパッチされる
     * 前のコルーチンがキャンセルされ、確定させたはずの訪問が失われる。
     *
     * 土台は Main.immediate であることも前提。[Session] の各フィールドはメインスレッド
     * からのみ触る規律で書かれており、保存失敗時の巻き戻しもそこへ戻ってくる。
     */
    private val persistScope: CoroutineScope,
    private val persistence: ReadingTracePersistence,
    /**
     * **まだサイドカーへ載せていない余白メモ**（→ features/reflect_margin_memo.md 判断12）。
     *
     * 訪問は離脱・背面化でしか書かれず、`validateReadingTrace` は訪問が1件以上あることを要求するので、
     * **初読の最中に置いた1件目には載せる先のファイルがまだ無い。**
     *
     * **[Session] には持たせない。** [flush] は保存を起動した直後に `session = null` にするので、書けなかった分の戻し先が消える。
     * 削除も書き込みの錠の内側で当たる必要があり、セッションから取り出した写しには届かない。
     *
     * **既定値を置かない** — 配線を落とすと、初読で置いたメモがプロセスの終了で黙って消えるだけで何も落ちない。
     */
    private val heldStore: HeldMemoStore,
    /**
     * 現在のVaultの識別子。ノートを開いた時点の値をセッションへ写し取り、保存要求に
     * 添えて運ぶ。保存は非同期に走るため、書込時点の現在Vaultから保存先を解決すると
     * 旧ノートの痕跡が切替後の新Vaultへ書き込まれ得る。
     */
    private val currentVaultKey: () -> String?,
    private val clock: () -> Long = System::currentTimeMillis,
    /** 並べた相手が見えていた時間（[BesideTally]）を測る、単調に進む時計。壁時計は時刻合わせで戻りうるので使わない。 */
    private val elapsedMillis: () -> Long = { System.nanoTime() / 1_000_000 },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    /**
     * サイドカーの read-modify-write を直列化する錠。訪問の追記と要約・印の書き戻しが
     * 交差すると、読み取りが古いまま上書きして訪問を取りこぼしうる。
     * （AI生成の直列化は AiClient 側の責務で、こちらとは別の関心事）
     *
     * **外から受け取る。** 同じサイドカーを read-modify-write する経路は
     * このクラスだけではない — [ReunionCardController] の要約・印と、
     * [ReadingTraceBackupController] の読み戻しが同じ形で書く。
     * 錠をクラスごとに持つと、**錠があるのに守られない**という最も気づきにくい形になる。
     * 既定値は単独で使うテスト用。
     */
    private val writeMutex: Mutex = Mutex()
) {

    /**
     * 読書中のノートの作業スナップショット。UI状態には出さない。
     *
     * [vaultRelativePath] を後から埋められる（var）のは、さがす・関連から開いた場合に
     * 相対パスが即座に分からないため。走査キャッシュが冷えていると解決にI/Oが要り、
     * それを表示前に挟むとノート表示が遅れる。パス未確定でもセッションだけ先に作って
     * 進捗を溜め、[bindPath] で後から結び付ける。
     */
    private class Session(
        val id: Long,
        var vaultRelativePath: String?,
        val noteTitle: String,
        val documentId: String?,
        /** このノートを開いた時点のVault。保存はここへ向けてしか行わない。 */
        val vaultKey: String,
        /**
         * このノートを開いた時刻。**ここより後の訪問は今の読書のもの**で、前回の読書に数えない
         * （→ features/margin_pane.md §5.7）。停止中に開いても入る（[startedAtMillis] とは別）。
         */
        val openedAtMillis: Long,
        /**
         * 読書区間の開始時刻。**停止中に開いたセッションでは null。**
         *
         * 背面や冊子のまま読込が終わってセッションができることがあり
         * （遅いSAFで「これを読む」→ホームへ出る、など）、そこで時刻を入れると
         * **本文が一度も前景に出ていないのに読書時間が積まれる**。
         * 停止理由が全部消えた時点（[resume]）を最初の区間の開始にする。
         */
        startedAtMillis: Long?,
        /** この読書で右に並べた相手（→ features/desk_memory.md §5）。止める理由はこの区間と同じ口から届く。 */
        val beside: BesideTally
    ) {
        var deepestBlockIndex = 0

        /**
         * 最深ブロックがどこまで見えていたか（0f〜1f）。ブロック数だけで到達率を測ると
         * 長大な1ブロックを冒頭だけ見ても100%になるため、ブロック内の可視量まで見る。
         */
        var deepestBlockFraction = 0f
        var totalBlocks = 0
        var deepestSectionTitle: String? = null

        /** 背面にいた分を除いた、これまでの能動読書時間。 */
        var activeMillis = 0L

        /** 現在の読書区間の開始時刻。背面化中・停止中は null。 */
        var resumedAtMillis: Long? = startedAtMillis

        /**
         * この閲覧で記録を頼んだ訪問（頼んだ順）。背面化のたびに訪問を増やさず、ファイルの末尾が
         * このどれかなら同じ1件を差し替える（→ [saveVisit]）。**書けなかった訪問も残す** —
         * どれが書けていたかを数え間違えると、1回の閲覧が2回になる。
         */
        @Volatile
        var requestedVisits: List<ReadingVisit> = emptyList()

        /** 前回の書き込み以降に、書き直す価値のある変化があったか。 */
        var dirty = false

        /** 背面にいた時間を除いた読書時間。10秒判定はこれで行う。 */
        fun elapsedMillis(now: Long): Long =
            activeMillis + (resumedAtMillis?.let { now - it } ?: 0L)
    }

    private var session: Session? = null

    /** 戻る操作で戻ったら続ける読書（→ [keepForReturn]）。 */
    private var keptForReturn: Session? = null

    /**
     * いま計測を止めている理由。**空になったときだけ計測を再開する。**
     * セッションをまたいで残す — 冊子を見たまま次のノートへ渡ることはできないが、
     * 背面のままノートが切り替わる経路（通知からの復帰など）はあり得る。
     */
    private val pauseReasons = mutableSetOf<ReadingPauseReason>()

    /**
     * 走っている訪問の保存と、その保存先（Vaultキーと相対パス → [noteId]）。→ [awaitVisitSaves]
     * Main と完了通知の両方から触るので並行なマップで持つ。
     */
    private val visitSaves = ConcurrentHashMap<Job, String>()

    /**
     * ノートごとに、記録を頼んだ訪問（キーは [noteId]）。**読書ごとに1件、新しい [MAX_REQUESTED_READINGS] 回分まで。**
     * 頼むのは Main、読むのは [writeHeldMemos] の IO からもなので並行なマップで持つ。
     *
     * 訪問はノートを離れてから非同期に書かれるので、離れてすぐ戻ると、ファイルにはまだ前の読書が無い。
     * **書き終わりは待たない** — 待つと保存が止まったときにメモまで読めず、置けなくなる。
     * 代わりにここから足して前回の読書を選ぶ（→ [loadMemos]）。保存に失敗した訪問も、読んだことには変わりない。
     * キーが Vault を含むので、Vault を替えても別の Vault の読書は混ざらない（切替で捨てる必要が無い）。
     *
     * **今の読書の訪問で、前の読書の分を押し出さない。** 1ノート1枠にすると、背面へ回して今の訪問を頼んだ時点で
     * 前の読書の分が消える。読み直すと今の分は開始時刻で除くので、さらに古い訪問を前回として選んでしまう。
     */
    private val requestedVisits = ConcurrentHashMap<String, List<RequestedVisit>>()

    /**
     * 整理で痕跡を消した時点の [sequence]（キーは [noteId]）。**これ以前に頼んだ訪問は書かない。**
     * これ以前に開いた閲覧で後から頼んだ訪問は、消した後に置いたメモを載せるためだけに書く（→ [saveVisit]）。
     */
    private val deletedAt = ConcurrentHashMap<String, Long>()

    /** 記録を頼んだ訪問と、頼んだ読書（[Session.id]）。同じ読書が頼み直したら差し替える。 */
    private class RequestedVisit(
        /** 頼んだ順。[sequence] の値。 */
        val order: Long,
        val sessionId: Long,
        val visit: ReadingVisit,
        val noteTitle: String,
        val documentId: String?
    )

    /** 同じ相対パスのノートは別の Vault にもありうる。 */
    private fun noteId(vaultKey: String, path: String) = "$vaultKey\n$path"

    private fun rememberRequested(key: String, request: RequestedVisit) {
        requestedVisits.compute(key) { _, known ->
            (known.orEmpty().filter { it.sessionId != request.sessionId } + request)
                .sortedBy { it.sessionId }
                .takeLast(MAX_REQUESTED_READINGS)
        }
    }

    /** 開いた閲覧と頼んだ訪問に、起きた順で振る番号。増やすのは Main。整理が IO からも読む。 */
    @Volatile
    private var sequence = 0L

    /**
     * ノートを開いた。ここから読書時間の計測を始める。
     *
     * [vaultRelativePath] は未確定なら null で構わない（[bindPath] で後から埋める）。
     * 最後まで埋まらなければ [flush] は何も記録しない。
     *
     * [continuing] は、戻る操作で戻ったか。離れる前の読書が残っていれば**新しく始めずに続ける** —
     * 続けないと、リンクを1回往復するだけで訪問が増え、「前回の読書」が数分前の自分になる。
     *
     * @return このセッションの識別子。[bindPath] に渡す。
     */
    fun onNoteOpened(
        vaultRelativePath: String?,
        noteTitle: String,
        documentId: String?,
        continuing: Boolean = false
    ): Long {
        // Vault未選択なら保存先が無いので、そもそも追跡しない。
        val vaultKey = currentVaultKey()
        val now = clock()
        if (continuing) takeKeptReading(vaultRelativePath, documentId)?.let { left ->
            // **離れる前のパスは残さない。** 離れている間にノートを移すと、前のパスは別のノートのものになりうる。まだ分からなければ [bindPath] を待つ。
            left.vaultRelativePath = vaultRelativePath?.takeIf { it.isNotBlank() }
            session = left
            if (pauseReasons.isEmpty()) restart(left, now)
            return left.id
        }
        val id = ++sequence
        session = vaultKey?.let {
            Session(
                id = id,
                vaultRelativePath = vaultRelativePath?.takeIf { path -> path.isNotBlank() },
                noteTitle = noteTitle,
                documentId = documentId,
                vaultKey = it,
                openedAtMillis = now,
                // **停止中に始まったセッションは計測しない。** 理由が残っている間は
                // まだ本文が前景に出ていない。
                startedAtMillis = now.takeIf { pauseReasons.isEmpty() },
                beside = BesideTally(elapsedMillis).also { if (pauseReasons.isNotEmpty()) it.pause() }
            )
        }
        return id
    }

    /**
     * 今の読書を、戻る操作で戻ったら続ける1件にする。**画面が戻り先を控えるのと一緒に、ノートを離れる直前に呼ぶ**（→ features/note_return.md §6）。
     *
     * **離れた読書から、ノートで探さない。** 同じノートを開き直すと、同じノートの読書が2つになる。画面が控えた側を続けないと、
     * 読んだ深さと時間が別の読書のものになる。
     */
    fun keepForReturn() {
        keptForReturn = session
    }

    /** 控えた読書を取り出す。無い（アプリが一度終わった）か、違うノートなら null で、新しい読書として始める。 */
    private fun takeKeptReading(vaultRelativePath: String?, documentId: String?): Session? {
        val kept = keptForReturn
        keptForReturn = null
        return kept?.takeIf {
            (documentId != null && it.documentId == documentId) || (vaultRelativePath != null && it.vaultRelativePath == vaultRelativePath)
        }
    }

    /**
     * 表示後に判明した相対パスを、[sessionId] のセッションへ結び付ける。
     *
     * [sessionId] を要求するのは、パス未確定のノートを続けて開いた時に、前のノートの
     * 遅れた解決結果が次のノートのセッションへ吸い込まれるのを防ぐため
     * （それが起きると別ノートのパスで訪問を記録してしまう）。
     * 既にパスが確定しているセッションには何もしない。
     */
    fun bindPath(sessionId: Long, vaultRelativePath: String) {
        if (vaultRelativePath.isBlank()) return
        val active = session ?: return
        if (active.id != sessionId) return
        if (active.vaultRelativePath == null) active.vaultRelativePath = vaultRelativePath
    }

    /**
     * 表示位置の報告。[blockIndex] は「最後に見えていたブロック」の index、
     * [blockFraction] はそのブロックがどこまで見えていたか（0f〜1f）。
     * 先頭可視ブロックではなく最終可視ブロックを見るのは、先頭基準だと画面に
     * 収まる分だけ最後まで届かず「読み切った」を表現できないため。
     * [sectionTitle] は UI 側が sectionModel から解決済みの値を渡す
     * （本文の再パースを避け、Controller が ui パッケージへ依存しないようにする）。
     */
    fun onReadingProgress(
        blockIndex: Int,
        blockFraction: Float,
        totalBlocks: Int,
        sectionTitle: String?
    ) {
        val active = session ?: return
        if (totalBlocks > active.totalBlocks) {
            active.totalBlocks = totalBlocks
            active.dirty = true
        }
        // スクロールを戻しても最深到達点は下げない。同じブロックに留まっていても、
        // より深くまで見えていれば（長大ブロックを読み進めた）最深を更新する。
        val deeper = blockIndex > active.deepestBlockIndex ||
            (blockIndex == active.deepestBlockIndex && blockFraction > active.deepestBlockFraction)
        if (deeper) {
            active.deepestBlockIndex = blockIndex
            active.deepestBlockFraction = blockFraction.coerceIn(0f, 1f)
            active.deepestSectionTitle = sectionTitle
            active.dirty = true
        }
    }

    /**
     * ノートを離れるときに呼ぶ。条件を満たしていれば訪問を記録し、セッションを終える。
     *
     * 一定時間読んでいない表示は記録しない。一瞬引いてすぐ次のノートへ送った分を
     * 訪問に数えると痕跡が濁るうえ、ノートを表示するたびSAF書込が走る
     * （Vaultがクラウドなら同期トラフィックにもなる）。
     *
     * 離れた読書は、戻ったら続けることがある（→ [keepForReturn]）。離れている間は、背面にいるのと同じく時間を数えない。
     */
    fun flush() {
        recordVisit()
        session?.let { left ->
            stopCounting(left)
            // 並べ読みはノートを替えると終わる。見えたままにすると、続けたときに相手の時間が動き出す。
            left.beside.show(null)
        }
        session = null
    }

    /** 今の区間を足して、読書時間と並べた相手の時間を止める。 */
    private fun stopCounting(reading: Session) {
        reading.resumedAtMillis?.let { reading.activeMillis += clock() - it }
        reading.resumedAtMillis = null
        reading.beside.pause()
    }

    /** 止めていた読書の時間をまた数え始める。 */
    private fun restart(reading: Session, now: Long) {
        reading.beside.resume()
        if (reading.resumedAtMillis != null) return
        reading.resumedAtMillis = now
        // 復帰後に離脱すれば最終閲覧日時は更新すべきなので、書き直す対象とする。
        reading.dirty = true
    }

    /**
     * 読書時間の計測を止め、条件を満たしていれば訪問を記録する。
     *
     * ここで記録するのは、背面のままプロセスが終了しても読書が失われないようにするため。
     * ただしセッションは**残す**ので、[resume] 後に読み進めれば同じ訪問が更新される
     * （ホームボタンを押すたび「これまで◯回開いています」が増えるのを防ぐ）。
     *
     * **理由ごとに数える。** 停止の要求は独立に重なる — 冊子を開いたまま背面へ回れば
     * 「冊子を見ている」と「アプリが背面」の2つが同時に成り立つ。
     * 真偽1つで持つと、**片方が解けた時点でもう片方の停止理由が消える**
     * （背面から戻っただけで、冊子を見ている間の計測が再開する）。
     */
    fun pause(reason: ReadingPauseReason) {
        pauseReasons += reason
        val active = session ?: return
        stopCounting(active)
        recordVisit()
    }

    /**
     * 読書時間の計測を再開する。**停止理由が1つも残っていないときだけ動く。**
     *
     * 背面にいた時間は積算しないので、「5秒読んで放置し、戻ってすぐ離れた」が
     * 10秒の訪問条件を満たしてしまうことはない。冊子も同じ扱いで、
     * 冊子を眺めていた時間は読書時間へ入らない。
     */
    fun resume(reason: ReadingPauseReason) {
        pauseReasons -= reason
        if (pauseReasons.isNotEmpty()) return
        restart(session ?: return, clock())
    }

    /**
     * 読書中のノートの相対パス。**余白メモの保存先を引くのに使う。**
     *
     * UI へ配らずここから引くのは、相対パスの出所を1つに保つため。
     * 走査キャッシュが冷えていると表示後に [bindPath] で埋まるので、
     * `NoteState` に持たせると「まだ null の瞬間」を画面側が扱うことになる。
     */
    fun currentPath(): String? = session?.vaultRelativePath

    /**
     * 右に資料として見えているノートが替わった（→ features/desk_memory.md §5）。見えていないなら両方 null。
     * [vaultRelativePath] は窓口が走査済みのキャッシュから引いた値で、引けなければ null。
     * **保存できない相手は候補にしない**（[composeBesideNote]）— 数えない相手は、見えていない間と同じに扱う。
     */
    fun onBesideShown(vaultRelativePath: String?, title: String?) {
        session?.beside?.show(composeBesideNote(vaultRelativePath, title))
    }

    /**
     * このノートの余白メモを読む。**ノートを表示した後に1回だけ呼ぶ**（→ features/margin_pane.md §6.3）。
     * 本文の表示より後なので、本文は待たせない。
     *
     * **ファイルと預かりを合流して返す**（→ features/reflect_margin_memo.md §7 の契約1・2）。
     * ファイルだけを見せると、**まだ書けていないメモが画面から消える。**
     *
     * **ファイルについて分かったことも返す**（→ [MemoFileRead]）。一覧だけでは、
     * ファイルが無いのか読めなかったのかを区別できない（→ lessons L47）。
     * 無いことを確かめるのは [confirmAbsence] のときだけ — 置き場を全列挙するので、
     * 送信の照合が要るときに限る。
     *
     * **前回の読書も同じ1回で返す**（→ features/margin_pane.md §6.3）。今の読書より前の訪問だけから選ぶ。
     */
    suspend fun loadMemos(vaultRelativePath: String, confirmAbsence: Boolean = false): MemoLoad {
        if (vaultRelativePath.isBlank()) return MemoLoad(emptyList(), MemoFileRead.Unconfirmed)
        val vaultKey = currentVaultKey() ?: return MemoLoad(emptyList(), MemoFileRead.Unconfirmed)
        // **頼んだ時点で決める**（→ lessons L26）。IO へ移る前に読む。
        val requested = requestedVisits[noteId(vaultKey, vaultRelativePath)].orEmpty().map { it.visit }
        val readingStartedAt = session
            ?.takeIf { it.vaultKey == vaultKey && it.vaultRelativePath == vaultRelativePath }
            ?.openedAtMillis
            ?: clock()
        return withContext(ioDispatcher) {
            // **ファイル・無いことの確認・預かりを、同じ錠の内側で見る。** 訪問の保存はメモを預かりからファイルへ移すので、
            // 別々の時点を見ると、どちらにも無いことになる。
            writeMutex.withLock {
                val loaded = persistence.load(vaultRelativePath, vaultKey)
                val held = heldStore.memos(vaultKey, vaultRelativePath)
                val trace = (loaded as? ReadingTraceReadResult.Valid)?.trace
                val inFile = trace?.memos.orEmpty()
                val memos = mergeMarginMemos(inFile, held.orEmpty())
                MemoLoad(
                    memos = memos,
                    notInFile = memos - inFile.toSet(),
                    fileRead = when {
                        // 預かりを読めなければ、一覧に無いメモを「置けていない」と言えない。
                        held == null -> MemoFileRead.Unconfirmed
                        trace != null -> MemoFileRead.Read
                        confirmAbsence && isConfirmedAbsent(loaded, vaultKey, vaultRelativePath) -> MemoFileRead.ConfirmedAbsent
                        else -> MemoFileRead.Unconfirmed
                    },
                    previousVisit = previousVisitOf(trace?.visits.orEmpty() + requested, readingStartedAt)
                )
            }
        }
    }

    /**
     * 余白メモを**即時に**書き足す。
     *
     * **ユーザーが書いた言葉なので、アプリが落ちても失ってはいけない。**
     * 生成物は作り直せるが、書いた言葉は作り直せない。
     *
     * **戻り値を Boolean にしない。** 「書けた」「まだ書けていないが預かった」
     * 「置けない」「どこにも残っていない」で**呼び出し側の次の行動が違う**ため
     * （→ lessons L28）。とくに [MemoSaveOutcome.Full] を
     * [MemoSaveOutcome.Lost] へ畳まない — 再試行で直るものと、
     * メモを減らさなければ直らないものは別である。
     *
     * **保存の可否を「生成物があるか」で決めない**（→ features/reflect_margin_memo.md 判断3）。
     * ここには組の相手を確かめる分岐が無い。
     */
    suspend fun appendMemo(
        vaultRelativePath: String,
        memo: MarginMemo
    ): MemoSaveOutcome {
        // **要求の所有者を、非同期へ入る前に固定する**（→ docs/dev/lessons.md L26）。
        // この後の `persistence.load` は同期I/Oで、戻る頃には別のノートを開いている場合がある。
        val ownerSessionId = session?.id
        // Vault未選択では保存先が無く、預ける先も無い。
        val vaultKey = currentVaultKey()
            ?: return holdOrLose(ownerSessionId, null, vaultRelativePath, memo)
        return withContext(ioDispatcher) {
            // **これから書くノートは触らない。** 下の保存が同じファイルを扱う。
            writeHeldMemos(exceptPath = vaultRelativePath)
            writeMutex.withLock {
                val existing = try {
                    (persistence.load(vaultRelativePath, vaultKey) as? ReadingTraceReadResult.Valid)
                        ?.trace
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                // **預かりを合流してから足す**（→ §7 の契約2）。
                // ファイルだけを基準にすると、預かっている分だけ上限を数え損ねる。
                val held = heldStore.memos(vaultKey, vaultRelativePath).orEmpty()
                val next = mergeMarginMemos(mergeMarginMemos(existing?.memos.orEmpty(), held), listOf(memo))
                // **古いものから捨てない。** 置けないと伝えて、入力は呼び出し側が保つ。
                if (next.size > ReadingTraceLimits.MAX_MEMOS) return@withLock MemoSaveOutcome.Full
                if (existing == null) {
                    // 痕跡がまだ無い（または読めない）＝この閲覧で訪問が確定していない。
                    // セッションへ預け直して、離脱時の書き込みに載せる。
                    return@withLock holdOrLose(ownerSessionId, vaultKey, vaultRelativePath, memo)
                }
                val saved = try {
                    persistence.save(existing.copy(memos = next), vaultKey)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                if (saved is ReadingTraceSaveResult.Success) {
                    // **ファイルに在ることを確かめたので、預かりから外してよい**（→ 契約3）。
                    heldStore.remove(vaultKey, vaultRelativePath) { it in next }
                    MemoSaveOutcome.Saved
                } else if ((saved as? ReadingTraceSaveResult.Failure)?.tooLarge == true) {
                    // 件数の上限と同じ。待っても直らない。
                    MemoSaveOutcome.Full
                } else if (
                    holdOrLose(ownerSessionId, vaultKey, vaultRelativePath, memo) == MemoSaveOutcome.Held ||
                    // もう別のノートへ移っていても預かる。
                    heldStore.hold(vaultKey, vaultRelativePath, memo)
                ) {
                    MemoSaveOutcome.Held
                } else {
                    MemoSaveOutcome.Lost
                }
            }
        }
    }

    /**
     * 余白メモを1件消す。**ファイルと預かりの両方から、書き込みの錠の内側で外す**（→ §7 の契約5）。
     *
     * 片方でも残すと、次の書き込み契機で合流して**消したはずのメモが復活する。**
     * 外せなければ「どこかに残っている」ことまで保証して [MemoDeleteOutcome.Failed] を返す。
     */
    suspend fun deleteMemo(
        vaultRelativePath: String,
        memo: MarginMemo
    ): MemoDeleteOutcome {
        val vaultKey = currentVaultKey() ?: return MemoDeleteOutcome.Failed
        return withContext(ioDispatcher) {
            writeMutex.withLock {
                val notInFile = try {
                    when (val loaded = persistence.load(vaultRelativePath, vaultKey)) {
                        is ReadingTraceReadResult.Valid -> {
                            val trace = loaded.trace
                            memo !in trace.memos ||
                                persistence.save(trace.copy(memos = trace.memos - memo), vaultKey) is ReadingTraceSaveResult.Success
                        }
                        // 壊れている痕跡は中身を判断できない。消せたと言わない。
                        else -> isConfirmedAbsent(loaded, vaultKey, vaultRelativePath)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    false
                }
                if (notInFile && heldStore.remove(vaultKey, vaultRelativePath) { it == memo }) {
                    MemoDeleteOutcome.Deleted
                } else {
                    MemoDeleteOutcome.Failed
                }
            }
        }
    }

    /**
     * 整理画面から痕跡を1件消す。**まだ書けていないメモも、同じ錠の内側で捨てる** —
     * 残すと、次の書き込みのついでに痕跡が作り直され、消した言葉が同じ名前のノートへ戻る。
     *
     * **[isStillOrphan] は錠の内側で、消す直前に確かめる。** 別のノートの保存を待つ間に同期でノートが戻ると、
     * 待つ前の答えで消した痕跡は生きている。false なら何も変えない。
     *
     * **預かりを外すのは、痕跡がもう無いと分かってから。** 先に外すと、痕跡を消せなかったときや途中で落ちたときに、
     * 置いたと伝えたメモがどこにも残らない。預かりを外せなかったら false を返し、もう一度頼まれたら続きから消す。
     */
    suspend fun deleteTrace(
        key: String,
        vaultKey: String,
        vaultRelativePath: String,
        isStillOrphan: suspend () -> Boolean
    ): Boolean = withContext(ioDispatcher) {
        writeMutex.withLock {
            if (!isStillOrphan()) return@withLock false
            val gone = persistence.deleteByKey(key, vaultKey) ||
                isConfirmedAbsent(ReadingTraceReadResult.None, vaultKey, vaultRelativePath)
            if (!gone) return@withLock false
            val noteId = noteId(vaultKey, vaultRelativePath)
            deletedAt[noteId] = sequence
            requestedVisits.remove(noteId)
            heldStore.remove(vaultKey, vaultRelativePath) { true }
        }
    }

    /**
     * 離れたノートに残っている預かりを書き直す。**書き込み契機のたびに先頭で試す。**
     *
     * 離れるときの保存に失敗したノートは、もう一度開くまで書く契機が無い。
     * ファイルが在ればメモを**合流**させ、まだ無ければ、そのとき書けなかった訪問と一緒に作る。
     *
     * **日時で新旧を決めない。** 1ノート1組だった返事は「どちらを残すか」を決める必要が
     * あったが、メモは両方を残せる（→ features/reflect_margin_memo.md 判断5）。
     *
     * **[exceptPath] には触らない。** 呼び出し側がこれから書くので、同じファイルへ2回書くことになる。
     */
    private suspend fun writeHeldMemos(exceptPath: String) {
        // Vaultが切り替わっていたら書かない。旧Vaultの内容を新Vaultへ入れない。
        val vaultKey = currentVaultKey() ?: return
        heldStore.knownPaths(vaultKey).filter { it != exceptPath }.forEach { path ->
            writeMutex.withLock {
                // **錠の内側で預かりを読み直す**（→ §7 の契約4）。
                // 先に取った写しで書くと、待っている間に消されたメモを**書き戻して復活させる。**
                val held = heldStore.memos(vaultKey, path).orEmpty()
                val loaded = persistence.load(path, vaultKey)
                val existing = (loaded as? ReadingTraceReadResult.Valid)?.trace
                val base = existing ?: requestedVisits[noteId(vaultKey, path)]?.lastOrNull()
                    // **不在を確かめられたときだけ新規として作る**（→ [isConfirmedAbsent]）。
                    ?.takeIf { held.isNotEmpty() && isConfirmedAbsent(loaded, vaultKey, path) }
                    ?.let { requested ->
                        ReadingTrace(
                            vaultRelativePath = path,
                            noteTitle = requested.noteTitle,
                            documentId = requested.documentId,
                            visits = emptyList()
                        ).withVisit(requested.visit)
                    }
                    ?: return@withLock
                val next = base.copy(memos = mergeMarginMemos(base.memos, held))
                // 合流が上限を超えるなら書かない。**預かりは残す** — 捨てるとメモが消える。
                if (next.memos.size > ReadingTraceLimits.MAX_MEMOS) return@withLock
                // 内容が既に反映されていれば書き直す必要はない。
                val inFile = existing?.memos == next.memos || persistence.save(next, vaultKey) is ReadingTraceSaveResult.Success
                if (inFile) heldStore.remove(vaultKey, path) { it in next.memos }
            }
        }
    }

    /**
     * 書けなかったメモを**要求を出したセッションへ**預ける。預ける先が無ければ
     * [MemoSaveOutcome.Lost]。
     *
     * **[ownerSessionId] が現在のセッションと違えば預けない。**
     * メモを置いたノートを既に離れているので、預けても行き先は別のノートの痕跡になる。
     * **[MemoSaveOutcome.Lost] を返すのは、そのほうが正直だから** —
     * 別のノートへ混ぜて「保存できた」ことにするより、保存できなかったと言うほうがよい。
     *
     * **`dirty` を立てるのが要点。** 立てないと、直前に訪問を書き終えていた場合に
     * [recordVisit] が「変化なし」で早期returnし、メモが書かれないままセッションが終わる。
     */
    private suspend fun holdOrLose(
        ownerSessionId: Long?,
        vaultKey: String?,
        vaultRelativePath: String,
        memo: MarginMemo
    ): MemoSaveOutcome {
        // Vault未選択では保存先が無いので、預けても行き先が無い。
        if (vaultKey == null) return MemoSaveOutcome.Lost
        val active = session ?: return MemoSaveOutcome.Lost
        if (active.id != ownerSessionId) return MemoSaveOutcome.Lost
        if (active.vaultRelativePath != vaultRelativePath) return MemoSaveOutcome.Lost
        if (!heldStore.hold(vaultKey, vaultRelativePath, memo)) return MemoSaveOutcome.Lost
        active.dirty = true
        return MemoSaveOutcome.Held
    }

    /**
     * [loaded] から、**痕跡がまだ無いと言えるか。** 新規として書いてよいのは、これが true のときだけ。
     *
     * **`None` は不在の証明にならない。** 置き場にファイルが在っても、
     * 読み取りに失敗すれば同じ `None` が返る。置き場の列挙と突き合わせて初めて
     * 「無い」と言える。列挙そのものができないときも**無いとは言わない。**
     *
     * **読む経路と書く経路のすべてがここを通る。** 畳むと、
     * 読めなかっただけの保存済みメモを、訪問の保存が上書きして消す。
     */
    private fun isConfirmedAbsent(loaded: ReadingTraceReadResult, vaultKey: String, vaultRelativePath: String): Boolean = when (loaded) {
        is ReadingTraceReadResult.Valid, is ReadingTraceReadResult.Corrupt -> false
        ReadingTraceReadResult.NeverWritten -> true
        ReadingTraceReadResult.None -> {
            val listing = try {
                persistence.listKeys(vaultKey)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            listing is ReadingTraceKeyListing.Available && ReadingTraceStore.keyFor(vaultRelativePath) !in listing.keys
        }
    }

    /**
     * 現在のセッションの訪問を書き出す。既にこの閲覧で書いた訪問があれば、
     * 増やさずにその1件を差し替える（1回の閲覧＝1訪問を保つ）。
     *
     * 預かっているメモがあれば、**同じ read-modify-write の中で**
     * 一緒に載せる。別のコルーチンで保存すると、訪問より先に走った側が
     * 「痕跡が無い」で諦めるか、後から走った側が古い読み取りで上書きするかのどちらかになる。
     *
     * **預かりを起動前に取り出さない**（→ §7 の契約4・5）。取り出すと、
     * それが削除の届かないもう1つの写しになり、**削除したメモを後から書き戻す。**
     * 錠の内側で読むことだけが、削除と書き込みの順序を保証する。
     *
     * **上限を超えたら既存を変えない**（→ 判断4）。切り詰めて書くと、
     * **別端末や読み戻しで入った保存済みのメモを黙って捨てる**ことになる。
     */
    private fun recordVisit() {
        val active = session ?: return
        // 相対パスが最後まで分からなかったノート（走査に失敗した等）は記録しない。
        val path = active.vaultRelativePath ?: return
        val vaultKey = active.vaultKey
        val noteId = noteId(vaultKey, path)
        val now = clock()
        // 本文がまだ描画されていない（進捗報告が来ていない）場合は読んだと見なさない。
        val worthOnItsOwn = active.dirty && active.elapsedMillis(now) >= MIN_READING_MILLIS && active.totalBlocks > 0
        // null は、起動の直後で前のプロセスの預かりをまだ読んでいない。**無いとは言えない。**
        val held = heldStore.knownMemos(vaultKey, path)
        if (!worthOnItsOwn) {
            if (held != null && held.isEmpty()) return
            // 前のプロセスから戻った預かりでは、この閲覧で何も変わっていなくても1度は書く。
            if (!active.dirty && active.requestedVisits.isNotEmpty()) return
        }
        // **値はここで決める。** 錠を待つ間に別のノートを読み始めるので、後から測るとその時間まで混ざる。
        val visit = ReadingVisit(
            atEpochMillis = now,
            // **メモの見出しと同じ整形をかける。** 生の見出しは上限を超えうるので、そのまま渡すと
            // 検証で弾かれ、そのノートの訪問は再試行しても二度と書けない。照合も同じ整形で行う（→ readFrontier）。
            deepestSectionTitle = composeMemoSectionTitle(active.deepestSectionTitle),
            // totalBlocks が 0 のまま（メモだけ置いて離れた）なら到達率は 0。
            // progressPercent は 0 除算を自分で防ぐので、そのまま渡してよい。
            progressPercent = progressPercent(
                active.deepestBlockIndex,
                active.deepestBlockFraction,
                active.totalBlocks
            ),
            beside = active.beside.leader()?.takeIf { it.vaultRelativePath != path }
        )
        // 起動前に消費済みにして、同じ状態で二重に書き込まないようにする。書けなければ戻す。
        active.requestedVisits += visit
        active.dirty = false
        val request = RequestedVisit(++sequence, active.id, visit, active.noteTitle, active.documentId)
        // 預かりをまだ読んでいなければ、書くと決まってから載せる（→ [saveVisit]）。書かない訪問を前回の読書に数えない。
        if (worthOnItsOwn || held != null) rememberRequested(noteId, request)

        // **起動前に登録する。** 先に起動すると、登録より先に終わった保存が集合に残る。
        val save = persistScope.launch(start = CoroutineStart.LAZY) {
            val saved = withContext(ioDispatcher) {
                // 前回書けなかったぶんがあれば、まずそれを片付ける。
                // これから書くノートは除く（下の保存が同じファイルを扱う）。
                writeHeldMemos(exceptPath = path)
                writeMutex.withLock { saveVisit(vaultKey, path, request, active, worthOnItsOwn) }
            }
            // 書けていなければ「まだ書いていない」状態へ戻し、次の契機（背面化・離脱）で書き直させる。
            // 待っている間に新しい訪問を頼んでいたら、そちらの結果に任せる。
            // **メモは戻さなくてよい。** 預かりはセッションの外にあり、失敗しても手つかずで残っている。
            if (!saved && active.requestedVisits.last() == visit) active.dirty = true
        }
        visitSaves[save] = noteId
        save.invokeOnCompletion { visitSaves.remove(save) }
        save.start()
    }

    /**
     * 訪問を書く。**書き込みの錠の内側で呼ぶ。** この訪問か、同じ閲覧のもっと新しい訪問がファイルに在れば true。
     *
     * **[worthOnItsOwn] でない訪問は、メモを載せるためだけに書く。** 10秒・1ブロックは「一瞬引いてすぐ送った表示を
     * 訪問に数えない」ための条件だが、メモを置いたなら、それはスクロールより強い関与である。
     * だから順番が来た時点で預かりがもう無ければ（先の保存が載せた・消した）書かない。
     * 整理で痕跡を消す前からの閲覧も同じに扱う — 作り直すのは、消した後に置いたメモが在るときだけ。
     * **消す前に頼んだ訪問は、それでも書かない。** 消したはずの読書が、時刻と位置ごと戻る。
     *
     * **頼んだ順に順番が来るとは限らない。** 後から頼んだ訪問が先に書けていたら、古いほうは足さない。
     */
    private fun saveVisit(
        vaultKey: String,
        path: String,
        request: RequestedVisit,
        reading: Session,
        worthOnItsOwn: Boolean
    ): Boolean {
        val noteId = noteId(vaultKey, path)
        // **錠の内側で預かりを読む**（→ §7 の契約4）。
        val held = heldStore.memos(vaultKey, path).orEmpty()
        val cleanedAt = deletedAt[noteId] ?: 0L
        val onlyForMemos = !worthOnItsOwn || request.sessionId <= cleanedAt
        if (request.order <= cleanedAt || (onlyForMemos && held.isEmpty())) {
            requestedVisits.computeIfPresent(noteId) { _, known ->
                known.filter { it !== request }.ifEmpty { null }
            }
            return false
        }
        // 頼んだ時点で載せていなければ載せる。**同じ読書が頼み直した新しい訪問は戻さない。**
        if (requestedVisits[noteId].orEmpty().none { it.sessionId == request.sessionId }) rememberRequested(noteId, request)
        val base = when (val existing = persistence.load(path, vaultKey)) {
            is ReadingTraceReadResult.Valid -> {
                // タイトルと documentId は最新の値へ寄せ直す（改名・別端末での再バインド）。
                val trace = existing.trace.copy(noteTitle = request.noteTitle, documentId = request.documentId)
                val ownVisits = reading.requestedVisits
                if (ownVisits.drop(ownVisits.indexOf(request.visit) + 1).any { it in trace.visits }) return true
                // この閲覧で既に書いた訪問があれば、追記ではなく差し替える。[writeHeldMemos] がこの訪問で痕跡を作っていたときも同じ。
                // **後ろに在ってよいのは、このアプリで同じノートを開き直した読書の訪問だけ**（戻る操作で前の読書を続けたとき）。
                // 別端末が後から追記していれば、素直に追記する。
                val own = trace.visits.indexOfLast { it in ownVisits }
                val reopened = requestedVisits[noteId].orEmpty().map { it.visit }
                if (own >= 0 && trace.visits.drop(own + 1).all { it in reopened }) trace.withoutVisit(own) else trace
            }
            // **不在を確かめられたときだけ新規として作る。** 痕跡にはユーザーが書いた言葉が入っていて、
            // `None` は不在と読み取り失敗の両方で返る。畳むと、読めなかっただけの保存済みメモを上書きして消す。
            else -> {
                // 在るのに読めない／確かめられない。**書かずに諦める。** 預かりは手つかずなので、読めるようになれば次の契機で載る。
                if (!isConfirmedAbsent(existing, vaultKey, path)) return false
                ReadingTrace(
                    vaultRelativePath = path,
                    noteTitle = request.noteTitle,
                    documentId = request.documentId,
                    visits = emptyList()
                )
            }
        }
        val withVisit = base.withVisit(request.visit)
        val merged = mergeMarginMemos(withVisit.memos, held)
        // **上限を超えたら、メモには一切触らず訪問だけ書く。** 切り詰めて書くと、ファイルに既にあるメモを捨てることになる。
        // 入りきらない分は預かりに残るので、どこへも消えない。
        val next = if (merged.size > ReadingTraceLimits.MAX_MEMOS) withVisit else withVisit.copy(memos = merged)
        if (persistence.save(next, vaultKey) !is ReadingTraceSaveResult.Success) return false
        // **ファイルに在ると確かめた分だけを、錠の内側で外す**（→ 契約3）。
        heldStore.remove(vaultKey, path) { it in next.memos }
        return true
    }

    /**
     * [vaultKey] の [vaultRelativePath] へ走っている訪問の保存が終わるまで待つ。保存の失敗・取消でも返る。
     *
     * 離れたノートの訪問は後から保存されるので、切替の直後に同じノートを照合すると
     * 保存前の痕跡（初めて読んだノートなら不在）を読み、**その再会ではカードが出ない。**
     * 再会の照合は痕跡を読む前にこれを待つ（→ features/reunion_card.md「1回目の再会から枠を出す」）。
     *
     * **別の痕跡への保存は待たない。** 遅いSAFや止まった書き込みが1件あるだけで、
     * 関係の無い保存済みのカードまで出なくなる。
     */
    suspend fun awaitVisitSaves(vaultKey: String, vaultRelativePath: String) {
        val key = noteId(vaultKey, vaultRelativePath)
        visitSaves.filterValues { it == key }.keys.joinAll()
    }

    /**
     * 走っている訪問の保存の本数。**終わった保存を外し忘れても待ちは即座に返る**ので、
     * 振る舞いからは見えずに溜まり続ける。外していることはこの本数でしか確かめられない。
     */
    internal fun runningVisitSaveCount(): Int = visitSaves.size

    /**
     * 記録せずにセッションを捨てる。Vault切替時に使う。
     *
     * 起動済みの保存コルーチンには効かないが、それらは要求時点の [Session.vaultKey] を
     * 運んでおり、Gateway が現在のVaultと照合して不一致なら捨てる。ここで捨てるのは
     * 「切替後に新しく保存要求が生まれること」を止めるため。
     */
    fun discard() {
        // **預かりは捨てない。** 鍵に Vault が入っているので別の Vault へは混ざらない。捨てると、走っている
        // 書き込みが空の預かりを元に端末内の控えを書き換え、控えに在った別のメモを消す。
        session = null
        keptForReturn = null
    }

    /**
     * 到達率。分子は「読み終えたブロック数＋最深ブロックの可視割合」。
     *
     * 切り捨てにしているのは、100% を「最終ブロックの末端が画面に入った」場合だけに
     * 限定するため。丸めにすると末尾が少し残っていても100%になり、カードが
     * 「最後まで読んでいます」と誤って断定してしまう。
     */
    private fun progressPercent(
        deepestBlockIndex: Int,
        deepestBlockFraction: Float,
        totalBlocks: Int
    ): Int {
        if (totalBlocks <= 0) return 0
        val reached = deepestBlockIndex.coerceIn(0, totalBlocks - 1) +
            deepestBlockFraction.coerceIn(0f, 1f)
        return (reached * 100f / totalBlocks).toInt().coerceIn(0, 100)
    }

    private companion object {
        const val MIN_READING_MILLIS = 10_000L

        /** 記録を頼んだ訪問を何回分の読書まで持つか。今の読書と、その前の読書。 */
        const val MAX_REQUESTED_READINGS = 2
    }
}

/**
 * 余白メモの保存結果。**Boolean へ畳まない** — 呼び出し側の次の行動が4通りに分かれる。
 *
 * - [Saved] … サイドカーへ書けた。画面は「保存済み」でよい
 * - [Held]  … まだ書けていないが預かった。離脱時に書かれるので、失敗として見せない
 * - [Full]  … 上限に達して置けない。**入力欄の文字は消さない** — メモを減らせばそのまま置ける
 * - [Lost]  … どこにも残っていない。**画面は未保存として見せ、書き直せる状態を保つ**
 *
 * **[Full] を [Lost] へ畳まない。** 再試行で直るものと、
 * メモを減らさなければ直らないものは、ユーザーの次の行動が違う。
 */
internal enum class MemoSaveOutcome { Saved, Held, Full, Lost }

/**
 * 余白メモの削除結果。
 *
 * **[Deleted] は「ファイルにも預かりにも残っていない」ことを意味する**（→ §7 の契約5）。
 * 1箇所でも残っていれば、次の書き込み契機で合流して復活してしまう。
 */
internal enum class MemoDeleteOutcome { Deleted, Failed }

/**
 * 1ノート分のメモの読み込み。[memos] はファイルと預かりを合流した一覧（古い順）で、
 * [notInFile] はそのうち、まだファイルに無いもの。
 * [previousVisit] は今の読書を始める前の最新の訪問（→ features/margin_pane.md §5.7）。
 */
internal data class MemoLoad(
    val memos: List<MarginMemo>,
    val fileRead: MemoFileRead,
    val notInFile: List<MarginMemo> = emptyList(),
    val previousVisit: PreviousVisit? = null
)
