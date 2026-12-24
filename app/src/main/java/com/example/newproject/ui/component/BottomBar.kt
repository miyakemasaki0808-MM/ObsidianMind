package com.example.newproject.ui.component

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newproject.ui.theme.AccentText
import com.example.newproject.ui.theme.BarGlass
import com.example.newproject.ui.theme.BarGlassRim
import com.example.newproject.ui.theme.OnSurfaceMuted

/**
 * 浮かぶタブバーが窓の下端を覆う高さ（px、システムバーの分を含む）。外殻が測るたびに書き、退かせている間は0。
 * 画面は窓の下端まで組み、末尾の余白をこの高さから取る（→ docs/dev/system/theme_and_ui_refactor.md 判断8）。
 */
@Stable
internal class BottomBarCover : WindowInsets {
    /** バーの高さ。**退かせている間も持つ** — 並べ方を決める高さがバーの出入りで変わると、シートを出しただけで画面が組み替わる。 */
    var barHeight by mutableIntStateOf(0)
    var shown by mutableStateOf(false)

    /** 本文を読み進めていて、バーを退かせている。ノートの画面が書き、外殻が読む（→ [retreatsBottomBar]）。 */
    var readingAhead by mutableStateOf(false)

    /**
     * ノートの画面が前に出ている。外殻が書く。**画面が破棄されたかどうかでは決めない** —
     * 別の画面へ移る途中もノートの画面は組まれたままで、そのまま戻ると一度も破棄されない。
     */
    var noteInFront by mutableStateOf(true)

    /** 読み進めてバーが退いた度合い（0〜1）。この分だけ本文が下へ伸びる（→ [ReaderPaperEnd]）。 */
    var reach: () -> Float by mutableStateOf({ 0f })
    val height: Int get() = if (shown) barHeight else 0

    /** 退かせている間もバーの分を除く範囲。並べ方を決める領域を測るのに使う。 */
    val reserved: WindowInsets = object : WindowInsets {
        override fun getLeft(density: Density, layoutDirection: LayoutDirection) = 0
        override fun getTop(density: Density) = 0
        override fun getRight(density: Density, layoutDirection: LayoutDirection) = 0
        override fun getBottom(density: Density) = barHeight
    }

    override fun getLeft(density: Density, layoutDirection: LayoutDirection) = 0
    override fun getTop(density: Density) = 0
    override fun getRight(density: Density, layoutDirection: LayoutDirection) = 0
    override fun getBottom(density: Density) = height
}

/** 下のタブバーを使う窓の [BottomBarCover]。レールを使う窓と外殻の外では null。 */
internal val LocalBottomBarCover = compositionLocalOf<BottomBarCover?> { null }

/** 画面の中身が避ける範囲。システムバー・切り欠き・キーボードに、浮かぶタブバーを足したもの。 */
@Composable
internal fun contentInsets(): WindowInsets = LocalBottomBarCover.current?.let { WindowInsets.safeDrawing.union(it) } ?: WindowInsets.safeDrawing

/**
 * キーボードを含めない、窓の縁の避ける範囲。**外殻が測る本文領域とノートの画面は、どちらもこれで測る**（→ features/margin_pane.md §5.4）。
 * `safeDrawing` からキーボードを除いて作ると、キーボードが出ている間は下のシステムバーの分まで消える。
 */
@Composable
internal fun steadyInsets(): WindowInsets = WindowInsets.systemBars.union(WindowInsets.displayCutout)

/**
 * ノートの画面が下端で避ける範囲。[contentInsets] と違い、**タブバーが退いている間もバーの分を持つ** — 0へ落とすと、
 * 余白メモのシートが上がり切る前に本文の一覧が広がり、見ていない末尾が読了と記録される。
 * シートが覆った分は、シートの器がこの範囲から消費する（→ `MarginMemoSheetHost`）。
 */
@Composable
internal fun readerEndInsets(): WindowInsets = LocalBottomBarCover.current?.let { WindowInsets.safeDrawing.union(it.reserved) } ?: WindowInsets.safeDrawing

/** 浮かぶタブバーの1つのタブ。 */
internal class BottomBarTab(val label: String, val icon: ImageVector, val selected: Boolean, val onClick: () -> Unit)

/**
 * 下に浮かぶタブバー。左右と下に隙間を空けた半透明の帯で、選んでいるタブはアクセントの字と塗りの絵だけで示す。
 * 帯の外（左右と下の隙間）は指を受けず、後ろの画面へ通す。
 * **退かせると決めたら [enabled] を偽にする。** 退く動きの間もタブは画面にあり、退いた後も物理キーボードのフォーカスが残る。
 * 押せなくすると、指もフォーカスも外れる。
 */
