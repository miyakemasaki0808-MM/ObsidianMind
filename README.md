# Vigilith AI

**過去の自分の思考と再会し、もう一段深める、オンデバイスAIの読書相手。**

Obsidian の Vault（`.md` 群）を SAF 経由で読み書きする Android アプリ。
ランダムに引いた過去ノートを読み、気づきを書き留め、次に同じノートと再会したときに読み返す。**AIはすべて端末内の Gemini Nano で動き、
ネットワーク権限を持たない**（→ [ADR-0002](docs/dev/decisions/ADR-0002-on-device-ai-only.md)）。

## 何ができるか

| | |
|---|---|
| **Rediscover** | 過去ノートを偶然引く。アプリの入口であり心臓 |
| **読書痕跡と再会カード** | 読書位置を自動記録し、同じノートを引いた時だけ、前回の読み方と続きの要約をカードで出す |
| **要約・関連ノート・反証の一文** | 開いたノートを要約し、近いノートと、食い違う一文をAIが選ぶ |
| **余白メモと引用** | 読みながら短い言葉を置く。本文の一節を引用として添えられる |
| **蒸留** | AIが重要文を選び、確かめた文だけを太字にする |
| **結晶** | 読んできたノートに共通する筋を1文にまとめ、宝石として展示室に並べる |
| **さがす・目次・リンク** | タイトルかAIで探す。同じフォルダの配下を見渡す。本文のリンクを辿る |
| **冊子** | ランダムに引いた10枚を束ね、紙をめくるように眺める |
| **開いた Fold** | 本文と余白を並べる机と、本文を左右2ページに組む見開き |

機能の全体像は [docs/owner/README.md](docs/owner/README.md) にある。

## 技術

Kotlin / Jetpack Compose / ML Kit GenAI Prompt API（Gemini Nano）。minSdk 26。
Vaultへの書き込みは原則サイドカーに逃がし、**本文は書き換えない**
（例外は蒸留の太字化のみ → [ADR-0004](docs/dev/decisions/ADR-0004-do-not-rewrite-vault-body.md)）。

コード構成・規模の推移は [docs/owner/01_source_code_analysis.md](docs/owner/01_source_code_analysis.md)。

## ビルドと検証

```bash
.claude/gate/gate.sh
```

JVMテスト・スクリプトのテスト・Lint をまとめて流す。`androidTest` を触った場合は、引数に `assembleDebugAndroidTest` を足す。
実機を通すテストの運用は [docs/dev/system/instrumentation_testing.md](docs/dev/system/instrumentation_testing.md)。

## ドキュメント

**入口は [docs/README.md](docs/README.md)。** 分類の軸は「その文書が答える問い」。

| | 答える問い |
|---|---|
| [docs/owner/](docs/owner/) | このアプリは何で、いまどうなっていて、どうやってここまで来たか |
| [docs/dev/](docs/dev/) | いま何が有効な判断で、何を繰り返してはいけないか |
| [docs/review/](docs/review/) | 外から見てどう評価されたか、その指摘はどうなったか、実機でどう確かめるか |
| [docs/_wip/](docs/_wip/) | まだ決まっていないこと（リリース時に捨てる） |

開発規約は [CLAUDE.md](CLAUDE.md)。
