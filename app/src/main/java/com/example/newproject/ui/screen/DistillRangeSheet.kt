package com.example.newproject.ui.screen

import com.example.newproject.ui.component.SheetGrip
import com.example.newproject.ui.component.SheetTopShape
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.BottomSheetDefaults
import com.example.newproject.ui.component.AppButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import com.example.newproject.ui.component.AppOutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import com.example.newproject.ui.component.AppTextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newproject.model.state.DistillCandidateItem
import com.example.newproject.model.state.DistillRangeEdge
import com.example.newproject.model.state.DistillRangeEdgeMove
import com.example.newproject.model.state.DistillRangePreset
import com.example.newproject.ui.component.KeepBarsHidden
import com.example.newproject.ui.component.accentButtonColors
import com.example.newproject.ui.icon.AppIcons
import com.example.newproject.ui.theme.AccentText
import com.example.newproject.ui.theme.OnSurfaceMuted
import com.example.newproject.ui.theme.OnSurface
import com.example.newproject.ui.theme.OnSurfaceSubtle
import com.example.newproject.ui.theme.PanelChip

/** 段の表示名。**モデル側は名前を持たない**（判断だけを純関数に残す）。 */
internal fun DistillRangePreset.label(): String = when (this) {
    DistillRangePreset.Term -> "語句"
    DistillRangePreset.Clause -> "意味節"
    DistillRangePreset.Sentence -> "文全体"
}

/** 微調整ボタンの読み上げ名。**矢印だけでは何が動くか読めない。** */
internal fun DistillRangeEdgeMove.label(): String = when (this) {
    DistillRangeEdgeMove.ExpandStart -> "始点を前へ広げる"
    DistillRangeEdgeMove.ShrinkStart -> "始点を後ろへ狭める"
    DistillRangeEdgeMove.ShrinkEnd -> "終点を前へ狭める"
    DistillRangeEdgeMove.ExpandEnd -> "終点を後ろへ広げる"
}

private fun DistillRangeEdgeMove.arrow(): ImageVector =
    if (this == DistillRangeEdgeMove.ExpandStart || this == DistillRangeEdgeMove.ShrinkEnd) AppIcons.Back else AppIcons.ChevronRight

