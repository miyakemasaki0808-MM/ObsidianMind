# 文書一覧

**プロジェクト:** Vigilith AI
**作成:** 2026-09-08 / **更新:** 2026-12-25。基準は `d3533190`

**位置づけ:** このリポジトリにどんな文書があり、それぞれ何を答えるかを一望する1枚。
`owner/` の他文書と同じく、指示があったときに通しで見直す → [README](README.md)。
検査には載せない。文書を1本足すたびに本書が古くなるが、それは CI で止める種類のずれではない。

**正本の所在はここではない。** 運用ルールの正本は [dev/document_map.md](../dev/document_map.md)、
憲法は [CLAUDE.md](../../CLAUDE.md) が持つ。本書は目録である。

---

## 1. 全体

**追跡対象の Markdown は 163本・約31,300行。** `CLAUDE.md`・`README.md` と `docs/` 配下の161本を数えた。
作業ツリーにはこの他に、git で管理しない評価の報告書が2つのフォルダにある。実機検証の引き継ぎメモとレビュー本文は今は無い。
`.claude/skills/` の作業手順3本は Markdown だが、`docs/` の外に置く作業標準書なので数に入れず、§2 の表に置き場として載せる。`.claude/eval/problems/` の過去問の課題文は、測定の入力であって文書ではない。
`app/src/androidTest/assets/` の固定コーパス9本と README 3本は、テストの入力であって文書ではないので数に入れない。

```
CLAUDE.md                  開発規約（憲法）
README.md                  リポジトリの入口
docs/
├── README.md              文書の入口
├── owner/     (18本)      オーナーが読む俯瞰。検査に載せない
│   ├── journal/  (7本)    開発日誌。README＋月別6本
│   ├── Fable5.1_report/   Fable の評価の課題一覧。git 管理外の特別枠
│   └── Codex_report/      Codex の評価の報告。git 管理外
├── dev/       (101本)      判断の正本。ここが古くなると実害が出る
│   ├── features/  (32本)  ユーザーから見える機能。README・様式＋仕様30本
│   ├── system/    (16本)  横断的な基盤。README＋15本
│   ├── decisions/  (7本)  ADR。README＋6本
│   ├── lessons/   (36本)  教訓70件のうち、カードを持つ36本
│   └── harness/    (6本)  開発の仕組みの正本。README＋実験の記録の README と記録4本
├── _wip/       (7本)      進行中。リリース時に廃棄する。ほかに見本の HTML が1本
└── review/    (34本)      レビューと実機検証
    └── device_validation/ (31本)  共通手順・簡易版・Codex への依頼文・機能別ケース28本。ほかに合成 Vault を作るスクリプト2本
```

**役目を終えた文書は消す。** 廃止した機能の設計書、答えの出た分析、正本ができた後の下書きは、全文を git 履歴に任せて消し、
やめた理由だけを残る正本へ数行で移す。いつ何をやめたかは、変更履歴・日誌・年表が持つ。

## 2. 場所ごとの役割

| 場所 | 答える問い | 誰が書くか | 検査 |
|---|---|---|---|
| `CLAUDE.md` | 常時効く原則・禁止事項・完了条件 | 全員 | 名指す Skill の実在だけ。`ProjectSkillShapeTest` |
| `docs/owner/` | 何ができるアプリか。いまどうなっているか | **オーナーの依頼時だけ** | **無し。意図的** |
| `docs/dev/features/` | ユーザーから見える機能の仕様と実現方法 | 実装者 | `DesignDocStateNameTest`・`SourceDocSyncTest`・`SchemaVersionDocsTest`・`DocReferenceTest` |
| `docs/dev/system/` | 横断的な基盤の責務・保証・不変条件 | 実装者 | 同上 |
| `docs/dev/decisions/` | なぜその判断にしたか。索引 | 実装者 | `DocReferenceTest`。参照先だけで、30行の目安は検査しない |
| `docs/dev/lessons/` | 次に同じ形の失敗をしないための判断材料 | 実装者 | 一部の教訓のみ → §6 |
| `docs/dev/harness/` | 開発の仕組みが何をどう機械で守っているか。コミット前のゲート・手順の置き場・レビューの往復・過去問での測定と、試した結果の記録 | 実装者 | `CommitGateHookTest`・`ProjectSkillShapeTest`・`CodexReviewScriptTest` が仕組みそのものを見る |
| `.claude/skills/` | ひと続きの作業手順。ブランチの取り込み・レビューの受付・レビューの往復 | 実装者 | `ProjectSkillShapeTest` |
| `docs/_wip/` | いま何が壊れているか。何をどの順でやるか | 実装者 | `WipIssueReferenceTest` |
| `docs/review/` | 未解決の指摘と、実機検証の手順 | レビュアーとこちら | `ReviewFindingsLedgerTest`・`DeviceValidationDocsTest` |

