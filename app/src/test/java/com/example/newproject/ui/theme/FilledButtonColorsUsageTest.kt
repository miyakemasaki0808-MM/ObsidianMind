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

    /**
     * **押せなくなることのある塗りボタンは、色の指定を省けない。** 省くと M3 の既定の色になり、直呼びの走査には出てこない。
     * いつでも押せるボタンは対象にしない（`enabled` を渡していないもの）。
     */
    @Test
    fun `無効になる塗りボタンは共通の配色を渡す`() {
        val disableable = uiDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file -> buttonCalls(file.readText()).map { (line, arguments) -> "${file.name}:$line" to arguments } }
            .filter { (_, arguments) -> Regex("""\benabled\s*=""").containsMatchIn(arguments) }
            .toList()
        assertTrue("無効になる塗りボタンが見つからず、この検査が効いていない（$disableable）", disableable.size >= 4)

        val found = disableable.filter { (_, arguments) -> !Regex("""\bcolors\s*=\s*filledButtonColors\(""").containsMatchIn(arguments) }
        assertTrue("無効になるのに filledButtonColors を渡していない: ${found.map { it.first }}", found.isEmpty())
    }

    /** 塗りボタンの呼び出しの、行番号と丸括弧の中。`TextButton` など名前の続くものは含めない。 */
    private fun buttonCalls(source: String): List<Pair<Int, String>> =
        Regex("""(?<![\w.])Button\(""").findAll(source).map { call ->
            var depth = 1
            var end = call.range.last + 1
            while (depth > 0) {
                when (source[end++]) {
                    '(' -> depth++
                    ')' -> depth--
                }
            }
            source.take(call.range.first).count { it == '\n' } + 1 to source.substring(call.range.last + 1, end - 1)
        }.toList()

    /** どちらかを省くと M3 の既定（半透明）に戻り、渡す側の走査はすべて通ってしまう。 */
    @Test
    fun `共通の配色は無効なときの塗りと文字を不透明な組で返す`() {
        val source = File(uiDir, "component/FilledButtonColors.kt").readText()
        listOf("disabledContainerColor = PanelChip", "disabledContentColor = OnSurfaceFaint").forEach {
            assertTrue("filledButtonColors に `$it` が無い", it in source)
        }
    }

    /** 輪郭は地のグラデーションの上のボタンのためのもの（→ `ButtonOutlineOnGradient`）。冊子のボタンはどれも紙の上にある。 */
    @Test
    fun `冊子の紙の上のボタンに地のための輪郭を付けない`() {
        val source = File(uiDir, "screen/BookletScreen.kt").readText()
        assertTrue("紙の上のボタンに ButtonOutlineOnGradient を付けている", "ButtonOutlineOnGradient" !in source)
    }
}
