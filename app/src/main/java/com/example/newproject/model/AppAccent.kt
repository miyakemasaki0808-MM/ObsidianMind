package com.example.newproject.model

/**
 * 画面のアクセントの色。オプションで選ぶ。色の値は `ui.theme.accentTones` が持つ。
 * 紙面・冊子の紙・結晶の展示室の色は、どれを選んでも変わらない。
 *
 * [key] は端末に残す値なので、名前を変えても書き換えない。
 */
enum class AppAccent(val key: String) {
    Indigo("indigo"),
    Rose("rose");

    companion object {
        /** 未保存と、読めない値は藍。 */
        fun fromKey(key: String?): AppAccent = entries.firstOrNull { it.key == key } ?: Indigo
    }
}
