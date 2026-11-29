package com.example.newproject.domain

import com.example.newproject.domain.markdown.ListItem
import com.example.newproject.domain.markdown.ListMarker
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

    private fun caution(index: Int, end: Int) = FormPart(
        role = if (index == 0) FormRole.BoxHeading else FormRole.Plain,
        box = FormBox(FormBoxKind.Caution, first = index == 0, last = index == end - 1)
    )

    @Test
    fun `注意点の節は見出しを箱の頭にして、中の部品を役なしのまま箱に入れ、目次へ戻るリンクは外に出す`() {
        val body = """
            ## ⚠️ 注意点（シニアエンジニアからのコードレビュー）
            ### なぜこう直したか
            - 接続を閉じる
            ```python
            con.close()
            ```
            > 「突然止まった」

            [[0500_000F - Pythonコードレシピ|目次へ戻る]]
        """.trimIndent()
        val parts = partsOf(body)
        assertEquals((0 until 5).map { caution(it, end = 5) } + FormPart.Plain, parts)
    }

    @Test
    fun `注意点の箱は同じか浅い段の次の見出しで終わる`() {
        val parts = partsOf("## 注意点\n- 変数のスコープに注意\n\n## 補足\n本文")
        assertEquals(listOf(caution(0, end = 2), caution(1, end = 2), FormPart.Plain, FormPart.Plain), parts)
    }

    @Test
    fun `注意点で始まらない語と、画像を含む節と、中身の無い節は箱にしない`() {
        assertTrue(partsOf("## ⚠️ 解説・注意点\n- 本文").all { it == FormPart.Plain })
        assertTrue(partsOf("## 注意点\n- 本文\n\n![[図.png]]").all { it == FormPart.Plain })
        assertTrue(partsOf("## 注意点\n[[目次]]").all { it == FormPart.Plain })
    }

    @Test
    fun `箱は見出しで終わらない — 節の末尾の中身の無い小見出しは箱の外に出す`() {
        // 見出しが箱の最後になると、脇の印の最低の高さと箱の下の余白を見開きで合算できない（→ SpreadPagination.withBoxEdges）。
        val parts = partsOf("## 注意点\n- 本文\n\n### 補足")
        assertEquals(listOf(caution(0, end = 2), caution(1, end = 2), FormPart.Plain), parts)
        val withLink = partsOf("## 注意点\n- 本文\n\n### 補足\n\n[[目次|目次へ戻る]]")
        assertEquals(listOf(caution(0, end = 2), caution(1, end = 2), FormPart.Plain, FormPart.Plain), withLink)
        assertTrue("中身が見出しだけなら箱にしない", partsOf("## 注意点\n### 補足").all { it == FormPart.Plain })
    }

    @Test
    fun `箱は重ねない — 注意点の中の目的の小見出しは箱にしない`() {
        val parts = partsOf("## 注意点\n- 本文\n\n### 目的\n本文")
        assertEquals((0 until 4).map { caution(it, end = 4) }, parts)
    }

    @Test
    fun `関連知識の語と説明の箇条は用語集になり、切れ目は表示の文字で数える`() {
        val body = "## 📚 関連知識\n- **`nonlocal`**: クロージャ内で外側の変数を書き換える\n- **カリー化**：引数を1つずつ取る関数の連鎖\n\n## 📶レベル\n🔰 Beginner"
        val parts = partsOf(body)
        // 「nonlocal: …」の「nonlocal」までが語、「: 」が区切り。全角の「：」は区切りの1文字。
        assertEquals(
            FormPart(FormRole.Glossary(listOf(GlossarySplit(termEnd = 8, descStart = 10), GlossarySplit(termEnd = 4, descStart = 5)))),
            parts[1]
        )
        assertEquals(FormPart.Plain, parts[0])
    }

    @Test
    fun `形の違う項目が1つでもあるか、段のある項目や関連知識の外の箇条は用語集にしない`() {
        val mixed = "## 関連知識\n- **zip()**: 2つのリストを同時に回す\n- range(len(x)) は古い書き方"
        assertEquals(FormPart.Plain, partsOf(mixed)[1])
        val nested = "## 関連知識\n- **zip()**: 2つを回す\n  - **a**: 入れ子"
        assertEquals(FormPart.Plain, partsOf(nested)[1])
        val elsewhere = "## ユースケース\n- **zip()**: 2つのリストを同時に回す"
        assertEquals(FormPart.Plain, partsOf(elsewhere)[1])
        val noDescription = "## 関連知識\n- **zip()**:"
        assertEquals(FormPart.Plain, partsOf(noDescription)[1])
        assertEquals(FormPart.Plain, partsOf("## 関連知識\n- **zip()**: 回す", NoteForm.Standard)[1])
    }

    @Test
    fun `関連知識の小見出しの下の箇条も節の中なら用語集になる`() {
        val parts = partsOf("## 関連知識\n### 標準関数\n- **zip()**: 2つを回す")
        assertTrue(parts[2].role is FormRole.Glossary)
    }

    @Test
    fun `レベルの節の短い段落は札になり、節はその場に残り、目次へ戻るリンクは札にしない`() {
        val parts = partsOf("## 📶レベル\n🧑\u200d💻 Intermediate\n\n[[0500_000F - Pythonコードレシピ|目次へ戻る]]")
        assertEquals(listOf(FormPart(FormRole.LevelLabel), FormPart(FormRole.LevelChip), FormPart.Plain), parts)
    }

    @Test
    fun `レベルの節の最初が長い段落・箇条・リンクだけなら札にしない`() {
        assertTrue(partsOf("## レベル\n初級から中級へ上がるときに読み返す、少し長めの説明の段落").all { it == FormPart.Plain })
        assertTrue(partsOf("## レベル\n- 🔰 Beginner").all { it == FormPart.Plain })
        assertTrue(partsOf("## レベル\n[[目次]]").all { it == FormPart.Plain })
        assertTrue(partsOf("## レベル\n## 注意点\n- 本文").take(1).all { it == FormPart.Plain })
    }

    @Test
    fun `箱の中のレベルの小見出しは箱の役のまま組む`() {
        val parts = partsOf("## 注意点\n- 本文\n\n### レベル\n🔰 Beginner")
        assertEquals((0 until 4).map { caution(it, end = 4) }, parts)
    }

    @Test
    fun `最初の H1 の頭の採番は、数字を含む組を下線でつないだところまで`() {
        assertEquals(FormPart(FormRole.TitleNumber(15)), partsOf("# 0500_000F_B026_Flask+SQLite\n本文")[0])
        assertEquals(FormPart(FormRole.TitleNumber(15)), partsOf("# 0500_000F_B01E_VSCode_Settings (VSCodeの設定)\n本文")[0])
        assertEquals(FormPart(FormRole.TitleNumber(15)), partsOf("# 0500_000F_0017_close\n本文")[0])
    }

    @Test
    fun `採番は最初のブロックの H1 で、記法の外の字と一致し、題の全部ではないときだけ`() {
        assertEquals(FormPart.Plain, partsOf("## 0500_000F_B026_Flask\n本文")[0])
        assertEquals(FormPart.Plain, partsOf("本文\n\n# 0500_000F_B026_Flask")[1])
        assertEquals(FormPart.Plain, partsOf("# 0500_000F_B026_")[0])
        assertEquals(FormPart.Plain, partsOf("# 2026_Dict_get の使い方")[0])
        assertEquals(FormPart.Plain, partsOf("# 0500_000F_B026_Flask", NoteForm.Standard)[0])
    }

    @Test
    fun `リンクだけの段落はリンク1つだけで他の字を持たない`() {
        assertTrue(isLinkOnly("[[0500_000F - Pythonコードレシピ|目次へ戻る]]"))
        assertTrue(isLinkOnly("  [目次](index.md) "))
        assertFalse(isLinkOnly("続きは [[計測]] に書いた。"))
        assertFalse(isLinkOnly("[[a]] [[b]]"))
        assertFalse(isLinkOnly("目次へ戻る"))
    }

    // ── 読書ノート（区切り3）────────────────────────────────────────────

    private fun readingPartsOf(body: String): List<FormPart> = partsOf(body, NoteForm.ReadingNote)

    private val infoLabel = FormPart(FormRole.BoxLabel, FormBox(FormBoxKind.Info, first = true, last = false))

    private val overview = "## 🕓 概要\n- 開始日　　：2025/05/23\n- 現在位置　：第2章から\n- ステータス：📖 読書中\n\n![[表紙.png|300x400]]\n\n## 💡 要点メモ\n- 人材活用"

    @Test
    fun `概要の項目と値の箇条は、見出しと箇条だけが情報カードになり、後ろの画像は箱の外に出る`() {
        val parts = readingPartsOf(overview)
        assertEquals(infoLabel, parts[0])
        assertEquals(FormBox(FormBoxKind.Info, first = false, last = true), parts[1].box)
        // 項目名の後ろの全角の空白は区切りに数える。値の頭はどの行も6字目。
        assertEquals(
            listOf(InfoSplit(3, 6), InfoSplit(4, 6), InfoSplit(5, 6, status = true)),
            (parts[1].role as FormRole.InfoRows).splits
        )
        assertEquals(FormPart.Plain, parts[2])
    }

    @Test
    fun `値の空の行は行のまま、ステータスの値が空なら札にしない`() {
        val parts = readingPartsOf("## 概要\n- 開始日　　：\n- ステータス：\n- 現在位置: P.20")
        assertEquals(listOf(InfoSplit(3, 6), InfoSplit(5, 6), InfoSplit(4, 6)), (parts[1].role as FormRole.InfoRows).splits)
    }

    @Test
    fun `1つでも項目と値の形でない項目があれば情報カードにしない`() {
        assertTrue(readingPartsOf("## 概要\n- 開始日：2025/05/23\n- 読み途中").all { it == FormPart.Plain })
        assertTrue("項目名が長い", readingPartsOf("## 概要\n- これはとても長い項目の名前です：値").all { it == FormPart.Plain })
        assertTrue("段を持つ", readingPartsOf("## 概要\n- 開始日：2025\n  - 現在位置：2章").all { it == FormPart.Plain })
        assertTrue("番号付き", readingPartsOf("## 概要\n1. 開始日：2025").all { it == FormPart.Plain })
        assertTrue("見出しの次が段落", readingPartsOf("## 概要\n本の情報\n\n- 開始日：2025").all { it == FormPart.Plain })
        assertTrue("語が違う", readingPartsOf("## 概要の補足\n- 開始日：2025").all { it == FormPart.Plain })
    }

    @Test
    fun `読書ノートでないノートは概要の箇条を情報カードにしない`() {
        assertTrue(partsOf(overview, NoteForm.TechBook).all { it == FormPart.Plain })
        assertTrue(partsOf(overview, NoteForm.Standard).all { it == FormPart.Plain })
    }

    @Test
    fun `情報カードの行の切れ目は表示の文字で数える`() {
        assertEquals(InfoSplit(3, 5), infoSplitOf(ListItem(0, ListMarker.Bullet, "**開始日**: 2025")))
        assertEquals(null, infoSplitOf(ListItem(0, ListMarker.Bullet, "：値だけ")))
        assertEquals(null, infoSplitOf(ListItem(0, ListMarker.Bullet, "開始日：2025", checked = false)))
    }

    @Test
    fun `区切りがリンクやコードやURLの中にある項目は情報カードの行にしない`() {
        listOf("[参考：公式サイト](https://example.com)", "[[2025：読書記録]]", "`key: value`", "https://example.com/book").forEach {
            assertEquals(it, null, infoSplitOf(ListItem(0, ListMarker.Bullet, it)))
        }
        assertEquals(InfoSplit(3, 4), infoSplitOf(ListItem(0, ListMarker.Bullet, "リンク：[公式サイト](https://example.com)")))
        assertEquals(InfoSplit(3, 6), infoSplitOf(ListItem(0, ListMarker.Bullet, "開始日　　：2025/05/23")))
    }

    @Test
    fun `要点メモの節の頭の箇条は要点カードになり、小見出しより後ろの箇条はならない`() {
        val parts = readingPartsOf("## 💡 要点メモ\n- 人材活用\n- 仕事環境\n\n### ---コード一覧---\n- 後ろの箇条\n\n## 🔗 関連\n- リンク：本")
        assertEquals(FormPart(FormRole.PointCards), parts[1])
        assertEquals(FormPart.Plain, parts[3])
        assertEquals(FormPart(FormRole.PointCards), readingPartsOf("## 要点\n- 1つだけ")[1])
    }

    @Test
    fun `段を持つ項目・チェックボックス・番号付き・空の項目を含む箇条は要点カードにしない`() {
        listOf("- 人材\n  - 細目", "- [ ] 読む", "1. 人材", "- 人材\n- 　").forEach { list ->
            assertEquals(list, FormPart.Plain, readingPartsOf("## 要点メモ\n$list")[1])
        }
        assertTrue("技術書では要点カードにしない", partsOf("## 要点メモ\n- 人材", NoteForm.TechBook).all { it == FormPart.Plain })
    }

    @Test
    fun `関連の節の頭の箇条は関連の札になり、点の項目でない箇条はならない`() {
        val parts = readingPartsOf("## 🔗 関連\n- リンク：[[VBAの絵本.pdf]]\n\n## ✍️ コメント\n- 本文")
        assertEquals(FormPart(FormRole.RelatedChips), parts[1])
        assertEquals(FormPart.Plain, parts[3])
        assertEquals(FormPart.Plain, readingPartsOf("## 関連\n1. リンク")[1])
        assertEquals(FormPart.Plain, readingPartsOf("## 関連ノート\n- リンク")[1])
    }

    @Test
    fun `コメントの見出しに自分の言葉の札を添え、節の中身には何も置かない`() {
        val parts = readingPartsOf("## ✍️ コメント\n### 標準モジュール\n- 本文")
        assertEquals(listOf(FormPart(FormRole.OwnWordsHeading), FormPart.Plain, FormPart.Plain), parts)
        assertEquals(FormPart.Plain, readingPartsOf("## コメント欄\n本文")[0])
        assertEquals(FormPart.Plain, partsOf("## コメント\n本文", NoteForm.TechBook)[0])
    }

    @Test
    fun `章と部の番号は飾りの形が違っても番号だけを読み、頭と末尾の飾りを分ける`() {
        assertEquals(FormRole.HeadingNumber(3, 5, listOf(0 until 3, 13 until 16), door = true), headingNumberOf("---I部 人材を活用する---"))
        assertEquals(FormRole.HeadingNumber(3, 5, listOf(0 until 3, 14 until 17), door = true), headingNumberOf("---1章 業務自動化の準備---"))
        assertEquals(FormRole.HeadingNumber(0, 3, emptyList(), door = true), headingNumberOf("第1章：なぜ宣言的UIなのか"))
        assertEquals(FormRole.HeadingNumber(0, 3, emptyList(), door = true), headingNumberOf("第一章：個人情報取扱主任者認定制度"))
        assertEquals(FormRole.HeadingNumber(1, 3, listOf(0 until 1), door = true), headingNumberOf("◆1章"))
        assertEquals(FormRole.HeadingNumber(0, 2, emptyList(), door = true), headingNumberOf("1章 - Pythonインストール"))
        assertEquals("仮名が続くなら番号", FormRole.HeadingNumber(0, 3, emptyList(), door = true), headingNumberOf("第1章のまとめ"))
    }

    @Test
    fun `小見出しの番号は1点1の形だけを読み、数字の無い見出しや箇条の番号は読まない`() {
        assertEquals(FormRole.HeadingNumber(0, 3, emptyList(), door = false), headingNumberOf("1.1 宣言的UIの世界へ"))
        assertEquals(FormRole.HeadingNumber(0, 5, emptyList(), door = false), headingNumberOf("1.2.5 基盤モデルの作成方法"))
        listOf(
            "序章　わかりやすいとは？", "はじめに", "1. コードの行を超える", "---コード一覧---", "P.17 演習", "Ideas部", "◆1.1 小見出し",
            "3部署の連携", "2部門の統合", "第1部門の役割", "第1編集部の記録", "X部門の課題", "第2章立ての考え方"
        ).forEach {
            assertEquals(it, null, headingNumberOf(it))
        }
    }

    @Test
    fun `読書ノートの見出しに番号の役を置き、題と役のある見出しは除く`() {
        val parts = readingPartsOf("# 📘 0500_0001_Peopleware\n## ✍️ コメント\n### ---I部 人材を活用する---\n#### 1.1 宣言的UI\n本文")
        assertEquals(FormPart(FormRole.TitleNumber(10, start = 3)), parts[0])
        assertEquals(FormPart(FormRole.OwnWordsHeading), parts[1])
        assertTrue((parts[2].role as FormRole.HeadingNumber).door)
        assertEquals(FormPart(FormRole.HeadingNumber(0, 3, emptyList(), door = false)), parts[3])
        assertEquals("技術書の見出しには置かない", FormPart.Plain, partsOf("## 第1章：序論\n本文", NoteForm.TechBook)[0])
    }

    @Test
    fun `読書ノートの題の番号は頭の記号を飛ばし、数字を含む組だけを数える`() {
        assertEquals(FormPart(FormRole.TitleNumber(10, start = 3)), readingPartsOf("# 📘 0500_000E_Kuzira Python_Excel\n本文")[0])
        assertEquals(FormPart.Plain, readingPartsOf("# 📘 0500_FFFE - ビジネス実務法務検定3級\n本文")[0])
        assertEquals(FormPart.Plain, readingPartsOf("# 📘 0500_0020 - Pythonによるデータ分析\n本文")[0])
        assertEquals("技術書は頭の記号を飛ばさない", FormPart.Plain, partsOf("# 📘 0500_0001_Peopleware\n本文")[0])
    }

    @Test
    fun `紹介文の引用のコールアウトは帯になり、中身が段落と箇条だけのときに限る`() {
        val intro = "## 📝 紹介文\n\n> [!quote] **必携ガイド**\n> 生成AIは統合のフェーズへ。\n>\n> - LLM\n> - RAG\n\n## 💡 要点メモ\n- 要点"
        assertEquals(FormPart(FormRole.IntroBand), readingPartsOf(intro)[1])
        assertEquals("cite も帯", FormPart(FormRole.IntroBand), readingPartsOf("## 紹介文\n> [!cite] 本\n> 本文")[1])
        listOf(
            "## 紹介文\n> 素の引用",
            "## 紹介文\n> [!note] まとめ\n> 本文",
            "## 紹介文\n> [!quote] 本\n> ```\n> code\n> ```",
            "## 紹介文\n> [!quote] 本\n> [[次の本]]を読む",
            "## 紹介文\n> [!quote] 本\n> `suspend` の話",
            "## 紹介文\n> [!quote] 本\n> - [ ] 読む",
            "## 紹介文\n本文\n\n> [!quote] 本\n> 本文"
        ).forEach { assertTrue(it, readingPartsOf(it).all { part -> part == FormPart.Plain }) }
    }

    @Test
    fun `紹介文の題に紙の色で描く記法があれば帯にせず、閉じない記号やエスケープだけなら帯にする`() {
        listOf("[[著者]]の言葉", "[公式](https://example.com)", "`Python` 入門", "~~旧題~~ 新題").forEach { title ->
            assertTrue(title, readingPartsOf("## 紹介文\n> [!quote] $title\n> 本文").all { it == FormPart.Plain })
        }
        listOf("> [!quote] 本\n> 100~~200", "> [!quote] 本\n> `Hello'", "> [!quote] \\[[注]] の本\n> 本文", "> [!quote] 本\n> - \\`語\\`").forEach { quote ->
            assertEquals(quote, FormPart(FormRole.IntroBand), readingPartsOf("## 紹介文\n$quote")[1])
        }
    }
}
