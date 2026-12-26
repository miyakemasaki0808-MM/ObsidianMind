package com.example.newproject.data

import com.example.newproject.model.BesideNote
import com.example.newproject.model.MarginMemo
import com.example.newproject.model.MemoPassage
import com.example.newproject.model.QuoteContext
import com.example.newproject.model.READING_TRACE_SCHEMA_VERSION
import com.example.newproject.model.ReadingTrace
import com.example.newproject.model.ReadingVisit
import com.example.newproject.model.ReunionKind
import com.example.newproject.model.validateReadingTrace
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import org.json.JSONArray
import org.json.JSONObject

// ---------------------------------------------------------------------------
// ReadingTrace のサイドカー形式（JSON）。
//
// JSONを選ぶのは、閲覧履歴（NoteHistoryStore）で既にAndroid標準の org.json を
// 使っており追加ライブラリが要らないうえ、「データはポータブルで読めるべき」という
// Obsidianの思想に合う（ユーザー自身がテキストエディタで確認・修復できる）ため。
// ---------------------------------------------------------------------------

internal sealed interface ReadingTraceReadResult {
    data object None : ReadingTraceReadResult

    /**
     * ファイルは在るが、**このアプリが初めて書こうとして途中で止まった跡**で、何も書けていない（→ features/reflect_reading_trace.md 判断8）。
     * [None] と違って不在を確かめ直す必要が無く、新規として書いてよい。
     */
    data object NeverWritten : ReadingTraceReadResult
    data class Valid(val trace: ReadingTrace) : ReadingTraceReadResult
    /** 破損。カードを出さず孤立扱いにする。ユーザーのノートには一切触れない。 */
    data class Corrupt(val reason: String) : ReadingTraceReadResult
}

internal object ReadingTraceJson {

    fun encode(trace: ReadingTrace): ByteArray {
        // 読み込みは旧版も受け付けるが、書き戻しは常に現行版。decode が移行済みの
        // トレースを返すので、ここへ旧版が来るのは実装ミス。
        require(trace.schemaVersion == READING_TRACE_SCHEMA_VERSION) {
            "書き込めるのは現行フォーマット（version=$READING_TRACE_SCHEMA_VERSION）だけです。"
        }
        validateReadingTrace(trace)
        val visits = JSONArray()
        trace.visits.forEach { visit ->
            visits.put(
                JSONObject()
                    .put(KEY_VISIT_AT, visit.atEpochMillis)
                    .put(KEY_VISIT_SECTION, visit.deepestSectionTitle ?: JSONObject.NULL)
                    .put(KEY_VISIT_PROGRESS, visit.progressPercent)
                    .put(KEY_VISIT_BESIDE, visit.beside?.toJson() ?: JSONObject.NULL)
            )
        }
        val memos = JSONArray()
        trace.memos.forEach { memos.put(memoToJson(it)) }
        val root = JSONObject()
            .put(KEY_SCHEMA_VERSION, trace.schemaVersion)
            .put(KEY_RELATIVE_PATH, trace.vaultRelativePath)
            .put(KEY_NOTE_TITLE, trace.noteTitle)
            .put(KEY_DOCUMENT_ID, trace.documentId ?: JSONObject.NULL)
            .put(KEY_VISITS, visits)
            .put(KEY_AI_SUMMARY, trace.aiSummary ?: JSONObject.NULL)
            .put(KEY_AI_SUMMARY_VISIT_COUNT, trace.aiSummaryVisitCount ?: JSONObject.NULL)
            .put(KEY_AI_SUMMARY_KIND, trace.aiSummaryKind?.name ?: JSONObject.NULL)
            .put(KEY_MARKED_AT, trace.markedAtEpochMillis ?: JSONObject.NULL)
            .put(KEY_MARKED_SUMMARY, trace.markedSummary ?: JSONObject.NULL)
            .put(KEY_MARKED_KIND, trace.markedKind?.name ?: JSONObject.NULL)
            .put(KEY_TOTAL_VISIT_COUNT, trace.totalVisitCount)
            .put(KEY_MEMOS, memos)
            // **ひとことの3欄は書かない。** v7 で読み捨てた欄なので、
            // 書き戻すと消したはずのものが復活する。
            .put(KEY_CHECKSUM, checksumOf(trace, legacy = null))
        // 人が読める体裁で書く（ユーザーが中身を確認・修復できることを優先）。
        return root.toString(2).toByteArray(Charsets.UTF_8)
    }

