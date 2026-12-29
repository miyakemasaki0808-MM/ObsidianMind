# 文書の地図と運用ルール

**この文書は「作るための知識」の索引。** プロダクトの俯瞰・技術俯瞰・開発日誌は [owner/](../owner/)、
フォルダ全体の入口は [docs/README.md](../README.md) が持つ。

`docs/` は4つのフォルダへ分けている。**分類の軸は「その文書が答える問い」。**

| フォルダ | 答える問い |
|---|---|
| `owner/` | このアプリは何で、いまどうなっていて、どうやってここまで来たか。**更新はオーナーが指示したときだけ・検査に載せない**（→ [owner/README](../owner/README.md)） |
| `dev/` | いま何が有効な判断で、何を繰り返してはいけないか |
| `review/` | 外から見てどう評価されたか、その指摘はどうなったか、Codexが実機でどう確かめるか |
| `_wip/` | まだ決まっていないこと（**寿命で切ってある**。リリース時にまとめて捨てる） |

> **`owner/` と `dev/` は「コードを読めば再現できるか」で分ける。**
> 現況の解析・規模・データフローは再現できるので `owner/`。
> 「なぜその判断にしたか」「何を試して駄目だったか」はコードに書かれていないので `dev/`。
> **難易度で分けていない** — `owner/` にも技術的な内容が入る。

---

## 0. どの問いをどこが持つか

| 問い | 置き場 | 寿命 |
|---|---|---|
| **何をいつ変えたか** | [change_history.md](change_history.md)（**1文100字以内の索引**） | 累積（消さない） |
| **なぜそうしたか（現在有効な判断）** | [features/](features/)（機能）・[system/](system/)（基盤） | 判断ごとに1本。**現在形で書く** |
| **なぜその重大判断をしたか** | [decisions/](decisions/)（ADR。**30行以内**） | 覆りにくいものだけ |
| **どうやってそこへ至ったか** | [owner/journal/](../owner/journal/) | 当時の記録。古くなってよい |
| **いまコードがどうなっているか** | [owner/01_source_code_analysis.md](../owner/01_source_code_analysis.md) | 測定日つきスナップショット |
| **同じ失敗を繰り返さないために** | [lessons.md](lessons.md)（索引）＋ [lessons/](lessons/)（カード） | 累積（**IDは永久の住所**。振り直さない） |
| **開発の仕組みが何を機械で守っているか** | [harness/](harness/README.md)（実験の記録は [experiments/](harness/experiments/README.md)） | 正本は仕組みを変えたときに直し、**現在形で書く**。実験の記録は1本ずつ足す（累積） |
| **外部からの評価と指摘の追跡** | [review/](../review/README.md) | 転記まで最大1本＋未解決の受付簿 |
| **Codexが実機でどう検証するか** | [review/device_validation/](../review/device_validation/) | 共通手順＋機能別ケース（結果は持たない） |
| **まだ決まっていないこと** | [_wip/](../_wip/) | **実機検証まで終わったら削除する** |

補助として、出発点の記録 [09_project_origin.md](../owner/09_project_origin.md) がある。

> **設計書と日誌の線引き（2026-08-10 に整理）。**
> 設計書には**現在有効な判断とその理由・契約・受理条件・意図的にやらないこと**だけを置く。
> 「実機確認1巡目・2巡目…」「段階1完了」「当時の未実装状況」は日誌へ移した。
> **同じ事件を設計書・日誌・change_history へ3回とも長文で書かない。**

---

## 1. 恒久記録（`owner/` `dev/` `review/`）

