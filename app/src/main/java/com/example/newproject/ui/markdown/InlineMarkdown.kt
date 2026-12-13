package com.example.newproject.ui.markdown

import androidx.compose.ui.unit.em
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import com.example.newproject.domain.noteLinkOf
import com.example.newproject.domain.markdown.InlineSpan
import com.example.newproject.domain.markdown.InlineSpanKind
import com.example.newproject.domain.markdown.linkLabel
import com.example.newproject.domain.markdown.plainVisibleText
import com.example.newproject.domain.markdown.scanInlineSyntax
import com.example.newproject.ui.theme.LightAppColors

/**
 * インラインMarkdownの装飾色。
 *
 * [inlineMarkdown] は `remember{}` の中（＝非Composable）から呼ばれるため、
 * 役割トークンを直接引けない。テーマの現在値を呼び出し側で束ねて渡す。
 */
internal data class InlineMarkdownColors(
    val strikethrough: Color,
    val codeBackground: Color,
    val link: Color
) {
    companion object {
        /** テーマを持たない文脈（テスト等）用のフォールバック。 */
        val Light = InlineMarkdownColors(
            strikethrough = LightAppColors.onSurfaceSubtle,
            codeBackground = LightAppColors.inlineCodeWash,
            link = LightAppColors.readingAccent
        )
    }
}

/**
 * インラインMarkdownを [AnnotatedString] へ描く。
 *
 * **構文の解釈は自分で持たない。** どこからどこまでが1つの記法かは [scanInlineSyntax] が決め、
 * ここは種別を色・太さ・下線へ写すだけを担う。
 * **解釈を写し取って別に持つと、書き込み側（蒸留）が表示を壊す**（→ lessons L51）。
 *
 * **入れ子も描く。** `**A *B* C**` の内側の斜体を捨てると、蒸留が文を太字にした瞬間に
 * ユーザーの装飾が表示から消える。
 *
 * [linkTaps] を渡すと、ノートと見出しへのリンクを押せるようにする（→ features/note_links.md）。
 * **見た目は押せるかどうかで変えない。** どのリンクが押せるかは [noteLinkOf] が記法だけで決める。
 */
internal fun inlineMarkdown(
    text: String,
    colors: InlineMarkdownColors = InlineMarkdownColors.Light,
    linkTaps: NoteLinkTaps? = null
) = buildAnnotatedString {
    val scan = scanInlineSyntax(text)
    val escapedBackslashes = scan.escapes.mapTo(mutableSetOf()) { it.start }
    appendSpans(text, scan.spans, 0, text.length, escapedBackslashes, colors, linkTaps)
}

/** [from]〜[to] を、[spans] の範囲だけ装飾しながら描く。範囲の内側は子で描き直す。 */
private fun AnnotatedString.Builder.appendSpans(
    text: String,
    spans: List<InlineSpan>,
    from: Int,
    to: Int,
    escapedBackslashes: Set<Int>,
    colors: InlineMarkdownColors,
    linkTaps: NoteLinkTaps?
) {
    var index = from
    spans.forEach { span ->
        appendPlain(text, index, span.start, escapedBackslashes)
        withStyle(styleFor(span, colors)) {
            when (span.kind) {
                // `[[note|表示名]]` は表示名だけを出す。内側は解釈しない。見える文字は反証の一文の候補と同じ規則で決める。
                InlineSpanKind.WikiLink, InlineSpanKind.Link -> appendLink(text, span, linkTaps) {
                    append(linkLabel(text, span))
                }
                InlineSpanKind.Code -> append(text.substring(span.contentStart, span.contentEnd))
                else -> appendSpans(
                    text, span.children, span.contentStart, span.contentEnd, escapedBackslashes, colors, linkTaps
                )
            }
        }
        index = span.endExclusive
    }
    appendPlain(text, index, to, escapedBackslashes)
}

/** 押せるリンクなら押せる範囲で包み、押せないリンクはそのまま描く。 */
private fun AnnotatedString.Builder.appendLink(
    text: String,
    span: InlineSpan,
    linkTaps: NoteLinkTaps?,
    appendLabel: AnnotatedString.Builder.() -> Unit
) {
    val link = linkTaps?.let { noteLinkOf(text, span) }
    if (link == null) {
        appendLabel()
    } else {
        withLink(LinkAnnotation.Clickable(tag = NOTE_LINK_TAG) { linkTaps.open(link) }) { appendLabel() }
    }
}

private const val NOTE_LINK_TAG = "note-link"

/** 装飾の外側（→ [plainVisibleText]）。 */
private fun AnnotatedString.Builder.appendPlain(
    text: String,
    from: Int,
    to: Int,
    escapedBackslashes: Set<Int>
) {
    append(plainVisibleText(text, from, to, escapedBackslashes))
}

private fun styleFor(span: InlineSpan, colors: InlineMarkdownColors): SpanStyle = when (span.kind) {
    InlineSpanKind.BoldItalic -> SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)
    InlineSpanKind.Bold -> SpanStyle(fontWeight = FontWeight.Bold)
    InlineSpanKind.Italic -> SpanStyle(fontStyle = FontStyle.Italic)
    InlineSpanKind.Strikethrough ->
        SpanStyle(textDecoration = TextDecoration.LineThrough, color = colors.strikethrough)
    // インラインのコードは文字の背景で示し、角丸と前後の余白は付けない（字の幅が変わると、見開きが割った段落の組み直しとずれる
    // → features/note_typesetting.md 判断16）。等幅は和文の本文より大きく見えるので少し小さくする（行の高さは段落の書式が決める）。
    InlineSpanKind.Code -> SpanStyle(fontFamily = FontFamily.Monospace, fontSize = 0.85.em, background = colors.codeBackground)
    InlineSpanKind.WikiLink, InlineSpanKind.Link ->
        SpanStyle(color = colors.link, textDecoration = TextDecoration.Underline)
}
