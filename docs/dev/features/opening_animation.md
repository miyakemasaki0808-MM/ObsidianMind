# 起動OPアニメーション

**状態:** 実装済み・稼働中。**新規Activity起動時だけ再生する**（回転・Fold開閉・プロセス復元では再生しない）。地はノートの画面と同じで、梟は端末が出す起動の1枚から同じ位置に居続ける
**最終検証:** 2026-12-16 / `70a98730`（エミュレータで明暗とも。実機は未確認）
**関連コード:** `ui/screen/OpeningScreen.kt` / `ui/vigilith/`（`vigilithOpeningMotion`）/ `MainActivity.kt` / `res/values/themes.xml` / `domain/LauncherEntry.kt`
**関連テスト:** `VigilithOpeningMotionTest` / `OpeningLayoutTest` / `SplashGroundTest` / `SystemBarsTest` / `LauncherEntryTest` / `ActivityRecreationTest`（instrumentation）
**正本:** この文書。梟の形と色は [character_vigilith](character_vigilith.md) が持つ

**対象領域:** アプリ起動時のブランド演出（端末が出す起動の1枚＋Compose OP）

---

## 1. 概要

コールド起動で `setContent` からいきなり本体（ノートタブ）が出る代わりに、梟と名前を見せる「間」を一枚挟む。

狙いは2つ — **起動から本体まで、色も梟も跳ねない連続感**と、**Vigilith を最初に見せる**こと。
**起動の画面は専用の色を持たない。** ノートの画面と同じ地の上で始まり、同じ地のまま本体へ移る。

## 2. ゴールと非ゴール

### ゴール
- 起動から本体まで**色と梟の跳ねが無い**（継ぎ目を消す）。明暗は端末ではなくアプリの設定に従う
- Vigilith を最初に見せる

### 非ゴール
- **凝ったOSアニメには踏み込まない**（「軽量C」方針）
- **繰り返し起動で邪魔にならない**（タップで即スキップ）
- **回転やFold開閉で再生しない**

## 3. 詳細機能一覧

| 詳細機能 | ユーザーから見える挙動 | 起動条件 |
|---|---|---|
| 起動の1枚（システムスプラッシュ） | ノートの画面の地の真ん中の1色に、梟がいる | コールド起動 |
| Compose OP | 地が3色へ広がる → 名称 → 梟と名称が消える、の2秒。梟は動かない | `savedInstanceState == null` のときだけ |
| スキップ | 画面全体タップで即終了 | OP再生中 |

## 4. 現在のユーザーフロー

1. コールド起動 → **起動の1枚**（地は `splash_ground_light` / `splash_ground_dark`、絵は `ic_vigilith`）
   - `installSplashScreen()` は `super.onCreate()` **前**に呼ぶ
2. `setContent` 直後、本体の代わりに `OpeningScreen` を表示する（**本体はコンポーズしない**）。梟は起動の1枚と同じ位置・同じ大きさで居続ける
3. 2秒のタイムライン（→ §5）が進む
4. 梟と名称が消え、**同じ地のまま**本体（ノートタブ）と入れ替わる

**途中で画面をタップすると即終了する。** `finishOnce()` が完了コールバックの1回実行を保証する
（自然終了とスキップの競合対策）。

## 5. 機能仕様

- **再生判定:** `savedInstanceState == null` のときだけ。
  **新規起動＝null、回転／Fold開閉／バックグラウンド復帰／プロセス復元＝非null。**
  `rememberSaveable` ではなく `remember` で保持し、config変更で再評価される点を利用する
- **総時間:** **2,000ms**（`OpeningDurationMillis`）
- **進行の駆動:** 単一 `Animatable` を `tween` で 0→1 に進め、**全要素をそこから導出**する。
  固定 `delay` を使わないので、端末の **Animator duration scale（0倍を含む）に Compose 標準挙動で追従**する
  （倍率0ならほぼ即時に本体へ）
- **区間境界**（`vigilithOpeningMotion` の進行度 0〜1 に対する割合）:

  | 要素 | 区間 |
  |---|---|
  | 地が1色から3色へ広がる | 0.00 → 0.20 |
  | 名称の登場 | 0.14 → 0.38 |
  | 梟と名称の退場 | 0.78 → 0.96 |

  **梟は最初から不透明で、大きさも位置も動かさない**（→ 判断9）。名称は 8dp 下から浮かび上がる。

