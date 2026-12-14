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
internal class AccentTones(val accent: Color, val onAccent: Color, val tint: Color, val glass: Color)

internal fun accentTones(accent: AppAccent, darkTheme: Boolean): AccentTones = when (accent) {
    AppAccent.Indigo -> if (darkTheme) DarkIndigo else LightIndigo
    AppAccent.Plum -> if (darkTheme) DarkPlum else LightPlum
}

private val OnDarkAccent = Color(0xFF090E1C)

private val LightIndigo = AccentTones(
    accent = Color(0xFF4D3DFF),
    onAccent = Color.White,
    tint = Color(0xFFDFDDFF),
    glass = Color(0xFF4D3DFF)
)
private val DarkIndigo = AccentTones(
    accent = Color(0xFF9E97FF),
    onAccent = OnDarkAccent,
    tint = Color(0xFF292C4B),
    glass = Color(0xFF4A4480)
)
// 赤へ寄せない。赤は失敗と削除にだけ使うので、寄せるとどの操作も警告に見える（→ docs/dev/system/theme_and_ui_refactor.md 判断3）。
private val LightPlum = AccentTones(
    accent = Color(0xFF8E2F7F),
    onAccent = Color.White,
    tint = Color(0xFFF5DDF1),
    glass = Color(0xFF8E2F7F)
)
private val DarkPlum = AccentTones(
    accent = Color(0xFFE08FD3),
    onAccent = OnDarkAccent,
    tint = Color(0xFF34263F),
    glass = Color(0xFF7A3A6F)
)
