package com.example.newproject.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/**
 * 起動の1枚の地（res/values/colors.xml）は、ノートの画面の地の3色の真ん中と同じ値である。
 * ずれると起動のたびに梟の周りの色が跳ねるのに、地の色を替えた人は XML 側に気づけない。
 */
class SplashGroundTest {

    private val colors = File("src/main/res/values/colors.xml").readText()

    private fun xmlColor(name: String): Color {
        val hex = Regex("""<color name="$name">#([0-9A-Fa-f]{6})</color>""").find(colors)?.groupValues?.get(1)
            ?: error("colors.xml に $name が無い")
        return Color(0xFF000000 or hex.toLong(16))
    }

    private fun middle(stops: List<Color>) = stops[stops.size / 2]

    @Test
    fun `起動の1枚の地は、ノートの画面の地の真ん中の色と同じ`() {
        assertEquals(middle(LightAppColors.readingGroundStops), xmlColor("splash_ground_light"))
        assertEquals(middle(DarkAppColors.readingGroundStops), xmlColor("splash_ground_dark"))
    }
}
