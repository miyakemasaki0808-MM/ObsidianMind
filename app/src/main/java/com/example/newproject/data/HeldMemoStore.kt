package com.example.newproject.data

import com.example.newproject.model.MarginMemo
import com.example.newproject.model.mergeMarginMemos
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

/**
 * 置いたがまだ痕跡ファイルに無い余白メモの預かり（→ features/reflect_margin_memo.md 判断12）。
 *
 * 初読のノートで置いたメモは、離れるときの書き込みまで痕跡ファイルに載らない。入力欄はもう空なので、
 * その間にプロセスが終わると、利用者の手元にもファイルにも残らない。だから**端末内の控えを書き換えられて初めて、**
 * 預かった・外したと答える。
 *
 * **控えを読めないノートには何もしない。** 無いと読んで書き換えると、前のプロセスが預かったメモの控えを消す。
 *
 * **同じフォルダに2つ作らない。** 画面が作り直されると、前の画面の片付けと次の画面の預かりが重なる。
 * 別々に持つと、前の画面が古い一覧で控えを置き換え、次の画面で置いたメモの控えを消す。
 */
internal class HeldMemoStore(private val folder: DeviceFolder) {

    private data class NoteId(val vaultKey: String, val vaultRelativePath: String)

    /** 控えを読んだノートだけが載る。**[knownMemos] は錠を待たない**ので、並行に読める形で持つ。 */
    private val held = ConcurrentHashMap<NoteId, List<MarginMemo>>()

    /** 端末を読まずに分かる範囲。このノートの控えをまだ読んでいなければ null。Main から呼べる。 */
    fun knownMemos(vaultKey: String, vaultRelativePath: String): List<MarginMemo>? =
        held[NoteId(vaultKey, vaultRelativePath)]

    /** メモを預かっていると分かっているノート。控えをまだ読んでいないノートは入らない。 */
    fun knownPaths(vaultKey: String): List<String> =
        held.filter { (note, memos) -> note.vaultKey == vaultKey && memos.isNotEmpty() }.keys.map { it.vaultRelativePath }

    /** **控えを読めなければ null**（預かりが無いことを意味しない）。 */
    @Synchronized
    fun memos(vaultKey: String, vaultRelativePath: String): List<MarginMemo>? =
        loaded(NoteId(vaultKey, vaultRelativePath))

    /**
     * 預かる。**端末内に控えられたときだけ預かり、控えられなければ false。**
     * 受け取ると入力欄は空になるので、メモリだけで預かると、プロセスが終わった時点でどこにも残らない。
     */
    @Synchronized
    fun hold(vaultKey: String, vaultRelativePath: String, memo: MarginMemo): Boolean {
        val note = NoteId(vaultKey, vaultRelativePath)
        return replace(note, mergeMarginMemos(loaded(note) ?: return false, listOf(memo)))
    }

    /**
     * [removed] に当たるメモを外す。**端末内の控えからも外せたときだけ true** で、外せなければ預かったままにする。
     * 当てるのは**ファイルに在ると確かめた分か、利用者が消した分だけ**（→ features/reflect_margin_memo.md §7 の契約3・5）。
     * 一括で空にすると、待つ間に置かれた新しいメモまで捨てる。
     */
    @Synchronized
    fun remove(vaultKey: String, vaultRelativePath: String, removed: (MarginMemo) -> Boolean): Boolean {
        val note = NoteId(vaultKey, vaultRelativePath)
        val before = loaded(note) ?: return false
        val next = before.filterNot(removed)
        return next == before || replace(note, next)
    }

    /** 1ノート分の控えを置き換える。空なら消す。**置き換えられなければ何も変えず false。** */
    private fun replace(note: NoteId, memos: List<MarginMemo>): Boolean {
        val kept = try {
            if (memos.isEmpty()) {
                folder.delete(nameFor(note))
            } else {
                folder.write(nameFor(note), encode(note, memos))
                true
            }
        } catch (_: Exception) {
            false
        }
        if (kept) held[note] = memos
        return kept
    }

    private fun loaded(note: NoteId): List<MarginMemo>? = held[note] ?: try {
        folder.read(nameFor(note))?.let(::decode).orEmpty().also { held[note] = it }
    } catch (_: Exception) {
        null
    }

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

    private fun decode(bytes: ByteArray): List<MarginMemo> {
        val memos = JSONObject(decodeUtf8Strict(bytes)).getJSONArray(KEY_MEMOS)
        return (0 until memos.length()).map { ReadingTraceJson.memoFromJson(memos.getJSONObject(it)) }
    }

    companion object {
        /** `noBackupFilesDir` の下の置き場。 */
        const val DIRECTORY_NAME = "held_memos"

        private const val KEY_VAULT = "vault"
        private const val KEY_PATH = "vaultRelativePath"
        private const val KEY_MEMOS = "memos"
    }
}
