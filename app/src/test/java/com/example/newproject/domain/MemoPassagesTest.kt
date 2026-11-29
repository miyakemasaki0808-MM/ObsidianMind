package com.example.newproject.domain

import com.example.newproject.domain.markdown.buildNoteSectionModel
import com.example.newproject.model.MemoPassage
import com.example.newproject.model.QuoteContext
import com.example.newproject.model.ReadingTraceLimits
import com.example.newproject.model.SectionRef
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 引用と控えた位置の整え方・引用元の決め方・照らし直し（→ features/margin_quote.md §5.2・§5.4・§5.5・§10）。
 *
 * **不確かなものを確定として扱わない**ことを、同じ文が2度ある本文・元の段落を消した本文・前後を控えていない引用で確かめる。
 */
class MemoPassagesTest {

    private val conditionA = "結論として、この方法は有効である。ただし条件Aでは使わない。"
    private val conditionB = "結論として、この方法は有効である。ただし条件Bでは使わない。"
    private val quote = "この方法は有効である。"

    private fun indexOf(content: String): Pair<PassageIndex, HeadingIndex> {
        val model = buildNoteSectionModel(content)
        return buildPassageIndex(model) to model.headingIndex
    }

    private fun blockOf(index: PassageIndex, text: String): Int = index.texts.indexOfFirst { it == text }

    /** 引用を付けたときと同じ取り方で、[block] から控える。 */
    private fun quotedFrom(index: PassageIndex, block: Int, text: String = quote): MemoPassage.Quoted {
        val source = resolveQuoteAt(text, block, index) as QuoteSource.Resolved
        return MemoPassage.Quoted(text, source.context, truncated = false)
    }

    // ── 引用を整える ───────────────────────────────────────────────────────

    @Test
    fun `引用は制御文字を落として前後の空白を削る`() {
        assertEquals(ComposedQuote("一節\n次の行", cut = ""), composeQuote("  一節\u0001\n次の行\u0007  "))
        assertNull(composeQuote(" \n\t "))
    }

    @Test
    fun `上限を超えた引用は切れる部分を返し、文字の途中では切らない`() {
        val limit = ReadingTraceLimits.MAX_QUOTE_BYTES
        val composed = composeQuote("あ".repeat(limit / 3) + "😀" + "続き")!!

        assertTrue("上限を超えた", composed.text.toByteArray(Charsets.UTF_8).size <= limit)
        assertEquals("あ".repeat(limit / 3), composed.text)
        assertEquals("😀続き", composed.cut)
        assertTrue(composed.truncated)
        assertEquals(false, composeQuote("短い一節")!!.truncated)
    }

    @Test
    fun `末尾からの切り方も絵文字を割らない`() {
        assertEquals("😀", takeLastUtf8Bytes("あ😀", 5))
        assertEquals("", takeLastUtf8Bytes("😀", 3))
        assertEquals("あ", takeFirstUtf8Bytes("あ😀", 5))
    }

    @Test
    fun `照らし直しの鍵は最初の行を整えたもの`() {
        assertEquals("最初の 行", quoteKey("\n  最初の\t 行\n二つ目"))
        assertEquals("", quoteKey(" \n "))
    }

    // ── 引用元を決める（付けるとき）──────────────────────────────────────

    @Test
    fun `選んだ位置があればそのブロックの前後を控える`() {
        val (index, _) = indexOf("$conditionA\n\n$conditionB")
        val b = blockOf(index, conditionB)

        val source = quoteSourceFor(quote, selectedBlock = b, index = index)

        // 後ろの文字は32バイト（日本語で10字）まで。
        assertEquals(QuoteSource.Resolved(b, QuoteContext("結論として、", "ただし条件Bでは使わな")), source)
    }

    @Test
    fun `前後の文字は各32バイトまでで、ブロックの端では空`() {
        val long = "あ".repeat(20) + quote + "い".repeat(20)
        val (index, _) = indexOf("$long\n\n$quote")

        val inner = (resolveQuoteAt(quote, blockOf(index, long), index) as QuoteSource.Resolved).context
        val whole = (resolveQuoteAt(quote, blockOf(index, quote), index) as QuoteSource.Resolved).context

        assertEquals(QuoteContext("あ".repeat(10), "い".repeat(10)), inner)
        assertEquals(QuoteContext("", ""), whole)
    }

