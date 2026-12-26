package com.example.newproject.data

import com.example.newproject.model.ReadingTrace
import com.example.newproject.model.ReadingTraceLimits
import com.example.newproject.model.READING_TRACE_FOLDER_NAME
import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStream
import java.io.SyncFailedException
import java.nio.ByteBuffer

// ---------------------------------------------------------------------------
// ReadingTrace のサイドカー永続化。
//
// 置き場は Vault内の `_ReadingTraces/`（アンダースコア始まりの可視フォルダ）。
// `.` 始まりの隠しフォルダは、SAFプロバイダによって作成そのものが失敗する。
//
// 書き込みは "wt"（write-truncate）の直接上書きで、原子性はない。SAF では atomic-rename が成立しない。
// 書込中にプロセスが死ぬと部分破損が残るので、書く前の中身を端末内へ控え、途中で止まった書き込みは起きなかったことにする。
// 控えの無い破損は checksum 検証で孤立扱いになる。ノート(.md)には触れない。
// 端末間の同時編集は last-writer-wins（マージや世代解決はしない）。
// 理由の正本は features/reflect_reading_trace.md 判断6・判断8。
// ---------------------------------------------------------------------------

internal sealed interface ReadingTraceFolderStatus {
    data object Ready : ReadingTraceFolderStatus
    data class Unavailable(val reason: String) : ReadingTraceFolderStatus
}

internal sealed interface ReadingTraceSaveResult {
    data object Success : ReadingTraceSaveResult
    /**
     * 保存できなかった。Vault未選択・フォルダ作成不可・書込失敗を区別しないのは、
     * 呼び出し側の扱いが同じ（黙って諦める）ため。利用可否の事前判定は
     * [ReadingTracePersistence.folderStatus] が担う。
     *
     * [tooLarge] だけは分ける。**待っても直らない**ので、預かって書き直しを待つ扱いにできない。
     */
    data class Failure(val message: String, val tooLarge: Boolean = false) : ReadingTraceSaveResult
}

/**
 * 保存済み痕跡のキー一覧。
 *
 * **[Unavailable] を空集合で代用しない。** 「列挙できなかった」を「1件も無い」に
 * 畳むと、不在を根拠にする処理（孤児判定）が全痕跡を削除対象と誤読する。
 * 型で分けているのは、呼び出し側が畳めないようにするため。
 */
internal sealed interface ReadingTraceKeyListing {
    /** 置き場を最後まで列挙できた。[keys] が保存済み痕跡のすべて。 */
    data class Available(val keys: Set<String>) : ReadingTraceKeyListing

    /** 列挙できなかった。**痕跡が無いことを意味しない。** */
    data class Unavailable(val reason: String) : ReadingTraceKeyListing
}

/**
 * [vaultKey] は「どのVaultへの要求か」を表す不透明な識別子。
 *
 * 保存は非同期に起動されるため、書き込みが実際に走る時点では利用者が別のVaultへ
 * 切り替えているかもしれない。保存先を書込時点の現在Vaultから解決すると、旧Vaultの
 * ノートの痕跡が新Vaultへ書き込まれてしまう。要求を出した時点のVaultを要求自身に
 * 持たせ、書き込み直前に照合することでこれを防ぐ。
 *
 * Uri ではなく String にしているのは、この境界より上を Android 非依存に保つため。
 */
internal interface ReadingTracePersistence {
    fun folderStatus(): ReadingTraceFolderStatus
    fun load(vaultRelativePath: String, vaultKey: String): ReadingTraceReadResult
    fun save(trace: ReadingTrace, vaultKey: String): ReadingTraceSaveResult

    /**
     * 保存済み痕跡のキーをすべて列挙する。**索引キャッシュを使わず毎回読み直す。**
     *
     * キャッシュ経由にすると、外部同期で後から増えたファイルを見落とす。掃除は
     * 「1回だけ実行される重い操作」なので、鮮度をコストより優先してよい。
     */
    fun listKeys(vaultKey: String): ReadingTraceKeyListing

    /**
     * キーだけを手掛かりに読む。孤児はパスが分からない（キーはパスのハッシュで不可逆）ため、
     * [load] の相対パス指定では引けない。
     */
    fun loadByKey(key: String, vaultKey: String): ReadingTraceReadResult

    /**
     * 痕跡1件を削除する。**成功したかどうかを必ず返す** —
     * SAFプロバイダは削除に失敗し得るので、結果を捨てると「消したつもり」が残る。
     */
    fun deleteByKey(key: String, vaultKey: String): Boolean
}

