package com.example.newproject.ui.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newproject.domain.crystalFields
import com.example.newproject.model.Crystal
import com.example.newproject.model.DocumentRef
import com.example.newproject.model.NoteField
import com.example.newproject.model.NoteFieldClassification
import com.example.newproject.model.state.CrystalLogState
import com.example.newproject.ui.CRYSTAL_EMPTY_MESSAGE
import com.example.newproject.ui.CRYSTAL_DETAIL_STAGE_FULL
import com.example.newproject.ui.CRYSTAL_GEM_HEIGHT
import com.example.newproject.ui.CRYSTAL_GEM_WIDTH
import com.example.newproject.ui.CrystalShelfItem
import com.example.newproject.ui.CrystalShelfReveal
import com.example.newproject.ui.component.screenContentPadding
import com.example.newproject.ui.crystalDetailCaption
import com.example.newproject.ui.crystalDetailStageHeight
import com.example.newproject.ui.crystalGalleryTitle
import com.example.newproject.ui.crystalGalleryCount
import com.example.newproject.ui.crystalMonthLabel
import com.example.newproject.ui.crystalShelf
import com.example.newproject.ui.crystalShelfColumns
import com.example.newproject.ui.crystalShelfDetailKey
import com.example.newproject.ui.crystalShelfRevealFor
import com.example.newproject.ui.crystalShelfRowIndex
import com.example.newproject.ui.crystalShelfToggle
import com.example.newproject.ui.theme.Aqua
import com.example.newproject.ui.theme.CrystalDetailBottom
import com.example.newproject.ui.theme.CrystalDetailDiamond
import com.example.newproject.ui.theme.CrystalDetailFrameInner
import com.example.newproject.ui.theme.CrystalDetailFrameOuter
import com.example.newproject.ui.theme.CrystalDetailTop
import com.example.newproject.ui.theme.CrystalNightGlowBottom
import com.example.newproject.ui.theme.CrystalNightGlowTop
import com.example.newproject.ui.theme.CrystalNightGround
import com.example.newproject.ui.theme.CrystalNightHeading
import com.example.newproject.ui.theme.CrystalNightText
import com.example.newproject.ui.theme.CrystalNightTextMuted
import com.example.newproject.ui.theme.LogoPurple
import java.time.ZoneId

/**
 * 結晶の一覧（→ `docs/dev/features/reflect_crystal.md` §3・判断11）を、夜の展示室として描く（→ `docs/dev/features/crystal_gallery.md` §5）。
 * 月ごとのガラスのケースに宝石と日だけを新しい順に並べ、押した宝石の段の直下に額を開く。開くのは1つだけ。
 * **地と文字はテーマで変えない** — 夜の地は何も表さず、テーマのトークンを引くとライトで黒い字が乗る（判断2）。
 *
 * 根拠のノート名は**今の走査結果に同じ相対パスがあるときだけ**押せる（[knownNotes]）。
 * 開き方は関連・さがすと同じで、Rediscover 経路ではないので再会カードは出ない。
 * 宝石の色は根拠のノートの分野で、走査結果の参照から分野の索引（[noteFields]）を引く。
 */
@Composable
fun CrystalListScreen(
    state: CrystalLogState,
    knownNotes: Map<String, DocumentRef>,
    noteFields: Map<DocumentRef, NoteFieldClassification>,
    onLoad: () -> Unit,
    onOpenSource: (String) -> Unit,
    onBack: () -> Unit
) {
    LaunchedEffect(Unit) { onLoad() }
    val fieldOf: (String) -> NoteField? = { path -> knownNotes[path]?.let { noteFields[it]?.field } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CrystalNightGround)
            .drawBehind { drawNightGlow() }
            .safeDrawingPadding()
            .screenContentPadding()
    ) {
        CrystalGalleryHeader(count = (state as? CrystalLogState.Loaded)?.crystals?.size, onBack = onBack)
        Spacer(modifier = Modifier.height(12.dp))

        when (state) {
            CrystalLogState.NotLoaded,
            CrystalLogState.Loading -> Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(modifier = Modifier.padding(24.dp), color = CrystalNightTextMuted)
            }

            is CrystalLogState.Loaded -> if (state.crystals.isEmpty()) {
                Text(
                    text = CRYSTAL_EMPTY_MESSAGE,
                    fontSize = 14.sp,
                    lineHeight = 22.sp,
                    color = CrystalNightTextMuted,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 16.dp)
                )
            } else {
                CrystalShelf(
                    crystals = state.crystals,
                    fieldOf = fieldOf,
                    canOpen = { path -> path in knownNotes },
                    onOpenSource = onOpenSource
                )
            }
        }
    }
}

