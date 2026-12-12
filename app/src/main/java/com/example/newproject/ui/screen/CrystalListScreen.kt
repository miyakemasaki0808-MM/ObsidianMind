package com.example.newproject.ui.screen

import android.animation.ValueAnimator
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.newproject.domain.crystalFields
import com.example.newproject.model.Crystal
import com.example.newproject.model.DocumentRef
import com.example.newproject.model.NoteField
import com.example.newproject.model.NoteFieldClassification
import com.example.newproject.model.state.CrystalLogState
import com.example.newproject.ui.CRYSTAL_CASE_BOTTOM_PADDING_DP
import com.example.newproject.ui.CRYSTAL_DETAIL_STAGE_FULL
import com.example.newproject.ui.CRYSTAL_EMPTY_MESSAGE
import com.example.newproject.ui.CrystalGalleryClock
import com.example.newproject.ui.CrystalMagicCircleAngles
import com.example.newproject.ui.CrystalShelfItem
import com.example.newproject.ui.CrystalShelfReveal
import com.example.newproject.ui.CrystalStageMotes
import com.example.newproject.ui.CrystalStageStardust
import com.example.newproject.ui.component.screenContentPadding
import com.example.newproject.ui.crystalDetailCaption
import com.example.newproject.ui.crystalDetailFloatOffsetDp
import com.example.newproject.ui.crystalDetailStageHeight
import com.example.newproject.ui.crystalGalleryCount
import com.example.newproject.ui.crystalGalleryShouldRunClock
import com.example.newproject.ui.crystalGalleryTitle
import com.example.newproject.ui.crystalMagicCircleAngles
import com.example.newproject.ui.crystalMonthLabel
import com.example.newproject.ui.crystalMoteFrame
import com.example.newproject.ui.crystalShelf
import com.example.newproject.ui.crystalShelfColumns
import com.example.newproject.ui.crystalShelfDetailKey
import com.example.newproject.ui.crystalShelfRevealFor
import com.example.newproject.ui.crystalShelfRowIndex
import com.example.newproject.ui.crystalShelfToggle
import com.example.newproject.ui.crystalStardustIntensity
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
 *
 * [justFormed]（できたばかりの結晶のファイル名）の宝石は、見えたところで一度だけ形になる。
 * 動かし始めたら [onFormationShown] へ伝え、伝えた結晶はもう動かさない（→ crystal_gallery §5.8）。
 */
@Composable
fun CrystalListScreen(
    state: CrystalLogState,
    knownNotes: Map<String, DocumentRef>,
    noteFields: Map<DocumentRef, NoteFieldClassification>,
    justFormed: Set<String>,
    onLoad: () -> Unit,
    onFormationShown: (String) -> Unit,
    onOpenSource: (String) -> Unit,
    onBack: () -> Unit
) {
    CrystalListScreenContent(
        state = state,
        knownNotes = knownNotes,
        noteFields = noteFields,
        justFormed = justFormed,
        onLoad = onLoad,
        onFormationShown = onFormationShown,
        onOpenSource = onOpenSource,
        onBack = onBack
    )
}

@Composable
internal fun CrystalListScreenContent(
    state: CrystalLogState,
    knownNotes: Map<String, DocumentRef>,
    noteFields: Map<DocumentRef, NoteFieldClassification>,
    justFormed: Set<String>,
    onLoad: () -> Unit,
    onFormationShown: (String) -> Unit,
    onOpenSource: (String) -> Unit,
    onBack: () -> Unit,
    areAnimatorsEnabled: () -> Boolean = { ValueAnimator.areAnimatorsEnabled() },
    awaitFrameNanos: suspend ((Long) -> Unit) -> Unit = { onFrame -> withInfiniteAnimationFrameNanos(onFrame) },
    onClockBound: ((CrystalGalleryClock?) -> Unit)? = null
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

            is CrystalLogState.Loaded -> if (!crystalGalleryShouldRunClock(state)) {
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
                    justFormed = justFormed,
                    fieldOf = fieldOf,
                    canOpen = { path -> path in knownNotes },
                    onFormationShown = onFormationShown,
                    onOpenSource = onOpenSource,
                    areAnimatorsEnabled = areAnimatorsEnabled,
                    awaitFrameNanos = awaitFrameNanos,
                    onClockBound = onClockBound
                )
            }
        }
    }
}

/**
 * ライフサイクルイベントを時計へ直接反映する監視器。
 * 再コンポーズを挟まずに `ON_STOP → ON_START` が連続して届いても、`ON_STOP` の時点で同期的に基準時刻を切るため非表示時間が加算されない。
 */