| 文書 | 役割 | 更新契機 |
|---|---|---|
| [change_history.md](change_history.md) | 変更の履歴（新しい順） | **まとまった変更1つにつき1行追記** |
| [review/](../review/) | 転記までの外部レビュー本文（最大1本・未追跡）、未解決指摘の受付簿、Codex実機検証の恒久手順 | レビュー更新時。機能契約・実機ケースを変更したときは `device_validation/` も同時更新 |
| [lessons.md](lessons.md) | **教訓の索引**（ID／一文／いつ当てるか／**検査の有無**）。長い教訓は [lessons/](lessons/) にカードとして1件1ファイル。**最大番号は書かない**（L1以降） | 同じ形の失敗を2度したとき。1度目は検査を同時に置けるときだけ（→ [lessons.md](lessons.md) の追加の条件） |
| [harness/](harness/README.md) | 開発の仕組み（コミット前のゲート・Skill の置き場・レビューの往復）の正本と、実験の記録 | 仕組みを足す・変えるとき。実験を1つ終えたとき |
| [09_project_origin.md](../owner/09_project_origin.md) | 2026-04-30 の第一歩の報告書 | 更新しない（起点の記録） |

> **解析書と総評の違い:** 解析書は「事実の網羅」、総評は「ある時点の採点」。

---

## 2. 設計文書（`dev/features/` `dev/system/` `dev/decisions/`）

**種別で3つに分けている（2026-08-11）。** かつては `dev/design/` 1つに全部を置いていたが、
**24本中11本が `## 判断N` 形式＝ADRの形**で、機能仕様・基盤設計・重大判断が同居していた。
同じ場所に混ぜると役割が曖昧になるので、**答える問いで割った。**

| フォルダ | 答える問い | 書かないこと |
|---|---|---|
| [features/](features/) | この機能で**何ができて、どう実現しているか** | 横断的な基盤の話 |
| [system/](system/) | 全機能に効く**責務・保証・不変条件・利用者** | ユーザーフロー |
| [decisions/](decisions/) | **なぜその重大判断をしたか**（文脈・決定・帰結） | 設計の詳細（正本は上2つ） |

> **ADRに設計の写しを置かない。** `decisions/` は「なぜ」の索引で、**詳細の正本は必ず
> `features/` か `system/` 側**。正本が2つに割れると、どちらかが必ず古くなる。
> **機能追加のたびにADRを作らない** — 覆りにくく、後から「なぜ？」となる判断だけ。

> **状態はここに書かない。** かつて「実装済み／未着手」の列を持っていたが、
> **正本（各文書の `**状態:**` 行）と二重管理になり、実際に古くなった**
> （画像表示は実装・実機確認まで終わっているのに、ここだけ「実装未着手」が残っていた）。
> **本書は索引に徹し、状態は各文書の冒頭が持つ。**

### 機能（`features/`）

**内訳は機能仕様と、参照シート1本。**

- **機能仕様**は [`_template.md`](features/_template.md) の12節に揃っている。
  埋まっていない節は空欄ではなく `> **未確認:**` か `> **該当なし:**` で理由を書く
- **参照シート1本**（[character_vigilith](features/character_vigilith.md)）は12節に従わない。
  造形・世界観・作画基準であってフローも状態も持たないため。
  同種の資料（ブランドガイド・文体規定など）が2〜3本に増えたら `reference/` へ独立させる合図


