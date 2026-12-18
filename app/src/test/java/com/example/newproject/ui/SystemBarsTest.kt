package com.example.newproject.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 下のシステムバーの記号が地に沈むと、3ボタン操作で戻るボタンが見えなくなる。 */
class SystemBarsTest {

    @Test
    fun `淡い地の画面では濃い記号を出す`() {
        assertTrue(darkNavigationBarIcons(darkTheme = false, route = AppDestination.Note.route))
        // 起動の画面もノートの画面と同じ淡い地を敷く。
        assertTrue(darkNavigationBarIcons(darkTheme = false, route = null))
    }

    @Test
    fun `夜の地の画面ではライトでも明るい記号を出す`() {
        assertFalse(darkNavigationBarIcons(darkTheme = true, route = AppDestination.Note.route))
        assertFalse(darkNavigationBarIcons(darkTheme = false, route = "crystal_list"))
    }
}
