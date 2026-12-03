package com.example.smartclick.app.features.channels

import org.junit.Assert.assertEquals
import org.junit.Test

class ChannelsScreenTest {

    @Test
    fun testShouldShowNativeAfterRow() {
        val testCases = mapOf(
            0 to emptyList(),
            1 to listOf(0),
            3 to listOf(0),
            6 to listOf(1),
            8 to listOf(2),
            9 to listOf(2),
            10 to listOf(2),
            12 to listOf(2),
            17 to listOf(2, 5),
            18 to listOf(2, 5),
            20 to listOf(2, 5),
            27 to listOf(2, 5, 8),
            28 to listOf(2, 5, 8),
            33 to listOf(2, 5, 8)
        )

        testCases.forEach { (appCount, expectedRowIndices) ->
            val totalRows = if (appCount == 0) 0 else (appCount + 2) / 3
            val actualRowIndices = (0 until totalRows).filter { rowIndex ->
                shouldShowNativeAfterRow(rowIndex, totalRows, appCount)
            }
            assertEquals("Failed for appCount=$appCount", expectedRowIndices, actualRowIndices)
        }
    }
}
