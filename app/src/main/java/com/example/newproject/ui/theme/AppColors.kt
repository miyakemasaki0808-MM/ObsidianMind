package com.example.newproject.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.newproject.model.NoteField

// ---------------------------------------------------------------------------
// 1. ブランドパレット（色そのもの）
//    グラデーションやキャラクターの発光など「その色であること」に意味がある値。
//    役割トークン（§3）と違い、明暗で置き換わらない。
// ---------------------------------------------------------------------------

internal val Indigo = Color(0xFF4D3DFF)
internal val Aqua = Color(0xFF00C2FF)
internal val Coral = Color(0xFFFF6B8A)
internal val LogoNavy = Color(0xFF050E1D)
internal val VigilithSlate = Color(0xFF314158) // アイコン／起動面。黒曜石を背景から分離する月光色
internal val LogoPurple = Color(0xFF9A5CE6)   // 起動OPの背面発光（Aqua/Indigoと3色で使う）

// 「読む」画面用の低彩度版（Indigo/Aqua/Coralの彩度を3〜4割落としたもの）。
// 長時間滞在する閲覧画面では背景より本文を前に出す。
internal val MutedIndigo = Color(0xFF6E63E3)
internal val MutedAqua = Color(0xFF54B5D4)
internal val MutedCoral = Color(0xFFE28D9F)

/**
 * 読む画面の場の1色。**色と強さを分けて持つ**ため、強さ（鮮やか／淡い）ごとの値を対で持つ（→ docs/dev/features/note_typesetting.md 判断17）。
 * 淡い値は、鮮やかな値の色相を保ったまま OKLch で明度 0.94・彩度 0.025 にそろえたもの。実行時に色空間の計算は持ち込まず、規則で作った結果をここへ書く。
 * **検査は値ではなく関係を見る**（淡い値が鮮やかな値より明るく、色相がずれないこと）→ `AppColorContrastTest`。
 */
internal class ReadingGroundColor(val vivid: Color, val pale: Color)

/** ダークのノートを読む画面の場。3色の色相を残したまま夜の紺へ沈めたもの。紙（`#111A2E`）より暗い。 */
internal val DarkReadingGround: List<Color> = listOf(Color(0xFF0D1230), Color(0xFF071426), Color(0xFF140F24))

/** ライトの読む画面の場の3色（左下から右上へ流す順）。 */
internal val DefaultReadingGround: List<ReadingGroundColor> = listOf(
    ReadingGroundColor(vivid = MutedIndigo, pale = Color(0xFFE8E9FC)),
    ReadingGroundColor(vivid = MutedAqua, pale = Color(0xFFDAEFF7)),
    ReadingGroundColor(vivid = MutedCoral, pale = Color(0xFFFBE5E8))
)

// コードの色分けの色。コードの枠はテーマに関わらず暗い窓なので、明暗で値を替えない（→ docs/dev/features/note_typesetting.md §5.4）。
// どれも2つの窓（ライト・ダーク）の上で 4.5:1 を超える → AppColorContrastTest。
internal val CodeKeyword = Color(0xFFC3A6FF)
internal val CodeString = Color(0xFFA6E3A1)
internal val CodeComment = Color(0xFF7A86A0)
internal val CodeNumber = Color(0xFFF5A97F)

/** ライトのパネル色。見出しのヘイズがこの値から外れないよう、両方でここを引く。 */
private val LightPanel = Color(0xFFFDFEFF)

/**
 * 紙の地色（放置期間の段階 → 色）。**ライトのみ**。
 *
 * 相対輝度は 0.9899 / 0.9797 / 0.9554 / 0.9223 で、いずれも弱い文字トークンの基準面
 * `panelChip`（0.8772）より明るい。**この順序が崩れると既存の全テキストトークンが基準を割る**ので、
 * `AppColorContrastTest` が段階ごとの比と床の両方を強制する。
 *
 * **初期値は意図的に弱い。** 実機で見てから強めるかを決めるため、値をここ1箇所へ集約している。
 * 強める余地は `#F7F1E2`（0.8818）まで。→ `docs/dev/features/note_age_paper.md` §6
 */
internal val LightNotePaperTones = NotePaperTones(
    fresh = LightPanel,
    settling = Color(0xFFFDFDF9),
    aged = Color(0xFFFCFAF3),
    weathered = Color(0xFFFAF6EB)
)

/**
 * 冊子の紙の地色（分野）。**ライト。**
 *
 * **OKLch の L=0.93・C=0.032 を固定し、色相を 25°から60°刻み**で6つ置いた結果である
 * （→ `docs/dev/features/note_field_color.md` 判断15）。手で1色ずつ選んでいない。
 *
 * **床は本文の紙より低い。** 本文の紙は最も弱い文字トークンまで載せるので `panelChip`（0.8772）を
 * 下回れないが、**冊子の紙に載るのは `onSurface`・`onSurfaceMuted`・`errorText` だけ**である。
 * 最も厳しいのは `errorText`（0xFFCC0000）で、面の輝度の下限は **0.7527**。
 * 実値は 0.7941〜0.8155 で、いずれもこれを上回る。
 * **本文の紙の床をここへ流用しない** — 流用すると彩度が取れず、色相が sRGB の外へ出て潰れる
 * （L=0.965 では実際に2色が振り切れ、色相が最大7°ずれた）。
 *
 * **彩度は床の中で最大化してある。** これ以上上げると `errorText` が基準を割る。
 * 弱めたくなったら C だけを下げる — L を動かすと明度の揃いが崩れる。
 */
