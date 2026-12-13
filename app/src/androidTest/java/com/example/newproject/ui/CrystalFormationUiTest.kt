package com.example.newproject.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.model.Crystal
import com.example.newproject.model.CrystalSource
import com.example.newproject.model.DocumentRef
import com.example.newproject.model.NoteField
import com.example.newproject.model.NoteFieldClassification
import com.example.newproject.model.state.CrystalLogState
import com.example.newproject.ui.screen.CrystalListScreenContent
import com.example.newproject.ui.theme.AppTheme
import java.time.OffsetDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 結晶ができた瞬間を、一覧の表示範囲に入ったところで一度だけ見せること（→ features/crystal_gallery.md §5.8）。
 * 時間割とどの宝石を動かすかの判定は JVM（`CrystalFormationTest`）が持つので、ここは実際の一覧でしか起きないこと —
 * 先読み・送り・画面の切り替え・常時の動きの時計・描かれた画素 — を見る。
 *
 * 常時の動きの時計は手で配るフレームにつなぎ、勝手に進ませない。できた瞬間はテストの時計で進む。
 */
@RunWith(AndroidJUnit4::class)
class CrystalFormationUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val frameDriver = CrystalGalleryClockUiTest.ManualFrameDriver()
    private val shown = mutableListOf<String>()
    private var crystals by mutableStateOf<List<Crystal>>(MANY)
    private var justFormed by mutableStateOf<Set<String>>(emptySet())
    private var listVisible by mutableStateOf(true)
    private var clock: CrystalGalleryClock? = null

    /** 今の一覧が参照した根拠のパス。段を組み立てると引かれるので、画面の外で先読みされたことが分かる。 */
    private val lookedUp = mutableSetOf<String>()

    // ── いつ動くか ────────────────────────────────────────────────────────────

    @Test
    fun 先読みで組まれただけの段では始めず_表示範囲に入ったときに一度だけ動き_出入りでも動き直さない() {
        // 印を消さない窓口にして、印が残っていても始め直さないことまで見る。
        setList(height = 400, clearsMark = false)
        val target = crystalBelowTheFold()
        justFormed = setOf(target.fileName)
        crystals = MANY.map { if (it.fileName == target.fileName) target.copy(sources = listOf(CrystalSource(PREFETCHED, "先読み", "断片"))) else it }
        composeRule.waitForIdle()
        lookedUp.clear()

        // 対象の段の手前で止める。送っていくと、一覧は見えている範囲の次の段を先に組む。
        scrollUntil { PREFETCHED in lookedUp }
        // 先読みで組まれた段は、画面に無くても部品としては見つかる。見つかることではなく、表示されていないことを見る。
        composeRule.onNodeWithContentDescription(description(target)).assertExists().assertIsNotDisplayed()
        assertEquals("先読みで組まれただけの段で始めた", emptyList<String>(), shown)

        list().performScrollToNode(hasContentDescription(description(target)))
        scrollBy(gemCellHeight())
        composeRule.waitForIdle()
        assertEquals(listOf(target.fileName), shown)

        repeat(2) {
            scrollBy(-list().fetchSemanticsNode().size.height * 2f)
            composeRule.onNodeWithContentDescription(description(target)).assertIsNotDisplayed()
            list().performScrollToNode(hasContentDescription(description(target)))
            scrollBy(gemCellHeight())
        }
        assertEquals("表示範囲を出入りして始め直した", listOf(target.fileName), shown)
        assertFalse(clock!!.isPaused)
    }

    /** 形になる途中で離れる。戻った一覧では、はじめから収まった姿で並び、常時の動きも止まっていない。 */
    @Test
    fun 途中で一覧を離れて戻っても_動き直さず収まった姿で出る() {
        val crystal = MANY.first()
        setList()
        composeRule.waitForIdle()
        val settled = capture(crystal)
        composeRule.mainClock.autoAdvance = false

        composeRule.runOnUiThread { justFormed = setOf(crystal.fileName) }
        repeat(5) { composeRule.mainClock.advanceTimeByFrame() }
        composeRule.mainClock.advanceTimeBy(1_000)
        assertTrue("離れる前に終わっている", clock!!.isPaused)

        composeRule.runOnUiThread { listVisible = false }
        repeat(2) { composeRule.mainClock.advanceTimeByFrame() }
        composeRule.onNodeWithContentDescription(description(crystal)).assertDoesNotExist()
        composeRule.runOnUiThread { listVisible = true }
        repeat(5) { composeRule.mainClock.advanceTimeByFrame() }

        assertEquals(listOf(crystal.fileName), shown)
        assertFalse(clock!!.isPaused)
        assertTrue("戻った後の宝石が、静止した宝石と違う", settled.sameAs(capture(crystal)))
    }

    @Test
    fun 結晶ができても額は自動では開かず_宝石を押すと1文が出る() {
        val crystal = MANY.first()
        crystals = listOf(crystal)
        setList()
        composeRule.mainClock.autoAdvance = false

        composeRule.runOnUiThread { justFormed = setOf(crystal.fileName) }
        repeat(5) { composeRule.mainClock.advanceTimeByFrame() }
        composeRule.mainClock.advanceTimeBy(1_200)
        assertEquals(listOf(crystal.fileName), shown)
        assertTrue("演出が走っていない", clock!!.isPaused)
        val sentence = composeRule.onNodeWithText(crystal.sentence)
        sentence.assertDoesNotExist()

        composeRule.mainClock.advanceTimeBy(1_400)
        assertFalse("演出が終わっていない", clock!!.isPaused)
        sentence.assertDoesNotExist()

        composeRule.mainClock.autoAdvance = true
        composeRule.onNodeWithContentDescription(description(crystal)).performClick()
        sentence.assertExists()
    }

    /** 一覧を開いている間に保存が終わると、並びと印が同時に届く。その場で1回動く。 */
    @Test
    fun 一覧を開いている間に足された結晶は_その場で一度だけ動く() {
        crystals = MANY.drop(1)
        setList()
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false

        composeRule.runOnUiThread {
            crystals = MANY
            justFormed = setOf(MANY.first().fileName)
        }
        repeat(5) { composeRule.mainClock.advanceTimeByFrame() }
        assertEquals(listOf(MANY.first().fileName), shown)
        assertTrue(clock!!.isPaused)

        composeRule.mainClock.advanceTimeBy(3_000)
        assertFalse(clock!!.isPaused)
        assertEquals(listOf(MANY.first().fileName), shown)
    }

    /**
     * 一覧へ移る切り替えのフェードの間に始めると、欠片が寄る前半が見えない。
     * 行き先の画面が切り替えの途中で `RESUMED` にならないことは、ナビゲーションのライブラリの約束で、ここが押さえる。
     */
    @Test
    fun 画面の切り替えが終わるまで始めない() {
        justFormed = setOf(MANY.first().fileName)
        lateinit var navController: NavHostController
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                navController = rememberNavController()
                NavHost(navController, startDestination = "note") {
                    composable("note") {}
                    composable("crystal_list") { Gallery(enabled = { true }) }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.mainClock.autoAdvance = false

        composeRule.runOnUiThread { navController.navigate("crystal_list") }
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.onNodeWithContentDescription(description(MANY.first())).assertExists()
        assertEquals("切り替えの途中で始めた", emptyList<String>(), shown)

        composeRule.mainClock.advanceTimeBy(600)
        assertEquals(listOf(MANY.first().fileName), shown)
    }

    /** 前面でない間は始めず、戻ったときに始める。 */
    @Test
    fun 前面に戻るまで始めない() {
        justFormed = setOf(MANY.first().fileName)
        lateinit var owner: CrystalGalleryClockUiTest.TestLifecycle
        composeRule.runOnUiThread { owner = CrystalGalleryClockUiTest.TestLifecycle(Lifecycle.State.STARTED) }
        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                AppTheme(darkTheme = false) { Gallery(enabled = { true }) }
            }
        }
        composeRule.waitForIdle()
        assertEquals(emptyList<String>(), shown)

        composeRule.runOnUiThread { owner.handle(Lifecycle.Event.ON_RESUME) }
        composeRule.waitForIdle()
        assertEquals(listOf(MANY.first().fileName), shown)
    }

    // ── 常時の動き ────────────────────────────────────────────────────────────

    @Test
    fun 走る間は常時の動きが止まり_終わると止めた位置から続く() {
        setList()
        composeRule.waitForIdle()
        composeRule.runOnUiThread {
            frameDriver.dispatch(1_000_000_000L)
            frameDriver.dispatch(3_000_000_000L)
        }
        assertEquals(2f, clock!!.seconds(), 0.0001f)
        composeRule.mainClock.autoAdvance = false

        composeRule.runOnUiThread { justFormed = setOf(MANY[0].fileName, MANY[1].fileName) }
        repeat(5) { composeRule.mainClock.advanceTimeByFrame() }
        assertEquals("見えている2つを同時に始める", setOf(MANY[0].fileName, MANY[1].fileName), shown.toSet())
        composeRule.mainClock.advanceTimeBy(2_000)
        assertTrue("2.4秒より前に続けた", clock!!.isPaused)
        assertFalse("止めている間にフレームを待った", frameDriver.hasPendingWaiter)

        composeRule.mainClock.advanceTimeBy(600)
        assertFalse(clock!!.isPaused)
        assertTrue(frameDriver.hasPendingWaiter)
        composeRule.runOnUiThread {
            frameDriver.dispatch(90_000_000_000L)
            frameDriver.dispatch(90_500_000_000L)
        }
        assertEquals("止めていた時間が加わった", 2.5f, clock!!.seconds(), 0.0001f)
    }

    // ── 描かれた画素 ──────────────────────────────────────────────────────────

    /** 動く前は宝石を出さず、終わった後は、はじめから静止していた宝石と同じ画素になる。 */
    @Test
    fun 動く前は宝石を描かず_終わると静止した宝石と同じになる() {
        val crystal = MANY.first()
        setList()
        composeRule.waitForIdle()
        val settled = capture(crystal)
        composeRule.mainClock.autoAdvance = false

        composeRule.runOnUiThread { justFormed = setOf(crystal.fileName) }
        repeat(5) { composeRule.mainClock.advanceTimeByFrame() }
        assertEquals(listOf(crystal.fileName), shown)
        val beginning = capture(crystal)
        assertTrue("動き始めに宝石が残っている", brightness(beginning.gemCenter()) < brightness(settled.gemCenter()) / 3)

        composeRule.mainClock.advanceTimeBy(3_000)
        assertTrue("終わった後の宝石が、静止した宝石と違う", settled.sameAs(capture(crystal)))
    }

    /** 宝石がまだ出ない前半に、左右の欠片が宝石の位置へ寄る。宝石が収まった後に、宝石の外を輪が広がっていく。 */
    @Test
    fun 欠片が宝石の位置へ寄り_その外を輪が広がる() = shardsAndRingFollowTheGem(LayoutDirection.Ltr)

    /** 先頭の宝石は右端に並び、左に空き枠が残る。輪と欠片が空き枠の側へ出ないことを見る。 */
    @Test
    fun 右から左の並びでも_欠片と輪は宝石の位置に出る() = shardsAndRingFollowTheGem(LayoutDirection.Rtl)

    private fun shardsAndRingFollowTheGem(direction: LayoutDirection) {
        val crystal = single("2026-12-05")
        crystals = listOf(crystal) + MANY
        setList(direction = direction)
        composeRule.waitForIdle()
        fun shot() = composeRule.onNodeWithTag(SCREEN).captureToImage().asAndroidBitmap()
        val settled = shot()
        val density = composeRule.density.density
        val cell = composeRule.onNodeWithContentDescription(description(crystal)).fetchSemanticsNode()
        val inScreen = cell.positionInRoot - composeRule.onNodeWithTag(SCREEN).fetchSemanticsNode().positionInRoot
        val centerX = (inScreen.x + cell.size.width / 2).toInt()
        val centerY = (inScreen.y + 26 * density).toInt()
        fun dp(value: Int) = (value * density).toInt()
        composeRule.mainClock.autoAdvance = false

        composeRule.runOnUiThread { justFormed = setOf(crystal.fileName) }
        repeat(5) { composeRule.mainClock.advanceTimeByFrame() }
        val beginning = shot()

        // 全体の半分より前。宝石も輪もまだ出ていないので、ここで明るいのは欠片だけ。
        composeRule.mainClock.advanceTimeBy(1_080)
        val gathered = shot()
        listOf("左" to centerX - dp(8), "右" to centerX + dp(8)).forEach { (side, x) ->
            val before = brightness(beginning.getPixel(x, centerY))
            assertTrue("${side}の欠片が無い", brightness(gathered.getPixel(x, centerY)) > before + 100)
        }

        // 宝石は収まり、欠片は消えた後。宝石の外（空き枠の側）で静止した姿と違うのは輪だけ。
        composeRule.mainClock.advanceTimeBy(700)
        val ringed = shot()
        val outside = if (direction == LayoutDirection.Ltr) centerX + dp(24)..centerX + dp(60) else centerX - dp(60)..centerX - dp(24)
        val band = centerY - dp(4)..centerY + dp(4)
        assertFalse("宝石の外に輪が無い", same(settled, ringed, outside, band))
        assertTrue("宝石がまだ収まっていない", same(settled, ringed, centerX - dp(4)..centerX + dp(4), band))
    }

    /**
     * 輪は宝石の枠より大きく広がる。1段だけの月の左端の宝石で、凡例・隣の月・ケースの左の画素が動かないことを見る。
     * 幅は、宝石の枠がいちばん狭く、輪が左へいちばん出る値にする。
     */
    @Test
    fun 輪は月のケースの外へ出ない() {
        val crystal = single("2026-12-05")
        crystals = listOf(crystal) + MANY
        setList(width = 366)
        composeRule.waitForIdle()
        fun shot() = composeRule.onNodeWithTag(SCREEN).captureToImage().asAndroidBitmap()
        val settled = shot()
        val screenTop = composeRule.onNodeWithTag(SCREEN).fetchSemanticsNode().positionInRoot.y
        val caseLeft = (list().fetchSemanticsNode().positionInRoot.x - composeRule.onNodeWithTag(SCREEN).fetchSemanticsNode().positionInRoot.x).toInt()
        assertTrue("ケースの左に余白が無い", caseLeft > 0)
        fun topOf(text: String) = composeRule.onNodeWithText(text).fetchSemanticsNode().positionInRoot.y - screenTop
        val density = composeRule.density.density
        // 見出しの文字の上端から余白 12dp を戻したところが、ケースの上端。
        val caseTop = (topOf(crystalMonthLabel(java.time.YearMonth.of(2026, 12), 1)) - 12 * density).toInt()
        val nextCaseTop = (topOf(crystalMonthLabel(java.time.YearMonth.of(2026, 10), 31)) - 12 * density).toInt()
        val caseBottom = nextCaseTop - (16 * density).toInt()
        composeRule.mainClock.autoAdvance = false

        composeRule.runOnUiThread { justFormed = setOf(crystal.fileName) }
        repeat(5) { composeRule.mainClock.advanceTimeByFrame() }
        assertEquals(listOf(crystal.fileName), shown)
        var movedInside = false
        repeat(24) {
            composeRule.mainClock.advanceTimeBy(96)
            val frame = shot()
            assertTrue("凡例の側へ出た（$it）", same(settled, frame, 0 until frame.width, 0 until caseTop))
            assertTrue("隣の月の側へ出た（$it）", same(settled, frame, 0 until frame.width, caseBottom until frame.height))
            assertTrue("ケースの左へ出た（$it）", same(settled, frame, 0 until caseLeft, 0 until frame.height))
            movedInside = movedInside || !same(settled, frame, caseLeft until frame.width, caseTop until caseBottom)
        }
        assertTrue("ケースの中で何も動いていない", movedInside)
    }

    /** 無効中に見せた宝石は、アニメーションを有効にして開き直しても動かない。 */
    @Test
    fun アニメーション無効なら収まった姿で見せ_有効に戻して開き直しても動かない() {
        val crystal = MANY.first()
        var animatorsEnabled = true
        setList(enabled = { animatorsEnabled })
        // 有効時と無効時では、演出がなくても常時のきらめきが違う。
        val enabledSettled = capture(crystal)
        composeRule.mainClock.autoAdvance = false

        fun reopen(enabled: Boolean) {
            composeRule.runOnUiThread { listVisible = false }
            repeat(2) { composeRule.mainClock.advanceTimeByFrame() }
            composeRule.onNodeWithContentDescription(description(crystal)).assertDoesNotExist()
            composeRule.runOnUiThread {
                animatorsEnabled = enabled
                listVisible = true
            }
            repeat(5) { composeRule.mainClock.advanceTimeByFrame() }
        }

        reopen(enabled = false)
        val disabledSettled = capture(crystal)
        composeRule.runOnUiThread { justFormed = setOf(crystal.fileName) }
        repeat(5) {
            composeRule.mainClock.advanceTimeByFrame()
            assertTrue("宝石が変わった（$it）", disabledSettled.sameAs(capture(crystal)))
        }
        assertEquals(listOf(crystal.fileName), shown)
        assertFalse(clock!!.isPaused)

        reopen(enabled = true)
        assertTrue("一覧を開き直した後に常時の動きが動作していない", frameDriver.hasPendingWaiter)
        assertTrue("一覧を開き直した直後の宝石が、収まった姿と違う", enabledSettled.sameAs(capture(crystal)))
        assertEquals(listOf(crystal.fileName), shown)
    }

    // ── 置き方 ────────────────────────────────────────────────────────────────

    private fun setList(
        width: Int = 400,
        height: Int = 560,
        direction: LayoutDirection = LayoutDirection.Ltr,
        enabled: () -> Boolean = { true },
        clearsMark: Boolean = true
    ) {
        composeRule.setContent {
            AppTheme(darkTheme = false) {
                CompositionLocalProvider(LocalLayoutDirection provides direction) {
                    Box(modifier = Modifier.requiredSize(width = width.dp, height = height.dp).testTag(SCREEN)) {
                        if (listVisible) Gallery(enabled, clearsMark)
                    }
                }
            }
        }
        composeRule.waitForIdle()
    }

    @androidx.compose.runtime.Composable
    private fun Gallery(enabled: () -> Boolean, clearsMark: Boolean = true) {
        CrystalListScreenContent(
            state = CrystalLogState.Loaded(crystals),
            knownNotes = loggingNotes,
            noteFields = mapOf(TECH to NoteFieldClassification.Provisional(NoteField.Technical)),
            justFormed = justFormed,
            onLoad = {},
            onFormationShown = { fileName ->
                shown += fileName
                if (clearsMark) justFormed = justFormed - fileName
            },
            onOpenSource = {},
            onBack = {},
            areAnimatorsEnabled = enabled,
            awaitFrameNanos = frameDriver::awaitFrame,
            onClockBound = { clock = it }
        )
    }

    /** 引かれたパスを控える対応表。 */
    private val loggingNotes = object : AbstractMap<String, DocumentRef>() {
        private val notes = mapOf("tech/設計メモ.md" to TECH, PREFETCHED to TECH)
        override val entries: Set<Map.Entry<String, DocumentRef>> get() = notes.entries
        override fun get(key: String): DocumentRef? {
            lookedUp += key
            return notes[key]
        }
    }

    private fun list() = composeRule.onNode(hasScrollToIndexAction())

    private fun scrollBy(pixels: Float) {
        list().performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, pixels) }
        composeRule.waitForIdle()
    }

    /** [reached] になるまで少しずつ下へ送る。 */
    private fun scrollUntil(reached: () -> Boolean) {
        repeat(400) {
            if (reached()) return
            scrollBy(8f)
        }
    }

    /** はじめの表示範囲の外にある結晶。9月のはじめの段は、10月の31件の下に来る。 */
    private fun crystalBelowTheFold(): Crystal = MANY.first { it.fileName.startsWith("2026-09") }
        .also { composeRule.onNodeWithContentDescription(description(it)).assertDoesNotExist() }

    private fun gemCellHeight(): Float = 90 * composeRule.density.density

    private fun capture(crystal: Crystal): Bitmap =
        composeRule.onNodeWithContentDescription(description(crystal)).captureToImage().asAndroidBitmap()

    private fun Bitmap.gemCenter(): Int = getPixel(width / 2, (26 * composeRule.density.density).toInt())

    private fun brightness(pixel: Int): Int =
        android.graphics.Color.red(pixel) + android.graphics.Color.green(pixel) + android.graphics.Color.blue(pixel)

    /** [columns] と [rows] の範囲の画素がすべて同じか。 */
    private fun same(a: Bitmap, b: Bitmap, columns: IntRange, rows: IntRange): Boolean {
        val width = columns.last - columns.first + 1
        val height = rows.last - rows.first + 1
        fun pixels(bitmap: Bitmap) = IntArray(width * height).also { bitmap.getPixels(it, 0, width, columns.first, rows.first, width, height) }
        return pixels(a).contentEquals(pixels(b))
    }

    private fun description(crystal: Crystal) = crystalGemDescription(crystal.createdAt, listOf(NoteField.Technical))

    private companion object {
        const val SCREEN = "screen"
        const val PREFETCHED = "tech/先読み.md"
        val TECH = DocumentRef("tech-ref")

        fun single(date: String) = Crystal(
            createdAt = OffsetDateTime.parse("${date}T12:00:00+09:00").toInstant().toEpochMilli(),
            sentence = "$date の結晶の1文。",
            sources = listOf(CrystalSource("tech/設計メモ.md", "設計メモ.md", "断片")),
            fileName = "$date.json"
        )

        /** 新しい順。10月31日から10月1日、9月30日から9月1日。 */
        val MANY: List<Crystal> =
            ((31 downTo 1).map { "2026-10-%02d".format(it) } + (30 downTo 1).map { "2026-09-%02d".format(it) }).map(::single)
    }
}
