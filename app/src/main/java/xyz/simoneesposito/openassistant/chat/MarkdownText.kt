/*
 * SPDX-FileCopyrightText: 2026 Simone Esposito
 * SPDX-License-Identifier: Apache-2.0
 */

package xyz.simoneesposito.openassistant.chat

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp

@Composable
fun MarkdownText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    style: androidx.compose.ui.text.TextStyle = MaterialTheme.typography.bodyMedium
) {
    val codeBackground = MaterialTheme.colorScheme.surfaceContainerHighest
    val annotated = parseMarkdown(text, color, codeBackground)
    androidx.compose.material3.Text(
        text = annotated,
        modifier = modifier,
        style = style
    )
}

private fun parseMarkdown(
    input: String,
    textColor: Color,
    codeBackground: Color
): AnnotatedString {
    val codeBlockRegex = Regex("```(?:\\w*\\n)?([\\s\\S]*?)```")
    val parts = mutableListOf<Pair<String, Boolean>>()
    var lastEnd = 0
    for (match in codeBlockRegex.findAll(input)) {
        if (match.range.first > lastEnd) {
            parts.add(input.substring(lastEnd, match.range.first) to false)
        }
        parts.add(match.groupValues[1].trimEnd() to true)
        lastEnd = match.range.last + 1
    }
    if (lastEnd < input.length) {
        parts.add(input.substring(lastEnd) to false)
    }

    return buildAnnotatedString {
        for ((text, isCodeBlock) in parts) {
            if (isCodeBlock) {
                withStyle(SpanStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 13.sp,
                    background = codeBackground
                )) {
                    append(text)
                }
            } else {
                appendInlineMarkdown(text, textColor)
            }
        }
    }
}

private fun AnnotatedString.Builder.appendInlineMarkdown(text: String, textColor: Color) {
    // Pattern order matters: bold+italic first, then bold, italic, strikethrough, inline code
    val inlineRegex = Regex(
        "(?<bolditalic>\\*\\*\\*(.+?)\\*\\*\\*)" +
        "|(?<bold>\\*\\*(.+?)\\*\\*)" +
        "|(?<italic>\\*(.+?)\\*)" +
        "|(?<strike>~~(.+?)~~)" +
        "|(?<code>`([^`]+)`)"
    )

    var lastEnd = 0
    for (match in inlineRegex.findAll(text)) {
        if (match.range.first > lastEnd) {
            append(text.substring(lastEnd, match.range.first))
        }

        val fullMatch = match.value
        when {
            fullMatch.startsWith("***") -> {
                val content = match.groupValues[2]
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic)) {
                    append(content)
                }
            }
            fullMatch.startsWith("**") -> {
                val content = match.groupValues[4]
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(content)
                }
            }
            fullMatch.startsWith("*") -> {
                val content = match.groupValues[6]
                withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(content)
                }
            }
            fullMatch.startsWith("~~") -> {
                val content = match.groupValues[8]
                withStyle(SpanStyle(textDecoration = TextDecoration.LineThrough)) {
                    append(content)
                }
            }
            fullMatch.startsWith("`") -> {
                val content = match.groupValues[10]
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace, fontSize = 13.sp)) {
                    append(content)
                }
            }
        }
        lastEnd = match.range.last + 1
    }
    if (lastEnd < text.length) {
        append(text.substring(lastEnd))
    }
}
