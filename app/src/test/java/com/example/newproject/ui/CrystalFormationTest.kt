package com.example.newproject.ui

import com.example.newproject.model.Crystal
import com.example.newproject.model.CrystalSource
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 結晶ができた瞬間の時間割と、どの宝石を動かすか（→ `docs/dev/features/crystal_gallery.md` §5.8・§10）。 */
class CrystalFormationTest {

    // ── どの宝石を動かすか ────────────────────────────────────────────────────

    @Test
    fun `できたばかりで表示範囲に収まった宝石だけを動かす`() {
        val gems = listOf(span("new.json", 10), span("old.json", 10), span("below.json", 900))

        assertEquals(listOf("new.json"), toStart(setOf("new.json", "below.json"), gems))
        assertEquals("できたばかりが無ければ何も動かさない", emptyList<String>(), toStart(emptySet(), gems))
    }

    /** 端がかかっただけで始めると、一度きりの動きを見せずに終える。 */
    @Test
    fun `描画領域の一部だけが見えている間は始めない`() {
        val justFormed = setOf("a.json")

        assertEquals(emptyList<String>(), toStart(justFormed, listOf(span("a.json", VIEWPORT - 1))))
        assertEquals(emptyList<String>(), toStart(justFormed, listOf(span("a.json", VIEWPORT - GEM_HEIGHT + 1))))
        assertEquals(emptyList<String>(), toStart(justFormed, listOf(span("a.json", -1))))
        assertEquals(listOf("a.json"), toStart(justFormed, listOf(span("a.json", VIEWPORT - GEM_HEIGHT))))
        assertEquals(listOf("a.json"), toStart(justFormed, listOf(span("a.json", 0))))
    }

    @Test
    fun `同時に見えたできたばかりの宝石は全部動かす`() {
        val gems = listOf(span("a.json", 10), span("b.json", 10), span("c.json", 90))

        assertEquals(listOf("a.json", "b.json", "c.json"), toStart(setOf("a.json", "b.json", "c.json"), gems))
    }

    /** 印が消えるのは窓口から状態が戻った後なので、それまでの間に表示範囲を出入りしても2回始めない。 */
    @Test
    fun `始めた宝石は、印が残っていても表示範囲を出入りしても始め直さない`() {
        val justFormed = setOf("a.json")
        val player = CrystalFormationPlayer()
        var starts = 0
        listOf(10, 900, 10, -200, 10).forEach { top ->
            val names = toStart(justFormed, listOf(span("a.json", top)), player.started)
            starts += names.size
            player.start(names)
        }

        assertEquals(1, starts)
    }

    /** 先読みで組まれただけの段は、見えている項目に現れない。現れない段からは宝石の領域を作らない。 */
    @Test
    fun `見えている段の宝石だけが領域を持つ`() {
        val items = crystalShelf(crystals(5), columns = 2, opened = null, zone = ZoneOffset.UTC)
        val rows = items.filterIsInstance<CrystalShelfItem.Row>()
        assertEquals(3, rows.size)

        val visible = listOf(CrystalVisibleItem(items[1].key, 40), CrystalVisibleItem(rows[0].key, 100), CrystalVisibleItem(rows[1].key, 176))
        val spans = crystalGemSpans(items, visible, gemTop = 8, gemHeight = GEM_HEIGHT)

        assertEquals(
            rows[0].crystals.map { CrystalGemSpan(it.fileName, 108, 108 + GEM_HEIGHT) } +
                rows[1].crystals.map { CrystalGemSpan(it.fileName, 184, 184 + GEM_HEIGHT) },
            spans
        )
    }