internal val LightNoteFieldTones = NoteFieldTones(
    neutral = LightPanel,
    technical = Color(0xFFFDE0DD),
    learning = Color(0xFFF2E7D0),
    business = Color(0xFFDBEEDB),
    creative = Color(0xFFD0EFF2),
    living = Color(0xFFDDE8FE),
    reflection = Color(0xFFF3E1F4)
)

/**
 * 冊子の紙の地色（分野）。**ダーク。**
 *
 * **ダークでも色相差で出す。** 年代の紙はダークで段差を作らないが（`note_age_paper` 判断5）、
 * あちらは**明度の段階**なので暗い側では床に当たる。分野は**順序を持たない色相の差**なので、
 * 明度を揃えたまま出せる。
 *
 * OKLch の L=0.314・C=0.042、色相はライトと同じ 25°から60°刻み。
 *
 * **ダークの帯は狭い。** 下は `panel`（0.0280）— これを割ると紙が背景へ沈む。
 * 上は `errorText`（0xFFFF6B6B）が 4.5:1 を保てる **0.0341** — 開けなかったページの文が読めなくなる。
 * 実値は 0.0295〜0.0323 で、**幅 0.006 の帯の中**にある。
 * **ライトと同じ L を使えない**のはこのためで、L=0.36 では6色すべてが `errorText` を割った（実測 3.84〜3.99）。
 */
internal val DarkNoteFieldTones = NoteFieldTones(
    neutral = Color(0xFF2A2D45),
    technical = Color(0xFF442926),
    learning = Color(0xFF3B3017),
    business = Color(0xFF243724),
    creative = Color(0xFF13373B),
    living = Color(0xFF273147),
    reflection = Color(0xFF3C2A3D)
)

/**
 * 結晶の宝石の色（分野）。**ライト。**（→ `docs/dev/features/reflect_crystal.md` 判断11）
 *
 * **色相は冊子の紙と同じ分野の色相**で、OKLch の L=0.62・C=0.105 を固定して置いた。`neutral` は同じ明度の灰色。
 * 宝石は紙と違い**パネルの上に置く部品**なので、明度はパネルの上で 3:1 を保つ側に寄せ、
 * 彩度はその明度で6色とも sRGB に収まる最大にした（最も狭いのは水色）。
 */
internal val LightCrystalGemTones = NoteFieldTones(
    neutral = Color(0xFF868686),
    technical = Color(0xFFBD6C66),
    learning = Color(0xFFA38131),
    business = Color(0xFF5B975E),
    creative = Color(0xFF0598A3),
    living = Color(0xFF6685C6),
    reflection = Color(0xFFA570AA)
)

/**
 * 結晶の宝石の色（分野）。**ダーク。** OKLch の L=0.74・C=0.126、色相はライトと同じ。
 * **ライトと逆に、パネルより明るく置く。** 暗いパネルの上で 3:1 を保つには明度を上げるしかない。
 * L は彩度が最も多く取れる値で、これより上でも下でも6色が sRGB に収まる彩度が下がる。
 */
internal val DarkCrystalGemTones = NoteFieldTones(
    neutral = Color(0xFFABABAB),
    technical = Color(0xFFF08A80),
    learning = Color(0xFFCEA540),
    business = Color(0xFF76C077),
    creative = Color(0xFF04C1D1),
    living = Color(0xFF84A8FB),
    reflection = Color(0xFFD38ED7)
)

/** 宝石の面の明暗。**ライト。** 3段目が [LightCrystalGemTones]（作り方は [CrystalGemShades]）。 */
internal val LightCrystalGemShades = CrystalGemShades(
    listOf(
        NoteFieldTones(
            neutral = Color(0xFFB7B7B7), technical = Color(0xFFF39D96), learning = Color(0xFFD6B365),
            business = Color(0xFF8CCA8E), creative = Color(0xFF57CBD6), living = Color(0xFF96B7FC), reflection = Color(0xFFD9A1DE)
        ),
        NoteFieldTones(
            neutral = Color(0xFF9E9E9E), technical = Color(0xFFD8847D), learning = Color(0xFFBC994B),
            business = Color(0xFF73B076), creative = Color(0xFF37B1BC), living = Color(0xFF7D9EE1), reflection = Color(0xFFBF88C4)
        ),
        LightCrystalGemTones,
        NoteFieldTones(
            neutral = Color(0xFF6F6F6F), technical = Color(0xFFA3544F), learning = Color(0xFF8A6911),
            business = Color(0xFF437F47), creative = Color(0xFF007E87), living = Color(0xFF4F6DAC), reflection = Color(0xFF8C5991)
        ),
        NoteFieldTones(
            neutral = Color(0xFF585858), technical = Color(0xFF893D39), learning = Color(0xFF705300),
            business = Color(0xFF2C6731), creative = Color(0xFF02646C), living = Color(0xFF3A5693), reflection = Color(0xFF744279)
        ),
        NoteFieldTones(
            neutral = Color(0xFF424242), technical = Color(0xFF702725), learning = Color(0xFF553F01),
            business = Color(0xFF11501B), creative = Color(0xFF024C52), living = Color(0xFF253F7A), reflection = Color(0xFF5C2C61)
        )
    )
)

