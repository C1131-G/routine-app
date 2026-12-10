package com.cibi.task.data

import java.time.Instant

/**
 * True when the cloud copy replaces a waiting edit: the cloud changed since this phone last synced,
 * and its change is the newer one. The later edit wins, so sync never has to ask.
 */
fun cloudWins(
    cloudUpdatedAt: String?,
    localUpdatedAt: String,
    lastSyncedAt: String?,
): Boolean {
    if (cloudUpdatedAt == null || lastSyncedAt == null) return false
    val cloud = Instant.parse(cloudUpdatedAt)
    return cloud != Instant.parse(lastSyncedAt) && cloud > Instant.parse(localUpdatedAt)
}