/**
 * サイドカー1ファイルの読み書き。[key] は相対パスから導いた安全なファイル名の素。
 * Uri を扱わないので、この境界より上（[ReadingTraceStore]）は素のJVMテストで検証できる。
 */
internal interface ReadingTraceDocumentGateway {
    /** 置き場を確保する。Vault未選択・作成不可なら false。 */
    fun ensureFolder(): Boolean

    /** 該当ファイルが無ければ null。[vaultKey] が現在のVaultと違う場合も null。 */
    fun read(key: String, maximumBytes: Int, vaultKey: String): ByteArray?

    /**
     * [key] のファイルが無いと言い切れるか。**索引が在れば列挙し直さない**（無ければ作る）。
     * [read] の null は読み取り失敗でも返るので、書く直前にこれで分ける。[vaultKey] 不一致・列挙の失敗は false。
     */
    fun isAbsent(key: String, vaultKey: String): Boolean

    /**
     * 丸ごと書き換える。書けなければ投げる。**投げたときに前の中身が残っているとは限らない。**
     * [vaultKey] が現在のVaultと違うときも投げる。
     */
    fun write(key: String, bytes: ByteArray, vaultKey: String)

    /**
     * 置き場のキーを**新規に列挙**する（索引キャッシュを使わない）。
     *
     * **列挙に失敗したら null。空集合と区別する** — 置き場がまだ無い場合は
     * 「痕跡ゼロ」が正しい答えなので空集合を返す。[vaultKey] 不一致も null。
     */
    fun listKeys(vaultKey: String): Set<String>?

    /** 1件削除する。[vaultKey] 不一致・失敗なら false。 */
    fun delete(key: String, vaultKey: String): Boolean

    /**
     * [vaultKey] について、次の読み書きが索引を作り直す状態にする。
     * **捨てるだけで列挙はしない**（作り直すのは次に必要になった時）。
     *
     * **いつ捨てるかの判定はここに持たない。** 頻度の上限は呼び出し側（[ReadingTraceStore]）が
     * 持ち、この境界はAndroid依存のまま「言われたら捨てる」に徹する。
     *
     * @return **[vaultKey] を読み直す価値があるなら true。**「実際に索引を捨てたか」ではない —
     *   [read] は失敗すると自力で索引を捨てて null を返すので、「捨てた」を条件にすると
     *   **その直後の読み直しだけが行われず、作り直せば読めるはずの痕跡を取りこぼす**。
     *   逆に [vaultKey] が現在のVaultでなければ、作り直しても [read] の Vault照合で
     *   弾かれるので価値が無い（false）。現在のVaultの索引にも触らない。
     */
    fun prepareIndexRebuild(vaultKey: String): Boolean
}

