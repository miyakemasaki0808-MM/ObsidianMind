package com.example.newproject.ui.theme

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 塗りボタンの配色を [com.example.newproject.ui.component.filledButtonColors] の1か所に置く。
 *
 * 画面ごとに渡すと無効なときの色を書き忘れ、M3 の既定の面（半透明）に有効なときの文字色が載って読めなくなる。
 * 中の文字に有効なときの色を直に書くと、配色のほうで無効の色を決めても上書きされる。
 */
class FilledButtonColorsUsageTest {

    private val uiDir = File("src/main/java/com/example/newproject/ui")

    private fun offenders(pattern: Regex, allowed: Set<String> = emptySet()): List<String> =
        uiDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.name !in allowed }
            .flatMap { file ->
                file.readLines().withIndex()
                    .filter { (_, line) -> pattern.containsMatchIn(line) }
                    .map { (i, line) -> "${file.name}:${i + 1} ${line.trim()}" }
            }
            .toList()

    @Test
    fun `塗りボタンの配色は共通の関数から引く`() {
        val found = offenders(Regex("""ButtonDefaults\.buttonColors\("""), allowed = setOf("FilledButtonColors.kt"))
        assertTrue(
            "ButtonDefaults.buttonColors を直接使っている。無効なときの色を渡し忘れないよう filledButtonColors を使うこと:\n" +
                found.joinToString("\n"),
            found.isEmpty()
        )
    }

    @Test
    fun `塗りボタンの文字に有効なときの色を直に書かない`() {
        val found = offenders(Regex("""(?<!\w)color\s*=.*\bOnButton\w+"""))
        assertTrue(
            "文字の色は filledButtonColors の contentColor から継ぐこと（直に書くと無効なときも有効なときの色で出る）:\n" +
                found.joinToString("\n"),
            found.isEmpty()
        )
    }

    /** 輪郭は地のグラデーションの上のボタンのためのもの（→ `ButtonOutlineOnGradient`）。冊子のボタンはどれも紙の上にある。 */
    @Test
    fun `冊子の紙の上のボタンに地のための輪郭を付けない`() {
        val source = File(uiDir, "screen/BookletScreen.kt").readText()
        assertTrue("紙の上のボタンに ButtonOutlineOnGradient を付けている", "ButtonOutlineOnGradient" !in source)
    }
}
