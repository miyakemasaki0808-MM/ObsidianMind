package com.example.newproject.domain

import com.example.newproject.model.DocumentRef
import com.example.newproject.model.NoteFile
import com.example.newproject.model.RelatedNote

// ---------------------------------------------------------------------------
// 配下だけの目次（→ docs/dev/features/folder_contents.md）。
// 今のノートと同じフォルダの配下を、耳（子フォルダ）と紙（ノート）に組む。どれも Android 型を持たない純関数。
// ---------------------------------------------------------------------------

/**
 * 今のノートのまとまり。
 *
 * @property folder まとまりの根（Vault 相対）
 * @property contentsNote 目次ノート。見つからなければ null
 * @property tabs 子フォルダの耳。子フォルダが無ければ、文字の無い耳1つ
 */
internal data class FolderContents(
    val folder: String,
    val title: String,
    val contentsNote: RelatedNote?,
    val tabs: List<FolderTab>
) {
    /** [ref] のある耳の番号。まとまりの外のノート（別の場所にある目次ノートなど）なら null。 */
    fun tabOf(ref: DocumentRef): Int? = tabs.indexOfFirst { tab -> tab.pages.any { it.note.ref == ref } }.takeIf { it >= 0 }
}

/**
 * 耳1つ。
 *
 * @property folder 子フォルダの名前。直下のノートの耳では空。**耳を覚えるのはこれで行う** — 番号も表示の名前も、隣の耳の増減で替わる
 * @property label 閉じた耳に出す短い文字。子フォルダの無いまとまりでは空
 * @property name 開いた耳と読み上げに出す名前
 */
internal data class FolderTab(val folder: String, val label: String, val name: String, val pages: List<FolderPage>)

/** 紙1枚。[number] はファイル名の先頭の番号で、無ければ null。 */
internal data class FolderPage(val number: String?, val title: String, val note: RelatedNote)

/** 直下のノートをまとめる耳の名前。 */
private const val LOOSE_PAGES = "ほか"

/**
 * [current] のまとまりを [index] から組む。**中のノートが2本に満たなければ null**（Vault の根のノートと、走査に無いノートも）。
 *
 * 押した所と面の両方が続けて引くので、最後の1件を使い回す。
 * まとまりはリンクではなくフォルダで決める — 「目次へ戻る」の行き先は、別のフォルダの目次であることが多い。
 */
internal fun folderContentsFor(current: DocumentRef, index: NoteLinkIndex): FolderContents? {
    index.lastFolderContents?.let { (of, made) -> if (of == current) return made }
    return composeFolderContents(current, index).also { index.lastFolderContents = current to it }
}

/**
 * [current] のまとまりがあるか（[folderContentsFor] が null でないか）。**一覧を組まずに答える** — ノートを開くたびに画面の処理の中で呼ぶ。
 * まとまりの根がどちらに決まっても、配下に2枚あるかだけで決まる（→ [bundleRootOf]）。
 */
internal fun hasFolderContents(current: DocumentRef, index: NoteLinkIndex): Boolean {
    val folder = folderOf(index.pathOf(current) ?: return false).ifEmpty { return false }
    if (index.hasTwoUnder(folder)) return true
    val parent = folderOf(folder)
    return '/' in parent && index.hasTwoUnder(parent)
}

private fun composeFolderContents(current: DocumentRef, index: NoteLinkIndex): FolderContents? {
    val folder = folderOf(index.pathOf(current) ?: return null).ifEmpty { return null }
    val root = bundleRootOf(folder, index)
    val notes = index.under(root)
    if (notes.size < 2) return null
    val contentsNote = contentsNoteOf(root, notes, index)
    return FolderContents(
        folder = root,
        title = bundleTitleOf(root, contentsNote),
        contentsNote = contentsNote?.toRelatedNote(),
        tabs = tabsOf(root, notes)
    )
}

