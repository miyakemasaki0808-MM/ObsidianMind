package com.example.newproject.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.example.newproject.model.NoteField
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cbrt
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 冊子の紙の地色（分野）を固定する。
 *
 * **見ているのは値ではなく関係である**（→ `docs/dev/features/note_field_color.md` 判断15）。
 * 6色は OKLch で明度と彩度を固定し色相だけを等間隔にずらして作ったので、
 * 検査もその規則そのもの — **明度が揃っていること**と**色相が等間隔であること**を見る。
 * 個々の値を並べて突き合わせると、規則を破った差し替えでも「値を直したから」で通ってしまう。
 *
 * **コントラストの保証はここではない。** WCAG の比は相対輝度から計算する別の量なので、
 * 規則を満たしても基準を満たすとは限らない。**面としての合否は下の1件が見る。**
 */
class NoteFieldPaletteTest {

    // -----------------------------------------------------------------------
    // 面として成立しているか
    // -----------------------------------------------------------------------

    /**
     * **冊子の紙に載る文字が、6色すべての上で読める。**
     *
     * 載るのは `onSurface`（代表文・終端の文）・`onSurfaceMuted`（タイトル）・
     * `errorText`（開けなかったページ）の3つだけ。**本文の紙と面が違うので、
     * 最も弱い文字トークンはここへ来ない** — だから `panelChip` の床を流用していない。
     * 流用すると彩度が取れず、色相が sRGB の外で潰れる。
     */
    @Test
    fun `冊子の紙に載る文字は分野の6色すべてでAA基準を満たす`() {
        val cases = listOf(
            "ライト" to LightAppColors,
            "ダーク" to DarkAppColors
        )
        val violations = cases.flatMap { (theme, scheme) ->
            val tokens = listOf(
                "onSurface" to scheme.onSurface,
                "onSurfaceMuted" to scheme.onSurfaceMuted,
                "errorText" to scheme.errorText
            )
            val papers = scheme.noteField.fieldColors + scheme.noteField.neutral
            tokens.flatMap { (name, fg) ->
                papers.mapNotNull { paper ->
                    val ratio = contrastRatio(fg, paper)
                    if (ratio >= 4.5) null else "$theme: $name が %s の上で %.2f".format(paper.hex(), ratio)
                }
            }
        }
        assertTrue("冊子の紙で基準を割る組があります:\n${violations.joinToString("\n")}", violations.isEmpty())
    }

    /**
     * **未判定と「該当なし」の紙は、分野色が入る前と同じ見た目である。**
     *
     * ここが `panel` からずれると、**機能をオフにしたときと有効なときで
     * 何も分類されていない紙の見た目が変わる。**
     */
    @Test
    fun `未判定の紙はパネル色と一致する`() {
        assertEquals(LightAppColors.panel, LightAppColors.noteField.neutral)
        assertEquals(DarkAppColors.panel, DarkAppColors.noteField.neutral)
    }

    /**
     * **ダークでは紙が背景から浮く。**
     *
     * 既存の「ダークではパネルが背景から浮いている」という関係を、分野色でも崩さない。
     * 6色のどれかが `panel` より暗いと、その分野のページだけ沈んで見える。
     */
    @Test
    fun `ダークの分野色はパネルより明るい`() {
        val panel = relativeLuminance(DarkAppColors.panel)
        val sunk = DarkAppColors.noteField.fieldColors
            .filter { relativeLuminance(it) <= panel }
            .map { it.hex() }
        assertTrue("ダークで背景へ沈む分野色があります: ${sunk.joinToString()}", sunk.isEmpty())
    }

    // -----------------------------------------------------------------------
    // 規則そのもの
    // -----------------------------------------------------------------------

    /**
     * **6色の明度が揃っている。**
     *
     * 揃っていないと、色ごとに紙の明るさが変わって**文字の読みやすさが分野で変わる**。
     * 1色だけ手で調整した、という差し替えはここで落ちる。
     */
    @Test
    fun `分野の6色は明度が揃っている`() {
        listOf("ライト" to LightAppColors, "ダーク" to DarkAppColors).forEach { (theme, scheme) ->
            val lightness = scheme.noteField.fieldColors.map { oklabLightness(it) }
            val spread = lightness.max() - lightness.min()
            assertTrue(
                "$theme の分野色で明度が揃っていません（幅 %.4f）".format(spread),
                spread <= 0.010
            )
        }
    }