    fun decode(bytes: ByteArray): ReadingTraceReadResult {
        if (bytes.isEmpty()) return ReadingTraceReadResult.Corrupt("痕跡ファイルが空です。")
        return try {
            val root = JSONObject(decodeUtf8Strict(bytes))
            val version = root.getInt(KEY_SCHEMA_VERSION)
            val visitsJson = root.getJSONArray(KEY_VISITS)
            val visits = (0 until visitsJson.length()).map { index ->
                val visit = visitsJson.getJSONObject(index)
                ReadingVisit(
                    atEpochMillis = visit.getLong(KEY_VISIT_AT),
                    deepestSectionTitle = visit.stringOrNull(KEY_VISIT_SECTION),
                    progressPercent = visit.getInt(KEY_VISIT_PROGRESS),
                    // v9 で追加。旧版の checksum はこの値を含まないので、書かれていても読まない。
                    beside = if (version >= 9) visit.besideOrNull() else null
                )
            }
            // **ひとことの3欄は v7 で読み捨てるが、checksum のためだけに読む。**
            // v3〜v6 の正規形はこれらを含むので、読まずに照合すると
            // **正しい旧ファイルが全部破損扱いになり、訪問履歴まで失う**
            // （→ features/reflect_margin_memo.md 判断6）。モデルへは載せない。
            val legacy = if (version in 3..6) {
                root.stringOrNull(KEY_REMARK)?.let { remark ->
                    LegacyReflection(
                        remark = remark,
                        // v3 は平坦な remark 1本で日時を持たない。正規形も書いていない。
                        remarkedAtEpochMillis =
                            if (version >= 4) root.optLong(KEY_REMARKED_AT, 0L) else 0L,
                        reply = if (version >= 4) root.stringOrNull(KEY_REPLY) else null,
                        repliedAtEpochMillis =
                            if (version >= 4) root.longOrNull(KEY_REPLIED_AT) else null,
                        mirrored = if (version >= 5) root.stringOrNull(KEY_MIRRORED) else null
                    )
                }
            } else {
                null
            }
            val memosJson = if (version >= 7) root.getJSONArray(KEY_MEMOS) else JSONArray()
            val trace = ReadingTrace(
                vaultRelativePath = root.getString(KEY_RELATIVE_PATH),
                noteTitle = root.getString(KEY_NOTE_TITLE),
                documentId = root.stringOrNull(KEY_DOCUMENT_ID),
                visits = visits,
                aiSummary = root.stringOrNull(KEY_AI_SUMMARY),
                aiSummaryVisitCount = root.intOrNull(KEY_AI_SUMMARY_VISIT_COUNT),
                // v1 には累計という概念が無いので、保持件数を初期値にする（30件で
                // 頭打ちだった分は取り戻せないが、そこから先は正しく積み上がる）。
                // v1 のファイルにこの項目が書かれていても読まない。v1 の checksum は
                // この値を含まないため、読むと改変し放題の入口になる。
                totalVisitCount = if (version >= 2) root.getInt(KEY_TOTAL_VISIT_COUNT) else visits.size,
                // v7 で追加。旧版の checksum はこの値を含まないので、
                // 書かれていても読まない（totalVisitCount と同じ理由）。
                memos = (0 until memosJson.length()).map { index ->
                    // 引用は v8 で追加。旧版の checksum はこの値を含まないので、書かれていても**読まない** —
                    // 読んでから捨てると、形が違うだけで痕跡ごと破損になる。
                    memoFromJson(memosJson.getJSONObject(index), withPassage = version >= 8)
                },
                // v5 までの `aiSummary` はすべて俯瞰要約なので、種別を補って読む。
                // **補わないと種別と訪問数の対の検証で既存ファイルが全部破損扱いになる。**
                aiSummaryKind = if (version >= 6) {
                    root.stringOrNull(KEY_AI_SUMMARY_KIND)?.toReunionKind()
                } else if (root.intOrNull(KEY_AI_SUMMARY_VISIT_COUNT) != null) {
                    ReunionKind.Overview
                } else {
                    null
                },
                // v6 で追加。旧版の checksum はこの値を含まないので、
                // 書かれていても読まない（totalVisitCount と同じ理由）。
                markedAtEpochMillis = if (version >= 6) root.longOrNull(KEY_MARKED_AT) else null,
                markedSummary = if (version >= 6) root.stringOrNull(KEY_MARKED_SUMMARY) else null,
                markedKind = if (version >= 6) root.stringOrNull(KEY_MARKED_KIND)?.toReunionKind() else null,
                schemaVersion = version
            )
            validateReadingTrace(trace)
            // checksum は**書かれた版の正規形**で照合する。現行版の正規形で計算すると、
            // 既存の v1 ファイルが軒並み不一致＝破損扱いになる。
            require(root.getString(KEY_CHECKSUM) == checksumOf(trace, legacy)) {
                "痕跡ファイルの整合性を確認できません。"
            }
            // ここから先はメモリ上では常に現行版。encode が旧版を書き戻すことはない。
            ReadingTraceReadResult.Valid(trace.copy(schemaVersion = READING_TRACE_SCHEMA_VERSION))
        } catch (error: Exception) {
            ReadingTraceReadResult.Corrupt(error.message ?: error::class.java.simpleName)
        }
    }

