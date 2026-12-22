package com.mcserverone.app

/** What a folder's server-info.json says about it (null fields when absent or unreadable). */
internal data class FolderMeta(val instanceId: String?, val displayName: String?)

internal data class SyncedInstance(
    val id: String,
    val folderName: String,
    /** Display name taken from the folder (server-info.json, or the folder name after a rename); null = unknown. */
    val displayName: String? = null,
    /** True when server-info.json holds an id that is already taken and must be rewritten. */
    val rewriteInfo: Boolean = false
)

internal data class InstanceSyncResult(
    val instances: List<SyncedInstance>,
    val selectedId: String?,
    val removedIds: Set<String>,
    val addedIds: Set<String>,
    /** Instances whose folder was renamed or moved outside the app but were recognised by their server-info.json id. */
    val movedIds: Set<String> = emptySet()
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
    folderMeta: Map<String, FolderMeta> = emptyMap(),
    folderForId: (String) -> String
): InstanceSyncResult {
    val oldIds = currentIds.distinct().sorted()
    val claimed = mutableSetOf<String>()
    val surviving = mutableListOf<SyncedInstance>()
    val unresolved = mutableListOf<String>()
    for (id in oldIds) {
        val folder = folderForId(id)
        if (folder in actualFolders && claimed.add(folder)) surviving.add(SyncedInstance(id, folder))
        else unresolved.add(id)
    }

    // The saved folder is gone: look for an unclaimed folder whose server-info.json carries this instance's id
    // (the folder was renamed outside the app). Its new name becomes the display name.
    val moved = mutableSetOf<String>()
    for (id in unresolved.toList()) {
        val target = actualFolders.filter { it !in claimed && folderMeta[it]?.instanceId == id }.minOrNull()
        if (target != null) {
            claimed.add(target)
            surviving.add(SyncedInstance(id, target, displayName = target))
            moved.add(id)
            unresolved.remove(id)
        }
    }
    val removed = unresolved.toSet()

    val result = surviving.toMutableList()
    val allocatedIds = oldIds.toMutableSet()
    val newFolders = actualFolders.filter { it !in claimed }.sorted()

    for (folder in newFolders) {
        val meta = folderMeta[folder]
        val recordedId = meta?.instanceId?.takeIf { it.isNotBlank() }
        val reusable = recordedId?.takeIf { it !in allocatedIds }
        val newId = reusable ?: nextAvailableServerInstanceId(allocatedIds)
        allocatedIds.add(newId)
        result.add(
            SyncedInstance(
                newId, folder,
                displayName = meta?.displayName,
                rewriteInfo = recordedId != null && reusable == null
            )
        )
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
        movedIds = moved
    )
}
