# レビュー

**このフォルダが持つもの:** 転記までの外部レビュー本文（最大1本）、レビュー由来の**未解決指摘**、
**次に実機で確かめてほしいことの待ち行列**、Codexが行う実機検証の恒久手順。

**誰が何をし、何をしないかの正本は [CLAUDE.md](../../CLAUDE.md) の「作業の進め方」にある。**
ここが持つのは**Codexの手順**であって、分担そのものではない（2箇所に書くと必ず片方が古くなる）。

`2026-*.md` は対象コミット時点のスナップショットなので、残している間は書き換えない。
検証範囲・結果・未確認範囲の転記と指摘の受付を終えた本文は削除する（オーナーの受理は待たない）。
新しいレビューを受け付ける場合も、前の本文は転記を済ませてから削除し、最大1本に保つ。
**本文はコミットしない**（`.gitignore`）— 端末の識別子や検証中のローカルパスが入るため。
**本文が消えた後も、同じ作業のあいだは下の一覧の行が要点を持つ**ので、要点は一覧へ書き切る。
**一覧行には本文のファイル名（stem）を併記する** — 同じ日に2本目を置いたとき、
日付だけでは1本目の行が身代わりになって「転記済み」に見えるため。転記は
[`ReviewFindingsLedgerTest`](../../app/src/test/java/com/example/newproject/architecture/ReviewFindingsLedgerTest.kt) が検査する。
**一覧は今の作業のレビューだけを持つ。** 別の作業のレビューを受け付けたら、前の作業の行を消す。
レビューがあったことは [change_history](../dev/change_history.md) の1行が残し、消した行の全文は git 履歴にある。
レビュー由来の未解決指摘は [findings.md](findings.md)、対応内容は
[_wip/current_issues.md](../_wip/current_issues.md) を正とする。解消済みの受付行は残さない。

---

## レビュー一覧（新しい順）

