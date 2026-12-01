package com.cibi.task.data

/**
 * Rows this phone synced before that the cloud no longer has: they were deleted on another
 * device, so they go here too. Rows with unsynced local changes, or never synced, always stay.
 */
fun <T> goneFromCloud(
    local: Collection<T>,
    remoteIds: Collection<String>,
    id: (T) -> String,
    pending: (T) -> Boolean,
    lastSyncedAt: (T) -> String?,
): List<T> {
    val inCloud = remoteIds.toSet()
    return local.filter { !pending(it) && lastSyncedAt(it) != null && id(it) !in inCloud }
}