/**
 * 太字にする範囲を調整するシート。
 *
 * **閉じることが確定。** キャンセルボタンを置かない。候補そのものの範囲は必ずどれかの段に入るので
 * （→ [presetRangesFor]）、取り消しは段のボタンが兼ねる。
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DistillRangeSheet(
    item: DistillCandidateItem,
    projectedBoldRatio: Double,
    boldNotice: String?,
    isDeselectedByOverlap: Boolean,
    otherDeselectedCount: Int,
    onSelectPreset: (DistillRangePreset) -> Unit,
    onDragEdge: (DistillRangeEdge, Int, Int) -> Unit,
    onNudgeEdge: (DistillRangeEdgeMove) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = SheetTopShape,
        dragHandle = { SheetGrip() },
        scrimColor = BottomSheetDefaults.ScrimColor.copy(alpha = 0.5f)
    ) {
        KeepBarsHidden()
        DistillRangeSheetContent(
            item = item,
            projectedBoldRatio = projectedBoldRatio,
            boldNotice = boldNotice,
            isDeselectedByOverlap = isDeselectedByOverlap,
            otherDeselectedCount = otherDeselectedCount,
            onSelectPreset = onSelectPreset,
            onDragEdge = onDragEdge,
            onNudgeEdge = onNudgeEdge
        )
    }
}

/**
 * シートの中身。**`ModalBottomSheet` を開かずに描画を検査するため**に切り出してある。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DistillRangeSheetContent(
    item: DistillCandidateItem,
    projectedBoldRatio: Double,
    boldNotice: String?,
    isDeselectedByOverlap: Boolean,
    otherDeselectedCount: Int,
    onSelectPreset: (DistillRangePreset) -> Unit,
    onDragEdge: (DistillRangeEdge, Int, Int) -> Unit,
    onNudgeEdge: (DistillRangeEdgeMove) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 320.dp)
            .verticalScroll(rememberScrollState())
            .padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
    ) {
        Surface(color = PanelChip, shape = RoundedCornerShape(999.dp)) {
            Text(
                text = "太字にする範囲",
                color = OnSurface,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))

        AdjustableParentText(item = item, onDragEdge = onDragEdge)
        // つまみは行の下辺に重ねて描くので、次の行と重ならないだけの間を空ける。
        // 引ける・文の内側だけということは、つまみの形と動きで伝え、説明の文を置かない（→ system/ui_copy.md §2 の2）。
        Spacer(modifier = Modifier.height(28.dp))

        // **存在する段だけを出す。** 押せない選択肢は理由の説明を毎回要求する。
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item.availablePresets.forEach { preset ->
                val isCurrent = preset == item.currentPreset
                if (isCurrent) {
                    AppButton(
                        onClick = { onSelectPreset(preset) },
                        // 選んでいることは記号と塗りで見せ、読み上げには名前と分けて状態として渡す。
                        modifier = Modifier.heightIn(min = 48.dp).semantics { selected = true },
                        colors = accentButtonColors()
                    ) {
                        Icon(AppIcons.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(preset.label())
                    }
                } else {
                    AppOutlinedButton(
                        onClick = { onSelectPreset(preset) },
                        modifier = Modifier.heightIn(min = 48.dp).semantics { selected = false }
                    ) { Text(preset.label()) }
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))

        EdgeNudgeRow(item = item, onNudgeEdge = onNudgeEdge)
        Spacer(modifier = Modifier.height(4.dp))

        Text(
            "変更後の太字率 %.1f%%".format(projectedBoldRatio * 100.0),
            fontSize = 12.sp,
            color = if (boldNotice == null) OnSurfaceSubtle else OnSurfaceMuted
        )
        boldNotice?.let { notice ->
            Text(
                text = notice,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                // 保存できる注意なので失敗の色にしない（→ system/ui_copy.md §5）。「!」が色に頼らない印になる。
                color = OnSurfaceMuted,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }

        // **告知は状態として残す。** 一時的な通知にすると、見ていない場所の変化を
        // 見ていない間に流すことになる。次に選択集合か確定範囲が変わるまで消えない。
        //
        // **主語は開いている候補で決まる。** 理由を残して再訪できるようにした結果、
        // 外された候補自身のシートも開けるようになった。そこで件数だけを言うと、
        // 目の前の候補を「ほかの1箇所」と呼んで関係を逆に読ませる。
        overlapNotice(isDeselectedByOverlap, otherDeselectedCount)?.let { notice ->
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = notice,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = OnSurfaceMuted,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        }
    }
}

/**
 * 親文と、その上の2つのつまみ。**引いた先を寄せるのは Controller 側**で、ここは位置しか送らない。
 *
 * **[item] と [onDragEdge] は [rememberUpdatedState] を通す。** `pointerInput` は
 * キーが変わるまで同じブロックを走らせ続けるので、素で捉えると範囲を1回動かした後
 * 古い `item` を見続け、2回目以降の引きが効かなくなる（→ lessons L34）。
 */
