package com.example.newproject.data

import com.example.newproject.model.MemoPassage
import com.example.newproject.model.SectionRef
import com.example.newproject.model.state.DraftQuote
import com.example.newproject.model.state.MarginMemoDraft
import com.example.newproject.model.state.MemoSubmission
import kotlinx.coroutines.sync.Mutex
import org.json.JSONObject

/**
 * 余白メモの書きかけの、端末内の控え（→ features/margin_pane.md §6.1）。ノートごとに1ファイル。
 *
 * **引用の結果を待っている印（`quoting`）だけは控えない。** 待っている仕事はプロセスと一緒に終わるので、
 * 戻すと、届かない結果を待って「置く」が押せないままになる。
 */
internal class MarginMemoDraftFiles(private val folder: DeviceFolder) {

    /**
     * 読むと書くを1列に並べる錠。**持ち主ごとに持たない** — 画面が作り直されると新旧2つの持ち主が同時に居て、
     * 前の画面の最後の控えより先に次の画面が読むと、直前に打った文字が戻らない。
     */
    val turn = Mutex()

    /**
     * 控えを読み戻した持ち主。**以後はこの持ち主だけが書く。** 前の画面には保存の結果が後から届くことがあり、
     * それで前の画面が書くと、次の画面で打った文字の控えを消す。[turn] の中でだけ触る。null は、まだ誰も読んでいない。
     */
    var owner: Owner? = null

    interface Owner {
        /** 控えがまだ追いついていない書きかけ（ノートの識別 → 書きかけ）を渡し、自分ではもう書かない。 */
        fun handOver(): Map<String, MarginMemoDraft>
    }

    /** 1ノート分を置き換える。空なら消す。**控えられなければ false** で、前の控えが残っている。 */
    fun save(noteKey: String, draft: MarginMemoDraft): Boolean {
        val name = sha256Hex(noteKey.toByteArray(Charsets.UTF_8)) + ".json"
        return try {
            if (draft.withoutWait().isEmpty) {
                folder.delete(name)
            } else {
                folder.write(name, encode(noteKey, draft))
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    /** ノートの識別 → 書きかけ。読めない控えは飛ばす。 */
    fun loadAll(): Map<String, MarginMemoDraft> = folder.readAll().mapNotNull { bytes ->
        try {
            decode(bytes)
        } catch (_: Exception) {
            null
        }
    }.toMap()

    fun clear() = folder.clear()

    private fun encode(noteKey: String, draft: MarginMemoDraft): ByteArray = JSONObject()
        .put(KEY_NOTE, noteKey)
        .put(KEY_TEXT, draft.text)
        .put(KEY_TARGET, draft.target.toJson())
        .put(KEY_PENDING, draft.pending?.let(::submissionToJson) ?: JSONObject.NULL)
        .put(KEY_QUOTE, draft.quote?.let(::quoteToJson) ?: JSONObject.NULL)
        .put(KEY_SEEN, draft.seen?.let(ReadingTraceJson::passageToJson) ?: JSONObject.NULL)
        .toString()
        .toByteArray(Charsets.UTF_8)

    private fun decode(bytes: ByteArray): Pair<String, MarginMemoDraft> {
        val root = JSONObject(decodeUtf8Strict(bytes))
        return root.getString(KEY_NOTE) to MarginMemoDraft(
            text = root.getString(KEY_TEXT),
            target = root.objectOrNull(KEY_TARGET)?.let(::sectionFromJson),
            pending = root.objectOrNull(KEY_PENDING)?.let(::submissionFromJson),
            quote = root.objectOrNull(KEY_QUOTE)?.let(::quoteFromJson),
            seen = root.objectOrNull(KEY_SEEN)?.let { ReadingTraceJson.passageFromJson(it) as MemoPassage.Seen }
        )
    }

    private fun submissionToJson(submission: MemoSubmission): JSONObject = JSONObject()
        .put(KEY_RAW, submission.raw)
        .put(KEY_MEMO, ReadingTraceJson.memoToJson(submission.memo))
        .put(KEY_TRUNCATED, submission.wasTruncated)
        .put(KEY_TARGET, submission.target.toJson())

    private fun submissionFromJson(json: JSONObject) = MemoSubmission(
        raw = json.getString(KEY_RAW),
        memo = ReadingTraceJson.memoFromJson(json.getJSONObject(KEY_MEMO)),
        wasTruncated = json.getBoolean(KEY_TRUNCATED),
        target = json.objectOrNull(KEY_TARGET)?.let(::sectionFromJson)
    )

    private fun quoteToJson(quote: DraftQuote): JSONObject = JSONObject()
        .put(KEY_PASSAGE, ReadingTraceJson.passageToJson(quote.passage))
        .put(KEY_CUT, quote.cut)
        .put(KEY_CHOOSING, quote.choosing)

    private fun quoteFromJson(json: JSONObject) = DraftQuote(
        passage = ReadingTraceJson.passageFromJson(json.getJSONObject(KEY_PASSAGE)) as MemoPassage.Quoted,
        cut = json.getString(KEY_CUT),
        choosing = json.getBoolean(KEY_CHOOSING)
    )

    /** 見出しより前の節（名前が null）と、書き込み先がまだ無いことを分けて残す。 */
    private fun SectionRef?.toJson(): Any =
        if (this == null) JSONObject.NULL else JSONObject().put(KEY_TITLE, title ?: JSONObject.NULL).put(KEY_ORDINAL, ordinal)

    private fun sectionFromJson(json: JSONObject) =
        SectionRef(title = if (json.isNull(KEY_TITLE)) null else json.getString(KEY_TITLE), ordinal = json.getInt(KEY_ORDINAL))

    private fun JSONObject.objectOrNull(key: String): JSONObject? = if (isNull(key)) null else getJSONObject(key)

    companion object {
        /** `noBackupFilesDir` の下の置き場。 */
        const val DIRECTORY_NAME = "memo_drafts"

        private const val KEY_NOTE = "note"
        private const val KEY_TEXT = "text"
        private const val KEY_TARGET = "target"
        private const val KEY_PENDING = "pending"
        private const val KEY_QUOTE = "quote"
        private const val KEY_SEEN = "seen"
        private const val KEY_RAW = "raw"
        private const val KEY_MEMO = "memo"
        private const val KEY_TRUNCATED = "wasTruncated"
        private const val KEY_PASSAGE = "passage"
        private const val KEY_CUT = "cut"
        private const val KEY_CHOOSING = "choosing"
        private const val KEY_TITLE = "title"
        private const val KEY_ORDINAL = "ordinal"
    }
}
