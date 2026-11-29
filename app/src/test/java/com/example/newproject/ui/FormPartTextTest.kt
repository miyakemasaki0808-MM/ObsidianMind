package com.example.newproject.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.example.newproject.domain.FormRole
import com.example.newproject.domain.GlossarySplit
import com.example.newproject.domain.InfoSplit
import com.example.newproject.ui.markdown.MarkdownBodyStyle
import com.example.newproject.ui.markdown.glossaryText
import com.example.newproject.ui.markdown.headingNumberText
import com.example.newproject.ui.markdown.infoRowText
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

    @Test
    fun `情報カードの行は字を変えず、項目名と区切りを小さな字に、区切りを描かない色にする`() {
        val row = AnnotatedString("開始日　　：2025/05/23")
        val key = Color(0xFF555555)
        val out = infoRowText(row, InfoSplit(keyEnd = 3, valueStart = 6), key, Color.Red, Color.Green)
        assertEquals(row.text, out.text)
        assertTrue(out.spanStyles.any { it.start == 0 && it.end == 3 && it.item.color == key && it.item.fontSize == MarkdownBodyStyle.InfoKeySize })
        // 区切りも項目名と同じ大きさにするので、全角の空白でそろえた行は値の頭が揃う。
        assertTrue(out.spanStyles.any { it.start == 3 && it.end == 6 && it.item.color == Color.Transparent && it.item.fontSize == MarkdownBodyStyle.InfoKeySize })
        assertTrue("ステータスでない値には何も付けない", out.spanStyles.none { it.start >= 6 })
    }

    @Test
    fun `ステータスの値は面を敷いた太字の札にする`() {
        val row = AnnotatedString("ステータス：📖 読書中")
        val out = infoRowText(row, InfoSplit(keyEnd = 5, valueStart = 6, status = true), Color.Gray, Color.Red, Color.Green)
        val value = out.spanStyles.single { it.start == 6 }
        assertEquals(row.length, value.end)
        assertEquals(Color.Red, value.item.color)
        assertEquals(Color.Green, value.item.background)
        assertEquals(FontWeight.Bold, value.item.fontWeight)
    }

    @Test
    fun `情報カードの切れ目が文字の外を指すなら組み分けない`() {
        val row = AnnotatedString("開始日：2025")
        assertSame(row, infoRowText(row, InfoSplit(keyEnd = 0, valueStart = 1), Color.Gray, Color.Red, Color.Green))
        assertSame(row, infoRowText(row, InfoSplit(keyEnd = 3, valueStart = 20), Color.Gray, Color.Red, Color.Green))
    }

    @Test
    fun `題の採番は頭の記号の後ろから数えられる`() {
        val title = AnnotatedString("📘 0500_0001_Peopleware")
        val out = numberedTitleText(title, prefixLength = 10, accent = accent, start = 3)
        assertEquals(title.text, out.text)
        assertEquals(3 to 13, out.spanStyles.single().let { it.start to it.end })
        assertSame(title, numberedTitleText(title, prefixLength = 30, accent = accent, start = 3))
    }

    @Test
    fun `章の番号は字を変えず、番号を等幅の藍の字に、飾りを淡い字にする`() {
        val heading = AnnotatedString("---I部 人材を活用する---")
        val faint = Color.Gray
        val out = headingNumberText(heading, FormRole.HeadingNumber(3, 5, listOf(0 until 3, 13 until 16), door = true), accent, faint)
        assertEquals(heading.text, out.text)
        val number = out.spanStyles.single { it.start == 3 }
        assertEquals(5, number.end)
        assertEquals(accent, number.item.color)
        assertEquals(FontFamily.Monospace, number.item.fontFamily)
        assertEquals(listOf(0 to 3, 13 to 16), out.spanStyles.filter { it.item.color == faint }.map { it.start to it.end })
        assertSame(heading, headingNumberText(heading, FormRole.HeadingNumber(3, 40, emptyList(), door = true), accent, faint))
    }
}
