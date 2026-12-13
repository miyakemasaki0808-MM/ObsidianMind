package com.example.newproject.architecture

import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

/**
 * 正本の文書が指す先（節・コミット・課題）が実在し、廃棄する番号に寄りかからないことを固定する。
 *
 * **様式（行数・見出しの有無）は見ない。** 崩れても読めば分かり、実装を誤らせない。
 * 指す先が無い参照は、開くまで気づけず、読んだ人を別の場所へ送る。
 */
class DocReferenceTest {

    /**
     * **恒久文書から `_wip/` の項目IDを参照しない。**
     *
     * `_wip/` はリリース時に廃棄するので、カテゴリ記号つきの項目番号を残すと
     * **廃棄した瞬間に意味が消える**。課題に触れるときは番号ではなく内容そのものを書く。
     *
     * **正規表現でIDらしき形を弾かない。** それをやると `UTF-8`・`SHA-256` や、
     * 設計書が内部で使う段階番号まで巻き込む。
     * **`_wip/` の見出しから実在するIDだけを収穫し、その集合だけを禁じる。**
     * 収穫元が消えれば検査も自然に消えるので、`_wip/` の廃棄で壊れない。
     */
    @Test
    fun `恒久文書は _wip の項目IDを参照しない`() {
        val ids = wipIssueIds()
        require(ids.isNotEmpty()) { "_wip/ から項目IDを1つも収穫できませんでした" }

        val violations = permanentDocs().flatMap { file ->
            val text = file.readText()
            ids.filter { Regex("""\b${Regex.escape(it)}\b""").containsMatchIn(text) }
                .map { "${file.parentFile?.name}/${file.name}: $it" }
        }

        assertTrue(
            "恒久文書が _wip/ の項目IDを参照しています。_wip/ は廃棄されるので、" +
                "番号ではなく内容そのものを書いてください:\n" + violations.joinToString("\n"),
            violations.isEmpty()
        )
    }

    /** `_wip/` の見出しに実在する項目ID。カテゴリ記号つき見出しとドット形式の両方を拾う。 */
    private fun wipIssueIds(): Set<String> =
        wipRoot().listFiles { f -> f.isFile && f.extension == "md" }.orEmpty()
            .flatMap { file ->
                val text = file.readText()
                WIP_HEADING_ID.findAll(text).map { it.groupValues[1] } +
                    WIP_HEADING_ID_DOTTED.findAll(text).map { it.groupValues[1] }
            }
            .toSet()

    private fun permanentDocs(): List<File> =
        listOf("features", "system", "decisions")
            .map { devRoot().resolve(it) }
            .filter { it.isDirectory }
            .flatMap { it.listFiles { f -> f.isFile && f.extension == "md" }.orEmpty().toList() }

    private fun wipRoot(): File = docsRoot().resolve("_wip")

    private fun devRoot(): File = docsRoot().resolve("dev")

    private fun docsRoot(): File {
        val workingDirectory = File(
            requireNotNull(System.getProperty("user.dir")) { "user.dir が設定されていません" }
        )
        return listOf(workingDirectory.resolve("../docs"), workingDirectory.resolve("docs"))
            .firstOrNull { it.isDirectory }
            ?: error("docs が見つかりません（作業ディレクトリ: $workingDirectory）")
    }

