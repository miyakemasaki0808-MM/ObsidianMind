package com.example.newproject.ui

import com.example.newproject.ui.component.ReadingHold
import org.junit.Assert.assertNull
import org.junit.Test

// 書く面が重なっている間に読む位置を保つ仕組み（→ features/margin_pane.md §5.5）。
class ReadingHoldTest {

    /** 端末が保存値を持ったままアプリを更新すると、型の違いで読書画面を開けない。 */
    @Test
    fun `形の違う保存値は使わず、今の一覧の位置から始める`() {
        val saver = ReadingHold.saver(port = 7L)
        assertNull(saver.restore(intArrayOf(20, 15)))
        assertNull(saver.restore(longArrayOf(20, 15)))
    }
}
