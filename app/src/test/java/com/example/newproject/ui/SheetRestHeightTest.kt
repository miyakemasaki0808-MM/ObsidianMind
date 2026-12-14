package com.example.newproject.ui

import androidx.compose.ui.unit.dp
import com.example.newproject.ui.screen.SHEET_BODY_MIN
import com.example.newproject.ui.screen.SHEET_INPUT_MIN
import com.example.newproject.ui.screen.sheetRestHeight
import org.junit.Assert.assertEquals
import org.junit.Test

/** 余白メモのシートの、広げていないときの高さ。間違うと「置く」がキーボードの裏に残るか、本文が1行も残らない。 */
class SheetRestHeightTest {

    @Test
    fun `書いていなければ領域の半分`() {
        assertEquals(400.dp, sheetRestHeight(container = 800.dp, typing = 0.dp))
    }

    @Test
    fun `書いている間は入力欄と置くボタンが入るまで上げ_半分より低くはしない`() {
        assertEquals(318.dp, sheetRestHeight(container = 519.dp, typing = 318.dp))
        assertEquals(400.dp, sheetRestHeight(container = 800.dp, typing = 318.dp))
    }

    @Test
    fun `上げても本文の数行は残す`() {
        assertEquals(519.dp - SHEET_BODY_MIN, sheetRestHeight(container = 519.dp, typing = 600.dp))
    }

    @Test
    fun `低い窓では本文より入力を優先する`() {
        assertEquals(SHEET_INPUT_MIN, sheetRestHeight(container = 250.dp, typing = 318.dp))
        assertEquals(100.dp, sheetRestHeight(container = 100.dp, typing = 318.dp))
    }
}