    /**
     * **文書間の `§N` 参照は、実在する節を指す。**
     *
     * この検査は**実際に25件壊れたから**ある。12節の様式へ移したとき、
     * 旧 `§13`〜`§15` を指していた参照が一斉に無効になった
     * （`change_history` だけで16件）。**リンク自体は生きているので、
     * 既存のリンク切れ検査では捕まらない** — 開くと文書はあるが、その節が無い。
     *
     * **節番号は住所として不安定である。** 本来は番号ではなく見出し名で参照するべきで、
     * この検査は「番号で参照するなら実在を保て」という最低限の歯止めにすぎない。
     */
    @Test
    fun `文書間の節参照は実在する節を指す`() {
        val sections = docsRoot().walkTopDown()
            .filter { it.isFile && it.extension == "md" && it.parentFile?.parentFile?.name == "dev" }
            .associate { file ->
                file.nameWithoutExtension to
                    SECTION_HEADING.findAll(file.readText()).map { it.groupValues[1] }.toSet()
            }

        val violations = docsRoot().walkTopDown()
            .filter { it.isFile && it.extension == "md" }
            .flatMap { file ->
                SECTION_REFERENCE.findAll(file.readText()).mapNotNull { m ->
                    val known = sections[m.groupValues[1]] ?: return@mapNotNull null
                    if (known.isEmpty() || m.groupValues[2] in known) null
                    else "${file.name}: ${m.groupValues[1]} §${m.groupValues[2]}"
                }
            }
            .toList()

        assertTrue(
            "存在しない節を参照しています。**番号ではなく見出し名で参照してください** " +
                "（節番号は再構成で動くため住所に向かない）:\n" + violations.joinToString("\n"),
            violations.isEmpty()
        )
    }

    /**
     * **`最終検証` が指すコミットは、実在しなければならない。**
     *
     * Gitに存在しないコミットが `最終検証` に書かれたことがある（→ docs/dev/lessons/L38.md）。
     * `最終検証` は「この日付以降の変更を疑ってよい」という契約なので、
     * **参照先が実在することがその契約の最低条件**である。
     *
     * **見るのは実在だけで、そのコミットで本当に突き合わせたかは見ない（見られない）。**
     * git が使えない環境では検証しない。
     */
    @Test
    fun `最終検証が指すコミットは実在する`() {
        assumeTrue("git が使えない環境では検証しない", gitAvailable())

        val violations = permanentDocs().flatMap { file ->
            VERIFIED_AT.findAll(file.readText())
                .map { it.groupValues[1] }
                .filterNot { commitExists(it) }
                .map { "${file.parentFile?.name}/${file.name}: $it" }
                .toList()
        }

        assertTrue(
            "最終検証が実在しないコミットを指しています。実際に検証したコード状態の" +
                "コミットを書いてください:\n" + violations.joinToString("\n"),
            violations.isEmpty()
        )
    }

    private fun gitAvailable(): Boolean = runCatching {
        ProcessBuilder("git", "rev-parse", "--git-dir")
            .directory(docsRoot().parentFile)
            .redirectErrorStream(true)
            .start()
            .waitFor() == 0
    }.getOrDefault(false)

    private fun commitExists(hash: String): Boolean = runCatching {
        ProcessBuilder("git", "cat-file", "-e", hash)
            .directory(docsRoot().parentFile)
            .redirectErrorStream(true)
            .start()
            .waitFor() == 0
    }.getOrDefault(false)

    private companion object {
        /** `## ABC-9 …` の形（カテゴリ記号つき見出し）。 */
        val WIP_HEADING_ID = Regex("""^#+\s+\*{0,2}([A-Z][A-Z0-9]*-\d+)""", RegexOption.MULTILINE)

        /** `#### Z-9. …` の形（1文字カテゴリ＋ドット。`feature_ideas.md`）。 */
        val WIP_HEADING_ID_DOTTED = Regex("""^#+\s+([A-Z]-\d+)\.""", RegexOption.MULTILINE)

        /** `## 5. 機能仕様` の形から節番号を取る。 */
        val SECTION_HEADING = Regex("""^## (\d+)\.""", RegexOption.MULTILINE)

        /** `[doc_name](...) §5` の形から、参照先の文書名と節番号を取る。 */
        val SECTION_REFERENCE = Regex("""\[([a-z_0-9]+)\]\([^)]*\)\s*§(\d+)""")

        /** `**最終検証:** YYYY-MM-DD / \`abc1234\`` の形からコミットを取る。 */
        val VERIFIED_AT = Regex("""\*\*最終検証:\*\*[^`\n]*`([0-9a-f]{7,40})`""")
    }
}
