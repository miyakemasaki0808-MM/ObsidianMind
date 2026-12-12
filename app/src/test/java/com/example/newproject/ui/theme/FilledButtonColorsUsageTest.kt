package com.example.newproject.ui.theme

import com.example.newproject.architecture.KotlinCommentScanner
import org.junit.Assert.assertEquals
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
                KotlinCommentScanner.codeOnly(file.readText()).lines().withIndex()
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
        val buttons = uiDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file -> disableableButtons(file.readText()).map { (line, styled) -> "${file.name}:$line" to styled } }
            .toList()
        assertTrue("無効になる塗りボタンが見つからず、この検査が効いていない（$buttons）", buttons.size >= 4)

        val found = buttons.filterNot { (_, styled) -> styled }.map { (place, _) -> place }
        assertTrue("無効になるのに filledButtonColors を渡していない: $found", found.isEmpty())
    }

    /** 走査の見分け方そのもの。どれも、指定が無いのに有ると読むか、無関係の文字で落ちるかの分かれ目。 */
    @Test
    fun `無効になる塗りボタンの走査は書き方とコメントと文字列に惑わされない`() {
        val colors = "filledButtonColors(ButtonPrimary, OnButtonPrimary)"
        fun check(expected: List<Boolean>, source: String) =
            assertEquals(source, expected, disableableButtons(source).map { (_, styled) -> styled })

        check(listOf(true), "Button(onClick = {}, enabled = on, colors = $colors) { Text(\"置く\") }")
        check(listOf(false), "Button(onClick = {}, enabled = on) { Text(\"置く\") }")
        check(listOf(false), "Button(\n onClick = {},\n enabled = on, // colors = $colors\n) {}")
        check(listOf(false), "Button(onClick = { log(\"colors = $colors\") }, enabled = on) {}")
        check(listOf(false), "androidx.compose.material3.Button(onClick = {}, enabled = on) {}")
        check(listOf(false), "Button({}, Modifier, on) {}")
        check(listOf(true), "Button({}, Modifier, on, CircleShape, $colors) {}")
        check(listOf(true), "Button(onClick = { log(\"閉じ)\") }, enabled = on, colors = $colors) {}")
        check(listOf(false), "Button(onClick = { show(colors = $colors) }, enabled = on) {}")
        // 名前付きの後に、位置で渡す引数が続く書き方。
        check(listOf(false), "Button(onClick = {}, Modifier, on) {}")
        check(listOf(true), "Button(onClick = {}, Modifier, on, CircleShape, $colors) {}")
        // 型引数の中の区切りは、引数の区切りではない。大小の比較は型引数ではない。
        check(emptyList(), "Button({}, pick<Modifier, String>(Modifier)) {}")
        check(listOf(true), "Button({}, pick<Modifier, List<String>>(Modifier), on, CircleShape, $colors) {}")
        check(listOf(false), "Button({}, Modifier, a < b, shape) {}")
        check(listOf(true), "Button(onClick = {}, enabled = on, colors = @Suppress(\"unused\") $colors) {}")
        check(listOf(true), "Button(onClick = { _, _ -> }, enabled = on, colors = $colors,) {}")
        // 文字列の中でも、テンプレートの中は実行されるコード。
        check(listOf(false), "val a = \"\${Button(onClick = {}, enabled = on) {}}\"")
        check(listOf(true), "Button(onClick = { log(\"\${f(1, 2)}, )\") }, enabled = on, colors = $colors) {}")
        // 中のボタンの引数を、外のボタンの引数と取り違えない。
        check(emptyList(), "Button(onClick = { state = state.copy(enabled = true) }) {}")
        check(emptyList(), "// Button(enabled = on\nval a = \"Button(\"\n")
        check(emptyList(), "Button(onClick = {}) {}\nTextButton(onClick = {}, enabled = on) {}\nfun Button(a: Int, b: Int, c: Int) {}")
    }

    /** `enabled` を渡す塗りボタンの呼び出しの、行番号と、共通の配色を渡しているか。`TextButton` など名前の続くものは含めない。 */
    private fun disableableButtons(source: String): List<Pair<Int, Boolean>> {
        val code = KotlinCommentScanner.codeOnly(source)
        return Regex("""(?<!\w)(?<!\bfun )Button\s*\(""").findAll(code).mapNotNull { call ->
            val arguments = topLevelArguments(code, call.range.last + 1)
            // 名前の無い引数は、置いた位置の名前で読む（名前付きの後に続くこともある）。
            val named = arguments.mapIndexed { i, argument ->
                NAMED_ARGUMENT.matchEntire(argument)?.destructured?.let { (name, value) -> name to value }
                    ?: (BUTTON_PARAMETERS.getOrNull(i) to argument)
            }.toMap()
            if ("enabled" !in named) return@mapNotNull null
            val colors = named["colors"]?.replace(LEADING_ANNOTATIONS, "")
            KotlinCommentScanner.lineOf(code, call.range.first) to (colors?.startsWith("filledButtonColors(") == true)
        }.toList()
    }

    /** 開いた丸括弧の直後 [from] から、対応する閉じ括弧までの引数。入れ子の中の区切りでは分けない。 */
    private fun topLevelArguments(code: String, from: Int): List<String> {
        val arguments = mutableListOf<String>()
        var depth = 0
        var start = from
        var i = from
        while (i < code.length) {
            when (code[i]) {
                '<' -> TYPE_ARGUMENTS.matchAt(code, i)?.let { i = it.range.last }
                '(', '[', '{' -> depth++
                ')', ']', '}' -> if (depth-- == 0) {
                    arguments += code.substring(start, i)
                    return arguments.map { it.trim() }.filter { it.isNotEmpty() }
                }
                ',' -> if (depth == 0) {
                    arguments += code.substring(start, i)
                    start = i + 1
                }
            }
            i++
        }
        error("閉じない丸括弧（${KotlinCommentScanner.lineOf(code, from)} 行目）")
    }

    /** どちらかを省くと M3 の既定（半透明）に戻り、渡す側の走査はすべて通ってしまう。 */
    @Test
    fun `共通の配色は無効なときの塗りと文字を不透明な組で返す`() {
        val source = KotlinCommentScanner.codeOnly(File(uiDir, "component/FilledButtonColors.kt").readText())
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

    private companion object {
        val NAMED_ARGUMENT = Regex("""(\w+)\s*=(?!=)\s*(.*)""", RegexOption.DOT_MATCHES_ALL)

        /** M3 の `Button` の引数の順。位置で渡した引数を名前で読むのに使う。 */
        val BUTTON_PARAMETERS = listOf("onClick", "modifier", "enabled", "shape", "colors")

        /** 呼び出しの型引数。**閉じた直後に `(` か `{` が続くものだけ**で、大小の比較と区別する（Kotlin も同じ所で見分ける）。 */
        val TYPE_ARGUMENTS = Regex("""<[\w\s.,?*<>]*>(?=\s*[({])""")

        val LEADING_ANNOTATIONS = Regex("""^(@[\w.:]+(\([^)]*\))?\s*)+""")
    }
}
