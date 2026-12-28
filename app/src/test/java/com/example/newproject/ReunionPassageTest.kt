package com.example.newproject

import com.example.newproject.domain.composeMemoSectionTitle
import com.example.newproject.domain.markdown.NoteSectionModel
import com.example.newproject.domain.markdown.ReadFrontier
import com.example.newproject.domain.markdown.buildNoteSectionModel
import com.example.newproject.model.ReadingTraceLimits
import com.example.newproject.ui.READING_FRACTION_STEPS
import com.example.newproject.ui.quantizeReadingFraction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// 再会カードの「読み進めたところ」と、その前後の切り出し・続きから読むの送り先
// （→ features/reunion_card.md 判断6）。送り先は実機でしか走らないテストに任せない（→ lessons L53）。
/** 前半・中盤・終盤に固有の文を置いた長い1段落。 */
private val LONG_TEXT = "前半の文。" + "これは埋め草の文です。".repeat(300) + "中盤の文。" +
    "これは埋め草の文です。".repeat(300) + "終盤の文。"

class ReunionPassageTest {

    /** 見出しの無い10ブロック。番号がそのままブロック番号になる。 */
    private val plain = buildNoteSectionModel((0 until 10).joinToString("\n\n") { "段落${it}の本文。" })

    // ── 読み進めたところ ─────────────────────────────────────────────────

    @Test
    fun `ブロックが無ければ読み進めたところは無い`() {
        assertNull(buildNoteSectionModel("").readFrontier(sectionTitle = null, progressPercent = 40))
    }

    /**
     * 到達率は「最深ブロックの番号＋そのブロックの見えている割合」を切り捨てた百分率。
     * 第8ブロックが全部見えた回は 90% になる。素直に割り戻すと未表示の第9ブロックを指す。
     */
    @Test
    fun `最深ブロックが全部見えた回は、そのブロックを指す`() {
        assertEquals(8, plain.readFrontier(sectionTitle = null, progressPercent = 90)!!.block)
    }

    @Test
    fun `到達率の見積もりは手前へ寄せる`() {
        // 第8ブロックの途中（8.5）なら 85%。
        assertEquals(8, plain.readFrontier(sectionTitle = null, progressPercent = 85)!!.block)
        assertEquals(0, plain.readFrontier(sectionTitle = null, progressPercent = 0)!!.block)
    }

    @Test
    fun `節が今の本文にあれば、その節の範囲へ収める`() {
        val model = buildNoteSectionModel(
            """
            # 導入
            導入1

            導入2

            # 本論
            本論1

            本論2

            本論3

            # まとめ
            まとめ1
            """.trimIndent()
        )
        // ブロック: 0導入 1導入1 2導入2 3本論 4本論1 5本論2 6本論3 7まとめ 8まとめ1。
        // 前に段落を足す編集で到達率が「まとめ」側へずれても、記録した「本論」の中へ戻す。
        assertEquals(6, model.readFrontier(sectionTitle = "本論", progressPercent = 90)!!.block)
        assertEquals(3, model.readFrontier(sectionTitle = "本論", progressPercent = 10)!!.block)
    }

    /**
     * 訪問の見出しは、メモと同じ整形（上限で切る）をかけて保存される。**生の見出しと比べると、長い見出しの節が見つからない。**
     */
    @Test
    fun `上限で切って記録した長い見出しの節も、その節の範囲へ収める`() {
        val longTitle = "本論".repeat(ReadingTraceLimits.MAX_SECTION_TITLE_BYTES / 6 + 10)
        val model = buildNoteSectionModel(
            "# 導入\n導入1\n\n導入2\n\n# $longTitle\n本論1\n\n本論2\n\n本論3\n\n# まとめ\nまとめ1"
        )
        val recorded = requireNotNull(composeMemoSectionTitle(longTitle))
        assertTrue(recorded.length < longTitle.length)
        // ブロック: 0導入 1導入1 2導入2 3本論 4本論1 5本論2 6本論3 7まとめ 8まとめ1。
        assertEquals(6, model.readFrontier(sectionTitle = recorded, progressPercent = 90)!!.block)
    }