    /** メモ1件の形。**端末内の控え（[HeldMemoStore]・[MarginMemoDraftFiles]）も同じ形を使う。** */
    internal fun memoToJson(memo: MarginMemo): JSONObject = JSONObject()
        .put(KEY_MEMO_TEXT, memo.text)
        .put(KEY_MEMO_WRITTEN_AT, memo.writtenAtEpochMillis)
        .put(KEY_MEMO_SECTION, memo.sectionTitle ?: JSONObject.NULL)
        .put(KEY_MEMO_PASSAGE, memo.passage?.let(::passageToJson) ?: JSONObject.NULL)

    internal fun memoFromJson(memo: JSONObject, withPassage: Boolean = true): MarginMemo = MarginMemo(
        text = memo.getString(KEY_MEMO_TEXT),
        writtenAtEpochMillis = memo.getLong(KEY_MEMO_WRITTEN_AT),
        sectionTitle = memo.stringOrNull(KEY_MEMO_SECTION),
        passage = if (!withPassage || memo.isNull(KEY_MEMO_PASSAGE)) null else passageFromJson(memo.getJSONObject(KEY_MEMO_PASSAGE))
    )

    /**
     * v7 で読み捨てたひとことの3欄。**モデルではなくデコーダの中だけで持つ。**
     *
     * checksum を**書かれた版の正規形**で照合するために要る。移行の知識が
     * 置かれるべき場所はここしかない（モデルへ戻すと欄を消した意味が無くなる）。
     */
    private class LegacyReflection(
        val remark: String,
        val remarkedAtEpochMillis: Long,
        val reply: String?,
        val repliedAtEpochMillis: Long?,
        val mirrored: String?
    )

    private fun checksumOf(trace: ReadingTrace, legacy: LegacyReflection?): String =
        sha256Hex(canonicalPayload(trace, legacy))