**線引きは「コードを読めば再現できるか」。** 現況の解析は再現できるので `owner/`、
「なぜその判断にしたか」「何を試して駄目だったか」はコードに書かれていないので `dev/`。

---

## 3. `docs/dev/features/` — 機能仕様。30本＋README＋様式

| 文書 | 機能 | 状態 |
|---|---|---|
| [rediscover](../dev/features/rediscover.md) | Rediscover | 稼働中。アプリの入口。低い横長の画面だけノート画面を左右2列にする。開いた Fold でも開いた直後はふだんの画面で、✎ で本文の右に余白ペインを置く |
| [reflect_reading_trace](../dev/features/reflect_reading_trace.md) | 読書痕跡 | 稼働中。サイドカーは schema v9 |
| [reunion_card](../dev/features/reunion_card.md) | 再会カードに何を出すか | 実装済み・実機検証済み。途中までは前後の要約と続きから読む、読了は問いか要約の先頭1文。「まだ考えたい」は撤去した |
| [note_summary](../dev/features/note_summary.md) | ノート要約 | 稼働中。主軸のAI。**同じ入力の要約は端末に保存する** |
| [related_notes_ai](../dev/features/related_notes_ai.md) | 関連ノートAI推薦 | 稼働中 |
| [rebuttal_sentence](../dev/features/rebuttal_sentence.md) | 反証の一文 | 実装済み・稼働中。関連ノートの本文から、今のノートと最も食い違う一文を選んで原文のまま出す。AIは選ぶだけ |
| [backlinks](../dev/features/backlinks.md) | このノートのバックナンバー | 実装済み・実機検証済み。今のノートへリンクしているのに久しく読んでいないノートを3件、リンクを書いた1文つきで出す再会の入口。互いのリンクを除き、AIを使わない |
| [ai_picker](../dev/features/ai_picker.md) | さがす | 稼働中。タイトル｜AI の2モード。フォルダを選ばず Vault 全体をタイトルで探し、AI は自然文から3件を選ぶ |
| [section_ai_chat](../dev/features/section_ai_chat.md) | 部分要約 | 稼働中。見出しの 💬 は全節の要約を今の節から順に1回15節まで作り、面の「この節を要約」は今の節を1本作る。全画面には置かない |
| [reflect_margin_memo](../dev/features/reflect_margin_memo.md) | 余白メモ | 実装済み・実機検証済み。ひとことの置き換え。AIを呼ばない唯一のReflect |
| [margin_pane](../dev/features/margin_pane.md) | 「この部分」余白のペインとシート | 稼働中・実機確認済み。開いた Fold では本文の右に、今の節のメモ・前回の読書の跡・部分要約・書く欄と、関連ノートを右で眺める並べ読みを置く。ペインを出している間は机の画面になり、折り目の右の面のつまみで操作の帯を呼び、横に払って片側を1画面にできる。帯が出ている間はタブのレールも重ねて出す |
| [desk_foundation](../dev/features/desk_foundation.md) | 机の土台 | 実装済み・稼働中。右のノートの中のリンクを右のまま辿り、窓のせいで机が閉じても並べ読みを保って ✎ で同じ配置に戻す |
| [margin_quote](../dev/features/margin_quote.md) | 面を越える引用 | 実装済み・実機検証済み。本文の一節を選択メニューか机の札で余白メモへ移し、引用を押すとその段落へ飛ぶ。引用の無いメモは書いた頃の位置へ戻れる |
| [desk_memory](../dev/features/desk_memory.md) | 机の記憶 | 実装済み・実機検証済み。右に並べて読んだ相手を訪問に1件残し、再会カードの名前から開き直す |
| [note_spread](../dev/features/note_spread.md) | 本文の見開き | **完了。** 開いた Fold の本の形で、レールの見開きのタブから本文を左右2ページに組む。めくる1枚は綴じ目を軸に回る。見開きの境目では、節・箇条・表・引用・コードを割らずに次へ送る。開いた直後の初期状態をふだんの画面にそろえた入り方もここ |
| [reflect_crystal](../dev/features/reflect_crystal.md) | 結晶 | 実装済み・実機確認済み。読んできたノートの要約から共通する筋を1文にして Vault に溜める。材料は合計30秒読んだノートだけ。Reflect の3本目。見せ方は次の行が持つ |
| [crystal_gallery](../dev/features/crystal_gallery.md) | 結晶の展示室 | 実装済み・実機確認済み。夜の地に、分野の色の宝石を月のガラスのケースへ並べる。できたばかりの結晶は、一覧で一度だけ形になる動きで見せる |
| [note_typesetting](../dev/features/note_typesetting.md) | ノートの組版 | 実装済み・実機検証済み。技術書・読書ノート・標準の型を本文から決め、型に合った部品で組む。AI も設定も使わず、本文の字は変えない |
| [folder_contents](../dev/features/folder_contents.md) | 配下だけの目次 | 実装済み・実機検証済み。今のノートと同じまとまりのノートだけを、フォルダと紙の形で見渡して移る |
| [note_links](../dev/features/note_links.md) | ノート内のリンク | 実装済み・実機確認済み。本文のノートと見出しへのリンクを押して開く。開いた Fold では右の面で眺め、右のノートの中のリンクも右のまま辿る。スマホでは今のノートとして開く |
| [reflect_distill](../dev/features/reflect_distill.md) | 蒸留 | v1 Phase 1〜6＋句分割＋括弧内語句＋太字範囲の調整。自由範囲まで実機検証済み。太字率30%は保存を止めない目安 |
| [booklet_mode](../dev/features/booklet_mode.md) | 冊子モード | **完了。** 佇まい・めくり・編む冊子まで実機で受理。扉が代表文にならない形の残りを既知の制約に持つ。939行で、機能仕様では最大 |
| [note_field_color](../dev/features/note_field_color.md) | 冊子の分野色 | 実装済み。主要経路を実機確認。分野の色は結晶の宝石にも使う |
| [note_image_rendering](../dev/features/note_image_rendering.md) | ノート内画像の表示 | 稼働中・実機確認済み |
| [note_fullscreen](../dev/features/note_fullscreen.md) | 全画面ノート | 稼働中 |
| [note_age_paper](../dev/features/note_age_paper.md) | 年代の紙色 | 稼働中・実機確認済み。既定オフ |
| [reading_trace_backup](../dev/features/reading_trace_backup.md) | 読書痕跡の退避と復元 | 実装済み・稼働中 |
| [character_vigilith](../dev/features/character_vigilith.md) | キャラクターシート | 採用済み。本を抱く梟。12節に従わない参照シートで、起動の画面とアイコンが従う |
| [opening_animation](../dev/features/opening_animation.md) | 起動OP | 稼働中。ノートの画面と同じ地で始まり、梟は端末が出す起動の1枚から同じ位置に居続ける。ランチャー重複起動のガードは判断7 |
| [dark_mode](../dev/features/dark_mode.md) | ダークモード | 稼働中・実機確認済み |
| [README](../dev/features/README.md) ／ [_template](../dev/features/_template.md) | 索引と様式 | — |

