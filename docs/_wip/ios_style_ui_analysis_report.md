# Vigilith AI — iOS風UI刷新 分析・改善提案レポート

**対象アプリ:** Vigilith AI（`com.vigilith.ai` / `minSdk 26` / Jetpack Compose BOM `2024.09.03`）
**検討基盤:** [ios_style_ui_mock_plan](ios_style_ui_mock_plan.md) および関連する既存設計正本
**分析視点:** iOS エンジニア × UI/UX デザイナー
**制約:** 本レポートは分析・改善提案とモック基準の定義を目的とし、製品 Kotlin コードおよびテストコードには一切変更を加えていない。

---

## 1. エグゼクティブサマリー（現状診断と刷新の方向性）

### 現状診断：なぜ「中身は洗練され、外殻だけ試作品に見える」のか

Vigilith AI の現在のコードベースを精査すると、**読む体験の中核**である [note_typesetting](../dev/features/note_typesetting.md)（層1〜層3の組版プレート・技術書/読書ノート部品・ダークの夜の紺）と [crystal_gallery](../dev/features/crystal_gallery.md)（16面切り子・OKLch 6段明暗・単一時計による展示室）は、設計書・実コード・JVM/UI テストのいずれを見ても高い完成度に達している。

一方で、それらを包む**外殻（クローム）**は、次の4つの構造的要因によって「Android 試作品感」を残している。

1. **多色競合（Multi-Hue Competition）**: [AppColors.kt](../../app/src/main/java/com/example/newproject/ui/theme/AppColors.kt) のライト配色では、3色原色グラデーション（`AppGradient`: `#4D3DFF` / `#00C2FF` / `#FF6B8A`）、不透明 Indigo のナビバー（`navBar` `#4D3DFF`）、Aqua ピル（`navIndicator` `#00C2FF`）、蛍光ピンク（`buttonPrimary` `#FF3D71`）、緑（`buttonSecondary` `#109384`）、濃紺 1dp 枠線（`buttonOutlineOnGradient` `#050E1D`）が1画面内に同時出現し、視線の主役を奪い合っている。
2. **OS カラー絵文字の全面依存**: [`AppDestination`](../../app/src/main/java/com/example/newproject/ui/AppScaffold.kt)（`📄🔎🔗✨⚙️` + `SPREAD_TAB_EMOJI` `📖`）、[`OptionsScreen`](../../app/src/main/java/com/example/newproject/ui/screen/OptionsScreen.kt)（`📁🗄🌙☀️📜🎨`）、[`NoteActionButtons`](../../app/src/main/java/com/example/newproject/ui/screen/NoteReaderTab.kt)（`📚`）、[`sectionBatchEntrySymbol`](../../app/src/main/java/com/example/newproject/domain/SectionBatchStatus.kt)（`💬⏳`）、[`SearchTab`](../../app/src/main/java/com/example/newproject/ui/screen/SearchScreen.kt)（`🔎🕐`）、[`RelatedNotesPanel`](../../app/src/main/java/com/example/newproject/ui/screen/RelatedTab.kt)（`🔗`）、[`SummaryPanel`](../../app/src/main/java/com/example/newproject/ui/screen/AiTab.kt)（`📝`）がシステム絵文字を描画しており、線幅・角丸・単色性が統一されていない。なお、すでに [`CalloutIcon`](../../app/src/main/java/com/example/newproject/ui/markdown/CalloutLabel.kt) や [`CrystalTitleMark`](../../app/src/main/java/com/example/newproject/ui/screen/CrystalViews.kt) には外部ライブラリ不要の自前ベクター描画パターンが確立している。
3. **重たい帯・枠・独立カード**: [`GradientHeader`](../../app/src/main/java/com/example/newproject/ui/component/GradientHeader.kt) は原色背景上で文字を成立させるための白霞（`GradientHeaderScrim` α=0.35 + `SCRIM_FADE_HEIGHT` 10dp）を常時敷き、右上操作には不透明塗りの `IconPill`（`40.dp` 円）を並べている。また設定リストは1項目ずつ独立カード＋ `10.dp` 間隔＋Material 3 の太枠 `Switch` で構成され、視覚ノイズが多い。
4. **「読む面」以外の一貫した引き算の欠如**: 組版プレートは静かな `ReadingGround`（ライト淡3色 / ダーク夜の紺）へ移行済みだが、タブバー・ヘッダー・アクションボタン・他タブは初期の原色クロームのまま取り残されている。

### 刷新の方向性

iOS 標準アプリ（Apple Notes / Apple Music / 設定）の持つ**「地の約95%を無彩色（または極淡地）に沈め、ブランドアクセントを1色に絞り、統一線画・余白・極細ヘアラインで階層を作る」**設計言語を、外部ライブラリ追加なし・`minSdk 26` 互換・Vigilith 固有の**佇まいのチャネル割り当て**および **WCAG 2.1 AA 強制テスト体系**と両立する形で取り込む。

---

## 2. 現行コードベース・テスト・設計正本の精査結果（根拠付き分析）

### 2.1 テーマ・色トークン・形状基盤

| 対象ファイル | 主要シンボル・現行値 | 精査から見えた設計上の事実 |
|---|---|---|
| [AppColors.kt](../../app/src/main/java/com/example/newproject/ui/theme/AppColors.kt) | `LightAppColors`, `DarkAppColors`, `DefaultReadingGround`, `DarkReadingGround`, `LightNotePaperTones`, `LightNoteFieldTones`, `DarkNoteFieldTones`, `CrystalNightGround`, `noteFieldPaper` | ライトは `panel` `#FDFEFF` に対して補助面が `#F0F4FF`（`panelBlue`）・`#EEF0FF`（`panelChip`・相対輝度 `0.8772`）。弱い文字は `onSurfaceFaint` `#6D6D6D` が `panelChip` 上で `4.57:1` を確保する「AA の床」になっている。ダークは通常画面が `#2A2D45`（`panel`）/`#232640`（`navBar`）である一方、読む画面だけ `notePaper` `#111A2E`・`readingCard` `#18233A`・`DarkReadingGround` `[#0D1230, #071426, #140F24]` の夜の紺へ分離されている。 |
| [AppTheme.kt](../../app/src/main/java/com/example/newproject/ui/theme/AppTheme.kt) | `AppColorScheme`, `AppTheme`, `notePaperColor`, `readingGroundVivid` | `AppTheme` は `isSystemInDarkTheme()` を使わずオプション画面で明暗を切り替え、`LocalAppColors`・`LocalNotePaperAging`・`LocalReadingGroundVivid` を供給する。`MaterialTheme` の `colorScheme` は `Snackbar`/`AlertDialog`/`BottomSheet` の浮き防止に最小限だけ渡しており、3役ボタンは M3 `primary`/`secondary` に写像していない。 |
| [AppShapes.kt](../../app/src/main/java/com/example/newproject/ui/theme/AppShapes.kt) | `ReadingSurfaceShape`, `BrowsingSheetShape` | `ReadingSurfaceShape = RoundedCornerShape(16.dp)`（読む面）と `BrowsingSheetShape = RoundedCornerShape(2.dp)`（眺める面＝冊子）が役割チャネルとして厳格に分離されている。 |

### 2.2 外殻・共通部品・アイコン先行事例

