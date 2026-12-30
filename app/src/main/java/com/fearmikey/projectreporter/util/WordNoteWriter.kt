package com.fearmikey.projectreporter.util

import org.apache.poi.xwpf.usermodel.XWPFAbstractNum
import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.apache.poi.xwpf.usermodel.XWPFNumbering
import org.apache.poi.xwpf.usermodel.XWPFParagraph
import org.apache.poi.xwpf.usermodel.XWPFRun
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTAbstractNum
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageMar
import org.openxmlformats.schemas.wordprocessingml.x2006.main.CTPageSz
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STJc
import org.openxmlformats.schemas.wordprocessingml.x2006.main.STNumberFormat
import java.math.BigInteger

/**
 * Writes note blocks into a Word document as real Word lists: bullets and numbers use Word's
 * own numbering (so Word continues, indents and renumbers them like any list); checklist items
 * are paragraphs starting with a ☐/☑ glyph run. Kept free of Android types so the output is
 * checked by JVM tests.
 */
class WordNoteWriter(private val document: XWPFDocument) {
    private val numbering: XWPFNumbering = document.numbering ?: document.createNumbering()
    private var bulletNumId: BigInteger? = null
    private var decimalAbstractId: BigInteger? = null
    private var abstractCount = 0

    /** Numbering instance per numbered run of the note being written. */
    private val runNumIds = HashMap<Int, BigInteger>()

    /** Adds the blocks of one note. [style] formats every run (font, size, color). */
    fun writeNote(blocks: List<NoteBlock>, style: (XWPFRun) -> Unit) {
        runNumIds.clear()
        for (block in blocks) {
            when (block) {
                is NoteBlock.Blank -> document.createParagraph().apply { spacingAfter = 0 }
                is NoteBlock.Paragraph -> document.createParagraph().apply {
                    spacingAfter = 60
                    run(this, block.text, style)
                }
                is NoteBlock.Bullet -> document.createParagraph().apply {
                    spacingAfter = 40
                    numID = bulletNumId()
                    setNumILvl(BigInteger.valueOf(block.level.toLong()))
                    run(this, block.text, style)
                }
                is NoteBlock.Numbered -> document.createParagraph().apply {
                    spacingAfter = 40
                    numID = runNumIds.getOrPut(block.run) { newDecimalNum(block.start) }
                    setNumILvl(BigInteger.valueOf(block.level.toLong()))
                    run(this, block.text, style)
                }
                is NoteBlock.Check -> document.createParagraph().apply {
                    spacingAfter = 40
                    indentationLeft = INDENT_STEP * (block.level + 1)
                    indentationHanging = HANGING
                    run(this, if (block.checked) "☑" else "☐", style).addTab()
                    run(this, block.text, style)
                }
            }
        }
    }

    private fun run(p: XWPFParagraph, text: String, style: (XWPFRun) -> Unit): XWPFRun =
        p.createRun().apply {
            style(this)
            if (text.isNotEmpty()) setText(text)
        }

    private fun bulletNumId(): BigInteger = bulletNumId ?: run {
        val abstractId = addAbstract(STNumberFormat.BULLET) { level -> BULLET_GLYPHS[level % BULLET_GLYPHS.size] }
        numbering.addNum(abstractId).also { bulletNumId = it }
    }

    /** A new numbering instance (restarting at [start]) for one numbered list. */
    private fun newDecimalNum(start: Int): BigInteger {
        val abstractId = decimalAbstractId ?: addAbstract(STNumberFormat.DECIMAL) { level -> "%${level + 1}." }
            .also { decimalAbstractId = it }
        val numId = numbering.addNum(abstractId)
        numbering.getNum(numId).ctNum.addNewLvlOverride().apply {
            ilvl = BigInteger.ZERO
            addNewStartOverride().`val` = BigInteger.valueOf(start.toLong())
        }
        return numId
    }

    private fun addAbstract(format: STNumberFormat.Enum, text: (Int) -> String): BigInteger {
        val id = BigInteger.valueOf((ABSTRACT_ID_BASE + abstractCount++).toLong())
        val abstract = CTAbstractNum.Factory.newInstance().apply {
            abstractNumId = id
            for (level in 0..MAX_LEVEL) {
                addNewLvl().apply {
                    ilvl = BigInteger.valueOf(level.toLong())
                    addNewStart().`val` = BigInteger.ONE
                    addNewNumFmt().`val` = format
                    addNewLvlText().`val` = text(level)
                    addNewLvlJc().`val` = STJc.LEFT
                    addNewPPr().addNewInd().apply {
                        left = BigInteger.valueOf((INDENT_STEP * (level + 1)).toLong())
                        hanging = BigInteger.valueOf(HANGING.toLong())
                    }
                }
            }
        }
        return numbering.addAbstractNum(XWPFAbstractNum(abstract, numbering))
    }

    companion object {
        /** Indent per list level and hanging width, in twips (1/1440 inch). */
        const val INDENT_STEP = 360
        const val HANGING = 260
        private const val MAX_LEVEL = 4
        private const val ABSTRACT_ID_BASE = 10
        private val BULLET_GLYPHS = listOf("•", "◦", "▪")

        /** Sets the document's page size with 0.75 inch margins (header/footer at 0.4 inch). */
        fun setPageSize(document: XWPFDocument, pageSize: ReportPageSize) {
            val body = document.document.body
            val sectPr = if (body.isSetSectPr) body.sectPr else body.addNewSectPr()
            val size: CTPageSz = if (sectPr.isSetPgSz) sectPr.pgSz else sectPr.addNewPgSz()
            size.w = BigInteger.valueOf(pageSize.widthTwips.toLong())
            size.h = BigInteger.valueOf(pageSize.heightTwips.toLong())
            val margin: CTPageMar = if (sectPr.isSetPgMar) sectPr.pgMar else sectPr.addNewPgMar()
            margin.top = BigInteger.valueOf(1080)
            margin.bottom = BigInteger.valueOf(1080)
            margin.left = BigInteger.valueOf(1080)
            margin.right = BigInteger.valueOf(1080)
            margin.header = BigInteger.valueOf(576)
            margin.footer = BigInteger.valueOf(576)
        }
    }
}
