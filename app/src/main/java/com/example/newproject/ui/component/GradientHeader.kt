package com.example.newproject.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.newproject.ui.theme.GradientHeaderScrim
import com.example.newproject.ui.theme.OnGradientHeaderSubtitle
import com.example.newproject.ui.theme.OnGradientHeaderTitle
import com.example.newproject.ui.theme.OnSurface
import com.example.newproject.ui.theme.OnSurfaceMuted

/**
 * 画面見出し。左揃えの大きい題名と、要る画面だけ1行の副題を、地に直に置く（→ docs/dev/system/theme_and_ui_refactor.md 判断5）。
 *
 * **[leading]・[trailing] は題名の行にだけ並べ、副題はその下に全幅で通す。** 題名と副題の列の横に並べると、
 * ボタンの幅だけ副題が細い列へ押し込まれて折り返す。題名とボタンが1行に収まらないときだけ、[trailing] を題名の下の行へ回す（→ [HeaderTitleRow]）。
 * 題名の行は丸ボタンの高さ（[ICON_PILL_TOUCH_SIZE]）を最初から持つので、ボタンの有無で見出しの高さは変わらない。
 *
 * **[haze] は冊子だけが立てる。** 冊子の地は濃い色の流れで、そのままでは文字が基準を割るので、ライトでは白く霞ませた帯を文字の後ろに敷く
 * （ダークは敷かなくても読める）。帯は画面の端まで抜くので、立てる画面は [screenContentPadding] で余白を取る。
 */
@Composable
internal fun GradientHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    titleSize: TextUnit = LARGE_TITLE_SIZE,
    leading: @Composable (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null,
    haze: Boolean = false
) {
    if (haze) {
        val scrim = GradientHeaderScrim
        Column(modifier = modifier.fillMaxWidth().bleedHorizontally(SCREEN_HORIZONTAL_PADDING)) {
            // 内側の余白を bleed と同じにすることで、外へ広げても文字の位置は動かない。
            HeaderText(
                title, subtitle, titleSize, OnGradientHeaderTitle, OnGradientHeaderSubtitle, leading, trailing,
                Modifier.background(scrim).padding(horizontal = SCREEN_HORIZONTAL_PADDING)
            )
            // フェード。文字とは別の要素にする。1つの縦の流れで兼ねると、副題が2行に折り返したときにフェードが文字へ食い込む。
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(SCRIM_FADE_HEIGHT)
                    .background(Brush.verticalGradient(listOf(scrim, Color.Transparent)))
            )
        }
    } else {
        HeaderText(title, subtitle, titleSize, OnSurface, OnSurfaceMuted, leading, trailing, modifier)
    }
}

