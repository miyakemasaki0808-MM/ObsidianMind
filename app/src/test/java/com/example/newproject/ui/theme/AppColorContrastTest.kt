package com.example.newproject.ui.theme

import com.example.newproject.ui.component.PRESSED_FACE_ALPHA
import com.example.newproject.ui.component.PRESSED_TINT
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.example.newproject.model.AppAccent
import com.example.newproject.model.NotePaperTone
import kotlin.math.abs
import kotlin.math.atan2
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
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

    /** 明暗とアクセントの全部の組。どれを選んでも読めることを見る。 */
    private val schemes = listOf(false, true).flatMap { dark ->
        AppAccent.entries.map { accent -> "${if (dark) "ダーク" else "ライト"}・$accent" to appColors(dark, accent) }
    }

    // 停止色は `AppColorScheme` から読む。以前はここに同じ値を書き写しており、
    // 実装だけ変えるとテストが古い色を測ったまま全緑になる状態だった。
    private fun AppColorScheme.gradients(): Map<String, List<Color>> = mapOf(
        "触る画面の地" to appGradientStops,
        "読む画面・冊子・起動の画面の地" to readingGroundStops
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
        "accentText" -> accentText
        "readingAccent" -> readingAccent
        "errorText" -> errorText
        "dangerAction" -> dangerAction
        else -> error("未知の文字トークン: $name")
    }

    // -- 操作部品 -------------------------------------------------------------

    @Test
    fun `ボタンの字は塗りと淡い面の上でAA基準を満たす`() {
        schemes.forEach { (name, c) ->
            assertAtLeast(4.5, contrast(c.onAccentSurface, c.accentSurface), "$name 塗りのボタンの字")
            assertAtLeast(4.5, contrast(c.accentText, c.accentTint), "$name 淡いボタンの字")
        }
    }

    /** 押している間は、ボタンは面が薄くなり、行は面に色が重なる。指を止めて読み直す人が、その間だけ字を読めなくならないこと。 */
    @Test
    fun `押している間もボタンと行の字が読める`() {
        schemes.forEach { (name, c) ->
            (c.appGradientStops + c.readingGroundStops + c.panel).forEach { ground ->
                assertAtLeast(4.5, contrast(c.onAccentSurface, blend(c.accentSurface, ground, PRESSED_FACE_ALPHA)), "$name 塗りのボタンの字")
                assertAtLeast(4.5, contrast(c.accentText, blend(c.accentTint, ground, PRESSED_FACE_ALPHA)), "$name 淡いボタンの字")
            }
            // 押した色は行の上から重ねるので、字にも面にも乗る。面ごとに、その上の押せる行が使う字だけを見る。
            listOf(
                c.panel to listOf("onSurface", "onSurfaceMuted", "onSurfaceFaint", "onSurfaceMetaBlue", "accentText", "errorText"),
                c.panelChip to listOf("onSurface", "onSurfaceMuted", "onSurfaceSubtle", "accentText"),
                c.readingCard to listOf("onSurfaceFaint", "readingAccent")
            ).forEach { (surface, texts) ->
                texts.forEach {
                    val ratio = contrast(blend(c.onSurface, c.textToken(it), PRESSED_TINT), blend(c.onSurface, surface, PRESSED_TINT))
                    assertAtLeast(4.5, ratio, "$name 行の字 $it")
                }
            }
        }
    }

    /** 本文を長押しで選ぶと、字の下に選択の色が重なる。濃すぎると、リンクや済んだタスクのような弱い字から読めなくなる。 */
    @Test
    fun `選んだ範囲の中でも本文の字が読める`() {
        schemes.forEach { (name, c) ->
            val faces = NotePaperTone.entries.map { "紙 $it" to c.notePaper.color(it) } +
                c.calloutFaces.all.mapIndexed { i, tone -> "コールアウト$i" to tone.surface } +
                c.formBoxes.all.mapIndexed { i, tone -> "型の部品の箱$i" to tone.surface } +
                listOf("要点カード" to c.pointCard, "表の見出し・関連の札" to c.readingChip)
            faces.forEach { (face, surface) ->
                val selected = c.readingSelection.compositeOver(surface)
                assertAtLeast(4.5, contrast(c.readingAccent, selected), "$name 選んだリンク（$face）")
                assertAtLeast(4.5, contrast(c.onSurfaceSubtle, selected), "$name 選んだ済みのタスク（$face）")
                // インラインのコードは字の背景を持ち、選んだ範囲の色の上に重なる。
                val code = c.inlineCodeWash.compositeOver(selected)
                // 済みのタスクと取り消し線の中のコードは、薄い字のまま背景が付く。
                listOf(c.onSurface, c.readingAccent, c.onSurfaceSubtle).forEach {
                    assertAtLeast(4.5, contrast(it, code), "$name 選んだコードの字（$face・$it）")
                    assertAtLeast(4.5, contrast(it, c.inlineCodeWash.compositeOver(surface)), "$name コードの字（$face・$it）")
                }
                assertTrue("$name 選んでもコードの地が変わらない（$face）", code != c.inlineCodeWash.compositeOver(surface))
            }
            assertAtLeast(4.5, contrast(c.readingAccent, c.readingSelection.compositeOver(c.readingBadge)), "$name 選んだ番号の札")
            val status = c.formBoxes.status
            listOf(c.formBoxes.info.surface, c.readingSelection.compositeOver(c.formBoxes.info.surface))
                .forEach { assertAtLeast(4.5, contrast(status.title, status.surface.compositeOver(it)), "$name ステータスの札") }
            val band = c.readingSelection.compositeOver(c.introBand)
            assertAtLeast(4.5, contrast(c.onIntroBand, band), "$name 選んだ紹介文の帯")
            assertAtLeast(4.5, contrast(c.onIntroBand, c.inlineCodeWash.compositeOver(c.introBand)), "$name 紹介文の帯の中のコード")
            val window = CodeWindowSelection.compositeOver(c.codeWindow)
            listOf(c.onCodeWindow, CodeKeyword, CodeString, CodeComment, CodeNumber)
                .forEach { assertAtLeast(4.5, contrast(it, window), "$name 選んだコード（$it）") }
        }
    }

    @Test
    fun `切り替えの帯の字は選んだ側も選んでいない側も読める`() {
        schemes.forEach { (name, c) ->
            assertAtLeast(4.5, contrast(c.onSurface, c.segmentThumb), "$name 選んだ側の字")
            assertAtLeast(4.5, contrast(c.onSurfaceMuted, c.segmentTray), "$name 選んでいない側の字")
        }
    }

    /** チェック・スイッチ・入力欄の枠は言葉を持たないので、形だけで見つけられる必要がある。 */
    @Test
    fun `言葉の無い操作部品は面から見つけられる`() {
        schemes.forEach { (name, c) ->
            listOf("panel" to c.panel, "panelChip" to c.panelChip).forEach { (surfaceName, surface) ->
                assertAtLeast(3.0, contrast(c.accentSurface, surface), "$name 選んだ部品（$surfaceName 上）")
                assertAtLeast(3.0, contrast(c.controlOff, surface), "$name 選んでいない部品（$surfaceName 上）")
            }
            assertAtLeast(3.0, contrast(Color.White, c.controlOff), "$name スイッチのオフのつまみ")
        }
    }

    /**
     * 色を渡していない M3 の部品も、選んだアクセントと面の色で出る。渡し忘れた役には既定の紫が出て、
     * アクセントを選んでもそこだけ変わらない。
     */
    @Test
    fun `M3の部品が使う役に既定の色を残さない`() {
        fun roles(c: ColorScheme): Map<String, Color> = mapOf(
            "primary" to c.primary, "primaryContainer" to c.primaryContainer, "onPrimaryContainer" to c.onPrimaryContainer,
            "inversePrimary" to c.inversePrimary, "secondary" to c.secondary, "secondaryContainer" to c.secondaryContainer,
            "onSecondaryContainer" to c.onSecondaryContainer, "tertiary" to c.tertiary, "tertiaryContainer" to c.tertiaryContainer,
            "onTertiaryContainer" to c.onTertiaryContainer, "background" to c.background, "onBackground" to c.onBackground,
            "surface" to c.surface, "onSurface" to c.onSurface, "surfaceVariant" to c.surfaceVariant, "onSurfaceVariant" to c.onSurfaceVariant,
            "surfaceTint" to c.surfaceTint, "inverseSurface" to c.inverseSurface, "inverseOnSurface" to c.inverseOnSurface,
            "outline" to c.outline, "outlineVariant" to c.outlineVariant, "surfaceBright" to c.surfaceBright, "surfaceDim" to c.surfaceDim,
            "surfaceContainerLowest" to c.surfaceContainerLowest, "surfaceContainerLow" to c.surfaceContainerLow,
            "surfaceContainer" to c.surfaceContainer, "surfaceContainerHigh" to c.surfaceContainerHigh,
            "surfaceContainerHighest" to c.surfaceContainerHighest
        )
        listOf(false, true).forEach { dark ->
            val defaults = roles(if (dark) darkColorScheme() else lightColorScheme())
            AppAccent.entries.forEach { accent ->
                val colors = appColors(dark, accent)
                val material = materialColors(colors, dark, accent)
                roles(material).forEach { (role, color) -> assertNotEquals("${if (dark) "ダーク" else "ライト"}・$accent の $role", defaults[role], color) }
                assertEquals(accentTones(accent, dark).accent, material.primary)
                assertEquals(colors.onAccentSurface, material.onPrimary)
                // 塗りの上の字とチェックの印。蒸留の保存の確認は、色を渡していない塗りのボタンで出る。
                listOf(
                    "塗り" to (material.onPrimary to material.primary), "塗り2" to (material.onSecondary to material.secondary),
                    "塗り3" to (material.onTertiary to material.tertiary), "淡い面" to (material.onPrimaryContainer to material.primaryContainer),
                    "失敗" to (material.onError to material.error)
                ).forEach { (role, pair) -> assertAtLeast(4.5, contrast(pair.first, pair.second), "M3 の${role}の字（$accent・dark=$dark）") }
                assertAtLeast(4.5, contrast(material.inversePrimary, material.inverseSurface), "お知らせの押せる言葉（$accent）")
                assertAtLeast(4.5, contrast(material.onSurfaceVariant, material.surfaceContainerHigh), "確認の窓の本文（$accent）")
            }
        }
    }

    // -- 面の上の文字 ---------------------------------------------------------

    /**
     * 文字トークンを、**実際に載る面**との組み合わせで検証する。
     *
     * 以前はすべて `panel` の上で測っていたが、`panel` に載る文字はごく一部で、
     * 蒸留の候補は `panelChip`、下から出るシートは M3 標準面の上にある。
     * 「一番明るい面で測って全部通った」と言えてしまうのが、この検証の壊れ方だった。
     *
     * 下の対応表はコードを追って作ったもの。**トークンの使用箇所を増やすときは、
     * その面をここへ追加する**。表に無い面へ載せると、この検証は嘘になる。
     */
    private fun AppColorScheme.surfacesOf(token: String): List<Pair<String, Color>> {
        // 面の実体（明暗で差し替わる）
        val panelS = "panel" to panel
        val chip = "panelChip" to panelChip
        val row = "panelRow" to panelRow
        val code = "codePanel" to codePanel
        // ノート本文の紙。ライトは放置期間で `panel` から生成り側へ寄り、ダークは全段階が夜の紺なので、
        // **本文に載る文字は全段階の上で測る**。
        val paper = listOf(
            "notePaper(Fresh)" to notePaper.fresh,
            "notePaper(Settling)" to notePaper.settling,
            "notePaper(Aged)" to notePaper.aged,
            "notePaper(Weathered)" to notePaper.weathered
        )
        return when (token) {
            // 本文Markdown（NoteComponents と FullscreenNoteScreen は**紙の地色**＝全段階）＋各パネルの本文
            "onSurface" -> listOf(panelS, chip, row, code, "readingChip" to readingChip) + paper // インラインのコードの字
            // Markdown の h5以深＋RelatedTab／AiTab／SearchScreen の状態表示
            "onSurfaceMuted" -> listOf(panelS, chip, "readingChip" to readingChip) + paper // 題の欄のタグの札も
            // Markdown の引用・打ち消し線・完了タスク＋蒸留の候補の行（panelChip）
            "onSurfaceSubtle" -> listOf(panelS, chip) + paper
            // 空状態・注記／「この部分」のシート
            "onSurfaceFaint" -> listOf(panelS, chip) + paper
            "onSurfaceMetaBlue" -> listOf(panelS)        // RelatedTab の更新日時のみ
            "accentText" -> listOf(panelS, chip, "accentTint" to accentTint, "readingCard" to readingCard) // 押せる言葉・設定の行の記号・選択中の面・再会カード
            "readingAccent" -> listOf(panelS, "readingBadge" to readingBadge) + paper // 本文のリンク・見出しの線・箇条の点・番号の札の字
            "errorText" -> listOf(panelS)
            "dangerAction" -> listOf(panelS)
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
     * `notePaperColor` が無効時に最も新しい段階を返すことと対になっている（ライトだけの関係で、ダークの紙はパネルより沈んだ夜の紺）。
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

    /** 小さい文字は、AAの大文字例外（18pt相当／Bold 14pt相当）に**入らない**。装飾的な色でも4.5:1から降りない。 */
    @Test
    fun `文字トークンは実際に載る面すべてでAA基準を満たす`() {
        val tokens = listOf(
            "onSurface", "onSurfaceMuted", "onSurfaceSubtle", "onSurfaceFaint",
            "onSurfaceMetaBlue", "accentText", "readingAccent",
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

    /**
     * 淡い3色は、ブランドの3色を同じ並びのまま淡くしたもの（→ docs/dev/features/note_typesetting.md §5.1）。
     * 作る規則が OKLch なので、色相も同じ色空間で測る。
     */
    @Test
    fun `ライトの淡い地は元の3色の色相と並びを保つ`() {
        val c = LightAppColors
        assertEquals(c.appGradientStops, c.readingGroundStops)
        val brand = listOf(MutedIndigo, MutedAqua, MutedCoral)
        assertEquals(brand.size, c.appGradientStops.size)
        brand.zip(c.appGradientStops).forEach { (vivid, pale) ->
            val diff = abs(oklchHue(pale) - oklchHue(vivid)).let { minOf(it, 360 - it) }
            assertTrue("$pale の色相が $vivid から ${"%.1f".format(diff)} 度ずれた", diff < 3.0)
            assertTrue("$pale は $vivid より明るい", relativeLuminance(pale) > relativeLuminance(vivid))
        }
    }

    /** OKLch の色相（度）。 */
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

    /** 面に載せず、地に直に置く文字（データ管理・痕跡の整理・並べ読みの切り替え）と、読み込みの輪。 */
    @Test
    fun `地に直に置く文字は触る画面と読む画面の地の上で読める`() {
        schemes.forEach { (name, c) ->
            (c.appGradientStops + c.readingGroundStops).forEach { stop ->
                listOf("onSurface" to c.onSurface, "onSurfaceMuted" to c.onSurfaceMuted, "accentText" to c.accentText)
                    .forEach { (token, color) -> assertAtLeast(4.5, contrast(color, stop), "$name $token（地 $stop 上）") }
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
     * グラデーション直上の文字は、**全ての停止色**の上で読めなければならない。
     * どの停止色が最悪かは色を変えれば入れ替わるので、代表を選ばずに総当たりする。
     */
    @Test
    fun `ダークのグラデーション上の文字は全ての停止色の上で読める`() {
        val c = DarkAppColors
        c.gradients().forEach { (gradient, stops) ->
            stops.forEach { stop ->
                assertAtLeast(4.5, contrast(c.onVibrant, stop), "ダーク onVibrant（$gradient $stop 上）")
            }
        }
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

    @Test
    fun `目次のフォルダの耳と紙の字が読める`() {
        schemes.forEach { (name, c) ->
            listOf(c.folder.front, c.folder.frontLow).forEach { assertAtLeast(4.5, contrast(c.onSurface, it), "$name 開いた耳の字") }
            c.folder.tabs.forEach { assertAtLeast(4.5, contrast(c.folder.onTab, it), "$name 閉じた耳の字") }
            assertAtLeast(4.5, contrast(c.onSurfaceMuted, c.readingCard), "$name 紙の番号")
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
        c.readingGroundStops.forEach { assertTrue("場 $it は紙より暗い", relativeLuminance(it) < paper) }
        val parts = listOf("再会カード" to c.readingCard, "タグの札" to c.readingChip, "番号の札" to c.readingBadge) +
            c.calloutFaces.all.mapIndexed { i, tone -> "コールアウトの面$i" to tone.surface } +
            c.formBoxes.all.mapIndexed { i, tone -> "型の部品の箱$i" to tone.surface } + ("要点カード" to c.pointCard)
        parts.forEach { (name, color) -> assertTrue("$name は紙より明るい", relativeLuminance(color) > paper) }
    }

    @Test
    fun `ダークの再会カードの上の文字が読める`() {
        val c = DarkAppColors
        listOf("onSurface" to c.onSurface, "onSurfaceFaint" to c.onSurfaceFaint, "readingAccent" to c.readingAccent)
            .forEach { (name, color) -> assertAtLeast(4.5, contrast(color, c.readingCard), "再会カードの $name") }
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
        }
    }

    /** 半透明の帯は、後ろを何が通ってもタブの字が読める。後ろに来うるいちばん暗い面（コードの窓）といちばん明るい面まで見る。 */
    @Test
    fun `浮かぶタブバーとレールの字は後ろに何が来ても読める`() {
        schemes.forEach { (name, c) ->
            val behind = c.gradients().values.flatten() + c.panel + c.codeWindow + NotePaperTone.entries.map { c.notePaper.color(it) }
            behind.forEach { under ->
                val bar = blend(c.barGlass, under, c.barGlass.alpha)
                assertAtLeast(4.5, contrast(c.accentText, bar), "$name 選んだタブ（$under の上）")
                assertAtLeast(4.5, contrast(c.onSurfaceMuted, bar), "$name ほかのタブ（$under の上）")
            }
            assertAtLeast(3.0, contrast(c.accentText, c.accentTint), "$name レールの選んだ記号")
        }
    }

    // -- 面どうしの分離 -------------------------------------------------------

    /** 暗い面は影で浮かせられないので、重なる順に明るくする。逆転すると、カードが地に空いた穴に見える。 */
    @Test
    fun `ダークの面は地、パネル、その上の面の順に明るい`() {
        val c = DarkAppColors
        val steps = listOf("地" to c.appGradientStops.maxOf { relativeLuminance(it) }, "panel" to relativeLuminance(c.panel), "panelChip" to relativeLuminance(c.panelChip))
        steps.zipWithNext().forEach { (below, above) -> assertTrue("${above.first} は${below.first}より明るい", above.second > below.second) }
        assertTrue("読み込み中の走る光が見える", relativeLuminance(c.skeletonHighlight) > relativeLuminance(c.skeletonBase))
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
        // 判断した色（白文字）だけ。
        val intentionallyShared = setOf("onVibrant")
        val pairs = mapOf(
            "panel" to (LightAppColors.panel to DarkAppColors.panel),
            "onSurface" to (LightAppColors.onSurface to DarkAppColors.onSurface),
            "onVibrant" to (LightAppColors.onVibrant to DarkAppColors.onVibrant),
            "readingAccent" to (LightAppColors.readingAccent to DarkAppColors.readingAccent),
            "errorText" to (LightAppColors.errorText to DarkAppColors.errorText),
            "accentText" to (LightAppColors.accentText to DarkAppColors.accentText),
            "accentTint" to (LightAppColors.accentTint to DarkAppColors.accentTint),
            "onAccentSurface" to (LightAppColors.onAccentSurface to DarkAppColors.onAccentSurface)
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
