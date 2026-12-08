package com.mcserverone.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MemoryArgsTest {
    @Test
    fun parsesMegabytesAndGigabytes() {
        assertEquals(512, parseMemoryMb("512M"))
        assertEquals(1024, parseMemoryMb("1G"))
        assertEquals(2048, parseMemoryMb(" 2g "))
    }

    @Test
    fun rejectsInvalidValues() {
        assertNull(parseMemoryMb("abc"))
        assertNull(parseMemoryMb("1T"))
        assertNull(parseMemoryMb(""))
        assertNull(parseMemoryMb("99999999999G"))
    }
}