    /**
     * **保存値に整形をかけ直さない。** 切り口の直前が空白だと保存値の末尾に空白が残り、かけ直すと消えて、
     * 切り口と同じ別の短い見出しへ当たる。
     */
    @Test
    fun `切り口の直前が空白の長い見出しも、切り口と同じ短い見出しへ取り違えない`() {
        val prefix = "あ".repeat(ReadingTraceLimits.MAX_SECTION_TITLE_BYTES / 3)
        val longTitle = "$prefix 尾"
        val model = buildNoteSectionModel(
            "# 導入\n導入1\n\n導入2\n\n# $longTitle\n本論1\n\n本論2\n\n本論3\n\n# $prefix\nまとめ1"
        )
        val recorded = requireNotNull(composeMemoSectionTitle(longTitle))
        assertTrue(recorded.endsWith(" "))
        // ブロック: 0導入 1導入1 2導入2 3長い見出し 4本論1 5本論2 6本論3 7短い見出し 8まとめ1。
        // 90% の見積もりは短い見出しの節（第8ブロック）に落ちる。記録した長い見出しの節の末尾へ戻す。
        assertEquals(ReadFrontier(6, 1f), model.readFrontier(sectionTitle = recorded, progressPercent = 90))
    }

    /** 整形の前に記録した訪問は、生の見出し名を持っている。**引くときにも同じ整形をかける。** */
    @Test
    fun `整形の前に生のまま記録した見出しの節も引ける`() {
        val raw = "本\u0007論"
        val model = buildNoteSectionModel("# 導入\n導入1\n\n導入2\n\n# $raw\n本論1\n\n本論2\n\n本論3\n\n# まとめ\nまとめ1")
        assertEquals(raw, model.sections[1].title)
        assertEquals(6, model.readFrontier(sectionTitle = raw, progressPercent = 90)!!.block)
    }

    @Test
    fun `節が見つからなければ到達率だけで決める`() {
        val model = headedModel()
        assertEquals(
            model.readFrontier(sectionTitle = null, progressPercent = 50),
            model.readFrontier(sectionTitle = "消えた節", progressPercent = 50)
        )
    }

    @Test
    fun `同名の見出しが複数あれば、見積もりに最も近いものを採る`() {
        val model = buildNoteSectionModel(
            """
            ## まとめ
            前のまとめ

            ## 本論
            本論1

            本論2

            ## まとめ
            後のまとめ
            """.trimIndent()
        )
        // ブロック: 0まとめ 1前のまとめ 2本論 3本論1 4本論2 5まとめ 6後のまとめ。
        assertEquals(6, model.readFrontier(sectionTitle = "まとめ", progressPercent = 100)!!.block)
        assertEquals(1, model.readFrontier(sectionTitle = "まとめ", progressPercent = 20)!!.block)
    }

    /** 100分の1ブロック単位で割り戻す。ブロック内の割合を捨てると、長い1ブロックの途中と末尾が区別できない。 */
    @Test
    fun `ブロック内で読んだ割合も割り戻す`() {
        assertEquals(ReadFrontier(8, 0.5f), plain.readFrontier(sectionTitle = null, progressPercent = 85))
        assertEquals(ReadFrontier(8, 1f), plain.readFrontier(sectionTitle = null, progressPercent = 90))
        assertEquals(ReadFrontier(0, 0.1f), longParagraph.readFrontier(sectionTitle = null, progressPercent = 10))
    }

    @Test
    fun `節の範囲へ収めたときは、割合も節の端に合わせる`() {
        val model = headedModel()
        // 本論は第2〜第11ブロック。
        assertEquals(ReadFrontier(11, 1f), model.readFrontier(sectionTitle = "本論", progressPercent = 100))
        assertEquals(ReadFrontier(2, 0f), model.readFrontier(sectionTitle = "本論", progressPercent = 1))
    }

    // ── 前後の切り出し ───────────────────────────────────────────────────

    /**
     * **長い1ブロックの途中まで読んだとき、未読の末尾を読んだ側へ入れない**（実装レビューで固定した受理条件）。
     * 丸ごと読んだ側へ入れると、10%しか読んでいないのに終盤の文を「ここまで読んだ」と渡していた。
     */
    @Test
    fun `長い1段落は読んだ割合で前後へ割る`() {
        val early = longParagraph.passageAround(longParagraph.readFrontier(null, 10)!!, 1_200)
        val late = longParagraph.passageAround(longParagraph.readFrontier(null, 95)!!, 1_200)

        val earlyEnd = LONG_TEXT.indexOf(early.before) + early.before.length
        assertTrue("10%の読んだ側が空", early.before.isNotEmpty())
        assertTrue("10%の読んだ側が段落の先頭側に無い（終わり: $earlyEnd）", earlyEnd in 1..LONG_TEXT.length / 10)
        assertFalse("10%の読んだ側に未読の中盤がある", early.before.contains("中盤の文。"))
        assertFalse("10%の読んだ側に未読の終盤がある", early.before.contains("終盤の文。"))
        assertTrue("95%の後ろ側に終盤が無い", late.after.contains("終盤の文。"))
        assertFalse("95%の読んだ側に未読の終盤がある", late.before.contains("終盤の文。"))
        assertFalse("10%と95%で同じ入力になっている", early == late)
        assertEquals(
            "同じ10%で入力が変わる",
            early,
            longParagraph.passageAround(longParagraph.readFrontier(null, 10)!!, 1_200)
        )
    }