@Composable
private fun HeaderText(
    title: String,
    subtitle: String?,
    titleSize: TextUnit,
    titleColor: Color,
    subtitleColor: Color,
    leading: @Composable (() -> Unit)?,
    trailing: @Composable (() -> Unit)?,
    modifier: Modifier
) {
    Column(modifier = modifier.fillMaxWidth().padding(vertical = 12.dp)) {
        HeaderTitleRow(
            modifier = Modifier.fillMaxWidth().heightIn(min = ICON_PILL_TOUCH_SIZE),
            leading = leading,
            trailing = trailing
        ) {
            Text(text = title, color = titleColor, fontSize = titleSize, fontWeight = FontWeight.Bold, letterSpacing = (-0.01).em)
        }
        if (subtitle != null) {
            Text(text = subtitle, color = subtitleColor, fontSize = 13.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/**
 * 題名の行。左から [leading]・題名・[trailing] を並べ、題名は残りの幅をもらう。
 * **題名を1行で置いた幅と [trailing] が収まらないときだけ、[trailing] を題名の下の行の右へ回す**（→ [headerTrailingBesideTitle]）。
 * 題名の文字は縮めない — 大きい文字を選んだ人に、題名だけ小さく見せない。
 * 1行目は [modifier] の最低の高さ（丸ボタンの高さ）を持ち、中身はその中で上下の中央に置く。
 */
@Composable
private fun HeaderTitleRow(
    modifier: Modifier,
    leading: @Composable (() -> Unit)?,
    trailing: @Composable (() -> Unit)?,
    title: @Composable () -> Unit
) {
    Layout(contents = listOf(leading ?: {}, title, trailing ?: {}), modifier = modifier) { (leadingSlot, titleSlot, trailingSlot), constraints ->
        val gap = TITLE_ROW_GAP.roundToPx()
        val loose = Constraints(maxWidth = constraints.maxWidth)
        val leadingPlaceable = leadingSlot.firstOrNull()?.measure(loose)
        val trailingPlaceable = trailingSlot.firstOrNull()?.measure(loose)
        val titleMeasurable = titleSlot.single()
        val leadingWidth = leadingPlaceable?.let { it.width + gap } ?: 0
        val titleOneLine = titleMeasurable.maxIntrinsicWidth(Constraints.Infinity)
        val width = if (constraints.hasBoundedWidth) constraints.maxWidth
        else leadingWidth + titleOneLine + (trailingPlaceable?.let { it.width + gap } ?: 0)
        // 題名の行に並べる [trailing] と、下の行へ回す [trailing]。どちらか一方だけが残る。
        val beside = trailingPlaceable?.takeIf {
            headerTrailingBesideTitle(rowWidth = width, titleWidth = titleOneLine, leadingWidth = leadingPlaceable?.width, trailingWidth = it.width, gap = gap)
        }
        val below = trailingPlaceable?.takeIf { beside == null }
        val titlePlaceable = titleMeasurable.measure(
            Constraints.fixedWidth((width - leadingWidth - (beside?.let { it.width + gap } ?: 0)).coerceAtLeast(0))
        )
        val firstRow = maxOf(constraints.minHeight, leadingPlaceable?.height ?: 0, titlePlaceable.height, beside?.height ?: 0)
        val rowGap = STACKED_ROW_GAP.roundToPx()
        // ボタンは見える丸より押せる範囲が広いので、その差だけ外へ寄せて丸の縁を余白の縁にそろえる。
        val edge = ((ICON_PILL_TOUCH_SIZE - ICON_PILL_SIZE) / 2).roundToPx()
        val secondRow = below?.let { rowGap + it.height } ?: 0
        layout(width, firstRow + secondRow) {
            leadingPlaceable?.placeRelative(-edge, (firstRow - leadingPlaceable.height) / 2)
            titlePlaceable.placeRelative(leadingWidth, (firstRow - titlePlaceable.height) / 2)
            beside?.placeRelative(width - beside.width + edge, (firstRow - beside.height) / 2)
            below?.placeRelative(width - below.width + edge, firstRow + rowGap)
        }
    }
}

/**
 * 見出しの右に置くボタンの並び。**1行に収まらなければ折り返す** — 左右2列の狭い左列で要約の件数が付くと、
 * 折り返さない並びでは最後のボタンの幅が無くなり、全画面へ入れなくなる。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HeaderActions(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.End) { content() }
}

/**
 * 見出しの [trailing] を題名の行に並べるか。題名を1行で置いた幅・左の部品・ボタンと、その間の [gap] が [rowWidth] に収まれば並べる。
 * 収まらなければボタンを題名の下の行へ回し、題名を語の途中で割らない（→ system/theme_and_ui_refactor.md）。
 */
internal fun headerTrailingBesideTitle(rowWidth: Int, titleWidth: Int, leadingWidth: Int?, trailingWidth: Int, gap: Int): Boolean {
    val leading = leadingWidth?.let { it + gap } ?: 0
    return leading + titleWidth + gap + trailingWidth <= rowWidth
}

/** 題名の行の部品の間。 */
private val TITLE_ROW_GAP = 12.dp

/** ボタンを題名の下の行へ回したときの、行の間。 */
private val STACKED_ROW_GAP = 8.dp

/**
 * 親が与えた左右の余白の外側まで広がる。
 *
 * 各画面は本文用に左右の余白を持っており、その内側で背景を描くと帯が浮いたカードに
 * 見える。見出しの面だけは端まで抜きたいので、測定時に横幅を広げて負のオフセットで
 * 戻す。**[bleed] が親の余白と食い違うと、見出しの面だけが端からずれる** —
 * だから余白と同じ定数から渡す（→ [screenContentPadding]）。
 */
private fun Modifier.bleedHorizontally(bleed: Dp) = this.layout { measurable, constraints ->
    val extra = bleed.roundToPx() * 2
    val widened = constraints.copy(
        minWidth = constraints.minWidth + extra,
        maxWidth = if (constraints.maxWidth == Constraints.Infinity) {
            Constraints.Infinity
        } else {
            constraints.maxWidth + extra
        }
    )
    val placeable = measurable.measure(widened)
    // 親には元の幅で報告する。広げた分は描画だけに使い、後続の配置をずらさない。
    layout(placeable.width - extra, placeable.height) {
        placeable.place(-bleed.roundToPx(), 0)
    }
}

/**
 * 見出しを置く画面の本文の余白。**左右は、器を画面の端まで広げる幅と同じ値である**ので、
 * 余白を数値で書き写さず、必ずこれで取る。
 */
internal fun Modifier.screenContentPadding(bottom: Dp = SCREEN_BOTTOM_PADDING): Modifier =
    padding(start = SCREEN_HORIZONTAL_PADDING, end = SCREEN_HORIZONTAL_PADDING, top = 8.dp, bottom = bottom)

/**
 * [screenContentPadding] の左右の余白の外、画面の端まで広げる。**中身は [screenHorizontalPadding] で元の位置へ戻す。**
 *
 * 中身を自分の枠で切る器（ノート画面の余白メモのシート）を、余白の内側に置いたまま画面の端まで届かせるのに使う。
 * 切られると、本文の紙の影が紙の縁で四角く止まる。**片方だけ使うと中身が余白の分ずれる。**
 */
internal fun Modifier.bleedScreenPadding(): Modifier = bleedHorizontally(SCREEN_HORIZONTAL_PADDING)

/** [bleedScreenPadding] で広げた器の中身を、元の余白の位置へ戻す。 */
internal fun Modifier.screenHorizontalPadding(): Modifier = padding(horizontal = SCREEN_HORIZONTAL_PADDING)

/** 画面の下の余白。 */
internal val SCREEN_BOTTOM_PADDING = 12.dp

/** 画面の左右の余白。 */
internal val SCREEN_HORIZONTAL_PADDING = 20.dp

/** 画面見出しの題名の大きさ。 */
private val LARGE_TITLE_SIZE = 31.sp

/** 帯の下端で面を透明へ抜く区間の高さ。文字は載らない。 */
internal val SCRIM_FADE_HEIGHT = 10.dp