| 日付 | 対象 | 基準 | 結果 |
|---|---|---|---|
| 2026-12-13 結晶の展示室 区切り3の2回目のレビュー（Codex、CLI `crystal-formation`、机上）<br>`2026-12-13-crystal-formation-r2` | `126b436a..d460a696`。`ac49b524..d460a696`（受付・向きの修正・途中離脱のテスト）を先に読み、棚の割り付け・描画・始まりと終わりを照合。それより前の差分の全文は再読していない | 基準 HEAD `d460a696`。ゲート成功（全体の JVM・Lint は `UP-TO-DATE`）。`CrystalFormationTest` 21件を個別に実行して成功。向きの変化で描画のキャッシュが作り直されることを Compose 1.7.3 のソースで確認。画面テストは読んだだけで未実行 | **P1 0件・P2 0件・P3 0件。** 前回の P2-1（CRYS-23）は解消。**未保証:** 演出中に向きを切り替えたときの画面、全列数・密度での画素の一致、途中の離脱と `ON_STOP` が重なる順序、実機の滑らかさと強さ、Fold の開閉時の見え方、演出以外の面の右から左の表示 |
| 2026-12-13 結晶の展示室 区切り3の1回目のレビュー（Codex、CLI `crystal-formation`、机上）<br>`2026-12-13-crystal-formation-r1` | `126b436a..ac49b524`（2コミット）。できたばかりの印・保存と Vault 切替の交錯・始める条件・時計の止めと再開・輪と欠片の位置・正本とテスト | 基準 HEAD `ac49b524`。`--rerun-tasks` で JVM 2,918件成功・Lint 0件。一時テストで棚の割り付けと中心の式を比べ、左から右は一致・右から左は246pxずれることを再現（一時テストは削除済み）。APK 組み立て・instrumentation・実機は未実行 | **P1 0件・P2 1件・P3 0件。** P2-1 右から左の並びで輪と欠片が宝石と左右反対に出る（→ CRYS-23）。印の混入や再付与・始まりと通知の間の中断・組み立てでの `frameNanos` の読み取りは見つからなかった。**未保証:** 実機の滑らかさと強さ、Fold の開閉・文字倍率・密度を変えたときの画素、形成の途中の離脱と `ON_STOP` が重なる順序の動的な確認 |
| 2026-12-11 結晶の展示室 区切り2の実機検証（オーナーの依頼。判定は Codex、組み立て・片付け・書き起こしは Claude。通し版）<br>`2026-12-11-crystal-gallery-s2-device` | `d6bcdba5..1da3d515` の区切り2。ケース `GAL-12`〜`GAL-17`（新設、`23da17c8`）と、光沢で静止の姿も変わったので `GAL-01`〜`GAL-05`・`GAL-08`。CRYS-21・CRYS-22 を確かめた | 基準 HEAD `23da17c8`。Pixel 10 Pro Fold（カバー・内側、ライト・ダーク）。JVM 2,894件成功・Lint 成功・両APK組み立て。instrumentation は `CrystalShelfUiTest`・`CrystalGalleryClockUiTest` だけ（前回の全クラスから増加41件）。画像14枚。動きの「ゆっくり」「詰まらない」はオーナーの体感で判定。gfxinfo の Janky は額を閉じて3.47%・開いて0.27%。`GAL-03` の開閉の `stateDescription` は未観測。一時Vault・test APK は削除し、検証用Vaultを選択した状態 | **`GAL-12`〜`GAL-17` 成功、`GAL-01`・`02`・`04`・`05` 成功、`GAL-03` 一部確認、`GAL-08` は低い窓のテストが5試行で1回失敗（P2-1 → TEST-17）。** CRYS-21・CRYS-22 は閉じた |
| 2026-12-11 結晶の展示室 区切り2の3回目のレビュー（Codex、机上＋エミュレータ自動テスト）<br>`2026-12-11-crystal-gallery-s2-codex-r3` | `d2fb2cf8..1da3d515`（前回の P2-1・P3-1 の修正3コミット、8ファイル）。描画順・時計の監視登録・追加した画面テスト | 基準 HEAD `1da3d515`。`--rerun-tasks` で JVM 2,894件成功・Lint 0件・両APK組み立て。API 36 の Pixel 10 Pro Fold エミュレータで `CrystalGalleryClockUiTest` 6件・`CrystalShelfUiTest` 8件成功。修正前の `d2fb2cf8` では追加の3件が想定どおり失敗した。実機の光の見え方・31個の月の送りの性能・TalkBack は未検証 | **P1 0件・P2 0件・P3 0件。** CRYS-21・CRYS-22 は受理条件を満たすと判定（台帳からの削除は実機検証の後） |
| 2026-12-11 結晶の展示室 区切り2の再レビュー（Codex、机上＋エミュレータ自動テスト）<br>`2026-12-11-crystal-gallery-s2-codex-r2` | `47273bb4..d2fb2cf8`（前回指摘の受付・修正・設計更新の7コミット、10ファイル） | 基準 HEAD `d2fb2cf8`。`./gradlew --offline testDebugUnitTest lintDebug assembleDebug assembleDebugAndroidTest --rerun-tasks` で JVM 2,894件成功・Lint 0件。API 36 Pixel 10 Pro Fold エミュレータで `CrystalGalleryClockUiTest` 3件・`CrystalShelfUiTest` 8件すべて成功。追加の画素比較1件・初期同期2件で再現確認 | **前回の6件（CRYS-15〜20）はすべて解消。新規は P1 0件・P2 1件・P3 1件。** P2-1 光の筋が通過すると2分野の境界線が白く消える（→ CRYS-21）。P3-1 時計の接続時に開始可能になってもフレーム要求が始まらない条件がある（→ CRYS-22）。形式: `CrystalGalleryMotion.kt` 末尾に余分な空行1件。**未保証:** 物理端末での見え方、31個の月のスクロール性能、TalkBack |
| 2026-12-11 結晶の展示室 区切り2の差分レビュー（Codex、机上の diff レビュー）<br>`2026-12-11-crystal-gallery-s2-codex` | `fbed7ba1..47273bb4`（11コミット・17ファイル）。区切り2の単一時計、宝石のクリスタル光沢とケースの描画、額、JVMテスト、展示室と動きの設計書（区切り3の設計記述を含む） | 基準 HEAD `47273bb4`。`./gradlew --offline testDebugUnitTest lintDebug assembleDebugAndroidTest --rerun-tasks` で JVM 2,891件成功（失敗・スキップ0件）・Lint 指摘0件・テスト APK 組み立て成功。グラデーション座標計算、`crystalCaseSweepBand` 直接呼び出し、Compose 1.7.3・Lifecycle 2.8.7 のソース照合。実機・instrumentation は未実行 | **P1 0件・P2 4件・P3 2件。** P2-1 宝石の細いほうの光の筋が描かれない（→ CRYS-15）。P2-2 画面より高い額を開くと棚と額の境で光の帯がずれる（→ CRYS-16）。P2-3 再コンポーズを挟まずに前面へ戻ると非表示の時間が時計に加わる（→ CRYS-17）。P2-4 動かない切り子のパスまで表示中の全宝石で毎フレーム作り直す（→ CRYS-18）。P3-1 結晶が0件でも展示室の時計がフレームを要求し続ける（→ CRYS-19）。P3-2 区切り3の設計で先読みされた画面外の宝石を既読扱いにしてしまう（→ CRYS-20）。**未保証:** 実機での光沢の見え方、31個の宝石の月のスクロール性能、画面消灯・復帰時の実機挙動、TalkBack、画面サイズ・テーマ別の表示 |
| 2026-11-30 結晶の展示室 区切り1の実機検証（オーナーの依頼。判定は Codex、組み立て・片付け・書き起こしは Claude。通し版）<br>`2026-11-30-crystal-gallery-s1-device` | ケース `GAL-01`〜`GAL-11`（新設）。条件2（`53a23a8a`）→ 条件3（`368266fb`、きらめきの修正と1分野の fixture）→ 条件5（`f9174b5b`、✨タブを見出しと入口だけに）。CRYS-9・10・11・14・COPY-6・TEST-16 を確かめた | Pixel 10 Pro Fold（カバー画面・開いた状態、ライト・ダーク）。JVM 2,885件成功・Lint 成功・APK 組み立て成功。instrumentation は条件5で `CrystalShelfUiTest` 8件・`DistillRangeAdjustUiTest` 13件、条件2で `FormPartsUiTest` の1件、すべて成功。画像は代表16枚。一時Vault の設計メモへ蒸留を実保存。一時物は削除済み、元Vaultへは戻さず検証用Vaultを選択した状態 | **11件すべて成功**（条件2で GAL-03 失敗＝額の大きな宝石のきらめきが2か所 → 正本どおり角の1つに直して条件3で成功、GAL-02 は fixture に1分野が無く条件3で成功）。CRYS-9・10・11・14・COPY-6・TEST-16 を閉じた。**未保証:** 開いた額の `stateDescription` の実機の値、実機の横持ち、AI の分野判定の妥当性 |
| 2026-11-29 結晶の展示室 区切り1の2回目のレビュー（オーナーの依頼。Antigravity、机上の diff レビュー）<br>`2026-11-29-crystal-gallery-s1-antigravity-r2` | `efb7f071..72a9bc58`（受付と修正の8コミット）。光の範囲・ケースの枠・書き換え後の `knownNotes`・分野の配線・色の比の検査・低い窓の舞台・退避の正本 §11 | 基準 HEAD `72a9bc58`。JVM 2,885件成功・Lint 0 error・0 warning（`--rerun-tasks`）・`assembleDebugAndroidTest` 成功。実機・端末のテストは未実施 | **P1 0件・P2 0件・P3 0件。** 前回の判定: P2-1〜P2-4・P3-1〜P3-3 すべて解消（机上。CRYS-12・14 の画面テストは端末で未実行）。外部で消えたノートを書き換え直後に押しても読み込みの失敗として出ること、A→B→A で前の Vault の対応が残らないこと、文字の倍率 1.6〜2.0 でも舞台の見込みが足りることを裏付けた。**未保証:** `CrystalShelfUiTest` の端末での実行、実機の見え方（ライト・ダーク、カバー画面・開いた Fold、横持ち、データ管理画面）、縮めた舞台の密度感、夜の地とテーマ色の境のソース走査 |
| 2026-11-29 結晶の展示室 区切り1のレビュー（オーナーの依頼。Antigravity、机上の diff レビュー）<br>`2026-11-29-crystal-gallery-s1-antigravity` | `6b6fa934..4855cfc6`（4コミット）。平文の注意の削除・正本・夜の色の組と16面の切り子・一覧の夜の展示室と✨タブの小さな宝石。関連する `NoteScanCache`・`CrystalShelf`・`ui-graphics` 1.7.3 のバイトコード | 基準 HEAD `4855cfc6`。JVM 2,875件成功・Lint 0 error・0 warning（`--rerun-tasks`）・`assembleDebugAndroidTest` 成功。実機・端末のテストは未実施 | **P1 0件・P2 4件・P3 3件。** 前回の判定: ui-copy-antigravity/P2-2 解消、P2-4 部分解消（COPY-6）。P2-1 宝石の光が四辺で切れる（→ CRYS-9）。P2-2 ケースの縁の直線が半分の太さ（→ CRYS-10）。P2-3 蒸留の保存で ✨タブの宝石の色と分野名が消える（→ CRYS-11）。P2-4 ✨タブの分野の配線が省略でき、テストが無い（→ CRYS-12）。P3-1 コントラスト検査が実際の面を測っていない（→ CRYS-13）。P3-2 reading_trace_backup §11 の旧記述（→ COPY-6）。P3-3 低い窓で額の1文が画面の外（→ CRYS-14）。問題の無かった点: API 26〜28 の `BlendMode.Plus`、光が隣の宝石と文字に掛からないこと、ケースの区切りの並びと面の連続、段の数。**未保証:** `CrystalShelfUiTest` の端末での実行、モックとの見た目の近さ、夜の地とテーマ色の境のソース走査、正本の状態行の小さなずれ |