    /**
     * 保存の完了と、宝石が表示範囲に入る瞬間が重なる順序。並びが先に新しくなり、測り直しはその後に届くので、
     * 測り直す前の表示範囲では始めず、届いたところで1回だけ始める。
     */
    @Test
    fun `一覧へ足されたのと同じフレームでは、測り直した後に1回だけ始める`() {
        val before = crystalShelf(crystals(3).drop(1), columns = 6, opened = null, zone = ZoneOffset.UTC)
        val after = crystalShelf(crystals(3), columns = 6, opened = null, zone = ZoneOffset.UTC)
        val newest = crystals(3).first().fileName
        val player = CrystalFormationPlayer()

        fun step(measured: List<CrystalShelfItem>): List<String> {
            val visible = measured.mapIndexed { i, item -> CrystalVisibleItem(item.key, i * 80) }
            val names = toStart(setOf(newest), crystalGemSpans(after, visible, gemTop = 8, gemHeight = GEM_HEIGHT), player.started)
            player.start(names)
            return names
        }

        assertEquals(emptyList<String>(), step(before))
        assertEquals(listOf(newest), step(after))
        assertEquals(emptyList<String>(), step(after))
    }

    // ── 進行 ──────────────────────────────────────────────────────────────────

    @Test
    fun `始めてから最初のフレームを0として進み、長さを過ぎたら終わる`() {
        val player = CrystalFormationPlayer()
        player.start(listOf("a.json"))
        assertEquals(0f, player.progressOf("a.json"), 0f)

        player.advanceToFrame(seconds(100f))
        assertEquals("一覧を開いてからの時間を数えた", 0f, player.progressOf("a.json"), 0f)
        player.advanceToFrame(seconds(100f + CRYSTAL_FORMATION_SECONDS / 2))
        assertEquals(0.5f, player.progressOf("a.json"), 0.001f)
        assertEquals(setOf("a.json"), player.playing)

        player.advanceToFrame(seconds(100f + CRYSTAL_FORMATION_SECONDS + 0.01f))
        assertTrue(player.playing.isEmpty())
        assertEquals(setOf("a.json"), player.started)
    }

    /** 後から表示範囲に入った宝石は自分の0から始まり、先の宝石の終わりに巻き込まれない。 */
    @Test
    fun `遅れて始めた宝石は、それぞれの長さで動く`() {
        val player = CrystalFormationPlayer()
        player.start(listOf("a.json"))
        player.advanceToFrame(seconds(1f))
        player.advanceToFrame(seconds(2.2f))
        player.start(listOf("b.json"))
        player.advanceToFrame(seconds(2.2f))

        player.advanceToFrame(seconds(3.5f))
        assertEquals(setOf("b.json"), player.playing)
        assertEquals(1.3f / CRYSTAL_FORMATION_SECONDS, player.progressOf("b.json"), 0.001f)

        player.advanceToFrame(seconds(4.7f))
        assertTrue(player.playing.isEmpty())
    }

    @Test
    fun `同じ宝石を2回始めても、動くのは1回`() {
        val player = CrystalFormationPlayer()
        player.start(listOf("a.json"))
        player.advanceToFrame(seconds(1f))
        player.advanceToFrame(seconds(5f))

        player.start(listOf("a.json"))

        assertTrue(player.playing.isEmpty())
    }

    // ── 宝石の見せ方 ──────────────────────────────────────────────────────────

    /** 収まった姿で出してから動かすと、宝石が一度消えてから形になる。 */
    @Test
    fun `動く前は何も描かず、動いた後は印が残っていても収まった姿になる`() {
        val player = CrystalFormationPlayer()
        val stage = CrystalFormationStage(player, setOf("a.json")) { true }

        assertTrue(stage.isForming("a.json"))
        assertEquals(crystalFormationFrame(0f), stage.frameOf("a.json"))
        assertFalse("できたばかりでない宝石を隠した", stage.isForming("old.json"))
        assertNull(stage.frameOf("old.json"))

        player.start(listOf("a.json"))
        player.advanceToFrame(seconds(1f))
        player.advanceToFrame(seconds(2.2f))
        assertTrue(stage.isForming("a.json"))
        assertEquals(crystalFormationFrame(0.5f).leftShard.alpha, stage.frameOf("a.json")!!.leftShard.alpha, 0.001f)

        player.advanceToFrame(seconds(4f))
        assertFalse(stage.isForming("a.json"))
        assertNull(stage.frameOf("a.json"))
    }