/**
 * まとまりの根。子フォルダを持つフォルダはそれ自身、持たなければ親まで広げて隣の章も見せる。
 * **Vault 直下のフォルダへは広げない** — 分類の違うものまで1つの目次に並ぶ。
 */
private fun bundleRootOf(folder: String, index: NoteLinkIndex): String {
    val inside = index.under(folder)
    if (inside.any { folderOf(it.vaultRelativePath) != folder }) return folder
    val parent = folderOf(folder)
    return if ('/' in parent && index.under(parent).size > inside.size) parent else folder
}

private fun tabsOf(root: String, notes: List<NoteFile>): List<FolderTab> {
    // 番号に16進が混ざるので、数としては並べない。
    val byFolder = notes.sortedBy { it.vaultRelativePath.lowercase() }
        .groupBy { it.vaultRelativePath.removePrefix("$root/").substringBefore('/', missingDelimiterValue = "") }
    val folders = byFolder.filterKeys { it.isNotEmpty() }
    val loose = byFolder[""].orEmpty()
    if (folders.isEmpty()) return listOf(FolderTab(folder = "", label = "", name = "", pages = pagesOf(root, loose)))
    val names = folders.keys.map(::splitNumber)
    val shared = sharedNumbers(names)
    return folders.entries.zip(names) { (folderName, pages), name ->
        val number = name.numbers.drop(shared).joinToString("_")
        FolderTab(
            folder = folderName,
            label = number.ifEmpty { CHAPTER.find(folderName)?.value ?: name.words.split('_', ' ', '.').firstOrNull { it.isNotEmpty() } ?: folderName },
            name = listOf(number, name.words).filter { it.isNotEmpty() }.joinToString(" ").ifEmpty { folderName },
            pages = pagesOf(root, pages)
        )
    } + listOfNotNull(loose.takeIf { it.isNotEmpty() }?.let { FolderTab("", LOOSE_PAGES, LOOSE_PAGES, pagesOf(root, it)) })
}

/** 番号は耳ごとに共通の先頭を落とす。番号の体系が違う耳が混ざっても、ほかの耳の番号が長くならない。 */
private fun pagesOf(root: String, notes: List<NoteFile>): List<FolderPage> {
    val names = notes.map { splitNumber(it.displayName) }
    val shared = sharedNumbers(names)
    return notes.zip(names) { note, name ->
        val number = shortNumber(name.numbers.drop(shared))
        if (name.words.isEmpty() || number.isEmpty()) {
            FolderPage(number = null, title = note.displayName, note = note.toRelatedNote())
        } else {
            FolderPage(number = number, title = name.words, note = note.toRelatedNote())
        }
    }.renamingClashes(notes) { it.displayName }.renamingClashes(notes) { it.vaultRelativePath.removePrefix("$root/") }
}

/** 番号も題名も同じで見分けられない紙だけ、題名を [longer] に替える。番号を短くしたせいのことも、深い所に同じ名前があることもある。 */
private fun List<FolderPage>.renamingClashes(notes: List<NoteFile>, longer: (NoteFile) -> String): List<FolderPage> {
    val counts = groupingBy { it.number to it.title }.eachCount()
    return zip(notes) { page, note ->
        if (counts.getValue(page.number to page.title) == 1) page else page.copy(number = null, title = longer(note))
    }
}

/** 紙の番号の欄に入る長さまで、前の区切りから落とす。 */
private fun shortNumber(numbers: List<String>): String {
    var rest = numbers
    while (rest.size > 1 && rest.joinToString("_").length > MAX_PAGE_NUMBER_LENGTH) rest = rest.drop(1)
    return rest.joinToString("_")
}

private const val MAX_PAGE_NUMBER_LENGTH = 8

/**
 * 目次ノート。まとまりの直下の「目次」を含む名前かフォルダと同じ名前のノート、無ければ、フォルダと同じ番号を持つノート
 * （`0500_000F` と `0500_000F - Pythonコードレシピ`）。候補が並べばパスの短いもの。
 */