/** 地の上端と下端ににじむ藍と水色の光。楕円の光は、円の光を縦に縮めて描く。 */
private fun DrawScope.drawNightGlow() {
    fun glow(color: Color, centerY: Float, radiusX: Float, radiusY: Float, stop: Float) {
        val center = Offset(size.width / 2, centerY)
        scale(scaleX = 1f, scaleY = radiusY / radiusX, pivot = center) {
            drawCircle(
                Brush.radialGradient(0f to color, stop to color.copy(alpha = 0f), center = center, radius = radiusX),
                radius = radiusX,
                center = center
            )
        }
    }
    glow(CrystalNightGlowTop, centerY = -0.12f * size.height, radiusX = 1.2f * size.width, radiusY = 0.55f * size.height, stop = 0.62f)
    glow(CrystalNightGlowBottom, centerY = 1.08f * size.height, radiusX = 0.9f * size.width, radiusY = 0.45f * size.height, stop = 0.6f)
}

/** 見出し。「‹」・「結晶の一覧」・右端に「N個」。グラデーションの帯は使わない（夜の地と2つの場が重なる）。 */
@Composable
private fun CrystalGalleryHeader(count: Int?, onBack: () -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .semantics { contentDescription = "戻る" }
                .clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center
        ) {
            Text(text = "‹", fontSize = 26.sp, color = CrystalNightText, modifier = Modifier.clearAndSetSemantics {})
        }
        Text(
            text = crystalGalleryTitle(),
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.76.sp,
            color = CrystalNightText,
            modifier = Modifier.weight(1f)
        )
        if (count != null && count > 0) {
            Text(text = crystalGalleryCount(count), fontSize = 13.sp, color = CrystalNightTextMuted, modifier = Modifier.padding(end = 8.dp))
        }
    }
}

/**
 * 宝石の棚。**開いた中身を画面の中へ送るのは棚の側** — 中身の項目は画面の外だと一覧に組まれず、
 * 自分の副作用では送れない。送るのは宝石を押したときだけで、項目が組み直されただけでは送り直さない。
 */
@Composable
private fun CrystalShelf(
    crystals: List<Crystal>,
    fieldOf: (String) -> NoteField?,
    canOpen: (String) -> Boolean,
    onOpenSource: (String) -> Unit
) {
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    // 押して開いた結晶。押したときにだけ変わり、送る合図になる。画面を作り直したら持ち越さない。
    var revealing by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val fieldsOf: (Crystal) -> List<NoteField> = { crystalFields(it, fieldOf) }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = crystalShelfColumns((maxWidth - CrystalShelfInnerPadding * 2).value)
        val stageHeight = crystalDetailStageHeight(maxHeight.value).dp
        val items = crystalShelf(crystals, columns, opened, ZoneId.systemDefault())
        LaunchedEffect(revealing) {
            val fileName = revealing ?: return@LaunchedEffect
            // 中身を足した並びが測られるのを待つ。
            withFrameNanos { }
            val info = listState.layoutInfo
            val detail = info.visibleItemsInfo.firstOrNull { it.key == crystalShelfDetailKey(fileName) }
            when (val reveal = crystalShelfRevealFor(detail?.offset, detail?.let { it.offset + it.size }, info.viewportStartOffset, info.viewportEndOffset)) {
                CrystalShelfReveal.None -> Unit
                is CrystalShelfReveal.By -> listState.animateScrollBy(reveal.pixels.toFloat())
                CrystalShelfReveal.ToRow -> crystalShelfRowIndex(items, fileName)?.let { listState.animateScrollToItem(it) }
            }
        }
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            itemsIndexed(items, key = { _, item -> item.key }) { index, item ->
                when (item) {
                    CrystalShelfItem.Legend -> CrystalShelfLegend(modifier = Modifier.padding(bottom = 16.dp))

                    is CrystalShelfItem.Month -> CrystalMonthHeading(
                        text = crystalMonthLabel(item.month, item.count),
                        modifier = Modifier
                            // 棚と棚の間は地のまま空ける。最初の棚は凡例の下の余白に任せる。
                            .padding(top = if (index == 1) 0.dp else 16.dp)
                            .crystalCaseSegment(top = true, bottom = false)
                    )

                    is CrystalShelfItem.Row -> CrystalShelfRow(
                        crystals = item.crystals,
                        columns = columns,
                        opened = opened,
                        fieldsOf = fieldsOf,
                        onToggle = { crystal ->
                            opened = crystalShelfToggle(opened, crystal.fileName)
                            revealing = opened
                        },
                        modifier = Modifier
                            .crystalCaseSegment(top = false, bottom = item.bottom)
                            .padding(bottom = if (item.bottom) 10.dp else 0.dp)
                    )

                    is CrystalShelfItem.Detail -> CrystalShelfDetail(
                        crystal = item.crystal,
                        fields = fieldsOf(item.crystal),
                        fieldOf = fieldOf,
                        canOpen = canOpen,
                        onOpenSource = onOpenSource,
                        stageHeight = stageHeight,
                        modifier = Modifier.crystalCaseSegment(top = false, bottom = item.bottom)
                    )
                }
            }
        }
    }
}