    /**
     * 割合は画面に出る文字で数えて記録する。リンク先は画面に出ないので、原文の長さに当てると、
     * 後ろに長いリンク先があるだけで、まだ出していない文を「前回ここまで読んだ」と渡す。
     */
    @Test
    fun `表の後ろのリンク先が長くても、まだ出していない左のセルの文を読んだ側へ入れない`() {
        listOf(4_000, 1).forEach { urlLength ->
            val body = "| A | B |\n|---|---|\n| ${"あ".repeat(500)}未読だ。${"い".repeat(496)} | [${"う".repeat(1_000)}](https://example.org/${"x".repeat(urlLength)}) |"
            val table = buildNoteSectionModel(body)
            // 見出しの2字と区切りの2字の後、左のセルの500字目までを出した見開き。
            val passage = table.passageAround(ReadFrontier(0, quantizeReadingFraction(504f / 2_006) / READING_FRACTION_STEPS.toFloat()), 20_000)

            assertFalse("[$urlLength] 未表示の文が読んだ側にある", passage.before.contains("未読だ。"))
            assertTrue("[$urlLength] 未表示の文が後ろ側に無い", passage.after.contains("未読だ。"))
            assertEquals("[$urlLength] 出した字まで届いていない", 497, passage.before.count { it == 'あ' })
            assertEquals("[$urlLength] 全部出したのに後ろ側が残る", "", table.passageAround(ReadFrontier(0, 1f), 20_000).after)
        }
    }

    /** 記法の量が前後で偏っても、どの種類のブロックでも、出した文字より先を読んだ側へ入れない。 */
    @Test
    fun `記法が偏ったブロックをどの割合で割っても、出した文字より先を読んだ側へ入れない`() {
        // 後ろの半分だけに、画面に出ない文字を多く置く。見える文字は1文6字。
        val sentences = (0 until 40).map { i ->
            val shown = "文%03dだ。".format(i)
            if (i < 20) shown else listOf("**$shown**", "[$shown](https://example.org/${"x".repeat(80)})", "[[${"長い名前".repeat(20)}|$shown]]", "`$shown`")[i % 4]
        }
        val bodies = mapOf(
            "段落" to sentences.joinToString(""),
            "リスト" to sentences.joinToString("\n") { "- $it" },
            "番号" to sentences.mapIndexed { i, text -> "${i + 1}. $text" }.joinToString("\n"),
            "引用" to sentences.joinToString("\n") { "> $it" },
            "コールアウト" to "> [!note] 題\n" + sentences.joinToString("\n") { "> - $it" },
            // セルの中の `|` は列の区切りに読まれるので、表には別名つきのリンクを置かない。
            "表" to "| 甲 | 乙 |\n|---|---|\n" + sentences.map { it.substringAfter('|').removeSuffix("]]") }.chunked(2).joinToString("\n") { "| ${it[0]} | ${it[1]} |" }
        )
        bodies.forEach { (kind, body) ->
            val model = buildNoteSectionModel(body)
            assertEquals("[$kind] 1つのブロックになっていない", 1, model.blocks.size)
            (1 until READING_FRACTION_STEPS).forEach { step ->
                val fraction = step / READING_FRACTION_STEPS.toFloat()
                val before = model.passageAround(ReadFrontier(0, fraction), 100_000).before
                val read = sentences.indices.count { before.contains("文%03dだ。".format(it)) }
                // 見える文字は、文の6字と、部品の区切りの1字。題と表の見出しは手前にあるので、その分だけ少なくなる。
                assertTrue("[$kind] $step/20 で ${read}文を読んだ側へ入れた", read <= sentences.size * fraction + 0.001f)
                assertTrue("[$kind] $step/20 で ${read}文しか読んだ側に無い", read >= sentences.size * fraction - 2)
            }
        }
    }

