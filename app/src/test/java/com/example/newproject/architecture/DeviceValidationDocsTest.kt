package com.example.newproject.architecture

import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** 実機検証のケースIDが、1つのケースだけを指すことを固定する。手順書とケース表の様式は見ない。 */
class DeviceValidationDocsTest {

    /**
     * **ケースIDは1回だけ現れる。**
     *
     * 実機レビュー本文はケースIDで結果を対応させるので、同じIDが2行あると
     * **どちらを実施したのか記録から復元できない**。実際に冊子のケースで、
     * 同じ内容の行が同じIDで2つ並んだ。手で追記する限り再発するので、機械で数える。
     */
    @Test
    fun `機能別ケースのIDは重複しない`() {
        val duplicates = caseFiles().flatMap { file ->
            CASE_ROW.findAll(file.readText())
                .map { it.groupValues[1] }
                .toList()
                .groupingBy { it }
                .eachCount()
                .filterValues { it > 1 }
                .keys
                .map { "${file.name}: $it" }
        }.sorted()

        assertTrue("同じケースIDが複数行あります:\n${duplicates.joinToString("\n")}", duplicates.isEmpty())
    }

    /** 機能別ケースだけを返す。再現手順の表を持たない手順書は含めない。 */
    private fun caseFiles(): List<File> =
        validationDir().listFiles { file -> file.extension == "md" && file.name !in PROCEDURE_DOCS }
            .orEmpty()
            .sortedBy { it.name }

    /**
     * **簡易版のスモークセットが、実在するケースだけを指していることを固定する。**
     *
     * ## なぜ要るか
     *
     * 簡易版は「通すケースを絞る」ことで成り立つので、**絞った先が実在しなければ
     * 何も通さないまま緑になる。** ケースIDは後から足されもすれば消えもするが、
     * **文書側には何も起きない**（番号をここへ書くと課題IDの走査に当たるので、例は挙げない）。
     *
     * 機能別ケースを1本足したときにスモークを決め忘れる形も同じで、
     * **決め忘れは「簡易版の射程外」と区別できない**ので、表への登録を強制する。
     *
     * ## 見ているもの
     *
     * 1. スモーク表のIDが、そのケース表に**行として実在する**
     * 2. **すべての機能別ケースがスモーク表に1行ある**
     *
     * ## 見ていないもの
     *
     * **選んだIDが妥当かは見ない。** 妥当さは選抜規則を人が当てて決める（→ quick_check.md §選抜規則）。
     */
    @Test
    fun `簡易版のスモークセットは実在するケースを指す`() {
        val quick = validationDir().resolve("quick_check.md")
        assertTrue("簡易版の手順書がありません: $quick", quick.isFile)
        val text = quick.readText()

        val rows = SMOKE_ROW.findAll(text).associate { match ->
            val (fileName, ids) = match.destructured
            fileName to CASE_ID.findAll(ids).map { it.groupValues[1] }.toList()
        }
        assertTrue("スモークセットの行を1つも読めません", rows.isNotEmpty())

        val unknownIds = rows.flatMap { (fileName, ids) ->
            val caseFile = validationDir().resolve(fileName)
            if (!caseFile.isFile) return@flatMap listOf("$fileName: ケース表が見つかりません")
            val defined = CASE_ROW.findAll(caseFile.readText()).map { it.groupValues[1] }.toSet()
            ids.filterNot(defined::contains).map { "$fileName: `$it` は表に無い" }
        }.sorted()
        assertTrue("簡易版が実在しないケースを指しています:\n${unknownIds.joinToString("\n")}", unknownIds.isEmpty())

        val emptyRows = rows.filterValues { it.isEmpty() }.keys.sorted()
        assertTrue("スモークIDが1件も無い行があります: ${emptyRows.joinToString()}", emptyRows.isEmpty())

        val unlisted = (caseFiles().map { it.name }.toSet() - rows.keys).sorted()
        assertTrue(
            "スモークセットに載っていない機能別ケースがあります（射程外なら、そう書いた行を足すこと）: " +
                unlisted.joinToString(),
            unlisted.isEmpty()
        )
    }

    private fun validationDir(): File = repositoryRoot().resolve("docs/review/device_validation").also {
        assertTrue("docs/review/device_validation がありません", it.isDirectory)
    }

    private companion object {
        /**
         * ケース表を持たない文書。`progress.md` は検証中だけ在る進行の記録で、
         * 外さないと、検証の後処理でこの検査を流せない（消すのは検査より後）。
         */
        val PROCEDURE_DOCS = setOf("README.md", "quick_check.md", "codex_run.md", "progress.md")

        /** 簡易版のスモーク行。`| 機能 | [file.md](file.md) | \`ID\` \`ID\` |` の3列目からIDを拾う。 */
        val SMOKE_ROW = Regex("""^\| [^|]+ \| \[([a-z_]+\.md)\]\([^)]+\) \|([^|]+)\|""", RegexOption.MULTILINE)

        /** バッククォートで囲まれたケースID。スモーク行の3列目から拾う。 */
        val CASE_ID = Regex("""`([A-Z][A-Z0-9]*-\d+[a-z]?)`""")

        /** `| \`CASE-01\` | … |` の形のケース行。**表の行だけを数える**（本文中の参照は数えない）。 */
        val CASE_ROW = Regex("""^\| `([A-Z][A-Z0-9]*-\d+[a-z]?)` \|""", RegexOption.MULTILINE)
    }

    private fun repositoryRoot(): File {
        val workingDirectory = File(requireNotNull(System.getProperty("user.dir")))
        val candidates = listOf(workingDirectory.resolve(".."), workingDirectory)
        return candidates.firstOrNull { it.resolve("CLAUDE.md").isFile }
            ?: error("リポジトリルートが見つかりません（作業ディレクトリ: $workingDirectory）")
    }
}
