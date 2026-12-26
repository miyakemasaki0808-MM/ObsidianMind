package com.example.newproject.model


// lastModified はエポックミリ秒。SAFプロバイダが値を返さない場合は null。
//
// vaultRelativePath は Vault ルートからの相対パス（例 "ideas/habit.md"）。
// SAF の documentId は端末／権限グラントごとに異なり、同期した別端末では同じファイルでも
// 別IDになる＝可搬キーにならない。そのため ReadingTrace のサイドカー引き当てには
// 同期をまたいで安定するこの相対パスを使う。
// 走査で組み立てるので、走査を経ずに参照だけで作るとき（冊子から、走査に居ないノートを開く等）は既定の空文字が入る。
data class NoteFile(
    val name: String,
    val ref: DocumentRef,
    val lastModified: Long? = null,
    val vaultRelativePath: String = ""
)

// Vault 直下のフォルダ。documentId は配下をたどる起点に使う。
data class NoteFolder(val name: String, val documentId: String)

/**
 * Vault走査の結果。[unreadableFolderPaths] は**子を全部は読めなかったフォルダ**のVault相対パス
 * （ルートなら空文字）。
 *
 * **空でなければ [notes] は「読めた分」でしかなく、見つからないことは「存在しない」を意味しない。**
 * 表示系（Rediscover・さがす・関連ノート）は読めた分で動き続けてよい — 走査が部分的に
 * 失敗しただけでランダム表示が止まるほうが体験として悪い。
 * **完全性を要求するのは、不在を根拠に何かを消す処理だけ**にする。
 */
data class VaultScan(
    val notes: List<NoteFile>,
    val unreadableFolderPaths: Set<String> = emptySet()
) {
    val isComplete: Boolean get() = unreadableFolderPaths.isEmpty()
}

data class NoteMeta(
    val tags: List<String> = emptyList(),
    val aliases: List<String> = emptyList(),
    val wikilinkTitles: Set<String> = emptySet()
)

/**
 * 走査の入れ物（`NoteScanCache`）が公開した走査の種別。**公開は準備完了を意味しない**（→ docs/dev/system/knowledge_index.md §3）。
 *
 * 入れ物は読めずに空の結果にも寿命を与えないだけで、一覧とリンクの索引を空に替えて公開する。
 * 公開を受ける側が「解く材料がある」と見なしてよいのは [COMPLETE] と [PARTIAL] だけ。
 */
enum class NoteScanKind {
    /** 読み切れた。空の Vault も含む。不在を根拠に消してよい。 */
    COMPLETE,

    /** 読めないフォルダがあるが、一覧は空でない。不在を根拠に消してはいけない。 */
    PARTIAL,

    /** 読めないフォルダがあり、一覧も空。準備完了と見なさない。 */
    UNREADABLE_EMPTY
}

/**
 * 公開された走査。[publishCount] は入れ物が公開するたびに進む数で、一覧とリンクの索引が替わったことを知らせる。
 * [vaultGeneration] は走査を始めたときの Vault の世代（公開の直前に照合済み）。
 */
data class PublishedNoteScan(
    val notes: List<NoteFile>,
    val kind: NoteScanKind,
    val publishCount: Long,
    val vaultGeneration: Long
)