| 対象ファイル | 主要シンボル・現行値 | 精査から見えた設計上の事実 |
|---|---|---|
| [AppScaffold.kt](../../app/src/main/java/com/example/newproject/ui/AppScaffold.kt) | `AppScaffold`, `AppDestination`, `RailItem`, `showsRail`, `overlaysRail`, `TabRail`, `ScaffoldLayout`, `RailCover` | Expanded 幅では左 `NavigationRail`、非 Expanded では下部 `NavigationBar` を出し、手動 `Layout`（`ScaffoldLayout`）により `body` を最初の子として組み立て `rememberSaveable` の呼び出し位置を維持している。`railMeasure` と `probe`・`RailCover` によりレール有無に関わらず本文領域 `ReaderRegion` を安定計測する。`SnackbarHost` はボトムバー表示時に `bottom = 84.dp`、非表示時に `16.dp` の余白を取る。 |
| [GradientHeader.kt](../../app/src/main/java/com/example/newproject/ui/component/GradientHeader.kt) | `GradientHeader`, `headerTrailingBesideTitle`, `screenContentPadding`, `bleedScreenPadding`, `screenHorizontalPadding`, `SCRIM_FADE_HEIGHT` | `SCREEN_HORIZONTAL_PADDING = 20.dp`。`bleedHorizontally` で左右余白の外へ広げ、文字領域に `GradientHeaderScrim` を敷いた後 `SCRIM_FADE_HEIGHT = 10.dp` の縦フェードを出す。`HeaderTitleRow` は `heightIn(min = ICON_PILL_SIZE)` を持ち、`headerTrailingBesideTitle` で 1 行タイトルとボタンが収まらない場合のみボタンを次行へ回す。 |
| [NoteComponents.kt](../../app/src/main/java/com/example/newproject/ui/component/NoteComponents.kt) | `IconPill`, `ICON_PILL_SIZE`, `NoteContentPanel`, `EmptyPlacePanel`, `readingPlateLook`, `ReadingPlateLook` | `IconPill` は `40.dp` 円（`label != null` 時のみ横長）、`AccentGlass` 塗り＋ `OnVibrant` 文字。`NoteContentPanel` は `floating = true` で `PLATE_ELEVATION = 4.dp`・`ReadingSurfaceShape`・`ReadingPlateRim`・`ReadingPlateLight` を持ち、`floating = false`（全画面）で全てオフにする。 |
| [CalloutLabel.kt](../../app/src/main/java/com/example/newproject/ui/markdown/CalloutLabel.kt) | `CalloutIcon`, `calloutIconPath` | 外部アイコン集を使わず `24×24` 座標の SVG パス文字列を `PathParser().parsePathString(...).toPath()` で変換し、`Canvas` に `Stroke(width = 2f, cap = StrokeCap.Round, join = StrokeJoin.Round)` で描く実装パターンがすでに存在する。 |
| [OptionRow.kt](../../app/src/main/java/com/example/newproject/ui/component/OptionRow.kt) | `OptionRow` | `Panel` 背景・角丸 `12.dp`・`padding(16.dp)`・絵文字 `22.sp`・太字タイトル `16.sp`・`OnSurfaceFaint` `12.sp` 副題で構成。シェブロン `›` は持たない。 |
| [ModeToggleChip.kt](../../app/src/main/java/com/example/newproject/ui/component/ModeToggleChip.kt) | `ModeToggleChip` | `height(40.dp)`・`RoundedCornerShape(20.dp)`・`ButtonSecondary`（選択）/`PanelChip`（未選択）・`ButtonOutlineOnGradient` 1dp 枠・`stateDescription` 付与。`SearchScreen` と `BookletScreen` の**2画面で共用**されている。 |
| [ReadingTraceCard.kt](../../app/src/main/java/com/example/newproject/ui/component/ReadingTraceCard.kt) | `ReadingTraceCardPanel`, `reunionBesideLine` | `ReadingCard` 背景・`12.dp` 角丸・`1.dp` `ReadingPlateRim`・`"✦ 前回のあなた"`・`FlowRow` 右寄せ `TextButton` 群。 |
| [SectionBatchStatus.kt](../../app/src/main/java/com/example/newproject/domain/SectionBatchStatus.kt) | `SectionBatchStatus`, `sectionBatchEntrySymbol`, `sectionBatchEntryCount` | ヘッダー右上の要約ボタン記号（`💬`・`⏳`・`✓`・`!`）と件数（`done/total`）を domain 層から供給している。 |

### 2.3 各画面の実装構造

| 対象ファイル | 主要シンボル・構成 | 外殻刷新における留意点 |
|---|---|---|
| [NoteReaderTab.kt](../../app/src/main/java/com/example/newproject/ui/screen/NoteReaderTab.kt) | `NoteReaderTab`, `NoteActionButtons`, `HeadingMemoMark`, `MarginPanePanel` | `ReaderLayout.Stacked` / `SideBySide` / `Spread` / `MarginPane` の4形態を切り替え、`controls` ラムダを縦積み上端・2列左列・`DeskBarLayer` の3箇所へ配置する。`NoteActionButtons` は `ButtonPrimary`/`ButtonSecondary`＋`ButtonOutlineOnGradient` の `48.dp` ピル型、`HeadingMemoMark` は `PanelChip` に `"✎$count"`。 |
| [OptionsScreen.kt](../../app/src/main/java/com/example/newproject/ui/screen/OptionsScreen.kt) | `OptionsScreen`, `OptionSwitchRow` | `GradientHeader("オプション")` の下に5枚の独立 `Surface`（`12.dp` 角丸）を `Spacer(10.dp)` で並べている。`OptionSwitchRow` は行全体に `.toggleable(..., role = Role.Switch)` を付け、`Switch` 側は `clearAndSetSemantics {}` で二重読み上げを防止。ただし `uncheckedTrackColor = OnSurface.copy(alpha = 0.35f)` を使用。 |
| [DataManagementScreen.kt](../../app/src/main/java/com/example/newproject/ui/screen/DataManagementScreen.kt) | `DataManagementScreen` | `GradientHeader(titleSize = 24.sp, leading = { IconPill("‹", ...) })`＋`ButtonPrimary`/`ButtonSecondary`＋`OptionRow("🧹", "読書痕跡を整理")` を持つ。 |
| [SearchScreen.kt](../../app/src/main/java/com/example/newproject/ui/screen/SearchScreen.kt) | `SearchTab`, `TitleMatchRow`, `TodayHistoryPanel`, `ScopeChips`, `SearchResultPanel` | タブ全体が1つの `LazyColumn`（`bleedScreenPadding()` 付き）。`ModeToggleChip`・`OutlinedTextField`（`16.dp` 角丸、枠線 `PanelDividerStrong`）・`ButtonPrimary`（`🔎 ことばでさがす`）・`PanelBlue` カード（`8.dp` 角丸）で構成。 |
| [RelatedTab.kt](../../app/src/main/java/com/example/newproject/ui/screen/RelatedTab.kt) | `RelatedTab`, `RelatedNotesPanel`, `RelatedNoteItem`, `RebuttalPanel`, `BacklinksPanel` | 外側 `Column` 上部に `GradientHeader` を固定し、下の `Column(verticalScroll)` 内に `PanelBlue` カード群（`8.dp` 角丸）を置く。`RelatedNoteItem` の `linked` バッジは `AccentText` 背景＋`OnAccentSurface` 文字。 |
| [AiTab.kt](../../app/src/main/java/com/example/newproject/ui/screen/AiTab.kt) & [CrystalViews.kt](../../app/src/main/java/com/example/newproject/ui/screen/CrystalViews.kt) | `AiTab`, `SummaryPanel`, `DistillPanel`, `CrystalPanel`, `CrystalTitleMark`, `CrystalCard` | `AiTab` は縦スクロール内の `GradientHeader`＋`SummaryPanel`＋`CrystalPanel`＋`DistillPanel`（すべて `PanelBlue`）。`CrystalPanel` は `CrystalTitleMark`（`16dp` の `AccentText` 単色宝石）と `"結晶の一覧（N件） ›"` のみで、宝石色や1文は置かない。 |
| [BookletScreen.kt](../../app/src/main/java/com/example/newproject/ui/screen/BookletScreen.kt) | `BookletScreen`, `BookletModeToggle`, `BookletPage`, `DrawAgainPage` | `ReadingGradient`（低彩度3色）上に `GradientHeader`、`IconPill("✕")`、`ModeToggleChip`、`ButtonOutlineOnGradient` を持つ。 |
| [FullscreenNoteScreen.kt](../../app/src/main/java/com/example/newproject/ui/screen/FullscreenNoteScreen.kt) | `FullscreenNoteScreen`, `FullscreenMemoButton` | `notePaperColor` 全画面背景の上に `IconPill("✕")` を右上配置し、`AccentGlass`＋`OnVibrant` の `FullscreenMemoButton` を持つ。 |
| [ReadingTraceCleanupScreen.kt](../../app/src/main/java/com/example/newproject/ui/screen/ReadingTraceCleanupScreen.kt) | `ReadingTraceCleanupScreen`, `CandidateRow` | `GradientHeader(titleSize = 24.sp, leading = IconPill("‹"))` と各行末の削除 `IconPill("×")` を持つ。 |
| [MarginMemoSheet.kt](../../app/src/main/java/com/example/newproject/ui/screen/MarginMemoSheet.kt) & [ReaderLayout.kt](../../app/src/main/java/com/example/newproject/ui/screen/ReaderLayout.kt) | `MarginMemoSheetHost`, `ReaderLayout`, `canShowMarginPane`, `readerLayoutFor` | `BottomSheetScaffold` による非モーダルシート＋`sheetCoveredHeight` 計算、および `ReaderRegion` に基づく `MarginPane`/`Spread`/`SideBySide`/`Stacked` の決定論的レイアウト判定。 |

### 2.4 既存テストと設計正本の不変条件

直接確認したテストスイートと設計正本（[ui_design_principles](../dev/system/ui_design_principles.md)・[theme_and_ui_refactor](../dev/system/theme_and_ui_refactor.md)・[bearing_channels](../dev/system/bearing_channels.md)）から、以下が機械的に強制されている。

