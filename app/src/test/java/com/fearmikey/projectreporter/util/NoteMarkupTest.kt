package com.fearmikey.projectreporter.util

import org.apache.poi.xwpf.usermodel.XWPFDocument
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

class NoteMarkupTest {

    // The note Priya typed in the persona test (bullets, numbers and a checklist in one note).
    private val mixed = """
        VFD and electrical
        - VFD 1 fault log: 2x overcurrent
        - VFD 2 fan noisy, replace
        Readings:
        1. L1 = 478V
        2. L2 = 481V
        3. L3 = 476V (checked)

        Pump 1 pre-start checklist
        ☐ Verify LOTO removed
        ☑ Rotate shaft by hand
    """.trimIndent()

    @Test
    fun parsesEveryListKindWithoutItsPrefix() {
        val blocks = NoteMarkup.parse(mixed)
        assertEquals(NoteBlock.Paragraph("VFD and electrical"), blocks[0])
        assertEquals(NoteBlock.Bullet("VFD 1 fault log: 2x overcurrent", 0), blocks[1])
        assertEquals(NoteBlock.Bullet("VFD 2 fan noisy, replace", 0), blocks[2])
        assertEquals(NoteBlock.Paragraph("Readings:"), blocks[3])
        assertEquals(NoteBlock.Numbered("L1 = 478V", 0, 1, run = 0, start = 1), blocks[4])
        assertEquals(NoteBlock.Numbered("L3 = 476V (checked)", 0, 3, run = 0, start = 1), blocks[6])
        assertEquals(NoteBlock.Blank, blocks[7])
        assertEquals(NoteBlock.Check("Verify LOTO removed", 0, checked = false), blocks[9])
        assertEquals(NoteBlock.Check("Rotate shaft by hand", 0, checked = true), blocks[10])
        assertEquals(11, blocks.size)
        // No block keeps a raw list prefix, so nothing can print a second bullet.
        blocks.forEach { b -> assertFalse(b.text, b.text.startsWith("- ") || b.text.startsWith("• ") || b.text.startsWith("☐")) }
    }

    @Test
    fun separateNumberedListsGetSeparateRunsAndKeepTheirStart() {
        val blocks = NoteMarkup.parse("1. a\n2. b\nnote\n3. c\n4. d\n\n7. e").filterIsInstance<NoteBlock.Numbered>()
        assertEquals(listOf(0, 0, 1, 1, 2), blocks.map { it.run })
        assertEquals(listOf(1, 1, 3, 3, 7), blocks.map { it.start })
    }

    @Test
    fun bulletVariantsAndIndentLevels() {
        val blocks = NoteMarkup.parse("• one\n* two\n  - nested\n\t- tab nested\n      - deep")
        assertEquals(listOf(0, 0, 1, 1, 3), blocks.map { NoteMarkup.level(it) })
        assertTrue(blocks.all { it is NoteBlock.Bullet })
        assertEquals("•", NoteMarkup.marker(blocks[0]))
    }

    @Test
    fun blankLinesAreTrimmedAndCollapsed() {
        val blocks = NoteMarkup.parse("\n\nfirst\n\n\n\nsecond\n\n")
        assertEquals(listOf(NoteBlock.Paragraph("first"), NoteBlock.Blank, NoteBlock.Paragraph("second")), blocks)
        assertTrue(NoteMarkup.parse("   ").isEmpty())
        assertEquals(listOf(NoteBlock.Paragraph("a")), NoteMarkup.parse("a\n\n "))
    }

    @Test
    fun markersForThePdf() {
        assertEquals("2.", NoteMarkup.marker(NoteBlock.Numbered("x", 0, 2, 0, 1)))
        assertEquals("☐", NoteMarkup.marker(NoteBlock.Check("x", 0, false)))
        assertEquals("☑", NoteMarkup.marker(NoteBlock.Check("x", 0, true)))
        assertNull(NoteMarkup.marker(NoteBlock.Paragraph("x")))
    }