| 文書 | 対象 |
|---|---|
| [rediscover.md](features/rediscover.md) | **Rediscover（ランダム表示）。アプリの入口であり心臓** |
| [note_summary.md](features/note_summary.md) | ノート要約（主軸のAI機能・自動起動） |
| [ai_picker.md](features/ai_picker.md) | Explore（タイトル検索・AIピッカー・履歴） |
| [related_notes_ai.md](features/related_notes_ai.md) | 関連ノートAI推薦 |
| [section_ai_chat.md](features/section_ai_chat.md) | 部分要約（今読んでいる節の要約シート） |
| [reflect_distill.md](features/reflect_distill.md) | 蒸留（Distill） |
| [reflect_reading_trace.md](features/reflect_reading_trace.md) | ReadingTrace（読書痕跡・サイドカー） |
| [reflect_margin_memo.md](features/reflect_margin_memo.md) | 余白メモ（**AIを呼ばない唯一のReflect機能**） |
| [reflect_crystal.md](features/reflect_crystal.md) | 結晶（読んできたノートの要約から共通する筋を1文にして Vault に溜める） |
| [crystal_gallery.md](features/crystal_gallery.md) | 結晶の展示室（区切り1〜3を実装） — 結晶の一覧をテーマに関わらず夜の陳列にし、✨タブの結晶の入口に結晶の絵を置き、できた瞬間を一度だけ見せる |
| [note_fullscreen.md](features/note_fullscreen.md) | 全画面ノート（独立ルート化） |
| [note_image_rendering.md](features/note_image_rendering.md) | ノート内画像の表示（パス解決・復号・描画） |
| [dark_mode.md](features/dark_mode.md) | ダークモード |
| [note_age_paper.md](features/note_age_paper.md) | ノートの年代を紙の地色で伝える |
| [opening_animation.md](features/opening_animation.md) | 起動OPアニメーション |
| [character_vigilith.md](features/character_vigilith.md) | **参照シート（12節の例外）。** キャラクターの造形・世界観・作画基準 |
| [booklet_mode.md](features/booklet_mode.md) | 冊子モード（10枚束ねて捲る） |
| [reading_trace_backup.md](features/reading_trace_backup.md) | 読書痕跡の退避と復元（エクスポート／インポート） |
| [reunion_card.md](features/reunion_card.md) | 再会カードに何を出すか（枠の排他・種別・優先順位、前後の要約と続きから読む） |
| [margin_pane.md](features/margin_pane.md) | この部分 — 余白のペインとシート。開いた Fold で本文の隣に今の節の余白メモ・前回の跡・部分要約を置き、関連ノートを右で並べ読みする |
| [note_field_color.md](features/note_field_color.md) | 冊子の分野色（AIが分野を判定し、紙の地色で伝える） |
| [note_links.md](features/note_links.md) | ノート内のリンクを押して開く（開いた Fold では補助の面、スマホでは今のノート。見出しへ送る） |
| [note_return.md](features/note_return.md) | 読んでいた所へ戻る — 戻る操作で1つ前のノートの読んでいた所へ戻り、端末がアプリを終わらせた後も同じ所から始める |
| [folder_contents.md](features/folder_contents.md) | 配下だけの目次 — 今のノートと同じフォルダの配下だけを、フォルダを開いて中の紙を見渡す形で出し、紙を押して移る |
| [desk_foundation.md](features/desk_foundation.md) | 机の土台 — 右（補助の面）のノートの中のリンクを右のまま辿り、Fold を閉じても並べ読みを保って開き直すと戻す |
| [note_spread.md](features/note_spread.md) | 本文の見開き — 開いた Fold の本の形で、左のレールの見開きのタブを選ぶと本文を左右2ページに組み、横に払ってめくる |
| [margin_quote.md](features/margin_quote.md) | 面を越える引用 — 本文の一節を選択メニューか机の札で余白メモへ移し、引用つきのメモにする。引用の無いメモも書いた頃に読んでいた位置を控える |
| [desk_memory.md](features/desk_memory.md) | 机の記憶 — 机で右に並べて読んだ相手を訪問の痕跡に1件控え、次の再会で名前を添え、開いた Fold ではその名前を押して開き直す |
| [rebuttal_sentence.md](features/rebuttal_sentence.md) | 反証の一文（関連ノートの本文から、今のノートと食い違う1文をAIが選んで原文のまま出す） |
| [backlinks.md](features/backlinks.md) | このノートのバックナンバー — 今のノートへリンクしているのに久しく読んでいないノートを、リンクを含む1文つきで余白ペインと関連タブに出す（再会の入口） |
| [note_typesetting.md](features/note_typesetting.md) | 読む面の組版の型 — 本文をプレートに組み、ノートの型（技術書・読書ノート・標準）で中の組み方を変える。型は本文から表示の前に決める |

### 基盤（`system/`）

