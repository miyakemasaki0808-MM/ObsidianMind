package com.example.newproject.ui.screen

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.newproject.model.Crystal
import com.example.newproject.model.NoteField
import com.example.newproject.model.state.CrystalLogState
import com.example.newproject.ui.CRYSTAL_GEM_HEIGHT
import com.example.newproject.ui.CRYSTAL_GEM_WIDTH
import com.example.newproject.ui.CRYSTAL_PANEL_TITLE
import com.example.newproject.ui.CrystalGemOutline
import com.example.newproject.ui.crystalListEntryLabel
import com.example.newproject.ui.crystalSourceLabel
import com.example.newproject.ui.crystalSourcesLine
import com.example.newproject.ui.icon.AppIcons
import com.example.newproject.ui.theme.AccentText
import com.example.newproject.ui.theme.CrystalNightLink
import com.example.newproject.ui.theme.CrystalNightSentence
import com.example.newproject.ui.theme.CrystalNightText
import com.example.newproject.ui.theme.CrystalNightTextMuted
import com.example.newproject.ui.theme.OnSurface
import com.example.newproject.ui.theme.OnSurfaceMuted
import com.example.newproject.ui.theme.Panel

/** 結晶のカードの文字の色。✨タブはテーマの色、一覧の額は夜の地の固定の色（→ crystal_gallery §5.5）。 */
internal class CrystalCardColors(val sentence: Color, val muted: Color, val link: Color, val sourceTitle: Color)

internal val themeCrystalCardColors: CrystalCardColors
    @Composable @ReadOnlyComposable get() = CrystalCardColors(sentence = OnSurface, muted = OnSurfaceMuted, link = AccentText, sourceTitle = OnSurface)

internal val NightCrystalCardColors = CrystalCardColors(
    sentence = CrystalNightSentence,
    muted = CrystalNightTextMuted,
    link = CrystalNightLink,
    sourceTitle = CrystalNightText
)

/**
 * ✨タブの要約の下に出す結晶の欄（→ `docs/dev/features/reflect_crystal.md` §3・§5「表示」）。
 *
 * **見出しと一覧への入口だけを出す。** 結晶の1文は一覧で読む（→ crystal_gallery §5.6）。
 * Vault に結晶が1件も無ければ何も出さない。生成中・失敗の表示は持たない（判断8）。
 * 面は要約と同じパネルを使い、見出しの前に結晶の絵を置く（要約の見出しの絵と同じ位置）。押せる行だけを
 * `AccentText` にして `›` を添え、色だけで押せることを伝えない（→ ui_design_principles §1 の 1.4.1）。
 */
@Composable
internal fun CrystalPanel(
    crystalLog: CrystalLogState,
    onOpenList: () -> Unit,
    modifier: Modifier = Modifier
) {
    val crystals = (crystalLog as? CrystalLogState.Loaded)?.crystals ?: return
    if (crystals.isEmpty()) return

    Surface(modifier = modifier.fillMaxWidth(), color = Panel, shape = RoundedCornerShape(8.dp)) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                CrystalTitleMark(color = OnSurface)
                Text(text = CRYSTAL_PANEL_TITLE, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = OnSurface)
            }
            MarkedRow(
                text = crystalListEntryLabel(crystals.size),
                mark = AppIcons.ChevronRight,
                fontSize = 13.sp,
                color = AccentText,
                modifier = Modifier.clickable(role = Role.Button, onClick = onOpenList)
            )
        }
    }
}

/**
 * 見出しの前の結晶の絵。宝石の外形を見出しの色1色で塗り、冠の帯にだけ白の映り込みを重ねる。
 * **分野を表さない** — 分野の色を使うと、どの分野の結晶かを示しているように読める（宝石の色は一覧だけが持つ）。
 * 読み上げは持たない（見出しの文字が持つ）。
 */
@Composable
private fun CrystalTitleMark(color: Color, modifier: Modifier = Modifier) {
    val width = 16.dp
    Canvas(modifier = modifier.size(width = width, height = width * CRYSTAL_GEM_HEIGHT / CRYSTAL_GEM_WIDTH).clearAndSetSemantics {}) {
        val unit = size.width / CRYSTAL_GEM_WIDTH
        fun path(points: List<Pair<Float, Float>>) = Path().apply {
            points.forEachIndexed { i, (x, y) -> if (i == 0) moveTo(x * unit, y * unit) else lineTo(x * unit, y * unit) }
            close()
        }
        drawPath(path(CrystalGemOutline), color)
        drawPath(path(listOf(10f to 4f, 34f to 4f, 42f to 14f, 2f to 14f)), Color.White.copy(alpha = 0.28f))
    }
}

/** 文字のすぐ後ろに記号を添えた、押せる行。記号は読み上げに出さない。[modifier] は押す動作と状態を持つ。 */
@Composable
private fun MarkedRow(
    text: String,
    mark: ImageVector,
    fontSize: TextUnit,
    color: Color,
    modifier: Modifier,
    fontWeight: FontWeight? = null,
    maxLines: Int = Int.MAX_VALUE
) {
    Row(
        modifier = modifier.fillMaxWidth().defaultMinSize(minHeight = 48.dp).padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = text,
            fontSize = fontSize,
            fontWeight = fontWeight,
            color = color,
            maxLines = maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false)
        )
        Icon(mark, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
    }
}

/**
 * 結晶1件。1文と「A・B から」を出し、押すと根拠（ノート名とAIへ渡した断片）を開く。
 *
 * [caption] は1文の上に出す小さな1行。
 * [onOpenSource] を渡したときだけ、根拠のノート名を押せる。[canOpen] が偽のノート
 * （改名・移動・削除で今の走査に無い）は押せない表示にする。[sourceField] が分野を返せば、開いた根拠のノート名に添える。
 */
@Composable
internal fun CrystalCard(
    crystal: Crystal,
    caption: String? = null,
    onOpenSource: ((String) -> Unit)? = null,
    canOpen: (String) -> Boolean = { false },
    sourceField: (String) -> NoteField? = { null },
    colors: CrystalCardColors = themeCrystalCardColors,
    sentenceSize: TextUnit = 14.sp
) {
    var expanded by rememberSaveable(crystal.fileName) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (caption != null) {
            Text(text = caption, fontSize = 12.sp, color = colors.muted)
        }
        Text(text = crystal.sentence, fontSize = sentenceSize, lineHeight = sentenceSize * 1.6f, color = colors.sentence)
        MarkedRow(
            text = crystalSourcesLine(crystal),
            mark = if (expanded) AppIcons.ChevronUp else AppIcons.ChevronDown,
            fontSize = 12.sp,
            color = colors.muted,
            maxLines = if (expanded) Int.MAX_VALUE else 1,
            modifier = Modifier
                .semantics { stateDescription = if (expanded) "根拠を開いています" else "根拠を閉じています" }
                .clickable(role = Role.Button) { expanded = !expanded }
        )
        if (expanded) {
            crystal.sources.forEach { source ->
                val openable = onOpenSource != null && canOpen(source.vaultRelativePath)
                val label = crystalSourceLabel(source.noteTitle, sourceField(source.vaultRelativePath))
                if (openable) {
                    MarkedRow(
                        text = label,
                        mark = AppIcons.ChevronRight,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.link,
                        modifier = Modifier.clickable(role = Role.Button) { onOpenSource?.invoke(source.vaultRelativePath) }
                    )
                } else {
                    Text(text = label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = colors.sourceTitle, modifier = Modifier.padding(top = 6.dp))
                }
                Text(text = source.fragment, fontSize = 12.sp, lineHeight = 18.sp, color = colors.muted)
            }
        }
    }
}
