package com.example.newproject.architecture

import com.example.newproject.bookletSources
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import com.example.newproject.model.NotePaperTone
import com.example.newproject.ui.theme.BrowsingSheetShape
import com.example.newproject.ui.theme.DarkAppColors
import com.example.newproject.ui.theme.LightAppColors
import com.example.newproject.ui.theme.ReadingSurfaceShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 佇まいのチャネル割り当てのうち、**形の役割**と**面の色の持ち主**を固定する（→ docs/dev/system/bearing_channels.md）。
 *
 * ## なぜ検査が要るか
 *
 * 冊子と本文が見分けられなかった根本は、**両方が同じ角丸の値を直に書いていた**ことにある。
 * 値を変えるだけだと、次に誰かが「揃えたほうが綺麗」と言った瞬間に戻る。
 * **区別を役割の違いとして持てば、どちらの面がどちらを引いているかを固定できる。**
 *
 * ## 何を見て、何を見ないか
 *
 * **走査は「境界を通っているか」までに限る**（→ docs/dev/lessons/L55.md）。
 * ソースに名前があることは、その面がそう描かれたことの証拠にならない。
 * **見え方そのものは実機検証のケース表が持つ**（`androidTest` へ置いても、変異確認は端末を
 * つないだときにしか回らない → docs/dev/lessons/L53.md）。
 *
 * そのうえで、**値として観測できる部分はJVMへ引き出す** — 2つの役割が本当に別物であることは
 * ここで直接確かめられるので、走査だけに頼らない。
 */
class BearingChannelTest {

    /**
     * 冊子のソース一式（`ui/screen/Booklet*.kt`）を**ファイルごとに**持つ。
     * 本体の切り出しは宣言のあるファイルの中で行い、「無いこと」の走査は全ファイルへ当てる
     * （1ファイルだけ見ると、別ファイルへ移ったコードが黙って素通りする）。
     */
    private val bookletFiles = bookletSources().map { source("main", "ui/screen/${it.name}") }
    private val noteComponents = source("main", "ui/component/NoteComponents.kt")
    private val noteSpread = source("main", "ui/screen/NoteSpread.kt")
    private val fullscreen = source("main", "ui/screen/FullscreenNoteScreen.kt")

    /** 全画面の本文を描く関数の本体。本文パネルと並ぶ、もう1枚の「読む面」。 */
    private val fullscreenBody = fullscreen.bodyOf("internal fun FullscreenNoteScreen(")

    /** 紙そのものを描く関数の本体。**縁の代入と混ざらないよう、ここへ絞る。** */
    private val sheetBody = bookletFiles.bodyOf("internal fun BookletSheet(")

    /** 縁を描く関数の本体。 */
    private val edgeBody = bookletFiles.bodyOf("private fun BoxScope.StackEdge(")

    /** 本文パネルを描く関数の本体。 */
    private val notePanelBody = noteComponents.bodyOf("internal fun NoteContentPanel(")

    /** 束の紙1枚を描く関数の本体。 */
    private val bundlePageBody = bookletFiles.bodyOf("private fun BookletPage(")

    /** 束の紙ではないページ（もう10枚引く）を描く関数の本体。 */
    private val drawAgainBody = bookletFiles.bodyOf("private fun DrawAgainPage(")

    /**
     * **これが本体の受け入れ条件。** 走査ではなく値で見る。
     *
     * 「2つの役割を用意した」だけでは足りず、**中身が違うこと**まで見ないと、
     * 両方を同じ値にする変更が素通りする。
     */
    @Test
    fun `眺める面と読む面は違う形を持つ`() {
        assertNotEquals(
            "「眺める面」と「読む面」が同じ形になっています。形は面の役割を表す唯一のチャネルなので、" +
                "同値にすると区別が消えます（→ docs/dev/system/bearing_channels.md 判断1）。",
            ReadingSurfaceShape,
            BrowsingSheetShape
        )
    }

    /**
     * **眺める面はほぼ直角。** 断ち切った紙とUIカードを形だけで分けるための要で、
     * 丸めるほど読む面へ寄る。
     *
     * **0dp にはしない** — 完全な直角だと画面の隅と見分けが付かず、面が置かれていること自体が消える。
     */
    @Test
    fun `眺める面の角は読む面より小さく、しかし0ではない`() {
        val browsing = cornerPx(BrowsingSheetShape as RoundedCornerShape)
        val reading = cornerPx(ReadingSurfaceShape as RoundedCornerShape)

        assertTrue(
            "眺める面（$browsing）が読む面（$reading）より丸くなっています。" +
                "断ち切った紙のほうが鋭いことが区別の中身です。",
            browsing < reading
        )
        assertTrue(
            "眺める面が完全な直角です。画面の隅と見分けが付かず、面が置かれていること自体が消えます。",
            browsing > 0f
        )
    }

