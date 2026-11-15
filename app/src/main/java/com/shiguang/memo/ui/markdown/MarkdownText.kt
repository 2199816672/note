package com.shiguang.memo.ui.markdown

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import org.commonmark.node.AbstractVisitor
import org.commonmark.node.BulletList
import org.commonmark.node.Code
import org.commonmark.node.Document
import org.commonmark.node.Emphasis
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Heading
import org.commonmark.node.Link
import org.commonmark.node.ListItem
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.StrongEmphasis
import org.commonmark.node.Text
import org.commonmark.node.ThematicBreak
import org.commonmark.parser.Parser

private val parser = Parser.builder().build()

/**
 * 轻量 Markdown 渲染：将常见语法（标题/粗体/斜体/删除线/行内代码/代码块/
 * 列表/链接/分割线）解析为带样式的 AnnotatedString。
 */
@Composable
fun MarkdownText(
    markdown: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyMedium
) {
    val primary = MaterialTheme.colorScheme.primary
    val codeBg = MaterialTheme.colorScheme.surfaceVariant
    val annotated = remember(markdown, primary, codeBg) {
        buildMarkdown(markdown, primary, codeBg)
    }
    androidx.compose.material3.Text(text = annotated, modifier = modifier, style = style)
}

private fun buildMarkdown(
    text: String,
    linkColor: Color,
    codeBg: Color
): AnnotatedString = buildAnnotatedString {
    val node = parser.parse(text)
    val visitor = MarkdownVisitor(this, linkColor, codeBg)
    node.accept(visitor)
}

private class MarkdownVisitor(
    private val builder: AnnotatedString.Builder,
    private val linkColor: Color,
    private val codeBg: Color
) : AbstractVisitor() {

    override fun visit(node: Text) {
        builder.append(node.literal ?: "")
    }

    override fun visit(node: SoftLineBreak) {
        builder.append(" ")
    }

    override fun visit(node: HardLineBreak) {
        builder.append("\n")
    }

    override fun visit(node: StrongEmphasis) {
        builder.pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
        visitChildren(node)
        builder.pop()
    }

    override fun visit(node: Emphasis) {
        builder.pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
        visitChildren(node)
        builder.pop()
    }

    override fun visit(node: Code) {
        builder.pushStyle(
            SpanStyle(
                fontFamily = FontFamily.Monospace,
                background = codeBg,
                color = linkColor
            )
        )
        builder.append(node.literal ?: "")
        builder.pop()
    }

    override fun visit(node: Heading) {
        val size = when (node.level) {
            1 -> 22
            2 -> 19
            3 -> 17
            else -> 15
        }
        builder.pushStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = size.sp))
        visitChildren(node)
        builder.pop()
        builder.append("\n")
    }

    override fun visit(node: Paragraph) {
        visitChildren(node)
        builder.append("\n")
    }

    override fun visit(node: BulletList) {
        var child = node.firstChild
        while (child != null) {
            if (child is ListItem) {
                builder.append("•  ")
                visitChildren(child)
                builder.append("\n")
            }
            child = child.next
        }
    }

    override fun visit(node: OrderedList) {
        var index = 1
        var child = node.firstChild
        while (child != null) {
            if (child is ListItem) {
                builder.append("$index.  ")
                visitChildren(child)
                builder.append("\n")
                index++
            }
            child = child.next
        }
    }

    override fun visit(node: Link) {
        builder.pushStyle(
            SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline)
        )
        visitChildren(node)
        builder.pop()
    }

    override fun visit(node: ThematicBreak) {
        builder.append("\n—————\n")
    }

    override fun visit(node: FencedCodeBlock) {
        builder.pushStyle(
            SpanStyle(
                fontFamily = FontFamily.Monospace,
                background = codeBg,
                color = linkColor
            )
        )
        builder.append(node.literal ?: "")
        builder.pop()
        builder.append("\n")
    }

    override fun visit(node: Document) {
        visitChildren(node)
    }
}