## ファイルの役割

| ファイル | 役割 | 誰が書くか |
|---|---|---|
| `2026-*.md` | 転記までのレビュー本文（最大1本） | **レビュアー（Codex）。こちらは書き換えない。未追跡** |
| [review_template.md](review_template.md) | レビューに書く内容の様式 | こちらが持ち、レビュアーへ渡す |
| [findings.md](findings.md) | **未解決指摘の受付簿** — レビューと課題台帳の対応 | こちらが書く |
| `pending_device_validation.md` | **実機検証の依頼待ち** — 机上は通ったが実機で未確認のもの（着手順）。依頼が済めば消す | こちらが書く。**未追跡・使い捨て** |
| [device_validation/](device_validation/) | **Codex実機検証の共通手順＋機能別ケース**。結果は持たない | こちらが持ち、機能契約と同時に更新する |
| [device_validation/quick_check.md](device_validation/quick_check.md) | **実機検証（簡易版）** — 通すケースの選抜規則とスモークセット | こちらが持つ。**回帰確認のときだけ使う** |

**手順とケースは追跡し、端末を特定するものだけ履歴へ残さない**（`.gitignore`）。
残さないのは日付つきレビュー本文・`device_validation/local_config.md`（実シリアルやVault URI）・
`device_validation/evidence/`（スクリーンショット・UIダンプ・pullしたファイル）・使い捨ての依頼書。
**再利用できる手順とケースはリポジトリに置く** — 実機依頼のたびに導出し直さないため。

