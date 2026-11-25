package com.midroid.agentone.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import android.widget.Toast
import com.midroid.agentone.R

/**
 * Renders a subset of Markdown: headings (#..###), **bold**, *italic*, `inline code`,
 * bullet/numbered lists, links as plain text, and fenced ``` code blocks.
 */
@Composable
fun MarkdownText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = LocalTextStyle.current
) {
    val nodes = rememberMarkdown(text)
    SelectionContainer(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            nodes.forEach { node ->
                when (node) {
                    is MarkdownNode.Heading -> HeadingNode(node, style)
                    is MarkdownNode.Paragraph -> ParagraphNode(node, style)
                    is MarkdownNode.CodeBlock -> CodeBlockNode(node)
                    is MarkdownNode.BulletList -> BulletListNode(node, style)
                    is MarkdownNode.NumberedList -> NumberedListNode(node, style)
                }
            }
        }
    }
}

@Composable
private fun rememberMarkdown(text: String): List<MarkdownNode> {
    return androidx.compose.runtime.remember(text) { parseMarkdown(text) }
}

@Composable
private fun HeadingNode(node: MarkdownNode.Heading, baseStyle: TextStyle) {
    val text = node.spans.toPlainText()
    DirectionalBlock(text) {
        val textStyle = when (node.level) {
            1 -> MaterialTheme.typography.headlineSmall
            2 -> MaterialTheme.typography.titleLarge
            else -> MaterialTheme.typography.titleMedium
        }.copy(fontWeight = FontWeight.Bold)
        Text(
            text = spansToAnnotatedString(
                node.spans,
                inlineCodeBackground = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
            ),
            style = textStyle.merge(baseStyle.copy(textDirection = TextDirection.Content))
        )
    }
}

@Composable
private fun ParagraphNode(node: MarkdownNode.Paragraph, baseStyle: TextStyle) {
    val text = node.spans.toPlainText()
    DirectionalBlock(text) {
        Text(
            text = spansToAnnotatedString(
                node.spans,
                inlineCodeBackground = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
            ),
            style = baseStyle.copy(textDirection = TextDirection.Content)
        )
    }
}

@Composable
private fun BulletListNode(node: MarkdownNode.BulletList, baseStyle: TextStyle) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        node.items.forEach { itemSpans ->
            val itemText = itemSpans.toPlainText()
            DirectionalBlock(itemText) {
                Row {
                    Text(
                        text = "\u2022 ",
                        style = baseStyle.copy(textDirection = TextDirection.Content)
                    )
                    Text(
                        text = spansToAnnotatedString(
                            itemSpans,
                            inlineCodeBackground = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                        ),
                        style = baseStyle.copy(textDirection = TextDirection.Content)
                    )
                }
            }
        }
    }
}

@Composable
private fun NumberedListNode(node: MarkdownNode.NumberedList, baseStyle: TextStyle) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        node.items.forEachIndexed { index, itemSpans ->
            val itemText = itemSpans.toPlainText()
            DirectionalBlock(itemText) {
                Row {
                    Text(
                        text = "${index + 1}. ",
                        style = baseStyle.copy(textDirection = TextDirection.Content)
                    )
                    Text(
                        text = spansToAnnotatedString(
                            itemSpans,
                            inlineCodeBackground = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                        ),
                        style = baseStyle.copy(textDirection = TextDirection.Content)
                    )
                }
            }
        }
    }
}

@Composable
private fun CodeBlockNode(node: MarkdownNode.CodeBlock) {
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    val background = MaterialTheme.colorScheme.surfaceContainerHighest
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(background)
                .padding(vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = node.code,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        textDirection = TextDirection.Ltr
                    ),
                    modifier = Modifier.padding(12.dp),
                    softWrap = false
                )
                IconButton(
                    onClick = {
                        copyToClipboard(clipboardManager, node.code)
                        Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_copy),
                        contentDescription = null
                    )
                }
            }
        }
    }
}

private fun copyToClipboard(clipboardManager: ClipboardManager, text: String) {
    clipboardManager.setText(AnnotatedString(text))
}

