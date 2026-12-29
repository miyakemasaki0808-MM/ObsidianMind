# 実機検証（簡易版）

**この文書が答える問い:** 実機で見る面を落とさずに、**1回の検証で通すケースを減らす**にはどれを選ぶか。

**共通の準備と後処理は [実機検証手順](README.md) が持つ。** ここが決めるのは**選抜と観測手段だけ**である。
機能ごとの再現手順と期待は各ケース表（正本）から動かさない。

---

## 使う場面

**使ってよい:**

- 既存機能へ変更を入れた後の**回帰確認**（新しい保証を足していない）
- 直前の指摘対応が効いていることの確認
- 実機でしか踏めない経路を含むが、**見た目と手触りには触っていない**変更

**使ってはいけない:**

- **UI（`ui/theme/`・紙面・演出・レイアウト）を触った**とき → 通し版。佇まいと手触りのケースは簡易版の射程外
- 機能の正本へ**新しい保証を足した**とき → その保証を見るケースは必ず通す
- **スキーマ版を上げた**とき → `reading_trace_backup.md` を全件
- 仕様の分岐を決めるケース（`BOOK-45`・`BOOK-57` のようなオーナー判断）を含むとき

> **簡易版は「異常が見つからなかった」までしか言えない。** 機能の完了報告には使えない。
> **1件でも不合格が出たら、その機能は通し版へ回す**（周辺が同じ形で壊れている前提で数え直す）。
> PR本文へ「確認完了」と書けるのは通し版を通したときだけである。

## 選抜規則

**スモークセットは思いつきで決めない。** 次の4つに当たるケースだけを入れる。

