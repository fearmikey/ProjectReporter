package com.fearmikey.projectreporter.util

import com.fearmikey.projectreporter.data.model.ExportFormat
import com.fearmikey.projectreporter.data.model.ExportOptions
import org.junit.Assert.assertEquals
import org.junit.Test

class ExportChoiceCodecTest {

    @Test
    fun roundTripsEveryCombination() {
        for (format in ExportFormat.entries) {
            for (perPage in ExportChoiceCodec.PHOTOS_PER_PAGE_CHOICES) {
                for (notes in listOf(true, false)) {
                    for (times in listOf(true, false)) {
                        val options = ExportOptions(format, perPage, notes, times)
                        assertEquals(options, ExportChoiceCodec.decode(ExportChoiceCodec.encode(options)))
                    }
                }
            }
        }
    }

    @Test
    fun encodesAsReadableText() {
        assertEquals("WORD;4;0;1", ExportChoiceCodec.encode(ExportOptions(ExportFormat.WORD, 4, false, true)))
    }

    @Test
    fun nothingSavedYetGivesTheDefaults() {
        assertEquals(ExportOptions(), ExportChoiceCodec.decode(null))
        assertEquals(ExportOptions(), ExportChoiceCodec.decode(""))
    }

    @Test
    fun brokenValuesFallBackFieldByField() {
        assertEquals(ExportOptions(), ExportChoiceCodec.decode("PDF;2;1"))
        assertEquals(
            ExportOptions(ExportFormat.PDF, 1, includeNotes = false, includeTimestamp = true),
            ExportChoiceCodec.decode("EPUB;3;0;x")
        )
        assertEquals(ExportOptions(ExportFormat.WORD, 2, true, false), ExportChoiceCodec.decode("WORD;2;1;0"))
    }
}