/** 宝石の面の明暗。**ダーク。** 3段目が [DarkCrystalGemTones]。結晶の一覧はテーマに関わらずこの組を使う。 */
internal val DarkCrystalGemShades = CrystalGemShades(
    listOf(
        NoteFieldTones(
            neutral = Color(0xFFDEDEDE), technical = Color(0xFFFFD2CC), learning = Color(0xFFFFDA86),
            business = Color(0xFFA9F5A9), creative = Color(0xFF85F2FF), living = Color(0xFFCFDEFF), reflection = Color(0xFFFCCBFF)
        ),
        NoteFieldTones(
            neutral = Color(0xFFC4C4C4), technical = Color(0xFFFFABA2), learning = Color(0xFFE8BF5C),
            business = Color(0xFF8FDA90), creative = Color(0xFF40DBEB), living = Color(0xFFA8C3FF), reflection = Color(0xFFEEA7F2)
        ),
        DarkCrystalGemTones,
        NoteFieldTones(
            neutral = Color(0xFF929292), technical = Color(0xFFD47168), learning = Color(0xFFB48C1F),
            business = Color(0xFF5DA65F), creative = Color(0xFF06A5B3), living = Color(0xFF6C8FE0), reflection = Color(0xFFB976BD)
        ),
        NoteFieldTones(
            neutral = Color(0xFF7B7B7B), technical = Color(0xFFB95951), learning = Color(0xFF997503),
            business = Color(0xFF458E47), creative = Color(0xFF008B97), living = Color(0xFF5676C5), reflection = Color(0xFF9F5EA3)
        ),
        NoteFieldTones(
            neutral = Color(0xFF636363), technical = Color(0xFF9F413B), learning = Color(0xFF7D5E01),
            business = Color(0xFF2B7530), creative = Color(0xFF02717B), living = Color(0xFF405EAB), reflection = Color(0xFF86468B)
        )
    )
)

// 結晶の展示室（結晶の一覧）の夜の地と、その上の固定の色（→ docs/dev/features/crystal_gallery.md §5.1・判断2）。
// **テーマで変えない。** 地は何も表さない。文字と線はテーマのトークンを引かない — 引くとライトで黒い字が夜の地に乗る。
// 文字は地・ケース・選んだ枠・額のどの上でも 4.5:1、宝石は 3:1 → `AppColorContrastTest`・`NoteFieldPaletteTest`。
internal val CrystalNightGround = LogoNavy
internal val CrystalNightText = Color(0xFFE6EAF2)
internal val CrystalNightTextMuted = Color(0xFFAEB8CC)
internal val CrystalNightHeading = Color(0xFFD4DCEC)
internal val CrystalNightSentence = Color(0xFFEEF2F9)
/** 額の中の押せる根拠のノート名。 */
internal val CrystalNightLink = Color(0xFF9FD8FF)
/** 地の上端と下端ににじむ光。起動のオープニングの3色から取る。 */
internal val CrystalNightGlowTop = Indigo.copy(alpha = 0.24f)
internal val CrystalNightGlowBottom = Aqua.copy(alpha = 0.10f)
/** ガラスのケースの面（上から下へ）と縁・映り込み。縁は月光の銀（金は学習の宝石の色に当たる → 判断5）。 */
internal val CrystalCaseFaceTop = Color.White.copy(alpha = 0.065f)
internal val CrystalCaseFaceBottom = Color.White.copy(alpha = 0.015f)
internal val CrystalCaseRim = Color(0xFFBECDEB).copy(alpha = 0.17f)
internal val CrystalCaseGleam = Color.White.copy(alpha = 0.13f)
internal val CrystalCaseHeadingLine = Color(0xFFC9D6F2).copy(alpha = 0.35f)
/** 開いている宝石の枠に敷く面。今の ▲ の代わりに、どれを開いているかを示す。 */
internal val CrystalSelectedCell = Color.White.copy(alpha = 0.075f)
/** 開いた額の地（上から下へ）・二重線・四隅の菱形。 */
internal val CrystalDetailTop = Color(0xFF162040).copy(alpha = 0.92f)
internal val CrystalDetailBottom = Color(0xFF080F20).copy(alpha = 0.95f)
internal val CrystalDetailFrameOuter = Color(0xFFCDDAF5).copy(alpha = 0.30f)
internal val CrystalDetailFrameInner = Color(0xFFCDDAF5).copy(alpha = 0.13f)
internal val CrystalDetailDiamond = Color(0xFFD7E1F7)

// ---------------------------------------------------------------------------
// 2. 明暗それぞれの実体
//    値を書くのはここだけ。§3のトークンは、現在のテーマからこれを引くだけの窓口。
// ---------------------------------------------------------------------------

