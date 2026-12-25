package com.example.newproject.ui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import com.example.newproject.ui.component.PressTint
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.newproject.model.AppAccent
import com.example.newproject.model.NoteField
import com.example.newproject.model.NotePaperTone

/**
 * ノート本文を載せる紙の地色。放置期間の段階（[NotePaperTone]）から引く。
 *
 * **`panelChip` より暗くしない。** 弱い文字トークンの基準面が
 * 「文字が載る面のうち最も暗い `panelChip`」に置かれているため、ここがそれより暗くなると
 * 既存の全テキストトークンが一斉に基準を割る。→ `docs/dev/features/note_age_paper.md` §5
 *
 * [uniform] は全段階を同じ色にしたもので、**演出を無効化する形**にあたる
 * （ダーク時と、オプションでオフのとき）。
 */
internal class NotePaperTones(
    val fresh: Color,
    val settling: Color,
    val aged: Color,
    val weathered: Color
) {
    fun color(tone: NotePaperTone): Color = when (tone) {
        NotePaperTone.Fresh -> fresh
        NotePaperTone.Settling -> settling
        NotePaperTone.Aged -> aged
        NotePaperTone.Weathered -> weathered
    }

    companion object {
        fun uniform(color: Color) = NotePaperTones(color, color, color, color)
    }
}

/**
 * 型に意味のある部品の箱（→ docs/dev/features/note_typesetting.md §5.10）。[surface] は紙に敷く薄い面、[title] は箱の頭の言葉や見出しの字の色。
 * 値がコールアウトの面と同じでも、**部品の役として別に持つ** — 片方を動かしたときにもう片方が付いて動かない。
 */
internal class FormBoxTone(val surface: Color, val title: Color)

/**
 * 箱の色。目的は藍、注意点は黄土、読書ノートの情報カードは淡い灰青（頭の言葉と項目名は控えめな色）。
 * [status] は情報カードのステータスの値の札で、[FormBoxTone.surface] が札の面、[FormBoxTone.title] が字。
 * 札の面は字の背景として [info] の上に描くので、インラインのコードの地と同じく半透明にする（→ [AppColorScheme.inlineCodeWash]）。
 */
internal class FormBoxTones(val purpose: FormBoxTone, val caution: FormBoxTone, val info: FormBoxTone, val status: FormBoxTone) {
    /** 検査が箱の全種類を見るための一覧。[status] は箱ではないので入れない。 */
    val all: List<FormBoxTone> get() = listOf(purpose, caution, info)
}

/** コールアウトの面の1種類。[surface] は紙に敷く薄い面、[title] は頭の線画と言葉の色。 */
internal class CalloutFaceTone(val surface: Color, val title: Color)

/**
 * コールアウトの面の色（→ docs/dev/features/note_typesetting.md §5.4）。種類を見分ける主役は頭の言葉で、色は補助。
 * 色はアプリにある色に寄せる（まとめ＝補足の青灰・問い＝関連ノートの紫・例とヒント＝AI推薦の緑・注意＝冊子の黄土）。
 */
internal class CalloutFaceTones(
    val summary: CalloutFaceTone,
    val question: CalloutFaceTone,
    val example: CalloutFaceTone,
    val caution: CalloutFaceTone
) {
    /** 検査が全種類を見るための一覧。 */
    val all: List<CalloutFaceTone> get() = listOf(summary, question, example, caution)
}

/**
 * 冊子の紙の地色（分野 → 色）。**色を持つのは一般語彙の6つだけ。**
 *
 * 追加語彙は色を持たず親の色を継ぐので（→ `docs/dev/features/note_field_color.md` 判断13）、
 * **この型が持つ色数が増えることは、色枠が増えることを意味する。**
 *
 * **値は規則で作る。** OKLch で明度と彩度を固定し、色相だけを等間隔にずらす（判断15）。
 * 手で1色ずつ調整すると、**色ごとに紙の明るさが変わって文字のコントラストがばらつく**。
 * 実行時に色空間の計算は持ち込まず、規則で作った結果をここへ書く。
 * **検査は値ではなく関係を見る**（明度が揃っていること・床を割らないこと）→ `AppColorContrastTest`。
 *
 * [neutral] は**未判定と「該当なし」の紙**。外殻の面（`panel`）を動かしても冊子の紙は変えないよう、別に持つ。
 */