/** 舞台がモックどおりの高さ（250dp）のときの、大きな宝石の幅と後光の半径。舞台を縮めたら同じ比で縮める。 */
private val DetailGemWidth = 120.dp
private val DetailHaloRadius = 135.dp

/**
 * 開いた結晶の額（→ crystal_gallery §5.5）。二重線と四隅の菱形で囲み、上に大きな宝石と後光と魔法陣、下に1文・根拠・分野と日付。
 * 1文と根拠は✨タブと同じ結晶のカードの振る舞いを持ち、色だけを夜の組に替える。
 */
@Composable
private fun CrystalShelfDetail(
    crystal: Crystal,
    fields: List<NoteField>,
    fieldOf: (String) -> NoteField?,
    canOpen: (String) -> Boolean,
    onOpenSource: (String) -> Unit,
    stageHeight: Dp,
    modifier: Modifier = Modifier
) {
    // 低い窓では舞台を縮める（`crystalDetailStageHeight`）。宝石・後光・魔法陣は舞台と同じ比で縮める。
    val scale = stageHeight / CRYSTAL_DETAIL_STAGE_FULL.dp
    val gemWidth = DetailGemWidth * scale
    Box(modifier = modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, top = 8.dp, bottom = 10.dp)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind { drawDetailFrame() }
                .padding(bottom = 18.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(stageHeight)
                    .clearAndSetSemantics {}
                    // 後光は舞台より大きい。下の1文の側へにじませない。
                    .clipToBounds()
                    .drawBehind {
                        val halo = DetailHaloRadius.toPx() * scale
                        drawGemGlow(fields, CrystalNightGemShades, center, halo, halo, alpha = 0.29f)
                        drawMagicCircle(scale)
                    },
                contentAlignment = Alignment.Center
            ) {
                CrystalGem(
                    fields = fields,
                    shades = CrystalNightGemShades,
                    seam = CrystalNightGround.copy(alpha = 0.45f),
                    width = gemWidth
                )
                // 大きな宝石のきらめきは、テーブルの角の光1つだけ（→ crystal_gallery §5.5）。棚の宝石の2つは重ねない。
                Canvas(modifier = Modifier.size(gemWidth, gemWidth * CRYSTAL_GEM_HEIGHT / CRYSTAL_GEM_WIDTH)) {
                    val unit = size.width / CRYSTAL_GEM_WIDTH
                    drawSparkle(Offset(13f * unit, 6.5f * unit), 11f * unit, Color.White.copy(alpha = 0.85f))
                }
            }
            Column(modifier = Modifier.padding(horizontal = 22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CrystalCard(
                    crystal = crystal,
                    onOpenSource = onOpenSource,
                    canOpen = canOpen,
                    sourceField = fieldOf,
                    colors = NightCrystalCardColors,
                    sentenceSize = 16.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    (fields.ifEmpty { listOf(null) }).forEach { CrystalFieldDot(it) }
                    Text(
                        text = crystalDetailCaption(crystal.createdAt, fields),
                        fontSize = 12.sp,
                        color = CrystalNightHeading,
                        modifier = Modifier.weight(1f).padding(start = 2.dp)
                    )
                }
            }
        }
        // 四隅の菱形。額の角に半分かかる位置に置く。
        listOf(Alignment.TopStart, Alignment.TopEnd, Alignment.BottomStart, Alignment.BottomEnd).forEach { corner ->
            Canvas(
                modifier = Modifier
                    .align(corner)
                    .offset(
                        x = if (corner == Alignment.TopStart || corner == Alignment.BottomStart) (-4).dp else 4.dp,
                        y = if (corner == Alignment.TopStart || corner == Alignment.TopEnd) (-4).dp else 4.dp
                    )
                    .size(9.dp)
            ) { drawDiamond(CrystalDetailDiamond) }
        }
    }
}