internal val LightAppColors = AppColorScheme(
    panel = LightPanel,
    notePaper = LightNotePaperTones,
    noteField = LightNoteFieldTones,
    crystalGem = LightCrystalGemShades,
    codePanel = Color(0xFFF1F4F8),
    panelTinted = Color(0xFFF7F3FF),
    panelBlue = Color(0xFFF0F4FF),
    panelChip = Color(0xFFEEF0FF),
    panelRow = Color(0xFFF3F4FB),
    panelBubble = Color(0xFFF0F2FB),
    skeletonBase = Color(0xFFECEEF6),
    skeletonHighlight = Color(0xFFF6F7FB),
    panelDivider = Color(0xFFD6DDF5),
    panelDividerStrong = Color(0xFFB0BBEE),
    chatDivider = Color(0xFFE6E9F5),
    contentDivider = Color(0xFFCCCCCC),
    checkboxOutline = Color(0xFFAAAAAA),
    onSurface = Color(0xFF202124),
    // 弱い文字の基準面は `panel` ではなく **`panelChip #EEF0FF`**（文字を載せる面のうち
    // 最も暗い）。`panel` で測ると、同じトークンが別の面へ載った瞬間に基準を割る。
    // 以下の比は panelChip 上の値で、より明るい面ではこれより良くなる。
    onSurfaceMuted = Color(0xFF555555),   // 6.58
    onSurfaceSubtle = Color(0xFF666666),  // 5.07
    // #6E6E6E がちょうど4.50なので、端数で割らないよう1段暗い値を採る。
    onSurfaceFaint = Color(0xFF6D6D6D),   // 4.57
    // 一覧の更新日時。青みは残したいので色相228を保ったまま明度だけ下げた。
    onSurfaceMetaBlue = Color(0xFF656C85), // 4.59
    onVibrant = Color.White,
    onVibrantMuted = Color(0xFFEAF7FF),
    linkText = Color(0xFF2563EB),
    readingAccent = Color(0xFF6054DE),
    readingPlateRim = Color.Transparent,
    readingPlateLight = Color.Transparent,
    readingCard = Color(0xFFF0F4FF),
    readingChip = Color(0xFFF1F3F6),
    readingBadge = Color(0xFFEBE9FC),
    codeWindow = Color(0xFF0F1626),
    onCodeWindow = Color(0xFFD7DEEA),
    codeWindowLabel = Color(0xFF8E9AB0),
    codeWindowRule = Color(0x14FFFFFF),
    calloutFaces = CalloutFaceTones(
        summary = CalloutFaceTone(surface = Color(0xFFEEF1F7), title = Color(0xFF4A5A78)),
        question = CalloutFaceTone(surface = Color(0xFFF3F1FF), title = Color(0xFF6054DE)),
        example = CalloutFaceTone(surface = Color(0xFFEAF5F2), title = Color(0xFF0C796C)),
        caution = CalloutFaceTone(surface = Color(0xFFFBF3E2), title = Color(0xFF8A6414))
    ),
    formBoxes = FormBoxTones(
        purpose = FormBoxTone(surface = Color(0xFFF3F1FF), title = Color(0xFF6054DE)),
        caution = FormBoxTone(surface = Color(0xFFFBF3E2), title = Color(0xFF8A6414)),
        info = FormBoxTone(surface = Color(0xFFF6F7FA), title = Color(0xFF555555)),
        status = FormBoxTone(surface = Color(0xFFEAF5F2), title = Color(0xFF0C796C))
    ),
    pointCard = Color(0xFFF4F3FD),
    onPointBadge = Color(0xFFFFFFFF),
    introBand = Color(0xFF2B2470),
    onIntroBand = Color(0xFFFFFFFF),
    errorText = Color(0xFFCC0000),
    errorSurface = Color(0xFFCC0000),
    onErrorSurface = Color.White,      // #CC0000 上で 5.89
    // 記号なので基準は3:1（→ ui_design_principles）。白は緑 #109384 上で 3.80、
    // 赤 #CC0000 上で 5.89 と両バッジで通る。黒だと緑5.53／赤3.57で通りはするが、
    // 小さな塗りの中に黒の記号を置くと面積の大半が黒く見えて重い。
    onStatusBadge = Color.White,
    dangerAction = Color(0xFFD32F2F),
    onDangerAction = Color.White,      // #D32F2F 上で 4.98
    successMark = Color(0xFF4CAF50),
    failureMark = Color(0xFFEF5350),
    // 見出し2色は 11sp Bold なのでAAの大文字例外に入らず、4.5:1 が要る。
    // 実際に載るのは `panelBlue`（RelatedTab のカード）。下の比は基準面 panelChip の値。
    // どちらも色相を1度も動かさずに済ませた（見分けの根拠が色相の差だけのため）。
    relatedHeading = Color(0xFF6054DE), // 色相245を保ち彩度100→68・明度72→60。4.85
    aiHeading = Color(0xFF0C796C),      // 色相173を保ち明度40→26。彩度は据え置き。4.67
    accentText = Indigo,
    accentSurface = Indigo,
    onAccentSurface = Color.White,
    // 透過のままだとグラデーションが透けて、白文字のコントラストが下地しだいで
    // 3.98〜6.13 に動く（Aqua停止色の上で基準割れ）。ダークは既に不透明なので揃える。
    accentGlass = Indigo,
    navBar = Indigo,
    navIndicator = Aqua,
    onNavIndicator = LogoNavy,
    buttonPrimary = Color(0xFFFF3D71),
    // 旧 #16B8A6 は白面で 2.46 しかなく、輪郭が見つからなかった（非文字基準は3:1）。
    // 色相173を保ったまま明度を下げて 3.76 へ。塗りは暗くするほど白面で見つけやすくなるが、
    // 黒ラベルは逆に読みにくくなるため、両方を満たす帯（相対輝度 0.175〜0.297）の中央を採る。
    buttonSecondary = Color(0xFF109384),
    buttonAi = Indigo,
    // ラベルは塗りごとに変える。省略するとMaterial3の既定 onPrimary（純白）が効き、
    // ピンク3.41／緑2.49までコントラストが落ちる（AAは4.5:1）。Indigoだけ白が正しい。
    onButtonPrimary = Color(0xFF000000),   // #FF3D71 上で 6.16
    onButtonSecondary = Color(0xFF000000), // #109384 上で 5.53
    onButtonAi = Color.White,              // #4D3DFF 上で 6.13
    // グラデーション直上のボタンは、**塗りの色をどう選んでも境界を出せない**。
    // AppGradient の停止色は相対輝度 0.121〜0.458 に散っており、全停止色に対し
    // 3:1 を満たすには L<=0.007（ほぼ黒）か L>=1.47（存在しない）しかない。
    // 実測でも3役すべてが 1.00〜1.40 で、ButtonAi は Indigo 停止色の上で 1.00（同色）。
    // したがって輪郭線で境界を作る（WCAG 1.4.11 は隣接する輪郭でも可）。
    // LogoNavy は最も不利な Indigo 停止色に対して 3.15、Reading側で 4.19。
    // 見出しの背後は**暗くせず、白で霞ませる**。暗幕は帯として重く出てしまうため。
    // 白を薄く重ねると停止色が持ち上がり、そこへ濃い文字を置ける
    // （白文字と違い、濃い側は Indigo 停止色でも余裕がある）。
    // α=0.35 での最悪はIndigo上で タイトル6.15／副題5.12。
    gradientHeaderScrim = LightPanel.copy(alpha = 0.35f),
    // ヘイズの上に置く文字。ロゴの濃紺で見出しの性格を残す。
    onGradientHeaderTitle = LogoNavy,
    onGradientHeaderSubtitle = Color(0xFF202124),
    buttonOutlineOnGradient = LogoNavy,
    appGradientStops = listOf(Indigo, Aqua, Coral),
    readingGradientStops = DefaultReadingGround.map { it.vivid },
    readingGroundVividStops = DefaultReadingGround.map { it.vivid },
    readingGroundPaleStops = DefaultReadingGround.map { it.pale }
)

