"""結晶の展示室の実機検証の一時Vaultを作る（→ crystal_gallery.md・ケースは同じフォルダの crystal_gallery.md）。

使い方: python3 -I crystal_gallery_fixture.py <出力先のフォルダ>
出力先に、分野の違う6本のノート・待機ノートと、`_ReadingTraces/crystals/` の結晶 JSON を作る。
結晶の checksum はアプリの `CrystalJson.checksumOf` と同じ正規形（キー順固定・UTF-8 のバイト長を前置、ビッグエンディアン）で計算する。
"""
import hashlib
import json
import os
import struct
import sys
from datetime import datetime, timedelta, timezone

JST = timezone(timedelta(hours=9))

NOTES = {
    "tech/設計メモ.md": "# 設計メモ\n\nKotlin と Jetpack Compose の画面を、ViewModel と Controller に分けて設計する。\n\n```kotlin\nclass NoteViewModel\n```\n\n状態は StateFlow で1か所に持ち、テストは JVM で書く。\n",
    "diary/日記.md": "# 日記\n\n今日は、決める前に一度書き出して距離を置くと、気持ちが落ち着くと気づいた。\n\n自分が何に迷っていたのかを、夜に振り返った。\n",
    "study/学習ログ.md": "# 学習ログ\n\n資格試験に向けて、過去問を1日20問解く。間違えた問題は翌日に解き直す。\n\n試験日まで残り30日。\n",
    "work/会議の記録.md": "# 会議の記録\n\n定例の会議で、来期の予算と担当の割り振りを決めた。議事録を共有し、次回までの宿題を確認する。\n",
    "hobby/制作ノート.md": "# 制作ノート\n\n水彩で夜の街を描いている。紺の地に、窓の明かりを少しずつ置いていく。\n",
    "life/朝の習慣.md": "# 朝の習慣\n\n起きたら水を一杯飲み、窓を開けて部屋の空気を入れ替える。朝食は7時に取る。\n",
    "待機ノート.md": "# 待機ノート\n\n検証の開始と終了に開くノート。\n",
}

# 根拠に使うノートの組。最後の2つは今の Vault に無いノート（灰色の宝石と、押せない根拠を作る）。
PAIRS = [
    ("tech/設計メモ.md", "diary/日記.md"),
    ("study/学習ログ.md", "tech/設計メモ.md"),
    ("work/会議の記録.md", "life/朝の習慣.md"),
    ("hobby/制作ノート.md", "diary/日記.md"),
    ("tech/設計メモ.md", "study/学習ログ.md"),
    ("life/朝の習慣.md", "study/学習ログ.md"),
    ("diary/日記.md", "hobby/制作ノート.md"),
    ("work/会議の記録.md", "tech/設計メモ.md"),
    ("ghost/消えたノート.md", "ghost/別の端末のノート.md"),
]

SENTENCES = [
    "どちらのノートも、手順を先に決めてから手を動かしたほうが迷いが減ったと書いている。",
    "続けられた工夫は、量を減らすことより、始める時刻を固定することだった。",
    "二つのノートは、記録を残す目的を後で読み返すためと同じ言葉で書いている。",
    "準備に時間をかけた回ほど、終わった後の振り返りが短く済んでいる。",
]

# 2026年11月は9日、10月は31日すべて、9月は5日。新しい順の棚が3つになり、31個の月を含む。
DATES = (
    [(2026, 11, d) for d in (25, 24, 22, 20, 18, 15, 12, 8, 3)]
    + [(2026, 10, d) for d in range(31, 0, -1)]
    + [(2026, 9, d) for d in (28, 21, 14, 7, 1)]
)


# 2026年8月の1分野の結晶4件。今の Vault にあるノート1本と、無いノート1本を根拠にする。
# 分野の分からない根拠は数えないので、端末の判定がどうでも宝石は1色になる（→ reflect_crystal.md 判断11）。
# 上の45件は変えずに足す（すでに判定した結果を条件の変更で失わないため）。
SINGLE_FIELD = [
    ((2026, 8, 25), ("tech/設計メモ.md", "ghost/消えたノート.md")),
    ((2026, 8, 18), ("diary/日記.md", "ghost/別の端末のノート.md")),
    ((2026, 8, 11), ("study/学習ログ.md", "ghost/消えたノート.md")),
    ((2026, 8, 4), ("life/朝の習慣.md", "ghost/別の端末のノート.md")),
]


def sized(value: str) -> bytes:
    data = value.encode("utf-8")
    return struct.pack(">i", len(data)) + data


def checksum(created_at: int, sentence: str, sources: list) -> str:
    buffer = struct.pack(">i", 1) + struct.pack(">q", created_at) + sized(sentence) + struct.pack(">i", len(sources))
    for source in sources:
        buffer += sized(source["vaultRelativePath"]) + sized(source["noteTitle"]) + sized(source["fragment"])
    return hashlib.sha256(buffer).hexdigest()


def title_of(path: str) -> str:
    return os.path.basename(path)


def main(out: str) -> None:
    for path, body in NOTES.items():
        target = os.path.join(out, path)
        os.makedirs(os.path.dirname(target) or out, exist_ok=True)
        with open(target, "w", encoding="utf-8") as f:
            f.write(body)
    crystals = os.path.join(out, "_ReadingTraces", "crystals")
    os.makedirs(crystals, exist_ok=True)
    entries = [(date, PAIRS[i % len(PAIRS)]) for i, date in enumerate(DATES)] + SINGLE_FIELD
    for i, ((y, m, d), pair) in enumerate(entries):
        created_at = int(datetime(y, m, d, 12, 0, tzinfo=JST).timestamp() * 1000)
        sources = [
            {"vaultRelativePath": p, "noteTitle": title_of(p), "fragment": f"{title_of(p).removesuffix('.md')}の要約の断片。"}
            for p in pair
        ]
        sentence = SENTENCES[i % len(SENTENCES)]
        root = {
            "schemaVersion": 1,
            "createdAt": created_at,
            "sentence": sentence,
            "sources": sources,
            "checksum": checksum(created_at, sentence, sources),
        }
        with open(os.path.join(crystals, f"{created_at}.json"), "w", encoding="utf-8") as f:
            json.dump(root, f, ensure_ascii=False, indent=2)


if __name__ == "__main__":
    main(sys.argv[1])
