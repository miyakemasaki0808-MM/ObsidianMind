package com.example.newproject.ui.markdown

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.example.newproject.domain.FormRole
import com.example.newproject.domain.GlossarySplit
import com.example.newproject.domain.InfoSplit

// 型の部品で、ブロックの文字の書式だけを変えるもの（→ features/note_typesetting.md §5.10）。**字は1つも変えない** —
// 選択のコピー・見開きの割り方・引用の照らし直しが同じ字を数える。縦の流しと見開きの計測・描画が同じ関数を呼ぶ。

/**
 * 用語集の1項目の文字（→ features/note_typesetting.md §5.10）。[text] は項目の表示の文字（[inlineMarkdown] の結果）で、字は1つも変えない。
 * 語（[GlossarySplit.termEnd] まで）を藍の太字の小さな字に、区切りを描かない色にし、**語と区切りを1つ目の段落、説明を2つ目の段落にする**。
 * 段落の境目で行が改まるので、語と説明が2行に分かれる。縦の流しと見開きの計測・描画が同じ文字を使う。
 * 切れ目が文字の外を指すなら、組み分けずに返す（解析と描く文字が食い違った）。
 */
internal fun glossaryText(text: AnnotatedString, split: GlossarySplit, accent: Color): AnnotatedString {
    if (split.termEnd <= 0 || split.descStart < split.termEnd || split.descStart >= text.length) return text
    return buildAnnotatedString {
        append(text)
        addStyle(SpanStyle(color = accent, fontSize = MarkdownBodyStyle.GlossaryTermSize, fontWeight = FontWeight.Bold), 0, split.termEnd)
        if (split.descStart > split.termEnd) addStyle(SpanStyle(color = Color.Transparent), split.termEnd, split.descStart)
        addStyle(ParagraphStyle(lineHeight = MarkdownBodyStyle.GlossaryTermLineHeight), 0, split.descStart)
        addStyle(ParagraphStyle(lineHeight = MarkdownBodyStyle.Paragraph.lineHeight), split.descStart, text.length)
    }
}

/**
 * 頭に採番を持つ題の文字。[text] は題の表示の文字で、[start] から [prefixLength] 字（採番）を等幅の小さな藍の字にする。
 * 採番が文字の外を指すなら書式を変えずに返す。
 */
internal fun numberedTitleText(text: AnnotatedString, prefixLength: Int, accent: Color, start: Int = 0): AnnotatedString {
    if (prefixLength <= 0 || start < 0 || start + prefixLength >= text.length) return text
    return buildAnnotatedString {
        append(text)
        addStyle(
            SpanStyle(
                color = accent,
                fontSize = MarkdownBodyStyle.TitleNumberSize,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium
            ),
            start,
            start + prefixLength
        )
    }
}

/**
 * 頭に番号を持つ見出しの文字（読書ノートの章・部と小見出し → features/note_typesetting.md §5.10）。字は1つも変えない。
 * 番号を等幅の藍の、見出しより少し小さな字にし、頭と末尾の飾りを [faint] にする。範囲が文字の外を指すなら書式を変えずに返す。
 */
internal fun headingNumberText(text: AnnotatedString, role: FormRole.HeadingNumber, accent: Color, faint: Color): AnnotatedString {
    if (role.numberStart < 0 || role.numberEnd <= role.numberStart || role.numberEnd > text.length) return text
    if (role.decorations.any { it.first < 0 || it.last >= text.length }) return text
    return buildAnnotatedString {
        append(text)
        addStyle(
            SpanStyle(
                color = accent,
                fontSize = MarkdownBodyStyle.HeadingNumberScale,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Medium
            ),
            role.numberStart,
            role.numberEnd
        )
        role.decorations.forEach { addStyle(SpanStyle(color = faint), it.first, it.last + 1) }
    }
}

/**
 * 情報カードの文字の色（項目名・ステータスの字と面）。**縦の流しと見開きの計測が同じ色で文字を作る** —
 * 見開きは計測で作った文字をそのまま描くので、計測で色を落とすと見開きだけ色が消える。
 */
internal data class InfoRowColors(val key: Color, val statusInk: Color, val statusSurface: Color) {
    companion object {
        /** 色を問わずに測るとき（画面テストの寸法の比較など）。 */
        val Unspecified = InfoRowColors(Color.Unspecified, Color.Unspecified, Color.Unspecified)
    }
}

/** [infoRowText] を [colors] で組む。 */
internal fun infoRowText(text: AnnotatedString, split: InfoSplit, colors: InfoRowColors): AnnotatedString =
    infoRowText(text, split, colors.key, colors.statusInk, colors.statusSurface)

/**
 * 情報カードの1行の文字（→ features/note_typesetting.md §5.10・判断21）。[text] は項目の表示の文字で、字は1つも変えない。
 * 項目名と区切りを小さな字にし、項目名を [keyColor]、区切りを描かない色にする。ステータスの行は、値の字に [statusSurface] の面を敷き [statusInk] の太字にする。
 * **項目名と区切りを同じ大きさで組むので、書き手が全角の空白で項目名をそろえた行は値の頭が揃う。** 縦の流しと見開きの計測・描画が同じ文字を使う。
 * 切れ目が文字の外を指すなら、組み分けずに返す。
 */
internal fun infoRowText(text: AnnotatedString, split: InfoSplit, keyColor: Color, statusInk: Color, statusSurface: Color): AnnotatedString {
    if (split.keyEnd <= 0 || split.valueStart < split.keyEnd || split.valueStart > text.length) return text
    return buildAnnotatedString {
        append(text)
        addStyle(SpanStyle(color = keyColor, fontSize = MarkdownBodyStyle.InfoKeySize), 0, split.keyEnd)
        if (split.valueStart > split.keyEnd) {
            addStyle(SpanStyle(color = Color.Transparent, fontSize = MarkdownBodyStyle.InfoKeySize), split.keyEnd, split.valueStart)
        }
        if (split.status && split.valueStart < text.length) {
            addStyle(
                SpanStyle(color = statusInk, background = statusSurface, fontSize = MarkdownBodyStyle.InfoStatusSize, fontWeight = FontWeight.Bold),
                split.valueStart,
                text.length
            )
        }
    }
}