    /** 印は始めた時点で消えるので、走っている間は印が無くても動き続ける。 */
    @Test
    fun `印が消えた後も、走り終わるまでは動いている`() {
        val player = CrystalFormationPlayer()
        player.start(listOf("a.json"))
        player.advanceToFrame(seconds(1f))
        player.advanceToFrame(seconds(1.5f))
        val stage = CrystalFormationStage(player, justFormed = emptySet()) { true }

        assertTrue(stage.isForming("a.json"))
        assertNotNull(stage.frameOf("a.json"))
    }

    @Test
    fun `アニメーションが無効なら、動く前も途中も収まった姿で、見せたことにはなる`() {
        val player = CrystalFormationPlayer()
        val stage = CrystalFormationStage(player, setOf("a.json", "b.json")) { false }
        assertNull("動かさないのに宝石を隠した", stage.frameOf("a.json"))

        player.showSettled(listOf("a.json"))
        assertTrue(player.playing.isEmpty())
        assertFalse(stage.isForming("a.json"))

        player.start(listOf("b.json"))
        player.advanceToFrame(seconds(1f))
        assertNull("途中で無効になったのに動かし続けた", stage.frameOf("b.json"))
    }

    // ── 時間割 ────────────────────────────────────────────────────────────────

    @Test
    fun `始まりは何も描かず、終わりは静止した宝石と同じ`() {
        val start = crystalFormationFrame(0f)
        assertFalse(start.joined)
        listOf(start.leftShard.alpha, start.rightShard.alpha, start.ringAlpha, start.lightAlpha, start.seamAlpha, start.starAlpha)
            .forEach { assertEquals(0f, it, 0f) }

        val end = crystalFormationFrame(1f)
        assertTrue(end.joined)
        listOf(end.gemScale, end.lightAlpha, end.ownLightAlpha).forEach { assertEquals(1f, it, 0.0001f) }
        listOf(end.ringAlpha, end.seamAlpha, end.starAlpha).forEach { assertEquals(0f, it, 0.0001f) }
        assertNull(end.sweep)
    }

    @Test
    fun `欠片は左右から回りながら寄る`() {
        val early = crystalFormationFrame(0.05f)
        assertTrue(early.leftShard.offsetX < -10f && early.rightShard.offsetX > 10f)
        assertTrue(early.leftShard.degrees < 0f && early.rightShard.degrees > 0f)
    }

    /** 宝石が途切れるか跳ぶと、できたばかりの結晶が一度消えて別の宝石が出直したように見える。 */
    @Test
    fun `欠片が重なった形のまま宝石へ入れ替わり、途切れも跳びもしない`() {
        val before = crystalFormationFrame(CRYSTAL_FORMATION_JOIN - 0.0005f)
        assertFalse(before.joined)
        listOf(before.leftShard, before.rightShard).forEach { shard ->
            assertEquals(1f, shard.alpha, 0f)
            listOf(shard.offsetX, shard.offsetY, shard.degrees).forEach { assertEquals(0f, it, 0.05f) }
        }

        val after = crystalFormationFrame(CRYSTAL_FORMATION_JOIN)
        assertTrue(after.joined)
        assertEquals(1f, after.gemScale, 0.0001f)
        steps().filter { it >= CRYSTAL_FORMATION_JOIN }.forEach { assertTrue("$it", crystalFormationFrame(it).joined) }
    }

    @Test
    fun `宝石は合わさった後に少し膨らんで、74パーセントで収まる`() {
        val scales = steps().filter { it >= CRYSTAL_FORMATION_JOIN }.map { it to crystalFormationFrame(it).gemScale }
        assertEquals(1.12f, scales.maxOf { it.second }, 0.0001f)
        assertTrue("元の大きさより縮んだ", scales.all { it.second >= 0.9999f })
        scales.filter { it.first >= 0.74f }.forEach { assertEquals("${it.first}", 1f, it.second, 0.0001f) }
    }

