package com.mcserverone.app

import org.junit.Assert.assertEquals
import org.junit.Test

class ForgeCatalogTest {
    @Test fun neoForgeVersionMapsToMinecraft() {
        assertEquals("1.21.1", neoForgeMinecraftVersion("21.1.172"))
        assertEquals("1.21", neoForgeMinecraftVersion("21.0.5"))
        assertEquals("1.20.4", neoForgeMinecraftVersion("20.4.80-beta"))
        assertEquals(null, neoForgeMinecraftVersion("garbage"))
    }

    @Test fun minecraftVersionsSortNumerically() {
        val sorted = listOf("1.9", "1.20.1", "1.12.2", "1.7.10").sortedWith(minecraftVersionComparator().reversed())
        assertEquals(listOf("1.20.1", "1.12.2", "1.9", "1.7.10"), sorted)
    }

    @Test fun installerUrlsFollowSource() {
        val official = ServerCoreCatalog.installerArtifact("Forge", "1.12.2-14.23.5.2860", "official")
        assertEquals("https://maven.minecraftforge.net/net/minecraftforge/forge/1.12.2-14.23.5.2860/forge-1.12.2-14.23.5.2860-installer.jar", official.url)
        val mirror = ServerCoreCatalog.installerArtifact("NeoForge", "21.1.172", "bmclapi")
        assertEquals("https://bmclapi2.bangbang93.com/maven/net/neoforged/neoforge/21.1.172/neoforge-21.1.172-installer.jar", mirror.url)
    }
}