    /**
     * 冊子の紙が「眺める面」の役割を通ること。**通らなければ、そもそも区別が始まらない。**
     *
     * **`shape` への代入で見る。** 名前の存在だけを見た版は、代入を直書きへ戻しても
     * import 行で緑のまま通った。
     */
    @Test
    fun `冊子の紙は眺める面の役割を引く`() {
        assertTrue(
            "冊子の紙が折り目の形（`PeelShape`）を代入していません。",
            sheetBody.contains("shape = PeelShape(")
        )
        assertTrue(
            "折り目の形が、静止時に眺める面の役割（`BrowsingSheetShape`）へ戻していません。" +
                "紙の形を直に書くと、区別が値の一致で消えます。",
            bookletFiles.single { it.contains("internal class PeelShape(") }
                .substringAfter("internal class PeelShape(")
                .contains("BrowsingSheetShape.createOutline(size, layoutDirection, density)")
        )
    }

    /**
     * 本文の紙が「読む面」の役割を通ること。**同じく代入で見る。**
     * 本文・引く前の場・見開きのページが同じ部品を通ることも見る — 見開きだけ面を直に描くと、縁と光を持たず、ダークで背景に沈む。
     */
    @Test
    fun `本文の紙はどこでも同じ部品で読む面の役割を引く`() {
        // 全画面の紙は角を持たない（→ features/note_typesetting.md §5.1）ので、形は浮かせるときだけ読む面の役割から引く。
        assertTrue(
            "本文の紙の `shape =` が読む面の役割（ReadingSurfaceShape）を引いていません。",
            Regex("""shape = [^\n]*ReadingSurfaceShape""").containsMatchIn(noteComponents.bodyOf("internal fun ReadingPlate("))
        )
        val users = mapOf(
            "本文パネル" to notePanelBody,
            "引く前の場" to noteComponents.bodyOf("internal fun EmptyPlacePanel("),
            "見開きのページ" to noteSpread.bodyOf("private fun SpreadPageView("),
            "組み上がる前のページ" to noteSpread.bodyOf("private fun SpreadComposing(")
        )
        val surface = Regex("""(?<![A-Za-z])Surface\(""")
        assertEquals("本文の紙の部品（ReadingPlate）を通らない面", emptySet<String>(), users.filterValues { "ReadingPlate(" !in it || surface.containsMatchIn(it) }.keys)
    }

    /**
     * **2つの面が役割を取り違えていないこと。**
     *
     * 上の2本は「参照している」しか見ないので、**両方が両方を参照していても通る**。
     * 取り違えと重複参照はここで落とす。
     */
    @Test
    fun `2つの面は互いの役割を引かない`() {
        assertTrue(
            "冊子のソースが読む面の役割（ReadingSurfaceShape）を参照しています。" +
                "冊子は眺める面です。",
            bookletFiles.none { it.contains("ReadingSurfaceShape") }
        )
        assertTrue(
            "NoteComponents が眺める面の役割（BrowsingSheetShape）を参照しています。" +
                "本文パネルは読む面です。",
            !noteComponents.contains("BrowsingSheetShape")
        )
    }

    /**
     * **束の縁は明暗で分岐しない。**
     *
     * `panelRow` は明暗どちらでも `panel` より暗い唯一の既存の面トークンで、
     * だから `if (dark) ... else ...` を書かずに「沈む」を表せる。
     * **分岐が生えたら、それは明暗で値をコピーし始めた合図**である
     * （→ docs/dev/system/ui_design_principles.md §2）。
     */
    @Test
    fun `束の縁は既存の面トークンを1つだけ引く`() {
        assertTrue(
            "束の縁が `color = PanelRow` を代入していません。新しい色トークンを作ると、" +
                "コントラスト検査に面が増えます（→ bearing_channels 判断1）。",
            edgeBody.contains("color = PanelRow")
        )
        assertTrue(
            "束の縁に明暗の分岐が入っています。役割トークン1つで表せるはずです。",
            bookletFiles.none { it.contains("DarkAppColors") || it.contains("LightAppColors") }
        )
        // **縁も紙と同じ形を引く。** 同じ束の紙なので、角だけ丸いと背後だけ別素材に見える。
        assertTrue(
            "束の縁が `shape = BrowsingSheetShape` を代入していません。",
            edgeBody.contains("shape = BrowsingSheetShape")
        )
    }