internal fun crystalGalleryLifecycleObserver(
    clock: CrystalGalleryClock,
    areAnimatorsEnabled: () -> Boolean
): LifecycleEventObserver = LifecycleEventObserver { owner, event ->
    when (event) {
        Lifecycle.Event.ON_START -> clock.setLifecycleStarted(true)
        Lifecycle.Event.ON_RESUME -> {
            clock.setLifecycleStarted(true)
            clock.setAnimatorsEnabled(areAnimatorsEnabled())
        }
        Lifecycle.Event.ON_STOP,
        Lifecycle.Event.ON_DESTROY -> {
            clock.setLifecycleStarted(false)
            clock.onLifecycleStopped()
        }
        else -> clock.setLifecycleStarted(owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
}

/**
 * 展示室に1つだけ置く時計をライフサイクルと OS 設定につなぐ。
 *
 * - `ValueAnimator.areAnimatorsEnabled()` は前面に戻るたび（`ON_RESUME`）に読み直す。
 * - ライフサイクルが `STARTED` 以上の間だけフレームを進める。`ON_STOP` はイベント監視器で同期的に受け、再コンポーズ前の即復帰でも跳ばない。
 * - フレーム番号（`frameTick`）は返すラムダの中でだけ読む。**`@Composable` の本体で読むと毎フレーム一覧が組み直される。**
 */
@Composable
internal fun rememberCrystalGalleryClock(
    areAnimatorsEnabled: () -> Boolean = { ValueAnimator.areAnimatorsEnabled() },
    awaitFrameNanos: suspend ((Long) -> Unit) -> Unit = { onFrame -> withInfiniteAnimationFrameNanos(onFrame) }
): Pair<CrystalGalleryClock, () -> CrystalGalleryClock> {
    val lifecycleOwner = LocalLifecycleOwner.current
    val clock = remember {
        CrystalGalleryClock(
            animatorsEnabled = areAnimatorsEnabled(),
            lifecycleStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        )
    }
    var animatorsEnabled by remember(clock) { mutableStateOf(clock.animatorsEnabled) }
    var paused by remember(clock) { mutableStateOf(clock.isPaused) }
    var started by remember(clock) { mutableStateOf(clock.isLifecycleStarted) }
    var frameTick by remember { mutableLongStateOf(0L) }

    DisposableEffect(lifecycleOwner, clock) {
        fun syncFromClock() {
            animatorsEnabled = clock.animatorsEnabled
            paused = clock.isPaused
            started = clock.isLifecycleStarted
            frameTick++
        }
        clock.bindStateObserver(::syncFromClock)
        clock.setLifecycleStarted(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
        clock.setAnimatorsEnabled(areAnimatorsEnabled())
        // 監視登録前に時計の状態が変わっていても、フレームループの開始条件へ必ず現在値を反映する。
        syncFromClock()
        val observer = crystalGalleryLifecycleObserver(clock, areAnimatorsEnabled)
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            clock.bindStateObserver(null)
            clock.setLifecycleStarted(false)
        }
    }

    LaunchedEffect(clock, started, animatorsEnabled, paused) {
        if (!started || !animatorsEnabled || paused) {
            frameTick++
            return@LaunchedEffect
        }
        try {
            while (true) {
                awaitFrameNanos { frameNanos ->
                    if (clock.advanceToFrame(frameNanos)) {
                        frameTick++
                    }
                }
            }
        } finally {
            clock.onLifecycleStopped()
        }
    }

    val readClock: () -> CrystalGalleryClock = remember(clock) {
        {
            frameTick
            clock
        }
    }
    return clock to readClock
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
 * 常時の動きの時計は棚が表示されている間だけここで起動する（読込中や空の一覧ではフレームを要求しない）。
 */
@Composable
private fun CrystalShelf(
    crystals: List<Crystal>,
    justFormed: Set<String>,
    fieldOf: (String) -> NoteField?,
    canOpen: (String) -> Boolean,
    onFormationShown: (String) -> Unit,
    onOpenSource: (String) -> Unit,
    areAnimatorsEnabled: () -> Boolean,
    awaitFrameNanos: suspend ((Long) -> Unit) -> Unit,
    onClockBound: ((CrystalGalleryClock?) -> Unit)?
) {
    val (clock, readClock) = rememberCrystalGalleryClock(
        areAnimatorsEnabled = areAnimatorsEnabled,
        awaitFrameNanos = awaitFrameNanos
    )
    DisposableEffect(clock, onClockBound) {
        onClockBound?.invoke(clock)
        onDispose { onClockBound?.invoke(null) }
    }
    var opened by rememberSaveable { mutableStateOf<String?>(null) }
    // 押して開いた結晶。押したときにだけ変わり、送る合図になる。画面を作り直したら持ち越さない。
    var revealing by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()
    val viewportAnchor = remember { CrystalViewportAnchor() }
    val fieldsOf: (Crystal) -> List<NoteField> = { crystalFields(it, fieldOf) }
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val columns = crystalShelfColumns((maxWidth - CrystalShelfInnerPadding * 2).value)
        val stageHeight = crystalDetailStageHeight(maxHeight.value).dp
        val items = crystalShelf(crystals, columns, opened, ZoneId.systemDefault())
        val formation = rememberCrystalFormationStage(
            justFormed = justFormed,
            items = items,
            listState = listState,
            clock = clock,
            readClock = readClock,
            onShown = onFormationShown
        )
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
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .onGloballyPositioned { coords ->
                    viewportAnchor.topInWindow = coords.positionInWindow().y
                    viewportAnchor.heightPx = coords.size.height.toFloat()
                }
        ) {
            itemsIndexed(items, key = { _, item -> item.key }) { index, item ->
                when (item) {
                    CrystalShelfItem.Legend -> CrystalShelfLegend(modifier = Modifier.padding(bottom = 16.dp))

                    is CrystalShelfItem.Month -> CrystalMonthHeading(
                        text = crystalMonthLabel(item.month, item.count),
                        modifier = Modifier
                            // 棚と棚の間は地のまま空ける。最初の棚は凡例の下の余白に任せる。
                            .padding(top = if (index == 1) 0.dp else 16.dp)
                            .crystalCaseSegment(
                                top = true,
                                bottom = false,
                                viewportAnchor = viewportAnchor,
                                readClock = readClock,
                                foregroundSweep = true
                            )
                    )

                    is CrystalShelfItem.Row -> CrystalShelfRow(
                        crystals = item.crystals,
                        columns = columns,
                        opened = opened,
                        fieldsOf = fieldsOf,
                        readClock = readClock,
                        formation = formation,
                        onToggle = { crystal ->
                            opened = crystalShelfToggle(opened, crystal.fileName)
                            revealing = opened
                        },
                        modifier = Modifier
                            .crystalCaseSegment(
                                top = false,
                                bottom = item.bottom,
                                viewportAnchor = viewportAnchor,
                                readClock = readClock,
                                foregroundSweep = true
                            )
                            .crystalFormationBackdrop(
                                crystals = item.crystals,
                                columns = columns,
                                fieldsOf = fieldsOf,
                                stage = formation
                            )
                            .padding(bottom = if (item.bottom) CRYSTAL_CASE_BOTTOM_PADDING_DP.dp else 0.dp)
                    )

                    is CrystalShelfItem.Detail -> CrystalShelfDetail(
                        crystal = item.crystal,
                        fields = fieldsOf(item.crystal),
                        fieldOf = fieldOf,
                        canOpen = canOpen,
                        onOpenSource = onOpenSource,
                        stageHeight = stageHeight,
                        readClock = readClock,
                        modifier = Modifier.crystalCaseSegment(
                            top = false,
                            bottom = item.bottom,
                            viewportAnchor = viewportAnchor,
                            readClock = readClock,
                            foregroundSweep = false
                        )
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
 * 開いた結晶の額（→ crystal_gallery §5.5・§5.7）。二重線と四隅の菱形で囲み、上に大きな宝石と後光と魔法陣、下に1文・根拠・分野と日付。
 * 後光と魔法陣は舞台の中央に固定し、手前の宝石（とテーブル角の星）だけを 6dp（低い窓では舞台比）でゆっくり浮き沈みさせる。
 */
@Composable
private fun CrystalShelfDetail(
    crystal: Crystal,
    fields: List<NoteField>,
    fieldOf: (String) -> NoteField?,
    canOpen: (String) -> Boolean,
    onOpenSource: (String) -> Unit,
    stageHeight: Dp,
    readClock: () -> CrystalGalleryClock,
    modifier: Modifier = Modifier
) {
    // 低い窓では舞台を縮める（`crystalDetailStageHeight`）。宝石・後光・魔法陣・浮き幅は舞台と同じ比で縮める。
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
                    // 後光と浮き沈みは舞台の中で切り、下の1文の側へにじませない。
                    .clipToBounds()
                    .drawBehind {
                        val clock = readClock()
                        val halo = DetailHaloRadius.toPx() * scale
                        drawGemGlow(fields, CrystalNightGemShades, center, halo, halo, alpha = 0.29f)
                        drawMagicCircle(scale, crystalMagicCircleAngles(clock))
                        drawStageParticles(clock, scale)
                    },
                contentAlignment = Alignment.Center
            ) {
                CrystalGem(
                    fields = fields,
                    shades = CrystalNightGemShades,
                    seam = CrystalNightGround.copy(alpha = 0.45f),
                    width = gemWidth,
                    sparkleKind = GemSparkleKind.Detail,
                    phaseKey = crystal.fileName,
                    readClock = readClock,
                    modifier = Modifier.graphicsLayer {
                        val clock = readClock()
                        translationY = crystalDetailFloatOffsetDp(clock, scale).dp.toPx()
                    }
                )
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
 * 点の輪と六芒星は一体で90秒で時計回りに1回転し、内の破線の輪は56秒で逆回転する（→ crystal_gallery §5.7）。
 * アニメーション無効のときは角度がどちらも0度になり、区切り1の静止した姿と一致する。何も表さない。
 */
private fun DrawScope.drawMagicCircle(scale: Float, angles: CrystalMagicCircleAngles) {
    val unit = 1.dp.toPx() * scale
    val c = center
    val ring = Color(0xFFAAC8FF)
    drawCircle(ring.copy(alpha = 0.22f), radius = 104f * unit, center = c, style = Stroke(1f * unit))

    fun triangle(points: List<Offset>, color: Color) {
        val path = Path().apply {
            moveTo(c.x + points[0].x * unit, c.y + points[0].y * unit)
            points.drop(1).forEach { lineTo(c.x + it.x * unit, c.y + it.y * unit) }
            close()
        }
        drawPath(path, color, style = Stroke(1f * unit))
    }

    rotate(degrees = angles.outerDegrees, pivot = c) {
        drawCircle(
            ring.copy(alpha = 0.30f),
            radius = 97f * unit,
            center = c,
            style = Stroke(5f * unit, pathEffect = PathEffect.dashPathEffect(floatArrayOf(1f * unit, 24f * unit)))
        )
        // モックの 220 の箱の中心（110, 110）からの差。
        triangle(listOf(Offset(0f, -78f), Offset(67.5f, 39f), Offset(-67.5f, 39f)), LogoPurple.copy(alpha = 0.38f))
        triangle(listOf(Offset(0f, 78f), Offset(-67.5f, -39f), Offset(67.5f, -39f)), Aqua.copy(alpha = 0.34f))
    }

    drawCircle(ring.copy(alpha = 0.16f), radius = 78f * unit, center = c, style = Stroke(1f * unit))

    rotate(degrees = angles.innerDegrees, pivot = c) {
        drawCircle(
            Aqua.copy(alpha = 0.32f),
            radius = 62f * unit,
            center = c,
            style = Stroke(1.2f * unit, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f * unit, 5f * unit, 2f * unit, 5f * unit)))
        )
    }
}

/** 開いた額の舞台にだけ出す、昇る光の粒（7秒周期）と瞬く星屑（3.6秒周期）。色は月光色にそろえ、分野を表さない。 */
private fun DrawScope.drawStageParticles(clock: CrystalGalleryClock, scale: Float) {
    if (!clock.animatorsEnabled) return
    val unit = 1.dp.toPx() * scale

    CrystalStageMotes.forEach { spec ->
        val frame = crystalMoteFrame(clock, spec) ?: return@forEach
        if (frame.alpha <= 0.01f) return@forEach
        val color = Color(frame.argb)
        val center = Offset(
            x = size.width * frame.xFraction + frame.driftDp * unit,
            y = size.height * frame.yFraction
        )
        val radius = (frame.radiusDp * 2.6f * unit).coerceAtLeast(1f)
        drawCircle(
            brush = Brush.radialGradient(
                0f to color.copy(alpha = frame.alpha),
                1f to color.copy(alpha = 0f),
                center = center,
                radius = radius
            ),
            radius = radius,
            center = center,
            blendMode = BlendMode.Plus
        )
    }

    CrystalStageStardust.forEach { spec ->
        val k = crystalStardustIntensity(clock, spec)
        if (k <= 0.01f) return@forEach
        val color = Color(spec.argb).copy(alpha = 0.75f * k)
        val center = Offset(size.width * spec.xFraction, size.height * spec.yFraction)
        val radius = spec.radiusDp * (0.4f + 0.8f * k) * unit
        drawSparkle(center, radius, color)
    }
}
