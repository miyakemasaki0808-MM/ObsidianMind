package com.example.newproject.controller

import com.example.newproject.data.HeldMemoStore
import com.example.newproject.data.HeldMemos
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
import com.example.newproject.model.withoutLastVisit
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
     * 預かっているメモの端末内の控え（→ features/reflect_margin_memo.md 判断12）。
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
         * この閲覧で書き込み済みの訪問。背面化のたびに訪問を増やさず、同じ1件を
         * 更新し続けるための目印（→ [recordVisit]）。
         */
        var recordedVisit: ReadingVisit? = null

        /** 前回の書き込み以降に、書き直す価値のある変化があったか。 */
        var dirty = false

        /** 背面にいた時間を除いた読書時間。10秒判定はこれで行う。 */
        fun elapsedMillis(now: Long): Long =
            activeMillis + (resumedAtMillis?.let { now - it } ?: 0L)
    }

    private var session: Session? = null

    /**
     * いま計測を止めている理由。**空になったときだけ計測を再開する。**
     * セッションをまたいで残す — 冊子を見たまま次のノートへ渡ることはできないが、
     * 背面のままノートが切り替わる経路（通知からの復帰など）はあり得る。
     */
    private val pauseReasons = mutableSetOf<ReadingPauseReason>()

    /**
     * **書けなかった痕跡。セッションが終わった後も残す。**
     *
     * [flush] は保存コルーチンを起動した直後に `session = null` にするので、
     * 書き込みが後から失敗しても**戻す先のセッションはもう現役でない**。
     *
     * **持つのは返事ではなく、保存しようとした [ReadingTrace] そのもの。** 返事だけでは
     * 既存の痕跡へ載せ直すことしかできず、初読で痕跡の新規作成が失敗した回を復旧できない。
     *
     * **ノート単位で持つ**（キーは Vault＋相対パス）。単一スロットだと、Aが退避中にBで返事を
     * 書いた瞬間にAが消える。プロセスが終わると訪問は失われる。メモは [heldStore] の控えに残る。
     */
    private val pendingWrites = LinkedHashMap<String, PendingWrite>()

    /**
     * **まだサイドカーへ載せていない余白メモ。セッションに持たせない。**
     *
     * 置いた直後に単独で保存できないことがある。訪問は離脱・背面化でしか書かれず、
     * `validateReadingTrace` は訪問が1件以上あることを要求するので、
     * **初読の最中に置いた1件目には載せる先のファイルがまだ無い。**
     *
     * **セッションではなくここが持つ理由は2つある。**
     * - [flush] は保存を起動した直後に `session = null` にするので、
     *   セッションに置くと**書けなかった分の戻し先が消える**
     * - 削除は書き込みの錠の内側で当たる必要があり、
     *   **セッションから取り出したスナップショットには届かない**（取り出した瞬間に第4の写しができる）
     *
     * キーは Vault＋相対パス。単一の読みは錠なしで許す（門番の判定に使うだけ）が、
     * **読んで書く操作は [pendingMutex] の内側で行う。**
     */
    private val heldMemos = ConcurrentHashMap<String, List<MarginMemo>>()

    /** [heldStore] の控えを [heldMemos] へ合流させたか。→ [restoreHeldMemos] */
    @Volatile
    private var heldRestored = false

    /**
     * [pendingWrites] 専用のロック。
     *
     * このMapは Main（`persistScope` の土台）と IO の両方から触られる。
     * [writeMutex] と兼用しないのは、退避の書き直しが
     * 「スナップショットを取る → 1件ずつ writeMutex で保存する → 消す」という順で動き、
     * **保存の間はこちらを離しておく**必要があるため。
     * 取得順は常に `writeMutex → pendingMutex` の一方向に保つ（逆は作らない）。
     */
    private val pendingMutex = Mutex()

    /**
     * 走っている訪問の保存と、その保存先（Vaultキーと相対パス → [pendingKey]）。→ [awaitVisitSaves]
     * Main と完了通知の両方から触るので並行なマップで持つ。
     */
    private val visitSaves = ConcurrentHashMap<Job, String>()

    /**
     * ノートごとに、記録を頼んだ訪問（キーは [pendingKey]）。**読書ごとに1件、新しい [MAX_REQUESTED_READINGS] 回分まで。**
     * Main からだけ触る。
     *
     * 訪問はノートを離れてから非同期に書かれるので、離れてすぐ戻ると、ファイルにはまだ前の読書が無い。
     * **書き終わりは待たない** — 待つと保存が止まったときにメモまで読めず、置けなくなる。
     * 代わりにここから足して前回の読書を選ぶ（→ [loadMemos]）。保存に失敗した訪問も、読んだことには変わりない。
     * キーが Vault を含むので、Vault を替えても別の Vault の読書は混ざらない（切替で捨てる必要が無い）。
     *
     * **今の読書の訪問で、前の読書の分を押し出さない。** 1ノート1枠にすると、背面へ回して今の訪問を頼んだ時点で
     * 前の読書の分が消える。読み直すと今の分は開始時刻で除くので、さらに古い訪問を前回として選んでしまう。
     */
    private val requestedVisits = HashMap<String, List<RequestedVisit>>()

    /** 記録を頼んだ訪問と、頼んだ読書（[Session.id]）。同じ読書が頼み直したら差し替える。 */
    private class RequestedVisit(val sessionId: Long, val visit: ReadingVisit)

    /** 書けなかった痕跡。Vaultキーごと持つ（切替後に別Vaultへ書かないため）。 */
    private class PendingWrite(val vaultKey: String, val trace: ReadingTrace)

    private fun pendingKey(vaultKey: String, path: String) = "$vaultKey\n$path"

    /**
     * 書けなかった痕跡を覚える。
     *
     * **メモを持つ痕跡だけを積む。** 訪問だけの失敗はセッション側の巻き戻し
     * （`dirty` / `recordedVisit`）が同じ閲覧のうちに書き直し、失ってももう一度読めば付き直る。
     * **メモは作り直せない。** 訪問だけの退避で上限を埋めて、メモ付きの退避を押し出さないためでもある。
     *
     * **同じノートの既存の退避を置換せず、メモを合流させる。** 置換すると、
     * 「Aの保存に失敗 → 退避 → Bを置いて保存に失敗」でAが消える
     * （返事は1ノート1組の上書きだったので置換でよかったが、メモは独立に並ぶ
     * → features/reflect_margin_memo.md §7）。
     */
    private suspend fun rememberPendingWrite(vaultKey: String, trace: ReadingTrace) {
        if (trace.memos.isEmpty()) return
        pendingMutex.withLock {
            val key = pendingKey(vaultKey, trace.vaultRelativePath)
            val existing = pendingWrites[key]
            if (existing == null && pendingWrites.size >= MAX_PENDING_WRITES) {
                pendingWrites.remove(pendingWrites.keys.first())
            }
            val merged = if (existing == null) {
                trace
            } else {
                trace.copy(memos = mergeMarginMemos(existing.trace.memos, trace.memos))
            }
            pendingWrites[key] = PendingWrite(vaultKey, merged)
        }
    }

    /**
     * 退避しているメモ。**書き込みの直前に合流させるために引く。**
     *
     * 真実は永続ファイル・セッションの預かり・退避の3箇所に分かれて存在しうるので、
     * **どれか1つを真実と見なさない**（→ features/reflect_margin_memo.md §7 の契約1・2）。
     */
    private suspend fun pendingWriteMemos(vaultKey: String, path: String): List<MarginMemo> =
        pendingMutex.withLock { pendingWrites[pendingKey(vaultKey, path)]?.trace?.memos }.orEmpty()

    /**
     * 退避を捨てる。**中身がファイルに在ることを確かめた呼び出し側だけが呼ぶ**
     * （→ 契約3）。ノート単位で無条件に捨てると、書けていないメモを道連れにする。
     */
    private suspend fun forgetPendingWrite(vaultKey: String, path: String) {
        pendingMutex.withLock { pendingWrites.remove(pendingKey(vaultKey, path)) }
    }

    private var sessionCounter = 0L

    /**
     * ノートを開いた。ここから読書時間の計測を始める。
     *
     * [vaultRelativePath] は未確定なら null で構わない（[bindPath] で後から埋める）。
     * 最後まで埋まらなければ [flush] は何も記録しない。
     *
     * @return このセッションの識別子。[bindPath] に渡す。
     */
    fun onNoteOpened(vaultRelativePath: String?, noteTitle: String, documentId: String?): Long {
        val id = ++sessionCounter
        // Vault未選択なら保存先が無いので、そもそも追跡しない。
        val vaultKey = currentVaultKey()
        val now = clock()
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
     */
    fun flush() {
        recordVisit()
        session = null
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
        val resumedAt = active.resumedAtMillis
        if (resumedAt != null) {
            active.activeMillis += clock() - resumedAt
            active.resumedAtMillis = null
        }
        active.beside.pause()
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
        val active = session ?: return
        active.beside.resume()
        if (active.resumedAtMillis != null) return
        active.resumedAtMillis = clock()
        // 復帰後に離脱すれば最終閲覧日時は更新すべきなので、書き直す対象とする。
        active.dirty = true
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
     * **3箇所を合流して返す**（→ features/reflect_margin_memo.md §7 の契約1・2）。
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
        // **頼んだ時点で決める**（→ lessons L26）。どちらも Main からだけ触る値なので、IO へ移る前に読む。
        val requested = requestedVisits[pendingKey(vaultKey, vaultRelativePath)].orEmpty().map { it.visit }
        val readingStartedAt = session
            ?.takeIf { it.vaultKey == vaultKey && it.vaultRelativePath == vaultRelativePath }
            ?.openedAtMillis
            ?: clock()
        return withContext(ioDispatcher) {
            restoreHeldMemos()
            // **無いことの確認も同じ錠の内側で行う。** 外へ出すと、確かめるまでの間に書かれたファイルを見落とす。
            val (trace, fileRead) = writeMutex.withLock {
                when (val loaded = persistence.load(vaultRelativePath, vaultKey)) {
                    is ReadingTraceReadResult.Valid -> loaded.trace to MemoFileRead.Read
                    ReadingTraceReadResult.None ->
                        null to
                            if (confirmAbsence && isConfirmedAbsent(vaultKey, vaultRelativePath)) {
                                MemoFileRead.ConfirmedAbsent
                            } else {
                                MemoFileRead.Unconfirmed
                            }
                    is ReadingTraceReadResult.Corrupt -> null to MemoFileRead.Unconfirmed
                }
            }
            val pending = pendingWriteMemos(vaultKey, vaultRelativePath)
            val held = heldMemosFor(vaultKey, vaultRelativePath)
            MemoLoad(
                memos = mergeMarginMemos(mergeMarginMemos(trace?.memos.orEmpty(), pending), held),
                fileRead = fileRead,
                previousVisit = previousVisitOf(trace?.visits.orEmpty() + requested, readingStartedAt)
            )
        }
    }

    /** このノートで預かっているメモ。 */
    private fun heldMemosFor(vaultKey: String, vaultRelativePath: String): List<MarginMemo> =
        heldMemos[pendingKey(vaultKey, vaultRelativePath)].orEmpty()

    /**
     * 前のプロセスが預かったまま終わったメモを戻す。**預かりを読み書きする I/O の入口で必ず通す** —
     * 通さずに預かりを書き換えると、控えに在った別のメモを上書きして消す。
     */
    private suspend fun restoreHeldMemos() = pendingMutex.withLock {
        if (heldRestored) return@withLock
        heldStore.loadAll().forEach { held ->
            val key = pendingKey(held.vaultKey, held.vaultRelativePath)
            heldMemos[key] = mergeMarginMemos(heldMemos[key].orEmpty(), held.memos)
        }
        heldRestored = true
    }

    /**
     * 預かる。**端末内に控えられたときだけ預かり、控えられなければ false。**
     * 受け取ると入力欄は空になるので、メモリだけで預かると、プロセスが終わった時点でどこにも残らない。
     */
    private suspend fun holdMemo(vaultKey: String, vaultRelativePath: String, memo: MarginMemo): Boolean =
        pendingMutex.withLock {
            val next = mergeMarginMemos(heldMemosFor(vaultKey, vaultRelativePath), listOf(memo))
            heldStore.save(HeldMemos(vaultKey, vaultRelativePath, next)).also { kept ->
                if (kept) heldMemos[pendingKey(vaultKey, vaultRelativePath)] = next
            }
        }

    /**
     * [dropped] に当たるメモを預かりと控えから外す。控えを置き換えられなくても預かりからは外す —
     * 古い控えが次の起動で戻っても、合流が同じメモを1件に畳む。
     */
    private suspend fun dropHeldMemos(vaultKey: String, vaultRelativePath: String, dropped: (MarginMemo) -> Boolean) =
        pendingMutex.withLock {
            val key = pendingKey(vaultKey, vaultRelativePath)
            val held = heldMemos[key].orEmpty()
            val next = held.filterNot(dropped)
            if (next == held) return@withLock
            if (next.isEmpty()) heldMemos.remove(key) else heldMemos[key] = next
            heldStore.save(HeldMemos(vaultKey, vaultRelativePath, next))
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
     * 1件消さなければ直らないものは別である。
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
            restoreHeldMemos()
            // **これから書くノートは触らない。** 下の保存が同じファイルを扱う。
            flushPendingWrites(excludePath = vaultRelativePath)
            writeMutex.withLock {
                val existing = try {
                    (persistence.load(vaultRelativePath, vaultKey) as? ReadingTraceReadResult.Valid)
                        ?.trace
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                // **3箇所を合流してから足す**（→ §7 の契約2）。
                // ファイルだけを基準にすると、退避中のメモが次の保存で消える。
                val base = mergeMarginMemos(
                    mergeMarginMemos(
                        existing?.memos.orEmpty(),
                        pendingWriteMemos(vaultKey, vaultRelativePath)
                    ),
                    heldMemosFor(vaultKey, vaultRelativePath)
                )
                val next = mergeMarginMemos(base, listOf(memo))
                // **古いものから捨てない。** 置けないと伝えて、入力は呼び出し側が保つ。
                if (next.size > ReadingTraceLimits.MAX_MEMOS) return@withLock MemoSaveOutcome.Full
                if (existing == null) {
                    // 痕跡がまだ無い（または読めない）＝この閲覧で訪問が確定していない。
                    // セッションへ預け直して、離脱時の書き込みに載せる。
                    return@withLock holdOrLose(ownerSessionId, vaultKey, vaultRelativePath, memo)
                }
                val attempted = existing.copy(memos = next)
                val saved = try {
                    persistence.save(attempted, vaultKey)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
                if (saved is ReadingTraceSaveResult.Success) {
                    // **ファイルに在ることを確かめたので、預かりと退避から外してよい**（→ 契約3）。
                    // `next` は両方を合流した結果なので、取りこぼしは無い。
                    forgetHeldMemos(vaultKey, vaultRelativePath, next)
                    forgetPendingWrite(vaultKey, vaultRelativePath)
                    MemoSaveOutcome.Saved
                } else if ((saved as? ReadingTraceSaveResult.Failure)?.tooLarge == true) {
                    // 件数の上限と同じ。待っても直らず、1件消せば置ける。
                    MemoSaveOutcome.Full
                } else if (
                    holdOrLose(ownerSessionId, vaultKey, vaultRelativePath, memo) == MemoSaveOutcome.Held ||
                    // もう別のノートへ移っていても預かる。
                    holdMemo(vaultKey, vaultRelativePath, memo)
                ) {
                    rememberPendingWrite(vaultKey, attempted)
                    MemoSaveOutcome.Held
                } else {
                    // **預かれなかったメモは退避にも積まない。** 入力欄に残るので、置き直すと2件になる。
                    MemoSaveOutcome.Lost
                }
            }
        }
    }

    /**
     * 余白メモを1件消す。**3箇所すべてから、書き込みの錠の内側で外す**（→ §7 の契約5）。
     *
     * 1箇所でも残すと、次の書き込み契機で合流して**消したはずのメモが復活する。**
     */
    suspend fun deleteMemo(
        vaultRelativePath: String,
        memo: MarginMemo
    ): MemoDeleteOutcome {
        val vaultKey = currentVaultKey() ?: return MemoDeleteOutcome.Failed
        return withContext(ioDispatcher) {
            restoreHeldMemos()
            writeMutex.withLock {
                // **消えたことを確かめてから、預かりと退避を捨てる。**
                //
                // 先にメモリ側を消していたころは、永続側が `Failed` を返しても
                // 預かりが戻らず、**画面の一覧だけが復旧して、次に開くと消えていた。**
                // 失敗したメモは「どこかに残っている」ことまで保証する。
                val loaded = try {
                    persistence.load(vaultRelativePath, vaultKey)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    return@withLock MemoDeleteOutcome.Failed
                }
                val confirmed = when (loaded) {
                    is ReadingTraceReadResult.Valid -> {
                        val trace = loaded.trace
                        if (trace.memos.none { it == memo }) {
                            // ファイルには元から無い。預かりと退避を消せば消え切る。
                            true
                        } else {
                            val saved = try {
                                persistence.save(
                                    trace.copy(memos = trace.memos.filterNot { it == memo }),
                                    vaultKey
                                )
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                null
                            }
                            saved is ReadingTraceSaveResult.Success
                        }
                    }
                    // **「無い」と「読めなかった」を索引で突き合わせて区別する。**
                    // `None` だけでは足りない — 置き場にファイルが在っても、
                    // 読み取りに失敗すれば同じ `None` が返る。
                    ReadingTraceReadResult.None -> isConfirmedAbsent(vaultKey, vaultRelativePath)
                    // 壊れている痕跡は中身を判断できない。消せたと言わない。
                    is ReadingTraceReadResult.Corrupt -> false
                }
                if (!confirmed) return@withLock MemoDeleteOutcome.Failed

                // ここまで来て初めて、預かりと退避から外す（→ §7 の契約5）。
                // 1箇所でも残すと、次の書き込み契機で合流して復活する。
                removeHeldMemo(vaultKey, vaultRelativePath, memo)
                pendingMutex.withLock {
                    val key = pendingKey(vaultKey, vaultRelativePath)
                    pendingWrites[key]?.let { pending ->
                        val remaining = pending.trace.memos.filterNot { it == memo }
                        pendingWrites[key] = PendingWrite(
                            pending.vaultKey,
                            pending.trace.copy(memos = remaining)
                        )
                    }
                }
                MemoDeleteOutcome.Deleted
            }
        }
    }

    /**
     * 退避してある痕跡を書き直す。**書き込み契機のたびに先頭で試す。**
     *
     * ファイルが無ければ退避した痕跡をそのまま作る（**新規作成の失敗も復旧できる**）。
     * 既にあれば、そこへメモを**合流**させる — 待っている間に訪問が増えている可能性が
     * あるので丸ごと上書きはせず、メモは配列なのでどちらも残せる。
     *
     * **日時で新旧を決めない。** 1ノート1組だった返事は「どちらを残すか」を決める必要が
     * あったが、メモは両方を残せる（→ features/reflect_margin_memo.md 判断5）。
     */
    private suspend fun flushPendingWrites(excludePath: String? = null) {
        // Vaultが切り替わっていたら書かない。旧Vaultの内容を新Vaultへ入れない。
        val current = currentVaultKey() ?: return
        val targets = pendingMutex.withLock {
            pendingWrites.entries
                .filter { it.value.vaultKey == current }
                // **これから書くノートは触らない。** 現セッションの巻き戻し（dirty）と
                // 二重に走り、同じファイルへ2回書くことになる。
                .filterNot { it.value.trace.vaultRelativePath == excludePath }
                .map { it.key }
        }
        targets.forEach { key ->
            // **保存中は pendingMutex を離す。** 握ったまま writeMutex を取ると
            // ロック順が逆向きの経路（保存の中から退避を積む）と噛み合わない。
            val written = writeMutex.withLock {
                // **錠の内側で退避を読み直す**（→ §7 の契約4）。
                // 先に取ったスナップショットで書くと、待っている間に消されたメモを
                // **書き戻して復活させる。**
                val pending = pendingMutex.withLock { pendingWrites[key] }
                    ?: return@withLock false
                if (pending.trace.memos.isEmpty()) return@withLock true
                val existing = (
                    persistence.load(pending.trace.vaultRelativePath, pending.vaultKey)
                        as? ReadingTraceReadResult.Valid
                    )?.trace
                val next = if (existing == null) {
                    // **不在を確かめられたときだけ新規として作る**（→ 保存側と同じ規則）。
                    // 読めなかっただけのファイルへ退避を丸ごと書くと、
                    // 読めていない保存済みメモを上書きして消す。
                    if (!isConfirmedAbsent(pending.vaultKey, pending.trace.vaultRelativePath)) {
                        return@withLock false
                    }
                    pending.trace
                } else {
                    existing.copy(memos = mergeMarginMemos(existing.memos, pending.trace.memos))
                }
                // 合流が上限を超えるなら書かない。**退避は残す** — 捨てるとメモが消える。
                if (next.memos.size > ReadingTraceLimits.MAX_MEMOS) return@withLock false
                // 内容が既に反映されていれば書き直す必要はない。
                val saved = (existing != null && existing.memos == next.memos) ||
                    persistence.save(next, pending.vaultKey) is ReadingTraceSaveResult.Success
                // 離れたノートの預かりはここで片付く。残すと、別の端末で消したメモが次の起動で戻る。
                if (saved) forgetHeldMemos(pending.vaultKey, next.vaultRelativePath, next.memos)
                saved
            }
            if (written) {
                pendingMutex.withLock {
                    // 書いた後に同じキーへ新しいメモが積まれていたら消さない
                    // （消すと、書けていない新しいメモまで捨てる）。
                    val latest = pendingWrites[key]
                    if (latest != null && latest.trace.memos.isEmpty()) pendingWrites.remove(key)
                }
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
        if (!holdMemo(vaultKey, vaultRelativePath, memo)) return MemoSaveOutcome.Lost
        active.dirty = true
        // ここでは完成した痕跡を作れない（訪問がまだ無い）ので、退避には積まない。
        // 離脱時に痕跡ごと組み立てて保存を試み、そこで失敗したら丸ごと退避される。
        return MemoSaveOutcome.Held
    }

    /**
     * 読み込みが `None` だったとき、**本当にファイルが無いと言えるか。**
     *
     * **`None` は不在の証明にならない。** 置き場にファイルが在っても、
     * 読み取りに失敗すれば同じ `None` が返る。置き場の列挙と突き合わせて初めて
     * 「無い」と言える。列挙そのものができないときも**無いとは言わない。**
     *
     * **読む経路と書く経路の両方がここを通る。** 削除だけ直して保存側に当てないと、
     * 読めなかっただけの保存済みメモを訪問の保存が上書きして消す。
     */
    private fun isConfirmedAbsent(vaultKey: String, vaultRelativePath: String): Boolean {
        val listing = try {
            persistence.listKeys(vaultKey)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return false
        }
        if (listing !is ReadingTraceKeyListing.Available) return false
        return ReadingTraceStore.keyFor(vaultRelativePath) !in listing.keys
    }

    /**
     * **ファイルに在ることを確かめたメモだけを**預かりから外す（→ §7 の契約3）。
     *
     * 一括で空にしない。待っているあいだに置かれた新しいメモまで捨ててしまう。
     */
    private suspend fun forgetHeldMemos(
        vaultKey: String,
        vaultRelativePath: String,
        stored: List<MarginMemo>
    ) {
        dropHeldMemos(vaultKey, vaultRelativePath) { it in stored }
    }

    /** 消されたメモを預かりから外す（→ §7 の契約5）。 */
    private suspend fun removeHeldMemo(
        vaultKey: String,
        vaultRelativePath: String,
        memo: MarginMemo
    ) {
        dropHeldMemos(vaultKey, vaultRelativePath) { it == memo }
    }

    /**
     * 現在のセッションの訪問を書き出す。既にこの閲覧で書いた訪問があれば、
     * 増やさずにその1件を差し替える（1回の閲覧＝1訪問を保つ）。
     *
     * 預かっているメモと**退避しているメモ**があれば、**同じ read-modify-write の中で**
     * 一緒に載せる。別のコルーチンで保存すると、訪問より先に走った側が
     * 「痕跡が無い」で諦めるか、後から走った側が古い読み取りで上書きするかのどちらかになる。
     *
     * **預かりを起動前に取り出さない**（→ §7 の契約4・5）。取り出すと、
     * それが削除の届かない第4の写しになり、**削除したメモを後から書き戻す。**
     * 錠の内側で読むことだけが、削除と書き込みの順序を保証する。
     *
     * **上限を超えたら既存を変えない**（→ 判断4）。切り詰めて書くと、
     * **別端末や読み戻しで入った保存済みのメモを黙って捨てる**ことになる。
     */
    private fun recordVisit() {
        val active = session ?: return
        // 前回の書き込みから何も変わっていなければ、SAF書込を出さない。
        // 並べた相手の時間は書いた後は止まっていて、数え直すのは [resume] からなので、相手だけが替わることは無い。
        if (!active.dirty) return
        // 相対パスが最後まで分からなかったノート（走査に失敗した等）は記録しない。
        val path = active.vaultRelativePath ?: return
        // **メモを預かっているときは読書量の門番を通す。**
        // 10秒・1ブロックは「一瞬引いてすぐ送った表示を訪問に数えない」ための条件だが、
        // ユーザーがメモを置いたなら、それはスクロールより強い関与である。
        // ここを通さないと、条件未達で離れた瞬間に**預かったメモが消える**
        // （画面には「保存中」と出たまま）。
        val holdsMemos = heldMemosFor(active.vaultKey, path).isNotEmpty()
        if (!holdsMemos) {
            if (active.elapsedMillis(clock()) < MIN_READING_MILLIS) return
            // 本文がまだ描画されていない（進捗報告が来ていない）場合は読んだと見なさない。
            if (active.totalBlocks <= 0) return
        }

        val visit = ReadingVisit(
            atEpochMillis = clock(),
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
        // 起動前に消費済みにして、同じ状態で二重に書き込まないようにする。
        // 書けなかった場合はこの2つを戻し、次の契機で書き直させる（下の Failure 分岐）。
        val previous = active.recordedVisit
        active.recordedVisit = visit
        active.dirty = false
        val requestKey = pendingKey(active.vaultKey, path)
        val otherReadings = requestedVisits[requestKey].orEmpty().filter { it.sessionId != active.id }
        requestedVisits[requestKey] = (otherReadings + RequestedVisit(active.id, visit)).takeLast(MAX_REQUESTED_READINGS)
        val title = active.noteTitle
        val documentId = active.documentId
        val vaultKey = active.vaultKey
        val owner = active

        // **起動前に登録する。** 先に起動すると、登録より先に終わった保存が集合に残る。
        val save = persistScope.launch(start = CoroutineStart.LAZY) {
            // 前回書けなかったぶんがあれば、まずそれを片付ける。
            // これから書くノートは除く（下の保存が同じファイルを扱う）。
            withContext(ioDispatcher) {
                restoreHeldMemos()
                flushPendingWrites(excludePath = path)
            }
            // 合流が上限を超えたか。**超えたらメモを書かない**（訪問だけ書く）。
            var overCapacity = false
            val result = withContext(ioDispatcher) {
                writeMutex.withLock {
                    val base = when (val existing = persistence.load(path, vaultKey)) {
                        is ReadingTraceReadResult.Valid -> {
                            // タイトルと documentId は最新の値へ寄せ直す（改名・別端末での再バインド）。
                            val trace = existing.trace.copy(noteTitle = title, documentId = documentId)
                            // この閲覧で既に書いた訪問が末尾にあれば、追記ではなく差し替える。
                            // 別端末が後から追記していれば末尾が一致しないので、その時は素直に追記する。
                            // withoutLastVisit は累計も戻す（戻さないと背面化のたびに回数が増える）。
                            if (previous != null && trace.visits.lastOrNull() == previous) {
                                trace.withoutLastVisit()
                            } else {
                                trace
                            }
                        }
                        // **不在を確かめられたときだけ新規として作る。**
                        //
                        // かつては破損も含めて上書きで作り直していた。サイドカーが
                        // 作り直せるものだけを持っていた頃は正しかったが、**v7 からは
                        // ユーザーが書いた言葉が入っている。** `None` は不在と
                        // 読み取り失敗の両方で返るので、畳むと**読めなかっただけの
                        // 保存済みメモを訪問の保存で上書きして消す。**
                        else -> {
                            if (!isConfirmedAbsent(vaultKey, path)) {
                                // 在るのに読めない／確かめられない。**書かずに諦める。**
                                // 預かりと退避は手つかずなので、読めるようになれば次の契機で載る。
                                return@withLock ReadingTraceSaveResult.Failure(
                                    "痕跡を読み取れないため上書きしませんでした。"
                                )
                            }
                            ReadingTrace(
                                vaultRelativePath = path,
                                noteTitle = title,
                                documentId = documentId,
                                visits = emptyList()
                            )
                        }
                    }
                    // **3箇所を合流させる**（→ §7 の契約2・3）。退避を載せずに書いて
                    // 成功扱いにすると、書けていないメモを持ったまま退避を捨てることになる。
                    val withVisit = base.withVisit(visit)
                    // **錠の内側で預かりと退避を読む**（→ 契約4）。
                    val merged = mergeMarginMemos(
                        mergeMarginMemos(withVisit.memos, pendingWriteMemos(vaultKey, path)),
                        heldMemosFor(vaultKey, path)
                    )
                    // **上限を超えたら、メモには一切触らず訪問だけ書く。**
                    // 切り詰めて書くと、ファイルに既にあるメモを捨てることになる。
                    // 入りきらない分は預かりと退避に残るので、どこへも消えない。
                    overCapacity = merged.size > ReadingTraceLimits.MAX_MEMOS
                    val next = if (overCapacity) withVisit else withVisit.copy(memos = merged)
                    val saved = persistence.save(next, vaultKey)
                    // **退避の更新を錠の内側で確定する**（→ §7 の契約4）。
                    // 錠の外へ出すと、保存が失敗して錠を離した隙に完了した削除を、
                    // 遅れて走る退避が**巻き戻して復活させる。**
                    if (saved is ReadingTraceSaveResult.Failure) {
                        // 痕跡の新規作成が失敗した回を救えるのはここだけ
                        // （ファイルが無いと、メモだけでは載せる先が無い）。
                        rememberPendingWrite(vaultKey, next)
                    } else if (!overCapacity) {
                        // 書けた痕跡には預かりも退避も合流済みなので、どちらも用済み（→ 契約3）。
                        // **上限超過で書けなかったときは、どちらも残す。**
                        forgetHeldMemos(vaultKey, path, next.memos)
                        forgetPendingWrite(vaultKey, path)
                    }
                    saved
                }
            }
            // 書けていなければ「まだ書いていない」状態へ戻し、次の契機（背面化・離脱）で
            // 書き直させる。ここを捨てると、消費済みの印だけが残って
            // そのセッションの訪問は恒久的に失われる。
            //
            // 巻き戻すのは、自分が書こうとした訪問がまだ最新である場合だけ。待っている間に
            // さらに読み進めて別の訪問が積まれていたら、戻すと古い方を復活させてしまう。
            // 既に別ノートへ移っていた場合は owner が現役でないセッションを指すが、
            // 誰も読まないので害はない（そのための照合は置かない）。
            if (result is ReadingTraceSaveResult.Failure && owner.recordedVisit === visit) {
                owner.recordedVisit = previous
                owner.dirty = true
                // **メモは戻さなくてよい。** 預かりはセッションの外にあり、
                // 起動前に取り出してもいないので、失敗しても手つかずで残っている。
            }

        }
        visitSaves[save] = pendingKey(vaultKey, path)
        save.invokeOnCompletion { visitSaves.remove(save) }
        save.start()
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
        val key = pendingKey(vaultKey, vaultRelativePath)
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
        // 旧Vaultの内容を新Vaultへ書かない。現在のVault以外の退避は捨てる。
        val current = currentVaultKey()
        // discard は Main から同期に呼ばれる契約なので、ここだけはロックを取らない。
        // 取り違えを避けるため、参照ではなくキーで消す。
        pendingWrites.keys.removeAll(
            pendingWrites.filterValues { it.vaultKey != current }.keys.toSet()
        )
        // **預かりは捨てない。** 鍵に Vault が入っているので別の Vault へは混ざらない。捨てると、走っている
        // 書き込みが空の預かりを元に端末内の控えを書き換え、控えに在った別のメモを消す。
        session = null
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
        /** 退避の上限。失敗が続いても無制限に溜めない。 */
        const val MAX_PENDING_WRITES = 8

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
 * - [Full]  … 上限に達して置けない。**入力欄の文字は消さない** — 1件消せばそのまま置ける
 * - [Lost]  … どこにも残っていない。**画面は未保存として見せ、書き直せる状態を保つ**
 *
 * **[Full] を [Lost] へ畳まない。** 再試行で直るものと、
 * 1件消さなければ直らないものは、ユーザーの次の行動が違う。
 */
internal enum class MemoSaveOutcome { Saved, Held, Full, Lost }

/**
 * 余白メモの削除結果。
 *
 * **[Deleted] は「3箇所のどこにも残っていない」ことを意味する**（→ §7 の契約5）。
 * 1箇所でも残っていれば、次の書き込み契機で合流して復活してしまう。
 */
internal enum class MemoDeleteOutcome { Deleted, Failed }

/**
 * 1ノート分のメモの読み込み。[memos] は3箇所を合流した一覧（古い順）。
 * [previousVisit] は今の読書を始める前の最新の訪問（→ features/margin_pane.md §5.7）。
 */
internal data class MemoLoad(
    val memos: List<MarginMemo>,
    val fileRead: MemoFileRead,
    val previousVisit: PreviousVisit? = null
)