    /** **見えている範囲の一意を根拠にしない。** 位置が取れなければ本文の全体で数える（→ 判断11）。 */
    @Test
    fun `位置が取れず本文に同じ一節が2か所あれば付ける場で選んでもらう`() {
        val (index, _) = indexOf("$conditionA\n\n$conditionB")

        val source = quoteSourceFor(quote, selectedBlock = null, index = index)

        assertEquals(QuoteSource.Ambiguous(listOf(blockOf(index, conditionA), blockOf(index, conditionB))), source)
    }

    @Test
    fun `位置が取れなくても本文の全体で1か所なら補う`() {
        val (index, _) = indexOf("$conditionA\n\nほかの段落")

        assertEquals(
            QuoteSource.Resolved(blockOf(index, conditionA), QuoteContext("結論として、", "ただし条件Aでは使わな")),
            quoteSourceFor(quote, selectedBlock = null, index = index)
        )
    }

    @Test
    fun `本文に無い引用は引用元を決めない`() {
        val (index, _) = indexOf("ほかの段落")

        assertEquals(QuoteSource.Unresolved, quoteSourceFor(quote, selectedBlock = null, index = index))
    }

    /** 選択の文字の形が本文と合わず、選んだブロックに鍵が無いときは、本文の全体で数え直す。 */
    @Test
    fun `選んだブロックに鍵が無ければ本文の全体で数え直す`() {
        val (index, _) = indexOf("$conditionA\n\nほかの段落")

        val source = quoteSourceFor(quote, selectedBlock = blockOf(index, "ほかの段落"), index = index)

        assertEquals(blockOf(index, conditionA), (source as QuoteSource.Resolved).block)
    }

    // ── 照らし直す ─────────────────────────────────────────────────────────

    @Test
    fun `後ろの段落から引いた引用は後ろへ戻る`() {
        val (index, headings) = indexOf("## 節\n\n$conditionA\n\n$conditionB")
        val b = blockOf(index, conditionB)

        val location = locatePassage(quotedFrom(index, b), "節", index, headings)

        assertEquals(PassageLocation.Located(b, SectionRef("節")), location)
    }

    /** **前の文字だけが合う候補を、元の場所と確定しない**（元の段落が消えたのか書き換わったのかは区別できない）。 */
    @Test
    fun `元の段落を消すと前の文字だけが合う段落を確定しない`() {
        val (before, _) = indexOf("## 節\n\n$conditionA\n\n$conditionB")
        val passage = quotedFrom(before, blockOf(before, conditionB))
        val (after, headings) = indexOf("## 節\n\n$conditionA")

        val location = locatePassage(passage, "節", after, headings)

        assertEquals(PassageLocation.Uncertain(listOf(blockOf(after, conditionA))), location)
    }

    @Test
    fun `後ろの文字だけが共通の場合も確定しない`() {
        val a = "前置きA。この方法は有効である。ただし例外がある。"
        val b = "前置きB。この方法は有効である。ただし例外がある。"
        val (before, _) = indexOf("$a\n\n$b")
        val passage = quotedFrom(before, blockOf(before, b))
        val (after, headings) = indexOf(a)

        assertEquals(PassageLocation.Uncertain(listOf(0)), locatePassage(passage, null, after, headings))
    }

    @Test
    fun `前後とも合う候補が2つあれば特定できない`() {
        val (index, headings) = indexOf("## 節\n\n$conditionA\n\n## 節\n\n$conditionA")
        val first = index.texts.indexOf(conditionA)
        val second = index.texts.lastIndexOf(conditionA)

        val location = locatePassage(quotedFrom(index, first), "節", index, headings)

        assertEquals(PassageLocation.Uncertain(listOf(first, second)), location)
    }

    /** 同名の見出しの中でも、前後とも合う1か所なら確定する。 */
    @Test
    fun `同名の見出しの中でも前後とも合う1か所なら確定する`() {
        val (index, headings) = indexOf("## 節\n\n$conditionA\n\n## 節\n\n$conditionB")
        val b = blockOf(index, conditionB)

        assertEquals(PassageLocation.Located(b, SectionRef("節", ordinal = 1)), locatePassage(quotedFrom(index, b), "節", index, headings))
    }