    /** 引用の中のコードは、書き戻すと行ごとに `> ` が付く。後ろに同じ行を持つコードがあっても、間の段落を飛び越えない。 */
    @Test
    fun `引用の中のコードの途中まで出したら、後ろの段落を読んだ側へ入れない`() {
        fun quote(lastCodeLine: String) = buildNoteSectionModel(
            listOf(
                "```", "a".repeat(99), "> " + "b".repeat(100), "```", "",
                "未読だ。" + "い".repeat(195), "",
                "```", lastCodeLine, "b".repeat(100), "```"
            ).joinToString("\n") { "> $it".trimEnd() }
        )
        val passages = listOf("a", "c").map { quote(it.repeat(99)).passageAround(ReadFrontier(0, 0.25f), 1_200) }

        passages.forEach { passage ->
            assertFalse("未表示の段落が読んだ側にある", passage.before.contains("未読だ。"))
            assertTrue("未表示の段落が後ろ側に無い", passage.after.contains("未読だ。"))
            assertTrue("出したコードの1行目が読んだ側に無い", passage.before.contains("a".repeat(99)))
        }
        assertEquals("後ろのコードの中身で割る位置が変わる", passages[0].before, passages[1].before)
        assertEquals("", quote("a".repeat(99)).passageAround(ReadFrontier(0, 1f), 1_200).after)
    }

    /** 見出しより多いセルは画面に出ない。次の行と同じ文字があっても、そこで割ると、出していないリンクの断片を AI へ渡す。 */
    @Test
    fun `見出しより多いセルの中身で、割る位置が変わらない`() {
        val left = "う".repeat(200)
        val right = "え".repeat(200)
        val link = "[$left$right](https://example.org/)"
        // 手前の行のセルが `-` か空だと、区切りの行の中に見つかる。
        listOf("あ" to "い", "-" to "-", "" to "").forEach { (first, second) ->
            listOf("", "> ").forEach { prefix ->
                fun table(extra: String) = buildNoteSectionModel(
                    listOf("| 甲 | 乙 |", "|---|---|", "| $first | $second | $extra |", "| $left | $right |").joinToString("\n") { prefix + it }
                )
                (1 until READING_FRACTION_STEPS).forEach { step ->
                    val frontier = ReadFrontier(0, step / READING_FRACTION_STEPS.toFloat())
                    assertEquals(
                        "[$prefix$first|$second] $step/20",
                        table("x").passageAround(frontier, 100_000).before,
                        table(link).passageAround(frontier, 100_000).before.replace(link, "x")
                    )
                }
                assertEquals("[$prefix$first|$second] 全部出したのに後ろ側が残る", "", table(link).passageAround(ReadFrontier(0, 1f), 100_000).after)
            }
        }
    }

    /** リンク先は画面に出ない。その中の `?` を文の終わりとみなすと、壊れた記法と未表示のリンク先を AI へ渡す。 */
    @Test
    fun `次に出るのがリンクなら、リンクの途中で割らず丸ごと後ろ側へ残す`() {
        val read = "あ".repeat(100)
        listOf("[[秘密の未読情報?abc|い]]", "[[秘密の未読情報!abc|い]]", "[[a|b|い]]", "[い](https://example.org/?q=1)", "**[い](https://example.org/?q=1)**").forEach { link ->
            val passage = buildNoteSectionModel(read + link + "う".repeat(99)).passageAround(ReadFrontier(0, 0.5f), 1_200)

            assertEquals("[$link] 読んだ側", read, passage.before)
            assertTrue("[$link] リンクが後ろ側の頭に無い", passage.after.startsWith(link))
        }
        val ended = buildNoteSectionModel("あ".repeat(99) + "。" + "[[秘密?abc|い]]" + "う".repeat(99))
        assertEquals("あ".repeat(99) + "。", ended.passageAround(ReadFrontier(0, 0.5f), 1_200).before)
    }

    /** 割る位置は文の区切りまで手前へ寄せる。読んでいない文の書き出しを読んだ側へ入れない。 */
    @Test
    fun `割る位置は文の区切りまで手前へ寄せる`() {
        val passage = longParagraph.passageAround(ReadFrontier(0, 0.1f), 1_200)

        assertTrue(passage.before.endsWith("。"))
    }

    @Test
    fun `長いコードとリストも、途中までなら全部を読んだ側へ入れない`() {
        listOf(
            "```\n" + (1..200).joinToString("\n") { "コード行%03d".format(it) } + "\n```",
            (1..200).joinToString("\n") { "- 項目%03d".format(it) }
        ).forEach { body ->
            val model = buildNoteSectionModel(body)
            val passage = model.passageAround(model.readFrontier(null, 10)!!, 1_200)
            val last = if (body.startsWith("```")) "コード行200" else "項目200"

            assertFalse("[$last] 途中までなのに末尾を読んだ側へ入れた", passage.before.contains(last))
            assertTrue("[$last] 後ろ側が空", passage.after.isNotEmpty())
        }
    }