実機検証を依頼されたCodexは、まず [共通手順](device_validation/README.md) を読み、
対象機能のケースIDを選ぶ。**機能別ケースの一覧は [簡易版](device_validation/quick_check.md) のスモークセットが持つ。**
全ケースが載っていることを `DeviceValidationDocsTest` が検査するので、ここには写さない。

機能別ケースには**再現手順と期待だけ**を書く。端末・日付・成否はレビュー本文から一覧へ転記し、
現在も残る問題は [findings.md](findings.md) が持つ。

**受付簿が要る理由。** 「総評で問題と書いたものは課題台帳へ起票する」という規則は
[CLAUDE.md](../../CLAUDE.md) と [document_map](../dev/document_map.md) の2箇所に以前からあり、
**それでも 2026-08-01 の総評の指摘4件が2日間どこにも追跡されなかった**。
規則を増やしても直らないので、**未解決指摘と課題台帳の対応を機械検査する**形にした。

> **受付簿の内容は薄く保つ。** 受付簿は「未解決であること」と課題ID、進行中の対応内容は
> [_wip/current_issues.md](../_wip/current_issues.md) が持つ。修正確認が済んだら両方から削除し、
> 完了した変更は change_history、現在有効な判断は設計書、削除した受付行・一覧行の要点はgit履歴へ任せる（未追跡のレビュー原文は残らない）。