/**
 * ダーク。土台は背景 #1A1C2E ／面 #2A2D45 の暗色配色で、目視を通った値から広げている。
 *
 * 文字・アイコンは面に対して4.5:1、塗りボタンは3:1（輪郭）＋ラベル4.5:1を満たす。
 * 数値は `AppColorContrastTest` で固定している。
 */
internal val DarkAppColors = AppColorScheme(
    panel = Color(0xFF2A2D45),
    // ダークでは段階を作らない（判断5）。全段階を panel と同値にして演出を殺す。
    // 読む画面の紙は夜の紺（→ note_typesetting §5.6）。ダークでは段階を作らない（判断5）。
    notePaper = NotePaperTones.uniform(Color(0xFF111A2E)),
    noteField = DarkNoteFieldTones,
    crystalGem = DarkCrystalGemShades,
    codePanel = Color(0xFF202234),
    panelTinted = Color(0xFF2B2740),
    panelBlue = Color(0xFF22273F),
    panelChip = Color(0xFF2E3350),
    panelRow = Color(0xFF262A40),
    panelBubble = Color(0xFF242840),
    skeletonBase = Color(0xFF242840),
    skeletonHighlight = Color(0xFF30354F),
    panelDivider = Color(0xFF3A3F5F),
    panelDividerStrong = Color(0xFF4A5178),
    chatDivider = Color(0xFF343A56),
    contentDivider = Color(0xFF444A66),
    checkboxOutline = Color(0xFF6E7699),
    onSurface = Color(0xFFE6EAF2),
    onSurfaceMuted = Color(0xFFC3C9DA),
    onSurfaceSubtle = Color(0xFFB4BACD),
    // 3段階へ統合した際、旧 onSurfaceHint #99A1B8／onSurfaceDisabled #949CB4 は
    // ここへ寄せた。暗面では床が無いぶん余裕があるが、明暗で段数を揃える。
    onSurfaceFaint = Color(0xFFA6ADC2),
    onSurfaceMetaBlue = Color(0xFF9AA2BC),
    onVibrant = Color.White,
    onVibrantMuted = Color(0xFFC6D3E6),
    linkText = Color(0xFF7BA6FF),
    readingAccent = Color(0xFFA79EFF),
    readingPlateRim = Color(0x0FFFFFFF),
    readingPlateLight = Color(0x0D96AFFF),
    readingCard = Color(0xFF18233A),
    readingChip = Color(0xFF1B2640),
    readingBadge = Color(0xFF2B2D5C),
    // ダークでは紙より暗い窓にする（紙の上の部品を紙より明るくする順の例外 → note_typesetting 判断14）。
    codeWindow = Color(0xFF070C18),
    onCodeWindow = Color(0xFFD7DEEA),
    codeWindowLabel = Color(0xFF8E9AB0),
    codeWindowRule = Color(0x14FFFFFF),
    calloutFaces = CalloutFaceTones(
        summary = CalloutFaceTone(surface = Color(0xFF18233A), title = Color(0xFFA9BBDD)),
        question = CalloutFaceTone(surface = Color(0xFF1C2244), title = Color(0xFFA99CFF)),
        example = CalloutFaceTone(surface = Color(0xFF12302C), title = Color(0xFF5FD0C0)),
        caution = CalloutFaceTone(surface = Color(0xFF2E2614), title = Color(0xFFE3B85A))
    ),
    formBoxes = FormBoxTones(
        purpose = FormBoxTone(surface = Color(0xFF1C2244), title = Color(0xFFA79EFF)),
        caution = FormBoxTone(surface = Color(0xFF2E2614), title = Color(0xFFE3B85A)),
        info = FormBoxTone(surface = Color(0xFF16203A), title = Color(0xFFC3C9DA)),
        status = FormBoxTone(surface = Color(0xFF12302C), title = Color(0xFF5FD0C0))
    ),
    pointCard = Color(0xFF1C233D),
    // 藍が明るいので、白ではなく夜の紙の色で字を置く。
    onPointBadge = Color(0xFF111A2E),
    introBand = Color(0xFF2B2470),
    onIntroBand = Color(0xFFFFFFFF),
    errorText = Color(0xFFFF6B6B),
    // 暗所の赤は明るいので、その上に載る文字は黒。白のままだと 2.78 まで落ちる。
    errorSurface = Color(0xFFFF6B6B),
    onErrorSurface = Color(0xFF000000), // #FF6B6B 上で 7.57
    // ダークの塗りは明るいので、記号は黒でないと通らない（白は緑2.49／赤2.78で
    // 3:1 すら割る）。**明暗で反転する**トークンのひとつ。
    onStatusBadge = Color(0xFF000000), // 緑 #16B8A6 上で 8.44、赤 #FF6B6B 上で 7.57
    dangerAction = Color(0xFFFF7A7A),
    onDangerAction = Color(0xFF000000), // #FF7A7A 上で 8.32
    successMark = Color(0xFF66BB6A),
    failureMark = Color(0xFFEF5350),
    relatedHeading = Color(0xFFA79EFF),
    aiHeading = Color(0xFF3FD9C6),
    // 文字は塗りより明るくする必要がある（#8A80FF は暗面で 4.24 で、塗りの3:1は満たすが
    // 文字の4.5:1には届かない）。テキスト用は #A79EFF（5.76）。
    accentText = Color(0xFFA79EFF),
    accentSurface = Color(0xFF8A80FF),
    onAccentSurface = Color(0xFF000000),
    // 透過のままだと暗い面に沈んで輪郭が出ないため、不透明の濃紫にする（白文字で 8.64）。
    accentGlass = Color(0xFF4A4480),
    navBar = Color(0xFF232640),
    navIndicator = Aqua,
    onNavIndicator = LogoNavy,
    // ピンクと緑は暗面でも基準を満たすため据え置き。IndigoだけAAを割る（2.83）ので
    // 色相245・彩度100を保ったまま明度を62%→75%へ上げた明るい版を使う。
    buttonPrimary = Color(0xFFFF3D71),
    buttonSecondary = Color(0xFF16B8A6),
    buttonAi = Color(0xFF8A80FF),
    // 暗面では塗りが明るくなるため、3役ともラベルは黒で統一できる。
    onButtonPrimary = Color(0xFF000000),
    onButtonSecondary = Color(0xFF000000),
    onButtonAi = Color(0xFF000000),
    // ダークのグラデーションは明度で沈めてあるため、3役の塗り自体が停止色に対し
    // 4.45〜6.10 を確保できている。輪郭線を足すと明るい環を描くことになるので置かない。
    // 「置かなくて足りている」ことは AppColorContrastTest が確かめる。
    // ダークのグラデーションは明度で沈めてあり、白文字も副題も元から基準を満たす。
    // 霞ませる必要が無いので何も敷かず、文字も白のまま据え置く。
    // 「足りているから置かない」ことは AppColorContrastTest が確かめる。
    gradientHeaderScrim = Color.Transparent,
    onGradientHeaderTitle = Color.White,
    onGradientHeaderSubtitle = Color(0xFFC6D3E6),
    buttonOutlineOnGradient = Color.Transparent,
    // 3色の色相は捨てずに暗所へ残す。明るい面をそのまま暗くすると濁るので、
    // 彩度ではなく明度で沈める（縁だけに残す案は見送り → features/dark_mode.md 判断3）。
    appGradientStops = listOf(Color(0xFF231E4A), Color(0xFF13253A), Color(0xFF33202C)),
    // 「読む」画面はさらに静かに。触る画面との性質の差はダークでも保つ。
    readingGradientStops = listOf(Color(0xFF1C1B33), Color(0xFF151E2C), Color(0xFF261B24)),
    // ノートを読む画面の場は夜の紺。3色の色相を残したまま紺へ沈める。強さの設定はダークでは効かないので両方同じ。
    readingGroundVividStops = DarkReadingGround,
    readingGroundPaleStops = DarkReadingGround
)