    /**
     * **色相が等間隔に置かれている。**
     *
     * 6色なので隣どうしは60°。**丸めと sRGB の丸め込みでずれる**ので厳密には見ないが、
     * 「等間隔に置いた」と言える範囲に収める。**1色を好みで動かすと、
     * その両隣の間隔が同時に崩れる**ので、この1件で捕まる。
     */
    @Test
    fun `分野の色相は等間隔に置かれている`() {
        listOf("ライト" to LightAppColors, "ダーク" to DarkAppColors).forEach { (theme, scheme) ->
            val hues = scheme.noteField.fieldColors.map { oklabHue(it) }
            val gaps = hues.indices.map { i ->
                val next = hues[(i + 1) % hues.size]
                ((next - hues[i]) % 360.0 + 360.0) % 360.0
            }
            val worst = gaps.maxOf { abs(it - 60.0) }
            assertTrue(
                "$theme の色相が等間隔から外れています（最大ずれ %.1f°: %s）"
                    .format(worst, gaps.joinToString { "%.1f".format(it) }),
                worst <= 3.0
            )
        }
    }

    // -----------------------------------------------------------------------
    // 結晶の宝石（→ reflect_crystal.md 判断11）
    // -----------------------------------------------------------------------

    /**
     * **宝石はパネルの上で見分けられる。** 色で分野を伝えるので、記号と同じ 3:1 を求める（ui_design_principles §1）。
     * テーマの宝石が実際に載るのは✨タブの結晶のパネル（`panelBlue`）で、ライトでは `panel` より暗い。両方で測る。
     */
    @Test
    fun `宝石の7色はパネルの上で3対1を満たす`() {
        val violations = listOf("ライト" to LightAppColors, "ダーク" to DarkAppColors).flatMap { (theme, scheme) ->
            listOf("panel" to scheme.panel, "panelBlue" to scheme.panelBlue).flatMap { (surface, color) ->
                (scheme.crystalGem.base.fieldColors + scheme.crystalGem.base.neutral).mapNotNull { gem ->
                    val ratio = contrastRatio(gem, color)
                    if (ratio >= 3.0) null else "$theme: %s が $surface の上で %.2f".format(gem.hex(), ratio)
                }
            }
        }
        assertTrue("パネルの上で見分けにくい宝石があります:\n${violations.joinToString("\n")}", violations.isEmpty())
    }

    /**
     * **宝石の色相は、同じ分野の紙の色相とそろう。** 冊子で覚えた色の読み方を一覧へそのまま延ばすため（bearing_channels 判断6）。
     * 1色だけ好みで動かすと、その分野だけ冊子と一覧で色が食い違う。
     */
    @Test
    fun `宝石の色相は同じ分野の紙の色相とそろう`() {
        listOf("ライト" to LightAppColors, "ダーク" to DarkAppColors).forEach { (theme, scheme) ->
            scheme.crystalGem.base.fieldColors.zip(scheme.noteField.fieldColors).forEachIndexed { i, (gem, paper) ->
                val gap = abs(((oklabHue(gem) - oklabHue(paper)) % 360.0 + 540.0) % 360.0 - 180.0)
                assertTrue("$theme の ${com.example.newproject.model.NoteField.entries[i]} で宝石と紙の色相が %.1f° ずれています".format(gap), gap <= 3.0)
            }
        }
    }

    /** **宝石の6色は明度がそろう。** そろっていないと、明るい分野の宝石だけが目立つ。 */
    @Test
    fun `宝石の6色は明度が揃っている`() {
        listOf("ライト" to LightAppColors, "ダーク" to DarkAppColors).forEach { (theme, scheme) ->
            val lightness = scheme.crystalGem.base.fieldColors.map { oklabLightness(it) }
            assertTrue("$theme の宝石で明度が揃っていません", lightness.max() - lightness.min() <= 0.010)
        }
    }

    /** **分野の分からない宝石は色味を持たない。** 色味があると、どれかの分野に読める。 */
    @Test
    fun `分野の分からない宝石は色味を持たない`() {
        listOf("ライト" to LightAppColors, "ダーク" to DarkAppColors).forEach { (theme, scheme) ->
            val (_, a, b) = oklab(scheme.crystalGem.base.neutral)
            assertTrue("$theme の分野なしの宝石に色味があります", kotlin.math.sqrt(a * a + b * b) <= 0.01)
        }
    }

    // -----------------------------------------------------------------------
    // 宝石の面の明暗と夜の地（→ crystal_gallery.md §5.4・判断3・判断4）
    // -----------------------------------------------------------------------

    private val shadeSets = listOf("ライト" to LightCrystalGemShades, "ダーク" to DarkCrystalGemShades)

    /** **基の段はテーマの宝石の色そのもの。** 別に値を持つと、✨タブと一覧で同じ分野の宝石の色が食い違う。 */
    @Test
    fun `面の明暗の基の段はテーマの宝石の色`() {
        assertTrue(LightAppColors.crystalGem.base === LightCrystalGemTones)
        assertTrue(DarkAppColors.crystalGem.base === DarkCrystalGemTones)
    }