    /** **段落を丸ごと引いた引用（前後が空）と、前後を控えていない引用は、候補が1件でも結果が違う。** */
    @Test
    fun `前後を控えていない引用は候補が1件でも確定しない`() {
        val (index, headings) = indexOf("Q\n\nほかの段落")
        val wholeBlock = MemoPassage.Quoted("Q", QuoteContext("", ""), truncated = false)
        val unresolved = MemoPassage.Quoted("Q", context = null, truncated = false)

        assertEquals(PassageLocation.Located(0, SectionRef(title = null)), locatePassage(wholeBlock, null, index, headings))
        assertEquals(PassageLocation.Uncertain(listOf(0)), locatePassage(unresolved, null, index, headings))
    }

    @Test
    fun `前後を控えていない引用は候補が減っても確定せず、無くなれば見つからない`() {
        val unresolved = MemoPassage.Quoted(quote, context = null, truncated = false)
        val (two, h2) = indexOf("$conditionA\n\n$conditionB")
        val (one, h1) = indexOf(conditionA)
        val (none, h0) = indexOf("ほかの段落")

        assertEquals(PassageLocation.Uncertain(listOf(0, 1)), locatePassage(unresolved, null, two, h2))
        assertEquals(PassageLocation.Uncertain(listOf(0)), locatePassage(unresolved, null, one, h1))
        assertEquals(PassageLocation.NotFound, locatePassage(unresolved, null, none, h0))
    }

    /** 前後が空の引用は、候補の側も空（ブロックの端）のときだけ合う。 */
    @Test
    fun `前後が空の引用は段落の中ほどにある同じ文には合わない`() {
        val (index, headings) = indexOf("前置き。Q。続き。")
        val wholeBlock = MemoPassage.Quoted("Q。", QuoteContext("", ""), truncated = false)

        assertEquals(PassageLocation.Uncertain(listOf(0)), locatePassage(wholeBlock, null, index, headings))
    }

    /**
     * 段落の中の改行は、本文の画面で空白1つにつないで描かれる（`joinParagraphLines` の既定）。選んで写した文字にも空白が入る。
     * 照らし直しは太字の記号を落とした見える文字で比べ、空白と改行の並びの違いでは外れない。
     */
    @Test
    fun `段落の中の改行と太字の記号では外れない`() {
        val (index, headings) = indexOf("結論として、この**方法**は\n有効である。ただし条件Bでは使わない。")
        val passage = MemoPassage.Quoted("この方法は  有効である。", QuoteContext("結論として、", "ただし条件Bでは使わな"), truncated = false)

        assertEquals(PassageLocation.Located(0, SectionRef(title = null)), locatePassage(passage, null, index, headings))
    }

    // ── 照らし直しの文字は選択のコピーと同じ形（→ features/margin_quote.md §11）─────────

    /**
     * Compose の選択は文字の部品ごとに選んだ部分を**間に何も挟まずに**つなぐ。リストの記号と項目・引用の行・表のセルは部品が分かれるので、
     * 照らし直しの文字も描く順に何も挟まずにつなぐ。間に空白や改行を入れると、2つの部品にまたがって選んだ文字が本文に見つからない。
     */
    @Test
    fun `リストは記号と項目を描く順に何も挟まずにつなぐ`() {
        val (index, _) = indexOf("- 一つ目\n- 二つ目\n\n1. 最初\n2) 次\n\n- [ ] 未了\n- [x] 完了")

        assertEquals(listOf("•一つ目•二つ目", "1.最初2)次", "未了完了"), index.texts)
    }

    @Test
    fun `引用の行と表のセルも何も挟まずにつなぐ`() {
        val (index, _) = indexOf("> 一行目\n> 二行目\n\n| 列A | 列B |\n|---|---|\n| a1 | a2 | 余り |\n| b1 |")

        assertEquals("一行目二行目", index.texts[0])
        // 見出しの列の数にそろえて描く（多い列は描かず、足りない列は空）。
        assertEquals("列A列Ba1a2b1", index.texts[1])
    }

    /** 部品の境目をまたいで選んでも、その文字は1つのブロックの中に見つかる。 */
    @Test
    fun `リストの項目の境目をまたいで選んだ文字もそのブロックで確定する`() {
        val (index, headings) = indexOf("段落\n\n- 一つ目の項目\n- 二つ目の項目")
        val source = quoteSourceFor("項目•二つ目", selectedBlock = 1, index)

        assertTrue(source is QuoteSource.Resolved)
        assertEquals(1, (source as QuoteSource.Resolved).block)
        assertEquals(PassageLocation.Located(1, SectionRef(title = null)),
            locatePassage(MemoPassage.Quoted("項目•二つ目", source.context, truncated = false), null, index, headings))
    }

