package com.example.newproject.ui.theme

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 文字色に任意の `copy(alpha = …)` を掛けるのを禁じる。
 *
 * 実効的な色が下地で変わるため、トークンの実測値が意味を失う（実際に `OnSurface.copy(0.6)` が 4.31 だった）。
 */
class VibrantTextUsageTest {

    @Test
    fun `文字色に任意のアルファを掛けない`() {
        // 塗り・枠線・トラックは非文字（3:1）で基準が違うため対象外にする。
        // ただし「文字トークンを塗りへ流用する」こと自体は別の既知課題として扱う。
        val fillProperty = Regex("""(?i)(track|border|container|indicator|scrim|background)Color\s*=""")
        val textTokens = Regex("""\b(OnSurface|OnSurfaceMuted|OnSurfaceSubtle|OnSurfaceFaint|AccentText|ErrorText)\.copy\(alpha""")
        val offenders = File("src/main/java/com/example/newproject/ui").walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .flatMap { file ->
                file.readLines().withIndex()
                    .filter { (_, line) ->
                        textTokens.containsMatchIn(line) && !fillProperty.containsMatchIn(line)
                    }
                    .map { (i, line) -> "${file.name}:${i + 1} ${line.trim()}" }
            }
            .toList()
        assertTrue(
            "文字色に copy(alpha = …) を掛けている。実効的な色が下地で変わり、\n" +
                "トークンの実測値が意味を失う。弱さは名前付きトークンの段階から選ぶこと:\n" +
                offenders.joinToString("\n"),
            offenders.isEmpty()
        )
    }
}
