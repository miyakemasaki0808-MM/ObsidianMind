package com.example.newproject.data

import com.example.newproject.model.MarginMemo
import com.example.newproject.model.mergeMarginMemos
import org.json.JSONArray
import org.json.JSONObject

/**
 * 置いたがまだ痕跡ファイルに無い余白メモの預かり（→ features/reflect_margin_memo.md 判断12）。
 *
 * 初読のノートで置いたメモは、離れるときの書き込みまで痕跡ファイルに載らない。入力欄はもう空なので、
 * その間にプロセスが終わると、利用者の手元にもファイルにも残らない。だから**メモリと端末内の控えを一組で持ち、**
 * 控えられたものだけを預かる。前のプロセスの控えは、最初に使うときに読む。
 *
 * **同じフォルダに2つ作らない。** 画面が作り直されると、前の画面の片付けと次の画面の預かりが重なる。
 * 別々に持つと、前の画面が古い一覧で控えを置き換え、次の画面で置いたメモの控えを消す。
 */
internal class HeldMemoStore(private val folder: DeviceFolder) {

    private data class NoteId(val vaultKey: String, val vaultRelativePath: String)

    /** 控えを読むまで null。**中身を書き換えず丸ごと差し替える**ので、[knownMemos] は錠を待たない。 */
    @Volatile
    private var held: Map<NoteId, List<MarginMemo>>? = null

    /** 端末を読まずに分かる範囲。控えをまだ読んでいなければ null。Main から呼べる。 */
    fun knownMemos(vaultKey: String, vaultRelativePath: String): List<MarginMemo>? =
        held?.let { it[NoteId(vaultKey, vaultRelativePath)].orEmpty() }

    @Synchronized
    fun memos(vaultKey: String, vaultRelativePath: String): List<MarginMemo> =
        loaded()[NoteId(vaultKey, vaultRelativePath)].orEmpty()

    /**
     * 預かる。**端末内に控えられたときだけ預かり、控えられなければ false。**
     * 受け取ると入力欄は空になるので、メモリだけで預かると、プロセスが終わった時点でどこにも残らない。
     */
    @Synchronized
    fun hold(vaultKey: String, vaultRelativePath: String, memo: MarginMemo): Boolean {
        val note = NoteId(vaultKey, vaultRelativePath)
        val next = mergeMarginMemos(loaded()[note].orEmpty(), listOf(memo))
        return keep(note, next).also { kept -> if (kept) held = loaded() + (note to next) }
    }

    /**
     * [dropped] に当たるメモを外す。**ファイルに在ると確かめた分か、消した分だけを当てる**
     * （→ features/reflect_margin_memo.md §7 の契約3・5）。一括で空にすると、待つ間に置かれた新しいメモまで捨てる。
     *
     * 控えを置き換えられなくても預かりからは外す —
     * 古い控えが次の起動で戻っても、合流が同じメモを1件に畳む。
     */
    @Synchronized
    fun drop(vaultKey: String, vaultRelativePath: String, dropped: (MarginMemo) -> Boolean) {
        val note = NoteId(vaultKey, vaultRelativePath)
        val before = loaded()[note].orEmpty()
        val next = before.filterNot(dropped)
        if (next == before) return
        held = if (next.isEmpty()) loaded() - note else loaded() + (note to next)
        keep(note, next)
    }

    /** 1ノート分の控えを置き換える。空なら消す。**置き換えられなければ false** で、前の控えが残っている。 */
    private fun keep(note: NoteId, memos: List<MarginMemo>): Boolean = try {
        if (memos.isEmpty()) {
            folder.delete(nameFor(note))
        } else {
            folder.write(nameFor(note), encode(note, memos))
            true
        }
    } catch (_: Exception) {
        false
    }

    /** 全 Vault 分。読めない控えは飛ばす。 */
    private fun loaded(): Map<NoteId, List<MarginMemo>> = held ?: folder.readAll().mapNotNull { bytes ->
        try {
            decode(bytes)
        } catch (_: Exception) {
            null
        }
    }.toMap().also { held = it }

    private fun nameFor(note: NoteId): String =
        sha256Hex("${note.vaultKey}\n${note.vaultRelativePath}".toByteArray(Charsets.UTF_8)) + ".json"

    private fun encode(note: NoteId, memos: List<MarginMemo>): ByteArray {
        val encoded = JSONArray()
        memos.forEach { encoded.put(ReadingTraceJson.memoToJson(it)) }
        return JSONObject()
            .put(KEY_VAULT, note.vaultKey)
            .put(KEY_PATH, note.vaultRelativePath)
            .put(KEY_MEMOS, encoded)
            .toString()
            .toByteArray(Charsets.UTF_8)
    }

    private fun decode(bytes: ByteArray): Pair<NoteId, List<MarginMemo>> {
        val root = JSONObject(decodeUtf8Strict(bytes))
        val memos = root.getJSONArray(KEY_MEMOS)
        return NoteId(root.getString(KEY_VAULT), root.getString(KEY_PATH)) to
            (0 until memos.length()).map { ReadingTraceJson.memoFromJson(memos.getJSONObject(it)) }
    }

    companion object {
        /** `noBackupFilesDir` の下の置き場。 */
        const val DIRECTORY_NAME = "held_memos"

        private const val KEY_VAULT = "vault"
        private const val KEY_PATH = "vaultRelativePath"
        private const val KEY_MEMOS = "memos"
    }
}