    /**
     * **縁が実際に描かれる経路にあること。**
     *
     * 関数が定義してあることは、呼ばれていることの証拠にならない。
     * 呼び出しだけを外す変異は、**関数と import を残したままビルドも検査も通った**
     * （外部レビュー `P2-2`）。定義（`StackEdge(offset: Dp)`）と呼び出し（`StackEdge(offset = …)`）は
     * 引数の書き方で見分ける。
     */
    @Test
    fun `束の縁は紙から呼ばれている`() {
        assertTrue(
            "BookletSheet から StackEdge が呼ばれていません。" +
                "関数が残っていても、呼ばれなければ縁は描かれません。",
            sheetBody.contains("StackEdge(offset = ")
        )
    }

    /**
     * **縁の有無はページ位置から決めない。**
     *
     * 束の紙かどうか（種別）で決める。最後の1枚で縁が消えると、
     * 形が残数という**別の意味**も運び始め、**形＝面の役割という割り当てが崩れる**。
     * 外部レビュー `P2-1` は位置で決める形を提案したが、この理由で採らない。
     */
    @Test
    fun `縁の有無はページ位置ではなく種別で決まる`() {
        assertTrue(
            "束の紙が `isBundleSheet = true` を定数で渡していません。" +
                "ページ位置や扉の状態から導出すると、束の10枚のうち一部だけ縁が消えます。",
            bundlePageBody.passesConstantArgument("BookletSheet(isBundleSheet = true")
        )
        assertTrue(
            "束の紙でないページが `isBundleSheet = false` を渡していません。",
            drawAgainBody.passesConstantArgument("BookletSheet(isBundleSheet = false")
        )
    }

    /**
     * **面の色の持ち主は面ごとに違う** — 読む面は年代、冊子の面は分野（→ bearing_channels 判断6）。
     * **これが色の行の受け入れ条件。** 走査ではなく値で見る。
     *
     * 分野の色が年代の段階のどれかと同値なら、冊子の紙は年代も運び始める。
     * **重なってよいのは「何も表さない紙」だけ** — 未判定の分野も、演出が効いていない年代も `panel` へ落ちるので、
     * 分野の6色だけを見る。
     */
    @Test
    fun `冊子の分野色は年代の色をひとつも含まない`() {
        listOf("ライト" to LightAppColors, "ダーク" to DarkAppColors).forEach { (theme, scheme) ->
            val ageTones = NotePaperTone.entries.map { scheme.notePaper.color(it) }.toSet()
            val shared = scheme.noteField.fieldColors.filter { it in ageTones }
            assertTrue(
                "$theme: 冊子の分野色が年代の色と同値です（$shared）。冊子の面の色は分野だけが持ちます。",
                shared.isEmpty()
            )
        }
    }

    /**
     * 冊子の紙が分野の色源を通ること。**`paper` への代入と、紙がそれで塗られることで見る。**
     * 色が本当に紙へ載ったかは、実機ケース（`note_field_color` の `FIELDDEV`）が画素で見る。
     *
     * 紙は表と、めくれて裏返った角の両方を塗る。片方だけ別の色へ戻すと、めくる途中に別の紙が覗く。
     */
    @Test
    fun `冊子の紙は分野の色源を引く`() {
        assertTrue(
            "束の紙が `paper = noteFieldPaper(field)` を代入していません。",
            bundlePageBody.contains("paper = noteFieldPaper(field)")
        )
        val backgrounds = Regex("""\.background\(([^)]*)\)""").findAll(sheetBody).map { it.groupValues[1] }.toList()
        assertTrue(
            "冊子の紙が受け取った `paper` で地を塗っていない面があります（$backgrounds）。",
            backgrounds.isNotEmpty() && backgrounds.all { it == "paper" }
        )
    }

    /** 本文の紙が年代の色源を通ること。本文パネルと全画面の**両方**で、地色への代入で見る。 */
    @Test
    fun `本文の紙は年代の色源を引く`() {
        assertTrue(
            "本文パネルが `color = notePaperColor(uiState.notePaperTone)` を代入していません。",
            notePanelBody.contains("color = notePaperColor(uiState.notePaperTone)")
        )
        assertTrue(
            "全画面の本文が `background(notePaperColor(uiState.notePaperTone))` で地を塗っていません。",
            fullscreenBody.contains(".background(notePaperColor(uiState.notePaperTone))")
        )
    }

    /**
     * **2つの面が互いの色源を引いていないこと。** 上の2本は「引いている」しか見ないので、
     * 片方の面が両方の色を引く形が通る。窓口の関数だけでなく、色の表（`notePaper`・`noteField`）を直に引く形も落とす。
     */
    @Test
    fun `2つの面は互いの色源を引かない`() {
        val ageSource = Regex("""\bnotePaperColor\b|\.notePaper\b""")
        val fieldSource = Regex("""\bnoteFieldPaper\b|\.noteField\b""")
        assertTrue(
            "冊子のソースが年代の色源を参照しています。冊子の面の色は分野が持ちます（→ bearing_channels §9）。",
            bookletFiles.none { ageSource.containsMatchIn(it) }
        )
        assertTrue(
            "本文の紙のソースが分野の色源を参照しています。読む面の色は年代が持ちます。",
            listOf(noteComponents, fullscreen).none { fieldSource.containsMatchIn(it) }
        )
    }