private fun contentsNoteOf(root: String, notes: List<NoteFile>, index: NoteLinkIndex): NoteFile? {
    val folderName = root.substringAfterLast('/')
    val direct = notes.filter { folderOf(it.vaultRelativePath) == root }
        .filter { "目次" in it.displayName || it.displayName.equals(folderName, ignoreCase = true) }
    if (direct.isNotEmpty()) return direct.shortestPath()
    val folder = splitNumber(folderName)
    // 短い番号（`01`）は、関係の無いノートの番号と重なる。
    if (folder.numbers.sumOf { it.length } < MIN_MATCHED_NUMBER_LENGTH) return null
    return index.matching { note ->
        // 頭が同じものだけを番号に分ける。全部を分けると、関係の無いノートの数だけ重くなる。
        if (!note.name.startsWithNumbers(folder.numbers)) return@matching false
        val name = splitNumber(note.displayName)
        name.numbers == folder.numbers && name.words.isNotEmpty() &&
            (folder.words.isEmpty() || folder.words.lettersOnly().startsWith(name.words.lettersOnly()))
    }.shortestPath()
}

private const val MIN_MATCHED_NUMBER_LENGTH = 4

/** [numbers] の並びで始まりうる名前か。正規表現を通さない粗い見分けで、当たったものは [splitNumber] で確かめる。 */
private fun String.startsWithNumbers(numbers: List<String>): Boolean {
    var at = 0
    for (number in numbers) {
        if (!startsWith(number, at)) return false
        at += number.length
        while (at < length && (this[at] in "_.-" || this[at].isWhitespace())) at++
    }
    return true
}

private fun List<NoteFile>.shortestPath(): NoteFile? =
    minWithOrNull(compareBy<NoteFile>({ it.vaultRelativePath.length }, { it.vaultRelativePath }))

private fun String.lettersOnly(): String = filter { it.isLetterOrDigit() }.lowercase()

/** フォルダ名の言葉。番号だけのフォルダは目次ノートの題名を借りる。 */
private fun bundleTitleOf(root: String, contentsNote: NoteFile?): String {
    val folderName = root.substringAfterLast('/')
    return splitNumber(folderName).words
        .ifEmpty { contentsNote?.let { splitNumber(it.displayName).words }.orEmpty() }
        .ifEmpty { folderName }
}

/** 名前を、先頭の番号の区切りと残りの言葉に分けたもの。 */
private class NumberedName(val numbers: List<String>, val words: String)

/**
 * 先頭から番号らしい区切りを取る。番号は大文字の16進（`0500`・`000F`・`1F`）で、数字を含むか4文字以上。
 * 区切りの記号が続かない数字（`2024年`）は言葉の側に残す。
 */
private fun splitNumber(name: String): NumberedName {
    val numbers = mutableListOf<String>()
    var rest = name
    while (true) {
        val found = LEADING_NUMBER.find(rest) ?: break
        val number = found.groupValues[1]
        if (number.none { it.isDigit() } && number.length < 4) break
        numbers += number
        rest = rest.substring(found.range.last + 1)
    }
    return NumberedName(numbers, rest.trim())
}

private val LEADING_NUMBER = Regex("""^([0-9A-F]+)(?:\s+-\s+|[_.\s]+|$)""")

/** 耳に短く出す章の呼び名（`第05章`）。 */
private val CHAPTER = Regex("^第[^章部節回]{1,4}[章部節回]")

/** 番号を持つ名前すべてに共通する先頭の区切りの数。**最後の区切りは残す** — 落とすと番号が消える。 */
private fun sharedNumbers(names: List<NumberedName>): Int {
    val numbered = names.map { it.numbers }.filter { it.isNotEmpty() }
    val shortest = numbered.minOfOrNull { it.size } ?: return 0
    return (0 until shortest - 1).takeWhile { at -> numbered.all { it[at] == numbered.first()[at] } }.size
}

private val NoteFile.displayName: String get() = titleForMatching(name)
