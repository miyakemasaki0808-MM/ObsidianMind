package com.example.newproject.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.newproject.ui.component.GradientHeader
import com.example.newproject.ui.component.HeaderActions
import com.example.newproject.ui.component.IconPill
import com.example.newproject.ui.component.screenContentPadding
import com.example.newproject.ui.theme.AppTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import com.example.newproject.ui.icon.AppIcons

/** 見出しの題名の行の組み方。 */
@RunWith(AndroidJUnit4::class)
class GradientHeaderTest {

    @get:Rule
    val composeRule = createComposeRule()

    /**
     * **題名とボタンが1行に収まらないときだけ、ボタンを題名の下の行の右へ回す。** 題名は文字を縮めず、1行で置く
     * （大きい文字の左右2列で「Rediscove／r」と割れた → system/theme_and_ui_refactor.md）。
     * 書体で文字の幅が変わるので、広い枠で測った題名とボタンの幅から、ちょうど収まる枠と1dp足りない枠を作って比べる。
     */
    @Test
    fun 題名とボタンが収まらないときだけボタンを下の行へ回し_題名を1行で置く() {
        var columnWidth by mutableStateOf(WIDE_COLUMN)
        var fontScale by mutableStateOf(1f)
        composeRule.setContent {
            val base = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(base.density, fontScale)) {
                AppTheme(darkTheme = false) {
                    Box(modifier = Modifier.requiredSize(width = columnWidth, height = 400.dp).screenContentPadding()) {
                        GradientHeader(
                            title = REDISCOVER,
                            trailing = {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    IconPill(icon = AppIcons.Summary, contentDescription = FIRST_PILL) {}
                                    IconPill(icon = AppIcons.Memo, contentDescription = "余白") {}
                                    IconPill(icon = AppIcons.Fullscreen, contentDescription = LAST_PILL) {}
                                }
                            }
                        )
                    }
                }
            }
        }
        val density = composeRule.density.density
        fun bounds(description: String) = composeRule.onNodeWithContentDescription(description).fetchSemanticsNode().boundsInRoot
        fun title() = composeRule.onNodeWithText(REDISCOVER).fetchSemanticsNode()
        fun titleLayout(): TextLayoutResult {
            val results = mutableListOf<TextLayoutResult>()
            title().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
            return results.single()
        }
        fun show(width: Dp) {
            composeRule.runOnIdle { columnWidth = width }
            composeRule.waitForIdle()
        }

        listOf(1f, 2f).forEach { scale ->
            composeRule.runOnIdle { fontScale = scale }
            show(WIDE_COLUMN)
            val layout = titleLayout()
            assertEquals("広い枠で題名が1行に収まらない（倍率 $scale）", 1, layout.lineCount)
            val titleDp = (layout.getLineRight(0) - layout.getLineLeft(0)) / density
            val pillsDp = (bounds(LAST_PILL).right - bounds(FIRST_PILL).left) / density
            // 題名の行の幅は、枠から左右の余白（20dp ずつ）を引いた幅。ボタンは押せる範囲の縁で測るので、外へ寄せた分だけ広めに要る。
            val fitting = (titleDp + TITLE_GAP + pillsDp + 2 * SCREEN_PADDING + 1f).dp

            show(fitting)
            assertTrue("収まる枠でボタンが題名の行に並ばない（倍率 $scale）", bounds(LAST_PILL).top < title().boundsInRoot.bottom)
            assertEquals("収まる枠で題名が割れた（倍率 $scale）", 1, titleLayout().lineCount)

            show(fitting - 2.dp)
            assertTrue("収まらない枠でボタンが題名の下の行へ回らない（倍率 $scale）", bounds(LAST_PILL).top >= title().boundsInRoot.bottom)
            assertEquals("収まらない枠で題名が割れた（倍率 $scale）", 1, titleLayout().lineCount)
        }
    }

    /** 狭い左列で要約の件数が付くと、最後の全画面のボタンの幅が無くなり、全画面へ入れなくなる。 */
    @Test
    fun 狭い列で件数が付いても_3つのボタンは押せる大きさのまま重ならない() {
        var count by mutableStateOf<String?>(null)
        var fontScale by mutableStateOf(1f)
        composeRule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                AppTheme(darkTheme = false) {
                    Box(modifier = Modifier.requiredSize(width = 144.dp, height = 400.dp)) {
                        GradientHeader(
                            title = REDISCOVER,
                            trailing = {
                                HeaderActions {
                                    IconPill(icon = AppIcons.Summary, label = count, contentDescription = FIRST_PILL) {}
                                    IconPill(icon = AppIcons.Memo, contentDescription = "余白") {}
                                    IconPill(icon = AppIcons.Fullscreen, contentDescription = LAST_PILL) {}
                                }
                            }
                        )
                    }
                }
            }
        }
        for (label in listOf(null, "10/15")) for (scale in listOf(1f, 2f)) {
            composeRule.runOnIdle {
                count = label
                fontScale = scale
            }
            composeRule.waitForIdle()
            val pills = listOf(FIRST_PILL, "余白", LAST_PILL).map { composeRule.onNodeWithContentDescription(it).fetchSemanticsNode().boundsInRoot }
            val least = 48f * composeRule.density.density - 1f
            pills.forEach { assertTrue("件数 $label・文字 $scale 倍でボタンが小さい: $it", it.width >= least && it.height >= least) }
            for (a in pills) for (b in pills) if (a !== b) assertFalse("件数 $label・文字 $scale 倍でボタンが重なる: $a / $b", a.overlaps(b))
        }
    }

    private companion object {
        const val REDISCOVER = "Rediscover"
        const val FIRST_PILL = "要約"
        const val LAST_PILL = "全画面表示"
        val WIDE_COLUMN = 600.dp
        /** 題名とボタンの間（[GradientHeader] の題名の行の間隔）と、画面の左右の余白。 */
        const val TITLE_GAP = 12f
        const val SCREEN_PADDING = 20f
    }
}
