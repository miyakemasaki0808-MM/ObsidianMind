# 未解決のレビュー指摘

**この文書が答える問い:** **レビューで見つかった問題のうち、いまも未解決なのはどれか。**

レビュー本文は転記まで最大1本を置き、削除後も未解決の受付行は残す。進行中の対応内容は
[_wip/current_issues.md](../_wip/current_issues.md) が持つ。この受付簿は両者をつなぎ、
レビュー指摘が課題台帳へ移されないまま消えることだけを防ぐ。

過去の受付行・レビュー一覧の要点はgit履歴、完了した変更は
[change_history.md](../dev/change_history.md)、現在有効な判断は `dev/features/`・`dev/system/` が持つ。
日付つきのレビュー原文は未追跡なので、git履歴には残らない。
**解消済みの指摘はここへ残さない。** 修正確認が済んだら課題台帳の項目と同時に受付行も削除する。

検査は [`ReviewFindingsLedgerTest`](../../app/src/test/java/com/example/newproject/architecture/ReviewFindingsLedgerTest.kt) が行う。
`./gradlew testDebugUnitTest` とCIで毎回走り、次を固定する。

- 最新レビューの `### P1-1.` 等の指摘がすべて受付済みである
- 受付行が実在する未解決課題を参照する
- 解消済みの処遇や、課題台帳から消えた古い行を残さない

## 書き方

- **1指摘＝1行。** 受付IDは `<レビューのファイル名から .md を除いた全体>/<P番号>`。
- 処遇は、新しい課題なら **`起票`**、既存課題と同じなら **`統合`**。実在する課題IDを必ず併記する。
- 内容は識別できる一文だけにする。対応内容は `current_issues.md` が持つ。
- 修正確認まで済んだら行を削除する。`解消` 行や完了の経緯は残さない。

## 受付簿

| ID | 指摘 | 処遇 |
|---|---|---|
| `2026-11-29-crystal-gallery-s1-antigravity/P2-1` | 宝石の後ろの光が clipRect の既定値でキャンバスの四辺に切り詰められ、四角い段差になる | `起票` CRYS-9 |
| `2026-11-29-crystal-gallery-s1-antigravity/P2-2` | ガラスのケースの縁の線が clipRect の境界に中心置きされ、直線部分だけ半分の太さになる | `起票` CRYS-10 |
| `2026-11-29-crystal-gallery-s1-antigravity/P2-3` | 蒸留の保存・復元で knownNotes が空になり、✨タブの宝石の色と根拠の分野名が消える | `起票` CRYS-11 |
| `2026-11-29-crystal-gallery-s1-antigravity/P2-4` | ✨タブの分野の配線が既定値で省略でき、根拠を開いたときの分野名を固定するテストが無い | `起票` CRYS-12 |
| `2026-11-29-crystal-gallery-s1-antigravity/P3-1` | 宝石と夜の地のコントラスト検査が、実際に描く面（✨タブの panelBlue・光とケースと枠の重なり）を測っていない | `起票` CRYS-13 |
| `2026-11-29-crystal-gallery-s1-antigravity/P3-2` | reading_trace_backup §11 に「Vault外を勧める案内は残す」という旧記述が残る | `統合` COPY-6 |
| `2026-11-29-crystal-gallery-s1-antigravity/P3-3` | 開いた額の固定高の舞台のため、横画面など低い窓で下端の宝石を押すと1文が画面の外に残る | `起票` CRYS-14 |
| `2026-11-29-typeset-s3-device/P2-1` | 文字の倍率を上げると、要点カードの見開きのページの描画が計測より高くなる | `統合` TYPE-14 |
| `2026-11-29-typeset-s3-device/P2-2` | 関連の札の画面テストの入力が読書ノートに分類されず、描画の検査が成立していない | `起票` TEST-16 |
| `2026-11-29-typeset-s3-antigravity-r2/P2-1` | 画面テストが全ページをスクロールの無い列に積み、100項目の要点カードが画面の高さで切り詰められる | `統合` TYPE-14 |
| `2026-11-29-typeset-s3-antigravity/P2-3` | 要点カードの番号の札が文字の倍率や桁数で2行に割れ、見開きの高さとずれる | `起票` TYPE-14 |
| `2026-11-29-typeset-s2-device/P2-1` | ページより高い表の行の前に紙面の6割ほどの空白ができる | `起票` SPREAD-9 |
| `2026-11-29-typeset-s2-device/P3-1` | 一時Vaultを選んだままノートが開かなくなり、SAF の許可し直しで戻った | `起票` VAULT-1 |
| `2026-11-28-ui-copy-antigravity/P2-4` | 平文の注意が上の説明と同じ見た目で、読み飛ばされやすい | `統合` COPY-6 |
| `2026-07-31-code-quality/P2-5` | releaseは組み立てられるが公開可能な成果物ではない | `起票` REL-1 |
