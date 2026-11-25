package com.midroid.agentone

import androidx.compose.ui.unit.LayoutDirection
import com.midroid.agentone.ui.MarkdownNode
import com.midroid.agentone.ui.Span
import com.midroid.agentone.ui.parseInline
import com.midroid.agentone.ui.parseMarkdown
import com.midroid.agentone.ui.resolveTextDirection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkdownParserTest {

    @Test
    fun `parseMarkdown parses fenced code block`() {
        val text = "```kotlin\nval x = 1\n```"
        val nodes = parseMarkdown(text)
        assertEquals(1, nodes.size)
        assertTrue(nodes[0] is MarkdownNode.CodeBlock)
        assertEquals("val x = 1", (nodes[0] as MarkdownNode.CodeBlock).code)
    }

    @Test
    fun `parseMarkdown parses heading`() {
        val text = "## Hello world"
        val nodes = parseMarkdown(text)
        assertEquals(1, nodes.size)
        val heading = nodes[0] as MarkdownNode.Heading
        assertEquals(2, heading.level)
        assertEquals("Hello world", (heading.spans.single() as Span.Plain).text)
    }

    @Test
    fun `parseMarkdown parses bullet list`() {
        val text = "- First\n- Second"
        val nodes = parseMarkdown(text)
        assertEquals(1, nodes.size)
        val list = nodes[0] as MarkdownNode.BulletList
        assertEquals(2, list.items.size)
        assertEquals("First", (list.items[0].single() as Span.Plain).text)
        assertEquals("Second", (list.items[1].single() as Span.Plain).text)
    }

    @Test
    fun `parseMarkdown parses numbered list`() {
        val text = "1. First\n2. Second"
        val nodes = parseMarkdown(text)
        assertEquals(1, nodes.size)
        val list = nodes[0] as MarkdownNode.NumberedList
        assertEquals(2, list.items.size)
        assertEquals("First", (list.items[0].single() as Span.Plain).text)
        assertEquals("Second", (list.items[1].single() as Span.Plain).text)
    }

    @Test
    fun `parseInline parses bold`() {
        val spans = parseInline("**bold** text")
        assertEquals(2, spans.size)
        assertEquals("bold", (spans[0] as Span.Bold).text)
        assertEquals(" text", (spans[1] as Span.Plain).text)
    }

    @Test
    fun `parseInline parses italic`() {
        val spans = parseInline("*italic* text")
        assertEquals(2, spans.size)
        assertEquals("italic", (spans[0] as Span.Italic).text)
        assertEquals(" text", (spans[1] as Span.Plain).text)
    }

    @Test
    fun `parseInline parses inline code`() {
        val spans = parseInline("`code` text")
        assertEquals(2, spans.size)
        assertEquals("code", (spans[0] as Span.InlineCode).text)
        assertEquals(" text", (spans[1] as Span.Plain).text)
    }

    @Test
    fun `parseInline parses link as plain text`() {
        val spans = parseInline("[AgentOne](https://example.com)")
        assertEquals(1, spans.size)
        val link = spans[0] as Span.Link
        assertEquals("AgentOne", link.text)
        assertEquals("https://example.com", link.url)
    }

    @Test
    fun `parseInline parses mixed bold and italic`() {
        val spans = parseInline("**bold** and *italic*")
        assertEquals(3, spans.size)
        assertEquals("bold", (spans[0] as Span.Bold).text)
        assertEquals(" and ", (spans[1] as Span.Plain).text)
        assertEquals("italic", (spans[2] as Span.Italic).text)
    }

    @Test
    fun `resolveTextDirection returns Ltr for English`() {
        assertEquals(LayoutDirection.Ltr, resolveTextDirection("Hello world"))
    }

    @Test
    fun `resolveTextDirection returns Rtl for Arabic`() {
        assertEquals(LayoutDirection.Rtl, resolveTextDirection("مرحبا بالعالم"))
    }

    @Test
    fun `resolveTextDirection returns Rtl for Hebrew`() {
        assertEquals(LayoutDirection.Rtl, resolveTextDirection("שלום עולם"))
    }

    @Test
    fun `resolveTextDirection returns null for neutral text`() {
        assertNull(resolveTextDirection("12345 !@#$%"))
    }

    @Test
    fun `resolveTextDirection returns Ltr when English precedes Arabic`() {
        assertEquals(LayoutDirection.Ltr, resolveTextDirection("Hello مرحبا"))
    }

    @Test
    fun `resolveTextDirection returns Rtl when Arabic precedes English`() {
        assertEquals(LayoutDirection.Rtl, resolveTextDirection("مرحبا Hello"))
    }

    @Test
    fun `resolveTextDirection returns null for empty string`() {
        assertNull(resolveTextDirection(""))
    }
}
