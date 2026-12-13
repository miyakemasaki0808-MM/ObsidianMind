package com.example.newproject.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * 配色の意図を数値で固定する。
 *
 * ここで守るのは「誰かが色を1つ変えたときに、気づかないままAA基準を割らないこと」。
 * 見た目の好みではなく、読めるかどうかだけを見る。
 *
 * トップレベルの `Panel` 等は `@Composable` の窓口になったためテストからは読めない。
 * 値の実体である [LightAppColors] / [DarkAppColors] を直接検証する。
 */
class AppColorContrastTest {

    private fun relativeLuminance(color: Color): Double {
        fun channel(v: Float): Double {
            val c = v.toDouble()
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) +
            0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)
    }

    private fun contrast(a: Color, b: Color): Double {
        val la = relativeLuminance(a)
        val lb = relativeLuminance(b)
        return (max(la, lb) + 0.05) / (min(la, lb) + 0.05)
    }

    private fun assertAtLeast(expected: Double, actual: Double, label: String) {
        assertTrue(
            "$label のコントラストが $expected を下回った（実測 ${"%.2f".format(actual)}）",
            actual >= expected
        )
    }

    private val schemes = listOf("ライト" to LightAppColors, "ダーク" to DarkAppColors)

    // 停止色は `AppColorScheme` から読む。以前はここに同じ値を書き写しており、
    // 実装だけ変えるとテストが古い色を測ったまま全緑になる状態だった。
    private fun AppColorScheme.gradients(): Map<String, List<Color>> = mapOf(
        "AppGradient" to appGradientStops,
        "ReadingGradient" to readingGradientStops
    )

    /** 半透明の面を下地へ重ねた実効色。`Color.copy(alpha = …)` の見え方に対応する。 */
    private fun blend(foreground: Color, background: Color, alpha: Float): Color = Color(
        red = foreground.red * alpha + background.red * (1 - alpha),
        green = foreground.green * alpha + background.green * (1 - alpha),
        blue = foreground.blue * alpha + background.blue * (1 - alpha)
    )

    private fun AppColorScheme.textToken(name: String): Color = when (name) {
        "onSurface" -> onSurface
        "onSurfaceMuted" -> onSurfaceMuted
        "onSurfaceSubtle" -> onSurfaceSubtle
        "onSurfaceFaint" -> onSurfaceFaint
        "onSurfaceMetaBlue" -> onSurfaceMetaBlue
        "relatedHeading" -> relatedHeading
        "aiHeading" -> aiHeading
        "linkText" -> linkText
        "readingAccent" -> readingAccent
        "errorText" -> errorText
        "dangerAction" -> dangerAction
        else -> error("未知の文字トークン: $name")
    }

    // -- ボタン3役 -----------------------------------------------------------
    // ラベルは 4.5:1（文字）、塗りは 3:1（非文字＝ボタンの輪郭が見つかること）。

    @Test
    fun `塗りボタンのラベルは明暗どちらでもAA基準を満たす`() {
        schemes.forEach { (name, c) ->
            assertAtLeast(4.5, contrast(c.onButtonPrimary, c.buttonPrimary), "$name ButtonPrimary のラベル")
            assertAtLeast(4.5, contrast(c.onButtonSecondary, c.buttonSecondary), "$name ButtonSecondary のラベル")
            assertAtLeast(4.5, contrast(c.onButtonAi, c.buttonAi), "$name ButtonAi のラベル")
        }
    }

    /**
     * パネルの上に載るボタン（DistillPanel など）は、塗り自身で境界を出す。
     * グラデーション直上のボタンは条件が違うので、下の別テストで扱う。
     */
    @Test
    fun `パネル上の塗りボタンは輪郭が判別できる`() {
        schemes.forEach { (name, c) ->
            listOf("panel" to c.panel, "panelBlue" to c.panelBlue).forEach { (sn, surface) ->
                assertAtLeast(3.0, contrast(c.buttonPrimary, surface), "$name ButtonPrimary の塗り（$sn 上）")
                assertAtLeast(3.0, contrast(c.buttonSecondary, surface), "$name ButtonSecondary の塗り（$sn 上）")
                assertAtLeast(3.0, contrast(c.buttonAi, surface), "$name ButtonAi の塗り（$sn 上）")
            }
        }
    }

    /**
     * グラデーション直上のボタンは、**塗りの色をどう選んでも境界を出せない**。
     *
     * 停止色の相対輝度が広く散っているため、全停止色に3:1を満たす塗りは
     * 「ほぼ黒」しか存在しない（明るい側は輝度1.0を超える値が必要で不可能）。
     * この事実を固定しておかないと、「もっと良い緑を探す」方向へ何度でも戻る。
     */
    @Test
    fun `ライトのグラデーション上では塗りだけで境界を出せない`() {
        val c = LightAppColors
        val roles = mapOf("Primary" to c.buttonPrimary, "Secondary" to c.buttonSecondary, "Ai" to c.buttonAi)
        LightAppColors.gradients().forEach { (gradient, stops) ->
            roles.forEach { (role, fill) ->
                val worst = stops.minOf { contrast(fill, it) }
                assertTrue(
                    "$gradient 上の Button$role の塗りが3:1を満たすようになった" +
                        "（実測 ${"%.2f".format(worst)}）。輪郭線が不要になったなら、" +
                        "このテストと buttonOutlineOnGradient を見直すこと",
                    worst < 3.0
                )
            }
        }
    }

    @Test
    fun `ライトの輪郭線はどの停止色の上でも境界として見える`() {
        LightAppColors.gradients().forEach { (gradient, stops) ->
            stops.forEach { stop ->
                assertAtLeast(
                    3.0,
                    contrast(LightAppColors.buttonOutlineOnGradient, stop),
                    "$gradient の停止色に対する輪郭線"
                )
            }
        }
    }

    /**
     * ダークは輪郭線を置かない。**足りているから置かない**のであって、
     * 忘れているのではないことをここで示す。
     */
    @Test
    fun `ダークは塗りだけでグラデーションから浮くので輪郭線を持たない`() {
        val c = DarkAppColors
        assertEquals("ダークの輪郭線は透明であること", Color.Transparent, c.buttonOutlineOnGradient)
        val roles = mapOf("Primary" to c.buttonPrimary, "Secondary" to c.buttonSecondary, "Ai" to c.buttonAi)
        DarkAppColors.gradients().forEach { (gradient, stops) ->
            roles.forEach { (role, fill) ->
                assertAtLeast(
                    3.0,
                    stops.minOf { contrast(fill, it) },
                    "$gradient 上の Button$role の塗り（輪郭線なしで成立すること）"
                )
            }
        }
    }

    @Test
    fun `AIボタンはダークで明るい版に差し替わっている`() {
        // 元のIndigo(#4D3DFF)は暗面で2.83しかなく、塗りとしても文字としても使えない。
        // 色相・彩度を保ったまま明度だけ上げた別値になっていることを固定する。
        assertNotEquals(LightAppColors.buttonAi, DarkAppColors.buttonAi)
        assertTrue(
            "ダークのButtonAiが元のIndigoのままなら暗面で基準を割る",
            contrast(LightAppColors.buttonAi, DarkAppColors.panel) < 3.0
        )
    }

    @Test
    fun `白ラベルはライトのIndigo以外では基準を満たさない`() {
        // 「白で統一したくなる」誘惑への歯止め。ここが緩むと元の不具合に戻る。
        assertTrue(contrast(Color.White, LightAppColors.buttonPrimary) < 4.5)
        assertTrue(contrast(Color.White, LightAppColors.buttonSecondary) < 4.5)
        assertTrue(contrast(Color.White, LightAppColors.buttonAi) >= 4.5)
    }

    // -- 面の上の文字 ---------------------------------------------------------

    /**
     * 文字トークンを、**実際に載る面**との組み合わせで検証する。
     *
     * 以前はすべて `panel` の上で測っていたが、`panel` に載る文字はごく一部で、
     * 見出しや更新日時は `panelBlue`、チャットシートは M3 標準面の上にある。
     * 「一番明るい面で測って全部通った」と言えてしまうのが、この検証の壊れ方だった。
     *
     * 下の対応表はコードを追って作ったもの。**トークンの使用箇所を増やすときは、
     * その面をここへ追加する**。表に無い面へ載せると、この検証は嘘になる。
     */
    private fun AppColorScheme.surfacesOf(token: String): List<Pair<String, Color>> {
        // 面の実体（明暗で差し替わる）
        val panelS = "panel" to panel
        val tinted = "panelTinted" to panelTinted
        val blue = "panelBlue" to panelBlue
        val chip = "panelChip" to panelChip
        val row = "panelRow" to panelRow
        val bubble = "panelBubble" to panelBubble
        val code = "codePanel" to codePanel
        // ModalBottomSheet / Snackbar など M3 が自前で描く面。ライトは既定の
        // lightColorScheme（`AppTheme` はライトで colorScheme を差し替えない）。
        val sheet = "M3既定面" to if (panel == LightAppColors.panel) Color(0xFFFFFBFE) else panel
        // ノート本文の紙。放置期間で `panel` から生成り側へ寄るので、**本文に載る文字は
        // 全段階の上で測る**。Fresh は panel と同値なので panelS が兼ねる。
        // ダークは uniform（全段階 panel）なので、ここは panel の再測定になるだけ。
        val paper = listOf(
            "notePaper(Settling)" to notePaper.settling,
            "notePaper(Aged)" to notePaper.aged,
            "notePaper(Weathered)" to notePaper.weathered
        )
        return when (token) {
            // 本文Markdown（NoteComponents と FullscreenNoteScreen は**紙の地色**＝全段階）＋各パネルの本文
            "onSurface" -> listOf(panelS, tinted, blue, chip, row, bubble, code, sheet, "readingChip" to readingChip) + paper // インラインのコードの字
            // Markdown の h5以深＋RelatedTab／AiTab／SearchScreen の状態表示（PanelBlue）
            "onSurfaceMuted" -> listOf(panelS, tinted, blue, "readingChip" to readingChip) + paper // 題の欄のタグの札も
            // Markdown の引用＋DistillCandidateRow
            "onSurfaceSubtle" -> listOf(panelS, tinted, blue, sheet) + paper
            // 打ち消し線・完了タスク（本文）／空状態・注記（PanelBlue）／「この部分」のシート
            "onSurfaceFaint" -> listOf(panelS, tinted, blue, sheet) + paper
            "onSurfaceMetaBlue" -> listOf(blue)          // RelatedTab の更新日時のみ
            "relatedHeading" -> listOf(blue)             // RelatedTab の見出しのみ
            "aiHeading" -> listOf(blue)                  // RelatedTab の見出しのみ
            "linkText" -> listOf(panelS, tinted) + paper // Markdown のリンク（本文の外）
            "readingAccent" -> listOf(panelS, tinted, "readingBadge" to readingBadge) + paper // 本文のリンク・見出しの線・箇条の点・番号の札の字
            "errorText" -> listOf(panelS, blue, sheet)
            "dangerAction" -> listOf(panelS, blue)
            else -> error("面の対応表に $token がない。使用箇所を確認して追加すること")
        }
    }

    /**
     * **結晶の展示室の文字は、夜の地とその上に重ねるどの面でも 4.5:1。** 地はテーマで変わらないので、
     * 文字もテーマのトークンを引かない固定の組で見る（→ docs/dev/features/crystal_gallery.md §5.1）。
     * 重ねる順は `CrystalListScreen` と同じ — 夜の地に上端・下端の光、その上にケース、開いた枠か額。各面は最も明るいところで見る。
     */
    @Test
    fun `結晶の展示室の文字は夜の地と重ねる面の上でAA基準を満たす`() {
        val grounds = listOf(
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
        val texts = listOf(
            "主の文字" to CrystalNightText,
            "副の文字" to CrystalNightTextMuted,
            "月の見出し" to CrystalNightHeading,
            "額の1文" to CrystalNightSentence,
            "根拠のリンク" to CrystalNightLink
        )
        grounds.forEach { (groundName, ground) ->
            texts.forEach { (textName, text) -> assertAtLeast(4.5, contrast(text, ground), "$groundName の上の$textName") }
        }
    }

    /**
     * **Fresh は `panel` と完全に同値**。オプションでオフのときと見た目を一致させるための要で、
     * `notePaperColor` が無効時に `panel` を返すことと対になっている。
     *
     * **同時に、これは「最も新しい四分位ではトグルが視覚的に無反応になる」ことを意味する。**
     * 仕様として正しいが、動作確認のときに「トグルが壊れている」と誤診する原因になるので
     * 値として固定しておく。→ docs/dev/features/note_age_paper.md §6
     */
    @Test
    fun `最も新しい段階はパネル色と完全に一致する`() {
        assertEquals(LightAppColors.panel, LightAppColors.notePaper.fresh)
    }

    /**
     * 紙の地色は、弱い文字トークンの基準面 `panelChip` より暗くしてはならない。
     *
     * **個別の比だけを並べると、将来 `panelChip` が動いたときに気づけない。**
     * 基準面が「文字が載る面のうち最も暗い」ことが全テキストトークンの前提なので、
     * その関係そのものをここで守る。→ docs/dev/features/note_age_paper.md §5
     */
    @Test
    fun `紙の地色は弱い文字の基準面より暗くならない`() {
        val floor = relativeLuminance(LightAppColors.panelChip)
        val stages = listOf(
            "Fresh" to LightAppColors.notePaper.fresh,
            "Settling" to LightAppColors.notePaper.settling,
            "Aged" to LightAppColors.notePaper.aged,
            "Weathered" to LightAppColors.notePaper.weathered
        )
        stages.forEach { (name, color) ->
            val luminance = relativeLuminance(color)
            assertTrue(
                "紙の $name（相対輝度 ${"%.4f".format(luminance)}）が " +
                    "panelChip（${"%.4f".format(floor)}）より暗い。" +
                    "既存の全テキストトークンが基準を割る。",
                luminance >= floor
            )
        }
    }

    /**
     * 段階は**新しいほど明るい**という順序を保つ。逆転すると「古いほど白い」になり、
     * 演出の意味そのものが壊れる（コントラストは通ってしまうので数値では気づけない）。
     */
    @Test
    fun `紙の地色は段階が進むほど暗くなる`() {
        val ordered = with(LightAppColors.notePaper) {
            listOf("Fresh" to fresh, "Settling" to settling, "Aged" to aged, "Weathered" to weathered)
        }
        ordered.zipWithNext().forEach { (newer, older) ->
            assertTrue(
                "紙の ${older.first} が ${newer.first} より明るい（順序が逆転している）",
                relativeLuminance(older.second) < relativeLuminance(newer.second)
            )
        }
    }

    /**
     * ダークでは段階を作らない（判断5）。全段階が同じ紙の色であることを固定する。
     * ダークの紙は読む画面の夜の紺で、ほかの画面のパネル（`panel`）とは別の色（→ features/note_typesetting.md §5.6）。
     */
    @Test
    fun `ダークでは紙の地色に段差を作らない`() {
        with(DarkAppColors) {
            listOf(notePaper.settling, notePaper.aged, notePaper.weathered)
                .forEach { assertEquals(notePaper.fresh, it) }
            assertNotEquals("読む画面の紙はほかの画面のパネルと別", panel, notePaper.fresh)
        }
    }

    /**
     * 見出し2色は 11sp Bold で、AAの大文字例外（18pt相当／Bold 14pt相当）に**入らない**。
     * 小さい文字ほど基準が要るので、装飾的な色でも4.5:1から降りない。
     */
    @Test
    fun `文字トークンは実際に載る面すべてでAA基準を満たす`() {
        val tokens = listOf(
            "onSurface", "onSurfaceMuted", "onSurfaceSubtle", "onSurfaceFaint",
            "onSurfaceMetaBlue", "relatedHeading", "aiHeading", "linkText", "readingAccent",
            "errorText", "dangerAction"
        )
        schemes.forEach { (schemeName, c) ->
            tokens.forEach { token ->
                val color = c.textToken(token)
                c.surfacesOf(token).forEach { (surfaceName, surface) ->
                    assertAtLeast(
                        4.5,
                        contrast(color, surface),
                        "$schemeName $token（$surfaceName 上）"
                    )
                }
            }
        }
    }

    /** 引用の札を運ぶ間の案内「今のノートの余白へ」は、札と同じ面の上に強調色で出す（→ features/margin_quote.md §5.1）。 */
    @Test
    fun `引用の落とし先の案内は面の上で読める`() {
        schemes.forEach { (schemeName, c) -> assertAtLeast(4.5, contrast(c.accentText, c.panelChip), "$schemeName 落とし先の案内") }
    }

    /**
     * 半透明の面は、下地が透けるぶん実効的な背景が変わる。
     * `DistillCandidateRow` は `Panel` を72%で `PanelBlue` の上に重ねている。
     */
    @Test
    fun `半透明パネルの上の文字も実効的な背景で基準を満たす`() {
        schemes.forEach { (name, c) ->
            val effective = blend(c.panel, c.panelBlue, 0.72f)
            listOf("onSurface" to c.onSurface, "onSurfaceSubtle" to c.onSurfaceSubtle, "onSurfaceFaint" to c.onSurfaceFaint)
                .forEach { (token, color) ->
                    assertAtLeast(4.5, contrast(color, effective), "$name $token（DistillCandidateRow の実効面）")
                }
        }
    }

    /**
     * 弱い文字は3段階しか持たない。
     *
     * ライトの白面ではAAの床が #767676（ちょうど4.50）にあり、本文 `#202124` から
     * そこまでの間に区別できる濃さは3つしか取れない。4つ目を足すと、名前は違うのに
     * 実質同じ濃さのトークンが増えて「どれを使うか」が決められなくなる。
     * 段数を明暗で揃えることも同時に固定する（片方だけ増える事故の検出）。
     */
    @Test
    fun `弱い文字は明暗どちらも3段階で単調に薄くなる`() {
        schemes.forEach { (name, c) ->
            val steps = listOf(c.onSurface, c.onSurfaceMuted, c.onSurfaceSubtle, c.onSurfaceFaint)
                .map { contrast(it, c.panel) }
            steps.zipWithNext().forEach { (strong, weak) ->
                assertTrue(
                    "$name の弱い文字は onSurface → Muted → Subtle → Faint の順に薄くなること" +
                        "（実測 ${steps.joinToString { "%.2f".format(it) }}）",
                    strong > weak
                )
            }
            assertAtLeast(4.5, steps.last(), "$name の最も弱い文字（onSurfaceFaint）")
        }
    }

    /** 無効な塗りボタンの組（→ `filledButtonColors`）。押せなくても、何のボタンかは読める。 */
    @Test
    fun `無効な塗りボタンの文字は面の上で読める`() {
        schemes.forEach { (name, c) ->
            assertAtLeast(4.5, contrast(c.onSurfaceFaint, c.panelChip), "$name の無効な塗りボタンの文字")
        }
    }

    /**
     * **バッジの塗りは下部ナビ帯の上では基準を満たしていない**（既知・未修正）。
     *
     * パネル上の塗りと違い、バッジはブランド色そのものの帯（ライト=Indigo／ダーク=`navBar`）
     * に載る。ライトのIndigoは彩度が高く相対輝度も中位なので、その上で3:1を取れる塗りが
     * ほとんど無い。中の記号は対の前景で読めるようにしてあるため、状態の判別は記号が担う。
     *
     * 直すには塗りの明度を上げるか輪郭線を足すかで、どちらもナビ帯の見た目に踏み込む。
     * ここは実測値を固定するだけに留め、判断は別途行う。
     */
    @Test
    fun `ナビ帯の上のバッジ塗りが基準未達であることを記録する`() {
        val onLightNav = mapOf(
            "Successバッジ（緑）" to contrast(LightAppColors.buttonSecondary, LightAppColors.navBar),
            "Errorバッジ（赤）" to contrast(LightAppColors.errorSurface, LightAppColors.navBar)
        )
        onLightNav.forEach { (label, actual) ->
            assertTrue(
                "$label がライトのナビ帯で3:1を満たすようになった（実測 ${"%.2f".format(actual)}）。" +
                    "修正が入ったならこのテストを消し、上の基準テストへ移すこと",
                actual < 3.0
            )
        }
    }

    /**
     * バッジの中の記号は**読む文字ではなく状態を示す記号**なので、基準は
     * WCAG 1.4.11（非テキスト）の 3:1。1.4.3 の 4.5:1 は当てない
     * （→ [system/ui_design_principles.md]）。
     *
     * **同じ塗りに載るのに、ボタンのラベルとは別トークンになる。** `buttonSecondary` は
     * ボタンの塗りでもバッジの塗りでもあるが、ラベルは読む文字なので 4.5:1 が要り、
     * 記号は 3:1 でよい。この非対称を消すと、どちらかが不必要に制約される。
     */
    @Test
    fun `ステータスバッジの記号は非テキスト基準を満たす`() {
        schemes.forEach { (name, c) ->
            assertAtLeast(3.0, contrast(c.onStatusBadge, c.buttonSecondary), "$name Successバッジの「✓」")
            assertAtLeast(3.0, contrast(c.onStatusBadge, c.errorSurface), "$name Errorバッジの「!」")
        }
    }

    /**
     * 記号の色は明暗で反転する。ライトは塗りが暗いので白、ダークは塗りが明るいので黒。
     * 片方の値をもう片方へコピーする事故は、この形でしか検出できない
     * （`gradientHeaderScrim` の3つ揃いと同じ理由）。
     */
    @Test
    fun `バッジ記号の色は明暗で反転している`() {
        assertTrue(
            "ライトのバッジ記号は塗りより明るいこと",
            relativeLuminance(LightAppColors.onStatusBadge) >
                relativeLuminance(LightAppColors.buttonSecondary)
        )
        assertTrue(
            "ダークのバッジ記号は塗りより暗いこと",
            relativeLuminance(DarkAppColors.onStatusBadge) <
                relativeLuminance(DarkAppColors.buttonSecondary)
        )
        // ダークで白へ戻すと 2.49／2.78 で 3:1 すら割る。逆転を禁じる根拠として固定する。
        assertTrue(
            "ダークの塗りは明るいので、白の記号では非テキスト基準に届かない",
            contrast(Color.White, DarkAppColors.buttonSecondary) < 3.0
        )
    }

    /**
     * グラデーション直上の文字は、**全ての停止色**の上で読めなければならない。
     *
     * 以前のこのテストは「最も明るい停止色との比で見る（ライトはAqua）」とコメントしながら、
     * 実際には `Indigo` を渡していた。Indigo はライトで**最も暗い**停止色なので、
     * 白文字にとって最も有利な条件だけを測っていたことになる。
     * `onVibrantMuted` に至っては、停止色ですらない `LogoNavy` と比べていた。
     *
     * どの停止色が最悪かは色を変えれば入れ替わるので、代表を選ばずに総当たりする。
     */
    @Test
    fun `ダークのグラデーション上の文字は全ての停止色の上で読める`() {
        val c = DarkAppColors
        c.gradients().forEach { (gradient, stops) ->
            stops.forEach { stop ->
                assertAtLeast(4.5, contrast(c.onVibrant, stop), "ダーク onVibrant（$gradient $stop 上）")
                assertAtLeast(4.5, contrast(c.onVibrantMuted, stop), "ダーク onVibrantMuted（$gradient $stop 上）")
            }
        }
    }

    /**
     * OKLch の色相（度）。淡い値は鮮やかな値と同じ色相で作る規則なので、規則と同じ色空間で測る
     * （HSV の色相では、OKLch で8度ずれた値も1度差に見えて見逃す）。
     */
    private fun oklchHue(color: Color): Double {
        fun lin(c: Float): Double = if (c <= 0.04045f) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        val r = lin(color.red); val g = lin(color.green); val b = lin(color.blue)
        val l = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
        val m = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
        val s = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
        val a = 1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s
        val bb = 0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s
        return Math.toDegrees(atan2(bb, a)).mod(360.0)
    }

    /**
     * 読む画面の場は既定で淡い（→ features/note_typesetting.md 判断17）。淡い値は鮮やかな値の**色相を保ったまま明るくした**もので、
     * 色相がずれると、背景の3色が別の色の組に見える。
     */
    @Test
    fun `淡い場は鮮やかな場の色相を保ち、明るい`() {
        DefaultReadingGround.forEach { color ->
            assertTrue("淡い値 ${color.pale} が鮮やかな値 ${color.vivid} より明るい", relativeLuminance(color.pale) > relativeLuminance(color.vivid))
            val diff = abs(oklchHue(color.pale) - oklchHue(color.vivid)).let { minOf(it, 360 - it) }
            assertTrue("淡い値 ${color.pale} の色相が ${"%.1f".format(diff)} 度ずれている", diff < 3.0)
        }
        assertEquals(DefaultReadingGround.map { it.vivid }, LightAppColors.readingGradientStops)
        assertEquals(DefaultReadingGround.map { it.pale }, LightAppColors.readingGroundPaleStops)
        assertEquals(DefaultReadingGround.map { it.vivid }, LightAppColors.readingGroundVividStops)
        assertEquals("ダークは強さの設定が効かない", DarkAppColors.readingGroundVividStops, DarkAppColors.readingGroundPaleStops)
    }

    /** コードの枠は、テーマに関わらず暗い窓（→ features/note_typesetting.md 判断14）。字と言語の札は窓の上で読める。 */
    @Test
    fun `コードの窓の字と札は窓の上で読める`() {
        schemes.forEach { (name, c) ->
            assertAtLeast(4.5, contrast(c.onCodeWindow, c.codeWindow), "$name コードの字")
            assertAtLeast(4.5, contrast(c.codeWindowLabel, c.codeWindow), "$name 言語の札")
            assertTrue("$name の窓は暗い", relativeLuminance(c.codeWindow) < 0.02)
        }
        assertTrue("ダークの窓は紙より暗い", relativeLuminance(DarkAppColors.codeWindow) < relativeLuminance(DarkAppColors.panel))
        // 色分けの4色は明暗で値を替えないので、2つの窓の両方で測る。
        listOf("キーワード" to CodeKeyword, "文字列" to CodeString, "コメント" to CodeComment, "数字" to CodeNumber).forEach { (name, color) ->
            schemes.forEach { (scheme, c) -> assertAtLeast(4.5, contrast(color, c.codeWindow), "$scheme コードの$name") }
        }
    }

    /**
     * コールアウトの面（→ features/note_typesetting.md §5.4）。頭の線画と言葉・題・中身の字が、どの面の上でも読める。
     * 中身は引用と同じ字の色（onSurfaceSubtle）で描く。
     */
    @Test
    fun `コールアウトの面の上の言葉と題と中身が読める`() {
        schemes.forEach { (name, c) ->
            c.calloutFaces.all.forEachIndexed { i, tone ->
                assertAtLeast(4.5, contrast(tone.title, tone.surface), "$name 面$i の言葉")
                assertAtLeast(4.5, contrast(c.onSurface, tone.surface), "$name 面$i の題")
                assertAtLeast(4.5, contrast(c.onSurfaceSubtle, tone.surface), "$name 面$i の中身")
            }
        }
    }

    /**
     * 技術書の箱（→ features/note_typesetting.md §5.10）。頭の言葉・見出しの字・本文・リンク・引用の字が、どの箱の上でも読める。
     * 値がコールアウトの面と同じでも役は別なので、箱の側でも見る。
     */
    @Test
    fun `技術書の箱の上の頭の言葉と本文とリンクが読める`() {
        schemes.forEach { (name, c) ->
            c.formBoxes.all.forEachIndexed { i, tone ->
                assertAtLeast(4.5, contrast(tone.title, tone.surface), "$name 箱$i の頭")
                assertAtLeast(4.5, contrast(c.onSurface, tone.surface), "$name 箱$i の本文")
                assertAtLeast(4.5, contrast(c.readingAccent, tone.surface), "$name 箱$i のリンク")
                assertAtLeast(4.5, contrast(c.onSurfaceSubtle, tone.surface), "$name 箱$i の引用の字")
            }
        }
    }

    /** 読書ノートの要点カード（→ features/note_typesetting.md §5.10）。カードの上の字とリンク、藍の札の上の番号が読める。 */
    @Test
    fun `要点カードの上の字と番号の札が読める`() {
        schemes.forEach { (name, c) ->
            assertAtLeast(4.5, contrast(c.onSurface, c.pointCard), "$name 要点カードの字")
            assertAtLeast(4.5, contrast(c.readingAccent, c.pointCard), "$name 要点カードのリンク")
            assertAtLeast(4.5, contrast(c.onPointBadge, c.readingAccent), "$name 番号の札の字")
            assertAtLeast(4.5, contrast(c.onIntroBand, c.introBand), "$name 紹介文の帯の字")
        }
    }

    /**
     * ダークの読む画面は夜の紺（→ features/note_typesetting.md §5.6）。場 < 紙 < 紙の上と場に置く部品、の順に明るくする。
     * コードの窓だけはこの順の外で、紙より暗い（判断14 → `コードの窓の字と札は窓の上で読める`）。
     */
    @Test
    fun `ダークの読む画面は場より紙が、紙より部品が明るい`() {
        val c = DarkAppColors
        val paper = relativeLuminance(c.notePaper.fresh)
        c.readingGroundPaleStops.forEach { assertTrue("場 $it は紙より暗い", relativeLuminance(it) < paper) }
        val parts = listOf("再会カード" to c.readingCard, "タグの札" to c.readingChip, "番号の札" to c.readingBadge) +
            c.calloutFaces.all.mapIndexed { i, tone -> "コールアウトの面$i" to tone.surface } +
            c.formBoxes.all.mapIndexed { i, tone -> "型の部品の箱$i" to tone.surface } + ("要点カード" to c.pointCard)
        parts.forEach { (name, color) -> assertTrue("$name は紙より明るい", relativeLuminance(color) > paper) }
        assertTrue("起動の画面と冊子の地は変えない", c.readingGradientStops != c.readingGroundPaleStops)
    }

    @Test
    fun `ダークの読む画面の場と再会カードの上の文字が読める`() {
        val c = DarkAppColors
        c.readingGroundPaleStops.forEach { stop ->
            assertAtLeast(4.5, contrast(c.onGradientHeaderTitle, stop), "見出しタイトル（夜の紺 $stop）")
            assertAtLeast(4.5, contrast(c.onGradientHeaderSubtitle, stop), "見出し副題（夜の紺 $stop）")
            listOf(c.buttonPrimary, c.buttonSecondary).forEach { assertAtLeast(3.0, contrast(it, stop), "ボタンの塗り（夜の紺 $stop）") }
        }
        listOf("onSurface" to c.onSurface, "onSurfaceFaint" to c.onSurfaceFaint, "accentText" to c.accentText, "linkText" to c.linkText)
            .forEach { (name, color) -> assertAtLeast(4.5, contrast(color, c.readingCard), "再会カードの $name") }
    }

    @Test
    fun `淡い場の上でも見出しの文字とボタンの輪郭が読める`() {
        val c = LightAppColors
        c.readingGroundPaleStops.forEach { stop ->
            val effective = blend(c.gradientHeaderScrim, stop, c.gradientHeaderScrim.alpha)
            assertAtLeast(4.5, contrast(c.onGradientHeaderTitle, effective), "見出しタイトル（淡い場 $stop ＋面）")
            assertAtLeast(4.5, contrast(c.onGradientHeaderSubtitle, effective), "見出し副題（淡い場 $stop ＋面）")
            assertAtLeast(3.0, contrast(c.buttonOutlineOnGradient, stop), "ボタンの輪郭線（淡い場 $stop）")
        }
    }

    /**
     * 見出しは、面を敷いた**実効的な背景**で基準を満たす。
     *
     * ライトは白のヘイズで停止色を持ち上げ、そこへ濃い文字を置く。
     * ダークは何も敷かないので実効背景＝停止色そのもの（白文字が元から通る）。
     * **明暗で面と文字が反転するため、どちらも同じ式で測れる形にしてある。**
     */
    @Test
    fun `見出しは実効的な背景で基準を満たす`() {
        schemes.forEach { (name, c) ->
            c.gradients().forEach { (gradient, stops) ->
                stops.forEach { stop ->
                    val effective = blend(c.gradientHeaderScrim, stop, c.gradientHeaderScrim.alpha)
                    assertAtLeast(
                        4.5,
                        contrast(c.onGradientHeaderTitle, effective),
                        "$name 見出しタイトル（$gradient $stop ＋面）"
                    )
                    assertAtLeast(
                        4.5,
                        contrast(c.onGradientHeaderSubtitle, effective),
                        "$name 見出し副題（$gradient $stop ＋面）"
                    )
                }
            }
        }
    }

    /**
     * ライトは霞ませる、ダークは何もしない。**明暗で解き方が反転している**ことを固定する。
     * 片方の値をもう片方へコピーする事故は、この形でしか検出できない。
     */
    @Test
    fun `見出しの解き方は明暗で反転している`() {
        // ライト: 面を敷いて、その上に濃い文字
        assertTrue(
            "ライトの見出しは面を敷くこと",
            LightAppColors.gradientHeaderScrim.alpha > 0f
        )
        assertTrue(
            "ライトの見出し文字は面より濃いこと",
            relativeLuminance(LightAppColors.onGradientHeaderTitle) <
                relativeLuminance(LightAppColors.gradientHeaderScrim)
        )
        // ダーク: 何も敷かず、白い文字
        assertEquals("ダークの見出しは面を敷かないこと", 0f, DarkAppColors.gradientHeaderScrim.alpha, 0.001f)
        DarkAppColors.gradients().values.flatten().forEach { stop ->
            assertTrue(
                "ダークの見出し文字は停止色より明るいこと",
                relativeLuminance(DarkAppColors.onGradientHeaderTitle) > relativeLuminance(stop)
            )
        }
    }

    /**
     * `onVibrant` を許した部品が持つ面の上でも読めること。
     *
     * [VibrantTextUsageTest] の許可リストと対になる。あちらへ部品を足したら、
     * その面の比をここへ足す。**許可だけ増やして検証を増やさないと穴になる。**
     */
    @Test
    fun `onVibrantを許した部品の面でも文字が読める`() {
        schemes.forEach { (name, c) ->
            // 全画面FAB・Vigilithのラベル（accentGlass を直接背景に敷く）
            assertAtLeast(4.5, contrast(c.onVibrant, c.accentGlass), "$name onVibrant（accentGlass 上）")
            // 下部ナビ／レール
            assertAtLeast(4.5, contrast(c.onVibrant, c.navBar), "$name onVibrant（navBar 上）")
            assertAtLeast(4.5, contrast(c.onVibrantMuted, c.navBar), "$name onVibrantMuted（navBar 上・未選択）")
        }
        // 起動アニメの専用面。テーマに追従しない固定値。
        assertAtLeast(4.5, contrast(LightAppColors.onVibrant, VigilithSlate), "onVibrant（VigilithSlate 上）")
    }

    // -- 塗りの上に載る文字（バッジ・チップ） -----------------------------------

    @Test
    fun `塗りとして使う色は前景トークンと対で基準を満たす`() {
        // レビュー指摘の再発防止。`errorText` や `dangerAction` を Badge の containerColor へ
        // 流用したうえで白文字を固定していたため、暗所で「明るい赤に白文字」（2.52〜2.78）
        // という読めない組み合わせが生まれていた。塗りには必ず対の前景を使う。
        schemes.forEach { (name, c) ->
            assertAtLeast(4.5, contrast(c.onErrorSurface, c.errorSurface), "$name エラーバッジの文字")
            assertAtLeast(4.5, contrast(c.onDangerAction, c.dangerAction), "$name 削除チップの文字")
            assertAtLeast(4.5, contrast(c.onAccentSurface, c.accentSurface), "$name アクセント塗りの文字")
        }
    }

    @Test
    fun `Vigilithの状態バッジは暗い背景から見つけられる`() {
        // Readyバッジは `Indigo` 固定のままだと暗背景で 2.20 しかなく、輪郭が出ない。
        // 非文字コントラストの3:1を満たす塗りを使う。
        assertAtLeast(3.0, contrast(DarkAppColors.accentSurface, DarkAppColors.panel), "Readyバッジの塗り")
        assertAtLeast(3.0, contrast(DarkAppColors.errorSurface, DarkAppColors.navBar), "Errorバッジの塗り")
        assertTrue(
            "Indigoをそのままバッジに使うと暗背景で基準を割る（この前提が変わったら見直す）",
            contrast(Indigo, DarkAppColors.panel) < 3.0
        )
    }

    // -- 面どうしの分離 -------------------------------------------------------

    @Test
    fun `ダークではパネルが背景から浮いている`() {
        // 暗面どうしは輝度差が小さいので比では測りにくい。ここでは「同じ色ではない」
        // ことと、パネルが背景より明るい側にあることだけを固定する。
        assertNotEquals(DarkAppColors.panel, DarkAppColors.codePanel)
        assertTrue(
            "ダークのcodePanelはpanelより沈んでいること（コードブロックが浮くと本文より目立つ）",
            relativeLuminance(DarkAppColors.codePanel) < relativeLuminance(DarkAppColors.panel)
        )
        assertTrue(
            "ダークのskeletonHighlightはskeletonBaseより明るいこと（走る光が見えない）",
            relativeLuminance(DarkAppColors.skeletonHighlight) >
                relativeLuminance(DarkAppColors.skeletonBase)
        )
    }

    @Test
    fun `明暗で文字と面の明暗関係が反転している`() {
        // ライトは暗い文字／明るい面、ダークはその逆。片方の値をコピーし忘れる事故の検出。
        assertTrue(
            relativeLuminance(LightAppColors.onSurface) < relativeLuminance(LightAppColors.panel)
        )
        assertTrue(
            relativeLuminance(DarkAppColors.onSurface) > relativeLuminance(DarkAppColors.panel)
        )
    }

    // -- テーマ構造 -----------------------------------------------------------

    @Test
    fun `ライトとダークで全トークンが別の値を持つか意図的に共有している`() {
        // 片方だけ定義し忘れる事故を防ぐ。共有してよいのは、明暗どちらでも成立すると
        // 判断した色（白文字・ピンク/緑の塗り・誤答）だけ。
        val intentionallyShared = setOf(
            "onVibrant",          // 白。暗面でも明面（グラデーション）でも文字として成立する
            "buttonPrimary",      // ピンク。明暗どちらでも塗りとして基準を満たす
            "onButtonPrimary",    // 黒ラベル
            "onButtonSecondary",  // 黒ラベル
            "failureMark"         // 誤答の赤。明暗どちらでも区別できる
        )
        val pairs = mapOf(
            "panel" to (LightAppColors.panel to DarkAppColors.panel),
            "onSurface" to (LightAppColors.onSurface to DarkAppColors.onSurface),
            "onVibrant" to (LightAppColors.onVibrant to DarkAppColors.onVibrant),
            "linkText" to (LightAppColors.linkText to DarkAppColors.linkText),
            "readingAccent" to (LightAppColors.readingAccent to DarkAppColors.readingAccent),
            "errorText" to (LightAppColors.errorText to DarkAppColors.errorText),
            "buttonPrimary" to (LightAppColors.buttonPrimary to DarkAppColors.buttonPrimary),
            "buttonSecondary" to (LightAppColors.buttonSecondary to DarkAppColors.buttonSecondary),
            "buttonAi" to (LightAppColors.buttonAi to DarkAppColors.buttonAi),
            "onButtonPrimary" to (LightAppColors.onButtonPrimary to DarkAppColors.onButtonPrimary),
            "onButtonSecondary" to (LightAppColors.onButtonSecondary to DarkAppColors.onButtonSecondary),
            "onButtonAi" to (LightAppColors.onButtonAi to DarkAppColors.onButtonAi),
            "failureMark" to (LightAppColors.failureMark to DarkAppColors.failureMark),
            "successMark" to (LightAppColors.successMark to DarkAppColors.successMark)
        )
        pairs.forEach { (name, pair) ->
            val (light, dark) = pair
            if (name in intentionallyShared) {
                assertEquals("$name は明暗で共有する想定", light, dark)
            } else {
                assertNotEquals("$name にダーク専用の値が入っていない", light, dark)
            }
        }
    }
}
