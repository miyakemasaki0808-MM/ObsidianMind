package com.example.newproject.ui

import androidx.compose.ui.text.AnnotatedString
import com.example.newproject.ui.markdown.codeFragmentText
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 見開きで割ったコードの枠の切れ端の文字（→ `docs/dev/features/note_spread.md` §5）。切れ端の範囲は次の行の頭の手前までなので、
 * 行の終わりの改行を含む。残すと空の行を1行余分に描き、計測より高くなる。
 */
class SpreadCodeFragmentTest {

    private val code = AnnotatedString("for i, name in enumerate(items):\n    print(i, name)\nprint(\"end\")")

    @Test
    fun `途中で終わる切れ端は最後の改行を落とす`() {
        val firstLineEnd = code.text.indexOf('\n') + 1
        assertEquals("for i, name in enumerate(items):", codeFragmentText(code, 0 until firstLineEnd).text)
        val second = firstLineEnd until code.text.indexOf('\n', firstLineEnd) + 1
        assertEquals("    print(i, name)", codeFragmentText(code, second).text)
    }

    @Test
    fun `最後の切れ端と、改行で終わらない範囲はそのまま`() {
        val lastStart = code.text.lastIndexOf('\n') + 1
        assertEquals("print(\"end\")", codeFragmentText(code, lastStart until code.length).text)
        assertEquals("for i", codeFragmentText(code, 0 until 5).text)
    }
}
