package com.mcserverone.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TerminalOutputTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun returnsWholeShortFile() {
        val file = folder.newFile("short.txt").apply { writeText("hello\n") }
        assertEquals("hello\n", readFileTail(file))
    }

    @Test
    fun missingFileIsEmpty() {
        assertEquals("", readFileTail(folder.root.resolve("missing.txt")))
    }

    @Test
    fun keepsOnlyTheEndOfLargeFiles() {
        val file = folder.newFile("large.txt").apply { writeText("a".repeat(5000) + "END") }
        val result = readFileTail(file, maxBytes = 1024)
        assertTrue(result.endsWith("END"))
        assertTrue(result.contains("输出过长"))
        assertTrue(result.length < 1200)
    }
}