| 文書 | 対象 |
|---|---|
| [architecture.md](system/architecture.md) | ViewModel分割・状態管理・並行処理の規約 |
| [saf_boundary_gateway.md](system/saf_boundary_gateway.md) | SAF境界の gateway 化（`Uri` の不透明化） |
| [ai_input_excerpt.md](system/ai_input_excerpt.md) | AI入力（**抜粋経路5本**へ渡す本文の作り方＋**完成プロンプト10本**を閉じる上限） |
| [ai_quality_measurement.md](system/ai_quality_measurement.md) | AI出力の採点（要約が原文のどこを落としたか）。**測っていないものが多いので、使う前に読む** |
| [background_ai_ux.md](system/background_ai_ux.md) | AI生成の待ち時間と結果通知 |
| [markdown_rendering.md](system/markdown_rendering.md) | Markdown解析の準拠先とリスト構造 |
| [tab_navigation.md](system/tab_navigation.md) | 画面構成・ナビゲーション（Plan C） |
| [operations.md](system/operations.md) | **操作の一覧** — どの画面で何をすると何が起きるか（スマホ・開いた Fold・全画面の違い）。**操作を足す・変える前に見る** |
| [ui_design_principles.md](system/ui_design_principles.md) | **UIデザインの指針（国際規約＋好み）。見た目に触る前に読む** |
| [ui_copy.md](system/ui_copy.md) | **UI の文言の書き方**（状態を言い直さない・内部の数字を出さない・語の組・ブランドの語）。**画面の文を足す・直す前に読む** |
| [fold_experience.md](system/fold_experience.md) | **Fold の机**（面を役割で呼ぶ・今のノートは主の面の1つ・4つの契約・姿勢の割り当て）。Fold だけの体験を足す前に読む |
| [bearing_channels.md](system/bearing_channels.md) | **佇まいのチャネル割り当て**（色＝年代／形＝面の役割／位置＝分類…）。装飾を足す前に読む |
| [theme_and_ui_refactor.md](system/theme_and_ui_refactor.md) | テーマ基盤とUI構造のリファクタ（R-1〜R-4）と判断1〜8 |
| [instrumentation_testing.md](system/instrumentation_testing.md) | 実端末を通すテストの段階分け・実物SAFの作り方・実行の運用 |
| [dependency_policy.md](system/dependency_policy.md) | 依存更新の方針とLint更新系チェックの扱い |
| [knowledge_index.md](system/knowledge_index.md) | **知識索引** — Vault から作り直せる派生物を端末内の DB に持つ。DB を正にしない・走査に合わせて直す・今の Vault の分だけ |

### 重大判断（`decisions/`）

[decisions/README.md](decisions/README.md) が一覧を持つ。

---

---

## 3. 未確定（`_wip/`）

**ここにある内容は「まだ終わっていない」ことを意味する。** 解消した項目はこのフォルダから削除する（記録は §1 の恒久記録に残る）。

> **`_wip/` はリリース時点で中身をまとめて廃棄する一時置き場**（ファイル数は増減する）。そのため
> **恒久文書から `_wip/` の項目IDへ依存しない** — `SYNC-2` のような番号を設計書や記録から参照すると、
> 廃棄した瞬間に意味が消える。課題に触れるときは、リンクや項目番号ではなく**内容そのものを書く**
> （例: `**未解決:** current_issues 3-14` ではなく `**未解決:** instrumentation テストの構成が未定義`）。
> この向きを守っている限り、`_wip/` はいつ捨てても、中の番号をいつ振り直しても、恒久文書は壊れない。
>
> **入口・索引はフォルダとして案内してよい**（`docs/README.md`・本書・`review/README.md`）。
> 廃棄時に索引ごと直せばよく、項目IDに依存していないため壊れ方が局所で済む。
> **禁じているのは「番号への依存」であって「存在への言及」ではない。**
>
> **例外は [`review/2026-*.md`](../review/README.md) の最新レビューのみ。**
> レビュアーが書くスナップショットなので、残している間はこちらから手を入れない。
> 転記と指摘の受付の後に本文を削除する（オーナーの受理は待たない）。新しいレビューの受付時も前の本文の転記を済ませてから削除する。**本文はコミットしない**ので履歴にも残らない。
> 指摘の存在と処遇は [`review/findings.md`](../review/findings.md) が引き受ける。
> `_wip/` 廃棄時にリンク切れが残るが、当時の記録なので許容する。
> **`review/` の他のファイル（`README.md`・`review_template.md`・`findings.md`）は
> こちらが持つので、通常どおり更新する。**

