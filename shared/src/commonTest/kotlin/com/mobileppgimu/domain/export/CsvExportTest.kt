package com.mobileppgimu.domain.export

import com.mobileppgimu.domain.model.InvalidReason
import com.mobileppgimu.syntheticResult
import kotlin.test.Test
import kotlin.test.assertEquals

class CsvExportTest {
    @Test
    fun missingValueIsEmptyCellNotZero() {
        val row = measurementsToCsv(
            listOf(syntheticResult("a", 0).copy(bpm = null, invalidReason = InvalidReason.DATA_GAPS)),
        ).lines()[1].split(",")
        assertEquals("1970-01-01T00:00:00Z", row[0])
        assertEquals("", row[3])
        assertEquals("DATA_GAPS", row[13])
    }

    @Test
    fun specialCharactersAreEscaped() {
        val text = csv(listOf("a", "b"), listOf(listOf("x,\"y\"", "=1+1"), listOf(null, -2.5)))
        assertEquals("a,b\n\"x,\"\"y\"\"\",'=1+1\n,-2.5\n", text)
    }
}