@Composable
internal fun FloatingBottomBar(tabs: List<BottomBarTab>, modifier: Modifier = Modifier, enabled: Boolean = true) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            // 下のシステムバーの上に置く。システムバーの無い窓でも、窓の縁から離す。
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal).union(WindowInsets.navigationBars).union(WindowInsets(bottom = 10.dp)))
            .padding(bottom = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        // 左右の隙間は、タブが押せる幅を割る狭い窓では詰める。余白と幅は別々に px へ丸められるので、その分の余裕を残す。
        val sideGap = ((maxWidth - MIN_TAB_WIDTH * tabs.size - BAR_PADDING_HORIZONTAL * 2 - 2.dp) / 2).coerceIn(0.dp, 16.dp)
        BoxWithConstraints(modifier = Modifier.padding(horizontal = sideGap).widthIn(max = 480.dp)) {
            val labelSize = tabLabelSize(tabs.map { it.label }, (maxWidth - BAR_PADDING_HORIZONTAL * 2) / tabs.size)
            Box(modifier = Modifier.matchParentSize().floatingShadow(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BarGlass, CircleShape)
                    .border(1.dp, BarGlassRim, CircleShape)
                    // タブとタブの間に落ちた指を、後ろの画面へ渡さない。
                    .pointerInput(Unit) { detectTapGestures { } }
                    .padding(horizontal = BAR_PADDING_HORIZONTAL, vertical = 4.dp)
                    .selectableGroup()
            ) {
                tabs.forEach { tab -> BottomBarItem(tab, enabled, labelSize, Modifier.weight(1f)) }
            }
        }
    }
}

/**
 * タブ名の字の大きさ。文字の倍率に合わせて大きくし、**いちばん長い名前が1つのタブの幅 [tabWidth] に収まるところで止める** —
 * 名前は1行で置くので、収まらない字は端が欠ける。どのタブも同じ大きさにそろえる。
 */
@Composable
private fun tabLabelSize(labels: List<String>, tabWidth: Dp): TextUnit {
    val measurer = rememberTextMeasurer()
    val base = LocalTextStyle.current
    return with(LocalDensity.current) {
        val wanted = minOf(11.sp.toPx(), 14.dp.toPx())
        // 選んだときの太い字で測る。選び替えても大きさが変わらない。
        val style = base.copy(fontSize = wanted.toSp(), fontWeight = FontWeight.SemiBold)
        val widest = labels.maxOf { measurer.measure(it, style, softWrap = false, maxLines = 1).size.width }
        val room = (tabWidth - TAB_LABEL_GAP).toPx()
        if (widest <= room) wanted.toSp() else (wanted * room / widest).toSp()
    }
}

private val TabFocusRing = FocusRing(RoundedCornerShape(16.dp))

@Composable
private fun BottomBarItem(tab: BottomBarTab, enabled: Boolean, labelSize: TextUnit, modifier: Modifier) {
    val tint = if (tab.selected) AccentText else OnSurfaceMuted
    val source = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .selectable(
                selected = tab.selected,
                interactionSource = source,
                indication = TabFocusRing,
                enabled = enabled,
                role = Role.Tab,
                onClick = tab.onClick
            )
            .heightIn(min = 50.dp)
            .pressShrink(source)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(tab.icon, contentDescription = null, tint = tint, modifier = Modifier.size(24.dp))
        Text(
            text = tab.label,
            color = tint,
            fontSize = labelSize,
            lineHeight = labelSize * 1.2f,
            fontWeight = if (tab.selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(top = 2.dp)
        )
    }
}

/** 1つのタブが持つ幅の下限。 */
private val MIN_TAB_WIDTH = 48.dp

/** 帯の左右の内側の余白。 */
private val BAR_PADDING_HORIZONTAL = 6.dp

/** 隣のタブの名前との間。 */
private val TAB_LABEL_GAP = 2.dp

private val BarShadow = Color.Black.copy(alpha = 0.35f)

/** 紙や画面の上に浮く、端の丸い部品の影。**部品の外にだけ描く** — 面の内側にも描かれると、半透明の面や押して薄くなった面が黒ずむ。 */
internal fun Modifier.floatingShadow(elevation: Dp): Modifier =
    clipOutCapsule().shadow(elevation = elevation, shape = CircleShape, ambientColor = BarShadow, spotColor = BarShadow)

private fun Modifier.clipOutCapsule(): Modifier = drawWithContent {
    val capsule = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(size.height / 2))) }
    clipPath(capsule, ClipOp.Difference) { this@drawWithContent.drawContent() }
}

/**
 * 浮かぶタブバーの後ろで溶けきって見えない所の押下を、後ろの部品へ渡さない。**そこから送り始めることはできる** —
 * 指を置いたことだけを先に受け取り、動きはそのまま渡す。
 */
private fun Modifier.ignorePressesBehind(cover: BottomBarCover): Modifier = pointerInput(cover) {
    awaitPointerEventScope {
        while (true) {
            awaitPointerEvent(PointerEventPass.Initial).changes.forEach {
                if (it.changedToDown() && cover.height > 0 && it.position.y >= size.height - cover.height / 2f) it.consume()
            }
        }
    }
}

/**
 * 浮かぶタブバーの後ろで中身を溶かし、溶けきって見えない所の部品は押せなくする。溶かさないと、帯の下と左右の隙間から字の切れ端が覗く。
 * 中身の透明度を落とすので、どの地の上でも地の色へ溶ける。**画面の端まで広げた器に付ける** — 狭い器だと、面の影が器の縁で切れる。
 */
internal fun Modifier.fadeBehindBottomBar(cover: BottomBarCover): Modifier = this
    .ignorePressesBehind(cover)
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        if (cover.height > 0) {
            val top = size.height - cover.height - BAR_FADE_LEAD.toPx()
            drawRect(
                brush = Brush.verticalGradient(listOf(Color.Black, Color.Transparent), startY = top, endY = size.height - cover.height / 2f),
                topLeft = Offset(0f, top),
                size = Size(size.width, size.height - top),
                blendMode = BlendMode.DstIn
            )
        }
    }

/** 帯の上で溶け始める位置。 */
private val BAR_FADE_LEAD = 12.dp
