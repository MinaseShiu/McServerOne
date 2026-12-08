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
    fun respectsFiveInstanceLimitForExternalFolders() {
        val folders = (1..7).map { "folder-$it" }.toSet()
        val result = reconcileInstances(
            currentIds = emptyList(),
            selectedId = null,
            actualFolders = folders,
            folderForId = { it }
        )

        assertEquals(MAX_SERVER_INSTANCES, result.instances.size)
        assertEquals(2, result.ignoredFolderCount)
        assertEquals("server-001", result.selectedId)
    }
}