internal class NoteFieldTones(
    val neutral: Color,
    val technical: Color,
    val learning: Color,
    val business: Color,
    val creative: Color,
    val living: Color,
    val reflection: Color
) {
    /** null は未判定または「該当なし」。**どちらも [neutral]** で、区別は見た目に出さない。 */
    fun color(field: NoteField?): Color = when (field) {
        null -> neutral
        NoteField.Technical -> technical
        NoteField.Learning -> learning
        NoteField.Business -> business
        NoteField.Creative -> creative
        NoteField.Living -> living
        NoteField.Reflection -> reflection
    }

    /** 検査が「関係」を見るための一覧。**宣言順を [NoteField] と揃える。** */
    val fieldColors: List<Color>
        get() = listOf(technical, learning, business, creative, living, reflection)
}

/**
 * 結晶の宝石の面の明暗（明るい順の6段）。[base] の段が宝石の基の色で、ほかの段は同じ色相のまま明度だけを動かしたもの
 * （→ `docs/dev/features/crystal_gallery.md` §5.4・判断4）。
 *
 * **値は規則で作る。** 基の色の OKLch の明度に +0.16・+0.08・0・−0.08・−0.16・−0.24 を足し、彩度は sRGB に収まるところまで下げた。
 * 実行時に色空間の計算は持ち込まず、結果をここへ書く。**検査は関係を見る**（色相を保つ・明るい順）→ `NoteFieldPaletteTest`。
 */
internal class CrystalGemShades(val steps: List<NoteFieldTones>) {
    init {
        require(steps.size == CRYSTAL_GEM_SHADE_STEPS) { "宝石の明暗は${CRYSTAL_GEM_SHADE_STEPS}段" }
    }

    /** 宝石の基の色。凡例の点・台座の光・読み上げの外の色の手がかりはこの段を使う。 */
    val base: NoteFieldTones get() = steps[CRYSTAL_GEM_BASE_STEP]

    /** [field] の明暗6段（明るい順）。 */
    fun shadesOf(field: NoteField?): List<Color> = steps.map { it.color(field) }
}

internal const val CRYSTAL_GEM_SHADE_STEPS = 6
internal const val CRYSTAL_GEM_BASE_STEP = 2

/**
 * 画面が参照する色の一式。明暗で差し替わるのはこの型の中身だけ。
 *
 * ブランドパレット（Indigo/Aqua/Coral など「その色であること」に意味がある値）は
 * 含めない。明暗で置き換える対象ではないため。
 */