internal class ReadingTraceStore(
    private val gateway: ReadingTraceDocumentGateway,
    /**
     * 途中で止まった書き込みを取り消すための、端末内の控え（[UnfinishedWrite]。→ features/reflect_reading_trace.md 判断8）。
     * **既定値を置かない** — 渡し忘れると守りが黙って外れる。
     */
    private val journal: DeviceFolder,
    /**
     * 経過時間の測定源。**壁時計を使わない** — 測りたいのは「前回の作り直しから何ミリ秒経ったか」
     * だけで、`currentTimeMillis` は時刻同期や手動変更で後退しうる。
     * `SystemClock.elapsedRealtime()` は `android.*` なのでこの層には置けない。
     */
    private val elapsedMillis: () -> Long = { System.nanoTime() / 1_000_000 },
    /** 索引の作り直しをこの間隔に1回までへ制限する。 */
    private val indexRefreshIntervalMillis: Long = DEFAULT_INDEX_REFRESH_INTERVAL_MILLIS
) : ReadingTracePersistence {

    /**
     * 最後に索引を作り直した時刻。**nullable にしてある** — `0L` 初期化にすると、
     * 測定源が 0 付近を返す間（テストの偽時計が典型）初回の作り直しが抑止される。
     */
    private var lastIndexRefreshAtMillis: Long? = null

    override fun folderStatus(): ReadingTraceFolderStatus = try {
        if (gateway.ensureFolder()) {
            ReadingTraceFolderStatus.Ready
        } else {
            ReadingTraceFolderStatus.Unavailable("痕跡の保存先を用意できませんでした。")
        }
    } catch (error: Exception) {
        ReadingTraceFolderStatus.Unavailable(error.message ?: "痕跡の保存先を用意できませんでした。")
    }

    override fun load(vaultRelativePath: String, vaultKey: String): ReadingTraceReadResult {
        val result = loadByKey(keyFor(vaultRelativePath), vaultKey)
        // ファイル名は相対パスのハッシュなので、中身のパスが食い違っていたら
        // ハッシュ衝突か手による改変。信用せず孤立扱いにする。
        // loadByKey 側はハッシュ一致までしか見られない（パスを知らない）ので、
        // 完全一致の確認はパスを持っているこちらで行う。
        return if (result is ReadingTraceReadResult.Valid &&
            result.trace.vaultRelativePath != vaultRelativePath
        ) {
            ReadingTraceReadResult.Corrupt("痕跡ファイルの対象ノートが一致しません。")
        } else {
            result
        }
    }

    /**
     * **始めから終わりまで [journal] の錠の内側で走る。** 索引の作り直しは
     * 「読む → 捨てる → もう一度読む」の3手で、[lastIndexRefreshAtMillis] はその途中で
     * 読み書きされる。再会時の照合（`revealTrace`）は `ReadingTraceController` の Mutex の
     * **外側**を走るので、訪問の書き出しと並行しうる。3手を1操作にし、素の `var` の
     * 可視性も同じロックで保証する。
     *
     * **錠を自分ではなく控えの置き場に取る。** 画面が作り直されると、前の画面の Store の書き込みと重なる。
     * 別々の錠だと、書き始める直前の控えを、こちらが「正しく読めたので用済み」と消す。
     *
     * Gateway 側の各メソッドは `@Synchronized` だが、ロックの取得は Store → Gateway の
     * 一方向しかない（Gateway から Store を呼ぶ経路が無い）ので、順序が逆転しない。
     */
    override fun loadByKey(key: String, vaultKey: String): ReadingTraceReadResult = synchronized(journal) {
        val first = readAndDecode(key, vaultKey)
        // 見つからなかった時だけ索引を疑う。壊れていた（Corrupt）場合はファイル自体は
        // 見えているので、索引が古いことの証拠にならない。
        if (first != ReadingTraceReadResult.None) return@synchronized first
        // 読み直す価値が無い（＝要求が旧Vault向け）なら、そこで終える。枠も消費しない。
        if (!refreshIndex(vaultKey)) return@synchronized first
        // 読み直しは1回だけ。回数を構造で固定して、ループになり得ないようにする。
        readAndDecode(key, vaultKey)
    }

    /**
     * 控えが在り、ファイルがその書き込みの跡なら、**書く前の中身を返す。** 書き終えたとは言えない保存なので、起きなかったことにする。
     * 跡でなければ控えは当てない — 別の端末から届く途中の新しい痕跡かもしれず、当てると次の保存が古い中身で上書きする。
     * 直した中身はここでは書き戻さない。次の [save] が直す。
     */
    private fun readAndDecode(key: String, vaultKey: String): ReadingTraceReadResult = try {
        val name = journalName(key, vaultKey)
        val bytes = gateway.read(key, ReadingTraceLimits.MAX_FILE_BYTES, vaultKey)
        val unfinished = bytes?.let { UnfinishedWrite.decode(journal.read(name)) }
        when {
            bytes == null -> ReadingTraceReadResult.None
            unfinished?.isTraceOf(bytes) != true ->
                decodeFor(key, bytes).also { if (it is ReadingTraceReadResult.Valid) journal.discard(name) }
            unfinished.before == null -> ReadingTraceReadResult.NeverWritten
            else -> decodeFor(key, unfinished.before)
        }
    } catch (error: Exception) {
        ReadingTraceReadResult.Corrupt(error.message ?: error::class.java.simpleName)
    }

    /**
     * 中身のパスからキーを作り直して照合する。プロバイダの改名やファイルの
     * 取り違えで、キーと中身が対応しないファイルを掴んでいないことを確かめる。
     */
    private fun decodeFor(key: String, bytes: ByteArray): ReadingTraceReadResult {
        val result = ReadingTraceJson.decode(bytes)
        return if (result is ReadingTraceReadResult.Valid && keyFor(result.trace.vaultRelativePath) != key) {
            ReadingTraceReadResult.Corrupt("痕跡ファイルの対象ノートが一致しません。")
        } else {
            result
        }
    }

    /**
     * 索引を捨てて作り直させる。**[indexRefreshIntervalMillis] に1回まで。**
     *
     * 上限が要るのは、まだ一度も読んでいないノートを開くたびに不在になるため。
     * 制限しないと開くたびフォルダ全走査になり、索引キャッシュを置いた意味が消える。
     *
     * 枠を進めるのは**索引を捨てた後**。**この順序が効いている** — 先に枠を進めると
     * 「枠は消費済みなのに索引はまだ古い」という状態が一瞬でき、その隙に入った要求が
     * 作り直せないまま不在と判断して新規作成へ進む。捨ててから進める限り、枠の消費を
     * 観測できる時点では索引は必ず捨てられている。
     *
     * **旧Vault向けの要求は枠を消費しない。** 消費させると、切替直後に遅れて届いた要求1つで
     * 現在のVaultの正当な作り直しが60秒止まる。判定は Gateway 側が持つ
     * （現在のVaultを知っているのはあちらだけ）。
     */
    private fun refreshIndex(vaultKey: String): Boolean {
        val now = elapsedMillis()
        val last = lastIndexRefreshAtMillis
        if (last != null && now - last < indexRefreshIntervalMillis) return false
        if (!gateway.prepareIndexRebuild(vaultKey)) return false
        lastIndexRefreshAtMillis = now
        return true
    }

    /** 消した痕跡の控えも消す。**残すと、消した言葉が端末内に残り続ける。** */
    override fun deleteByKey(key: String, vaultKey: String): Boolean = synchronized(journal) {
        try {
            gateway.delete(key, vaultKey).also { deleted -> if (deleted) journal.discard(journalName(key, vaultKey)) }
        } catch (error: Exception) {
            false
        }
    }

    override fun listKeys(vaultKey: String): ReadingTraceKeyListing = try {
        gateway.listKeys(vaultKey)
            ?.let { ReadingTraceKeyListing.Available(it) }
            ?: ReadingTraceKeyListing.Unavailable("痕跡の置き場を列挙できませんでした。")
    } catch (error: Exception) {
        ReadingTraceKeyListing.Unavailable(error.message ?: error::class.java.simpleName)
    }

    /**
     * **書く前にencode後のサイズを測る。**
     *
     * 各欄の上限を満たしていても、JSONのエスケープ（`"` と `\` が2バイト、制御文字が6バイト）で
     * [ReadingTraceLimits.MAX_FILE_BYTES] を超えられる。超えたまま書くと
     * **保存は成功し、次に開いたとき読込上限で弾かれて痕跡が消える**
     * （→ features/reflect_margin_memo.md 判断11）。
     *
     * 上限超過は書かずに失敗を返す。`"wt"` の truncate へ入る前に止めるので
     * **既存のファイルは無傷のまま残り**、呼び出し側は待っても直らない失敗だと分かる。
     *
     * **書く前の中身を控えてから書き、控えを消せて初めて成功とする。** `"wt"` は開いた時点で前の中身を消すので、
     * 控えの無い書き込みが途中で止まると、前のメモまで失う。控えられない・今の中身を読めないなら、書かない。
     * 控えが残っている間は [readAndDecode] が書く前の中身を返すので、**失敗と返した保存が後から成立することは無い。**
     * [loadByKey] と同じ錠を取るのは、書いている途中のファイルと消す直前の控えを、続けて読ませないため。
     */
    override fun save(trace: ReadingTrace, vaultKey: String): ReadingTraceSaveResult = synchronized(journal) {
        try {
            val bytes = ReadingTraceJson.encode(trace)
            if (bytes.size > ReadingTraceLimits.MAX_FILE_BYTES) {
                return@synchronized ReadingTraceSaveResult.Failure(
                    "痕跡が上限（${ReadingTraceLimits.MAX_FILE_BYTES}バイト）を超えます。",
                    tooLarge = true
                )
            }
            val key = keyFor(trace.vaultRelativePath)
            val name = journalName(key, vaultKey)
            val found = gateway.read(key, ReadingTraceLimits.MAX_FILE_BYTES, vaultKey)
            if (found == null && !gateway.isAbsent(key, vaultKey)) {
                return@synchronized ReadingTraceSaveResult.Failure("今の痕跡を読めないため、書き換えを見送りました。")
            }
            val unfinished = found?.let { UnfinishedWrite.decode(journal.read(name)) }?.takeIf { it.isTraceOf(found) }
            val before = if (unfinished != null) unfinished.before else found
            journal.write(name, UnfinishedWrite(before, found, bytes).encode())
            try {
                gateway.write(key, bytes, vaultKey)
            } catch (error: Exception) {
                // 書き終えてから失敗を返すプロバイダがある。
                if (gateway.read(key, ReadingTraceLimits.MAX_FILE_BYTES, vaultKey)?.contentEquals(bytes) != true) throw error
            }
            if (journal.delete(name)) {
                ReadingTraceSaveResult.Success
            } else {
                ReadingTraceSaveResult.Failure("端末内の控えを片付けられませんでした。")
            }
        } catch (error: Exception) {
            ReadingTraceSaveResult.Failure(error.message ?: error::class.java.simpleName)
        }
    }

    companion object {
        /**
         * 索引を作り直す間隔の下限。ノート一覧の走査キャッシュ
         * （`NoteViewModel.collectAllNotesCached`）のTTLと値を揃えてある。
         *
         * 外部同期の反映自体が分単位なので、最大この長さの陳腐化は実害にならない。
         * 短くすると未読ノートを続けて開いた時の全走査が増え、索引キャッシュの意味が薄れる。
         */
        const val DEFAULT_INDEX_REFRESH_INTERVAL_MILLIS = 60_000L

        /**
         * 相対パスをそのままファイル名にはできない（`/` を含み、長さ・使用可能文字も
         * プロバイダ依存）ため、SHA-256 の16進表記を使う。
         */
        internal fun keyFor(vaultRelativePath: String): String =
            sha256Hex(vaultRelativePath.toByteArray(Charsets.UTF_8))

        /** `noBackupFilesDir` の下の、控えの置き場。 */
        const val JOURNAL_DIRECTORY_NAME = "trace_journal"

        /** 同じ相対パスのノートは別の Vault にもありうるので、控えの名前には Vault も入れる。 */
        private fun journalName(key: String, vaultKey: String): String =
            sha256Hex("$vaultKey\n$key".toByteArray(Charsets.UTF_8)) + ".json"
    }
}