| 規則 | なぜ |
|---|---|
| **入口** — そこが壊れたら他の全ケースが無意味になる1件 | 落ちたと分かった時点で残りを打ち切れる |
| **契約2箇所をまたぐ** — ノート切替・Vault切替の前後 | このコードベースの事故はここに集まる（→ [architecture](../../dev/system/architecture.md) 判断2・判断4） |
| **不可逆な書き込み** — 元データを変える経路を持つ機能の1件 | 誤ると取り返せない。蒸留の太字化と退避の読み戻しだけが該当する |
| **実機でしか見えなかった欠陥の再発面** — 実機レビューで指摘が出たケース。直近は [レビュー一覧](../README.md#レビュー一覧新しい順)、それより前は [変更履歴](../../dev/change_history.md) の実機検証の行で引く | 一度実機で出た型は、JVM側に観測点が無いまま残っていることが多い |

**変更面から引いた分を足す。** diff が触った Controller・画面に対応するケースを
[document_map](../../dev/document_map.md) §5 の逆引きで引き、スモークへ足す。**足すのは足りない側だけで、減らさない。**

## スモークセット

**初版。** 上の規則を各ケース表へ当てて選んだ。**ここのIDが実在することは `DeviceValidationDocsTest` が固定する。**

| 機能 | ケース表 | スモークID |
|---|---|---|
| 分野色（外観・初回確認は通し版） | [note_field_color.md](note_field_color.md) | `FIELDDEV-03` `FIELDDEV-04` `FIELDDEV-05` |
| アプリ起動（**入口**） | [app_launch.md](app_launch.md) | `LAUNCH-01` `LAUNCH-02` `LAUNCH-04` |
| アプリ起動の再生成（回転・Fold） | [app_launch_recreation.md](app_launch_recreation.md) | `LAUNCH-05a` `LAUNCH-05b` |
| 冊子モード | [booklet_mode.md](booklet_mode.md) | `BOOK-01` `BOOK-06` `BOOK-11` `BOOK-13` `BOOK-51` `BOOK-53` `BOOK-64` |
| 蒸留 | [reflect_distill.md](reflect_distill.md) | `DIST-01` `DIST-11` `DIST-12` `DIST-13` `DIST-15` |
| 読書痕跡の退避 | [reading_trace_backup.md](reading_trace_backup.md) | `BACKUP-01` `BACKUP-02` `BACKUP-06` `BACKUP-09` `BACKUP-16` |
| 読書痕跡の整理 | [reading_trace_cleanup.md](reading_trace_cleanup.md) | `CLEAN-01` `CLEAN-03` `CLEAN-04` |
| 要約の入口と机の操作帯（UI変更・初回は通し版） | [summary_entry_desk.md](summary_entry_desk.md) | `RM00-06` `RM00-07` `RM00-08` `RM00-10` `RM01-01` `RM01-07` `RM03-02` |
| 余白メモ | [margin_memo.md](margin_memo.md) | `MEMO-02` `MEMO-03` `MEMO-04` `MEMO-08` `MEMO-10` |
| 面を越える引用（UI変更・初回は通し版） | [margin_quote.md](margin_quote.md) | `QUOTE-02` `QUOTE-10` `QUOTE-18` `QUOTE-30` `QUOTE-41` |
| ノート内画像 | [note_image_rendering.md](note_image_rendering.md) | `IMAGE-01` `IMAGE-04` `IMAGE-09` `IMAGE-11` |
| 再会カード | [reunion_card.md](reunion_card.md) | `J6-01` `REUNION-01` `J7-01` `REUNION-11` |
| AI状態UX | [background_ai_ux.md](background_ai_ux.md) | `AIUX-01` `AIUX-07` `AIUX-08` |
| 要約の保存（初回は通し版） | [note_summary.md](note_summary.md) | `SUMCACHE-01` `SUMCACHE-05` `SUMCACHE-06` |
| AI入力予算 | [ai_input_budget.md](ai_input_budget.md) | `BUDGET-01` `BUDGET-03` |
| ネットワーク権限 | [network_permission.md](network_permission.md) | `PERM-01` |
| 要約カバレッジの基準線 | [summary_coverage.md](summary_coverage.md) | `COVER-01` `COVER-02` |
| 結晶（初回は通し版） | [reflect_crystal.md](reflect_crystal.md) | `CRYSTAL-01` `CRYSTAL-04` `CRYSTAL-05` |
| 机の記憶（初回は通し版） | [desk_memory.md](desk_memory.md) | `DESKMEM-01` `DESKMEM-02` `DESKMEM-07` `DESKMEM-09` |
| 全節の要約（初回は通し版） | [section_batch.md](section_batch.md) | `SBATCH-01` `SBATCH-02` `SBATCH-03` `SBATCH-09` |
| Explore（初回は通し版） | [explore.md](explore.md) | `EXPLORE-01` `EXPLORE-03` `EXPLORE-06` `EXPLORE-09` `EXPLORE-11` |
| 関連ノートの根拠（初回は通し版） | [related_notes.md](related_notes.md) | `RELATED-01` `RELATED-03` |
| 知識索引とバックリンク（初回は通し版） | [knowledge_index.md](knowledge_index.md) | `BACKLINK-01` `BACKLINK-02` `BACKLINK-06` `INDEX-03` |
| 引用とコールアウト（見た目の変更・初回は通し版） | [callout_quote.md](callout_quote.md) | `CALLOUT-01` `CALLOUT-04` `CALLOUT-05` |
| 組版の型の部品（見た目の変更・初回は通し版） | [note_typesetting.md](note_typesetting.md) | `N27T-01` `N27T-06` `N27R-01` `N27R-06` `N27T-08` |
| 結晶の展示室（見た目の変更・初回は通し版） | [crystal_gallery.md](crystal_gallery.md) | `GAL-01` `GAL-03` `GAL-06` `GAL-07` `GAL-08` |
| 配下だけの目次（初回は通し版） | [folder_contents.md](folder_contents.md) | `FOLDER-01` `FOLDER-02` `FOLDER-04` `FOLDER-05` `FOLDER-07` |
| 読んでいた所へ戻る（初回は通し版） | [note_return.md](note_return.md) | `BACK-01` `BACK-02` `BACK-08` `BACK-10` `BACK-14` |
| 外殻（見た目の変更・初回は通し版） | [app_chrome.md](app_chrome.md) | `CHROME-04` `CHROME-08` `CHROME-11` `CHROME-12` `CHROME-30` |

**ネットワーク権限の行は `PERM-01` だけを置く。** 1コマンドで終わり、
**いま端末に入っているのがどのAPKか**という他の全ケースの前提を確かめられる。
**机上の権限検査では代えられない** — あちらはマージ後マニフェストまでで、
OSがインストール時に足す分を見ていない。
残りは簡易版の射程外である — `PERM-02` はモデル未DLの端末が要り、
`PERM-04` は10分の放置そのものが観測手段なので、絞る対象ではなく通し版で見る。

**要約カバレッジの行は2つとも `am instrument` で終わる。** `COVER-01` は Nano を使わないので
**assetsの同梱が壊れていれば生成を1件も走らせないうちに落ちる**。残る `COVER-03`〜`COVER-09` は
logcat の行を人が読む手順と、途中で止まったときの再開なので、**絞る対象ではなく通し版で行う**。

**再生成の行は入口の例外に含めない。** 回転と開閉をユーザーの手で行うケースなので、起動経路（`MainActivity` の `onCreate`・マニフェスト・OPの再生条件）を触り、**ユーザーが端末の前にいるとき**だけ通す。陽性対照（`LAUNCH-05a`）と回転1回（`LAUNCH-05b`）までに絞り、Fold開閉は通し版で見る。

**1回の簡易版で通すのは、対象機能の行＋変更面から引いた分だけ。** 他機能の行は通さない。
**例外はアプリ起動の行で、対象機能に関わらず毎回最初に通す** — 入口が壊れていれば残りの結果に意味が無く、
落ちた時点で打ち切れる。

**`am instrument` で走るケース（`BOOK-18`・`BOOK-25`・`BOOK-47`・`REUNION-12`・`BUDGET-01`〜`05` など）は、
スモークに入っていなくても対象機能のものは全部走らせる。** 1コマンドで合否が1行返るので、絞る対象にしない。

## 観測手段

**簡易版は正常時のスクリーンショットを撮らない。** 見た目が判定の手段になるのは佇まいのケースだけで、
そこは簡易版の射程外にしてある。状態や文字の確認に画像を使うと、**同じことを高い道具で見る**ことになる。

| 見たいもの | 使う道具 | 使わない道具 |
|---|---|---|
| 画面の文字 | `uiautomator dump` して **`text=` と `content-desc=` だけ抽出** | **生のXMLを読まない**（同じ画面で約50倍） |
| 押せるか | 対象とクリックを受ける親ノードの `enabled`・`clickable` を抽出。必要ならタップ後の状態も確認 | 文字ノードの `enabled` だけで判定しない |
| 状態の遷移 | 抽出したテキストの前後比較 | 連続スクリーンショット |
| 永続化 | 端末上の実ファイル（件数・pullして差分） | 画面の見え方 |
| 遅延・失敗・走行中の切替 | **一時テスト**（下記） | 端末のネットワーク設定を手で変える |

```bash
adb -s <serial> shell uiautomator dump /sdcard/ui.xml >/dev/null && adb -s <serial> shell cat /sdcard/ui.xml | tr '>' '>\n' | grep -oE 'text="[^"]+"|content-desc="[^"]+"' | sort -u
```

**期待と違い、画像が原因説明に役立つときだけ代表1枚を撮る。**
撮影条件と途中再開時の結果再利用は、通し版と共通の
[観測とスクリーンショット](README.md#観測とスクリーンショット)を正とする。

## 一時テスト

遅延・失敗・走行中の切替を端末設定を変えずに作るときは、本番のControllerと画面を実Composeへ繋いだ
使い捨てテストを書いてよい。**ファイル名は `*DeviceProbeTest.kt` にする。**

```text
app/src/androidTest/java/com/example/newproject/ui/<機能>DeviceProbeTest.kt
```

**検証が終わったら削除する。** 残っていると `DeviceProbeResidueTest` が落ちるので、
共通手順の最後にある台帳検査（`--rerun-tasks`）を通せない。**消し忘れたまま完了報告できない**ようにしてある。

**恒久の回帰検査として残さない。** 残すべき保証が見つかったなら、それは一時テストではなく
`androidTest` の正規のテストか、JVM側の観測点として設計し直す対象である。

## 後処理

**共通手順の「実機検証後」をそのまま行う。** 簡易版だからといって省く項目は無い。
一時テストを書いた場合は、削除を**そこへ足す**。

## 記録

共通手順の記録表に加えて、簡易版では次を明記する。

| 項目 | 内容 |
|---|---|
| 版 | **簡易版であること**と、対象機能 |
| 通したID | スモークのどれと、変更面から足したどれを通したか |
| **通していないID** | 射程外にした佇まい・手触りのケースを**IDで**書く（「その他」と書かない） |
| 判定 | 合否。**1件でも不合格なら「通し版へ回す」と書く** |

**「簡易版で確認済み」とだけ書かない。** 何を見ていないかが書かれていない記録は、
次に読む人が通し版と区別できない。
