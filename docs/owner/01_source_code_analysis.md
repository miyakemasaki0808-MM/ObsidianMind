# ソースコード解析書

**プロジェクト:** Vigilith AI
**この文書が答える問い:** いまコードがどうなっているか。構成・状態・データの流れ・検証の状態を、コードを開かずに見渡すための地図である。
**測定日:** 2026-12-25。基準は `d3533190` で、作業ツリーは clean。測った値は §0 に集め、ほかの章には日付を書かない

> **`owner/` の文書に出る規模と検証の数字は、この §0 だけが持つ。** ほかの文書は数字を書き写さず、ここへリンクする。

**ここに書くのは、コードを開けば確かめられることだけである。** 守っている約束は1行で書き、理由は正本へリンクする。
なぜそう作ったかは [dev/features/](../dev/features/) と [dev/system/](../dev/system/) が持ち、
いつ何が起きたかは [開発日誌](journal/) と [change_history](../dev/change_history.md) が持つ。

## 目次

- [0. いまの数字](#0-いまの数字) ・ [1. エグゼクティブサマリー](#1-エグゼクティブサマリー) ・ [2. 技術構成](#2-技術構成) ・ [3. 現在のファイル構成](#3-現在のファイル構成)
- [4. アーキテクチャ](#4-アーキテクチャ) ・ [5. ナビゲーションと画面構成](#5-ナビゲーションと画面構成)
- [6. 主要機能のデータフロー](#6-主要機能のデータフロー)
  - [6.1 Vault選択と復元](#61-vault選択と復元) ・ [6.2 ランダムノート表示](#62-ランダムノート表示) ・ [6.3 ノート要約](#63-ノート要約) ・ [6.4 関連ノート](#64-関連ノート) ・ [6.5 さがす](#65-さがす)
  - [6.6 部分要約](#66-部分要約) ・ [6.7 余白メモと「この部分」](#67-余白メモとこの部分) ・ [6.8 当日閲覧履歴](#68-当日閲覧履歴) ・ [6.9 蒸留](#69-蒸留) ・ [6.10 読書痕跡と再会カード](#610-読書痕跡と再会カード)
  - [6.11 読書痕跡の退避と読み戻し](#611-読書痕跡の退避と読み戻し) ・ [6.12 冊子](#612-冊子) ・ [6.13 分野判定](#613-分野判定) ・ [6.14 結晶](#614-結晶) ・ [6.15 ノート内のリンク](#615-ノート内のリンク)
  - [6.16 反証の一文](#616-反証の一文) ・ [6.17 本文の見開き](#617-本文の見開き) ・ [6.18 面を越える引用](#618-面を越える引用) ・ [6.19 机の記憶](#619-机の記憶) ・ [6.20 知識索引とバックナンバー](#620-知識索引とバックナンバー)
  - [6.21 ノートの組版](#621-ノートの組版) ・ [6.22 配下だけの目次](#622-配下だけの目次)
- [7. SAF・Vaultアクセス層](#7-safvaultアクセス層) ・ [8. AI層](#8-ai層) ・ [9. Markdown解析・描画](#9-markdown解析描画)
- [10. 並行処理・ライフサイクル・キャッシュ](#10-並行処理ライフサイクルキャッシュ) ・ [11. エラー処理とフォールバック](#11-エラー処理とフォールバック) ・ [12. データ保護・プライバシー](#12-データ保護プライバシー)
- [13. テスト状況](#13-テスト状況) ・ [14. この文書の更新](#14-この文書の更新)

---

## 0. いまの数字

### 0.1 規模

| | ファイル | 行 | テストの件数 |
|---|---:|---:|---:|
| 本番コード | **267** | **52,354** | — |
| JVMテスト | **252** | **53,998** | **2,929** |
| instrumentation | **51** | **18,590** | **475** |
| debug ソースセット | 4 | 825 | — |

行数は空行とコメントを含む `wc -l` で数え、生成物と Gradle スクリプトは含まない。
本番52,354行の内訳はコメント13,800行・空行4,128行・本体34,426行で、コメントの比率は26%。
テスト件数は行頭の `@Test` を数える。ファイルは `find app/src/main -name "*.kt"` のように置き場ごとに数える。

### 0.2 検証状態

| | 結果 |
|---|---|
| `testDebugUnitTest` | **2,886件すべて成功。** 237クラス、failure 0、skip 0 |
| `scriptTest` | **43件すべて成功。** 2クラス。ゲートとレビュー依頼のスクリプトを見る別のタスクで、手元ではスクリプトが変わったときだけ、CI では毎回走る |
| `lintDebug` | **Error 0 / Warning 0。** 依存更新の催促は hint として出るがゲートに載せない。件数は Lint の最新版情報のキャッシュ次第で揺れる |
| Kotlin のコンパイル警告 | 0。警告があるとビルドが落ちる設定 |
| マージ後マニフェストの権限 | 期待する2件と一致する。AICore への接続と、自己定義の受信権限 |
| `assembleDebugAndroidTest` | CI で通す |
| instrumentation の実行 | 着手した機能のテストを実機で直接走らせる。全件を通すのは前回から100件以上増えた回の通し版で、最後は2026-11-22の361件すべて成功。今の475件はそこから114件増えていて、次の通し版が全件の番になる。手順は `docs/review/device_validation/` が持つ |

実機で確かめていない範囲は、各機能の正本の §10 が持つ。

未対応の課題は [_wip/current_issues.md](../_wip/current_issues.md) が正本で、測定日の時点で中4件・低21件ある。高は無い。

---

## 1. エグゼクティブサマリー

Vigilith AI は、Obsidian の Vault を読み、AI をすべて端末内の Gemini Nano で動かす Android アプリである。
ネットワーク権限を持たず、ノート本文へ書くのは蒸留の太字化だけ。何ができるかは [README](README.md) の機能表が持つ。

- **構造は健全。** 単一の ViewModel を窓口に、実装は17の Controller へ分かれ、状態は1か所だけが持つ。依存の向きや状態の後始末の漏れは JVM テストが落とす
- **検証は厚い。** 純粋なロジックは JVM テスト、描画・SAF・端末AIの一部は実機の instrumentation が見る。件数は §0
- **残る弱点は3つ。** 見た目と手触りは実機検証でしか判定できない。AI の出力の良し悪しは語の重なりまでしか測れない。R8 と署名が未設定で、配布できる成果物がまだ無い

---

## 2. 技術構成

規模の数字は §0 にある。モジュールは `:app` の1つで、debug ソースセットには instrumentation 用の偽 SAF プロバイダと要約の採点器を置く。どちらも release には入らない。

| 項目 | 現在値 |
|---|---|
| Android Gradle Plugin / Kotlin Compose Plugin | 9.1.1 / 2.0.21 |
| SDK | compile 36.1・target 36・min 26 |
| applicationId | `com.vigilith.ai`。`namespace` は `com.example.newproject` のまま |
| Java | 11。Kotlin の `jvmTarget` も 11 |
| buildTypes | `release` を定義。R8 は無効で、署名は未設定 |
| 権限 | `INTERNET`・`ACCESS_NETWORK_STATE` をマージ後マニフェストから除き、`verify<Variant>ManifestPermissions` が期待する2件と増減の両方向で突き合わせる |
| 警告 | Lint の `warningsAsErrors` と Kotlin の `allWarningsAsErrors`。依存更新の3チェックだけ `informational` |
| 主な依存 | Compose BOM 2024.09.03・Navigation 2.7.7・Lifecycle 2.8.7・Coroutines 1.9.0・WindowManager 1.3.0・ML Kit GenAI Prompt 1.0.0-beta2・Room 2.8.5。Room の注釈処理は KSP 2.3.13 |
| テスト | JUnit 4.13.2・Compose UI Test・Espresso 3.7.0 |

- UI は Jetpack Compose だけで組み、View と XML は使わない
- Vault へは SAF と `DocumentsContract` で触れ、ストレージ権限を要求しない
- DI フレームワーク・HTTP クライアント・画像読み込みライブラリは入れていない。データベースは知識索引の Room だけで、Vault から作り直せるものしか置かない
- AI は `AICoreClient` を直接生成する。`StubAiClient` は手で確かめる用に残してある

---

## 3. 現在のファイル構成

本番コードを `app/src/main/java/com/example/newproject/` の下のパッケージ単位でまとめる。テストは §13 と [jvm_test_report](02_jvm_test_report.md) にある。

| パッケージ | 責務 | 境目になる主なクラス |
|---|---|---|
| ルート | 画面の入口と Android 境界 | `MainActivity`：NavHost・起動OP・Vault選択・テーマ。`NoteViewModel`：`Uri`・`ContentResolver`・設定を扱う窓口。`NoteViewModelDependencies`：本番依存の組み立て。`NoteScanCache`：Vault全体のノート一覧とリンクの索引。走査は1本に束ねる。`NoteLoad`：取り消された読み込みの失敗を画面へ出さない |
| `ai/` | 端末AIへの接続とプロンプト | `AICoreClient`：Gemini Nano・`Mutex`・タイムアウト。`PromptBuilder`：10本のプロンプト。`PromptBudget`：完成プロンプトの上限 |
| `controller/` | 機能の実装と横断調停。Android API を呼ばない | `NoteSessionCoordinator`：17の Controller の生成・切替の調停・Vault世代・門番。Controller は要約・検索・部分要約・並べ読み・余白メモ・蒸留・読書痕跡・再会カード・痕跡の整理・痕跡の退避・冊子・分野判定・結晶・本文の解析・反証の一文・知識索引・バックナンバーの17本。`NoteDwellGate`：自動生成の3秒の門番。`NoteReadGate`：結晶の材料の30秒の線。`BesideTally`：並べた相手が右に見えていた時間 |
| `data/` | SAF と端末内の保存 | `NoteRepository`：走査と読み書き。`VaultBrowser`：Vault スコープの操作を `ContentResolver` の裏へ束ねる。`DistillWriteRepository`：蒸留の安全な書き込み。`ReadingTraceStore`：痕跡のサイドカー。`CrystalStore`：結晶のファイル。`FileSummaryCache`：要約の保存。`KnowledgeIndexStore`：知識索引の口で、Room の実装 `RoomKnowledgeIndexStore` と `KnowledgeIndexDatabase` が裏にある |
| `domain/` | Android 非依存の純関数 | 採点・抜粋・解析・照合。`markdown/` の `InlineSyntax` がインライン記法の唯一の解釈器で、表示と蒸留が共有する。`NoteSections` が見出し単位の節を作る。`MemoPassages` が引用と控えた位置を本文へ照らし直す。`MarkdownQuotation` が引用と箇条の入れ物を追い、引用の中の行を見分ける。`KnowledgeIndexLinks` が本文から索引に入れるリンクと1文を取り出し、`Backlinks` が解いて並べる。`NoteFormJudge`・`FormParts`・`ReadingNoteParts` がノートの型と部品の役を決め、`CodeTokens` がコードを色分けの切れ目へ割る。`FolderContents` が配下だけの目次を組む。`FailureText` が失敗を画面の文へ変える |
| `model/` | 依存グラフの葉。他パッケージも `android.*` も import しない | `NoteUiState`：全UI状態。`NoteUiStateStore`：状態の唯一の所有者・機能別の Writer・リセット契約。`state/` に機能ごとの sealed state。`ExploreQueryStore`：さがすで打った言葉の口。日本語の変換を崩さないよう `NoteUiState` の外に置く。`NoteLoadId`：ノートを開くたびに進む番号。`NoteForm`・`AppAccent`：ノートの型とアクセントの色の列挙 |
| `ui/` | Compose の画面 | `AppScaffold`：タブとレール、本文領域とレールの右端を測る外殻。`component/` に浮くタブバー `BottomBar`・その退避 `ReadingRetreat`・押した手触り `PressFeedback`・1枚の面 `GroupedList` などの共有部品。`icon/AppIcons` に線画の記号。`Crystal*` に宝石と動きの幾何。`screen/` に各画面と、本文の位置の口 `BodyPosition`・並べ方の `ReaderLayout`・見開きの `NoteSpread`・`SpreadPagination`・`SpreadTurnGeometry`・机の札の `QuoteChip`・目次の面 `FolderContentsPane`。`BacklinksSection` がバックナンバーの節を組む。`markdown/` に本文の描画と、題の欄 `NoteTitleBlock`・コールアウトの頭 `CalloutLabel`・部品の文字 `FormPartText`・描画と計測が共有する書式 `MarkdownBodyStyle`・見開きの計測 `SpreadBlocks`・選択メニューの `QuoteTextToolbar`・見出しを上端に置く末尾の余白 `EndSpace`。`theme/` に配色と形の役割、`vigilith/` に起動OP |
| `res/xml/` | バックアップ除外 | `backup_rules`・`data_extraction_rules` |

---

## 4. アーキテクチャ

### 4.1 レイヤーと依存方向

```text
Compose UI / MainActivity
     │ イベントを送り、StateFlow を購読する。uiState と設定3つは別の Flow
     ▼
NoteViewModel ─────────────────── Android 境界。Uri・ContentResolver・設定
  │  └ NoteViewModelDependencies    依存の組み立て
  ▼
NoteSessionCoordinator ────────── 横断調停と状態の所有。Android API を呼ばない
  ├ NoteUiStateStore                機能別の Writer を配る
  ├ Controller 17個                 持ち主の一覧は §4.2
  ├ NoteDwellGate                   自動生成の門番
  ├ NoteReadGate                    結晶の材料を控える線
  │
  ├──► NoteRepository ────────────► SAF / DocumentsContract
  ├──► DistillWriteRepository ────► SAF の安全書き込み。復旧レコードは noBackupFilesDir
  ├──► ReadingTraceStore ─────────► SAF / _ReadingTraces
  ├──► CrystalStore ──────────────► SAF / _ReadingTraces/crystals
  ├──► KnowledgeIndexStore ───────► Room。noBackupFilesDir の DB
  └──► UseCase ──► AiClient ──────► ML Kit / Gemini Nano
```

パッケージはすべて同じ `:app` モジュールにあり、依存の向きは一方向だけを許す。
`model` が葉で、`model`・`domain`・`controller` の3層は `android.*` も import しない。
ルートの `MainActivity` と `NoteViewModel` はどの層からも参照されない。`PackageDependencyTest` が import を走査して固定する。
許す向きの表と理由は [architecture](../dev/system/architecture.md) の判断5 にある。

純粋ロジックは `domain/` と、`ui/` の `*Geometry`・`*Measurements`、`ui/screen/` の `ReaderLayout`・`MarginSurface`・`SpreadPagination` に置く。
画面の形を決める判定は `ui`、データや状態の意味を決める判定は `domain` に置く。置き場所を決めるのは責務で、テストのしやすさではない → [architecture](../dev/system/architecture.md) 判断5の4。

### 4.2 状態の持ち主

`NoteUiStateStore` だけが `MutableStateFlow<NoteUiState>` を持ち、UI には読み取り専用の `StateFlow` を公開する。
Controller は独自の Flow を作らず、受け取った Writer で担当の欄だけを書く。

| Controller | 受け取る Writer | 書く欄 |
|---|---|---|
| `SummaryController` | `SummaryStateWriter` | `summaryState` |
| `SearchController` | `SearchStateWriter` | `folders`・`selectedFolder`・`foldersError`・`searchState`・`titleSearch` |
| `SectionChatController` | `SectionChatStateWriter` | `sectionChat` |
| `MarginMemoController` | `MarginMemoStateWriter` | `marginMemoState`・`isMarginMemoSheetVisible` |
| `DistillController` | `DistillStateWriter` | `distillState` |
| `ReunionCardController` | `ReadingTraceStateWriter` | `readingTraceCard` |
| `ReadingTraceCleanupController` | `ReadingTraceCleanupStateWriter` | `readingTraceCleanupState` |
| `ReadingTraceBackupController` | `ReadingTraceBackupStateWriter` | `readingTraceBackupState` |
| `BookletController` | `BookletStateWriter` | `bookletState` |
| `NoteFieldController` | `NoteFieldStateWriter` | `noteFields` |
| `CrystalController` | `CrystalStateWriter` | `crystalLog`・`crystalJustFormed` |
| `SideReadingController` | `SideReadingStateWriter` | `sideReading`。本文の解析結果は `NoteUiState` の外の `StateFlow` に持つ |
| `RebuttalController` | `RebuttalStateWriter` | `rebuttalSentence` |
| `BacklinksController` | `BacklinksStateWriter` | `backlinks` |
| `KnowledgeIndexController` | `KnowledgeIndexProgressWriter` | `knowledgeIndexProgress` |
| `ReadingTraceController` | なし | UIの状態は書かない。読書中のセッションと、並べた時間を数える `BesideTally` を内部に持つ |
| `NoteSectionController` | なし | `NoteUiState` の外に `StateFlow<NoteSectionModel?>` を持つ |

Writer を持たない `noteState`・`relatedNotesState`・`wikilinkTitles`・`todayHistory`・`notePaperTone`・`vaultSelected` は、`NoteSessionCoordinator` 専用のメソッドで書く。`noteLoadId` は `NoteUiStateStore` がノートを開くたびに進める。
関連ノートは `Uri` を持つ走査キャッシュに依存しているので、`NoteViewModel` 側に残っていて Controller になっていない。

`NoteUiState` の外にあるのは次のものである。

- 設定の `darkTheme`・`notePaperAging`・`accent` は、`NoteViewModel` が独立の `StateFlow` で持つ。変わったときにアプリの最上位まで組み直さないため
- ペインの開閉 `marginPaneOpen`、読む形が見開きかの `spreadSelected`、目次を出す場所の `folderContentsPlace` も `NoteViewModel` の `StateFlow` だが、端末に保存しない。Activity の作り直しはまたぎ、プロセスが終われば消える
- 本文の位置の口 `BodyPosition` は、`MainActivity` が本文の一覧の状態と一緒に作り、ノートの画面・全画面・見開きが共有する
- `NoteSectionModel` は `NoteSectionController` が持つ。解析の開始点は Coordinator の `setNoteState()` と `applyReloadedBody()` の2箇所
- 並べ読みで右に出す本文の解析結果は `SideReadingController.blocks` が持つ。`NoteSectionModel` と同じく `domain` の型なので外に出し、読み込み中・読めた・失敗の状態だけを `NoteUiState` の `sideReading` に置く
- 余白メモの書きかけは、`NoteViewModel` が `ComposeMarginMemoDrafts` に Compose の状態で持つ。文字・書き込み先・未確定の送信・引用・控えた位置を一組にしてノートごとに持ち、`MarginMemoController` は `MarginMemoDraftStore` の口だけを通す。入力中の文字を StateFlow 経由で描くと、日本語の変換中に入力が崩れやすいため
- 入力欄のカーソル・選択・変換中の範囲は、画面の `MemoField` がノートごとに持つ。文字の正本は書きかけで、こちらは入力欄の側の写し。面が組み直されても保つため
- `knownNotes` は走査の結果にあるノートの相対パスと参照の対応で、`NoteScanCache` から配る。結晶の一覧で、根拠のノート名を押せるかを決め、宝石を塗る分野を引く。目次のボタンを出すかも、この公開に合わせて決め直す

### 4.3 状態モデル

`NoteUiState` は28の欄を持つ。sealed state は `model/state/` に機能ごとのファイルで置く。

| 欄 | 取りうる状態と、持っている値 |
|---|---|
| `noteState` | Idle / Loading / Success / Empty / Error。Success は蒸留の書き戻し用に `targetUri`・`originalHash`・`distillUnavailableReason` を持つ。本文は先頭の BOM を外した文字列で、`originalHash` はファイルの原バイト列から取る |
| `summaryState` | Idle / Loading / Success / Downloading / AiUnavailable / Error |
| `relatedNotesState` | Idle / Loading / Success。失敗の枝は無い |
| `marginMemoState`・`isMarginMemoSheetVisible` | Idle / Loading / Ready / Error。Ready はメモの一覧、保存の状態、切り詰めたかどうか、前回の訪問を持つ。保存の状態は None / Saving / Held / Saved / Full / Failed / Unconfirmed の1つ。シートは余白メモと部分要約で1枚 |
| `distillState` | Idle / Analyzing / AiNotice / Downloading / Unavailable / Candidates / Saving / Saved / Conflict / RecoveryRequired / RecoveryResolved / Error。AiNotice は端末AIの状態、Unavailable はノート側の理由。Candidates は候補ごとの範囲調整も持つ |
| `bookletState` | Idle / Loading / Open / Failed。Open は引く束と編む束の2つを持ち、それぞれがページ位置を持つ。編む側は種なし・編めない・編めるの3状態 |
| `noteFields` | 分野の索引A。`DocumentRef` ごとに未判定・暫定・確定の3値 |
| `crystalLog`・`crystalJustFormed` | NotLoaded / Loading / Loaded。Loaded はこの Vault の結晶を新しい順に持つ。もう1つは、一覧でまだ見せていない、できたばかりの結晶のファイル名の集合 |
| `readingTraceCleanupState`・`readingTraceBackupState` | 整理は Idle / Loading / Success / Blocked / Error、退避は Idle / Working / Exported / Planned / Imported / Error |
| `notePaperTone` | 放置期間から決めた紙の地色の段階 |
| `readingTraceCard` | 再会カード。Rediscover で過去の痕跡が見つかったときだけ入る。前回並べた相手も持つ |
| `sectionChat` | 部分要約。`summaries` はノートを開いている間に作った要約を最近作った順に持ち、1節ごとに節・要求の番号・見出し名・要約・生成中か・出せなかった理由と、面を出さずに頼んで理由をまだ見せていないかを持つ。`batch` は全節の要約で、作る節・走っているか・断られ続けて止まったかを持つ |
| `sideReading` | 並べ読み。Idle / Loading / Ready / Failed で、右で眺めている関連ノートと、右の面が資料か書きかけかを持つ |
| `rebuttalSentence` | 反証の一文。選んだ原文の一文と出どころの関連ノート。無ければ null |
| `backlinks`・`knowledgeIndexProgress` | バックナンバーは Idle / Loading / Ready / Unavailable で、Ready は並べ終えた全行を持つ。索引の進み具合は Unknown / Building / Ready / Failed で Vault 単位 |
| `titleSearch`・`folders`・`selectedFolder`・`foldersError`・`searchState` | さがす。タイトルのモードは Idle / Scanning / Matches / Error、AI のモードは範囲と、Idle / Loading / Success / Error の結果 |
| `wikilinkTitles`・`todayHistory`・`vaultSelected` | 現ノートのリンク先タイトル、当日の閲覧履歴の最大10件、Vault を選んだか |
| `noteLoadId` | ノートを開くたびに進む番号と、発行した Store の印。節の開閉を、ノートを替えたら畳むために画面が比べる |

**切替で何が落ちるか**

| 契機 | 落とすもの |
|---|---|
| ノート切替。`withNoteScopedReset()` | 紙の地色・要約・関連・反証の一文・バックナンバー・余白メモの一覧とシート・部分要約・並べ読み・再会カード |
| Vault 切替。`withVaultScopedReset()` を追加で当てる | さがすの範囲と結果・閲覧履歴・痕跡の整理と退避・冊子の束・分野の索引・結晶の一覧とできたばかりの印・索引の進み具合 |
| 状態変換の外で落とすもの | 蒸留の状態は `DistillController` が自分で扱う。余白メモの書きかけは `NoteUiState` の外にあるので、Vault 切替でだけ `MarginMemoController.clearVaultScoped()` が捨てる。ノートを替えても書きかけは残る。並べ読みの本文の解析結果は、ジョブを止める `cancelNoteScopedJobs()` が一緒に消す |
| どちらでも残すもの | `noteState` と `wikilinkTitles`。Vault 切替の直後に新しいノートで差し替わる |

ノート切替では、ジョブの停止と状態のリセットを必ず対で行う。`NoteSessionCoordinator.onNoteChanged()` がこの2つと Loading への遷移を1手で行う。
契約の全体と、ジョブはノート単位で結果は Vault 単位という分野判定・結晶・余白メモの書きかけの形は [architecture](../dev/system/architecture.md) の判断2と判断4 にある。

---

## 5. ナビゲーションと画面構成

### 5.1 ルート

| 種別 | route | 画面 |
|---|---|---|
| タブ | `note`・`search`・`related`・`ai`・`options` | ノート・さがす・関連・AI・オプション |
| 全画面 | `note_fullscreen`・`booklet`・`crystal_list`・`data_management`・`reading_trace_cleanup` | 全画面ノート（バーとシステムバーを隠す）・冊子・結晶の一覧・痕跡の書き出しと読み戻し・孤児になった痕跡の整理 |

見開きは route を持たない。レールの見開きのタブは、ノートの行き先の中の読む形を替えるだけで、ノートのタブと本文の一覧の状態と位置の口を共有する。

タブ間は `navigateToTab()` で移る。冊子から「これを読む」で渡るときだけ `note → booklet → note` と積み、`BookletRouteContractTest` と `BookletNavigationTest` が固定する。
束はメモリにしか無いので、プロセス復元で冊子ルートだけが戻ったらノートタブへ返す → [tab_navigation](../dev/system/tab_navigation.md)。

### 5.2 並べ方

`AppScaffold` は Expanded 幅で左のレール、それ以外で下のバーを出し、全画面ルートではタブを出さない。下のバーは本文に重なって浮く半透明の帯で、読み進めると退き、戻すと出る。縦の折り目のある窓のレールには、ノートのすぐ下に見開きのタブが出る。本文はどの形でも最初の子として組むので、Fold の開閉で作り直しても保存値が同じ位置へ戻る。

ノートタブの並べ方は `readerLayoutFor` が上から決める。

| 並べ方 | いつ | 中身 |
|---|---|---|
| 左右2列 | 低い横長 | 左に見出し・操作・再会カード、右に本文 |
| 余白ペイン | ✎ か目次の入口でペインを開いていて、縦の折り目があるか、横幅が Expanded | 左に本文、右に「この部分」か配下だけの目次。ペインが出ている間は机の画面になる |
| 見開き | 見開きのタブを選び、ペインを閉じていて、縦の折り目が本文領域にあり、1行の字数・行数・巨大なブロックの条件を満たす | 本文を左右2ページに組む → §6.17 |
| 縦積み | それ以外。横の折り目も | 見出し・操作・再会カード・本文 |

並べ方は端末の種類ではなく窓の大きさで決め、キーボードを除いた大きさを使う。折り目は `FoldingFeature` から取り、本文領域の座標へ直す。
**開いた直後と起動し直した後は、いつも縦積みのふだんの画面から始まる。** 机は ✎、見開きはタブで入る。ペインや見開きを出せない窓へ移ると外殻が閉じ、出せる窓へ戻っても開かない。出せるかは外殻がレールのある状態の本文領域を測って決め、閉じる判定と描画が同じ値を読む → [fold_experience](../dev/system/fold_experience.md) §6、[margin_pane](../dev/features/margin_pane.md) §5.4

**机の画面。** 余白ペインが出ている間は、レール・見出し・操作の行をしまい、本文とペインを同じ大きさで並べる。
操作は折り目の右の面の上のつまみを下へ払って出す帯に入り、横に払うと片側を1画面にできる。つまみは面の外に重ねるので片側を1画面にしても残り、見開きでも同じ場所にある。帯が出ている間はレールが左端に重なって出る。操作の判定と動きは [margin_pane](../dev/features/margin_pane.md) §5.1、面の契約は [fold_experience](../dev/system/fold_experience.md) が持つ。

### 5.3 外殻の見た目

場は淡い3色か夜の紺の1つで、強い色は利用者が選ぶアクセント1色だけに使う。関連する行は1枚の面にまとめ、見出しも面の中に置く。押すと部品は縮んで戻り、行は面の色だけが変わる。
タブバーが退いて空いた所まで本文は伸びるが、伸びた分だけで見えた段落は読んだ所に数えない → [theme_and_ui_refactor](../dev/system/theme_and_ui_refactor.md) 判断3・8〜11

記号はすべて `AppIcons` の線画で描く。この文書の `✎` と `💬` は、メモのボタンと要約のボタンを指す呼び名である。

### 5.4 画面ごとの責務

- **ノート**: ランダム表示と冊子のボタン。開いた Fold ではレールのタブで見開き。本文と文字の選択。見出しの右にフォルダ・`💬`・`✎`・全画面、机の画面では帯の中。本文の見出しの脇にメモの件数の印。Rediscover で痕跡があれば再会カード。本文のリンクを押して開く。文字を選ぶと「引用して書く」。読書位置を痕跡へ報告する
- **全画面**: 読むための面。置く入口は閉じる `✕` と、書くための `✎` だけ。`✎` は指で動かせ、シートより手前に描き、シートが出ている間は同じ位置でしまう記号になる
- **さがす**: タイトル｜AI の2モード。開くといつもタイトルのモードで、打つ前は今日読んだノートを出す。AI のモードは範囲のチップと自然文で3件を選ぶ
- **関連**: 規則の候補と AI 推薦を別の節に出し、AI の状態を出し分ける。その下に反証の一文とバックナンバーの枠
- **AI**: 要約、結晶の一覧への入口、蒸留の起点、モデルのダウンロードの進捗
- **オプション**: Vault の変更、データ管理、ダークモード、アクセントの色、ノートの紙色。ダークモードは OS に追従しない
- **通知**: Snackbar で知らせる機能は無い。バックグラウンドの AI は記号と面の中身で静かに示す

---

## 6. 主要機能のデータフロー

各機能を同じ形で書く。先頭に1文、次に **入口**・**状態**・**書く先**・**AI**・**正本**、続けて **流れ** と **約束**。当てはまらない項目は省く。
**約束**はデータの整合・直列化・世代の照合に関わる不変条件だけを書き、表示の細かい規則と理由は正本が持つ。

### 6.1 Vault選択と復元

Vault を選ぶと、旧 Vault に属する処理を止めてから新しい Vault を指す。

- **入口**: ノートタブの選択ボタン、オプションの「Vaultを変更」
- **状態**: `vaultSelected`。**書く先**: `SharedPreferences` に Vault の URI
- **正本**: [architecture](../dev/system/architecture.md) の判断4、[saf_boundary_gateway](../dev/system/saf_boundary_gateway.md)

```text
OpenDocumentTree → 読み書きできる永続URI権限を取る → NoteSessionCoordinator.onVaultChanged()
  ① 記録中の読書セッションを保存せずに捨てる
  ② vaultGeneration を進める
  ③ 新しい Vault を指し、全体ノートと関連ノートのキャッシュを捨てる
  ④ Vault 単位の状態とジョブを捨て、ノート単位のジョブを止める
→ ランダムノートを1件読む
```

- ①〜③の順序を変えない。変えると旧ノートの痕跡が新しい Vault へ入るか、旧世代の結果が素通りする
- 次回の起動は保存した URI を戻すだけで、ノートは自動で読まない。起動OP はコールド起動でだけ流し、ランチャーの再タップは `LauncherEntry` が畳む

### 6.2 ランダムノート表示

Vault の全 `.md` から1件を引いて開き、ノートに結び付く処理を始める。

- **状態**: `noteState`・`wikilinkTitles`・`todayHistory`
- **正本**: [rediscover](../dev/features/rediscover.md)

**流れ**: `loadRandomNote()` が旧ノートのジョブを止め、Loading への遷移とノート単位の状態のリセットを1手で行う。Vault 全体を走査し、前の走査を終えてから60秒以内なら使い回し、走査の途中なら同じ走査を待つ。
`_AI補記`・`_ReadingTraces`・`.obsidian` を除いた `.md` から1件を選び、先頭の BOM を外して読む。読書セッションを始めて閲覧履歴に記録し、Rediscover なら再会カードの照合、続けて要約・関連ノート・分野判定・結晶・バックナンバーを始める。関連ノートが届いたら反証の一文。

`openNote` も同じ経路を通る。Markdown が無ければ `Empty`、読めなければ `Error` になる。

### 6.3 ノート要約

開いたノートを2〜4文に要約する。同じ入力の要約は端末に残し、開き直しても作り直さない。

- **状態**: `summaryState`
- **書く先**: `noBackupFilesDir/summary_cache/`。鍵は完成したプロンプトの SHA-256 で、1件1ファイル、古い順に消す
- **AI**: 1回。3秒の門番の後
- **正本**: [note_summary](../dev/features/note_summary.md)、[background_ai_ux](../dev/system/background_ai_ux.md) §7

**流れ**: `Ready` なら保存済みを出すか、門番を待って生成する。`NeedsDownload` ならダウンロードを始めて進捗を出し、終わったら要約と関連ノートをやり直す。
`Downloading` は何もしない。`Unsupported`・`TemporarilyUnavailable` は `AiUnavailable` で、要約パネルを出さない。失敗は `Error`。

- 保存済みを引くところまでは門番の手前で行う。開き直したノートの要約は待たされない

### 6.4 関連ノート

規則で決まる候補と、AI が選ぶ候補を2段で出す。AI が失敗しても規則の候補は出る。

- **状態**: `relatedNotesState`。失敗の枝は持たない。走査キャッシュに依存するので `NoteViewModel` に残っていて、Controller になっていない
- **AI**: 1回。候補のIDだけを返させる。3秒の門番の後
- **正本**: [related_notes_ai](../dev/features/related_notes_ai.md)

**流れ**: 規則は、本文の wikilink に一致するノートと、ファイル名の採番が同じグループのノートを最大5件拾う。
AI はタイトルの話題で全 Vault から40候補に絞り、本文で肉付けして並べ直し、一時ID `C01..` を振って予算内へ縮めて渡す。返ったIDを実ノートへ解決し、規則と重複を除いて最大5件を返す。
AI推薦の行には、並べ直しで計算した近さのうち最も効いた1つを根拠として添える。タグが共通・書き出しが近い・題名が近い、のどれかで、弱い重なりなら添えない。frontmatter のタグと別名は確実に読める書き方だけを読み、読めない形が混ざったキーはまるごと使わない。

- AI が使えない、未準備、失敗、のどれでも規則の結果だけを返す。自動で走る機能なので理由は見せない
- 開いた Fold のペインの「このノートの関連」も同じ候補を使い、そこから AI を呼ばない。根拠はペインには出さない

### 6.5 さがす

タイトルで Vault 全体を探すか、自然文で Nano に3件を選ばせる。開くといつもタイトルのモードで始まる。

- **状態**: `titleSearch`・`folders`・`selectedFolder`・`foldersError`・`searchState`。打った言葉は ViewModel の `ExploreQueryStore` が持ち、モードだけを画面が持つ
- **AI**: AI のモードのボタンで1回。タイトルの一覧だけを渡し、本文は渡さない
- **正本**: [ai_picker](../dev/features/ai_picker.md)

**流れ**: タブを開くと Vault 全体の一覧とフォルダの一覧を受け取り始める。タイトルのモードは打つたびにファイル名を照らし、完全一致・前方一致・部分一致の順に件数を絞らず並べる。同じ名前のノートにはフォルダの場所を添え、0件なら同じ言葉で AI のモードへ移る1行を出す。
AI のモードは受け取った一覧を範囲で絞り、40件を超えたら拡張子を除いた名前の文字の重なりで絞ってから Nano が3件を選ぶ。同じ名前の候補には、予算の残る限り場所を添えて渡し、結果の行にも場所を出す。Nano が使えないか、候補のIDを1件も返さなかったら、文字の重なりの順で選んで注記を添える。

- 打った言葉・範囲・AI の結果は、タブを離れても残し、Vault を替えたときだけ捨てる。走行中の AI の検索も、タブを離れただけでは止めない。範囲に選んだフォルダが外で消えていたら、開き直したときに「すべて」へ戻す

### 6.6 部分要約

節を2〜4文に要約し、「この部分」の面に出す。見出しの `💬` は全節を作り、面の「この節を要約」は今の節を1本作る。

- **入口**: 見出しの右の `💬`、面の中の「この節を要約」。全画面には置かない
- **状態**: `sectionChat`。入口の記号は `sectionBatchStatus` が全節の状態から導き、要約・作業中と数・済み・注意に変わる
- **AI**: 1節につき1回。節の本文は1,500文字まで。全節は1回に15節まで
- **正本**: [section_ai_chat](../dev/features/section_ai_chat.md)、[margin_pane](../dev/features/margin_pane.md)

**流れ**: 全節は固有の本文が100字以上の節を、今の節から末尾へ、続けて先頭から今の節の手前まで順に作る。全部の節が短ければ今の節だけを作る。
面が出ていれば要約の行へ送り、出ていなければ面を出さずに裏で作る。読み進めると作った節の要約が押さずに面に出て、まだの節は次に作る。15節で止まったら、押し直すと続きを作る。
端末AIが `Ready` でなければ全節を始めず、理由を押した時点の今の節に出す。面を出さずに頼んだときは、その節を本文が映したときに面を出して一度だけ見せる。

- 1つの生成係が作る節の列を順に消化する。全節の間に別の節を頼むと、取り消さず次に作る
- AICore に断られたら10秒待って同じ節をやり直し、3回続けて断られたら止める。背面の間は次の節を始めない。失敗が3節続いても止める
- ノート切替・Vault 切替と、蒸留で本文を読み直したときに全部捨てる

### 6.7 余白メモと「この部分」

本文の隣の「この部分」に、今の節のメモ・前回の読書の跡・部分要約・書く欄を集める。
開いた Fold ではペインとして本文の右に置き、そのあいだノートタブは机の画面になる。それ以外の窓と全画面では本文と併存するシートになる。中身は1つの部品が組み、置き場所だけが変わる。

- **入口**: `✎`、全画面の右下の `✎`、本文の見出しの脇の印、再会カードの「前回のメモを見る」、`💬`、選択メニューの「引用して書く」
- **状態**: `marginMemoState`・`isMarginMemoSheetVisible`・`sideReading`。書きかけは `NoteUiState` の外の `ComposeMarginMemoDrafts`、ペインの開閉は保存しない `marginPaneOpen`
- **書く先**: `_ReadingTraces/*.json` の `memos` 配列。Vault の `.md` には触れない
- **AI**: 余白メモと並べ読みは呼ばない。呼ぶのは同じ面に載る部分要約の行だけ
- **正本**: [margin_pane](../dev/features/margin_pane.md)、[reflect_margin_memo](../dev/features/reflect_margin_memo.md)

```text
ノートを表示した後に1回だけ読む。永続・保存待ち・預かりの3箇所を合流したメモと、前回の訪問を返す
書き始めた瞬間の本文の節が書き込み先になり、文字がある間は動かない。読んでいた位置も控える
置く → 送信を書きかけに控えてから保存を頼む
  保存・預かり → 受理       満杯・失敗 → 未受理。文字を残す
  結果を待たずにノートを離れたら、戻って読んだ一覧と送信そのものを照合する
```

**並べ読み。** ペインの「このノートの関連」から選ぶと、右がそのノートの本文に替わる。右は眺めるだけで、訪問・履歴・要約・分野判定・メモのどれにも渡さない。
`SideReadingController` が今のノートを前提にする Controller から切り離して持ち、「このノートへ移る」で普通に開き直す。
右のノートの中のリンクは右のまま辿り、辿った順は持たない。Fold を閉じても並べ読みは終えず、✎ で机を開くと同じノートを同じ位置で出す。終えるのは利用者が机をしまう操作だけ。
見出しの印・前回のメモ・要約の入口を押しても閉じず、右を書きかけへ替えて送る。右の面の「書きかけ｜資料」の切替は §6.18 にある。

- 1回の送信で保存されるのは1件だけ。受理は件数ではなく、送信の保存値と時刻の組で照合する
- 書きかけはノートごとに持ち、同じ Vault の間はノートを替えても残す。Vault を替えると捨てる
- メモと訪問は書いたときの見出し名だけを持ち、表示のたびに `HeadingIndex` で今の見出しと照合する
- 保存と削除は同じ錠で直列化する。訪問の保存で容量が足りないときは、メモに触れず訪問だけを書く

**上限**: メモ1件は1,024バイトで、超えたら切って必ず示す。1ノート20件で、達したら置けず、古いものを捨てない。未確定の送信は1ノート1件。痕跡ファイル全体は256KB。

### 6.8 当日閲覧履歴

その日に開いたノートを最大10件、さがすタブに出す。状態は `todayHistory`、書く先は `SharedPreferences` の日付キー付きの JSON。
日付が変わると消え、同じノートは先頭へ移る。

### 6.9 蒸留

AI が原文の重要箇所を選び、ユーザーが確認した箇所だけを元ノートで `**太字**` にする。AI は文章を作らず、選ぶだけ。

- **入口**: AIタブ。**状態**: `distillState`
- **書く先**: 元ノートの `.md`。`**` を挿すだけで、既存の文字は消さない
- **AI**: 1回。候補のIDだけを返させる
- **正本**: [reflect_distill](../dev/features/reflect_distill.md)

```text
本文を文へ分ける。UTF-16 のオフセットを保ち、保護範囲には境界を置かない
  → AI を使わずに採点して候補を絞る → AI が候補のIDを返す。渡した候補の外のIDは捨てる
  → 調整シートで範囲を選ぶ → オフセットの降順で ** を挿す
  → DistillWriteRepository が保存し、本文だけを読み直す
```

- 保存は原バイトの SHA-256 を二重に照合し、復旧レコードを `noBackupFilesDir` へ原子的に確定してから書き、出力のハッシュを確かめる。元のファイルの BOM は戻す
- 中断したら起動時に復旧を判定する。復旧はノートをまたいで残す
- 太字率30%は保存を止めない目安で、超えたら候補一覧・調整シート・保存確認に警告を出す

### 6.10 読書痕跡と再会カード

読書位置を自動で記録し、Rediscover で同じノートを引いたときだけ、前回どこまで読んだかとその中身を再会カードに出す。

- **状態**: `readingTraceCard`。枠に何を出すかは、カードと `summaryState` から純関数 `reunionSlot` が決める
- **書く先**: `_ReadingTraces/<sha256(相対パス)>.json`。ベストエフォートで書く。前後の要約だけは `noBackupFilesDir` に置く
- **AI**: 再会1回につき多くて1回。3秒の門番の後
- **正本**: [reflect_reading_trace](../dev/features/reflect_reading_trace.md)、[reunion_card](../dev/features/reunion_card.md)

訪問の記録と余白メモの保存は `ReadingTraceController`、照合・前後の要約・問いの選別は `ReunionCardController` が持ち、サイドカーの錠を共有する。

```text
読んでいる間  最後に見えたブロックと割合を報告し、最も深い位置をメモリで更新する
離れたとき    能動読書が10秒以上なら訪問を記録し、開いた時点の Vault キーを添えて保存する
Rediscover    同じ痕跡への保存が走っていれば待つ → 見出しの1文だけのカードをすぐ出す
  途中まで    読み進めたところの前後を、保存済みの要約か Nano で2文に要約する
  読了        当時の問い・古い前提の候補があれば Nano が1件選ぶ。無ければノートの要約の先頭1文
```

- サイドカーは schemaVersion・バイト上限・checksum で検証し、壊れていればカードを出さない
- 訪問は直近30件を持ち、延べ回数は別に積む。訪問には並べた相手を1件まで載せる → §6.19
- 1回目の再会から枠を出す。照合が待つのは同じ痕跡への保存だけで、別の痕跡の保存が止まっていても待たない
- 問いの候補は書き手の文だけで、素の引用と quote・cite のコールアウトの中の文は外す
- 読書時間は背面と冊子の間を数えない。止める理由は `ReadingPauseReason` の集合で持つ

### 6.11 読書痕跡の退避と読み戻し

痕跡を1ファイルへ書き出し、そこから読み戻せる。書いた余白メモは作り直せないので、フォルダごと失ったときの退避先になる。

- **入口**: オプションの「データ管理」。**状態**: `readingTraceBackupState`
- **書く先**: 選んだ場所に1つの JSON。読み戻しでは `_ReadingTraces/`
- **正本**: [reading_trace_backup](../dev/features/reading_trace_backup.md)

**流れ**: 書き出しは痕跡を全部まとめて1つの JSON にする。読み戻しは下見を出し、ユーザーが適用を選んで初めて書く。適用中は中止できる。

- 端末に無かった痕跡を受け入れる形で併合し、既存を黙って上書きしない。メモは欄ごとに合流し、上限を超えるノートは保留する。引用と並べた相手も一緒に運ぶ

### 6.12 冊子

ランダムを1回押して10枚の束を作り、上へ繰る。冊子の中では AI も訪問の記録も走らない。

- **入口**: ノートタブの冊子のボタン。**状態**: `bookletState`。Vault 単位。**AI**: 呼ばない
- **正本**: [booklet_mode](../dev/features/booklet_mode.md)

**流れ**: 束は参照・タイトル・扉の1行だけを持ち、本文は持たない。扉は今のページと前後1ページだけを境界付きで読み、本文から代表の1行を選ぶ。生成はしない。
「これを読む」で通常表示へ渡ったときに、初めて訪問の記録・要約・関連ノートが始まる。
**編む束**は、冊子へ入る直前のノートを種に、済んだ AI 推薦から2つ目の束を作る。追加の AI 呼び出しも I/O も無い。

- 束の寿命は Vault 単位で、ノートから戻れば同じ束が同じページ位置で残る

### 6.13 分野判定

ノートを開いたときに、AI が固定リストの6分野から1つを選ぶ。冊子の紙と結晶の宝石の色になり、画面には進捗も失敗も出さない。

- **状態**: `noteFields`。分野の索引A。Vault 単位
- **書く先**: 確定を `SharedPreferences` に1件1キーで。バックアップからは除く
- **AI**: 1回。抜粋とフォルダ由来のヒントを渡し、IDを1つ返させる。3秒の門番の後
- **正本**: [note_field_color](../dev/features/note_field_color.md)

**流れ**: 走査ではフォルダ名を辞書と照合し、当たればヒントを暫定として索引Aへ載せる。メモリだけに置く。開いたときは、現在の入力版の確定があれば何もせず、無ければ入力指紋から答えへの表である索引Bを引き、それも無ければ AI に頼む。分野か NONE を確定として永続し、失敗は暫定のまま、キャンセルは何も書かない。

- 未判定・暫定・確定の3値は、同じ入力版の中では一方向にしか進まない。入力指紋は AI へ渡したものすべてを含む
- 索引Aへの書き込みは1箇所に直列化し、確定を消さない
- ジョブはノート単位、索引は Vault 単位。モデルのダウンロードを自動で始めない

### 6.14 結晶

読んできたノートの要約から、別々のノートに共通する筋を AI が1文にまとめ、Vault に溜める。

- **入口**: ノートを開いて相対パスが確定したとき。見るのは結晶の一覧で、AIタブにはそこへの1行だけがある
- **状態**: `crystalLog`・`crystalJustFormed`。どちらも Vault 単位
- **書く先**: `_ReadingTraces/crystals/` に1件1ファイルで、既存は書き換えない。材料の控えは `noBackupFilesDir`
- **AI**: 1日に多くて1回。今のノートと他の最大5件の要約の断片を渡す
- **正本**: 作り方は [reflect_crystal](../dev/features/reflect_crystal.md)、見せ方は [crystal_gallery](../dev/features/crystal_gallery.md)

```text
冊子と背面を除いて合計30秒読むのを待つ（NoteReadGate）→ 要約を待つ → 材料を控える
  → 今日まだ試しておらず、まだ渡していない材料が3件ある → 再会カードの照合を待つ → Nano
  → 選択と1文が読めたら保存を依頼する。保存はノート切替で止めない
  → 保存が成功し、Vault の世代が同じなら一覧へ1回だけ足す
```

**一覧**は夜の展示室で、月ごとのガラスのケースに宝石を新しい順に並べ、押すと額に1文と根拠を開く。地はテーマに関わらず夜の色。宝石の色は冊子と同じ分野の索引から引くので、新しい AI 呼び出しは無い。
このアプリが足したばかりの結晶は、一覧で全体が見えたときに一度だけ、2片が寄って宝石になる動きで見せる。常時の動きは画面に1つの時計から導き、見えていない間とアニメーションを切った端末では止める。

- 試す条件の判定・送信・記録は、予算で落とした後の同じ候補の集合で行う
- 一覧の読み込みは、その Vault への保存が終わるのを待ってから列挙する
- できたばかりの印は一覧へ足すのと同じ `update` で付け、ノートを替えても残す。落とすのは一覧が動かし始めたときと Vault 切替だけ

### 6.15 ノート内のリンク

本文の `[[ノート]]` と `[文字](ノート.md)` を押すと、そのノートを開く。見出しつきのリンクはその見出しから開く。

- **入口**: 通常表示と全画面の本文のリンク。補助の面で眺めているノートの中のリンクは、補助の面のまま辿る
- **状態**: 持たない。始まりの位置は画面の保存値
- **正本**: [note_links](../dev/features/note_links.md)

**流れ**: 軽く押すと、走査結果のリンクの索引から1件を引く。補助の面を出せる窓では補助の面に、それ以外と全画面では今のノートとして開く。同じノートなら見出しへ送り、見つからなければ知らせだけを出す。長押しの後に指を離しても開かない。見出しは本文の最初の行に置き、後ろが短ければ末尾に余白を足して送り直す。

- 同じ名前のノートは、今のノートと同じフォルダ、パスの短いもの、辞書順の順で1つに決める
- リンクの索引は本文を書き換えても捨てず、Vault 切替でだけ捨てる

### 6.16 反証の一文

関連ノートの本文から、いま読んでいるノートの主張と最も食い違う一文を1つだけ選び、原文のまま見せる。AI は選ぶだけで、文を作らない。

- **入口**: 関連ノートの結果が届いたとき。関連タブの枠と、開いた Fold のペインの「このノートの関連」の直下に出る
- **状態**: `rebuttalSentence`。ノート単位で、保存しない
- **AI**: ノートあたり1回。候補のIDだけを返させ、食い違うものが無ければ `NONE`。3秒の門番を通すが、関連ノートが先に通っているのでほぼ素通りになる
- **正本**: [rebuttal_sentence](../dev/features/rebuttal_sentence.md)

**流れ**: 関連ノートが届くと、候補から本文を読み直すノートを最大8本選ぶ。本文に見えるとおりの文字で文へ割り、12〜120字の文を1ノート3件、総数12件まで並べて Nano に渡す。許可したIDが返ったら、その原文と出どころを書く。

- 候補の文字と文の切り方は、本文の画面と同じ解釈器で決める
- 失敗・非対応・空振りは何も出さず、モデルのダウンロードを始めない
- 蒸留で本文を差し替えても残す。一文は他ノートの原文なので有効なまま

### 6.17 本文の見開き

開いた Fold の本の形で、本文を左右2ページに組む。行は折り目をまたがない。

- **入口**: 左のレールの見開きのタブ。縦の折り目のある窓だけに出る
- **状態**: 読む形の `spreadSelected` は保存しない。読む位置はノートの画面の保存値に置き、位置の正本は本文の一覧の状態のまま。**AI**: 呼ばない
- **正本**: [note_spread](../dev/features/note_spread.md)、[fold_experience](../dev/system/fold_experience.md) §6

**流れ**: タブを選ぶと入れるかを決める。条件はペインを閉じている・縦の折り目・1行16字以上・12行以上・8,000字を超えるブロックが無いこと。
ブロックを描画と同じ書式で測り、約4msごとにフレームへ譲って、組めた見開きから出す。割った段落は表示文字列の切れ端を同じ幅で組み直して描く。
見開きの境目では、見出しの節・箇条・表・引用・コードを割らずに次の見開きへ送る。左右のページの間では割ってよく、段落と、1見開きに入らないまとまりは割る。めくりが止まったら、読む位置をその見開きの左ページの先頭にして一覧へ書き戻す。

- 読む位置はブロックと文字の位置で持ち、組み直しでは動かさない。変わるのはめくりが決まったときと外からの送りだけ
- 縦の流しとはブロック単位で受け渡し、ブロックの中の位置は渡さない。見開きを離れて戻ったときは、一覧のブロックを先に照らす
- 組版の結果は、出す直前に今のノートと解析結果の鍵で照合する

### 6.18 面を越える引用

本文の一節を選んで余白メモへ移し、自分の言葉を添えて置く。置いたメモの引用を押すと、本文がその段落へ飛ぶ。

- **入口**: 今のノートの本文の選択メニューの「引用して書く」。開いた Fold の机で2面が並んでいるときは、選んだ範囲の端に出る札も。右のノートからは引かない
- **状態**: 置く前は書きかけの `MarginMemoDraft`、置いた後はメモの `passage`。札は画面だけが持つ。右の面の出し分けは `sideReading` の `SideFace`
- **書く先**: `_ReadingTraces/*.json` のメモの欄。本文には触れない。**AI**: 呼ばない
- **正本**: [margin_quote](../dev/features/margin_quote.md)

**流れ**: 選んだ位置で引用元を決め、前後の文字を各32バイト控える。決まらなければ付ける場で候補から選ぶ。書きかけに引用が付き、書き込み先は引用した段落の節になる。
表示のたびに文字で本文へ照らし直し、確定なら押すと飛び、特定できなければ候補を見せ、見つからなければ押せない。

- 引用は1,024バイトまで。超える選択は切れる部分を置く前に見せる。引用だけでは置けない
- 本文の位置は保存しない。前後の文字が両方合う候補がちょうど1つのときだけ確定し、黙って候補のどれかへ飛ばない
- 引用の無いメモは書き始めた頃に読んでいた位置を控え、1か所に決まれば「書いた頃の位置へ」で戻れる
- 照らし直しは本文の大きさに比例するので Main の外で行い、材料は本文の解析と一緒に作る
- 並べ読みの間に引くと右を書きかけに替え、右のノートは隠して位置ごと保つ。置いて書きかけが空になると資料へ戻る

### 6.19 机の記憶

机で右に並べて読んだ相手を訪問に1件控え、次の再会カードで名前を返す。利用者の操作は増えない。

- **入口**: 開いた Fold の並べ読み。再会カードの名前の行
- **状態**: 数えている間は読書の区間の `BesideTally`。カードは `readingTraceCard` の `lastBeside`
- **書く先**: `_ReadingTraces/*.json` の訪問の欄。**AI**: 呼ばない
- **正本**: [desk_memory](../dev/features/desk_memory.md)、[fold_experience](../dev/system/fold_experience.md) の契約3

**流れ**: 右に資料として見えていた時間を相手ごとに足し、ノートを離れるときに30秒以上の中で最も長い1件を訪問に載せる。
再会カードは前回の訪問に相手があれば「前回は『X』と並べて読んでいました」と添える。余白ペインを出せる窓では、名前を押すと机を開いて右に相手を先頭から出す。

- 書きかけを出している間・本文だけの間・読み込み中・背面・冊子の間は数えない
- 保存できない相手は候補から外し、相手無しで訪問を保存する
- 相手は控えた相対パスの完全一致で引き、見つからなければ知らせるだけで痕跡を書き換えない
- カードの枠の1件とボタンの列は変えない。返すのは前回の訪問の相手だけ

### 6.20 知識索引とバックナンバー

Vault のノートのリンクを端末内の DB に持ち、今のノートへリンクしているのに久しく読んでいないノートを3件、リンクを書いた1文つきで出す。

- **入口**: 作るのは Vault を開いたときと、走査の公開・本文の書き換えのたび。出すのは開いた Fold の余白ペインと関連タブ
- **状態**: `knowledgeIndexProgress` は Vault 単位、`backlinks` はノート単位。節と「ほか N 件」の開閉は画面が `noteLoadId` で持つ
- **書く先**: `noBackupFilesDir` の Room の DB。版を上げたら移行を書かずに作り直す。**AI**: 呼ばない
- **正本**: [knowledge_index](../dev/system/knowledge_index.md)、[backlinks](../dev/features/backlinks.md)

**流れ**: 走査の結果と DB の行を突き合わせ、新しいノート・日時の変わったノート・アプリが書き換えたと控えたノートだけを、同時に4本まで読む。リンクは書かれたまま、1文とその中のリンクの範囲、「このノート」へ替えてよい名前の長さと一緒に持つ。
ノートを開くと、名前の鍵で絞ったリンクと今のノートから出るリンクを1つのトランザクションで引き、本文のリンクと同じ規則で解く。今のノートへ着く出どころから互いのリンクの相手を除き、痕跡の最後に読んだ日の古い順に並べる。

- 突き合わせは Vault ごとに1本ずつ走り、DB へ書くのは書き換えの番号が最新のときだけ。読み切れない走査では行を消さない
- 索引が今のノートをまだ読んでいなければ出さずに待つ。突き合わせが途中で止まっても引く側へ知らせる
- 痕跡は読むだけで錠を取らない。結果は照会がまだ取り消されていないときだけ書く

### 6.21 ノートの組版

本文の書き方からノートの型を技術書・読書ノート・標準の3つに分け、型に合った部品で組む。本文の字は変えない。

- **入口**: 本文の解析。設定も操作も無い
- **状態**: `NoteUiState` には足さない。型と部品の役は `NoteSectionModel` の `form` と `formParts`。**AI**: 呼ばない
- **正本**: [note_typesetting](../dev/features/note_typesetting.md)

**流れ**: `cssclasses`、見出しの骨格、コードの枠の順に当てて型を決め、続けてブロックごとに部品の役を1つ決める。
どの型にも効くのは、浮く紙・行の幅の上限・題とタグの札・コードの枠と色分け・コールアウトの面・表。技術書には目的と注意点の箱・レベルの札・用語集、読書ノートには情報カード・紹介文の帯・要点カード・関連の札・章の番号が加わる。

- 型と役は本文と同じ解析で作り、別々に届けない。遅れて届くと、出した紙面が組み替わる
- 部品はブロックの並びと番号を変えない。節・到達率・読む位置・引用の照らし直しは、組版を知らずに動く
- 縦の流し・全画面・見開きは同じ書式と部品で組み、見開きの計測も同じ高さを数える。並べ読みだけは型の部品を持たない

### 6.22 配下だけの目次

今のノートと同じまとまりのノートだけを、フォルダと紙の形で見渡して移る。Vault 全体の木は出さない。

- **入口**: 見出しのフォルダのボタンと、本文の「目次へ戻る」のリンク。スマホと全画面ではシート、余白ペインを出せる窓では補助の面に出る
- **状態**: 出す場所は保存しない `folderContentsPlace`。全画面のシートだけは画面が持つ。**AI**: 呼ばない
- **正本**: [folder_contents](../dev/features/folder_contents.md)

**流れ**: ノートは読まず、走査の結果のパスだけから作る。今のノートの親フォルダからまとまりを決め、子フォルダを耳、ノートを紙にする。番号は耳ごとに共通の先頭を落とす。紙を押すと普通のリンクと同じ経路で開き、シートは閉じ、補助の面は残る。

- まとまりはリンクの行き先ではなくフォルダで決める。まとまりが無いノートではボタンを出さず、「目次へ戻る」は普通のリンクとして開く
- 補助の面は1つなので、目次と並べ読みは片方を開くともう片方を閉じる
- 読み込み中と、走査が読めなかったときは、出している一覧を保つ

---

## 7. SAF・Vaultアクセス層

- **走査。** `NoteRepository` は `queryChildren()` にカーソル処理を集め、`ArrayDeque` の幅優先でフォルダを辿る。再帰しないので深いフォルダでもスタックを使わない。取る列は document ID・表示名・MIME type・最終更新日。読む一覧は `_AI補記`・`_ReadingTraces`・`.obsidian` を除き、痕跡の孤児の判定だけは `.obsidian` まで歩く別の走査を使う
- **読み込み。** `BoundedInputStream` で上限付きに読み、末尾の欠けた多バイト文字を落としてから UTF-8 にする。復号は `NoteSnapshot.kt` に集め、先頭の BOM を1つ外す。表示は寛容に、蒸留は不正な UTF-8 を例外にして読む
- ファイル操作は `Dispatchers.IO` で行う。Vault の URI は `SharedPreferences` と SAF の永続URI権限で使い回す
- **メタデータ。** `parseMeta()` が frontmatter の `tags`・`aliases` と、本文の `[[wikilink]]` を抜く。frontmatter はインラインとブロックの2形式だけを読む簡易解析で、完全な YAML パーサではない
- **タイトルの正規化。** 空白・`|表示名`・`#見出し`・`^ブロックID`・フォルダ・`.md` を落とし、小文字にする。関連ノートは正規化したタイトルを Map のキーにするので、同名なら後から入った一方が残る。ノート内のリンクは別の索引で引く → §6.15

---

## 8. AI層

### 8.1 `AiClient` とモデルの状態

AI を使う側は `AiClient` に依存する。役目は使えるかの確認・生成・モデルのダウンロードの進捗の3つで、実装は本番の `AICoreClient` と、手で UI を確かめる用の `StubAiClient` の2つ。
`AICoreClient` は `ModelPreference.FULL` で `Generation` クライアントを遅延生成する。実際に動くモデルの世代は端末の AICore が決める。
ML Kit の状態はアプリ内の5状態 `Ready`・`NeedsDownload`・`Downloading`・`Unsupported`・`TemporarilyUnavailable` へ写す → [background_ai_ux](../dev/system/background_ai_ux.md) §6。`downloadModel()` を呼んでよいのは `NeedsDownload` だけである。
恒久的に非対応かどうかは `GenAiUtils.isAiCoreCompatible` で決める。`UNAVAILABLE` は対応端末でも返るため。

### 8.2 生成の制約

- **直列化。** `generate()` は共有の `Mutex` で1件ずつ実行する。どの機能が同時に来ても、生成は1本ずつ
- **タイムアウト。** 60秒で、錠を取った後から数える。先の生成が長いと、後の機能はその分だけ待つ
- **門番。** 自動で走る5本は、本文が出てから続けて3秒表示されるまで生成を呼ばない。反証の一文は関連ノートの完了から始まるので、ほぼ素通りになる。結晶はその代わりに、冊子と背面を除いて合計30秒読む線を待つ。押して使う機能は待たせない → [background_ai_ux](../dev/system/background_ai_ux.md) §7
- **回数制限。** 錠の外側に AICore 自身の短期の回数制限がある。断られたら、どの機能でも少し待てば使えることを言う → §11。全節の要約だけは断られても節を失敗にせず、待ってやり直す → §6.6
- **途切れ。** 応答が `MAX_TOKENS` で終わったら `AiTruncatedException` を投げ、途切れた文章を保存も表示もしない
- **出力の上限。** `maxOutputTokens` は1〜256しか受け付けないので設定せず、各プロンプトの側で256トークン程度に収まる要求にする

### 8.3 プロンプトの入力上限

| 機能 | 本文の上限 | 候補の上限と出力 |
|---|---:|---|
| 要約 | 1,200文字 | 2〜4文 |
| 関連ノート | 800文字 | 候補最大40件を3,500文字内へ。IDで5件 |
| AIピッカー | 本文なし | タイトル最大40件を2,000文字内へ。3件 |
| 蒸留 | 候補の文だけ | 候補最大24件を1,500文字内へ。IDで最大6件 |
| 部分要約 | 1,500文字 | 2〜4文 |
| 再会カードの前後の要約 | 読み進めたところの前後で1,200文字 | 前と後を1文ずつ |
| 再会カードの候補選別 | 原文の1文ずつ | 種別ごとに最大10件から IDで1件。該当なしは `NONE` |
| 分野判定 | 600文字 | 6分野から IDで1件。該当なしは `NONE` |
| 結晶 | 要約から作った240文字の断片 | 最大6件を2,700文字内へ。選んだIDと1文。該当なしは `NONE` |
| 反証の一文 | 今のノート800文字 | 候補最大12件を1,800文字内へ。IDで1件。該当なしは `NONE` |

上限は UTF-16 の文字数で数える。本文を持つ経路は、呼び出し側が `buildNoteExcerpt` で抜粋を作って渡し、`PromptBuilder` は切らない。
上限を超えたノートは、見出しの骨格と冒頭・末尾をラベル付きで組み、注意書きを添える。抜粋の作り方は [ai_input_excerpt](../dev/system/ai_input_excerpt.md) にある。
最後に `PromptBudget.assemble()` が完成プロンプト全体へ6,000文字の上限を1回だけ当て、10本すべての builder がここを通る。

---

## 9. Markdown解析・描画

- **ブロック。** 見出し・段落・リスト・コード・水平線・引用・パイプテーブル・1行だけの画像。引用とコールアウトは原文の行を残したまま、中の表や箇条も描くために解析する。AI へ渡す文と索引は原文の行だけを読む。コードは言語の札と色分けの切れ目を持つ。リストは入れ子の段数・番号の原文・タスクのチェックを持つ。段数の出し方は独自の寛容な規則 → [markdown_rendering](../dev/system/markdown_rendering.md)
- **インライン。** 太字・斜体・打ち消し線・インラインコード・`[[wikilink]]`・`[ラベル](URL)`。解釈するのは `domain/markdown/InlineSyntax.kt` だけで、蒸留も同じ関数を呼ぶ。記法を足すときは解釈器へ足す
- **リンク。** ノートと見出しへのリンクだけが押せる → §6.15。外部URLは押せない。ノートの埋め込み・脚注・HTML・数式は専用の対応が無い
- **防御。** 先頭の frontmatter は描かず、タグだけを本文の末尾に札で並べる。表の空セルを保ち、エスケープした縦棒でセルを割らない。強調は中身が空でなく両端が空白でないときだけ成り立つ。CRLF は LF にそろえる
- **描画。** 解析は `NoteSectionController` が Main の外で1回だけ行い、通常表示と全画面が共有する。結果が届くまで本文は描かない。描くと最大1MBの本文を Main の上で解析し直すことになる
- **選択。** 今のノートの本文だけ、選択メニューに「引用して書く」を足す。右のノートと余白の面の中には出ない → §6.18
- **位置。** 通常表示と全画面は別々の `LazyListState` を持つ。全画面は入るときにタブ側の位置から始め、離れるときにタブ側へ書き戻す。本文の位置を書く経路はすべて `BodyPosition` を通り、配置を待たない書き込みと要求の番号を持つ
- **見開き。** 描画と同じ書式 `MarkdownBodyStyle` と部品の寸法で、ブロックを `TextMeasurer` で測る。計測は Main で行い、1回の計測は途中で止められないので、8,000字を超えるブロックのあるノートは見開きにしない → §6.17
- **画像。** `![[...]]` は Vault 全体の画像索引で、完全パス、次にファイル名の順で解決する。1枚ごとに入力と復号の予算を当て、出せない理由は8通りに分けて表示側が文言を選ぶ → [note_image_rendering](../dev/features/note_image_rendering.md)

---

## 10. 並行処理・ライフサイクル・キャッシュ

### 10.1 ジョブと、古い結果の照合

ジョブの停止はノート切替なら `NoteSessionCoordinator.cancelNoteScopedJobs()`、Vault 切替なら `onVaultChanged()` が一括で行う。
キャンセルだけに頼らず照合も置くのは、モデルのダウンロードのコールバックのようにキャンセルをすり抜ける完了通知があるため。

| 持ち主 | 追跡するジョブ | 古い結果の捨て方 |
|---|---|---|
| `NoteViewModel` | `noteLoadJob`・`relatedNotesJob`・`crystalListScanJob` | 前の2つは Coordinator の `cancelHostJobs` から止まる。結晶の一覧の走査は Vault 切替で止め、走査の結果は `NoteScanCache` が公開の直前に `vaultGeneration` で照合する |
| `SummaryController` | `summaryJob`・`downloadJob` | requestId |
| `SectionChatController` | 生成係の `worker` | 要求の番号。結果は番号が一致する要約にだけ書く。全節の外で別の節を頼むと前の生成を取り消す |
| `RebuttalController` | `job` | requestId。ノート切替で止める |
| `BacklinksController` | `job` | 取り消しと、書く前の生存確認。入るリンクと出るリンクは1つの読み取りで引く |
| `SideReadingController` | `job` | 取り消しと、失敗を書く前の生存確認。番号は持たない。右の読み出しは同期の I/O で、取り消した後の失敗が取り消しより先に届くことがあるため |
| `DistillController` | `job`・`recoveryJob` | requestId |
| `MarginMemoController` | `loadJob`・`quoteJob`・`writeJobs` | 自前の世代番号。保存と削除は錠で直列化する。保存の結果は書きかけへ、送信そのものとの照合で届ける。引用の結果は、書きかけが待っている要求の番号と合うときだけ当てる |
| `ReunionCardController` | `revealJob` | requestId。照合の前に同じ痕跡への訪問の保存を待つ |
| `NoteFieldController` | `job` | requestId。ノート切替でも Vault 切替でも `cancelAndClear()` が進める |
| `CrystalController` | `generateJob`・`loadJob`・保存ごとの Job | 生成は requestId で、保存へ渡す直前に照合する。保存はノート切替で止めず、一覧へ足すかを `vaultGeneration` で照合する。一覧の読み込みも `vaultGeneration` |
| `NoteSectionController` | `parseJob` | キャンセルだけ。requestId は持たない |
| `ReadingTraceController` | 訪問の保存を保存先ごとに控える。保存そのものは `persistScope` へ投げる | 開いた時点の Vault キーを書く直前に照合する。記録を頼んだ訪問は読書ごとに控え、前回の読書を選ぶときに足す |
| `SearchController` | `notesJob`・`titleJob`・`searchJob`・`foldersJob` | タイトルの照合と AI の検索はそれぞれ要求の番号。一覧は頼んだ順番で受け取る。一覧とフォルダは `vaultGeneration` |
| `NoteScanCache` | 走査の `Deferred` 1本 | 途中の要求は同じ走査を待つ。公開の直前に `vaultGeneration` を照合し、走査の間に本文を書き換えていたら公開しない |
| `ReadingTraceCleanupController`・`ReadingTraceBackupController` | 整理の `assessJob`・`deleteJobs`、退避の `job` | `vaultGeneration`。整理の削除は洗い出した時点の Vault 識別子も照合する |
| `BookletController` | `drawJob`・ページごとの `coverJobs` | `vaultGeneration`。引き直しとすれ違った扉は新しい束へ書かない |
| `KnowledgeIndexController` | 突き合わせの `worker` 1本と走査の頼み | `vaultGeneration` と書き換えの番号。DB への書き込みも Vault のキーを同じトランザクションで照合する |
| `NoteSessionCoordinator` | `bookletReadJob` | 冊子へ戻ったときに取り消す |
| `BodyPosition`。`MainActivity` が持つ | 縦の流しで節へ飛ぶ送りの Job 1本 | 新しい要求と見開きへの切り替えで取り消す。見開きは要求の番号と出どころで外からの送りを見分ける |

`vaultGeneration` は `NoteSessionCoordinator` が持つ単調増加の `Long` で、`vaultUri` の比較では代用しない。
照合は `update` の直前の1箇所に集める。二層の判断は [architecture](../dev/system/architecture.md) の判断4 にある。
主要な経路は `CancellationException` を投げ直し、一般のエラーに変えない。結果型でエラーを返す `SearchPickerUseCase` も同じで、蒸留の元本文の書き出しはキャンセルされてもエラーにせず、復旧レコードも消さない。

### 10.2 キャッシュ

| キャッシュ | キー | TTL | 捨てる契機 |
|---|---|---:|---|
| Vault 全体のノート。`NoteScanCache` | 現在の Vault で1件 | 走査を終えてから60秒 | Vault 切替と本文の書き換え。走査の間に Vault が切り替わったら結果を公開しない |
| リンクの索引。`NoteScanCache` | 現在の Vault で1件 | 走査と同じ時点で替わる | Vault 切替だけ。本文の書き換えでは残す |
| さがすが受け取った一覧。`SearchController` | 現在の Vault で1件 | なし。タブを開くたび受け取り直す | Vault 切替 |
| 読書痕跡のフォルダ索引 | Vault URI | なし | Vault URI の変化、I/O例外。キーが無いときは作り直す |
| 画像索引 | Vault 世代 | あり | Vault 切替。TTL を過ぎて解決に失敗したとき作り直す |
| 分野の索引A と索引B | `DocumentRef` と入力指紋 | なし。A の確定は永続、B はメモリだけ | A は Vault 切替で捨てて暫定を走査で作り直し、B は読み込みのたびに A から作り直す |
| 要約の保存と、再会カードの前後の要約の保存 | 完成したプロンプトの SHA-256 | なし。端末に残る | 同じ仕組みを別の置き場で持つ。1000件を超えたとき、最後に使った時刻が古い順。ノート切替でも Vault 切替でも捨てない |
| 結晶の一覧 | 現在の Vault で1件 | なし。メモリだけ | Vault 切替。他の端末が作った結晶は次の読み込みで届く |
| 結晶の材料の控え | Vault の名前空間 | なし。端末に残る | 控えは12件、渡した材料の記録は60件で古い順に押し出す。壊れていたら空から始める |
| 知識索引。Room の DB | 今の Vault で1つ | なし。端末に残る | Vault 切替で消して作り直す。走査の公開ごとに変わったノートだけ読み直す |

キャッシュがあるので、ランダム表示や検索のたびに SAF を全部走査しない。代わりに、外部の Obsidian 同期や編集の結果は、最大で60秒と走査の時間を足した分だけ遅れて届く。
空のリストは全体キャッシュで使い回さないので、Markdown が無い Vault では操作のたびに走査し直す。

---

## 11. エラー処理とフォールバック

- ノート読込の失敗、AI 生成の失敗、モデルのダウンロードの失敗は sealed state で UI へ伝える。画面の文は `failureText` が場面ごとの日本語に変える1か所で、例外の文は画面に出さない → [ui_copy](../dev/system/ui_copy.md)
- AI の空応答は、要約文・部分要約・分野判定の応答読み取りで受け止める。プロンプトに書いた契約は検査に移す。分野判定は行の全体がIDのときだけ受け付け、蒸留は許可集合の外のIDを捨てる
- フォルダ一覧の取得に失敗したらチップの下に注記を出し、「すべて」は使える。さがすの一覧が読めないときは、前に読めた一覧で照らし続ける。閲覧履歴の JSON が読めなければ空の履歴として扱う
- `openInputStream()` が `null` なら空文字として読む。読込の失敗と空のノートは同じに見える

---

## 12. データ保護・プライバシー

- ノートの本文はアプリの中で読み、AI 生成は端末内の Gemini Nano で行う。クラウドAI API・独自サーバー・解析SDKへ送るコードは無い
- 成果物にネットワーク権限が無い。ML Kit GenAI が推移的に引く `transport-backend-cct` が持ち込む `INTERNET`・`ACCESS_NETWORK_STATE` を、マージ後マニフェストから除いている。モデルのダウンロードと生成は AICore アプリが別プロセスで行うので、こちら側に権限は要らない。初回のモデル取得には ML Kit 側のダウンロードが要る
- Vault へ書くのは3つだけ。蒸留による既存ノートへの `**` の挿入、`_ReadingTraces/` への痕跡JSONの保存、`_ReadingTraces/crystals/` への結晶JSONの追加。結晶のファイルには読んだノートの名前と要約が入り、Vault の同期先へそのまま出る
- 読書痕跡はユーザーの `.md` に触れないベストエフォートの設計で、checksum で破損を検知するが、復旧ファイルと原子的な更新は持たない。痕跡のファイルには余白メモ・本文の引用・並べた相手の相対パスが入り、Vault の同期先へそのまま出る
- 痕跡の書き出しファイルは平文で、Vault 内へ保存すると Obsidian の同期でクラウドへ渡る。既定の置き場は Vault の外にしてある
- `android:allowBackup="true"` のまま、`random_note_prefs` はバックアップと端末移行の両方から除いている。中身は Vault の SAF URI・テーマ・アクセントの色・紙の年代の設定・当日の閲覧履歴・分野の確定。API 31以上は `dataExtractionRules`、API 30以下は `fullBackupContent` で覆う。要約と再会カードの前後の要約の保存、結晶の材料の控え、知識索引の DB、蒸留の復旧レコードは `noBackupFilesDir` に置く。知識索引にはリンクを含む1文が入る
- 端末に残す置き場を足したら除外に載っていることを、`BackupExclusionTest` が走査で数える
- 本番にログ出力は無く、ノート本文やプロンプトを logcat へ出さない。例外は debug ソースセットの計測器と instrumentation で、固定コーパスの応答を logcat へ出す。デバッグ可能な APK だけ、実機ケース用に走査と要約生成の印を出すが、Vault もノートも載せない

---

## 13. テスト状況

### 13.1 JVMテスト

| 置き場 | ファイル | 件数 | 何を見ているか |
|---|---:|---:|---|
| `test/.../` の直下 | 59 | 1,148 | Controller・保存と読込・パーサ |
| `test/.../domain/` | 69 | 958 | 純関数。採点・抜粋・スコアリング・解析・照合・ノートの型と部品 |
| `test/.../ui/` | 69 | 598 | 表示ロジックを数値として固定する。色・幾何・派生状態・余白の面と机の画面の判定・見開きの組版とめくり・宝石の形と動きの時間割・画面の文 |
| `test/.../architecture/` | 36 | 148 | コードではなく規約と文書を守る検査。コミット前のゲート・Skill・レビューの依頼の仕組みもここが見る |
| `test/.../ai/` | 9 | 38 | プロンプトの組み立てと生成失敗の判定。端末AIは呼ばない |
| `test/.../testing/` | 5 | 39 | 要約の採点器そのものの検査 |
| `test/.../fakes/` | 5 | — | 共有のフェイク |

観点と全クラスの一覧は [jvm_test_report](02_jvm_test_report.md) が持つ。

### 13.2 実行と CI

手元では `.claude/gate/gate.sh` が、Android Studio 同梱の JBR を指定して `testDebugUnitTest scriptTest lintDebug --offline` を流す。通ると記録が残り、コミットの前に pre-commit がコミットされるコードと照らす。
Lint の hint の件数を数えるときは、`--rerun-tasks` を付けて解析が走ったことを確かめる。走査テストは文書・`androidTest`・`res/xml`・`src/main/java` を入力に載せてあるので、コメントだけを直してもテストが飛ばない。
CI は PR と `main` への push で、JVM テスト・Lint・マージ後マニフェストの権限検査・`assembleDebugAndroidTest` を走らせる。
instrumentation は CI で実行せず、実機で走らせる → [instrumentation_testing](../dev/system/instrumentation_testing.md) の判断4。

### 13.3 instrumentation

| 領域 | 件数 | 主なクラス | なぜ実機か |
|---|---:|---|---|
| UI・Compose の描画と操作 | 411 | `NoteReadingFlowTest`・`MarginMemoSheetUiTest`・`BookletScreenTest`・`FormPartsUiTest`・`BacklinksUiTest`・`QuoteChipUiTest`・`CrystalFormationUiTest`・`SearchTabTest` ほか | レイアウトの実測・可視判定・押下の配送・画素・アニメーションの倍率 |
| SAF と画像 | 22 | `VaultScanInstrumentationTest`・`NoteImageGatewayInstrumentationTest` | 実物の `ContentResolver`・`DocumentsContract`・`BitmapFactory` |
| 端末内の DB | 10 | `KnowledgeIndexDaoTest` | 実物の Room と SQLite のトランザクション。照会の途中に別の接続から書き込む |
| 端末AI | 13 | `OnDeviceGenerationTest`・`PromptTokenBudgetTest`・`SummaryCoverageBaselineTest` | Gemini Nano の実生成とトークン計測 |
| ライフサイクルとナビゲーション | 19 | `ActivityRecreationTest`・`AppScaffoldStateRestorationTest`・`TabNavigationTest`・`BookletNavigationTest`・`ReaderWindowShellTest` | Activity の作り直し・`NavHost` のバックスタック・外殻が測る窓の値 |

土台は debug ソースセットの `FakeVaultDocumentsProvider` で、`NoteRepository` と `SafVaultBrowser` を本番のまま動かす。
`connectedDebugAndroidTest` は対象アプリを消すので実機では使わず、APK を入れて `am instrument` で直接走らせる → [device_validation](../review/device_validation/README.md)。

---

## 14. この文書の更新

- **通しで見直し、測定日を1つにそろえる。** 章を部分的に直さない。目次も同じときに直す。数字は §0 だけに置く
- **経緯と理由を書かない。** 理由は正本へリンクし、経緯は [change_history](../dev/change_history.md) と [開発日誌](journal/) が持つ。§6 は機能ごとの形を崩さない
- **検査に載せない。** オーナーが読むための俯瞰で、継続して同期する台帳ではない → [README](README.md)