// ---------------------------------------------------------------------------
// 3. 役割トークン（画面はこれだけを見る）
//    現在のテーマから引くだけの窓口。@Composable にすることで、
//    既存の呼び出し側を1行も変えずにテーマ追従へ切り替えられる。
// ---------------------------------------------------------------------------

private inline val current: AppColorScheme
    @Composable @ReadOnlyComposable get() = LocalAppColors.current

// -- 面 --
internal val Panel: Color @Composable @ReadOnlyComposable get() = current.panel

/** 冊子の紙の地色を分野から引く。**未判定と「該当なし」は `panel` と同値。** */
@Composable
@ReadOnlyComposable
internal fun noteFieldPaper(field: NoteField?): Color = current.noteField.color(field)

/** 結晶の宝石の色を分野から引く。**分野が分からなければ灰色**（→ reflect_crystal 判断11）。 */
@Composable
@ReadOnlyComposable
internal fun crystalGemColor(field: NoteField?): Color = current.crystalGem.base.color(field)

/** ✨タブの宝石の明暗。今のテーマの組（→ crystal_gallery §5.6）。 */
internal val ThemeCrystalGemShades: CrystalGemShades @Composable @ReadOnlyComposable get() = current.crystalGem
internal val CodePanel: Color @Composable @ReadOnlyComposable get() = current.codePanel
internal val PanelTinted: Color @Composable @ReadOnlyComposable get() = current.panelTinted
internal val PanelBlue: Color @Composable @ReadOnlyComposable get() = current.panelBlue
internal val PanelChip: Color @Composable @ReadOnlyComposable get() = current.panelChip
internal val PanelRow: Color @Composable @ReadOnlyComposable get() = current.panelRow
internal val PanelBubble: Color @Composable @ReadOnlyComposable get() = current.panelBubble
internal val SkeletonBase: Color @Composable @ReadOnlyComposable get() = current.skeletonBase
internal val SkeletonHighlight: Color @Composable @ReadOnlyComposable get() = current.skeletonHighlight

