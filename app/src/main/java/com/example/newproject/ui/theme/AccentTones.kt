package com.example.newproject.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.newproject.model.AppAccent

/**
 * アクセント1色の組。**アクセントの色の値を書くのはこのファイルだけ**なので、色を直すときはここだけを直す。
 *
 * - [accent] は文字・記号・塗りに使う1色。[onAccent] は塗りの上の字
 * - [tint] は補助のボタンと選択中の面。上の字は [accent]。地とパネルのどちらに置いても面と分かる濃さにしてある
 * - [glass] は白い字を載せる面（全画面の浮かぶボタンと名前の札）
 *
 * `AppColors.kt` の定数を引かない。あちらが読み込まれるときにここを呼ぶので、引き合うと初期化の順で空になる。
 * 載せる面の上で文字が 4.5:1 を保つことは `AppColorContrastTest` が4つの組すべてで見る。
 */
internal class AccentTones(val accent: Color, val onAccent: Color, val tint: Color, val glass: Color, val folder: FolderTones)

/**
 * 配下だけの目次のフォルダの色（→ docs/dev/features/folder_contents.md §5）。アクセントの色相で、プラムは藍の組の明度と彩度を保って色相だけを回した値。
 *
 * - [front]〜[frontLow] は開いた面（上から下へ）。[tabs] は閉じた耳で、上の字は [onTab]
 * - [pageCorner] は紙の折れ。[iconBack]・[iconFront]・[iconEdge] は見出しの絵の背・手前・縁
 */
internal class FolderTones(
    val front: Color,
    val frontLow: Color,
    val tabs: List<Color>,
    val onTab: Color,
    val pageCorner: Color,
    val iconBack: Color,
    val iconFront: Color,
    val iconEdge: Color
)

internal fun accentTones(accent: AppAccent, darkTheme: Boolean): AccentTones = when (accent) {
    AppAccent.Indigo -> if (darkTheme) DarkIndigo else LightIndigo
    AppAccent.Plum -> if (darkTheme) DarkPlum else LightPlum
}

private val OnDarkAccent = Color(0xFF090E1C)

private val LightIndigo = AccentTones(
    accent = Color(0xFF4D3DFF),
    onAccent = Color.White,
    tint = Color(0xFFDFDDFF),
    glass = Color(0xFF4D3DFF),
    folder = FolderTones(
        front = Color(0xFFD6D2FF),
        frontLow = Color(0xFFC9C4FF),
        tabs = listOf(Color(0xFFB6AFFA), Color(0xFFA9A1F5), Color(0xFF9C93EE)),
        onTab = Color(0xFF1D1566),
        pageCorner = Color(0xFFDFDCF7),
        iconBack = Color(0xFF8F86EC),
        iconFront = Color(0xFFC4BEFF),
        iconEdge = Color(0xFFECEAFF)
    )
)
private val DarkIndigo = AccentTones(
    accent = Color(0xFF9E97FF),
    onAccent = OnDarkAccent,
    tint = Color(0xFF292C4B),
    glass = Color(0xFF4A4480),
    folder = FolderTones(
        front = Color(0xFF3B3674),
        frontLow = Color(0xFF322D65),
        tabs = listOf(Color(0xFF2A2659), Color(0xFF24204E), Color(0xFF1F1B44)),
        onTab = Color(0xFFCFCBFF),
        pageCorner = Color(0xFF2D3660),
        iconBack = Color(0xFF544C9E),
        iconFront = Color(0xFF7D74D6),
        iconEdge = Color(0xFFA49DEE)
    )
)
// 赤へ寄せない。赤は失敗と削除にだけ使うので、寄せるとどの操作も警告に見える（→ docs/dev/system/theme_and_ui_refactor.md 判断3）。
private val LightPlum = AccentTones(
    accent = Color(0xFF8E2F7F),
    onAccent = Color.White,
    tint = Color(0xFFF5DDF1),
    glass = Color(0xFF8E2F7F),
    folder = FolderTones(
        front = Color(0xFFF8C8DF),
        frontLow = Color(0xFFF5B7D6),
        tabs = listOf(Color(0xFFEC9EC7), Color(0xFFE48DBC), Color(0xFFDB7DB2)),
        onTab = Color(0xFF48003C),
        pageCorner = Color(0xFFF4D6E3),
        iconBack = Color(0xFFD46DAB),
        iconFront = Color(0xFFF4AFD2),
        iconEdge = Color(0xFFFDE6F0)
    )
)
private val DarkPlum = AccentTones(
    accent = Color(0xFFE08FD3),
    onAccent = OnDarkAccent,
    tint = Color(0xFF34263F),
    glass = Color(0xFF7A3A6F),
    folder = FolderTones(
        front = Color(0xFF5E2859),
        frontLow = Color(0xFF51214C),
        tabs = listOf(Color(0xFF471A43), Color(0xFF3E163A), Color(0xFF361232)),
        onTab = Color(0xFFF1C1E4),
        pageCorner = Color(0xFF4B2C51),
        iconBack = Color(0xFF823A79),
        iconFront = Color(0xFFB65FA9),
        iconEdge = Color(0xFFD68CC6)
    )
)
