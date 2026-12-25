package com.example.newproject.data

import com.example.newproject.model.MarginMemo
import org.json.JSONArray
import org.json.JSONObject

/** 1ノート分の、置いたがまだ痕跡ファイルに無い余白メモ。 */
internal data class HeldMemos(val vaultKey: String, val vaultRelativePath: String, val memos: List<MarginMemo>)

/**
 * 置いたがまだ痕跡ファイルに無い余白メモの、端末内の控え（→ features/reflect_margin_memo.md 判断12）。
 *
 * 初読のノートで置いたメモは、離れるときの書き込みまで痕跡ファイルに載らない。入力欄はもう空なので、
 * その間にプロセスが終わると、利用者の手元にもファイルにも残らない。
 */
internal class HeldMemoStore(private val folder: DeviceFolder) {

    /** 1ノート分を置き換える。空なら消す。**置き換えられなければ false** で、前の控えが残っている。 */
    fun save(held: HeldMemos): Boolean {
        val name = nameFor(held)
        return try {
            if (held.memos.isEmpty()) {
                folder.delete(name)
            } else {
                folder.write(name, encode(held))
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    /** 全 Vault 分。読めない控えは飛ばす。 */
    fun loadAll(): List<HeldMemos> = folder.readAll().mapNotNull { bytes ->
        try {
            decode(bytes)
        } catch (_: Exception) {
            null
        }
    }

    private fun nameFor(held: HeldMemos): String =
        sha256Hex("${held.vaultKey}\n${held.vaultRelativePath}".toByteArray(Charsets.UTF_8)) + ".json"

    private fun encode(held: HeldMemos): ByteArray {
        val memos = JSONArray()
        held.memos.forEach { memos.put(ReadingTraceJson.memoToJson(it)) }
        return JSONObject()
            .put(KEY_VAULT, held.vaultKey)
            .put(KEY_PATH, held.vaultRelativePath)
            .put(KEY_MEMOS, memos)
            .toString()
            .toByteArray(Charsets.UTF_8)
    }

    private fun decode(bytes: ByteArray): HeldMemos {
        val root = JSONObject(decodeUtf8Strict(bytes))
        val memos = root.getJSONArray(KEY_MEMOS)
        return HeldMemos(
            vaultKey = root.getString(KEY_VAULT),
            vaultRelativePath = root.getString(KEY_PATH),
            memos = (0 until memos.length()).map { ReadingTraceJson.memoFromJson(memos.getJSONObject(it)) }
        )
    }

    companion object {
        /** `noBackupFilesDir` の下の置き場。 */
        const val DIRECTORY_NAME = "held_memos"

        private const val KEY_VAULT = "vault"
        private const val KEY_PATH = "vaultRelativePath"
        private const val KEY_MEMOS = "memos"
    }
}