// -- 罫線 --
internal val PanelDivider: Color @Composable @ReadOnlyComposable get() = current.panelDivider
internal val PanelDividerStrong: Color @Composable @ReadOnlyComposable get() = current.panelDividerStrong
internal val ChatDivider: Color @Composable @ReadOnlyComposable get() = current.chatDivider
internal val ContentDivider: Color @Composable @ReadOnlyComposable get() = current.contentDivider
internal val CheckboxOutline: Color @Composable @ReadOnlyComposable get() = current.checkboxOutline

// -- 文字 --
internal val OnSurface: Color @Composable @ReadOnlyComposable get() = current.onSurface
internal val OnSurfaceMuted: Color @Composable @ReadOnlyComposable get() = current.onSurfaceMuted
internal val OnSurfaceSubtle: Color @Composable @ReadOnlyComposable get() = current.onSurfaceSubtle
internal val OnSurfaceFaint: Color @Composable @ReadOnlyComposable get() = current.onSurfaceFaint
internal val OnSurfaceMetaBlue: Color @Composable @ReadOnlyComposable get() = current.onSurfaceMetaBlue
internal val OnVibrant: Color @Composable @ReadOnlyComposable get() = current.onVibrant
internal val OnVibrantMuted: Color @Composable @ReadOnlyComposable get() = current.onVibrantMuted
internal val LinkText: Color @Composable @ReadOnlyComposable get() = current.linkText
internal val ReadingAccent: Color @Composable @ReadOnlyComposable get() = current.readingAccent
internal val ReadingPlateRim: Color @Composable @ReadOnlyComposable get() = current.readingPlateRim
internal val ReadingPlateLight: Color @Composable @ReadOnlyComposable get() = current.readingPlateLight
internal val ReadingCard: Color @Composable @ReadOnlyComposable get() = current.readingCard
internal val ReadingChip: Color @Composable @ReadOnlyComposable get() = current.readingChip
internal val ReadingBadge: Color @Composable @ReadOnlyComposable get() = current.readingBadge
internal val CodeWindow: Color @Composable @ReadOnlyComposable get() = current.codeWindow
internal val OnCodeWindow: Color @Composable @ReadOnlyComposable get() = current.onCodeWindow
internal val CodeWindowLabel: Color @Composable @ReadOnlyComposable get() = current.codeWindowLabel
internal val CodeWindowRule: Color @Composable @ReadOnlyComposable get() = current.codeWindowRule
internal val CalloutFaces: CalloutFaceTones @Composable @ReadOnlyComposable get() = current.calloutFaces
internal val FormBoxes: FormBoxTones @Composable @ReadOnlyComposable get() = current.formBoxes
internal val PointCard: Color @Composable @ReadOnlyComposable get() = current.pointCard
internal val OnPointBadge: Color @Composable @ReadOnlyComposable get() = current.onPointBadge
internal val IntroBand: Color @Composable @ReadOnlyComposable get() = current.introBand
internal val OnIntroBand: Color @Composable @ReadOnlyComposable get() = current.onIntroBand