    @Test
    fun `継ぎ目の光、星、光の筋の順に光る`() {
        fun peak(value: (CrystalFormationFrame) -> Float) = steps().maxBy { value(crystalFormationFrame(it)) }
        val seam = peak { it.seamAlpha }
        val star = peak { it.starAlpha }
        val sweeping = steps().filter { crystalFormationFrame(it).sweep != null }

        assertEquals(0.57f, seam, 0.006f)
        assertEquals(0.80f, star, 0.006f)
        assertTrue(seam < sweeping.first() && star < sweeping.average() && sweeping.last() < 1f)
        val progress = sweeping.map { crystalFormationFrame(it).sweep!!.progress }
        assertTrue("光の筋が戻った", progress.zipWithNext().all { (a, b) -> b > a })
    }

    @Test
    fun `輪は広がり続け、広がりきったところで消える`() {
        val scales = steps().filter { it >= 0.50f }.map { crystalFormationFrame(it).ringScale }
        assertTrue(scales.zipWithNext().all { (a, b) -> b >= a })
        assertEquals(CRYSTAL_FORMATION_RING_MAX_SCALE, scales.last(), 0.0001f)
    }

    // ── 置き場所 ──────────────────────────────────────────────────────────────

    /** 描く側が切るのは左右だけ。上下は寸法に任せているので、月の最初の段でも見出しより上へ出ない。 */
    @Test
    fun `輪は月の見出しの高さより上へ出ない`() {
        val aboveRow = CRYSTAL_FORMATION_RING_REACH - gemCenterY

        assertTrue("段の上へ ${aboveRow}dp 出る", aboveRow <= CRYSTAL_MONTH_HEADING_MIN_DP)
    }

    /** 月の最後の段でも、ケースの下端より下へ出ない。 */
    @Test
    fun `輪は月の最後の段の高さより下へ出ない`() {
        val reach = gemCenterY + CRYSTAL_FORMATION_RING_REACH

        assertTrue("段の上端から ${reach}dp 届く", reach <= CRYSTAL_SHELF_CELL_MIN_DP + CRYSTAL_CASE_BOTTOM_PADDING_DP)
    }

    /** 段の上端から宝石の中心まで（dp）。 */
    private val gemCenterY =
        CRYSTAL_GEM_TOP_PADDING_DP + CRYSTAL_FORMATION_GEM_WIDTH * CRYSTAL_GEM_HEIGHT / CRYSTAL_GEM_WIDTH / 2

    @Test
    fun `宝石の中心は、余白と間を除いた幅を等分した枠の中央`() {
        assertEquals(listOf(50f, 132f, 214f, 296f), (0 until 4).map { centerX(it, columns = 4, rtl = false) })
        assertEquals(173f, centerX(0, columns = 1, rtl = false), 0f)
    }

    @Test
    fun `右から左の並びでは、先頭の宝石の中心が右端の枠になる`() {
        assertEquals(listOf(296f, 214f, 132f, 50f), (0 until 4).map { centerX(it, columns = 4, rtl = true) })
        assertEquals(173f, centerX(0, columns = 1, rtl = true), 0f)
    }

    private fun centerX(index: Int, columns: Int, rtl: Boolean): Float =
        crystalGemCenterX(index, columns, rowWidth = 346f, innerPadding = 10f, gap = 2f, rtl = rtl)

    private fun steps() = (0..200).map { it / 200f }

    private fun seconds(value: Float) = (value * 1_000_000_000.0).toLong()

    private fun span(fileName: String, top: Int) = CrystalGemSpan(fileName, top, top + GEM_HEIGHT)

    private fun toStart(justFormed: Set<String>, gems: List<CrystalGemSpan>, started: Set<String> = emptySet()) =
        crystalFormationsToStart(justFormed, started, gems, viewportTop = 0, viewportBottom = VIEWPORT)

    /** 新しい順。同じ月の、1日ずつ前の結晶。 */
    private fun crystals(count: Int): List<Crystal> = (0 until count).map { i ->
        Crystal(
            createdAt = Instant.parse("2026-12-%02dT12:00:00Z".format(20 - i)).toEpochMilli(),
            sentence = "結晶の1文。",
            sources = listOf(CrystalSource("a.md", "a", "断片")),
            fileName = "$i.json"
        )
    }

    private companion object {
        const val VIEWPORT = 600
        const val GEM_HEIGHT = 36
    }
}