    // ── 書き始めた頃の位置 ─────────────────────────────────────────────────

    @Test
    fun `最上端が見出しなら同じ節の次の本文のブロックを控える`() {
        val (index, _) = indexOf("## 習慣\n\n意志の力に頼ると、三日で元に戻る。\n\n## 次")

        assertEquals(MemoPassage.Seen("意志の力に頼ると、三日で元に戻る。"), seenPassageAt(0, index))
    }

    @Test
    fun `同じ節に本文のブロックが無ければ控えない`() {
        val (index, _) = indexOf("## 空の節\n\n---\n\n## 次\n\n本文")

        assertNull(seenPassageAt(0, index))
    }

    @Test
    fun `最上端が節の途中の本文ならそのブロックを控え、次の節の本文へは越えない`() {
        val (index, _) = indexOf("## 習慣\n\n一つ目の段落\n\n二つ目の段落\n\n---\n\n## 次\n\n次の節の本文")

        assertEquals(MemoPassage.Seen("二つ目の段落"), seenPassageAt(2, index))
        assertNull(seenPassageAt(3, index))
        assertNull(seenPassageAt(99, index))
    }

    private class CountingReads<T>(private val inner: List<T>) : AbstractList<T>() {
        var reads = 0
        override val size: Int get() = inner.size
        override fun get(index: Int): T {
            reads++
            return inner[index]
        }
    }

    /**
     * **控えに使えないブロックが長く続いても、控えを得る処理はその区間をたどらない**（本文が止まるたびに Main で呼ばれる）。
     * 区間の先頭・途中・末尾のどこで止まっても、読むのは控えるブロックの文字だけ。続く本文が同じ節に無ければ何も読まない。
     */
    @Test
    fun `控えに使えない区間が長くても控えを得る読み取りは区間の長さに比例しない`() {
        listOf(1_000, 10_000, 100_000).forEach { run ->
            // 見出し・区切り線 run 個・同じ節の本文・次の節の見出し・区切り線 run 個（その節には本文が無い）
            val blocks = 1 + run + 1 + 1 + run
            val texts = CountingReads(List(blocks) { block -> if (block == run + 1) "続きの本文" else "" })
            val sections = CountingReads(List(blocks) { block -> if (block <= run + 1) SectionRef("習慣") else SectionRef("次") })
            val index = PassageIndex(texts = texts, sections = sections, readable = List(blocks) { block -> block == run + 1 })
            texts.reads = 0
            sections.reads = 0

            listOf(0, 1, run / 2, run).forEach { top ->
                assertEquals("区間 $run の $top で止めた", MemoPassage.Seen("続きの本文"), seenPassageAt(top, index))
            }
            listOf(run + 2, run + 3, run + 2 + run / 2, blocks - 1).forEach { top ->
                assertNull("区間 $run の次の節の $top で止めた", seenPassageAt(top, index))
            }

            assertEquals("区間 $run で文字を読んだ回数", 4, texts.reads)
            assertEquals("区間 $run で節を読んだ回数", 0, sections.reads)
        }
    }

    @Test
    fun `控える位置はブロックの頭の64バイトまで`() {
        val (index, _) = indexOf("あ".repeat(40))

        assertEquals(MemoPassage.Seen("あ".repeat(21)), seenPassageAt(0, index))
    }

    @Test
    fun `控えた位置は控えた見出しの節の中で1か所なら使う`() {
        val (index, headings) = indexOf("## 習慣\n\n同じ書き出し\n\n## 別\n\n同じ書き出し")
        val seen = MemoPassage.Seen("同じ書き出し")

        assertEquals(PassageLocation.Located(1, SectionRef("習慣")), locatePassage(seen, "習慣", index, headings))
        assertEquals(PassageLocation.Uncertain(listOf(1, 3)), locatePassage(seen, null, index, headings))
    }

    @Test
    fun `控えた見出しが無くなっても本文の全体で1か所なら使う`() {
        val (index, headings) = indexOf("## 改名した見出し\n\n意志の力に頼ると")

        assertEquals(
            PassageLocation.Located(1, SectionRef("改名した見出し")),
            locatePassage(MemoPassage.Seen("意志の力に頼ると"), "元の見出し", index, headings)
        )
    }