- **[AppColorContrastTest.kt](../../app/src/test/java/com/example/newproject/ui/theme/AppColorContrastTest.kt)**: 全文字トークンは実際に載る面すべて（最暗床 `panelChip`・`panelBlue`・`notePaper` 4段階・M3既定面・`DistillCandidateRow` 実効面）で **4.5:1 以上**。ボタン塗りは `panel` / `panelBlue` 上およびダークのグラデーション上で **3.0:1 以上**。ステータス記号 `onStatusBadge` は **3.0:1 以上**かつ明暗反転。例外記録として `ナビ帯の上のバッジ塗りが基準未達であることを記録する`（`actual < 3.0`）と、`ライトのグラデーション上では塗りだけで境界を出せない`（`worst < 3.0`）が存在する。
- **[VibrantTextUsageTest.kt](../../app/src/test/java/com/example/newproject/ui/theme/VibrantTextUsageTest.kt)**: `backgroundOwners`（`GradientHeader.kt`, `NoteComponents.kt`, `AppScaffold.kt`, `FullscreenNoteScreen.kt`, `OpeningScreen.kt`）以外での `OnVibrant`/`OnVibrantMuted` 使用禁止、および文字色トークンへの `.copy(alpha = ...)` 禁止。
- **[BearingChannelTest.kt](../../app/src/test/java/com/example/newproject/architecture/BearingChannelTest.kt)**: `ReadingSurfaceShape != BrowsingSheetShape`・`0 < browsing < reading`・互いの形状/色源（`notePaperColor` と `noteFieldPaper`）を参照しないこと。
- **[GradientHeaderPaddingTest.kt](../../app/src/test/java/com/example/newproject/architecture/GradientHeaderPaddingTest.kt)・[HeaderTitleRowTest.kt](../../app/src/test/java/com/example/newproject/ui/HeaderTitleRowTest.kt)・[GradientHeaderTest.kt](../../app/src/androidTest/java/com/example/newproject/ui/GradientHeaderTest.kt)**: `GradientHeader(` 呼び出し画面への `screenContentPadding()` 強制、`bleedHorizontally`/`screenContentPadding`/`screenHorizontalPadding` 定数一致、`bleedScreenPadding()` と `screenHorizontalPadding()` の対称、`heightIn(min = ICON_PILL_SIZE)` と `.size(ICON_PILL_SIZE)` の定数一致、`fontScale = 2f` での1行タイトル維持とボタン下回し。
- **[AppScaffoldRailTest.kt](../../app/src/test/java/com/example/newproject/ui/AppScaffoldRailTest.kt)・[ReadingPlateLookTest.kt](../../app/src/test/java/com/example/newproject/ui/ReadingPlateLookTest.kt)・[UiCopyScanTest.kt](../../app/src/test/java/com/example/newproject/architecture/UiCopyScanTest.kt)**: レール表示/畳み/重ね条件、全画面時の `readingPlateLook(floating = false)` 全無効化、および画面文言ルール（指示口調・内部語・状態言い直し禁止）。

---

## 3. iOS エンジニア視点の技術・設計分析

iOS（UIKit / SwiftUI）の表現を Android（Jetpack Compose BOM `2024.09.03` / `minSdk 26` / 外部依存追加禁止）へ移植する際、見た目だけを追うと Android 特有の API 制約・レイアウト計測契約・既存テストとの衝突が起きる。以下に主要な技術論点と設計上の解決策を示す。

### 3.1 半透明ガラスとブラーの制約（API 26–30 vs API 31+ の構造的ギャップ）

iOS の `UIVisualEffectView`（`UIBlurEffect`）や SwiftUI の `.background(.ultraThinMaterial)` は、**自分の背後にある描画済みウィンドウ/ビュー群をリアルタイムにサンプリングしてガウスぼかしする Backdrop Blur** である。

一方、Android の Jetpack Compose における `Modifier.graphicsLayer { renderEffect = RenderEffect.createBlurEffect(...) }`（API 31+）は、**そのコンポーザブル自身のレイヤー内に含まれるコンテンツをぼかす（Layer Blur）** API であり、背後にある `LazyColumn` や `NoteContentPanel` をぼかす Backdrop Blur としては機能しない。Android で真の Backdrop Blur を自前実装するには、

- `Window.setBackgroundBlurRadius`（ウィンドウ全体の背後ぼかしであり、アプリ内タブバー背後のスクロール本文には効かない）
- 描画ツリーをオフスクリーン `RenderNode` に二重描画してクリップ＋ブラーする手法（`minSdk 26` 非互換または再描画コスト・無限再帰リスクが高く、`MarginMemoSheetHost` や `NoteSpread` との干渉が起きやすい）
- API 33+ `RuntimeShader`（AGSL）による合成（[crystal_gallery](../dev/features/crystal_gallery.md) §8 で `minSdk 26` を理由に不採用とした方針に反する）

が必要となり、いずれも不安定または依存/API 制約に反する。

**技術的推奨:**
- 下部タブバー・Left Rail・スクロール時ヘッダーの「ガラス感」は、API 26〜36 共通で確実に成立する **高不透明度ティント面（ライト `Color.White.copy(alpha = 0.86f)` / ダーク `Color(0xFF121826).copy(alpha = 0.88f)`）＋ 上端/右端の `0.5.dp` ヘアライン** を主実装として採用する。
- 背景のスクロール本文が「うっすら透けて動く」視覚効果は alpha 値（0.84〜0.88）だけで十分に知覚でき、文字やアイコンの可読性も崩れない（完全透過ではないため、背後の最暗部/最明部が透けてもコントラスト低下を抑えられる。`AppColorContrastTest` では最悪下地との合成色で 4.5:1 を検証できる）。
- もし API 31+ でノイズやブラーを足すとしても、Compose の `RenderEffect` をそのまま背景へ当てても背景はぼけない点を認識し、無理なビューキャプチャハックを入れないこと。

### 3.2 自前ベクターアイコン体系（`ui/icon/`）の設計

`material-icons-extended` を追加できない制約下でも、[`CalloutIcon`](../../app/src/main/java/com/example/newproject/ui/markdown/CalloutLabel.kt) が実証している `PathParser().parsePathString(...)` ＋ `Canvas` 方式（または Compose `ImageVector.Builder`）を用いれば、SF Symbols 相当の均一な線画アイコン群を数百行の Kotlin コード（APK 増ほぼゼロ）で構築できる。

**統一仕様:**
- **グリッド・線仕様**: `24×24` 仮想座標、`1.6.dp` ストローク（縮小時の視認性と軽やかさの両立）、`StrokeCap.Round`、`StrokeJoin.Round`。
- **状態ペア**: タブバーおよび Fold レール用の6項目（ノート・見開き・さがす・関連・AI・オプション）は **Outline（未選択）** と **Filled（選択時）** の2バリアントを用意する。なお、AI（✨）アイコンは [`AppScaffold.kt`](../../app/src/main/java/com/example/newproject/ui/AppScaffold.kt) の方針（「AIタブの意味は常に✨のまま保つ」）に沿い、星・閃きモチーフの4芒星ベクターで表現する。
- **セマンティクス規約**: 既存の `IconPill`・`OptionRow` と同様、アイコン描画 `Canvas`/`Image` には `clearAndSetSemantics {}` または `contentDescription = null` を徹底し、親ボタン・行の `contentDescription` / `Role` に読み上げを集約する。
- **見落としやすいアイコン置換対象**: タブとオプションだけでなく、以下の箇所も統一対象に含める必要がある。
  - [`NoteReaderTab`](../../app/src/main/java/com/example/newproject/ui/screen/NoteReaderTab.kt) ヘッダー右上の `IconPill` 3種：[`sectionBatchEntrySymbol`](../../app/src/main/java/com/example/newproject/domain/SectionBatchStatus.kt)（`💬` / `⏳` / `✓` / `!`）、余白メモ（`✎`）、全画面（`⛶`）。特に `SectionBatchStatus` は現在 `String` を返しているため、UI 層で `SectionBatchStatus` を受けてアイコン種別へ写像し、`label`（`2/5` 等）だけをテキストで添える形に分離すると美しい。
  - 本文見出し横の [`HeadingMemoMark`](../../app/src/main/java/com/example/newproject/ui/screen/NoteReaderTab.kt)（`"✎$count"`）、[`NoteActionButtons`](../../app/src/main/java/com/example/newproject/ui/screen/NoteReaderTab.kt) の冊子ボタン（`"📚"`）、[`SearchTab`](../../app/src/main/java/com/example/newproject/ui/screen/SearchScreen.kt) のボタン（`"🔎 ことばでさがす"`）・履歴見出し（`"🕐 今日読んだノート"`）、[`DataManagementScreen`](../../app/src/main/java/com/example/newproject/ui/screen/DataManagementScreen.kt) の戻る（`"‹"`）と整理行（`"🧹"`）、[`SummaryPanel`](../../app/src/main/java/com/example/newproject/ui/screen/AiTab.kt)（`"📝 AI 要約"`）、[`RelatedNotesPanel`](../../app/src/main/java/com/example/newproject/ui/screen/RelatedTab.kt)（`"🔗 関連ノート"`）。なお、再会カードや蒸留パネルのタイトル接頭辞 `"✦"` や状態記号 `✓`/`!` は装飾・タイポグラフィ記号として残すか線画化するか、各画面のトーンに合わせて統一する。

