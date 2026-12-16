package com.example.newproject.ui

import com.example.newproject.ui.vigilith.vigilithOpeningMotion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 起動の画面の順番。梟が最初から居ないと、起動の1枚から切り替わった瞬間に梟が一度消えて見える。 */
class VigilithOpeningMotionTest {

    @Test
    fun `始まりは起動の1枚と同じ見え方で、梟がもう居て名前はまだ無い`() {
        val motion = vigilithOpeningMotion(0f)
        assertEquals(1f, motion.flatGroundAlpha)
        assertEquals(1f, motion.owlAlpha)
        assertEquals(0f, motion.titleAlpha)
    }

    @Test
    fun `地が広がり始めてから名前が出て、中ほどでは地は3色で梟と名前がそろう`() {
        val early = vigilithOpeningMotion(0.10f)
        assertTrue(early.flatGroundAlpha < 1f)
        assertEquals(0f, early.titleAlpha)

        val middle = vigilithOpeningMotion(0.50f)
        assertEquals(0f, middle.flatGroundAlpha)
        assertEquals(1f, middle.owlAlpha)
        assertEquals(1f, middle.titleAlpha)
        assertEquals(0f, middle.titleLiftFraction)
    }

    @Test
    fun `終わりは梟も名前も消えてノートの画面と同じ地だけが残る`() {
        val during = vigilithOpeningMotion(0.87f)
        assertTrue(during.owlAlpha in 0.01f..0.99f)
        assertEquals(during.owlAlpha, during.titleAlpha)

        val end = vigilithOpeningMotion(1f)
        assertEquals(0f, end.flatGroundAlpha)
        assertEquals(0f, end.owlAlpha)
        assertEquals(0f, end.titleAlpha)
    }

    @Test
    fun `梟は退場が始まる0_78まで不透明のままで、途中で消えて出直さない`() {
        for (step in 0..78) {
            assertEquals("進行度 ${step / 100f}", 1f, vigilithOpeningMotion(step / 100f).owlAlpha)
        }
        assertTrue(vigilithOpeningMotion(0.80f).owlAlpha < 1f)
    }

    @Test
    fun `範囲の外は端の値に丸める`() {
        assertEquals(vigilithOpeningMotion(0f), vigilithOpeningMotion(-1f))
        assertEquals(vigilithOpeningMotion(1f), vigilithOpeningMotion(2f))
    }
}