    /** **面の明暗は色相を保つ。** 暗い面で色相が動くと、60°刻みの隣の分野に寄って見える（判断4）。 */
    @Test
    fun `面の明暗の6段は基の色と同じ色相を保つ`() {
        shadeSets.forEach { (theme, shades) ->
            NoteField.entries.forEach { field ->
                val base = oklabHue(shades.base.color(field))
                shades.shadesOf(field).forEachIndexed { step, color ->
                    val gap = abs(((oklabHue(color) - base) % 360.0 + 540.0) % 360.0 - 180.0)
                    assertTrue("$theme の $field の${step}段目で色相が %.1f° ずれています".format(gap), gap <= 3.0)
                }
            }
        }
    }

    @Test
    fun `面の明暗の6段は明るい順に並ぶ`() {
        shadeSets.forEach { (theme, shades) ->
            (NoteField.entries.map { it as NoteField? } + null).forEach { field ->
                val lightness = shades.shadesOf(field).map { oklabLightness(it) }
                lightness.zipWithNext().forEachIndexed { step, (upper, lower) ->
                    assertTrue("$theme の $field の${step}段目と次の段が明るい順になっていません", upper > lower + 0.05)
                }
            }
        }
    }

    @Test
    fun `分野の分からない宝石は面の明暗でも色味を持たない`() {
        shadeSets.forEach { (theme, shades) ->
            shades.shadesOf(null).forEach { color ->
                val (_, a, b) = oklab(color)
                assertTrue("$theme の分野なしの面に色味があります", kotlin.math.sqrt(a * a + b * b) <= 0.01)
            }
        }
    }

    /**
     * **一覧の宝石は、夜の地とその上に重ねる面のどれの上でも 3:1。** 一覧はテーマに関わらずダークの組を使う（判断3）。
     * 重ねる順は画面と同じ — 夜の地に上端・下端の光、その上にケース、開いた枠か額。各面は最も明るいところで見る。
     */
    @Test
    fun `一覧の宝石の7色は夜の地と重ねる面の上で3対1を満たす`() {
        val grounds = crystalGalleryGrounds()
        val gems = DarkCrystalGemShades.base.fieldColors + DarkCrystalGemShades.base.neutral
        val violations = grounds.flatMap { (name, ground) ->
            gems.mapNotNull { gem ->
                val ratio = contrastRatio(gem, ground)
                if (ratio >= 3.0) null else "$name: %s が %.2f".format(gem.hex(), ratio)
            }
        }
        assertTrue("夜の地で見分けにくい宝石があります:\n${violations.joinToString("\n")}", violations.isEmpty())
    }

    // -----------------------------------------------------------------------
    // 計算
    // -----------------------------------------------------------------------

    /** 一覧で宝石と文字が載る面。`CrystalListScreen` の重なり順（夜の地 → 光 → ケース → 開いた枠・額）を写す。 */
    private fun crystalGalleryGrounds(): List<Pair<String, Color>> =
        listOf(
            "夜の地" to CrystalNightGround,
            "上端の光" to CrystalNightGlowTop.compositeOver(CrystalNightGround),
            "下端の光" to CrystalNightGlowBottom.compositeOver(CrystalNightGround)
        ).flatMap { (baseName, base) ->
            val case = CrystalCaseFaceTop.compositeOver(base)
            listOf(
                baseName to base,
                "$baseName・ケース" to case,
                "$baseName・ケース・開いた枠" to CrystalSelectedCell.compositeOver(case),
                "$baseName・ケース・額" to CrystalDetailTop.compositeOver(case)
            )
        }

    private fun Color.hex(): String =
        "#%02X%02X%02X".format((red * 255).toInt(), (green * 255).toInt(), (blue * 255).toInt())

    private fun linear(v: Float): Double {
        val d = v.toDouble()
        return if (d <= 0.04045) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
    }

    private fun relativeLuminance(color: Color): Double =
        0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)

    private fun contrastRatio(a: Color, b: Color): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    /** sRGB → OKLab。**規則を確かめるためだけに置く**（本番は色空間の計算を持たない → 判断15）。 */
    private fun oklab(color: Color): Triple<Double, Double, Double> {
        val r = linear(color.red)
        val g = linear(color.green)
        val b = linear(color.blue)
        val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
        val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
        val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
        return Triple(
            0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
            1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
            0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
        )
    }

    private fun oklabLightness(color: Color): Double = oklab(color).first

    private fun oklabHue(color: Color): Double {
        val (_, a, b) = oklab(color)
        return (Math.toDegrees(atan2(b, a)) % 360.0 + 360.0) % 360.0
    }
}
