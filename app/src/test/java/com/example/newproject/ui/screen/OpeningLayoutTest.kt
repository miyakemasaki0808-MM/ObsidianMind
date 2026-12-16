package com.example.newproject.ui.screen

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 起動の画面の梟の大きさ。起動の1枚と違う大きさにすると、起動のたびに梟が跳ねる。 */
class OpeningLayoutTest {

    @Test
    fun `ふつうの窓では起動の1枚と同じ大きさに置く`() {
        assertEquals(SplashIconBox, openingOwlBoxSize(maxWidth = 412.dp, maxHeight = 915.dp))
        assertEquals(SplashIconBox, openingOwlBoxSize(maxWidth = 884.dp, maxHeight = 1000.dp))
    }

    @Test
    fun `低い窓では名前が窓の中に入るまで梟を縮める`() {
        val height = 220.dp
        val box = openingOwlBoxSize(maxWidth = 800.dp, maxHeight = height)
        assertTrue(box < SplashIconBox)
        val titleBottom = height / 2 + openingOwlBottomFromCenter(box) + OpeningTitleGap + OpeningTitleRoom
        assertTrue("名前の下端 $titleBottom が窓 $height を超えた", titleBottom <= height + 0.5.dp)
    }
}