/**
 * まだ終わったと言えない書き込み1件。**これが在る間、その書き込みは起きていない。**
 *
 * [before] は起きなかったことにするときの中身で、null は「まだ何も書いていない」。
 * [found] は書き始める直前にファイルに在った中身。ふだんは [before] と同じで、前の書き込みも途中で止まっていたときだけ違う。
 */
private class UnfinishedWrite(val before: ByteArray?, private val found: ByteArray?, private val written: ByteArray) {

    /** [bytes] は、この書き込みが触る前か、どこかまで書いた跡か（空と、書き終えた形を含む）。 */
    fun isTraceOf(bytes: ByteArray): Boolean =
        found?.contentEquals(bytes) == true ||
            written.size >= bytes.size && bytes.indices.all { written[it] == bytes[it] }

    fun encode(): ByteArray {
        val parts = listOf(before, found, written)
        val buffer = ByteBuffer.allocate(parts.sumOf { Int.SIZE_BYTES + (it?.size ?: 0) })
        parts.forEach { part ->
            buffer.putInt(part?.size ?: NO_FILE)
            part?.let(buffer::put)
        }
        return buffer.array()
    }

    companion object {
        private const val NO_FILE = -1

        /** 控えの形をしていなければ null。 */
        fun decode(bytes: ByteArray?): UnfinishedWrite? {
            val buffer = ByteBuffer.wrap(bytes ?: return null)
            val parts = List(3) {
                if (buffer.remaining() < Int.SIZE_BYTES) return null
                val size = buffer.getInt()
                if (size !in NO_FILE..buffer.remaining()) return null
                if (size == NO_FILE) null else ByteArray(size).also(buffer::get)
            }
            return UnfinishedWrite(parts[0], parts[1], parts[2] ?: return null)
        }
    }
}