    // --- Word output --------------------------------------------------------------------------

    private fun buildDocx(vararg notes: String, pageSize: ReportPageSize = ReportPageSize.LETTER): ByteArray {
        val out = ByteArrayOutputStream()
        XWPFDocument().use { doc ->
            WordNoteWriter.setPageSize(doc, pageSize)
            val writer = WordNoteWriter(doc)
            notes.forEach { writer.writeNote(NoteMarkup.parse(it)) { run -> run.fontSize = 10 } }
            doc.write(out)
        }
        return out.toByteArray()
    }

    private fun entry(docx: ByteArray, name: String): String {
        ZipInputStream(ByteArrayInputStream(docx)).use { zip ->
            while (true) {
                val e = zip.nextEntry ?: break
                if (e.name == name) return zip.readBytes().toString(Charsets.UTF_8)
            }
        }
        error("$name missing")
    }

    @Test
    fun wordGetsRealBulletAndNumberedLists() {
        val docx = buildDocx(mixed)
        val numbering = entry(docx, "word/numbering.xml")
        assertTrue(numbering, numbering.contains("w:val=\"bullet\""))
        assertTrue(numbering, numbering.contains("w:val=\"decimal\""))
        assertTrue(numbering, numbering.contains("w:val=\"%1.\""))

        XWPFDocument(ByteArrayInputStream(docx)).use { doc ->
            val paras = doc.paragraphs
            val bullet = paras.first { it.text == "VFD 1 fault log: 2x overcurrent" }
            val number = paras.first { it.text == "L1 = 478V" }
            val number3 = paras.first { it.text == "L3 = 476V (checked)" }
            val plain = paras.first { it.text == "Readings:" }
            val check = paras.first { it.text.contains("Verify LOTO removed") }
            assertTrue(bullet.numID != null)
            assertTrue(number.numID != null)
            assertNotEquals(bullet.numID, number.numID)
            assertEquals(number.numID, number3.numID)
            assertNull(plain.numID)
            // Checklist items: glyph run + text, no Word numbering (so no extra bullet).
            assertNull(check.numID)
            assertEquals("☐\tVerify LOTO removed", check.text)
            assertTrue(paras.any { it.text == "☑\tRotate shaft by hand" })
            // The raw markup never reaches the document.
            assertFalse(paras.any { it.text.startsWith("- ") || it.text.startsWith("1. ") })
            assertEquals("bullet", doc.numbering.getAbstractNum(doc.numbering.getAbstractNumID(bullet.numID))
                .ctAbstractNum.getLvlArray(0).numFmt.`val`.toString())
        }
    }

    @Test
    fun eachNumberedListRestartsAtItsOwnNumber() {
        val docx = buildDocx("1. a\n2. b", "1. c\n2. d", "5. e")
        XWPFDocument(ByteArrayInputStream(docx)).use { doc ->
            val ids = listOf("a", "b", "c", "d", "e").map { t -> doc.paragraphs.first { it.text == t }.numID }
            assertEquals(ids[0], ids[1])
            assertNotEquals(ids[1], ids[2])
            assertEquals(ids[2], ids[3])
            assertNotEquals(ids[3], ids[4])
            val start = doc.numbering.getNum(ids[4]).ctNum.getLvlOverrideArray(0).startOverride.`val`.toInt()
            assertEquals(5, start)
            assertEquals(1, doc.numbering.getNum(ids[2]).ctNum.getLvlOverrideArray(0).startOverride.`val`.toInt())
        }
    }

    @Test
    fun wordPageSizeIsSet() {
        val letter = entry(buildDocx("x"), "word/document.xml")
        assertTrue(letter, letter.contains("w:w=\"12240\"") && letter.contains("w:h=\"15840\""))
        val a4 = entry(buildDocx("x", pageSize = ReportPageSize.A4), "word/document.xml")
        assertTrue(a4, a4.contains("w:w=\"11906\"") && a4.contains("w:h=\"16838\""))
    }
}
