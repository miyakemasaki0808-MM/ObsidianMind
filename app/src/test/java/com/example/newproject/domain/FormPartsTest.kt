package com.example.newproject.domain

import com.example.newproject.domain.markdown.buildNoteSectionModel
import com.example.newproject.domain.markdown.parseMarkdownBlocks
import com.example.newproject.model.NoteForm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 型に意味のある部品の役（→ `docs/dev/features/note_typesetting.md` §5.10）。
 * 当たる書き方と、近いが当たってはいけない書き方を両方置く（→ lessons L67）。
 */
class FormPartsTest {

    private fun partsOf(body: String, form: NoteForm = NoteForm.TechBook): List<FormPart> =
        formPartsOf(form, parseMarkdownBlocks(body))

    private val purposeLabel = FormPart(FormRole.BoxLabel, FormBox(FormBoxKind.Purpose, first = true, last = false))

    private fun purposeLead(last: Boolean) = FormPart(FormRole.BoxLead, FormBox(FormBoxKind.Purpose, first = false, last = last))

    @Test
    fun `技術書でないノートは全部が役なしで、長さはブロックの数と同じ`() {
        val body = "## 🎯 目的\n番号も一緒に受け取る。\n\n## 🧪 構文\n本文"
        listOf(NoteForm.Standard, NoteForm.ReadingNote).forEach { form ->
            val parts = partsOf(body, form)
            assertEquals(parseMarkdownBlocks(body).size, parts.size)
            assertTrue(parts.all { it == FormPart.Plain })
        }
    }

    @Test
    fun `目的の節の見出しは箱の頭の言葉に、段落はリード文になり、次の節は箱に入らない`() {
        val parts = partsOf("## 🎯 目的\n番号も一緒に受け取る。\n\n## 🧪 構文\n本文")
        assertEquals(listOf(purposeLabel, purposeLead(last = true), FormPart.Plain, FormPart.Plain), parts)
    }

    @Test
    fun `目的の段落が2つなら、最後の段落だけが箱の終わりになる`() {
        val parts = partsOf("## 目的\n1つ目。\n\n2つ目。\n\n## 構文")
        assertEquals(listOf(purposeLabel, purposeLead(last = false), purposeLead(last = true), FormPart.Plain), parts)
    }

    @Test
    fun `目的の節に段落でないブロックがあれば箱にしない`() {
        assertTrue(partsOf("## 目的\n- 番号を振る\n- 位置を出す\n\n## 構文").all { it == FormPart.Plain })
        assertTrue(partsOf("## 目的\n本文\n\n### 補足\n本文\n\n## 構文").all { it == FormPart.Plain })
    }

    @Test
    fun `目的の見出しだけで中身が無ければ箱にしない`() {
        assertTrue(partsOf("## 目的\n## 構文\n本文").all { it == FormPart.Plain })
        assertTrue(partsOf("## 目的").all { it == FormPart.Plain })
    }

    @Test
    fun `節の末尾から続くリンクだけの段落は箱の外に出す`() {
        val parts = partsOf("## 目的\n番号も一緒に受け取る。\n\n[[0500_000F - Pythonコードレシピ|目次へ戻る]]")
        assertEquals(listOf(purposeLabel, purposeLead(last = true), FormPart.Plain), parts)
        // リンクだけの段落しか無ければ、箱は空になるので置かない。
        assertTrue(partsOf("## 目的\n[[目次]]").all { it == FormPart.Plain })
    }

    @Test
    fun `見出しの語は頭と末尾の記号を外して照らし、近いが違う語には当たらない`() {
        assertEquals(purposeLabel, partsOf("## 1. 目的：\n本文")[0])
        assertEquals(purposeLabel, partsOf("# 🎯目的\n本文")[0])
        assertEquals(FormPart.Plain, partsOf("## 目的と背景\n本文")[0])
        assertEquals(FormPart.Plain, partsOf("## 🎯 目的の確認\n本文")[0])
    }

    @Test
    fun `解析結果は型に合わせて役を持つ`() {
        val tech = buildNoteSectionModel("## 🎯 目的\n番号も一緒に受け取る。\n\n## 🧪 構文\n本文\n\n## ⚠️ 注意点\n本文")
        assertEquals(NoteForm.TechBook, tech.form)
        assertEquals(purposeLabel, tech.formParts[0])
        val asStandard = buildNoteSectionModel("---\ncssclasses: [standard]\n---\n## 🎯 目的\n本文\n\n## 🧪 構文\n本文\n\n## 注意点\n本文")
        assertTrue("cssclasses で型を変えると役も変わる", asStandard.formParts.all { it == FormPart.Plain })
    }

    @Test
    fun `リンクだけの段落はリンク1つだけで他の字を持たない`() {
        assertTrue(isLinkOnly("[[0500_000F - Pythonコードレシピ|目次へ戻る]]"))
        assertTrue(isLinkOnly("  [目次](index.md) "))
        assertFalse(isLinkOnly("続きは [[計測]] に書いた。"))
        assertFalse(isLinkOnly("[[a]] [[b]]"))
        assertFalse(isLinkOnly("目次へ戻る"))
    }
}
