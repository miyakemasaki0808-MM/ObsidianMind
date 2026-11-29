package com.example.newproject.architecture

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * 本番のソースの正規表現に、Android 10（API 29）からの記法 `\p{Is…}`・`\P{Is…}` を書かない。
 * Android の `java.util.regex.Pattern` は、文字の種類（スクリプト・カテゴリ）の頭の `Is` を Android 10 から受け付ける
 * （SDK の `Pattern.java` に記述がある）。`minSdk` は 26 なので、API 26〜28 の端末では正規表現を組めずにクラスの初期化で落ちる。
 * **デスクトップの JVM と Android 10 以降の実機では通るので、JVM テストでも実機検証でも見つからない。** Lint も文字列の中は見ない。
 * スクリプトは `\p{sc=Han}`（または `\p{script=Han}`）、カテゴリは `\p{L}` のように `Is` を付けずに書く。
 */
class RegexApiLevelScanTest {

    @Test
    fun `本番のソースは Android 10 からの正規表現の記法を使わない`() {
        val pattern = Regex("""\\[pP]\{Is""")
        val offenders = File("src/main/java").walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                file.readLines().mapIndexedNotNull { i, line -> if (pattern.containsMatchIn(line)) "${file.name}:${i + 1}" else null }
            }
            .toList()
        assertEquals("Android 10 未満で使えない \\p{Is…} を書いている", emptyList<String>(), offenders)
    }
}
