package com.example.newproject.ui

import com.example.newproject.ui.component.RetreatMeter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** タブバーの出入りの判定。戻らないと、ほかのタブへ行けなくなる。 */
class RetreatMeterTest {
    private val meter = RetreatMeter(retreatAfterPx = 32f, returnAfterPx = 24f)

    @Test
    fun `続けて読み進めたら退き 続けて戻したら出る`() {
        assertNull(meter.scrolled(20f, roomAhead = true))
        assertEquals(true, meter.scrolled(12f, roomAhead = true))
        assertNull(meter.scrolled(-10f, roomAhead = true))
        assertEquals(false, meter.scrolled(-14f, roomAhead = true))
    }

    @Test
    fun `向きが替わると数え直す`() {
        meter.scrolled(30f, roomAhead = true)
        meter.scrolled(-2f, roomAhead = true)
        assertNull(meter.scrolled(30f, roomAhead = true))
    }

    /** 続きがほとんど無い所で退かせると、すぐ末尾に着いて出直し、ちらつく。 */
    @Test
    fun `見せる続きが無ければ退かせない`() {
        assertNull(meter.scrolled(50f, roomAhead = false))
        assertEquals(false, meter.scrolled(-24f, roomAhead = false))
    }
}