    /**
     * checksum 計算用の正規形。
     *
     * org.json はキー順を保証しないため、JSON文字列そのものは checksum の入力に使えない
     * （同じ内容から別のハッシュが出る）。キー順を固定し、各文字列にUTF-8バイト長を
     * 前置して連結する。長さ前置なので、区切り文字をノートタイトルやセクション名に
     * 混ぜて別の内容へ偽装することができない。
     *
     * documentId は含めない。端末内の引き当てキャッシュにすぎず、別端末で再バインド
     * するたびに書き換わる値を整合性の対象にすると、キャッシュ更新のたびに
     * ユーザー内容の checksum を触ることになる。
     *
     * **版ごとに形が違う。** v1 のファイルは v1 の正規形で checksum が計算されている
     * ため、現行版の形で照合すると既存の痕跡が全部「破損」になる。追加した項目は
     * 末尾に足すだけにして、旧版の並びはそのまま残す。
     *
     * **窓は欄ごとに違う。ここを一律にすると訪問履歴まで失う。** ひとことの3欄は
     * 同時に入ったのではなく、`remark` が v3、日時と返事が v4、映し返しが v5 と
     * **1つずつ足されている**。null も存在フラグを1バイト書くので、
     * 「その版にまだ無かった欄」を足すだけでハッシュが変わり、正しい旧ファイルが
     * 破損扱いになる（→ features/reflect_margin_memo.md 判断6）。
     * v7 では3欄とも書かないので、上端も閉じた窓で囲む。
     */
    private fun canonicalPayload(trace: ReadingTrace, legacy: LegacyReflection?): ByteArray {
        val buffer = ByteArrayOutputStream()
        DataOutputStream(buffer).use { out ->
            out.writeInt(trace.schemaVersion)
            out.writeSized(trace.vaultRelativePath)
            out.writeSized(trace.noteTitle)
            out.writeInt(trace.visits.size)
            trace.visits.forEach { visit ->
                out.writeLong(visit.atEpochMillis)
                out.writeInt(visit.progressPercent)
                out.writeSizedNullable(visit.deepestSectionTitle)
            }
            out.writeSizedNullable(trace.aiSummary)
            out.writeInt(trace.aiSummaryVisitCount ?: ABSENT_VISIT_COUNT)
            // v2 で追加。v1 には無いので書かない。
            if (trace.schemaVersion >= 2) out.writeInt(trace.totalVisitCount)
            // ひとことは v3 で追加、v7 で読み捨て。v1/v2 には無いので書かない。
            if (trace.schemaVersion in 3..6) out.writeSizedNullable(legacy?.remark)
            // 返事は v4 で追加。**v3 の正規形は remark 1本だけ**なので、
            // 既存の v3 ファイルを破損扱いにしないよう版で分ける。
            if (trace.schemaVersion in 4..6) {
                out.writeLong(legacy?.remarkedAtEpochMillis ?: ABSENT_TIMESTAMP)
                out.writeSizedNullable(legacy?.reply)
                out.writeLong(legacy?.repliedAtEpochMillis ?: ABSENT_TIMESTAMP)
            }
            // 映し返しは v5 で追加。v4 の正規形には無いので、既存ファイルを破損扱いにしない。
            if (trace.schemaVersion in 5..6) out.writeSizedNullable(legacy?.mirrored)
            // v6 で追加。種別と印を checksum の対象に入れる — **印はユーザーの意図**なので、
            // 改変が検出できないと「押していない印」が出せてしまう。
            if (trace.schemaVersion >= 6) {
                out.writeSizedNullable(trace.aiSummaryKind?.name)
                out.writeLong(trace.markedAtEpochMillis ?: ABSENT_TIMESTAMP)
                out.writeSizedNullable(trace.markedSummary)
                out.writeSizedNullable(trace.markedKind?.name)
            }
            // v7 で追加。旧版の正規形には無いので、既存ファイルを破損扱いにしない。
            if (trace.schemaVersion >= 7) {
                out.writeInt(trace.memos.size)
                trace.memos.forEach { memo ->
                    out.writeSized(memo.text)
                    out.writeLong(memo.writtenAtEpochMillis)
                    out.writeSizedNullable(memo.sectionTitle)
                    // v8 で追加。**v7 の正規形には無い**ので、v7 のファイルを破損扱いにしない。
                    if (trace.schemaVersion >= 8) out.writePassage(memo.passage)
                }
            }
            // v9 で追加。訪問ごとの並べた相手。**訪問の並びの中ではなく末尾に足す** — 訪問は先頭近くに書くので、
            // そこへ挟むと旧版の並びが変わり、正しい旧ファイルが破損扱いになる。
            if (trace.schemaVersion >= 9) {
                trace.visits.forEach { visit -> out.writeBeside(visit.beside) }
            }
        }
        return buffer.toByteArray()
    }