private fun DrawScope.drawDiamond(color: Color) {
    val path = Path().apply {
        moveTo(size.width / 2, 0f)
        lineTo(size.width, size.height / 2)
        lineTo(size.width / 2, size.height)
        lineTo(0f, size.height / 2)
        close()
    }
    drawPath(path, color)
}

/** 額の地と銀の二重線。外は角 12dp、内は 5dp 内側に角 9dp。 */
private fun DrawScope.drawDetailFrame() {
    val outer = 12.dp.toPx()
    val inset = 5.dp.toPx()
    val inner = 9.dp.toPx()
    val stroke = 1.dp.toPx()
    drawRoundRect(Brush.verticalGradient(listOf(CrystalDetailTop, CrystalDetailBottom)), cornerRadius = androidx.compose.ui.geometry.CornerRadius(outer))
    drawRoundRect(
        CrystalDetailFrameOuter,
        topLeft = Offset(stroke / 2, stroke / 2),
        size = androidx.compose.ui.geometry.Size(size.width - stroke, size.height - stroke),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(outer),
        style = Stroke(stroke)
    )
    drawRoundRect(
        CrystalDetailFrameInner,
        topLeft = Offset(inset, inset),
        size = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2),
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(inner),
        style = Stroke(stroke)
    )
}

/**
 * 額の中の魔法陣。外の輪・点の輪・2つの三角（紫と水色の六芒星）・内の輪・内の破線の輪。
 * 区切り1では止まった姿で、回すのは区切り2（→ crystal_gallery §5.7）。何も表さない。
 */
private fun DrawScope.drawMagicCircle(scale: Float) {
    val unit = 1.dp.toPx() * scale
    val c = center
    val ring = Color(0xFFAAC8FF)
    drawCircle(ring.copy(alpha = 0.22f), radius = 104f * unit, center = c, style = Stroke(1f * unit))
    drawCircle(
        ring.copy(alpha = 0.30f),
        radius = 97f * unit,
        center = c,
        style = Stroke(5f * unit, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f * unit, 24f * unit)))
    )
    fun triangle(points: List<Offset>, color: Color) {
        val path = Path().apply {
            moveTo(c.x + points[0].x * unit, c.y + points[0].y * unit)
            points.drop(1).forEach { lineTo(c.x + it.x * unit, c.y + it.y * unit) }
            close()
        }
        drawPath(path, color, style = Stroke(1f * unit))
    }
    // モックの 220 の箱の中心（110, 110）からの差。
    triangle(listOf(Offset(0f, -78f), Offset(67.5f, 39f), Offset(-67.5f, 39f)), LogoPurple.copy(alpha = 0.38f))
    triangle(listOf(Offset(0f, 78f), Offset(-67.5f, -39f), Offset(67.5f, -39f)), Aqua.copy(alpha = 0.34f))
    drawCircle(ring.copy(alpha = 0.16f), radius = 78f * unit, center = c, style = Stroke(1f * unit))
    drawCircle(
        Aqua.copy(alpha = 0.32f),
        radius = 62f * unit,
        center = c,
        style = Stroke(1.2f * unit, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f * unit, 5f * unit, 2f * unit, 5f * unit)))
    )
}