@Composable
private fun AdjustableParentText(
    item: DistillCandidateItem,
    onDragEdge: (DistillRangeEdge, Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentItem by rememberUpdatedState(item)
    val currentOnDragEdge by rememberUpdatedState(onDragEdge)
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val handleColor = AccentText
    val density = LocalDensity.current
    val handleRadius = with(density) { 7.dp.toPx() }
    val grabSlop = with(density) { 24.dp.toPx() }

    Text(
        text = highlightedParent(item),
        fontSize = 15.sp,
        lineHeight = 26.sp,
        color = OnSurface,
        onTextLayout = { layout = it },
        modifier = modifier
            .fillMaxWidth()
            .drawWithContent {
                drawContent()
                val anchors = layout?.let { distillHandleAnchors(it, currentItem) } ?: return@drawWithContent
                listOf(anchors.first.visual, anchors.second.visual).forEach { center ->
                    // 端では半分が描画域の外へ出るので、内側へ寄せて描く。
                    drawCircle(
                        color = handleColor,
                        radius = handleRadius,
                        center = center.copy(
                            x = center.x.coerceIn(handleRadius, size.width - handleRadius)
                        )
                    )
                }
            }
            .pointerInput(item.id) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val anchors = layout?.let { distillHandleAnchors(it, currentItem) }
                        ?: return@awaitEachGesture
                    val edge = grabbedDistillEdge(
                        down.position, anchors.first.visual, anchors.second.visual
                    )
                    val anchor = if (edge == DistillRangeEdge.Start) anchors.first else anchors.second
                    // **つまみの近くで始まった押下だけを掴む。** 本文のどこでも掴むと、
                    // シートを縦に送ろうとした指が範囲を動かしてしまう。
                    if ((down.position - anchor.visual).getDistance() > grabSlop) {
                        return@awaitEachGesture
                    }
                    down.consume()
                    // **指が直前に指していた位置をジェスチャの間だけ覚える。**
                    // 渡さないと、寄せた結果から向きが推測されて端が往復する。
                    var lastOffset = currentItem.edgeOffsetInParent(edge)
                    drag(down.id) { change ->
                        change.consume()
                        val result = layout ?: return@drag
                        val hit = distillDragHitPoint(anchor.reference, down.position, change.position)
                        val offset = result.getOffsetForPosition(hit)
                        if (offset != lastOffset) {
                            currentOnDragEdge(edge, offset, lastOffset)
                            lastOffset = offset
                        }
                    }
                }
            }
    )
}

/**
 * 端を1つぶんずつ動かす矢印。**指で狙った1文字には止まれないので置いている。**
 *
 * 動かせない向きは出さずに無効化する — 4つの位置が固定されているほうが、
 * 端に着くたびにボタンが消えて並びがずれるより読める。
 */
@Composable
private fun EdgeNudgeRow(
    item: DistillCandidateItem,
    onNudgeEdge: (DistillRangeEdgeMove) -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text("始点", fontSize = 12.sp, color = OnSurfaceSubtle)
        NudgeButton(DistillRangeEdgeMove.ExpandStart, item, onNudgeEdge)
        NudgeButton(DistillRangeEdgeMove.ShrinkStart, item, onNudgeEdge)
        Spacer(modifier = Modifier.width(12.dp))
        Text("終点", fontSize = 12.sp, color = OnSurfaceSubtle)
        NudgeButton(DistillRangeEdgeMove.ShrinkEnd, item, onNudgeEdge)
        NudgeButton(DistillRangeEdgeMove.ExpandEnd, item, onNudgeEdge)
    }
}

@Composable
private fun NudgeButton(
    move: DistillRangeEdgeMove,
    item: DistillCandidateItem,
    onNudgeEdge: (DistillRangeEdgeMove) -> Unit
) {
    AppTextButton(
        onClick = { onNudgeEdge(move) },
        enabled = move in item.availableEdgeMoves,
        contentPadding = PaddingValues(horizontal = 4.dp),
        modifier = Modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 48.dp)
            .semantics { contentDescription = move.label() }
    ) { Icon(move.arrow(), contentDescription = null, modifier = Modifier.size(20.dp)) }
}

/**
 * 掴む端を**1回だけ決める。**
 *
 * 引いている途中で近いほうを選び直すと、範囲が潰れる手前で反対の端へ乗り換わり、
 * 指を動かしていないのに別の端が動き出す。同距離なら始点を採る（左から読むため）。
 */
internal fun grabbedDistillEdge(
    touch: Offset,
    startHandle: Offset,
    endHandle: Offset
): DistillRangeEdge =
    if ((touch - startHandle).getDistanceSquared() <= (touch - endHandle).getDistanceSquared()) {
        DistillRangeEdge.Start
    } else {
        DistillRangeEdge.End
    }

/** 親文の中でのこの端の位置。ドラッグの起点に使う。 */
internal fun DistillCandidateItem.edgeOffsetInParent(edge: DistillRangeEdge): Int = when (edge) {
    DistillRangeEdge.Start -> boldStartInParent
    DistillRangeEdge.End -> boldEndInParent
}

