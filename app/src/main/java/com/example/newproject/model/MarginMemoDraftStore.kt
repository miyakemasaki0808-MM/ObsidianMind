package com.example.newproject.model

import com.example.newproject.model.state.MarginMemoDraft

/**
 * 余白メモの書きかけの置き場（→ features/margin_pane.md §6.1）。**ノートごとに1組を持ち、Vault を替えると捨てる。**
 *
 * `NoteUiState` に置かないのは、入力中の文字を StateFlow 経由で描くと日本語の変換中に入力が崩れやすいため。
 * 実体は ViewModel 側が Compose の状態で持ち、Controller はこの口だけを通して読み書きする。
 * **書くのは Main からだけ**（入力・保存の結果・読み込みの照合のどれも Main で届く）。
 */
interface MarginMemoDraftStore {
    /** [noteKey] の書きかけ。無ければ空。 */
    fun draft(noteKey: String): MarginMemoDraft

    fun update(noteKey: String, transform: (MarginMemoDraft) -> MarginMemoDraft)

    /**
     * 前のプロセスの書きかけを戻し終えるまで待つ。**送信の照合と、遅れて届く引用は、これを待ってから書きかけを見る** —
     * 起動の直後はまだ空なので、照合する送信を見落とし、引用は戻した控えとぶつかる。
     */
    suspend fun awaitRestored() = Unit

    /**
     * [noteKey] の今の書きかけを端末内に控え終えるまで待つ。**控えられなければ false。**
     * **保存を頼む直前に呼び、false なら保存しない** — 送信を控えないまま保存が済んで落ちると、
     * 置けたメモの文字が、送っていない書きかけとして戻る。
     */
    suspend fun awaitKept(noteKey: String): Boolean = true

    /** 全ノート分を捨てる。**Vault 切替でだけ呼ぶ** — ノートを替えても書きかけは預かる。 */
    fun clear()
}