## 4. `docs/dev/system/` — 基盤設計。15本＋README

| 文書 | 対象領域 |
|---|---|
| [architecture](../dev/system/architecture.md) | ViewModel分割・状態管理・並行処理。全変更に効く。常時読み込む |
| [ui_design_principles](../dev/system/ui_design_principles.md) | UIデザインの指針。UIを触る前に読む |
| [ui_copy](../dev/system/ui_copy.md) | 画面の文の書き方。言わなくてよいことと、ボタンの語の組 |
| [bearing_channels](../dev/system/bearing_channels.md) | 佇まいのチャネル割り当て。形・色・動きの役割 |
| [fold_experience](../dev/system/fold_experience.md) | 開いた Fold を何として扱うか。原則・不変条件・4つの契約。Fold だけの表示と操作を足す前に読む |
| [theme_and_ui_refactor](../dev/system/theme_and_ui_refactor.md) | テーマ基盤と配色コントラスト。浮くタブバーとその退避、関連する行の1枚の面、押した手触りもここ |
| [background_ai_ux](../dev/system/background_ai_ux.md) | AI生成のバックグラウンドUX。AICore の短期回数制限もここ |
| [ai_input_excerpt](../dev/system/ai_input_excerpt.md) | AI入力の抜粋と予算 |
| [ai_quality_measurement](../dev/system/ai_quality_measurement.md) | AI出力の採点。要約が原文のどこを落としたか |
| [saf_boundary_gateway](../dev/system/saf_boundary_gateway.md) | SAF境界の不透明化。`model` を葉に保つ |
| [knowledge_index](../dev/system/knowledge_index.md) | 知識索引。Vault から作り直せるリンクを端末内の DB に持つ。作り方・走査との突き合わせ・寿命・照会の整合 |
| [markdown_rendering](../dev/system/markdown_rendering.md) | Markdown解析の準拠先。引用とコールアウトの中をどう読むかもここ |
| [tab_navigation](../dev/system/tab_navigation.md) | タブ・ナビゲーション |
| [instrumentation_testing](../dev/system/instrumentation_testing.md) | instrumentation テストの方針 |
| [dependency_policy](../dev/system/dependency_policy.md) | 依存更新の方針。成果物の権限を数える判断もここ |