- **色:**

  | | ライト | ダーク |
  |---|---|---|
  | 起動の1枚の地 | `#DAEFF7` | `#071426` |
  | その後の地 | ノートの画面の地（`ReadingGround`） | 同じ |
  | 名称 | `OnSurface` | `OnSurface` |

  起動の1枚には1色しか塗れないので、**ノートの画面の3色の真ん中の色を使う** — 梟のいる中央は色が動かず、変わるのは隅だけになる。

- **置き方:** 梟の絵（`ic_vigilith`）は**窓全体の中央**に 288dp 四方で置く。起動の1枚が窓全体の中央に描くため、システムバーを避けて置くと切り替わりで跳ねる。
  梟そのものの高さは約160dp。名称は梟の下端の 16dp 下に重ね、梟の位置を押し上げない。
  **名称が入らない低い窓（分割画面など）と狭い窓でだけ梟を縮める**（`openingOwlBoxSize`）。そのときだけ切り替わりで大きさが変わる。

- **エラー／キャンセル時:**

  > **該当なし:** OPはI/OもAI生成も行わない。失敗しうる処理を持たない。

## 6. 状態とデータ

**永続化しない。** OP完了の判定は Activity のライフサイクル（`savedInstanceState`）だけで行う。
起動の1枚の明暗は端末が覚える（→ 判断8）が、アプリの側には何も書かない。

> **該当なし:** `NoteUiState` にも contribute しない。OPは本体をコンポーズする前に完結する。

**`NoteViewModel.init` の `restoreVault()` は composition 非依存で走る**ので、
OP中に本体をコンポーズしなくても取りこぼしは起きない。

## 7. システム設計

```
MainActivity
 ├─ installSplashScreen()         ← super.onCreate() より前
 ├─ paintWindowGround(darkTheme)  ← ダークなら窓の地を塗り替える
 └─ setContent
      ├─ rememberSplashTheme(darkTheme)  ← 次の起動の1枚の明暗を端末へ渡す（Android 12 以降）
      └─ savedInstanceState == null なら OpeningScreen（本体は return@setContent で抑止）
           └─ Animatable 0→1
                └─ vigilithOpeningMotion(progress)   ← 純関数・JVMテスト
                     └─ 1色の地 / 梟 / 名称 の α
```

## 8. 設計判断と代替案

### 判断1: 2層構成にして、継ぎ目を消すことを優先する

| 層 | 役割 |
|---|---|
| ① 起動の1枚 | コールド起動の一瞬を、ノートの画面の地の色と梟で即座に埋める |
| ② Compose OP | 地を広げ、名称を見せて、本体へ渡す |

**①と②で、地の中央の色・梟の位置・梟の大きさをそろえ、①→②で何も跳ねないようにする。**
起動の1枚のシステムバーの色も、その地にそろえる。

### 判断2: OPを着地先と同じ地の上で行い、クロスフェードを不要にする

起動着地は `startDestination="note"` ＝ ノートタブで、その地は `ReadingGround`。
**OPは最初から同じ地の上にいるので、梟と名称が消えれば、真のクロスフェードなしのハードカットでも継ぎ目が見えない。**

### 判断3: OP中は本体をコンポーズしない

完了時に入れ替える（`return@setContent`）。
**OP背面の誤タップ・TalkBack読み上げ・Snackbar表示を構造的に遮断する。**

### 判断4: 固定 `delay` を使わない

単一 `Animatable` から全要素を導出することで、**端末の Animator duration scale に追従**する。
アニメーションを切っている端末では、待たされずに本体へ着く。

### 判断5: 梟の絵は1枚だけで、目を別に描かない

起動の1枚・OP・アプリアイコンが同じ `ic_vigilith` を引く（→ [character_vigilith](character_vigilith.md) 判断1）。
目だけの別描画は絵との**二重表現**になり、退場時に目だけ残って見える。回転・バウンド・常時点滅も使わない。

### 判断6: 背後の光を外し、地の色は起動専用に持たない

地も名称も、ノートの画面と同じ役の色を引く。**ほかの画面の地を替えたときに、起動だけが取り残されない。**
外殻を淡い地へ替えたとき、起動の画面だけに灰青の地と背後の光が残り、ライトでは暗い画面から淡い画面へ急に変わっていた。
起動専用の色を持っていたことから生まれた浮きである。

起動の1枚の地だけは XML に置くしかないので、値がノートの画面の地の真ん中とずれないことを `SplashGroundTest` が見る。