    /**
     * **定数を渡していること**を、引数の境界まで見て確かめる。
     *
     * **引数の総数は数えない。** 紙は種別のほかに手触りの入力も受け取るので
     * （→ docs/dev/features/booklet_mode.md 判断10）、`true)` のように閉じ括弧で受けると
     * 引数が増えるたびに落ちる。**かといって前方一致にすると、定数が式の先頭にありさえすれば通る** —
     * `isBundleSheet = true && entry.cover != BookletCover.Failed` は
     * 扉の読込に失敗した束の紙から縁を消すが、**前方一致の版では8件すべてが緑のまま通った**
     * （2026-09-03 のレビュー `P3-1`。実際に変異させて確認）。
     *
     * **見るのは「定数の直後が引数の区切りか」。** 続きの式が生えていれば区切りにならない。
     */
    private fun String.passesConstantArgument(call: String): Boolean {
        // **開き括弧の直後の改行は許す**（2026-09-10）。紙が受け取る引数が増えて呼び出しが
        // 複数行になったが、**見たいのは「定数か、導出した式か」**であって行の折り方ではない。
        // 定数の直後が引数の区切りであることは、これまでどおり見る。
        val (function, argument) = call.split("(", limit = 2)
        return Regex(Regex.escape("$function(") + "\\s*" + Regex.escape(argument) + "\\s*[,)]")
            .containsMatchIn(this)
    }

    /** 密度1で解決して比べる。**値そのものではなく順序を見る**（→ docs/dev/lessons/L44.md）。 */
    private fun cornerPx(shape: RoundedCornerShape): Float =
        shape.topStart.toPx(Size(100f, 100f), Density(1f))

    /**
     * 関数1つ分の本体を切り出す。**同じ役割を複数の面が引くので、ファイル単位では足りない。**
     *
     * 紙の `shape` を直書きへ戻す変異は、**縁が同じ役割を引いているせいで
     * ファイル全体の走査では捕まらなかった**（レビュー `P2-2` を直した後も残っていた穴）。
     * どの面の代入かまで見ないと、受理条件が「誰かが引いている」に緩む。
     *
     * 次の `@Composable` までを本体とみなす。**厳密な構文解析はしない** —
     * 走査の役割は境界の固定までで、それ以上を背負わせない（→ docs/dev/lessons/L55.md）。
     */
    private fun String.bodyOf(signature: String): String {
        val start = indexOf(signature)
        require(start >= 0) { "走査対象の関数が見つかりません: $signature" }
        // **行頭の `@Composable` で切る。** 素の "@Composable" だと、
        // `content: @Composable () -> Unit` という引数自身に当たって本体が空になる。
        val next = indexOf("\n@Composable", start + signature.length)
        return if (next < 0) substring(start) else substring(start, next)
    }

    /** 宣言を含む1ファイルの中で本体を切り出す。**ファイルをまたいで次の宣言まで伸ばさない。** */
    private fun List<String>.bodyOf(signature: String): String = single { it.contains(signature) }.bodyOf(signature)

    /**
     * **コメントと import を落としてから走査する。**
     *
     * 落とさない版は、変異確認で2度素通りした。
     * 1度目はコメント — 冊子の `shape` を読む面の役割へすり替えても、
     * KDocに名前が残っていたので緑のままだった。
     * 2度目は import — **代入を直書きへ戻しても import 行だけで名前は残る**。
     * しかも Kotlin も Android Lint も未使用 import を報告しないので、
     * **その変異はビルドを通したうえで検査も通る**（外部レビュー `P2-2` が指摘）。
     *
     * **走査テストは文字列しか見ないので、名前の在処が実装の証拠に化ける。**
     * だから受理条件は「名前があること」ではなく**代入と呼び出しの形**で書く。
     */
    private fun source(sourceSet: String, path: String): String {
        val file = File("src/$sourceSet/java/com/example/newproject/$path")
        require(file.exists()) { "走査対象が見つかりません: ${file.path}" }
        return file.readText()
            .replace(Regex("""/\*[\s\S]*?\*/"""), " ")
            .replace(Regex("""//[^\n]*"""), " ")
            .lines()
            .filterNot { it.trimStart().startsWith("import ") }
            .joinToString("\n")
    }
}