### 3.3 スクロール連動 Large Title（`GradientHeader` からの移行設計）

`ios_style_ui_mock_plan.md` §4.4 では「最上部は Large Title（`30〜32sp`）、スクロール時はコンパクトバー（`17sp SemiBold`）＋ `0.5dp` ヘアライン」を掲げているが、現在の各画面はスクロール構造が統一されていない。

| 画面 | 現在の `GradientHeader` とスクロールコンテナの関係 | Collapsing Header 導入時の課題 |
|---|---|---|
| [OptionsScreen.kt](../../app/src/main/java/com/example/newproject/ui/screen/OptionsScreen.kt) | `Column(verticalScroll)` の最初の子として `GradientHeader` がそのままスクロールアウトする | ピン留めコンパクトバーへ遷移させるには、ヘッダーを外側の `Box` 上部に配置し `scrollState.value` を連動させる必要がある |
| [AiTab.kt](../../app/src/main/java/com/example/newproject/ui/screen/AiTab.kt) | `OptionsScreen` と同じく `Column(verticalScroll)` 内に配置 | 同上 |
| [SearchScreen.kt](../../app/src/main/java/com/example/newproject/ui/screen/SearchScreen.kt) | `LazyColumn` の先頭 `item(key = "header")` に配置 | `LazyListState.firstVisibleItemIndex` / `firstVisibleItemScrollOffset` から折りたたみを計算可能。ただしキーボード表示中の検索操作を阻害しないようバー高を最小限に抑える必要がある |
| [RelatedTab.kt](../../app/src/main/java/com/example/newproject/ui/screen/RelatedTab.kt) | 外側 `Column` の先頭に `GradientHeader` をピン留めし、その下の `Column(verticalScroll)` のみがスクロール | すでに上端固定されており、`scrollState.value > 0` でヘアライン／コンパクト化を連動させやすい |
| [NoteReaderTab.kt](../../app/src/main/java/com/example/newproject/ui/screen/NoteReaderTab.kt) | `ReaderLayout.Stacked` では `GradientHeader` と `NoteActionButtons` が固定で、下の `NoteContentPanel` 内部の `LazyColumn`（`noteListState`）だけがスクロールする。さらに `SideBySide`・`Spread`・`MarginPane`（`DeskBarLayer`）でも同じ `controls` が再利用される | **最も複雑。** `NoteContentPanel` 内の `noteListState` がスクロールしてもヘッダーが動かない構造になっている。`SideColumn` や `DeskBar`（`fade = false`・`bleedEnd = false`）ではコンパクトバーへの変形が不要/不自然な場面もある |

**さらに既存のテスト契約との整合が必要:**
- [GradientHeaderPaddingTest.kt](../../app/src/test/java/com/example/newproject/architecture/GradientHeaderPaddingTest.kt) は `GradientHeader(` を呼ぶ全画面に `screenContentPadding()` を要求し、`bleedHorizontally`・`screenContentPadding`・`screenHorizontalPadding`・`ICON_PILL_SIZE` の定数一致を検証している。
- [HeaderTitleRowTest.kt](../../app/src/test/java/com/example/newproject/ui/HeaderTitleRowTest.kt) および [GradientHeaderTest.kt](../../app/src/androidTest/java/com/example/newproject/ui/GradientHeaderTest.kt) は `fontScale = 2f` の大文字設定でタイトル（`Rediscover`）を縮めたり分割したりせず、溢れたときだけ `trailing` を下の行へ回す契約を守っている。

**技術的推奨（2段階アプローチ）:**
1. **区切り2（本刷新）では、静止型 Large Title ＋ スクロール検知ヘアライン/半透明バーを標準にする。** すなわち `GradientHeader` の白霞（`GradientHeaderScrim`）と `SCRIM_FADE_HEIGHT` フェードを撤廃（透明化）して地と一体化した Large Title にしつつ、`HeaderTitleRow` の `fontScale = 2f` 折返し契約と `screenContentPadding()` 契約はそのまま継承する。本文やリストがスクロールされたとき（`canScrollBackward` または `offset > 0`）だけ上端境界に `0.5dp` ヘアラインを出すだけでも、視覚的な「浮き」と整理感は劇的に向上する。
2. **本格的な Large Title → インラインバー縮小（`N-29`）は、`NestedScrollConnection` を用いた折りたたみヘッダー基盤として切り離して実施**し、`SideBySide` や `DeskBar` ではコンパクトモード固定または非折りたたみとする設計にする。

### 3.4 共有部品改修による他画面への波及リスク（最重要警告）

`GradientHeader`・`IconPill`・`ModeToggleChip`・`ButtonOutlineOnGradient` を安易に「iOS 風の無色/淡色前提」へ書き換えると、今回の4画面以外の**非対象画面**に深刻な回帰が発生する。

| 影響を受ける非対象画面 | 依存する共有部品 | そのまま変更した場合の障害 |
|---|---|---|
| [BookletScreen.kt](../../app/src/main/java/com/example/newproject/ui/screen/BookletScreen.kt) | `GradientHeader`, `IconPill("✕")`, `ModeToggleChip`, `ButtonOutlineOnGradient`, `ReadingGradient` | 冊子画面は [bearing_channels](../dev/system/bearing_channels.md) により対象外であり、背景は引き続き **3色グラデーション（`ReadingGradient`）** である。`GradientHeaderScrim` を透明化し `ButtonOutlineOnGradient` を削除すると、ライトの `Aqua` 停止色の上でタイトル・ボタン境界が WCAG 基準を割り、[AppColorContrastTest.kt](../../app/src/test/java/com/example/newproject/ui/theme/AppColorContrastTest.kt) が直ちに失敗するか視認不能になる。 |
| [FullscreenNoteScreen.kt](../../app/src/main/java/com/example/newproject/ui/screen/FullscreenNoteScreen.kt) | `IconPill("✕")`, `AccentGlass`, `OnVibrant`, `notePaperColor` | 右上の閉じるボタン `IconPill("✕")` が **本文の紙（`notePaperColor`: 生成り `#FAF6EB` やダーク `#111A2E`）の直上**に置かれており、さらに本文文字の上を通過する。`IconPill` の背景を「背景なしのアクセント色線画」へ一律変更すると、下の本文や画像と重なって記号が埋没する。また `FullscreenNoteScreen.kt` は [`VibrantTextUsageTest`](../../app/src/test/java/com/example/newproject/ui/theme/VibrantTextUsageTest.kt) の `backgroundOwners` に含まれている。 |
| [ReadingTraceCleanupScreen.kt](../../app/src/main/java/com/example/newproject/ui/screen/ReadingTraceCleanupScreen.kt) & [DataManagementScreen.kt](../../app/src/main/java/com/example/newproject/ui/screen/DataManagementScreen.kt) | `GradientHeader(titleSize = 24.sp, leading = IconPill("‹"))`, `IconPill("×")`, `OptionRow`, `ButtonOutlineOnGradient` | 戻るボタン `IconPill("‹")` と削除ボタン `IconPill("×")`（`CandidateRow` 内の `Panel` 上に配置！）を持つ。特に `CandidateRow` の削除 `IconPill` は白い `Panel` 上にあるため、背景が薄い黒5%円へ変わると記号色（白のままなら破綻、黒/赤へ変更ならコントラスト再計算が必要）の扱いを誤ると壊れる。 |

**技術的推奨:**
- `GradientHeader` と `IconPill` に用途別スタイル（例：`onGradient = true/false` または `ScreenHeader` と `GradientHeader` の役割分離、`IconPill` の `ChromeIconButton`（淡い円/透過）と `FloatingCloseButton`（`FullscreenNoteScreen` 用の不透明/高不透明度マテリアル円））を設けること。
- `ModeToggleChip` は `BookletScreen` が引き続き使うため、`SearchScreen` 向けの iOS Segmented Control は別コンポーザブル（例：`SegmentedControl`）として新設し、`ModeToggleChip` を破壊しないのが最も安全である。

### 3.5 Fold 計測契約・`AppScaffold`・案B（浮遊ガラスカプセル）の実装影響

[AppScaffold.kt](../../app/src/main/java/com/example/newproject/ui/AppScaffold.kt) と [ReaderLayout.kt](../../app/src/main/java/com/example/newproject/ui/screen/ReaderLayout.kt) は非常に精密な計測契約で結ばれている。

