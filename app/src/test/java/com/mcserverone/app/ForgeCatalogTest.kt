package com.mcserverone.app

import org.junit.Assert.assertEquals
import org.junit.Test

class ForgeCatalogTest {
    @Test fun neoForgeVersionMapsToMinecraft() {
        assertEquals("1.21.1", neoForgeMinecraftVersion("21.1.172"))
        assertEquals("1.21", neoForgeMinecraftVersion("21.0.5"))
        assertEquals("1.20.4", neoForgeMinecraftVersion("20.4.80-beta"))
        assertEquals("26.1", neoForgeMinecraftVersion("26.1.3"))
        assertEquals("26.1", neoForgeMinecraftVersion("26.1.12-beta"))
        assertEquals(null, neoForgeMinecraftVersion("garbage"))
    }

    @Test fun minecraftVersionsSortNumerically() {
        val sorted = listOf("1.9", "1.20.1", "1.12.2", "1.7.10").sortedWith(minecraftVersionComparator().reversed())
        assertEquals(listOf("1.20.1", "1.12.2", "1.9", "1.7.10"), sorted)
    }

    @Test fun forgeCoordinatesComeFromPublishedMavenMetadata() {
        val coordinates = listOf(
            "1.7.10-10.13.4.1614-1.7.10",
            "1.12.2-14.23.5.2860",
            "1.20.1-47.4.0"
        )
        val versions = forgeVersionsByMinecraft(coordinates)
        assertEquals(listOf("14.23.5.2860"), versions["1.12.2"])
        assertEquals(listOf("10.13.4.1614-1.7.10"), versions["1.7.10"])
        assertEquals("1.7.10-10.13.4.1614-1.7.10",
            resolveForgeMavenCoordinate("1.7.10", "10.13.4.1614-1.7.10", coordinates))
        assertEquals("1.20.1-47.4.0",
            resolveForgeMavenCoordinate("1.20.1", "47.4.0", coordinates))
        assertEquals(null, resolveForgeMavenCoordinate("1.20.1", "missing", coordinates))
    }

    @Test fun installerUrlsFollowSource() {
        val mirror = ServerCoreCatalog.installerArtifact("NeoForge", "1.21.1", "21.1.172", "bmclapi")
        assertEquals("https://bmclapi2.bangbang93.com/maven/net/neoforged/neoforge/21.1.172/neoforge-21.1.172-installer.jar", mirror.url)
        assertEquals("https://maven.neoforged.net/releases/net/neoforged/neoforge/21.1.172/neoforge-21.1.172-installer.jar", mirror.fallbackUrl)
        val neoForge26 = ServerCoreCatalog.installerArtifact("NeoForge", "26.1", "26.1.3", "official")
        assertEquals("https://maven.neoforged.net/releases/net/neoforged/neoforge/26.1.3/neoforge-26.1.3-installer.jar", neoForge26.url)
    }
}