| 文書 | 役割 |
|---|---|
| [current_issues.md](../_wip/current_issues.md) | 課題台帳。**「いま何が壊れているか」だけ**を持ち、順序は書かない。未対応のものだけを残し、**実機検証まで終わったら削除する**（実装完了では消さない）。IDはカテゴリ記号（TEST-1・AI-1 など） |
| [roadmap.md](../_wip/roadmap.md) | Now / Next / Later。日付を切らず優先度と成熟度で3段。**使い捨て**（完了項目は取り消し線を残さず削除する） |
| [feature_ideas.md](../_wip/feature_ideas.md) | 未実装の採用候補（使い捨て。実装済み・却下は残さない） |
| [fable51_triage.md](../_wip/fable51_triage.md) | Fable 5.1 の課題候補の処遇（今回限りの特別枠。処遇が決まり切ったら消す） |
| [cloud_teacher.md](../_wip/cloud_teacher.md) | クラウドAIの先生の構想。`feature_ideas.md` の1項目の詳細を、長さのために分けたもの |
| [ios_style_ui_mock_plan.md](../_wip/ios_style_ui_mock_plan.md) | 外殻の刷新の計画とオーナーの決定。[分析](../_wip/ios_style_ui_analysis_report.md)と[比較モック](../_wip/ios_style_ui_mock.html)が付く。刷新の残りが片付いたら3つとも消す |
| `plan_*.md` | **特定作業の実装計画**（使い捨て。着手して終わったら削除する）。必要なときだけ置く |

---

## 4. 運用ルール

1. **まとまった変更1つにつき** [change_history.md](change_history.md) へ1行追記する。設計判断や試行錯誤があった変更だけ `features/` か `system/` に対応文書を作成／追記し、履歴表からリンクする。
2. **解析書・総評で「問題」と書いたものは、必ず [_wip/current_issues.md](../_wip/current_issues.md) に起票する。** 書いただけでは追跡されない。
   ただし**起票先へのリンクや番号は恒久文書側に残さない**（§3 の一方通行ルール）。恒久文書には問題の内容だけを書く。
3. **`_wip/` の項目は実機検証まで終わったら削除する。** 実装完了では消さない（検証待ちが消えると誰も確認しなくなる）。残すと未対応の課題が埋もれる。
4. **修正の主張は、修正コードを別の目で読むまで確定させない。** 方針が正しいと文書とコミットメッセージだけ通ってしまう（→ [L26](lessons/L26.md)・[L34](lessons/L34.md)）。
5. **`features/` `system/` の各文書には `**状態:**` 行を置く。** 実装済みか構想段階かが本文を読まずに分かるようにする。
   **1行で今の状態だけを書く**（様式は [`_template.md`](features/_template.md)）。
6. **機能を廃止したら、その設計書は消す。** やめた理由は、残る正本に数行で書く（例: [section_ai_chat](features/section_ai_chat.md) 判断3）。
   **今の仕様書には、撤去した機能の注記を残さない** — 「撤去した」は今の状態の1文へ書き直す。
   いつ何をやめたかは [change_history](change_history.md)・[開発日誌](../owner/journal/)・年表・コミットが持ち、設計書の全文は git 履歴に残る。

> 各文書の内部ルール（課題番号の扱いなど）はその文書の冒頭が持つ。ここには集約しない。

---

## 5. 目的別の入口

