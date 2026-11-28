package com.example.newproject.ui.markdown

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.example.newproject.domain.GlossarySplit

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