/**
 * つまみ1つ分の座標。**描く点と、文字へ当てる点を分ける。**
 *
 * [visual] は行の下辺。つまみらしく見えるのはここだが、**行の下辺は次の行の上辺でもある**ので、
 * この座標をそのまま `getOffsetForPosition` へ渡すと**次の行の文字として解決される**。
 * 折り返した親文でつまみを横へ引いただけで範囲が次行へ飛ぶのはこれが原因だった。
 * [reference] は文字の縦中央で、当て先の計算にはこちらを使う。
 */
internal data class DistillHandleAnchor(val visual: Offset, val reference: Offset)

/**
 * 両端のつまみ。**始点は確定範囲の左端、終点は右端。**
 *
 * 範囲が空なら `null`（つまみを出さない）。確定範囲は必ず1文字以上あるので通常は起きないが、
 * 親文が空の入力で `getBoundingBox` が落ちるのを避ける。
 */
internal fun distillHandleAnchors(
    layout: TextLayoutResult,
    item: DistillCandidateItem
): Pair<DistillHandleAnchor, DistillHandleAnchor>? {
    val parentLength = item.parentText.length
    val start = item.boldStartInParent.coerceIn(0, parentLength)
    val end = item.boldEndInParent.coerceIn(start, parentLength)
    if (end <= start) return null
    val startBox = layout.getBoundingBox(start)
    val endBox = layout.getBoundingBox(end - 1)
    return DistillHandleAnchor(
        visual = Offset(startBox.left, startBox.bottom),
        reference = Offset(startBox.left, startBox.center.y)
    ) to DistillHandleAnchor(
        visual = Offset(endBox.right, endBox.bottom),
        reference = Offset(endBox.right, endBox.center.y)
    )
}

/**
 * 引いている間の当て先。**掴んだ点と文字上の参照点の差を保つ。**
 *
 * 指がつまみのどこを掴んだかに関わらず、**当て先は文字の上から動き始める**。
 * 横へ引けば同じ行の隣の文字へ、行の高さぶん縦へ引けば次の行へ移る。
 */
internal fun distillDragHitPoint(reference: Offset, grabbedAt: Offset, current: Offset): Offset =
    reference + (current - grabbedAt)

/**
 * 重なり解消の告知。**開いている候補との関係で文言が変わる。**
 *
 * 自分が外された側なら「ほか」と呼ばない。両方に当てはまるときは、
 * シートが説明すべき相手＝開いている候補自身を優先する。
 */
internal fun overlapNotice(isDeselectedByOverlap: Boolean, otherDeselectedCount: Int): String? = when {
    isDeselectedByOverlap -> "! この箇所は範囲が重なるため、選択が外れています。"
    otherDeselectedCount > 0 -> "! 重なるため、ほかの${otherDeselectedCount}箇所の選択を外しました。"
    else -> null
}

/**
 * 太字率が目安を超えたときの警告。**保存は止めない**（→ reflect_distill 判断21）。
 *
 * チェックが1つも無いのに超えているのは、既にある太字だけで目安を超えたノートである。
 */
internal fun distillBoldNotice(isWithinBoldLimit: Boolean, selectedCount: Int): String? = when {
    isWithinBoldLimit -> null
    selectedCount == 0 -> "! 既にある太字だけで多めです。足したい箇所は自分でチェックできます"
    else -> "! 太字が多めです。このまま保存できます"
}

/**
 * 親文のうち、確定範囲だけを太字＋下線で示す。
 *
 * **色だけの手がかりにしない**（→ `docs/dev/system/ui_design_principles.md` §1）。
 * 太字と下線の両方を掛けるのは、灰色にしても範囲が伝わるようにするためである。
 */
internal fun highlightedParent(item: DistillCandidateItem) = buildAnnotatedString {
    val parent = item.parentText
    val start = item.boldStartInParent.coerceIn(0, parent.length)
    val end = item.boldEndInParent.coerceIn(start, parent.length)
    append(parent.substring(0, start))
    withStyle(
        SpanStyle(
            fontWeight = FontWeight.Bold,
            textDecoration = TextDecoration.Underline
        )
    ) { append(parent.substring(start, end)) }
    append(parent.substring(end))
}