### 判断7: ランチャーの重複起動は畳む。`launchMode` は変えない

**再生条件（§5）は書いたとおりに効いていた。足りなかったのは前提のほうである。**
`savedInstanceState == null` は「新規Activityか」を正しく見ている。想定していなかったのは、
**ランチャーのアイコンが新しい `MainActivity` を積むことがある**という経路だった。

`MainActivity` は `launchMode` を持たない（＝`standard`）。**タスクの基点Intentが
`MAIN`＋`LAUNCHER` 以外で作られていると**、ランチャーのアイコンが投げるIntentは既存タスクと
一致しないと判定され、新しい Activity が上へ積まれる。積まれるたびに `onCreate(null)` が走る。

| タスクを作った起動のしかた | ランチャー再タップ |
|---|---|
| `MAIN`＋`LAUNCHER` 付き（通常のランチャー／Android Studio の Run） | 既存タスクへ復帰し、**OPは出ない** |
| 素のコンポーネント指定（`am start -n …`） | **タップのたびに1枚増える。**毎回OPが走る |

**重いのは二次症状のほうである。** 積み重なった状態では**戻るボタンでアプリを抜けられない** —
同じ画面が1枚ずつ剥がれるだけになる。OPの再生は目印であって、実害はこちらにある。

**`onCreate` の先頭で畳む。** 「タスクの最初の1枚ではない、かつ受け取ったIntentがランチャーのもの」なら
`finish()` して既存タスクへ委ねる →
[`isDuplicateLauncherLaunch`](../../../app/src/main/java/com/example/newproject/domain/LauncherEntry.kt)。
`installSplashScreen()` **より前**に判定する — すぐ閉じるActivityにスプラッシュを掛けると、
畳むまでの一瞬だけ起動画面が見える。

**`launchMode` は変えない。** `singleTask` はタスク親和性ごと挙動が変わり、この1点に対して代償が大きい。
そのうえ `launchMode` を付けるとランチャー再タップは `onNewIntent` へ回るので、
**ガードは呼ばれないまま残って死ぬ**（アプリもテストも緑のまま）。`LauncherEntryTest` が
マニフェストを見てこの前提を固定する。

**ランチャー以外の入口は畳まない。** 通知・ディープリンクまで畳むと、
「アプリが既に開いているときだけリンクが効かない」という別の欠陥になる。
現在 intent-filter はランチャー用の1本だけなので**出荷面では潜在**だが、入口を足した時点で表に出る。

**ガードは instrumentation の起動経路にも当たる。** `ActivityScenario` は
`Intent.makeMainActivity()` を使うので **`MAIN`＋`LAUNCHER` 付き**で `MainActivity` を起動する。
素のコンポーネント指定で作ったタスクが残っていると、その上へ積まれた1枚として畳まれ得る
（Activityの起動待ちでタイムアウトする）。**実機検証は `am instrument` の前に `am force-stop` する**
→ [共通手順](../../review/device_validation/README.md)。**ガードの副作用ではなく、
2つの起動経路が同じタスクを共有していることが原因**なので、ガード側では直さない。