| したいこと | 読む順 |
|---|---|
| プロジェクトを初めて把握する | [owner/01_source_code_analysis.md](../owner/01_source_code_analysis.md) §1〜§4 → [system/architecture.md](system/architecture.md) |
| 次に何を作るか決める | [_wip/roadmap.md](../_wip/roadmap.md) → [_wip/current_issues.md](../_wip/current_issues.md) → [_wip/feature_ideas.md](../_wip/feature_ideas.md) |
| 品質改善に着手する | [レビュー一覧](../review/README.md) → [_wip/current_issues.md](../_wip/current_issues.md) |
| Codexが実機検証する | [指示文](../review/device_validation/codex_run.md) → [共通手順](../review/device_validation/README.md) → 対象機能のケース → 該当する `features/` / `system/` の正本 |
| 既存コードを触る前に背景を知る | 下の逆引き表 → 該当する `features/` か `system/` |
| バグを踏んだ | [lessons.md](lessons.md) の索引 →（AI混入バグなら）[L34](lessons/L34.md) で型を判定 |

### 通しで読む — 設計思想を掴む順

**`features/` `system/` に読む順は無い。** 普段はコードから下の逆引き表で引く。
**ここは例外で、「どんな考え方で作られたアプリか」を通しで掴みたいときの順路**である。

**11本。** これで全部ではなく、**残りはこの土台の上に乗る**ので、
必要になったとき逆引きで引けば読める。

| | 文書 | なぜこの位置か |
|---:|---|---|
| 1 | [system/architecture](system/architecture.md) | 構造・状態の所有・並行処理。**他の全部がこの上に乗る** |
| 2 | [system/saf_boundary_gateway](system/saf_boundary_gateway.md) | Vault との境界。**なぜ層を Android 非依存に保つのか** |
| 3 | [system/ai_input_excerpt](system/ai_input_excerpt.md) | AIへ何を渡すか。全AI機能の入口が共有する |
| 4 | [system/background_ai_ux](system/background_ai_ux.md) | 待ち時間と失敗をどう見せるか。**機能を分ける軸がここにある** |
| 5 | [system/ui_design_principles](system/ui_design_principles.md) | 見た目の土台。コントラストとタッチtarget |
| 6 | [system/bearing_channels](system/bearing_channels.md) | 色・形・動きの持ち主。**装飾を足す前に必ず通る** |
| 7 | [features/rediscover](features/rediscover.md) | 入口であり心臓。ここからループが始まる |
| 8 | [features/reflect_reading_trace](features/reflect_reading_trace.md) | 痕跡の記録と再会。ループのもう半分 |
| 9 | [features/reunion_card](features/reunion_card.md) | 再会したとき何を1件出すか。枠の排他 |
| 10 | [features/note_summary](features/note_summary.md) | 主軸のAI。保存と待たせ方の実例 |
| 11 | [features/reflect_distill](features/reflect_distill.md) | **唯一ノート本文を書き換える**。安全設計の密度が最も高い |

**1〜6が先なのは、7以降がそこで決めた規約を前提に書かれているから。** 逆順で読むと、
機能ごとに同じ規約の説明を読み直すことになる。

**`decisions/` は通読しない。** 覆りにくい重大判断だけを置いた「なぜ」の索引で、
上の11本から `→ ADR-000N` で辿り着く。**`lessons/` も通読しない** —
[索引](lessons.md)の「いつ当てるか」列を引き、該当したカードだけを読む（→ CLAUDE.md）。

### パッケージ → 先に読む設計書（逆引き）

`features/` `system/` はパッケージ単位に分かれていないので、コードから引くときはこの表を使う。