    /**
     * コールアウトの頭は題だけが選べる（種類の言葉と記号はノートに無い文字）。中のリスト・表・入れ子の引用も、
     * 描く部品の順に何も挟まずにつなぐ（→ docs/dev/system/markdown_rendering.md §8）。
     */
    @Test
    fun `コールアウトは題と中の部品を描く順に何も挟まずにつなぎ、種類の言葉は入れない`() {
        val (index, _) = indexOf("> [!NOTE] **まとめ**の題\n> - 項目\n>\n> | a | b |\n> |---|---|\n> | 1 | 2 |\n> > 内の\n> > 行")

        assertEquals("まとめの題•項目ab12内の行", index.texts[0])
    }

    @Test
    fun `コールアウトの中の項目から引いた引用はそのブロックで確定する`() {
        val (index, _) = indexOf("前の段落\n\n> [!tip] 演習\n> - 一つ目の項目\n> - 二つ目の項目")
        val source = quoteSourceFor("二つ目の項目", selectedBlock = 1, index)

        assertTrue(source is QuoteSource.Resolved)
        assertEquals(QuoteContext("演習•一つ目の項目•", ""), (source as QuoteSource.Resolved).context)
    }

    /** 引用の中のコードは末尾を落として描く。照らし直しの文字も落としてから次の部品へつなぐ（末尾の空白と空行、コールアウトの中でも）。 */
    @Test
    fun `引用の中のコードは描くとおり末尾を落としてから次の部品へつなぐ`() {
        listOf(
            "> ```\n> foo \n> ```\n> bar",
            "> ```\n> foo\n>\n> ```\n> bar",
            "> [!note] 題\n> ```\n> foo \n> ```\n> bar"
        ).forEach { content ->
            val (index, _) = indexOf(content)
            val source = quoteSourceFor("foobar", selectedBlock = 0, index)

            assertTrue("$content: $source", source is QuoteSource.Resolved && source.block == 0)
        }
    }

    // ── 型の部品（用語集）─────────────────────────────────────────────

    /** 用語集は点を描かない（→ features/note_typesetting.md §5.10）。選択の文字は語と説明を間に何も挟まずにつなぐ。 */
    private val glossaryNote = "---\ncssclasses: [techbook]\n---\n## 関連知識\n- **語A**: 説明Aの文\n- **語B**: 説明Bの文\n\n## 構文\n本文"

    @Test
    fun `用語集の2項目をまたいで選んだ引用は、解析し直した後も元の箇条に確定する`() {
        val (index, _) = indexOf(glossaryNote)
        val selected = "語A: 説明Aの文語B: 説明Bの文"
        val attachment = quoteAttachmentFor(selected, sourceBlock = 1, hintBlock = null, index)!!
        val quoted = attachment.quote.passage
        assertTrue("前後を控えている", quoted.context != null)
        val (reparsed, reparsedHeadings) = indexOf(glossaryNote)
        assertEquals(PassageLocation.Located(1, SectionRef("関連知識")), locatePassage(quoted, "関連知識", reparsed, reparsedHeadings))
    }

    @Test
    fun `用語集になる前に点付きで控えた引用も、今の本文で元の箇条に確定する`() {
        // 区切り2の前は点を描いていたので、選択の文字と控えた前後に点が入っている。
        val (before, _) = indexOf(glossaryNote.replace("cssclasses: [techbook]", "cssclasses: [standard]"))
        val old = quotedFrom(before, 1, "•語A: 説明Aの文•語B: 説明Bの文")
        val oneItem = quotedFrom(before, 1, "説明Aの文")
        val (index, headings) = indexOf(glossaryNote)
        assertEquals(PassageLocation.Located(1, SectionRef("関連知識")), locatePassage(old, "関連知識", index, headings))
        assertEquals(PassageLocation.Located(1, SectionRef("関連知識")), locatePassage(oneItem, "関連知識", index, headings))
    }

    /** 情報カードの行も点を描かない（→ features/note_typesetting.md §5.10 の読書ノート）。 */
    private val infoNote = "---\ncssclasses: [readingnote]\n---\n## 概要\n- 開始日：2025/05/23\n- ステータス：読書中\n\n## 要点メモ\n- 人材"

