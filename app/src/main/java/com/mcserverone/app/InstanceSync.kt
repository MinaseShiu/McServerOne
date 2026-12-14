package com.mcserverone.app

internal data class SyncedInstance(
    val id: String,
    val folderName: String
)

internal data class InstanceSyncResult(
    val instances: List<SyncedInstance>,
    val selectedId: String?,
    val removedIds: Set<String>,
    val addedIds: Set<String>
)

internal fun nextAvailableServerInstanceId(allocatedIds: Set<String>): String {
    var number = 1L
    while (true) {
        val candidate = "server-" + number.toString().padStart(3, '0')
        if (candidate !in allocatedIds) return candidate
        number++
    }
}

/**
 * Reconciles the app's saved instance IDs with the folders that really exist in SAF storage.
 * This function is deliberately independent of Android so its selection rules can be tested.
 */
internal fun reconcileInstances(
    currentIds: List<String>,
    selectedId: String?,
    actualFolders: Set<String>,
    folderForId: (String) -> String
): InstanceSyncResult {
    val oldIds = currentIds.distinct().sorted()
    val surviving = oldIds.mapNotNull { id ->
        val folder = folderForId(id)
        if (folder in actualFolders) SyncedInstance(id, folder) else null
    }
    val survivingFolders = surviving.mapTo(mutableSetOf()) { it.folderName }
    val removed = oldIds.filterTo(mutableSetOf()) { id ->
        surviving.none { it.id == id }
    }

    val result = surviving.toMutableList()
    val allocatedIds = oldIds.toMutableSet()
    val newFolders = actualFolders
        .filter { it !in survivingFolders }
        .sorted()

    for (folder in newFolders) {
        val newId = nextAvailableServerInstanceId(allocatedIds)
        allocatedIds.add(newId)
        result.add(SyncedInstance(newId, folder))
    }

    val ordered = result.sortedBy { it.id }
    val activeId = selectedId?.takeIf { id -> ordered.any { it.id == id } } ?: run {
        val oldIndex = oldIds.indexOf(selectedId)
        if (oldIndex > 0) {
            val previousIds = oldIds.take(oldIndex).asReversed()
            previousIds.firstNotNullOfOrNull { previous ->
                ordered.firstOrNull { it.id == previous }?.id
            } ?: ordered.firstOrNull()?.id
        } else {
            ordered.firstOrNull()?.id
        }
    }

    val added = ordered.mapNotNull { item ->
        item.id.takeIf { id -> id !in oldIds }
    }.toSet()

    return InstanceSyncResult(
        instances = ordered,
        selectedId = activeId,
        removedIds = removed,
        addedIds = added
    )
}