| 触るパッケージ | 先に読む |
|---|---|
| `NoteViewModel.kt` / `controller/NoteSessionCoordinator.kt` / `model/NoteUiStateStore.kt` | [architecture](system/architecture.md) → 該当機能の設計書 |
| `controller/` | [architecture](system/architecture.md) → 該当機能の設計書 |
| `controller/NoteDwellGate.kt`・自動で走るAI生成を始める時点 | [background_ai_ux](system/background_ai_ux.md) §7（留まってから生成する規則・待たせないもの） |
| `ai/PromptBuilder.kt` | [ai_input_excerpt](system/ai_input_excerpt.md) → 該当機能の設計書 |
| `ai/` | [background_ai_ux](system/background_ai_ux.md) → [reflect_distill](features/reflect_distill.md) / [related_notes_ai](features/related_notes_ai.md) |
| `domain/NoteExcerptBuilder.kt` / `model/NoteExcerptLimits.kt` / `model/PromptLimits.kt` / `ai/PromptBudget.kt` | [ai_input_excerpt](system/ai_input_excerpt.md) |
| `debug/testing/`（要約の採点器・抜粋の変種・実機の計画）/ `androidTest/assets/ai_corpus/` | [ai_quality_measurement](system/ai_quality_measurement.md) |
| `domain/markdown/` / `ui/markdown/` | [markdown_rendering](system/markdown_rendering.md) → [ai_input_excerpt](system/ai_input_excerpt.md)（同じパーサがAI入力にも効くため） |
| `domain/NoteLinks.kt`・`ui/markdown/NoteLinkTaps.kt`・`ui/screen/NoteLinkActions.kt`・`ui/screen/NoteStart.kt`・本文のリンク | [note_links](features/note_links.md)（押せる記法・引き方・開く面・長押しの見張り） → [markdown_rendering](system/markdown_rendering.md)。戻る操作と開き直しの復元（`ui/screen/NoteReturn.kt`）は [note_return](features/note_return.md) |
| `domain/FolderContents.kt`・`ui/screen/FolderContentsPane.kt`・「目次へ戻る」を押した先 | [folder_contents](features/folder_contents.md)（まとまりの決め方・補助の面の譲り合い） → [note_links](features/note_links.md) |
| `ui/markdown/` の画像・画像索引・復号 | [note_image_rendering](features/note_image_rendering.md) → [markdown_rendering](system/markdown_rendering.md) |
| `domain/` | [related_notes_ai](features/related_notes_ai.md) / [reflect_distill](features/reflect_distill.md) |
| `data/` | [reflect_reading_trace](features/reflect_reading_trace.md)（サイドカー）/ [reflect_distill](features/reflect_distill.md)（原子性・復旧） |
| `data/ReadingTraceJson.kt`・スキーマ版と checksum の正規形・端末内の控え（`data/DeviceFolder.kt`・`data/HeldMemoStore.kt`） | [reflect_reading_trace](features/reflect_reading_trace.md) → **[reflect_margin_memo](features/reflect_margin_memo.md) 判断6（欄を落とすときの作法）・判断12（まだ書けていないメモの控え）** |
| `data/FileSummaryCache.kt` / `domain/SummaryCache.kt` | [note_summary](features/note_summary.md) 判断6・判断7（鍵・置き場・上限） |
| `androidTest/` | [instrumentation_testing](system/instrumentation_testing.md)（何をここへ置くかの基準） |
| `model/NoteUiState.kt` / `model/state/` | [architecture](system/architecture.md) / [tab_navigation](system/tab_navigation.md) |
| `model/` の共有データ型 | [architecture](system/architecture.md) → 該当機能の設計書 |
| `ui/theme/`・見た目に触る変更全般 | **[ui_design_principles](system/ui_design_principles.md)（先に読む）** → [theme_and_ui_refactor](system/theme_and_ui_refactor.md) → [dark_mode](features/dark_mode.md) |
| **押す・払う・戻るの動きと、入口のボタンを足す・変える** | **[operations](system/operations.md)（同じ操作がほかの画面で何をしているか）** → 該当機能の設計書 |
| **画面に出す文を足す・直す**（見出し・副題・ボタン・注記・確認・失敗の文） | **[ui_copy](system/ui_copy.md)** → Vigilith が話す文は [character_vigilith](features/character_vigilith.md) §5 |
| **情報を色・形・動きで伝える変更**（装飾を足す・分類を見せる・演出を足す） | **[bearing_channels](system/bearing_channels.md)（どのチャネルが何を意味するか）** → [ui_design_principles](system/ui_design_principles.md) |
| `ui/theme/` の `panel` 系トークン・読書画面の地色 | [ui_design_principles](system/ui_design_principles.md) → [note_age_paper](features/note_age_paper.md)・[note_typesetting](features/note_typesetting.md) §5.4（ダークの夜の紺） |
| `ui/markdown/MarkdownBodyStyle.kt`・本文の書式・読む面のプレート・ノートの型 | **[note_typesetting](features/note_typesetting.md)（書式は1か所・型は本文から表示の前に）** → [note_spread](features/note_spread.md) 判断8（描画と計測が同じ書式を読む） |
| `ui/vigilith/` | [character_vigilith](features/character_vigilith.md) → [opening_animation](features/opening_animation.md)（残っているのは起動OPの動きだけ） |
| `controller/CrystalController.kt`・`data/Crystal*.kt`・`ui/screen/Crystal*.kt` | [reflect_crystal](features/reflect_crystal.md)（試す条件・生成と保存の寿命・再会カードとの順序）→ 見え方は [crystal_gallery](features/crystal_gallery.md)（夜の地・切り子・常時の動き・できた瞬間） |
| `controller/RebuttalController.kt`・`domain/Rebuttal*.kt`・`ui/screen/RelatedTab.kt` の反証の枠 | [rebuttal_sentence](features/rebuttal_sentence.md)（候補の列挙と順位付け・関連ノートの完了からの起動・置き場） |
| `ui/screen/ReaderLayout.kt`・`ui/screen/ReaderFoldState.kt`・Fold だけの表示と操作・補助の面 | **[fold_experience](system/fold_experience.md)（不変条件・契約・姿勢の割り当て）** → [margin_pane](features/margin_pane.md)・[desk_foundation](features/desk_foundation.md)（右で辿る・窓が変わっても並べ読みを保つ）・[note_spread](features/note_spread.md)（本の形の見開きと、レールの見開きのタブ）・[margin_quote](features/margin_quote.md)（本文の一節を札で余白へ運ぶ） |
| `controller/SideReadingController.kt`・`controller/MarginMemoController.kt`・`controller/KeptMarginMemoDrafts.kt`・`ui/screen/Margin*.kt`・`ui/screen/SideReadingPane.kt` | [margin_pane](features/margin_pane.md)（並べ方の判定・書きかけと送信の照合・並べ読み）・[margin_quote](features/margin_quote.md)（引用・書いた段落の控えと照合） |
| `ui/component/ReadingTraceCard.kt`・再会カードのAI枠 | **[reunion_card](features/reunion_card.md)（枠の排他・種別・優先順位）** → [reflect_reading_trace](features/reflect_reading_trace.md)・[desk_memory](features/desk_memory.md)（枠の外の名前の行と、押せる名前） |
| `ui/screen/` | [tab_navigation](system/tab_navigation.md) / [note_fullscreen](features/note_fullscreen.md) / [section_ai_chat](features/section_ai_chat.md)。ノート画面の並べ方（`ReaderLayout.kt`・低い横画面の2列）は [rediscover](features/rediscover.md) 判断6 |
| `app/build.gradle.kts` の依存宣言・`gradle/wrapper`・`AndroidManifest.xml` の権限 | [dependency_policy](system/dependency_policy.md) |
| `data/KnowledgeIndex*.kt`・`data/RoomKnowledgeIndexStore.kt`・`controller/KnowledgeIndexController.kt`・`domain/KnowledgeIndex*.kt`・端末内の DB（Room）・バックリンク（`controller/BacklinksController.kt`・`domain/Backlinks.kt`・`ui/screen/BacklinksSection.kt`） | **[knowledge_index](system/knowledge_index.md)（DB に置いてよいもの・寿命）** → [backlinks](features/backlinks.md) |
| `data/SafDocuments.kt` / `data/VaultBrowser.kt` / `model` の参照型 | [saf_boundary_gateway](system/saf_boundary_gateway.md) → [architecture](system/architecture.md) |