## 5. `docs/dev/decisions/` — ADR。6本

**1本30行以内を目安にする。** 検査はしない。詳細の正本は `features/`・`system/` 側にあり、ADRはそこへリンクする。

| ADR | 判断 |
|---|---|
| [0001](../dev/decisions/ADR-0001-single-viewmodel-controllers.md) | 単一ViewModel＋機能Controller方式を採る |
| [0002](../dev/decisions/ADR-0002-on-device-ai-only.md) | AIはオンデバイスのみ。ネットワーク権限を持たない。推移依存が持ち込む権限は成果物で数える |
| [0003](../dev/decisions/ADR-0003-opaque-saf-references.md) | SAF参照を不透明化し `model` を依存グラフの葉に保つ |
| [0004](../dev/decisions/ADR-0004-do-not-rewrite-vault-body.md) | Vault本文を書き換えない。例外は蒸留の太字化のみ |
| [0005](../dev/decisions/ADR-0005-bearing-channel-allocation.md) | 佇まいのチャネルは1つの意味だけに割り当てる |
| [0006](../dev/decisions/ADR-0006-single-current-note.md) | 今のノートは主の面の1つだけ。複数インスタンスを採らない |

## 6. `docs/dev/lessons/` — 教訓。70件

**[索引](../dev/lessons.md) が本体で、カードは詳細。** 索引の「いつ当てるか」列を引き、該当したカードだけを読む。
中身の棚卸しは [lessons_summary](06_lessons_summary.md) が持つ。

| 数え方 | 件数 |
|---|---|
| 教訓の総数 | **70。** `L1`〜`L71` で、欠番は `L62` の1つ。取り下げ |
| 独立カードがあるもの | 36 |
| 索引の中に本文があるもの | 33。`L1`〜`L18`・`L21`・`L27`・`L33`・`L37`・`L43`・`L54`・`L57`・`L63`〜`L70` |
| 設計書の側に本文があるもの | 1。`L71` は [instrumentation_testing](../dev/system/instrumentation_testing.md) 判断5 |
| 検査を名指ししているもの＝規約 | **28** |
| 検査を持たないもの＝参考 | **42** |
| うち索引の「検査」列が埋まっている行 | 25。`L7`・`L9`・`L13` は本文に検査があるのに列が空 |
| 役目を終えたもの。転送だけを持つ | 2。`L12`・`L15` |
| 索引の行数 | 57。`L1`〜`L16` を1行に畳んでいるので件数とは一致しない |

**教訓を足すのは、同じ形の失敗を2度したときだけである。** 1度目はどこにも書かない。例外は検査を同時に置けるときだけ。