1. **`RailCover` と `railMeasure` / `probe` の維持**: `ScaffoldLayout` はレールを出していない状態（`MarginPane` / `Spread`）でも `railMeasure` で実際のレール幅（フォント倍率 2x 時は `80.dp` より広くなる）を測り、`probe` に適用して `ReaderRegion` を算出する。iOS 風レールへ刷新する際も、最低幅 `80.dp`＋ラベル連動の可変幅と `TabRail` の計測スロットは維持必須。
2. **案A vs 案B が `ReaderLayout` と `SnackbarHost` に与える影響**:
   - `ScaffoldLayout` は `contentPlaceable` の最大高さを `(height - barHeight).coerceAtLeast(0)` で拘束している。
   - **案A（下端固定ガラスバー）**: 全幅バーの高さをたとえば `56.dp〜64.dp`＋ナビゲーションバー Insets に収めれば、現行 M3 `NavigationBar`（`80.dp`＋Insets）より本文領域 `heightDp` がむしろ広がり、`SnackbarHost` の `padding(bottom = ...)` も単純（バー高＋`16.dp`）に保てる。
   - **案B（浮遊ガラスカプセル）**: カプセル高さ（例 `58.dp`）＋下端浮遊マージン（例 `12〜16.dp`）＋ジェスチャーナビゲーションバー Insets が合計され、**実質占有高さが `74〜80.dp`＋Insets となり案Aより縦スペースを圧迫**する。さらに、もしカプセルの背後に本文をフルブリードさせ `barHeight = 0` にすると、下端までスクロールした本文の最終行や `NoteTagRow`・`MarginMemoSheetHost` の `sheetCoveredHeight` がカプセルに隠れてタップ不能になるため、リスト側へ `contentPadding(bottom = ...)` を個別に渡すか、従来どおり `barHeight` 分を差し引く必要が生じる。また `SnackbarHost` もカプセル上端より上に逃がす必要があり（`bottom = 92.dp` 前後）、画面下部が窮屈になる。

### 3.6 タッチ物理（`IndicationNodeFactory`）とアニメーション無効対応

- Compose BOM `2024.09.03`（Compose Foundation `1.7.x`）では、従来の `rememberRipple()` が非推奨となり `ripple()` / `IndicationNodeFactory` ベースへ移行している。iOS 風の「押下時 `scale = 0.97f`・`alpha = 0.85f` ＋ `spring()` 復帰」を実現する場合、単純に `clickable(indication = null)` へ逃げるとキーボードフォーカスやスイッチアクセスのフォーカス可視が消える恐れがある。
- **推奨実装**: 独自 `Modifier.pressScaleClickable(...)` または `IndicationNodeFactory` を用いて、**タッチ押下時（`PressInteraction.Press`）には `scale`/`alpha` アニメーションを行い、フォーカス/ホバー時は薄いフォーカスリングを残す**形がアクセシビリティ上最も堅牢である。
- また [`CrystalListScreen.kt`](../../app/src/main/java/com/example/newproject/ui/screen/CrystalListScreen.kt) が実装済みのとおり、`ValueAnimator.areAnimatorsEnabled()`（API 26+ 利用可）を画面復帰時に再評価し、無効時は `scale` / `spring` / Segmented Control のスライダー遷移をすべて即時（アニメーション時間 0）へフォールバックさせる契約を共有モディファイアへ組み込むべきである。

### 3.7 既存テスト影響マトリクス

| テストファイル | 変更による影響度 | 対応方針 |
|---|---|---|
| [AppColorContrastTest.kt](../../app/src/test/java/com/example/newproject/ui/theme/AppColorContrastTest.kt) | **大（設計更新が必要）** | ① `AppGradient` 廃止時は `ライトのグラデーション上では塗りだけで境界を出せない`・`見出しは実効的な背景で基準を満たす`・`見出しの解き方は明暗で反転している` を新クローム構造（または `BookletScreen` 用の `readingGradientStops` 専用検査）へ再編する。<br>② `navBar` が透過ガラスへ変わるため、`ナビ帯の上のバッジ塗りが基準未達であることを記録する` の例外テストを解消（または実効合成背景上の 3:1/4.5:1 検証へ置換）できる。<br>③ 新設する淡ティントボタン面（10〜12%アクセント）や `#EFEFF4` 補助面の全組み合わせを `surfacesOf` へ追加する。 |
| [VibrantTextUsageTest.kt](../../app/src/test/java/com/example/newproject/ui/theme/VibrantTextUsageTest.kt) | **中** | `OnVibrant` 使用箇所の整理。`OptionSwitchRow` の `uncheckedTrackColor` 等を除き、文字色への `.copy(alpha = ...)` 禁止ルールはそのまま継続して守る。 |
| [BearingChannelTest.kt](../../app/src/test/java/com/example/newproject/architecture/BearingChannelTest.kt) | **無変更（完全維持）** | `ReadingSurfaceShape` / `BrowsingSheetShape` / `notePaperColor` / `noteFieldPaper` を一切触らないため、そのまま全緑で通過し不変条件の防波堤になる。 |
| [GradientHeaderPaddingTest.kt](../../app/src/test/java/com/example/newproject/architecture/GradientHeaderPaddingTest.kt) | **中** | ヘッダー関数名・`ICON_PILL_SIZE` 定数・`screenContentPadding()` を維持するなら無変更で通る。リネームする場合はテスト側の正規表現（`HEADER_CALL` 等）を同時更新する。 |
| [HeaderTitleRowTest.kt](../../app/src/test/java/com/example/newproject/ui/HeaderTitleRowTest.kt) & [GradientHeaderTest.kt](../../app/src/androidTest/java/com/example/newproject/ui/GradientHeaderTest.kt) | **中** | `GradientHeaderTest` の `paddingColors` は「ライトで `GradientHeaderScrim` が白霞を敷いていること」を実ピクセルで検査している。白霞を外す場合は、同テストを「`BookletScreen` 用の霞ヘッダー検証」へ限定するか、新ヘッダーの見た目に合わせて更新する。 |
| [AppScaffoldRailTest.kt](../../app/src/test/java/com/example/newproject/ui/AppScaffoldRailTest.kt) & [ReadingPlateLookTest.kt](../../app/src/test/java/com/example/newproject/ui/ReadingPlateLookTest.kt) | **無変更（完全維持）** | `showsRail` / `overlaysRail` / `railItems` / `readingPlateLook` のロジックを変更しない限りそのまま維持される。 |
| [UiCopyScanTest.kt](../../app/src/test/java/com/example/newproject/architecture/UiCopyScanTest.kt) | **無変更（遵守）** | セクション見出しや設定説明文を新設する際、「ください」「表示しています」「選択済み」等の禁止表現を入れないよう注意する。 |

---

## 4. UI/UX デザイナー視点の視覚階層・佇まい・WCAG 2.1 AA 分析

### 4.1 色設計の引き算（95% 無彩色 ＋ 1 アクセント）

現行のノート画面（ライト）を俯瞰すると、視界の中で **3色グラデーション背景・Indigo タブバー・Aqua 選択ピル・蛍光ピンク主ボタン・緑の冊子ボタン・濃紺枠線・青紫アクセント丸ボタン** が同時に主張している。その結果、本来いちばん静かに引き立つべき**「白い組版プレート（`NoteContentPanel`）」と「✦ 前回のあなた」**が外殻の色に埋もれている。

iOS のデザイン哲学の核心は**「コンテンツを主役に、UI（クローム）を背景へ退かせる」**ことにある。
- **95% を無彩色階層へ**: 画面の地（ライト `#F2F2F7` / ダーク `#0B0C10` または `#090E1C`）と、その上の白い面（ライト `#FFFFFF` / ダーク `#1C1C1E` または `#161B2E`）、さらに内側の補助面（`#EFEFF4` / `#2C2C2E`）という**3段の明度差だけで構造を作る**。
- **1 アクセント色への収斂**: ブランド色（例：Indigo `#4D3DFF` または Rose `#C81940`）を**「選択中のタブ」「トグル ON」「リンク・テキストボタン」「主アクション」**のみに限定することで、画面をひと目見た瞬間に「今どこにいて、何が押せるか」が直感的に伝わる。

### 4.2 WCAG 2.1 AA 数値検証と重大な落とし穴（Python 計算による実測）

`ios_style_ui_mock_plan.md` §4.1・§7 に書かれた候補色には、そのまま実装すると **WCAG 2.1 AA（文字 4.5:1）を割る落とし穴** が複数潜んでいる。全候補の組み合わせを WCAG 相対輝度式で厳密検算した結果を以下に示す。

#### 落とし穴 1：iOS 標準グレー `#8E8E93` と、補助面 `#E5E5EA` 上の `#6D6D6D`

