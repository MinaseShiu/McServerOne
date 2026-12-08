package com.mcserverone.app

internal const val MAX_SERVER_INSTANCES = 5

internal data class SyncedInstance(
    val id: String,
    val folderName: String
)

internal data class InstanceSyncResult(
    val instances: List<SyncedInstance>,
    val selectedId: String?,
    val removedIds: Set<String>,
    val addedIds: Set<String>,
    val ignoredFolderCount: Int
)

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

    var ignored = 0
    for (folder in newFolders) {
        if (result.size >= MAX_SERVER_INSTANCES) {
            ignored++
            continue
        }
        val nextNumber = (1..999).firstOrNull { number ->
            ("server-" + number.toString().padStart(3, '0')) !in allocatedIds
        }
        if (nextNumber == null) {
            ignored++
            continue
        }
        val newId = "server-" + nextNumber.toString().padStart(3, '0')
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
        addedIds = added,
        ignoredFolderCount = ignored
    )
}