**この経路は実機検証が先に踏んでいた**（2026-08-26）。回避して先へ進んだため起票されず、
表に出たのは9日後だった → [lessons L65](../lessons.md#l65-検証側の回避は不具合の起票を止める)。

### 判断8: 起動の1枚の明暗は、端末ではなくアプリの設定に合わせる

端末が起動の1枚を出すのは、アプリが自分の設定を読む前である。ここで端末の明暗に従うと、アプリだけをダークにした人には、起動のたびに淡い画面が光る。

**アプリが次の起動の分を前もって端末へ渡しておく。** Android 12 以降の `setSplashScreenTheme` は、渡したテーマを端末が覚え、次の起動から使う。
渡すのは、アプリを開いたときと、オプションで明暗を替えたとき。既定はライトで、アプリの既定と同じである。
起動の1枚が消えてから Compose が描くまでの一瞬に見える窓の地も、ダークなら開くときに塗り替える（`paintWindowGround`）。

- **`values-night` は使わない。** 端末の設定で決まるので、アプリの設定と食い違う（→ [dark_mode](dark_mode.md) 判断1）。
- **テーマの名前（`Theme.Vigilith.Starting` と `.Night`）は、いちど出したら変えない。** 端末は名前で覚えるので、名前を変えると更新の後に見つからなくなる。

### 判断9: 梟は最初からいて、消えて出直さない

**起動の1枚と Compose の画面で、梟を同じ位置・同じ大きさに置く。** 切り替わりが見えず、起動の最初から梟がいる。
梟が浮かび上がる形も候補にあったが、起動のたびに何も無い画面が1秒近く見えるため、オーナーがこちらを選んだ（2026-12-16）。

- 起動の1枚は、地の円を持たない絵を 288dp 四方に描き、直径 192dp の円の内側だけを見せる。アイコンの前景をそのまま渡すと梟の輪郭はこの円に収まり、高さは約160dp になる。
  Compose の側も同じ絵を窓全体の中央に 288dp で置く。
- **位置と大きさは実測で合わせる。** エミュレータ（Pixel 10 Pro Fold の内側の画面）では、明暗とも、起動の1枚と Compose の画面の梟の差は2画素以内だった。
  ずれが見える機種があれば、起動の1枚の梟を外し、Compose の側で浮かび上がらせる形へ戻す。

### 実装上の注意

- **外部ラムダは `rememberUpdatedState` 経由で呼ぶ。** `onFinished` は `LaunchedEffect`（長寿命ブロック）から
  呼ぶため、stale closure の型に当たる（→ [lessons/L34](../lessons/L34.md)）
- **タイムライン計算は純関数 `vigilithOpeningMotion` に集約する。** Compose や Android 型を含めないので
  JVMテストで演出順と終端を検証できる
- **マージノードに `contentDescription` を重ねない。** 外側 Box の `contentDescription` と可視 `Text` が
  重複源になり、TalkBack が二重に読む。外側は `semantics(mergeDescendants = true) {}` に留める


## 9. 品質要件

- **アクセシビリティ:** 名称は可視 `Text` が1回だけ供給する（二重読み上げを避ける）
- **性能:** Animator duration scale に追従するので、アニメーションを切った端末では待たされない
- **プライバシー:**

  > **該当なし:** ユーザーデータに触れない。

## 10. 検証と受け入れ条件

- **JVMテスト:** `VigilithOpeningMotionTest`（梟が最初から居ること・演出順・終端の値）／
  `OpeningLayoutTest`（ふつうの窓では起動の1枚と同じ大きさ、低い窓では名称が入る）／
  `SplashGroundTest`（起動の1枚の地がノートの画面の地の真ん中と同じ）／
  `SystemBarsTest`（起動中の下のバーの記号）／
  `LauncherEntryTest`（重複起動の判定の真理値表と、`launchMode` を持たない前提）
- **instrumentation:** `ActivityRecreationTest`（同一プロセス内の再生成でOPを再生し直さない）。
  **演出そのものは自動化していない** — 実端末の目視が主である。
- **実機:** [app_launch](../../review/device_validation/app_launch.md) の `LAUNCH-01`〜`LAUNCH-09`。
  回転・Fold開閉（`LAUNCH-05`）は [app_launch_recreation](../../review/device_validation/app_launch_recreation.md) で、
  操作はユーザーの手で行い、アプリと同じプロセスの一時テストが画面の文字を100msおきに採取して観測する
  （2秒のOPは画面の取得では間に合わず、出ていても見逃す）。
  **タスクの基点Intentが食い違う経路は `ActivityRecreationTest` の射程外**なので、ここでしか見られない。

- **保証していないこと:**
  - **見た目の印象は自動検証していない。** 純関数が返す数値の順序と、色の値の一致だけを固定している
  - **起動の1枚の梟の位置は端末が決める。** そろっていることは機種ごとの目視でしか確かめられない
  - **2秒という長さの妥当性は測っていない**（繰り返し起動では長く感じ得る）

## 11. 既知の制約・未解決事項

| | |
|---|---|
| OP時間（2秒）が繰り返し起動では長く感じ得る | 短縮は**プロダクト判断**。`OpeningDurationMillis` の1行で調整できる |
| Android 8〜11 には `setSplashScreenTheme` が無い | ダークでも起動の1枚だけは淡い。ダークで使っている人は、この仕組みが入った更新の後の最初の1回も淡い |
| ダークでは梟の体の下が地へ沈む | 形が読めないと見えたら、ダーク用に明るい体の組を足す（→ [character_vigilith](character_vigilith.md) §4） |

## 12. 開発経緯

[開発日誌 2026-07](../../owner/journal/2026-07.md)
