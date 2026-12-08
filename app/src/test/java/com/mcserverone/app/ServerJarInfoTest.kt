package com.mcserverone.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ServerJarInfoTest {
    @Test
    fun parsesPaper() {
        assertEquals(ServerJarInfo("Paper", "1.21.4", 232), parseServerJarName("paper-1.21.4-232.jar"))
    }

    @Test
    fun parsesVanilla() {
        assertEquals(ServerJarInfo("Vanilla", "1.21.4", null), parseServerJarName("server-1.21.4.jar"))
        assertEquals(ServerJarInfo("Vanilla", "24w14a", null), parseServerJarName("server-24w14a.jar"))
        assertEquals(ServerJarInfo("Vanilla", "1.20.1", null), parseServerJarName("minecraft_server.1.20.1.jar"))
    }

    @Test
    fun parsesOtherCores() {
        assertEquals(ServerJarInfo("Purpur", "1.21.1", 2300), parseServerJarName("purpur-1.21.1-2300.jar"))
        assertEquals(ServerJarInfo("Spigot", "1.20.4", null), parseServerJarName("spigot-1.20.4.jar"))
    }

    @Test
    fun returnsNullForUnknownNames() {
        assertNull(parseServerJarName("server.jar"))
        assertNull(parseServerJarName("my-custom-core.jar"))
    }
}
