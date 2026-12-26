package com.example.newproject.architecture

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * ボタンの語の組（→ `docs/dev/system/ui_copy.md` §3）。**重さで使い分ける** — 軽い操作は「やめる・消す・止める」、
 * 取り消せない操作の確認は「キャンセル・削除」。確認の外で重い組を使う直書きと、中断の「中止」を落とす。
 * 確認の窓は `ConfirmDialog` の1つで、「キャンセル」はその中だけに、決定の言葉は `confirmLabel` に書く。
 */
class UiCopyWordTest {

    private val uiFiles: List<File> = File("src/main/java/com/example/newproject/ui")
        .walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()

    /** ボタンの文字として書いた [word] の行（`Text("語"` か `Text(text = "語"`）。 */
    private fun buttonLines(word: String): List<Pair<File, Int>> = uiFiles.flatMap { file ->
        file.readLines().mapIndexedNotNull { i, line ->
            if (line.contains("Text(\"$word\"") || line.contains("Text(text = \"$word\"")) file to i else null
        }
    }

    @Test
    fun `取り消しのキャンセルは取り消せない操作の確認でだけ使う`() {
        buttonLines("キャンセル").forEach { (file, i) ->
            assertTrue("${file.name}:${i + 1} の「キャンセル」が確認の窓の外にある（軽い操作は「やめる」）", file.name == "ConfirmDialog.kt")
        }
    }

    @Test
    fun `削除は取り消せない操作の確認でだけ使う`() {
        val found = buttonLines("削除").map { (file, i) -> "${file.name}:${i + 1}" }
        assertTrue("「削除」が確認の窓の外にある（軽い操作は「消す」）: $found", found.isEmpty())
    }

    @Test
    fun `確認のダイアログの実行に消すを使わない`() {
        val found = uiFiles.flatMap { file ->
            file.readLines().mapIndexedNotNull { i, line -> if (line.contains("confirmLabel = \"消す\"")) "${file.name}:${i + 1}" else null }
        }
        assertTrue("「消す」が確認の窓の決定にある（取り消せない操作は「削除」）: $found", found.isEmpty())
    }

    @Test
    fun `中断は止めるで言い、中止を使わない`() {
        val found = uiFiles.flatMap { file ->
            file.readLines().mapIndexedNotNull { i, line -> if (line.contains("中止\"")) "${file.name}:${i + 1}" else null }
        }
        assertTrue("中断のボタンに「中止」がある: $found", found.isEmpty())
    }
}