| 文字色 | 背景面 | コントラスト比 | AA (4.5:1) 判定 | 所見 |
|---|---|---:|:---:|---|
| `#8E8E93`（iOS `systemGray`） | `#FFFFFF`（純白パネル） | **3.26:1** | **NG** | iOS の見た目そのままでは `AppColorContrastTest` で即落ちする |
| `#6D6D6D`（現行 `onSurfaceFaint`） | `#FFFFFF`（純白パネル） | **5.17:1** | OK | 余裕あり |
| `#6D6D6D` | `#F2F2F7`（iOS Neutral 地） | **4.64:1** | OK | 地の上のセクション見出し・副題でも合格 |
| `#6D6D6D` | `#EFEFF4`（補助面・明るい側） | **4.51:1** | **OK（境界）** | 4.5:1 の床（現行 `#EEF0FF` 上は `4.57:1`） |
| **`#6D6D6D`** | **`#E5E5EA`（補助面・暗い側）** | **4.12:1** | **NG** | **計画書 §4.1 が挙げる `#E5E5EA` を文字の載るチップ/入力欄に使うと基準割れする** |
| `#636366`（iOS `systemGray2` 相当） | `#E5E5EA` | **4.77:1** | OK | `#E5E5EA` を使うなら文字床を `#636366` へ下げる必要がある |
| **`#6D6D6D`** | **淡3色（`#E8E9FC` / `#FBE5E8`）** | **4.31:1** | **NG** | **Vigilith 淡3色地の上に `#6D6D6D` の副題・注記を直置きすると基準割れする** |

**デザイナー判断:**
- 文字が載る補助面（検索バー・フォルダチップ・タグ札）のライト標準値は **`#EFEFF4`**（または `#F1F3F6`）に固定し、`#E5E5EA` には文字を直載せしない（`4.51:1` 以上の床を死守。より安全マージンを取るなら `onSurfaceFaint` を `#666666`〜`#686868` へ 1段濃くするのも有効）。
- もしライトの地色に **Vigilith 淡3色** を選ぶ場合、地の上に直接載るヘッダー副題（`OnGradientHeaderSubtitle`）やセクション見出しには `#6D6D6D` を使わず、`#555555`（`onSurfaceMuted`、淡3色上で `5.9:1` 以上）を割り当てる必要がある。

#### 落とし穴 2：Rose 候補 `#FA2D48`・`#E11D48` とティント面上のコントラスト

計画書 §4.1 はローズ系アクセント候補として `#E11D48〜#FA2D48` を挙げているが、実測すると以下の深刻な差が出る。

| 文字/塗りの色 | 背景面 | コントラスト比 | AA 判定 | 所見 |
|---|---|---:|:---:|---|
| **`#FA2D48`**（Apple Music Rose） | `#FFFFFF` | **3.79:1** | **NG（文字）** | 白背景上の文字・テキストボタン・選択タブラベルとして AA 4.5:1 未達 |
| **`#E11D48`** | `#FFFFFF` | **4.70:1** | OK（白上のみ） | 純白上の文字・塗りボタンの白文字（`4.70:1`）としては合格 |
| **`#E11D48`** | `#F2F2F7`（Neutral 地） | **4.21:1** | **NG** | 地の背景上のリンクや選択要素に使うと未達 |
| **`#E11D48`** | `#FCE8ED`（10% Rose ティント） | **4.00:1** | **NG** | **淡いティント面ボタン（プラン§5.3 論点5）の文字に使うと未達** |
| **`#C81940`** | `#FFFFFF` | **5.72:1** | **OK** | 全画面・全表面で安全 |
| **`#C81940`** | `#F2F2F7`（Neutral 地） | **5.13:1** | **OK** | 地の上でも合格 |
| **`#C81940`** | `#EFEFF4`（補助面） | **4.99:1** | **OK** | 補助面・未選択チップ上でも合格 |
| **`#C81940`** | `#FCE8ED`（10% Rose ティント） | **4.88:1** | **OK** | 淡ティント面ボタン（10〜12% tint）上でも 4.5:1 超え（12% tint `#F8E3E8` 上でも `4.67:1`） |
| **`#4D3DFF`**（Indigo） | `#FFFFFF` / `#F2F2F7` / `#EDECFF`（10% tint） | **6.13 / 5.49 / 5.26:1** | **OK** | 全表面で非常に高い余裕（`#5856D6` も白上 `5.65`・`#E5E5EA` 上 `4.50`） |

#### ダークモードの色と反転規則

- **Indigo ダーク**: `#9E97FF`（`#1C1C1E` 上 `6.74:1`、`#161B2E` 上 `6.77:1`）または既存の `#A79EFF`（`7.30:1`）。なお、現行の `buttonAi` `#8A80FF` は `#2A2D45` 上で `4.24:1`（文字不可・塗りのみ可）だが、`#9E97FF` をテキスト兼塗り（黒文字 `8.32:1`）または濃い Indigo 塗り＋白文字にすれば統一できる。
- **Rose ダーク**: `#FB7185`（`#1C1C1E` 上 `6.32:1`、黒文字 `7.80:1`）または `#FF6B8A`（`#161B2E` 上 `6.28:1`）。
- **補助文字ダーク**: `#A6ADC2`（`#1C1C1E` 上 `7.60:1`）または `#98989F`（`5.94:1`）。
- **ステータス記号 `onStatusBadge`**: [ui_design_principles](../dev/system/ui_design_principles.md) §2 の「明暗で解き方が反転してよい」に従い、ライトは暗い塗りに白抜き記号、ダークは明るい塗りに黒記号という既存契約を維持する。

### 4.3 HIG と Material 3 のギャップ分析（Android に馴染む iOS 美学）

1. **書体と和文組版の連続性**: iOS の SF Pro / ヒラギノを外部フォントで持ち込むのではなく、現行の端末標準書体＋ [`MarkdownBodyStyle`](../../app/src/main/java/com/example/newproject/ui/markdown/MarkdownBodyStyle.kt) の和文組版規則（`letterSpacing = 0.sp`、`LineBreak.Simple`、見出しのみ `palt`、本文 `16.sp`/`lineHeight 30.sp`）をそのまま活かす。ヘッダーのみ Large Title（`30〜32sp Bold`・`palt`）へ引き上げることで、Android 端末上で不自然な違和感のない「引き締まった iOS 的タイポグラフィ階層」が得られる。
2. **Inset Grouped List の幾何学**: [`OptionsScreen`](../../app/src/main/java/com/example/newproject/ui/screen/OptionsScreen.kt)・[`DataManagementScreen`](../../app/src/main/java/com/example/newproject/ui/screen/DataManagementScreen.kt)・[`RelatedTab`](../../app/src/main/java/com/example/newproject/ui/screen/RelatedTab.kt)・[`SearchScreen`](../../app/src/main/java/com/example/newproject/ui/screen/SearchScreen.kt)・[`AiTab`](../../app/src/main/java/com/example/newproject/ui/screen/AiTab.kt) のカードを、`14〜16.dp` 角丸・`0.dp` 影・白面（ライト `#FFFFFF` / ダーク `#1C1C1E` or `#161B2E`）のグループ箱に統合する。区切り線は `0.5.dp` とし、**アイコン幅＋間隔分（例 `52〜56.dp`）を左インセットしてテキストの左端に揃える**ことで視線が縦にスッと通る。遷移可能行の右端には `14〜16.dp` の細いシェブロン（`›` 相当の線画）を置き、タップ可能であることを色以外でも示す（1.4.1）。トグルは枠線のないカプセル（オン＝アクセント色、オフ＝不透明グレー `#D1D1D6` 相当／ダーク `#3A3A44` 相当＋白ノブ）にしつつ、`OptionsScreen` の行全体 `toggleable(role = Role.Switch)` と `clearAndSetSemantics {}` は必ず継承する。
3. **影と明度差の役割分離**: 一般のリスト・検索・AI カードは `shadowElevation = 0.dp` とし、地との明度差だけで分離する。画面内で唯一、主役の [`NoteContentPanel`](../../app/src/main/java/com/example/newproject/ui/component/NoteComponents.kt)（通常表示 `floating = true`）だけに広い拡散影（または微かな `0.5.dp` 縁）を与え、ダークでは現行の `ReadingPlateRim`＋`ReadingPlateLight` を維持する。これにより「読む紙が1枚だけ机に置かれている」存在感が現行以上に際立つ。
4. **佇まいのチャネル割り当てと `AiTab` の静けさ厳守**:
   - [bearing_channels](../dev/system/bearing_channels.md) が定める **読む面の地色＝年代（`notePaperColor`）・冊子の地色＝分野（`noteFieldPaper`）・面の形＝役割（`16.dp` vs `2.dp`）・結晶の一覧＝固定の夜色** は外殻刷新によって一切侵害しない。
   - **重要:** [crystal_gallery](../dev/features/crystal_gallery.md) 判断3 および [ui_design_principles](../dev/system/ui_design_principles.md) §2（「豊かにするのは主役の面だけ。読む途中に目に入る面は静かに保つ」）に基づき、`AiTab`（✨タブ）の [`CrystalPanel`](../../app/src/main/java/com/example/newproject/ui/screen/CrystalViews.kt) には**分野色の宝石・結晶の1文・通知ドット・新着バッジ等を絶対に追加しない**。iOS 風刷新後も「単色 `CrystalTitleMark` ＋ 見出し『結晶』＋ 一覧への入口行（`›`）」という最小構成を貫く。

