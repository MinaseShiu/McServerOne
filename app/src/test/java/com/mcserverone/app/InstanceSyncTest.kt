package com.mcserverone.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InstanceSyncTest {
    @Test
    fun deletingCurrentInstanceSelectsPreviousSurvivingInstance() {
        val result = reconcileInstances(
            currentIds = listOf("server-001", "server-002", "server-003"),
            selectedId = "server-003",
            actualFolders = setOf("one", "two"),
            folderForId = { id ->
                when (id) {
                    "server-001" -> "one"
                    "server-002" -> "two"
                    else -> "three"
                }
            }
        )

        assertEquals(listOf("server-001", "server-002"), result.instances.map { it.id })
        assertEquals("server-002", result.selectedId)
        assertEquals(setOf("server-003"), result.removedIds)
    }

    @Test
    fun noFoldersProducesNoSelectedInstance() {
        val result = reconcileInstances(
            currentIds = listOf("server-001", "server-002"),
            selectedId = "server-002",
            actualFolders = emptySet(),
            folderForId = { it }
        )

        assertEquals(emptyList<SyncedInstance>(), result.instances)
        assertNull(result.selectedId)
        assertEquals(setOf("server-001", "server-002"), result.removedIds)
    }

    @Test
    fun discoversFoldersCreatedOutsideTheApp() {
        val result = reconcileInstances(
            currentIds = listOf("server-001"),
            selectedId = "server-001",
            actualFolders = setOf("server-001", "manually-created"),
            folderForId = { it }
        )

        assertEquals(2, result.instances.size)
        assertEquals("manually-created", result.instances.first { it.id == "server-002" }.folderName)
        assertEquals(setOf("server-002"), result.addedIds)
        assertEquals("server-001", result.selectedId)
    }

    @Test
    fun keepsSelectionWhenSelectedFolderStillExists() {
        val result = reconcileInstances(
            currentIds = listOf("server-001", "server-002"),
            selectedId = "server-002",
            actualFolders = setOf("server-001", "server-002"),
            folderForId = { it }
        )

        assertEquals("server-002", result.selectedId)
        assertEquals(emptySet<String>(), result.removedIds)
    }

    @Test
    fun importsAllExternalFoldersWithoutInstanceLimit() {
        val folders = (1..7).map { "folder-$it" }.toSet()
        val result = reconcileInstances(
            currentIds = emptyList(),
            selectedId = null,
            actualFolders = folders,
            folderForId = { it }
        )

        assertEquals(7, result.instances.size)
        assertEquals("server-001", result.selectedId)
        assertEquals("folder-7", result.instances.first { it.id == "server-007" }.folderName)
    }

    @Test
    fun allocatesIdsBeyondThreeDigits() {
        val allocated = (1..999).map { "server-" + it.toString().padStart(3, '0') }.toSet()
        assertEquals("server-1000", nextAvailableServerInstanceId(allocated))
    }

    @Test
    fun folderRenamedOutsideTheAppKeepsItsInstanceId() {
        val result = reconcileInstances(
            currentIds = listOf("server-001", "server-002"),
            selectedId = "server-002",
            actualFolders = setOf("server-001", "我的服务器"),
            folderMeta = mapOf("我的服务器" to FolderMeta("server-002", "Paper-1.21.1"))
        ) { it }

        assertEquals(setOf("server-002"), result.movedIds)
        assertEquals(emptySet<String>(), result.removedIds)
        assertEquals(emptySet<String>(), result.addedIds)
        val moved = result.instances.first { it.id == "server-002" }
        assertEquals("我的服务器", moved.folderName)
        assertEquals("我的服务器", moved.displayName)
        assertEquals("server-002", result.selectedId)
    }

    @Test
    fun restoredFolderReusesItsRecordedIdAndName() {
        val result = reconcileInstances(
            currentIds = emptyList(),
            selectedId = null,
            actualFolders = setOf("Paper-1.21.1"),
            folderMeta = mapOf("Paper-1.21.1" to FolderMeta("server-007", "Paper-1.21.1"))
        ) { it }

        assertEquals(listOf("server-007"), result.instances.map { it.id })
        assertEquals("Paper-1.21.1", result.instances.single().displayName)
        assertEquals(setOf("server-007"), result.addedIds)
    }

    @Test
    fun copiedFolderWithDuplicateIdGetsFreshIdAndRewrite() {
        val result = reconcileInstances(
            currentIds = listOf("server-001"),
            selectedId = "server-001",
            actualFolders = setOf("a", "a-copy"),
            folderMeta = mapOf("a-copy" to FolderMeta("server-001", "A"))
        ) { "a" }

        val copy = result.instances.first { it.folderName == "a-copy" }
        assertEquals("server-002", copy.id)
        assertEquals(true, copy.rewriteInfo)
        assertEquals("server-001", result.instances.first { it.folderName == "a" }.id)
    }
}
