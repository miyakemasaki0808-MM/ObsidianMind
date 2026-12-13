package com.example.newproject.ui

import androidx.compose.material3.ButtonColors
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.ui.component.filledButtonColors
import com.example.newproject.ui.theme.AppColorScheme
import com.example.newproject.ui.theme.AppTheme
import com.example.newproject.ui.theme.ButtonPrimary
import com.example.newproject.ui.theme.DarkAppColors
import com.example.newproject.ui.theme.LightAppColors
import com.example.newproject.ui.theme.OnButtonPrimary
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** 塗りボタンの配色が、明暗それぞれの役割の色になること（無効なときは、読める不透明な組）。 */
@RunWith(AndroidJUnit4::class)
class FilledButtonColorsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun ライトの配色() = check(darkTheme = false, LightAppColors)

    @Test
    fun ダークの配色() = check(darkTheme = true, DarkAppColors)

    private fun check(darkTheme: Boolean, scheme: AppColorScheme) {
        lateinit var colors: ButtonColors
        composeRule.setContent { AppTheme(darkTheme = darkTheme) { colors = filledButtonColors(ButtonPrimary, OnButtonPrimary) } }
        composeRule.runOnIdle {
            assertEquals("有効な塗り", scheme.buttonPrimary, colors.containerColor)
            assertEquals("有効な文字", scheme.onButtonPrimary, colors.contentColor)
            assertEquals("無効な塗り", scheme.panelChip, colors.disabledContainerColor)
            assertEquals("無効な文字", scheme.onSurfaceFaint, colors.disabledContentColor)
        }
    }
}