private fun spansToAnnotatedString(
    spans: List<Span>,
    inlineCodeBackground: Color
): AnnotatedString {
    return buildAnnotatedString {
        spans.forEach { span ->
            when (span) {
                is Span.Plain -> append(span.text)
                is Span.Bold -> withStyle(
                    SpanStyle(fontWeight = FontWeight.Bold)
                ) { append(span.text) }
                is Span.Italic -> withStyle(
                    SpanStyle(fontStyle = FontStyle.Italic)
                ) { append(span.text) }
                is Span.InlineCode -> withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        background = inlineCodeBackground
                    )
                ) { append(span.text) }
                is Span.Link -> append(span.text)
            }
        }
    }
}

private fun List<Span>.toPlainText(): String = buildString {
    for (span in this@toPlainText) {
        append(
            when (span) {
                is Span.Plain -> span.text
                is Span.Bold -> span.text
                is Span.Italic -> span.text
                is Span.InlineCode -> span.text
                is Span.Link -> span.text
            }
        )
    }
}

@Composable
private fun DirectionalBlock(text: String, content: @Composable () -> Unit) {
    val layoutDirection = resolveTextDirection(text) ?: LocalLayoutDirection.current
    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        Box(modifier = Modifier.fillMaxWidth()) {
            content()
        }
    }
}

/**
 * Returns the dominant layout direction implied by the first strong directional
 * character in [text], or null if no strong directional character is found.
 */
fun resolveTextDirection(text: String): LayoutDirection? {
    var i = 0
    while (i < text.length) {
        val codePoint = text.codePointAt(i)
        when (Character.getDirectionality(codePoint)) {
            Character.DIRECTIONALITY_LEFT_TO_RIGHT -> return LayoutDirection.Ltr
            Character.DIRECTIONALITY_RIGHT_TO_LEFT,
            Character.DIRECTIONALITY_RIGHT_TO_LEFT_ARABIC -> return LayoutDirection.Rtl
        }
        i += Character.charCount(codePoint)
    }
    return null
}

sealed class MarkdownNode {
    data class Heading(val level: Int, val spans: List<Span>) : MarkdownNode()
    data class Paragraph(val spans: List<Span>) : MarkdownNode()
    data class CodeBlock(val code: String) : MarkdownNode()
    data class BulletList(val items: List<List<Span>>) : MarkdownNode()
    data class NumberedList(val items: List<List<Span>>) : MarkdownNode()
}

sealed class Span {
    data class Plain(val text: String) : Span()
    data class Bold(val text: String) : Span()
    data class Italic(val text: String) : Span()
    data class InlineCode(val text: String) : Span()
    data class Link(val text: String, val url: String) : Span()
}

/**
 * Pure function that parses a small subset of Markdown into a list of [MarkdownNode]s.
 * Exposed for unit testing.
 */
fun parseMarkdown(text: String): List<MarkdownNode> {
    val lines = text.lines()
    val nodes = mutableListOf<MarkdownNode>()
    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        if (line.isBlank()) {
            i++
            continue
        }
        if (line.trimStart().startsWith("```")) {
            val (code, next) = parseCodeBlock(lines, i)
            nodes.add(MarkdownNode.CodeBlock(code))
            i = next
            continue
        }
        val heading = parseHeading(line)
        if (heading != null) {
            nodes.add(heading)
            i++
            continue
        }
        val trimmed = line.trimStart()
        if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
            val (items, next) = parseBulletList(lines, i)
            nodes.add(MarkdownNode.BulletList(items))
            i = next
            continue
        }
        if (NUMBERED_REGEX.matches(trimmed)) {
            val (items, next) = parseNumberedList(lines, i)
            nodes.add(MarkdownNode.NumberedList(items))
            i = next
            continue
        }
        val paragraphLines = mutableListOf<String>()
        var j = i
        while (j < lines.size && lines[j].isNotBlank() && !isSpecialLine(lines[j])) {
            paragraphLines.add(lines[j].trim())
            j++
        }
        nodes.add(MarkdownNode.Paragraph(parseInline(paragraphLines.joinToString(" "))))
        i = j
    }
    return nodes
}

