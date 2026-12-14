package com.example.newproject.ui.icon

import androidx.compose.ui.graphics.vector.ImageVector
import org.junit.Assert.assertTrue
import org.junit.Test

class AppIconsTest {
    /** 記号は使うときに初めて組み立てる。線の文字列に知らない命令が混ざると、その記号を出す画面を開いた瞬間に落ちる。 */
    @Test
    fun `どの記号も組み立てられる`() {
        val getters = AppIcons::class.java.methods.filter { it.returnType == ImageVector::class.java }
        assertTrue("記号が1つも見つからない", getters.isNotEmpty())
        getters.forEach { assertTrue(it.name, (it.invoke(AppIcons) as ImageVector).root.size > 0) }
    }
}
