package com.example.newproject.ui

/** 結晶の展示室のルート（`MainActivity` の経路の名前）。テーマに関わらず夜の地を敷く。 */
private const val CRYSTAL_LIST_ROUTE = "crystal_list"

/**
 * 下のシステムバーの記号（ジェスチャーの線と3ボタン）を濃い色で出すか。どの画面も窓の下端まで地か紙を敷くので、その明るさだけで決まる。
 *
 * **OS の明暗の設定は見ない。** アプリのテーマは OS と別に選べるので、OS に任せると、明るい地に白い記号が出て見えなくなる。
 * [route] は今の画面。起動の画面は夜の地なので [opening] で渡す。
 */
internal fun darkNavigationBarIcons(darkTheme: Boolean, route: String?, opening: Boolean = false): Boolean =
    !darkTheme && !opening && route != CRYSTAL_LIST_ROUTE