private fun parseCodeBlock(lines: List<String>, start: Int): Pair<String, Int> {
    val codeLines = mutableListOf<String>()
    var i = start + 1
    while (i < lines.size) {
        val line = lines[i]
        if (line.trimStart().startsWith("```")) {
            i++
            break
        }
        codeLines.add(line)
        i++
    }
    val code = codeLines.joinToString("\n").trimEnd()
    return code to i
}

private fun parseHeading(line: String): MarkdownNode.Heading? {
    val match = HEADING_REGEX.matchEntire(line.trim()) ?: return null
    val level = match.groupValues[1].length
    val text = match.groupValues[2].trim()
    return MarkdownNode.Heading(level, parseInline(text))
}

private fun parseBulletList(lines: List<String>, start: Int): Pair<List<List<Span>>, Int> {
    val items = mutableListOf<List<Span>>()
    var i = start
    while (i < lines.size) {
        val trimmed = lines[i].trimStart()
        if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
            val text = trimmed.substring(2).trim()
            items.add(parseInline(text))
            i++
        } else if (lines[i].isBlank()) {
            i++
        } else {
            break
        }
    }
    return items to i
}

private fun parseNumberedList(lines: List<String>, start: Int): Pair<List<List<Span>>, Int> {
    val items = mutableListOf<List<Span>>()
    var i = start
    while (i < lines.size) {
        val trimmed = lines[i].trimStart()
        val match = NUMBERED_REGEX.matchEntire(trimmed)
        if (match != null) {
            val text = match.groupValues[2].trim()
            items.add(parseInline(text))
            i++
        } else if (lines[i].isBlank()) {
            i++
        } else {
            break
        }
    }
    return items to i
}

private fun isSpecialLine(line: String): Boolean {
    val trimmed = line.trimStart()
    return trimmed.startsWith("```") ||
        HEADING_REGEX.matches(line.trim()) ||
        trimmed.startsWith("- ") ||
        trimmed.startsWith("* ") ||
        NUMBERED_REGEX.matches(trimmed)
}

fun parseInline(text: String): List<Span> {
    val spans = mutableListOf<Span>()
    var i = 0
    while (i < text.length) {
        when {
            text.startsWith("**", i) -> {
                val end = text.indexOf("**", i + 2)
                if (end != -1) {
                    spans.add(Span.Bold(text.substring(i + 2, end)))
                    i = end + 2
                } else {
                    spans.add(Span.Plain(text.substring(i, i + 2)))
                    i += 2
                }
            }
            text.startsWith("*", i) -> {
                val end = text.indexOf("*", i + 1)
                if (end != -1) {
                    spans.add(Span.Italic(text.substring(i + 1, end)))
                    i = end + 1
                } else {
                    spans.add(Span.Plain(text[i].toString()))
                    i++
                }
            }
            text.startsWith("`", i) -> {
                val end = text.indexOf("`", i + 1)
                if (end != -1) {
                    spans.add(Span.InlineCode(text.substring(i + 1, end)))
                    i = end + 1
                } else {
                    spans.add(Span.Plain(text[i].toString()))
                    i++
                }
            }
            text.startsWith("[", i) -> {
                val closeBracket = text.indexOf("]", i)
                val openParen = text.indexOf("(", closeBracket)
                val closeParen = text.indexOf(")", openParen)
                if (closeBracket != -1 && openParen == closeBracket + 1 && closeParen != -1) {
                    val linkText = text.substring(i + 1, closeBracket)
                    val url = text.substring(openParen + 1, closeParen)
                    spans.add(Span.Link(linkText, url))
                    i = closeParen + 1
                } else {
                    spans.add(Span.Plain(text[i].toString()))
                    i++
                }
            }
            else -> {
                val nextSpecial = minOfNotNegative(
                    text.indexOf("**", i),
                    text.indexOf("*", i),
                    text.indexOf("`", i),
                    text.indexOf("[", i)
                ) ?: text.length
                spans.add(Span.Plain(text.substring(i, nextSpecial)))
                i = nextSpecial
            }
        }
    }
    return spans
}

private fun minOfNotNegative(vararg indices: Int): Int? {
    return indices.filter { it >= 0 }.minOrNull()
}

private val HEADING_REGEX = Regex("^(#{1,3})\\s+(.*)$")
private val NUMBERED_REGEX = Regex("^(\\d+)\\.\\s+(.*)$")