---

## 5. オーナー判断 5点（`ios_style_ui_mock_plan.md` §5.3）への具体的推奨案と決定状況

モック計画書 §5.3 で定義されたオーナー判断の5論点について、設計・AA コントラスト・既存機能との調和から推奨案を整理した。

> **オーナー決定（2026-12-12 モック確認後、正本は [ios_style_ui_mock_plan.md](ios_style_ui_mock_plan.md) §5.3）:**
> 以下のとおり方針を確定した（下の分析・技術的懸念は実装・Claude レビュー時の保護策としてそのまま残す）。
> - **全体・明暗:** After（iOS 風）採用、ライト・ダーク両方とも採用
> - **判断1（ライト地色）:** **Vigilith 淡3色** を採用（→ 淡3色直置きの補助文字は `#555555` を適用する）
> - **判断2（ダーク地色）:** **Vigilith 深い夜の紺**（`#090E1C`＋`#161B2E`）を採用
> - **判断3（アクセント）:** **オプション選択式（Indigo 既定 / ローズ `#C81940`・`#FB7185`）** を採用
> - **判断4（下部タブバー）:** **案B（浮遊ガラスカプセル）＋下端フェード霞（区切り2）＋ノート読書時の自動退避（区切り4・`N-29` 合流）** を採用（→ 3ボタンナビバー・`SnackbarHost`・`MarginMemoSheet` の重なり対策を実装条件に含める）
> - **判断5（「別のノートをひらく」ボタン）:** 未決（推奨どおり淡いティント面＋アクセント文字とするかレビュー時に確認）

### 判断項目 1：地の色味（ライト）

- **選択肢 A（無彩色 `#F2F2F7`）** vs **選択肢 B（Vigilith 淡3色 `#E8E9FC` → `#DAEFF7` → `#FBE5E8`）**
- **分析:**
  - `#F2F2F7`（相対輝度 `0.8910`）は純白パネル `#FFFFFF`（`1.0000`）との間に明確な段差があり、無影の Inset Grouped List や白い組版プレート（`#FDFEFF`）が最も清潔に浮き立つ。また地の上の `#6D6D6D` 文字も `4.64:1` で AA を通過する。
  - 一方、Vigilith 淡3色はブランドアイデンティティ（3色の気配）を残すが、地の輝度が `#DAEFF7`（`0.8335`）〜`#E8E9FC`（`0.8246`）〜`#FBE5E8`（`0.8237`）と暗めになるため、① `#6D6D6D` 文字を地へ直置きすると `4.31:1` で AA を割る（`#555555` へ変更必須）、②「年代の紙（`weathered` `#FAF6EB`）」を載せたとき背景のピンク/水色と少し色味が干渉する、という課題がある。
- **推奨:** **全タブの既定（デフォルト）は無彩色 `#F2F2F7` を推奨。** その上で、既存の「読む画面の背景を鮮やかにする」設定や今後のテーマオプション（N-40 / N-38 の発展形）として **「読む画面だけ Vigilith 淡3色を選べる」** 逃げ道を残すと、iOS 風の清潔さと Vigilith らしさの両方を損なわない。

### 判断項目 2：地の色味（ダーク）

- **選択肢 A（漆黒寄り `#000000`〜`#0B0C10` ＋ `#1C1C1E` カード）** vs **選択肢 B（Vigilith 深い夜の紺 `#090E1C` ＋ `#161B2E` カード）**
- **分析:**
  - `NoteContentPanel` のダーク紙色はすでに [note_typesetting](../dev/features/note_typesetting.md) §5.6 で `#111A2E`（夜の紺）に最適化されており、関連する `readingCard`（`#18233A`）・`calloutFaces`・`codeWindow`（`#070C18`）・`CrystalListScreen`（`#050E1D`）まで紺系輝度階段（場 < 紙 < 紙上部品）で設計されている。
  - 外殻の地を純黒 `#000000` にすると、ノートタブでは「純黒の地 ＋ 紺色の紙 `#111A2E`」となり色相の段差（浮き輪感）が出やすく、展示室（`#050E1D`）との世界観も切れる。逆に `#090E1C` の深い夜の紺を外殻にも採用すれば、漆黒に近い締まり（相対輝度 `0.0046`）を保ちつつ、読む画面 `#111A2E`（`0.0106`）や展示室 `#050E1D` とシームレスに繋がる。
- **推奨:** **選択肢 B（Vigilith 深い夜の紺 `#090E1C` ＋ `#161B2E` カード）を推奨。** OLED 的な深い暗さと、既存の組版プレート・展示室との連続性を両立できる唯一の解である。

### 判断項目 3：アクセントカラー 1色

- **選択肢 A（Vigilith Indigo `#4D3DFF` / `#9E97FF`）** vs **選択肢 B（ローズ `#C81940` / `#FB7185`）** vs **選択式**
- **分析:**
  - Indigo はアプリ起動オープニング・ロゴ・既存の `accentText`・`readingAccent`（`#6054DE`）・`Distill` AI アクションのブランド軸そのものであり、10% ティント面上でも `5.26:1` とコントラスト余裕が極めて大きい。
  - Rose（AA 補正値 `#C81940`）は Apple Music のような温かみ・主役感があり、「別のノートをひらく」の旧ピンク（`#FF3D71`）の記憶を洗練された形で継承できるが、読む画面プレート内部の `readingAccent`（藍 `#6054DE`）とは色相が分かれる（外殻はローズ、本文見出しの線や箇条は藍という棲み分けになる）。
- **推奨:** **既定は選択肢 A（Vigilith Indigo `#4D3DFF` / `#9E97FF`）を推奨。** もしオーナーがローズ系の華やかさを好む場合も、1色選択の仕組み（テーマアクセント設定）へ抽象化しておけば低コストで切替可能にできる（ただしライト Rose の値は `#FA2D48`/`#E11D48` ではなく **`#C81940`** を使うこと）。

### 判断項目 4：下部タブバーの形

- **選択肢 A（案A：下端固定の半透明ガラスバー）** vs **選択肢 B（案B：浮遊ガラスカプセル）**
- **分析:**
  - **見た目**: 案B（Liquid Glass 風カプセル）はモック単体では非常にモダンで軽やか。
  - **Android 実装・実用性（§3.5 参照）**: Android 端末には下部 3ボタンナビゲーションバーとジェスチャーバーの両方が存在し、さらに Vigilith AI には `SnackbarHost`・`MarginMemoSheetHost`（画面下からせり上がるシート）・`ReaderLayout`（Fold や横長判定）・`NavigationRail`（Fold 展開時）がある。案Bは下部余白が二重になり縦面積を `12〜16.dp` 余分に削るうえ、ボトムシートが背後に潜り込む際の視認性処理が難しい。案A（下端固定ガラスバー）なら Fold の左レール（端固定ガラス）と造形言語が完全に揃い、`AppScaffold` の `ScaffoldLayout` 計測契約もそのまま保てる。
- **推奨:** **実プロダクトの既定としては案A（下端固定の半透明ガラスバー）を推奨。** 案Bはモック上で「見た目の軽快さの限界点」をオーナーと確認し、もし案Bを採る場合は `BottomSheetScaffold` との重なりと 3ボタンナビゲーション端末での余白ルールを追加合意する必要がある。

### 判断項目 5：ノート画面の「別のノートをひらく」ボタン

- **選択肢 A（アクセント塗りピル）** vs **選択肢 B（淡いティント面 10〜12% ＋ アクセント文字）**
- **分析:**
  - ノート画面（Rediscover）は「ノートを開く・読む」ために最も長く開く画面である。
  - 「別のノートをひらく」を常に濃いアクセント色でベタ塗りすると、せっかく無彩色で静かに整えた画面の上部で強い色面が主張し続け、その下にある「✦ 前回のあなた」や組版プレートへ視線が降りにくくなる（特にダークモードで明るい塗りボタンを置くと、暗い夜の紺の上で非常に眩しくなる）。
  - 一方、**淡いティント面（10〜12% アクセント）＋ アクセント文字（`#4D3DFF` または `#C81940`）** であれば、タップ可能なボタンとしてのまとまり（WCAG 1.4.11 的な面分離は白パネル上・地の上でも明度差や微かな `0.5dp` 縁で補強可能）を保ちながら、画面の主役を「紙面の本文」へ譲ることができる。
  - ただし初回未選択時（`!vaultSelected`）の `Vaultを選択` だけは、唯一の導入アクションとしてアクセント塗りを採用すると行動誘導が明快になる。
- **推奨:** **通常時は選択肢 B（淡いティント面 ＋ アクセント文字）を推奨。** 初回未選択時の「Vaultを選択」のみアクセント塗りピルとし、通常時は静かなティントピル＋隣の冊子ボタンも同系無彩色/微ティントピルへ抑えることで、読書画面の品格が最も高まる。

---

## 6. モック確認観点と段階的実装計画（区切り1〜4への提案・補遺）

