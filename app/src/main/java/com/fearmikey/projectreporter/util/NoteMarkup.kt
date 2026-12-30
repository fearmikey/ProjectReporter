package com.fearmikey.projectreporter.util

import com.fearmikey.projectreporter.ui.component.NoteFormatter
import com.fearmikey.projectreporter.ui.component.NoteListStyle

/**
 * A note's plain-text markup (see [NoteFormatter]: `- ` bullets, `1. ` numbers, `☐ `/`☑ `
 * checklist items) split into blocks, so the PDF and Word exports can draw real lists instead
 * of printing the raw prefixes.
 */
sealed class NoteBlock {
    abstract val text: String

    data class Paragraph(override val text: String) : NoteBlock()

    /** An empty line inside the note (kept as a small gap). */
    data object Blank : NoteBlock() {
        override val text: String = ""
    }

    data class Bullet(override val text: String, val level: Int) : NoteBlock()

    /**
     * A numbered item. [run] counts the separate numbered lists inside one note (0, 1, …): an
     * item after a plain line starts a new list, which in Word needs its own numbering instance.
     * [start] is the number of the run's first item, so a list typed from "3." keeps its numbers.
     */
    data class Numbered(override val text: String, val level: Int, val number: Int, val run: Int, val start: Int) : NoteBlock()

    data class Check(override val text: String, val level: Int, val checked: Boolean) : NoteBlock()
}

object NoteMarkup {
    private const val MAX_LEVEL = 4

    fun parse(content: String): List<NoteBlock> {
        val lines = content.trim('\n', '\r').replace("\r\n", "\n").split('\n')
        val blocks = ArrayList<NoteBlock>(lines.size)
        var run = -1
        var runStart = 0
        var inNumberedRun = false
        for (raw in lines) {
            val line = raw.trimEnd()
            val prefix = NoteFormatter.parsePrefix(line)
            if (prefix == null) {
                inNumberedRun = false
                blocks += if (line.isBlank()) NoteBlock.Blank else NoteBlock.Paragraph(line.trim())
                continue
            }
            val level = levelOf(prefix.indent)
            val text = line.substring(prefix.length).trim()
            when (prefix.style) {
                NoteListStyle.BULLET -> blocks += NoteBlock.Bullet(text, level)
                NoteListStyle.CHECKLIST -> blocks += NoteBlock.Check(text, level, prefix.isChecked)
                NoteListStyle.NUMBERED -> {
                    val number = prefix.number ?: 1
                    if (!inNumberedRun) {
                        run++
                        runStart = number
                        inNumberedRun = true
                    }
                    blocks += NoteBlock.Numbered(text, level, number, run, runStart)
                    continue
                }
            }
            inNumberedRun = false
        }
        // Drop blank lines at the edges and collapse repeated blanks.
        return blocks
            .filterIndexed { i, b -> b !is NoteBlock.Blank || (i > 0 && blocks[i - 1] !is NoteBlock.Blank) }
            .dropWhile { it is NoteBlock.Blank }
            .dropLastWhile { it is NoteBlock.Blank }
    }

    /** Two spaces or one tab per nesting level. */
    private fun levelOf(indent: String): Int {
        val width = indent.fold(0) { acc, c -> acc + if (c == '\t') 2 else 1 }
        return (width / 2).coerceAtMost(MAX_LEVEL)
    }

    /** The marker the PDF draws in front of a list item ("1." for numbers, the glyph for checkboxes). */
    fun marker(block: NoteBlock): String? = when (block) {
        is NoteBlock.Numbered -> "${block.number}."
        is NoteBlock.Check -> if (block.checked) "☑" else "☐"
        is NoteBlock.Bullet -> "•"
        else -> null
    }

    fun level(block: NoteBlock): Int = when (block) {
        is NoteBlock.Bullet -> block.level
        is NoteBlock.Numbered -> block.level
        is NoteBlock.Check -> block.level
        else -> 0
    }
}