> **検査列が空の教訓は、規約ではなく参考である。** このリポジトリで規則が守られたのは
> 検査に載せたときだけ、というのが実績 → `L29`。両者を同じ強さで扱わない。

## 7. `docs/_wip/` — 進行中。文書7本と見本1本・リリース時に廃棄

| 文書 | 答える問い |
|---|---|
| [current_issues](../_wip/current_issues.md) | いま何が壊れている／足りないのか。件数は [01 の §0.2](01_source_code_analysis.md#02-検証状態) が持つ。順序は書かない |
| [roadmap](../_wip/roadmap.md) | 何をどの順でやるか。Now／Next／Later |
| [feature_ideas](../_wip/feature_ideas.md) | まだ作っていない機能の候補。844行・使い捨て |
| [cloud_teacher](../_wip/cloud_teacher.md) | クラウドの AI を、ユーザーが訪ねる先生として足す構想。端末の AI だけという判断を置き換える前提の検討で、着手していない |
| [ios_style_ui_analysis_report](../_wip/ios_style_ui_analysis_report.md) ／ [ios_style_ui_mock_plan](../_wip/ios_style_ui_mock_plan.md) ／ `ios_style_ui_mock.html` | 外殻を iOS 標準へ寄せる刷新の分析・計画・見本。刷新は終わり、決めたことは設計書へ移してある |
| [fable51_triage](../_wip/fable51_triage.md) | Fable の課題候補37件の処遇。今回限りの特別枠で、残りは16件 |

**恒久文書から `_wip/` の項目IDを参照しない。** 廃棄した瞬間に意味が消えるため。

## 8. `docs/review/` — レビューと実機検証。34本

| 文書 | 役割 | 追跡 |
|---|---|---|
| [README](../review/README.md) | レビューの入口と運用。一覧は今の作業のレビューだけを持つ | ✅ |
| [findings](../review/findings.md) | 未解決指摘の受付簿。現在13件 | ✅ |
| [review_template](../review/review_template.md) | レビュー本文の様式 | ✅ |
| `2026-*.md` | 最新レビュー本文1本だけ。書き換えない。今は無い | ❌ 未追跡 |
| [device_validation/README](../review/device_validation/README.md) | Codex実機検証の共通手順 | ✅ |
| [device_validation/quick_check](../review/device_validation/quick_check.md) | 実機検証の簡易版。選抜規則とスモークセット | ✅ |
| [device_validation/codex_run](../review/device_validation/codex_run.md) | Codex へ渡す依頼文と、止まらずに進む順序。準備から判定までを1回で頼む | ✅ |
| device_validation の機能別ケース28本 | 冊子・蒸留・退避・画像・再会・AI状態UX・AI予算・起動・起動の再生成・分野色・ネットワーク権限・要約の基準線・要約の保存・痕跡の孤児削除・余白メモ・結晶・要約の入口と机の画面・さがす・面を越える引用・机の記憶・全節の要約・関連ノートの根拠・知識索引とバックナンバー・**引用とコールアウト・組版の型・結晶の展示室・外殻・配下だけの目次**。結果は持たない | ✅ |
| [scale_vault_fixture.py](../review/device_validation/scale_vault_fixture.py) ／ [crystal_gallery_fixture.py](../review/device_validation/crystal_gallery_fixture.py) | 合成 Vault を作るスクリプト。500本・3,000本の Vault と、結晶の展示室の一時 Vault | ✅ |
| `device_validation/progress.md` | 実機検証の引き継ぎメモ。検証の間だけ置く | ❌ 未追跡 |
| `device_validation/evidence/` | スクリーンショット・UIダンプ・引き継ぎメモ、再判定に使う fixture の原本 | ❌ 未追跡 |

## 9. `docs/owner/` — オーナーが読む俯瞰。18本

**ファイル名の番号が読む順である。**「いま何があるか → どう書くか → 何を学んだか → どう歩んできたか」で並ぶ。
`README.md` と `journal/` は名前で指されている先が多いので改名せず、順路の両端に置くだけにした。
**欠番は詰めない** — 詰め直すと既存の参照が別の文書を指す。

| No. | 文書 | 答える問い |
|---|---|---|
| — | [README](README.md) | 何ができるアプリか。フォルダの入口 |
| 01 | [source_code_analysis](01_source_code_analysis.md) | いまコードがどうなっているか。最大の文書。`owner/` に出る規模と検証の数字は、ここの §0 だけが持つ |
| 02 | [jvm_test_report](02_jvm_test_report.md) | どういう観点でテストしているか |
| 03 | **本書** | どんな文書があるか |
| 04 | [readme_map](04_readme_map.md) | README がそれぞれ何をしているか |
| 05 | [comments_and_history_practices](05_comments_and_history_practices.md) | コメント・設計書・経緯をどこに置くか |
| 06 | [lessons_summary](06_lessons_summary.md) | 教訓に何が書かれているか |
| 08 | [idea_catalog](08_idea_catalog.md) | Fable は何を足せると考えるか。4象限×10件 |
| 09 | [project_origin](09_project_origin.md) | どこから始まったか。2026-04-30。更新しない |
| 10 | [project_chronology](10_project_chronology.md) | どう歩んできたか。年表 |
| — | [journal/](journal/) | どんな日々だったか。2026-07〜12 |
| — | [design_takeaways](design_takeaways.md) | 外部のデザイン壁打ちから、規約の内側に収まる装飾と手触りをどう持ち帰るか。**持ち帰り切ったら役目が終わる帳なので、番号列に入れない** |

`Fable5.1_report/` と `Codex_report/` は git 管理外の評価の報告で、本書の数には入れない。

---

## 10. 検査で守られている範囲

**文書のどこが CI で守られ、どこが人任せか**の対応表。見直しの起点になる。

| 検査 | 何を落とすか | 対象 |
|---|---|---|
| `DesignDocStateNameTest` | 消した型・値の名前を現役のように書いている | `dev/features/` `dev/system/` |
| `SourceDocSyncTest` | 状態欄が正本の一覧に無い。KDocの相対リンクが切れている。文書がソースを行番号で指している | `dev/` とソース |
| `SchemaVersionDocsTest` | 文書の「現行スキーマ版」がコードの定数と違う | 痕跡系3本 |
| `DocReferenceTest` | 恒久文書が `_wip/` の項目IDを指している。文書が指す節が無い。最終検証が実在しないコミットを指す | `dev/` `review/` の恒久文書 |
| `UiCopyScanTest`・`UiCopyWordTest` | 画面の文に内部の数字や指示の口調が戻っている。ボタンの語の組が違う | ソース。規則は `ui_copy` |
| `WipIssueReferenceTest` | 台帳から消したIDを他が参照している。コードが課題IDを参照している | `_wip/` と `app/src/` |
| `ReviewFindingsLedgerTest` | レビュー指摘が受付簿に無い。処遇が空。本文が2本ある | `review/` |
| `DeviceValidationDocsTest` | 実機ケースのIDが重複している。簡易版が実在しないケースを指す | `review/device_validation/` |
| `DeviceProbeResidueTest` | 使い捨ての一時テストが残っている | `app/src/androidTest/` |
| `ProjectSkillShapeTest` | Skill が読み込めない形をしている。Skill の中のリンクが切れている。CLAUDE.md とハーネスの正本が名指す Skill が無い | `.claude/skills/` と `CLAUDE.md` |
| `SourceCommentShapeTest` | KDocが2つ続いて宙に浮いている。本番コメントに日付やレビューの指摘番号がある | `app/src/` 3ソースセット |
| `BackupExclusionTest` | 端末に残す置き場がバックアップ除外に載っていない | `res/xml/` とソース |
| `verify<Variant>ManifestPermissions`（Gradle） | マージ後マニフェストの権限が期待集合と違う | ビルド出力。CI は release も名指しで呼ぶ |

**守られていないもの:**

- **`docs/owner/` 全体。** 意図的。古びてよいと決めた文書が CI で無関係な変更を止めないため
- **文書の様式。** 行数・見出し・書かれた件数。崩れても読めば分かるので、検査から外した
- **教訓42件。** 検査を持たない。規約ではなく参考として扱う
- **文書の意味の正しさ全般。** 欄が載っているかは数えられるが、説明が正しいかは読み手が見る