    @Test
    fun `情報カードの行は点の無い文字で照らし、前に点付きで控えた引用も照らす`() {
        val (index, headings) = indexOf(infoNote)
        val now = quotedFrom(index, 1, "開始日：2025/05/23ステータス：読書中")
        assertEquals(PassageLocation.Located(1, SectionRef("概要")), locatePassage(now, "概要", index, headings))
        val (before, _) = indexOf(infoNote.replace("cssclasses: [readingnote]", "cssclasses: [standard]"))
        val old = quotedFrom(before, 1, "•開始日：2025/05/23•ステータス：読書中")
        assertEquals(PassageLocation.Located(1, SectionRef("概要")), locatePassage(old, "概要", index, headings))
    }

    @Test
    fun `要点カードの番号は字ではないので、点も番号も無い文字で照らす`() {
        val note = "---\ncssclasses: [readingnote]\n---\n## 要点メモ\n- 人材活用\n- 仕事環境\n\n## 関連\n- 本"
        val (index, headings) = indexOf(note)
        val now = quotedFrom(index, 1, "人材活用仕事環境")
        assertEquals(PassageLocation.Located(1, SectionRef("要点メモ")), locatePassage(now, "要点メモ", index, headings))
        val (before, _) = indexOf(note.replace("cssclasses: [readingnote]", "cssclasses: [standard]"))
        val old = quotedFrom(before, 1, "•人材活用•仕事環境")
        assertEquals(PassageLocation.Located(1, SectionRef("要点メモ")), locatePassage(old, "要点メモ", index, headings))
        val related = quotedFrom(index, 3, "本")
        assertEquals("関連の札も点を持たない", "本", index.texts[3])
        assertEquals(PassageLocation.Located(3, SectionRef("関連")), locatePassage(related, "関連", index, headings))
    }

    @Test
    fun `通常の箇条は今までどおり点付きの文字で照らす`() {
        val (index, headings) = indexOf("## 手順\n- 服を出す\n- 鍵を置く")
        val quoted = quotedFrom(index, 1, "•服を出す•鍵を置く")
        assertEquals(PassageLocation.Located(1, SectionRef("手順")), locatePassage(quoted, "手順", index, headings))
    }

    @Test
    fun `前の点付きの引用が特定できないとき、候補の一覧にもその候補が出る`() {
        // 同じ用語集の節が2つ。前の版で前後を控えずに付けた点付きの引用は、今の本文で特定できない。
        val twice = "---\ncssclasses: [techbook]\n---\n## 関連知識\n- **語A**: 説明A\n- **語B**: 説明B\n\n## 関連知識\n- **語A**: 説明A\n- **語B**: 説明B\n\n## 構文\n本文"
        val (index, headings) = indexOf(twice)
        val old = MemoPassage.Quoted("•語A: 説明A•語B: 説明B", context = null, truncated = false)
        assertEquals(PassageLocation.Uncertain(listOf(1, 3)), locatePassage(old, "関連知識", index, headings))
        assertEquals(listOf(1, 3), quoteCandidates(old.text, index, savedQuote = true).map { it.block })
    }

    @Test
    fun `前の点付きの引用の前後だけが変わって候補が1つになっても、その候補を選べる`() {
        val (before, _) = indexOf(glossaryNote.replace("cssclasses: [techbook]", "cssclasses: [standard]"))
        val old = quotedFrom(before, 1, "•語A: 説明Aの文")
        val edited = glossaryNote.replace("- **語B**: 説明Bの文", "- **語C**: 書き換えた説明")
        val (index, headings) = indexOf(edited)
        assertEquals(PassageLocation.Uncertain(listOf(1)), locatePassage(old, "関連知識", index, headings))
        assertEquals(listOf(1), quoteCandidates(old.text, index, savedQuote = true).map { it.block })
    }

    @Test
    fun `新しく付ける引用は、前の文字だけで合う用語集を候補に混ぜない`() {
        // 通常の箇条と、同じ中身の用語集。点付きの文字は今は通常の箇条にだけ見える。
        val mixed = "---\ncssclasses: [techbook]\n---\n## 手順\n- **語A**: 説明A\n\n## 関連知識\n- **語A**: 説明A\n\n## 構文\n本文"
        val (index, _) = indexOf(mixed)
        val source = quoteSourceFor("•語A: 説明A", selectedBlock = null, index)
        assertTrue("今の通常の箇条に決まる: $source", source is QuoteSource.Resolved && source.block == 1)
        assertEquals(listOf(1), quoteCandidates("•語A: 説明A", index, savedQuote = false).map { it.block })
    }
}