internal class AppColorScheme(
    // 面
    val panel: Color,
    // 紙の地色。ライトの Fresh は panel と同値にする。ダークは全段階が panel より沈んだ夜の紺。
    val notePaper: NotePaperTones,
    // 冊子の紙の地色（分野）。**読む面には載せない**（→ bearing_channels 判断6）。
    val noteField: NoteFieldTones,
    // 結晶の宝石（分野）と面の明暗。冊子の紙と同じ色相で、パネルの上に置く（→ reflect_crystal 判断11）。
    // 一覧は地が常に暗いので、テーマに関わらずダークの組を使う（→ crystal_gallery 判断3）。
    val crystalGem: CrystalGemShades,
    val codePanel: Color,
    val panelChip: Color,
    val panelRow: Color,
    val skeletonBase: Color,
    val skeletonHighlight: Color,
    // 罫線
    val panelDivider: Color,
    val panelDividerStrong: Color,
    val chatDivider: Color,
    val contentDivider: Color,
    val checkboxOutline: Color,
    // 選んでいない操作部品（スイッチのオフの溝・選ぶ前のチェックの輪）。面の上で 3:1。
    val controlOff: Color,
    // 切り替えの帯と、その上で動くつまみ（→ SegmentedSwitch）。
    val segmentTray: Color,
    val segmentThumb: Color,
    // 確認の窓の、塗らないボタンの面と、一覧を沈める面（→ ConfirmDialog）。
    val dialogButtonFace: Color,
    val dialogInset: Color,
    // 文字。弱さは3段階だけ持つ（本文に次ぐ／弱い／最も弱い）。
    // ライトは白面に対し4.5:1が要るため、最も弱い側は #757575 より暗くできない。
    // この床があるので4段階以上は「意味の違う名前で同じ濃さ」になる。
    val onSurface: Color,
    val onSurfaceMuted: Color,
    val onSurfaceSubtle: Color,
    val onSurfaceFaint: Color,
    val onSurfaceMetaBlue: Color,
    // 読む面のアクセント（本文のリンク・見出しの線・箇条の点）。選んだアクセントに付いて動かさない（→ docs/dev/features/note_typesetting.md §5.2）。
    val readingAccent: Color,
    /** 紙の上で選んだ範囲に重ねる色。半透明で、紙にも色の付いた枠にも重なる。暗いコードの窓は別の色を持つ（→ [CodeWindowSelection]）。 */
    val readingSelection: Color,
    // 読む面のプレートの縁。ライトは影で浮くので縁を持たず（透明）、ダークは影が見えないのでごく細い明るい縁で浮かせる。
    val readingPlateRim: Color,
    // プレートの上端に重ねるごく淡い光（何も表さない）。ライトは光を当てない（透明）。
    val readingPlateLight: Color,
    // 読む画面の場に置く部品（再会カード）の面。ダークでは紙より1段明るくする。
    val readingCard: Color,
    // 読む面の小さな札（題の欄のタグ）の面。
    val readingChip: Color,
    /** インラインのコードの字の地。**半透明にする** — 字の背景は選んだ範囲の色より上に描かれるので、不透明だとコードの所だけ選んでいないように見える。 */
    val inlineCodeWash: Color,
    // 番号付きの箇条の番号の札の面。字は読む面のアクセント（藍）。
    val readingBadge: Color,
    // コードの枠（暗い窓）と、その上の字・言語の札・頭の罫。窓はテーマに関わらず暗い。
    val codeWindow: Color,
    val onCodeWindow: Color,
    val codeWindowLabel: Color,
    val codeWindowRule: Color,
    val calloutFaces: CalloutFaceTones,
    // 型の部品の箱（技術書の目的・注意点、読書ノートの情報カード）の面と字。
    val formBoxes: FormBoxTones,
    // 読書ノートの要点カードの面と、番号の札の字（札の面は読む面のアクセント）。
    val pointCard: Color,
    val onPointBadge: Color,
    // 読書ノートの紹介文の帯と、その上の字（ライトとダークで同じ深い藍と白）。
    val introBand: Color,
    val onIntroBand: Color,
    // 意味色
    val errorText: Color,
    val dangerAction: Color,
    // アクセント1色（→ [accentTones]）。文字・記号と塗りは同じ値だが役が違うので別に引く。
    val accentText: Color,
    val accentSurface: Color,
    val onAccentSurface: Color,
    // 補助のボタンと選択中の面。上の字は accentText。
    val accentTint: Color,
    val folder: FolderTones,
    // 浮かぶタブバー・レール・縮んだ題名の帯の半透明の面と、その縁・境の細い線。
    // **不透明度は 0.9 を割らない** — 後ろに暗いコードの窓が来ても、上の字が 4.5:1 を保つ。
    val barGlass: Color,
    val barGlassRim: Color,
    val barHairline: Color,
    // 机の帯を呼ぶつまみ。地に直に置く。
    val deskGrip: Color,
    // 背景
    // 背景グラデーションは**停止色のリストだけ**を受け取り、`Brush` はここで組み立てる。
    // 以前は `Brush` を直接渡していたため、色を検証したいテストは同じ値を自前で
    // 書き写すしかなく、実際に停止色とテストの参照先が食い違ったまま全緑になった
    // （テストは最も暗い停止色だけを測っていた）。`Brush` から色は取り出せないので、
    // **単一ソースにするには色の側を持つしかない**。
    val appGradientStops: List<Color>,
    // ノートを読む画面と起動の画面の地。ライトは触る画面と同じ、ダークは紙より暗い夜の紺の3色。
    // 真ん中の色は起動の1枚の地（res/values/colors.xml）と同じ値でなければならない（→ SplashGroundTest）。
    val readingGroundStops: List<Color>
) {
    val appGradient: Brush = diagonalGradient(appGradientStops)
    val readingGround: Brush = diagonalGradient(readingGroundStops)
}

/** 左下から右上へ流す。全画面で向きを揃えるため、向きは [diagonalGradientOver] だけが決める。 */
private fun diagonalGradient(stops: List<Color>): Brush =
    diagonalGradientOver(stops, Rect(0f, 0f, Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY))

/**
 * [area] の左下から右上へ流す。座標は描く要素の中で表す。
 *
 * **無限大の端点は、描く要素の大きさに置き換えられる**（`LinearGradient.createShader`）。無限大の矩形を渡すと、
 * どの要素に敷いても要素いっぱいに流れる（背景の地）。**ほかの要素の地とつなげて描くときは、有限の矩形を渡す** —
 * その要素の中にある別の部品から描いても、端点は部品の大きさで解決されず、地と同じ色が同じ位置に来る。
 */
internal fun diagonalGradientOver(stops: List<Color>, area: Rect): Brush = Brush.linearGradient(
    colors = stops,
    start = area.bottomLeft,
    end = area.topRight
)

internal val LocalAppColors = staticCompositionLocalOf { LightAppColors }

/**
 * 紙の地色の演出が有効かどうか。**[AppTheme] だけが提供する。**
 *
 * 段階そのもの（`NoteUiState.notePaperTone`）と分けて持つのは、オプションの切替を
 * ノートを開き直さずに反映させるため。段階は状態に載ったままで、色へ写す係だけが切り替わる。
 */
