package com.example.newproject.ui.vigilith

/**
 * 起動の画面の1フレーム分の状態。
 *
 * ComposeやAndroid型を含めない純粋な値にして、区間境界と前後関係をJVMテストできるようにする。
 */
internal data class VigilithOpeningMotion(
    /** 起動の1枚と同じ1色の地の濃さ。消えるにつれて、下のノートの画面と同じ3色の地が出る。 */
    val flatGroundAlpha: Float,
    val owlAlpha: Float,
    val titleAlpha: Float,
    val titleLiftFraction: Float
)

/**
 * 単一のタイムラインから起動の画面を組み立てる。
 *
 * 梟は端末が出す起動の1枚から同じ位置・同じ大きさで居続けるので、**最初から不透明で、動かさない**。
 * 0 で薄くすると、起動の1枚から切り替わった瞬間に梟が一度消える。
 * 順番は「地が1色から3色へ広がる → 名前 → 梟と名前が消えてノートの画面」（→ docs/dev/features/opening_animation.md）。
 */
internal fun vigilithOpeningMotion(timeline: Float): VigilithOpeningMotion {
    val t = timeline.coerceIn(0f, 1f)
    val exit = 1f - t.fractionBetween(0.78f, 0.96f)
    val titleReveal = t.fractionBetween(0.14f, 0.38f)

    return VigilithOpeningMotion(
        flatGroundAlpha = 1f - t.fractionBetween(0f, 0.20f),
        owlAlpha = exit,
        titleAlpha = titleReveal * exit,
        titleLiftFraction = 1f - titleReveal
    )
}

// このファイル内の進捗計算専用。
private fun Float.fractionBetween(start: Float, end: Float): Float =
    ((this - start) / (end - start)).coerceIn(0f, 1f)