    /** 並べた相手の正規形。無い回は存在フラグ0の1バイトだけを書く。 */
    private fun DataOutputStream.writeBeside(beside: BesideNote?) {
        if (beside == null) {
            writeByte(0)
        } else {
            writeByte(1)
            writeSized(beside.vaultRelativePath)
            writeSized(beside.title)
        }
    }

    private fun BesideNote.toJson(): JSONObject = JSONObject()
        .put(KEY_BESIDE_PATH, vaultRelativePath)
        .put(KEY_BESIDE_TITLE, title)

    private fun JSONObject.besideOrNull(): BesideNote? {
        if (isNull(KEY_VISIT_BESIDE)) return null
        val beside = getJSONObject(KEY_VISIT_BESIDE)
        return BesideNote(vaultRelativePath = beside.getString(KEY_BESIDE_PATH), title = beside.getString(KEY_BESIDE_TITLE))
    }

    /**
     * 引用と控えた位置の正規形。種類の印を1バイト前置する（0＝無し・1＝引用・2＝控えた位置）。
     *
     * **前後の文字は、無い（控えていない）と空（ブロックの端）を存在フラグで分ける。** 分けないと、
     * 引用元を決められなかった引用を、段落を丸ごと引用したものへ書き換えても検出できない。
     */
    private fun DataOutputStream.writePassage(passage: MemoPassage?) {
        when (passage) {
            null -> writeByte(PASSAGE_NONE)
            is MemoPassage.Quoted -> {
                writeByte(PASSAGE_QUOTED)
                writeSized(passage.text)
                val context = passage.context
                if (context == null) {
                    writeByte(0)
                } else {
                    writeByte(1)
                    writeSized(context.before)
                    writeSized(context.after)
                }
                writeBoolean(passage.truncated)
            }
            is MemoPassage.Seen -> {
                writeByte(PASSAGE_SEEN)
                writeSized(passage.text)
            }
        }
    }

    /** **控えていない前後は `context` のキーを書かない。** 空の前後（ブロックの端）とは別の形で残す（→ features/margin_quote.md §6）。 */
    internal fun passageToJson(passage: MemoPassage): JSONObject = when (passage) {
        is MemoPassage.Quoted -> JSONObject()
            .put(KEY_PASSAGE_KIND, KIND_QUOTED)
            .put(KEY_PASSAGE_TEXT, passage.text)
            .put(KEY_PASSAGE_TRUNCATED, passage.truncated)
            .apply {
                passage.context?.let {
                    put(KEY_PASSAGE_CONTEXT, JSONObject().put(KEY_CONTEXT_BEFORE, it.before).put(KEY_CONTEXT_AFTER, it.after))
                }
            }
        is MemoPassage.Seen -> JSONObject()
            .put(KEY_PASSAGE_KIND, KIND_SEEN)
            .put(KEY_PASSAGE_TEXT, passage.text)
    }

    /** 種類を厳格に解く。**知らない種類は破損として扱う**（黙って捨てると、改変した種類で表示が変わる）。 */
    internal fun passageFromJson(passage: JSONObject): MemoPassage =
        when (val kind = passage.getString(KEY_PASSAGE_KIND)) {
            KIND_QUOTED -> MemoPassage.Quoted(
                text = passage.getString(KEY_PASSAGE_TEXT),
                context = if (passage.isNull(KEY_PASSAGE_CONTEXT)) {
                    null
                } else {
                    passage.getJSONObject(KEY_PASSAGE_CONTEXT).let {
                        QuoteContext(before = it.getString(KEY_CONTEXT_BEFORE), after = it.getString(KEY_CONTEXT_AFTER))
                    }
                },
                truncated = passage.getBoolean(KEY_PASSAGE_TRUNCATED)
            )
            KIND_SEEN -> MemoPassage.Seen(text = passage.getString(KEY_PASSAGE_TEXT))
            else -> error("未対応の引用の種類です（$kind）。")
        }

    private fun DataOutputStream.writeSized(value: String) {
        val encoded = value.toByteArray(Charsets.UTF_8)
        writeInt(encoded.size)
        write(encoded)
    }