/**
 * SAF実装。Android依存のためJVMユニットテストの対象外（テストは
 * [ReadingTraceDocumentGateway] のFakeで [ReadingTraceStore] 側を検証する）。
 *
 * 置き場の子一覧は**必要になった時に1回だけ**読み、key→Uri のインデックスに保持する。
 * 毎回 [querySafChildren] するとノートを開く／離れるたびにフォルダ全走査になり、
 * 痕跡ファイルが増えるほど重くなる（特にGoogle Drive等の遠いプロバイダ）。
 * 作成したファイルは即インデックスへ足すので、自分の書き込みは取りこぼさない。
 *
 * 外部同期で後から増えたファイルは自力では気づけないので、
 * [prepareIndexRebuild] で捨てて作り直す。**その契機を決めるのは [ReadingTraceStore] 側**。
 *
 * 読み書きは [Synchronized] で直列化する。訪問の追記は Controller 側の Mutex で
 * 直列化されているが、再会時の照合（load）はその外側で走るため、
 * インデックスへの同時アクセスが起きうる。
 */
internal class SafReadingTraceDocumentGateway(
    private val contentResolver: ContentResolver,
    private val vaultUri: () -> Uri?
) : ReadingTraceDocumentGateway {

    private class FolderIndex(
        val vault: Uri,
        val folder: Uri,
        /**
         * key → **同じキーを名乗る実体すべて**。プロバイダの改名や外部同期で
         * `hash.json` と `hash (1).json` が並びうるため、1件に潰さず全部持つ。
         * 潰すと掃除で片方しか消えず、次の洗い出しで復活する。
         */
        val files: MutableMap<String, MutableList<Uri>>,
        /**
         * 置き場の子一覧を最後まで読めたか。false なら [files] に載っていないキーが
         * **存在しないことを意味しない**ので、新規作成してはいけない（重複ファイルを作る）。
         */
        val isComplete: Boolean
    )

    private var index: FolderIndex? = null

    @Synchronized
    override fun ensureFolder(): Boolean = folderIndex() != null

    /**
     * 索引を捨てる。次の読み書きが [folderIndexOf] で作り直す。
     * `read` / `write` の失敗時に `index = null` している自己修復と同じ操作を、
     * 契機だけ呼び出し側へ開いたもの。
     *
     * **判定は「現在のVaultか」だけで行う。** キャッシュ中の索引が属するVaultで判定すると、
     * ①[read] が自己修復で先に捨てた直後（索引は既に null）と
     * ②旧Vaultの索引を抱えたまま切り替わった直後（索引は旧Vaultのもの）で答えを誤る。
     * 現在のVaultなら索引の有無にかかわらず作り直す価値があり、そうでなければ無い。
     *
     * ここで `vaultUri()` を読み直すことは書き込みの取り違えに繋がらない
     * （この後に走るのは [read] だけで、そちらも自分で Vault を照合する）。
     */
    @Synchronized
    override fun prepareIndexRebuild(vaultKey: String): Boolean {
        if (vaultUri()?.toString() != vaultKey) return false
        index = null
        return true
    }

    @Synchronized
    override fun read(key: String, maximumBytes: Int, vaultKey: String): ByteArray? {
        // 読むのは先頭1件でよい（内容は同じキーの痕跡で、last-writer-wins）。
        val file = folderIndex(vaultKey)?.files?.get(key)?.firstOrNull() ?: return null
        return try {
            contentResolver.openInputStream(file)?.use { readBoundedBytes(it, maximumBytes) }
        } catch (error: Exception) {
            // 外部で削除・移動されるとキャッシュ済みUriが無効になるので、索引を捨てて作り直させる。
            // 例外を投げ返さず「痕跡なし」として扱う（呼び出し側の分岐を増やさない）。
            // 読めなかった場合、次の訪問で1件だけの痕跡として書き直されるため履歴は失われる。
            // 開けないファイルに追記する術はなく、痕跡は失っても .md は無傷という
            // 設計原則の範囲内なので、自己修復する側に振っている。
            index = null
            null
        }
    }

    @Synchronized
    override fun write(key: String, bytes: ByteArray, vaultKey: String) {
        // 要求を出した時点のVaultと現在のVaultが違えば、書かずに捨てる。判定と保存先の解決を
        // [folderIndex] の中へ寄せているのは、そこが vaultUri() を読む唯一の場所であることを
        // 保証するため（→ [folderIndex] のコメント）。
        val current = folderIndex(vaultKey)
            ?: throw IOException("痕跡の保存先を用意できませんでした（Vault切替またはフォルダ作成失敗）。")
        // 索引が不完全なら、キーが載っていなくても「まだ無い」とは言えない。
        // ここで作ると同じキーのファイルが2つでき、次回どちらを採るかが列挙順依存になる。
        // 書けなかった訪問は消費済みの印が巻き戻されて次の契機で書き直される
        // （→ features/reflect_reading_trace.md 判断10）。
        val target = current.files[key]?.firstOrNull()
            ?: if (current.isComplete) {
                createFile(current, key)
            } else {
                throw IOException("痕跡フォルダの一覧を読めなかったため、新規作成を見送りました。")
            }
        try {
            contentResolver.openOutputStream(target, "wt")?.use { output ->
                output.write(bytes)
                output.flush()
                syncToDevice(output)
            } ?: throw IOException("痕跡ファイルへ書き込めませんでした。")
        } catch (error: Exception) {
            // キャッシュ済みUriが無効だった可能性があるので捨てて作り直させる。
            index = null
            throw error
        }
    }

    /**
     * 端末へ落とし終える。**この後で呼び出し側が控えを消す**ので、落とす前に電源が切れると両方を失う。
     * 遠いプロバイダのパイプは落とせないが、書き込みそのものは渡し終えているので失敗にしない。
     */
    private fun syncToDevice(output: OutputStream) {
        try {
            (output as? FileOutputStream)?.fd?.sync()
        } catch (_: SyncFailedException) {
            // パイプ。
        }
    }

    @Synchronized
    override fun isAbsent(key: String, vaultKey: String): Boolean =
        folderIndex(vaultKey)?.let { it.isComplete && it.files[key].isNullOrEmpty() } ?: false

    private fun createFile(current: FolderIndex, key: String): Uri {
        val created = DocumentsContract.createDocument(
            contentResolver,
            current.folder,
            MIME_TYPE_JSON,
            "$key.json"
        ) ?: throw IOException("痕跡ファイルを作成できませんでした。")
        current.files.getOrPut(key) { mutableListOf() } += created
        return created
    }

    /**
     * [vaultKey] が指すVaultの置き場。現在のVaultが違えば null。
     *
     * **`vaultUri()` を読むのは1回だけ**で、その1つの値を照合にも保存先の解決にも使う。
     * 読み直してはいけない: `vaultUri` はこのクラスのロックの外（ViewModel／メインスレッド）で
     * 更新されるため、「一致を確認してから改めて読む」と、その隙にVaultが切り替わった場合に
     * **切替後のVaultへ旧ノートの痕跡を書いてしまう**（`@Synchronized` は自身の状態しか守らない）。
     * 1回だけ読めば、書き込み先は必ず「読んだ瞬間に選択されていたVault」＝[vaultKey] のVaultになる。
     *
     * 読んだ直後に切り替わった場合は旧Vaultへ書き切ることになるが、それは正しい
     * （その訪問は旧Vaultのノートで起きたもので、永続化した権限も生きている）。
     */
    private fun folderIndex(vaultKey: String): FolderIndex? {
        val vault = vaultUri() ?: return null
        if (vault.toString() != vaultKey) return null
        return folderIndexOf(vault)
    }

    /** 現在のVaultの置き場。利用可否の確認（[ensureFolder]）専用。 */
    private fun folderIndex(): FolderIndex? {
        val vault = vaultUri() ?: return null
        return folderIndexOf(vault)
    }

    private fun folderIndexOf(vault: Uri): FolderIndex? {
        index?.let { if (it.vault == vault) return it }
        // 「探して、無ければ作る」を1回の探索で行う。**ルートを読めなかった場合は作らない** —
        // 読めなかったことを不在とみなすと、ルート列挙に失敗しただけで2つ目の _ReadingTraces を作る。
        val folder = when (val lookup =
            findRootChildFolder(contentResolver, vault, READING_TRACE_FOLDER_NAME)) {
            is RootFolderLookup.Found -> lookup.uri
            RootFolderLookup.Unreadable -> return null
            RootFolderLookup.Absent ->
                createRootChildFolder(contentResolver, vault, READING_TRACE_FOLDER_NAME)
                    ?: return null
        }
        val children = querySafChildren(contentResolver, vault, DocumentsContract.getDocumentId(folder))
        val resolved = FolderIndex(vault, folder, indexFiles(vault, children), isComplete = children.isComplete)
        // 不完全な索引はキャッシュしない。載せると、一度読み損ねただけで
        // Vault切替まで新規作成が止まり続ける。次の呼び出しで読み直させる。
        if (children.isComplete) index = resolved
        return resolved
    }

    /**
     * 子一覧を key→Uri の索引へ詰め替える。
     *
     * ファイル名は "<64桁hex>.json"。完全一致で引かないのは、SAF の createDocument が
     * displayName をプロバイダに改名されうるため（重複時の "foo (1).json"、
     * MIMEに合わせた "foo.json.json" 等）。先頭のキーだけは残るので、そこを索引キーにする。
     * この置き場には自分が作ったファイルしか入らないため取り違えない。
     */
    private fun indexFiles(vault: Uri, children: SafChildren): MutableMap<String, MutableList<Uri>> {
        val files = mutableMapOf<String, MutableList<Uri>>()
        children.items.forEach { child ->
            val key = readingTraceKeyOf(child.name, child.isDirectory) ?: return@forEach
            files.getOrPut(key) { mutableListOf() } +=
                DocumentsContract.buildDocumentUriUsingTree(vault, child.documentId)
        }
        return files
    }

    /**
     * 同じキーを名乗る実体を**すべて**消す。1件でも残すと、掃除したのに次の洗い出しで
     * 復活して見える（プロバイダの改名や外部同期で重複しうる）。
     * **1つでも消せなければ false**（残っている以上「消えた」とは言えない）。
     * 置き場の一覧が途中なら、1つも消さずに false — 見えていない実体が残っていても、消し切ったかを言えない。
     */
    @Synchronized
    override fun delete(key: String, vaultKey: String): Boolean {
        val current = folderIndex(vaultKey)?.takeIf { it.isComplete } ?: return false
        val targets = current.files[key] ?: return false
        if (targets.isEmpty()) return false
        val survivors = mutableListOf<Uri>()
        targets.forEach { target ->
            val removed = try {
                DocumentsContract.deleteDocument(contentResolver, target)
            } catch (error: Exception) {
                // プロバイダ側の異常。索引が指すUriが無効になっている可能性があるので捨てる。
                index = null
                false
            }
            if (!removed) survivors += target
        }
        // 消えたものだけ索引から外す。失敗した分を残すのは、一覧から消えると再試行できないため。
        if (survivors.isEmpty()) current.files.remove(key) else current.files[key] = survivors
        return survivors.isEmpty()
    }

    /**
     * 置き場を**その場で読み直して**キーを返す。索引キャッシュは経由しない。
     *
     * 置き場がまだ無ければ「痕跡ゼロ」が正しい答えなので空集合を返す。
     * **ここでフォルダを作らない** — 列挙が副作用で書き込みを起こすのは筋が悪く、
     * 掃除の下見のたびに空フォルダができる。
     */
    @Synchronized
    override fun listKeys(vaultKey: String): Set<String>? {
        val vault = vaultUri() ?: return null
        if (vault.toString() != vaultKey) return null
        val folder = when (val lookup =
            findRootChildFolder(contentResolver, vault, READING_TRACE_FOLDER_NAME)) {
            is RootFolderLookup.Found -> lookup.uri
            RootFolderLookup.Absent -> return emptySet()
            RootFolderLookup.Unreadable -> return null
        }
        val children = querySafChildren(contentResolver, vault, DocumentsContract.getDocumentId(folder))
        if (!children.isComplete) return null
        val files = indexFiles(vault, children)
        // 新鮮で完全な一覧が取れたので、索引キャッシュもここで更新しておく。
        // 掃除の下見をした瞬間だけ、外部同期による索引の陳腐化が解消する（副作用として害はない）。
        index = FolderIndex(vault, folder, files, isComplete = true)
        return files.keys.toSet()
    }

    private companion object {
        const val MIME_TYPE_JSON = "application/json"
    }
}

/**
 * 痕跡の置き場の子1件を、索引のキーへ読む。**キーにならなければ null。**
 *
 * **フォルダと、先頭64文字に満たない名前は載せない。** 置き場には痕跡のほかに結晶のフォルダ
 * （`crystals/`）と、既定名のまま保存された退避ファイルが置かれうる。載せると孤児掃除の削除候補や
 * 退避の件数に紛れ込む（→ features/reflect_crystal.md 判断7・`readingTraceBackupFileName`）。
 * 完全一致で引かないのは、プロバイダが `hash (1).json` のように改名しうるため。
 */
internal fun readingTraceKeyOf(name: String, isDirectory: Boolean): String? {
    if (isDirectory) return null
    val key = name.take(READING_TRACE_KEY_LENGTH)
    return key.takeIf { it.length == READING_TRACE_KEY_LENGTH }
}

/** SHA-256 の16進表記の長さ。ファイル名の先頭がこの長さのキーになる。 */
private const val READING_TRACE_KEY_LENGTH = 64
