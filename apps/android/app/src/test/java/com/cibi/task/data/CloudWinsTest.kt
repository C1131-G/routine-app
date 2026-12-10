package com.cibi.task.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CloudWinsTest {
    private val synced = "2026-12-01T10:00:00Z"
    private val earlier = "2026-12-02T10:00:00Z"
    private val later = "2026-12-03T10:00:00Z"

    @Test
    fun newerCloudChangeReplacesTheWaitingEdit() {
        assertTrue(cloudWins(later, earlier, synced))
    }

    @Test
    fun newerPhoneEditIsUploaded() {
        assertFalse(cloudWins(earlier, later, synced))
    }

    @Test
    fun editIsUploadedWhenTheCloudHasNotChanged() {
        assertFalse(cloudWins(synced, earlier, synced))
        assertFalse(cloudWins(null, earlier, null))
    }
}