    /** null と空文字を別物として扱うため、存在フラグを1バイト前置する。 */
    private fun DataOutputStream.writeSizedNullable(value: String?) {
        if (value == null) {
            writeByte(0)
        } else {
            writeByte(1)
            writeSized(value)
        }
    }

    // キーが無い場合も JSONObject.isNull は true を返すので、
    // 任意項目の欠落と明示的な null を同じ扱いにできる。
    private fun JSONObject.stringOrNull(key: String): String? =
        if (isNull(key)) null else getString(key)

    private fun JSONObject.intOrNull(key: String): Int? =
        if (isNull(key)) null else getInt(key)

    private fun JSONObject.longOrNull(key: String): Long? =
        if (isNull(key)) null else getLong(key)

    /**
     * 種別名を厳格に解く。**知らない名前は破損として扱う。**
     *
     * 読める版は現行版までなので、未知の種別が入っているファイルは
     * 手で書き換えられたか壊れたかのどちらか。黙って既定値へ倒すと、
     * **改変した種別で前置きが変わる**（表示が内容と食い違う）。
     */
    private fun String.toReunionKind(): ReunionKind =
        ReunionKind.entries.firstOrNull { it.name == this }
            ?: error("未対応の再会カード種別です（$this）。")

    private const val ABSENT_VISIT_COUNT = -1
    private const val ABSENT_TIMESTAMP = -1L
    private const val PASSAGE_NONE = 0
    private const val PASSAGE_QUOTED = 1
    private const val PASSAGE_SEEN = 2

    private const val KEY_SCHEMA_VERSION = "schemaVersion"
    private const val KEY_RELATIVE_PATH = "vaultRelativePath"
    private const val KEY_NOTE_TITLE = "noteTitle"
    /**
     * 退避側がキーごと落とすため、名前の持ち主をここに1つだけ置く
     * （[ReadingTraceBackupJson] が文字列で持つと、改名したときに黙ってすれ違う）。
     */
    internal const val KEY_DOCUMENT_ID = "documentId"
    private const val KEY_VISITS = "visits"
    private const val KEY_AI_SUMMARY = "aiSummary"
    private const val KEY_AI_SUMMARY_VISIT_COUNT = "aiSummaryVisitCount"
    private const val KEY_AI_SUMMARY_KIND = "aiSummaryKind"
    private const val KEY_MARKED_AT = "markedAt"
    private const val KEY_MARKED_SUMMARY = "markedSummary"
    private const val KEY_MARKED_KIND = "markedKind"
    private const val KEY_TOTAL_VISIT_COUNT = "totalVisitCount"
    private const val KEY_REMARK = "remark"
    private const val KEY_REMARKED_AT = "remarkedAt"
    private const val KEY_REPLY = "reply"
    private const val KEY_REPLIED_AT = "repliedAt"
    private const val KEY_MIRRORED = "mirrored"
    private const val KEY_MEMOS = "memos"
    private const val KEY_MEMO_TEXT = "text"
    private const val KEY_MEMO_WRITTEN_AT = "writtenAt"
    private const val KEY_MEMO_SECTION = "section"
    private const val KEY_MEMO_PASSAGE = "passage"
    private const val KEY_PASSAGE_KIND = "kind"
    private const val KEY_PASSAGE_TEXT = "text"
    private const val KEY_PASSAGE_TRUNCATED = "truncated"
    private const val KEY_PASSAGE_CONTEXT = "context"
    private const val KEY_CONTEXT_BEFORE = "before"
    private const val KEY_CONTEXT_AFTER = "after"
    private const val KIND_QUOTED = "quoted"
    private const val KIND_SEEN = "seen"
    private const val KEY_CHECKSUM = "checksum"
    private const val KEY_VISIT_AT = "at"
    private const val KEY_VISIT_SECTION = "deepestSection"
    private const val KEY_VISIT_PROGRESS = "progressPercent"
    private const val KEY_VISIT_BESIDE = "beside"
    private const val KEY_BESIDE_PATH = "vaultRelativePath"
    private const val KEY_BESIDE_TITLE = "title"
}