### 6.1 インタラクティブ HTML モック（`ios_style_ui_mock.html`）確認観点チェックリスト

オーナーとのモックレビューでは、以下の観点で実物確認を行うことを推奨する。

1. **比較トグルの網羅性**:
   - Before / After、ライト / ダーク、スマホ（390px）/ Fold（720px）、案A / 案B、地色（無彩色 / Vigilith 淡色）、アクセント（Indigo / ローズ）の全組み合わせが破綻なく切り替わるか。
2. **「主役は本文」の達成度（ノート画面）**:
   - Before と比べて、After ではヘッダーとアクションボタンの圧迫感が引き、組版プレート（見出しの藍線・リード文・コールアウト・コード枠・タグ札）と再会カードに自然と目が吸い込まれるか。
   - 「別のノートをひらく」が淡ティント面で十分に押せそうに見えるか、それとも塗りピルが必要と感じるか。
3. **720px Fold レールの違和感チェック**:
   - 左レール（`ノート`・`見開き`・`さがす`・`関連`・`AI`・`オプション`）の `80px` 幅で、Aqua ピルを外した選択状態（アクセント色＋塗りアイコン＋微ティントまたはピル無し）が見分けやすいか。
   - `見開き` 切替時に2ページ見開きレイアウトのバランスが保たれているか。
4. **リストと検索の静けさ（オプション・さがす・AI）**:
   - オプション画面の Inset Grouped List で、左インセット区切り線・シェブロン・枠無しカプセルトグルが Android 的な文脈でも自然に馴染んでいるか。
   - さがす画面の Segmented Control と枠線無し検索カプセルで、入力中・結果一覧の視認性が保たれているか。
   - AI 画面（✨）で `CrystalPanel` が余計な装飾を増やさず「通り道の静けさ」を保てているか。
5. **AA コントラストの目視と実測**:
   - 特にライト Rose（`#C81940`）のティント面ボタン、ライト無彩色/淡色地上の `#6D6D6D` 副題、半透明タブバー越しの本文の視認性を実機相当の明るさで確認する。

### 6.2 `ios_style_ui_mock_plan.md` §6 実装フェーズ（区切り1〜4）への技術的補遺

モック合意後、実際の Kotlin 実装へ移す際には、計画書 §6 の区切り1〜4へ以下の技術的保護策を追加することを提案する。

| 区切り | 計画書の対象 | 技術的補遺・見落とし防止策 |
|---|---|---|
| **区切り1**<br>色トークン＋線画アイコン | `AppColors.kt`, `AppTheme.kt`, `ui/icon/` | - **`BookletScreen` / `FullscreenNoteScreen` 用のトークン分離**: 既存グラデーション用トークン（`readingGradientStops` 上の文字/ボタン輪郭）を即座に消さず、新クローム用トークンと共存させ、非対象画面の回帰を防ぐ。<br>- **テスト更新**: `AppColorContrastTest` へ新トークン（`surfaceGround`・`tintSurface`・`onTintSurface`・Rose/Indigo バリアント・半透明バー実効色）の総当たり検査を先に組み込み、AA 割れをコンパイル〜ユニットテスト段階で遮断する。<br>- **`ui/icon/` 共通化**: `CalloutIcon` の `PathParser` パターンを踏襲し、`24dp` / `1.6.dp` / `StrokeCap.Round` の共通描画ヘルパーを用意して `SectionBatchStatus` 記号や `HeadingMemoMark` も含め絵文字を一掃する。 |
| **区切り2**<br>外殻刷新（バー・レール・ヘッダー） | `AppScaffold.kt`, `GradientHeader.kt`, `NoteComponents.kt`, `NoteReaderTab.kt` | - **ヘッダー契約の継承**: `GradientHeader` を無色背景化（または `ChromeHeader` へ責務分離）する際も、`GradientHeaderPaddingTest` の `screenContentPadding()` / `ICON_PILL_SIZE` 契約と `HeaderTitleRowTest` の `headerTrailingBesideTitle`（`fontScale = 2f` 対応）を必ず引き継ぐ。<br>- **スクロール連動**: この段階では「静止 Large Title ＋ スクロール検知時の `0.5dp` 境界ヘアライン」を確実に入れ、折りたたみアニメーション（`N-29`）は `NoteReaderTab` の4形態（`Stacked` / `SideBySide` / `Spread` / `MarginPane`）を壊さない範囲で後続または独立ステップに切る。<br>- **`FullscreenNoteScreen` の `IconPill("✕")` 保護**: 全画面の閉じるボタンは本文に重なるため、不透明または高不透明度面＋高コントラスト記号を維持し、`VibrantTextUsageTest` の `backgroundOwners` と整合させる。 |
| **区切り3**<br>リスト・部品の iOS 化 | `OptionsScreen.kt`, `OptionRow.kt`, `DataManagementScreen.kt`, `SearchScreen.kt`, `RelatedTab.kt`, `AiTab.kt`, `ReadingTraceCleanupScreen.kt` | - **共通 Inset Grouped 部品の新設**: `InsetGroupCard`・`InsetDivider`（左インセット付き `0.5.dp`）・`IosToggleSwitch`（`clearAndSetSemantics {}` 付き）・`SegmentedControl` を `ui/component/` に用意する。<br>- **`ModeToggleChip` の温存**: `BookletScreen` が使う `ModeToggleChip` はそのまま残し、`SearchScreen` のみ `SegmentedControl` へ切り替える。<br>- **`ReadingTraceCleanupScreen` の整合**: 同画面の `CandidateRow` や `WithheldRow` も同じグループリスト規約に揃えることで、設定→データ管理→痕跡整理の遷移で見た目が途切れない。<br>- **`UiCopyScanTest`・TalkBack 確認**: `OptionSwitchRow` の行全体 `Role.Switch`、`ModeToggleChip` 相当の `stateDescription` を全部品で維持する。 |
| **区切り4**<br>触り心地・仕上げ | 共用押下モディファイア, `MarginMemoSheet.kt` | - **`IndicationNodeFactory` ＋ `ValueAnimator.areAnimatorsEnabled()`**: Compose 1.7 互換の `IndicationNodeFactory`（またはフォーカスリング保持付き押下モディファイア）を実装し、`CrystalListScreen` と同様に OS アニメーション無効時の即時遷移を JVM テストで固定する。<br>- **`MarginMemoSheetHost` 調整**: `BottomSheetScaffold` の `sheetShape`（上角丸 `22.dp`）と `sheetDragHandle`（`36×5.dp` カプセル）を更新し、`sheetCoveredHeight` の計測と `bleedScreenPadding()`/`screenHorizontalPadding()` の対が崩れないことを実機・JVM で確認する。 |

---

## 付録：本レポートで参照した検証済みコントラスト比サマリー

| 前景色 | 背景色 | コントラスト比 | WCAG 2.1 判定 | 用途・備考 |
|---|---|---:|---|---|
| `#202124` | `#FFFFFF` / `#F2F2F7` / `#EFEFF4` | 16.10 / 14.43 / 14.05 | AA 合格 | 本文・タイトル（ライト） |
| `#8E8E93` | `#FFFFFF` | 3.26 | **AA 不合格** | iOS 標準グレー（採用不可） |
| `#6D6D6D` | `#FFFFFF` / `#F2F2F7` / `#EFEFF4` | 5.17 / 4.64 / 4.51 | AA 合格 | 補助文字の床（`#EFEFF4` まで可） |
| `#6D6D6D` | `#E5E5EA` / `#E8E9FC` / `#FBE5E8` | 4.12 / 4.31 / 4.31 | **AA 不合格** | `#E5E5EA`・淡3色直置き時は `#555555` 等が必要 |
| `#4D3DFF` | `#FFFFFF` / `#F2F2F7` / `#EDECFF` | 6.13 / 5.49 / 5.26 | AA 合格 | Indigo アクセント（文字・10%ティント上とも可） |
| `#FA2D48` | `#FFFFFF` | 3.79 | **AA 不合格** | Apple Music 風ローズ（文字不可） |
| `#E11D48` | `#FFFFFF` / `#F2F2F7` / `#FCE8ED` | 4.70 / 4.21 / 4.00 | **白上のみ可** | 地・ティント面上では AA 割れ |
| `#C81940` | `#FFFFFF` / `#F2F2F7` / `#FCE8ED` | 5.72 / 5.13 / 4.88 | **AA 合格** | 推奨ローズ（全表面・ティント上で 4.5:1 超え） |
| `#9E97FF` | `#1C1C1E` / `#161B2E` | 6.74 / 6.77 | AA 合格 | ダーク Indigo アクセント |
| `#FB7185` | `#1C1C1E` | 6.32 | AA 合格 | ダーク Rose アクセント |
| `#A6ADC2` | `#1C1C1E` / `#161B2E` | 7.60 / 7.62 | AA 合格 | ダーク補助文字 |