    /** 画像・見出しは割れない。全部見えたときだけ読んだ側へ入れる。 */
    @Test
    fun `割れないブロックは途中なら読んでいない側へ入れる`() {
        val model = buildNoteSectionModel("前の段落。\n\n![](a.png)\n\n後の段落。")
        val passage = model.passageAround(ReadFrontier(1, 0.5f), 1_200)

        assertTrue(passage.before.endsWith("前の段落。"))
        assertTrue(passage.after.startsWith("![](a.png)"))
    }

    @Test
    fun `境目を持ったまま前後を切り出す`() {
        val passage = plain.passageAround(ReadFrontier(4, 1f), targetLength = 1_200)

        assertTrue(passage.before.endsWith("段落4の本文。"))
        assertTrue(passage.after.startsWith("段落5の本文。"))
        assertTrue("読み進めたブロックを後ろ側へ入れない", !passage.after.contains("段落4"))
    }

    @Test
    fun `前後を合わせて目標の長さに収める`() {
        val long = buildNoteSectionModel((0 until 200).joinToString("\n\n") { "段落${it}の本文。".repeat(5) })
        val passage = long.passageAround(ReadFrontier(100, 1f), targetLength = 1_200)

        assertTrue(passage.before.length + passage.after.length <= 1_200)
        assertTrue("前が半分より大きく削られている", passage.before.length >= 550)
        assertTrue("後ろが半分より大きく削られている", passage.after.length >= 550)
    }

    @Test
    fun `先頭で読み止めたときは余りを後ろへ回す`() {
        val long = buildNoteSectionModel((0 until 200).joinToString("\n\n") { "段落${it}の本文。".repeat(5) })
        val passage = long.passageAround(ReadFrontier(0, 1f), targetLength = 1_200)

        assertTrue(passage.before.length < 100)
        assertTrue(passage.before.length + passage.after.length > 1_100)
    }

    @Test
    fun `末尾のブロックでは後ろが空になり、余りを前へ回す`() {
        val long = buildNoteSectionModel((0 until 200).joinToString("\n\n") { "段落${it}の本文。".repeat(5) })
        val passage = long.passageAround(ReadFrontier(199, 1f), targetLength = 1_200)

        assertEquals("", passage.after)
        assertTrue(passage.before.length > 1_100)
    }

    /** 1ブロックが長くても、削るのは境目から遠い側。境目の近くが残る。 */
    @Test
    fun `長いブロックは境目から遠い側を削る`() {
        val model = buildNoteSectionModel("冒頭。" + "あ".repeat(5_000) + "境目の直前。\n\n直後の段落。" + "い".repeat(5_000))
        val passage = model.passageAround(ReadFrontier(0, 1f), targetLength = 1_200)

        assertTrue(passage.before.endsWith("境目の直前。"))
        assertTrue(passage.after.startsWith("直後の段落。"))
        assertTrue(passage.before.length + passage.after.length <= 1_200)
    }

    // ── 続きから読むの送り先 ─────────────────────────────────────────────

    @Test
    fun `節の見出しが近ければ見出しへ送る`() {
        val model = headedModel()
        // ブロック: 0導入 1導入1 2本論 3本論1 4本論2 ...
        assertEquals(2, model.resumeBlockFor(frontierBlock = 4))
    }

    @Test
    fun `節の見出しが遠ければ1ブロック手前へ送る`() {
        val model = headedModel()
        // 見出し（2）から本論9（11）までは離れすぎている。
        assertEquals(10, model.resumeBlockFor(frontierBlock = 11))
    }

    @Test
    fun `見出しが無ければ1ブロック手前へ送り、先頭より前へは送らない`() {
        assertEquals(6, plain.resumeBlockFor(frontierBlock = 7))
        assertEquals(0, plain.resumeBlockFor(frontierBlock = 0))
    }

    /** 前半・中盤・終盤に固有の文を置いた長い1段落（1ブロック）。 */
    private val longParagraph = buildNoteSectionModel(LONG_TEXT)

    private fun headedModel(): NoteSectionModel = buildNoteSectionModel(
        "# 導入\n導入1\n\n# 本論\n" + (1..9).joinToString("\n\n") { "本論$it" } + "\n\n# まとめ\nまとめ1"
    )
}
