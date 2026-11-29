package com.example.newproject.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.example.newproject.domain.GlossarySplit
import com.example.newproject.ui.markdown.MarkdownBodyStyle
import com.example.newproject.ui.markdown.glossaryText
import com.example.newproject.ui.markdown.numberedTitleText
import androidx.compose.ui.text.font.FontFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 型の部品が書式だけを変える文字（→ `docs/dev/features/note_typesetting.md` §5.10）。用語集は**字を変えず**、語と説明を2つの段落に分ける。
 * 字が変わると、選択のコピーと見開きの割り方と引用の照らし直しが別の数え方を持つことになる。
 */
class FormPartTextTest {

    private val accent = Color(0xFF6054DE)
    private val text = AnnotatedString("nonlocal: クロージャ内で外側の変数を書き換える")
    private val split = GlossarySplit(termEnd = 8, descStart = 10)

    @Test
    fun `字は1つも変えず、語と区切りを1つ目の段落、説明を2つ目の段落にする`() {
        val out = glossaryText(text, split, accent)
        assertEquals(text.text, out.text)
        assertEquals(listOf(0 to 10, 10 to text.length), out.paragraphStyles.map { it.start to it.end })
        assertEquals(MarkdownBodyStyle.GlossaryTermLineHeight, out.paragraphStyles[0].item.lineHeight)
        assertEquals(MarkdownBodyStyle.Paragraph.lineHeight, out.paragraphStyles[1].item.lineHeight)
    }

    @Test
    fun `語は藍の太字の小さな字で、区切りは描かない色にする`() {
        val out = glossaryText(text, split, accent)
        val term = out.spanStyles.single { it.start == 0 && it.end == 8 }.item
        assertEquals(accent, term.color)
        assertEquals(FontWeight.Bold, term.fontWeight)
        assertEquals(MarkdownBodyStyle.GlossaryTermSize, term.fontSize)
        assertTrue(out.spanStyles.any { it.start == 8 && it.end == 10 && it.item.color == Color.Transparent })
        assertTrue("説明には色を付けない", out.spanStyles.none { it.start >= 10 })
    }

    @Test
    fun `切れ目が文字の外を指すなら組み分けない`() {
        assertSame(text, glossaryText(text, GlossarySplit(termEnd = 8, descStart = text.length), accent))
        assertSame(text, glossaryText(text, GlossarySplit(termEnd = 0, descStart = 2), accent))
        assertSame(text, glossaryText(text, GlossarySplit(termEnd = 9, descStart = 8), accent))
    }

    @Test
    fun `題の採番は字を変えず、頭の採番だけを等幅の小さな藍の字にする`() {
        val title = AnnotatedString("0500_000F_B026_Flask+SQLite")
        val out = numberedTitleText(title, prefixLength = 15, accent = accent)
        assertEquals(title.text, out.text)
        val number = out.spanStyles.single().let { it.start to it.end to it.item }
        assertEquals(0 to 15, number.first)
        assertEquals(FontFamily.Monospace, number.second.fontFamily)
        assertEquals(MarkdownBodyStyle.TitleNumberSize, number.second.fontSize)
        assertEquals(accent, number.second.color)
        assertTrue("段落は分けない", out.paragraphStyles.isEmpty())
    }

    @Test
    fun `採番が題の全部か文字の外を指すなら書式を変えない`() {
        val title = AnnotatedString("0500_000F_B026_")
        assertSame(title, numberedTitleText(title, prefixLength = 15, accent = accent))
        assertSame(title, numberedTitleText(title, prefixLength = 0, accent = accent))
    }
}