// -- 意味色 --
internal val ErrorText: Color @Composable @ReadOnlyComposable get() = current.errorText
internal val ErrorSurface: Color @Composable @ReadOnlyComposable get() = current.errorSurface
internal val OnErrorSurface: Color @Composable @ReadOnlyComposable get() = current.onErrorSurface
internal val OnStatusBadge: Color @Composable @ReadOnlyComposable get() = current.onStatusBadge
internal val DangerAction: Color @Composable @ReadOnlyComposable get() = current.dangerAction
internal val OnDangerAction: Color @Composable @ReadOnlyComposable get() = current.onDangerAction
internal val SuccessMark: Color @Composable @ReadOnlyComposable get() = current.successMark
internal val FailureMark: Color @Composable @ReadOnlyComposable get() = current.failureMark
internal val RelatedHeading: Color @Composable @ReadOnlyComposable get() = current.relatedHeading
internal val AiHeading: Color @Composable @ReadOnlyComposable get() = current.aiHeading
internal val AccentText: Color @Composable @ReadOnlyComposable get() = current.accentText
internal val AccentSurface: Color @Composable @ReadOnlyComposable get() = current.accentSurface
internal val OnAccentSurface: Color @Composable @ReadOnlyComposable get() = current.onAccentSurface
internal val AccentGlass: Color @Composable @ReadOnlyComposable get() = current.accentGlass

// -- ナビゲーション --
internal val NavBar: Color @Composable @ReadOnlyComposable get() = current.navBar
internal val NavIndicator: Color @Composable @ReadOnlyComposable get() = current.navIndicator
internal val OnNavIndicator: Color @Composable @ReadOnlyComposable get() = current.onNavIndicator

// -- ボタン --
// ボタン配色の3役ルール（これ以外の色をボタンに使わない）:
//   ButtonPrimary（ピンク）＝画面の主アクション
//   ButtonSecondary（緑）＝補助・代替アクション
//   ButtonAi（Indigo系）＝AI生成系アクション
//   ※ナビ（戻る等）はOutlinedButtonで控えめに
//   ※同一画面にAI系ボタンが複数並ぶ場合は、主たる方をButtonPrimaryにして識別性を優先する
//   ※ラベル色（OnButton*）は必ず明示して渡すこと（理由は LightAppColors のコメント）
internal val ButtonPrimary: Color @Composable @ReadOnlyComposable get() = current.buttonPrimary
internal val ButtonSecondary: Color @Composable @ReadOnlyComposable get() = current.buttonSecondary
internal val ButtonAi: Color @Composable @ReadOnlyComposable get() = current.buttonAi
internal val OnButtonPrimary: Color @Composable @ReadOnlyComposable get() = current.onButtonPrimary
internal val OnButtonSecondary: Color @Composable @ReadOnlyComposable get() = current.onButtonSecondary
internal val OnButtonAi: Color @Composable @ReadOnlyComposable get() = current.onButtonAi

/**
 * グラデーション直上に置く塗りボタンに付ける輪郭線。
 *
 * **パネルの上に載るボタンには付けない。** そちらは塗り自身が3:1を満たしており、
 * 足すと理由のない線が増える。付ける対象は現在5箇所（さがす2・ノート2・AI 1）で、
 * どれも `AppGradient` / `ReadingGradient` を直接の背景にしている。
 */
// -- グラデーション見出し（`GradientHeader` だけが使う） --
/** 見出しの背後へ薄く敷く面。ライトは白のヘイズ、ダークは透明。 */
internal val GradientHeaderScrim: Color
    @Composable @ReadOnlyComposable get() = current.gradientHeaderScrim
internal val OnGradientHeaderTitle: Color
    @Composable @ReadOnlyComposable get() = current.onGradientHeaderTitle
internal val OnGradientHeaderSubtitle: Color
    @Composable @ReadOnlyComposable get() = current.onGradientHeaderSubtitle

internal val ButtonOutlineOnGradient: Color
    @Composable @ReadOnlyComposable get() = current.buttonOutlineOnGradient

// -- 背景 --
internal val AppGradient: Brush @Composable @ReadOnlyComposable get() = current.appGradient

/** 起動の画面と冊子の地（低彩度の3色）。ノートを読む画面の地は [ReadingGround] で、強さの設定はこちらに効かない。 */
internal val ReadingGradient: Brush @Composable @ReadOnlyComposable get() = current.readingGradient

/**
 * ノートを読む画面（本文の紙と机の帯）の地。ライトは強さをオプションで選び、既定は淡い（→ [readingGroundVivid]・docs/dev/features/note_typesetting.md 判断17）。
 * ライトで鮮やかにしたときは [ReadingGradient] と同じ色になる。ダークは強さによらず夜の紺（→ 同 §5.6）。
 */
internal val ReadingGround: Brush
    @Composable @ReadOnlyComposable get() = if (readingGroundVivid()) current.readingGroundVivid else current.readingGroundPale

/** ノートを読む画面の地（[ReadingGround]）の停止色。地の上に重なる部品を、地の続きとして塗るときに使う（→ [diagonalGradientOver]）。 */
internal val ReadingGroundStops: List<Color>
    @Composable @ReadOnlyComposable get() = if (readingGroundVivid()) current.readingGroundVividStops else current.readingGroundPaleStops