private val LocalNotePaperAging = staticCompositionLocalOf { false }

/**
 * 放置期間の段階を実際の色へ写す唯一の窓口。**画面はこれだけを呼ぶ。**
 *
 * 無効時（オプションでオフ／ダーク）は最も新しい段階の紙を返すので、
 * 呼び出し側に「演出が効いているか」の分岐を書かせない。
 */
@Composable
@ReadOnlyComposable
internal fun notePaperColor(tone: NotePaperTone): Color {
    val colors = LocalAppColors.current
    // 最も新しい段階は、ライトではパネル色と同じ値で、ダークでは読む画面の夜の紺。
    return if (LocalNotePaperAging.current) colors.notePaper.color(tone) else colors.notePaper.fresh
}

/**
 * M3 の部品が自分で選ぶ色。**色を渡していない部品（TextButton・Checkbox・進行の輪・シート・確認の窓）は、ここから引く。**
 * 渡し忘れた役には M3 の既定の紫が出るので、部品が使う役はすべて書く → `AppColorContrastTest`。
 * お知らせ（Snackbar）は明暗を反転した面なので、押せる言葉も反対側のアクセントにする。
 */
internal fun materialColors(colors: AppColorScheme, darkTheme: Boolean, accent: AppAccent): ColorScheme {
    val base = if (darkTheme) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = colors.accentSurface,
        onPrimary = colors.onAccentSurface,
        primaryContainer = colors.accentTint,
        onPrimaryContainer = colors.accentText,
        inversePrimary = accentTones(accent, !darkTheme).accent,
        secondary = colors.accentSurface,
        onSecondary = colors.onAccentSurface,
        secondaryContainer = colors.accentTint,
        onSecondaryContainer = colors.accentText,
        tertiary = colors.accentSurface,
        onTertiary = colors.onAccentSurface,
        tertiaryContainer = colors.accentTint,
        onTertiaryContainer = colors.accentText,
        background = colors.panel,
        onBackground = colors.onSurface,
        surface = colors.panel,
        onSurface = colors.onSurface,
        surfaceVariant = colors.panelChip,
        onSurfaceVariant = colors.onSurfaceMuted,
        surfaceTint = colors.panel,
        inverseSurface = colors.onSurface,
        inverseOnSurface = colors.panel,
        error = colors.errorText,
        onError = if (darkTheme) Color.Black else Color.White,
        outline = colors.controlOff,
        outlineVariant = colors.panelDivider,
        surfaceBright = colors.panel,
        surfaceDim = colors.panelChip,
        surfaceContainerLowest = colors.panel,
        surfaceContainerLow = colors.panel,
        surfaceContainer = colors.panel,
        // ライトは面が白いので確認の窓も白、ダークは重なる順に明るくする。
        surfaceContainerHigh = if (darkTheme) colors.panelChip else colors.panel,
        surfaceContainerHighest = colors.panelChip
    )
}

/**
 * アプリ全体のテーマ。`setContent{}` の直下に1枚だけ置く。
 *
 * OSのダークモードには追従しない（[isSystemInDarkTheme] を使わない）。
 * このアプリの配色はMaterialの動的配色ではなくブランド由来の独自配色で、
 * OS設定に自動で引きずられると、ユーザーの意図しないタイミングで画面が別物になる。
 * 切り替えの主導権はオプション画面に置く。アクセントの色も同じ。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AppTheme(
    darkTheme: Boolean,
    notePaperAging: Boolean = false,
    accent: AppAccent = AppAccent.Indigo,
    content: @Composable () -> Unit
) {
    // 配色は staticCompositionLocalOf で配るので、作り直すと画面全体が描き直しになる。選び直すまで同じ物を渡す。
    val colors = remember(darkTheme, accent) { appColors(darkTheme, accent) }
    val material = remember(colors) { materialColors(colors, darkTheme, accent) }
    // ダークでは常に無効。暗所配色は「明るい画面を暗くしたもの」ではなく別配色として
    // 設計されており、そこへ黄ばみ（光の当たった紙の比喩）を持ち込むと前提と衝突する。
    // → docs/dev/features/note_age_paper.md 判断5
    CompositionLocalProvider(
        LocalAppColors provides colors,
        LocalNotePaperAging provides (notePaperAging && !darkTheme)
    ) {
        MaterialTheme(colorScheme = material) {
            // M3 のテーマが波紋を配り直すので、その内側で差し替える。M3 の部品が自分で描く波紋も消す（フォーカスの印は使う側が付ける → FocusRing）。
            CompositionLocalProvider(LocalIndication provides PressTint, LocalRippleConfiguration provides null, content = content)
        }
    }
}
